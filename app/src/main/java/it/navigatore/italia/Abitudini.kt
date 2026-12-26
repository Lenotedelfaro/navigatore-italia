package it.navigatore.italia

import android.content.Context
import it.navigatore.core.Strade
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.Calendar

/** Le velocità imparate dai propri viaggi nel Lazio, e quelle comuni raccolte dal sito. */
class Abitudini(c: Context, private val m: Memoria, private val amici: Amici) {
    val strade = Strade()
    private val mio = File(c.filesDir, "strade.bin"); private val tutti = File(c.filesDir, "strade-comuni.json"); private val coda = File(c.filesDir, "strade-coda.json")
    private class Voce(var n: Int, var metri: Double, var secondi: Double, var giorno: Int)
    private val mie = HashMap<Long, Voce>()
    /** Tratti conosciuti: i miei e quelli di tutti. */
    var miei = 0; private set
    var comuni = 0; private set
    var kmComuni = 0; private set
    private fun oggi() = (System.currentTimeMillis() / 86_400_000).toInt()

    /** Lento: all'apertura dell'app. */
    @Synchronized fun apri() {
        if (mio.exists()) try { DataInputStream(mio.inputStream().buffered()).use { d -> repeat(d.readInt()) { val k = d.readLong(); mie[k] = Voce(d.readInt(), d.readFloat().toDouble(), d.readFloat().toDouble(), d.readInt()) } } } catch (e: Exception) { mie.clear() }
        usa(); leggiComuni()
    }
    private fun usa() { strade.mie(HashMap(mie.mapValues { Strade.Media(it.value.n, it.value.metri, it.value.secondi) })); miei = mie.size }
    private fun leggiComuni() { if (tutti.exists()) try { val j = JSONObject(tutti.readText()); val a = j.getJSONArray("strade"); val h = HashMap<Long, Strade.Media>(a.length() * 2)
        for (i in 0 until a.length()) { val x = a.getJSONArray(i); h[Strade.chiave(x.getInt(0), x.getInt(1))] = Strade.Media(x.getInt(2), x.getDouble(3), x.getDouble(4)) }; strade.comuni(h); comuni = h.size; kmComuni = j.optInt("km") } catch (e: Exception) { tutti.delete() } }

    fun passo(la: Double, lo: Double, dir: Double, metri: Double, secondi: Double) { synchronized(strade) { strade.passo(la, lo, dir, metri, secondi, Calendar.getInstance(Farmacia.ROMA)) } }
    /** A viaggio finito: impara sul telefono e, solo se la persona ha detto di sì, mette da parte i tratti da mandare. */
    @Synchronized fun fine() {
        val l = synchronized(strade) { strade.fine() }; if (l.isEmpty()) return
        for (t in l) { val v = mie.getOrPut(Strade.chiave(t[0].toInt(), t[1].toInt())) { Voce(0, 0.0, 0.0, 0) }; if (v.n >= 30) { v.n /= 2; v.metri /= 2; v.secondi /= 2 }; v.n++; v.metri += t[2]; v.secondi += t[3]; v.giorno = oggi() }
        // dopo sei mesi una misura non vale più
        mie.values.removeAll { it.giorno < oggi() - 180 }; while (mie.size > 60_000) mie.remove(mie.minByOrNull { it.value.giorno }!!.key)
        try { val f = File(mio.path + ".nuovo"); DataOutputStream(f.outputStream().buffered()).use { d -> d.writeInt(mie.size); mie.forEach { (k, v) -> d.writeLong(k); d.writeInt(v.n); d.writeFloat(v.metri.toFloat()); d.writeFloat(v.secondi.toFloat()); d.writeInt(v.giorno) } }; f.renameTo(mio) } catch (e: Exception) { /* si riprova al prossimo viaggio */ }
        usa()
        if (m.attiva("impara") && amici.iscritto) { val a = leggiCoda(); l.shuffled().forEach { t -> if (a.length() < 4000) a.put(JSONArray(t.map { it.toInt() })) }; coda.writeText(a.toString()) }
    }
    private fun leggiCoda() = try { JSONArray(coda.readText()) } catch (e: Exception) { JSONArray() }
    /** Lento. Manda i tratti in attesa e rilegge le medie di tutti, al massimo due volte al giorno. */
    @Synchronized fun scambia() {
        if (m.attiva("impara") && amici.iscritto) { var a = leggiCoda(); while (a.length() > 0) { val ora = JSONArray(); val dopo = JSONArray(); for (i in 0 until a.length()) (if (i < 1200) ora else dopo).put(a.get(i)); amici.chiedi("impara", "tratti" to ora); coda.writeText(dopo.toString()); a = dopo } } else coda.delete()
        if (System.currentTimeMillis() - tutti.lastModified() > 12 * 3600_000L) { tutti.writeText(amici.chiedi("strade").toString()); leggiComuni() }
    }
    @Synchronized fun dimentica() { mie.clear(); mio.delete(); coda.delete(); usa() }
}
