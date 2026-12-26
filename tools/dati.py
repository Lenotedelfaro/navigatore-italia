"""Prepara i dati che cambiano spesso: prezzi dei carburanti, farmacie, autovelox e aree di servizio.

Uso: python dati.py strada italia.osm.pbf uscita/    (settimanale, da OpenStreetMap)
     python dati.py giorno uscita/                   (ogni mattina: prezzi del Ministero e turni pubblicati come dati aperti)
"""
import csv, datetime as dt, gzip, io, json, math, os, re, sys, time, urllib.request, zipfile
from zoneinfo import ZoneInfo

ROMA = ZoneInfo('Europe/Rome'); ORA = int(time.time())
def prendi(u, prove=4, tempo=60):
    for i in range(prove):
        try:
            r = urllib.request.Request(u, headers={'User-Agent': 'NavigatoreItalia/1.0 (+https://www.lenotedelfaro.it/app/nav/)', 'Accept-Encoding': 'gzip'})
            with urllib.request.urlopen(r, timeout=tempo) as x:
                b = x.read(); return gzip.decompress(b) if b[:2] == b'\x1f\x8b' else b
        except Exception as e:
            print(f'  {u}: {type(e).__name__} {e}', flush=True)
            if i + 1 < prove: time.sleep(10 * (i + 1))
    return None
def scrivi(d, nome, x):
    os.makedirs(d, exist_ok=True); p = os.path.join(d, nome); t = json.dumps(x, ensure_ascii=False, separators=(',', ':'))
    with open(p, 'w', encoding='utf-8') as f: f.write(t)
    print(f'{nome}: {len(t) / 1e3:.0f} KB, compresso {len(gzip.compress(t.encode())) / 1e3:.0f} KB', flush=True)
def italia(la, lo): return 35.4 < la < 47.2 and 6.5 < lo < 18.7
def pulito(s): return re.sub(r'\s+', ' ', s or '').strip()
def titolo(s): # "Q8 VIA ROMA" resta leggibile: solo le parole lunghe tutte maiuscole diventano normali
    return ' '.join(w if len(w) <= 3 and w.isupper() or not w.isupper() else w.capitalize() for w in pulito(s).split())

# --- da OpenStreetMap ---
def strada(pbf, d):
    import osmium
    velox, aree, farma = [], [], []
    class L(osmium.SimpleHandler):
        def tutto(self, t, la, lo):
            if not italia(la, lo): return
            la, lo = round(la, 5), round(lo, 5)
            if t.get('highway') == 'speed_camera':
                m = re.match(r'\d+', t.get('maxspeed', '')); velox.append([la, lo, int(m[0]) if m else 0])
            elif t.get('highway') == 'services': aree.append([la, lo, pulito(t.get('name:it') or t.get('name') or 'Area di servizio')])
            elif t.get('amenity') == 'pharmacy':
                farma.append([la, lo, pulito(t.get('name:it') or t.get('name') or 'Farmacia')[:60], pulito(t.get('opening_hours', ''))[:180], re.sub(r'[^\d+;/ ]', '', t.get('phone') or t.get('contact:phone') or '').split(';')[0].strip()[:20], pulito(' '.join(filter(None, [t.get('addr:street'), t.get('addr:housenumber')])))[:60]])
        def node(self, n):
            if len(n.tags): self.tutto(n.tags, n.location.lat, n.location.lon)
        def area(self, a):
            if len(a.tags) and (a.tags.get('highway') == 'services' or a.tags.get('amenity') == 'pharmacy'):
                p = [(n.lat, n.lon) for r in a.outer_rings() for n in r]
                self.tutto(a.tags, (min(x[0] for x in p) + max(x[0] for x in p)) / 2, (min(x[1] for x in p) + max(x[1] for x in p)) / 2)
    L().apply_file(pbf, locations=True)
    # la stessa area o farmacia può essere disegnata sia come punto sia come poligono
    def unici(l, m):
        g, o = {}, []
        for x in sorted(l, key=lambda v: -len(str(v))):
            k = (round(x[0] / m), round(x[1] / m)); vicini = [y for i in (-1, 0, 1) for j in (-1, 0, 1) for y in g.get((k[0] + i, k[1] + j), [])]
            if any(abs(y[0] - x[0]) < m and abs(y[1] - x[1]) < m and y[2] == x[2] for y in vicini): continue
            g.setdefault(k, []).append(x); o.append(x)
        return sorted(o)
    velox, aree, farma = unici(velox, .0002), unici(aree, .002), unici(farma, .0006)
    print(len(velox), 'autovelox,', len(aree), 'aree di servizio,', len(farma), 'farmacie,', sum(1 for f in farma if f[3]), 'con orari')
    assert len(velox) > 500 and len(aree) > 200 and len(farma) > 8000, 'dati incompleti'
    scrivi(d, 'strada.json', {'quando': ORA, 'velox': velox, 'aree': aree}); scrivi(d, 'farmacie.json', {'quando': ORA, 'farmacie': farma})

