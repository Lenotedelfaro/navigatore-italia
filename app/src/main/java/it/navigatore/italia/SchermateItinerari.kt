package it.navigatore.italia

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.navigatore.core.Geo
import it.navigatore.core.Itinerari
import it.navigatore.core.NavEngine
import it.navigatore.core.Veicoli
import kotlinx.coroutines.delay
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** «8,4 km», «132 km»: come nella pagina web. */
internal fun kmVia(m: Double) = if (m < 9950) String.format(Locale.ITALY, "%.1f", m / 1000).removeSuffix(",0") + " km" else Parco.intero(m / 1000) + " km"
private fun colore(k: String, scura: Boolean) = Color(Itinerari.colore(k, scura))

/** Un itinerario da toccare: nome, tempo, strade, carburante e pedaggio, uno sotto l'altro perché sono due spese diverse. */
@Composable internal fun Tessera(v: Itinerari.Scelta, l: List<Itinerari.Scelta>, on: Boolean, mod: Modifier, sotto: List<String> = emptyList(), fai: () -> Unit) { val k = LocalTinte.current; val r = v.x.r; val piu = Itinerari.ritardo(l, v); val col = colore(v.k, k.scura); val f = RoundedCornerShape(16.dp)
    @Composable fun Spesa(n: String, x: String) = Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.Bottom) { T(n, Modifier.weight(1f).padding(end = 4.dp), 13.5.sp, col = k.tenue, righe = 1); T(x, dim = 16.sp, peso = Forte, righe = 1) }
    fun soldi(x: Double) = if (x < 100) Parco.soldi(x) else "${Math.round(x)} €"
    Column(mod.clip(f).background(if (on) k.su else k.campo).border(3.dp, if (on) col else Color.Transparent, f).clickable(onClick = fai).semantics { contentDescription = v.nome + if (on) ", scelto" else "" }.padding(11.dp, 11.dp, 11.dp, 7.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(18.dp, 7.dp).background(col, RoundedCornerShape(4.dp))); T(v.nome, Modifier.padding(top = 2.dp), 15.sp, Forte, righe = 1) }
        Row(Modifier.fillMaxWidth().padding(top = 3.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { T(NavEngine.shortTime(r.seconds), Modifier.weight(1f, false), 21.sp, Forte, righe = 1); Column(Modifier.padding(start = 5.dp), horizontalAlignment = Alignment.End) { T(kmVia(r.meters), dim = 12.5.sp, col = k.tenue, righe = 1); T(if (piu <= 0) "più veloce" else if (piu < 90) "stesso tempo" else "+" + NavEngine.shortTime(piu), dim = 12.5.sp, col = k.tenue, righe = 1) } }
        val strade = remember(r) { Itinerari.inBreve(r, 34) }; if (strade.isNotEmpty()) T(strade, Modifier.padding(top = 2.dp), 14.sp, Medio, righe = 2)
        if (!v.x.tot.isNaN()) Spesa(if (l.any { it.x.r === r } && elettrico(v)) "Corrente" else "Carburante", soldi(v.x.tot - v.x.ped))
        if (l.any { it.x.ped > 0 || it.x.r.toll }) Spesa("Pedaggio", if (v.x.ped > 0) soldi(v.x.ped) else if (r.toll) "non stimato" else "0 €")
        sotto.forEach { T(it, Modifier.padding(top = 2.dp), 13.sp, col = k.tenue) }
    } }
private var elettricaOra = false
private fun elettrico(@Suppress("UNUSED_PARAMETER") v: Itinerari.Scelta) = elettricaOra

/** I riquadri, due per fila. */
@Composable internal fun Riquadri(l: List<Itinerari.Scelta>, scelto: Int, attesa: Boolean, colonne: Int = 2, sotto: (Int) -> List<String> = { emptyList() }, fai: (Int) -> Unit) { val k = LocalTinte.current
    val n = l.size + if (attesa) (if (l.size % colonne == 0) colonne else colonne - l.size % colonne) else 0
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { (0 until n).chunked(if (n == 1) 1 else colonne).forEach { fila -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(8.dp)) {
        fila.forEach { i -> if (i < l.size) Tessera(l[i], l, i == scelto, Modifier.weight(1f).fillMaxHeight(), sotto(i)) { fai(i) } else Box(Modifier.weight(1f).fillMaxHeight().heightIn(min = 80.dp).border(2.dp, k.riga, RoundedCornerShape(16.dp)).padding(12.dp), Alignment.Center) { if (i == l.size) T("Cerco altre strade…", dim = 14.sp, col = k.tenue, al = TextAlign.Center) } }
        repeat((if (n == 1) 1 else colonne) - fila.size) { Spacer(Modifier.weight(1f)) } } } } }

