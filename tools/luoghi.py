"""Crea l'indice offline di luoghi, vie, autovelox e ZTL da un estratto OpenStreetMap.

Uso: python luoghi.py zona.osm.pbf zona.db
"""
import math, os, re, sqlite3, sys, unicodedata
import osmium
import shapely, shapely.wkb
from shapely.strtree import STRtree

SRC, OUT = sys.argv[1], sys.argv[2]
PESO = {'city': 100, 'town': 80, 'village': 60, 'hamlet': 38, 'suburb': 45, 'quarter': 40, 'neighbourhood': 32, 'locality': 18, 'isolated_dwelling': 12, 'island': 50}
POI = {('amenity', 'fuel'): ('carburante', 22, 'Distributore'), ('amenity', 'hospital'): ('ospedale', 34, 'Ospedale'), ('amenity', 'pharmacy'): ('farmacia', 16, 'Farmacia'), ('amenity', 'parking'): ('parcheggio', 10, 'Parcheggio'),
       ('amenity', 'charging_station'): ('ricarica', 14, 'Colonnina di ricarica'), ('amenity', 'restaurant'): ('ristorante', 14, ''), ('amenity', 'cafe'): ('bar', 10, ''), ('amenity', 'bar'): ('bar', 10, ''), ('amenity', 'school'): ('scuola', 14, ''),
       ('amenity', 'university'): ('scuola', 24, ''), ('amenity', 'townhall'): ('comune', 24, 'Municipio'), ('amenity', 'place_of_worship'): ('chiesa', 14, ''), ('amenity', 'theatre'): ('cultura', 18, ''), ('amenity', 'cinema'): ('cultura', 18, ''), ('amenity', 'post_office'): ('posta', 14, 'Ufficio postale'), ('amenity', 'bank'): ('banca', 12, ''),
       ('tourism', 'hotel'): ('hotel', 16, ''), ('tourism', 'museum'): ('cultura', 24, ''), ('tourism', 'attraction'): ('cultura', 22, ''), ('tourism', 'camp_site'): ('campeggio', 18, ''), ('tourism', 'alpine_hut'): ('rifugio', 24, ''), ('tourism', 'viewpoint'): ('panorama', 12, ''),
       ('railway', 'station'): ('stazione', 36, ''), ('aeroway', 'aerodrome'): ('aeroporto', 44, ''), ('shop', 'supermarket'): ('supermercato', 16, ''), ('shop', 'mall'): ('commerciale', 30, 'Centro commerciale'), ('shop', 'department_store'): ('commerciale', 22, 'Grande magazzino'), ('amenity', 'fast_food'): ('ristorante', 12, ''), ('natural', 'peak'): ('monte', 18, ''), ('mountain_pass', 'yes'): ('passo', 26, ''), ('natural', 'beach'): ('spiaggia', 20, ''), ('historic', 'castle'): ('cultura', 22, ''), ('leisure', 'stadium'): ('sport', 22, ''), ('leisure', 'park'): ('parco', 14, '')}
CHIAVI = ['place', 'amenity', 'tourism', 'railway', 'aeroway', 'shop', 'natural', 'mountain_pass', 'historic', 'leisure']
STRADE = {'motorway', 'trunk', 'primary', 'secondary', 'tertiary', 'unclassified', 'residential', 'living_street', 'pedestrian', 'service', 'track', 'footway', 'path'}

def piatto(s): return re.sub(r'[^a-z0-9]+', ' ', ''.join(c for c in unicodedata.normalize('NFD', s.lower()) if not unicodedata.combining(c))).strip()

voci, vie, velox, comuni, ztl = [], {}, [], [], []
wkb = osmium.geom.WKBFactory()

def tipo(t):
    if t.get('place') in PESO: return 'luogo', PESO[t['place']], ''
    for k in CHIAVI[1:]:
        v = t.get(k)
        if v and (k, v) in POI:
            if v in ('restaurant', 'fast_food') and ('pizza' in t.get('cuisine', '') or 'pizz' in t.get('name', '').lower()): return 'pizzeria', 16, 'Pizzeria'
            return POI[k, v]
    return None

