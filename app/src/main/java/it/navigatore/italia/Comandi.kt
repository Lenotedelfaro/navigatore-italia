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

/** Un comando capito: [az] che cosa fare, [a] dove o che cosa cercare, [k] categoria o mezzo. */
data class Comando(val az: String, val a: String = "", val k: String = "", val si: Boolean = false, val d: Int = 0)

/** Comandi a voce: dal testo riconosciuto a che cosa fare. Stesse regole della pagina web (comandi.js), provate con tools/comandi.json. */
object Comandi {
    val ESEMPI = listOf("Portami a casa", "Portami a Benevento, via Roma", "Cerca un benzinaio", "Quanto manca?", "Dove sono?", "Segnala autovelox", "Qui non si passa", "Ferma il percorso")
    private val VICINI = listOf("benzinai" to "benzinai|benzinaio|distributore|distributori|benzina|gasolio|diesel|carburante|rifornimento|fare benzina|fare rifornimento", "farmacie" to "farmacia|farmacie", "bar" to "bar|caffe|un caffe", "pizzerie" to "pizzeria|pizzerie|pizza", "ristoranti" to "ristorante|ristoranti|mangiare|trattoria", "commerciali" to "centro commerciale|centri commerciali", "parcheggi" to "parcheggio|parcheggi|parcheggiare", "tabacchi" to "tabacchi|tabaccaio|tabaccheria|tabaccherie|sigarette", "stazioni" to "stazione|stazioni|stazione dei treni|stazione ferroviaria|treno", "fermate" to "fermata|fermate|fermata dell autobus|fermata autobus|fermata del pullman|autobus|pullman", "negozi" to "negozio|negozi", "ricarica" to "colonnina|colonnine|ricarica|ricaricare|colonnina di ricarica").map { it.first to Regex(it.second) }
    private const val ART = "(?:(?:il|lo|la|l|i|gli|le|un|uno|una|del|della|dei|delle|qualche|di|per)\\s+)*"
    private val VAI = Regex("(?:portami|portaci|vai|andiamo|naviga|guidami|accompagnami|voglio andare|vorrei andare|devo andare|dobbiamo andare|fammi andare|imposta (?:la )?destinazione|destinazione|percorso|strada|indicazioni|come (?:arrivo|si arriva))\\s+(?:(?:a|ad|al|allo|alla|all|ai|agli|alle|in|nel|nello|nella|nell|verso|da|dal|dallo|dalla|dall|per|fino)\\s+)*(?:(?:il|lo|la|l)\\s+)?(.+)")
    private val CERCA = Regex("(?:cerca|cercami|cerchiamo|trova|trovami|mostrami|fammi vedere|dov e|dove si trova|dove sta|dove c e|c e|ho bisogno di|mi serve|voglio|vorrei|devo)\\s+(.+)")
    private val CONTORNO = Regex("\\s*\\b(?:piu vicin[oaie]|qui vicino|vicin[oaie](?: a me)?|qui intorno|nei dintorni|in zona|nelle vicinanze|qui|apert[oaie]|di turno|adesso|ora)\\b")
    private val FERMA = Regex("(?:ferma|fermati|fermiamoci|termina|interrompi|annulla|stop|basta|chiudi|finisci|esci)(?: (?:il|la|lo|l|questo|questa|dal|dalla))?(?: (?:percorso|navigazione|guida|viaggio|itinerario|navigatore))?")
    private val PARTI = Regex("(?:parti|partiamo|si parte|avvia|avviamo|inizia|iniziamo|comincia|andiamo|via|vai)(?: (?:ora|adesso|subito))?(?: (?:il|la|l))?(?: (?:percorso|navigazione|guida|viaggio|itinerario))?")
    private val DOVE = Regex("(?:dove (?:sono|siamo|mi trovo|ci troviamo)|(?:in )?che (?:via|strada|paese) (?:e|sono|siamo|e questa)|in (?:che|quale) (?:via|strada|paese) (?:sono|siamo|mi trovo)|come si chiama (?:questa|la) (?:via|strada))(?: (?:qui|adesso|ora))?")
    private val QUANTO = Regex("(?:quanto (?:manca|ci vuole|ci metto|ci mettiamo|tempo|e lontano)|a che ora (?:arrivo|arriviamo|si arriva)|quando (?:arrivo|arriviamo|si arriva)|quanti chilometri)\\b.*")
    private val MEZZO = Regex("(?:(?:vado|andiamo|passa|metti|modalita|continuo|proseguo|prosegui)(?: a)? )?(a piedi|piedi|in moto|moto|in auto|auto|in macchina|macchina)")
    private fun vicino(t: String): String? { val s = t.replace(CONTORNO, "").replace(Regex("^$ART"), "").trim(); return VICINI.firstOrNull { it.second.matches(s) }?.first }
    /** Quello che non è un comando si cerca come luogo. */
    fun capisci(testo: String): Comando {
        val t = Attivita.piatto(testo).trim().replace(Regex("^(?:ehi |ok |ciao )?(?:partiora|parti ora) (?=\\S)"), "").replace(Regex("^(?:per favore|puoi|potresti)\\s+|\\s+(?:per favore|grazie)$"), "")
        fun e(r: String): Boolean = Regex(r).matches(t)
        fun c(r: String): Boolean = Regex(r).containsMatchIn(t)
        if (t.isEmpty()) return Comando("niente")
        if (e("aiuto|comandi|che comandi|(?:che )?(?:cosa|che cosa) (?:posso|devo) dire|quali comandi.*")) return Comando("aiuto")
        if (FERMA.matches(t)) return Comando("ferma"); if (PARTI.matches(t)) return Comando("parti")
        if (e("muto|silenzio|zitt[oa]|non parlare(?: piu)?|(?:togli|spegni|disattiva|leva)(?: la| l)? (?:voce|audio)")) return Comando("voce", si = false)
        if (e("parla|torna a parlare|(?:metti|accendi|attiva|riattiva|rimetti)(?: la| l)? (?:voce|audio)")) return Comando("voce", si = true)
        if (DOVE.matches(t)) return Comando("dove"); if (QUANTO.matches(t)) return Comando("quanto")
        if (c("\\b(?:non si passa|(?:strada|via) (?:e )?(?:chiusa|interrotta|bloccata|sbarrata))\\b")) return Comando("chiusa")
        if (c("\\b(?:autovelox|velox|telelaser)\\b") && !c("^(?:cerca|trova|dove)")) return Comando("velox")
        MEZZO.matchEntire(t)?.let { val x = it.groupValues[1]; return Comando("mezzo", k = if ("piedi" in x) "piedi" else if ("moto" in x) "moto" else "auto") }
        if (e("avvicina(?:ti)?|ingrandisci|zoom avanti|piu (?:vicino|grande)")) return Comando("zoom", d = 1)
        if (e("allontana(?:ti)?|rimpicciolisci|zoom indietro|piu (?:lontano|piccolo)")) return Comando("zoom", d = -1)
        VAI.matchEntire(t)?.let { val x = it.groupValues[1].trim(); vicino(x)?.let { k -> return Comando("vicini", k = k, si = true) }; return Comando("vai", if (Regex("casa(?: mia)?").matches(x)) "casa" else if (x in setOf("lavoro", "ufficio", "lavorare")) "lavoro" else x) }
        CERCA.matchEntire(t)?.let { val x = it.groupValues[1].replace(Regex("^$ART"), "").trim(); val k = vicino(x); return if (k != null) Comando("vicini", k = k) else Comando("cerca", x) }
        if (e("(?:a )?casa(?: mia)?")) return Comando("vai", "casa"); if (e("(?:al )?lavoro")) return Comando("vai", "lavoro")
        val k = vicino(t); return if (k != null) Comando("vicini", k = k) else Comando("cerca", t)
    }
}

