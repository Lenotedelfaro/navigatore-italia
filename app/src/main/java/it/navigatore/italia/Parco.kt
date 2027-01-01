package it.navigatore.italia

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.navigatore.core.Geo
import it.navigatore.core.Http
import it.navigatore.core.Itinerari
import it.navigatore.core.Json
import it.navigatore.core.Pedaggi
import it.navigatore.core.Registro
import it.navigatore.core.Route
import it.navigatore.core.Veicoli
import org.json.JSONObject
import java.io.File
import java.util.Collections
import java.util.Locale
import java.util.WeakHashMap

/** Una riga dei dati: un veicolo o una spesa, con gli stessi nomi della pagina web, così le copie si mescolano. */
typealias Riga = MutableMap<String, Any?>

/** Quanto costa un percorso. [tot] in euro, null se manca il veicolo, il consumo o il prezzo. */
class Costo(val v: Riga?, val q: Double, val f: Int, val prezzo: Double, val ped: Double, val senza: Boolean, val tot: Double?) { val carburante: Double? get() = tot?.let { it - ped } }
/** Quanto è costato un viaggio già fatto. */
class CostoViaggio(val v: Riga, val q: Double, val e: Double, val ped: Double)
/** Quello che si sa del viaggio in corso; vedi [Parco.conti]. */
class Conti(val v: Riga, val f: Int, val p: Double, val q: Double, val resta: Double, val ped: Double, val pagato: Double, val autonomia: Double?, val media: Double, val adesso: Double, val metri: Double)
/** La domanda dopo una sosta a un distributore; [tardi] se arriva quando si è già ripartiti. */
class Rifornimento(val b: Benzinaio, val quando: Long, val tardi: Boolean)

/** I miei veicoli: dati, consumi, spese e quanto costa ogni viaggio. Stesse regole della pagina web (auto.js); i conti stanno in Veicoli. */
class Parco(private val app: Application, private val m: Motore) {
    private val file = File(app.filesDir, "garage.json"); private val inCorso = File(app.filesDir, "tratta.json")
    var g: Riga = Veicoli.vuoto(); private set
    /** Cresce a ogni modifica: le pagine aperte si ridisegnano. */
    var modifiche by mutableIntStateOf(0); private set
    private val scrivano = java.util.concurrent.Executors.newSingleThreadExecutor()

    // --- dati ---
    /** Lento: legge quello che c'è sul telefono e le tariffe dei pedaggi. */
    fun apri() {
        try { Pedaggi.leggi(Risorse.byte(app, "tariffe.json").toString(Charsets.UTF_8)); DalSito.tariffe(app) } catch (e: Exception) { android.util.Log.w("navigatore", "tariffe", e) }
        val x = try { Json.obj(Json.parse(file.readText())) } catch (e: Exception) { null }
        val w = try { JSONObject(inCorso.readText()).let { j -> Tratta(j.getLong("i"), j.getString("v"), j.optDouble("ped", 0.0), Veicoli.Conta(Json.obj(Json.parse(j.getJSONObject("conta").toString())))) } } catch (e: Exception) { null }
        synchronized(this) { if (x != null) g = intero(x); if (tratta == null) tratta = w }
        android.os.Handler(android.os.Looper.getMainLooper()).post { modifiche++; segueCarburante() }
    }
    /** Le quattro parti ci sono sempre, e si possono cambiare. */
    private fun intero(x: Map<String, Any?>): Riga { val o: Riga = Veicoli.vuoto(); for (k in listOf("veicoli", "spese")) o[k] = ArrayList(Veicoli.lista(x, k)); for (k in listOf("costi", "uso")) o[k] = LinkedHashMap(Json.obj(x[k])); return o }
    /** Salva sul telefono e, per chi è entrato con Google, sul suo Drive. */
    private fun salva(tocca: Boolean = true) {
        modifiche++; val t = synchronized(this) { Json.write(g) }
        scrivano.execute { try { val f = File(file.path + ".nuovo"); f.writeText(t); f.renameTo(file) } catch (e: Exception) { m.avviso = "Memoria del telefono piena: questi dati non sono stati salvati." } }
        if (tocca) m.veicoliCambiati()
    }
    /** Questo telefono dimentica veicoli e spese; la copia su Drive non si tocca. */
    fun dimentica() { viaggio = null; synchronized(this) { tratta = null; g = Veicoli.vuoto() }; tieni(); salva(false); mostraSpesi() }
    /** Lenta. Due copie diventano una sola: vince la riga cambiata per ultima. */
    fun fondi(altra: Map<String, Any?>?): Riga = synchronized(this) { intero(Veicoli.unisci(g, altra, System.currentTimeMillis())) }
    fun metti(x: Riga) { synchronized(this) { g = intero(Veicoli.unisci(g, x, System.currentTimeMillis())) }; salva(false); segueCarburante() }

