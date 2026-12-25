import { calcola, Guida, frase, nomeVia, metri, tempo, cerca, puntoA, dist } from './nucleo.js';
import { Mezzo, THREE, GLTFLoader, ambiente } from './mezzo.js';
const $ = (s) => document.querySelector(s), el = (t, p = {}, ...c) => { const e = Object.assign(document.createElement(t), p); e.append(...c); return e; };
const leggi = (k, d) => { try { return JSON.parse(localStorage['nav.' + k]) ?? d; } catch { return d; } }, scrivi = (k, v) => { try { localStorage['nav.' + k] = JSON.stringify(v); } catch { /* memoria non disponibile */ } };
const S = { stile: leggi('stile', 'auto'), auto: leggi('auto', 'citycar'), colore: leggi('colore', { citycar: '#8fb7bd', moto: '#c92f1f', piedi: '#e2542c' }), opz: leggi('opz', { modo: 'auto', caselli: false, autostrade: false, traghetti: false, panoramiche: false, sterrate: 0 }), chiave: leggi('chiave', ''), voce: leggi('voce', true), tre: true, qui: null, rotta: -1, vel: 0, segui: true };
const AUTO = { citycar: 'Citycar ibrida', crossover: 'Crossover', utilitaria: 'Utilitaria', suv: 'SUV 7 posti', piccola4x4: 'Piccola 4x4', compatta: 'Compatta' };
const COLORI = ['#c92f1f', '#f1f2f0', '#2458a8', '#8fb7bd', '#8a9a3c', '#e5ad2e', '#59656c', '#b39a78', '#15181b'];
const STILI = { auto: 'Automatico', giorno: 'Cartello', notte: 'Notte', satellite: 'Satellite', plastico: 'Plastico' };
const FRECCE = { dx: 'M14 48V28a8 8 0 0 1 8-8h20M32 9l11 11-11 11', sx: 'M38 48V28a8 8 0 0 0-8-8H10M20 9L9 20l11 11', legg_dx: 'M18 48V32L38 12M24 11h15v15', legg_sx: 'M34 48V32L14 12M28 11H13v15', str_dx: 'M16 48V14l22 22M38 20v17H22', str_sx: 'M36 48V14L14 36M14 20v17h16', tieni_dx: 'M20 48V34c0-8 14-8 14-24M24 18L34 7l10 11M20 30V20', tieni_sx: 'M32 48V34c0-8-14-8-14-24M8 18L18 7l10 11M32 30V20', inversione: 'M36 48V20a10 10 0 0 0-20 0v20M7 31l9 10 9-10', rotatoria: 'M26 48V38M26 38a11 11 0 1 1 10-7M30 22h13V9', arrivo: 'M16 48V8M16 9h22l-6 8 6 8H16', immissione: 'M30 48V8M20 18L30 7l10 11M12 44c0-12 18-10 18-22', dritto: 'M26 48V8M14 20L26 7l12 13' };
Object.assign(FRECCE, { uscita_dx: FRECCE.legg_dx, uscita_sx: FRECCE.legg_sx, traghetto: FRECCE.dritto, parti: FRECCE.dritto });

const avviso = (t) => { const a = $('#avviso'); a.textContent = t; a.hidden = false; clearTimeout(avviso.t); avviso.t = setTimeout(() => { a.hidden = true; }, 4500); };
let vociOk = null;
function parla(t) { if (!S.voce || !window.speechSynthesis) return; const u = new SpeechSynthesisUtterance(t); u.lang = 'it-IT'; vociOk ??= speechSynthesis.getVoices().find((v) => v.lang.startsWith('it')); if (vociOk) u.voice = vociOk; speechSynthesis.speak(u); }

