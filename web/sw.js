// Conserva l'app sul dispositivo e le ultime parti di mappa viste.
const V = 'navigatore-3', M = 'mappa-1';
const APP = ['./', 'index.html', 'stile.css', 'app.js', 'nucleo.js', 'mezzo.js', 'strada.js', 'marchio/favicon.ico', 'marchio/partiora-192.png', 'manifest.webmanifest', 'lib/maplibre-gl.js', 'lib/maplibre-gl.css', 'lib/pmtiles.js', 'lib/three.js', 'lib/three/loaders/GLTFLoader.js', 'lib/three/utils/BufferGeometryUtils.js', 'assets/stili/giorno.json', 'assets/stili/notte.json', 'assets/stili/satellite.json', 'assets/stili/plastico.json', 'assets/sprite/icone.json', 'assets/sprite/icone.png', 'assets/sprite/icone@2x.json', 'assets/sprite/icone@2x.png', 'assets/modelli/citycar.glb'];
self.addEventListener('install', (e) => e.waitUntil(caches.open(V).then((c) => c.addAll(APP)).then(() => self.skipWaiting())));
self.addEventListener('activate', (e) => e.waitUntil(caches.keys().then((k) => Promise.all(k.filter((x) => x !== V && x !== M).map((x) => caches.delete(x)))).then(() => self.clients.claim())));
self.addEventListener('fetch', (e) => {
  const u = new URL(e.request.url); if (e.request.method !== 'GET') return;
  if (u.origin === location.origin) e.respondWith(caches.match(e.request, { ignoreSearch: true }).then((r) => { const n = fetch(e.request).then((x) => { if (x.ok) { const y = x.clone(); caches.open(V).then((c) => c.put(e.request, y)).catch(() => {}); } return x; }); if (r) { n.catch(() => {}); return r; } return n; }));
  else if (u.host === 'tiles.openfreemap.org') e.respondWith(caches.open(M).then(async (c) => { const r = await c.match(e.request); if (r) return r; const x = await fetch(e.request); if (x.ok) { c.put(e.request, x.clone()); c.keys().then((k) => { if (k.length > 3000) k.slice(0, 300).forEach((q) => c.delete(q)); }); } return x; }));
});
