// I viaggi di almeno un chilometro. Restano in questo browser; sul sito vanno solo se la persona lo sceglie.
import { Registro, semplifica, comprimi5, decode5, dist } from './nucleo.js';
import * as gente from './amici.js';
import * as diario from './diario.js';
const leggi = (k, d) => { try { return JSON.parse(localStorage['nav.' + k]) ?? d; } catch { return d; } }, scrivi = (k, v) => { try { localStorage['nav.' + k] = JSON.stringify(v); return true; } catch { return false; } };
export let viaggi = leggi('storico', []); let tolti = leggi('storicoTolti', []);
// per la copia su Drive: quali viaggi si sono cancellati, e quando si è cancellato tutto
let via = leggi('storicoVia', {}), vuoto = leggi('storicoVuoto', 0);
const salva = () => { let n = 500; while (!scrivi('storico', viaggi = viaggi.slice(0, n)) && n > 20) n = Math.floor(n * .7); scrivi('storicoTolti', tolti); scrivi('storicoVia', via); scrivi('storicoVuoto', vuoto); };
let cambiato = () => {}; export const quandoCambia = (f) => { cambiato = f; };
const registro = new Registro(), adesso = () => Math.round(Date.now() / 1000); registro.ora = leggi('viaggio', null); let salvato = 0;
const metti = () => { salvato = Date.now(); if (registro.ora) scrivi('viaggio', { ...registro.ora, l: semplifica(registro.ora.l, 800) }); else try { delete localStorage['nav.viaggio']; } catch { /* pazienza */ } };
addEventListener('pagehide', metti); document.addEventListener('visibilitychange', () => { if (document.hidden) metti(); });
/** Quando comincia il viaggio in corso, in secondi; 0 se non ce n'è uno. */
export const inizio = () => registro.ora?.i ?? 0;
let segna = null; export const contaCosto = (f) => { segna = f; }; // chi tiene i conti dà la spesa di ogni viaggio appena finisce
export const punti = (v) => decode5(v.p ?? '');
let luoghi = () => []; export const conosci = (f) => { luoghi = f; }; // casa, lavoro e preferiti
export function passo(q, metri, secondi, v, modo) { const prima = registro.passo(q, metri, secondi, v, adesso(), modo); if (prima) aggiungi(prima, null); if (Date.now() - salvato > 20000) metti(); }
export function arrivato(meta) { const t = registro.chiudi(); metti(); if (t) return aggiungi(t, meta); }
export const controlla = () => { if (registro.scaduto(adesso())) arrivato(null); };
async function aggiungi(t, meta) {
  const costo = segna?.(t);
  await diario.pronto().catch(() => {}); const l = semplifica(t.l, 200), a = l[0], b = l.at(-1), ca = diario.nomeComune(a), cb = diario.nomeComune(b);
  // prima si salva, con i nomi che si sanno già; la via arriva dopo, se c'è rete
  const v = { id: [...crypto.getRandomValues(new Uint8Array(6))].map((x) => x.toString(16).padStart(2, '0')).join(''), i: t.i, f: t.f, m: t.m, k: Math.round(t.k), s: Math.round(t.s), x: Math.round(t.x * 3.6), da: noto(a, null) || ca || IGNOTO, a: noto(b, meta) || cb || IGNOTO, ca, cb, p: comprimi5(l), u: 0 }; viaggi.unshift(v); viaggi.sort((x, y) => y.i - x.i); salva(); costo?.(v);
  const [x, y] = await Promise.all([noto(a, null) ? '' : strada(a), noto(b, meta) ? '' : strada(b)]); if (x) v.da = [x, ca].filter(Boolean).join(', '); if (y) v.a = [y, cb].filter(Boolean).join(', '); salva(); cambiato(); sincronizza().catch(() => {});
}
const IGNOTO = 'Punto sulla mappa';
/** Casa, un preferito o la destinazione scelta. */
const noto = (p, meta) => luoghi().find((v) => dist(v.p, p) < 150)?.nome ?? (meta && meta.nome !== IGNOTO && dist(meta.p, p) < 400 ? meta.nome : '');
async function strada(p) { try { const x = await fetch(`https://photon.komoot.io/reverse?lat=${p[1].toFixed(5)}&lon=${p[0].toFixed(5)}&limit=1`, { signal: AbortSignal.timeout(6000) }), q = (await x.json()).features[0]?.properties ?? {}; return q.street ?? (q.osm_key === 'highway' ? q.name : '') ?? ''; } catch { return ''; } }
/** Viaggi che tornano da un file salvato: entrano solo quelli che qui mancano. Ritorna quanti sono. */
export function riprendi(l) {
  const ho = new Set(viaggi.map((v) => v.id)), buoni = l.filter((v) => v && /^[0-9a-f]{12}$/.test(v.id) && !ho.has(v.id) && v.i > 0 && v.f >= v.i && v.k > 0 && v.k < 5e6 && ['auto', 'moto', 'piedi'].includes(v.m)).map((v) => ({ id: v.id, i: +v.i, f: +v.f, m: v.m, k: Math.round(v.k), s: Math.round(+v.s || v.f - v.i), x: Math.round(+v.x || 0), da: String(v.da ?? IGNOTO).slice(0, 120), a: String(v.a ?? IGNOTO).slice(0, 120), ca: String(v.ca ?? '').slice(0, 60), cb: String(v.cb ?? '').slice(0, 60), p: String(v.p ?? '').slice(0, 20000), u: 0 }));
  if (!buoni.length) return 0; viaggi.push(...buoni); viaggi.sort((a, b) => b.i - a.i); salva(); return buoni.length;
}
export function togli(id) { const v = viaggi.find((x) => x.id === id); viaggi = viaggi.filter((x) => x.id !== id); if (v?.u) tolti.push(id); via[id] = adesso(); salva(); cambiato(); sincronizza().catch(() => {}); }
export function svuota() { tolti.push(...viaggi.filter((v) => v.u).map((v) => v.id)); viaggi = []; via = {}; vuoto = adesso(); salva(); cambiato(); sincronizza().catch(() => {}); }
/** Via da questo browser senza cancellare niente altrove: non restano i segni dei viaggi cancellati. */
export function dimentica() { registro.ora = null; metti(); viaggi = []; tolti = []; via = {}; vuoto = 0; salva(); }
/** I viaggi passano a un altro account: sul sito, per lui, non ce n'è ancora nessuno. */
export function altroAccount() { for (const v of viaggi) v.u = 0; tolti = []; salva(); }
export const dove = () => gente.stato.io?.storico ?? 0;
/** 0 solo qui, 1 anche nel mio profilo, 2 li vedono anche gli amici. */
export async function scegli(x) { await gente.sito('preferenze', { storico: x }); if (gente.stato.io) gente.stato.io.storico = x; if (x) await sincronizza(); else { for (const v of viaggi) v.u = 0; tolti = []; salva(); } }
export async function sincronizza() {
  if (!gente.iscritto() || gente.diProva() || !gente.stato.io) return; // i viaggi veri non vanno nell'accesso di prova
  if (dove() < 1) { if (viaggi.some((v) => v.u)) { for (const v of viaggi) v.u = 0; tolti = []; salva(); } return; } // spento da un altro telefono: qui i viaggi restano, e se si riaccende si rimandano
  if (tolti.length) { const l = [...tolti]; for (let i = 0; i < l.length; i += 200) await gente.sito('storico_togli', { ids: l.slice(i, i + 200) }); tolti = tolti.filter((x) => !l.includes(x)); }
  const nuovi = viaggi.filter((v) => !v.u); let r; for (let i = 0; i === 0 || i < nuovi.length; i += 20) r = await gente.sito('storico_manda', { viaggi: nuovi.slice(i, i + 20) }); for (const v of nuovi) v.u = 1;
  const ids = new Set(r.ids), vecchi = adesso() - 390 * 86400; viaggi = viaggi.filter((v) => { const resta = !v.u || ids.has(v.id) || v.i <= r.dal || v.i < vecchi; if (!resta) via[v.id] = adesso(); return resta; }); const ho = new Set(viaggi.map((v) => v.id));
  if (r.ids.some((x) => !ho.has(x))) { let prima; for (let k = 0; k < 15; k++) { const j = await pagina(0, prima); viaggi.push(...j.viaggi.filter((v) => !ho.has(v.id) && !tolti.includes(v.id)).map((v) => ({ ...v, u: 1 }))); if (!j.altri || !j.viaggi.length) break; prima = j.viaggi.at(-1).i; } viaggi.sort((a, b) => b.i - a.i); } salva();
}
export const pagina = (di, prima) => gente.sito('storico', { di, ...(prima ? { prima } : {}) });
/** Quello che va nella copia su Drive, e quello che ne torna già unito. */
export const perCopia = () => ({ vuoto, tolti: via, viaggi: viaggi.map(({ u, ...v }) => v) });
export function daCopia(c) {
  const qui = new Map(viaggi.map((v) => [v.id, v])); for (const v of viaggi) if (v.u && (c.tolti[v.id] || v.f <= c.vuoto)) tolti.push(v.id); // cancellati su un altro dispositivo: si tolgono anche dal sito
  const nuovi = c.viaggi.filter((v) => !qui.has(v.id)).length, prima = viaggi.length; viaggi = c.viaggi.map((v) => ({ ...v, u: qui.get(v.id)?.u ?? 0 })); via = c.tolti; vuoto = c.vuoto; salva(); return nuovi || viaggi.length !== prima;
}
