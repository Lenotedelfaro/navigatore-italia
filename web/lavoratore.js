// Gira accanto alla pagina, senza bloccarla: salva i pezzi di mappa nel dispositivo, calcola i percorsi e cerca i luoghi senza rete.
const attesa = (ms) => new Promise((r) => setTimeout(r, ms)), PEZZO = 6291456;
const cartella = async () => (await navigator.storage.getDirectory()).getDirectoryHandle('partiora', { create: true });
const aperti = new Map();
async function apri(n, crea = false) {
  if (aperti.has(n)) return aperti.get(n); const f = await (await cartella()).getFileHandle(n, { create: crea });
  for (let k = 0; ; k++) try { const h = await f.createSyncAccessHandle(); aperti.set(n, h); return h; } catch (e) { if (e.name !== 'NoModificationAllowedError' || k > 12) throw e.name === 'NoModificationAllowedError' ? new Error('Le mappe salvate sono in uso in un’altra scheda di PartiOra: chiudila e riprova.') : e; await attesa(250); }
}
function chiudi(n) { const h = aperti.get(n); if (h) { aperti.delete(n); h.close(); } }

// --- scaricamento: un pezzo dietro l'altro, e se si interrompe si riprende da dove si era ---
let fermo = false;
async function prendi(casa, nome, da, n) {
  for (let k = 0; ; k++) { if (fermo) throw new Error('fermato'); try {
    const x = await fetch(`${casa}?pezzo=${nome}&da=${da}&n=${n}`, { signal: AbortSignal.timeout(90000) }); if (!x.ok) { const j = await x.json().catch(() => null), e = new Error(j?.errore ?? 'Il sito risponde ' + x.status); e.codice = x.status; throw e; }
    const b = new Uint8Array(await x.arrayBuffer()), tot = +x.headers.get('X-Totale'); if (!tot) { const e = new Error('Il sito non ha ancora le mappe per la pagina web.'); e.codice = 405; throw e; } if (b.length !== Math.min(n, tot - da)) throw new Error('pezzo incompleto'); return [b, tot];
  } catch (e) { if (fermo || k > 5 || [400, 404, 405, 429].includes(e.codice)) throw e; await attesa(1000 * 2 ** k); } }
}
async function scarica({ casa, file }, dillo) { // file: [nome sul sito, nome qui, byte, byte da aperto]
  fermo = false; const tot = file.reduce((s, f) => s + f[2], 0); let fatti = 0; const passi = () => dillo({ fatti, tot }), presenti = await elenco();
  for (const [nome, qui, byte, sciolto] of file) {
    if (presenti[qui] === (sciolto || byte)) { fatti += byte; passi(); continue; }
    if (sciolto) { // elenco dei luoghi: è piccolo e compresso
      const [b] = await prendi(casa, nome, 0, PEZZO), t = new Uint8Array(await new Response(new Blob([b]).stream().pipeThrough(new DecompressionStream('gzip'))).arrayBuffer()); if (t.length !== sciolto) throw new Error('Le mappe sul sito sono appena cambiate: riprova.');
      const h = await apri(qui, true); h.truncate(0); h.write(t, { at: 0 }); h.flush(); chiudi(qui); fatti += byte; passi(); continue;
    }
    const h = await apri(qui, true); try {
      let pos = h.getSize(); if (pos > byte) { h.truncate(0); pos = 0; } fatti += pos; passi(); let chiesto = pos; const coda = [];
      while (pos < byte) { while (coda.length < 3 && chiesto < byte) { const n = Math.min(PEZZO, byte - chiesto), p = prendi(casa, nome, chiesto, n); p.catch(() => {}); coda.push(p); chiesto += n; }
        const [b, t] = await coda.shift(); if (t !== byte) { h.truncate(0); throw new Error('Le mappe sul sito sono appena cambiate: riprova.'); } h.write(b, { at: pos }); pos += b.length; fatti += b.length; passi(); }
      h.flush();
    } finally { chiudi(qui); }
  }
}
async function elenco() { const o = {}; for await (const [n, f] of (await cartella()).entries()) if (f.kind === 'file') { if (aperti.has(n)) { o[n] = aperti.get(n).getSize(); continue; } try { o[n] = (await f.getFile()).size; } catch { /* in uso */ } } return o; }
async function togli(nomi) { const d = await cartella(); for (const n of nomi) { chiudi(n); testi.delete(n); await d.removeEntry(n).catch(() => {}); } }