@Composable internal fun BoxScope.Itinerari(m: Motore, apri: (String) -> Unit) {
    val k = LocalTinte.current; val o = m.memoria; BackHandler { m.chiudiItinerari() }; val piedi = o.modo == "piedi"; var confronto by remember { mutableStateOf(false) }
    fun gira(x: String) { o.imposta(x, !o.attiva(x)); m.ricalcola() }
    DisposableEffect(Unit) { onDispose { m.foglio = 0 } }; elettricaOra = Veicoli.elettrica(m.parco.inUso())
    val l = m.lista; val ci = l.isNotEmpty(); val tante = l.size > 1; val steso = steso()
    val via: @Composable () -> Unit = { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (m.partenza == null) Bottone("Parti", Modifier.weight(1f)) { m.parti(false) } else Bottone("Avvia la simulazione", Modifier.weight(1f)) { m.parti(true) }
        if ((tante || m.cercaAltre) && !piedi) Bottone("Confronta", pieno = false) { if (tante) confronto = true }; if (m.partenza == null) Bottone("Simula", pieno = false) { m.parti(true) } } }
    Foglio(alto = { m.foglio = it }, fondo = if (steso && ci) via else null) {
        val meta = m.meta; val gia = meta?.let { x -> o.preferiti.find { Geo.dist(it.a, it.o, x.lat, x.lon) < 40 } }; var salva by remember(meta) { mutableStateOf(false) }
        Testata(meta?.nome ?: "", { Box(Modifier.padding(end = 8.dp).size(44.dp).clip(RoundedCornerShape(12.dp)).background(k.campo).clickable { if (gia != null) { o.togli(gia); m.luoghiCambiati() } else salva = !salva }.semantics { contentDescription = if (gia != null) "Togli dai preferiti" else "Salva nei preferiti" }, Alignment.Center) { Icona(Ic.STELLA, Modifier.size(24.dp), 20f, 1.8f, if (gia != null) k.primo else k.testo, gia != null) } }, m::chiudiItinerari)
        if (salva && meta != null) { T("Salva come", peso = Medio); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("preferito" to "Preferito", "casa" to "Casa", "lavoro" to "Lavoro").forEach { (id, t) -> Gettone(t, false) { o.salva(meta.copy(tipo = ""), id); m.luoghiCambiati(); salva = false; m.avviso = "Salvato" } } } }
        m.partenza?.let { T("Simulazione da ${it.nome}", dim = 15.sp, col = k.tenue) }
        m.sosta?.let { Tappa("Con sosta: ${it.nome}") { m.togliSosta() } }
        val sopra = meta != null && (meta.tipo == "benzinaio" || meta.tipo == "farmacia"); if (sopra) Dettagli(m, meta!!)
        // il mezzo in uso porta sotto il nome del veicolo: toccandolo di nuovo si cambia
        val breve = m.parco.nomeBreve(); Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(k.campo).padding(4.dp), Arrangement.spacedBy(4.dp)) { listOf("auto" to "Auto", "moto" to "Moto", "piedi" to "A piedi").forEach { (id, t) -> val on = o.modo == id; val n = if (on) breve else ""
            Column(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(9.dp)).background(if (on) k.primo else Color.Transparent).clickable { if (on && n.isNotEmpty()) apri("veicoli") else m.cambiaMezzo(id) }.semantics { contentDescription = t + if (n.isEmpty()) "" else ", $n: cambia veicolo" }, Arrangement.Center, Alignment.CenterHorizontally) { val col = if (on) k.suPrimo else k.testo; T(t, Modifier.padding(top = 2.dp), 15.sp, Medio, col, 1); if (n.isNotEmpty()) T(n, dim = 12.sp, col = col, righe = 1) } } }
        if (m.calcola && !ci) Row(Modifier.padding(vertical = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(24.dp), k.primo, 3.dp); T("Calcolo il percorso…", peso = Medio) }
        if (m.errore.isNotEmpty()) { T(m.errore, Modifier.padding(vertical = 8.dp)); Bottone("Riprova", Modifier.fillMaxWidth(), false, m::ricalcola) }
        if (ci) Riquadri(l, m.scelto, m.cercaAltre, if (steso) 1 else 2) { m.scegli(it) }
        if (m.meteo.isNotEmpty()) Box(Modifier.fillMaxWidth().background(c(0xFFF3C2), RoundedCornerShape(12.dp)).padding(14.dp, 12.dp, 14.dp, 9.dp)) { T(m.meteo, dim = 15.sp, peso = Medio, col = c(0x3A2C00)) }
        if (ci && l.size == 1 && !m.cercaAltre && !piedi && !o.attiva("panoramiche")) T(if (m.mancano) "Le altre strade non sono arrivate: questa è la più veloce adesso." else "Qui non ho trovato altre strade che abbiano senso.", dim = 14.sp, col = k.tenue)
        if (ci && !steso) via()
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            if (!piedi) { Gettone("Evita caselli", o.attiva("caselli")) { gira("caselli") }; Gettone("Evita autostrade", o.attiva("autostrade")) { gira("autostrade") }; Gettone("Panoramiche", o.attiva("panoramiche")) { gira("panoramiche") } }
            Gettone(listOf("Sterrate: evita", "Sterrate: consenti", "Sterrate: preferisci")[o.sterrate], o.sterrate > 0) { o.sterrate = (o.sterrate + 1) % 3; m.ricalcola() }
            Gettone("Evita traghetti", o.attiva("traghetti")) { gira("traghetti") }; Gettone("Altre", false) { apri("opzioni") }
        }
        if (ci) { Spiega(m, l.getOrNull(m.scelto) ?: l[0])
            val nota = m.parco.notaCosto(l.map { it.x.r }); val orari = when (m.fonte) { "TRAFFICO" -> "Traffico delle ${DateFormat.getTimeFormat(LocalContext.current).format(Date(m.oraTraffico))}, dati TomTom."; "OFFLINE" -> (if (m.online) "Calcolato sul telefono" else "Calcolato sul telefono, senza internet") + ", con i tempi tipici di quest'ora."; else -> "Tempi tipici per quest'ora: il traffico in tempo reale non è disponibile." }
            if (nota?.second == true) { Link(nota.first) { apri("veicoli") }; T(orari, dim = 13.5.sp, col = k.tenue) } else T(listOfNotNull(nota?.first, orari).joinToString(" "), dim = 13.5.sp, col = k.tenue)
            if (m.amici.accordo && m.partenza == null && o.attiva("condividi-sempre") && m.amici.amici.any { it.mostro }) T("I tuoi amici vedranno questo viaggio.", dim = 14.sp, col = k.tenue) }
        if (meta != null && !sopra) Dettagli(m, meta)
        if (ci) meta?.let { FotoStrada("Guarda la foto della strada all'arrivo", it.lat, it.lon) }
    }
    if (confronto && tante) Confronto(m, l) { confronto = false }
}
@Composable internal fun Link(t: String, mod: Modifier = Modifier, fai: () -> Unit) = T(t, mod.clickable(onClick = fai).padding(vertical = 8.dp), 16.sp, Medio, LocalTinte.current.primo)
/** Una sosta scelta, con la croce per toglierla. */
@Composable internal fun Tappa(t: String, togli: () -> Unit) { val k = LocalTinte.current; Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(k.campo).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) { T(t, Modifier.weight(1f).padding(top = 2.dp), 16.sp, Medio, righe = 2); Box(Modifier.size(46.dp).clickable(onClick = togli).semantics { contentDescription = "Togli la sosta" }, Alignment.Center) { Icona(Ic.X, Modifier.size(18.dp)) } } }

