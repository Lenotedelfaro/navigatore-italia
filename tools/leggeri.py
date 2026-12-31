"""Alleggerisce modelli 3D, simboli e caratteri per la pagina web, senza differenze visibili. Gli originali restano com'erano: li usa l'app Android.
Uso: python3 tools/leggeri.py      (serve: pip install numpy pillow fonttools brotli)      Risultato in web/leggeri/, da salvare nel repository.
Modelli: i vertici uguali si scrivono una volta sola, le posizioni in 16 bit (errore sotto il decimo di millimetro) e le normali in 8.
Simboli: WebP senza perdita. Caratteri: WOFF2, con tutti i segni."""
import hashlib, io, json, pathlib, struct, sys
import numpy as np
R = pathlib.Path(__file__).parent.parent; A = R / 'app/src/main/assets'; F = R / 'app/src/main/res/font'; O = R / 'web/leggeri'
TIPO = {5120: 'i1', 5121: 'u1', 5122: '<i2', 5123: '<u2', 5125: '<u4', 5126: '<f4'}; QUANTI = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}
def modello(b):
    n = struct.unpack('<I', b[12:16])[0]; j = json.loads(b[20:20 + n]); dati = b[28 + n:]; viste = []; acc = []; corpo = bytearray(); fatti = {}
    def vista(x, passo=None, target=None):
        while len(corpo) % 4: corpo.append(0)
        viste.append({'buffer': 0, 'byteOffset': len(corpo), 'byteLength': len(x), **({'byteStride': passo} if passo else {}), **({'target': target} if target else {})}); corpo.extend(x); return len(viste) - 1
    def leggi(i):
        a = j['accessors'][i]; v = j['bufferViews'][a['bufferView']]; t = np.dtype(TIPO[a['componentType']]); k = QUANTI[a['type']]; da = v.get('byteOffset', 0) + a.get('byteOffset', 0); assert v.get('byteStride', t.itemsize * k) == t.itemsize * k and 'sparse' not in a
        return np.frombuffer(dati, t, a['count'] * k, da).reshape(-1, k)
    def scrivi(x, comp, tipo, norma=False, limiti=False, target=34962):
        riga = x.dtype.itemsize * x.shape[1]; larga = (riga + 3) // 4 * 4 if tipo != 'SCALAR' else riga; y = np.zeros((len(x), larga), 'u1'); y[:, :riga] = np.ascontiguousarray(x).view('u1').reshape(len(x), riga)
        acc.append({'bufferView': vista(y.tobytes(), larga if tipo != 'SCALAR' else None, target), 'componentType': comp, 'count': len(x), 'type': tipo, **({'normalized': True} if norma else {}), **({'min': x.min(0).tolist(), 'max': x.max(0).tolist()} if limiti else {})}); return len(acc) - 1
    for i in j.get('images', []): v = j['bufferViews'][i['bufferView']]; o = v.get('byteOffset', 0); i['bufferView'] = fatti.setdefault(dati[o:o + v['byteLength']], None) if fatti.get(dati[o:o + v['byteLength']]) is not None else fatti.__setitem__(dati[o:o + v['byteLength']], vista(dati[o:o + v['byteLength']])) or fatti[dati[o:o + v['byteLength']]]
    scala = {}; prima = dopo = 0; errore = 0
    for m, mesh in enumerate(j['meshes']):
        P = [leggi(p['attributes']['POSITION']).astype('f8') for p in mesh['primitives']]; lo = np.min([x.min(0) for x in P], 0); hi = np.max([x.max(0) for x in P], 0); c = (lo + hi) / 2; s = float(max((hi - lo).max() / 2, 1e-6)); scala[m] = (c.tolist(), s)
        for p, x in zip(mesh['primitives'], P):
            assert p.get('mode', 4) == 4 and not p.get('targets'); at = p['attributes']; assert set(at) <= {'POSITION', 'NORMAL', 'TEXCOORD_0'}, at
            q = np.round((x - c) / s * 32767).astype('<i2'); errore = max(errore, float(np.abs(q / 32767 * s + c - x).max())); col = [q]
            if 'NORMAL' in at: nn = leggi(at['NORMAL']).astype('f8'); nn /= np.maximum(np.linalg.norm(nn, axis=1, keepdims=True), 1e-9); col.append(np.round(nn * 127).astype('i1'))
            if 'TEXCOORD_0' in at: col.append(leggi(at['TEXCOORD_0']).astype('<f4'))
            r = np.concatenate([np.ascontiguousarray(y).view('u1').reshape(len(y), -1) for y in col], 1); idx = leggi(p['indices']).ravel().astype('i8') if 'indices' in p else np.arange(len(r)); prima += len(r)
            v = np.ascontiguousarray(r[idx]).view([('', 'u1', r.shape[1])]).ravel(); _, primo, inv = np.unique(v, return_index=True, return_inverse=True); ordine = np.argsort(primo); nuovo = np.empty(len(ordine), 'i8'); nuovo[ordine] = np.arange(len(ordine)); I = nuovo[inv.ravel()]; scelti = idx[primo[ordine]]; dopo += len(scelti)
            at['POSITION'] = scrivi(col[0][scelti], 5122, 'VEC3', True, True); k = 1
            if 'NORMAL' in at: at['NORMAL'] = scrivi(col[k][scelti], 5120, 'VEC3', True); k += 1
            if 'TEXCOORD_0' in at: at['TEXCOORD_0'] = scrivi(col[k][scelti], 5126, 'VEC2')
            p['indices'] = scrivi(I.astype('<u2' if len(scelti) < 65535 else '<u4').reshape(-1, 1), 5123 if len(scelti) < 65535 else 5125, 'SCALAR', target=34963)
    # la scala sta in un nodo in più, così posizione e nome dei pezzi non cambiano
    for nodo in list(j['nodes']):
        if 'mesh' in nodo: c, s = scala[nodo['mesh']]; j['nodes'].append({'mesh': nodo.pop('mesh'), 'translation': c, 'scale': [s, s, s]}); nodo.setdefault('children', []).append(len(j['nodes']) - 1)
    j['bufferViews'] = viste; j['accessors'] = acc; j['buffers'] = [{'byteLength': len(corpo)}]
    for k in ('extensionsUsed', 'extensionsRequired'): j[k] = sorted({*j.get(k, []), 'KHR_mesh_quantization'})
    t = json.dumps(j, separators=(',', ':')).encode(); t += b' ' * (-len(t) % 4); corpo += b'\0' * (-len(corpo) % 4)
    return struct.pack('<4sII', b'glTF', 2, 28 + len(t) + len(corpo)) + struct.pack('<I4s', len(t), b'JSON') + t + struct.pack('<I4s', len(corpo), b'BIN\0') + bytes(corpo), prima, dopo, errore
