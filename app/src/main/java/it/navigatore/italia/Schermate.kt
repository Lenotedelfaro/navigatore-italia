package it.navigatore.italia

import android.graphics.BitmapFactory
import android.content.Intent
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Brush
import androidx.core.view.WindowCompat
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
import androidx.compose.ui.semantics.password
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
import it.navigatore.core.Aperture
import it.navigatore.core.Geo
import it.navigatore.core.Strade
import it.navigatore.core.Maneuver
import it.navigatore.core.NavEngine
import it.navigatore.core.Punti
import it.navigatore.core.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

val Overpass = FontFamily(Font(R.font.overpass_medium, FontWeight.Medium), Font(R.font.overpass_semibold, FontWeight.Bold), Font(R.font.overpass_bold, FontWeight.ExtraBold))

class Tinte(val su: Color, val testo: Color, val tenue: Color, val riga: Color, val primo: Color, val suPrimo: Color, val campo: Color, val ok: Color, val terra: Color, val cartello: Color, val suCartello: Color, val bordo: Color, val scura: Boolean = false)

internal fun c(v: Long) = Color(0xFF000000 or v)
fun tinte(s: String) = when (s) {
    "notte" -> Tinte(c(0x231D43), c(0xF4F1FF), c(0xBDB4E0), c(0x40376B), c(0x6FD8FF), c(0x15122A), c(0x322A5A), c(0x4FD6A5), c(0xFFB27A), Color(0xE61D1838), c(0xF4F1FF), Color.Transparent, true)
    "nero" -> Tinte(c(0x121416), Color.White, c(0xB9C1C7), c(0x33393E), c(0x4FB8FF), c(0x001523), c(0x24292D), c(0x3DDC8A), c(0xFFB27A), Color(0xE60B0D0F), Color.White, Color.Transparent, true)
    "plastico-notte" -> Tinte(c(0x1C2024), Color.White, c(0xB9C1C8), c(0x3A4148), c(0xFF7A4A), c(0x1C1210), c(0x2C3238), c(0x4FD6A5), c(0xE0A060), Color(0xE614171B), Color.White, Color.Transparent, true)
    "satellite" -> Tinte(c(0x1C241F), Color.White, c(0xC3CDC6), c(0x3A453E), c(0x2F7BFF), Color.White, c(0x2C3630), c(0x37B47A), c(0xE0A060), Color(0xD6121814), Color.White, Color.Transparent, true)
    "plastico" -> Tinte(Color.White, c(0x1C2730), c(0x50606C), c(0xDDE3E7), c(0xFF5A26), c(0x1C1210), c(0xEEF2F4), c(0xC23E12), c(0x8A4B14), c(0xFF5A26), c(0x1C1210), Color.Transparent)
    else -> Tinte(Color.White, c(0x14202B), c(0x46545F), c(0xDDE3E7), c(0x0B4EA2), Color.White, c(0xEEF2F4), c(0x00703C), c(0x8A4B14), c(0x0B4EA2), Color.White, Color.White)
}
val LocalTinte = staticCompositionLocalOf { tinte("giorno") }

// --- elementi comuni ---
@Composable fun T(t: String, mod: Modifier = Modifier, dim: TextUnit = 16.sp, peso: FontWeight = FontWeight.Medium, col: Color = Color.Unspecified, righe: Int = Int.MAX_VALUE, al: TextAlign? = null) =
    Text(DalSito.testo(t), mod, color = if (col == Color.Unspecified) LocalContentColor.current else col, fontSize = dim, lineHeight = dim * 1.25f, fontWeight = peso, fontFamily = Overpass, maxLines = righe, overflow = TextOverflow.Ellipsis, textAlign = al)

val Forte = FontWeight.ExtraBold; val Medio = FontWeight.Bold

@Composable fun Icona(d: String, mod: Modifier = Modifier.size(26.dp), lato: Float = 26f, spesso: Float = 2.3f, col: Color = LocalContentColor.current, pieno: Boolean = false) {
    val p = remember(d) { PathParser().parsePathString(d).toPath() }
    Canvas(mod) { scale(size.width / lato, size.height / lato, Offset.Zero) { if (pieno) drawPath(p, col) else drawPath(p, col, style = Stroke(spesso, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
}
object Ic {
    const val ALTRI = "M6 13h.01M13 13h.01M20 13h.01"
    const val STRATI = "M13 3l10 5.5-10 5.5L3 8.5zM3 13.500L13 19l10-5.500M3 18.200l10 5.500 10-5.500"
    const val AUTO = "M4 17v-3.500l2.500-6A2 2 0 0 1 8.400 6.200h9.200a2 2 0 0 1 1.900 1.300l2.500 6V20h-3v-2H7v2H4zM4.500 13h17M7.500 15.500h2M16.500 15.500h2"
    const val MOTO = "M9.500 18.500a3.700 3.700 0 1 1-7.400 0a3.700 3.700 0 0 1 7.400 0M23.900 18.500a3.700 3.700 0 1 1-7.400 0a3.700 3.700 0 0 1 7.400 0M5.800 18.500l3.700-6h6.500l-3 6H9.500M20.200 18.500l-4-11h-3.200M9.500 12.500L7.500 10H3.500M16 7.500h2.500"
    const val OMINO = "M16.300 4.300a2.100 2.100 0 1 1-4.200 0a2.100 2.100 0 0 1 4.200 0M13.500 9l-1.300 7M12.200 16l4 2.800 1 5.200M12.200 16l-1.700 4-3.500 4M13.500 9l-4.300 2.200-1 4.300M13.500 9l2.500 4 3.800 1.300"
    const val REGOLA = "M4 7h10M20 7h2M4 13h3M13 13h9M4 19h11M21 19h1M19.500 7a2.500 2.500 0 1 1-5 0a2.500 2.500 0 0 1 5 0M12.500 13a2.500 2.500 0 1 1-5 0a2.500 2.500 0 0 1 5 0M20.500 19a2.500 2.500 0 1 1-5 0a2.500 2.500 0 0 1 5 0"
    const val QUI = "M22 4L3.500 11.500l8 3 3 8z"; const val X = "M6 6l14 14M20 6L6 20"; const val INDIETRO = "M16 5l-8 8 8 8"
    const val SUONA = "M8 5l13 8-13 8z"; const val PAUSA = "M9 5v16M17 5v16"; const val DOPO = "M6 6l10 7-10 7zM20 6v14"; const val PRIMA = "M20 6l-10 7 10 7zM6 6v14"
    const val MICROFONO = "M13 3.500a3.500 3.500 0 0 1 3.500 3.500v6a3.500 3.500 0 0 1-7 0V7A3.500 3.500 0 0 1 13 3.500zM5.500 12.500a7.500 7.500 0 0 0 15 0M13 20v3"
    const val VOCE = "M4 10v6h4l6 5V5l-6 5zM18 9.500a5 5 0 0 1 0 7M21 6.500a9.500 9.500 0 0 1 0 13"; const val MUTO = "M4 10v6h4l6 5V5l-6 5zM18 10l6 6M24 10l-6 6"
    const val STELLA20 = "M13 2.500l3.300 6.900 7.400 0.900-5.500 5.200 1.400 7.400L13 19.200l-6.600 3.700 1.400-7.400-5.500-5.200 7.400-0.900z"
    const val PIU = "M13 5v16M5 13h16"; const val MENO = "M5 13h16"; const val INTERO = "M4 9V4h5M22 9V4h-5M4 17v5h5M22 17v5h-5M8 17c3-1 2-7 5-8s4 2 5-1"; const val MENU = "M4 7h18M4 13h18M4 19h18"
    const val DIARIO = "M4 22V13M10 22V6M16 22v-7M22 22V3"; const val SIMULA = "M7 4v18l14-9z"; const val STORICO = "M4 13a9 9 0 1 0 3-6.700M4 4v5h5M13 8v5.500l3.500 2.500"; const val SEGNALA = "M13 4l10 18H3zM13 10.500v5.500M13 18.800v.5"; const val AGGIORNA = "M21 13a8 8 0 1 1-2.500-5.800M21 3v5h-5"
    const val AMICI = "M14 9a4 4 0 1 1-8 0a4 4 0 0 1 8 0M3 21c0-4.500 3-6.500 7-6.500s7 2 7 6.500M17.500 5.500a4 4 0 0 1 0 7M19.500 15c2.300 0.800 3.500 2.800 3.500 6"
    const val STELLA = "M10 1.8l2.5 5.3 5.7 0.7-4.2 4 1.1 5.700L10 14.700l-5.100 2.800 1.100-5.700-4.200-4 5.700-0.700z"
    const val GIU = "M13 4v13M7 12l6 6 6-6M5 22h16"
}
internal val FRECCE = mapOf(
    Maneuver.Type.DX to "M14 48V28a8 8 0 0 1 8-8h20M32 9l11 11-11 11", Maneuver.Type.SX to "M38 48V28a8 8 0 0 0-8-8H10M20 9L9 20l11 11",
    Maneuver.Type.LEGG_DX to "M18 48V32L38 12M24 11h15v15", Maneuver.Type.LEGG_SX to "M34 48V32L14 12M28 11H13v15", Maneuver.Type.USCITA_DX to "M18 48V32L38 12M24 11h15v15", Maneuver.Type.USCITA_SX to "M34 48V32L14 12M28 11H13v15",
    Maneuver.Type.STR_DX to "M16 48V14l22 22M38 20v17H22", Maneuver.Type.STR_SX to "M36 48V14L14 36M14 20v17h16",
    Maneuver.Type.TIENI_DX to "M20 48V34c0-8 14-8 14-24M24 18L34 7l10 11M20 30V20", Maneuver.Type.TIENI_SX to "M32 48V34c0-8-14-8-14-24M8 18L18 7l10 11M32 30V20",
    Maneuver.Type.INVERSIONE to "M36 48V20a10 10 0 0 0-20 0v20M7 31l9 10 9-10", Maneuver.Type.ROTATORIA to "M26 48V38M26 38a11 11 0 1 1 10-7M30 22h13V9",
    Maneuver.Type.ARRIVO to "M16 48V8M16 9h22l-6 8 6 8H16", Maneuver.Type.IMMISSIONE to "M30 48V8M20 18L30 7l10 11M12 44c0-12 18-10 18-22"
)
private const val CAMERA = "M4 10h14v11H4zM18 13l7-3v11l-7-3"; private const val CAVALLETTO = "M5 6h12v9H5zM17 8.500l7-3v10l-7-3M9 15l-4 10M13 15l4 10M11 15v7"; private const val POMPA = "M8 21V7.500A1.500 1.500 0 0 1 9.500 6h4A1.500 1.500 0 0 1 15 7.500V21M6 21h11M8 12h7M15 12h1.500a1.500 1.500 0 0 1 1.500 1.500V17a1.200 1.200 0 0 0 2.400 0V9.500L18 7"
internal const val DRITTO = "M26 48V8M14 20L26 7l12 13"

@Composable fun Bottone(t: String, mod: Modifier = Modifier, pieno: Boolean = true, fai: () -> Unit) { val k = LocalTinte.current
    Box(mod.height(54.dp).clip(RoundedCornerShape(14.dp)).background(if (pieno) k.primo else k.campo).clickable(onClick = fai).padding(horizontal = 18.dp), Alignment.Center) { T(t, Modifier.padding(top = 3.dp), 18.sp, Forte, if (pieno) k.suPrimo else k.testo, 1) } }
/** Telefono in orizzontale: quello che serve sta in una colonna stretta a sinistra, i tasti sul bordo destro, la strada resta libera in mezzo. */
@Composable fun steso() = LocalConfiguration.current.let { it.screenWidthDp >= 560 && it.screenHeightDp < 500 && it.screenWidthDp > it.screenHeightDp }
@Composable internal fun colonna() = (LocalConfiguration.current.screenWidthDp * 0.38f).coerceIn(272f, 292f).dp
@Composable fun Tondo(nome: String, mod: Modifier = Modifier, lato: Int = 50, fai: () -> Unit, dentro: @Composable BoxScope.() -> Unit) { val k = LocalTinte.current
    Box(mod.shadow(4.dp, RoundedCornerShape(12.dp)).size(lato.dp).background(k.su, RoundedCornerShape(12.dp)).clickable(onClickLabel = nome, onClick = fai).semantics { contentDescription = nome }, Alignment.Center) { CompositionLocalProvider(LocalContentColor provides k.testo) { dentro() } } }
@Composable fun Gettone(t: String, on: Boolean, fai: () -> Unit) { val k = LocalTinte.current; val f = RoundedCornerShape(22.dp)
    Box(Modifier.height(44.dp).clip(f).background(if (on) k.testo else Color.Transparent).border(2.dp, if (on) k.testo else k.tenue, f).clickable(onClick = fai).padding(horizontal = 14.dp), Alignment.Center) { T(t, Modifier.padding(top = 2.dp), 14.sp, Medio, if (on) k.su else k.testo, 1) } }
@Composable fun <X> Scelte(v: List<Pair<X, String>>, ora: X, col: Color = LocalTinte.current.primo, mod: Modifier = Modifier, fai: (X) -> Unit) { val k = LocalTinte.current
    Row(mod.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(k.campo).padding(4.dp), Arrangement.spacedBy(4.dp)) { v.forEach { (id, t) -> val on = id == ora
        Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(9.dp)).background(if (on) col else Color.Transparent).clickable { fai(id) }, Alignment.Center) { T(t, Modifier.padding(top = 2.dp), 15.sp, Medio, if (on) (if (col == k.primo) k.suPrimo else k.su) else k.testo, 1) } } } }
/** Auto, moto o a piedi: si vede sempre quale mezzo è in uso e si cambia con un tocco. */
@Composable fun Mezzi(m: Motore, mod: Modifier = Modifier) { val k = LocalTinte.current; val f = RoundedCornerShape(16.dp)
    Row(mod.shadow(5.dp, f).background(k.su, f).padding(4.dp), Arrangement.spacedBy(3.dp)) { for ((id, t, i) in MEZZI) { val on = m.modo == id; val n = if (on) m.parco.nomeBreve(id) else ""
        Row(Modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(if (on) k.primo else Color.Transparent).clickable(onClickLabel = t) { if (on && n.isNotEmpty()) m.apri = "veicoli" else m.cambiaMezzo(id) }.semantics { contentDescription = t + if (n.isEmpty()) "" else ", $n: cambia veicolo" }.padding(horizontal = 11.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Icona(i, Modifier.size(26.dp), 26f, 2.2f, if (on) k.suPrimo else k.testo); if (on) T(n.ifEmpty { t }, Modifier.padding(top = 3.dp).widthIn(max = 130.dp), 15.sp, Forte, k.suPrimo, 1) } } } }
val MEZZI = listOf(Triple("auto", "Auto", Ic.AUTO), Triple("moto", "Moto", Ic.MOTO), Triple("piedi", "A piedi", Ic.OMINO))
@Composable fun Targa(r: String, col: Color, mod: Modifier = Modifier.width(54.dp)) = Box(mod.height(30.dp).clip(RoundedCornerShape(6.dp)).background(col), Alignment.Center) { T(r, Modifier.padding(top = 2.dp, start = 3.dp, end = 3.dp), 14.sp, Forte, Color.White, 1) }
internal fun autostrada(r: String) = Regex("^(A|RA|E) ?\\d.*").matches(r)
internal val Verde = c(0x00703C); internal val Blu = c(0x0B4EA2); internal val Bruno = c(0x8A4B14)

@Composable fun Schermate(m: Motore) {
    val nome = m.stile; val k = remember(nome) { tinte(Stile.famiglia(nome)) }
    var pagina by remember { mutableStateOf("") }; var storicoDi by remember { mutableIntStateOf(0) }
    val ctx = LocalContext.current; val radice = androidx.compose.ui.platform.LocalView.current
    // orologio, segnale e batteria: chiari di notte e sul satellite, scuri di giorno
    androidx.compose.runtime.SideEffect { (ctx as? android.app.Activity)?.window?.let { w -> WindowCompat.getInsetsController(w, radice).apply { isAppearanceLightStatusBars = !k.scura; isAppearanceLightNavigationBars = !k.scura } } }
    MaterialTheme(if (k.scura) darkColorScheme(primary = k.primo, surface = k.su) else lightColorScheme(primary = k.primo, surface = k.su)) {
        CompositionLocalProvider(LocalTinte provides k, LocalContentColor provides k.testo, LocalTextStyle provides TextStyle(fontFamily = Overpass)) {
            Box(Modifier.fillMaxSize()) {
                val v = remember { MappaView(ctx, m) }
                AndroidView({ v }, Modifier.fillMaxSize())
                // la mappa sfuma sotto l'orologio, che così si legge su qualsiasi sfondo
                val velo = if (k.scura) c(0x0B0E12) else Color.White
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 22.dp).background(Brush.verticalGradient(listOf(velo.copy(alpha = 0.72f), velo.copy(alpha = 0.55f), velo.copy(alpha = 0f)))))
                LifecycleEventEffect(Lifecycle.Event.ON_START) { v.mappa.onStart() }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { v.mappa.onResume(); if (pagina.isEmpty()) v.parti() }
                LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { v.ferma(); v.mappa.onPause() }
                LifecycleEventEffect(Lifecycle.Event.ON_STOP) { v.mappa.onStop() }
                DisposableEffect(Unit) { onDispose { v.ferma(); v.veicolo.chiudi(); v.mappa.onDestroy() } }
                LaunchedEffect(nome, m.zone.versione, m.memoria.traffico, m.memoria.tomtom, m.modo == "piedi", m.online, m.risparmia, m.leggera, m.ricerca.attivita.pronto, m.aggiornamenti.contenuti) { v.aggiornaStile() }
                LaunchedEffect(m.giro, m.punti.giro, m.pericoli.disegno, m.proposta, m.cercaAltre) { v.dati() }; LaunchedEffect(m.punti.scelto, m.punti.gruppo) { v.segnaScelto() }
                LaunchedEffect(m.auto) { if (!m.auto) v.domande() }
                LaunchedEffect(m.apri) { if (m.apri.isNotEmpty()) { pagina = if (m.apri == "chiudi") "" else m.apri; m.apri = "" } }
                LaunchedEffect(pagina) { if (pagina.isEmpty() || pagina == "vista") v.parti() else v.ferma() } // la mappa coperta non consuma GPU
                LaunchedEffect(m.veicolo.id, m.memoria.colore(m.veicolo.id), m.memoria.giro, m.giro, m.aggiornamenti.contenuti) { v.veicoloScelto() }
                LaunchedEffect(m.visto) { v.dati(); m.visto?.let { v.guarda(it) } }
                LaunchedEffect(m.percorsi) { if (m.guida == null && m.percorsi.isNotEmpty()) v.itinerari() }
                val vista = m.posizione != null
                LaunchedEffect(vista) { if (vista && m.meta == null) m.posizione?.let { v.centra(it.lat, it.lon) } }
                LaunchedEffect(m.guida == null) { if (m.guida == null && m.percorsi.isEmpty()) m.posizione?.let { v.centra(it.lat, it.lon) } }

                val g = m.guida
                if (g != null) Guida(m) { pagina = it } else if (m.meta != null) Itinerari(m) { pagina = it } else if (m.visto != null) Passato(m) { pagina = "storico" } else Casa(m) { pagina = it }
                // con il pannello dei percorsi aperto lo spazio è poco: i pulsanti vanno su due colonne
                val scheda = g == null && m.meta != null
                val sopra = m.punti.menu || m.punti.gruppo != null || m.punti.scelto != null && g == null || m.parco.domanda != null && g == null // un pannello aperto copre i tasti
                val aspetto: @Composable () -> Unit = {
                    Tondo("Aspetto della mappa", fai = { pagina = "stile" }) { Icona(Ic.STRATI) }
                    Tondo("Cambia punto di vista", fai = { pagina = if (pagina == "vista") "" else "vista" }) { T(if (m.tre) "3D" else "2D", Modifier.padding(top = 3.dp), peso = Forte) }
                }
                val zoom: @Composable () -> Unit = {
                    Tondo("Ingrandisci", fai = { v.zooma(0.8) }) { Icona(Ic.PIU) }
                    Tondo("Rimpicciolisci", fai = { v.zooma(-0.8) }) { Icona(Ic.MENO) }
                    if (g != null && m.segue || g == null && m.percorsi.isNotEmpty()) Tondo("Percorso intero", fai = { v.intero() }) { Icona(Ic.INTERO) }
                }
                val qui: @Composable () -> Unit = { if (g == null || !m.segue) Tondo("La mia posizione", fai = { m.segue = true; v.zoomNormale(); m.ascolta(); if (g == null) m.posizione?.let { v.centra(it.lat, it.lon) } }) { Icona(Ic.QUI) } }
                val menu: @Composable () -> Unit = { Tondo("Menu", fai = { pagina = "menu" }) { Icona(Ic.MENU) } }
                val basso = LocalConfiguration.current.screenHeightDp < 640; val steso = steso()
                val dove = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(top = if (g != null) (if (m.memoria.stile == "plastico" && !steso && LocalConfiguration.current.screenWidthDp <= 700) 12.dp else 160.dp) else if (scheda) 10.dp else 76.dp, end = 12.dp)
                if (steso && g != null) {
                    LaunchedEffect(m.tutti) { if (m.tutti) { delay(9000); m.tutti = false } } // i tasti che servono di rado si richiudono da soli
                    Row(Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(8.dp), Arrangement.spacedBy(6.dp)) {
                        if (m.tutti) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Tondo("Menu", lato = 44, fai = { pagina = "menu" }) { Icona(Ic.MENU) }; Tondo("Aspetto della mappa", lato = 44, fai = { pagina = "stile" }) { Icona(Ic.STRATI) }; Tondo("Cambia punto di vista", lato = 44, fai = { pagina = if (pagina == "vista") "" else "vista" }) { T(if (m.tre) "3D" else "2D", Modifier.padding(top = 3.dp), peso = Forte) }; if (m.segue) Tondo("Percorso intero", lato = 44, fai = { m.tutti = false; v.intero() }) { Icona(Ic.INTERO) } }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Tondo(if (m.tutti) "Meno tasti" else "Altri tasti", lato = 44, fai = { m.tutti = !m.tutti }) { Icona(Ic.ALTRI, spesso = 4.5f) }; Tondo("Ingrandisci", lato = 44, fai = { v.zooma(0.8) }) { Icona(Ic.PIU) }; Tondo("Rimpicciolisci", lato = 44, fai = { v.zooma(-0.8) }) { Icona(Ic.MENO) }
                            if (!m.segue) Tondo("La mia posizione", lato = 44, fai = { m.segue = true; v.zoomNormale(); m.ascolta() }) { Icona(Ic.QUI) } }
                    }
                } else if (m.elenco || sopra) Unit else if (steso) Column(Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(8.dp), Arrangement.spacedBy(6.dp)) {
                    Tondo("Aspetto della mappa", lato = 44, fai = { pagina = "stile" }) { Icona(Ic.STRATI) }; Tondo("Cambia punto di vista", lato = 44, fai = { pagina = if (pagina == "vista") "" else "vista" }) { T(if (m.tre) "3D" else "2D", Modifier.padding(top = 3.dp), peso = Forte) }
                    Tondo("Ingrandisci", lato = 44, fai = { v.zooma(0.8) }) { Icona(Ic.PIU) }; Tondo("Rimpicciolisci", lato = 44, fai = { v.zooma(-0.8) }) { Icona(Ic.MENO) }; if (m.percorsi.isNotEmpty()) Tondo("Percorso intero", lato = 44, fai = { v.intero() }) { Icona(Ic.INTERO) }
                    Tondo("La mia posizione", lato = 44, fai = { m.segue = true; v.zoomNormale(); m.ascolta(); m.posizione?.let { v.centra(it.lat, it.lon) } }) { Icona(Ic.QUI) }
                } else if (scheda) Row(dove, Arrangement.spacedBy(10.dp)) { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { aspetto(); qui() }; Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { zoom() } }
                else if (g != null && basso) Row(dove, Arrangement.spacedBy(10.dp)) { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { menu(); aspetto() }; Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { zoom(); qui() } }
                else Column(dove, Arrangement.spacedBy(10.dp)) { if (g != null) menu(); aspetto(); zoom(); qui() }
                if (scheda && !steso) Box(Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(start = 12.dp, top = 10.dp)) { menu() }
                LaunchedEffect(Unit) { m.manutenzione() }
                // lo schermo resta acceso solo durante la guida; se si risparmia, nei tratti lunghi senza novità si abbassa da solo
                val finestra = (ctx as? android.app.Activity)?.window; val calmo = m.risparmia && g != null && m.allerta == null && m.ancora == null && m.proposta == null && !m.calcola && (m.stato?.toNext ?: 0.0) > 1200
                val acceso = when (m.memoria.schermo) { "sempre" -> true; "mai" -> false; else -> g != null }; DisposableEffect(acceso) { if (acceso) finestra?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else finestra?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); onDispose { } }
                // gli schermi veloci lavorano al massimo dei fotogrammi, a parità di risoluzione; se si risparmia decide il telefono
                LaunchedEffect(m.risparmia) { finestra?.let { w -> val s = radice.display; val ora = s?.mode; val meglio = if (m.risparmia || ora == null) null else s.supportedModes.filter { it.physicalWidth == ora.physicalWidth && it.physicalHeight == ora.physicalHeight && it.refreshRate < 125 }.maxByOrNull { it.refreshRate }
                    w.attributes = w.attributes.apply { preferredDisplayModeId = meglio?.modeId ?: 0 } } }
                LaunchedEffect(calmo, m.toccato) { fun luce(x: Float) { finestra?.let { w -> w.attributes = w.attributes.apply { screenBrightness = x } } }; luce(-1f); if (calmo) { delay(20_000); luce(0.12f) } }
                val ciclo = androidx.lifecycle.compose.LocalLifecycleOwner.current
                LaunchedEffect(m.amici.iscritto) { ciclo.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { var giro = 0; while (m.amici.iscritto) {
                    // con un amico in viaggio la sua posizione si chiede ogni cinque secondi, anche mentre si guida; altrimenti basta l'elenco ogni tanto
                    val qualcuno = m.amici.amici.any { it.viaggio != null }; if (qualcuno && giro % 5 != 0) m.seguiAmici() else m.aggiornaAmici(); giro++
                    delay(if (qualcuno) (if (m.risparmia) 10_000L else 5_000L) else if (m.risparmia) 120_000L else 30_000L) } } }
                if (g != null) StradeInViaggio(m); SchedaPunti(m) { v.zoomOra }; if (m.meta == null || g != null) DomandaPieno(m); Voce(m); LaunchedEffect(m.zoomDetto) { if (m.zoomDetto != 0) { v.zooma(m.zoomDetto * 0.8); m.zoomDetto = 0 } }
                Popup(m, g == null && pagina.isEmpty() && m.meta == null); if (g == null && pagina.isEmpty() && m.meta == null && !m.prova && m.aggiornamenti.pronta.isEmpty() && m.aggiornamenti.disponibile.isEmpty()) DalSito.avviso?.let { AvvisoDalSito(it) }
                FattiTrovare(m, g == null && pagina.isEmpty() && m.meta == null && m.visto == null && m.aggiornamenti.pronta.isEmpty() && m.aggiornamenti.disponibile.isEmpty()) { pagina = "amici" }
                Richiesta(m, g == null && pagina.isEmpty() && m.meta == null && m.visto == null && m.aggiornamenti.pronta.isEmpty() && m.aggiornamenti.disponibile.isEmpty()) { pagina = "amici" }
                Uscita(m); AltroAccount(m)
                ChiediCopia(m, m.amici.let { a -> !a.iscritto || m.memoria.attiva("chiesto-impara2") && (a.accordo || m.memoria.attiva("chiesto-accordo")) } && g == null && pagina.isEmpty() && m.meta == null && m.visto == null && m.aggiornamenti.pronta.isEmpty() && m.aggiornamenti.disponibile.isEmpty())
                Impara(m, m.amici.let { a -> !a.iscritto || a.letto && a.arrivate.all { "${it.id}" in a.viste } && if (a.accordo) a.scelte || m.memoria.attiva("chieste-scelte") else m.memoria.attiva("chiesto-accordo") } && g == null && pagina.isEmpty() && m.meta == null && m.aggiornamenti.pronta.isEmpty() && m.aggiornamenti.disponibile.isEmpty())
                val fianco = steso && (g != null || m.meta != null)
                AnimatedVisibility(m.avviso.isNotEmpty(), if (fianco) Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(start = (if (g != null) colonna() else largoFoglio()) + 16.dp, end = if (m.tutti) 108.dp else 60.dp, top = 8.dp) else Modifier.align(Alignment.Center)) { Box(Modifier.padding(if (fianco) 0.dp else 24.dp).background(c(0x14202B), RoundedCornerShape(12.dp)).padding(18.dp, 13.dp, 18.dp, 10.dp)) { T(m.avviso, col = Color.White, peso = Medio, al = TextAlign.Center) } }
                LaunchedEffect(m.avviso) { val t = m.avviso; if (t.isNotEmpty()) { delay(4500); if (m.avviso == t) m.avviso = "" } }
                when (pagina) { "opzioni" -> Opzioni(m, { pagina = "zone" }) { pagina = ""; if (m.meta != null) m.ricalcola() }; "garage" -> Garage(m, { pagina = it }) { pagina = "" }; "zone" -> Offline(m) { pagina = "" }; "stile" -> Aspetto(m, { pagina = ""; m.punti.menu = true }) { pagina = "" }; "consumi" -> Consumi(m, { pagina = it }) { pagina = "" }; "veicoli", "dati", "cerca", "importa", "salva" -> Veicoli(m, pagina) { pagina = if (g != null || m.meta != null) "" else "menu" }; "vista" -> Vista(m, { if (g == null) m.posizione?.let { v.centra(it.lat, it.lon) } }) { pagina = "" }; "app" -> Novita(m) { pagina = "" }; "menu" -> Menu(m, { if (it == "storico") storicoDi = 0; pagina = it }) { pagina = "" }; "luoghi" -> Luoghi(m, { pagina = "" }) { pagina = "menu" }; "iscritti" -> PaginaIscritti(m, { pagina = "profilo" }) { pagina = "menu" }; "statistiche" -> Statistiche(m) { pagina = "menu" }; "storico" -> PaginaStorico(m, storicoDi) { pagina = if (storicoDi == 0) "menu" else "amici" }; "voci" -> PaginaVoci(m) { pagina = "menu" }; "profilo" -> Profilo(m, { pagina = it }) { pagina = "menu" }; "simula" -> Simula(m, { pagina = "" }) { pagina = "menu" }; "amici" -> PaginaAmici(m, { pagina = ""; v.guarda(it) }, { storicoDi = it; pagina = "storico" }) { pagina = "" } }
            }
        }
    }
}

