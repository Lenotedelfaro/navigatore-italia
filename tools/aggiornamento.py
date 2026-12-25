"""Crea aggiornamento.zip, il file unico da caricare via FTP accanto alla pagina del navigatore.

Uso: python aggiornamento.py uscita.zip CODICE NOME CHIAVE.p12 PASSWORD "Novità" arm64-v8a=a.apk [armeabi-v7a=b.apk ...] [--contenuti N]
Il primo file dell'archivio elenca versione e impronte, il secondo è la firma: l'app rifiuta tutto ciò che non è firmato con la sua stessa chiave.
"""
import base64, datetime, hashlib, io, json, pathlib, sys, zipfile
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import ec, padding
from cryptography.hazmat.primitives.serialization import pkcs12
a = sys.argv[1:]; conten = 0
if '--contenuti' in a: i = a.index('--contenuti'); conten = int(a[i + 1]); del a[i:i + 2]
out, codice, nome, p12, pw, novita, *apk = a
R = pathlib.Path(__file__).parent.parent / 'app/src/main/assets'
pezzi = {}
if conten:
    b = io.BytesIO()
    with zipfile.ZipFile(b, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for d in ('stili', 'sprite', 'modelli', 'brouter', 'comuni'):
            for f in sorted((R / d).rglob('*')):
                if f.is_file(): z.write(f, f.relative_to(R))
    pezzi['contenuti.zip'] = b.getvalue()
for x in apk: abi, f = x.split('=', 1); pezzi[f'app-{abi}.apk'] = pathlib.Path(f).read_bytes()
testo = json.dumps({'codice': int(codice), 'nome': nome, 'contenuti': conten, 'data': datetime.date.today().isoformat(), 'novita': novita, 'file': {k: {'sha256': hashlib.sha256(v).hexdigest(), 'byte': len(v)} for k, v in pezzi.items()}}, ensure_ascii=False, indent=1).encode()
k = pkcs12.load_key_and_certificates(pathlib.Path(p12).read_bytes(), pw.encode())[0]
firma = k.sign(testo, ec.ECDSA(hashes.SHA256())) if isinstance(k, ec.EllipticCurvePrivateKey) else k.sign(testo, padding.PKCS1v15(), hashes.SHA256())
with zipfile.ZipFile(out, 'w', zipfile.ZIP_STORED) as z:
    z.writestr('versione.json', testo); z.writestr('firma.txt', base64.b64encode(firma))
    for n, v in pezzi.items(): z.writestr(n, v, zipfile.ZIP_DEFLATED, 9)
print(out, round(pathlib.Path(out).stat().st_size / 1e6, 1), 'MB', list(pezzi))
