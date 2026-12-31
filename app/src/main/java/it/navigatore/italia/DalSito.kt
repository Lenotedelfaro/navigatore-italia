package it.navigatore.italia

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.navigatore.core.Http
import it.navigatore.core.Pedaggi
import org.json.JSONObject
import java.io.File

/** Un avviso scritto sul sito, da mostrare una volta sola all'apertura. */
class AvvisoSito(val id: String, val titolo: String, val testo: String)

/**
 * Quello che si cambia dal sito senza una nuova versione dell'app: tariffe dei pedaggi, scritte, scelte di partenza e avvisi.
 * Il sito può non avere ancora questi file, o il telefono può essere senza rete: allora valgono quelli già scaricati oppure quelli dentro l'app.
 */
object DalSito {
    private const val OGNI = 12 * 3600_000L; private const val MASSIMO = 400_000
    private var testi by mutableStateOf<Map<String, String>>(emptyMap()); private var scelte = JSONObject()
    var avviso by mutableStateOf<AvvisoSito?>(null); private set
    private fun cartella(c: Context) = File(c.filesDir, "dal-sito").apply { mkdirs() }

    /** La scritta da mostrare: quella cambiata dal sito, se c'è. */
    fun testo(t: String): String { val l = testi; return if (l.isEmpty()) t else l[t] ?: t }
    /** La scelta di partenza di un'impostazione, finché la persona non ne fa una sua. */
    fun scelta(k: String, base: String, vararg ammesse: String): String = scelte.optString(k).takeIf { it in ammesse } ?: base

    /** Rilegge quello che c'è sul telefono. */
    fun apri(c: Context) { try { val f = File(cartella(c), "impostazioni.json"); if (f.exists()) usa(c, JSONObject(f.readText())) } catch (e: Exception) { android.util.Log.w("navigatore", "impostazioni dal sito", e) } }
    /** Le tariffe più recenti fra quelle scaricate; da chiamare dopo aver letto quelle dentro l'app. */
    fun tariffe(c: Context) { try { val f = File(cartella(c), "tariffe.json"); if (f.exists()) Pedaggi.leggi(f.readText()) } catch (e: Exception) { android.util.Log.w("navigatore", "tariffe dal sito", e) } }

    private fun usa(c: Context, j: JSONObject) {
        testi = j.optJSONObject("testi")?.let { t -> buildMap { for (k in t.keys()) { val v = t.optString(k).trim(); if (v.isNotEmpty() && v.length <= 600) put(k, v) } } } ?: emptyMap()
        scelte = j.optJSONObject("scelte") ?: JSONObject()
        val a = j.optJSONObject("avviso"); val visto = c.getSharedPreferences("navigatore", Context.MODE_PRIVATE).getString("avvisoSito", "")
        avviso = a?.let { AvvisoSito(it.optString("id"), it.optString("titolo").take(80), it.optString("testo").take(900)) }?.takeIf { it.id.isNotEmpty() && it.testo.isNotBlank() && it.id != visto && a.optString("fino", "9999") >= java.time.LocalDate.now().toString() }
    }
    fun letto(c: Context) { avviso?.let { c.getSharedPreferences("navigatore", Context.MODE_PRIVATE).edit().putString("avvisoSito", it.id).apply() }; avviso = null }

    /** Lenta: chiede al sito i due file, al massimo ogni dodici ore. Quello che non si legge bene non sostituisce niente. */
    fun aggiorna(c: Context, sito: String) {
        for (n in listOf("impostazioni.json", "tariffe.json")) { val f = File(cartella(c), n); val chiesto = File(cartella(c), "$n.chiesto"); if (chiesto.exists() && System.currentTimeMillis() - chiesto.lastModified() < OGNI) continue
            try { chiesto.writeText(""); val t = Http.get(sito + "api.php?dati=$n", 15_000); if (t.length > MASSIMO) continue; val j = JSONObject(t); if (n == "tariffe.json") { if (j.getInt("v") != 1) continue; Pedaggi.leggi(t) } else { j.getLong("quando"); usa(c, j) }
                val x = File(f.path + ".nuovo"); x.writeText(t); x.renameTo(f); android.util.Log.i("navigatore", "dal sito: $n") } catch (e: Exception) { android.util.Log.i("navigatore", "dal sito, $n: ${e.message}") } }
    }
}
