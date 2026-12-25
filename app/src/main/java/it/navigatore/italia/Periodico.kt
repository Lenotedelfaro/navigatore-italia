package it.navigatore.italia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** Ogni sei ore, anche ad app chiusa, guarda se sul sito c'è un aggiornamento e avvisa. */
class Periodico : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        val rete = getSharedPreferences("navigatore", MODE_PRIVATE).getString("rete", "wifi")
        if (rete == "mai") return false
        Thread {
            val a = Aggiornamenti(applicationContext); val prima = a.pronta
            a.controlla(rete == "sempre" || a.wifi()); val v = a.pronta.ifEmpty { a.disponibile }
            if (v.isNotEmpty() && v != prima && v != getSharedPreferences("aggiornamenti", MODE_PRIVATE).getString("avvisato", "")) { getSharedPreferences("aggiornamenti", MODE_PRIVATE).edit().putString("avvisato", v).apply(); avvisa(this, "Nuova versione $v del navigatore", "Tocca per aggiornare") }
            jobFinished(p, false)
        }.start()
        return true
    }
    override fun onStopJob(p: JobParameters) = true

    companion object {
        fun programma(c: Context) { val s = c.getSystemService(JobScheduler::class.java); if (s.getPendingJob(7) == null) s.schedule(JobInfo.Builder(7, ComponentName(c, Periodico::class.java)).setPeriodic(6 * 3600_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build()) }
        fun avvisa(c: Context, titolo: String, testo: String) {
            val nm = c.getSystemService(NotificationManager::class.java); nm.createNotificationChannel(NotificationChannel("app", "Aggiornamenti", NotificationManager.IMPORTANCE_DEFAULT))
            try { nm.notify(2, Notification.Builder(c, "app").setSmallIcon(R.drawable.notifica).setContentTitle(titolo).setContentText(testo).setAutoCancel(true).setColor(0xFF0B4EA2.toInt()).setContentIntent(PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build()) } catch (e: Exception) { /* notifiche disattivate */ }
        }
    }
}
