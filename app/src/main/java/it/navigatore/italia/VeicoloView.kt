package it.navigatore.italia

import android.annotation.SuppressLint
import android.content.Context
import android.view.Surface
import android.view.TextureView
import com.google.android.filament.Camera
import com.google.android.filament.Colors
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

/** Inquadratura della mappa, per disegnare il veicolo con la stessa prospettiva. */
class Inquadratura(var lat: Double = 0.0, var lon: Double = 0.0, var zoom: Double = 5.0, var rotta: Double = 0.0, var inclina: Double = 0.0, var sx: Double = 0.0, var su: Double = 0.0, var dx: Double = 0.0, var giu: Double = 0.0)

/** Il veicolo 3D sopra la mappa, disegnato dalla GPU con Filament. */
@SuppressLint("ViewConstructor")
class VeicoloView(ctx: Context) : TextureView(ctx), UiHelper.RendererCallback {
    // il compilatore OpenGL dell'emulatore non accetta gli shader di Filament: lì si usa Vulkan
    private val finto = android.os.Build.HARDWARE in setOf("ranchu", "goldfish")
    private val engine: Engine = if (finto) Engine.create(Engine.Backend.VULKAN) else Engine.create()
    // il Vulkan dell'emulatore ferma chi gli chiede a che punto è il disegno, anche per secondi: lì si disegna di rado e solo a disegno finito. Sui telefoni veri non serve
    private var inCorso: com.google.android.filament.Fence? = null; private var ultimoFinto = 0L
    private val renderer: Renderer = engine.createRenderer()
    private val scene: Scene = engine.createScene()
    private val view: View = engine.createView()
    private val camera: Camera = engine.createCamera(engine.entityManager.create())
    private val aiuto = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private val schermo = DisplayHelper(ctx)
    private var catena: SwapChain? = null
    private val materiali = UbershaderProvider(engine)
    private val lettore = AssetLoader(engine, materiali, EntityManager.get())
    private val risorse = ResourceLoader(engine)
    private var modello: FilamentAsset? = null
    private val sole = EntityManager.get().create()
    private val cubo: Texture
    private val ambiente: IndirectLight
    private var chiave = ""
    private var lungo = 4f
    private var scalaModello = 1f
    private var girato = 0
    private var w = 0; private var h = 0
    private var fermo = false
    private var quadri = 0
    /** Fotogrammi da disegnare comunque; poi, se nulla si muove, la GPU riposa. */
    private var forza = 6
    private var ultimaVista = DoubleArray(0)

    /** Lunghezza a schermo, in dp. */
    var misura = 76.0
    /** Visibile solo se la posizione è nota; in vetrina gira su se stesso. */
    var visibile = false
    var vetrina = false

    init {
        view.scene = scene; view.camera = camera
        view.blendMode = View.BlendMode.TRANSLUCENT
        view.multiSampleAntiAliasingOptions = view.multiSampleAntiAliasingOptions.apply { enabled = true; sampleCount = 4 }
        view.antiAliasing = View.AntiAliasing.NONE; view.dithering = View.Dithering.NONE // i bordi li cura già il MSAA
        view.setShadowingEnabled(false)
        renderer.clearOptions = renderer.clearOptions.apply { clear = true }
        cubo = cielo(); ambiente = IndirectLight.Builder().reflections(cubo).irradiance(1, floatArrayOf(0.85f, 0.88f, 0.92f)).intensity(42000f).build(engine)
        scene.indirectLight = ambiente
        LightManager.Builder(LightManager.Type.DIRECTIONAL).color(1f, 0.96f, 0.9f).intensity(105000f).direction(0.45f, -1f, -0.5f).castShadows(false).build(engine, sole)
        scene.addEntity(sole)
        aiuto.isOpaque = false; aiuto.renderCallback = this; aiuto.attachTo(this)
    }