/** Le righe sotto i riquadri: quando si arriva, che strade fa, quanto costa, perché è quella consigliata. */
@Composable private fun Spiega(m: Motore, v: Itinerari.Scelta) { val k = LocalTinte.current; val r = v.x.r; val piedi = m.memoria.modo == "piedi"
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(3.dp)) {
        if (m.partenza == null) T("Arrivo alle ${m.oraBreve(r.seconds)}", dim = 17.sp, peso = Forte)
        val strade = remember(r) { Itinerari.strade(r, 4) }; if (strade.isNotEmpty()) T("Strade: " + strade.joinToString(", ") { "${it.nome} (${kmVia(it.metri)})" }, dim = 15.sp)
        if (!piedi) { val c = remember(r, m.parco.modifiche) { m.parco.costo(r) }; T((if (r.toll || v.x.ped > 0) if (v.x.ped > 0) "Pedaggio circa ${Parco.soldi(v.x.ped)}" else "Con pedaggio" else "Senza pedaggio") + (if (v.x.senza && v.x.ped > 0) ", più un tratto che non so stimare" else "") + (if (c?.v != null) ", " + m.parco.litri(c) else ""), dim = 15.sp, peso = Medio) }
        val com = listOf(if (v.x.q >= .01) "${Math.round(v.x.q * 100)}% autostrada" + (if (v.k == "a" && v.x.q < .97) ", il resto su altre strade" else "") else "", if (r.delay > 60) "traffico +${Math.round(r.delay / 60)} min" else if (r.delay >= 0) "scorrevole" else "", if (piedi) "" else if (v.x.curve > 3) "${v.x.curve} curve strette" else "poche curve", if (r.unpavedMeters > 50) NavEngine.shortDistance(r.unpavedMeters) + " sterrati" else "", if (r.ascent > 150 && r.offline) "salita ${r.ascent.toInt()} m" else "", if (r.ferry) "traghetto" else "", if (r.noti > 0.3) "tempi veri dei viaggi" else "").filter { it.isNotEmpty() }
        if (com.isNotEmpty()) T(com.joinToString(", "), dim = 15.sp, col = k.tenue)
        if (v.k == "c" && !piedi && m.lista.size > 1) perche(m.lista)?.let { T(it, dim = 15.sp) }
    } }
