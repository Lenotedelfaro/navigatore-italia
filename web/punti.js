// Punti di interesse sulla mappa: le categorie che si accendono e si spengono, unite quando si sovrappongono.
// Farmacie, prezzi, autovelox e aree di servizio vengono dai dati di sempre (strada.js); il resto da OpenStreetMap e, per banca, posta e pacchi, dagli elenchi delle catene (tools/marchi.py), diviso in quadrati di un quarto di grado (tools/punti.py).
import { dist } from './nucleo.js';
/** Categoria: [nome del gruppo, nome di uno, icona, ingrandimento da cui compare, metri dal percorso in viaggio]. */
export const CATEGORIE = {
  farmacie: ['Farmacie', 'Farmacia', 'farmacia', 11, 150], ospedali: ['Ospedali', 'Ospedale', 'ospedale', 10, 300], ps: ['Pronto soccorso', 'Pronto soccorso', 'ps', 9.5, 500],
  benzinai: ['Benzinai', 'Distributore', 'carburante', 11, 90], ricarica: ['Ricarica', 'Ricarica elettrica', 'ricarica', 11.5, 120], autovelox: ['Autovelox', 'Autovelox', 'autovelox', 11, 25], semafori: ['Semafori', 'Semaforo', 'semaforo', 14, 22], parcheggi: ['Parcheggi', 'Parcheggio', 'parcheggio', 13.5, 90], aree: ['Aree di servizio', 'Area di servizio', 'area', 9.5, 300],
  ristoranti: ['Ristoranti', 'Ristorante', 'ristorante', 13.5, 70], bar: ['Bar', 'Bar', 'bar', 13.5, 50], supermercati: ['Supermercati', 'Supermercato', 'supermercato', 12.5, 120], bancomat: ['Bancomat', 'Bancomat', 'bancomat', 13, 60], poste: ['Poste Italiane', 'Ufficio postale', 'posta', 12.5, 100], intesa: ['Intesa Sanpaolo', 'Intesa Sanpaolo', 'intesa', 12.5, 80], inpost: ['InPost', 'Punto InPost', 'inpost', 12.5, 80], ups: ['UPS', 'Punto UPS', 'ups', 11.5, 100], gls: ['GLS', 'GLS', 'gls', 10, 200], brt: ['BRT (Bartolini)', 'BRT (Bartolini)', 'brt', 10, 200],
  stazioni: ['Stazioni', 'Stazione', 'stazione', 11.5, 250], chiese: ['Chiese', 'Chiesa', 'chiesa', 13.5, 80],
};
/** Categorie che la mappa disegna da sé: qui c'è solo il nome da scrivere nel menu. */
export const ALTRE = { fermate: 'Fermate bus', pizzerie: 'Pizzerie', tabacchi: 'Tabacchi', negozi: 'Negozi', commerciali: 'Centri commerciali', iscritti: 'Dagli iscritti' };
export const GRUPPI = { 'In viaggio': ['benzinai', 'semafori', 'stazioni', 'autovelox', 'ricarica', 'parcheggi', 'aree', 'fermate'], Emergenza: ['farmacie', 'ospedali', 'ps'], 'Banca, posta e pacchi': ['bancomat', 'intesa', 'poste', 'inpost', 'ups', 'gls', 'brt'], Mangiare: ['ristoranti', 'pizzerie', 'bar'], 'Negozi e servizi': ['supermercati', 'commerciali', 'negozi', 'tabacchi', 'chiese', 'iscritti'] };
/** Chi resta quando due simboli si coprono: prima le emergenze. */
export const ORDINE = ['ps', 'ospedali', 'farmacie', 'autovelox', 'benzinai', 'ricarica', 'stazioni', 'semafori', 'aree', 'parcheggi', 'poste', 'intesa', 'inpost', 'ups', 'gls', 'brt', 'bancomat', 'supermercati', 'chiese', 'ristoranti', 'bar'];
export const ACCESE = ['benzinai', 'semafori', 'stazioni', 'autovelox', 'aree', 'parcheggi', 'bar', 'ps'], RAGGI = [1, 5, 10, 25], MASSIMO = 26;
/** Di questi si sa solo dove sono: non sono posti dove andare. */
export const FERMI = ['semafori', 'autovelox'];

