package it.navigatore.italia

import android.graphics.BitmapFactory
import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.repeatOnLifecycle
import it.navigatore.core.Geo
import it.navigatore.core.Maneuver
import it.navigatore.core.NavEngine
import it.navigatore.core.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Date

val Overpass = FontFamily(Font(R.font.overpass_medium, FontWeight.Medium), Font(R.font.overpass_semibold, FontWeight.Bold), Font(R.font.overpass_bold, FontWeight.ExtraBold))

class Tinte(val su: Color, val testo: Color, val tenue: Color, val riga: Color, val primo: Color, val suPrimo: Color, val campo: Color, val ok: Color, val terra: Color, val cartello: Color, val suCartello: Color, val bordo: Color, val scura: Boolean = false)

private fun c(v: Long) = Color(0xFF000000 or v)
fun tinte(s: String) = when (s) {
    "notte" -> Tinte(c(0x231D43), c(0xF4F1FF), c(0xBDB4E0), c(0x40376B), c(0x6FD8FF), c(0x15122A), c(0x322A5A), c(0x4FD6A5), c(0xFFB27A), Color(0xE61D1838), c(0xF4F1FF), Color.Transparent, true)
    "satellite" -> Tinte(c(0x1C241F), Color.White, c(0xC3CDC6), c(0x3A453E), c(0x2F7BFF), Color.White, c(0x2C3630), c(0x37B47A), c(0xE0A060), Color(0xD6121814), Color.White, Color.Transparent, true)
    "plastico" -> Tinte(Color.White, c(0x1C2730), c(0x50606C), c(0xDDE3E7), c(0xFF5A26), c(0x1C1210), c(0xEEF2F4), c(0xC23E12), c(0x8A4B14), c(0xFF5A26), c(0x1C1210), Color.Transparent)
    else -> Tinte(Color.White, c(0x14202B), c(0x46545F), c(0xDDE3E7), c(0x0B4EA2), Color.White, c(0xEEF2F4), c(0x00703C), c(0x8A4B14), c(0x0B4EA2), Color.White, Color.White)
}
val LocalTinte = staticCompositionLocalOf { tinte("giorno") }

// --- elementi comuni ---
@Composable fun T(t: String, mod: Modifier = Modifier, dim: TextUnit = 16.sp, peso: FontWeight = FontWeight.Medium, col: Color = Color.Unspecified, righe: Int = Int.MAX_VALUE, al: TextAlign? = null) =
    Text(t, mod, color = if (col == Color.Unspecified) LocalContentColor.current else col, fontSize = dim, lineHeight = dim * 1.25f, fontWeight = peso, fontFamily = Overpass, maxLines = righe, overflow = TextOverflow.Ellipsis, textAlign = al)

val Forte = FontWeight.ExtraBold; val Medio = FontWeight.Bold

