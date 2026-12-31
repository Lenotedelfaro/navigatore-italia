package it.navigatore.italia

import android.content.Context
import it.navigatore.core.TomTomRouter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

/** Prepara lo stile della mappa: sorgenti offline, percorso, traffico e segnalini. */
object Stile {
    /** Alba e tramonto di oggi, in millisecondi. */
    fun sole(lat: Double, lon: Double, quando: Long = System.currentTimeMillis()): Pair<Long, Long> {
        fun sen(g: Double) = Math.sin(Math.toRadians(g))
        val g = Calendar.getInstance().apply { timeInMillis = quando; set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0) }
        val n = Math.round(g.timeInMillis / 864e5 + 2440587.5 - 2451545); val js = n - lon / 360; val m = (357.5291 + 0.98560028 * js) % 360
        val l = (m + 1.9148 * sen(m) + 0.02 * sen(2 * m) + 0.0003 * sen(3 * m) + 282.9372) % 360; val jt = 2451545 + js + 0.0053 * sen(m) - 0.0069 * sen(2 * l); val d = Math.asin(sen(l) * sen(23.44))
        val w = Math.toDegrees(Math.acos(((sen(-0.833) - sen(lat) * Math.sin(d)) / (Math.cos(Math.toRadians(lat)) * Math.cos(d))).coerceIn(-1.0, 1.0))) / 360
        fun data(j: Double) = ((j - 2440587.5) * 864e5).toLong()
        return data(jt - w) to data(jt + w)
    }
    fun notte(m: Memoria, lat: Double, lon: Double, ora: Long = System.currentTimeMillis()): Boolean = when (m.notte) {
        "sempre" -> true; "mai" -> false
        "orario" -> { val c = Calendar.getInstance().apply { timeInMillis = ora }; val x = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); if (m.notteDa <= m.notteA) x >= m.notteDa && x < m.notteA else x >= m.notteDa || x < m.notteA }
        else -> { val (a, t) = sole(lat, lon, ora); ora < a || ora >= t }
    }
    /** Colori dei pannelli per uno stile della mappa. */
    fun famiglia(s: String) = when (s) { "realistico", "rilievo", "essenziale", "contrasto" -> "giorno"; "realistico-notte" -> "notte"; "satellite-notte", "rilievo-notte" -> "satellite"; "essenziale-notte", "contrasto-notte" -> "nero"; else -> s }
    /** La notte scurisce lo stile scelto, senza sostituirlo. */
    fun nome(scelto: String, notte: Boolean) = if (!notte) scelto else if (scelto == "giorno") "notte" else "$scelto-notte"

    /** Colore della strada già percorsa: si distingue dal blu del percorso, dal traffico e dal fondo di giorno e di notte. */
    private const val PERCORSA = "#8b97a4"

    private fun arr(vararg v: Any) = JSONArray().apply { v.forEach { put(it) } }
    private fun obj(vararg p: Pair<String, Any>) = JSONObject().apply { p.forEach { put(it.first, it.second) } }
    private fun vuoto() = obj("type" to "geojson", "data" to obj("type" to "FeatureCollection", "features" to JSONArray()))
    private fun largo(k: Double) = arr("interpolate", arr("exponential", 1.5), arr("zoom"), 6, 3.5 * k, 13, 6 * k, 16, 15 * k, 18, 30 * k, 20, 62 * k, 22, 110 * k)

    /** L'indirizzo dei riquadri di TomTom: con la chiave propria, oppure tramite il sito che ha la sua. */
    private fun tt(via: String, chiave: String) = if (chiave == TomTomRouter.SITO) "${TomTomRouter.casa}?tt=$via" else "https://api.tomtom.com$via?key=$chiave"

    fun crea(c: Context, nome: String, mappe: List<File>, online: Boolean, chiave: String, traffico: Boolean, piedi: Boolean, archivio: Boolean, leggero: Boolean): String {
        val j = JSONObject(String(Risorse.byte(c, "stili/$nome.json")))
        val sprite = j.getString("sprite").removePrefix("asset://"); j.put("sprite", Risorse.indirizzo(c, sprite, "$sprite.json"))
        val src = j.getJSONObject("sources"); val col = j.getJSONObject("metadata").getJSONObject("colori")
        // online si usa la mappa in rete, altrimenti quelle salvate; se ci sono entrambe vincono i file locali
        val locali = mappe.mapIndexed { i, f -> "mappa$i" to "pmtiles://file://${f.absolutePath}" }
        val vet = if (locali.isEmpty()) listOf("mappa") else locali.map { it.first } + if (online) listOf("mappa") else emptyList()
        locali.forEach { (id, u) -> src.put(id, obj("type" to "vector", "url" to u)) }
        if (nome.startsWith("satellite") && chiave.isNotEmpty()) src.put("satellite", obj("type" to "raster", "tileSize" to 256, "maxzoom" to 19, "tiles" to arr(tt("/map/1/tile/sat/main/{z}/{x}/{y}.jpg", chiave)), "attribution" to "© TomTom"))
        for (s in listOf("percorso", "alternative", "fatta", "fatta-ora", "segni", "velox", "mobili", "punti", "punto-scelto", "curve", "cartellini", "iscritti", "attivita", "amici")) src.put(s, vuoto())
        // la linea del percorso si disegna subito, senza mettersi in coda dietro ai pezzi di mappa: altrimenti, senza rete, può mancare per minuti
        for (s in listOf("percorso", "alternative", "fatta", "fatta-ora", "curve")) src.getJSONObject(s).put("synchronousUpdate", true).put("maxzoom", 15)
        val conTraffico = traffico && chiave.isNotEmpty() && online
        if (conTraffico) src.put("traffico", obj("type" to "raster", "tileSize" to 256, "tiles" to arr(tt("/traffic/map/4/tile/flow/relative0/{z}/{x}/{y}.png", chiave)), "attribution" to "© TomTom"))

        fun riga(id: String, s: String, colore: Any, k: Double, extra: JSONObject = JSONObject(), tondo: Boolean = true) = obj("id" to id, "type" to "line", "source" to s,
            "layout" to obj("line-cap" to if (tondo) "round" else "butt", "line-join" to "round"), "paint" to extra.put("line-color", colore).put("line-width", largo(k)))
        // mentre si sceglie ogni strada ha il colore del suo riquadro, in guida quello del tema
        fun suo(senza: String) = arr("to-color", arr("coalesce", arr("get", "colore"), senza))
        val percorso = buildList {
            if (conTraffico) add(obj("id" to "traffico", "type" to "raster", "source" to "traffico", "paint" to obj("raster-opacity" to (if (col.optBoolean("scuro")) 0.7 else 0.85).let { arr("interpolate", arr("linear"), arr("zoom"), 15.5, it, 17.3, it * 0.45, 18.6, 0) })))
            add(riga("alt-bordo", "alternative", arr("case", arr("has", "colore"), col.getString("bordo"), col.getString("bordoAlternativa")), 1.05)); add(riga("alt", "alternative", suo(col.getString("alternativa")), 0.7))
            add(riga("perc-bordo", "percorso", col.getString("bordo"), 1.4))
            add(riga("amici-bordo", "amici", "#ffffff", 1.1)); add(riga("amici", "amici", "#c2189b", 0.75))
            add(if (piedi) riga("perc", "percorso", suo(col.getString("percorso")), 0.8, obj("line-dasharray" to arr(0.01, 1.6))) else riga("perc", "percorso", suo(col.getString("percorso")), 1.0))
            // la strada già fatta copre il percorso con un altro colore, bordo compreso
            for (s in listOf("fatta", "fatta-ora")) { add(riga("$s-bordo", s, col.getString("bordo"), 1.4)); add(riga(s, s, PERCORSA, 1.02)) }
        }
        val velo = riga("perc-velo", "percorso", suo(col.getString("percorso")), 0.8, obj("line-opacity" to 0.3)).put("minzoom", 14.6)
        // curve strette e discese ripide ancora da fare, in giallo sulla strada
        val curve = riga("curve", "curve", "#ffc21a", 0.62).put("minzoom", 11)
        val veli = listOf(velo, curve) + listOf("fatta", "fatta-ora").map { riga("$it-velo", it, PERCORSA, 0.8, obj("line-opacity" to 0.7)).put("minzoom", 14.6) }
        val vecchi = j.getJSONArray("layers"); val nuovi = JSONArray()
        for (i in 0 until vecchi.length()) {
            val l = vecchi.getJSONObject(i); val id = l.getString("id")
            if (id == "ancora-percorso") { percorso.forEach { nuovi.put(it) }; continue }
            if ((id == "satellite" || id == "rilievo") && !online) continue
            if (id == "luoghi-utili") veli.forEach { nuovi.put(it) }
            if (leggero && l.optString("type") == "fill-extrusion") continue // i palazzi in 3D sono la parte che consuma di più
            // distributori, parcheggi, bar e stazioni li disegnano i punti: quelli della mappa sarebbero doppioni. Le altre categorie si accendono dal menu, senza rifare la mappa
            if (id in setOf("utile-benzinai", "utile-farmacie", "utile-parcheggi", "utile-bar", "utile-stazioni")) continue
            if (id.startsWith("utile-")) l.getJSONObject("layout").put("visibility", "none")
            if (id == "luoghi-utili") l.put("filter", arr("==", arr("get", "class"), "-"))
            // bar, tabacchi e negozi dell'archivio al posto di quelli della mappa, che nei paesi ne conosce pochi. I nomi si vedono solo da vicino: guidando restano i simboli
            if (archivio && id in setOf("utile-negozi", "utile-tabacchi")) { val k = id.removePrefix("utile-"); val pt = l.getJSONObject("paint")
                nuovi.put(obj("id" to "$id-archivio", "type" to "symbol", "source" to "attivita", "minzoom" to if (k == "negozi") 15.0 else 14.5, "filter" to arr("==", arr("get", "tipo"), k), "layout" to JSONObject(l.getJSONObject("layout").toString()).put("symbol-sort-key", arr("get", "ordine")).put("text-field", arr("step", arr("zoom"), "", 17.6, arr("get", "name"))), "paint" to pt)); continue }
            if (l.optString("source") != "mappa") { nuovi.put(l); continue }
            // fuori dalle zone salvate serve la mappa in rete; dentro, disegnarla due volte rallenta e raddoppia i nomi
            for (s in vet) {
                val n = JSONObject(l.toString()).put("source", s)
                if (s != vet[0]) n.put("id", "$id-$s")
                if (s == "mappa" && locali.isNotEmpty() && l.getString("type") in setOf("symbol", "fill-extrusion")) continue
                nuovi.put(n)
            }
        }
        val scuro = col.optBoolean("scuro") || nome.endsWith("notte") || nome.startsWith("satellite"); val testo = obj("text-color" to if (scuro) "#ffffff" else "#23303a", "text-halo-color" to if (scuro) "#101418" else "#ffffff", "text-halo-width" to 1.6)
        val grande = arr("interpolate", arr("linear"), arr("zoom"), 11, 0.85, 17, 1.12); val accesa = arr("==", arr("get", "accesa"), true); val piu = arr(">", arr("get", "n"), 1); val sopra = arr("get", "testo")
        // le farmacie aperte di sera e nei festivi si accendono di verde
        nuovi.put(obj("id" to "alone-largo", "type" to "circle", "source" to "punti", "filter" to accesa, "paint" to obj("circle-color" to "#1dff7a", "circle-radius" to arr("interpolate", arr("linear"), arr("zoom"), 10, 12, 16, 44), "circle-blur" to 1, "circle-opacity" to if (scuro) 0.75 else 0.6)))
        nuovi.put(obj("id" to "alone", "type" to "circle", "source" to "punti", "filter" to accesa, "paint" to obj("circle-color" to "#5cffa2", "circle-radius" to arr("interpolate", arr("linear"), arr("zoom"), 10, 7, 16, 24), "circle-blur" to 0.6, "circle-opacity" to 0.85)))
        nuovi.put(obj("id" to "punti-nomi", "type" to "symbol", "source" to "punti", "minzoom" to 14.5, "layout" to obj("text-field" to arr("get", "nome"), "text-font" to arr("Overpass Medium"), "text-size" to 12, "text-offset" to arr("case", arr("==", sopra, ""), arr("literal", arr(0, 1.4)), arr("literal", arr(0, 2.85))), "text-anchor" to "top", "text-max-width" to 9, "text-padding" to 1), "paint" to JSONObject(testo.toString())))
        nuovi.put(obj("id" to "punto-scelto", "type" to "symbol", "source" to "punto-scelto", "layout" to obj("icon-image" to "scelto", "icon-size" to grande, "icon-allow-overlap" to true, "icon-ignore-placement" to true)))
        nuovi.put(obj("id" to "punti", "type" to "symbol", "source" to "punti", "layout" to obj("icon-image" to arr("get", "icona"), "icon-size" to grande, "icon-padding" to 1, "icon-allow-overlap" to true, "symbol-sort-key" to arr("get", "ordine"), "text-field" to sopra, "text-font" to arr("Overpass Bold"), "text-size" to arr("interpolate", arr("linear"), arr("zoom"), 12, 13, 17, 15.5), "text-offset" to arr(0, 1.1), "text-anchor" to "top", "text-optional" to true, "text-padding" to 0),
            "paint" to obj("icon-opacity" to arr("case", arr("==", arr("get", "spenta"), true), 0.6, 1), "text-color" to arr("case", accesa, if (scuro) "#8dffbc" else "#006b34", if (scuro) "#ffd23f" else "#a83a00"), "text-halo-color" to if (scuro) "#101418" else "#ffffff", "text-halo-width" to 2.2)))
        // quanti ce ne sono, quando il simbolo ne raccoglie più d'uno
        nuovi.put(obj("id" to "punti-cifra", "type" to "symbol", "source" to "punti", "filter" to piu, "layout" to obj("icon-image" to "cerchio", "icon-offset" to arr(13, -13), "icon-allow-overlap" to true, "icon-ignore-placement" to true, "text-field" to arr("get", "cifra"), "text-font" to arr("Overpass Bold"), "text-size" to 11.5, "text-offset" to arr(1.13, -1.01), "text-allow-overlap" to true, "text-ignore-placement" to true), "paint" to obj("text-color" to "#ffffff")))
        run {
            nuovi.put(obj("id" to "utile-iscritti", "type" to "circle", "source" to "iscritti", "minzoom" to 9.5, "layout" to obj("visibility" to "none"), "paint" to obj("circle-radius" to arr("interpolate", arr("linear"), arr("zoom"), 10, 5, 16, 10), "circle-color" to "#0a7d74", "circle-stroke-color" to "#ffffff", "circle-stroke-width" to 2.5)))
            nuovi.put(obj("id" to "utile-iscritti-nomi", "type" to "symbol", "source" to "iscritti", "minzoom" to 13, "layout" to obj("visibility" to "none", "text-field" to arr("get", "name"), "text-font" to arr("Overpass Bold"), "text-size" to 13, "text-offset" to arr(0, 1.1), "text-anchor" to "top", "text-optional" to true, "text-max-width" to 9), "paint" to JSONObject(testo.toString())))
        }
        nuovi.put(obj("id" to "mobili", "type" to "symbol", "source" to "mobili", "minzoom" to 10, "layout" to obj("icon-image" to "velox-mobile", "icon-allow-overlap" to true)))
        nuovi.put(obj("id" to "velox", "type" to "symbol", "source" to "velox", "minzoom" to 11, "layout" to obj("icon-image" to "autovelox", "icon-allow-overlap" to true)))
        // quasi trasparente: serve per leggere il nome della via in cui si è. Con opacità zero la libreria salterebbe il livello
        for (s in vet) nuovi.put(obj("id" to "via-qui-$s", "type" to "line", "source" to s, "source-layer" to "transportation_name", "minzoom" to 12, "paint" to obj("line-color" to "#ffffff", "line-opacity" to 0.004, "line-width" to 1)))
        val punto = arr("==", arr("geometry-type"), "Point")
        nuovi.put(obj("id" to "amici-punti", "type" to "circle", "source" to "amici", "filter" to punto, "paint" to obj("circle-radius" to 11, "circle-color" to "#c2189b", "circle-stroke-color" to "#ffffff", "circle-stroke-width" to 3)))
        nuovi.put(obj("id" to "amici-nomi", "type" to "symbol", "source" to "amici", "filter" to punto, "layout" to obj("text-field" to arr("get", "nome"), "text-font" to arr("Overpass Bold"), "text-size" to 14, "text-offset" to arr(0, 1.5), "text-anchor" to "top", "text-allow-overlap" to true), "paint" to obj("text-color" to "#8d0f70", "text-halo-color" to "#ffffff", "text-halo-width" to 2)))
        nuovi.put(obj("id" to "segni", "type" to "symbol", "source" to "segni", "layout" to obj("icon-image" to arr("get", "icona"), "icon-anchor" to "bottom", "icon-allow-overlap" to true)))
        // il tempo di ogni itinerario, scritto sulla sua strada
        nuovi.put(obj("id" to "cartellini", "type" to "symbol", "source" to "cartellini", "layout" to obj("icon-image" to arr("get", "icona"), "icon-anchor" to "bottom", "icon-offset" to arr(0, -6), "icon-allow-overlap" to true, "icon-ignore-placement" to true)))
        j.put("layers", nuovi)
        return j.toString()
    }
}