// --- mappa ---
const archivio = new pmtiles.Protocol(); maplibregl.addProtocol('pmtiles', archivio.tile);
let offline = null; // file PMTiles scelto dalla persona
const base = window.BASE ?? new URL('assets/', location.href).href;
function notteOra() { const h = new Date().getHours(), m = new Date().getMonth(), [a, b] = [[7, 17], [7, 18], [6, 18], [6, 20], [5, 20], [5, 21], [5, 21], [6, 20], [6, 19], [7, 18], [7, 17], [7, 17]][m]; return h < a || h >= b; }
const stileOra = () => S.stile === 'auto' ? (notteOra() ? 'notte' : 'giorno') : S.stile;
async function stile() {
  const n = stileOra(), j = await (await fetch(`assets/stili/${n}.json`)).json();
  j.glyphs = base + 'glyphs/{fontstack}/{range}.pbf'; j.sprite = base + 'sprite/icone';
  if (offline) j.sources.mappa = { type: 'vector', url: 'pmtiles://' + offline };
  else if (window.PROVA) j.sources.mappa = window.PROVA;
  if (n === 'satellite' && S.chiave) j.sources.satellite = { type: 'raster', tileSize: 256, maxzoom: 19, tiles: [`https://api.tomtom.com/map/1/tile/sat/main/{z}/{x}/{y}.jpg?key=${S.chiave}`], attribution: '© TomTom' };
  document.documentElement.dataset.stile = n; return j;
}
const mappa = window.mappa = new maplibregl.Map({ container: 'mappa', style: await stile(), center: [12.5, 42.3], zoom: 5.2, maxPitch: 72, attributionControl: { compact: true }, canvasContextAttributes: { antialias: true } });
// la mappa è arrivata quando si riceve il primo riquadro vero
let riquadri = false; mappa.on('data', (e) => { if (e.sourceId === 'mappa' && e.tile?.state === 'loaded') { riquadri = true; window.mappaArrivata?.(); } });
let guasti = 0; mappa.on('error', (e) => { if (!riquadri && e.sourceId === 'mappa' && !guasti++) setTimeout(() => riquadri || window.mappaAssente?.(), 1500); });
setTimeout(() => riquadri || window.mappaAssente?.(), 15000);
const mezzo = window.mezzo = new Mezzo();
const usato = () => S.opz.modo === 'auto' ? S.auto : S.opz.modo, tinta = () => S.colore[usato()] ?? '#c92f1f';
let percorsi = [], scelto = 0, meta = null, fonte = '', guida = null, demo = null;
const linea = (r) => ({ type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: r?.pts ?? [] } });
function arreda() {
  if (mappa.getSource('percorso')) return;
  const c = mappa.getStyle().metadata.colori, largo = (k) => ['interpolate', ['exponential', 1.5], ['zoom'], 6, 3.5 * k, 13, 6 * k, 16, 15 * k, 18, 32 * k, 20, 90 * k];
  mappa.setSky({ 'sky-color': c.cielo, 'horizon-color': c.orizzonte, 'fog-color': c.orizzonte, 'sky-horizon-blend': .6, 'horizon-fog-blend': .6, 'fog-ground-blend': .75 });
  mappa.addSource('percorso', { type: 'geojson', data: linea() }); mappa.addSource('alternative', { type: 'geojson', data: { type: 'FeatureCollection', features: [] } }); mappa.addSource('meta', { type: 'geojson', data: { type: 'FeatureCollection', features: [] } });
  if (S.chiave) { mappa.addSource('traffico', { type: 'raster', tileSize: 256, tiles: [`https://api.tomtom.com/traffic/map/4/tile/flow/${c.cielo === '#1d1838' ? 'relative0-dark' : 'relative0'}/{z}/{x}/{y}.png?key=${S.chiave}`], attribution: '© TomTom' }); mappa.addLayer({ id: 'traffico', type: 'raster', source: 'traffico', paint: { 'raster-opacity': .8 } }, 'ancora-percorso'); }
  const riga = (id, src, col, k, p = {}) => mappa.addLayer({ id, type: 'line', source: src, layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': col, 'line-width': largo(k), ...p } }, 'ancora-percorso');
  riga('alt-bordo', 'alternative', c.bordoAlternativa, 1.05); riga('alt', 'alternative', c.alternativa, .7);
  riga('perc-bordo', 'percorso', c.bordo, 1.4); if (S.opz.modo === 'piedi') riga('perc', 'percorso', c.percorso, .8, { 'line-dasharray': [.01, 1.6] }); else riga('perc', 'percorso', c.percorso, 1);
  mappa.addLayer({ id: 'perc-velo', type: 'line', source: 'percorso', minzoom: 14.6, layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': c.percorso, 'line-width': largo(.8), 'line-opacity': .3 } }, 'luoghi-utili'); // il percorso si intravede dietro i palazzi
  mappa.addLayer({ id: 'meta', type: 'symbol', source: 'meta', layout: { 'icon-image': 'arrivo', 'icon-anchor': 'bottom', 'icon-allow-overlap': true } });
  mappa.addLayer(mezzo); disegna();
}
function disegna() {
  if (!mappa.getSource('percorso')) return;
  mappa.getSource('percorso').setData(linea(percorsi[scelto])); mappa.getSource('alternative').setData({ type: 'FeatureCollection', features: guida ? [] : percorsi.filter((_, i) => i !== scelto).map(linea) });
  mappa.getSource('meta').setData({ type: 'FeatureCollection', features: meta ? [{ type: 'Feature', properties: {}, geometry: { type: 'Point', coordinates: meta.p } }] : [] });
}
async function cambiaStile() { mappa.setStyle(await stile(), { diff: false }); mappa.once('style.load', () => { arreda(); mezzo.notte(stileOra() === 'notte'); mezzo.carica(usato(), tinta()); }); }
mappa.on('load', () => { arreda(); mezzo.notte(stileOra() === 'notte'); mezzo.carica(usato(), tinta()); });
mappa.on('dragstart', () => { S.segui = false; }); mappa.on('error', (e) => console.warn(e.error?.message));
let sceltaPartenza = false;
mappa.on('click', (e) => { if (!sceltaPartenza) return; sceltaPartenza = false; mappa.getCanvas().style.cursor = ''; S.manuale = true; S.qui = e.lngLat.toArray(); muovi(S.qui, 0, 1); if (meta) vaiA(meta); });
mappa.on('contextmenu', (e) => vaiA({ nome: 'Punto sulla mappa', dove: '', p: e.lngLat.toArray() }));
mappa.on('click', 'alt', (e) => { const i = percorsi.map((r, k) => [k, k === scelto ? 1e9 : Math.min(...r.pts.map((p) => dist(p, e.lngLat.toArray())))]).sort((a, b) => a[1] - b[1])[0]?.[0]; if (i >= 0) scegli(i); });

// --- posizione ---
let anim = 0, prima = null;
function muovi(p, d, ms = 900) { // scorrimento fluido fra due rilevamenti
  const a = prima ?? { p, d }, t0 = performance.now(), giro = ((d - a.d + 540) % 360) - 180; cancelAnimationFrame(anim);
  const f = (t) => { const k = Math.min(1, (t - t0) / ms), q = { p: [a.p[0] + (p[0] - a.p[0]) * k, a.p[1] + (p[1] - a.p[1]) * k], d: a.d + giro * Math.min(1, k * 1.6) }; prima = q; mezzo.pos = q.p; mezzo.dir = q.d; if (S.segui && guida) mappa.jumpTo({ center: q.p, bearing: S.tre ? q.d : 0, pitch: S.tre ? 62 : 0, zoom: zoomGuida(), padding: { top: innerHeight * .38, bottom: 0, left: innerWidth > 800 ? 200 : 0, right: 0 } }); else mappa.triggerRepaint(); if (k < 1) anim = requestAnimationFrame(f); };
  anim = requestAnimationFrame(f);
}
let zg = 17.4; const zoomGuida = () => { const v = S.vel * 3.6, z = S.opz.modo === 'piedi' ? 18.4 : v > 100 ? 15.6 : v > 70 ? 16.2 : v > 45 ? 16.8 : 17.4; zg += (z - zg) * .02; return zg; };
function posizione(c) {
  const p = [c.longitude, c.latitude], v = c.speed ?? 0; if (c.heading != null && !Number.isNaN(c.heading) && v > 1) S.rotta = c.heading; S.vel = v; const primo = !S.qui; S.qui = p;
  if (guida) { segui(p, S.rotta, v, c.accuracy ?? 10); return; }
  if (primo && meta && !percorsi.length) { muovi(p, 0, 1); vaiA(meta); return; }
  muovi(p, S.rotta >= 0 ? S.rotta : 0); if (primo) mappa.easeTo({ center: p, zoom: 16.4, pitch: S.tre ? 58 : 0, duration: 1600 });
}
let ascolto = 0;
function gps() { if (ascolto || !navigator.geolocation) return; ascolto = navigator.geolocation.watchPosition((g) => demo || (S.manuale && !guida) || posizione(g.coords), (e) => { ascolto = 0; avviso(e.code === 1 ? 'Consenti la posizione per usare il navigatore.' : 'Posizione non disponibile.'); }, { enableHighAccuracy: true, maximumAge: 1000 }); }

// --- ricerca ---
let att = null, rit = 0; const box = $('#esiti');
function mostra(l) { box.replaceChildren(...l.map((r) => el('button', { type: 'button', role: 'option', onclick: () => { box.hidden = true; $('#q').value = r.nome; $('#q').blur(); vaiA(r); } }, el('b', { textContent: r.nome }), el('span', { textContent: r.dove })))); box.hidden = !l.length; }
$('#q').oninput = (e) => { clearTimeout(rit); const t = e.target.value.trim(); if (t.length < 3) { mostra(t ? [] : leggi('recenti', [])); return; } rit = setTimeout(async () => { att?.abort(); att = new AbortController(); try { mostra(await cerca(t, S.qui ?? mappa.getCenter().toArray(), att.signal)); } catch (x) { if (x.name !== 'AbortError') avviso('Per cercare serve internet.'); } }, 350); };
$('#q').onfocus = (e) => { if (!e.target.value) mostra(leggi('recenti', [])); }; $('#q').onkeydown = (e) => { if (e.key === 'Enter') box.querySelector('button')?.click(); };
document.addEventListener('pointerdown', (e) => { if (!e.target.closest('.cerca')) box.hidden = true; });

// --- itinerari ---
async function vaiA(l) {
  meta = l; scrivi('recenti', [l, ...leggi('recenti', []).filter((x) => x.nome !== l.nome)].slice(0, 6)); percorsi = []; scelto = 0;
  if (!S.qui) { gps(); mappa.flyTo({ center: l.p, zoom: 13, pitch: 0 }); disegna(); foglio('Attendo la tua posizione. Se il dispositivo non la fornisce, scegli tu la partenza.'); return; }
  foglio('Calcolo il percorso…'); disegna();
  try { const r = await calcola({ ...S.opz, da: S.qui, a: l.p, direzione: S.vel > 2 ? S.rotta : -1 }, S.chiave); if (meta !== l) return; percorsi = r.rs; fonte = r.fonte; scelto = Math.max(0, percorsi.findIndex((x) => x.nome === 'Più veloce')); disegna(); inquadra(); foglio(); }
  catch (e) { console.warn(e); foglio(navigator.onLine ? 'Con queste opzioni non trovo un percorso. Prova a togliere qualche divieto.' : 'Senza internet la versione HTML non può calcolare percorsi: usa l’app Android.'); }
}
function inquadra() { const b = new maplibregl.LngLatBounds(); percorsi.forEach((r) => r.pts.forEach((p) => b.extend(p))); if (!b.isEmpty()) mappa.fitBounds(b, { pitch: 0, bearing: 0, duration: 900, padding: innerWidth > 800 ? { left: 470, top: 60, right: 90, bottom: 60 } : { left: 40, right: 80, top: 90, bottom: Math.min(innerHeight * .55, 430) } }); }
function scegli(i) { scelto = i; disegna(); foglio(); }
const sigla = (r) => r.ref ? el('span', { className: 'targa ' + (/^A\d|^A \d|^RA|^E/.test(r.ref) ? 'a' : ''), textContent: r.ref }) : r.sterrati > r.metri * .3 ? el('span', { className: 'targa s', textContent: 'STR' }) : el('span', { className: 'targa x', textContent: 'VIA' });
function foglio(msg) {
  const f = $('#itinerari'), o = S.opz, cambia = (k, v) => { o[k] = v; scrivi('opz', o); if (k === 'modo') cambiaStile(); vaiA(meta); };
  const tre = el('div', { className: 'tre' }, ...Object.entries({ auto: 'Auto', moto: 'Moto', piedi: 'A piedi' }).map(([k, t]) => { const b = el('button', { type: 'button', textContent: t, onclick: () => cambia('modo', k) }); b.ariaPressed = o.modo === k; return b; }));
  const gt = (t, on, fn) => { const b = el('button', { type: 'button', textContent: t, onclick: fn }); b.ariaPressed = !!on; return b; };
  const g = el('div', { className: 'gettoni' }, ...(o.modo === 'piedi' ? [] : [gt('Evita caselli', o.caselli, () => cambia('caselli', !o.caselli)), gt('Evita autostrade', o.autostrade, () => cambia('autostrade', !o.autostrade)), gt('Panoramiche', o.panoramiche, () => cambia('panoramiche', !o.panoramiche))]), gt(['Sterrate: evita', 'Sterrate: consenti', 'Sterrate: preferisci'][o.sterrate], o.sterrate, () => cambia('sterrate', (o.sterrate + 1) % 3)), gt('Evita traghetti', o.traghetti, () => cambia('traghetti', !o.traghetti)));
  const chiudi = el('button', { type: 'button', ariaLabel: 'Chiudi', innerHTML: '<svg viewBox="0 0 20 20"><path d="M4 4l12 12M16 4L4 16"/></svg>', onclick: () => { f.hidden = true; meta = null; percorsi = []; $('#q').value = ''; disegna(); } });
  const righe = percorsi.map((r, i) => { const b = el('button', { type: 'button', className: 'via', onclick: () => scegli(i) }, sigla(r), el('span', {}, el('b', { textContent: r.nome }), el('small', { textContent: [r.via, r.pedaggio ? 'pedaggio' : '', r.ritardo > 60 ? `traffico +${Math.round(r.ritardo / 60)} min` : r.ritardo >= 0 ? 'scorrevole' : '', r.sterrati > 50 ? metri(r.sterrati) + ' sterrati' : ''].filter(Boolean).join(', ') })), el('span', { className: 'd' }, el('b', { textContent: tempo(r.secondi) }), el('small', { textContent: metri(r.metri) }))); b.ariaPressed = i === scelto; return b; });
  f.replaceChildren(el('div', { className: 'testa' }, el('h2', { textContent: meta.nome }), chiudi), tre, g, ...(msg ? [el('p', { className: 'nota', textContent: msg })] : righe), ...(msg?.startsWith('Calcolo') ? [] : [el('button', { type: 'button', className: 'link', textContent: 'Scegli la partenza sulla mappa', onclick: () => { sceltaPartenza = true; mappa.getCanvas().style.cursor = 'crosshair'; f.hidden = true; avviso('Tocca la mappa nel punto di partenza'); } })]), ...(percorsi.length ? [el('div', { className: 'riga' }, el('button', { type: 'button', className: 'grande', textContent: 'Parti', onclick: () => parti(false) }), el('button', { type: 'button', className: 'grande', textContent: 'Prova', onclick: () => parti(true) }))] : []), ...(percorsi.length && fonte !== 'traffico' ? [el('p', { className: 'nota', textContent: 'Tempi senza traffico: per averlo in tempo reale aggiungi la chiave nelle impostazioni.' })] : [])); f.hidden = false;
}

// --- navigazione ---
let blocco = null, ricalcolo = false;
async function parti(finta) {
  const r = percorsi[scelto]; guida = new Guida(r, S.opz.modo); S.segui = true; prima = null; zg = 17; $('#itinerari').hidden = true; $('#guida').hidden = false; document.body.classList.add('in-guida'); disegna();
  try { blocco = await navigator.wakeLock?.request('screen'); } catch { /* non supportato */ }
  if (finta) { let at = 0; demo = setInterval(() => { const lim = S.opz.modo === 'piedi' ? 1.4 : Math.min(33, (r.limit[guida.seg] || 50) / 3.6); at = Math.min(r.metri, at + lim); const q = puntoA(r, at); S.vel = lim; segui(q.p, q.dir, lim, 5); }, 1000); } else { gps(); if (S.qui) segui(S.qui, S.rotta, S.vel, 10); }
}
function fine() { clearInterval(demo); demo = null; guida = null; meta = null; percorsi = []; blocco?.release?.(); blocco = null; $('#guida').hidden = true; $('#q').value = ''; document.body.classList.remove('in-guida'); disegna(); mappa.easeTo({ pitch: S.tre ? 50 : 0, padding: { top: 0, bottom: 0, left: 0, right: 0 } }); window.speechSynthesis?.cancel(); }
async function segui(p, rotta, v, acc) {
  const s = guida.passo(p, rotta, v, acc); muovi(s.p, s.dir);
  if (s.di) parla(s.di);
  if (s.arrivato) { avviso('Sei arrivato a destinazione'); fine(); return; }
  if (s.fuori && !ricalcolo && meta) { ricalcolo = true; avviso('Ricalcolo il percorso…'); try { const n = await calcola({ ...S.opz, da: p, a: meta.p, direzione: rotta }, S.chiave); if (guida) { percorsi = n.rs; scelto = 0; guida = new Guida(percorsi[0], S.opz.modo); guida.via = true; disegna(); } } catch { avviso('Non riesco a ricalcolare: serve internet.'); } setTimeout(() => { ricalcolo = false; }, 5000); return; }
  const m = s.man, c = $('#cartello'); c.className = s.sterrato ? 's' : /^(A|RA)\s?\d/.test(m.ref ?? '') ? 'a' : '';
  c.innerHTML = `<div><svg viewBox="0 0 52 52" aria-hidden="true"><path d="${FRECCE[m.tipo] ?? FRECCE.dritto}"/></svg><p style="margin:0"><b></b><span></span></p></div>`; c.querySelector('b').textContent = metri(s.tra); c.querySelector('span').textContent = nomeVia(m) || (m.exit ? `Rotatoria, uscita ${m.exit}` : frase(m));
  $('#poi').textContent = s.poi && s.poi.at - m.at < 400 && s.tra < 600 ? 'poi ' + (nomeVia(s.poi) || frase(s.poi).toLowerCase()) : '';
  $('#limite').textContent = S.opz.modo !== 'piedi' && s.limite ? s.limite : ''; const k = Math.round(v * 3.6); $('#kmh').textContent = k + ' km/h'; $('#kmh').className = s.limite && k > s.limite + 5 ? 'troppo' : '';
  $('#arrivo').textContent = 'Arrivo ' + new Date(Date.now() + s.secondi * 1000).toLocaleTimeString('it-IT', { hour: 'numeric', minute: '2-digit' }); $('#resta').textContent = `${tempo(s.secondi)}, ${metri(s.resta)}`;
}
$('#b-fine').onclick = fine; $('#b-voce').onclick = (e) => { S.voce = !S.voce; scrivi('voce', S.voce); e.currentTarget.ariaPressed = S.voce; }; $('#b-voce').ariaPressed = S.voce;

// --- pulsanti laterali ---
$('#b-3d').onclick = (e) => { S.tre = !S.tre; e.currentTarget.textContent = S.tre ? '3D' : '2D'; if (!guida) mappa.easeTo({ pitch: S.tre ? 58 : 0 }); };
$('#b-qui').onclick = () => { S.segui = true; S.manuale = false; gps(); if (S.qui) mappa.easeTo({ center: S.qui, zoom: Math.max(16, mappa.getZoom()), pitch: S.tre ? 58 : 0 }); };
const D = $('#finestra'); D.addEventListener('click', (e) => { if (e.target === D) D.close(); });
function finestra(titolo, ...c) { D.replaceChildren(el('div', { className: 'testa' }, el('h2', { textContent: titolo }), el('button', { type: 'button', ariaLabel: 'Chiudi', innerHTML: '<svg viewBox="0 0 20 20"><path d="M4 4l12 12M16 4L4 16"/></svg>', onclick: () => D.close() })), ...c); if (!D.open) D.showModal(); }
$('#b-stile').onclick = () => finestra('Aspetto della mappa', el('div', { className: 'griglia' }, ...Object.entries(STILI).map(([k, t]) => { const b = el('button', { type: 'button', textContent: t, onclick: () => { S.stile = k; scrivi('stile', k); cambiaStile(); D.close(); } }); b.style.minHeight = '60px'; b.ariaPressed = S.stile === k; return b; })), el('p', { className: 'nota', textContent: 'Automatico usa Cartello di giorno e Notte quando fa buio.' }));
let vetrina = null;
async function anteprime(celle) { // un solo disegnatore per tutte le miniature
  vetrina ??= (() => { const r = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true }); r.setSize(300, 200); r.toneMapping = THREE.ACESFilmicToneMapping; const s = new THREE.Scene(); s.environment = ambiente(r); const l = new THREE.DirectionalLight('#fff', 1.8); l.position.set(3, 6, 4); s.add(l); return { r, s, c: new THREE.PerspectiveCamera(24, 1.5, .1, 60), l: new GLTFLoader(), m: {} }; })();
  for (const [k, cv] of celle) { const g = (vetrina.m[k] ??= (await vetrina.l.loadAsync(`assets/modelli/${k}.glb`)).scene), col = S.colore[k] ?? '#59656c'; g.traverse((o) => { if (o.isMesh) { if (o.material.name === 'vernice') o.material.color.set(col); o.renderOrder = o.material.name === 'ombra' ? 0 : o.material.transparent ? 2 : 1; } }); vetrina.s.add(g); const d = ['moto', 'piedi'].includes(k) ? 5.4 : 8; vetrina.c.position.set(-d * .62, d * .26, -d * .74); vetrina.c.lookAt(0, ['moto', 'piedi'].includes(k) ? .88 : .66, 0); vetrina.r.render(vetrina.s, vetrina.c); vetrina.s.remove(g); cv.getContext('2d').clearRect(0, 0, 300, 200); cv.getContext('2d').drawImage(vetrina.r.domElement, 0, 0, 300, 200); }
}
$('#b-garage').onclick = function garage() {
  const att = usato(), celle = [], lista = { ...AUTO, moto: 'Moto', piedi: 'A piedi' };
  const g = el('div', { className: 'griglia' }, ...Object.entries(lista).map(([k, t]) => { const cv = el('canvas', { width: 300, height: 200 }); celle.push([k, cv]); const b = el('button', { type: 'button', onclick: () => { if (k in AUTO) { S.auto = k; S.opz.modo = 'auto'; scrivi('auto', k); } else S.opz.modo = k; scrivi('opz', S.opz); mezzo.carica(usato(), tinta()); garage(); } }, cv, t); b.ariaPressed = att === k; return b; }));
  const dai = (c) => { S.colore[att] = c; scrivi('colore', S.colore); mezzo.carica(att, c); };
  const libero = el('input', { type: 'color', value: tinta(), ariaLabel: 'Colore libero', oninput: (e) => dai(e.target.value), onchange: garage });
  finestra('Garage', el('div', { className: 'colori' }, ...COLORI.map((c) => { const b = el('button', { type: 'button', ariaLabel: 'Colore ' + c, onclick: () => { dai(c); garage(); } }); b.style.background = c; b.ariaPressed = tinta() === c; return b; }), libero), g); anteprime(celle);
};
$('#b-altro').onclick = () => {
  const k = el('input', { type: 'text', id: 'k', value: S.chiave, placeholder: 'Incolla qui la chiave', autocomplete: 'off' }), f = el('input', { type: 'file', id: 'f', accept: '.pmtiles' });
  k.onchange = () => { S.chiave = k.value.trim(); scrivi('chiave', S.chiave); cambiaStile(); avviso(S.chiave ? 'Traffico attivato' : 'Traffico disattivato'); };
  f.onchange = async () => { const x = f.files[0]; if (!x) return; try { const p = new pmtiles.PMTiles(new pmtiles.FileSource(x)), h = await p.getHeader(); archivio.add(p); offline = p.source.getKey(); await cambiaStile(); mappa.fitBounds([[h.minLon, h.minLat], [h.maxLon, h.maxLat]]); avviso('Mappa offline caricata'); D.close(); } catch { avviso('Questo file non è una mappa valida.'); } };
  finestra('Impostazioni', el('h3', { textContent: 'Traffico in tempo reale' }), el('label', { htmlFor: 'k', className: 'nota', innerHTML: 'Chiave personale gratuita di <a href="https://developer.tomtom.com" target="_blank" rel="noopener">developer.tomtom.com</a>. Attiva traffico, tempi reali e foto satellitari nitide. Resta solo in questo browser.' }), k, el('h3', { textContent: 'Mappa offline' }), el('label', { htmlFor: 'f', className: 'nota', textContent: 'Scegli un file .pmtiles salvato sul dispositivo: la mappa funzionerà senza internet. Per calcolare i percorsi serve comunque la rete.' }), f);
};
if ('serviceWorker' in navigator && location.protocol === 'https:') navigator.serviceWorker.register('sw.js');
navigator.permissions?.query({ name: 'geolocation' }).then((p) => { if (p.state === 'granted') gps(); }).catch(() => {});
window.NAV = { S, posizione, vaiA, parti, fine, calcolati: (rs) => { percorsi = rs; fonte = 'online'; scelto = 0; disegna(); inquadra(); foglio(); }, cambiaStile };
