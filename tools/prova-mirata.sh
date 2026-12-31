#!/bin/sh
# Schermate della nuova app, divise in parti brevi.
mkdir -p schermate
A=it.navigatore.italia
# un comando che resta appeso non deve fermare tutta la prova
ADB=$(command -v adb); adb() { timeout -k 5 150 "$ADB" "$@"; c=$?; [ $c = 124 ] && echo "::warning::Comando senza risposta: adb $1 $2" >&2; return $c; }
adb install -r sito/Navigatore-Italia-emulatore.apk
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
adb shell settings put system screen_off_timeout 1800000
adb shell wm size 720x1600; adb shell wm density 280
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true "$@"; }
foto() { if adb shell dumpsys window | grep -q "Application Not Responding"; then adb shell input tap 360 930; sleep 3; fi; timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png || { echo "::warning::Schermata $1 non riuscita, riprovo"; sleep 5; timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png; }; }
adb shell settings put global hide_error_dialogs 1; adb logcat -G 8M; adb logcat -c
G="--es stile giorno --es notte mai"
case $PARTE in
a) apri $G --es fase casa; sleep 60; foto a1-casa
apri $G --es fase itinerari --ez lungo true; sleep 75; foto a2-itinerari
adb shell input swipe 360 1400 360 700 300; sleep 3; foto a3-itinerari-sotto
apri $G --es fase guida --ez lungo true; sleep 90; foto a4-guida
apri $G --es fase guida --ez autostrada true; sleep 75; foto a5-autostrada;;
b) apri $G --es fase pagina --es pagina veicoli --ez veicoli true --ez storico true --es giro veicoli:; sleep 25; foto b1-veicoli
for g in r v c m; do apri $G --es fase pagina --es pagina veicoli --ez veicoli true --ez storico true --es giro veicolo:$g; sleep 18; foto b2-veicolo-$g; done
apri $G --es fase pagina --es pagina veicoli --ez veicoli true --es giro dati:; sleep 18; foto b3-dati
apri $G --es fase pagina --es pagina veicoli --ez veicoli true --es giro spesa:t; sleep 18; foto b4-spesa
apri $G --es fase pagina --es pagina veicoli --ez veicoli true --es giro spesa:c; sleep 18; foto b5-carburante
for g in cerca importa salva; do apri $G --es fase pagina --es pagina veicoli --ez veicoli true --es giro $g:; sleep 22; foto b6-$g; done
for g in garage profilo opzioni stile menu; do apri $G --es fase pagina --es pagina $g --ez veicoli true --ez storico true; sleep 18; foto b7-$g; done
apri $G --es fase casa --ez veicoli true; sleep 25; foto b8-pieno
apri $G --es fase passato --ez storico true --ez veicoli true; sleep 40; foto b9-passato;;
c) apri $G --es fase casa --es zoom 15.6 --ez raccolte true; sleep 80; foto c1-punti
apri $G --es fase vicini --es pagina benzinai; sleep 25; foto c2-vicini
apri --es stile realistico --es notte mai --es fase guida; sleep 100; foto c3-guida-realistica
apri --es stile plastico --es notte sempre --es fase guida; sleep 100; foto c4-guida-plastico-notte
adb shell input tap 100 1500; sleep 4; foto c5-tocco;;
d) apri $G --es fase guida --ez lungo true --ez veicoli true; sleep 80; foto d1-guida
apri --es stile plastico --es notte sempre --es fase guida; sleep 90; foto d2-guida-plastico
apri $G --es fase guida --es vista strada --es modo moto; sleep 80; foto d3-moto;;
e) adb reverse tcp:8099 tcp:8099; python3 tools/finto-sito.py > schermate/richieste-sito.txt & S=$!
sleep 1; apri $G --es fase casa --es sito http://localhost:8099/; sleep 45; foto e1-dal-sito
kill $S; apri $G --es fase casa; sleep 15; foto e2-senza-sito; adb shell input tap 360 1000; sleep 2
adb shell am force-stop $A; adb shell pm clear $A > /dev/null; for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
python3 tools/finto-sito.py rotto >> schermate/richieste-sito.txt & S=$!
sleep 1; apri $G --es fase casa --es sito http://localhost:8099/; sleep 45; foto e3-sito-rotto; kill $S; apri $G --es fase itinerari; sleep 40; foto e4-dopo;;
esac
adb logcat -d | grep -iE "AndroidRuntime|FATAL|filament|Mbgl|navigatore" | tail -300 > schermate/registro.txt
adb logcat -b crash -d | tail -80 > schermate/chiusura.txt; adb shell dumpsys gfxinfo $A | head -40 > schermate/grafica.txt
grep -q "$A" schermate/chiusura.txt && { echo "NO l'app si è chiusa da sola"; exit 1; }; exit 0
