// Code, strade diverse e percorsi che girano indietro: pagina e motore nativo a confronto sui percorsi inventati. Uso: node coda.mjs cartella (dopo confronta.mjs)
import { writeFileSync, readFileSync } from 'node:fs';
import * as K from '../../../web/coda.js';
import { somma, quota, strade, curve } from '../../../web/itinerari.js';
import { chiudi, dist, puntoA, tornaIndietro, ripassa } from '../../../web/nucleo.js';
const dove = process.argv[2], r1 = (x) => x == null ? 'null' : String(+(+x).toFixed(1) + 0), out = [], riga = (...x) => out.push(x.join(' | ')), g = (d) => d ? d.map(r1).join(' ') : 'null';
const P = JSON.parse(readFileSync(dove + '/percorsi.json', 'utf8')).map((r) => { r.cum = [0]; r.pts.forEach((p, i) => { if (i) r.cum[i] = r.cum[i - 1] + dist(r.pts[i - 1], p); }); r.metri = r.cum.at(-1); r.man.forEach((m) => { m.idx = Math.max(0, r.cum.findIndex((c) => c >= m.at - .01)); }); r.sterrato ??= new Array(r.pts.length).fill(0); return chiudi(r); });
const n = (r) => `${r1(r.metri)} ${r1(r.secondi)} ${r.ref}/${r.via} ${r.pedaggio ? 1 : 0}`;
P.forEach((r, i) => {
  const at = r.metri * .3, q = K.resto(r, at, 1234), t = K.tra(r, at); riga('resto', i, n(q), q.pts.length, q.man.length, r1(quota(q) * 1000), strade(q).map((s) => s.nome + r1(s.metri)).join(',')); riga('tra', i, r1(t.metri), t.pts.length, K.stessa(t, q));
  const b = P[(i + 1) % P.length], s = somma(r, b); riga('somma', i, n(s), r1(quota(s) * 1000), s.nCurve); riga('diverso', i, g(K.diverso(r, b)), g(K.diverso(b, r)), r1(K.bivio(b, r))); riga('nome', i, K.nome(b, K.diverso(b, r)));
  const mia = { code: [{ at: 100, ritardo: 50 }, { at: r.metri * .2, ritardo: 400 }, { at: r.metri * .4, ritardo: 200 }], ritardo: 300 + i }, p = K.peggiore(mia, r, at); riga('peggiore', i, p.minuti, K.sulla(p.dove), K.perLa(p.dove), r1(p.fra));
  const scia = []; for (let m = Math.min(1500, r.metri); m > 0; m -= 20) scia.push(puntoA(r, m).p); const v = puntoA(r, 1).dir; riga('indietro', i, tornaIndietro(r, v), tornaIndietro(r, (v + 180) % 360), tornaIndietro(r, v, scia), r1(ripassa(r, scia)));
});
let k = 0; for (const r of P) { const at = r.metri * .1, chieste = []; const chiedi = async (da, a, d) => { chieste.push([r1(da[1] * 1e4), r1(da[0] * 1e4), r1(a[1] * 1e4), r1(a[0] * 1e4), Math.round(d)].join(' ')); const f = (x) => ({ ...K.resto(x, 0, x.secondi), code: [] }); return chieste.length === 1 ? k % 3 === 0 ? [f(P[(k + 1) % P.length]), K.resto(r, at, 999)] : [f(P[(k + 1) % P.length])] : chieste.length === 2 ? [K.resto(r, at, 500)] : []; }; const e = await K.guarda(r, at, puntoA(r, at).p, 90, chiedi); riga('guarda', k++, e.mia ? n(e.mia) : 'null', e.altre.length, chieste.length, chieste[0], chieste[1] ?? ''); }
writeFileSync(dove + '/web-k.txt', out.join('\n') + '\n'); console.log(out.length, 'righe');
