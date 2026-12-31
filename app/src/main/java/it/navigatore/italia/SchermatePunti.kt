package it.navigatore.italia

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.navigatore.core.Aperture
import it.navigatore.core.Geo
import it.navigatore.core.NavEngine
import it.navigatore.core.Punti
import it.navigatore.core.Punti.Punto
import kotlinx.coroutines.delay
import java.util.Calendar

private fun tinta(s: String): Color { val h = s.removePrefix("#"); return Color(0xFF000000 or (if (h.length == 3) h.map { "$it$it" }.joinToString("") else h).toLong(16)) }
/** Il simbolo di una categoria, uguale a quello sulla mappa. */
@Composable internal fun Simbolo(k: String, lato: Dp = 28.dp, chiaro: Boolean = false) { val g = remember(k) { Punti.SEGNI.find { it[0] == k } } ?: return; val p = remember(k) { PathParser().parsePathString(g[7]).toPath() }
    Canvas(Modifier.size(lato)) { val a = if (chiaro) .55f else 1f; scale(size.width / 26, size.height / 26, Offset.Zero) { val r = CornerRadius(g[6].toFloat()); drawRoundRect(tinta(g[1]), Offset(1f, 1f), Size(24f, 24f), r, alpha = a); drawRoundRect(tinta(g[2]), Offset(1f, 1f), Size(24f, 24f), r, Stroke(2f), a)
        if (g[5] != "none") drawPath(p, tinta(g[5]), a); drawPath(p, tinta(g[3]), a, Stroke(g[4].toFloat(), cap = StrokeCap.Round, join = StrokeJoin.Round)) } } }