    private fun parte(k: String): MutableList<Any?> { @Suppress("UNCHECKED_CAST") return g[k] as MutableList<Any?> }
    private val costi: Riga get() { @Suppress("UNCHECKED_CAST") return g["costi"] as Riga }
    private val uso: Map<String, Any?> get() = Json.obj(g["uso"])
    val veicoli: List<Riga> get() { modifiche; return synchronized(this) { Veicoli.vive(Veicoli.lista(g, "veicoli"), null) } }
    fun veicolo(id: String?): Riga? = if (id.isNullOrEmpty()) null else veicoli.find { Veicoli.s(it, "id") == id }
    val spese: List<Riga> get() { modifiche; return synchronized(this) { Veicoli.lista(g, "spese") } }
    fun speseDi(v: Riga): List<Riga> = Veicoli.vive(spese, id(v))
    /** Quanti veicoli, rifornimenti e manutenzioni ci sono in una copia. */
    fun quanti(x: Map<String, Any?> = g): List<Int> = synchronized(this) { val v = Veicoli.vive(Veicoli.lista(x, "veicoli"), null).map { Veicoli.s(it, "id") }.toSet(); val s = Veicoli.vive(Veicoli.lista(x, "spese"), null).filter { Veicoli.s(it, "v") in v }; val c = s.count { Veicoli.s(it, "t") == "c" }; listOf(v.size, c, s.size - c) }
    fun nuovoId() = ByteArray(6).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    /** Il veicolo con cui si sta andando, in auto o in moto; null a piedi o se non è stato ancora scelto. */
    fun inUso(modo: String = m.modo): Riga? { if (modo == "piedi") return null; val l = veicoli.filter { moto(it) == (modo == "moto") }; val s = Json.str(uso[modo], ""); return l.find { id(it) == s } ?: l.singleOrNull() }
    /** Il nome corto di quello che si sta guidando; se due si chiamano uguale c'è anche l'anno. */
    fun nomeBreve(modo: String = m.modo): String { val v = inUso(modo) ?: return ""; val b = Veicoli.breve(nome(v)); val a = anno(v); return if (a > 0 && veicoli.any { id(it) != id(v) && Veicoli.breve(nome(it)) == b }) "$b ’${a.toString().takeLast(2)}" else b }
    private fun segueCarburante() { val v = inUso() ?: return; val f = Veicoli.pompa(Veicoli.al(v)); if (m.memoria.carburante != f) m.memoria.carburante = f; m.mappaCambiata() }
    /** Da adesso si va con questo. I viaggi già fatti restano a chi li ha fatti. */
    fun usa(v: Riga, strade: Boolean = true) {
        val modo = if (moto(v)) "moto" else "auto"; val prima = inUso(modo); val ora = System.currentTimeMillis() / 1000
        synchronized(this) {
            val dal = Json.obj(uso["dal"]); val d = Json.num(dal[modo], 0.0)
            if (prima != null && id(prima) != id(v)) for (x in m.storico.viaggi) if (x.modo == modo && costi[x.id] == null && (ora - d > 86400 || x.inizio >= d)) costi[x.id] = listOf(id(prima))
            if (prima == null || id(prima) != id(v) || uso[modo] != id(v)) g["uso"] = LinkedHashMap(uso).apply { put(modo, id(v)); put("dal", LinkedHashMap(dal).apply { put(modo, ora.toDouble()) }); put("m", System.currentTimeMillis().toDouble()) }
            // chi si accorge in viaggio di aver lasciato un altro veicolo: tutto il viaggio in corso è di quello giusto
            viaggio?.let { t -> if (m.modo == modo && t.v?.let(::id) != id(v)) { t.conta.passa(Veicoli.c(t.v), Veicoli.c(v)); t.v = v } }
            tratta?.let { w -> if (m.storico.inizio == w.i && w.v != id(v) && veicolo(w.v)?.let(::moto) == moto(v)) { w.conta.passa(Veicoli.c(veicolo(w.v)), Veicoli.c(v)); w.v = id(v); tieni() } }
        }
        salva(); mostraSpesi(); if (strade && m.modo != modo) m.cambiaMezzo(modo); segueCarburante(); m.rifaiFila()
    }
    fun mezzoCambiato() { segueCarburante(); viaggio?.let { t -> if (t.v == null) inUso()?.let { t.v = it } } }

