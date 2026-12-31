"""Elenco delle auto con i consumi ufficiali, per il profilo del veicolo: consumi.py USCITA.json.gz
Fonti, tutte aperte: ADEME, Francia, 2001-2015 e auto in vendita oggi (Licence Ouverte); RDW, registro olandese dei veicoli, dal 2013 (CC0).
Si tengono solo dati pubblicati: marca, versione, potenza, cambio, consumo in città, fuori e misto."""
import collections, concurrent.futures as cf, csv, gzip, io, json, os, re, statistics, subprocess, sys, tempfile, time, unicodedata, urllib.parse, urllib.request
CHI = {'User-Agent': 'consumi-auto'}
def apri(u, t=90, n=4):
    for i in range(n):
        try: return urllib.request.urlopen(urllib.request.Request(u, headers=CHI), timeout=t).read()
        except Exception as e:
            if getattr(e, 'code', 0) in (400, 404): print('risposta', e.read()[:200], flush=True)
            if i == n - 1 or getattr(e, 'code', 0) in (400, 404): raise
            time.sleep(3 * (i + 1))
def liscio(s): return re.sub(r'[^a-z0-9]+', '_', unicodedata.normalize('NFD', str(s)).encode('ascii', 'ignore').decode().lower()).strip('_')
def num(x):
    try: v = round(float(str(x).strip().replace(',', '.')), 1); return v if v > 0 else 0
    except ValueError: return 0
righe = []  # marca, versione, alimentazione, kW, cambio, città, fuori, misto, kWh, metodo (n vecchio, w nuovo), anno
FAM = {'B': 0, 'D': 1, 'G': 2, 'M': 3, 'HB': 4, 'HD': 5, 'P': 6, 'E': 7}  # benzina, diesel, gpl, metano, ibrida benzina, ibrida diesel, ibrida con la spina, elettrica
# --- ADEME 2001-2015 ---
COL = {'marca': 'lib_mrq_doss lib_mrq marque marques lib_mrq_utac', 'fam': 'lib_mod_doss lib_mod modele_dossier', 'vers': 'dscom modele_version modeles_versions designation_commerciale description_commerciale version modele', 'carb': 'energ typ_cbr carburant carb energie cod_cbr', 'ibr': 'hybride', 'kw': 'puiss_max puissance_reelle puissance_maximale_kw puissance_maximale puissance_max puiss', 'camb': 'typ_boite_nb_rapp bv boite_de_vitesse boite', 'urb': 'conso_urb_93 conso_urb urb consommation_urbaine_l_100km consommation_urbaine urbain', 'ext': 'conso_exurb ex_urb conso_ex_urb consommation_extra_urbaine_l_100km extra_urbain extra_urb', 'mix': 'conso_mixte mixte consommation_mixte_l_100km'}
FR = {'ES': 'B', 'GO': 'D', 'GL': 'D', 'GP': 'G', 'GP/ES': 'G', 'ES/GP': 'G', 'EG': 'G', 'GN': 'M', 'GN/ES': 'M', 'ES/GN': 'M', 'EN': 'M', 'EH': 'HB', 'EE': 'P', 'GH': 'HD'}
def fogli(n, b):
    if b[:2] == b'\xd0\xcf':
        import xlrd
        w = xlrd.open_workbook(file_contents=b, on_demand=True)
        for s in w.sheets(): yield [s.row_values(i) for i in range(s.nrows)]
    else: t = b.decode('latin-1').replace('\x00', ''); yield list(csv.reader(io.StringIO(t), delimiter=max(';,\t', key=t[:3000].count)))
