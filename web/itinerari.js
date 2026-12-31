// I quattro itinerari: si scelgono fra percorsi già calcolati e percorribili, mai inventati. Nessun accesso alla pagina: si prova anche da solo.
import { ang, dir } from './nucleo.js';

/** Nome e ordine. Il colore sta in stile.css, uguale per la riga sulla mappa e per il riquadro. */
export const NOMI = { c: 'Consigliato', a: 'Autostrada', b: 'Bilanciato', d: 'Alternativa', n: 'No autostrade' };
/** I colori delle strade mentre si sceglie: diversi anche per chi distingue male il rosso dal verde, perché cambia pure quanto sono chiari. */
export const COLORI = { chiaro: { c: '#1450ff', a: '#0a7d3c', b: '#8a2bd0', n: '#d96400', d: '#c2185b' }, scuro: { c: '#5aa2ff', a: '#35c47c', b: '#c08bff', n: '#ff9d42', d: '#ff7aad' } };
const ORDINE = ['c', 'a', 'b', 'd', 'n'];
/** Che cosa conta di più per chi guida: quanti euro vale un'ora in meno. */
export const PESI = { tempo: 40, equilibrio: 15, spesa: 5 };
const A_SENZA_VEICOLO = .1; // euro al chilometro, solo per mettere in fila i percorsi: non si mostra mai

