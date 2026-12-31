"""Punti di interesse italiani da OpenStreetMap, divisi in quadrati di un quarto di grado da mostrare sulla mappa.

Uso: python punti.py filtrato.osm.pbf cartella [marchi.json.gz]   (serve osmium; il file è già ridotto con osmium tags-filter, vedi punti.yml)
Fonte: © OpenStreetMap contributors, ODbL. Poste, Intesa Sanpaolo, InPost e corrieri arrivano da marchi.py.
Scrive indice.json e, per ogni quadrato, <riga>_<colonna>.gz. La prima riga dice versione, angolo del quadrato e data, la seconda i comuni.
Poi una riga per punto: genere, nord e est in centomillesimi di grado dall'angolo, nome, via, comune, telefono, orari, altro.
I semafori stanno in una riga sola: di loro si conosce solo il posto, mai il colore.
"""
import collections, gzip, json, math, pathlib, re, struct, sys, time
QUI = pathlib.Path(__file__).parent; PASSO = 4
GENERI = ('ps', 'ospedali', 'ricarica', 'parcheggi', 'ristoranti', 'bar', 'supermercati', 'bancomat', 'poste', 'chiese', 'intesa', 'inpost', 'ups', 'gls', 'brt', 'stazioni')
g = (QUI.parent / 'app/src/main/assets/comuni/griglia.bin').read_bytes(); NOMI = json.loads((QUI.parent / 'app/src/main/assets/comuni/nomi.json').read_text())
R, C = struct.unpack('<ii', g[:8]); S, W, DY, DX = 35.4, 6.6, .005, .006
griglia = []; i = 8
def vi():
    global i; s = v = 0
    while True:
        b = g[i]; i += 1; v |= (b & 127) << s; s += 7
        if b < 128: return v
for r in range(R):
    riga = []
    while len(riga) < C: k = vi(); riga += [k] * vi()
    griglia.append(riga)
def comune(la, lo):
    """Numero del comune dalla griglia dell'app, 0 fuori dall'Italia. Sulla costa e nei porti la griglia può mancare di poco."""
    r, q = int((la - S) / DY), int((lo - W) / DX)
    if not (0 <= r < R and 0 <= q < C): return 0
    if griglia[r][q]: return griglia[r][q]
    for d in (1, 2):
        for a in range(-d, d + 1):
            for b in range(-d, d + 1):
                if 0 <= r + a < R and 0 <= q + b < C and griglia[r + a][q + b]: return griglia[r + a][q + b]
    return 0
def metri(a, b): return math.hypot((a[0] - b[0]) * 111320, (a[1] - b[1]) * 111320 * math.cos(math.radians(a[0])))
def pulito(t, n): return re.sub(r'\s+', ' ', re.sub(r'[\x00-\x1f|]', ' ', t or '')).strip()[:n]
def telefono(t):
    x = re.sub(r'[^\d+;/ ]', '', t.get('phone') or t.get('contact:phone') or t.get('phone:mobile') or t.get('contact:mobile') or '').split(';')[0].split('/')[0].replace(' ', '')
    return x if 5 < len(x) < 16 or x in ('112', '118') else ''
def quale(t, *k):
    for c in k:
        if t.get(c): return t.get(c)
    return ''
PRESE = {'type2': 'Tipo 2', 'type2_cable': 'Tipo 2', 'type2_combo': 'CCS', 'chademo': 'CHAdeMO', 'tesla_supercharger': 'Tesla', 'tesla_supercharger_ccs': 'CCS', 'tesla_destination': 'Tesla', 'type3a': 'Tipo 3A', 'type3c': 'Tipo 3C', 'schuko': 'Schuko', 'typel': 'presa di casa', 'type_l': 'presa di casa'}
def prese(t):
    o = {}
    for k, n in PRESE.items():
        if t.get('socket:' + k, 'no') in ('no', '0'): continue
        m = re.match(r'\s*(\d+(?:[.,]\d+)?)\s*(k?)', t.get(f'socket:{k}:output', ''), re.I); w = float(m[1].replace(',', '.')) if m else 0
        if m and not m[2] and w > 400: w /= 1000  # scritti in watt
        o[n] = max(o.get(n, 0), w if 1 < w <= 400 else 0)
    return ', '.join(n + (f' fino a {w:g} kW' if w else '') for n, w in sorted(o.items(), key=lambda x: -x[1]))
