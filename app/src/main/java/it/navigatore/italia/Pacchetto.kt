package it.navigatore.italia

import android.annotation.SuppressLint
import android.app.Application
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.navigatore.core.Http
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Una frase da registrare. [base] falso se serve di rado. */
class Frase(val k: String, val testo: String, val gruppo: String, val base: Boolean)
class VocePacchetto(val id: String, val nome: String, val nota: String, val frasi: Int, val byte: Long = 0)

/** Pacchetti vocali: voci da scaricare e la propria voce registrata. Stesse regole e stessi file della pagina web (voci.js). */
class Pacchetti(private val app: Application, private val attr: AudioAttributes, private val canale: Int, private val volume: () -> Float) {
    private val dir = File(app.filesDir, "voci").apply { mkdirs() }
    val frasi: List<Frase> by lazy { val a = JSONArray(String(Risorse.byte(app, "voce/frasi.json"))); List(a.length()) { i -> a.getJSONObject(i).let { Frase(it.getString("k"), it.getString("t"), it.getString("g"), it.getInt("b") == 1) } } }
    var miei by mutableStateOf(leggi()); private set
    var catalogo by mutableStateOf<List<VocePacchetto>?>(null); private set
    private fun leggi() = dir.listFiles { f -> f.isDirectory }?.mapNotNull { d -> try { val j = JSONObject(File(d, "voce.json").readText()); VocePacchetto(d.name, j.getString("nome"), j.optString("nota"), d.listFiles { f -> f.name != "voce.json" }?.size ?: 0) } catch (e: Exception) { null } }?.sortedBy { it.nome } ?: emptyList()
    fun file(id: String, k: String) = File(File(dir, id), k)
    fun registrate(id: String): Set<String> = File(dir, id).list()?.filter { it != "voce.json" }?.toSet() ?: emptySet()

    /** Lenta. L'elenco delle voci pronte da scaricare. */
    fun leggiCatalogo() { val a = JSONArray(Http.get(SEDE + "indice.json", 15_000)); catalogo = List(a.length()) { i -> a.getJSONObject(i).let { VocePacchetto(it.getString("id"), it.getString("nome"), it.optString("nota"), frasi.size, it.optLong("byte")) } } }
    /** Lenta. */
    fun scarica(p: VocePacchetto) { apri(p.id, JSONObject(String(Http.file(SEDE + p.id + ".json", 60_000)))) }
    fun importa(u: Uri): String { val t = app.contentResolver.openInputStream(u)!!.use { it.readBytes() }; if (t.size > 30_000_000) throw IOException("Il file è troppo grande."); val j = try { JSONObject(String(t)) } catch (e: Exception) { throw IOException("Questo file non è una voce di PartiOra.") }; val id = "x" + java.lang.Long.toString(System.currentTimeMillis(), 36); apri(id, j); return id }
    private fun apri(id: String, j: JSONObject) { val c = j.optJSONObject("clip") ?: throw IOException("In questo file non ci sono registrazioni per PartiOra."); val d = File(dir, "$id.nuovo").apply { deleteRecursively(); mkdirs() }; var n = 0
        for (f in frasi) { val b = c.optString(f.k); if (b.isEmpty() || b.length > 1_500_000) continue; File(d, f.k).writeBytes(try { Base64.decode(b, Base64.DEFAULT) } catch (e: Exception) { continue }); n++ }
        if (n == 0) { d.deleteRecursively(); throw IOException("In questo file non ci sono registrazioni per PartiOra.") }
        File(d, "voce.json").writeText(JSONObject().put("nome", j.optString("nome", "Voce").take(30)).put("nota", listOf(j.optString("di").let { if (it == "uomo" || it == "donna") "Voce di $it" else "" }, j.optString("nota").removePrefix("Registrata da te").take(60)).filter { it.isNotEmpty() }.joinToString(", ")).toString()); File(dir, id).deleteRecursively(); d.renameTo(File(dir, id)); miei = leggi() }
    fun esporta(id: String, u: Uri) { val p = miei.first { it.id == id }; val c = JSONObject(); var formato = "wav"; for (f in frasi) { val b = file(id, f.k); if (!b.exists()) continue; val x = b.readBytes(); if (x.size > 4 && String(x, 0, 4, Charsets.ISO_8859_1) != "RIFF") formato = "mp3"; c.put(f.k, Base64.encodeToString(x, Base64.NO_WRAP)) }
        app.contentResolver.openOutputStream(u, "wt")!!.use { it.write(JSONObject().put("nome", p.nome).put("nota", p.nota).put("formato", formato).put("clip", c).toString().toByteArray()) } }
    fun togli(id: String) { zitto(); File(dir, id).deleteRecursively(); miei = leggi() }

