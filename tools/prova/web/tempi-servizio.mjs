// Quanto ci mette il servizio dei percorsi attraverso il sito vero, con richieste diverse: serve a capire che cosa allunga l'attesa.
// node tempi-servizio.mjs cartella
import fs from 'node:fs'; const dir = process.argv[2], righe = [], dici = (r) => { console.log(r); righe.push(r); fs.writeFileSync(dir + '/servizio.txt', righe.join('\n') + '\n'); };
const U = 'https://www.lenotedelfaro.it/app/nav/api.php', T = { lungo: [[41.1297, 14.7820], [41.9028, 12.4964]], medio: [[40.9142, 14.7906], [41.1171, 16.8719]], corto: [[44.4938, 11.3387], [44.5150, 11.2860]] }, S = ['motorway', 'tollRoad', 'speedLimit'];
const base = { traffic: 'true', instructionsType: 'text', language: 'it-IT', travelMode: 'car', routeType: 'fastest' };
const V = { 'com’è (3 strade)': { ...base, maxAlternatives: '2' }, 'una strada sola': { ...base, maxAlternatives: '0' }, 'due strade': { ...base, maxAlternatives: '1' }, '3 strade senza istruzioni': { ...base, instructionsType: undefined, language: undefined, maxAlternatives: '2' } };
const chiedi = async (corpo) => { const t = performance.now(), r = await fetch(U, { method: 'POST', headers: { 'Content-Type': 'application/json', 'User-Agent': 'prova', Origin: 'https://www.lenotedelfaro.it' }, body: JSON.stringify(corpo), signal: AbortSignal.timeout(20000) }), a = performance.now() - t, b = await r.arrayBuffer(); return { s: r.status, primo: a, tutto: performance.now() - t, kb: b.byteLength / 1024, zip: +(r.headers.get('content-length') ?? 0) / 1024 }; };
const mezzo = (l) => [...l].sort((a, b) => a - b)[l.length >> 1], ore = {};
await chiedi({ azione: 'base', tt: 1 }).catch(() => {}); for (let giro = 0; giro < 4; giro++) {
  for (const [n, c] of [['solo il sito (base)', { azione: 'base', tt: 1 }], ['strade chiuse segnalate', { azione: 'chiuse' }]]) try { (ore[n] ??= []).push(await chiedi(c)); } catch (e) { dici(n + ' ' + e.message); }
  for (const [tn, [a, b]] of Object.entries(T)) for (const [vn, v] of Object.entries(V)) { const u = new URLSearchParams(Object.entries(v).filter(([, x]) => x)); for (const s of S) u.append('sectionType', s); u.append('avoid', 'unpavedRoads'); try { (ore[tn + ', ' + vn] ??= []).push(await chiedi({ azione: 'tt', via: `/routing/1/calculateRoute/${a.join()}:${b.join()}/json`, u: String(u).replaceAll('+', '%20') })); } catch (e) { dici(tn + vn + ' ' + e.message); } await new Promise((f) => setTimeout(f, 250)); }
}
for (const [n, l] of Object.entries(ore)) dici(`${n}: ${Math.round(mezzo(l.map((x) => x.tutto)))} ms (da ${Math.round(Math.min(...l.map((x) => x.tutto)))} a ${Math.round(Math.max(...l.map((x) => x.tutto)))}), ${mezzo(l.map((x) => x.kb)).toFixed(0)} kB (${mezzo(l.map((x) => x.zip)).toFixed(0)} in rete), stato ${[...new Set(l.map((x) => x.s))]}`);
process.exit(0);