def simbolo(b):
    from PIL import Image
    i = Image.open(io.BytesIO(b)).convert('RGBA'); o = io.BytesIO(); i.save(o, 'WEBP', lossless=True, quality=100, method=6, exact=True); assert Image.open(io.BytesIO(o.getvalue())).convert('RGBA').tobytes() == i.tobytes(); return o.getvalue()
def carattere(b):
    from fontTools.ttLib import TTFont
    t = TTFont(io.BytesIO(b), recalcTimestamp=False); t.flavor = 'woff2'; o = io.BytesIO(); t.save(o); return o.getvalue()
if __name__ == '__main__':
    import gzip
    segni = {}; tot = [0, 0]
    for f, nome, come in [*((f, f'modelli/{f.name}', 'm') for f in sorted((A / 'modelli').glob('*.glb'))), *((f, f'sprite/{f.name}', 's') for f in sorted((A / 'sprite').glob('*.png'))), *((f, f'font/{f.stem}.woff2', 'f') for f in sorted(F.glob('*.ttf')))]:
        b = f.read_bytes(); r = modello(b) if come == 'm' else None; x = r[0] if r else simbolo(b) if come == 's' else carattere(b); d = O / nome; d.parent.mkdir(parents=True, exist_ok=True); d.write_bytes(x); segni[nome] = hashlib.sha256(b).hexdigest(); p, q = (len(gzip.compress(b, 9)) if come != 'f' else len(b)), len(gzip.compress(x, 9)); tot[0] += p; tot[1] += q
        print(f'{nome}: {p // 1000} -> {q // 1000} KB', f'vertici {r[1]} -> {r[2]}, errore {r[3] * 1000:.3f} mm' if r else '')
    (O / 'originali.json').write_text(json.dumps(segni, indent=1) + '\n'); print('in tutto', tot[0] // 1000, '->', tot[1] // 1000, 'KB')
