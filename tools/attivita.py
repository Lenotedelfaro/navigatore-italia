"""Negozi e attività italiane dall'archivio libero Overture Maps, divisi in zone piccole da cercare sul telefono.

Uso: python attivita.py cartella   (serve duckdb; legge direttamente l'archivio pubblico)
Fonti: Meta, Microsoft, BrightQuery e altri (CDLA Permissive 2.0), Foursquare (Apache 2.0), AllThePlaces (CC0).
Scrive indice.json e, per ogni zona, <zona>.gz con una riga per attività:
nome, indirizzo, comune, categoria, nord e est in centomillesimi di grado dall'angolo della zona, fiducia da 0 a 9
e una i se la posizione è indicativa. Le prime tre righe dicono versione e angolo della zona, comuni e categorie.
"""
import collections, gzip, json, pathlib, re, struct, sys, unicodedata, urllib.request
import duckdb
QUI = pathlib.Path(__file__).parent; MAX, LATO, MINIMO = 6000, .8, .0125
fuori = pathlib.Path(sys.argv[1]); fuori.mkdir(parents=True, exist_ok=True)
x = urllib.request.urlopen('https://overturemaps-us-west-2.s3.amazonaws.com/?list-type=2&prefix=release/&delimiter=/', timeout=60).read().decode()
data = sorted(re.findall(r'<Prefix>release/([^<]+)/</Prefix>', x))[-1]; print('Overture', data, flush=True)
c = duckdb.connect(); c.execute("INSTALL httpfs; LOAD httpfs; INSTALL spatial; LOAD spatial; SET s3_region='us-west-2'; SET http_retries=8")
c.execute(f"""CREATE TABLE a AS SELECT names.primary nome, addresses[1].freeform via, addresses[1].locality com, confidence cf, round(bbox.xmin, 5) lon, round(bbox.ymin, 5) lat, sources[1].dataset f, coalesce(taxonomy.primary, '') t
  FROM read_parquet('s3://overturemaps-us-west-2/release/{data}/theme=places/type=place/*')
  WHERE bbox.xmin BETWEEN 6.6 AND 18.6 AND bbox.ymin BETWEEN 35.4 AND 47.2 AND addresses[1].country = 'IT' AND names.primary IS NOT NULL AND confidence >= .2 AND operating_status IS DISTINCT FROM 'permanently_closed'""")
print(c.execute('SELECT count(*) FROM a').fetchone()[0], 'attività aperte', flush=True)
# la griglia dei comuni dell'app: il comune si ricava dalla posizione, con il nome scritto sempre allo stesso modo
g = (QUI.parent / 'app/src/main/assets/comuni/griglia.bin').read_bytes(); nomi = json.loads((QUI.parent / 'app/src/main/assets/comuni/nomi.json').read_text()); R, C = struct.unpack('<ii', g[:8]); S, W, DY, DX = 35.4, 6.6, .005, .006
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
    r, q = int((la - S) / DY), int((lo - W) / DX)
    if not (0 <= r < R and 0 <= q < C): return 0
    if griglia[r][q]: return griglia[r][q]
    for d in (1, 2, 3):  # sulla costa la griglia può mancare di poco
        for a in range(-d, d + 1):
            for b in range(-d, d + 1):
                if 0 <= r + a < R and 0 <= q + b < C and griglia[r + a][q + b]: return griglia[r + a][q + b]
    return 0
def piatto(s): return re.sub(r' +', ' ', re.sub(r'[^a-z0-9 ]', ' ', re.sub(r'[\u0300-\u036f]', '', unicodedata.normalize('NFD', s.lower())))).strip()
per_nome = collections.defaultdict(list)
for k, n in enumerate(nomi): per_nome[piatto(n[0])].append(k + 1)
centri = {}; somme = collections.defaultdict(lambda: [0, 0, 0])
for r, riga in enumerate(griglia):
    for q, k in enumerate(riga):
        if k: s = somme[k]; s[0] += r; s[1] += q; s[2] += 1
