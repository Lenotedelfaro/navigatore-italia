package it.navigatore.italia

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.navigatore.core.Aperture
import it.navigatore.core.Coda
import it.navigatore.core.Geo
import it.navigatore.core.Http
import it.navigatore.core.Lungo
import it.navigatore.core.Punti
import it.navigatore.core.Punti.Punto
import it.navigatore.core.Route
import it.navigatore.core.StreetNames
import it.navigatore.core.ValhallaRouter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Calendar
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.math.cos

/** Categorie che vengono dai dati di sempre: distributori, farmacie, autovelox e aree di servizio. */
private val DI_CASA = setOf("farmacie", "benzinai", "autovelox", "aree")
/** Un posto trovato lungo la strada o attorno: [at] metri dall'inizio del percorso, -1 se non si sa. */
class Trovato(val x: Punto, val at: Double = -1.0, val dove: String = "") { val k get() = x.k; val prezzi get() = (x.x as? Benzinaio)?.prezzi }

/**
 * I punti di interesse sulla mappa: quali si vedono, dove sono e che cosa se ne sa. Stesse regole e stessi dati della pagina web (punti.js):
 * i quadrati scaricati restano sul telefono e funzionano senza rete.
 */
class PuntiMappa(app: Application, private val m: Motore) {
    // --- che cosa si vede ---
    private val p = app.getSharedPreferences("punti", Context.MODE_PRIVATE)
    private var su by mutableStateOf(JSONObject(p.getString("on", "{}")!!).let { j -> (Punti.CATEGORIE.keys + Punti.ALTRE.keys).associateWith { k -> j.optBoolean(k, k in Punti.ACCESE) } })
    private var _km by mutableIntStateOf(p.getInt("km", 5)); private var _strada by mutableStateOf(p.getBoolean("strada", true))
    /** Fin dove si mostrano, in chilometri. */
    var km: Int get() = _km; set(v) { _km = v; p.edit().putInt("km", v).apply(); giro++ }
    /** In viaggio solo quelli lungo il percorso. */
    var strada: Boolean get() = _strada; set(v) { _strada = v; p.edit().putBoolean("strada", v).apply(); giro++ }
    fun acceso(k: String) = su[k] == true
    fun accendi(k: String, si: Boolean) = metti(su + (k to si))
    private fun metti(x: Map<String, Boolean>) { su = x; p.edit().putString("on", JSONObject(x).toString()).apply(); giro++ }
    val accese: Int get() = su.count { it.value }
    /** Accende o spegne tutto; riaccendendo tornano quelli di prima. */
    fun tutti(si: Boolean) { if (si) { val l = p.getString("prima", "")!!.split(' ').filter { it in su }.ifEmpty { Punti.ACCESE }; p.edit().remove("prima").apply(); metti(su + l.associateWith { true }) }
        else { val l = Punti.CATEGORIE.keys.filter(::acceso); if (l.isNotEmpty()) p.edit().putString("prima", l.joinToString(" ")).apply(); metti(su.mapValues { (k, v) -> v && k !in Punti.CATEGORIE }) } }
    /** Cambia quando la mappa va ridisegnata: scelte nuove o dati arrivati. */
    var giro by mutableIntStateOf(0); private set
    /** Il punto toccato, il gruppo toccato, e il menu aperto. */
    var scelto by mutableStateOf<Punto?>(null); var gruppo by mutableStateOf<List<Punto>?>(null); var menu by mutableStateOf(false)
    fun tocca(l: List<Punto>) { if (l.isEmpty()) return; val x = l[0]; menu = false
        if (l.size > 1) { gruppo = l; scelto = null; return }; gruppo = null
        if (m.guida != null && x.k in Punti.FERMI) { m.avviso = if (x.k == "semafori") "Semaforo: so solo dove si trova, non se è verde o rosso." else "Autovelox" + if (x.limite > 0) ", limite ${x.limite} km/h" else ""; return }; scelto = x }
    fun chiudi() { scelto = null; gruppo = null; menu = false }