@Composable private fun BoxScope.Casa(m: Motore, apri: (String) -> Unit) {
    val k = LocalTinte.current; var t by remember { mutableStateOf("") }; var esiti by remember { mutableStateOf<List<Luogo>>(emptyList()) }; var attivo by remember { mutableStateOf(false) }; var cerca by remember { mutableStateOf(false) }; val f = LocalFocusManager.current
    LaunchedEffect(m.cercaTesto) { if (!m.auto && m.cercaTesto.isNotEmpty()) { t = m.cercaTesto; m.cercaTesto = ""; attivo = true } }
    var intera by remember { mutableStateOf("") } // premuto Cerca senza risultati: si prova anche con l'ultima riserva
    LaunchedEffect(t, intera) { if (t.isBlank()) { esiti = emptyList(); return@LaunchedEffect }
        val p = m.posizione; m.ricerca.suggerisci(t, p?.lat ?: 42.5, p?.lon ?: 12.5, m.memoria.preferiti + m.memoria.recenti, m.memoria.tomtom, { m.controllaRete(); m.online }, { cerca = it }, intera == t) { esiti = it } }
    fun vai(l: Luogo) { f.clearFocus(); attivo = false; t = ""; m.vaiA(l) }
    BackHandler(attivo) { f.clearFocus(); attivo = false; t = "" }
    Column(Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(if (steso()) 8.dp else 12.dp).widthIn(max = if (steso()) 360.dp else 420.dp).fillMaxWidth().shadow(8.dp, RoundedCornerShape(14.dp)).background(k.su, RoundedCornerShape(14.dp))) {
        Row(Modifier.height(if (steso()) 50.dp else 56.dp).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clickable { f.clearFocus(); attivo = false; apri("menu") }.semantics { contentDescription = "Menu" }, Alignment.Center) { Icona(Ic.MENU); if (m.amici.arrivate.isNotEmpty() || m.aggiornamenti.pronta.isNotEmpty()) Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(12.dp).background(c(0xC2189B), CircleShape)) }
            Box(Modifier.weight(1f).padding(top = 3.dp)) {
                if (t.isEmpty()) T("Dove vai?", dim = 18.sp, peso = Medio, col = k.tenue)
                BasicTextField(t, { t = it; attivo = true }, Modifier.fillMaxWidth().semantics { contentDescription = "Dove vai?" }.let { md -> md.clickable { attivo = true } }, textStyle = TextStyle(k.testo, 18.sp, Medio, fontFamily = Overpass), singleLine = true, cursorBrush = SolidColor(k.primo),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { esiti.firstOrNull()?.let(::vai) ?: run { if (!cerca) intera = t } }), interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }.also { s -> LaunchedEffect(s) { s.interactions.collect { i -> if (i is androidx.compose.foundation.interaction.FocusInteraction.Focus) attivo = true } } })
            }
            if (!attivo) Microfono(m, Modifier.size(44.dp))
            if (cerca) CircularProgressIndicator(Modifier.size(20.dp), k.primo, 2.5.dp) else if (!attivo) Box(Modifier.clip(CircleShape).clickable { apri("profilo") }.semantics { contentDescription = if (m.memoria.conto.isEmpty()) "Accedi con Google" else "Il tuo profilo" }) { Volto(m, 38) } else if (attivo) Box(Modifier.size(44.dp).clickable { f.clearFocus(); attivo = false; t = "" }.semantics { contentDescription = "Chiudi" }, Alignment.Center) { Icona(Ic.X, Modifier.size(20.dp)) }
        }
        if (attivo) LazyColumn(Modifier.heightIn(max = if (steso()) (LocalConfiguration.current.screenHeightDp - 96).dp else 460.dp)) {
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
    var elenco by remember { mutableStateOf("") }; val chiuso = !attivo && utile == null && elenco.isEmpty() && !m.punti.menu && m.punti.gruppo == null && m.punti.scelto == null && m.parco.domanda == null
    fun vicini(q: String) { val id = q.substringBefore(':'); ordineBenzinai = if (q.endsWith(":e")) 2 else 0; m.punti.chiudi(); if (id !in Punti.CATEGORIE && id != "iscritti" || id == "benzinai" || id == "farmacie") utile = UTILI.find { it.id == id } else elenco = id }
    LaunchedEffect(m.apriVicini) { if (!m.auto && m.apriVicini.isNotEmpty()) { vicini(m.apriVicini); m.apriVicini = "" } }
    if (chiuso) Column(Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(top = if (steso()) 62.dp else 74.dp, end = 72.dp, start = 12.dp)) { TastoPunti(m)
        m.sosta?.let { Row(Modifier.padding(top = 4.dp).widthIn(max = 320.dp).shadow(4.dp, RoundedCornerShape(12.dp)).background(k.su, RoundedCornerShape(12.dp))) { Tappa("Sosta: ${it.nome}") { m.togliSosta() } } } }
    utile?.let { Vicini(m, it) { utile = null } }; if (elenco.isNotEmpty()) ViciniPunti(m, elenco) { elenco = "" }
    DisposableEffect(utile != null || elenco.isNotEmpty()) { m.elenco = utile != null || elenco.isNotEmpty(); onDispose { m.elenco = false } }
    if (chiuso) Column(Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(bottom = if (steso()) 8.dp else 26.dp), Arrangement.spacedBy(2.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp, 8.dp), Arrangement.spacedBy(8.dp)) {
        m.aPiedi?.let { l -> Pillola("Prosegui a piedi") { m.aPiedi = null; m.cambiaMezzo("piedi"); m.vaiA(l) } }
        if (m.aggiornamenti.pronta.isNotEmpty()) Pillola("Aggiorna l'app") { apri("app") }
        m.memoria.sosta?.let { s -> Pillola("Torna all'auto") { m.cambiaMezzo("piedi"); m.vaiA(s) } }
        if (m.zone.mappe().isEmpty()) Pillola("Scarica le mappe offline") { apri("zone") }
        }
        if (m.via != "" to "") Box(Modifier.padding(start = 12.dp, bottom = 8.dp, end = 84.dp).shadow(4.dp, RoundedCornerShape(12.dp)).background(k.su, RoundedCornerShape(12.dp)).padding(14.dp, 8.dp)) { ViaOra(m) }
        Mezzi(m, Modifier.padding(start = 12.dp))
    }
}
@Composable internal fun Riga1(r: Luogo, togli: (() -> Unit)? = null, nota: String = "", vai: () -> Unit) { val k = LocalTinte.current
    Row(Modifier.fillMaxWidth().clickable(onClick = vai), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(18.dp, 11.dp, 12.dp, 8.dp)) { T(r.nome, peso = Medio, dim = 17.sp, righe = 1); val d = listOf(nota, r.dove).filter { it.isNotEmpty() }.joinToString(", "); if (d.isNotEmpty()) T(d, dim = 14.sp, col = k.tenue, righe = 1) }
        if (togli != null) Box(Modifier.size(50.dp).clickable(onClick = togli).semantics { contentDescription = "Elimina ${r.nome}" }, Alignment.Center) { Icona(Ic.X, Modifier.size(18.dp), col = k.tenue) }
    } }
@Composable private fun BoxScope.Vicini(m: Motore, u: Utile, chiudi: () -> Unit) { val k = LocalTinte.current; BackHandler(onBack = chiudi)
    var l by remember(u) { mutableStateOf<List<Luogo>?>(null) }; var err by remember(u) { mutableStateOf("") }
    LaunchedEffect(u) { try { l = m.vicini(u) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { err = e.message ?: "Ricerca non riuscita" } }
    Foglio { Testata(u.nome, chiudi = chiudi)
        val p = m.posizione
        when { err.isNotEmpty() -> T(err); l == null -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(24.dp), k.primo, 3.dp); T("Cerco intorno a te…", peso = Medio) }
            l!!.isEmpty() -> T(if (m.online) "Nessun risultato nei dintorni." else "Senza internet servono le mappe salvate di questa zona.")
            u.id == "benzinai" && m.raccolte.benzinai.isNotEmpty() && p != null -> ListaBenzinai(m, p) { chiudi(); m.vaiA(it) }
            u.id == "farmacie" && m.raccolte.farmacie.isNotEmpty() && p != null -> ListaFarmacie(m, p) { chiudi(); m.vaiA(it) }
            else -> Column { l!!.forEach { x -> Riga1(x, nota = listOf(if (p != null) NavEngine.shortDistance(Geo.dist(p.lat, p.lon, x.lat, x.lon)) else "", noto(m, x)).filter { it.isNotEmpty() }.joinToString(", ")) { chiudi(); m.vaiA(x) } } } }
    } }
/** Come si apre l'elenco dei benzinai: 0 consigliati, 2 dal più economico, quando lo chiede l'assistente. */
internal var ordineBenzinai = 0
/** Che cosa si sa di un luogo dalle abitudini, in poche parole. */
internal fun noto(m: Motore, l: Luogo): String { val mie = m.abitudini.mieVisite(l); val p = m.abitudini.persone(l); return if (mie >= 3) "ci vai spesso" else if (p >= 3) "scelto da $p iscritti" else "" }
@Composable internal fun ListaBenzinai(m: Motore, p: Posizione, vai: (Luogo) -> Unit) { val k = LocalTinte.current; val o = m.memoria; val q = o.carburante; var ordine by remember { mutableIntStateOf(ordineBenzinai) }
    Scelte(CARBURANTI.mapIndexed { i, t -> i to t }, q) { o.carburante = it }; Scelte(listOf(0 to "Consigliati", 1 to "Vicini", 2 to "Economici"), ordine) { ordine = it }
    // un prezzo troppo sotto la media è quasi sempre un errore di chi l'ha scritto: fra i consigliati non entra
    // il consigliato è quello che fa spendere meno per un pieno, contando la strada per arrivarci; chi è scelto dagli iscritti ha un piccolo vantaggio
    fun spesa(b: Benzinaio): Double { val km = Geo.dist(p.lat, p.lon, b.lat, b.lon) * 1.3 / 1000; return b.prezzi[q] * (35 + km * 2 * 0.07) + km * 0.25 - 0.3 * minOf(m.abitudini.persone(b.luogo()), 8) - 0.5 * minOf(maxOf(m.abitudini.mieVisite(b.luogo()) - 1, 0), 3) }
    val l = remember(q, ordine, m.raccolte.versione) { m.raccolte.benzinaiVicini(p.lat, p.lon, if (ordine == 1) 25_000.0 else 10_000.0, 400).filter { it.prezzi[q] > 0 && (ordine != 0 || !it.autostrada) }.let { x -> when (ordine) { 0 -> { val m = x.map { it.prezzi[q] }.sorted().getOrElse(x.size / 2) { 0.0 }; x.filter { it.prezzi[q] > m * 0.88 }.sortedBy(::spesa) }; 2 -> x.sortedBy { it.prezzi[q] }; else -> x } }.take(20) }
    if (l.isEmpty()) T("Nessun distributore qui vicino ha comunicato il prezzo del ${CARBURANTI[q].lowercase()}.")
    Column { l.forEach { b -> Row(Modifier.fillMaxWidth().clickable { vai(b.luogo()) }.padding(vertical = 9.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { T(b.nome, peso = Medio, dim = 17.sp, righe = 1); T(listOf(NavEngine.shortDistance(Geo.dist(p.lat, p.lon, b.lat, b.lon)), if (b.autostrada) "in autostrada" else "", noto(m, b.luogo()), (0..3).filter { it != q }.map(b::scritta).filter { it.isNotEmpty() }.joinToString(", ")).filter { it.isNotEmpty() }.joinToString(", "), dim = 14.sp, col = k.tenue, righe = 2) }
        Column(horizontalAlignment = Alignment.End) { T(euro(b.prezzi[q]), peso = Forte, dim = 21.sp); T(if (b.servito shr q and 1 == 1) "servito" else "del ${b.data}", dim = 13.sp, col = k.tenue) } } } }
    T((if (ordine == 0) "In alto chi fa spendere meno per un pieno, contando la strada per arrivarci. " else "") + "Prezzi comunicati dai gestori al Ministero delle Imprese, self service dove c'è. Di solito sono quelli di ieri mattina.", dim = 13.sp, col = k.tenue)
}
@Composable internal fun ListaFarmacie(m: Motore, p: Posizione, vai: (Luogo) -> Unit) { val k = LocalTinte.current; val ctx = LocalContext.current; val c = remember { java.util.Calendar.getInstance(Farmacia.ROMA) }; val sera = Aperture.fuoriOrario(c); var solo by rememberSaveable { mutableStateOf(sera) }
    Scelte(listOf(true to "Aperte adesso", false to "Tutte"), solo) { solo = it }
    val l = remember(solo, m.raccolte.versione) { if (solo) m.raccolte.farmacieVicine(p.lat, p.lon, 40_000.0, 4000).filter { it.stato(c) == Aperture.APERTO }.take(20) else m.raccolte.farmacieVicine(p.lat, p.lon, 15_000.0, 20) }
    if (l.isEmpty()) T("Qui vicino nessuna farmacia ha indicato orari che la danno aperta adesso.")
    Column { l.forEach { f -> val s = f.stato(c); Row(Modifier.fillMaxWidth().clickable { vai(f.luogo()) }.padding(vertical = 9.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { T(f.nome, peso = Medio, dim = 17.sp, righe = 1); T(f.detto(c), dim = 15.sp, peso = Medio, col = if (s == Aperture.APERTO) k.ok else k.tenue); T(listOf(NavEngine.shortDistance(Geo.dist(p.lat, p.lon, f.lat, f.lon)), f.via).filter { it.isNotEmpty() }.joinToString(", "), dim = 14.sp, col = k.tenue, righe = 1) }
        if (f.telefono.isNotEmpty()) Gettone("Chiama", false) { chiama(ctx, f.telefono) } } } }
    AvvisoFarmacie(m, p)
}
/** Gli orari non sono turni ufficiali: va detto, soprattutto di notte. */
@Composable private fun AvvisoFarmacie(m: Motore, p: Posizione) { val k = LocalTinte.current; val ctx = LocalContext.current
    T("Orari da OpenStreetMap, scritti da volontari: possono essere sbagliati o vecchi. Prima di andarci di notte telefona, oppure controlla i turni.", dim = 13.sp, col = k.tenue)
    Gettone("Controlla i turni di oggi", false) { val q = m.diario.nomeComune(p.lat, p.lon); try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode("farmacie di turno oggi $q")))) } catch (e: Exception) { m.avviso = "Non trovo un browser" } } }
