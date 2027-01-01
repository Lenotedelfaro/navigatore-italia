"""Comando unico: APK, AAB per Google Play, pagina web e aggiornamento.zip. Si avvia con compila-windows.bat o compila-mac.command.

Opzioni: --numero 68   il numero della versione (altrimenti quello scritto in numero.txt)
         --prova       senza chiavi: pacchetti di prova, senza domande
Le chiavi stanno fuori da questa cartella, in PartiOra-chiavi dentro la cartella dell'utente. Vedi COMPILARE.md.
"""
import argparse, base64, hashlib, os, pathlib, platform, re, shutil, subprocess, sys, tarfile, time, zipfile

QUI = pathlib.Path(__file__).resolve().parent
CASA = pathlib.Path.home()
STRUMENTI = pathlib.Path(os.environ.get('PARTIORA_STRUMENTI') or CASA / 'PartiOra-strumenti')
CHIAVI = pathlib.Path(os.environ.get('PARTIORA_CHIAVI') or CASA / 'PartiOra-chiavi')
WIN, MAC = os.name == 'nt', sys.platform == 'darwin'
ARM = platform.machine().lower() in ('arm64', 'aarch64')
# le impronte pubbliche dei due certificati veri: servono solo ad accorgersi di una chiave sbagliata o scambiata
IMPRONTE = {'app': '2713ee0e4a135990a2ebff56950a80ad0ca359694c7dbbe4dbf48846803969d3', 'play': '9062df7940163bf22139f9c4ea244b3a9370282c39a5b3ed78fe5dad5a852b33'}
ESBUILD = '0.28.2', {
    'win32-x64': '5ebpxr3nWMzrL/rnUI755Jkuee0bHL/Gq0WTF9lvcpv73wAp5eu8MfBUgWK9bhWvZjj7yX8etf/8tI8Ney695g==',
    'win32-arm64': 'PIhhEkE9uPBleRBrQEJpUn7MBnibZzbGzYWPmY3x+YoVg/95zbjB4CxPPOQ8l5tYYM4mMaCthF8/1DIfBQQyWQ==',
    'darwin-arm64': 'n4KqkOQrraxHJcgjM1RvwbigfQKIKJVpM7xp+KsxiyUSrRdIXnt73VhrPAx0fV44hgfmIVKjxMN9J1t5jySVkw==',
    'darwin-x64': 'uq6suIWYP37qzGddBKPw5QEQPi6HiLGsO7UmkpfyaYNQ3D+rN6w6WfwH+nuqcGXWvawGwxOEroO4YGnFh95azw==',
    'linux-x64': '4xTZr1FUmSoQW4XIWmit3tzQrUTZM+N3P0XV8xROKYF50XfI7xeO90+1bZvNwxIufQ9hDQVRJH5YhgPVF8A/HQ=='}
SDK = {'win': ('commandlinetools-win-17093898_latest.zip', '967ec3b35648fec8bb5720e2745b04073767a1ce'),
       'mac-arm': ('commandlinetools-mac_arm64-17093898_latest.zip', '5b48dd166df0f8c1fd468a2420f1b763df069a9c'),
       'mac-x64': ('commandlinetools-mac_x86_64-17093898_latest.zip', 'cb496b3939f2e07eb999cf766d5201641c485d2f'),
       'linux': ('commandlinetools-linux-17093898_latest.zip', '004febf4fc1c08a429c3a8bb9811ce5b48c69652')}
PEZZI_SDK = ['platforms;android-36', 'build-tools;36.0.0', 'build-tools;35.0.0', 'platform-tools']


def fai(cmd, **o):
    """Avvia un programma che non può leggere la tastiera: le risposte sono solo per le nostre domande."""
    if 'input' not in o: o.setdefault('stdin', subprocess.DEVNULL)
    return subprocess.run(cmd, **o)


def di(t=''): print(t, flush=True)
def passo(t): di(f'\n== {t}')
def basta(t): di(f'\nMI FERMO: {t}'); sys.exit(1)


def chiedi(t):
    try: return input(t).strip()
    except EOFError: return ''


def scarica(url, dove, controllo=None, nome=''):
    """curl c'è già sia su Windows sia su Mac, e usa i certificati del computer."""
    di(f'   scarico {nome or url.rsplit("/", 1)[1]}')
    if fai(['curl', '-fL', '--retry', '4', '--progress-bar', '-o', str(dove), url]).returncode: basta(f'non riesco a scaricare {url}. Controlla la connessione e riprova.')
    if controllo:
        h = hashlib.new(controllo[0], dove.read_bytes()).digest()
        if h != controllo[1]: dove.unlink(); basta(f'{dove.name} è arrivato rovinato. Riprova.')


