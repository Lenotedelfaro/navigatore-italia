package it.navigatore.italia

import android.Manifest
import android.app.Presentation
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.FrameLayout
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Alert
import androidx.car.app.model.AlertCallback
import androidx.car.app.model.CarIcon
import androidx.car.app.model.CarText
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.Trip
import androidx.car.app.validation.HostValidator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.ObserverHandle
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import it.navigatore.core.NavEngine
import it.navigatore.core.Punti
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/** PartiOra sullo schermo dell'auto. Il motore è lo stesso del telefono: cambia solo chi lo mostra. */
class AutoService : CarAppService() {
    override fun createHostValidator(): HostValidator = HostValidator.Builder(applicationContext).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()
    override fun onCreateSession(info: SessionInfo): Session = SessioneAuto()
}

private const val PROPOSTA = 1; private const val DOMANDA = 2; private const val ANCORA = 3; private const val VOCE = 4; private const val PUNTO = 5

/** Il collegamento con l'auto, da quando si attacca il telefono a quando si stacca: decide quale schermata si vede e tiene aggiornata la mappa. */
class SessioneAuto : Session() {
    internal lateinit var m: Motore; private set
    internal lateinit var schermo: SchermoAuto; private set
    internal val filo = Handler(Looper.getMainLooper())
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = carContext.applicationContext as App
    internal val schermi get() = carContext.getCarService(ScreenManager::class.java)
    private val navi get() = carContext.getCarService(NavigationManager::class.java)
    private val avvisi get() = carContext.getCarService(AppManager::class.java)
    internal val livello get() = carContext.carAppApiLevel
    /** Giorno e notte li decide l'auto, dalla luce o dall'ora. */
    internal var notte by mutableStateOf(false); private set
    /** Le schermate aperte, dalla prima all'ultima. */
    internal val pila = ArrayList<Schermata>()
    private var ascoltaScritture: ObserverHandle? = null; private val inCoda = AtomicBoolean()
    private var guida: GuidaAuto? = null; private var itinerari: ItinerariAuto? = null
    /** Google prova i navigatori facendoli partire da soli, senza muovere l'auto. */
    internal var daSolo = false; private set
    private var inViaggio = false

    override fun onCreateScreen(i: Intent): Screen {
        m = app.motore(this); m.auto = true; notte = carContext.isDarkMode; schermo = SchermoAuto(this)
        // se la pagina del telefono non è aperta nessuno avvisa che qualcosa è cambiato: lo si fa qui
        ascoltaScritture = Snapshot.registerGlobalWriteObserver { if (inCoda.compareAndSet(false, true)) filo.post { inCoda.set(false); Snapshot.sendApplyNotifications() } }
        lifecycle.addObserver(object : DefaultLifecycleObserver { override fun onDestroy(o: LifecycleOwner) = fine() })
        try { avvisi.setSurfaceCallback(schermo) } catch (e: Exception) { android.util.Log.w("navigatore", "auto: schermo", e) }
        navi.setNavigationManagerCallback(object : NavigationManagerCallback { override fun onStopNavigation() { m.termina() }; override fun onAutoDriveEnabled() { daSolo = true; android.util.Log.i("navigatore", "auto: guida simulata accesa"); if (m.guida == null && m.percorsi.isNotEmpty()) m.parti(true) } })
        m.assistente.orecchio.sorgente = MicrofonoAuto(carContext)::apri
        accendi(); segui(); leggi(i)
        if (BuildConfig.FLAVOR == "vettura") { prova(i); sentinella(); app.registerReceiver(object : android.content.BroadcastReceiver() { override fun onReceive(c: android.content.Context, i: Intent) { if (lifecycle.currentState != androidx.lifecycle.Lifecycle.State.DESTROYED) prova(i) } }, android.content.IntentFilter("it.navigatore.italia.PROVA"), android.content.Context.RECEIVER_EXPORTED) }
        android.util.Log.i("navigatore", "auto: collegata, livello $livello, ${carContext.hostInfo?.packageName}")
        return if (m.permesso()) CasaAuto(this) else PermessoAuto(this)
    }
    /** Quello che sul telefono si fa aprendo l'app. */
    internal fun accendi() { m.controllaRete(); m.zone.aggiorna(); m.manutenzione(); if (m.permesso() && BuildConfig.FLAVOR != "vettura" /* il simulatore dell'auto sta in California */) m.ascolta() }
    override fun onNewIntent(i: Intent) = leggi(i)
    override fun onCarConfigurationChanged(c: Configuration) { notte = carContext.isDarkMode }
    /** Un indirizzo arrivato da un'altra app o dall'assistente dell'auto. */
    private fun leggi(i: Intent) { val u: Uri = i.data?.takeIf { it.scheme == "geo" } ?: return; val (l, testo) = Luogo.daGeo(u); if (l != null) { if (m.guida != null) m.termina(); m.vaiA(l) } else if (testo.isNotEmpty()) m.assistente.fai("portami a $testo", testo) }

