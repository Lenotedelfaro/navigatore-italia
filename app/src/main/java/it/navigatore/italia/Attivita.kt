package it.navigatore.italia

import android.content.Context
import it.navigatore.core.Geo
import it.navigatore.core.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream

/**
 * Negozi e attività di tutta Italia dall'archivio libero Overture Maps, divisi in zone piccole (tools/attivita.py).
 * Il telefono scarica le zone vicine e quelle del comune scritto, le conserva e cerca da solo: quello che si scrive non esce da qui.
 * Stesse regole della pagina web (attivita.js).
 */
class Attivita(c: Context) {
    private class Zona(val nome: String, val s: Double, val w: Double, val lato: Double, val n: Int) {
        fun lontana(la: Double, lo: Double) = Geo.dist(la, lo, la.coerceIn(s, s + lato), lo.coerceIn(w, w + lato))
    }
    private class Comune(val chiave: String, val lat: Double, val lon: Double, val n: Int)
    private class Foglio(val data: String, val s: Double, val w: Double, val comuni: List<String>, val generi: List<String>, val righe: List<String>) {
        val nomi = Array(righe.size) { i -> chiave(righe[i].substringBefore('\t')) }; val kc = comuni.map(::chiave); val kg = generi.map(::chiave)
        /** Quelle che hanno un simbolo sulla mappa e una posizione precisa: riga, tipo, latitudine, longitudine, sicurezza. */
        val punti: List<Punto> by lazy { righe.indices.mapNotNull { i -> val d = righe[i].split('\t'); val t = TIPO[generi[d[3].toInt()].substringBefore('|')]; if (t == null || d[6].endsWith("i")) null else Punto(d[0], t, s + d[4].toInt() / 1e5, w + d[5].toInt() / 1e5, d[6][0] - '0') } }
    }
    class Punto(val nome: String, val tipo: String, val lat: Double, val lon: Double, val sicuro: Int)
    /** Vero se l'archivio c'è: la mappa usa quello al posto dei suoi pochi simboli. */
    val pronto: Boolean get() = data.isNotEmpty() || File(dir, "indice.json").exists()
    /** Bar, tabacchi e negozi entro [raggio] metri, fra le zone in memoria: i più vicini e sicuri per primi. */
    fun sullaMappa(la: Double, lo: Double, raggio: Double, quali: Set<String>, max: Int = 260): List<Punto> = aperte.values.flatMap { f -> f.punti.mapNotNull { x -> if (x.tipo !in quali || Math.abs(x.lat - la) * 111_000 > raggio) null else { val d = Geo.dist(la, lo, x.lat, x.lon); if (d < raggio) d / raggio * 6 - x.sicuro to x else null } } }.sortedBy { it.first }.take(max).map { it.second }
    /** Lento. Apre le zone attorno a ciò che si guarda. */
    fun attorno(la: Double, lo: Double, raggio: Double, rete: Boolean) { if (elenco(rete)) intorno(la, lo, raggio, 25_000).forEach { apri(it, rete) } }
    private val dir = File(c.filesDir, "attivita").apply { mkdirs() }; private val porta = Mutex()
    @Volatile private var data = ""; private var zone: List<Zona> = emptyList(); private var comuni: List<Comune> = emptyList(); @Volatile private var provato = 0L
    private val aperte = ConcurrentHashMap<String, Foglio>()

