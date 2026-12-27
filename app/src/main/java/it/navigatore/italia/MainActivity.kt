package it.navigatore.italia

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** Le prove automatiche funzionano solo nell'emulatore: su un telefono questi comandi sono ignorati. */
    private val prova get() = intent.getBooleanExtra("prova", false) && Build.HARDWARE in setOf("ranchu", "goldfish")

    private val m: Motore by viewModels()
    private val chiedi = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { m.ascolta(); if (!m.permesso()) m.avviso = "Senza la posizione precisa il navigatore non può guidarti." }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (prova) {
            intent.getStringExtra("amici")?.let { k -> getSharedPreferences("amici", MODE_PRIVATE).edit().putString("chiave", k).commit() }
            intent.getStringExtra("sito")?.let { m.aggiornamenti.sito = it }
            if (intent.getBooleanExtra("diario", false)) m.diario.esempio()
            if (intent.getBooleanExtra("storico", false)) m.storico.esempio()
            m.memoria.batteria = intent.getStringExtra("batteria") ?: "mai"
            m.memoria.imposta("chiesto-impara2", !intent.getBooleanExtra("impara", false))
        }
        enableEdgeToEdge()
        setContent { Schermate(m) }
        if (prova) provaAutomatica() else if (!m.permesso()) chiedi.launch(listOfNotNull(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null).toTypedArray())
        apri(intent)
        if (m.memoria.conto.isNotEmpty() && !prova) m.conto.silenzioso(this) { m.sincronizza(true) }
    }

    override fun onUserInteraction() { super.onUserInteraction(); if (m.risparmia) m.toccato++ }
    override fun onStart() { super.onStart(); m.controllaRete(); m.zone.aggiorna(); m.manutenzione(); if (!prova) m.ascolta() }
    override fun onStop() { super.onStop(); m.riposa() }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); apri(i) }

    /** Indirizzi aperti da altre app: geo:44.49,11.34?q=... */
    private fun apri(i: Intent) {
        val u = i.data?.takeIf { it.scheme == "geo" } ?: return; val s = Uri.decode(u.schemeSpecificPart)
        val t = s.substringAfter("q=", ""); val n = Regex("(-?\\d+\\.?\\d*),(-?\\d+\\.?\\d*)")
        val p = n.find(if (n.find(t) != null) t else s)
        val nome = Regex("\\((.+)\\)").find(t)?.groupValues?.get(1)
        if (p != null && (p.groupValues[1].toDouble() != 0.0 || p.groupValues[2].toDouble() != 0.0)) m.vaiA(Luogo(nome ?: "Posizione ricevuta", "", p.groupValues[1].toDouble(), p.groupValues[2].toDouble())) else if (t.isNotBlank()) m.cercaTesto = t
    }

    /** Percorso dimostrativo a Bologna, usato da GitHub per controllare l'app dopo ogni modifica. */
    private fun provaAutomatica() {
        intent.getStringExtra("stile")?.let { m.memoria.stile = it }; intent.getStringExtra("notte")?.let { m.memoria.notte = it }; m.memoria.vista = intent.getStringExtra("vista") ?: "dietro"; m.memoria.modo = intent.getStringExtra("modo") ?: "auto"; intent.getStringExtra("auto")?.let { m.memoria.auto = it }; m.memoria.imposta("caselli", intent.getBooleanExtra("caselli", false))
        lifecycleScope.launch {
            delay(3000); if (intent.getBooleanExtra("autostrada", false)) m.fissa(44.4075, 11.2575) else m.fissa(44.4938, 11.3387)
            if (intent.getBooleanExtra("raccolte", false)) launch(kotlinx.coroutines.Dispatchers.IO) { m.raccolte.aggiorna(); android.util.Log.i("navigatore", "raccolte: ${m.raccolte.benzinai.size} benzinai, ${m.raccolte.farmacie.size} farmacie, ${m.raccolte.velox.size} autovelox, ${m.raccolte.aree.size} aree") }
            intent.getStringExtra("zoom")?.toDoubleOrNull()?.let { m.guardaDa = it }
            if (intent.getStringExtra("fase") == "vicini") { m.apriVicini = intent.getStringExtra("pagina") ?: ""; return@launch }
            if (intent.getStringExtra("fase") == "casa") return@launch
            if (intent.getStringExtra("fase") == "cerca") { // i suggerimenti che si vedono davvero, con quello che c'è in memoria e in rete
                m.fissa(41.153, 15.089); delay(1500); val t = intent.getStringExtra("testo") ?: ""; val t0 = System.currentTimeMillis(); var l = emptyList<Luogo>(); m.controllaRete()
                m.ricerca.suggerisci(t, 41.153, 15.089, emptyList(), m.memoria.tomtom, { m.online }, {}) { l = it }
                android.util.Log.i("navigatore", "ricerca [$t] rete ${m.online} in ${System.currentTimeMillis() - t0} ms fra ${m.ricerca.attivita.quante} attività: ${l.take(6).joinToString(" / ") { it.nome + ", " + it.dove + " " + it.tipo }}")
                val v = System.nanoTime(); repeat(5) { m.ricerca.attivita.cerca(t, 41.153, 15.089) }; android.util.Log.i("navigatore", "ricerca [$t] sul telefono: ${(System.nanoTime() - v) / 5_000_000} ms"); m.cercaTesto = t
                if (intent.getBooleanExtra("scegli", false)) l.firstOrNull { it.tipo.startsWith(Attivita.INDICATIVO) }?.let { x -> delay(5000); m.vaiA(x); delay(8000); android.util.Log.i("navigatore", "ricerca: ${x.nome} da ${x.lat},${x.lon} a ${m.meta?.lat},${m.meta?.lon} ${m.meta?.dove}") }
                return@launch }
            if (intent.getStringExtra("fase") == "doppio") { // un altro controllo scarica l'aggiornamento mentre l'app è aperta: deve comparire lo stesso
                m.manutenzione(true); repeat(90) { if (m.aggiornamenti.pronta.isEmpty()) delay(500) }; delay(1500)
                m.aggiornamenti.dimenticaPronta(); delay(300); val prima = m.aggiornamenti.pronta; m.manutenzione(true); delay(5000)
                android.util.Log.i("navigatore", "doppio controllo: prima [$prima] dopo [${m.aggiornamenti.pronta}] ${m.aggiornamenti.stato}"); return@launch }
            if (intent.getStringExtra("fase") == "aggiorna") { m.memoria.salva(Luogo("Casa di prova", "", 44.5, 11.3), "casa"); m.manutenzione(true); repeat(120) { if (m.aggiornamenti.pronta.isEmpty()) delay(500) }; android.util.Log.i("navigatore", "aggiornamento: ${m.aggiornamenti.pronta} ${m.aggiornamenti.stato}"); m.apri = "app"; delay(6000); m.aggiornamenti.installa(); return@launch }
            if (intent.getStringExtra("fase") == "passato") { delay(1500); m.visto = m.storico.viaggi.first(); return@launch }
            if (intent.getStringExtra("fase") == "pagina") { m.apri = intent.getStringExtra("pagina") ?: ""; return@launch }
            delay(1500); m.vaiA(if (intent.getBooleanExtra("lungo", false) || intent.getBooleanExtra("autostrada", false)) Luogo("Firenze", "Piazza del Duomo", 43.7731, 11.2560) else Luogo("Fiera di Bologna", "Viale Aldo Moro, Bologna", 44.5100, 11.3600))
            if (intent.getStringExtra("fase") == "itinerari") return@launch
            repeat(60) { if (m.percorsi.isEmpty()) delay(500) }
            if (intent.getStringExtra("fase") == "chiusa") { delay(1500); m.provaChiusa(); return@launch }
            if (intent.getStringExtra("fase") == "sbaglia") { delay(1500); m.provaSbaglia(); return@launch }
            delay(1500); m.parti(true); if (intent.getBooleanExtra("svelto", false)) m.rapidita = 5; if (intent.getBooleanExtra("autostrada", false)) m.rapidita = 20; if (intent.getBooleanExtra("finto-velox", false)) m.provaVelox()
        }
    }
}