    /** Cielo chiaro sopra e terreno sotto, per i riflessi della carrozzeria. */
    private fun cielo(): Texture {
        val lato = 64; val livelli = 7
        val t = Texture.Builder().width(lato).height(lato).levels(livelli).sampler(Texture.Sampler.SAMPLER_CUBEMAP).format(Texture.InternalFormat.RGBA16F).build(engine)
        for (l in 0 until livelli) {
            val n = lato shr l; val sfuma = 0.05f + l * 0.16f
            val b = ByteBuffer.allocateDirect(n * n * 6 * 16).order(ByteOrder.nativeOrder())
            for (f in 0 until 6) for (y in 0 until n) for (x in 0 until n) {
                val u = 2 * (x + .5f) / n - 1; val v = 2 * (y + .5f) / n - 1
                val dy = when (f) { 2 -> 1f; 3 -> -1f; else -> -v }; val a = when (f) { 0, 1, 4, 5 -> 1f; else -> v }
                val q = dy / kotlin.math.sqrt(1f + u * u + if (f == 2 || f == 3) v * v else v * v)
                val s = ((q + sfuma) / (2 * sfuma)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }; val z = ((q - 0.1f) / 0.9f).coerceIn(0f, 1f)
                b.putFloat(0.32f + s * (0.75f - 0.32f - 0.42f * z)); b.putFloat(0.31f + s * (0.55f - 0.15f * z)); b.putFloat(0.27f + s * (0.65f + 0.05f * z)); b.putFloat(a.coerceIn(1f, 1f))
            }
            b.flip()
            // la variante a volume di Filament 1.71 sbaglia la dimensione dei livelli ridotti: si usano gli scostamenti per faccia
            @Suppress("DEPRECATION")
            t.setImage(engine, l, Texture.PixelBufferDescriptor(b, Texture.Format.RGBA, Texture.Type.FLOAT), IntArray(6) { it * n * n * 16 })
        }
        return t
    }

    fun notte(v: Boolean) { forza = 6; ambiente.intensity = if (v) 15000f else 42000f; engine.lightManager.apply { setIntensity(getInstance(sole), if (v) 34000f else 105000f) } }

    /** Carica un modello GLB e lo colora. */
    fun carica(id: String, dati: () -> ByteArray, lunghezza: Float, giro: Int) {
        lungo = lunghezza; girato = giro
        if (id == chiave) return
        chiave = id; forza = 6
        modello?.let { scene.removeEntities(it.entities); lettore.destroyAsset(it) }; modello = null
        val d = dati(); val b = ByteBuffer.allocateDirect(d.size).order(ByteOrder.nativeOrder()).put(d); b.flip()
        val m = lettore.createAsset(b) ?: return
        risorse.loadResources(m); m.releaseSourceData()
        val e = m.boundingBox.halfExtent
        scalaModello = if (id.startsWith("mio")) lunghezza / max(0.01f, 2 * max(e[0], e[2])) else 1f
        scene.addEntities(m.entities); modello = m
    }

    fun colora(argb: Int) {
        val m = modello ?: return; forza = 6
        fun c(s: Int) = ((argb shr s) and 255) / 255f
        val l = Colors.toLinear(Colors.RgbType.SRGB, c(16), c(8), c(0))
        m.instance.materialInstances.filter { it.name == "vernice" }.forEach { it.setParameter("baseColorFactor", l[0], l[1], l[2], 1f) }
    }

    override fun onNativeWindowChanged(surface: Surface) {
        catena?.let { engine.destroySwapChain(it) }
        forza = 6; catena = engine.createSwapChain(surface, aiuto.swapChainFlags)
        display?.let { schermo.attach(renderer, it) }
    }
    override fun onDetachedFromSurface() { schermo.detach(); catena?.let { engine.destroySwapChain(it); engine.flushAndWait(); catena = null } }
    override fun onResized(width: Int, height: Int) { forza = 6; w = width; h = height; view.viewport = Viewport(0, 0, width, height) }

    private val mat = FloatArray(16)
    private fun metti(x: Double, y: Double, z: Double, rotta: Double, s: Double) {
        val m = modello ?: return; val a = -Math.toRadians(rotta + girato * 90.0); val c = (cos(a) * s).toFloat(); val n = (sin(a) * s).toFloat()
        mat.fill(0f); mat[0] = c; mat[2] = -n; mat[5] = s.toFloat(); mat[8] = n; mat[10] = c; mat[12] = x.toFloat(); mat[13] = y.toFloat(); mat[14] = z.toFloat(); mat[15] = 1f
        engine.transformManager.apply { setTransform(getInstance(m.root), mat) }
    }

