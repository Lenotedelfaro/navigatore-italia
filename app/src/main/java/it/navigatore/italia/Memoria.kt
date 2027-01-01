package it.navigatore.italia

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

data class Luogo(val nome: String, val dove: String, val lat: Double, val lon: Double, val tipo: String = "") { companion object {
    /** Un indirizzo arrivato da un'altra app, geo:44.49,11.34?q=...: il luogo, oppure le parole da cercare. */
    fun daGeo(u: android.net.Uri): Pair<Luogo?, String> { val s = android.net.Uri.decode(u.schemeSpecificPart).replace('+', ' '); val t = s.substringAfter("q=", ""); val n = Regex("(-?\\d+\\.?\\d*),\\s*(-?\\d+\\.?\\d*)"); val p = n.find(t.substringBefore('(')) ?: n.find(s.substringBefore('?')); val nome = Regex("\\((.+)\\)").find(t)?.groupValues?.get(1)
        val la = p?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0; val lo = p?.groupValues?.get(2)?.toDoubleOrNull() ?: 0.0; val si = (la != 0.0 || lo != 0.0) && la in -90.0..90.0 && lo in -180.0..180.0; return (if (si) Luogo(nome ?: "Posizione ricevuta", "", la, lo) else null) to (if (si) "" else t.substringBefore('&').trim()) } } }

data class Veicolo(val id: String, val nome: String, val nota: String, val lungo: Float)

val AUTO = listOf(
    Veicolo("citycar", "Citycar ibrida", "Mild hybrid, 5 porte", 3.7f),
    Veicolo("crossover", "Crossover rialzato", "Assetto alto, barre al tetto", 4.1f),
    Veicolo("utilitaria", "Utilitaria", "Tetto nero a contrasto", 4.06f),
    Veicolo("suv", "SUV 7 posti", "Spazioso, assetto alto", 4.8f),
    Veicolo("piccola4x4", "Piccola 4x4", "Adatta agli sterrati", 4.15f),
    Veicolo("compatta", "Berlina compatta", "Assetto basso, 5 porte", 4.35f),
)
val MOTO = Veicolo("moto", "Moto da viaggio", "Con borse laterali", 2.1f)
val PIEDI = Veicolo("piedi", "A piedi", "Camminatore con zaino", 1.1f)
val MIO = Veicolo("mio", "Il mio modello 3D", "File GLB importato", 4.2f)

/** Un luogo salvato: preferito, casa, lavoro o destinazione recente. Stesso formato della versione HTML. */
data class Voce(val n: String, val d: String, val a: Double, val o: Double, val t: String, val m: Long, val x: Boolean = false, val c: Int = 1) {
    val chiave get() = if (t == "casa" || t == "lavoro") t else java.lang.String.format(java.util.Locale.ROOT, "%s:%.4f,%.4f", t, a, o)
    fun luogo() = when (t) { "casa" -> Luogo("Casa", listOf(n, d).filter { it.isNotEmpty() }.joinToString(", "), a, o, t); "lavoro" -> Luogo("Lavoro", listOf(n, d).filter { it.isNotEmpty() }.joinToString(", "), a, o, t); else -> Luogo(n, d, a, o, t) }
    companion object {
        fun elenco(j: JSONArray?): List<Voce> = if (j == null) emptyList() else (0 until j.length()).mapNotNull { i -> j.optJSONObject(i)?.let { v -> val a = v.optDouble("a"); val o = v.optDouble("o"); if (a.isNaN() || o.isNaN()) null else Voce(v.optString("n"), v.optString("d"), a, o, v.optString("t", "recente"), v.optLong("m"), v.optBoolean("x"), v.optInt("c", 1)) } }
        fun scrivi(l: List<Voce>) = JSONArray().apply { l.forEach { v -> put(JSONObject().put("n", v.n).put("d", v.d).put("a", v.a).put("o", v.o).put("t", v.t).put("m", v.m).put("c", v.c).apply { if (v.x) put("x", true) }) } }
        /** Vince sempre la modifica più recente; le cancellazioni si ricordano per 90 giorni. */
        fun unisci(l: List<Voce>): List<Voce> {
            val m = HashMap<String, Voce>(); for (v in l) { val p = m[v.chiave]; if (p == null) m[v.chiave] = v else m[v.chiave] = (if (v.m > p.m) v else p).let { k -> if (k.x) k else k.copy(c = maxOf(v.c, p.c)) } }
            val vecchio = System.currentTimeMillis() - 90L * 86_400_000; var r = 0
            return m.values.filter { !it.x || it.m > vecchio }.sortedByDescending { it.m }.filter { it.t != "recente" || it.x || ++r <= 40 }
        }
    }
}