    /** Lento. L'elenco delle zone e dei comuni si rinnova ogni settimana; senza rete vale quello salvato. */
    private fun elenco(rete: Boolean): Boolean {
        val f = File(dir, "indice.json"); if (data.isEmpty() && f.exists()) try { leggi(f.readText()) } catch (e: Exception) { f.delete() }
        if (rete && (data.isEmpty() || System.currentTimeMillis() - f.lastModified() > 7 * 86400_000L) && System.currentTimeMillis() - provato > 600_000L) { provato = System.currentTimeMillis()
            try { val t = Http.get(SEDE + "indice.json", 20_000); leggi(t); val x = File(dir, "indice.nuovo"); x.writeText(t); x.renameTo(f) } catch (e: Exception) { android.util.Log.i("navigatore", "attività: ${e.message}") } }
        return data.isNotEmpty()
    }
    private fun leggi(t: String) { val j = JSONObject(t); val z = j.getJSONArray("zone"); val c = j.getJSONArray("comuni"); val d = j.getString("data")
        zone = List(z.length()) { i -> val x = z.getJSONArray(i); Zona(x.getString(0), x.getDouble(1), x.getDouble(2), x.getDouble(3), x.getInt(4)) }
        comuni = List(c.length()) { i -> val x = c.getJSONArray(i); Comune(parole(x.getString(0)).joinToString(" "), x.getDouble(2), x.getDouble(3), x.getInt(4)) }
        if (d != data) aperte.clear(); data = d }

    /** Le zone intorno a un punto, dalla più vicina, finché bastano. */
    private fun intorno(la: Double, lo: Double, raggio: Double, quante: Int): List<Zona> { var n = 0
        return zone.map { it.lontana(la, lo) to it }.filter { it.first < raggio }.sortedBy { it.first }.map { it.second }.takeWhile { z -> (n < quante).also { n += z.n } } }
    private fun file(z: Zona) = File(dir, z.nome + ".gz")
    private fun foglio(b: ByteArray): Foglio { val l = GZIPInputStream(ByteArrayInputStream(b)).bufferedReader().readText().split('\n'); val t = l[0].split('|'); return Foglio(t[0], t[1].toDouble(), t[2].toDouble(), l[1].split('|'), l[2].split(';'), l.subList(3, l.size)) }
    /** Lento. Vero se la zona non era ancora in memoria; la copia di un archivio più vecchio vale solo se la nuova non arriva. */
    private fun apri(z: Zona, rete: Boolean): Boolean { if (aperte.containsKey(z.nome)) return false
        val f = file(z); val mia = if (f.exists()) try { foglio(f.readBytes()) } catch (e: Exception) { f.delete(); null } else null
        if (mia != null && (mia.data == data || !rete)) { aperte[z.nome] = mia; return true }
        val nuova = if (rete) try { val b = Http.file(SEDE + z.nome + ".gz", 20_000); foglio(b).also { salva(f, b) } } catch (e: Exception) { null } else null
        aperte[z.nome] = nuova ?: mia ?: return false; return true }
    private fun salva(f: File, b: ByteArray) { val x = File(dir, f.name + ".nuovo"); x.writeBytes(b); x.renameTo(f) }

    /** Il comune scritto insieme al nome, per esempio "calzature ariano". */
    private fun comuneDetto(q: List<String>, la: Double, lo: Double): Comune? { if (q.size < 2) return null; var m: Comune? = null; var mv = -1e9
        for (i in q.indices) for (j in q.size downTo i + 1) { if (j - i == q.size) continue; val t = q.subList(i, j).joinToString(" "); if (t.length < 4) continue
            for (c in comuni) { if (!c.chiave.startsWith(t) || c.chiave.length > t.length && c.chiave[t.length] != ' ' && j != q.size) continue
                val v = (if (c.chiave == t) 6.0 else 0.0) + t.length + Math.log10(c.n + 1.0) * 2 - Math.log1p(Geo.dist(la, lo, c.lat, c.lon) / 60000) * 3; if (v > mv) { mv = v; m = c } } }
        return m }

    /** Porta in memoria le zone che servono; vero se ne è arrivata qualcuna nuova. */
    suspend fun porta(t: String, la: Double, lo: Double, rete: Boolean): Boolean = porta.withLock { coroutineScope {
        if (!async(Dispatchers.IO) { elenco(rete) }.await()) return@coroutineScope false
        val c = comuneDetto(domanda(t), la, lo); val la1 = if (c == null) emptyList() else intorno(c.lat, c.lon, 9000.0, 30_000); val qui = intorno(la, lo, 40_000.0, 100_000); var nuove = false; val quattro = Semaphore(5)
        for (l in listOf(la1, qui)) nuove = l.map { z -> async(Dispatchers.IO) { quattro.withPermit { apri(z, rete) } } }.awaitAll().any { it } || nuove
        if (aperte.size > 120) { val tieni = (la1 + qui).map { it.nome }.toSet(); aperte.keys.retainAll(tieni) }
        nuove } }

