package it.navigatore.italia

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.Application
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import it.navigatore.core.Fusione
import it.navigatore.core.Geo
import it.navigatore.core.Lungo
import it.navigatore.core.Meteo
import it.navigatore.core.NavEngine
import it.navigatore.core.OfflineRouter
import it.navigatore.core.Planner
import it.navigatore.core.PmTiles
import it.navigatore.core.Anticipo
import it.navigatore.core.Avanti
import it.navigatore.core.Citta
import it.navigatore.core.Copia
import it.navigatore.core.Coda
import it.navigatore.core.Itinerari
import it.navigatore.core.Json
import it.navigatore.core.Rientro
import it.navigatore.core.TomTomRouter
import it.navigatore.core.Route
import it.navigatore.core.RouteRequest
import it.navigatore.core.StreetNames
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.cos

class Posizione(val lat: Double, val lon: Double, val dir: Double, val nanos: Long, val lungo: Double = -1.0)

/** Un controllo di velocità più avanti. [tra] in metri; [limite] vale 0 se non si conosce. */
data class Allerta(val mobile: Boolean, val tra: Int, val limite: Int)
/** Un autovelox mobile segnalato da chi usa l'app. */
class Segnale(val id: Int, val lat: Double, val lon: Double, val dir: Double, val fa: Int, val si: Int)
/** La prossima area di servizio in autostrada. */
data class Area(val nome: String, val tra: Int, val prezzo: String)

/** Un percorso più rapido trovato durante il viaggio, con le parole per proporlo; [at] dice dove si era quando è stato trovato. */
class Proposta(val route: Route, val minuti: Int, val titolo: String, val testo: String, val at: Double)
/** Da qui in su due percorsi sono lo stesso viaggio. */
private const val UGUALI = .88
private val AUTOSTRADA = Regex("^(A|RA)\\s?\\d")

/** Categorie che si cercano anche nell'archivio delle attività. */
private val SOLO_ARCHIVIO = setOf("bar", "tabacchi", "negozi")

class Motore(app: Application) : AndroidViewModel(app), LocationListener {
    val memoria = Memoria(app)
    val zone = Zone(app)
    val ricerca = Ricerca(Attivita(app))
    private val planner = Planner()
    private val fusione = Fusione()
    val sensori = Sensori(app, fusione)

    var meta by mutableStateOf<Luogo?>(null); private set
    var percorsi by mutableStateOf<List<Route>>(emptyList()); private set
    var scelto by mutableIntStateOf(0); private set
    var fonte by mutableStateOf(""); private set
    var calcola by mutableStateOf(false); private set
    var errore by mutableStateOf(""); private set
    var avviso by mutableStateOf("")
    /** Testo da cercare ricevuto da un'altra app. */
    var cercaTesto by mutableStateOf("")
    /** Pagina da aprire, usata dalle prove automatiche. */
    var apri by mutableStateOf("")
    var apriVicini by mutableStateOf("")
    /** Aperto l'elenco dei luoghi vicini: i pulsanti laterali lo coprirebbero. */
    var elenco by mutableStateOf(false)
    var guardaDa = 0.0
    /** Cresce a ogni tocco: lo schermo abbassato torna luminoso. */
    var toccato by mutableIntStateOf(0)
    /** Un autovelox mobile finto più avanti, per le prove automatiche. */
    fun provaVelox() { viewModelScope.launch { delay(9000); val g = guida ?: return@launch; val at = (stato?.along ?: 0.0) + 900; val p = StreetNames.pointAt(g.route, at.coerceAtMost(g.route.meters - 60)); val s = Segnale(-1, p[0], p[1], p[2], 60, 2); mobiliLungo = listOf(at.coerceAtMost(g.route.meters - 60) to s); mobili = listOf(s); giro++ } }
    var meteo by mutableStateOf(""); private set
    var guida by mutableStateOf<NavEngine?>(null); private set
    var stato by mutableStateOf<NavEngine.State?>(null); private set
    var velocita by mutableDoubleStateOf(0.0); private set
    var posizione by mutableStateOf<Posizione?>(null); private set
    var segue by mutableStateOf(true)
    /** Sigla e nome della via in cui si è, letti dalla mappa; vuoti fuori strada. */
    var via by mutableStateOf("" to "")
    /** In orizzontale, durante la guida: vero mentre si vedono anche i tasti che servono di rado. */
    var tutti by mutableStateOf(false)
    /** Quanto è alto il pannello dei percorsi, per tenere l'auto nella parte libera. */
    var foglio = 0
    /** Solo per la prova automatica: quanti cartelli uguali si vedono, con la distanza di adesso o con quella di prima. */
    var contaCartelli: (Boolean) -> Unit = {}
    /** Altezza in pixel del pannello in basso durante la guida: l'auto deve restarci sopra. */
    var pannello by mutableStateOf(0)
    /** Strada fatta e tempo passato dall'inizio della guida, per la velocità media e i chilometri totali. */
    var fatti by mutableStateOf(0.0); private set
    var durata by mutableStateOf(0.0); private set
    /** Velocità media in chilometri orari, soste comprese; -1 finché non si può dire. */
    val media: Int get() = if (durata > 5) Math.round(fatti / durata * 3.6).toInt() else -1
    private var primaLat = 0.0; private var primaLon = 0.0; private var primaQuando = 0L
    private fun conta(lat: Double, lon: Double, v: Double, acc: Double, s: NavEngine.State, r: Route) { val t = SystemClock.elapsedRealtime()
        if (primaQuando > 0 && acc < 60) { val d = Geo.dist(primaLat, primaLon, lat, lon); val vero = (t - primaQuando) / 1000.0; val sec = if (prova) d / Math.max(v, 0.1) else vero.coerceAtMost(30.0); val corre = d < 2000 && (prova || v > 0.6); if (corre) fatti += d; durata += sec
            parco.passo(if (corre) d else 0.0, if (prova) sec else vero, !prova && (d >= 2000 || vero > 20 && d > 200), s.along, s.limit, autostrada(r, s.along)) }
        if (acc < 60 || primaQuando == 0L) { primaLat = lat; primaLon = lon }; primaQuando = t }
    /** Vista in prospettiva, da dietro o da strada; falsa se si guarda dall'alto. */
    val tre get() = memoria.vista != "alto" && memoria.vista != "nord"
    var proposta by mutableStateOf<Proposta?>(null); private set
    var prova by mutableStateOf(false); private set
    var mappaPronta by mutableStateOf(false)
    var online by mutableStateOf(true); private set
    var velox by mutableStateOf<List<DoubleArray>>(emptyList()); private set
    var mobili by mutableStateOf<List<Segnale>>(emptyList()); private set
    var allerta by mutableStateOf<Allerta?>(null); private set
    var area by mutableStateOf<Area?>(null); private set
    /** Autovelox mobile appena superato: si chiede se c'è ancora. */
    var ancora by mutableStateOf<Segnale?>(null)
    /** Aumenta quando percorso o segnalini vanno ridisegnati. */
    var giro by mutableIntStateOf(0); private set

    val modo get() = memoria.modo
    /** Passa ad auto, moto o a piedi: cambiano il disegno sulla mappa e le strade ammesse, anche a viaggio iniziato. */
    fun cambiaMezzo(x: String) {
        if (x == modo) return; memoria.modo = x; parco.mezzoCambiato(); val p = posizione
        if (guida != null) { strategia = null; if (!prova && p != null) rifai(p.lat, p.lon, p.dir, null) } else if (meta != null) ricalcola()
        giro++
    }
    /** La strada già percorsa in questo viaggio. */
    val fatta = it.navigatore.core.Fatta()
    /** Destinazione da raggiungere a piedi, quando l'auto si è dovuta fermare prima. */
    var aPiedi by mutableStateOf<Luogo?>(null)
    val veicolo: Veicolo get() = when (modo) { "moto" -> MOTO; "piedi" -> PIEDI; else -> if (memoria.auto == "mio" && modelloMio().exists()) MIO else AUTO.find { it.id == memoria.auto } ?: AUTO[0] }
    fun modelloMio() = File(getApplication<Application>().filesDir, "mio.glb")
    fun foto() = File(getApplication<Application>().filesDir, "foto.jpg")

    // --- aspetto ---
    private var minuto by mutableIntStateOf(0)
    val notte: Boolean get() { minuto; val p = posizione; return Stile.notte(memoria, p?.lat ?: 42.3, p?.lon ?: 12.5) }
    val stile: String get() = stileDi(notte)
    /** Lo schermo dell'auto passa da giorno a notte per conto suo. */
    fun stileDi(notte: Boolean): String = Stile.nome(if (leggera && memoria.stile in setOf("satellite", "rilievo")) "giorno" else memoria.stile, notte)