@Composable fun Icona(d: String, mod: Modifier = Modifier.size(26.dp), lato: Float = 26f, spesso: Float = 2.3f, col: Color = LocalContentColor.current, pieno: Boolean = false) {
    val p = remember(d) { PathParser().parsePathString(d).toPath() }
    Canvas(mod) { scale(size.width / lato, size.height / lato, Offset.Zero) { if (pieno) drawPath(p, col) else drawPath(p, col, style = Stroke(spesso, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
}
object Ic {
    const val STRATI = "M13 3l10 5.5-10 5.5L3 8.5zM3 13.500L13 19l10-5.500M3 18.200l10 5.500 10-5.500"
    const val AUTO = "M4 17v-3.500l2.500-6A2 2 0 0 1 8.400 6.200h9.200a2 2 0 0 1 1.900 1.300l2.500 6V20h-3v-2H7v2H4zM4.500 13h17M7.500 15.500h2M16.500 15.500h2"
    const val REGOLA = "M4 7h10M20 7h2M4 13h3M13 13h9M4 19h11M21 19h1M19.500 7a2.500 2.500 0 1 1-5 0a2.500 2.500 0 0 1 5 0M12.500 13a2.500 2.500 0 1 1-5 0a2.500 2.500 0 0 1 5 0M20.500 19a2.500 2.500 0 1 1-5 0a2.500 2.500 0 0 1 5 0"
    const val QUI = "M22 4L3.500 11.500l8 3 3 8z"; const val X = "M6 6l14 14M20 6L6 20"; const val INDIETRO = "M16 5l-8 8 8 8"
    const val VOCE = "M4 10v6h4l6 5V5l-6 5zM18 9.500a5 5 0 0 1 0 7M21 6.500a9.500 9.500 0 0 1 0 13"; const val MUTO = "M4 10v6h4l6 5V5l-6 5zM18 10l6 6M24 10l-6 6"
    const val AMICI = "M14 9a4 4 0 1 1-8 0a4 4 0 0 1 8 0M3 21c0-4.500 3-6.500 7-6.500s7 2 7 6.500M17.500 5.500a4 4 0 0 1 0 7M19.500 15c2.300 0.800 3.500 2.800 3.500 6"
    const val STELLA = "M10 1.8l2.5 5.3 5.7 0.7-4.2 4 1.1 5.700L10 14.700l-5.100 2.800 1.100-5.700-4.200-4 5.700-0.700z"
    const val GIU = "M13 4v13M7 12l6 6 6-6M5 22h16"
}
private val FRECCE = mapOf(
    Maneuver.Type.DX to "M14 48V28a8 8 0 0 1 8-8h20M32 9l11 11-11 11", Maneuver.Type.SX to "M38 48V28a8 8 0 0 0-8-8H10M20 9L9 20l11 11",
    Maneuver.Type.LEGG_DX to "M18 48V32L38 12M24 11h15v15", Maneuver.Type.LEGG_SX to "M34 48V32L14 12M28 11H13v15", Maneuver.Type.USCITA_DX to "M18 48V32L38 12M24 11h15v15", Maneuver.Type.USCITA_SX to "M34 48V32L14 12M28 11H13v15",
    Maneuver.Type.STR_DX to "M16 48V14l22 22M38 20v17H22", Maneuver.Type.STR_SX to "M36 48V14L14 36M14 20v17h16",
    Maneuver.Type.TIENI_DX to "M20 48V34c0-8 14-8 14-24M24 18L34 7l10 11M20 30V20", Maneuver.Type.TIENI_SX to "M32 48V34c0-8-14-8-14-24M8 18L18 7l10 11M32 30V20",
    Maneuver.Type.INVERSIONE to "M36 48V20a10 10 0 0 0-20 0v20M7 31l9 10 9-10", Maneuver.Type.ROTATORIA to "M26 48V38M26 38a11 11 0 1 1 10-7M30 22h13V9",
    Maneuver.Type.ARRIVO to "M16 48V8M16 9h22l-6 8 6 8H16", Maneuver.Type.IMMISSIONE to "M30 48V8M20 18L30 7l10 11M12 44c0-12 18-10 18-22"
)
private const val DRITTO = "M26 48V8M14 20L26 7l12 13"

@Composable fun Bottone(t: String, mod: Modifier = Modifier, pieno: Boolean = true, fai: () -> Unit) { val k = LocalTinte.current
    Box(mod.height(54.dp).clip(RoundedCornerShape(14.dp)).background(if (pieno) k.primo else k.campo).clickable(onClick = fai).padding(horizontal = 18.dp), Alignment.Center) { T(t, Modifier.padding(top = 3.dp), 18.sp, Forte, if (pieno) k.suPrimo else k.testo, 1) } }
@Composable fun Tondo(nome: String, mod: Modifier = Modifier, lato: Int = 50, fai: () -> Unit, dentro: @Composable BoxScope.() -> Unit) { val k = LocalTinte.current
    Box(mod.shadow(4.dp, RoundedCornerShape(12.dp)).size(lato.dp).background(k.su, RoundedCornerShape(12.dp)).clickable(onClickLabel = nome, onClick = fai).semantics { contentDescription = nome }, Alignment.Center) { CompositionLocalProvider(LocalContentColor provides k.testo) { dentro() } } }
@Composable fun Gettone(t: String, on: Boolean, fai: () -> Unit) { val k = LocalTinte.current; val f = RoundedCornerShape(22.dp)
    Box(Modifier.height(44.dp).clip(f).background(if (on) k.testo else Color.Transparent).border(2.dp, if (on) k.testo else k.tenue, f).clickable(onClick = fai).padding(horizontal = 14.dp), Alignment.Center) { T(t, Modifier.padding(top = 2.dp), 14.sp, Medio, if (on) k.su else k.testo, 1) } }
@Composable fun <X> Scelte(v: List<Pair<X, String>>, ora: X, col: Color = LocalTinte.current.primo, mod: Modifier = Modifier, fai: (X) -> Unit) { val k = LocalTinte.current
    Row(mod.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(k.campo).padding(4.dp), Arrangement.spacedBy(4.dp)) { v.forEach { (id, t) -> val on = id == ora
        Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(9.dp)).background(if (on) col else Color.Transparent).clickable { fai(id) }, Alignment.Center) { T(t, Modifier.padding(top = 2.dp), 15.sp, Medio, if (on) (if (col == k.primo) k.suPrimo else k.su) else k.testo, 1) } } } }
@Composable fun Targa(r: String, col: Color, mod: Modifier = Modifier.width(54.dp)) = Box(mod.height(30.dp).clip(RoundedCornerShape(6.dp)).background(col), Alignment.Center) { T(r, Modifier.padding(top = 2.dp, start = 3.dp, end = 3.dp), 14.sp, Forte, Color.White, 1) }
private fun autostrada(r: String) = Regex("^(A|RA|E) ?\\d.*").matches(r)
private val Verde = c(0x00703C); private val Blu = c(0x0B4EA2); private val Bruno = c(0x8A4B14)

@Composable fun Schermate(m: Motore) {
    val nome = m.stile; val k = remember(nome) { tinte(Stile.famiglia(nome)) }
    var pagina by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    MaterialTheme(if (k.scura) darkColorScheme(primary = k.primo, surface = k.su) else lightColorScheme(primary = k.primo, surface = k.su)) {
        CompositionLocalProvider(LocalTinte provides k, LocalContentColor provides k.testo, LocalTextStyle provides TextStyle(fontFamily = Overpass)) {
            Box(Modifier.fillMaxSize()) {
                val v = remember { MappaView(ctx, m) }
                AndroidView({ v }, Modifier.fillMaxSize())
                LifecycleEventEffect(Lifecycle.Event.ON_START) { v.mappa.onStart() }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { v.mappa.onResume(); if (pagina.isEmpty()) v.parti() }
                LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { v.ferma(); v.mappa.onPause() }
                LifecycleEventEffect(Lifecycle.Event.ON_STOP) { v.mappa.onStop() }
                DisposableEffect(Unit) { onDispose { v.ferma(); v.veicolo.chiudi(); v.mappa.onDestroy() } }
                LaunchedEffect(nome, m.zone.versione, m.memoria.chiave, m.modo == "piedi", m.online, m.mostra, m.aggiornamenti.contenuti) { v.aggiornaStile() }
                LaunchedEffect(m.giro) { v.dati() }
                LaunchedEffect(m.apri) { if (m.apri.isNotEmpty()) { pagina = m.apri; m.apri = "" } }
                LaunchedEffect(pagina) { if (pagina.isEmpty() || pagina == "vista") v.parti() else v.ferma() } // la mappa coperta non consuma GPU
                LaunchedEffect(m.veicolo.id, m.memoria.colore(m.veicolo.id), m.memoria.giro, m.giro, m.aggiornamenti.contenuti) { v.veicoloScelto() }
                LaunchedEffect(m.percorsi) { if (m.guida == null && m.percorsi.isNotEmpty()) v.inquadra(m.percorsi) }
                val vista = m.posizione != null
                LaunchedEffect(vista) { if (vista && m.meta == null) m.posizione?.let { v.centra(it.lat, it.lon) } }
                LaunchedEffect(m.guida == null) { if (m.guida == null && m.percorsi.isEmpty()) m.posizione?.let { v.centra(it.lat, it.lon) } }

                val g = m.guida
                if (g != null) Guida(m) else if (m.meta != null) Itinerari(m) { pagina = "opzioni" } else Casa(m) { pagina = it }
                Column(Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(top = if (g != null) 160.dp else 76.dp, end = 12.dp), Arrangement.spacedBy(10.dp)) {
                    Tondo("Aspetto della mappa", fai = { pagina = "stile" }) { Icona(Ic.STRATI) }
                    Tondo("Cambia punto di vista", fai = { pagina = if (pagina == "vista") "" else "vista" }) { T(if (m.tre) "3D" else "2D", Modifier.padding(top = 3.dp), peso = Forte) }
                    if (g == null && m.meta == null) { Tondo("Garage", fai = { pagina = "garage" }) { Icona(Ic.AUTO) }; Tondo("Amici", fai = { pagina = "amici" }) { Icona(Ic.AMICI); if (m.amici.arrivate.isNotEmpty()) Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(18.dp).background(c(0xC2189B), CircleShape), Alignment.Center) { T("${m.amici.arrivate.size}", dim = 12.sp, peso = Forte, col = Color.White) } }; Tondo("Impostazioni", fai = { pagina = "opzioni" }) { Icona(Ic.REGOLA) } }
                    if (g == null || !m.segue) Tondo("La mia posizione", fai = { m.segue = true; m.ascolta(); if (g == null) m.posizione?.let { v.centra(it.lat, it.lon) } }) { Icona(Ic.QUI) }
                }
                LaunchedEffect(Unit) { m.manutenzione() }
                val ciclo = androidx.lifecycle.compose.LocalLifecycleOwner.current
                LaunchedEffect(m.amici.iscritto, m.guida == null) { ciclo.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { while (m.amici.iscritto && m.guida == null) { m.aggiornaAmici(); delay(25_000) } } }
                AnimatedVisibility(m.avviso.isNotEmpty(), Modifier.align(Alignment.Center)) { Box(Modifier.padding(24.dp).background(c(0x14202B), RoundedCornerShape(12.dp)).padding(18.dp, 13.dp, 18.dp, 10.dp)) { T(m.avviso, col = Color.White, peso = Medio, al = TextAlign.Center) } }
                LaunchedEffect(m.avviso) { if (m.avviso.isNotEmpty()) { delay(4500); m.avviso = "" } }
                when (pagina) { "opzioni" -> Opzioni(m, { pagina = "zone" }) { pagina = ""; if (m.meta != null) m.ricalcola() }; "garage" -> Garage(m) { pagina = "" }; "zone" -> Offline(m) { pagina = "" }; "stile" -> Aspetto(m) { pagina = "" }; "vista" -> Vista(m, { if (g == null) m.posizione?.let { v.centra(it.lat, it.lon) } }) { pagina = "" }; "app" -> Novita(m) { pagina = "" }; "amici" -> PaginaAmici(m, { pagina = ""; v.guarda(it) }) { pagina = "" } }
            }
        }
    }
}

@Composable private fun BoxScope.Casa(m: Motore, apri: (String) -> Unit) {
    val k = LocalTinte.current; var t by remember { mutableStateOf("") }; var esiti by remember { mutableStateOf<List<Luogo>>(emptyList()) }; var attivo by remember { mutableStateOf(false) }; var cerca by remember { mutableStateOf(false) }; val f = LocalFocusManager.current
    LaunchedEffect(m.cercaTesto) { if (m.cercaTesto.isNotEmpty()) { t = m.cercaTesto; m.cercaTesto = ""; attivo = true } }
    LaunchedEffect(t) {
        if (t.trim().length < 2) { esiti = emptyList(); return@LaunchedEffect }
        delay(220); val p = m.posizione; val la = p?.lat ?: 42.5; val lo = p?.lon ?: 12.5
        val casa = withContext(Dispatchers.IO) { m.ricerca.offline(t, la, lo) }; esiti = casa
        m.controllaRete(); if (!m.online || t.trim().length < 3) return@LaunchedEffect
        delay(350); cerca = true
        try { val r = withContext(Dispatchers.IO) { m.ricerca.online(t.trim(), la, lo) }; esiti = (casa.take(4) + r).distinctBy { it.nome.lowercase() + "%.3f".format(it.lat) } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { /* restano quelli sul telefono */ } finally { cerca = false }
    }
    fun vai(l: Luogo) { f.clearFocus(); attivo = false; t = ""; m.vaiA(l) }
    BackHandler(attivo) { f.clearFocus(); attivo = false; t = "" }
    Column(Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(12.dp).widthIn(max = 420.dp).fillMaxWidth().shadow(8.dp, RoundedCornerShape(14.dp)).background(k.su, RoundedCornerShape(14.dp))) {
        Row(Modifier.height(56.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(top = 3.dp)) {
                if (t.isEmpty()) T("Dove vai?", dim = 18.sp, peso = Medio, col = k.tenue)
                BasicTextField(t, { t = it; attivo = true }, Modifier.fillMaxWidth().semantics { contentDescription = "Dove vai?" }.let { md -> md.clickable { attivo = true } }, textStyle = TextStyle(k.testo, 18.sp, Medio, fontFamily = Overpass), singleLine = true, cursorBrush = SolidColor(k.primo),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { esiti.firstOrNull()?.let(::vai) }), interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }.also { s -> LaunchedEffect(s) { s.interactions.collect { i -> if (i is androidx.compose.foundation.interaction.FocusInteraction.Focus) attivo = true } } })
            }
            if (cerca) CircularProgressIndicator(Modifier.size(20.dp), k.primo, 2.5.dp) else if (attivo) Box(Modifier.size(44.dp).clickable { f.clearFocus(); attivo = false; t = "" }.semantics { contentDescription = "Chiudi" }, Alignment.Center) { Icona(Ic.X, Modifier.size(20.dp)) }
        }
        if (attivo) LazyColumn(Modifier.heightIn(max = 460.dp)) {
            if (t.isBlank()) {
                m.memoria.sosta?.let { p -> item { Riga1(p) { vai(p) } } }
                val pr = m.memoria.preferiti; val re = m.memoria.recenti
                if (pr.isNotEmpty()) item { T("Preferiti", Modifier.padding(18.dp, 12.dp, 18.dp, 2.dp), 14.sp, Medio, k.tenue) }
                items(pr) { x -> Riga1(x.luogo(), { m.memoria.togli(x); m.luoghiCambiati() }) { vai(x.luogo()) } }
                if (re.isNotEmpty()) item { T("Recenti", Modifier.padding(18.dp, 12.dp, 18.dp, 2.dp), 14.sp, Medio, k.tenue) }
                items(re) { x -> Riga1(x.luogo(), { m.memoria.togli(x); m.luoghiCambiati() }) { vai(x.luogo()) } }
                if (pr.isEmpty() && re.isEmpty()) item { T("Qui trovi preferiti e ultime destinazioni.", Modifier.padding(18.dp, 6.dp, 18.dp, 14.dp), 14.sp, col = k.tenue) }
            } else {
                items(esiti) { x -> Riga1(x) { vai(x) } }
                if (t.trim().length >= 3 && esiti.isEmpty() && !cerca) item { T(if (m.online) "Nessun risultato." else "Senza internet la ricerca usa le mappe salvate: scarica la zona che ti serve.", Modifier.padding(18.dp, 6.dp, 18.dp, 14.dp), 14.sp, col = k.tenue) }
            }
        }
    }
    var utile by remember { mutableStateOf<Utile?>(null) }
    if (!attivo && utile == null) Row(Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(top = 80.dp, end = 72.dp).horizontalScroll(rememberScrollState()).padding(12.dp, 2.dp, 12.dp, 8.dp), Arrangement.spacedBy(8.dp)) { UTILI.forEach { u -> Pillola(u.nome) { utile = u } } }
    utile?.let { Vicini(m, it) { utile = null } }
    if (!attivo && utile == null && (m.memoria.sosta != null || m.zone.mappe().isEmpty() || m.aggiornamenti.pronta.isNotEmpty())) Row(Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(bottom = 26.dp).horizontalScroll(rememberScrollState()).padding(12.dp, 8.dp), Arrangement.spacedBy(8.dp)) {
        if (m.aggiornamenti.pronta.isNotEmpty()) Pillola("Aggiorna l'app") { apri("app") }
        m.memoria.sosta?.let { s -> Pillola("Torna all'auto") { m.memoria.modo = "piedi"; m.vaiA(s) } }
        if (m.zone.mappe().isEmpty()) Pillola("Scarica le mappe offline") { apri("zone") }
    }
}
@Composable private fun Riga1(r: Luogo, togli: (() -> Unit)? = null, nota: String = "", vai: () -> Unit) { val k = LocalTinte.current
    Row(Modifier.fillMaxWidth().clickable(onClick = vai), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(18.dp, 11.dp, 12.dp, 8.dp)) { T(r.nome, peso = Medio, dim = 17.sp, righe = 1); val d = listOf(nota, r.dove).filter { it.isNotEmpty() }.joinToString(", "); if (d.isNotEmpty()) T(d, dim = 14.sp, col = k.tenue, righe = 1) }
        if (togli != null) Box(Modifier.size(50.dp).clickable(onClick = togli).semantics { contentDescription = "Elimina ${r.nome}" }, Alignment.Center) { Icona(Ic.X, Modifier.size(18.dp), col = k.tenue) }
    } }
