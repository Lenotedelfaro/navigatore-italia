package it.navigatore.italia

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.navigatore.core.Http
import it.navigatore.core.PmTiles
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** Una zona scaricabile: mappa, indice dei luoghi e file stradali. */
data class Zona(val id: String, val nome: String, val regioni: String, val strade: List<String>, val bbox: DoubleArray)

val ZONE = listOf(
    Zona("nord-ovest", "Nord-ovest", "Piemonte, Valle d'Aosta, Liguria, Lombardia", listOf("E5_N40", "E5_N45", "E10_N45", "E10_N40"), doubleArrayOf(6.6, 43.7, 11.5, 46.7)),
    Zona("nord-est", "Nord-est", "Veneto, Trentino-Alto Adige, Friuli, Emilia-Romagna", listOf("E5_N40", "E10_N40", "E10_N45", "E5_N45"), doubleArrayOf(9.1, 43.7, 14.0, 47.2)),
    Zona("centro", "Centro", "Toscana, Umbria, Marche, Lazio", listOf("E5_N40", "E10_N40"), doubleArrayOf(9.6, 40.7, 14.1, 44.6)),
    Zona("sud", "Sud", "Abruzzo, Molise, Campania, Puglia, Basilicata, Calabria", listOf("E10_N40", "E15_N40", "E15_N35"), doubleArrayOf(13.0, 37.8, 18.6, 42.9)),
    Zona("isole", "Isole", "Sicilia, Sardegna", listOf("E5_N35", "E5_N40", "E10_N35", "E15_N35", "E15_N40"), doubleArrayOf(8.0, 35.4, 15.8, 41.4)),
)

data class StatoZona(val pronta: Boolean = false, val inCorso: Boolean = false, val fatto: Long = 0, val totale: Long = 0, val mb: Long = 0, val errore: String = "")

class Zone(private val c: Context) {
    val cartella: File = (c.getExternalFilesDir("mappe") ?: File(c.filesDir, "mappe")).apply { mkdirs() }
    private val dm = c.getSystemService(DownloadManager::class.java)
    private val p = c.getSharedPreferences("scaricamenti", Context.MODE_PRIVATE)
    /** Per ogni file, la data della mappa scaricata. */
    private val date = c.getSharedPreferences("date_mappe", Context.MODE_PRIVATE)
    var dataCatalogo by mutableStateOf(""); private set
    var stati by mutableStateOf<Map<String, StatoZona>>(emptyMap()); private set
    /** Dimensioni in byte pubblicate con le mappe; vuoto finché non arrivano. */
    var catalogo by mutableStateOf<Map<String, Long>>(emptyMap()); private set
    var messaggio by mutableStateOf("")
    /** Cambia quando la mappa va ricaricata. */
    var versione by mutableStateOf(0); private set

    /** Le mappe stanno in un deposito pubblico a parte; quello vecchio resta come riserva. */
    private val sedi = listOf("https://github.com/Lenotedelfaro/navigatore-mappe/releases/download/mappe/", "https://github.com/${BuildConfig.DEPOSITO}/releases/download/mappe/")
    private var base = sedi[c.getSharedPreferences("date_mappe", Context.MODE_PRIVATE).getInt("sede", 1)]
    private fun nomi(z: Zona) = listOf("${z.id}.pmtiles", "${z.id}.db") + z.strade.map { "$it.rd5" }
    private fun url(n: String) = if (n.endsWith(".rd5")) "https://brouter.de/brouter/segments4/$n" else base + n
    private fun pronto(n: String) = File(cartella, n).length() > 0

    /** I codici delle zone salvate per intero. */
    fun scaricate(): List<String> = ZONE.filter { pronto("${it.id}.pmtiles") && pronto("${it.id}.db") }.map { it.id }.sorted()
    fun mappe(): List<File> = cartella.listFiles { f -> f.name.endsWith(".pmtiles") && f.length() > 1000 }?.sortedBy { it.name } ?: emptyList()
    /** Riquadri delle zone con la mappa sul telefono: ovest, sud, est, nord. */
    fun salvate(): List<DoubleArray> = ZONE.filter { pronto("${it.id}.pmtiles") }.map { it.bbox }
    fun indici(): List<File> = cartella.listFiles { f -> f.name.endsWith(".db") && f.length() > 1000 }?.sortedBy { it.name } ?: emptyList()