internal fun chiama(ctx: android.content.Context, t: String) { try { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + t.replace(" ", "")))) } catch (e: Exception) { /* tablet senza telefono */ } }
/** Quello che si sa della destinazione: prezzi del distributore oppure orari della farmacia. */
@Composable internal fun Dettagli(m: Motore, l: Luogo) { val k = LocalTinte.current; val ctx = LocalContext.current
    val b = remember(l, m.raccolte.versione) { if (l.tipo == "benzinaio") m.raccolte.benzinaioIn(l.lat, l.lon) else null }; val f = remember(l, m.raccolte.versione) { if (l.tipo == "farmacia") m.raccolte.farmaciaIn(l.lat, l.lon) else null }
    if (b != null) Column { Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(18.dp)) { (0..3).filter { b.prezzi[it] > 0 }.forEach { i -> Column { T(CARBURANTI[i] + if (b.servito shr i and 1 == 1) " servito" else "", dim = 13.sp, col = k.tenue); T(euro(b.prezzi[i]), dim = 19.sp, peso = Forte) } } }; T("Prezzi comunicati al Ministero il ${b.data}", dim = 13.sp, col = k.tenue) }
    if (f != null) { val aperta = f.stato() == Aperture.APERTO; Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Column(Modifier.weight(1f)) { T(f.detto(), dim = 18.sp, peso = Forte, col = if (aperta) k.ok else k.testo); T(if (f.turno) "Turno pubblicato dal Comune" else "Orario da OpenStreetMap: di notte telefona prima di andare", dim = 13.sp, col = k.tenue) }; if (f.telefono.isNotEmpty()) Gettone("Chiama", false) { chiama(ctx, f.telefono) } } }
    if (b == null && f == null) PerTutti(m, l)
}
/** Nella scheda di un posto: aggiungerlo all'archivio comune, oppure toglierlo o segnalarlo se c'è già. */
@Composable private fun PerTutti(m: Motore, l: Luogo) { val k = LocalTinte.current; val v = m.iscritti.versione; var apri by remember(l) { mutableStateOf("") }; var sicuro by remember(l) { mutableStateOf(false) }
    val x = remember(l, v) { m.iscritti.tutti.firstOrNull { "iscritto:${it.id}" == l.tipo } ?: m.iscritti.tutti.firstOrNull { Geo.dist(it.lat, it.lon, l.lat, l.lon) < 60 && Attivita.somiglia(l.nome, it.nome) } }
    LaunchedEffect(x?.id) { if (x != null && m.amici.iscritto && m.iscritti.miei == null) withContext(Dispatchers.IO) { try { m.iscritti.leggiMiei() } catch (e: Exception) { /* resta la segnalazione */ } } }
    @Composable fun Link(t: String, fai: () -> Unit) = T(t, Modifier.clickable(onClick = fai).padding(vertical = 8.dp), 16.sp, Medio, k.primo)
    if (x != null) { val mio = m.iscritti.miei?.any { it.id == x.id } == true; Column { T(x.cosa + (if (x.dove.isEmpty()) "" else ", " + x.dove) + ". " + if (mio) "Aggiunto da te." else "Aggiunto da un iscritto.", dim = 14.sp, col = k.tenue)
        if (mio) Link(if (sicuro) "Conferma: togli per tutti" else "Togli dall'archivio") { if (!sicuro) sicuro = true else m.condividi("Tolto: non lo vede più nessuno", { m.iscritti.togli(x.id) }) { m.chiudiItinerari() } } else Link("Segnala un errore") { apri = "segnala" } } }
    else if (l.tipo != "casa" && l.tipo != "lavoro" && !l.tipo.startsWith(Attivita.INDICATIVO)) Link("Aggiungi per tutti gli iscritti") { apri = "aggiungi" }
    if (apri == "aggiungi") Aggiungi(m, l) { apri = "" }
    if (apri == "segnala" && x != null) Riquadro("Che cosa non va?", { apri = "" }) { T("${x.nome}. Se lo segnalano in due sparisce dalla mappa.", dim = 15.sp, col = k.tenue); if (!m.amici.iscritto) ServeAccesso() else MOTIVI_LUOGO.forEach { (id, t) -> Bottone(t, Modifier.fillMaxWidth(), false) { m.condividi("Grazie, segnalazione inviata", { m.iscritti.segnala(x.id, id); m.iscritti.porta(x.lat, x.lon, x.lat, x.lon, true) }) { apri = "" } } } }
}
@Composable private fun ServeAccesso() = T("Per farlo serve l'accesso con Google, dal menu: così ognuno può togliere quello che ha aggiunto.", col = LocalTinte.current.terra)
@Composable internal fun Riquadro(titolo: String, chiudi: () -> Unit, dentro: @Composable ColumnScope.() -> Unit) { val k = LocalTinte.current; androidx.compose.ui.window.Dialog(chiudi) { CompositionLocalProvider(LocalContentColor provides k.testo) { Column(Modifier.clip(RoundedCornerShape(18.dp)).background(k.su).verticalScroll(rememberScrollState()).padding(18.dp), Arrangement.spacedBy(12.dp)) { Testata(titolo, chiudi = chiudi); dentro() } } } }
@OptIn(ExperimentalLayoutApi::class) @Composable private fun Aggiungi(m: Motore, l: Luogo, chiudi: () -> Unit) { val k = LocalTinte.current; val punto = l.nome == "Punto sulla mappa" || l.nome == "La mia posizione"; var nome by remember { mutableStateOf(if (punto) "" else l.nome.take(60)) }; var tipo by remember { mutableStateOf("") }
    Riquadro("Aggiungi per tutti", chiudi) { if (!m.amici.iscritto) { ServeAccesso(); return@Riquadro }
        T("Nome, categoria e posizione li vedono tutti, sulla mappa e nella ricerca. Il tuo nome no. Puoi toglierlo quando vuoi.", dim = 14.sp, col = k.tenue); T("Nome del luogo", peso = Medio)
        BasicTextField(nome, { nome = it.take(60) }, Modifier.fillMaxWidth().border(2.dp, k.tenue, RoundedCornerShape(12.dp)).padding(14.dp), textStyle = TextStyle(k.testo, 18.sp, Medio, fontFamily = Overpass), singleLine = true, cursorBrush = SolidColor(k.primo))
        T("Che cos'è", peso = Medio); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { TIPI_LUOGO.forEach { (id, t) -> Gettone(t, tipo == id) { tipo = id } } }
        Bottone(if (m.occupato) "Attendi…" else "Aggiungi per tutti", Modifier.fillMaxWidth()) { if (nome.trim().length < 2) m.avviso = "Scrivi il nome del luogo" else if (tipo.isEmpty()) m.avviso = "Scegli che cos'è" else { val dove = if (punto || l.dove.isEmpty()) m.diario.nomeComune(l.lat, l.lon) else l.dove.take(80); m.condividi("Aggiunto: ora lo vedono tutti", { m.iscritti.aggiungi(nome.trim(), tipo, dove, l.lat, l.lon) }) { chiudi() } } }
        T("Aggiungi solo posti aperti al pubblico: mai case private o nomi di persone.", dim = 14.sp, col = k.tenue) } }
/** Dal menu: i luoghi che ho aggiunto e come aggiungerne altri. */
@Composable private fun PaginaIscritti(m: Motore, accedi: () -> Unit, chiudi: () -> Unit) = Pagina("Luoghi degli iscritti", chiudi) { val k = LocalTinte.current; var nuovo by remember { mutableStateOf<Luogo?>(null) }; var togli by remember { mutableIntStateOf(0) }; var guasto by remember { mutableStateOf("") }
    T("Fontane, belvedere, officine, negozi: quello che aggiungi lo trovano tutti sulla mappa e nella ricerca, senza il tuo nome.")
    if (!m.amici.iscritto) { T("Per aggiungerli serve l'accesso con Google.", dim = 14.sp, col = k.tenue); Bottone("Vai all'accesso", Modifier.fillMaxWidth()) { accedi() }; return@Pagina }
    m.posizione?.let { p -> Bottone("Aggiungi il posto dove sei", Modifier.fillMaxWidth()) { nuovo = Luogo("La mia posizione", "", p.lat, p.lon) } }
    T("Per un altro posto cercalo, oppure tieni premuto sulla mappa, poi tocca “Aggiungi per tutti gli iscritti”.", dim = 14.sp, col = k.tenue)
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { try { m.iscritti.leggiMiei() } catch (e: Exception) { guasto = e.message ?: "Il sito non risponde" } } }
    T("Aggiunti da te", Modifier.padding(top = 8.dp), 19.sp, Forte); val l = m.iscritti.miei
    if (l == null) T(guasto.ifEmpty { "Carico i tuoi…" }, dim = 14.sp, col = k.tenue) else if (l.isEmpty()) T("Non ne hai ancora aggiunti.", dim = 14.sp, col = k.tenue)
    l?.forEach { x -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Column(Modifier.weight(1f)) { T(x.nome, peso = Medio, dim = 17.sp); T(if (x.visto) listOf(x.cosa, x.dove).filter { it.isNotEmpty() }.joinToString(", ") else "Nascosto: due persone hanno segnalato un errore", dim = 14.sp, col = k.tenue) }; Gettone(if (togli == x.id) "Conferma" else "Togli", togli == x.id) { if (togli == x.id) m.condividi("Tolto", { m.iscritti.togli(x.id) }) { togli = 0 } else togli = x.id } } }
    nuovo?.let { Aggiungi(m, it) { nuovo = null } }
}
private val ORDINE = listOf("benzinai", "farmacie", "bar", "pizzerie", "ristoranti", "commerciali", "parcheggi", "tabacchi", "negozi", "stazioni", "fermate", "ricarica")
/** Piccola da vedere, ma con attorno lo spazio per toccarla comodamente. */
@Composable internal fun Pillolina(t: String, fai: () -> Unit) { val k = LocalTinte.current; val f = RoundedCornerShape(17.dp); Box(Modifier.height(46.dp).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = fai), Alignment.Center) { Box(Modifier.shadow(3.dp, f).height(34.dp).background(k.su, f).padding(horizontal = 12.dp), Alignment.Center) { T(t, Modifier.padding(top = 2.dp), 14.sp, Medio, righe = 1) } } }
@Composable internal fun Pillola(t: String, fai: () -> Unit) { val k = LocalTinte.current; val f = RoundedCornerShape(24.dp); Box(Modifier.shadow(4.dp, f).height(48.dp).background(k.su, f).clip(f).clickable(onClick = fai).padding(horizontal = 18.dp), Alignment.Center) { T(t, Modifier.padding(top = 3.dp), peso = Medio) } }

@Composable internal fun largoFoglio() = (LocalConfiguration.current.screenWidthDp * 0.46f).coerceAtMost(348f).dp
/** Il pannello in basso; in orizzontale sta a sinistra a tutta altezza e [fondo] resta sempre visibile. */
@Composable internal fun BoxScope.Foglio(largo: Boolean = LocalConfiguration.current.screenWidthDp > 700, alto: (Int) -> Unit = {}, fondo: (@Composable () -> Unit)? = null, dentro: @Composable ColumnScope.() -> Unit) { val k = LocalTinte.current
    if (steso()) { val f = RoundedCornerShape(topEnd = 18.dp); Column(Modifier.align(Alignment.BottomStart).statusBarsPadding().shadow(14.dp, f).background(k.su, f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom)).width(largoFoglio()).onSizeChanged { alto(it.height) }) {
        Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()).padding(12.dp), Arrangement.spacedBy(9.dp), content = dentro); if (fondo != null) Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) { fondo() } } }
    else { val f = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp); Column(Modifier.align(Alignment.BottomStart).then(if (largo) Modifier.width(420.dp) else Modifier.fillMaxWidth()).onSizeChanged { alto(it.height) }.shadow(14.dp, f).background(k.su, f).heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.74).dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(12.dp), content = dentro) } }

@Composable internal fun Testata(t: String, accanto: @Composable () -> Unit = {}, chiudi: () -> Unit) { val k = LocalTinte.current; Row(verticalAlignment = Alignment.CenterVertically) { T(t, Modifier.weight(1f).padding(top = 3.dp, end = 10.dp), 22.sp, Forte, righe = 2); accanto(); Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(k.campo).clickable(onClick = chiudi).semantics { contentDescription = "Chiudi" }, Alignment.Center) { Icona(Ic.X, Modifier.size(22.dp)) } } }

/** Voce accesa o spenta, volume rispetto alla musica e tasti del lettore. */
@Composable internal fun Audio(m: Motore) { val k = LocalTinte.current; val o = m.memoria; val v = m.voci
    Scelte(listOf(true to "Voce accesa", false to "Voce spenta"), o.attiva("voce")) { o.imposta("voce", it); if (!it) v.zitto() }
    VolumeVoce(m)
    if (v.musicaVista) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) { Tondo("Brano precedente", fai = { v.brano(false) }) { Icona(Ic.PRIMA) }; Tondo(if (v.musicaAccesa) "Pausa" else "Play", fai = { v.musica() }) { Icona(if (v.musicaAccesa) Ic.PAUSA else Ic.SUONA) }; Tondo("Brano successivo", fai = { v.brano(true) }) { Icona(Ic.DOPO) } }
    else T("Se accendi Spotify o la radio, qui compaiono play, pausa e i tasti per cambiare brano.", dim = 14.sp, col = k.tenue)
}
@Composable private fun VolumeVoce(m: Motore) { val o = m.memoria; val f = o.forzaVoce
    T("Volume della voce: " + if (f in 95..105) "come la musica" else if (f < 100) "più bassa della musica" else "più forte della musica", peso = Medio, dim = 15.sp)
    Slider(f.toFloat(), { o.forzaVoce = (it / 5).toInt() * 5 }, Modifier.height(32.dp).semantics { contentDescription = "Volume della voce rispetto alla musica" }, valueRange = 20f..200f, onValueChangeFinished = { if (o.attiva("voce")) m.voci.prova() }) }
/** Sigla e nome della via in cui si è. */
@Composable internal fun ViaOra(m: Motore) = Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) { val (sigla, nome) = m.via; if (sigla.isNotEmpty()) Box(Modifier.background(if (autostrada(sigla)) Verde else c(0x0B4EA2), RoundedCornerShape(6.dp)).padding(8.dp, 4.dp, 8.dp, 1.dp)) { T(sigla, dim = 14.sp, peso = Forte, col = Color.White, righe = 1) }; if (nome.isNotEmpty()) T(nome, Modifier.padding(top = 3.dp), 17.sp, Forte, righe = 1) }
/** Il tasto per i comandi a voce: la prima volta chiede il permesso per il microfono. */
@Composable internal fun Microfono(m: Motore, mod: Modifier) { val ctx = LocalContext.current; val chiedi = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) m.assistente.parte() else m.assistente.senzaPermesso() }
    Box(mod.clip(CircleShape).clickable { if (ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) m.assistente.parte() else chiedi.launch(android.Manifest.permission.RECORD_AUDIO) }.semantics { contentDescription = "Comandi a voce" }, Alignment.Center) { Icona(Ic.MICROFONO) } }