def ademe():
    d = json.loads(apri('https://www.data.gouv.fr/api/1/datasets/53ba4c07a3a729219b7bead3/')); fatti = set(); tutti = [r for r in d['resources'] if re.match(r'\[20\d\d\]', r['title'])]
    def uno(r):
        with tempfile.TemporaryDirectory() as t:
            open(t + '/a', 'wb').write(apri(r['url'])); subprocess.run(['7z', 'x', '-y', '-o' + t + '/x', t + '/a'], check=True, capture_output=True)
            return int(r['title'][1:5]), [(f, open(os.path.join(b, f), 'rb').read()) for b, _, ff in os.walk(t + '/x') for f in ff if f.lower().endswith(('.xls', '.csv', '.txt'))]
    with cf.ThreadPoolExecutor(5) as x: pacchi = list(x.map(uno, tutti))
    for anno, ff in pacchi:
        if anno in fatti: continue
        fatti.add(anno); n = 0
        for f, b in ff:
            for l in fogli(f, b):
                c = None
                for k in range(min(4, len(l))):
                    h = [liscio(v) for v in l[k]]; e = {a: next((h.index(v) for v in s.split() if v in h), None) for a, s in COL.items()}
                    if e['marca'] is not None and e['mix'] is not None: c = e; l = l[k + 1:]; break
                if c is None and l and len(l[0]) >= 11 and num(l[0][10]): c = dict(marca=0, fam=None, vers=1, carb=4, ibr=None, kw=6, camb=7, urb=8, ext=9, mix=10)  # il 2006 non ha titoli
                if c is None: continue
                for x in l:
                    v = lambda a: '' if c[a] is None or c[a] >= len(x) else re.sub(r'\s+', ' ', str(x[c[a]] or '')).strip()
                    k = FR.get(v('carb').upper()); m = num(v('mix'))
                    if not k or not v('marca') or not .8 < m < 40: continue
                    if v('ibr').lower() == 'oui' and k in 'BD': k = 'HB' if k == 'B' else 'HD'
                    s = v('vers') or v('fam'); q = v('fam')
                    if q and q.split()[0].lower() not in s.lower(): s = q + ' ' + s
                    righe.append((v('marca'), s, k, round(num(v('kw'))), v('camb'), num(v('urb')), num(v('ext')), m, 0, 'n', anno)); n += 1
        print('ADEME', anno, n, [(f, [liscio(v) for v in next(iter(fogli(f, b)))[0]][:20]) for f, b in ff] if not n else '', flush=True)
def nuove():
    t = apri('https://data.ademe.fr/data-fair/api/v1/datasets/ademe-car-labelling/raw').decode('utf-8-sig'); l = list(csv.DictReader(io.StringIO(t), delimiter=max(';,\t', key=t[:2000].count))); n = 0; anno = time.localtime().tm_year; car = collections.Counter()
    ripara = lambda s: s.encode('cp1252', 'ignore').decode('utf-8', 'ignore') if 'Ã' in s else s
    for x in l:
        x = {liscio(k): (v or '').strip() for k, v in x.items() if k}; e = x.get('energie', '').upper(); car[e] += 1
        k = 'E' if e.startswith('ELECTRIC') else 'P' if ' HR' in e else ('HD' if 'GAZ' in e else 'HB') if 'ELEC' in e else 'G' if 'G.P.L' in e or 'GPL' in e else 'M' if 'GNV' in e or 'NATUREL' in e else 'D' if e.startswith(('GAZOLE', 'GO')) else 'B' if e.startswith(('ESSENCE', 'ESS')) else None
        me = lambda s: round((num(x.get(s + '_min')) + num(x.get(s + '_max'))) / 2, 1) if num(x.get(s + '_min')) and num(x.get(s + '_max')) else num(x.get(s + '_max')) or num(x.get(s + '_min'))
        ba, mo, al, ta, mi, el = (me('conso_' + s) for s in ('basse_vitesse', 'moyenne_vitesse', 'haute_vitesse', 't_haute_vitesse', 'vitesse_mixte', 'elec'))
        if not k or (k == 'E' and not el) or (k != 'E' and not .3 < mi < 40): continue
        s = ripara(x.get('description_commerciale') or x.get('modele', '')); q = x.get('modele', '')
        if q and q.split()[0].lower() not in s.lower(): s = q + ' ' + s
        t = x.get('type_de_boite', '').upper(); righe.append((x['marque'], s, k, round(num(x.get('puissance_maximale')) or num(x.get('puissance_nominale_electrique'))), ('M' if t.startswith('MEC') else 'A') + (x.get('nombre_rapports') or ''), round((ba + mo) / 2, 1), round((mo + al) / 2, 1), mi, round(el / 10, 1), 'w' if not ta else ('w', ta), anno)); n += 1
    print('ADEME oggi', n, dict(car), flush=True)
