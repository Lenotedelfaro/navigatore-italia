mkdir -p schermate; A=it.navigatore.italia; adb logcat -G 8M
adb install -r sito/Navigatore-Italia-emulatore.apk; for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS RECORD_AUDIO; do adb shell pm grant $A android.permission.$p; done
adb shell settings put system screen_off_timeout 1800000; adb shell settings put global hide_error_dialogs 1

apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true "$@" > /dev/null; }
foto() { adb exec-out screencap -p > schermate/$1.png; }
tocca() { adb shell uiautomator dump /sdcard/u.xml > /dev/null 2>&1; adb pull /sdcard/u.xml u.xml > /dev/null 2>&1; P=$(python3 -c "
import re,sys
s=open('u.xml').read(); m=re.search(r'(?:content-desc|text)=\"'+re.escape(sys.argv[1])+r'\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',s)
print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2) if m else print('')" "$1"); echo "ESITO tocca $1: $P"; [ -n "$P" ] && adb shell input tap $P; sleep 3; }
adb reverse tcp:8099 tcp:8099; K=$(cat amico.txt); L="--es sito http://localhost:8099/ --es amici $K"

adb shell wm size 720x1600; adb shell wm density 280; sleep 25
apri --es stile giorno --es notte mai --es fase casa --es zoom 16.4; sleep 150; foto a-casa
apri --es stile giorno --es notte mai --es fase casa --es zoom 16.4; sleep 120; foto b-casa
apri --es stile giorno --es notte mai --es batteria sempre --es fase casa --es zoom 16.4; sleep 120; foto c-senza-palazzi
apri --es stile giorno --es notte mai --es vista alto --es fase casa; sleep 100; foto d-alto
adb logcat -d | grep -E "navigatore *: *(conta|simboli)" | tail -40 | sed 's/^/ESITO /'
adb logcat -d | grep -E "Mbgl" | grep -vi "debug" | tail -15 | sed 's/^/ESITO /'
