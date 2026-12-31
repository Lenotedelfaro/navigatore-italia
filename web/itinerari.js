// Gli itinerari da proporre: percorsi già calcolati e percorribili, mai inventati. Nessun accesso alla pagina: si prova anche da solo.
import { ang, dir, nomeVia } from './nucleo.js';

/** Nome e ordine. Il colore sta in stile.css, uguale per la riga sulla mappa e per il riquadro. */
export const NOMI = { c: 'Consigliato', d: 'Alternativa', n: 'No autostrade' };
/** I colori delle strade mentre si sceglie: diversi anche per chi distingue male il rosso dal verde, perché cambia pure quanto sono chiari. */
export const COLORI = { chiaro: { c: '#1450ff', a: '#0a7d3c', b: '#8a2bd0', n: '#d96400', d: '#c2185b' }, scuro: { c: '#5aa2ff', a: '#35c47c', b: '#c08bff', n: '#ff9d42', d: '#ff7aad' } };
/** Che cosa conta di più per chi guida: quanti euro vale un'ora in meno. */
export const PESI = { tempo: 40, equilibrio: 15, spesa: 5 };
const A_SENZA_VEICOLO = .1; // euro al chilometro, solo per mettere in fila i percorsi: non si mostra mai

/** Quota di strada che è davvero autostrada. TomTom segna così anche le superstrade: vale solo se lo dice pure la sigla, o se si paga. */
export function quota(r) {
  if (r.quotaA != null) return r.quotaA; if (r.tratti) return r.quotaA = r.tratti.reduce((s, t) => s + quota(t) * t.metri, 0) / (r.metri || 1); const segni = r.mot, n = r.pts.length; let s = 0, k = 0, si = false; r.primaA = 0;
  for (let i = 1; i < n; i++) {
    while (k < r.man.length && r.man[k].at <= r.cum[i - 1] + 1) { const f = r.man[k++].ref ?? ''; if (/^(A|RA)\s?\d/.test(f)) si = true; else if (f && !/^(E|T)\s?\d/.test(f) || !f && !segni) si = false; }
    if (r.motVero ? segni[i] : segni ? segni[i] && (si || r.casello?.[i]) : si || r.casello?.[i]) { s += r.cum[i] - r.cum[i - 1]; if (r.cum[i - 1] - r.primaA < 400) r.primaA = r.cum[i]; }
  }
  return r.quotaA = r.metri ? s / r.metri : 0;
}
/** Metri di autostrada (o a pedaggio) e quanti di questi sono subito alla partenza: chi c'è già dentro deve pur arrivare all'uscita. */
export function dentro(r, pagate) {
  if (!pagate) { const q = quota(r); return [q * r.metri, r.primaA ?? 0]; } if (!r.pedaggio) return [0, 0]; if (!r.casello) return [r.metri, 0];
  let s = 0, p = 0; for (let i = 1; i < r.pts.length; i++) if (r.casello[i]) { s += r.cum[i] - r.cum[i - 1]; if (r.cum[i - 1] - p < 400) p = r.cum[i]; } return [s, p];
}
/** Curve strette: la strada gira più di 50 gradi in 60 metri, lontano dagli incroci e dalle rotatorie. È una stima dalla forma della strada. */
export function curve(r) {
  if (r.nCurve != null) return r.nCurve; const n = r.pts.length, at = r.man.map((m) => m.at); let c = 0, ultima = -1e9, k = 0;
  const giro = new Float64Array(n); for (let i = 1; i < n - 1; i++) giro[i] = r.cum[i] - r.cum[i - 1] > .5 && r.cum[i + 1] - r.cum[i] > .5 ? ang(dir(r.pts[i - 1], r.pts[i]), dir(r.pts[i], r.pts[i + 1])) : 0;
  let j = 1, s = 0; for (let i = 1; i < n - 1; i++) { s += giro[i]; while (r.cum[i] - r.cum[j] > 60) s -= giro[j++]; while (k < at.length && at[k] < r.cum[i] - 120) k++; if (Math.abs(s) > 50 && r.cum[i] - ultima > 90 && !(at[k] <= r.cum[i] + 90)) { c++; ultima = r.cum[i]; } }
  return r.nCurve = c;
}
const cella = (p) => Math.round(p[0] / .004) * 1e5 + Math.round(p[1] / .003), dove = new WeakMap();
function celle(r) { let s = dove.get(r); if (s) return s; s = new Set(); if (r.tratti) { for (const t of r.tratti) for (const c of celle(t)) s.add(c); dove.set(r, s); return s; } for (let i = 1; i < r.pts.length; i++) { const a = r.pts[i - 1], b = r.pts[i], n = Math.max(1, Math.ceil((r.cum[i] - r.cum[i - 1]) / 250)); for (let k = 0; k <= n; k++) s.add(cella([a[0] + (b[0] - a[0]) * k / n, a[1] + (b[1] - a[1]) * k / n])); } dove.set(r, s); return s; }
/** Quanta strada hanno in comune due percorsi, da 0 a 1. */
export function comune(a, b) { const x = celle(a), y = celle(b); if (!x.size || !y.size) return 0; let n = 0; for (const c of x) if (y.has(c)) n++; return n / Math.min(x.size, y.size); }
/** Lo stesso viaggio con differenze che non si notano. */
export const uguali = (a, b, quanto = .88) => a === b || Math.abs(a.metri - b.metri) < Math.max(300, a.metri * .15) && comune(a, b) > quanto;