private fun perche(l: List<Itinerari.Scelta>): String? { val p = Itinerari.perche(l) ?: return null; val min = NavEngine.shortTime(abs(p.t)); val e = Parco.soldi(abs(p.e))
    return if (p.curve >= 15 && abs(p.t) <= 240) "Perché: ${p.curve} curve strette in meno" + (if (p.t < -60) " e arrivi $min prima" else if (p.t > 60) ", con $min in più" else ", nello stesso tempo") + "."
        else if (p.contro == null) "Perché: è la più veloce, e nessuna costa meno." else if (p.t > 60 && p.e > .3) "Perché: $min in più, ma spendi $e in meno." else if (p.t < -60) "Perché: arrivi $min prima con $e in più." else "Perché: fra tempo, spesa e curve è il compromesso migliore." }

/** Tutti i numeri delle strade proposte, e che cosa conta di più per chi guida. */
@Composable private fun Confronto(m: Motore, l: List<Itinerari.Scelta>, chiudi: () -> Unit) = Riquadro("Confronto", chiudi) { val k = LocalTinte.current; val co = remember(l, m.parco.modifiche) { l.map { m.parco.costo(it.x.r) } }
    @Composable fun Fila(nome: String, v: List<String?>, forte: Boolean = false) { if (v.all { it == null }) return; Column { Box(Modifier.fillMaxWidth().height(1.dp).background(k.riga)); T(nome, Modifier.padding(top = 5.dp), 13.sp, col = k.tenue); Row(Modifier.fillMaxWidth().padding(bottom = 3.dp), Arrangement.spacedBy(6.dp)) { v.forEach { T(it ?: "–", Modifier.weight(1f), if (l.size > 3) 14.5.sp else 16.sp, if (forte) Forte else Medio) } } } }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { l.forEach { v -> Column(Modifier.weight(1f)) { Box(Modifier.size(20.dp, 7.dp).background(colore(v.k, k.scura), RoundedCornerShape(4.dp))); T(v.nome, Modifier.padding(top = 5.dp), if (l.size > 3) 12.5.sp else 14.sp, Forte, righe = 3) } } }
    Column { Fila("Tempo", l.map { NavEngine.shortTime(it.x.r.seconds) }, true); Fila("In più", l.map { v -> Itinerari.ritardo(l, v).let { if (it < 30) "0" else NavEngine.shortTime(it) } }); Fila("Strada", l.map { kmVia(it.x.r.meters) }); Fila("Autostrada", l.map { "${Math.round(it.x.q * 100)}%" })
        Fila("Pedaggio", l.map { if (it.x.r.toll && it.x.ped <= 0) "sì" else Parco.soldi(it.x.ped) }); co.firstOrNull { it?.v != null }?.let { c -> Fila(Veicoli.nomeCarb(c.f).replaceFirstChar { it.uppercase() }, co.map { x -> x?.carburante?.let(Parco::soldi) }); Fila("Spesa", co.map { x -> x?.tot?.let(Parco::soldi) }, true) }
        Fila("Traffico", l.map { val d = it.x.r.delay; if (d > 60) "+${Math.round(d / 60)} min" else if (d >= 0) "libero" else null }); Fila("Curve strette", l.map { "${it.x.curve}" }) }
    T("Per te conta di più", Modifier.padding(top = 4.dp), 18.sp, Forte); ContaDiPiu(m)
    T("Pedaggi, carburante e curve sono stime.", dim = 14.sp, col = k.tenue) }