@Composable private fun BoxScope.Vicini(m: Motore, u: Utile, chiudi: () -> Unit) { val k = LocalTinte.current; BackHandler(onBack = chiudi)
    var l by remember(u) { mutableStateOf<List<Luogo>?>(null) }; var err by remember(u) { mutableStateOf("") }
    LaunchedEffect(u) { m.memoria.imposta("utile-${u.id}", true); try { l = m.vicini(u) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { err = e.message ?: "Ricerca non riuscita" } }
    Foglio { Testata(u.nome, chiudi = chiudi)
        val p = m.posizione
        when { err.isNotEmpty() -> T(err); l == null -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(24.dp), k.primo, 3.dp); T("Cerco intorno a te…", peso = Medio) }
            l!!.isEmpty() -> T(if (m.online) "Nessun risultato nei dintorni." else "Senza internet servono le mappe salvate di questa zona.")
            else -> Column { l!!.forEach { x -> Riga1(x, nota = if (p != null) NavEngine.shortDistance(Geo.dist(p.lat, p.lon, x.lat, x.lon)) else "") { chiudi(); m.vaiA(x) } } } }
    } }
@Composable private fun Pillola(t: String, fai: () -> Unit) { val k = LocalTinte.current; val f = RoundedCornerShape(24.dp); Box(Modifier.shadow(4.dp, f).height(48.dp).background(k.su, f).clip(f).clickable(onClick = fai).padding(horizontal = 18.dp), Alignment.Center) { T(t, Modifier.padding(top = 3.dp), peso = Medio) } }