# --- prezzi dichiarati al Ministero ---
def righe(b):
    t = b.decode('utf-8', 'replace').lstrip('\ufeff').splitlines(); quando = re.search(r'\d{4}-\d\d-\d\d', t[0]); sep = '|' if '|' in t[1] else ';'
    return (quando[0] if quando else ''), csv.reader(t[2:], delimiter=sep, quoting=csv.QUOTE_NONE)
SPECIALE = re.compile(r'v-?power|excell|100|blue ?s|hi-?q|supreme|perform|special|premium|plus|artico|alpin|speciale|\bg\+|evo|diesel ?max|e-?diesel|hvo|\+|ultra|extra|s ?p\b|energy|techno|magic', re.I)
def quale(n): # solo i carburanti normali: quelli speciali costano di più e confonderebbero
    n = n.strip().lower()
    if n == 'benzina': return 0
    if n == 'gasolio': return 1
    if n == 'gpl': return 2
    if n == 'metano': return 3
    return -1
def province():
    """Dice se un punto cade nella provincia dichiarata, con la griglia dei comuni usata dall'app."""
    import struct
    c = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/assets/comuni'); g = open(c + '/griglia.bin', 'rb').read(); nomi = json.load(open(c + '/nomi.json')); r, col = struct.unpack('<ii', g[:8]); p = 8; righe = []
    def v():
        nonlocal p; x = s = 0
        while True:
            y = g[p]; p += 1; x |= (y & 127) << s; s += 7
            if y < 128: return x
    for _ in range(r):
        k = 0; riga = []
        while k < col: i = v(); k += v(); riga.append((k, i))
        righe.append(riga)
    sigle = {'PU': 'PS', 'FC': 'FO', 'SU': 'CA', 'VS': 'CA', 'CI': 'CA', 'OT': 'SS', 'OG': 'NU'}; norm = lambda s: sigle.get(s, s)
    def in_(la, lo):
        a, b = int((la - 35.4) / .005), int((lo - 6.6) / .006)
        if not 0 <= a < r or b < 0: return ''
        for k, i in righe[a]:
            if b < k: return norm(nomi[i - 1][1]) if i else ''
        return ''
    def ok(la, lo, s):
        t = {in_(la + a * .012, lo + b * .015) for a in (-1, 0, 1) for b in (-1, 0, 1)} - {''}
        return not s or not t or norm(s) in t
    return ok