CUCINE = {'pizza': 'Pizzeria', 'italian': 'Cucina italiana', 'italian_pizza': 'Pizzeria', 'regional': 'Cucina tipica', 'fish': 'Pesce', 'seafood': 'Pesce', 'steak_house': 'Carne alla griglia', 'barbecue': 'Carne alla griglia', 'grill': 'Carne alla griglia', 'burger': 'Hamburger', 'sushi': 'Sushi', 'japanese': 'Cucina giapponese', 'chinese': 'Cucina cinese', 'asian': 'Cucina asiatica', 'indian': 'Cucina indiana', 'thai': 'Cucina tailandese', 'mexican': 'Cucina messicana', 'greek': 'Cucina greca', 'kebab': 'Kebab', 'vegetarian': 'Cucina vegetariana', 'vegan': 'Cucina vegana', 'mediterranean': 'Cucina mediterranea', 'sardinian': 'Cucina sarda', 'sicilian': 'Cucina siciliana', 'local': 'Cucina tipica', 'traditional': 'Cucina tipica', 'pasta': 'Pasta', 'sandwich': 'Panini', 'ice_cream': 'Gelateria', 'coffee_shop': 'Caffetteria'}
def cucina(t): return ', '.join(dict.fromkeys(CUCINE[x] for x in (y.strip() for y in t.get('cuisine', '').split(';')) if x in CUCINE))[:60]
CULTI = {'orthodox': 'Ortodossa', 'greek_orthodox': 'Ortodossa', 'russian_orthodox': 'Ortodossa', 'romanian_orthodox': 'Ortodossa', 'serbian_orthodox': 'Ortodossa', 'evangelical': 'Evangelica', 'protestant': 'Protestante', 'waldensian': 'Valdese', 'pentecostal': 'Pentecostale', 'lutheran': 'Luterana', 'baptist': 'Battista', 'methodist': 'Metodista', 'adventist': 'Avventista', 'anglican': 'Anglicana', 'jehovahs_witness': '-', 'mormon': '-'}
def parcheggio(t):
    p = t.get('parking', ''); n = re.match(r'\d+$', t.get('capacity', '')); f = t.get('fee', '')
    return ', '.join(filter(None, ['Coperto' if p in ('underground', 'multi-storey') else '', 'gratis' if f == 'no' else 'a pagamento' if f and f != 'no' else '', f'{n[0]} posti' if n and int(n[0]) else ''])).strip()
