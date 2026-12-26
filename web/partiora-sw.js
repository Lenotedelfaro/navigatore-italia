// Notifiche push e copia della pagina, così PartiOra si apre dalla schermata Home anche senza rete.
const COPIA = 'partiora-1', PAGINA = 'partiora.html';
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', (e) => { // prima la rete, la copia solo se manca
  if (e.request.mode !== 'navigate' || !new URL(e.request.url).pathname.endsWith('/' + PAGINA)) return;
  e.respondWith(fetch(e.request).then((r) => { if (r.ok) { const c = r.clone(); caches.open(COPIA).then((k) => k.put(PAGINA, c)).catch(() => {}); } return r; }).catch(async () => (await caches.match(PAGINA)) ?? Response.error()));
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