/** Il tasto sotto la ricerca: quante categorie si vedono, e il menu per sceglierle. */
@Composable internal fun TastoPunti(m: Motore) { val k = LocalTinte.current; val f = RoundedCornerShape(19.dp); val n = m.punti.accese
    Row(Modifier.shadow(3.dp, f).height(42.dp).background(k.su, f).clip(f).clickable { m.punti.menu = true }.semantics { contentDescription = "Scegli i punti sulla mappa, " + if (n == 1) "una categoria accesa" else "$n categorie accese" }.padding(start = 11.dp, end = 8.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
        Icona("M12 21.500s7-6.200 7-11.700a7 7 0 0 0-14 0c0 5.500 7 11.700 7 11.700zM12 10v.01", Modifier.size(20.dp), 24f, 2.4f); T("Punti", Modifier.padding(top = 2.dp), 15.sp, Medio); Box(Modifier.size(24.dp).background(k.primo, CircleShape), Alignment.Center) { T("$n", Modifier.padding(top = 2.dp), 13.sp, Forte, k.suPrimo) } } }

/** Il menu dei punti, un gruppo di posti vicini oppure la scheda di uno solo. */
@Composable internal fun BoxScope.SchedaPunti(m: Motore, zoom: () -> Double) { val u = m.punti
    if (u.menu) MenuPunti(m, zoom) else { val g = u.gruppo; val x = u.scelto; if (x != null && m.guida == null) SchedaPunto(m, x, if (g != null) ({ u.scelto = null }) else u::chiudi) else if (g != null && x == null) Gruppo(m, g) } }

@Composable private fun Leva(t: String, on: Boolean, mod: Modifier = Modifier, fai: (Boolean) -> Unit) { val k = LocalTinte.current; Row(mod.fillMaxWidth().heightIn(min = 46.dp).toggleable(on, role = Role.Switch, onValueChange = fai), verticalAlignment = Alignment.CenterVertically) { T(t, Modifier.weight(1f).padding(end = 12.dp), 15.sp, Medio); Pomello(on, k) } }
@Composable private fun Pomello(on: Boolean, k: Tinte, piccolo: Boolean = false) { val w = if (piccolo) 30.dp else 46.dp; val h = if (piccolo) 18.dp else 27.dp; Box(Modifier.size(w, h).background(if (on) k.ok else k.tenue, RoundedCornerShape(14.dp)).padding(if (piccolo) 2.dp else 3.dp), if (on) Alignment.CenterEnd else Alignment.CenterStart) { Box(Modifier.size(h - if (piccolo) 4.dp else 6.dp).background(Color.White, CircleShape)) } }
/** Tutte le categorie in un posto solo. Nell'elenco un tocco non accende i simboli: apre i più vicini. */
@Composable private fun BoxScope.MenuPunti(m: Motore, zoom: () -> Double) { val k = LocalTinte.current; val u = m.punti; BackHandler { u.chiudi() }; var elenco by remember { mutableStateOf(false) }; var ultima by remember { mutableStateOf("" to 0) }; var nota by remember { mutableStateOf("") }
    LaunchedEffect(ultima) { if (ultima.first.isNotEmpty()) { nota = ""; nota = u.spiega(ultima.first, zoom()) } }
    Foglio { Testata("Punti sulla mappa", chiudi = u::chiudi)
        if (m.guida == null) Scelte(listOf(false to "Sulla mappa", true to "Elenco dei vicini"), elenco) { elenco = it }
        if (!elenco) { T("Mostra fino a", dim = 17.sp, peso = Forte); Scelte(Punti.RAGGI.map { it to "$it km" }, u.km) { u.km = it }; Leva("In viaggio, solo lungo il percorso", u.strada) { u.strada = it }
            val si = Punti.CATEGORIE.keys.any(u::acceso); Leva(if (si) "Punti accesi" else "Punti spenti", si) { u.tutti(it) } }
        if (nota.isNotEmpty() && !elenco) T(nota, dim = 14.5.sp, peso = Medio, col = k.terra)
        for (g in Punti.GRUPPI) { T(g[0], Modifier.padding(top = 2.dp), 17.sp, Forte); g.drop(1).filter { !elenco || it !in Punti.FERMI }.chunked(3).forEach { r -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(8.dp)) {
            r.forEach { c -> val on = u.acceso(c); val f = RoundedCornerShape(12.dp); Column(Modifier.weight(1f).fillMaxHeight().heightIn(min = 68.dp).clip(f).background(k.campo).border(2.5.dp, if (on && !elenco) k.ok else k.campo, f).then(if (elenco) Modifier.clickable { u.chiudi(); m.apriVicini = c } else Modifier.toggleable(on, role = Role.Switch) { u.accendi(c, it); ultima = c to ultima.second + 1 }).padding(7.dp, 7.dp, 7.dp, 4.dp), Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Simbolo(c, 27.dp, !on && !elenco); if (!elenco) Pomello(on, k, true) }; T(Punti.nome(c), Modifier.padding(top = 5.dp), 13.sp, Medio, righe = 2) } }
            repeat(3 - r.size) { Spacer(Modifier.weight(1f)) } } } }
        T(if (elenco) "Tocca una voce: si apre l'elenco dei più vicini, anche se sulla mappa è spenta." else "I simboli vicini si uniscono in uno solo col numero. Si separano avvicinando la mappa.", dim = 14.sp, col = k.tenue)
    } }

internal fun lontano(m: Motore, x: Punto) = m.posizione?.let { NavEngine.shortDistance(Geo.dist(it.lat, it.lon, x.lat, x.lon)) } ?: ""
@Composable private fun NotiziePunto(m: Motore, x: Punto) { val k = LocalTinte.current; val l = remember(x) { m.punti.notizie(x) }; if (x.x != null) Dettagli(m, m.punti.luogo(x)) else { l.forEach { T(it, dim = 15.5.sp, peso = Medio) }; if (x.k !in Punti.FERMI) T(m.punti.fonte(x), dim = 13.sp, col = k.tenue); if (x.altro.startsWith("Sede")) Ritiro(x.k) } }
/** Dei negozi dove GLS e BRT consegnano i pacchi non c'è un elenco libero: si dice, e si manda alla loro pagina. */
@Composable private fun Ritiro(q: String) { val (n, u) = when (q) { "gls" -> "GLS" to "https://gls-group.com/IT/it/trova-sede-glspoint/"; "brt" -> "BRT" to "https://www.mybrt.it/it/mybrt/parcel-shops/search"; else -> return }; val ctx = LocalContext.current; T("Di $n conosco soprattutto le sedi. I negozi dove ritirare i pacchi li trovi sulla sua pagina.", dim = 13.sp, col = LocalTinte.current.tenue)
    Link("Cerca sul sito di $n") { try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u))) } catch (e: Exception) { /* nessun browser */ } } }