const SEDI = ['https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/punti/', 'https://cdn.jsdelivr.net/gh/Lenotedelfaro/navigatore-italia@punti/'], DEPOSITO = 'partiora-punti', SETTIMANA = 7 * 864e5, NUOVI = Date.UTC(2026, 11, 30, 21, 30), PASSO = 4;
const mazzo = () => caches.open(DEPOSITO), leggi = async (n) => { try { return await (await mazzo()).match('/punti/' + n); } catch { return null; } }, scrivi = async (n, b, data) => { try { await (await mazzo()).put('/punti/' + n, new Response(b, { headers: { 'x-data': data, 'x-preso': String(Date.now()) } })); } catch { /* memoria piena o non permessa: vale solo adesso */ } };
export const possibile = () => typeof DecompressionStream !== 'undefined';
const inRete = () => navigator.onLine !== false, prendi = async (n) => { for (const s of SEDI) try { const x = await fetch(s + n, { signal: AbortSignal.timeout(20000) }); if (x.ok) return await x.arrayBuffer(); if (x.status === 404) return null; } catch { /* si prova l'altra copia */ } return null; };
const fresco = (t) => t > NUOVI && Date.now() - t < SETTIMANA; // chi ha un elenco di prima di NUOVI lo rinnova subito: mancano le categorie nuove
let indice = null, attesa = null, riprova = 0; const celle = new Map(), chieste = new Map(); // quadrati in memoria: nome -> punti
/** L'elenco dei quadrati: si rinnova ogni settimana, senza rete vale quello salvato. */
async function elenco() {
  if (indice && (fresco(indice.preso) || Date.now() < riprova)) return indice;
  return attesa ??= (async () => { try {
    const c = indice ? null : await leggi('indice.json'); if (c) indice = { ...await c.json(), preso: +c.headers.get('x-preso') }; if (indice && fresco(indice.preso) || !inRete()) return indice; riprova = Date.now() + 3e5;
    const b = await prendi('indice.json'); if (!b) return indice; const j = JSON.parse(new TextDecoder().decode(b)); if (!j.celle) return indice; if (indice && indice.data !== j.data) celle.clear(); indice = { ...j, preso: Date.now() }; await scrivi('indice.json', b, j.data);
  } catch (e) { console.warn('punti', e); } finally { attesa = null; } return indice; })();
}
function apriTesto(t) {
  const l = t.split('\n'), [, s, w] = l[0].split('|').map(Number), comuni = l[1].split('|'), o = [];
  for (let i = 2; i < l.length; i++) { const d = l[i].split('\t'); if (d[0] === 'semafori') { for (const x of d[1].split(';')) { const [a, b] = x.split(',').map(Number); o.push({ k: 'semafori', p: [w + b / 1e5, s + a / 1e5], nome: 'Semaforo' }); } continue; } if (!CATEGORIE[d[0]] || d[0] === 'ps' && /social|veterin/i.test(d[3])) continue; o.push({ k: d[0], p: [w + d[2] / 1e5, s + d[1] / 1e5], nome: d[3], via: d[4] ?? '', comune: comuni[+d[5]] ?? '', telefono: d[6] ?? '', orari: d[7] ?? '', altro: d[8] ?? '' }); }
  return o;
}
/** Porta in memoria un quadrato; vero se è arrivato adesso. */
function apri(n) { if (celle.has(n) || !(n in indice.celle)) return false; let p = chieste.get(n); if (!p) { p = (async () => { try {
  const r = await leggi(n + '.gz'); let b = null; if ((!r || r.headers.get('x-data') !== indice.data) && inRete()) { b = await prendi(n + '.gz'); if (b) scrivi(n + '.gz', b.slice(0), indice.data); } if (!b && !r) return false;
  celle.set(n, apriTesto(await new Response(new Response(b ?? await r.arrayBuffer()).body.pipeThrough(new DecompressionStream('gzip'))).text())); return true; } catch (e) { console.warn('punti', n, e); return false; } finally { chieste.delete(n); } })(); chieste.set(n, p); } return p; }