    // --- dal testo della guida alle registrazioni ---
    private val distanze by lazy { frasi.mapNotNull { Regex("^d(\\d+)$").find(it.k)?.groupValues?.get(1)?.toInt() } }
    private fun manovra(t: String): String? { Regex("^alla rotatoria prendi la (\\S+) uscita").find(t)?.let { val i = ORD.indexOf(it.groupValues[1]); return if (i < 0) "rotatoria" else "rot${i + 1}" }; return MANOVRE.firstOrNull { t.startsWith(it.first) }?.second }
    private fun distanza(t: String): Pair<String, String>? { val m = Regex("^(un chilometro|([\\d,]+) (metri|chilometri))").find(t) ?: return null; val v = if (m.groupValues[2].isEmpty()) 1000.0 else (m.groupValues[2].replace(',', '.').toDoubleOrNull() ?: return null) * if (m.groupValues[3] == "metri") 1 else 1000
        return "d" + distanze.minBy { Math.abs(Math.log(it / v)) } to t.substring(m.value.length).trimStart(',', ' ') }
    /** Le registrazioni che servono per una frase, oppure null se il pacchetto non può dirla. */
    fun chiavi(testo: String): List<String>? { val o = ArrayList<String>()
        for (f in testo.lowercase().replace('’', '\'').split(Regex("[.!]\\s*")).filter { it.isNotBlank() }) { var t = f.trim()
            if (Regex("^limite \\d+").containsMatchIn(t)) { if ("velox" !in o) o += "limite"; continue }
            val v = Regex("^autovelox( mobile segnalato)? tra ").find(t); if (v != null) { val d = distanza(t.substring(v.value.length)) ?: return null; o += listOf(if (v.groupValues[1].isEmpty()) "velox" else "mobile", "tra", d.first); continue }
            if (t.startsWith("prosegui per ")) { val d = distanza(t.substring(13)) ?: return null; o += listOf("per", d.first); continue }
            if (t.startsWith("tra ")) { val d = distanza(t.substring(4)) ?: return null; o += listOf("tra", d.first); t = d.second; if (t.isEmpty()) continue }
            for ((i, x) in t.split(", poi ").withIndex()) { val k = manovra(x) ?: return if (i > 0) o else null; if (i > 0) o += "poi"; o += k } }
        return o.ifEmpty { null } }

    // --- lettore: una registrazione dopo l'altra, senza buchi ---
    private val coda = ArrayDeque<File>(); private var suona: MediaPlayer? = null; private var poi: MediaPlayer? = null; private var fine: () -> Unit = {}
    val parla get() = suona != null
    /** Mette in coda la frase; falso se manca qualche registrazione, e allora parla la voce del telefono. */
    fun di(id: String, testo: String, finito: () -> Unit): Boolean { val l = (chiavi(testo) ?: return false).map { file(id, it) }; if (l.any { !it.exists() }) return false; synchronized(this) { fine = finito; coda += l; if (suona == null) avanti() }; return true }
    fun ascolta(id: String, k: String, finito: () -> Unit = {}) { zitto(); val f = file(id, k); if (f.exists()) synchronized(this) { fine = finito; coda += f; avanti() } else finito() }
    private fun prepara(f: File): MediaPlayer? = try { MediaPlayer().apply { setAudioAttributes(attr); audioSessionId = canale; setDataSource(f.path); prepare(); volume().let { setVolume(it, it) } } } catch (e: Exception) { android.util.Log.w("navigatore", "voce ${f.name}", e); null }
    @Synchronized private fun avanti() { val ora = poi ?: coda.removeFirstOrNull()?.let(::prepara); val pronta = poi != null; poi = null; suona = ora; if (ora == null) { if (coda.isNotEmpty()) avanti() else fine(); return }
        val dopo = coda.removeFirstOrNull()?.let(::prepara); poi = dopo; if (dopo != null) try { ora.setNextMediaPlayer(dopo) } catch (e: Exception) { /* parte alla fine di questa */ }
        ora.setOnCompletionListener { x -> x.release(); avanti() }; ora.setOnErrorListener { x, _, _ -> x.release(); avanti(); true }; if (!pronta) ora.start() }
    @Synchronized fun zitto() { coda.clear(); for (x in listOf(suona, poi)) try { x?.setOnCompletionListener(null); x?.release() } catch (e: Exception) { /* già chiuso */ }; suona = null; poi = null }

