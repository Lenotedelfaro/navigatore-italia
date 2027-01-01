package it.navigatore.italia

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.navigatore.core.Geo
import it.navigatore.core.Route
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Un viaggio che un amico ha scelto di mostrare. */
class Viaggio(val meta: String, val percorso: String, @Volatile var lat: Double, @Volatile var lon: Double, val secondi: Double, val metri: Double, @Volatile var vel: Double = 0.0, @Volatile var fa: Double = 0.0, val giro: String = "") {
    /** Quando è arrivata l'ultima posizione. */
    @Volatile var avuto = SystemClock.elapsedRealtime()
    private val punti by lazy { Geo.decode(percorso, 1e6) }
    private val cum by lazy { DoubleArray(punti.size).also { c -> for (i in 1 until punti.size) c[i] = c[i - 1] + Geo.dist(punti[i - 1][0], punti[i - 1][1], punti[i][0], punti[i][1]) } }
    private var di = 0L; private var su = 0.0; private var lontano = 0.0; private var visto = -1.0
    /** Dov'è adesso l'amico: dall'ultima posizione si avanza lungo il suo percorso con la velocità che aveva. */
    @Synchronized fun adesso(): DoubleArray {
        if (punti.size < 2) return doubleArrayOf(lat, lon)
        if (di != avuto) { di = avuto; lontano = 1e9; for (i in 1 until punti.size) { val p = Geo.project(lat, lon, punti[i - 1][0], punti[i - 1][1], punti[i][0], punti[i][1]); if (p[1] < lontano) { lontano = p[1]; su = cum[i - 1] + (cum[i] - cum[i - 1]) * p[0] } } }
        if (lontano > 60) return doubleArrayOf(lat, lon)
        val at = (su + vel * (fa + (SystemClock.elapsedRealtime() - avuto) / 1000.0).coerceIn(0.0, 25.0)).coerceAtMost(cum.last()); val da = if (visto < 0) at else visto
        // il puntino non torna indietro per un piccolo errore di stima, e recupera con dolcezza
        visto = if (Math.abs(at - da) > 250) at else if (at < da) da else da + (at - da) * 0.6
        var i = 1; while (i < punti.size - 1 && cum[i] < visto) i++; val l = cum[i] - cum[i - 1]; val t = if (l > 0) ((visto - cum[i - 1]) / l).coerceIn(0.0, 1.0) else 0.0
        return doubleArrayOf(punti[i - 1][0] + (punti[i][0] - punti[i - 1][0]) * t, punti[i - 1][1] + (punti[i][1] - punti[i - 1][1]) * t)
    }
    /** Coordinate in formato GeoJSON. */
    val linea: String by lazy { Geo.decode(percorso, 1e6).joinToString(",", "[", "]") { "[${it[1]},${it[0]}]" } }
}
class Amico(val id: Int, val nome: String, val email: String, val mostro: Boolean, val viaggio: Viaggio?, val online: Boolean = false, val storico: Boolean = false, val foto: String = "")
/** Una persona iscritta al sito, trovata nell'elenco. stato: vuoto, amico, inviata o arrivata. */
class Iscritto(val id: Int, val nome: String, val email: String, val stato: String, val foto: String = "")
class Posto(val nome: String, val io: Boolean, val mese: Double, val totale: Double, val citta: Int, val paesi: Int, val foto: String = "", val pos: Int = -1, val id: Int = 0, val stato: String = "")