@Composable private fun BoxScope.Foglio(largo: Boolean = LocalConfiguration.current.screenWidthDp > 700, dentro: @Composable ColumnScope.() -> Unit) { val k = LocalTinte.current; val f = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    Column(Modifier.align(Alignment.BottomStart).then(if (largo) Modifier.width(420.dp) else Modifier.fillMaxWidth()).shadow(14.dp, f).background(k.su, f).heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.74).dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(12.dp), content = dentro) }

@Composable private fun Testata(t: String, accanto: @Composable () -> Unit = {}, chiudi: () -> Unit) { val k = LocalTinte.current; Row(verticalAlignment = Alignment.CenterVertically) { T(t, Modifier.weight(1f).padding(top = 3.dp, end = 10.dp), 22.sp, Forte, righe = 2); accanto(); Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(k.campo).clickable(onClick = chiudi).semantics { contentDescription = "Chiudi" }, Alignment.Center) { Icona(Ic.X, Modifier.size(22.dp)) } } }

@Composable private fun BoxScope.Itinerari(m: Motore, opzioni: () -> Unit) {
    val k = LocalTinte.current; val o = m.memoria; BackHandler { m.chiudiItinerari() }
    fun gira(x: String) { o.imposta(x, !o.attiva(x)); m.ricalcola() }
    Foglio {
        val meta = m.meta; val gia = meta?.let { l -> o.preferiti.find { Geo.dist(it.a, it.o, l.lat, l.lon) < 40 } }; var salva by remember(meta) { mutableStateOf(false) }
        Testata(meta?.nome ?: "", { Box(Modifier.padding(end = 8.dp).size(44.dp).clip(RoundedCornerShape(12.dp)).background(k.campo).clickable { if (gia != null) { o.togli(gia); m.luoghiCambiati() } else salva = !salva }.semantics { contentDescription = if (gia != null) "Togli dai preferiti" else "Salva nei preferiti" }, Alignment.Center) { Icona(Ic.STELLA, Modifier.size(24.dp), 20f, 1.8f, if (gia != null) k.primo else k.testo, gia != null) } }, m::chiudiItinerari)
        if (salva && meta != null) { T("Salva come", peso = Medio); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("preferito" to "Preferito", "casa" to "Casa", "lavoro" to "Lavoro").forEach { (id, t) -> Gettone(t, false) { o.salva(meta.copy(tipo = ""), id); m.luoghiCambiati(); salva = false; m.avviso = "Salvato" } } } }
        Scelte(listOf("auto" to "Auto", "moto" to "Moto", "piedi" to "A piedi"), o.modo) { o.modo = it; m.ricalcola() }
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            if (o.modo != "piedi") { Gettone("Evita caselli", o.attiva("caselli")) { gira("caselli") }; Gettone("Evita autostrade", o.attiva("autostrade")) { gira("autostrade") }; Gettone("Panoramiche", o.attiva("panoramiche")) { gira("panoramiche") } }
            Gettone(listOf("Sterrate: evita", "Sterrate: consenti", "Sterrate: preferisci")[o.sterrate], o.sterrate > 0) { o.sterrate = (o.sterrate + 1) % 3; m.ricalcola() }
            Gettone("Altre", false, opzioni)
        }
        if (m.calcola) Row(Modifier.padding(vertical = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(24.dp), k.primo, 3.dp); T("Calcolo il percorso…", peso = Medio) }
        if (m.errore.isNotEmpty()) { T(m.errore, Modifier.padding(vertical = 8.dp)); Bottone("Riprova", Modifier.fillMaxWidth(), false, m::ricalcola) }
        Column { m.percorsi.forEachIndexed { i, r -> Voce(r, i == m.scelto) { m.scegli(i) } } }
        if (m.meteo.isNotEmpty()) Box(Modifier.fillMaxWidth().background(c(0xFFF3C2), RoundedCornerShape(12.dp)).padding(14.dp, 12.dp, 14.dp, 9.dp)) { T(m.meteo, dim = 15.sp, peso = Medio, col = c(0x3A2C00)) }
        if (m.percorsi.isNotEmpty()) {
            if (m.amici.iscritto) Riga("Mostra il viaggio agli amici", "Percorso e posizione, solo finché sei in viaggio", o.attiva("condividi")) { o.imposta("condividi", it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Parti", Modifier.weight(1f)) { m.parti(false) }; Bottone("Prova", pieno = false) { m.parti(true) } }
            m.meta?.let { l -> FotoStrada("Guarda la foto della strada all'arrivo", l.lat, l.lon) }
            T(when (m.fonte) { "TRAFFICO" -> "Tempi con il traffico in tempo reale."; "OFFLINE" -> "Calcolato sul telefono, senza internet e senza traffico."; else -> "Tempi senza traffico: per averlo aggiungi la chiave nelle impostazioni." }, dim = 13.sp, col = k.tenue)
        }
    }
}
@Composable private fun Voce(r: Route, on: Boolean, fai: () -> Unit) { val k = LocalTinte.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) k.campo else Color.Transparent).clickable(onClick = fai).padding(8.dp, 11.dp, 8.dp, 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        if (r.unpavedMeters > r.meters * 0.3) Targa("STR", Bruno) else if (r.ref.isNotEmpty()) Targa(r.ref, if (autostrada(r.ref)) Verde else Blu) else Targa("VIA", c(0x5B6873))
        Column(Modifier.weight(1f)) { T(r.label, peso = Forte, dim = 18.sp, righe = 1)
            T(listOfNotNull(r.via.ifEmpty { null }, if (r.toll) "pedaggio" else null, if (r.delay > 60) "traffico +${(r.delay / 60).toInt()} min" else if (r.delay >= 0) "scorrevole" else null, if (r.unpavedMeters > 50) NavEngine.shortDistance(r.unpavedMeters) + " sterrati" else null, if (r.ascent > 150 && r.offline) "salita ${r.ascent.toInt()} m" else null, if (r.ferry) "traghetto" else null).joinToString(", "), dim = 14.sp, col = k.tenue, righe = 2) }
        Column(horizontalAlignment = Alignment.End) { T(NavEngine.shortTime(r.seconds), peso = Forte, dim = 18.sp); T(NavEngine.shortDistance(r.meters), dim = 14.sp, col = k.tenue) }
    }
}

