package it.navigatore.italia

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Il microfono: ascolta una frase sola con il riconoscimento vocale del telefono. Va usato dal filo principale. */
class Orecchio(private val app: Application) {
    /** Testo provvisorio mentre si ascolta; null quando non si ascolta. */
    var testo by mutableStateOf<String?>(null); private set
    private var r: SpeechRecognizer? = null
    /** In auto si ascolta dal microfono dell'auto, se il telefono lo permette; altrimenti da quello del telefono. */
    var sorgente: (() -> android.os.ParcelFileDescriptor?)? = null
    private var tubo: android.os.ParcelFileDescriptor? = null; private var sordo = 0
    val possibile get() = SpeechRecognizer.isRecognitionAvailable(app)
    fun basta() { testo = null; try { r?.cancel(); r?.destroy() } catch (e: Exception) { /* già chiuso */ }; r = null; try { tubo?.close() } catch (e: Exception) { /* già chiuso */ }; tubo = null }
    /** Una frase sola: il testo, oppure vuoto e il motivo. */
    suspend fun una(rete: Boolean): Pair<String, String> = kotlinx.coroutines.suspendCancellableCoroutine { c -> ascolta(rete, { if (c.isActive) c.resumeWith(Result.success("" to it)) }) { if (c.isActive) c.resumeWith(Result.success(it to "")) }; c.invokeOnCancellation { basta() } }
    fun ascolta(rete: Boolean, guasto: (String) -> Unit, fatto: (String) -> Unit) { basta(); if (!possibile) { guasto("manca"); return }
        val auto = if (android.os.Build.VERSION.SDK_INT >= 33 && sordo < 2) try { sorgente?.invoke() } catch (e: Exception) { null } else null; val x = SpeechRecognizer.createSpeechRecognizer(app); r = x; tubo = auto; testo = ""; var ultimo = ""
        fun prima(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim() ?: ""
        fun chiudi(f: () -> Unit) { if (r !== x) return; basta(); f() }
        x.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(b: Bundle?) { val t = prima(b); if (t.isNotEmpty() && r === x) { ultimo = t; testo = t } }
            override fun onResults(b: Bundle?) { val t = prima(b).ifEmpty { ultimo }; chiudi { if (t.isEmpty()) guasto("silenzio") else { if (auto != null) sordo = 0; fatto(t) } } }
            override fun onError(e: Int) { val t = ultimo; android.util.Log.i("navigatore", "microfono: errore $e${if (auto != null) ", in auto" else ""}"); if (auto != null && t.isEmpty()) sordo++ /* dopo due volte senza sentire niente si passa al microfono del telefono */; chiudi { if (t.isNotEmpty() && e != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) fatto(t) else guasto(when (e) { SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "permesso"; SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> "rete"; SpeechRecognizer.ERROR_AUDIO, SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "occupato"; else -> "silenzio" }) } }
            override fun onReadyForSpeech(b: Bundle?) {}; override fun onBeginningOfSpeech() {}; override fun onRmsChanged(v: Float) {}; override fun onBufferReceived(b: ByteArray?) {}; override fun onEndOfSpeech() {}; override fun onEvent(t: Int, b: Bundle?) {}
        })
        x.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, app.packageName).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !rete).apply { if (auto != null) putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, auto).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16_000) }) }
}

/** Il microfono dell'auto: quello che sente arriva al riconoscimento vocale del telefono, senza salvarlo da nessuna parte. */
internal class MicrofonoAuto(private val c: androidx.car.app.CarContext) {
    fun apri(): android.os.ParcelFileDescriptor? {
        if (c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) return null
        val am = c.getSystemService(android.media.AudioManager::class.java); val zitti = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE).setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build()).build()
        am.requestAudioFocus(zitti); val mic = androidx.car.app.media.CarAudioRecord.create(c); mic.startRecording(); val (legge, scrive) = android.os.ParcelFileDescriptor.createPipe()
        Thread({ val b = ByteArray(androidx.car.app.media.CarAudioRecord.AUDIO_CONTENT_BUFFER_SIZE); val fine = android.os.SystemClock.elapsedRealtime() + 20_000
            try { android.os.ParcelFileDescriptor.AutoCloseOutputStream(scrive).use { o -> while (android.os.SystemClock.elapsedRealtime() < fine) { val n = mic.read(b, 0, b.size); if (n < 0) break; if (n > 0) o.write(b, 0, n) } } } catch (e: Exception) { /* chi ascoltava ha finito e ha chiuso il tubo */ }
            try { mic.stopRecording() } catch (e: Exception) { /* già fermo */ }; am.abandonAudioFocusRequest(zitti) }, "microfono auto").start()
        return legge
    }
}