/** Preferenze salvate sul telefono. */
class Memoria(c: Context) {
    private val p = c.getSharedPreferences("navigatore", Context.MODE_PRIVATE)
    private fun put(k: String, v: Any) = p.edit().apply { when (v) { is Boolean -> putBoolean(k, v); is Int -> putInt(k, v); else -> putString(k, v.toString()) } }.apply()

    init { // dalla versione precedente: "automatico" e "notte" sono diventati impostazioni a parte
        when (p.getString("stile", "")) { "auto" -> p.edit().putString("stile", "giorno").apply(); "notte" -> p.edit().putString("stile", "giorno").putString("notte", "sempre").apply() }
    }
    private var _stile by mutableStateOf(p.getString("stile", "giorno")!!)
    var stile: String get() = _stile; set(v) { _stile = v; put("stile", v) }
    private var _notte by mutableStateOf(p.getString("notte", "tramonto")!!)
    /** tramonto, sempre, mai oppure orario. */
    var notte: String get() = _notte; set(v) { _notte = v; put("notte", v) }
    private var _da by mutableStateOf(p.getInt("notteDa", 20 * 60)); private var _a by mutableStateOf(p.getInt("notteA", 7 * 60))
    var notteDa: Int get() = _da; set(v) { _da = v; put("notteDa", v) }
    var notteA: Int get() = _a; set(v) { _a = v; put("notteA", v) }
    private var _vista by mutableStateOf(p.getString("vista", "dietro")!!)
    /** dietro, strada, cofano, ampia, alto oppure nord. */
    var vista: String get() = _vista; set(v) { _vista = v; put("vista", v) }
    private var _rete by mutableStateOf(p.getString("rete", "wifi")!!)
    /** Scaricamenti automatici: wifi, sempre oppure mai. */
    var rete: String get() = _rete; set(v) { _rete = v; put("rete", v) }
    private var _nomeP by mutableStateOf(p.getString("profiloNome", "")!!)
    /** Nome della persona, come lo dà Google. */
    var profilo: String get() = _nomeP; set(v) { _nomeP = v; put("profiloNome", v) }
    var motoreVoce: String get() = p.getString("motoreVoce", "")!!; set(v) { put("motoreVoce", v) }
    private var _pacchetto by mutableStateOf(p.getString("pacchettoVoce", "")!!); private var _musica by mutableStateOf(p.getString("musica", null) ?: DalSito.scelta("musica", "abbassa", "uguale", "pausa")); private var _schermo by mutableStateOf(p.getString("schermo", null) ?: DalSito.scelta("schermo", "guida", "sempre", "mai"))
    /** Pacchetto vocale in uso, vuoto per le voci del telefono. */
    var pacchetto: String get() = _pacchetto; set(v) { _pacchetto = v; put("pacchettoVoce", v) }
    /** Che cosa fa la musica mentre la guida parla: abbassa, uguale oppure pausa. */
    var musica: String get() = _musica; set(v) { _musica = v; put("musica", v) }
    /** Quando lo schermo resta acceso: guida, sempre oppure mai. */
    var schermo: String get() = _schermo; set(v) { _schermo = v; put("schermo", v) }
    var voceScelta: String get() = p.getString("voceScelta", "")!!; set(v) { put("voceScelta", v) }
    private var _ritmo by mutableStateOf(p.getInt("ritmoVoce", 100)); private var _tono by mutableStateOf(p.getInt("tonoVoce", 100))
    private var _forza by mutableStateOf(p.getInt("forzaVoce", 100))
    /** Volume della voce rispetto alla musica, in percentuale: 100 è lo stesso livello, sopra è più forte. */
    var forzaVoce: Int get() = _forza; set(v) { _forza = v; put("forzaVoce", v) }
    var ritmoVoce: Int get() = _ritmo; set(v) { _ritmo = v; put("ritmoVoce", v) }
    var tonoVoce: Int get() = _tono; set(v) { _tono = v; put("tonoVoce", v) }
    private var _base by mutableStateOf(p.getString("chiaveSito", "")!!)
    /** Chiave del traffico messa a disposizione dal sito, se la persona non ne ha una sua. */
    var chiaveSito: String get() = _base; set(v) { _base = v; put("chiaveSito", v) }
    /** Vince la chiave del sito: una scritta a mano in passato potrebbe essere sbagliata. */
    private var _autore by mutableStateOf(p.getString("autore", "")!!)
    /** Il nome in fondo al menu, letto dal sito. */
    var autore: String get() = _autore; set(v) { _autore = v; put("autore", v) }
    val tomtom: String get() = chiaveSito.ifEmpty { chiave }
    val traffico: String get() = if (attiva("traffico")) tomtom else ""
    private var _conto by mutableStateOf(p.getString("conto", "")!!)
    var conto: String get() = _conto; set(v) { _conto = v; put("conto", v) }
    private var _carb by mutableStateOf(p.getInt("carburante", 0))
    /** Il carburante dell'auto: 0 benzina, 1 diesel, 2 GPL, 3 metano. */
    var carburante: Int get() = _carb; set(v) { _carb = v; put("carburante", v) }
    private var _conta by mutableStateOf(p.getString("conta", null) ?: DalSito.scelta("conta", "equilibrio", "tempo", "spesa")); private var _palazzi by mutableStateOf(p.getString("palazzi", null) ?: DalSito.scelta("palazzi", "auto", "sempre", "mai")); private var _curve by mutableStateOf(p.getString("curve", null) ?: DalSito.scelta("curve", "normale", "tornanti", "spenti"))
    /** Che cosa conta di più nella scelta della strada: tempo, equilibrio oppure spesa. */
    var conta: String get() = _conta; set(v) { _conta = v; put("conta", v) }
    /** Palazzi 3D e satellite in viaggio: auto (solo in città), sempre oppure mai. */
    var palazzi: String get() = _palazzi; set(v) { _palazzi = v; put("palazzi", v) }
    /** Avvisi per curve e discese: normale, tornanti oppure spenti. */
    var curve: String get() = _curve; set(v) { _curve = v; put("curve", v) }
    /** Il viaggio in corso, per riprenderlo se il telefono chiude l'app; vuoto se non ce n'è. */
    /** Di chi sono i dati di questo telefono: l'email dell'ultimo account Google usato qui. Resta anche dopo l'uscita. */
    var datiDi: String get() = p.getString("datiDi", "")!!; set(v) { put("datiDi", v) }
    var riprendi: String get() = p.getString("riprendi", "")!!; set(v) { put("riprendi", v) }
    private var _batt by mutableStateOf(p.getString("batteria", "auto")!!)
    /** Risparmio di batteria: auto, sempre oppure mai. */
    var batteria: String get() = _batt; set(v) { _batt = v; put("batteria", v) }
    private var _modo by mutableStateOf(p.getString("modo", "auto")!!)
    var modo: String get() = _modo; set(v) { _modo = v; put("modo", v) }
    private var _auto by mutableStateOf(p.getString("auto", "citycar")!!)
    var auto: String get() = _auto; set(v) { _auto = v; put("auto", v) }
    private var _colori by mutableStateOf(p.getString("colori", "{}")!!)
    fun colore(id: String): Int = JSONObject(_colori).optInt(id, when (id) { "moto" -> 0xFFC92F1F.toInt(); "piedi" -> 0xFFE2542C.toInt(); else -> 0xFF8FB7BD.toInt() })
    fun colora(id: String, c: Int) { _colori = JSONObject(_colori).put(id, c).toString(); put("colori", _colori) }
    private var _nomi by mutableStateOf(p.getString("nomi", "{}")!!)
    fun nome(v: Veicolo): String = JSONObject(_nomi).optString(v.id).ifBlank { v.nome }
    fun rinomina(id: String, n: String) { _nomi = JSONObject(_nomi).put(id, n.trim()).toString(); put("nomi", _nomi) }
    private var _giro by mutableStateOf(p.getInt("giro", 0))
    /** Quarti di giro applicati al modello importato. */
    var giro: Int get() = _giro; set(v) { _giro = v % 4; put("giro", v % 4) }