# --- RDW: una targa per ogni versione con almeno 12 auto, poi i consumi di quella targa ---
V, F = 'https://opendata.rdw.nl/resource/m9d7-ebf2.json?', 'https://opendata.rdw.nl/resource/8ys7-d773.json?'
MARCHE = 'ABARTH,ALFA ROMEO,ALPINE,AUDI,BMW,BYD,CHEVROLET,CITROEN,CUPRA,DACIA,DS,FIAT,FORD,HONDA,HYUNDAI,INFINITI,JAGUAR,JEEP,KIA,LANCIA,LAND ROVER,LEXUS,LYNK&CO,MASERATI,MAZDA,MERCEDES-BENZ,MG,MINI,MITSUBISHI,NISSAN,OPEL,PEUGEOT,POLESTAR,PORSCHE,RENAULT,SEAT,SKODA,SMART,SSANGYONG,SUBARU,SUZUKI,TESLA,TOYOTA,VOLKSWAGEN,VOLVO'.split(',')
NL = {'Benzine': 'B', 'Diesel': 'D', 'LPG': 'G', 'CNG': 'M', 'Elektriciteit': 'E', 'Alcohol': 'B'}
def rdw():
    def marca(m):
        q = f"SELECT handelsbenaming AS h, variant AS v, cilinderinhoud AS c, date_extract_y(datum_eerste_toelating_dt) AS a, min(kenteken) AS k, count(*) AS n WHERE voertuigsoort='Personenauto' AND merk='{m}' AND datum_eerste_toelating_dt >= '2013-01-01' GROUP BY h, v, c, a HAVING count(*) >= 12 ORDER BY n DESC LIMIT 6000"
        return m, json.loads(apri(V + urllib.parse.urlencode({'$query': q}), 120))
    with cf.ThreadPoolExecutor(4) as x: g = dict(x.map(marca, MARCHE))
    print('RDW versioni', {m: len(l) for m, l in g.items()}, flush=True); chiavi = [y['k'] for l in g.values() for y in l]; car = collections.defaultdict(list)
    def blocco(l): return json.loads(apri(F + urllib.parse.urlencode({'$where': 'kenteken in(' + ','.join(f"'{k}'" for k in l) + ')', '$limit': 5000}), 120))
    with cf.ThreadPoolExecutor(5) as x:
        for r in x.map(blocco, [chiavi[i:i + 250] for i in range(0, len(chiavi), 250)]):
            for y in r: car[y['kenteken']].append(y)
    n = 0; scarti = collections.Counter()
    for m, l in g.items():
        for y in l:
            f = car.get(y['k'], []); e = {NL.get(z.get('brandstof_omschrijving'), '?'): z for z in f}; t = next((k for k in 'GMDB' if k in e), None)
            if t is None and 'E' in e:
                z = e['E']; w = num(z.get('elektrisch_verbruik_enkel_elektrisch_wltp')) / 10
                if not 9 < w < 40: scarti['elettrica senza consumo'] += 1; continue
                righe.append((m, y['h'], 'E', round(num(z.get('nettomaximumvermogen')) or num(z.get('netto_max_vermogen_elektrisch'))), '', 0, 0, 0, round(w, 1), 'w', int(y['a']))); n += 1; continue
            if t is None: scarti['senza carburante'] += 1; continue
            z = e[t]; h = (z.get('klasse_hybride_elektrisch_voertuig') or e.get('E', {}).get('klasse_hybride_elektrisch_voertuig') or ''); k = t if 'E' not in e and not h else 'P' if h.startswith('OVC') else {'B': 'HB', 'D': 'HD'}.get(t, t)
            w = num(z.get('brandstof_verbruik_gecombineerd_wltp')) or num(z.get('brandstof_verbruik_gewogen_gecombineerd_wltp')); v = num(z.get('brandstofverbruik_gecombineerd')); el = num(e.get('E', {}).get('elektrisch_verbruik_extern_opladen_wltp')) / 10
            if not .8 < (w or v) < 40: scarti['senza consumo'] += 1; continue
            cc = f"{num(y.get('c')) / 1000:.1f}"; s = y['h'] if re.search(r'\d[.,]\d', y['h']) or cc == '0.0' else f"{y['h']} {cc}"
            righe.append((m, s, k, round(num(z.get('nettomaximumvermogen'))), '', 0, 0, *((w, round(el, 1), 'w') if w else (v, 0, 'n')), int(y['a']))); n += 1
    print('RDW', n, dict(scarti), sorted({k for l in list(car.values())[:4000] for y in l for k in y}), flush=True)
