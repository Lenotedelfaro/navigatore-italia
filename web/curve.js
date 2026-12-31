// Curve strette, tornanti e discese ripide lungo il percorso. Le curve si ricavano dalla forma della strada, quindi anche senza rete; la pendenza dalle altezze del terreno, le stesse del rilievo.
// Sono stime, non cartelli: su OpenStreetMap i segnali di curva di tutta Italia sono poche centinaia. Nessun accesso alla pagina: si prova anche da solo.
import { dist, metri, voceMetri } from './nucleo.js';

const DOPO = 120000, K = Math.PI / 180, PASSO = 5, PEZZO = 20000, AVANTI = 8000, LATERALE = 3; // LATERALE: metri al secondo quadrato con cui una curva si fa senza sforzo
const vicini = (d) => d < 95 ? Math.max(10, Math.round(d / 10) * 10) + ' metri' : voceMetri(d); // a pochi metri cinquanta in più o in meno contano
const segmento = (r, m) => { let a = 1, b = r.cum.length - 1; while (a < b) { const c = (a + b) >> 1; if (r.cum[c] < m) a = c + 1; else b = c; } return a; };
/** Punti del percorso a distanza regolare fra [da] e [a]. */
function campiona(r, da, a, passo) {
  const l = []; let i = segmento(r, da); for (let m = da; m <= a; m += passo) { while (i < r.cum.length - 1 && r.cum[i] < m) i++; const q = r.cum[i] - r.cum[i - 1], f = q ? Math.max(0, Math.min(1, (m - r.cum[i - 1]) / q)) : 0, p = r.pts[i - 1], z = r.pts[i]; l.push([p[0] + (z[0] - p[0]) * f, p[1] + (z[1] - p[1]) * f, i]); } return l;
}
/** Dove si svolta a un incrocio lo dice già la guida: lì la strada gira, ma non è una curva. */
const incroci = (r) => r.man.filter((m) => m.tipo !== 'dritto').map((m) => [m.at - 60, m.at + (m.tipo === 'rotatoria' ? 130 : 60)]);

/** Le curve che cominciano fra [da] e [a], in metri dalla partenza. */
export function trova(r, da, a) {
  const da0 = Math.max(0, da - 100), l = campiona(r, da0, Math.min(r.metri, a + 400), PASSO), n = l.length, h = new Float64Array(n), k = new Float64Array(n), s = new Float64Array(n), W = 3, out = []; if (n < 8) return out;
  for (let i = 0; i < n; i++) { const p = l[Math.max(0, i - W)], z = l[Math.min(n - 1, i + W)]; h[i] = Math.atan2((z[0] - p[0]) * Math.cos(p[1] * K), z[1] - p[1]); }
  for (let i = 1; i < n; i++) k[i] = ((h[i] - h[i - 1] + 3 * Math.PI) % (2 * Math.PI)) - Math.PI;
  for (let i = 0; i < n; i++) { let t = 0, c = 0; for (let j = Math.max(1, i - 2); j <= Math.min(n - 1, i + 2); j++) { t += k[j]; c++; } s[i] = t / (c || 1) / PASSO; } // quanto gira ogni metro, in media su 25 metri
  for (let i = 0; i < n;) {
    if (Math.abs(s[i]) < 1 / 150) { i++; continue; } const g = Math.sign(s[i]); let j = i, giro = 0, mx = 0, d = i; while (j < n && Math.sign(s[j]) === g && Math.abs(s[j]) >= 1 / 150) { giro += Math.abs(s[j]) * PASSO; if (Math.abs(s[j]) > mx) { mx = Math.abs(s[j]); d = j; } j++; }
    const c = { da: da0 + i * PASSO, a: da0 + j * PASSO, dove: da0 + d * PASSO, p: l[d].slice(0, 2), giro: giro / K, raggio: 1 / mx, verso: g > 0 ? 'destra' : 'sinistra' }, u = out.at(-1); i = j;
    if (u && u.verso === c.verso && c.da - u.a <= 25) { u.a = c.a; u.giro += c.giro; if (c.raggio < u.raggio) Object.assign(u, { raggio: c.raggio, dove: c.dove, p: c.p }); } else out.push(c);
  }
  const svolte = incroci(r); return out.filter((c) => c.da >= da && c.da < a && c.giro >= 25 && !svolte.some(([x, y]) => c.dove > x && c.dove < y)).map((c) => ({ ...c, v: Math.sqrt(LATERALE * c.raggio), tipo: c.giro >= 135 && c.raggio < 35 ? 'tornante' : c.raggio < 50 && c.giro > 45 ? 'stretta' : 'ampia' }));
}
export const nome = (c) => ({ tornante: 'Tornante a ', stretta: 'Curva stretta a ', ampia: 'Curva a ' })[c.tipo] + c.verso;
/** Oltre questa velocità, in metri al secondo, la curva merita un avviso. Più è ampia più margine c'è; e chi è stato avvisato da poco sa già di essere fra le curve. */
export const troppo = (c, dopo = false) => c.v + (13 + Math.max(0, Math.min(15, (c.raggio - 50) / 4)) + (dopo ? 15 : 0)) / 3.6;
/** A quanti metri dalla curva si parla: il tempo di sentire l'avviso e poi di rallentare senza inchiodare. */
export const quando = (c, v) => Math.min(400, Math.max(v * 6, v * 4 + Math.max(0, v * v - c.v * c.v) / 5));