@Composable private fun BoxScope.Guida(m: Motore, apri: (String) -> Unit) {
    val k = LocalTinte.current; val ctx = LocalContext.current; val s = m.stato; var esci by remember { mutableStateOf(false) }; var segnala by remember { mutableStateOf(false) }; var chiusa by remember { mutableStateOf(false) }; var mezzo by remember { mutableStateOf(false) }; var audio by remember { mutableStateOf(m.apriAudio) }; LaunchedEffect(Unit) { while (true) { m.voci.guardaMusica(); delay(1500) } }; DisposableEffect(audio) { m.elenco = audio; onDispose { m.elenco = false } }; BackHandler { if (audio) audio = false else if (chiusa) chiusa = false else if (segnala) segnala = false else if (mezzo) mezzo = false else esci = !esci }
    LaunchedEffect(m.chiediChiusa) { if (!m.auto && m.chiediChiusa) { m.chiediChiusa = false; chiusa = true; segnala = false; mezzo = false } }
    val n = s?.next; val steso = steso(); val col = colonna(); val basso = m.memoria.stile == "plastico" && LocalConfiguration.current.screenWidthDp <= 700 && !steso
    val fondo = if (k.bordo == Color.Transparent) k.cartello else if (s?.unpaved == true) Bruno else if (n != null && autostrada(n.ref)) Verde else k.cartello
    if (n != null) Column(Modifier.align(if (basso) Alignment.BottomStart else Alignment.TopStart).then(if (basso) Modifier.padding(bottom = with(androidx.compose.ui.platform.LocalDensity.current) { m.pannello.toDp() } + 6.dp) else Modifier.safeDrawingPadding()).padding(if (steso) 8.dp else 12.dp).widthIn(max = if (steso) col else 420.dp)) {
        CompositionLocalProvider(LocalContentColor provides k.suCartello) {
            Row(Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(14.dp)).background(fondo, RoundedCornerShape(14.dp)).then(if (steso) Modifier.padding(3.dp).border(2.dp, k.bordo, RoundedCornerShape(11.dp)).padding(10.dp, 6.dp, 10.dp, 3.dp) else Modifier.padding(5.dp).border(2.5.dp, k.bordo, RoundedCornerShape(10.dp)).padding(14.dp, 11.dp, 14.dp, 8.dp)), Arrangement.spacedBy(if (steso) 10.dp else 14.dp), Alignment.CenterVertically) {
                Icona(FRECCE[n.type] ?: DRITTO, Modifier.size(if (steso) 34.dp else 52.dp), 52f, 5.2f, if (k.scura && m.stile.contains("notte")) k.primo else k.suCartello)
                Column { T(NavEngine.shortDistance(s.toNext), dim = if (steso) 23.sp else 34.sp, peso = Forte); T(n.streetLabel().ifEmpty { if (n.exit > 0) "Rotatoria, uscita ${n.exit}" else n.phrase() }.let { if (n.type == Maneuver.Type.ARRIVO) m.meta?.nome ?: it else if (n.exit > 0 && n.streetLabel().isNotEmpty()) "$it, uscita ${n.exit}" else it }, dim = if (steso) 15.sp else 20.sp, peso = Medio, righe = 2) }
            }
        }
        val a = s.after; if (a != null && a.at - n.at < 400 && s.toNext < 600 && !basso) Row(Modifier.padding(start = 12.dp).background(k.su, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)).padding(12.dp, 7.dp, 12.dp, 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Icona(FRECCE[a.type] ?: DRITTO, Modifier.size(20.dp), 52f, 6f); T("poi " + (if (a.type == Maneuver.Type.ARRIVO) "arrivo" else a.streetLabel().ifEmpty { a.phrase().lowercase() }), dim = 15.sp, peso = Medio, righe = 1) }
        if (m.calcola) Row(Modifier.padding(top = 8.dp).background(k.su, RoundedCornerShape(10.dp)).padding(12.dp, 9.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), k.primo, 2.5.dp); T("Ricalcolo il percorso…", peso = Medio, dim = 15.sp) }
        if (m.stimata) Row(Modifier.padding(top = 8.dp).background(k.su, RoundedCornerShape(10.dp)).padding(12.dp, 9.dp, 12.dp, 7.dp)) { T("Senza GPS: posizione stimata", peso = Medio, dim = 15.sp) }
        // fra la curva e l'autovelox si mostra quello che arriva prima
        val curva = m.pericoli.segno?.takeIf { x -> m.allerta.let { a -> a == null || x.tra <= a.tra } }; if (curva != null) AvvisoCurva(curva, steso)
        m.allerta?.takeIf { curva == null }?.let { a -> val f = RoundedCornerShape(12.dp); Row(Modifier.padding(top = 8.dp).shadow(6.dp, f).background(c(0xC8171E), f).border(2.5.dp, Color.White, f).then(if (steso) Modifier.padding(9.dp, 6.dp, 11.dp, 4.dp) else Modifier.padding(12.dp, 9.dp, 16.dp, 7.dp)), Arrangement.spacedBy(if (steso) 8.dp else 11.dp), Alignment.CenterVertically) {
            Icona(if (a.mobile) CAVALLETTO else CAMERA, Modifier.size(if (steso) 24.dp else 30.dp), 30f, 2.4f, Color.White); Column { T(if (a.mobile) "Autovelox mobile segnalato" else "Autovelox", peso = Forte, dim = if (steso) 15.sp else 17.sp, col = Color.White); T("tra " + NavEngine.shortDistance(a.tra.toDouble()) + if (a.limite > 0) ", limite ${a.limite}" else "", peso = Medio, dim = if (steso) 13.sp else 15.sp, col = Color.White) } } }
        m.area?.let { a -> Row(Modifier.padding(top = 8.dp).background(Verde, RoundedCornerShape(8.dp)).padding(10.dp, 6.dp, 12.dp, 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Icona(POMPA, Modifier.size(18.dp), 26f, 2.6f, Color.White); Column { T(a.nome.let { n -> if (n.startsWith("Area", true)) n else "Area di servizio $n" } + ", " + NavEngine.shortDistance(a.tra.toDouble()), peso = Medio, dim = 14.sp, col = Color.White, righe = 1); if (a.prezzo.isNotEmpty()) T(a.prezzo, dim = 13.sp, col = Color.White) } } }
    }
    if (steso) Row(Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(8.dp), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
        if (m.tutti && !m.prova) Tondo("Cambia mezzo", lato = 44, fai = { m.tutti = false; mezzo = !mezzo; segnala = false; audio = false }) { Icona(MEZZI.first { it.first == m.modo }.third) }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (m.voci.musicaVista) Tondo(if (m.voci.musicaAccesa) "Metti in pausa la musica" else "Fai ripartire la musica", lato = 44, fai = { m.voci.musica() }) { Icona(if (m.voci.musicaAccesa) Ic.PAUSA else Ic.SUONA) }
            Tondo("Comandi a voce", lato = 44, fai = {}) { Microfono(m, Modifier.matchParentSize()) }
            if (!m.prova && m.modo != "piedi") Tondo("Segnala", lato = 44, fai = { segnala = !segnala; chiusa = false; mezzo = false; audio = false }) { Icona(Ic.SEGNALA, Modifier.size(25.dp), 26f, 2.4f, c(0xC8171E)) }
        }
    } else Column(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = with(androidx.compose.ui.platform.LocalDensity.current) { m.pannello.toDp() } + if (basso) 118.dp else 10.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        if (m.voci.musicaVista) { Tondo(if (m.voci.musicaAccesa) "Metti in pausa la musica" else "Fai ripartire la musica", fai = { m.voci.musica() }) { Icona(if (m.voci.musicaAccesa) Ic.PAUSA else Ic.SUONA) }; Spacer(Modifier.height(6.dp)) }
        Tondo("Comandi a voce", fai = {}) { Microfono(m, Modifier.matchParentSize()) }; Spacer(Modifier.height(6.dp))
        if (!m.prova) { Tondo("Cambia mezzo", fai = { mezzo = !mezzo; segnala = false }) { Icona(MEZZI.first { it.first == m.modo }.third) }; Spacer(Modifier.height(6.dp)) }
        if (m.modo == "piedi") return@Column
        if (!m.prova) { Tondo("Segnala", fai = { segnala = !segnala; chiusa = false; mezzo = false }) { Icona(Ic.SEGNALA, Modifier.size(28.dp), 26f, 2.4f, c(0xC8171E)) }; Spacer(Modifier.height(6.dp)) }
    }
    val f = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val ancora = m.ancora
    val domande: @Composable ColumnScope.() -> Unit = {
        m.proposta?.let { p -> T(p.titolo, peso = Forte, dim = 17.sp); T(p.testo, dim = 15.sp); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Cambia strada", Modifier.weight(1f)) { m.rispondi(true) }; Bottone("Resta qui", pieno = false) { m.rispondi(false) } } }
        m.domanda?.let { ChiediDomanda(m, it) }; m.punti.scelto?.let { PuntoInViaggio(m, it) }
        if (audio) { Row(verticalAlignment = Alignment.CenterVertically) { T("Voce e musica", Modifier.weight(1f), 17.sp, Medio); Box(Modifier.size(40.dp).clip(CircleShape).clickable { audio = false }.semantics { contentDescription = "Chiudi" }, Alignment.Center) { Icona(Ic.X, Modifier.size(18.dp)) } }; Audio(m) }
        else if (mezzo) { T("Come prosegui?", peso = Medio, dim = 17.sp); Scelte(MEZZI.map { it.first to it.second }, m.modo) { mezzo = false; m.cambiaMezzo(it) }; val n = m.parco.nomeBreve(); if (n.isNotEmpty()) Gettone("$n: cambia veicolo", false) { mezzo = false; apri("veicoli") } }
        else if (chiusa) { T("Quale strada non si può fare?", peso = Medio, dim = 17.sp); val qui = m.stradaDa(false); val poi = m.stradaDa(true)
            Bottone(if (qui.isEmpty()) "Quella davanti a me" else "Davanti a me: $qui", Modifier.fillMaxWidth()) { chiusa = false; m.nonSiPassa(false) }
            if (m.svoltaVicina) Bottone(if (poi.isEmpty()) "Quella dopo la svolta" else "Dopo la svolta: $poi", Modifier.fillMaxWidth()) { chiusa = false; m.nonSiPassa(true) }
            Bottone("Annulla", Modifier.fillMaxWidth(), false) { chiusa = false } }
        else if (segnala) { T("Che cosa vuoi segnalare?", peso = Medio, dim = 17.sp); if (steso) { Bottone("Autovelox mobile", Modifier.fillMaxWidth()) { segnala = false; m.segnala() }; Bottone("Qui non si passa", Modifier.fillMaxWidth()) { segnala = false; chiusa = true } }
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Autovelox mobile", Modifier.weight(1f)) { segnala = false; m.segnala() }; Bottone("Qui non si passa", Modifier.weight(1f)) { segnala = false; chiusa = true } }; Bottone("Annulla", Modifier.fillMaxWidth(), false) { segnala = false } }
        else if (ancora != null) { T("L'autovelox mobile c'è ancora?", peso = Medio, dim = 17.sp); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Sì", Modifier.weight(1f)) { m.conferma(ancora, true) }; Bottone("Non c'è più", Modifier.weight(1f), false) { m.conferma(ancora, false) } } }
        if (esci) { T("Fermare il percorso?", peso = Medio, dim = 17.sp); if (m.finale != null) Bottone("Salta la sosta", Modifier.fillMaxWidth(), false) { esci = false; m.togliSosta() }; Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Ferma", Modifier.weight(1f)) { m.termina() }; Bottone("Continua", pieno = false) { esci = false } } }
        if (steso && m.prova && !esci) Scelte(listOf(1 to "Reale", 5 to "5 volte", 20 to "20 volte"), m.rapidita) { m.rapidita = it }
    }
    val quadrante: @Composable ColumnScope.() -> Unit = { val z = if (steso) 0.7f else 1f // in orizzontale le stesse cose, più piccole
        if (m.via != "" to "") { Box(Modifier.fillMaxWidth(), Alignment.Center) { ViaOra(m) }; Box(Modifier.fillMaxWidth().height(1.dp).background(k.campo)) }
        if (m.prova && !steso) Scelte(listOf(1 to "Velocità reale", 5 to "5 volte", 20 to "20 volte"), m.rapidita) { m.rapidita = it }
        val lim = if (m.modo == "piedi") 0 else s?.limit ?: 0; val kmh = (m.velocita * 3.6).toInt(); val troppo = lim > 0 && kmh > lim + 5
        val spesi = m.parco.spesi; val stretto = !steso && spesi != null && LocalConfiguration.current.screenWidthDp < 430; val mini = !steso && spesi != null && LocalConfiguration.current.screenWidthDp < 390
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(Modifier.widthIn(min = if (steso) 50.dp else if (mini) 0.dp else 118.dp).semantics { contentDescription = "Velocità $kmh chilometri orari" }, Arrangement.spacedBy(if (stretto) 5.dp else 8.dp), Alignment.CenterVertically) {
                Column(Modifier.widthIn(min = if (steso) 46.dp else if (mini) 56.dp else 64.dp).background(if (troppo) c(0xC8171E) else Color.Transparent, RoundedCornerShape(12.dp)).padding(if (steso) 3.dp else 6.dp, if (steso) 2.dp else 5.dp, if (steso) 3.dp else 6.dp, if (steso) 0.dp else 2.dp), horizontalAlignment = Alignment.CenterHorizontally) { T("$kmh", dim = (if (mini) 36.sp else 42.sp) * z, peso = Forte, col = if (troppo) Color.White else k.testo, righe = 1); T("km/h", dim = if (steso) 12.sp else 13.sp, peso = Medio, col = if (troppo) Color.White else k.tenue) }
                if (lim > 0) Box(Modifier.size(46.dp * z + if (steso) 4.dp else 0.dp).background(Color.White, CircleShape).border(if (steso) 5.dp else 6.dp, c(0xC8171E), CircleShape), Alignment.Center) { T("$lim", Modifier.padding(top = if (steso) 2.dp else 3.dp), if (lim > 99) 15.sp * (z + 0.1f) else 19.sp * z, Forte, c(0x14202B)) }
            }
            Column(Modifier.clip(RoundedCornerShape(12.dp)).then(if (m.modo != "piedi") Modifier.clickable(onClickLabel = "Altri itinerari") { m.inViaggio() } else Modifier), horizontalAlignment = Alignment.CenterHorizontally) { if (!steso || m.finale != null) T(if (m.finale != null) "Alla sosta" else "Arrivo", dim = 13.sp, peso = Medio, col = k.tenue, righe = 1); T(DateFormat.getTimeFormat(ctx).format(Date(System.currentTimeMillis() + ((s?.remainingSeconds ?: 0.0) * 1000).toLong())), dim = (if (stretto) 28.sp else 32.sp) * z, peso = Forte, righe = 1); T("tra " + NavEngine.shortTime(s?.remainingSeconds ?: 0.0), dim = 13.sp, peso = Medio, col = k.tenue, righe = 1) }
            if (spesi != null) { val che = if (m.parco.elettrica) "Corrente" else "Carburante"; Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Consumi del viaggio") { apri("consumi") }.semantics { contentDescription = "$che speso finora ${Parco.soldi(spesi)}" }, horizontalAlignment = Alignment.CenterHorizontally) {
                if (!steso) T(che, dim = if (mini) 12.sp else 13.sp, peso = Medio, col = k.tenue, righe = 1); T(if (spesi < 99.995) Parco.soldi(spesi) else "${Math.round(spesi)} €", dim = if (steso) 16.sp else if (mini) 18.sp else 22.sp, peso = Forte, righe = 1); T(if (steso) che.lowercase() else "finora", dim = if (steso) 11.sp else if (mini) 12.sp else 13.sp, peso = Medio, col = k.tenue, righe = 1) } }
            val voce = m.memoria.attiva("voce"); Box(Modifier.size(if (steso) 40.dp else 52.dp).border(2.dp, k.tenue, RoundedCornerShape(12.dp)).clickable { audio = !audio; if (steso) { segnala = false; chiusa = false; mezzo = false } }.semantics { contentDescription = "Voce e musica" }, Alignment.Center) { Icona(if (voce) Ic.VOCE else Ic.MUTO) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(k.campo))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(if (steso) 2.dp else 6.dp), Alignment.CenterVertically) {
            @Composable fun Dato(t: String, nota: String) = Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { T(t, dim = if (steso) 14.sp else 21.sp, peso = Forte, righe = 1); T(nota, dim = if (steso) 11.5.sp else 13.sp, peso = Medio, col = k.tenue, righe = 1) }
            Dato(chilometri(s?.remainingMeters ?: 0.0), "rimanenti"); Dato(chilometri(m.fatti + (s?.remainingMeters ?: 0.0)), "totali"); Dato(if (m.media < 0) "–" else "${m.media}", if (steso) "media" else "media km/h")
            Box(Modifier.height(if (steso) 36.dp else 46.dp).background(c(0xC8171E), RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).clickable { esci = true }.padding(horizontal = if (steso) 11.dp else 18.dp), Alignment.Center) { T("Ferma", Modifier.padding(top = 2.dp), if (steso) 15.sp else 17.sp, Forte, Color.White) }
        }
    }
    if (steso) { val r = RoundedCornerShape(16.dp); val chiede = m.proposta != null || m.domanda != null || m.punti.scelto != null || audio || mezzo || chiusa || segnala || ancora != null || esci || m.prova
        Column(Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(8.dp).width(col).onSizeChanged { m.pannello = it.height }.shadow(10.dp, r).background(k.su, r).padding(10.dp, 7.dp), Arrangement.spacedBy(5.dp), content = quadrante)
        if (chiede) Column(Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(start = col + 18.dp, top = 8.dp, bottom = 8.dp, end = 60.dp).widthIn(max = 330.dp).shadow(10.dp, r).background(k.su, r).verticalScroll(rememberScrollState()).padding(12.dp), Arrangement.spacedBy(9.dp), content = domande)
        LaunchedEffect(audio, segnala, chiusa, mezzo, esci) { if (audio || segnala || chiusa || mezzo || esci) m.tutti = false }
    } else Column(Modifier.align(Alignment.BottomStart).widthIn(max = 460.dp).fillMaxWidth().onSizeChanged { m.pannello = it.height }.shadow(12.dp, f).background(k.su, f).navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(12.dp)) { domande(); if (!esci) quadrante() }
}
/** Chilometri con un decimale, metri sotto il chilometro. */
internal fun chilometri(m: Double) = if (m < 1000) "${Math.round(m / 10) * 10} m" else String.format(java.util.Locale.ITALY, if (m < 100_000) "%.1f km" else "%.0f km", m / 1000)

@Composable internal fun Pagina(titolo: String, chiudi: () -> Unit, dentro: @Composable ColumnScope.() -> Unit) { val k = LocalTinte.current; BackHandler(onBack = chiudi)
    Box(Modifier.fillMaxSize().background(k.su).clickable(enabled = false) {}, Alignment.TopCenter) { Column(Modifier.widthIn(max = 620.dp).fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(18.dp), Arrangement.spacedBy(12.dp)) { Testata(titolo, chiudi = chiudi); dentro() } } }
@Composable internal fun Riga(t: String, nota: String, on: Boolean, fai: (Boolean) -> Unit) { val k = LocalTinte.current
    Row(Modifier.fillMaxWidth().clickable { fai(!on) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f).padding(end = 12.dp)) { T(t, peso = Medio, dim = 17.sp); T(nota, dim = 14.sp, col = k.tenue) }; Switch(on, fai, colors = SwitchDefaults.colors(checkedTrackColor = k.ok, checkedThumbColor = Color.White, uncheckedTrackColor = k.campo)) } }

