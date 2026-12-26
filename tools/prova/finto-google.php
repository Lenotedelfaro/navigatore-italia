<?php
// Finge le risposte di Google per le prove automatiche: "giulia-xxxx" diventa l'utente Giulia.
$t = $_GET['access_token'] ?? substr($_SERVER['HTTP_AUTHORIZATION'] ?? '', 7);
$n = explode('-', $t)[0];
header('Content-Type: application/json');
echo json_encode(strpos($_SERVER['REQUEST_URI'], 'tokeninfo')
  ? ['sub' => "g$n", 'aud' => '558249912702-x', 'email' => "$n@example.com", 'email_verified' => 'true']
  : ['name' => ucfirst($n)] + (in_array($n, ['giulia', 'marco', 'anna', 'sara', 'teo']) ? ['picture' => "https://lh3.googleusercontent.com/a/$n=s96-c"] : []));
