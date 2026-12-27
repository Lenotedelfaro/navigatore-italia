import { calcola, divieti, Vietate, puntoA } from '../web/nucleo.js';
const c = [[11.3387, 44.4938], [15.0890, 41.1530], [14.7820, 41.1300], [12.4900, 41.9000]]; let seme = 7; const z = () => (seme = (seme * 16807) % 2147483647) / 2147483647, pausa = (t) => new Promise((r) => setTimeout(r, t));
let n = 0, ok = 0, indietro = 0, avvisi = 0, err = 0; const opz = { modo: 'auto', sterrate: 0, alternative: 0 };
for (let i = 0; i < 28; i++) try {
  const k = c[i % 4], a = [k[0] + (z() - .5) * .06, k[1] + (z() - .5) * .05], da = [k[0] + (z() - .5) * .04, k[1] + (z() - .5) * .03]; const r = (await calcola({ ...opz, da, a, direzione: -1 }, '', null, null)).rs[0]; if (r.metri < 900) continue;
  const al = 60 + z() * (r.metri - 400), v = r.man.find((m) => m.tipo !== 'parti' && m.at > al + 1), d = al + 8, lim = Math.max(d + 14, (v?.at ?? r.metri) - 4), b = Math.min(d + 40, lim, r.metri - 1), f = [(d + b) / 2, d, b].flatMap((x) => { const { p } = puntoA(r, x); return [p[1], p[0]]; }), qui = puntoA(r, al), v2 = divieti(null, Vietate.di([f])); await pausa(400);
  const s = await calcola({ ...opz, da: qui.p, a, direzione: i % 2 ? -1 : qui.dir }, '', v2, null); n++; const si = !v2.lungo(s.rs[0], 'auto').length; if (si) ok++; else if (/passa per/.test(s.nota)) avvisi++; if (/Torna indietro/.test(s.nota)) indietro++; await pausa(400);
} catch (e) { err++; if (err < 3) console.log('ESITO errore', String(e).slice(0, 200)); }
console.log(`ESITO pagina: evitata ${ok} volte su ${n}, di cui tornando indietro ${indietro}; con avviso ${avvisi}; errori ${err}`);