/** I numeri di un percorso. [costo] è quello di auto.js: { v, q, f, p, ped, senza, tot }, null a piedi. */
export const voce = (r, costo) => ({ r, q: quota(r), curve: curve(r), ped: costo?.ped ?? 0, senza: !!costo?.senza, tot: costo?.v && costo.tot != null ? costo.tot : null, costo });
/** Le strade principali nell'ordine in cui si fanno, con i chilometri: [{ nome, metri }]. Restano fuori quelle di pochi metri. */
export function strade(r, quante = 6) {
  const m = new Map(); for (const t of r.tratti ?? [r]) (t.man ?? []).forEach((x, i) => { const nome = x.ref || nomeVia(x), l = (t.man[i + 1]?.at ?? t.metri) - x.at; if (nome && l > 0) { if (!m.has(nome)) m.set(nome, { nome, metri: 0 }); m.get(nome).metri += l; } });
  const tutte = [...m.values()], poco = Math.max(300, r.metri * .03), lunghe = [...tutte].sort((a, b) => b.metri - a.metri), scelte = new Set(lunghe.filter((x) => x.metri >= poco).slice(0, quante)); if (!scelte.size && lunghe.length) scelte.add(lunghe[0]); return tutte.filter((x) => scelte.has(x));
}
/** Le stesse strade in poche lettere, «SS90, A16, A1»: se non ci stanno tutte restano le più lunghe. */
export function inBreve(r, lettere = 22) { for (let n = 4; n > 1; n--) { const s = strade(r, n).map((x) => x.nome).join(', '); if (s.length <= lettere) return s; } return strade(r, 1)[0]?.nome ?? ''; }
/** Due tratti come una strada sola. */
export function somma(a, b) {
  const lungo = a.metri >= b.metri ? a : b, metri = a.metri + b.metri;
  return { tratti: [a, b], metri, secondi: a.secondi + b.secondi, ritardo: a.ritardo >= 0 && b.ritardo >= 0 ? a.ritardo + b.ritardo : -1, pedaggio: a.pedaggio || b.pedaggio, autostrada: a.autostrada || b.autostrada, sterrati: (a.sterrati || 0) + (b.sterrati || 0), via: lungo.via, ref: lungo.ref, quotaA: metri ? (quota(a) * a.metri + quota(b) * b.metri) / metri : 0, nCurve: curve(a) + curve(b) };
}
/** Il viaggio con una fermata: ogni strada fino alla sosta, e da lì la più veloce. [costo] riceve i due tratti. */
export function coppie(la, lb, costo) { const b = min(lb, (r) => r.secondi); return la.map((a) => voce(somma(a, b), costo(a, b))); }
/** Quanto pesa un percorso: spesa, tempo e curve insieme. Il più basso è il migliore. */
export const punti = (x, ora) => (x.tot ?? x.ped + x.r.metri / 1000 * A_SENZA_VEICOLO) + x.r.secondi / 3600 * ora + x.curve * .05 + (x.r.sterrati > 50 ? x.r.sterrati / 200 : 0);
const min = (l, f) => l.reduce((a, b) => f(b) < f(a) ? b : a);

