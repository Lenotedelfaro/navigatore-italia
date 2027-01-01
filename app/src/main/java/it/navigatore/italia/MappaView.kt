package it.navigatore.italia

import android.annotation.SuppressLint
import android.content.Context
import android.view.Choreographer
import android.view.Gravity
import android.widget.FrameLayout
import it.navigatore.core.Citta
import it.navigatore.core.Geo
import it.navigatore.core.Itinerari
import it.navigatore.core.NavEngine
import it.navigatore.core.Punti
import it.navigatore.core.Route
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.exp

private const val VUOTO = """{"type":"FeatureCollection","features":[]}"""

/** Mappa e veicolo, tenuti allineati fotogramma per fotogramma. */
@SuppressLint("ViewConstructor")
class MappaView(ctx: Context, private val m: Motore, /** Vero sullo schermo dell'auto: lì l'inquadratura è sua e i margini li dice Android Auto. */ private val inAuto: Boolean = false, /** Di notte lo schermo resta scuro anche mentre la mappa si carica. */ buio: Boolean = m.notte) : FrameLayout(ctx), Choreographer.FrameCallback {
    /** La parte libera da schede e tasti, in pixel; sul telefono non serve. */
    var libera2: android.graphics.Rect? = null
    /** Sullo schermo dell'auto giorno e notte li decide l'auto; null sul telefono. */
    var notteAuto: Boolean? = null
    private val notte get() = notteAuto ?: m.notte
    private val nomeStile get() = m.stileDi(notte)
    /** I margini in pixel quando la mappa segue l'auto sul suo schermo: sinistra, alto, destra, basso. */
    private fun bordi(quota: Double): DoubleArray? { val r = libera2?.takeIf { inAuto && it.width() > 40 && it.height() > 40 } ?: return null; return doubleArrayOf(r.left.toDouble(), r.top + r.height() * quota, (width - r.right).coerceAtLeast(0).toDouble(), (height - r.bottom).coerceAtLeast(0).toDouble()) }
    private var segueSua = true
    /** La mappa segue l'auto. */
    var segue: Boolean get() = if (inAuto) segueSua else m.segue; set(v) { if (inAuto) segueSua = v else m.segue = v }
    private val densita get() = resources.displayMetrics.density
    val mappa = MapView(ctx, org.maplibre.android.maps.MapLibreMapOptions.createFromAttributes(ctx).foregroundLoadColor(if (buio) 0xff14181f.toInt() else 0xffeeefe5.toInt()))
    val veicolo = VeicoloView(ctx)
    private var map: MapLibreMap? = null
    /** Nullo finché la mappa non è pronta, e anche dopo che è stata chiusa. */
    private var stile: Style? = null
        get() = field?.takeIf { it.isFullyLoaded }
    private val q = Inquadratura()
    private var caricato = ""
    private val inviati = HashMap<String, String>()
    private var attiva = false

    // posizione mostrata, che insegue quella rilevata
    private var pLat = 0.0; private var pLon = 0.0; private var pDir = 0.0; private var pronta = false; private var ultimo = 0L
    private var zoom = 17.2
    /** Quanto la persona ha ingrandito o rimpicciolito durante la guida. */
    private var margine = -1.0; private val lati = DoubleArray(3)
    /** Quando i tasti dell'auto compaiono o spariscono la mappa si sposta piano, non a scatti. */
    private fun piano(k: Int, x: Double, dt: Double): Double { lati[k] = if (margine < 0 || Math.abs(x - lati[k]) < .5) x else lati[k] + (x - lati[k]) * (1 - exp(-dt * 4.0)); return lati[k] }
    private var extra = 0.0

