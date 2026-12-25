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
 'autovelox': (30, 30, f'<circle cx="15" cy="15" r="13.500" fill="#fff" stroke="#c8171e" stroke-width="3"/><path d="M7.500 12.500h9v6h-9zM16.500 14.500l5-2.200v6.400l-5-2.200" fill="#14202b" stroke="#14202b" stroke-width="1.200" stroke-linejoin="round"/>'),
 'coda': (30, 28, '<path d="M15 3l12.500 22h-25z" fill="#fff" stroke="#c8171e" stroke-width="3" stroke-linejoin="round"/><path d="M15 11v6.500M15 21v.2" stroke="#14202b" stroke-width="2.600" stroke-linecap="round"/>'),
 'arrivo': (36, 46, '<path d="M18 44C8 31 3 25 3 17.500a15 15 0 0 1 30 0C33 25 28 31 18 44z" fill="#c8171e" stroke="#fff" stroke-width="2.500"/><circle cx="18" cy="17.500" r="5.500" fill="#fff"/>'),
 'sosta': (36, 46, '<path d="M18 44C8 31 3 25 3 17.500a15 15 0 0 1 30 0C33 25 28 31 18 44z" fill="#0b4ea2" stroke="#fff" stroke-width="2.500"/><path d="M14 25V10.500h5a4.200 4.200 0 0 1 0 8.400h-5" fill="none" stroke="#fff" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>'),
}
for r in (1, 2):
    x = 0; meta = {}; sheet = Image.new('RGBA', (512 * r, 48 * r))
    for n, (w, h, g) in I.items():
        png = cairosvg.svg2png(f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">{g}</svg>'.encode(), output_width=w * r, output_height=h * r)
        sheet.paste(Image.open(io.BytesIO(png)), (x * r, 0))
        meta[n] = dict(x=x * r, y=0, width=w * r, height=h * r, pixelRatio=r)
        if n.startswith('targa'): meta[n].update(stretchX=[[6 * r, 20 * r]], stretchY=[[6 * r, 14 * r]], content=[4 * r, 3 * r, 22 * r, 17 * r])
        x += w + 2
    s = '' if r == 1 else '@2x'
    sheet.save(OUT / f'icone{s}.png'); (OUT / f'icone{s}.json').write_text(json.dumps(meta))
print(x)