    private fun fine() {
        ambito.cancel(); ascoltaScritture?.dispose(); m.assistente.orecchio.sorgente = null; schermo.chiudi(); m.auto = false
        try { if (inViaggio) navi.navigationEnded() } catch (e: Exception) { /* il collegamento è già chiuso */ }
        // il viaggio continua sul telefono: il motore resta acceso
        m.riposa(); app.lascia(this, m.guida != null); android.util.Log.i("navigatore", "auto: scollegata")
    }

    private fun quando(che: () -> Any?, fai: suspend () -> Unit) { ambito.launch { snapshotFlow(che).collectLatest { try { fai() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("navigatore", "auto", e) } } } }
    private fun segui() {
        // la mappa: le stesse cose che le dice la pagina del telefono
        quando({ listOf(m.stileDi(notte), m.zone.versione, m.memoria.traffico, m.memoria.tomtom, m.modo == "piedi", m.online, m.risparmia, m.leggera, m.ricerca.attivita.pronto, m.aggiornamenti.contenuti) }) { schermo.aspetto() }
        quando({ listOf(m.giro, m.punti.giro, m.pericoli.disegno, m.proposta, m.cercaAltre) }) { schermo.v?.dati() }
        quando({ listOf(m.punti.scelto, m.punti.gruppo) }) { schermo.v?.segnaScelto(); punti() }
        quando({ listOf(m.veicolo.id, m.memoria.colore(m.veicolo.id), m.memoria.giro, m.giro, m.aggiornamenti.contenuti) }) { schermo.v?.veicoloScelto() }
        quando({ m.percorsi }) { if (m.guida == null && m.percorsi.isNotEmpty()) schermo.v?.itinerari() }
        quando({ listOf(m.guida == null, m.percorsi.isEmpty(), m.posizione != null) }) { if (m.guida == null && m.percorsi.isEmpty()) schermo.centra() }
        quando({ m.zoomDetto }) { if (m.zoomDetto != 0) { schermo.v?.zooma(m.zoomDetto * 0.8); m.zoomDetto = 0 } }
        quando({ listOf(m.guida == null, Math.round(m.velocita * 3.6), m.stato?.limit, m.allerta, m.pericoli.segno?.let { it.titolo + it.nota }, m.area, m.stimata, m.modo, notte) }) { schermo.quadro?.scuro = notte; schermo.quadro?.invalidate() }
        // quale schermata si vede
        quando({ Triple(m.guida != null, m.meta != null, m.guida?.route) }) { schermata() }
        quando({ m.stato }) { viaggio() }
        quando({ m.avviso }) { val t = m.avviso; if (t.isNotEmpty()) { CarToast.makeText(carContext, t, CarToast.LENGTH_LONG).show(); delay(4500); if (m.avviso == t) m.avviso = "" } }
        quando({ m.proposta }) { val p = m.proposta; if (p == null) togli(PROPOSTA) else chiedi(PROPOSTA, p.titolo, p.testo, Segni.icona(Ic.SEGNALA), 25_000, "Cambia strada" to { m.rispondi(true) }, "Resta qui" to { m.rispondi(false) }) { m.rispondi(false) } }
        quando({ m.domanda }) { val d = m.domanda; if (d == null) { togli(DOMANDA); via("domanda") } else if (d.terzo != null || m.guida == null) apri(domandaAuto(d)) else chiedi(DOMANDA, d.titolo, d.testo, null, 40_000, d.si to { m.rispondi(d, d.fsi) }, d.no to { m.rispondi(d, d.fno) }) { m.rispondi(d, null) } }
        quando({ m.ancora }) { val a = m.ancora; if (a == null) togli(ANCORA) else chiedi(ANCORA, "L'autovelox mobile c'è ancora?", "", null, 20_000, "Sì" to { m.conferma(a, true) }, "Non c'è più" to { m.conferma(a, false) }) { m.ancora = null } }
        quando({ m.parco.domanda }) { if (m.parco.domanda == null) via("pieno") else apri(pienoAuto()) }
        quando({ listOf(m.assistente.vista, m.assistente.io) }) { voce() }
        quando({ m.altreStrade }) { if (m.altreStrade == null) via("altre") else if (pila.none { it.chi == "altre" }) apri(altreAuto()) }
        quando({ m.cercaTesto }) { val t = m.cercaTesto; if (t.isNotEmpty()) { m.cercaTesto = ""; apri(CercaAuto(this, t)) } }
        quando({ m.apriVicini }) { val t = m.apriVicini; if (t.isNotEmpty()) { m.apriVicini = ""; apri(viciniAuto(t.substringBefore(':'), t.endsWith(":e"))) } }
        quando({ m.esempi }) { if (m.esempi) { m.esempi = false; apri(esempiAuto()) } }
        quando({ m.chiediChiusa }) { if (m.chiediChiusa) { m.chiediChiusa = false; apri(chiusaAuto()) } }
        ambito.launch { while (true) { m.voci.guardaMusica(); delay(1500) } }
    }

