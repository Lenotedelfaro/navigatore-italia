<?php
// Un solo accesso di prova, per chi controlla l'app prima di pubblicarla. Copia questo file come accesso-prova.php e riempi i due valori.
// Togliendo accesso-prova.php dal sito l'accesso si spegne subito. Chi entra così vede solo persone inventate, in un archivio a parte.
return [
  'utente' => '',
  // Mai la password: la sua impronta, creata con  php -r "echo password_hash('la password', PASSWORD_BCRYPT);"
  'impronta' => '',
];
