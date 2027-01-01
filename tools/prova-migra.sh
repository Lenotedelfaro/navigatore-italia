#!/bin/sh
# Dalla 2.3 che c'è sui telefoni alla 2.9, con aggiornamento.zip preso dal sito di prova e installato dall'app stessa: i dati devono restare.
mkdir -p schermate; A=it.navigatore.italia; ADB=$(command -v adb); adb() { timeout -k 5 150 "$ADB" "$@"; }
adb install -r sito/vecchia.apk; for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
adb shell settings put system screen_off_timeout 1800000; adb shell wm size 720x1600; adb shell wm density 280; adb shell settings put global hide_error_dialogs 1; adb logcat -G 8M; adb logcat -c; adb reverse tcp:8099 tcp:8099
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true "$@" > /dev/null; }
foto() { timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png; }
ver() { adb shell dumpsys package $A | grep -m1 versionCode | tee -a schermate/versioni.txt; adb shell dumpsys package $A | grep -m1 versionName | tee -a schermate/versioni.txt; }
ver; apri --es stile plastico --es notte sempre --es fase casa --es modo moto --ez diario true --ez storico true; sleep 50; foto 1-prima-casa
apri --es stile plastico --es notte sempre --es fase pagina --es pagina statistiche; sleep 14; foto 2-prima-statistiche
adb shell appops set $A REQUEST_INSTALL_PACKAGES allow
apri --es stile plastico --es notte sempre --es modo moto --es fase aggiorna --es sito http://localhost:8099/; sleep 40; foto 3-aggiorna; sleep 20; foto 4-conferma
for k in 1 2 3; do adb shell uiautomator dump /sdcard/u.xml > /dev/null 2>&1; adb pull /sdcard/u.xml u.xml > /dev/null 2>&1
P=$(python3 -I -c "
import re;t=open('u.xml').read()
m=[x for x in re.findall(r'text=\"([^\"]*)\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',t) if x[0].lower() in ('update','install','aggiorna','installa')]
print((int(m[-1][1])+int(m[-1][3]))//2,(int(m[-1][2])+int(m[-1][4]))//2) if m else None" 2>/dev/null); [ -n "$P" ] && [ "$P" != None ] && { adb shell input tap $P; break; }; sleep 4; done
sleep 35; ver; foto 5-dopo
adb root > /dev/null; sleep 4; "$ADB" wait-for-device; adb reverse tcp:8099 tcp:8099
adb shell "ls /data/data/$A/shared_prefs /data/data/$A/files; grep -c 'Casa di prova' /data/data/$A/shared_prefs/*.xml" > schermate/dati-dopo.txt
adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity > /dev/null; sleep 40; foto 6-apertura-vera
for g in luoghi statistiche storico garage veicoli app; do apri --es fase pagina --es pagina $g; sleep 16; foto 7-$g; done
apri --es fase itinerari --ez lungo true; sleep 50; foto 8-itinerari; apri --es fase guida; sleep 70; foto 9-guida
adb logcat -d | grep -iE "AndroidRuntime|FATAL|navigatore" | tail -300 > schermate/registro.txt; adb logcat -b crash -d | tail -80 > schermate/chiusura.txt
grep -q "versionCode=63 " schermate/versioni.txt && grep -q "versionName=2.9.1" schermate/versioni.txt || { echo "NO la 2.9.1 non si è installata"; exit 1; }
grep -q "Casa di prova" schermate/dati-dopo.txt || grep -qE ":[1-9]" schermate/dati-dopo.txt || { echo "NO i luoghi non ci sono più"; exit 1; }
grep -q "$A" schermate/chiusura.txt && { echo "NO l'app si è chiusa da sola"; exit 1; }; echo "SI aggiornata e dati al loro posto"
