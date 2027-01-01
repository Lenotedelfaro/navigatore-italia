package it.navigatore.italia

import android.Manifest
import android.text.SpannableString
import android.text.Spanned
import androidx.activity.OnBackPressedCallback
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.CarText
import androidx.car.app.model.Distance
import androidx.car.app.model.DurationSpan
import androidx.car.app.model.ForegroundCarColorSpan
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.car.app.model.Toggle
import androidx.car.app.navigation.model.Maneuver as Manovra
import androidx.car.app.navigation.model.MapController
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutePreviewNavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.TravelEstimate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import it.navigatore.core.Geo
import it.navigatore.core.Itinerari
import it.navigatore.core.Maneuver
import it.navigatore.core.NavEngine
import it.navigatore.core.Punti
import it.navigatore.core.Veicoli
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZonedDateTime

// Le schermate per l'auto. Le forme e le posizioni le decide Android Auto, uguali per tutti i navigatori: qui si dice che cosa scriverci.

internal fun tasto(t: String = "", icona: CarIcon? = null, principale: Boolean = false, colore: CarColor? = null, fai: () -> Unit): Action = Action.Builder().apply { if (t.isNotEmpty()) setTitle(t); icona?.let(::setIcon); if (principale) setFlags(Action.FLAG_PRIMARY); colore?.let(::setBackgroundColor); setOnClickListener { fai() } }.build()
private fun striscia(vararg a: Action?) = ActionStrip.Builder().apply { a.filterNotNull().forEach(::addAction) }.build()
/** Metri scritti come sul telefono: arrotondati, e in chilometri quando sono tanti. */
internal fun distanza(m: Double): Distance { val x = maxOf(0.0, m); return if (x >= 10_000) Distance.create(Math.round(x / 1000).toDouble(), Distance.UNIT_KILOMETERS) else if (x >= 950) Distance.create(Math.round(x / 100) / 10.0, Distance.UNIT_KILOMETERS_P1) else Distance.create((if (x > 250) Math.round(x / 50) * 50 else Math.round(x / 10) * 10).toDouble(), Distance.UNIT_METERS) }
internal fun stima(metri: Double, secondi: Double, altro: TravelEstimate.Builder.() -> Unit = {}): TravelEstimate = TravelEstimate.Builder(distanza(metri), ZonedDateTime.now().plusSeconds(maxOf(0.0, secondi).toLong())).setRemainingTimeSeconds(maxOf(0.0, secondi).toLong()).apply(altro).build()
/** La svolta per il riquadro in alto e per il cruscotto dell'auto, con la nostra freccia. */
internal fun passo(m: Motore, n: Maneuver): Step { val tipo = when (n.type) { Maneuver.Type.PARTI -> Manovra.TYPE_DEPART; Maneuver.Type.DRITTO -> Manovra.TYPE_STRAIGHT; Maneuver.Type.SX -> Manovra.TYPE_TURN_NORMAL_LEFT; Maneuver.Type.DX -> Manovra.TYPE_TURN_NORMAL_RIGHT; Maneuver.Type.LEGG_SX -> Manovra.TYPE_TURN_SLIGHT_LEFT; Maneuver.Type.LEGG_DX -> Manovra.TYPE_TURN_SLIGHT_RIGHT
        Maneuver.Type.STR_SX -> Manovra.TYPE_TURN_SHARP_LEFT; Maneuver.Type.STR_DX -> Manovra.TYPE_TURN_SHARP_RIGHT; Maneuver.Type.TIENI_SX -> Manovra.TYPE_KEEP_LEFT; Maneuver.Type.TIENI_DX -> Manovra.TYPE_KEEP_RIGHT; Maneuver.Type.INVERSIONE -> Manovra.TYPE_U_TURN_LEFT; Maneuver.Type.ROTATORIA -> if (n.exit > 0) Manovra.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW else Manovra.TYPE_ROUNDABOUT_ENTER_CCW
        Maneuver.Type.USCITA_DX -> Manovra.TYPE_OFF_RAMP_NORMAL_RIGHT; Maneuver.Type.USCITA_SX -> Manovra.TYPE_OFF_RAMP_NORMAL_LEFT; Maneuver.Type.IMMISSIONE -> Manovra.TYPE_MERGE_SIDE_UNSPECIFIED; Maneuver.Type.TRAGHETTO -> Manovra.TYPE_FERRY_BOAT; Maneuver.Type.ARRIVO -> Manovra.TYPE_DESTINATION }
    val via = n.streetLabel(); val t = if (n.type == Maneuver.Type.ARRIVO) m.meta?.nome?.ifEmpty { null } ?: "Arrivo" else if (via.isEmpty()) (if (n.exit > 0) "Rotatoria, uscita ${n.exit}" else n.phrase()) else if (n.exit > 0) "$via, uscita ${n.exit}" else via
    return Step.Builder(t).setManeuver(Manovra.Builder(tipo).setIcon(Segni.freccia(n.type)).apply { if (tipo == Manovra.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW) setRoundaboutExitNumber(n.exit) }.build()).apply { if (via.isNotEmpty()) setRoad(via) }.build() }

/** Una riga: titolo, fino a due righe sotto, e poi si tocca, si accende o si apre. */
internal class Rigo(val t: CharSequence, vararg sotto: CharSequence?, val corto: String = "", val icona: CarIcon? = null, val pieno: Boolean = false, val leva: Boolean? = null, var apre: Boolean = false, val fai: (() -> Unit)? = null) { val sotto = sotto.filterNotNull().filter { it.isNotEmpty() }.take(2)
    fun riga(scelta: Boolean = false): Row = Row.Builder().apply { if (corto.isNotEmpty()) setTitle(CarText.Builder(t).addVariant(corto).build()) else setTitle(if (t.isEmpty()) "–" else t);  sotto.forEach(::addText); icona?.let { setImage(it, if (pieno) Row.IMAGE_TYPE_SMALL else Row.IMAGE_TYPE_ICON) }; val f = fai; if (leva != null) setToggle(Toggle.Builder { f?.invoke() }.setChecked(leva).build()) else if (!scelta) { if (f != null) setOnClickListener { f() }; if (apre && f != null) setBrowsable(true) } }.build() }

