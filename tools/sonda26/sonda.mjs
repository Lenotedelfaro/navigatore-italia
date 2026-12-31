// Sonda per i quattro itinerari: percorsi veri, chiesti dalla pagina sul sito. Uso: node sonda.mjs pacchetto.js uscita
import fs from 'node:fs'; import { chromium } from 'playwright';
const [, , pacco, out] = process.argv, V = {
  'napoli-bari': [[14.2681, 40.8518], [16.8719, 41.1171]], 'avellino-foggia': [[14.7906, 40.9146], [15.5446, 41.4622]], 'firenze-bologna': [[11.2558, 43.7696], [11.3426, 44.4949]],
  'matera-potenza': [[16.6043, 40.6664], [15.8056, 40.6404]], 'salerno-cosenza': [[14.7681, 40.6824], [16.2519, 39.2983]], 'milano-bergamo': [[9.19, 45.4642], [9.6773, 45.6983]] };
const b = await chromium.launch(), c = await b.newContext({ viewport: { width: 390, height: 844 }, locale: 'it-IT', timezoneId: 'Europe/Rome' }); await c.addInitScript(fs.readFileSync(pacco, 'utf8'));
const pg = await c.newPage(); await pg.goto('https://www.lenotedelfaro.it/app/nav/privacy.html', { waitUntil: 'commit', timeout: 20000 }).catch(() => { console.log('il sito non risponde da qui'); process.exit(0); }); await pg.waitForLoadState('domcontentloaded');
const esito = {};
await Promise.all(Object.entries(V).map(async ([n, [da, a]]) => {
  esito[n] = await pg.evaluate(async ({ da, a }) => {
    const base = { da, a, modo: 'auto', sterrate: 0, caselli: false, autostrade: false, panoramiche: false, traghetti: true, direzione: -1 }, m = {
      veloci: () => ITI.tomtom(base, 'sito'), senzaPedaggi: () => ITI.tomtom({ ...base, caselli: true }, 'sito'), senzaAutostrade: () => ITI.tomtom({ ...base, caselli: true, autostrade: true }, 'sito'),
      corte: () => ITI.tomtom({ ...base, tipo: 'shortest' }, 'sito'), vh: () => ITI.valhalla(base), vhNo: () => ITI.valhalla({ ...base, caselli: true, autostrade: true }), vhSi: () => ITI.valhalla({ ...base, tutte: 1 }) };
    const o = {}; for (const [k, f] of Object.entries(m)) { const t = performance.now(); try { o[k] = (await f()).map((r) => { const p = ITI.pedaggio(r); return { km: Math.round(r.metri / 100) / 10, min: Math.round(r.secondi / 60), rit: Math.round(r.ritardo / 60), aut: r.kmA == null ? null : Math.round(r.kmA / 100) / 10, ped: Math.round(p.tot * 100) / 100, haPed: !!r.pedaggio, via: r.via, curve: ITI.curve(r), l: ITI.V.lungo({ al: 1, c: [7.4, 5.4, 6.4], m: 1 }, r)?.tot, ms: Math.round(performance.now() - t), pts: r.pts.filter((_, i) => i % Math.max(1, Math.round(r.pts.length / 1500)) === 0 || i === r.pts.length - 1).map((q) => [Math.round(q[0] * 1e5) / 1e5, Math.round(q[1] * 1e5) / 1e5]) }; }); } catch (e) { o[k] = String(e.message ?? e); } }
    return o; }, { da, a });
  for (const [k, l] of Object.entries(esito[n])) console.log(n.padEnd(16), k.padEnd(16), typeof l === 'string' ? l : l.map((r) => `${r.km}km ${r.min}' (+${r.rit}) aut ${r.aut} ped ${r.ped} L ${r.l?.toFixed?.(1)} curve ${r.curve} ${r.via}`).join(' | '));
}));
fs.writeFileSync(out + '/percorsi.json', JSON.stringify(esito)); await b.close();