@Composable private fun BoxScope.Guida(m: Motore) {
    val k = LocalTinte.current; val ctx = LocalContext.current; val s = m.stato; var esci by remember { mutableStateOf(false) }; BackHandler { esci = !esci }
    val n = s?.next; val basso = m.stile == "plastico" && LocalConfiguration.current.screenWidthDp <= 700
    val fondo = if (k.bordo == Color.Transparent) k.cartello else if (s?.unpaved == true) Bruno else if (n != null && autostrada(n.ref)) Verde else k.cartello
    if (n != null) Column(Modifier.align(if (basso) Alignment.BottomStart else Alignment.TopStart).then(if (basso) Modifier.navigationBarsPadding().padding(bottom = 92.dp) else Modifier.safeDrawingPadding()).padding(12.dp).widthIn(max = 420.dp)) {
        CompositionLocalProvider(LocalContentColor provides k.suCartello) {
            Row(Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(14.dp)).background(fondo, RoundedCornerShape(14.dp)).padding(5.dp).border(2.5.dp, k.bordo, RoundedCornerShape(10.dp)).padding(14.dp, 11.dp, 14.dp, 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Icona(FRECCE[n.type] ?: DRITTO, Modifier.size(52.dp), 52f, 5.2f, if (k.scura && m.stile.contains("notte")) k.primo else k.suCartello)
                Column { T(NavEngine.shortDistance(s.toNext), dim = 34.sp, peso = Forte); T(n.streetLabel().ifEmpty { if (n.exit > 0) "Rotatoria, uscita ${n.exit}" else n.phrase() }.let { if (n.type == Maneuver.Type.ARRIVO) m.meta?.nome ?: it else if (n.exit > 0 && n.streetLabel().isNotEmpty()) "$it, uscita ${n.exit}" else it }, dim = 20.sp, peso = Medio, righe = 2) }
            }
        }
        val a = s.after; if (a != null && a.at - n.at < 400 && s.toNext < 600 && !basso) Row(Modifier.padding(start = 12.dp).background(k.su, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)).padding(12.dp, 7.dp, 12.dp, 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Icona(FRECCE[a.type] ?: DRITTO, Modifier.size(20.dp), 52f, 6f); T("poi " + (if (a.type == Maneuver.Type.ARRIVO) "arrivo" else a.streetLabel().ifEmpty { a.phrase().lowercase() }), dim = 15.sp, peso = Medio, righe = 1) }
        if (m.calcola) Row(Modifier.padding(top = 8.dp).background(k.su, RoundedCornerShape(10.dp)).padding(12.dp, 9.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), k.primo, 2.5.dp); T("Ricalcolo il percorso…", peso = Medio, dim = 15.sp) }
        if (m.veloxTra >= 0) Row(Modifier.padding(top = 8.dp).background(c(0xFFD21F), RoundedCornerShape(8.dp)).border(2.dp, c(0x14202B), RoundedCornerShape(8.dp)).padding(10.dp, 7.dp, 10.dp, 4.dp)) { T("Autovelox, ${NavEngine.shortDistance(m.veloxTra.toDouble())}", peso = Forte, dim = 15.sp, col = c(0x14202B)) }
    }
    if (m.modo != "piedi") Column(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 14.dp, bottom = if (basso) 230.dp else 122.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        val lim = s?.limit ?: 0; val kmh = (m.velocita * 3.6).toInt(); val troppo = lim > 0 && kmh > lim + 5
        if (lim > 0) Box(Modifier.size(58.dp).background(Color.White, CircleShape).border(8.dp, c(0xC8171E), CircleShape), Alignment.Center) { T("$lim", Modifier.padding(top = 3.dp), if (lim > 99) 19.sp else 23.sp, Forte, c(0x14202B)) }
        Box(Modifier.background(if (troppo) c(0xC8171E) else k.testo, RoundedCornerShape(8.dp)).padding(9.dp, 6.dp, 9.dp, 3.dp)) { T("$kmh km/h", peso = Forte, col = if (troppo) Color.White else k.su) }
    }
    val f = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    Column(Modifier.align(Alignment.BottomStart).widthIn(max = 460.dp).fillMaxWidth().shadow(12.dp, f).background(k.su, f).navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(12.dp)) {
        m.proposta?.let { p -> T("Più rapido per ${p.route.via.ifEmpty { "un'altra strada" }}: ${p.minuti} min in meno", peso = Medio, dim = 17.sp); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Cambia strada", Modifier.weight(1f)) { m.rispondi(true) }; Bottone("Resta", pieno = false) { m.rispondi(false) } } }
        if (esci) { T("Terminare la navigazione?", peso = Medio, dim = 17.sp); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Termina", Modifier.weight(1f)) { m.termina() }; Bottone("Continua", pieno = false) { esci = false } } }
        else Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).border(2.dp, k.tenue, RoundedCornerShape(12.dp)).clickable { esci = true }.semantics { contentDescription = "Termina la navigazione" }, Alignment.Center) { Icona(Ic.X, Modifier.size(24.dp), col = if (k.scura) k.testo else c(0xC8171E), spesso = 3f) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { T("Arrivo " + DateFormat.getTimeFormat(ctx).format(Date(System.currentTimeMillis() + ((s?.remainingSeconds ?: 0.0) * 1000).toLong())), Modifier.padding(top = 3.dp), 28.sp, Forte, righe = 1); T("${NavEngine.shortTime(s?.remainingSeconds ?: 0.0)}, ${NavEngine.shortDistance(s?.remainingMeters ?: 0.0)}" + if (m.prova) ", prova" else "", peso = Medio, col = k.tenue) }
            val voce = m.memoria.attiva("voce"); Box(Modifier.size(52.dp).border(2.dp, k.tenue, RoundedCornerShape(12.dp)).clickable { m.memoria.imposta("voce", !voce) }.semantics { contentDescription = if (voce) "Disattiva la voce" else "Attiva la voce" }, Alignment.Center) { Icona(if (voce) Ic.VOCE else Ic.MUTO) }
        }
    }
}

@Composable private fun Pagina(titolo: String, chiudi: () -> Unit, dentro: @Composable ColumnScope.() -> Unit) { val k = LocalTinte.current; BackHandler(onBack = chiudi)
    Box(Modifier.fillMaxSize().background(k.su).clickable(enabled = false) {}, Alignment.TopCenter) { Column(Modifier.widthIn(max = 620.dp).fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(18.dp), Arrangement.spacedBy(12.dp)) { Testata(titolo, chiudi = chiudi); dentro() } } }
@Composable private fun Riga(t: String, nota: String, on: Boolean, fai: (Boolean) -> Unit) { val k = LocalTinte.current
    Row(Modifier.fillMaxWidth().clickable { fai(!on) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f).padding(end = 12.dp)) { T(t, peso = Medio, dim = 17.sp); T(nota, dim = 14.sp, col = k.tenue) }; Switch(on, fai, colors = SwitchDefaults.colors(checkedTrackColor = k.ok, checkedThumbColor = Color.White, uncheckedTrackColor = k.campo)) } }