for k, s in somme.items(): centri[k] = (S + (s[0] / s[2] + .5) * DY, W + (s[1] / s[2] + .5) * DX)
PICCOLE = {'di', 'del', 'della', 'dei', 'degli', 'delle', 'dello', 'da', 'dal', 'dalla', 'e', 'ed', 'in', 'al', 'alla', 'ai', 'a', 'la', 'il', 'lo', 'le', 'gli', 'i', 'con', 'per', 'su'}
def bello(s):  # TUTTO MAIUSCOLO -> Maiuscole normali
    s = re.sub(r'\s+', ' ', s).strip(' ,;-')
    if len(s) < 6 or sum(z.isupper() for z in s) < .8 * sum(z.isalpha() for z in s): return s
    p = []
    for k, w in enumerate(s.split(' ')):
        l = w.lower(); p.append(l if k and l in PICCOLE else w if re.fullmatch(r'[IVXL]+', w) and len(w) > 1 else re.sub(r"(^|['’\-./(])([a-zà-ù])", lambda m: m[1] + m[2].upper(), l))
    return re.sub(r"\b(D|Dell|Dall|All|Nell|Sull)(['’])", lambda m: m[1].lower() + m[2], ' '.join(p)) if len(p) > 1 else p[0]
def indirizzo(v, com):
    if not v or v == 'None' or re.search(r'[A-Z0-9]{4}\+[A-Z0-9]{2}', v): return ''
    v = re.sub(r',?\s*\b\d{5}\b.*$', '', bello(v)); v = re.sub(r'(?i)[,\s]+(s\.?n\.?c\.?|snc)$', '', v)
    if com and piatto(v).endswith(' ' + piatto(com)): v = v[:-len(com)].rstrip(' ,-')
    return re.sub(r'(?i)([,\s-]+(ingresso|di|a|in|presso|loc\.?|fraz\.?))+$', '', v)[:44]
LEGALI = {'srl', 'srls', 'snc', 'sas', 'spa', 'ss', 'scarl', 'soc', 'coop', 's', 'r', 'l', 'n', 'c', 'a', 'p', 'di', 'e', 'il', 'la', 'da', 'dal', 'the', 'del', 'della'}
cat = {}
for z in (QUI / 'categorie.txt').read_text().splitlines():
    if '=' in z: a, b = z.split('=', 1); cat[a] = b
ammassi = {(a, b) for a, b in c.execute("SELECT lat, lon FROM a GROUP BY 1, 2 HAVING count(*) >= 8 AND count(DISTINCT lower(regexp_replace(coalesce(via, ''), '[0-9].*', ''))) >= 4").fetchall()}
FORZA = {'AllThePlaces': .3, 'Foursquare': .25, 'Microsoft': .25, 'Uberall': .3, 'PinMeTo': .3, 'meta': .2, 'BrightQuery': 0}
tolte = collections.Counter(); visti = collections.defaultdict(list); voci = []
for nome, via, com, cf, lon, lat, f, t in c.execute('SELECT * FROM a ORDER BY cf DESC').fetchall():
    if (lat, lon) in ammassi: tolte['posizione approssimativa'] += 1; continue
    k = comune(lat, lon)
    if not k: tolte['fuori dai confini'] += 1; continue
    detto = per_nome.get(piatto(com or ''))
    if detto and k not in detto and min((centri[d][0] - lat) ** 2 + ((centri[d][1] - lon) * .74) ** 2 for d in detto if d in centri or detto) > .18 ** 2: tolte['posizione in un altro comune'] += 1; continue
    n = bello(nome)[:60]; p = piatto(n)
    if len(p) < 2: tolte['senza nome'] += 1; continue
    chiave = frozenset(w for w in p.split() if w not in LEGALI) or frozenset(p.split()); v = indirizzo(via, nomi[k - 1][0]); forza = cf + FORZA.get(f, .1)
    doppio = None
    for q in visti[(chiave, k)]:
        o = voci[q]; vicino = abs(o[4] - lat) < .004 and abs(o[5] - lon) < .0055
        if vicino or (v and o[1] and piatto(v) == piatto(o[1])): doppio = q; break
    if doppio is not None:
        o = voci[doppio]; tolte['doppioni'] += 1
        if not re.search(r'\d', o[1]) and re.search(r'\d', v): o[1] = v
        if not o[3]: o[3] = cat.get(t, '')
        if forza > o[6]: o[0], o[4], o[5], o[6] = n, lat, lon, forza
        continue
    visti[(chiave, k)].append(len(voci)); voci.append([n, v, k, cat.get(t, ''), lat, lon, forza])