    /** Aggiunge o cambia un veicolo. */
    fun salvaVeicolo(v: Riga) {
        v["m"] = System.currentTimeMillis().toDouble(); val l = parte("veicoli"); val i = synchronized(this) { val i = l.indexOfFirst { Veicoli.s(Json.obj(it), "id") == id(v) }; if (i < 0) l.add(v) else l[i] = v; i }
        modifiche++; val ora = inUso(if (moto(v)) "moto" else "auto"); if (i < 0 || ora == null) usa(v, i < 0) else { salva(); viaggio?.let { t -> if (t.v?.let(::id) == id(v)) t.v = v }; segueCarburante(); m.rifaiFila() }
        viaggio?.let { t -> if (t.v == null && inUso()?.let(::id) == id(v)) t.v = v }
    }
    /** Cambia qualche dato di un veicolo senza toccare il resto. */
    fun ritocca(v: Riga, vararg d: Pair<String, Any?>) { val i = parte("veicoli").indexOfFirst { Veicoli.s(Json.obj(it), "id") == id(v) }; if (i < 0) return; synchronized(this) { parte("veicoli")[i] = LinkedHashMap(v).apply { putAll(d); put("m", System.currentTimeMillis().toDouble()) } }; salva(); m.rifaiFila() }
    fun eliminaVeicolo(v: Riga) { val t = System.currentTimeMillis().toDouble()
        synchronized(this) { val l = parte("veicoli"); for (i in l.indices) if (Veicoli.s(Json.obj(l[i]), "id") == id(v)) l[i] = linkedMapOf<String, Any?>("id" to id(v), "x" to 1.0, "m" to t); val s = parte("spese"); for (i in s.indices) { val x = Json.obj(s[i]); if (Veicoli.s(x, "v") == id(v) && !Veicoli.via(x)) s[i] = linkedMapOf<String, Any?>("id" to x["id"], "v" to x["v"], "x" to 1.0, "m" to t) } }
        salva(); m.rifaiFila() }
    fun salvaSpesa(x: Riga) { x["m"] = System.currentTimeMillis().toDouble(); synchronized(this) { val l = parte("spese"); val i = l.indexOfFirst { Veicoli.s(Json.obj(it), "id") == id(x) }; if (i < 0) l.add(x) else l[i] = x }; salva() }
    fun togliSpesa(x: Riga) = synchronized(this) { val l = parte("spese"); val i = l.indexOfFirst { Veicoli.s(Json.obj(it), "id") == id(x) }; if (i >= 0) l[i] = linkedMapOf<String, Any?>("id" to x["id"], "v" to x["v"], "x" to 1.0, "m" to System.currentTimeMillis().toDouble()) }.also { salva() }

    // --- quanto costa ---
    private var pk = ""; private var pp: Veicoli.Prezzo? = null
    /** Il prezzo da usare: quello pagato da poco, i distributori vicini, la media italiana. */
    fun prezzo(v: Riga, f: Int = Veicoli.carbDi(v)): Veicoli.Prezzo? {
        if (f == 4) return Veicoli.n(v, "kwh").takeIf { it > 0 }?.let { Veicoli.Prezzo(it, "tuo") }
        val q = m.posizione; val k = "${id(v)} $f $modifiche ${m.raccolte.versione} ${q?.let { "%.1f %.1f".format(Locale.ROOT, it.lat, it.lon) }}"; synchronized(this) { if (k == pk) return pp }
        fun mille(b: Benzinaio) = Math.round(b.prezzi[f] * 1000).toDouble() * if (b.servito shr f and 1 == 1) -1 else 1
        val l = m.raccolte.benzinai.filter { !it.autostrada }; val vicini = if (q == null) emptyList() else m.raccolte.benzinaiVicini(q.lat, q.lon, 12_000.0, 60).filter { !it.autostrada }.take(40)
        val p = Veicoli.prezzo(spese, id(v), f, vicini.map(::mille).toDoubleArray(), l.map(::mille).toDoubleArray(), Veicoli.giorno(System.currentTimeMillis())); synchronized(this) { pk = k; pp = p }; return p
    }
    private val caselli = Collections.synchronizedMap(WeakHashMap<Route, Pedaggi.Conto>()); private val lunghi = Collections.synchronizedMap(WeakHashMap<Route, Pair<String, DoubleArray>>())
    fun pedaggio(r: Route): Pedaggi.Conto = caselli[r] ?: Pedaggi.conta(r, false).also { caselli[r] = it }
    /** Il carburante consumato arrivati a ogni punto; l'ultimo è il totale. */
    private fun lungo(v: Riga, r: Route): DoubleArray { val k = id(v) + " " + v["m"]; lunghi[r]?.let { if (it.first == k) return it.second }; return Veicoli.lungo(Veicoli.c(v), r).also { lunghi[r] = k to it } }
    /** Stima di un percorso; con una sosta si contano tutte e due le strade. Senza un veicolo c'è solo il pedaggio. Null a piedi. */
    fun costo(r: Route): Costo? {
        if (m.modo == "piedi") return null; val l = r.tratti?.toList() ?: listOf(r); val v = inUso(); val ped = l.sumOf { pedaggio(it).tot }; val senza = l.any { it.toll && pedaggio(it).tot == 0.0 }
        if (v == null || Veicoli.c(v) == null) return Costo(null, 0.0, 0, 0.0, ped, senza, null); val q = l.sumOf { lungo(v, it).last() }; val p = prezzo(v); return Costo(v, q, Veicoli.carbDi(v), p?.p ?: 0.0, ped, senza, p?.let { q * it.p + ped })
    }
    fun voce(r: Route): Itinerari.Voce { val c = costo(r); return Itinerari.Voce(r, c?.tot ?: Double.NaN, c?.ped ?: 0.0, c?.senza == true) }
    /** «diesel circa 5,5 litri» */
    fun litri(c: Costo) = "${Veicoli.nomeCarb(c.f)} circa ${quanti(c.q, c.f)}"
    /** Le parole sotto gli itinerari: da dove viene la stima. Il secondo valore è vero se manca il veicolo. */
    fun notaCosto(l: List<Route>): Pair<String, Boolean>? {
        if (m.modo == "piedi") return null; val tutti = l.mapNotNull(::costo); val c = tutti.find { it.v != null } ?: return "Dimmi che veicolo hai e ti dico quanto spendi per ogni viaggio." to true; val n = Veicoli.nomeCarb(c.f)
        return "Costo stimato ${per(Veicoli.breve(nome(c.v!!)))}" + (if (c.prezzo > 0) ", con ${if (n == "corrente") "la corrente" else if (n == "benzina") "il prezzo della benzina" else "il $n"} a ${dec(c.prezzo, 3)} €" else "") + (if (tutti.any { it.senza }) ". Il pedaggio, o una sua parte, qui non riesco a stimarlo." else if (tutti.any { it.ped > 0 }) ". Anche il pedaggio è una stima." else ".") to false
    }

