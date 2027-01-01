#!/bin/sh
# Uscire dall'account Google: i dati si tolgono dal telefono solo quando sono su (un finto) Drive, e non passano a un altro account.
sed -n '1,/^adb push/p' tools/prova-drive.sh | sed '$d' > testa.sh; . ./testa.sh
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true --es stile giorno --es notte mai "$@" > /dev/null; }
adb root > /dev/null; sleep 4; "$ADB" wait-for-device; adb reverse tcp:8097 tcp:8097
profilo() { apri --es fase pagina --es pagina profilo; sleep 12; }
# quello che c'è davvero nei file dell'app: luoghi, viaggi, veicoli, spese, chilometri, account e padrone dei dati
qui() { rm -rf qui; mkdir qui; for f in files/storico.json files/garage.json files/diario.json shared_prefs/navigatore.xml; do adb pull /data/data/$A/$f qui/ > /dev/null 2>&1; done; python3 -I - <<'P'
import json,re,html
def l(n):
    try: return json.load(open('qui/'+n))
    except Exception: return {}
x=open('qui/navigatore.xml').read(); p=lambda k:html.unescape((re.search(f'<string name="{k}">([^<]*)<',x) or [0,''])[1])
d=l('diario.json'); m=sum(v.get('m',0) for v in d.get('mesi',{}).values())+sum(v.get('m',0) for e in d.get('presi',{}).values() for v in e.get('mesi',{}).values()); g=l('garage.json')
print('luoghi',sum(1 for v in json.loads(p('luoghi') or '[]') if not v.get('x')),'viaggi',len(l('storico.json').get('viaggi',[])),'veicoli',len(g.get('veicoli',[])),'spese',len(g.get('spese',[])),'km',round(m/1000),'conto',p('conto') or '-','di',p('datiDi') or '-')
P
}
su() { python3 -I - $1 <<'P'
import json,sys,os
d=sys.argv[1]+'/'; l=lambda n:json.load(open(d+n)) if os.path.exists(d+n) else {}
c=l('viaggi.json'); g=l('veicoli.json').get('garage',{}); print('luoghi',len(l('navigatore.json').get('luoghi',[])),'viaggi',len(c.get('viaggi',[])),'tolti',len(c.get('tolti',{})),'azzerato',c.get('azzerato',0),'spese',len(g.get('spese',[])),'veicoli',len(g.get('veicoli',[])))
P
}
controlla() { v=$($1 $2 | tee -a schermate/conti.txt); echo "   $v"; echo "$v" | grep -qE "$3" && bene "$4" || male "$4: $v"; }
fila() { apri --es fase casa; sleep 20; adb push tools/prova/miei-dati.json /sdcard/Download/miei-dati.json; adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null 2>&1; }
prendi() { profilo; tocca "Riprendi i dati da un file"; sleep 6; for r in 1 2 3 4 5; do tocca miei-dati.json 3 fermo; sleep 6; [ "$(adb logcat -d | grep -c "ripresi:")" -ge $1 ] && break; done; }
entra() { profilo; tocca "Accedi con Google"; sleep 10; }
salvali() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity > /dev/null; sleep 30; tocca "Sì, salvali nel mio Drive" 3 fermo; sleep 12; }
VUOTO='luoghi 0 viaggi 0 veicoli 0 spese 0 km 0 conto - di -'
fila; "$ADB" get-state > /dev/null 2>&1 || { echo 'NO il telefono simulato si è spento da solo' | tee -a schermate/esito.txt; exit 1; }; prendi 1; controlla qui "" "luoghi 1 viaggi 3 veicoli 1 spese 3 km 29 conto - di -" "dati di partenza"
entra; controlla qui "" "conto prova@example.com di prova@example.com" "entrato, e i dati hanno un padrone"
# 1. viaggi e statistiche non sono su Drive: si dice, e si possono salvare prima di uscire
profilo; tocca Esci; sleep 2; foto u1-scelta; testi | tee schermate/u1.txt | grep -q "Su questo telefono ci sono 3 viaggi, .* di statistiche, un veicolo con le sue spese e preferiti e destinazioni" && bene "la scelta dice che cosa c'è" || male "scelta"
tocca "Esci e togli i dati da qui" 3 fermo; sleep 8; foto u2-solo-qui; testi | tee schermate/u2.txt | grep -q "Questi dati sono solo qui" && bene "avvisa che viaggi e statistiche non sono su Drive" || male "avviso solo qui"
controlla qui "" "viaggi 3 .* conto prova" "fin qui non ha tolto niente"
tocca "Salvali su Drive ed esci" 3 fermo; sleep 12; foto u3-uscito; controlla qui "" "$VUOTO" "uscito: sul telefono non resta niente"; controlla su drive "luoghi 1 viaggi 3 tolti 0 azzerato 0(\.0)? spese 3 veicoli 1" "su Drive c'è tutto, niente risulta cancellato"
apri --es fase pagina --es pagina storico; sleep 10; foto u4-storico; apri --es fase pagina --es pagina veicoli; sleep 10; foto u4-veicoli
# 2. rientrando torna tutto
entra; salvali; controlla qui "" "luoghi 1 viaggi 3 veicoli 1 spese 3 km 29 conto prova" "rientrando torna tutto"
# 3. Drive non risponde: non toglie niente, poi si riprova
profilo; tocca Esci; sleep 2; adb reverse --remove tcp:8097; tocca "Esci e togli i dati da qui" 3 fermo; sleep 10; foto u5-drive-giu; testi | tee schermate/u5.txt | grep -q "Prima di togliere i dati" && bene "Drive non risponde: lo dice" || male "Drive non risponde"
controlla qui "" "viaggi 3 .* conto prova" "con Drive spento non ha tolto niente"
adb reverse tcp:8097 tcp:8097; tocca Riprova 3 fermo; sleep 14; controlla qui "" "$VUOTO" "riprovando esce e toglie"; controlla su drive "luoghi 1 viaggi 3 tolti 0 azzerato 0(\.0)? spese 3 veicoli 1" "Drive sempre intero"
# 4. uscire lasciando i dati, e un altro account che entra
entra; salvali; profilo; tocca Esci; sleep 2; tocca "Esci e lascia i dati qui" 3 fermo; sleep 6; foto u6-lasciati; controlla qui "" "luoghi 1 viaggi 3 veicoli 1 spese 3 km 29 conto - di prova@example.com" "uscito lasciando i dati"
echo altro@example.com > chi.txt; entra; foto u7-altro; testi | tee schermate/u7.txt | grep -q "Dati di un altro account" && bene "un altro account: chiede prima" || male "altro account"
adb shell input keyevent 4; sleep 4; controlla qui "" "viaggi 3 .* conto - di prova@example.com" "chiudendo non entra e non cambia niente"; [ ! -d drive-altro ] && bene "nel Drive dell'altro non è andato niente" || male "Drive dell'altro"
entra; tocca "Toglili da qui" 3 fermo; tocca "Tocca di nuovo: quello che non è su Drive si perde" 3 fermo; sleep 12; foto u8-tolti; controlla qui "" "luoghi 0 viaggi 0 veicoli 0 spese 0 km 0 conto altro@example.com di altro@example.com" "l'altro account parte vuoto"; controlla su drive-altro "spese 0 veicoli 0" "il suo Drive non prende i dati del primo"; controlla su drive "luoghi 1 viaggi 3 tolti 0 azzerato 0(\.0)? spese 3 veicoli 1" "il Drive del primo è rimasto intero"
# 5. togliere lo stesso, con due tocchi
prendi 2; profilo; tocca Esci; sleep 2; tocca "Esci e togli i dati da qui" 3 fermo; sleep 8; tocca "Togli lo stesso" 3 fermo; controlla qui "" "viaggi 3" "un tocco solo non basta"; tocca "Tocca di nuovo: questi dati si perdono" 3 fermo; sleep 8; foto u9-tolti; controlla qui "" "$VUOTO" "con il secondo tocco li toglie"
adb logcat -d | grep -iE "AndroidRuntime|FATAL|navigatore" | grep -v "ActivityManager\|WindowManager\|ConnectivityS\|WifiNet" | tail -300 > schermate/registro.txt; adb logcat -b crash -d | tail -80 > schermate/chiusura.txt
grep -q "$A" schermate/chiusura.txt && male "si è chiusa da sola" || bene "nessuna chiusura"; exit $E