@Composable private fun BoxScope.SchedaPunto(m: Motore, x: Punto, torna: () -> Unit) { val k = LocalTinte.current; val ctx = LocalContext.current; BackHandler(onBack = torna); val uno = Punti.CATEGORIE[x.k]?.uno ?: ""; val d = lontano(m, x); val dove = remember(x) { m.punti.indirizzo(x) }
    Foglio { Row(verticalAlignment = Alignment.CenterVertically) { Simbolo(x.k, 44.dp); Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { T(x.nome, dim = 20.sp, peso = Forte, righe = 2); val s = listOf(if (x.nome == uno) "" else uno, if (d.isEmpty()) "" else "a $d in linea d'aria").filter { it.isNotEmpty() }.joinToString(", ").replaceFirstChar { it.uppercase() }; if (s.isNotEmpty()) T(s, dim = 14.sp, col = k.tenue) }
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(k.campo).clickable(onClick = torna).semantics { contentDescription = "Chiudi" }, Alignment.Center) { Icona(Ic.X, Modifier.size(22.dp)) } }
        if (dove.isNotEmpty()) T(dove, dim = 16.sp); NotiziePunto(m, x)
        if (x.k !in Punti.FERMI) { Bottone("Imposta come destinazione", Modifier.fillMaxWidth()) { m.punti.chiudi(); m.vaiA(m.punti.luogo(x)) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Aggiungi come sosta", Modifier.weight(1f), false) { m.punti.chiudi(); m.fermatiA(m.punti.luogo(x)) }; if (x.telefono.isNotEmpty()) Bottone("Chiama", pieno = false) { chiama(ctx, x.telefono) } } } } }
/** Più luoghi sotto lo stesso simbolo: si sceglie da un elenco, il più vicino per primo. */
@Composable private fun BoxScope.Gruppo(m: Motore, g: List<Punto>) { val k = LocalTinte.current; BackHandler { m.punti.chiudi() }; val q = m.posizione; val l = remember(g) { if (q == null) g else g.sortedBy { Geo.dist(it.lat, it.lon, q.lat, q.lon) } }; val n = Punti.nome(g[0].k).let { if (it.length > 1 && it[1].isLowerCase()) it.replaceFirstChar { c -> c.lowercase() } else it }
    Foglio { Testata("${l.size} $n qui", chiudi = m.punti::chiudi); Column { l.take(40).forEach { x -> Row(Modifier.fillMaxWidth().clickable { m.punti.scelto = x }.padding(vertical = 9.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Simbolo(x.k, 28.dp)
            Column(Modifier.weight(1f)) { T(x.nome, peso = Medio, dim = 17.sp, righe = 1); val s = listOf((x.x as? Benzinaio)?.scritta(m.memoria.carburante) ?: "", m.punti.indirizzo(x)).filter { it.isNotEmpty() }.joinToString(", "); if (s.isNotEmpty()) T(s, dim = 14.sp, col = k.tenue, righe = 1) }; T(lontano(m, x), dim = 14.sp, col = k.tenue) } } }
        if (l.size > 40) T("Ce ne sono altri ${l.size - 40}: avvicina la mappa.", dim = 14.sp, col = k.tenue) } }
/** Guidando il riquadro è piccolo e si chiude da solo. */
@Composable internal fun PuntoInViaggio(m: Motore, x: Punto) { val k = LocalTinte.current; val ctx = LocalContext.current; LaunchedEffect(x) { delay(15_000); if (m.punti.scelto === x) m.punti.chiudi() }; val uno = Punti.CATEGORIE[x.k]?.uno ?: ""; val at = m.stato?.along ?: 0.0
    T(x.nome, peso = Forte, dim = 17.sp, righe = 2); T(listOf(if (x.nome == uno) "" else uno, if (x.at > at) "tra " + NavEngine.shortDistance(x.at - at) else lontano(m, x).let { if (it.isEmpty()) "" else "a $it" }, (x.x as? Benzinaio)?.scritta(m.memoria.carburante) ?: (x.x as? Farmacia)?.detto() ?: "").filter { it.isNotEmpty() }.joinToString(", "), dim = 15.sp, col = k.tenue)
    Bottone("Aggiungi come sosta", Modifier.fillMaxWidth()) { m.punti.chiudi(); m.fermatiA(m.punti.luogo(x)) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { if (x.telefono.isNotEmpty()) Bottone("Chiama", Modifier.weight(1f), false) { m.punti.chiudi(); chiama(ctx, x.telefono) }; Bottone("Chiudi", Modifier.weight(1f), false) { m.punti.chiudi() } } }

/** I più vicini di una categoria, dagli elenchi salvati a quadrati: quelli già visti ci sono anche senza rete. */
@Composable internal fun BoxScope.ViciniPunti(m: Motore, q: String, chiudi: () -> Unit) { val k = LocalTinte.current; val ctx = LocalContext.current; BackHandler(onBack = chiudi); var l by remember(q) { mutableStateOf<List<Punto>?>(null) }; val p = m.posizione; val ora = remember { Calendar.getInstance(Farmacia.ROMA) }
    LaunchedEffect(q, p != null) { val o = p ?: return@LaunchedEffect; if (q == "iscritti") { try { kotlinx.coroutines.withTimeoutOrNull(5000) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { m.iscritti.porta(o.lat, o.lon, o.lat, o.lon, false) } } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { /* valgono quelli già presi */ }
            l = m.iscritti.tutti.map { x -> Punto("iscritti", x.lat, x.lon, x.nome).apply { via = x.dove; altro = x.cosa } }.filter { Geo.dist(it.lat, it.lon, o.lat, o.lon) < 60_000 }.sortedBy { Geo.dist(it.lat, it.lon, o.lat, o.lon) }.take(25) }
        else { var r = emptyList<Punto>(); for (raggio in listOf(4000.0, 12_000.0, 40_000.0)) { r = m.punti.postiQui(q, o.lat, o.lon, raggio).map { it.x }; if (r.size > 14) break }; l = r.take(25) } }
    Foglio { Testata(Punti.nome(q), chiudi = chiudi); val t = l
        if (p == null) T("Per cercare qui vicino serve la tua posizione.") else if (t == null) Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(24.dp), k.primo, 3.dp); T("Cerco intorno a te…", peso = Medio) }
        else if (t.isEmpty()) T(if (q != "iscritti" && !m.online && !m.punti.pronto(p.lat, p.lon)) "Qui servono dati non ancora salvati, e adesso non c'è rete." else "Nessun risultato nei dintorni.")
        else Column { t.forEach { x -> val a = if (x.orari.isEmpty()) -1 else Aperture.stato(x.orari, ora); Row(Modifier.fillMaxWidth().clickable { chiudi(); m.vaiA(if (q == "iscritti") m.iscritti.tutti.find { it.lat == x.lat && it.lon == x.lon }?.luogo() ?: m.punti.luogo(x) else m.punti.luogo(x)) }.padding(vertical = 9.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { if (q != "iscritti") Simbolo(q, 28.dp)
            Column(Modifier.weight(1f)) { T(x.nome, peso = Medio, dim = 17.sp, righe = 1); if (a == Aperture.APERTO || a == Aperture.CHIUSO) T(if (a == Aperture.APERTO) "Aperto adesso" else "Chiuso adesso", dim = 15.sp, peso = Medio, col = if (a == Aperture.APERTO) k.ok else k.tenue); T(listOf(lontano(m, x), x.altro, m.punti.indirizzo(x)).filter { it.isNotEmpty() }.joinToString(", "), dim = 14.sp, col = k.tenue, righe = 2) }
            if (x.telefono.isNotEmpty()) Gettone("Chiama", false) { chiama(ctx, x.telefono) } } }; if (q != "iscritti") T(m.punti.fonte(t[0]), Modifier.padding(top = 6.dp), 13.sp, col = k.tenue) }
        Ritiro(q) } }