@Composable private fun Opzioni(m: Motore, zone: () -> Unit, chiudi: () -> Unit) = Pagina(if (m.meta == null) "Impostazioni" else "Come vuoi viaggiare", chiudi) {
    val o = m.memoria; val k = LocalTinte.current
    // dal menu si aprono per l'app, da un percorso per scegliere le strade
    if (m.meta == null) { SezioneAggiornamenti(m); T("Come vuoi viaggiare", Modifier.padding(top = 8.dp), 19.sp, Forte) }
    T("Strade sterrate", peso = Medio); Scelte(listOf(0 to "Evita", 1 to "Consenti", 2 to "Preferisci"), o.sterrate, k.terra) { o.sterrate = it }
    for ((id, t, n) in listOf(Triple("caselli", "Evita caselli", "Solo strade senza pedaggio"), Triple("autostrade", "Evita autostrade", "Statali e provinciali"), Triple("ztl", "Evita ZTL", "Per le zone salvate offline, dove OpenStreetMap le riporta"), Triple("panoramiche", "Strade panoramiche", "Passi, colline e curve"), Triple("traghetti", "Evita traghetti", "Resta sulla terraferma"), Triple("limiti", "Avvisa se supero il limite", "Voce e tachimetro rosso"), Triple("velox", "Autovelox", "Fissi e mobili segnalati: avviso rosso e a voce"), Triple("suono-velox", "Suono degli autovelox", "Due note prima dell'avviso a voce"), Triple("meteo", "Neve e ghiaccio", "Avviso prima di partire, quando sei online"), Triple("offline", "Usa solo le mappe salvate", "Non consuma dati, ma senza traffico"))) Riga(t, n, o.attiva(id)) { o.imposta(id, it) }
    T("Per te conta di più", Modifier.padding(top = 4.dp), peso = Medio); ContaDiPiu(m)
    T("Curve e discese", Modifier.padding(top = 4.dp), peso = Medio); Scelte(listOf("normale" to "Normale", "tornanti" to "Solo tornanti", "spenti" to "Spenti"), o.curve) { o.curve = it; m.pericoli.finito() }
    T(when (o.curve) { "tornanti" -> "Ti avviso solo prima dei tornanti, se vai troppo forte."; "spenti" -> "Nessun avviso, e niente giallo sulla strada."; else -> "Ti avviso a voce solo se vai troppo forte per la curva che arriva, e una volta sola se le curve sono tante. Le discese ripide te le dico sempre." } + if (o.curve == "spenti") "" else " È una stima dalla forma della strada e dal terreno: guarda sempre i cartelli veri.", dim = 14.sp, col = k.tenue)
    val ctx = LocalContext.current; Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Gettone("Ascolta il suono", false) { Suoni.autovelox() }; Gettone("Controlli della Polizia", false) { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.poliziadistato.it/articolo/autovelox-e-tutor-dove-sono"))) } catch (e: Exception) { m.avviso = "Non trovo un browser" } } }
    T("Il tuo carburante", Modifier.padding(top = 6.dp), peso = Medio); Scelte(CARBURANTI.mapIndexed { i, t -> i to t }, o.carburante) { o.carburante = it }
    T("Posizione", Modifier.padding(top = 8.dp), 19.sp, Forte)
    Riga("Giroscopio e bussola", if (m.sensori.presenti) "Insieme al GPS: le curve si vedono subito, da fermi l'auto non si sposta e in galleria si va avanti" else "Questo telefono non li ha", m.sensoriAccesi) { if (m.sensori.presenti) m.usaSensori(it) }
    if (o.chiuse.isNotEmpty()) { T("Strade dove non si passa", Modifier.padding(top = 8.dp), 19.sp, Forte); T("Le hai segnate tu: auto e moto non ci passano più.", dim = 14.sp, col = k.tenue)
        o.chiuse.asReversed().forEach { (n, c) -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { T(n, peso = Medio, dim = 17.sp, righe = 1); T(m.diario.nomeComune(c[0], c[1]), dim = 14.sp, col = k.tenue, righe = 1) }; Gettone("Riapri", false) { m.riapri(c) } } } }
    T("Schermo e musica", Modifier.padding(top = 8.dp), 19.sp, Forte)
    T("Schermo acceso", peso = Medio); Scelte(listOf("guida" to "In guida", "sempre" to "Sempre", "mai" to "Mai"), o.schermo) { o.schermo = it }
    T(when (o.schermo) { "sempre" -> "Finché PartiOra è aperta lo schermo non si spegne. Consuma più batteria."; "mai" -> "Lo schermo si spegne come nelle altre app."; else -> "Resta acceso solo mentre ti guida." }, dim = 14.sp, col = k.tenue)
    Riga("Continua in sottofondo", "La guida va avanti con lo schermo spento o mentre usi un'altra app", o.attiva("sottofondo")) { o.imposta("sottofondo", it); m.sottofondo(it) }
    T("Musica mentre parla la guida", Modifier.padding(top = 4.dp), peso = Medio); Scelte(listOf("abbassa" to "Si abbassa", "uguale" to "Resta uguale", "pausa" to "In pausa"), o.musica) { o.musica = it }
    T("Vale per Spotify, radio e ogni altro lettore.", dim = 14.sp, col = k.tenue)
    VolumeVoce(m)
    T("Batteria", Modifier.padding(top = 8.dp), 19.sp, Forte)
    Scelte(listOf("auto" to "Automatico", "sempre" to "Risparmia", "mai" to "Normale"), o.batteria) { o.batteria = it }
    T("Il risparmio toglie i palazzi in 3D, rende la mappa meno fluida e abbassa lo schermo nei tratti lunghi senza svolte; un tocco lo riaccende. Guida, voce e avvisi restano uguali. In automatico parte sotto il 25% o con il risparmio energetico del telefono." + if (m.risparmia) " Adesso è attivo." else "", dim = 14.sp, col = k.tenue)
    T("Notifiche", Modifier.padding(top = 8.dp), 19.sp, Forte)
    if (BuildConfig.DA_SITO) Riga("Nuove versioni", "Quando c'è un aggiornamento da installare", o.attiva("avviso-versioni")) { o.imposta("avviso-versioni", it) }
    Riga("Richieste di amicizia", if (m.amici.iscritto) "Controllate ogni tre ore, per non consumare batteria" else "Serve l'accesso con Google", o.attiva("avviso-amici") && m.amici.iscritto) { if (m.amici.iscritto) o.imposta("avviso-amici", it) else m.avviso = "Prima accedi con Google" }
    T("Quello che l'app impara", Modifier.padding(top = 8.dp), 19.sp, Forte)
    T(m.abitudini.let { a -> (if (a.miei == 0) "Guidando in tutta Italia l'app impara a che velocità si va davvero, ora per ora, e corregge tempi e percorsi." else "Dai tuoi viaggi conosco ${a.miei} tratti di strada.") + if (a.comuni > 0) " Dagli altri iscritti ne arrivano ${a.comuni}." else "" }, dim = 14.sp, col = k.tenue)
    Riga("Insegna anche agli altri", if (m.amici.iscritto) "Velocità dei tratti e locali scelti, senza nome né percorso" else "Serve l'accesso con Google", o.attiva("impara") && m.amici.iscritto) { if (m.amici.iscritto) { o.imposta("impara", it); o.imposta("chiesto-impara2", true) } else m.avviso = "Prima accedi con Google" }
    if (m.abitudini.miei > 0) { var ora by remember { mutableStateOf(false) }; Gettone(if (ora) "Tocca di nuovo per cancellarle" else "Cancella le strade imparate", false) { if (ora) { m.abitudini.dimentica(); m.avviso = "Strade imparate cancellate" }; ora = !ora } }
    Bottone("Mappe offline", Modifier.fillMaxWidth(), false, zone)
    SezioneConto(m)
    SezioneTraffico(m)
    val senza = o.chiaveSito.isEmpty(); var mia by remember { mutableStateOf(o.chiave.isNotEmpty()) }
    if (!senza) { /* la chiave arriva dal sito: non serve altro */ } else if (!mia) Gettone("Ho una mia chiave TomTom", false) { mia = true } else { var ch by remember { mutableStateOf(o.chiave) }
        Box(Modifier.fillMaxWidth().height(50.dp).border(2.dp, k.tenue, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp), Alignment.CenterStart) { if (ch.isEmpty()) T("Incolla qui la chiave", col = k.tenue); BasicTextField(ch, { ch = it; o.chiave = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Chiave del traffico" }, singleLine = true, textStyle = TextStyle(k.testo, 16.sp, fontFamily = Overpass), cursorBrush = SolidColor(k.primo)) } }
    T("Dati: © collaboratori OpenStreetMap, OpenMapTiles, OpenFreeMap. Percorsi: BRouter e Valhalla (FOSSGIS). Traffico e ricerca: TomTom. Negozi e attività: Overture Maps, con dati di Meta, Microsoft, BrightQuery, AllThePlaces e altri; © 2024 Foursquare Labs. Satellite: Sentinel-2 cloudless © EOX oppure TomTom. Meteo: Open-Meteo. Prezzi dei carburanti: Ministero delle Imprese e del Made in Italy, licenza IODL 2.0. Autovelox fissi, farmacie e aree di servizio: OpenStreetMap. Versione ${BuildConfig.VERSION_NAME}.", Modifier.padding(top = 8.dp), 12.sp, col = k.tenue)
}

/** Interruttore, prova dal vivo e significato dei colori. */
@Composable private fun SezioneTraffico(m: Motore) { val k = LocalTinte.current; val o = m.memoria; var esito by remember { mutableStateOf<Pair<Boolean, String>?>(null) }; var giro by remember { mutableIntStateOf(0) }
    T("Traffico", Modifier.padding(top = 8.dp), 19.sp, Forte)
    Riga("Traffico in tempo reale", "Colori sulle strade, tempi veri e percorsi più rapidi durante la guida", o.attiva("traffico")) { o.imposta("traffico", it) }
    LaunchedEffect(o.traffico, giro) { esito = null; esito = m.provaTraffico() }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(k.campo).clickable { giro++ }.padding(14.dp, 12.dp, 14.dp, 9.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { val e = esito
        if (e == null) { CircularProgressIndicator(Modifier.size(18.dp), k.primo, 2.5.dp); T("Controllo il traffico…", peso = Medio, dim = 15.sp) } else T(e.second, peso = Medio, dim = 15.sp, col = if (e.first) k.ok else k.terra) }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { listOf(0x2BAE4BL to "Scorrevole", 0xF2A01DL to "Rallentato", 0xD9201AL to "Coda").forEach { (x, t) -> Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(22.dp, 6.dp).background(c(x), RoundedCornerShape(3.dp))); T(t, dim = 14.sp, col = k.tenue) } } }
}

/** Avvia l'accesso con Google; restituisce la funzione da collegare al pulsante. */
@Composable private fun accesso(m: Motore, accordo: Boolean = false, dopo: ((String?) -> Unit)? = null): () -> Unit { val att = LocalContext.current as android.app.Activity
    fun esito(e: String?) { if (dopo != null) dopo(e) else if (e != null) m.avviso = e else m.entrato(accordo) }
    val schermo = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { esito(m.conto.risposta(it.data)) }
    return { if (!m.occupato) m.conto.entra(att, { schermo.launch(androidx.activity.result.IntentSenderRequest.Builder(it.intentSender).build()) }, ::esito) }
}
@Composable private fun SezioneConto(m: Motore) { val k = LocalTinte.current; val o = m.memoria; val entra = accesso(m, true); val solo = accesso(m)
    LaunchedEffect(m.amici.iscritto) { m.provaFinita() }
    if (m.amici.diProva) { T(DI_PROVA, Modifier.padding(top = 8.dp), 19.sp, Forte); T("Amici, classifica e viaggi degli altri sono inventati. Preferiti, veicoli e spese restano su questo telefono: qui non si usa Google Drive.", dim = 14.sp, col = k.tenue); Bottone("Esci", Modifier.fillMaxWidth(), false) { m.chiediUscita() }; DatiMiei(m); LinkPrivacy(m); return }
    T("Account Google", Modifier.padding(top = 8.dp), 19.sp, Forte)
    if (o.conto.isEmpty()) { T("Facoltativo: ritrovi preferiti e destinazioni sugli altri dispositivi e puoi aggiungere amici.", dim = 14.sp, col = k.tenue); Facoltativo(m); Bottone(if (m.occupato) "Attendi…" else "Accedi con Google", Modifier.fillMaxWidth(), fai = entra); Condizioni("Accedendo $PATTO"); Gettone("Entra senza comparire agli altri", false) { o.imposta("chiesto-accordo", true); solo() }; AccessoProva(m); DatiMiei(m); LinkPrivacy(m) }
    else { T("Accesso eseguito come ${o.conto}. Preferiti, veicoli e spese stanno nel tuo Google Drive, in uno spazio che vede solo questa app.", dim = 14.sp, col = k.tenue)
        Riga("Viaggi e statistiche su Google Drive", if (o.attiva("copia-drive")) "Li ritrovi su ogni dispositivo dove entri con questo account e accendi questa scelta. Delle mappe offline si salva solo l'elenco." else "Ora restano solo su questo telefono", o.attiva("copia-drive")) { m.scegliCopia(it) }; if (!o.attiva("copia-drive") && o.attiva("chiesto-copia") && m.conto.attivo) Gettone("Cancella la copia da Drive", false) { if (!m.occupato) m.togliCopia() }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone(if (m.occupato) "Attendi…" else "Sincronizza ora", Modifier.weight(1f), false) { if (!m.occupato) { if (m.conto.attivo) m.sincronizza() else solo() } }; Bottone("Esci", pieno = false) { if (!m.occupato) m.chiediUscita() } }
        Riscontro(m); DatiMiei(m); LinkPrivacy(m)
        if (m.amici.iscritto) { var sicuro by remember { mutableStateOf(false) }; Gettone(if (sicuro) "Conferma: cancella utenza e amicizie" else "Cancella la mia utenza dal sito", sicuro) { if (sicuro) m.amicizia("cancella", "Utenza cancellata") else sicuro = true } } }
}
/** Un tasto che toglie qualcosa per sempre: vuole due tocchi. */
@Composable private fun Sicuro(t: String, ancora: String, fai: () -> Unit) { var si by remember { mutableStateOf(false) }; Gettone(if (si) ancora else t, si) { if (si) fai() else si = true } }
/** Uscendo si sceglie se togliere da qui i propri dati o lasciarli. Prima di toglierli si controlla che siano su Drive. */
@Composable private fun Uscita(m: Motore) { if (m.uscita.isEmpty()) return; val k = LocalTinte.current; val prova = m.amici.diProva; var salva by remember { mutableStateOf(false) }
    val rientra = accesso(m) { e -> if (e == null) m.togliEdEsci(salva) else m.uscitaFerma("nodrive", "Non riesco a controllare che i dati siano nel tuo Google Drive. $e") }
    val togli = { s: Boolean -> salva = s; if (m.conto.attivo) m.togliEdEsci(s) else rientra() }; val dove = m.uscita
    Riquadro(when (dove) { "soloqui" -> "Questi dati sono solo qui"; "nodrive" -> "Prima di togliere i dati"; else -> "Esci dall'account" }, { m.chiudiUscita() }) {
        if (dove == "controllo") { Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp), k.primo, 2.5.dp); T("Controllo su Google Drive…", peso = Medio) }; return@Riquadro }
        if (dove == "scelta") { T("Su questo telefono ci sono ${m.quanteCose()}.")
            Bottone("Esci e togli i dati da qui", Modifier.fillMaxWidth()) { if (prova) m.uscitaFerma("soloqui", "Questi dati non sono in un account: sono solo su questo telefono.") else togli(false) }
            T(if (prova) "Su questo telefono resta tutto vuoto." else "Prima controllo che siano nel tuo Google Drive. Da lì non cancello niente: li ritrovi quando rientri.", dim = 14.sp, col = k.tenue)
            Bottone("Esci e lascia i dati qui", Modifier.fillMaxWidth(), false) { m.esci() }; T("Chi usa questo telefono continua a vederli.", dim = 14.sp, col = k.tenue); return@Riquadro }
        T(m.uscitaPerche); T(if (dove == "nodrive") "Se li togli adesso, quello che non è su Drive si perde." else "Se li togli adesso non li ritrovi più.", dim = 14.sp, col = k.tenue)
        if (dove == "nodrive") Bottone("Riprova", Modifier.fillMaxWidth()) { rientra() } else if (!prova) Bottone("Salvali su Drive ed esci", Modifier.fillMaxWidth()) { togli(true) }
        ScaricaDati(m); Bottone("Esci e lascia i dati qui", Modifier.fillMaxWidth(), false) { m.esci() }; Sicuro("Togli lo stesso", "Tocca di nuovo: questi dati si perdono") { m.esci(true) } } }
/** Qui ci sono i dati di un altro account: non passano a chi entra adesso senza un sì. */
@Composable private fun AltroAccount(m: Motore) { if (m.altroAccount == null) return; val k = LocalTinte.current
    Riquadro("Dati di un altro account", { m.rispostaAltro(null) }) { T("Su questo telefono ci sono ${m.quanteCose()} di un altro account Google.")
        ScaricaDati(m); Bottone("Aggiungili a questo account", Modifier.fillMaxWidth(), false) { m.rispostaAltro(false) }; Sicuro("Toglili da qui", "Tocca di nuovo: quello che non è su Drive si perde") { m.rispostaAltro(true) }
        T("Chiudendo questa pagina non entri, e non cambia niente.", dim = 14.sp, col = k.tenue) } }
/** Nome utente e password per chi controlla l'app prima di pubblicarla. Gli altri entrano con Google. */
@Composable private fun AccessoProva(m: Motore) { if (!m.provaAccesa) return; val k = LocalTinte.current; var su by remember { mutableStateOf(false) }; var u by remember { mutableStateOf("") }; var p by remember { mutableStateOf("") }; var errore by remember { mutableStateOf("") }; val f = LocalFocusManager.current
    T("Accesso di prova (test account)", Modifier.clickable { su = true }.padding(vertical = 8.dp), 15.sp, Medio, k.primo)
    if (su) Riquadro("Accesso di prova", { su = false }) { T("Solo per chi controlla l'app. Amici, classifica e viaggi sono inventati.", dim = 15.sp, col = k.tenue)
        val entra = { f.clearFocus(); m.entraProva(u, p) { e -> errore = e; if (e.isEmpty()) su = false } }
        for ((n, segreto) in listOf("Nome utente (username)" to false, "Password" to true)) Column { T(n, dim = 14.sp, peso = Medio, col = k.tenue); Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(50.dp).border(2.dp, k.tenue, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp), Alignment.CenterStart) {
            BasicTextField(if (segreto) p else u, { if (segreto) p = it.take(72) else u = it.take(60) }, Modifier.fillMaxWidth().padding(top = 3.dp).semantics { contentDescription = n; if (segreto) password() }, singleLine = true, textStyle = TextStyle(k.testo, 18.sp, Medio, fontFamily = Overpass), cursorBrush = SolidColor(k.primo),
                visualTransformation = if (segreto) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None, keyboardOptions = KeyboardOptions(keyboardType = if (segreto) androidx.compose.ui.text.input.KeyboardType.Password else androidx.compose.ui.text.input.KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = if (segreto) ImeAction.Go else ImeAction.Next), keyboardActions = KeyboardActions(onGo = { entra() })) } }
        if (errore.isNotEmpty()) T(errore, dim = 15.sp, peso = Medio, col = k.terra)
        Bottone(if (m.occupato) "Attendi…" else "Entra (sign in)", Modifier.fillMaxWidth()) { entra() } } }
/** Che cosa c'è nel Drive della persona accanto a quello che c'è qui: così può controllare prima di cambiare telefono o app. */
@Composable private fun Riscontro(m: Motore) { val k = LocalTinte.current; val d = m.suDrive; val auto = m.parco.modifiche.let { m.parco.quanti() }; val metri = m.diario.versione.let { m.diario.somme(false).metri }; val l = m.quantiLuoghi()
    T("Che cosa c'è nel tuo Google Drive", Modifier.padding(top = 8.dp), 17.sp, Forte); if (m.suDriveAlle == 0L) { T("Tocca Sincronizza ora per contare che cosa è salvato.", dim = 14.sp, col = k.tenue); return }
    val n: (Int) -> String = { x -> "%,d".format(java.util.Locale.ITALY, x) }; val v = d["viaggi"]
    val righe = listOf(Triple("Preferiti, casa e lavoro", n(l[0]), d["luoghi"]?.get(0)?.let(n)), Triple("Ultime destinazioni", n(l[1]), d["luoghi"]?.get(1)?.let(n))) + listOf("Veicoli", "Rifornimenti", "Manutenzioni, bolli e revisioni").mapIndexed { i, t -> Triple(t, n(auto[i]), d["auto"]?.get(i)?.let(n)) } + listOf(Triple("Viaggi nello storico", n(m.storico.viaggi.size), v?.get(0)?.let(n)), Triple("Strada nelle statistiche", km(metri), v?.get(1)?.let { km(it.toDouble()) }))
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { for ((t, qui, la) in righe) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { T(t, Modifier.weight(1f), 15.sp); T(if (la == null) "$qui, solo qui" else if (la == qui) la else "$la, qui $qui", dim = 15.sp, peso = Forte) } }
    val giorno = java.text.SimpleDateFormat("d/M/yyyy", java.util.Locale.ITALY); val q = java.util.Date(m.suDriveAlle); val quando = (if (giorno.format(q) == giorno.format(java.util.Date())) "oggi" else "il " + giorno.format(q)) + " alle " + java.text.SimpleDateFormat("HH:mm", java.util.Locale.ITALY).format(q)
    T("Controllato $quando. " + if (righe.any { it.third != null && it.third != it.second }) "I numeri sono diversi da quelli di questo telefono: tocca Sincronizza ora." else if (v == null && (m.storico.viaggi.isNotEmpty() || metri > 0)) "Viaggi e strada per ora sono solo qui: accendi la scelta qui sopra per salvarli." else "Tutto quello che vedi qui è anche nel tuo Drive.", dim = 14.sp, col = k.tenue) }
private const val PATTO = "accetti che gli iscritti ti trovino nell'elenco con il nome e l'email abbreviata, e che gli amici vedano destinazione, percorso e posizione dei tuoi viaggi finché dura l'amicizia, e tu i loro. Confermi di avere almeno 14 anni. Puoi cambiare idea quando vuoi."
/** Foto e classifica: facoltative, spente finché la persona non le accende. */
@Composable private fun Facoltativo(m: Motore) { T("Scelte facoltative", Modifier.padding(top = 4.dp), 14.sp, col = LocalTinte.current.tenue)
    Riga("La mia foto", "Accanto al nome, la vedono gli iscritti", m.voglioFoto) { m.voglioFoto = it }; T("Chi vede i miei chilometri in classifica", Modifier.padding(top = 4.dp), peso = Medio); Scelte(listOf(2 to "Tutti", 1 to "Solo amici", 0 to "Nessuno"), m.voglioGara) { m.voglioGara = it }; T("Solo i totali, mai i luoghi.", dim = 14.sp, col = LocalTinte.current.tenue) }
@Composable private fun LinkPrivacy(m: Motore) { val ctx = LocalContext.current; T("Privacy e condizioni", Modifier.clickable { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.aggiornamenti.sito + "privacy.html"))) } catch (e: Exception) { m.avviso = "Non trovo un browser" } }.padding(vertical = 8.dp), 15.sp, Medio, LocalTinte.current.primo) }
/** Salva un file con tutti i dati della persona, dove preferisce. */
@Composable private fun ScaricaDati(m: Motore) { val dove = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> if (u != null) m.salvaDati(u) }
    Bottone(if (m.occupato) "Attendi…" else "Scarica i miei dati", Modifier.fillMaxWidth(), false) { if (!m.occupato) try { dove.launch("PartiOra-i-miei-dati.json") } catch (e: Exception) { m.avviso = "Questo telefono non ha un gestore di file" } } }
/** Portare i dati su un altro telefono, o da una PartiOra all'altra: si salva un file di là e si riprende di qua. */
@Composable private fun DatiMiei(m: Motore) { T("I tuoi dati", Modifier.padding(top = 8.dp), 19.sp, Forte); ScaricaDati(m)
    val quale = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) m.riprendiDati(u) }
    Bottone(if (m.occupato) "Attendi…" else "Riprendi i dati da un file", Modifier.fillMaxWidth(), false) { if (!m.occupato) try { quale.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) } catch (e: Exception) { m.avviso = "Questo telefono non ha un gestore di file" } }
    T("Un solo file con preferiti, veicoli, spese, manutenzioni, viaggi e chilometri. Vale anche per la pagina web. Quello che hai già non si conta due volte.", dim = 14.sp, col = LocalTinte.current.tenue) }
@Composable private fun Condizioni(t: String) { val k = LocalTinte.current; val ctx = LocalContext.current
    T("$t Tocca per leggere le condizioni.", Modifier.clickable { try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("https://www.lenotedelfaro.it/app/nav/privacy.html"))) } catch (e: Exception) { /* nessun browser */ } }.padding(vertical = 4.dp), 12.5.sp, col = k.tenue) }
