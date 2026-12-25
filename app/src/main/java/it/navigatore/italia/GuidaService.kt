package it.navigatore.italia

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/** Tiene viva la navigazione quando lo schermo è spento o c'è un'altra app davanti. */
class GuidaService : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANALE, "Navigazione", NotificationManager.IMPORTANCE_LOW))
        val n = notifica(this, i?.getStringExtra("titolo") ?: "Navigazione in corso", i?.getStringExtra("testo") ?: "")
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) else startForeground(1, n)
        return START_NOT_STICKY
    }

    companion object {
        private const val CANALE = "guida"
        private fun notifica(c: Context, titolo: String, testo: String): Notification = Notification.Builder(c, CANALE).setSmallIcon(R.drawable.notifica).setContentTitle(titolo).setContentText(testo)
            .setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_NAVIGATION).setColor(0xFF0B4EA2.toInt())
            .setContentIntent(PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()

        fun avvia(c: Context) { try { c.startForegroundService(Intent(c, GuidaService::class.java)) } catch (e: Exception) { /* permesso negato: la guida continua a schermo acceso */ } }
        fun ferma(c: Context) { c.stopService(Intent(c, GuidaService::class.java)) }
        @SuppressLint("NotificationPermission")
        fun scrivi(c: Context, titolo: String, testo: String) { try { c.getSystemService(NotificationManager::class.java).notify(1, notifica(c, titolo, testo)) } catch (e: Exception) { /* notifiche disattivate */ } }
    }
}
