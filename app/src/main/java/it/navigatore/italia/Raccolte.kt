package it.navigatore.italia

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import it.navigatore.core.Aperture
import it.navigatore.core.Geo
import it.navigatore.core.Http
import it.navigatore.core.Vietate
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** I carburanti di cui si mostra il prezzo. */
val CARBURANTI = listOf("Benzina", "Diesel", "GPL", "Metano")

/** Un distributore con i prezzi comunicati al Ministero, in euro; zero se manca. */
class Benzinaio(val nome: String, val lat: Double, val lon: Double, val prezzi: DoubleArray, val servito: Int, val giorno: Int, val autostrada: Boolean) {
    /** Data dell'ultima comunicazione, per esempio 25/12. */
    val data: String get() { val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")); c.set(2026, 0, 1, 12, 0); c.add(Calendar.DAY_OF_YEAR, giorno); return "%d/%d".format(c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1) }
    fun scritta(k: Int) = if (prezzi[k] <= 0) "" else CARBURANTI[k] + " " + euro(prezzi[k]) + if (servito shr k and 1 == 1) " servito" else ""
    val righe: List<String> get() = (0..3).map(::scritta).filter { it.isNotEmpty() }
    fun luogo() = Luogo(nome, "", lat, lon, "benzinaio")
}
fun euro(x: Double) = String.format(Locale.ITALY, "%.3f", x)
class Farmacia(val nome: String, val lat: Double, val lon: Double, val orari: String, val telefono: String, val via: String, val turno: Boolean = false) {
    fun stato(c: Calendar = Calendar.getInstance(ROMA)) = if (turno) Aperture.APERTO else Aperture.stato(orari, c)
    /** Che cosa si sa dell'apertura, in parole. */
    fun detto(c: Calendar = Calendar.getInstance(ROMA)): String = when { turno -> "Di turno oggi"; Aperture.sempre(orari) -> "Aperta 24 ore"
        stato(c) == Aperture.APERTO -> Aperture.chiude(orari, c).let { if (it.isEmpty()) "Aperta adesso" else "Aperta fino alle $it" }; stato(c) == Aperture.CHIUSO -> "Chiusa adesso"; else -> "Orari non indicati" }
    fun luogo() = Luogo(nome, via, lat, lon, "farmacia")
    companion object { val ROMA: TimeZone = TimeZone.getTimeZone("Europe/Rome") }
}

/** Prezzi, farmacie, autovelox e aree di servizio di tutta Italia: si scaricano dal sito e poi funzionano senza rete. */
class Raccolte(c: Context, private val sito: () -> String) {
    private val dir = File(c.filesDir, "raccolte").apply { mkdirs() }
    /** Cambia quando arrivano dati nuovi. */
    var versione by mutableIntStateOf(0); private set
    var benzinai: List<Benzinaio> = emptyList(); private set
    var farmacie: List<Farmacia> = emptyList(); private set
    /** Latitudine, longitudine e limite, zero se non è scritto. */
    var velox: Array<DoubleArray> = emptyArray(); private set
    var aree: Array<DoubleArray> = emptyArray(); private set
    var nomiAree: List<String> = emptyList(); private set
    /** Scalinate, vie pedonali e strade chiuse: auto e moto non devono passarci. */
    var vietate: Vietate? = null; private set
    /** Tratti segnalati dagli iscritti: sei coordinate ognuno. */
    var chiuse: List<DoubleArray> = emptyList(); private set

    /** Lento. Legge quello che è già sul telefono. */
    @Synchronized fun apri() {
        fun leggi(n: String, fai: (JSONObject) -> Unit) { val f = File(dir, n); if (f.exists()) try { fai(JSONObject(f.readText())) } catch (e: Exception) { f.delete() } }
        leggi("prezzi.json") { j -> val m = j.getJSONArray("marche"); val a = j.getJSONArray("benzinai")
            benzinai = List(a.length()) { i -> val x = a.getJSONArray(i); var s = 0; val p = DoubleArray(4) { k -> val v = x.getInt(3 + k); if (v < 0) s = s or (1 shl k); Math.abs(v) / 1000.0 }; Benzinaio(m.getString(x.getInt(2)), x.getDouble(0), x.getDouble(1), p, s, x.getInt(7), x.getInt(8) == 1) } }
        leggi("strada.json") { j -> velox = righe(j.getJSONArray("velox"), 3); val a = j.getJSONArray("aree"); aree = righe(a, 2); nomiAree = List(a.length()) { a.getJSONArray(it).getString(2) } }
        leggi("farmacie.json") { j -> val a = j.getJSONArray("farmacie"); farmacie = List(a.length()) { i -> val x = a.getJSONArray(i); Farmacia(x.getString(2), x.getDouble(0), x.getDouble(1), x.optString(3), x.optString(4), x.optString(5)) } }
        leggi("turni.json") { j -> val a = j.getJSONArray("turni"); val ora = System.currentTimeMillis() / 1000
            // chi è di turno vince sull'orario normale
            val t = (0 until a.length()).map { a.getJSONArray(it) }.filter { it.getLong(5) <= ora && ora < it.getLong(6) }.map { Farmacia(it.getString(2), it.getDouble(0), it.getDouble(1), "", it.optString(3), it.optString(4), true) }
            farmacie = farmacie.filter { f -> t.none { Geo.dist(f.lat, f.lon, it.lat, it.lon) < 80 } } + t }
        File(dir, "vietate.bin").let { f -> if (f.exists()) try { vietate = Vietate(f.readBytes()) } catch (e: Exception) { f.delete() } }
        leggi("chiuse.json") { j -> val a = j.getJSONArray("chiuse"); chiuse = righe(a, 6).toList() }
        versione++
    }
    private fun righe(a: JSONArray, n: Int) = Array(a.length()) { i -> val x = a.getJSONArray(i); DoubleArray(n) { x.getDouble(it) } }

