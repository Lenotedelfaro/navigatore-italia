// Due versioni della pagina sugli stessi viaggi veri, una dopo l'altra: quanto ci mettono e quali strade propongono.
// node confronto-vero.mjs prima.html ora.html cartella   VIAGGI=0,1 ne prova solo alcuni; SCRIVI=1 salva le strade trovate, per provare la scelta senza rete
import fs from 'node:fs'; import { chromium } from 'playwright';
const [, , prima, ora, dir] = process.argv, righe = [], dici = (...a) => { const r = a.map((x) => typeof x === 'string' ? x : JSON.stringify(x)).join(' '); console.log(r); righe.push(r); fs.writeFileSync(dir + '/confronto.txt', righe.join('\n') + '\n'); };
const BN = [14.7820, 41.1297], VIAGGI = [['Benevento-Roma', BN, [12.4964, 41.9028]], ['Benevento-Pescara', BN, [14.2161, 42.4618]], ['Benevento-Taranto', BN, [17.2297, 40.4644]], ['Avellino-Bari', [14.7906, 40.9146], [16.8719, 41.1171]], ['Napoli-Cosenza', [14.2681, 40.8518], [16.2543, 39.2983]], ['Benevento-Campobasso', BN, [14.6564, 41.5603]], ['Firenze-Bologna', [11.2558, 43.7696], [11.3426, 44.4949]], ['Milano-Genova', [9.19, 45.4642], [8.9463, 44.4056]]];
const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] });
const breve = (l) => l.map((x) => `${x.n} ${Math.floor(x.min / 60)}h${String(x.min % 60).padStart(2, '0')} ${x.km}km${x.ped ? ' ' + x.ped + '€' : ''}`).join(' | ');
for (const [i, [nome, da, a]] of VIAGGI.entries()) {
  if (process.env.VIAGGI && !process.env.VIAGGI.split(',').includes(String(i))) continue; dici('=== ' + nome);
  for (const [che, file] of [['prima', prima], ['ora', ora]]) {
    const c = await b.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 1, isMobile: true, hasTouch: true, locale: 'it-IT', timezoneId: 'Europe/Rome', serviceWorkers: 'block', geolocation: { longitude: da[0], latitude: da[1], accuracy: 8 }, permissions: ['geolocation'] });
    await c.addInitScript(() => { localStorage['nav.garage'] = JSON.stringify({ veicoli: [{ id: 'a1', nome: 'Auto di prova', al: 1, moto: 0, c: [6.6, 4.9, 6], m: 1 }], spese: [], costi: {}, uso: { auto: 'a1' } }); });
    const pg = await c.newPage(); pg.setDefaultTimeout(40000); await c.route(/\/app\/nav\/partiora\.html/, (r) => r.fulfill({ status: 200, contentType: 'text/html; charset=utf-8', body: fs.readFileSync(file, 'utf8') })); const E = (f, x) => pg.evaluate(f, x);
    try {
      await pg.goto('https://www.lenotedelfaro.it/app/nav/partiora.html', { waitUntil: 'commit' }); await pg.waitForFunction("window.NAV&&NAV.S.chiaveSito==='sito'&&NAV.S.qui", null, { timeout: 45000 }); await pg.waitForTimeout(4000);
      for (let giro = 0; giro < 2; giro++) {
        const t = await E(async ([nome, a]) => { const t0 = performance.now(), dopo = () => Math.round(performance.now() - t0), attimo = () => new Promise((r) => setTimeout(r, 25)); const x = NAV.vaiA({ nome, dove: '', p: a }); while (!NAV.percorsi.length && dopo() < 40000) await attimo(); const primo = dopo(); await x; while (NAV.cercando && dopo() < 60000) await attimo(); return [primo, dopo()]; }, [nome, a]);
        const l = await E(() => (NAV.lista ?? NAV.percorsi.map((r) => ({ nome: r.nome, x: { r, ped: 0 } }))).map((v) => ({ n: v.nome, min: Math.round(v.x.r.secondi / 60), km: Math.round(v.x.r.metri / 1000), ped: Math.round(v.x.ped) || (v.x.r.pedaggio ? 'ped' : 0) }))); dici(che, `prima strada ${(t[0] / 1000).toFixed(1)} s, tutte ${(t[1] / 1000).toFixed(1)} s:`, breve(l)); await pg.waitForTimeout(800);
      }
      if (che === 'ora' && process.env.SCRIVI) { // quanto pesa chiedere più alternative, e quali strade arrivano prima della scelta
        const tutte = {}; for (const [k, q] of [['2', { quanti: 2 }], ['3', { quanti: 3 }], ['5', { quanti: 5 }], ['5 di nuovo', { quanti: 5 }], ['2 di nuovo', { quanti: 2 }], ['senza caselli', { quanti: 3, caselli: true }], ['senza autostrade', { quanti: 3, caselli: true, autostrade: true }]]) {
          const x = await E(async ([da, a, q]) => { const t0 = performance.now(); try { const x = await NAV.calcola({ ...NAV.S.opz, da, a, direzione: -1, soloTraffico: true, ...q }, 'sito', null, null); const ms = Math.round(performance.now() - t0), I = NAV.itinerari; return { ms, rs: x.rs.map((r) => { const c = NAV.auto.costo(r); return { secondi: r.secondi, metri: r.metri, pedaggio: r.pedaggio, pts: r.pts.map((p) => p.map((z) => +z.toFixed(5))), cum: [...r.cum].map(Math.round), ref: r.ref, via: r.via, sterrati: r.sterrati, ritardo: r.ritardo, quotaA: I.quota(r), costo: c && { v: 1, tot: c.tot, ped: c.ped, senza: c.senza } }; }) }; } catch (e) { return { ms: Math.round(performance.now() - t0), e: e.message, rs: [] }; } }, [da, a, q]); tutte[k] = x.rs;
          dici(`   chieste ${k}: ${x.ms} ms`, x.e ?? '', x.rs.map((r) => `${Math.floor(r.secondi / 3600)}h${String(Math.round(r.secondi / 60) % 60).padStart(2, '0')} ${Math.round(r.metri / 1000)}km${r.pedaggio ? ' ped' : ''}`).join(' | ')); await pg.waitForTimeout(400);
        }
        if (process.env.SCRIVI) fs.writeFileSync(`${dir}/${nome}.json`, JSON.stringify({ base: tutte['5'], caselli: tutte['senza caselli'], libere: tutte['senza autostrade'] }));
      }
    } catch (e) { dici(che, 'fermo:', e.message.slice(0, 200)); } await c.close();
  }
}
await b.close(); process.exit(0);