    // --- le schermate ---
    /** Android Auto accetta poche schermate di fila prima di tornare indietro: qui si conta a che punto si è. In guida il conto riparte. */
    internal val passi: Int get() { val g = pila.indexOfLast { it is GuidaAuto }; return pila.drop(maxOf(0, g)).sumOf { it.giri } }
    internal fun limite(tipo: Int = ConstraintManager.CONTENT_LIMIT_TYPE_LIST): Int = try { carContext.getCarService(ConstraintManager::class.java).getContentLimit(tipo) } catch (e: Exception) { if (tipo == ConstraintManager.CONTENT_LIMIT_TYPE_ROUTE_LIST) 3 else 6 }
    internal fun apri(x: Schermata) { if (x.chi.isNotEmpty()) via(x.chi); schermi.push(x) }
    internal fun via(chi: String) { pila.filter { it.chi == chi }.forEach { schermi.remove(it) } }
    /** Dal menu di nuovo alla guida, o alla schermata iniziale. */
    internal fun torna() { val g = guida; if (g == null) schermi.popToRoot() else pila.dropWhile { it !== g }.drop(1).reversed().forEach { schermi.remove(it) } }
    private var poi: (() -> Unit)? = null
    /** Fa vedere una schermata nuova dopo quella iniziale; se se ne sono aperte tante, prima fa vedere davvero quella iniziale, così il conto riparte. */
    private fun dopoLaPrima(x: () -> Schermata) { val lunga = passi > 2; schermi.popToRoot(); val f = { schermi.push(x()) }; if (!lunga) f() else { poi = f; filo.postDelayed({ if (poi === f) { poi = null; f() } }, 1200) } }
    internal fun mostrata(x: Schermata) { val f = poi; if (f != null && x is CasaAuto) filo.postDelayed({ if (poi === f) { poi = null; f() } }, 200) }
    /** Decide il motore: in guida la guida, con una destinazione gli itinerari, altrimenti la schermata iniziale. */
    private fun schermata() {
        if (!m.permesso()) return
        if (m.guida != null) { itinerari = null; if (guida == null) { poi = null; schermi.popToRoot(); val g = GuidaAuto(this); guida = g; schermi.push(g); schermo.segue() } }
        else if (m.meta != null) { if (itinerari == null) { guida = null; val x = ItinerariAuto(this); itinerari = x; dopoLaPrima { x } } }
        else if (guida != null || itinerari != null) { guida = null; itinerari = null; poi = null; schermi.popToRoot() }
        val v = m.guida != null; if (v != inViaggio) try { if (v) navi.navigationStarted() else navi.navigationEnded(); inViaggio = v } catch (e: Exception) { android.util.Log.w("navigatore", "auto: viaggio", e) }
    }
    internal fun permessoDato() { accendi(); schermi.push(CasaAuto(this)); pila.filterIsInstance<PermessoAuto>().forEach { schermi.remove(it) }; schermata() }