def prezzi(d):
    a, p = (prendi('https://www.mimit.gov.it/images/exportCSV/' + n, tempo=100) for n in ('anagrafica_impianti_attivi.csv', 'prezzo_alle_8.csv'))
    if not a or not p: print('::warning::Prezzi del Ministero non raggiungibili: restano quelli di ieri'); return
    _, r = righe(a); imp = {}
    for x in r:
        try:
            la, lo = float(x[-2]), float(x[-1])
            if italia(la, lo): imp[x[0]] = [round(la, 5), round(lo, 5), titolo(x[2]) or 'Distributore', 1 if 'autostrad' in x[3].lower() else 0, pulito(x[-5]).lower(), x[-3].strip().upper()]
        except (ValueError, IndexError): pass
    # le posizioni le scrivono i gestori: si scartano quelle fuori provincia e i punti generici in cui finiscono indirizzi diversi
    prov = province(); tutti = len(imp); imp = {i: v for i, v in imp.items() if prov(v[0], v[1], v[5])}; fuori = tutti - len(imp); posti = {}
    for i, v in imp.items(): posti.setdefault((v[0], v[1]), []).append(i)
    ambigui = {i for l in posti.values() if len({imp[i][4] for i in l}) > 1 and not all(imp[i][3] for i in l) for i in l}; imp = {i: v for i, v in imp.items() if i not in ambigui}
    print(tutti, 'impianti:', fuori, 'fuori provincia,', len(ambigui), 'con un punto generico, tolti')
    quando, r = righe(p); val, oggi = {}, dt.datetime.now(ROMA).date()
    for x in r:
        try:
            k = quale(x[1]); v = float(x[2]); g = dt.datetime.strptime(x[4].strip()[:10], '%d/%m/%Y').date(); eta = (oggi - g).days
        except (ValueError, IndexError): continue
        # chi non comunica da settimane probabilmente ha cambiato prezzo: meglio non mostrarlo
        if k < 0 or not .3 < v < 4 or eta > 21 or x[0] not in imp: continue
        q = val.setdefault(x[0], {}); c = q.get(k); servito = x[3].strip() != '1'
        if c is None or v < c[0]: q[k] = (v, servito, g)
    marche, o = [], []
    for i, q in val.items():
        la, lo, m, auto = imp[i][:4]
        if m not in marche: marche.append(m)
        # prezzo in millesimi; negativo se vale solo con il servizio
        o.append([la, lo, marche.index(m), *[(-1 if q[k][1] and k < 2 else 1) * round(q[k][0] * 1000) if k in q else 0 for k in range(4)], (max(v[2] for v in q.values()) - dt.date(2026, 1, 1)).days, auto])
    assert len(o) > 10000, f'solo {len(o)} distributori: formato cambiato?'
    o.sort(key=lambda x: (x[0], x[1], -x[7])); o = [x for n, x in enumerate(o) if not n or x[:2] != o[n - 1][:2]] # stesso distributore iscritto due volte: vale il più recente
    print(len(imp), 'impianti,', len(o), 'con prezzi recenti,', sum(x[8] for x in o), 'in autostrada, dati del', quando)
    scrivi(d, 'prezzi.json', {'quando': ORA, 'giorno': quando, 'marche': marche, 'benzinai': o})

# --- turni delle farmacie pubblicati come dati aperti: per ora solo Firenze li dà ogni giorno e con la posizione ---
def turni(d):
    o, fonti = [], []; oggi = dt.datetime.now(ROMA).replace(hour=0, minute=0, second=0, microsecond=0)
    b = prendi('https://data.comune.fi.it/datastore/download.php?id=6414&type=1', 3, 40)
    try:
        z = zipfile.ZipFile(io.BytesIO(b)); j = json.loads(z.read(next(n for n in z.namelist() if n.lower().endswith('turno_farmacie.json'))))
        for f in j['features']:
            q = f['properties']; g = dt.datetime.strptime(q['DATA_VALIDITA'], '%d-%m-%Y').replace(tzinfo=ROMA); lo, la = f['geometry']['coordinates'][:2]
            for a, b2 in re.findall(r'(\d{1,2}[.:]\d\d)\s*/\s*(\d{1,2}[.:]\d\d)', q['ORARIO_TURNO'] or ''):
                m = lambda t: int(re.split('[.:]', t)[0]) * 60 + int(re.split('[.:]', t)[1])
                da, al = m(a), m(b2); al += 1440 if al <= da else 0
                o.append([round(la, 5), round(lo, 5), titolo(q['DENOMINAZIONE']), '', pulito(f"{q['VIA'] or ''} {q['NCIVICO'] or ''}"), int((g + dt.timedelta(minutes=da)).timestamp()), int((g + dt.timedelta(minutes=al)).timestamp())])
        if o: fonti.append('Comune di Firenze, CC BY 4.0')
        print('  turni di Firenze:', len(o), o[:2])
    except Exception as e: print('  Firenze:', type(e).__name__, e)
    scrivi(d, 'turni.json', {'quando': ORA, 'fonti': fonti, 'turni': o})

if sys.argv[1] == 'strada': strada(sys.argv[2], sys.argv[3])
else: prezzi(sys.argv[2]); turni(sys.argv[2])
