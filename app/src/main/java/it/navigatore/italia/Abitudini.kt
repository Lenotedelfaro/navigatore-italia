package it.navigatore.italia

import android.content.Context
import it.navigatore.core.Strade
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.Calendar

/** Un locale o un distributore scelto dagli iscritti: quante persone diverse e quante visite. */
class Scelto(val tipo: String, val lat: Double, val lon: Double, val persone: Int, val visite: Int)

/** Le velocità e i luoghi imparati dai propri viaggi in tutta Italia, e quelli comuni raccolti dal sito. */
class Abitudini(c: Context, private val m: Memoria, private val amici: Amici) {
    val strade = Strade()
    /** Chi prova l'app con l'accesso di prova non insegna niente agli altri. */
    private val vale get() = amici.iscritto && !amici.diProva
    private val mio = File(c.filesDir, "strade2.bin"); private val vecchio = File(c.filesDir, "strade.bin"); private val zone = File(c.filesDir, "imparate").apply { mkdirs() }; private val coda = File(c.filesDir, "strade-coda2.json"); private val visite = File(c.filesDir, "visite.json")
    private class Voce(var n: Int, var metri: Double, var secondi: Double, var giorno: Int)
    private val mie = HashMap<Long, Voce>()
    /** Tratti conosciuti: i miei e quelli di tutti. */
    var miei = 0; private set
    var comuni = 0; private set
    @Volatile var scelti: List<Scelto> = emptyList(); private set
    private fun oggi() = (System.currentTimeMillis() / 86_400_000).toInt()

    /** Lento: all'apertura dell'app. */
    @Synchronized fun apri() {
        fun leggi(f: File, k: (Long) -> Long) = try { DataInputStream(f.inputStream().buffered()).use { d -> repeat(d.readInt()) { val q = k(d.readLong()); mie[q] = Voce(d.readInt(), d.readFloat().toDouble(), d.readFloat().toDouble(), d.readInt()) } } } catch (e: Exception) { mie.clear() }
        if (mio.exists()) leggi(mio) { it } else if (vecchio.exists()) { leggi(vecchio) { Strade.chiave(Strade.daVecchia((it / 16).toInt()), (it % 16).toInt()) }; if (mie.isNotEmpty()) scrivi(); vecchio.delete() }
        usa(); leggiComuni()
    }
    private fun scrivi() = try { val f = File(mio.path + ".nuovo"); DataOutputStream(f.outputStream().buffered()).use { d -> d.writeInt(mie.size); mie.forEach { (k, v) -> d.writeLong(k); d.writeInt(v.n); d.writeFloat(v.metri.toFloat()); d.writeFloat(v.secondi.toFloat()); d.writeInt(v.giorno) } }; f.renameTo(mio) } catch (e: Exception) { false }
    private fun usa() { strade.mie(HashMap(mie.mapValues { Strade.Media(it.value.n, it.value.metri, it.value.secondi) })); miei = mie.size }
    private fun leggiComuni() { val h = HashMap<Long, Strade.Media>(); val l = ArrayList<Scelto>()
        for (f in zone.listFiles() ?: emptyArray()) try { if (System.currentTimeMillis() - f.lastModified() > 30L * 86_400_000) { f.delete(); continue }; val j = JSONObject(f.readText()); val a = j.getJSONArray("strade")
            for (i in 0 until a.length()) { val x = a.getJSONArray(i); h[Strade.chiave(x.getInt(0), x.getInt(1))] = Strade.Media(x.getInt(2), x.getDouble(3), x.getDouble(4)) }
            val b = j.getJSONArray("posti"); for (i in 0 until b.length()) { val x = b.getJSONArray(i); l += Scelto(x.getString(0), x.getDouble(1), x.getDouble(2), x.getInt(3), x.getInt(4)) } } catch (e: Exception) { f.delete() }
        strade.comuni(h); comuni = h.size; scelti = l }
    /** Lento. Scarica quello che gli iscritti hanno insegnato nelle zone date, un grado per lato; ognuna si rinnova ogni dodici ore. */
    @Synchronized fun zona(punti: List<Pair<Double, Double>>) {
        val v = punti.map { (a, o) -> Math.floor(a).toInt() * 100 + Math.floor(o).toInt() }.distinct().filter { val f = File(zone, "$it.json"); !f.exists() || System.currentTimeMillis() - f.lastModified() > 12 * 3600_000L }.take(8); if (v.isEmpty()) return
        val j = amici.chiedi("strade", "zone" to JSONArray(v)).optJSONObject("zone") ?: return; for (z in v) j.optJSONObject("$z")?.let { File(zone, "$z.json").writeText(it.toString()) }; leggiComuni()
    }
    /** Quanti iscritti diversi hanno scelto questo luogo. */
    fun persone(l: Luogo): Int { val d = 0.0006; return scelti.filter { Math.abs(it.lat - l.lat) < d && Math.abs(it.lon - l.lon) < d && it.tipo == l.tipo }.maxOfOrNull { it.persone } ?: 0 }
    /** Quante volte ci sono andato io. */
    fun mieVisite(l: Luogo): Int { val d = 0.0006; return m.luoghi.filter { !it.x && Math.abs(it.a - l.lat) < d && Math.abs(it.o - l.lon) < d }.maxOfOrNull { it.c } ?: 0 }
    /** Arrivato in un locale o a un distributore. Farmacie, ospedali, case e tutto il resto non si contano mai. */
    fun visita(l: Luogo) { if (l.tipo !in SI_CONTANO || !m.attiva("impara") || !vale) return; synchronized(this) { val a = try { JSONArray(visite.readText()) } catch (e: Exception) { JSONArray() }; if (a.length() < 60) a.put(JSONArray(listOf(l.tipo, Math.round(l.lat * 1e4) / 1e4, Math.round(l.lon * 1e4) / 1e4))); visite.writeText(a.toString()) } }