/** Le curve di un percorso, cercate un pezzo alla volta davanti a chi guida. */
export class Curve {
  constructor(r, soloTornanti = false) { Object.assign(this, { r, soloTornanti, fin: 0, tutte: [], cambiate: false }); }
  /** Guarda avanti da [at]. Vero se ne ha trovate di nuove. */
  avanti(at) {
    let nuove = false; if (at - this.fin > 1000) this.fin = Math.max(0, at - 200);
    while (this.fin < this.r.metri && (this.fin < at + AVANTI || this.fin < at + 60000 && (this.forti.at(-1)?.a ?? -1e9) > this.fin - 400)) { const a = Math.min(this.r.metri + 1, this.fin + PEZZO); this.tutte.push(...trova(this.r, this.fin, a).filter((c) => !this.soloTornanti || c.tipo === 'tornante')); this.fin = a; nuove = true; }
    if (nuove) this.raduna(); return nuove;
  }
  get forti() { return this.tutte.filter((c) => c.tipo !== 'ampia'); }
  /** Tre o più curve forti, a meno di 400 metri una dall'altra, sono una serie: si annuncia una volta sola. */
  raduna() { const l = this.forti; for (let i = 0; i < l.length;) { let j = i + 1; while (j < l.length && l[j].da - l[j - 1].a <= 400) j++; const g = l.slice(i, j); let t = 0; const nt = g.filter((c) => c.tipo === 'tornante').length; for (const c of g) { if (c.tipo === 'tornante') t++; c.serie = g.length > 2 ? g : null; c.conta = c.serie && c.tipo === 'tornante' && nt > 2 ? [t, nt] : null; } i = j; } }
  /** La prossima curva da guardare: quella in cui si è entrati conta fino al suo punto più stretto. */
  prossima(at) { return this.tutte.find((c) => c.dove > at); }
}

/** Che cosa dire: la curva, o tutta la serie che comincia con lei. */
export function frase(c, d, v = 0) {
  const vicina = d < v * 5; // a parole contate: la frase lunga finirebbe dentro la curva
  const g = c.serie?.slice(c.serie.indexOf(c)) ?? [], tra = vicina ? '' : ' tra ' + vicini(d), lungo = g.length ? g.at(-1).a - c.da : 0; if (g.length < 3) return c.tipo === 'ampia' ? `Rallenta, curva a ${c.verso}${tra}.` : `Attenzione, ${nome(c).toLowerCase()}${tra}.`;
  const t = g.filter((x) => x.tipo === 'tornante').length, per = voceMetri(lungo > 1500 ? Math.round(lungo / 1000) * 1000 : lungo);
  return t > 2 && t * 2 >= g.length ? `Attenzione, ${t} tornanti in ${per}.` + (vicina ? '' : ` ${c.tipo === 'tornante' ? 'Il primo' : 'Prima una curva stretta'} a ${c.verso}${tra}.`) : `Attenzione, curve strette per ${per}.` + (vicina ? '' : ` ${c.tipo === 'tornante' ? 'Prima un tornante' : 'La prima'} a ${c.verso}${tra}.`);
}
export const scritta = (c, d) => [nome(c), `tra ${metri(Math.max(10, d))}${c.conta ? `, ${c.conta[0]} di ${c.conta[1]}` : ''}`];

