// Le regioni salvate sul dispositivo: mappa, strade e luoghi funzionano senza internet.
import { daMotore } from './nucleo.js';
const CASA = new URL(window.SITO ?? 'api.php', /^(https?|file):/.test(location.href) ? location.href : 'https://www.lenotedelfaro.it/app/nav/').href, leggi = () => { try { return JSON.parse(localStorage['nav.regioni'] ?? '{}'); } catch { return {}; } };
// strade di una zona, prese da sole durante la guida: servono a ricalcolare subito, anche senza segnale. Non hanno mappa né nomi delle vie
let zona = (() => { try { return JSON.parse(localStorage['nav.zona'] ?? 'null'); } catch { return null; } })() ?? { data: '', q: {} }; const scriviZona = () => { try { localStorage['nav.zona'] = JSON.stringify(zona); } catch { /* memoria piena */ } };
let salvate = leggi(); const scrivi = () => { try { localStorage['nav.regioni'] = JSON.stringify(salvate); } catch { /* memoria piena */ } };
export const possibile = () => !!navigator.storage?.getDirectory && typeof DecompressionStream !== 'undefined' && (location.protocol !== 'file:' || !!window.SITO);
export const pronte = () => Object.values(salvate).filter((r) => r.fatto), stato = (id) => salvate[id];
/** I codici delle regioni salvate, in ordine. */
export const scaricate = () => Object.keys(salvate).filter((k) => salvate[k].fatto).sort();

// --- lavoratori: uno calcola, l'altro scarica e cerca ---
let testo = null; const codice = () => testo ??= (async () => window.LAVORATORE ?? (await (await fetch('lavoratore.js')).text()))();
class Lavoro {
  constructor() { this.n = 0; this.attesi = new Map(); this.w = codice().then((t) => { const u = URL.createObjectURL(new Blob([t], { type: 'text/javascript' })), w = new Worker(u, { type: 'module' }); w.onmessage = ({ data: d }) => { const a = this.attesi.get(d.n); if (!a) return; if ('passo' in d) { a.passo?.(d.passo); return; } this.attesi.delete(d.n); if ('errore' in d) a.no(new Error(d.errore)); else a.si(d.esito); }; w.onerror = (e) => { e.preventDefault(); this.cade(new Error('Il calcolo si è interrotto: riprova.')); }; return w; }); }
  cade(e) { for (const a of this.attesi.values()) a.no(e); this.attesi.clear(); this.rotto = true; }
  chiedi(az, x, passo) { return new Promise((si, no) => { const n = ++this.n; this.attesi.set(n, { si, no, passo }); this.w.then((w) => w.postMessage({ n, az, x }), no); }); }
  ferma() { this.w.then((w) => w.terminate()).catch(() => {}); this.cade(new Error('annullato')); }
}
let magazzino = null, motore = null, pronto = null, conti = 0; const deposito = () => magazzino && !magazzino.rotto ? magazzino : (magazzino = new Lavoro());

