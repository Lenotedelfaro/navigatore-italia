package it.navigatore.italia

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.navigatore.core.Geo
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.floor

val TIPI_LUOGO = listOf("mangiare" to "Ristorante o pizzeria", "bar" to "Bar", "negozio" to "Negozio", "servizio" to "Officina o servizio", "parcheggio" to "Parcheggio", "fontana" to "Fontana", "panorama" to "Panorama", "sosta" to "Area di sosta", "sport" to "Sport", "visita" to "Da visitare", "salute" to "Salute", "altro" to "Altro")
val MOTIVI_LUOGO = listOf("chiuso" to "Non c'è più", "posizione" to "È nel posto sbagliato", "offensivo" to "Non dovrebbe esserci")
/** Un luogo aggiunto da un iscritto per tutti. [visto] falso se è nascosto dopo due segnalazioni. */
class LuogoIscritto(val id: Int, val tipo: String, val nome: String, val dove: String, val lat: Double, val lon: Double, val visto: Boolean = true) {
    val cosa get() = TIPI_LUOGO.firstOrNull { it.first == tipo }?.second ?: "Altro"
    fun luogo() = Luogo(nome, listOf(cosa, dove).filter { it.isNotEmpty() }.joinToString(", "), lat, lon, "iscritto:$id")
}

/** L'archivio comune dei luoghi aggiunti dagli iscritti: sta sul sito, qui resta una copia delle zone viste per usarle senza rete. */
class Iscritti(app: Application, private val amici: Amici) {
    private val f = File(app.filesDir, "iscritti.json"); private class Zona(val t: Long, val l: List<LuogoIscritto>)
    @Volatile private var zone: Map<Int, Zona> = try { val j = JSONObject(f.readText()); j.keys().asSequence().associate { k -> k.toInt() to j.getJSONObject(k).let { Zona(it.getLong("t"), leggi(it.getJSONArray("l"))) } } } catch (e: Exception) { emptyMap() }
    var versione by mutableIntStateOf(0); private set
    var miei by mutableStateOf<List<LuogoIscritto>?>(null); private set
    val tutti: List<LuogoIscritto> get() = zone.values.flatMap { it.l }
    private fun leggi(a: JSONArray) = List(a.length()) { i -> a.getJSONArray(i).let { LuogoIscritto(it.getInt(0), it.getString(1), it.getString(2), it.getString(3), it.getDouble(4), it.getDouble(5)) } }
    private fun cella(la: Double, lo: Double) = floor(la).toInt() * 100 + floor(lo).toInt()
    private fun conserva() { zone = zone.entries.sortedByDescending { it.value.t }.take(24).associate { it.key to it.value }; val j = JSONObject(); for ((k, z) in zone) j.put("$k", JSONObject().put("t", z.t).put("l", JSONArray(z.l.map { JSONArray(listOf<Any>(it.id, it.tipo, it.nome, it.dove, it.lat, it.lon)) }))); try { f.writeText(j.toString()) } catch (e: Exception) { /* memoria piena */ } }
    /** Lenta. Scarica le zone nel riquadro, se quelle salvate hanno più di dieci minuti. */
    @Synchronized fun porta(sud: Double, ovest: Double, nord: Double, est: Double, subito: Boolean = false) {
        val v = LinkedHashSet<Int>(); v += cella((sud + nord) / 2, (ovest + est) / 2); var la = floor(sud); while (la <= nord && v.size < 40) { var lo = floor(ovest); while (lo <= est && v.size < 40) { v += cella(la, lo); lo++ }; la++ }
        val ora = System.currentTimeMillis(); val c = v.filter { subito || (zone[it]?.t ?: 0L) < ora - 600_000 }.take(9); if (c.isEmpty()) return
        val r = amici.chiedi("luoghi", "zone" to JSONArray(c)).optJSONObject("zone") ?: return; zone = zone + c.associateWith { Zona(ora, r.optJSONArray("$it")?.let(::leggi) ?: emptyList()) }; conserva(); versione++ }
    fun cerca(q: String, lat: Double, lon: Double) = tutti.filter { Attivita.somiglia(q, it.nome + " " + it.cosa + " " + it.dove) }.sortedBy { Geo.dist(lat, lon, it.lat, it.lon) }.take(5).map { it.luogo() }
    fun leggiMiei() { val a = amici.chiedi("miei_luoghi").getJSONArray("luoghi"); miei = List(a.length()) { i -> a.getJSONObject(i).let { LuogoIscritto(it.getInt("id"), it.getString("tipo"), it.getString("nome"), it.getString("dove"), it.getDouble("lat"), it.getDouble("lon"), it.optBoolean("visto", true)) } } }
    fun aggiungi(nome: String, tipo: String, dove: String, lat: Double, lon: Double): LuogoIscritto { val id = amici.chiedi("luogo_aggiungi", "nome" to nome, "tipo" to tipo, "dove" to dove, "lat" to lat, "lon" to lon).getInt("id"); val x = LuogoIscritto(id, tipo, nome, dove, lat, lon); miei = listOf(x) + (miei ?: emptyList())
        val c = cella(lat, lon); zone = zone + (c to Zona(zone[c]?.t ?: 0L, listOf(x) + (zone[c]?.l ?: emptyList()))); conserva(); versione++; return x }
    fun togli(id: Int) { amici.chiedi("luogo_togli", "luogo" to id); miei = miei?.filter { it.id != id }; zone = zone.mapValues { (_, z) -> Zona(z.t, z.l.filter { it.id != id }) }; conserva(); versione++ }
    fun segnala(id: Int, motivo: String) { amici.chiedi("luogo_segnala", "luogo" to id, "motivo" to motivo) }
}
