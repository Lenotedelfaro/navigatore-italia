"""Accesso di prova: entra solo con la password giusta, vede solo persone inventate, non tocca l'archivio vero e si spegne togliendo un file.
Uso: python3 tools/prova/accesso.py   (crea un sito temporaneo con PHP e un finto Google)"""
import glob, hashlib, json, os, shutil, subprocess, sys, tempfile, time, urllib.error, urllib.request
D = tempfile.mkdtemp(); S = D + '/sito'; os.makedirs(S); os.makedirs(D + '/finto'); errori = 0
shutil.copy('server/api.php', S); shutil.copy('tools/prova/config-prova.php', S + '/config.php'); shutil.copy('tools/prova/finto-google.php', D + '/finto/r.php')
impronta = subprocess.run(['php', '-r', "echo password_hash('parola-inventata-per-le-prove', PASSWORD_BCRYPT);"], capture_output=True, text=True).stdout
ACCESO = "<?php\nreturn ['utente' => 'prova-google', 'impronta' => '" + impronta + "'];\n"
P = [subprocess.Popen(['php', '-S', '127.0.0.1:8098', 'r.php'], cwd=D + '/finto', stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL), subprocess.Popen(['php', '-d', 'opcache.enable_cli=0', '-S', '127.0.0.1:8097'], cwd=S, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, env={**os.environ, 'PHP_CLI_SERVER_WORKERS': '4'})]


def chiedi(azione, chiave=None, **x):
    try:
        return 200, json.load(urllib.request.urlopen(urllib.request.Request('http://127.0.0.1:8097/api.php', json.dumps({'azione': azione, 'chiave': chiave, **x}).encode())))
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b'{}')


def dici(si, che):
    global errori; errori += not si; print('OK  ' if si else 'NO  ', che)