    private var _opz by mutableStateOf(p.getString("opzioni", """{"ztl":true,"limiti":true,"meteo":true,"velox":true,"voce":true}""")!!)
    private var opzDi = ""; private var opz = JSONObject()
    /** Si chiede molte volte al secondo: il testo si legge solo quando cambia. */
    @Synchronized fun attiva(k: String): Boolean { val t = _opz; if (t != opzDi) { opz = JSONObject(t); opzDi = t }; return opz.optBoolean(k, k.startsWith("utile-") || k == "suono-velox" || k == "avviso-versioni" || k == "avviso-amici" || k == "traffico" || k == "condividi-sempre" || k == "sensori" || k == "sottofondo") }
    fun imposta(k: String, v: Boolean) { _opz = JSONObject(_opz).put(k, v).toString(); put("opzioni", _opz) }
    private var _chiuse by mutableStateOf(p.getString("chiuse", "[]")!!)
    /** Tratti dove la persona ha detto che non si passa: nome e sei coordinate, mezzo, inizio e fine. */
    var chiuse: List<Pair<String, DoubleArray>> get() = JSONArray(_chiuse).let { a -> List(a.length()) { i -> val o = a.getJSONObject(i); val c = o.getJSONArray("c"); o.optString("n") to DoubleArray(6) { c.getDouble(it) } } }
        set(v) { _chiuse = JSONArray(v.takeLast(200).map { (n, c) -> JSONObject().put("n", n).put("c", JSONArray(c.toList())) }).toString(); put("chiuse", _chiuse) }
    private var _sterrate by mutableStateOf(p.getInt("sterrate", 0))
    var sterrate: Int get() = _sterrate; set(v) { _sterrate = v; put("sterrate", v) }
    private var _chiave by mutableStateOf(p.getString("chiave", "")!!)
    var chiave: String get() = _chiave; set(v) { _chiave = v.trim(); put("chiave", v.trim()) }