# --- una riga per versione ---
NOMI = {'B.M.W.': 'BMW', 'BMW I': 'BMW', 'KIA': 'Kia', 'M.G.': 'MG', 'LAMBORGHIN': 'Lamborghini', 'ROLLS ROYC': 'Rolls-Royce', 'MERCEDES AMG': 'Mercedes', 'JAGUAR LAND ROVER LIMITED': 'Land Rover', 'LADA-VAZ': 'Lada', 'LTI VEHICLES': 'LTI', 'FORD-CNG-TECHNIK': 'Ford', 'RENAULT TECH': 'Renault', 'SSANGYONG': 'SsangYong', 'DIJEAU CARROSSIER': 'Dangel', 'ALFA-ROMEO': 'Alfa Romeo', 'ALFA ROMEO': 'Alfa Romeo', 'BMW': 'BMW', 'MG': 'MG', 'DS': 'DS', 'BYD': 'BYD', 'MCC': 'Smart', 'MERCEDES': 'Mercedes', 'MERCEDES-BENZ': 'Mercedes', 'MERCEDES BENZ': 'Mercedes', 'LYNK&CO': 'Lynk & Co', 'KIA MOTORS': 'Kia', 'ROLLS-ROYCE': 'Rolls-Royce', 'ROLLS ROYCE': 'Rolls-Royce', 'QUATTRO': 'Audi', 'BMW ALPINA': 'Alpina', 'SMART': 'Smart', 'CITROEN': 'Citroën', 'CITROËN': 'Citroën', 'SKODA': 'Škoda'}
MAI = {'CRDI': 'CRDi', 'TDI': 'TDI', 'JTD': 'JTD', 'JTDM': 'JTDm', 'HDI': 'HDi', 'BLUEHDI': 'BlueHDi', 'DCI': 'dCi', 'CDTI': 'CDTi', 'TDCI': 'TDCi', 'ECOBOOST': 'EcoBoost', 'MULTIJET': 'MultiJet', 'MPI': 'MPI', 'TSI': 'TSI', 'TFSI': 'TFSI', 'FSI': 'FSI', 'GDI': 'GDi', 'I-VTEC': 'i-VTEC', 'E-HYBRID': 'e-Hybrid', 'E-TRON': 'e-tron', 'PLUG-IN': 'Plug-in'}
def bello(s): # le parole lunghe tutte maiuscole diventano leggibili, le sigle restano
    o = []
    for p in s.split():
        u = p.upper().strip('(),'); o.append(p.replace(p.strip('(),'), MAI[u]) if u in MAI else p.capitalize() if p.isupper() and len(re.sub(r'[^A-Z]', '', p)) >= 4 and not re.search(r'\d', p) else p)
    return ' '.join(o)
# gli archivi francesi descrivono anche ruote, cambio e colori: si toglie quello che non serve a riconoscere l'auto e si traduce il resto
VIA = re.compile(r"\s*[\[(]?\b(avec|jantes?|roues?|pneus?|bo[iî]tes?|ch[aâ]ssis|norme|ptac|masse|hors|sans|empat\w*|syst[eè]me|toit|si[eè]ges?|puis|suralim\w*|capacit[eé]|taux|type ?mine|cee|a\+?\+? ?label|clim\w*|version|moteur|rapports?)\b.*$", re.I)
IT = [(r'^(nouvelle?s?|nouveau|new|nuova)\s+', ''), (r'\b(nouvelle|nouveau)\b', ''), (r'\bberline\b', 'Berlina'), (r'\bbreak\b', 'SW'), (r'\bstation wagon\b', 'SW'), (r'\bcoupe\b', 'Coupé'), (r'\bcoccinelle\b', 'Maggiolino'), (r'\bessence\b', 'benzina'), (r'\b[eé]lectrique\b', 'elettrica'), (r'\bhybride rechargeable\b', 'plug-in'), (r'\bhybride\b', 'ibrida'), (r'\b([35]) ?p(ortes?)?\b', r'\1 porte'), (r'\bcourte?\b', 'corto'), (r'\blongue?\b', 'lungo'), (r'\bmoyen(ne)?\b', 'medio'), (r'\bsur[eé]lev[eé]e?\b', 'rialzato'), (r'\bmixte\b', 'misto'), (r'\bconfort\b', 'Comfort'), (r'\bx ?drive\b', 'xDrive'), (r'\bs ?drive\b', 'sDrive'), (r'\b4 ?matic\b', '4MATIC'), (r'\bs[eé]rie\b', 'Serie'), (r'\bm[eé]gane\b', 'Mégane'), (r'\bsc[eé]nic\b', 'Scénic'), (r"\s*\b1\d ?(''|\"|pouces?)", '')]
def italiana(s):
    s = VIA.sub('', s) or s
    for a, b in IT: s = re.sub(a, b, s, flags=re.I)
    if s.count('(') > s.count(')'): s = s[:s.rindex('(')]
    return re.sub(r'\s+', ' ', s).strip(' -,;/([')