    init {
        mappa.onCreate(null)
        addView(mappa, LayoutParams(-1, -1)); addView(veicolo, LayoutParams(-1, -1))
        veicolo.isClickable = false
        mappa.getMapAsync { x ->
            map = x; mappa.addOnDidFinishRenderingFrameListener { intera, _, _ -> disegnati++; if (intera) completa = System.nanoTime() }
            x.setMaxPitchPreference(60.0)
            x.uiSettings.apply { isCompassEnabled = false; isLogoEnabled = false; isAttributionEnabled = !inAuto /* in auto la scritta è nel quadro */; attributionGravity = Gravity.BOTTOM or Gravity.START; setAttributionMargins(12, 0, 0, 12) }
            x.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(42.3, 12.5)).zoom(4.8).build()))
            // se la posizione è arrivata prima della mappa, chi è fermo resterebbe a guardare tutta l'Italia finché non si muove
            if (m.guida == null && m.meta == null && m.visto == null) m.posizione?.let { centra(it.lat, it.lon) }
            x.addOnCameraMoveStartedListener { r -> if (r == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) { segue = false; tocco() } }
            x.addOnCameraMoveListener { if (!segue && !libera && mossa) toccata = System.nanoTime() }; x.addOnCameraIdleListener { mossa = false; cartellini() }
            x.addOnMapLongClickListener { p -> m.vaiA(Luogo("Punto sulla mappa", "", p.latitude, p.longitude)); true }
            x.addOnMapClickListener { p -> if (!toccaPunto(x, p) && (m.guida != null || !toccaLuogo(x, p))) { if (m.punti.menu.not()) m.punti.chiudi(); m.toccaMappa(p.latitude, p.longitude) }; true }
            aggiornaStile(); if (inAuto || !m.auto) domande()
            m.contaCartelli = { prima -> stile?.let { s -> val l = s.layers.filterIsInstance<org.maplibre.android.style.layers.SymbolLayer>().filter { it.id.startsWith("sigle-strade") }; if (prima) l.forEach { it.setProperties(org.maplibre.android.style.layers.PropertyFactory.symbolSpacing(420f)) }
                postDelayed({ val v = try { x.queryRenderedFeatures(android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat()), *l.map { it.id }.toTypedArray()) } catch (e: Exception) { emptyList() }; android.util.Log.i("navigatore", "cartelli ${if (prima) "prima" else "adesso"}: " + v.groupingBy { it.getStringProperty("ref") }.eachCount() + " zoom %.1f".format(java.util.Locale.ROOT, x.cameraPosition.zoom)) }, if (prima) 9000 else 100) } }
        }
    }

    // --- punti di interesse ---
    private var gruppi: List<List<Punti.Punto>> = emptyList()
    /** Un tocco vale anche poco fuori dal simbolo: guidando non si prende la mira. */
    private fun toccaPunto(x: MapLibreMap, p: LatLng): Boolean { if (stile == null) return false; val c = x.projection.toScreenLocation(p); val r = 16 * densita
        val g = try { x.queryRenderedFeatures(android.graphics.RectF(c.x - r, c.y - r, c.x + r, c.y + r), "punti") } catch (e: Exception) { return false }.mapNotNull { f -> gruppi.getOrNull(f.getNumberProperty("i").toInt()) }.minByOrNull { val z = x.projection.toScreenLocation(LatLng(it[0].lat, it[0].lon)); Math.hypot((z.x - c.x).toDouble(), (z.y - c.y).toDouble()) } ?: return false
        m.punti.tocca(if (m.guida != null) g.take(1) else g); return true }
    /** Le domande che il motore fa alla mappa già arrivata: niente rete in più e nessuna posizione inviata. */
    private fun chiediAllaMappa(x: MapLibreMap) {
        fun vettori(s: Style) = s.sources.filterIsInstance<org.maplibre.android.style.sources.VectorSource>()
        fun linee(g: org.maplibre.geojson.Geometry?) = when (g) { is org.maplibre.geojson.LineString -> listOf(g.coordinates()); is org.maplibre.geojson.MultiLineString -> g.coordinates(); else -> emptyList() }
        fun anelli(g: org.maplibre.geojson.Geometry?) = when (g) { is org.maplibre.geojson.Polygon -> listOf(g.coordinates()); is org.maplibre.geojson.MultiPolygon -> g.coordinates(); else -> emptyList() }
        fun piatto(a: List<org.maplibre.geojson.Point>) = DoubleArray(a.size * 2) { if (it % 2 == 0) a[it / 2].latitude() else a[it / 2].longitude() }
        m.pericoli.sospeso = f@{ punti -> val s = stile ?: return@f null; val b = x.projection.visibleRegion.latLngBounds; val dentro = punti.filter { b.contains(LatLng(it[0], it[1])) }; if (dentro.size < 4) return@f null
            val l = vettori(s).flatMap { it.querySourceFeatures(arrayOf("transportation"), Expression.any(Expression.eq(Expression.get("brunnel"), "tunnel"), Expression.eq(Expression.get("brunnel"), "bridge"))) }.flatMap { linee(it.geometry()) }
            dentro.count { p -> l.any { g -> (1 until g.size).any { Geo.project(p[0], p[1], g[it - 1].latitude(), g[it - 1].longitude(), g[it].latitude(), g[it].longitude())[1] < 12 } } } > dentro.size / 3 }
        var chiesto: DoubleArray? = null; var risposta: Boolean? = null
        m.fraLeCase = c@{ la, lo -> chiesto?.let { if (risposta != null && Geo.dist(it[0], it[1], la, lo) < 70) return@c risposta }; val s = stile ?: return@c null; if (x.cameraPosition.zoom < 12.5) return@c null
            val zone = vettori(s).flatMap { it.querySourceFeatures(arrayOf("landuse"), null) }.mapNotNull { f -> val c = f.getStringProperty("class") ?: return@mapNotNull null; val casa = c in Citta.CASE; if (!casa && c !in Citta.FABBRICHE) null else casa to anelli(f.geometry()) }.flatMap { (casa, l) -> l.map { Citta.Zona(casa, it.map(::piatto)) } }
            var r = Citta.fraLeCase(zone, -1.0, la, lo)
            if (r == false) { // molti centri storici sulla mappa non hanno un contorno: lì si contano gli edifici, in un quadrato di circa duecento metri
                val y = 100 / 111_320.0; val z = y / Math.cos(Math.toRadians(la)); var area = 0.0; var viste = 0
                for (g in vettori(s).flatMap { it.querySourceFeatures(arrayOf("building"), null) }) { viste++; for (p in anelli(g.geometry())) for (a in p) { var sa = 0.0; var so = 0.0; for (q in a) { sa += q.latitude(); so += q.longitude() }; if (Math.abs(sa / a.size - la) < y && Math.abs(so / a.size - lo) < z) area += Citta.area(piatto(a)) } }
                if (viste == 0 && zone.isEmpty() && System.nanoTime() - completa > 6_000_000_000L) return@c null; r = Math.abs(area) / 40_000 >= .08 }
            chiesto = doubleArrayOf(la, lo); risposta = r; r }
        // fermi sulla carreggiata, per esempio in coda: lo dice la strada disegnata sotto l'auto
        m.inStradaMappa = i@{ la, lo -> val s = stile ?: return@i true; val c = x.projection.toScreenLocation(LatLng(la, lo)); if (c.x < 0 || c.y < 0 || c.x > width || c.y > height || x.cameraPosition.zoom < 12) return@i true
            val k = maxOf(4 * densita, (12 / x.projection.getMetersPerPixelAtLatitude(la)).toFloat()); val strati = s.layers.filterIsInstance<org.maplibre.android.style.layers.LineLayer>().filter { it.sourceLayer == "transportation" }.map { it.id }.toTypedArray()
            try { x.queryRenderedFeatures(android.graphics.RectF(c.x - k, c.y - k, c.x + k, c.y + k), *strati).any { f -> !(if (f.hasNonNullValueForProperty("class")) f.getStringProperty("class") else "").contains(Regex("service|track|path|pier|rail|transit|ferry")) && linee(f.geometry()).any { g -> (1 until g.size).any { Geo.project(la, lo, g[it - 1].latitude(), g[it - 1].longitude(), g[it].latitude(), g[it].longitude())[1] < 9 } } } } catch (e: Exception) { true } }
    }
    private var completa = 0L

    /** Tocco su una pizzeria, un tabacchi o un luogo degli iscritti: diventa la destinazione. */
    private fun toccaLuogo(x: MapLibreMap, p: LatLng): Boolean {
        val ids = stile?.layers?.map { it.id }?.filter { it.startsWith("utile-") } ?: return false; if (ids.isEmpty()) return false
        val c = x.projection.toScreenLocation(p); val r = 18 * resources.displayMetrics.density
        val f = x.queryRenderedFeatures(android.graphics.RectF(c.x - r, c.y - r, c.x + r, c.y + r), *ids.toTypedArray()).firstOrNull { it.geometry() is org.maplibre.geojson.Point } ?: return false
        val g = f.geometry() as org.maplibre.geojson.Point; fun t(k: String) = if (f.hasNonNullValueForProperty(k)) f.getStringProperty(k) else ""
        if (f.hasNonNullValueForProperty("iscritto")) { val id = f.getNumberProperty("iscritto").toInt(); m.vaiA((m.iscritti.tutti.firstOrNull { it.id == id } ?: return false).luogo()); return true }
        val tipo = f.getStringProperty("icona")?.let { "farmacia" } ?: if (f.hasProperty("tutti") || t("class") == "fuel") "benzinaio" else if (t("tipo").isNotEmpty()) t("tipo") else if (t("subclass") in setOf("mall", "department_store")) "commerciali" else when (t("class")) { "railway" -> "stazioni"; "bus" -> "fermate"; "parking" -> "parcheggi"; "bar", "cafe", "beer" -> "bar"; "restaurant", "fast_food" -> "pizzerie"; else -> if (t("subclass") == "tobacco") "tabacchi" else "negozi" }
        m.vaiA(Luogo(t("name:it").ifEmpty { t("name").ifEmpty { UTILI.firstOrNull { it.id == tipo }?.generico ?: "Distributore" } }, "", g.latitude(), g.longitude(), tipo)); return true
    }

    /** Ricarica lo stile se è cambiato qualcosa. */
    fun aggiornaStile() {
        val x = map ?: return
        val json = m.stileMappa(nomeStile)
        if (json == caricato) return
        caricato = json; stile = null
        x.setStyle(Style.Builder().fromJson(json)) { s -> stile = s; inviati.clear(); m.mappaPronta = true; dati() }
        veicolo.notte(notte)
    }

    /** Percorso, alternative e segnalini. */
    fun dati() {
        val s = stile ?: return
        // due invii ravvicinati degli stessi dati possono lasciare la linea vuota: si manda solo ciò che cambia
        fun metti(id: String, g: String) { if (inviati[id] != g) { inviati[id] = g; s.getSourceAs<GeoJsonSource>(id)?.setGeoJson(g) } }
        fun insieme(f: List<String>) = """{"type":"FeatureCollection","features":[${f.joinToString(",")}]}"""
        fun punto(la: Double, lo: Double, i: String) = """{"type":"Feature","properties":{"icona":"$i"},"geometry":{"type":"Point","coordinates":[$lo,$la]}}"""
        fun linea(r: Route, colore: Int? = null) = if (colore == null) r.toGeoJson() else r.toGeoJson().replaceFirst("\"properties\":{}", "\"properties\":{\"colore\":\"#%06x\"}".format(colore and 0xffffff))
        // la strada dopo la sosta: intera mentre si sceglie, più chiara mentre si va alla sosta. Mentre si sceglie ogni strada ha il colore del suo riquadro
        val g = m.guida; val l = m.lista; val colorate = g == null && (l.size > 1 || m.cercaAltre); fun colore(i: Int) = if (colorate) l.getOrNull(i)?.let { Itinerari.colore(it.k, scura) } else null
        fun tratti(i: Int): List<String> { val t = if (g == null) l.getOrNull(i)?.x?.r?.tratti else null; return t?.map { linea(it, colore(i)) } ?: listOfNotNull(m.percorsi.getOrNull(i)?.let { linea(it, colore(i)) }) }
        val r = g?.route ?: m.percorsi.getOrNull(m.scelto); val dopo = m.dopo
        val visto = m.visto.takeIf { r == null }; val lv = visto?.punti?.takeIf { it.size > 1 }
        metti("percorso", insieme(if (g != null) listOf(linea(g.route)) else if (r != null) tratti(m.scelto) + (if (dopo != null && l.getOrNull(m.scelto)?.x?.r?.tratti == null) listOf(linea(dopo)) else emptyList()) else listOfNotNull(lv?.joinToString(",", """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[""", "]}}") { "[${it[1]},${it[0]}]" })))
        metti("alternative", insieme(if (g != null) listOfNotNull(dopo?.let { linea(it) }, m.proposta?.let { linea(it.route, Itinerari.colore("b", scura)) }) else m.percorsi.indices.filter { it != m.scelto }.flatMap(::tratti)))
        metti("segni", insieme(listOfNotNull(m.sosta?.let { punto(it.lat, it.lon, "tappa") }, m.finale?.let { punto(it.lat, it.lon, "arrivo") }, m.meta?.takeIf { it !== m.sosta }?.let { punto(it.lat, it.lon, "arrivo") } ?: lv?.last()?.let { punto(it[0], it[1], "arrivo") }, m.memoria.sosta?.takeIf { m.sosta == null }?.let { punto(it.lat, it.lon, "sosta") })))
        metti("curve", insieme(if (g == null) emptyList() else m.pericoli.tratti(m.stato?.along ?: 0.0).map { t -> t.joinToString(",", """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[""", "]}}") { "[${it[1]},${it[0]}]" } }))
        altri(s); cartellini()
        metti("amici", amici())
        metti("mobili", insieme(m.mobili.map { punto(it.lat, it.lon, "velox-mobile") }))
        metti("velox", insieme(m.velox.map { punto(it[0], it[1], "autovelox") }))
    }

    /** La mappa sotto è scura: di notte o con le foto dal satellite. */
    private val scura get() = notte || nomeStile.startsWith("satellite")
    /** Le categorie che la mappa disegna da sé non sanno stare lungo il percorso: in viaggio si vedono solo se si è chiesto di vedere tutto attorno. */
    private fun altri(s: Style) { val tutto = !(m.guida != null && m.punti.strada); for (y in s.layers) { val id = y.id; if (!id.startsWith("utile-")) continue; val k = id.removePrefix("utile-").substringBefore('-'); val si = m.punti.acceso(k) && (tutto || k == "iscritti"); y.setProperties(PropertyFactory.visibility(if (si) Property.VISIBLE else Property.NONE)) } }

    // --- il tempo di ogni itinerario, scritto sulla sua strada ---
    private fun cartellino(t: String, colore: Int, piu: Boolean): android.graphics.Bitmap { val d = densita; val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 15 * d; typeface = try { context.resources.getFont(R.font.overpass_bold) } catch (e: Exception) { android.graphics.Typeface.DEFAULT_BOLD } }
        val w = p.measureText(t) + 20 * d; val h = 30 * d; val b = android.graphics.Bitmap.createBitmap(w.toInt() + 2, h.toInt() + 2, android.graphics.Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); val f = android.graphics.RectF(1.5f * d, 1.5f * d, w - 1.5f * d, h - 1.5f * d)
        val segno = if (scura) 0xff10141a.toInt() else 0xffffffff.toInt(); p.color = colore; c.drawRoundRect(f, 9 * d, 9 * d, p); p.style = android.graphics.Paint.Style.STROKE; p.strokeWidth = (if (piu) 3f else 2f) * d; p.color = segno; c.drawRoundRect(f, 9 * d, 9 * d, p); p.style = android.graphics.Paint.Style.FILL
        c.drawText(t, 10 * d, h / 2 - (p.ascent() + p.descent()) / 2 + d, p); b.density = resources.displayMetrics.densityDpi; return b }
    /** A mappa ferma sceglie per ogni strada il punto più libero dalle altre, dentro la parte che si vede. */
    private fun cartellini() {
        val s = stile ?: return; val x = map ?: return; val l = m.lista; fun metti(g: String) { if (inviati["cartellini"] != g) { inviati["cartellini"] = g; s.getSourceAs<GeoJsonSource>("cartellini")?.setGeoJson(g) } }
        if (m.guida != null || l.size < 2 || width == 0) { metti(VUOTO); return }; val d = densita; val z = libera2; val largo = width > height
        val sx = z?.left?.toFloat() ?: if (largo) minOf(440 * d, width * .5f) + 40 * d else 44 * d; val dx = z?.right?.toFloat() ?: (width - (if (largo) 70 else 130) * d); val su = z?.top?.toFloat() ?: if (largo) 40 * d else 100 * d; val giu = z?.bottom?.toFloat() ?: if (largo) height - 14 * d else height - m.foglio - 10 * d
        class Q(val la: Double, val lo: Double, val x: Float, val y: Float); val tutte = l.map { v -> (v.x.r.tratti?.toList() ?: listOf(v.x.r)).flatMap { r -> val k = maxOf(1, r.size() / 160); (0 until r.size() step k).map { val c = x.projection.toScreenLocation(LatLng(r.lat[it], r.lon[it])); Q(r.lat[it], r.lon[it], c.x, c.y) } }.filter { it.x > -50 * d && it.x < width + 50 * d && it.y > -50 * d && it.y < height + 50 * d } }
        val messi = ArrayList<Pair<Float, Float>>(); val f = ArrayList<String>()
        l.forEachIndexed { k, v -> var voto = -400.0; var q: Q? = null; for (p in tutte[k]) { val y = p.y - 8 * d; if (p.x < sx + 34 * d || p.x > dx - 34 * d || y - 30 * d < su || y > giu) continue
                var copre = 0; var lontano = 45.0; for ((j, o) in tutte.withIndex()) for (w in o) { if (Math.abs(w.x - p.x) < 36 * d && w.y > y - 32 * d && w.y < y + 2 * d) copre++; if (j != k) lontano = minOf(lontano, Math.hypot((w.x - p.x).toDouble(), (w.y - p.y).toDouble()) / d) }
                val t = lontano - copre * 2 - if (messi.any { Math.abs(it.first - p.x) < 82 * d && Math.abs(it.second - y) < 35 * d }) 500 else 0; if (t > voto) { voto = t; q = p } }
            val p = q ?: return@forEachIndexed; messi += p.x to p.y - 8 * d; val id = "tempo-$k-${v.k}-${Math.round(v.x.r.seconds / 60)}-${k == m.scelto}-$scura"; if (s.getImage(id) == null) s.addImage(id, cartellino(NavEngine.shortTime(v.x.r.seconds), Itinerari.colore(v.k, scura), k == m.scelto))
            f += """{"type":"Feature","properties":{"icona":"$id"},"geometry":{"type":"Point","coordinates":[${p.lo},${p.la}]}}""" }
        metti(f.joinToString(",", """{"type":"FeatureCollection","features":[""", "]}"))
    }

    private fun amici() = m.amici.amici.flatMap { a -> val v = a.viaggio; if (v == null) emptyList() else { val p = v.adesso(); listOf("""{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":${v.linea}}}""", """{"type":"Feature","properties":{"nome":${JSONObject.quote(a.nome)}},"geometry":{"type":"Point","coordinates":[${p[1]},${p[0]}]}}""") } }.joinToString(",", """{"type":"FeatureCollection","features":[""", "]}")
    private var amiciT = 0L
    /** Una volta al secondo gli amici in viaggio avanzano lungo la loro strada, anche fra una posizione e l'altra. */
    private fun amiciVivi(t: Long) { if (t - amiciT < 1_000_000_000L || m.amici.amici.none { it.viaggio != null }) return; amiciT = t; val s = stile ?: return; val g = amici(); if (inviati["amici"] != g) { inviati["amici"] = g; s.getSourceAs<GeoJsonSource>("amici")?.setGeoJson(g) } }

    /**
     * La strada già percorsa. Ogni aggiornamento fa ridisegnare i pezzi di mappa della linea: farlo a ogni fotogramma su un telefono lento
     * bloccherebbe tutto il resto. Basta una volta al secondo, e solo dopo che la mappa ha disegnato almeno venti fotogrammi: il punto in cui cambia colore resta nascosto sotto il veicolo.
     */
    private var disegnata = -1; private var fattaT = 0L; private var fattaLa = 0.0; private var fattaLo = 0.0; private var fattaStile: Style? = null; @Volatile private var disegnati = 0; private var allora = 0
    private fun percorsa(t: Long) {
        val s = stile ?: return; val nuovo = fattaStile !== s; val ogni = if (m.risparmia) 2.5 else 1.0; if (!nuovo && (t - fattaT < ogni * 1e9 || disegnati - allora < 20)) return
        val f = m.fatta; val v = f.versione; val fermo = Math.abs(pLat - fattaLa) + Math.abs(pLon - fattaLo) < 3e-5
        if (!nuovo && v == disegnata && fermo) return
        if (nuovo || v != disegnata) { fattaStile = s; disegnata = v; s.getSourceAs<GeoJsonSource>("fatta")?.setGeoJson(f.chiusa()) }
        fattaT = t; allora = disegnati; fattaLa = pLat; fattaLo = pLon; s.getSourceAs<GeoJsonSource>("fatta-ora")?.setGeoJson(if (m.guida == null) VUOTO else f.recente(pLat, pLon, minOf(m.velocita * ogni / 2, 30.0)))
    }

    // --- aggancio alla strada quando si gira senza percorso ---
    private var strade: Array<String> = emptyArray(); private var stradeDi: Style? = null; private var agganciata: Posizione? = null
    private var dLat = 0.0; private var dLon = 0.0; private var dDir = -1.0
    /** Sposta l'auto sulla carreggiata più vicina che va nella stessa direzione: il GPS sbaglia di qualche metro e la metterebbe sui palazzi. */
    private fun aggancia(x: MapLibreMap, p: Posizione) {
        if (p === agganciata) return; agganciata = p
        if (m.modo == "piedi") { dLat = 0.0; dLon = 0.0; dDir = -1.0; return }
        if (m.velocita < 1.5) return // da fermi resta dove si è fermata
        val s = stile ?: return; if (stradeDi !== s) { stradeDi = s; strade = s.layers.filterIsInstance<org.maplibre.android.style.layers.LineLayer>().filter { it.sourceLayer == "transportation" }.map { it.id }.toTypedArray() }
        val c = x.projection.toScreenLocation(LatLng(p.lat, p.lon)); if (strade.isEmpty() || c.x < 0 || c.y < 0 || c.x > width || c.y > height) { dLat = 0.0; dLon = 0.0; dDir = -1.0; return }
        val leggi = System.nanoTime() - lettaAlle > 1_800_000_000L; val nomi = if (leggi) livelliVia(s) else emptyArray()
        val raggio = ((if (leggi) 28 else 22) / x.projection.getMetersPerPixelAtLatitude(p.lat)).toFloat().coerceIn(6f, 500f)
        var d = 20.0; var la = 0.0; var lo = 0.0; var dir = -1.0
        fun prova(l: List<org.maplibre.geojson.Point>) { for (i in 1 until l.size) { val a = l[i - 1]; val b = l[i]; val q = Geo.project(p.lat, p.lon, a.latitude(), a.longitude(), b.latitude(), b.longitude()); if (q[1] > d) continue
            val r = Geo.bearing(a.latitude(), a.longitude(), b.latitude(), b.longitude()); val g = Math.abs(Geo.angle(p.dir, r)); val scarto = minOf(g, 180 - g); if (scarto > 32) continue
            val costo = q[1] + scarto / 5; if (costo < d) { d = costo; la = a.latitude() + (b.latitude() - a.latitude()) * q[0]; lo = a.longitude() + (b.longitude() - a.longitude()) * q[0]; dir = if (g > 90) (r + 180) % 360 else r } } }
        try { val (conNome, altre) = x.queryRenderedFeatures(android.graphics.RectF(c.x - raggio, c.y - raggio, c.x + raggio, c.y + raggio), *strade, *nomi).partition { it.hasNonNullValueForProperty("name") || it.hasNonNullValueForProperty("ref") }
            for (f in altre.ifEmpty { conNome }) when (val g = f.geometry()) { is org.maplibre.geojson.LineString -> prova(g.coordinates()); is org.maplibre.geojson.MultiLineString -> g.coordinates().forEach(::prova); else -> Unit }
            if (nomi.isNotEmpty() && x.cameraPosition.zoom >= 12.5) scriviVia(conNome, null) } catch (e: Exception) { /* mappa in caricamento */ }
        if (dir >= 0) { dLat = la - p.lat; dLon = lo - p.lon; dDir = dir } else { dLat = 0.0; dLon = 0.0; dDir = -1.0 }
    }

    fun veicoloScelto() {
        val v = m.veicolo; val mio = m.modelloMio()
        veicolo.carica(if (v === MIO) "mio${mio.lastModified()}" else v.id + m.aggiornamenti.contenuti, { if (v === MIO) mio.readBytes() else Risorse.byte(context, "modelli/${v.id}.glb") }, v.lungo, if (v === MIO) m.memoria.giro else 0)
        veicolo.colora(m.memoria.colore(v.id))
    }

    // toccando la mappa si guarda altrove; dopo dieci secondi senza toccarla l'inquadratura torna sull'auto
    private var toccata = -20_000_000_000L; private var mossa = false; private var libera = false; private var liberaDa = 0L; private var controllata = 0L
    private fun tocco() { toccata = System.nanoTime(); mossa = true; libera = false }
    /** In guida si torna a seguire; senza guida si segue quando l'auto si muove, anche con un percorso tracciato e non ancora avviato. */
    private fun riprendi(x: MapLibreMap, t: Long) {
        if (t - controllata < 500_000_000L) return; controllata = t; val quieta = System.nanoTime() - toccata > 10_000_000_000L
        if (m.guida != null) { libera = false; if (!segue && quieta) segue = true; return }
        if (libera || !quieta || m.velocita < 2.5 || !pronta || m.visto != null || m.elenco || m.partenza != null || m.prova) return
        val c = x.cameraPosition; val alto = if (c.zoom >= if (m.meta != null) 15.0 else 13.0) minOf(c.zoom, 19.0) else 16.4; zoom = alto; libera = true; android.util.Log.i("navigatore", "inquadratura: segue l'auto senza guida, zoom %.1f, percorso ${m.meta != null}".format(java.util.Locale.ROOT, alto)); liberaDa = t + 1_250_000_000L
        x.animateCamera(CameraUpdateFactory.newCameraPosition(dietro(alto)), 1200)
    }
    private fun dietro(z: Double): CameraPosition { val largo = width > height; val sotto = if (m.meta != null && !largo) m.foglio.toDouble() else 0.0; val vista = m.memoria.vista
        return CameraPosition.Builder().target(LatLng(pLat, pLon)).zoom(z).bearing(if (vista == "nord") 0.0 else pDir).tilt(if (!m.tre) 0.0 else if (vista == "ampia") 45.0 else 55.0).apply { val b = bordi(.25); if (b != null) padding(b) else padding(if (largo && (m.meta != null || height > 500 * resources.displayMetrics.density)) width * 0.3 else 0.0, if (sotto > 0) 0.0 else height * 0.25, 0.0, sotto) }.build() }

    // il nome della via in cui si è: quella più vicina che va nella direzione dell'auto
    private var vie: Array<String> = emptyArray(); private var vieDi: Style? = null; private var senzaVia = 0; private var vistaAlle = 0L
    private var lettaAlle = 0L; private var lettaLat = 0.0; private var lettaLon = 0.0; private var lettaPer: it.navigatore.core.Maneuver? = null
    private fun livelliVia(s: Style): Array<String> { if (vieDi !== s) { vieDi = s; vie = s.layers.map { it.id }.filter { it.startsWith("via-qui") }.toTypedArray() }; return vie }
    /**
     * Chiedere alla mappa che cosa ha disegnato ferma l'app finché il disegno in corso non è finito, quindi va fatto di rado. In guida si chiede una volta per ogni strada
     * nuova del percorso e poi ogni venti secondi; senza guida, in movimento, il nome arriva dalla stessa lettura che tiene l'auto sulla carreggiata; da fermi non si chiede.
     */
    private fun viaQui(t: Long, x: MapLibreMap) {
        if (!pronta || t - vistaAlle < 1_000_000_000L) return; vistaAlle = t; val s = stile ?: return; val g = m.guida; val st = m.stato; val passati = System.nanoTime() - lettaAlle
        val u = if (g != null && st != null && st.su) g.route.maneuvers.lastOrNull { it.at <= st.along - 15 } ?: g.route.maneuvers.firstOrNull() else null
        if (u != null) { if (passati < (if (u !== lettaPer) 3_000_000_000L else if (m.risparmia) 45_000_000_000L else 20_000_000_000L)) return }
        else if (passati < (if (m.risparmia) 8_000_000_000L else 3_000_000_000L) || m.via != "" to "" && Geo.dist(pLat, pLon, lettaLat, lettaLon) < 12) return
        val l = livelliVia(s); val c = x.projection.toScreenLocation(LatLng(pLat, pLon)); val vede = l.isNotEmpty() && x.cameraPosition.zoom >= 12.5 && c.x >= 0 && c.y >= 0 && c.x <= width && c.y <= height
        if (!vede && u == null) return; lettaPer = u
        val r = (28 / x.projection.getMetersPerPixelAtLatitude(pLat)).toFloat().coerceIn(8f, 500f)
        try { scriviVia(if (vede) x.queryRenderedFeatures(android.graphics.RectF(c.x - r, c.y - r, c.x + r, c.y + r), *l) else emptyList(), u) } catch (e: Exception) { /* mappa in caricamento */ }
    }
    private fun sigla(r: String) = r.substringBefore(';').replace(Regex("^(SS|SP|SR|SC|A|RA)(?=\\d)"), "$1 ").trim()
    /** Sceglie il nome fra le strade lette dalla mappa; se lì non c'è vale quello scritto nel percorso. */
    private fun scriviVia(l: List<org.maplibre.geojson.Feature>, u: it.navigatore.core.Maneuver?) {
        lettaAlle = System.nanoTime(); lettaLat = pLat; lettaLon = pLon; var m0 = 26.0; var nome = "" to ""
        fun prova(l: List<org.maplibre.geojson.Point>, v: Pair<String, String>) { for (i in 1 until l.size) { val a = l[i - 1]; val b = l[i]; val q = Geo.project(pLat, pLon, a.latitude(), a.longitude(), b.latitude(), b.longitude()); if (q[1] > 26) continue; val g = Math.abs(Geo.angle(pDir, Geo.bearing(a.latitude(), a.longitude(), b.latitude(), b.longitude()))); val costo = q[1] + if (m.velocita > 2) minOf(g, 180 - g) / 5 else 0.0; if (costo < m0) { m0 = costo; nome = v } } }
        for (f in l) { fun p(k: String) = if (f.hasNonNullValueForProperty(k)) f.getStringProperty(k) else ""
            val v = sigla(p("ref")) to p("name:it").ifEmpty { p("name") }; if (v.first.isEmpty() && v.second.isEmpty()) continue
            when (val g = f.geometry()) { is org.maplibre.geojson.LineString -> prova(g.coordinates(), v); is org.maplibre.geojson.MultiLineString -> g.coordinates().forEach { prova(it, v) }; else -> Unit } }
        if (nome.first.isEmpty() && nome.second.isEmpty() && u != null) nome = sigla(u.ref) to u.street
        // un attimo senza nome, per esempio mentre la mappa si carica, non deve far sparire la scritta
        if (nome.first.isEmpty() && nome.second.isEmpty() && u == null && ++senzaVia < 3) return; senzaVia = 0
        if (m.via != nome) { m.via = nome; android.util.Log.i("navigatore", "via: ${nome.first} ${nome.second}") }
    }

    fun inquadra(rs: List<Route>) {
        val x = map ?: return; if (rs.isEmpty() || width == 0) return
        val b = LatLngBounds.Builder()
        rs.forEach { r -> for (i in 0 until r.size() step maxOf(1, r.size() / 200)) b.include(LatLng(r.lat[i], r.lon[i])); b.include(LatLng(r.lat.last(), r.lon.last())) }
        val d = resources.displayMetrics.density; val largo = width > height
        segue = false; toccata = System.nanoTime(); libera = false
        bordi(0.0)?.let { z -> val o = 34 * d; x.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 0.0, 0.0, (z[0] + o).toInt(), (z[1] + o).toInt(), (z[2] + o).toInt(), (z[3] + o).toInt()), 900); return }
        x.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 0.0, 0.0, if (largo) minOf(440 * d, width * 0.5f).toInt() else (44 * d).toInt(), (if (largo && height < 500 * d) 36 * d else 100 * d).toInt(), (84 * d).toInt(), if (largo) (40 * d).toInt() else (height * 0.56).toInt()), 900)
    }

    /** Mostra un viaggio passato. */
    fun guarda(f: Fatto) { val x = map ?: return; if (f.punti.size < 2) return; val b = LatLngBounds.Builder(); f.punti.forEach { b.include(LatLng(it[0], it[1])) }; val d = resources.displayMetrics.density; segue = false
        x.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 0.0, 0.0, (48 * d).toInt(), (110 * d).toInt(), (84 * d).toInt(), (300 * d).toInt()), 900) }
    /** Mostra per intero il viaggio di un amico. */
    fun guarda(v: Viaggio) {
        val x = map ?: return; val b = LatLngBounds.Builder(); val g = Geo.decode(v.percorso, 1e6); if (g.size < 2) { centra(v.lat, v.lon); return }
        g.forEach { b.include(LatLng(it[0], it[1])) }; b.include(LatLng(v.lat, v.lon)); val d = resources.displayMetrics.density; segue = false
        x.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 0.0, 0.0, (48 * d).toInt(), (140 * d).toInt(), (84 * d).toInt(), (80 * d).toInt()), 900)
    }

    /** Da qui in poi è questa mappa a dire al motore dove sono case e strade: quella del telefono, o quella dell'auto quando è collegata. */
    fun domande() { map?.let(::chiediAllaMappa) }
    /** Una mappa che si chiude non può più rispondere. */
    fun nonRispondo() { m.pericoli.sospeso = { null }; m.fraLeCase = { _, _ -> null }; m.inStradaMappa = null; m.contaCartelli = {} }
    // --- gesti sullo schermo dell'auto, che arrivano come numeri e non come tocchi ---
    fun scorri(dx: Float, dy: Float) { segue = false; tocco(); map?.scrollBy(-dx, -dy) }
    fun allarga(fx: Float, fy: Float, f: Float) { if (f <= 0) return; if (m.guida != null && segue) { zooma(Math.log(f.toDouble()) / Math.log(2.0)); return }; tocco(); val c = if (fx < 0 || fy < 0) android.graphics.Point(width / 2, height / 2) else android.graphics.Point(fx.toInt(), fy.toInt()); map?.moveCamera(CameraUpdateFactory.zoomBy(Math.log(f.toDouble()) / Math.log(2.0), c)) }
    fun tocca(px: Float, py: Float) { val x = map ?: return; val p = x.projection.fromScreenLocation(android.graphics.PointF(px, py)); if (!toccaPunto(x, p)) m.toccaMappa(p.latitude, p.longitude) }
    fun zooma(d: Double) { if (m.guida != null && segue) extra = (extra + d).coerceIn(-5.0, 3.0) else if (libera && m.guida == null) zoom = (zoom + d).coerceIn(4.0, 20.0) else map?.animateCamera(CameraUpdateFactory.zoomBy(d), 250) }
    val zoomOra: Double get() = map?.cameraPosition?.zoom ?: 14.0
    fun zoomNormale() { extra = 0.0; toccata = -20_000_000_000L }
    /** Allarga fino a vedere tutto il percorso. */
    fun intero() { val r = m.guida?.route; if (r != null) inquadra(listOf(r) + listOfNotNull(m.dopo)) else m.lista.getOrNull(m.scelto)?.let { inquadra(tratti(it.x.r)) } ?: m.percorsi.getOrNull(m.scelto)?.let { inquadra(listOf(it)) } }
    /** Tutti gli itinerari proposti, soste comprese. */
    fun itinerari() { inquadra(m.lista.flatMap { tratti(it.x.r) }.ifEmpty { m.percorsi }) }
    private fun tratti(r: Route): List<Route> = r.tratti?.toList() ?: listOf(r)

    fun centra(lat: Double, lon: Double, z: Double = when (m.memoria.vista) { "strada", "cofano" -> 18.6; "alto" -> 17.8; "ampia" -> 14.6; else -> if (m.guardaDa > 0) m.guardaDa else 16.2 }, inclina: Double = if (!m.tre) 0.0 else if (m.memoria.vista == "ampia") 45.0 else 58.0) {
        map?.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(lat, lon)).zoom(z).tilt(inclina).padding(bordi(0.0) ?: DoubleArray(4)).build()), 1100)
    }

    // distributori e farmacie intorno a quello che si guarda: si rifanno quando la mappa si sposta, non a ogni fotogramma
    private var portati = ""; private var comuni = -1; private var comuniDi: Style? = null
    /** I luoghi aggiunti dagli iscritti: si chiedono al sito quando si guarda una zona nuova, e ogni dieci minuti. */
    private fun iscritti(x: MapLibreMap, s: Style, z: Double) {
        if (!m.punti.acceso("iscritti")) return; val v = m.iscritti.versione
        if (v != comuni || comuniDi !== s) { comuni = v; comuniDi = s; s.getSourceAs<GeoJsonSource>("iscritti")?.setGeoJson(m.iscritti.tutti.joinToString(",", "{\"type\":\"FeatureCollection\",\"features\":[", "]}") { "{\"type\":\"Feature\",\"properties\":{\"iscritto\":${it.id},\"name\":${JSONObject.quote(it.nome)}},\"geometry\":{\"type\":\"Point\",\"coordinates\":[${it.lon},${it.lat}]}}" }) }
        if (z < 8) return; val b = x.projection.visibleRegion.latLngBounds; val sud = b.latitudeSouth; val ov = b.longitudeWest; val no = minOf(b.latitudeNorth, sud + 3); val es = minOf(b.longitudeEast, ov + 3)
        val chi = "${Math.floor(sud)} ${Math.floor(ov)} ${Math.floor(no)} ${Math.floor(es)} ${System.currentTimeMillis() / 300_000}"; if (chi == portati) return; portati = chi; m.portaIscritti(sud, ov, no, es)
    }
    private var visti = ""; private var guardati = 0L; private val fuori = java.util.concurrent.Executors.newSingleThreadExecutor(); private var alLavoro = false
    /** I punti di interesse e le attività intorno a quello che si guarda. Si leggono fuori dal filo dello schermo; qui si decide solo dove stanno. */
    private fun intorno(t: Long, x: MapLibreMap) {
        if (alLavoro || t - guardati < (if (m.risparmia) 2_500_000_000L else if (m.guida != null || libera) 1_500_000_000L else 350_000_000L)) return; guardati = t; val s = stile ?: return; val c = x.cameraPosition; val p = c.target ?: return; val z = c.zoom; val u = m.punti; if (!inAuto) iscritti(x, s, z)
        val g = m.guida; val at = m.stato?.along ?: 0.0; val metri = maxOf(width, height) / densita * 40075016.7 / 512 / Math.pow(2.0, z) * Math.cos(Math.toRadians(p.latitude)); val raggio = metri.coerceIn(500.0, 2500.0); val k = raggio / 111_000 * 0.3; val lungo = g != null && u.strada
        val quali = if (z < 13.4 || lungo) emptySet() else setOf("tabacchi", "negozi").filter { u.acceso(it) && (it != "negozi" || z >= 13.9) }.toSet()
        val b = "${u.giro} ${m.memoria.carburante} ${m.raccolte.versione} ${m.ricerca.attivita.quante} ${System.currentTimeMillis() / 300_000} ${System.identityHashCode(s)} $quali "
        val chi = b + if (lungo) "via ${System.identityHashCode(g!!.route)} ${(at / 8000).toInt()}" else "%.1f %.5f %.5f %.0f %.0f".format(java.util.Locale.ROOT, z, p.latitude, p.longitude, c.bearing / 3, c.tilt)
        if (chi == visti) return; visti = chi; alLavoro = true; val la = p.latitude; val lo = p.longitude; val qui = m.posizione?.let { if (x.projection.visibleRegion.latLngBounds.contains(LatLng(it.lat, it.lon))) it.lat to it.lon else null } ?: (la to lo)
        val zona = "${Math.round(la / k)} ${Math.round(lo / k)} ${Math.round(Math.log(raggio) * 2)} $b"; val rifai = zona != vistaAttivita; vistaAttivita = zona
        fuori.execute { val l = try { if (lungo) u.lungoVia(g!!.route, at) else u.daDisegnare(la, lo, z, metri, qui) } catch (e: Exception) { android.util.Log.w("navigatore", "punti", e); emptyList() }
            val v = m.ricerca.attivita; val n = if (!rifai) null else if (quali.isEmpty()) VUOTO else { try { v.attorno(la, lo, raggio, m.online) } catch (e: Exception) { /* si mostrano quelle che ci sono */ }
                v.sullaMappa(la, lo, raggio, quali).withIndex().joinToString(",", "{\"type\":\"FeatureCollection\",\"features\":[", "]}") { (i, y) -> "{\"type\":\"Feature\",\"properties\":{\"name\":${JSONObject.quote(y.nome)},\"tipo\":\"${y.tipo}\",\"ordine\":$i},\"geometry\":{\"type\":\"Point\",\"coordinates\":[${y.lon},${y.lat}]}}" } }
            post { alLavoro = false; if (stile !== s) return@post; fun metti(id: String, q: String) { if (inviati[id] != q) { inviati[id] = q; s.getSourceAs<GeoJsonSource>(id)?.setGeoJson(q) } }; n?.let { metti("attivita", it) }
                // quelli attorno si uniscono quando si coprono: serve sapere dove cadono sullo schermo
                if (lungo) gruppi = l.map { listOf(it) } else { val d = densita; for (y in l) { val o = x.projection.toScreenLocation(LatLng(y.lat, y.lon)); y.x0 = (o.x / d).toDouble(); y.y0 = (o.y / d).toDouble() }; val w = width / d; val h = height / d
                    gruppi = Punti.raduna(l.filter { it.x0 > -12 && it.y0 > -12 && it.x0 < w + 12 && it.y0 < h + 12 }, Math.round((Punti.MASSIMO * w * h / 330_000).coerceIn(Punti.MASSIMO.toFloat(), 70f)), 42.0).map { it.tutti } }
                metti("punti", PuntiMappa.disegno(gruppi, g != null)); segnaScelto() } }
    }
    private var vistaAttivita = ""
    /** Il cerchio attorno al punto toccato. */
    fun segnaScelto() { val s = stile ?: return; val p = m.punti.scelto ?: m.punti.gruppo?.firstOrNull(); val g = if (p == null) VUOTO else """{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":[${p.lon},${p.lat}]}}"""; if (inviati["punto-scelto"] != g) { inviati["punto-scelto"] = g; s.getSourceAs<GeoJsonSource>("punto-scelto")?.setGeoJson(g) } }

    fun parti() { if (!attiva) { attiva = true; ultimo = 0; Choreographer.getInstance().postFrameCallback(this) } }
    fun ferma() { attiva = false; Choreographer.getInstance().removeFrameCallback(this) }

    /**
     * Il ritmo del disegno. Sugli schermi veloci si parte dal massimo; se per due secondi di fila il telefono non sta dietro si scende a sessanta,
     * così il movimento resta regolare e il processore non si scalda per niente.
     */
    private var passo = 0L; private var scatto = 0L; private var lenti = 0; private var contati = 0; private var corto = 16_000_000L
    private fun misura(d: Long) { if (passo > 0 || d <= 0) return; val hz = display?.refreshRate ?: 60f; corto = (1e9 / hz).toLong(); if (hz < 75) { passo = 13_000_000L; return }
        contati++; if (d > corto * 1.6) lenti++; if (contati >= hz * 2) { if (lenti > contati * .3) { passo = 13_000_000L; android.util.Log.i("navigatore", "disegno a 60 fotogrammi: $lenti lenti su $contati a ${hz.toInt()} Hz") }; contati = 0; lenti = 0 } }

    override fun doFrame(t: Long) {
        if (!attiva) return
        Choreographer.getInstance().postFrameCallback(this)
        // tutti i fotogrammi che lo schermo sa mostrare, fino a 120 al secondo, se il telefono li regge; 20 quando si risparmia
        if (scatto != 0L && !m.risparmia) misura(t - scatto); scatto = t
        if (ultimo != 0L && t - ultimo < (if (m.risparmia) 46_000_000L else passo)) return
        val x = map ?: return
        val vero = if (ultimo == 0L) 0.016 else ((t - ultimo) / 1e9).coerceIn(0.0, 2.0); val dt = vero.coerceAtMost(0.1); ultimo = t
        val p = m.posizione
        if (p != null) {
            if (!pronta || Geo.dist(pLat, pLon, p.lat, p.lon) > 400) { pLat = p.lat; pLon = p.lon; pDir = p.dir; pronta = true }
            // si anticipa la posizione in base alla velocità, così il movimento resta continuo fra un segnale e l'altro
            var (tLat, tLon, tDir) = m.prevista(t) ?: Triple(p.lat, p.lon, p.dir)
            if (m.guida == null && !m.risparmia) { aggancia(x, p); tLat += dLat; tLon += dLon; if (dDir >= 0) tDir = dDir } else { dLat = 0.0; dLon = 0.0; dDir = -1.0 }
            val k = 1 - exp(-vero * 5.0); // tempo vero: su un telefono lento l'auto non deve restare indietro
             pLat += (tLat - pLat) * k; pLon += (tLon - pLon) * k
            if (Geo.dist(pLat, pLon, tLat, tLon) < 0.02) { pLat = tLat; pLon = tLon }
            if (Math.abs(Geo.angle(pDir, tDir)) < 0.05) pDir = tDir else pDir = (pDir + Geo.angle(pDir, tDir) * (1 - exp(-vero * 4.0)) + 360) % 360
        }
        if (m.guida != null && segue && pronta) {
            val v = m.velocita * 3.6; val base = when { m.modo == "piedi" -> 18.2; v > 100 -> 15.4; v > 70 -> 16.0; v > 45 -> 16.6; else -> 17.2 }; val vista = m.memoria.vista
            // da strada: molto vicino e con l'auto in basso, così l'orizzonte entra nello schermo
            val z = when (vista) { "strada" -> when { m.modo == "piedi" -> 21.6; v > 80 -> 19.3; v > 45 -> 20.1; else -> 20.9 }; "alto" -> base + 1.1; "ampia" -> base - 1.5; else -> base }
            val zz = (z + extra).coerceIn(12.0, 22.0)
            zoom += (zz - zoom) * (1 - exp(-dt * if (Math.abs(zz - zoom) > 0.6) 2.4 else 0.7))
            val auto = bordi(when (vista) { "alto" -> .2; "nord" -> 0.0; "strada" -> .45; else -> .34 })
            val alto = height * when (vista) { "strada" -> 0.56; "alto" -> 0.28; "nord" -> 0.0; else -> if (width < height && m.memoria.stile == "plastico") 0.12 else 0.32 }; val lato = auto?.let { piano(0, it[0], dt) } ?: if (width > height) width * 0.3 else 0.0; val destro = auto?.let { piano(1, it[2], dt) } ?: 0.0; val dens = resources.displayMetrics.density
            // nello stile plastico le istruzioni stanno in basso, sopra il pannello: l'auto deve restare più su
            val scheda = if (auto == null && width < height && width <= 700 * dens && m.memoria.stile == "plastico") 104 else 0
            val posto = 2.0 * (height - m.pannello - (96 + scheda) * dens) - height; val sotto = auto?.let { piano(2, it[3], dt) } ?: if (scheda > 0 && vista != "nord") (-posto).coerceIn(0.0, height * 0.3) else 0.0
            // l'auto sta a metà fra il margine alto e il fondo: non deve finire sotto il pannello
            val libero = auto?.get(1) ?: if (width > height) alto else minOf(alto, posto).coerceAtLeast(0.0)
            margine = if (margine < 0) libero else margine + (libero - margine) * (1 - exp(-dt * 4.0))
            if (vista == "cofano") { // come dal posto di guida: l'occhio sta sopra l'auto e il centro cade più avanti sulla strada
                val quota = (if (m.modo == "piedi") 6.0 else 11.0) * Math.pow(2.0, -extra); val coseno = Math.cos(Math.toRadians(pLat)); val lontano = quota / 0.5; val avanti = lontano * 0.866; val a = Math.toRadians(pDir); val alta = height / resources.displayMetrics.density
                zoom = minOf(22.0, Math.log(40075016.7 * coseno * 1.5 * alta / (512 * lontano)) / Math.log(2.0))
                x.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(pLat + avanti * Math.cos(a) / 111320, pLon + avanti * Math.sin(a) / (111320 * coseno))).zoom(zoom).bearing(pDir).tilt(60.0).padding(lato, height * 0.55, destro, 0.0).build()))
            } else x.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(pLat, pLon)).zoom(zoom).bearing(if (vista == "nord") 0.0 else pDir).tilt(if (!m.tre) 0.0 else if (vista == "ampia") 48.0 else 60.0).padding(lato, margine, destro, sotto).build()))
        }
        else if (libera && m.guida == null && pronta && t > liberaDa) x.moveCamera(CameraUpdateFactory.newCameraPosition(dietro(zoom)))
        riprendi(x, t); viaQui(t, x)
        intorno(t, x); percorsa(t); amiciVivi(t)
        val c = x.cameraPosition; val pad = c.padding
        c.target?.let { q.lat = it.latitude; q.lon = it.longitude }
        q.zoom = c.zoom; q.rotta = c.bearing; q.inclina = c.tilt
        if (pad != null && pad.size == 4) { q.sx = pad[0]; q.su = pad[1]; q.dx = pad[2]; q.giu = pad[3] }
        veicolo.visibile = pronta && !(m.guida != null && segue && m.memoria.vista == "cofano")
        veicolo.misura = (when (m.memoria.vista) { "strada" -> 1.4; "alto" -> 1.3; else -> 1.0 }) * (34.0 + 42.0 * ((q.zoom - 12.5) / 3.5).coerceIn(0.0, 1.0)) // più piccolo quando si guarda da lontano
        veicolo.disegna(q, pLat, pLon, pDir, t)
    }
}
