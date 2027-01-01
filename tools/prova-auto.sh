#!/bin/sh
# Le schermate di Android Auto, disegnate dal programma di Google dentro il simulatore di un'auto (variante «vettura», mai distribuita).
mkdir -p schermate; A=it.navigatore.italia; ADB=$(command -v adb); adb() { timeout -k 5 100 "$ADB" "$@"; }
adb install -r -g sito/PartiOra-vettura.apk; adb shell settings put secure location_mode 3; adb shell settings put global hide_error_dialogs 1; adb shell cmd uimode night no
U=$(adb shell am get-current-user | tr -d '\r'); for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION RECORD_AUDIO POST_NOTIFICATIONS; do adb shell pm grant --user $U $A android.permission.$p; done
adb logcat -G 8M; adb logcat -c; adb shell wm size > schermate/schermo.txt
# il primo passo apre l'app, gli altri arrivano con l'app già aperta
passo() { adb shell am broadcast --user $U -a $A.PROVA -p $A --es passo "$1" > /dev/null 2>&1; sleep $2; }
foto() { timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png || { sleep 4; timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png; }
python3 -I -c "import sys;p=sys.argv[1];b=open(p,'rb').read();i=b.find(b'\x89PNG');i>0 and open(p,'wb').write(b[i:])" schermate/$1.png; }
adb shell am start --user $U -n $A/androidx.car.app.activity.CarAppActivity --es passo inizio > /dev/null 2>&1; sleep 45; foto 0-inizio
case $PARTE in
solodrive) passo geo:44.5100,11.3600 24; adb shell dumpsys activity service $A/.AutoService AUTO_DRIVE > /dev/null 2>&1; sleep 25; foto 1-senza-tocco; sleep 15; foto 2-senza-tocco;;
solotocco) passo geo:44.5100,11.3600 24; adb shell input tap 116 305; sleep 25; foto 1-solo-tocco; passo ferma 5; adb shell input tap 202 535; sleep 8; foto 2-fermata; passo geo:44.5100,11.3600 24; adb shell dumpsys activity service $A/.AutoService AUTO_DRIVE > /dev/null 2>&1; adb shell input tap 116 305; sleep 25; foto 3-insieme; sleep 12; foto 4-insieme;;
casa) n=2; for g in vicini:benzinai posti cerca: cerca:stazione_bologna opzioni viaggiare aspetto punti veicoli esempi griglia punto pieno; do passo $g 9; foto "$n-$(echo $g | tr -d ':')"; passo indietro 2; [ $g = viaggiare ] || passo torna 2; n=$((n+1)); done
# si guarda un'altra app e si torna: la mappa deve esserci subito
adb shell input keyevent KEYCODE_HOME; sleep 6; foto 20-altra-app; adb shell am start --user $U -n $A/androidx.car.app.activity.CarAppActivity > /dev/null 2>&1; sleep 4; foto 21-tornata
# con le dita, come in auto: Casa, poi Parti, poi Ferma
passo torna 15; adb shell input tap 204 220; sleep 22; foto 22-tocco-casa; adb shell input tap 116 305; sleep 15; foto 23-tocco-parti; adb shell input tap 400 400; sleep 1; adb shell input tap 930 130; sleep 5; foto 24-tocco-ferma;;
itinerari) passo firenze 24; foto 1-itinerari; passo scegli 5; foto 2-scelto; passo indietro 14; foto 3-chiusi; passo fiera 18; foto 4-fiera; adb shell cmd uimode night yes; sleep 14; foto 5-fiera-notte; passo autostrada 28; foto 6-itinerari-notte; passo parti:20 18; foto 7-autostrada; passo proposta 5; foto 8-proposta-notte; sleep 24; passo ferma 5; foto 9-ferma-notte; adb shell cmd uimode night no; sleep 14; foto 10-autostrada-giorno;;
viaggio) passo firenze 24; passo scegli 5; passo parti 14; foto 3-guida; sleep 5; foto 3-guida-dopo
n=4; for g in menu consumi posti vicini:bar vicini:benzinai eco chiusa altre punto; do passo $g 12; foto "$n-$(echo $g | tr -d ":")"; [ $g = altre ] && { sleep 11; foto 11-altre-dopo; }; passo torna 4; n=$((n+1)); done
passo proposta 5; foto 13-proposta; sleep 22; passo ferma 5; foto 14-ferma; adb shell input tap 202 603; sleep 4; foto 14-ferma-continua; passo di:quanto_manca 4; foto 15-voce; sleep 8; passo di:segnala_un_autovelox 5; foto 16-segnala; sleep 12
passo velox 17; foto 17-velox; passo sosta 18; foto 18-sosta; adb shell input keyevent KEYCODE_HOME; sleep 8; foto 19-altra-app; adb shell am start --user $U -n $A/androidx.car.app.activity.CarAppActivity > /dev/null 2>&1; sleep 5; foto 20-tornata; adb shell cmd uimode night yes; sleep 14; foto 21-notte;;
richieste) # quello che chiede Google: una richiesta di navigazione a voce, la guida simulata accesa da fuori, una seconda richiesta mentre si guida
foto 1-ferma; sleep 30; foto 2-ferma-dopo; passo geo:44.5100,11.3600 24; foto 3-richiesta; adb shell dumpsys activity service $A/.AutoService AUTO_DRIVE > schermate/dumpsys.txt 2>&1; sleep 2; adb shell input tap 116 305; sleep 12; foto 4-guida; sleep 12; foto 5-guida-avanti; sleep 12; foto 6-guida-avanti
passo geo:44.4700,11.2800 24; foto 7-seconda; adb shell input tap 116 305; sleep 14; foto 8-seconda-guida; passo ferma 5; foto 9-ferma;;
esac
adb logcat -d | grep -iE "AndroidRuntime|FATAL|navigatore|CarApp|template" | tail -700 > schermate/registro.txt; adb logcat -d | grep -E "navigatore|ANR_TIMEOUT|Skipped" | cut -c1-900 > schermate/passi.txt; adb logcat -b crash -d | tail -80 > schermate/chiusura.txt
# se l'app è rimasta ferma, il motivo lo scrive Android
adb shell dumpsys dropbox --print data_app_anr 2>/dev/null | grep -vE "^ *(at libcore|native: #[0-9]+ pc .*libc\.so)" | head -900 | cut -c1-200 > schermate/fermo.txt
grep -q "$A" schermate/chiusura.txt && { echo "NO PartiOra si è chiusa da sola"; exit 1; }; exit 0