class Lettore(osmium.SimpleHandler):
    def node(self, n):
        t = n.tags
        if not len(t): return
        if t.get('highway') == 'speed_camera': velox.append((n.location.lat, n.location.lon))
        k = tipo(t); nome = t.get('name:it') or t.get('name') or t.get('brand') or (k and k[2])
        if k and nome: voci.append((nome, k[0], k[1], n.location.lat, n.location.lon))
    def way(self, w):
        t = w.tags
        if t.get('highway') in STRADE and 'name' in t:
            try: a = w.nodes[len(w.nodes) // 2].location; la, lo = a.lat, a.lon
            except osmium.InvalidLocationError: return
            vie.setdefault((t['name'], round(la * 40), round(lo * 40)), (la, lo))
    def area(self, a):
        t = a.tags
        z = t.get('boundary') == 'limited_traffic_zone'; com = t.get('boundary') == 'administrative' and t.get('admin_level') == '8' and 'name' in t
        k = None if z or com else tipo(t)
        if not (z or com or k): return
        try: g = shapely.wkb.loads(wkb.create_multipolygon(a), hex=True)
        except Exception: return
        if com: comuni.append((t.get('name:it') or t['name'], g.simplify(0.0003)))
        elif z:
            for p in g.geoms:
                q = p.simplify(0.00005).exterior
                if len(q.coords) <= 400: ztl.append((*q.bounds, ','.join(f'{x:.6f},{y:.6f}' for x, y in q.coords)))
        else:
            nome = t.get('name:it') or t.get('name') or t.get('brand') or k[2]
            if nome: c = g.representative_point(); voci.append((nome, k[0], k[1], c.y, c.x))

Lettore().apply_file(SRC, locations=True, idx=f'sparse_file_array,{OUT}.nodi')
os.path.exists(OUT + '.nodi') and os.remove(OUT + '.nodi')
albero = STRtree([g for _, g in comuni]) if comuni else None
def comune(la, lo):
    if not albero: return ''
    p = shapely.Point(lo, la)
    for i in albero.query(p):
        if comuni[i][1].contains(p): return comuni[i][0]
    return ''

if os.path.exists(OUT): os.remove(OUT)
db = sqlite3.connect(OUT)
db.executescript('''PRAGMA page_size=4096; PRAGMA journal_mode=OFF;
CREATE TABLE luoghi(id INTEGER PRIMARY KEY, nome TEXT, dove TEXT, tipo TEXT, lat REAL, lon REAL, peso INTEGER);
CREATE VIRTUAL TABLE cerca USING fts4(testo, tokenize=simple);
CREATE TABLE autovelox(lat REAL, lon REAL);
CREATE TABLE ztl(ovest REAL, sud REAL, est REAL, nord REAL, poligono TEXT);''')
righe, visti = [], set()
for nome, k, peso, la, lo in voci:
    c = comune(la, lo); righe.append((nome, '' if c == nome else c, k, round(la, 6), round(lo, 6), peso))
for (nome, _, _), (la, lo) in vie.items():
    c = comune(la, lo)
    if c and (nome, c) in visti: continue
    visti.add((nome, c)); righe.append((nome, c, 'via', round(la, 6), round(lo, 6), 28))
for i, r in enumerate(righe, 1):
    db.execute('INSERT INTO luoghi VALUES(?,?,?,?,?,?,?)', (i, *r)); db.execute('INSERT INTO cerca(docid,testo) VALUES(?,?)', (i, piatto(r[0] + ' ' + r[1])))
db.executemany('INSERT INTO autovelox VALUES(?,?)', velox); db.executemany('INSERT INTO ztl VALUES(?,?,?,?,?)', ztl)
db.executescript("CREATE INDEX i_tipo ON luoghi(tipo,lat); CREATE INDEX i_velox ON autovelox(lat); INSERT INTO cerca(cerca) VALUES('optimize');")
db.commit(); db.execute('VACUUM'); db.close()
print(f'{len(righe)} luoghi e vie, {len(comuni)} comuni, {len(velox)} autovelox, {len(ztl)} aree ZTL, {os.path.getsize(OUT) / 1e6:.1f} MB')
