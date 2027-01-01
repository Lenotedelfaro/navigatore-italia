<?php
/* Navigatore Italia: utenze, amicizie e viaggi condivisi. Compatibile con PHP 7.0 e successivi, SQLite o MySQL. */
date_default_timezone_set('Europe/Rome'); error_reporting(0); ini_set('display_errors', '0');
header('Content-Type: application/json; charset=utf-8'); header('Cache-Control: no-store'); header('X-Content-Type-Options: nosniff');

class Errore extends Exception {}
function esci($d, $c = 200) { http_response_code($c); echo json_encode($d, JSON_UNESCAPED_UNICODE); exit; }
/** Il nome in fondo al menu: si scrive solo nella copia caricata sul sito, non in questo archivio pubblico. */
const AUTORE = '%AUTORE%';
function no($t, $c = 400) { throw new Errore($t, $c); }
function testo($v, $n) { $s = is_scalar($v) ? trim(preg_replace('/[\x00-\x1F\x7F]+/u', ' ', (string)$v)) : ''; return function_exists('mb_substr') ? mb_substr($s, 0, $n, 'UTF-8') : substr($s, 0, $n); }
function numero($v, $a, $b) { if (!is_numeric($v)) no('Dati non validi.'); $x = (float)$v; if (!is_finite($x) || $x < $a || $x > $b) no('Dati non validi.'); return $x; }
function caso($n) { return bin2hex(random_bytes($n)); }

$conf = is_file(__DIR__ . '/config.php') ? require __DIR__ . '/config.php' : null;

function archivio($conf) {
  static $d = null; if ($d) return $d;
  $o = [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION, PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC, PDO::ATTR_EMULATE_PREPARES => false];
  if (!empty($conf['mysql'])) {
    $m = $conf['mysql']; $d = new PDO('mysql:host=' . $m['host'] . ';dbname=' . $m['nome'] . ';charset=utf8mb4', $m['utente'], $m['password'], $o); $auto = 'INT NOT NULL AUTO_INCREMENT PRIMARY KEY'; $coda = ' DEFAULT CHARSET=utf8mb4';
  } else {
    // l'archivio ha un nome casuale e la cartella è chiusa: non si scarica nemmeno se .htaccess fosse ignorato
    $c = isset($conf['dati']) ? $conf['dati'] : __DIR__ . '/dati'; if (!is_dir($c) && !mkdir($c, 0700, true)) no('Il server non può scrivere nella cartella dati.', 500);
    if (!is_file("$c/.htaccess")) { file_put_contents("$c/.htaccess", "<IfModule mod_authz_core.c>\nRequire all denied\n</IfModule>\n<IfModule !mod_authz_core.c>\nDeny from all\n</IfModule>\n"); file_put_contents("$c/index.html", ''); }
    $che = empty($conf['di_prova']) ? 'archivio' : 'prova'; $f = glob("$c/$che-*.sqlite"); if (!$f) { $k = fopen("$c/.apertura", 'c'); if ($k) flock($k, LOCK_EX); clearstatcache(); $f = glob("$c/$che-*.sqlite"); if (!$f) { $f = ["$c/$che-" . caso(16) . '.sqlite']; touch($f[0]); } if ($k) { flock($k, LOCK_UN); fclose($k); } } $f = $f[0]; // due richieste insieme non devono creare due archivi
    $d = new PDO('sqlite:' . $f, null, null, $o); $d->exec('PRAGMA busy_timeout=5000'); $auto = 'INTEGER PRIMARY KEY AUTOINCREMENT'; $coda = '';
  }
  $d->exec("CREATE TABLE IF NOT EXISTS nav_utenti(id $auto, google VARCHAR(64) NOT NULL UNIQUE, email VARCHAR(190) NOT NULL, nome VARCHAR(60) NOT NULL, codice CHAR(8) NOT NULL UNIQUE, creato INT NOT NULL, visto INT NOT NULL, bloccato INT NOT NULL DEFAULT 0, attivo INT NOT NULL DEFAULT 0, presenza INT NOT NULL DEFAULT 1, gara INT NOT NULL DEFAULT 0)$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_chiavi(impronta CHAR(64) NOT NULL PRIMARY KEY, utente INT NOT NULL, usata INT NOT NULL)$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_amici(a INT NOT NULL, b INT NOT NULL, stato VARCHAR(8) NOT NULL, creato INT NOT NULL, a_mostra INT NOT NULL DEFAULT 1, b_mostra INT NOT NULL DEFAULT 1, PRIMARY KEY(a,b))$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_viaggi(utente INT NOT NULL PRIMARY KEY, meta VARCHAR(120) NOT NULL, dati TEXT NOT NULL, posto VARCHAR(255) NOT NULL, inizio INT NOT NULL, agg INT NOT NULL)$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_km(utente INT NOT NULL, disp CHAR(16) NOT NULL, mese CHAR(7) NOT NULL, m_mese INT NOT NULL, m_tot INT NOT NULL, citta INT NOT NULL, paesi INT NOT NULL, PRIMARY KEY(utente,disp))$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_freno(chi VARCHAR(80) NOT NULL, quando INT NOT NULL)$coda");
  // segnalazioni sulla strada e velocità medie dei tratti: qui non c'è mai scritto chi è passato
  $d->exec("CREATE TABLE IF NOT EXISTS nav_segnali(id $auto, tipo VARCHAR(12) NOT NULL, lat DOUBLE NOT NULL, lon DOUBLE NOT NULL, dir INT NOT NULL, utente INT NOT NULL, creato INT NOT NULL, agg INT NOT NULL, si INT NOT NULL DEFAULT 1, nono INT NOT NULL DEFAULT 0)$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_tratti(cella INT NOT NULL, fascia INT NOT NULL, zona INT NOT NULL, n INT NOT NULL, metri INT NOT NULL, secondi INT NOT NULL, persone INT NOT NULL, agg INT NOT NULL, PRIMARY KEY(cella,fascia))$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_posti(chiave VARCHAR(40) NOT NULL PRIMARY KEY, zona INT NOT NULL, tipo VARCHAR(12) NOT NULL, lat DOUBLE NOT NULL, lon DOUBLE NOT NULL, n INT NOT NULL, persone INT NOT NULL, agg INT NOT NULL)$coda");
  foreach (['nav_tratti', 'nav_posti'] as $t) try { $d->exec("CREATE INDEX i_$t ON $t(zona, persone)"); } catch (PDOException $e) { /* c'è già */ }
  $d->exec("CREATE TABLE IF NOT EXISTS nav_passati(impronta CHAR(20) NOT NULL PRIMARY KEY, quando INT NOT NULL)$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_push(id CHAR(40) NOT NULL PRIMARY KEY, utente INT NOT NULL, indirizzo TEXT NOT NULL, segreto CHAR(64) NOT NULL, tipi INT NOT NULL DEFAULT 3, creato INT NOT NULL)$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_avvisi(id $auto, utente INT NOT NULL, titolo VARCHAR(120) NOT NULL, testo VARCHAR(200) NOT NULL, quando INT NOT NULL)$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_memo(k VARCHAR(20) NOT NULL PRIMARY KEY, v VARCHAR(255) NOT NULL)$coda");
  // viaggi conclusi: ci sono solo se la persona ha scelto di conservarli qui
  $d->exec("CREATE TABLE IF NOT EXISTS nav_storico(utente INT NOT NULL, id CHAR(12) NOT NULL, inizio INT NOT NULL, fine INT NOT NULL, modo VARCHAR(5) NOT NULL, metri INT NOT NULL, secondi INT NOT NULL, massima INT NOT NULL, da VARCHAR(80) NOT NULL, a VARCHAR(80) NOT NULL, comda VARCHAR(60) NOT NULL, coma VARCHAR(60) NOT NULL, linea TEXT NOT NULL, PRIMARY KEY(utente,id))$coda");
  // strade dove chi guida ha detto che non si passa: valgono per tutti quando lo dicono in due
  $d->exec("CREATE TABLE IF NOT EXISTS nav_chiuse(id $auto, gruppo INT NOT NULL, utente INT NOT NULL, capo INT NOT NULL DEFAULT 0, lat DOUBLE NOT NULL, lon DOUBLE NOT NULL, dati VARCHAR(120) NOT NULL, nome VARCHAR(80) NOT NULL, creato INT NOT NULL)$coda");
  // inviti con un link: chi lo manda ha già detto di sì, quindi basta che l'altro accetti. Valgono sette giorni
  $d->exec("CREATE TABLE IF NOT EXISTS nav_inviti(codice CHAR(12) NOT NULL PRIMARY KEY, utente INT NOT NULL, scade INT NOT NULL)$coda");
  // luoghi aggiunti dagli iscritti per tutti: chi li ha aggiunti lo sa solo il sito, per poterli togliere
  $d->exec("CREATE TABLE IF NOT EXISTS nav_luoghi(id $auto, utente INT NOT NULL, zona INT NOT NULL, tipo VARCHAR(12) NOT NULL, nome VARCHAR(60) NOT NULL, dove VARCHAR(80) NOT NULL, lat DOUBLE NOT NULL, lon DOUBLE NOT NULL, creato INT NOT NULL, capo INT NOT NULL DEFAULT 0)$coda");
  $d->exec("CREATE TABLE IF NOT EXISTS nav_sbagliati(luogo INT NOT NULL, utente INT NOT NULL, motivo VARCHAR(12) NOT NULL, quando INT NOT NULL, PRIMARY KEY(luogo,utente))$coda");
  try { $d->exec('CREATE INDEX i_nav_luoghi ON nav_luoghi(zona)'); } catch (PDOException $e) { /* c'è già */ }
  // che cosa ha scelto ogni iscritto e quando: serve a dimostrare i consensi, si cancella con l'utenza
  $d->exec("CREATE TABLE IF NOT EXISTS nav_consensi(id $auto, utente INT NOT NULL, cosa VARCHAR(12) NOT NULL, valore INT NOT NULL, quando INT NOT NULL)$coda");
  // colonne arrivate con la versione 26: "accordo" è quando la persona ha accettato elenco e viaggi condivisi
  foreach (['accordo' => 'INT NOT NULL DEFAULT 0', 'trovabile' => 'INT NOT NULL DEFAULT 1', 'storico' => 'INT NOT NULL DEFAULT 0', 'foto' => "VARCHAR(400) NOT NULL DEFAULT ''", 'mostrafoto' => 'INT NOT NULL DEFAULT -1', 'scelte' => 'INT NOT NULL DEFAULT 0', 'avvisato' => 'INT NOT NULL DEFAULT 0'] as $n => $t) try { $d->query("SELECT $n FROM nav_utenti LIMIT 1")->fetchAll(); } catch (PDOException $e) { try { $d->exec("ALTER TABLE nav_utenti ADD COLUMN $n $t"); } catch (PDOException $e2) { $d->query("SELECT $n FROM nav_utenti LIMIT 1"); } }
  return $d;
}
function q($s, $p = []) { global $db; $x = $db->prepare($s); $x->execute($p); return $x; }
function uno($s, $p = []) { $r = q($s, $p)->fetch(); return $r ?: null; }
/** Limita quante volte si può fare una cosa in un certo tempo. */
function freno($chi, $max, $sec) { $t = time(); q('DELETE FROM nav_freno WHERE quando<?', [$t - 86400]); $n = uno('SELECT COUNT(*) n FROM nav_freno WHERE chi=? AND quando>?', [$chi, $t - $sec]); if ($n['n'] >= $max) no('Troppi tentativi: riprova più tardi.', 429); q('INSERT INTO nav_freno(chi,quando) VALUES(?,?)', [$chi, $t]); }

