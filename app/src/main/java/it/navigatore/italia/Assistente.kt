package it.navigatore.italia

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import it.navigatore.core.Aperture
import it.navigatore.core.Coda
import it.navigatore.core.Comandi
import it.navigatore.core.Geo
import it.navigatore.core.Itinerari
import it.navigatore.core.Maneuver
import it.navigatore.core.NavEngine
import it.navigatore.core.Punti
import it.navigatore.core.Tornanti
import it.navigatore.core.Veicoli
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * L'assistente a voce: ascolta una frase, la fa eseguire e risponde. Prima di cambiare strada chiede, e senza risposta non cambia niente.
 * Si accende solo con il tasto microfono. Le parole le trasforma in testo il servizio del telefono: da qui non parte né la posizione né altro. Stesse regole della pagina web (assistente.js).
 */
class Assistente(private val app: Application, private val m: Motore) {
    class Tasto(val testo: String, val si: Boolean = false, val fai: () -> Unit)
    /** Quello che si vede: [detto] è la frase capita, [testo] la risposta o la domanda. */
    class Vista(val detto: String = "", val testo: String, val sotto: String = "", val tasti: List<Tasto> = emptyList(), val colonne: Int = 2, val nota: String = "", val croce: Boolean = true)
    var vista by mutableStateOf<Vista?>(null); private set
    /** ascolta, pensa, parla oppure fermo. */
    var io by mutableStateOf("fermo"); private set
    val orecchio = Orecchio(app)
    /** L'ultima risposta data, per le prove. */
    var detto = ""; private set
    private var giro = 0; private var frase = ""; private var ora: Any? = null; private val lasciati = HashSet<Any>(); private var sveglia: Job? = null
    private val ambito get() = m.viewModelScope
    val aperto get() = vista != null
    fun chiudi() { giro++; sveglia?.cancel(); orecchio.basta(); vista = null; io = "fermo" }
    /** La croce: chi la tocca non vuole più nemmeno la risposta. */
    fun lascia() { ora?.let { lasciati += it }; m.voci.zitto(); chiudi() }
    private fun mostra(io: String, v: Vista) { sveglia?.cancel(); vista = v; this.io = io }
    private fun svegliaTra(ms: Long, mio: Int, f: () -> Unit) { sveglia?.cancel(); sveglia = ambito.launch { delay(ms); if (giro == mio) f() } }
    private fun voci(l: List<Pair<String, String>>) = l.map { (t, f) -> Tasto(t) { fai(f, t) } }
    private fun griglia(g: Pair<String, String>) { val mio = ++giro; mostra("fermo", Vista(testo = g.first, sotto = g.second, tasti = voci(tasti()), nota = nota())); svegliaTra(20_000, mio) { chiudi() } }
    /** Una frase, detta o toccata. */
    fun fai(t: String, scritta: String = t) {
        val mio = ++giro; val questo = Any(); ora = questo; orecchio.basta(); frase = scritta; mostra("pensa", Vista(detto = scritta, testo = "Un attimo…"))
        ambito.launch { try { esegui(Comandi.capisci(t)); if (mio == giro) chiudi() } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("navigatore", "assistente", e); if (mio == giro) rispondi("Adesso non ci riesco. Riprova fra poco.") } finally { lasciati -= questo; if (ora === questo) ora = null } }
    }
    private val lasciato get() = ora != null && ora in lasciati
    /** Il tocco sul microfono: si ascolta una frase sola. */
    fun parte() {
        if (aperto) { val era = io; lascia(); if (era == "ascolta") return }; m.voci.zitto(); val mio = ++giro; frase = ""; m.controllaRete()
        if (!orecchio.possibile) { griglia("Qui non posso ascoltarti" to "Manca il riconoscimento della voce: installa l'app Google. Intanto tocca:"); return }
        mostra("ascolta", Vista(testo = "Ti ascolto…", sotto = "Parla, oppure tocca", tasti = voci(esempi()), colonne = 3))
        ambito.launch { val (t, guasto) = orecchio.una(m.online); if (giro != mio) return@launch; if (t.isNotEmpty()) fai(t) else griglia(GUASTI[guasto] ?: ("Non ho capito" to "Riprova, oppure tocca")) }
    }
    /** Senza il permesso del microfono restano i tasti. */
    fun senzaPermesso() = griglia("Il microfono è spento" to "Accendilo dai permessi dell'app. Intanto tocca:")
    /** Aspetta che la voce abbia finito: il microfono acceso prima sentirebbe la domanda. */
    private suspend fun zitta(mio: Int, t: String) { val fine = android.os.SystemClock.elapsedRealtime() + 3000 + t.length * 110; delay(400); while (giro == mio && m.voci.parlando && android.os.SystemClock.elapsedRealtime() < fine) delay(120); delay(150) }
    /** Una risposta: si legge, si sente, e se ne va da sola. */
    fun rispondi(t: String) { if (lasciato) return; detto = t; val mio = ++giro; orecchio.basta(); mostra("parla", Vista(detto = frase, testo = t)); m.voci.rispondi(t); ambito.launch { zitta(mio, t); if (giro == mio) svegliaTra(3500, mio) { chiudi() } } }
    /** Una domanda da sì o no: si risponde a voce o con un tocco. Senza risposta resta tutto com'era. */
    fun chiedi(t: String, nota: String = "", si: suspend () -> Unit) {
        if (lasciato) return; detto = t; val mio = ++giro
        fun scegli(v: Boolean?) { if (giro != mio) return; m.voci.zitto(); chiudi(); if (v == true) ambito.launch { try { si() } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("navigatore", "assistente", e); m.avviso = "Adesso non ci riesco. Riprova fra poco." } } else m.avviso = if (v == false) "Va bene, non cambio niente" else "Non hai risposto: non cambio niente" }
        orecchio.basta(); mostra("parla", Vista(detto = frase, testo = t, tasti = listOf(Tasto("Sì", true) { scegli(true) }, Tasto("No") { scegli(false) }), nota = nota.ifEmpty { "Rispondi a voce o tocca. Se non rispondi, non cambia niente." }, croce = false)); m.voci.rispondi(t)
        ambito.launch {
            zitta(mio, t); if (giro != mio) return@launch; svegliaTra(16_000, mio) { scegli(null) }; if (!orecchio.possibile || !permesso()) { io = "fermo"; return@launch }
            for (k in 0 until 2) { if (giro != mio) return@launch; io = "ascolta"; val (x, _) = orecchio.una(m.online); if (giro != mio) return@launch; if (x.isEmpty()) break
                Comandi.risposta(x)?.let { scegli(it); return@launch }; if (Comandi.capisci(x).az !in setOf("cerca", "niente")) { fai(x); return@launch } } // ha cambiato idea e chiede un'altra cosa
            if (giro == mio) io = "fermo"
        }
    }
    private fun permesso() = app.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
    /** Una domanda con più risposte pronte: testo del tasto e frase. */
    private fun scegli(t: String, l: List<Pair<String, String>>) { if (lasciato) return; detto = t; val mio = ++giro; orecchio.basta(); mostra("parla", Vista(detto = frase, testo = t, tasti = voci(l))); m.voci.rispondi(t); svegliaTra(20_000, mio) { chiudi() } }

    private fun esempi() = (if (m.guida != null) listOf("Benzinaio" to "sosta dal benzinaio", "Quanto manca?" to "quanto manca", "Traffico?" to "c'è traffico") else listOf("A casa" to "portami a casa", "Benzinaio" to "cerca un benzinaio", "Dove sono?" to "dove sono"))
    private fun tasti() = if (m.guida != null) listOf("Fai una sosta" to "voglio fare una sosta", "Altre strade" to "altre strade", "Quanto manca?" to "quanto manca", "C'è traffico?" to "c'è traffico", "Quanto spendo?" to "quanto costa il viaggio", "Prossima curva?" to "quanto dista la prossima curva") else listOf("Portami a casa" to "portami a casa", "Benzinaio" to "cerca un benzinaio", "Farmacia" to "cerca una farmacia", "Parcheggio" to "cerca un parcheggio", "Dove sono?" to "dove sono", "Che cosa posso dire?" to "aiuto")
    private fun nota() = "Per la voce si usa il riconoscimento del telefono. " + if (m.online) "Le parole possono passare dai server di Google; la tua posizione no." else "Senza internet serve l'italiano scaricato nel riconoscimento vocale di Google."

    // --- i comandi ---
    private fun ad(n: String) = (if (n.startsWith("a", true)) "ad " else "a ") + n
    private fun comune(la: Double, lo: Double) = m.diario.nomeComune(la, lo)
    suspend fun esegui(c: Comandi.Comando) {
        val guida = m.guida; val meta = m.meta; val r = m.percorsi.getOrNull(m.scelto)
        when (c.az) {
            "niente" -> Unit; "aiuto" -> m.esempi = true
            "ferma" -> if (guida != null && !m.prova) chiedi("Fermo il percorso?") { if (m.guida != null) m.termina(); m.avviso = "Percorso fermato" } else if (guida != null) { m.termina(); rispondi("Percorso fermato") } else if (meta != null) { m.chiudiItinerari(); rispondi("Va bene, annullato") } else rispondi("Non c'è nessun percorso in corso")
            "parti" -> if (guida != null) rispondi("La guida è già partita") else if (r != null) { m.voci.zitto(); m.parti(m.partenza != null) } else rispondi(if (meta != null) "Sto ancora calcolando il percorso" else "Dimmi prima dove vuoi andare")
            "voce" -> { m.memoria.imposta("voce", c.si); if (c.si) rispondi("Voce attivata") else { m.voci.zitto(); m.avviso = "Voce spenta" } }
            "dove" -> { val p = m.posizione; val n = if (p != null) comune(p.lat, p.lon) else ""; val via = m.viaDetta(); rispondi(if (p == null) "Non ho ancora la tua posizione" else if (via.isNotEmpty()) "Sei in $via" + if (n.isNotEmpty()) ", ${ad(n)}" else "" else if (n.isNotEmpty()) "Sei ${ad(n)}" else "Qui non conosco il nome della via") }
            "quanto" -> { val s = m.stato; rispondi(if (guida == null) { if (r != null) "${NavEngine.distance(r.meters)}, ${minuti(r.seconds)}" else "Non c'è nessun percorso in corso" } else if (s == null) "Aspetto il segnale GPS" else "Mancano ${NavEngine.distance(s.remainingMeters)}, ${minuti(s.remainingSeconds)}. ${if (m.finale != null) "Alla sosta" else "Arrivo"} alle ${m.oraBreve(s.remainingSeconds)}") }
            "velox" -> if (guida != null) m.segnala() else rispondi("Puoi segnalare mentre la guida è attiva")
            "chiusa" -> if (guida != null) m.chiediChiusa = true else rispondi("Puoi segnalare mentre la guida è attiva")
            "mezzo" -> { m.cambiaMezzo(c.k); rispondi(when (c.k) { "moto" -> "Modalità moto"; "piedi" -> "Modalità a piedi"; else -> "Modalità auto" }) }
            "zoom" -> m.zoomDetto = c.d
            "costo", "consumo", "autonomia" -> rispondi(conti(c.az)); "curva" -> rispondi(curva()); "traffico" -> rispondi(traffico()); "ripeti" -> rispondi(ripeti()); "punti" -> rispondi(punti(c.k, c.si))
            "evita" -> evita(c.k, c.si)
            "salta" -> if (guida == null) { if (m.sosta != null) { m.togliSosta(); rispondi("Sosta tolta") } else rispondi("Non c'è nessuna sosta") } else if (m.finale != null) { m.saltaSosta(); if (m.finale == null) rispondi("Sosta tolta: si va a ${m.meta?.nome}") } else rispondi("Non c'è nessuna sosta")
            "altro" -> if (guida == null) rispondi(if (m.lista.size > 1) "Sono i riquadri in basso: tocca quello che vuoi" else if (meta != null) "Per questo viaggio ho trovato una strada sola" else "Dimmi prima dove vuoi andare") else if (m.modo == "piedi") rispondi("A piedi c'è un percorso solo") else { chiudi(); m.inViaggio(); m.parla("Ecco le altre strade: tocca quella che vuoi.") }
            "sosta" -> sosta(c)
            "vicini" -> if (c.k in Punti.FERMI) rispondi(punti(c.k, true)) else if (guida != null) sosta(c) else if (!c.primo) m.apriVicini = c.k + if (c.eco) ":e" else "" else { val p = m.posizione
                if (p == null) rispondi("Non ho ancora la tua posizione") else { m.avviso = "Cerco il più vicino…"; val l = m.punti.postiQui(c.k, p.lat, p.lon).firstOrNull(); if (l != null) verso(m.punti.luogo(l.x), c.evita) else rispondi("Non ho trovato niente qui vicino") } }
            else -> luogo(c)
        }
    }
    private fun casa() = m.memoria.luoghi.find { it.t == "casa" && !it.x }?.luogo()
    private suspend fun luogo(c: Comandi.Comando) {
        if (c.a == "casa" || c.a == "lavoro") { val x = m.memoria.luoghi.find { it.t == c.a && !it.x }?.luogo(); if (x != null) verso(x, c.evita) else rispondi("Non hai ancora salvato ${if (c.a == "casa") "Casa" else "Lavoro"}. Cerca l'indirizzo e tocca la stella."); return }
        if (c.az == "cerca" && m.guida != null) { rispondi("Non ho capito. Puoi dire: portami a, e il nome del posto. Oppure: che cosa posso dire?"); return }
        if (c.az == "cerca") { m.cercaTesto = c.a; return }
        m.avviso = "Cerco ${c.a}…"; val l = detti(c.a); if (l.isEmpty()) { rispondi("Non ho trovato ${c.a}"); return }
        if (m.guida != null || Attivita.somiglia(c.a, l[0].nome + " " + l[0].dove)) { verso(l[0], c.evita); return }; m.cercaTesto = c.a; rispondi("Ho trovato questi: tocca quello giusto")
    }
    /** I luoghi che corrispondono a quello che si è detto, con le stesse regole della ricerca scritta. */
    suspend fun detti(t: String): List<Luogo> { var l = emptyList<Luogo>(); val p = m.posizione; try { withTimeoutOrNull(9000) { m.ricerca.suggerisci(t, p?.lat ?: 42.3, p?.lon ?: 12.5, m.memoria.luoghi, m.memoria.tomtom, { m.controllaRete(); m.online }, {}, true) { l = it } } } catch (e: CancellationException) { throw e } catch (e: Exception) { /* si usa quello che è arrivato */ }; return l }
    private suspend fun percorso(): Boolean { delay(300); var n = 0; while (n++ < 240 && m.percorsi.isEmpty() && m.errore.isEmpty() && m.meta != null) delay(250); return m.percorsi.isNotEmpty() }
    /** Destinazione detta a voce: a guida attiva si chiede conferma e si riparte, altrimenti si mostra e si aspetta "parti". */
    private suspend fun verso(l: Luogo, evita: String) {
        val senza = if (evita.isEmpty()) "" else ", senza ${if (evita == "caselli") "pedaggi" else "autostrade"}"
        suspend fun vai(inGuida: Boolean) { if (evita.isNotEmpty()) m.memoria.imposta(evita, true); if (m.guida != null) m.termina(); m.vaiA(l); if (!percorso()) { rispondi("Non trovo un percorso per ${l.nome}"); return }
            if (inGuida) { m.parti(false); rispondi("Nuova destinazione: ${l.nome}$senza"); return }; rispondi("${l.nome}, ${minuti(m.percorsi[m.scelto].seconds)}$senza.${if (senza.isNotEmpty()) " Vale anche per i prossimi viaggi." else ""} Tocca Parti, oppure dillo al microfono.") }
        if (m.guida != null && !m.prova) chiedi("Cambio destinazione: ${if (l.dove.startsWith(l.nome)) l.dove else listOf(l.nome, l.dove).filter { it.isNotEmpty() }.joinToString(", ")}$senza. Va bene?") { vai(true) } else vai(false)
    }
    private fun corto(t: String) = if (t.length > 42) t.take(t.lastIndexOf(' ', 42).let { if (it > 12) it else 42 }) else t
    private fun chiamato(x: Trovato): String { val n = if (x.k.isNotEmpty() && x.k != "benzinai" && ' ' !in x.x.nome) comune(x.x.lat, x.x.lon) else ""; return corto(x.x.nome) + if (n.isNotEmpty()) " " + ad(n) else "" } // «Farmacia» da sola non dice quale
    private class Giro(val metri: Double, val va: Double, val piu: Double?)
    /** Quanto si allunga il viaggio passando di lì, con la strada vera. */
    private suspend fun deviazione(x: Luogo): Giro? = try { coroutineScope { val arrivo = m.finale ?: m.meta!!; val s = m.stato; val adesso = (s?.remainingSeconds ?: 0.0) + if (m.finale != null) m.dopo?.seconds ?: 0.0 else 0.0
        val a = async { m.strada(x) }; val b = async { m.stradaDopo(x, arrivo) }; val r = a.await().routes[0]; val z = b.await(); Giro(r.meters, r.seconds, if (m.finale != null && m.dopo == null) null else r.seconds + z.seconds - adesso) } } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    private suspend fun sosta(c: Comandi.Comando) {
        if (c.k.isEmpty() && c.a.isEmpty()) { scegli("Dove vuoi fermarti?", listOf("Benzinaio" to "sosta dal benzinaio", "Bar" to "sosta al bar", "Area di servizio" to "sosta in area di servizio", "Farmacia" to "sosta in farmacia")); return }
        val senzaCasa = "Non hai ancora salvato Casa. Cerca l'indirizzo e tocca la stella."
        suspend fun scritti() = (if (c.a == "casa") listOfNotNull(casa()) else detti(c.a)).map { Trovato(Punti.Punto("", it.lat, it.lon, it.nome), -1.0, it.dove) }
        if (m.guida == null) { val meta = m.meta; if (c.k.isNotEmpty() && meta == null) { m.apriVicini = c.k; return }; val q = m.posizione
            val l = if (c.k.isNotEmpty()) m.punti.postiQui(c.k, q?.lat ?: meta!!.lat, q?.lon ?: meta!!.lon) else scritti(); if (l.isEmpty()) { rispondi(if (c.a == "casa") senzaCasa else "Non ho trovato niente"); return }; m.aggiungiSosta(m.punti.luogo(l[0].x)); rispondi("Sosta a ${l[0].x.nome}"); return }
        val nome = Punti.nome(c.k).let { if (c.k in setOf("poste", "intesa", "inpost", "ups", "gls", "brt")) it else it.lowercase() }; val l = if (c.k.isNotEmpty()) m.punti.postiDavanti(c.k, c.eco) else scritti().take(1)
        if (m.guida == null) return; if (l.isEmpty()) { rispondi(if (c.a == "casa") senzaCasa else if (c.k.isNotEmpty()) "Lungo la strada non trovo $nome" else "Non ho trovato ${c.a}"); return }
        val g = coroutineScope { l.map { x -> async { withTimeoutOrNull(10_000) { deviazione(m.punti.luogo(x.x)) } } }.awaitAll() }; if (m.guida == null) return; val urgente = c.k == "ps" || c.k == "ospedali"; var i = 0
        g.forEachIndexed { j, x -> val y = g[i]; if (x != null && (y == null || if (urgente) x.va < y.va else (x.piu ?: 1e9) < (y.piu ?: 1e9) - 120)) i = j }
        val x = l[i]; val q = g[i]; val qui = m.doveSono(); val d = q?.metri ?: if (qui != null) Geo.dist(qui.lat, qui.lon, x.x.lat, x.x.lon) else 0.0; val b = x.x.x as? Benzinaio; val f = x.x.x as? Farmacia
        val note = listOf(if (b != null) b.scritta(m.memoria.carburante).replaceFirst(" ", " a ") else "", if (f != null) (if (f.stato() == Aperture.APERTO) "aperta adesso" else "non so se è aperta") else "").filter { it.isNotEmpty() }
        val quanto = if (q == null) "" else ": " + if (urgente || q.piu == null) "ci arrivi in ${minuti(q.va)}" else inPiu(q.piu)
        chiedi((listOf(chiamato(x)) + (if (c.a.isNotEmpty() && c.a != "casa" && x.dove.isNotEmpty()) listOf(x.dove) else emptyList()) + "tra ${NavEngine.distance(d)}" + note).joinToString(", ") + quanto + ". " + if (m.finale != null) "Ci fermiamo qui invece che a ${corto(m.meta?.nome ?: "")}?" else "Ci fermiamo?", if (urgente) "Per un'emergenza chiama il 112." else "") { m.aggiungiSosta(m.punti.luogo(x.x)) }
    }
    /** Autostrade e pedaggi: in viaggio si cerca prima la strada nuova, si dice quanto cambia e si aspetta il sì. */
    private suspend fun evita(k: String, si: Boolean) {
        val pedaggi = k == "caselli"; val nome = if (pedaggi) "i pedaggi" else "le autostrade"; if (m.modo == "piedi") { rispondi("A piedi le autostrade non si usano"); return }; val o = m.memoria
        if (m.guida == null) { o.imposta(k, si); if (!si) { o.imposta("caselli", false); o.imposta("autostrade", false) }; if (m.meta != null) m.ricalcola(); rispondi(if (si) "Va bene, evito $nome. Vale anche per i prossimi viaggi." else "Va bene, uso anche le autostrade"); return }
        val s = m.strategia; val gia = mapOf("caselli" to (o.attiva("caselli") || s?.caselli == true), "autostrade" to (o.attiva("autostrade") || s?.autostrade == true)); val r = m.guida!!.route; val at = m.stato?.along ?: 0.0; val restano = m.stato?.remainingSeconds ?: r.seconds; val resto = Coda.resto(r, at, restano)
        fun ce(x: it.navigatore.core.Route) = if (pedaggi) x.toll else Itinerari.quota(x)[0] >= .01
        val davanti = ce(resto)
        if (si && gia[k] == true && !davanti) { rispondi("Sto già evitando $nome"); return }; if (!si && gia.none { it.value }) { rispondi("Le autostrade le sto già usando, quando convengono"); return }
        val senzaP = if (si) pedaggi || s?.caselli == true else false; val senzaA = if (si) !pedaggi || s?.autostrade == true else false
        fun tieni(r2: it.navigatore.core.Route, uscita: Double = 0.0) { m.strategia = Motore.Strategia(s?.k ?: "v", s?.nome ?: "La tua scelta", r2, !si, senzaP, senzaA, s?.ritardo ?: 0.0, uscita) }
        fun dopoSosta() { if (m.finale != null) ambito.launch { m.rifaiDopo() } }; val nulla = if (pedaggi) "non ci sono pedaggi" else "non ci sono autostrade"; val li = if (pedaggi) "li" else "le"
        if (si && !davanti) { tieni(r); val poi = m.finale != null && m.dopo?.let(::ce) == true; if (poi) dopoSosta(); rispondi(if (poi) "Fino alla sosta $nulla. Dopo $li evito." else "Davanti a te $nulla. Se la strada cambia, $li evito."); return }
        val x = try { m.strada(m.meta!!, false) { if (!si) { avoidTolls = false; avoidMotorways = false } else { avoidTolls = avoidTolls || senzaP; avoidMotorways = avoidMotorways || senzaA } } } catch (e: CancellationException) { throw e } catch (e: Exception) { rispondi("Da qui non trovo una strada ${if (pedaggi) "senza pedaggi" else "senza autostrade"}"); return }; if (m.guida == null) return
        val n = x.routes[0]; val (adesso, mia) = Itinerari.dentro(resto, pedaggi); val (md, p) = Itinerari.dentro(n, pedaggi); val esce = if (mia > 0 && p > 0 && p < adesso - 1000) p else 0.0 // chi c'è già dentro esce alla prima uscita utile
        if (si && md - esce >= maxOf(500.0, n.meters * .01)) { rispondi("Da qui non trovo una strada ${if (pedaggi) "senza pedaggi" else "senza autostrade"}"); return }
        chiedi("${if (esce > 300) "Si esce tra ${NavEngine.distance(esce)}. " else ""}${if (!si) "Con le autostrade" else if (pedaggi) "Senza pedaggi" else "Senza autostrade"} arrivi ${if (m.finale != null) "alla sosta " else ""}alle ${m.oraBreve(n.seconds)}, ${confronto(n.seconds - restano)}. Cambio strada?") {
            if (m.guida == null) return@chiedi; val era = m.strategia; val q = m.doveSono() ?: return@chiedi; val v = m.guida!!.route; tieni(n, esce); if (v === r && n.vicino(q.lat, q.lon, n.meters) < 40) { m.segui(n, x.source); dopoSosta(); return@chiedi }
            m.rifaiDaQui(); m.aspettaRicalcolo(); if (m.guida?.route === v) { m.strategia = era; m.avviso = "Non trovo la strada adesso: il viaggio resta com'era."; return@chiedi }; dopoSosta() } // il bivio è già passato: la strada si rifà da qui
    }
    /** Quanto si spende e quanto si consuma: sempre stime, come nella pagina dei consumi. */
    private fun conti(che: String): String {
        if (m.modo == "piedi") return "A piedi non si spende niente"; val x = if (m.guida != null) m.parco.conti() else null
        if (x == null) { val r = m.lista.getOrNull(m.scelto)?.x?.r ?: m.guida?.route ?: return "Dimmi prima dove vuoi andare"; val c = m.parco.costo(r)
            if (c?.v == null) return (if ((c?.ped ?: 0.0) > 0) "Circa ${euro(c!!.ped)} di pedaggio. " else "") + "Per il carburante dimmi che veicolo hai, dal menu Il mio veicolo."; if (che == "autonomia") return "L'autonomia te la dico durante il viaggio"
            return if (che == "consumo" || c.tot == null) "Circa ${Parco.quantita(c.q, c.f)}" else "Circa ${euro(c.tot - c.ped)} di ${Veicoli.nomeCarb(c.f)}" + if (c.ped > 0) " e ${euro(c.ped)} di pedaggio" else if (c.senza) ". Il pedaggio qui non riesco a stimarlo" else ", nessun pedaggio" }
        if (che == "autonomia") { val a = x.autonomia ?: return "L'autonomia la so dopo un pieno segnato"; val resta = a - x.resta / x.media * 100; return "Puoi fare ancora circa ${Math.round(maxOf(0.0, a) / 10) * 10} chilometri. ${if (resta > 40) "Bastano per arrivare" else "Prima di arrivare conviene fare rifornimento"}" }
        if (che == "consumo" || x.p <= 0) return "Circa ${Parco.quantita(x.q + x.resta, x.f)} in tutto. " + if (x.q < .05) "Finora quasi niente" else "Finora ${Parco.quantita(x.q, x.f)}"
        return "Circa ${euro((x.q + x.resta) * x.p)} di ${Veicoli.nomeCarb(x.f)}${if (x.ped > 0) " e ${euro(x.ped)} di pedaggio" else ", nessun pedaggio"}. Finora hai speso ${euro(x.q * x.p + x.pagato)}"
    }
    private fun curva(): String { val r = m.guida?.route ?: return "Te lo dico durante il viaggio"; val at = m.stato?.along ?: 0.0; if (m.modo == "piedi") return "A piedi non guardo le curve"
        val c = Tornanti.Curve(r, false); c.avanti(at); val f = c.forti().firstOrNull { it.da > at }; val g = m.pericoli.discesa(at); if (g != null && (f == null || g.da < f.da)) return Tornanti.frasePendio(g, g.da - at).substringBefore(". ") + ". È una stima dal terreno"
        if (f == null) return if (c.fino() >= r.meters) "Fino all'arrivo non vedo curve strette" else "Nei prossimi ${floor((c.fino() - at) / 1000).toInt()} chilometri non vedo curve strette"
        val s = f.serie; return "${Tornanti.nome(f)} tra ${NavEngine.distance(f.da - at)}" + if (s != null && s.size > 1 && s[0] === f) ", poi altre ${s.size - 1} vicine" else "" }
    private fun traffico(): String { val r = m.percorsi.getOrNull(m.scelto) ?: return "Dimmi prima dove vuoi andare"; if (m.fonte != "TRAFFICO") return "Adesso non ho il traffico in tempo reale"; return if (r.delay >= 60) "C'è traffico: circa ${minuti(r.delay)} di ritardo sul percorso" else "La strada è scorrevole" }
    private fun ripeti(): String { val r = m.guida?.route ?: return "Non c'è nessun percorso in corso"; val at = m.stato?.along ?: 0.0; val x = r.maneuvers.firstOrNull { it.type != Maneuver.Type.PARTI && it.at > at + 1 } ?: r.maneuvers.last(); val f = x.phrase()
        return if (x.type == Maneuver.Type.ARRIVO) "Tra ${NavEngine.distance(x.at - at)} arrivi ${if (m.finale != null) "alla sosta" else "a destinazione"}" else "Tra ${NavEngine.distance(x.at - at)}, ${f.replaceFirstChar { it.lowercase() }}" }
    /** Accende o spegne i simboli di una categoria, o tutti insieme. */
    private fun punti(k: String, si: Boolean): String { if (k.isEmpty()) { m.punti.tutti(si); return if (si) "Punti accesi sulla mappa" else "Punti spenti. Per riaccenderli di': mostra i punti" }
        m.punti.accendi(k, si); return Punti.nome(k) + if (!si) ": spenti" else ": accesi sulla mappa" + if (k == "semafori") ". So dove sono, non se sono verdi o rossi" else "" }

    companion object {
        /** Perché non si è sentito niente, e che cosa farci. */
        private val GUASTI = mapOf("permesso" to ("Il microfono è spento" to "Accendilo dai permessi dell'app. Intanto tocca:"), "rete" to ("Per la voce serve internet" to "Oppure l'italiano scaricato nel riconoscimento vocale di Google. Intanto tocca:"), "occupato" to ("Il microfono è occupato" to "Tocca quello che ti serve"), "silenzio" to ("Non ti sento" to "Tocca quello che ti serve"))
        val ESEMPI = listOf("Dove andare" to listOf("Portami a casa", "Portami a Benevento, via Roma", "Portami a Roma senza autostrade", "Cerca un benzinaio"),
            "Durante il viaggio" to listOf("Voglio fare una sosta in farmacia", "Togli la sosta", "Evita le autostrade", "Fammi scegliere un altro percorso", "Quanto manca?", "C'è traffico?", "Quanto dista la prossima curva pericolosa?", "Ripeti", "Ferma il percorso"),
            "Soldi e carburante" to listOf("Quanto mi costerà il viaggio?", "Quanto carburante consumerò?", "Quanta autonomia ho?", "Dov'è il benzinaio più economico?"), "Mappa e segnalazioni" to listOf("Mostra i semafori", "Togli i punti", "Dove sono?", "Segnala autovelox", "Qui non si passa"))
        // --- le frasi: numeri scritti come si dicono ---
        fun euro(x: Double): String { val c = (x * 10).roundToInt() * 10; val e = c / 100; val r = c % 100; return if (e > 0) "$e euro" + (if (r > 0) " e $r" else "") else if (r > 0) "$r centesimi" else "quasi niente" }
        fun minuti(s: Double): String { val t = (s / 60).roundToInt(); val h = t / 60; val r = t % 60; return listOf(if (h == 0) "" else if (h == 1) "un'ora" else "$h ore", if (r == 0) "" else if (r == 1) "un minuto" else "$r minuti").filter { it.isNotEmpty() }.joinToString(" e ").ifEmpty { "meno di un minuto" } }
        fun inPiu(s: Double) = if (s < 45) "senza allungare" else "${minuti(s)} in più"
        fun confronto(s: Double) = if (abs(s) < 60) "più o meno come adesso" else if (s > 0) "${minuti(s)} in più" else "${minuti(-s)} in meno"
    }
}
