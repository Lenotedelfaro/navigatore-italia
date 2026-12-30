"""Uffici postali, filiali e punti dei corrieri in Italia, da unire ai punti di OpenStreetMap (li legge punti.py).

Uso: python marchi.py marchi.json.gz [marchi-di-prima.json.gz]   (serve duckdb)
Fonti: AllThePlaces (CC0), che raccoglie gli elenchi pubblicati da InPost, Intesa Sanpaolo e Poste Italiane;
Overture Maps (CDLA Permissive 2.0, Apache 2.0) per UPS, GLS e BRT. Di GLS e BRT ci sono quasi solo le sedi:
l'elenco dei negozi dove si ritira il pacco non è pubblicato con una licenza libera.
Se una fonte manca o è incompleta restano i dati della volta prima.
Ogni voce: genere, nord, est, nome, via, telefono, orari, altro.
"""
import collections, gzip, json, math, pathlib, re, sys, time, urllib.request
MINIMI = {'inpost': 6000, 'intesa': 2500, 'poste': 10000, 'ups': 800, 'gls': 120, 'brt': 40}
def metri(a, b): return math.hypot((a[0] - b[0]) * 111320, (a[1] - b[1]) * 111320 * math.cos(math.radians(a[0])))
def pulito(t, n): return re.sub(r'\s+', ' ', re.sub(r'[\x00-\x1f|]', ' ', t or '')).strip(' ,;')[:n]
def corto(n, m=60):  # i nomi troppo lunghi finiscono a una parola intera
    if len(n) > m: n = re.split(r'\s*[(,]|\s+si trova', n)[0] if 8 < len(re.split(r'\s*[(,]|\s+si trova', n)[0]) <= m else n[:m].rsplit(' ', 1)[0]
    return n.strip(' ,;-(')
PICCOLE = {'di', 'del', 'della', 'dei', 'degli', 'delle', 'dello', 'da', 'dal', 'dalla', 'e', 'ed', 'in', 'al', 'alla', 'ai', 'a', 'la', 'il', 'lo', 'le', 'gli', 'i', 'con', 'per', 'su'}
def bello(s):  # TUTTO MAIUSCOLO -> Maiuscole normali
    s = pulito(s, 90)
    if len(s) < 5 or sum(z.isupper() for z in s) < .8 * sum(z.isalpha() for z in s): return s
    p = [w.lower() if k and w.lower() in PICCOLE else w if re.fullmatch(r'[IVXL]{2,}', w) else re.sub(r"(^|['’\-./(])([a-zà-ù])", lambda m: m[1] + m[2].upper(), w.lower()) for k, w in enumerate(s.split(' '))]
    return re.sub(r"\b(D|Dell|Dall|All|Nell|Sull)(['’])", lambda m: m[1].lower() + m[2], ' '.join(p))
def telefono(t): x = re.sub(r'[^\d+]', '', (t or '').split(';')[0]); return x if 5 < len(x) < 16 else ''
def scarica(u, volte=3):
    for k in range(volte):
        try: return urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'NavigatoreItalia/1.0'}), timeout=90).read()
        except Exception as e: print('  ', u[-60:], type(e).__name__, getattr(e, 'code', '')); time.sleep(3 * k + 1)
    return b''
def elenco(nome):
    """L'elenco di una catena dall'ultima raccolta di AllThePlaces; se quella volta non è riuscita, da una delle precedenti."""
    try: giri = [g['run_id'] for g in json.loads(scarica('https://data.alltheplaces.xyz/runs/history.json'))][-4:][::-1]
    except Exception: giri = []
    for g in ['latest', *giri]:
        for casa in ('https://data.alltheplaces.xyz', 'https://alltheplaces-data.openaddresses.io'):
            if g == 'latest' and 'openaddresses' in casa: continue
            b = scarica(f'{casa}/runs/{g}/output/{nome}.geojson', 1)
            try: f = json.loads(b)['features'] if b else []
            except Exception: f = []
            if len(f) > 1000: print(nome, len(f), 'dal giro', g); return f
    print(nome, 'non trovato'); return []