/** Il microfono: ascolta una frase sola con il riconoscimento vocale del telefono. Va usato dal filo principale. */
class Orecchio(private val app: Application) {
    /** Testo provvisorio mentre si ascolta; null quando non si ascolta. */
    var testo by mutableStateOf<String?>(null); private set
    private var r: SpeechRecognizer? = null
    val possibile get() = SpeechRecognizer.isRecognitionAvailable(app)
    fun basta() { testo = null; try { r?.cancel(); r?.destroy() } catch (e: Exception) { /* già chiuso */ }; r = null }
    fun ascolta(rete: Boolean, guasto: (String) -> Unit, fatto: (String) -> Unit) { basta(); if (!possibile) { guasto("Su questo telefono manca il riconoscimento della voce: installa l'app Google."); return }
        val x = SpeechRecognizer.createSpeechRecognizer(app); r = x; testo = ""; var ultimo = ""
        fun prima(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim() ?: ""
        fun chiudi(f: () -> Unit) { if (r !== x) return; basta(); f() }
        x.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(b: Bundle?) { val t = prima(b); if (t.isNotEmpty() && r === x) { ultimo = t; testo = t } }
            override fun onResults(b: Bundle?) { val t = prima(b).ifEmpty { ultimo }; chiudi { if (t.isEmpty()) guasto("Non ho sentito niente. Riprova.") else fatto(t) } }
            override fun onError(e: Int) { val t = ultimo; android.util.Log.i("navigatore", "microfono: errore $e"); chiudi { if (t.isNotEmpty() && e != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) fatto(t) else guasto(when (e) { SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Serve il permesso per il microfono."; SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> "Per i comandi a voce serve internet, oppure l'italiano scaricato nel riconoscimento vocale di Google."; SpeechRecognizer.ERROR_AUDIO, SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Il microfono è occupato. Riprova."; else -> "Non ho sentito niente. Riprova." }) } }
            override fun onReadyForSpeech(b: Bundle?) {}; override fun onBeginningOfSpeech() {}; override fun onRmsChanged(v: Float) {}; override fun onBufferReceived(b: ByteArray?) {}; override fun onEndOfSpeech() {}; override fun onEvent(t: Int, b: Bundle?) {}
        })
        x.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, app.packageName).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !rete)) }
}
