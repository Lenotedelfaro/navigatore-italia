#!/bin/sh
# Avvia l'app nell'emulatore e fotografa le schermate principali.
mkdir -p schermate
A=it.navigatore.italia
adb install -r uscita/Navigatore-Italia-emulatore.apk
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
adb shell settings put system screen_off_timeout 1800000
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true "$@"; }
foto() { adb exec-out screencap -p > schermate/$1.png; }
adb shell settings put global hide_error_dialogs 1; adb logcat -G 8M; adb logcat -c
apri --es stile giorno --es fase casa; sleep 45; foto 1-casa
apri --es stile giorno --es fase itinerari; sleep 50; foto 2-itinerari
apri --es stile giorno --es fase guida --es auto utilitaria; sleep 65; foto 3-guida; sleep 25; foto 4-guida
apri --es stile notte --es fase guida --es auto crossover; sleep 70; foto 5-notte
apri --es stile plastico --es fase guida --es modo moto; sleep 70; foto 6-moto
apri --es stile giorno --es fase casa --es modo auto --es auto suv; sleep 30
adb shell input tap 1000 590; sleep 14; foto 7-garage
adb logcat -d | grep -iE "AndroidRuntime|FATAL|filament|Mbgl|navigatore" | tail -300 > schermate/registro.txt
adb shell dumpsys gfxinfo $A | head -40 > schermate/grafica.txt
# la prova fallisce se l'app si è chiusa da sola
if adb logcat -b crash -d | grep -q $A; then adb logcat -b crash -d | tail -60 > schermate/chiusura.txt; echo '::error::L app si chiude da sola'; exit 1; fi
exit 0
