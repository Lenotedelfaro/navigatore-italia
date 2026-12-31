package it.navigatore.italia

import android.app.Application
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Una voce italiana disponibile sul telefono. */
class VoceGuida(val id: String, val nome: String, val nota: String, val pronta: Boolean)

/** La voce della guida: usa qualunque motore vocale installato e ricorda quello preferito. */
class Voci(private val app: Application, private val m: Memoria) {
    private var tts: TextToSpeech? = null; private var ok = false
    private val am = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private fun richiesta(tipo: Int) = AudioFocusRequest.Builder(tipo).setAudioAttributes(attr).build()
    private val abbassa = richiesta(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK); private val pausa = richiesta(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT); private var presa: AudioFocusRequest? = null
    /** La musica si abbassa, va in pausa o resta com'è, secondo la scelta fatta nelle impostazioni. */
    private fun prendi() { val f = when (m.musica) { "uguale" -> null; "pausa" -> pausa; else -> abbassa }; if (f != presa) molla(); presa = f; f?.let { am.requestAudioFocus(it) } }
    private fun molla() { presa?.let { am.abandonAudioFocusRequest(it) }; presa = null }
    // voce e registrazioni usano lo stesso canale, così il volume si regola rispetto alla musica
    private val canale = am.generateAudioSessionId(); private val spinta: android.media.audiofx.LoudnessEnhancer? = try { android.media.audiofx.LoudnessEnhancer(canale) } catch (e: Exception) { null }
    private val volume get() = (m.forzaVoce / 100f).coerceIn(0.05f, 1f)
    private fun regola() { try { spinta?.setTargetGain(((m.forzaVoce - 100) * 10).coerceIn(0, 1000)); spinta?.enabled = m.forzaVoce > 100 } catch (e: Exception) { /* il telefono non lo permette: resta il volume normale */ } }
    val pacchetti = Pacchetti(app, attr, canale) { volume }

