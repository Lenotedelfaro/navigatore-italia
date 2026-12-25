package it.navigatore.italia

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

/** Prepara lo stile della mappa: sorgenti offline, percorso, traffico e segnalini. */
object Stile {
    fun notte(ora: Calendar = Calendar.getInstance()): Boolean {
        val (a, b) = listOf(7 to 17, 7 to 18, 6 to 18, 6 to 20, 5 to 20, 5 to 21, 5 to 21, 6 to 20, 6 to 19, 7 to 18, 7 to 17, 7 to 17)[ora.get(Calendar.MONTH)]
        return ora.get(Calendar.HOUR_OF_DAY).let { it < a || it >= b }
    }
    fun effettivo(s: String) = if (s == "auto") (if (notte()) "notte" else "giorno") else s

    private fun arr(vararg v: Any) = JSONArray().apply { v.forEach { put(it) } }
    private fun obj(vararg p: Pair<String, Any>) = JSONObject().apply { p.forEach { put(it.first, it.second) } }
    private fun vuoto() = obj("type" to "geojson", "data" to obj("type" to "FeatureCollection", "features" to JSONArray()))
    private fun largo(k: Double) = arr("interpolate", arr("exponential", 1.5), arr("zoom"), 6, 3.5 * k, 13, 6 * k, 16, 15 * k, 18, 32 * k, 20, 90 * k)

    fun crea(c: Context, nome: String, mappe: List<File>, online: Boolean, chiave: String, traffico: Boolean, piedi: Boolean): String {
        val j = JSONObject(c.assets.open("stili/$nome.json").bufferedReader().readText())
        val src = j.getJSONObject("sources"); val col = j.getJSONObject("metadata").getJSONObject("colori")
        // online si usa la mappa in rete, altrimenti quelle salvate; se ci sono entrambe vincono i file locali
        val locali = mappe.mapIndexed { i, f -> "mappa$i" to "pmtiles://file://${f.absolutePath}" }
        val vet = if (locali.isEmpty()) listOf("mappa") else locali.map { it.first } + if (online) listOf("mappa") else emptyList()
        locali.forEach { (id, u) -> src.put(id, obj("type" to "vector", "url" to u)) }
        if (nome == "satellite" && chiave.isNotEmpty()) src.put("satellite", obj("type" to "raster", "tileSize" to 256, "maxzoom" to 19, "tiles" to arr("https://api.tomtom.com/map/1/tile/sat/main/{z}/{x}/{y}.jpg?key=$chiave"), "attribution" to "© TomTom"))
        for (s in listOf("percorso", "alternative", "segni", "velox")) src.put(s, vuoto())
        val conTraffico = traffico && chiave.isNotEmpty() && online
        if (conTraffico) src.put("traffico", obj("type" to "raster", "tileSize" to 256, "tiles" to arr("https://api.tomtom.com/traffic/map/4/tile/flow/${if (nome == "notte") "relative0-dark" else "relative0"}/{z}/{x}/{y}.png?key=$chiave"), "attribution" to "© TomTom"))

        fun riga(id: String, s: String, colore: String, k: Double, extra: JSONObject = JSONObject(), tondo: Boolean = true) = obj("id" to id, "type" to "line", "source" to s,
            "layout" to obj("line-cap" to if (tondo) "round" else "butt", "line-join" to "round"), "paint" to extra.put("line-color", colore).put("line-width", largo(k)))
        val percorso = buildList {
            if (conTraffico) add(obj("id" to "traffico", "type" to "raster", "source" to "traffico", "paint" to obj("raster-opacity" to 0.8)))
            add(riga("alt-bordo", "alternative", col.getString("bordoAlternativa"), 1.05)); add(riga("alt", "alternative", col.getString("alternativa"), 0.7))
            add(riga("perc-bordo", "percorso", col.getString("bordo"), 1.4))
            add(if (piedi) riga("perc", "percorso", col.getString("percorso"), 0.8, obj("line-dasharray" to arr(0.01, 1.6))) else riga("perc", "percorso", col.getString("percorso"), 1.0))
        }
        val velo = riga("perc-velo", "percorso", col.getString("percorso"), 0.8, obj("line-opacity" to 0.3)).put("minzoom", 14.6)
        val vecchi = j.getJSONArray("layers"); val nuovi = JSONArray()
        for (i in 0 until vecchi.length()) {
            val l = vecchi.getJSONObject(i); val id = l.getString("id")
            if (id == "ancora-percorso") { percorso.forEach { nuovi.put(it) }; continue }
            if (id == "satellite" && !online) continue
            if (id == "luoghi-utili") nuovi.put(velo)
            if (l.optString("source") != "mappa") { nuovi.put(l); continue }
            // fuori dalle zone salvate serve la mappa in rete; dentro, disegnarla due volte rallenta e raddoppia i nomi
            for (s in vet) {
                val n = JSONObject(l.toString()).put("source", s)
                if (s != vet[0]) n.put("id", "$id-$s")
                if (s == "mappa" && locali.isNotEmpty() && l.getString("type") in setOf("symbol", "fill-extrusion")) continue
                nuovi.put(n)
            }
        }
        nuovi.put(obj("id" to "velox", "type" to "symbol", "source" to "velox", "minzoom" to 11, "layout" to obj("icon-image" to "autovelox", "icon-allow-overlap" to true)))
        nuovi.put(obj("id" to "segni", "type" to "symbol", "source" to "segni", "layout" to obj("icon-image" to arr("get", "icona"), "icon-anchor" to "bottom", "icon-allow-overlap" to true)))
        j.put("layers", nuovi)
        return j.toString()
    }
}
