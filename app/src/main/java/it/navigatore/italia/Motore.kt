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
import it.navigatore.core.Rientro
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

/** Un percorso più rapido trovato durante il viaggio. */
class Proposta(val route: Route, val minuti: Int)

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
    private fun conta(lat: Double, lon: Double, v: Double, acc: Double) { val t = SystemClock.elapsedRealtime()
        if (primaQuando > 0 && acc < 60) { val d = Geo.dist(primaLat, primaLon, lat, lon); if (d < 2000 && (prova || v > 0.6)) fatti += d; durata += if (prova) d / Math.max(v, 0.1) else ((t - primaQuando) / 1000.0).coerceAtMost(30.0) }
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
        if (x == modo) return; memoria.modo = x; val p = posizione
        if (guida != null && !prova && p != null) { ultimoRicalcolo = SystemClock.elapsedRealtime(); lavoro?.cancel(); planner.offline?.cancel(); rifai(p.lat, p.lon, false) } else if (guida == null && meta != null) ricalcola()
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
    val stile: String get() = Stile.nome(memoria.stile, notte)
    val mostra: String get() = SULLA_MAPPA.filter { memoria.attiva("utile-${it.id}") }.joinToString { it.id } + memoria.attiva("utile-iscritti")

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
    val abitudini = Abitudini(app, memoria, amici)
    val storico = Storico(app, memoria, diario, amici, ricerca)
    /** Un viaggio passato da guardare sulla mappa. */
    var visto by mutableStateOf<Fatto?>(null)
    // foto e classifica sono facoltative: partono spente e si scelgono una per una
    var voglioFoto by mutableStateOf(false); var voglioGara by mutableIntStateOf(0)
    fun scelteFatte(accordo: Boolean = true): List<Pair<String, Any>> = (if (accordo) listOf<Pair<String, Any>>("accordo" to 1) else emptyList()) + listOf("foto" to if (voglioFoto) 1 else 0, "gara" to voglioGara, "scelte" to 1)
    /** Lenta. Un testo con quello che c'è su questo telefono e, per chi è iscritto, sul sito. */
    fun mieiDati(): String { val d = org.json.JSONObject(); val q = org.json.JSONObject(); val f = getApplication<Application>().filesDir
        q.put("luoghi", org.json.JSONArray(memoria.luoghi.filter { !it.x }.map { org.json.JSONObject().put("nome", it.n).put("indirizzo", it.d).put("tipo", it.t).put("lat", it.a).put("lon", it.o) }))
        for (n in listOf("storico", "diario")) try { q.put(n, org.json.JSONObject(File(f, "$n.json").readText())) } catch (e: Exception) { /* non c'è ancora */ }
        d.put("telefono", q); if (amici.iscritto) d.put("sito", amici.chiedi("miei_dati")); return d.toString(1) }
    fun salvaDati(u: android.net.Uri) { if (occupato) return; viewModelScope.launch { occupato = true
        avviso = try { withContext(Dispatchers.IO) { val t = mieiDati(); getApplication<Application>().contentResolver.openOutputStream(u)!!.use { it.write(t.toByteArray()) } }; "File salvato: contiene anche i tuoi luoghi, conservalo con cura" } catch (e: Exception) { e.message ?: "Non riesco a salvare il file" }
        occupato = false } }
    /** Dopo il permesso di Google: utenza sul sito, amici e preferiti. */
    fun entrato(accordo: Boolean = false) { viewModelScope.launch { occupato = true; val si = if (accordo) scelteFatte() else emptyList()
        val e = withContext(Dispatchers.IO) { try { leggiProfilo(); amici.entra(conto.gettone, si); amici.aggiorna(); inviaKm(); "" } catch (e: Exception) { e.message ?: "Accesso non riuscito" } }
        occupato = false; giro++; avviso = e.ifEmpty { "Accesso eseguito" }; sincronizza(true) } }
    fun fotoProfilo() = File(getApplication<Application>().filesDir, "profilo.jpg")
    private suspend fun leggiProfilo() { val j = try { conto.profilo() } catch (e: Exception) { return }
        val u = j.optString("picture"); if (u.startsWith("https://")) try { fotoProfilo().writeBytes(conto.foto(u.replace(Regex("=s\\d+-c$"), "=s240-c"))) } catch (e: Exception) { /* resta l'iniziale */ }
        withContext(Dispatchers.Main) { memoria.conto = j.optString("email").ifEmpty { "Account Google" }; memoria.profilo = j.optString("name"); giro++ } }
    fun esci() { viewModelScope.launch(Dispatchers.IO) { try { amici.chiedi("esci") } catch (e: Exception) { /* si esce comunque */ }; withContext(Dispatchers.Main) { amici.svuota(); conto.esci(); memoria.conto = ""; memoria.profilo = ""; fotoProfilo().delete(); giro++ } } }
    /** Esegue un'azione sulle amicizie e rilegge l'elenco. */
    fun amicizia(azione: String, msg: String, vararg d: Pair<String, Any>) { viewModelScope.launch { occupato = true
        try { withContext(Dispatchers.IO) { amici.chiedi(azione, *d); if (azione == "cancella") withContext(Dispatchers.Main) { esci() } else amici.aggiorna(); if (d.any { it.first == "gara" }) { mandati = ""; inviaKm() } }; if (msg.isNotEmpty()) avviso = msg } catch (e: CancellationException) { throw e } catch (e: Exception) { avviso = e.message ?: "Operazione non riuscita" } finally { occupato = false; giro++ } } }
    /** Le sole posizioni degli amici in viaggio, da chiedere spesso; l'elenco intero solo se è cambiato qualcosa. */
    suspend fun seguiAmici() { if (!amici.iscritto || !online) return; try { if (withContext(Dispatchers.IO) { amici.segui() }) aggiornaAmici() } catch (e: CancellationException) { throw e } catch (e: Exception) { /* si riprova al prossimo giro */ } }
    suspend fun aggiornaAmici() { if (!amici.iscritto || !online) return; try { withContext(Dispatchers.IO) { amici.aggiorna() }; giro++ } catch (e: CancellationException) { throw e } catch (e: Exception) { /* si riprova al prossimo giro */ } }
    /** Alla classifica arrivano solo i totali, mai i luoghi. */
    @Volatile private var mandati = ""
    fun inviaKm() { if (!amici.iscritto || !amici.gara) return; val m = diario.somme(true); val t = diario.somme(false); val q = diario.comuni(); val f = "${diario.meseOra()} ${m.metri} ${t.metri} ${q.size} ${amici.codice}"; if (f == mandati) return; try { amici.chiedi("km", "disp" to diario.dispositivo, "mese" to diario.meseOra(), "m_mese" to m.metri, "m_tot" to t.metri, "citta" to q.count { it.citta }, "paesi" to q.count { !it.citta }); mandati = f } catch (e: Exception) { /* si riprova alla prossima apertura */ } }

    // --- traffico: stato leggibile ---
    /** Quando è arrivato l'ultimo calcolo con il traffico, oppure zero. */
    var oraTraffico by mutableLongStateOf(0L); private set
    /** Chiede la velocità misurata adesso sulla strada più vicina. Restituisce se funziona e una frase da mostrare. */
    suspend fun provaTraffico(): Pair<Boolean, String> {
        controllaRete(); if (online && memoria.tomtom.isEmpty()) leggiBase(); val k = memoria.traffico
        if (k.isEmpty()) return false to if (memoria.attiva("traffico")) "Il sito non risponde: riprovo da solo fra poco." else "Spento."
        if (!online) return false to "Senza rete il traffico non si aggiorna."
        val p = posizione; val la = p?.lat ?: 41.8902; val lo = p?.lon ?: 12.4823; val ora = android.text.format.DateFormat.getTimeFormat(getApplication()).format(java.util.Date())
        return withContext(Dispatchers.IO) { try {
            val h = java.net.URL(String.format(java.util.Locale.ROOT, "https://api.tomtom.com/traffic/services/4/flowSegmentData/relative0/12/json?point=%.5f,%.5f&unit=KMPH&key=%s", la, lo, Uri.encode(k))).openConnection() as java.net.HttpURLConnection
            h.connectTimeout = 8000; h.readTimeout = 10000
            try { when (val c = h.responseCode) {
                200 -> { val f = org.json.JSONObject(h.inputStream.bufferedReader().use { it.readText() }).getJSONObject("flowSegmentData"); true to "Funziona. ${if (p != null) "Sulla strada più vicina a te" else "In centro a Roma"} ora si va a ${f.getInt("currentSpeed")} km/h, con strada libera a ${f.getInt("freeFlowSpeed")}. Controllato alle $ora." }
                400 -> true to "Funziona, ma qui vicino non ci sono strade con dati sul traffico. Controllato alle $ora."
                401, 403 -> false to "TomTom non accetta la chiave: va controllata sul sito."
                429 -> false to "Richieste gratuite di oggi finite: il traffico torna domani."
                else -> false to "TomTom non risponde ($c). Riprova fra poco."
            } } finally { h.disconnect() }
        } catch (e: CancellationException) { throw e } catch (e: Exception) { false to "TomTom non è raggiungibile. Riprova fra poco." } }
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
    fun togliViaggio(f: Fatto) { storico.togli(f); if (visto?.id == f.id) visto = null; viewModelScope.launch(Dispatchers.IO) { try { storico.sincronizza() } catch (e: Exception) { /* più tardi */ } } }
    fun smettiDiMostrare() { if (amici.mostrato) { val prima = spedizione; viewModelScope.launch(Dispatchers.IO) { prima?.join(); try { amici.fine() } catch (e: Exception) { /* scade da solo dopo 15 minuti */ } } } }
    var occupato by mutableStateOf(false); private set
    private fun puo() = memoria.rete == "sempre" || memoria.rete == "wifi" && aggiornamenti.wifi()
    /** Impostazioni comuni, uguali per tutti: la chiave del traffico arriva da qui. */
    private suspend fun leggiBase() = withContext(Dispatchers.IO) { try { val b = amici.chiedi("base"); val k = b.optString("tomtom"); val n = b.optString("autore"); if (n.isNotEmpty() && n != memoria.autore) withContext(Dispatchers.Main) { memoria.autore = n }; if (k != memoria.chiaveSito) withContext(Dispatchers.Main) { memoria.chiaveSito = k } } catch (e: CancellationException) { throw e } catch (e: Exception) { /* servizio facoltativo */ } }
    private var controllo: Job? = null
    /** All'apertura: aggiorna da solo app e mappe, secondo la rete scelta. */
    fun manutenzione(subito: Boolean = false) {
        aggiornamenti.rileggi()
        controllaRete(); if (!online || controllo?.isActive == true || guida != null) return
        controllo = viewModelScope.launch(Dispatchers.IO) {
            if (!subito) delay(6000)
            leggiBase(); if (memoria.tomtom.isEmpty()) { delay(20_000); leggiBase() }
            inviaKm()
            try { abitudini.scambia(); posizione?.let { p -> abitudini.zona(listOf(p.lat to p.lon)) } } catch (e: Exception) { /* il sito non risponde: si riprova alla prossima apertura */ }
            if (memoria.rete != "mai") { raccolte.aggiorna(); divieti() }
            // le attività intorno a sé, e quelle delle regioni salvate, si trovano anche senza rete
            if (memoria.rete != "mai") try { posizione?.let { ricerca.attivita.porta("", it.lat, it.lon, true) }; if (puo()) ricerca.attivita.conserva(zone.salvate(), true) } catch (e: CancellationException) { throw e } catch (e: Exception) { /* si riprova alla prossima apertura */ }
            try { storico.sincronizza() } catch (e: Exception) { /* si riprova alla prossima apertura */ }
            if (memoria.rete != "mai" && zone.daControllare()) { zone.aggiornaCatalogo(); withContext(Dispatchers.Main) { zone.automatico(memoria.rete == "sempre", if (memoria.attiva("autozona")) posizione?.let { it.lat to it.lon } else null) } }
            if (memoria.rete != "mai" && aggiornamenti.daControllare() || subito) aggiornamenti.controlla(puo(), subito)
        }
    }
    private var invio: Job? = null
    /** Salva o toglie un luogo e, se si è entrati con Google, lo invia. */
    fun luoghiCambiati() { giro++; if (conto.attivo) { invio?.cancel(); invio = viewModelScope.launch { delay(2500); sincronizza(true) } } }
    fun sincronizza(zitto: Boolean = false) { viewModelScope.launch { occupato = true
        // se l'accesso al sito è scaduto si rientra da soli, con lo stesso account Google
        if (!amici.iscritto && memoria.conto.isNotEmpty()) try { withContext(Dispatchers.IO) { amici.entra(conto.gettone); amici.aggiorna() }; giro++ } catch (e: CancellationException) { throw e } catch (e: Exception) { /* si resta senza amici, il resto funziona */ }
        try { val l = withContext(Dispatchers.IO) { if (memoria.conto.isEmpty() || memoria.profilo.isEmpty()) leggiProfilo(); conto.sincronizza(memoria.luoghi) }; memoria.luoghi = memoria.luoghi + l; if (!zitto) avviso = "Preferiti e destinazioni sincronizzati" }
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
        private fun cambia(si: Boolean) { viewModelScope.launch(Dispatchers.Main) { if (online == si) return@launch; online = si
            avviso = if (si) "Rete tornata" else if (zone.mappe().isNotEmpty()) "Senza rete: uso le mappe salvate" else "Senza rete. Per navigare lo stesso scarica le mappe offline quando torna." } }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val d = File(app.filesDir, "brouter").apply { mkdirs() }
            for (n in app.assets.list("brouter") ?: emptyArray()) { val f = File(d, n); val b = Risorse.byte(app, "brouter/$n"); if (!f.exists() || !f.readBytes().contentEquals(b)) f.writeBytes(b) }
            val mb = (app.getSystemService(ActivityManager::class.java).largeMemoryClass / 2).coerceIn(96, 320)
            planner.offline = OfflineRouter(zone.cartella, d, mb); planner.ztl = ricerca; planner.strade = abitudini.strade
            launch { raccolte.apri(); divieti(); abitudini.apri() }; launch { storico.apri(); storico.controlla()?.let { storico.aggiungi(it, null) } }
            withContext(Dispatchers.Main) { zone.aggiorna() }
            apriZone()
        }
        controllaRete(); try { cm.registerDefaultNetworkCallback(ascoltaRete) } catch (e: Exception) { /* resta il controllo a richiesta */ }
        Periodico.programma(app)
        viewModelScope.launch { leggiBatteria(); while (isActive) { delay(30_000); minuto++; leggiBatteria(); if (ascolto) regolaSensori(); if (!prova) storico.controlla()?.let { t -> launch(Dispatchers.IO) { storico.aggiungi(t, null); try { storico.sincronizza() } catch (e: Exception) { /* alla prossima apertura */ } } } } }
    }

    fun controllaRete() { online = cm.getNetworkCapabilities(cm.activeNetwork)?.let { it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) } == true }

    fun apriZone() { viewModelScope.launch(Dispatchers.IO) { ricerca.apri(zone.indici()); planner.names = StreetNames(zone.mappe().mapNotNull { try { PmTiles(it) } catch (e: Exception) { null } }) } }

    fun stileMappa() = Stile.crea(getApplication(), stile, zone.mappe(), online, memoria.tomtom, memoria.attiva("traffico"), modo == "piedi", raccolte.benzinai.isNotEmpty(), raccolte.farmacie.isNotEmpty(), ricerca.attivita.pronto, risparmia, memoria::attiva)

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
        val x = posizione ?: return; ultimoRicalcolo = SystemClock.elapsedRealtime(); lavoro?.cancel(); planner.offline?.cancel(); rifai(x.lat, x.lon, false)
    }
    fun riapri(c: DoubleArray) { memoria.chiuse = memoria.chiuse.filterNot { it.second.contentEquals(c) }; divieti(); if (amici.iscritto) viewModelScope.launch(Dispatchers.IO) { try { amici.chiedi("riapri", "lat" to c[0], "lon" to c[1]) } catch (e: Exception) { /* pazienza */ } } }

    // --- itinerari ---
    private val modoPercorso get() = when (modo) { "moto" -> RouteRequest.Mode.MOTO; "piedi" -> RouteRequest.Mode.PIEDI; else -> RouteRequest.Mode.AUTO }
    private fun richiesta(lat: Double, lon: Double, a: Luogo) = RouteRequest().apply {
        mode = modoPercorso
        fromLat = lat; fromLon = lon; toLat = a.lat; toLon = a.lon
        avoidTolls = memoria.attiva("caselli"); avoidMotorways = memoria.attiva("autostrade"); avoidFerries = memoria.attiva("traghetti"); scenic = memoria.attiva("panoramiche"); avoidZtl = memoria.attiva("ztl"); unpaved = memoria.sterrate
        if (velocita > 2 && partenza == null) heading = posizione?.dir ?: -1.0
    }

    fun vaiA(l: Luogo) {
        if (guida != null) { avviso = "Per cambiare destinazione termina prima la guida."; return }
        visto = null; meta = l; percorsi = emptyList(); errore = ""; meteo = ""; giro++
        if (l.tipo.startsWith(Attivita.INDICATIVO)) { // dell'attività si conosce solo il centro della via o del paese
            lavoro?.cancel(); controllaRete(); calcola = true; val si = online; val chiave = memoria.tomtom
            viewModelScope.launch { val x = if (!si) null else withContext(Dispatchers.IO) { try { ricerca.esatta(l, chiave) } catch (e: Exception) { null } }; if (meta !== l || guida != null) return@launch
                calcola = false; if (x == null) avviso = "Posizione indicativa: controlla l'indirizzo quando sei vicino"; vaiA(x ?: l.copy(tipo = "")) }
            return
        }
        if (l.nome != "Punto sulla mappa") { memoria.ricorda(l); luoghiCambiati() }
        ricalcola()
    }

    fun ricalcola() {
        val a = meta ?: return; val p = partenza?.let { Posizione(it.lat, it.lon, 0.0, System.nanoTime()) } ?: posizione
        if (p == null) { errore = "Serve la tua posizione: consenti la localizzazione e attendi il segnale GPS."; return }
        lavoro?.cancel(); planner.offline?.cancel()
        controllaRete(); planner.tomtomKey = memoria.traffico; divieti(); planner.onlyOffline = memoria.attiva("offline")
        calcola = true; errore = ""; meteo = ""; percorsi = emptyList(); giro++
        lavoro = viewModelScope.launch {
            try {
                val t0 = SystemClock.elapsedRealtime()
                // quello che gli iscritti sanno delle zone da attraversare: se il sito tarda si va avanti senza
                if (online && modo == "auto") { val z = launch(Dispatchers.IO) { try { abitudini.zona((0..6).map { k -> (p.lat + (a.lat - p.lat) * k / 6) to (p.lon + (a.lon - p.lon) * k / 6) }) } catch (e: Exception) { /* facoltativo */ } }; kotlinx.coroutines.withTimeoutOrNull(2500) { z.join() } }
                val q = richiesta(p.lat, p.lon, a); val questo = coroutineContext[Job]
                // senza rete il percorso migliore compare appena trovato; le alternative si aggiungono dopo
                q.prima = java.util.function.Consumer { x -> viewModelScope.launch { if (lavoro === questo && calcola && guida == null && meta === a) { percorsi = listOf(x); fonte = "OFFLINE"; scelto = 0; giro++ } } }
                val r = withContext(Dispatchers.Default) { planner.plan(q, online) }
                if (guida != null) return@launch // si è già partiti con il primo percorso
                android.util.Log.i("navigatore", "percorso ${r.source}: ${r.routes.joinToString { "${(it.meters / 1000).toInt()} km ${(it.seconds / 60).toInt()} min ${it.via}" }} calcolato in ${SystemClock.elapsedRealtime() - t0} ms")
                percorsi = r.routes; fonte = r.source; if (r.source == "TRAFFICO") oraTraffico = System.currentTimeMillis(); scelto = r.routes.indexOfFirst { it.label == "Più veloce" }.coerceAtLeast(0); meteo = r.warning; giro++
                if (online && memoria.attiva("meteo")) launch(Dispatchers.IO) { try { Meteo.check(r.routes[0], System.currentTimeMillis()).takeIf { it.isNotEmpty() }?.let { meteo = listOf(meteo, it).filter(String::isNotEmpty).joinToString(" ") } } catch (e: Exception) { /* facoltativo */ } }
            } catch (e: CancellationException) { throw e } catch (e: Throwable) { errore = e.message ?: "Percorso non trovato" } finally { if (lavoro === coroutineContext[Job]) calcola = false }
        }
    }

    fun scegli(i: Int) { scelto = i; giro++ }
    fun chiudiItinerari() { partenza = null; lavoro?.cancel(); planner.offline?.cancel(); meta = null; percorsi = emptyList(); calcola = false; errore = ""; giro++ }

    /** Tocco sulla mappa: sceglie l'alternativa più vicina. */
    fun toccaMappa(lat: Double, lon: Double) {
        if (guida != null || percorsi.size < 2) return
        val d = percorsi.mapIndexed { i, r -> i to (1 until r.size()).minOf { Geo.project(lat, lon, r.lat[it - 1], r.lon[it - 1], r.lat[it], r.lon[it])[1] } }.filter { it.first != scelto }.minBy { it.second }
        if (d.second < percorsi[0].meters / 25) scegli(d.first)
    }

    // --- navigazione ---
    fun parti(simulata: Boolean) {
        val r = percorsi.getOrNull(scelto) ?: return; if (!simulata) viewModelScope.launch(Dispatchers.IO) { inviaKm() }
        lavoro?.cancel(); planner.offline?.cancel(); calcola = false
        fatti = 0.0; durata = 0.0; primaQuando = 0L
        fatta.azzera(); aPiedi = null; inizia(r); segue = true; prova = simulata; ultimoRicalcolo = SystemClock.elapsedRealtime()
        if (simulata) finta = viewModelScope.launch {
            var at = 0.0
            while (isActive) {
                val g = guida ?: break; val s = stato; val seg = (1 until g.route.size()).firstOrNull { g.route.cum[it] >= at } ?: break
                val v = if (modo == "piedi") 1.4 else ((g.route.limit[seg].toInt().takeIf { it > 0 } ?: 50) / 3.6).coerceAtMost(if ((s?.toNext ?: 999.0) < 60) 9.0 else 36.0)
                at += v * rapidita; val p = StreetNames.pointAt(g.route, at.coerceAtMost(g.route.meters)); nuovaPosizione(p[0], p[1], p[2], v, 5.0); delay(1000)
            }
        } else { sottofondo(memoria.attiva("sottofondo")); diario.viaggio(); ascolta(true) }
        rivedi = viewModelScope.launch { launch { if (!simulata) while (isActive) { delay(1000); prosegui() } }; while (isActive) { delay(240_000); cercaMeglio() } }
        posizione?.let { if (!simulata) nuovaPosizione(it.lat, it.lon, it.dir, velocita, 10.0) }
    }

    // --- comandi a voce ---
    /** Solo per la prova automatica: apre subito il pannello di voce e musica. */
    var apriAudio = false
    val orecchio = Orecchio(app); var chiediChiusa by mutableStateOf(false); var esempi by mutableStateOf(false); var zoomDetto by mutableIntStateOf(0)
    /** L'ultima risposta a un comando. */
    var detto = ""; private set
    private fun dico(t: String) { detto = t; avviso = t; voci.rispondi(t) }
    fun microfono() { if (orecchio.testo != null) { orecchio.basta(); return }; voci.zitto(); controllaRete(); orecchio.ascolta(online, { avviso = it }) { t -> android.util.Log.i("navigatore", "comando: ${Comandi.capisci(t).az}"); esegui(Comandi.capisci(t)) } }
    fun viaDetta() = listOf(via.first, via.second).filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { if (guida != null) stradaDa(false) else "" }
    fun esegui(c: Comando) { val inGuida = guida != null; val nessuno = "Non c'è nessun percorso in corso"
        when (c.az) {
            "aiuto" -> esempi = true
            "ferma" -> if (inGuida) { termina(); dico("Percorso fermato") } else if (meta != null) { chiudiItinerari(); dico("Va bene, annullato") } else dico(nessuno)
            "parti" -> if (inGuida) dico("La guida è già partita") else if (percorsi.isNotEmpty()) { voci.zitto(); parti(partenza != null) } else dico(if (calcola) "Sto ancora calcolando il percorso" else "Dimmi prima dove vuoi andare")
            "voce" -> { memoria.imposta("voce", c.si); if (c.si) dico("Voce attivata") else { voci.zitto(); avviso = "Voce spenta" } }
            "dove" -> { val p = posizione; val v = viaDetta(); viewModelScope.launch { val n = if (p == null) "" else withContext(Dispatchers.IO) { diario.nomeComune(p.lat, p.lon) }; val a = if (n.startsWith("A")) "ad" else "a"; dico(if (p == null) "Non ho ancora la tua posizione" else if (v.isNotEmpty()) "Sei in $v" + (if (n.isEmpty()) "" else ", $a $n") else if (n.isNotEmpty()) "Sei $a $n" else "Qui non conosco il nome della via") } }
            "quanto" -> { val s = stato; val r = percorsi.getOrNull(scelto); dico(if (inGuida && s != null) "Mancano ${NavEngine.shortDistance(s.remainingMeters)}. Arrivo alle ${java.text.SimpleDateFormat("H:mm", java.util.Locale.ITALY).format(java.util.Date(System.currentTimeMillis() + (s.remainingSeconds * 1000).toLong()))}" else if (r != null) "${NavEngine.shortDistance(r.meters)}, ${NavEngine.shortTime(r.seconds)}" else nessuno) }
            "velox" -> if (inGuida) segnala() else dico("Puoi segnalare mentre la guida è attiva")
            "chiusa" -> if (inGuida) chiediChiusa = true else dico("Puoi segnalare mentre la guida è attiva")
            "mezzo" -> { cambiaMezzo(c.k); dico(when (c.k) { "moto" -> "Modalità moto"; "piedi" -> "Modalità a piedi"; else -> "Modalità auto" }) }
            "zoom" -> zoomDetto = c.d
            "vicini" -> { val u = UTILI.find { it.id == c.k } ?: return; if (!c.si) { if (inGuida) dico("Ferma prima il percorso, oppure di' portami al più vicino") else { if (meta != null) chiudiItinerari(); apriVicini = c.k }; return }
                val p = posizione; if (p == null) { dico("Non ho ancora la tua posizione"); return }; avviso = "Cerco il più vicino…"
                viewModelScope.launch { val l = try { vicini(u).minByOrNull { Geo.dist(p.lat, p.lon, it.lat, it.lon) } } catch (e: CancellationException) { throw e } catch (e: Exception) { null }; if (l != null) verso(l) else dico("Non ho trovato niente qui vicino") } }
            "vai", "cerca" -> { if (c.a == "casa" || c.a == "lavoro") { val x = memoria.preferiti.find { it.t == c.a }; if (x != null) verso(x.luogo()) else dico("Non hai ancora salvato ${if (c.a == "casa") "Casa" else "Lavoro"}. Cerca l'indirizzo e tocca la stella."); return }
                if (c.az == "cerca" && inGuida) { dico("Per cambiare destinazione di': portami a, e il nome del posto"); return }
                if (c.az == "cerca") { if (meta != null) chiudiItinerari(); cercaTesto = c.a; return }
                avviso = "Cerco ${c.a}…"; val p = posizione
                viewModelScope.launch { var l = emptyList<Luogo>(); try { kotlinx.coroutines.withTimeoutOrNull(12_000) { ricerca.suggerisci(c.a, p?.lat ?: 42.5, p?.lon ?: 12.5, memoria.preferiti + memoria.recenti, memoria.tomtom, { controllaRete(); online }, {}) { l = it } } } catch (e: CancellationException) { throw e } catch (e: Exception) { /* si usa quello che è arrivato */ }
                    val x = l.firstOrNull(); if (x == null) dico("Non ho trovato ${c.a}") else if (Attivita.somiglia(c.a, x.nome + " " + x.dove)) verso(x) else if (guida != null) dico("Non sono sicuro di aver capito. Ho trovato ${x.nome}. Fermati e scegli dall'elenco.") else { cercaTesto = c.a; dico("Ho trovato questi: tocca quello giusto") } } }
        } }
    /** Destinazione detta a voce: a guida attiva si cambia percorso e si riparte, altrimenti si mostra e si aspetta "parti". */
    private fun verso(l: Luogo) { val inGuida = guida != null && !prova; if (guida != null) termina(); vaiA(l); viewModelScope.launch { delay(300); var n = 0; while (n++ < 240 && percorsi.isEmpty() && errore.isEmpty() && meta != null) delay(250); val r = percorsi.getOrNull(scelto)
        if (r == null) { if (meta != null) dico("Non trovo un percorso per ${l.nome}") } else if (inGuida) { parti(false); dico("Nuova destinazione: ${l.nome}") } else dico("${l.nome}, ${NavEngine.shortTime(r.seconds)}. Tocca Parti, oppure dillo al microfono.") } }

    /** Con il servizio attivo la guida continua a schermo spento o dietro un'altra app. */
    fun sottofondo(si: Boolean) { if (guida == null || prova) return; if (si) GuidaService.avvia(getApplication()) else GuidaService.ferma(getApplication()) }
    private var giratoAlle = 0L
    private fun inizia(r: Route) {
        rinnova = true
        val gia = guida != null; guida = NavEngine(r, richiesta(0.0, 0.0, meta!!).mode).apply { if (gia) ripresa(); preciso = sensoriAccesi && sensori.giroscopio }; proposta = null; veloxDetti = HashSet(); allerta = null; area = null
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
    private fun controlli(lungo: Double, v: Double, autostrada: Boolean) {
        val k = veloxLungo.indexOfFirst { it > lungo }; val d = if (k >= 0) veloxLungo[k] - lungo else 1e9
        val b = mobiliLungo.firstOrNull { it.first > lungo }; val db = if (b != null) b.first - lungo else 1e9; val vede = maxOf(800.0, v * 30); val dice = maxOf(300.0, v * 20)
        allerta = if (minOf(d, db) >= vede) null else if (db < d) Allerta(true, db.toInt(), 0) else Allerta(false, d.toInt(), veloxLimiti.getOrElse(k) { 0 })
        if (d < dice && veloxDetti.add(k)) allarma("Autovelox tra ${NavEngine.distance(d)}." + if (veloxLimiti[k] > 0) " Limite ${veloxLimiti[k]}." else "")
        if (b != null && db < dice && mobiliDetti.add(b.second.id)) allarma("Autovelox mobile segnalato tra ${NavEngine.distance(db)}.")
        mobiliLungo.lastOrNull { it.first < lungo - 40 && it.first > lungo - 600 }?.let { (_, s) -> if (!prova && amici.iscritto && s.id in mobiliDetti && mobiliChiesti.add(s.id)) { ancora = s; viewModelScope.launch { delay(15_000); if (ancora === s) ancora = null } } }
        area = if (!autostrada) null else areeLungo.firstOrNull { it.first > lungo + 100 }?.let { (at, n, b2) -> val c = memoria.carburante; Area(n, (at - lungo).toInt(), if (b2 != null && b2.prezzi[c] > 0) CARBURANTI[c] + " " + euro(b2.prezzi[c]) else "") }
        if (!prova && SystemClock.elapsedRealtime() - ultimiMobili > 150_000) cercaMobili()
    }

    fun termina(arrivato: Boolean = false) {
        smettiDiMostrare(); finta?.cancel(); rivedi?.cancel(); lavoro?.cancel(); migliora?.cancel(); prepara?.cancel(); sospetto = null; planner.offline?.cancel()
        // l'auto non arriva fino alla porta: si propone di finire a piedi
        val fine = guida?.route; aPiedi = if (arrivato && modo != "piedi" && fine != null) meta?.takeIf { Geo.dist(fine.lat.last(), fine.lon.last(), it.lat, it.lon) > 70 } else null; fatta.azzera()
        if (arrivato && modo != "piedi" && !prova) posizione?.let { memoria.sosta = Luogo("Dove ho parcheggiato", meta?.nome?.let { n -> "Vicino a $n" } ?: "", it.lat, it.lon) }
        if (!arrivato) voci.zitto()
        val dove = meta; stimata = false; val finta2 = prova; partenza = null; rapidita = 1; viewModelScope.launch(Dispatchers.IO) { diario.salva(); if (!finta2) inviaKm(); if (!finta2) { if (arrivato) storico.chiudi()?.let { storico.aggiungi(it, dove); try { storico.sincronizza() } catch (e: Exception) { /* più tardi */ } } else storico.metti(); abitudini.fine() }; if (!finta2 && online) try { abitudini.scambia() } catch (e: Exception) { /* resta in attesa */ } }
        if (finta2) vera?.let { v -> viewModelScope.launch { velocita = 0.0; posizione = Posizione(v.latitude, v.longitude, 0.0, System.nanoTime()) } }
        guida = null; stato = null; proposta = null; meta = null; percorsi = emptyList(); velox = emptyList(); mobili = emptyList(); allerta = null; area = null; ancora = null; prova = false; calcola = false; giro++
        GuidaService.ferma(getApplication()); if (ascolto) ascolta(true)
    }

    private suspend fun cercaMeglio() {
        val g = guida ?: return; val a = meta ?: return; val p = posizione ?: return; val s = stato ?: return
        controllaRete(); if (!online || memoria.traffico.isEmpty() || s.remainingMeters < 3000) return
        try {
            val r = withContext(Dispatchers.Default) { planner.plan(richiesta(p.lat, p.lon, a), true) }
            if (r.source != "TRAFFICO" || guida !== g) return
            oraTraffico = System.currentTimeMillis()
            val uguale = r.routes.maxBy { it.overlap(g.route) }; val meglio = r.routes.minBy { it.seconds }
            if (uguale.overlap(g.route) > 0.85) {
                if (meglio !== uguale && meglio.seconds + 120 < uguale.seconds) { val m = ((uguale.seconds - meglio.seconds) / 60).toInt(); proposta = Proposta(meglio, m); parla("C'è traffico. Un'altra strada fa risparmiare $m minuti.") }
            } else if (meglio.seconds + 120 < s.remainingSeconds) proposta = Proposta(meglio, ((s.remainingSeconds - meglio.seconds) / 60).toInt())
        } catch (e: Exception) { /* si riprova al prossimo controllo */ }
    }

    fun rispondi(si: Boolean) { val p = proposta ?: return; proposta = null; if (si) { percorsi = listOf(p.route); scelto = 0; inizia(p.route) } }

    private fun fuoriStrada(lat: Double, lon: Double) {
        val ora = SystemClock.elapsedRealtime(); if (calcola || ora - ultimoRicalcolo < 4000) return
        ultimoRicalcolo = ora; rifai(lat, lon, true)
    }

    private var migliora: Job? = null
    /**
     * Nuovo percorso durante la guida. Se si è solo sbagliata strada, il telefono cerca subito come rientrare sul percorso di prima
     * mentre la rete rifà il calcolo con il traffico: vale quello che arriva in tempo, e se poi l'altro è migliore si cambia.
     */
    private fun rifai(lat: Double, lon: Double, rientra: Boolean) {
        val a = meta ?: return; val vecchia = guida?.route; val fatto = stato?.along ?: 0.0; val t0 = SystemClock.elapsedRealtime()
        calcola = true; rientrando = rientra; migliora?.cancel(); val gia = sospetto.takeIf { rientra }; sospetto = null; if (gia == null) planner.offline?.cancel(); controllaRete(); val restava = stato?.remainingSeconds ?: 0.0
        planner.tomtomKey = memoria.traffico; divieti(); planner.onlyOffline = memoria.attiva("offline")
        val q = richiesta(lat, lon, a).apply { alternatives = 0; attesa = 6000 }; val motore = planner.offline; val inRete = online && !planner.onlyOffline
        val casa = if (rientra && vecchia != null && motore != null && motore.covers(lat, lon)) viewModelScope.async(Dispatchers.Default) { runCatching {
            // il calcolo cominciato al primo sospetto va bene se passa ancora da qui
            (if (gia != null) try { gia.await() } catch (e: CancellationException) { ensureActive(); null } else null)?.takeIf { it.vicino(lat, lon, 700.0) < 20 } ?: Rientro.cerca(planner, vecchia, fatto, q)
        } } else null
        val rete = if (inRete) viewModelScope.async(Dispatchers.Default) { runCatching { planner.plan(q, true) } } else null
        fun usa(r: Route, da: String, come: String) { percorsi = listOf(r); fonte = da; scelto = 0; inizia(r); annuncia(r); android.util.Log.i("navigatore", "ricalcolo $come in ${SystemClock.elapsedRealtime() - t0} ms, ${r.meters.toInt()} m") }
        lavoro = viewModelScope.launch {
            try {
                // vale il primo che arriva: il rientro se riporta quasi subito sul percorso di prima, altrimenti il calcolo nuovo con il traffico
                var pronto: it.navigatore.core.Planner.Result? = null; var subito: Route? = null
                kotlinx.coroutines.withTimeoutOrNull(if (casa != null) 2000L else 40_000L) {
                    var c = casa; var n = rete
                    while (c != null || n != null) {
                        kotlinx.coroutines.selects.select<Unit> { c?.onAwait?.invoke { subito = it.getOrNull(); c = null }; n?.onAwait?.invoke { pronto = it.getOrNull(); n = null } }
                        if (pronto != null || (subito?.seconds ?: 1e9) < restava + 60) break
                    }
                }
                if (guida == null) return@launch
                val vicino = subito; if (vicino != null && vicino.seconds < restava + 60) { rete?.cancel(); usa(vicino, fonte, "di rientro"); return@launch }
                if (pronto != null) { val x = pronto!!; usa(x.routes[0], x.source, "in rete"); if (x.warning.startsWith("Attenzione: il percorso passa") || x.warning.contains("Torna indietro")) avviso = x.warning; return@launch }
                val corto = casa?.await()?.getOrNull(); if (guida == null) return@launch
                if (corto != null) { usa(corto, fonte, "di rientro")
                    // il rientro va bene subito; intanto si guarda se conviene un'altra strada
                    confronta(corto, restava, q, rete); return@launch }
                val r = withContext(Dispatchers.Default) { planner.plan(q, false) }; if (guida != null) usa(r.routes[0], r.source, "completo")
            } catch (e: CancellationException) { throw e } catch (e: Throwable) { avviso = e.message ?: "Ricalcolo non riuscito" } finally { if (lavoro === coroutineContext[Job]) calcola = false }
        }
    }

    private var annunciato = 0L
    /** Il percorso è cambiato: si scrive sempre, a voce una volta ogni tanto. */
    private fun annuncia(r: Route) { val t = SystemClock.elapsedRealtime(); if (annunciato == 0L || t - annunciato > 20_000) { annunciato = t; parla("Ricalcolo il percorso.") }
        avviso = "Nuovo percorso: arrivo alle " + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, java.util.Locale.ITALY).format(java.util.Date(System.currentTimeMillis() + (r.seconds * 1000).toLong())) }
    /** Il rientro va bene subito; intanto, se fa perdere tempo, si guarda se conviene un'altra strada. */
    private fun confronta(corto: Route, prima: Double, q: RouteRequest, rete: kotlinx.coroutines.Deferred<Result<it.navigatore.core.Planner.Result>>?) {
        if (rete == null && corto.seconds < prima + 90) return // si è rientrati quasi senza perdere tempo: inutile consumare batteria
        migliora = viewModelScope.launch { val r = (if (rete != null) rete.await().getOrNull() else null) ?: withContext(Dispatchers.Default) { runCatching { planner.plan(q, online && !planner.onlyOffline) }.getOrNull() }
            val n = r?.routes?.firstOrNull() ?: return@launch; val p = posizione ?: return@launch
            if (guida?.route === corto && n.seconds + maxOf(45.0, prima * 0.04) < corto.seconds && n.vicino(p.lat, p.lon, 1500.0) < 25) { percorsi = listOf(n); fonte = r.source; scelto = 0; inizia(n); android.util.Log.i("navigatore", "ricalcolo migliore, ${n.meters.toInt()} m") } }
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
    /** Si è entrati in una strada sbagliata già prevista: la via per riprendere il percorso c'è già. */
    private fun riprendi(r: Route, lat: Double, lon: Double, restava: Double) {
        val a = meta ?: return; lavoro?.cancel(); migliora?.cancel(); sospetto = null; calcola = false; ultimoRicalcolo = SystemClock.elapsedRealtime()
        percorsi = listOf(r); scelto = 0; inizia(r); annuncia(r); android.util.Log.i("navigatore", "ricalcolo già pronto in 0 ms, ${r.meters.toInt()} m")
        if (r.seconds > restava + 60) { controllaRete(); planner.tomtomKey = memoria.traffico; confronta(r, restava, richiesta(lat, lon, a).apply { alternatives = 0; attesa = 6000 }, null) }
    }

    private fun nuovaPosizione(lat: Double, lon: Double, dir: Double, v: Double, acc: Double) {
        velocita = v
        val g = guida
        if (g == null) { posizione = Posizione(lat, lon, if (dir >= 0) dir else posizione?.dir ?: 0.0, System.nanoTime()); return }
        val s = g.update(lat, lon, dir, v, acc)
        if (!prova && (!calcola || rientrando)) anticipo?.sbagliata(g.route, lat, lon, dir, v, acc, s.along, g.preciso)?.let { r -> riprendi(r, lat, lon, s.remainingSeconds); nuovaPosizione(lat, lon, dir, v, acc); return }
        stato = s
        posizione = Posizione(s.lat, s.lon, s.bearing, System.nanoTime(), if (s.su) s.along else -1.0)
        if (s.su) fatta.lungo(g.route, s.along) else fatta.fuori(lat, lon); conta(s.lat, s.lon, v, acc)
        // chi non può girarsi subito non deve sentirselo ripetere a ogni ricalcolo
        s.say?.let { t -> val ora = SystemClock.elapsedRealtime(); if (!t.startsWith("Appena puoi")) parla(t) else if (ora - giratoAlle > 30_000) { giratoAlle = ora; parla(t) } }; mostraViaggio(s, v)
        controlli(s.along, v, s.motorway)
        if (memoria.attiva("limiti") && s.limit > 0 && v * 3.6 > s.limit + 7) { val t = SystemClock.elapsedRealtime(); if (t - oltre > 60_000) { oltre = t; parla("Limite ${s.limit}.") } }
        if (s.arrived) { if (!prova) meta?.let { l -> viewModelScope.launch(Dispatchers.IO) { abitudini.visita(l) } }; avviso = "Sei arrivato a destinazione"; termina(true); return }
        if (s.offRoute && !prova) fuoriStrada(lat, lon) else if (s.su) { if (!calcola) sospetto = null } else if (!prova && !calcola && sospetto == null && dir >= 0 && v > 3) {
            val motore = planner.offline; val a = meta; if (motore != null && a != null && motore.covers(lat, lon)) { val q = richiesta(lat, lon, a).apply { alternatives = 0; heading = dir }; val fatto = s.along
                sospetto = viewModelScope.async(Dispatchers.Default) { runCatching { Rientro.cerca(planner, g.route, fatto, q) }.getOrNull() } }
        }
        s.next?.let { n -> if (!prova && memoria.attiva("sottofondo")) GuidaService.scrivi(getApplication(), NavEngine.shortDistance(s.toNext) + ", " + n.phrase(), "Arrivo tra " + NavEngine.shortTime(s.remainingSeconds)) }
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
    private fun direzione(p: Posizione) = if (prova || !sensoriAccesi) p.dir else synchronized(fusione) { if (fusione.rotta >= 0 && (fusione.gira(SystemClock.elapsedRealtimeNanos() / 1e9) || modo == "piedi")) fusione.rotta else p.dir }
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
        // in guida serve un segnale al secondo; a mappa ferma basta molto meno, e il GPS consuma
        val ogni = if (guida != null) 1000L else if (risparmia) 5000L else 2500L
        val tutti = lm.allProviders
        val scelti = listOfNotNull(if (Build.VERSION.SDK_INT >= 31 && LocationManager.FUSED_PROVIDER in tutti) LocationManager.FUSED_PROVIDER else null, LocationManager.GPS_PROVIDER.takeIf { it in tutti }, LocationManager.NETWORK_PROVIDER.takeIf { it in tutti && posizione == null })
        for (n in scelti) { try { lm.getLastKnownLocation(n)?.let { if (posizione == null) onLocationChanged(it) }; lm.requestLocationUpdates(n, ogni, 0f, this) ; ascolto = true } catch (e: Exception) { /* sensore non disponibile */ } }
        regolaSensori()
    }
    fun riposa() { if (guida == null) { lm.removeUpdates(this); ascolto = false; sensori.spegni() }; viewModelScope.launch(Dispatchers.IO) { storico.metti(); diario.salva(); if (!prova) inviaKm() } }

    private var vera: Location? = null; private var contata: Location? = null
    private var ultimaPrecisa = 0L; private var ultimoGps = 0L; private var declinato = 0L
    override fun onLocationChanged(l: Location) {
        // un solo sensore per volta: GPS e posizione di rete danno punti diversi e farebbero saltare l'auto avanti e indietro
        val adesso = SystemClock.elapsedRealtime(); if (l.provider == LocationManager.GPS_PROVIDER) { if (!l.hasAccuracy() || l.accuracy <= 40) ultimoGps = adesso } else if (adesso - ultimoGps < 6000) return
        vera = l; if (prova) return
        // la rete dà posizioni grossolane: si scartano se il GPS sta rispondendo
        val acc = if (l.hasAccuracy()) l.accuracy.toDouble() else 30.0; val ora = SystemClock.elapsedRealtime()
        // in galleria la rete dà punti a centinaia di metri: per qualche minuto vale di più la posizione calcolata
        if (acc <= 35) ultimaPrecisa = ora else if (ora - ultimaPrecisa < if (guida != null && stimata) 300_000 else 8000) return
        annota(l, acc); val primo = posizione == null
        if (ora - declinato > 600_000) { declinato = ora; sensori.luogo(l.latitude, l.longitude, l.altitude) }
        val dir = if (l.hasBearing() && !(Build.VERSION.SDK_INT >= 26 && l.hasBearingAccuracy() && l.bearingAccuracyDegrees > 45)) l.bearing.toDouble() else -1.0
        var la = 0.0; var lo = 0.0; var d = -1.0; var v = 0.0; synchronized(fusione) { fusione.gps(l.latitude, l.longitude, acc, if (l.hasSpeed()) l.speed.toDouble() else -1.0, dir, l.elapsedRealtimeNanos / 1e9, modo == "piedi"); la = fusione.lat; lo = fusione.lon; v = fusione.velocita; d = if (fusione.fermo || fusione.incerta()) -1.0 else fusione.rotta }
        if (stimata) stimata = false
        nuovaPosizione(la, lo, d, v, acc)
        // il segnale racconta dov'eravamo quando è stato misurato: il disegno recupera quel ritardo
        val vecchio = SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos; if (vecchio in 1..1_500_000_000L) posizione?.let { p -> posizione = Posizione(p.lat, p.lon, p.dir, p.nanos - vecchio, p.lungo) }
        if (primo && meta != null && percorsi.isEmpty()) ricalcola()
    }
    /** Aggiunge al diario il tratto fatto dall'ultimo segnale buono. */
    private fun annota(l: Location, acc: Double) {
        if (acc > 35) return; val p = contata; contata = l; if (p == null) return
        val dt = (l.elapsedRealtimeNanos - p.elapsedRealtimeNanos) / 1e9; val d = Geo.dist(p.latitude, p.longitude, l.latitude, l.longitude); val v = if (l.hasSpeed()) l.speed.toDouble() else if (dt > 0) d / dt else 0.0
        if (dt < 0.5) { contata = p; return }
        // anche fermi in coda: è proprio il tempo che interessa
        if (guida != null && modo == "auto" && dt <= 15 && d <= 80 * dt) abitudini.passo(l.latitude, l.longitude, stato?.bearing ?: l.bearing.toDouble(), d, dt)
        // galleria, o telefono che per un po' non dà la posizione: la strada fatta conta lo stesso, nel viaggio e in classifica
        if (guida != null && dt > 15 && dt < 900 && d > 200 && d < 45 * dt) { ricorda(l, d * 1.03, dt, 0.0); diario.passo(l.latitude, l.longitude, d * 1.03, dt, d / dt, false, 0, modo == "piedi") }
        if (dt > 15 || d > 80 * dt || v < if (modo == "piedi") 0.5 else 1.5) return
        ricorda(l, d, dt, v)
        val s = stato; diario.passo(l.latitude, l.longitude, d, dt, v, s?.motorway == true, if (guida != null) s?.limit ?: 0 else 0, modo == "piedi")
    }
    private fun ricorda(l: Location, d: Double, dt: Double, v: Double) { storico.passo(l.latitude, l.longitude, d, dt, v, modo)?.let { t -> viewModelScope.launch(Dispatchers.IO) { storico.aggiungi(t, null) } } }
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