    // --- domande e risposte sopra la guida ---
    /** Un riquadro sopra la mappa, con al massimo due tasti: Android Auto lo permette solo durante la guida. */
    private suspend fun chiedi(n: Int, t: String, sotto: String, icona: CarIcon?, ms: Long, si: Pair<String, () -> Unit>?, no: Pair<String, () -> Unit>?, lascia: () -> Unit) {
        if (guida == null) return; if (schermi.top !== guida) { torna(); delay(400) }
        val a = Alert.Builder(n, CarText.create(t), ms); if (sotto.isNotEmpty()) a.setSubtitle(CarText.create(sotto)); icona?.let(a::setIcon)
        si?.let { a.addAction(tasto(it.first, principale = true, fai = it.second)) }; no?.let { a.addAction(tasto(it.first, fai = it.second)) }
        a.setCallback(object : AlertCallback { override fun onCancel(perche: Int) { if (perche == AlertCallback.REASON_USER_ACTION) lascia() }; override fun onDismiss() {} })
        avvisi.showAlert(a.build())
    }
    private fun togli(n: Int) { try { avvisi.dismissAlert(n) } catch (e: Exception) { /* non c'era */ } }
    private suspend fun voce() { val a = m.assistente; val v = a.vista
        if (v == null) { togli(VOCE); via("voce"); return }
        val sente = a.io == "ascolta" && v.tasti.none { it.si }; val tasti = if (sente) emptyList() else v.tasti
        if (m.guida == null || tasti.size > 2) { togli(VOCE); if (pila.none { it.chi == "voce" }) apri(VoceAuto(this)); return }
        via("voce"); val si = tasti.getOrNull(0)?.let { it.testo to it.fai }; val no = tasti.getOrNull(1)?.let { it.testo to it.fai } ?: if (si == null && v.croce) "Chiudi" to { a.lascia() } else null
        val (capo, resto) = spezza(v.testo); chiedi(VOCE, capo, if (resto.isNotEmpty()) resto else v.sotto.ifEmpty { if (v.detto.isEmpty()) "" else "“${v.detto}”" }, Segni.icona(if (a.io == "parla") Ic.VOCE else Ic.MICROFONO), 20_000, si, no) { a.lascia() }
    }
    /** Nel riquadro il titolo ha due righe corte: una risposta lunga si divide dove c'è una pausa, e il resto va sotto. */
    private fun spezza(t: String): Pair<String, String> { if (t.length <= 34) return t to ""; val i = Regex("[,.;:] ").findAll(t).map { it.range.first }.lastOrNull { it in 8..34 } ?: return t to ""; return t.substring(0, if (t[i] == '.') i + 1 else i) to t.substring(i + 2).replaceFirstChar { it.uppercase() } }
    private suspend fun punti() { val x = m.punti.scelto; val g = m.punti.gruppo
        if (m.guida != null) { if (x == null) { togli(PUNTO); return }; val at = m.stato?.along ?: 0.0
            chiedi(PUNTO, x.nome, listOf(if (x.at > at) "tra " + NavEngine.shortDistance(x.at - at) else lontano(m, x), (x.x as? Benzinaio)?.scritta(m.memoria.carburante) ?: (x.x as? Farmacia)?.detto() ?: "").filter { it.isNotEmpty() }.joinToString(", "), null, 15_000, if (x.k in Punti.FERMI) null else "Fermati qui" to { m.punti.chiudi(); m.fermatiA(m.punti.luogo(x)) }, "Chiudi" to { m.punti.chiudi() }) { m.punti.chiudi() } }
        else if (x != null) apri(PuntoAuto(this, x)) else { via("punto"); if (g == null) via("gruppo") else if (pila.none { it.chi == "gruppo" }) apri(gruppoAuto(g)) } }
    /** Il microfono: si ascolta una frase sola, e solo dopo il tocco. */
    internal fun parla() { val a = m.assistente; if (carContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) a.parte() else { CarToast.makeText(carContext, "Dai il permesso del microfono sul telefono", CarToast.LENGTH_LONG).show(); carContext.requestPermissions(listOf(Manifest.permission.RECORD_AUDIO)) { si, _ -> if (si.isNotEmpty()) a.parte() else a.senzaPermesso() } } }

    /** Le stesse indicazioni per il cruscotto dietro al volante, nelle auto che lo hanno. */
    private fun viaggio() { val s = m.stato ?: return; if (!inViaggio) return; val n = s.next ?: return
        val t = Trip.Builder().addStep(passo(m, n), stima(s.toNext, if (s.remainingMeters > 1) s.remainingSeconds * s.toNext / s.remainingMeters else 0.0)); m.meta?.let { t.addDestination(Destination.Builder().setName(it.nome.ifEmpty { "Arrivo" }).build(), stima(s.remainingMeters, s.remainingSeconds)) }
        val via = m.viaDetta(); if (via.isNotEmpty()) t.setCurrentRoad(via); navi.updateTrip(t.build()) }
}

