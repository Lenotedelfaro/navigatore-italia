// Gli stessi segnali di ProvaSosta.java dati alla pagina web: posizione e direzione devono uscire uguali.   node sosta.mjs segnali.txt
import fs from 'fs'; import { Fusione, dist, ang } from '../../../web/nucleo.js';
let f, chi = '', n = 0, peggio = 0, gradi = 0;
for (const r of fs.readFileSync(process.argv[2], 'utf8').split('\n')) { if (!r) continue; const [k, caso, seme, ...x] = r.split(' '), v = x.map(Number); if (chi !== caso + seme + '/' + seme) { chi = caso + seme + '/' + seme; f = new Fusione(); f.libera = caso !== '5'; }
  if (k === 's') { f.giro(v[1], v[4], v[0]); f.scossa(v[2], v[0]); f.bussola(v[3], 15, v[0]); continue; }
  f.erroreV = v[10]; f.gps([v[2], v[1]], v[3], v[4], v[5], v[0], false); n++; peggio = Math.max(peggio, dist(f.p, [v[7], v[6]])); gradi = Math.max(gradi, v[8] < 0 && f.rotta < 0 ? 0 : Math.abs(ang(f.rotta, v[8]))); }
console.log(peggio < .05 && gradi < .1 ? 'OK' : 'NO', n, 'segnali, differenza massima', peggio.toFixed(4), 'm e', gradi.toFixed(4), 'gradi'); process.exit(peggio < .05 && gradi < .1 ? 0 : 1);