    // --- in viaggio: i soldi spesi finora ---
    private class InViaggio(var v: Riga?, var r: Route, var ped: Pedaggi.Conto) { var conta = Veicoli.Conta(); var pagato = 0.0; var base = 0.0; var at = 0.0; var vera = false }
    private var viaggio: InViaggio? = null
    /** Il carburante consumato fin qui, in euro; null se non si può dire. Il pedaggio si conta a parte. */
    var spesi by mutableStateOf<Double?>(null); private set
    val elettrica: Boolean get() = Veicoli.elettrica(viaggio?.v)
    fun inizia(r: Route) { viaggio = if (m.modo == "piedi") null else InViaggio(inUso(), r, pedaggio(r)); mostraSpesi() }
    private fun dentro(t: InViaggio): Boolean { var i = t.r.cum.indexOfFirst { it > t.at }; if (i < 0) i = t.r.size() - 1; return t.r.flags[i].toInt() and Route.PEDAGGIO != 0 && t.pagato > 0 }
    /** Il percorso è cambiato: quello che si è già speso resta. */
    fun cambiato(r: Route) { val t = viaggio ?: return; if (t.r === r) return; val d = dentro(t); t.base = t.pagato; t.ped = Pedaggi.conta(r, d); t.r = r; t.at = 0.0; t.vera = false; mostraSpesi() }
    fun finito() { viaggio = null; mostraSpesi() }
    /** I soldi già contati, per riprendere un viaggio interrotto senza ripartire da zero. */
    fun spesaOra(): JSONObject? { val t = viaggio ?: return null; return JSONObject().put("v", t.v?.let(::id) ?: "").put("conta", JSONObject(Json.write(t.conta.mappa()))).put("pagato", t.pagato).put("dentro", dentro(t)) }
    fun riprendi(x: JSONObject?) { val t = viaggio ?: return; if (x == null || x.optString("v") != (t.v?.let(::id) ?: "")) return; try { t.conta = Veicoli.Conta(Json.obj(Json.parse(x.getJSONObject("conta").toString()))); t.pagato = x.optDouble("pagato", 0.0); t.base = t.pagato; t.ped = Pedaggi.conta(t.r, x.optBoolean("dentro")) } catch (e: Exception) { return }; mostraSpesi() }
    /** Un passo della guida: [d] metri in [s] secondi. Se il segnale è mancato ([salto]) vale la strada fra i due punti del percorso. */
    fun passo(d: Double, s: Double, salto: Boolean, at: Double, limite: Int, autostrada: Boolean) {
        val t = viaggio ?: return; val v = t.v; val c = Veicoli.c(v)
        if (v != null && c != null) { if (!salto) t.conta.passo(c, d, s, limite.toDouble(), autostrada) else if (t.vera && at > t.at + 50) { val q = lungo(v, t.r); t.conta.q += Geo.lungo(t.r.cum, q, at) - Geo.lungo(t.r.cum, q, t.at); t.conta.km += (at - t.at) / 1000 } }
        if (t.ped.tot > 0) { val p = maxOf(t.pagato, t.base + Pedaggi.finoA(t.ped, t.r, at)); if (!m.prova) tratta?.let { it.ped += p - t.pagato }; t.pagato = p }; t.at = at; t.vera = true; mostraSpesi()
    }
    private fun mostraSpesi() { val v = viaggio?.v; val c = Veicoli.c(v); spesi = if (v == null || c == null) null else prezzo(v)?.let { viaggio!!.conta.totale(c) * it.p } }
    /** Il veicolo del viaggio, se manca il suo consumo; serve alla pagina dei consumi. */
    val veicoloInViaggio: Riga? get() = viaggio?.v
    /** Null senza un veicolo con i suoi consumi. */
    fun conti(): Conti? {
        val t = viaggio ?: return null; val v = t.v ?: return null; val c = Veicoli.c(v) ?: return null; val q = t.conta.totale(c); val x = lungo(v, t.r); val dopo = m.dopo
        return Conti(v, Veicoli.carbDi(v), prezzo(v)?.p ?: 0.0, q, maxOf(0.0, x.last() - Geo.lungo(t.r.cum, x, t.at)) + (dopo?.let { lungo(v, it).last() } ?: 0.0), t.pagato + maxOf(0.0, t.ped.tot - Pedaggi.finoA(t.ped, t.r, t.at)) + (dopo?.let { pedaggio(it).tot } ?: 0.0), t.pagato, autonomia(v, q)?.get(0), Veicoli.media(v), t.conta.ora, t.conta.metri())
    }
    fun voceMenu(): String { val e = spesi ?: return "Quanto spendi in questo viaggio"; val p = viaggio?.pagato ?: 0.0; return "${soldi(e)} di carburante" + if (p > 0) " e ${soldi(p)} di pedaggio" else "" }

