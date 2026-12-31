#!/bin/sh
# Le schermate di Android Auto, disegnate dal programma di Google dentro il simulatore di un'auto (variante «vettura», mai distribuita).
mkdir -p schermate; A=it.navigatore.italia; ADB=$(command -v adb); adb() { timeout -k 5 100 "$ADB" "$@"; }
adb install -r -g sito/PartiOra-vettura.apk; adb shell settings put secure location_mode 3; adb shell settings put global hide_error_dialogs 1; adb shell cmd uimode night no
U=$(adb shell am get-current-user | tr -d '\r'); for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION RECORD_AUDIO POST_NOTIFICATIONS; do adb shell pm grant --user $U $A android.permission.$p; done
adb logcat -G 8M; adb logcat -c; adb shell wm size > schermate/schermo.txt
passo() { adb shell am start --user $U -n $A/androidx.car.app.activity.CarAppActivity --es passo "$1" > /dev/null 2>&1; sleep $2; }
foto() { timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png || { sleep 4; timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png; }; }
passo inizio 50; foto 0-inizio
case $PARTE in
casa) passo torna 25; foto 1-casa
n=2; for g in vicini:benzinai posti cerca: opzioni viaggiare aspetto punti veicoli esempi griglia punto pieno; do passo $g 14; foto "$n-$(echo $g | tr -d ':')"; passo indietro 3; [ $g = viaggiare ] || passo torna 3; n=$((n+1)); done;;
itinerari) passo firenze 34; foto 1-itinerari; passo scegli 6; foto 2-scelto; passo termina 4; passo indietro 6; foto 3-chiusi; passo fiera 24; foto 4-fiera; adb shell cmd uimode night yes; sleep 14; foto 5-fiera-notte; passo autostrada 34; foto 6-itinerari-notte; passo parti:20 26; foto 7-autostrada; passo proposta 6; foto 8-proposta-notte; adb shell cmd uimode night no; sleep 14; foto 9-autostrada-giorno;;
viaggio) passo firenze 32; foto 1-itinerari; passo scegli 6; foto 2-scelto; passo parti 28; foto 3-guida
n=4; for g in menu consumi posti vicini:bar eco chiusa altre; do passo $g 16; foto "$n-$(echo $g | tr -d ':')"; passo torna 5; n=$((n+1)); done
passo proposta 6; foto 11-proposta; sleep 24; passo ferma 6; foto 12-ferma; sleep 14; passo di:quanto_manca 5; foto 13-voce; sleep 10
passo velox 16; foto 14-velox; passo sosta 25; foto 15-sosta; adb shell cmd uimode night yes; sleep 14; foto 16-notte;;
esac
adb logcat -d | grep -iE "AndroidRuntime|FATAL|navigatore|CarApp|template" | tail -400 > schermate/registro.txt; adb logcat -b crash -d | tail -80 > schermate/chiusura.txt
grep -q "$A" schermate/chiusura.txt && { echo "NO PartiOra si è chiusa da sola"; exit 1; }; exit 0
