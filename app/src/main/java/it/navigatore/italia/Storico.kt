package it.navigatore.italia

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.navigatore.core.Geo
import it.navigatore.core.Json
import it.navigatore.core.Registro
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Un viaggio concluso. [da] e [a] sono nomi di luoghi; [inviato] vale se è già sul sito. */
class Fatto(val id: String, val modo: String, val inizio: Long, val fine: Long, val metri: Double, val secondi: Double, val massima: Int, val da: String, val a: String, val comuneDa: String, val comuneA: String, val linea: String, val inviato: Boolean = false) {
    val punti: List<DoubleArray> by lazy { try { Geo.decode(linea, 1e5) } catch (e: Exception) { emptyList() } }
    val media get() = if (secondi > 60) metri / secondi * 3.6 else 0.0
    fun json(): JSONObject = JSONObject().put("id", id).put("m", modo).put("i", inizio).put("f", fine).put("k", Math.round(metri)).put("s", Math.round(secondi)).put("x", massima).put("da", da).put("a", a).put("ca", comuneDa).put("cb", comuneA).put("p", linea)
    companion object { fun leggi(o: JSONObject, inviato: Boolean = o.optBoolean("u")) = Fatto(o.getString("id"), o.optString("m", "auto"), o.getLong("i"), o.getLong("f"), o.optDouble("k", 0.0), o.optDouble("s", 0.0), o.optInt("x"), o.optString("da"), o.optString("a"), o.optString("ca"), o.optString("cb"), o.optString("p"), inviato) }
}

private const val IGNOTO = "Punto sulla mappa"
/** I viaggi di almeno un chilometro. Restano sul telefono; sul sito vanno solo se la persona lo sceglie. */
class Storico(c: Context, private val memoria: Memoria, private val diario: Diario, private val amici: Amici, private val ricerca: Ricerca) {
    private val file = File(c.filesDir, "storico.json"); private val inCorso = File(c.filesDir, "viaggio.json")
    var viaggi by mutableStateOf<List<Fatto>>(emptyList()); private set
    private val registro = Registro(); private var salvato = 0L
    /** Quando è cominciato il viaggio in corso, in secondi; null se si è fermi. */
    val inizio: Long? get() = registro.ora?.inizio
    /** Viaggi cancellati quando il sito non rispondeva. */
    private var daTogliere = HashSet<String>()
    /** Per la copia su Drive: i viaggi cancellati, con il momento in secondi, e quando si è cancellato tutto. */
    private var via = HashMap<String, Long>(); private var vuoto = 0L; private var giro = 0
    private fun adesso() = System.currentTimeMillis() / 1000

    /** Lento: legge i viaggi salvati e riprende quello interrotto, se l'app si è chiusa a metà strada. */
    @Synchronized fun apri() {
        try { val j = JSONObject(file.readText()); val a = j.getJSONArray("viaggi"); viaggi = (0 until a.length()).mapNotNull { try { Fatto.leggi(a.getJSONObject(it)) } catch (e: Exception) { null } }; j.optJSONArray("tolti")?.let { t -> for (i in 0 until t.length()) daTogliere += t.getString(i) }; j.optJSONObject("via")?.let { o -> o.keys().forEach { k -> via[k] = o.optLong(k) } }; vuoto = j.optLong("vuoto") } catch (e: Exception) { /* primo avvio */ }
        try { val j = JSONObject(inCorso.readText()); registro.ora = Registro.Traccia().apply { modo = j.getString("m"); inizio = j.getLong("i"); fine = j.getLong("f"); metri = j.getDouble("k"); secondi = j.getDouble("s"); massima = j.getDouble("x"); punti.addAll(Geo.decode(j.getString("p"), 1e5)) }; inCorso.delete() } catch (e: Exception) { /* nessun viaggio a metà */ }
    }
    @Synchronized private fun salva() { giro++; try { val t = File(file.path + ".nuovo"); t.writeText(JSONObject().put("viaggi", JSONArray(viaggi.map { it.json().put("u", it.inviato) })).put("tolti", JSONArray(daTogliere)).put("via", JSONObject(via as Map<*, *>)).put("vuoto", vuoto).toString()); t.renameTo(file) } catch (e: Exception) { /* si riprova al prossimo viaggio */ } }
    @Synchronized fun metti() { val o = registro.ora ?: run { inCorso.delete(); return }; salvato = System.currentTimeMillis(); try { inCorso.writeText(JSONObject().put("m", o.modo).put("i", o.inizio).put("f", o.fine).put("k", o.metri).put("s", o.secondi).put("x", o.massima).put("p", Registro.comprimi(o.punti)).toString()) } catch (e: Exception) { /* pazienza */ } }

