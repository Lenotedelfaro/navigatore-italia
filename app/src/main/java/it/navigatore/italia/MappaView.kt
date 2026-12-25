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

/** Mappa e veicolo, tenuti allineati fotogramma per fotogramma. */
@SuppressLint("ViewConstructor")
class MappaView(ctx: Context, private val m: Motore) : FrameLayout(ctx), Choreographer.FrameCallback {
    val mappa = MapView(ctx)
    val veicolo = VeicoloView(ctx)
    private var map: MapLibreMap? = null
    private var stile: Style? = null
    private val q = Inquadratura()
    private var caricato = ""
    private var attiva = false

    // posizione mostrata, che insegue quella rilevata
    private var pLat = 0.0; private var pLon = 0.0; private var pDir = 0.0; private var pronta = false; private var ultimo = 0L
    private var zoom = 17.2

    init {
        mappa.onCreate(null)
        addView(mappa, LayoutParams(-1, -1)); addView(veicolo, LayoutParams(-1, -1))
        veicolo.isClickable = false
        mappa.getMapAsync { x ->
            map = x
            x.setMaxPitchPreference(60.0)
            x.uiSettings.apply { isCompassEnabled = false; isLogoEnabled = false; attributionGravity = Gravity.BOTTOM or Gravity.START; setAttributionMargins(12, 0, 0, 12) }
            x.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(42.3, 12.5)).zoom(4.8).build()))
            x.addOnCameraMoveStartedListener { r -> if (r == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) m.segue = false }
            x.addOnMapLongClickListener { p -> m.vaiA(Luogo("Punto sulla mappa", "", p.latitude, p.longitude)); true }
            x.addOnMapClickListener { p -> m.toccaMappa(p.latitude, p.longitude); true }
            aggiornaStile()
        }
    }

    /** Ricarica lo stile se è cambiato qualcosa. */
    fun aggiornaStile() {
        val x = map ?: return
        val json = m.stileMappa()
        if (json == caricato) return
        caricato = json; stile = null
        x.setStyle(Style.Builder().fromJson(json)) { s -> stile = s; m.mappaPronta = true; dati() }
        veicolo.notte(Stile.effettivo(m.memoria.stile) == "notte")
    }

    /** Percorso, alternative e segnalini. */
    fun dati() {
        val s = stile ?: return
        fun metti(id: String, g: String) = s.getSourceAs<GeoJsonSource>(id)?.setGeoJson(g)
        fun insieme(f: List<String>) = """{"type":"FeatureCollection","features":[${f.joinToString(",")}]}"""
        fun punto(la: Double, lo: Double, i: String) = """{"type":"Feature","properties":{"icona":"$i"},"geometry":{"type":"Point","coordinates":[$lo,$la]}}"""
        val r = m.percorsi.getOrNull(m.scelto)
        metti("percorso", insieme(listOfNotNull(r?.toGeoJson())))
        metti("alternative", insieme(if (m.guida != null) emptyList() else m.percorsi.filter { it !== r }.map(Route::toGeoJson)))
        metti("segni", insieme(listOfNotNull(m.meta?.let { punto(it.lat, it.lon, "arrivo") }, m.memoria.sosta?.let { punto(it.lat, it.lon, "sosta") })))
        metti("velox", insieme(m.velox.map { punto(it[0], it[1], "autovelox") }))
    }

    fun veicoloScelto() {
        val v = m.veicolo; val mio = m.modelloMio()
        veicolo.carica(if (v === MIO) "mio${mio.lastModified()}" else v.id, { if (v === MIO) mio.readBytes() else context.assets.open("modelli/${v.id}.glb").readBytes() }, v.lungo, if (v === MIO) m.memoria.giro else 0)
        veicolo.colora(m.memoria.colore(v.id))
    }

    fun inquadra(rs: List<Route>) {
        val x = map ?: return; if (rs.isEmpty() || width == 0) return
        val b = LatLngBounds.Builder()
        rs.forEach { r -> for (i in 0 until r.size() step maxOf(1, r.size() / 200)) b.include(LatLng(r.lat[i], r.lon[i])); b.include(LatLng(r.lat.last(), r.lon.last())) }
        val d = resources.displayMetrics.density; val largo = width > height
        m.segue = false
        x.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 0.0, 0.0, if (largo) (440 * d).toInt() else (44 * d).toInt(), (100 * d).toInt(), (84 * d).toInt(), if (largo) (40 * d).toInt() else (height * 0.56).toInt()), 900)
    }

    fun centra(lat: Double, lon: Double, z: Double = 16.2, inclina: Double = if (m.tre) 55.0 else 0.0) {
        map?.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(lat, lon)).zoom(z).tilt(inclina).padding(0.0, 0.0, 0.0, 0.0).build()), 1100)
    }

    fun parti() { if (!attiva) { attiva = true; ultimo = 0; Choreographer.getInstance().postFrameCallback(this) } }
    fun ferma() { attiva = false; Choreographer.getInstance().removeFrameCallback(this) }

    override fun doFrame(t: Long) {
        if (!attiva) return
        Choreographer.getInstance().postFrameCallback(this)
        val x = map ?: return
        val dt = if (ultimo == 0L) 0.016 else ((t - ultimo) / 1e9).coerceIn(0.0, 0.1); ultimo = t
        val p = m.posizione
        if (p != null) {
            if (!pronta || Geo.dist(pLat, pLon, p.lat, p.lon) > 400) { pLat = p.lat; pLon = p.lon; pDir = p.dir; pronta = true }
            // si anticipa la posizione in base alla velocità, così il movimento resta continuo fra un segnale e l'altro
            val (tLat, tLon, tDir) = m.prevista(t) ?: Triple(p.lat, p.lon, p.dir)
            val k = 1 - exp(-dt * 5.0); pLat += (tLat - pLat) * k; pLon += (tLon - pLon) * k
            pDir = (pDir + Geo.angle(pDir, tDir) * (1 - exp(-dt * 4.0)) + 360) % 360
        }
        if (m.guida != null && m.segue && pronta) {
            val v = m.velocita * 3.6; val z = when { m.modo == "piedi" -> 18.2; v > 100 -> 15.4; v > 70 -> 16.0; v > 45 -> 16.6; else -> 17.2 }
            zoom += (z - zoom) * (1 - exp(-dt * 0.7))
            val alto = height * (if (width < height && Stile.effettivo(m.memoria.stile) == "plastico") 0.12 else 0.32); val lato = if (width > height) width * 0.3 else 0.0
            x.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(pLat, pLon)).zoom(zoom).bearing(if (m.tre) pDir else 0.0).tilt(if (m.tre) 60.0 else 0.0).padding(lato, alto, 0.0, 0.0).build()))
        }
        val c = x.cameraPosition; val pad = c.padding
        c.target?.let { q.lat = it.latitude; q.lon = it.longitude }
        q.zoom = c.zoom; q.rotta = c.bearing; q.inclina = c.tilt
        if (pad != null && pad.size == 4) { q.sx = pad[0]; q.su = pad[1]; q.dx = pad[2]; q.giu = pad[3] }
        veicolo.visibile = pronta
        veicolo.misura = 34.0 + 42.0 * ((q.zoom - 12.5) / 3.5).coerceIn(0.0, 1.0) // più piccolo quando si guarda da lontano
        veicolo.disegna(q, pLat, pLon, pDir, t)
    }
}
