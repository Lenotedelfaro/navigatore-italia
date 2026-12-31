// Le frasi dette: pagina e motore nativo a confronto. Uso: node comandi.mjs cartella
import { writeFileSync, readFileSync } from 'node:fs';
import { capisci, risposta } from '../../../web/comandi.js';
const dove = process.argv[2], j = (n) => JSON.parse(readFileSync(new URL('../../' + n, import.meta.url))), l = [...j('comandi.json').map((x) => x.t), ...j('comandi-web.json').map((x) => x[0]), 'Sì', 'ok va bene', 'certo', 'aggiungila', 'no', 'no grazie', 'lascia stare', 'domani piove', 'ok PartiOra portami a casa', 'dimmi se c’è traffico', 'per favore ripeti'];
let s = 5; const caso = (n) => (s = (s * 16807) % 2147483647) % n, pezzi = l.map((t) => t.split(/\s+/)), n = l.length;
for (let i = 0; i < 6000; i++) { const a = pezzi[caso(n)], b = pezzi[caso(n)]; l.push([...a.slice(0, 1 + caso(a.length)), ...b.slice(caso(b.length))].join(' ')); }
const r = l.map((t) => { const c = capisci(t); return `${t} | ${c.az} a=${c.a ?? ''} k=${c.k ?? ''} si=${!!c.si} primo=${!!c.primo} eco=${!!c.eco} d=${c.d ?? 0} evita=${c.evita ?? ''} | ${risposta(t)}`; });
writeFileSync(dove + '/frasi.json', JSON.stringify(l)); writeFileSync(dove + '/web-c.txt', r.join('\n') + '\n'); console.log(r.length, 'frasi');