// --- il motore dell'app legge le strade a quadrati di un grado, come se fossero un file solo ---
let M = null; const strade = new Map(), mappe = new Map();
function finto(nome) { // indice dei venticinque quadrati, poi la coda che il motore si aspetta
  const [, lo, la] = /^E(\d+)_N(\d+)/.exec(nome).map(Number), testa = new DataView(new ArrayBuffer(200)), coda = new DataView(new ArrayBuffer(113)), pezzi = []; let pos = 200, ver = 11, quota = 3;
  for (let i = 0; i < 25; i++) { const n = `E${lo + Math.floor(i / 5)}_N${la + i % 5}`, h = quadri.get(n); if (h) { const b = new DataView(new ArrayBuffer(16)); h.read(new Uint8Array(b.buffer), { at: 0 }); ver = b.getUint16(4); quota = b.getUint8(6); coda.setUint32(12 + i * 4, b.getUint32(8)); const l = b.getUint32(12); pezzi.push([pos, pos + l, h]); pos += l; } testa.setUint32(i * 8, ver * 65536 + Math.floor(pos / 2 ** 32)); testa.setUint32(i * 8 + 4, pos >>> 0); }
  coda.setInt32(8, -2); coda.setUint8(112, quota); return { testa: new Uint8Array(testa.buffer), coda: new Uint8Array(coda.buffer), pezzi, fine: pos };
}
const quadri = new Map();
self.PARTIORA = {
  lunghezza(n) { if (mappe.has(n)) return mappe.get(n).getSize(); if (!/\.rd5$/.test(n)) return 0; if (!strade.has(n)) strade.set(n, finto(n)); return strade.get(n).fine + 113; },
  leggi(n, da, b, off, q) {
    da = Number(da); const o = new Uint8Array(b.buffer, b.byteOffset + off, q); if (mappe.has(n)) return mappe.get(n).read(o, { at: da });
    const f = strade.get(n); if (da < 200) { o.set(f.testa.subarray(da, da + q)); return q; } if (da >= f.fine) { o.set(f.coda.subarray(da - f.fine, da - f.fine + q)); return q; }
    const p = f.pezzi.find((x) => da >= x[0] && da < x[1]); return p ? p[2].read(o, { at: da - p[0] + 16 }) : 0;
  },
};
async function prepara({ motore, profili, quadrati, tessere }) { // quadrati: { E14_N41: nome del file }; tessere: file delle mappe
  if (!M) { const u = URL.createObjectURL(new Blob([motore], { type: 'text/javascript' })); M = await import(u); URL.revokeObjectURL(u); for (const [n, t] of Object.entries(profili)) M.profilo(n, t); }
  for (const n of [...aperti.keys()]) if (/\.(strade|pmtiles)$/.test(n) && !Object.values(quadrati).includes(n) && !tessere.includes(n)) chiudi(n);
  quadri.clear(); strade.clear(); mappe.clear(); for (const [k, n] of Object.entries(quadrati)) quadri.set(k, await apri(n)); for (const n of tessere) mappe.set(n, await apri(n));
  const file = new Set(Object.keys(quadrati).map((k) => { const [, x, y] = /^E(\d+)_N(\d+)/.exec(k).map(Number); return `E${Math.floor(x / 5) * 5}_N${Math.floor(y / 5) * 5}.rd5`; }));
  const e = M.dati([...file].join(), tessere.join()); if (e) throw new Error(e);
}
function calcola({ da, a, direzione = -1, modo, scelte, sterrate, alternative = 1, evita = '' }, dillo) {
  let p = [da[1], da[0]], q = [a[1], a[0]], verso = direzione; const vicino = (x, y) => Math.hypot((x[0] - y[0]) * 111320, (x[1] - y[1]) * 111320 * Math.cos(x[0] * Math.PI / 180));
  if (modo !== 'piedi') { // partenza o arrivo in un cortile, in una zona chiusa o sul molo di un porto: vale la strada aperta più vicina
    const l = (t) => t && t[0] !== '!' ? t.split(',').map(Number) : null, x = l(M.collegato(p[0], p[1], modo, false)), y = l(M.collegato(q[0], q[1], modo, true));
    if (x && y) { const d = vicino(p, x); if (d > 25) { p = x; if (d > 60) verso = -1; } if (vicino(q, y) > 25) q = y; }
  }
  const uno = (k) => JSON.parse(M.calcola(new Float64Array([...p, ...q, verso]), modo, scelte, sterrate, k, evita)), rs = [], r = uno(0); if (r.errore) throw new Error(messaggio(r.errore)); rs.push(r); if (alternative) dillo({ primo: r });
  const giro = (j) => { const s = new Set(); for (let i = 1; i < j.pts.length; i++) s.add(Math.round((j.pts[i][0] + j.pts[i - 1][0]) * 5e3) + ',' + Math.round((j.pts[i][1] + j.pts[i - 1][1]) * 5e3)); return s; };
  for (let k = 1; k <= alternative && vicino(p, q) < 120000; k++) { const t = uno(k); if (t.errore) continue; const g = giro(t); if (rs.some((o) => { const h = giro(o); let n = 0; for (const x of g) if (h.has(x)) n++; return n / g.size > .85; }) || t.sec > r.sec * 1.6 + 240) continue; rs.push(t); }
  return rs;
}
// --- durante la guida: come riprendere il percorso, anche prima di sbagliare ---
function segui({ punti, tempi, limiti, flag, manovre, sec, a, modo, scelte, sterrate }) { const e = M.segui(punti, tempi, limiti, flag, manovre, sec, a[1], a[0], modo, scelte, sterrate); if (e) throw new Error(e); }
function anticipa({ at, v, p, ms }) { const t0 = performance.now(); let altro = true; while (altro && performance.now() - t0 < ms) altro = M.lavora(at, v, p[1], p[0]); return { altro, pronti: JSON.parse(M.pronti()) }; }
function rientro({ p, rotta, at }) { const r = JSON.parse(M.rientro(p[1], p[0], rotta, at)); if (r.errore) throw new Error(messaggio(r.errore)); return r; }
const messaggio = (m) => /not found/.test(m) ? 'Per questa zona mancano le strade: scarica la regione da Mappe offline.' : /not mapped/.test(m) ? 'Il punto scelto è lontano da una strada percorribile.' : /target island|no track/.test(m) ? 'Con queste opzioni non esiste un percorso. Prova a togliere qualche divieto.' : 'Calcolo non riuscito: ' + m;

