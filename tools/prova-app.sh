#!/bin/sh
# Avvia l'app nell'emulatore e fotografa le schermate principali.
mkdir -p schermate
A=it.navigatore.italia
adb install -r uscita/Navigatore-Italia-emulatore.apk
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
adb shell settings put system screen_off_timeout 1800000
adb shell wm size 720x1600; adb shell wm density 280
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true "$@"; }
foto() { adb exec-out screencap -p > schermate/$1.png; }
adb shell settings put global hide_error_dialogs 1; adb logcat -G 8M; adb logcat -c
apri --es stile giorno --es fase casa; sleep 60; foto 1-casa
apri --es stile giorno --es fase itinerari; sleep 55; foto 2-itinerari
apri --es stile giorno --es fase guida --es auto utilitaria; sleep 85; foto 3-guida
apri --es stile notte --es fase guida --es auto crossover; sleep 75; foto 4-notte
apri --es stile plastico --es fase guida --es modo moto; sleep 60; foto 5-moto
apri --es stile giorno --es fase pagina --es pagina garage --es modo auto --es auto suv; sleep 60; foto 6-garage
apri --es stile giorno --es fase pagina --es pagina zone; sleep 25; foto 6-mappe
# senza rete, con le mappe salvate
D=/sdcard/Android/data/$A/files/mappe
adb shell mkdir -p $D
for f in offline/*; do adb push $f $D/ > /dev/null; done
adb shell ls -la $D > schermate/file.txt
adb shell svc wifi disable; adb shell svc data disable; sleep 5
adb shell ping -c 1 -W 3 1.1.1.1 >> schermate/file.txt 2>&1
apri --es stile giorno --es fase itinerari --ez lungo true; sleep 75; foto 7-offline-firenze
apri --es stile giorno --es fase itinerari --ez lungo true --ez caselli true; sleep 60; foto 7-offline-senza-caselli
apri --es stile notte --es fase guida; sleep 80; foto 8-offline-guida
adb logcat -d | grep -iE "AndroidRuntime|FATAL|filament|Mbgl|navigatore" | tail -300 > schermate/registro.txt
adb shell dumpsys gfxinfo $A | head -40 > schermate/grafica.txt
# la prova fallisce se l'app si è chiusa da sola
if adb logcat -b crash -d | grep -q $A; then adb logcat -b crash -d | tail -60 > schermate/chiusura.txt; echo '::error::L app si chiude da sola'; exit 1; fi
exit 0