// --- elenco delle regioni e scaricamento ---
let elenco = null;
export async function catalogo() {
  if (elenco) return elenco; let x; try { x = await fetch(CASA + '?pezzo=offline.json', { signal: AbortSignal.timeout(20000) }); } catch { throw new Error('Per scaricare le mappe serve internet.'); }
  const j = await x.json().catch(() => null); if (!x.ok || !j?.regioni) throw new Error(x.status === 405 || !j ? 'Il sito non ha ancora le mappe per la pagina web: carica il nuovo api.php.' : j.errore ?? 'Elenco delle mappe non disponibile.'); return elenco = j;
}
export const peso = (r, cat) => r.mappa[1] + r.luoghi[1] + r.strade.reduce((s, q) => s + (Object.values(salvate).some((v) => v.fatto && v.quadrati[q]?.startsWith(cat.data)) ? 0 : cat.strade[q]), 0);
export const dentro = (r, p) => { let c = false; const v = r.confine; for (let i = 0, j = v.length - 1; i < v.length; j = i++) if ((v[i][1] > p[1]) !== (v[j][1] > p[1]) && p[0] < (v[j][0] - v[i][0]) * (p[1] - v[i][1]) / (v[j][1] - v[i][1]) + v[i][0]) c = !c; return c; };
export let inCorso = null; // { id, fatti, tot }
export async function scarica(r, cat, dillo) {
  if (inCorso) throw new Error('Un’altra regione si sta già scaricando.'); const qui = (n) => cat.data + '_' + n, vecchia = salvate[r.id];
  const v = { nome: r.nome, data: cat.data, mappa: qui(r.mappa[0]), luoghi: qui(r.luoghi[0].replace('.gz', '')), quadrati: Object.fromEntries(r.strade.map((q) => [q, qui(q + '.strade')])), confine: r.confine, byte: r.mappa[1] + r.luoghi[2] + r.strade.reduce((s, q) => s + cat.strade[q], 0) };
  const file = [...r.strade.map((q) => [q + '.strade', v.quadrati[q], cat.strade[q]]), [r.luoghi[0], v.luoghi, r.luoghi[1], r.luoghi[2]], [r.mappa[0], v.mappa, r.mappa[1]]], tot = file.reduce((s, f) => s + f[2], 0);
  inCorso = { id: r.id, fatti: 0, tot }; dillo(inCorso); let sveglio = null;
  try {
    const s = await navigator.storage.estimate?.(); if (s?.quota && s.quota - s.usage < tot * 1.1) throw new Error(`Non c’è abbastanza spazio: servono ${Math.round(tot / 1e6)} MB.`);
    navigator.storage.persist?.().catch(() => {}); try { sveglio = await navigator.wakeLock?.request('screen'); } catch { /* lo schermo può spegnersi */ }
    await deposito().chiedi('scarica', { casa: CASA, file }, (p) => { Object.assign(inCorso, p); dillo(inCorso); });
    salvate[r.id] = { ...v, fatto: true }; scrivi(); if (vecchia && vecchia.data !== v.data) await pulisci(); await riapri();
  } finally { inCorso = null; sveglio?.release?.(); }
}
/** Vero se il dispositivo ha promesso di non cancellare le mappe da solo. */
export async function protette() { try { return await navigator.storage.persisted() || await navigator.storage.persist(); } catch { return false; } }
export function ferma() { if (inCorso) magazzino?.chiedi('ferma'); }
/** Cancella dal dispositivo i file che nessuna regione usa più. */
async function pulisci() { const usati = new Set([...Object.values(zona.q), ...Object.values(salvate).flatMap((v) => [v.mappa, v.luoghi, ...Object.values(v.quadrati)])]), l = Object.keys(await deposito().chiedi('elenco')).filter((n) => !usati.has(n)); motore?.ferma(); motore = pronto = null; if (l.length) await deposito().chiedi('togli', l); }
export async function togli(id) { delete salvate[id]; scrivi(); await riapri(); await pulisci(); }
/** All'apertura: se il browser ha cancellato i file, la regione non risulta più salvata. */
export async function controlla() {
  if (!possibile() || !Object.keys(salvate).length && !Object.keys(zona.q).length) return false; const l = await deposito().chiedi('elenco'); let via = false;
  for (const [k, n] of Object.entries(zona.q)) if (!l[n]) { delete zona.q[k]; scriviZona(); }
  for (const [id, v] of Object.entries(salvate)) if (!l[v.mappa] || !l[v.luoghi] || Object.values(v.quadrati).some((n) => !l[n])) { delete salvate[id]; via = true; } if (via) scrivi(); await riapri(); return via;
}

