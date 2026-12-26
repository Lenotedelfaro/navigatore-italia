"""Prepara i pacchetti per usare la pagina web senza internet, uno per regione:
mappa (.pmtiles), luoghi e vie (.txt.gz) e le strade per il calcolo, a quadrati di un grado (.strade).
Uso: regioni.py CARTELLA_CON_ZONE_E_RD5 USCITA CONFINI.geojson PROGRAMMA_PMTILES"""
import datetime, gzip, json, math, os, sqlite3, struct, subprocess, sys
from shapely.geometry import shape, mapping, box
from shapely.ops import transform
from shapely.prepared import prep
qui, fuori, confini, pmt = sys.argv[1:5]; os.makedirs(fuori, exist_ok=True)
ZONA = {'piemonte': 'nord-ovest', 'valle-d-aosta': 'nord-ovest', 'lombardia': 'nord-ovest', 'liguria': 'nord-ovest', 'trentino-alto-adige': 'nord-est', 'veneto': 'nord-est', 'friuli-venezia-giulia': 'nord-est', 'emilia-romagna': 'nord-est',
        'toscana': 'centro', 'umbria': 'centro', 'marche': 'centro', 'lazio': 'centro', 'abruzzo': 'sud', 'molise': 'sud', 'campania': 'sud', 'puglia': 'sud', 'basilicata': 'sud', 'calabria': 'sud', 'sicilia': 'isole', 'sardegna': 'isole'}
def sigla(n): return n.split('/')[0].lower().replace("'", '-').replace(' ', '-')
def largo(g, km): # attorno al confine, perché i viaggi non finiscono sul cartello
    y = g.centroid.y; kx = 111.32 * math.cos(math.radians(y)); m = transform(lambda a, b: (a * kx, b * 111.32), g).buffer(km).simplify(0.3); return transform(lambda a, b: (a / kx, b / 111.32), m)
def quadrati(rd5):
    """I quadrati di un grado di un file di strade: posizione, versione e controllo di ognuno."""
    n = os.path.basename(rd5)[:-4]; e, q = n.split('_'); lon0 = int(e[1:]) * (-1 if e[0] == 'W' else 1); lat0 = int(q[1:]) * (-1 if q[0] == 'S' else 1)
    with open(rd5, 'rb') as f:
        t = struct.unpack('>25Q', f.read(200)); ver = t[0] >> 48; fine = [x & 0xffffffffffff for x in t]; f.seek(fine[24]); coda = f.read(8 + 4 + 100 + 1)
    crc = struct.unpack('>25I', coda[12:112]); quota = coda[112] if len(coda) > 112 else 3; assert ver > 0
    for i in range(25):
        da = fine[i - 1] if i else 200
        if fine[i] > da: yield lon0 + i // 5, lat0 + i % 5, da, fine[i] - da, ver, crc[i], quota
def nome(lo, la): return ('W' if lo < 0 else 'E') + str(abs(lo)) + '_' + ('S' if la < 0 else 'N') + str(abs(la))

tutti = {}
for f in sorted(os.listdir(qui)):
    if f.endswith('.rd5'):
        for lo, la, *r in quadrati(os.path.join(qui, f)): tutti[(lo, la)] = (f, *r)
regioni, usati = [], set()
for x in json.load(open(confini))['features']:
    p = x['properties']; n = (p.get('reg_name') or p.get('name')).split('/')[0]; s = sigla(n); g = shape(x['geometry']).buffer(0)
    # le isole minori restano, i frammenti di scoglio no
    vicino, lontano = largo(g, 3), largo(g, 12); z = ZONA[s]; json.dump({'type': 'Feature', 'properties': {}, 'geometry': mapping(vicino)}, open('regione.geojson', 'w'))
    m = f'web-{s}.pmtiles'; subprocess.run([pmt, 'extract', os.path.join(qui, z + '.pmtiles'), os.path.join(fuori, m), '--region=regione.geojson', '--quiet'], check=True)
    dentro = prep(vicino); w, so, e, no = vicino.bounds; righe = []
    for zz in dict.fromkeys([z, *ZONA.values()]): # vicino al confine servono anche i luoghi della zona accanto
        if not os.path.exists(os.path.join(qui, zz + '.db')): continue
        d = sqlite3.connect(os.path.join(qui, zz + '.db'))
        for a, b, t, la, lo, k in d.execute('SELECT nome,dove,tipo,lat,lon,peso FROM luoghi WHERE lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?', (so, no, w, e)):
            if a and dentro.contains(shape({'type': 'Point', 'coordinates': (lo, la)})): righe.append((-(k or 0), a.replace('\t', ' '), (b or '').replace('\t', ' '), t or '', f'{la:.5f}', f'{lo:.5f}'))
    righe = sorted(set(righe)); t = f'web-{s}.txt.gz'; crudo = '\n'.join('\t'.join(r[1:]) for r in righe).encode()
    with open(os.path.join(fuori, t), 'wb') as f: f.write(gzip.compress(crudo, 9, mtime=0))
    pl = prep(lontano); qs = sorted(k for k in tutti if pl.intersects(box(k[0], k[1], k[0] + 1, k[1] + 1))); usati |= set(qs)
    c = largo(g, 1).simplify(0.01); c = max(c.geoms, key=lambda y: y.area) if c.geom_type == 'MultiPolygon' else c
    regioni.append({'id': s, 'nome': n, 'mappa': [m, os.path.getsize(os.path.join(fuori, m))], 'luoghi': [t, os.path.getsize(os.path.join(fuori, t)), len(crudo)], 'strade': [nome(*k) for k in qs], 'confine': [[round(a, 3), round(b, 3)] for a, b in c.exterior.coords]})
    print(s, regioni[-1]['mappa'], regioni[-1]['luoghi'], len(righe), 'luoghi', qs, flush=True)
strade = {}
for k in sorted(usati):
    f, da, lungo, ver, crc, quota = tutti[k]; n = nome(*k)
    with open(os.path.join(qui, f), 'rb') as i, open(os.path.join(fuori, n + '.strade'), 'wb') as o:
        i.seek(da); o.write(struct.pack('>4sHBBII', b'PSQ1', ver, quota, 32, crc, lungo)); resta = lungo
        while resta: b = i.read(min(1 << 22, resta)); assert b; o.write(b); resta -= len(b)
    strade[n] = lungo + 16
regioni.sort(key=lambda r: r['nome'])
json.dump({'data': datetime.date.today().isoformat(), 'regioni': regioni, 'strade': strade}, open(os.path.join(fuori, 'offline.json'), 'w'), ensure_ascii=False, separators=(',', ':'))
for r in regioni: print(f"{r['nome']}: {(r['mappa'][1] + r['luoghi'][1] + sum(strade[s] for s in r['strade'])) / 1e6:.0f} MB")
print('in tutto', round((sum(r['mappa'][1] + r['luoghi'][1] for r in regioni) + sum(strade.values())) / 1e6), 'MB')
