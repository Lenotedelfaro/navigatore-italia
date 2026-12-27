mkdir -p schermate; A=it.navigatore.italia; adb logcat -G 8M
adb install -r $APK; for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
adb shell settings put system screen_off_timeout 1800000; adb shell wm size 720x1600; adb shell wm density 280; adb shell settings put global hide_error_dialogs 1
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true "$@" > /dev/null; }
foto() { adb exec-out screencap -p > schermate/$V-$1.png; }
cpu() { P=$(adb shell pidof $A); echo "ESITO $V $1: filo principale $(adb shell cat /proc/$P/task/$P/stat | awk '{print $14+$15}') tutta $(adb shell cat /proc/$P/stat | awk '{print $14+$15}')"; }
sleep 20; apri --es stile giorno --es notte mai --es fase casa; sleep 60
for g in 1 2; do adb logcat -c; T=$(date +%s); apri --es stile giorno --es notte mai --es fase chiusa; for i in $(seq 1 60); do sleep 3; adb logcat -d | grep -q 'chiusa \[' && break; done; echo "ESITO $V giro $g: $(( $(date +%s) - T )) s"; cpu "giro $g"; done
apri --es stile giorno --es notte mai --es fase guida; sleep 40; foto guida-40; sleep 30; foto guida-70; sleep 50; foto guida-120; cpu guida
apri --es stile giorno --es notte mai --es fase casa --es zoom 16; sleep 40; foto casa-40; sleep 40; foto casa-80; cpu casa
adb shell dumpsys gfxinfo $A | grep -E "Total frames|Janky|percentile" | head -6 | sed "s/^/ESITO $V /"
