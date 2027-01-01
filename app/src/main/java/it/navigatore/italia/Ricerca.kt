package it.navigatore.italia

import android.database.sqlite.SQLiteDatabase
import it.navigatore.core.Geo
import it.navigatore.core.Http
import it.navigatore.core.TomTomRouter
import it.navigatore.core.Planner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

/** Cerca luoghi negli indici sul telefono e, se c'è rete, su OpenStreetMap. */
class Ricerca(val attivita: Attivita) : Planner.Ztl {
    /** I luoghi aggiunti dagli iscritti che corrispondono al testo. */
    var iscritti: (String, Double, Double) -> List<Luogo> = { _, _, _ -> emptyList() }
    private var db: List<SQLiteDatabase> = emptyList()

    @Synchronized fun apri(file: List<File>) {
        db.forEach { it.close() }
        db = file.mapNotNull { try { SQLiteDatabase.openDatabase(it.path, null, SQLiteDatabase.OPEN_READONLY) } catch (e: Exception) { null } }
    }

    private fun piatto(s: String) = Attivita.piatto(s)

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

    /** Lento, serve la rete: la via in cui cade un punto, vuota se non si trova. */
    fun via(lat: Double, lon: Double): String { val f = JSONObject(Http.get(java.lang.String.format(java.util.Locale.ROOT, "https://photon.komoot.io/reverse?lat=%.5f&lon=%.5f&limit=1", lat, lon), 6000)).getJSONArray("features"); if (f.length() == 0) return ""; val p = f.getJSONObject(0).getJSONObject("properties"); return p.optString("street").ifEmpty { if (p.optString("osm_key") == "highway") p.optString("name") else "" } }
    /** Preferiti e destinazioni recenti che cominciano come il testo: rispondono dalla prima lettera. */
    fun miei(t: String, voci: List<Voce>): List<Luogo> {
        val q = piatto(t).split(Regex(" +")).filter { it.isNotEmpty() }; if (q.isEmpty()) return emptyList()
        return voci.filter { v -> !v.x && piatto(v.luogo().nome + " " + v.n).split(Regex(" +")).let { p -> q.all { a -> p.any { it.startsWith(a) } } } }.map { it.luogo() }.take(4)
    }
    /** Toglie i doppioni, anche da fonti diverse: stesse parole nel nome e stesso posto, oppure un nome che contiene l'altro a pochi passi. */
    fun unisci(vararg l: List<Luogo>): List<Luogo> { val o = ArrayList<Luogo>(); val k = ArrayList<Set<String>>()
        for (x in l.toList().flatten()) { val n = piatto(x.nome); if (n.isEmpty()) continue; val a = n.split(' ').toSet().let { t -> (t - DA_POCO).ifEmpty { t } }
            val doppio = o.indices.any { i -> val b = k[i]; val y = o[i]; val d = Geo.dist(y.lat, y.lon, x.lat, x.lon); val c = if (a.size < b.size) a else b; val g = if (a.size < b.size) b else a
                val stesso = if (x.tipo == "luogo" || y.tipo == "luogo") 4000 else 400
                d < stesso && g.containsAll(c) && (c.size == g.size || c.size > 1 && d < 120) }
            if (!doppio) { o += x; k += a } }
        return o.take(20) }
    /** Mette insieme due elenchi alternandoli, prima i luoghi che contengono tutte le parole scritte. */
    private fun intreccia(t: String, a: List<Luogo>, b: List<Luogo>): List<Luogo> { val o = (0 until maxOf(a.size, b.size)).flatMap { listOfNotNull(a.getOrNull(it), b.getOrNull(it)) }; val (si, no) = o.partition { it.tipo == "luogo" || Attivita.somiglia(t, it.nome + " " + it.dove) }; return si + no }
    /** Suggerimenti mentre si scrive: subito i propri luoghi e quello che è sul telefono, poi la rete. Lo usano la ricerca e la simulazione.
     *  TomTom ha un numero di ricerche al mese: si chiama quando la mano si ferma, non a ogni lettera. [intera]: testo già completo, detto a voce o confermato con Cerca. */
    suspend fun suggerisci(testo: String, lat: Double, lon: Double, voci: List<Voce>, chiave: String, rete: () -> Boolean, lavora: (Boolean) -> Unit, intera: Boolean = false, mostra: (List<Luogo>) -> Unit) {
        val t = testo.trim(); val miei = miei(t, voci) + if (t.length < 2) emptyList() else iscritti(t, lat, lon); mostra(miei); if (t.length < 2) return
        delay(120); val casa = withContext(Dispatchers.IO) { offline(t, lat, lon) }; var att = withContext(Dispatchers.Default) { attivita.cerca(t, lat, lon) }; var tt = emptyList<Luogo>(); var osm = emptyList<Luogo>()
        fun dai() { val sue = if (tt.isEmpty() && osm.isEmpty()) casa else casa.take(4); mostra(unisci(miei, intreccia(t, tt, att), sue, osm)) }
        dai(); if (t.length < 3) return
        val si = rete(); if (si) delay(200); lavora(true)
        try { coroutineScope {
            launch { val nuove = try { attivita.porta(t, lat, lon, si) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
                if (nuove) { att = withContext(Dispatchers.Default) { attivita.cerca(t, lat, lon) }; if (att.isNotEmpty()) dai() } }
            if (si) { launch { osm = withContext(Dispatchers.IO) { try { online(t, lat, lon, intera && chiave.isEmpty()) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() } }; if (osm.isNotEmpty()) dai() }
                if (chiave.isNotEmpty()) launch { if (!intera) delay(350); tt = withContext(Dispatchers.IO) { try { tomtom(t, lat, lon, chiave) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() } }; if (tt.isNotEmpty()) dai() } }
        } } finally { lavora(false) }
    }
    /** Lento. Posizione esatta di un'attività di cui si conosce solo il centro della via o del paese; null se non si trova. */
    fun esatta(l: Luogo, chiave: String): Luogo? { val (via, comune) = l.tipo.removePrefix(Attivita.INDICATIVO).split('|', limit = 2); fun vicino(la: Double, lo: Double) = Geo.dist(la, lo, l.lat, l.lon) < 12_000
        if (chiave.isEmpty()) return if (via.isEmpty()) null else online("$via $comune", l.lat, l.lon, false).firstOrNull { vicino(it.lat, it.lon) }?.let { l.copy(lat = it.lat, lon = it.lon, tipo = "") }
        tomtom(l.nome + " " + comune, l.lat, l.lon, chiave).firstOrNull { it.tipo == "negozio" && vicino(it.lat, it.lon) && Attivita.somiglia(l.nome, it.nome) }?.let { return l.copy(dove = it.dove.ifEmpty { l.dove }, lat = it.lat, lon = it.lon, tipo = "") }
        if (via.isEmpty()) return null
        val a = tt("geocode", "$via, $comune", java.lang.String.format(java.util.Locale.ROOT, "countrySet=IT&limit=1&lat=%.4f&lon=%.4f", l.lat, l.lon), chiave); if (a.length() == 0) return null
        val o = a.getJSONObject(0); if (!Regex("Address|Street|Cross").containsMatchIn(o.optString("type"))) return null; val p = ingresso(o); return if (vicino(p.getDouble("lat"), p.getDouble("lon"))) l.copy(lat = p.getDouble("lat"), lon = p.getDouble("lon"), tipo = "") else null }
    /** Di un negozio conta l'ingresso, non il centro dell'edificio. */
    private fun ingresso(o: JSONObject): JSONObject { var p = o.getJSONObject("position"); o.optJSONArray("entryPoints")?.let { e -> for (k in 0 until e.length()) if (e.getJSONObject(k).optString("type") == "main") p = e.getJSONObject(k).getJSONObject("position") }; return p }
    /** Una ricerca di TomTom, direttamente o tramite il sito che ha la chiave. */
    private fun tt(quale: String, testo: String, u: String, chiave: String): JSONArray = JSONObject(if (chiave == TomTomRouter.SITO) TomTomRouter.sito("/search/2/$quale/${testo.replace(Regex("[/?#]"), " ").take(100)}.json", u, null, 6000)
        else Http.get("https://api.tomtom.com/search/2/$quale/${URLEncoder.encode(testo, "UTF-8").replace("+", "%20")}.json?key=$chiave&$u", 5000)).getJSONArray("results")
    /** Lento. Negozi, vie, numeri civici e paesi da TomTom, che conosce molte attività assenti in OpenStreetMap. */
    fun tomtom(t: String, lat: Double, lon: Double, chiave: String): List<Luogo> { val k = java.lang.String.format(java.util.Locale.ROOT, "%s|%.2f|%.2f", t.trim().lowercase(), lat, lon)
        synchronized(trovati) { trovati[k] }?.let { return it }; return daTomtom(t, lat, lon, chiave).also { synchronized(trovati) { trovati[k] = it } } }
    /** Le ultime ricerche riuscite: cancellando una lettera non si richiedono di nuovo. */
    private val trovati = object : LinkedHashMap<String, List<Luogo>>(64, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, List<Luogo>>?) = size > 40 }
    private fun daTomtom(t: String, lat: Double, lon: Double, chiave: String): List<Luogo> {
        val a = tt("search", t, java.lang.String.format(java.util.Locale.ROOT, "typeahead=true&countrySet=IT&language=it-IT&limit=8&lat=%.4f&lon=%.4f", lat, lon), chiave)
        return (0 until a.length()).mapNotNull { i -> val o = a.getJSONObject(i); val d = o.getJSONObject("address"); val poi = o.optJSONObject("poi")?.optString("name") ?: ""
            val via = listOf(d.optString("streetName"), d.optString("streetNumber")).filter { it.isNotEmpty() }.joinToString(" "); val comune = d.optString("municipality"); val prov = d.optString("countrySecondarySubdivision").takeIf { it != comune } ?: ""
            val paese = o.optString("type") == "Geography"; val nome = if (poi.isNotEmpty()) poi else if (paese || via.isEmpty()) d.optString("freeformAddress").replace(Regex("^\\d{5} "), "").substringBefore(",") else via
            val p = ingresso(o)
            if (nome.isEmpty()) null else Luogo(nome, (if (poi.isNotEmpty()) listOf(via, comune) else listOf(if (nome == comune) "" else comune, prov)).filter { it.isNotEmpty() }.joinToString(", "), p.getDouble("lat"), p.getDouble("lon"), if (paese) "luogo" else if (poi.isNotEmpty()) "negozio" else "") }
    }
    /** [riserva]: Nominatim non ammette ricerche a ogni lettera, quindi si usa solo per un testo completo e se non c'è altro. */
    fun online(t: String, lat: Double, lon: Double, riserva: Boolean = true): List<Luogo> {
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
        } catch (e: Exception) { if (!riserva) return emptyList() }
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

    /** Luoghi utili intorno a un punto, dal telefono. */
    @Synchronized fun vicini(u: Utile, lat: Double, lon: Double, raggio: Double = u.raggio * 4.0, max: Int = 15): List<Luogo> {
        val out = ArrayList<Luogo>(); val r = raggio / 111_000.0; val ro = r / Math.cos(Math.toRadians(lat))
        for (d in db) try {
            d.rawQuery("SELECT nome,dove,lat,lon FROM luoghi WHERE (${u.sql}) AND lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?", arrayOf("${lat - r}", "${lat + r}", "${lon - ro}", "${lon + ro}")).use { c -> while (c.moveToNext()) out += Luogo(c.getString(0), c.getString(1) ?: "", c.getDouble(2), c.getDouble(3)) }
        } catch (x: Exception) { /* indice assente */ }
        return out.sortedBy { Geo.dist(lat, lon, it.lat, it.lon) }.distinctBy { it.nome + "%.4f%.4f".format(it.lat, it.lon) }.take(max)
    }

    /** Gli stessi luoghi, presi da OpenStreetMap in rete. */
    /** Si parte dal servizio veloce; se non trova nulla o non risponde si passa a quello completo. */
    fun viciniOnline(u: Utile, lat: Double, lon: Double): List<Luogo> = try { viciniPhoton(u, lat, lon).ifEmpty { viciniOverpass(u, lat, lon) } } catch (e: Exception) { viciniOverpass(u, lat, lon) }
    private fun viciniPhoton(u: Utile, lat: Double, lon: Double): List<Luogo> {
        val pizza = u.id == "pizzerie"; val t = u.tag.joinToString("") { "&osm_tag=" + URLEncoder.encode(it, "UTF-8") }
        val j = JSONObject(Http.get(java.lang.String.format(java.util.Locale.ROOT, "https://photon.komoot.io/%s?lat=%.5f&lon=%.5f&limit=30", if (pizza) "api/" else "reverse", lat, lon) + (if (pizza) "&q=pizzeria" else "&radius=${(u.raggio * 4 + 999) / 1000}") + t, 8000)).getJSONArray("features")
        return List(j.length()) { i -> val p = j.getJSONObject(i).getJSONObject("properties"); val c = j.getJSONObject(i).getJSONObject("geometry").getJSONArray("coordinates")
            Luogo(p.optString("name").ifEmpty { u.generico }, listOf((p.optString("street") + " " + p.optString("housenumber")).trim(), p.optString("city")).filter { it.isNotEmpty() }.joinToString(", "), c.getDouble(1), c.getDouble(0)) }.filter { Geo.dist(lat, lon, it.lat, it.lon) < u.raggio * 4 }.sortedBy { Geo.dist(lat, lon, it.lat, it.lon) }.take(15)
    }
    private fun viciniOverpass(u: Utile, lat: Double, lon: Double): List<Luogo> {
        for (r in listOf(u.raggio, u.raggio * 4)) {
            val q = "data=" + URLEncoder.encode(java.lang.String.format(java.util.Locale.ROOT, "[out:json][timeout:12];nwr%s(around:%d,%.5f,%.5f);out center 120;", u.filtro, r, lat, lon), "UTF-8")
            var j: JSONObject? = null
            for (s in listOf("https://overpass-api.de/api/interpreter", "https://overpass.private.coffee/api/interpreter")) try { j = JSONObject(Http.get("$s?$q", 13000)); break } catch (e: Exception) { /* si prova l'altro server */ }
            val a = j?.getJSONArray("elements") ?: throw java.io.IOException("Il servizio dei luoghi non risponde. Riprova fra poco.")
            val l = List(a.length()) { i -> val e = a.getJSONObject(i); val t = e.optJSONObject("tags") ?: JSONObject(); val p = e.optJSONObject("center") ?: e
                Luogo(t.optString("name").ifEmpty { t.optString("brand").ifEmpty { t.optString("operator").ifEmpty { u.generico } } }, listOf((t.optString("addr:street") + " " + t.optString("addr:housenumber")).trim(), t.optString("addr:city")).filter { it.isNotEmpty() }.joinToString(", "), p.getDouble("lat"), p.getDouble("lon")) }.sortedBy { Geo.dist(lat, lon, it.lat, it.lon) }
            if (l.isNotEmpty() || r > u.raggio) return l.take(15)
        }
        return emptyList()
    }
}

private val DA_POCO = setOf("srl", "srls", "snc", "sas", "spa", "s", "r", "l", "n", "c", "a", "p", "di", "e", "il", "la", "da", "del", "della", "dei")
/** Categorie di luoghi utili: come si trovano nell'indice salvato e in rete. */
class Utile(val id: String, val nome: String, val generico: String, val raggio: Int, val sql: String, val filtro: String, vararg val tag: String)
val UTILI = listOf(
    Utile("benzinai", "Benzinai", "Distributore", 6000, "tipo='carburante'", "[\"amenity\"=\"fuel\"]", "amenity:fuel"),
    Utile("farmacie", "Farmacie", "Farmacia", 3000, "tipo='farmacia'", "[\"amenity\"=\"pharmacy\"]", "amenity:pharmacy"),
    Utile("pizzerie", "Pizzerie", "Pizzeria", 3000, "tipo='pizzeria' OR (tipo='ristorante' AND nome LIKE '%pizz%')", "[\"amenity\"~\"restaurant|fast_food\"][\"cuisine\"~\"pizza\"]", "amenity:restaurant", "amenity:fast_food"),
    Utile("commerciali", "Centri commerciali", "Centro commerciale", 20000, "tipo='commerciale' OR (tipo='supermercato' AND peso=26)", "[\"shop\"~\"^(mall|department_store)\$\"]", "shop:mall", "shop:department_store"),
    Utile("bar", "Bar", "Bar", 2000, "tipo='bar'", "[\"amenity\"~\"^(bar|cafe)\$\"]", "amenity:bar", "amenity:cafe"),
    Utile("ristoranti", "Ristoranti", "Ristorante", 2500, "tipo='ristorante'", "[\"amenity\"=\"restaurant\"]", "amenity:restaurant"),
    Utile("parcheggi", "Parcheggi", "Parcheggio", 1500, "tipo='parcheggio'", "[\"amenity\"=\"parking\"][\"access\"!~\"private|customers\"]", "amenity:parking"),
    Utile("stazioni", "Stazioni", "Stazione", 15000, "tipo='stazione'", "[\"railway\"~\"^(station|halt)\$\"]", "railway:station", "railway:halt"),
    Utile("fermate", "Fermate autobus", "Fermata", 1500, "tipo='fermata'", "[\"highway\"=\"bus_stop\"]", "highway:bus_stop"),
    Utile("tabacchi", "Tabacchi", "Tabaccheria", 3000, "tipo='tabacchi'", "[\"shop\"=\"tobacco\"]", "shop:tobacco"),
    Utile("negozi", "Negozi", "Negozio", 1500, "tipo='negozio'", "[\"shop\"]", "shop"),
    Utile("ricarica", "Colonnine", "Colonnina di ricarica", 6000, "tipo='ricarica'", "[\"amenity\"=\"charging_station\"]", "amenity:charging_station"),
)
/** Le categorie che hanno un simbolo sulla mappa. */
val SULLA_MAPPA = listOf("benzinai", "farmacie", "stazioni", "fermate", "parcheggi", "bar", "tabacchi", "negozi", "pizzerie", "commerciali").map { id -> UTILI.first { it.id == id } }