/**
 * Mette in fila le strade trovate, fino a quattro: prima la consigliata, poi le altre dalla più veloce, ognuna con il suo pregio. Non se ne scarta nessuna,
 * tranne i doppioni. Restituisce [{ k, nome, anche, x }]: [k] dà il colore, [anche] dice che cosa altro è la consigliata.
 */
export function scegli(voci, peso = 'equilibrio') {
  const ora = PESI[peso] ?? PESI.equilibrio, v = []; if (!voci.length) return [];
  for (const x of [...voci].sort((a, b) => punti(a, ora) - punti(b, ora))) if (!v.some((y) => uguali(y.r, x.r, .95))) v.push(x);
  const veloce = min(v, (x) => x.r.secondi), t = veloce.r.secondi;
  // la strada che si propone da sola non può far perdere troppo tempo: al massimo il 15% in più della più veloce, mai oltre venti minuti
  const c = peso === 'equilibrio' ? v.find((x) => x.r.secondi <= t + Math.min(1200, Math.max(300, t * .15))) : v[0], l = [c, ...v.filter((x) => x !== c).sort((a, b) => a.r.secondi - b.r.secondi).slice(0, 3)];
  const conA = l.some((x) => x.q > .25), conP = l.some((x) => x.r.pedaggio), sola = (x, f, meno = 1) => l.every((y) => y === x || f(x) < f(y) * meno), spesa = (x) => x.tot ?? 1e9, usati = new Set(), presi = new Set();
  const pregi = (x) => [conA && x.q < .01 && !x.r.pedaggio && NOMI.n, conP && !x.r.pedaggio && 'Senza pedaggio', x === veloce && 'Più veloce', sola(x, (y) => y.r.metri, .95) && 'Più corto', sola(x, spesa, .97) && 'Meno spesa', !conA && sola(x, (y) => y.curve, .8) && 'Meno curve', x.r.ref && x.r.ref !== c.r.ref && 'Via ' + x.r.ref].filter(Boolean);
  const anche = l.length > 1 ? pregi(c).find((n) => n !== 'Più veloce' && !n.startsWith('Via ')) ?? '' : ''; if (anche && c !== veloce) usati.add(anche);
  return l.map((x, i) => {
    if (!i) return { k: 'c', nome: NOMI.c, anche: c === veloce ? '' : anche, x };
    const nome = pregi(x).find((n) => !usati.has(n)) ?? NOMI.d; usati.add(nome); const k = nome === NOMI.n ? 'n' : ['a', 'b', 'd'].find((k) => !presi.has(k)); presi.add(k); return { k, nome, anche: '', x };
  });
}
/** Quanti secondi in più del più veloce. */
export const ritardo = (l, s) => s.x.r.secondi - Math.min(...l.map((v) => v.x.r.secondi));
/** Perché è la consigliata, contro la più veloce o, se è lei, contro la più economica. { t: secondi in più, e: euro in meno } oppure null. */
export function perche(l) {
  const c = l.find((v) => v.k === 'c')?.x, altre = l.filter((v) => v.k !== 'c').map((v) => v.x); if (!c || !altre.length) return null; const spesa = (x) => x.tot ?? x.ped, v = min(altre, (x) => x.r.secondi);
  const con = (x) => ({ contro: x, t: c.r.secondi - x.r.secondi, e: spesa(x) - spesa(c), curve: x.curve - c.curve });
  if (v.r.secondi < c.r.secondi - 60) return con(v); const e = min(altre, spesa); return spesa(e) < spesa(c) - .3 ? con(e) : { contro: null, t: 0, e: 0, curve: 0 };
}
