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

# --- dove auto e moto non passano: scalinate, vie pedonali, strade chiuse ai motori, vicoli troppo stretti ---
APERTE = {'motorway', 'motorway_link', 'trunk', 'trunk_link', 'primary', 'primary_link', 'secondary', 'secondary_link', 'tertiary', 'tertiary_link', 'unclassified', 'residential', 'living_street', 'service'}
def genere(t):
    """1 scalinata, 2 via pedonale o sentiero con un nome, 3 strada chiusa ai motori, 4 troppo stretta per un'auto; 0 si passa; -1 non interessa."""
    h = t.get('highway', ''); apre = {'yes', 'permissive', 'designated', 'destination', 'delivery', 'customers', 'private'}
    if h == 'steps': return 1
    m = t.get('motorcar') or t.get('motor_vehicle') or t.get('vehicle')
    if h in ('pedestrian', 'footway', 'path', 'cycleway', 'bridleway'): return -1 if m in apre or t.get('area') == 'yes' or not t.get('name') else 2
    if h not in APERTE: return -1
    if m == 'no': return 3
    for k in ('maxwidth', 'maxwidth:physical', 'width'):
        x = re.match(r'\d+([.,]\d+)?', t.get(k, '')); v = float(x[0].replace(',', '.')) if x else 9
        if .5 < v < (1.7 if k == 'width' else 1.9) and "'" not in t.get(k, ''): return 4
    return 0
CHIUSE = [(1, (41.19470, 15.03214), (41.19442, 15.03242), (41.19416, 15.03267))] # Via Costa dell'Angelo a Montecalvo Irpino: gradoni dal corso a Piazza Porta della Terra
def vietate(pbf, d):
    import osmium, struct
    chiuse = []; kx = math.cos(math.radians(42)); P = 2500 # celle di circa 45 metri
    class A(osmium.SimpleHandler):
        def way(self, w):
            g = genere(w.tags)
            if g < 1 or len(w.nodes) < 2: return
            try: p = [(n.lat, n.lon) for n in w.nodes]
            except osmium.InvalidLocationError: return
            if not italia(*p[0]) or w.nodes[0].ref == w.nodes[-1].ref: return
            c = [0.]
            for a, b in zip(p, p[1:]): c.append(c[-1] + math.hypot((b[0] - a[0]) * 111320, (b[1] - a[1]) * 111320 * math.cos(math.radians(a[0]))))
            L = c[-1]
            if L < (5 if g == 1 else 15) or L > 4000: return
            i = next(i for i, x in enumerate(c) if x >= L / 2); k = (L / 2 - c[i - 1]) / max(.01, c[i] - c[i - 1]); a, b = p[i - 1], p[i]
            chiuse.append((g, p[0], (a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k), p[-1], L))
    A().apply_file(pbf, locations=True); print(len(chiuse), 'tratti chiusi:', {g: sum(1 for x in chiuse if x[0] == g) for g in (1, 2, 3, 4)}, flush=True)
    # accanto a una strada aperta parallela non servono: il navigatore passa sulla strada e sembrerebbe un errore
    celle = {}
    for n, (g, a, m, b, L) in enumerate(chiuse): celle.setdefault((int(m[0] * P), int(m[1] * P)), []).append(n)
    via = set(); s = set()
    for (x, y) in celle: s.update((x + i, y + j) for i in (-1, 0, 1) for j in (-1, 0, 1))
    class B(osmium.SimpleHandler):
        def way(self, w):
            if genere(w.tags) != 0: return
            try: p = [(n.lat, n.lon) for n in w.nodes]
            except osmium.InvalidLocationError: return
            for a, b in zip(p, p[1:]):
                L = math.hypot(b[0] - a[0], (b[1] - a[1]) * kx) * 111320; n = max(1, int(L / 30))
                visti = set()
                for i in range(n + 1):
                    q = (int((a[0] + (b[0] - a[0]) * i / n) * P), int((a[1] + (b[1] - a[1]) * i / n) * P))
                    if q in s: visti.update((q[0] + i2, q[1] + j2) for i2 in (-1, 0, 1) for j2 in (-1, 0, 1))
                for q in visti:
                    for c in celle.get(q, ()):
                        if c in via: continue
                        _, u, m, v, _ = chiuse[c]; ay, ax = (a[0] - m[0]) * 111320, (a[1] - m[1]) * 111320 * kx; by, bx = (b[0] - m[0]) * 111320, (b[1] - m[1]) * 111320 * kx
                        dy, dx = by - ay, bx - ax; l2 = dx * dx + dy * dy
                        if l2 < 1: continue
                        t = max(0, min(1, -(ax * dx + ay * dy) / l2)); dist = math.hypot(ax + t * dx, ay + t * dy)
                        if dist > 11: continue
                        vy, vx = v[0] - u[0], (v[1] - u[1]) * kx; cos = abs(vx * dx + vy * dy) / max(1e-12, math.hypot(vx, vy) * math.sqrt(l2))
                        if cos > .8: via.add(c)
    B().apply_file(pbf, locations=True); r = [x for n, x in enumerate(chiuse) if n not in via]; r.sort(key=lambda x: (int(x[2][0] * 50), x[2][1]))
    print(len(via), 'accanto a strade aperte, tolti; restano', len(r), {g: sum(1 for x in r if x[0] == g) for g in (1, 2, 3, 4)}, flush=True); assert len(r) > 40000, 'dati incompleti'
    # scalinate e strade chiuse che OpenStreetMap segna ancora come normali: si sommano finché la mappa non viene corretta
    for g, a, m, b in CHIUSE:
        if any(abs(x[2][0] - m[0]) < 2e-4 and abs(x[2][1] - m[1]) < 2e-4 for x in r): continue
        r.append((g | 16, a, m, b, sum(math.hypot((v[0] - u[0]) * 111320, (v[1] - u[1]) * 111320 * math.cos(math.radians(u[0]))) for u, v in ((a, m), (m, b)))))
    # per ogni tratto: punto di mezzo, poi inizio e fine come differenze, lunghezza e tipo; coordinate in centomillesimi di grado
    o = bytearray(b'VIE1' + struct.pack('>ii', len(r), ORA)); E = lambda v: max(-32768, min(32767, round(v * 1e5)))
    for g, a, m, b, L in r: o += struct.pack('>iihhhhHB', round(m[0] * 1e5), round(m[1] * 1e5), E(a[0] - m[0]), E(a[1] - m[1]), E(b[0] - m[0]), E(b[1] - m[1]), round(L), g)
    os.makedirs(d, exist_ok=True); open(os.path.join(d, 'vietate.bin'), 'wb').write(o); print(f'vietate.bin: {len(o) / 1e6:.2f} MB, compresso {len(gzip.compress(bytes(o))) / 1e6:.2f} MB', flush=True)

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
elif sys.argv[1] == 'vietate': vietate(sys.argv[2], sys.argv[3])
else: prezzi(sys.argv[2]); turni(sys.argv[2])