// --- mappa ---
let archivi = []; export let versione = 0; export const attiva = () => archivi.length > 0;
/** Vero se il telefono sa calcolare percorsi, anche solo per la zona intorno. */
export const calcolo = () => attiva() || Object.keys(zona.q).length > 0;
async function riapri() { const d = await (await navigator.storage.getDirectory()).getDirectoryHandle('partiora', { create: true }), l = []; for (const v of pronte()) try { l.push(new pmtiles.PMTiles(new pmtiles.FileSource(await (await d.getFileHandle(v.mappa)).getFile()))); } catch (e) { console.warn(e); } archivi = l; versione++; cambiate?.(); }
let cambiate = null; export const quandoCambiano = (f) => { cambiate = f; };
let rete = '', modello = null;
/** Le tessere salvate; fuori dalle regioni si usa la rete, se c'è. */
export function sorgente(online) {
  if (online?.url) rete = online.url; return { type: 'vector', tiles: ['partiora://{z}/{x}/{y}'], minzoom: 0, maxzoom: 14, attribution: '© OpenStreetMap, OpenMapTiles' };
}
maplibregl.addProtocol('partiora', async ({ url }, c) => {
  const [z, x, y] = url.slice(11).split('/').map(Number); let m = null;
  // sul confine la stessa tessera può stare in due regioni, e una delle due è più piena
  for (const t of await Promise.all(archivi.map((a) => a.getZxy(z, x, y).catch(() => null)))) if (t?.data && (!m || t.data.byteLength > m.byteLength)) m = t.data;
  if ((!m || z < 8) && rete && navigator.onLine) try { modello ??= fetch(rete).then((r) => r.json()).then((j) => j.tiles[0]).catch((e) => { modello = null; throw e; }); const r = await fetch((await modello).replace('{z}', z).replace('{x}', x).replace('{y}', y), { signal: c.signal }); if (r.ok) return { data: await r.arrayBuffer() }; } catch (e) { if (c.signal.aborted) throw e; }
  return { data: m ?? new ArrayBuffer(0) };
});

