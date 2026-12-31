// Code in viaggio: ogni tanto si chiede di nuovo il traffico e si guarda se la strada scelta conviene ancora. Nessun accesso alla pagina: si prova anche da solo.
import { puntoA, dist, nomeVia, chiudi } from './nucleo.js';
import { comune, somma } from './itinerari.js';

export const OGNI = 270000, MINIMO = 8000; // ogni quattro minuti e mezzo, finché mancano almeno otto chilometri

/** Il pezzo di un percorso fra due distanze: senza la seconda, quello che resta fino all'arrivo. */
export function tra(r, da, a = r.metri) {
  const pts = [puntoA(r, da).p]; for (let i = 1; i < r.pts.length; i++) if (r.cum[i] > da && r.cum[i] < a) pts.push(r.pts[i]); pts.push(puntoA(r, a).p);
  const cum = [0]; for (let k = 1; k < pts.length; k++) cum.push(cum[k - 1] + dist(pts[k - 1], pts[k])); return { pts, cum, metri: cum.at(-1) };
}
/** Quello che resta del percorso che si sta seguendo, come una strada intera: [secondi] sono quelli che mancano secondo la guida. */
export function resto(r, at, secondi) {
  let k = 1; while (k < r.pts.length - 1 && r.cum[k] <= at) k++; const l = r.cum[k] - r.cum[k - 1], t = r.time[k - 1] + (l ? (r.time[k] - r.time[k - 1]) * Math.max(0, at - r.cum[k - 1]) / l : 0), da = (a) => a && [a[k], ...Array.from(a).slice(k)], casello = da(r.casello), mot = da(r.mot), prima = r.man.filter((m) => m.at <= at).at(-1);
  return chiudi({ pts: [puntoA(r, at).p, ...r.pts.slice(k)], cum: [0, ...r.cum.slice(k).map((c) => c - at)], time: [0, ...r.time.slice(k).map((x) => x - t)], limit: da(r.limit), sterrato: da(r.sterrato), casello, mot, motVero: r.motVero, metri: r.metri - at, secondi, ritardo: -1, pedaggio: casello ? casello.some(Boolean) : r.pedaggio, autostrada: mot ? mot.some(Boolean) : r.autostrada,
    man: [...(prima ? [{ ...prima, idx: 0 }] : []), ...r.man.filter((m) => m.at > at).map((m) => ({ ...m, idx: m.idx - k + 1 }))] });
}
/** La stessa strada, quasi metro per metro. */
export const stessa = (a, b) => Math.abs(a.metri - b.metri) < Math.max(150, a.metri * .02) && comune(a, b) > .95;
/** Il tratto più lungo di [r] che [b] non fa: [da, a] in metri, oppure null. */
export function diverso(r, b) {
  const casella = (p) => [Math.round(p[0] / .004), Math.round(p[1] / .003)], griglia = new Map(); // i punti di b per caselle, per non cercare ogni volta su tutta la strada
  for (let i = 1; i < b.pts.length; i++) { const [x, y] = b.pts[i - 1], [u, v] = b.pts[i], n = Math.max(1, Math.ceil((b.cum[i] - b.cum[i - 1]) / 60)); for (let k = 0; k <= n; k++) { const p = [x + (u - x) * k / n, y + (v - y) * k / n], c = casella(p).join(); if (!griglia.has(c)) griglia.set(c, []); griglia.get(c).push(p); } }
  const vicino = (p) => { const [x, y] = casella(p); for (const i of [0, -1, 1]) for (const j of [0, -1, 1]) if (griglia.get([x + i, y + j].join())?.some((q) => dist(p, q) < 90)) return true; return false; };
  const passo = Math.max(100, r.metri / 200); let da = null, m = null; const chiudi = (a) => { if (da != null && (!m || a - da > m[1] - m[0])) m = [da, a]; da = null; };
  for (let at = 0; at <= r.metri; at += passo) if (vicino(puntoA(r, at).p)) chiudi(at); else da ??= at;
  chiudi(r.metri); return m && m[1] - m[0] > 300 ? m : null;
}
/**
 * Quanto ci vuole adesso per la strada che si sta facendo, e quali altre ci sono. [chiedi](da, a, direzione) restituisce i percorsi con il traffico di adesso.
 * La strada in corso, se il servizio non la propone più, si misura passando da un punto che ha solo lei. Se nemmeno così torna uguale, [mia] è null: non si inventa un tempo.
 */
export async function guarda(r, at, p, rotta, chiedi) {
  const qui = tra(r, at), a = r.pts.at(-1), rs = await chiedi(p, a, rotta); if (!rs.length) return null; const mia = rs.find((x) => stessa(qui, x)); if (mia) return { mia, altre: rs.filter((x) => x !== mia) };
  const d = diverso(qui, rs.reduce((x, y) => y.secondi < x.secondi ? y : x)); if (!d) return { mia: null, altre: rs };
  const m = (d[0] + d[1]) / 2, q = puntoA(qui, m), x = (await chiedi(p, q.p, rotta)).find((x) => stessa(tra(qui, 0, m), x)); if (!x) return { mia: null, altre: rs };
  const y = (await chiedi(q.p, a, q.dir)).find((x) => stessa(tra(qui, m), x)); return { mia: y ? unisci(x, y) : null, altre: rs };
}
function unisci(x, y) { return { ...somma(x, y), code: [...(x.code ?? []), ...(y.code ?? []).map((c) => ({ ...c, at: c.at + x.metri }))] }; }

/** La coda che pesa di più: { minuti, dove } oppure null. */
export function peggiore(mia, r, at) {
  const c = (mia?.code ?? []).filter((x) => x.ritardo >= 60); if (!c.length) return null; const p = c.reduce((a, b) => b.ritardo > a.ritardo ? b : a);
  const dove = at + p.at + 5, u = [...r.man].reverse().find((k) => k.at <= dove); return { minuti: Math.round(Math.max(p.ritardo, mia.ritardo) / 60), dove: u ? u.ref || nomeVia(u) || '' : '', fra: p.at };
}
const vocale = (s) => /^[AEIOUÀÈÉÌÒÙ]/i.test(s);
/** «sull’A16», «sulla SS96», «su Via Roma» */
export const sulla = (s) => !s ? 'più avanti' : /^(A|E)\s?\d/.test(s) ? 'sull’' + s : /^(SS|SP|SR|RA|SC|S)\s?\d/.test(s) ? (/^RA/.test(s) ? 'sul ' : 'sulla ') + s : 'su ' + s;
/** «per l’A16», «per la SS96», «per Via Roma» */
export const perLa = (s) => /^(A|E)\s?\d/.test(s) ? 'per l’' + s : /^(SS|SP|SR|SC|S)\s?\d/.test(s) ? 'per la ' + s : /^RA/.test(s) ? 'per il ' + s : 'per ' + s;
/** La strada più lunga nel pezzo che cambia: serve a dire di dove si passa. */
export function nome(b, d) {
  if (!d) return ''; const m = new Map(); b.man.forEach((x, i) => { const da = Math.max(d[0], x.at), a = Math.min(d[1], b.man[i + 1]?.at ?? b.metri), n = x.ref || nomeVia(x); if (n && a > da) m.set(n, (m.get(n) ?? 0) + a - da); }); return [...m].sort((x, y) => y[1] - x[1])[0]?.[0] ?? '';
}
/** Quanto manca prima del bivio: chi ci è già sopra non fa in tempo a decidere. */
export const bivio = (b, qui) => diverso(b, qui)?.[0] ?? null;
