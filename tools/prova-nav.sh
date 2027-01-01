#!/bin/sh
# Due PartiOra sullo stesso telefono: quella di sempre e «PartiOra Nav». I dati passano con il file, come farebbe una persona, e ognuna si aggiorna per conto suo.
mkdir -p schermate; A=it.navigatore.italia; N=$A.nav; ADB=$(command -v adb); adb() { timeout -k 5 150 "$ADB" "$@"; }; E=0
adb install -r sito/Navigatore-Italia-emulatore.apk; adb install -r sito/nav.apk
for x in $A $N; do for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $x android.permission.$p; done; adb shell appops set $x REQUEST_INSTALL_PACKAGES allow; done
adb shell settings put system screen_off_timeout 1800000; adb shell wm size 720x1600; adb shell wm density 280; adb shell settings put global hide_error_dialogs 1; adb logcat -G 8M; adb logcat -c; adb reverse tcp:8099 tcp:8099
apri() { P=$1; shift; adb shell am force-stop $P; adb shell am start -W -n $P/$A.MainActivity --ez prova true --es stile plastico --es notte mai "$@" > /dev/null; }
foto() { timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png; }
male() { echo "NO $1" | tee -a schermate/esito.txt; E=1; }; bene() { echo "SI $1" | tee -a schermate/esito.txt; }
# tocca la scritta $1, anche scorrendo in giù; $2 quante volte provare
tocca() { for k in $(seq 1 ${2:-8}); do adb shell uiautomator dump /sdcard/u.xml > /dev/null 2>&1; adb pull /sdcard/u.xml u.xml > /dev/null 2>&1
Q=$(python3 -I - "$1" <<'P'
import re,sys
try: t=open('u.xml').read()
except OSError: t=''
m=[x for x in re.findall(r'text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',t) if x[0].lower()==sys.argv[1].lower() and int(x[4])<1540 and int(x[2])>60]
if m: print((int(m[0][1])+int(m[0][3]))//2,(int(m[0][2])+int(m[0][4]))//2)
P
); [ -n "$Q" ] && { adb shell input tap $Q; return 0; }; [ "$3" = fermo ] || adb shell input swipe 360 1250 360 650 400; sleep 3; done; echo "non trovo $1"; cp u.xml "schermate/manca-$(echo $1 | tr -cd a-zA-Z).xml"; return 1; }
ver() { adb shell dumpsys package $1 | grep -m1 versionCode | tr -d ' ' | cut -d m -f1; }
# 1. nell'app di sempre ci sono un luogo, viaggi e statistiche: si salva il file
apri $A --es fase pagina --es pagina luoghi --ez diario true --ez storico true; sleep 30
adb shell am force-stop $A; apri $A --es fase aggiorna --es sito http://localhost:8099/manca/; sleep 15
apri $A --es fase pagina --es pagina statistiche; sleep 14; foto 1-vecchia-statistiche; apri $A --es fase pagina --es pagina storico; sleep 12; foto 1-vecchia-storico
apri $A --es fase pagina --es pagina profilo; sleep 14; tocca "Scarica i miei dati"; sleep 8; foto 2-salva; tocca Save 4 fermo; sleep 8; foto 2-salvato
adb shell "ls -la /sdcard/Download" | tee schermate/scaricati.txt; adb pull /sdcard/Download/PartiOra-i-miei-dati.json dati.json > /dev/null && python3 -I -c "
import json;q=json.load(open('dati.json'))['telefono'];print('luoghi',len(q['luoghi']),'viaggi',len(q['storico']['viaggi']),'mesi',len(q['diario']['mesi']))" | tee schermate/file-dati.txt
# 2. l'altra parte vuota, poi riprende tutto dal file
adb shell am start -W -n $N/$A.MainActivity > /dev/null; sleep 30; foto 3-nav-prima-apertura
apri $N --es fase pagina --es pagina statistiche; sleep 14; foto 3-nav-vuota
for g in 1 2; do apri $N --es fase pagina --es pagina profilo; sleep 14; tocca "Riprendi i dati da un file"; sleep 8; foto 4-scegli-$g; tocca PartiOra-i-miei-dati.json 5 fermo; sleep 4; foto 4-ripresi-$g; sleep 4; done
adb logcat -d | grep "ripresi:" | tee schermate/ripresi.txt
for g in statistiche storico luoghi; do apri $N --es fase pagina --es pagina $g; sleep 14; foto 5-nav-$g; done
head -1 schermate/ripresi.txt | grep -qE "ripresi: [1-9][0-9]* luog.*, [1-9][0-9]* viaggi, statistiche true" && bene "dal file tornano luoghi, viaggi e statistiche" || male "dal file non torna tutto"
sed -n 2p schermate/ripresi.txt | grep -q "ripresi: 0 luoghi, 0 viaggi" && bene "la seconda volta non raddoppia" || male "la seconda volta"
# 3. guida vera con quella nuova mentre l'altra è installata
apri $N --es fase guida; sleep 75; foto 6-nav-guida
adb shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.LAUNCHER | grep -E "packageName=$A" | sort | uniq -c > schermate/icone.txt
adb shell input keyevent HOME; sleep 2; adb shell input swipe 360 1400 360 400 300; sleep 4; foto 6-icone
# 4. l'aggiornamento di Nav non tocca l'altra
echo "prima: sito $(ver $A) nav $(ver $N)" | tee schermate/versioni.txt
apri $N --es fase aggiorna --es sito http://localhost:8099/; sleep 45; foto 7-nav-aggiorna
for w in Update Install Aggiorna; do tocca $w 1 fermo && break; done; sleep 30; echo "dopo: sito $(ver $A) nav $(ver $N)" | tee -a schermate/versioni.txt
grep -q "dopo: sito versionCode=63 *nav versionCode=900000" schermate/versioni.txt && bene "Nav si aggiorna da sola, l'altra resta com'era" || male "aggiornamento di Nav"
apri $N --es fase pagina --es pagina statistiche; sleep 14; foto 8-nav-dopo
# 5. togliendo quella di sempre, Nav conserva i suoi dati
apri $A --es fase pagina --es pagina statistiche; sleep 14; foto 8-vecchia-ancora
adb uninstall $A; apri $N --es fase pagina --es pagina storico; sleep 14; foto 9-nav-sola
adb logcat -d | grep -iE "AndroidRuntime|FATAL|navigatore" | tail -300 > schermate/registro.txt; adb logcat -b crash -d | tail -80 > schermate/chiusura.txt
grep -q "$A" schermate/chiusura.txt && male "una delle due si è chiusa da sola" || bene "nessuna chiusura"; exit $E