    // --- il costo di ogni viaggio, anche senza guida ---
    private class Tratta(val i: Long, var v: String, var ped: Double, val conta: Veicoli.Conta)
    private var tratta: Tratta? = null; private var scritto = 0L
    private fun tieni() { scritto = System.currentTimeMillis(); val w = tratta; val t = w?.let { JSONObject().put("i", it.i).put("v", it.v).put("ped", it.ped).put("conta", JSONObject(Json.write(it.conta.mappa()))).toString() }; scrivano.execute { try { if (t == null) inCorso.delete() else inCorso.writeText(t) } catch (e: Exception) { /* pazienza */ } } }
    /** Ogni tratto di strada vero, con o senza guida. */
    fun annota(metri: Double, s: Double, limite: Int, autostrada: Boolean, salto: Boolean) {
        val i = m.storico.inizio ?: return; if (tratta?.i != i) tratta = inUso()?.let { Tratta(i, id(it), 0.0, Veicoli.Conta()) }; val w = tratta ?: return; val c = Veicoli.c(veicolo(w.v)) ?: return
        if (salto) { w.conta.q += Veicoli.stimaViaggio(c, metri, s); w.conta.km += metri / 1000 } else w.conta.passo(c, metri, s, limite.toDouble(), autostrada); if (System.currentTimeMillis() - scritto > 20_000) tieni()
    }
    /** Il viaggio cominciato a [inizio] è finito: dopo che è stato salvato si scrive quanto è costato. */
    fun chiudiViaggio(inizio: Long): (Fatto) -> Unit {
        val w = tratta?.takeIf { it.i == inizio }; if (w != null) { tratta = null; tieni() }
        return { x -> val v = veicolo(w?.v); val c = Veicoli.c(v); val riga: List<Any?>? = if (w != null && v != null && c != null) { val q = w.conta.totale(c); listOf(id(v), giro(q, 1000), giro(q * (prezzo(v)?.p ?: 0.0), 100), giro(w.ped, 100)) } else (v ?: inUso(x.modo))?.let { listOf(id(it)) }
            if (riga != null) { synchronized(this) { costi[x.id] = riga; if (costi.size > 1500) { val ho = m.storico.viaggi.map { it.id }.toSet(); costi.keys.retainAll(ho) } }; android.os.Handler(android.os.Looper.getMainLooper()).post { salva() } } }
    }
    /** Che cosa è costato un viaggio già fatto; se allora non si contava si stima da chilometri e velocità media. */
    fun costoViaggio(x: Fatto): CostoViaggio? {
        if (x.modo == "piedi") return null; val c = Json.arr(costi[x.id]); val v = (if (c.isNotEmpty()) veicolo(Json.str(c[0], "")) else inUso(x.modo)) ?: return null
        if (c.size > 2) { val ped = if (c.size > 3) Json.num(c[3], 0.0) else 0.0; return CostoViaggio(v, Json.num(c[1], 0.0), Json.num(c[2], 0.0) + ped, ped) }; val k = Veicoli.c(v) ?: return CostoViaggio(v, 0.0, 0.0, 0.0); val q = Veicoli.stimaViaggio(k, x.metri, x.secondi); return CostoViaggio(v, q, q * (prezzo(v)?.p ?: 0.0), 0.0)
    }
    fun viaggiDi(v: Riga): List<Fatto> = m.storico.viaggi.filter { x -> costoViaggio(x)?.v?.let(::id) == id(v) }
    /** Un viaggio passato era di un altro veicolo. */
    fun assegna(x: Fatto, v: Riga) { val c = Veicoli.c(v); val ped = costoViaggio(x)?.ped ?: 0.0; costi[x.id] = if (c != null) { val q = Veicoli.stimaViaggio(c, x.metri, x.secondi); listOf(id(v), giro(q, 1000), giro(q * (prezzo(v)?.p ?: 0.0), 100), ped) } else listOf(id(v)); salva() }
    /** {km, litri} che restano, contando dall'ultimo pieno; null se non si sa. */
    fun autonomia(v: Riga, inCorsoQ: Double = 0.0): DoubleArray? {
        val u = Veicoli.ordina(speseDi(v)).find { Veicoli.s(it, "t") == "c" && Veicoli.n(it, "pieno") != 0.0 } ?: return null; if (System.currentTimeMillis() - Veicoli.quando(u) * 1000 > 45 * 864e5) return null
        val c = Veicoli.c(v); val mio = tratta?.takeIf { it.v == id(v) && c != null }?.conta?.totale(c) ?: 0.0; val miei = viaggiDi(v)
        return Veicoli.autonomia(v, spese, { a, b -> miei.sumOf { x -> if (x.fine > a && x.inizio < b) costoViaggio(x)?.q ?: 0.0 else 0.0 } + if (b == Double.POSITIVE_INFINITY) maxOf(mio, inCorsoQ) else 0.0 }, vero(v)?.l100 ?: 0.0)
    }
    /** Il consumo che esce dai rifornimenti segnati. */
    fun vero(v: Riga, righe: List<Riga> = spese): Veicoli.Vero? = Veicoli.consumoVero(righe, id(v), Veicoli.carbDi(v))