def pulita(marca, s):
    s = re.sub(r'\s+', ' ', s).strip(' -,'); u = marca.upper()
    for a in (u, u.replace('-', ' '), u.split('-')[0], u.split()[0]):
        if s.upper().startswith(a + ' '): s = s[len(a) + 1:]; break
    s = re.sub(r'\b(BVM|BVA|BVR|BVAS|BVMP|EAT)\s?-?\d?\b|\(\s*\d+\s*ch\s*\)|\b\d+\s*(ch|cv)\b|\bPLACES?\b|\b\dPL\b|\bE[56]\b|\bEURO ?\d\b', '', s, flags=re.I); s = re.sub(r'(\d[.,]\d)\s?[Ll]\b', r'\1', s); return bello(italiana(re.sub(r'\s+', ' ', s).strip(' -,;/()')))[:60].strip(' -,;/([')
def cambio(c): c = str(c).upper().replace(' ', '').replace('.0', ''); return 'M' + re.sub(r'\D', '', c) if c.startswith('M') else 'A' + re.sub(r'\D', '', c).lstrip('0') if c[:1] in 'ADSV' and c else ''
def unisci():
    g = collections.defaultdict(list)
    for m, s, k, kw, cb, u, e, x, el, me, a in righe:
        m = re.sub(r'\s+', ' ', m.upper()).strip(); n = NOMI.get(m) or bello(m); s = pulita(m, s); w = me if isinstance(me, str) else 'w'; ta = 0 if isinstance(me, str) else me[1]
        if s and not re.search(r'corbillard|ambulance', s, re.I): g[(n, s, k, kw, cambio(cb), w)].append((u, e, x, el, ta, a))
    # versioni quasi uguali: una riga sola per gli stessi consumi, al decimo più vicino
    o = []
    for (n, s, k, kw, cb, w), l in g.items():
        grup = []
        for t in sorted(l, key=lambda t: t[2] or t[3]):
            c = next((q for q in grup if abs(q[0][2] - t[2]) <= .35 and abs(q[0][3] - t[3]) <= 1), None)
            if c: c.append(t)
            else: grup.append([t])
        for q in grup:
            md = lambda i: round(statistics.median([t[i] for t in q if t[i]] or [0]), 1); o.append([n, s, FAM[k], kw, cb, md(0), md(1), md(2), md(3), md(4), 1 if w == 'w' else 0, min(t[5] for t in q), max(t[5] for t in q)])
    return sorted(o)
if __name__ == '__main__':
    for f in (ademe, nuove, rdw):
        try: f()
        except Exception as e: print('KO', f.__name__, repr(e)[:300], flush=True); raise
    o = unisci(); marche = sorted({x[0] for x in o}); ix = {m: i for i, m in enumerate(marche)}
    j = {'v': 1, 'quando': time.strftime('%Y-%m-%d'), 'fonti': 'ADEME (Licence Ouverte), RDW (CC0)', 'campi': 'marca versione alimentazione kW cambio citta fuori misto kWh autostrada nuovo da a', 'marche': marche, 'auto': [[ix[x[0]], *x[1:]] for x in o]}
    b = json.dumps(j, ensure_ascii=False, separators=(',', ':')).encode(); assert len(o) > 15000 and len(marche) > 35; open(sys.argv[1], 'wb').write(gzip.compress(b, 9, mtime=0))
    print('versioni', len(o), 'marche', len(marche), marche, 'byte', len(b), os.path.getsize(sys.argv[1])); print(collections.Counter(x[2] for x in o), collections.Counter(x[11] for x in o))
    for m, p, a in (('Renault', 'Clio', 2006), ('Volkswagen', 'Golf', 2017), ('Fiat', 'Panda', 2019), ('Tesla', 'Model 3', 2021), ('Toyota', 'Yaris', 2021)):
        l = [x for x in o if x[0] == m and p.lower() in x[1].lower() and x[11] - 1 <= a <= x[12] + 1]; print('==', m, p, a, len(l)); [print('  ', x[1:]) for x in l[:7]]