const nome = (la, lo) => `${Math.floor(la * PASSO)}_${Math.floor(lo * PASSO)}`;
const intorno = (c, raggio) => { const a = raggio / 111000, o = a / Math.cos(c[1] * Math.PI / 180), l = []; for (let y = Math.floor((c[1] - a) * PASSO); y <= Math.floor((c[1] + a) * PASSO); y++) for (let x = Math.floor((c[0] - o) * PASSO); x <= Math.floor((c[0] + o) * PASSO); x++) l.push(`${y}_${x}`); return l; };
async function apriTutti(l) { let nuovi = false; const coda = [...l]; await Promise.all(Array.from({ length: 5 }, async () => { while (coda.length) nuovi = await apri(coda.shift()) || nuovi; })); return nuovi; }
/** Porta i quadrati attorno a un punto; vero se ne è arrivato uno nuovo. */
export async function attorno(c, raggio) { if (!possibile() || !await elenco()) return false; const l = intorno(c, raggio), si = await apriTutti(l.filter((n) => !celle.has(n))); if (celle.size > 60) { const tieni = new Set([...l, ...lungoOra]); for (const n of celle.keys()) if (celle.size > 40 && !tieni.has(n)) celle.delete(n); } return si; }
let lungoOra = [];
/** Porta i quadrati attraversati da un tratto di percorso; vero se ne è arrivato uno nuovo. */
export async function lungoStrada(r, da, a) { if (!possibile() || !await elenco()) return false; const s = new Set(); let prima = -1e9; for (let i = 0; i < r.pts.length && r.cum[i] <= a; i++) if (r.cum[i] >= da && r.cum[i] - prima > 200) { prima = r.cum[i]; for (const n of intorno(r.pts[i], 500)) s.add(n); } const di_prima = lungoOra.join(); lungoOra = [...s]; return await apriTutti(lungoOra.filter((n) => !celle.has(n))) || lungoOra.join() !== di_prima; }
export const pronto = (c) => !!indice && (!(nome(c[1], c[0]) in indice.celle) || celle.has(nome(c[1], c[0])));
/** I punti già in memoria delle categorie chieste, nei quadrati attorno. */
export function presi(c, raggio, quali) { const q = new Set(quali), o = []; for (const n of intorno(c, raggio)) for (const x of celle.get(n) ?? []) if (q.has(x.k) && dist(x.p, c) < raggio) o.push(x); return o; }
export function presiLungo(quali) { const q = new Set(quali), o = []; for (const n of lungoOra) for (const x of celle.get(n) ?? []) if (q.has(x.k)) o.push(x); return o; }
/** Quando si salva la mappa di una regione si mettono da parte anche i suoi punti. */
export async function regione(confine) {
  if (!possibile() || !await elenco()) return null; const dentro = (x, y) => { let c = false; for (let i = 0, j = confine.length - 1; i < confine.length; j = i++) if ((confine[i][1] > y) !== (confine[j][1] > y) && x < (confine[j][0] - confine[i][0]) * (y - confine[i][1]) / (confine[j][1] - confine[i][1]) + confine[i][0]) c = !c; return c; };
  const tocca = new Set(confine.map(([x, y]) => nome(y, x))), l = Object.keys(indice.celle).filter((n) => { if (tocca.has(n)) return true; const [y, x] = n.split('_').map(Number); return [[0, 0], [0, 1], [1, 0], [1, 1], [.5, .5]].some(([i, j]) => dentro((x + j) / PASSO, (y + i) / PASSO)); }); let mancano = 0, k = 0;
  await Promise.all(Array.from({ length: 6 }, async () => { while (k < l.length) { const n = l[k++] + '.gz'; if ((await leggi(n))?.headers.get('x-data') === indice.data) continue; const b = await prendi(n); if (b) await scrivi(n, b, indice.data); else mancano++; } })); return { quadrati: l.length, mancano };
}
export const quanti = () => [...celle.values()].reduce((s, l) => s + l.length, 0), data = () => indice?.data ?? '';