/** Il nome che compare al posto dell'email con l'accesso di prova. */
const val DI_PROVA = "Account di prova"
/** Utenza e amicizie, gestite dal sito: l'app chiede solo questi dati, il resto lo fa il telefono. */
class Amici(c: Context, private val sito: () -> String) {
    private val p = c.getSharedPreferences("amici", Context.MODE_PRIVATE)
    private var chiave by mutableStateOf(p.getString("chiave", "")!!)
    val iscritto get() = chiave.isNotEmpty()
    var codice by mutableStateOf(p.getString("codice", "")!!); private set
    var amici by mutableStateOf<List<Amico>>(emptyList()); private set
    var arrivate by mutableStateOf<List<Amico>>(emptyList()); private set
    var bloccati by mutableStateOf<List<Amico>>(emptyList()); private set
    /** Richieste già mostrate all'apertura: non si ripropongono da sole. */
    var viste by mutableStateOf(p.getStringSet("viste", emptySet())!!.toSet()); private set
    fun vista(id: Int) { viste = viste + "$id"; p.edit().putStringSet("viste", viste).apply() }
    var inviate by mutableStateOf(0); private set
    var gara by mutableStateOf(p.getBoolean("gara", false)); private set
    var presenza by mutableStateOf(true); private set
    /** Vero se la persona ha accettato elenco degli iscritti e viaggi condivisi. */
    var accordo by mutableStateOf(p.getBoolean("accordo", false)); private set
    var trovabile by mutableStateOf(true); private set
    /** Falso per chi si è iscritto prima della 2.0 e non ha ancora scelto separatamente foto e classifica. */
    var scelte by mutableStateOf(true); private set
    /** Dove stanno i viaggi conclusi: 0 solo qui, 1 anche nel profilo, 2 li vedono anche gli amici. */
    var storico by mutableIntStateOf(p.getInt("storico", 0)); private set
    fun scegliStorico(x: Int) { chiedi("preferenze", "storico" to x); storico = x; p.edit().putInt("storico", x).apply() }
    /** La mia foto accanto al nome: 1 sì, 0 no, -1 ancora da chiedere. */
    var mostrafoto by mutableIntStateOf(0); private set
    var letto by mutableStateOf(false); private set
    /** Quanti iscritti ha trovato l'ultima ricerca, -1 se il sito non lo dice. */
    var totale by mutableIntStateOf(-1); private set
    /** Lenta. Restituisce gli iscritti e se ce ne sono altri oltre a questi. */
    fun cerca(testo: String, da: Int = 0): Pair<List<Iscritto>, Boolean> { val j = chiedi("cerca", "testo" to testo, "da" to da); totale = j.optInt("totale", -1); val a = j.getJSONArray("iscritti"); return (0 until a.length()).map { val o = a.getJSONObject(it); Iscritto(o.getInt("id"), o.getString("nome"), o.optString("email"), o.optString("stato"), o.optString("foto")) } to j.optBoolean("altri") }
    var classifica by mutableStateOf<List<Posto>>(emptyList()); private set
    /** Vero se la persona compare nella classifica di tutti, non solo in quella degli amici. */
    var garaTutti by mutableStateOf(p.getBoolean("garatutti", false)); private set
    var tutti by mutableStateOf<List<Posto>?>(null); private set
    var posizione by mutableIntStateOf(0); private set
    var partecipanti by mutableIntStateOf(0); private set
    /** Lenta. Tutti gli iscritti, in testa chi ha fatto più chilometri; in fondo, con pos 0, chi non li mostra. */
    fun leggiTutti(mese: Boolean) { val j = chiedi("classifica", "tutti" to 1, "mese" to if (mese) 1 else 0); val a = j.getJSONArray("classifica"); posizione = j.optInt("posizione"); partecipanti = j.optInt("partecipanti")
        tutti = (0 until a.length()).map { val o = a.getJSONObject(it); Posto(o.getString("nome"), o.optBoolean("io"), o.optDouble("mese", 0.0), o.optDouble("totale", 0.0), 0, 0, o.optString("foto"), o.optInt("pos", -1), o.optInt("id"), o.optString("stato", if (o.has("id")) "" else "-")) } }
    /** Codice da mettere nel link d'invito: chi lo apre diventa subito amico. */
    fun link(): String = chiedi("link").getString("codice")
    fun leggiClassifica() { val a = chiedi("classifica").getJSONArray("classifica"); classifica = (0 until a.length()).map { val o = a.getJSONObject(it); Posto(o.getString("nome"), o.optBoolean("io"), o.optDouble("mese", 0.0), o.optDouble("totale", 0.0), o.optInt("citta"), o.optInt("paesi"), o.optString("foto")) } }
    private fun tieni(k: String, cod: String = codice) { chiave = k; codice = cod; p.edit().putString("chiave", k).putString("codice", cod).apply() }