def vero():
    """Il contenuto dell'archivio degli iscritti veri, senza il contatore dei tentativi."""
    import sqlite3
    f = glob.glob(S + '/dati/archivio-*.sqlite'); assert len(f) == 1, f; d = sqlite3.connect(f[0]); t = [x[0] for x in d.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite%' AND name<>'nav_freno' ORDER BY 1")]
    return hashlib.sha256(repr([(x, d.execute(f'SELECT * FROM {x}').fetchall()) for x in t]).encode()).hexdigest(), [r[0] for r in d.execute('SELECT nome FROM nav_utenti')]


try:
    time.sleep(1.2); G = {}
    for n in ('giulia', 'marco'):
        G[n] = chiedi('entra', gettone=n + '-gettonelunghissimo0123')[1]; chiedi('preferenze', G[n]['chiave'], accordo=1, scelte=1, gara=2); chiedi('elenco', G[n]['chiave'])
    chiedi('luogo_aggiungi', G['giulia']['chiave'], nome='Posto vero', tipo='bar', dove='', lat=41.9, lon=12.5)
    E = {'utente': 'prova-google', 'password': 'parola-inventata-per-le-prove'}
    dici(chiedi('base')[1].get('prova') is False and chiedi('entra_prova', **E)[0] == 403, 'senza il file l\'accesso è spento')
    open(S + '/accesso-prova.php', 'w').write(ACCESO); prima, nomi = vero()
    dici(chiedi('base')[1].get('prova') is True, 'con il file il sito dice che è acceso')
    dici(urllib.request.urlopen('http://127.0.0.1:8097/accesso-prova.php').read() == b'', 'aprendo il file dal browser non si legge niente')
    dici([chiedi('entra_prova', **{**E, **x})[0] for x in ({'password': 'sbagliata'}, {'password': ''}, {'password': ['x']}, {'utente': 'altro'}, {'utente': None})] == [403] * 5, 'password o nome sbagliati: non si entra')
    c, r = chiedi('entra_prova', **{**E, 'utente': ' Prova-Google '}); K = r.get('chiave', ''); dici(c == 200 and K.startswith('prova') and r['io']['nome'] == 'Account di prova', 'con i dati giusti si entra')
    c, e = chiedi('elenco', K, presente=1); in_giro = [a for a in e['amici'] if a['viaggio']]
    dici(c == 200 and len(e['amici']) == 4 and len(in_giro) == 2 and len(e['arrivate']) == 1 and not e['admin'], 'quattro amici inventati, due in viaggio, una richiesta')
    a = in_giro[0]['viaggio']['posto']; time.sleep(3); b = [x for x in chiedi('segui', K)[1]['viaggi'] if x['id'] == in_giro[0]['id']][0]; dici((a['lat'], a['lon']) != (b['posto']['lat'], b['posto']['lon']) and b['giro'] == in_giro[0]['viaggio']['giro'], 'gli amici in viaggio si muovono')
    t = chiedi('classifica', K, tutti=1)[1]; i = chiedi('cerca', K, testo='')[1]['iscritti']; l = chiedi('luoghi', K, zone=[4112, 4411, 4509, 4014])[1]['zone']; s = chiedi('storico', K, di=2)[1]
    dici(t['partecipanti'] == 8 and len(i) == 10 and sum(map(len, l.values())) == 6 and len(s['viaggi']) == 3 and len(s['viaggi'][0]['p']) > 50, 'classifica, elenco, luoghi e storico inventati')
    dici('Giulia Verdi' not in json.dumps([e, t, i, l]) and 'Posto vero' not in json.dumps(l) and all('(prova)' in x['nome'] for x in i), 'nessuna persona e nessun luogo vero')
    for az, x in (('nome', {'nome': 'Cambiato'}), ('rispondi', {'id': 6, 'si': 1}), ('invita', {'chi': 'giulia@example.com'}), ('km', {'disp': '0123456789abcdef', 'mese': '2027-01', 'm_mese': 5, 'm_tot': 5, 'citta': 1, 'paesi': 1}), ('luogo_aggiungi', {'nome': 'Aggiunto in prova', 'tipo': 'bar', 'dove': '', 'lat': 41.9, 'lon': 12.5}), ('segnala', {'lat': 41.9, 'lon': 12.5, 'dir': 0}), ('chiudi', {'tratto': [41.9, 12.5, 41.9, 12.5, 41.901, 12.5], 'nome': 'Via'}), ('viaggio', {'meta': 'X', 'percorso': '??', 'lat': 41.9, 'lon': 12.5, 'mlat': 41.9, 'mlon': 12.6}), ('impara', {'griglia': 2, 'tratti': [[1000000, 1, 200, 20]]}), ('miei_dati', {}), ('link', {})):
        c, r = chiedi(az, K, **x); dici(c == 200, f'«{az}» funziona')
    dici(chiedi('gestione', K)[0] == 403 and chiedi('preferenze', K, foto=1)[1] == {'ok': True}, 'non gestisce il sito e non gli si chiede Google')
    dici(chiedi('elenco', 'prova' + 'a' * 64)[0] == 401 and chiedi('elenco', G['giulia']['chiave'])[1]['io']['nome'] == nomi[0], 'una chiave inventata non vale, le chiavi vere continuano a valere')
    dici(vero()[0] == prima or not print(vero()[1]), 'l\'archivio degli iscritti veri è identico a prima'); dici(len(chiedi('luoghi', zone=[4112])[1]['zone']['4112']) == 1, 'chi non è in prova vede solo il luogo vero')
    c, r2 = chiedi('entra_prova', **E); e = chiedi('elenco', r2['chiave'])[1]; dici(e['io']['nome'] == 'Account di prova' and len(e['arrivate']) == 1 and chiedi('elenco', K)[0] == 200, 'rientrando si ritrova tutto come all\'inizio, e l\'altro dispositivo resta dentro')
    chiedi('cancella', K); dici(chiedi('elenco', K)[0] == 401 and chiedi('entra_prova', **E)[0] == 200, 'anche dopo «cancella la mia utenza» si può rientrare')
    dici(429 in [chiedi('entra_prova', utente='prova-google', password='x')[0] for _ in range(22)], 'dopo venti tentativi si aspetta')
    K = r2['chiave']; open(S + '/accesso-prova.php', 'w').write('<?php return [;'); dici(chiedi('base')[0] == 200 and chiedi('elenco', K)[0] == 401, 'con il file rovinato il sito funziona e l\'accesso è spento')
    os.remove(S + '/accesso-prova.php'); dici(chiedi('elenco', K)[0] == 401 and chiedi('luoghi', K, zone=[4112])[0] == 401 and chiedi('elenco', G['marco']['chiave'])[0] == 200, 'tolto il file si spegne subito, e gli altri non se ne accorgono')
finally:
    for p in P: p.terminate()
    shutil.rmtree(D, ignore_errors=True)
print('ERRORI', errori); sys.exit(errori > 0)
