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
import androidx.car.app.notification.CarAppExtender
import androidx.car.app.notification.CarPendingIntent
import androidx.core.app.NotificationCompat
import it.navigatore.core.Maneuver

/** Tiene viva la navigazione quando lo schermo è spento o c'è un'altra app davanti. */
class GuidaService : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANALE, "Navigazione", NotificationManager.IMPORTANCE_LOW))
        val n = notifica(this, i?.getStringExtra("titolo") ?: "Navigazione in corso", i?.getStringExtra("testo") ?: "")
        // con il telefono in tasca e la guida partita dall'auto Android può dire di no: la tiene viva il collegamento con l'auto
        try { if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) else startForeground(1, n) } catch (e: Exception) { android.util.Log.w("navigatore", "guida in sottofondo", e) }
        return START_NOT_STICKY
    }

    companion object {
        private const val CANALE = "guida"
        /** [svolta]: la freccia per lo schermo dell'auto; [bussa]: lì la svolta compare anche sopra un'altra app. */
        private fun notifica(c: Context, titolo: String, testo: String, svolta: Maneuver.Type? = null, bussa: Boolean = false): Notification = NotificationCompat.Builder(c, CANALE).setSmallIcon(R.drawable.notifica).setContentTitle(titolo).setContentText(testo)
            .setOngoing(true).setOnlyAlertOnce(!bussa).setCategory(NotificationCompat.CATEGORY_NAVIGATION).setColor(0xFF0B4EA2.toInt())
            .setContentIntent(PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .apply { if (svolta != null) extend(CarAppExtender.Builder().setLargeIcon(Segni.disegno(svolta)).setImportance(if (bussa) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_LOW)
                .setContentIntent(CarPendingIntent.getCarApp(c, 1, Intent(Intent.ACTION_VIEW).setComponent(android.content.ComponentName(c, AutoService::class.java)), 0)).build()) }.build()

        /** [visibile]: la pagina del telefono è aperta; altrimenti la guida parte dallo schermo dell'auto. */
        fun avvia(c: Context, visibile: Boolean) { try { Intent(c, GuidaService::class.java).let { if (visibile) c.startForegroundService(it) else c.startService(it) } } catch (e: Exception) { /* permesso negato: la guida continua a schermo acceso */ } }
        fun ferma(c: Context) { c.stopService(Intent(c, GuidaService::class.java)) }
        @SuppressLint("NotificationPermission")
        fun scrivi(c: Context, titolo: String, testo: String, svolta: Maneuver.Type?, bussa: Boolean) { try { c.getSystemService(NotificationManager::class.java).notify(1, notifica(c, titolo, testo, svolta, bussa)) } catch (e: Exception) { /* notifiche disattivate */ } }
    }
}
