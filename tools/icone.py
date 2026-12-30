"""Crea il foglio delle icone della mappa (1x e 2x)."""
import cairosvg, io, json, pathlib
from PIL import Image
OUT = pathlib.Path(__file__).parent.parent / 'app/src/main/assets/sprite'
OUT.mkdir(parents=True, exist_ok=True)
def tondo(col, g): return f'<rect x="1" y="1" width="24" height="24" rx="7" fill="{col}" stroke="#fff" stroke-width="2"/>{g}'
W = 'fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"'
targa = lambda c: f'<rect x=".75" y=".75" width="24.500" height="18.500" rx="4.500" fill="{c}"/><rect x="2" y="2" width="22" height="16" rx="3.300" fill="none" stroke="#fff" stroke-width="1.200"/>'
I = {
 'targa-verde': (26, 20, targa('#00703c')), 'targa-blu': (26, 20, targa('#0b4ea2')),
 'carburante': (26, 26, tondo('#c2570c', f'<path d="M8 19V8.500A1.500 1.500 0 0 1 9.500 7h4A1.500 1.500 0 0 1 15 8.500V19M7 19h9M8 12h7M15 11.500h1.500a1.500 1.500 0 0 1 1.500 1.500v2.500a1 1 0 0 0 2 0V10l-2-2" {W}/>')),
 'ospedale': (26, 26, tondo('#c8171e', f'<path d="M9 7.500v11M17 7.500v11M9 13h8" {W}/>')),
 'stazione': (26, 26, tondo('#39597a', f'<rect x="8.500" y="6.500" width="9" height="10" rx="2.500" {W}/><path d="M9 12h8M9.500 19.500l1.500-2.500M16.500 19.500L15 17" {W}/>')),
 'farmacia': (26, 26, tondo('#00803f', f'<path d="M13 7.500v11M7.500 13h11" {W}/>')),
 'parcheggio': (26, 26, tondo('#0b4ea2', f'<path d="M10 19V7.500h4a3.200 3.200 0 0 1 0 6.500h-4" {W}/>')),
 'pizzeria': (26, 26, tondo('#b3261e', f'<path d="M6.500 9.500c4-3 9-3 13 0L13 20z" {W}/><path d="M11.500 11.500v.1M14.500 11.800v.1M13 15v.1" {W}/>')),
 'commerciale': (26, 26, tondo('#7a3fa0', f'<path d="M7.500 10h11l-.8 9H8.300zM10.200 12V9a2.800 2.800 0 0 1 5.600 0v3" {W}/>')),
 'autobus': (26, 26, tondo('#1f7ab5', f'<rect x="7.500" y="6.800" width="11" height="10" rx="2" {W}/><path d="M7.500 12.300h11M9.500 17v2M16.500 17v2" {W}/>')),
 'bar': (26, 26, tondo('#6b4226', f'<path d="M7.500 10.500h8.500v5a3 3 0 0 1-3 3h-2.500a3 3 0 0 1-3-3zM16 11.700h1.300a2 2 0 0 1 0 4H16M10.200 7.800v-.9M13.300 7.800v-.9" {W}/>')),
 'negozio': (26, 26, tondo('#a0326f', f'<path d="M7.500 7.500h11l1.300 4H6.200zM7.800 12v7h10.400v-7M11.500 19v-4h3v4" {W}/>')),
 'tabacchi': (26, 26, tondo('#1d2b3a', f'<path d="M8 8.500h10M13 8.500v10.500" fill="none" stroke="#fff" stroke-width="3" stroke-linecap="round"/>')),
 'autovelox': (30, 30, f'<circle cx="15" cy="15" r="13.500" fill="#fff" stroke="#c8171e" stroke-width="3"/><path d="M7.500 12.500h9v6h-9zM16.500 14.500l5-2.200v6.400l-5-2.200" fill="#14202b" stroke="#14202b" stroke-width="1.200" stroke-linejoin="round"/>'),
 'farmacia-accesa': (34, 34, '<path d="M12 3h10v9h9v10h-9v9H12v-9H3V12h9z" fill="#00d062" stroke="#eafff2" stroke-width="2.400" stroke-linejoin="round"/><path d="M15 6.500h4v8.500h8.500v4H19v8.500h-4V19H6.500v-4H15z" fill="#b9ffd6"/>'),
 'velox-mobile': (34, 34, '<circle cx="17" cy="17" r="15.500" fill="#c8171e" stroke="#fff" stroke-width="2.500"/><path d="M8 13.500h10.500v7H8zM18.500 16l6-2.600v7.200l-6-2.600M12 20.500l-2.500 6M14.500 20.500l2.500 6" fill="#fff" stroke="#fff" stroke-width="1.600" stroke-linejoin="round" stroke-linecap="round"/>'),
 'coda': (30, 28, '<path d="M15 3l12.500 22h-25z" fill="#fff" stroke="#c8171e" stroke-width="3" stroke-linejoin="round"/><path d="M15 11v6.500M15 21v.2" stroke="#14202b" stroke-width="2.600" stroke-linecap="round"/>'),
 'arrivo': (36, 46, '<path d="M18 44C8 31 3 25 3 17.500a15 15 0 0 1 30 0C33 25 28 31 18 44z" fill="#c8171e" stroke="#fff" stroke-width="2.500"/><circle cx="18" cy="17.500" r="5.500" fill="#fff"/>'),
 'sosta': (36, 46, '<path d="M18 44C8 31 3 25 3 17.500a15 15 0 0 1 30 0C33 25 28 31 18 44z" fill="#0b4ea2" stroke="#fff" stroke-width="2.500"/><path d="M14 25V10.500h5a4.200 4.200 0 0 1 0 8.400h-5" fill="none" stroke="#fff" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>'),
 # punti di interesse della 2.4. Il semaforo è sempre bianco e grigio: della luce non si sa niente
 'ps': (26, 26, '<rect x="1" y="1" width="24" height="24" rx="7" fill="#fff" stroke="#c8171e" stroke-width="2"/><path d="M13 8v10M8 13h10" fill="none" stroke="#c8171e" stroke-width="4.200" stroke-linecap="round"/>'),
 'ricarica': (26, 26, tondo('#00798c', '<path d="M14.500 6.500L8.500 14h4l-1 5.500 6-7.500h-4z" fill="#fff" stroke="#fff" stroke-width="1.400" stroke-linejoin="round"/>')),
 'semaforo': (26, 26, tondo('#2b3540', f'<path d="M11.500 5.800h3a2 2 0 0 1 2 2v10.400a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2V7.800a2 2 0 0 1 2-2zM13 9.300v.01M13 13v.01M13 16.700v.01" {W}/>')),
 'area': (26, 26, tondo('#124e57', f'<path d="M6.500 9.500h13M8.500 9.500V19M17.500 9.500V19M11 19v-4.500h4V19" {W}/>')),
 'ristorante': (26, 26, tondo('#94690a', f'<path d="M8 7v4a2 2 0 0 0 4 0V7M10 7v12.500M17.500 19.500V7c-2 1-2.600 3.800-2.600 6.200h2.600" {W}/>')),
 'supermercato': (26, 26, tondo('#547000', f'<path d="M6.500 8h2l1.600 7.500h7.200L19 10H9M11 18.800v.01M16.300 18.800v.01" {W}/>')),
 'bancomat': (26, 26, tondo('#465aa5', f'<path d="M17 9a4.800 4.800 0 1 0 0 8M7 11.700h7M7 14.300h6.500" {W}/>')),
 'posta': (26, 26, tondo('#ffd21f', '<path d="M7 9h12v8.500H7zM7 9.500l6 4.500 6-4.500" fill="none" stroke="#14202b" stroke-width="1.900" stroke-linecap="round" stroke-linejoin="round"/>')),
 'chiesa': (26, 26, tondo('#6d5a86', f'<path d="M13 5.500v4M11.200 7h3.600M8 19.500v-6l5-4 5 4v6zM13 19.500v-3" {W}/>')),
 'intesa': (26, 26, tondo('#00713d', '<path d="M6.500 11L13 6.500 19.500 11zM8.500 11v6M13 11v6M17.500 11v6M6.500 19h13" fill="none" stroke="#fff" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"/>')),
 'inpost': (26, 26, tondo('#ffcd00', '<path d="M7.500 11.500v6M7.500 8v.01M12 17.500v-6M12 14.300a3 3 0 0 1 6 0v3.200" fill="none" stroke="#14202b" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>')),
 'ups': (26, 26, tondo('#4b2a14', '<path d="M5 9v5.500a2 2 0 0 0 4 0V9M11.300 17V9h2a2.200 2.200 0 0 1 0 4.500h-2M21 10.300c-.4-.8-1.100-1.200-1.900-1.200-1.100 0-1.900.7-1.900 1.800 0 2.500 4 1.700 4 4.200 0 1.200-.9 1.900-2.100 1.900-1 0-1.800-.5-2.100-1.300" fill="none" stroke="#ffc52e" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>')),
 'gls': (26, 26, tondo('#061ab1', '<path d="M9 10.400A2.400 2.400 0 0 0 4.600 11.600v2.700a2.300 2.300 0 0 0 4.600 0V13.300H7.400M11.800 9v8h3.200M21 10.300c-.4-.8-1.100-1.200-1.900-1.200-1.100 0-1.900.7-1.900 1.800 0 2.500 4 1.700 4 4.200 0 1.200-.9 1.900-2.100 1.900-1 0-1.800-.5-2.100-1.300" fill="none" stroke="#ffd100" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>')),
 'brt': (26, 26, tondo('#c4002b', '<path d="M4.800 17V9h2.100a1.900 1.900 0 0 1 0 3.800H4.800M6.900 12.800h.4a2.100 2.100 0 0 1 0 4.200H4.800M11.500 17V9h2a2.100 2.100 0 0 1 0 4.200h-2M13.500 13.200L15.500 17M17 9h4.600M19.300 9v8" fill="none" stroke="#fff" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>')),
 'tappa': (36, 46, '<path d="M18 44C8 31 3 25 3 17.500a15 15 0 0 1 30 0C33 25 28 31 18 44z" fill="#e07b00" stroke="#fff" stroke-width="2.500"/><path d="M14 11.500v12M22 11.500v12" fill="none" stroke="#fff" stroke-width="4" stroke-linecap="round"/>'),
 'cerchio': (22, 22, '<circle cx="11" cy="11" r="9.500" fill="#14202b" stroke="#fff" stroke-width="2"/>'),
 'scelto': (38, 38, '<rect x="3" y="3" width="32" height="32" rx="11" fill="none" stroke="#ff9f1c" stroke-width="4.500"/>'),
}
for r in (1, 2):
    x = 0; meta = {}; sheet = Image.new('RGBA', (1120 * r, 48 * r))
    for n, (w, h, g) in I.items():
        png = cairosvg.svg2png(f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">{g}</svg>'.encode(), output_width=w * r, output_height=h * r)
        sheet.paste(Image.open(io.BytesIO(png)), (x * r, 0))
        meta[n] = dict(x=x * r, y=0, width=w * r, height=h * r, pixelRatio=r)
        if n.startswith('targa'): meta[n].update(stretchX=[[6 * r, 20 * r]], stretchY=[[6 * r, 14 * r]], content=[4 * r, 3 * r, 22 * r, 17 * r])
        x += w + 2
    s = '' if r == 1 else '@2x'
    sheet.save(OUT / f'icone{s}.png'); (OUT / f'icone{s}.json').write_text(json.dumps(meta))
print(x)

# --- facciate per la vista da strada: un'immagine per ogni livello di zoom, così piani e finestre restano a grandezza reale
MURI = [('#e6cfa3', '#c9a873'), ('#dba981', '#b98259'), ('#ece2cf', '#cdbf9f'), ('#d9927a', '#b46f58'), ('#cfd3d2', '#a7adad')]
def facciata(v, notte, px):
    m, o = MURI[v]; import random; rnd = random.Random(7 * v + 1)
    if notte: m, o = [('#4d4468', '#393252'), ('#554566', '#3f3350'), ('#524d6e', '#3d3958'), ('#54405f', '#3e2f49'), ('#474a63', '#34374d')][v]
    g = [f'<rect width="480" height="384" fill="{m}"/>']
    for r in range(3):
        y = r * 128; g.append(f'<rect y="{y + 118}" width="480" height="7" fill="{o}"/>')
        for c in range(4):
            x = c * 120 + 32; accesa = notte and rnd.random() < .42
            vetro = rnd.choice(['#ffd98a', '#ffc56b', '#fff0c2']) if accesa else '#231f3a' if notte else rnd.choice(['#51697a', '#5f7888', '#465c6c'])
            alto = 92 if c == (v + r) % 4 else 72
            pers = ['#5d7a5a', '#7a5a45', '#8a9a93', '#4f6b72', '#6d7478'][v]; pers = pers if not notte else '#2c2744'
            g.append(f'<rect x="{x - 5}" y="{y + 20}" width="66" height="{alto + 10}" fill="{o}"/><rect x="{x}" y="{y + 25}" width="56" height="{alto}" fill="{vetro}"/>')
            if not accesa and not notte: g.append(f'<path d="M{x} {y + 25 + alto}L{x + 56} {y + 25}V{y + 60}L{x + 18} {y + 25 + alto}z" fill="#fff" opacity=".18"/>')
            g.append(f'<path d="M{x + 28} {y + 25}v{alto}M{x} {y + 52}h56" stroke="{"#f7f2e6" if not notte else "#4a4368"}" stroke-width="4"/>')
            if v != 4: g.append(f'<rect x="{x - 24}" y="{y + 23}" width="20" height="{alto + 4}" fill="{pers}"/><rect x="{x + 60}" y="{y + 23}" width="20" height="{alto + 4}" fill="{pers}"/>')
            if alto == 92: g.append(f'<path d="M{x - 12} {y + 88}h80M{x - 12} {y + 88}v30M{x + 68} {y + 88}v30M{x + 4} {y + 88}v30M{x + 20} {y + 88}v30M{x + 36} {y + 88}v30M{x + 52} {y + 88}v30" stroke="{"#3a3f44" if not notte else "#1b1830"}" stroke-width="4" fill="none"/>')
    svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 480 384">{"".join(g)}</svg>'
    return Image.open(io.BytesIO(cairosvg.svg2png(svg.encode(), output_width=960, output_height=768))).convert('RGB')
grandi = {(v, n): facciata(v, n, 0) for v in range(5) for n in (0, 1)}
# 12 metri per quattro finestre, tre piani
passo = {17: (27, 19), 18: (55, 38), 19: (109, 77), 20: (218, 154), 21: (436, 307)}
for r in (1, 2):
    s = '' if r == 1 else '@2x'; base = Image.open(OUT / f'icone{s}.png'); meta = json.loads((OUT / f'icone{s}.json').read_text())
    pezzi = []
    for (v, n), im in grandi.items():
        media = im.resize((1, 1), Image.BOX); pezzi.append((f'{"nf"[1 - n]}{v}-0', media.resize((8 * r, 8 * r)), r))
        for z, (w, h) in passo.items():
            q = r if z < 20 else 1; pezzi.append((f'{"nf"[1 - n]}{v}-{z}', im.resize((w * q, h * q), Image.LANCZOS), q))
    pezzi.sort(key=lambda a: -a[1].height); W0 = 2048; x = 0; y = base.height + 2; riga = 0; posti = []
    for n, im, q in pezzi:
        if x + im.width > W0: x = 0; y += riga + 2; riga = 0
        posti.append((n, im, q, x, y)); x += im.width + 2; riga = max(riga, im.height)
    foglio = Image.new('RGBA', (W0, y + riga)); foglio.paste(base, (0, 0))
    for n, im, q, x, y in posti: foglio.paste(im, (x, y)); meta[n] = dict(x=x, y=y, width=im.width, height=im.height, pixelRatio=q)
    foglio.save(OUT / f'strada{s}.png'); (OUT / f'strada{s}.json').write_text(json.dumps(meta)); print(foglio.size, (OUT / f'strada{s}.png').stat().st_size)
