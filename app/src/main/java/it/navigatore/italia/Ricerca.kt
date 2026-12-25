package it.navigatore.italia

import android.database.sqlite.SQLiteDatabase
import it.navigatore.core.Geo
import it.navigatore.core.Http
import it.navigatore.core.Planner
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.Normalizer

/** Cerca luoghi negli indici sul telefono e, se c'è rete, su OpenStreetMap. */
class Ricerca : Planner.Ztl {
    private var db: List<SQLiteDatabase> = emptyList()

    @Synchronized fun apri(file: List<File>) {
        db.forEach { it.close() }
        db = file.mapNotNull { try { SQLiteDatabase.openDatabase(it.path, null, SQLiteDatabase.OPEN_READONLY) } catch (e: Exception) { null } }
    }

    private fun piatto(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9 ]"), " ").trim()

    @Synchronized fun offline(t: String, lat: Double, lon: Double): List<Luogo> {
        val parole = piatto(t).split(Regex(" +")).filter { it.isNotEmpty() }
        // i numeri civici non sono nell'indice: si cerca la via
        val q = parole.filter { p -> parole.size == 1 || !p.matches(Regex("\\d+[a-z]?")) }.joinToString(" ") { "$it*" }
        if (q.isEmpty()) return emptyList()
        val out = ArrayList<Pair<Double, Luogo>>()
        for (d in db) try {
            d.rawQuery("SELECT l.nome,l.dove,l.tipo,l.lat,l.lon,l.peso FROM cerca c JOIN luoghi l ON l.id=c.docid WHERE c.testo MATCH ? ORDER BY l.peso DESC LIMIT 400", arrayOf(q)).use { c ->
                while (c.moveToNext()) {
                    val l = Luogo(c.getString(0), c.getString(1) ?: "", c.getDouble(3), c.getDouble(4), c.getString(2) ?: "")
                    val km = Geo.dist(lat, lon, l.lat, l.lon) / 1000
                    out += (c.getInt(5) * 1.0 - 12 * Math.log1p(km / 3) + if (piatto(l.nome).startsWith(piatto(t))) 25 else 0) to l
                }
            }
        } catch (e: Exception) { /* indice danneggiato */ }
        return out.sortedByDescending { it.first }.map { it.second }.distinctBy { it.nome + it.dove }.take(12)
    }

    fun online(t: String, lat: Double, lon: Double): List<Luogo> {
        val q = URLEncoder.encode(t, "UTF-8")
        try {
            val a = JSONObject(Http.get("https://photon.komoot.io/api/?q=$q&limit=10&lat=$lat&lon=$lon&bbox=6.6,35.4,18.6,47.1", 6000)).getJSONArray("features")
            return List(a.length()) { i ->
                val f = a.getJSONObject(i); val p = f.getJSONObject("properties"); val g = f.getJSONObject("geometry").getJSONArray("coordinates")
                val via = listOf(p.optString("street"), p.optString("housenumber")).filter { it.isNotEmpty() }.joinToString(" ")
                val nome = p.optString("name").ifEmpty { via }
                val citta = p.optString("city").ifEmpty { p.optString("district") }
                Luogo(nome, listOf(if (nome == via) "" else via, citta, p.optString("county").takeIf { it != citta } ?: "").filter { it.isNotEmpty() }.joinToString(", "), g.getDouble(1), g.getDouble(0))
            }.filter { it.nome.isNotEmpty() }.distinctBy { it.nome to it.dove }
        } catch (e: Exception) { /* si prova con Nominatim */ }
        val a = JSONArray(Http.get("https://nominatim.openstreetmap.org/search?q=$q&format=jsonv2&countrycodes=it&limit=8&accept-language=it", 8000))
        return List(a.length()) { i -> val o = a.getJSONObject(i); val n = o.getString("display_name").split(", "); Luogo(n[0], n.drop(1).take(3).joinToString(", "), o.getDouble("lat"), o.getDouble("lon")) }
    }

    /** Aree ZTL che toccano il riquadro. */
    @Synchronized override fun near(s: Double, w: Double, n: Double, e: Double): List<DoubleArray> {
        val out = ArrayList<DoubleArray>()
        for (d in db) try {
            d.rawQuery("SELECT poligono FROM ztl WHERE nord>=? AND sud<=? AND est>=? AND ovest<=?", arrayOf("$s", "$n", "$w", "$e")).use { c ->
                while (c.moveToNext()) out += c.getString(0).split(',').map { it.toDouble() }.toDoubleArray()
            }
        } catch (x: Exception) { /* tabella assente */ }
        return out
    }

    @Synchronized fun velox(s: Double, w: Double, n: Double, e: Double): List<DoubleArray> {
        val out = ArrayList<DoubleArray>()
        for (d in db) try {
            d.rawQuery("SELECT lat,lon FROM autovelox WHERE lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?", arrayOf("$s", "$n", "$w", "$e")).use { c -> while (c.moveToNext()) out += doubleArrayOf(c.getDouble(0), c.getDouble(1)) }
        } catch (x: Exception) { /* tabella assente */ }
        return out
    }

    @Synchronized fun vicini(tipo: String, lat: Double, lon: Double): List<Luogo> {
        val out = ArrayList<Luogo>(); val r = 0.25
        for (d in db) try {
            d.rawQuery("SELECT nome,dove,lat,lon FROM luoghi WHERE tipo=? AND lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?", arrayOf(tipo, "${lat - r}", "${lat + r}", "${lon - r}", "${lon + r}")).use { c -> while (c.moveToNext()) out += Luogo(c.getString(0), c.getString(1) ?: "", c.getDouble(2), c.getDouble(3), tipo) }
        } catch (x: Exception) { /* indice assente */ }
        return out.sortedBy { Geo.dist(lat, lon, it.lat, it.lon) }.take(12)
    }
}