def sistema(s): return s[:1].upper() + s[1:]
CORRIERI = {'brt': r'\b(brt|bartolini)\b|fermo ?point', 'gls': r'\bgls\b', 'ups': r'\bups\b'}
CHIUSI = {'private', 'no', 'customers', 'employees', 'residents', 'permit', 'delivery', 'members'}
PRONTO = re.compile(r'pronto\s+soccorso|dipartimento (di |d.)?emergenza', re.I); NON_PRONTO = re.compile(r'social|veterin|animal|dentist|odonto|informatic|auto|pc\b|computer', re.I)
def genere(t, lati=0):
    """Il genere di un oggetto della mappa e che cosa se ne dice in più; None se non interessa."""
    a = t.get('amenity', '')
    if t.get('disused') == 'yes' or t.get('abandoned') == 'yes': return None
    if a == 'hospital': return 'ospedali', {'yes': 'ps', 'no': 'Senza pronto soccorso'}.get(t.get('emergency', ''), '')
    if t.get('railway') in ('station', 'halt'):
        s = t.get('station', ''); return None if not t.get('name') or s in ('miniature', 'tram') or t.get('usage') == 'tourism' else ('stazioni', {'subway': 'Metropolitana', 'funicular': 'Funicolare'}.get(s, 'Metropolitana' if t.get('subway') == 'yes' and t.get('train') != 'yes' else ''))
    if t.get('access') in CHIUSI: return None
    if a in ('parcel_locker', 'post_office', 'post_depot') or t.get('office') in ('courier', 'logistics'):
        chi = ' '.join(t.get(c, '') for c in ('name', 'brand', 'operator', 'network'))
        if not re.search(r'(?i)poste italiane', chi):
            for k, r in CORRIERI.items():
                if re.search(r, chi, re.I): return k, 'Armadietto per ritirare i pacchi' if a == 'parcel_locker' else 'Negozio dove ritirare e spedire' if re.search(r'(?i)point|punto|shop|ritiro|access', chi) else 'Sede ' + k.upper()
    if a == 'charging_station':
        if t.get('motorcar') == 'no' or t.get('bicycle') in ('yes', 'designated') and t.get('motorcar') != 'yes' and not prese(t): return None
        return 'ricarica', prese(t)
    if a == 'parking':
        if t.get('parking') in ('street_side', 'lane', 'on_kerb', 'half_on_kerb', 'garage_boxes', 'carports', 'sheds', 'layby'): return None
        if lati and lati < 350 and not t.get('name'): return None  # cortili e slarghi: pochi posti
        return 'parcheggi', sistema(parcheggio(t))
    if a == 'restaurant': return 'ristoranti', cucina(t)
    if a in ('bar', 'cafe'): return 'bar', ''
    if t.get('shop') == 'supermarket': return 'supermercati', ''
    if a == 'atm' or a == 'bank' and t.get('atm') == 'yes': return 'bancomat', ''
    if a == 'post_office' and t.get('post_office') not in ('post_partner', 'parcel_pickup'): return 'poste', ''
    if a == 'place_of_worship' and t.get('religion', 'christian') == 'christian':
        c = CULTI.get(t.get('denomination', ''), ''); return None if c == '-' else ('chiese', c)
    return None
GENERICO = {'ps': 'Pronto soccorso', 'ospedali': 'Ospedale', 'ricarica': 'Colonnina di ricarica', 'parcheggi': 'Parcheggio', 'ristoranti': 'Ristorante', 'bar': 'Bar', 'supermercati': 'Supermercato', 'bancomat': 'Bancomat', 'poste': 'Ufficio postale', 'chiese': 'Chiesa', 'stazioni': 'Stazione', 'brt': 'BRT (Bartolini)', 'gls': 'GLS', 'ups': 'UPS'}
def nome(k, t):
    n = quale(t, 'name:it', 'name', 'brand', 'operator', 'network') if k not in ('bancomat', 'ricarica') else quale(t, 'operator', 'brand', 'network', 'name')
    n = pulito(n, 60)
    if k == 'bancomat' and n and not re.search(r'bancomat|postamat', n, re.I): n = 'Bancomat ' + n
    if k == 'poste' and re.fullmatch(r'(?i)poste( italiane)?( s\.?p\.?a\.?)?|ufficio postale|posta', n): n = 'Ufficio postale'
    return n or GENERICO[k]