@Composable private fun Opzioni(m: Motore, zone: () -> Unit, chiudi: () -> Unit) = Pagina("Come vuoi viaggiare", chiudi) {
    val o = m.memoria; val k = LocalTinte.current
    T("Strade sterrate", peso = Medio); Scelte(listOf(0 to "Evita", 1 to "Consenti", 2 to "Preferisci"), o.sterrate, k.terra) { o.sterrate = it }
    for ((id, t, n) in listOf(Triple("caselli", "Evita caselli", "Solo strade senza pedaggio"), Triple("autostrade", "Evita autostrade", "Statali e provinciali"), Triple("ztl", "Evita ZTL", "Per le zone salvate offline, dove OpenStreetMap le riporta"), Triple("panoramiche", "Strade panoramiche", "Passi, colline e curve"), Triple("traghetti", "Evita traghetti", "Resta sulla terraferma"), Triple("limiti", "Avvisa se supero il limite", "Voce e tachimetro rosso"), Triple("velox", "Autovelox fissi", "Avviso vocale, per le zone salvate offline"), Triple("meteo", "Neve e ghiaccio", "Avviso prima di partire, quando sei online"), Triple("offline", "Usa solo le mappe salvate", "Non consuma dati, ma senza traffico"))) Riga(t, n, o.attiva(id)) { o.imposta(id, it) }
    Bottone("Mappe offline", Modifier.fillMaxWidth(), false, zone)
    SezioneConto(m)
    SezioneAggiornamenti(m)
    T("Traffico in tempo reale", Modifier.padding(top = 8.dp), 19.sp, Forte)
    T("Serve una chiave personale gratuita di developer.tomtom.com. Attiva traffico, tempi reali, strade alternative durante il viaggio e foto satellitari nitide. Resta solo su questo telefono.", dim = 14.sp, col = k.tenue)
    var ch by remember { mutableStateOf(o.chiave) }
    Box(Modifier.fillMaxWidth().height(50.dp).border(2.dp, k.tenue, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp), Alignment.CenterStart) { if (ch.isEmpty()) T("Incolla qui la chiave", col = k.tenue); BasicTextField(ch, { ch = it; o.chiave = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Chiave del traffico" }, singleLine = true, textStyle = TextStyle(k.testo, 16.sp, fontFamily = Overpass), cursorBrush = SolidColor(k.primo)) }
    T("Dati: © collaboratori OpenStreetMap, OpenMapTiles, OpenFreeMap. Percorsi: BRouter e Valhalla (FOSSGIS). Traffico: TomTom. Satellite: Sentinel-2 cloudless © EOX oppure TomTom. Meteo: Open-Meteo. Versione ${BuildConfig.VERSION_NAME}.", Modifier.padding(top = 8.dp), 12.sp, col = k.tenue)
}

/** Avvia l'accesso con Google; restituisce la funzione da collegare al pulsante. */
@Composable private fun accesso(m: Motore): () -> Unit { val att = LocalContext.current as android.app.Activity
    fun esito(e: String?) { if (e != null) m.avviso = e else m.entrato() }
    val schermo = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { esito(m.conto.risposta(it.data)) }
    return { if (!m.occupato) m.conto.entra(att, { schermo.launch(androidx.activity.result.IntentSenderRequest.Builder(it.intentSender).build()) }, ::esito) }
}
@Composable private fun SezioneConto(m: Motore) { val k = LocalTinte.current; val o = m.memoria; val entra = accesso(m)
    T("Account Google", Modifier.padding(top = 8.dp), 19.sp, Forte)
    if (o.conto.isEmpty()) { T("Facoltativo: ritrovi preferiti e destinazioni sugli altri dispositivi e puoi aggiungere amici.", dim = 14.sp, col = k.tenue); Bottone(if (m.occupato) "Attendi…" else "Accedi con Google", Modifier.fillMaxWidth(), fai = entra) }
    else { T("Accesso eseguito come ${o.conto}. I tuoi luoghi stanno nel tuo Google Drive, in uno spazio che vede solo questa app.", dim = 14.sp, col = k.tenue); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone(if (m.occupato) "Attendi…" else "Sincronizza ora", Modifier.weight(1f), false) { if (!m.occupato) { if (m.conto.attivo) m.sincronizza() else entra() } }; Bottone("Esci", pieno = false) { m.esci() } }
        if (m.amici.iscritto) { var sicuro by remember { mutableStateOf(false) }; Gettone(if (sicuro) "Conferma: cancella utenza e amicizie" else "Cancella la mia utenza dal sito", sicuro) { if (sicuro) m.amicizia("cancella", "Utenza cancellata") else sicuro = true } } }
}
@Composable private fun PaginaAmici(m: Motore, guarda: (Viaggio) -> Unit, chiudi: () -> Unit) = Pagina("Amici", chiudi) { val k = LocalTinte.current; val g = m.amici; val ctx = LocalContext.current; val entra = accesso(m)
    var elimina by remember { mutableIntStateOf(0) }; var chi by remember { mutableStateOf("") }
    if (!g.iscritto) { T("Con un accesso puoi vedere sulla mappa i viaggi degli amici che accetti, e loro i tuoi quando decidi di mostrarli."); Bottone(if (m.occupato) "Attendi…" else "Accedi con Google", Modifier.fillMaxWidth(), fai = entra); return@Pagina }
    @Composable fun Carta(nuovo: Boolean = false, d: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(k.campo).border(2.5.dp, if (nuovo) k.primo else Color.Transparent, RoundedCornerShape(14.dp)).padding(14.dp, 12.dp), Arrangement.spacedBy(8.dp), content = d)
    @OptIn(ExperimentalLayoutApi::class) @Composable fun Azioni(d: @Composable FlowRowScope.() -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = d)
    g.arrivate.forEach { a -> Carta(true) { T("${a.nome} vuole la tua amicizia", peso = Forte, dim = 17.sp); T("${a.email}. Se accetti, vi vedrete a vicenda i viaggi che scegliete di mostrare.", dim = 14.sp, col = k.tenue)
        Azioni { Gettone("Accetta", true) { m.amicizia("rispondi", "Ora siete amici", "id" to a.id, "si" to 1) }; Gettone("Rifiuta", false) { m.amicizia("rispondi", "", "id" to a.id, "si" to 0) }; Gettone("Blocca", false) { m.amicizia("blocca", "", "id" to a.id) } } } }
    g.amici.forEach { a -> Carta { T(a.nome, peso = Forte, dim = 17.sp); val v = a.viaggio
        T(if (v == null) "Nessun viaggio in corso" else "Verso ${v.meta}, arriva alle ${DateFormat.getTimeFormat(ctx).format(Date(System.currentTimeMillis() + (v.secondi * 1000).toLong()))}, mancano ${NavEngine.shortDistance(v.metri)}", dim = 14.sp, col = k.tenue)
        Azioni { if (v != null) Gettone("Vedi sulla mappa", true) { guarda(v) }; Gettone(if (a.mostro) "Vede i tuoi viaggi" else "Non vede i tuoi viaggi", false) { m.amicizia("mostra", "", "id" to a.id, "si" to if (a.mostro) 0 else 1) }
            Gettone(if (elimina == a.id) "Conferma: elimina" else "Elimina", elimina == a.id) { if (elimina == a.id) { elimina = 0; m.amicizia("elimina", "Amicizia eliminata: non vi vedete più", "id" to a.id) } else elimina = a.id } } } }
    if (g.amici.isEmpty() && g.arrivate.isEmpty()) T("Non hai ancora amici qui. Dai a qualcuno il tuo codice, oppure scrivi il suo.", col = k.tenue)
    T("Aggiungi un amico", Modifier.padding(top = 8.dp), 19.sp, Forte)
    Box(Modifier.fillMaxWidth().height(50.dp).border(2.dp, k.tenue, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp), Alignment.CenterStart) { if (chi.isEmpty()) T("Codice amico o email", col = k.tenue); BasicTextField(chi, { chi = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Codice amico o email" }, singleLine = true, textStyle = TextStyle(k.testo, 17.sp, fontFamily = Overpass), cursorBrush = SolidColor(k.primo)) }
    Bottone("Invia richiesta", Modifier.fillMaxWidth()) { if (chi.isNotBlank()) { m.amicizia("invita", "Richiesta inviata, se la persona è iscritta", "chi" to chi.trim()); chi = "" } }
    if (g.inviate > 0) T(if (g.inviate == 1) "Una richiesta in attesa di risposta." else "${g.inviate} richieste in attesa di risposta.", dim = 14.sp, col = k.tenue)
    val cod = g.codice.take(4) + " " + g.codice.drop(4); T("Il tuo codice: $cod", Modifier.padding(top = 8.dp), 19.sp, Forte)
    Bottone("Condividi il codice", Modifier.fillMaxWidth(), false) { ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, "Aggiungimi su Navigatore Italia, il mio codice amico è $cod: https://www.lenotedelfaro.it/app/nav/Navigatore-Italia.html"), null)) }
    if (g.bloccati.isNotEmpty()) { T("Persone bloccate", Modifier.padding(top = 8.dp), 19.sp, Forte); g.bloccati.forEach { a -> Carta { T(a.nome, peso = Medio); Gettone("Sblocca", false) { m.amicizia("elimina", "", "id" to a.id) } } } }
}
@Composable private fun SezioneAggiornamenti(m: Motore) { val k = LocalTinte.current; val a = m.aggiornamenti
    T("Aggiornamenti", Modifier.padding(top = 8.dp), 19.sp, Forte)
    T("Scarica da sola app e mappe", peso = Medio, dim = 15.sp); Scelte(listOf("wifi" to "Con Wi‑Fi", "sempre" to "Sempre", "mai" to "Mai"), m.memoria.rete) { m.memoria.rete = it }
    if (a.stato.isNotEmpty()) T(a.stato, dim = 14.sp, col = k.tenue); if (Aggiornamenti.ultimoEsito.isNotEmpty()) T(Aggiornamenti.ultimoEsito, dim = 14.sp, col = k.terra)
    if (a.pronta.isNotEmpty()) { if (a.novita.isNotEmpty()) T(a.novita, dim = 15.sp); Bottone("Installa la versione ${a.pronta}", Modifier.fillMaxWidth()) { a.installa() } } else Bottone("Cerca aggiornamenti", Modifier.fillMaxWidth(), false) { m.manutenzione(true) }
    T("Versione installata: ${BuildConfig.VERSION_NAME}", dim = 13.sp, col = k.tenue)
}
@Composable private fun Novita(m: Motore, chiudi: () -> Unit) = Pagina("Aggiornamento pronto", chiudi) { SezioneAggiornamenti(m); T("Preferiti, impostazioni e mappe salvate restano al loro posto.", dim = 14.sp, col = LocalTinte.current.tenue) }

@Composable private fun FotoStrada(t: String, lat: Double, lon: Double) { val ctx = LocalContext.current; val k = LocalTinte.current
    Box(Modifier.heightIn(min = 44.dp).clickable { try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(java.lang.String.format(java.util.Locale.ROOT, "https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=%.6f,%.6f", lat, lon)))) } catch (e: Exception) { /* nessun browser */ } }, Alignment.CenterStart) { Text(t, color = k.primo, fontSize = 16.sp, fontFamily = Overpass, fontWeight = Medio, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline) } }