    /** Cerca fra le zone già in memoria: ogni parola deve stare nel nome, nel genere o nel comune. */
    fun cerca(t: String, la: Double, lo: Double, quanti: Int = 8): List<Luogo> {
        val q = domanda(t); if (q.isEmpty() || aperte.isEmpty()) return emptyList(); val k = q.map { " $it" }; val uno = q.size == 1 && q[0].length < 3; val inizio = k.joinToString("")
        class Trovata(val v: Double, val d: List<String>, val f: Foglio, val la: Double, val lo: Double)
        val o = java.util.PriorityQueue<Trovata>(quanti + 1, compareBy { it.v })
        for (f in aperte.values) { val dc = f.kc.map { c -> BooleanArray(k.size) { c.contains(k[it]) } }; val dg = f.kg.map { g -> BooleanArray(k.size) { g.contains(k[it]) } }
            for (i in f.nomi.indices) { val n = f.nomi[i]; var v = 0.0; var forte = false; var paese = false; var d: List<String>? = null; var no = false
                for (j in k.indices) { val a = n.indexOf(k[j]); if (a >= 0) { v += if (n[a + k[j].length] == ' ') 3.0 else 2.0; forte = true; continue }; if (uno) { no = true; break }
                    val x = d ?: f.righe[i].split('\t').also { d = it }
                    if (dg[x[3].toInt()][j]) { v += 1.7; forte = true } else if (dc[x[2].toInt()][j]) { v += .4; paese = true } else { no = true; break } }
                if (no || !forte) continue; val x = d ?: f.righe[i].split('\t'); val a = f.s + x[4].toInt() / 1e5; val b = f.w + x[5].toInt() / 1e5; val km = Geo.dist(la, lo, a, b) / 1000
                o += Trovata(v / k.size * 10 + (x[6][0] - '0') * .35 - Math.log1p((if (paese) minOf(km, 5.0) else km) / 3) * 3.2 + if (n.startsWith(inizio)) 4 else 0, x, f, a, b); if (o.size > quanti) o.poll() } }
        return o.sortedByDescending { it.v }.map { r -> val c = r.f.comuni[r.d[2].toInt()]; Luogo(r.d[0], listOf(r.f.generi[r.d[3].toInt()].substringBefore('|'), r.d[1], c).filter { it.isNotEmpty() }.joinToString(", "), r.la, r.lo, if (r.d[6].endsWith("i")) INDICATIVO + r.d[1] + "|" + c else "") }
    }

    /** Lento. Conserva le attività delle regioni di cui è salvata la mappa: [aree] sono ovest, sud, est e nord. */
    fun conserva(aree: List<DoubleArray>, rete: Boolean) { if (aree.isEmpty() || !elenco(rete) || !rete) return; val fatto = File(dir, "regioni"); val chiave = data + aree.map { it.joinToString() }.sorted().joinToString(";"); if (fatto.exists() && fatto.readText() == chiave) return
        var mancano = 0; var arrivate = 0
        for (z in zone) { if (aree.none { a -> z.w < a[2] && z.w + z.lato > a[0] && z.s < a[3] && z.s + z.lato > a[1] }) continue; val f = file(z)
            if (f.exists() && try { GZIPInputStream(f.inputStream()).bufferedReader().use { it.readLine() }.startsWith("$data|") } catch (e: Exception) { false }) continue
            try { val b = Http.file(SEDE + z.nome + ".gz", 20_000); salva(f, b); arrivate++ } catch (e: Exception) { if (++mancano > 20) break } }
        android.util.Log.i("navigatore", "attività delle regioni: $arrivate zone arrivate, $mancano mancano"); if (mancano == 0) fatto.writeText(chiave) }
    val quante get() = aperte.values.sumOf { it.righe.size }