SOLITE = set('gls brt ups bartolini sede sedi punto punti point shop parcel ritiro consegna pacchi hub depot deposito filiale corriere corrieri espresso express spa italy italia logistica centro smistamento access fermopoint fermo locker armadietto di da del della la il a e in nord sud est ovest zona industriale interporto city paketomat courier service supply chain solutions'.split())
CITTA = {w for n in NOMI for w in re.findall(r'[a-zà-ù]+', str(n).lower())}
def serio(r):
    """I nomi dei corrieri li scrive chiunque, anche per scherzo: resta solo quello fatto di parole solite e nomi di comuni, altrimenti vale il nome del corriere."""
    strane = [w for w in re.findall(r'[a-zà-ù]+', re.sub(r'(?i)s\.? ?p\.? ?a\b\.?', '', r[3]).lower()) if len(w) > 1 and w not in SOLITE and w not in CITTA]
    if strane or len(re.sub(r'\W', '', r[3])) < 5: r[3] = {'gls': 'GLS', 'brt': 'BRT (Bartolini)', 'ups': 'UPS'}[r[0]]
    return r

def leggi(pbf):
    import osmium
    punti, semafori, entrate = [], [], []
    class L(osmium.SimpleHandler):
        def tutto(self, t, la, lo, lati=0):
            if t.get('emergency') in ('emergency_ward_entrance', 'department', 'emergency_department') or PRONTO.search(t.get('name', '')) and not NON_PRONTO.search(t.get('name', '')) and not t.get('highway') and not t.get('amenity') == 'pharmacy':
                entrate.append((la, lo, t.get('emergency') == 'emergency_ward_entrance', pulito(t.get('name', ''), 60)))
                if t.get('amenity') != 'hospital': return
            x = genere(t, lati)
            if not x: return
            k, altro = x; via = pulito(' '.join(filter(None, [quale(t, 'addr:street', 'addr:place'), t.get('addr:housenumber')])), 50)
            punti.append([k, la, lo, nome(k, t), via, telefono(t), pulito(t.get('opening_hours', ''), 160), altro, lati])
        def node(self, n):
            if not len(n.tags): return
            la, lo = n.location.lat, n.location.lon
            if n.tags.get('highway') == 'traffic_signals' or n.tags.get('crossing') == 'traffic_signals' or n.tags.get('crossing:signals') == 'yes': semafori.append((la, lo)); return
            self.tutto(n.tags, la, lo)
        def area(self, a):
            if not len(a.tags): return
            p = [(n.lat, n.lon) for r in a.outer_rings() for n in r]
            if not p: return
            s, w, n, e = min(x[0] for x in p), min(x[1] for x in p), max(x[0] for x in p), max(x[1] for x in p)
            sup = 0
            for r in a.outer_rings():
                q = [((x.lat - s) * 111320, (x.lon - w) * 111320 * math.cos(math.radians(s))) for x in r]; sup += abs(sum(q[j][0] * q[j + 1][1] - q[j + 1][0] * q[j][1] for j in range(len(q) - 1))) / 2
            self.tutto(a.tags, (s + n) / 2, (w + e) / 2, sup or 1)
    L().apply_file(pbf, locations=True); return punti, semafori, entrate

def unici(l, m=60):
    """Lo stesso posto può essere disegnato sia come punto sia come edificio: resta quello di cui si sa di più."""
    q, o = {}, []; piatto = lambda s: re.sub(r'\W+', '', s.lower())
    for x in sorted(l, key=lambda v: -sum(map(bool, v[4:8])) * 100 - len(v[3])):
        k = (x[0], int(x[1] * 1000), int(x[2] * 750)); a = piatto(x[3]); g0 = piatto(GENERICO[x[0]]); doppio = False
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                for y in q.get((k[0], k[1] + i, k[2] + j), []):
                    b = piatto(y[3]); d = metri(x[1:3], y[1:3])
                    if d < (110 if x[0] == 'stazioni' else m) and (a == b or a == g0 or a in b) and (x[0] != 'parcheggi' or d < 25): doppio = True
        if not doppio: q.setdefault(k, []).append(x); o.append(x)
    return o
