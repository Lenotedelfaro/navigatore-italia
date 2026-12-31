// Il motore nativo deve dare gli stessi risultati della pagina: percorsi inventati, stessi conti con node e con java. Uso: node confronta.mjs cartella
import { writeFileSync, mkdirSync } from 'node:fs'; import { deflateSync } from 'node:zlib';
import { dist, decode5 } from '../../../web/nucleo.js';
import * as curve from '../../../web/curve.js'; import * as it from '../../../web/itinerari.js'; import * as ped from '../../../web/pedaggi.js'; import base from '../../../web/tariffe.js';
const dove = process.argv[2]; let s = 7; const caso = () => (s = (s * 16807) % 2147483647) / 2147483647, r3 = (x) => +(+x).toFixed(3);
const TIPI = ['dritto', 'sx', 'dx', 'rotatoria', 'tieni_dx'], SIGLE = ['', 'SS64', 'SP325', 'A1', 'A16', 'E45', 'SS3bis', 'RA9', 'A33'];
function percorso(pts, k) {
  const n = pts.length, r = { pts, cum: [0], time: [0], limit: [0], man: [], mot: new Uint8Array(n), casello: new Array(n).fill(false), sterrati: 0, via: '', ref: '' }; let si = false, ca = false;
  for (let i = 1; i < n; i++) { r.cum[i] = r.cum[i - 1] + dist(pts[i - 1], pts[i]); if (caso() < .03) si = !si; if (caso() < .03) ca = !ca; r.mot[i] = si ? 1 : 0; r.casello[i] = k.casello && ca; r.limit[i] = [0, 50, 90, 130][Math.floor(caso() * 4)]; r.time[i] = r.time[i - 1] + (r.cum[i] - r.cum[i - 1]) / (k.v ?? (8 + caso() * 25)); }
  r.metri = r.cum.at(-1); r.secondi = r.time.at(-1); for (let i = 0; i < n; i += 1 + Math.floor(caso() * (k.passo ?? 25))) r.man.push({ tipo: i ? TIPI[Math.floor(caso() * TIPI.length)] : 'parti', at: r.cum[i], idx: i, ref: k.ref ?? SIGLE[Math.floor(caso() * SIGLE.length)], via: caso() < .5 ? 'Via Prova ' + Math.floor(caso() * 9) : '' });
  if (!r.mot.some(Boolean)) r.mot = null; if (!r.casello.some(Boolean)) r.casello = null; r.pedaggio = !!r.casello || !!k.paga; r.autostrada = !!r.mot; const m = it.strade(r, 1)[0]; r.ref = SIGLE.includes(m?.nome) ? m.nome : ''; return r;
}
/** Una strada che gira a caso: a volte tornanti, a volte curve larghe. */
function tortuosa(n) { let x = 10.9 + caso(), y = 44 + caso(), d = caso() * 6; const p = [[x, y]]; let g = 0; for (let i = 1; i < n; i++) { if (caso() < .12) g = (caso() - .5) * (caso() < .3 ? 1.6 : .5); d += g; const l = 8 + caso() * 30; y += Math.cos(d) * l / 111195; x += Math.sin(d) * l / 111195 / Math.cos(y * Math.PI / 180); p.push([+x.toFixed(6), +y.toFixed(6)]); } return p; }
const l = []; for (let i = 0; i < 40; i++) l.push(percorso(tortuosa(400 + Math.floor(caso() * 1500)), { casello: i % 3 === 0 }));
base.tratti.forEach((t, i) => { const p = decode5(t[4]); if (p.length > 5) l.push(percorso(p, { casello: i % 2 === 0, paga: true, v: 30, ref: i % 4 === 1 ? 'A1' : undefined, passo: 60 })); });
writeFileSync(dove + '/tariffe.json', JSON.stringify(base)); writeFileSync(dove + '/percorsi.json', JSON.stringify(l.map((r) => ({ pts: r.pts, time: r.time, limit: r.limit, mot: r.mot && [...r.mot], casello: r.casello, man: r.man, pedaggio: r.pedaggio, metri: r.metri, secondi: r.secondi, ref: r.ref }))));
const out = []; const riga = (...x) => out.push(x.join(' | '));
l.forEach((r, i) => {
  const c = new curve.Curve(r); c.avanti(0); riga(i, 'curve', c.tutte.map((x) => [x.tipo, x.verso, Math.round(x.da), Math.round(x.a), Math.round(x.dove), Math.round(x.giro), Math.round(x.raggio), x.conta ?? ''].join(' ')).join('; '));
  const a = new curve.Avvisi(); let t = 0; for (let at = 0; at < Math.min(r.metri, 9000); at += 25) { t += 1000; const v = 25, x = a.guarda(c, at, v, t, false); if (x) riga(i, 'avviso', at, curve.scritta(x.c, x.d).join(', '), x.di ?? ''); }
  riga(i, 'strade', it.strade(r).map((x) => x.nome + ' ' + Math.round(x.metri)).join('; '), it.inBreve(r)); riga(i, 'conti', r3(it.quota(r)), Math.round(r.primaA), it.dentro(r, true).map(Math.round), it.curve(r));
  const p = ped.pedaggio(r); riga(i, 'pedaggio', r3(p.tot), r3(p.km), !!p.stimata, r3(ped.finoA(p, r, r.metri * .4)), r3(ped.pedaggio(r, true).tot));
});
for (let i = 0; i + 4 <= l.length; i += 4) for (const peso of ['tempo', 'equilibrio', 'spesa']) { const v = l.slice(i, i + 4).map((r, k) => ({ ...it.voce(r, null), tot: k === 2 ? null : r.metri / 1000 * .12, ped: 0 })); riga(i, 'scelta', peso, it.scegli([...v, v[0]], peso).map((x) => [x.k, x.nome, x.anche, l.indexOf(x.x.r)].join(',')).join('; ')); }
// in comune: ogni percorso con il pezzo iniziale di sé stesso, sempre più corto
for (let i = 0; i < 40; i++) { const r = l[i], n = Math.floor(r.pts.length * (.5 + i / 80)), b = { pts: r.pts.slice(0, n).concat(i % 2 ? [] : l[(i + 1) % 40].pts.slice(0, 40)) }; b.cum = [0]; for (let k = 1; k < b.pts.length; k++) b.cum[k] = b.cum[k - 1] + dist(b.pts[k - 1], b.pts[k]); b.metri = b.cum.at(-1); riga(i, 'comune', r3(it.comune(r, b)), it.uguali(r, b), it.uguali(r, b, .5)); }
// discese: un terreno inventato, in riquadri PNG scritti con tutti e cinque i filtri
const quotaA = (x, y) => 900 + 420 * Math.sin(x / 37) * Math.cos(y / 29) + 60 * Math.sin(x / 7); mkdirSync(dove + '/tessere', { recursive: true });
function tessera(X, Y) {
  const W = 256, R = W * 3, o = Buffer.alloc(W * (R + 1)); let su = new Uint8Array(R); for (let y = 0; y < W; y++) { const g = new Uint8Array(R), f = y % 5; for (let x = 0; x < W; x++) { const v = quotaA(X * W + x - 278000, Y * W + y - 187000) + 32768; g[x * 3] = v >> 8; g[x * 3 + 1] = v & 255; g[x * 3 + 2] = Math.floor(v % 1 * 256); }
    o[y * (R + 1)] = f; for (let i = 0; i < R; i++) { const a = i >= 3 ? g[i - 3] : 0, b = su[i], c = i >= 3 ? su[i - 3] : 0, e = a + b - c, A = Math.abs(e - a), S = Math.abs(e - b), C = Math.abs(e - c); o[y * (R + 1) + 1 + i] = g[i] - [0, a, b, (a + b) >> 1, A <= S && A <= C ? a : S <= C ? b : c][f]; } su = g; }
  const pezzo = (t, d) => { const h = Buffer.alloc(8); h.writeUInt32BE(d.length); h.write(t, 4); return Buffer.concat([h, d, Buffer.alloc(4)]); }, ih = Buffer.alloc(13); ih.writeUInt32BE(W); ih.writeUInt32BE(W, 4); ih[8] = 8; ih[9] = 2; const z = deflateSync(o);
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), pezzo('IHDR', ih), pezzo('IDAT', z.subarray(0, 5000)), pezzo('IDAT', z.subarray(5000)), pezzo('IEND', Buffer.alloc(0))]);
}
const fatte = new Set(), prendi = async (u) => { const [x, y] = u.match(/(\d+)\/(\d+)\.png$/).slice(1).map(Number), b = tessera(x, y); if (!fatte.has(u)) { fatte.add(u); writeFileSync(`${dove}/tessere/${x}-${y}.png`, b); } return b.buffer.slice(b.byteOffset, b.byteOffset + b.length); };
for (let i = 0; i < 40; i++) for (const c of await curve.discese(l[i], 0, l[i].metri + 1, prendi)) riga(i, 'discesa', Math.round(c.da), Math.round(c.a), c.pendenza, curve.frasePendio(c, 300), curve.scrittaPendio(c, 300).join(', '));
writeFileSync(dove + '/web.txt', out.join('\n') + '\n'); console.log(l.length, 'percorsi,', out.length, 'righe');