    // --- l'elenco ufficiale delle auto ---
    @Volatile private var elenco: Veicoli.Elenco? = null
    /** Lento: l'elenco delle auto vendute dal 2001, dal telefono o dalla rete. */
    @Synchronized private fun leggiElenco(): Veicoli.Elenco {
        elenco?.let { return it }; val f = File(app.filesDir, "auto.json.gz"); fun apri(b: ByteArray) = Veicoli.Elenco(java.util.zip.GZIPInputStream(b.inputStream()).use { it.readBytes() }.toString(Charsets.UTF_8))
        if (!f.exists() || System.currentTimeMillis() - f.lastModified() > 30 * 86_400_000L) for (s in SEDI) try { val b = Http.file(s + "auto.json.gz", 25_000); val e = apri(b); f.writeBytes(b); return e.also { elenco = it } } catch (e: Exception) { /* si prova l'altra copia */ }
        if (f.exists()) try { return apri(f.readBytes()).also { elenco = it } } catch (e: Exception) { f.delete() }; throw java.io.IOException("Per cercare la tua auto serve internet.")
    }
    private val lucchetto = Any()
    fun archivio(): Veicoli.Elenco = synchronized(lucchetto) { leggiElenco() }

    // --- importare e salvare ---
    /** Veicoli e spese per il file con tutti i dati, e di ritorno da un file così. Quello che c'è già resta com'è. */
    fun perFile(): JSONObject = synchronized(this) { JSONObject(Veicoli.esporta(g, null, true, true, null, BuildConfig.VERSION_NAME, java.time.Instant.now().toString())).put("costi", JSONObject(Json.write(costi))) }
    /** Lenta. Dice quante righe nuove sono entrate. */
    fun daFile(j: JSONObject): Int { if ((j.optJSONArray("veicoli")?.length() ?: 0) == 0) return 0; val l = Veicoli.leggi(j.toString(), System.currentTimeMillis())
        val r = synchronized(this) { Json.obj(Json.parse(j.optJSONObject("costi")?.toString() ?: "{}")).forEach { (k, c) -> val x = Json.arr(c); if (k !in costi && x.size in 2..8 && x[0] is String && x.drop(1).all { it is Number }) costi[k] = c }; Veicoli.importa(g, l, System.currentTimeMillis()) }
        android.os.Handler(android.os.Looper.getMainLooper()).post { importati(l.map { Veicoli.s(it.v, "id") }) }; return r[0] }
    /** Lenta. Aggiunge i veicoli scelti; restituisce {righe nuove, righe che c'erano già, viaggi ritrovati} e i veicoli toccati. */
    fun importa(l: List<Daimportare>): Pair<IntArray, List<String>> {
        val e = try { archivio() } catch (x: Exception) { null }
        for (x in l) { x.letto.meta = if (x.dove == "auto" || x.dove == "moto") null else x.dove; if (x.letto.meta == null) { x.letto.v["moto"] = if (x.dove == "moto") 1.0 else 0.0; if (Veicoli.c(x.letto.v) == null) e?.ufficiale(x.letto.v)?.let { u -> x.letto.v["c"] = Veicoli.tre(doubleArrayOf(u[0], u[1], u[2])); x.letto.v["uff"] = u[3] } } }
        val r = synchronized(this) { Veicoli.importa(g, l.map { it.letto }, System.currentTimeMillis()) }; var via = 0
        for (x in l) { val mio = x.letto.meta ?: Veicoli.s(x.letto.v, "id"); via += m.storico.riprendi(x.letto.viaggi.mapNotNull { y -> val o = Json.obj(y); val c = Json.arr(o["costo"]); synchronized(this) { if (c.isNotEmpty() && costi[Json.str(o["id"], "")] == null) costi[Json.str(o["id"], "")] = listOf<Any?>(mio) + c }; try { JSONObject(Json.write(o)) } catch (z: Exception) { null } }) }
        return intArrayOf(r[0], r[1], via) to l.map { it.letto.meta ?: Veicoli.s(it.letto.v, "id") }.distinct()
    }
    /** Dopo l'importazione: in uso ci va il veicolo con la spesa più recente, se non se ne usava già uno. */
    fun importati(ids: List<String>) { modifiche++; val l = ids.mapNotNull(::veicolo); for (moto in listOf(false, true)) if (inUso(if (moto) "moto" else "auto") == null) l.filter { moto(it) == moto }.maxByOrNull { v -> Veicoli.ordina(speseDi(v)).firstOrNull()?.let { Veicoli.s(it, "d") } ?: "" }?.let { usa(it, false) }; salva(); segueCarburante(); m.rifaiFila() }
    /** Lenta. Il file da salvare. */
    fun esporta(vid: String?, conSpese: Boolean, conCarb: Boolean, conViaggi: Boolean): String {
        val v = if (!conViaggi) null else m.storico.viaggi.mapNotNull { x -> val c = costoViaggio(x) ?: return@mapNotNull null; val o = Json.obj(Json.parse(x.json().toString())); o["v"] = id(c.v); val k = Json.arr(costi[x.id]); if (k.size > 1) o["costo"] = k.drop(1); o as Any? }
        return synchronized(this) { Veicoli.esporta(g, vid, conSpese, conCarb, v, BuildConfig.VERSION_NAME, java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date())) }
    }

    // --- fermi a un distributore ---
    /** La domanda da mostrare adesso. */
    var domanda by mutableStateOf<Rifornimento?>(null); private set
    /** Solo per le prove automatiche: un veicolo e qualche spesa inventati. */
    fun esempio(chiede: Boolean) { if (veicoli.isEmpty()) { val id = "prova1"; salvaVeicolo(linkedMapOf("id" to id, "nome" to "Auto di prova 1.6", "anno" to 2016.0, "al" to 1.0, "moto" to 0.0, "c" to Veicoli.tre(doubleArrayOf(7.0, 5.2, 6.1)), "serb" to 50.0, "chiedi" to 1.0))
            listOf(Triple("t", "2025-03-10", 180.0), Triple("b", "2025-05-31", 210.0), Triple("g", "2025-11-04", 260.0), Triple("r", "2026-02-12", 79.0), Triple("t", "2026-04-20", 195.0)).forEachIndexed { i, (q, d, e) -> salvaSpesa(linkedMapOf("id" to "s$i", "v" to id, "t" to q, "d" to d, "e" to e, "km" to 90_000.0 + i * 4_000)) }
            repeat(5) { i -> salvaSpesa(linkedMapOf("id" to "c$i", "v" to id, "t" to "c", "f" to 1.0, "d" to "2026-0${i + 4}-15", "e" to 60.0, "p" to 1.7, "l" to 35.29, "pieno" to 1.0, "km" to 106_000.0 + i * 560)) } }
        if (chiede) domanda = Rifornimento(Benzinaio("Distributore di prova", 44.49, 11.34, doubleArrayOf(1.799, 1.699, .749, 0.0), 0, 0, false), System.currentTimeMillis(), false) }
    private var fermoA: DoubleArray? = null; private var fermoDa = 0L; private var staz: Benzinaio? = null; private var chiesto = ""; private var aspetta: Rifornimento? = null
    private fun chiave(b: Benzinaio) = "%.4f,%.4f".format(Locale.ROOT, b.lat, b.lon)
    private val no = app.getSharedPreferences("distributori", 0)
    private fun chiede(): Riga? = inUso()?.takeIf { !Veicoli.elettrica(it) && !(it["chiedi"] != null && Veicoli.n(it, "chiedi") == 0.0) }
    /** Il distributore dove ci si è fermati; quelli di chi abita accanto o di chi ha già detto due volte no non contano. */
    private fun distributore(la: Double, lo: Double): Benzinaio? { val b = m.raccolte.benzinaiVicini(la, lo, 170.0, 6).find { Geo.dist(it.lat, it.lon, la, lo) <= if (it.autostrada) 160 else 60 } ?: return null; return if (no.getInt(chiave(b), 0) >= 2 || m.memoria.preferiti.any { (it.t == "casa" || it.t == "lavoro") && Geo.dist(it.a, it.o, la, lo) < 70 }) null else b }
    /** Ogni posizione vera. Da fermi si guarda se c'è un distributore; quando si riparte la domanda sparisce e torna alla fine del viaggio. */
    fun posizione(la: Double, lo: Double, v: Double, acc: Double) {
        val t = System.currentTimeMillis(); if (acc > 60 || chiede() == null || m.raccolte.benzinai.isEmpty()) return; val q = fermoA
        if (v > 2.5 || q != null && Geo.dist(q[0], q[1], la, lo) > 70) { val d = domanda; if (d != null && staz != null) { aspetta = Rifornimento(d.b, d.quando, true); domanda = null }; fermoA = null; staz = null; if (v > 2.5) return }
        if (v < 1.2 && fermoA == null) { fermoA = doubleArrayOf(la, lo); fermoDa = t }; if (fermoA == null) return; val fermo = (t - fermoDa) / 1000
        if (staz == null && fermo >= 20) { val b = distributore(la, lo); val attesa = if (m.tappaQui(la, lo)) 20 else if (m.inStrada(la, lo)) 120 else 40; if (b != null && fermo >= attesa) { val k = chiave(b) + fermoDa / 1_800_000; if (chiesto != k) { staz = b; chiesto = k; aspetta = null; domanda = Rifornimento(b, fermoDa, false); return } } }
        val a = aspetta; if (a != null && m.guida == null && fermo >= 8 && domanda == null) { aspetta = null; if (t - a.quando < 12 * 3600_000L) domanda = a }
    }
    /** Solo per le prove automatiche. */
    fun provaDomanda(b: Benzinaio) { domanda = Rifornimento(b, System.currentTimeMillis(), false) }
    fun chiudiDomanda(diNo: Boolean) { val d = domanda ?: return; domanda = null; staz = null; if (diNo) { val n = no.getInt(chiave(d.b), 0) + 1; no.edit().putInt(chiave(d.b), n).apply(); if (n == 2) m.avviso = "Va bene: qui non te lo chiedo più" } else no.edit().remove(chiave(d.b)).apply() }
    /** Il rifornimento detto nella domanda. */
    fun rifornito(d: Rifornimento, f: Int, e: Double, p: Double, pieno: Boolean) { val v = chiede() ?: inUso() ?: return
        salvaSpesa(linkedMapOf<String, Any?>("id" to nuovoId(), "v" to id(v), "t" to "c", "f" to f.toDouble(), "d" to Veicoli.giorno(d.quando), "h" to (d.quando / 1000).toDouble(), "e" to e).apply { if (p > 0) { put("p", p); put("l", giro(e / p, 100)) }; if (pieno) put("pieno", 1.0); put("dove", listOf(d.b.nome, m.diario.nomeComune(d.b.lat, d.b.lon)).filter { it.isNotEmpty() }.joinToString(", ")) })
        chiudiDomanda(false); m.avviso = "Salvato: ${soldi(e)} di ${Veicoli.nomeCarb(f)}" }

    companion object {
        private val SEDI = listOf("https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/auto/", "https://cdn.jsdelivr.net/gh/Lenotedelfaro/navigatore-italia@auto/")
        fun id(v: Riga) = Veicoli.s(v, "id"); fun nome(v: Riga) = Veicoli.s(v, "nome"); fun anno(v: Riga) = Veicoli.n(v, "anno").toInt(); fun moto(v: Riga) = Veicoli.n(v, "moto") != 0.0
        private fun giro(x: Double, k: Int) = Math.round(x * k) / k.toDouble()
        fun dec(x: Double, n: Int = 1): String = String.format(Locale.ITALY, "%,.${n}f", x)
        fun intero(x: Double): String = String.format(Locale.ITALY, "%,d", Math.round(x))
        fun soldi(x: Double) = dec(x, 2) + " €"
        fun quanti(q: Double, f: Int) = "${dec(q)} ${Veicoli.unita(f)}"
        /** «5,5 litri di diesel» */
        fun quantita(q: Double, f: Int) = "${quanti(q, f)} di ${Veicoli.nomeCarb(f)}".removeSuffix(" di corrente")
        fun uso(n: Int, uno: String, tanti: String) = if (n == 1) "1 $uno" else "${intero(n.toDouble())} $tanti"
        private fun vocale(n: String) = n.isNotEmpty() && n[0].lowercaseChar() in "aeiou"
        private val CON_ARTICOLO = Regex("(?i)^(la|il|lo|le|i|gli|mia|mio) .*|^l['’].*")
        /** «la Panda», «l’Audi»; chi ha scritto «La mia auto» l'articolo ce l'ha già. */
        fun la(n: String) = if (CON_ARTICOLO.matches(n)) n.replaceFirstChar { it.lowercaseChar() } else (if (vocale(n)) "l’" else "la ") + n; fun per(n: String) = "per " + la(n); fun con(n: String) = "con " + la(n)
        fun nomeAl(v: Riga) = Veicoli.ALIMENTAZIONI.getOrElse(Veicoli.al(v)) { "" }.let { if (it == "GPL") it else it.lowercase() }
        fun a100(v: Riga) = if (Veicoli.elettrica(v)) "kWh ogni 100 km" else if (Veicoli.pompa(Veicoli.al(v)) == 3) "kg ogni 100 km" else "litri ogni 100 km"
        fun descritto(v: Riga) = listOf(if (anno(v) > 0) "${anno(v)}" else "", nomeAl(v), if (moto(v)) "moto" else "").filter { it.isNotEmpty() }.joinToString(", ")
    }
}
/** Un veicolo letto da un file, e dove metterlo: "auto", "moto" oppure il codice di uno che c'è già. */
class Daimportare(val letto: Veicoli.Letto, var si: Boolean, var dove: String)
