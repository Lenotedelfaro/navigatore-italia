#!/bin/sh
# L'accesso di prova nell'app (nome utente e password, amici inventati), le richieste di navigazione di altre app e l'auto ferma con un GPS che balla.
mkdir -p schermate; A=it.navigatore.italia; ADB=$(command -v adb); adb() { timeout -k 5 150 "$ADB" "$@"; }; E=0
adb install -r sito/Navigatore-Italia-emulatore.apk; for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done; adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher
adb shell settings put system screen_off_timeout 1800000; adb shell wm size 720x1600; adb shell wm density 280; adb shell settings put global hide_error_dialogs 1; adb logcat -G 8M; adb logcat -c; adb reverse tcp:8099 tcp:8099
apri() { adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity --ez prova true --es stile giorno --es notte mai --es sito http://localhost:8099/ "$@" > /dev/null; }
foto() { timeout -k 5 40 "$ADB" exec-out screencap -p > schermate/$1.png; }
male() { echo "NO $1" | tee -a schermate/esito.txt; E=1; }; bene() { echo "SI $1" | tee -a schermate/esito.txt; }
albero() { adb shell uiautomator dump /sdcard/u.xml > /dev/null 2>&1; adb pull /sdcard/u.xml u.xml > /dev/null 2>&1; }
testi() { albero; python3 -I -c "
import re,html;print('|'.join(html.unescape(x) for x in re.findall(r'(?:text|content-desc)=\"([^\"]+)\"',open('u.xml').read())))"; }
# punto TESTO: il centro del testo sullo schermo; punto '#1': il primo campo da scrivere
punto() { python3 -I - "$1" <<'P'
import re,sys,html
c=sys.argv[1]; n=re.findall(r'<node [^>]*>',open('u.xml').read()); v=lambda x,k:(re.search(' '+k+'="([^"]*)"',x) or [0,''])[1]
n=[x for x in n if 'EditText' in v(x,'class')][int(c[1:])-1:] if c[0]=='#' else [x for x in n if html.unescape(v(x,'text')).lower()==c.lower()]
b=[list(map(int,re.findall(r'\d+',v(x,'bounds')))) for x in n]; b=[x for x in b if x[1]>60 and x[3]<1570]
if b: print((b[0][0]+b[0][2])//2,(b[0][1]+b[0][3])//2)
P
}
tocca() { for k in $(seq 1 ${2:-8}); do albero; Q=$(punto "$1"); [ -n "$Q" ] && { adb shell input tap $Q; sleep 1; return 0; }; [ "$3" = fermo ] || adb shell input swipe 360 1250 360 800 400; sleep 2; done; male "non trovo $1"; foto "manca-$(echo $1 | tr -cd a-zA-Z0-9)"; return 1; }
entra() { tocca "Accesso di prova (test account)"; sleep 3; tocca '#1' 3 fermo; adb shell input text "$1"; sleep 1; tocca '#2' 3 fermo; adb shell input text "$2"; sleep 1; foto $3; tocca "Entra (sign in)" 4 fermo; sleep 8; }
if [ "$PARTE" != sosta ]; then
"$ADB" emu geo fix 11.3387 44.4938 > /dev/null
apri --es fase pagina --es pagina profilo; sleep 25; foto 1-profilo; entra controllo sbagliata 2-modulo; foto 2-sbagliata; testi | tee schermate/sbagliata.txt | grep -q "non corretti" && bene "con la password sbagliata non si entra" || male "password sbagliata"
apri --es fase pagina --es pagina profilo; sleep 20; entra controllo prova-inventata-1 3-modulo; foto 3-entrato; testi | tee schermate/entrato.txt | grep -q "(prova)" && bene "si entra e si vedono gli amici inventati" || male "amici inventati"
tocca Classifica 3 fermo; sleep 6; foto 4-classifica
apri --es fase pagina --es pagina profilo; sleep 20; foto 5-profilo; testi > schermate/profilo.txt; grep -q "Account di prova" schermate/profilo.txt && ! grep -q "Sincronizza ora" schermate/profilo.txt && bene "riaprendo si resta dentro, senza i tasti di Drive" || male "profilo dell'accesso di prova"
apri --es fase casa; sleep 40; foto 6-mappa
adb shell am start -a android.intent.action.NAVIGATE -d "geo:44.5100,11.3600" > schermate/naviga.txt 2>&1; sleep 30; foto 7-navigate; testi | tee schermate/navigate.txt | grep -qi "parti" && bene "la richiesta di un'altra app mostra gli itinerari" || male "richiesta di navigazione"
tocca Parti 3 fermo; sleep 15; foto 8-guida; adb shell am start -a android.intent.action.NAVIGATE -d "geo:44.4700,11.2800" > /dev/null 2>&1; sleep 25; foto 9-seconda; testi | tee schermate/seconda.txt | grep -qi "parti" && bene "in guida, una nuova richiesta mostra i nuovi itinerari" || male "seconda richiesta"
# il controllo che Android fa da solo ogni tre ore parla con il sito vero, che non conosce la chiave di questo sito di prova: se è capitato, si rientra
apri --es fase pagina --es pagina profilo; sleep 15; testi | grep -q "Account di prova" || { echo "rientro"; entra controllo prova-inventata-1 9-di-nuovo; }
adb push tools/prova/miei-dati.json /sdcard/Download/miei-dati.json; adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null 2>&1; apri --es fase pagina --es pagina profilo; sleep 20; tocca "Riprendi i dati da un file"; sleep 6; for r in 1 2 3; do tocca miei-dati.json 3 fermo; sleep 6; adb logcat -d | grep -q "ripresi:" && break; done
apri --es fase pagina --es pagina profilo; sleep 15; tocca Esci; sleep 2; foto 9-uscita; testi | tee schermate/uscita.txt; tocca "Esci e togli i dati da qui" 3 fermo; sleep 3; foto 9-uscita-avviso; testi | tee -a schermate/uscita.txt | grep -q "non sono in un account" && bene "uscendo dall'accesso di prova avvisa che i dati sono solo qui" || male "avviso all'uscita"
tocca "Togli lo stesso" 3 fermo; tocca "Tocca di nuovo: questi dati si perdono" 3 fermo; sleep 8; foto 9-uscito; adb logcat -d | grep -q "tolti da qui: restano \[0, 0\] 0 \[0, 0, 0\] 0.0" && bene "uscito, dati tolti" || male "dati tolti"; apri --es fase pagina --es pagina profilo; sleep 15; entra controllo prova-inventata-1 9-rientro
mv sito/accesso-prova.php via.php; apri --es fase casa; sleep 30; adb shell am start -n $A/.MainActivity > /dev/null; apri --es fase pagina --es pagina profilo; sleep 20; foto 10-spento; testi > schermate/spento.txt; grep -q "Accedi con Google" schermate/spento.txt && ! grep -q "test account\|Account di prova" schermate/spento.txt && bene "tolto il file, l'accesso di prova non c'è più" || male "spegnimento"
fi
if [ "$PARTE" != accesso ]; then
# GPS vero del telefono simulato: dieci secondi buoni, poi balla di qualche metro per un minuto e mezzo, poi si parte
apri --es fase casa; sleep 15; "$ADB" emu geo fix 12.4964 41.9028 > /dev/null; adb shell am force-stop $A; adb shell am start -W -n $A/.MainActivity > /dev/null; adb root > /dev/null; sleep 5; "$ADB" wait-for-device
python3 - "$ADB" <<'P' 2>&1 | tee schermate/sosta.txt
import subprocess,sys,time,random,io,math,os
A=sys.argv[1]; random.seed(4); manda=lambda lon,lat,v:subprocess.run([A,'emu','geo','fix',f'{lon:.7f}',f'{lat:.7f}','50','9',f'{v:.2f}'],capture_output=True,timeout=20)
def foto(n): open(f'schermate/{n}.png','wb').write(subprocess.run([A,'exec-out','screencap','-p'],capture_output=True,timeout=60).stdout)
for i in range(45): manda(12.4964,41.9028,0); time.sleep(1)
foto('s0'); x=y=0; n=1
# MANO=1: il telefono è in mano e si gira di qua e di là, con giroscopio e bussola d'accordo; l'auto è sempre ferma
mano=os.environ.get('MANO')=='1'; th=0.; tp=time.time(); w=0.
def gira(i):
    global th,tp,w
    o=time.time(); th+=w*(o-tp); tp=o; w=.5 if i//9%2==0 else -.35
    for c in (f'gyroscope 0:{w}:0',f'magnetic-field {22*math.sin(th):.2f}:{-42}:{-22*math.cos(th):.2f}'): subprocess.run([A,'emu','sensor','set',*c.split()],capture_output=True,timeout=20)
# Android che dimentica la richiesta, come dopo un aggiornamento: l'app se ne deve accorgere
print('dimentica:',subprocess.run([A,'shell','am broadcast -a android.intent.action.PACKAGE_RESTARTED -d package:it.navigatore.italia --ei android.intent.extra.UID $(stat -c %u /data/data/it.navigatore.italia)'],capture_output=True,text=True).stdout.strip()[-60:])
for i in range(90):
    if mano: gira(i)
    x=x*.9+(random.random()-.5)*9; y=y*.9+(random.random()-.5)*9; manda(12.4964+x/82900,41.9028+y/111320,random.random()*.4); time.sleep(.8)
    if i%15==14: foto(f's{n}'); n+=1
if mano: print('girato fino a',round(math.degrees(th)),'gradi; sensori:',subprocess.run([A,'emu','sensor','get','magnetic-field'],capture_output=True,text=True).stdout.strip()[:60]); subprocess.run([A,'emu','sensor','set','gyroscope','0:0:0'],capture_output=True)
print('parte alle',time.strftime('%H:%M:%S'))
for i in range(1,31):
    manda(12.4964,41.9028+i*10/111320,19.5); time.sleep(.9)
    if i==10: foto('s-via10')
print('fine alle',time.strftime('%H:%M:%S')); foto('s-via')
from PIL import Image,ImageChops
b=(60,420,660,1150); im=lambda k:Image.open(f'schermate/{k}.png').convert('RGB').crop(b)
def diversi(p,q): d=ImageChops.difference(im(p),im(q)).convert('L').point(lambda z:255 if z>40 else 0); return sum(d.histogram()[255:])*100/(d.width*d.height)
f=[diversi('s1',f's{k}') for k in range(2,n)]; v=diversi('s1','s-via'); print('punti cambiati da fermo, per cento:',' '.join(f'{z:.2f}' for z in f),'; in marcia:',f'{v:.1f}'); print('dopo dieci secondi:',round(diversi('s1','s-via10'),1)); print('FERMA' if max(f)<1 and v>5 else 'SI MUOVE')
P
grep -q "^FERMA" schermate/sosta.txt && bene "auto e mappa immobili da fermi, poi ripartono" || male "auto ferma"
fi
adb logcat -d | grep -iE "AndroidRuntime|FATAL|navigatore" | grep -v "ActivityManager\|WindowManager\|ConnectivityS\|WifiNet" | tail -300 > schermate/registro.txt; adb logcat -b crash -d | tail -80 > schermate/chiusura.txt
grep -q "$A" schermate/chiusura.txt && male "si è chiusa da sola" || bene "nessuna chiusura"; exit $E