    /** Chiamata lenta: legge dalla rete le dimensioni delle mappe. */
    fun aggiornaCatalogo() {
        try {
            val j = JSONObject(try { Http.get(sedi[0] + "indice.json", 12000).also { base = sedi[0]; date.edit().putInt("sede", 0).apply() } } catch (e: IOException) { Http.get(sedi[1] + "indice.json", 12000).also { base = sedi[1]; date.edit().putInt("sede", 1).apply() } }); val o = j.getJSONObject("file"); dataCatalogo = j.optString("data")
            catalogo = o.keys().asSequence().associateWith { o.getLong(it) }
            messaggio = ""
        } catch (e: IOException) {
            messaggio = if (e.message?.contains("404") == true) "Le mappe non sono disponibili in questo momento. Riprova più tardi oppure importale da file." else "Collegati a internet per scaricare le mappe."
        } catch (e: Exception) { messaggio = "Elenco delle mappe non leggibile." }
    }

    fun peso(z: Zona): Long = nomi(z).filter { !pronto(it) }.sumOf { catalogo[it] ?: 0L }

    /** Vera se sul sito c'è una mappa più recente di quella salvata. */
    fun vecchia(z: Zona): Boolean = dataCatalogo.isNotEmpty() && listOf("${z.id}.pmtiles", "${z.id}.db").all(::pronto) && listOf("${z.id}.pmtiles", "${z.id}.db").any { n -> val d = date.getString(n, null); if (d != null) d != dataCatalogo else catalogo[n]?.let { it != File(cartella, n).length() } == true }

    /** Scarica di nuovo la zona: la mappa attuale resta in uso finché la nuova non è completa. */
    fun rinnova(z: Zona, ancheDati: Boolean) = scarica(z, ancheDati, true)

    /** Controllo periodico: aggiorna le mappe salvate e, se richiesto, scarica la zona in cui ci si trova. */
    fun daControllare() = System.currentTimeMillis() - date.getLong("controllo", 0) > 12 * 3600_000L
    fun automatico(ancheDati: Boolean, qui: Pair<Double, Double>?) {
        if (dataCatalogo.isEmpty()) return
        date.edit().putLong("controllo", System.currentTimeMillis()).apply()
        for (z in ZONE) if (vecchia(z) && nomi(z).none { p.contains(it) }) rinnova(z, ancheDati)
        if (qui != null) { val (la, lo) = qui; fun dentro(z: Zona) = lo > z.bbox[0] && la > z.bbox[1] && lo < z.bbox[2] && la < z.bbox[3]
            // le zone si sovrappongono ai bordi: basta che una di quelle che contengono il punto sia salvata
            val t = ZONE.filter(::dentro); if (t.isNotEmpty() && t.none { z -> pronto("${z.id}.pmtiles") || p.contains("${z.id}.pmtiles") }) scarica(t.minBy { z -> Math.hypot(la - (z.bbox[1] + z.bbox[3]) / 2, lo - (z.bbox[0] + z.bbox[2]) / 2) }, ancheDati) }
    }