/** Solo nel simulatore dell'auto: se la schermata resta ferma per più di un secondo, scrive nel registro che cosa stava aspettando. */
private fun SessioneAuto.sentinella() { Thread({ val capo = Looper.getMainLooper().thread; var n = 0
    while (n < 3000) { n++; val fatto = AtomicBoolean(); filo.post { fatto.set(true) }; Thread.sleep(300); var da = 300
        while (!fatto.get() && da < 20_000) { Thread.sleep(100); da += 100; if (da == 1200 || da == 2500 || da == 4500) android.util.Log.i("navigatore", "bloccato da $da ms: " + capo.stackTrace.take(16).joinToString(" < ") { it.className.substringAfterLast('.') + "." + it.methodName }) } } }, "sentinella").apply { isDaemon = true }.start() }

/** Solo nel simulatore dell'auto: un passo alla volta, detto da chi fa le fotografie. Luoghi e veicolo sono inventati. */
private fun SessioneAuto.prova(i: Intent) { val o = m.memoria; val che = i.getStringExtra("passo") ?: return; android.util.Log.i("navigatore", "auto: prova $che, passi $passi"); val firenze = Luogo("Firenze", "Piazza del Duomo", 43.7731, 11.2560); val fiera = Luogo("Fiera di Bologna", "Viale Aldo Moro, Bologna", 44.5100, 11.3600)
    fun piu(ms: Long, f: () -> Unit) { filo.postDelayed(f, ms) }
    when (che.substringBefore(':')) {
        "inizio" -> if (m.guida == null && m.meta == null) { o.batteria = "mai"; o.stile = che.substringAfter(':', "giorno"); m.parco.esempio(false); m.fissa(44.4938, 11.3387); o.salva(Luogo("Via Emilia Levante 10", "Bologna", 44.4850, 11.3800), "casa"); o.salva(Luogo("Zona industriale Roveri", "Bologna", 44.4960, 11.4060), "lavoro"); for ((k, x) in listOf("Palestra" to 44.501, "Nonna" to 44.478, "Meccanico" to 44.512).withIndex()) o.salva(Luogo(x.first, "Bologna", x.second, 11.33 + k * .01), "preferito")
            for ((n, la, lo) in listOf(Triple("Modena", 44.6471, 10.9252), Triple("Imola", 44.3531, 11.7146), Triple("Ferrara", 44.8381, 11.6198))) o.salva(Luogo(n, "", la, lo), "recente") }
        "posti" -> apri(postiAuto(this, m.guida != null)); "vicini" -> apri(viciniAuto(che.substringAfter(':'), false)); "eco" -> apri(viciniAuto("benzinai", true)); "cerca" -> apri(CercaAuto(this, che.substringAfter(':', "").replace('_', ' ')))
        "opzioni" -> apri(opzioniAuto(this)); "viaggiare" -> apri(viaggiareAuto(this)); "aspetto" -> apri(aspettoAuto(this)); "punti" -> apri(puntiAuto(this)); "voce" -> apri(voceMusica(this)); "veicoli" -> apri(veicoliAuto(this)); "menu" -> apri(menuAuto(this)); "consumi" -> apri(ConsumiAuto(this)); "chiusa" -> m.chiediChiusa = true; "esempi" -> m.esempi = true
        "firenze" -> m.vaiA(firenze); "fiera" -> m.vaiA(fiera); "geo" -> onNewIntent(Intent("androidx.car.app.action.NAVIGATE", Uri.parse("geo:" + che.substringAfter(':')))); "autostrada" -> { if (m.guida != null) m.termina(); m.fissa(44.4075, 11.2575); piu(1500) { m.vaiA(firenze) } }; "parti" -> { m.parti(true); m.rapidita = che.substringAfter(':', "1").toInt() }; "scegli" -> m.scegli(1); "ferma" -> m.chiediFine(); "termina" -> m.termina(); "velox" -> { m.provaVelox(); m.rapidita = 5 }
        "proposta" -> m.provaProposta(); "altre" -> m.inViaggio(); "sosta" -> { m.rapidita = 1; m.fermatiA(Luogo("Bar di prova", "Bologna", 44.503, 11.352)) }; "torna" -> torna(); "punto" -> m.punti.scelto = Punti.Punto("bar", 44.4950, 11.3400, "Bar di prova"); "pieno" -> m.parco.provaDomanda(Benzinaio("Distributore di prova", 44.49, 11.34, doubleArrayOf(1.799, 1.699, .749, 0.0), 0, 0, false)); "di" -> m.assistente.fai(che.substringAfter(':').replace('_', ' ')); "griglia" -> m.assistente.senzaPermesso(); "indietro" -> carContext.onBackPressedDispatcher.onBackPressed() } }