    /** Disegna un fotogramma con la prospettiva della mappa. */
    fun disegna(q: Inquadratura, lat: Double, lon: Double, rotta: Double, nanos: Long) {
        if (fermo || w == 0 || h == 0) return
        val s = catena ?: return
        if (finto) { if (nanos - ultimoFinto < 300_000_000L) return; inCorso?.let { if (it.wait(com.google.android.filament.Fence.Mode.FLUSH, 0) == com.google.android.filament.Fence.FenceStatus.TIMEOUT_EXPIRED) return; engine.destroyFence(it); inCorso = null }; ultimoFinto = nanos }
        if (!vetrina) {
            val ora = doubleArrayOf(q.lat, q.lon, q.zoom, q.rotta, q.inclina, q.sx, q.su, q.dx, q.giu, lat, lon, rotta, misura, if (visibile) 1.0 else 0.0)
            if (ora.contentEquals(ultimaVista)) { if (forza <= 0) return; forza-- } else { ultimaVista = ora; forza = 3 }
        }
        if (vetrina) {
            val a = nanos / 1e9 * 0.5; val d = if (lungo < 3) 2.9 else lungo * 1.55
            metti(0.0, 0.0, 0.0, Math.toDegrees(a), scalaModello.toDouble())
            camera.setProjection(30.0, w.toDouble() / h, 0.1, 100.0, if (w > h) Camera.Fov.VERTICAL else Camera.Fov.HORIZONTAL); camera.setShift(0.0, 0.0)
            camera.lookAt(0.0, d * 0.42, d * 1.25, 0.0, if (lungo < 3) 0.85 else 0.55, 0.0, 0.0, 1.0, 0.0)
        } else {
            val den = resources.displayMetrics.density.toDouble(); val hd = h / den; val terra = 40075016.7
            val mpp = terra * cos(Math.toRadians(q.lat)) / (512 * 2.0.pow(q.zoom)); val fov = 0.6435011087932844
            val dist = 0.5 * hd / tan(fov / 2) * mpp; val t = Math.toRadians(q.inclina); val b = Math.toRadians(q.rotta)
            val est = (lon - q.lon) / 360 * terra * cos(Math.toRadians(q.lat)); val nord = (lat - q.lat) * PI / 180 * 6378137.0
            if (visibile) metti(est, 0.0, -nord, rotta, scalaModello * max(1.0, misura * (if (lungo < 1.5) 0.55 else if (lungo < 3) 0.75 else 1.0) * mpp / lungo)) else metti(0.0, -1e6, 0.0, 0.0, 0.001)
            camera.setProjection(Math.toDegrees(fov), w.toDouble() / h, dist * 0.05, dist * 12, Camera.Fov.VERTICAL)
            camera.setShift((q.sx - q.dx) / 2 / w, -(q.su - q.giu) / 2 / h) // in frazioni dello schermo
            camera.lookAt(-dist * sin(t) * sin(b), dist * cos(t), dist * sin(t) * cos(b), 0.0, 0.0, 0.0, sin(b), 0.0, -cos(b))
        }
        if (renderer.beginFrame(s, nanos)) { renderer.render(view); renderer.endFrame(); if (finto) inCorso = engine.createFence(); if (++quadri == 1 || quadri == 30) android.util.Log.i("navigatore", "veicolo 3D: quadro $quadri, vetrina $vetrina, ${w}x$h, modello ${modello != null}") }
    }

    fun chiudi() {
        if (fermo) return
        fermo = true; aiuto.detach()
        inCorso?.let { engine.destroyFence(it) }; inCorso = null
        modello?.let { lettore.destroyAsset(it) }
        lettore.destroy(); materiali.destroyMaterials(); materiali.destroy(); risorse.destroy()
        engine.destroyEntity(sole); engine.destroyIndirectLight(ambiente); engine.destroyTexture(cubo)
        engine.destroyRenderer(renderer); engine.destroyView(view); engine.destroyScene(scene); engine.destroyCameraComponent(camera.entity); engine.destroy()
    }
}