    /** Un tratto percorso. Restituisce il viaggio di prima, se è finito: va passato ad [aggiungi]. */
    @Synchronized fun passo(lat: Double, lon: Double, metri: Double, secondi: Double, v: Double, modo: String): Registro.Traccia? { val prima = registro.passo(lat, lon, metri, secondi, v, System.currentTimeMillis() / 1000, modo); if (System.currentTimeMillis() - salvato > 30_000) metti(); return prima }
    /** Arrivo a destinazione: il viaggio finisce qui. */
    @Synchronized fun chiudi(): Registro.Traccia? { inCorso.delete(); return registro.chiudi() }
    /** Da chiamare ogni tanto: chiude il viaggio di chi si è fermato. */
    @Synchronized fun controlla(): Registro.Traccia? = if (registro.scaduto(System.currentTimeMillis() / 1000)) chiudi() else null

    /** Lento: cerca il nome dei luoghi e conserva il viaggio. */
    fun aggiungi(t: Registro.Traccia, meta: Luogo?, fatto: (Fatto) -> Unit = {}) {
        val s = Registro.semplifica(t.punti, 200); val p = s.first(); val q = s.last(); val c1 = diario.nomeComune(p[0], p[1]); val c2 = diario.nomeComune(q[0], q[1])
        val f = Fatto(ByteArray(6).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }, t.modo, t.inizio, t.fine, t.metri, t.secondi, (t.massima * 3.6).toInt(), noto(p[0], p[1], null).ifEmpty { c1.ifEmpty { IGNOTO } }, noto(q[0], q[1], meta).ifEmpty { c2.ifEmpty { IGNOTO } }, c1, c2, Registro.comprimi(s))
        synchronized(this) { viaggi = (listOf(f) + viaggi).sortedByDescending { it.inizio }.take(1000); salva() }; fatto(f)
        // il viaggio è già al sicuro: la via arriva dopo, se c'è rete
        fun via(la: Double, lo: Double, c: String) = try { ricerca.via(la, lo).let { v -> if (v.isEmpty()) "" else listOf(v, c).filter { it.isNotEmpty() }.joinToString(", ") } } catch (e: Exception) { "" }
        val da = if (noto(p[0], p[1], null).isEmpty()) via(p[0], p[1], c1) else ""; val a = if (noto(q[0], q[1], meta).isEmpty()) via(q[0], q[1], c2) else ""
        if (da.isNotEmpty() || a.isNotEmpty()) synchronized(this) { viaggi = viaggi.map { if (it.id == f.id) Fatto.leggi(it.json().put("da", da.ifEmpty { it.da }).put("a", a.ifEmpty { it.a }), it.inviato) else it }; salva() }
    }
    /** Casa, un preferito o la destinazione scelta; vuoto se non è un luogo conosciuto. */
    private fun noto(la: Double, lo: Double, meta: Luogo?): String {
        memoria.preferiti.firstOrNull { Geo.dist(la, lo, it.a, it.o) < 150 }?.let { return it.luogo().nome }
        return if (meta != null && Geo.dist(la, lo, meta.lat, meta.lon) < 400 && meta.nome != IGNOTO) meta.nome else ""
    }
    /** Viaggi arrivati da un file: si aggiungono quelli che non ci sono. Dice quanti sono. */
    fun riprendi(l: List<JSONObject>): Int = synchronized(this) { val ho = viaggi.map { it.id }.toHashSet(); val nuovi = l.mapNotNull { try { Fatto.leggi(it, false) } catch (e: Exception) { null } }.filter { it.id.isNotEmpty() && ho.add(it.id) }; if (nuovi.isNotEmpty()) { viaggi = (viaggi + nuovi).sortedByDescending { it.inizio }.take(1000); salva() }; nuovi.size }
    fun togli(f: Fatto) { synchronized(this) { viaggi = viaggi.filter { it.id != f.id }; if (f.inviato) daTogliere += f.id; via[f.id] = adesso(); salva() } }
    fun svuota() { synchronized(this) { daTogliere += viaggi.filter { it.inviato }.map { it.id }; viaggi = emptyList(); via.clear(); vuoto = adesso(); salva() } }

    /** Lento. Questo telefono dimentica i viaggi; sul sito e su Drive restano dove sono, quindi non risultano cancellati. */
    @Synchronized fun dimentica() { inCorso.delete(); registro.ora = null; viaggi = emptyList(); daTogliere.clear(); via.clear(); vuoto = 0; salva() }

    // --- sito ---
    /** Lento: manda i viaggi nuovi, toglie quelli cancellati e prende quelli fatti con altri dispositivi. */
    fun sincronizza() {
        if (!amici.iscritto || amici.diProva) return
        if (amici.storico < 1) { if (amici.letto && viaggi.any { it.inviato }) soloQui(); return } // spento da un altro telefono: qui i viaggi restano, e se si riaccende si rimandano
        if (daTogliere.isNotEmpty()) { val l = daTogliere.toList(); l.chunked(200).forEach { amici.chiedi("storico_togli", "ids" to JSONArray(it)) }; synchronized(this) { daTogliere.removeAll(l.toSet()); salva() } }
        val nuovi = viaggi.filter { !it.inviato }.take(600); var r: JSONObject? = null
        nuovi.chunked(20).ifEmpty { listOf(emptyList()) }.forEach { g -> r = amici.chiedi("storico_manda", "viaggi" to JSONArray(g.map { it.json() })) }
        val j = r ?: return; val a = j.getJSONArray("ids"); val la = (0 until a.length()).map { a.getString(it) }.toSet(); val dal = j.optLong("dal")
        synchronized(this) { val mandati = nuovi.map { it.id }.toSet(); viaggi = viaggi.map { if (it.id in mandati) Fatto.leggi(it.json(), true) else it }.filter { val resta = !it.inviato || it.id in la || it.inizio <= dal || it.inizio < adesso() - 390L * 86400; if (!resta) via[it.id] = adesso(); resta }; salva() }
        if ((la - viaggi.map { it.id }.toSet()).isNotEmpty()) { var prima = Long.MAX_VALUE; for (k in 0 until 15) { val (l, altri) = leggi(0, prima); synchronized(this) { val ho = viaggi.map { it.id }.toSet(); viaggi = (viaggi + l.filter { it.id !in ho && it.id !in daTogliere }).sortedByDescending { it.inizio }.take(1000) }; if (!altri || l.isEmpty()) break; prima = l.last().inizio }; salva() }
    }
    /** Lento: una pagina di viaggi, miei o di un amico, e se ce ne sono altri. */
    fun leggi(di: Int, prima: Long): Pair<List<Fatto>, Boolean> { val j = if (prima == Long.MAX_VALUE) amici.chiedi("storico", "di" to di) else amici.chiedi("storico", "di" to di, "prima" to prima); val a = j.getJSONArray("viaggi"); return List(a.length()) { Fatto.leggi(a.getJSONObject(it), true) } to j.optBoolean("altri") }
    /** Più nessun viaggio è sul sito: lo si è scelto. */
    fun soloQui() { synchronized(this) { viaggi = viaggi.map { Fatto.leggi(it.json(), false) }; daTogliere.clear(); salva() } }
    // --- copia su Google Drive ---
    /** I viaggi per la copia, e a che punto si era: serve a [daCopia]. */
    @Synchronized fun perCopia(): Pair<Int, Map<String, Any?>> = giro to mapOf("vuoto" to vuoto, "tolti" to HashMap<String, Any?>(via), "viaggi" to viaggi.map { mapOf("id" to it.id, "m" to it.modo, "i" to it.inizio, "f" to it.fine, "k" to it.metri, "s" to it.secondi, "x" to it.massima, "da" to it.da, "a" to it.a, "ca" to it.comuneDa, "cb" to it.comuneA, "p" to it.linea) })
    /** Mette al suo posto la copia già unita. Falso se nel frattempo qui è cambiato qualcosa: allora si unisce di nuovo. */
    @Synchronized fun daCopia(c: Map<String, Any?>, da: Int): Boolean {
        if (da != giro) return false; val qui = viaggi.associateBy { it.id }; val t = Json.obj(c["tolti"]); val v0 = Json.num(c["vuoto"], 0.0).toLong()
        daTogliere += viaggi.filter { it.inviato && (it.id in t || it.fine <= v0) }.map { it.id } // cancellati su un altro dispositivo: si tolgono anche dal sito
        viaggi = Json.arr(c["viaggi"]).map { Json.obj(it) }.map { x ->
            val n = { k: String -> Json.num(x[k], 0.0) }; val s = { k: String -> x[k] as? String ?: "" }; val id = s("id"); qui[id]?.takeIf { it.da == s("da") && it.a == s("a") } ?: Fatto(id, s("m"), n("i").toLong(), n("f").toLong(), n("k"), n("s"), n("x").toInt(), s("da"), s("a"), s("ca"), s("cb"), s("p"), qui[id]?.inviato ?: false) }
        via = HashMap(t.mapValues { Json.num(it.value, 0.0).toLong() }); vuoto = v0; salva(); return true
    }
    /** Usato solo per le prove automatiche nell'emulatore. */
    fun esempio() { val g = System.currentTimeMillis() / 1000; viaggi = listOf(Fatto("aaaaaaaaaaaa", "auto", g - 7200, g - 5400, 18400.0, 1560.0, 92, "Casa", "Fiera di Bologna", "Casalecchio di Reno", "Bologna", Registro.comprimi(listOf(doubleArrayOf(44.4756, 11.2756), doubleArrayOf(44.4922, 11.31), doubleArrayOf(44.505, 11.342), doubleArrayOf(44.51, 11.36)))), Fatto("bbbbbbbbbbbb", "piedi", g - 90000, g - 87900, 1900.0, 1700.0, 6, "Via Rizzoli, Bologna", "Giardini Margherita", "Bologna", "Bologna", Registro.comprimi(listOf(doubleArrayOf(44.4943, 11.3456), doubleArrayOf(44.489, 11.35), doubleArrayOf(44.4823, 11.3536)))), Fatto("cccccccccccc", "moto", g - 200000, g - 193000, 84200.0, 5300.0, 104, "Bologna", "Passo della Futa", "Bologna", "Firenzuola", Registro.comprimi(listOf(doubleArrayOf(44.4949, 11.3426), doubleArrayOf(44.35, 11.33), doubleArrayOf(44.0958, 11.2781))))) }
}