/**
 * Che cosa si disegna. Ogni punto ha già il suo posto sullo schermo (x0, y0) e la sua distanza m. I vicini della stessa categoria diventano un simbolo solo con il numero;
 * semafori, autovelox e farmacie aperte restano singoli. In tutto non se ne vedono più di [max]: prima un po' di posto a ogni categoria accesa, poi quello che resta alle più importanti.
 */
export function raduna(l, max = MASSIMO, lato = 42) {
  const per = new Map(ORDINE.map((k) => [k, []])); for (const x of l) per.get(x.k).push(x);
  const messi = [], pronti = [], quante = [...per.values()].filter((v) => v.length).length, tetto = quante > 1 ? Math.max(6, Math.round(max * .4)) : max, tocca = (a, b) => a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
  for (const [k, suoi] of per) {
    const g = [], q = new Map(), c = (x) => [Math.floor(x.x0 / lato), Math.floor(x.y0 / lato)]; suoi.sort((a, b) => !!b.accesa - !!a.accesa || a.m - b.m); // i più vicini fanno da centro
    for (const x of suoi) { const [i, j] = c(x); let v = null; if (!x.solo && !FERMI.includes(k)) for (let a = -1; a < 2 && !v; a++) for (let b = -1; b < 2 && !v; b++) v = q.get((i + a) * 9999 + j + b)?.find((y) => Math.hypot(y.x - x.x0, y.y - x.y0) < lato); if (v) { v.tutti.push(x); continue; } const n = { k, x: x.x0, y: x.y0, tutti: [x] }; g.push(n); if (!x.solo) { const z = i * 9999 + j; (q.get(z) ?? q.set(z, []).get(z)).push(n); } }
    pronti.push(g);
  }
  for (const fino of quante > 1 ? [Math.max(2, Math.floor(max / quante)), tetto] : [max]) for (const g of pronti) {
    let n = g.filter((y) => y.r).length; for (const y of g) { if (messi.length >= max || n >= fino) break; if (y.r) continue; const m = y.tutti.length > 1, r = [[y.x - 17, y.y - (m ? 25 : 17), y.x + (m ? 25 : 17), y.y + 17]]; if (y.tutti[0].testo && !m) r.push([y.x - 22, y.y + 14, y.x + 22, y.y + 32]); if (messi.some((o) => o.r.some((a) => r.some((b) => tocca(a, b))))) continue; y.r = r; messi.push(y); n++; }
  }
  return messi;
}
/** In viaggio i simboli stanno fermi sulla strada: uno per volta, senza ammucchiarsi. [l] viene da strada.lungo, in ordine di marcia. */
export function sfoltisci(l, passo = 45) { const o = [], peso = (x) => ORDINE.indexOf(x.x.k); for (const x of [...l].sort((a, b) => peso(a) - peso(b) || a.at - b.at)) if (!o.some((y) => Math.abs(y.at - x.at) < 400 && dist(y.x.p, x.x.p) < (x.x.k === y.x.k ? passo * 1.6 : passo))) o.push(x); return o.sort((a, b) => a.at - b.at); }
/** Gli stessi disegni della mappa, per il menu e le schede: fondo, bordo, tratto, spessore, pieno, raggio, disegno. */
const W = '#fff', SEGNI = {
  farmacie: ['#00803f', W, W, 2.2, 'none', 7, 'M13 7.500v11M7.500 13h11'], ospedali: ['#c8171e', W, W, 2.2, 'none', 7, 'M9 7.500v11M17 7.500v11M9 13h8'], ps: [W, '#c8171e', '#c8171e', 4.2, 'none', 7, 'M13 8v10M8 13h10'],
  benzinai: ['#c2570c', W, W, 2, 'none', 7, 'M8 19V8.500A1.500 1.500 0 0 1 9.500 7h4A1.500 1.500 0 0 1 15 8.500V19M7 19h9M8 12h7M15 11.500h1.500a1.500 1.500 0 0 1 1.500 1.500v2.500a1 1 0 0 0 2 0V10l-2-2'], ricarica: ['#00798c', W, W, 1.4, W, 7, 'M14.500 6.500L8.500 14h4l-1 5.500 6-7.500h-4z'],
  autovelox: [W, '#c8171e', '#14202b', 1.2, '#14202b', 12, 'M7.500 10.500h7.500v5.500H7.500zM15 12.200l4.500-2v6l-4.500-2z'], semafori: ['#2b3540', W, W, 2.2, 'none', 7, 'M11.500 5.800h3a2 2 0 0 1 2 2v10.400a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2V7.800a2 2 0 0 1 2-2zM13 9.300v.01M13 13v.01M13 16.700v.01'],
  parcheggi: ['#0b4ea2', W, W, 2.4, 'none', 7, 'M10 19V7.500h4a3.200 3.200 0 0 1 0 6.500h-4'], aree: ['#124e57', W, W, 2, 'none', 7, 'M6.500 9.500h13M8.500 9.500V19M17.500 9.500V19M11 19v-4.500h4V19'], ristoranti: ['#94690a', W, W, 1.9, 'none', 7, 'M8 7v4a2 2 0 0 0 4 0V7M10 7v12.500M17.500 19.500V7c-2 1-2.600 3.800-2.600 6.200h2.600'],
  bar: ['#6b4226', W, W, 2, 'none', 7, 'M7.500 10.500h8.500v5a3 3 0 0 1-3 3h-2.500a3 3 0 0 1-3-3zM16 11.700h1.300a2 2 0 0 1 0 4H16M10.200 7.800v-.9M13.300 7.800v-.9'], supermercati: ['#547000', W, W, 2, 'none', 7, 'M6.500 8h2l1.600 7.500h7.200L19 10H9M11 18.800v.01M16.300 18.800v.01'], bancomat: ['#465aa5', W, W, 2, 'none', 7, 'M17 9a4.800 4.800 0 1 0 0 8M7 11.700h7M7 14.300h6.500'],
  intesa: ['#00713d', W, '#fff', 1.9, 'none', 7, 'M6.500 11L13 6.500 19.500 11zM8.500 11v6M13 11v6M17.500 11v6M6.500 19h13'], inpost: ['#ffcd00', W, '#14202b', 2.6, 'none', 7, 'M7.500 11.500v6M7.500 8v.01M12 17.500v-6M12 14.300a3 3 0 0 1 6 0v3.200'], ups: ['#4b2a14', W, '#ffc52e', 1.8, 'none', 7, 'M5 9v5.500a2 2 0 0 0 4 0V9M11.300 17V9h2a2.200 2.200 0 0 1 0 4.500h-2M21 10.300c-.4-.8-1.100-1.200-1.900-1.200-1.100 0-1.900.7-1.900 1.800 0 2.500 4 1.700 4 4.200 0 1.200-.9 1.900-2.100 1.900-1 0-1.800-.5-2.100-1.300'], gls: ['#061ab1', W, '#ffd100', 1.8, 'none', 7, 'M9 10.400A2.400 2.400 0 0 0 4.600 11.600v2.700a2.300 2.300 0 0 0 4.600 0V13.300H7.400M11.800 9v8h3.200M21 10.300c-.4-.8-1.100-1.200-1.900-1.200-1.100 0-1.900.7-1.900 1.800 0 2.500 4 1.700 4 4.200 0 1.200-.9 1.900-2.100 1.900-1 0-1.800-.5-2.100-1.300'], brt: ['#c4002b', W, '#fff', 1.8, 'none', 7, 'M4.800 17V9h2.100a1.900 1.900 0 0 1 0 3.800H4.800M6.900 12.800h.4a2.100 2.100 0 0 1 0 4.200H4.800M11.500 17V9h2a2.100 2.100 0 0 1 0 4.200h-2M13.500 13.200L15.500 17M17 9h4.600M19.300 9v8'],
  stazioni: ['#39597a', W, W, 2.2, 'none', 7, 'M11 6.500h4a2.500 2.500 0 0 1 2.500 2.500v5a2.500 2.500 0 0 1-2.500 2.500h-4a2.500 2.500 0 0 1-2.500-2.500V9a2.500 2.500 0 0 1 2.500-2.500zM9 12h8M9.500 19.500l1.500-2.500M16.500 19.500L15 17'], fermate: ['#1f7ab5', W, W, 2.2, 'none', 7, 'M9.500 6.800h7a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2h-7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2zM7.500 12.300h11M9.500 17v2M16.500 17v2'],
  pizzerie: ['#b3261e', W, W, 2, 'none', 7, 'M6.500 9.500c4-3 9-3 13 0L13 20zM11.500 11.500v.1M14.500 11.800v.1M13 15v.1'], commerciali: ['#7a3fa0', W, W, 2.2, 'none', 7, 'M7.500 10h11l-.8 9H8.300zM10.200 12V9a2.800 2.800 0 0 1 5.600 0v3'], negozi: ['#a0326f', W, W, 2, 'none', 7, 'M7.500 7.500h11l1.300 4H6.200zM7.800 12v7h10.400v-7M11.500 19v-4h3v4'],
  tabacchi: ['#1d2b3a', W, W, 3, 'none', 7, 'M8 8.500h10M13 8.500v10.500'], iscritti: ['#0a7d74', W, W, 2.2, 'none', 12, 'M13 7.500a2.700 2.700 0 1 1 0 5.400 2.700 2.700 0 0 1 0-5.400zM8 19a5 5 0 0 1 10 0'],
  poste: ['#ffd21f', W, '#14202b', 1.9, 'none', 7, 'M7 9h12v8.500H7zM7 9.500l6 4.500 6-4.500'], chiese: ['#6d5a86', W, W, 1.9, 'none', 7, 'M13 5.500v4M11.200 7h3.600M8 19.500v-6l5-4 5 4v6zM13 19.500v-3'],
};
export const icona = (k, px) => { const [f, b, t, s, p, r, d] = SEGNI[k]; return `<svg class="segno" style="width:${px}px;height:${px}px" viewBox="0 0 26 26" aria-hidden="true"><rect x="1" y="1" width="24" height="24" rx="${r}" fill="${f}" stroke="${b}" stroke-width="2"/><path d="${d}" fill="${p}" stroke="${t}" stroke-width="${s}" stroke-linecap="round" stroke-linejoin="round"/></svg>`; };
const GIORNI = { Mo: 'lun', Tu: 'mar', We: 'mer', Th: 'gio', Fr: 'ven', Sa: 'sab', Su: 'dom', PH: 'festivi', SH: 'vacanze' };
/** Gli orari come li scrive OpenStreetMap, letti in italiano; se la scrittura è complicata non si mostra niente. */
export function orari(t) { if (!t) return ''; if (/^(24\/7|Mo-Su 00:00-24:00)$/.test(t.trim())) return 'Sempre aperto'; if (/^Mo-Su (off|closed)$/.test(t.trim())) return 'Risulta chiuso tutti i giorni'; if (/[a-z]{3,}|"|\[|\|\|/.test(t.replace(/\boff\b|\bclosed\b/g, ''))) return ''; return t.replace(/\b(Mo|Tu|We|Th|Fr|Sa|Su|PH|SH)\b/g, (g) => GIORNI[g]).replace(/\boff\b|\bclosed\b/g, 'chiuso').replace(/([a-z]),(?=[a-z])/g, '$1, ').replace(/\b0(\d:\d\d)/g, '$1').replace(/\s*;\s*/g, ', ').replace(/(\d)\s*,\s*(\d)/g, '$1 e $2').replace(/^./, (c) => c.toUpperCase()); }
