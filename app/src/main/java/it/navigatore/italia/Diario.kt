package it.navigatore.italia

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar

class Comune(val nome: String, val sigla: String, val citta: Boolean, val metri: Double, val visite: Int)
/** Somme di un periodo: metri totali, in autostrada, in città, fuori città, a piedi; secondi in movimento; viaggi; velocità massima. */
class Somme(val metri: Double, val autostrada: Double, val urbane: Double, val extra: Double, val piedi: Double, val secondi: Double, val viaggi: Int, val massima: Double) { val media get() = if (secondi > 60) metri / secondi * 3.6 else 0.0 }

/** Il diario dei chilometri. Resta sul telefono: in classifica vanno solo i totali, e solo se lo si sceglie. */
class Diario(private val c: Context) {
    private val file = File(c.filesDir, "diario.json")
    private var dati = try { JSONObject(file.readText()) } catch (e: Exception) { JSONObject() }
    /** Cambia a ogni salvataggio, per ridisegnare le statistiche. */
    var versione by mutableIntStateOf(0); private set
    private var salvato = 0L; private var comuneOra = 0; private var guardato = 0L

    // --- in che comune si trova un punto: griglia di mezzo chilometro, senza rete ---
    private val griglia: ByteArray by lazy { Risorse.byte(c, "comuni/griglia.bin") }
    private val nomi: JSONArray by lazy { JSONArray(String(Risorse.byte(c, "comuni/nomi.json"))) }
    private val righe: IntArray by lazy {
        val b = ByteBuffer.wrap(griglia).order(ByteOrder.LITTLE_ENDIAN); val r = b.getInt(0); val col = b.getInt(4); val o = IntArray(r); var p = 8
        fun v(): Int { var x = 0; var s = 0; while (true) { val y = griglia[p++].toInt(); x = x or ((y and 127) shl s); if (y >= 0) return x; s += 7 } }
        for (i in 0 until r) { o[i] = p; var k = 0; while (k < col) { v(); k += v() } }
        o
    }
    fun comune(lat: Double, lon: Double): Int {
        val r = ((lat - 35.4) / 0.005).toInt(); val col = ((lon - 6.6) / 0.006).toInt(); if (lat < 35.4 || lon < 6.6 || r >= righe.size || col >= 2000) return 0
        var p = righe[r]; var k = 0
        fun v(): Int { var x = 0; var s = 0; while (true) { val y = griglia[p++].toInt(); x = x or ((y and 127) shl s); if (y >= 0) return x; s += 7 } }
        while (true) { val id = v(); k += v(); if (col < k) return id }
    }

    /** Nome del comune in cui cade un punto, vuoto se fuori dall'Italia. */
    fun nomeComune(lat: Double, lon: Double): String = try { val i = comune(lat, lon); if (i > 0) nomi.getJSONArray(i - 1).getString(0) else "" } catch (e: Exception) { "" }
    private fun mese(t: Long = System.currentTimeMillis()): String { val g = Calendar.getInstance().apply { timeInMillis = t }; return String.format(java.util.Locale.ROOT, "%04d-%02d", g.get(Calendar.YEAR), g.get(Calendar.MONTH) + 1) }
    private fun figlio(o: JSONObject, k: String) = o.optJSONObject(k) ?: JSONObject().also { o.put(k, it) }
    private fun piu(o: JSONObject, k: String, x: Double) { o.put(k, Math.round((o.optDouble(k, 0.0) + x) * 10) / 10.0) }

    /** Un tratto percorso davvero. [limite] vale 0 se non si conosce. */
    @Synchronized fun passo(lat: Double, lon: Double, metri: Double, secondi: Double, velocita: Double, autostrada: Boolean, limite: Int, aPiedi: Boolean) {
        val m = figlio(figlio(dati, "mesi"), mese())
        if (aPiedi) piu(m, "p", metri) else {
            piu(m, "m", metri); piu(m, "s", secondi)
            // senza cartelli si va a stima: sotto i 50 all'ora è strada urbana
            piu(m, if (autostrada || velocita > 31) "a" else if (if (limite > 0) limite <= 50 else velocita < 14) "u" else "e", metri)
            if (velocita * 3.6 > m.optDouble("x", 0.0)) m.put("x", Math.round(velocita * 36) / 10.0)
        }
        val t = System.currentTimeMillis(); if (t - guardato > 4000) { guardato = t; comuneOra = comune(lat, lon) }
        if (comuneOra > 0) { val q = figlio(figlio(dati, "comuni"), "$comuneOra"); piu(q, "m", metri); if (t - q.optLong("u", 0) > 3 * 3600_000L) q.put("n", q.optInt("n") + 1); q.put("u", t) }
        if (t - salvato > 30_000) salva()
    }
    @Synchronized fun viaggio() { val m = figlio(figlio(dati, "mesi"), mese()); m.put("v", m.optInt("v") + 1); salva() }
    @Synchronized fun salva() { salvato = System.currentTimeMillis(); try { val t = File(c.filesDir, "diario.nuovo"); t.writeText(dati.toString()); t.renameTo(file) } catch (e: Exception) { /* si riprova al prossimo tratto */ }; versione++ }
    @Synchronized fun azzera() { dati = JSONObject(); salva() }

    @Synchronized fun somme(soloMese: Boolean): Somme {
        val t = figlio(dati, "mesi"); val k = if (soloMese) listOf(mese()) else t.keys().asSequence().toList(); val l = k.mapNotNull { t.optJSONObject(it) }
        fun s(x: String) = l.sumOf { it.optDouble(x, 0.0) }
        return Somme(s("m"), s("a"), s("u"), s("e"), s("p"), s("s"), l.sumOf { it.optInt("v") }, l.maxOfOrNull { it.optDouble("x", 0.0) } ?: 0.0)
    }
    @Synchronized fun comuni(): List<Comune> { val q = figlio(dati, "comuni"); return q.keys().asSequence().mapNotNull { k -> val n = nomi.optJSONArray(k.toInt() - 1); val v = q.optJSONObject(k); if (n == null || v == null) null else Comune(n.getString(0), n.getString(1), n.optInt(2) == 1, v.optDouble("m", 0.0), v.optInt("n")) }.sortedByDescending { it.metri }.toList() }
    val dispositivo: String get() = dati.optString("disp").ifEmpty { ByteArray(8).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }.also { dati.put("disp", it); salva() } }
    fun meseOra() = mese()

    /** Usato solo per le prove automatiche nell'emulatore. */
    @Synchronized fun esempio() { dati = JSONObject(); for ((la, lo, km) in listOf(Triple(44.4949, 11.3426, 182.0), Triple(43.7731, 11.2560, 64.0), Triple(41.9, 12.48, 38.0), Triple(44.397, 11.25, 21.0), Triple(43.9945, 11.2272, 17.0))) { val q = figlio(figlio(dati, "comuni"), "${comune(la, lo)}"); q.put("m", km * 1000); q.put("n", (km / 12).toInt() + 1); q.put("u", 1) }
        figlio(figlio(dati, "mesi"), mese()).put("m", 512_300.0).put("a", 287_000.0).put("u", 121_300.0).put("e", 104_000.0).put("p", 6_200.0).put("s", 27_900.0).put("v", 23).put("x", 128.4); salva() }
}