@Composable private fun PaginaAmici(m: Motore, guarda: (Viaggio) -> Unit, passati: (Int) -> Unit, chiudi: () -> Unit) = Pagina("Amici e classifica", chiudi) { val k = LocalTinte.current; val g = m.amici; val ctx = LocalContext.current; val entra = accesso(m, true); val f = LocalFocusManager.current
    var parte by rememberSaveable { mutableStateOf("") }; var togli by remember { mutableIntStateOf(0) }; var chi by remember { mutableStateOf("") }
    if (!g.iscritto) { T("Aggiungi i tuoi amici e vedi sulla mappa i loro viaggi in corso. Loro vedono i tuoi."); Facoltativo(m); Bottone(if (m.occupato) "Attendi…" else "Accedi con Google", Modifier.fillMaxWidth(), fai = entra); Condizioni("Accedendo da qui $PATTO"); AccessoProva(m); return@Pagina }
    LaunchedEffect(Unit) { m.aggiornaAmici() }
    if (!g.accordo) { T("Aggiungi i tuoi amici dall'elenco degli iscritti e vedi sulla mappa i loro viaggi in corso. Loro vedono i tuoi."); Facoltativo(m); Bottone(if (m.occupato) "Attendi…" else "Continua", Modifier.fillMaxWidth()) { if (!m.occupato) m.amicizia("preferenze", "", *m.scelteFatte().toTypedArray()) }; Condizioni("Continuando $PATTO"); return@Pagina }
    @Composable fun Carta(nuovo: Boolean = false, d: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(k.campo).border(2.5.dp, if (nuovo) k.primo else Color.Transparent, RoundedCornerShape(14.dp)).padding(14.dp, 12.dp), Arrangement.spacedBy(8.dp), content = d)
    @OptIn(ExperimentalLayoutApi::class) @Composable fun Azioni(d: @Composable FlowRowScope.() -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = d)
    if (parte.isEmpty() && g.letto) parte = if (g.amici.isEmpty() && g.arrivate.isEmpty()) "aggiungi" else "amici"
    Scelte(listOf("amici" to if (g.arrivate.isEmpty()) "Amici" else "Amici (${g.arrivate.size})", "aggiungi" to "Aggiungi", "classifica" to "Classifica"), parte.ifEmpty { "amici" }) { parte = it }
    when (parte) {
    "classifica" -> Classifica(m)
    "aggiungi" -> {
    val ambito = rememberCoroutineScope()
    Bottone("Manda un invito", Modifier.fillMaxWidth()) { ambito.launch { try { val c = withContext(Dispatchers.IO) { g.link() }; ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, "Diventiamo amici su PartiOra? Apri questo link: https://www.lenotedelfaro.it/app/nav/partiora.html?amico=$c"), null)) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { m.avviso = e.message ?: "Invito non riuscito" } } }
    T("Con WhatsApp o un messaggio: chi apre il link diventa subito tuo amico.", dim = 14.sp, col = k.tenue)
    // elenco degli iscritti
    T(if (g.totale < 0) "Iscritti" else if (chi.isBlank()) "Iscritti: ${g.totale}" else "Iscritti trovati: ${g.totale}", Modifier.padding(top = 8.dp), 19.sp, Forte)
    Box(Modifier.fillMaxWidth().height(50.dp).border(2.dp, k.tenue, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp), Alignment.CenterStart) { if (chi.isEmpty()) T("Cerca per nome o email", col = k.tenue); BasicTextField(chi, { chi = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Cerca per nome o email" }, singleLine = true, textStyle = TextStyle(k.testo, 17.sp, fontFamily = Overpass), cursorBrush = SolidColor(k.primo), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { f.clearFocus() })) }
    var trovati by remember { mutableStateOf<List<Iscritto>?>(null) }; var altri by remember { mutableStateOf(false) }; var guasto by remember { mutableStateOf("") }
    val stati = g.amici.joinToString { "${it.id}" } + "/" + g.arrivate.joinToString { "${it.id}" } + "/" + g.inviate
    LaunchedEffect(chi, stati) { if (chi.isNotEmpty()) delay(350); try { val (l, a) = withContext(Dispatchers.IO) { g.cerca(chi.trim()) }; trovati = l; altri = a; guasto = "" } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { guasto = e.message ?: "Ricerca non riuscita" } }
    val l = trovati; if (guasto.isNotEmpty()) T(guasto, dim = 14.sp, col = k.terra) else if (l == null) T("Carico gli iscritti…", dim = 14.sp, col = k.tenue) else if (l.isEmpty()) { val email = Regex("\\S+@\\S+\\.\\S+").matches(chi.trim()); T(if (chi.isBlank()) "Per ora in elenco non c'è nessun altro. Chi era già iscritto deve aprire PartiOra una volta e rispondere Sì." else if (email) "Non è in elenco. Se è iscritto con questa email riceve lo stesso la tua richiesta." else "Nessuno in elenco con questo nome. Compare solo chi ha accettato di farsi trovare: prova con la sua email intera, oppure mandagli un invito qui sopra.", dim = 14.sp, col = k.tenue); if (email) Gettone("Manda la richiesta", true) { m.amicizia("invita", "Fatto: se è iscritto riceve la richiesta", "chi" to chi.trim()) } }
    else Column { l.forEach { u -> Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Ritratto(u.nome, u.foto, 42)
        Column(Modifier.weight(1f)) { T(u.nome, peso = Medio, dim = 17.sp, righe = 1); T(if (u.stato == "inviata") "In attesa di risposta" else u.email, dim = 14.sp, col = k.tenue, righe = 1) }
        when (u.stato) { "amico" -> T("Già amici", dim = 14.sp, col = k.tenue); "inviata" -> Gettone("Annulla", false) { m.amicizia("elimina", "Richiesta annullata", "id" to u.id) }; "arrivata" -> Gettone("Accetta", true) { m.amicizia("rispondi", "Ora siete amici", "id" to u.id, "si" to 1) }; else -> Box(Modifier.size(46.dp).clip(CircleShape).background(k.primo).clickable { m.amicizia("invita", "Richiesta inviata a ${u.nome}", "id" to u.id) }.semantics { contentDescription = "Aggiungi ${u.nome}" }, Alignment.Center) { Icona(Ic.PIU, Modifier.size(22.dp), spesso = 3f, col = k.suPrimo) } } } }
        if (altri) { Gettone("Mostra altri", false) { ambito.launch { try { val (x, a) = withContext(Dispatchers.IO) { g.cerca(chi.trim(), l.size) }; trovati = l + x.filter { n -> l.none { it.id == n.id } }; altri = a } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { m.avviso = e.message ?: "Elenco non disponibile" } } } } }
    }
    else -> {
    if (g.letto && g.mostrafoto == -1) Carta { T("Mostri anche la tua foto?", peso = Forte, dim = 17.sp); T("È quella del profilo Google: la vedono gli iscritti accanto al tuo nome.", dim = 14.sp, col = k.tenue); Azioni { Gettone("Mostra la foto", true) { m.miaFoto(true) }; Gettone("No, solo il nome", false) { m.miaFoto(false) } } }
    g.arrivate.forEach { a -> Carta(true) { Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { Ritratto(a.nome, a.foto, 46); Column { T("${a.nome} vuole la tua amicizia", peso = Forte, dim = 17.sp); T(a.email, dim = 14.sp, col = k.tenue) } }
        Azioni { Gettone("Accetta", true) { m.amicizia("rispondi", "Ora siete amici", "id" to a.id, "si" to 1) }; Gettone("Rifiuta", false) { m.amicizia("rispondi", "", "id" to a.id, "si" to 0) }; Gettone("Blocca", false) { m.amicizia("blocca", "", "id" to a.id) } }
        Condizioni("Accettando, vedrete a vicenda i percorsi dei vostri viaggi.") } }
    g.amici.sortedByDescending { it.online }.forEach { a -> Carta { Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { Ritratto(a.nome, a.foto, 46); T(a.nome, peso = Forte, dim = 17.sp); if (a.online) { Box(Modifier.size(10.dp).background(k.ok, CircleShape)); T("online", dim = 14.sp, col = k.ok, peso = Medio) } }; val v = a.viaggio
        T(if (v == null) "Nessun viaggio in corso" else "Verso ${v.meta}, arriva alle ${DateFormat.getTimeFormat(ctx).format(Date(System.currentTimeMillis() + (v.secondi * 1000).toLong()))}, mancano ${NavEngine.shortDistance(v.metri)}", dim = 14.sp, col = k.tenue)
        Azioni { if (v != null) Gettone("Vedi sulla mappa", true) { guarda(v) }; if (a.storico) Gettone("Viaggi passati", false) { passati(a.id) }; Gettone(if (a.mostro) "Nascondi i miei viaggi" else "Mostra i miei viaggi", false) { m.amicizia("mostra", "", "id" to a.id, "si" to if (a.mostro) 0 else 1) }
            Gettone(if (togli == a.id) "Conferma: togli" else "Togli amico", togli == a.id) { if (togli == a.id) { togli = 0; m.amicizia("elimina", "Amicizia tolta: non vi vedete più", "id" to a.id) } else togli = a.id } } } }
    if (g.letto && g.amici.isEmpty() && g.arrivate.isEmpty()) T("Non hai ancora amici qui.", col = k.tenue)
    Bottone("Aggiungi un amico", Modifier.fillMaxWidth(), g.amici.isEmpty()) { parte = "aggiungi" }
    T("Che cosa vedono di me", Modifier.padding(top = 8.dp), 19.sp, Forte)
    Riga("I miei viaggi", "Solo gli amici, solo mentre la guida è attiva", m.memoria.attiva("condividi-sempre")) { m.memoria.imposta("condividi-sempre", it); if (!it) m.smettiDiMostrare() }
    Riga("I miei viaggi passati", "Data, comuni, chilometri e percorso, senza l'inizio e la fine esatti", g.storico == 2) { si -> if (!m.occupato) m.scegliStorico(if (si) 2 else 1) }
    Riga("Quando sono online", "Gli amici vedono se hai il navigatore aperto", g.presenza) { si -> m.amicizia("preferenze", "", "presenza" to if (si) 1 else 0) }
    Riga("Il mio nome nell'elenco", "Gli altri iscritti ti trovano e possono chiederti l'amicizia", g.trovabile) { si -> m.amicizia("preferenze", "", "trovabile" to if (si) 1 else 0) }
    Riga("La mia foto", "Quella del profilo Google, accanto al nome", g.mostrafoto == 1) { m.miaFoto(it) }
    if (g.bloccati.isNotEmpty()) { T("Persone bloccate", Modifier.padding(top = 8.dp), 19.sp, Forte); g.bloccati.forEach { a -> Carta { T(a.nome, peso = Medio); Gettone("Sblocca", false) { m.amicizia("elimina", "", "id" to a.id) } } } }
    } }
}
/** Tutti gli iscritti che hanno scelto di comparire, oppure solo gli amici: in testa chi ha guidato di più. */
@Composable private fun ColumnScope.Classifica(m: Motore) { val k = LocalTinte.current; val g = m.amici; var amici by rememberSaveable { mutableStateOf(false) }; var sempre by rememberSaveable { mutableStateOf(false) }; var guasto by remember { mutableStateOf("") }
    val stati = g.amici.joinToString { "${it.id}" } + "/" + g.arrivate.size + "/" + g.inviate
    LaunchedEffect(amici, sempre, g.gara, g.garaTutti, stati) { withContext(Dispatchers.IO) { try { m.inviaKm(); if (amici) g.leggiClassifica() else g.leggiTutti(!sempre); guasto = "" } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { guasto = e.message ?: "Classifica non disponibile" } } }
    Scelte(listOf(false to "Tutti gli iscritti", true to "I miei amici"), amici) { amici = it }; Scelte(listOf(false to "Questo mese", true to "Da sempre"), sempre) { sempre = it }
    if (g.letto && if (amici) !g.gara else !g.garaTutti) Column(Modifier.fillMaxWidth().border(2.5.dp, k.primo, RoundedCornerShape(14.dp)).padding(14.dp, 12.dp), Arrangement.spacedBy(8.dp)) { T("Vuoi esserci anche tu?", peso = Forte, dim = 17.sp); T(if (amici) "Solo gli amici vedono i tuoi chilometri. Mai i luoghi." else "Gli iscritti vedono nome, foto e chilometri. Mai i luoghi.", dim = 14.sp, col = k.tenue); Gettone("Sì, partecipo", true) { m.amicizia("preferenze", "", "gara" to if (amici) 1 else 2) } }
    if (guasto.isNotEmpty()) T(guasto, dim = 14.sp, col = k.terra); val l = if (amici) g.classifica.sortedByDescending { if (sempre) it.totale else it.mese } else g.tutti
    if (l == null) { if (guasto.isEmpty()) T("Carico la classifica…", dim = 14.sp, col = k.tenue) } else if (l.isEmpty()) T("Per ora non c'è nessuno.", dim = 14.sp, col = k.tenue)
    else Column { l.forEachIndexed { i, x -> val senza = x.pos == 0; Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (x.io) k.campo else Color.Transparent).padding(horizontal = 8.dp, vertical = 7.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        T(if (senza) "–" else "${if (x.pos > 0) x.pos else i + 1}", Modifier.width(30.dp), 19.sp, Forte, if (i == 0 && !senza) k.ok else k.tenue); Ritratto(x.nome, x.foto, 40)
        Column(Modifier.weight(1f)) { T(x.nome + if (x.io) " (tu)" else "", peso = Medio, dim = 17.sp, righe = 1); T(if (senza) "Non mostra i chilometri" else km(if (sempre) x.totale else x.mese), dim = 14.sp, col = k.tenue, righe = 1) }
        if (x.id > 0) when (x.stato) { "" -> Box(Modifier.size(46.dp).clip(CircleShape).background(k.primo).clickable { m.amicizia("invita", "Richiesta inviata a ${x.nome}", "id" to x.id) }.semantics { contentDescription = "Aggiungi ${x.nome}" }, Alignment.Center) { Icona(Ic.PIU, Modifier.size(22.dp), spesso = 3f, col = k.suPrimo) }; "inviata" -> T("In attesa", dim = 14.sp, col = k.tenue); "amico" -> T("Amico", dim = 14.sp, col = k.tenue); "arrivata" -> Gettone("Accetta", true) { m.amicizia("rispondi", "Ora siete amici", "id" to x.id, "si" to 1) } } } } }
    val fuori = g.amici.size - g.classifica.count { !it.io }; if (amici && g.classifica.isNotEmpty() && fuori > 0) T(if (fuori == 1) "Un amico non partecipa alla classifica." else "$fuori amici non partecipano alla classifica.", dim = 14.sp, col = k.tenue)
    if (!amici && g.posizione > 0 && g.partecipanti > 1) T("Sei al ${g.posizione}° posto su ${g.partecipanti}.", dim = 14.sp, col = k.tenue)
    if (g.gara) { T("Chi vede i miei chilometri", Modifier.padding(top = 8.dp), 19.sp, Forte); Scelte(listOf(0 to "Nessuno", 1 to "Solo amici", 2 to "Tutti"), if (g.garaTutti) 2 else 1) { m.amicizia("preferenze", "", "gara" to it) } }
}
/** Richiesta appena arrivata, oppure la domanda su foto e classifica: si risponde da qui, senza cercare la pagina giusta. */
@Composable private fun BoxScope.Richiesta(m: Motore, libero: Boolean, classifica: () -> Unit) { val k = LocalTinte.current; val g = m.amici; if (!libero || !g.iscritto || !g.letto) return; val f = RoundedCornerShape(20.dp)
    val a = g.arrivate.firstOrNull { "${it.id}" !in g.viste }; val rivedi = a == null && g.accordo && !g.scelte && !m.memoria.attiva("chieste-scelte"); if (a == null && !rivedi) return
    Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp).widthIn(max = 460.dp).fillMaxWidth().shadow(14.dp, f).background(k.su, f).padding(18.dp), Arrangement.spacedBy(12.dp)) {
        if (a != null) { Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { Ritratto(a.nome, a.foto, 52); Column { T(a.nome, dim = 20.sp, peso = Forte); T("vuole diventare tuo amico", dim = 15.sp, col = k.tenue) } }
            Bottone("Accetta", Modifier.fillMaxWidth()) { g.vista(a.id); m.amicizia("rispondi", "Ora tu e ${a.nome} siete amici", "id" to a.id, "si" to 1) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Rifiuta", Modifier.weight(1f), false) { g.vista(a.id); m.amicizia("rispondi", "", "id" to a.id, "si" to 0) }; Bottone("Decido dopo", Modifier.weight(1f), false) { g.vista(a.id) } }
            Condizioni("Accettando, vedrete a vicenda i percorsi dei vostri viaggi.") }
        else { T("Rivedi che cosa mostri", dim = 20.sp, peso = Forte); T("Prima un solo sì accendeva tutto. Ora foto e classifica si scelgono separatamente: accendi solo quello che vuoi mostrare. Il resto non cambia.", dim = 15.sp); Facoltativo(m)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Salva", Modifier.weight(1f)) { m.memoria.imposta("chieste-scelte", true); m.amicizia("preferenze", "Scelte salvate", *m.scelteFatte(false).toTypedArray()) }; Bottone("Non ora", pieno = false) { m.memoria.imposta("chieste-scelte", true) } } }
    } }
@Composable private fun SezioneAggiornamenti(m: Motore) { val k = LocalTinte.current; val a = m.aggiornamenti; val ctx = LocalContext.current; val nuova = a.pronta.ifEmpty { a.disponibile }
    Column(Modifier.fillMaxWidth().border(2.dp, k.riga, RoundedCornerShape(16.dp)).padding(14.dp), Arrangement.spacedBy(10.dp)) {
        Column { T("Versione installata", dim = 14.sp, col = k.tenue); T(BuildConfig.VERSION_NAME, dim = 26.sp, peso = Forte) }
        if (!BuildConfig.DA_SITO) { T("Gli aggiornamenti dell'app arrivano da Google Play.", dim = 15.sp); Bottone("Apri Google Play", Modifier.fillMaxWidth()) { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${ctx.packageName}"))) } catch (e: Exception) { m.avviso = "Non riesco ad aprire Google Play" } } }
        else {
            if (nuova.isNotEmpty()) T("È uscita la versione $nuova", dim = 17.sp, peso = Forte); if (nuova.isNotEmpty() && a.novita.isNotEmpty()) T(a.novita, dim = 15.sp)
            if (a.stato.isNotEmpty()) T(a.stato, dim = 14.sp, col = k.tenue); if (Aggiornamenti.ultimoEsito.isNotEmpty()) T(Aggiornamenti.ultimoEsito, dim = 14.sp, col = k.terra)
            if (a.pronta.isNotEmpty()) Bottone("Installa la versione ${a.pronta}", Modifier.fillMaxWidth()) { a.installa() }
            else Bottone(if (a.lavora) "Attendi…" else if (a.disponibile.isNotEmpty()) "Scarica la versione ${a.disponibile}" else "Cerca aggiornamenti", Modifier.fillMaxWidth()) { if (!a.lavora) m.manutenzione(true) }
            Bottone("Scarica dal sito con il browser", Modifier.fillMaxWidth(), false) { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(a.sito + "api.php?app" + if (android.os.Build.SUPPORTED_ABIS.firstOrNull() == "armeabi-v7a") "=v7" else ""))) } catch (e: Exception) { m.avviso = "Non trovo un browser" } }
            T("Usa il browser se l'aggiornamento qui sopra non parte: scarica l'app e aprila per installarla. Preferiti e mappe restano al loro posto.", dim = 13.sp, col = k.tenue)
        }
    }
    T(if (BuildConfig.DA_SITO) "Scarica da sola app e mappe" else "Scarica da sola le mappe", peso = Medio, dim = 15.sp); Scelte(listOf("wifi" to "Con Wi‑Fi", "sempre" to "Sempre", "mai" to "Mai"), m.memoria.rete) { m.memoria.rete = it }
}
@Composable private fun Novita(m: Motore, chiudi: () -> Unit) = Pagina("Aggiornamenti", chiudi) { SezioneAggiornamenti(m) }

@Composable internal fun FotoStrada(t: String, lat: Double, lon: Double) { val ctx = LocalContext.current; val k = LocalTinte.current
    Box(Modifier.heightIn(min = 44.dp).clickable { try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(java.lang.String.format(java.util.Locale.ROOT, "https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=%.6f,%.6f", lat, lon)))) } catch (e: Exception) { /* nessun browser */ } }, Alignment.CenterStart) { Text(t, color = k.primo, fontSize = 16.sp, fontFamily = Overpass, fontWeight = Medio, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline) } }

@Composable private fun Scheda(t: String, n: String, on: Boolean, mod: Modifier, figura: Int = 0, fai: () -> Unit) { val k = LocalTinte.current; val f = RoundedCornerShape(14.dp)
    Column(mod.heightIn(min = 82.dp).clip(f).background(k.campo).border(3.dp, if (on) k.primo else Color.Transparent, f).clickable(onClick = fai)) {
        if (figura != 0) Image(androidx.compose.ui.res.painterResource(figura), null, Modifier.fillMaxWidth().padding(3.dp).aspectRatio(240f / 130f).clip(RoundedCornerShape(topStart = 11.dp, topEnd = 11.dp, bottomStart = 4.dp, bottomEnd = 4.dp)), contentScale = ContentScale.Crop)
        Column(Modifier.padding(14.dp, if (figura != 0) 7.dp else 12.dp, 12.dp, 10.dp)) { T(t, peso = Forte, dim = 17.sp); T(n, dim = 14.sp, col = k.tenue) } } }

internal val VISTE = listOf(Triple("dietro", "Da dietro", "L'auto davanti a te, in 3D"), Triple("strada", "Da strada", "Bassa, fra i palazzi"), Triple("alto", "Dall'alto", "L'auto vista da sopra"), Triple("nord", "Mappa ferma", "Dall'alto, con il nord in su"), Triple("ampia", "Panoramica", "Più lontana, vedi le prossime svolte"), Triple("cofano", "Dal parabrezza", "Senza auto, come al volante"))
@Composable private fun BoxScope.Vista(m: Motore, centra: () -> Unit, chiudi: () -> Unit) { BackHandler(onBack = chiudi)
    Foglio { Testata("Da dove guardi", chiudi = chiudi)
        VISTE.chunked(2).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { (id, t, n) -> Scheda(t, n, m.memoria.vista == id, Modifier.weight(1f)) { m.memoria.vista = id; m.segue = true; centra(); chiudi() } } } }
        m.posizione?.let { FotoStrada("Foto reale della strada in cui ti trovi", it.lat, it.lon) }
    } }

internal class Aspettostile(val id: String, val nome: String, val nota: String, val figura: Int)
internal val STILI = listOf(
    Aspettostile("giorno", "Cartello", "Colori chiari e cartelli stradali", R.drawable.stile_giorno), Aspettostile("realistico", "Realistica", "Facciate con finestre e asfalto", R.drawable.stile_realistico),
    Aspettostile("satellite", "Satellite", "Foto dall'alto, serve internet", R.drawable.stile_satellite), Aspettostile("rilievo", "Rilievo", "Monti e valli, serve internet", R.drawable.stile_rilievo),
    Aspettostile("plastico", "Plastico", "Città bianca, istruzioni in basso", R.drawable.stile_plastico), Aspettostile("essenziale", "Essenziale", "Solo strade e nomi, poca batteria", R.drawable.stile_essenziale),
    Aspettostile("contrasto", "Alto contrasto", "Si legge bene sotto il sole", R.drawable.stile_contrasto))
