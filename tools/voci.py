"""Prepara i pacchetti vocali italiani: una registrazione breve per ogni frase di frasi.json.

Uso: python voci.py cartella   (servono kokoro, piper-tts, soundfile, ffmpeg)
Voci: Sara e Nicola di Kokoro-82M (Apache 2.0); Paola di Piper (voce donata, raccolta piper-voices, MIT).
Ogni pacchetto è un file json: {"nome","nota","formato":"mp3","clip":{chiave: base64}}.
"""
import base64, difflib, json, pathlib, re, subprocess, sys, unicodedata, urllib.request, wave
import numpy as np, soundfile as sf
QUI = pathlib.Path(__file__).parent.parent; fuori = pathlib.Path(sys.argv[1]); fuori.mkdir(parents=True, exist_ok=True); prova = fuori / 'wav'; prova.mkdir(exist_ok=True)
FRASI = json.loads((QUI / 'app/src/main/assets/voce/frasi.json').read_text())
def taglia(a, f):  # via il silenzio prima e dopo, volume uguale per tutte
    a = np.asarray(a, dtype=np.float32); n = max(1, int(f * .01)); e = np.sqrt(np.convolve(a * a, np.ones(n) / n, 'same')); s = np.where(e > max(.006, e.max() * .03))[0]
    if len(s): a = a[max(0, s[0] - int(f * .015)):min(len(a), s[-1] + int(f * .05))]
    r = np.sqrt(np.mean(a * a)) or 1; a = a * (.12 / r); return np.clip(a / max(1, np.abs(a).max() / .97), -1, 1)
# Ogni frase si riascolta con un riconoscitore vocale: se non si capisce si riprova con un'altra velocità e si tiene la più chiara.
try:
    from faster_whisper import WhisperModel
    orecchio = WhisperModel('small', compute_type='int8')
except ImportError: orecchio = None
NUMERI = {'100': 'cento', '150': 'centocinquanta', '200': 'duecento', '300': 'trecento', '400': 'quattrocento', '500': 'cinquecento', '600': 'seicento', '800': 'ottocento', '50': 'cinquanta', '1': 'un', '2': 'due', '3': 'tre', '5': 'cinque', '10': 'dieci', '15': 'quindici', '20': 'venti'}
def nudo(s): s = re.sub(r'\d+', lambda x: NUMERI.get(x[0], x[0]), s.lower().replace("'", ' ').replace('km', 'chilometri')); return re.sub(r'[^a-z]+', ' ', ''.join(c for c in unicodedata.normalize('NFD', s) if unicodedata.category(c) != 'Mn')).strip()
def chiarezza(a, f, atteso):
    x = np.interp(np.arange(0, len(a) / f, 1 / 16000), np.arange(len(a)) / f, a).astype(np.float32); s, _ = orecchio.transcribe(np.concatenate([np.zeros(4800, np.float32), x, np.zeros(8000, np.float32)]), language='it', beam_size=5); d = ' '.join(y.text for y in s); return difflib.SequenceMatcher(None, nudo(atteso), nudo(d)).ratio(), d.strip()
def migliore(k, t, fine, dice, prima):
    if not orecchio: a, f = dice(t + fine, 0); return taglia(a, f), f
    o = []
    for n in range(5):
        a, f = dice(t + fine, n); a = taglia(a, f)
        # le parole isolate si giudicano dentro una frase intera, come si sentiranno alla guida
        c = {'tra': lambda: (np.concatenate([a, prima['d200']]), 'tra duecento metri'), 'per': lambda: (np.concatenate([a, prima['d200']]), t + ' duecento metri'), 'poi': lambda: (np.concatenate([prima['dx'], a, prima['sx']]), 'svolta a destra poi svolta a sinistra')}.get(k, lambda: (a, t))
        r, d = chiarezza(*(lambda q: (q[0], f, q[1]))(c())); o.append((r, -n, a, f, d))
        if r > .96: break
    r, n, a, f, d = max(o, key=lambda x: x[:2]); print('  ', k, 'versione', -n, 'chiarezza %.2f' % r, '' if r > .96 else repr(d), flush=True); return a, f
def salva(id, nome, nota, dice):
    clip = {}; prima = {}
    for x in sorted(FRASI, key=lambda x: x['k'] in ('tra', 'poi', 'per')):
        # la virgola finale evita il tono di chiusura nelle parole che stanno in mezzo alla frase
        mezzo = x['k'] in ('tra', 'poi', 'per') or x['k'][0] == 'd' and x['k'][1:].isdigit(); a, f = migliore(x['k'], x['t'], ',' if mezzo else '.', dice, prima); prima[x['k']] = a; w = prova / f'{id}-{x["k"]}.wav'; sf.write(w, a, f)
        clip[x['k']] = base64.b64encode(subprocess.run(['ffmpeg', '-v', 'error', '-i', str(w), '-ac', '1', '-ar', '24000', '-b:a', '56k', '-write_xing', '0', '-f', 'mp3', '-'], capture_output=True, check=True).stdout).decode()
    t = json.dumps({'nome': nome, 'nota': nota, 'formato': 'mp3', 'clip': clip}, ensure_ascii=False, separators=(',', ':')); (fuori / f'{id}.json').write_text(t); print(id, len(clip), 'frasi', len(t) // 1000, 'kB', flush=True); return {'id': id, 'nome': nome, 'nota': nota, 'byte': len(t.encode())}
indice = []
from kokoro import KPipeline
p = KPipeline(lang_code='i', repo_id='hexgrad/Kokoro-82M')
for id, voce, nome, nota in (('sara', 'if_sara', 'Sara', 'Voce di donna'), ('nicola', 'im_nicola', 'Nicola', 'Voce di uomo')):
    indice.append(salva(id, nome, nota, lambda t, n, v=voce: (np.concatenate([np.asarray(r.audio) for r in p(t, voice=v, speed=(1.0, .92, 1.08, .85, .97)[n])]), 24000)))
from piper import PiperVoice
B = 'https://huggingface.co/rhasspy/piper-voices/resolve/main/it/it_IT/paola/medium/it_IT-paola-medium.onnx'
for e in ('', '.json'): urllib.request.urlretrieve(B + e, fuori / ('p.onnx' + e))
v = PiperVoice.load(str(fuori / 'p.onnx'))
def paola(t, n):
    from piper import SynthesisConfig
    c = SynthesisConfig(length_scale=(1.12, 1.25, 1.0, 1.35, 1.18)[n], noise_scale=(.5, .3, .667, .3, .1)[n], noise_w_scale=(.6, .4, .8, .3, .1)[n])
    w = fuori / 'p.wav'
    with wave.open(str(w), 'wb') as f: v.synthesize_wav(t, f, syn_config=c)
    return sf.read(w)
indice.append(salva('paola', 'Paola', 'Voce di donna, più naturale', paola))
(fuori / 'indice.json').write_text(json.dumps(indice, ensure_ascii=False)); [x.unlink() for x in fuori.glob('p.*')]
(fuori / 'LEGGIMI.md').write_text('Pacchetti vocali per PartiOra.\n\nSara e Nicola: generate con Kokoro-82M (https://huggingface.co/hexgrad/Kokoro-82M), licenza Apache 2.0.\n\nPaola: generata con Piper (https://huggingface.co/rhasspy/piper-voices), licenza MIT, dalla voce donata da Paola Persico (https://huggingface.co/datasets/paolapersico1/Voice-Dataset-Italian).\n')