@Composable private fun Scheda(t: String, n: String, on: Boolean, mod: Modifier, fai: () -> Unit) { val k = LocalTinte.current; Column(mod.heightIn(min = 82.dp).clip(RoundedCornerShape(14.dp)).background(k.campo).border(2.5.dp, if (on) k.primo else Color.Transparent, RoundedCornerShape(14.dp)).clickable(onClick = fai).padding(14.dp, 12.dp, 12.dp, 9.dp)) { T(t, peso = Forte, dim = 17.sp); T(n, dim = 14.sp, col = k.tenue) } }

@Composable private fun BoxScope.Vista(m: Motore, centra: () -> Unit, chiudi: () -> Unit) { BackHandler(onBack = chiudi)
    Foglio { Testata("Da dove guardi", chiudi = chiudi)
        listOf(Triple("dietro", "Da dietro", "L'auto davanti a te, in 3D"), Triple("strada", "Da strada", "Bassa, fra i palazzi"), Triple("alto", "Dall'alto", "L'auto vista da sopra"), Triple("nord", "Mappa ferma", "Dall'alto, con il nord in su")).chunked(2).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { (id, t, n) -> Scheda(t, n, m.memoria.vista == id, Modifier.weight(1f)) { m.memoria.vista = id; m.segue = true; centra(); chiudi() } } } }
        m.posizione?.let { FotoStrada("Foto reale della strada in cui ti trovi", it.lat, it.lon) }
    } }

@Composable private fun Aspetto(m: Motore, chiudi: () -> Unit) = Pagina("Aspetto della mappa", chiudi) {
    val k = LocalTinte.current; val o = m.memoria; val ctx = LocalContext.current
    listOf(Triple("giorno", "Cartello", "Colori chiari e cartelli stradali"), Triple("realistico", "Realistica", "Facciate con finestre e asfalto"), Triple("satellite", "Satellite", "Foto dall'alto, serve internet"), Triple("plastico", "Plastico", "Città bianca, istruzioni in basso")).chunked(2).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { (id, t, n) -> Scheda(t, n, o.stile == id, Modifier.weight(1f)) { o.stile = id } } } }
    T("Modalità notturna", Modifier.padding(top = 8.dp), 19.sp, Forte)
    Scelte(listOf("tramonto" to "Tramonto", "sempre" to "Sempre", "mai" to "Mai", "orario" to "Orario"), o.notte) { o.notte = it }
    fun ora(x: Int) = "%02d:%02d".format(x / 60, x % 60)
    if (o.notte == "orario") Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { listOf("Dalle" to true, "Alle" to false).forEach { (t, inizio) -> val x = if (inizio) o.notteDa else o.notteA
        Bottone("$t ${ora(x)}", Modifier.weight(1f), false) { android.app.TimePickerDialog(ctx, { _, h, mi -> if (inizio) o.notteDa = h * 60 + mi else o.notteA = h * 60 + mi }, x / 60, x % 60, true).show() } } }
    if (o.notte == "tramonto") { val p = m.posizione; val (a, t) = Stile.sole(p?.lat ?: 42.3, p?.lon ?: 12.5); val f = DateFormat.getTimeFormat(ctx); T("Oggi si scurisce alle ${f.format(Date(t))} e torna chiara alle ${f.format(Date(a))}.", dim = 14.sp, col = k.tenue) }
    T("Mostra sulla mappa", Modifier.padding(top = 8.dp), 19.sp, Forte)
    UTILI.take(3).forEach { u -> Riga(u.nome, listOf("Tocca il simbolo per andarci", "Locali con pizza nel nome", "Centri e grandi magazzini")[UTILI.indexOf(u)], o.attiva("utile-${u.id}")) { o.imposta("utile-${u.id}", it) } }
}

private val COLORI = listOf(0xC92F1F, 0xF1F2F0, 0xB9BEC3, 0x59656C, 0x15181B, 0x2458A8, 0x8FB7BD, 0x8A9A3C, 0x2F6B4A, 0xE5AD2E, 0xB39A78, 0xD9692B)

