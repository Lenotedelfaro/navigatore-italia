#!/bin/sh
# Avvia l'app nell'emulatore e fotografa le schermate principali.
mkdir -p schermate
A=it.navigatore.italia
# un comando che resta appeso non deve fermare tutta la prova
ADB=$(command -v adb); adb() { timeout -k 5 150 "$ADB" "$@"; c=$?; [ $c = 124 ] && echo "::warning::Comando senza risposta: adb $1 $2" >&2; return $c; }
# PLAY=1: si prova il file per Google Play, installato come farebbe il Play; lì l'app non si aggiorna da sola
if [ -n "$PLAY" ]; then java -jar sito/bundletool.jar install-apks --apks=sito/PartiOra.apks; else adb install -r sito/Navigatore-Italia-emulatore.apk; fi
adb shell pm path $A | grep -q package || { echo "::error::L app non si è installata"; exit 1; }
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
adb shell settings put system screen_off_timeout 1800000
adb shell wm size 720x1600; adb shell wm density 280
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true "$@"; }
foto() { if adb shell dumpsys window | grep -q "Application Not Responding"; then adb shell input tap 360 930; sleep 3; fi; timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png || { echo "::warning::Schermata $1 non riuscita, riprovo"; sleep 5; timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png; }; }
adb shell settings put global hide_error_dialogs 1; adb logcat -G 8M; adb logcat -c
parte() { [ -z "$PARTE" ] || [ "$PARTE" = "$1" ]; }
if parte 1; then # mappa, ricerca, pagine e guida
apri --es stile giorno --es notte mai --es fase casa --ez diario true; sleep 60; foto 1-casa
apri --es stile giorno --es notte sempre --es fase casa --ez raccolte true --es zoom 15.3; sleep 70; foto 1-notte-farmacie
apri --es stile giorno --es notte mai --es fase casa --es zoom 15.3; sleep 45; foto 1-benzinai
for g in benzinai farmacie; do apri --es stile giorno --es notte mai --es fase vicini --es pagina $g; sleep 22; foto 1-vicini-$g; done
apri --es stile giorno --es notte mai --es fase cerca --es testo "'pm calzature ariano'" --ez scegli true; sleep 55; foto 1-cerca-scelta
apri --es stile giorno --es notte mai --es fase cerca --es testo parrucchiere; sleep 25; foto 1-cerca
adb shell svc wifi disable; adb shell svc data disable; sleep 4; apri --es stile giorno --es notte mai --es fase cerca --es testo "'pm calzature ariano'"; sleep 25; foto 1-cerca-senza-rete; adb shell svc wifi enable; adb shell svc data enable; sleep 12
adb logcat -d | grep "ricerca" | tee schermate/ricerca.txt; grep "rete false" schermate/ricerca.txt | grep -q "PM Calzature" || { echo "::error::Senza rete le attività salvate non si trovano"; ERRORE=1; }
for g in storico opzioni; do apri --es stile giorno --es notte mai --es fase pagina --es pagina $g --ez storico true; sleep 14; foto 6-$g-nuovo; done
apri --es stile giorno --es notte mai --es fase passato --ez storico true; sleep 45; foto 6-passato
apri --es stile giorno --es fase chiusa; for i in $(seq 1 24); do sleep 10; adb logcat -d | grep -q 'chiusa \[' && break; done; foto 3-chiusa; adb logcat -d | grep 'chiusa \[' | tail -1 | tee schermate/chiusa.txt; grep -qE "evitato|torna indietro" schermate/chiusa.txt || { echo "::error::Una strada segnalata come chiusa non viene evitata"; ERRORE=1; }
for g in menu statistiche simula luoghi voci profilo stile; do apri --es stile giorno --es notte mai --es fase pagina --es pagina $g; sleep 14; foto 6-$g; done
apri --es stile giorno --es fase itinerari; sleep 50; foto 2-itinerari
for g in moto piedi; do apri --es stile giorno --es notte mai --es fase casa --es modo $g; sleep 30; foto 1-casa-$g; done
apri --es stile giorno --es notte mai --es fase guida --es modo piedi --ez svelto true; sleep 90; foto 3-guida-piedi
apri --es stile giorno --es notte mai --es fase guida --es modo moto --ez svelto true --es vista alto; sleep 60; foto 3-guida-moto
apri --es stile giorno --es fase guida --ez autostrada true; sleep 75; foto 3-autostrada
apri --es stile giorno --es fase guida --ez finto-velox true; sleep 60; foto 3-velox
apri --es stile giorno --es fase guida --es auto utilitaria; sleep 80; foto 3-guida
fi
if parte 3; then # le viste della guida, voce e musica, cartelli, impostazioni
apri --es stile realistico --es notte mai --es vista strada --es fase guida --es auto suv; sleep 150; foto 4-strada
apri --es stile realistico --es notte sempre --es vista strada --es fase guida; sleep 130; foto 4-strada-notte
apri --es stile realistico --es notte mai --es vista alto --es fase guida; sleep 130; foto 5-alto
apri --es stile realistico --es notte mai --es vista cofano --es fase guida; sleep 130; foto 5-parabrezza
apri --es stile satellite --es notte sempre --es fase guida; sleep 110; foto 5-satellite-notte
apri --es stile giorno --es notte mai --es batteria sempre --es fase guida; sleep 80; foto 5-risparmio
apri --es stile rilievo --es notte mai --es fase itinerari --ez lungo true; sleep 45; foto 5-rilievo
apri --es stile giorno --es fase pagina --es pagina vista; sleep 25; foto 6-vista
# pannello di voce e musica durante la guida
apri --es stile giorno --es notte mai --es fase guida --ez audio true; sleep 40; foto 3-audio
# cartelli della stessa strada nelle viste basse, e nome della via in cui si è
apri --es stile plastico --es notte mai --es vista strada --es fase cartelli; sleep 62; foto 3-cartelli; sleep 22; foto 3-cartelli-prima; adb logcat -d | grep -E "navigatore.*(cartelli |via: )" | tail -20 | tee schermate/cartelli.txt
grep "cartelli adesso" schermate/cartelli.txt | grep -qE "=([5-9]|[1-9][0-9])[,}]" && { echo "::error::Cartelli ripetuti sulla stessa strada"; ERRORE=1; }; grep -q "via: " schermate/cartelli.txt || { echo "::error::Il nome della via non si legge"; ERRORE=1; }
apri --es stile giorno --es fase pagina --es pagina opzioni; sleep 15; foto 6-opzioni-alto; adb shell input swipe 360 1300 360 500 300; sleep 3; foto 6-opzioni-mezzo; adb shell input swipe 360 1300 360 300 300; sleep 3; foto 6-opzioni
apri --es stile giorno --es fase pagina --es pagina zone; sleep 25; foto 6-mappe
# telefono in orizzontale: quadrante a sinistra e tasti a destra, tutti dentro lo schermo
adb shell wm size 1280x720; adb shell wm density 320; apri --es stile giorno --es notte mai --es fase guida; sleep 45; foto 5-orizzontale
for i in 1 2 3 4 5 6; do adb shell uiautomator dump /sdcard/o.xml > /dev/null 2>&1; adb pull /sdcard/o.xml o.xml > /dev/null 2>&1; [ -s o.xml ] && break; sleep 5; done; for t in "Altri tasti" "Comandi a voce" "Voce e musica" "Ferma"; do grep -q "\"$t\"" o.xml || { echo "::error::In orizzontale manca il tasto $t"; ERRORE=1; }; done
adb shell wm size 720x1600; adb shell wm density 280; sleep 3
fi
if parte 2; then # amici, aggiornamento e uso senza rete
# amicizie, con il servizio PHP in esecuzione sul computer di prova
adb reverse tcp:8099 tcp:8099; K=$(cat amico.txt); L="--es sito http://localhost:8099/ --es amici $K"
apri --es stile giorno --es fase casa --ez impara true $L; sleep 25; foto 6-impara
apri --es stile giorno --es fase casa $L; sleep 45; foto 6-amici-mappa
apri --es stile giorno --es fase pagina --es pagina amici $L; sleep 15; foto 6-amici
apri --es stile giorno --es fase casa --es sito http://localhost:8099/ --es amici $(cat amico2.txt); sleep 25; foto 6-scelte
adb shell input swipe 360 1300 360 500 300; sleep 3; foto 6-iscritti; adb shell input swipe 360 1300 360 300 300; sleep 3; foto 6-classifica
# senza guida l'inquadratura segue l'auto, anche con un percorso tracciato e non avviato
apri --es stile plastico --es notte mai --es fase segue; sleep 45; foto 1-segue; adb logcat -d | grep -E "inquadratura: segue" | tee schermate/segue.txt
apri --es stile giorno --es notte mai --es fase segue --ez lungo true; sleep 58; foto 2-segue; adb logcat -d | grep -E "inquadratura: segue|navigatore: via: " | tee schermate/segue.txt
grep -q "percorso false" schermate/segue.txt && grep -q "percorso true" schermate/segue.txt || { echo "::error::L inquadratura non segue l auto senza guida"; ERRORE=1; }
# classifica, luoghi condivisi, pacchetti vocali e schermo acceso
apri --es stile giorno --es notte mai --es fase condivisi --es comandi $(base64 -w0 tools/comandi.json) $L; for i in $(seq 1 24); do sleep 10; adb logcat -d | grep -q 'condivisi: fine' && break; done; sleep 6; foto 6-condivisi; adb logcat -d | grep "condivisi: " | tee schermate/condivisi.txt
grep -q "condivisi: fine" schermate/condivisi.txt && ! grep -q "condivisi: NO" schermate/condivisi.txt || { echo "::error::Classifica, luoghi condivisi o voci: qualcosa non va"; ERRORE=1; }
acceso() { adb shell dumpsys power | grep "SCREEN_BRIGHT_WAKE_LOCK" | tee -a schermate/schermo.txt | grep -q "WindowManager"; }
acceso || { echo "::error::La scelta di tenere lo schermo sempre acceso non funziona"; ERRORE=1; }
apri --es stile giorno --es notte mai --es fase casa --es zoom 16 $L; sleep 30; foto 6-condivisi-mappa; echo -- >> schermate/schermo.txt; acceso && { echo "::error::Lo schermo resta acceso anche fuori dalla guida"; ERRORE=1; }
for g in iscritti voci; do apri --es stile giorno --es notte mai --es fase pagina --es pagina $g $L; sleep 14; foto 6-$g-sito; done
if [ -z "$PLAY" ]; then # popup automatico dell'aggiornamento
apri --es fase doppio $L; sleep 50; foto 7-doppio
adb logcat -d | grep "doppio controllo" | tail -1 | tee schermate/doppio.txt; grep -qF "prima [] dopo [9.9]" schermate/doppio.txt || { echo "::error::L aggiornamento scaricato in sottofondo non compare"; ERRORE=1; }
apri --es fase casa $L; sleep 45; foto 7-popup
# aggiornamento dal sito, installato dall'app stessa
adb shell appops set $A REQUEST_INSTALL_PACKAGES allow
adb shell dumpsys package $A | grep versionCode > schermate/aggiornamento.txt
adb reverse tcp:8099 tcp:8099
# spegnimento improvviso, come su un'autoradio: il file già scaricato resta a metà e l'app deve accorgersene e riscaricarlo
if adb root > /dev/null 2>&1; then sleep 4; adb wait-for-device; adb reverse tcp:8099 tcp:8099; adb shell am force-stop $A; F=/data/data/$A/files/nuova.apk; adb shell "ls -l $F; dd if=/dev/zero of=$F bs=4096 seek=2000 count=2000 conv=notrunc 2>/dev/null; cmp $F $F && echo rovinato" | tee schermate/rovinato.txt
apri --es fase aggiorna --es sito http://localhost:8099/; sleep 25; foto 7-rovinato; adb shell "ls $F 2>&1" | tee -a schermate/rovinato.txt; adb shell dumpsys package $A | grep versionCode | tee -a schermate/rovinato.txt; grep -q "No such file" schermate/rovinato.txt || { echo "::error::Il file rovinato non è stato scartato"; ERRORE=1; }; fi
apri --es fase aggiorna --es sito http://localhost:8099/; sleep 35; foto 7-aggiorna; sleep 20; foto 7-aggiorna-conferma
adb shell uiautomator dump /sdcard/u.xml > /dev/null 2>&1; adb pull /sdcard/u.xml u.xml > /dev/null 2>&1
P=$(python3 -c "
import re;t=open('u.xml').read()
m=[x for x in re.findall(r'text=\"([^\"]*)\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',t) if x[0].lower() in ('update','install','aggiorna','installa')]
print((int(m[-1][1])+int(m[-1][3]))//2,(int(m[-1][2])+int(m[-1][4]))//2) if m else None" 2>/dev/null)
[ -n "$P" ] && [ "$P" != None ] && adb shell input tap $P; sleep 30
adb shell dumpsys package $A | grep versionCode >> schermate/aggiornamento.txt
tail -1 schermate/aggiornamento.txt | grep -q 900000 || { echo "::error::L aggiornamento non si è installato"; ERRORE=1; }
apri --es stile giorno --es fase pagina --es pagina app; sleep 15; foto 7-aggiornata
fi
fi
if parte 4; then # senza rete, con le mappe salvate
D=/sdcard/Android/data/$A/files/mappe
adb shell mkdir -p $D
for f in offline/*; do adb push $f $D/ > /dev/null; done
adb shell ls -la $D > schermate/file.txt
adb shell svc wifi disable; adb shell svc data disable; sleep 5
adb shell ping -c 1 -W 3 1.1.1.1 >> schermate/file.txt 2>&1
apri --es stile giorno --es fase itinerari --ez lungo true; sleep 75; foto 8-offline-firenze
apri --es stile giorno --es notte mai --es fase sbaglia; for i in $(seq 1 24); do sleep 10; adb logcat -d | grep -q "navigatore.*sbaglia: strada nuova" && break; done; foto 9-offline-sbaglia
adb logcat -d | grep -E "navigatore.*(ricalcolo|sbaglia)" | tee schermate/ricalcolo.txt; grep -qE "di rientro|già pronto" schermate/ricalcolo.txt || { echo "::error::Senza rete il ricalcolo veloce non parte"; ERRORE=1; }
apri --es stile giorno --es notte sempre --es fase guida; sleep 150; foto 9-offline-guida
# senza palazzi 3D l'emulatore tiene il passo: qui la linea del percorso si deve vedere
for i in 1 2 3; do apri --es stile giorno --es notte sempre --es batteria sempre --es fase guida; sleep 100; foto 9-offline-linea-$i; done
fi
adb logcat -d | grep -iE "AndroidRuntime|FATAL|filament|Mbgl|navigatore" | tail -300 > schermate/registro.txt
adb shell dumpsys gfxinfo $A | head -40 > schermate/grafica.txt
[ -n "$ERRORE" ] && exit 1
# la prova fallisce se l'app si è chiusa da sola
if adb logcat -d | grep -q "ANR in $A"; then adb logcat -d | grep -A12 "ANR in $A" > schermate/blocco.txt; echo '::error::L app si blocca'; exit 1; fi
if adb logcat -b crash -d | grep -q $A; then adb logcat -b crash -d | tail -60 > schermate/chiusura.txt; echo '::error::L app si chiude da sola'; exit 1; fi
exit 0
