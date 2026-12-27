// Notifiche push e copia della pagina, così PartiOra si apre subito dalla schermata Home, anche senza rete.
const COPIA = 'partiora-1', PAGINA = 'partiora.html';
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()));
// La copia salvata si apre subito; intanto si chiede al sito se la pagina è cambiata, e quella nuova vale dalla volta dopo.
// Con “v” nell'indirizzo (Cerca aggiornamenti) si passa dalla rete, e la copia resta di riserva.
const segno = (r) => (r?.headers.get('ETag') ?? '').replace(/^W\/|-gzip|-br/g, '') || r?.headers.get('Last-Modified') || '', numero = (t) => /name="?versione"? content="?(\d+)/.exec(t.slice(0, 4000))?.[1];
let lavoro = null; const rinnova = (forza) => lavoro ??= cerca(forza).finally(() => { lavoro = null; });
async function cerca(forza) {
  const k = await caches.open(COPIA), prima = await k.match(PAGINA), s = segno(prima);
  if (s && !forza) { const t = await fetch(PAGINA, { method: 'HEAD', cache: 'no-cache' }); if (!t.ok || segno(t) === s) return; } // poche decine di byte invece di dieci megabyte
  const r = await fetch(PAGINA, { cache: 'no-cache' }); if (!r.ok || !/html/.test(r.headers.get('Content-Type') ?? '')) return; const testo = await r.text(); if (!testo.includes('</html>')) return; // scaricata a metà: si tiene la vecchia
  const vecchia = prima ? numero(await prima.text()) : null; await k.put(PAGINA, new Response(testo, { headers: { 'Content-Type': 'text/html; charset=utf-8', ...(r.headers.get('ETag') ? { ETag: r.headers.get('ETag') } : {}), ...(r.headers.get('Last-Modified') ? { 'Last-Modified': r.headers.get('Last-Modified') } : {}) } }));
  if (vecchia && numero(testo) !== vecchia) for (const c of await self.clients.matchAll({ type: 'window' })) c.postMessage('nuova');
}
self.addEventListener('message', (e) => { if (e.data === 'rinnova') e.waitUntil(rinnova(true).catch(() => {})); });
self.addEventListener('fetch', (e) => {
  const u = new URL(e.request.url); if (e.request.mode !== 'navigate' || !u.pathname.endsWith('/' + PAGINA)) return;
  const rete = () => fetch(e.request).then((r) => { if (r.ok) { const c = r.clone(); e.waitUntil(caches.open(COPIA).then((k) => k.put(PAGINA, c)).catch(() => {})); } return r; });
  e.respondWith((async () => { const c = await caches.match(PAGINA); if (!c || u.searchParams.has('v')) return rete().catch(() => c ?? Response.error()); e.waitUntil(rinnova().catch(() => {})); return c; })());
});
self.addEventListener('push', (e) => e.waitUntil((async () => {
  let l = []; try {
    const segreto = await (await (await caches.open('partiora-push')).match('segreto')).text();
    l = (await (await fetch('api.php', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ azione: 'avvisi', segreto }) })).json()).avvisi ?? [];
  } catch { /* si mostra l'avviso generico */ }
  const c = await caches.open('partiora-push'), visto = +(await (await c.match('visto'))?.text() ?? 0), nuovi = l.filter((a) => a.id > visto).slice(0, 3); if (nuovi.length) await c.put('visto', new Response(String(l[0].id)));
  // iPhone toglie il permesso a chi riceve una notifica e non la mostra: qualcosa si fa vedere sempre
  for (const a of nuovi.length ? nuovi : [{ id: 0, titolo: 'PartiOra', testo: 'Ci sono novità dai tuoi amici.' }]) await self.registration.showNotification(a.titolo, { body: a.testo, icon: 'partiora-192.png', badge: 'partiora-192.png', tag: 'avviso-' + a.id });
})()));
self.addEventListener('notificationclick', (e) => { e.notification.close(); e.waitUntil(self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((l) => { const c = l.find((x) => x.url.includes(PAGINA)); return c ? c.focus() : self.clients.openWindow(PAGINA + '?da=avviso'); })); });
