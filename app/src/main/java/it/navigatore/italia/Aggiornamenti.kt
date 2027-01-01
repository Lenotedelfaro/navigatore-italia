package it.navigatore.italia

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/** Stili, modelli e profili: si leggono dall'aggiornamento scaricato, se è più recente dell'app. */
object Risorse {
    fun cartella(c: Context) = File(c.filesDir, "risorse")
    fun versione(c: Context): Int = try { File(cartella(c), "versione").readText().trim().toInt() } catch (e: Exception) { 0 }
    private fun file(c: Context, n: String): File? = if (versione(c) > BuildConfig.VERSION_CODE) File(cartella(c), n).takeIf { it.isFile } else null
    fun apri(c: Context, n: String): InputStream = file(c, n)?.inputStream() ?: c.assets.open(n)
    fun byte(c: Context, n: String): ByteArray = apri(c, n).use { it.readBytes() }
    /** Indirizzo leggibile dalla mappa. */
    fun indirizzo(c: Context, n: String, prova: String): String = file(c, prova)?.let { "file://" + File(cartella(c), n).path } ?: "asset://$n"
}

/**
 * Aggiornamenti dal sito della persona: un solo file, caricato via FTP: aggiornamento.zip, oppure partiora-nav.zip per «PartiOra Nav».
 * Contiene l'elenco firmato, i contenuti e l'app nativa. Si accetta solo ciò che è firmato con la stessa chiave dell'app installata.
 */
class Aggiornamenti(private val c: Context) {
    var sito = SITO
    private val p = c.getSharedPreferences("aggiornamenti", Context.MODE_PRIVATE)
    private val apk = File(c.filesDir, "nuova.apk")
    var stato by mutableStateOf(""); private set
    var novita by mutableStateOf(p.getString("novita", "")!!); private set
    var pronta by mutableStateOf(if (BuildConfig.DA_SITO && p.getInt("codice", 0) > BuildConfig.VERSION_CODE && apk.exists()) p.getString("nome", "")!! else ""); private set
    /** Versione vista sul sito ma non ancora scaricata, per non consumare dati. */
    var disponibile by mutableStateOf(""); private set
    /** Aumenta quando cambiano stili o modelli. */
    var contenuti by mutableStateOf(0); private set
    var lavora by mutableStateOf(false); private set

    init { if (pronta.isEmpty()) apk.delete() }
    /** Il controllo periodico può averla già scaricata mentre l'app era aperta: qui ce ne si accorge. */
    /** Solo per le prove: rimette la schermata com'era prima dello scaricamento fatto da altri. */
    fun dimenticaPronta() { pronta = "" }
    fun rileggi() { if (BuildConfig.DA_SITO && pronta.isEmpty() && p.getInt("codice", 0) > BuildConfig.VERSION_CODE && apk.exists()) { novita = p.getString("novita", "")!!; disponibile = ""; pronta = p.getString("nome", "")!! } }

    fun daControllare() = BuildConfig.DA_SITO && System.currentTimeMillis() - p.getLong("quando", 0) > 10 * 60_000L

    @Suppress("DEPRECATION")
    private fun chiave(): PublicKey {
        val f = if (Build.VERSION.SDK_INT >= 28) c.packageManager.getPackageInfo(c.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!.apkContentsSigners[0] else c.packageManager.getPackageInfo(c.packageName, PackageManager.GET_SIGNATURES).signatures!![0]
        return CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(f.toByteArray())).publicKey
    }
    private fun firmato(testo: ByteArray, firma: ByteArray): Boolean { val k = chiave(); return Signature.getInstance(if (k.algorithm == "RSA") "SHA256withRSA" else "SHA256withECDSA").run { initVerify(k); update(testo); try { verify(firma) } catch (e: Exception) { false } } }

