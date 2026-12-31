// Quanto passa dal tocco sulla destinazione alla scheda completa, con il sito vero, una rete debole e un processore lento come quello di un telefono.
// node tempi-veri.mjs cartella nome=pagina.html [nome=pagina.html …]   RETE=3 megabit al secondo, CPU=4 volte più lento
import fs from 'node:fs'; import { chromium } from 'playwright';
const [, , dir, ...pagine] = process.argv, RETE = +(process.env.RETE ?? 3), CPU = +(process.env.CPU ?? 4), righe = [], dici = (...a) => { const r = a.map((x) => typeof x === 'string' ? x : JSON.stringify(x)).join(' '); console.log(r); righe.push(r); fs.writeFileSync(dir + '/tempi.txt', righe.join('\n') + '\n'); };
const DA = [14.7820, 41.1297], METE = [['Roma', [12.4964, 41.9028]], ['Bari', [16.8719, 41.1171]]];
const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] });
for (const giro of [1, 2]) for (const p of pagine) {
  const [nome, file] = p.split('='), c = await b.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 1, isMobile: true, hasTouch: true, locale: 'it-IT', timezoneId: 'Europe/Rome', serviceWorkers: 'block', geolocation: { longitude: DA[0], latitude: DA[1], accuracy: 8 }, permissions: ['geolocation'] });
  await c.addInitScript(() => { localStorage['nav.garage'] = JSON.stringify({ veicoli: [{ id: 'a1', nome: 'Auto di prova', al: 1, moto: 0, c: [6.6, 4.9, 6], m: 1 }], spese: [], costi: {}, uso: { auto: 'a1' } }); });
  const pg = await c.newPage(); pg.setDefaultTimeout(60000); await c.route(/\/app\/nav\/partiora\.html/, (r) => r.fulfill({ status: 200, contentType: 'text/html; charset=utf-8', body: fs.readFileSync(file, 'utf8') }));
  const cdp = await c.newCDPSession(pg), rete = new Map(); await cdp.send('Network.enable'); let zero = Date.now();
  cdp.on('Network.requestWillBeSent', (e) => { if (/^(data|blob)/.test(e.request.url)) return; let u = e.request.url.replace(/^https:\/\/(www\.)?/, '').slice(0, 60); const d = e.request.postData ?? ''; if (/api\.php$/.test(u)) u = 'api ' + (d.match(/"azione":"(\w+)"/)?.[1] ?? '') + (/calculateRoute/.test(d) ? ' percorso' : ''); rete.set(e.requestId, { u, da: Date.now() }); });
  cdp.on('Network.loadingFinished', (e) => { const x = rete.get(e.requestId); if (x) { x.a = Date.now(); x.kb = Math.round(e.encodedDataLength / 1024); } });
  try {
    await cdp.send('Network.emulateNetworkConditions', { offline: false, latency: 80, downloadThroughput: RETE * 125000, uploadThroughput: 125000 }); await cdp.send('Emulation.setCPUThrottlingRate', { rate: CPU });
    const t0 = Date.now(); await pg.goto('https://www.lenotedelfaro.it/app/nav/partiora.html', { waitUntil: 'commit' }); await pg.waitForFunction("window.NAV&&NAV.S.chiaveSito==='sito'&&NAV.S.qui", null, { timeout: 60000 }); dici(`=== ${nome}, giro ${giro}: pagina pronta in ${((Date.now() - t0) / 1000).toFixed(1)} s`); await pg.waitForTimeout(2500);
    for (const [meta, a, riapre] of [...METE, ['Roma, pagina riaperta', METE[0][1], 1]]) {
      if (riapre) { await pg.goto('https://www.lenotedelfaro.it/app/nav/partiora.html?r=1', { waitUntil: 'commit' }); await pg.waitForFunction("window.NAV&&NAV.S.chiaveSito==='sito'&&NAV.S.qui", null, { timeout: 60000 }); await pg.waitForTimeout(4500); }
      zero = Date.now(); const prima = new Set(rete.keys());
      const t = await pg.evaluate(async ([nome, a]) => { const t0 = performance.now(), dopo = () => Math.round(performance.now() - t0), quadro = () => new Promise((r) => requestAnimationFrame(() => setTimeout(r, 0))); NAV.vaiA({ nome, dove: '', p: a }); const f = document.querySelector('#itinerari'); let scheda = 0, lunghi = 0, ultimo = t0; while (dopo() < 45000) { await quadro(); const ora = performance.now(); if (ora - ultimo > 200) lunghi += ora - ultimo; ultimo = ora; if ([...f.querySelectorAll('button')].some((x) => x.textContent === 'Parti')) { scheda = dopo(); break; } } const attese = Math.round(lunghi); let ferma = 0; while (dopo() < 45000) { await quadro(); if (!NAV.mappa?.isMoving()) { ferma = dopo(); break; } } let tutte = ferma; while (dopo() < 45000 && NAV.cercando) { await quadro(); tutte = dopo(); } return { tutte, scheda, attese, ferma, strade: NAV.percorsi?.length ?? 0 }; }, [meta, a]);
      const l = [...rete].filter(([k, x]) => !prima.has(k) && x.da - zero < t.scheda || prima.has(k) && !(x.a < zero) && x.da < zero).map(([, x]) => x).sort((x, y) => x.da - y.da), kb = l.reduce((s, x) => s + (x.kb ?? 0), 0);
      dici(`${meta}: prima strada ${(t.scheda / 1000).toFixed(1)} s, tutte ${(Math.max(t.scheda, t.tutte === t.ferma ? 0 : t.tutte) / 1000).toFixed(1)} s, mappa ferma ${(t.ferma / 1000).toFixed(1)} s, strade ${t.strade}, pagina bloccata ${(t.attese / 1000).toFixed(1)} s, rete ${kb} kB in ${l.length} richieste`); for (const x of l.filter((x) => (x.kb ?? 99) > 15 || /^api/.test(x.u)).slice(0, 14)) dici(`     ${((x.da - zero) / 1000).toFixed(1)}–${x.a ? ((x.a - zero) / 1000).toFixed(1) : '…'} s  ${x.kb ?? '?'} kB  ${x.u}`); await pg.waitForTimeout(1500);
    }
  } catch (e) { dici(nome, 'fermo:', e.message.slice(0, 200)); } await c.close();
}
await b.close(); process.exit(0);
