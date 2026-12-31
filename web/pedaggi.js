// Pedaggio stimato di un percorso: chilometri a pedaggio per la tariffa della concessionaria. È una stima, non il prezzo del casello.
import { dist, proj, decode5 } from './nucleo.js';
import base from './tariffe.js';
let T = base, griglia = null; const Q = .01, ch = (x, y) => Math.floor(x / Q) * 1e5 + Math.floor(y / Q);
/** Tariffe più nuove, se il sito le ha. */
export function aggiorna(t) { if (t?.v === 1 && t.anno >= T.anno && t.base > 0 && Array.isArray(t.tratti) && Array.isArray(t.barriere)) { T = t; griglia = null; } }
export const anno = () => T.anno;
function prepara() {
  griglia = new Map(); T.linee = T.tratti.map((t) => decode5(t[4]));
  T.linee.forEach((l, k) => { for (let j = 1; j < l.length; j++) { const a = l[j - 1], b = l[j], d = dist(a, b), n = Math.max(1, Math.ceil(d / 400)); for (let t = 0; t <= n; t++) { const c = ch(a[0] + (b[0] - a[0]) * t / n, a[1] + (b[1] - a[1]) * t / n); let g = griglia.get(c); if (!g) griglia.set(c, g = new Map()); if (!g.has(k)) g.set(k, new Set()); g.get(k).add(j); } } });
}
/** Il tratto con una tariffa sua che passa da qui, oppure -1. */
function quale(p) {
  let m = -1, dm = 300; for (let x = -1; x <= 1; x++) for (let y = -1; y <= 1; y++) { const g = griglia.get(ch(p[0] + x * Q, p[1] + y * Q)); if (g) for (const [k, js] of g) for (const j of js) { const [, d] = proj(p, T.linee[k][j - 1], T.linee[k][j]); if (d < dm) { dm = d; m = k; } } } return m;
}
const LIBERE = /^(A\s?(2|19|29|34|5[0-5]|90|91)(\D|$)|RA)/, AUTOSTRADA = /^A\s?\d/;
/**
 * Pedaggio lungo il percorso [r]: tot in euro, e[i] quanto si è speso arrivati al punto i. Se il motore non dice quali tratti sono a pedaggio valgono le autostrade che lo sono.
 * [dentro] è vero per un ricalcolo fatto quando si era già entrati in autostrada: l'ingresso non si paga due volte.
 */
export function pedaggio(r, dentro = false) {
  const n = r.pts.length, e = new Float64Array(n), nulla = { tot: 0, e, km: 0, stimata: false }; if (!r.pedaggio) return nulla; if (!griglia) prepara();
  const segni = r.casello?.some(Boolean) ? r.casello : null; let s = 0, km = 0, k = -2, ultimo = null, stimata = false, barriera = false, iMan = -1; const fissi = new Set(), passate = new Set(), kmDi = new Map(), alle = [];
  for (let i = 1; i < n; i++) {
    const a = r.pts[i - 1], b = r.pts[i], d = (r.cum[i] - r.cum[i - 1]) / 1000, q = [(a[0] + b[0]) / 2, (a[1] + b[1]) / 2]; while (iMan + 1 < r.man.length && r.man[iMan + 1].at <= r.cum[i - 1] + 1) iMan++;
    if (!ultimo || dist(ultimo, q) > 120 || d > .3) { k = quale(q); ultimo = q; } const forza = k >= 0 && !!T.tratti[k][3]; let paga = segni ? segni[i] || forza : false;
    if (!segni) { const ref = r.man[iMan]?.ref ?? '', v = d / Math.max(1e-6, (r.time[i] - r.time[i - 1]) / 3600); paga = (k >= 0 && (AUTOSTRADA.test(ref) || !ref || forza) && v > 55) || (AUTOSTRADA.test(ref) && !LIBERE.test(ref) && !(k < 0 && /^A\s?(3|18)(\D|$)/.test(ref)) && v > 55); }
    if (paga && d > 0) {
      const t = k >= 0 ? T.tratti[k] : null; km += d; s += d * (t ? t[1] : T.base); if (!t && /^A\s?33(\D|$)/.test(r.man[iMan]?.ref ?? '')) stimata = true;
      if (t?.[2]) { const x = (kmDi.get(k) ?? 0) + d; kmDi.set(k, x); if (x > 2 && !fissi.has(k)) { fissi.add(k); if (!dentro || r.cum[i] > 3000) s += t[2]; } }
      T.barriere.forEach((x) => { if (!passate.has(x[0]) && x[1] > Math.min(a[0], b[0]) - .02 && x[1] < Math.max(a[0], b[0]) + .02 && x[2] > Math.min(a[1], b[1]) - .02 && x[2] < Math.max(a[1], b[1]) + .02 && proj([x[1], x[2]], a, b)[1] < 800) { passate.add(x[0]); s += x[3]; if (x[3] < 5) barriera = true; } });
    }
    e[i] = s; alle[i] = paga;
  }
  if (!segni) r.casello = Array.from(alle, Boolean); // serve a chi riprende questo percorso dopo una deviazione
  // l'ingresso in un'autostrada senza barriera di città aggiunge qualche chilometro convenzionale
  if (!dentro && !barriera && !fissi.size && km > 8) { const i = alle.indexOf(true); for (let j = Math.max(0, i); j < n; j++) e[j] += T.fisso; s += T.fisso; }
  if (s < .05) return nulla; const tot = Math.max(.1, Math.round(s * 10) / 10), c = tot / s; for (let i = 0; i < n; i++) e[i] *= c; return { tot, e, km, stimata };
}
/** Quanto si è pagato arrivati a [at] metri dall'inizio. */
export function finoA(p, r, at) { if (!p.tot) return 0; let a = 0, b = r.cum.length - 1; while (a < b) { const m = (a + b + 1) >> 1; if (r.cum[m] <= at) a = m; else b = m - 1; } const c = r.cum[a + 1], t = c > r.cum[a] ? (at - r.cum[a]) / (c - r.cum[a]) : 0; return p.e[a] + ((p.e[a + 1] ?? p.e[a]) - p.e[a]) * Math.max(0, Math.min(1, t)); }