    private fun <T> leggi(f: (ZipInputStream) -> T): T {
        val h = URL(sito + BuildConfig.FILE + "?t=" + System.currentTimeMillis() / 60_000).openConnection() as HttpURLConnection
        try {
            h.connectTimeout = 8000; h.readTimeout = 20000
            when (h.responseCode) { 200 -> {}; 404 -> throw IOException("Sul sito non c'è ancora nessun aggiornamento."); else -> throw IOException("Il sito risponde con l'errore ${h.responseCode}.") }
            return ZipInputStream(h.inputStream.buffered(1 shl 16)).use(f)
        } finally { h.disconnect() }
    }

    /** Lettura lenta, fuori dal filo principale. Scarica solo ciò che serve a questo telefono. */
    fun controlla(scarica: Boolean, sempre: Boolean = false) {
        if (!BuildConfig.DA_SITO || lavora) return
        lavora = true; stato = "Controllo gli aggiornamenti…"; rileggi()
        try {
            leggi { z ->
                // i primi due file sono l'elenco e la sua firma: se non tornano, si ignora tutto
                val testo = if (z.nextEntry?.name == "versione.json") z.readBytes() else throw IOException("Il file sul sito non è un aggiornamento valido.")
                val firma = if (z.nextEntry?.name == "firma.txt") Base64.decode(z.readBytes(), Base64.DEFAULT) else throw IOException("Il file sul sito non è un aggiornamento valido.")
                if (!firmato(testo, firma)) throw IOException("L'aggiornamento non è firmato con la chiave di questa app: ignorato.")
                val o = JSONObject(String(testo)); val file = o.getJSONObject("file"); val codice = o.getInt("codice"); val conten = o.optInt("contenuti", 0)
                p.edit().putLong("quando", System.currentTimeMillis()).apply()
                val abi = Build.SUPPORTED_ABIS.firstOrNull { file.has("app-$it.apk") }
                val voglioApp = codice > BuildConfig.VERSION_CODE && abi != null && !(apk.exists() && p.getInt("codice", 0) == codice)
                val voglioContenuti = conten > maxOf(BuildConfig.VERSION_CODE, Risorse.versione(c)) && codice <= BuildConfig.VERSION_CODE
                if (!voglioApp && !voglioContenuti) { rileggi(); stato = if (pronta.isNotEmpty()) "" else "Hai già la versione più recente."; return@leggi }
                if (!scarica && !sempre) { disponibile = o.getString("nome"); novita = o.optString("novita"); stato = "C'è un aggiornamento: $disponibile"; return@leggi }
                var e: ZipEntry? = z.nextEntry
                while (e != null) {
                    val n = e.name
                    if (n == "contenuti.zip" && voglioContenuti) { copia(z, File(c.cacheDir, "contenuti.zip"), file.getJSONObject(n), "contenuti"); applica(File(c.cacheDir, "contenuti.zip"), conten); stato = "Mappa e veicoli aggiornati."; if (!voglioApp) return@leggi }
                    if (voglioApp && n == "app-$abi.apk") {
                        val t = File(c.filesDir, "nuova.parte"); copia(z, t, file.getJSONObject(n), "versione ${o.getString("nome")}")
                        if (!t.renameTo(apk)) throw IOException("Spazio insufficiente sul telefono.")
                        novita = o.optString("novita"); pronta = o.getString("nome"); disponibile = ""; p.edit().putInt("codice", codice).putString("impronta", file.getJSONObject(n).getString("sha256")).putString("nome", pronta).putString("novita", novita).apply(); stato = ""; return@leggi
                    }
                    e = z.nextEntry
                }
            }
        } catch (e: Exception) { stato = if (e is IOException && e.message?.contains(' ') == true && e !is java.net.SocketException && e !is java.net.UnknownHostException) e.message!! else "Il sito degli aggiornamenti non è raggiungibile." } finally { lavora = false }
    }