def incroci(l, m=42):
    """I semafori di uno stesso incrocio, uno per corsia o per strisce, valgono uno: si tiene quello più in mezzo."""
    q = collections.defaultdict(list)
    for k, p in enumerate(l): q[int(p[0] * 2000), int(p[1] * 1500)].append(k)
    visto = [False] * len(l); o = []
    for k, p in enumerate(l):
        if visto[k]: continue
        c = p
        for _ in (0, 1):  # il gruppo si centra una volta su chi ne fa parte
            z = (int(c[0] * 2000), int(c[1] * 1500)); g = [n for i in (-1, 0, 1) for j in (-1, 0, 1) for n in q.get((z[0] + i, z[1] + j), []) if not visto[n] and metri(l[n], c) < m] or [k]
            c = (sum(l[n][0] for n in g) / len(g), sum(l[n][1] for n in g) / len(g))
        if k not in g: g.append(k)
        for n in g: visto[n] = True
        o.append(min((l[n] for n in g), key=lambda x: metri(x, c)))
    return o
def pronto(punti, entrate):
    """Un ospedale ha il pronto soccorso se la mappa lo dice o se vicino c'è il suo ingresso: allora si va all'ingresso."""
    osp = [p for p in punti if p[0] == 'ospedali']; altri = [p for p in punti if p[0] != 'ospedali']; usate = set()
    for p in osp:
        raggio = max(150, min(600, math.sqrt(p[8] or 1) * .9)); v = sorted((metri(e, p[1:3]), not e[2], n) for n, e in enumerate(entrate) if abs(e[0] - p[1]) < .007 and metri(e, p[1:3]) < raggio)
        if v: usate.update(n for _, _, n in v)
        if v and p[7] != 'Senza pronto soccorso' or p[7] == 'ps':
            m = min(v, key=lambda x: (x[1], x[0])) if v else None
            if m: p[1], p[2] = entrate[m[2]][:2]
            p[0], p[7] = 'ps', ''
    vicino_ps = lambda e: any(p[0] == 'ps' and abs(p[1] - e[0]) < .007 and metri(p[1:3], e) < 500 for p in osp)
    for n, e in enumerate(entrate):  # un pronto soccorso scritto da solo, senza un ospedale intorno
        if n not in usate and PRONTO.search(e[3]) and not vicino_ps(e): x = ['ps', e[0], e[1], e[3], '', '', '', '', 0]; osp.append(x)
    return altri + osp

UFFICIO = re.compile(r"\basl\b|\basp\b|\bats\b|\busl\b|azienda (sanitaria|usl)|distretto|dipartimento|ambulator|guardia medica|continuit. assistenziale|consultorio|veterinari|medicina di gruppo|casa (della|di) (salute|comunit)|laboratorio|\buffici|\bcroce\b|misericordia|pubblica assistenza|soccorso (cinofilo|alpino)|antincendio|vaccin|postazione|centro servizi|sede (operativa|territoriale)|\bavis\b|fisio|costruzione", re.I); VERO = re.compile(r'ospedal|pronto soccorso|policlinic|clinica|hospital', re.I)
def ospedali(l):
    """Uffici sanitari, ambulatori e guardie mediche non sono ospedali: in un'emergenza porterebbero nel posto sbagliato. Due ingressi dello stesso ospedale valgono uno."""
    o = []; altri = []
    for p in l:
        if p[0] not in ('ps', 'ospedali'): altri.append(p); continue
        if p[0] == 'ospedali' and UFFICIO.search(p[3]) and not VERO.search(p[3]) or 'costruzione' in p[3].lower(): continue
        o.append(p)
    piatto = lambda t: re.sub(r'\W+', '', t.lower()); tieni = []
    for p in sorted(o, key=lambda x: (x[0] != 'ps', -sum(map(bool, x[4:7])), -len(x[3]))):
        if not any(abs(q[1] - p[1]) < .006 and ((d := metri(q[1:3], p[1:3])) < 600 and piatto(q[3]) == piatto(p[3]) or d < 60 and q[0] == p[0]) for q in tieni): tieni.append(p)
    return altri + tieni

