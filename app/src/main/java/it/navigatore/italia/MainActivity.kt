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

    /** Classifica, luoghi condivisi e pacchetti vocali, provati davvero con il sito di prova. */
    private suspend fun condivisi() { val o = ArrayList<String>(); fun v(n: String, si: Boolean) { o += (if (si) "OK " else "NO ") + n }
        var luogo: LuogoIscritto? = null
        try { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { val a = m.amici; val d = m.diario; fun mio(): Double { a.leggiClassifica(); return a.classifica.firstOrNull { it.io }?.totale ?: -1.0 }
            a.chiedi("preferenze", "gara" to 1); a.aggiorna(); fun corsa(n: Int) = repeat(n) { d.passo(41.15 + it * 0.001, 15.09, 111.0, 8.0, 14.0, false, 0, false) }
            m.inviaKm(); val altri = mio() - d.somme(false).metri; corsa(40); m.inviaKm(); var t = d.somme(false).metri + altri; var c = mio(); v("chilometri in classifica: $c su $t", d.somme(false).metri > 4000 && Math.abs(c - t) < 3)
            corsa(20); m.inviaKm(); t = d.somme(false).metri + altri; c = mio(); v("dopo altra strada: $c su $t", Math.abs(c - t) < 3)
            a.chiedi("preferenze", "gara" to 0); a.aggiorna(); v("fuori dalla classifica", mio() < 0)
            val x = m.iscritti.aggiungi("Fontana di prova ${System.currentTimeMillis() % 100000}", "fontana", d.nomeComune(44.4945, 11.3390), 44.4945, 11.3390); luogo = x
            m.iscritti.porta(44.45, 11.30, 44.52, 11.38, true); v("luogo ricevuto dal sito", m.iscritti.tutti.any { it.id == x.id && it.nome == x.nome }); v("luogo nella ricerca", m.iscritti.cerca("fontana prova", 44.49, 11.33).any { it.nome == x.nome }); m.iscritti.leggiMiei(); v("luogo fra i miei", m.iscritti.miei!!.any { it.id == x.id && it.visto }) }
            m.amicizia("preferenze", "", "gara" to 2); delay(4000); val c = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { m.amici.leggiClassifica(); m.amici.classifica.firstOrNull { it.io }?.totale ?: -1.0 }; v("rientrato in classifica con i chilometri: $c", c > 4000)
            val p = m.voci.pacchetti
            fun k(t: String, vararg a: String) { val r = p.chiavi(t); v("[$t] = $r", r == a.toList().ifEmpty { null }) }
            k("Tra 200 metri, svolta a destra in Via Garibaldi.", "tra", "d200", "dx"); k("Alla rotatoria prendi la seconda uscita, poi svolta a sinistra.", "rot2", "poi", "sx"); k("Prosegui per 5 chilometri.", "per", "d5000"); k("Una frase che non c'è.")
            val f = 24000; val s = ShortArray(f * 2) { i -> if (i in f / 2 until f) (Math.sin(i * 0.05) * 6000).toInt().toShort() else (Math.sin(i * 0.9) * 12).toInt().toShort() }; val w = Pacchetti.pulisci(s, s.size, f); v("silenzio tolto dalla registrazione: ${w?.size} byte", w != null && w.size in 24_000..30_000); v("silenzio rifiutato", Pacchetti.pulisci(ShortArray(f * 2), f * 2, f) == null)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { p.leggiCatalogo(); p.scarica(p.catalogo!!.first()) }; val id = p.catalogo!!.first().id; v("voce scaricata: ${p.miei.find { it.id == id }?.frasi} frasi", p.miei.find { it.id == id }?.frasi == p.frasi.size)
            var finita = false; val t0 = System.currentTimeMillis(); val si = p.di(id, "Tra 300 metri, svolta a destra.") { finita = true }; repeat(100) { if (!finita) delay(100) }; val ms = System.currentTimeMillis() - t0; v("frase detta con le registrazioni in $ms ms", si && finita && ms in 1500..8000); m.memoria.pacchetto = id
            val prove = org.json.JSONArray(intent.getStringExtra("comandi")?.let { String(android.util.Base64.decode(it, android.util.Base64.DEFAULT)) } ?: "[]"); var giusti = 0
            for (i in 0 until prove.length()) { val q = prove.getJSONObject(i); val r = q.getJSONObject("r"); val c2 = Comandi.capisci(q.getString("t")); val atteso = Comando(r.getString("az"), r.optString("a"), r.optString("k"), r.optBoolean("si") || r.optBoolean("primo"), r.optInt("d")); if (c2 == atteso) giusti++ else v("comando [${q.getString("t")}] = $c2", false) }
            v("comandi a voce capiti: $giusti su ${prove.length()}", giusti == prove.length() && giusti > 40)
            m.esegui(Comandi.capisci("dove sono")); var visto = false; repeat(60) { if (m.avviso.isNotEmpty() && m.avviso == m.detto) visto = true; delay(100) }; v("dove sono: ${m.detto}, scritto sullo schermo $visto", m.detto.startsWith("Sei") && visto)
            m.esegui(Comandi.capisci("portami alla fontana di prova")); repeat(60) { if (m.meta == null) delay(500) }; v("portami a un luogo: ${m.meta?.nome}", m.meta?.nome?.startsWith("Fontana di prova") == true); repeat(40) { if (m.percorsi.isEmpty()) delay(500) }
            m.esegui(Comandi.capisci("ferma il percorso")); delay(1500); v("ferma: ${m.detto}", m.meta == null && m.detto.startsWith("Va bene"))
        } catch (e: Exception) { v("interrotta: $e", false) }
        o.forEach { android.util.Log.i("navigatore", "condivisi: $it") }; android.util.Log.i("navigatore", "condivisi: fine"); m.memoria.schermo = "sempre"; luogo?.let { m.vaiA(it.luogo()) } }

    /** Percorso dimostrativo a Bologna, usato da GitHub per controllare l'app dopo ogni modifica. */
    private fun provaAutomatica() {
        m.memoria.schermo = intent.getStringExtra("schermo") ?: "guida"; intent.getStringExtra("stile")?.let { m.memoria.stile = it }; intent.getStringExtra("notte")?.let { m.memoria.notte = it }; m.memoria.vista = intent.getStringExtra("vista") ?: "dietro"; m.memoria.modo = intent.getStringExtra("modo") ?: "auto"; intent.getStringExtra("auto")?.let { m.memoria.auto = it }; m.memoria.imposta("caselli", intent.getBooleanExtra("caselli", false))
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
            if (intent.getStringExtra("fase") == "cartelli") { m.fissa(41.1536, 15.0840); delay(1500); m.vaiA(Luogo("Savignano Irpino", "", 41.2262, 15.1806)); repeat(80) { if (m.percorsi.isEmpty()) delay(500) }; delay(1500); m.parti(true); m.rapidita = 5; delay(20_000); repeat(6) { m.contaCartelli(false); delay(4000) }; m.contaCartelli(true); return@launch }
            if (intent.getStringExtra("fase") == "segue") { val con = intent.getBooleanExtra("lungo", false); if (con) { m.vaiA(Luogo("Fiera di Bologna", "", 44.5100, 11.3600)); repeat(60) { if (m.percorsi.isEmpty()) delay(500) } }; repeat(60) { m.muoviti(44.4938 + it * 0.00011, 11.3387, 0.0, 12.0); delay(1000) }; return@launch }
            if (intent.getStringExtra("fase") == "condivisi") { condivisi(); return@launch }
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
            m.apriAudio = intent.getBooleanExtra("audio", false); delay(1500); m.parti(true); if (intent.getBooleanExtra("svelto", false)) m.rapidita = 5; if (intent.getBooleanExtra("autostrada", false)) m.rapidita = 20; if (intent.getBooleanExtra("finto-velox", false)) m.provaVelox()
        }
    }
}
