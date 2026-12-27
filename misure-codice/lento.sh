mkdir -p schermate; A=it.navigatore.italia; adb logcat -G 8M
adb install -r sito/Navigatore-Italia-emulatore.apk; for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
adb shell settings put system screen_off_timeout 1800000; adb shell wm size 720x1600; adb shell wm density 280; adb shell settings put global hide_error_dialogs 1
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true "$@" > /dev/null; }
D() { sed "s/^.*navigatore: /ESITO $VERSIONE    /" | cut -c1-230; }
sleep 20
for g in 1 2 3; do adb logcat -c; T=$(date +%s); apri --es stile giorno --es notte mai --es fase chiusa; for i in $(seq 1 60); do sleep 3; adb logcat -d | grep -q 'chiusa \[' && break; done; P=$(adb shell pidof $A); echo "ESITO $VERSIONE giro $g: $(( $(date +%s) - T )) s; filo $(adb shell cat /proc/$P/task/$P/stat | awk '{print $14" utente "$15" sistema"}')"; adb logcat -d | grep -E "navigatore: (chiusa|ricalcolo|via:)" | D; done
adb logcat -c; T=$(date +%s); apri --es stile giorno --es notte mai --es fase segue; sleep 75; P=$(adb shell pidof $A); echo "ESITO $VERSIONE segue: filo $(adb shell cat /proc/$P/task/$P/stat | awk '{print $14" utente "$15" sistema"}')"; adb logcat -d | grep -E "navigatore: (via:|inquadratura)" | D
adb logcat -c; apri --es stile giorno --es notte mai --es fase guida --ez svelto true; sleep 90; P=$(adb shell pidof $A); echo "ESITO $VERSIONE guida: filo $(adb shell cat /proc/$P/task/$P/stat | awk '{print $14" utente "$15" sistema"}')"; adb logcat -d | grep -E "navigatore: via:" | D
adb exec-out screencap -p > schermate/guida.png