    private var _luoghi by mutableStateOf(Voce.unisci(Voce.elenco(JSONArray(p.getString("luoghi", null) ?: "[]")) + if (p.contains("luoghi")) emptyList() else JSONArray(p.getString("recenti", "[]")).let { a -> List(a.length()) { i -> leggi(a.getJSONObject(i)).let { Voce(it.nome, it.dove, it.lat, it.lon, "recente", System.currentTimeMillis() - i) } } }))
    /** Tutto, comprese le cancellazioni da sincronizzare. */
    var luoghi: List<Voce> get() = _luoghi; set(v) { _luoghi = Voce.unisci(v); put("luoghi", Voce.scrivi(_luoghi)) }
    val preferiti: List<Voce> get() = _luoghi.filter { !it.x && it.t != "recente" }.sortedBy { listOf("casa", "lavoro").indexOf(it.t).let { k -> if (k < 0) 2 else k } }
    val recenti: List<Voce> get() = _luoghi.filter { !it.x && it.t == "recente" }.take(12)
    /** Le destinazioni in cui si è andati almeno tre volte. */
    val ricorrenti: List<Voce> get() = _luoghi.filter { !it.x && it.c >= 3 && (it.t == "recente" || it.t == "casa" || it.t == "lavoro") }.sortedByDescending { it.c }.take(12)
    fun salva(l: Luogo, tipo: String) { val v = Voce(l.nome, l.dove, l.lat, l.lon, tipo, System.currentTimeMillis()); luoghi = _luoghi + v.copy(c = 1 + (_luoghi.find { it.chiave == v.chiave && !it.x }?.c ?: 0)) }
    fun togli(v: Voce) { luoghi = _luoghi + v.copy(m = System.currentTimeMillis(), x = true) }
    fun ricorda(l: Luogo) { if (l.tipo == "casa" || l.tipo == "lavoro") _luoghi.find { it.t == l.tipo && !it.x }?.let { v -> luoghi = _luoghi + v.copy(c = v.c + 1, m = System.currentTimeMillis()) } else salva(l, "recente") }
    private var _sosta by mutableStateOf(p.getString("sosta", "")!!)
    var sosta: Luogo? get() = if (_sosta.isEmpty()) null else leggi(JSONObject(_sosta)); set(v) { _sosta = v?.let { scrivi(it).toString() } ?: ""; put("sosta", _sosta) }

    private fun scrivi(l: Luogo) = JSONObject().put("n", l.nome).put("d", l.dove).put("a", l.lat).put("o", l.lon)
    private fun leggi(o: JSONObject) = Luogo(o.getString("n"), o.optString("d"), o.getDouble("a"), o.getDouble("o"))
}