    // --- aggiornamenti, mappe e account ---
    val diario = Diario(app)
    val aggiornamenti = Aggiornamenti(app)
    val conto = Conto(app)
    /** Carica e risparmio energetico del telefono, riletti ogni mezzo minuto. */
    private var scarica by mutableStateOf(false)
    val risparmia: Boolean get() = memoria.batteria == "sempre" || memoria.batteria == "auto" && scarica
    fun leggiBatteria() { val c = getApplication<Application>(); try { val i = c.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)); val l = (i?.getIntExtra("level", 100) ?: 100) * 100 / (i?.getIntExtra("scale", 100) ?: 100).coerceAtLeast(1)
        scarica = (i?.getIntExtra("plugged", 0) ?: 0) == 0 && l <= 25 || c.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode } catch (e: Exception) { scarica = false } }
    val amici = Amici(app) { aggiornamenti.sito }
    val iscritti = Iscritti(app, amici).also { x -> ricerca.iscritti = x::cerca }
    /** Chiede al sito i luoghi degli iscritti nel riquadro che si guarda. */
    fun portaIscritti(sud: Double, ovest: Double, nord: Double, est: Double) { if (!online) return; viewModelScope.launch(Dispatchers.IO) { try { iscritti.porta(sud, ovest, nord, est) } catch (e: Exception) { /* restano quelli salvati */ } } }
    /** Un'azione sui luoghi condivisi: [fine] parte solo se è riuscita. */
    fun condividi(fatto: String, azione: () -> Unit, fine: () -> Unit) { if (occupato) return; viewModelScope.launch { occupato = true; try { withContext(Dispatchers.IO) { azione() }; avviso = fatto; fine() } catch (e: CancellationException) { throw e } catch (e: Exception) { avviso = e.message ?: "Non riuscito: riprova" } finally { occupato = false } } }
    val raccolte = Raccolte(app) { aggiornamenti.sito }
    /** Veicoli, consumi e spese. */
    val parco = Parco(app, this)
    val pericoli = Pericoli(this)
    /** I punti di interesse sulla mappa. */
    val punti = PuntiMappa(app, this)
    fun suSchermo(f: () -> Unit) { viewModelScope.launch(Dispatchers.Main) { f() } }
    val abitudini = Abitudini(app, memoria, amici)
    val storico = Storico(app, memoria, diario, amici, ricerca)
    /** Un viaggio passato da guardare sulla mappa. */
    var visto by mutableStateOf<Fatto?>(null)
    // foto e classifica sono facoltative: partono spente e si scelgono una per una
    var voglioFoto by mutableStateOf(false); var voglioGara by mutableIntStateOf(0)
    fun scelteFatte(accordo: Boolean = true): List<Pair<String, Any>> = (if (accordo) listOf<Pair<String, Any>>("accordo" to 1) else emptyList()) + listOf("foto" to if (voglioFoto) 1 else 0, "gara" to voglioGara, "scelte" to 1)
    /** Lenta. Un testo con quello che c'è su questo telefono e, per chi è iscritto, sul sito. */
    fun mieiDati(): String { val d = org.json.JSONObject().put("app", "partiora-dati").put("v", 1).put("versione", BuildConfig.VERSION_NAME).put("salvato", java.time.Instant.now().toString())
        d.put("luoghi", Voce.scrivi(memoria.luoghi.filter { !it.x })); d.put("veicoli", parco.perFile()); d.put("copia", org.json.JSONObject(Json.write(copiaQui().second)))
        if (amici.iscritto) d.put("sito", amici.chiedi("miei_dati")); return d.toString(1) }
    /** Riprende luoghi, viaggi e statistiche da un file salvato con «Scarica i miei dati», per esempio da un altro telefono. Quello che c'è già non si tocca. */
    fun riprendiDati(u: android.net.Uri) { if (occupato) return; viewModelScope.launch { occupato = true
        avviso = try { withContext(Dispatchers.IO) { leggiDati(getApplication<Application>().contentResolver.openInputStream(u)!!.use { i -> val b = java.io.ByteArrayOutputStream(); val z = ByteArray(1 shl 16); while (true) { val n = i.read(z); if (n < 0) break; b.write(z, 0, n); if (b.size() > 60_000_000) throw java.io.IOException("Il file è troppo grande.") }; b.toString("UTF-8") }) } } catch (e: java.io.IOException) { e.message ?: "Non riesco a leggere il file" } catch (e: Exception) { "Non riesco a leggere il file" }
        occupato = false; giro++; copiaPresto() } }
    /** Lenta. Restituisce la frase da mostrare. */
    fun leggiDati(testo: String): String { val tutto = try { org.json.JSONObject(testo) } catch (e: Exception) { throw java.io.IOException("Questo file non si legge.") }; if (tutto.optString("app") == "partiora-dati") return leggiTutto(tutto)
        val q = try { org.json.JSONObject(testo).getJSONObject("telefono") } catch (e: Exception) { throw java.io.IOException("Non è un file completo di PartiOra: salvalo con «Scarica i miei dati».") }
        // un luogo che c'è già, anche solo da togliere, vince su quello del file
        val a = q.optJSONArray("luoghi"); val l = if (a == null) emptyList() else (0 until minOf(a.length(), 3000)).mapNotNull { i -> val x = a.optJSONObject(i) ?: return@mapNotNull null; val la = x.optDouble("lat"); val lo = x.optDouble("lon"); val t = x.optString("tipo"); if (la.isNaN() || lo.isNaN() || Math.abs(la) > 90 || Math.abs(lo) > 180 || t !in setOf("casa", "lavoro", "preferito", "recente")) null else Voce(x.optString("nome").take(200), x.optString("indirizzo").take(300), la, lo, t, 1) }
        val prima = memoria.luoghi.count { !it.x }; if (l.isNotEmpty()) memoria.luoghi = memoria.luoghi + l; val luoghi = (memoria.luoghi.count { !it.x } - prima).coerceAtLeast(0)
        val v = q.optJSONObject("storico")?.optJSONArray("viaggi"); val viaggi = if (v == null) 0 else storico.riprendi((0 until v.length()).mapNotNull { v.optJSONObject(it) })
        val statistiche = q.optJSONObject("diario")?.let { diario.riprendi(it) } ?: false
        val p = listOfNotNull(if (luoghi > 0) "$luoghi ${if (luoghi == 1) "luogo" else "luoghi"}" else null, if (viaggi > 0) "$viaggi ${if (viaggi == 1) "viaggio" else "viaggi"}" else null, if (statistiche) "le statistiche" else null)
        android.util.Log.i("navigatore", "ripresi: $luoghi luoghi, $viaggi viaggi, statistiche $statistiche"); return if (p.isEmpty()) "Nel file non c'è niente di nuovo: hai già tutto" else "Ripresi: " + p.joinToString(", ")
    }
    /** Il file della 2.10, uguale a quello della pagina web: luoghi, veicoli con spese e manutenzioni, viaggi e statistiche. */
    private fun leggiTutto(j: org.json.JSONObject): String {
        val quanti = { listOf(memoria.luoghi.count { !it.x }, storico.viaggi.size, Math.round(diario.somme(false).metri / 1000).toInt()) }; val prima = quanti()
        val l = Voce.elenco(j.optJSONArray("luoghi")).take(3000).filter { !it.x && Math.abs(it.a) <= 90 && Math.abs(it.o) <= 180 && it.t in setOf("casa", "lavoro", "preferito", "recente") }.map { it.copy(n = it.n.take(200), d = it.d.take(300), m = 1) }; if (l.isNotEmpty()) memoria.luoghi = memoria.luoghi + l
        val righe = j.optJSONObject("veicoli")?.let { parco.daFile(it) } ?: 0; val f = Json.obj(Json.parse((j.optJSONObject("copia") ?: org.json.JSONObject()).toString()))
        for (k in 1..4) { val (giro, q) = copiaQui(); if (!memoria.attiva("copia-drive")) { q["tolti"] = null; q["vuoto"] = 0.0 } // con la copia accesa quello che si è cancellato resta cancellato ovunque
            val dal = Json.num(q["azzerato"], 0.0); val diari = Json.obj(f["diari"]).mapValues { e -> Json.obj(e.value).toMutableMap().also { it["dal"] = maxOf(Json.num(it["dal"], 0.0), dal) } }
            val c = Copia.unisci(q, mapOf("viaggi" to f["viaggi"], "diari" to diari)); if (storico.daCopia(c, giro)) { diario.daCopia(c); break } }
        val d = quanti().mapIndexed { i, x -> x - prima[i] }; val uno = { n: Int, a: String, b: String -> if (n <= 0) null else if (n == 1) "1 $a" else "$n $b" }
        val p = listOfNotNull(uno(d[0], "luogo", "luoghi"), uno(righe, "riga di spese e manutenzioni", "righe di spese e manutenzioni"), uno(d[1], "viaggio", "viaggi"), uno(d[2], "km di strada", "km di strada"))
        android.util.Log.i("navigatore", "ripresi: ${d[0]} luoghi, $righe spese, ${d[1]} viaggi, ${d[2]} km"); return if (p.isEmpty()) "Nel file non c'è niente di nuovo: hai già tutto" else "Ripresi: " + p.joinToString(", ") }
    fun salvaDati(u: android.net.Uri) { if (occupato) return; viewModelScope.launch { occupato = true
        avviso = try { withContext(Dispatchers.IO) { val t = mieiDati(); getApplication<Application>().contentResolver.openOutputStream(u)!!.use { it.write(t.toByteArray()) } }; "File salvato: contiene anche i tuoi luoghi, conservalo con cura" } catch (e: Exception) { e.message ?: "Non riesco a salvare il file" }
        occupato = false } }
    /** Dopo il permesso di Google: utenza sul sito, amici e preferiti. Se qui ci sono i dati di un altro account prima si chiede che cosa farne. */
    fun entrato(accordo: Boolean = false) { viewModelScope.launch { occupato = true; val chi = withContext(Dispatchers.IO) { try { conto.profilo() } catch (e: Exception) { null } }; occupato = false
        val email = chi?.optString("email") ?: ""; val di = memoria.datiDi
        if (di.isNotEmpty() && di != email && ciSonoDati()) { if (email.isEmpty()) { conto.esci(); avviso = "Non riesco a leggere il tuo account Google: riprova" } else altroAccount = accordo } else entraDavvero(accordo) } }
    private suspend fun entraDavvero(accordo: Boolean) { occupato = true; val si = if (accordo) scelteFatte() else emptyList()
        val e = withContext(Dispatchers.IO) { try { leggiProfilo(); amici.entra(conto.gettone, si); amici.aggiorna(); inviaKm(); "" } catch (e: Exception) { e.message ?: "Accesso non riuscito" } }
        occupato = false; giro++; avviso = e.ifEmpty { "Accesso eseguito" }; sincronizza(true) }
    /** Il sito dice se l'accesso di prova è spento: in quel caso non si propone. */
    var provaAccesa by mutableStateOf(true); private set
    /** Accesso per chi controlla l'app: niente Google e niente Drive, solo persone e viaggi inventati. */
    fun entraProva(utente: String, password: String, fatto: (String) -> Unit) { if (occupato) return; viewModelScope.launch { occupato = true
        val e = withContext(Dispatchers.IO) { try { amici.entraProva(utente.trim(), password.trim()); fotoProfilo().delete(); "" } catch (e: Exception) { e.message ?: "Accesso non riuscito" } }
        if (e.isEmpty()) { conto.esci(); memoria.conto = DI_PROVA; memoria.profilo = DI_PROVA; suDrive = emptyMap(); suDriveAlle = 0; mandati = "" }
        occupato = false; giro++; if (e.isEmpty()) { avviso = "Accesso di prova eseguito"; aggiornaAmici(); apri = "amici" }; fatto(e) } }
    /** L'accesso di prova è stato spento dal sito: il telefono torna come prima di entrare. */
    fun provaFinita() { if (memoria.conto == DI_PROVA && !amici.iscritto) { memoria.conto = ""; memoria.profilo = ""; giro++ } }
    fun fotoProfilo() = File(getApplication<Application>().filesDir, "profilo.jpg")
    private suspend fun leggiProfilo() { val j = try { conto.profilo() } catch (e: Exception) { return }
        val u = j.optString("picture"); if (u.startsWith("https://")) try { fotoProfilo().writeBytes(conto.foto(u.replace(Regex("=s\\d+-c$"), "=s240-c"))) } catch (e: Exception) { /* resta l'iniziale */ }
        withContext(Dispatchers.Main) { memoria.conto = j.optString("email").ifEmpty { "Account Google" }; if ('@' in memoria.conto) memoria.datiDi = memoria.conto; memoria.profilo = j.optString("name"); giro++ } }
    // --- uscire dall'account: quello che c'è su questo telefono si toglie o si lascia, lo sceglie la persona. Da Drive non si cancella niente ---
    /** A che punto è l'uscita: vuoto, «scelta», «controllo», «soloqui» se qualcosa non è su Drive, «nodrive» se Drive non risponde. */
    var uscita by mutableStateOf(""); private set
    var uscitaPerche = ""; private set
    private var uscendo: Job? = null
    /** Qui ci sono i dati di un altro account Google e si sta entrando con uno nuovo; dentro c'è se ha accettato le condizioni. */
    var altroAccount by mutableStateOf<Boolean?>(null); private set
    fun ciSonoDati() = memoria.luoghi.any { !it.x } || storico.viaggi.isNotEmpty() || diario.somme(false).metri > 0 || parco.quanti().any { it > 0 }
    fun quanteCose(): String { val v = storico.viaggi.size; val a = parco.quanti()[0]; val metri = diario.somme(false).metri
        val c = listOfNotNull(if (v == 1) "un viaggio" else if (v > 1) "$v viaggi" else null, if (metri > 0) "${km(metri)} di statistiche" else null, if (a == 1) "un veicolo con le sue spese" else if (a > 1) "$a veicoli con le loro spese" else null, if (memoria.luoghi.any { !it.x }) "preferiti e destinazioni" else null)
        return if (c.size > 1) c.dropLast(1).joinToString(", ") + " e " + c.last() else c.firstOrNull() ?: "dati" }
    fun chiediUscita() { if (guida != null) avviso = "Ferma la guida, poi esci" else if (!ciSonoDati()) esci() else uscita = "scelta" }
    fun chiudiUscita() { uscendo?.cancel(); uscita = "" }
    fun uscitaFerma(come: String, perche: String) { uscitaPerche = perche; uscita = come }
    /** Prima di togliere i dati da qui controlla che siano nel Drive della persona; [salva] accende anche la copia di viaggi e statistiche. */
    fun togliEdEsci(salva: Boolean = false) { if (uscendo?.isActive == true) return; uscita = "controllo"; uscendo = viewModelScope.launch {
        try { if (salva) { memoria.imposta("chiesto-copia", true); memoria.imposta("copia-drive", true) }
            storico.chiudi()?.let { t -> val costo = parco.chiudiViaggio(t.inizio); withContext(Dispatchers.IO) { storico.aggiungi(t, null, costo) } }; tuttoSuDrive()
            if (!memoria.attiva("copia-drive") && (storico.viaggi.isNotEmpty() || diario.somme(false).metri > 0)) uscitaFerma("soloqui", "Viaggi e statistiche non sono nel tuo Google Drive. Preferiti, veicoli e spese invece ci sono.") else esci(true)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.i("navigatore", "uscita: ${e.message}"); uscitaFerma("nodrive", "Non riesco a controllare che i dati siano nel tuo Google Drive. " + (e.message?.takeIf { t -> listOf("Hai ", "Google ", "Per ").any(t::startsWith) } ?: "Forse manca internet.")) } } }
    /** Torna solo se tutto quello che c'è qui è appena stato scritto nel Drive dello stesso account; altrimenti dà errore. */
    private suspend fun tuttoSuDrive() { val chi = conto.gettone
        val email = withContext(Dispatchers.IO) { conto.profilo().optString("email") }; if (email != memoria.conto && '@' in memoria.conto) { conto.esci(); throw java.io.IOException("Hai scelto un altro account Google.") }
        invio?.cancel(); invioVeicoli?.cancel(); invioCopia?.cancel()
        val l = withContext(Dispatchers.IO) { conto.sincronizza(memoria.luoghi) }; if (conto.gettone != chi) throw java.io.IOException("Accesso cambiato."); memoria.luoghi = memoria.luoghi + l; segnaDrive("luoghi", quantiLuoghi(l))
        mandaVeicoli(); copiaViaggi() }
    /** Esce; con [togli] questo telefono torna come nuovo, ma le mappe offline e le impostazioni restano. */
    fun esci(togli: Boolean = false, dillo: Boolean = true) { uscita = ""; viewModelScope.launch { occupato = true; try {
        smettiDiMostrare(); if (togli) withContext(Dispatchers.IO) { inviaKm() }; conto.esci(); if (togli) togliDati()
        suDrive = emptyMap(); suDriveAlle = 0; altrove.edit().remove("suDrive").remove("suDriveAlle").apply(); memoria.conto = ""; memoria.profilo = ""; withContext(Dispatchers.IO) { fotoProfilo().delete(); try { amici.chiedi("esci") } catch (e: Exception) { /* si esce comunque */ } }; amici.svuota()
        if (dillo) avviso = if (togli) "Uscito: qui non restano i tuoi dati" else "Uscito: i dati restano su questo telefono" } finally { occupato = false; giro++ } } }
    /** Solo da questo telefono: niente di quello che succede qui arriva a Drive o al sito. */
    private suspend fun togliDati() { invio?.cancel(); invioVeicoli?.cancel(); invioCopia?.cancel()
        // una copia già cominciata finisce prima, così non rimette niente
        blocco.withLock { withContext(Dispatchers.IO) { storico.dimentica(); diario.dimentica(); abitudini.dimentica() }; parco.dimentica(); altrove.edit().clear().apply() }
        memoria.luoghi = emptyList(); memoria.sosta = null; memoria.riprendi = ""; memoria.datiDi = ""; daRiprendere = null; visto = null; mandati = ""; suDrive = emptyMap(); suDriveAlle = 0
        for (x in listOf("copia-drive", "chiesto-copia", "chiesto-accordo")) memoria.imposta(x, false)
        android.util.Log.i("navigatore", "tolti da qui: restano ${quantiLuoghi()} ${storico.viaggi.size} ${parco.quanti()} ${diario.somme(false).metri}") }
    /** La risposta su «Dati di un altro account»: null rinuncia a entrare, vero toglie i dati da qui, falso li aggiunge a questo account. */
    fun rispostaAltro(togli: Boolean?) { val a = altroAccount ?: return; altroAccount = null; if (togli == null) { conto.esci(); return }
        viewModelScope.launch { if (togli) togliDati() else withContext(Dispatchers.IO) { storico.soloQui() }; entraDavvero(a) } }
    /** Esegue un'azione sulle amicizie e rilegge l'elenco. */
    fun amicizia(azione: String, msg: String, vararg d: Pair<String, Any>) { viewModelScope.launch { occupato = true
        try { withContext(Dispatchers.IO) { amici.chiedi(azione, *d); if (azione == "cancella") withContext(Dispatchers.Main) { esci(false, false) } else amici.aggiorna(); if (d.any { it.first == "gara" }) { mandati = ""; inviaKm() } }; if (msg.isNotEmpty()) avviso = msg } catch (e: CancellationException) { throw e } catch (e: Exception) { avviso = e.message ?: "Operazione non riuscita" } finally { occupato = false; giro++ } } }
    /** Le sole posizioni degli amici in viaggio, da chiedere spesso; l'elenco intero solo se è cambiato qualcosa. */
    suspend fun seguiAmici() { if (!amici.iscritto || !online) return; try { if (withContext(Dispatchers.IO) { amici.segui() }) aggiornaAmici() } catch (e: CancellationException) { throw e } catch (e: Exception) { /* si riprova al prossimo giro */ } }
    suspend fun aggiornaAmici() { if (!amici.iscritto || !online) return; try { withContext(Dispatchers.IO) { amici.aggiorna() }; giro++ } catch (e: CancellationException) { throw e } catch (e: Exception) { /* si riprova al prossimo giro */ } }
    /** Alla classifica arrivano solo i totali, mai i luoghi. */
    @Volatile private var mandati = ""
    fun inviaKm() { if (!amici.iscritto || amici.diProva || !amici.gara) return; val m = diario.somme(true, true); val t = diario.somme(false, true); val q = diario.comuni(true); val f = "${diario.meseOra()} ${m.metri} ${t.metri} ${q.size} ${amici.codice}"; if (f == mandati) return; try { amici.chiedi("km", "disp" to diario.dispositivo, "mese" to diario.meseOra(), "m_mese" to m.metri, "m_tot" to t.metri, "citta" to q.count { it.citta }, "paesi" to q.count { !it.citta }); mandati = f } catch (e: Exception) { /* si riprova alla prossima apertura */ } }

    // --- traffico: stato leggibile ---
    /** Quando è arrivato l'ultimo calcolo con il traffico, oppure zero. */
    var oraTraffico by mutableLongStateOf(0L); private set
    /** Chiede la velocità misurata adesso sulla strada più vicina. Restituisce se funziona e una frase da mostrare. */
    suspend fun provaTraffico(): Pair<Boolean, String> {
        controllaRete(); if (online && memoria.tomtom.isEmpty()) leggiBase(); val k = memoria.traffico
        if (k.isEmpty()) return false to if (memoria.attiva("traffico")) "Il sito non risponde: riprovo da solo fra poco." else "Spento."
        if (!online) return false to "Senza rete il traffico non si aggiorna."
        val p = posizione; val la = p?.lat ?: 41.8902; val lo = p?.lon ?: 12.4823; val ora = android.text.format.DateFormat.getTimeFormat(getApplication()).format(java.util.Date())
        val u = String.format(java.util.Locale.ROOT, "point=%.5f,%.5f&unit=KMPH", la, lo); val via = "/traffic/services/4/flowSegmentData/relative0/12/json"
        return withContext(Dispatchers.IO) { try {
            val f = org.json.JSONObject(if (k == TomTomRouter.SITO) TomTomRouter.sito(via, u, null, 10_000) else it.navigatore.core.Http.get("https://api.tomtom.com$via?key=${Uri.encode(k)}&$u", 10_000)).getJSONObject("flowSegmentData")
            true to "Funziona. ${if (p != null) "Sulla strada più vicina a te" else "In centro a Roma"} ora si va a ${f.getInt("currentSpeed")} km/h, con strada libera a ${f.getInt("freeFlowSpeed")}. Controllato alle $ora."
        } catch (e: CancellationException) { throw e } catch (e: java.io.IOException) { when (val c = Regex("^HTTP (\\d+)").find(e.message ?: "")?.groupValues?.get(1)) {
            "400" -> true to "Funziona, ma qui vicino non ci sono strade con dati sul traffico. Controllato alle $ora."
            "401", "403" -> false to "TomTom non accetta la chiave: va controllata sul sito."
            "429" -> false to "Troppe richieste in poco tempo: riprova fra un minuto. Se continua, quelle gratuite di oggi sono finite e il traffico torna domani."
            null -> false to "TomTom non è raggiungibile. Riprova fra poco."
            else -> false to "TomTom non risponde ($c). Riprova fra poco."
        } } catch (e: Exception) { false to "TomTom non è raggiungibile. Riprova fra poco." } }
    }

    // --- simulazione ---
    /** Partenza scelta a mano; se manca si parte da dove ci si trova. */
    var partenza by mutableStateOf<Luogo?>(null)
    var rapidita by mutableIntStateOf(1)
    fun simula(da: Luogo?, a: Luogo) { partenza = da; vaiA(a) }

    private var spedizione: Job? = null; private var rinnova = false
    private fun mostraViaggio(s: NavEngine.State, v: Double) {
        if (prova || !amici.iscritto || !amici.accordo || !memoria.attiva("condividi-sempre") || !online || spedizione?.isActive == true || amici.mostrato && !rinnova && !amici.daInviare()) return
        val g = guida ?: return; val a = meta ?: return; val nuovo = !amici.mostrato || rinnova; val primo = !amici.mostrato; rinnova = false
        spedizione = viewModelScope.launch { try { withContext(Dispatchers.IO) { amici.invia(if (nuovo) g.route else null, a, modo, s.lat, s.lon, s.bearing, s.remainingSeconds, s.remainingMeters, v) } } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("navigatore", "viaggio non condiviso", e) } }
    }
    /** Chi vede i viaggi conclusi: 0 solo questo telefono, 1 tutti i miei dispositivi, 2 anche gli amici. */
    fun scegliStorico(x: Int) { viewModelScope.launch { occupato = true; try { withContext(Dispatchers.IO) { amici.scegliStorico(x); if (x == 0) storico.soloQui() else storico.sincronizza() }; avviso = listOf("I viaggi restano solo su questo telefono", "Ritrovi i viaggi su tutti i tuoi dispositivi", "Gli amici possono vedere i tuoi viaggi passati")[x] } catch (e: CancellationException) { throw e } catch (e: Exception) { avviso = e.message ?: "Scelta non salvata" } finally { occupato = false } } }
    /** Mostra o nasconde la mia foto agli iscritti. */
    fun miaFoto(si: Boolean) { viewModelScope.launch { occupato = true; try { val manca = withContext(Dispatchers.IO) { if (si && conto.attivo) amici.entra(conto.gettone); val r = amici.chiedi("preferenze", "foto" to if (si) 1 else 0); amici.aggiorna(); r.optBoolean("serve") }; if (manca) avviso = "Per la foto esci dal profilo e rientra con Google" } catch (e: CancellationException) { throw e } catch (e: Exception) { avviso = e.message ?: "Scelta non salvata" } finally { occupato = false } } }
    fun togliViaggio(f: Fatto) { storico.togli(f); copiaPresto(); if (visto?.id == f.id) visto = null; viewModelScope.launch(Dispatchers.IO) { try { storico.sincronizza() } catch (e: Exception) { /* più tardi */ } } }
    fun smettiDiMostrare() { if (amici.mostrato) { val prima = spedizione; viewModelScope.launch(Dispatchers.IO) { prima?.join(); try { amici.fine() } catch (e: Exception) { /* scade da solo dopo 15 minuti */ } } } }
    var occupato by mutableStateOf(false); private set
    private fun puo() = memoria.rete == "sempre" || memoria.rete == "wifi" && aggiornamenti.wifi()
    /** Impostazioni comuni, uguali per tutti: la chiave del traffico arriva da qui. */
    private suspend fun leggiBase() = withContext(Dispatchers.IO) { try { TomTomRouter.casa = aggiornamenti.sito + "api.php"
        // il traffico lo chiede il sito con la sua chiave, che qui non arriva; un sito di prima la mandava ancora
        val b = amici.chiedi("base", "tt" to 1); val k = if (b.has("traffico")) (if (b.optBoolean("traffico")) TomTomRouter.SITO else "") else b.optString("tomtom"); val n = b.optString("autore"); withContext(Dispatchers.Main) { provaAccesa = b.optBoolean("prova", true) }; if (n.isNotEmpty() && n != memoria.autore) withContext(Dispatchers.Main) { memoria.autore = n }; if (k != memoria.chiaveSito) withContext(Dispatchers.Main) { memoria.chiaveSito = k } } catch (e: CancellationException) { throw e } catch (e: Exception) { /* servizio facoltativo */ } }
    private var controllo: Job? = null
    /** All'apertura: aggiorna da solo app e mappe, secondo la rete scelta. */
    fun manutenzione(subito: Boolean = false) {
        aggiornamenti.rileggi()
        controllaRete(); if (!online || guida != null) return
        // chi tocca «Cerca aggiornamenti» ha la risposta subito, anche se i controlli d'apertura stanno ancora lavorando
        if (subito) viewModelScope.launch(Dispatchers.IO) { aggiornamenti.controlla(puo(), true) }
        if (controllo?.isActive == true) return
        controllo = viewModelScope.launch(Dispatchers.IO) {
            // la prima volta i prezzi dei benzinai e gli autovelox servono subito
            if (!subito) delay(if (raccolte.benzinai.isEmpty()) 1500 else 6000)
            leggiBase(); if (memoria.rete != "mai") { raccolte.aggiorna(); divieti(); DalSito.aggiorna(getApplication(), aggiornamenti.sito) }
            if (memoria.tomtom.isEmpty()) { delay(20_000); leggiBase() }
            inviaKm()
            try { abitudini.scambia(); posizione?.let { p -> abitudini.zona(listOf(p.lat to p.lon)) } } catch (e: Exception) { /* il sito non risponde: si riprova alla prossima apertura */ }
            // le attività intorno a sé, e quelle delle regioni salvate, si trovano anche senza rete
            if (memoria.rete != "mai") try { posizione?.let { ricerca.attivita.porta("", it.lat, it.lon, true) }; if (puo()) { ricerca.attivita.conserva(zone.salvate(), true); punti.conserva(zone.salvate(), true) } } catch (e: CancellationException) { throw e } catch (e: Exception) { /* si riprova alla prossima apertura */ }
            try { storico.sincronizza() } catch (e: Exception) { /* si riprova alla prossima apertura */ }
            if (memoria.rete != "mai" && zone.daControllare()) { zone.aggiornaCatalogo(); withContext(Dispatchers.Main) { zone.automatico(memoria.rete == "sempre", if (memoria.attiva("autozona")) posizione?.let { it.lat to it.lon } else null) } }
            if (memoria.rete != "mai" && !subito && aggiornamenti.daControllare()) aggiornamenti.controlla(puo())
        }
    }
    private var invio: Job? = null; private var invioVeicoli: Job? = null
    /** Veicoli e spese cambiati: dopo un attimo vanno sul Drive di chi è entrato con Google. */
    fun veicoliCambiati() { if (conto.attivo) { invioVeicoli?.cancel(); invioVeicoli = viewModelScope.launch { delay(2500); sincronizzaVeicoli() } } }
    private suspend fun sincronizzaVeicoli() { try { mandaVeicoli() } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.i("navigatore", "veicoli su Drive: ${e.message}") } }
    private suspend fun mandaVeicoli() { val chi = conto.gettone; val g = withContext(Dispatchers.IO) { var tutto: Riga? = null; conto.veicoli { x -> val g = parco.fondi(x?.let { Json.obj(Json.parse(it.toString())) }); tutto = g; org.json.JSONObject(Json.write(g)) }; tutto }
        if (g != null && conto.gettone == chi) { parco.metti(g); segnaDrive("auto", parco.quanti(g)) } }
    // --- viaggi e statistiche nel Google Drive di chi lo ha scelto: si unisce quello che c'è qui con quello degli altri dispositivi ---
    private val blocco = kotlinx.coroutines.sync.Mutex(); private var invioCopia: Job? = null; private val altrove by lazy { getApplication<Application>().getSharedPreferences("copia", android.content.Context.MODE_PRIVATE) }
    private fun copiaQui(): Pair<Int, Riga> { val (giro, v) = storico.perCopia(); val mio = diario.dispositivo; val l = zone.scaricate(); if (l.joinToString(",") != altrove.getString("mie", "")) altrove.edit().putString("mie", l.joinToString(",")).putLong("quando", System.currentTimeMillis()).apply()
        val z = Json.obj(Json.parse(altrove.getString("altre", "{}"))); z[mio] = mapOf("t" to altrove.getLong("quando", 1), "che" to "app", "l" to l); return giro to (HashMap<String, Any?>(v) + diario.perCopia() + mapOf("zone" to z)).toMutableMap() }
    /** Lenta. Vera se è andata. */
    private suspend fun copiaViaggi() { if (!memoria.attiva("copia-drive") || !conto.attivo) return; blocco.withLock { withContext(Dispatchers.IO) { val chi = conto.gettone
        var su: Riga? = null; conto.viaggi { x -> val la = x?.let { Json.obj(Json.parse(it.toString())) }; val c = Copia.unisci(copiaQui().second, la); su = c; if (la != null && Json.write(Copia.unisci(la, null)) == Json.write(c)) null else org.json.JSONObject(Json.write(c)) }
        if (conto.gettone != chi) return@withContext // nel frattempo si è usciti: qui non si rimette niente
        su?.let { x -> segnaDrive("viaggi", listOf(Json.arr(x["viaggi"]).size, Json.obj(x["diari"]).values.sumOf { d -> Json.obj(Json.obj(d)["mesi"]).values.sumOf { Json.num(Json.obj(it)["m"], 0.0) } }.toInt())) }
        for (k in 1..4) { val (giro, qui) = copiaQui(); val c = Copia.unisci(qui, su); if (!storico.daCopia(c, giro)) continue; diario.daCopia(c); altrove.edit().putString("altre", Json.write(Json.obj(c["zone"]).filterKeys { it != diario.dispositivo })).apply(); break }
        android.util.Log.i("navigatore", "copia su Drive: ${storico.viaggi.size} viaggi, ${Json.obj(su?.get("diari")).size} dispositivi") } } }
    /** Dopo un attimo, da solo. Se l'accesso è scaduto si farà alla prossima apertura. */
    fun copiaPresto() { if (memoria.attiva("copia-drive") && conto.attivo) { invioCopia?.cancel(); invioCopia = viewModelScope.launch { delay(4000); try { copiaViaggi() } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.i("navigatore", "viaggi su Drive: ${e.message}") } } } }
    /** Che cosa c'è su Drive, contato su quello che si è appena letto o scritto lì: luoghi, auto, viaggi. La persona lo confronta con quello che ha qui. */
    var suDrive by mutableStateOf<Map<String, List<Int>>>(emptyMap()); private set
    var suDriveAlle = 0L; private set
    private fun leggiDrive() { val j = Json.obj(Json.parse(altrove.getString("suDrive", "{}"))); suDriveAlle = altrove.getLong("suDriveAlle", 0); suDrive = j.mapValues { e -> Json.arr(e.value).map { Json.num(it, 0.0).toInt() } } }
    private fun segnaDrive(che: String, l: List<Int>?) { if (l != null) suDriveAlle = System.currentTimeMillis(); suDrive = if (l == null) suDrive - che else suDrive + (che to l); altrove.edit().putString("suDrive", Json.write(suDrive)).putLong("suDriveAlle", suDriveAlle).apply() }
    fun quantiLuoghi(l: List<Voce> = memoria.luoghi): List<Int> { val v = l.filter { !it.x }; val r = v.count { it.t == "recente" }; return listOf(v.size - r, r) }
    fun scegliCopia(si: Boolean) { if (!si) segnaDrive("viaggi", null); memoria.imposta("chiesto-copia", true); memoria.imposta("copia-drive", si); giro++; if (si) viewModelScope.launch { occupato = true; avviso = try { if (conto.attivo) { copiaViaggi(); "Viaggi e statistiche sincronizzati" } else "Fatto: tocca Sincronizza ora per cominciare" } catch (e: CancellationException) { throw e } catch (e: Exception) { e.message ?: "Sincronizzazione non riuscita" } finally { occupato = false } } else avviso = "Da ora restano solo su questo telefono" }
    fun togliCopia() { viewModelScope.launch { occupato = true; avviso = try { withContext(Dispatchers.IO) { conto.togliViaggi() }; "Copia di viaggi e statistiche cancellata da Drive" } catch (e: CancellationException) { throw e } catch (e: Exception) { e.message ?: "Non riuscito: riprova" } finally { occupato = false } } }
    /** Le zone che si avevano su un altro dispositivo e non su questo. */
    fun zoneAltrove(): List<Zona> = if (!memoria.attiva("copia-drive")) emptyList() else Copia.mancanti(mapOf("zone" to Json.parse(altrove.getString("altre", "{}"))), diario.dispositivo, "app", zone.scaricate()).mapNotNull { k -> ZONE.find { it.id == k } }
    /** I prezzi scritti accanto ai distributori sono di un altro carburante. */
    fun mappaCambiata() { giro++ }
    /** Salva o toglie un luogo e, se si è entrati con Google, lo invia. */
    fun luoghiCambiati() { giro++; if (conto.attivo) { invio?.cancel(); invio = viewModelScope.launch { delay(2500); sincronizza(true, false) } } }
    fun sincronizza(zitto: Boolean = false, anche: Boolean = true) { viewModelScope.launch { occupato = true
        // se l'accesso al sito è scaduto si rientra da soli, con lo stesso account Google
        if (!amici.iscritto && memoria.conto.isNotEmpty()) try { withContext(Dispatchers.IO) { amici.entra(conto.gettone); amici.aggiorna() }; giro++ } catch (e: CancellationException) { throw e } catch (e: Exception) { /* si resta senza amici, il resto funziona */ }
        try { val chi = conto.gettone; val l = withContext(Dispatchers.IO) { if (memoria.conto.isEmpty() || memoria.profilo.isEmpty()) leggiProfilo(); conto.sincronizza(memoria.luoghi) }; if (conto.gettone != chi) return@launch; memoria.luoghi = memoria.luoghi + l; segnaDrive("luoghi", quantiLuoghi(l)); sincronizzaVeicoli(); if (anche) copiaViaggi(); if (!zitto) avviso = if (memoria.attiva("copia-drive")) "Preferiti, veicoli, viaggi e statistiche sincronizzati" else "Preferiti, destinazioni e veicoli sincronizzati" }
        catch (e: CancellationException) { throw e } catch (e: Exception) { if (!zitto) avviso = e.message ?: "Sincronizzazione non riuscita" } finally { occupato = false } } }
    suspend fun vicini(u: Utile): List<Luogo> {
        val p = posizione ?: throw java.io.IOException("Per cercare qui vicino serve la tua posizione."); controllaRete()
        if (u.id == "benzinai" && raccolte.benzinai.isNotEmpty()) return raccolte.benzinaiVicini(p.lat, p.lon, 15_000.0, 60).map { it.luogo() }
        if (u.id == "farmacie" && raccolte.farmacie.isNotEmpty()) return raccolte.farmacieVicine(p.lat, p.lon, 15_000.0, 60).map { it.luogo() }
        val casa = withContext(Dispatchers.IO) { ricerca.vicini(u, p.lat, p.lon) }
        var l = if (casa.isNotEmpty() || !online) casa else withContext(Dispatchers.IO) { try { ricerca.viciniOnline(u, p.lat, p.lon) } catch (e: java.io.IOException) { if (u.id in SOLO_ARCHIVIO) emptyList() else throw e } }
        if (u.id in SOLO_ARCHIVIO) { // nei paesi l'archivio delle attività ne conosce molti di più
            val a = withContext(Dispatchers.IO) { ricerca.attivita.attorno(p.lat, p.lon, 8000.0, online); ricerca.attivita.sullaMappa(p.lat, p.lon, 8000.0, setOf(u.id), 400) }
            l = (l + a.filter { x -> l.none { Geo.dist(it.lat, it.lon, x.lat, x.lon) < 40 } }.map { Luogo(it.nome, "", it.lat, it.lon) }).sortedBy { Geo.dist(p.lat, p.lon, it.lat, it.lon) }.take(25) }
        // prima i più vicini, ma chi è scelto dagli iscritti o da me vale come se fosse più vicino
        return l.map { it.copy(tipo = u.id) }.sortedBy { x -> Geo.dist(p.lat, p.lon, x.lat, x.lon) / (1 + 0.25 * minOf(abitudini.persone(x), 8) + 0.4 * minOf(maxOf(abitudini.mieVisite(x) - 1, 0), 3)) }
    }

    private var lavoro: Job? = null; private var finta: Job? = null; private var rivedi: Job? = null
    private var veloxLungo: List<Double> = emptyList(); private var veloxLimiti: List<Int> = emptyList(); private var veloxDetti = HashSet<Int>()
    private var mobiliLungo: List<Pair<Double, Segnale>> = emptyList(); private var mobiliDetti = HashSet<Int>(); private var mobiliChiesti = HashSet<Int>()
    private var areeLungo: List<Triple<Double, String, Benzinaio?>> = emptyList()
    private var ultimoRicalcolo = 0L; private var oltre = 0L
    private val lm = app.getSystemService(LocationManager::class.java)
    private val cm = app.getSystemService(ConnectivityManager::class.java)
    val voci = Voci(app, memoria)

    /** Segue la rete in tempo reale: senza segnale si passa da soli alle mappe salvate, e viceversa. */
    private val ascoltaRete = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(n: android.net.Network, k: NetworkCapabilities) = cambia(k.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && k.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
        override fun onLost(n: android.net.Network) = cambia(false)
        private fun cambia(si: Boolean) { viewModelScope.launch(Dispatchers.Main) { if (online == si) return@launch; online = si; decidiAspetto()
            avviso = if (si) "Rete tornata" else if (zone.mappe().isNotEmpty()) "Senza rete: uso le mappe salvate" else "Senza rete. Per navigare lo stesso scarica le mappe offline quando torna." } }
    }

    init {
        TomTomRouter.casa = aggiornamenti.sito + "api.php"
        viewModelScope.launch(Dispatchers.IO) {
            val d = File(app.filesDir, "brouter").apply { mkdirs() }
            for (n in app.assets.list("brouter") ?: emptyArray()) { val f = File(d, n); val b = Risorse.byte(app, "brouter/$n"); if (!f.exists() || !f.readBytes().contentEquals(b)) f.writeBytes(b) }
            val mb = (app.getSystemService(ActivityManager::class.java).largeMemoryClass / 2).coerceIn(96, 320)
            planner.offline = OfflineRouter(zone.cartella, d, mb); planner.ztl = ricerca; planner.strade = abitudini.strade
            launch { raccolte.apri(); divieti(); abitudini.apri() }; launch { leggiDrive(); storico.apri(); parco.apri(); storico.controlla()?.let { storico.aggiungi(it, null, parco.chiudiViaggio(it.inizio)) } }
            withContext(Dispatchers.Main) { zone.aggiorna(); cercaInterrotto() }
            apriZone()
        }
        controllaRete(); try { cm.registerDefaultNetworkCallback(ascoltaRete) } catch (e: Exception) { /* resta il controllo a richiesta */ }
        Periodico.programma(app)
        viewModelScope.launch { leggiBatteria(); while (isActive) { delay(30_000); minuto++; leggiBatteria(); if (ascolto) { regolaSensori(); if (!prova && SystemClock.elapsedRealtime() - sentito > 25_000) richiedi() }; if (!prova) storico.controlla()?.let { t -> val costo = parco.chiudiViaggio(t.inizio); launch(Dispatchers.IO) { storico.aggiungi(t, null, costo); copiaPresto(); try { storico.sincronizza() } catch (e: Exception) { /* alla prossima apertura */ } } } } }
    }

    fun controllaRete() { online = cm.getNetworkCapabilities(cm.activeNetwork)?.let { it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) } == true }

    fun apriZone() { viewModelScope.launch(Dispatchers.IO) { ricerca.apri(zone.indici()); planner.names = StreetNames(zone.mappe().mapNotNull { try { PmTiles(it) } catch (e: Exception) { null } }) } }

    fun stileMappa(nome: String = stile) = Stile.crea(getApplication(), nome, zone.mappe(), online, memoria.tomtom, memoria.attiva("traffico"), modo == "piedi", ricerca.attivita.pronto, risparmia || leggera)

    /** Le strade da non fare: quelle della mappa, quelle dette dagli iscritti e le mie. */
    private fun divieti() { planner.vietate = raccolte.vietate; val l = raccolte.chiuse + memoria.chiuse.map { it.second }; planner.segnalate = if (l.isEmpty()) null else it.navigatore.core.Vietate.di(l) }
    /** Nome della strada che verrebbe chiusa: quella davanti, oppure quella dopo la prossima svolta. */
    fun stradaDa(dopo: Boolean): String { val g = guida ?: return ""; val s = stato ?: return ""; val at = if (dopo) (s.next?.at ?: return "") + 1 else s.along; return g.route.maneuvers.lastOrNull { it.at <= at }?.streetLabel() ?: "" }
    /** Vero se la prossima svolta è abbastanza vicina da vedere la strada che segue. */
    val svoltaVicina: Boolean get() { val s = stato ?: return false; val n = s.next ?: return false; return n.type != it.navigatore.core.Maneuver.Type.ARRIVO && s.toNext < 150 }
    /** Qui non si passa: il tratto si evita da adesso in poi, e si cerca subito un'altra strada. */
    fun nonSiPassa(dopo: Boolean) {
        val g = guida ?: return; val s = stato ?: return; val r = g.route; val nome = stradaDa(dopo); val da = if (dopo) (s.next?.at ?: return) + 8 else s.along + 8
        // la chiusura non deve allargarsi alla strada dopo
        val limite = if (dopo) r.maneuvers.firstOrNull { it.at > da + 4 }?.at ?: r.meters else maxOf(da + 14, (s.next?.at ?: r.meters) - 4); val a = minOf(da + 40, limite, r.meters - 1)
        if (a - da < 6) { avviso = "Qui il tratto è troppo corto: riprova più avanti."; return }
        val p = StreetNames.pointAt(r, (da + a) / 2); val q = StreetNames.pointAt(r, da); val z = StreetNames.pointAt(r, a); val c = doubleArrayOf(p[0], p[1], q[0], q[1], z[0], z[1])
        if (prova) { avviso = "In simulazione non si segnala."; return }
        memoria.chiuse = memoria.chiuse + (nome.ifEmpty { "Strada senza nome" } to c); divieti(); avviso = "Segnato: cerco un'altra strada"
        if (amici.iscritto) viewModelScope.launch(Dispatchers.IO) { try { amici.chiedi("chiudi", "tratto" to org.json.JSONArray(c.toList()), "nome" to nome) } catch (e: Exception) { /* resta segnato su questo telefono */ } }
        val x = posizione ?: return; rifai(x.lat, x.lon, x.dir, null)
    }
    fun riapri(c: DoubleArray) { memoria.chiuse = memoria.chiuse.filterNot { it.second.contentEquals(c) }; divieti(); if (amici.iscritto) viewModelScope.launch(Dispatchers.IO) { try { amici.chiedi("riapri", "lat" to c[0], "lon" to c[1]) } catch (e: Exception) { /* pazienza */ } } }

    // --- itinerari ---
    val modoPercorso get() = when (modo) { "moto" -> RouteRequest.Mode.MOTO; "piedi" -> RouteRequest.Mode.PIEDI; else -> RouteRequest.Mode.AUTO }
    /** Che cosa ha scelto chi guida: chi viaggia senza autostrade o senza pedaggi non deve finirci alla prima svolta sbagliata. [uscita]: metri entro cui si esce, per chi c'era già dentro. */
    class Strategia(val k: String, val nome: String, val r: Route?, val veloce: Boolean, val caselli: Boolean, val autostrade: Boolean, val ritardo: Double, val uscita: Double = 0.0)
    var strategia: Strategia? = null
    fun richiesta(lat: Double, lon: Double, a: Luogo, conStrategia: Boolean = true) = RouteRequest().apply {
        val s = strategia.takeIf { conStrategia }; mode = modoPercorso
        fromLat = lat; fromLon = lon; toLat = a.lat; toLon = a.lon
        avoidTolls = memoria.attiva("caselli") || s?.caselli == true; avoidMotorways = memoria.attiva("autostrade") || s?.autostrade == true; avoidFerries = memoria.attiva("traghetti"); scenic = memoria.attiva("panoramiche"); avoidZtl = memoria.attiva("ztl"); unpaved = memoria.sterrate
        if (velocita > 2 && partenza == null) heading = posizione?.dir ?: -1.0
    }
    fun preparaPiano() { controllaRete(); planner.tomtomKey = memoria.traffico; divieti(); planner.onlyOffline = memoria.attiva("offline") }
    val inRete get() = online && !memoria.attiva("offline")

    /** Gli itinerari da proporre, già in fila: il primo è il consigliato. Ognuno è il viaggio intero, anche con una sosta. */
    var lista by mutableStateOf<List<Itinerari.Scelta>>(emptyList()); private set
    /** La prima strada si vede già, le altre stanno arrivando. */
    var cercaAltre by mutableStateOf(false); private set
    /** Le altre strade con il traffico non sono arrivate. */
    var mancano by mutableStateOf(false); private set
    /** Una fermata lungo il viaggio: in guida [meta] è la sosta e [finale] la destinazione, [tratto2] la strada fra le due. */
    var sosta by mutableStateOf<Luogo?>(null); private set
    var finale by mutableStateOf<Luogo?>(null); private set
    class Tratto2(val r: Route, val modo: String, val fonte: String)
    var tratto2 by mutableStateOf<Tratto2?>(null); private set
    /** La strada dopo la sosta, mentre si guida. */
    val dopo: Route? get() = tratto2?.r
    /** Le strade trovate per il viaggio che si sta scegliendo: [a] fino alla sosta o all'arrivo, [b] dalla sosta in poi. */
    private class Trovate(val a: List<Route>, b: List<Route>? = null, val fonte2: String = "") { val tutte: List<Route> = if (b.isNullOrEmpty()) a else b.minBy { it.seconds }.let { z -> a.map { Itinerari.somma(it, z) } } }
    private var trovate: Trovate? = null
    /** L'itinerario toccato da chi guida: resta quello anche quando arrivano altre strade. */
    private var aMano: Itinerari.Scelta? = null

    fun vaiA(l: Luogo) {
        if (guida != null) { avviso = "Per cambiare destinazione termina prima la guida."; return }
        visto = null; meta = l; svuotaStrade(); errore = ""; meteo = ""; giro++; sosta?.let { if (Geo.dist(it.lat, it.lon, l.lat, l.lon) < 30) sosta = null }
        if (l.tipo.startsWith(Attivita.INDICATIVO)) { // dell'attività si conosce solo il centro della via o del paese
            lavoro?.cancel(); controllaRete(); calcola = true; val si = online; val chiave = memoria.tomtom
            viewModelScope.launch { val x = if (!si) null else withContext(Dispatchers.IO) { try { ricerca.esatta(l, chiave) } catch (e: Exception) { null } }; if (meta !== l || guida != null) return@launch
                calcola = false; if (x == null) avviso = "Posizione indicativa: controlla l'indirizzo quando sei vicino"; vaiA(x ?: l.copy(tipo = "")) }
            return
        }
        if (l.nome != "Punto sulla mappa") { memoria.ricorda(l); luoghiCambiati() }
        ricalcola()
    }
    private fun svuotaStrade() { percorsi = emptyList(); lista = emptyList(); trovate = null; aMano = null; tratto2 = null; scelto = 0; cercaAltre = false; mancano = false }

    fun ricalcola() {
        val a = meta ?: return; if (guida != null) return; val p = partenza?.let { Posizione(it.lat, it.lon, 0.0, System.nanoTime()) } ?: posizione
        if (p == null) { errore = "Serve la tua posizione: consenti la localizzazione e attendi il segnale GPS."; return }
        lavoro?.cancel(); planner.offline?.cancel(); preparaPiano(); strategia = null
        calcola = true; errore = ""; meteo = ""; svuotaStrade(); giro++; val x = sosta
        lavoro = viewModelScope.launch {
            val questo = coroutineContext[Job]; fun vivo() = lavoro === questo && guida == null && meta === a
            var pronte = false; val t0 = SystemClock.elapsedRealtime()
            try {
                val q = richiesta(p.lat, p.lon, x ?: a)
                // il servizio con il traffico dà la strada migliore in mezzo secondo e le altre in uno o due: si chiedono insieme, e intanto si vede già la prima
                if (x == null && inRete && memoria.traffico.isNotEmpty() && modo != "piedi" && !q.scenic) launch {
                    val t = try { val s = withContext(Dispatchers.IO) { planner.soloTraffico(q.copy().apply { alternatives = 0; attesa = 7000 }) }; pronta(Trovate(s.routes.take(1))) } catch (e: CancellationException) { throw e } catch (e: Exception) { return@launch }
                    if (vivo() && !pronte) { fonte = "TRAFFICO"; oraTraffico = System.currentTimeMillis(); cercaAltre = true; trovate = t; ordina(); android.util.Log.i("navigatore", "prima strada in ${SystemClock.elapsedRealtime() - t0} ms") }
                }
                // quello che gli iscritti sanno delle zone da attraversare: se il sito tarda si va avanti senza
                if (online && modo == "auto") { val z = launch(Dispatchers.IO) { try { abitudini.zona((0..6).map { k -> (p.lat + (a.lat - p.lat) * k / 6) to (p.lon + (a.lon - p.lon) * k / 6) }) } catch (e: Exception) { /* facoltativo */ } }; kotlinx.coroutines.withTimeoutOrNull(if (memoria.traffico.isNotEmpty()) 700 else 2500) { z.join() } }
                // senza rete il percorso migliore compare appena trovato; le alternative si aggiungono dopo
                if (x == null) q.prima = java.util.function.Consumer { r -> viewModelScope.launch { if (vivo() && percorsi.isEmpty()) { fonte = "OFFLINE"; cercaAltre = true; trovate = pronta(Trovate(listOf(r))); if (vivo() && !pronte) ordina() } } }
                val r = withContext(Dispatchers.Default) { planner.plan(q, online) }; if (!vivo()) return@launch // si è già partiti con il primo percorso
                var rs = r.routes; var f = r.source; var nota = r.warning
                if (f != "TRAFFICO" && trovate != null && fonte == "TRAFFICO") { rs = trovate!!.a; f = fonte; nota = ""; mancano = true } // la prima ha il traffico, le altre no: non si mescolano
                val r2 = if (x == null) null else withContext(Dispatchers.Default) { planner.plan(richiesta(x.lat, x.lon, a).apply { heading = -1.0 }, online) }; if (!vivo()) return@launch
                val t = pronta(Trovate(rs, r2?.routes, r2?.source ?: "")); if (!vivo()) return@launch
                pronte = true; trovate = t; fonte = if (r2 == null || r2.source == f) f else "OFFLINE"; if (fonte == "TRAFFICO") oraTraffico = System.currentTimeMillis(); cercaAltre = false; meteo = listOf(nota, r2?.warning ?: "").filter { it.isNotEmpty() }.distinct().joinToString(" "); ordina()
                android.util.Log.i("navigatore", "percorso $fonte: ${rs.joinToString { "${(it.meters / 1000).toInt()} km ${(it.seconds / 60).toInt()} min ${it.via}" }} calcolato in ${SystemClock.elapsedRealtime() - t0} ms; itinerari ${lista.joinToString { it.nome }}")
                if (online && memoria.attiva("meteo")) launch(Dispatchers.IO) { try { Meteo.check(rs[0], System.currentTimeMillis()).takeIf { it.isNotEmpty() }?.let { m -> withContext(Dispatchers.Main) { if (vivo()) meteo = listOf(meteo, m).filter(String::isNotEmpty).joinToString(" ") } } } catch (e: CancellationException) { throw e } catch (e: Exception) { /* facoltativo */ } }
            } catch (e: CancellationException) { throw e } catch (e: Throwable) { if (vivo()) { cercaAltre = false; if (lista.isNotEmpty()) mancano = true else errore = if (x != null && online) "Con questa sosta non trovo un percorso. Prova a toglierla, o a togliere qualche divieto." else e.message ?: "Percorso non trovato" } } finally { if (lavoro === questo) calcola = false }
        }
    }
    /** I conti pesanti si fanno fuori dal filo dello schermo: poi [ordina] li trova già fatti. */
    private suspend fun pronta(t: Trovate): Trovate { if (modo != "piedi") withContext(Dispatchers.Default) { Itinerari.scegli(t.tutte.map(parco::voce), memoria.conta) }; return t }
    /** Mette in fila gli itinerari da proporre e ne sceglie uno. */
    private fun ordina() {
        val t = trovate ?: return; if (guida != null) return
        var l: List<Itinerari.Scelta> = if (modo == "piedi") t.tutte.sortedBy { it.seconds }.take(if (sosta != null) 1 else 4).mapIndexed { i, r -> Itinerari.Scelta("cabd".substring(i, i + 1), r.label.ifEmpty { if (i == 0) "Più veloce" else "Alternativa" }, "", Itinerari.Voce(r, Double.NaN, 0.0, false)) }
            else Itinerari.scegli(t.tutte.map(parco::voce), memoria.conta)
        if (memoria.attiva("panoramiche") && l.size == 1) l[0].nome = "Panoramico"
        var i = 0; aMano?.let { mia -> i = l.indexOfFirst { it.x.r === mia.x.r || Itinerari.uguali(it.x.r, mia.x.r, UGUALI) }
            if (i < 0) { i = l.indexOfFirst { it.k == mia.k && it.k != "c" }; if (i < 0) i = minOf(l.size, 3); val n = l.toMutableList(); val v = if (l.withIndex().any { it.index != i && it.value.k == mia.k }) Itinerari.Scelta("d", "La tua scelta", "", mia.x) else mia; if (i < n.size) n[i] = v else n.add(v); l = n } }
        lista = l; scelto = i; percorsi = l.map { it.x.r.tratti?.get(0) ?: it.x.r }; secondo(); giro++
    }
    private fun secondo() { val t = lista.getOrNull(scelto)?.x?.r?.tratti; tratto2 = if (t == null) null else Tratto2(t[1], modo, trovate?.fonte2?.ifEmpty { fonte } ?: fonte) }
    /** Il veicolo, i prezzi o quello che conta di più sono cambiati: la fila si rifà con le strade che ci sono già. */
    fun rifaiFila() { val t = trovate ?: return; if (guida != null) return; viewModelScope.launch { pronta(t); if (trovate === t) ordina() } }
    fun contaDiPiu(k: String) { memoria.conta = k; aMano = null; rifaiFila() }

    fun scegli(i: Int) { if (i !in percorsi.indices) return; scelto = i; aMano = lista.getOrNull(i); secondo(); giro++ }
    fun chiudiItinerari() { partenza = null; lavoro?.cancel(); planner.offline?.cancel(); meta = null; sosta = null; svuotaStrade(); calcola = false; errore = ""; giro++ }

    /** Tocco sulla mappa: sceglie l'alternativa più vicina. */
    fun toccaMappa(lat: Double, lon: Double) {
        if (guida != null || lista.size < 2) return; val tutti = lista.map { it.x.r }
        val d = tutti.mapIndexed { i, r -> i to (1 until r.size()).minOf { Geo.project(lat, lon, r.lat[it - 1], r.lon[it - 1], r.lat[it], r.lon[it])[1] } }.filter { it.first != scelto }.minBy { it.second }
        if (d.second < tutti[0].meters / 25) scegli(d.first)
    }

    // --- soste ---
    private class Mete(val meta: Luogo?, val finale: Luogo?, val sosta: Luogo?, val tratto2: Tratto2?)
    private fun metti(x: Mete) { meta = x.meta; finale = x.finale; sosta = x.sosta; tratto2 = x.tratto2; giro++ }
    private suspend fun secondoTratto(x: Luogo, a: Luogo): Tratto2 { preparaPiano(); val m = modo; val q = richiesta(x.lat, x.lon, a).apply { heading = -1.0 }; val b = withContext(Dispatchers.Default) { planner.plan(q, online) }; return Tratto2(b.routes.minBy { it.seconds }, m, b.source) }
    suspend fun stradaDopo(x: Luogo, a: Luogo) = secondoTratto(x, a).r
    fun fermatiA(l: Luogo) { viewModelScope.launch { aggiungiSosta(l) } }
    /** Una fermata a quel posto. Prima di partire si aggiunge al viaggio che si sta scegliendo; in guida ci si va subito, poi si riprende per la destinazione. */
    suspend fun aggiungiSosta(l: Luogo) {
        if (guida == null) { sosta = l; if (meta != null) ricalcola() else { giro++; avviso = "Sosta a ${l.nome}: ora scegli dove vuoi andare" }; return }
        val arrivo = finale ?: meta ?: return; if (Geo.dist(arrivo.lat, arrivo.lon, l.lat, l.lon) < 30) { avviso = "È già la tua destinazione"; return }
        if (!cambiaMeta(Mete(l, arrivo, l, null))) return; avviso = "Sosta aggiunta: ${l.nome}"; parla("Sosta aggiunta.")
        rifaiDopo()
    }
    /** La strada dopo la sosta si prepara subito; se non riesce adesso, si calcola quando si riparte. */
    suspend fun rifaiDopo() { val x = meta ?: return; val a = finale ?: return; try { val b = secondoTratto(x, a); if (meta === x && finale === a && guida != null) { tratto2 = b; giro++ } } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("navigatore", "dopo la sosta", e) } }
    fun togliSosta() { if (guida == null) { sosta = null; if (meta != null) ricalcola() else giro++ } else viewModelScope.launch { saltaSosta() } }
    /** Cambia dove si sta andando senza fermare la guida; se il nuovo percorso non si trova resta tutto com'era. */
    private suspend fun cambiaMeta(n: Mete): Boolean {
        val vecchio = guida?.route ?: return false; val era = Mete(meta, finale, sosta, tratto2); metti(n); val p = posizione ?: return true
        rifai(p.lat, p.lon, p.dir, null); lavoro?.join(); if (guida?.route === vecchio && !calcola) { metti(era); avviso = "Non trovo la strada adesso: il viaggio resta com'era."; return false }; return guida != null
    }
    suspend fun saltaSosta() { val a = finale ?: return; if (cambiaMeta(Mete(a, null, null, null))) { guida?.tappa = false; avviso = "Sosta tolta: si va a ${a.nome}" } }
    /** Arrivati alla fermata si prosegue da soli verso la destinazione, con la strada già pronta o cercandola adesso. */
    private fun dopoLaSosta(lat: Double, lon: Double, dir: Double): Boolean {
        val qui = meta?.nome ?: ""; val t = tratto2; meta = finale; finale = null; sosta = null; tratto2 = null; avviso = "Sosta a $qui. Quando riparti ti guido a ${meta?.nome}."
        if (t != null && t.modo == modo && t.r.vicino(lat, lon, 400.0) < 80) { cambia(t.r, t.fonte); return true }; riparte = true; rifai(lat, lon, dir, null); return false
    }
    private var riparte = false
    /** Ci si è fermati al distributore scelto come sosta o come arrivo. */
    fun tappaQui(la: Double, lo: Double): Boolean { val x = meta; return guida != null && x != null && x.tipo == "benzinaio" && Geo.dist(x.lat, x.lon, la, lo) < 90 }
    /** Vero se si è fermi sulla carreggiata, per esempio in coda: lo dice la mappa, se si vede quel punto. */
    var inStradaMappa: ((Double, Double) -> Boolean)? = null
    fun inStrada(la: Double, lo: Double) = inStradaMappa?.invoke(la, lo) ?: true

    // --- navigazione ---
    fun parti(simulata: Boolean, ripreso: org.json.JSONObject? = null) {
        val r = percorsi.getOrNull(scelto) ?: return; if (!simulata) viewModelScope.launch(Dispatchers.IO) { inviaKm() }
        lavoro?.cancel(); planner.offline?.cancel(); calcola = false
        if (ripreso == null) decidi(lista.getOrNull(scelto), lista, r); lista = emptyList(); trovate = null; aMano = null; cercaAltre = false; mancano = false; percorsi = listOf(r); scelto = 0; daRiprendere = null
        if (tratto2 != null && sosta != null) { finale = meta; meta = sosta } else sosta = null
        riparte = false; vigilato = if (fonte == "TRAFFICO") System.currentTimeMillis() else 0; chiestoAlle = 0; insiste = 0; scia.svuota(); altreStrade = null
        fatti = 0.0; durata = 0.0; primaQuando = 0L; prova = simulata; ultimoRicalcolo = SystemClock.elapsedRealtime()
        fatta.azzera(); aPiedi = null; inizia(r); parco.inizia(r); if (ripreso != null) { fatti = ripreso.optDouble("m", 0.0); durata = ripreso.optDouble("s", 0.0); parco.riprendi(ripreso.optJSONObject("spesa")) }
        confine.riparti(); decidiAspetto(); segue = true
        if (simulata) finta = viewModelScope.launch {
            var at = 0.0; var mio = r
            while (isActive) {
                val g = guida ?: break; if (g.route !== mio) { mio = g.route; at = 0.0 }; val s = stato; val seg = (1 until mio.size()).firstOrNull { mio.cum[it] >= at } ?: (mio.size() - 1)
                val v = if (modo == "piedi") 1.4 else ((mio.limit[seg].toInt().takeIf { it > 0 } ?: 50) / 3.6).coerceAtMost(if ((s?.toNext ?: 999.0) < 60) 9.0 else 36.0)
                at = (at + v * rapidita).coerceAtMost(mio.meters); val p = StreetNames.pointAt(mio, at); nuovaPosizione(p[0], p[1], p[2], v, 5.0); delay(1000)
            }
        } else { sottofondo(memoria.attiva("sottofondo")); if (ripreso == null) diario.viaggio(); ascolta(true); segnaViaggio() }
        rivedi = viewModelScope.launch { launch { if (!simulata) while (isActive) { delay(1000); prosegui() } }; launch { while (isActive) { delay(2000); guardaCitta() } }; launch { if (!simulata) while (isActive) { delay(10_000); segnaViaggio() } }; while (isActive) { delay(15_000); vigila(false) } }
        posizione?.let { if (!simulata) nuovaPosizione(it.lat, it.lon, it.dir, velocita, 10.0) }
    }
    /** Che cosa ha scelto chi parte, o chi cambia strada in viaggio. */
    private fun decidi(v: Itinerari.Scelta?, l: List<Itinerari.Scelta>, r: Route) {
        if (v == null || modo == "piedi") { strategia = null; return }; val x = v.x; val conA = l.any { it.x.q > .6 }; val conP = l.any { it.x.r.toll }; val senzaA = conA && x.q < .01 && !x.r.toll && !x.r.motorway
        strategia = Strategia(v.k, v.nome, r, Itinerari.ritardo(l, v) < 60, senzaA || conP && !x.r.toll, senzaA, maxOf(0.0, x.r.delay))
    }

    // --- in città palazzi 3D e satellite, fuori la mappa semplice: vale solo in viaggio ---
    val confine = Citta.Confine()
    /** Fuori città, in viaggio: niente palazzi né satellite, la mappa resta leggera. */
    var leggera by mutableStateOf(false); private set
    /** La mappa sa se un punto è fra le case: null finché quel pezzo non è arrivato. */
    var fraLeCase: (Double, Double) -> Boolean? = { _, _ -> null }
    private fun guardaCitta() {
        val g = guida ?: return; if (memoria.palazzi != "auto") return; val s = stato; val p = posizione ?: return; confine.p?.let { if (Geo.dist(it[0], it[1], p.lat, p.lon) < 20) return }
        val fila = s != null && (s.limit >= 90 || autostrada(g.route, s.along)); if (confine.guarda(if (fila) false else try { fraLeCase(p.lat, p.lon) } catch (e: Exception) { null }, p.lat, p.lon)) decidiAspetto()
    }
    fun decidiAspetto() { val si = guida != null && (memoria.palazzi == "mai" || memoria.palazzi == "auto" && (confine.fuori == true || memoria.stile == "satellite" && !online)); if (si != leggera) leggera = si }
    /** La sigla della strada in cui si è. */
    fun siglaQui(r: Route, at: Double) = r.maneuvers.lastOrNull { it.at <= at }?.ref ?: ""
    fun inAutostrada(r: Route, at: Double) = autostrada(r, at)
    private fun autostrada(r: Route, at: Double) = AUTOSTRADA.containsMatchIn(siglaQui(r, at))

    // --- se il telefono chiude l'app durante un viaggio, alla riapertura si riparte da soli ---
    private var daRiprendere: org.json.JSONObject? = null
    private fun scriviLuogo(l: Luogo) = org.json.JSONObject().put("n", l.nome).put("d", l.dove).put("a", l.lat).put("o", l.lon).put("t", l.tipo)
    private fun leggiLuogo(o: org.json.JSONObject) = Luogo(o.getString("n"), o.optString("d"), o.getDouble("a"), o.getDouble("o"), o.optString("t"))
    /** Quello che serve per ripartire resta su questo telefono, e si cancella quando il viaggio finisce o lo si ferma. */
    private fun segnaViaggio() { if (prova) return; val a = meta; if (guida == null || a == null) { if (daRiprendere == null) memoria.riprendi = ""; return }; val s = strategia
        memoria.riprendi = org.json.JSONObject().put("t", System.currentTimeMillis()).put("meta", scriviLuogo(a)).put("modo", modo).put("m", Math.round(fatti)).put("s", Math.round(durata)).apply { finale?.let { put("finale", scriviLuogo(it)) }; parco.spesaOra()?.let { put("spesa", it) }
            if (s != null) put("strategia", org.json.JSONObject().put("k", s.k).put("nome", s.nome).put("veloce", s.veloce).put("caselli", s.caselli).put("autostrade", s.autostrade).put("ritardo", s.ritardo)) }.toString() }
    /** All'apertura: c'è un viaggio di meno di un'ora fa rimasto a metà? */
    private fun cercaInterrotto() { val v = try { org.json.JSONObject(memoria.riprendi) } catch (e: Exception) { return }; val fa = System.currentTimeMillis() - v.optLong("t"); if (v.has("meta") && fa in 0..3_600_000L) { daRiprendere = v; avviso = "Riprendo il viaggio verso ${leggiLuogo(v.optJSONObject("finale") ?: v.getJSONObject("meta")).nome}…"; posizione?.let { riprendiViaggio(it) } } else memoria.riprendi = "" }
    /** Appena si sa dove si è: strada nuova da qui, con la stessa sosta, le stesse scelte e i soldi già contati. */
    private fun riprendiViaggio(p: Posizione) {
        val v = daRiprendere ?: return; daRiprendere = null; if (guida != null || meta != null) { memoria.riprendi = ""; return }; val tappa = leggiLuogo(v.getJSONObject("meta")); val arrivo = v.optJSONObject("finale")?.let(::leggiLuogo) ?: tappa
        if (Geo.dist(p.lat, p.lon, arrivo.lat, arrivo.lon) < 300) { memoria.riprendi = ""; return }; memoria.modo = v.optString("modo", modo); val x = if (v.has("finale") && Geo.dist(p.lat, p.lon, tappa.lat, tappa.lon) > 150) tappa else null
        meta = arrivo; sosta = x; strategia = v.optJSONObject("strategia")?.let { Strategia(it.optString("k"), it.optString("nome"), null, it.optBoolean("veloce", true), it.optBoolean("caselli"), it.optBoolean("autostrade"), it.optDouble("ritardo", 0.0)) }; preparaPiano(); calcola = true; giro++
        lavoro = viewModelScope.launch { val questo = coroutineContext[Job]; fun vivo() = lavoro === questo && guida == null
            try { val q = verso(p.lat, p.lon, x ?: arrivo, p.dir); val pesaSe = pesaSe(); val r = withContext(Dispatchers.Default) { Avanti.daQui(planner, q, online, emptyList(), 480.0, pesaSe) }; val b = if (x == null) null else try { secondoTratto(x, arrivo) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }; if (!vivo()) return@launch
                percorsi = listOf(r.routes[0]); scelto = 0; fonte = r.source; tratto2 = b; val st = strategia; if (x != null && b == null) { meta = x; finale = arrivo }; calcola = false; parti(false, v); strategia = st; if (x != null) sosta = x
                chiedi(Domanda("Viaggio ripreso verso ${arrivo.nome}", "L'app si era chiusa. Riparto da dove sei adesso.", "Va bene", {}, "Ferma il viaggio", { termina() }), 40)
            } catch (e: CancellationException) { throw e } catch (e: Throwable) { if (vivo()) { calcola = false; strategia = null; vaiA(arrivo) } } } // si vede la scheda con il motivo, e si riprova da lì
    }

    // --- domande brevi durante la guida ---
    class Domanda(val titolo: String, val testo: String, val si: String, val fsi: () -> Unit, val no: String, val fno: () -> Unit = {}, val terzo: Pair<String, () -> Unit>? = null)
    var domanda by mutableStateOf<Domanda?>(null); private set
    fun chiedi(d: Domanda, secondi: Int) { domanda = d; viewModelScope.launch { delay(secondi * 1000L); if (domanda === d) domanda = null } }
    fun rispondi(d: Domanda, f: (() -> Unit)?) { if (domanda === d) domanda = null; f?.invoke() }
    /** Il tasto che ferma il viaggio: con una sosta si può anche saltare solo quella. */
    fun chiediFine() = chiedi(Domanda("Fermare il percorso?", "", "Ferma", { termina() }, "Continua", {}, if (finale != null) "Salta la sosta" to { togliSosta() } else null), 12)

    // --- comandi a voce ---
    /** Solo per la prova automatica: apre subito il pannello di voce e musica. */
    var apriAudio = false
    val assistente = Assistente(app, this); var chiediChiusa by mutableStateOf(false); var esempi by mutableStateOf(false); var zoomDetto by mutableIntStateOf(0)
    fun viaDetta() = listOf(via.first, via.second).filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { if (guida != null) stradaDa(false) else "" }

    /** Con il servizio attivo la guida continua a schermo spento o dietro un'altra app. */
    fun sottofondo(si: Boolean) { if (guida == null || prova) return; if (si || auto) GuidaService.avvia(getApplication(), telefono) else GuidaService.ferma(getApplication()) }
    private var giratoAlle = 0L
    private fun inizia(r: Route) {
        rinnova = true
        val gia = guida != null; guida = NavEngine(r, richiesta(0.0, 0.0, meta!!).mode).apply { if (gia) ripresa(); preciso = sensoriAccesi && sensori.giroscopio; tappa = finale != null }; proposta = null; veloxDetti = HashSet(); allerta = null; area = null
        if (memoria.attiva("velox") && modo != "piedi") viewModelScope.launch(Dispatchers.Default) {
            // l'elenco nazionale scaricato dal sito; se manca, quello delle mappe salvate
            val t = raccolte.velox.ifEmpty { ricerca.velox(r.lat.min(), r.lon.min(), r.lat.max(), r.lon.max()).map { doubleArrayOf(it[0], it[1], 0.0) }.toTypedArray() }
            val su = Lungo.cerca(r, t, 25.0, false, false).map { it.at to t[it.indice] }
            withContext(Dispatchers.Main) { veloxLungo = su.map { it.first }; veloxLimiti = su.map { it.second[2].toInt() }; velox = su.map { it.second }; giro++ }
        } else { veloxLungo = emptyList(); velox = emptyList() }
        areeLungo = emptyList(); if (modo != "piedi" && r.motorway) viewModelScope.launch(Dispatchers.Default) {
            val l = Lungo.cerca(r, raccolte.aree, 300.0, true, true).map { x -> val a = raccolte.aree[x.indice]; Triple(x.at, raccolte.nomiAree[x.indice], raccolte.benzinaiVicini(a[0], a[1], 700.0, 6).firstOrNull { it.autostrada }) }
            withContext(Dispatchers.Main) { areeLungo = l }
        }
        mobiliLungo = emptyList(); mobiliDetti = HashSet(); if (modo != "piedi") cercaMobili()
        preparaRientri(); giro++
    }

    private var ultimiMobili = 0L; private var chiamata: Job? = null
    /** Chiede al sito gli autovelox mobili segnalati lungo il percorso. */
    private fun cercaMobili() {
        if (!memoria.attiva("velox") || !online || chiamata?.isActive == true) return; val r = guida?.route ?: return; ultimiMobili = SystemClock.elapsedRealtime()
        chiamata = viewModelScope.launch { try { val (l, su) = withContext(Dispatchers.IO) {
            val a = amici.chiedi("segnali", "s" to r.lat.min() - 0.01, "w" to r.lon.min() - 0.01, "n" to r.lat.max() + 0.01, "e" to r.lon.max() + 0.01).getJSONArray("segnali")
            val l = List(a.length()) { val o = a.getJSONObject(it); Segnale(o.getInt("id"), o.getDouble("lat"), o.getDouble("lon"), o.getDouble("dir"), o.getInt("fa"), o.getInt("si")) }
            l to Lungo.cerca(r, l.map { doubleArrayOf(it.lat, it.lon) }.toTypedArray(), 70.0, false, false).mapNotNull { x -> val s = l[x.indice]; val p = StreetNames.pointAt(r, x.at); if (Math.abs(Geo.angle(p[2], s.dir)) < 70) x.at to s else null } }
            if (guida?.route === r) { mobiliLungo = su; mobili = l; giro++ } } catch (e: CancellationException) { throw e } catch (e: Exception) { /* facoltativo */ } }
    }
    /** Autovelox mobile visto adesso. */
    fun segnala() { val p = posizione ?: return
        if (prova) { avviso = "In simulazione non si segnala."; return }; if (!amici.iscritto) { avviso = "Per segnalare accedi con Google, dal menu Amici."; return }
        viewModelScope.launch { try { withContext(Dispatchers.IO) { amici.chiedi("segnala", "lat" to p.lat, "lon" to p.lon, "dir" to p.dir) }; avviso = "Segnalato, grazie"; cercaMobili() } catch (e: CancellationException) { throw e } catch (e: Exception) { avviso = e.message ?: "Segnalazione non riuscita" } } }
    fun conferma(s: Segnale, si: Boolean) { ancora = null; viewModelScope.launch(Dispatchers.IO) { try { amici.chiedi("conferma", "id" to s.id, "si" to if (si) 1 else 0) } catch (e: Exception) { /* pazienza */ } } }
    /** Suono, scritta rossa e voce. */
    private fun allarma(t: String) { if (memoria.attiva("suono-velox")) { Suoni.autovelox(); viewModelScope.launch { delay(900); parla(t) } } else parla(t) }
    private fun controlli(lungo: Double, v: Double, autostrada: Boolean, su: Boolean, parlato: Boolean) {
        val k = veloxLungo.indexOfFirst { it > lungo }; val d = if (k >= 0) veloxLungo[k] - lungo else 1e9
        val b = mobiliLungo.firstOrNull { it.first > lungo }; val db = if (b != null) b.first - lungo else 1e9; val vede = maxOf(800.0, v * 30); val dice = maxOf(300.0, v * 20)
        allerta = if (minOf(d, db) >= vede) null else if (db < d) Allerta(true, db.toInt(), 0) else Allerta(false, d.toInt(), veloxLimiti.getOrElse(k) { 0 })
        val fisso = d < dice && k !in veloxDetti; val mobile = b != null && db < dice && b.second.id !in mobiliDetti
        guida?.route?.let { pericoli.guarda(it, lungo, v, su, parlato || fisso || mobile, if (allerta == null) 1e9 else minOf(d, db)) }
        if (d < dice && veloxDetti.add(k)) allarma("Autovelox tra ${NavEngine.distance(d)}." + if (veloxLimiti[k] > 0) " Limite ${veloxLimiti[k]}." else "")
        if (b != null && db < dice && mobiliDetti.add(b.second.id)) allarma("Autovelox mobile segnalato tra ${NavEngine.distance(db)}.")
        mobiliLungo.lastOrNull { it.first < lungo - 40 && it.first > lungo - 600 }?.let { (_, s) -> if (!prova && amici.iscritto && s.id in mobiliDetti && mobiliChiesti.add(s.id)) { ancora = s; viewModelScope.launch { delay(15_000); if (ancora === s) ancora = null } } }
        area = if (!autostrada) null else areeLungo.firstOrNull { it.first > lungo + 100 }?.let { (at, n, b2) -> val c = memoria.carburante; Area(n, (at - lungo).toInt(), if (b2 != null && b2.prezzi[c] > 0) CARBURANTI[c] + " " + euro(b2.prezzi[c]) else "") }
        if (!prova && SystemClock.elapsedRealtime() - ultimiMobili > 150_000) cercaMobili()
    }

    fun termina(arrivato: Boolean = false) {
        smettiDiMostrare(); finta?.cancel(); rivedi?.cancel(); lavoro?.cancel(); migliora?.cancel(); prepara?.cancel(); sospetto = null; turno++; rientrando = false; planner.offline?.cancel()
        // l'auto non arriva fino alla porta: si propone di finire a piedi
        val fine = guida?.route; aPiedi = if (arrivato && modo != "piedi" && !prova && fine != null) meta?.takeIf { Geo.dist(fine.lat.last(), fine.lon.last(), it.lat, it.lon) > 70 } else null; fatta.azzera()
        if (arrivato && modo != "piedi" && !prova) posizione?.let { memoria.sosta = Luogo("Dove ho parcheggiato", meta?.nome?.let { n -> "Vicino a $n" } ?: "", it.lat, it.lon) }
        if (!arrivato) voci.zitto()
        val dove = meta; stimata = false; val finta2 = prova; partenza = null; rapidita = 1; val chiuso = if (arrivato && !finta2) storico.chiudi() else null; val costo = chiuso?.let { parco.chiudiViaggio(it.inizio) }
        viewModelScope.launch(Dispatchers.IO) { diario.salva(); if (!finta2) inviaKm(); if (!finta2) { if (chiuso != null) { storico.aggiungi(chiuso, dove, costo!!); try { storico.sincronizza() } catch (e: Exception) { /* più tardi */ } } else if (!arrivato) storico.metti(); copiaPresto(); abitudini.fine() }; if (!finta2 && online) try { abitudini.scambia() } catch (e: Exception) { /* resta in attesa */ } }
        if (finta2) vera?.let { v -> viewModelScope.launch { velocita = 0.0; posizione = Posizione(v.latitude, v.longitude, 0.0, System.nanoTime()) } }
        guida = null; stato = null; proposta = null; domanda = null; altreStrade = null; meta = null; finale = null; sosta = null; riparte = false; strategia = null; svuotaStrade(); velox = emptyList(); mobili = emptyList(); allerta = null; area = null; ancora = null; prova = false; calcola = false
        parco.finito(); pericoli.finito(); confine.riparti(); decidiAspetto(); if (!finta2) memoria.riprendi = ""; giro++
        GuidaService.ferma(getApplication()); if (ascolto) ascolta(true); if (!telefono && !auto) riposa()
    }

    // --- quanto vale una strada per chi guida ---
    /** In secondi: tempo, spesa e curve insieme. Fra due che si equivalgono vince quella che riprende la strada scelta alla partenza. */
    fun pesa(r: Route): Double { val p = Itinerari.peso(memoria.conta); val s = strategia; return Itinerari.punti(parco.voce(r), p) / p * 3600 * (if (s?.r != null) 1 - .08 * Itinerari.comune(r, s.r) else 1.0) * (if (vietata(r)) 1.5 else 1.0) }
    /** Chi ha scelto una strada senza autostrade, o senza pedaggi, non ci finisce se c'è un altro modo. */
    private fun vietata(r: Route): Boolean { val s = strategia ?: return false; return s.autostrade && restaDentro(r, false) || s.caselli && restaDentro(r, true) }
    /** Ci passa ancora? Il pezzo fino all'uscita non conta per chi ha scelto di uscire mentre c'era già dentro. */
    private fun restaDentro(r: Route, pagate: Boolean): Boolean { val u = strategia?.uscita ?: 0.0; if (u <= 0) return if (pagate) r.toll else Itinerari.quota(r)[0] >= .01; val (m, p) = Itinerari.dentro(r, pagate); return m - (if (p < u + 2000) p else 0.0) >= maxOf(500.0, r.meters * .01) }
    private fun conviene(nuovo: Route, vecchio: Route, soglia: Double = 0.0): Boolean { val s = strategia; return if (s == null || s.veloce && vietata(nuovo) == vietata(vecchio)) nuovo.seconds + soglia < vecchio.seconds else pesa(nuovo) + soglia < pesa(vecchio) }
    /** Il peso serve solo a chi non ha scelto semplicemente la più veloce. */
    private fun pesaSe(): java.util.function.ToDoubleFunction<Route>? { val s = strategia ?: return null; return if (!s.veloce || s.caselli) java.util.function.ToDoubleFunction { pesa(it) } else null }

    // --- nuovo percorso a viaggio iniziato ---
    val scia = Avanti.Scia()
    private var insiste = 0; private var rifatto = -1_000_000L; private var daQuando = 0L; private var affidata: Route? = null; private var quieto = 0L; private var turno = 0; private var dettoRicalcolo = -1_000_000L
    private fun torna(r: Route, dir: Double) = modo != "piedi" && velocita > 2 && Avanti.gira(r, dir, scia.punti())
    private fun muta(r: Route) = r.maneuvers.none { it.street.isNotEmpty() || it.ref.isNotEmpty() }
    /** Chi continua a tirare dritto vuole passare di là: a ogni ricalcolo si accetta un giro più lungo pur di non farlo girare. */
    private fun concessi() = minOf(1200.0, 480 + 240.0 * insiste)
    /** La richiesta per rifare la strada mentre si guida. */
    private fun verso(lat: Double, lon: Double, a: Luogo, dir: Double) = richiesta(lat, lon, a).apply { heading = if (velocita > 2 && dir >= 0) dir else -1.0; alternatives = if (pesaSe() != null) 3 else 0; attesa = 6000 }
    private fun altrove(lat: Double, lon: Double, dir: Double, conRete: Boolean): kotlinx.coroutines.Deferred<Result<Planner.Result>> { val q = verso(lat, lon, meta!!, dir); val p = pesaSe(); val s = scia.punti(); val c = concessi(); return viewModelScope.async(Dispatchers.Default) { runCatching { Avanti.daQui(planner, q, conRete, s, c, p) } } }

    private fun fuoriStrada(lat: Double, lon: Double, dir: Double, restava: Double) {
        if (calcola || SystemClock.elapsedRealtime() < quieto) return; rifai(lat, lon, dir, restava)
    }
    /** Il percorso che si segue diventa questo; [f] è da dove viene, vuoto se è come quello di prima. */
    private fun cambia(r: Route, f: String = "") {
        proposta = null; if (f == "TRAFFICO") { vigilato = System.currentTimeMillis(); oraTraffico = vigilato }; percorsi = listOf(r); lista = emptyList(); scelto = 0; if (f.isNotEmpty()) fonte = f
        inizia(r); parco.cambiato(r); riparte = false; sospetto = null; quieto = SystemClock.elapsedRealtime() + 3000; segnaViaggio()
    }
    /** Una strada scelta a voce o con un tocco mentre si guida. */
    fun segui(r: Route, f: String) { turno++; lavoro?.cancel(); migliora?.cancel(); calcola = false; rientrando = false; cambia(r, f); avviso = "Nuovo percorso: arrivo alle ${oraBreve(r.seconds)}" }
    /** Dove si è: sul percorso, se lo si sta seguendo, altrimenti dove dice il GPS. */
    fun doveSono(): Posizione? { val g = guida; val s = stato; val p = posizione; return if (g != null && s != null && (prova || s.su || p == null)) StreetNames.pointAt(g.route, s.along).let { Posizione(it[0], it[1], it[2], System.nanoTime(), s.along) } else p }
    /** Una strada da qui, senza ancora seguirla: serve per dire quanto cambia. */
    suspend fun strada(a: Luogo, conStrategia: Boolean = true, ritocca: RouteRequest.() -> Unit = {}): Planner.Result { val p = doveSono() ?: throw java.io.IOException("Serve la tua posizione."); preparaPiano()
        val q = richiesta(p.lat, p.lon, a, conStrategia).apply { heading = if (velocita > 2 || prova) p.dir else -1.0; alternatives = 0; attesa = 8000; ritocca() }; val s = scia.punti(); return withContext(Dispatchers.Default) { Avanti.daQui(planner, q, online, s, 480.0, null) } }
    suspend fun aspettaRicalcolo() { var n = 0; while (calcola && n++ < 200) delay(100) }
    fun rifaiDaQui() { val p = posizione ?: return; rifai(p.lat, p.lon, p.dir, null) }

    private var migliora: Job? = null
    /**
     * Nuovo percorso durante la guida. Se si è solo sbagliata strada ([restava] secondi) il telefono cerca subito come rientrare sul percorso di prima
     * mentre la rete rifà il calcolo con il traffico: vale quello che arriva in tempo, e se poi l'altro è migliore si cambia.
     */
    private fun rifai(lat: Double, lon: Double, dir: Double, restava: Double?) {
        val a = meta ?: return; val vecchia = guida?.route ?: return; val fatto = stato?.along ?: 0.0; val t0 = SystemClock.elapsedRealtime(); val io = ++turno; fun vivo() = guida != null && meta != null && io == turno
        lavoro?.cancel(); migliora?.cancel(); insiste = if (restava != null && t0 - rifatto < 240_000) insiste + 1 else 0; rifatto = t0; daQuando = t0; ultimoRicalcolo = t0; calcola = true
        val gia = sospetto.takeIf { restava != null }; sospetto = null; if (gia == null) planner.offline?.cancel(); preparaPiano(); val motore = planner.offline; val rete = inRete
        val casa = if (restava != null && motore != null && motore.covers(lat, lon)) { val q = verso(lat, lon, a, dir).apply { alternatives = 0 }; viewModelScope.async(Dispatchers.Default) { runCatching {
            // il calcolo cominciato al primo sospetto va bene se passa ancora da qui
            (if (gia != null) try { gia.await() } catch (e: CancellationException) { ensureActive(); null } else null)?.takeIf { it.vicino(lat, lon, 700.0) < 20 } ?: Rientro.cerca(planner, vecchia, fatto, q)
        } } } else null
        rientrando = casa != null; val n = if (casa == null || rete) altrove(lat, lon, dir, rete) else null
        val dillo = viewModelScope.launch { delay(if (casa != null) 900L else 0L); if (vivo()) { avviso = "Ricalcolo il percorso…"; annunciaVoce() } }
        fun usa(r: Route, da: String, come: String) { cambia(r, da); annuncia(r, dir); android.util.Log.i("navigatore", "ricalcolo $come in ${SystemClock.elapsedRealtime() - t0} ms, ${r.meters.toInt()} m") }
        lavoro = viewModelScope.launch {
            try {
                // vale il primo che arriva: il rientro se riporta quasi subito sul percorso di prima senza girarsi, altrimenti il calcolo nuovo con il traffico
                var fattoC = casa == null; var fattoN = n == null; var vc: Route? = null; var vn: Planner.Result? = null; var guasto: Throwable? = null; var subito: Route? = null
                if (casa != null) kotlinx.coroutines.withTimeoutOrNull(3500L) {
                    while (!fattoC || !fattoN) {
                        kotlinx.coroutines.selects.select<Unit> { if (!fattoC) casa.onAwait { vc = it.getOrNull(); fattoC = true }; if (!fattoN) n!!.onAwait { vn = it.getOrNull(); guasto = it.exceptionOrNull(); fattoN = true } }
                        val x = vc; if (x != null && x.seconds < restava!! + 60 && !torna(x, dir)) { subito = x; break }; if (vn != null) break
                    } }
                if (!vivo()) return@launch; val s = subito
                if (s != null && n != null && rete) { // la rete spesso risponde in un secondo: se conosce una strada migliore si dice subito quella, senza cambiare idea dopo
                    val x = vn ?: if (fattoN) null else kotlinx.coroutines.withTimeoutOrNull(1200L) { n.await().getOrNull() }; if (!vivo()) return@launch
                    if (x != null && conviene(x.routes[0], s, 45.0) && !torna(x.routes[0], dir)) { usa(x.routes[0], x.source, "in rete, migliore del rientro"); return@launch }
                }
                val r = s ?: if (vn != null) null else casa?.await()?.getOrNull(); if (!vivo()) return@launch; val buono = n != null && !(fattoN && vn == null)
                if (r != null && s == null && torna(r, dir)) { // il telefono sa solo tornare indietro: si guarda se c'è una strada in avanti
                    val x = vn ?: kotlinx.coroutines.withTimeoutOrNull(6000L) { (if (buono) n!! else altrove(lat, lon, dir, false)).await().getOrNull() }; if (!vivo()) return@launch
                    if (x != null && (!torna(x.routes[0], dir) || x.routes[0].seconds < r.seconds)) { usa(x.routes[0], x.source, "in avanti"); return@launch }
                }
                if (r != null) { r.toll = r.toll || vecchia.toll; usa(r, "", "di rientro"); if (s == null || muta(r)) confronta(r, restava ?: r.seconds, if (buono) n!! else if (r.seconds > (restava ?: 0.0) + 90) altrove(lat, lon, dir, false) else null, io) }
                else { var x = vn ?: if (buono) n!!.await().also { guasto = it.exceptionOrNull() }.getOrNull() else null; if (x == null && rete && motore != null) x = altrove(lat, lon, dir, false).await().getOrNull(); if (!vivo()) return@launch; if (x == null) throw guasto ?: Exception("Ricalcolo non riuscito"); usa(x.routes[0], x.source, if (rete) "in rete" else "completo")
                    if (x.warning.startsWith("Attenzione: il percorso passa") || x.warning.contains("Torna indietro")) avviso = x.warning }
            } catch (e: CancellationException) { throw e } catch (e: Throwable) { if (vivo()) { avviso = if (motore != null) "Non riesco a ricalcolare da qui: riprovo fra poco." else "Segnale debole: riprovo a ricalcolare fra poco."; quieto = SystemClock.elapsedRealtime() + 2500 } } finally { dillo.cancel(); if (io == turno) { calcola = false; rientrando = false } }
        }
    }
    fun oraBreve(secondi: Double): String = java.text.SimpleDateFormat("H:mm", java.util.Locale.ITALY).format(java.util.Date(System.currentTimeMillis() + (secondi * 1000).toLong()))
    private fun annunciaVoce() { val t = SystemClock.elapsedRealtime(); if (t - dettoRicalcolo > 20_000) { dettoRicalcolo = t; parla("Ricalcolo il percorso.") } }
    /** Il percorso è cambiato: si scrive sempre, a voce una volta ogni tanto. */
    private fun annuncia(r: Route, dir: Double) { annunciaVoce(); avviso = if (torna(r, dir)) "Davanti non c'è una strada che convenga: appena puoi torna indietro" else "Nuovo percorso: arrivo alle ${oraBreve(r.seconds)}" }
    /** Il rientro va bene subito; intanto, se fa perdere tempo, si guarda se conviene un'altra strada. */
    private fun confronta(r: Route, restava: Double, n: kotlinx.coroutines.Deferred<Result<Planner.Result>>?, io: Int) {
        if (n == null) return
        migliora = viewModelScope.launch { val x = n.await().getOrNull() ?: return@launch; val b = x.routes[0]; val p = posizione ?: return@launch
            if (io == turno && guida?.route === r && (conviene(b, r, maxOf(45.0, restava * .04)) || muta(r) && !muta(b) && b.seconds < r.seconds + 90) && b.vicino(p.lat, p.lon, 1500.0) < 25 && !(torna(b, p.dir) && !torna(r, p.dir))) { cambia(b, x.source); android.util.Log.i("navigatore", "ricalcolo migliore, ${b.meters.toInt()} m") } }
    }

    // --- code in viaggio: la strada scelta conviene ancora? ---
    private var vigilato = 0L; private var vigilo = false; private var chiestoAlle = 0L
    /** Ogni pochi minuti chiede di nuovo il traffico: corregge l'orario di arrivo e, se un'altra strada fa davvero risparmiare, la propone. Decide sempre chi guida. */
    fun vigila(subito: Boolean) {
        val r = guida?.route ?: return; val s = stato ?: return; if (prova && !subito || vigilo || calcola || domanda != null || proposta != null || ancora != null || !s.su || modo == "piedi" || memoria.attiva("panoramiche") || memoria.traffico.isEmpty() || !(r.meters - s.along > Coda.MINIMO) || !subito && System.currentTimeMillis() - vigilato < Coda.OGNI) return
        controllaRete(); if (!inRete) return; vigilo = true; vigilato = System.currentTimeMillis(); val io = turno; val at = s.along; val qui = StreetNames.pointAt(r, at); val p = doubleArrayOf(qui[0], qui[1]); preparaPiano(); val prima = Coda.manca(r, at)
        viewModelScope.launch { try {
            val g = withContext(Dispatchers.Default) { Coda.guarda(r, at, p, (Math.round(qui[2] + 360) % 360).toDouble()) { da, a, d -> planner.soloTraffico(richiesta(da[0], da[1], Luogo("", "", a[0], a[1])).apply { heading = if (velocita > 2 || da !== p) d else -1.0; alternatives = 3; attesa = 9000; code = true }).routes } }
            val s2 = stato; if (g == null || s2 == null || guida?.route !== r || io != turno || calcola || !s2.su || domanda != null) return@launch; oraTraffico = System.currentTimeMillis()
            val mia = g.mia; val ora = Coda.manca(r, s2.along); val dopo = if (mia != null) mia.seconds - maxOf(0.0, (s2.along - at) / maxOf(5.0, velocita)) else prima
            // chi ha voluto una strada meno veloce non va disturbato, a meno che lì il traffico sia peggiorato
            val soglia = maxOf(180.0, dopo * .05); val st = strategia; val scelta = st != null && !st.veloce; val buone = withContext(Dispatchers.Default) { g.altre.filter { b -> b.seconds + soglia < (mia?.seconds ?: ora) && b.vicino(p[0], p[1], 1500.0) < 40 && !torna(b, qui[2]) && !(vietata(b) && !(mia != null && vietata(mia))) && !(scelta && !(mia != null && mia.delay >= st!!.ritardo + 180 && pesa(b) < pesa(mia))) && Coda.bivio(b, Coda.tra(r, at, r.meters)).let { it >= 0 && it > (s2.along - at) + maxOf(250.0, minOf(45.0, velocita) * 14) } } }
            if (mia != null) { val piu = dopo - ora; Coda.correggi(r, s2.along, dopo); if (buone.isEmpty() && piu >= 300) avviso = "Traffico più avanti: arrivo alle ${oraBreve(dopo)}" }
            val b = buone.minByOrNull { it.seconds } ?: return@launch; if (System.currentTimeMillis() - chiestoAlle < 600_000 && !subito) return@launch
            proponi(b, mia, r, at, (mia?.seconds ?: ora) - b.seconds)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.i("navigatore", "traffico in viaggio: ${e.message}"); vigilato = System.currentTimeMillis() - Coda.OGNI + 60_000 } finally { vigilo = false } }
    }
    /** Solo per le prove: la proposta di un'altra strada, come quella del disegno approvato. */
    fun provaProposta() { val r = guida?.route ?: return; proposta = Proposta(r, 9, "Coda di 14 min sulla A16", "Per la SS7 arrivi 9 minuti prima.", stato?.along ?: 0.0) }
    private suspend fun proponi(b: Route, mia: Route?, r: Route, at: Double, guadagno: Double) {
        val p = withContext(Dispatchers.Default) { val c = Coda.peggiore(mia, r, at); val min = Math.round(guadagno / 60).toInt(); val n = Coda.nome(b, Coda.diverso(b, Coda.tra(r, at, r.meters))); val cb = parco.costo(b); val cm = mia?.let(parco::costo)
            val e = if (mia == null) 0.0 else { val x = cb?.tot; val y = cm?.tot; if (x != null && y != null) y - x else (cm?.ped ?: 0.0) - (cb?.ped ?: 0.0) }; val casello = b.toll && mia != null && !mia.toll
            Proposta(b, min, if (c != null && c.minuti >= 3) "Coda ${Coda.sulla(c.dove)}: ${c.minuti} minuti in più" else "C'è una strada più veloce",
                (if (n.isNotEmpty() && n != c?.dove) "Passando ${Coda.perLa(n)} a" else "Cambiando strada a") + "rrivi $min minuti prima" + (if (abs(e) >= .5) " e spendi ${Parco.soldi(abs(e))} in ${if (e > 0) "meno" else "più"}" else "") + (if (casello) ", con pedaggio" else "") + ".", at) }
        if (guida?.route !== r) return; chiestoAlle = System.currentTimeMillis(); proposta = p; giro++; parla("${p.titolo}. ${p.testo}"); viewModelScope.launch { delay(25_000); if (proposta === p) { proposta = null; giro++ } }
    }
    fun rispondi(si: Boolean) { val p = proposta ?: return; proposta = null; giro++; if (!si || guida == null) return; val q = posizione ?: return; val s = stato
        if (p.route.vicino(q.lat, q.lon, p.route.meters) < 40 && (s?.along ?: 0.0) - p.at <= 5000) segui(p.route, "TRAFFICO") else rifaiDaQui() }

    /** Gli itinerari anche mentre si guida, da dove si è adesso. [mia]: quale è la strada che si sta facendo, -1 se non c'è. */
    class AltreStrade(val r: Route) { var lista by mutableStateOf<List<Itinerari.Scelta>>(emptyList()); var mia by mutableIntStateOf(-1); var nota by mutableStateOf("Cerco le strade da qui…"); var fonte = "" }
    var altreStrade by mutableStateOf<AltreStrade?>(null)
    fun inViaggio() {
        val r = guida?.route ?: return; if (modo == "piedi") return; val s = stato ?: return; val at = s.along; val lungo = StreetNames.pointAt(r, at); val x = posizione; val su = prova || s.su || x == null; val p = if (su) doubleArrayOf(lungo[0], lungo[1]) else doubleArrayOf(x!!.lat, x.lon); val dir = (Math.round((if (su) lungo[2] else x!!.dir) + 360) % 360).toDouble()
        val o = AltreStrade(r); altreStrade = o; vigilato = System.currentTimeMillis(); preparaPiano(); val st = strategia; val u = r.size() - 1; fun vivo() = altreStrade === o && guida?.route === r
        viewModelScope.launch { var tutte = emptyList<Route>(); var mia: Route? = null; try {
            val g = withContext(Dispatchers.Default) { Coda.guarda(r, at, p, dir) { da, a, d ->
                val arrivo = Luogo("", "", a[0], a[1]); val verso = if (velocita > 2 || prova || da !== p) d else -1.0; val q = richiesta(da[0], da[1], arrivo, false).apply { alternatives = 5; attesa = 12_000; heading = verso; code = true }
                val t = planner.plan(q, inRete); o.fonte = t.source; val l = ArrayList(t.routes)
                // chi viaggia senza autostrade o senza pedaggi: la sua strada è fra queste
                if (da === p && a[0] == r.lat[u] && a[1] == r.lon[u] && st != null && (st.caselli || st.autostrade)) try { val y = planner.plan(richiesta(da[0], da[1], arrivo).apply { alternatives = 3; attesa = 12_000; heading = verso; code = true }, inRete); if (y.source == t.source) l.addAll(y.routes) } catch (e: Exception) { if (e is CancellationException) throw e }
                l } } ?: throw Exception("nessuna strada")
            if (!vivo()) return@launch; val ora = stato?.along ?: at; mia = g.mia ?: if (su) Coda.resto(r, at, Coda.manca(r, at)) else null; tutte = listOfNotNull(mia) + g.altre
            if (g.mia != null && o.fonte == "TRAFFICO") Coda.correggi(r, ora, g.mia.seconds - maxOf(0.0, (ora - at) / maxOf(5.0, velocita))); mostraAltre(o, tutte, mia); if (o.fonte == "TRAFFICO") oraTraffico = System.currentTimeMillis()
            launch { delay(30_000); if (vivo() && velocita > 2) altreStrade = null } // aperto per sbaglio mentre si guida, non deve restare davanti alla mappa
        } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.i("navigatore", "itinerari in viaggio: ${e.message}"); if (vivo()) { if (tutte.isNotEmpty()) mostraAltre(o, tutte, mia) else o.nota = "Adesso non riesco a cercare altre strade. La guida continua su quella che hai scelto." } } }
    }
    private suspend fun mostraAltre(o: AltreStrade, tutte: List<Route>, mia: Route?) {
        var i = -1; val l = withContext(Dispatchers.Default) { var l: List<Itinerari.Scelta> = Itinerari.scegli(tutte.map(parco::voce), memoria.conta); if (mia != null) { i = l.indexOfFirst { it.x.r === mia || Itinerari.uguali(it.x.r, mia, UGUALI) }
            if (i >= 0) l = l.toMutableList().also { m -> val v = m[i]; m[i] = Itinerari.Scelta(v.k, v.nome, v.anche, parco.voce(mia)) } else { l = l.take(3); l = l + Itinerari.Scelta(listOf("d", "b", "a", "n", "c").first { k -> l.none { it.k == k } }, "La tua scelta", "", parco.voce(mia)); i = l.size - 1 } }; l }
        o.mia = i; o.lista = l; val g = guida ?: return
        o.nota = if (l.size == 1) "Da qui non trovo altre strade che abbiano senso." else if (mia != null) "Tocca una strada per seguirla." + (if (o.fonte == "TRAFFICO") "" else " Il traffico in tempo reale non è disponibile: i tempi delle altre strade sono quelli tipici di quest'ora.") else "Sulla strada di adesso arrivi alle ${oraBreve(Coda.manca(g.route, stato?.along ?: 0.0))}. Toccane un'altra per seguirla."
    }
    /** Toccarne una cambia strada. */
    fun prendi(o: AltreStrade, i: Int) {
        altreStrade = null; if (i == o.mia || guida == null) return; val v = o.lista.getOrNull(i) ?: return; val b = v.x.r; if (guida?.route !== o.r) { avviso = "Nel frattempo il percorso è cambiato: riapri gli itinerari."; return }
        val p = posizione; if (!prova && !(p != null && b.vicino(p.lat, p.lon, b.meters) < 40)) { avviso = "Il bivio è già passato: resti sulla strada di prima."; return }; decidi(v, o.lista, b); segui(b, o.fonte)
    }

    // --- Rientri preparati in anticipo: a ogni incrocio il telefono sa già che cosa fare se si sbaglia ---
    private val pensatoio by lazy { java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "anticipo").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }.asCoroutineDispatcher() }
    private var anticipo: Anticipo? = null; private var prepara: Job? = null; private var suoMotore: Any? = null; private var rientrando = false
    /** Rientro che si comincia a calcolare appena sorge il dubbio di aver sbagliato, prima di esserne sicuri. */
    private var sospetto: kotlinx.coroutines.Deferred<Route?>? = null
    private fun preparaRientri() {
        val motore = planner.offline; if (prepara?.isActive == true && suoMotore === motore) return
        prepara?.cancel(); anticipo = null; suoMotore = motore; if (motore == null) return
        val a = Anticipo(motore, planner.names) { planner.passabile(it, modoPercorso) }; anticipo = a
        prepara = viewModelScope.launch(pensatoio) {
            delay(1200) // prima la mappa e la voce
            while (guida != null) {
                val r = guida?.route ?: break; val d = meta ?: break; val s = stato; val p = posizione
                val altro = if (s == null || p == null || prova || calcola || !s.su || !motore.covers(p.lat, p.lon)) false else
                    try { a.lavora(r, s.along, velocita, richiesta(p.lat, p.lon, d).apply { alternatives = 0 }, risparmia) } catch (e: CancellationException) { throw e } catch (e: Throwable) { false }
                if (!altro) delay(600)
            }
        }
    }
    /**
     * Si è entrati in una strada sbagliata già prevista: la via per riprendere il percorso c'è già. Vale subito se va avanti e non c'è rete;
     * altrimenti si aspetta al massimo un secondo per sapere se ce n'è una migliore, o una che non faccia girare.
     */
    private fun riprendi(r: Route, lat: Double, lon: Double, dir: Double, restava: Double): Boolean {
        if (torna(r, dir) || inRete) { if (affidata !== r) { affidata = r; sospetto = kotlinx.coroutines.CompletableDeferred(r); rifai(lat, lon, dir, restava) }; return false }
        lavoro?.cancel(); migliora?.cancel(); val io = ++turno; sospetto = null; calcola = false; rientrando = false; rifatto = SystemClock.elapsedRealtime(); guida?.route?.let { r.toll = r.toll || it.toll }
        cambia(r); annuncia(r, dir); android.util.Log.i("navigatore", "ricalcolo già pronto in 0 ms, ${r.meters.toInt()} m"); if (r.seconds > restava + 60 || muta(r)) { preparaPiano(); confronta(r, restava, altrove(lat, lon, dir, false), io) }; return true
    }

    /** L'ultima svolta mostrata sullo schermo dell'auto quando davanti c'è un'altra app, per esempio la musica. */
    private var annunciata: Any? = null
    private fun nuovaPosizione(lat: Double, lon: Double, dir: Double, v: Double, acc: Double) {
        velocita = v; if (!prova && acc < 40) scia.lascia(lat, lon)
        val g = guida
        if (g == null) { posizione = Posizione(lat, lon, if (dir >= 0) dir else posizione?.dir ?: 0.0, System.nanoTime()); return }
        val s = g.update(lat, lon, dir, v, acc); val ora = SystemClock.elapsedRealtime()
        // un conto che non finisce non deve fermare tutti quelli dopo
        if (calcola && ora - daQuando > 16_000) { turno++; lavoro?.cancel(); planner.offline?.cancel(); calcola = false; rientrando = false; quieto = 0 }
        if (!prova && (!calcola || rientrando)) anticipo?.sbagliata(g.route, lat, lon, dir, v, acc, s.along, g.preciso)?.let { r -> if (riprendi(r, lat, lon, dir, s.remainingSeconds)) { nuovaPosizione(lat, lon, dir, v, acc); return } }
        stato = s
        posizione = Posizione(s.lat, s.lon, s.bearing, System.nanoTime(), if (s.su) s.along else -1.0)
        if (s.su) fatta.lungo(g.route, s.along) else fatta.fuori(lat, lon); conta(s.lat, s.lon, v, acc, s, g.route)
        // chi non può girarsi subito non deve sentirselo ripetere a ogni ricalcolo
        s.say?.let { t -> if (!t.startsWith("Appena puoi")) parla(t) else if (ora - giratoAlle > 30_000) { giratoAlle = ora; parla(t) } }; mostraViaggio(s, v)
        if (s.remainingMeters > 0) controlli(s.along, v, s.motorway, s.su, s.say != null)
        if (memoria.attiva("limiti") && s.limit > 0 && v * 3.6 > s.limit + 7) { if (ora - oltre > 60_000) { oltre = ora; parla("Limite ${s.limit}.") } }
        if (s.arrived && riparte) { if (!calcola && meta != null && ora > quieto) rifai(lat, lon, dir, null); return }
        if (s.arrived && finale != null) { if (!prova) meta?.let { l -> viewModelScope.launch(Dispatchers.IO) { abitudini.visita(l) } }; if (dopoLaSosta(lat, lon, dir)) nuovaPosizione(lat, lon, dir, v, acc); return }
        if (s.arrived) { if (!prova) meta?.let { l -> viewModelScope.launch(Dispatchers.IO) { abitudini.visita(l) } }; avviso = "Sei arrivato a destinazione"; termina(true); return }
        if (s.offRoute && !prova) fuoriStrada(lat, lon, dir, s.remainingSeconds) else if (s.su) { if (!calcola) sospetto = null } else if (!prova && !calcola && sospetto == null && dir >= 0 && v > 3) {
            val motore = planner.offline; val a = meta; if (motore != null && a != null && motore.covers(lat, lon)) { val q = richiesta(lat, lon, a).apply { alternatives = 0; heading = dir }; val fatto = s.along
                sospetto = viewModelScope.async(Dispatchers.Default) { runCatching { Rientro.cerca(planner, g.route, fatto, q) }.getOrNull() } }
        }
        s.next?.let { n -> if (!prova && (auto || memoria.attiva("sottofondo"))) { val bussa = auto && s.toNext < 400 && annunciata !== n; if (bussa) annunciata = n
            GuidaService.scrivi(getApplication(), NavEngine.shortDistance(s.toNext) + ", " + n.phrase(), (if (finale != null) "Alla sosta tra " else "Arrivo tra ") + NavEngine.shortTime(s.remainingSeconds), if (auto) n.type else null, bussa) } }
    }

    /** Dove sarà il veicolo in questo istante, prolungando il moto lungo la strada. */
    fun prevista(nanos: Long): Triple<Double, Double, Double>? {
        val p = posizione ?: return null; val t = ((nanos - p.nanos) / 1e9).coerceIn(0.0, 1.6); val m = velocita * t
        val g = guida
        if (g != null && p.lungo >= 0) { val q = StreetNames.pointAt(g.route, (p.lungo + m).coerceAtMost(g.route.meters)); return Triple(q[0], q[1], q[2]) }
        if (velocita < 1.5) return Triple(p.lat, p.lon, direzione(p))
        val d = direzione(p); val a = Math.toRadians(d); return Triple(p.lat + m * cos(a) / 111320, p.lon + m * Math.sin(a) / (111320 * cos(Math.toRadians(p.lat))), d)
    }

    /** Fuori da un percorso il disegno gira insieme al telefono, senza aspettare il GPS. */
    private fun direzione(p: Posizione) = if (prova || !sensoriAccesi) p.dir else synchronized(fusione) { if (fusione.rotta >= 0 && (fusione.gira(SystemClock.elapsedRealtimeNanos() / 1e9) || fusione.ancorata || modo == "piedi")) fusione.rotta else p.dir }
    /** Il GPS non risponde, per esempio in galleria, e la posizione è calcolata. */
    var stimata by mutableStateOf(false); private set
    private fun prosegui() {
        val g = guida ?: return; val s = stato ?: return; val m = synchronized(fusione) { fusione.avanza(SystemClock.elapsedRealtimeNanos() / 1e9) }; if (stimata != fusione.stimata) stimata = fusione.stimata
        if (!stimata || !s.su) return; val v = synchronized(fusione) { fusione.velocita }; val p = StreetNames.pointAt(g.route, (s.along + m).coerceAtMost(g.route.meters - 30)); nuovaPosizione(p[0], p[1], p[2], v, 12.0)
    }

    // --- GPS ---
    val sensoriAccesi get() = memoria.attiva("sensori") && sensori.presenti
    /** Cinquanta letture al secondo durante la guida, molte meno a mappa ferma o quando si risparmia. */
    private fun regolaSensori() { if (!sensoriAccesi || guida == null && risparmia) sensori.spegni() else sensori.accendi(if (guida == null) 60_000 else if (risparmia) 40_000 else 20_000) }
    fun usaSensori(si: Boolean) { memoria.imposta("sensori", si); if (!si) synchronized(fusione) { fusione.azzera() }; if (ascolto) regolaSensori(); guida?.preciso = si && sensori.giroscopio }
    private var ascolto = false
    fun permesso() = getApplication<Application>().checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    @SuppressLint("MissingPermission")
    fun ascolta(daCapo: Boolean = false) {
        if (ascolto && !daCapo || !permesso()) return; if (ascolto) { lm.removeUpdates(this); ascolto = false }
        richiedi(); regolaSensori()
    }
    /** L'ultima volta che il telefono ha detto dove siamo, o che glielo si è chiesto. */
    private var sentito = 0L
    /**
     * Chiede la posizione al telefono. Android dimentica la richiesta se l'app è appena stata aggiornata o chiusa a forza e riaperta subito:
     * perciò, se non arriva più niente, la si ripete. Ripeterla uguale non fa ripartire il GPS.
     */
    @SuppressLint("MissingPermission")
    private fun richiedi() { sentito = SystemClock.elapsedRealtime(); if (!permesso()) return
        // in guida serve un segnale al secondo; a mappa ferma basta molto meno, e il GPS consuma
        val ogni = if (guida != null) 1000L else if (risparmia) 5000L else 2500L
        val tutti = lm.allProviders
        val scelti = listOfNotNull(if (Build.VERSION.SDK_INT >= 31 && LocationManager.FUSED_PROVIDER in tutti) LocationManager.FUSED_PROVIDER else null, LocationManager.GPS_PROVIDER.takeIf { it in tutti }, LocationManager.NETWORK_PROVIDER.takeIf { it in tutti && posizione == null })
        for (n in scelti) { try { lm.getLastKnownLocation(n)?.let { if (posizione == null) onLocationChanged(it) }; lm.requestLocationUpdates(n, ogni, 0f, this) ; ascolto = true } catch (e: Exception) { /* sensore non disponibile */ } }
    }
    /** Chi sta mostrando PartiOra adesso: lo schermo del telefono, quello dell'auto, o tutti e due. */
    var telefono = false; var auto by mutableStateOf(false)
    fun riposa() { if (guida == null && !telefono && !auto) { lm.removeUpdates(this); ascolto = false; sensori.spegni() }; viewModelScope.launch(Dispatchers.IO) { storico.metti(); diario.salva(); if (!prova) inviaKm() } }

    private var vera: Location? = null; private var contata: Location? = null
    private var ultimaPrecisa = 0L; private var ultimoGps = 0L; private var declinato = 0L
    override fun onLocationChanged(l: Location) { sentito = SystemClock.elapsedRealtime()
        // un solo sensore per volta: GPS e posizione di rete danno punti diversi e farebbero saltare l'auto avanti e indietro
        val adesso = SystemClock.elapsedRealtime(); if (l.provider == LocationManager.GPS_PROVIDER) { if (!l.hasAccuracy() || l.accuracy <= 40) ultimoGps = adesso } else if (adesso - ultimoGps < 6000) return
        vera = l; if (prova) return
        // la rete dà posizioni grossolane: si scartano se il GPS sta rispondendo
        val acc = if (l.hasAccuracy()) l.accuracy.toDouble() else 30.0; val ora = SystemClock.elapsedRealtime()
        // in galleria la rete dà punti a centinaia di metri: per qualche minuto vale di più la posizione calcolata
        if (acc <= 35) ultimaPrecisa = ora else if (ora - ultimaPrecisa < if (guida != null && stimata) 300_000 else 8000) return
        annota(l, acc); parco.posizione(l.latitude, l.longitude, if (l.hasSpeed()) l.speed.toDouble() else 0.0, acc); val primo = posizione == null
        if (ora - declinato > 600_000) { declinato = ora; sensori.luogo(l.latitude, l.longitude, l.altitude) }
        val dir = if (l.hasBearing() && !(Build.VERSION.SDK_INT >= 26 && l.hasBearingAccuracy() && l.bearingAccuracyDegrees > 45)) l.bearing.toDouble() else -1.0
        var la = 0.0; var lo = 0.0; var d = -1.0; var v = 0.0; synchronized(fusione) { fusione.libera = guida == null; fusione.erroreV = if (Build.VERSION.SDK_INT >= 26 && l.hasSpeedAccuracy()) l.speedAccuracyMetersPerSecond.toDouble().coerceIn(0.0, 1.5) else 0.0; fusione.gps(l.latitude, l.longitude, acc, if (l.hasSpeed()) l.speed.toDouble() else -1.0, dir, l.elapsedRealtimeNanos / 1e9, modo == "piedi"); la = fusione.lat; lo = fusione.lon; v = fusione.velocita; d = if (fusione.fermo || fusione.incerta()) -1.0 else fusione.rotta }
        if (stimata) stimata = false
        nuovaPosizione(la, lo, d, v, acc)
        // il segnale racconta dov'eravamo quando è stato misurato: il disegno recupera quel ritardo
        val vecchio = SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos; if (vecchio in 1..1_500_000_000L) posizione?.let { p -> posizione = Posizione(p.lat, p.lon, p.dir, p.nanos - vecchio, p.lungo) }
        if (daRiprendere != null) posizione?.let { riprendiViaggio(it) } else if (primo && meta != null && percorsi.isEmpty()) ricalcola()
    }
    /** Aggiunge al diario il tratto fatto dall'ultimo segnale buono. */
    private fun annota(l: Location, acc: Double) {
        if (acc > 35) return; val p = contata; contata = l; if (p == null) return
        val dt = (l.elapsedRealtimeNanos - p.elapsedRealtimeNanos) / 1e9; val d = Geo.dist(p.latitude, p.longitude, l.latitude, l.longitude); val v = if (l.hasSpeed()) l.speed.toDouble() else if (dt > 0) d / dt else 0.0
        if (dt < 0.5) { contata = p; return }
        // anche fermi in coda: è proprio il tempo che interessa
        if (guida != null && modo == "auto" && dt <= 15 && d <= 80 * dt) abitudini.passo(l.latitude, l.longitude, stato?.bearing ?: l.bearing.toDouble(), d, dt)
        // galleria, o telefono che per un po' non dà la posizione: la strada fatta conta lo stesso, nel viaggio e in classifica
        if (guida != null && dt > 15 && dt < 900 && d > 200 && d < 45 * dt) { ricorda(l, d * 1.03, dt, 0.0, true); diario.passo(l.latitude, l.longitude, d * 1.03, dt, d / dt, false, 0, modo == "piedi") }
        if (dt > 15 || d > 80 * dt || v < if (modo == "piedi") 0.5 else 1.5) return
        ricorda(l, d, dt, v)
        val s = stato; diario.passo(l.latitude, l.longitude, d, dt, v, s?.motorway == true, if (guida != null) s?.limit ?: 0 else 0, modo == "piedi")
    }
    private fun ricorda(l: Location, d: Double, dt: Double, v: Double, salto: Boolean = false) {
        storico.passo(l.latitude, l.longitude, d, dt, v, modo)?.let { t -> val costo = parco.chiudiViaggio(t.inizio); viewModelScope.launch(Dispatchers.IO) { storico.aggiungi(t, null, costo) } }
        if (modo != "piedi") { val s = stato; val g = guida; parco.annota(d, dt, if (g != null) s?.limit ?: 0 else 0, g != null && s != null && autostrada(g.route, s.along), salto) }
    }
    override fun onProviderDisabled(p: String) { if (p == LocationManager.GPS_PROVIDER) avviso = "Attiva la posizione del telefono." }
    override fun onProviderEnabled(p: String) {}
    @Deprecated("Deprecated in Java") override fun onStatusChanged(p: String?, s: Int, e: android.os.Bundle?) {}

    /** Prova automatica: a una svolta si tira dritto, e il percorso va rifatto. */
    fun provaSbaglia() { viewModelScope.launch {
        val r = percorsi.getOrNull(scelto) ?: return@launch; val motore = planner.offline ?: return@launch; val d = meta ?: return@launch; lavoro?.cancel(); calcola = false; fatta.azzera()
        // una svolta con una strada laterale abbastanza lunga da imboccare per errore
        val sbaglio = withContext(Dispatchers.Default) { r.maneuvers.filter { it.at > 320 && it.at < r.meters - 500 }.firstNotNullOfOrNull { m ->
            val x = StreetNames.pointAt(r, m.at - 100); val y = StreetNames.pointAt(r, m.at + 300); val q = richiesta(x[0], x[1], d).apply { heading = x[2]; suStrada = true; alternatives = 0; toLat = y[0]; toLon = y[1] }
            runCatching { motore.tratto(q) }.getOrNull()?.bivi?.filter { abs(m.at - 100 + it.at - m.at) < 12 }?.mapNotNull { b ->
                // oltre l'incrocio dopo si va avanti nella stessa direzione
                val u = b.punti.last(); val z = b.punti[b.punti.size - 2]; val g = Geo.bearing(z[0], z[1], u[0], u[1]); val w = Math.toRadians(g)
                runCatching { motore.uno(q.copy().apply { fromLat = u[0]; fromLon = u[1]; heading = g; suStrada = false; toLat = u[0] + 350 * cos(w) / 111320; toLon = u[1] + 350 * Math.sin(w) / (111320 * cos(Math.toRadians(u[0]))) }) }.getOrNull()?.let { c -> Route(b.punti + (0 until c.size()).map { doubleArrayOf(c.lat[it], c.lon[it]) }) } }?.filter { it.meters > 170 && r.vicino(StreetNames.pointAt(it, 100.0)[0], StreetNames.pointAt(it, 100.0)[1], 1e9) > 50 }?.maxByOrNull { it.meters }?.let { m.at to it } } }
        if (sbaglio == null) { android.util.Log.i("navigatore", "sbaglia: nessuna svolta adatta"); return@launch }
        val (bivio, storta) = sbaglio; inizia(r); segue = true; var at = bivio - 300
        while (at < bivio) { val p = StreetNames.pointAt(r, at); nuovaPosizione(p[0], p[1], p[2], 11.0, 5.0); at += 11; delay(1000) }
        val pronti = anticipo?.stato(bivio); at = 6.0; val t0 = SystemClock.elapsedRealtime(); var dopo = -1L
        while (at < minOf(storta.meters, 160.0)) { val p = StreetNames.pointAt(storta, at); if (guida?.route === r) nuovaPosizione(p[0], p[1], p[2], 11.0, 5.0); at += 11; for (k in 1..20) { delay(50); if (dopo < 0 && guida?.route !== r) dopo = SystemClock.elapsedRealtime() - t0 } }
        for (k in 1..100) { if (dopo >= 0) break; delay(100); if (guida?.route !== r) dopo = SystemClock.elapsedRealtime() - t0 }
        android.util.Log.i("navigatore", "sbaglia: strada nuova $dopo ms dopo l'incrocio; $pronti")
    } }

    /** Prova automatica: a metà di una strada si segnala che non si passa, e il percorso nuovo non deve più usarla. */
    fun provaChiusa() { viewModelScope.launch {
        val r = percorsi.getOrNull(scelto) ?: return@launch; lavoro?.cancel(); calcola = false; fatta.azzera(); inizia(r); segue = true; var at = 20.0
        while (at < 90) { val p = StreetNames.pointAt(r, at); nuovaPosizione(p[0], p[1], p[2], 9.0, 5.0); at += 9; delay(1000) }
        val nome = stradaDa(false); nonSiPassa(false); for (i in 0..60) { delay(500); if (guida?.route !== r) break }
        val n = guida?.route; android.util.Log.i("navigatore", "chiusa [$nome]: ${if (n === r || n == null) "percorso non rifatto" else if (planner.passabile(n, RouteRequest.Mode.AUTO)) "percorso nuovo di ${n.meters.toInt()} m, il tratto è evitato" else "il percorso nuovo ci passa ancora, avviso: $avviso"}"); memoria.chiuse = emptyList()
    } }

    /** Usata solo per le prove automatiche. */
    fun fissa(lat: Double, lon: Double) { nuovaPosizione(lat, lon, 0.0, 0.0, 5.0) }

    /** Prova automatica: un tratto senza guida, a velocità costante. */
    fun muoviti(lat: Double, lon: Double, dir: Double, v: Double) = nuovaPosizione(lat, lon, dir, v, 5.0)
    fun parla(t: String) = voci.parla(t)

    fun importa(u: Uri) { viewModelScope.launch(Dispatchers.IO) { avviso = "Copio il file…"; val r = try { zone.importa(u) } catch (e: Exception) { "Importazione non riuscita: ${e.message}" }; avviso = r; apriZone() } }
    fun importaModello(u: Uri) { viewModelScope.launch(Dispatchers.IO) { try {
        val b = getApplication<Application>().contentResolver.openInputStream(u)!!.use { it.readBytes() }
        if (b.size < 20 || String(b, 0, 4) != "glTF") { avviso = "Serve un file .glb"; return@launch }
        if (b.size > 60_000_000) { avviso = "Modello troppo pesante: massimo 60 MB"; return@launch }
        modelloMio().writeBytes(b); withContext(Dispatchers.Main) { memoria.auto = "mio"; memoria.modo = "auto"; giro++ }
    } catch (e: Exception) { avviso = "Modello non leggibile" } } }
    fun importaFoto(u: Uri) { viewModelScope.launch(Dispatchers.IO) { try { getApplication<Application>().contentResolver.openInputStream(u)!!.use { i -> foto().outputStream().use { i.copyTo(it) } }; giro++ } catch (e: Exception) { avviso = "Foto non leggibile" } } }

    override fun onCleared() { try { cm.unregisterNetworkCallback(ascoltaRete) } catch (e: Exception) { /* mai registrato */ }; diario.salva(); storico.metti(); sensori.spegni(); lm.removeUpdates(this); voci.chiudi(); GuidaService.ferma(getApplication()) }
}
