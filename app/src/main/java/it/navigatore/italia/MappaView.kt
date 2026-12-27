package it.navigatore.italia

import android.annotation.SuppressLint
import android.content.Context
import android.view.Choreographer
import android.view.Gravity
import android.widget.FrameLayout
import it.navigatore.core.Geo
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
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.exp

private const val VUOTO = """{"type":"FeatureCollection","features":[]}"""

/** Mappa e veicolo, tenuti allineati fotogramma per fotogramma. */
@SuppressLint("ViewConstructor")
class MappaView(ctx: Context, private val m: Motore) : FrameLayout(ctx), Choreographer.FrameCallback {
    val mappa = MapView(ctx)
    val veicolo = VeicoloView(ctx)
    private var map: MapLibreMap? = null
    private var stile: Style? = null
    private val q = Inquadratura()
    private var caricato = ""
    private val inviati = HashMap<String, String>()
    private var attiva = false

    // posizione mostrata, che insegue quella rilevata
    private var pLat = 0.0; private var pLon = 0.0; private var pDir = 0.0; private var pronta = false; private var ultimo = 0L
    private var zoom = 17.2
    /** Quanto la persona ha ingrandito o rimpicciolito durante la guida. */
    private var margine = -1.0
    private var extra = 0.0

    init {
        mappa.onCreate(null)
        addView(mappa, LayoutParams(-1, -1)); addView(veicolo, LayoutParams(-1, -1))
        veicolo.isClickable = false
        mappa.getMapAsync { x ->
            map = x; mappa.addOnDidFinishRenderingFrameListener { _, _, _ -> disegnati++ }
            x.setMaxPitchPreference(60.0)
            x.uiSettings.apply { isCompassEnabled = false; isLogoEnabled = false; attributionGravity = Gravity.BOTTOM or Gravity.START; setAttributionMargins(12, 0, 0, 12) }
            x.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(42.3, 12.5)).zoom(4.8).build()))
            x.addOnCameraMoveStartedListener { r -> if (r == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) { m.segue = false; tocco() } }
            x.addOnCameraMoveListener { if (!m.segue && !libera && mossa) toccata = System.nanoTime() }; x.addOnCameraIdleListener { mossa = false }
            x.addOnMapLongClickListener { p -> m.vaiA(Luogo("Punto sulla mappa", "", p.latitude, p.longitude)); true }
            x.addOnMapClickListener { p -> if (m.guida != null || !toccaLuogo(x, p)) m.toccaMappa(p.latitude, p.longitude); true }
            aggiornaStile()
            m.contaCartelli = { prima -> stile?.let { s -> val l = s.layers.filterIsInstance<org.maplibre.android.style.layers.SymbolLayer>().filter { it.id.startsWith("sigle-strade") }; if (prima) l.forEach { it.setProperties(org.maplibre.android.style.layers.PropertyFactory.symbolSpacing(420f)) }
                postDelayed({ val v = try { x.queryRenderedFeatures(android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat()), *l.map { it.id }.toTypedArray()) } catch (e: Exception) { emptyList() }; android.util.Log.i("navigatore", "cartelli ${if (prima) "prima" else "adesso"}: " + v.groupingBy { it.getStringProperty("ref") }.eachCount() + " zoom %.1f".format(java.util.Locale.ROOT, x.cameraPosition.zoom)) }, if (prima) 9000 else 100) } }
        }
    }

    /** Tocco su un benzinaio, una pizzeria o un centro commerciale: diventa la destinazione. */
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
        val json = m.stileMappa()
        if (json == caricato) return
        caricato = json; stile = null
        x.setStyle(Style.Builder().fromJson(json)) { s -> stile = s; inviati.clear(); m.mappaPronta = true; dati() }
        veicolo.notte(m.notte)
    }

    /** Percorso, alternative e segnalini. */
    fun dati() {
        val s = stile ?: return
        // due invii ravvicinati degli stessi dati possono lasciare la linea vuota: si manda solo ciò che cambia
        fun metti(id: String, g: String) { if (inviati[id] != g) { inviati[id] = g; s.getSourceAs<GeoJsonSource>(id)?.setGeoJson(g) } }
        fun insieme(f: List<String>) = """{"type":"FeatureCollection","features":[${f.joinToString(",")}]}"""
        fun punto(la: Double, lo: Double, i: String) = """{"type":"Feature","properties":{"icona":"$i"},"geometry":{"type":"Point","coordinates":[$lo,$la]}}"""
        val r = m.guida?.route ?: m.percorsi.getOrNull(m.scelto)
        val visto = m.visto.takeIf { r == null }; val lv = visto?.punti?.takeIf { it.size > 1 }
        metti("percorso", insieme(listOfNotNull(r?.toGeoJson() ?: lv?.joinToString(",", """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[""", "]}}") { "[${it[1]},${it[0]}]" })))
        metti("alternative", insieme(if (m.guida != null) emptyList() else m.percorsi.filter { it !== r }.map(Route::toGeoJson)))
        metti("segni", insieme(listOfNotNull(m.meta?.let { punto(it.lat, it.lon, "arrivo") } ?: lv?.last()?.let { punto(it[0], it[1], "arrivo") }, m.memoria.sosta?.let { punto(it.lat, it.lon, "sosta") })))
        metti("amici", amici())
        metti("mobili", insieme(m.mobili.map { punto(it.lat, it.lon, "velox-mobile") }))
        metti("velox", insieme(m.velox.map { punto(it[0], it[1], "autovelox") }))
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
        if (m.guida != null) { libera = false; if (!m.segue && quieta) m.segue = true; return }
        if (libera || !quieta || m.velocita < 2.5 || !pronta || m.visto != null || m.elenco || m.partenza != null || m.prova) return
        val c = x.cameraPosition; val alto = if (c.zoom >= if (m.meta != null) 15.0 else 13.0) minOf(c.zoom, 19.0) else 16.4; zoom = alto; libera = true; android.util.Log.i("navigatore", "inquadratura: segue l'auto senza guida, zoom %.1f, percorso ${m.meta != null}".format(java.util.Locale.ROOT, alto)); liberaDa = t + 1_250_000_000L
        x.animateCamera(CameraUpdateFactory.newCameraPosition(dietro(alto)), 1200)
    }
    private fun dietro(z: Double): CameraPosition { val largo = width > height; val sotto = if (m.meta != null && !largo) m.foglio.toDouble() else 0.0; val vista = m.memoria.vista
        return CameraPosition.Builder().target(LatLng(pLat, pLon)).zoom(z).bearing(if (vista == "nord") 0.0 else pDir).tilt(if (!m.tre) 0.0 else if (vista == "ampia") 45.0 else 55.0).padding(if (largo && (m.meta != null || height > 500 * resources.displayMetrics.density)) width * 0.3 else 0.0, if (sotto > 0) 0.0 else height * 0.25, 0.0, sotto).build() }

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
        m.segue = false; toccata = System.nanoTime(); libera = false
        x.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 0.0, 0.0, if (largo) minOf(440 * d, width * 0.5f).toInt() else (44 * d).toInt(), (if (largo && height < 500 * d) 36 * d else 100 * d).toInt(), (84 * d).toInt(), if (largo) (40 * d).toInt() else (height * 0.56).toInt()), 900)
    }

    /** Mostra un viaggio passato. */
    fun guarda(f: Fatto) { val x = map ?: return; if (f.punti.size < 2) return; val b = LatLngBounds.Builder(); f.punti.forEach { b.include(LatLng(it[0], it[1])) }; val d = resources.displayMetrics.density; m.segue = false
        x.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 0.0, 0.0, (48 * d).toInt(), (110 * d).toInt(), (84 * d).toInt(), (300 * d).toInt()), 900) }
    /** Mostra per intero il viaggio di un amico. */
    fun guarda(v: Viaggio) {
        val x = map ?: return; val b = LatLngBounds.Builder(); val g = Geo.decode(v.percorso, 1e6); if (g.size < 2) { centra(v.lat, v.lon); return }
        g.forEach { b.include(LatLng(it[0], it[1])) }; b.include(LatLng(v.lat, v.lon)); val d = resources.displayMetrics.density; m.segue = false
        x.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 0.0, 0.0, (48 * d).toInt(), (140 * d).toInt(), (84 * d).toInt(), (80 * d).toInt()), 900)
    }

    fun zooma(d: Double) { if (m.guida != null && m.segue) extra = (extra + d).coerceIn(-5.0, 3.0) else if (libera && m.guida == null) zoom = (zoom + d).coerceIn(4.0, 20.0) else map?.animateCamera(CameraUpdateFactory.zoomBy(d), 250) }
    fun zoomNormale() { extra = 0.0; toccata = -20_000_000_000L }
    /** Allarga fino a vedere tutto il percorso. */
    fun intero() { val r = m.guida?.route ?: m.percorsi.getOrNull(m.scelto) ?: return; inquadra(listOf(r)) }

    fun centra(lat: Double, lon: Double, z: Double = when (m.memoria.vista) { "strada", "cofano" -> 18.6; "alto" -> 17.8; "ampia" -> 14.6; else -> if (m.guardaDa > 0) m.guardaDa else 16.2 }, inclina: Double = if (!m.tre) 0.0 else if (m.memoria.vista == "ampia") 45.0 else 58.0) {
        map?.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(lat, lon)).zoom(z).tilt(inclina).padding(0.0, 0.0, 0.0, 0.0).build()), 1100)
    }

    // distributori e farmacie intorno a quello che si guarda: si rifanno quando la mappa si sposta, non a ogni fotogramma
    private var portati = ""; private var comuni = -1; private var comuniDi: Style? = null
    /** I luoghi aggiunti dagli iscritti: si chiedono al sito quando si guarda una zona nuova, e ogni dieci minuti. */
    private fun iscritti(x: MapLibreMap, s: Style, z: Double) {
        if (!m.memoria.attiva("utile-iscritti")) return; val v = m.iscritti.versione
        if (v != comuni || comuniDi !== s) { comuni = v; comuniDi = s; s.getSourceAs<GeoJsonSource>("iscritti")?.setGeoJson(m.iscritti.tutti.joinToString(",", "{\"type\":\"FeatureCollection\",\"features\":[", "]}") { "{\"type\":\"Feature\",\"properties\":{\"iscritto\":${it.id},\"name\":${JSONObject.quote(it.nome)}},\"geometry\":{\"type\":\"Point\",\"coordinates\":[${it.lon},${it.lat}]}}" }) }
        if (z < 8) return; val b = x.projection.visibleRegion.latLngBounds; val sud = b.latitudeSouth; val ov = b.longitudeWest; val no = minOf(b.latitudeNorth, sud + 3); val es = minOf(b.longitudeEast, ov + 3)
        val chi = "${Math.floor(sud)} ${Math.floor(ov)} ${Math.floor(no)} ${Math.floor(es)} ${System.currentTimeMillis() / 300_000}"; if (chi == portati) return; portati = chi; m.portaIscritti(sud, ov, no, es)
    }
    private var visti = ""; private var guardati = 0L; private val fuori = java.util.concurrent.Executors.newSingleThreadExecutor(); private var alLavoro = false
    private fun intorno(t: Long, x: MapLibreMap) {
        if (alLavoro || t - guardati < 700_000_000L) return; guardati = t; val s = stile ?: return; val c = x.cameraPosition; val p = c.target ?: return; val z = c.zoom; val r = m.raccolte; iscritti(x, s, z)
        val b = m.memoria.attiva("utile-benzinai") && r.benzinai.isNotEmpty() && z > 11.2; val f = m.memoria.attiva("utile-farmacie") && r.farmacie.isNotEmpty() && z > 9.8
        val raggio = (width.coerceAtLeast(height) / resources.displayMetrics.density * 40075016.7 / 512 / Math.pow(2.0, z) * Math.cos(Math.toRadians(p.latitude)) * 1.1).coerceIn(900.0, 40_000.0); val q = raggio / 111_000 * 0.3
        val quali = if (z < 14.4) emptySet() else setOf("bar", "tabacchi", "negozi").filter { m.memoria.attiva("utile-$it") && (it != "negozi" || z >= 14.9) }.toSet()
        val chi = "${Math.round(p.latitude / q)} ${Math.round(p.longitude / q)} ${Math.round(Math.log(raggio) * 3)} $b $f $quali ${m.memoria.carburante} ${r.versione} ${System.currentTimeMillis() / 300_000} ${System.identityHashCode(s)}"
        if (chi == visti) return; visti = chi; alLavoro = true; val la = p.latitude; val lo = p.longitude; val k = m.memoria.carburante
        fuori.execute { val vuoto = """{"type":"FeatureCollection","features":[]}"""; val a = if (b) r.disegnaBenzinai(la, lo, raggio, k) else vuoto; val d = if (f) r.disegnaFarmacie(la, lo, raggio) else vuoto
            val v = m.ricerca.attivita; val t0 = System.currentTimeMillis(); val n = if (quali.isEmpty()) vuoto else { try { v.attorno(la, lo, raggio, m.online) } catch (e: Exception) { /* si mostrano quelle che ci sono */ }
                v.sullaMappa(la, lo, raggio.coerceAtMost(2500.0), quali).withIndex().joinToString(",", "{\"type\":\"FeatureCollection\",\"features\":[", "]}") { (i, y) -> "{\"type\":\"Feature\",\"properties\":{\"name\":${JSONObject.quote(y.nome)},\"tipo\":\"${y.tipo}\",\"ordine\":$i},\"geometry\":{\"type\":\"Point\",\"coordinates\":[${y.lon},${y.lat}]}}" } }
            if (quali.isNotEmpty()) android.util.Log.i("navigatore", "simboli: ${n.split("Feature\"").size - 1} attività entro ${raggio.toInt()} m in ${System.currentTimeMillis() - t0} ms")
            post { alLavoro = false; if (stile === s) { for ((id, g) in listOf("prezzi" to a, "farmacie" to d, "attivita" to n)) if (inviati[id] != g) { inviati[id] = g; s.getSourceAs<GeoJsonSource>(id)?.setGeoJson(g) } } } }
    }

    fun parti() { if (!attiva) { attiva = true; ultimo = 0; Choreographer.getInstance().postFrameCallback(this) } }
    fun ferma() { attiva = false; Choreographer.getInstance().removeFrameCallback(this) }

    override fun doFrame(t: Long) {
        if (!attiva) return
        Choreographer.getInstance().postFrameCallback(this)
        // mai più di 60 fotogrammi al secondo, anche sugli schermi più veloci; 20 quando si risparmia
        if (ultimo != 0L && t - ultimo < (if (m.risparmia) 46_000_000L else 13_000_000L)) return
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
        if (m.guida != null && m.segue && pronta) {
            val v = m.velocita * 3.6; val base = when { m.modo == "piedi" -> 18.2; v > 100 -> 15.4; v > 70 -> 16.0; v > 45 -> 16.6; else -> 17.2 }; val vista = m.memoria.vista
            // da strada: molto vicino e con l'auto in basso, così l'orizzonte entra nello schermo
            val z = when (vista) { "strada" -> when { m.modo == "piedi" -> 21.6; v > 80 -> 19.3; v > 45 -> 20.1; else -> 20.9 }; "alto" -> base + 1.1; "ampia" -> base - 1.5; else -> base }
            val zz = (z + extra).coerceIn(12.0, 22.0)
            zoom += (zz - zoom) * (1 - exp(-dt * if (Math.abs(zz - zoom) > 0.6) 2.4 else 0.7))
            val alto = height * when (vista) { "strada" -> 0.56; "alto" -> 0.28; "nord" -> 0.0; else -> if (width < height && m.memoria.stile == "plastico") 0.12 else 0.32 }; val lato = if (width > height) width * 0.3 else 0.0
            // l'auto sta a metà fra il margine alto e il fondo: non deve finire sotto il pannello
            val libero = if (width > height) alto else minOf(alto, 2.0 * (height - m.pannello - 96 * resources.displayMetrics.density) - height).coerceAtLeast(0.0)
            margine = if (margine < 0) libero else margine + (libero - margine) * (1 - exp(-dt * 4.0))
            if (vista == "cofano") { // come dal posto di guida: l'occhio sta sopra l'auto e il centro cade più avanti sulla strada
                val quota = (if (m.modo == "piedi") 6.0 else 11.0) * Math.pow(2.0, -extra); val coseno = Math.cos(Math.toRadians(pLat)); val lontano = quota / 0.5; val avanti = lontano * 0.866; val a = Math.toRadians(pDir); val alta = height / resources.displayMetrics.density
                zoom = minOf(22.0, Math.log(40075016.7 * coseno * 1.5 * alta / (512 * lontano)) / Math.log(2.0))
                x.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(pLat + avanti * Math.cos(a) / 111320, pLon + avanti * Math.sin(a) / (111320 * coseno))).zoom(zoom).bearing(pDir).tilt(60.0).padding(lato, height * 0.55, 0.0, 0.0).build()))
            } else x.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(pLat, pLon)).zoom(zoom).bearing(if (vista == "nord") 0.0 else pDir).tilt(if (!m.tre) 0.0 else if (vista == "ampia") 48.0 else 60.0).padding(lato, margine, 0.0, 0.0).build()))
        }
        else if (libera && m.guida == null && pronta && t > liberaDa) x.moveCamera(CameraUpdateFactory.newCameraPosition(dietro(zoom)))
        riprendi(x, t); viaQui(t, x)
        intorno(t, x); percorsa(t); amiciVivi(t)
        val c = x.cameraPosition; val pad = c.padding
        c.target?.let { q.lat = it.latitude; q.lon = it.longitude }
        q.zoom = c.zoom; q.rotta = c.bearing; q.inclina = c.tilt
        if (pad != null && pad.size == 4) { q.sx = pad[0]; q.su = pad[1]; q.dx = pad[2]; q.giu = pad[3] }
        veicolo.visibile = pronta && !(m.guida != null && m.segue && m.memoria.vista == "cofano")
        veicolo.misura = (when (m.memoria.vista) { "strada" -> 1.4; "alto" -> 1.3; else -> 1.0 }) * (34.0 + 42.0 * ((q.zoom - 12.5) / 3.5).coerceIn(0.0, 1.0)) // più piccolo quando si guarda da lontano
        veicolo.disegna(q, pLat, pLon, pDir, t)
    }
}