    private fun copia(z: InputStream, f: File, v: JSONObject, nome: String) {
        val m = MessageDigest.getInstance("SHA-256"); val b = ByteArray(1 shl 16); var n: Int; var tot = 0L; val totale = v.getLong("byte"); var mostrato = -1
        FileOutputStream(f).use { o -> while (z.read(b).also { n = it } > 0) { m.update(b, 0, n); o.write(b, 0, n); tot += n; val x = (tot * 100 / totale).toInt(); if (x != mostrato) { mostrato = x; stato = "Scarico $nome: $x%" } }; o.fd.sync() }
        if (m.digest().joinToString("") { "%02x".format(it) } != v.getString("sha256")) { f.delete(); throw IOException("Aggiornamento incompleto: riprovo più tardi.") }
    }

    private fun applica(zip: File, versione: Int) {
        val nuova = File(c.filesDir, "risorse.nuove").apply { deleteRecursively(); mkdirs() }; val radice = nuova.canonicalPath + File.separator
        ZipInputStream(FileInputStream(zip).buffered()).use { z -> while (true) { val e = z.nextEntry ?: break; val f = File(nuova, e.name); if (!f.canonicalPath.startsWith(radice)) throw IOException("Aggiornamento non valido: ignorato."); if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); f.outputStream().use { z.copyTo(it) } } } }
        File(nuova, "versione").writeText("$versione"); zip.delete()
        val vecchia = Risorse.cartella(c); vecchia.deleteRecursively(); if (!nuova.renameTo(vecchia)) throw IOException("Spazio insufficiente sul telefono."); contenuti++
    }

    /** Un'autoradio si spegne di colpo con il quadro: prima di installare si ricontrolla che il file sia ancora quello firmato. */
    private fun intera(): Boolean {
        val giusta = p.getString("impronta", "")!!; if (giusta.isEmpty()) return true
        val m = MessageDigest.getInstance("SHA-256"); val b = ByteArray(1 shl 16); apk.inputStream().use { while (true) { val n = it.read(b); if (n < 0) break; m.update(b, 0, n) } }
        return m.digest().joinToString("") { "%02x".format(it) } == giusta
    }

    /** Installa la versione scaricata: Android chiede conferma la prima volta. */
    fun installa() {
        if (!BuildConfig.DA_SITO) return
        if (!c.packageManager.canRequestPackageInstalls()) {
            stato = "Consenti al navigatore di installare aggiornamenti, poi torna qui e premi di nuovo Installa."
            try { c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { /* impostazione assente */ }
            return
        }
        try {
            if (!intera()) { disponibile = pronta; pronta = ""; apk.delete(); stato = "Il file scaricato si è rovinato, forse per uno spegnimento improvviso: scaricalo di nuovo."; return }
            stato = "Installo la versione $pronta…"; ultimoEsito = ""
            val pi = c.packageManager.packageInstaller; pi.mySessions.forEach { try { pi.abandonSession(it.sessionId) } catch (e: Exception) { /* già chiusa */ } }
            val par = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(c.packageName); setSize(apk.length()); if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED) }
            val id = pi.createSession(par)
            pi.openSession(id).use { s ->
                s.openWrite("app", 0, apk.length()).use { o -> apk.inputStream().use { it.copyTo(o, 1 shl 16) }; s.fsync(o) }
                s.commit(PendingIntent.getBroadcast(c, id, Intent(c, EsitoInstallazione::class.java), PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0).intentSender)
            }
        } catch (e: Exception) { stato = "Installazione non riuscita: ${e.message}" }
    }

    fun wifi(): Boolean = !c.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered

    companion object { const val SITO = "https://www.lenotedelfaro.it/app/nav/"; var ultimoEsito by mutableStateOf("") }
}

/** Dopo un aggiornamento l'app è chiusa: un avviso permette di riaprirla con un tocco. */
class Riapri : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        Periodico.avvisa(c, "PartiOra aggiornato alla ${BuildConfig.VERSION_NAME}", "Tocca per riaprirlo")
    }
}

/** Riceve da Android l'esito dell'installazione. */
class EsitoInstallazione : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> @Suppress("DEPRECATION") i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_FAILURE_ABORTED -> Aggiornamenti.ultimoEsito = "Aggiornamento annullato."
            else -> Aggiornamenti.ultimoEsito = "Installazione non riuscita: " + (i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "errore sconosciuto")
        }
    }
}