    /** Lenta: da chiamare fuori dal filo principale. */
    fun chiedi(azione: String, vararg d: Pair<String, Any>): JSONObject {
        val o = JSONObject().put("azione", azione).put("chiave", chiave); d.forEach { o.put(it.first, it.second) }
        val h = try { (URL(sito() + "api.php").openConnection() as HttpURLConnection).apply { connectTimeout = 8000; readTimeout = 15000; doOutput = true; setRequestProperty("Content-Type", "application/json"); outputStream.use { it.write(o.toString().toByteArray()) }; responseCode } } catch (e: IOException) { throw IOException("Il sito non è raggiungibile.") }
        try {
            val t = (if (h.responseCode < 400) h.inputStream else h.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            val j = try { JSONObject(t) } catch (e: Exception) { throw IOException("Il servizio amicizie non è ancora attivo sul sito.") }
            if (h.responseCode == 401 && azione != "entra") svuota()
            if (h.responseCode >= 400) throw IOException(j.optString("errore", "Il sito risponde con un errore."))
            return j
        } finally { h.disconnect() }
    }
    /** [scelte]: che cosa ha accettato la persona; vuoto se vuole solo entrare. */
    fun entra(gettone: String, scelte: List<Pair<String, Any>> = emptyList()) { val r = chiedi("entra", "gettone" to gettone, *scelte.toTypedArray()); tieni(r.getString("chiave"), r.getJSONObject("io").getString("codice")) }
    /** L'accesso di prova, per chi controlla l'app: il sito risponde con persone inventate, da un archivio a parte. */
    fun entraProva(utente: String, password: String) { val r = chiedi("entra_prova", "utente" to utente, "password" to password); tieni(r.getString("chiave"), r.getJSONObject("io").getString("codice")) }
    val diProva get() = chiave.startsWith("prova")
    fun aggiorna() {
        if (!iscritto) return
        val j = chiedi("elenco", "presente" to 1); fun <T> JSONArray.lista(f: (JSONObject) -> T) = (0 until length()).map { f(getJSONObject(it)) }
        val f = { o: JSONObject -> val v = o.optJSONObject("viaggio"); val q = v?.optJSONObject("posto"); Amico(o.getInt("id"), o.getString("nome"), o.optString("email"), o.optBoolean("mostro"), if (v != null && q != null) Viaggio(v.getString("meta"), v.getString("percorso"), q.getDouble("lat"), q.getDouble("lon"), q.optDouble("secondi", 0.0), q.optDouble("metri", 0.0), q.optDouble("vel", 0.0), v.optDouble("fa", 0.0), v.optString("giro")) else null, o.optBoolean("online"), o.optBoolean("storico"), o.optString("foto")) }
        val io = j.getJSONObject("io"); gara = io.optBoolean("gara"); garaTutti = io.optBoolean("garatutti"); presenza = io.optBoolean("presenza", true); accordo = io.optBoolean("accordo"); trovabile = io.optBoolean("trovabile", true); scelte = io.optBoolean("scelte", true); storico = io.optInt("storico"); mostrafoto = io.optInt("mostrafoto", 0); letto = true; p.edit().putBoolean("gara", gara).putBoolean("garatutti", garaTutti).putBoolean("accordo", accordo).putInt("storico", storico).apply()
        tieni(chiave, io.getString("codice")); amici = j.getJSONArray("amici").lista(f); arrivate = j.getJSONArray("arrivate").lista(f); bloccati = j.getJSONArray("bloccati").lista(f); inviate = j.optInt("inviate")
    }
    fun svuota() { tieni("", ""); classifica = emptyList(); tutti = null; gara = false; garaTutti = false; accordo = false; letto = false; storico = 0; p.edit().remove("storico").remove("accordo").remove("gara").remove("garatutti").apply(); amici = emptyList(); arrivate = emptyList(); bloccati = emptyList(); inviate = 0; ultimo = 0 }

    // --- il mio viaggio ---
    private var ultimo = 0L
    val mostrato get() = ultimo != 0L
    /** Vero se un amico ha la mappa aperta: la posizione si manda più spesso. */
    @Volatile private var guardato = true
    fun daInviare() = SystemClock.elapsedRealtime() - ultimo > if (guardato) 4_500 else 15_000
    /** Lenta. Solo le posizioni degli amici in viaggio; vero se qualcuno è partito, arrivato o ha cambiato strada. */
    fun segui(): Boolean { val a = chiedi("segui").getJSONArray("viaggi"); val per = HashMap<Int, JSONObject>(); for (i in 0 until a.length()) a.getJSONObject(i).let { per[it.getInt("id")] = it }; var cambia = false
        for (x in amici) { val v = x.viaggio; val n = per.remove(x.id); if (v == null && n == null) continue; if (v == null || n == null || n.optString("giro") != v.giro) { cambia = true; continue }
            val q = n.getJSONObject("posto"); synchronized(v) { v.lat = q.getDouble("lat"); v.lon = q.getDouble("lon"); v.vel = q.optDouble("vel", 0.0); v.fa = n.optDouble("fa", 0.0); v.avuto = SystemClock.elapsedRealtime() } }
        return cambia || per.isNotEmpty() }
    /** Invia percorso e posizione; restituisce quanti amici lo vedono, oppure -1 se era solo un aggiornamento. */
    fun invia(r: Route?, meta: Luogo, modo: String, lat: Double, lon: Double, dir: Double, secondi: Double, metri: Double, vel: Double): Int {
        val nuovo = r != null; ultimo = SystemClock.elapsedRealtime(); val q = arrayOf<Pair<String, Any>>("lat" to lat, "lon" to lon, "dir" to dir, "secondi" to secondi, "metri" to metri, "vel" to Math.round(vel * 10) / 10.0)
        if (!nuovo) { guardato = chiedi("posizione", *q).optBoolean("guarda"); return -1 }
        return chiedi("viaggio", *q, "meta" to meta.nome, "mlat" to meta.lat, "mlon" to meta.lon, "modo" to modo, "percorso" to comprimi(r!!)).optInt("amici")
    }
    fun fine() { ultimo = 0; chiedi("fine") }

    companion object {
        /** Percorso alleggerito: bastano poche centinaia di punti per mostrarlo a un amico. */
        fun comprimi(r: Route, max: Int = 300): String {
            val passo = r.meters / (max - 2); var ult = -1e9; val s = StringBuilder(); var la = 0L; var lo = 0L
            fun w(x: Long) { var v = if (x < 0) (x shl 1).inv() else x shl 1; while (v >= 32) { s.append(((32 or (v and 31).toInt()) + 63).toChar()); v = v shr 5 }; s.append((v.toInt() + 63).toChar()) }
            for (i in 0 until r.size()) { if (r.cum[i] - ult < passo && i != r.size() - 1) continue; ult = r.cum[i]; val a = Math.round(r.lat[i] * 1e6); val b = Math.round(r.lon[i] * 1e6); w(a - la); w(b - lo); la = a; lo = b }
            return s.toString()
        }
    }
}