@Composable private fun Garage(m: Motore, chiudi: () -> Unit) = Pagina("Garage", chiudi) {
    val k = LocalTinte.current; val o = m.memoria; val ctx = LocalContext.current; val v = m.veicolo; val col = Color(o.colore(v.id))
    val foto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(m::importaFoto) }; val glb = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(m::importaModello) }
    Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(18.dp)).background(k.campo)) {
        val vetrina = remember { VeicoloView(ctx).apply { vetrina = true } }
        AndroidView({ vetrina }, Modifier.fillMaxSize())
        LaunchedEffect(v.id, o.giro, m.giro) { val f = m.modelloMio(); vetrina.carica(if (v === MIO) "mio${f.lastModified()}" else v.id, { if (v === MIO) f.readBytes() else Risorse.byte(ctx, "modelli/${v.id}.glb") }, v.lungo, if (v === MIO) o.giro else 0); vetrina.colora(o.colore(v.id)) }
        LaunchedEffect(o.colore(v.id)) { vetrina.colora(o.colore(v.id)) }
        LaunchedEffect(Unit) { while (true) withFrameNanos { vetrina.disegna(Inquadratura(), 0.0, 0.0, 0.0, it) } }
        DisposableEffect(Unit) { onDispose { vetrina.chiudi() } }
    }
    var nome by remember(v.id) { mutableStateOf(o.nome(v)) }
    Box(Modifier.fillMaxWidth().height(50.dp).border(2.dp, k.riga, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp), Alignment.CenterStart) { BasicTextField(nome, { nome = it.take(40); o.rinomina(v.id, nome) }, Modifier.fillMaxWidth().padding(top = 3.dp).semantics { contentDescription = "Nome del veicolo" }, singleLine = true, textStyle = TextStyle(k.testo, 19.sp, Forte, fontFamily = Overpass), cursorBrush = SolidColor(k.primo)) }
    T(v.nota + ". Tocca il nome per cambiarlo.", dim = 14.sp, col = k.tenue)
    if (v !== MIO) {
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { COLORI.forEach { x -> val y = Color(0xFF000000 or x.toLong()); Box(Modifier.size(48.dp).border(3.dp, if (y == col) k.primo else k.riga, CircleShape).padding(6.dp).background(y, CircleShape).clip(CircleShape).clickable { o.colora(v.id, y.toArgb()) }.semantics { contentDescription = "Colore" }) } }
        val hsv = remember(v.id) { FloatArray(3).also { android.graphics.Color.colorToHSV(o.colore(v.id), it) } }; var h by remember(v.id) { mutableFloatStateOf(hsv[0]) }; var l by remember(v.id) { mutableFloatStateOf(hsv[2]) }; var sa by remember(v.id) { mutableFloatStateOf(hsv[1]) }
        fun usa() = o.colora(v.id, android.graphics.Color.HSVToColor(floatArrayOf(h, sa, l)))
        T("Colore su misura", peso = Medio, dim = 15.sp)
        Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(Brush.horizontalGradient(List(7) { Color.hsv(it * 60f % 360f, 0.85f, 0.9f) })))
        Slider(h, { h = it; if (sa < 0.2f) sa = 0.75f; usa() }, Modifier.height(32.dp).semantics { contentDescription = "Tinta" }, valueRange = 0f..359f)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Column(Modifier.weight(1f)) { T("Intensità", dim = 13.sp, col = k.tenue); Slider(sa, { sa = it; usa() }, Modifier.height(32.dp)) }; Column(Modifier.weight(1f)) { T("Luminosità", dim = 13.sp, col = k.tenue); Slider(l, { l = it; usa() }, Modifier.height(32.dp)) } }
    } else Bottone("Gira il modello di 90°", Modifier.fillMaxWidth(), false) { o.giro += 1 }
    val tutti = AUTO + MOTO + PIEDI + if (m.modelloMio().exists()) listOf(MIO) else emptyList()
    tutti.chunked(3).forEach { r -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { r.forEach { x -> val on = x.id == v.id
        Column(Modifier.weight(1f).heightIn(min = 92.dp).clip(RoundedCornerShape(12.dp)).background(k.campo).border(2.5.dp, if (on) k.primo else Color.Transparent, RoundedCornerShape(12.dp)).clickable { when (x) { MOTO -> o.modo = "moto"; PIEDI -> o.modo = "piedi"; else -> { o.modo = "auto"; o.auto = x.id } } }.padding(8.dp), Arrangement.Center, Alignment.CenterHorizontally) { Box(Modifier.size(26.dp).background(Color(o.colore(x.id)), CircleShape).border(1.dp, k.tenue, CircleShape)); T(o.nome(x), Modifier.padding(top = 8.dp), 14.sp, Medio, righe = 2, al = TextAlign.Center) } }; repeat(3 - r.size) { Spacer(Modifier.weight(1f)) } } }
    T("La tua auto", Modifier.padding(top = 8.dp), 19.sp, Forte)
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, m.giro) { value = withContext(Dispatchers.IO) { val f = m.foto(); if (!f.exists()) null else { val q = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(f.path, q); BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = maxOf(1, q.outWidth / 1200) })?.asImageBitmap() } } }
    bmp?.let { Image(it, "Foto della tua auto", Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone(if (bmp == null) "Aggiungi foto" else "Cambia foto", Modifier.weight(1f), false) { foto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }; Bottone("Importa 3D", Modifier.weight(1f), false) { glb.launch(arrayOf("model/gltf-binary", "application/octet-stream", "*/*")) } }
    T("Il modello 3D importato (file .glb) prende il posto del veicolo sulla mappa.", dim = 14.sp, col = k.tenue)
}

@Composable private fun Offline(m: Motore, chiudi: () -> Unit) = Pagina("Mappe offline", chiudi) {
    val k = LocalTinte.current; val z = m.zone; val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { l: List<Uri> -> l.forEach(m::importa) }
    var conferma by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { z.aggiornaCatalogo() } }
    LaunchedEffect(Unit) { while (true) { z.aggiorna(); delay(1000) } }
    LaunchedEffect(z.versione) { if (z.versione > 0) m.apriZone() }
    T("Senza rete funzionano mappa, palazzi 3D, ricerca, calcolo del percorso e voce. Servono internet per traffico e foto satellitari.")
    T("Aggiorna da sola le mappe salvate", peso = Medio, dim = 15.sp); Scelte(listOf("wifi" to "Con Wi‑Fi", "sempre" to "Sempre", "mai" to "Mai"), m.memoria.rete) { m.memoria.rete = it }
    Riga("Scarica la zona in cui mi trovo", "Da sola, con la rete scelta qui sopra: da 160 MB a 1,1 GB per zona", m.memoria.attiva("autozona")) { m.memoria.imposta("autozona", it) }
    val vecchie = ZONE.filter { z.vecchia(it) && z.stati[it.id]?.inCorso != true }
    if (vecchie.isNotEmpty()) Bottone(if (vecchie.size == 1) "Aggiorna la mappa" else "Aggiorna ${vecchie.size} mappe", Modifier.fillMaxWidth()) { vecchie.forEach { z.rinnova(it, true) } }
    else if (z.mappe().isNotEmpty() && z.dataCatalogo.isNotEmpty() && z.stati.values.none { it.inCorso }) T("Le mappe salvate sono aggiornate al ${z.dataCatalogo.split("-").reversed().joinToString("/")}.", dim = 14.sp, col = k.ok)
    if (z.messaggio.isNotEmpty()) Box(Modifier.fillMaxWidth().background(c(0xFFF3C2), RoundedCornerShape(12.dp)).padding(14.dp, 12.dp, 14.dp, 9.dp)) { T(z.messaggio, dim = 15.sp, col = c(0x3A2C00)) }
    for (x in ZONE) { val s = z.stati[x.id] ?: StatoZona(); val peso = z.peso(x) / 1_000_000
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(k.campo).padding(14.dp), Arrangement.spacedBy(8.dp)) {
            T(x.nome, peso = Forte, dim = 19.sp); T(x.regioni, dim = 14.sp, col = k.tenue)
            when {
                s.inCorso -> { LinearProgressIndicator({ if (s.totale > 0) (s.fatto.toFloat() / s.totale).coerceIn(0f, 1f) else 0f }, Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), k.ok, k.riga); Row(verticalAlignment = Alignment.CenterVertically) { T(s.errore.ifEmpty { "${s.fatto / 1_000_000} di ${s.totale / 1_000_000} MB" }, Modifier.weight(1f), 14.sp); Gettone("Annulla", false) { z.annulla(x) } } }
                s.pronta -> Row(verticalAlignment = Alignment.CenterVertically) { T(if (z.vecchia(x)) "C'è una mappa più recente" else "Pronta, ${s.mb} MB", Modifier.weight(1f), 15.sp, Medio, k.ok); Gettone(if (conferma == x.id) "Conferma" else "Elimina", conferma == x.id) { if (conferma == x.id) { z.elimina(x); conferma = "" } else conferma = x.id } }
                else -> Bottone(if (peso > 0) "Scarica, $peso MB" else "Scarica", Modifier.fillMaxWidth()) { z.scarica(x) }
            }
        }
    }
    Bottone("Scarica tutta Italia", Modifier.fillMaxWidth(), false) { ZONE.forEach(z::scarica) }
    Bottone("Importa da file", Modifier.fillMaxWidth(), false) { file.launch(arrayOf("*/*")) }
}
