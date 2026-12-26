"""Ricava dalle immagini di PartiOra tutte le misure: icona dell'app, favicon, icone della pagina e anteprima dei link."""
import pathlib, cv2, numpy as np
from PIL import Image, ImageDraw, ImageFilter
R = pathlib.Path(__file__).parent.parent; M = R / 'tools/marchio'; W = R / 'web/marchio'; W.mkdir(exist_ok=True); RES = R / 'app/src/main/res'
ic = Image.open(M / 'icona.png').convert('RGB'); n = ic.width
# gli angoli neri diventano trasparenti
a = cv2.cvtColor(np.array(ic), cv2.COLOR_RGB2BGR); m = np.zeros((n + 2, n + 2), np.uint8)
for p in ((0, 0), (n - 1, 0), (0, n - 1), (n - 1, n - 1)): cv2.floodFill(a, m, p, (0, 0, 0), (26,) * 3, (26,) * 3, 4 | (255 << 8) | cv2.FLOODFILL_MASK_ONLY | cv2.FLOODFILL_FIXED_RANGE)
fuori = cv2.dilate(m[1:-1, 1:-1], np.ones((5, 5), np.uint8)); alfa = cv2.GaussianBlur(255 - fuori, (0, 0), 1.6)
tonda = ic.convert('RGBA'); tonda.putalpha(Image.fromarray(alfa)); tonda = tonda.crop(tonda.getchannel('A').point(lambda v: 255 if v > 40 else 0).getbbox())
# senza la cornice luminosa, prolungata oltre i bordi: telefono e iPhone ritagliano da soli la forma
b0 = 52; dentro = np.array(ic)[b0 - 6:n - b0 - 6, b0:n - b0]; L = dentro.shape[0]
r = 235; maschera = Image.new('L', (L, L), 0); ImageDraw.Draw(maschera).rounded_rectangle((0, 0, L - 1, L - 1), r, fill=255)
d = np.array(maschera); vuoti = cv2.dilate(255 - d, np.ones((9, 9), np.uint8)); piccola = 4
q = cv2.inpaint(cv2.resize(dentro, None, fx=1 / piccola, fy=1 / piccola, interpolation=cv2.INTER_AREA), cv2.resize(vuoti, None, fx=1 / piccola, fy=1 / piccola, interpolation=cv2.INTER_NEAREST), 6, cv2.INPAINT_TELEA)
riemp = cv2.GaussianBlur(cv2.resize(q, (L, L), interpolation=cv2.INTER_CUBIC), (0, 0), 9); t = cv2.GaussianBlur(cv2.erode(d, np.ones((9, 9), np.uint8)), (0, 0), 5)[..., None] / 255.0
piena = (dentro * t + riemp * (1 - t)).astype(np.uint8)
def con_margine(quota): # l'immagine occupa "quota" del lato, il resto continua i colori del bordo
    g = int(L * (1 / quota - 1) / 2); e = cv2.copyMakeBorder(piena, g, g, g, g, cv2.BORDER_REPLICATE); sf = cv2.GaussianBlur(cv2.copyMakeBorder(piena, g, g, g, g, cv2.BORDER_REPLICATE), (0, 0), 24)
    k = np.zeros(e.shape[:2], np.uint8); k[g + 14:-g - 14, g + 14:-g - 14] = 255; k = cv2.GaussianBlur(k, (0, 0), 8)[..., None] / 255.0; return Image.fromarray((e * k + sf * (1 - k)).astype(np.uint8))
def lato(im, s): return im.resize((s, s), Image.LANCZOS)
adatt = con_margine(.565)
for dpi, s in (('mdpi', 108), ('hdpi', 162), ('xhdpi', 216), ('xxhdpi', 324), ('xxxhdpi', 432)):
    c = RES / f'mipmap-{dpi}'; c.mkdir(exist_ok=True); lato(adatt, s).save(c / 'icona_fondo.webp', quality=90, method=6)
lato(Image.fromarray(piena), 180).save(W / 'partiora-180.png'); lato(tonda, 192).save(W / 'partiora-192.png'); lato(tonda, 512).save(W / 'partiora-512.png'); lato(con_margine(.78), 512).save(W / 'partiora-512-pieno.png')
# favicon: a 16 punti si legge solo la P, quindi si stringe l'inquadratura
z = Image.fromarray(np.array(ic)[190:1060, 165:1035]); s = 512; z = z.resize((s, s), Image.LANCZOS).convert('RGBA'); k = Image.new('L', (s, s), 0); ImageDraw.Draw(k).rounded_rectangle((0, 0, s - 1, s - 1), 112, fill=255); z.putalpha(k)
piccole = [lato(z, x).filter(ImageFilter.UnsharpMask(.6, 60, 0)) for x in (16, 32, 48)]; piccole[2].save(W / 'favicon.ico', sizes=[(16, 16), (32, 32), (48, 48)], append_images=piccole[:2]); lato(z, 64).save(W / 'favicon.png', optimize=True)
# anteprima dei link, 1200 per 630: tutta la presentazione, con i lati continuati
p = cv2.imread(str(M / 'presentazione.png')); h = 630; w = round(p.shape[1] * h / p.shape[0]); p2 = cv2.resize(p, (w, h), interpolation=cv2.INTER_AREA); g = (1200 - w) // 2
bordo = cv2.GaussianBlur(np.repeat(p2[:, 1:4].mean(1, keepdims=True).astype(np.uint8), 60, 1), (0, 0), 9)[:, 30:31]; fondo = np.repeat(bordo, 1200, 1); fondo[:, g:g + w] = p2; cv2.imwrite(str(W / 'partiora-anteprima.jpg'), fondo, [cv2.IMWRITE_JPEG_QUALITY, 88])
