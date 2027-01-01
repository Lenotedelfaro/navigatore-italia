"""Dopo il caricamento: i file sul sito sono quelli consegnati? E api.php inoltra davvero a TomTom senza mostrare la chiave?
Uso: sito-vero.py versione file=sha256 [file=sha256 ...]     Non scrive mai le risposte per intero."""
import hashlib, json, socket, sys, time, urllib.error, urllib.parse, urllib.request
from concurrent.futures import ThreadPoolExecutor
CASA = 'https://www.lenotedelfaro.it/app/nav/'; rotte = 0
def chiedi(u, d=None, h={}):
    r = urllib.request.Request(CASA + u, json.dumps(d).encode() if d is not None else None, {'User-Agent': 'NavigatoreItalia/1.0', 'Cache-Control': 'no-cache', **({'Content-Type': 'application/json'} if d is not None else {}), **h})
    try: x = urllib.request.urlopen(r, timeout=20); return x.status, x.headers.get('Content-Type', ''), x.read()
    except urllib.error.HTTPError as e: return e.code, e.headers.get('Content-Type', ''), e.read()
    except Exception as e: return 0, type(e).__name__, b''
def vero(n, si, *a):
    global rotte; rotte += not si; print('OK  ' if si else 'NO  ', n, *a, flush=True)
def j(b):
    try: return json.loads(b)
    except Exception: return {}
# prima si guarda se il sito risponde: senza risposta è inutile aspettare tutte le altre
t0 = time.time(); c, t, b = chiedi('privacy.html')
if not c:
    try: a = socket.getaddrinfo('www.lenotedelfaro.it', 443)[0][4][0]
    except Exception as e: a = type(e).__name__
    print(f'il sito non risponde da qui: {t} dopo {time.time() - t0:.0f} secondi, indirizzo {a}'); sys.exit(2)
print(f'il sito risponde in {time.time() - t0:.1f} secondi')
attesi = [x.split('=') for x in sys.argv[2:]]
with ThreadPoolExecutor(3) as gruppo: presi = list(gruppo.map(lambda x: chiedi(x[0]), attesi))
for (f, s), (c, t, b) in zip(attesi, presi): vero(f, hashlib.sha256(b).hexdigest() == s, c, len(b), 'byte')
c, t, b = chiedi('api.php', {'azione': 'base', 'tt': 1}); d = j(b); vero('la pagina nuova non riceve la chiave', c == 200 and d.get('traffico') is True and 'tomtom' not in d, c, sorted(d)); vero('versione vista dal sito', str(d.get('pagina')) == sys.argv[1], d.get('pagina'))
c, t, b = chiedi('api.php', {'azione': 'base'}); k = j(b).get('tomtom') or ''; vero("l'app 2.3 riceve ancora il traffico", c == 200 and len(k) > 10, c)
vero("l'account di prova è acceso", j(b).get('prova') is True)
pulita = lambda b: not k or k.encode() not in b
c, t, b = chiedi('api.php?tt=/traffic/map/4/tile/flow/relative0/14/8838/6157.png'); vero('riquadro del traffico', c == 200 and b[:4] == b'\x89PNG' and pulita(b), c, t, len(b), '' if c == 200 else b[:160])
tt = lambda via, u: chiedi('api.php', {'azione': 'tt', 'via': via, 'u': u})
c, t, b = tt('/routing/1/calculateRoute/40.85180,14.26810:41.07480,14.33240/json', 'traffic=true&travelMode=car&routeType=fastest'); r = j(b).get('routes') or []; vero('percorso con traffico Napoli-Caserta', c == 200 and bool(r) and pulita(b), c, r[0]['summary']['lengthInMeters'] if r else b[:160])
c, t, b = tt('/search/2/search/' + urllib.parse.quote('via toledo napoli') + '.json', 'countrySet=IT&limit=3&language=it-IT'); r = j(b).get('results') or []; vero('ricerca', c == 200 and bool(r) and pulita(b), c, len(r) if r else b[:160])
c, t, b = tt('/traffic/services/4/flowSegmentData/relative0/12/json', 'point=40.85180,14.26810&unit=KMPH'); vero('velocità del traffico in un punto', c == 200 and 'flowSegmentData' in j(b) and pulita(b), c)
c, t, b = chiedi('api.php?tt=/copyrights/1/x.json'); vero('ogni altra richiesta è rifiutata', c == 404, c)
c, t, b = chiedi('api.php?tt=/traffic/map/4/tile/flow/relative0/14/8838/6157.png', h={'Sec-Fetch-Site': 'cross-site'}); vero('gli altri siti sono rifiutati', c == 403, c)
c, t, b = chiedi('config.php'); vero('config.php non mostra niente', len(b.strip()) == 0 or c in (403, 404), c, len(b))
c, t, b = chiedi('dati/'); vero('dati/ è chiusa', c in (403, 404), c)
print('tutto a posto' if not rotte else f'{rotte} controlli da guardare'); sys.exit(bool(rotte))
