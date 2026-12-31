// I simboli sulla mappa: pagina e motore nativo a confronto, con punti inventati. Uso: node punti.mjs cartella
import { writeFileSync } from 'node:fs';
import { raduna, sfoltisci, orari, ORDINE } from '../../../web/punti.js';
const dove = process.argv[2]; let s = 77; const caso = () => (s = (s * 16807) % 2147483647) / 2147483647, out = [], prove = [];
for (let g = 0; g < 60; g++) { const quante = 1 + Math.floor(caso() * 9), n = 5 + Math.floor(caso() * 400), max = 20 + Math.floor(caso() * 50), l = []; for (let i = 0; i < n; i++) { const k = ORDINE[Math.floor(caso() * quante * ORDINE.length / 9) % ORDINE.length], accesa = k === 'farmacie' && caso() < .2; l.push({ i, k, x0: caso() * 390, y0: caso() * 800, m: caso() * 5000, accesa, solo: k === 'autovelox' || accesa, testo: k === 'benzinai' && caso() < .7 ? '1,799' : '', p: [15 + caso() * .02, 41 + caso() * .02], at: Math.floor(caso() * 9000) }); }
  prove.push({ max, l: l.map((x) => [x.k, x.x0, x.y0, x.m, x.accesa, x.solo, x.testo, x.p[1], x.p[0], x.at]) });
  out.push(g + ' ' + raduna(l, max).map((y) => y.k + y.tutti.map((x) => x.i).join('+')).join(' ')); out.push(g + ' ' + sfoltisci(l.map((x) => ({ x, at: x.at }))).map((v) => v.x.i).join(' ')); }
const O = ['24/7', 'Mo-Su 00:00-24:00', 'Mo-Fr 08:30-13:00,15:30-19:30; Sa 09:00-12:30; Su off', 'Mo,We,Fr 09:00-13:00', 'Mo-Su off', 'sunrise-sunset', 'Mo-Fr 08:00-20:00; PH closed', 'Tu-Su 7:00-24:00', '', '"su appuntamento"', 'Mo-Sa 08:00-13:00, 16:00-20:00', 'Apr-Oct: Mo-Su 09:00-20:00']; for (const o of O) out.push(o + ' = ' + orari(o));
writeFileSync(dove + '/punti.json', JSON.stringify({ prove, O })); writeFileSync(dove + '/web-p.txt', out.join('\n') + '\n'); console.log(out.length, 'righe');