    // --- registrare la propria voce ---
    @Volatile var livello = 0f; private set
    @Volatile private var ferma = false
    fun basta() { ferma = true }
    /** Lenta: ascolta finché si smette di parlare e salva la frase. Falso se non si è sentito niente. */
    @SuppressLint("MissingPermission") fun registra(id: String, nome: String, k: String): Boolean { zitto(); val f = 24000; ferma = false; val min = AudioRecord.getMinBufferSize(f, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(4800)
        val r = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, f, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 2); if (r.state != AudioRecord.STATE_INITIALIZED) { r.release(); throw IOException("Il microfono è occupato da un'altra app.") }
        val tutto = ShortArray(f * 7); var n = 0; var sentito = 0; try { r.startRecording(); val b = ShortArray(1200)
            while (!ferma && n + b.size <= tutto.size) { val q = r.read(b, 0, b.size); if (q <= 0) break; var s = 0.0; for (i in 0 until q) { tutto[n + i] = b[i]; s += b[i] * b[i].toDouble() }; n += q; val l = Math.sqrt(s / q) / 32768; livello = l.toFloat(); if (l > 0.02) sentito = n; if (sentito > 0 && n - sentito > f * 0.9) break } } finally { try { r.stop() } catch (e: Exception) { /* già fermo */ }; r.release(); livello = 0f }
        val w = pulisci(tutto, n, f) ?: return false; val d = File(dir, id).apply { mkdirs() }; File(d, "voce.json").writeText(JSONObject().put("nome", nome.take(30)).put("nota", "Registrata da te").toString()); File(d, k).writeBytes(w); miei = leggi(); return true }

    companion object {
        private const val SEDE = "https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/voci/"
        private val ORD = listOf("prima", "seconda", "terza", "quarta", "quinta", "sesta")
        private val MANOVRE = listOf("svolta leggermente a sinistra" to "legg_sx", "svolta leggermente a destra" to "legg_dx", "svolta stretta a sinistra" to "str_sx", "svolta stretta a destra" to "str_dx", "svolta a sinistra" to "sx", "svolta a destra" to "dx", "mantieni la sinistra" to "tieni_sx", "mantieni la destra" to "tieni_dx", "fai inversione" to "inversione", "appena puoi" to "inversione", "entra nella rotatoria" to "rotatoria", "prendi l'uscita a destra" to "uscita_dx", "prendi l'uscita a sinistra" to "uscita_sx", "immettiti" to "immissione", "prendi il traghetto" to "traghetto", "sei arrivato" to "arrivo", "arriverai a destinazione" to "arriverai", "prosegui dritto" to "dritto", "parti" to "parti", "ricalcolo" to "ricalcolo")
        /** Toglie il silenzio, porta il volume alla stessa altezza delle altre voci; null se non si sente parlare. */
        fun pulisci(a: ShortArray, quanti: Int, f: Int): ByteArray? { val n = f / 100; val e = DoubleArray(quanti / n) { i -> var s = 0.0; for (j in i * n until (i + 1) * n) s += (a[j] / 32768.0).let { it * it }; Math.sqrt(s / n) }; if (e.size < 15) return null
            val o = e.sortedArray(); val fondo = o[(o.size * 0.15).toInt()]; val cima = o[(o.size * 0.97).toInt()]; val soglia = maxOf(0.006, fondo * 2.5, cima * 0.07); if (cima < 0.012 || cima < fondo * 3) return null
            var da = (0 until e.size - 1).firstOrNull { e[it] > soglia && e[it + 1] > soglia } ?: return null; var al = (e.size - 1 downTo 1).firstOrNull { e[it] > soglia && e[it - 1] > soglia } ?: return null; if ((al - da) * 0.01 < 0.12) return null
            da = (da * n - f * 3 / 100).coerceAtLeast(0); al = ((al + 1) * n + f * 6 / 100).coerceAtMost(quanti); val m = al - da; var q = 0.0; var picco = 0.0; for (i in da until al) { val x = a[i] / 32768.0; q += x * x; picco = maxOf(picco, Math.abs(x)) }
            val g = minOf(0.12 / Math.sqrt(q / m), 0.97 / picco); val b = ByteBuffer.allocate(44 + m * 2).order(ByteOrder.LITTLE_ENDIAN); b.put("RIFF".toByteArray()).putInt(36 + m * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(f).putInt(f * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(m * 2)
            val sf = f * 8 / 1000; for (i in 0 until m) b.putShort((a[da + i] * g * minOf(1.0, i / sf.toDouble(), (m - 1 - i) / sf.toDouble())).coerceIn(-32767.0, 32767.0).toInt().toShort()); return b.array() }
    }
}