/** Decide, a ogni posizione, se c'è da avvisare. Ricorda le curve già dette anche quando il percorso si ricalcola. */
export class Avvisi {
  constructor() { this.dette = []; this.ultima = -1e9; }
  detta(c) { return this.dette.some((p) => dist(p, c.p) < 40); }
  /** [occupata]: la guida sta già parlando. Restituisce { c, d, di }: la curva da mostrare, fra quanto, e che cosa dire. */
  guarda(curve, at, v, ora, occupata) {
    const poco = ora - this.ultima < DOPO; let vista = null;
    for (const c of curve.tutte) {
      if (c.dove <= at) continue; const d = Math.max(0, c.da - at); if (d > 450) break; const gia = this.detta(c), corre = v > troppo(c, poco), qui = d < quando(c, v);
      // dentro una serie già annunciata si vedono i tornanti, e le altre curve solo se si corre
      if (!vista && gia && (c === this.mostra || d <= Math.max(100, v * 7) && (c.tipo === 'tornante' || v > troppo(c)))) vista = { c, d };
      if (gia && !(corre && poco === false && !c.ripetuta) || !corre || !qui || d < v * 3 || ora - this.ultima < 12000) continue; // chi va già piano non viene disturbato, e un avviso troppo tardi distrarrebbe e basta
      if (occupata && d > v * 4) break; this.ultima = ora; this.mostra = c; if (gia) { c.ripetuta = true; return { c, d, di: `Rallenta, ${nome(c).toLowerCase()}.` }; }
      const g = c.serie ? c.serie.slice(c.serie.indexOf(c)) : [], l = g.length > 2 ? g : [c]; for (const x of l) this.dette.push(x.p); if (this.dette.length > 400) this.dette.splice(0, 200); c.ripetuta = true; return { c, d, di: frase(c, d, v) };
    } return vista;
  }
}