    // --- i quadrati salvati sul telefono ---
    private val dir = File(app.filesDir, "punti").apply { mkdirs() }
    @Volatile private var data = ""; @Volatile private var nomi: Set<String> = emptySet(); @Volatile private var riprova = 0L
    private val celle = ConcurrentHashMap<String, List<Punto>>(); private val cinque by lazy { Executors.newFixedThreadPool(5) { Thread(it, "punti").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } } }
    @Volatile private var lungoOra: List<String> = emptyList()
    private fun prendi(n: String): ByteArray? { for (s in SEDI) try { return Http.file(s + n, 20_000) } catch (e: Exception) { if (e.message?.startsWith("HTTP 404") == true) return null }; return null }
    /** Lento. L'elenco dei quadrati si rinnova ogni settimana; senza rete vale quello salvato. */
    @Synchronized private fun elenco(rete: Boolean): Boolean {
        val f = File(dir, "indice.json"); fun leggi(t: String) { val j = JSONObject(t); val c = j.getJSONObject("celle"); val d = j.getString("data"); if (d != data) celle.clear(); nomi = c.keys().asSequence().toHashSet(); data = d }
        if (data.isEmpty() && f.exists()) try { leggi(f.readText()) } catch (e: Exception) { f.delete() }
        val ora = System.currentTimeMillis(); if (!rete || ora < riprova || data.isNotEmpty() && ora - f.lastModified() < 7 * 86400_000L) return data.isNotEmpty(); riprova = ora + 300_000
        try { prendi("indice.json")?.let { val t = String(it); leggi(t); val x = File(dir, "indice.nuovo"); x.writeText(t); x.renameTo(f) } } catch (e: Exception) { android.util.Log.i("navigatore", "punti: ${e.message}") }
        return data.isNotEmpty()
    }
    private fun file(n: String) = File(dir, "$n@$data.gz")
    private fun testo(b: ByteArray) = GZIPInputStream(ByteArrayInputStream(b)).use { it.readBytes() }.toString(Charsets.UTF_8)
    private fun scarica(n: String): ByteArray? { val b = prendi("$n.gz") ?: return null; try { dir.listFiles { f -> f.name.startsWith("$n@") }?.forEach { it.delete() }; val x = File(dir, "$n.nuovo"); x.writeBytes(b); x.renameTo(file(n)) } catch (e: Exception) { /* memoria piena: vale solo adesso */ }; return b }
    private fun apri(n: String, rete: Boolean): Boolean { if (celle.containsKey(n) || n !in nomi) return false
        return try { val f = file(n); val b = if (f.exists()) f.readBytes() else (if (rete) scarica(n) else null) ?: dir.listFiles { x -> x.name.startsWith("$n@") }?.firstOrNull()?.readBytes() ?: return false; celle[n] = Punti.apri(testo(b)); true } catch (e: Exception) { android.util.Log.i("navigatore", "punti $n: $e"); false } }
    private fun apriTutti(l: Collection<String>, rete: Boolean): Boolean { val q = l.filter { !celle.containsKey(it) && it in nomi }; if (q.isEmpty()) return false; return cinque.invokeAll(q.map { n -> Callable { apri(n, rete) } }).any { try { it.get() } catch (e: Exception) { false } } }
    /** Lento. Porta i quadrati attorno a un punto; vero se ne è arrivato uno nuovo. */
    fun attorno(la: Double, lo: Double, raggio: Double, rete: Boolean = m.online): Boolean { if (!elenco(rete)) return false; val l = Punti.intorno(la, lo, raggio); val si = apriTutti(l, rete)
        if (celle.size > 60) { val tieni = l.toHashSet() + lungoOra; for (n in celle.keys.toList()) if (celle.size > 40 && n !in tieni) celle.remove(n) }; if (si) m.suSchermo { giro++ }; return si }
    /** Lento. Porta i quadrati attraversati da un tratto di percorso. */
    fun lungoStrada(r: Route, da: Double, a: Double, rete: Boolean = m.online): Boolean { if (!elenco(rete)) return false; val s = LinkedHashSet<String>(); var prima = -1e9
        for (i in 0 until r.size()) { if (r.cum[i] > a) break; if (r.cum[i] >= da && r.cum[i] - prima > 200) { prima = r.cum[i]; s += Punti.intorno(r.lat[i], r.lon[i], 500.0) } }
        val vecchi = lungoOra; lungoOra = s.toList(); val si = apriTutti(lungoOra, rete) || lungoOra != vecchi; if (si) m.suSchermo { giro++ }; return si }
    fun pronto(la: Double, lo: Double): Boolean { val n = Punti.quadrato(la, lo); return data.isNotEmpty() && (n !in nomi || celle.containsKey(n)) }
    val quanti get() = celle.values.sumOf { it.size }
    private fun presi(la: Double, lo: Double, raggio: Double, quali: Collection<String>): List<Punto> { val o = ArrayList<Punto>(); for (n in Punti.intorno(la, lo, raggio)) celle[n]?.let { l -> for (x in l) if (x.k in quali && Geo.dist(x.lat, x.lon, la, lo) < raggio) o += x }; return o }
    private fun presiLungo(quali: Collection<String>): List<Punto> = lungoOra.flatMap { n -> celle[n]?.filter { it.k in quali } ?: emptyList() }
    /** Lento. Con la mappa di una regione si mettono da parte anche i suoi punti: [aree] sono ovest, sud, est e nord. */
    fun conserva(aree: List<DoubleArray>, rete: Boolean) { if (aree.isEmpty() || !rete || !elenco(true)) return; val fatto = File(dir, "regioni"); val chiave = data + aree.map { it.joinToString() }.sorted().joinToString(";"); if (fatto.exists() && fatto.readText() == chiave) return; var mancano = 0
        for (n in nomi) { val (y, x) = n.split('_').map { it.toDouble() / Punti.PASSO }; if (aree.none { a -> x < a[2] && x + .25 > a[0] && y < a[3] && y + .25 > a[1] } || file(n).exists()) continue; if (scarica(n) == null && ++mancano > 20) break }
        if (mancano == 0) fatto.writeText(chiave) }

    // --- da tutte le fonti ---
    private fun di(b: Benzinaio) = Punto("benzinai", b.lat, b.lon, b.nome).apply { x = b }
    private fun di(f: Farmacia) = Punto("farmacie", f.lat, f.lon, f.nome).apply { x = f; telefono = f.telefono; via = f.via }
    private fun velox(v: DoubleArray) = Punto("autovelox", v[0], v[1], "Autovelox").apply { limite = v[2].toInt(); solo = true }
    private fun area(i: Int): Punto { val a = m.raccolte.aree[i]; val n = m.raccolte.nomiAree[i]; return Punto("aree", a[0], a[1], if (n.startsWith("area", true)) n else "Area di servizio $n") }
    private fun parole(t: String) = Attivita.piatto(t).split(' ').filter { it.length > 3 && it !in setOf("caffe", "ristorante", "pizzeria", "trattoria", "tabacchi", "negozio", "market") }.toSet()
    /** Lento. I punti di quelle categorie attorno a un posto. */
    fun fonti(la: Double, lo: Double, raggio: Double, quali: Collection<String>): List<Punto> {
        val r = m.raccolte; val o = ArrayList(presi(la, lo, raggio, quali)); val dla = raggio / 111_000; val dlo = dla / cos(Math.toRadians(la)); fun vicino(x: DoubleArray) = abs(x[0] - la) < dla && abs(x[1] - lo) < dlo && Geo.dist(x[0], x[1], la, lo) < raggio
        if ("farmacie" in quali) r.farmacieVicine(la, lo, raggio, 500).mapTo(o, ::di); if ("benzinai" in quali) r.benzinaiVicini(la, lo, raggio, 500).mapTo(o, ::di)
        if ("autovelox" in quali) r.velox.filter(::vicino).take(500).mapTo(o, ::velox); if ("aree" in quali) r.aree.indices.filter { vicino(r.aree[it]) }.mapTo(o, ::area)
        val piu = setOf("bar", "ristoranti").filter { it in quali }.toSet(); if (piu.isNotEmpty() && raggio < 6000) { // nei paesi l'archivio delle attività ne conosce molti di più: si aggiungono quelli che mancano
            val gia = o.filter { it.k in piu }.map { it to parole(it.nome) }
            for (x in m.ricerca.attivita.sullaMappa(la, lo, minOf(raggio, 2500.0), piu)) { val n = parole(x.nome); if (gia.none { (y, w) -> abs(y.lat - x.lat) < .001 && Geo.dist(y.lat, y.lon, x.lat, x.lon).let { it < 8 || it < 60 && w.any(n::contains) } }) o += Punto(x.tipo, x.lat, x.lon, x.nome).apply { archivio = true } } }
        // senza i dati del sito restano i luoghi della mappa salvata sul telefono
        val senza = quali.filter { k -> if (k == "farmacie") r.farmacie.isEmpty() else if (k == "benzinai") r.benzinai.isEmpty() else k !in DI_CASA && !pronto(la, lo) && (!m.online || data.isEmpty()) }
        for (k in senza) UTILI.find { it.id == k }?.let { u -> m.ricerca.vicini(u, la, lo, raggio, 120).mapTo(o) { Punto(k, it.lat, it.lon, it.nome).apply { via = it.dove } } }
        return o
    }
    /** Quello che di un punto si legge sulla mappa: il prezzo, oppure fino a quando è aperta la farmacia. */
    private fun vesti(x: Punto, c: Calendar, sera: Boolean, zoom: Double): Punto { val b = x.x as? Benzinaio; val f = x.x as? Farmacia
        if (b != null) { val k = m.memoria.carburante; x.testo = if (b.prezzi[k] > 0) euro(b.prezzi[k]) else ""; x.sotto = if (zoom >= 16.5) (listOf(x.nome) + (0..3).filter { it != k }.map(b::scritta).filter { it.isNotEmpty() }).joinToString("\n") else x.nome }
        else if (f != null) { x.accesa = sera && f.stato(c) == Aperture.APERTO; x.spenta = sera && !x.accesa; x.solo = x.accesa; x.testo = if (x.accesa && zoom >= 13) f.detto(c) else ""; x.sotto = x.nome }
        else x.sotto = if (x.k in Punti.FERMI || x.nome == Punti.CATEGORIE[x.k]?.uno) "" else x.nome
        return x }
    /** Lento. Che cosa disegnare attorno a quello che si guarda: [zoom] e [larga] metri del lato più lungo dello schermo; [qui] è da dove si contano i chilometri. */
    fun daDisegnare(la: Double, lo: Double, zoom: Double, larga: Double, qui: Pair<Double, Double>): List<Punto> {
        val c = Calendar.getInstance(Farmacia.ROMA); val sera = Aperture.fuoriOrario(c); val inGuida = m.guida != null
        val quali = Punti.CATEGORIE.values.filter { acceso(it.k) && (zoom >= it.zoom || it.k == "farmacie" && sera && zoom >= 10) && !(inGuida && it.k == "autovelox" && m.memoria.attiva("velox")) }.map { it.k }; if (quali.isEmpty()) return emptyList()
        val vista = (larga * .8).coerceIn(600.0, 45_000.0); val l = fonti(la, lo, vista, quali).filter { x -> x.m = Geo.dist(x.lat, x.lon, qui.first, qui.second); x.m <= km * 1000 }.map { vesti(it, c, sera, zoom) }
        if (quali.any { it !in DI_CASA }) cinque.execute { attorno(la, lo, minOf(vista, Geo.dist(la, lo, qui.first, qui.second) + km * 1000)) }
        if (quali.any { it == "bar" || it == "ristoranti" } && zoom >= 12.4) cinque.execute { try { m.ricerca.attivita.attorno(la, lo, vista.coerceAtMost(4000.0), m.online) } catch (e: Exception) { /* quelle che ci sono */ } }
        return l
    }
    private fun tratto(r: Route, da: Double, a: Double) = Coda.tra(r, maxOf(0.0, da), minOf(r.meters, a))
    private fun riquadro(r: Route, largo: Double): (Double, Double) -> Boolean { val s = r.lat.min() - largo; val n = r.lat.max() + largo; val w = r.lon.min() - largo; val e = r.lon.max() + largo; return { la, lo -> la > s && la < n && lo > w && lo < e } }
    private class Lato(val x: Punto, val at: Double, val lato: Double) { val d get() = abs(lato) }
    /** Quelli di una categoria lungo un tratto già tagliato, che comincia a [inizio] metri. */
    private fun lungo(t: Route, inizio: Double, l: List<Punto>, largo: Double, destra: Boolean): List<Lato> = Lungo.cerca(t, Array(l.size) { doubleArrayOf(l[it].lat, l[it].lon) }, largo, destra, false).map { Lato(l[it.indice], it.at + inizio, it.lato) }
    private fun casa(k: String, dentro: (Double, Double) -> Boolean): List<Punto>? { val r = m.raccolte; return when (k) { "farmacie" -> r.farmacie.filter { dentro(it.lat, it.lon) }.map(::di); "benzinai" -> r.benzinai.filter { dentro(it.lat, it.lon) }.map(::di); "aree" -> r.aree.indices.filter { dentro(r.aree[it][0], r.aree[it][1]) }.map(::area); "autovelox" -> r.velox.filter { dentro(it[0], it[1]) }.map(::velox); else -> null } }
    private fun inA(r: Route, at: Double) = m.inAutostrada(r, at)
    /** Lento. In viaggio: solo i punti sulla strada da fare, per i prossimi quarantacinque chilometri. Stanno fermi al loro posto, così non saltano a ogni movimento. */
    fun lungoVia(r: Route, at: Double): List<Punto> {
        val c = Calendar.getInstance(Farmacia.ROMA); val sera = Aperture.fuoriOrario(c); val quali = Punti.CATEGORIE.values.filter { acceso(it.k) && !(it.k == "autovelox" && m.memoria.attiva("velox")) }; if (quali.isEmpty()) return emptyList()
        val da = maxOf(0.0, at - 1500); val t = tratto(r, da, at + 45_000); val dentro = riquadro(t, .01); val o = ArrayList<Punto>(); if (quali.any { it.k !in DI_CASA }) lungoStrada(r, at - 1500, at + 45_000); val osm = presiLungo(quali.map { it.k })
        for (q in quali) for (v in lungo(t, da, casa(q.k, dentro) ?: osm.filter { it.k == q.k }, q.largo, q.k == "aree")) { val a = inA(r, v.at); val b = v.x.x as? Benzinaio
            if (if (q.k == "aree") !a else if (b != null) a != b.autostrada || a && v.lato < -25 else a && q.k != "autovelox") continue; v.x.at = v.at; o += vesti(v.x, c, sera, 15.0) }
        return Punti.sfoltisci(o, 45.0)
    }

    // --- che cosa se ne sa ---
    fun indirizzo(x: Punto) = listOf(x.via.replace(';', '-'), x.comune.ifEmpty { m.diario.nomeComune(x.lat, x.lon) }).filter { it.isNotEmpty() }.joinToString(", ")
    fun luogo(x: Punto) = Luogo(x.nome, indirizzo(x), x.lat, x.lon, when (x.k) { "benzinai" -> "benzinaio"; "farmacie" -> "farmacia"; else -> "" })
    fun fonte(x: Punto): String { val e = mapOf("intesa" to "Intesa Sanpaolo", "inpost" to "InPost", "poste" to "Poste Italiane")[x.k]
        return (if (e != null) "Dall'elenco pubblicato da $e" else if (x.k in setOf("ups", "gls", "brt")) "Da Overture Maps e OpenStreetMap" else if (x.archivio) "Da Overture Maps" else if (x.k == "aree") "Dall'elenco delle aree di servizio" else "Da OpenStreetMap") + ": potrebbe non essere aggiornato." }
    /** Quello che si sa di un punto, riga per riga. Quello che non si sa non si scrive. */
    fun notizie(x: Punto): List<String> {
        if (x.k == "semafori") return listOf("Mostro solo dove si trova. Non so se è verde o rosso."); if (x.k == "autovelox") return listOf(if (x.limite > 0) "Limite ${x.limite} km/h" else "Limite non indicato"); if (x.x != null) return emptyList()
        val o = Punti.orari(x.orari); val a = if (x.orari.isEmpty()) -1 else Aperture.stato(x.orari, Calendar.getInstance(Farmacia.ROMA)); val r = ArrayList<String>(); if (x.altro.isNotEmpty()) r += x.altro
        if (o.isNotEmpty()) r += (if (o == "Sempre aperto") "" else if (a == Aperture.APERTO) "Aperto adesso. " else if (a == Aperture.CHIUSO && !o.startsWith("Risulta")) "Chiuso adesso. " else "") + o; if (x.telefono.isNotEmpty()) r += "Tel. ${x.telefono}"; if (x.k == "ps" || x.k == "ospedali") r += "In un'emergenza chiama il 112."; return r
    }
    /** Se una categoria accesa non mostra niente, si dice perché. */
    suspend fun spiega(k: String, zoom: Double): String { val n = Punti.nome(k); if (!acceso(k)) return ""; val c = Punti.CATEGORIE[k] ?: return if (zoom < 14.5) "$n: compaiono avvicinando la mappa." else ""; if (zoom < c.zoom) return "$n: compaiono avvicinando la mappa."; val p = m.posizione ?: return ""
        val l = postiQui(k, p.lat, p.lon, km * 1000.0); return if (l.isNotEmpty()) "" else if (!m.online && !pronto(p.lat, p.lon)) "$n: qui servono dati non ancora salvati, e adesso non c'è rete." else "$n: nessun punto entro $km chilometri. Prova \"Elenco dei vicini\"." }

    // --- per l'assistente, per gli elenchi e per lo schermo dell'auto ---
    /** I posti di quel tipo attorno a un punto, dal più vicino. */
    suspend fun postiQui(k: String, la: Double, lo: Double, raggio: Double = 25_000.0): List<Trovato> {
        var l = emptyList<Punto>(); if (k in Punti.CATEGORIE) { if (k !in DI_CASA) withTimeoutOrNull(8000) { withContext(Dispatchers.IO) { kotlinx.coroutines.runInterruptible { attorno(la, lo, raggio) } } }; l = withContext(Dispatchers.Default) { fonti(la, lo, raggio, listOf(k)) }
            if (k == "farmacie") l.filter { (it.x as? Farmacia)?.stato() == Aperture.APERTO }.let { if (it.isNotEmpty()) l = it } }
        if (l.isEmpty()) UTILI.find { it.id == k }?.let { u -> l = (try { m.vicini(u) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }).map { Punto(k, it.lat, it.lon, it.nome).apply { via = it.dove } } }
        return l.sortedBy { Geo.dist(it.lat, it.lon, la, lo) }.map { Trovato(it) }
    }
    /**
     * I posti di quel tipo sulla strada ancora da fare, il più comodo per primo. Si guarda quanto si allunga davvero: in autostrada un posto vicino può essere lontano dall'uscita.
     * Le urgenze si cercano attorno.
     */
    suspend fun postiDavanti(k: String, eco: Boolean): List<Trovato> {
        val r = m.guida?.route ?: return emptyList(); val at = m.stato?.along ?: 0.0; val q = m.doveSono() ?: return emptyList(); val da = at + maxOf(300.0, minOf(40.0, m.velocita) * 20); val fin = at + 45_000; val urgente = k == "ps" || k == "ospedali"; val c = m.memoria.carburante; val meta = m.meta; val finale = m.finale; val dopo = m.dopo
        // chi ha già una sosta può volerne un'altra più avanti
        class Pezzo(val r: Route, val da: Double, val a: Double, val o: Double); val pezzi = ArrayList<Pezzo>(); if (da < r.meters) pezzi += Pezzo(r, da, minOf(fin, r.meters), 0.0); if (finale != null && dopo != null && r.meters < fin) pezzi += Pezzo(dopo, 0.0, minOf(fin - r.meters, dopo.meters), r.meters)
        fun altrove(x: Punto) = finale == null || meta == null || Geo.dist(x.lat, x.lon, meta.lat, meta.lon) > 30
        fun aPagamento(r: Route, at: Double): Boolean { if (inA(r, at)) return true; val i = r.cum.indexOfFirst { it >= at }.coerceAtLeast(1); return r.flags[i].toInt() and Route.PEDAGGIO != 0 } // la Variante di Valico non ha una sigla da autostrada, ma si paga
        fun sulla(k: String, largo: Double): List<Lato> = pezzi.flatMap { z -> val t = tratto(z.r, z.da, z.a); val l = casa(k, riquadro(t, .04)) ?: emptyList()
            lungo(t, z.da, l, largo, false).filter { v -> val a = aPagamento(z.r, v.at); val b = v.x.x as? Benzinaio; v.at >= z.da && if (k == "aree") a && v.lato > -25 && v.d < 400 else if (a) b?.autostrada == true && v.lato > -25 && v.d < 400 else b?.autostrada != true }.map { Lato(it.x, it.at + z.o, it.lato) } }.filter { altrove(it.x) }
        fun prezzo(x: Punto) = (x.x as? Benzinaio)?.prezzi?.get(c) ?: 0.0
        if (k == "aree") return withContext(Dispatchers.Default) { sulla("aree", 400.0).take(1).map { Trovato(it.x, it.at) } }
        if (k == "benzinai") withContext(Dispatchers.Default) { for (largo in listOf(400.0, 1500.0)) { var l = sulla(k, largo); if (eco) { l = l.filter { prezzo(it.x) > 0 }; if (l.isNotEmpty()) { val md = l.map { prezzo(it.x) }.sorted()[l.size / 2]; l = l.filter { prezzo(it.x) > md * .88 }.sortedWith(compareBy({ prezzo(it.x) }, { it.at })).take(1) } }; if (l.isNotEmpty()) return@withContext l.take(2).map { Trovato(it.x, it.at) } }; null }?.let { return it }
        var l = emptyList<Trovato>(); val lontano = if (r.meters > at + 70_000 || finale == null || dopo == null) StreetNames.pointAt(r, minOf(r.meters, at + 70_000)) else StreetNames.pointAt(dopo, minOf(dopo.meters, at + 70_000 - r.meters))
        if (!urgente && k in Punti.CATEGORIE) {
            if (k !in DI_CASA) withTimeoutOrNull(8000) { withContext(Dispatchers.IO) { kotlinx.coroutines.runInterruptible { lungoStrada(r, at - 1500, fin) } } }
            l = withContext(Dispatchers.Default) {
                class Passo(val la: Double, val lo: Double, val at: Double, val a: Boolean); class Vicino(val x: Punto, val d: Double, val at: Double, val a: Boolean, val si: Int); val passi = ArrayList<Passo>(); for (z in pezzi) { var s = z.da; while (s < z.a) { val p = StreetNames.pointAt(z.r, s); passi += Passo(p[0], p[1], s + z.o, aPagamento(z.r, s)); s += if (s - da < 4000 && z.o == 0.0) 120 else 400 } }
                val w = cos(Math.toRadians(q.lat)) * 111_320; val o = Calendar.getInstance(Farmacia.ROMA); val dentro = riquadro(tratto(r, at, fin), .06)
                var t = (casa(k, dentro) ?: presiLungo(listOf(k))).filter(::altrove).mapNotNull { x -> var b: Passo? = null; var md = 1e9; for (y in passi) { val e = Math.hypot((x.lon - y.lo) * w, (x.lat - y.la) * 111_320); if (e < md) { md = e; b = y } }; if (b == null || md >= 6000) null else Vicino(x, md, b.at, b.a, (x.x as? Farmacia)?.stato(o) ?: Aperture.APERTO) }.filter { it.si != Aperture.CHIUSO }
                if (t.any { it.si == Aperture.APERTO }) t = t.filter { it.si == Aperture.APERTO }; val g = HashMap<Int, ArrayList<Vicino>>(); for (v in t.sortedBy { it.d }) { val z = ((v.at - at) / 3000).toInt(); val h = g.getOrPut(z) { ArrayList() }; if (h.size < (listOf(8, 3).getOrNull(z) ?: 1)) h += v }
                val s = ArrayList(g.values.flatten()); if (k == "bar" || k == "ristoranti") sulla("aree", 400.0).take(2).mapTo(s) { Vicino(it.x, 0.0, it.at, false, 1) } // in autostrada il bar è nell'area di servizio
                s.sortedBy { it.at + it.d * 4 + if (it.a) 20_000 else 0 }.take(24).map { Trovato(it.x, it.at) } }
        }
        if (l.isEmpty()) l = postiQui(k, q.lat, q.lon).take(8); if (l.size < 2 || !m.inRete) return l.take(2)
        // fra i migliori decide la strada vera, con il traffico
        val t = withContext(Dispatchers.IO) { try { ValhallaRouter.tempi(m.richiesta(q.lat, q.lon, Luogo("", "", lontano[0], lontano[1])).apply { heading = if (m.velocita > 2 || m.prova) q.dir else -1.0 }, l.map { doubleArrayOf(it.x.lat, it.x.lon) }, 4500) } catch (e: Exception) { android.util.Log.i("navigatore", "tempi delle soste: ${e.message}"); null } }
        if (t == null || t.all { it == null }) return l.take(if (urgente) 3 else 2)
        return l.withIndex().sortedBy { (i, x) -> val v = if (x.k == "aree") doubleArrayOf((x.at - at) / 28, 60.0) else t[i]; if (v == null) 1e9 else if (urgente) v[0] else v[1] + v[0] * .3 }.take(2).map { it.value }
    }

    companion object {
        private val SEDI = listOf("https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/punti/", "https://cdn.jsdelivr.net/gh/Lenotedelfaro/navigatore-italia@punti/")
        /** I simboli della mappa, in GeoJSON. [i] è il posto nell'elenco: serve per sapere quale si è toccato. */
        fun disegno(l: List<List<Punto>>, inGuida: Boolean): String = l.withIndex().joinToString(",", """{"type":"FeatureCollection","features":[""", "]}") { (i, g) -> val n = g.size; val x = g[0]
            val q = JSONObject().put("i", i).put("n", n).put("cifra", if (n > 99) "99+" else "$n").put("icona", if (x.accesa) "farmacia-accesa" else Punti.CATEGORIE[x.k]!!.icona).put("ordine", Punti.ORDINE.indexOf(x.k)).put("testo", if (n > 1) "" else x.testo).put("nome", if (n > 1 || inGuida && x.k != "benzinai" && x.k != "farmacie") "" else x.sotto).put("accesa", x.accesa).put("spenta", x.spenta)
            """{"type":"Feature","properties":$q,"geometry":{"type":"Point","coordinates":[${x.lon},${x.lat}]}}""" }
    }
}