    // --- la musica delle altre app ---
    /** Vero se un lettore sta suonando; [musicaVista] resta vero dopo la pausa, per poterlo far ripartire. */
    var musicaAccesa by mutableStateOf(false); private set
    var musicaVista by mutableStateOf(false); private set
    private var toccataMusica = 0L; private var sentita = 0
    /** Da chiamare ogni tanto mentre si guarda la guida: mentre parla la voce non si capisce se suona altro. */
    fun guardaMusica() { if (tts?.isSpeaking == true || pacchetti.parla || SystemClock.elapsedRealtime() - toccataMusica < 1500) return; val si = am.isMusicActive; if (si && !musicaVista && ++sentita < 3) return; if (!si) sentita = 0; musicaAccesa = si; if (si) musicaVista = true } // un suono breve dell'app non è musica
    private fun tasto(k: Int) { for (a in listOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP)) am.dispatchMediaKeyEvent(android.view.KeyEvent(a, k)) }
    fun musica() { tasto(if (musicaAccesa) android.view.KeyEvent.KEYCODE_MEDIA_PAUSE else android.view.KeyEvent.KEYCODE_MEDIA_PLAY); musicaAccesa = !musicaAccesa; toccataMusica = SystemClock.elapsedRealtime() }
    fun brano(avanti: Boolean) { tasto(if (avanti) android.view.KeyEvent.KEYCODE_MEDIA_NEXT else android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS); musicaAccesa = true; toccataMusica = SystemClock.elapsedRealtime() }
    var elenco by mutableStateOf<List<VoceGuida>>(emptyList()); private set
    /** Motori vocali installati: pacchetto e nome. */
    var motori by mutableStateOf<List<Pair<String, String>>>(emptyList()); private set
    var motore by mutableStateOf(m.motoreVoce); private set
    var scelta by mutableStateOf(""); private set
    var problema by mutableStateOf(""); private set

    init { avvia() }

    fun avvia(quale: String = m.motoreVoce) {
        ok = false; tts?.shutdown(); val pacchetto = quale.takeIf { p -> p.isNotEmpty() && try { app.packageManager.getPackageInfo(p, 0); true } catch (e: Exception) { false } }
        tts = TextToSpeech(app, { s -> pronto(s == TextToSpeech.SUCCESS) }, pacchetto)
    }
    private fun pronto(si: Boolean) {
        val t = tts ?: return
        if (!si || t.setLanguage(Locale.ITALIAN) < TextToSpeech.LANG_AVAILABLE) { problema = "Manca una voce italiana: scaricala da qui sotto."; motori = try { t.engines.map { it.name to it.label } } catch (e: Exception) { emptyList() }; return }
        ok = true; problema = ""; t.setAudioAttributes(attr); motore = m.motoreVoce.ifEmpty { t.defaultEngine ?: "" }; motori = t.engines.map { it.name to it.label }
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { molla() }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { molla() }
        })
        rileggi()
        val v = italiane(); (v.find { it.name == m.voceScelta } ?: migliore(v))?.let { t.voice = it; scelta = it.name }
        passo()
    }
    private fun italiane(): List<Voice> = try { tts?.voices?.filter { it.locale.language in setOf("it", "ita") } ?: emptyList() } catch (e: Exception) { emptyList() }
    private fun manca(v: Voice) = TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in (v.features ?: emptySet<String>())
    /** Senza una scelta si prende la più naturale fra quelle che funzionano anche senza rete. */
    private fun migliore(l: List<Voice>) = l.filter { !manca(it) && !it.isNetworkConnectionRequired }.maxByOrNull { it.quality * 1000 - it.latency } ?: l.firstOrNull { !manca(it) }

    /** Rilegge l'elenco, per esempio dopo aver scaricato una voce. */
    fun rileggi() {
        val l = italiane().sortedWith(compareBy<Voice>({ manca(it) }, { it.isNetworkConnectionRequired }, { -it.quality }, { it.name })); val lettere = LinkedHashMap<String, Int>()
        elenco = l.map { v ->
            // la stessa voce può esserci in versione locale e in rete: si riconosce dal nome
            val base = v.name.removeSuffix("-local").removeSuffix("-network"); val n = lettere.getOrPut(base) { lettere.size + 1 }
            val q = when { v.quality >= Voice.QUALITY_VERY_HIGH -> "Qualità altissima"; v.quality >= Voice.QUALITY_HIGH -> "Qualità alta"; v.quality >= Voice.QUALITY_NORMAL -> "Qualità normale"; else -> "Qualità base" }
            VoceGuida(v.name, if (v.name.endsWith("-language") || v.name.equals("it-IT", true)) "Voce predefinita" else "Voce $n", listOf(q, if (v.isNetworkConnectionRequired) "serve internet" else "funziona senza rete").joinToString(", "), !manca(v))
        }
    }
    fun scegli(id: String) { val v = italiane().find { it.name == id } ?: return; tts?.voice = v; scelta = id; m.pacchetto = ""; m.voceScelta = id; m.motoreVoce = motore; prova() }
    fun cambiaMotore(p: String) { m.motoreVoce = p; m.voceScelta = ""; elenco = emptyList(); avvia(p) }
    fun passo() { tts?.setSpeechRate(m.ritmoVoce / 100f); tts?.setPitch(m.tonoVoce / 100f) }
    fun prova() { zitto(); di("Tra 300 metri, svolta a destra in Via Garibaldi.") }
    fun parla(t: String) { if (m.attiva("voce")) di(t) }
    /** Risposta a un comando: si dice anche con la voce della guida spenta. */
    fun rispondi(t: String) { zitto(); di(t) }
    private fun di(t: String) { regola(); if (m.pacchetto.isNotEmpty()) { prendi(); if (pacchetti.di(m.pacchetto, t) { molla() }) return }; if (!ok) return; prendi(); tts?.speak(t, TextToSpeech.QUEUE_ADD, android.os.Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume); putInt(TextToSpeech.Engine.KEY_PARAM_SESSION_ID, canale) }, "g${SystemClock.elapsedRealtime()}") }
    /** Vero mentre sta parlando. */
    val parlando get() = tts?.isSpeaking == true || pacchetti.parla
    fun zitto() { tts?.stop(); pacchetti.zitto(); molla() }
    fun usa(id: String) { m.pacchetto = id; prova() }
    fun chiudi() { tts?.shutdown() }

    /** Apre la pagina del motore vocale da cui si scaricano le altre voci. */
    fun scarica(): Boolean = apri(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage(motore.ifEmpty { null })) || apri(Intent("com.android.settings.TTS_SETTINGS"))
    fun vociLibere() = apri(Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/it/packages/org.woheller69.ttsengine/")))
    private fun apri(i: Intent) = try { app.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (e: Exception) { false }
}