def base(x):
    p = x['properties']; g = x.get('geometry') or {}
    if g.get('type') != 'Point' or p.get('addr:country', 'IT') != 'IT': return None
    lo, la = g['coordinates'][:2]
    if not (35.4 < la < 47.2 and 6.6 < lo < 18.6): return None
    via = p.get('addr:street_address') or ' '.join(filter(None, [p.get('addr:street'), p.get('addr:housenumber')]))
    return p, round(la, 5), round(lo, 5), pulito(bello(via), 50), telefono(p.get('phone')), pulito(p.get('opening_hours'), 160)
def inpost():
    o = []
    for x in elenco('inpost_it'):
        if not (b := base(x)): continue
        p, la, lo, via, t, h = b; locker = p.get('amenity') == 'parcel_locker'; n = bello(p.get('name'))
        o.append(['inpost', la, lo, corto(('InPost ' if not re.search('inpost', n, re.I) else '') + n), via, '', h, 'Locker per ritirare e spedire' if locker else 'Negozio dove ritirare e spedire'])
    return o
def intesa():
    filiali, bancomat = [], []
    for x in elenco('intesa_sanpaolo_it'):
        if not (b := base(x)): continue
        p, la, lo, via, t, h = b
        if p.get('amenity') == 'bank': filiali.append(['intesa', la, lo, 'Intesa Sanpaolo', via, t, h, 'Filiale'])
        else: bancomat.append(['intesa', la, lo, 'Bancomat Intesa Sanpaolo', via, '', '', 'Solo bancomat'])
    q = collections.defaultdict(list); o = []
    for f in filiali: q[int(f[1] * 500), int(f[2] * 400)].append(f)
    vicine = lambda r, d: (f for i in (-1, 0, 1) for j in (-1, 0, 1) for f in q.get((int(r[1] * 500) + i, int(r[2] * 400) + j), []) if metri(f[1:3], r[1:3]) < d)
    for r in bancomat:
        f = next((f for f in vicine(r, 90)), None)
        if f: f[7] = 'Filiale con bancomat'; continue
        if any(g[7] == 'Solo bancomat' for g in vicine(r, 25)): continue  # due sportelli affiancati
        q[int(r[1] * 500), int(r[2] * 400)].append(r); o.append(r)
    return filiali + o
def poste():
    o = []
    for x in elenco('poste_italiane_it'):
        if not (b := base(x)): continue
        p, la, lo, via, t, h = b; n = re.sub(r'(?i)^ufficio postale', 'Ufficio postale', bello(p.get('name') or 'Ufficio postale')); o.append(['poste', la, lo, corto(n), via, t, h, 'Con Postamat' if p.get('atm') == 'yes' else ''])
    return o