// --- percorsi e ricerca ---
const quadrati = () => { const o = { ...zona.q }; for (const v of pronte().sort((a, b) => a.data < b.data ? -1 : 1)) Object.assign(o, v.quadrati); return o; };
export const copre = (p) => { const k = `E${Math.floor(p[0])}_N${Math.floor(p[1])}`; return !!zona.q[k] || pronte().some((v) => v.quadrati[k]); };
/** Vero se il motore conosce anche i nomi delle vie di quel punto. */
export const nomi = (p) => pronte().some((v) => dentro({ confine: v.confine }, p));
const nomeQuadrato = (p) => `E${Math.floor(p[0])}_N${Math.floor(p[1])}`;
let prendo = null, riprovaZona = 0;
/** Porta sul telefono le strade dei quadrati che contengono i punti, se mancano: pochi megabyte l'uno. Vero se ne è arrivato qualcuno. */
export async function strade(punti) {
  if (!possibile() || navigator.onLine === false || prendo || inCorso || Date.now() < riprovaZona) return false; let k = [...new Set(punti.map(nomeQuadrato))].filter((q) => !zona.q[q] && !pronte().some((v) => v.quadrati[q])); if (!k.length) return false;
  return prendo = (async () => { try {
    const cat = await catalogo(); k = k.filter((q) => cat.strade[q]).slice(0, 4); if (!k.length) return false; const nome = (q) => cat.data + '_' + q + '.strade', s = await navigator.storage.estimate?.(), tot = k.reduce((t, q) => t + cat.strade[q], 0); if (s?.quota && s.quota - s.usage < tot * 3) return false;
    await deposito().chiedi('scarica', { casa: CASA, file: k.map((q) => [q + '.strade', nome(q), cat.strade[q]]) }); zona = { data: cat.data, q: { ...zona.q, ...Object.fromEntries(k.map((q) => [q, nome(q)])) } }; scriviZona(); return true;
  } catch (e) { riprovaZona = Date.now() + 60000; console.warn('strade della zona', e); return false; } finally { prendo = null; } })();
}
async function prepara() {
  const v = versione + '|' + Object.keys(zona.q).sort(); if (motore && !motore.rotto && pronto?.v === v) return pronto.p; if (!motore || motore.rotto) motore = new Lavoro(); const m = motore;
  const p = (async () => { const t = (u) => fetch('assets/' + u).then((r) => r.text()), nomi = ['auto.brf', 'moto.brf', 'piedi.brf', 'lookups.dat'], [js, ...pr] = await Promise.all([t('motore/motore.js'), ...nomi.map((n) => t('brouter/' + n))]); await m.chiedi('prepara', { motore: js, profili: Object.fromEntries(nomi.map((n, i) => [n, pr[i]])), quadrati: quadrati(), tessere: pronte().map((v) => v.mappa) }); })();
  pronto = { v, p }; p.catch(() => { if (pronto?.p === p) pronto = null; }); return p;
}
/** Scalda il motore, così il primo percorso senza rete parte subito. */
export const scalda = () => { if (calcolo()) prepara().catch(console.warn); };
/** Ferma un conto che non finisce: il prossimo riparte da capo. */
export const riparti = () => { motore?.ferma(); motore = pronto = null; conti = 0; };
export async function calcola(q) {
  if (conti) { motore?.ferma(); motore = pronto = null; conti = 0; } // vale solo l'ultima richiesta
  await prepara(); const m = motore; conti++;
  try {
    const l = await m.chiedi('calcola', { da: q.da, a: q.a, direzione: q.direzione ?? -1, modo: q.modo, sterrate: q.sterrate, alternative: q.alternative ?? 1, scelte: scelte(q), evita: (q.escludi ?? []).map((r) => r.flat().map((v) => v.toFixed(6)).join()).join(';') }, (p) => q.primo?.(daMotore(p.primo)));
    return l.map(daMotore);
  } finally { if (m === motore) conti = 0; }
}
const scelte = (q) => (q.modo === 'piedi' ? '' : (q.caselli ? 'c' : '') + (q.autostrade ? 'a' : '') + (q.panoramiche ? 'p' : '')) + (q.traghetti ? 't' : '');
let seguito = null; // il percorso che il motore conosce già
async function conosce(r, q) {
  await prepara(); const m = motore; if (seguito?.m === m && seguito.r === r) return m;
  await m.chiedi('segui', { punti: Float64Array.from(r.pts.flatMap((p) => [p[1], p[0]])), tempi: Float64Array.from(r.time), limiti: Int32Array.from(r.limit), flag: Int32Array.from(r.sterrato, (s, i) => (s ? 1 : 0) | (r.casello?.[i] ? 2 : 0)), sec: r.secondi, a: q.a, modo: q.modo, scelte: scelte(q), sterrate: q.sterrate,
    manovre: r.man.map((x) => [x.tipo.toUpperCase(), x.idx, x.exit || 0, x.via ?? '', x.ref ?? ''].map((c) => String(c).replace(/[\t\n]/g, ' ')).join('\t')).join('\n') }); seguito = { m, r }; return m;
}
/** Lavora qualche decimo di secondo sui prossimi incroci: { altro, pronti: [{ at, r }] }; null se non si può. */
export async function anticipa(r, q, p, at, v) { if (conti || !copre(p)) return null; const m = await conosce(r, q); if (conti) return null; const x = await m.chiedi('anticipa', { at, v, p, ms: 250 }); return { altro: x.altro, pronti: x.pronti.map((b) => ({ id: b.id, at: b.at, r: daMotore(b.r) })) }; }
/** Come riprendere il percorso da qui senza rifarlo tutto. */
export async function rientro(r, q, p, rotta, at) { if (conti) { motore?.ferma(); motore = pronto = null; conti = 0; } const m = await conosce(r, q); return daMotore(await m.chiedi('rientro', { p, rotta, at })); }
export const cerca = (q, vicino) => { const file = pronte().map((v) => v.luoghi); if (!file.length) return Promise.resolve([]); const l = inCorso ? (motore ??= new Lavoro()) : deposito(); return l.chiedi('cerca', { q, vicino, file }); };
