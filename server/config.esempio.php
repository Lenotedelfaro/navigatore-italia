<?php
// Copia questo file come config.php e adatta i valori.
return [
  // Email Google di chi può aprire utenti.html e gestire gli iscritti.
  'admin' => ['tua-email@gmail.com'],
  // Numero del progetto Google: si accettano solo accessi fatti con i suoi codici.
  'google' => '558249912702',
  // Lascia null per usare un archivio nella cartella dati/ (nessuna configurazione).
  // Con MySQL: ['host' => 'localhost', 'nome' => 'nomedatabase', 'utente' => 'utente', 'password' => 'password']
  'mysql' => null,
  // Chiave gratuita di developer.tomtom.com: accende il traffico per tutti quelli che usano l'app e la pagina.
  'tomtom' => '',
];
