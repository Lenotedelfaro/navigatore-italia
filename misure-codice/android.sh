#!/bin/sh
# Misure sull'app installata nell'emulatore: avvio, memoria, processore, chiusure impreviste.
A=it.navigatore.italia; O=misure; mkdir -p $O; L=${LIVELLO}
S=$O/android-$L.txt; : > $S
di() { echo "$*" | tee -a $S; }
di "api $L versione $(adb shell getprop ro.build.version.release | tr -d '\r') webview/abi $(adb shell getprop ro.product.cpu.abi | tr -d '\r')"
di "installazione: $(adb install -r uscita/Navigatore-Italia-emulatore.apk 2>&1 | tail -1)"
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p 2>/dev/null; done
adb shell settings put system screen_off_timeout 1800000; adb shell wm size 720x1600; adb shell wm density 280
adb shell settings put global hide_error_dialogs 1; adb logcat -G 8M; adb logcat -c
di "pacchetto: $(adb shell dumpsys package $A | grep -E 'versionName|targetSdk' | tr -s ' ' | tr '\r\n' '  ')"
adb logcat -d | tail -5; for i in 1 2 3 4 5 6; do adb shell am force-stop $A; sleep 3; t=$(timeout 60 adb shell am start -W -n $A/.MainActivity --ez prova true --es stile giorno --es notte mai --es fase casa | grep TotalTime | tr -d '\r'); di "avvio a freddo $i: $t"; sleep 6; done
sleep 25
cpu() { p=$(adb shell pidof $A | tr -d '\r'); a=$(adb shell cat /proc/$p/stat | awk '{print $14+$15}'); sleep $2; b=$(adb shell cat /proc/$p/stat | awk '{print $14+$15}'); di "processore $1: $(( (b-a) )) centesimi di secondo in $2 s"; di "memoria $1: $(adb shell dumpsys meminfo $A | grep -E 'TOTAL PSS|TOTAL:|^ *TOTAL ' | head -1 | tr -s ' ' | tr -d '\r')"; }
cpu ferma-in-primo-piano 60; adb exec-out screencap -p > $O/api$L-casa.png
adb shell input keyevent KEYCODE_HOME; sleep 5; cpu in-sottofondo 60
adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true --es stile giorno --es notte mai --es fase guida > /dev/null; sleep 75; cpu in-guida 60; adb exec-out screencap -p > $O/api$L-guida.png
adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true --es stile giorno --es notte mai --es batteria sempre --es fase guida > /dev/null; sleep 60; cpu in-guida-risparmio 60; adb exec-out screencap -p > $O/api$L-risparmio.png
adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true --es stile giorno --es fase pagina --es pagina opzioni > /dev/null; sleep 20; adb exec-out screencap -p > $O/api$L-opzioni.png
di "chiusure impreviste: $(adb logcat -b crash -d | grep -c "Process: $A")"
di "blocchi (ANR): $(adb logcat -d | grep -c "ANR in $A")"
adb logcat -b crash -d | head -60 > $O/crash-$L.txt
adb logcat -d | grep -E "navigatore *:|navigatore:" | tail -60 > $O/registro-$L.txt
exit 0
