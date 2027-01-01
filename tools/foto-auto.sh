#!/bin/sh
# Le fotografie di Android Auto per la scheda di Google Play: schermo grande, in italiano e a 24 ore.
mkdir -p schermate; A=it.navigatore.italia; ADB=$(command -v adb); adb() { timeout -k 5 100 "$ADB" "$@"; }
[ "$COME" = wm ] && { adb shell wm size 1920x1080; adb shell wm density 240; sleep 5; }
U=$(adb shell am get-current-user | tr -d '\r'); for u in 0 $U; do adb shell settings --user $u put system time_12_24 24; done; adb shell settings put global time_12_24 24
adb shell cmd alarm set-timezone Europe/Rome; adb shell wm size > schermate/schermo.txt; adb shell wm density >> schermate/schermo.txt
if adb root | grep -q "cannot"; then echo "niente root" >> schermate/schermo.txt; else sleep 5; "$ADB" wait-for-device; adb shell "setprop persist.sys.locale it-IT; setprop ctl.restart zygote"; sleep 30; for i in $(seq 1 30); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && adb shell pm path android > /dev/null 2>&1 && break; sleep 4; done; sleep 25; fi
adb install -r -g sito/PartiOra-vettura.apk; adb shell settings put secure location_mode 3; adb shell settings put global hide_error_dialogs 1; adb shell cmd uimode night no
U=$(adb shell am get-current-user | tr -d '\r'); for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION RECORD_AUDIO POST_NOTIFICATIONS; do adb shell pm grant --user $U $A android.permission.$p; done
for h in $(adb shell pm list packages --user $U | tr -d '\r' | sed 's/package://' | grep -i "templates.host\|templates_host"); do adb shell cmd locale set-app-locales $h --user $U --locales it-IT; echo "$h" >> schermate/schermo.txt; done; adb shell getprop persist.sys.locale >> schermate/schermo.txt
adb logcat -G 8M; adb logcat -c
passo() { adb shell am broadcast --user $U -a $A.PROVA -p $A --es passo "$1" > /dev/null 2>&1; sleep $2; }
foto() { timeout -k 5 60 "$ADB" exec-out screencap -p > schermate/$1.png; python3 -I -c "import sys;p=sys.argv[1];b=open(p,'rb').read();i=b.find(b'\x89PNG');i>0 and open(p,'wb').write(b[i:])" schermate/$1.png; }
apri() { adb shell am start --user $U -n $A/androidx.car.app.activity.CarAppActivity "$@" > /dev/null 2>&1; }
apri --es passo inizio; sleep 75; foto 1-casa; passo torna 4; foto 1-casa-b
passo firenze 50; foto 2-itinerari; passo scegli 4; passo scegli 4; foto 2-itinerari-b
passo parti:5 20; foto 3-guida-a; passo parti:1 40; foto 3-guida-b; sleep 12; foto 3-guida-c; passo voce 6; foto 3-voce; passo torna 6
adb shell cmd uimode night yes; sleep 30; foto 4-notte-a; sleep 12; foto 4-notte-b
adb shell cmd uimode night no; passo autostrada 40; foto 5-itinerari-autostrada; passo parti:20 25; foto 5-autostrada-a; sleep 8; foto 5-autostrada-b; passo vicini:benzinai 12; foto 6-benzinai; passo torna 5; foto 5-autostrada-c
adb logcat -d | grep -iE "AndroidRuntime|FATAL|navigatore|CarApp" | tail -300 > schermate/registro.txt; adb logcat -b crash -d | tail -60 > schermate/chiusura.txt; exit 0