    companion object {
        private const val SEDE = "https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/attivita/"
        /** Tipo dei luoghi di cui si conosce solo il centro della via o del paese; seguono via e comune. */
        const val INDICATIVO = "indicativo:"
        private val TIPO: Map<String, String> = HashMap<String, String>().apply {
            "Ristorante;Ristorante di pesce;Ristorante giapponese;Ristorante cinese;Braceria".split(';').forEach { put(it, "ristoranti") }; "Bar;Caffetteria;Pub;Birreria;Lounge bar;Cocktail bar".split(';').forEach { put(it, "bar") }; "Tabaccheria;Bar tabacchi".split(';').forEach { put(it, "tabacchi") }
            "Abbigliamento;Abbigliamento bambini;Abbigliamento donna;Abbigliamento firmato;Abbigliamento sportivo;Abbigliamento uomo;Abbigliamento usato;Abiti da sposa;Accessori moda;Alimentari;Apparecchi acustici;Articoli da regalo;Articoli per feste;Articoli per l'infanzia;Articoli sportivi;Arredamento;Biancheria;Biciclette;Biologico;Boutique;Bricolage;Caccia e pesca;Caramelle;Cartoleria;Casalinghi;Colorificio;Dischi;Discount;Edicola;Elettrodomestici;Elettronica;Enoteca;Erboristeria;Ferramenta;Fioraio;Fiori e regali;Frutta e verdura;Fumetteria;Gelateria;Giocattoli;Gioielleria;Illuminazione;Intimo;Libreria;Macelleria;Materassi;Materiale elettrico;Mercatino dell'usato;Mercato;Minimarket;Mobilificio;Negozio;Negozio di animali;Negozio di computer;Negozio di fotografia;Negozio di scarpe;Orologeria;Ottica;Panificio;Parafarmacia;Pasticceria;Pelletteria;Pescheria;Prodotti per capelli;Prodotti tipici;Profumeria;Ricambi auto;Salumeria;Sanitaria;Sigarette elettroniche;Souvenir;Strumenti musicali;Telefonia;Tessuti;Usato;Valigeria;Videogiochi;Vivaio".split(';').forEach { put(it, "negozi") } }
        private val VUOTE = setOf("di", "del", "della", "dei", "a", "ad", "al", "in", "il", "la", "e", "da", "negozio", "negozi")
        private fun domanda(t: String): List<String> { val q = parole(t, false); return q.filter { it !in VUOTE }.ifEmpty { q } }
        fun piatto(s: String): String { var semplice = true; for (c in s) if (c.code > 127) { semplice = false; break }
            val t = if (semplice) s else Normalizer.normalize(s, Normalizer.Form.NFD); val o = StringBuilder(t.length); var spazio = false
            for (x in t) { val c = if (x in 'A'..'Z') x + 32 else x; if (c in 'a'..'z' || c in '0'..'9') { if (spazio && o.isNotEmpty()) o.append(' '); spazio = false; o.append(c) } else if (c.code < 0x300 || c.code > 0x36f) spazio = true }
            return o.toString() }
        /** Le parole di un nome senza accenti; le sigle puntate contano anche unite: "P.M. Calzature" vale "pm calzature". */
        fun parole(t: String, sigle: Boolean = true): List<String> { val l = piatto(t).split(' ').filter { it.isNotEmpty() }; if (!sigle || l.none { it.length == 1 }) return l; val o = ArrayList<String>(); val u = StringBuilder()
            for (x in l + "..") { if (x.length == 1 && x[0] >= 'a') { u.append(x); continue }; if (u.length > 1) o += u.toString(); u.clear() }; return o + l }
        private fun chiave(s: String) = " " + parole(s).joinToString(" ") + " "
        /** Vero se ogni parola scritta comincia una parola del luogo. */
        fun somiglia(t: String, nome: String): Boolean { val q = parole(t, false); val p = parole(nome); return q.isNotEmpty() && q.all { a -> p.any { it.startsWith(a) } } }
    }
}