    fun passo(la: Double, lo: Double, dir: Double, metri: Double, secondi: Double) { synchronized(strade) { strade.passo(la, lo, dir, metri, secondi, Calendar.getInstance(Farmacia.ROMA)) } }
    /** A viaggio finito: impara sul telefono e, solo se la persona ha detto di sì, mette da parte i tratti da mandare. */
    @Synchronized fun fine() {
        val l = synchronized(strade) { strade.fine() }; if (l.isEmpty()) return
        for (t in l) { val v = mie.getOrPut(Strade.chiave(t[0].toInt(), t[1].toInt())) { Voce(0, 0.0, 0.0, 0) }; if (v.n >= 30) { v.n /= 2; v.metri /= 2; v.secondi /= 2 }; v.n++; v.metri += t[2]; v.secondi += t[3]; v.giorno = oggi() }
        // dopo sei mesi una misura non vale più
        mie.values.removeAll { it.giorno < oggi() - 180 }; while (mie.size > 60_000) mie.remove(mie.minByOrNull { it.value.giorno }!!.key)
        scrivi(); usa()
        if (m.attiva("impara") && vale) { val a = leggiCoda(); l.shuffled().forEach { t -> if (a.length() < 4000) a.put(JSONArray(t.map { it.toInt() })) }; coda.writeText(a.toString()) }
    }
    private fun leggiCoda() = try { JSONArray(coda.readText()) } catch (e: Exception) { JSONArray() }
    /** Lento. Manda i tratti e le visite in attesa. */
    @Synchronized fun scambia() {
        if (!m.attiva("impara") || !vale) { coda.delete(); visite.delete(); return }
        var a = leggiCoda(); while (a.length() > 0) { val ora = JSONArray(); val dopo = JSONArray(); for (i in 0 until a.length()) (if (i < 1200) ora else dopo).put(a.get(i)); amici.chiedi("impara", "griglia" to 2, "tratti" to ora); coda.writeText(dopo.toString()); a = dopo }
        if (visite.exists()) { val v = try { JSONArray(visite.readText()) } catch (e: Exception) { JSONArray() }; if (v.length() > 0) amici.chiedi("visita", "luoghi" to v); visite.delete() }
    }
    @Synchronized fun dimentica() { mie.clear(); mio.delete(); vecchio.delete(); coda.delete(); visite.delete(); usa() }
}

/** I luoghi di cui si impara la popolarità. */
val SI_CONTANO = setOf("benzinaio", "pizzerie", "bar", "ristoranti", "commerciali", "parcheggi", "ricarica")