def scrivi(punti, semafori, d):
    d = pathlib.Path(d); d.mkdir(parents=True, exist_ok=True); data = time.strftime('%Y-%m-%dT%H%M'); celle = collections.defaultdict(lambda: ([], [])); conto = collections.Counter()
    for p in punti:
        c = comune(p[1], p[2])
        if c: celle[math.floor(p[1] * PASSO), math.floor(p[2] * PASSO)][0].append((p, NOMI[c - 1][0])); conto[p[0]] += 1
    for s in semafori:
        if comune(*s): celle[math.floor(s[0] * PASSO), math.floor(s[1] * PASSO)][1].append(s); conto['semafori'] += 1
    indice = {}; byte = 0; grande = 0
    for (r, q), (l, sem) in sorted(celle.items()):
        s, w = r / PASSO, q / PASSO; com = sorted({c for _, c in l}); n = {c: k for k, c in enumerate(com)}; sposta = lambda la, lo: (round((la - s) * 1e5), round((lo - w) * 1e5))
        righe = [f'1|{s}|{w}|{data}', '|'.join(com)]
        if sem: righe.append('semafori\t' + ';'.join('%d,%d' % sposta(*x) for x in sorted(sem)))
        for p, c in sorted(l, key=lambda x: (GENERI.index(x[0][0]), x[0][1:3])): la, lo = sposta(*p[1:3]); righe.append('\t'.join(map(str, [p[0], la, lo, p[3], p[4], n[c], p[5], p[6], p[7]])).rstrip('\t'))
        b = gzip.compress('\n'.join(righe).encode(), 9, mtime=0); (d / f'{r}_{q}.gz').write_bytes(b); indice[f'{r}_{q}'] = len(l) + len(sem); byte += len(b); grande = max(grande, len(b))
    (d / 'indice.json').write_text(json.dumps({'data': data, 'celle': indice, 'conto': dict(conto)}, separators=(',', ':')))
    print(len(indice), 'quadrati,', round(byte / 1e6, 1), 'MB, il più grande', round(grande / 1e3), 'kB'); print(dict(conto)); return conto

if __name__ == '__main__':
    punti, semafori, entrate = leggi(sys.argv[1]); print(len(punti), 'punti,', len(semafori), 'semafori,', len(entrate), 'ingressi di pronto soccorso')
    punti = ospedali(unici(pronto(punti, entrate)))
    if len(sys.argv) > 3 and pathlib.Path(sys.argv[3]).exists():  # gli elenchi delle catene sono più completi della mappa: per la posta prendono il suo posto
        marchi = [r + [0] for r in json.loads(gzip.decompress(pathlib.Path(sys.argv[3]).read_bytes()))]
        if sum(r[0] == 'poste' for r in marchi) > 10000: punti = [x for x in punti if x[0] != 'poste']
        for k in CORRIERI:  # i pochi che stanno solo in OpenStreetMap si aggiungono, gli altri ci sono già
            loro = [r for r in marchi if r[0] == k]; miei = [x for x in punti if x[0] == k and not any(abs(x[1] - r[1]) < .003 and metri(x[1:3], r[1:3]) < 150 for r in loro)]; print(k, len(loro), 'dagli elenchi e', len(miei), 'da OpenStreetMap'); marchi += miei
        punti = [x for x in punti if x[0] not in CORRIERI] + [serio(r) if r[0] in CORRIERI else r for r in marchi]
    conto = scrivi(punti, incroci(semafori), sys.argv[2])
    minimi = {'ps': 200, 'ospedali': 300, 'ricarica': 3000, 'parcheggi': 30000, 'ristoranti': 25000, 'bar': 25000, 'supermercati': 8000, 'bancomat': 4000, 'poste': 6000, 'chiese': 20000, 'stazioni': 1500, 'semafori': 12000}
    if '--prova' not in sys.argv: assert all(conto[k] >= n for k, n in minimi.items()), f'dati incompleti: {[k for k, n in minimi.items() if conto[k] < n]}'
