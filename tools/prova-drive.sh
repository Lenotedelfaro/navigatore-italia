#!/bin/sh
# Viaggi, chilometri e manutenzioni: dal file della pagina web all'app, dall'app a (un finto) Google Drive, e da un altro dispositivo all'app.
mkdir -p schermate; A=it.navigatore.italia; ADB=$(command -v adb); adb() { timeout -k 5 150 "$ADB" "$@"; }; E=0
adb install -r sito/drive.apk; for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done; adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher
adb shell settings put system screen_off_timeout 1800000; adb shell wm size 720x1600; adb shell wm density 280; adb shell settings put global hide_error_dialogs 1; adb logcat -G 8M; adb logcat -c; adb reverse tcp:8099 tcp:8099; adb reverse tcp:8097 tcp:8097
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true --es stile plastico --es notte mai "$@" > /dev/null; }
foto() { timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png; }
male() { echo "NO $1" | tee -a schermate/esito.txt; E=1; }; bene() { echo "SI $1" | tee -a schermate/esito.txt; }
testi() { adb shell uiautomator dump /sdcard/u.xml > /dev/null 2>&1; adb pull /sdcard/u.xml u.xml > /dev/null 2>&1; python3 -I -c "
import re,html;print('|'.join(html.unescape(x) for x in re.findall(r'text=\"([^\"]+)\"',open('u.xml').read())))"; }
tocca() { for k in $(seq 1 ${2:-9}); do adb shell uiautomator dump /sdcard/u.xml > /dev/null 2>&1; adb pull /sdcard/u.xml u.xml > /dev/null 2>&1
Q=$(python3 -I - "$1" <<'P'
import re,sys
try: t=open('u.xml').read()
except OSError: t=''
m=[x for x in re.findall(r'text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',t) if x[0].lower()==sys.argv[1].lower() and int(x[4])<(1600 if x[0].lower()=='save' else 1540) and int(x[2])>60]
if m: print((int(m[0][1])+int(m[0][3]))//2,(int(m[0][2])+int(m[0][4]))//2)
P
); [ -n "$Q" ] && { adb shell input tap $Q; return 0; }; [ "$3" = fermo ] || adb shell input swipe 360 1250 360 750 400; sleep 2; done; echo "non trovo $1" | tee -a schermate/esito.txt; cp u.xml "schermate/manca-$(echo $1 | tr -cd a-zA-Z).xml"; foto "manca-$(echo $1 | tr -cd a-zA-Z)"; return 1; }
adb push tools/prova/miei-dati.json /sdcard/Download/miei-dati.json; adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null 2>&1
apri --es fase casa; sleep 35
for g in 1 2; do apri --es fase pagina --es pagina profilo; sleep 12; tocca "Riprendi i dati da un file"; sleep 6; foto 1-scegli-$g; for r in 1 2 3 4 5; do tocca miei-dati.json 3 fermo; sleep 6; [ "$(adb logcat -d | grep -c "ripresi:")" -ge $g ] && break; echo "tocco $r senza effetto, riprovo"; done; foto 1-ripresi-$g; done
adb logcat -d | grep "ripresi:" | tee schermate/ripresi.txt
sed -n 1p schermate/ripresi.txt | grep -q "ripresi: 1 luoghi, 3 spese, 3 viaggi, 29 km" && bene "dal file della pagina web torna tutto" || male "file della pagina web"
sed -n 2p schermate/ripresi.txt | grep -q "ripresi: 0 luoghi, 0 spese, 0 viaggi, 0 km" && bene "la seconda volta non raddoppia" || male "seconda volta"
# entra con Google (finto): prima della domanda niente viaggi su Drive
apri --es fase pagina --es pagina profilo; sleep 12; tocca "Accedi con Google"; sleep 12; foto 2-entrato
ls drive | tr '\n' ' ' | tee schermate/drive-prima.txt; [ -f drive/veicoli.json ] && [ ! -f drive/viaggi.json ] && bene "senza il sì i viaggi non vanno su Drive, le manutenzioni sì" || male "che cosa c'è su Drive senza il sì"
adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity > /dev/null; sleep 30; foto 2-domanda; tocca "Sì, salvali nel mio Drive" 3 fermo; sleep 12; foto 2-dopo-il-si
python3 -I - <<'P' | tee schermate/drive-dopo.txt
import json;c=json.load(open('drive/viaggi.json'));g=json.load(open('drive/veicoli.json'))['garage'];print('viaggi',len(c['viaggi']),'dispositivi',len(c['diari']),'spese',len(g['spese']))
P
grep -q "viaggi 3 dispositivi [12] spese 3" schermate/drive-dopo.txt && bene "viaggi e manutenzioni su Drive" || male "viaggi su Drive"
adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity > /dev/null; sleep 30; adb shell input tap 643 155; sleep 4; for k in 1 2 3 4 5 6 7 8; do testi > t.txt; grep -q "Controllato oggi" t.txt && break; adb shell input swipe 360 1250 360 850 400; sleep 1; done; foto 3-riscontro; tee schermate/riscontro.txt < t.txt; grep -q "Tutto quello che vedi" t.txt && bene "il riscontro torna" || male "riscontro"
# un altro dispositivo: un viaggio nuovo, uno cancellato, altra strada e una zona offline
python3 -I - <<'P'
import json,time
p='drive/viaggi.json';c=json.load(open(p));v=dict(c['viaggi'][0]);v.update(id='abcdefabcdef',i=v['i']+4000,f=v['f']+4000,a='Nuovo dal tablet');via=c['viaggi'].pop()['id'];c['viaggi'].insert(0,v);c['tolti'][via]=int(time.time())
c['diari']['00112233445566aa']={'t':int(time.time()*1000),'dal':0,'mesi':{time.strftime('%Y-%m'):{'m':71000,'e':71000,'s':3600,'v':1}},'comuni':{}};c['zone']['00112233445566aa']={'t':int(time.time()*1000),'che':'app','l':['isole','nord-est']};json.dump(c,open(p,'w'))
P
foto 4-prima; for k in 1 2 3 4 5; do testi | grep -q "Sincronizza ora" && break; adb shell input swipe 360 750 360 1150 400; sleep 1; done; tocca "Sincronizza ora" 3 fermo; sleep 10
for k in 1 2 3 4 5 6; do testi > t.txt; grep -q "Controllato oggi" t.txt && break; adb shell input swipe 360 1250 360 850 400; sleep 1; done; foto 4-riscontro; cat t.txt >> schermate/riscontro.txt; grep -q "100 km" t.txt && grep -q "Tutto quello che vedi" t.txt && bene "arriva quello che si è fatto altrove" || male "dati dell'altro dispositivo"
S1=$(curl -s localhost:8097/scritture); tocca "Scarica i miei dati"; sleep 6; tocca Save 4 fermo; sleep 6; foto 5-salvato; adb pull /sdcard/Download/PartiOra-i-miei-dati.json schermate/dall-app.json > /dev/null && bene "file con tutto salvato" || male "file con tutto"
python3 -I -c "
import json;j=json.load(open('schermate/dall-app.json'));v=[x['id'] for x in j['copia']['viaggi']];print('abcdefabcdef' in v, len(v), len(j['veicoli']['spese']), len(j['luoghi']))" | tee schermate/file.txt
for g in storico statistiche luoghi veicoli mappe; do apri --es fase pagina --es pagina $g; sleep 12; foto 6-$g; done; echo "$S1" > schermate/scritture.txt; curl -s localhost:8097/scritture >> schermate/scritture.txt
adb logcat -d | grep -iE "AndroidRuntime|FATAL|navigatore" | grep -v "ActivityManager\|WindowManager\|ConnectivityS\|WifiNet" | tail -300 > schermate/registro.txt; adb logcat -b crash -d | tail -80 > schermate/chiusura.txt
grep -q "$A" schermate/chiusura.txt && male "si è chiusa da sola" || bene "nessuna chiusura"; exit $E