/** Una schermata per l'auto: si ridisegna da sola quando cambia una delle cose che ha letto, come le pagine del telefono. */
internal abstract class Schermata(protected val s: SessioneAuto, val chi: String = "") : Screen(s.carContext) {
    protected val m: Motore get() = s.m
    protected val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val occhio = SnapshotStateObserver { f -> f() }; private var inCoda = false; private val cambiata: (Schermata) -> Unit = { it.rifai() }
    /** Se l'auto non chiede che cosa disegnare (un tocco arrivato mentre si cambiava schermata), glielo si ricorda: sennò resterebbe quella di prima. */
    private var chiesta = false
    private fun ricorda() { ambito.launch { repeat(12) { delay(1500); if (chiesta || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@launch; android.util.Log.i("navigatore", "auto: schermata da ricordare"); invalidate() } } }
    /** Quante volte ha cambiato davvero aspetto: Android Auto le conta. */
    var giri = 1; protected set
    init { lifecycle.addObserver(object : DefaultLifecycleObserver { override fun onCreate(o: LifecycleOwner) { occhio.start(); s.pila += this@Schermata }; override fun onStart(o: LifecycleOwner) { if (!chiesta) ricorda() }; override fun onDestroy(o: LifecycleOwner) { occhio.stop(); occhio.clear(); ambito.cancel(); s.pila -= this@Schermata } }) }
    fun rifai() { if (inCoda) return; inCoda = true; s.filo.post { inCoda = false; if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) invalidate() } }
    final override fun onGetTemplate(): Template { chiesta = true; var t: Template? = null; try { occhio.observeReads(this, cambiata) { t = disegna() } } catch (e: Exception) { android.util.Log.e("navigatore", "auto: ${javaClass.simpleName}", e) }; s.mostrata(this)
        return t ?: MessageTemplate.Builder("Questa schermata adesso non si apre. Riprova.").setTitle("PartiOra").setHeaderAction(Action.BACK).build() }
    protected abstract fun disegna(): Template
    protected fun indietro(f: () -> Unit) { carContext.onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() = f() }) }

    protected val microfono get() = tasto(icona = Segni.icona(Ic.MICROFONO)) { s.parla() }
    protected fun sullaMappa(intero: Boolean = false) = striscia(if (intero) tasto(icona = Segni.icona(Ic.INTERO)) { s.schermo.v?.itinerari() } else tasto(icona = Segni.icona(Ic.QUI)) { s.schermo.segue() }, tasto(icona = Segni.icona(Ic.PIU)) { s.schermo.v?.zooma(0.8) }, tasto(icona = Segni.icona(Ic.MENO)) { s.schermo.v?.zooma(-0.8) }, Action.PAN)
    /** L'elenco nel riquadro, con la mappa intorno se l'auto lo sa fare. [righe] nullo vuol dire che si sta ancora cercando. */
    protected fun elenco(titolo: String, righe: List<Rigo>?, vuoto: String = "Qui non c'è ancora niente.", prima: Boolean = false, fine: List<Action> = emptyList(), alto: List<Action> = emptyList(), da: Int = 0, altro: ((Int) -> Unit)? = null, scelta: Pair<Int, (Int) -> Unit>? = null, intero: Boolean = false): Template {
        val b = ListTemplate.Builder(); val inizio = if (prima) Action.APP_ICON else Action.BACK; val nuovo = s.livello >= 7
        if (nuovo) b.setHeader(Header.Builder().setTitle(titolo).setStartHeaderAction(inizio).apply { fine.take(2).forEach(::addEndHeaderAction) }.build()) else b.setTitle(titolo).setHeaderAction(inizio)
        if (righe == null) b.setLoading(true) else { val max = s.limite(); val l = righe.drop(da); val i = ItemList.Builder(); if (l.isEmpty()) i.setNoItemsMessage(vuoto)
            val cisono = l.size > max && altro != null && s.passi < 4; (if (cisono) l.take(max - 1) else l.take(max)).forEach { i.addItem(it.riga(scelta != null)) }; if (cisono) i.addItem(Row.Builder().setTitle("Mostra altro").setBrowsable(true).setOnClickListener { altro!!(da + max - 1) }.build())
            if (scelta != null && l.isNotEmpty()) { i.setSelectedIndex(scelta.first.coerceIn(0, minOf(l.size, max) - 1)); i.setOnSelectedListener { n -> scelta.second(n) } }; b.setSingleList(i.build()) }
        val tasti = (if (nuovo) alto else (alto.filter { it.title != null } + fine + alto.filter { it.title == null }).take(2)) // le auto con la versione vecchia hanno posto per due tasti soli
        if (!nuovo) { if (tasti.isNotEmpty()) b.setActionStrip(striscia(*tasti.toTypedArray())); return b.build() }
        return MapWithContentTemplate.Builder().setContentTemplate(b.build()).apply { if (tasti.isNotEmpty()) setActionStrip(striscia(*tasti.take(4).toTypedArray())) }.setMapController(MapController.Builder().setMapActionStrip(sullaMappa(intero)).build()).build()
    }
    protected fun messaggio(titolo: String, t: String, attesa: Boolean = false, icona: CarIcon? = null, vararg tasti: Action): Template = conMappa(MessageTemplate.Builder(t.ifEmpty { "…" }).setTitle(titolo).setHeaderAction(Action.BACK).apply { if (attesa) setLoading(true) else icona?.let(::setIcon); tasti.take(2).forEach(::addAction) }.build())
    /** Il riquadro con la mappa intorno, nelle auto che lo sanno fare. */
    protected fun conMappa(t: Template): Template = if (s.livello >= 7) MapWithContentTemplate.Builder().setContentTemplate(t).setMapController(MapController.Builder().setMapActionStrip(sullaMappa()).build()).build() else t
}

/** Un elenco qualsiasi: menu, luoghi, interruttori. Se è lungo, "Mostra altro" ne apre il seguito. */
internal class ListaAuto(s: SessioneAuto, private val titolo: String, chi: String = "", private val vuoto: String = "Qui non c'è ancora niente.", private val fine: List<Action> = emptyList(), private val alto: (() -> List<Action>)? = null, private val esce: (() -> Unit)? = null, private val prepara: (suspend () -> Unit)? = null, private val da: Int = 0, private val righe: () -> List<Rigo>?) : Schermata(s, chi) {
    init { prepara?.let { f -> ambito.launch { f() } }; esce?.let { f -> indietro { f() } } }
    /* senza la freccetta a destra i nomi lunghi ci stanno interi */
    override fun disegna(): Template = elenco(titolo, righe()?.onEach { it.apre = false }, vuoto, fine = fine, alto = alto?.invoke() ?: listOf(microfono), da = da, altro = { n -> s.schermi.push(ListaAuto(s, titolo, chi, vuoto, fine, alto, null, null, n, righe)) })
}