@Composable private fun Aspetto(m: Motore, punti: () -> Unit, chiudi: () -> Unit) = Pagina("Aspetto della mappa", chiudi) {
    val k = LocalTinte.current; val o = m.memoria; val ctx = LocalContext.current
    STILI.chunked(2).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { r.forEach { x -> Scheda(x.nome, x.nota, o.stile == x.id, Modifier.weight(1f), x.figura) { o.stile = x.id } }; if (r.size == 1) Spacer(Modifier.weight(1f)) } }
    T("Palazzi 3D e satellite in viaggio", Modifier.padding(top = 8.dp), 19.sp, Forte); Scelte(listOf("auto" to "Automatico", "sempre" to "Sempre", "mai" to "Spenti"), o.palazzi) { o.palazzi = it; if (it == "auto") m.confine.riparti(); m.decidiAspetto() }
    T(when (o.palazzi) { "sempre" -> "Restano accesi per tutto il viaggio, anche fuori città. Il telefono consuma di più."; "mai" -> "In viaggio la mappa è sempre semplice. Da fermo resta lo stile che hai scelto."; else -> "In città li vedi come adesso. Fuori la mappa diventa semplice e il telefono fa meno fatica." }, dim = 14.sp, col = k.tenue)
    T("Modalità notturna", Modifier.padding(top = 8.dp), 19.sp, Forte); T("Scurisce lo stile che hai scelto, anche il satellite.", dim = 14.sp, col = k.tenue)
    Scelte(listOf("tramonto" to "Tramonto", "sempre" to "Sempre", "mai" to "Mai", "orario" to "Orario"), o.notte) { o.notte = it }
    fun ora(x: Int) = "%02d:%02d".format(x / 60, x % 60)
    if (o.notte == "orario") Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { listOf("Dalle" to true, "Alle" to false).forEach { (t, inizio) -> val x = if (inizio) o.notteDa else o.notteA
        Bottone("$t ${ora(x)}", Modifier.weight(1f), false) { android.app.TimePickerDialog(ctx, { _, h, mi -> if (inizio) o.notteDa = h * 60 + mi else o.notteA = h * 60 + mi }, x / 60, x % 60, true).show() } } }
    if (o.notte == "tramonto") { val p = m.posizione; val (a, t) = Stile.sole(p?.lat ?: 42.3, p?.lon ?: 12.5); val f = DateFormat.getTimeFormat(ctx); T("Oggi si scurisce alle ${f.format(Date(t))} e torna chiara alle ${f.format(Date(a))}.", dim = 14.sp, col = k.tenue) }
    SezioneTraffico(m)
    T("Punti sulla mappa", Modifier.padding(top = 8.dp), 19.sp, Forte); Bottone("Scegli che cosa vedere (${m.punti.accese} accese)", Modifier.fillMaxWidth(), false, punti)
}

private val COLORI = listOf(0xC92F1F, 0xF1F2F0, 0xB9BEC3, 0x59656C, 0x15181B, 0x2458A8, 0x8FB7BD, 0x8A9A3C, 0x2F6B4A, 0xE5AD2E, 0xB39A78, 0xD9692B)

@Composable private fun Garage(m: Motore, apri: (String) -> Unit, chiudi: () -> Unit) = Pagina("Garage", chiudi) {
    SchedaGarage(m, apri)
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
    val altrove = m.zoneAltrove().filter { z.stati[it.id]?.inCorso != true }; if (altrove.isNotEmpty()) { T("Su un altro dispositivo avevi anche ${altrove.joinToString(", ") { it.nome }}.", dim = 15.sp, peso = Medio); Bottone("Scarica" + altrove.sumOf { z.peso(it) }.let { if (it > 0) ", ${it / 1_000_000} MB" else "" }, Modifier.fillMaxWidth()) { altrove.forEach { z.scarica(it) } } }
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

// --- menu e pagine collegate ---
internal fun km(m: Double) = if (m < 100_000) "%.1f km".format(java.util.Locale.ITALY, m / 1000) else "%,d km".format(java.util.Locale.ITALY, (m / 1000).toInt())
private fun quante(c: Int, p: Int) = (if (c == 1) "1 città" else "$c città") + ", " + (if (p == 1) "1 paese" else "$p paesi")

@Composable private fun Menu(m: Motore, vai: (String) -> Unit, chiudi: () -> Unit) = Pagina("Menu", chiudi) { val k = LocalTinte.current; val a = m.aggiornamenti
    @Composable fun Riga2(ic: String, t: String, n: String, evidenza: Boolean = false, fai: () -> Unit) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (evidenza) k.primo else k.campo).clickable(onClick = fai).padding(14.dp, 12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { val x = if (evidenza) k.suPrimo else k.testo; Icona(ic, col = x); Column(Modifier.weight(1f)) { T(t, Modifier.padding(top = 2.dp), 18.sp, Forte, x); if (n.isNotEmpty()) T(n, dim = 14.sp, col = if (evidenza) x else k.tenue, righe = 1) } }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { vai("profilo") }.padding(vertical = 6.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Volto(m, 56); Column(Modifier.weight(1f)) { val dentro = m.memoria.conto.isNotEmpty(); T(if (dentro) m.memoria.profilo.ifEmpty { "Il tuo profilo" } else "Accedi con Google", dim = 20.sp, peso = Forte, righe = 1); T(if (dentro) m.memoria.conto else "Facoltativo: amici e preferiti ovunque", dim = 14.sp, col = k.tenue, righe = 1) } }
    if (a.pronta.isNotEmpty()) Riga2(Ic.AGGIORNA, "Installa la versione ${a.pronta}", "Scaricata dal sito", true) { vai("app") }
    val pr = m.memoria.preferiti.size
    Riga2(Ic.STELLA20, "Preferiti e destinazioni", if (pr == 0) "Preferiti, recenti e ricorrenti" else if (pr == 1) "1 preferito" else "$pr preferiti") { vai("luoghi") }
    Riga2(Ic.AMICI, "Luoghi degli iscritti", "Aggiungi un posto per tutti") { vai("iscritti") }
    Riga2(Ic.DIARIO, "Statistiche", m.diario.versione.let { km(m.diario.somme(true).metri) } + " questo mese") { vai("statistiche") }
    val n = m.storico.viaggi.size; Riga2(Ic.STORICO, "Storico viaggi", if (n == 0) "I viaggi di almeno un chilometro" else if (n == 1) "1 viaggio" else "$n viaggi") { vai("storico") }
    val on = m.amici.amici.count { it.online }
    Riga2(Ic.AMICI, "Amici e classifica", if (m.amici.arrivate.isNotEmpty()) "Hai una richiesta di amicizia" else if (!m.amici.iscritto) "Viaggi degli amici sulla mappa" else if (on == 1) "1 amico online" else "$on amici online") { vai("amici") }
    Riga2(Ic.SIMULA, "Simula un percorso", "Scegli partenza e arrivo, senza muoverti") { vai("simula") }
    Riga2(Ic.GIU, "Mappe offline", if (m.zone.mappe().isEmpty()) "Nessuna mappa salvata" else "${m.zone.mappe().size} di ${ZONE.size} zone salvate") { vai("zone") }
    if (m.guida != null && m.modo != "piedi") Riga2(Ic.AUTO, "Consumi del viaggio", m.parco.voceMenu()) { vai("consumi") }
    Riga2(Ic.PIU, "Punti sulla mappa", m.punti.accese.let { if (it == 1) "1 categoria accesa" else "$it categorie accese" }) { chiudi(); m.punti.menu = true }
    Riga2(Ic.AUTO, "Garage", "Il mio veicolo, spese e colori") { vai("garage") }
    Riga2(Ic.VOCE, "Voce della guida", "Scegli, prova e scarica le voci") { vai("voci") }
    Riga2(Ic.STRATI, "Aspetto della mappa", "Stile, notte, traffico e luoghi") { vai("stile") }
    Riga2(Ic.REGOLA, "Impostazioni", "Percorsi, avvisi, traffico e account") { vai("opzioni") }
    if (!BuildConfig.DA_SITO) Riga2(Ic.AGGIORNA, "Versione e scaricamenti", "Versione installata: ${BuildConfig.VERSION_NAME}") { vai("app") } else if (a.pronta.isEmpty()) Riga2(Ic.AGGIORNA, "Aggiorna dal sito", "Versione installata: ${BuildConfig.VERSION_NAME}") { m.manutenzione(true); vai("app") }
    val ctx = LocalContext.current; Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) { if (m.memoria.autore.isNotEmpty()) T(m.memoria.autore, dim = 15.sp, peso = Medio); T("lenotedelfaro.it", Modifier.clickable { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.lenotedelfaro.it"))) } catch (e: Exception) { m.avviso = "Non trovo un browser" } }.padding(8.dp, 6.dp), 15.sp, Medio, k.primo) }
}

@Composable private fun Luoghi(m: Motore, andato: () -> Unit, chiudi: () -> Unit) = Pagina("Preferiti e destinazioni", chiudi) { val k = LocalTinte.current; val o = m.memoria; var quale by remember { mutableStateOf(if (o.preferiti.isEmpty()) "r" else "p") }
    Scelte(listOf("p" to "Preferiti", "r" to "Recenti", "f" to "Ricorrenti"), quale) { quale = it }
    val l = when (quale) { "p" -> o.preferiti; "r" -> o.recenti; else -> o.ricorrenti }
    if (l.isEmpty()) T(when (quale) { "p" -> "Per aggiungere un preferito cerca un posto e tocca la stella. Puoi salvarlo anche come Casa o Lavoro."; "r" -> "Qui compaiono le ultime destinazioni."; else -> "Qui compaiono i posti in cui vai almeno tre volte." }, col = k.tenue)
    Column { l.forEach { x -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Riga1(x.luogo(), { o.togli(x); m.luoghiCambiati() }, if (quale == "f") "${x.c} volte" else "") { andato(); m.vaiA(x.luogo()) } } } } }
}

internal fun quando(t: Long): String { val f = java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.ITALY); val o = java.text.SimpleDateFormat("HH:mm", java.util.Locale.ITALY); val d = Date(t * 1000); val g = { x: Date -> java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ITALY).format(x) }
    return (when (g(d)) { g(Date()) -> "oggi"; g(Date(System.currentTimeMillis() - 86_400_000)) -> "ieri"; else -> f.format(d) }) + ", " + o.format(d) }
/** I viaggi conclusi: i miei, oppure quelli di un amico che li mostra. */
@Composable private fun PaginaStorico(m: Motore, di: Int, chiudi: () -> Unit) { val k = LocalTinte.current; val g = m.amici; val amico = g.amici.find { it.id == di }
    Pagina(if (amico != null) "Viaggi di ${amico.nome}" else "Storico viaggi", chiudi) {
        var altrui by remember { mutableStateOf<List<Fatto>?>(null) }; var altri by remember { mutableStateOf(false) }; var guasto by remember { mutableStateOf("") }; var pagine by remember { mutableIntStateOf(1) }; var quanti by remember { mutableIntStateOf(40) }; var svuota by remember { mutableStateOf(false) }
        LaunchedEffect(di, pagine) { try { if (di == 0) withContext(Dispatchers.IO) { m.storico.sincronizza() } else { val (l, a) = withContext(Dispatchers.IO) { m.storico.leggi(di, altrui?.lastOrNull()?.inizio ?: Long.MAX_VALUE) }; altrui = (altrui ?: emptyList()) + l; altri = a } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { if (di != 0) guasto = e.message ?: "Lo storico non si carica" } }
        if (di == 0) { val su = m.memoria.attiva("copia-drive"); if (!g.iscritto) T(if (su) "Li ritrovi su ogni tuo dispositivo, dal tuo Google Drive." else "I viaggi restano su questo telefono. Se accedi con Google puoi ritrovarli ovunque e mostrarli agli amici.", dim = 14.sp, col = k.tenue)
            else { T("Dove li ritrovi", peso = Medio); Scelte(if (su) listOf(0 to "Solo io", 2 to "Anche amici") else listOf(0 to "Solo qui", 1 to "Miei telefoni", 2 to "Anche amici"), if (su && g.storico < 2) 0 else g.storico) { if (!m.occupato && it != g.storico) m.scegliStorico(it) }
                T(if (su && g.storico < 2) "Li ritrovi su ogni tuo dispositivo, dal tuo Google Drive. Nessun altro li vede." else listOf("Restano solo su questo telefono. Con \"Miei telefoni\" li ritrovi su ogni telefono dove entri con questo account, compresi quelli già fatti.", "Li ritrovi su ogni telefono dove entri con questo account. Nessun altro li vede.", "Li ritrovi su ogni tuo telefono, e gli amici vedono data, comuni, chilometri e percorso. Non vedono la via di partenza e di arrivo, i primi e gli ultimi 200 metri e la velocità massima.")[g.storico], dim = 14.sp, col = k.tenue) } }
        val l = if (di == 0) m.storico.viaggi else altrui
        if (guasto.isNotEmpty()) T(guasto, col = k.terra) else if (l == null) T("Carico i viaggi…", col = k.tenue) else if (l.isEmpty()) T(if (di == 0) "Qui compaiono i viaggi di almeno un chilometro, con o senza guida. Senza guida l'app deve restare aperta." else "Non ci sono ancora viaggi.", col = k.tenue)
        else { T((if (l.size == 1) "1 viaggio" else "${l.size}${if (altri) " e più" else ""} viaggi") + ", ${km(l.sumOf { it.metri })}", dim = 15.sp, peso = Medio, col = k.tenue)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { l.take(if (di == 0) quanti else l.size).forEach { v -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(k.campo).clickable { m.visto = v; m.apri = "chiudi" }.padding(14.dp, 11.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Icona((MEZZI.find { it.first == v.modo } ?: MEZZI[0]).third)
                Column(Modifier.weight(1f)) { T(if (v.da == v.a) v.a else "${v.da} – ${v.a}", peso = Medio, dim = 17.sp, righe = 2); T("${quando(v.inizio)}, ${NavEngine.shortTime(v.secondi)}", dim = 14.sp, col = k.tenue, righe = 1) }; T(km(v.metri / 1.0), peso = Forte, dim = 16.sp) } } } }
        if (di == 0 && l != null && l.size > quanti) Bottone("Mostra altri", Modifier.fillMaxWidth(), false) { quanti += 60 }
        if (di != 0 && altri) Bottone("Mostra altri", Modifier.fillMaxWidth(), false) { pagine++ }
        if (di == 0 && !l.isNullOrEmpty()) Gettone(if (svuota) (if (m.memoria.attiva("copia-drive")) "Conferma: cancella da tutti i dispositivi" else "Conferma: cancella tutti i viaggi") else "Cancella tutti i viaggi", svuota) { if (svuota) { m.storico.svuota(); m.togliViaggio(l[0]); svuota = false } else svuota = true }
    } }
/** Un viaggio passato, aperto sulla mappa. */
@Composable private fun BoxScope.Passato(m: Motore, indietro: () -> Unit) { val k = LocalTinte.current; val v = m.visto ?: return; val mio = m.storico.viaggi.any { it.id == v.id }; var togli by remember(v) { mutableStateOf(false) }; BackHandler { m.visto = null; indietro() }
    Foglio { Testata(if (v.da == v.a) v.a else "${v.da} – ${v.a}") { m.visto = null }
        T("${quando(v.inizio)}, ${NavEngine.shortTime(v.secondi)}, ${km(v.metri)}", col = k.tenue, peso = Medio)
        T(listOfNotNull("In media ${v.media.toInt()} km/h", if (v.massima > 0) "al massimo ${v.massima}" else null).joinToString(", "), dim = 15.sp, col = k.tenue)
        if (mio) CostoDelViaggio(m, v)
        v.punti.lastOrNull()?.let { p -> Bottone("Torna in questo posto", Modifier.fillMaxWidth()) { m.vaiA(Luogo(v.a, v.comuneA.takeIf { c -> c != v.a } ?: "", p[0], p[1])) } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Altri viaggi", Modifier.weight(1f), false) { m.visto = null; indietro() }; if (mio) Bottone(if (togli) "Conferma" else "Elimina", Modifier.weight(1f), togli) { if (togli) { m.togliViaggio(v); m.avviso = "Viaggio eliminato"; indietro() } else togli = true } } } }

@Composable private fun Statistiche(m: Motore, chiudi: () -> Unit) = Pagina("Statistiche", chiudi) { val k = LocalTinte.current; val d = m.diario; val ver = d.versione; var mese by remember { mutableStateOf(true) }; var tutti by remember { mutableStateOf(false) }; var azzera by remember { mutableStateOf(false) }
    val s = remember(ver, mese) { d.somme(mese) }; val q = remember(ver) { d.comuni() }
    Scelte(listOf(true to "Questo mese", false to "Da sempre"), mese) { mese = it }
    T(km(s.metri), Modifier.padding(top = 6.dp), 44.sp, Forte); T((if (s.viaggi == 1) "1 viaggio" else "${s.viaggi} viaggi") + ", ${NavEngine.shortTime(s.secondi)} al volante", col = k.tenue)
    if (s.metri > 0) { Row(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)).background(k.campo)) { listOf(s.autostrada to Verde, s.urbane to c(0xC2570C), s.extra to Blu).forEach { (x, col) -> if (x > 0) Box(Modifier.weight((x / s.metri).toFloat().coerceAtLeast(0.004f)).fillMaxHeight().background(col)) } } }
    @Composable fun Voce2(t: String, v: String, col: Color? = null) = Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { if (col != null) Box(Modifier.padding(end = 10.dp).size(14.dp).background(col, RoundedCornerShape(4.dp))); T(t, Modifier.weight(1f), 17.sp); T(v, dim = 17.sp, peso = Forte) }
    Column { Voce2("Autostrada", km(s.autostrada), Verde); Voce2("Strade urbane", km(s.urbane), c(0xC2570C)); Voce2("Strade extraurbane", km(s.extra), Blu); Voce2("Velocità media", "${s.media.toInt()} km/h"); Voce2("Velocità massima", "${s.massima.toInt()} km/h"); if (s.piedi > 100) Voce2("A piedi", km(s.piedi)) }
    T("Dove sei stato", Modifier.padding(top = 10.dp), 19.sp, Forte)
    T(if (q.isEmpty()) "I comuni che attraversi compaiono qui, anche senza rete." else "Hai visitato ${quante(q.count { it.citta }, q.count { !it.citta })}. Le città sono i capoluoghi e i comuni sopra i 50.000 abitanti.", dim = 14.sp, col = k.tenue)
    val piu = q.firstOrNull()?.metri ?: 1.0
    q.take(if (tutti) 400 else 10).forEach { x -> Column(Modifier.fillMaxWidth()) { Row { T("${x.nome} (${x.sigla})", Modifier.weight(1f), 16.sp, Medio, righe = 1); T(km(x.metri) + if (x.visite > 1) ", ${x.visite} volte" else "", dim = 15.sp, col = k.tenue) }; Box(Modifier.padding(top = 3.dp).fillMaxWidth((x.metri / piu).toFloat().coerceIn(0.01f, 1f)).height(7.dp).background(k.primo, RoundedCornerShape(4.dp))) } }
    if (q.size > 10) Bottone(if (tutti) "Mostra meno" else "Mostra tutti e ${q.size}", Modifier.fillMaxWidth(), false) { tutti = !tutti }
    T((if (m.memoria.attiva("copia-drive")) "Somma i chilometri fatti con questo telefono e con gli altri tuoi dispositivi, dal tuo Google Drive." else "Il diario conta i chilometri mentre il navigatore è aperto o ti sta guidando, e resta su questo telefono.") + " Il tipo di strada è una stima. Le simulazioni non contano.", Modifier.padding(top = 6.dp), 13.sp, col = k.tenue)
    if (q.isNotEmpty() || s.metri > 0) Gettone(if (azzera) (if (m.memoria.attiva("copia-drive")) "Conferma: azzera su tutti i dispositivi" else "Conferma: cancella tutto il diario") else "Azzera il diario", azzera) { if (azzera) { d.azzera(); m.copiaPresto(); azzera = false } else azzera = true }
}

/** Un campo che cerca un luogo e mostra i risultati sotto. */
@Composable private fun Campo(m: Motore, nome: String, scelto: Luogo?, vuoto: String, scegli: (Luogo?) -> Unit) { val k = LocalTinte.current; var t by remember(scelto) { mutableStateOf(scelto?.nome ?: "") }; var l by remember { mutableStateOf<List<Luogo>>(emptyList()) }; var on by remember { mutableStateOf(false) }; val f = LocalFocusManager.current
    LaunchedEffect(t, on) { if (!on || t == scelto?.nome) { l = emptyList(); return@LaunchedEffect }; if (t.isBlank()) { l = m.memoria.preferiti.map { it.luogo() } + m.memoria.recenti.take(5).map { it.luogo() }; return@LaunchedEffect }
        val p = m.posizione; m.ricerca.suggerisci(t, p?.lat ?: 42.5, p?.lon ?: 12.5, m.memoria.preferiti + m.memoria.recenti, m.memoria.tomtom, { m.controllaRete(); m.online }, {}) { l = it.take(7) } }
    T(nome, peso = Medio)
    Row(Modifier.fillMaxWidth().height(52.dp).border(2.dp, if (on) k.primo else k.tenue, RoundedCornerShape(12.dp)).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).padding(top = 3.dp)) { if (t.isEmpty()) T(vuoto, col = k.tenue, dim = 17.sp); BasicTextField(t, { t = it }, Modifier.fillMaxWidth().onFocusChanged { on = it.isFocused }.semantics { contentDescription = nome }, singleLine = true, textStyle = TextStyle(k.testo, 17.sp, Medio, fontFamily = Overpass), cursorBrush = SolidColor(k.primo)) }
        if (t.isNotEmpty()) Box(Modifier.size(50.dp).clickable { t = ""; scegli(null) }.semantics { contentDescription = "Cancella" }, Alignment.Center) { Icona(Ic.X, Modifier.size(18.dp)) }
    }
    if (on) Column { l.forEach { x -> Riga1(x) { scegli(x); on = false; f.clearFocus() } } }
}
@Composable private fun Simula(m: Motore, avviata: () -> Unit, chiudi: () -> Unit) = Pagina("Simula un percorso", chiudi) { val k = LocalTinte.current; var da by remember { mutableStateOf<Luogo?>(null) }; var a by remember { mutableStateOf<Luogo?>(null) }
    T("Calcola tempi, chilometri e pedaggi di un viaggio e guardalo in 3D prima di partire. Non entra nelle statistiche.", col = k.tenue)
    Campo(m, "Partenza", da, "La mia posizione") { da = it }; Campo(m, "Arrivo", a, "Cerca un posto") { a = it }
    Scelte(listOf("auto" to "Auto", "moto" to "Moto", "piedi" to "A piedi"), m.memoria.modo) { m.memoria.modo = it }
    Bottone("Calcola il percorso", Modifier.fillMaxWidth()) { val x = a; if (x == null) m.avviso = "Scegli l'arrivo dall'elenco" else if (da == null && m.posizione == null) m.avviso = "Scegli anche la partenza" else { val p = da ?: Luogo("qui", "", m.posizione!!.lat, m.posizione!!.lon); avviata(); m.simula(p, x) } }
}