/** Lo schermo dell'auto: Android Auto dà una superficie vuota, e qui ci va la stessa mappa del telefono con sopra velocità e limite. */
internal class SchermoAuto(private val s: SessioneAuto) : SurfaceCallback {
    var v: MappaView? = null; private set
    var quadro: QuadroAuto? = null; private set
    private var finto: VirtualDisplay? = null; private var sopra: Presentation? = null; private var misure = ""; private var libera: Rect? = null
    override fun onSurfaceAvailable(c: SurfaceContainer) {
        val z = c.surface ?: return; if (c.width < 1 || c.height < 1) return; val q = "${c.width}x${c.height} ${c.dpi}"
        finto?.let { if (q == misure) { it.surface = z; riaccendi(); return } }; chiudi(); misure = q
        val d = s.carContext.getSystemService(DisplayManager::class.java).createVirtualDisplay("PartiOra", c.width, c.height, c.dpi, z, DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY) ?: return; finto = d
        val p = Presentation(s.carContext, d.display); val x = MappaView(p.context, s.m, true, s.notte); val y = QuadroAuto(p.context, s.m); v = x; quadro = y; x.notteAuto = s.notte; y.scuro = s.notte
        p.setContentView(FrameLayout(p.context).apply { addView(x, FrameLayout.LayoutParams(-1, -1)); addView(y, FrameLayout.LayoutParams(-1, -1)) }); p.setCancelable(false); p.show(); sopra = p
        x.mappa.onStart(); x.mappa.onResume(); x.parti(); x.veicoloScelto(); libera?.let(::onVisibleAreaChanged); android.util.Log.i("navigatore", "auto: schermo $q")
        s.filo.postDelayed({ if (v === x) inquadra() }, 1500)
    }
    override fun onVisibleAreaChanged(r: Rect) { val nuova = libera != r; libera = Rect(r); v?.libera2 = libera; quadro?.libera = libera; if (nuova && s.m.guida == null) inquadra() }
    override fun onStableAreaChanged(r: Rect) {}
    /** Si guarda un'altra app, per esempio la musica: la mappa si ferma ma resta pronta, così quando si torna c'è già. Dopo cinque minuti si chiude davvero. */
    override fun onSurfaceDestroyed(c: SurfaceContainer) { val x = v ?: return chiudi(); if (!ferma) try { ferma = true; x.ferma(); x.mappa.onPause(); x.mappa.onStop(); finto?.surface = null } catch (e: Exception) { chiudi() }; s.filo.removeCallbacks(basta); s.filo.postDelayed(basta, 300_000) }
    private var ferma = false; private val basta = Runnable { if (ferma) chiudi() }
    private fun riaccendi() { s.filo.removeCallbacks(basta); val x = v ?: return; if (ferma) { ferma = false; x.mappa.onStart(); x.mappa.onResume(); x.parti() } }
    override fun onScroll(dx: Float, dy: Float) { v?.scorri(dx, dy) }
    override fun onScale(fx: Float, fy: Float, f: Float) { v?.allarga(fx, fy, f) }
    override fun onClick(x: Float, y: Float) { v?.tocca(x, y) }
    fun chiudi() { s.filo.removeCallbacks(basta); val x = v; v = null; quadro = null; val gia = ferma; ferma = false; if (x != null) try { x.ferma(); x.nonRispondo(); x.veicolo.chiudi(); if (!gia) { x.mappa.onPause(); x.mappa.onStop() }; x.mappa.onDestroy() } catch (e: Exception) { android.util.Log.w("navigatore", "auto: mappa", e) }
        try { sopra?.dismiss() } catch (e: Exception) { /* già chiusa */ }; sopra = null; finto?.release(); finto = null }
    fun aspetto() { v?.let { it.notteAuto = s.notte; it.aggiornaStile() }; quadro?.scuro = s.notte }
    private fun inquadra() { if (s.m.guida != null) return; if (s.m.percorsi.isNotEmpty()) v?.itinerari() else centra() }
    fun centra() { val p = s.m.posizione ?: return; v?.let { it.segue = true; it.zoomNormale(); it.centra(p.lat, p.lon) } }
    /** Il tasto che riporta la mappa sull'auto. */
    fun segue() { if (s.m.guida == null) centra() else v?.let { it.segue = true; it.zoomNormale() } }
}
