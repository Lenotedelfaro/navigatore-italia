package it.navigatore.italia

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import it.navigatore.core.Http
import it.navigatore.core.Route
import it.navigatore.core.StreetNames
import it.navigatore.core.Tornanti
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Il cartello da mostrare: [quale] è curva, tornante oppure giu. */
data class Segno(val tra: Double, val quale: String, val destra: Boolean, val titolo: String, val nota: String)

/** Curve strette e discese ripide davanti a chi guida: stime dalla forma della strada e dal terreno, mai una certificazione. */
class Pericoli(private val m: Motore) {
    private var r: Route? = null; private var curve: Tornanti.Curve? = null; private var avvisi = Tornanti.Avvisi(); private val pendii = ArrayList<Tornanti.Discesa>()
    private var fin = 0.0; private var cerca = false; private var dopo = 0L; private var zitto = 0L; private var voce = 0L; private var passate = -1
    /** Che cosa mostrare adesso; null se la strada davanti è tranquilla. */
    var segno by mutableStateOf<Segno?>(null); private set
    /** Cambia quando i tratti in giallo sulla mappa vanno ridisegnati. */
    var disegno by mutableIntStateOf(0); private set
    /** La mappa sa dove sono gallerie e ponti: vero, falso, oppure null finché quel pezzo non è arrivato. */
    var sospeso: (List<DoubleArray>) -> Boolean? = { null }

    /** La prossima discesa ripida, se se ne conosce una. */
    fun discesa(at: Double): Tornanti.Discesa? = synchronized(pendii) { pendii.firstOrNull { it.da > at && it.no != true } }
    fun finito() { r = null; curve = null; pendii.clear(); segno = null; avvisi = Tornanti.Avvisi(); disegno++ }
    /** I tratti ancora da fare, come linee {lat, lon}. */
    fun tratti(at: Double): List<List<DoubleArray>> { val x = r ?: return emptyList(); val c = curve ?: return emptyList(); return (c.forti().filter { it.a > at }.map { it.da to it.a } + synchronized(pendii) { pendii.filter { it.a > at && it.no != true }.map { it.da to it.a } }).map { (da, a) -> pezzo(x, da, a) } }
    private fun pezzo(x: Route, da: Double, a: Double): List<DoubleArray> { val l = ArrayList<DoubleArray>(); l += StreetNames.pointAt(x, da); for (i in 1 until x.size()) if (x.cum[i] > da && x.cum[i] < a) l += doubleArrayOf(x.lat[i], x.lon[i]); l += StreetNames.pointAt(x, a); return l }
    private fun quanti(at: Double) = (curve?.forti()?.count { it.a > at } ?: 0) + synchronized(pendii) { pendii.count { it.a > at } }

    /** Che cosa c'è davanti: lo dice a voce se serve. [parlato]: la guida ha appena detto qualcosa. [velox]: metri dall'autovelox, che se è più vicino copre il cartello. */
    fun guarda(x: Route, at: Double, v: Double, su: Boolean, parlato: Boolean, velox: Double) {
        val scelta = m.memoria.curve; if (scelta == "spenti" || m.modo == "piedi") { if (r != null) finito(); return }
        if (r !== x) { r = x; synchronized(pendii) { pendii.clear() }; curve = Tornanti.Curve(x, scelta == "tornanti").also { it.avanti(at) }; fin = maxOf(0.0, at - 100); dopo = 0; passate = quanti(at); disegno++ } else if (curve!!.avanti(at)) { passate = quanti(at); disegno++ }
        if (scelta == "normale" && fin < x.meters && at > fin - 7000) discese()
        val n = quanti(at); if (n != passate) { passate = n; disegno++ }
        if (!su) { segno = null; return }
        val ora = System.currentTimeMillis(); if (parlato) zitto = ora + 3500; val occupata = ora < zitto; val c = avvisi.guarda(curve, at, v, ora.toDouble(), occupata)
        if (c != null && c.di.isNotEmpty()) { zitto = ora + 4500; m.parla(c.di) }
        val p = synchronized(pendii) { pendii.firstOrNull { it.da > at - 30 && it.no != true } }; val d = if (p != null) maxOf(0.0, p.da - at) else 1e9; val vede = maxOf(200.0, v * 14)
        if (p != null && d < vede && p.no == null) p.no = sospeso(generateSequence(p.da) { it + 40 }.takeWhile { it <= minOf(p.a, p.da + 400) }.map { StreetNames.pointAt(x, it) }.toList())
        val certa = p != null && d < vede && p.no != true && (p.no == false || d < maxOf(120.0, v * 8))
        if (certa && !p!!.detta && !occupata && c?.di.isNullOrEmpty()) { p.detta = true; if (ora - voce > 90_000 && d > v * 3) { voce = ora; zitto = ora + 5500; m.parla(Tornanti.frasePendio(p, d)) } }
        val s = if (c != null && c.d <= d) Tornanti.scritta(c.c, c.d).let { Segno(c.d, if (c.c.tipo == "tornante") "tornante" else "curva", c.c.destra, it[0], it[1]) } else if (certa) Tornanti.scrittaPendio(p, d).let { Segno(d, "giu", false, it[0], it[1]) } else null
        segno = s?.takeIf { velox >= it.tra }
    }
    /** Le altezze del terreno si chiedono venti chilometri alla volta: se non arrivano, le discese non si annunciano e il resto funziona uguale. */
    private fun discese() {
        if (cerca || !m.online || System.currentTimeMillis() < dopo) return; val x = r ?: return; val da = fin; val a = minOf(x.meters + 1, da + 20_000); cerca = true
        m.viewModelScope.launch { try { val l = withContext(Dispatchers.IO) { Tornanti.discese(x, da, a) { u -> Http.file(u, 12_000) } }; if (r === x) { synchronized(pendii) { pendii.addAll(l) }; fin = a; if (l.isNotEmpty()) { passate = quanti(da); disegno++ } } } catch (e: CancellationException) { throw e } catch (e: Exception) { dopo = System.currentTimeMillis() + 60_000 } finally { cerca = false } }
    }
}
