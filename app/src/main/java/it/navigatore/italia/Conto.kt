package it.navigatore.italia

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Accesso facoltativo con Google: i luoghi salvati stanno nello spazio privato dell'app su Google Drive. */
class Conto(private val c: Context) {
    private val dati = "https://www.googleapis.com/auth/drive.appdata"
    var gettone = ""; private set
    private var preso = 0L; private var drive = true

    /** Chiede il permesso; se Google deve mostrare una schermata la passa a [mostra]. */
    fun entra(a: Activity, mostra: (PendingIntent) -> Unit, fatto: (String?) -> Unit) {
        val r = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope("openid"), Scope("email"), Scope("https://www.googleapis.com/auth/userinfo.profile"), Scope(dati))).build()
        Identity.getAuthorizationClient(a).authorize(r).addOnSuccessListener { x -> val p = x.pendingIntent; if (x.hasResolution() && p != null) mostra(p) else fatto(usa(x)) }.addOnFailureListener { fatto(errore(it)) }
    }
    fun risposta(i: Intent?): String? = try { usa(Identity.getAuthorizationClient(c).getAuthorizationResultFromIntent(i)) } catch (e: ApiException) { errore(e) }
    /** Rinnova il permesso senza disturbare; se serve la persona, rinuncia. */
    fun silenzioso(a: Activity, fatto: () -> Unit) = entra(a, {}, { if (it == null) fatto() })

    private fun usa(x: AuthorizationResult): String? { val t = x.accessToken; if (t.isNullOrEmpty()) return "Accesso Google non riuscito."; drive = dati in x.grantedScopes; gettone = t; preso = System.currentTimeMillis(); return null }
    private fun errore(e: Exception): String = when ((e as? ApiException)?.statusCode) { 16, 12501 -> "Accesso annullato."; 7 -> "Per accedere serve internet."; 10 -> "Google non riconosce questa versione dell'app: installa quella " + (if (BuildConfig.DA_SITO) "firmata, da lenotedelfaro.it." else "di Google Play."); else -> "Accesso Google non riuscito." + ((e as? ApiException)?.let { " (${it.statusCode})" } ?: " Servono i Google Play Services.") }
    fun esci() { gettone = "" }
    val attivo get() = gettone.isNotEmpty() && System.currentTimeMillis() - preso < 50 * 60_000L

    private fun chiama(u: String, metodo: String = "GET", tipo: String = "", corpo: String? = null): String {
        val h = URL(u).openConnection() as HttpURLConnection
        try {
            h.connectTimeout = 8000; h.readTimeout = 15000; h.setRequestProperty("Authorization", "Bearer $gettone")
            // la libreria di Java non conosce PATCH: Google accetta questo equivalente
            if (metodo == "PATCH") { h.requestMethod = "POST"; h.setRequestProperty("X-HTTP-Method-Override", "PATCH") } else h.requestMethod = metodo
            if (corpo != null) { h.doOutput = true; h.setRequestProperty("Content-Type", tipo); h.outputStream.use { it.write(corpo.toByteArray()) } }
            if (h.responseCode >= 400) throw IOException("Google ha risposto con un errore (${h.responseCode}).")
            return h.inputStream.bufferedReader().use { it.readText() }
        } finally { h.disconnect() }
    }
    /** Nome, email e indirizzo della foto. */
    fun profilo(): JSONObject = JSONObject(chiama("https://www.googleapis.com/oauth2/v3/userinfo"))
    fun foto(u: String): ByteArray { val h = URL(u).openConnection() as HttpURLConnection; try { h.connectTimeout = 8000; h.readTimeout = 10000; return h.inputStream.use { it.readBytes() } } finally { h.disconnect() } }

    /** Un documento dell'app su Drive: si legge, si unisce a quello che c'è qui e si riscrive; se [fondi] dà null è già a posto. */
    private fun documento(nome: String, fondi: (JSONObject?) -> JSONObject?) {
        if (!drive) throw IOException("Per salvare i preferiti consenti a Google lo spazio dell'app su Drive.")
        val f = JSONObject(chiama("https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id)&q=" + URLEncoder.encode("name='$nome'", "UTF-8"))).optJSONArray("files") ?: JSONArray(); val id = f.optJSONObject(0)?.optString("id") ?: ""
        val lontano = if (id.isEmpty()) null else try { JSONObject(chiama("https://www.googleapis.com/drive/v3/files/$id?alt=media")) } catch (e: org.json.JSONException) { null }; val corpo = (fondi(lontano) ?: return).put("versione", 1).toString()
        if (id.isNotEmpty()) chiama("https://www.googleapis.com/upload/drive/v3/files/$id?uploadType=media", "PATCH", "application/json", corpo)
        else chiama("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart", "POST", "multipart/related; boundary=NAV", "--NAV\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n{\"name\":\"$nome\",\"parents\":[\"appDataFolder\"]}\r\n--NAV\r\nContent-Type: application/json\r\n\r\n$corpo\r\n--NAV--")
    }
    /** Unisce i luoghi del telefono con quelli già salvati e restituisce l'elenco completo. */
    fun sincronizza(locali: List<Voce>): List<Voce> { var tutti = locali; documento("navigatore.json") { x -> tutti = Voce.unisci(locali + Voce.elenco(x?.optJSONArray("luoghi"))); JSONObject().put("luoghi", Voce.scrivi(tutti)) }; return tutti }
    /** Lo stesso per i veicoli e le spese, in un documento a parte; [fondi] mette insieme le due copie. */
    fun veicoli(fondi: (JSONObject?) -> JSONObject) = documento("veicoli.json") { x -> JSONObject().put("garage", fondi(x?.optJSONObject("garage"))) }
    /** Viaggi e statistiche, solo per chi lo ha scelto. */
    fun viaggi(fondi: (JSONObject?) -> JSONObject?) = documento("viaggi.json", fondi)
    fun togliViaggi() { val l = JSONObject(chiama("https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id)&q=" + URLEncoder.encode("name='viaggi.json'", "UTF-8"))).optJSONArray("files") ?: return; for (i in 0 until l.length()) chiama("https://www.googleapis.com/drive/v3/files/${l.getJSONObject(i).getString("id")}", "DELETE") }
}
