#!/bin/sh
# Sito di prova: aggiornamento e servizio amicizie, con un finto Google e un amico già in viaggio.
mkdir -p sito finto && cp server/api.php sito/ && cp tools/prova/finto-google.php finto/r.php && cp tools/prova/config-prova.php sito/config.php
(cd finto && nohup php -S 127.0.0.1:8098 r.php > /dev/null 2>&1 &)
(cd sito && PHP_CLI_SERVER_WORKERS=4 nohup php -S 127.0.0.1:8099 > ../sito.log 2>&1 &)
sleep 2
python3 tools/prova/traffico.py
python3 tools/prova/amici.py
