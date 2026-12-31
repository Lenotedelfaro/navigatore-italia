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
    val possibile get() = SpeechRecognizer.isRecognitionAvailable(app)
    fun basta() { testo = null; try { r?.cancel(); r?.destroy() } catch (e: Exception) { /* già chiuso */ }; r = null }
    /** Una frase sola: il testo, oppure vuoto e il motivo. */
    suspend fun una(rete: Boolean): Pair<String, String> = kotlinx.coroutines.suspendCancellableCoroutine { c -> ascolta(rete, { if (c.isActive) c.resumeWith(Result.success("" to it)) }) { if (c.isActive) c.resumeWith(Result.success(it to "")) }; c.invokeOnCancellation { basta() } }
    fun ascolta(rete: Boolean, guasto: (String) -> Unit, fatto: (String) -> Unit) { basta(); if (!possibile) { guasto("manca"); return }
        val x = SpeechRecognizer.createSpeechRecognizer(app); r = x; testo = ""; var ultimo = ""
        fun prima(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim() ?: ""
        fun chiudi(f: () -> Unit) { if (r !== x) return; basta(); f() }
        x.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(b: Bundle?) { val t = prima(b); if (t.isNotEmpty() && r === x) { ultimo = t; testo = t } }
            override fun onResults(b: Bundle?) { val t = prima(b).ifEmpty { ultimo }; chiudi { if (t.isEmpty()) guasto("silenzio") else fatto(t) } }
            override fun onError(e: Int) { val t = ultimo; android.util.Log.i("navigatore", "microfono: errore $e"); chiudi { if (t.isNotEmpty() && e != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) fatto(t) else guasto(when (e) { SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "permesso"; SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> "rete"; SpeechRecognizer.ERROR_AUDIO, SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "occupato"; else -> "silenzio" }) } }
            override fun onReadyForSpeech(b: Bundle?) {}; override fun onBeginningOfSpeech() {}; override fun onRmsChanged(v: Float) {}; override fun onBufferReceived(b: ByteArray?) {}; override fun onEndOfSpeech() {}; override fun onEvent(t: Int, b: Bundle?) {}
        })
        x.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, app.packageName).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !rete)) }
}