/** Quota di strada che è davvero autostrada. TomTom segna così anche le superstrade: vale solo se lo dice pure la sigla, o se si paga. */
export function quota(r) {
  if (r.quotaA != null) return r.quotaA; if (r.tratti) return r.quotaA = r.tratti.reduce((s, t) => s + quota(t) * t.metri, 0) / (r.metri || 1); const segni = r.mot, n = r.pts.length; let s = 0, k = 0, si = false;
  for (let i = 1; i < n; i++) {
    while (k < r.man.length && r.man[k].at <= r.cum[i - 1] + 1) { const f = r.man[k++].ref ?? ''; if (/^(A|RA)\s?\d/.test(f)) si = true; else if (f && !/^(E|T)\s?\d/.test(f) || !f && !segni) si = false; }
    if (r.motVero ? segni[i] : segni ? segni[i] && (si || r.casello?.[i]) : si || r.casello?.[i]) s += r.cum[i] - r.cum[i - 1];
  }
  return r.quotaA = r.metri ? s / r.metri : 0;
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
/** Due tratti come una strada sola. */
export function somma(a, b) {
  const lungo = a.metri >= b.metri ? a : b, metri = a.metri + b.metri;
  return { tratti: [a, b], metri, secondi: a.secondi + b.secondi, ritardo: a.ritardo >= 0 && b.ritardo >= 0 ? a.ritardo + b.ritardo : -1, pedaggio: a.pedaggio || b.pedaggio, autostrada: a.autostrada || b.autostrada, sterrati: (a.sterrati || 0) + (b.sterrati || 0), via: lungo.via, ref: lungo.ref, quotaA: metri ? (quota(a) * a.metri + quota(b) * b.metri) / metri : 0, nCurve: curve(a) + curve(b) };
}
/** Il viaggio con una fermata: ogni coppia di strade, prima e dopo la sosta, è una strada sola. [costo] riceve i due tratti. */
export function coppie(la, lb, costo, peso) {
  const buone = (l) => scegli(l.map((r) => voce(r, costo(r))), peso).map((v) => v.x.r), o = [];
  for (const a of buone(la)) for (const b of buone(lb)) o.push(voce(somma(a, b), costo(a, b)));
  return o;
}
/** Quanto pesa un percorso: spesa, tempo e curve insieme. Il più basso è il migliore. */
export const punti = (x, ora) => (x.tot ?? x.ped + x.r.metri / 1000 * A_SENZA_VEICOLO) + x.r.secondi / 3600 * ora + x.curve * .05 + (x.r.sterrati > 50 ? x.r.sterrati / 200 : 0);
const min = (l, f) => l.reduce((a, b) => f(b) < f(a) ? b : a);

/**
 * Sceglie fino a quattro strade diverse fra le voci date, dalla consigliata. Se l'autostrada non serve sono le quattro più funzionali, chiamate con il loro pregio.
 * Restituisce [{ k, nome, anche, x }]: [anche] dice in che cosa altro è la prima la consigliata.
 */
export function scegli(voci, peso = 'equilibrio') {
  const ora = PESI[peso] ?? PESI.equilibrio, v = []; if (!voci.length) return [];
  const fila = [...voci].sort((a, b) => punti(a, ora) - punti(b, ora)), nuove = (quanto) => { for (const x of fila) if (!v.includes(x) && !v.some((y) => uguali(y.r, x.r, quanto))) v.push(x); }; nuove(.8);
  if (peso === 'equilibrio') { // la strada che si propone da sola non può far perdere troppo tempo: al massimo il 15% in più della più veloce, mai oltre venti minuti
    const t = min(v, (x) => x.r.secondi).r.secondi, i = v.findIndex((x) => x.r.secondi <= t + Math.min(1200, Math.max(300, t * .15))); v.unshift(...v.splice(i, 1)); }
  let alte = v.filter((x) => x.q > .6); const tutta = !!alte.length; if (!tutta) alte = v.filter((x) => x.q > .25); if (!alte.length && v.length < 4) nuove(.88); // senza autostrada vanno bene anche strade che si somigliano di più
  const o = { c: v[0] }, nomi = {}, spesa = (x) => x.tot ?? x.ped, liberi = v.filter((x) => x.q < .01 && !x.r.pedaggio); let anche = '';
  if (alte.length) {
    o.a = tutta ? min(alte, (x) => x.r.secondi) : min(alte, (x) => -x.q); if (!tutta) nomi.a = 'Più autostrada'; const nomeA = nomi.a ?? NOMI.a; if (liberi.length) o.n = min(liberi, (x) => punti(x, ora));
    const presi = new Set(Object.values(o)), miste = v.filter((x) => !presi.has(x) && x.q >= .1 && !Object.values(o).some((y) => y.r.secondi <= x.r.secondi && spesa(y) <= spesa(x))); if (miste.length) o.b = miste[0]; else if (o.c !== o.a && o.c !== o.n) { /* la consigliata è già la via di mezzo */ anche = 'Bilanciato'; }
    if (o.a === o.c) { delete o.a; anche = nomeA; } if (o.n === o.c) { delete o.n; anche = NOMI.n; }
    const ora4 = new Set(Object.values(o)), altre = v.filter((x) => !ora4.has(x)); if (ora4.size < 4 && altre.length) { o.d = altre[0]; const s = o.d.r.ref; nomi.d = !o.d.r.pedaggio && [o.c, o.a, o.b, o.n].every((x) => !x || x.r.pedaggio) ? 'Senza pedaggio' : s && Object.values(o).every((x) => x === o.d || x.r.ref !== s) ? 'Via ' + s : 'Alternativa'; }
  } else {
    const tutti = v.slice(0, 4), k = ['c', 'a', 'b', 'd'], usati = new Set(); tutti.forEach((x, i) => { o[k[i]] = x; });
    for (const [n, f] of [['Più veloce', (x) => x.r.secondi], ['Più corto', (x) => x.r.metri], ['Meno curve', (x) => x.curve], ['Meno spesa', (x) => x.tot ?? 1e9]]) { const x = min(tutti, f); if (usati.has(x) || tutti.length < 2 || tutti.some((y) => y !== x && f(y) <= f(x) * 1.005)) continue; usati.add(x); if (x === v[0]) anche = n; else nomi[k[tutti.indexOf(x)]] = n; }
    const gia = new Set(); for (const c of ['a', 'b', 'd']) if (o[c] && !nomi[c]) { const s = o[c].r.ref || ''; nomi[c] = s && !gia.has(s) ? 'Via ' + s : 'Alternativa'; gia.add(s); }
  }
  return ORDINE.filter((k) => o[k]).map((k) => ({ k, nome: nomi[k] ?? NOMI[k], anche: k === 'c' ? anche : '', x: o[k] }));
}
/** Quanti secondi in più del più veloce. */
export const ritardo = (l, s) => s.x.r.secondi - Math.min(...l.map((v) => v.x.r.secondi));
/** Perché è la consigliata, contro la più veloce o, se è lei, contro la più economica. { t: secondi in più, e: euro in meno } oppure null. */
export function perche(l) {
  const c = l.find((v) => v.k === 'c')?.x, altre = l.filter((v) => v.k !== 'c').map((v) => v.x); if (!c || !altre.length) return null; const spesa = (x) => x.tot ?? x.ped, v = min(altre, (x) => x.r.secondi);
  const con = (x) => ({ contro: x, t: c.r.secondi - x.r.secondi, e: spesa(x) - spesa(c), curve: x.curve - c.curve });
  if (v.r.secondi < c.r.secondi - 60) return con(v); const e = min(altre, spesa); return spesa(e) < spesa(c) - .3 ? con(e) : { contro: null, t: 0, e: 0, curve: 0 };
}