// --- discese ---
const Z = 11, LATO = 2 ** Z * 256, FINESTRA = 10, OGNI = 20, tessere = new Map(); // riquadri da circa 14 km, 120 kB l'uno: più fitti non danno pendenze migliori
const indirizzo = (x, y) => `https://s3.amazonaws.com/elevation-tiles-prod/terrarium/${Z}/${x}/${y}.png`;
/** PNG a colori pieni, letto a mano: passando dalla tela alcuni telefoni cambiano di poco i colori, e un poco qui sono centinaia di metri. */
export async function altezze(dati) {
  const v = new DataView(dati), b = new Uint8Array(dati), W = v.getUint32(16), H = v.getUint32(20), n = b[25] === 6 ? 4 : 3, pezzi = []; if (b[24] !== 8 || b[25] !== 2 && b[25] !== 6 || b[28]) throw new Error('altezze non leggibili');
  for (let o = 8; o < b.length;) { const l = v.getUint32(o); if (v.getUint32(o + 4) === 0x49444154) pezzi.push(b.subarray(o + 8, o + 8 + l)); o += 12 + l; }
  const d = new Uint8Array(await new Response(new Blob(pezzi).stream().pipeThrough(new DecompressionStream('deflate'))).arrayBuffer()), R = W * n, q = new Float32Array(W * H); let su = new Uint8Array(R);
  for (let y = 0; y < H; y++) { const f = d[y * (R + 1)], g = d.subarray(y * (R + 1) + 1, (y + 1) * (R + 1)); for (let i = 0; i < R; i++) { const a = i >= n ? g[i - n] : 0, s = su[i], c = i >= n ? su[i - n] : 0; let p = 0; if (f === 1) p = a; else if (f === 2) p = s; else if (f === 3) p = (a + s) >> 1; else if (f === 4) { const e = a + s - c, A = Math.abs(e - a), S = Math.abs(e - s), C = Math.abs(e - c); p = A <= S && A <= C ? a : S <= C ? s : c; } g[i] = g[i] + p; } for (let x = 0; x < W; x++) q[y * W + x] = g[x * n] * 256 + g[x * n + 1] + g[x * n + 2] / 256 - 32768; su = g; } return q;
}
function tessera(x, y, prendi) { const k = x + '/' + y; let t = tessere.get(k); if (!t) { t = prendi(indirizzo(x, y)).then(altezze); t.catch(() => tessere.delete(k)); tessere.set(k, t); if (tessere.size > 8) tessere.delete(tessere.keys().next().value); } return t; }
async function quote(l, prendi) {
  const o = new Float64Array(l.length); for (let i = 0; i < l.length; i++) { const p = l[i], X = (p[0] + 180) / 360 * LATO - .5, Y = (1 - Math.asinh(Math.tan(p[1] * K)) / Math.PI) / 2 * LATO - .5, x = Math.floor(X), y = Math.floor(Y), f = X - x, g = Y - y; for (const [dx, dy, w] of [[0, 0, (1 - f) * (1 - g)], [1, 0, f * (1 - g)], [0, 1, (1 - f) * g], [1, 1, f * g]]) { const a = x + dx, c = y + dy; o[i] += (await tessera(a >> 8, c >> 8, prendi))[(c & 255) * 256 + (a & 255)] * w; } } return o;
}
const VELOCE = /^(A|RA)\s?\d/;
/** Le discese ripide che cominciano fra [da] e [a]: almeno 400 metri, almeno il 7% in media. Autostrade e superstrade restano fuori: gallerie e viadotti non seguono il terreno. */
export async function discese(r, da, a, prendi) {
  const da0 = Math.max(0, da - 600), l = campiona(r, da0, Math.min(r.metri, a + 4000), OGNI), n = l.length, out = [], svelta = (i) => { const at = da0 + i * OGNI, m = r.man.findLast((x) => x.at <= at); return !!r.mot?.[l[i][2]] || VELOCE.test(m?.ref ?? '') || r.limit[l[i][2]] >= 100; }, no = new Uint8Array(n); for (let i = 0; i < n; i++) no[i] = svelta(i) ? 1 : 0; if (no.every(Boolean)) return out;
  const usa = l.filter((_, i) => !no[i]), alt = await quote(usa, prendi), q = new Float64Array(n); { let j = 0; for (let i = 0; i < n; i++) q[i] = no[i] ? NaN : alt[j++]; }
  const p = new Float64Array(n).fill(NaN); for (let i = 0; i < n; i++) { let x = 0, y = 0, xy = 0, xx = 0, c = 0; for (let j = Math.max(0, i - FINESTRA); j <= Math.min(n - 1, i + FINESTRA); j++) { if (Number.isNaN(q[j])) continue; const u = (j - i) * OGNI; x += u; y += q[j]; xy += u * q[j]; xx += u * u; c++; } if (c > FINESTRA) p[i] = (c * xy - x * y) / (c * xx - x * x) * 100; }
  for (let i = 0; i < n;) {
    if (!(p[i] < -6)) { i++; continue; } let j = i, buco = 0, fine = i; while (j < n && buco <= 5) { if (p[j] < -6) { fine = j; buco = 0; } else buco++; j++; } // un respiro sotto i cento metri non la interrompe
    const lungo = (fine - i) * OGNI, media = (q[i] - q[fine]) / lungo * 100, c = { da: da0 + i * OGNI, a: da0 + fine * OGNI, pendenza: Math.round(media), p: l[i].slice(0, 2) }; let ripidissima = 0, salita = 0; for (let k = i; k <= fine; k++) if (p[k] < -20) ripidissima++; for (let k = Math.max(0, i - 25); k < i; k++) if (p[k] > 12) salita++; i = Math.max(j, i + 1);
    // un muro, o una salita forte subito prima di una discesa forte, è il monte sopra una galleria
    if (lungo >= 400 && media >= 7 && !ripidissima && !salita && c.da >= da && c.da < a) out.push(c);
  } return out;
}
export const frasePendio = (c, d) => `Discesa ripida tra ${voceMetri(d)}, per ${voceMetri(c.a - c.da)}. Usa una marcia bassa.`;
export const scrittaPendio = (c, d) => ['Discesa ripida', `tra ${metri(Math.max(10, d))}, circa ${c.pendenza}% per ${metri(c.a - c.da)}`];
