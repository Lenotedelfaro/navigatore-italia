package it.navigatore.italia

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

data class Luogo(val nome: String, val dove: String, val lat: Double, val lon: Double, val tipo: String = "")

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

/** Preferenze salvate sul telefono. */
class Memoria(c: Context) {
    private val p = c.getSharedPreferences("navigatore", Context.MODE_PRIVATE)
    private fun put(k: String, v: Any) = p.edit().apply { when (v) { is Boolean -> putBoolean(k, v); is Int -> putInt(k, v); else -> putString(k, v.toString()) } }.apply()

    private var _stile by mutableStateOf(p.getString("stile", "auto")!!)
    var stile: String get() = _stile; set(v) { _stile = v; put("stile", v) }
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
    fun attiva(k: String): Boolean = JSONObject(_opz).optBoolean(k, false)
    fun imposta(k: String, v: Boolean) { _opz = JSONObject(_opz).put(k, v).toString(); put("opzioni", _opz) }
    private var _sterrate by mutableStateOf(p.getInt("sterrate", 0))
    var sterrate: Int get() = _sterrate; set(v) { _sterrate = v; put("sterrate", v) }
    private var _chiave by mutableStateOf(p.getString("chiave", "")!!)
    var chiave: String get() = _chiave; set(v) { _chiave = v.trim(); put("chiave", v.trim()) }

    private var _recenti by mutableStateOf(p.getString("recenti", "[]")!!)
    val recenti: List<Luogo> get() = JSONArray(_recenti).let { a -> List(a.length()) { leggi(a.getJSONObject(it)) } }
    fun ricorda(l: Luogo) {
        val n = (listOf(l) + recenti.filter { it.nome != l.nome }).take(8)
        _recenti = JSONArray(n.map(::scrivi)).toString(); put("recenti", _recenti)
    }
    private var _sosta by mutableStateOf(p.getString("sosta", "")!!)
    var sosta: Luogo? get() = if (_sosta.isEmpty()) null else leggi(JSONObject(_sosta)); set(v) { _sosta = v?.let { scrivi(it).toString() } ?: ""; put("sosta", _sosta) }

    private fun scrivi(l: Luogo) = JSONObject().put("n", l.nome).put("d", l.dove).put("a", l.lat).put("o", l.lon)
    private fun leggi(o: JSONObject) = Luogo(o.getString("n"), o.optString("d"), o.getDouble("a"), o.getDouble("o"))
}