def prova_java(casa):
    """La versione di Java in quella cartella, se ha anche il compilatore."""
    b = pathlib.Path(casa) / 'bin'; e = '.exe' if WIN else ''
    if not (b / f'javac{e}').exists(): return 0
    r = fai([str(b / f'java{e}'), '-version'], capture_output=True, text=True)
    m = re.search(r'version "(\d+)', r.stderr + r.stdout); return int(m[1]) if m else 0


def java():
    nostro = STRUMENTI / 'java'
    studio = [pathlib.Path(os.environ.get('ProgramFiles', 'C:/Program Files')) / 'Android/Android Studio/jbr'] if WIN else [pathlib.Path('/Applications/Android Studio.app/Contents/jbr/Contents/Home')] if MAC else []
    dentro = lambda: [p.parent.parent for p in nostro.glob('**/bin/javac*')] if nostro.exists() else []
    for c in [os.environ.get('JAVA_HOME'), *studio, *dentro()]:
        if c and 17 <= prova_java(c) <= 24: return pathlib.Path(c)
    shutil.rmtree(nostro, ignore_errors=True); nostro.mkdir(parents=True)
    f = STRUMENTI / ('java.zip' if WIN else 'java.tar.gz'); so = 'windows' if WIN else 'mac' if MAC else 'linux'
    scarica(f'https://api.adoptium.net/v3/binary/latest/21/ga/{so}/{"aarch64" if ARM else "x64"}/jdk/hotspot/normal/eclipse', f, nome='Java (circa 200 MB)')
    if WIN:
        with zipfile.ZipFile(f) as z: z.extractall(nostro)
    else: fai(['tar', 'xzf', str(f), '-C', str(nostro)], check=True)
    f.unlink()
    for c in dentro():
        if prova_java(c): return c
    basta('Java è stato scaricato ma non parte.')