function prendi($u, $gettone = '') {
  $h = $gettone ? ['Authorization: Bearer ' . $gettone] : [];
  if (function_exists('curl_init')) { $c = curl_init($u); curl_setopt_array($c, [CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 10, CURLOPT_HTTPHEADER => $h]); $r = curl_exec($c); $s = curl_getinfo($c, CURLINFO_HTTP_CODE); curl_close($c); }
  else { $r = @file_get_contents($u, false, stream_context_create(['http' => ['timeout' => 10, 'header' => implode("\r\n", $h), 'ignore_errors' => true]])); $s = isset($http_response_header[0]) && preg_match('/ (\d{3})/', $http_response_header[0], $m) ? (int)$m[1] : 0; }
  if ($r === false || !$s) no('Il server non riesce a contattare Google: chiedi a Tophost se le connessioni in uscita sono attive.', 502);
  return [$s, json_decode($r, true)];
}
/** Chiede a Google di chi è il gettone e controlla che sia nato dal nostro progetto. */
function google($conf, $g) {
  if (!is_string($g) || strlen($g) < 20 || strlen($g) > 4096) no('Accesso Google non valido.', 401);
  $base = isset($conf['google_prova']) ? $conf['google_prova'] : 'https://';
  list($s, $i) = prendi($base . 'oauth2.googleapis.com/tokeninfo?access_token=' . rawurlencode($g));
  if ($s !== 200 || empty($i['sub']) || empty($i['aud']) || strpos($i['aud'], $conf['google'] . '-') !== 0) no('Accesso Google non valido.', 401);
  if (empty($i['email']) || !in_array(isset($i['email_verified']) ? $i['email_verified'] : '', ['true', true], true)) no('Serve un account Google con email verificata.', 401);
  list(, $u) = prendi($base . 'www.googleapis.com/oauth2/v3/userinfo', $g);
  return ['sub' => (string)$i['sub'], 'email' => strtolower($i['email']), 'nome' => testo(isset($u['name']) ? $u['name'] : strstr($i['email'], '@', true), 60),
    'foto' => isset($u['picture']) && is_string($u['picture']) && strlen($u['picture']) < 400 && preg_match('~^https://lh\d\.googleusercontent\.com/[A-Za-z0-9_\-./=]+$~', $u['picture']) ? preg_replace('/=s\d+(-c)?$/', '=s96-c', $u['picture']) : ''];
}
function io($r) {
  if (!isset($r['chiave']) || !is_string($r['chiave'])) no('Accedi per continuare.', 401);
  $h = hash('sha256', $r['chiave']); $u = uno('SELECT u.*, c.usata FROM nav_chiavi c JOIN nav_utenti u ON u.id=c.utente WHERE c.impronta=?', [$h]);
  if (!$u || $u['usata'] < time() - 180 * 86400) no('Accesso scaduto: entra di nuovo.', 401);
  if ($u['bloccato']) no('Questa utenza è sospesa.', 403);
  if ($u['usata'] < time() - 3600) { q('UPDATE nav_chiavi SET usata=? WHERE impronta=?', [time(), $h]); q('UPDATE nav_utenti SET visto=?, avvisato=0 WHERE id=?', [time(), $u['id']]); }
  $u['impronta'] = $h; $u['id'] = (int)$u['id']; return $u;
}
function scheda($u) { return ['id' => (int)$u['id'], 'nome' => $u['nome'], 'email' => $u['email'], 'codice' => $u['codice'], 'presenza' => (bool)$u['presenza'], 'gara' => (bool)$u['gara'], 'garatutti' => (int)$u['gara'] === 2, 'accordo' => (bool)$u['accordo'], 'trovabile' => (bool)$u['trovabile'], 'storico' => (int)$u['storico'], 'mostrafoto' => (int)$u['mostrafoto'], 'foto' => $u['foto'], 'scelte' => (bool)$u['scelte']]; }
/** Annota una scelta sulla privacy, solo quando cambia. */
function annota($id, $cosa, $valore) { $x = uno('SELECT valore FROM nav_consensi WHERE utente=? AND cosa=? ORDER BY id DESC', [$id, $cosa]); if (!$x || (int)$x['valore'] !== (int)$valore) q('INSERT INTO nav_consensi(utente,cosa,valore,quando) VALUES(?,?,?,?)', [$id, $cosa, (int)$valore, time()]); }
/** La foto di chi ha scelto di mostrarla, altrimenti vuoto. */
function ritratto($u) { return (int)$u['mostrafoto'] === 1 ? $u['foto'] : ''; }
/** Email abbreviata: basta a riconoscere un amico, non a scrivergli. */
function velata($e) { $p = explode('@', $e, 2); $n = $p[0]; return substr($n, 0, 2) . '•••' . (strlen($n) > 5 ? substr($n, -1) : '') . '@' . (isset($p[1]) ? $p[1] : ''); }
/** Versione della pagina web presente sul sito: serve ad accorgersi di una copia vecchia. */
function pagina() { $f = @file_get_contents(__DIR__ . (is_file(__DIR__ . '/partiora.html') ? '/partiora.html' : '/Navigatore-Italia.html'), false, null, 0, 3000); return $f && preg_match('/name="versione" content="(\d+)"/', $f, $m) ? (int)$m[1] : 0; }
function legame($x, $y) { return uno('SELECT * FROM nav_amici WHERE (a=? AND b=?) OR (a=? AND b=?)', [$x, $y, $y, $x]); }
function cancella($id) { q('DELETE FROM nav_sbagliati WHERE utente=? OR luogo IN (SELECT id FROM nav_luoghi WHERE utente=?)', [$id, $id]); q('DELETE FROM nav_luoghi WHERE utente=?', [$id]); q('DELETE FROM nav_consensi WHERE utente=?', [$id]); q('UPDATE nav_segnali SET utente=0 WHERE utente=?', [$id]); q('DELETE FROM nav_freno WHERE chi LIKE ?', ['%:' . (int)$id]); q('DELETE FROM nav_inviti WHERE utente=?', [$id]); q('DELETE FROM nav_storico WHERE utente=?', [$id]); q('DELETE FROM nav_chiuse WHERE utente=?', [$id]); q('DELETE FROM nav_push WHERE utente=?', [$id]); q('DELETE FROM nav_avvisi WHERE utente=?', [$id]); q('DELETE FROM nav_km WHERE utente=?', [$id]); q('DELETE FROM nav_viaggi WHERE utente=?', [$id]); q('DELETE FROM nav_amici WHERE a=? OR b=?', [$id, $id]); q('DELETE FROM nav_chiavi WHERE utente=?', [$id]); q('DELETE FROM nav_utenti WHERE id=?', [$id]); }
const TIPI_LUOGO = ['mangiare', 'bar', 'negozio', 'servizio', 'parcheggio', 'fontana', 'panorama', 'sosta', 'sport', 'visita', 'salute', 'altro'];
/** Nome e indirizzo di un luogo per tutti: niente siti, email o numeri di telefono. */
function scritta($v, $min, $max) { $t = testo(is_string($v) ? preg_replace('/[\s\p{Cf}<>]+/u', ' ', $v) : '', $max); if (strlen($t) < $min) no('Scrivi il nome del luogo.'); if (preg_match('~https?:|www\.|@|\d[\d .\-/]{7,}\d~iu', $t)) no('Scrivi solo il nome del luogo: niente siti, email o numeri di telefono.'); return $t; }
/** Un luogo si vede finché non lo segnalano in due, o finché chi gestisce il sito non decide. */
const VISTO = '(l.capo=1 OR (l.capo=0 AND (SELECT COUNT(*) FROM nav_sbagliati s WHERE s.luogo=l.id)<2))';
/** Un codice senza lettere che si confondono. */
function parola($n) { $s = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789'; $c = ''; for ($i = 0; $i < $n; $i++) $c .= $s[random_int(0, strlen($s) - 1)]; return $c; }
function invito($c) { $c = is_string($c) ? strtoupper(preg_replace('/[^A-Za-z0-9]/', '', $c)) : ''; return strlen($c) === 12 ? uno('SELECT u.*, i.codice codice_invito FROM nav_inviti i JOIN nav_utenti u ON u.id=i.utente WHERE i.codice=? AND i.scade>? AND u.bloccato=0', [$c, time()]) : null; }
function posto($r) { return json_encode(['lat' => round(numero(isset($r['lat']) ? $r['lat'] : null, -90, 90), 5), 'lon' => round(numero(isset($r['lon']) ? $r['lon'] : null, -180, 180), 5), 'dir' => round(numero(isset($r['dir']) ? $r['dir'] : 0, -360, 720)), 'secondi' => round(numero(isset($r['secondi']) ? $r['secondi'] : 0, 0, 1e6)), 'metri' => round(numero(isset($r['metri']) ? $r['metri'] : 0, 0, 1e7)), 'vel' => round(numero(isset($r['vel']) ? $r['vel'] : 0, 0, 120), 1), 'q' => round(microtime(true), 2)]); }
/** Un viaggio come lo vede un amico: [fa] sono i secondi passati dall'ultima posizione, [giro] cambia quando cambia il percorso. */
function daVedere($t) { $p = json_decode($t['posto'], true); $fa = isset($p['q']) ? max(0, round(microtime(true) - $p['q'], 1)) : time() - $t['agg']; unset($p['q']); $k = 'vede:' . $t['utente']; if ((int)memo($k) < time() - 8) memo($k, time()); return ['fa' => $fa, 'posto' => $p, 'giro' => substr(md5($t['dati']), 0, 8)]; }

/** Prezzi, farmacie, autovelox e aree di servizio: una copia sul sito, rinnovata da sola. */
const RACCOLTE = ['https://raw.githubusercontent.com/Lenotedelfaro/navigatore-mappe/dati/', 'https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/dati/', 'https://cdn.jsdelivr.net/gh/Lenotedelfaro/navigatore-italia@dati/'];
function cartella($conf) { $c = (isset($conf['dati']) ? $conf['dati'] : __DIR__ . '/dati') . '/pubblici'; if (!is_dir($c)) @mkdir($c, 0700, true); return $c; }
function scarica($u) {
  if (function_exists('curl_init')) { $c = curl_init($u); curl_setopt_array($c, [CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 20, CURLOPT_CONNECTTIMEOUT => 6, CURLOPT_FOLLOWLOCATION => true, CURLOPT_ENCODING => '']); $r = curl_exec($c); $s = curl_getinfo($c, CURLINFO_HTTP_CODE); curl_close($c); return $s === 200 ? $r : false; }
  return @file_get_contents($u, false, stream_context_create(['http' => ['timeout' => 20]]));
}
function raccolta($conf, $n) {
  $c = cartella($conf); $f = "$c/$n"; $eta = is_file($f) ? time() - filemtime($f) : 1e9; $freno = "$c/$n.prova";
  // si rinnova ogni sei ore; se la fonte non risponde si riprova dopo dieci minuti e intanto vale la copia vecchia
  if ($eta > (substr($n, -4) === '.bin' ? 259200 : 21600) && (!is_file($freno) || time() - filemtime($freno) > 600)) {
    @touch($freno); foreach (isset($conf['raccolte']) ? $conf['raccolte'] : RACCOLTE as $b) { $t = scarica($b . $n); if ($t && strlen($t) > 40 && (substr($n, -4) === '.bin' ? substr($t, 0, 4) === 'VIE1' : json_decode($t, true))) { file_put_contents("$f.nuovo", $t); rename("$f.nuovo", $f); break; } }
  }
  clearstatcache(); if (!is_file($f)) no('Dati non ancora disponibili: riprova fra poco.', 503);
  $e = '"' . filemtime($f) . '-' . filesize($f) . '"'; header('Cache-Control: public, max-age=3600'); header('ETag: ' . $e);
  if (isset($_SERVER['HTTP_IF_NONE_MATCH']) && strpos($_SERVER['HTTP_IF_NONE_MATCH'], trim($e, '"')) !== false) { http_response_code(304); exit; }
  if (substr($n, -4) === '.bin') header('Content-Type: application/octet-stream');
  $zip = isset($_SERVER['HTTP_ACCEPT_ENCODING']) && strpos($_SERVER['HTTP_ACCEPT_ENCODING'], 'gzip') !== false && function_exists('gzencode') && !ini_get('zlib.output_compression');
  if (!$zip) { readfile($f); exit; }
  if (!is_file("$f.gz") || filemtime("$f.gz") < filemtime($f)) file_put_contents("$f.gz", gzencode(file_get_contents($f), 6));
  header('Content-Encoding: gzip'); header('Vary: Accept-Encoding'); readfile("$f.gz"); exit;
}
/** Un valore da ricordare, per esempio l'ultima pulizia. */
function memo($k, $v = null) { $r = uno('SELECT v FROM nav_memo WHERE k=?', [$k]); if ($v === null) return $r ? $r['v'] : null; if ($r) q('UPDATE nav_memo SET v=? WHERE k=?', [$v, $k]); else q('INSERT INTO nav_memo(k,v) VALUES(?,?)', [$k, $v]); return $v; }
// --- notifiche push per la pagina messa nella schermata Home (iPhone, Android, computer) ---
function b64u($x) { return rtrim(strtr(base64_encode($x), '+/', '-_'), '='); }
/** Le chiavi con cui il sito si presenta ai servizi di Apple, Google e Mozilla: si creano da sole la prima volta. */
function chiaviPush() {
  $d = memo('push_d'); $x = memo('push_x'); $y = memo('push_y');
  if (!$d) { $k = openssl_pkey_new(['curve_name' => 'prime256v1', 'private_key_type' => OPENSSL_KEYTYPE_EC]); if (!$k) no('Il server non può creare le chiavi delle notifiche.', 500); $e = openssl_pkey_get_details($k)['ec'];
    $p = function ($v) { return bin2hex(str_pad($v, 32, "\0", STR_PAD_LEFT)); }; $d = memo('push_d', $p($e['d'])); $x = memo('push_x', $p($e['x'])); $y = memo('push_y', $p($e['y'])); }
  // la chiave privata nel formato che capisce openssl
  $pem = "-----BEGIN EC PRIVATE KEY-----\n" . chunk_split(base64_encode(hex2bin('30770201010420' . $d . 'a00a06082a8648ce3d030107a14403420004' . $x . $y)), 64, "\n") . "-----END EC PRIVATE KEY-----\n";
  return [$pem, b64u(hex2bin('04' . $x . $y))];
}
/** Solo i servizi di notifica veri: il sito non deve chiamare indirizzi scelti da altri. */
function servizioPush($conf, $u) { $h = parse_url($u); return isset($h['scheme'], $h['host']) && ($h['scheme'] === 'https' && preg_match('/(^|\.)(push\.apple\.com|fcm\.googleapis\.com|push\.services\.mozilla\.com|notify\.windows\.com)$/', $h['host']) || isset($conf['push_prova']) && strpos($u, $conf['push_prova']) === 0); }
/** Scrive l'avviso e sveglia i dispositivi della persona; il testo lo vengono a prendere loro. Un errore qui non deve fermare il resto. */
const AMICIZIE = 1; const VIAGGI = 2; // quali notifiche ha scelto ogni dispositivo
function avvisa($conf, $utente, $tipo, $titolo, $testo) {
  try {
    $d = array_values(array_filter(q('SELECT * FROM nav_push WHERE utente=? ORDER BY creato DESC LIMIT 6', [$utente])->fetchAll(), function ($x) use ($tipo) { return ((int)$x['tipi'] & $tipo) > 0; })); if (!$d || !function_exists('curl_init') || !function_exists('openssl_sign')) return; $ora = time();
    q('DELETE FROM nav_avvisi WHERE quando<?', [$ora - 86400]); q('INSERT INTO nav_avvisi(utente,titolo,testo,quando) VALUES(?,?,?,?)', [$utente, testo($titolo, 110), testo($testo, 180), $ora]); list($pem, $pub) = chiaviPush();
    foreach ($d as $x) { if (!servizioPush($conf, $x['indirizzo'])) continue; $h = parse_url($x['indirizzo']);
      $t = b64u('{"typ":"JWT","alg":"ES256"}') . '.' . b64u(json_encode(['aud' => $h['scheme'] . '://' . $h['host'] . (isset($h['port']) ? ':' . $h['port'] : ''), 'exp' => $ora + 43200, 'sub' => 'https://www.lenotedelfaro.it/app/nav/privacy.html'], JSON_UNESCAPED_SLASHES)); if (!openssl_sign($t, $f, $pem, OPENSSL_ALGO_SHA256)) return;
      // la firma DER diventa due numeri da 32 byte
      $i = 3; $l = ord($f[$i]); $r1 = substr($f, $i + 1, $l); $i += $l + 2; $s1 = substr($f, $i + 1, ord($f[$i])); $j = ''; foreach ([$r1, $s1] as $v) $j .= str_pad(ltrim($v, "\0"), 32, "\0", STR_PAD_LEFT);
      $c = curl_init($x['indirizzo']); curl_setopt_array($c, [CURLOPT_POST => true, CURLOPT_POSTFIELDS => '', CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 4, CURLOPT_CONNECTTIMEOUT => 3, CURLOPT_HTTPHEADER => ['Authorization: vapid t=' . $t . '.' . b64u($j) . ', k=' . $pub, 'TTL: 3600', 'Urgency: high', 'Content-Length: 0']]); curl_exec($c); $s = curl_getinfo($c, CURLINFO_HTTP_CODE); curl_close($c);
      if ($s === 404 || $s === 410) q('DELETE FROM nav_push WHERE id=?', [$x['id']]); // dispositivo che non c'è più
    }
  } catch (Throwable $e) { error_log('navigatore push: ' . $e->getMessage()); }
}
// --- mappe per usare la pagina senza internet ---
/** I file stanno su GitHub, che non li dà alle pagine web: il sito li passa a pezzi, solo quelli in elenco. */
/** L'app Android presa da aggiornamento.zip: chi non riceve l'avviso, o un amico che non ce l'ha ancora, la scarica con il browser. */
function scarica_app($abi) {
  $z = __DIR__ . '/aggiornamento.zip'; $h = @fopen($z, 'rb'); if (!$h) no('Sul sito non c’è ancora l’app: carica aggiornamento.zip.', 404); $lungo = filesize($z);
  fseek($h, max(0, $lungo - 66000)); $coda = stream_get_contents($h); $p = strrpos($coda, "PK\x05\x06"); if ($p === false) no('L’aggiornamento sul sito è incompleto: ricaricalo.', 500);
  $f = unpack('vn/Vbyte/Vda', substr($coda, $p + 10, 10)); fseek($h, $f['da']); $ind = fread($h, max(1, $f['byte'])); $q = 0; $pezzi = [];
  for ($i = 0; $i < $f['n'] && substr($ind, $q, 4) === "PK\x01\x02"; $i++) { $v = unpack('vmetodo/x8/Vcomp/Vintero/vnome/vextra/vnota/x8/Vda', substr($ind, $q + 10, 36)); $pezzi[substr($ind, $q + 46, $v['nome'])] = $v; $q += 46 + $v['nome'] + $v['extra'] + $v['nota']; }
  $apri = function ($n) use ($h, $pezzi) { fseek($h, $pezzi[$n]['da'] + 26); $l = unpack('vnome/vextra', fread($h, 4)); fseek($h, $l['nome'] + $l['extra'], SEEK_CUR); };
  $n = 'app-' . ($abi === 'v7' ? 'armeabi-v7a' : 'arm64-v8a') . '.apk'; if (!isset($pezzi[$n]) || !in_array($pezzi[$n]['metodo'], [0, 8], true)) no('L’app non è nell’aggiornamento caricato sul sito.', 404);
  $nome = ''; if (isset($pezzi['versione.json']) && $pezzi['versione.json']['metodo'] === 0) { $apri('versione.json'); $j = json_decode(fread($h, max(1, min(65536, $pezzi['versione.json']['comp']))), true); if (isset($j['nome']) && preg_match('/^[\d.]{1,12}$/', (string)$j['nome'])) $nome = '-' . $j['nome']; }
  @set_time_limit(600); @ini_set('zlib.output_compression', '0'); while (ob_get_level()) ob_end_clean(); if (function_exists('apache_setenv')) @apache_setenv('no-gzip', '1');
  header('Content-Type: application/vnd.android.package-archive'); header('Content-Disposition: attachment; filename="PartiOra' . $nome . '.apk"'); header('Content-Length: ' . $pezzi[$n]['intero']); header('Cache-Control: no-store'); if ($_SERVER['REQUEST_METHOD'] === 'HEAD') exit;
  $apri($n); $resta = $pezzi[$n]['comp']; $x = $pezzi[$n]['metodo'] === 8 ? inflate_init(ZLIB_ENCODING_RAW) : null;
  while ($resta > 0 && !connection_aborted()) { $d = fread($h, min(262144, $resta)); if ($d === false || $d === '') break; $resta -= strlen($d); echo $x ? inflate_add($x, $d, $resta > 0 ? ZLIB_SYNC_FLUSH : ZLIB_FINISH) : $d; flush(); }
  exit;
}
const PACCHETTI = ['https://github.com/Lenotedelfaro/navigatore-mappe/releases/download/mappe-web/', 'https://github.com/Lenotedelfaro/navigatore-italia/releases/download/mappe-web/'];
const PEZZO = 6291456;
function pezzo($conf, $n) {
  if (!is_string($n) || !preg_match('/^(web-[a-z-]{3,30}\.(pmtiles|txt\.gz)|E\d{1,2}_N\d{2}\.strade|offline\.json)$/', $n)) no('File non in elenco.', 404);
  $da = isset($_GET['da']) ? (int)$_GET['da'] : 0; $l = isset($_GET['n']) ? (int)$_GET['n'] : PEZZO; if ($da < 0 || $l < 1 || $l > PEZZO) no('Pezzo non valido.');
  if (!function_exists('curl_init')) no('Il server non può scaricare le mappe.', 500);
  // un freno leggero, senza archivio: tremila pezzi all'ora per indirizzo bastano per tutta Italia
  $c = cartella($conf); $f = $c . '/freno-' . substr(hash('sha256', (isset($_SERVER['REMOTE_ADDR']) ? $_SERVER['REMOTE_ADDR'] : '') . date('YmdH') . 'mappe'), 0, 20); @file_put_contents($f, '.', FILE_APPEND); clearstatcache(); if (@filesize($f) > 3000) no('Troppi scaricamenti: riprova fra un’ora.', 429);
  if (mt_rand(0, 200) === 0) foreach (glob("$c/freno-*") as $x) if (filemtime($x) < time() - 7200) @unlink($x);
  @set_time_limit(120); @ini_set('zlib.output_compression', '0'); while (ob_get_level()) ob_end_clean(); if (function_exists('apache_setenv')) @apache_setenv('no-gzip', '1');
  foreach (isset($conf['pacchetti']) ? $conf['pacchetti'] : PACCHETTI as $b) { $ok = false; $tot = 0; $dati = '';
    $h = curl_init($b . $n); curl_setopt_array($h, [CURLOPT_FOLLOWLOCATION => true, CURLOPT_TIMEOUT => 110, CURLOPT_CONNECTTIMEOUT => 8, CURLOPT_FAILONERROR => true, CURLOPT_HTTPHEADER => ["Range: bytes=$da-" . ($da + $l - 1)],
      CURLOPT_HEADERFUNCTION => function ($h, $r) use (&$tot) { if (preg_match('~^content-range:\s*bytes \d+-\d+/(\d+)~i', $r, $m)) $tot = (int)$m[1]; return strlen($r); },
      CURLOPT_WRITEFUNCTION => function ($h, $d) use (&$ok, &$tot, $n) { if (!$ok) { if (!$tot) return 0; $ok = true; header('Content-Type: application/octet-stream'); header('X-Totale: ' . $tot); header('Cache-Control: ' . ($n === 'offline.json' ? 'no-store' : 'private, max-age=0')); header('Access-Control-Expose-Headers: X-Totale'); } echo $d; flush(); return strlen($d); }]);
    curl_exec($h); curl_close($h); if ($ok) exit; }
  no('Le mappe non sono raggiungibili: riprova fra poco.', 502);
}
// --- traffico, ricerca e satellite di TomTom: la chiave resta qui, alla pagina non arriva mai ---
/** Le sole richieste ammesse, con i soli parametri che la pagina usa. */
const TT = ['~^/map/1/tile/sat/main/\d{1,2}/\d{1,7}/\d{1,7}\.jpg$~' => [], '~^/traffic/map/4/tile/flow/relative0/\d{1,2}/\d{1,7}/\d{1,7}\.png$~' => [],
  '~^/traffic/services/4/flowSegmentData/relative0/12/json$~' => ['point', 'unit'], '~^/search/2/(search|geocode)/[^/?#]{1,300}\.json$~' => ['typeahead', 'countrySet', 'language', 'limit', 'lat', 'lon'],
  '~^/routing/1/calculateRoute/-?\d{1,3}\.\d{1,6},-?\d{1,3}\.\d{1,6}:-?\d{1,3}\.\d{1,6},-?\d{1,3}\.\d{1,6}/json$~' => ['traffic', 'instructionsType', 'language', 'travelMode', 'routeType', 'sectionType', 'avoid', 'maxAlternatives', 'vehicleHeading']];
/** Freno leggero, senza archivio: tante richieste all'ora per indirizzo. */
function lento($conf, $che, $max) { $c = cartella($conf); $f = $c . '/freno-' . substr(hash('sha256', (isset($_SERVER['REMOTE_ADDR']) ? $_SERVER['REMOTE_ADDR'] : '') . date('YmdH') . $che), 0, 20); @file_put_contents($f, '.', FILE_APPEND); clearstatcache(); if (@filesize($f) > $max) no('Troppe richieste: riprova più tardi.', 429); if (mt_rand(0, 400) === 0) foreach (glob("$c/freno-*") as $x) if (filemtime($x) < time() - 7200) @unlink($x); }
function tomtom($conf, $via, $u, $corpo) {
  $k = isset($conf['tomtom']) ? trim((string)$conf['tomtom']) : ''; if ($k === '' || !function_exists('curl_init')) no('Il traffico non è acceso su questo sito.', 503);
  if (isset($_SERVER['HTTP_SEC_FETCH_SITE']) && $_SERVER['HTTP_SEC_FETCH_SITE'] === 'cross-site') no('Richiesta non valida.', 403); // vale solo per la nostra pagina
  if (!is_string($via) || !is_string($u) || strlen($via) > 500 || strlen($u) > 600) no('Richiesta non valida.'); $ammessi = null; foreach (TT as $m => $p) if (preg_match($m, $via)) $ammessi = $p; if ($ammessi === null) no('Richiesta non valida.', 404);
  $o = ['key=' . rawurlencode($k)]; foreach ($u === '' ? [] : explode('&', $u) as $x) { $x = explode('=', $x, 2); $v = isset($x[1]) ? rawurldecode($x[1]) : ''; if (!in_array($x[0], $ammessi, true) || !preg_match('/^[A-Za-z0-9.,_-]{1,40}$/', $v)) no('Richiesta non valida.'); $o[] = $x[0] . '=' . rawurlencode($v); } if (count($o) > 20) no('Richiesta non valida.');
  preg_match_all('/-?\d{1,3}\.\d{1,6}/', strpos($via, '/routing/') === 0 ? $via : '', $n); foreach ($n[0] as $i => $x) if ($i % 2 ? $x < 4 || $x > 21 : $x < 34 || $x > 49) no('Fuori zona.'); // l'Italia e un po' intorno
  if (strpos($via, '/search/') === 0) { $p = explode('/', $via, 5); $via = "/search/2/{$p[3]}/" . rawurlencode(substr($p[4], 0, -5)) . '.json'; }
  $foto = !$ammessi; lento($conf, $foto ? 'riquadri' : 'tt', $foto ? 9000 : 1200); $manda = null;
  if (isset($corpo['avoidAreas']['rectangles']) && is_array($corpo['avoidAreas']['rectangles']) && strpos($via, '/routing/') === 0) { $l = []; foreach (array_slice($corpo['avoidAreas']['rectangles'], 0, 10) as $r) { $y = []; foreach (['southWestCorner', 'northEastCorner'] as $a) $y[$a] = ['latitude' => numero(isset($r[$a]['latitude']) ? $r[$a]['latitude'] : null, -90, 90), 'longitude' => numero(isset($r[$a]['longitude']) ? $r[$a]['longitude'] : null, -180, 180)]; $l[] = $y; } if ($l) $manda = json_encode(['avoidAreas' => ['rectangles' => $l]]); }
  $scade = ''; $h = curl_init((isset($conf['tomtom_prova']) ? $conf['tomtom_prova'] : 'https://api.tomtom.com') . $via . '?' . implode('&', $o));
  curl_setopt_array($h, [CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => $foto ? 10 : 20, CURLOPT_CONNECTTIMEOUT => 5, CURLOPT_ENCODING => '', CURLOPT_HEADERFUNCTION => function ($h, $r) use (&$scade) { if (preg_match('/^cache-control:\s*([\w=, -]{1,100})\s*$/i', $r, $m)) $scade = $m[1]; return strlen($r); }]);
  if ($manda) curl_setopt_array($h, [CURLOPT_POST => true, CURLOPT_POSTFIELDS => $manda, CURLOPT_HTTPHEADER => ['Content-Type: application/json']]);
  $r = curl_exec($h); $s = (int)curl_getinfo($h, CURLINFO_HTTP_CODE); $t = (string)curl_getinfo($h, CURLINFO_CONTENT_TYPE); curl_close($h);
  if ($r === false || !$s) no('TomTom non risponde.', 502); if ($s !== 200) no("TomTom ha risposto $s.", $s >= 400 && $s < 600 ? $s : 502);
  if ($foto) { header('Content-Type: ' . (strpos($t, 'image/') === 0 ? preg_replace('/[^\w\/+.-].*/', '', $t) : 'application/octet-stream')); header('Cache-Control: ' . ($scade !== '' ? $scade : 'private, max-age=60')); }
  if (!$foto && strlen($r) > 4000 && isset($_SERVER['HTTP_ACCEPT_ENCODING']) && strpos($_SERVER['HTTP_ACCEPT_ENCODING'], 'gzip') !== false && function_exists('gzencode') && !ini_get('zlib.output_compression')) { header('Content-Encoding: gzip'); header('Vary: Accept-Encoding'); $r = gzencode($r, 5); }
  echo $r; exit;
}
// --- storico dei viaggi ---
/** Toglie inizio e fine al percorso: agli amici non si mostra il portone da cui si è partiti. */
function scorcia($s, $via) {
  $p = []; $i = 0; $la = 0; $lo = 0; $n = strlen($s);
  $v = function () use ($s, &$i, $n) { $r = 0; $k = 0; do { if ($i >= $n) return 0; $b = ord($s[$i++]) - 63; $r |= ($b & 31) << $k; $k += 5; } while ($b >= 32); return $r & 1 ? ~($r >> 1) : $r >> 1; };
  while ($i < $n) { $la += $v(); $lo += $v(); $p[] = [$la, $lo]; }
  $d = function ($a, $b) { return hypot(($b[0] - $a[0]) * 1.1132, ($b[1] - $a[1]) * 1.1132 * cos(deg2rad($a[0] / 1e5))); }; $tot = 0; for ($i = 1; $i < count($p); $i++) $tot += $d($p[$i - 1], $p[$i]); if ($tot < $via * 4) return '';
  foreach ([0, 1] as $giro) { $r = $via; while (count($p) > 2) { $x = $d($p[0], $p[1]); if ($x > $r) { $k = $r / $x; $p[0] = [(int)round($p[0][0] + ($p[1][0] - $p[0][0]) * $k), (int)round($p[0][1] + ($p[1][1] - $p[0][1]) * $k)]; break; } $r -= $x; array_shift($p); } $p = array_reverse($p); }
  $o = ''; $la = $lo = 0; $w = function ($x) use (&$o) { $x = $x < 0 ? ~($x << 1) : $x << 1; while ($x >= 32) { $o .= chr((32 | ($x & 31)) + 63); $x >>= 5; } $o .= chr($x + 63); }; foreach ($p as $q) { $w($q[0] - $la); $w($q[1] - $lo); $la = $q[0]; $lo = $q[1]; } return $o;
}
/** Una volta al giorno toglie ciò che è vecchio, così l'archivio non cresce senza fine. */
/** Un account fermo da 24 mesi si cancella; un mese prima arriva un avviso. */
const FERMO = 730;
function fermi($conf, $ora) {
  foreach (q('SELECT id FROM nav_utenti WHERE visto<? AND avvisato>0 AND avvisato<? LIMIT 50', [$ora - FERMO * 86400, $ora - 30 * 86400])->fetchAll() as $u) cancella((int)$u['id']);
  foreach (q('SELECT id,nome,email FROM nav_utenti WHERE visto<? AND avvisato=0 LIMIT 20', [$ora - (FERMO - 30) * 86400])->fetchAll() as $u) {
    q('UPDATE nav_utenti SET avvisato=? WHERE id=?', [$ora, $u['id']]);
    avvisa($conf, (int)$u['id'], AMICIZIE | VIAGGI, 'Il tuo account sta per scadere', 'Non lo usi da quasi due anni: apri PartiOra entro 30 giorni per tenerlo.');
    if (function_exists('mail') && empty($conf['senza_posta'])) @mail($u['email'], '=?UTF-8?B?' . base64_encode('PartiOra: il tuo account sta per scadere') . '?=',
      "Ciao {$u['nome']},\n\nnon usi il tuo account PartiOra da quasi due anni. Per proteggere i tuoi dati, tra 30 giorni lo cancelliamo insieme ad amicizie, viaggi e storico.\n\nSe vuoi tenerlo, apri PartiOra ed entra con Google: https://www.lenotedelfaro.it/app/nav/partiora.html\n\nSe non ti serve più, non devi fare nulla.\n",
      "From: PartiOra <" . (isset($conf['mittente']) ? $conf['mittente'] : 'noreply@lenotedelfaro.it') . ">\r\nMIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: 8bit");
  }
}
function pulizia($conf, $ora) {
  if ((int)memo('pulizia') > $ora - 86400) return; memo('pulizia', $ora);
  q('DELETE FROM nav_tratti WHERE agg<?', [$ora - 120 * 86400]); q('DELETE FROM nav_posti WHERE agg<?', [$ora - 365 * 86400]); q('DELETE FROM nav_passati WHERE quando<?', [$ora - 60 * 86400]);
  q('DELETE FROM nav_storico WHERE inizio<?', [$ora - 400 * 86400]); q('DELETE FROM nav_chiavi WHERE usata<?', [$ora - 180 * 86400]); q('DELETE FROM nav_avvisi WHERE quando<?', [$ora - 86400]); q('DELETE FROM nav_segnali WHERE agg<?', [$ora - 10800]); q('DELETE FROM nav_inviti WHERE scade<?', [$ora]); q('DELETE FROM nav_freno WHERE quando<?', [$ora - 86400]);
  fermi($conf, $ora);
  $n = uno('SELECT COUNT(*) n FROM nav_tratti'); // limite di sicurezza: meno di 100 MB per tutta Italia
  if ($n['n'] > 900000) { $t = uno('SELECT agg FROM nav_tratti ORDER BY agg LIMIT 1 OFFSET 200000'); q('DELETE FROM nav_tratti WHERE agg<=?', [$t['agg']]); }
}

// --- accesso di prova, per chi controlla l'app prima di pubblicarla ---
/** Nome utente e impronta della password stanno in accesso-prova.php, che si carica a parte: senza quel file l'accesso è spento. */
function accessoProva() { $f = __DIR__ . '/accesso-prova.php'; if (!is_file($f)) return null; ob_start(); try { $p = @include $f; } catch (Throwable $e) { $p = null; } ob_end_clean(); return is_array($p) && !empty($p['utente']) && is_string($p['utente']) && !empty($p['impronta']) && is_string($p['impronta']) && strpos($p['impronta'], '$2') === 0 ? $p : null; }
/** Chi entra così ha una chiave che comincia per "prova": ogni sua richiesta usa un archivio a parte, con persone inventate. Gli iscritti veri non li vede e non li tocca. */
function suProva($conf) { return ['mysql' => null, 'admin' => [], 'di_prova' => true, 'senza_posta' => true] + $conf; }
/** Percorsi inventati su strade vere: metri, secondi, linea. */
const STRADE_PROVA = [
  'Roma' => [7351, 1123, 'X3N2fkZncmhrQW9FfklnRXxEb0FqSH1AZkFPckFhQ3hDZUV3SHFCbENZdkBackF0Q2JGa0JmQ2VFZlB7UmRNd0FRRXFDdUBFSWxBakBsRnpEdkpKYENdfEJxSGRQe0ZuQmlGRnNAfkBwQ3BQZkJ0Rlx+Rn5Cfk1FdEBfS3xCZ0BsQGdHaEJ9Skh5SXlAa0JcT1xKcElpSH5DYUJqQmtBbENjRWpceUJkR19HfEpPfkZ1SkFfQXJAP3pBX09yRnNAT19LbkJhQHtCd0BLYUFyQEdoQWpBZEx5QWBBZ0h0QQ=='],
  'Milano-Monza' => [15989, 1716, 'YXpydEdpfWR3QG5AcUVtRnVGbFFhZUBhT3lOUF9EZ0lxVWVTX1hnRXdKZ0JpUWtCX0lxSGtOeWxCX25DeUFpRmNDcWFAe0JhRXVFVHNEeEhlQmxBe2JAekVvS2NAX050SWtJfEF3SGVCcUpxUG9DcUJ5RHNAdVd4SHNQZEx3WW5DYUZ7QG9eYVBnTmNbY0R1QntEUWdGckJ5RmpIX0V8XX1PfGJAeUBkQF9BdUJiQ2NHYWxBfWdBc01tTGlgQHtUa0diRnVAaUV8QHlKZUVpQHVAbkRjQGVC'],
  'Bologna-Firenze' => [104347, 5398, 'cWRxbkd9ZGZkQXdBaFJ5XGtGdEBsWXVKdkZvQnZZYklqU3tlQHBsQnJabFRockBocEFwXmpfQl9IbGJAY01iUmZKc0FgVXxdclBsZUBjRW5FckBjTWJ6QXN3QX52QHlKZGlAfWJAbnRDYGBAYGpFYGRCYmNAdEN0SnJKakZ0aEB0TGZKbG1BY1tiX0BvWmByQ2FfQWhYc0B6ekB4eEBidEF8bUBgdUB+R3JyQGhxQH5NbFZ+X0B6dENiTnZeYnlAdmFBcmNCbGRBeGVCaWVAYlhgRmptQGxlQGZ5QHxLbmNCc3FBbGJBb1R+b0FgR3BtQWJhQHp2QXFTdnlCbl9AanxAdUF8eEBjYEB4akNzckNyfkVhakNiXl9IZnhBfGdAdnNAdHFBfGlAeFlmYUJabGdBYGdAYGhBeFJgfkNZcHxAYlJmW2tNeGtBY2pBenxAbUF8eER2Z0RqdUBwX0FkfUBgSHBfQHhvQHRVeE50akFlVm5VYEN+ZkRkcEN+RnNGbUBnUWZvRH1yR2pMd3xAYFpmR3JWdWxBdld1VWhad3hAfFV3V3lacWlCel5oWWBHZkthSWpFfkR0Qg=='],
  'Napoli-Salerno' => [55558, 2783, 'fWJqeEZ5bGJ2QWdGVmVJY2dCeGVAa0VoWXtoQWZAX0xpQmJJaU9nakF4VXl2QGZyQGNgQnRSe1l+ZEJja0FqdUB1d0B0aEJhdUFmaEBvfEBiXmlecmxCYXhIeEZvX0FkbEFtYURgWntQckhfTVN1ZENtT2toQXRYb35AbnxAX3BHfUN1YkBrW3F8QHNDfX5EZUlfXHlGYXRAXH1SclxlYkFLfWBEeF9Ae19CcFtjY0B4W31OaltvXXZVa2hAbmBBZV5wZEB5WHpPa0J2UGdmQHpJeUl4ZEB5TH5WckdoTW9FeFh7ZEBLd1JzUmdKY1BxY0BrV29jQWdKcXVAfU9CZGNAaWVAZmNAbk10TGliQHtIX0c='],
  'Roma-Tivoli' => [31655, 2104, 'X3N2fkZncmhrQWVDakZiSX5JaFNzX0BgRnhEbkhhUV9Fc0VqTm1uQGxEe0BiQWVDdUZlRmNCakJ3WGdWa0ZzZEB5U3VfQFt1S2hFbVZsRHdKVHFGZUV1akBxS2FrQH1JaXZAZ0x7aUB7UGFsQHVXaWlCY017bUBvTXtfQGFdfXJAa0VjUnVBb1BgQ3FpQW1CZ3ZBfEVlWGJUa2hAdEJzTmRAYVJ1QWNUZ2RAX3FDY0ZtckBnS3tzSVxvTWxKZVFkQHNGY0JnRHFGYUB9W25Xe1ZwQ2tMeUJjWHdAX0RtQmlCZ05pQm1DZXZAc09zSXdEfUV9YUB5RGdLbUFxVWpBc3dAbU5fS3FHbU5xRm9ZfUZzSWFIYUVtSXFNZkZ6QHZAY0J9QW9DfkNtRm5FfEI=']];
function sciogli($s) { $p = []; $i = 0; $la = 0; $lo = 0; $n = strlen($s); $v = function () use ($s, &$i, $n) { $r = 0; $k = 0; do { if ($i >= $n) return 0; $b = ord($s[$i++]) - 63; $r |= ($b & 31) << $k; $k += 5; } while ($b >= 32); return $r & 1 ? ~($r >> 1) : $r >> 1; }; while ($i < $n) { $la += $v(); $lo += $v(); $p[] = [$la, $lo]; } return $p; }
function annoda($p, $per) { $o = ''; $la = $lo = 0; $w = function ($x) use (&$o) { $x = $x < 0 ? ~($x << 1) : $x << 1; while ($x >= 32) { $o .= chr((32 | ($x & 31)) + 63); $x >>= 5; } $o .= chr($x + 63); }; foreach ($p as $q) { $w($q[0] * $per - $la); $w($q[1] * $per - $lo); $la = $q[0] * $per; $lo = $q[1] * $per; } return $o; }
/** Rimette a posto l'archivio di prova: lo si fa a ogni accesso, così chi controlla trova sempre le stesse cose. */
function semina($ora) {
  global $db; $db->beginTransaction(); foreach (['utenti', 'amici', 'viaggi', 'km', 'segnali', 'tratti', 'posti', 'passati', 'push', 'avvisi', 'storico', 'chiuse', 'inviti', 'luoghi', 'sbagliati', 'consensi'] as $t) q("DELETE FROM nav_$t");
  // nome, amicizia con chi prova, classifica, storico, chilometri del mese e in tutto, città, paesi
  $chi = [['Account di prova', '', 2, 0, 0, 0, 0, 0], ['Marco', 'amici', 2, 2, 812, 9340, 41, 96], ['Giulia', 'amici', 2, 1, 534, 6120, 28, 73], ['Luca', 'amici', 1, 2, 391, 4875, 22, 60], ['Elena', 'amici', 0, 0, 0, 0, 0, 0], ['Sara', 'attesa', 2, 0, 275, 3010, 15, 38], ['Davide', '', 2, 0, 1120, 12450, 52, 131], ['Chiara', '', 2, 0, 640, 7015, 33, 80], ['Paolo', '', 2, 0, 188, 2260, 9, 27], ['Anna', '', 2, 0, 97, 1480, 7, 19], ['Matteo', '', 0, 0, 0, 0, 0, 0]];
  foreach ($chi as $i => $x) { $n = $i + 1; $nome = $i ? $x[0] . ' (prova)' : $x[0];
    q('INSERT INTO nav_utenti(id,google,email,nome,codice,creato,visto,attivo,presenza,gara,accordo,trovabile,storico,mostrafoto,scelte) VALUES(?,?,?,?,?,?,?,?,1,?,?,1,?,0,?)', [$n, "prova-$n", ($i ? strtolower($x[0]) : 'account') . '@prova.invalid', $nome, 'PRVA' . sprintf('%04d', 2000 + $n), $ora - 90 * 86400, $ora, 0, $x[2], $ora - 80 * 86400, $x[3], $ora - 80 * 86400]);
    if ($x[1]) q('INSERT INTO nav_amici(a,b,stato,creato) VALUES(?,1,?,?)', [$n, $x[1], $ora - 60 * 86400]);
    if ($i && $x[2]) q('INSERT INTO nav_km(utente,disp,mese,m_mese,m_tot,citta,paesi) VALUES(?,?,?,?,?,?,?)', [$n, sprintf('%016x', $n), date('Y-m', $ora), $x[4] * 1000, $x[5] * 1000, $x[6], $x[7]]); }
  foreach ([[2, 'Bologna-Firenze', 1, 'Bologna', 'Firenze'], [2, 'Roma', 3, 'Roma', 'Roma'], [2, 'Roma-Tivoli', 6, 'Roma', 'Tivoli'], [4, 'Napoli-Salerno', 2, 'Napoli', 'Salerno'], [4, 'Milano-Monza', 9, 'Milano', 'Monza']] as $i => $v) { list($m, $s, $l) = STRADE_PROVA[$v[1]]; $da = $ora - $v[2] * 86400 - 3600 * ($i + 2);
    q('INSERT INTO nav_storico(utente,id,inizio,fine,modo,metri,secondi,massima,da,a,comda,coma,linea) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)', [$v[0], sprintf('%012x', $i + 1), $da, $da + $s, 'auto', $m, $s, $m > 40000 ? 124 : 71, $v[3], $v[4], $v[3], $v[4], base64_decode($l)]); }
  foreach ([['fontana', 'Fontanella di prova', 'Piazza del Popolo, Roma', 41.91085, 12.47640], ['mangiare', 'Trattoria di prova', 'Trastevere, Roma', 41.88960, 12.46990], ['panorama', 'Belvedere di prova', 'Gianicolo, Roma', 41.89160, 12.46120], ['parcheggio', 'Parcheggio di prova', 'Stazione Centrale, Milano', 45.48450, 9.20250], ['bar', 'Bar di prova', 'Piazza Maggiore, Bologna', 44.49380, 11.34300], ['sosta', 'Area di sosta di prova', 'Lungomare, Napoli', 40.83060, 14.24800]] as $i => $x)
    q('INSERT INTO nav_luoghi(utente,zona,tipo,nome,dove,lat,lon,creato) VALUES(?,?,?,?,?,?,?,?)', [2 + $i % 4, (int)floor($x[3]) * 100 + (int)floor($x[4]), $x[0], $x[1], $x[2], $x[3], $x[4], $ora - 30 * 86400]);
  $db->commit();
}
/** Due amici inventati sono sempre in viaggio: la posizione avanza con l'orologio e ricomincia alla fine del percorso. */
function muoviProva($ora) {
  q('UPDATE nav_utenti SET attivo=? WHERE id IN (2,3,4)', [$ora]); q('UPDATE nav_km SET mese=? WHERE utente>1 AND mese<>?', [date('Y-m', $ora), date('Y-m', $ora)]);
  foreach ([[2, 'Roma', 'Stadio Olimpico'], [3, 'Milano-Monza', 'Autodromo di Monza']] as $v) { if (!uno('SELECT id FROM nav_utenti WHERE id=?', [$v[0]])) continue;
    list($m, $s, $l) = STRADE_PROVA[$v[1]]; $p = sciogli(base64_decode($l)); $d = [0]; for ($i = 1; $i < count($p); $i++) $d[$i] = $d[$i - 1] + hypot(($p[$i][0] - $p[$i - 1][0]) * 1.1132, ($p[$i][1] - $p[$i - 1][1]) * 1.1132 * cos(deg2rad($p[$i][0] / 1e5))); $tot = end($d); $vel = $tot / $s;
    $at = fmod(microtime(true) * $vel, $tot); $i = 1; while ($i < count($p) - 1 && $d[$i] < $at) $i++; $t = $d[$i] > $d[$i - 1] ? ($at - $d[$i - 1]) / ($d[$i] - $d[$i - 1]) : 0; $la = $p[$i - 1][0] + ($p[$i][0] - $p[$i - 1][0]) * $t; $lo = $p[$i - 1][1] + ($p[$i][1] - $p[$i - 1][1]) * $t;
    $dir = fmod(rad2deg(atan2(($p[$i][1] - $p[$i - 1][1]) * cos(deg2rad($la / 1e5)), $p[$i][0] - $p[$i - 1][0])) + 360, 360); $f = end($p);
    q('DELETE FROM nav_viaggi WHERE utente=?', [$v[0]]); q('INSERT INTO nav_viaggi(utente,meta,dati,posto,inizio,agg) VALUES(?,?,?,?,?,?)', [$v[0], $v[2], json_encode(['percorso' => annoda($p, 10), 'modo' => 'auto', 'mlat' => $f[0] / 1e5, 'mlon' => $f[1] / 1e5]), posto(['lat' => $la / 1e5, 'lon' => $lo / 1e5, 'dir' => $dir, 'secondi' => ($tot - $at) / $vel, 'metri' => $tot - $at, 'vel' => $vel]), $ora - (int)($at / $vel), $ora]); }
}

try {
  if (!$conf) no('Manca il file config.php.', 500);
  if ($_SERVER['REQUEST_METHOD'] === 'GET' && isset($_GET['dati']) && in_array($_GET['dati'], ['prezzi.json', 'farmacie.json', 'strada.json', 'turni.json', 'vietate.bin'], true)) raccolta($conf, $_GET['dati']);
  if ($_SERVER['REQUEST_METHOD'] === 'GET' && isset($_GET['pezzo'])) pezzo($conf, $_GET['pezzo']);
  if ($_SERVER['REQUEST_METHOD'] === 'GET' && isset($_GET['tt'])) tomtom($conf, $_GET['tt'], '', null);
  if (in_array($_SERVER['REQUEST_METHOD'], ['GET', 'HEAD'], true) && isset($_GET['app'])) scarica_app($_GET['app']);
  if ($_SERVER['REQUEST_METHOD'] !== 'POST') no('PartiOra: servizio attivo.', 405);
  $corpo = file_get_contents('php://input', false, null, 0, 60001); if (strlen($corpo) > 60000) no('Richiesta troppo grande.', 413);
  $r = json_decode($corpo, true); if (!is_array($r) || !isset($r['azione']) || !is_string($r['azione'])) no('Richiesta non valida.');
  $ora = time(); $az = $r['azione'];
  if ($az === 'base') { $k = isset($conf['tomtom']) ? trim((string)$conf['tomtom']) : ''; esci(['autore' => AUTORE[0] === '%' ? '' : AUTORE] + (empty($r['tt']) ? ['tomtom' => $k] : ['traffico' => $k !== '' && function_exists('curl_init')]) + ['pagina' => pagina(), 'prova' => (bool)accessoProva()]); } // uguale per tutti, senza accesso. L'app e la pagina fino alla 2.3 chiedono ancora la chiave, dalla 2.4 la pagina no
  if ($az === 'tt') tomtom($conf, isset($r['via']) ? $r['via'] : null, isset($r['u']) ? $r['u'] : '', isset($r['corpo']) && is_array($r['corpo']) ? $r['corpo'] : null); // con le coordinate nel corpo, i registri del server non le conservano
  $diProva = $az === 'entra_prova' || $az !== 'entra' && isset($r['chiave']) && is_string($r['chiave']) && strpos($r['chiave'], 'prova') === 0;
  if ($diProva) { $prova = accessoProva(); if (!$prova) no('L’accesso di prova è spento.', $az === 'entra_prova' ? 403 : 401); $conf = suProva($conf); }
  $db = archivio($conf);
  if ($diProva && in_array($az, ['elenco', 'segui', 'classifica'], true)) muoviProva($ora);
  if ($az === 'segnali') { // autovelox mobili segnalati nelle ultime tre ore, senza dire da chi
    $s = numero(isset($r['s']) ? $r['s'] : null, -90, 90); $w = numero(isset($r['w']) ? $r['w'] : null, -180, 180); $n = numero(isset($r['n']) ? $r['n'] : null, -90, 90); $e = numero(isset($r['e']) ? $r['e'] : null, -180, 180); $l = [];
    foreach (q('SELECT * FROM nav_segnali WHERE agg>? AND lat>=? AND lat<=? AND lon>=? AND lon<=? ORDER BY agg DESC LIMIT 300', [$ora - 10800, $s, $n, $w, $e])->fetchAll() as $x) $l[] = ['id' => (int)$x['id'], 'lat' => (float)$x['lat'], 'lon' => (float)$x['lon'], 'dir' => (int)$x['dir'], 'fa' => $ora - (int)$x['agg'], 'si' => (int)$x['si']];
    esci(['segnali' => $l]);
  }
  if ($az === 'chiuse') { // tratti dove non si passa, detti da almeno due persone o da chi gestisce il sito
    $l = []; foreach (q('SELECT gruppo, MAX(dati) dati, COUNT(DISTINCT utente) n, MAX(capo) c FROM nav_chiuse GROUP BY gruppo HAVING COUNT(DISTINCT utente)>1 OR MAX(capo)=1 ORDER BY gruppo DESC LIMIT 5000')->fetchAll() as $x) $l[] = json_decode($x['dati'], true); esci(['chiuse' => $l]);
  }
  if ($az === 'strade') { // solo tratti e luoghi di almeno tre persone diverse: nessuno si riconosce. Ogni zona è un grado di latitudine e longitudine
    $o = []; foreach (array_slice(isset($r['zone']) && is_array($r['zone']) ? $r['zone'] : [], 0, 8) as $z) { $z = (int)$z; $l = []; $p = [];
      foreach (q('SELECT cella,fascia,n,metri,secondi FROM nav_tratti WHERE zona=? AND persone>=3 AND agg>? ORDER BY n DESC LIMIT 15000', [$z, $ora - 120 * 86400])->fetchAll(PDO::FETCH_NUM) as $x) $l[] = array_map('intval', $x);
      foreach (q('SELECT tipo,lat,lon,persone,n FROM nav_posti WHERE zona=? AND persone>=3 AND agg>? ORDER BY persone DESC LIMIT 3000', [$z, $ora - 365 * 86400])->fetchAll(PDO::FETCH_NUM) as $x) $p[] = [$x[0], (float)$x[1], (float)$x[2], (int)$x[3], (int)$x[4]];
      $o[(string)$z] = ['strade' => $l, 'posti' => $p]; }
    esci(['zone' => (object)$o]);
  }

  if ($az === 'luoghi') { // luoghi aggiunti dagli iscritti, senza dire da chi. Ogni zona è un grado di latitudine e longitudine
    $o = []; foreach (array_slice(isset($r['zone']) && is_array($r['zone']) ? $r['zone'] : [], 0, 9) as $z) { $z = (int)$z; $l = [];
      foreach (q('SELECT l.id,l.tipo,l.nome,l.dove,l.lat,l.lon FROM nav_luoghi l JOIN nav_utenti u ON u.id=l.utente WHERE l.zona=? AND u.bloccato=0 AND ' . VISTO . ' ORDER BY l.id DESC LIMIT 5000', [$z])->fetchAll(PDO::FETCH_NUM) as $x) $l[] = [(int)$x[0], $x[1], $x[2], $x[3], (float)$x[4], (float)$x[5]];
      $o[(string)$z] = $l; }
    esci(['zone' => (object)$o]);
  }

  if ($az === 'avvisi') { // lo chiede il dispositivo appena svegliato, con il suo segreto
    $x = uno('SELECT * FROM nav_push WHERE segreto=?', [hash('sha256', isset($r['segreto']) && is_string($r['segreto']) ? $r['segreto'] : '-')]); if (!$x) esci(['avvisi' => []]);
    $l = q('SELECT id,titolo,testo FROM nav_avvisi WHERE utente=? AND quando>? ORDER BY id DESC LIMIT 5', [$x['utente'], $ora - 3600])->fetchAll(); esci(['avvisi' => array_map(function ($a) { return ['id' => (int)$a['id'], 'titolo' => $a['titolo'], 'testo' => $a['testo']]; }, $l)]);
  }

  if ($az === 'chi_invita') { // il nome di chi ha mandato il link, da mostrare prima dell'accesso
    freno('inv:' . hash('sha256', (isset($_SERVER['REMOTE_ADDR']) ? $_SERVER['REMOTE_ADDR'] : '') . 'nav'), 60, 3600); $u = invito(isset($r['codice']) ? $r['codice'] : ''); if (!$u) no('Questo invito è scaduto: chiedine uno nuovo.', 404); esci(['nome' => $u['nome'], 'foto' => ritratto($u)]);
  }

  if ($az === 'entra_prova') {
    freno('ip:' . hash('sha256', (isset($_SERVER['REMOTE_ADDR']) ? $_SERVER['REMOTE_ADDR'] : '') . 'nav'), 20, 3600); $w = isset($r['password']) && is_string($r['password']) && strlen($r['password']) <= 72 ? $r['password'] : '';
    if (!password_verify($w, $prova['impronta']) || !hash_equals(strtolower($prova['utente']), strtolower(testo(isset($r['utente']) ? $r['utente'] : '', 60)))) no('Nome utente o password non corretti.', 403);
    semina($ora); $k = 'prova' . caso(32); q('DELETE FROM nav_chiavi WHERE usata<?', [$ora - 30 * 86400]); q('INSERT INTO nav_chiavi(impronta,utente,usata) VALUES(?,1,?)', [hash('sha256', $k), $ora]); esci(['chiave' => $k, 'io' => scheda(uno('SELECT * FROM nav_utenti WHERE id=1'))]);
  }

  if ($az === 'entra') {
    freno('ip:' . hash('sha256', (isset($_SERVER['REMOTE_ADDR']) ? $_SERVER['REMOTE_ADDR'] : '') . 'nav'), 30, 3600);
    $g = google($conf, isset($r['gettone']) ? $r['gettone'] : ''); $u = uno('SELECT * FROM nav_utenti WHERE google=?', [$g['sub']]);
    if (!$u) { // codice amico senza lettere che si confondono
      do { $c = parola(8); } while (uno('SELECT id FROM nav_utenti WHERE codice=?', [$c]));
      q('INSERT INTO nav_utenti(google,email,nome,codice,creato,visto) VALUES(?,?,?,?,?,?)', [$g['sub'], $g['email'], $g['nome'], $c, $ora, $ora]); $u = uno('SELECT * FROM nav_utenti WHERE google=?', [$g['sub']]);
    } else q('UPDATE nav_utenti SET email=?, visto=?, avvisato=0 WHERE id=?', [$g['email'], $ora, $u['id']]);
    q('UPDATE nav_utenti SET foto=? WHERE id=?', [$g['foto'], $u['id']]); $u['foto'] = $g['foto'];
    if ($u['bloccato']) no('Questa utenza è sospesa.', 403);
    if (!empty($r['accordo']) && !$u['accordo']) { q('UPDATE nav_utenti SET accordo=? WHERE id=?', [$ora, $u['id']]); $u['accordo'] = $ora; if (!empty($r['foto']) && (int)$u['mostrafoto'] < 0) { q('UPDATE nav_utenti SET mostrafoto=1 WHERE id=?', [$u['id']]); $u['mostrafoto'] = 1; } }
    if (!empty($r['gara']) && (int)$r['gara'] === 2 && !(int)$u['gara'] && empty($r['scelte'])) { q('UPDATE nav_utenti SET gara=2 WHERE id=?', [$u['id']]); $u['gara'] = 2; }
    // dalla 2.0 foto e classifica si scelgono una per una; chi non le ha ancora scelte riceve la domanda dall'app
    if (!empty($r['scelte']) && !$u['scelte']) { $u['mostrafoto'] = empty($r['foto']) ? 0 : 1; $u['gara'] = max(0, min(2, (int)(isset($r['gara']) ? $r['gara'] : 0))); $u['scelte'] = $ora; q('UPDATE nav_utenti SET mostrafoto=?, gara=?, scelte=? WHERE id=?', [$u['mostrafoto'], $u['gara'], $ora, $u['id']]); }
    if ($u['accordo']) { annota($u['id'], 'elenco', 1); annota($u['id'], 'foto', (int)$u['mostrafoto'] === 1 ? 1 : 0); annota($u['id'], 'classifica', $u['gara']); }
    $k = caso(32); q('DELETE FROM nav_chiavi WHERE usata<?', [$ora - 180 * 86400]); q('INSERT INTO nav_chiavi(impronta,utente,usata) VALUES(?,?,?)', [hash('sha256', $k), $u['id'], $ora]);
    esci(['chiave' => $k, 'io' => scheda($u)]);
  }

  $me = io($r); $id = $me['id']; $altro = isset($r['id']) ? (int)$r['id'] : 0;
  switch ($az) {
    case 'elenco':
      if ($me['presenza'] && !empty($r['presente'])) q('UPDATE nav_utenti SET attivo=? WHERE id=?', [$ora, $id]);
      pulizia($conf, $ora); q('DELETE FROM nav_viaggi WHERE agg<?', [$ora - 3600]); $amici = []; $arrivate = []; $inviate = []; $bloccati = [];
      foreach (q('SELECT * FROM nav_amici WHERE a=? OR b=?', [$id, $id])->fetchAll() as $l) {
        $mia = (int)$l['a'] === $id; $u = uno('SELECT * FROM nav_utenti WHERE id=?', [$mia ? $l['b'] : $l['a']]); if (!$u) continue; $v = ['id' => (int)$u['id'], 'nome' => $u['nome'], 'foto' => ritratto($u)];
        if ($l['stato'] === 'blocco') { if ($mia) $bloccati[] = $v; continue; }
        if ($l['stato'] === 'attesa') { if ($mia) $inviate[] = $v; else $arrivate[] = $v + ['email' => $u['email']]; continue; }
        $v['mostro'] = (bool)$l[$mia ? 'a_mostra' : 'b_mostra']; $v['viaggio'] = null; $v['storico'] = (int)$u['storico'] === 2 && $l[$mia ? 'b_mostra' : 'a_mostra'] && !$u['bloccato']; $v['online'] = $u['presenza'] && !$u['bloccato'] && $u['attivo'] > $ora - 120;
        if ($l[$mia ? 'b_mostra' : 'a_mostra'] && !$u['bloccato']) { $t = uno('SELECT * FROM nav_viaggi WHERE utente=? AND agg>?', [$u['id'], $ora - 900]); if ($t) $v['viaggio'] = json_decode($t['dati'], true) + ['meta' => $t['meta'], 'inizio' => (int)$t['inizio']] + daVedere($t); }
        $amici[] = $v;
      }
      usort($amici, function ($x, $y) { return $x['viaggio'] && !$y['viaggio'] ? -1 : ($y['viaggio'] && !$x['viaggio'] ? 1 : strcasecmp($x['nome'], $y['nome'])); });
      // chi ho invitato e non ha ancora accettato compare solo come "in attesa", senza il nome vero
      esci(['io' => scheda($me), 'amici' => $amici, 'arrivate' => $arrivate, 'inviate' => count($inviate), 'bloccati' => $bloccati, 'admin' => in_array($me['email'], array_map('strtolower', $conf['admin']), true)]);
    case 'preferenze':
      foreach (['presenza' => 'presenza', 'accordo' => 'elenco', 'trovabile' => 'elenco', 'foto' => 'foto', 'gara' => 'classifica', 'storico' => 'storico'] as $k => $cosa) if (isset($r[$k])) annota($id, $cosa, $k === 'gara' || $k === 'storico' ? max(0, min(2, (int)$r[$k])) : (empty($r[$k]) ? 0 : 1));
      if (!empty($r['scelte'])) q('UPDATE nav_utenti SET scelte=? WHERE id=?', [$ora, $id]);
      if (isset($r['presenza'])) q('UPDATE nav_utenti SET presenza=?, attivo=0 WHERE id=?', [empty($r['presenza']) ? 0 : 1, $id]);
      if (!empty($r['accordo'])) q('UPDATE nav_utenti SET accordo=? WHERE id=? AND accordo=0', [$ora, $id]);
      if (isset($r['foto'])) { q('UPDATE nav_utenti SET mostrafoto=? WHERE id=?', [empty($r['foto']) ? 0 : 1, $id]); }
      if (isset($r['storico'])) { $s = max(0, min(2, (int)$r['storico'])); q('UPDATE nav_utenti SET storico=? WHERE id=?', [$s, $id]); if (!$s) q('DELETE FROM nav_storico WHERE utente=?', [$id]); }
      if (isset($r['trovabile'])) q('UPDATE nav_utenti SET trovabile=? WHERE id=?', [empty($r['trovabile']) ? 0 : 1, $id]);
      if (isset($r['gara'])) { q('UPDATE nav_utenti SET gara=? WHERE id=?', [max(0, min(2, (int)$r['gara'])), $id]); if (empty($r['gara'])) q('DELETE FROM nav_km WHERE utente=?', [$id]); }
      esci(['ok' => true] + (!empty($r['foto']) && $me['foto'] === '' && !$diProva ? ['serve' => true] : [])); // serve: la foto arriva solo rientrando con Google
    case 'storico': // i miei viaggi, oppure quelli di un amico che ha scelto di mostrarli
      $u = $me; $di = isset($r['di']) ? (int)$r['di'] : 0; $prima = isset($r['prima']) ? (int)$r['prima'] : $ora + 86400;
      if ($di && $di !== $id) { $l = legame($id, $di); $u = uno('SELECT * FROM nav_utenti WHERE id=?', [$di]); if (!$l || $l['stato'] !== 'amici' || !$u || $u['bloccato'] || (int)$u['storico'] !== 2 || !$l[(int)$l['a'] === $di ? 'a_mostra' : 'b_mostra']) no('Questa persona non mostra il suo storico.', 403); } else $di = 0;
      $o = []; $l = q('SELECT * FROM nav_storico WHERE utente=? AND inizio<? ORDER BY inizio DESC LIMIT 41', [$u['id'], $prima])->fetchAll();
      foreach (array_slice($l, 0, 40) as $x) $o[] = ['id' => trim($x['id']), 'i' => (int)$x['inizio'], 'f' => (int)$x['fine'], 'm' => $x['modo'], 'k' => (int)$x['metri'], 's' => (int)$x['secondi']] + ($di ? ['da' => $x['comda'], 'a' => $x['coma'], 'p' => scorcia($x['linea'], 200)] : ['x' => (int)$x['massima'], 'da' => $x['da'], 'a' => $x['a'], 'ca' => $x['comda'], 'cb' => $x['coma'], 'p' => $x['linea']]);
      esci(['viaggi' => $o, 'altri' => count($l) > 40]);
    case 'storico_manda':
      if (!$me['storico']) no('Lo storico è solo su questo dispositivo.', 403); freno("storico:$id", 400, 86400);
      foreach (array_slice(isset($r['viaggi']) && is_array($r['viaggi']) ? $r['viaggi'] : [], 0, 40) as $v) { if (!is_array($v)) continue; $k = preg_replace('/[^a-f0-9]/', '', isset($v['id']) && is_string($v['id']) ? $v['id'] : ''); if (strlen($k) !== 12) continue;
        $g = function ($n, $a, $b) use ($v) { return (int)round(numero(isset($v[$n]) ? $v[$n] : null, $a, $b)); }; $p = isset($v['p']) && is_string($v['p']) && strlen($v['p']) < 6000 && preg_match('/^[\x3f-\x7e]*$/', $v['p']) ? $v['p'] : ''; $i = $g('i', $ora - 400 * 86400, $ora + 86400); $m = isset($v['m']) && in_array($v['m'], ['auto', 'moto', 'piedi'], true) ? $v['m'] : 'auto'; $T = function ($n, $l) use ($v) { return testo(isset($v[$n]) ? $v[$n] : '', $l); };
        q('DELETE FROM nav_storico WHERE utente=? AND id=?', [$id, $k]); q('INSERT INTO nav_storico(utente,id,inizio,fine,modo,metri,secondi,massima,da,a,comda,coma,linea) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)', [$id, $k, $i, $g('f', $i, $i + 5 * 86400), $m, $g('k', 1000, 5e6), $g('s', 0, 5e5), $g('x', 0, 400), $T('da', 80), $T('a', 80), $T('ca', 60), $T('cb', 60), $p]); }
      // restano gli ultimi seicento
      $n = uno('SELECT inizio FROM nav_storico WHERE utente=? ORDER BY inizio DESC LIMIT 1 OFFSET 600', [$id]); if ($n) q('DELETE FROM nav_storico WHERE utente=? AND inizio<=?', [$id, $n['inizio']]);
      esci(['ids' => array_map('trim', q('SELECT id FROM nav_storico WHERE utente=?', [$id])->fetchAll(PDO::FETCH_COLUMN)), 'dal' => $n ? (int)$n['inizio'] : 0]);
    case 'storico_togli':
      if (!empty($r['tutti'])) q('DELETE FROM nav_storico WHERE utente=?', [$id]); else foreach (array_slice(isset($r['ids']) && is_array($r['ids']) ? $r['ids'] : [], 0, 200) as $k) if (is_string($k)) q('DELETE FROM nav_storico WHERE utente=? AND id=?', [$id, $k]);
      esci(['ok' => true]);
    case 'chiudi': // qui non si passa
      freno("chiudi:$id", 40, 86400); $c = []; foreach ([0, 2, 4] as $i) { $c[] = round(numero(isset($r['tratto'][$i]) ? $r['tratto'][$i] : null, 35, 48), 5); $c[] = round(numero(isset($r['tratto'][$i + 1]) ? $r['tratto'][$i + 1] : null, 6, 19), 5); }
      if (abs($c[2] - $c[4]) > .02 || abs($c[3] - $c[5]) > .02) no('Dati non validi.'); $capo = in_array($me['email'], array_map('strtolower', $conf['admin']), true) ? 1 : 0;
      q('DELETE FROM nav_chiuse WHERE utente=? AND ABS(lat-?)<0.0002 AND ABS(lon-?)<0.0003', [$id, $c[0], $c[1]]); $v = uno('SELECT gruppo FROM nav_chiuse WHERE ABS(lat-?)<0.0002 AND ABS(lon-?)<0.0003 LIMIT 1', [$c[0], $c[1]]);
      q('INSERT INTO nav_chiuse(gruppo,utente,capo,lat,lon,dati,nome,creato) VALUES(?,?,?,?,?,?,?,?)', [$v ? $v['gruppo'] : 0, $id, $capo, $c[0], $c[1], json_encode($c), testo(isset($r['nome']) ? $r['nome'] : '', 80), $ora]); if (!$v) { $n = $db->lastInsertId(); q('UPDATE nav_chiuse SET gruppo=? WHERE id=?', [$n, $n]); }
      esci(['ok' => true]);
    case 'riapri':
      q('DELETE FROM nav_chiuse WHERE utente=? AND ABS(lat-?)<0.0002 AND ABS(lon-?)<0.0003', [$id, numero(isset($r['lat']) ? $r['lat'] : null, 35, 48), numero(isset($r['lon']) ? $r['lon'] : null, 6, 19)]); esci(['ok' => true]);
    case 'km': // solo totali, mai i luoghi: e solo di chi partecipa alla classifica
      if (!$me['gara']) esci(['ok' => false]);
      $dsp = preg_replace('/[^a-f0-9]/', '', isset($r['disp']) && is_string($r['disp']) ? $r['disp'] : ''); $mese = isset($r['mese']) && is_string($r['mese']) && preg_match('/^20\d\d-[01]\d$/', $r['mese']) ? $r['mese'] : date('Y-m'); if (strlen($dsp) !== 16) no('Dati non validi.');
      q('DELETE FROM nav_km WHERE utente=? AND disp=?', [$id, $dsp]); $k = uno('SELECT COUNT(*) n FROM nav_km WHERE utente=?', [$id]); if ($k['n'] >= 8) { $x = uno('SELECT disp FROM nav_km WHERE utente=? ORDER BY m_tot, disp LIMIT 1', [$id]); q('DELETE FROM nav_km WHERE utente=? AND disp=?', [$id, $x['disp']]); } // oltre otto dispositivi si toglie quello con meno strada, non tutti
      q('INSERT INTO nav_km(utente,disp,mese,m_mese,m_tot,citta,paesi) VALUES(?,?,?,?,?,?,?)', [$id, $dsp, $mese, (int)numero($r['m_mese'], 0, 1e8), (int)numero($r['m_tot'], 0, 2e9), (int)numero($r['citta'], 0, 9000), (int)numero($r['paesi'], 0, 9000)]); esci(['ok' => true]);
    case 'classifica': // io e gli amici che partecipano, oppure tutti quelli che hanno scelto di comparire a tutti
      if (!empty($r['tutti'])) {
        freno("classifica:$id", 400, 3600); $l = []; $mese = date('Y-m'); $per = !empty($r['mese']) ? 'mm' : 'mt'; $n = 0; $io = 0;
        foreach (q("SELECT u.*, COALESCE(SUM(k.m_tot),0) mt, COALESCE(SUM(CASE WHEN k.mese=? THEN k.m_mese ELSE 0 END),0) mm FROM nav_utenti u LEFT JOIN nav_km k ON k.utente=u.id WHERE u.gara=2 AND u.bloccato=0 GROUP BY u.id ORDER BY $per DESC, u.id LIMIT 5000", [$mese])->fetchAll() as $u) {
          $n++; $mio = (int)$u['id'] === $id; if ($mio) $io = $n; if ($n > 100 && !$mio) continue;
          $x = ['nome' => $u['nome'], 'foto' => ritratto($u), 'io' => $mio, 'mese' => (int)$u['mm'], 'totale' => (int)$u['mt'], 'pos' => $n];
          if (!$mio && $u['trovabile'] && $u['accordo'] && $me['accordo']) { $a = legame($id, $u['id']); if (!$a || $a['stato'] !== 'blocco') { $x['id'] = (int)$u['id']; $x['stato'] = !$a ? '' : ($a['stato'] === 'amici' ? 'amico' : ((int)$a['a'] === $id ? 'inviata' : 'arrivata')); } }
          $l[] = $x; }
        // chi è in elenco ma non mostra i chilometri si vede in fondo, senza numeri: il nome è già pubblico fra gli iscritti
        if ($me['accordo']) foreach (q('SELECT * FROM nav_utenti WHERE id<>? AND gara<>2 AND bloccato=0 AND accordo>0 AND trovabile=1 ORDER BY LOWER(nome), id LIMIT 200', [$id])->fetchAll() as $u) { $a = legame($id, $u['id']); if ($a && $a['stato'] === 'blocco') continue;
          $l[] = ['nome' => $u['nome'], 'foto' => ritratto($u), 'io' => false, 'mese' => null, 'totale' => null, 'pos' => 0, 'id' => (int)$u['id'], 'stato' => !$a ? '' : ($a['stato'] === 'amici' ? 'amico' : ((int)$a['a'] === $id ? 'inviata' : 'arrivata'))]; }
        esci(['classifica' => $l, 'partecipanti' => $n, 'posizione' => $io, 'partecipo' => (int)$me['gara'] === 2]);
      }
      $l = []; $ids = [$id]; foreach (q("SELECT a,b FROM nav_amici WHERE stato='amici' AND (a=? OR b=?)", [$id, $id])->fetchAll() as $a) $ids[] = (int)$a['a'] === $id ? (int)$a['b'] : (int)$a['a'];
      foreach ($ids as $i) { $u = uno('SELECT * FROM nav_utenti WHERE id=? AND gara>0 AND bloccato=0', [$i]); if (!$u) continue; $x = ['nome' => $u['nome'], 'foto' => ritratto($u), 'io' => $i === $id, 'mese' => 0, 'totale' => 0, 'citta' => 0, 'paesi' => 0];
        foreach (q('SELECT * FROM nav_km WHERE utente=?', [$i])->fetchAll() as $k) { if ($k['mese'] === date('Y-m')) $x['mese'] += (int)$k['m_mese']; $x['totale'] += (int)$k['m_tot']; $x['citta'] = max($x['citta'], (int)$k['citta']); $x['paesi'] = max($x['paesi'], (int)$k['paesi']); } $l[] = $x; }
      esci(['classifica' => $l, 'partecipo' => (bool)$me['gara']]);
    case 'push': // attiva, spegne o chiede la chiave per attivare
      if (!empty($r['spegni'])) { q('DELETE FROM nav_push WHERE utente=? AND id=?', [$id, sha1(isset($r['indirizzo']) && is_string($r['indirizzo']) ? $r['indirizzo'] : '')]); esci(['ok' => true]); }
      if (empty($r['indirizzo'])) { list(, $pub) = chiaviPush(); esci(['chiave' => $pub]); }
      if (!is_string($r['indirizzo']) || strlen($r['indirizzo']) > 1500 || !servizioPush($conf, $r['indirizzo'])) no('Questo browser non può ricevere notifiche.'); freno("push:$id", 30, 86400);
      $i = sha1($r['indirizzo']); if (!empty($r['prova'])) { if (uno('SELECT id FROM nav_push WHERE id=? AND utente=?', [$i, $id])) avvisa($conf, $id, 3, 'Notifiche attive', 'Ti avviso per amicizie e viaggi degli amici.'); esci(['ok' => true]); }
      $tipi = isset($r['tipi']) ? (int)$r['tipi'] & 3 : 3; if (!empty($r['cambia'])) { q('UPDATE nav_push SET tipi=? WHERE id=? AND utente=?', [$tipi, $i, $id]); esci(['ok' => true]); }
      $k = caso(24); q('DELETE FROM nav_push WHERE id=?', [$i]); q('INSERT INTO nav_push(id,utente,indirizzo,segreto,tipi,creato) VALUES(?,?,?,?,?,?)', [$i, $id, $r['indirizzo'], hash('sha256', $k), $tipi, $ora]);
      esci(['segreto' => $k]);
    case 'nome':
      $n = testo(isset($r['nome']) ? $r['nome'] : '', 40); if ($n === '') no('Scrivi un nome.'); q('UPDATE nav_utenti SET nome=? WHERE id=?', [$n, $id]); esci(['ok' => true]);
    case 'cerca': // iscritti che hanno accettato di comparire nell'elenco
      if (!$me['accordo']) no('Prima accetta le condizioni nella pagina Amici.', 403);
      freno("cerca:$id", 300, 3600); $t = testo(isset($r['testo']) ? $r['testo'] : '', 60); $e = strtolower($t); $come = '%' . strtr($t, ['!' => '!!', '%' => '!%', '_' => '!_']) . '%';
      $l = []; $da = isset($r['da']) ? max(0, (int)$r['da']) : 0; $sql = 'SELECT * FROM nav_utenti WHERE id<>? AND bloccato=0 AND accordo>0 AND trovabile=1'; $p = [$id];
      // per nome basta una parte; per email serve l'indirizzo intero oppure tutta la parte prima della chiocciola
      if ($t !== '') { $sql .= " AND (nome LIKE ? ESCAPE '!' OR email=? OR email LIKE ? ESCAPE '!')"; array_push($p, $come, $e, strpos($e, '@') === false ? strtr($e, ['!' => '!!', '%' => '!%', '_' => '!_']) . '@%' : $e); }
      foreach (q($sql . ' ORDER BY LOWER(nome), id LIMIT 3000', $p)->fetchAll() as $u) {
        $a = legame($id, $u['id']); if ($a && $a['stato'] === 'blocco') continue;
        $l[] = ['id' => (int)$u['id'], 'nome' => $u['nome'], 'email' => velata($u['email']), 'foto' => ritratto($u), 'stato' => !$a ? '' : ($a['stato'] === 'amici' ? 'amico' : ((int)$a['a'] === $id ? 'inviata' : 'arrivata'))];
      }
      esci(['iscritti' => array_slice($l, $da, 60), 'altri' => count($l) > $da + 60, 'totale' => count($l)]);
    case 'link': // invito da mandare con un messaggio: lo stesso per qualche giorno, poi cambia
      q('DELETE FROM nav_inviti WHERE scade<?', [$ora]); $i = uno('SELECT * FROM nav_inviti WHERE utente=? AND scade>? ORDER BY scade DESC', [$id, $ora + 4 * 86400]);
      if (!$i) { freno("link:$id", 10, 86400); do { $c = parola(12); } while (uno('SELECT codice FROM nav_inviti WHERE codice=?', [$c])); q('INSERT INTO nav_inviti(codice,utente,scade) VALUES(?,?,?)', [$c, $id, $ora + 7 * 86400]); } else $c = $i['codice'];
      esci(['codice' => $c, 'giorni' => 7]);
    case 'accetta': // chi ha ricevuto il link diventa subito amico di chi l'ha mandato
      freno("accetta:$id", 40, 86400); $u = invito(isset($r['codice']) ? $r['codice'] : ''); if (!$u) no('Questo invito è scaduto: chiedine uno nuovo.', 404); if ((int)$u['id'] === $id) no('Questo invito è il tuo: mandalo a un amico.');
      if (!$me['accordo']) no('Prima accetta le condizioni nella pagina Amici.', 403);
      $l = legame($id, $u['id']); if ($l && $l['stato'] === 'blocco') no('Questo invito è scaduto: chiedine uno nuovo.', 404);
      if (!$l) q('INSERT INTO nav_amici(a,b,stato,creato) VALUES(?,?,?,?)', [$u['id'], $id, 'amici', $ora]); elseif ($l['stato'] === 'attesa') q("UPDATE nav_amici SET stato='amici' WHERE a=? AND b=?", [$l['a'], $l['b']]);
      if (!$l || $l['stato'] !== 'amici') avvisa($conf, (int)$u['id'], AMICIZIE, 'Nuovo amico', $me['nome'] . ' ha accettato il tuo invito: ora vedete i viaggi l\'uno dell\'altro.');
      esci(['ok' => true, 'nome' => $u['nome']]);
    case 'invita':
      freno("invita:$id", 60, 86400); $c = testo(isset($r['chi']) ? $r['chi'] : '', 190);
      if ($altro) { // scelto dall'elenco: vale solo per chi ci compare
        if (!$me['accordo']) no('Prima accetta le condizioni nella pagina Amici.', 403); if ($altro === $id) no('Questo sei tu.');
        $u = uno('SELECT * FROM nav_utenti WHERE id=? AND bloccato=0 AND accordo>0 AND trovabile=1', [$altro]); if (!$u) no('Persona non trovata.', 404); $c = $u['email'];
      }
      $u = strpos($c, '@') ? uno('SELECT * FROM nav_utenti WHERE email=?', [strtolower($c)]) : uno('SELECT * FROM nav_utenti WHERE codice=?', [strtoupper(preg_replace('/[^A-Za-z0-9]/', '', $c))]);
      if ($u && (int)$u['id'] === $id) no('Questo invito è il tuo: mandalo a un amico.');
      // la risposta è sempre la stessa: non si può scoprire chi è iscritto
      if ($u) { $l = legame($id, $u['id']); if (!$l) { q('INSERT INTO nav_amici(a,b,stato,creato) VALUES(?,?,?,?)', [$id, $u['id'], 'attesa', $ora]); avvisa($conf, (int)$u['id'], AMICIZIE, 'Richiesta di amicizia', $me['nome'] . ' vuole la tua amicizia su PartiOra.'); } elseif ($l['stato'] === 'attesa' && (int)$l['b'] === $id) q("UPDATE nav_amici SET stato='amici' WHERE a=? AND b=?", [$l['a'], $l['b']]); }
      esci(['ok' => true]);
    case 'rispondi':
      $l = uno("SELECT * FROM nav_amici WHERE a=? AND b=? AND stato='attesa'", [$altro, $id]); if (!$l) no('Questa richiesta non c\'è più.', 404);
      if (!empty($r['si'])) { q("UPDATE nav_amici SET stato='amici' WHERE a=? AND b=?", [$altro, $id]); avvisa($conf, $altro, AMICIZIE, 'Amicizia accettata', 'Ora tu e ' . $me['nome'] . ' vedete i viaggi l\'uno dell\'altro.'); } else q('DELETE FROM nav_amici WHERE a=? AND b=?', [$altro, $id]); esci(['ok' => true]);
    case 'elimina': // vale per entrambi: da subito nessuno dei due vede più l'altro
      q("DELETE FROM nav_amici WHERE ((a=? AND b=?) OR (a=? AND b=?)) AND NOT (stato='blocco' AND a<>?)", [$id, $altro, $altro, $id, $id]); esci(['ok' => true]);
    case 'blocca':
      $l = legame($id, $altro); if (!$l) no('Persona non trovata.', 404); if ($l['stato'] === 'blocco' && (int)$l['a'] !== $id) no('Persona non trovata.', 404);
      q('DELETE FROM nav_amici WHERE a=? AND b=?', [$l['a'], $l['b']]); q('INSERT INTO nav_amici(a,b,stato,creato) VALUES(?,?,?,?)', [$id, $altro, 'blocco', $ora]); esci(['ok' => true]);
    case 'mostra':
      $m = empty($r['si']) ? 0 : 1; q('UPDATE nav_amici SET a_mostra=? WHERE a=? AND b=?', [$m, $id, $altro]); q('UPDATE nav_amici SET b_mostra=? WHERE b=? AND a=?', [$m, $id, $altro]); esci(['ok' => true]);
    case 'viaggio':
      $p = isset($r['percorso']) ? $r['percorso'] : ''; if (!is_string($p) || strlen($p) > 20000 || preg_match('/[^\x3F-\x7E]/', $p)) no('Percorso non valido.');
      $modo = isset($r['modo']) && in_array($r['modo'], ['auto', 'moto', 'piedi'], true) ? $r['modo'] : 'auto';
      $d = json_encode(['percorso' => $p, 'modo' => $modo, 'mlat' => round(numero(isset($r['mlat']) ? $r['mlat'] : null, -90, 90), 5), 'mlon' => round(numero(isset($r['mlon']) ? $r['mlon'] : null, -180, 180), 5)]);
      $prima = uno('SELECT inizio FROM nav_viaggi WHERE utente=? AND agg>?', [$id, $ora - 1800]);
      q('DELETE FROM nav_viaggi WHERE utente=?', [$id]); q('INSERT INTO nav_viaggi(utente,meta,dati,posto,inizio,agg) VALUES(?,?,?,?,?,?)', [$id, testo(isset($r['meta']) ? $r['meta'] : '', 100), $d, posto($r), $ora, $ora]);
      if (!$prima && (int)memo("via:$id") < $ora - 1800) { memo("via:$id", $ora); // un avviso solo a partenza, non a ogni ricalcolo
        foreach (q("SELECT a,b FROM nav_amici WHERE stato='amici' AND ((a=? AND a_mostra=1) OR (b=? AND b_mostra=1)) LIMIT 30", [$id, $id])->fetchAll() as $x) avvisa($conf, (int)$x['a'] === $id ? (int)$x['b'] : (int)$x['a'], VIAGGI, $me['nome'] . ' è in viaggio', 'Verso ' . testo(isset($r['meta']) ? $r['meta'] : '', 80) . '. Tocca per seguirlo sulla mappa.'); }
      $n = uno("SELECT COUNT(*) n FROM nav_amici WHERE stato='amici' AND ((a=? AND a_mostra=1) OR (b=? AND b_mostra=1))", [$id, $id]); esci(['ok' => true, 'amici' => (int)$n['n']]);
    case 'segnala': // autovelox mobile visto adesso
      freno("segnala:$id", 12, 3600); $la = round(numero(isset($r['lat']) ? $r['lat'] : null, 35, 48), 5); $lo = round(numero(isset($r['lon']) ? $r['lon'] : null, 6, 19), 5); $dir = ((int)round(numero(isset($r['dir']) ? $r['dir'] : 0, -360, 720)) % 360 + 360) % 360;
      q('DELETE FROM nav_segnali WHERE agg<?', [$ora - 10800]); $gia = null;
      foreach (q('SELECT * FROM nav_segnali WHERE lat>? AND lat<? AND lon>? AND lon<?', [$la - 0.004, $la + 0.004, $lo - 0.005, $lo + 0.005])->fetchAll() as $x) { $a = abs((int)$x['dir'] - $dir); if (min($a, 360 - $a) < 70) $gia = $x; }
      if ($gia) { if ((int)$gia['utente'] !== $id) q('UPDATE nav_segnali SET si=si+1, agg=? WHERE id=?', [$ora, $gia['id']]); }
      else q('INSERT INTO nav_segnali(tipo,lat,lon,dir,utente,creato,agg) VALUES(?,?,?,?,?,?,?)', ['velox', $la, $lo, $dir, $id, $ora, $ora]);
      esci(['ok' => true]);
    case 'conferma': // "c'è ancora?"
      freno("conferma:$id", 60, 3600); $x = uno('SELECT * FROM nav_segnali WHERE id=?', [$altro]); if (!$x) esci(['ok' => true]);
      if (!empty($r['si'])) q('UPDATE nav_segnali SET si=si+1, agg=? WHERE id=?', [$ora, $altro]);
      elseif ((int)$x['utente'] === $id || (int)$x['nono'] + 1 >= 2 || (int)$x['si'] < 2) q('DELETE FROM nav_segnali WHERE id=?', [$altro]);
      else q('UPDATE nav_segnali SET nono=nono+1 WHERE id=?', [$altro]);
      esci(['ok' => true]);
    case 'impara': // metri e secondi per quadretto di strada, mandati a viaggio finito
      if (empty($r['griglia']) || (int)$r['griglia'] !== 2) esci(['ok' => true, 'tratti' => 0]); // la 1.2 copriva solo il Lazio, con un'altra numerazione
      freno("impara:$id", 60, 86400); $t = isset($r['tratti']) && is_array($r['tratti']) ? $r['tratti'] : []; if (count($t) > 1500) no('Troppi dati.');
      $sale = memo('sale'); if (!$sale) $sale = memo('sale', caso(16)); $db->beginTransaction(); $n = 0;
      foreach ($t as $x) {
        if (!is_array($x) || count($x) < 4) continue; list($c, $f, $me, $se) = array_map('intval', array_values($x)); $v = $se > 0 ? $me / $se : 0;
        if ($c < 0 || $c >= 220800000 || $f < 0 || $f > 9 || $me < 90 || $me > 2000 || $se < 2 || $se > 420 || $v > 55) continue;
        // la zona si ricava dal quadretto: 4600 colonne da 0,0027 gradi, partendo da 35,3 nord e 6,4 est
        $k8 = intdiv($c, 8); $zona = (int)floor(35.3 + (intdiv($k8, 4600) + 0.5) * 0.002) * 100 + (int)floor(6.4 + ($k8 % 4600 + 0.5) * 0.0027);
        // per contare persone diverse basta un'impronta che cambia a ogni tratto: non si può ricostruire un viaggio
        $h = substr(hash_hmac('sha256', "$c:$f:$id", $sale), 0, 20); $nuova = !uno('SELECT quando FROM nav_passati WHERE impronta=?', [$h]); if ($nuova) q('INSERT INTO nav_passati(impronta,quando) VALUES(?,?)', [$h, $ora]);
        $p = uno('SELECT * FROM nav_tratti WHERE cella=? AND fascia=?', [$c, $f]);
        if (!$p) q('INSERT INTO nav_tratti(cella,fascia,zona,n,metri,secondi,persone,agg) VALUES(?,?,?,1,?,?,1,?)', [$c, $f, $zona, $me, $se, $ora]);
        else { $k = (int)$p['n'] >= 40 ? 2 : 1; // le misure nuove contano più di quelle vecchie
          q('UPDATE nav_tratti SET n=?, metri=?, secondi=?, persone=?, agg=? WHERE cella=? AND fascia=?', [intdiv((int)$p['n'], $k) + 1, intdiv((int)$p['metri'], $k) + $me, intdiv((int)$p['secondi'], $k) + $se, min(99, (int)$p['persone'] + ($nuova ? 1 : 0)), $ora, $c, $f]); }
        $n++;
      }
      $db->commit(); esci(['ok' => true, 'tratti' => $n]);
    case 'visita': // locali e distributori in cui si è arrivati: conta solo il luogo, mai chi
      freno("visita:$id", 40, 86400); $sale = memo('sale'); if (!$sale) $sale = memo('sale', caso(16)); $db->beginTransaction();
      foreach (array_slice(isset($r['luoghi']) && is_array($r['luoghi']) ? $r['luoghi'] : [], 0, 60) as $x) {
        if (!is_array($x) || count($x) < 3) continue; list($t, $la, $lo) = array_values($x); if (!in_array($t, ['benzinaio', 'pizzerie', 'bar', 'ristoranti', 'commerciali', 'parcheggi', 'ricarica'], true) || !is_numeric($la) || !is_numeric($lo) || $la < 35.3 || $la > 47.3 || $lo < 6.4 || $lo > 18.8) continue;
        $la = round((float)$la, 4); $lo = round((float)$lo, 4); $k = sprintf('%s:%.4F:%.4F', $t, $la, $lo); $zona = (int)floor($la) * 100 + (int)floor($lo);
        $h = substr(hash_hmac('sha256', "$k:$id", $sale), 0, 20); $nuova = !uno('SELECT quando FROM nav_passati WHERE impronta=?', [$h]); if ($nuova) q('INSERT INTO nav_passati(impronta,quando) VALUES(?,?)', [$h, $ora]);
        if (uno('SELECT n FROM nav_posti WHERE chiave=?', [$k])) q('UPDATE nav_posti SET n=n+1, persone=persone+?, agg=? WHERE chiave=?', [$nuova ? 1 : 0, $ora, $k]); else q('INSERT INTO nav_posti(chiave,zona,tipo,lat,lon,n,persone,agg) VALUES(?,?,?,?,?,1,1,?)', [$k, $zona, $t, $la, $lo, $ora]);
      }
      $db->commit(); esci(['ok' => true]);
    case 'luogo_aggiungi': // da questo momento lo vedono tutti
      freno("luogo:$id", 20, 86400); $la = round(numero(isset($r['lat']) ? $r['lat'] : null, 35.3, 47.3), 5); $lo = round(numero(isset($r['lon']) ? $r['lon'] : null, 6.4, 18.8), 5); $nome = scritta(isset($r['nome']) ? $r['nome'] : '', 2, 60); $dove = scritta(isset($r['dove']) ? $r['dove'] : '', 0, 80); $t = isset($r['tipo']) && in_array($r['tipo'], TIPI_LUOGO, true) ? $r['tipo'] : 'altro'; $zona = (int)floor($la) * 100 + (int)floor($lo); $piccolo = function ($t) { return function_exists('mb_strtolower') ? mb_strtolower($t) : strtolower($t); };
      foreach (q('SELECT l.id,l.nome,l.utente FROM nav_luoghi l WHERE l.zona=? AND ABS(l.lat-?)<0.0008 AND ABS(l.lon-?)<0.0011 AND ' . VISTO, [$zona, $la, $lo])->fetchAll() as $x) if ($piccolo($x['nome']) === $piccolo($nome)) no('Questo luogo c’è già.', 409);
      q('INSERT INTO nav_luoghi(utente,zona,tipo,nome,dove,lat,lon,creato) VALUES(?,?,?,?,?,?,?,?)', [$id, $zona, $t, $nome, $dove, $la, $lo, $ora]); esci(['id' => (int)$db->lastInsertId(), 'zona' => $zona]);
    case 'luogo_togli': $x = uno('SELECT id FROM nav_luoghi WHERE id=? AND utente=?', [(int)(isset($r['luogo']) ? $r['luogo'] : 0), $id]); if (!$x) no('Puoi togliere solo i luoghi aggiunti da te.', 403); q('DELETE FROM nav_sbagliati WHERE luogo=?', [$x['id']]); q('DELETE FROM nav_luoghi WHERE id=?', [$x['id']]); esci(['ok' => true]);
    case 'luogo_segnala': // non c'è più, è nel posto sbagliato o non dovrebbe esserci
      freno("sbagliato:$id", 30, 86400); $x = uno('SELECT id,utente FROM nav_luoghi WHERE id=?', [(int)(isset($r['luogo']) ? $r['luogo'] : 0)]); if (!$x) no('Questo luogo è già stato tolto.', 404); if ((int)$x['utente'] === $id) no('L’hai aggiunto tu: puoi toglierlo.');
      $m = isset($r['motivo']) && in_array($r['motivo'], ['chiuso', 'posizione', 'offensivo'], true) ? $r['motivo'] : 'chiuso'; if (!uno('SELECT luogo FROM nav_sbagliati WHERE luogo=? AND utente=?', [$x['id'], $id])) q('INSERT INTO nav_sbagliati(luogo,utente,motivo,quando) VALUES(?,?,?,?)', [$x['id'], $id, $m, $ora]); esci(['ok' => true]);
    case 'miei_luoghi': $l = []; foreach (q('SELECT l.*, ' . VISTO . ' visto FROM nav_luoghi l WHERE l.utente=? ORDER BY l.id DESC LIMIT 1000', [$id])->fetchAll() as $x) $l[] = ['id' => (int)$x['id'], 'tipo' => $x['tipo'], 'nome' => $x['nome'], 'dove' => $x['dove'], 'lat' => (float)$x['lat'], 'lon' => (float)$x['lon'], 'visto' => (bool)$x['visto']]; esci(['luoghi' => $l]);
    case 'posizione': $x = q('UPDATE nav_viaggi SET posto=?, agg=? WHERE utente=?', [posto($r), $ora, $id]); esci(['ok' => (bool)uno('SELECT utente FROM nav_viaggi WHERE utente=?', [$id]), 'guarda' => (int)memo("vede:$id") > $ora - 45]); // guarda: un amico ha la mappa aperta, conviene mandarla più spesso
    case 'segui': // solo le posizioni degli amici in viaggio, da chiedere spesso
      $l = []; foreach (q("SELECT * FROM nav_amici WHERE stato='amici' AND ((a=? AND b_mostra=1) OR (b=? AND a_mostra=1)) LIMIT 100", [$id, $id])->fetchAll() as $a) { $chi = (int)$a['a'] === $id ? (int)$a['b'] : (int)$a['a'];
        $t = uno('SELECT v.* FROM nav_viaggi v JOIN nav_utenti u ON u.id=v.utente WHERE v.utente=? AND v.agg>? AND u.bloccato=0', [$chi, $ora - 900]); if ($t) $l[] = ['id' => $chi] + daVedere($t); }
      esci(['viaggi' => $l]);
    case 'fine': q('DELETE FROM nav_viaggi WHERE utente=?', [$id]); esci(['ok' => true]);
    case 'esci': q('DELETE FROM nav_viaggi WHERE utente=?', [$id]); q('DELETE FROM nav_chiavi WHERE impronta=?', [$me['impronta']]); esci(['ok' => true]);
    case 'miei_dati': // tutto quello che il sito conserva su chi lo chiede, in un file leggibile
      freno("miei:$id", 10, 86400); $q = function ($t) { return $t ? date('c', (int)$t) : null; }; $righe = function ($s, $p, $f) { return array_map($f, q($s, $p)->fetchAll()); };
      esci(['creato' => $q($ora), 'titolare' => 'https://www.lenotedelfaro.it/app/nav/privacy.html',
        'utenza' => ['nome' => $me['nome'], 'email' => $me['email'], 'foto' => $me['foto'], 'iscritto' => $q($me['creato']), 'ultimo_accesso' => $q($me['visto'])],
        'scelte' => ['elenco' => $me['accordo'] && $me['trovabile'] ? 'visibile' : 'non visibile', 'foto' => (int)$me['mostrafoto'] === 1 ? 'visibile' : 'non visibile', 'classifica' => ['nessuno', 'solo amici', 'tutti gli iscritti'][max(0, min(2, (int)$me['gara']))], 'storico' => ['solo sul dispositivo', 'nel profilo', 'anche agli amici'][max(0, min(2, (int)$me['storico']))], 'presenza' => $me['presenza'] ? 'visibile agli amici' : 'non visibile'],
        'cronologia_scelte' => $righe('SELECT cosa,valore,quando FROM nav_consensi WHERE utente=? ORDER BY id', [$id], function ($x) use ($q) { return ['cosa' => $x['cosa'], 'valore' => (int)$x['valore'], 'quando' => $q($x['quando'])]; }),
        'amicizie' => $righe('SELECT u.nome,m.stato,m.creato,m.a FROM nav_amici m JOIN nav_utenti u ON u.id=CASE WHEN m.a=? THEN m.b ELSE m.a END WHERE (m.a=? OR m.b=?) AND NOT (m.stato=\'blocco\' AND m.a<>?)', [$id, $id, $id, $id], function ($x) use ($q, $id) { $mia = (int)$x['a'] === $id; return ['nome' => $x['stato'] === 'attesa' && $mia ? 'in attesa di risposta' : $x['nome'], 'stato' => $x['stato'], 'da' => $q($x['creato'])]; }),
        'viaggio_in_corso' => $righe('SELECT meta,dati,posto,inizio FROM nav_viaggi WHERE utente=?', [$id], function ($x) use ($q) { return ['meta' => $x['meta'], 'inizio' => $q($x['inizio']), 'posizione' => json_decode($x['posto'], true), 'percorso' => json_decode($x['dati'], true)]; }),
        'viaggi' => $righe('SELECT inizio,fine,modo,metri,secondi,massima,da,a,comda,coma,linea FROM nav_storico WHERE utente=? ORDER BY inizio', [$id], function ($x) use ($q) { return ['inizio' => $q($x['inizio']), 'fine' => $q($x['fine']), 'mezzo' => $x['modo'], 'metri' => (int)$x['metri'], 'secondi' => (int)$x['secondi'], 'velocita_massima' => (int)$x['massima'], 'partenza' => trim($x['da'] . ', ' . $x['comda'], ', '), 'arrivo' => trim($x['a'] . ', ' . $x['coma'], ', '), 'percorso' => $x['linea']]; }),
        'chilometri' => $righe('SELECT mese,m_mese,m_tot,citta,paesi FROM nav_km WHERE utente=?', [$id], function ($x) { return ['mese' => $x['mese'], 'metri_nel_mese' => (int)$x['m_mese'], 'metri_totali' => (int)$x['m_tot'], 'citta' => (int)$x['citta'], 'paesi' => (int)$x['paesi']]; }),
        'strade_chiuse_segnalate' => $righe('SELECT nome,lat,lon,creato FROM nav_chiuse WHERE utente=?', [$id], function ($x) use ($q) { return ['nome' => $x['nome'], 'lat' => (float)$x['lat'], 'lon' => (float)$x['lon'], 'quando' => $q($x['creato'])]; }),
        'luoghi_aggiunti_per_tutti' => $righe('SELECT nome,tipo,dove,lat,lon,creato FROM nav_luoghi WHERE utente=?', [$id], function ($x) use ($q) { return ['nome' => $x['nome'], 'categoria' => $x['tipo'], 'dove' => $x['dove'], 'lat' => (float)$x['lat'], 'lon' => (float)$x['lon'], 'quando' => $q($x['creato'])]; }),
        'luoghi_segnalati_come_sbagliati' => $righe('SELECT l.nome,s.motivo,s.quando FROM nav_sbagliati s JOIN nav_luoghi l ON l.id=s.luogo WHERE s.utente=?', [$id], function ($x) use ($q) { return ['nome' => $x['nome'], 'motivo' => $x['motivo'], 'quando' => $q($x['quando'])]; }),
        'autovelox_segnalati' => $righe('SELECT lat,lon,creato FROM nav_segnali WHERE utente=?', [$id], function ($x) use ($q) { return ['lat' => (float)$x['lat'], 'lon' => (float)$x['lon'], 'quando' => $q($x['creato'])]; }),
        'dispositivi_con_notifiche' => $righe('SELECT indirizzo,creato FROM nav_push WHERE utente=?', [$id], function ($x) use ($q) { return ['servizio' => parse_url($x['indirizzo'], PHP_URL_HOST), 'dal' => $q($x['creato'])]; }),
        'accessi_attivi' => $righe('SELECT usata FROM nav_chiavi WHERE utente=?', [$id], function ($x) use ($q) { return ['ultimo_uso' => $q($x['usata'])]; })]);
    case 'cancella': cancella($id); esci(['ok' => true]);
    // --- gestione, solo per chi è indicato in config.php ---
    case 'gestione': case 'sospendi': case 'rimuovi': case 'luogo_tieni': case 'luogo_via':
      if (!in_array($me['email'], array_map('strtolower', $conf['admin']), true)) no('Solo chi gestisce il sito può farlo.', 403);
      if ($az !== 'gestione' && $altro === $id) no('Non puoi farlo sulla tua utenza.');
      if ($az === 'sospendi') { q('UPDATE nav_utenti SET bloccato=? WHERE id=?', [empty($r['si']) ? 0 : 1, $altro]); q('DELETE FROM nav_viaggi WHERE utente=?', [$altro]); }
      if ($az === 'rimuovi') cancella($altro);
      $lg = (int)(isset($r['luogo']) ? $r['luogo'] : 0); if ($az === 'luogo_tieni') { q('UPDATE nav_luoghi SET capo=1 WHERE id=?', [$lg]); q('DELETE FROM nav_sbagliati WHERE luogo=?', [$lg]); } if ($az === 'luogo_via') { q('DELETE FROM nav_sbagliati WHERE luogo=?', [$lg]); q('DELETE FROM nav_luoghi WHERE id=?', [$lg]); }
      $lu = []; foreach (q('SELECT l.*, u.nome chi, ' . VISTO . ' visto, (SELECT COUNT(*) FROM nav_sbagliati s WHERE s.luogo=l.id) no FROM nav_luoghi l JOIN nav_utenti u ON u.id=l.utente ORDER BY no DESC, l.id DESC LIMIT 500')->fetchAll() as $x) $lu[] = ['id' => (int)$x['id'], 'nome' => $x['nome'], 'tipo' => $x['tipo'], 'dove' => $x['dove'], 'lat' => (float)$x['lat'], 'lon' => (float)$x['lon'], 'chi' => $x['chi'], 'quando' => (int)$x['creato'], 'visto' => (bool)$x['visto'], 'no' => (int)$x['no'], 'motivi' => array_column(q('SELECT DISTINCT motivo FROM nav_sbagliati WHERE luogo=?', [$x['id']])->fetchAll(), 'motivo')];
      $l = []; foreach (q("SELECT u.id,u.nome,u.email,u.creato,u.visto,u.bloccato,(SELECT COUNT(*) FROM nav_amici m WHERE m.stato='amici' AND (m.a=u.id OR m.b=u.id)) amici FROM nav_utenti u ORDER BY u.visto DESC LIMIT 1000")->fetchAll() as $u) $l[] = ['id' => (int)$u['id'], 'nome' => $u['nome'], 'email' => $u['email'], 'creato' => (int)$u['creato'], 'visto' => (int)$u['visto'], 'sospeso' => (bool)$u['bloccato'], 'amici' => (int)$u['amici']];
      $t = uno('SELECT COUNT(*) n, COALESCE(SUM(metri),0) m FROM nav_tratti'); $c = isset($conf['dati']) ? $conf['dati'] : __DIR__ . '/dati'; $f = empty($conf['mysql']) ? glob("$c/archivio-*.sqlite") : [];
      esci(['luoghi' => $lu, 'utenti' => $l, 'io' => $id, 'tratti' => (int)$t['n'], 'km' => (int)round($t['m'] / 1000), 'peso' => $f ? filesize($f[0]) : 0]);
  }
  no('Richiesta non valida.');
} catch (Errore $e) { esci(['errore' => $e->getMessage()], $e->getCode() ?: 400); }
catch (Throwable $e) { error_log('navigatore: ' . $e->getMessage()); esci(['errore' => 'Il server ha un problema: controlla la configurazione.'], 500); }
