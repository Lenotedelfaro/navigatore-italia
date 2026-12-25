#!/bin/sh
# Prova mirata: la linea del percorso durante la guida, con e senza rete, con le mappe salvate.
mkdir -p schermate; A=it.navigatore.italia
adb install -r app.apk
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
adb shell settings put system screen_off_timeout 1800000; adb shell wm size 720x1600; adb shell wm density 280
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true --es notte mai --es stile giorno "$@"; }
foto() { adb exec-out screencap -p > schermate/$1.png; }
apri --es fase casa; sleep 20
D=/sdcard/Android/data/$A/files/mappe; adb shell mkdir -p $D; for f in offline/*; do adb push $f $D/ > /dev/null; done
adb logcat -G 16M; adb logcat -c
apri --es fase guida; sleep 100; foto a-rete-con-mappe
adb shell svc wifi disable; adb shell svc data disable; sleep 5
apri --es fase guida; sleep 60; foto b-offline-1; sleep 60; foto b-offline-2
apri --es fase guida --es vista alto; sleep 110; foto c-offline-alto
apri --es fase itinerari; sleep 50; foto d-offline-itinerari
adb logcat -d | grep -iE "Mbgl|navigatore |AndroidRuntime" | grep -vE "WindowManager|MediaFocus" | tail -400 > schermate/registro.txt
exit 0
