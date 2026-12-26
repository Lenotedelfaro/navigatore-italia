#!/bin/sh
# Guida senza rete ripetuta: conta quante volte la linea del percorso si vede. Confronta la versione vecchia con la nuova.
mkdir -p schermate; A=it.navigatore.italia; D=/sdcard/Android/data/$A/files/mappe
adb shell settings put system screen_off_timeout 1800000; adb shell wm size 720x1600; adb shell wm density 280
adb shell settings put global hide_error_dialogs 1
giro() { for n in $2; do for s in giorno realistico; do
  adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true --es stile $s --es notte $3 --es vista $4 --es fase guida > /dev/null
  sleep 45; adb exec-out screencap -p > schermate/$1-$n-$s-a.png; sleep 25; adb exec-out screencap -p > schermate/$1-$n-$s-b.png; done; done; }
for v in vecchia nuova; do
  adb uninstall $A > /dev/null 2>&1; adb install -r $v.apk; for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
  adb shell svc wifi enable; adb shell svc data enable; adb shell am start -W -n $A/.MainActivity --ez prova true --es fase casa; sleep 20; adb shell am force-stop $A
  adb shell mkdir -p $D; for f in offline/*; do adb push $f $D/ > /dev/null; done
  adb shell svc wifi disable; adb shell svc data disable; sleep 5
  giro $v "1 2 3" mai dietro; giro $v "4 5" sempre strada
done
exit 0
