<?php
// Finge le risposte di Google per le prove automatiche: "giulia-xxxx" diventa l'utente Giulia.
// Finge anche TomTom: ripete che cosa ha ricevuto, così la prova vede che la chiave c'è e che il resto è arrivato intero.
if (preg_match('~^/(map|traffic|search|routing)/~', $_SERVER['REQUEST_URI'])) {
  if (($_GET['key'] ?? '') !== 'chiave-di-prova') { http_response_code(403); exit('chiave sbagliata'); }
  if (strpos($_SERVER['REQUEST_URI'], 'errore')) { http_response_code(429); exit('chiave-di-prova: finite'); }
  if (preg_match('~\.(png|jpg)\?~', $_SERVER['REQUEST_URI'], $m)) { header('Content-Type: image/' . ($m[1] === 'jpg' ? 'jpeg' : 'png')); header('Cache-Control: public, max-age=120'); exit('foto'); }
  header('Content-Type: application/json'); exit(json_encode(['uri' => str_replace('key=chiave-di-prova', '', rawurldecode($_SERVER['REQUEST_URI'])), 'metodo' => $_SERVER['REQUEST_METHOD'], 'corpo' => json_decode(file_get_contents('php://input'), true)]));
}
$t = $_GET['access_token'] ?? substr($_SERVER['HTTP_AUTHORIZATION'] ?? '', 7);
$n = explode('-', $t)[0];
header('Content-Type: application/json');
echo json_encode(strpos($_SERVER['REQUEST_URI'], 'tokeninfo')
  ? ['sub' => "g$n", 'aud' => '558249912702-x', 'email' => "$n@example.com", 'email_verified' => 'true']
  : ['name' => ucfirst($n)] + (in_array($n, ['giulia', 'marco', 'anna', 'sara', 'teo']) ? ['picture' => "https://lh3.googleusercontent.com/a/$n=s96-c"] : []));