def corrieri():
    import duckdb
    x = scarica('https://overturemaps-us-west-2.s3.amazonaws.com/?list-type=2&prefix=release/&delimiter=/').decode(); data = sorted(re.findall(r'<Prefix>release/([^<]+)/</Prefix>', x))[-1]; print('Overture', data)
    c = duckdb.connect(); c.execute("INSTALL httpfs; LOAD httpfs; SET s3_region='us-west-2'; SET http_retries=8")
    l = c.execute(f"""SELECT names.primary, addresses[1].freeform, phones[1], confidence, coalesce(taxonomy.primary, ''), bbox.ymin, bbox.xmin FROM read_parquet('s3://overturemaps-us-west-2/release/{data}/theme=places/type=place/*')
      WHERE bbox.xmin BETWEEN 6.6 AND 18.6 AND bbox.ymin BETWEEN 35.4 AND 47.2 AND addresses[1].country = 'IT' AND confidence >= .5 AND operating_status IS DISTINCT FROM 'permanently_closed'
      AND regexp_matches(coalesce(names.primary, ''), '(?i)\\b(brt|gls|ups|bartolini)\\b|fermo ?point')""").fetchall(); o = []
    for n, via, t, cf, tipo, la, lo in sorted(l, key=lambda r: -r[3]):
        if not re.search('courier|shipping|freight|post_office|package|warehouse|delivery_service|logist|transportation', tipo) or 'food' in tipo: continue
        n = corto(pulito(n, 90)); t = '' if re.match(r'(\+?39)?3', telefono(t)) else t  # i cellulari possono essere di una persona
        if re.search(r'(?i)in-?out|\b(s\.?r\.?l|s\.?a\.?s|s\.?n\.?c)\b', n): continue  # ditte che lavorano per il corriere
        via = pulito(re.sub(r',?\s*\b\d{5}\b.*$', '', bello(via)), 50); via = '' if via == 'None' else via
        if re.search(r'(?i)\bups\b.*access point|\bups point\b|drop.?off', n): o.append(['ups', la, lo, 'UPS Access Point', via, '', '', 'Negozio dove ritirare e spedire'])
        elif re.match(r'(?i)ups\b', n) and not re.search(r'(?i)supply|camm', n): o.append(['ups', la, lo, n, via, telefono(t), '', 'Sede'])
        if re.search(r'(?i)\bgls\b', n) and not re.search(r'(?i)\bups\b|\bbrt\b', n): punto = re.search(r'(?i)punto gls|gls (shop|point|punto|ritiro)|punto (di )?(ritiro|consegna)', n); o.append(['gls', la, lo, re.sub(r'(?i)\bgls\b', 'GLS', n), via, telefono(t), '', 'Punto GLS' if punto else 'Sede GLS'])
        if re.search(r'(?i)fermo ?point', n): o.append(['brt', la, lo, 'BRT-fermopoint', via, '', '', 'Negozio dove ritirare e spedire'])
        elif re.search(r'(?i)^brt\b(?!.*ups)', n) or re.fullmatch(r'(?i)(corriere )?bartolini( corriere.*| s\.?p\.?a\.?.*| depot)?', n): o.append(['brt', la, lo, re.sub(r'(?i)^brt\b', 'BRT', bello(n)) if re.match('(?i)brt', n) else 'BRT (Bartolini)', via, telefono(t), '', 'Sede BRT'])
    tieni = []; q = collections.defaultdict(list)  # la stessa sede arriva da più archivi, con il nome scritto in modi diversi
    for r in o:
        z = (r[0], int(r[1] * 250), int(r[2] * 200)); d = 60 if r[0] == 'ups' else 250
        if any(metri(y[1:3], r[1:3]) < d for i in (-1, 0, 1) for j in (-1, 0, 1) for y in q.get((z[0], z[1] + i, z[2] + j), [])): continue
        q[z].append(r); tieni.append([r[0], round(r[1], 5), round(r[2], 5), *r[3:]])
    return tieni

if __name__ == '__main__':
    prima = collections.defaultdict(list)
    if len(sys.argv) > 2 and pathlib.Path(sys.argv[2]).exists():
        for r in json.loads(gzip.decompress(pathlib.Path(sys.argv[2]).read_bytes())): prima[r[0]].append(r)
    nuovi = collections.defaultdict(list)
    for f in (inpost, intesa, poste, corrieri):
        try:
            for r in f(): nuovi[r[0]].append(r)
        except Exception as e: print('::warning::', f.__name__, type(e).__name__, str(e)[:200])
    fine = []
    for k, m in MINIMI.items():
        n, v = nuovi[k], prima[k]; tengo = len(n) < max(m, .7 * len(v)); l = v if tengo and v else n if len(n) >= m else []
        print(k, len(n), 'nuovi,', len(v), 'di prima,', 'tengo quelli di prima' if l is v and v else 'mancano' if not l else 'aggiornati', collections.Counter(r[7] for r in l).most_common(4)); fine += l
    pathlib.Path(sys.argv[1]).write_bytes(gzip.compress(json.dumps(fine, ensure_ascii=False, separators=(',', ':')).encode(), 9, mtime=0)); print(len(fine), 'voci')
