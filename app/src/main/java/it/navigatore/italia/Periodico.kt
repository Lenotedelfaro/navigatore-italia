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

/** Ogni tre ore, anche ad app chiusa, guarda se sul sito c'è un aggiornamento e avvisa. */
class Periodico : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        val m = Memoria(applicationContext)
        Thread {
            // aggiornamenti: solo se la persona li vuole automatici
            if (BuildConfig.DA_SITO && m.rete != "mai") try { val q = getSharedPreferences("aggiornamenti", MODE_PRIVATE); val a = Aggiornamenti(applicationContext); val prima = a.pronta
                a.controlla(m.rete == "sempre" || a.wifi()); val v = a.pronta.ifEmpty { a.disponibile }
                if (m.attiva("avviso-versioni") && v.isNotEmpty() && v != prima && v != q.getString("avvisato", "")) { q.edit().putString("avvisato", v).apply(); avvisa(this, "Nuova versione $v di PartiOra", "Tocca per aggiornare") } } catch (e: Exception) { /* si riprova al prossimo giro */ }
            // richieste di amicizia arrivate da quando si è guardato l'ultima volta
            if (m.attiva("avviso-amici")) try { val a = Amici(applicationContext) { Aggiornamenti.SITO }
                if (a.iscritto) { val l = a.chiedi("elenco").getJSONArray("arrivate"); val q = getSharedPreferences("amici", MODE_PRIVATE); val visti = q.getStringSet("viste", emptySet())!!; val nuove = (0 until l.length()).map { l.getJSONObject(it) }.filter { "${it.getInt("id")}" !in visti }
                    if (nuove.isNotEmpty()) avvisa(this, "Richiesta di amicizia", if (nuove.size == 1) nuove[0].getString("nome") + " vuole la tua amicizia" else "Hai ${nuove.size} richieste nuove", "amici", "Amicizie", 3)
                    q.edit().putStringSet("viste", (0 until l.length()).map { "${l.getJSONObject(it).getInt("id")}" }.toSet()).apply() } } catch (e: Exception) { /* il sito non risponde */ }
            jobFinished(p, false)
        }.start()
        return true
    }
    override fun onStopJob(p: JobParameters) = true

    companion object {
        private const val ORE = 3 * 3600_000L
        fun programma(c: Context) { val s = c.getSystemService(JobScheduler::class.java); if (s.getPendingJob(7)?.intervalMillis != ORE) s.schedule(JobInfo.Builder(7, ComponentName(c, Periodico::class.java)).setPeriodic(ORE).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setRequiresBatteryNotLow(true).build()) }
        fun avvisa(c: Context, titolo: String, testo: String, canale: String = "app", nome: String = "Aggiornamenti", id: Int = 2) {
            val nm = c.getSystemService(NotificationManager::class.java); nm.createNotificationChannel(NotificationChannel(canale, nome, NotificationManager.IMPORTANCE_DEFAULT))
            try { nm.notify(id, Notification.Builder(c, canale).setSmallIcon(R.drawable.notifica).setContentTitle(titolo).setContentText(testo).setAutoCancel(true).setColor(0xFF0B4EA2.toInt()).setContentIntent(PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build()) } catch (e: Exception) { /* notifiche disattivate */ }
        }
    }
}