    fun scarica(z: Zona, ancheDati: Boolean = true, tutto: Boolean = false) {
        val e = p.edit(); val d = date.edit()
        for (n in nomi(z)) {
            if ((pronto(n) && !tutto) || p.contains(n)) continue
            File(cartella, "$n.parte").delete()
            val r = DownloadManager.Request(Uri.parse(url(n))).setTitle("${z.nome}: $n").setDescription("PartiOra")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE).setDestinationInExternalFilesDir(c, "mappe", "$n.parte")
            r.setAllowedOverMetered(ancheDati); d.putString("in:$n", dataCatalogo)
            e.putLong(n, dm.enqueue(r))
        }
        e.apply(); d.apply(); aggiorna()
    }

    fun annulla(z: Zona) {
        val e = p.edit()
        for (n in nomi(z)) p.getLong(n, -1).takeIf { it >= 0 }?.let { dm.remove(it); e.remove(n) }
        e.apply(); aggiorna()
    }

    fun elimina(z: Zona) {
        annulla(z)
        listOf("${z.id}.pmtiles", "${z.id}.db").forEach { File(cartella, it).delete(); date.edit().remove(it).apply() }
        val servono = ZONE.filter { it.id != z.id && File(cartella, "${it.id}.pmtiles").exists() }.flatMap { it.strade }.toSet()
        z.strade.filter { it !in servono }.forEach { File(cartella, "$it.rd5").delete() }
        versione++; aggiorna()
    }

    /** Controlla gli scaricamenti e mette al loro posto i file completi. */
    fun aggiorna() {
        val m = HashMap<String, Triple<Long, Long, String>>(); val e = p.edit(); var nuovi = false
        for ((n, v) in p.all) {
            val id = v as? Long ?: continue
            dm.query(DownloadManager.Query().setFilterById(id)).use { q ->
                if (!q.moveToFirst()) { e.remove(n); return@use }
                val st = q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val f = q.getLong(q.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)); val t = q.getLong(q.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                when (st) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        val nuovo = File(cartella, "$n.parte"); e.remove(n)
                        // un file rovinato non deve prendere il posto di uno buono
                        val sano = nuovo.length() > 1000 && (!n.endsWith(".pmtiles") || try { PmTiles(nuovo).close(); true } catch (x: Exception) { false })
                        if (sano) { nuovo.renameTo(File(cartella, n)); date.edit().putString(n, date.getString("in:$n", "")).remove("in:$n").apply(); if (n.endsWith("pmtiles") || n.endsWith(".db")) nuovi = true } else { nuovo.delete(); messaggio = "$n è arrivato incompleto: riprova." }
                    }
                    DownloadManager.STATUS_FAILED -> {
                        val r = q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)); dm.remove(id); e.remove(n)
                        messaggio = if (r == DownloadManager.ERROR_INSUFFICIENT_SPACE) "Spazio insufficiente sul telefono." else "Scaricamento di $n non riuscito (codice $r)."
                    }
                    else -> m[n] = Triple(f, maxOf(t, catalogo[n] ?: 0), if (st == DownloadManager.STATUS_PAUSED) (if (q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)) == DownloadManager.PAUSED_QUEUED_FOR_WIFI) "In attesa del Wi‑Fi" else "In attesa della rete") else "")
                }
            }
        }
        e.apply()
        stati = ZONE.associate { z ->
            val ns = nomi(z); val c = ns.mapNotNull { m[it] }
            z.id to StatoZona(ns.all(::pronto), c.isNotEmpty(), c.sumOf { it.first }, c.sumOf { it.second }, ns.sumOf { File(cartella, it).length() } / 1_000_000, c.firstOrNull { it.third.isNotEmpty() }?.third ?: "")
        }
        if (nuovi) versione++
    }

    /** Copia un file scelto dalla persona. */
    fun importa(u: Uri): String {
        val n = c.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: return "File non leggibile"
        if (!Regex("[\\w.-]+\\.(pmtiles|db|rd5)").matches(n)) return "Servono file .pmtiles, .db oppure .rd5"
        val t = File(cartella, "$n.parte")
        c.contentResolver.openInputStream(u)?.use { i -> t.outputStream().use { i.copyTo(it, 1 shl 20) } } ?: return "File non leggibile"
        if (n.endsWith(".pmtiles")) try { PmTiles(t).close() } catch (e: Exception) { t.delete(); return "$n non è una mappa valida" }
        t.renameTo(File(cartella, n)); versione++; aggiorna()
        return "$n importato"
    }
}