/** Avviso automatico quando sul sito compare una versione nuova. */
@Composable private fun BoxScope.Popup(m: Motore, libero: Boolean) { val k = LocalTinte.current; val a = m.aggiornamenti; val v = a.pronta.ifEmpty { a.disponibile }; var rimandata by rememberSaveable { mutableStateOf("") }
    if (!libero || v.isEmpty() || v == rimandata) return
    BackHandler { rimandata = v }
    Box(Modifier.fillMaxSize().background(Color(0x8C0C1E3C)).clickable(enabled = false) {}, Alignment.Center) { Column(Modifier.padding(20.dp).widthIn(max = 420.dp).shadow(16.dp, RoundedCornerShape(22.dp)).background(k.su, RoundedCornerShape(22.dp)).padding(20.dp), Arrangement.spacedBy(12.dp)) {
        T("È uscita la versione $v", dim = 23.sp, peso = Forte); if (a.novita.isNotEmpty()) T(a.novita, dim = 16.sp)
        if (a.stato.isNotEmpty() && a.lavora) T(a.stato, dim = 14.sp, col = k.tenue)
        T("Preferiti, statistiche e mappe restano al loro posto. L'app si chiude un momento per aggiornarsi.", dim = 14.sp, col = k.tenue)
        Bottone(if (a.lavora) "Attendi…" else if (a.pronta.isNotEmpty()) "Aggiorna adesso" else "Scarica l'aggiornamento", Modifier.fillMaxWidth()) { if (!a.lavora) { if (a.pronta.isNotEmpty()) a.installa() else m.manutenzione(true) } }
        Bottone("Più tardi", Modifier.fillMaxWidth(), false) { rimandata = v }
    } }
}

/** Una volta sola, a chi è iscritto: che cosa impara l'app e come non partecipare. */
/** Un avviso scritto dal sito: si legge una volta e non torna più. */
@Composable private fun AvvisoDalSito(a: AvvisoSito) { val k = LocalTinte.current; val ctx = LocalContext.current; BackHandler { DalSito.letto(ctx) }
    Box(Modifier.fillMaxSize().background(Color(0x8C0C1E3C)).clickable(enabled = false) {}, Alignment.Center) { Column(Modifier.padding(20.dp).widthIn(max = 420.dp).shadow(16.dp, RoundedCornerShape(22.dp)).background(k.su, RoundedCornerShape(22.dp)).padding(20.dp), Arrangement.spacedBy(12.dp)) {
        if (a.titolo.isNotBlank()) T(a.titolo, dim = 23.sp, peso = Forte); T(a.testo, dim = 16.sp); Bottone("Ho capito", Modifier.fillMaxWidth()) { DalSito.letto(ctx) } } } }
@Composable private fun BoxScope.Impara(m: Motore, libero: Boolean) { val k = LocalTinte.current; val o = m.memoria; val ctx = LocalContext.current
    if (!libero || !m.amici.iscritto || o.attiva("chiesto-impara2")) return
    fun fatto(si: Boolean) { o.imposta("impara", si); o.imposta("chiesto-impara2", true) }
    Box(Modifier.fillMaxSize().background(Color(0x8C0C1E3C)).clickable(enabled = false) {}, Alignment.Center) { Column(Modifier.padding(20.dp).widthIn(max = 420.dp).shadow(16.dp, RoundedCornerShape(22.dp)).background(k.su, RoundedCornerShape(22.dp)).padding(20.dp), Arrangement.spacedBy(12.dp)) {
        T("PartiOra impara dai viaggi", dim = 23.sp, peso = Forte); T("Le velocità vere e i posti scelti dagli iscritti servono a consigliare a tutti strade, benzinai e locali migliori.", dim = 16.sp)
        T("A viaggio finito l'app manda le velocità medie dei tratti e, se sei andato da un benzinaio o in un locale, quale. Non manda il tuo nome, il percorso, l'ora, né da dove parti. Farmacie, case e altri indirizzi non si contano mai. Puoi smettere dalle Impostazioni.", dim = 14.sp, col = k.tenue)
        Bottone("Va bene", Modifier.fillMaxWidth()) { fatto(true) }; Bottone("Non partecipo", Modifier.fillMaxWidth(), false) { fatto(false) }
        T("Leggi le condizioni", Modifier.clickable { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.aggiornamenti.sito + "privacy.html"))) } catch (e: Exception) { m.avviso = "Non trovo un browser" } }.padding(vertical = 6.dp), 14.sp, Medio, k.primo) } }
}

/** Una volta sola, a chi è entrato con Google: viaggi e statistiche anche sugli altri dispositivi. */
@Composable private fun BoxScope.ChiediCopia(m: Motore, libero: Boolean) { val k = LocalTinte.current; val o = m.memoria; if (!libero || o.conto.isEmpty() || m.amici.diProva || o.attiva("chiesto-copia")) return; val f = RoundedCornerShape(20.dp)
    Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp).widthIn(max = 460.dp).fillMaxWidth().shadow(14.dp, f).background(k.su, f).padding(18.dp), Arrangement.spacedBy(12.dp)) { T("Vuoi ritrovare viaggi e statistiche sugli altri tuoi dispositivi?", dim = 20.sp, peso = Forte); T("Vanno solo nel tuo Google Drive, nello stesso spazio dei preferiti: chi gestisce il sito non può leggerli. Puoi cambiare idea dal tuo profilo.", dim = 15.sp, col = k.tenue)
        Bottone("Sì, salvali nel mio Drive", Modifier.fillMaxWidth()) { m.scegliCopia(true) }; Bottone("No, solo su questo telefono", Modifier.fillMaxWidth(), false) { m.scegliCopia(false) } } }

/** La foto del profilo Google, oppure l'iniziale. */
/** Chi non accetta non compare in elenco e gli amici non lo trovano: si chiede una volta. */
@Composable private fun BoxScope.FattiTrovare(m: Motore, libero: Boolean, amici: () -> Unit) { val k = LocalTinte.current; val g = m.amici; if (!libero || !g.iscritto || !g.letto || g.accordo || m.memoria.attiva("chiesto-accordo")) return; val f = RoundedCornerShape(20.dp)
    Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp).widthIn(max = 460.dp).fillMaxWidth().shadow(14.dp, f).background(k.su, f).padding(18.dp), Arrangement.spacedBy(12.dp)) { T("Vuoi farti trovare dagli amici?", dim = 20.sp, peso = Forte); T("Con un sì compari nell'elenco, e gli amici possono aggiungerti con un tocco.", dim = 15.sp); Facoltativo(m)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bottone("Sì, fammi trovare", Modifier.weight(1f)) { m.memoria.imposta("chiesto-accordo", true); m.amicizia("preferenze", "", *m.scelteFatte().toTypedArray()); amici() }; Bottone("Non ora", pieno = false) { m.memoria.imposta("chiesto-accordo", true) } }
        Condizioni("Toccando Sì $PATTO") } }
private val ritratti = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.graphics.ImageBitmap>()
/** La foto di una persona, oppure la sua iniziale. */
@Composable private fun Ritratto(nome: String, foto: String, lato: Int) { val k = LocalTinte.current
    val b by produceState(ritratti[foto], foto) { if (value == null && foto.startsWith("https://")) value = withContext(Dispatchers.IO) { try { val h = java.net.URL(foto).openConnection() as java.net.HttpURLConnection; h.connectTimeout = 8000; h.readTimeout = 10000; try { BitmapFactory.decodeStream(h.inputStream)?.asImageBitmap() } finally { h.disconnect() } } catch (e: Exception) { null } }?.also { ritratti[foto] = it } }
    Box(Modifier.size(lato.dp).clip(CircleShape).background(k.primo), Alignment.Center) { val x = b; if (x != null) Image(x, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else T(nome.take(1).uppercase(), Modifier.padding(top = 3.dp), (lato * 0.45).sp, Forte, k.suPrimo) } }
@Composable private fun Volto(m: Motore, lato: Int) { val k = LocalTinte.current
    val b by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, m.memoria.conto, m.giro) { value = withContext(Dispatchers.IO) { val f = m.fotoProfilo(); if (f.exists() && m.memoria.conto.isNotEmpty()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null } }
    Box(Modifier.size(lato.dp).clip(CircleShape).background(k.primo), Alignment.Center) { val x = b; if (x != null) Image(x, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else if (m.memoria.conto.isEmpty()) Icona("M17 10a4 4 0 1 1-8 0a4 4 0 0 1 8 0M5 23c0-5 3.500-7.500 8-7.500s8 2.500 8 7.500", Modifier.size((lato * 0.6).dp), col = k.suPrimo) else T(m.memoria.profilo.ifEmpty { m.memoria.conto }.take(1).uppercase(), Modifier.padding(top = 3.dp), (lato * 0.45).sp, Forte, k.suPrimo) } }
@Composable private fun Profilo(m: Motore, vai: (String) -> Unit, chiudi: () -> Unit) = Pagina("Il tuo profilo", chiudi) { val k = LocalTinte.current; val o = m.memoria
    if (o.conto.isNotEmpty()) { Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) { Volto(m, 104); T(o.profilo, Modifier.padding(top = 8.dp), 26.sp, Forte, al = TextAlign.Center); T(o.conto, col = k.tenue) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Scheda(km(m.diario.versione.let { m.diario.somme(false).metri }), "Percorsi in tutto", false, Modifier.weight(1f)) { vai("statistiche") }; Scheda(m.amici.amici.size.toString(), if (m.amici.amici.size == 1) "Amico" else "Amici", false, Modifier.weight(1f)) { vai("amici") }; Scheda(o.preferiti.size.toString(), "Preferiti", false, Modifier.weight(1f)) { vai("luoghi") } } }
    SchedaProfilo(m, vai)
    SezioneConto(m) }

/** Voci da scaricare e la propria voce registrata. */
@OptIn(ExperimentalLayoutApi::class) @Composable private fun VociExtra(m: Motore) { val k = LocalTinte.current; val o = m.memoria; val p = m.voci.pacchetti; val ambito = rememberCoroutineScope(); val ctx = LocalContext.current; var registra by remember { mutableStateOf(false) }; var arriva by remember { mutableStateOf("") }; var togli by remember { mutableStateOf("") }; var senza by remember { mutableStateOf(false) }
    fun lavora(f: suspend () -> Unit) { ambito.launch { try { f() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { m.avviso = e.message ?: "Non riuscito: riprova" }; arriva = "" } }
    LaunchedEffect(Unit) { try { withContext(Dispatchers.IO) { p.leggiCatalogo() } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { senza = true } }
    val permesso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) registra = true else m.avviso = "Serve il permesso per il microfono" }
    val apri = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) lavora { val id = withContext(Dispatchers.IO) { p.importa(u) }; m.voci.usa(id); m.avviso = "Voce aggiunta" } }
    val salva = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> if (u != null) lavora { withContext(Dispatchers.IO) { p.esporta("mia", u) }; m.avviso = "File salvato: ora puoi mandarlo a un amico" } }
    @Composable fun Riga3(t: String, n: String, d: @Composable FlowRowScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), Arrangement.spacedBy(6.dp)) { T(t, peso = Medio, dim = 17.sp); T(n, dim = 14.sp, col = k.tenue); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = d) }
    @Composable fun Togli(id: String) = Gettone(if (togli == id) "Conferma" else "Elimina", togli == id) { if (togli == id) { p.togli(id); if (o.pacchetto == id) o.pacchetto = ""; togli = "" } else togli = id }
    T("La tua voce", Modifier.padding(top = 6.dp), 19.sp, Forte); val mia = p.miei.find { it.id == "mia" }
    if (mia == null) { T("Registri le frasi una alla volta, bastano cinque minuti. Restano su questo telefono.", dim = 14.sp, col = k.tenue); Bottone("Registra la tua voce", Modifier.fillMaxWidth()) { permesso.launch(android.Manifest.permission.RECORD_AUDIO) } }
    else Riga3(mia.nome, if (mia.frasi >= p.frasi.size) "Completa" else "${mia.frasi} frasi su ${p.frasi.size}: per le altre parla la voce del telefono") { Gettone(if (o.pacchetto == "mia") "In uso" else "Usa", o.pacchetto == "mia") { m.voci.usa("mia") }; Gettone(if (mia.frasi >= p.frasi.size) "Rivedi" else "Continua", false) { permesso.launch(android.Manifest.permission.RECORD_AUDIO) }; Gettone("Salva il file", false) { salva.launch("PartiOra-voce-${mia.nome.filter { it.isLetterOrDigit() }.ifEmpty { "mia" }}.json") }; Togli("mia") }
    T("Altre voci", Modifier.padding(top = 6.dp), 19.sp, Forte)
    p.miei.filter { it.id != "mia" }.forEach { x -> Riga3(x.nome, x.nota.ifEmpty { "Sul telefono" }) { Gettone(if (o.pacchetto == x.id) "In uso" else "Usa", o.pacchetto == x.id) { m.voci.usa(x.id) }; Togli(x.id) } }
    p.catalogo?.filter { x -> p.miei.none { it.id == x.id } }?.forEach { x -> Riga3(x.nome, x.nota + ", " + "%.1f MB".format(java.util.Locale.ITALY, x.byte / 1e6)) { Gettone(if (arriva == x.id) "Scarico…" else "Scarica", true) { if (arriva.isEmpty()) { arriva = x.id; lavora { withContext(Dispatchers.IO) { p.scarica(x) }; m.voci.usa(x.id) } } } } }
    if (p.catalogo == null) T(if (senza) "Per scaricare altre voci serve internet." else "Cerco le voci da scaricare…", dim = 14.sp, col = k.tenue)
    Gettone("Aggiungi una voce da un file", false) { apri.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
    T("La tua voce e quelle da scaricare funzionano senza internet, ma non dicono i nomi delle vie.", dim = 14.sp, col = k.tenue)
    if (registra) androidx.compose.ui.window.Dialog({ m.voci.pacchetti.basta(); registra = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) { Registra(m) { registra = false } }
}
/** Guida passo passo per registrare la propria voce. */
@Composable private fun Registra(m: Motore, chiudi: () -> Unit) { val k = LocalTinte.current; val p = m.voci.pacchetti; val F = p.frasi; val ambito = rememberCoroutineScope(); var fatte by remember { mutableStateOf(p.registrate("mia")) }; var i by remember { mutableIntStateOf(-1) }; var nome by remember { mutableStateOf(p.miei.find { it.id == "mia" }?.nome ?: m.memoria.profilo.substringBefore(' ')) }; var va by remember { mutableStateOf(false) }; var detto by remember(i) { mutableStateOf("") }; var livello by remember { mutableFloatStateOf(0f) }
    fun finisci() { p.basta(); if (fatte.isNotEmpty()) { m.voci.usa("mia"); m.avviso = if (fatte.size >= F.size) "La tua voce è pronta e in uso" else "Hai registrato ${fatte.size} frasi: per le altre parla la voce del telefono" }; chiudi() }
    LaunchedEffect(va) { while (va) { livello = p.livello; delay(60) }; livello = 0f }
    Box(Modifier.fillMaxSize().background(k.su)) { Column(Modifier.widthIn(max = 620.dp).fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(18.dp), Arrangement.spacedBy(12.dp)) { Testata("La tua voce", chiudi = ::finisci)
        if (i < 0) { listOf("Mettiti in un posto silenzioso, con il telefono a un palmo dalla bocca.", "Leggi la frase che vedi, con tono normale. Alcune sono pezzi di frase: “Tra”, “cento metri”.", "Quando smetti di parlare si ferma da solo e te la fa riascoltare.", "Se va bene vai avanti, altrimenti la rifai. Puoi smettere e continuare un altro giorno.").forEachIndexed { n, t -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { T("${n + 1}.", peso = Forte); T(t) } }
            T("Registra la tua voce, o quella di chi è d'accordo.", dim = 14.sp, col = k.tenue); T("Come si chiama questa voce", peso = Medio)
            BasicTextField(nome, { nome = it.take(30) }, Modifier.fillMaxWidth().border(2.dp, k.tenue, RoundedCornerShape(12.dp)).padding(14.dp), textStyle = TextStyle(k.testo, 18.sp, Medio, fontFamily = Overpass), singleLine = true, cursorBrush = SolidColor(k.primo))
            Bottone(if (fatte.isEmpty()) "Comincia" else "Continua", Modifier.fillMaxWidth()) { nome = nome.trim().ifEmpty { "La mia voce" }; i = F.indexOfFirst { it.k !in fatte }.coerceAtLeast(0) } }
        else { val f = F[i]; val g = F.filter { it.gruppo == f.gruppo }; val gia = f.k in fatte
            T("${f.gruppo}, ${g.indexOf(f) + 1} di ${g.size}. In tutto ${fatte.size} su ${F.size}.", dim = 14.sp, col = k.tenue)
            Box(Modifier.fillMaxWidth().height(8.dp).background(k.campo, RoundedCornerShape(4.dp))) { Box(Modifier.fillMaxWidth(fatte.size / F.size.toFloat()).height(8.dp).background(k.primo, RoundedCornerShape(4.dp))) }
            Box(Modifier.fillMaxWidth().heightIn(min = 120.dp), Alignment.Center) { T(f.testo, dim = 30.sp, peso = Forte) }
            Box(Modifier.fillMaxWidth().height(8.dp).background(k.campo, RoundedCornerShape(4.dp))) { Box(Modifier.fillMaxWidth((livello * 5).coerceIn(0.001f, 1f)).height(8.dp).background(k.ok, RoundedCornerShape(4.dp))) }
            T(detto.ifEmpty { if (va) "Si ferma da solo quando smetti di parlare." else if (gia) "Già registrata." else if (!f.base) "Questa è facoltativa: serve di rado." else "Tocca Registra e leggi la frase." }, dim = 15.sp, col = k.tenue)
            Bottone(if (va) "Parla adesso…" else if (gia) "Rifai" else "Registra", Modifier.fillMaxWidth(), !va) { if (va) p.basta() else { va = true; detto = ""; ambito.launch { val si = try { withContext(Dispatchers.IO) { p.registra("mia", nome, f.k) } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { m.avviso = e.message ?: "Il microfono non risponde"; false }; va = false; fatte = p.registrate("mia"); if (si) { detto = "Riascoltala. Se va bene vai avanti, altrimenti rifalla."; p.ascolta("mia", f.k) } else detto = "Non ti ho sentito bene. Riprova, un po' più vicino." } } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { if (i > 0) Gettone("Indietro", false) { if (!va) i-- }; if (gia) Gettone("Ascolta", false) { if (!va) p.ascolta("mia", f.k) }; Gettone(if (gia) "Avanti" else "Salta", gia) { if (!va) { val n = if (gia) (i + 1 until F.size).firstOrNull { F[it].k !in fatte } ?: (i + 1) else i + 1; if (n >= F.size) finisci() else i = n } } }
            Gettone("Finisci dopo", false) { finisci() } } } }
}
@Composable private fun PaginaVoci(m: Motore, chiudi: () -> Unit) = Pagina("Voce della guida", chiudi) { val k = LocalTinte.current; val v = m.voci; val o = m.memoria
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { v.rileggi() }
    Riga("Indicazioni a voce", "Svolte, limiti e autovelox", o.attiva("voce")) { o.imposta("voce", it) }
    if (v.problema.isNotEmpty() && o.pacchetto.isEmpty()) T(v.problema, col = k.terra)
    VociExtra(m)
    T("Voci del telefono", Modifier.padding(top = 6.dp), 19.sp, Forte); T("Dicono anche i nomi delle vie.", dim = 14.sp, col = k.tenue)
    if (v.motori.size > 1) { T("Motore vocale", peso = Medio); v.motori.forEach { (p, n) -> Scheda(n, if (p == v.motore) "In uso" else "Tocca per usarlo", p == v.motore, Modifier.fillMaxWidth()) { v.cambiaMotore(p) } } }
    T("Tocca una voce per ascoltarla e usarla.", dim = 14.sp, col = k.tenue)
    v.elenco.forEach { x -> Scheda(x.nome, if (x.pronta) x.nota else "Da scaricare", o.pacchetto.isEmpty() && x.id == v.scelta, Modifier.fillMaxWidth()) { if (x.pronta) v.scegli(x.id) else v.scarica() } }
    Bottone("Scarica altre voci italiane", Modifier.fillMaxWidth(), false) { if (!v.scarica()) m.avviso = "Cerca \"Sintesi vocale\" nelle impostazioni del telefono." }
    T("Velocità", Modifier.padding(top = 6.dp), peso = Medio); Slider(o.ritmoVoce.toFloat(), { o.ritmoVoce = it.toInt() }, valueRange = 70f..150f, onValueChangeFinished = { v.passo(); v.prova() })
    T("Tono", peso = Medio); Slider(o.tonoVoce.toFloat(), { o.tonoVoce = it.toInt() }, valueRange = 70f..130f, onValueChangeFinished = { v.passo(); v.prova() })
    T("Voci libere e gratuite", Modifier.padding(top = 6.dp), 19.sp, Forte)
    T("SherpaTTS è un'app gratuita e aperta con voci neurali scaricabili, anche italiane, che poi funzionano senza rete. Installala, scegli lì la voce italiana e torna qui: comparirà fra i motori vocali.", dim = 14.sp, col = k.tenue)
    Bottone("Apri SherpaTTS su F-Droid", Modifier.fillMaxWidth(), false) { if (!v.vociLibere()) m.avviso = "Non trovo un browser per aprire la pagina." }
}
