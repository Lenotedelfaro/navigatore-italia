// Il diario dei chilometri: resta in questo browser.
let dati = {}; try { dati = JSON.parse(localStorage['nav.diario'] ?? '{}'); } catch { /* vuoto */ }
dati.mesi ??= {}; dati.comuni ??= {};
// «presi» sono le statistiche degli altri dispositivi, arrivate con la copia su Drive: ognuno tiene le sue e qui si sommano
let griglia = null, nomi = [], righe = null, ora = 0, guardato = 0, salvato = 0;
const salva = () => { salvato = Date.now(); try { localStorage['nav.diario'] = JSON.stringify(dati); } catch { /* solo per questa visita */ } };
addEventListener('pagehide', salva);
/** Griglia dei comuni: celle di mezzo chilometro, funziona senza rete. */
let attesa = null;
export const pronto = () => attesa ??= (async () => {
  const [g, n] = await Promise.all([fetch('assets/comuni/griglia.bin').then((r) => r.arrayBuffer()), fetch('assets/comuni/nomi.json').then((r) => r.json())]);
  const b = new Uint8Array(g), v = new DataView(g), R = v.getInt32(0, true), C = v.getInt32(4, true); let p = 8; const vi = () => { let x = 0, s = 0; for (;;) { const y = b[p++]; x |= (y & 127) << s; if (y < 128) return x; s += 7; } };
  righe = new Int32Array(R); for (let i = 0; i < R; i++) { righe[i] = p; let k = 0; while (k < C) { vi(); k += vi(); } } griglia = b; nomi = n;
})();
export function comune(lat, lon) {
  if (!griglia) return 0; const r = Math.floor((lat - 35.4) / .005), c = Math.floor((lon - 6.6) / .006); if (r < 0 || c < 0 || r >= righe.length || c >= 2000) return 0;
  let p = righe[r], k = 0; const vi = () => { let x = 0, s = 0; for (;;) { const y = griglia[p++]; x |= (y & 127) << s; if (y < 128) return x; s += 7; } }; for (;;) { const id = vi(); k += vi(); if (c < k) return id; }
}
/** Nome del comune in cui cade un punto [lon, lat], vuoto se fuori dall'Italia. */
export const nomeComune = ([lon, lat]) => { const i = comune(lat, lon); return i ? nomi[i - 1]?.[0] ?? '' : ''; };
export const mese = (d = new Date()) => d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0');
export function passo({ lat, lon, metri, secondi, velocita, autostrada, limite, piedi }) {
  const m = dati.mesi[mese()] ??= {}, piu = (o, k, x) => { o[k] = Math.round(((o[k] ?? 0) + x) * 10) / 10; };
  if (piedi) piu(m, 'p', metri); else { piu(m, 'm', metri); piu(m, 's', secondi); piu(m, autostrada || velocita > 31 ? 'a' : (limite ? limite <= 50 : velocita < 14) ? 'u' : 'e', metri); m.x = Math.max(m.x ?? 0, Math.round(velocita * 36) / 10); }
  const t = dati.t = Date.now(); if (t - guardato > 4000) { guardato = t; ora = comune(lat, lon); }
  if (ora) { const q = dati.comuni[ora] ??= {}; piu(q, 'm', metri); if (t - (q.u ?? 0) > 3 * 36e5) q.n = (q.n ?? 0) + 1; q.u = t; }
  if (t - salvato > 20000) salva();
}
export function viaggio() { const m = dati.mesi[mese()] ??= {}; m.v = (m.v ?? 0) + 1; dati.t = Date.now(); salva(); }
const tutti = (solo) => [dati, ...(solo ? [] : Object.values(dati.presi ?? {}))];
/** [solo] vero: soltanto la strada fatta con questo dispositivo, per la classifica. */
export function somme(soloMese, solo) { const l = tutti(solo).flatMap((d) => soloMese ? [d.mesi?.[mese()] ?? {}] : Object.values(d.mesi ?? {})), s = (k) => l.reduce((a, x) => a + (x[k] ?? 0), 0); const o = { metri: s('m'), autostrada: s('a'), urbane: s('u'), extra: s('e'), piedi: s('p'), secondi: s('s'), viaggi: s('v'), massima: Math.max(0, ...l.map((x) => x.x ?? 0)) }; o.media = o.secondi > 60 ? o.metri / o.secondi * 3.6 : 0; return o; }
export const comuni = (solo) => { const o = {}; for (const d of tutti(solo)) for (const [k, v] of Object.entries(d.comuni ?? {})) { const q = o[k] ??= { m: 0, n: 0 }; q.m += v.m ?? 0; q.n += v.n ?? 1; } return Object.entries(o).filter(([k]) => nomi[k - 1]).map(([k, v]) => ({ nome: nomi[k - 1][0], sigla: nomi[k - 1][1], citta: nomi[k - 1][2] === 1, metri: v.m ?? 0, visite: v.n })).sort((a, b) => b.metri - a.metri); };
export function dispositivo() { if (!dati.disp) { dati.disp = [...crypto.getRandomValues(new Uint8Array(8))].map((x) => x.toString(16).padStart(2, '0')).join(''); salva(); } return dati.disp; }
/** Via da questo browser. La copia su Drive resta: se si rientra, queste statistiche tornano come quelle di un altro dispositivo. */
export function dimentica() { dati = { mesi: {}, comuni: {} }; salva(); }
export function azzera() { const t = Date.now(); dati = { mesi: {}, comuni: {}, disp: dati.disp, t, dal: t, azzerato: t }; salva(); }
/** Quello che va nella copia su Drive, e quello che ne torna già unito. */
export const perCopia = () => ({ azzerato: dati.azzerato ?? 0, diari: { ...dati.presi, [dispositivo()]: { t: dati.t ?? 1, dal: dati.dal ?? 0, mesi: dati.mesi, comuni: dati.comuni } } });
export function daCopia(c) {
  const mio = dispositivo(); if (c.azzerato > (dati.dal ?? 0)) { dati.mesi = {}; dati.comuni = {}; dati.dal = c.azzerato; dati.t = Date.now(); } // azzerate su un altro dispositivo
  dati.azzerato = c.azzerato; dati.presi = Object.fromEntries(Object.entries(c.diari).filter(([k]) => k !== mio)); salva();
}
export { salva };
