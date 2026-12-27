"""Prepara tre utenti finti: Marco è amico di Giulia e sta viaggiando, Sara ha chiesto l'amicizia."""
import json, urllib.request


def chiedi(azione, chiave=None, **x):
    corpo = json.dumps({'azione': azione, 'chiave': chiave, **x}).encode()
    return json.load(urllib.request.urlopen(urllib.request.Request('http://127.0.0.1:8099/api.php', corpo)))


def codifica(punti):
    o = ''; la = lo = 0
    for y, x in punti:
        for v in (round(y * 1e6) - la, round(x * 1e6) - lo):
            v = ~(v << 1) if v < 0 else v << 1
            while v >= 32:
                o += chr((32 | v & 31) + 63); v >>= 5
            o += chr(v + 63)
        la, lo = round(y * 1e6), round(x * 1e6)
    return o


u = {n: chiedi('entra', gettone=n + '-gettonelunghissimo0123') for n in ('giulia', 'marco', 'sara', 'teo', 'viola')}
k = {n: v['chiave'] for n, v in u.items()}
for n in k:
    chiedi('preferenze', k[n], accordo=1, **({} if n == 'teo' else {'scelte': 1}))  # Teo si è iscritto prima della 2.0: l'app gli chiede di riscegliere
chiedi('invita', k['marco'], chi='giulia@example.com')
chiedi('rispondi', k['giulia'], id=u['marco']['io']['id'], si=1)
chiedi('invita', k['sara'], chi='giulia@example.com')
strada = [(44.4975, 11.3560), (44.4960, 11.3480), (44.4945, 11.3400), (44.4950, 11.3300), (44.4925, 11.3200), (44.4922, 11.3100)]
chiedi('viaggio', k['marco'], meta='Stadio', percorso=codifica(strada), lat=44.4945, lon=11.3400, mlat=44.4922, mlon=11.31, secondi=780, metri=2900, dir=270)
chiedi('elenco', k['marco'], presente=1)
for n, m in (('giulia', 512300), ('marco', 804000)):
    chiedi('preferenze', k[n], gara=2)
    chiedi('km', k[n], disp=('0123456789abcde' + n[0]).replace('g', 'a').replace('m', 'b'), m_mese=m, m_tot=m * 7, citta=9, paesi=31)
open('amico.txt', 'w').write(k['giulia']); open('amico2.txt', 'w').write(k['teo'])
e = chiedi('elenco', k['giulia'])
print('amici:', [a['nome'] for a in e['amici']], 'richieste:', [a['nome'] for a in e['arrivate']])
