#!/bin/sh
# Le fotografie per la scheda di Google Play: telefono 1080x2400, ora a 24 ore, guida vera senza i tasti della simulazione.
mkdir -p schermate; A=it.navigatore.italia; ADB=$(command -v adb); adb() { timeout -k 5 150 "$ADB" "$@"; }
adb install -r sito/Navigatore-Italia-emulatore.apk
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
adb shell settings put system screen_off_timeout 1800000; adb shell settings put system time_12_24 24; adb shell settings put global hide_error_dialogs 1
adb shell wm size ${MISURA:-1080x2400}; adb shell wm density ${PUNTI:-420}
fuso() { adb shell cmd alarm set-timezone $1 || adb shell service call alarm 3 s16 $1; sleep 2; }
# barra di stato pulita: è la modalità dimostrativa di Android, l'ora resta quella vera
barra() { adb shell settings put global sysui_demo_allowed 1; d() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" > /dev/null; }
d enter; d clock -e hhmm $(adb shell date +%H%M | tr -d '\r'); d battery -e plugged false -e level 100; d network -e wifi show -e level 4 -e fully true; d network -e mobile show -e datatype none -e level 4; d notifications -e visible false; d status -e location hide; }
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true "$@" > /dev/null; }
foto() { barra; timeout -k 5 60 "$ADB" exec-out screencap -p > schermate/$1.png || { sleep 5; timeout -k 5 60 "$ADB" exec-out screencap -p > schermate/$1.png; }; }
tre() { foto $1-a; sleep 12; foto $1-b; sleep 12; foto $1-c; }
adb logcat -G 8M; adb logcat -c; fuso Europe/Rome; G="--es stile giorno --es notte mai"; V="--ez veicoli true"
[ "$PARTE" = video ] || adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher
case $PARTE in
itinerari) apri $G --es fase casa --ez raccolte true; sleep 90
apri $G --es fase itinerari --ez lungo true $V; sleep 100; tre 1-itinerari;;
punti) apri $G --es fase casa; sleep 150; tre 6-casa; apri $G --es fase punti; sleep 60; foto 6-punti-a; sleep 30; foto 6-punti-b;;
notte) apri $G --es fase casa --ez raccolte true; sleep 90; apri $G --es fase vicini --es pagina benzinai; sleep 60; foto 5-benzinai
fuso Pacific/Auckland
apri --es stile giorno --es notte sempre --es fase guida --es strada 700; sleep 140; tre 4-notte
apri --es stile giorno --es notte sempre --es fase guida --ez autostrada true --es strada 9000; sleep 120; tre 4-notte-autostrada;;
mappe) D=/sdcard/Android/data/$A/files/mappe; adb shell mkdir -p $D; for f in offline/*; do adb push $f $D/ > /dev/null; done; adb shell ls -la $D > schermate/file.txt
apri $G --es fase pagina --es pagina zone; sleep 40; foto 9-mappe
apri $G --es fase casa; sleep 120; tre 0-casa;;
video) # due giri: il primo cerca dove stanno i tasti, il secondo si registra
dove() { for i in 1 2 3 4 5 6 7 8; do adb shell uiautomator dump /sdcard/o.xml > /dev/null 2>&1; adb pull /sdcard/o.xml o.xml > /dev/null 2>&1; P=$(python3 -I -c "
import re,sys;t=open('o.xml').read();m=[x[-4:] for x in re.findall(r'(?:text|content-desc)=\"('+sys.argv[1]+r')\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',t)]
print((int(m[-1][0])+int(m[-1][2]))//2,(int(m[-1][1])+int(m[-1][3]))//2) if m else None" "$1" 2>/dev/null); [ -n "$P" ] && [ "$P" != None ] && { echo "$P"; return; }; sleep 2; done; echo "$2"; }
tocca() { adb shell input tap $1; }
prepara() { apri $G --es batteria sempre --es fase video --ez raccolte true; sleep 35; barra; }
prepara; tocca "300 155"; sleep 3; adb shell input text via%sstalingrado; sleep 7; foto v1-cerca; tocca "250 255"; sleep 14; foto v2-itinerari; PARTI=$(dove "Parti" "160 1190"); cp o.xml schermate/v2.xml; tocca "$PARTI"; sleep 12; foto v3-guida; FERMA=$(dove "Ferma" "620 1490"); cp o.xml schermate/v3.xml
adb shell input keyevent KEYCODE_HOME; sleep 4; adb shell cmd statusbar expand-notifications; sleep 3; foto v4-notifica; dove nulla > /dev/null; NOTA="340 573"; cp o.xml schermate/v4.xml; tocca "$NOTA"; sleep 5; foto v5-tornata; tocca "$FERMA"; sleep 2; foto v6-ferma; SI=$(dove "Ferma" "500 900"); cp o.xml schermate/v6.xml; tocca "$SI"; sleep 3; foto v7-fine
echo "parti $PARTI, ferma $FERMA, nota $NOTA, si $SI" | tee schermate/punti.txt
for k in $(adb shell cmd notification list | tr -d '\r' | grep '|android|'); do adb shell "cmd notification snooze --for 7200000 '$k'"; done
prepara; (timeout 100 "$ADB" shell screenrecord --time-limit 80 --bit-rate 6000000 /sdcard/v.mp4) & sleep 3
tocca "300 155"; sleep 2; adb shell input text via%sstalingrado; sleep 5; tocca "250 255"; sleep 8; PARTI=$(dove "Parti" "$PARTI"); cp o.xml schermate/v8.xml; tocca "$PARTI"; sleep 16; adb shell input keyevent KEYCODE_HOME; sleep 5; adb shell cmd statusbar expand-notifications; sleep 7; tocca "$NOTA"; sleep 8; tocca "$FERMA"; sleep 3; tocca "$SI"; sleep 4
adb shell pkill -INT screenrecord; sleep 4; adb pull /sdcard/v.mp4 schermate/video.mp4; ls -l schermate/video.mp4;;
esac
adb logcat -d | grep -iE "AndroidRuntime|FATAL|navigatore" | tail -200 > schermate/registro.txt; adb logcat -b crash -d | tail -40 > schermate/chiusura.txt; exit 0