    /** Lento. Rinnova i prezzi e i turni ogni mezza giornata, il resto ogni settimana. */
    fun aggiorna() {
        var nuovi = false
        for ((n, ore) in listOf("prezzi.json" to 12, "turni.json" to 6, "strada.json" to 168, "farmacie.json" to 168)) {
            val f = File(dir, n); if (f.exists() && System.currentTimeMillis() - f.lastModified() < ore * 3600_000L) continue
            for (u in listOf(sito() + "api.php?dati=$n", "https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/dati/$n")) try {
                val t = Http.get(u, 25_000); JSONObject(t).getLong("quando"); val x = File(dir, "$n.nuovo"); x.writeText(t); x.renameTo(f); nuovi = true; break
            } catch (e: Exception) { android.util.Log.i("navigatore", "raccolta $n: ${e.message}") }
        }
        val v = File(dir, "vietate.bin"); if (!v.exists() || System.currentTimeMillis() - v.lastModified() > 168 * 3600_000L)
            for (u in listOf(sito() + "api.php?dati=vietate.bin", "https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/dati/vietate.bin", "https://cdn.jsdelivr.net/gh/Lenotedelfaro/navigatore-italia@dati/vietate.bin")) try {
                val b = Http.file(u, 40_000); Vietate(b); val x = File(dir, "vietate.bin.nuovo"); x.writeBytes(b); x.renameTo(v); nuovi = true; break
            } catch (e: Exception) { android.util.Log.i("navigatore", "strade chiuse: ${e.message}") }
        val ch = File(dir, "chiuse.json"); if (!ch.exists() || System.currentTimeMillis() - ch.lastModified() > 12 * 3600_000L) try { val t = Http.post(sito() + "api.php", "{\"azione\":\"chiuse\"}", 15_000); JSONObject(t).getJSONArray("chiuse"); ch.writeText(t); nuovi = true } catch (e: Exception) { /* il sito non risponde: si riprova alla prossima apertura */ }
        if (nuovi) apri()
    }

    // --- sulla mappa ---
    private fun <X> intorno(l: List<X>, la: Double, lo: Double, raggio: Double, max: Int, p: (X) -> Pair<Double, Double>): List<X> {
        val dla = raggio / 111_000; val dlo = dla / Math.cos(Math.toRadians(la)); val o = ArrayList<Pair<Double, X>>()
        for (x in l) { val (a, b) = p(x); if (Math.abs(a - la) < dla && Math.abs(b - lo) < dlo) o += Geo.dist(la, lo, a, b) to x }
        return o.sortedBy { it.first }.take(max).map { it.second }
    }
    fun benzinaiVicini(la: Double, lo: Double, raggio: Double, max: Int) = intorno(benzinai, la, lo, raggio, max) { it.lat to it.lon }
    fun farmacieVicine(la: Double, lo: Double, raggio: Double, max: Int) = intorno(farmacie, la, lo, raggio, max) { it.lat to it.lon }
    fun benzinaioIn(la: Double, lo: Double) = benzinaiVicini(la, lo, 60.0, 1).firstOrNull()
    fun farmaciaIn(la: Double, lo: Double) = farmacieVicine(la, lo, 40.0, 1).firstOrNull()

    /** Simboli da disegnare intorno a un punto, in formato GeoJSON. */
    fun disegnaBenzinai(la: Double, lo: Double, raggio: Double, mio: Int): String = insieme(benzinaiVicini(la, lo, raggio, 220).map { b ->
        punto(b.lat, b.lon, JSONObject().put("name", b.nome).put("breve", if (b.prezzi[mio] > 0) euro(b.prezzi[mio]) else "").put("tutti", b.righe.joinToString("\n")).put("ordine", if (b.prezzi[mio] > 0) b.prezzi[mio] else 9.0)) })
    fun disegnaFarmacie(la: Double, lo: Double, raggio: Double): String { val c = Calendar.getInstance(Farmacia.ROMA); val sera = Aperture.fuoriOrario(c)
        return insieme(farmacieVicine(la, lo, raggio, 260).map { f -> val s = f.stato(c); val acceso = sera && s == Aperture.APERTO
            punto(f.lat, f.lon, JSONObject().put("name", f.nome).put("icona", if (acceso) "farmacia-accesa" else "farmacia").put("accesa", acceso).put("spenta", sera && !acceso).put("ordine", if (acceso) 0 else 1).put("nota", if (acceso) f.detto(c) else "")) }) }
    private fun insieme(l: List<String>) = """{"type":"FeatureCollection","features":[${l.joinToString(",")}]}"""
    private fun punto(la: Double, lo: Double, p: JSONObject) = """{"type":"Feature","properties":$p,"geometry":{"type":"Point","coordinates":[$lo,$la]}}"""
}