// --- ricerca di luoghi e vie ---
const testi = new Map(), piatto = (t) => t.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/[^a-z0-9\n\t]+/g, ' ');
async function testo(n) { if (!testi.has(n)) { const f = await (await (await cartella()).getFileHandle(n)).getFile(), righe = (await f.text()).split('\n').filter((r) => r.split('\t').length === 5); testi.set(n, { righe, piane: righe.map((r) => { const [a, b] = r.split('\t', 2); return ' ' + piatto(a) + '\t ' + piatto(b); }) }); } return testi.get(n); }
async function cerca({ q, vicino, file }) {
  let parole = piatto(q).trim().split(' ').filter(Boolean); if (!parole.length) return []; const o = [], visti = new Set(), kx = Math.cos((vicino?.[1] ?? 42) * Math.PI / 180);
  for (const giro of [0, 1]) { if (giro) { const s = parole.filter((p) => !/^\d+[a-z]?$/.test(p)); if (o.length || s.length === parole.length || !s.length) break; parole = s; } // con il numero civico non si trova: si cerca la via
    const intero = parole.join(' '), pp = parole.map((p) => ' ' + p);
    for (const n of file) { const { righe, piane } = await testo(n); let presi = 0; for (let i = 0; i < piane.length && presi < 3000; i++) { const r = piane[i]; if (!pp.every((p) => r.includes(p))) continue; presi++;
      const [nome, dove, tipo, la, lo] = righe[i].split('\t'), k = nome + la.slice(0, 5) + lo.slice(0, 5); if (visti.has(k)) continue; visti.add(k); const m = r.slice(1, r.indexOf('\t')), km = vicino ? Math.hypot((la - vicino[1]) * 111.3, (lo - vicino[0]) * 111.3 * kx) : 50;
      o.push([(m === intero ? 5 : m.startsWith(intero) ? 2.5 : 0) + (tipo === 'luogo' ? 2 : 0) - Math.log2(1 + km / 4) - i / piane.length, { nome, dove, tipo, p: [+lo, +la] }]); } } }
  return o.sort((a, b) => b[0] - a[0]).slice(0, 10).map((x) => x[1]);
}

const AZIONI = { scarica, elenco, togli, prepara, calcola, segui, anticipa, rientro, cerca, ferma: () => { fermo = true; }, libera: () => { for (const n of [...aperti.keys()]) chiudi(n); quadri.clear(); mappe.clear(); strade.clear(); }, via: ([lat, lon, dir]) => M?.via(lat, lon, dir) ?? '' };
let fila = Promise.resolve();
self.onmessage = ({ data: { n, az, x } }) => { const fai = async () => { try { postMessage({ n, esito: await AZIONI[az](x, (p) => postMessage({ n, passo: p })) }); } catch (e) { postMessage({ n, errore: e.message || String(e) }); } }; if (az === 'ferma') fai(); else fila = fila.then(fai); };