@Composable internal fun ContaDiPiu(m: Motore) { Scelte(listOf("tempo" to "Il tempo", "equilibrio" to "Equilibrio", "spesa" to "La spesa"), m.memoria.conta) { m.contaDiPiu(it) }; T("Da qui dipende la strada che ti consiglio: adesso un'ora in meno vale ${Itinerari.peso(m.memoria.conta).toInt()} €.", dim = 14.sp, col = LocalTinte.current.tenue) }

/** Gli itinerari mentre si guida: si aprono toccando l'orario di arrivo. */
@Composable internal fun BoxScope.StradeInViaggio(m: Motore) { val a = m.altreStrade ?: return; val k = LocalTinte.current; BackHandler { m.altreStrade = null }; elettricaOra = m.parco.elettrica
    Riquadro("Itinerari", { m.altreStrade = null }) { if (a.lista.isEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { if (a.nota.endsWith("…")) CircularProgressIndicator(Modifier.size(22.dp), k.primo, 3.dp); T(a.nota, peso = Medio) }
        else { Riquadri(a.lista, a.mia, false, if (LocalConfiguration.current.screenWidthDp > 560) 3 else 2, { i -> listOf((if (i == a.mia) "La strada di adesso, arrivi " else "Arrivi ") + "alle " + m.oraBreve(a.lista[i].x.r.seconds)) }) { m.prendi(a, it) }; T(a.nota, dim = 14.sp, col = k.tenue) } } }

/** Quanto si sta consumando: tutto quello che nel cruscotto non c'è, per non togliere spazio alla strada. */
@Composable internal fun Consumi(m: Motore, apri: (String) -> Unit, chiudi: () -> Unit) = Pagina("Consumi del viaggio", chiudi) { val k = LocalTinte.current; var giro by remember { mutableIntStateOf(0) }; LaunchedEffect(Unit) { while (true) { delay(2000); giro++ } }
    val x = remember(giro) { m.parco.conti() }; if (x == null) { val v = m.parco.veicoloInViaggio; T(if (v != null) "Manca il consumo del tuo veicolo: scrivilo e ti dico quanto spendi." else "Dimmi che veicolo hai: dal prossimo viaggio ti dico quanto spendi."); Bottone(if (v != null) "Completa i dati" else "Scegli il veicolo", Modifier.fillMaxWidth()) { apri(if (v != null) "dati" else "veicoli") }; return@Pagina }
    val arrivo = (m.finale ?: m.meta)?.nome ?: "arrivo"; val u = Veicoli.unita(x.f); T("Verso $arrivo, ${Parco.con(Parco.nome(x.v))}", col = k.tenue)
    Celle(listOf((if (x.p > 0) Parco.soldi(x.q * x.p + x.pagato) else Parco.quanti(x.q, x.f)) to "spesi finora" + (if (x.pagato > 0) " con il pedaggio" else "") + ", ${Parco.quanti(x.q, x.f)}", (if (x.p > 0) Parco.soldi((x.q + x.resta) * x.p + x.ped) else Parco.quanti(x.q + x.resta, x.f)) to "in tutto fino a $arrivo" + (if (x.ped > 0) " con il pedaggio" else "") + ", ${Parco.quanti(x.q + x.resta, x.f)}",
        (if (x.adesso > 0) "${Parco.dec(x.adesso)} $u" else "–") to "ogni 100 km, adesso", (if (x.metri > 500) "${Parco.dec(x.q / x.metri * 1e5)} $u" else "–") to "ogni 100 km, media del viaggio",
        (x.autonomia?.let { "${Parco.intero(it)} km" } ?: "–") to if (x.autonomia != null) "autonomia adesso" else "autonomia: la so dopo un pieno segnato", (x.autonomia?.let { "${Parco.intero(maxOf(0.0, it - x.resta / x.media * 100))} km" } ?: "–") to "autonomia a $arrivo"))
    if (x.ped > 0) T("Pedaggio: ${Parco.soldi(x.pagato)} finora su ${Parco.soldi(x.ped)} stimati.", col = k.tenue)
    T("Sono stime fatte con GPS, velocità e tipo di strada. Non sono dati letti dall'auto.", dim = 14.sp, col = k.tenue); Bottone("Torna alla guida", Modifier.fillMaxWidth(), fai = chiudi) }
/** Numeri grandi con sotto che cosa sono, due per fila. */
@Composable internal fun Celle(l: List<Pair<String, String>>) { val k = LocalTinte.current; Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { l.chunked(2).forEach { r -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(8.dp)) { r.forEach { (g, p) -> Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(k.campo).padding(12.dp, 11.dp, 12.dp, 8.dp)) { T(g, dim = 21.sp, peso = Forte, righe = 1); T(p, dim = 14.sp, col = k.tenue) } }; if (r.size == 1) Spacer(Modifier.weight(1f)) } } } }

