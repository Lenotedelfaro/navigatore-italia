A=it.navigatore.italia; O=misure; mkdir -p $O
adb install -r uscita/Navigatore-Italia-emulatore.apk | tail -1
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
adb shell settings put global hide_error_dialogs 1; sleep 20; adb shell wm size 720x1600; adb shell wm density 280; adb reverse tcp:8099 tcp:8099; adb shell settings put system screen_off_timeout 1800000
S="--es sito http://localhost:8099/ --es amici $(cat amico2.txt)"
tocca() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml u.xml >/dev/null 2>&1; P=$(python3 -c "
import re,sys;t=open('u.xml').read()
m=[x for x in re.findall(r'text=\"([^\"]*)\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',t) if x[0].lower()==sys.argv[1].lower()]
print((int(m[-1][1])+int(m[-1][3]))//2,(int(m[-1][2])+int(m[-1][4]))//2) if m else print('')" "$1"); echo "tocco $1: $P"; [ -n "$P" ] && adb shell input tap $P; }
foto() { adb exec-out screencap -p > $O/$1.png; }
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true "$@" >/dev/null; }
apri --es stile giorno --es notte mai --es fase casa $S; sleep 25; tocca 'Non ora'; sleep 3
adb shell am force-stop $A; adb root >/dev/null; sleep 4; adb reverse tcp:8099 tcp:8099
F=/data/data/$A/shared_prefs/navigatore.xml; adb shell "sed -i 's#</map>#<string name=\"conto\">teo@example.com</string></map>#' $F"
apri --es stile giorno --es notte mai --es fase pagina --es pagina profilo $S; sleep 15; foto 6-profilo-dentro
tocca "Scarica i miei dati"; sleep 6; foto 7-salva-file; adb logcat -c; tocca "Save"; for i in 1 2 3 4 5 6 7 8; do sleep 5; echo "ESITO dopo $((i*5)) s: $(adb shell stat -c %s /sdcard/Download/PartiOra-i-miei-dati.json)"; done; foto 8-salvato; adb logcat -d | grep -E "navigatore|AndroidRuntime|ActivityTaskManager.*(MainActivity|navigatore)|DocumentsUI" | cut -c1-200 | tail -15 | sed "s/^/ESITO log /"
adb shell 'find /sdcard/Download /sdcard/Documents -name "PartiOra*" 2>/dev/null'; adb shell cat /sdcard/Download/PartiOra-i-miei-dati.json > d.json; python3 -c "
import json;d=json.load(open('d.json'));print('ESITO file',list(d),list(d['sito']),d['sito']['utenza']['email'])"
adb shell dumpsys package $A | grep -iE "flags=|ALLOW_BACKUP" | head -2; adb shell bmgr backupnow $A 2>&1 | tail -3
echo "ESITO chiusure $(adb logcat -b crash -d | grep -c "Process: $A")"
for f in $O/*.png; do echo "IMMAGINE $(basename $f)"; python3 -c "
import base64,io,sys
from PIL import Image
m=Image.open(sys.argv[1]).convert('RGB').resize((360,800));b=io.BytesIO();m.save(b,'JPEG',quality=60);s=base64.b64encode(b.getvalue()).decode()
for i in range(0,len(s),3000): print('B64 '+s[i:i+3000])" $f; done
exit 0
