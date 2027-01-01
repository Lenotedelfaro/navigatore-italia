// La copia di viaggi e statistiche nello spazio dell'app su Google Drive. Due copie diventano una, e il risultato è lo stesso in qualunque ordine arrivino. L'app ha gli stessi conti in Copia.java.
const VIAGGI = 1000, TOLTI = 3000, ID = /^[0-9a-f]{12}$/, DISP = /^([0-9a-f]{16}|file)$/, MESE = /^\d{4}-\d{2}$/, COMUNE = /^[1-9]\d{0,4}$/, ZONA = /^[a-z-]{2,30}$/;
const ogg = (x) => x && typeof x === 'object' && !Array.isArray(x) ? x : {}, arr = (x) => Array.isArray(x) ? x : [], n = (x, k) => { const v = x[k]; return typeof v === 'number' && v > 0 && v < 1e14 ? v : 0; }, s = (x, k, max) => typeof x[k] === 'string' ? x[k].slice(0, max) : '', pieno = (o) => Object.keys(o).length > 0;
const ordinate = (o) => Object.fromEntries(Object.entries(o).sort(([a], [b]) => a < b ? -1 : a > b ? 1 : 0));
/** Un viaggio con i soli campi conosciuti; null se non torna. */
function viaggio(v) {
  const id = s(v, 'id', 20), m = s(v, 'm', 10), i = n(v, 'i'), f = n(v, 'f'), k = n(v, 'k'); if (!ID.test(id) || !['auto', 'moto', 'piedi'].includes(m) || i <= 0 || f < i || k <= 0 || k >= 5e6) return null;
  return { id, i, f, m, k: Math.round(k), s: Math.round(n(v, 's')), x: Math.round(n(v, 'x')), da: s(v, 'da', 120), a: s(v, 'a', 120), ca: s(v, 'ca', 60), cb: s(v, 'cb', 60), p: s(v, 'p', 20000) };
}
/** Dello stesso viaggio vale quello con i nomi più completi: la via arriva dopo il comune. */
const meglio = (q, p) => { const a = q.da + q.a, b = p.da + p.a; return a.length !== b.length ? a.length > b.length : a > b; };
const campi = (o, chiave, quali) => { const r = {}; for (const [k, x] of Object.entries(ogg(o))) { if (!chiave.test(k)) continue; const y = {}; for (const c of quali) { const v = n(ogg(x), c); if (v) y[c] = v; } if (pieno(y)) r[k] = y; } return ordinate(r); };
/** Le statistiche di un dispositivo: [t] quando sono cambiate, [dal] quando sono state azzerate, in millisecondi. */
export const diario = (d) => ({ t: n(d, 't'), dal: n(d, 'dal'), mesi: campi(d.mesi, MESE, ['m', 'a', 'u', 'e', 'p', 's', 'v', 'x']), comuni: campi(d.comuni, COMUNE, ['m', 'n', 'u']) });
const strada = (d) => Object.values(d.mesi).reduce((t, x) => t + n(x, 'm') + n(x, 'p'), 0);
export function unisci(a, b) {
  const due = [a, b].filter(Boolean), vuoto = Math.max(0, ...due.map((x) => n(x, 'vuoto'))), azzerato = Math.max(0, ...due.map((x) => n(x, 'azzerato')));
  // viaggi cancellati: [vuoto] è quando si è cancellato tutto lo storico
  let tolti = {}; for (const x of due) for (const id of Object.keys(ogg(x.tolti))) { const t = n(x.tolti, id); if (ID.test(id) && t > vuoto) tolti[id] = Math.max(tolti[id] ?? 0, t); }
  tolti = ordinate(Object.fromEntries(Object.entries(tolti).sort((p, q) => q[1] - p[1] || (p[0] < q[0] ? -1 : 1)).slice(0, TOLTI)));
  const v = new Map(); for (const x of due) for (const y of arr(x.viaggi)) { const q = viaggio(ogg(y)); if (!q || tolti[q.id] || q.f <= vuoto) continue; const p = v.get(q.id); if (!p || meglio(q, p)) v.set(q.id, q); }
  const viaggi = [...v.values()].sort((p, q) => q.i - p.i || (p.id < q.id ? -1 : 1)).slice(0, VIAGGI);
  // ogni dispositivo ha le sue statistiche: vale la copia più recente, e quelle di prima dell'azzeramento spariscono
  const diari = {}; for (const x of due) for (const [k, y] of Object.entries(ogg(x.diari))) { if (!DISP.test(k)) continue; const q = diario(ogg(y)), p = diari[k]; if (q.dal < azzerato || !pieno(q.mesi)) continue; if (!p || q.t > p.t || q.t === p.t && strada(q) > strada(p)) diari[k] = q; }
  // delle mappe si tiene solo l'elenco, per proporre di riscaricarle
  const zone = {}; for (const x of due) for (const [k, y] of Object.entries(ogg(x.zone))) { if (!DISP.test(k)) continue; const q = ogg(y); if (zone[k] && n(q, 't') <= zone[k].t) continue; zone[k] = { t: n(q, 't'), che: q.che === 'web' ? 'web' : 'app', l: [...new Set(arr(q.l).filter((z) => typeof z === 'string' && ZONA.test(z)))].slice(0, 40).sort() }; }
  return { vuoto, azzerato, tolti, viaggi, diari: ordinate(diari), zone: ordinate(zone) };
}
/** Le zone scaricate su altri dispositivi dello stesso tipo e non su questo. */
export const mancanti = (copia, disp, che, qui) => [...new Set(Object.entries(ogg(copia?.zone)).filter(([k, x]) => k !== disp && x.che === che).flatMap(([, x]) => x.l))].filter((z) => !qui.includes(z)).sort();