def sdk(casa_java):
    solite = [os.environ.get('ANDROID_HOME'), os.environ.get('ANDROID_SDK_ROOT'), pathlib.Path(os.environ.get('LOCALAPPDATA', CASA)) / 'Android/Sdk' if WIN else CASA / 'Library/Android/sdk' if MAC else CASA / 'Android/Sdk', STRUMENTI / 'android']
    manca = lambda s: [p for p in PEZZI_SDK if not (s / p.replace(';', '/')).is_dir()]
    for c in solite:
        if c and not manca(pathlib.Path(c)): return pathlib.Path(c)
    s = next((pathlib.Path(c) for c in solite if c and (pathlib.Path(c) / 'platforms').is_dir()), STRUMENTI / 'android')
    attrezzi = STRUMENTI / 'attrezzi/cmdline-tools'; gestore = attrezzi / 'bin' / ('sdkmanager.bat' if WIN else 'sdkmanager')
    if not gestore.exists():
        nome, sha = SDK['win' if WIN else 'mac-arm' if MAC and ARM else 'mac-x64' if MAC else 'linux']; f = STRUMENTI / 'attrezzi.zip'
        scarica('https://dl.google.com/android/repository/' + nome, f, ('sha1', bytes.fromhex(sha)))
        shutil.rmtree(attrezzi, ignore_errors=True)
        if WIN:
            with zipfile.ZipFile(f) as z: z.extractall(attrezzi.parent)
        else: attrezzi.parent.mkdir(parents=True, exist_ok=True); fai(['unzip', '-q', '-o', str(f), '-d', str(attrezzi.parent)], check=True)
        f.unlink()
    di('   Gli strumenti Android sono di Google, che chiede di accettare le sue condizioni:\n   https://developer.android.com/studio/terms')
    if chiedi('   Se le accetti scrivi SI e premi Invio: ').lower() not in ('si', 'sì'): basta('senza accettare le condizioni di Google non posso scaricare gli strumenti Android.')
    s.mkdir(parents=True, exist_ok=True); amb = dict(os.environ, JAVA_HOME=str(casa_java)); base = [str(gestore), f'--sdk_root={s}']
    fai([*base, '--licenses'], input='y\n' * 30, text=True, env=amb, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    di('   scarico gli strumenti Android (circa 300 MB)')
    fai([*base, *manca(s)], input='y\n' * 30, text=True, env=amb, stdout=subprocess.DEVNULL)
    if manca(s): basta('gli strumenti Android non si sono scaricati: ' + ', '.join(manca(s)))
    return s


def esbuild():
    v, impronte = ESBUILD; chi = ('win32' if WIN else 'darwin' if MAC else 'linux') + ('-arm64' if ARM else '-x64')
    if chi not in impronte: basta(f'questo computer ({chi}) non è previsto.')
    exe = STRUMENTI / f'esbuild-{v}' / ('esbuild.exe' if WIN else 'esbuild')
    if not exe.exists():
        exe.parent.mkdir(parents=True, exist_ok=True); f = STRUMENTI / 'esbuild.tgz'
        scarica(f'https://registry.npmjs.org/@esbuild/{chi}/-/{chi}-{v}.tgz', f, ('sha512', base64.b64decode(impronte[chi])))
        with tarfile.open(f) as t: exe.write_bytes(t.extractfile('package/esbuild.exe' if WIN else 'package/bin/esbuild').read())
        exe.chmod(0o755); f.unlink()
    return exe


def python_con_crypto():
    """Un Python a parte, con la libreria che firma: non tocca quello del computer."""
    v = STRUMENTI / 'python'; exe = v / ('Scripts/python.exe' if WIN else 'bin/python')
    va = lambda: exe.exists() and fai([str(exe), '-c', 'import cryptography'], capture_output=True).returncode == 0
    if not va():
        shutil.rmtree(v, ignore_errors=True); fai([sys.executable, '-m', 'venv', str(v)], check=True)
        fai([str(exe), '-m', 'pip', 'install', '-q', '--disable-pip-version-check', 'cryptography'], check=True)
        if not va(): basta('non riesco a installare la libreria che firma (cryptography).')
    return exe


LEGGI_CHIAVE = '''import sys
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import pkcs12
k = pkcs12.load_pkcs12(open(sys.argv[1], 'rb').read(), sys.stdin.read().encode())
print(k.cert.certificate.fingerprint(hashes.SHA256()).hex(), (k.cert.friendly_name or b'').decode())'''


def leggi_chiavi(py, tmp):
    """{'app': (file, password, alias, vera), 'play': ...} con quello che c'è nella cartella delle chiavi."""
    trovate = {}
    f = CHIAVI / 'firma-app-privata.txt'
    if f.exists():
        t = f.read_text(encoding='utf-8-sig'); righe = [r.strip() for r in t.splitlines()]; lunghe = re.findall(r'[A-Za-z0-9+/=]{200,}', t)
        i = next((n for n, r in enumerate(righe) if 'FIRMA_PASSWORD' in r), None)
        if not lunghe or i is None: basta(f'{f} non è completo.')
        b = max(lunghe, key=len); dopo = (r.split(':', 1)[1].strip() if r.lower().startswith('secret') and ':' in r else r for r in righe[i + 1:])
        pw = next((r for r in dopo if r and r != b), ''); p = tmp / 'app.p12'; p.write_bytes(base64.b64decode(b)); trovate['app'] = (p, pw)
    f, g = CHIAVI / 'partiora-caricamento.p12', CHIAVI / 'password-chiave.txt'
    if f.exists() and g.exists():
        m = re.search(r'^Password:\s*(\S+)', g.read_text(encoding='utf-8-sig'), re.M)
        if not m: basta(f'in {g} manca la riga "Password:".')
        trovate['play'] = (f, m[1])
    for chi, (p, pw) in list(trovate.items()):
        r = fai([str(py), '-c', LEGGI_CHIAVE, str(p)], input=pw, capture_output=True, text=True)
        if r.returncode: basta(f'la chiave {"dell’app" if chi == "app" else "del Play"} non si apre con la sua password.')
        imp, _, alias = r.stdout.strip().partition(' '); trovate[chi] = (p, pw, alias, imp == IMPRONTE[chi])
    return trovate


def dati_sito(prova):
    """Nome, titolare ed email che vanno nei file del sito: nel codice ci sono solo i segnaposto."""
    f = CHIAVI / 'dati-sito.txt'; v = {}
    if f.exists(): v = dict(re.findall(r'^(AUTORE|TITOLARE|EMAIL)\s*=\s*(\S.*?)\s*$', f.read_text(encoding='utf-8-sig'), re.M))
    if len(v) < 3 and not prova:
        di('   Questi dati finiscono nella pagina web e nella privacy. Te li chiedo solo la prima volta.')
        for k, t in (('AUTORE', 'Nome di chi ha creato l’app'), ('TITOLARE', 'Nome del titolare della privacy'), ('EMAIL', 'Email per la privacy')): v[k] = v.get(k) or chiedi(f'   {t}: ') or basta('questo dato serve.')
        CHIAVI.mkdir(exist_ok=True); f.write_text(''.join(f'{k}={x}\n' for k, x in v.items()), encoding='utf-8')
    return v


def gradle(compito, amb, registro):
    cmd = ['cmd', '/c', str(QUI / 'gradlew.bat')] if WIN else ['sh', str(QUI / 'gradlew')]
    t = time.time(); di(f'   {compito}: la prima volta ci vogliono anche 10 o 15 minuti, poi pochi')
    with open(registro, 'w', encoding='utf-8') as f: r = fai([*cmd, '--console=plain', compito], cwd=QUI, env=amb, stdout=f, stderr=subprocess.STDOUT).returncode
    if r:
        righe = registro.read_text(encoding='utf-8', errors='replace').splitlines(); i = next((n for n, x in enumerate(righe) if x.startswith('e: ') or 'went wrong' in x), max(0, len(righe) - 15))
        di('\n'.join(righe[i:i + 15])); basta(f'la compilazione non è riuscita. Il testo completo è in {registro}')
    di(f'   fatto in {round((time.time() - t) / 60, 1)} minuti')


def firma_di(casa_java, s, apk):
    j = casa_java / 'bin' / ('java.exe' if WIN else 'java')
    r = fai([str(j), '-jar', str(s / 'build-tools/36.0.0/lib/apksigner.jar'), 'verify', '--print-certs', str(apk)], capture_output=True, text=True)
    m = re.search(r'certificate SHA-256 digest: (\w+)', r.stdout); return m[1] if m and r.returncode == 0 else ''


def main():
    a = argparse.ArgumentParser(description='Compila PartiOra: APK, AAB, pagina web e aggiornamento.zip'); a.add_argument('--numero', type=int); a.add_argument('--prova', action='store_true'); o = a.parse_args()
    nome = re.search(r'versionName = "([^"]+)"', (QUI / 'app/build.gradle.kts').read_text(encoding='utf-8'))[1]
    numero = o.numero or int((QUI / 'numero.txt').read_text().split()[0]); novita = (QUI / 'novita.txt').read_text(encoding='utf-8').strip(); inizio = time.time()
    di(f'PartiOra {nome}, numero {numero}')
    if not str(QUI).isascii(): basta(f'la cartella {QUI} ha lettere accentate nel percorso. Spostala in un posto semplice, per esempio {"C:/partiora" if WIN else "/Users/Shared/partiora"}.')
    if QUI == CHIAVI or QUI in CHIAVI.parents: basta('la cartella delle chiavi non deve stare dentro quella del codice: spostala fuori.')
    if shutil.disk_usage(CASA).free < 6e9: basta('servono almeno 6 GB liberi sul disco.')
    STRUMENTI.mkdir(parents=True, exist_ok=True)

    passo('1 di 5: strumenti'); j = java(); s = sdk(j); e = esbuild(); py = python_con_crypto(); di('   pronti')
    tmp = STRUMENTI / 'lavoro'; shutil.rmtree(tmp, ignore_errors=True); tmp.mkdir(mode=0o700)
    try:
        passo('2 di 5: chiavi'); k = {} if o.prova else leggi_chiavi(py, tmp)
        for chi, t in (('app', 'chiave dell’app (APK e aggiornamento.zip)'), ('play', 'chiave di Google Play (AAB)')): di(f'   {t}: ' + ('manca' if chi not in k else 'quella vera' if k[chi][3] else 'NON È QUELLA VERA'))
        vera = {c: c in k and k[c][3] for c in ('app', 'play')}
        if not o.prova and not all(vera.values()):
            di(f'   Le chiavi vanno nella cartella {CHIAVI}\n   Senza quelle vere l’app esce come PROVA: non si installa sopra quella che hai, e Google Play la rifiuta.')
            if chiedi('   Scrivi PROVA per continuare lo stesso, oppure Invio per fermarti: ').lower() != 'prova': basta(f'metti le chiavi in {CHIAVI} e riavvia.')
        sito = dati_sito(o.prova)
        fuori = QUI / 'consegna' / f'PartiOra-{nome}'; shutil.rmtree(fuori, ignore_errors=True); fuori.mkdir(parents=True); altri = fuori / 'altri-file-del-sito'; altri.mkdir()
        amb = {x: y for x, y in os.environ.items() if not x.startswith('FIRMA_')}; amb.update(JAVA_HOME=str(j), ANDROID_HOME=str(s), NUMERO=str(numero)); amb.pop('ANDROID_SDK_ROOT', None); (QUI / 'local.properties').unlink(missing_ok=True)
        con = lambda c: dict(amb, FIRMA_FILE=str(k[c][0]), FIRMA_PASSWORD=k[c][1], FIRMA_ALIAS=k[c][2]) if c in k else amb
        marca = lambda c: '' if vera[c] else 'PROVA-'

        passo('3 di 5: APK e aggiornamento.zip'); usc = QUI / 'app/build/outputs'; shutil.rmtree(usc, ignore_errors=True); gradle(':app:assembleSitoRelease', con('app'), STRUMENTI / 'registro-apk.txt'); pezzi = []
        for abi, fine in (('arm64-v8a', ''), ('armeabi-v7a', '-autoradio-32bit')):
            f = next((usc / 'apk/sito/release').glob(f'*{abi}*.apk')); d = firma_di(j, s, f)
            if not d or (vera['app'] and d != IMPRONTE['app']): basta(f'la firma di {f.name} non torna.')
            shutil.copy2(f, fuori / f'{marca("app")}PartiOra-{nome}{fine}.apk'); pezzi.append(f'{abi}={f}')
        if 'app' in k: fai([str(py), '-X', 'utf8', str(QUI / 'tools/aggiornamento.py'), str(fuori / f'{marca("app")}aggiornamento.zip'), str(numero), nome, str(k['app'][0]), k['app'][1], novita, *pezzi], check=True, stdout=subprocess.DEVNULL); di('   aggiornamento.zip fatto')
        else: di('   aggiornamento.zip non fatto: senza la chiave dell’app, l’app lo rifiuterebbe')

        passo('4 di 5: AAB per Google Play'); gradle(':app:bundlePlayRelease', con('play'), STRUMENTI / 'registro-aab.txt')
        f = next((usc / 'bundle/playRelease').glob('*.aab')); r = fai([str(j / 'bin' / ('keytool.exe' if WIN else 'keytool')), '-J-Duser.language=en', '-printcert', '-jarfile', str(f)], capture_output=True, text=True)
        m = re.search(r'SHA256: ([0-9A-F:]{95})', r.stdout); d = m[1].replace(':', '').lower() if m else ''
        if not d or (vera['play'] and d != IMPRONTE['play']): basta('la firma dell’AAB non torna.')
        shutil.copy2(f, fuori / f'{marca("play")}PartiOra-{nome}.aab')

        passo('5 di 5: pagina web'); fai([str(py), '-X', 'utf8', str(QUI / 'tools/file-unico.py'), str(e), str(fuori / 'partiora.html')], check=True, stdout=subprocess.DEVNULL)
        shutil.copy2(QUI / 'web/partiora-sw.js', altri)
        for f in (QUI / 'server/privacy.html', QUI / 'server/api.php'): (altri / f.name).write_bytes(f.read_bytes())
        for f in (fuori / 'partiora.html', altri / 'privacy.html', altri / 'api.php'):
            b = f.read_bytes()
            for c, x in sito.items(): b = b.replace(f'%{c}%'.encode(), (x.replace('\\', '').replace("'", '’') if f.suffix == '.php' else x).encode())
            f.write_bytes(b)
        di('   fatta' + ('' if sito else ', ma con i segnaposto al posto del nome: non caricarla sul sito'))
    finally: shutil.rmtree(tmp, ignore_errors=True)
    di(f'\nTUTTO FATTO in {round((time.time() - inizio) / 60, 1)} minuti. I file sono in:\n{fuori}\n')
    for f in sorted(fuori.rglob('*')):
        if f.is_file(): di(f'   {f.stat().st_size / 1e6:6.1f} MB  {f.relative_to(fuori).as_posix()}')
    if all(vera.values()): di('\nSul sito, in /app/nav/, carica prima partiora.html e poi aggiornamento.zip. Non toccare config.php e dati/.')


if __name__ == '__main__':
    if sys.version_info < (3, 9): sys.exit('Serve Python 3.9 o più nuovo.')
    if hasattr(sys.stdout, 'reconfigure'): sys.stdout.reconfigure(encoding='utf-8', errors='replace')
    try: main()
    except KeyboardInterrupt: sys.exit('\nFermato.')