# più indirizzi sullo stesso identico punto: è il centro della via o del paese, non la porta del negozio
stesso = collections.defaultdict(set)
for o in voci: stesso[(o[4], o[5])].add(piatto(o[1]) or '-' + o[0])
for o in voci: o.append(len(stesso[(o[4], o[5])]) >= 3)
del stesso, visti; print('Posizione indicativa:', sum(o[7] for o in voci), flush=True); print(len(voci), 'attività;', dict(tolte), '; con categoria', sum(1 for o in voci if o[3]), flush=True)
# zone: un quadrato si divide in quattro finché contiene troppe attività
zone = []
def dividi(l, s, w, lato, nome):
    if not l: return
    if len(l) > MAX and lato > MINIMO:
        m = lato / 2
        for a in (0, 1):
            for b in (0, 1): dividi([o for o in l if (o[4] >= s + m) == bool(a) and (o[5] >= w + m) == bool(b)], s + a * m, w + b * m, m, nome + str(a * 2 + b))
        return
    com = sorted({o[2] for o in l}); pos = {k: j for j, k in enumerate(com)}; l.sort(key=lambda o: (o[2], o[1], o[0])); gen = sorted({o[3] for o in l}); quale = {t: j for j, t in enumerate(gen)}
    righe = [f'{data}|{s:.4f}|{w:.4f}|{lato:.4f}', '|'.join(nomi[k - 1][0] for k in com), ';'.join(gen)] + ['\t'.join((o[0].replace('\t', ' '), o[1].replace('\t', ' '), str(pos[o[2]]), str(quale[o[3]]), str(round((o[4] - s) * 1e5)), str(round((o[5] - w) * 1e5)), str(max(0, min(9, int(o[6] * 7.5)))) + ('i' if o[7] else ''))) for o in l]
    b = gzip.compress('\n'.join(righe).encode(), 9, mtime=0); (fuori / (nome + '.gz')).write_bytes(b); zone.append([nome, round(s, 4), round(w, 4), round(lato, 4), len(l), len(b)])
base = collections.defaultdict(list)
for o in voci: base[(int((o[4] - S) / LATO), int((o[5] - W) / LATO))].append(o)
for (a, b), l in sorted(base.items()): dividi(l, S + a * LATO, W + b * LATO, LATO, f'{a:02d}{b:02d}')
quanti = collections.Counter(o[2] for o in voci); medie = collections.defaultdict(lambda: ([], []))
for o in voci: m = medie[o[2]]; m[0].append(o[4]); m[1].append(o[5])
comuni = [[nomi[k - 1][0], nomi[k - 1][1], round(sorted(m[0])[len(m[0]) // 2], 3), round(sorted(m[1])[len(m[1]) // 2], 3), quanti[k]] for k, m in sorted(medie.items())]
(fuori / 'indice.json').write_text(json.dumps({'data': data, 'zone': zone, 'comuni': comuni}, ensure_ascii=False, separators=(',', ':')))
(fuori / 'LEGGIMI.md').write_text(f'Negozi e attività italiane, da Overture Maps {data} (https://docs.overturemaps.org/attribution/), preparate per PartiOra.\n\nDati di Meta, Microsoft, BrightQuery, DAC, Uberall, PinMeTo, Krick, OpenTravel Alliance: licenza CDLA Permissive 2.0, https://cdla.dev/permissive-2-0/\n\nDati di Foursquare: Copyright 2024 Foursquare Labs, Inc. All rights reserved. Licenza Apache 2.0, https://www.apache.org/licenses/LICENSE-2.0 ; trasformati nello schema Overture e poi in questo formato.\n\nDati di AllThePlaces: CC0 1.0.\n\nModifiche fatte qui: tolte le attività chiuse, i doppioni e le posizioni approssimative; nomi e indirizzi ripuliti; categorie in italiano.\n')
print(len(zone), 'zone,', sum(z[5] for z in zone) // 1000, 'kB, la più pesante', max(z[5] for z in zone) // 1000, 'kB; indice', (fuori / 'indice.json').stat().st_size // 1000, 'kB;', len(comuni), 'comuni')
if len(voci) < 2_000_000: sys.exit('Troppo poche attività: non si pubblica')