/** Il cartello triangolare: curva, tornante o discesa. Stesso disegno della pagina web, in un riquadro di 36 per 34. */
private object Pericolo { fun p(d: String) = PathParser().parsePathString(d).toPath(); val fuori = p("M18 2.500 34.500 31.500H1.500Z"); val dentro = p("M18 8 29.800 28.500H6.200Z"); val giu = p("M11 26.500h15.500L11 18.500Z"); val curva = p("M21.500 25.500v-4.500q0-3-3-4.500l-2-1V13"); val tornante = p("M14 25.500v-8.500a3.500 3.500 0 0 1 7 0v4"); val punta = p("M14 13.500h4.800l-2.400-3.500Z"); val puntaT = p("M18.600 20.500h4.800L21 24Z") }
@Composable internal fun CartelloPericolo(quale: String, destra: Boolean, mod: Modifier) = Canvas(mod) { val nero = Color(0xFF161A16); val rosso = Color(0xFFC8171E); scale(size.width / 36, size.height / 34, Offset.Zero) { drawPath(Pericolo.fuori, rosso); drawPath(Pericolo.fuori, rosso, style = Stroke(3f, join = StrokeJoin.Round)); drawPath(Pericolo.dentro, Color.White)
    if (quale == "curva" || quale == "tornante") withTransform({ if (destra) { translate(36f, 0f); scale(-1f, 1f, Offset.Zero) } }) { drawPath(if (quale == "curva") Pericolo.curva else Pericolo.tornante, nero, style = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)); drawPath(if (quale == "curva") Pericolo.punta else Pericolo.puntaT, nero) } else drawPath(Pericolo.giu, nero) } }
@Composable internal fun AvvisoCurva(s: Segno, piccolo: Boolean) { val f = RoundedCornerShape(12.dp); val nero = c(0x161A16); Row(Modifier.padding(top = 8.dp).shadow(6.dp, f).background(c(0xFFC21A), f).border(2.5.dp, nero, f).then(if (piccolo) Modifier.padding(7.dp, 5.dp, 10.dp, 3.dp) else Modifier.padding(8.dp, 7.dp, 14.dp, 5.dp)), Arrangement.spacedBy(if (piccolo) 6.dp else 9.dp), Alignment.CenterVertically) {
    CartelloPericolo(s.quale, s.destra, if (piccolo) Modifier.size(28.dp, 26.dp) else Modifier.size(40.dp, 36.dp)); Column { T(s.titolo, peso = Forte, dim = if (piccolo) 15.sp else 17.sp, col = nero); if (s.nota.isNotEmpty()) T(s.nota, peso = Medio, dim = if (piccolo) 13.sp else 15.sp, col = nero) } } }