/** Senza la posizione non si può guidare: il permesso si dà sul telefono, da fermi. */
internal class PermessoAuto(s: SessioneAuto) : Schermata(s) {
    override fun disegna(): Template = MessageTemplate.Builder("Per guidarti, PartiOra deve sapere dove sei. Tocca Continua e dai il permesso sul telefono.").setTitle("PartiOra").setHeaderAction(Action.APP_ICON).setIcon(Segni.icona(Ic.QUI))
        .addAction(Action.Builder().setTitle("Continua").setFlags(Action.FLAG_PRIMARY).setOnClickListener(ParkedOnlyOnClickListener.create { carContext.requestPermissions(listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) { si, _ -> if (Manifest.permission.ACCESS_FINE_LOCATION in si) s.permessoDato() } }).build()).build()
}

/** La schermata iniziale. */
internal class CasaAuto(s: SessioneAuto) : Schermata(s) {
    private class Stima(val lat: Double, val lon: Double, val alle: Long, val testo: String); private val stime = mutableStateMapOf<String, Stima>(); private var conta: Job? = null
    init { lifecycle.addObserver(object : DefaultLifecycleObserver { override fun onStart(o: LifecycleOwner) { conta?.cancel(); conta = ambito.launch { delay(1200); while (true) { quantoManca(); delay(30_000) } } }; override fun onStop(o: LifecycleOwner) { conta?.cancel() } }) }
    /** Quanto ci vuole per casa e lavoro da qui: si ricalcola solo quando si guarda questa schermata, ogni dieci minuti o dopo tre chilometri. */
    private suspend fun quantoManca() { val p = m.posizione ?: return; if (m.guida != null || m.meta != null || m.calcola || m.modo == "piedi") return
        for (v in m.memoria.preferiti.filter { it.t == "casa" || it.t == "lavoro" }) { val prima = stime[v.t]; if (prima != null && System.currentTimeMillis() - prima.alle < 600_000 && Geo.dist(prima.lat, prima.lon, p.lat, p.lon) < 3000) continue
            val t = if (Geo.dist(p.lat, p.lon, v.a, v.o) < 250) "Sei qui" else try { m.strada(v.luogo()) { alternatives = 0 }.routes[0].let { NavEngine.shortTime(it.seconds) + ", " + NavEngine.shortDistance(it.meters) } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { prima?.testo ?: "" }
            if (m.guida != null || m.meta != null) return; stime[v.t] = Stima(p.lat, p.lon, System.currentTimeMillis(), t) } }
    override fun disegna(): Template { val o = m.memoria; val posti = o.preferiti; val r = ArrayList<Rigo>()
        for ((k, n, g) in listOf(Triple("casa", "Casa", Segni.CASA), Triple("lavoro", "Lavoro", Segni.LAVORO))) posti.find { it.t == k }?.let { v -> r += Rigo(n, stime[k]?.testo?.ifEmpty { null } ?: v.luogo().dove, icona = Segni.icona(g)) { m.vaiA(v.luogo()) } }
        val altri = posti.filter { it.t != "casa" && it.t != "lavoro" }; val fatti = o.recenti
        if (altri.isNotEmpty()) r += Rigo("Preferiti", if (altri.size == 1) "Un luogo" else "${altri.size} luoghi", icona = Segni.icona(Segni.CUORE), apre = true) { s.apri(luoghiAuto(s, "Preferiti") { m.memoria.preferiti.filter { it.t != "casa" && it.t != "lavoro" }.map { it.luogo() } }) }
        if (fatti.isNotEmpty()) r += Rigo("Ultime destinazioni", corto = "Recenti", sotto = arrayOf(fatti.take(3).joinToString(", ") { it.n }), icona = Segni.icona(Segni.OROLOGIO), apre = true) { s.apri(luoghiAuto(s, "Ultime destinazioni") { listOfNotNull(m.memoria.sosta) + m.memoria.recenti.map { it.luogo() } }) }
        r += Rigo("Benzinai vicini", "Con i prezzi di oggi", icona = Segni.icona(Segni.POMPA), apre = true) { s.apri(s.viciniAuto("benzinai", false)) }
        r += Rigo("Altri posti vicini", "Farmacie, parcheggi, bar e altro", icona = Segni.icona("M12 21.500s7-6.200 7-11.700a7 7 0 0 0-14 0c0 5.500 7 11.700 7 11.700zM12 10v.01", 24f), apre = true) { s.apri(postiAuto(s, false)) }
        if (r.size < 4) r.add(0, Rigo("Cerca una destinazione", "Indirizzo, paese o attività", icona = Segni.icona(Segni.LENTE), apre = true) { s.apri(CercaAuto(s)) })
        return elenco("PartiOra", r, prima = true, fine = listOf(tasto(icona = Segni.icona(Segni.LENTE)) { s.apri(CercaAuto(s)) }), alto = listOf(tasto(icona = Segni.icona(Ic.REGOLA)) { s.apri(opzioniAuto(s)) }, microfono))
    }
}

private fun dove(m: Motore, l: Luogo) = listOf(m.posizione?.let { NavEngine.shortDistance(Geo.dist(it.lat, it.lon, l.lat, l.lon)) } ?: "", l.dove).filter { it.isNotEmpty() }.joinToString(", ")
private fun vai(m: Motore, l: Luogo) { if (m.guida != null) m.fermatiA(l) else m.vaiA(l) }
private fun luoghiAuto(s: SessioneAuto, titolo: String, l: () -> List<Luogo>) = ListaAuto(s, titolo) { val m = s.m; Snapshot.withoutReadObservation { l().map { x -> Rigo(x.nome, dove(m, x), icona = Segni.icona(if (titolo == "Preferiti") Segni.CUORE else Segni.OROLOGIO)) { vai(m, x) } } } }

/** Scrivere una destinazione: da fermi con la tastiera dell'auto, in viaggio a voce. In guida il posto scelto diventa una sosta. */
internal class CercaAuto(s: SessioneAuto, private val inizio: String = "") : Schermata(s, "cerca") {
    private var testo = inizio; private var l by mutableStateOf<List<Luogo>?>(null); private var lavora by mutableStateOf(false); private var cerca: Job? = null
    init { cerca(inizio) }
    private fun cerca(t: String, intera: Boolean = false) { testo = t; cerca?.cancel(); cerca = ambito.launch { if (t.isBlank()) { lavora = false; l = m.memoria.preferiti.map { it.luogo() } + m.memoria.recenti.map { it.luogo() }; return@launch }
        val p = m.posizione; m.ricerca.suggerisci(t, p?.lat ?: 42.5, p?.lon ?: 12.5, m.memoria.preferiti + m.memoria.recenti, m.memoria.tomtom, { m.controllaRete(); m.online }, { lavora = it }, intera) { l = it } } }
    override fun disegna(): Template { val x = l ?: emptyList(); val b = SearchTemplate.Builder(object : SearchTemplate.SearchCallback { override fun onSearchTextChanged(t: String) { if (t != testo) cerca(t) }; override fun onSearchSubmitted(t: String) { if (t != testo || x.isEmpty()) cerca(t, true) } })
            .setHeaderAction(Action.BACK).setSearchHint(if (m.guida != null) "Dove ci fermiamo?" else "Dove vai?").setShowKeyboardByDefault(inizio.isEmpty()).setActionStrip(striscia(microfono)); if (inizio.isNotEmpty()) b.setInitialSearchText(inizio)
        if (x.isEmpty() && lavora) return b.setLoading(true).build()
        return b.setItemList(ItemList.Builder().setNoItemsMessage(if (testo.isBlank()) "Scrivi un indirizzo, un paese o il nome di un posto." else if (m.online) "Nessun risultato." else "Senza internet la ricerca usa le mappe salvate.").apply { x.take(s.limite()).forEach { y -> addItem(Rigo(y.nome, Snapshot.withoutReadObservation { dove(m, y) }, icona = Segni.icona(Segni.LENTE)) { s.via("cerca"); vai(m, y) }.riga()) } }.build()).build() }
}

private val VICINI = listOf("benzinai", "aree", "ricarica", "parcheggi", "bar", "ristoranti", "farmacie", "ps", "ospedali", "stazioni", "bancomat", "poste", "supermercati", "pizzerie", "tabacchi", "commerciali", "fermate", "intesa", "inpost", "ups", "gls", "brt")
/** Le categorie di posti, prima quelle che servono di più in viaggio. */
internal fun postiAuto(s: SessioneAuto, davanti: Boolean): Schermata { val tutte = Punti.GRUPPI.flatMap { it.drop(1) }.filter { it !in Punti.FERMI }; val l = (VICINI.filter { it in tutte } + tutte.filter { it !in VICINI }).filter { davanti || it != "benzinai" }
    return ListaAuto(s, if (davanti) "Fermati lungo la strada" else "Posti vicini") { (if (davanti) listOf(Rigo("Benzinaio che costa meno", "Fra quelli sulla tua strada", icona = Segni.icona(Segni.EURO), apre = true) { s.apri(s.viciniAuto("benzinai", true)) }, Rigo("Scrivi o cerca un posto", icona = Segni.icona(Segni.LENTE), apre = true) { s.apri(CercaAuto(s)) }) else emptyList()).let { p -> val c = l.map { k -> Rigo(Punti.nome(k), icona = simbolo(k), pieno = true, apre = true) { s.apri(s.viciniAuto(k, false)) } }; if (davanti) p.take(1) + c.take(3) + p.drop(1) + c.drop(3) else c } } }
/** I più vicini di una categoria; in viaggio quelli sulla strada davanti. [eco]: prima quelli che costano meno. */
internal fun SessioneAuto.viciniAuto(k: String, eco: Boolean): Schermata { var l by mutableStateOf<List<Trovato>?>(null); var vuoto = "Nessun risultato nei dintorni."; val inGuida = m.guida != null; val carb = m.memoria.carburante
    fun prezzo(x: Trovato) = x.prezzi?.getOrNull(carb)?.takeIf { it > 0 } ?: 99.0
    return ListaAuto(this, if (k == "benzinai" && eco) "Benzinai più economici" else Punti.nome(k), "vicini", if (inGuida) "Lungo la strada non ne trovo." else vuoto, if (k == "benzinai") listOf(tasto(icona = Segni.icona(if (eco) Segni.STRADE else Segni.EURO)) { apri(viciniAuto(k, !eco)) }) else emptyList(), prepara = {
        // appena installata l'app i prezzi stanno ancora arrivando dal sito
        if (k == "benzinai" && m.online) withTimeoutOrNull(12_000) { while (m.raccolte.benzinai.isEmpty()) delay(300) }
        val p = m.posizione; l = try { if (inGuida) m.punti.postiDavanti(k, eco) else if (p == null) emptyList() else { var r = emptyList<Trovato>(); for (raggio in listOf(4000.0, 12_000.0, 40_000.0)) { r = m.punti.postiQui(k, p.lat, p.lon, raggio); if (r.size > 8) break }; if (eco) r.take(30).sortedBy(::prezzo) else r } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { emptyList() } }) {
        l?.let { t -> Snapshot.withoutReadObservation { val at = m.stato?.along ?: 0.0; t.take(20).map { x -> val b = x.x.x as? Benzinaio; val f = x.x.x as? Farmacia; val d = if (x.at > at) "tra " + NavEngine.shortDistance(x.at - at) else lontano(m, x.x); val dove = m.punti.indirizzo(x.x)
            Rigo(x.x.nome, b?.scritta(carb) ?: f?.detto(), listOf(d, dove).filter { it.isNotEmpty() }.joinToString(", "), icona = simbolo(k), pieno = true) { val y = m.punti.luogo(x.x); if (m.guida != null) { torna(); m.fermatiA(y) } else m.vaiA(y) } } } } } }
/** Il simbolo di una categoria, uguale a quello sulla mappa. */
private fun simbolo(k: String): CarIcon? = Segni.simbolo(k)
internal fun SessioneAuto.gruppoAuto(g: List<Punti.Punto>): Schermata = ListaAuto(this, "${g.size} ${Punti.nome(g[0].k)} qui", "gruppo", esce = { m.punti.chiudi() }) { Snapshot.withoutReadObservation { g.take(20).map { x -> Rigo(x.nome, (x.x as? Benzinaio)?.scritta(m.memoria.carburante), listOf(lontano(m, x), m.punti.indirizzo(x)).filter { it.isNotEmpty() }.joinToString(", "), icona = simbolo(x.k), pieno = true) { m.punti.scelto = x } } } }

/** Un punto toccato sulla mappa. */
internal class PuntoAuto(s: SessioneAuto, private val x: Punti.Punto) : Schermata(s, "punto") {
    init { indietro { if (m.punti.gruppo != null) m.punti.scelto = null else m.punti.chiudi() } }
    override fun disegna(): Template = Snapshot.withoutReadObservation { val uno = Punti.CATEGORIE[x.k]?.uno ?: ""; val note = m.punti.notizie(x); val b = x.x as? Benzinaio; val f = x.x as? Farmacia; val p = Pane.Builder()
        p.addRow(Rigo(uno.ifEmpty { x.nome }.replaceFirstChar { it.uppercase() }, listOf(lontano(m, x), m.punti.indirizzo(x)).filter { it.isNotEmpty() }.joinToString(", "), icona = simbolo(x.k), pieno = true).riga())
        (if (b != null) CARBURANTI.indices.mapNotNull { b.scritta(it).ifEmpty { null } }.let { l -> listOf(l.take(2).joinToString(", "), l.drop(2).joinToString(", ")) } else if (f != null) listOf(f.detto()) else note).filter { it.isNotEmpty() }.take(3).forEach { p.addRow(Rigo(it).riga()) }
        if (x.k !in Punti.FERMI) { p.addAction(tasto("Portami qui", principale = true) { m.punti.chiudi(); m.vaiA(m.punti.luogo(x)) }); p.addAction(tasto("Aggiungi sosta") { m.punti.chiudi(); m.fermatiA(m.punti.luogo(x)); CarToast.makeText(carContext, "Sosta aggiunta: ${x.nome}", CarToast.LENGTH_SHORT).show() }) }
        conMappa(PaneTemplate.Builder(p.build()).setTitle(x.nome.ifEmpty { "Punto" }).setHeaderAction(Action.BACK).build()) }
}

private fun euroCorti(x: Double) = if (x < 100) Parco.soldi(x) else "${Math.round(x)} €"
/** «Consigliato, 2 h 32»: la durata la scrive l'auto, nella sua lingua. */
private fun nomeETempo(v: Itinerari.Scelta, nome: String = v.nome): CharSequence = SpannableString("$nome, –").apply { setSpan(DurationSpan.create(maxOf(1L, Math.round(v.x.r.seconds / 60.0)) * 60), length - 1, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE) }
/** Pedaggio e carburante separati, come nei riquadri del telefono. */
private fun spese(l: List<Itinerari.Scelta>, v: Itinerari.Scelta, elettrica: Boolean): List<String> { val p = if (v.x.ped > 0) "Pedaggio ${euroCorti(v.x.ped)}" else if (v.x.r.toll) "Pedaggio non stimato" else "Senza pedaggio"; val c = if (v.x.tot.isNaN()) "" else (if (elettrica) "Corrente " else "Carburante ") + euroCorti(v.x.tot - v.x.ped); return if (l.none { it.x.ped > 0 || it.x.r.toll } && c.isEmpty()) listOf(Itinerari.inBreve(v.x.r, 34)) else listOf(p, c) }

/** Gli itinerari proposti, con lo stesso colore della linea sulla mappa. */
internal class ItinerariAuto(s: SessioneAuto) : Schermata(s, "itinerari") {
    private var basta by mutableStateOf(false); private var visti = 0
    init { indietro { m.chiudiItinerari() }; ambito.launch { delay(5000); basta = true } }
    private fun parti() { m.parti(m.partenza != null || s.daSolo) }
    override fun disegna(): Template { val meta = m.meta; val nome = (meta?.nome ?: "").ifEmpty { "Itinerari" }; val o = m.memoria; val l = m.lista; val scura = s.notte
        if (m.errore.isNotEmpty() && l.isEmpty()) return messaggio(nome, m.errore, false, null, tasto("Riprova", principale = true) { m.ricalcola() }, tasto("Chiudi") { m.chiudiItinerari() })
        val gia = meta?.let { x -> o.preferiti.find { Geo.dist(it.a, it.o, x.lat, x.lon) < 40 } }
        val alto = listOfNotNull(tasto(icona = Segni.icona(Ic.REGOLA)) { s.apri(viaggiareAuto(s)) }, tasto(icona = if (gia != null) Segni.stella() else Segni.icona(Ic.STELLA20)) { meta?.let { x -> if (gia != null) { o.togli(gia); m.avviso = "Tolto dai preferiti" } else { o.salva(x.copy(tipo = ""), "preferito"); m.avviso = "Salvato nei preferiti" }; m.luoghiCambiati() } }, microfono)
        // l'elenco si mostra quando è completo, o dopo cinque secondi: Android Auto accetta pochi cambi, e intanto le strade si vedono già sulla mappa
        val attesa = l.isEmpty() || m.cercaAltre && !basta; if (!attesa && l.size != visti) { if (visti > 0) giri++; visti = l.size }
        val elettrica = Veicoli.elettrica(m.parco.inUso()); val righe = l.map { v -> val e = spese(l, v, elettrica); Rigo(nomeETempo(v), e.getOrNull(0), e.getOrNull(1), icona = Segni.striscia(Itinerari.colore(v.k, scura), v === l.getOrNull(m.scelto)), pieno = true) }
        val max = s.limite(ConstraintManager.CONTENT_LIMIT_TYPE_ROUTE_LIST); val titolo = m.sosta?.let { "$nome, con sosta" } ?: nome
        if (righe.size > max && s.livello >= 7) return elenco(titolo, righe, alto = listOf(tasto("Parti", principale = true, fai = ::parti)) + alto, scelta = m.scelto to { i -> m.scegli(i) }, intero = true)
        val b = RoutePreviewNavigationTemplate.Builder().setTitle(titolo).setHeaderAction(Action.BACK).setActionStrip(striscia(*alto.toTypedArray())).setMapActionStrip(sullaMappa(true))
        if (attesa) return b.setLoading(true).build()
        return b.setItemList(ItemList.Builder().apply { righe.take(max).forEach { addItem(it.riga(true)) }; setSelectedIndex(m.scelto.coerceIn(0, minOf(max, righe.size) - 1)); setOnSelectedListener { i -> m.scegli(i) } }.build()).setNavigateAction(tasto("Parti", fai = ::parti)).build()
    }
}
/** Le altre strade mentre si è già in viaggio. */
internal fun SessioneAuto.altreAuto(): Schermata = ListaAuto(this, "Altre strade", "altre", esce = { m.altreStrade = null }) { val a = m.altreStrade; if (a == null) emptyList() else { val l = a.lista // mentre si cerca è nullo: l'auto mostra l'attesa
    if (l.isEmpty()) (if (a.nota.endsWith("…")) null else listOf(Rigo(a.nota))) else l.mapIndexed { i, v -> val e = spese(l, v, m.parco.elettrica); Rigo(nomeETempo(v, if (i == a.mia) "Strada di adesso" else v.nome), e.getOrNull(0), e.getOrNull(1), icona = Segni.striscia(Itinerari.colore(v.k, notte), i == a.mia), pieno = true) { torna(); m.prendi(a, i) } } } }

/** La guida. */
internal class GuidaAuto(s: SessioneAuto) : Schermata(s) {
    init { indietro { m.chiediFine() } }
    private fun tinta(x: Long) = CarColor.createCustom(x.toInt(), x.toInt())
    override fun disegna(): Template { val x = m.stato; val n = x?.next; val a = x?.after; val o = m.memoria; val voce = o.attiva("voce")
        val b = NavigationTemplate.Builder().setBackgroundColor(tinta(if (x?.unpaved == true) 0xFF8A4B14 else if (n != null && autostrada(n.ref)) 0xFF00703C else 0xFF0B4EA2)).setMapActionStrip(sullaMappa())
            .setActionStrip(striscia(tasto(icona = Segni.icona(Ic.ALTRI, spesso = 4.5f)) { s.apri(menuAuto(s)) }, microfono, tasto(icona = Segni.icona(if (voce) Ic.VOCE else Ic.MUTO)) { o.imposta("voce", !voce); if (voce) m.voci.zitto() }, tasto("Ferma", principale = true, colore = CarColor.RED) { m.chiediFine() }))
        b.setNavigationInfo(if (n == null || m.calcola && !x.su) RoutingInfo.Builder().setLoading(true).build() else RoutingInfo.Builder().setCurrentStep(passo(m, n), distanza(x.toNext)).apply { if (a != null && a.at - n.at < 400 && x.toNext < 600) setNextStep(passo(m, a)) }.build())
        if (x != null) b.setDestinationTravelEstimate(stima(x.remainingMeters, x.remainingSeconds) { val e = m.parco.spesi // sotto l'auto scrive l'ora di arrivo e i chilometri; i minuti e i soldi vanno in questa riga
            val tempo = (if (m.finale != null) "Sosta " else "") + NavEngine.shortTime(x.remainingSeconds); fun riga(soldi: String) = SpannableString(tempo + soldi).apply { if (soldi.isNotEmpty()) setSpan(ForegroundCarColorSpan.create(CarColor.GREEN), tempo.length + 2, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE) }
            if (e == null) setTripText(CarText.create(riga(""))) else { setTripText(CarText.create(riga(if (m.finale != null) ", ${euroCorti(e)}" else ", spesi ${euroCorti(e)}"))); setTripIcon(Segni.icona(Segni.EURO)) } })
        return b.build() }
}

/** Tutto il resto, a un tocco dalla guida. */
internal fun menuAuto(s: SessioneAuto): Schermata = ListaAuto(s, "Altro", alto = { emptyList() }) { val m = s.m; val o = m.memoria; val piedi = m.modo == "piedi"; listOfNotNull(
    Rigo("Fermati lungo la strada", "Benzinai, bar, farmacie e altro", icona = Segni.icona(Segni.POMPA), apre = true) { s.apri(postiAuto(s, true)) },
    if (piedi) null else Rigo("Altre strade", "Tempi e spesa da qui", icona = Segni.icona(Segni.STRADE), apre = true) { m.inViaggio() },
    Rigo("Consumi del viaggio", Snapshot.withoutReadObservation { m.parco.voceMenu() }, icona = Segni.icona(Segni.EURO), apre = true) { s.apri(ConsumiAuto(s)) },
    if (piedi) null else Rigo("Segnala un autovelox mobile", "Qui, per chi arriva dopo", icona = Segni.icona(Ic.SEGNALA)) { s.torna(); m.segnala() },
    if (m.finale != null) Rigo("Togli la sosta", m.meta?.nome, icona = Segni.icona(Ic.X)) { s.torna(); m.togliSosta() } else null,
    if (piedi) null else Rigo("Qui non si passa", "Strada chiusa o non percorribile", icona = Segni.icona("M22 13a9 9 0 1 1-18 0a9 9 0 0 1 18 0M8 13h10"), apre = true) { s.apri(s.chiusaAuto()) },
    Rigo("Vedi tutto il percorso", icona = Segni.icona(Ic.INTERO)) { s.torna(); s.schermo.v?.intero() },
    Rigo("Come vuoi viaggiare", "Caselli, autostrade, traffico", icona = Segni.icona(Ic.REGOLA), apre = true) { s.apri(viaggiareAuto(s)) },
    Rigo("Voce", if (o.attiva("voce")) "Accesa" else "Spenta", icona = Segni.icona(Ic.VOCE), apre = true) { s.apri(voceMusica(s)) },
    Rigo("Aspetto della mappa", "Stile, punto di vista, palazzi", icona = Segni.icona(Ic.STRATI), apre = true) { s.apri(aspettoAuto(s)) },
    Rigo("Veicolo", m.parco.nomeBreve().ifEmpty { MEZZI.first { it.first == m.modo }.second }, icona = Segni.icona(Ic.AUTO), apre = true) { s.apri(veicoliAuto(s)) }) }
internal fun opzioniAuto(s: SessioneAuto): Schermata = ListaAuto(s, "Impostazioni") { val m = s.m; val o = m.memoria; listOf(
    Rigo("Come vuoi viaggiare", "Caselli, autostrade, traffico, avvisi", icona = Segni.icona(Ic.REGOLA), apre = true) { s.apri(viaggiareAuto(s)) },
    Rigo("Veicolo", m.parco.nomeBreve().ifEmpty { MEZZI.first { it.first == m.modo }.second }, icona = Segni.icona(Ic.AUTO), apre = true) { s.apri(veicoliAuto(s)) },
    Rigo("Voce", if (o.attiva("voce")) "Accesa" else "Spenta", icona = Segni.icona(Ic.VOCE), apre = true) { s.apri(voceMusica(s)) },
    Rigo("Aspetto della mappa", "Stile, punto di vista, palazzi", icona = Segni.icona(Ic.STRATI), apre = true) { s.apri(aspettoAuto(s)) },
    Rigo("Punti sulla mappa", if (m.punti.accese == 1) "Una categoria accesa" else "${m.punti.accese} categorie accese", icona = Segni.icona(Segni.CUORE), apre = true) { s.apri(puntiAuto(s)) },
    Rigo("Che cosa puoi dire", "Al tasto del microfono", icona = Segni.icona(Ic.MICROFONO), apre = true) { s.apri(s.esempiAuto()) }) }
/** Una riga che a ogni tocco passa alla scelta seguente. */
private fun <T> giro(t: String, l: List<Pair<T, String>>, ora: T, icona: String, metti: (T) -> Unit) = Rigo(t, (l.find { it.first == ora } ?: l[0]).second, icona = Segni.icona(icona)) { metti(l[(l.indexOfFirst { it.first == ora } + 1) % l.size].first) }
internal fun viaggiareAuto(s: SessioneAuto): Schermata = ListaAuto(s, "Come vuoi viaggiare") { val m = s.m; val o = m.memoria; fun rifai() { if (m.guida == null && m.meta != null) m.ricalcola() }
    fun leva(k: String, t: String, n: String, strada: Boolean) = Rigo(t, n, leva = o.attiva(k)) { o.imposta(k, !o.attiva(k)); if (strada) rifai() }
    listOf(leva("caselli", "Evita caselli", "Solo strade senza pedaggio", true), leva("autostrade", "Evita autostrade", "Statali e provinciali", true), leva("traffico", "Traffico", "Tempi veri e strade più rapide", true),
        giro("Per te conta di più", listOf("tempo" to "Il tempo", "equilibrio" to "Equilibrio fra tempo e spesa", "spesa" to "La spesa"), o.conta, Segni.EURO) { m.contaDiPiu(it) }, leva("ztl", "Evita ZTL", "Per le zone salvate sul telefono", true),
        leva("panoramiche", "Strade panoramiche", "Passi, colline e curve", true), giro("Strade sterrate", listOf(0 to "Evita", 1 to "Consenti", 2 to "Preferisci"), o.sterrate, Segni.STRADE) { o.sterrate = it; rifai() }, leva("traghetti", "Evita traghetti", "Resta sulla terraferma", true),
        leva("limiti", "Avvisa se supero il limite", "Voce e tachimetro rosso", false), leva("velox", "Autovelox", "Fissi e mobili segnalati", false), giro("Curve e discese", listOf("normale" to "Avviso solo se vai troppo forte", "tornanti" to "Solo tornanti", "spenti" to "Spenti"), o.curve, Ic.SEGNALA) { o.curve = it; m.pericoli.finito() }) }
internal fun voceMusica(s: SessioneAuto): Schermata = ListaAuto(s, "Voce") { val m = s.m; val o = m.memoria; val v = m.voci; val forza = o.forzaVoce; listOfNotNull(
    Rigo("Indicazioni a voce", "Svolte, limiti e autovelox", leva = o.attiva("voce")) { val si = !o.attiva("voce"); o.imposta("voce", si); if (!si) v.zitto() },
    Rigo("Volume della voce", if (forza in 95..105) "Come la musica" else if (forza < 100) "Più bassa della musica" else if (forza < 150) "Più forte della musica" else "Molto più forte della musica", icona = Segni.icona(Ic.VOCE)) { o.forzaVoce = when { forza < 95 -> 100; forza <= 105 -> 130; forza < 150 -> 170; else -> 60 }; if (o.attiva("voce")) v.prova() },
    giro("Musica mentre parla la guida", listOf("abbassa" to "Si abbassa", "uguale" to "Resta uguale", "pausa" to "In pausa"), o.musica, Ic.SUONA) { o.musica = it },
    if (v.musicaVista) Rigo(if (v.musicaAccesa) "Metti in pausa la musica" else "Fai ripartire la musica", icona = Segni.icona(if (v.musicaAccesa) Ic.PAUSA else Ic.SUONA)) { v.musica() } else null, if (v.musicaVista) Rigo("Brano successivo", icona = Segni.icona(Ic.DOPO)) { v.brano(true) } else null, if (v.musicaVista) Rigo("Brano precedente", icona = Segni.icona(Ic.PRIMA)) { v.brano(false) } else null) }
internal fun aspettoAuto(s: SessioneAuto): Schermata = ListaAuto(s, "Aspetto della mappa") { val m = s.m; val o = m.memoria; listOf(giro("Stile", STILI.map { it.id to it.nome }, o.stile, Ic.STRATI) { o.stile = it }, giro("Da dove guardi", VISTE.map { it.first to it.second }, o.vista, Ic.AUTO) { o.vista = it; s.schermo.segue() },
    giro("Palazzi 3D e satellite in viaggio", listOf("auto" to "Solo in città", "sempre" to "Sempre", "mai" to "Spenti"), o.palazzi, Segni.LAVORO) { o.palazzi = it; if (it == "auto") m.confine.riparti(); m.decidiAspetto() }) }
internal fun puntiAuto(s: SessioneAuto): Schermata = ListaAuto(s, "Punti sulla mappa") { val m = s.m; val u = m.punti; val max = s.limite(); listOf(Rigo("Tutti i punti", if (u.accese > 0) "Accesi" else "Spenti", leva = u.accese > 0) { u.tutti(u.accese == 0) }) + Punti.GRUPPI.flatMap { g -> val p = g.drop(1).chunked(max); p.mapIndexed { i, l -> val nome = if (i == 0) g[0] else "${g[0]}, altri"
    Rigo(nome, l.take(2).joinToString(", ") { Punti.nome(it) } + if (l.size > 2) " e altri" else "", icona = simbolo(l[0]), pieno = true, apre = true) { s.apri(ListaAuto(s, nome) { l.map { k -> Rigo(Punti.nome(k), leva = u.acceso(k)) { u.accendi(k, !u.acceso(k)) } } }) } } } }
internal fun veicoliAuto(s: SessioneAuto): Schermata = ListaAuto(s, "Veicolo") { val m = s.m; val p = m.parco; val ora = p.inUso()?.let(Parco::id)
    p.veicoli.map { v -> val on = Parco.id(v) == ora; Rigo(Parco.nome(v), if (on) "In uso adesso" else Parco.descritto(v), icona = Segni.icona(if (Parco.moto(v)) Ic.MOTO else Ic.AUTO)) { if (!on) p.usa(v) } } + MEZZI.filter { it.first != m.modo }.map { (k, t, i) -> Rigo(when (k) { "piedi" -> "Vai a piedi"; "moto" -> "Vai in moto"; else -> "Vai in auto" }, icona = Segni.icona(i)) { m.cambiaMezzo(k) } } + if (p.veicoli.isEmpty()) listOf(Rigo("I tuoi veicoli", "Si aggiungono dal telefono, in Il mio veicolo")) else emptyList() }
internal fun SessioneAuto.chiusaAuto(): Schermata { val qui = m.stradaDa(false); val poi = m.stradaDa(true); val vicina = m.svoltaVicina; return ListaAuto(this, "Quale strada non si può fare?", "chiusa") { listOfNotNull(Rigo(if (qui.isEmpty()) "Quella davanti a me" else "Davanti a me: $qui") { torna(); m.nonSiPassa(false) }, if (vicina) Rigo(if (poi.isEmpty()) "Quella dopo la svolta" else "Dopo la svolta: $poi") { torna(); m.nonSiPassa(true) } else null, Rigo("Annulla") { torna() }) } }
internal fun SessioneAuto.esempiAuto(): Schermata = ListaAuto(this, "Che cosa puoi dire", "esempi") { Assistente.ESEMPI.map { (t, l) -> Rigo(t, *l.take(2).map { "“$it”" }.toTypedArray()) } }
internal fun SessioneAuto.domandaAuto(d: Motore.Domanda): Schermata = ListaAuto(this, d.titolo, "domanda", esce = { m.rispondi(d, null) }) { listOfNotNull(Rigo(d.si, d.testo) { m.rispondi(d, d.fsi) }, d.terzo?.let { (t, f) -> Rigo(t) { m.rispondi(d, f) } }, Rigo(d.no) { m.rispondi(d, d.fno) }) }

/** Quanto si è messo al distributore: gli stessi tagli del telefono. */
internal fun SessioneAuto.pienoAuto(): Schermata { val p = m.parco; val d = p.domanda; val f = p.inUso()?.let { Veicoli.pompa(Veicoli.al(it)) } ?: 0; var pieno by mutableStateOf(false); val prezzo = d?.b?.prezzi?.getOrElse(f) { 0.0 } ?: 0.0; fun messo(e: Int) { d?.let { p.rifornito(it, f, e.toDouble(), prezzo, pieno) } }
    fun taglio(e: Int) = Rigo("$e €", if (prezzo > 0) Parco.quanti(e / prezzo, f) else null) { messo(e) }
    return ListaAuto(this, if (d?.tardi == true) "Hai fatto benzina?" else "Quanto hai messo?", "pieno", alto = { listOf(tasto("No") { p.chiudiDomanda(true) }) }, esce = { p.chiudiDomanda(false) }) { listOf(taglio(20), taglio(30), taglio(50), taglio(60), Rigo("Ho riempito il serbatoio", leva = pieno) { pieno = !pieno },
        Rigo("Altro importo", d?.b?.let { b -> b.nome + if (prezzo > 0) ", ${Veicoli.nomeCarb(f)} a ${Parco.dec(prezzo, 3)} €" else "" }, apre = true) { apri(ListaAuto(this, "Altro importo", "pieno-altro") { listOf(10, 15, 40, 70, 80, 100).map(::taglio) }) }) } }

/** Quanto si sta consumando. Sono stime, e lo dice il titolo. */
internal class ConsumiAuto(s: SessioneAuto) : Schermata(s) {
    private var giro by mutableIntStateOf(0)
    init { ambito.launch { while (true) { delay(5000); giro++ } } }
    override fun disegna(): Template { giro; return Snapshot.withoutReadObservation { val x = m.parco.conti(); if (x == null) messaggio("Consumi del viaggio", if (m.parco.veicoloInViaggio != null) "Manca il consumo del tuo veicolo: scrivilo sul telefono e ti dico quanto spendi." else "Dimmi sul telefono che veicolo hai: dal prossimo viaggio ti dico quanto spendi.") else {
        val u = Veicoli.unita(x.f); val arrivo = (m.finale ?: m.meta)?.nome ?: "arrivo"; fun soldi(q: Double, ped: Double) = if (x.p > 0) Parco.soldi(q * x.p + ped) else Parco.quanti(q, x.f)
        conMappa(PaneTemplate.Builder(Pane.Builder().addRow(Rigo("Spesi finora", soldi(x.q, x.pagato) + ", " + Parco.quanti(x.q, x.f) + if (x.pagato > 0) ", con ${Parco.soldi(x.pagato)} di pedaggio" else "").riga()).addRow(Rigo("In tutto fino a $arrivo", soldi(x.q + x.resta, x.ped) + ", " + Parco.quanti(x.q + x.resta, x.f) + if (x.ped > 0) ", con ${Parco.soldi(x.ped)} di pedaggio" else "").riga())
            .addRow(Rigo("Ogni 100 km", (if (x.adesso > 0) "${Parco.dec(x.adesso)} $u adesso" else "–") + if (x.metri > 500) ", ${Parco.dec(x.q / x.metri * 1e5)} $u di media" else "").riga()).addRow(Rigo("Autonomia", x.autonomia?.let { "${Parco.intero(it)} km adesso, ${Parco.intero(maxOf(0.0, it - x.resta / x.media * 100))} km all'arrivo" } ?: "La so dopo un pieno segnato").riga()).build()).setTitle("Consumi del viaggio, stime").setHeaderAction(Action.BACK).build()) } } }
}

/** L'assistente a voce quando non si è in guida, o quando le risposte possibili sono più di due. */
internal class VoceAuto(s: SessioneAuto) : Schermata(s, "voce") {
    init { indietro { m.assistente.lascia() } }
    override fun disegna(): Template { val a = m.assistente; val v = a.vista ?: return messaggio("PartiOra", "Fatto"); val sente = a.io == "ascolta" && v.tasti.none { it.si }
        if (sente || a.io == "pensa") return messaggio("PartiOra", v.testo, true)
        if (v.tasti.size > 2) return elenco(v.testo, v.tasti.map { t -> Rigo(t.testo) { t.fai() } }, alto = listOf(microfono))
        val tasti = v.tasti.mapIndexed { i, t -> tasto(t.testo, principale = i == 0) { t.fai() } }; return messaggio("PartiOra", v.testo + if (v.sotto.isEmpty()) "" else ". " + v.sotto, false, Segni.icona(Ic.VOCE), *(if (tasti.isEmpty()) listOf(tasto("Chiudi") { a.lascia() }) else tasti).toTypedArray()) }
}
