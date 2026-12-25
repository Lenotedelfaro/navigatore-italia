"""Crea la griglia dei comuni usata dalle statistiche: in che comune si trova un punto, senza rete.

Uso: python comuni.py limits_IT_municipalities.geojson comuni.json
Confini: ISTAT tramite openpolis/geojson-italy (CC BY 4.0). Abitanti: matteocontrini/comuni-json.
Celle di 0,005 x 0,006 gradi (circa 500 metri), una riga per volta: coppie (comune, quante celle) in varint.
"""
import json, pathlib, struct, sys
from PIL import Image, ImageDraw
S, N, W, E, DY, DX = 35.4, 47.2, 6.6, 18.6, .005, .006
R, C = round((N - S) / DY), round((E - W) / DX)
geo = json.load(open(sys.argv[1]))['features']; pop = {int(c['codice']): c['popolazione'] for c in json.load(open(sys.argv[2]))}; per_nome = {c['nome'].lower(): c['popolazione'] for c in json.load(open(sys.argv[2]))}
CAPOLUOGHI = {'Aosta', 'Verbania', 'Urbino', 'Forlì', 'Cesena', 'Massa', 'Carrara', 'Monza', 'Reggio Calabria', 'Reggio di Calabria', "Reggio nell'Emilia", 'Bolzano', 'Pesaro'}
im = Image.new('I', (C, R), 0); d = ImageDraw.Draw(im); nomi = []
px = lambda q: [((x - W) / DX, (y - S) / DY) for x, y in q]
def area(q): return abs(sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(q, q[1:])))
geo = [f for f in geo if f['geometry']]
geo.sort(key=lambda f: -max(area(p[0]) for p in (f['geometry']['coordinates'] if f['geometry']['type'] == 'MultiPolygon' else [f['geometry']['coordinates']])))  # i piccoli per ultimi, così non spariscono
for f in geo:
    p = f['properties']; n = p['name'].split('/')[0]; ab = pop.get(p['com_istat_code_num']) or per_nome.get(n.lower(), 0)
    nomi.append([n, p['prov_acr'], 1 if ab >= 50000 or n == p['prov_name'].split('/')[0] or n in CAPOLUOGHI else 0]); i = len(nomi)
    g = f['geometry']; polys = g['coordinates'] if g['type'] == 'MultiPolygon' else [g['coordinates']]
    for q in polys:
        prima = im.copy() if len(q) > 1 else None
        d.polygon(px(q[0]), fill=i)
        for h in q[1:]:
            m = Image.new('1', (C, R)); ImageDraw.Draw(m).polygon(px(h), fill=1); im.paste(prima, mask=m); d = ImageDraw.Draw(im)
v = list(im.get_flattened_data() if hasattr(im, 'get_flattened_data') else im.getdata()); o = bytearray(struct.pack('<ii', R, C))
def vi(x):
    while x >= 128: o.append(x & 127 | 128); x >>= 7
    o.append(x)
for r in range(R):
    riga = v[r * C:(r + 1) * C]; k = 0
    while k < C:
        j = k
        while j < C and riga[j] == riga[k]: j += 1
        vi(riga[k]); vi(j - k); k = j
A = pathlib.Path(__file__).parent.parent / 'app/src/main/assets/comuni'; A.mkdir(exist_ok=True)
(A / 'griglia.bin').write_bytes(o); (A / 'nomi.json').write_text(json.dumps(nomi, ensure_ascii=False, separators=(',', ':')))
usati = set(v); print(len(nomi), 'comuni,', sum(n[2] for n in nomi), 'città,', len(nomi) + 1 - len(usati), 'senza celle,', len(o), 'byte')
for n, la, lo in (('Bologna', 44.4949, 11.3426), ('Roma', 41.9, 12.48), ('San Marino', 43.94, 12.45), ('Capri', 40.55, 14.24), ('Cagliari', 39.22, 9.12), ('Aosta', 45.737, 7.32), ('Sasso Marconi', 44.397, 11.25)):
    x = v[int((la - S) / DY) * C + int((lo - W) / DX)]; print(n, '->', nomi[x - 1] if x else None)