/** La domanda in fondo allo schermo, con due o tre risposte. */
@Composable internal fun ChiediDomanda(m: Motore, d: Motore.Domanda) { T(d.titolo, peso = Forte, dim = 17.sp); if (d.testo.isNotEmpty()) T(d.testo, dim = 15.sp)
    d.terzo?.let { (t, f) -> Bottone(t, Modifier.fillMaxWidth(), false) { m.rispondi(d, f) } }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone(d.si, Modifier.weight(1f)) { m.rispondi(d, d.fsi) }; Bottone(d.no, Modifier.weight(1f), false) { m.rispondi(d, d.fno) } } }

/** L'assistente a voce: che cosa ha capito, la risposta e i tasti per chi non può parlare. */
@Composable internal fun BoxScope.Voce(m: Motore) { val a = m.assistente; val v = a.vista; val k = LocalTinte.current; val steso = steso()
    if (v != null) { BackHandler { a.lascia() }; val f = RoundedCornerShape(18.dp)
        Column(Modifier.align(if (steso) Alignment.BottomEnd else Alignment.BottomCenter).then(if (steso) Modifier.safeDrawingPadding().padding(end = 52.dp) else Modifier.navigationBarsPadding()).padding(10.dp).widthIn(max = if (steso) 400.dp else 460.dp).fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * .8).dp).shadow(12.dp, f).background(k.su, f).clickable(enabled = false) {}.verticalScroll(rememberScrollState()).padding(14.dp), Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).background(when (a.io) { "ascolta" -> c(0xC8171E); "fermo" -> k.campo; else -> k.primo }, CircleShape), Alignment.Center) { if (a.io == "pensa") CircularProgressIndicator(Modifier.size(24.dp), k.suPrimo, 3.dp) else Icona(if (a.io == "parla") Ic.VOCE else Ic.MICROFONO, col = when (a.io) { "ascolta" -> Color.White; "fermo" -> k.testo; else -> k.suPrimo }) }
                Column(Modifier.weight(1f)) { if (v.detto.isNotEmpty()) T("“${v.detto}”", dim = 14.sp, col = k.tenue, righe = 2); T(v.testo, dim = 18.sp, peso = Forte); if (v.sotto.isNotEmpty()) T(v.sotto, dim = 14.sp, col = k.tenue) }
                if (v.croce) Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(k.campo).clickable { a.lascia() }.semantics { contentDescription = "Chiudi" }, Alignment.Center) { Icona(Ic.X, Modifier.size(20.dp)) } }
            v.tasti.chunked(maxOf(1, v.colonne)).forEach { r -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { r.forEach { t -> Box(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(if (t.si) k.primo else k.campo).clickable { t.fai() }.padding(8.dp, 6.dp), Alignment.Center) { T(t.testo, Modifier.padding(top = 2.dp), 15.sp, Medio, if (t.si) k.suPrimo else k.testo, 2, TextAlign.Center) } }; repeat(maxOf(1, v.colonne) - r.size) { Spacer(Modifier.weight(1f)) } } }
            if (v.nota.isNotEmpty()) T(v.nota, dim = 13.5.sp, col = k.tenue)
            if (a.io == "ascolta" || a.io == "fermo") Link("Tutto quello che puoi dire") { a.lascia(); m.esempi = true }
        } }
    if (m.esempi && !m.auto) Riquadro("Che cosa puoi dire", { m.esempi = false }) { Assistente.ESEMPI.forEach { (t, l) -> T(t, Modifier.padding(top = 4.dp), 18.sp, Forte); l.forEach { T("“$it”", dim = 16.sp) } }; T("Tocca il microfono e parla. La voce la capisce il servizio del telefono: senza internet funziona solo se hai scaricato l'italiano.", dim = 14.sp, col = k.tenue) } }
