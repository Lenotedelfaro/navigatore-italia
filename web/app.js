import { calcola, Guida, frase, nomeVia, metri, tempo, cerca, riquadriTT, chiediTT, cercaTomTom, unisciLuoghi, intreccia, esatta, somiglia, puntoA, dist, sole, unisci, chiaveVoce, vicini, UTILI, voceMetri, proj, dir, ang, daQui, tornaIndietro, riquadro, tempiSosta } from './nucleo.js';
import * as conto from './conto.js';
import * as gente from './amici.js';
import * as diario from './diario.js';
import { decode } from './nucleo.js';
import * as strada from './strada.js';
import { Vietate, divieti, Anticipo, passaDa } from './nucleo.js';
import * as regioni from './offline.js';
import * as sensori from './sensori.js';
import * as attivita from './attivita.js';
import * as punti from './punti.js';
import { CATEGORIE, ALTRE, GRUPPI, ORDINE, ACCESE, RAGGI, MASSIMO, FERMI, raduna, sfoltisci, icona } from './punti.js';
import * as pacchetti from './voci.js';
import * as iscritti from './iscritti.js';
import * as comandi from './comandi.js';
import * as assistente from './assistente.js';
import * as storico from './storico.js';
import * as auto from './auto.js';
import * as novita from './novita.js';
import { unisci as unisciCopia, mancanti } from './copia.js';
import * as itinerari from './itinerari.js';
import * as coda from './coda.js';
import { Confine, fraLeCase, misura, riquadro as riquadro3 } from './citta.js';
import * as tornanti from './curve.js';
import { Mezzo, THREE, GLTFLoader, ambiente, svuota } from './mezzo.js';
const $ = (s) => document.querySelector(s), el = (t, p = {}, ...c) => { const e = Object.assign(document.createElement(t), p); e.append(...c); return e; };
const QUI = /^(https?|file):/.test(location.href) ? location.href : 'https://www.lenotedelfaro.it/app/nav/partiora.html'; // un'anteprima non ha un indirizzo proprio
const leggi = (k, d) => { try { return JSON.parse(localStorage['nav.' + k]) ?? d; } catch { return d; } }, scrivi = (k, v) => { try { localStorage['nav.' + k] = JSON.stringify(v); } catch { /* memoria non disponibile */ } };
const SFONDI = { giorno: ['Cartello', 'Colori chiari e cartelli stradali'], realistico: ['Realistica', 'Facciate con finestre e asfalto'], satellite: ['Satellite', 'Foto dall’alto con palazzi 3D'], rilievo: ['Rilievo', 'Monti e valli in evidenza'], plastico: ['Plastico', 'Città bianca'], essenziale: ['Essenziale', 'Solo strade e nomi, poca batteria'], contrasto: ['Alto contrasto', 'Si legge bene sotto il sole'] };
const VISTE = { dietro: ['Da dietro', 'L’auto davanti a te, in 3D'], strada: ['Da strada', 'Bassa, fra i palazzi'], alto: ['Dall’alto', 'L’auto vista da sopra'], nord: ['Mappa ferma', 'Dall’alto, con il nord in su'], ampia: ['Panoramica', 'Più lontana, vedi le prossime svolte'], cofano: ['Dal parabrezza', 'Senza auto, come al volante'] };
const S = { stile: leggi('stile', 'giorno'), palazzi: leggi('palazzi', 'auto'), curve: leggi('curve', 'normale'), copia: leggi('copia', null), conta: leggi('conta', 'equilibrio'), condividi: leggi('condividiSempre', true), traffico: leggi('traffico', true), chiaveSito: leggi('trafficoSito', ''), partenza: null, extra: 0, volte: 1, carburante: leggi('carburante', 0), avvisi: leggi('avvisi', { amicizie: true, viaggi: true }), batteria: leggi('batteria', 'auto'), schermo: leggi('schermo', 'guida'), musica: leggi('musica', 'auto'), forza: leggi('forzaVoce', 100), velox: leggi('velox', true), suonoVelox: leggi('suonoVelox', true), notte: leggi('notte', { modo: 'tramonto', da: '20:00', a: '07:00' }), vista: leggi('vista', 'dietro'), mostra: { ...Object.fromEntries(Object.keys(ALTRE).map((k) => [k, false])), ...leggi('altri', {}) }, nomi: leggi('nomi', {}), conto: leggi('conto', ''), profilo: leggi('profilo', { nome: '', foto: '' }), vocePiu: leggi('vocePiu', { nome: '', ritmo: 1, tono: 1 }), auto: leggi('auto', 'citycar'), colore: leggi('colore', { citycar: '#8fb7bd', moto: '#c92f1f', piedi: '#e2542c' }), opz: leggi('opz', { modo: 'auto', caselli: false, autostrade: false, traghetti: false, panoramiche: false, sterrate: 0 }), sensori: leggi('sensori', true), moto: leggi('moto', false), chiuse: leggi('chiuse', []), chiave: leggi('chiave', ''), voce: leggi('voce', true), qui: null, rotta: -1, vel: 0, segui: true };
const AUTO = { citycar: 'Citycar ibrida', crossover: 'Crossover', utilitaria: 'Utilitaria', suv: 'SUV 7 posti', piccola4x4: 'Piccola 4x4', compatta: 'Compatta' };
const COLORI = ['#c92f1f', '#f1f2f0', '#2458a8', '#8fb7bd', '#8a9a3c', '#e5ad2e', '#59656c', '#b39a78', '#15181b'];
if (!SFONDI[S.stile]) { if (S.stile === 'notte') S.notte.modo = 'sempre'; S.stile = 'giorno'; }
const FRECCE = { dx: 'M14 48V28a8 8 0 0 1 8-8h20M32 9l11 11-11 11', sx: 'M38 48V28a8 8 0 0 0-8-8H10M20 9L9 20l11 11', legg_dx: 'M18 48V32L38 12M24 11h15v15', legg_sx: 'M34 48V32L14 12M28 11H13v15', str_dx: 'M16 48V14l22 22M38 20v17H22', str_sx: 'M36 48V14L14 36M14 20v17h16', tieni_dx: 'M20 48V34c0-8 14-8 14-24M24 18L34 7l10 11M20 30V20', tieni_sx: 'M32 48V34c0-8-14-8-14-24M8 18L18 7l10 11M32 30V20', inversione: 'M36 48V20a10 10 0 0 0-20 0v20M7 31l9 10 9-10', rotatoria: 'M26 48V38M26 38a11 11 0 1 1 10-7M30 22h13V9', arrivo: 'M16 48V8M16 9h22l-6 8 6 8H16', immissione: 'M30 48V8M20 18L30 7l10 11M12 44c0-12 18-10 18-22', dritto: 'M26 48V8M14 20L26 7l12 13' };
Object.assign(FRECCE, { uscita_dx: FRECCE.legg_dx, uscita_sx: FRECCE.legg_sx, traghetto: FRECCE.dritto, parti: FRECCE.dritto });

const avviso = (t) => { const a = $('#avviso'); a.textContent = t; a.hidden = false; clearTimeout(avviso.t); avviso.t = setTimeout(() => { a.hidden = true; }, 4500); };
// voce: si usano quelle del dispositivo; senza una scelta si prende la più naturale
const italiane = () => (window.speechSynthesis?.getVoices() ?? []).filter((v) => /^it\b/i.test(v.lang.replace('_', '-'))).sort((a, b) => pregio(b) - pregio(a)), pregio = (v) => (/natural|neural|premium|enhanced|migliorata/i.test(v.name) ? 4 : 0) + (/google|siri/i.test(v.name) ? 2 : 0) + (v.localService ? 0 : 1);
window.speechSynthesis?.getVoices();
/** Che cosa fa la musica delle altre app: solo Safari lascia scegliere, e su iPhone una pagina non può abbassarla. Con “In pausa” il canale si prende solo mentre la guida parla. */
function canale(parlando = false) { const s = navigator.audioSession; if (s) try { s.type = S.musica === 'uguale' ? 'ambient' : S.musica === 'pausa' && parlando ? 'playback' : 'auto'; } catch { /* decide il sistema */ } }
// Safari: la prima frase vale solo se nasce da un tocco, e dopo una telefonata o un cambio di app la voce può restare inceppata senza dare errori.
const SAFARI = !!navigator.audioSession || /iP(hone|ad|od)/.test(navigator.userAgent), lettore = { libero: !SAFARI, coda: [], ora: null, muta: null, detto: 0 };
function sbloccaVoce() {
  if (!window.speechSynthesis) return; if (!lettore.libero) { lettore.libero = true; speechSynthesis.speak(new SpeechSynthesisUtterance('')); }
  const m = lettore.muta; if (m) { lettore.muta = null; speechSynthesis.cancel(); if (performance.now() - m.quando < 20000 && S.voce) leggiVoce(m.t); }
}
if (SAFARI) for (const e of ['touchend', 'click', 'keydown']) addEventListener(e, sbloccaVoce, { capture: true, passive: true });
const frase1 = (t) => { const u = new SpeechSynthesisUtterance(t), l = italiane(); u.lang = 'it-IT'; u.voice = l.find((v) => v.name === S.vocePiu.nome) ?? l[0] ?? null; u.volume = Math.max(.05, Math.min(1, S.forza / 100)); u.rate = S.vocePiu.ritmo; u.pitch = S.vocePiu.tono; return u; };
/** Una frase con la voce del dispositivo. In Safari se ne dà una alla volta e si controlla che parta davvero: se resta muta si riprova, poi lo si dice. */
function leggiVoce(t) { if (!window.speechSynthesis) return; if (!SAFARI) { lettore.u = frase1(t); speechSynthesis.speak(lettore.u); return; }
  if (!lettore.libero) { lettore.muta = { t, quando: performance.now() }; avviso('Tocca lo schermo per sentire la voce della guida.'); return; } lettore.coda.push(t); if (lettore.coda.length > 3) lettore.coda.shift(); if (!lettore.ora) prossima(); }
function prossima(t = lettore.coda.shift(), giro = 0) {
  clearTimeout(lettore.t); if (t == null) { lettore.ora = null; canale(); return; } const u = lettore.ora = frase1(t), mia = () => lettore.ora === u, dopo = () => { if (mia()) { lettore.ora = null; prossima(); } };
  u.onstart = () => { if (!mia()) return; lettore.muta = null; clearTimeout(lettore.t); lettore.t = setTimeout(() => { if (mia()) { speechSynthesis.cancel(); dopo(); } }, 5000 + t.length * 130); }; u.onend = dopo;
  u.onerror = (e) => { if (mia() && !/interrupted|canceled/.test(e?.error ?? '')) dopo(); };
  lettore.t = setTimeout(() => { if (!mia()) return; speechSynthesis.cancel(); if (!giro) { lettore.t = setTimeout(() => { if (mia()) prossima(t, 1); }, 80); return; }
    lettore.ora = null; lettore.coda.length = 0; lettore.muta = { t, quando: performance.now() }; canale(); if (performance.now() - lettore.detto > 60000 || !lettore.detto) { lettore.detto = performance.now(); avviso('La voce non parte: tocca lo schermo e controlla la levetta del silenzioso.'); } }, 3000);
  if (speechSynthesis.paused) speechSynthesis.resume(); canale(true); speechSynthesis.speak(u);
}
function pronuncia(t) { if (S.vocePiu.pacchetto) { canale(true); if (pacchetti.di(t, () => leggiVoce(t), canale)) return; } leggiVoce(t); }
function parla(t) { if (S.voce) pronuncia(t); }

// --- mappa ---
const archivio = new pmtiles.Protocol(); maplibregl.addProtocol('pmtiles', archivio.tile);
maplibregl.addProtocol('sito', ({ url }, c) => riquadro(url.slice(7), c.signal)); maplibregl.setMaxParallelImageRequests(40); // quelli che aspettano il turno del sito non devono fermare gli altri
let offline = null; // file PMTiles scelto dalla persona
const base = window.BASE ?? new URL('assets/', QUI).href;
const chiaveT = () => S.traffico ? S.chiaveSito || S.chiave : '';
function notteOra(d = new Date()) {
  const n = S.notte; if (n.modo === 'sempre' || n.modo === 'mai') return n.modo === 'sempre';
  if (n.modo === 'orario') { const m = (t) => { const [h, k] = t.split(':').map(Number); return h * 60 + k; }, x = d.getHours() * 60 + d.getMinutes(), da = m(n.da), a = m(n.a); return da <= a ? x >= da && x < a : x >= da || x < a; }
  const [alba, tramonto] = sole(S.qui ?? [12.5, 42.3], d); return d < alba || d >= tramonto;
}
// la notte scurisce lo stile scelto, senza sostituirlo
const conNotte = (s) => !notteOra() ? s : s === 'giorno' ? 'notte' : s + '-notte';
// in viaggio, fuori città, satellite e rilievo lasciano il posto alla mappa semplice, e i palazzi 3D si spengono: il telefono fa molta meno fatica
let leggera = false; const stileOra = () => conNotte(leggera && ['satellite', 'rilievo'].includes(S.stile) ? 'giorno' : S.stile);
const famiglia = (n) => ({ realistico: 'giorno', rilievo: 'giorno', essenziale: 'giorno', contrasto: 'giorno', 'realistico-notte': 'notte', 'satellite-notte': 'satellite', 'rilievo-notte': 'satellite', 'essenziale-notte': 'nero', 'contrasto-notte': 'nero' })[n] ?? n;
let mostrato = '';
async function stile() {
  const n = stileOra(), j = await (await fetch(`assets/stili/${n}.json`)).json();
  j.glyphs = base + 'glyphs/{fontstack}/{range}.pbf'; j.sprite = base + j.sprite.replace('asset://', '');
  for (const l of j.layers) if (l.id.startsWith('utile-')) l.layout.visibility = S.mostra[l.id.slice(6)] !== false ? 'visible' : 'none';
  // questi li disegna punti.js, con prezzi, orari e senza sovrapposizioni: quelli della mappa sarebbero doppioni
  j.layers = j.layers.filter((l) => !['utile-benzinai', 'utile-farmacie', 'utile-parcheggi', 'utile-bar', 'utile-stazioni'].includes(l.id)); for (const l of j.layers) if (l.id === 'luoghi-utili') l.filter = ['==', ['get', 'class'], '-'];
  if (leggera) for (const l of j.layers) if (l.id === 'palazzi' || l.id === 'tetti') l.layout = { ...l.layout, visibility: 'none' };
  if (offline) j.sources.mappa = { type: 'vector', url: 'pmtiles://' + offline };
  else if (regioni.attiva()) j.sources.mappa = regioni.sorgente(j.sources.mappa);
  else if (window.PROVA) j.sources.mappa = window.PROVA;
  if (n.startsWith('satellite') && (S.chiave || S.chiaveSito)) j.sources.satellite = { type: 'raster', tileSize: 256, maxzoom: 19, tiles: [riquadriTT('/map/1/tile/sat/main/{z}/{x}/{y}.jpg', S.chiaveSito || S.chiave)], attribution: '© TomTom' };
  document.documentElement.dataset.stile = famiglia(conNotte(S.stile)); mostrato = n; cielo = n.startsWith('satellite') ? '#141b14' : j.layers.find((l) => l.type === 'background')?.paint['background-color'] ?? cielo; scrivi('cielo', cielo); colora(); return j;
}
// La fascia con orologio, segnale e batteria prende il colore della mappa: iPhone la copia dallo sfondo della pagina e sceglie da solo il testo chiaro o scuro.
let cielo = '#dfe9ea';
function colora() {
  const h = document.documentElement, mix = (a, b, k) => '#' + [1, 3, 5].map((i) => Math.round(parseInt(a.slice(i, i + 2), 16) * (1 - k) + parseInt(b.slice(i, i + 2), 16) * k).toString(16).padStart(2, '0')).join(''), c = $('#finestra').open ? mix(cielo, '#0c1e3c', .5) : cielo; // con una finestra aperta la mappa è velata: la fascia anche
  h.style.setProperty('--cielo', cielo); h.style.setProperty('--fascia', c === cielo ? cielo : 'transparent'); h.style.backgroundColor = document.body.style.backgroundColor = $('meta[name=theme-color]').content = c;
}
new MutationObserver(colora).observe($('#finestra'), { attributes: true, attributeFilter: ['open'] });
const mappa = window.mappa = new maplibregl.Map({ container: 'mappa', style: await stile(), center: [12.5, 42.3], zoom: 5.2, maxPitch: 82, attributionControl: { compact: true }, maxTileCacheSize: 30, canvasContextAttributes: { antialias: true } }); // trenta riquadri già visti bastano per tornare indietro: di più occupano solo memoria
// quando il telefono toglie la grafica alla pagina la mappa resta un momento senza stile: chi cerca qualcosa non lo trova, e la guida va avanti lo stesso
for (const [k, senza] of [['getSource'], ['getLayer'], ['queryRenderedFeatures', []], ['querySourceFeatures', []]]) { const f = mappa[k].bind(mappa); mappa[k] = (...a) => mappa.style ? f(...a) : senza; }
// la mappa è arrivata quando si riceve il primo riquadro vero
let riquadri = false; mappa.on('data', (e) => { if (e.sourceId === 'mappa' && e.tile?.state === 'loaded') { riquadri = true; window.mappaArrivata?.(); } });
let guasti = 0; mappa.on('error', (e) => { if (!riquadri && e.sourceId === 'mappa' && !guasti++) setTimeout(() => riquadri || window.mappaAssente?.(), 1500); });
setTimeout(() => riquadri || window.mappaAssente?.(), 15000);
const mezzo = window.mezzo = new Mezzo();
const usato = () => S.opz.modo === 'auto' ? S.auto : S.opz.modo, tinta = () => S.colore[usato()] ?? '#c92f1f';
let percorsi = [], scelto = 0, lista = [], tutte = null, cercaAltre = false, mancano = false, giroVie = 0, strategia = null; // [lista]: gli itinerari proposti, nello stesso ordine di [percorsi]; [tutte]: le strade fra cui si scelgono; [mancano]: è arrivata solo la prima, le altre no
let meta = null, fonte = '', guida = null, demo = null;
const linea = (r, colore) => ({ type: 'Feature', properties: colore ? { colore } : {}, geometry: { type: 'LineString', coordinates: r?.pts ?? [] } });
const PERCORSA = '#8b97a4';
const sorgente = (id, s) => { if (!mappa.getSource(id)) mappa.addSource(id, s); }; // quando la mappa cambia aspetto in viaggio percorso, punti e traffico restano dove sono
function arreda() {
  if (mappa.getLayer('perc')) return;
  const c = mappa.getStyle().metadata.colori, largo = (k) => ['interpolate', ['exponential', 1.5], ['zoom'], 6, 3.5 * k, 13, 6 * k, 16, 15 * k, 18, 30 * k, 20, 62 * k, 22, 110 * k];
  $('#mappa').style.background = c.orizzonte;
  mappa.setSky({ 'sky-color': c.cielo, 'horizon-color': c.orizzonte, 'fog-color': c.orizzonte, 'sky-horizon-blend': .6, 'horizon-fog-blend': .6, 'fog-ground-blend': .75 });
  sorgente('percorso', { type: 'geojson', data: linea() }); sorgente('alternative', { type: 'geojson', data: { type: 'FeatureCollection', features: [] } }); sorgente('meta', { type: 'geojson', data: { type: 'FeatureCollection', features: [] } });
  if (chiaveT()) { sorgente('traffico', { type: 'raster', tileSize: 256, tiles: [riquadriTT('/traffic/map/4/tile/flow/relative0/{z}/{x}/{y}.png', chiaveT())], attribution: '© TomTom' }); if (!mappa.getLayer('traffico')) mappa.addLayer({ id: 'traffico', type: 'raster', source: 'traffico', paint: { 'raster-opacity': ['interpolate', ['linear'], ['zoom'], 15.5, c.scuro ? .7 : .85, 17.3, .35, 18.6, 0] } }, 'ancora-percorso'); }
  const riga = (id, src, col, k, p = {}) => mappa.addLayer({ id, type: 'line', source: src, layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': col, 'line-width': largo(k), ...p } }, 'ancora-percorso');
  sorgente('amici', { type: 'geojson', data: { type: 'FeatureCollection', features: [] } });
  riga('amici-bordo', 'amici', '#ffffff', 1.1); riga('amici', 'amici', '#c2189b', .75);
  const suo = (senza) => ['to-color', ['coalesce', ['get', 'colore'], senza]]; // mentre si sceglie ogni strada ha il colore del suo riquadro, in guida quello del tema
  riga('alt-bordo', 'alternative', ['case', ['has', 'colore'], c.bordo, c.bordoAlternativa], 1.05); riga('alt', 'alternative', suo(c.alternativa), .7);
  riga('perc-bordo', 'percorso', c.bordo, 1.4); if (S.opz.modo === 'piedi') riga('perc', 'percorso', suo(c.percorso), .8, { 'line-dasharray': [.01, 1.6] }); else riga('perc', 'percorso', suo(c.percorso), 1);
  for (const s of ['fatta', 'fatta-ora']) { sorgente(s, { type: 'geojson', data: vuoto() }); riga(s + '-bordo', s, c.bordo, 1.4); riga(s, s, PERCORSA, 1.02); } // la strada già fatta copre il percorso con un altro colore
  mappa.addLayer({ id: 'perc-velo', type: 'line', source: 'percorso', minzoom: 14.6, layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': suo(c.percorso), 'line-width': largo(.8), 'line-opacity': .3 } }, 'luoghi-utili'); // il percorso si intravede dietro i palazzi
  sorgente('curve', { type: 'geojson', data: vuoto() }); mappa.addLayer({ id: 'curve', type: 'line', source: 'curve', minzoom: 11, layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': '#ffc21a', 'line-width': largo(.62) } }, 'luoghi-utili'); // curve strette e discese ripide
  for (const s of ['fatta', 'fatta-ora']) mappa.addLayer({ id: s + '-velo', type: 'line', source: s, minzoom: 14.6, layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': PERCORSA, 'line-width': largo(.8), 'line-opacity': .7 } }, 'luoghi-utili');
  arredaStrada();
  mappa.addLayer({ id: 'meta', type: 'symbol', source: 'meta', layout: { 'icon-image': ['get', 'icona'], 'icon-anchor': 'bottom', 'icon-allow-overlap': true } });
  mappa.addLayer({ id: 'amici-punti', type: 'circle', source: 'amici', filter: ['==', ['geometry-type'], 'Point'], paint: { 'circle-radius': 11, 'circle-color': '#c2189b', 'circle-stroke-color': '#fff', 'circle-stroke-width': 3 } });
  mappa.addLayer({ id: 'amici-nomi', type: 'symbol', source: 'amici', filter: ['==', ['geometry-type'], 'Point'], layout: { 'text-field': ['get', 'nome'], 'text-font': ['Overpass Bold'], 'text-size': 14, 'text-offset': [0, 1.5], 'text-anchor': 'top', 'text-allow-overlap': true }, paint: { 'text-color': '#8d0f70', 'text-halo-color': '#fff', 'text-halo-width': 2 } });
  for (const [i, s] of Object.entries(mappa.getStyle().sources).filter(([, s]) => s.type === 'vector').map(([k]) => k).entries()) mappa.addLayer({ id: 'via-qui' + (i || ''), type: 'line', source: s, 'source-layer': 'transportation_name', minzoom: 12, paint: { 'line-opacity': 0, 'line-width': 1 } }); // non si vede: serve per leggere il nome della via
  if (mappa.getLayer('mezzo')) mappa.moveLayer('mezzo'); else mappa.addLayer(mezzo); disegna(); disegnaAmici(); F.nuovoStile = F.nuova = true; percorsa();
}
// --- punti di interesse: quindici categorie, una scheda, un menu (dati e regole di disegno in punti.js) ---
const vuoto = () => ({ type: 'FeatureCollection', features: [] }), punto = (p, properties = {}) => ({ type: 'Feature', properties, geometry: { type: 'Point', coordinates: p } });
const PUNTI = { km: 5, strada: true, ...leggi('punti', {}) }; if (PUNTI.v !== 3) { PUNTI.v = 3; PUNTI.on = {}; } // dalla 2.4.2 in partenza sono accese le otto di ACCESE, anche per chi aveva le scelte di prima
PUNTI.on = Object.fromEntries(Object.keys(CATEGORIE).map((k) => [k, PUNTI.on[k] ?? ACCESE.includes(k)]));
const attive = () => Object.keys(CATEGORIE).filter((k) => PUNTI.on[k]), accese = () => attive().length + Object.keys(ALTRE).filter((k) => S.mostra[k]).length, salvaPunti = () => { scrivi('punti', PUNTI); contaPunti(); firmaPunti = ''; intorno(); attorno(); };
let gruppi = [], firmaPunti = '', puntoScelto = null;
function arredaStrada() {
  for (const s of ['punti', 'punto-scelto', 'velox', 'mobili']) sorgente(s, { type: 'geojson', data: vuoto() });
  const n = stileOra(), scuro = n.endsWith('notte') || n.startsWith('satellite'), testo = { 'text-color': scuro ? '#fff' : '#23303a', 'text-halo-color': scuro ? '#101418' : '#fff', 'text-halo-width': 1.6 }, grande = ['interpolate', ['linear'], ['zoom'], 11, .85, 17, 1.12], accesa = ['==', ['get', 'accesa'], true], piu = ['>', ['get', 'n'], 1], vis = (k) => S.mostra[k] !== false ? 'visible' : 'none', sotto = (y) => ['case', ['==', ['get', 'testo'], ''], ['literal', [0, y]], ['literal', [0, y + 1.45]]];
  // le farmacie aperte di sera e nei festivi si accendono di verde
  mappa.addLayer({ id: 'alone-largo', type: 'circle', source: 'punti', filter: accesa, paint: { 'circle-color': '#1dff7a', 'circle-radius': ['interpolate', ['linear'], ['zoom'], 10, 12, 16, 44], 'circle-blur': 1, 'circle-opacity': scuro ? .75 : .6 } });
  mappa.addLayer({ id: 'alone', type: 'circle', source: 'punti', filter: accesa, paint: { 'circle-color': '#5cffa2', 'circle-radius': ['interpolate', ['linear'], ['zoom'], 10, 7, 16, 24], 'circle-blur': .6, 'circle-opacity': .85 } });
  mappa.addLayer({ id: 'punti-nomi', type: 'symbol', source: 'punti', minzoom: 15.5, layout: { 'text-field': ['get', 'nome'], 'text-font': ['Overpass Medium'], 'text-size': 12, 'text-offset': sotto(1.4), 'text-anchor': 'top', 'text-max-width': 9, 'text-padding': 1 }, paint: testo });
  mappa.addLayer({ id: 'punto-scelto', type: 'symbol', source: 'punto-scelto', layout: { 'icon-image': 'scelto', 'icon-size': grande, 'icon-allow-overlap': true, 'icon-ignore-placement': true } });
  mappa.addLayer({ id: 'punti', type: 'symbol', source: 'punti', layout: { 'icon-image': ['get', 'icona'], 'icon-size': grande, 'icon-padding': 1, 'icon-allow-overlap': ['step', ['zoom'], false, 14, true], 'symbol-sort-key': ['get', 'ordine'], 'text-field': ['get', 'testo'], 'text-font': ['Overpass Bold'], 'text-size': ['interpolate', ['linear'], ['zoom'], 12, 13, 17, 15.5], 'text-offset': [0, 1.1], 'text-anchor': 'top', 'text-optional': true, 'text-padding': 0 }, paint: { 'icon-opacity': ['case', ['==', ['get', 'spenta'], true], .6, 1], 'text-color': ['case', accesa, scuro ? '#8dffbc' : '#006b34', scuro ? '#ffd23f' : '#a83a00'], 'text-halo-color': scuro ? '#101418' : '#fff', 'text-halo-width': 2.2 } });
  // quanti ce ne sono, quando il simbolo ne raccoglie più d'uno
  mappa.addLayer({ id: 'punti-cifra', type: 'symbol', source: 'punti', filter: piu, layout: { 'icon-image': 'cerchio', 'icon-offset': [13, -13], 'icon-allow-overlap': true, 'icon-ignore-placement': true, 'text-field': ['get', 'cifra'], 'text-font': ['Overpass Bold'], 'text-size': 11.5, 'text-offset': [13 / 11.5, -13 / 11.5 + .12], 'text-allow-overlap': true, 'text-ignore-placement': true }, paint: { 'text-color': '#fff' } });
  // tabacchi e negozi dell'archivio Overture: nei paesi la mappa ne conosce pochi. I nomi si vedono solo da vicino, così guidando restano i simboli
  sorgente('attivita', { type: 'geojson', data: vuoto() });
  for (const [k, i] of [['negozi', 'negozio'], ['tabacchi', 'tabacchi']]) mappa.addLayer({ id: `utile-${k}-archivio`, type: 'symbol', source: 'attivita', minzoom: k === 'negozi' ? 15 : 14.5, filter: ['==', ['get', 'tipo'], k], layout: { visibility: vis(k), 'icon-image': i, 'icon-size': ['interpolate', ['linear'], ['zoom'], 13, .66, 17, .96], 'icon-padding': 1, 'symbol-sort-key': ['get', 'ordine'], 'text-field': ['step', ['zoom'], '', 17.6, ['get', 'name']], 'text-font': ['Overpass Bold'], 'text-size': 12, 'text-offset': [0, 1.4], 'text-anchor': 'top', 'text-optional': true, 'text-max-width': 8 }, paint: testo }, 'utile-negozi');
  sorgente('iscritti', { type: 'geojson', data: vuoto() });
  mappa.addLayer({ id: 'utile-iscritti', type: 'circle', source: 'iscritti', minzoom: 9.5, layout: { visibility: vis('iscritti') }, paint: { 'circle-radius': ['interpolate', ['linear'], ['zoom'], 10, 5, 16, 10], 'circle-color': '#0a7d74', 'circle-stroke-color': '#fff', 'circle-stroke-width': 2.5 } });
  mappa.addLayer({ id: 'utile-iscritti-nomi', type: 'symbol', source: 'iscritti', minzoom: 13, layout: { visibility: vis('iscritti'), 'text-field': ['get', 'name'], 'text-font': ['Overpass Bold'], 'text-size': 13, 'text-offset': [0, 1.1], 'text-anchor': 'top', 'text-optional': true, 'text-max-width': 9 }, paint: testo });
  segnaIscritti();
  mappa.addLayer({ id: 'mobili', type: 'symbol', source: 'mobili', minzoom: 10, layout: { 'icon-image': 'velox-mobile', 'icon-allow-overlap': true } });
  mappa.addLayer({ id: 'velox', type: 'symbol', source: 'velox', minzoom: 11, layout: { 'icon-image': 'autovelox', 'icon-allow-overlap': true } });
  firmaPunti = visteAtt = ''; intorno(); disegnaControlli(); alleggerisci(); nomiSimboli();
}
/** I nomi di negozi e fermate si leggono guardando la mappa da vicino; durante la guida restano solo i simboli. */
function nomiSimboli() { for (const k of ['negozi', 'tabacchi', 'fermate']) for (const [i, n] of [['utile-' + k, ['coalesce', ['get', 'name:it'], ['get', 'name']]], [`utile-${k}-archivio`, ['get', 'name']]]) if (mappa.getLayer(i)) mappa.setLayoutProperty(i, 'text-field', guida ? '' : ['step', ['zoom'], '', 17, n]); altriSimboli(); }
/** Le altre categorie non sanno stare lungo il percorso: in viaggio si vedono solo se si è chiesto di vedere tutto attorno. */
function altriSimboli() { for (const k of SIMBOLI) for (const i of ['utile-' + k, `utile-${k}-archivio`]) if (mappa.getLayer(i)) mappa.setLayoutProperty(i, 'visibility', S.mostra[k] !== false && !(guida && PUNTI.strada) ? 'visible' : 'none'); }
const segnaIscritti = () => mappa.getSource('iscritti')?.setData({ type: 'FeatureCollection', features: iscritti.tutti().map((x) => punto(x.p, { name: x.nome, id: x.iscritto })) });
/** I luoghi degli iscritti attorno a quello che si guarda: servono anche alla ricerca, pure quando sulla mappa sono spenti. */
function portaIscritti() { if (mappa.getZoom() < 8 || !(location.protocol === 'https:' || window.SITO)) return; const b = mappa.getBounds(), n = (x) => [Math.min(b.getEast(), b.getWest() + 3), x], l = [mappa.getCenter().toArray()]; for (let la = b.getSouth(); la < Math.min(b.getNorth(), b.getSouth() + 3) + 1; la++) for (let lo = b.getWest(); lo < n(0)[0] + 1; lo++) l.push([Math.min(lo, b.getEast()), Math.min(la, b.getNorth())]); iscritti.porta(l).then((si) => { if (si) segnaIscritti(); }); }
mappa.on('moveend', portaIscritti); setInterval(() => { if (!document.hidden) portaIscritti(); }, 120000);
/** Quanti metri sta sul lato più lungo dello schermo, per [k]. */
const larga = (k = 1) => Math.max(innerWidth, innerHeight) * 40075016.7 / 512 / 2 ** mappa.getZoom() * Math.cos(mappa.getCenter().lat * Math.PI / 180) * k;
/** Le distanze si contano dall'auto; se sullo schermo non c'è, da quello che si guarda. */
const daDove = () => S.qui && mappa.getBounds().contains(S.qui) ? S.qui : mappa.getCenter().toArray();
const lettere = (t) => t.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').split(/[^a-z0-9]+/).filter((x) => x.length > 3 && !/^(caffe|ristorante|pizzeria|trattoria|tabacchi|negozio|market)$/.test(x));
/** I punti di quelle categorie attorno a un posto, da tutte le fonti. */
function fonti(c, raggio, quali) {
  const D = strada.dati, si = new Set(quali), o = punti.presi(c, raggio, quali), da = (k, l, n = 500) => { if (si.has(k)) for (const x of strada.vicini(l, c, raggio, n)) o.push(scritto(k, x)); };
  da('farmacie', D.farmacie); da('benzinai', D.benzinai); da('autovelox', D.velox); da('aree', D.aree);
  const piu = ['bar', 'ristoranti'].filter((k) => si.has(k)); if (piu.length && raggio < 6000) { // nei paesi l'archivio delle attività ne conosce molti di più: si aggiungono quelli che mancano
    const gia = o.filter((x) => piu.includes(x.k)).map((x) => [x.p, lettere(x.nome)]); for (const x of attivita.sullaMappa(c, Math.min(raggio, 2500), piu)) { const n = lettere(x.nome); if (!gia.some(([p, m]) => { const d = dist(p, x.p); return d < 8 || d < 60 && m.some((w) => n.includes(w)); })) o.push({ k: x.tipo, p: x.p, nome: x.nome, archivio: true }); } }
  const senza = quali.filter((k) => k === 'farmacie' ? !D.farmacie.length : k === 'benzinai' ? !D.benzinai.length : !DI_CASA.includes(k) && !punti.pronto(c) && (navigator.onLine === false || !punti.data())); if (senza.length) o.push(...dallaMappa(c, raggio, new Set(senza)));
  return o;
}
const scritto = (k, x) => k === 'autovelox' ? { k, p: x.p, nome: 'Autovelox', limite: x.limite, solo: true } : k === 'aree' ? { k, p: x.p, nome: /^area/i.test(x.nome) ? x.nome : 'Area di servizio ' + x.nome } : { k, p: x.p, nome: x.nome, x };
/** Senza i dati salvati e senza rete restano i luoghi scritti nella mappa. */
const CLASSI = { hospital: 'ospedali', pharmacy: 'farmacie', fuel: 'benzinai', parking: 'parcheggi', restaurant: 'ristoranti', bar: 'bar', cafe: 'bar', beer: 'bar', bank: 'bancomat', atm: 'bancomat', post: 'poste', place_of_worship: 'chiese', station: 'stazioni', halt: 'stazioni', supermarket: 'supermercati', charging_station: 'ricarica' };
function dallaMappa(c, raggio, si) { const o = new Map(); try { for (const f of mappa.querySourceFeatures('mappa', { sourceLayer: 'poi' })) { const q = f.properties, k = CLASSI[q.subclass] ?? CLASSI[q.class], p = f.geometry.coordinates; if (si.has(k) && dist(p, c) < raggio) o.set(p.join(), { k, p, nome: q['name:it'] ?? q.name ?? CATEGORIE[k][1], x: { prezzi: [0, 0, 0, 0], orari: '', p } }); } } catch { /* mappa in caricamento */ } return [...o.values()]; }
/** Quello che di un punto si legge sulla mappa: il prezzo, oppure fino a quando è aperta la farmacia. */
function vesti(x, d, sera, z) {
  if (x.k === 'benzinai') { const v = x.x.prezzi[S.carburante]; x.testo = v ? strada.euro(v) : ''; x.sotto = z >= 16.5 ? [x.nome, ...[0, 1, 2, 3].filter((k) => k !== +S.carburante).map((k) => strada.scritta(x.x, k)).filter(Boolean)].join('\n') : x.nome; }
  else if (x.k === 'farmacie') { x.accesa = sera && strada.aperta(x.x, d) === 1; x.spenta = sera && !x.accesa; x.solo = x.accesa; x.testo = x.accesa && z >= 13 ? strada.detto(x.x, d) : ''; x.sotto = x.nome; } else x.sotto = FERMI.includes(x.k) || x.nome === CATEGORIE[x.k][1] ? '' : x.nome;
  return x;
}
function mettiPunti(l) { gruppi = l; mappa.getSource('punti').setData({ type: 'FeatureCollection', features: l.map((g, i) => { const n = g.tutti.length, x = g.tutti[0]; return punto(x.p, { i, n, cifra: n > 99 ? '99+' : String(n), icona: x.accesa ? 'farmacia-accesa' : CATEGORIE[g.k][2], ordine: ORDINE.indexOf(g.k), testo: n > 1 ? '' : x.testo ?? '', nome: n > 1 || guida && !['benzinai', 'farmacie'].includes(g.k) ? '' : x.sotto, accesa: !!x.accesa, spenta: !!x.spenta }); }) }); }
let ultimoGiro = 0, giroDopo = 0;
/** Mentre si trascina o si segue l'auto la mappa si muove a ogni fotogramma: i simboli si rifanno solo ogni tanto. */
function fraUnAttimo() { const t = performance.now(), ogni = guida || libera ? 1500 : 60; clearTimeout(giroDopo); if (t - ultimoGiro > ogni) intorno(); else giroDopo = setTimeout(intorno, ogni); }
function intorno() {
  if (!mappa.getSource('punti')) return; ultimoGiro = performance.now(); if (guida && PUNTI.strada) { lungoVia(); return; }
  const z = mappa.getZoom(), c = mappa.getCenter().toArray(), o = daDove(), d = new Date(), sera = strada.fuoriOrario(d), D = strada.dati, quali = attive().filter((k) => (z >= CATEGORIE[k][3] || k === 'farmacie' && sera && z >= 10) && !(guida && S.velox && k === 'autovelox')), vista = Math.min(45000, Math.max(600, larga(.8))), max = Math.round(Math.max(MASSIMO, Math.min(70, MASSIMO * innerWidth * innerHeight / 330000)));
  const chi = [z.toFixed(2), c.map((x) => x.toFixed(5)), o.map((x) => x.toFixed(4)), mappa.getBearing().toFixed(0), mappa.getPitch().toFixed(0), quali, PUNTI.km, S.carburante, D.benzinai.length, D.farmacie.length, D.velox.length, punti.quanti(), attivita.quante(), Math.floor(d / 3e5), innerWidth, innerHeight, !!guida].join(); if (chi === firmaPunti) return; firmaPunti = chi;
  // sotto i tasti e i riquadri non si vedrebbero: il posto resta agli altri
  const sotto = guida ? [] : ['.cerca', '#b-punti', '#vicini', '#lato', '#mezzi', '#dove', '#itinerari', '#punto'].map((s) => $(s).getBoundingClientRect()).filter((r) => r.width);
  const l = []; if (quali.length) for (const x of fonti(c, vista, quali)) { x.m = dist(x.p, o); if (x.m > PUNTI.km * 1000) continue; const q = mappa.project(x.p); if (q.x < -12 || q.y < -12 || q.x > innerWidth + 12 || q.y > innerHeight + 12 || sotto.some((r) => q.x > r.left - 9 && q.x < r.right + 9 && q.y > r.top - 9 && q.y < r.bottom + 9)) continue; x.x0 = q.x; x.y0 = q.y; l.push(vesti(x, d, sera, z)); }
  mettiPunti(raduna(l, max)); evidenzia();
  if (quali.some((k) => !DI_CASA.includes(k))) punti.attorno(c, Math.min(vista, dist(c, o) + PUNTI.km * 1000)).then((si) => { if (si) intorno(); }).catch(console.warn);
}
const DI_CASA = ['farmacie', 'benzinai', 'autovelox', 'aree'], inAutostrada = (r, at) => /^(A|RA)\s?\d/.test(r.man.findLast((m) => m.at <= at)?.ref ?? '');
/** In viaggio: solo i punti sulla strada da fare, per i prossimi quarantacinque chilometri. Stanno fermi al loro posto, così non saltano a ogni movimento. */
function lungoVia() {
  const r = guida.r, at = guida.at, d = new Date(), sera = strada.fuoriOrario(d), D = strada.dati, quali = attive().filter((k) => !(S.velox && k === 'autovelox')), chi = ['via', quali, Math.floor(at / 8000), r.metri, r.pts.length, r.pts[1], S.carburante, S.velox, D.benzinai.length, D.farmacie.length, D.aree.length, punti.quanti(), Math.floor(d / 3e5)].join(); if (chi === firmaPunti) return; firmaPunti = chi;
  let i = 0, j; while (i < r.pts.length - 2 && r.cum[i + 1] < at - 1500) i++; j = i + 1; while (j < r.pts.length - 1 && r.cum[j] < at + 45000) j++; const t = { pts: r.pts.slice(i, j + 1), cum: r.cum.slice(i, j + 1) }, x = t.pts.map((p) => p[0]), y = t.pts.map((p) => p[1]), W = Math.min(...x) - .01, E = Math.max(...x) + .01, s = Math.min(...y) - .01, n = Math.max(...y) + .01, dentro = (l) => l.filter(({ p }) => p[0] > W && p[0] < E && p[1] > s && p[1] < n), o = [], osm = punti.presiLungo(quali);
  for (const k of quali) { const l = k === 'farmacie' ? D.farmacie : k === 'benzinai' ? D.benzinai : k === 'aree' ? D.aree : k === 'autovelox' ? D.velox : null; for (const v of strada.lungo(t, l ? dentro(l).map((x) => scritto(k, x)) : osm.filter((x) => x.k === k), CATEGORIE[k][4], k === 'aree')) { const A = inAutostrada(r, v.at); if (k === 'aree' ? !A : k === 'benzinai' ? A !== v.x.x.autostrada || A && v.lato < -25 : A && k !== 'autovelox') continue; v.x.at = v.at; vesti(v.x, d, sera, 15); o.push(v); } }
  mettiPunti(sfoltisci(o).map((v) => ({ k: v.x.k, tutti: [v.x] }))); evidenzia();
  if (quali.some((k) => !DI_CASA.includes(k))) punti.lungoStrada(r, at - 1500, at + 45000).then((si) => { if (si && guida?.r === r) { firmaPunti = ''; intorno(); } }).catch(console.warn);
}
const evidenzia = () => mappa.getSource('punto-scelto')?.setData(puntoScelto ? punto(puntoScelto.p) : vuoto());
let visteAtt = '', cercoAtt = 0;
/** Tabacchi e negozi dell'archivio attorno a ciò che si guarda, senza ripetere quelli che la mappa ha già. */
function attorno() {
  if (!mappa.getSource('attivita') || !attivita.possibile()) return; const z = mappa.getZoom(), c = mappa.getCenter().toArray(), altri = z < 13.4 ? [] : ['bar', 'ristoranti'].filter((k) => PUNTI.on[k]), quali = z < 14.4 ? [] : ['tabacchi', 'negozi'].filter((k) => S.mostra[k] !== false && (k !== 'negozi' || z >= 14.9));
  const raggio = Math.min(2500, Math.max(500, Math.max(innerWidth, innerHeight) * 40075016.7 / 512 / 2 ** z * Math.cos(c[1] * Math.PI / 180) * 1.3)), q = raggio / 111000 * .3, chi = quali.length + altri.length ? [Math.round(c[0] / q), Math.round(c[1] / q), Math.round(Math.log(raggio) * 2), quali, altri].join() : ''; if (chi === visteAtt) return; visteAtt = chi;
  if (!quali.length) mappa.getSource('attivita').setData(vuoto()); if (!chi) return;
  const disegnale = () => { // una stessa bottega può stare in tutte e due le fonti, a pochi metri
    const gia = [], par = (t) => t.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').split(/[^a-z0-9]+/).filter((x) => x.length > 3 && !/^(caffe|tabacchi|negozio|market)$/.test(x)); try { for (const s of Object.entries(mappa.getStyle().sources).filter(([, s]) => s.type === 'vector').map(([k]) => k)) for (const f of mappa.querySourceFeatures(s, { sourceLayer: 'poi', filter: ['in', ['get', 'class'], ['literal', ['shop', 'grocery', 'clothing_store', 'alcohol_shop', 'bakery', 'butcher', 'ice_cream', 'florist', 'music']]] })) { const p = f.geometry.coordinates; if (dist(p, c) < raggio) gia.push([p, par(String(f.properties['name:it'] ?? f.properties.name ?? ''))]); } } catch { /* mappa in caricamento */ }
    mappa.getSource('attivita')?.setData({ type: 'FeatureCollection', features: attivita.sullaMappa(c, raggio, quali).filter((x) => { const n = par(x.nome); return !gia.some(([p, m]) => { const d = dist(p, x.p); return d < 8 || d < 60 && m.some((w) => n.includes(w)); }); }).map((x) => punto(x.p, { name: x.nome, tipo: x.tipo, ordine: x.v })) });
  };
  if (quali.length) disegnale(); const io = ++cercoAtt; attivita.attorno(c, raggio).then((si) => { if (si) intorno(); if (si && quali.length && io === cercoAtt) disegnale(); }).catch(() => {});
}
mappa.on('moveend', () => { fraUnAttimo(); if (!guida) attorno(); }); setInterval(() => { if (!document.hidden) { intorno(); attorno(); } }, 2500);
const C = { velox: [], mobili: [], aree: [], detti: new Set(), chiesti: new Set(), ultimi: 0, segnali: [], r: null };
function disegnaControlli() { disegnaCurve(); mappa.getSource('velox')?.setData({ type: 'FeatureCollection', features: guida ? C.velox.map((v) => punto(v.x.p)) : [] }); mappa.getSource('mobili')?.setData({ type: 'FeatureCollection', features: guida ? C.segnali.map((s) => punto(s.p)) : [] }); }
async function cercaMobili() { // autovelox mobili segnalati dagli altri lungo il percorso
  C.ultimi = Date.now(); const r = percorsi[scelto]; if (!S.velox || !r) return; const x = r.pts.map((p) => p[0]), y = r.pts.map((p) => p[1]), min = (l) => l.reduce((a, b) => Math.min(a, b)), max = (l) => l.reduce((a, b) => Math.max(a, b));
  try { const j = await gente.sito('segnali', { s: min(y) - .01, n: max(y) + .01, w: min(x) - .01, e: max(x) + .01 }); if (percorsi[scelto] !== r) return; C.segnali = j.segnali.map((s) => ({ ...s, p: [s.lon, s.lat] })); C.mobili = strada.lungo(r, C.segnali, 70).filter((m) => strada.stessoVerso(r, m.at, m.x.dir)); disegnaControlli(); } catch { /* facoltativo */ }
}
function preparaControlli(r) {
  if (C.r === r) return; C.r = r; C.detti = new Set(); C.mobili = []; C.velox = S.velox && S.opz.modo !== 'piedi' ? strada.lungo(r, strada.dati.velox, 25) : [];
  C.aree = S.opz.modo === 'piedi' ? [] : strada.lungo(r, strada.dati.aree, 300, true).filter((a) => /^(A|RA)\s?\d/.test([...r.man].reverse().find((m) => m.at <= a.at)?.ref ?? '')).map((a) => ({ ...a, b: strada.vicini(strada.dati.benzinai, a.x.p, 700, 6).find((b) => b.autostrada) })); disegnaControlli(); if (S.opz.modo !== 'piedi') cercaMobili();
}
// --- curve strette e discese ripide davanti a chi guida: stime dalla forma della strada e dal terreno (curve.js) ---
const D3 = { r: null, curve: null, avvisi: new tornanti.Avvisi(), pendii: [], fin: 0, cerca: false, dopo: 0, zitto: 0, voce: -1e9, passate: -1, segno: '' };
const SEGNI = { curva: 'M21.500 25.500v-4.500q0-3-3-4.500l-2-1V13', tornante: 'M14 25.500v-8.500a3.500 3.500 0 0 1 7 0v4' };
/** Il cartello triangolare: curva, tornante o discesa. */
function cartelloPericolo(k, destra) {
  const gira = destra ? ' transform="translate(36 0) scale(-1 1)"' : '', nero = (d) => `<path d="${d}" fill="#161a16"${gira}/>`, base = '<path d="M18 2.500 34.500 31.500H1.500Z" fill="#c8171e" stroke="#c8171e" stroke-width="3" stroke-linejoin="round"/><path d="M18 8 29.800 28.500H6.200Z" fill="#fff"/>';
  return base + (k === 'giu' ? '<path d="M11 26.500h15.500L11 18.500Z" fill="#161a16"/>' : `<path d="${SEGNI[k]}" fill="none" stroke="#161a16" stroke-width="2.600" stroke-linecap="round" stroke-linejoin="round"${gira}/>` + nero(k === 'tornante' ? 'M18.600 20.500h4.800L21 24Z' : 'M14 13.500h4.800l-2.400-3.500Z'));
}
/** In giallo sulla strada, solo quelle ancora da fare. */
function disegnaCurve() {
  const s = mappa.getSource('curve'); if (!s) return; const r = D3.r, at = guida?.at ?? 0, l = guida && r ? [...D3.curve.forti.filter((c) => c.a > at), ...D3.pendii.filter((c) => c.a > at)] : []; D3.passate = l.length;
  s.setData({ type: 'FeatureCollection', features: l.map((c) => { const pts = [puntoA(r, c.da).p]; for (let i = 1; i < r.pts.length; i++) if (r.cum[i] > c.da && r.cum[i] < c.a) pts.push(r.pts[i]); pts.push(puntoA(r, c.a).p); return { type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: pts } }; }) });
}
/** Le altezze del terreno si chiedono venti chilometri alla volta: se non arrivano, le discese non si annunciano e il resto funziona uguale. */
async function cercaDiscese() {
  if (D3.cerca || Date.now() < D3.dopo) return; D3.cerca = true; const r = D3.r, da = D3.fin, a = Math.min(r.metri + 1, da + 20000);
  try { const l = await tornanti.discese(r, da, a, async (u) => { const x = await fetch(u, { signal: AbortSignal.timeout(12000) }); if (!x.ok) throw new Error('altezze ' + x.status); return x.arrayBuffer(); }); if (D3.r === r) { D3.pendii.push(...l); D3.fin = a; if (l.length) disegnaCurve(); } } catch { D3.dopo = Date.now() + 60000; } finally { D3.cerca = false; }
}
/** In galleria e sui ponti la strada non segue il terreno: la mappa sa dove sono. Finché quel pezzo di mappa non è arrivato non si sa: null. */
function sospeso(c) {
  const P = []; for (let m = c.da; m <= Math.min(c.a, c.da + 400); m += 40) { const p = puntoA(D3.r, m).p; if (riquadro3(mappa, p)) P.push(p); } if (P.length < 4) return null;
  const l = mappa.querySourceFeatures('mappa', { sourceLayer: 'transportation', filter: ['in', ['get', 'brunnel'], ['literal', ['tunnel', 'bridge']]] }).flatMap((f) => f.geometry.type === 'LineString' ? [f.geometry.coordinates] : f.geometry.coordinates);
  return P.filter((p) => l.some((g) => g.some((q, i) => i && proj(p, g[i - 1], q)[1] < 12))).length > P.length / 3;
}
/** Che cosa c'è davanti: lo dice a voce se serve, e restituisce quello che va mostrato. [parlato]: la guida ha appena detto qualcosa. */
function pericoli(at, v, parlato) {
  const r = percorsi[scelto]; if (S.curve === 'spenti' || S.opz.modo === 'piedi') { if (D3.r) { D3.r = null; disegnaCurve(); } return null; }
  if (D3.r !== r) { Object.assign(D3, { r, curve: new tornanti.Curve(r, S.curve === 'tornanti'), pendii: [], fin: Math.max(0, at - 100), dopo: 0 }); D3.curve.avanti(at); disegnaCurve(); } else if (D3.curve.avanti(at)) disegnaCurve();
  if (S.curve === 'normale' && D3.fin < r.metri && at > D3.fin - 7000) cercaDiscese(); if (D3.passate > 0 && D3.curve.forti.filter((c) => c.a > at).length + D3.pendii.filter((c) => c.a > at).length !== D3.passate) disegnaCurve(); if (!guida.su) return null;
  const ora = Date.now(); if (parlato) D3.zitto = ora + 3500; const occupata = ora < D3.zitto, x = D3.avvisi.guarda(D3.curve, at, v, ora, occupata); if (x?.di) { D3.zitto = ora + 4500; parla(x.di); }
  const p = D3.pendii.find((c) => c.da > at - 30 && !c.no), d = p ? Math.max(0, p.da - at) : 1e9, vede = Math.max(200, v * 14); if (p && d < vede && p.no == null) p.no = sospeso(p); const certa = p && d < vede && !p.no && (p.no === false || d < Math.max(120, v * 8)); if (certa && !p.detta && !occupata && !x?.di) { p.detta = true; if (ora - D3.voce > 90000 && d > v * 3) { D3.voce = ora; D3.zitto = ora + 5500; parla(tornanti.frasePendio(p, d)); } }
  if (x && x.d <= d) return { d: x.d, k: x.c.tipo === 'tornante' ? 'tornante' : 'curva', destra: x.c.verso === 'destra', t: tornanti.scritta(x.c, x.d) }; return certa ? { d, k: 'giu', destra: false, t: tornanti.scrittaPendio(p, d) } : null;
}
/** Un avviso solo alla volta: fra autovelox e curva si vede quello più vicino. */
function mostraPericolo(x, dVelox) {
  const B = $('#curva'), A = $('#allerta'); B.hidden = !x || dVelox < x.d; if (B.hidden) return; A.hidden = true; const f = x.k + x.destra; if (D3.segno !== f) { D3.segno = f; B.querySelector('svg').innerHTML = cartelloPericolo(x.k, x.destra); } B.querySelector('b').textContent = x.t[0]; B.querySelector('small').textContent = x.t[1];
}
const allarme = (t) => { if (S.suonoVelox) { strada.suona(); setTimeout(() => parla(t), 900); } else parla(t); };
function controlli(at, v, ref, parlato) {
  preparaControlli(percorsi[scelto]); const f = C.velox.find((x) => x.at > at), m = C.mobili.find((x) => x.at > at), df = f ? f.at - at : 1e9, dm = m ? m.at - at : 1e9, vede = Math.max(800, v * 30), dice = Math.max(300, v * 20), A = $('#allerta'), d = Math.min(df, dm);
  A.hidden = d >= vede; if (d < vede) { const mob = dm < df; A.querySelector('path').setAttribute('d', mob ? 'M5 6h12v9H5zM17 8.500l7-3v10l-7-3M9 15l-4 10M13 15l4 10M11 15v7' : 'M4 10h14v11H4zM18 13l7-3v11l-7-3'); A.querySelector('b').textContent = mob ? 'Autovelox mobile segnalato' : 'Autovelox'; A.querySelector('small').textContent = 'tra ' + metri(d) + (!mob && f.x.limite ? ', limite ' + f.x.limite : ''); }
  const velox = df < dice && !C.detti.has(f) || dm < dice && !C.detti.has(m.x.id); mostraPericolo(pericoli(at, v, parlato || velox), d < vede ? d : 1e9);
  if (df < dice && !C.detti.has(f)) { C.detti.add(f); allarme(`Autovelox tra ${voceMetri(df)}.${f.x.limite ? ` Limite ${f.x.limite}.` : ''}`); }
  if (dm < dice && !C.detti.has(m.x.id)) { C.detti.add(m.x.id); allarme(`Autovelox mobile segnalato tra ${voceMetri(dm)}.`); }
  const p = C.mobili.findLast((x) => x.at < at - 40 && x.at > at - 600); if (p && !demo && gente.iscritto() && C.detti.has(p.x.id) && !C.chiesti.has(p.x.id)) { C.chiesti.add(p.x.id); domanda('L’autovelox mobile c’è ancora?', 'Sì', () => gente.sito('conferma', { id: p.x.id, si: 1 }).catch(() => {}), 'Non c’è più', () => gente.sito('conferma', { id: p.x.id, si: 0 }).catch(() => {}), 15); }
  const a = /^(A|RA)\s?\d/.test(ref ?? '') ? C.aree.find((x) => x.at > at + 100) : null, E = $('#area'); E.hidden = !a; if (a) { E.querySelector('b').textContent = (/^area/i.test(a.x.nome) ? a.x.nome : 'Area di servizio ' + a.x.nome) + ', ' + metri(a.at - at); E.querySelector('small').textContent = a.b ? strada.scritta(a.b, S.carburante) : ''; }
  if (!demo && Date.now() - C.ultimi > 150000) cercaMobili();
}
function domanda(t, si, fsi, no, fno, sec, sotto) { const d = $('#domanda'); d.dataset.che = ''; const via = () => { d.hidden = true; clearTimeout(domanda.t); }; d.replaceChildren(el('b', { textContent: t }), ...(sotto ? [el('p', { className: 'sotto', textContent: sotto })] : []), el('div', {}, el('button', { type: 'button', className: 'mini pieno', textContent: si, onclick: () => { via(); fsi(); } }), el('button', { type: 'button', className: 'mini', textContent: no, onclick: () => { via(); fno?.(); } }))); d.hidden = false; clearTimeout(domanda.t); if (sec) domanda.t = setTimeout(via, sec * 1000); }
$('#b-segnala').onclick = () => domanda('Che cosa vuoi segnalare?', 'Autovelox mobile', segnalaMobile, 'Qui non si passa', quiNonSiPassa, 20);
async function segnalaMobile() { if (demo) { avviso('In simulazione non si segnala.'); return; } if (!gente.iscritto()) { avviso('Per segnalare accedi con Google, dal menu Amici.'); return; } try { await gente.sito('segnala', { lat: S.qui[1], lon: S.qui[0], dir: Math.max(0, S.rotta) }); avviso('Segnalato, grazie'); cercaMobili(); } catch (e) { avviso(e.message); } }
/** La strada davanti, oppure quella dopo la prossima svolta: da adesso si evita, e si cerca subito un'altra via. */
function quiNonSiPassa() {
  if (demo) { avviso('In simulazione non si segnala.'); return; } const r = percorsi[scelto], at = guida.at, m = r.man.find((x) => x.tipo !== 'parti' && x.at > at + 1), via = (x) => { const u = [...r.man].reverse().find((k) => k.at <= x); return u ? nomeVia(u) : ''; }, vicina = m && m.tipo !== 'arrivo' && m.at - at < 150;
  const segna = (dopo) => { const nome = via(dopo ? m.at + 1 : at), da = (dopo ? m.at : at) + 8, limite = dopo ? r.man.find((x) => x.at > da + 4)?.at ?? r.metri : Math.max(da + 14, (m?.at ?? r.metri) - 4), a = Math.min(da + 40, limite, r.metri - 1); if (a - da < 6) { avviso('Qui il tratto è troppo corto: riprova più avanti.'); return; }
    const c = [(da + a) / 2, da, a].flatMap((x) => { const { p } = puntoA(r, x); return [+p[1].toFixed(6), +p[0].toFixed(6)]; }); S.chiuse = [...S.chiuse, { n: nome || 'Strada senza nome', c }].slice(-200); scrivi('chiuse', S.chiuse); if (gente.iscritto()) gente.sito('chiudi', { tratto: c, nome }).catch(() => {}); rifai(S.qui, S.rotta); avviso('Segnato: cerco un’altra strada'); };
  const d = $('#domanda'), b = (t, f, pieno) => el('button', { type: 'button', className: pieno ? 'mini pieno' : 'mini', textContent: t, onclick: () => { d.hidden = true; f?.(); } }); clearTimeout(domanda.t);
  d.replaceChildren(el('b', { textContent: 'Quale strada non si può fare?' }), el('div', { className: 'pila' }, b(via(at) ? 'Davanti a me: ' + via(at) : 'Quella davanti a me', () => segna(false), true), ...(vicina ? [b(via(m.at + 1) ? 'Dopo la svolta: ' + via(m.at + 1) : 'Quella dopo la svolta', () => segna(true), true)] : []), b('Annulla'))); d.hidden = false; domanda.t = setTimeout(() => { d.hidden = true; }, 20000);
}

function disegna() {
  if (!mappa.getSource('percorso')) return;
  // la strada dopo la sosta: intera mentre si sceglie, più chiara mentre si va alla sosta
  const col = (i) => guida || lista.length < 2 && !cercaAltre || !lista[i] ? null : colori()[lista[i].k], tratti = (i) => { const t = !guida && lista[i]?.x.r.tratti; return t ? t.map((x) => linea(x, col(i))) : [linea(percorsi[i], col(i))]; };
  const mie = percorsi[scelto] ? [...tratti(scelto), ...(tratto2 && !(!guida && lista[scelto]?.x.r.tratti) ? [linea(tratto2.r)] : [])] : [linea(visto && !meta ? { pts: visto } : null)], tutte1 = { type: 'FeatureCollection', features: guida ? mie.slice(0, 1) : mie };
  mappa.getSource('percorso').setData(tutte1.features.length === 1 ? tutte1.features[0] : tutte1); mappa.getSource('alternative').setData({ type: 'FeatureCollection', features: guida ? [...mie.slice(1), ...(proposta ? [linea(proposta.r, colori().b)] : [])] : percorsi.flatMap((_, i) => i === scelto ? [] : tratti(i)) }); if (guida || !lista.length) etichette();
  mappa.getSource('meta').setData({ type: 'FeatureCollection', features: [sosta && punto(sosta.p, { icona: 'tappa' }), finale && punto(finale.p, { icona: 'arrivo' }), meta && meta !== sosta && punto(meta.p, { icona: 'arrivo' })].filter(Boolean) });
}
/** [dolce]: si cambiano solo colori e strati, senza riscaricare la mappa e senza far sparire strade e percorso. Serve in viaggio, anche senza segnale. */
async function cambiaStile(dolce = false) {
  const j = await stile(), dopo = () => { arreda(); mezzo.notte(notteOra()); mezzo.carica(usato(), tinta()); }; if (!dolce) { mappa.setStyle(j, { diff: false }); mappa.once('style.load', dopo); return; }
  const resta = ([k]) => !(k in j.sources) && !['satellite', 'rilievo'].includes(k) && (k !== 'traffico' || !!chiaveT());
  const conTraffico = (era, l) => { const t = chiaveT() && era?.layers.find((y) => y.id === 'traffico'), i = l.findIndex((y) => y.id === 'ancora-percorso'); return t && i >= 0 ? [...l.slice(0, i), t, ...l.slice(i)] : l; }; // il traffico resta com'è: toglierlo e rimetterlo farebbe riscaricare tutti i suoi riquadri
  mappa.once('style.load', dopo); mappa.setStyle(j, { transformStyle: (era, x) => ({ ...x, ...(era?.sky ? { sky: era.sky } : {}), layers: conTraffico(era, x.layers), sources: { ...Object.fromEntries(Object.entries(era?.sources ?? {}).filter(resta)), ...x.sources } }) }); svuotaTrame();
}
/** Le foto dei riquadri tolti restano pronte per essere riusate: fuori città non servono, e la memoria torna al telefono. */
function svuotaTrame() { try { const t = mappa.painter._tileTextures; for (const k of Object.keys(t)) { for (const x of t[k]) x.destroy(); delete t[k]; } } catch (e) { console.warn('trame', e); } }
// --- in città palazzi 3D e satellite, fuori la mappa semplice: vale solo in viaggio ---
const confine = new Confine();
function guardaCitta() {
  if (!guida || S.palazzi !== 'auto' || document.hidden) return; const r = percorsi[scelto], p = demo || guida.su ? puntoA(r, guida.at).p : S.qui; if (!p || confine.p && dist(confine.p, p) < 20) return;
  const ref = [...r.man].reverse().find((m) => m.at <= guida.at)?.ref, fila = (r.limit[guida.seg] || 0) >= 90 || /^(A|RA)\s?\d/.test(ref ?? ''); let qui = fila ? false : null;
  if (!fila) try { qui = fraLeCase(mappa, p); } catch { /* la mappa sta cambiando: si riguarda fra poco */ }
  if (confine.guarda(qui, p)) decidiAspetto();
}
setInterval(guardaCitta, 2000);
// senza rete le foto dall'alto non arrivano: meglio la mappa semplice che uno sfondo scuro
addEventListener('online', () => { if (guida) decidiAspetto(); });
function decidiAspetto() { const si = !!guida && (S.palazzi === 'mai' || S.palazzi === 'auto' && (confine.fuori === true || S.stile === 'satellite' && navigator.onLine === false)); if (si === leggera) return; leggera = si; if (stileOra() !== mostrato) cambiaStile(true); else alleggerisci(); }
// il telefono può togliere la grafica a una pagina rimasta sullo sfondo: quando la ridà, si ridisegna tutto, veicolo compreso
mappa.on('webglcontextrestored', () => cambiaStile());
mappa.on('load', () => { arreda(); mezzo.notte(notteOra()); mezzo.carica(usato(), tinta()); });
setInterval(() => { if (stileOra() !== mostrato) cambiaStile(!!guida); }, 30000);
// Toccando la mappa si guarda altrove; dopo dieci secondi senza toccarla l'inquadratura torna sull'auto.
let toccata = -1e9, libera = false; const tocco = (e) => { if (!e || e.originalEvent) { toccata = performance.now(); libera = false; } };
mappa.on('dragstart', () => { S.segui = false; tocco(); }); for (const e of ['drag', 'zoom', 'rotate', 'pitch']) mappa.on(e, (x) => { if (x.originalEvent) toccata = performance.now(); }); for (const e of ['zoomstart', 'rotatestart', 'pitchstart']) mappa.on(e, tocco);
/** Telefono in orizzontale: pannelli in una colonna a sinistra, tasti sul bordo destro. Stessa misura di stile.css. */
const steso = matchMedia('(orientation:landscape) and (max-height:500px) and (min-width:560px)'), inLargo = () => steso.matches || innerWidth > 800;
/** Quanto spazio tengono i pannelli a sinistra, tolti i tasti a destra: l'auto sta in mezzo alla parte libera. */
const aSinistra = () => steso.matches ? guida ? Math.min(286, innerWidth * .38) - 40 : $('#itinerari').hidden ? 0 : Math.min(330, innerWidth * .46) - 40 : innerWidth > 800 ? 200 : 0;
const fondoFoglio = () => !guida && !$('#itinerari').hidden && !inLargo() ? $('#itinerari').offsetHeight : 0;
/** Senza guida l'inquadratura segue l'auto quando si muove, anche con un percorso tracciato e non ancora avviato. */
const dietro = (d) => ({ bearing: S.vista === 'nord' ? 0 : d, padding: { top: fondoFoglio() ? 0 : innerHeight * .25, bottom: fondoFoglio(), left: aSinistra(), right: 0 } });
setInterval(() => {
  const quieta = performance.now() - toccata > 10000; if (guida) { libera = false; if (!S.segui && quieta) S.segui = true; document.body.classList.toggle('altrove', !S.segui); return; }
  if (libera || !quieta || !(S.vel > 2.5) || !prima || document.hidden || D.open || sceltaPartenza || S.manuale || visto || document.activeElement === $('#q')) return;
  toccata = -1e9; mappa.easeTo({ center: prima.p, zoom: mappa.getZoom() >= (meta ? 15 : 13) ? Math.min(mappa.getZoom(), 19) : vicino(), pitch: inclina(), ...dietro(prima.d), duration: 1200 }); setTimeout(() => { libera = !guida && performance.now() - toccata > 10000; }, 1250);
}, 1000); mappa.on('error', (e) => console.warn(e.error?.message));
let sceltaPartenza = false;
mappa.on('click', (e) => { if (!sceltaPartenza) return; sceltaPartenza = false; e.preventDefault(); mappa.getCanvas().style.cursor = ''; S.manuale = true; S.qui = e.lngLat.toArray(); muovi(S.qui, 0, 1); if (meta) vaiA(meta); else mappa.easeTo({ center: S.qui, zoom: Math.max(vicino(), mappa.getZoom()), pitch: inclina(), duration: 1200 }); });
mappa.on('contextmenu', (e) => vaiA({ nome: 'Punto sulla mappa', dove: '', p: e.lngLat.toArray() }));
mappa.on('click', 'utile-iscritti', (e) => { if (guida || sceltaPartenza || e.defaultPrevented) return; const x = iscritti.trova(e.features[0].properties.id); if (x) vaiA(x); });
/** Un tocco vale anche poco fuori dal simbolo: guidando non si prende la mira. */
const toccato = (q, r = 16) => { if (!mappa.getLayer('punti')) return null; const l = mappa.queryRenderedFeatures([[q.x - r, q.y - r], [q.x + r, q.y + r]], { layers: ['punti'] }).map((f) => gruppi[f.properties.i]).filter(Boolean).map((g) => { const z = mappa.project(g.tutti[0].p); return [Math.hypot(z.x - q.x, z.y - q.y), g]; }).sort((a, b) => a[0] - b[0]); return l[0]?.[1] ?? null; };
mappa.on('click', (e) => { if (e.defaultPrevented) return; const g = toccato(e.point); if (!g) { if (!$('#punto').hidden && $('#punto').dataset.che !== 'menu') chiudiPunto(); return; } e.preventDefault(); if (guida) puntoInViaggio(g.tutti[0]); else if (g.tutti.length > 1) paginaGruppo(g); else schedaPunto(g.tutti[0]); });
mappa.on('mousemove', (e) => { if (!sceltaPartenza && !guida) mappa.getCanvas().style.cursor = toccato(e.point, 4) ? 'pointer' : ''; });
const SIMBOLI = ['fermate', 'tabacchi', 'negozi', 'pizzerie', 'commerciali'];
for (const k of [...SIMBOLI, 'tabacchi-archivio', 'negozi-archivio']) { mappa.on('click', 'utile-' + k, (e) => { if (guida || sceltaPartenza || e.defaultPrevented) return; const f = e.features[0]; vaiA({ nome: f.properties['name:it'] ?? f.properties.name ?? UTILI[k.split('-')[0]]?.[2] ?? '', dove: '', p: f.geometry.coordinates.slice() }); }); mappa.on('mouseenter', 'utile-' + k, () => { mappa.getCanvas().style.cursor = 'pointer'; }); mappa.on('mouseleave', 'utile-' + k, () => { mappa.getCanvas().style.cursor = sceltaPartenza ? 'crosshair' : ''; }); }
mappa.on('click', 'alt', (e) => { if (e.defaultPrevented || guida) return; const i = percorsi.map((r, k) => [k, k === scelto ? 1e9 : Math.min(...(lista[k]?.x.r.tratti ?? [r]).flatMap((t) => t.pts.map((p) => dist(p, e.lngLat.toArray()))))]).sort((a, b) => a[1] - b[1])[0]?.[0]; if (i >= 0) scegli(i); });

// --- posizione ---
let anim = 0, prima = null;
// --- batteria: meno dettagli e meno fotogrammi quando serve ---
let pila = null, parco = false, ultimoQuadro = 0; navigator.getBattery?.().then((b) => { pila = b; for (const e of ['levelchange', 'chargingchange']) b.addEventListener(e, parsimonia); parsimonia(); }).catch(() => {});
function parsimonia() {
  const v = S.batteria === 'sempre' || (S.batteria === 'auto' && !!pila && !pila.charging && pila.level <= .25); const px = Math.min(devicePixelRatio, v ? 1 : guida ? 2 : 2.5); if (v === parco && px === parsimonia.px) return; parco = v; // in viaggio un po' meno nitida: un terzo dei punti in meno da disegnare
  if (px !== parsimonia.px) { parsimonia.px = px; mappa.setPixelRatio(px); } alleggerisci();
}
function alleggerisci() { for (const i of ['palazzi', 'tetti']) if (mappa.getLayer(i)) mappa.setLayoutProperty(i, 'visibility', parco || leggera ? 'none' : 'visible'); }
document.addEventListener('visibilitychange', () => {
  if (IPHONE) { // Safari ferma da solo la pagina nascosta: spegnere e riaccendere il GPS farebbe ricomparire la richiesta. Si riparte solo se il segnale non torna
    clearTimeout(ripresa); const id = ascolto, prima = F2.tGps; if (!document.hidden && id) ripresa = setTimeout(() => { if (ascolto === id && F2.tGps === prima && !document.hidden) { navigator.geolocation.clearWatch(id); ascolto = 0; gps(); } }, 9000); return;
  }
  if (document.hidden) { if (!guida && ascolto) { navigator.geolocation.clearWatch(ascolto); ascolto = 0; inPausa = true; } } else if (inPausa) { inPausa = false; gps(); }
}); let ripresa = 0; let inPausa = false; // a pagina nascosta il GPS si spegne, se non si sta guidando
mappa.on('load', () => { parsimonia.px = 0; parsimonia(); setTimeout(crediti, 6000); }); // i crediti si leggono all'apertura, poi restano sotto la i: subito, se c'è un percorso da guardare
function crediti() { const a = $('.maplibregl-ctrl-attrib'); a?.classList.remove('maplibregl-compact-show'); a?.removeAttribute('open'); }
// --- strada già percorsa in questo viaggio ---
const F = { chiusi: [[]], r: null, da: 0, prima: 0, ultimo: 0, nuova: false, t: 0 };
const pezzo = (r, a, b) => { if (b <= a) return []; const o = [puntoA(r, a).p]; for (let i = 0; i < r.pts.length && r.cum[i] < b; i++) if (r.cum[i] > a) o.push(r.pts[i]); o.push(puntoA(r, b).p); return o; };
function chiudiPezzo(b) { const l = F.r ? pezzo(F.r, F.da, b) : []; if (!l.length) return; const u = F.chiusi.at(-1); if (u.length && dist(u.at(-1), l[0]) > 150) F.chiusi.push(l); else u.push(...l); F.nuova = true; }
function fattaFin(r, s, p) { // ogni segnale allunga la parte fatta: lungo il percorso se ci si è sopra, altrimenti dove dice il GPS
  if (!s.su) { if (F.r) { chiudiPezzo(F.ultimo); F.r = null; } const u = F.chiusi.at(-1); if (!u.length || dist(u.at(-1), p) > 6) { u.push(p); F.nuova = true; } return; }
  const at = guida.at; if (F.r !== r) { if (F.r) chiudiPezzo(F.ultimo); const inizio = at < 40 ? 0 : at, u = F.chiusi.at(-1), q = puntoA(r, inizio).p; if (u.length && dist(u.at(-1), q) < 150) u.push(q); Object.assign(F, { r, da: inizio, prima: inizio, ultimo: inizio, nuova: true }); }
  F.ultimo = Math.max(F.ultimo, at); if (F.ultimo - F.da > 800) { const f = F.ultimo - 60; chiudiPezzo(f); F.prima = F.da; F.da = f; }
}
function percorsa(t = performance.now()) {
  const ogni = parco ? 2500 : 1000; if (!F.nuovoStile && t - F.t < ogni || !mappa.getSource('fatta')) return; F.nuovoStile = false; F.t = t; // il punto in cui cambia colore resta nascosto sotto il veicolo
  const linee = (l) => ({ type: 'FeatureCollection', features: l.filter((x) => x.length > 1).map((x) => linea({ pts: x })) });
  if (F.nuova) { F.nuova = false; mappa.getSource('fatta').setData(linee(F.chiusi)); }
  let l = []; const p = mezzo.pos; if (guida && p) { if (!F.r) { const u = F.chiusi.at(-1); if (u.length) l = [u.at(-1), p]; } else { let d = 1e9, at = F.ultimo; const r = F.r; for (let i = 1; i < r.pts.length && r.cum[i - 1] < F.ultimo + 90; i++) if (r.cum[i] > F.ultimo - 90) { const [k, w] = proj(p, r.pts[i - 1], r.pts[i]); if (w < d - .01) { d = w; at = r.cum[i - 1] + (r.cum[i] - r.cum[i - 1]) * k; } } l = pezzo(r, F.prima, Math.min(r.metri, (d < 40 ? at : F.ultimo) + Math.min(30, S.vel * ogni / 2000))); } }
  mappa.getSource('fatta-ora').setData(linee([l]));
}
const azzeraFatta = () => { Object.assign(F, { chiusi: [[]], r: null, da: 0, prima: 0, ultimo: 0, nuova: true, nuovoStile: true }); percorsa(); };
/** Senza percorso l'auto si appoggia sulla carreggiata più vicina che va nella stessa direzione: il GPS sbaglia di qualche metro. */
function aggancia(p, d) {
  if (S.opz.modo === 'piedi' || S.vel < 1.5) return S.opz.modo !== 'piedi' && F.scarto ? [[p[0] + F.scarto[0], p[1] + F.scarto[1]], F.verso] : [p, d]; F.scarto = null;
  const c = mappa.project(p); if (c.x < 0 || c.y < 0 || c.x > innerWidth || c.y > innerHeight) return [p, d];
  const mpp = 40075016.7 * Math.cos(p[1] * Math.PI / 180) / (512 * 2 ** mappa.getZoom()), k = Math.max(6, Math.min(200, 22 / mpp)); let m = 20, q = null, v = d;
  const prova = (l) => { for (let i = 1; i < l.length; i++) { const [t, w] = proj(p, l[i - 1], l[i]); if (w > m) continue; const z = dir(l[i - 1], l[i]), g = Math.abs(ang(d, z)), s = Math.min(g, 180 - g); if (s > 32 || w + s / 5 >= m) continue; m = w + s / 5; q = [l[i - 1][0] + (l[i][0] - l[i - 1][0]) * t, l[i - 1][1] + (l[i][1] - l[i - 1][1]) * t]; v = g > 90 ? (z + 180) % 360 : z; } };
  try { const strati = mappa.getStyle().layers.filter((l) => l.type === 'line' && l['source-layer'] === 'transportation').map((l) => l.id); for (const f of mappa.queryRenderedFeatures([[c.x - k, c.y - k], [c.x + k, c.y + k]], { layers: strati })) for (const l of f.geometry.type === 'LineString' ? [f.geometry.coordinates] : f.geometry.type === 'MultiLineString' ? f.geometry.coordinates : []) prova(l); } catch { /* mappa in caricamento */ }
  if (!q) return [p, d]; F.scarto = [q[0] - p[0], q[1] - p[1]]; F.verso = v; return [q, v];
}
function muovi(p, d, ms = 900) { // scorrimento fluido fra due rilevamenti
  const a = prima ?? { p, d }, t0 = performance.now(), giro = ((d - a.d + 540) % 360) - 180; cancelAnimationFrame(anim);
  const f = (t) => { const k = Math.min(1, (t - t0) / ms); if (k < 1 && t - ultimoQuadro < (parco ? 62 : 14)) { anim = requestAnimationFrame(f); return; } ultimoQuadro = t; const q = { p: [a.p[0] + (p[0] - a.p[0]) * k, a.p[1] + (p[1] - a.p[1]) * k], d: viva() ?? a.d + giro * Math.min(1, k * 1.6) }; prima = q; mezzo.pos = q.p; mezzo.dir = q.d; percorsa(t); if (S.segui && guida) mappa.jumpTo(S.vista === 'cofano' ? (mezzo.nascosto = true, parabrezza(q.p, q.d)) : { center: q.p, ...occhio(q.d) }); else if (libera && !guida) { mezzo.nascosto = false; mappa.jumpTo({ center: q.p, ...dietro(q.d) }); } else if (mezzo.nascosto) { mezzo.nascosto = false; mappa.triggerRepaint(); } else mappa.triggerRepaint(); if (k < 1) anim = requestAnimationFrame(f); };
  anim = requestAnimationFrame(f);
}
// inquadratura durante la guida, secondo la vista scelta
/** Come dal posto di guida: l'occhio sta sopra l'auto e il centro della mappa cade più avanti sulla strada. */
function parabrezza(p, d) {
  const alt = (S.opz.modo === 'piedi' ? 4 : 7) * 2 ** -S.extra, incl = 78 * Math.PI / 180, D = alt / Math.cos(incl), c = Math.cos(p[1] * Math.PI / 180), a = d * Math.PI / 180, m = D * Math.sin(incl), lato = aSinistra();
  zg = Math.min(22, Math.log2(40075016.7 * c * 1.5 * innerHeight / (512 * D))); return { center: [p[0] + m * Math.sin(a) / (111320 * c), p[1] + m * Math.cos(a) / 111320], bearing: d, pitch: 78, zoom: zg, padding: { top: innerHeight * .3, bottom: 0, left: lato, right: 0 } };
}
let zg = 17.4;
function occhio(d) {
  const v = S.vel * 3.6, lato = aSinistra(), base = S.opz.modo === 'piedi' ? 18.4 : v > 100 ? 15.6 : v > 70 ? 16.2 : v > 45 ? 16.8 : 17.4;
  const [z, pitch, su] = { dietro: [base, 62, .38], strada: [S.opz.modo === 'piedi' ? 21.4 : v > 80 ? 19 : v > 45 ? 19.8 : 20.6, 78, .46], alto: [base + 1.1, 0, .3], nord: [base, 0, 0], ampia: [base - 1.5, 48, .3], cofano: [21, 78, .3] }[S.vista];
  mezzo.px = { dietro: 78, strada: 112, alto: 100, nord: 64, ampia: 60, cofano: 100 }[S.vista]; mezzo.nascosto = false;
  const sotto = steso.matches ? su : Math.max(0, Math.min(su, 1 - 2 * ($('#barra').offsetHeight + 60) / innerHeight)); const zz = Math.max(11, Math.min(21.9, z + S.extra)); zg += (zz - zg) * (Math.abs(zz - zg) > .6 ? .07 : .02); return { bearing: S.vista === 'nord' ? 0 : d, pitch, zoom: zg, padding: { top: innerHeight * sotto, bottom: 0, left: lato, right: 0 } };
}
const piano = () => S.vista === 'alto' || S.vista === 'nord', inclina = () => piano() ? 0 : S.vista === 'strada' || S.vista === 'cofano' ? 74 : S.vista === 'ampia' ? 45 : 58, vicino = () => S.vista === 'strada' || S.vista === 'cofano' ? 18.6 : S.vista === 'ampia' ? 14.8 : S.vista === 'alto' ? 18 : 16.4;
/** Il nome della via in cui si è: quella più vicina che va nella direzione dell'auto; vuoto se non si è su una strada. */
let viaOra = { sigla: '', nome: '' };
function viaQui() {
  if (document.hidden || !S.qui) return; const p = mezzo.pos ?? S.qui, fuori = { sigla: '', nome: '' }; let v = fuori;
  const strati = mappa.getStyle()?.layers.filter((l) => l.id.startsWith('via-qui')).map((l) => l.id) ?? [], c = mappa.project(p), visibile = c.x >= 0 && c.y >= 0 && c.x <= innerWidth && c.y <= innerHeight; if (!visibile || mappa.getZoom() < 12.5) { if (dist(p, viaQui.p ?? p) > 300) scriviVia(fuori); return; }
  const mpp = 40075016.7 * Math.cos(p[1] * Math.PI / 180) / (512 * 2 ** mappa.getZoom()), k = Math.max(5, Math.min(260, 28 / mpp)); let m = 26; try { for (const f of mappa.queryRenderedFeatures([[c.x - k, c.y - k], [c.x + k, c.y + k]], { layers: strati })) {
    const q = f.properties, n = q['name:it'] ?? q.name ?? '', s = String(q.ref ?? '').split(';')[0].replace(/^(SS|SP|SR|SC|A|RA)(?=\d)/, '$1 ').trim(); if (!n && !s) continue;
    for (const l of f.geometry.type === 'LineString' ? [f.geometry.coordinates] : f.geometry.type === 'MultiLineString' ? f.geometry.coordinates : []) for (let i = 1; i < l.length; i++) { const [, w] = proj(p, l[i - 1], l[i]); if (w > 26) continue; const g = Math.abs(ang(prima?.d ?? 0, dir(l[i - 1], l[i]))), storto = S.vel > 2 ? Math.min(g, 180 - g) / 5 : 0; if (w + storto < m) { m = w + storto; v = { sigla: s, nome: n }; } }
  } } catch { return; /* mappa in caricamento */ }
  if (!v.nome && !v.sigla && guida?.su) { const r = percorsi[scelto], u = [...r.man].reverse().find((x) => x.at <= guida.at); v = { sigla: u?.ref ?? '', nome: u?.via ?? '' }; } viaQui.p = p; if (!v.nome && !v.sigla && (viaQui.senza = (viaQui.senza ?? 0) + 1) < 3) return; viaQui.senza = 0; scriviVia(v);
}
function scriviVia(v) { if (v.sigla === viaOra.sigla && v.nome === viaOra.nome && $('#dove').childElementCount) return; viaOra = v; const mostra = (n) => { n.hidden = !v.sigla && !v.nome; n.replaceChildren(...(v.sigla ? [el('span', { className: 'targa ' + (/^R?A ?\d/.test(v.sigla) ? 'a' : ''), textContent: v.sigla })] : []), el('b', { textContent: v.nome })); }; mostra($('#dove')); mostra($('#g-via')); }
setInterval(viaQui, 2000);
let contata = null;
function annota(c, t) { // aggiunge al diario il tratto fatto dall'ultimo segnale buono
  if ((c.accuracy ?? 99) > 35) return; const p = contata, q = [c.longitude, c.latitude]; if (!p) { contata = { q, t }; return; }
  const s = (t - p.t) / 1000; if (s < .5) return; contata = { q, t }; const d = dist(p.q, q), piedi = S.opz.modo === 'piedi';
  // galleria, o telefono che per un po' non dà la posizione: la strada fatta conta lo stesso, nel viaggio e in classifica
  if (guida && s > 15 && s < 900 && d > 200 && d < 45 * s) { storico.passo(q, d * 1.03, s, 0, S.opz.modo); auto.annota(d * 1.03, s, 0, false, true); diario.passo({ lat: q[1], lon: q[0], metri: d * 1.03, secondi: s, velocita: d / s, autostrada: false, limite: 0, piedi }); }
  const v = c.speed ?? d / s; if (s > 15 || d > 80 * s || v < (piedi ? .5 : 1.5)) return;
  const r = guida ? percorsi[scelto] : null, man = r ? [...r.man].reverse().find((m) => m.at <= (guida.at ?? r.cum[guida.seg] ?? 0)) : null;
  const A1 = /^(A|RA)\s?\d/.test(man?.ref ?? ''), lim = r?.limit[guida.seg] ?? 0; storico.passo(q, d, s, v, S.opz.modo); if (!piedi) auto.annota(d, s, lim, A1); diario.passo({ lat: q[1], lon: q[0], metri: d, secondi: s, velocita: v, autostrada: A1, limite: lim, piedi });
}
const F2 = sensori.fusione, ora2 = () => performance.now() / 1000; let precisa = 0, stimata = false;
/** Direzione dal giroscopio o dalla bussola, quando non si sta seguendo un percorso. */
const viva = () => F2.ancorata && !guida && !demo && S.opz.modo !== 'piedi' ? F2.incerta && F2.rotta >= 0 ? F2.rotta : prima?.d ?? null : !S.sensori || !sensori.attivi() || demo || F2.rotta < 0 || (guida && guida.su) || (!F2.gira(ora2()) && S.opz.modo !== 'piedi') ? null : F2.rotta;
setInterval(() => { const d = viva(); if (d == null || !prima || document.hidden || Math.abs(ang(prima.d, d)) < 1) return; prima.d = d; mezzo.dir = d; if (S.segui && guida) mappa.jumpTo(S.vista === 'cofano' ? parabrezza(prima.p, d) : { center: prima.p, ...occhio(d) }); else if (libera && !guida) mappa.jumpTo({ center: prima.p, ...dietro(d) }); else mappa.triggerRepaint(); }, 90);
function stima(si) { if (si === stimata) return; stimata = si; $('#stimata').hidden = !si; }
setInterval(() => { if (!guida || demo || !S.sensori) { stima(false); return; } const m = F2.avanza(ora2()); stima(F2.stimata); if (!stimata || !guida.su || !S.qui) return; const r = percorsi[scelto], q = puntoA(r, Math.min(r.metri - 30, guida.at + m)); S.vel = F2.velocita; segui(q.p, q.dir, F2.velocita, 12); }, 1000);
function posizione(c) {
  const acc = c.accuracy ?? 30, adesso = ora2(); if (acc <= 40) precisa = adesso; else if (S.qui && adesso - precisa < (guida && stimata ? 300 : 8)) return; // la rete dà punti lontani: valgono solo se il GPS tace da un po'
  // da fermi l'auto resta ferma: il segnale che balla di qualche metro non la muove
  F2.libera = !guida; F2.gps([c.longitude, c.latitude], acc, Number.isFinite(c.speed) ? c.speed : -1, Number.isFinite(c.heading) ? c.heading : -1, adesso, S.opz.modo === 'piedi'); stima(false);
  const p = F2.p.slice(), v = F2.velocita; if (F2.rotta >= 0 && !F2.incerta) S.rotta = F2.rotta; S.vel = v; const primo = !S.qui; S.qui = p; if (primo) { setTimeout(() => attivita.scalda(p, false), 8000); setTimeout(stradeQui, 9000); }
  auto.posizione(p, v, acc); if (guida) { segui(p, S.rotta, v, c.accuracy ?? 10); return; }
  if (daRiprendere && !meta) { const v = daRiprendere; v.da ??= adesso; muovi(p, 0, 1); if (primo) mappa.easeTo({ center: p, zoom: vicino(), pitch: inclina(), duration: 800 }); if (acc <= 60 || adesso - v.da > 6) riprendiViaggio(p); return; } // il primo punto spesso è di rete e sbaglia di un isolato
  if (primo && meta && !percorsi.length) { muovi(p, 0, 1); vaiA(meta); return; }
  muovi(...aggancia(p, S.rotta >= 0 ? S.rotta : 0)); if (primo) mappa.easeTo({ center: p, zoom: vicino(), pitch: inclina(), duration: 1600 });
}
let ascolto = 0, giri = 0, ritenta = 0;
/** Chiede la posizione e non si arrende: un segnale che manca si riprova, un permesso spento si spiega. */
function gps(tocco) {
  clearTimeout(ritenta); if (ascolto) return; if (!navigator.geolocation) { senzaPosizione(1, tocco); return; } giri++;
  const id = ascolto = navigator.geolocation.watchPosition((g) => { giri = 0; $('#posizione').hidden = true; if (demo || (S.manuale && !guida)) return; annota(g.coords, g.timestamp); posizione(g.coords); }, (e) => {
    navigator.geolocation.clearWatch(id); if (ascolto === id) ascolto = 0; if (e.code === 1) { if (!S.qui || tocco) senzaPosizione(1, tocco); return; }
    if (!S.qui && giri > 1) senzaPosizione(e.code); ritenta = setTimeout(gps, S.qui ? 1500 : 3000);
  }, { enableHighAccuracy: giri % 3 !== 2, maximumAge: giri > 1 ? 60000 : 1000, timeout: S.qui ? 30000 : 15000 }); // se il GPS non risponde si prova con Wi-Fi e celle
}
const UA = navigator.userAgent, BROWSER = /CriOS/.test(UA) ? 'Chrome' : /FxiOS/.test(UA) ? 'Firefox' : /EdgiOS/.test(UA) ? 'Edge' : /GSA\//.test(UA) ? 'Google' : /FBA[NV]|Instagram|WhatsApp|Line\//.test(UA) ? 'altra' : '';
/** Che cosa accendere, detto per il telefono che si ha in mano. */
function comeAttivare() {
  if (IPHONE) return BROWSER === 'altra' ? 'La pagina è aperta dentro un’altra app, che non dà la posizione. Apri lenotedelfaro.it in Safari.' : `Apri Impostazioni, poi Privacy e sicurezza, poi Localizzazione: dev’essere accesa. Più in basso tocca ${BROWSER || 'Siti web di Safari'} e scegli Mentre usi l’app, con Posizione esatta. Poi torna qui e tocca Riprova.`;
  if (/Android/.test(UA)) return 'Accendi la posizione del telefono. Poi tocca il simbolo a sinistra dell’indirizzo, Autorizzazioni, Posizione, e scegli Consenti.'; return 'Tocca il simbolo a sinistra dell’indirizzo e consenti la posizione. Controlla anche che sia accesa nelle impostazioni del computer.';
}
function senzaPosizione(codice, tocco) {
  if (guida || demo) return; const c = $('#posizione'), negata = codice === 1, b = (t, f, pieno) => el('button', { type: 'button', className: pieno ? 'mini pieno' : 'mini', textContent: t, onclick: f }); if (tocco && negata && !c.hidden) avviso('Il permesso è ancora spento');
  c.replaceChildren(el('b', { textContent: negata ? 'La posizione è spenta' : 'Cerco la tua posizione' }), el('p', { textContent: negata ? comeAttivare() : 'Il segnale non arriva ancora: continuo a provare. All’aperto, o vicino a una finestra, fa prima.' }), el('div', { className: 'azioni' }, b('Riprova', () => { clearTimeout(ritenta); if (ascolto) { navigator.geolocation.clearWatch(ascolto); ascolto = 0; } gps(true); }, true), b('Scegli sulla mappa', () => { c.hidden = true; clearTimeout(ritenta); if (ascolto) { navigator.geolocation.clearWatch(ascolto); ascolto = 0; } sceltaPartenza = true; mappa.getCanvas().style.cursor = 'crosshair'; avviso('Tocca la mappa dove ti trovi'); }))); c.hidden = false;
}
document.addEventListener('visibilitychange', () => { if (!document.hidden && !S.qui && !S.manuale && !sceltaPartenza) gps(); }); // si torna dalle impostazioni del telefono

// --- ricerca ---
let att = null, rit = 0; const box = $('#esiti');
const luoghi = { tutti: unisci(leggi('luoghi', leggi('recenti', []).map((x, i) => ({ n: x.nome, d: x.dove, a: x.p[1], o: x.p[0], t: 'recente', m: Date.now() - i })))) };
const vivi = (t) => luoghi.tutti.filter((v) => !v.x && (Array.isArray(t) ? t.includes(v.t) : v.t === t)), daVoce = (v) => ({ nome: v.t === 'casa' ? 'Casa' : v.t === 'lavoro' ? 'Lavoro' : v.n, dove: v.t === 'casa' || v.t === 'lavoro' ? [v.n, v.d].filter(Boolean).join(', ') : v.d, p: [v.o, v.a], voce: v });
let att2 = 0;
function salva(...v) { luoghi.tutti = unisci(luoghi.tutti, v); scrivi('luoghi', luoghi.tutti); if (conto.dentro()) { clearTimeout(att2); att2 = setTimeout(() => sincronizza(true), 2500); } }
const togli = (v) => salva({ ...v, m: Date.now(), x: true });
async function sincronizza(zitto, anche = !zitto) { const chi = conto.pass(), ancora = () => { if (conto.pass() !== chi) throw new Error('Sei uscito dall’account.'); }; try { const l = await conto.sincronizza(luoghi.tutti); ancora(); luoghi.tutti = l; scrivi('luoghi', luoghi.tutti); if (S.conto) scrivi('datiDi', S.conto); const g = await auto.sincronizza(); segnaDrive({ luoghi: quantiLuoghi(), auto: auto.quanti3(g) }); if (anche) await copiaViaggi(); if (!zitto) avviso(S.copia ? 'Preferiti, veicoli, viaggi e statistiche sincronizzati' : 'Preferiti, destinazioni e veicoli sincronizzati'); return true; } catch (e) { if (!zitto) avviso(e.message); return false; } }
// --- viaggi e statistiche nel Google Drive di chi lo ha scelto: si unisce quello che c'è qui con quello degli altri dispositivi ---
const disco = { attesa: 0, ora: false }, mieZone = () => { const l = regioni.scaricate(), v = leggi('zoneMie', null); if (v && String(v.l) === String(l)) return v; const n = { t: Date.now(), che: 'web', l }; scrivi('zoneMie', n); return n; };
const copiaQui = () => ({ ...storico.perCopia(), ...diario.perCopia(), zone: { ...leggi('zoneAltre', {}), [diario.dispositivo()]: mieZone() } });
async function copiaViaggi() {
  if (!S.copia || !conto.dentro() || disco.ora || demo) return; disco.ora = true;
  try { const chi = conto.pass(), su = await conto.viaggi((x) => unisciCopia(copiaQui(), x)); if (conto.pass() !== chi) return; segnaDrive({ viaggi: [su.viaggi.length, Object.values(su.diari).reduce((t, d) => t + Object.values(d.mesi).reduce((q, x) => q + (x.m ?? 0), 0), 0)] }); const c = unisciCopia(copiaQui(), su), nuovi = storico.daCopia(c); diario.daCopia(c); const { [diario.dispositivo()]: _, ...altre } = c.zone; scrivi('zoneAltre', altre); if (D.open && nuovi && D.dataset.pagina === 'Storico viaggi') paginaStorico(); } finally { disco.ora = false; }
}
const copiaPresto = () => { if (S.copia && conto.dentro()) { clearTimeout(disco.attesa); disco.attesa = setTimeout(() => copiaViaggi().catch(console.warn), 4000); } };
async function scegliCopia(si) { S.copia = si; scrivi('copia', si); if (si) await copiaViaggi(); else segnaDrive({ viaggi: null }, false); }
/** Una volta sola, a chi è entrato con Google. */
function chiediCopia() {
  const ok = (si, t) => async (e) => { e.currentTarget.disabled = true; try { await scegliCopia(si); avviso(t); } catch (x) { avviso(x.message); } D.close(); };
  finestra('Viaggi e statistiche', el('p', { textContent: 'Vuoi ritrovarli anche sugli altri tuoi dispositivi, app Android compresa?' }), el('p', { className: 'nota', textContent: 'Lo storico e le statistiche vanno solo nel tuo Google Drive, nello stesso spazio dei preferiti: chi gestisce il sito non può leggerli. Puoi cambiare idea dal tuo profilo.' }), el('button', { type: 'button', className: 'grande', textContent: 'Sì, salvali nel mio Drive', onclick: ok(true, 'Viaggi e statistiche sincronizzati') }), el('button', { type: 'button', className: 'link', textContent: 'No, solo su questo dispositivo', onclick: ok(false, 'Restano solo su questo dispositivo') }));
}
/** Che cosa c'è su Drive, contato su quello che si è appena letto o scritto lì: la persona lo confronta con quello che ha qui. */
const quantiLuoghi = () => { const l = luoghi.tutti.filter((v) => !v.x), r = l.filter((v) => v.t === 'recente').length; return [l.length - r, r]; };
function segnaDrive(x, ora = true) { scrivi('suDrive', { ...leggi('suDrive', {}), ...x, ...(ora ? { t: Date.now() } : {}) }); if (riscontro?.isConnected) riscontro.replaceWith(riscontroUI()); }
let riscontro = null; function riscontroUI() {
  const d = leggi('suDrive', {}), tot = diario.somme(false).metri, righe = [['Preferiti, casa e lavoro', quantiLuoghi()[0], d.luoghi?.[0]], ['Ultime destinazioni', quantiLuoghi()[1], d.luoghi?.[1]], ...['Veicoli', 'Rifornimenti', 'Manutenzioni, bolli e revisioni'].map((t, i) => [t, auto.quanti3()[i], d.auto?.[i]]), ['Viaggi nello storico', storico.viaggi.length, d.viaggi?.[0]], ['Strada nelle statistiche', km(tot), d.viaggi ? km(d.viaggi[1]) : null]];
  const manca = righe.some(([, q, l]) => l != null && l !== q), solo = righe.slice(5).some(([, q, l], i) => l == null && (i ? tot > 0 : q > 0));
  return riscontro = el('div', { className: 'riscontro' }, el('h3', { textContent: 'Che cosa c’è nel tuo Google Drive' }), ...(d.t ? [...righe.map(([t, q, l]) => el('div', { className: 'voce' }, el('span', { textContent: t }), el('b', { textContent: l == null ? q + ', solo qui' : l === q ? String(l) : `${l}, qui ${q}` }))), el('p', { className: 'nota', textContent: `Controllato ${new Date(d.t).toLocaleDateString('it-IT') === new Date().toLocaleDateString('it-IT') ? 'oggi' : 'il ' + new Date(d.t).toLocaleDateString('it-IT')} alle ${new Date(d.t).toLocaleTimeString('it-IT', { hour: '2-digit', minute: '2-digit' })}. ` + (manca ? 'I numeri sono diversi da quelli di questo dispositivo: tocca Sincronizza ora.' : solo ? 'Viaggi e strada per ora sono solo qui: accendi la scelta qui sopra per salvarli.' : 'Tutto quello che vedi qui è anche nel tuo Drive.') })] : [el('p', { className: 'nota', textContent: 'Tocca Sincronizza ora per contare che cosa è salvato.' })]));
}
function copiaUI() {
  const ridisegna = () => box2?.replaceWith(...[copiaUI()].flat()), box2 = el('div', {}, el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: !!S.copia, onchange: async (e) => { const si = e.target.checked; try { await scegliCopia(si); avviso(si ? conto.dentro() ? 'Viaggi e statistiche sincronizzati' : 'Fatto: tocca Sincronizza ora per cominciare' : 'Da ora restano solo su questo dispositivo'); } catch (x) { avviso(x.message); } ridisegna(); } }), 'Viaggi e statistiche su Google Drive'),
    el('p', { className: 'nota', textContent: S.copia ? 'Li ritrovi su ogni dispositivo dove entri con questo account e accendi questa scelta. Delle mappe offline si salva solo l’elenco.' : 'Ora restano solo su questo dispositivo.' }),
    ...(S.copia === false && conto.dentro() ? [el('button', { type: 'button', className: 'link', textContent: 'Cancella la copia da Drive', onclick: async (e) => { e.currentTarget.disabled = true; try { await conto.togliViaggi(); avviso('Copia di viaggi e statistiche cancellata da Drive'); } catch (x) { avviso(x.message); } ridisegna(); } })] : [])); return box2;
}
const X = '<svg viewBox="0 0 20 20" aria-hidden="true"><path d="M5 5l10 10M15 5L5 15"/></svg>';
function rigaLuogo(r) { const b = el('button', { type: 'button', role: 'option', className: 'luogo', onclick: () => { box.hidden = true; $('#q').value = r.nome; $('#q').blur(); D.close(); vaiA(r); } }, el('b', { textContent: r.nome }), el('span', { textContent: [r.km != null ? metri(r.km) : '', r.dove].filter(Boolean).join(', ') })); if (!r.voce) return b; return el('div', { className: 'salvato' }, b, el('button', { type: 'button', className: 'togli', ariaLabel: 'Elimina ' + r.nome, innerHTML: X, onclick: () => { togli(r.voce); iniziale(); } })); }
function mostra(l, titolo) { box.replaceChildren(...(titolo ? [el('h3', { textContent: titolo })] : []), ...l.map(rigaLuogo)); box.hidden = !l.length; }
function iniziale() { // senza testo: casa, lavoro, preferiti e ultime destinazioni
  const p = vivi(['casa', 'lavoro', 'preferito']).sort((a, b) => (a.t === 'casa' ? 0 : a.t === 'lavoro' ? 1 : 2) - (b.t === 'casa' ? 0 : b.t === 'lavoro' ? 1 : 2)), r = vivi('recente').slice(0, 12);
  box.replaceChildren(...(p.length ? [el('h3', { textContent: 'Preferiti' }), ...p.map((v) => rigaLuogo(daVoce(v)))] : []), ...(r.length ? [el('h3', { textContent: 'Recenti' }), ...r.map((v) => rigaLuogo(daVoce(v)))] : [])); box.hidden = !box.children.length;
}
async function cercaVicini(k) {
  const p = S.qui ?? (mappa.getZoom() > 9 ? mappa.getCenter().toArray() : null); if (!p) { gps(); avviso('Per cercare qui vicino serve la tua posizione.'); return; }
  if (k === 'benzinai' && strada.dati.benzinai.length) { listaBenzinai(p); return; } if (k === 'farmacie' && strada.dati.farmacie.length) { listaFarmacie(p); return; } if (!(k in UTILI) || k === 'stazioni') { listaPunti(k, p); return; }
  finestra(UTILI[k][0], el('p', { className: 'nota', textContent: 'Cerco intorno a te…' }));
  const cerca2 = async () => { // per bar, tabacchi e negozi vale anche l'archivio delle attività, che nei paesi ne conosce molti di più
    if (!['bar', 'tabacchi', 'negozi'].includes(k) || !attivita.possibile()) return vicini(k, p); let guasto = null; const [a] = await Promise.all([Promise.race([vicini(k, p).catch((e) => { guasto = e; return []; }), pausa(6000, [])]), attivita.attorno(p, 8000).catch(() => {})]);
    const b = attivita.sullaMappa(p, 8000, [k], 400).map((x) => ({ nome: x.nome, dove: '', p: x.p, km: dist(p, x.p) })).filter((x) => !a.some((y) => dist(x.p, y.p) < 40)); if (guasto && !b.length) throw guasto; return [...a, ...b].sort((x, y) => x.km - y.km).slice(0, 25);
  };
  try { const [v] = await Promise.all([cerca2(), Promise.race([imparati(p), new Promise((r) => setTimeout(r, 2000))])]), l = v.map((x) => ({ ...x, dove: [noto(k, x.p), x.dove].filter(Boolean).join(', ') })).sort((a, b) => { const g = (x) => (x.km ?? dist(p, x.p)) / (1 + .25 * Math.min(persone(k, x.p), 8) + .4 * Math.min(Math.max(mieVisite(x.p) - 1, 0), 3)); return g(a) - g(b); }); finestra(UTILI[k][0], el('div', { className: 'elenco' }, ...l.map(rigaLuogo)), ...(l.length ? [] : [el('p', { className: 'nota', textContent: 'Nessun risultato nei dintorni.' })])); } catch (e) { if (k in CATEGORIE && punti.possibile()) listaPunti(k, p); else finestra(UTILI[k][0], el('p', { className: 'nota', textContent: e.message })); } // senza rete valgono i punti salvati
}
/** I più vicini di una categoria, dagli elenchi salvati a quadrati: quelli già visti ci sono anche senza rete. */
async function listaPunti(k, p) {
  const T = CATEGORIE[k]?.[0] ?? ALTRE[k], qui = () => D.open && D.dataset.pagina === T, d = new Date(); let l = []; finestra(T, el('p', { className: 'nota', textContent: 'Cerco intorno a te…' }));
  if (k === 'iscritti') { await Promise.race([iscritti.porta([p]).catch(() => {}), pausa(5000)]); if (!qui()) return; l = iscritti.tutti().map((x) => ({ k, p: x.p, nome: x.nome, via: x.dove, x: {} })); } else for (const r of [4000, 12000, 40000]) { if (!DI_CASA.includes(k)) await punti.attorno(p, r).catch(() => {}); if (!qui()) return; l = fonti(p, r, [k]); if (l.length > 14) break; }
  l = l.map((x) => [x, dist(p, x.p)]).filter((x) => x[1] < 60000).sort((a, b) => a[1] - b[1]).slice(0, 25);
  finestra(T, el('div', { className: 'elenco' }, ...l.map(([x, m]) => {
    const t = telefono(x), a = x.orari ? strada.aperta({ orari: x.orari }, d) : -1, r = rigaLuogo({ ...luogo(x), dove: [metri(m), x.altro, indirizzo(x)].filter(Boolean).join(', ') }); if (a >= 0) r.insertBefore(el('em', { className: a ? 'aperta' : '', textContent: a ? 'Aperto adesso' : /^Risulta/.test(punti.orari(x.orari)) ? punti.orari(x.orari) : 'Chiuso adesso' }), r.querySelector('span'));
    return t ? el('div', { className: 'salvato' }, r, el('a', { className: 'mini', href: 'tel:' + t.replaceAll(' ', ''), textContent: 'Chiama' })) : r; })),
    ...(l.length ? [] : [el('p', { className: 'nota', textContent: k !== 'iscritti' && navigator.onLine === false && !punti.pronto(p) ? 'Qui servono dati non ancora salvati, e adesso non c’è rete.' : 'Nessun risultato nei dintorni.' })]), ...(k === 'iscritti' || !l.length ? [] : [el('p', { className: 'postilla', textContent: daDoveViene({ k }) })]), ...ritiro(k));
}
/** Da dove viene un punto, detto a chi legge. */
const ELENCHI = { intesa: 'Intesa Sanpaolo', inpost: 'InPost', poste: 'Poste Italiane' }, daDoveViene = (x) => `${ELENCHI[x.k] ? 'Dall’elenco pubblicato da ' + ELENCHI[x.k] : ['ups', 'gls', 'brt'].includes(x.k) ? 'Da Overture Maps e OpenStreetMap' : x.archivio ? 'Da Overture Maps' : x.k === 'aree' ? 'Dall’elenco delle aree di servizio' : 'Da OpenStreetMap'}: potrebbe non essere aggiornato.`;
/** Dei negozi dove GLS e BRT consegnano i pacchi non c'è un elenco libero: si dice, e si manda alla loro pagina. */
const RITIRO = { gls: ['GLS', 'https://gls-group.com/IT/it/trova-sede-glspoint/'], brt: ['BRT', 'https://www.mybrt.it/it/mybrt/parcel-shops/search'] }, ritiro = (k) => RITIRO[k] ? [el('p', { className: 'postilla', textContent: `Di ${RITIRO[k][0]} conosco soprattutto le sedi. I negozi dove ritirare i pacchi li trovi sulla sua pagina.` }), el('a', { className: 'link', target: '_blank', rel: 'noopener', href: RITIRO[k][1], textContent: 'Cerca sul sito di ' + RITIRO[k][0] })] : [];
// locali e distributori scelti dagli iscritti: arrivano dal sito, per zone di un grado
const scelti = new Map();
async function imparati(p) { const z = Math.floor(p[1]) * 100 + Math.floor(p[0]); if (!scelti.has(z)) { scelti.set(z, []); try { const j = await gente.sito('strade', { zone: [z] }); scelti.set(z, j.zone?.[z]?.posti ?? []); } catch { scelti.delete(z); } } }
const persone = (t, p) => { let n = 0; for (const l of scelti.values()) for (const x of l) if (x[0] === t && Math.abs(x[1] - p[1]) < .0006 && Math.abs(x[2] - p[0]) < .0006) n = Math.max(n, x[3]); return n; };
const mieVisite = (p) => luoghi.tutti.filter((v) => !v.x && Math.abs(v.a - p[1]) < .0006 && Math.abs(v.o - p[0]) < .0006).reduce((a, v) => Math.max(a, v.c ?? 1), 0);
const noto = (t, p) => { const n = persone(t, p); return mieVisite(p) >= 3 ? 'ci vai spesso' : n >= 3 ? `scelto da ${n} iscritti` : ''; };
async function listaBenzinai(p, ordine = 'c') {
  await Promise.race([imparati(p), new Promise((r) => setTimeout(r, 2000))]);
  // il consigliato è quello che fa spendere meno per un pieno, contando la strada per arrivarci
  const q = S.carburante, prezzo = (b) => Math.abs(b.prezzi[q]) / 1000, spesa = (b) => { const km = dist(p, b.p) * 1.3 / 1000; return prezzo(b) * (35 + km * .14) + km * .25 - .3 * Math.min(persone('benzinaio', b.p), 8) - .5 * Math.min(Math.max(mieVisite(b.p) - 1, 0), 3); };
  const l = strada.vicini(strada.dati.benzinai, p, ordine === 'v' ? 25000 : 10000, 400).filter((b) => b.prezzi[q] && (ordine !== 'c' || !b.autostrada)); if (ordine === 'e') l.sort((a, b) => prezzo(a) - prezzo(b)); if (ordine === 'c' && l.length) { const m = l.map(prezzo).sort((a, b) => a - b)[l.length >> 1]; l.splice(0, l.length, ...l.filter((b) => prezzo(b) > m * .88).sort((a, b) => spesa(a) - spesa(b))); } // un prezzo troppo sotto la media è quasi sempre un errore di chi l'ha scritto
  const t1 = tab(strada.CARBURANTI, String(q), (k) => { S.carburante = +k; scrivi('carburante', S.carburante); listaBenzinai(p, ordine); intorno(); }), t2 = tab({ c: 'Consigliati', v: 'Vicini', e: 'Economici' }, ordine, (k) => listaBenzinai(p, k)); t2.style.marginTop = '8px'; t1.classList.add('quattro');
  finestra('Benzinai', t1, t2, el('div', { className: 'elenco' }, ...l.slice(0, 20).map((b) => { const r = rigaLuogo({ nome: b.nome, dove: [metri(dist(p, b.p)), b.autostrada ? 'in autostrada' : '', noto('benzinaio', b.p), ...[0, 1, 2, 3].filter((k) => k !== q).map((k) => strada.scritta(b, k))].filter(Boolean).join(', '), p: b.p, tipo: 'benzinaio' }); r.classList.add('prezzo'); r.append(el('strong', {}, strada.euro(b.prezzi[q]), el('small', { textContent: b.prezzi[q] < 0 ? 'servito' : 'del ' + b.giorno }))); return r; })),
    ...(l.length ? [] : [el('p', { className: 'nota', textContent: 'Nessun distributore qui vicino ha comunicato questo prezzo.' })]), el('p', { className: 'postilla', textContent: (ordine === 'c' ? 'In alto chi fa spendere meno per un pieno, contando la strada per arrivarci. ' : '') + 'Prezzi comunicati dai gestori al Ministero delle Imprese, self service dove c’è. Di solito sono quelli di ieri mattina.' }));
}
function listaFarmacie(p, solo = strada.fuoriOrario()) {
  const d = new Date(), l = solo ? strada.vicini(strada.dati.farmacie, p, 40000, 4000).filter((f) => strada.aperta(f, d) === 1).slice(0, 20) : strada.vicini(strada.dati.farmacie, p, 15000, 20);
  finestra('Farmacie', tab({ a: 'Aperte adesso', t: 'Tutte' }, solo ? 'a' : 't', (k) => listaFarmacie(p, k === 'a')), el('div', { className: 'elenco' }, ...l.map((f) => { const r = rigaLuogo({ nome: f.nome, dove: [metri(dist(p, f.p)), f.via].filter(Boolean).join(', '), p: f.p, tipo: 'farmacia' }), s = strada.aperta(f, d); r.insertBefore(el('em', { className: s === 1 ? 'aperta' : '', textContent: strada.detto(f, d) }), r.querySelector('span')); return f.telefono ? el('div', { className: 'salvato' }, r, el('a', { className: 'mini', href: 'tel:' + f.telefono.replaceAll(' ', ''), textContent: 'Chiama' })) : r; })),
    ...(l.length ? [] : [el('p', { className: 'nota', textContent: 'Qui vicino nessuna farmacia ha indicato orari che la danno aperta adesso.' })]), el('p', { className: 'postilla', textContent: 'Orari da OpenStreetMap, scritti da volontari: possono essere sbagliati o vecchi. Prima di andarci di notte telefona, oppure controlla i turni.' }), el('a', { className: 'link', target: '_blank', rel: 'noopener', href: 'https://www.google.com/maps/search/farmacia+di+turno/@' + p[1].toFixed(4) + ',' + p[0].toFixed(4) + ',13z', textContent: 'Controlla i turni di oggi' }));
}
/** Nella scheda: aggiungere il posto all'archivio comune, oppure toglierlo o segnalarlo se c'è già. */
function luogoPerTutti(l) {
  const bott = (t, fai) => el('button', { type: 'button', className: 'link', style: 'margin:0 0 10px', textContent: t, onclick: fai });
  if (l.iscritto) { const mio = iscritti.mio(l.iscritto); return [el('p', { className: 'postilla', style: 'margin:0', textContent: l.dove + '. ' + (mio ? 'Aggiunto da te.' : 'Aggiunto da un iscritto.') }), mio ? bott('Togli dall’archivio', async () => { try { await iscritti.togli({ id: l.iscritto }); segnaIscritti(); $('#itinerari button[aria-label="Chiudi"]').click(); avviso('Tolto: non lo vede più nessuno'); } catch (e) { avviso(e.message); } }) : bott('Segnala un errore', () => segnalaLuogo(l))]; }
  return l.incerto || ['casa', 'lavoro'].includes(l.voce?.t) || iscritti.tutti().some((x) => dist(x.p, l.p) < 60 && somiglia(l.nome, x.nome)) ? [] : [bott('Aggiungi per tutti gli iscritti', () => aggiungiLuogo(l))];
}
function serveAccesso(t) { if (gente.iscritto()) return false; finestra(t, el('p', { className: 'nota', textContent: 'Per farlo serve l’accesso con Google, così ognuno può togliere quello che ha aggiunto.' }), el('button', { type: 'button', className: 'grande', textContent: 'Vai all’accesso', onclick: () => $('#b-profilo').click() })); return true; }
function aggiungiLuogo(l) {
  if (serveAccesso('Aggiungi un luogo')) return; const punto = l.nome === 'Punto sulla mappa' || l.nome === 'La mia posizione', nome = el('input', { type: 'text', value: punto ? '' : l.nome, placeholder: 'Nome del luogo', ariaLabel: 'Nome del luogo', maxLength: 60 }); let tipo = '', scelte;
  const via = el('button', { type: 'button', className: 'grande', style: 'margin-top:14px', textContent: 'Aggiungi per tutti', onclick: async () => { if (nome.value.trim().length < 2) { avviso('Scrivi il nome del luogo'); nome.focus(); return; } if (!tipo) { avviso('Scegli che cos’è'); return; } via.disabled = true; const c = diario.nomeComune(l.p);
    try { const id = await iscritti.aggiungi({ nome: nome.value.trim(), tipo, dove: punto || !l.dove ? c : l.dove.slice(0, 80), p: l.p }); segnaIscritti(); if (!S.mostra.iscritti) { S.mostra.iscritti = true; scrivi('altri', S.mostra); accendi('iscritti'); contaPunti(); } D.close(); avviso('Aggiunto: ora lo trovano tutti'); if (meta === l) { meta = iscritti.trova(id) ?? meta; foglio(); } } catch (e) { via.disabled = false; avviso(e.message); } } });
  scelte = el('div', { className: 'gettoni', style: 'flex-wrap:wrap' }, ...Object.entries(iscritti.TIPI).map(([k, t]) => { const b = el('button', { type: 'button', textContent: t, onclick: () => { tipo = k; for (const x of scelte.children) x.ariaPressed = x === b; } }); b.ariaPressed = false; return b; }));
  finestra('Aggiungi per tutti', el('p', { className: 'nota', textContent: 'Nome, categoria e posizione li vedono tutti, sulla mappa e nella ricerca. Il tuo nome no. Puoi toglierlo quando vuoi.' }), nome, el('h3', { textContent: 'Che cos’è' }), scelte, via, el('p', { className: 'nota', textContent: 'Aggiungi solo posti aperti al pubblico: mai case private o nomi di persone.' }));
}
function segnalaLuogo(l) {
  if (serveAccesso('Segnala un errore')) return; finestra('Che cosa non va?', el('p', { className: 'nota', textContent: l.nome + '. Se lo segnalano in due sparisce dalla mappa.' }), el('div', { className: 'griglia' }, ...Object.entries(iscritti.MOTIVI).map(([k, t]) => el('button', { type: 'button', style: 'min-height:56px', textContent: t, onclick: async () => { try { await iscritti.segnala(l.iscritto, k); D.close(); avviso('Grazie, segnalazione inviata'); await iscritti.porta([l.p], true); segnaIscritti(); } catch (e) { avviso(e.message); } } }))));
}
/** Dal menu: i luoghi che ho aggiunto e come aggiungerne altri. */
async function paginaIscritti() {
  const T = 'Luoghi degli iscritti', testa = () => [el('p', { className: 'nota', textContent: 'Fontane, belvedere, officine, negozi: quello che aggiungi lo trovano tutti sulla mappa e nella ricerca, senza il tuo nome.' }), ...(S.qui ? [el('button', { type: 'button', className: 'grande', textContent: 'Aggiungi il posto dove sei', onclick: () => aggiungiLuogo({ nome: 'La mia posizione', dove: '', p: S.qui }) })] : []), el('p', { className: 'nota', textContent: 'Per un altro posto cercalo, oppure tieni premuto sulla mappa, poi tocca “Aggiungi per tutti gli iscritti”.' })];
  if (!gente.iscritto()) { finestra(T, ...testa()); return; } finestra(T, ...testa(), el('p', { className: 'nota', textContent: 'Carico i tuoi…' })); let l; try { l = await iscritti.miei(); } catch (e) { if (D.dataset.pagina === T) finestra(T, ...testa(), el('p', { className: 'nota', textContent: e.message })); return; } if (!D.open || D.dataset.pagina !== T) return;
  finestra(T, ...testa(), el('h3', { textContent: 'Aggiunti da te' }), ...(l.length ? l.map((x) => { const b = el('button', { type: 'button', className: 'mini', textContent: 'Togli' }); let si = false; b.onclick = async () => { if (!si) { si = true; b.textContent = 'Conferma'; return; } try { await iscritti.togli(x); segnaIscritti(); paginaIscritti(); } catch (e) { avviso(e.message); } }; return el('div', { className: 'voce' }, el('span', {}, el('b', { textContent: x.nome }), el('small', { textContent: x.visto ? [iscritti.TIPI[x.tipo], x.dove].filter(Boolean).join(', ') : 'Nascosto: due persone hanno segnalato un errore' })), b); }) : [el('p', { className: 'nota', textContent: 'Non ne hai ancora aggiunti.' })]));
}
function dettagli(l) { // quello che si sa della destinazione
  const b = l.tipo === 'benzinaio' ? strada.vicini(strada.dati.benzinai, l.p, 60, 1)[0] : null, f = l.tipo === 'farmacia' ? strada.vicini(strada.dati.farmacie, l.p, 40, 1)[0] : null;
  if (b) return [el('div', { className: 'prezzi' }, ...[0, 1, 2, 3].filter((k) => b.prezzi[k]).map((k) => el('span', {}, el('small', { textContent: strada.CARBURANTI[k] + (b.prezzi[k] < 0 ? ' servito' : '') }), el('b', { textContent: strada.euro(b.prezzi[k]) })))), el('p', { className: 'postilla', style: 'margin:0 0 12px', textContent: 'Prezzi comunicati al Ministero il ' + b.giorno })];
  if (f) return [el('p', { className: 'orario' + (strada.aperta(f) === 1 ? ' aperta' : ''), textContent: strada.detto(f) }), el('p', { className: 'postilla', style: 'margin:0 0 12px', textContent: f.turno ? 'Turno pubblicato dal Comune' : (strada.aperta(f) < 0 ? 'Da OpenStreetMap' : 'Orario da OpenStreetMap') + ': di notte telefona prima di andare' }), ...(f.telefono ? [el('a', { className: 'link', href: 'tel:' + f.telefono.replaceAll(' ', ''), textContent: 'Chiama ' + f.telefono })] : [])];
  return luogoPerTutti(l);
}
const accendi = (k) => { if (k !== 'iscritti') altriSimboli(); else for (const i of ['utile-iscritti', 'utile-iscritti-nomi']) if (mappa.getLayer(i)) mappa.setLayoutProperty(i, 'visibility', S.mostra[k] ? 'visible' : 'none'); visteAtt = ''; attorno(); portaIscritti(); };
// --- menu dei punti e scheda di un luogo ---
const chiudiTasto = (f) => el('button', { type: 'button', ariaLabel: 'Chiudi', innerHTML: CROCE, onclick: f });
function apriPunto(che, scelta, ...c) { const f = $('#punto'); box.hidden = true; f.dataset.che = che; f.replaceChildren(...c); f.hidden = false; f.scrollTop = 0; puntoScelto = scelta; evidenzia(); }
function chiudiPunto() { $('#punto').hidden = true; if (puntoScelto) { puntoScelto = null; evidenzia(); } }
function contaPunti() { const n = accese(); $('#b-punti i').textContent = n; $('#b-punti').ariaLabel = `Scegli i punti sulla mappa, ${n === 1 ? 'una categoria accesa' : n + ' categorie accese'}`; }
/** Tutte le categorie in un posto solo. In [elenco] un tocco non accende i simboli: apre i più vicini. */
function menuPunti(elenco = false) {
  const nota = el('p', { className: 'nota', role: 'status', textContent: elenco ? 'Tocca una voce: si apre l’elenco dei più vicini, anche se sulla mappa è spenta.' : 'I simboli vicini si uniscono in uno solo col numero. Si separano avvicinando la mappa.' }), interr = (t, on, f, c) => { const b = el('button', { type: 'button', className: 'leva', onclick: () => { const si = b.getAttribute('aria-checked') !== 'true'; b.setAttribute('aria-checked', si); f(si); } }, el('span', { textContent: t }), el('i')); b.setAttribute('role', 'switch'); b.setAttribute('aria-checked', on); if (c) b.className = c; return b; };
  /** Se una categoria accesa non mostra niente, si dice perché. */
  const spiega = async (k) => { const di = (t) => { nota.textContent = t; }; if (ALTRE[k]) { const l = mappa.getLayer('utile-' + k)?.minzoom; di(S.mostra[k] && mappa.getZoom() < l ? `${ALTRE[k]}: compaiono avvicinando la mappa.` : ''); return; } const n = CATEGORIE[k][0]; if (!PUNTI.on[k]) { di(''); return; } if (mappa.getZoom() < CATEGORIE[k][3]) { di(`${n}: compaiono avvicinando la mappa.`); return; } const c = mappa.getCenter().toArray(), o = daDove(), r = Math.min(20000, larga(.6)); di(''); if (!DI_CASA.includes(k)) await punti.attorno(c, r).catch(() => {}); if (PUNTI.on[k] && !fonti(c, r, [k]).some((x) => dist(x.p, o) < PUNTI.km * 1000)) di(navigator.onLine === false && !punti.pronto(c) ? `${n}: qui servono dati non ancora salvati, e adesso non c’è rete.` : `${n}: nessun punto in questa zona della mappa. Prova “Elenco dei vicini”, qui in alto.`); };
  const tessera = (k) => { const t = ALTRE[k] ?? CATEGORIE[k][0], b = elenco ? el('button', { type: 'button', className: 'tessera cerca-qui', onclick: () => { chiudiPunto(); cercaVicini(k); } }, el('span', { textContent: t })) : interr(t, ALTRE[k] ? S.mostra[k] : PUNTI.on[k], (si) => { if (ALTRE[k]) { S.mostra[k] = si; scrivi('altri', S.mostra); accendi(k); contaPunti(); } else { PUNTI.on[k] = si; salvaPunti(); } spiega(k); }, 'tessera'); b.dataset.k = k; b.insertAdjacentHTML('afterbegin', icona(k, 27)); return b; };
  apriPunto('menu', null, el('div', { className: 'testa' }, el('h2', { textContent: 'Punti sulla mappa' }), chiudiTasto(chiudiPunto)),
    guida ? '' : (() => { const t = tab({ m: 'Sulla mappa', e: 'Elenco dei vicini' }, elenco ? 'e' : 'm', (k) => menuPunti(k === 'e')); t.classList.add('modo'); return t; })(), ...(elenco ? [] : [el('h3', { textContent: 'Mostra fino a' }), (() => { const t = tab(Object.fromEntries(RAGGI.map((r) => ['k' + r, r + ' km'])), 'k' + PUNTI.km, (k) => { PUNTI.km = +k.slice(1); salvaPunti(); for (const b of t.children) b.ariaPressed = b.textContent === PUNTI.km + ' km'; }); return t; })(),
    interr('In viaggio, solo lungo il percorso', PUNTI.strada, (si) => { PUNTI.strada = si; salvaPunti(); altriSimboli(); })]),
    ...Object.entries(GRUPPI).flatMap(([t, l]) => [el('h3', { textContent: t }), el('div', { className: 'tessere' }, ...l.filter((k) => !elenco || !FERMI.includes(k)).map(tessera))]), nota);
}
const lontano = (p) => S.qui ? `a ${metri(dist(S.qui, p))} in linea d’aria` : '', indirizzo = (x) => [(x.via || x.x?.via || '').replaceAll(';', '-'), x.comune || diario.nomeComune(x.p)].filter(Boolean).join(', '), telefono = (x) => x.telefono || x.x?.telefono || '', luogo = (x) => ({ tipo: { benzinai: 'benzinaio', farmacie: 'farmacia' }[x.k] ?? '', nome: x.nome, dove: indirizzo(x), p: x.p });
/** Quello che si sa di un punto: prezzi, orari, prese. Quello che non si sa non si scrive. */
function notizie(x) {
  if (x.k === 'semafori') return [el('p', { className: 'riga-punto', textContent: 'Mostro solo dove si trova. Non so se è verde o rosso.' })];
  if (x.k === 'autovelox') return [el('p', { className: 'riga-punto', textContent: x.limite ? `Limite ${x.limite} km/h` : 'Limite non indicato' })];
  if (x.k === 'benzinai' && x.x?.giorno || x.k === 'farmacie' && x.x?.nome) return dettagli(luogo(x)).filter((n) => n.tagName !== 'A');
  const o = punti.orari(x.orari), a = x.orari ? strada.aperta({ orari: x.orari }) : -1, r = []; if (x.altro) r.push(x.altro); if (o) r.push((a === 1 ? 'Aperto adesso. ' : a === 0 && !/^Risulta/.test(o) ? 'Chiuso adesso. ' : '') + (o === 'Sempre aperto' && a === 1 ? 'Sempre aperto' : o)); if (telefono(x)) r.push('Tel. ' + telefono(x));
  return [...r.map((t) => el('p', { className: 'riga-punto', textContent: t })), ...(x.k === 'ps' || x.k === 'ospedali' ? [el('p', { className: 'riga-punto', textContent: 'In un’emergenza chiama il 112.' })] : []), el('p', { className: 'postilla', textContent: daDoveViene(x) }), ...(/^Sede/.test(x.altro ?? '') ? ritiro(x.k) : [])];
}
function schedaPunto(x, torna) {
  const n = CATEGORIE[x.k][1], t = telefono(x);
  apriPunto('scheda', x, el('div', { className: 'capo' }, el('span', { innerHTML: icona(x.k, 44) }), el('div', {}, el('h2', { textContent: x.nome }), el('small', { textContent: [x.nome === n ? '' : n, lontano(x.p)].filter(Boolean).join(', ').replace(/^a /, 'A ') })), chiudiTasto(torna ?? chiudiPunto)), ...(indirizzo(x) ? [el('p', { className: 'dove-punto', textContent: indirizzo(x) })] : []), ...notizie(x),
    ...(FERMI.includes(x.k) ? [] : [el('button', { type: 'button', className: 'grande', textContent: 'Imposta come destinazione', onclick: () => { chiudiPunto(); vaiA(luogo(x)); } }), el('div', { className: 'due-tasti' }, el('button', { type: 'button', textContent: 'Aggiungi come sosta', onclick: () => aggiungiSosta(luogo(x)) }), ...(t ? [el('a', { href: 'tel:' + t.replaceAll(' ', ''), textContent: 'Chiama' })] : []))]));
}
/** Più luoghi sotto lo stesso simbolo: si sceglie da un elenco, il più vicino per primo. */
function paginaGruppo(g) {
  const o = S.qui ?? mappa.getCenter().toArray(), l = [...g.tutti].sort((a, b) => dist(a.p, o) - dist(b.p, o)), torna = () => paginaGruppo(g);
  apriPunto('gruppo', g.tutti[0], el('div', { className: 'testa' }, el('h2', { textContent: `${l.length} ${CATEGORIE[g.k][0].replace(/^[A-Z](?=[a-z])/, (c) => c.toLowerCase())} qui` }), chiudiTasto(chiudiPunto)), ...l.slice(0, 40).map((x) => el('button', { type: 'button', className: 'riga-gruppo', onclick: () => schedaPunto(x, torna) }, el('span', { innerHTML: icona(g.k, 28) }), el('span', {}, el('b', { textContent: x.nome }), el('small', { textContent: [x.k === 'benzinai' ? strada.scritta(x.x, S.carburante) : '', indirizzo(x)].filter(Boolean).join(', ') })), el('small', { textContent: S.qui ? metri(dist(x.p, S.qui)) : '' }))), ...(l.length > 40 ? [el('p', { className: 'nota', textContent: `Ce ne sono altri ${l.length - 40}: avvicina la mappa.` })] : []));
}
/** Guidando il pannello è piccolo e si chiude da solo. */
function puntoInViaggio(x) {
  if (FERMI.includes(x.k)) { avviso(x.k === 'semafori' ? 'Semaforo: so solo dove si trova, non se è verde o rosso.' : 'Autovelox' + (x.limite ? `, limite ${x.limite} km/h` : '')); return; }
  const d = $('#domanda'), via = () => { d.hidden = true; clearTimeout(domanda.t); puntoScelto = null; evidenzia(); }, n = CATEGORIE[x.k][1], t = telefono(x), fra = x.at > guida.at ? 'tra ' + metri(x.at - guida.at) : 'a ' + metri(dist(x.p, S.qui ?? puntoA(guida.r, guida.at).p)); d.dataset.che = 'punto'; clearTimeout(domanda.t); puntoScelto = x; evidenzia();
  d.replaceChildren(el('b', { textContent: x.nome }), el('p', { className: 'sotto-punto', textContent: [x.nome === n ? '' : n, fra, x.k === 'benzinai' ? strada.scritta(x.x, S.carburante) : x.k === 'farmacie' ? strada.detto(x.x) : ''].filter(Boolean).join(', ') }), el('div', { className: 'pila' }, el('button', { type: 'button', className: 'mini pieno', textContent: 'Aggiungi come sosta', onclick: () => { via(); aggiungiSosta(luogo(x)); } }), el('div', {}, ...(t ? [el('a', { className: 'mini', href: 'tel:' + t.replaceAll(' ', ''), textContent: 'Chiama', onclick: via })] : []), el('button', { type: 'button', className: 'mini', textContent: 'Chiudi', onclick: via })))); d.hidden = false; domanda.t = setTimeout(via, 15000);
}
$('#vicini').append(el('button', { type: 'button', id: 'b-punti', ariaLabel: 'Scegli i punti sulla mappa', innerHTML: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 21.500s7-6.200 7-11.700a7 7 0 0 0-14 0c0 5.500 7 11.700 7 11.700zM12 10v.01"/></svg>Punti<i></i>', onclick: () => menuPunti() }));
/** Preferiti e destinazioni recenti che cominciano come il testo: compaiono dalla prima lettera. */
const miei = (t) => vivi(['casa', 'lavoro', 'preferito', 'recente']).map(daVoce).filter((r) => somiglia(t, [r.nome, r.voce?.n].filter(Boolean).join(' '))).slice(0, 4).map((r) => ({ ...r, voce: null }));
/** Suggerimenti mentre si scrive: rispondono subito i luoghi e le attività salvati sul dispositivo, poi arrivano quelli in rete. */
/** TomTom ha un numero di ricerche al mese: si chiama quando la mano si ferma, non a ogni lettera. [intera]: testo già completo, detto a voce o confermato con Invio. */
async function trova(t, segnale, fai, intera) {
  const p = S.qui ?? mappa.getCenter().toArray(), m = [...miei(t), ...iscritti.cerca(t, p)], k = S.chiaveSito || S.chiave, rete = navigator.onLine !== false; let att = attivita.cerca(t, p), casa = [], tt = [], osm = [];
  const dai = () => { if (!segnale.aborted) fai(unisciLuoghi(m, intreccia(t, tt, att), osm.length || tt.length ? casa.slice(0, 4) : casa, osm)); }; if (att.length) dai();
  if (regioni.attiva()) { casa = await regioni.cerca(t, p).catch(() => []); if (segnale.aborted) return; if (casa.length) dai(); }
  if (t.length < 3) return; let guasto = null;
  const nuove = attivita.porta(t, p).then((si) => { if (si) { att = attivita.cerca(t, p); if (att.length) dai(); } }).catch(console.warn);
  if (rete) await Promise.all([k ? new Promise((si) => setTimeout(si, intera ? 0 : 400)).then(() => segnale.aborted ? [] : cercaTomTom(t, p, segnale, k)).then((l) => { tt = l; if (l.length) dai(); }).catch(() => {}) : null, cerca(t, p, segnale, !!intera && !k).then((l) => { osm = l; if (l.length) dai(); }).catch((e) => { guasto = e; })]);
  await nuove; if (segnale.aborted) return; const l = unisciLuoghi(m, intreccia(t, tt, att), casa, osm); if (!l.length && (guasto || !rete)) throw guasto ?? new Error('niente'); dai();
}
async function digitato(t, intera) { att?.abort(); att = new AbortController(); try { await trova(t, att.signal, mostra, intera); } catch (x) { if (x.name !== 'AbortError') avviso(regioni.attiva() ? 'Niente con questo nome nelle regioni salvate.' : 'Senza internet cerco solo fra quello che è già salvato qui.'); } }
$('#q').oninput = (e) => { clearTimeout(rit); att?.abort(); const t = e.target.value.trim(); if (!t) { iniziale(); return; } mostra(miei(t)); if (t.length < 2) return; rit = setTimeout(digitato, 250, t); };
$('#q').onfocus = (e) => { strada.vietate(); /* serve al primo calcolo: intanto che si scrive arriva */ if (!e.target.value) iniziale(); attivita.scalda(S.qui ?? mappa.getCenter().toArray()); }; $('#q').onkeydown = (e) => { if (e.key !== 'Enter') return; const c = comandi.capisci(e.target.value); if (['cerca', 'niente'].includes(c.az) || box.querySelector('.luogo') && !['vai', 'vicini'].includes(c.az)) { const l = box.querySelector('.luogo'), t = e.target.value.trim(); if (l) l.click(); else if (t.length > 2) { clearTimeout(rit); digitato(t, true); } return; } e.target.value = ''; e.target.blur(); box.hidden = true; esegui(c); }; // anche dettato con la tastiera
document.addEventListener('pointerdown', (e) => { if (!e.target.closest('.cerca')) box.hidden = true; });

// --- auto, moto o a piedi: si vede sempre quale mezzo è in uso ---
let aPiedi = null, nota = '';
const MEZZI = { auto: ['Auto', 'M4 17v-3.500l2.500-6A2 2 0 0 1 8.400 6.200h9.200a2 2 0 0 1 1.900 1.300l2.500 6V20h-3v-2H7v2H4zM4.500 13h17M7.500 15.500h2M16.500 15.500h2'], moto: ['Moto', 'M9.500 18.500a3.700 3.700 0 1 1-7.400 0a3.700 3.700 0 0 1 7.400 0M23.900 18.500a3.700 3.700 0 1 1-7.400 0a3.700 3.700 0 0 1 7.400 0M5.800 18.500l3.700-6h6.500l-3 6H9.500M20.200 18.500l-4-11h-3.200M9.500 12.500L7.500 10H3.500M16 7.500h2.500'], piedi: ['A piedi', 'M16.300 4.300a2.100 2.100 0 1 1-4.200 0a2.100 2.100 0 0 1 4.200 0M13.500 9l-1.300 7M12.200 16l4 2.800 1 5.200M12.200 16l-1.700 4-3.500 4M13.500 9l-4.300 2.200-1 4.300M13.500 9l2.500 4 3.800 1.300'] };
const disegno = (k) => `<svg viewBox="0 0 26 26" aria-hidden="true"><path d="${MEZZI[k][1]}"/></svg>`;
function cambiaMezzo(k) {
  if (S.opz.modo === k) return; S.opz.modo = k; scrivi('opz', S.opz); auto.mezzoCambiato(); cambiaStile(); mezzi(); $('#b-segnala').hidden = !!demo || k === 'piedi';
  if (guida && !demo && S.qui) rifai(S.qui, S.rotta); else if (!guida && meta) vaiA(meta);
}
function mezzi() {
  $('#mezzi').replaceChildren(...(aPiedi ? [el('button', { type: 'button', className: 'prosegui', textContent: 'Prosegui a piedi', onclick: () => { const m = aPiedi; aPiedi = null; cambiaMezzo('piedi'); mezzi(); vaiA(m); } })] : []), ...Object.keys(MEZZI).map((k) => { const on = S.opz.modo === k, n = on && auto.nomeBreve(k), b = el('button', { type: 'button', ariaLabel: MEZZI[k][0] + (n ? `, ${n}: cambia veicolo` : ''), innerHTML: disegno(k), onclick: () => on && n ? auto.paginaVeicoli() : cambiaMezzo(k) }); if (on) b.append(el('span', { textContent: n || MEZZI[k][0] })); b.ariaPressed = on; return b; }));
  const n = auto.nomeBreve(S.opz.modo), b = $('#b-mezzo'); b.innerHTML = disegno(S.opz.modo); if (n) b.append(el('small', { textContent: n })); b.ariaLabel = n ? `Cambia mezzo, adesso ${n}` : 'Cambia mezzo';
}
mezzi(); $('#b-mezzo').onclick = () => { const d = $('#domanda'), via = () => { d.hidden = true; }; clearTimeout(domanda.t); d.replaceChildren(el('b', { textContent: 'Come prosegui?' }), el('div', { className: 'tre' }, ...Object.keys(MEZZI).map((k) => { const b = el('button', { type: 'button', textContent: MEZZI[k][0], onclick: () => { via(); cambiaMezzo(k); } }); b.ariaPressed = S.opz.modo === k; return b; })), ...(auto.nomeBreve(S.opz.modo) ? [el('button', { type: 'button', className: 'mini veicolo', textContent: `${auto.nomeBreve(S.opz.modo)}: cambia veicolo`, onclick: () => { via(); auto.paginaVeicoli(); } })] : [])); d.hidden = false; domanda.t = setTimeout(via, 12000); };

// --- itinerari ---
let sosta = null, finale = null, tratto2 = null, riparte = false; // una fermata lungo il viaggio: in guida [meta] è la sosta e [finale] la destinazione, [tratto2] la strada fra le due
async function vaiA(l) {
  if (guida) { avviso('Per cambiare destinazione termina prima la guida.'); return; }
  daRiprendere = null; visto = null; meta = l; percorsi = []; lista = []; tratto2 = null; giroVie++; chiudiPunto(); segnaTappa(); if (sosta && dist(sosta.p, l.p) < 30) sosta = null;
  if (l.incerto) { // dell'attività si conosce solo il centro della via o del paese
    foglio('Controllo la posizione…'); const x = navigator.onLine === false ? null : await esatta(l, S.chiaveSito || S.chiave).catch(() => null); if (meta !== l || guida) return;
    if (!x) avviso('Posizione indicativa: controlla l’indirizzo quando sei vicino.'); meta = l = x ?? { ...l, incerto: false };
  }
  if (l.nome !== 'Punto sulla mappa' && !['casa', 'lavoro'].includes(l.voce?.t)) { const v = { n: l.nome, d: l.dove ?? '', a: l.p[1], o: l.p[0], t: 'recente', m: Date.now() }; v.c = 1 + (luoghi.tutti.find((x) => !x.x && chiaveVoce(x) === chiaveVoce(v))?.c ?? 0); salva(v); } else if (l.voce?.t) salva({ ...l.voce, c: (l.voce.c ?? 1) + 1, m: Date.now() }); percorsi = []; lista = []; scelto = 0;
  const da = S.partenza?.p ?? S.qui;
  if (!da) { gps(); mappa.flyTo({ center: l.p, zoom: 13, pitch: 0 }); disegna(); foglio('Attendo la tua posizione. Se il dispositivo non la fornisce, scegli tu la partenza.'); return; }
  foglio('Calcolo il percorso…'); disegna();
  const io = ++giroVie, vivo = () => meta === l && !guida && io === giroVie, dirUna = S.vel > 2 && !S.partenza ? S.rotta : -1, x = sosta, k = chiaveT(); tutte = null; lista = []; aMano = null; cercaAltre = mancano = false;
  try {
    const primo = x ? null : (r) => { if (vivo() && !percorsi.length) { tutte = { a: [r] }; fonte = 'offline'; nota = ''; cercaAltre = true; ordina(); inquadra(); } };
    const v = chiuse(2500), reg = regioni.calcolo() ? regioni : null;
    // il servizio dà la strada migliore in mezzo secondo, e le altre in uno o due: si chiedono insieme, e intanto si vede già la prima
    if (!x && k && S.opz.modo !== 'piedi' && !S.opz.panoramiche && navigator.onLine !== false) calcola({ ...S.opz, da, a: l.p, direzione: dirUna, quanti: 0, attesa: 7000, soloTraffico: true }, k, chiuse(700), null).then((s) => { if (!vivo() || pronte) return; tutte = { a: s.rs.slice(0, 1) }; fonte = s.fonte; nota = s.nota; cercaAltre = true; ordina(); inquadra(); if (!strada.pronta()) ricontrolla(l); }, () => {}); // se l'elenco delle strade chiuse sta ancora arrivando non lo aspetta: si ricontrolla dopo, anche se si è già partiti
    let pronte = false, r = await calcola({ ...S.opz, da, a: x ? x.p : l.p, direzione: dirUna, primo }, k, v, reg); if (io === giroVie) cercaAltre = false; if (!vivo()) return;
    if (r.fonte !== 'traffico' && tutte && fonte === 'traffico') { r = { rs: tutte.a, fonte, nota }; mancano = true; } // la prima ha il traffico, le altre no: non si mescolano
    const r2 = x && await calcola({ ...S.opz, da: x.p, a: l.p, direzione: -1 }, k, v, reg); if (!vivo()) return;
    pronte = true; setTimeout(stradeQui, 1500); tutte = { a: r.rs, b: r2?.rs, fonte2: r2?.fonte }; fonte = !r2 || r.fonte === r2.fonte ? r.fonte : 'offline'; nota = [r.nota, r2?.nota].filter(Boolean).join(' '); cercaAltre = false; ordina(); inquadra(true); if (!strada.pronta()) ricontrolla(l);
  } catch (e) { console.warn(e); cercaAltre = false; if (e.message === 'annullato' || !vivo()) return; if (tutte && lista.length) { mancano = true; ordina(); return; } foglio(regioni.attiva() || navigator.onLine === false ? e.message : x ? 'Con questa sosta non trovo un percorso. Prova a toglierla, o a togliere qualche divieto.' : 'Con queste opzioni non trovo un percorso. Prova a togliere qualche divieto.'); }
}
/** Su un telefono che non ha ancora l'elenco delle strade chiuse gli itinerari si mostrano lo stesso, e si ricontrollano appena l'elenco arriva. */
async function ricontrolla(l) {
  const mie = tutte, v = await strada.vietate(), modo = S.opz.modo, chiusa = (r) => v.lungo(r, modo).length > 0; if (!v || modo === 'piedi' || meta !== l) return;
  if (guida) { if (!demo && S.qui && chiusa(guida.r)) rifai(S.qui, S.rotta); } else if (tutte === mie && [...mie.a, ...(mie.b ?? [])].some(chiusa)) vaiA(l);
}
let aMano = null; // l'itinerario toccato da chi guida: resta quello anche quando arrivano altre strade
/** Mette in fila gli itinerari da proporre e ne sceglie uno. */
function ordina() {
  if (!tutte || guida) return; const piedi = S.opz.modo === 'piedi', costo = (a, b) => auto.costo(a, b);
  if (piedi) { const nomi = ['c', 'a', 'b', 'd']; const l = tutte.b ? [{ ...itinerari.somma(tutte.a.find((r) => r.nome === 'Più veloce') ?? tutte.a[0], tutte.b.find((r) => r.nome === 'Più veloce') ?? tutte.b[0]), nome: 'Più veloce' }] : [...tutte.a].sort((a, b) => a.secondi - b.secondi).slice(0, 4); lista = l.map((r, i) => ({ k: nomi[i], nome: r.nome ?? 'Alternativa', anche: '', x: { r, q: 0, curve: 0, ped: 0, senza: false, tot: null, costo: null } })); }
  else lista = itinerari.scegli(tutte.b ? itinerari.coppie(tutte.a, tutte.b, costo) : tutte.a.map((r) => itinerari.voce(r, costo(r))), S.conta);
  if (S.opz.panoramiche && lista.length === 1) lista[0].nome = 'Panoramico';
  scelto = aMano ? lista.findIndex((v) => v.x.r === aMano.x.r || itinerari.uguali(v.x.r, aMano.x.r)) : 0;
  if (scelto < 0) { scelto = lista.findIndex((v) => v.k === aMano.k && v.k !== 'c'); if (scelto < 0) scelto = lista.length < 4 ? lista.length : 3; lista[scelto] = lista.some((v, i) => i !== scelto && v.k === aMano.k) ? { ...aMano, k: 'd', nome: 'La tua scelta', anche: '' } : aMano; }
  percorsi = lista.map((v) => v.x.r.tratti?.[0] ?? v.x.r); secondo(); disegna(); foglio();
}
const secondo = () => { const t = lista[scelto]?.x.r.tratti; tratto2 = t ? { r: t[1], modo: S.opz.modo, fonte: tutte?.fonte2 ?? fonte, nota: '' } : null; };
async function secondoTratto(x, l) { const modo = S.opz.modo, b = await calcola({ ...opzioni(), da: x.p, a: l.p, direzione: -1 }, chiaveT(), await chiuse(), regioni.calcolo() ? regioni : null); return { r: b.rs.reduce((p, q) => q.secondi < p.secondi ? q : p), modo, fonte: b.fonte, nota: b.nota }; }
/** Con una sosta già scelta e nessuna destinazione, si ricorda che cosa manca. */
function segnaTappa() { const t = $('#tappa'); t.hidden = !sosta || !!meta || !!guida; if (!t.hidden) t.replaceChildren(el('span', { textContent: 'Sosta: ' + sosta.nome }), el('button', { type: 'button', ariaLabel: 'Togli la sosta', innerHTML: CROCE, onclick: () => { sosta = null; segnaTappa(); disegna(); } })); }
/** Una fermata a quel posto. Prima di partire si aggiunge al viaggio che si sta scegliendo; in guida ci si va subito, poi si riprende per la destinazione. */
async function aggiungiSosta(l) {
  chiudiPunto(); $('#domanda').hidden = true; const x = { nome: l.nome, dove: l.dove ?? '', p: l.p, tipo: l.tipo ?? '' };
  if (!guida) { sosta = x; if (meta) { vaiA(meta); return; } segnaTappa(); disegna(); avviso(`Sosta a ${x.nome}: ora scegli dove vuoi andare`); return; }
  const arrivo = finale ?? meta; if (dist(arrivo.p, x.p) < 30) { avviso('È già la tua destinazione'); return; }
  if (!await cambiaMeta({ meta: x, finale: arrivo, sosta: x, tratto2: null })) return; avviso(`Sosta aggiunta: ${x.nome}`); parla('Sosta aggiunta.');
  try { const b = await secondoTratto(x, arrivo); if (meta === x && finale === arrivo) { tratto2 = b; disegna(); } } catch (e) { console.warn(e); } // se non riesce adesso, la strada si calcola quando si riparte
}
/** Cambia dove si sta andando senza fermare la guida; se il nuovo percorso non si trova resta tutto com'era. */
async function cambiaMeta(n) {
  const era = { meta, finale, sosta, tratto2 }, vecchio = guida.r, metti = (x) => { ({ meta, finale, sosta, tratto2 } = x); disegna(); }, q = demo ? puntoA(vecchio, guida.at) : { p: S.qui, dir: S.rotta }; metti(n); if (!q.p) return true;
  await rifai(q.p, q.dir); if (guida && guida.r === vecchio && !ricalcolo) { metti(era); avviso('Non trovo la strada adesso: il viaggio resta com’era.'); return false; } return !!guida;
}
async function saltaSosta() { if (finale) if (await cambiaMeta({ meta: finale, finale: null, sosta: null, tratto2: null })) { guida.tappa = false; avviso(`Sosta tolta: si va a ${meta.nome}`); } }
/** Arrivati alla fermata si prosegue da soli verso la destinazione, con la strada già pronta o cercandola adesso. */
function dopoLaSosta(p, rotta) {
  const qui = meta.nome, t = tratto2; meta = finale; finale = sosta = tratto2 = null; avviso(`Sosta a ${qui}. Quando riparti ti guido a ${meta.nome}.`);
  if (t && t.modo === S.opz.modo && passaDa(t.r, p, 400) < 80) { cambia(t.r, t.fonte); return true; } riparte = true; rifai(p, rotta); return false;
}
const mostraArrivo = () => { $('.ora-arrivo>small').textContent = finale ? 'Alla sosta' : 'Arrivo'; const n = $('.ora-arrivo'), si = S.opz.modo !== 'piedi'; n.classList.toggle('tocca', si); if (si) { n.role = 'button'; n.tabIndex = 0; n.title = 'Altri itinerari'; } else { n.role = null; n.tabIndex = -1; n.title = ''; } };
/** Le strade da non fare: quelle della mappa, quelle dette dagli iscritti e le mie. */
async function chiuse(attesa = 9000) { const [v, s] = await Promise.all([Promise.race([strada.vietate(), new Promise((r) => setTimeout(r, attesa, null))]), Promise.race([strada.segnalate(), new Promise((r) => setTimeout(r, 3000, []))])]), l = [...s, ...S.chiuse.map((x) => x.c)]; return divieti(v, l.length ? Vietate.di(l) : null); }
/** Fa stare una zona nella parte libera dello schermo. Lo spazio che la mappa tiene quando segue chi guida va tolto prima: si sommerebbe, e su un telefono non resterebbe posto. */
function abbraccia(b, o) {
  try {
    const d = mappa.getContainer();
    if (o.resta && !mappa.isMoving()) { const q = b.toArray().map((c) => mappa.project(c)), p = o.padding, c = mappa.cameraForBounds(b, { pitch: 0, bearing: 0, padding: p }); if (c && Math.abs(c.zoom - mappa.getZoom()) < .4 && q[0].x >= p.left - 12 && q[1].x <= d.clientWidth - p.right + 12 && q[1].y >= p.top - 12 && q[0].y <= d.clientHeight - p.bottom + (p.bottom < d.clientHeight * .7 ? 12 : 0)) return; } // sui telefoni piccoli sotto non c'è margine: la scheda comincia proprio lì
    mappa.stop(); mappa.jumpTo({ center: mappa.getPitch() < 45 ? mappa.unproject([d.clientWidth / 2, d.clientHeight / 2]) : mappa.getCenter(), padding: { top: 0, bottom: 0, left: 0, right: 0 } }); mappa.fitBounds(b, { pitch: 0, bearing: 0, ...o });
  } catch (e) { console.warn('inquadratura', e); } // un percorso trovato si mostra anche se la mappa non riesce a spostarsi
}
/** [resta]: se le strade ci stanno già tutte la mappa non si muove di nuovo. */
function inquadra(resta) { tocco(); crediti(); const b = new maplibregl.LngLatBounds(); (guida || !lista.length ? [...percorsi, ...(tratto2 ? [tratto2.r] : [])] : lista.flatMap((v) => v.x.r.tratti ?? [v.x.r])).forEach((r) => r.pts.forEach((p) => b.extend(p))); if (!b.isEmpty()) abbraccia(b, { resta, duration: 500, padding: steso.matches ? { left: aSinistra() + 80, top: 40, right: 80, bottom: 24 } : innerWidth > 800 ? { left: 470, top: 60, right: 90, bottom: 60 } : { left: 44, right: 122, top: $('.cerca').offsetHeight ? 112 : 58, bottom: Math.min(innerHeight * .72, $('#itinerari').offsetHeight + 14) } }); etichette(true); }
function scegli(i) { scelto = i; aMano = lista[i] ?? null; secondo(); disegna(); foglio(); etichette(); }
/** Il tempo di ogni strada scritto sulla mappa, dove quella strada è più lontana dalle altre. Si tocca per sceglierla. */
let cartellini = [], attesaCartellini = 0;
function etichette(aspetta) {
  clearTimeout(attesaCartellini); if (aspetta) { for (const c of cartellini) c.remove(); cartellini = []; attesaCartellini = setTimeout(etichette, 650); return; }
  if (mappa.isMoving() && !guida && lista.length > 1) { for (const c of cartellini) c.remove(); cartellini = []; attesaCartellini = setTimeout(etichette, 150); return; } // a mappa ferma, altrimenti finirebbero nel posto sbagliato
  for (const c of cartellini) c.remove(); cartellini = []; if (guida || lista.length < 2 || $('#itinerari').hidden) return;
  const f = $('#itinerari').getBoundingClientRect(), stretto = f.width > innerWidth * .8, giu = stretto ? f.top - 8 : innerHeight - 12, sx = stretto ? 44 : f.right + 44, dx = innerWidth - (stretto ? 158 : 110), su = stretto ? 104 : 44, posti = [];
  const P = lista.map((v) => (v.x.r.tratti ?? [v.x.r]).flatMap((r) => { const k = Math.max(1, Math.round(r.pts.length / 260)); return r.pts.filter((_, i) => i % k === 0).map((p) => ({ p, q: mappa.project(p) })); }).filter(({ q }) => q.x > -50 && q.x < innerWidth + 50 && q.y > -50 && q.y < innerHeight + 50)), C = colori();
  lista.forEach((v, k) => {
    let m = [-1e9, null]; for (const { p, q } of P[k]) for (const sopra of [true, false]) {
      const y = sopra ? q.y - 8 : q.y + 38; if (q.x < sx || q.x > dx || y - 30 < su || y > giu) continue;
      const copre = P.flat().filter((z) => Math.abs(z.q.x - q.x) < 36 && z.q.y > y - 32 && z.q.y < y + 2).length, lontano = Math.min(45, ...P.filter((_, j) => j !== k).flat().map((z) => Math.hypot(z.q.x - q.x, z.q.y - q.y))), voto = lontano - copre * 2 - (posti.some((z) => Math.abs(z.x - q.x) < 78 && Math.abs(z.y - y) < 35) ? 500 : 0); if (voto > m[0]) m = [voto, { p, x: q.x, y, sopra }];
    }
    if (!m[1] || m[0] < -400) return; posti.push(m[1]); const b = el('button', { type: 'button', className: 'cartellino', textContent: tempo(v.x.r.secondi), ariaLabel: `${v.nome}, ${tempo(v.x.r.secondi)}`, onclick: (e) => { e.stopPropagation(); scegli(k); } }); b.style.setProperty('--c', C[v.k]); cartellini.push(new maplibregl.Marker({ element: b, anchor: m[1].sopra ? 'bottom' : 'top', offset: [0, m[1].sopra ? -8 : 8] }).setLngLat(m[1].p).addTo(mappa));
  });
}
const colori = () => itinerari.COLORI[mappa.getStyle()?.metadata?.colori?.scuro ? 'scuro' : 'chiaro'];
const STELLA = 'M10 1.800l2.500 5.300 5.700.7-4.200 4 1.100 5.700L10 14.700l-5.100 2.800 1.100-5.700-4.200-4 5.700-.7z';
const salvatoQui = () => meta && vivi(['casa', 'lavoro', 'preferito']).find((v) => dist([v.o, v.a], meta.p) < 40);
function stella() {
  const gia = salvatoQui(), b = el('button', { type: 'button', ariaLabel: gia ? 'Togli dai preferiti' : 'Salva nei preferiti', innerHTML: `<svg viewBox="0 0 20 20"><path d="${STELLA}" ${gia ? 'fill="currentColor"' : ''}/></svg>` });
  b.onclick = () => { if (gia) { togli(gia); foglio(); avviso('Tolto dai preferiti'); return; } const l = meta, nome = el('input', { type: 'text', value: l.nome, ariaLabel: 'Nome', maxLength: 60 }), fatto = (t) => { salva({ n: nome.value.trim() || l.nome, d: l.dove ?? '', a: l.p[1], o: l.p[0], t, m: Date.now() }); D.close(); foglio(); avviso('Salvato'); }; finestra('Salva questo posto', nome, el('div', { className: 'griglia' }, ...[['preferito', 'Preferito'], ['casa', 'Casa'], ['lavoro', 'Lavoro']].map(([t, x]) => { const q = el('button', { type: 'button', textContent: x, onclick: () => fatto(t) }); q.style.minHeight = '56px'; return q; }))); };
  return b;
}
const CROCE = '<svg viewBox="0 0 20 20"><path d="M4 4l12 12M16 4L4 16"/></svg>';
const panorama = (p) => `https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=${p[1].toFixed(6)},${p[0].toFixed(6)}`;
/** Un itinerario da toccare: nome, tempo, spesa, strada. */
function tessera(v, l, on, fn, ...sotto) {
  const r = v.x.r, più = itinerari.ritardo(l, v), riga = (n, x) => el('span', { className: 'v' }, el('small', { textContent: n }), el('b', { textContent: typeof x === 'string' ? x : x < 100 ? auto.soldi(x) : `${Math.round(x)} €` })), casello = l.some((x) => x.x.ped > 0 || x.x.r.pedaggio), strade = itinerari.inBreve(r);
  // il carburante e il pedaggio sono due spese diverse: si leggono una sotto l'altra, e il totale sta nel confronto
  const b = el('button', { type: 'button', className: 'strada', onclick: fn }, el('span', { className: 'n' }, el('i'), v.nome), el('span', { className: 't' }, el('b', { textContent: tempo(r.secondi) }), el('small', {}, kmVia(r.metri), el('br'), più <= 0 ? 'più veloce' : più < 90 ? 'stesso tempo' : '+' + tempo(più))),
    ...(strade ? [el('small', { className: 'dove', textContent: strade })] : []), ...(v.x.tot != null ? [riga(auto.elettrico(v.x.costo) ? 'Corrente' : 'Carburante', v.x.tot - v.x.ped)] : []), ...(casello ? [riga('Pedaggio', v.x.ped > 0 ? v.x.ped : r.pedaggio ? 'non stimato' : '0 €')] : []), ...sotto.filter(Boolean).map((t) => el('small', { textContent: t })));
  b.ariaPressed = !!on; b.style.setProperty('--c', colori()[v.k]); return b;
}
function foglio(msg) {
  if (guida) return; // un calcolo rimasto indietro non deve coprire la guida
  const f = $('#itinerari'), o = S.opz, cambia = (k, v) => { if (k === 'modo') { cambiaMezzo(v); return; } o[k] = v; scrivi('opz', o); vaiA(meta); };
  const tre = el('div', { className: 'tre' }, ...Object.entries({ auto: 'Auto', moto: 'Moto', piedi: 'A piedi' }).map(([k, t]) => { const n = o.modo === k && auto.nomeBreve(k), b = el('button', { type: 'button', textContent: t, onclick: () => n ? auto.paginaVeicoli() : cambia('modo', k) }); if (n) { b.append(el('small', { textContent: n })); b.className = 'col-nome'; b.ariaLabel = `${t}, ${n}: cambia veicolo`; } b.ariaPressed = o.modo === k; return b; }));
  const gt = (t, on, fn) => { const b = el('button', { type: 'button', textContent: t, onclick: fn }); b.ariaPressed = !!on; return b; };
  const g = el('div', { className: 'gettoni' }, ...(o.modo === 'piedi' ? [] : [gt('Evita caselli', o.caselli, () => cambia('caselli', !o.caselli)), gt('Evita autostrade', o.autostrade, () => cambia('autostrade', !o.autostrade)), gt('Panoramiche', o.panoramiche, () => cambia('panoramiche', !o.panoramiche))]), gt(['Sterrate: evita', 'Sterrate: consenti', 'Sterrate: preferisci'][o.sterrate], o.sterrate, () => cambia('sterrate', (o.sterrate + 1) % 3)), gt('Evita traghetti', o.traghetti, () => cambia('traghetti', !o.traghetti)));
  const chiudi = el('button', { type: 'button', ariaLabel: 'Chiudi', innerHTML: '<svg viewBox="0 0 20 20"><path d="M4 4l12 12M16 4L4 16"/></svg>', onclick: () => { f.hidden = true; S.partenza = null; document.body.classList.remove('con-percorso'); meta = sosta = tratto2 = tutte = null; percorsi = []; lista = []; cercaAltre = false; giroVie++; $('#q').value = ''; disegna(); } });
  const ci = lista.length && !msg, L = lista[scelto], detto = ci ? auto.notaCosto(lista.map((v) => v.x.costo)) : null, sopra = ['benzinaio', 'farmacia'].includes(meta.tipo);
  const nota1 = (t, evidenza) => el('p', { className: 'nota' + (evidenza ? ' evidenza' : ''), textContent: t });
  // tutte le strade subito, una sotto l'altra con Parti; il resto si legge scorrendo
  const tante = lista.length > 1, riquadri = !ci ? [] : [el('div', { className: 'strade', role: 'group', ariaLabel: 'Itinerari' }, ...lista.map((v, i) => tessera(v, lista, i === scelto, () => scegli(i))), ...(cercaAltre ? ['Cerco altre strade…', ''].map((t) => el('div', { className: 'strada vuota' }, el('small', { textContent: t }))) : []))];
  const orari = fonte === 'traffico' ? `Traffico delle ${oraBreve()}, dati TomTom.` : fonte === 'offline' ? 'Calcolato sul dispositivo, con i tempi tipici di quest’ora.' : 'Tempi tipici per quest’ora: il traffico in tempo reale non è disponibile.';
  const note = !ci ? [] : detto?.invito ? [el('button', { type: 'button', className: 'link', textContent: detto.t, onclick: () => auto.paginaVeicoli() }), nota1(orari)] : [nota1((detto ? detto.t + ' ' : '') + orari)];
  const pronto = ci && S.partenza ? [el('button', { type: 'button', className: 'grande', textContent: 'Avvia la simulazione', onclick: () => parti(true) })] : [el('button', { type: 'button', className: 'grande', textContent: 'Parti', onclick: () => parti(false) })];
  f.replaceChildren(el('div', { className: 'testa' }, el('h2', { textContent: meta.nome }), stella(), chiudi), ...(S.partenza ? [el('p', { className: 'nota', style: 'margin:-8px 0 10px', textContent: 'Simulazione da ' + S.partenza.nome })] : []),
    ...(sosta ? [el('div', { className: 'tappa' }, el('span', { textContent: 'Con sosta: ' + sosta.nome }), el('button', { type: 'button', ariaLabel: 'Togli la sosta', innerHTML: CROCE, onclick: () => { sosta = null; vaiA(meta); } }))] : []), ...(sopra ? dettagli(meta) : []), tre,
    ...(msg ? [nota1(msg)] : riquadri), ...(ci && nota ? [nota1(nota, true)] : []), ...(ci && lista.length === 1 && !cercaAltre && o.modo !== 'piedi' && !o.panoramiche ? [nota1(mancano ? 'Le altre strade non sono arrivate: questa è la più veloce adesso.' : 'Qui non ho trovato altre strade che abbiano senso.')] : []),
    ...(ci ? [el('div', { className: 'riga pronti' }, ...pronto, ...((tante || cercaAltre) && o.modo !== 'piedi' ? [el('button', { type: 'button', className: 'grande', textContent: 'Confronta', disabled: !tante, onclick: paginaConfronto })] : []), ...(S.partenza ? [] : [el('button', { type: 'button', className: 'grande', textContent: 'Simula', onclick: () => parti(true) })]))] : []),
    g, ...(ci ? [spiega(L)] : []), ...note,
    ...(ci && gente.stato.io?.accordo && S.condividi && !S.partenza && gente.stato.amici.some((a) => a.mostro) ? [nota1('I tuoi amici vedranno questo viaggio.')] : []), ...(sopra ? [] : dettagli(meta)),
    ...(msg?.startsWith('Calcolo') ? [] : [el('div', { className: 'legami' }, el('button', { type: 'button', className: 'link', textContent: 'Partenza sulla mappa', onclick: () => { sceltaPartenza = true; mappa.getCanvas().style.cursor = 'crosshair'; f.hidden = true; etichette(); avviso('Tocca la mappa nel punto di partenza'); } }), el('a', { className: 'link', href: panorama(meta.p), target: '_blank', rel: 'noopener', textContent: 'Foto dell’arrivo' }))]));
  f.hidden = false; document.body.classList.toggle('con-percorso', !!percorsi.length);
}
const kmVia = (m) => m < 9950 ? (m / 1000).toLocaleString('it-IT', { maximumFractionDigits: 1 }) + ' km' : Math.round(m / 1000).toLocaleString('it-IT') + ' km';
/** Le tre righe sotto i riquadri: quanto costa, com'è la strada, perché è quella consigliata. */
function spiega(v) {
  const { r, q, curve, ped, senza, costo } = v.x, piedi = S.opz.modo === 'piedi', d = el('div', { className: 'spiega' }), riga = (...c) => d.append(el('div', {}, ...c));
  if (!S.partenza) riga(el('b', { textContent: `Arrivo alle ${oraBreve(Date.now() + r.secondi * 1000)}` }));
  const strade = itinerari.strade(r); if (strade.length) riga('Strade: ' + strade.map((x) => `${x.nome} (${kmVia(x.metri)})`).join(', '));
  if (!piedi) riga(el('b', { textContent: r.pedaggio ? ped > 0 ? `Pedaggio circa ${auto.soldi(ped)}` : 'Con pedaggio' : 'Senza pedaggio' }), [senza && ped > 0 ? ', più un tratto che non so stimare' : '', costo?.v ? ', ' + auto.litri(costo) : ''].join(''));
  riga(el('span', { className: 'm', textContent: [q >= .01 ? Math.round(q * 100) + '% autostrada' + (v.k === 'a' && q < .97 ? ', il resto su altre strade' : '') : '', r.ritardo > 60 ? `traffico +${Math.round(r.ritardo / 60)} min` : r.ritardo >= 0 ? 'scorrevole' : '', piedi ? '' : curve > 3 ? curve + ' curve strette' : 'poche curve', r.sterrati > 50 ? metri(r.sterrati) + ' sterrati' : ''].filter(Boolean).join(', ') }));
  const p = v.k === 'c' && !piedi && lista.length > 1 ? itinerari.perche(lista) : null, euro = (x) => auto.soldi(Math.abs(x)), minuti = p && tempo(Math.abs(p.t));
  if (p) riga(p.curve >= 15 && Math.abs(p.t) <= 240 ? `Perché: ${p.curve} curve strette in meno${p.t < -60 ? ` e arrivi ${minuti} prima` : p.t > 60 ? `, con ${minuti} in più` : ', nello stesso tempo'}.` : !p.contro ? 'Perché: è la più veloce, e nessuna costa meno.' : p.t > 60 && p.e > .3 ? `Perché: ${minuti} in più, ma spendi ${euro(p.e)} in meno.` : p.t > 60 ? 'Perché: fra tempo, spesa e curve è il compromesso migliore.' : p.t < -60 ? `Perché: arrivi ${minuti} prima con ${euro(p.e)} in più.` : 'Perché: fra tempo, spesa e curve è il compromesso migliore.');
  return d;
}
/** Tutti i numeri delle strade proposte, e che cosa conta di più per chi guida. */
function paginaConfronto() {
  const C = colori(), t = el('table', { className: 'confronto' }), riga = (nome, f, forte) => { const c = lista.map(f); if (c.every((x) => x === null)) return; t.tBodies[0].append(el('tr', { className: forte ? 'forte' : '' }, el('th', { scope: 'row', textContent: nome }), ...c.map((x) => el('td', { textContent: x ?? '–' })))); }, taglia = (n) => n.replace('Consigliato', 'Consi\u00adgliato').replace('Autostrada', 'Auto\u00adstrada').replace('autostrade', 'auto\u00adstrade').replace('Bilanciato', 'Bilan\u00adciato').replace('Alternativa', 'Alter\u00adnativa').replace('pedaggio', 'pedag\u00adgio');
  t.append(el('thead', {}, el('tr', {}, el('td'), ...lista.map((v) => { const h = el('th', { scope: 'col' }, el('i'), taglia(v.nome)); h.style.setProperty('--c', C[v.k]); return h; }))), el('tbody'));
  riga('Tempo', (v) => tempo(v.x.r.secondi)); riga('In più', (v) => { const x = itinerari.ritardo(lista, v); return x < 30 ? '0' : tempo(x); }); riga('Strada', (v) => kmVia(v.x.r.metri)); riga('Autostrada', (v) => Math.round(v.x.q * 100) + '%');
  riga('Pedaggio', (v) => v.x.r.pedaggio && !(v.x.ped > 0) ? 'sì' : auto.soldi(v.x.ped)); const c = lista.find((v) => v.x.costo?.v)?.x.costo; if (c) { riga(auto.nomeCarburante(c), (v) => v.x.tot != null ? auto.soldi(v.x.tot - v.x.ped) : null); riga('Spesa', (v) => v.x.tot != null ? auto.soldi(v.x.tot) : null, true); }
  riga('Traffico', (v) => v.x.r.ritardo > 60 ? '+' + Math.round(v.x.r.ritardo / 60) + ' min' : v.x.r.ritardo >= 0 ? 'libero' : null); riga('Curve strette', (v) => String(v.x.curve));
  finestra('Confronto', t, el('h3', { textContent: 'Per te conta di più' }), el('div', { className: 'tre' }, ...[['tempo', 'Il tempo'], ['equilibrio', 'Equilibrio'], ['spesa', 'La spesa']].map(([k, n]) => { const b = el('button', { type: 'button', textContent: n, onclick: () => { S.conta = k; scrivi('conta', k); aMano = null; ordina(); etichette(); paginaConfronto(); } }); b.ariaPressed = S.conta === k; return b; })),
    el('p', { className: 'nota', textContent: `Da qui dipende la strada che ti consiglio: adesso un’ora in meno vale ${itinerari.PESI[S.conta] ?? itinerari.PESI.equilibrio} €.` }), el('p', { className: 'nota', textContent: 'Pedaggi, carburante e curve sono stime.' }));
}

// --- traffico: stato leggibile ---
const oraBreve = (t = Date.now()) => new Date(t).toLocaleTimeString('it-IT', { hour: 'numeric', minute: '2-digit' });
async function provaTraffico() { // chiede la velocità misurata adesso sulla strada più vicina
  const k = chiaveT(); if (!k) return S.traffico ? { ok: false, testo: 'Il sito non risponde: riprova fra poco.' } : { ok: false, testo: 'Spento.' };
  const p = S.qui ?? [12.4823, 41.8902]; let x, j = null;
  try { x = await chiediTT('/traffic/services/4/flowSegmentData/relative0/12/json', k, `point=${p[1].toFixed(5)},${p[0].toFixed(5)}&unit=KMPH`); j = await x.json().catch(() => null); } catch { return { ok: false, testo: 'Senza rete il traffico non si aggiorna.' }; }
  const f = j?.flowSegmentData, h = `Controllato alle ${oraBreve()}.`;
  if (x.ok && f?.freeFlowSpeed) return { ok: true, testo: `Funziona. ${S.qui ? 'Sulla strada più vicina a te' : 'In centro a Roma'} ora si va a ${f.currentSpeed} km/h, con strada libera a ${f.freeFlowSpeed}. ${h}` };
  if (x.status === 400) return { ok: true, testo: `Funziona, ma qui vicino non ci sono strade con dati sul traffico. ${h}` };
  return { ok: false, testo: x.status === 403 || x.status === 401 ? 'TomTom non accetta la chiave: va controllata sul sito.' : x.status === 429 ? 'Richieste gratuite di oggi finite: il traffico torna domani.' : `TomTom non risponde (${x.status}). Riprova fra poco.` };
}
function statoTraffico() { const d = el('p', { className: 'stato', textContent: 'Controllo il traffico…' }); provaTraffico().then((r) => { d.textContent = r.testo; d.dataset.ok = r.ok ? 1 : 0; }); return d; }
const interruttoreTraffico = (dopo) => el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: S.traffico, onchange: (e) => { S.traffico = e.target.checked; scrivi('traffico', S.traffico); cambiaStile(); dopo(); } }), 'Traffico in tempo reale');
const legenda = () => el('div', { className: 'legenda' }, ...[['#2bae4b', 'Scorrevole'], ['#f2a01d', 'Rallentato'], ['#d9201a', 'Coda']].map(([c, t]) => el('span', {}, Object.assign(el('i'), { style: 'background:' + c }), t)));

// --- menu, luoghi, statistiche, simulazione ---
const km = (m) => (m < 1e5 ? (m / 1000).toLocaleString('it-IT', { minimumFractionDigits: 1, maximumFractionDigits: 1 }) : Math.round(m / 1000).toLocaleString('it-IT')) + ' km', quante = (c, p) => `${c} città, ${p === 1 ? '1 paese' : p + ' paesi'}`;
const vociMenu = { luoghi: ['Preferiti e destinazioni', 'Preferiti, recenti e ricorrenti', () => paginaLuoghi()], iscritti: ['Luoghi degli iscritti', 'Aggiungi un posto per tutti', () => paginaIscritti()], storico: ['Storico viaggi', '', () => paginaStorico()], stat: ['Statistiche', '', () => paginaStat()], amici: ['Amici e classifica', '', () => $('#b-amici').onclick()], simula: ['Simula un percorso', 'Scegli partenza e arrivo, senza muoverti', () => paginaSimula()], mappe: ['Mappe offline', '', () => paginaMappe()], garage: ['Garage', 'Il mio veicolo, spese e colori', () => $('#b-garage').onclick()], voce: ['Voce della guida', 'Scegli e prova le voci', () => paginaVoci()], stile: ['Aspetto della mappa', 'Stile, notte, traffico e luoghi', () => $('#b-stile').onclick()], altro: ['Impostazioni', 'Traffico, posizione e avvisi', () => $('#b-altro').onclick()] };
$('#b-menu2').onclick = () => $('#b-menu').onclick();
// in orizzontale i tasti che servono di rado si aprono con i tre puntini e si richiudono da soli
const tuttiTasti = (si) => { clearTimeout(tuttiTasti.t); document.body.classList.toggle('tutti', si); $('#b-tasti').setAttribute('aria-expanded', si); if (si) tuttiTasti.t = setTimeout(tuttiTasti, 9000, false); };
$('#b-tasti').onclick = () => { const si = !document.body.classList.contains('tutti'); if (si) $('#domanda').hidden = true; tuttiTasti(si); };
new MutationObserver(() => { if (!$('#domanda').hidden) tuttiTasti(false); }).observe($('#domanda'), { attributes: true, attributeFilter: ['hidden'] });
$('#b-menu').onclick = () => { conto.prepara().catch(() => {}); box.hidden = true; const G = gente.stato, on = G.amici.filter((a) => a.online).length; vociMenu.storico[1] = storico.viaggi.length ? (storico.viaggi.length === 1 ? '1 viaggio' : storico.viaggi.length + ' viaggi') : 'I viaggi di almeno un chilometro'; vociMenu.mappe[1] = regioni.pronte().map((r) => r.nome).join(', ') || 'Per usarla senza internet'; vociMenu.stat[1] = km(diario.somme(true).metri) + ' questo mese'; vociMenu.amici[1] = G.arrivate.length ? 'Hai una richiesta di amicizia' : !gente.iscritto() ? 'Viaggi degli amici sulla mappa' : on === 1 ? '1 amico online' : on + ' amici online'; finestra('Menu', ...(guida && S.opz.modo !== 'piedi' ? [el('div', { className: 'voci', style: 'margin-bottom:8px' }, scheda('Itinerari', 'Le altre strade da qui, con tempo e spesa', false, inViaggio), scheda('Consumi del viaggio', auto.voceMenu(), false, () => auto.paginaConsumi()))] : []), el('button', { type: 'button', className: 'io', onclick: () => { paginaProfilo(); } }, volto(56), el('span', {}, el('b', { textContent: S.conto ? S.profilo.nome || 'Il tuo profilo' : 'Accedi con Google' }), el('small', { textContent: S.conto || 'Facoltativo: amici e preferiti ovunque' }))), el('div', { className: 'voci' }, ...Object.values(vociMenu).map(([t, n, f]) => scheda(t, n, false, f))), firma()); };
/** Chi ha fatto PartiOra, solo in fondo al menu. */
const firma = () => { const n = document.querySelector('meta[name=autore]')?.content ?? ''; return el('footer', { className: 'firma' }, ...(n && n[0] !== '%' ? [el('b', { textContent: n })] : []), el('a', { href: 'https://www.lenotedelfaro.it', target: '_blank', rel: 'noopener', textContent: 'lenotedelfaro.it' })); };
const tab = (v, ora, fai) => el('div', { className: 'tre' }, ...Object.entries(v).map(([k, t]) => { const b = el('button', { type: 'button', textContent: t, onclick: () => fai(k) }); b.ariaPressed = k === ora; return b; }));
function paginaLuoghi(q = vivi(['casa', 'lavoro', 'preferito']).length ? 'p' : 'r') {
  const l = q === 'p' ? vivi(['casa', 'lavoro', 'preferito']) : q === 'r' ? vivi('recente').slice(0, 12) : vivi(['recente', 'casa', 'lavoro']).filter((v) => (v.c ?? 1) >= 3).sort((a, b) => b.c - a.c).slice(0, 12);
  finestra('Preferiti e destinazioni', tab({ p: 'Preferiti', r: 'Recenti', f: 'Ricorrenti' }, q, paginaLuoghi), l.length ? el('div', { className: 'elenco' }, ...l.map((v) => { const r = rigaLuogo({ ...daVoce(v), ...(q === 'f' ? { dove: `${v.c} volte` + (v.d ? ', ' + v.d : '') } : {}) }); r.querySelector('.togli').onclick = () => { togli(v); paginaLuoghi(q); }; return r; })) : el('p', { className: 'nota', textContent: { p: 'Per aggiungere un preferito cerca un posto e tocca la stella. Puoi salvarlo anche come Casa o Lavoro.', r: 'Qui compaiono le ultime destinazioni.', f: 'Qui compaiono i posti in cui vai almeno tre volte.' }[q] }));
}
async function paginaStat(q = 'm', tutti = false) {
  await diario.pronto().catch(() => {}); const s = diario.somme(q === 'm'), c = diario.comuni(), max = c[0]?.metri ?? 1, voce = (t, v, col) => el('div', { className: 'voce' }, col ? Object.assign(el('i'), { style: 'background:' + col }) : '', el('span', { textContent: t }), el('b', { textContent: v })), col = { autostrada: '#00703c', urbane: '#c2570c', extra: '#0b4ea2' };
  const az = el('button', { type: 'button', className: 'link', textContent: 'Azzera il diario' }); let si = false; az.onclick = () => { if (!si) { si = true; az.textContent = S.copia ? 'Tocca di nuovo: si azzera su tutti i tuoi dispositivi' : 'Tocca di nuovo per cancellare tutto'; return; } diario.azzera(); copiaPresto(); paginaStat(q); };
  finestra('Statistiche', tab({ m: 'Questo mese', t: 'Da sempre' }, q, (k) => paginaStat(k, tutti)), el('p', { className: 'grosso', textContent: km(s.metri) }), el('p', { className: 'nota', style: 'margin:0 0 10px', textContent: (s.viaggi === 1 ? '1 viaggio' : s.viaggi + ' viaggi') + `, ${tempo(s.secondi)} al volante` }),
    ...(s.metri ? [el('div', { className: 'barra' }, ...Object.entries(col).map(([k, x]) => Object.assign(el('i'), { style: `background:${x};flex:${s[k] / s.metri}` })))] : []),
    voce('Autostrada', km(s.autostrada), col.autostrada), voce('Strade urbane', km(s.urbane), col.urbane), voce('Strade extraurbane', km(s.extra), col.extra), voce('Velocità media', Math.round(s.media) + ' km/h'), voce('Velocità massima', Math.round(s.massima) + ' km/h'), ...(s.piedi > 100 ? [voce('A piedi', km(s.piedi))] : []),
    el('h3', { textContent: 'Dove sei stato' }), el('p', { className: 'nota', textContent: c.length ? `Hai visitato ${quante(c.filter((x) => x.citta).length, c.filter((x) => !x.citta).length)}. Le città sono i capoluoghi e i comuni sopra i 50.000 abitanti.` : 'I comuni che attraversi compaiono qui.' }),
    ...c.slice(0, tutti ? 400 : 10).map((x) => el('div', { className: 'posto' }, el('div', {}, el('b', { textContent: `${x.nome} (${x.sigla})` }), el('span', { textContent: km(x.metri) + (x.visite > 1 ? `, ${x.visite} volte` : '') })), Object.assign(el('i'), { style: `width:${Math.max(1, x.metri / max * 100)}%` }))),
    ...(c.length > 10 ? [el('button', { type: 'button', className: 'mini', style: 'margin-top:12px', textContent: tutti ? 'Mostra meno' : `Mostra tutti e ${c.length}`, onclick: () => paginaStat(q, !tutti) })] : []),
    el('p', { className: 'nota', textContent: (S.copia ? 'Somma i chilometri fatti con questa pagina aperta e quelli degli altri tuoi dispositivi, dal tuo Google Drive.' : 'Conta i chilometri fatti con questa pagina aperta e resta in questo browser. Il telefono ha un suo diario.') + ' Il tipo di strada è una stima; le simulazioni non contano.' }), ...(c.length || s.metri ? [az] : []));
}
const quando = (t) => { const d = new Date(t * 1000), o = new Date(), g = (x) => x.toDateString(); return (g(d) === g(o) ? 'oggi' : g(d) === g(new Date(o - 864e5)) ? 'ieri' : d.toLocaleDateString('it-IT', { weekday: 'short', day: 'numeric', month: 'short' })) + ', ' + d.toLocaleTimeString('it-IT', { hour: 'numeric', minute: '2-digit' }); }, tratta = (v) => v.da === v.a ? v.a : `${v.da} – ${v.a}`;
/** I viaggi conclusi: i miei, oppure quelli di un amico che li mostra. */
let sincronizzato = 0;
async function paginaStorico(amico = null, quanti = 40, altrui = null, altri = false) {
  const riga = (v) => el('button', { type: 'button', className: 'viaggio', onclick: () => guardaViaggio(v, amico) }, el('i', { innerHTML: disegno(v.m) }), el('span', {}, el('b', { textContent: tratta(v) }), el('small', { textContent: `${quando(v.i)}, ${tempo(v.s)}` })), el('strong', { textContent: km(v.k) }));
  if (amico) { const T = 'Viaggi di ' + amico.nome; if (!altrui) { finestra(T, el('p', { className: 'nota', textContent: 'Carico i viaggi…' })); try { const j = await storico.pagina(amico.id); altrui = j.viaggi; altri = j.altri; } catch (e) { finestra(T, el('p', { className: 'nota', textContent: e.message })); return; } }
    finestra(T, ...(altrui.length ? altrui.map(riga) : [el('p', { className: 'nota', textContent: 'Non ci sono ancora viaggi.' })]), ...(altri ? [el('button', { type: 'button', className: 'mini', textContent: 'Mostra altri', onclick: async () => { try { const j = await storico.pagina(amico.id, altrui.at(-1).i); paginaStorico(amico, 0, [...altrui, ...j.viaggi], j.altri); } catch (e) { avviso(e.message); } } })] : []), el('button', { type: 'button', className: 'link', textContent: 'Torna agli amici', onclick: () => $('#b-amici').onclick() })); return; }
  // all'apertura arrivano i viaggi fatti con gli altri telefoni
  if (storico.dove() && Date.now() - sincronizzato > 20000) { sincronizzato = Date.now(); const n = storico.viaggi.length; storico.sincronizza().then(() => { if (D.open && D.dataset.pagina === 'Storico viaggi' && storico.viaggi.length !== n) paginaStorico(); }).catch(() => {}); }
  const l = storico.viaggi, d = storico.dove(), via = el('button', { type: 'button', className: 'link', textContent: 'Cancella tutti i viaggi' }); let si = false; via.onclick = () => { if (!si) { si = true; via.textContent = S.copia ? 'Tocca di nuovo: si cancellano da tutti i tuoi dispositivi' : 'Tocca di nuovo per cancellarli tutti'; return; } storico.svuota(); paginaStorico(); };
  finestra('Storico viaggi', ...(gente.iscritto() ? [el('h3', { textContent: 'Dove li ritrovi', style: 'margin-top:0' }), tab(S.copia ? { 0: 'Solo io', 2: 'Anche amici' } : { 0: 'Solo qui', 1: 'Miei telefoni', 2: 'Anche amici' }, String(S.copia && d < 2 ? 0 : d), async (x) => { try { await storico.scegli(+x); } catch (e) { avviso(e.message); } paginaStorico(); }), el('p', { className: 'nota', textContent: S.copia && d < 2 ? 'Li ritrovi su ogni tuo dispositivo, dal tuo Google Drive. Nessun altro li vede.' : ['Restano solo su questo dispositivo. Con “Miei telefoni” li ritrovi su ogni telefono dove entri con questo account, compresi quelli già fatti.', 'Li ritrovi su ogni telefono dove entri con questo account. Nessun altro li vede.', 'Li ritrovi su ogni tuo telefono, e gli amici vedono data, comuni, chilometri e percorso. Non vedono la via di partenza e di arrivo, i primi e gli ultimi 200 metri e la velocità massima.'][d] })] : [el('p', { className: 'nota', textContent: S.copia ? 'Li ritrovi su ogni tuo dispositivo, dal tuo Google Drive.' : 'I viaggi restano in questo browser. Se accedi con Google puoi ritrovarli ovunque e mostrarli agli amici.' })]),
    ...(l.length ? [el('p', { className: 'nota', textContent: (l.length === 1 ? '1 viaggio' : l.length + ' viaggi') + ', ' + km(l.reduce((s, v) => s + v.k, 0)) }), ...l.slice(0, quanti).map(riga), ...(l.length > quanti ? [el('button', { type: 'button', className: 'mini', textContent: 'Mostra altri', onclick: () => paginaStorico(null, quanti + 60) })] : []), via] : [el('p', { className: 'nota', textContent: 'Qui compaiono i viaggi di almeno un chilometro, con o senza guida. La pagina deve restare aperta mentre viaggi.' })]));
}
let visto = null;
function guardaViaggio(v, amico) { // un viaggio passato, disegnato sulla mappa
  const p = storico.punti(v); D.close(); visto = p.length > 1 ? p : null; meta = null; percorsi = []; lista = []; cercaAltre = false; giroVie++; disegna(); const f = $('#itinerari'), chiudi = () => { f.hidden = true; visto = null; disegna(); }, X2 = el('button', { type: 'button', ariaLabel: 'Chiudi', innerHTML: '<svg viewBox="0 0 20 20"><path d="M4 4l12 12M16 4L4 16"/></svg>', onclick: chiudi }), via = el('button', { type: 'button', className: 'mini', textContent: 'Elimina' }); let si = false; via.onclick = () => { if (!si) { si = true; via.textContent = 'Conferma: elimina'; return; } storico.togli(v.id); chiudi(); paginaStorico(); };
  f.replaceChildren(el('div', { className: 'testa' }, el('h2', { textContent: tratta(v) }), X2), el('p', { className: 'nota', style: 'margin-top:0', textContent: `${quando(v.i)}, ${tempo(v.s)}, ${km(v.k)}. In media ${Math.round(v.k / Math.max(1, v.s) * 3.6)} km/h${v.x ? `, al massimo ${v.x}` : ''}.` }), ...(amico ? [] : auto.rigaViaggio(v, () => { chiudi(); guardaViaggio(v); })), ...(p.length ? [el('button', { type: 'button', className: 'grande', textContent: 'Torna in questo posto', onclick: () => { visto = null; vaiA({ nome: v.a, dove: v.cb && v.cb !== v.a ? v.cb : '', p: p.at(-1) }); } })] : []), el('div', { className: 'azioni', style: 'margin-top:10px' }, el('button', { type: 'button', className: 'mini', textContent: 'Altri viaggi', onclick: () => { chiudi(); paginaStorico(amico); } }), ...(amico ? [] : [via]))); f.hidden = false;
  if (visto) { const b = new maplibregl.LngLatBounds(); p.forEach((q) => b.extend(q)); abbraccia(b, { duration: 900, padding: steso.matches ? { left: aSinistra() + 80, top: 40, right: 80, bottom: 24 } : innerWidth > 800 ? { left: 470, top: 60, right: 90, bottom: 60 } : { left: 40, right: 80, top: 90, bottom: Math.min(innerHeight * .45, 340) } }); }
}
/** Le regioni da salvare per usare la pagina senza internet. */
async function paginaMappe() {
  const T = 'Mappe offline', nota = (t) => el('p', { className: 'nota', textContent: t }), mb = (b) => Math.max(1, Math.round(b / 1e6)) + ' MB', aperta = () => D.open && D.dataset.pagina === T;
  const file = el('details', {}, el('summary', { textContent: 'Ho già un file .pmtiles' }), sceltaFile());
  if (!regioni.possibile()) { finestra(T, nota(location.protocol === 'file:' ? 'Per salvare le mappe apri PartiOra da lenotedelfaro.it: aperta come file dal computer non può farlo.' : 'Questo browser non può salvare le mappe: aggiornalo, oppure usa Safari o Chrome recenti.'), file); return; }
  const spiega = [nota('Salva la tua regione: mappa, ricerca, percorsi e guida a voce funzionano anche senza internet. Traffico, prezzi e autovelox mobili hanno bisogno della rete.'), ...(IPHONE && !INCASA ? [el('p', { className: 'nota evidenza', textContent: 'Su iPhone fallo dalla schermata Home: in Safari tocca Condividi, poi Aggiungi alla schermata Home, apri PartiOra da quell’icona e scarica da lì. Le mappe salvate dentro Safari dopo una settimana senza uso vengono cancellate.' })] : [])];
  let cat = null, guasto = ''; const elenco = el('div', { className: 'regioni' }, nota('Carico le regioni…')), cura = el('p', { className: 'nota', hidden: true }); finestra(T, ...spiega, elenco, cura, file);
  const protezione = async () => { if (!regioni.pronte().length) { cura.hidden = true; return; } const si = await regioni.protette(); cura.textContent = si ? 'Le mappe salvate sono protette: il dispositivo non le cancella da solo.' : IPHONE && INCASA ? 'Le mappe restano finché tieni l’icona nella schermata Home.' : IPHONE ? 'Qui dentro il browser le mappe non sono protette: usa PartiOra dall’icona nella schermata Home.' : 'Il browser può cancellare le mappe se lo spazio finisce. Per proteggerle installa PartiOra dal menu del browser, oppure aggiungila ai preferiti.'; cura.hidden = false; };
  protezione();
  const righe = () => {
    if (!cat) { elenco.replaceChildren(...regioni.pronte().map((r) => el('div', { className: 'regione' }, el('span', {}, el('b', { textContent: r.nome }), el('small', { textContent: 'Salvata, ' + mb(r.byte) })))), ...(guasto ? [nota(guasto)] : [])); return; }
    const p = S.qui ?? (mappa.getZoom() > 8 ? mappa.getCenter().toArray() : null), qui = (r) => p && regioni.dentro(r, p) ? 1 : 0, sv = (r) => regioni.stato(r.id)?.fatto ? 1 : 0, altrove = mancanti({ zone: leggi('zoneAltre', {}) }, '', 'web', regioni.scaricate()), al = (r) => altrove.includes(r.id) ? 1 : 0, l = [...cat.regioni].sort((a, b) => qui(b) - qui(a) || sv(b) - sv(a) || al(b) - al(a) || a.nome.localeCompare(b.nome));
    elenco.replaceChildren(...l.map((r) => { const s = regioni.stato(r.id), c = regioni.inCorso?.id === r.id ? regioni.inCorso : null, nuova = s?.fatto && s.data < cat.data, b = (t, f, pieno) => el('button', { type: 'button', className: pieno ? 'mini pieno' : 'mini', textContent: t, onclick: f });
      const prendi = async () => { try { await regioni.scarica(r, cat, avanza); await attivita.regione(r.confine).catch(console.warn); await punti.regione(r.confine).catch(console.warn); avviso(`${r.nome} salvata: funziona anche senza internet`); protezione(); copiaPresto(); } catch (e) { if (e.message !== 'fermato') avviso(e.message); } if (aperta()) righe(); }; let conf = false;
      const togli = async (e) => { if (!conf) { conf = true; e.currentTarget.textContent = 'Conferma'; return; } await regioni.togli(r.id).catch(console.warn); copiaPresto(); if (aperta()) righe(); };
      return el('div', { className: 'regione', id: 'reg-' + r.id }, el('span', {}, el('b', { textContent: r.nome }), el('small', { textContent: c ? `${mb(c.fatti)} di ${mb(c.tot)}` : s?.fatto ? nuova ? 'Salvata, ce n’è una più nuova' : 'Salvata, ' + mb(s.byte) : mb(regioni.peso(r, cat)) + (qui(r) ? ', sei qui' : '') + (al(r) ? ', l’avevi su un altro dispositivo' : '') })), ...(c ? [b('Ferma', () => { regioni.ferma(); })] : regioni.inCorso ? [] : s?.fatto ? [...(nuova ? [b('Aggiorna', prendi, true)] : []), b('Elimina', togli)] : [b('Scarica', prendi, !!qui(r))]), ...(c ? [Object.assign(el('i'), { style: `width:${c.fatti / c.tot * 100}%` })] : [])); }));
  };
  const avanza = (c) => { if (!aperta()) return; const d = $('#reg-' + c.id), i = d?.querySelector(':scope > i'); if (!i) { righe(); return; } i.style.width = c.fatti / c.tot * 100 + '%'; d.querySelector('small').textContent = `${mb(c.fatti)} di ${mb(c.tot)}`; };
  try { cat = await regioni.catalogo(); } catch (e) { guasto = e.message; } if (aperta()) righe();
}
function sceltaFile() { const f = el('input', { type: 'file', id: 'f', accept: '.pmtiles', ariaLabel: 'File .pmtiles' }); f.onchange = async () => { const x = f.files[0]; if (!x) return; try { const p = new pmtiles.PMTiles(new pmtiles.FileSource(x)), h = await p.getHeader(); archivio.add(p); offline = p.source.getKey(); await cambiaStile(); mappa.fitBounds([[h.minLon, h.minLat], [h.maxLon, h.maxLat]]); avviso('Mappa caricata'); D.close(); } catch { avviso('Questo file non è una mappa valida.'); } }; return f; }
const PROVA = 'Tra 300 metri, svolta a destra in Via Garibaldi.', zitti = () => { clearTimeout(lettore.t); lettore.ora = null; lettore.coda.length = 0; window.speechSynthesis?.cancel(); pacchetti.zitto(); };
/** Sceglie un pacchetto, oppure la voce del dispositivo se è vuoto. */
async function usaPacchetto(id) { S.vocePiu.pacchetto = id; scrivi('vocePiu', S.vocePiu); zitti(); if (id) await pacchetti.carica(id); }
const caricaVoce = () => { if (S.vocePiu.pacchetto) pacchetti.carica(S.vocePiu.pacchetto).catch(console.warn); };
setTimeout(caricaVoce, 1500); addEventListener('pointerdown', caricaVoce, { once: true });
/** Le voci del dispositivo senza doppioni: Safari elenca due volte la stessa Alice. */
const NOMI_VOCE = { donna: /alice|elsa|isabella|federica|emma|paola|carla|bianca|google/i, uomo: /luca|cosimo|diego|giuseppe|roberto|marcello|rinaldo/i }, pulito = (v) => v.name.replace(/^Microsoft |\s*[-(].*$/g, '') || v.name, chiE = (v) => NOMI_VOCE.donna.test(v.name) ? 'donna' : NOMI_VOCE.uomo.test(v.name) ? 'uomo' : '';
const diverse = () => { const m = new Map(); for (const v of italiane()) if (!m.has(pulito(v))) m.set(pulito(v), v); return [...m.values()]; };
function paginaVoci() {
  const mostra = () => { const p = pacchetti.miei(), l = diverse(), unica = l.length === 1, uso = S.vocePiu.pacchetto, conta = p.find((x) => x.id === 'mia');
    const b = (t, f, pieno) => el('button', { type: 'button', className: pieno ? 'mini pieno' : 'mini', textContent: t, onclick: async (e) => { const q = e.currentTarget; try { await f(q); } catch (x) { avviso(x.message); q.disabled = false; } } });
    const usa = (id) => async () => { await usaPacchetto(id); if (id === 'mia' && conta.frasi < pacchetti.FRASI.length) avviso('Per le frasi che mancano parla la voce del dispositivo'); pronuncia(PROVA); paginaVoci(); };
    const nota2 = (x, n) => { const c = pacchetti.chiParla(x), r = (n ?? '').replace(/^Voce di (uomo|donna)(, )?/, ''); return [c === 'uomo' ? 'Uomo' : c === 'donna' ? 'Donna' : '', r].filter(Boolean).join(', '); };
    const riga = (t, n, ...bt) => el('div', { className: 'regione pacchetto' }, el('span', {}, el('b', { textContent: t }), el('small', { textContent: n })), el('div', { className: 'azioni', style: 'margin:0;flex:none' }, ...bt)); const sicuro = (t, f) => b(t, async (q) => { if (q.dataset.si) await f(); else { q.dataset.si = 1; q.textContent = 'Conferma'; } });
    const extra = el('div', { className: 'regioni' }, ...(unica ? [riga('Voce del telefono', [chiE(l[0]) === 'uomo' ? 'Uomo' : chiE(l[0]) ? 'Donna' : '', 'dice anche i nomi delle vie'].filter(Boolean).join(', '), b(uso ? 'Usa' : 'In uso', async () => { await usaPacchetto(''); pronuncia(PROVA); paginaVoci(); }, !uso))] : []), ...p.filter((x) => x.id !== 'mia').map((x) => riga(x.nome, nota2(x, x.nota) || 'Sul dispositivo', b(uso === x.id ? 'In uso' : 'Usa', usa(x.id), uso === x.id), sicuro('Elimina', async () => { await pacchetti.togli(x.id); if (uso === x.id) await usaPacchetto(''); paginaVoci(); }))), el('p', { className: 'nota', id: 'cat-voci', textContent: 'Cerco le voci da scaricare…' }));
    pacchetti.catalogo().then((c) => { $('#cat-voci')?.replaceWith(...c.filter((x) => !p.some((y) => y.id === x.id)).map((x) => riga(x.nome, nota2(x, x.nota) + ', ' + (x.byte / 1e6).toFixed(1).replace('.', ',') + ' MB', b('Scarica', async (q) => { q.disabled = true; q.textContent = 'Scarico…'; await pacchetti.scarica(x); await usa(x.id)(); }, true)))); }, () => { const q = $('#cat-voci'); if (q) q.textContent = 'Per scaricare altre voci serve internet.'; });
    const reg = (t, k, min, max) => { const i = el('input', { type: 'range', min, max, step: .05, value: S.vocePiu[k], ariaLabel: t, onchange: () => { S.vocePiu[k] = +i.value; scrivi('vocePiu', S.vocePiu); zitti(); pronuncia(PROVA); } }); return el('label', { className: 'regola' }, t, i); }, ora = uso ? null : l.find((v) => v.name === S.vocePiu.nome) ?? l[0];
    const file = el('input', { type: 'file', accept: '.json,application/json', hidden: true, onchange: async () => { try { const x = await pacchetti.importa(file.files[0]); await usa(x.id)(); avviso(`Voce “${x.nome}” aggiunta`); } catch (e) { avviso(e.message); } } });
    return [el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: S.voce, onchange: (e) => { S.voce = e.target.checked; scrivi('voce', S.voce); $('#b-voce').ariaPressed = S.voce; } }), 'Indicazioni a voce'),
      el('h3', { textContent: 'La tua voce' }), conta ? el('div', { className: 'regioni' }, riga(conta.nome, nota2(conta, conta.frasi === pacchetti.FRASI.length ? 'completa' : `${conta.frasi} frasi su ${pacchetti.FRASI.length}`), b(uso === 'mia' ? 'In uso' : 'Usa', usa('mia'), uso === 'mia'), b(conta.frasi === pacchetti.FRASI.length ? 'Rivedi' : 'Continua', () => paginaRegistra())), el('div', { className: 'azioni' }, b('Manda a un amico', async () => { const f = await pacchetti.esporta('mia'); if (navigator.canShare?.({ files: [f] })) await navigator.share({ files: [f], title: 'La mia voce per PartiOra' }).catch(() => {}); else { const a = el('a', { href: URL.createObjectURL(f), download: f.name }); a.click(); setTimeout(() => URL.revokeObjectURL(a.href), 20000); } }), sicuro('Elimina', async () => { await pacchetti.togli('mia'); if (uso === 'mia') await usaPacchetto(''); paginaVoci(); })))
        : el('div', {}, el('p', { className: 'nota', textContent: 'Registri le frasi una alla volta, bastano cinque minuti. Restano su questo dispositivo.' }), el('button', { type: 'button', className: 'grande', textContent: 'Registra la tua voce', onclick: () => paginaRegistra() })),
      el('h3', { textContent: 'Altre voci' }), extra, file, b('Aggiungi una voce da un file', () => file.click()), el('p', { className: 'nota', textContent: 'La tua voce e quelle da scaricare funzionano senza internet, ma non dicono i nomi delle vie.' }),
      ...(unica ? [] : [el('h3', { textContent: 'Voci del dispositivo' }), el('p', { className: 'nota', textContent: l.length ? 'Dicono anche i nomi delle vie. Tocca una voce per ascoltarla e usarla.' : 'Questo browser non ha voci italiane.' }),
      el('div', { className: 'voci' }, ...l.map((v) => scheda(pulito(v), [chiE(v) === 'uomo' ? 'Uomo' : chiE(v) ? 'Donna' : '', pregio(v) >= 4 ? 'Voce naturale' : '', v.localService ? 'funziona senza rete' : 'serve internet'].filter(Boolean).join(', '), v === ora, async () => { S.vocePiu.nome = v.name; await usaPacchetto(''); pronuncia(PROVA); paginaVoci(); })))]), ...(l.length ? [...(unica ? [el('h3', { textContent: 'Come parla la voce del telefono' })] : []), reg('Velocità', 'ritmo', .7, 1.5), reg('Tono', 'tono', .7, 1.3)] : []),
      ...(IPHONE ? [el('p', { className: 'nota', textContent: 'Apple fa usare alle pagine web una sola voce italiana, Alice. Per una voce diversa scarica una di quelle qui sopra o registra la tua.' })] : [])]; };
  finestra('Voce della guida', ...mostra());
}
/** Guida passo passo per registrare la propria voce. */
async function paginaRegistra() {
  const F = pacchetti.FRASI, T = 'La tua voce', mic = new pacchetti.Microfono(), aperta = () => D.open && D.dataset.pagina === T; let di = pacchetti.trova('mia')?.di ?? '', fatte = await pacchetti.registrate('mia'), i = F.findIndex((f) => !fatte.has(f.k)), chi = pacchetti.trova('mia')?.nome ?? '', vivo = true; if (i < 0) i = 0;
  if (!navigator.mediaDevices?.getUserMedia) { finestra(T, el('p', { className: 'nota', textContent: 'Per registrare apri PartiOra da lenotedelfaro.it: qui il microfono non si può usare.' })); return; }
  const chiudi = () => { vivo = false; mic.chiudi(); }; D.addEventListener('close', chiudi, { once: true });
  const inizio = () => { const n = el('input', { type: 'text', value: chi || (S.profilo.nome ?? '').split(' ')[0], maxLength: 30, ariaLabel: 'Nome della voce', placeholder: 'Nome della voce' });
    finestra(T, el('p', { className: 'nota', textContent: 'Come funziona' }), el('ol', { className: 'passi' }, ...['Mettiti in un posto silenzioso, con il telefono a un palmo dalla bocca.', 'Leggi la frase che vedi, con tono normale. Alcune sono pezzi di frase: “Tra”, “cento metri”.', 'Quando smetti di parlare si ferma da solo e te la fa riascoltare.', 'Se va bene vai avanti, altrimenti la rifai. Puoi smettere e continuare un altro giorno.'].map((t) => el('li', { textContent: t }))), el('p', { className: 'nota', textContent: 'Registra la tua voce, o quella di chi è d’accordo.' }), el('label', { className: 'ora' }, 'Come si chiama questa voce', n), el('div', { className: 'azioni' }, ...['donna', 'uomo'].map((k) => { const q = el('button', { type: 'button', className: 'mini', textContent: 'Voce di ' + k, ariaPressed: String(di === k), onclick: () => { di = k; for (const y of q.parentElement.children) { y.ariaPressed = String(y === q); y.classList.toggle('pieno', y === q); } } }); q.classList.toggle('pieno', di === k); return q; })),
      el('button', { type: 'button', className: 'grande', textContent: fatte.size ? 'Continua' : 'Comincia', onclick: async () => { chi = n.value.trim() || 'La mia voce'; pacchetti.segna('mia', { nome: chi, di }); try { await mic.apri(); } catch { avviso('Serve il permesso per il microfono: consentilo dalle impostazioni del browser.'); return; } passo(); } })); };
  const passo = () => { if (!vivo) return; const f = F[i], barra = el('i'), stato = el('p', { className: 'nota', ariaLive: 'polite' }), g = F.filter((x) => x.g === f.g), gia = fatte.has(f.k); mic.livello = (l) => { barra.style.width = Math.min(100, l * 500) + '%'; };
    const rec = el('button', { type: 'button', className: 'grande registra' }), riposa = () => { rec.textContent = fatte.has(f.k) ? 'Rifai' : 'Registra'; rec.classList.remove('va'); rec.onclick = via; }, avanti = el('button', { type: 'button', className: 'mini pieno', textContent: 'Avanti', onclick: () => { const k = F.findIndex((x, n) => n > i && !fatte.has(x.k)); i = k >= 0 ? k : i + 1; if (i >= F.length) fine2(); else passo(); } });
    const via = async () => { pacchetti.zitto(); rec.textContent = 'Parla adesso…'; rec.classList.add('va'); rec.onclick = () => mic.basta(); stato.textContent = 'Si ferma da solo quando smetti di parlare.'; const w = await mic.registra(); if (!vivo) return; if (!w) { stato.textContent = 'Non ti ho sentito bene. Riprova, un po’ più vicino.'; riposa(); return; }
      await pacchetti.salvaFrase('mia', chi, f.k, w, di); fatte.add(f.k); riposa(); avanti.disabled = false; conto.textContent = testo(); stato.textContent = 'Riascoltala…'; await pacchetti.ascolta('mia', f.k); if (vivo) stato.textContent = 'Va bene? Vai avanti, oppure rifalla.'; };
    const testo = () => `${f.g}, ${g.indexOf(f) + 1} di ${g.length}. In tutto ${fatte.size} su ${F.length}.`, conto = el('p', { className: 'nota', textContent: testo() }); riposa(); avanti.disabled = !gia; if (gia) stato.textContent = 'Già registrata.'; else if (!f.b) stato.textContent = 'Questa è facoltativa: serve di rado.';
    finestra(T, conto, el('div', { className: 'progresso' }, el('i', { style: `width:${fatte.size / F.length * 100}%` })), el('p', { className: 'frase', textContent: f.t }), el('div', { className: 'livello' }, barra), stato, rec, el('div', { className: 'azioni' }, ...(i ? [el('button', { type: 'button', className: 'mini', textContent: 'Indietro', onclick: () => { i--; passo(); } })] : []), ...(gia ? [el('button', { type: 'button', className: 'mini', textContent: 'Ascolta', onclick: () => pacchetti.ascolta('mia', f.k) })] : []), el('button', { type: 'button', className: 'mini', textContent: 'Salta', onclick: () => { i++; if (i >= F.length) fine2(); else passo(); } }), avanti, el('button', { type: 'button', className: 'mini', textContent: 'Finisci dopo', onclick: () => fine2() })));
    if (!vivo && aperta()) vivo = true; };
  const fine2 = async () => { chiudi(); if (!fatte.size) { paginaVoci(); return; } await usaPacchetto('mia'); pronuncia(PROVA); paginaVoci(); avviso(fatte.size === F.length ? 'La tua voce è pronta e in uso' : `Hai registrato ${fatte.size} frasi: per le altre parla la voce del dispositivo`); };
  inizio();
}
function paginaSimula() {
  let da = null, a = null; const campo = (t, vuoto, scegli) => { const i = el('input', { type: 'text', placeholder: vuoto, ariaLabel: t, autocomplete: 'off' }), o = el('div', { className: 'elenco', style: 'margin:0' }); let n = 0, ab = null;
    const mostra2 = (l) => o.replaceChildren(...l.map((x) => { const b = rigaLuogo({ ...x, voce: null }); b.onclick = () => { scegli(x); i.value = x.nome; o.replaceChildren(); }; return b; }));
    i.oninput = () => { scegli(null); clearTimeout(n); ab?.abort(); const q = i.value.trim(); mostra2(q ? miei(q) : []); if (q.length < 2) return; n = setTimeout(async () => { ab = new AbortController(); try { await trova(q, ab.signal, (l) => mostra2(l.slice(0, 6))); } catch (e) { if (e.name !== 'AbortError') avviso('Per cercare serve internet.'); } }, 250); };
    i.onfocus = () => { if (!i.value) mostra2(vivi(['casa', 'lavoro', 'preferito', 'recente']).slice(0, 5).map(daVoce)); }; return [el('h3', { textContent: t, onclick: () => i.focus() }), i, o]; };
  finestra('Simula un percorso', el('p', { className: 'nota', textContent: 'Calcola tempi, chilometri e pedaggi di un viaggio e guardalo in 3D prima di partire. Non entra nelle statistiche.' }), ...campo('Partenza', S.qui ? 'La mia posizione' : 'Cerca un posto', (x) => { da = x; }), ...campo('Arrivo', 'Cerca un posto', (x) => { a = x; }), el('button', { type: 'button', className: 'grande', textContent: 'Calcola il percorso', onclick: () => { if (!a) { avviso('Scegli l’arrivo dall’elenco'); return; } if (!da && !S.qui) { avviso('Scegli anche la partenza'); return; } S.partenza = da ?? { nome: 'qui', p: S.qui }; D.close(); vaiA(a); } }));
}
const volte = () => $('#volte').replaceChildren(...[[1, 'Velocità reale'], [5, '5 volte'], [20, '20 volte']].map(([n, t]) => { const b = el('button', { type: 'button', textContent: t, onclick: () => { S.volte = n; volte(); } }); b.ariaPressed = S.volte === n; return b; })); volte();
const mieiKm = () => { const m = diario.somme(true, true), t = diario.somme(false, true), c = diario.comuni(true); return { disp: diario.dispositivo(), mese: diario.mese(), m_mese: Math.round(m.metri), m_tot: Math.round(t.metri), citta: c.filter((x) => x.citta).length, paesi: c.filter((x) => !x.citta).length }; };
let mandati = ''; // gli stessi numeri non si rimandano
async function inviaKm(sempre) { if (!gente.iscritto() || gente.diProva() || !gente.stato.io?.gara) return; try { await diario.pronto(); const d = mieiKm(), f = gente.stato.io.codice + JSON.stringify(d); if (f === mandati && !sempre) return; if ((await gente.sito('km', d)).ok) mandati = f; } catch { /* alla prossima */ } }
// chi chiude la pagina o passa a un'altra app senza premere Ferma non deve perdere i chilometri appena fatti
const salvaKm = () => { diario.salva(); if (demo || !gente.iscritto() || gente.diProva() || !gente.stato.io?.gara) return; const d = mieiKm(); if (d.m_tot && gente.stato.io.codice + JSON.stringify(d) !== mandati) navigator.sendBeacon?.(window.SITO ?? 'api.php', JSON.stringify({ azione: 'km', chiave: gente.chiaveOra(), ...d })); }; // non si sa se è arrivato: alla prossima si rimanda
addEventListener('pagehide', salvaKm); document.addEventListener('visibilitychange', () => { if (document.hidden) salvaKm(); });
try { delete localStorage['nav.chiaveTraffico']; } catch { /* memoria non disponibile */ } // fino alla 2.3 la chiave del traffico restava qui
strada.carica((n) => { if (n === 'strada') C.r = null; intorno(); }); setTimeout(strada.prepara, 2500);
diario.pronto().catch(() => {}); provaFinita(); setTimeout(() => { provaFinita(); if (S.conto && S.conto !== DI_PROVA && !leggi('datiDi', '')) scrivi('datiDi', S.conto); }); mostraVolto(); $('#b-profilo').onclick = paginaProfilo;
/** Vero se sta per aprirsi una versione più nuova della pagina. */
const cambioPagina = location.protocol === 'https:' || window.SITO ? gente.sito('base', { tt: 1 }).then((b) => {
  const mia = +(document.querySelector('meta[name=versione]')?.content ?? 0), v = new URLSearchParams(location.search); // il browser può tenere una copia vecchia della pagina
  if (mia && b.pagina > mia && navigator.serviceWorker?.controller) novita.controlla(); else if (mia && b.pagina > mia && !guida) { if (v.get('v') !== String(b.pagina)) { v.set('v', b.pagina); if (invito) v.set('amico', invito); location.replace(location.pathname + '?' + v); return true; } avviso('C’è una versione nuova: chiudi questa scheda e riaprila.'); }
  provaAccesa = b.prova !== false;
  const k = b.traffico !== undefined ? b.traffico ? 'sito' : '' : b.tomtom ?? S.chiaveSito; // 'sito': il traffico lo chiede il sito con la sua chiave, che qui non arriva. Un api.php di prima la mandava ancora
  if (k !== S.chiaveSito) { S.chiaveSito = k; scrivi('trafficoSito', k === 'sito' ? k : ''); cambiaStile(); } return false; }).catch(() => false) : Promise.resolve(false);
addEventListener('offline', () => avviso(guida && S.qui && regioni.copre(S.qui) ? 'Senza rete: la guida e il ricalcolo continuano' : regioni.attiva() ? 'Senza rete: uso le regioni salvate' : 'Senza rete. Per navigare lo stesso salva la tua regione da Mappe offline, quando torna.'));
regioni.quandoCambiano(() => cambiaStile()); regioni.controlla().then((via) => { if (via) avviso('Il browser ha cancellato una regione salvata: scaricala di nuovo da Mappe offline.'); }).catch(console.warn); setInterval(storico.controlla, 30000);
// chi ha salvato una regione trova anche i suoi punti senza rete; si guarda se ce ne sono di nuovi una volta per apertura
setTimeout(async () => { if (navigator.onLine !== false) for (const r of regioni.pronte()) if (r.confine) await punti.regione(r.confine).catch(console.warn); }, 25000);
 storico.quandoCambia(copiaPresto); storico.conosci(() => vivi(['casa', 'lavoro', 'preferito']).map(daVoce)); addEventListener('online', () => avviso('Rete tornata'));

// --- amici ---
function disegnaAmici() {
  const f = []; for (const a of gente.stato.amici) if (a.viaggio) { const v = a.viaggio; f.push({ type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: decode(v.percorso) } }, { type: 'Feature', properties: { nome: a.nome }, geometry: { type: 'Point', coordinates: gente.adesso(v) } }); }
  mappa.getSource('amici')?.setData({ type: 'FeatureCollection', features: gente.iscritto() ? f : [] });
  $('#b-menu').dataset.n = gente.stato.arrivate.length || '';
}
// invito ricevuto con un link: si accetta dopo l'accesso
const invito = new URLSearchParams(location.search).get('amico')?.toUpperCase();
if (/^([A-Z0-9]{8}|[A-Z0-9]{12})$/.test(invito ?? '')) { history.replaceState(null, '', location.pathname); setTimeout(async () => {
  conto.prepara().catch(() => {}); if (gente.iscritto() && !gente.stato.io) await gente.aggiorna().catch(() => {}); const subito = invito.length === 12; let chi = null; if (subito) try { chi = await gente.sito('chi_invita', { codice: invito }); } catch (e) { finestra('Invito', el('p', { className: 'nota', textContent: e.message })); return; }
  finestra(chi ? chi.nome + ' ti invita' : 'Hai ricevuto un invito', el('p', { className: 'nota', textContent: subito ? 'Diventate amici subito e vedete sulla mappa i viaggi l’uno dell’altro.' : 'Un amico vuole condividere i viaggi con te. Diventate amici quando anche lui conferma.' }), ...(gente.stato.io?.scelte ? [] : [scelteUI()]), el('button', { type: 'button', className: 'grande' + (gente.iscritto() ? '' : ' google'), textContent: gente.iscritto() ? 'Diventa amico' : 'Accedi con Google e diventa amico', onclick: async () => {
    try { if (!gente.iscritto()) await accedi(true); else if (!gente.stato.io?.accordo || !gente.stato.io.scelte) await gente.sito('preferenze', SI()); if (!gente.iscritto()) return; const x = await gente.sito(subito ? 'accetta' : 'invita', subito ? { codice: invito } : { chi: invito }); D.close(); avviso(subito ? `Ora tu e ${x.nome} siete amici` : 'Fatto: sarete amici appena conferma'); vediAmici(); } catch (e) { avviso(e.message); } } }), condizioni('Continuando ' + PATTO)); }, 1200); }
/** Chi si era iscritto prima della 2.0: foto e classifica si riscelgono una per una, una volta sola. */
function chiediScelte() {
  scrivi('chiesteScelte', Date.now()); finestra('Rivedi che cosa mostri', el('p', { className: 'nota', textContent: 'Prima un solo sì accendeva tutto. Ora foto e classifica si scelgono separatamente: accendi solo quello che vuoi mostrare. Il resto non cambia.' }), scelteUI(), el('button', { type: 'button', className: 'grande', style: 'margin-top:12px', textContent: 'Salva', onclick: async () => { try { const { accordo, ...x } = SI(); const r = await gente.sito('preferenze', x); await gente.aggiorna(); if (x.gara) inviaKm(true); D.close(); avviso(r.serve ? 'Scelte salvate. Per la foto esci e rientra con Google dal tuo profilo.' : 'Scelte salvate'); } catch (e) { avviso(e.message); } } }), condizioni('Puoi cambiare idea dalla pagina Amici e classifica.'));
}
/** Richiesta appena arrivata: si risponde da qui, senza cercare la pagina giusta. */
function richiesta(a) {
  scrivi('richiesteViste', [...leggi('richiesteViste', []), a.id].slice(-200)); const rispondi = (si, t) => async () => { try { await gente.sito('rispondi', { id: a.id, si }); D.close(); avviso(t); await vediAmici(); } catch (e) { avviso(e.message); } };
  finestra('Nuova richiesta', el('div', { className: 'chi', style: 'margin:6px 0 2px' }, faccia(a.nome, a.foto, 56), el('div', {}, el('b', { textContent: a.nome, style: 'font-size:20px' }), el('small', { className: 'nota', textContent: 'vuole diventare tuo amico' }))), el('button', { type: 'button', className: 'grande', textContent: 'Accetta', onclick: rispondi(1, `Ora tu e ${a.nome} siete amici`) }), el('div', { className: 'azioni' }, el('button', { type: 'button', className: 'mini', textContent: 'Rifiuta', onclick: rispondi(0, 'Richiesta rifiutata') }), el('button', { type: 'button', className: 'mini', textContent: 'Decido dopo', onclick: () => D.close() })), condizioni('Accettando, vedrete a vicenda i percorsi dei vostri viaggi.'));
}
let allineato = false; async function vediAmici() { if (!gente.iscritto() || document.hidden) return; try { await gente.aggiorna(); disegnaAmici(); const libera = !D.open && !guida && !meta, nuova = gente.stato.arrivate.find((a) => !leggi('richiesteViste', []).includes(a.id)); if (libera && nuova) richiesta(nuova); else if (libera && gente.stato.io && !gente.stato.io.accordo && !leggi('chiestoAccordo', 0)) chiediAccordo(); else if (libera && gente.stato.io?.accordo && gente.stato.io.scelte === false && Date.now() - leggi('chiesteScelte', 0) > 3 * 864e5) chiediScelte(); else if (libera && S.copia === null && conto.dentro()) chiediCopia(); if (!allineato) { allineato = true; inviaKm(); storico.sincronizza().catch(() => { allineato = false; }); } } catch { if (!gente.iscritto()) avviso('Il tuo accesso è scaduto: entra di nuovo con Google dal menu'); } }
setInterval(vediAmici, 25000);
// chi ha un amico in viaggio sulla mappa ne chiede la posizione ogni cinque secondi; in mezzo il puntino avanza da solo
let seguo = false; setInterval(async () => { if (seguo || document.hidden || !gente.iscritto() || !gente.inViaggio()) return; seguo = true; try { if (await gente.segui()) await vediAmici(); } catch { /* si riprova fra poco */ } seguo = false; }, 5000);
setInterval(() => { if (!document.hidden && gente.inViaggio()) disegnaAmici(); }, 1000);
 document.addEventListener('visibilitychange', vediAmici); vediAmici();
let condiviso = 0, guardato = true; // quando è stata inviata l'ultima posizione, e se un amico la sta guardando
async function mostraViaggio(s, p) {
  if (!S.condividi || !gente.iscritto() || !gente.stato.io?.accordo || demo) return; const t = Date.now(), dati = { lon: p[0], lat: p[1], dir: s.dir, secondi: s.secondi, metri: s.resta, vel: Math.round((S.vel || 0) * 10) / 10 };
  if (!condiviso || condiviso === -1) { condiviso = t; const r = percorsi[scelto]; try { await gente.sito('viaggio', { ...dati, meta: (finale ?? meta).nome, mlat: (finale ?? meta).p[1], mlon: (finale ?? meta).p[0], modo: S.opz.modo, percorso: gente.comprimi(r.pts) }); } catch (e) { condiviso = 0; console.warn(e); } } else if (t - condiviso > (guardato ? 4500 : 15000)) { condiviso = t; gente.sito('posizione', dati).then((x) => { guardato = x.guarda ?? false; }).catch(() => {}); }
}
function smettiDiMostrare() { if (condiviso) { condiviso = 0; gente.sito('fine').catch(() => {}); } }
addEventListener('pagehide', () => { if (condiviso) navigator.sendBeacon?.(window.SITO ?? 'api.php', JSON.stringify({ azione: 'fine', chiave: gente.chiaveOra() })); });
function volto(px) { const f = S.profilo.foto, d = el('span', { className: 'volto', style: `width:${px}px;height:${px}px;font-size:${px * .45}px` }); const lettera = () => { d.textContent = (S.profilo.nome || S.conto || '').slice(0, 1).toUpperCase(); if (!d.textContent) d.innerHTML = '<svg viewBox="0 0 26 26" aria-hidden="true"><circle cx="13" cy="10" r="4"/><path d="M5 23c0-5 3.500-7.500 8-7.500s8 2.500 8 7.500"/></svg>'; }; if (S.conto && f) d.append(el('img', { src: f, alt: '', referrerPolicy: 'no-referrer', onerror: lettera })); else lettera(); return d; }
function mostraVolto() { $('#b-profilo').replaceChildren(volto(38)); $('#b-profilo').ariaLabel = S.conto ? 'Il tuo profilo' : 'Accedi con Google'; }
const DI_PROVA = 'Account di prova'; let provaAccesa = true; // il sito dice se l'accesso di prova è spento
/** L'accesso di prova è stato spento dal sito: questo dispositivo torna come prima di entrare. */
function provaFinita() { if (S.conto === DI_PROVA && !gente.iscritto()) { S.conto = ''; S.profilo = { nome: '', foto: '' }; scrivi('conto', ''); scrivi('profilo', S.profilo); mostraVolto(); } }
const linkProva = () => provaAccesa ? [el('button', { type: 'button', className: 'link', textContent: 'Accesso di prova (test account)', onclick: paginaProva })] : [];
/** Nome utente e password per chi controlla l'app prima di pubblicarla: niente Google, niente Drive, solo dati inventati. */
function paginaProva() {
  const campo = (t, x) => { const i = el('input', { type: 'text', autocapitalize: 'off', spellcheck: false, ...x }); return [el('label', { className: 'prova' }, t, i), i]; }, [u, nome] = campo('Nome utente (username)', { autocomplete: 'username' }), [p, parola] = campo('Password', { type: 'password', autocomplete: 'current-password' });
  const b = el('button', { type: 'submit', className: 'grande', style: 'margin-top:14px', textContent: 'Entra (sign in)' });
  finestra('Accesso di prova', el('p', { className: 'nota', textContent: 'Solo per chi controlla l’app. Amici, classifica e viaggi sono inventati.' }), el('form', { onsubmit: async (e) => { e.preventDefault(); b.disabled = true;
    try { await gente.entraProva(nome.value.trim(), parola.value.trim()); conto.esci(); S.conto = DI_PROVA; S.profilo = { nome: DI_PROVA, foto: '' }; scrivi('conto', S.conto); scrivi('profilo', S.profilo); scrivi('suDrive', {}); mostraVolto(); await gente.aggiorna(); disegnaAmici(); avviso('Accesso di prova eseguito'); $('#b-amici').onclick(); } catch (x) { avviso(x.message); } finally { b.disabled = false; } } }, u, p, b));
}
const sicuro = (t, ancora, fai) => { let si = false; const b = el('button', { type: 'button', className: 'mini', style: 'margin-top:10px', textContent: t, onclick: () => { if (si) { fai(); return; } si = true; b.textContent = ancora; } }); return b; };
// --- uscire dall'account: quello che c'è su questo dispositivo si toglie o si lascia, lo sceglie la persona. Da Drive non si cancella niente ---
const stradaQui = () => diario.somme(false).metri, ciSonoDati = () => luoghi.tutti.some((v) => !v.x) || storico.viaggi.length > 0 || stradaQui() > 0 || auto.quanti3().some(Boolean);
const quanteCose = () => { const v = storico.viaggi.length, a = auto.quanti3()[0], p = quantiLuoghi(), m = stradaQui(), c = [v && (v === 1 ? 'un viaggio' : v + ' viaggi'), m > 0 && km(m) + ' di statistiche', a && (a === 1 ? 'un veicolo con le sue spese' : a + ' veicoli con le loro spese'), p[0] + p[1] && 'preferiti e destinazioni'].filter(Boolean); return c.length > 1 ? c.slice(0, -1).join(', ') + ' e ' + c.at(-1) : c[0] ?? ''; };
function togliDati() {
  clearTimeout(att2); clearTimeout(disco.attesa); auto.dimentica(); storico.dimentica(); diario.dimentica(); luoghi.tutti = []; scrivi('luoghi', []); S.copia = null; daRiprendere = null; mandati = ''; copia = null;
  for (const k of ['recenti', 'copia', 'suDrive', 'zoneAltre', 'riprendi', 'datiDi', 'richiesteViste', 'chiestoAccordo', 'chiesteScelte']) try { delete localStorage['nav.' + k]; } catch { /* memoria non disponibile */ }
}
async function esciDavvero(togli) {
  smettiDiMostrare(); if (togli) await inviaKm(); conto.esci(); if (togli) togliDati(); await gente.esci(); allineato = false; scrivi('suDrive', {}); S.conto = ''; S.profilo = { nome: '', foto: '' }; scrivi('conto', ''); scrivi('profilo', S.profilo);
  mostraVolto(); disegnaAmici(); box.hidden = true; D.close(); avviso(togli ? 'Uscito: qui non restano i tuoi dati' : 'Uscito: i dati restano su questo dispositivo');
}
/** Vero solo se tutto quello che c'è qui è appena stato scritto nel Drive dello stesso account. */
async function tuttoSuDrive() {
  if (!conto.dentro()) { const chi = await conto.entra(S.conto); if (chi.email !== S.conto) { conto.esci(); throw new Error('Hai scelto un altro account Google.'); } }
  while (disco.ora) await new Promise((r) => setTimeout(r, 200)); if (!await sincronizza(true, true)) throw new Error('Google Drive non risponde.');
}
function paginaEsci() {
  if (guida) { avviso('Ferma la guida, poi esci'); return; } if (!ciSonoDati()) { esciDavvero(false); return; } const prova = gente.diProva(); if (!prova) conto.prepara().catch(() => {});
  const via = el('button', { type: 'button', className: 'grande', textContent: 'Esci e togli i dati da qui', onclick: async () => {
    if (prova) { soloQui('Questi dati non sono in un account: sono solo su questo dispositivo.'); return; } via.disabled = true; via.textContent = 'Controllo su Google Drive…';
    try { await storico.arrivato(null); await tuttoSuDrive(); } catch (e) { soloQui(`Non riesco a controllare che i dati siano nel tuo Google Drive. ${e.message}`, paginaEsci); return; }
    if (!S.copia && (storico.viaggi.length || stradaQui() > 0)) soloQui('Viaggi e statistiche non sono nel tuo Google Drive. Preferiti, veicoli e spese invece ci sono.', null, true); else await esciDavvero(true); } });
  finestra('Esci dall’account', el('p', { textContent: `Su questo dispositivo ci sono ${quanteCose()}.` }), via, el('p', { className: 'nota', textContent: prova ? 'Su questo dispositivo resta tutto vuoto.' : 'Prima controllo che siano nel tuo Google Drive. Da lì non cancello niente: li ritrovi quando rientri.' }), el('button', { type: 'button', className: 'mini', style: 'margin-top:12px', textContent: 'Esci e lascia i dati qui', onclick: () => esciDavvero(false) }), el('p', { className: 'nota', textContent: 'Chi usa questo dispositivo continua a vederli.' }));
}
/** Prima di togliere qualcosa che non è da nessun'altra parte. */
function soloQui(t, riprova, salvali) {
  finestra(riprova ? 'Prima di togliere i dati' : 'Questi dati sono solo qui', el('p', { textContent: t }), el('p', { className: 'nota', textContent: riprova ? 'Se li togli adesso, quello che non è su Drive si perde.' : 'Se li togli adesso non li ritrovi più.' }),
    ...(salvali ? [el('button', { type: 'button', className: 'grande', textContent: 'Salvali su Drive ed esci', onclick: async (e) => { const b = e.currentTarget; b.disabled = true; try { S.copia = true; scrivi('copia', true); await tuttoSuDrive(); await esciDavvero(true); } catch (x) { avviso(x.message); b.disabled = false; } } })] : []), ...(riprova ? [el('button', { type: 'button', className: 'grande', textContent: 'Riprova', onclick: riprova })] : []),
    el('div', { className: 'azioni' }, el('button', { type: 'button', className: 'mini', textContent: 'Scarica i miei dati', onclick: mieiDati }), el('button', { type: 'button', className: 'mini', textContent: 'Esci e lascia i dati qui', onclick: () => esciDavvero(false) })), sicuro('Togli lo stesso', 'Tocca di nuovo: questi dati si perdono', () => esciDavvero(true)));
}
/** Qui ci sono i dati di un altro account: non passano a chi entra adesso senza un sì. Falso se si rinuncia a entrare. */
const diUnAltro = (email) => { const di = leggi('datiDi', ''); return !di || di === email || !ciSonoDati() ? true : new Promise((fatto) => {
  const fai = (f) => () => { f?.(); fatto(true); D.close(); }; D.addEventListener('close', () => fatto(false), { once: true });
  finestra('Dati di un altro account', el('p', { textContent: `Su questo dispositivo ci sono ${quanteCose()} di un altro account Google.` }), sicuro('Toglili da qui', 'Tocca di nuovo: quello che non è su Drive si perde', fai(togliDati)), el('div', { className: 'azioni' }, el('button', { type: 'button', className: 'mini', textContent: 'Scarica prima un file', onclick: mieiDati }), el('button', { type: 'button', className: 'mini', textContent: 'Aggiungili a questo account', onclick: fai(storico.altroAccount) })), el('p', { className: 'nota', textContent: 'Chiudendo questa pagina non entri, e non cambia niente.' })); }); };
function paginaProfilo() { conto.prepara().catch(() => {}); const c = contoUI(); if (conto.dentro() || gente.iscritto()) c.splice(1, 0, auto.schedaProfilo()); else c.unshift(auto.schedaProfilo()); finestra('Il tuo profilo', ...c, ...(gente.iscritto() ? [el('button', { type: 'button', className: 'mini', style: 'margin-top:12px', textContent: 'Amici e classifica', onclick: () => $('#b-amici').onclick() })] : [])); }
async function accedi(accordo) { // con [accordo] valgono anche le scelte fatte nella stessa pagina
  const chi = await conto.entra(S.conto), scelte = accordo ? SI() : null; if (!await diUnAltro(chi.email)) { conto.esci(); throw new Error('Accesso annullato.'); } S.conto = chi.email; S.profilo = { nome: chi.nome, foto: chi.foto }; scrivi('conto', S.conto); scrivi('profilo', S.profilo); mostraVolto(); let e = ''; try { await gente.entra(conto.pass(), scelte); await gente.aggiorna(); disegnaAmici(); inviaKm(); } catch (x) { e = x.message; } const ok = await sincronizza(true, true); avviso(e || (ok ? 'Accesso eseguito' : 'Accesso eseguito, senza salvataggio dei preferiti')); if (!accordo && gente.iscritto() && gente.stato.io && !gente.stato.io.accordo && !leggi('chiestoAccordo', 0)) chiediAccordo(); else if (ok && S.copia === null) setTimeout(() => { if (!D.open && !guida) chiediCopia(); }, 1200); }
/** Chi non accetta non compare in elenco e gli amici non lo trovano: si chiede una volta, da qualunque parte si entri. */
function chiediAccordo() {
  scrivi('chiestoAccordo', Date.now()); finestra('Vuoi farti trovare dagli amici?', el('p', { className: 'nota', textContent: 'Con un sì compari nell’elenco, e gli amici possono aggiungerti con un tocco.' }), scelteUI(), el('button', { type: 'button', className: 'grande', style: 'margin-top:12px', textContent: 'Sì, fammi trovare', onclick: async () => { try { await gente.sito('preferenze', SI()); await gente.aggiorna(); inviaKm(); $('#b-amici').onclick(); } catch (e) { avviso(e.message); } } }), el('button', { type: 'button', className: 'mini', style: 'margin-top:10px', textContent: 'Non ora', onclick: () => D.close() }), condizioni('Toccando Sì ' + PATTO));
}
const faccia = (n, foto, px = 42) => { const d = el('span', { className: 'volto', style: `width:${px}px;height:${px}px;font-size:${Math.round(px * .45)}px` }), senza = () => { d.textContent = n.slice(0, 1).toUpperCase(); }; if (foto) d.append(el('img', { src: foto, alt: '', loading: 'lazy', referrerPolicy: 'no-referrer', onerror: senza })); else senza(); return d; };
const PIU = '<svg viewBox="0 0 20 20" aria-hidden="true"><path d="M10 3v14M3 10h14"/></svg>';
/** Chilometri di tutti gli iscritti che hanno scelto di comparire, oppure solo degli amici. */
const Q = { chi: 'tutti', tot: false };
const senzaKm = (l) => Math.max(0, (gente.stato.amici?.length ?? 0) - l.filter((x) => !x.io).length);
function classifica() {
  const d = el('div'), io = gente.stato.io; let n = 0;
  const mostra = (l, r) => {
    const v = l.map((x, i) => el('div', { className: 'voce' + (x.io ? ' io' : '') }, el('strong', { textContent: x.pos === 0 ? '–' : x.pos ?? i + 1 }), faccia(x.nome, x.foto, 38), el('span', {}, el('b', { textContent: x.nome + (x.io ? ' (tu)' : '') }), el('small', { textContent: x.pos === 0 ? 'Non mostra i chilometri' : km(Q.tot ? x.totale : x.mese) })),
      ...(x.stato === '' ? [el('button', { type: 'button', className: 'piu', ariaLabel: 'Aggiungi ' + x.nome, innerHTML: PIU, onclick: async (e) => { e.currentTarget.disabled = true; try { await gente.sito('invita', { id: x.id }); avviso(`Richiesta inviata a ${x.nome}`); await gente.aggiorna(); disegnaAmici(); } catch (q) { avviso(q.message); } carica(); } })] : x.stato === 'inviata' ? [el('small', { textContent: 'In attesa' })] : x.stato === 'amico' ? [el('small', { textContent: 'Amico' })] : [])));
    const manca = Q.chi === 'tutti' ? !io.garatutti : !io.gara, partecipa = manca ? [el('div', { className: 'amico nuovo' }, el('b', { textContent: 'Vuoi esserci anche tu?' }), el('small', { textContent: Q.chi === 'tutti' ? 'Gli iscritti vedono nome, foto e chilometri. Mai i luoghi.' : 'Solo gli amici vedono i tuoi chilometri. Mai i luoghi.' }), el('div', { className: 'azioni' }, el('button', { type: 'button', className: 'mini pieno', textContent: 'Sì, partecipo', onclick: () => scegliGara(Q.chi === 'tutti' ? 2 : 1) })))] : [];
    d.replaceChildren(tab({ tutti: 'Tutti gli iscritti', amici: 'I miei amici' }, Q.chi, (k) => { Q.chi = k; carica(); }), tab({ m: 'Questo mese', t: 'Da sempre' }, Q.tot ? 't' : 'm', (k) => { Q.tot = k === 't'; carica(); }), ...partecipa,
      ...(v.length ? v : [el('p', { className: 'nota', textContent: r ? 'Per ora non c’è nessuno.' : 'Carico la classifica…' })]), ...(r && Q.chi === 'amici' && senzaKm(l) ? [el('p', { className: 'nota', textContent: senzaKm(l) === 1 ? 'Un amico non partecipa alla classifica.' : `${senzaKm(l)} amici non partecipano alla classifica.` })] : []), ...(r?.partecipanti > 1 && r.posizione ? [el('p', { className: 'nota', textContent: `Sei al ${r.posizione}° posto su ${r.partecipanti}.` })] : []),
      ...(io.gara ? [el('h3', { textContent: 'Chi vede i miei chilometri' }), tab({ 2: 'Tutti', 1: 'Solo amici', 0: 'Nessuno' }, io.garatutti ? '2' : '1', (k) => scegliGara(+k))] : []));
  };
  const scegliGara = async (g) => { try { await gente.sito('preferenze', { gara: g }); await gente.aggiorna(); if (g) await inviaKm(true); } catch (e) { avviso(e.message); } $('#b-amici').onclick(); };
  let ultima = ''; const carica = async (zitta) => { const mio = zitta ? n : ++n; if (!zitta) { ultima = ''; mostra([], null); } try { await inviaKm(); const r = await gente.sito('classifica', Q.chi === 'tutti' ? { tutti: 1, mese: Q.tot ? 0 : 1 } : {}); if (mio !== n) return; const l = Q.chi === 'tutti' ? r.classifica : [...r.classifica].sort((a, b) => Q.tot ? b.totale - a.totale : b.mese - a.mese), foto = JSON.stringify(r); if (zitta && foto === ultima) return; ultima = foto; mostra(l, r); } catch (e) { if (mio === n && !zitta) d.append(el('p', { className: 'nota', textContent: e.message })); } };
  carica(); return d;
}
const condizioni = (t) => { const p = el('p', { className: 'postilla' }); p.append(t + ' ', el('a', { href: 'privacy.html', target: '_blank', rel: 'noopener', textContent: 'Leggi le condizioni', onclick: leggiCondizioni })); return p; };
const PATTO = 'accetti che gli iscritti ti trovino nell’elenco con il nome e l’email abbreviata, e che gli amici vedano destinazione, percorso e posizione dei tuoi viaggi finché dura l’amicizia, e tu i loro. Confermi di avere almeno 14 anni. Puoi cambiare idea quando vuoi.';
// foto e classifica sono facoltative: partono spente e si scelgono una per una
const VOGLIO = { foto: false, gara: 0 }, SI = () => ({ accordo: 1, foto: VOGLIO.foto ? 1 : 0, gara: VOGLIO.gara, scelte: 1 });
const scelteUI = () => el('div', { className: 'scelte' }, el('p', { className: 'nota', style: 'margin:12px 0 0', textContent: 'Facoltativo:' }), el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: VOGLIO.foto, onchange: (e) => { VOGLIO.foto = e.target.checked; } }), 'Mostra la mia foto accanto al nome'), el('p', { style: 'margin:12px 0 6px', textContent: 'Chi vede i miei chilometri in classifica' }), chiVede());
const chiVede = () => { const n = tab({ 2: 'Tutti', 1: 'Solo amici', 0: 'Nessuno' }, String(VOGLIO.gara), (k) => { VOGLIO.gara = +k; n.replaceWith(chiVede()); }); n.classList.add('chivede'); return n; };
// --- notifiche push ---
const IPHONE = /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1), INCASA = matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
// L'iPhone, scosso da una buca, chiede “Annulla inserimento” se c'è del testo battuto da poco. Le lettere le mette la pagina, così il telefono non ha niente da annullare.
// Suggerimenti, dettatura e accenti restano al telefono: lì il testo da sostituire lo conosce solo lui.
if (IPHONE) document.addEventListener('beforeinput', (e) => {
  const q = e.target, t = e.inputType; if (!e.cancelable || e.isComposing || !(q instanceof HTMLInputElement || q instanceof HTMLTextAreaElement) || !/^(text|search|tel|textarea)$/.test(q.type) || q.readOnly) return;
  let a = q.selectionStart, b = q.selectionEnd, x = ''; if (a == null) return;
  if (t === 'insertText' && e.data && [...e.data].length === 1) { x = e.data; if (q.maxLength >= 0 && q.value.length - (b - a) + x.length > q.maxLength) { e.preventDefault(); return; } }
  else if (t === 'deleteContentBackward') { if (a === b) { if (!a) return; a -= [...q.value.slice(0, a)].at(-1).length; } } else return;
  e.preventDefault(); q.setRangeText(x, a, b, 'end'); q.dispatchEvent(new InputEvent('input', { bubbles: true, inputType: t, data: x || null }));
}, true);
async function iscrizionePush() { try { return (await (await navigator.serviceWorker.getRegistration())?.pushManager?.getSubscription()) ?? null; } catch { return null; } }
async function accendiPush() { // il permesso si può chiedere solo dopo un tocco
  if (await Notification.requestPermission() !== 'granted') throw new Error('Il permesso è spento: attiva le notifiche di PartiOra dalle impostazioni del dispositivo.');
  const { chiave } = await gente.sito('push'), k = Uint8Array.from(atob(chiave.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0)), reg = await navigator.serviceWorker.ready;
  await (await reg.pushManager.getSubscription())?.unsubscribe(); const s = await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: k });
  const { segreto } = await gente.sito('push', { indirizzo: s.endpoint, tipi: tipiPush() }); await (await caches.open('partiora-push')).put('segreto', new Response(segreto)); gente.sito('push', { indirizzo: s.endpoint, prova: 1 }).catch(() => {});
}
const tipiPush = () => (S.avvisi.amicizie ? 1 : 0) + (S.avvisi.viaggi ? 2 : 0);
async function spegniPush() { const s = await iscrizionePush(); if (!s) return; await gente.sito('push', { spegni: 1, indirizzo: s.endpoint }).catch(() => {}); await s.unsubscribe(); }
/** Versione della pagina e ricerca di quella nuova, senza aspettare che lo faccia da sola. */
const VERSIONE = document.querySelector('meta[name=nome-versione]')?.content ?? '';
function versioneUI() {
  const mia = +(document.querySelector('meta[name=versione]')?.content ?? 0), esito = el('p', { className: 'nota', hidden: true }), dillo = (t) => { esito.textContent = t; esito.hidden = false; };
  const cerca = el('button', { type: 'button', className: 'grande', textContent: 'Cerca aggiornamenti', onclick: async () => {
    cerca.disabled = true; dillo('Controllo il sito…');
    try { const b = await gente.sito('base'); if (!b.pagina || b.pagina <= mia) { dillo('Hai già la versione più recente.'); return; }
      const ricarica = () => { const v = new URLSearchParams(location.search); v.set('v', b.pagina + '-' + Date.now() % 1e5); location.replace(location.pathname + '?' + v); }; if (guida) { dillo(novita.scarica() ? 'C’è una versione nuova: la scarico e te la propongo a fine viaggio.' : 'C’è una versione nuova: aprila a fine viaggio.'); return; }
      if (novita.scarica(ricarica)) { D.close(); return; } dillo('C’è una versione nuova: la apro…'); setTimeout(ricarica, 700);
    } catch { dillo('Il sito non è raggiungibile: controlla la connessione.'); } finally { cerca.disabled = false; } } });
  const android = /Android/i.test(navigator.userAgent); return el('section', { className: 'versione' }, el('small', { textContent: 'Versione installata' }), el('b', { textContent: VERSIONE || String(mia) }), cerca, esito, ...(IPHONE ? [] : [el('a', { className: 'link', href: new URL('api.php?app', window.SITO ?? QUI).href, textContent: android ? 'Scarica l’app per questo telefono' : 'Scarica l’app per telefoni Android' })]));
}
function notificheUI() {
  const d = el('div'), nota = (t) => el('p', { className: 'nota', style: 'margin-top:0', textContent: t }), T = el('h3', { textContent: 'Notifiche' });
  const fai = (t, f, ok) => { const b = el('button', { type: 'button', className: 'mini', textContent: t }); b.onclick = async () => { b.disabled = true; try { await f(); avviso(ok); } catch (e) { avviso(e.message); } disegna2(); }; return b; };
  const disegna2 = async () => {
    if (IPHONE && !INCASA) { d.replaceChildren(T, nota('Su iPhone arrivano solo se PartiOra è nella schermata Home: in Safari tocca Condividi, poi Aggiungi alla schermata Home, e aprila da quell’icona.')); return; }
    if (!('PushManager' in window) || !('Notification' in window) || !('serviceWorker' in navigator)) { d.replaceChildren(T, nota('Questo browser non può ricevere notifiche.')); return; }
    const on = await iscrizionePush() && Notification.permission === 'granted'; d.replaceChildren(T, nota('Arrivano anche a pagina chiusa. Scegli quali vuoi.'), ...[['amicizie', 'Richieste di amicizia e amicizie accettate'], ['viaggi', 'Amici che partono']].map(([k, t]) => el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: S.avvisi[k], onchange: async (e) => { S.avvisi[k] = e.target.checked; scrivi('avvisi', S.avvisi); const i = await iscrizionePush(); if (i) gente.sito('push', { indirizzo: i.endpoint, tipi: tipiPush(), cambia: 1 }).catch((x) => avviso(x.message)); } }), t)), on ? fai('Spegni le notifiche', spegniPush, 'Notifiche spente') : fai('Attiva le notifiche', accendiPush, 'Notifiche attive'));
  }; disegna2(); return d;
}
let filtro = '';
let parte = '', linkPronto = '';
$('#b-amici').onclick = async function amici(ev, conferma) {
  const G = gente.stato, T = 'Amici e classifica', fai = (az, d, msg) => async () => { try { await gente.sito(az, d); if (msg) avviso(msg); await gente.aggiorna(); disegnaAmici(); if (d?.accordo) inviaKm(); amici(); } catch (e) { avviso(e.message); } }, bt = (t, fn, pieno) => el('button', { type: 'button', className: pieno ? 'mini pieno' : 'mini', textContent: t, onclick: fn });
  if (!gente.iscritto()) { conto.prepara().catch(() => {}); finestra(T, el('p', { className: 'nota', textContent: 'Aggiungi i tuoi amici e vedi sulla mappa i loro viaggi in corso. Loro vedono i tuoi.' }), ...(conto.possibile() ? [scelteUI(), el('button', { type: 'button', className: 'grande google', textContent: 'Accedi con Google', onclick: async () => { try { await accedi(true); if (gente.iscritto()) amici(); } catch (e) { avviso(e.message); } } }), condizioni('Accedendo da qui ' + PATTO)] : [el('p', { className: 'nota', textContent: 'Funziona quando apri il navigatore da lenotedelfaro.it.' })]), ...linkProva()); return; }
  if (!G.io) { finestra(T, el('p', { className: 'nota', textContent: 'Carico gli amici…' })); try { await gente.aggiorna(); disegnaAmici(); } catch (e) { finestra(T, el('p', { className: 'nota', textContent: e.message })); return; } }
  if (!G.io.accordo) { finestra(T, el('p', { className: 'nota', textContent: 'Aggiungi i tuoi amici dall’elenco degli iscritti e vedi sulla mappa i loro viaggi in corso. Loro vedono i tuoi.' }), scelteUI(), el('button', { type: 'button', className: 'grande', textContent: 'Continua', onclick: () => fai('preferenze', SI())() }), condizioni('Continuando ' + PATTO)); return; }
  const miaFoto = async (si) => { try { const r = await gente.sito('preferenze', { foto: si ? 1 : 0 }); if (r.serve) await accedi(); await gente.aggiorna(); amici(); } catch (e) { avviso(e.message); } };
  if (!parte) parte = G.amici.length || G.arrivate.length ? 'amici' : 'aggiungi'; const vai = (k) => { parte = k; amici(); }, schede = tab({ amici: 'Amici' + (G.arrivate.length ? ` (${G.arrivate.length})` : ''), aggiungi: 'Aggiungi', classifica: 'Classifica' }, parte, vai); schede.classList.add('schede');
  // un messaggio con il link: chi lo apre diventa subito amico
  const invita = async () => { try { const codice = linkPronto || (await gente.sito('link')).codice, t = 'Diventiamo amici su PartiOra? Apri questo link: https://www.lenotedelfaro.it/app/nav/partiora.html?amico=' + codice; if (navigator.share) await navigator.share({ text: t }); else { await navigator.clipboard.writeText(t); avviso('Invito copiato: incollalo in un messaggio'); } } catch (e) { if (e.name !== 'AbortError') avviso(e.name === 'NotAllowedError' ? 'Tocca di nuovo per mandare l’invito' : e.message); } };
  if (parte === 'classifica') { finestra(T, schede, classifica()); return; }
  if (parte === 'aggiungi') {
    const elenco = el('div', { className: 'iscritti' }), chi = el('input', { type: 'text', value: filtro, placeholder: 'Cerca per nome o email', ariaLabel: 'Cerca per nome o email', autocomplete: 'off', autocapitalize: 'off' }); let giro = 0, att3 = 0; const conta = el('h3', { textContent: 'Iscritti' });
    const cercaGente = async (da = 0) => { const n = ++giro; try { const x = await gente.sito('cerca', { testo: filtro.trim(), da }); if (n !== giro) return; if (x.totale != null) conta.textContent = filtro.trim() ? `Iscritti trovati: ${x.totale}` : `Iscritti: ${x.totale}`; if (da) elenco.lastChild.remove();
      elenco[da ? 'append' : 'replaceChildren'](...x.iscritti.map((u) => { const dopo = (az, d, stato) => async (e) => { e.currentTarget.disabled = true; try { await gente.sito(az, d); await gente.aggiorna(); disegnaAmici(); if (stato) avviso(stato); if (az === 'rispondi') amici(); else cercaGente(); } catch (q) { avviso(q.message); cercaGente(); } };
        const b = u.stato === 'amico' ? el('small', { textContent: 'Già amici' }) : u.stato === 'inviata' ? bt('Annulla', dopo('elimina', { id: u.id }, 'Richiesta annullata')) : u.stato === 'arrivata' ? bt('Accetta', dopo('rispondi', { id: u.id, si: 1 }, 'Ora siete amici'), true) : el('button', { type: 'button', className: 'piu', ariaLabel: 'Aggiungi ' + u.nome, innerHTML: PIU, onclick: dopo('invita', { id: u.id }, `Richiesta inviata a ${u.nome}`) });
        return el('div', { className: 'iscritto' }, faccia(u.nome, u.foto), el('span', {}, el('b', { textContent: u.nome }), el('small', { textContent: u.stato === 'inviata' ? 'In attesa di risposta' : u.email })), b); }),
        ...(x.iscritti.length ? [] : /^\S+@\S+\.\S+$/.test(filtro.trim()) ? [el('p', { className: 'nota', textContent: 'Non è in elenco. Se è iscritto con questa email riceve lo stesso la tua richiesta.' }), bt('Manda la richiesta', async () => { try { await gente.sito('invita', { chi: filtro.trim() }); avviso('Fatto: se è iscritto riceve la richiesta'); await gente.aggiorna(); } catch (e) { avviso(e.message); } }, true)] : [el('p', { className: 'nota', textContent: filtro.trim() ? 'Nessuno in elenco con questo nome. Compare solo chi ha accettato di farsi trovare: prova con la sua email intera, oppure mandagli un invito qui sopra.' : 'Per ora in elenco non c’è nessun altro. Chi era già iscritto deve aprire PartiOra una volta e rispondere Sì.' })]), ...(x.altri ? [x.totale != null ? bt('Mostra altri', () => cercaGente(da + 60)) : el('p', { className: 'nota', textContent: 'Ce ne sono altri: scrivi il nome per trovarli.' })] : [])); } catch (e) { if (n === giro) elenco.replaceChildren(el('p', { className: 'nota', textContent: e.message })); } };
    chi.oninput = () => { filtro = chi.value; clearTimeout(att3); att3 = setTimeout(cercaGente, 350); };
    finestra(T, schede, el('button', { type: 'button', className: 'grande', style: 'margin-top:12px', textContent: 'Manda un invito', onclick: invita }), el('p', { className: 'nota', textContent: 'Con WhatsApp o un messaggio: chi apre il link diventa subito tuo amico.' }), conta, chi, elenco); cercaGente(); gente.sito('link').then((x) => { linkPronto = x.codice; }).catch(() => {}); return; // pronto prima del tocco: iPhone apre la condivisione solo subito
  }
  finestra(T, schede,
    ...(G.io.mostrafoto === -1 ? [el('div', { className: 'amico' }, el('b', { textContent: 'Mostri anche la tua foto?' }), el('small', { textContent: 'È quella del profilo Google: la vedono gli iscritti accanto al tuo nome.' }), el('div', { className: 'azioni' }, bt('Mostra la foto', () => miaFoto(true), true), bt('No, solo il nome', () => miaFoto(false))))] : []),
    ...G.arrivate.map((a) => el('div', { className: 'amico nuovo' }, el('div', { className: 'chi' }, faccia(a.nome, a.foto, 46), el('div', {}, el('b', { textContent: a.nome + ' vuole la tua amicizia' }), el('small', { textContent: a.email }))), el('div', { className: 'azioni' }, bt('Accetta', fai('rispondi', { id: a.id, si: 1 }, 'Ora siete amici'), true), bt('Rifiuta', fai('rispondi', { id: a.id, si: 0 })), bt('Blocca', fai('blocca', { id: a.id }))), condizioni('Accettando, vedrete a vicenda i percorsi dei vostri viaggi.'))),
    ...[...G.amici].sort((x, y) => (y.online ? 1 : 0) - (x.online ? 1 : 0)).map((a) => el('div', { className: 'amico' }, el('div', { className: 'chi' }, faccia(a.nome, a.foto, 46), el('div', {}, el('b', { textContent: a.nome }, ...(a.online ? [el('em', { textContent: 'online' })] : [])), el('small', { textContent: a.viaggio ? `Verso ${a.viaggio.meta}, arriva alle ${oraBreve(Date.now() + a.viaggio.posto.secondi * 1000)}, mancano ${metri(a.viaggio.posto.metri)}` : 'Nessun viaggio in corso' }))), el('div', { className: 'azioni' },
      ...(a.viaggio ? [bt('Vedi sulla mappa', () => { D.close(); const b = new maplibregl.LngLatBounds(); decode(a.viaggio.percorso).forEach((p) => b.extend(p)); abbraccia(b, { padding: 80 }); }, true)] : []), ...(a.storico ? [bt('Viaggi passati', () => paginaStorico(a))] : []), bt(a.mostro ? 'Nascondi i miei viaggi' : 'Mostra i miei viaggi', fai('mostra', { id: a.id, si: a.mostro ? 0 : 1 })), conferma === a.id ? bt('Conferma: togli', fai('elimina', { id: a.id }, 'Amicizia tolta: non vi vedete più'), true) : bt('Togli amico', () => amici(null, a.id))))),
    ...(G.amici.length || G.arrivate.length ? [] : [el('p', { className: 'nota', textContent: 'Non hai ancora amici qui.' })]),
    el('button', { type: 'button', className: G.amici.length ? 'mini' : 'grande', style: 'margin-top:12px', textContent: 'Aggiungi un amico', onclick: () => vai('aggiungi') }),
    notificheUI(), el('h3', { textContent: 'Che cosa vedono di me' }), el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: S.condividi, onchange: (e) => { S.condividi = e.target.checked; scrivi('condividiSempre', S.condividi); if (!S.condividi) smettiDiMostrare(); } }), 'Gli amici vedono i miei viaggi'),
    el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: G.io.storico === 2, onchange: async (e) => { try { await storico.scegli(e.target.checked ? 2 : 1); avviso(storico.dove() === 2 ? 'Gli amici possono vedere i tuoi viaggi passati' : 'I viaggi passati li vedi solo tu'); } catch (x) { avviso(x.message); amici(); } } }), 'E anche quelli passati'),
    el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: G.io.presenza !== false, onchange: (e) => fai('preferenze', { presenza: e.target.checked ? 1 : 0 })() }), 'Gli amici vedono quando sono online'),
    el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: G.io.trovabile !== false, onchange: (e) => fai('preferenze', { trovabile: e.target.checked ? 1 : 0 })() }), 'Compaio nell’elenco degli iscritti'),
    el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: G.io.mostrafoto === 1, onchange: (e) => miaFoto(e.target.checked) }), 'Con la mia foto'),
    ...(G.admin ? [el('div', { className: 'azioni' }, bt('Gestisci utenze', () => window.open('utenti.html', '_blank')))] : []),
    ...(G.bloccati.length ? [el('h3', { textContent: 'Persone bloccate' }), ...G.bloccati.map((a) => el('div', { className: 'amico' }, el('b', { textContent: a.nome }), el('div', { className: 'azioni' }, bt('Sblocca', fai('elimina', { id: a.id })))))] : []));
};

// --- navigazione ---
let blocco = null, chiedendo = false, ricalcolo = false;
/** Schermo acceso secondo la scelta fatta: solo in guida, sempre oppure mai. Il blocco si perde cambiando app e si richiede al ritorno. */
async function schermo() {
  const si = S.schermo === 'sempre' || S.schermo !== 'mai' && !!guida; if (!si) { blocco?.release?.(); blocco = null; return; } if (blocco && !blocco.released || chiedendo || document.hidden || !navigator.wakeLock) return;
  chiedendo = true; try { blocco = await navigator.wakeLock.request('screen'); } catch { blocco = null; /* non permesso adesso */ } finally { chiedendo = false; } if (blocco && (S.schermo === 'mai' || S.schermo === 'guida' && !guida)) schermo();
}
document.addEventListener('visibilitychange', () => { if (!document.hidden) schermo(); }); addEventListener('pointerdown', () => { if (S.schermo === 'sempre' && (!blocco || blocco.released)) schermo(); }); schermo(); canale();
async function parti(finta, ripreso = null) {
  if (!percorsi[scelto]) return; // la strada si sta rifacendo proprio adesso
  daRiprendere = null; if (!finta) inviaKm();
  if (!finta && S.sensori && (!sensori.serveTocco() || S.moto)) sensori.accendi().then((si) => { if (guida) guida.preciso = si; }).catch(() => {}); if (!finta) regioni.scalda();
  decidi(); lista = []; tutte = null; cercaAltre = false; giroVie++; if (tratto2 && sosta) { finale = meta; meta = sosta; } else sosta = null; riparte = false; chiudiPunto(); firmaPunti = '';
  vigilato = fonte === 'traffico' ? Date.now() : 0; detto = 0; const r = percorsi[scelto]; guida = new Guida(r, S.opz.modo); guida.tappa = !!finale; mostraArrivo(); contaGiro(); auto.inizia(r); if (ripreso) { strategia = ripreso.strategia; Object.assign(Giro, ripreso.giro); auto.riprendi(ripreso.spesa); } confine.riparti(); decidiAspetto(); parsimonia(); if (!finta) segnaViaggio(); azzeraFatta(); aPiedi = null; mezzi(); S.segui = true; prima = null; zg = S.vista === 'strada' ? 19.5 : 17; $('#itinerari').hidden = true; $('#guida').hidden = false; document.body.classList.add('in-guida'); disegna(); nomiSimboli();
  if (S.vocePiu.pacchetto) pacchetti.carica(S.vocePiu.pacchetto).catch(console.warn); schermo(); canale();
  if (!finta) preparaRientri(); strada.sveglia(); $('#b-segnala').hidden = finta || S.opz.modo === 'piedi'; $('#volte').hidden = !finta; $('#b-mezzo').hidden = finta; S.extra = 0; if (!finta && !ripreso) diario.viaggio();
  if (finta) { let at = 0, mio = r; demo = setInterval(() => { if (guida.r !== mio) { mio = guida.r; at = 0; } const lim = S.opz.modo === 'piedi' ? 1.4 : Math.min(33, (mio.limit[guida.seg] || 50) / 3.6); at = Math.min(mio.metri, at + lim * S.volte); const q = puntoA(mio, at); S.vel = lim; segui(q.p, q.dir, lim, 5); }, 1000); } else { gps(); if (S.qui) segui(S.qui, S.rotta, S.vel, 10); }
}
function fine() { D3.r = null; D3.avvisi = new tornanti.Avvisi(); $('#curva').hidden = true; C.r = null; C.velox = []; C.mobili = []; C.segnali = []; $('#allerta').hidden = $('#area').hidden = $('#domanda').hidden = true; setTimeout(disegnaControlli); mezzo.nascosto = false; smettiDiMostrare(); diario.salva(); inviaKm(); copiaPresto(); S.partenza = null; S.volte = 1; document.body.classList.remove('con-percorso'); $('#volte').hidden = true; volte(); clearInterval(demo); demo = null; guida = null; auto.finito(); segnaViaggio(); confine.riparti(); decidiAspetto(); parsimonia(); nomiSimboli(); azzeraFatta(); meta = sosta = finale = tratto2 = null; riparte = false; firmaPunti = ''; percorsi = []; lista = []; tutte = strategia = null; schermo(); $('#guida').hidden = true; $('#q').value = ''; document.body.classList.remove('in-guida'); disegna(); mappa.easeTo({ pitch: inclina(), zoom: vicino(), padding: { top: 0, bottom: 0, left: 0, right: 0 } }); libera = false; zitti(); }
// --- se il telefono chiude la pagina durante un viaggio, alla riapertura si riparte da soli ---
let daRiprendere = null; const RIPRENDE = 60 * 6e4; // entro un'ora: dopo, il viaggio di prima non interessa più
/** Quello che serve per ripartire resta in questo browser, e si cancella quando il viaggio finisce o lo si ferma. */
function segnaViaggio() {
  if (demo || !guida || !meta) { if (!demo && !daRiprendere) scrivi('riprendi', null); return; } const l = (x) => x && { nome: x.nome, dove: x.dove ?? '', p: x.p, ...(x.tipo ? { tipo: x.tipo } : {}) };
  scrivi('riprendi', { t: Date.now(), meta: l(meta), finale: l(finale), opz: S.opz, strategia: strategia && { ...strategia, r: null }, giro: { m: Math.round(Giro.m), s: Math.round(Giro.s) }, spesa: auto.spesaOra() });
}
setInterval(() => { if (guida && !demo) segnaViaggio(); }, 10000); addEventListener('pagehide', () => { if (guida && !demo) segnaViaggio(); }); document.addEventListener('visibilitychange', () => { if (document.hidden && guida && !demo) segnaViaggio(); });
{ const v = leggi('riprendi', null); if (v?.meta?.p && Date.now() - v.t < RIPRENDE && v.t <= Date.now()) { daRiprendere = v; avviso(`Riprendo il viaggio verso ${(v.finale ?? v.meta).nome}…`); } else if (v) scrivi('riprendi', null); }
/** Appena si sa dove si è: strada nuova da qui, con la stessa sosta, le stesse scelte e i soldi già contati. */
async function riprendiViaggio(p) {
  const v = daRiprendere; daRiprendere = null; const arrivo = v.finale ?? v.meta; if (dist(p, arrivo.p) < 300) { scrivi('riprendi', null); return; }
  Object.assign(S.opz, v.opz); mezzi(); const x = v.finale && dist(p, v.meta.p) > 150 ? v.meta : null, io = ++giroVie, q = x ?? arrivo, vivo = () => io === giroVie && !guida; meta = arrivo; sosta = x; strategia = v.strategia;
  try {
    const reg = regioni.calcolo() ? regioni : null, chi = await chiuse(1500), o = { ...S.opz, ...strategia?.opz, da: p, a: q.p, direzione: S.vel > 2 ? S.rotta : -1, alternative: 0, ...(strategia && (!strategia.veloce || strategia.opz.caselli) ? { quanti: 3, pesa } : {}) };
    const [a, b] = await Promise.all([daQui(o, chiaveT(), chi, reg, [], 480), x ? secondoTratto(x, arrivo).catch(() => null) : null]); if (!vivo()) return;
    percorsi = [a.r]; scelto = 0; fonte = a.fonte; tratto2 = b; if (x && !b) { meta = x; finale = arrivo; } parti(false, v); if (x && !b) { sosta = x; disegna(); }
    domanda(`Viaggio ripreso verso ${arrivo.nome}`, 'Va bene', () => { schermo(); if (S.sensori && S.moto) sensori.accendi().then((si) => { if (guida) guida.preciso = si; }).catch(() => {}); }, 'Ferma il viaggio', fine, 40, 'La pagina si era chiusa. Riparto da dove sei adesso.');
  } catch (e) { console.warn('ripresa', e); if (vivo()) vaiA(arrivo); } // si vede la scheda con il motivo, e si riprova da lì
}
// --- rientri preparati in anticipo: a ogni incrocio il dispositivo sa già che cosa fare se si sbaglia ---
let anticipo = null, sospetto = null, giroPrepara = 0, turno = 0, quieto = 0, rientrando = false; const mai = new Promise(() => {}), pausa = (ms, x = null) => new Promise((r) => setTimeout(r, ms, x));
const buono = async (r) => { if (S.opz.modo === 'piedi') return true; const v = await chiuse(); return !v?.lungo(r, S.opz.modo).some((x) => x.nuova); };
async function preparaRientri() {
  const io = ++giroPrepara; anticipo = sospetto = null; await pausa(1200);
  while (guida && io === giroPrepara) {
    let altro = false; const r = guida.r, p = S.qui;
    if (!demo && !ricalcolo && guida.su && p && meta && regioni.calcolo()) try {
      if (anticipo?.r !== r) anticipo = new Anticipo(r); const mio = anticipo, x = await regioni.anticipa(r, { ...opzioni(), a: meta.p }, p, guida.at, S.vel);
      if (x) { altro = x.altro; for (const b of x.pronti) if (await buono(b.r)) mio.pronti = [...mio.pronti.filter((v) => v.id !== b.id && v.at > (guida?.at ?? 0) - 200), b]; }
    } catch (e) { if (e.message !== 'annullato') console.warn(e); }
    await pausa(altro ? 30 : 700);
  }
}
// --- dove si è appena passati: serve a non proporre di rifare la stessa strada all'indietro ---
const Scia = []; function lascia(p) { const u = Scia.at(-1); if (u && dist(u, p) > 400) Scia.length = 0; if (!u || dist(u, p) > 12) { Scia.push(p); if (Scia.length > 180) Scia.shift(); } }
/** Le opzioni con cui si ricalcola: chi ha scelto una strada senza autostrade o senza pedaggi non deve finirci alla prima svolta sbagliata. */
const opzioni = () => ({ ...S.opz, ...(guida ? strategia?.opz : null) });
const PESO = () => itinerari.PESI[S.conta] ?? itinerari.PESI.equilibrio;
/** Quanto vale un percorso per chi guida, in secondi: tempo, spesa e curve insieme. Fra due che si equivalgono vince quello che riprende la strada scelta alla partenza. */
const pesa = (r, c = auto.costo(r)) => itinerari.punti(itinerari.voce(r, c), PESO()) / PESO() * 3600 * (strategia?.r ? 1 - .08 * itinerari.comune(r, strategia.r) : 1) * (vietata(r) ? 1.5 : 1);
/** Chi ha scelto una strada senza autostrade, o senza pedaggi, non ci finisce se c'è un altro modo. */
const vietata = (r) => !!strategia && (strategia.opz.autostrade && resta1(r, false) || strategia.opz.caselli && resta1(r, true));
/** Ci passa ancora? Il pezzo fino all'uscita non conta per chi ha scelto di uscire mentre c'era già dentro: [strategia.uscita] metri quando lo ha detto. */
const resta1 = (r, pagate) => { if (!strategia?.uscita) return pagate ? !!r.pedaggio : itinerari.quota(r) >= .01; const [m, p] = itinerari.dentro(r, pagate); return m - (p < strategia.uscita + 2000 ? p : 0) >= Math.max(500, r.metri * .01); };
const conviene = (nuovo, vecchio, soglia = 0) => !strategia || strategia.veloce && vietata(nuovo) === vietata(vecchio) ? nuovo.secondi + soglia < vecchio.secondi : pesa(nuovo) + soglia < pesa(vecchio);
function decidi(v = lista[scelto], l = lista, via = percorsi[scelto]) { // che cosa si è scelto
  if (!v || S.opz.modo === 'piedi') { strategia = null; return; } const { r, q } = v.x, conA = l.some((x) => x.x.q > .6), conP = l.some((x) => x.x.r.pedaggio), senzaA = conA && q < .01 && !r.pedaggio && !r.autostrada;
  strategia = { k: v.k, nome: v.nome, r: via, veloce: itinerari.ritardo(l, v) < 60, opz: senzaA ? { caselli: true, autostrade: true } : conP && !r.pedaggio ? { caselli: true } : {}, ritardo: Math.max(0, r.ritardo) };
}
let affidata = null, insiste = 0, rifatto = -1e9, daQuando = 0, dettoRic = -1e9, dettoGira = -1e9;
const torna = (r, rotta) => S.opz.modo !== 'piedi' && S.vel > 2 && tornaIndietro(r, rotta, Scia);
/** Chi continua a tirare dritto vuole passare di là: a ogni ricalcolo si accetta un giro più lungo pur di non farlo girare. */
const concessi = () => Math.min(1200, 480 + 240 * insiste);
/** Dice che il percorso è cambiato: a voce una volta sola, sullo schermo sempre. */
function annuncia(r, rotta) { const t = performance.now(); if (t - dettoRic > 20000) { dettoRic = t; parla('Ricalcolo il percorso.'); } avviso(torna(r, rotta) ? 'Davanti non c’è una strada che convenga: appena puoi torna indietro' : `Nuovo percorso: arrivo alle ${oraBreve(Date.now() + r.secondi * 1000)}`); }
function cambia(r, f) { setTimeout(segnaViaggio); if (proposta) $('#domanda').hidden = true; if (f === 'traffico') vigilato = Date.now(); percorsi = [r]; lista = []; scelto = 0; if (f) fonte = f; guida = new Guida(r, S.opz.modo); auto.cambiato(r); guida.via = true; guida.tappa = !!finale; riparte = false; mostraArrivo(); guida.preciso = S.sensori && sensori.attivi(); sospetto = null; quieto = Date.now() + 3000; disegna(); if (condiviso) condiviso = -1; }
const altrove = async (p, rotta, locale) => { const v = await chiuse(), q = { da: p, a: meta.p, direzione: S.vel > 2 ? rotta : -1, alternative: 0, attesa: 6000, ...(strategia && (!strategia.veloce || strategia.opz.caselli) ? { quanti: 3, pesa } : {}) }; return daQui({ ...opzioni(), ...q }, chiaveT(), v, locale, Scia.slice(), concessi()); };
/** Il rientro va bene subito; intanto, se fa perdere tempo, si guarda se conviene un'altra strada. */
function confronta(r, restava, n, io) { n?.then((x) => { const b = x.r, muto = !r.man.some((m) => m.via || m.ref); if (io === turno && guida?.r === r && (conviene(b, r, Math.max(45, restava * .04)) || muto && b.man.some((m) => m.via || m.ref) && b.secondi < r.secondi + 90) && S.qui && passaDa(b, S.qui, 1500) < 25 && !(torna(b, S.rotta) && !torna(r, S.rotta))) cambia(b, x.fonte); }, () => {}); }
/** Si è entrati in una strada sbagliata già prevista: la via per riprendere il percorso c'è già. */
function riprendi(r, p, rotta, restava) {
  // la via già pronta vale subito se va avanti e non c'è rete; altrimenti si aspetta al massimo un secondo per sapere se ce n'è una migliore, o una che non faccia girare
  if (torna(r, rotta) || navigator.onLine !== false) { if (affidata !== r) { affidata = r; sospetto = Promise.resolve(r); rifai(p, rotta, restava); } return false; }
  const io = ++turno, tutte = regioni.calcolo() ? regioni : null; ricalcolo = false; r.pedaggio ||= guida.r.pedaggio; rifatto = performance.now(); cambia(r); annuncia(r, rotta); if (r.secondi > restava + 60 || !regioni.nomi(p)) confronta(r, restava, altrove(p, rotta, navigator.onLine === false ? tutte : null), io); return true; }
/** Nuovo percorso a viaggio iniziato. Se si è solo sbagliata strada ({@code restava} secondi) il dispositivo cerca come riprendere quello di prima, mentre la rete lo rifà con il traffico. */
async function rifai(p, rotta, restava = null) {
  const io = ++turno, vivo = () => guida && meta && io === turno, vecchio = guida.r, at = guida.at, tutte = regioni.calcolo() ? regioni : null, rete = navigator.onLine !== false, qui = restava !== null && !!tutte?.copre(p), presto = qui ? sospetto : null, t0 = performance.now();
  insiste = restava !== null && t0 - rifatto < 240000 ? insiste + 1 : 0; rifatto = daQuando = t0; ricalcolo = true; rientrando = qui; sospetto = null; const dillo = setTimeout(() => { if (vivo()) { avviso('Ricalcolo il percorso…'); if (performance.now() - dettoRic > 20000) { dettoRic = performance.now(); parla('Ricalcolo il percorso.'); } } }, qui ? 900 : 0);
  try {
    const c = qui ? (async () => { let r = await presto; if (!r || passaDa(r, p) > 20) r = await regioni.rientro(vecchio, { ...opzioni(), a: meta.p }, p, S.vel > 2 ? rotta : -1, at); return await buono(r) ? r : null; })().catch(() => null) : null; let nr = null, ne = null;
    const n = !c || rete ? altrove(p, rotta, c ? null : tutte) : null; n?.then((x) => { nr = x; }, (e) => { ne = e; });
    // vale il primo che arriva: il rientro se riporta quasi subito sul percorso di prima senza girarsi, altrimenti il calcolo nuovo con il traffico
    const subito = c && await Promise.race([c.then((x) => x && x.secondi < restava + 60 && !torna(x, rotta) ? x : mai), n ? n.then(() => null, () => mai) : mai, Promise.all([c, n?.catch(() => null)]).then(() => null), pausa(3500)]);
    if (!vivo()) return; if (subito && n && rete) { // la rete spesso risponde in un secondo: se conosce una strada migliore si dice subito quella, senza cambiare idea dopo
      const x = nr ?? await Promise.race([n.catch(() => null), pausa(1200)]); if (!vivo()) return; if (x && conviene(x.r, subito, 45) && !torna(x.r, rotta)) { cambia(x.r, x.fonte); annuncia(x.r, rotta); return; }
    }
    let r = subito || (nr ? null : await c); if (!vivo()) return;
    if (r && !subito && torna(r, rotta)) { // il telefono sa solo tornare indietro: si guarda se c'è una strada in avanti
      const x = nr ?? await Promise.race([n && !ne ? n.catch(() => null) : altrove(p, rotta, tutte).catch(() => null), pausa(6000)]); if (!vivo()) return; if (x && (!torna(x.r, rotta) || x.r.secondi < r.secondi)) { cambia(x.r, x.fonte); annuncia(x.r, rotta); return; }
    }
    if (r) { r.pedaggio ||= vecchio.pedaggio; cambia(r); annuncia(r, rotta); if (!subito || !regioni.nomi(p)) confronta(r, restava, n && !ne ? n : r.secondi > restava + 90 ? altrove(p, rotta, tutte) : null, io); }
    else { const x = nr ?? await (n && !ne ? n : altrove(p, rotta, tutte)); if (!vivo()) return; cambia(x.r, x.fonte); annuncia(x.r, rotta); if (/^Attenzione: il percorso passa|Torna indietro/.test(x.nota)) avviso(x.nota); }
  } catch (e) { if (vivo() && e.message !== 'annullato') avviso(tutte ? 'Non riesco a ricalcolare da qui: riprovo fra poco.' : 'Segnale debole: riprovo a ricalcolare fra poco.'); quieto = Date.now() + 2500; }
  finally { clearTimeout(dillo); if (io === turno) ricalcolo = rientrando = false; }
}
/** Le strade che servono per ricalcolare senza segnale: dove si è, lungo i prossimi settanta chilometri e all'arrivo se è vicino. */
async function stradeQui() {
  const p = S.qui; if (!p || S.opz.modo === 'piedi') return; const l = [p]; if (guida || percorsi[scelto]) { const r = percorsi[scelto], da = guida?.at ?? 0; for (let k = 5000; k <= 70000 && da + k < r.metri; k += 5000) l.push(puntoA(r, da + k).p); if (meta && r.metri - da < 90000) l.push(meta.p); }
  if (await regioni.strade(l) && guida) regioni.scalda();
}
setInterval(() => { if (guida && !demo && !document.hidden) stradeQui(); }, 60000);
// --- code in viaggio: la strada scelta conviene ancora? ---
let vigilato = 0, vigilo = false, proposta = null, detto = 0;
/** Ogni pochi minuti chiede di nuovo il traffico: corregge l'orario di arrivo e, se un'altra strada fa davvero risparmiare, la propone. Decide sempre chi guida. */
async function vigila(subito) {
  const r = guida?.r; if (!r || demo && !subito || vigilo || ricalcolo || !$('#domanda').hidden || document.hidden || !guida.su || !S.qui || S.opz.modo === 'piedi' || S.opz.panoramiche || !chiaveT() || navigator.onLine === false || !(r.metri - guida.at > coda.MINIMO) || !subito && Date.now() - vigilato < coda.OGNI) return;
  vigilo = true; vigilato = Date.now(); const io = turno, at = guida.at, qui = puntoA(r, at), p = qui.p, v = await chiuse(), chiedi = async (da, a, direzione) => { const x = await calcola({ ...opzioni(), da, a, direzione: S.vel > 2 || da !== p ? direzione : -1, alternative: 0, quanti: 3, attesa: 9000, code: true, soloTraffico: true }, chiaveT(), v, null); return x.rs; };
  try {
    const g = await coda.guarda(r, at, p, Math.round(qui.dir + 360) % 360, chiedi); if (!g || guida?.r !== r || io !== turno || ricalcolo || !guida.su || !$('#domanda').hidden) return; const { mia } = g, prima = quantoManca(), dopo = mia ? mia.secondi - Math.max(0, (guida.at - at) / Math.max(5, S.vel)) : prima;
    const soglia = Math.max(180, dopo * .05), costoMio = mia ? auto.costo(...(mia.tratti ?? [mia])) : null, buone = [], scelta = strategia && !strategia.veloce; // chi ha voluto una strada meno veloce non va disturbato, a meno che lì il traffico sia peggiorato
    for (const b of g.altre) if (b.secondi + soglia < (mia?.secondi ?? prima) && passaDa(b, p) < 40 && !torna(b, S.rotta) && !(vietata(b) && !(mia && vietata(mia))) && !(scelta && !(mia && mia.ritardo >= strategia.ritardo + 180 && pesa(b) < pesa(mia, costoMio)))) { const f = coda.bivio(b, coda.tra(r, at)); if (f != null && f > (guida.at - at) + Math.max(250, Math.min(45, S.vel) * 14)) buone.push(b); }
    if (mia) { const più = dopo - prima; correggi(dopo); if (!buone.length && più >= 300) avviso(`Traffico più avanti: arrivo alle ${oraBreve(Date.now() + dopo * 1000)}`); }
    const b = buone.sort((x, y) => x.secondi - y.secondi)[0]; if (!b || Date.now() - detto < 600000 && !subito) return;
    proponi(b, mia, at, (mia?.secondi ?? prima) - b.secondi, costoMio);
  } catch (e) { if (e.message !== 'annullato') { console.warn('traffico in viaggio', e); vigilato = Date.now() - coda.OGNI + 60000; } } finally { vigilo = false; }
}
/** Secondi che mancano secondo il percorso in uso. */
function quantoManca() { const g = guida, r = g.r, l = r.cum[g.seg] - r.cum[g.seg - 1]; return Math.max(0, r.secondi - r.time[g.seg - 1] - (l ? (r.time[g.seg] - r.time[g.seg - 1]) * (g.at - r.cum[g.seg - 1]) / l : 0)); }
/** Il tempo che manca diventa quello di adesso, senza toccare la strada né ripetere le indicazioni. */
function correggi(s) { const g = guida, r = g.r, m = quantoManca(), k = s / m; if (!(m > 60) || !(k > .4 && k < 4)) return; const t0 = r.secondi - m; for (let i = g.seg; i < r.time.length; i++) if (r.time[i] > t0) r.time[i] = t0 + (r.time[i] - t0) * k; r.secondi = t0 + s; }
function proponi(b, mia, at, guadagno, costoMio) {
  const c = coda.peggiore(mia, guida.r, at), min = Math.round(guadagno / 60), d = coda.diverso(b, coda.tra(guida.r, at)), n = coda.nome(b, d), cb = auto.costo(b), e = mia ? cb?.tot != null && costoMio?.tot != null ? costoMio.tot - cb.tot : (costoMio?.ped ?? 0) - (cb?.ped ?? 0) : 0, casello = b.pedaggio && mia && !mia.pedaggio;
  const titolo = c && c.minuti >= 3 ? `Coda ${coda.sulla(c.dove)}: ${c.minuti} minuti in più` : 'C’è una strada più veloce', testo = `${n && n !== c?.dove ? 'Passando ' + coda.perLa(n) + ' a' : 'Cambiando strada a'}rrivi ${min} minuti prima${Math.abs(e) >= .5 ? ` e spendi ${auto.soldi(Math.abs(e))} in ${e > 0 ? 'meno' : 'più'}` : ''}${casello ? ', con pedaggio' : ''}.`;
  detto = Date.now();
  domanda(titolo, 'Cambia strada', () => { if (!guida) return; if (S.qui && passaDa(b, S.qui, b.metri) < 40 && !(guida.at - at > 5000)) { turno++; cambia(b, 'traffico'); avviso(`Nuovo percorso: arrivo alle ${oraBreve(Date.now() + b.secondi * 1000)}`); } else rifai(S.qui, S.rotta); }, 'Resto qui', null, 25, testo); proposta = { r: b, nodo: $('#domanda').firstChild }; disegna(); parla(`${titolo}. ${testo}`);
}
setInterval(() => vigila(), 15000);
/** Gli itinerari anche mentre si guida, da dove si è adesso (qui si chiedono più alternative, perché fra loro ci sia anche la strada che si sta facendo): si apre toccando l'ora di arrivo, così il cruscotto resta com'è. Toccarne uno cambia strada. */
async function inViaggio() {
  const r = guida?.r; if (!r || S.opz.modo === 'piedi') return; const T0 = 'Itinerari', at = guida.at, lungo = puntoA(r, at), su = demo || guida.su || !S.qui, p = su ? lungo.p : S.qui, dir = Math.round((su ? lungo.dir : S.rotta) + 360) % 360, o = { ...S.opz, quanti: 5, attesa: 12000 }, k = chiaveT(), reg = regioni.calcolo() ? regioni : null;
  const vivo = () => guida?.r === r && D.open && D.dataset.pagina === T0, nota1 = (t) => el('p', { className: 'nota', textContent: t }); let mia = null, tutte = [], f = fonte, l = [];
  const prendi = (v) => { D.close(); if (v.x.r === mia || !guida) return; const b = v.x.r; if (guida.r !== r) { avviso('Nel frattempo il percorso è cambiato: riapri gli itinerari.'); return; } if (!demo && !(S.qui && passaDa(b, S.qui, b.metri) < 40)) { avviso('Il bivio è già passato: resti sulla strada di prima.'); return; } turno++; decidi(v, l, b); cambia(b, f); avviso(`Nuovo percorso: arrivo alle ${oraBreve(Date.now() + b.secondi * 1000)}`); };
  const mostra = () => {
    if (!vivo()) return; l = itinerari.scegli(tutte.map((x) => itinerari.voce(x, auto.costo(...(x.tratti ?? [x])))), S.conta); let i = mia ? l.findIndex((v) => v.x.r === mia || itinerari.uguali(v.x.r, mia)) : -1;
    if (mia && i >= 0) l[i] = { ...l[i], x: itinerari.voce(mia, auto.costo(...(mia.tratti ?? [mia]))) }; else if (mia) { l = l.slice(0, 3); i = l.push({ k: ['d', 'b', 'a', 'n', 'c'].find((x) => !l.some((v) => v.k === x)), nome: 'La tua scelta', anche: '', x: itinerari.voce(mia, auto.costo(...(mia.tratti ?? [mia]))) }) - 1; }
    const nomi = l.map((v, j) => j === i ? 'strada attuale' : '');
    finestra(T0, el('div', { className: 'strade', role: 'group', ariaLabel: T0 }, ...l.map((v, j) => tessera(v, l, j === i, () => prendi(v), nomi[j]))), nota1(l.length === 1 ? 'Da qui non trovo altre strade che abbiano senso.' : mia ? 'Tocca una strada per seguirla.' + (f === 'traffico' ? '' : ' Il traffico in tempo reale non è disponibile: i tempi delle altre strade sono quelli tipici di quest’ora.') : `Sulla strada di adesso arrivi alle ${oraBreve(Date.now() + quantoManca() * 1000)}. Toccane un’altra per seguirla.`));
  };
  finestra(T0, nota1('Cerco le strade da qui…')); vigilato = Date.now();
  try {
    const v = await chiuse(), chiedi = async (da, a, d) => {
      const q = { ...o, da, a, direzione: S.vel > 2 || demo || da !== p ? d : -1 }, sue = da === p && a === r.pts.at(-1) && Object.keys(strategia?.opz ?? {}).length ? calcola({ ...q, ...strategia.opz, quanti: 3 }, k, v, reg).catch(() => null) : null; // chi viaggia senza autostrade o senza pedaggi: la sua strada è fra queste
      const x = await calcola(q, k, v, reg), y = await sue; f = x.fonte; return [...x.rs, ...(y && y.fonte === f ? y.rs : [])];
    }, g = await coda.guarda(r, at, p, dir, chiedi); if (!vivo()) return; if (!g) throw new Error('nessuna strada');
    mia = g.mia ?? (su ? coda.resto(r, at, quantoManca()) : null); tutte = [...(mia ? [mia] : []), ...g.altre]; if (g.mia && f === 'traffico') correggi(mia.secondi - Math.max(0, (guida.at - at) / Math.max(5, S.vel))); mostra(); setTimeout(() => { if (vivo() && S.vel > 2) D.close(); }, 30000); // aperto per sbaglio mentre si guida, non deve restare davanti alla mappa
  } catch (e) { if (e.message !== 'annullato') console.warn('itinerari in viaggio', e); if (vivo()) { if (tutte.length) mostra(); else finestra(T0, nota1('Adesso non riesco a cercare altre strade. La guida continua su quella che hai scelto.')); } }
}
$('.ora-arrivo').onclick = inViaggio; $('.ora-arrivo').onkeydown = (e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); inViaggio(); } };
// la strada proposta resta sulla mappa finché c'è la domanda
new MutationObserver(() => { if (proposta && ($('#domanda').hidden || $('#domanda').firstChild !== proposta.nodo)) { proposta = null; disegna(); } }).observe($('#domanda'), { attributes: true, attributeFilter: ['hidden'], childList: true });
/** Conta strada e tempo dall'inizio della guida, per la velocità media e i chilometri totali. */
const Giro = { m: 0, s: 0, p: null, t: 0 }; const contaGiro = () => { Object.assign(Giro, { m: 0, s: 0, p: null, t: 0 }); };
function conta(p, v, acc, at, limite, ref) { const t = performance.now(); if (Giro.p && acc < 60) { const d = dist(Giro.p, p), vero = (t - Giro.t) / 1000, sec = demo ? d / Math.max(v, .1) : Math.min(30, vero), corre = d < 2000 && (demo || v > .6); if (corre) Giro.m += d; Giro.s += sec; auto.passo({ d: corre ? d : 0, s: demo ? sec : vero, salto: !demo && (d >= 2000 || vero > 20 && d > 200), at, limite, autostrada: /^(A|RA)\s?\d/.test(ref ?? '') }); } if (acc < 60 || !Giro.p) Giro.p = p; Giro.t = t; }
const numeroKm = (m) => m < 1000 ? Math.round(m / 10) * 10 + ' m' : (m / 1000).toLocaleString('it-IT', { maximumFractionDigits: m < 1e5 ? 1 : 0, minimumFractionDigits: m < 1e5 ? 1 : 0 }) + ' km';
new ResizeObserver(([e]) => { const h = $('#barra').offsetHeight; if (h) document.documentElement.style.setProperty('--barra', h + 'px'); }).observe($('#barra'));
async function segui(p, rotta, v, acc) {
  if (!demo && acc < 40) lascia(p); const s = guida.passo(p, rotta, v, acc);
  // un conto che non finisce non deve fermare tutti quelli dopo
  if (ricalcolo && performance.now() - daQuando > 16000) { turno++; ricalcolo = rientrando = false; quieto = 0; regioni.riparti(); }
  if (!demo && anticipo?.r === guida.r && (!ricalcolo || rientrando)) { const x = anticipo.sbagliata(p, rotta, v, acc, guida.at, guida.preciso); if (x && riprendi(x, p, rotta, s.secondi)) return segui(p, rotta, v, acc); }
  fattaFin(percorsi[scelto], s, p); muovi(s.p, s.dir); const refOra = [...percorsi[scelto].man].reverse().find((m) => m.at <= guida.at)?.ref; conta(s.p, v, acc, guida.at, s.limite, refOra);
  // chi non può girarsi subito non deve sentirselo ripetere
  if (s.di && (!s.di.startsWith('Appena puoi') || performance.now() - dettoGira > 30000)) { if (s.di.startsWith('Appena puoi')) dettoGira = performance.now(); parla(s.di); } mostraViaggio(s, s.p); if (s.resta > 0) controlli(guida.at, v, refOra, !!s.di);
  if (s.arrivato && riparte) { if (!ricalcolo && meta && Date.now() > quieto) rifai(p, rotta); return; } if (s.arrivato && finale) return dopoLaSosta(p, rotta) ? segui(p, rotta, v, acc) : undefined;
  if (s.arrivato) { const m = meta, ultimo = percorsi[scelto].pts.at(-1); if (!demo) storico.arrivato(m); avviso('Sei arrivato a destinazione'); const resta = !demo && S.opz.modo !== 'piedi' && dist(ultimo, m.p) > 70; fine(); if (resta) { aPiedi = m; mezzi(); } return; }
  if (s.fuori && !ricalcolo && meta && Date.now() > quieto) { rifai(p, rotta, s.secondi); return; }
  // al primo dubbio si comincia già a cercare come rientrare
  if (s.su) { if (!ricalcolo) sospetto = null; } else if (!demo && !ricalcolo && !sospetto && meta && v > 3 && rotta >= 0 && regioni.calcolo() && regioni.copre(p)) sospetto = regioni.rientro(guida.r, { ...opzioni(), a: meta.p }, p, rotta, guida.at).catch(() => null);
  const m = s.man, c = $('#cartello'); c.className = s.sterrato ? 's' : /^(A|RA)\s?\d/.test(m.ref ?? '') ? 'a' : '';
  if (!demo && s.fuori) { c.className = ''; c.innerHTML = '<div><svg viewBox="0 0 52 52" aria-hidden="true"><path d="M40 26a14 14 0 1 1-4-10M40 8v9h-9"/></svg><p style="margin:0"><b>Ricalcolo</b><span>Prosegui, cerco la strada da qui</span></p></div>'; $('#poi').textContent = ''; } else { c.innerHTML = `<div><svg viewBox="0 0 52 52" aria-hidden="true"><path d="${FRECCE[m.tipo] ?? FRECCE.dritto}"/></svg><p style="margin:0"><b></b><span></span></p></div>`; c.querySelector('b').textContent = metri(s.tra); c.querySelector('span').textContent = nomeVia(m) || (m.exit ? `Rotatoria, uscita ${m.exit}` : frase(m));
  $('#poi').textContent = s.poi && s.poi.at - m.at < 400 && s.tra < 600 ? 'poi ' + (nomeVia(s.poi) || frase(s.poi).toLowerCase()) : ''; }
  $('#limite').textContent = S.opz.modo !== 'piedi' && s.limite ? s.limite : ''; const k = Math.round(v * 3.6); $('#kmh b').textContent = k; $('#kmh').className = s.limite && k > s.limite + 5 ? 'troppo' : '';
  $('#arrivo').textContent = new Date(Date.now() + s.secondi * 1000).toLocaleTimeString('it-IT', { hour: 'numeric', minute: '2-digit' }); $('#resta').textContent = 'tra ' + tempo(s.secondi); $('#q-resta').textContent = numeroKm(s.resta); $('#q-tot').textContent = numeroKm(Giro.m + s.resta); $('#q-media').textContent = Giro.s > 5 ? Math.round(Giro.m / Giro.s * 3.6) : '–';
}
$('#b-fine').onclick = () => {
  const d = $('#domanda'), b = (t, f, pieno) => el('button', { type: 'button', className: pieno ? 'mini pieno' : 'mini', textContent: t, onclick: () => { clearTimeout(domanda.t); d.hidden = true; f?.(); } }); clearTimeout(domanda.t);
  d.replaceChildren(el('b', { textContent: 'Fermare il percorso?' }), el('div', {}, b('Ferma', fine, true), ...(finale ? [b('Salta la sosta', saltaSosta)] : []), b('Continua'))); d.hidden = false; domanda.t = setTimeout(() => { d.hidden = true; }, 12000);
}; $('#b-voce').onclick = () => { const d = $('#domanda'); if (!d.hidden && d.dataset.che === 'audio') { d.hidden = true; return; } pannelloAudio(); }; $('#b-voce').ariaPressed = S.voce;

// il contorno giallo serve a chi usa la tastiera, non a chi tocca lo schermo
addEventListener('keydown', (e) => { if (e.key === 'Tab') document.documentElement.classList.add('tasti'); }); addEventListener('pointerdown', () => document.documentElement.classList.remove('tasti'));

// --- pulsanti laterali ---
const scritta = () => { $('#b-3d').textContent = piano() ? '2D' : '3D'; }; scritta();
const scheda = (t, n, on, fai, figura) => { const b = el('button', { type: 'button', className: 'scheda' + (figura ? ' figura' : ''), onclick: fai }, ...(figura ? [el('img', { src: window.ANTEPRIME?.[figura] ?? `anteprime/${figura}.webp`, alt: '', width: 240, height: 130 })] : []), el('b', { textContent: t }), el('small', { textContent: n })); b.ariaPressed = on; return b; };
$('#b-3d').onclick = () => finestra('Da dove guardi', el('div', { className: 'due' }, ...Object.entries(VISTE).map(([k, [t, n]]) => scheda(t, n, S.vista === k, () => { S.vista = k; scrivi('vista', k); scritta(); D.close(); if (!guida) mezzo.nascosto = false; if (!guida) mappa.easeTo({ pitch: inclina(), ...(S.qui && S.segui ? { center: S.qui, zoom: vicino() } : {}), ...(k === 'nord' ? { bearing: 0 } : {}) }); }))), el('a', { className: 'link', href: panorama(S.qui ?? mappa.getCenter().toArray()), target: '_blank', rel: 'noopener', textContent: 'Foto reale della strada in cui ti trovi' }));
const zooma = (d) => { if (guida && S.segui) S.extra = Math.max(-5, Math.min(3, S.extra + d)); else if (libera) mappa.jumpTo({ zoom: Math.max(4, Math.min(20, mappa.getZoom() + d)) }); else mappa.easeTo({ zoom: mappa.getZoom() + d, duration: 250 }); };
$('#b-piu').onclick = () => zooma(.8); $('#b-meno').onclick = () => zooma(-.8);
$('#b-intero').onclick = () => { S.segui = false; tocco(); const b = new maplibregl.LngLatBounds(); (percorsi[scelto]?.pts ?? []).forEach((p) => b.extend(p)); if (!b.isEmpty()) abbraccia(b, { duration: 900, padding: steso.matches ? { left: aSinistra() + 80, top: 40, right: 80, bottom: 24 } : innerWidth > 800 ? { left: 470, top: 60, right: 90, bottom: 60 } : { left: 40, right: 80, top: 130, bottom: guida ? 130 : Math.min(innerHeight * .55, 430) } }); };
// --- comandi a voce: che cosa fa ogni frase. Ascolto, domande e risposte sono in assistente.js ---
const dico = (t) => assistente.rispondi(t), chiaro = (t) => t.replaceAll(' km', ' chilometri');
const versoOra = (q) => S.vel > 2 || demo ? Math.round(q.dir + 360) % 360 : -1, doveSono = () => { const p = guida ? puntoA(guida.r, guida.at) : { p: S.qui, dir: S.rotta }; return demo || guida?.su || !S.qui ? p : { p: S.qui, dir: S.rotta }; };
async function esegui(c) {
  const via = () => [viaOra.sigla, viaOra.nome].filter(Boolean).join(', ');
  if (c.az === 'niente') return; if (c.az === 'aiuto') { finestra('Che cosa puoi dire', ...Object.entries(comandi.ESEMPI).flatMap(([t, l]) => [el('h3', { textContent: t }), ...l.map((x) => el('p', { className: 'nota detta', textContent: '“' + x + '”' }))])); return; }
  if (c.az === 'ferma') { if (guida && !demo) assistente.chiedi('Fermo il percorso?', () => { if (guida) fine(); avviso('Percorso fermato'); }); else if (guida) { fine(); dico('Percorso fermato'); } else if (meta) { $('#itinerari button[aria-label="Chiudi"]')?.click(); dico('Va bene, annullato'); } else dico('Non c’è nessun percorso in corso'); return; }
  if (c.az === 'parti') { if (guida) dico('La guida è già partita'); else if (percorsi.length) { zitti(); parti(!!S.partenza); } else dico(meta ? 'Sto ancora calcolando il percorso' : 'Dimmi prima dove vuoi andare'); return; }
  if (c.az === 'voce') { accendiVoce(c.si); if (c.si) dico('Voce attivata'); else avviso('Voce spenta'); return; }
  if (c.az === 'dove') { viaQui(); const n = S.qui ? diario.nomeComune(S.qui) : '', ad = /^a/i.test(n) ? 'ad' : 'a'; dico(!S.qui ? 'Non ho ancora la tua posizione' : via() ? `Sei in ${via()}${n ? `, ${ad} ${n}` : ''}` : n ? `Sei ${ad} ${n}` : 'Qui non conosco il nome della via'); return; }
  if (c.az === 'quanto') { if (!guida) { dico(percorsi.length ? `${chiaro(metri(percorsi[scelto].metri))}, ${assistente.minuti(percorsi[scelto].secondi)}` : 'Non c’è nessun percorso in corso'); return; } dico(`Mancano ${voceMetri(guida.r.metri - guida.at)}, ${assistente.minuti(quantoManca())}. ${finale ? 'Alla sosta' : 'Arrivo'} alle ${$('#arrivo').textContent}`); return; }
  if (c.az === 'velox') { if (guida) segnalaMobile(); else dico('Puoi segnalare mentre la guida è attiva'); return; } if (c.az === 'chiusa') { if (guida) quiNonSiPassa(); else dico('Puoi segnalare mentre la guida è attiva'); return; }
  if (c.az === 'mezzo') { cambiaMezzo(c.k); dico({ auto: 'Modalità auto', moto: 'Modalità moto', piedi: 'Modalità a piedi' }[c.k]); return; } if (c.az === 'zoom') { zooma(c.d); return; }
  if (c.az === 'costo' || c.az === 'consumo' || c.az === 'autonomia') { dico(contiAVoce(c.az)); return; } if (c.az === 'curva') { dico(curvaAVoce()); return; } if (c.az === 'traffico') { dico(trafficoAVoce()); return; } if (c.az === 'ripeti') { dico(ripetiAVoce()); return; }
  if (c.az === 'punti') { dico(puntiAVoce(c.k, c.si)); return; } if (c.az === 'evita') { await evitaAVoce(c.k, c.si); return; }
  if (c.az === 'salta') { if (!guida) { if (sosta) { sosta = null; if (meta) vaiA(meta); else segnaTappa(); dico('Sosta tolta'); } else dico('Non c’è nessuna sosta'); } else if (finale) { await saltaSosta(); if (!finale) dico(`Sosta tolta: si va a ${meta.nome}`); } else dico('Non c’è nessuna sosta'); return; }
  if (c.az === 'altro') { if (!guida) { dico(lista.length > 1 ? 'Sono i riquadri in basso: tocca quello che vuoi' : meta ? 'Per questo viaggio ho trovato una strada sola' : 'Dimmi prima dove vuoi andare'); return; } if (S.opz.modo === 'piedi') { dico('A piedi c’è un percorso solo'); return; } assistente.chiudi(); inViaggio(); parla('Ecco le altre strade: tocca quella che vuoi.'); return; }
  if (c.az === 'vicini' && FERMI.includes(c.k)) { dico(puntiAVoce(c.k, true)); return; }
  if (c.az === 'sosta' || c.az === 'vicini' && guida) { await sostaAVoce(c); return; }
  if (c.az === 'vicini') { if (!c.primo) { if (c.eco && strada.dati.benzinai.length && S.qui) listaBenzinai(S.qui, 'e'); else cercaVicini(c.k); return; } if (!S.qui) { dico('Non ho ancora la tua posizione'); return; } avviso('Cerco il più vicino…'); try { const l = (await postiQui(c.k, S.qui))[0]; if (l) await verso(l, c.evita); else dico('Non ho trovato niente qui vicino'); } catch (e) { dico(e.message); } return; }
  if (c.a === 'casa' || c.a === 'lavoro') { const x = vivi([c.a])[0]; if (x) await verso(daVoce(x), c.evita); else dico(c.a === 'casa' ? 'Non hai ancora salvato Casa. Cerca l’indirizzo e tocca la stella.' : 'Non hai ancora salvato Lavoro. Cerca l’indirizzo e tocca la stella.'); return; }
  if (c.az === 'cerca' && guida) { dico('Non ho capito. Puoi dire: portami a, e il nome del posto. Oppure: che cosa posso dire?'); return; }
  if (c.az === 'cerca') { $('#q').value = c.a; box.hidden = false; $('#q').dispatchEvent(new Event('input')); return; }
  avviso('Cerco ' + c.a + '…'); const l = await luoghiDetti(c.a);
  if (!l.length) { dico('Non ho trovato ' + c.a); return; } if (guida || somiglia(c.a, l[0].nome + ' ' + (l[0].dove ?? ''))) { await verso(l[0], c.evita); return; } $('#q').value = c.a; mostra(l); dico('Ho trovato questi: tocca quello giusto');
}
const luoghiDetti = async (t) => { let l = []; try { await trova(t, new AbortController().signal, (x) => { l = x; }, true); } catch { /* si usa quello che è arrivato */ } return l; };
/** Destinazione detta a voce: a guida attiva si chiede conferma e si riparte, altrimenti si mostra e si aspetta "parti". */
async function verso(l, evita) {
  const senza = evita ? `, senza ${evita === 'caselli' ? 'pedaggi' : 'autostrade'}` : '', vai = async (inGuida) => { if (evita) { S.opz[evita] = true; scrivi('opz', S.opz); } if (guida) fine(); await vaiA(l); if (!percorsi.length) { dico('Non trovo un percorso per ' + l.nome); return; } if (inGuida) { parti(false); dico('Nuova destinazione: ' + l.nome + senza); return; } dico(`${l.nome}, ${assistente.minuti(percorsi[scelto].secondi)}${senza}.${senza ? ' Vale anche per i prossimi viaggi.' : ''} Tocca Parti, oppure dillo al microfono.`); };
  if (guida && !demo) { assistente.chiedi(`Cambio destinazione: ${l.dove?.startsWith(l.nome) ? l.dove : [l.nome, l.dove].filter(Boolean).join(', ')}${senza}. Va bene?`, () => vai(true)); return; } await vai(false);
}
/** I posti di quel tipo attorno a un punto, dal più vicino. */
async function postiQui(k, p) {
  let l = []; if (CATEGORIE[k]) { if (!DI_CASA.includes(k)) await Promise.race([punti.attorno(p, 25000).catch(() => {}), pausa(8000)]); l = fonti(p, 25000, [k]); if (k === 'farmacie') { const d = new Date(), a = l.filter((x) => strada.aperta(x.x, d) === 1); if (a.length) l = a; } }
  if (!l.length && k in UTILI) l = (await vicini(k, p)).map((x) => ({ ...x, k })); return l.sort((a, b) => dist(a.p, p) - dist(b.p, p)).map((x) => ({ ...luogo(x), k: x.k ?? k, x: x.x }));
}
/** I posti di quel tipo sulla strada ancora da fare, il più comodo per primo. Si guarda quanto si allunga davvero: in autostrada un posto vicino può essere lontano dall'uscita. Le urgenze si cercano attorno. */
async function postiDavanti(k, eco) {
  const r = guida.r, at = guida.at, D = strada.dati, d = new Date(), q = doveSono(), da = at + Math.max(300, Math.min(40, S.vel) * 20), fin = at + 45000, urgente = k === 'ps' || k === 'ospedali', prezzo = (x) => Math.abs(x.x?.prezzi?.[S.carburante] ?? 0);
  const inA = (q, at) => { if (inAutostrada(q, at)) return true; let i = 0, j = q.cum.length - 1; while (i < j) { const m = i + j >> 1; if (q.cum[m] < at) i = m + 1; else j = m; } return !!q.casello?.[i]; }; // la Variante di Valico non ha una sigla da autostrada, ma si paga
  const pezzi = [{ r, da, a: fin, o: 0 }]; if (finale && tratto2 && r.metri < fin) pezzi.push({ r: tratto2.r, da: 0, a: fin - r.metri, o: r.metri }); // chi ha già una sosta può volerne un'altra più avanti
  const sulla = (k, largo) => pezzi.flatMap((x) => {
    let i = 0, j; const q = x.r; while (i < q.pts.length - 2 && q.cum[i + 1] < x.da) i++; j = i + 1; while (j < q.pts.length - 1 && q.cum[j] < x.a) j++; const t = { pts: q.pts.slice(i, j + 1), cum: q.cum.slice(i, j + 1) }, lo = t.pts.map((p) => p[0]), la = t.pts.map((p) => p[1]), W = Math.min(...lo) - .04, E = Math.max(...lo) + .04, s = Math.min(...la) - .03, n = Math.max(...la) + .03;
    return strada.lungo(t, D[k].filter(({ p }) => p[0] > W && p[0] < E && p[1] > s && p[1] < n).map((z) => scritto(k, z)), largo).filter((v) => { const A = inA(q, v.at); return v.at >= x.da && (k === 'aree' ? A && v.lato > -25 && v.d < 400 : A ? v.x.x.autostrada && v.lato > -25 && v.d < 400 : !v.x.x.autostrada); }).map((v) => ({ ...v, at: v.at + x.o }));
  }).filter((v) => !finale || dist(v.x.p, meta.p) > 30), dai = (l) => l.map((v) => ({ ...luogo(v.x), k: v.x.k, x: v.x.x, at: v.at }));
  if (k === 'aree') return dai(sulla('aree', 400).slice(0, 1));
  if (k === 'benzinai') for (const largo of [400, 1500]) {
    let l = sulla(k, largo); if (eco) { l = l.filter((v) => prezzo(v.x)); const m = l.map((v) => prezzo(v.x)).sort((a, b) => a - b)[l.length >> 1]; l = l.filter((v) => prezzo(v.x) > m * .88).sort((a, b) => prezzo(a.x) - prezzo(b.x) || a.at - b.at).slice(0, 1); } if (l.length) return dai(l.slice(0, 2));
  }
  let l = [], lontano = r.metri > at + 70000 || !finale || !tratto2 ? puntoA(r, Math.min(r.metri, at + 70000)).p : puntoA(tratto2.r, Math.min(tratto2.r.metri, at + 70000 - r.metri)).p;
  if (!urgente && CATEGORIE[k]) {
    if (!D[k]) await Promise.race([punti.lungoStrada(r, at - 1500, fin).catch(() => {}), pausa(8000)]); const passi = pezzi.flatMap((x) => { const o = []; for (let m = x.da; m < Math.min(x.a, x.r.metri); m += m - da < 4000 && !x.o ? 120 : 400) o.push({ p: puntoA(x.r, m).p, at: m + x.o, A: inA(x.r, m) }); return o; }), c = Math.cos(q.p[1] * Math.PI / 180) * 111320, vicino = (p) => { let b = null, m = 1e9; for (const y of passi) { const e = Math.hypot((p[0] - y.p[0]) * c, (p[1] - y.p[1]) * 111320); if (e < m) { m = e; b = y; } } return b && m < 6000 ? { d: m, at: b.at, A: b.A } : null; };
    let t = (D[k]?.map((z) => scritto(k, z)) ?? punti.presiLungo([k])).flatMap((x) => { const v = vicino(x.p); return v && (!finale || dist(x.p, meta.p) > 30) ? [{ ...v, x, si: k === 'farmacie' ? strada.aperta(x.x, d) : 1 }] : []; }).filter((v) => v.si !== 0); if (t.some((v) => v.si === 1)) t = t.filter((v) => v.si === 1);
    const g = new Map(); for (const v of t.sort((a, b) => a.d - b.d)) { const z = Math.floor((v.at - at) / 3000), h = g.get(z) ?? []; if (h.length < ([8, 3][z] ?? 1)) g.set(z, [...h, v]); } l = [...g.values()].flat(); if (k === 'bar' || k === 'ristoranti') l.push(...sulla('aree', 400).slice(0, 2).map((v) => ({ ...v, d: 0, A: false }))); // in autostrada il bar è nell'area di servizio
    l = l.sort((a, b) => a.at + a.d * 4 + (a.A ? 20000 : 0) - b.at - b.d * 4 - (b.A ? 20000 : 0)).slice(0, 24); l = dai(l);
  }
  if (!l.length) l = (await postiQui(k, q.p)).slice(0, 8); if (l.length < 2 || navigator.onLine === false) return l.slice(0, 2);
  const t = await tempiSosta({ ...opzioni(), da: q.p, direzione: versoOra(q), a: lontano }, l.map((x) => x.p)).catch((e) => { console.warn('tempi delle soste', e.message); return null; }); if (!t?.some(Boolean)) return l.slice(0, urgente ? 3 : 2);
  const costo = (x) => !x ? 1e9 : urgente ? x.va : x.piu + x.va * .3; return l.map((x, i) => [costo(x.k === 'aree' ? { va: (x.at - at) / 28, piu: 60 } : t[i]), x]).sort((a, b) => a[0] - b[0]).slice(0, 2).map((x) => x[1]); // fra i due migliori decide la strada vera, con il traffico
}
/** Quanto si allunga il viaggio passando di lì, con la strada vera: { metri, va, piu }. */
async function deviazione(x) {
  const arrivo = finale ?? meta, q = doveSono(), v = await chiuse(), reg = regioni.calcolo() ? regioni : null, ora = quantoManca() + (finale && tratto2 ? tratto2.r.secondi : 0);
  const [a, b] = await Promise.all([daQui({ ...opzioni(), da: q.p, a: x.p, direzione: versoOra(q), alternative: 0 }, chiaveT(), v, reg, Scia, 480), secondoTratto(x, arrivo)]); return { metri: a.r.metri, va: a.r.secondi, piu: finale && !tratto2 ? null : a.r.secondi + b.r.secondi - ora };
}
const corto = (t) => t.length > 42 ? t.slice(0, t.lastIndexOf(' ', 42) > 12 ? t.lastIndexOf(' ', 42) : 42) : t, chiamato = (x) => { const n = x.k && x.k !== 'benzinai' && !/\s/.test(x.nome) ? diario.nomeComune(x.p) : ''; return corto(x.nome) + (n ? ` ${/^a/i.test(n) ? 'ad' : 'a'} ${n}` : ''); }; // «Farmacia» da sola non dice quale
async function sostaAVoce(c) {
  if (!c.k && !c.a) { assistente.scegli('Dove vuoi fermarti?', [['Benzinaio', 'sosta dal benzinaio'], ['Bar', 'sosta al bar'], ['Area di servizio', 'sosta in area di servizio'], ['Farmacia', 'sosta in farmacia']]); return; }
  if (!guida) { if (c.k && !meta) { cercaVicini(c.k); return; } const l = c.k ? await postiQui(c.k, S.qui ?? meta.p) : c.a === 'casa' ? vivi(['casa']).map(daVoce) : await luoghiDetti(c.a); if (!l.length) { dico(c.a === 'casa' ? 'Non hai ancora salvato Casa' : 'Non ho trovato niente'); return; } await aggiungiSosta(l[0]); dico(`Sosta a ${l[0].nome}`); return; }
  const r = guida.r, nome = c.k ? (CATEGORIE[c.k]?.[0] ?? UTILI[c.k]?.[0] ?? '').replace(/^[A-Z](?=[a-z])/, (x) => ['poste', 'intesa', 'inpost'].includes(c.k) ? x : x.toLowerCase()) : '', l = c.k ? await postiDavanti(c.k, c.eco) : c.a === 'casa' ? vivi(['casa']).map(daVoce) : (await luoghiDetti(c.a)).slice(0, 1);
  if (guida?.r !== r && !guida) return; if (!l.length) { dico(c.a === 'casa' ? 'Non hai ancora salvato Casa. Cerca l’indirizzo e tocca la stella.' : c.k ? `Lungo la strada non trovo ${nome}` : 'Non ho trovato ' + c.a); return; }
  const g = await Promise.all(l.map((x) => Promise.race([deviazione(x).catch(() => null), pausa(10000)]))); if (!guida) return; const urgente = c.k === 'ps' || c.k === 'ospedali'; let i = 0; g.forEach((x, j) => { if (x && (!g[i] || (urgente ? x.va < g[i].va : x.piu < g[i].piu - 120))) i = j; });
  const x = l[i], q = g[i], d = q ? q.metri : dist(doveSono().p, x.p), note = [c.k === 'benzinai' && x.x?.prezzi?.[S.carburante] ? strada.scritta(x.x, S.carburante).replace(' ', ' a ') : '', c.k === 'farmacie' && x.x ? { 1: 'aperta adesso' }[strada.aperta(x.x)] ?? 'non so se è aperta' : ''].filter(Boolean);
  assistente.chiedi(`${[chiamato(x), ...(c.a && c.a !== 'casa' && x.dove ? [x.dove] : []), 'tra ' + voceMetri(d), ...note].join(', ')}${q ? `: ${urgente || q.piu === null ? `ci arrivi in ${assistente.minuti(q.va)}` : assistente.inPiu(q.piu)}` : ''}. ${finale ? `Ci fermiamo qui invece che a ${corto(meta.nome)}?` : 'Ci fermiamo?'}`, () => aggiungiSosta(x), urgente ? 'Per un’emergenza chiama il 112.' : '');
}
/** Autostrade e pedaggi: in viaggio si cerca prima la strada nuova, si dice quanto cambia e si aspetta il sì. */
async function evitaAVoce(k, si) {
  const nome = k === 'caselli' ? 'i pedaggi' : 'le autostrade', senza = k === 'caselli' ? 'Senza pedaggi' : 'Senza autostrade'; if (S.opz.modo === 'piedi') { dico('A piedi le autostrade non si usano'); return; }
  if (!guida) { S.opz[k] = si; if (!si) S.opz.caselli = S.opz.autostrade = false; scrivi('opz', S.opz); if (meta) vaiA(meta); dico(si ? `Va bene, evito ${nome}. Vale anche per i prossimi viaggi.` : 'Va bene, uso anche le autostrade'); return; }
  const o = opzioni(), r = guida.r, at = guida.at, resta = coda.resto(r, at, quantoManca()), ce = k === 'caselli' ? !!resta.pedaggio : itinerari.quota(resta) >= .01; if (si && o[k] && !ce) { dico(`Sto già evitando ${nome}`); return; } if (!si && !o.autostrade && !o.caselli) { dico('Le autostrade le sto già usando, quando convengono'); return; }
  const opz = si ? { ...strategia?.opz, [k]: true } : { autostrade: false, caselli: false }, tieni = (r2, uscita = 0) => { strategia = { k: 'v', nome: 'La tua scelta', ritardo: 0, ...strategia, r: r2, veloce: !si, opz, uscita }; };
  const dopoSosta = () => { if (finale) secondoTratto(meta, finale).then((b) => { if (finale) { tratto2 = b; disegna(); } }).catch(console.warn); }, davanti = k === 'caselli' ? 'non ci sono pedaggi' : 'non ci sono autostrade';
  if (si && !ce) { tieni(r); const poi = finale && tratto2 && (k === 'caselli' ? tratto2.r.pedaggio : itinerari.quota(tratto2.r) >= .01); if (poi) dopoSosta(); dico(poi ? `Fino alla sosta ${davanti}. Dopo ${k === 'caselli' ? 'li' : 'le'} evito.` : `Davanti a te ${davanti}. Se la strada cambia, ${k === 'caselli' ? 'li' : 'le'} evito.`); return; }
  const q = doveSono(), x = await daQui({ ...S.opz, ...opz, da: q.p, a: meta.p, direzione: versoOra(q), alternative: 0 }, chiaveT(), await chiuse(), regioni.calcolo() ? regioni : null, Scia, 480); if (!guida) return; const n = x.r, [ora, mia] = itinerari.dentro(resta, k === 'caselli'), [m, p] = itinerari.dentro(n, k === 'caselli'), esce = mia > 0 && p > 0 && p < ora - 1000 ? p : 0; // chi c'è già dentro esce alla prima uscita utile
  if (si && m - esce >= Math.max(500, n.metri * .01)) { dico(`Da qui non trovo una strada ${k === 'caselli' ? 'senza pedaggi' : 'senza autostrade'}`); return; }
  assistente.chiedi(`${esce > 300 ? `Si esce tra ${voceMetri(esce)}. ` : ''}${si ? senza : 'Con le autostrade'} arrivi ${finale ? 'alla sosta ' : ''}alle ${oraBreve(Date.now() + n.secondi * 1000)}, ${assistente.confronto(n.secondi - quantoManca())}. Cambio strada?`, async () => {
    if (!guida) return; const era = strategia, p = doveSono(), v = guida.r; tieni(n, esce); if (v === r && passaDa(n, p.p, n.metri) < 40) { turno++; cambia(n, x.fonte); avviso(`Nuovo percorso: arrivo alle ${$('#arrivo').textContent}`); dopoSosta(); return; }
    await rifai(p.p, p.dir); if (guida?.r === v && !ricalcolo) { strategia = era; avviso('Non trovo la strada adesso: il viaggio resta com’era.'); return; } dopoSosta(); // il bivio è già passato: la strada si rifà da qui
  });
}
/** Quanto si spende e quanto si consuma: sempre stime, come nella pagina dei consumi. */
function contiAVoce(che) {
  const E = assistente.euro, x = auto.conti(); if (S.opz.modo === 'piedi') return 'A piedi non si spende niente';
  if (!guida || !x) { const c = percorsi[scelto] ? auto.costo(percorsi[scelto], tratto2?.r) : null; if (!percorsi[scelto]) return 'Dimmi prima dove vuoi andare'; if (!c?.v) return `${c?.ped ? `Circa ${E(c.ped)} di pedaggio. ` : ''}Per il carburante dimmi che veicolo hai, dal menu Il mio veicolo.`; if (che === 'autonomia') return 'L’autonomia te la dico durante il viaggio'; return che === 'consumo' ? `Circa ${auto.quantita(c.q, c.f)}` : c.p ? `Circa ${E(c.tot - c.ped)} di ${auto.nomeCarburante(c).toLowerCase()}${c.ped ? ` e ${E(c.ped)} di pedaggio` : c.senza ? '. Il pedaggio qui non riesco a stimarlo' : ', nessun pedaggio'}` : `Circa ${auto.quantita(c.q, c.f)}`; }
  if (che === 'autonomia') { if (!x.au) return 'L’autonomia la so dopo un pieno segnato'; const a = x.au.km - x.resta / x.media * 100; return `Puoi fare ancora circa ${Math.round(Math.max(0, x.au.km) / 10) * 10} chilometri. ${a > 40 ? 'Bastano per arrivare' : 'Prima di arrivare conviene fare rifornimento'}`; }
  if (che === 'consumo' || !x.p) return `Circa ${auto.quantita(x.q + x.resta, x.f)} in tutto. ${x.q < .05 ? 'Finora quasi niente' : `Finora ${auto.quantita(x.q, x.f)}`}`;
  return `Circa ${E((x.q + x.resta) * x.p)} di ${auto.quantita(1, x.f).split(' di ')[1] ?? 'corrente'}${x.ped > 0 ? ` e ${E(x.ped)} di pedaggio` : ', nessun pedaggio'}. Finora hai speso ${E(x.q * x.p + x.pagato)}`;
}
function curvaAVoce() {
  if (!guida) return 'Te lo dico durante il viaggio'; const r = guida.r, at = guida.at; if (S.opz.modo === 'piedi') return 'A piedi non guardo le curve'; const C9 = D3.r === r && D3.curve && !D3.curve.soloTornanti ? D3.curve : new tornanti.Curve(r); C9.avanti(at);
  const c = C9.forti.find((x) => x.da > at), g = D3.r === r ? D3.pendii.find((x) => x.da > at && !x.no) : null; if (g && (!c || g.da < c.da)) return `${tornanti.frasePendio(g, g.da - at).split('. ')[0]}. È una stima dal terreno`;
  if (!c) return C9.fin >= r.metri ? 'Fino all’arrivo non vedo curve strette' : `Nei prossimi ${Math.floor((C9.fin - at) / 1000)} chilometri non vedo curve strette`; return `${tornanti.nome(c)} tra ${voceMetri(c.da - at)}${c.serie && c.serie.indexOf(c) === 0 ? `, poi altre ${c.serie.length - 1} vicine` : ''}`;
}
function trafficoAVoce() { const r = percorsi[scelto]; if (!r) return 'Dimmi prima dove vuoi andare'; if (fonte !== 'traffico') return 'Adesso non ho il traffico in tempo reale'; return r.ritardo >= 60 ? `C’è traffico: circa ${assistente.minuti(r.ritardo)} di ritardo sul percorso` : 'La strada è scorrevole'; }
function ripetiAVoce() { if (!guida) return 'Non c’è nessun percorso in corso'; const r = guida.r, m = r.man.find((x) => x.tipo !== 'parti' && x.at > guida.at + 1) ?? r.man.at(-1), f = frase(m); return m.tipo === 'arrivo' ? `Tra ${voceMetri(m.at - guida.at)} arrivi ${finale ? 'alla sosta' : 'a destinazione'}` : `Tra ${voceMetri(m.at - guida.at)}, ${f[0].toLowerCase()}${f.slice(1)}`; }
/** Accende o spegne i simboli di una categoria, o tutti insieme. Riaccendendo tutto tornano quelli di prima. */
function puntiAVoce(k, si) {
  if (!k) { if (si) { const l = PUNTI.prima?.length ? PUNTI.prima : ACCESE; for (const x of l) PUNTI.on[x] = true; PUNTI.prima = null; } else { const l = Object.keys(CATEGORIE).filter((x) => PUNTI.on[x]); if (l.length) PUNTI.prima = l; for (const x of Object.keys(CATEGORIE)) PUNTI.on[x] = false; } salvaPunti(); return si ? 'Punti accesi sulla mappa' : 'Punti spenti. Per riaccenderli di’: mostra i punti'; }
  const n = ALTRE[k] ?? CATEGORIE[k][0]; if (ALTRE[k]) { S.mostra[k] = si; scrivi('altri', S.mostra); accendi(k); contaPunti(); } else { PUNTI.on[k] = si; salvaPunti(); } return si ? `${n}: accesi sulla mappa${k === 'semafori' ? '. So dove sono, non se sono verdi o rossi' : ''}` : `${n}: spenti`;
}
/** Durante la guida: voce accesa o spenta e volume. La musica delle altre app una pagina non può comandarla. */
function accendiVoce(si) { S.voce = si; scrivi('voce', si); $('#b-voce').ariaPressed = si; if (!si) zitti(); }
const cursoreVoce = () => { const f = () => 'Volume della voce: ' + (S.forza > 105 ? 'più forte' : S.forza < 95 ? 'più bassa' : 'normale'), t = el('span', { textContent: f() }), i = el('input', { type: 'range', min: 20, max: S.vocePiu.pacchetto ? 200 : 100, step: 5, value: S.forza, ariaLabel: 'Volume della voce', oninput: () => { S.forza = +i.value; t.textContent = f(); }, onchange: () => { scrivi('forzaVoce', S.forza); pacchetti.volume(S.forza / 100); if (S.voce || !guida) { zitti(); pronuncia(PROVA); } } }); return el('label', { className: 'regola' }, t, i); };
function pannelloAudio() {
  const d = $('#domanda'); clearTimeout(domanda.t); d.dataset.che = 'audio'; d.replaceChildren(el('b', { textContent: 'Voce della guida' }), tab({ si: 'Accesa', no: 'Spenta' }, S.voce ? 'si' : 'no', (k) => { accendiVoce(k === 'si'); pannelloAudio(); }), cursoreVoce(), el('button', { type: 'button', className: 'mini', style: 'width:100%;margin-top:10px', textContent: 'Prova la voce', onclick: () => { zitti(); pronuncia(PROVA); } }), ...(navigator.audioSession ? [el('b', { textContent: 'Musica mentre parla', style: 'margin-top:10px' }), tab({ auto: 'Automatica', uguale: 'Uguale', pausa: 'In pausa' }, S.musica, (k) => { S.musica = k; scrivi('musica', k); canale(); pannelloAudio(); })] : []), el('button', { type: 'button', className: 'mini', style: 'width:100%;margin-top:10px', textContent: 'Chiudi', onclick: () => { d.hidden = true; } })); d.hidden = false;
}
pacchetti.volume(S.forza / 100);
const esempi = () => guida ? [['Quanto manca?'], ['Sosta dal benzinaio'], S.opz.modo === 'piedi' ? ['Dove sono?'] : ['Evita le autostrade']] : meta ? [['Parti'], ['Quanto mi costerà?'], ['Altro percorso']] : [['Portami a casa'], ['Cerca un benzinaio'], ['Che cosa posso dire?']];
const tastiVoce = () => guida ? [['Benzinaio vicino', 'sosta dal benzinaio'], ['Farmacia', 'sosta in farmacia'], ['Pronto soccorso', 'sosta al pronto soccorso'], ['Quanto manca?'], ...(S.opz.modo === 'piedi' ? [['Dove sono?'], ['Ripeti']] : [opzioni().autostrade ? ['Usa le autostrade'] : ['Evita autostrade', 'evita le autostrade'], ['Altro percorso']])] : [['Portami a casa'], ['Benzinaio vicino', 'cerca un benzinaio'], ['Farmacia', 'cerca una farmacia'], ['Pronto soccorso', 'cerca il pronto soccorso'], ['Dove sono?'], ['Che cosa posso dire?']];
assistente.avvia({ canale, zitti, pronuncia, avviso, esegui, esempi, tasti: tastiVoce, nota: () => guida ? '' : 'Per un indirizzo tocca “Dove vai?”: sulla tastiera del telefono c’è il microfono.', libera: () => { const s = navigator.audioSession; if (s) try { s.type = 'auto'; } catch { /* decide il sistema */ } },
  parlando: () => !!lettore.ora || lettore.coda.length > 0 || pacchetti.suona() || !!window.speechSynthesis?.speaking, cenno: async () => { zitti(); leggiVoce('Dimmi'); await pausa(250); for (let k = 0; k < 14 && (lettore.ora || window.speechSynthesis?.speaking); k++) await pausa(100); } });
for (const b of document.querySelectorAll('.microfono')) b.onclick = () => { D.close(); assistente.parte(); };
$('#b-qui').onclick = () => { S.segui = true; toccata = -1e9; S.extra = 0; S.manuale = false; gps(true); if (S.qui) mappa.easeTo({ center: S.qui, zoom: Math.max(vicino(), mappa.getZoom()), pitch: inclina() }); };
const D = $('#finestra'), scrive = () => D.contains(document.activeElement) && document.activeElement.matches('input[type=text],input[type=search],input[type=email],textarea');
// si chiude toccando fuori: lo spazio vuoto fra un campo e l'altro è ancora dentro, e con la tastiera aperta il primo tocco chiude solo quella
let giuFuori = false, mossa = 0; const fuori = (e, f = D) => { const r = f.getBoundingClientRect(); return e.target === f && (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom); };
D.addEventListener('pointerdown', (e) => { giuFuori = fuori(e) && !scrive(); }); D.addEventListener('click', (e) => { if (giuFuori && fuori(e) && Date.now() - mossa > 500) D.close(); giuFuori = false; });
// con la tastiera del telefono la finestra sale in cima e si accorcia: il campo e i risultati restano visibili
const conTastiera = () => { const v = window.visualViewport, si = !!v && matchMedia('(pointer:coarse)').matches && D.open && scrive(); if (si || D.classList.contains('tastiera')) mossa = Date.now(); D.classList.toggle('tastiera', si); D.style.top = si ? Math.round(v.offsetTop + 8) + 'px' : ''; D.style.maxHeight = si ? Math.round(v.height - 16) + 'px' : ''; };
let calma = 0; const fraPoco = () => { clearTimeout(calma); calma = setTimeout(conTastiera, 350); }; // non si sposta mentre il dito sta ancora toccando un risultato
D.addEventListener('focusin', () => scrive() ? conTastiera() : fraPoco()); D.addEventListener('focusout', fraPoco); D.addEventListener('close', () => { setTimeout(conTastiera); chiudiVetrina(); }); for (const n of ['resize', 'scroll']) window.visualViewport?.addEventListener(n, () => { if (D.classList.contains('tastiera')) conTastiera(); });
// iPhone ingrandisce la pagina quando si tocca un campo: qui serve solo la mappa grande, non la pagina
if (IPHONE) $('meta[name=viewport]').content += ',maximum-scale=1';
function finestra(titolo, ...c) { if (titolo !== 'Garage') chiudiVetrina(); D.dataset.pagina = titolo; D.replaceChildren(el('div', { className: 'testa' }, el('h2', { textContent: titolo }), el('button', { type: 'button', ariaLabel: 'Chiudi', innerHTML: '<svg viewBox="0 0 20 20"><path d="M4 4l12 12M16 4L4 16"/></svg>', onclick: () => D.close() })), ...c); if (!D.open) D.showModal(); }
$('#b-stile').onclick = function aspetto() {
  const N = { tramonto: 'Al tramonto', sempre: 'Sempre', mai: 'Mai', orario: 'A orario' }, prima = S.stile, cambia = () => { scrivi('stile', S.stile); scrivi('notte', S.notte); if (stileOra() !== mostrato) cambiaStile(); else if (S.stile !== prima) { cambiaStile(!!guida); if (leggera && ['satellite', 'rilievo'].includes(S.stile)) avviso(S.palazzi === 'mai' ? 'In viaggio hai scelto la mappa semplice: lo vedi quando finisci' : 'Lo vedi in città: fuori, in viaggio, resta la mappa semplice'); } aspetto(); };
  const ora = (k, t) => { const i = el('input', { type: 'time', value: S.notte[k], ariaLabel: t, onchange: () => { if (i.value) { S.notte[k] = i.value; cambia(); } } }); return el('label', { className: 'ora' }, t, i); }, [alba, tramonto] = sole(S.qui ?? [12.5, 42.3]), h = (d) => d.toLocaleTimeString('it-IT', { hour: 'numeric', minute: '2-digit' });
  finestra('Aspetto della mappa', el('div', { className: 'due' }, ...Object.entries(SFONDI).map(([k, [t, n]]) => scheda(t, n, S.stile === k, () => { S.stile = k; cambia(); }, k))),
    el('h3', { textContent: 'Palazzi 3D e satellite in viaggio' }), el('div', { className: 'tre' }, ...Object.entries({ auto: 'Automatico', sempre: 'Sempre', mai: 'Spenti' }).map(([k, t]) => { const b = el('button', { type: 'button', textContent: t, onclick: () => { S.palazzi = k; scrivi('palazzi', k); if (k === 'auto') confine.riparti(); guardaCitta(); decidiAspetto(); aspetto(); } }); b.ariaPressed = S.palazzi === k; return b; })), el('p', { className: 'nota', textContent: { auto: 'In città li vedi come adesso. Fuori la mappa diventa semplice e il telefono fa meno fatica.', sempre: 'Restano accesi per tutto il viaggio, anche fuori città. Il telefono consuma di più.', mai: 'In viaggio la mappa è sempre semplice. Da fermo resta lo stile che hai scelto.' }[S.palazzi] }),
    el('h3', { textContent: 'Modalità notturna' }), el('p', { className: 'nota', style: 'margin:0 0 8px', textContent: 'Scurisce lo stile che hai scelto, anche il satellite.' }), el('div', { className: 'tre' }, ...Object.entries(N).map(([k, t]) => { const b = el('button', { type: 'button', textContent: t, onclick: () => { S.notte.modo = k; cambia(); } }); b.ariaPressed = S.notte.modo === k; return b; })),
    ...(S.notte.modo === 'orario' ? [el('div', { className: 'ore' }, ora('da', 'Dalle'), ora('a', 'Alle'))] : S.notte.modo === 'tramonto' ? [el('p', { className: 'nota', textContent: `Oggi si scurisce alle ${h(tramonto)} e torna chiara alle ${h(alba)}.` })] : []),
    el('h3', { textContent: 'Traffico' }), interruttoreTraffico(aspetto), legenda(),
    el('h3', { textContent: 'Punti sulla mappa' }), el('button', { type: 'button', className: 'mini', textContent: `Scegli che cosa vedere (${accese()} accese)`, onclick: () => { D.close(); menuPunti(); } }));
};
let vetrina = null;
/** Chiuso il Garage, la memoria grafica dei veicoli in miniatura torna al telefono: riaprendolo si ridisegnano. */
function chiudiVetrina() { const v = vetrina; if (!v) return; vetrina = null; for (const g of Object.values(v.m)) svuota(g); v.s.environment?.dispose(); v.r.dispose(); v.r.forceContextLoss(); v.r.domElement.width = v.r.domElement.height = 1; }
async function anteprime(celle) { // un solo disegnatore per tutte le miniature
  vetrina ??= (() => { const r = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true }); r.setSize(300, 200); r.toneMapping = THREE.ACESFilmicToneMapping; const s = new THREE.Scene(); s.environment = ambiente(r); const l = new THREE.DirectionalLight('#fff', 1.8); l.position.set(3, 6, 4); s.add(l); return { r, s, c: new THREE.PerspectiveCamera(24, 1.5, .1, 60), l: new GLTFLoader(), m: {} }; })();
  const v = vetrina; for (const [k, cv] of celle) { const g = (v.m[k] ??= (await v.l.loadAsync(`assets/modelli/${k}.glb`)).scene), col = S.colore[k] ?? '#59656c'; if (vetrina !== v) { svuota(g); return; } g.traverse((o) => { if (o.isMesh) { if (o.material.name === 'vernice') o.material.color.set(col); o.renderOrder = o.material.name === 'ombra' ? 0 : o.material.transparent ? 2 : 1; } }); v.s.add(g); const d = ['moto', 'piedi'].includes(k) ? 5.4 : 8; v.c.position.set(-d * .62, d * .26, -d * .74); v.c.lookAt(0, ['moto', 'piedi'].includes(k) ? .88 : .66, 0); v.r.render(v.s, v.c); v.s.remove(g); cv.getContext('2d').clearRect(0, 0, 300, 200); cv.getContext('2d').drawImage(v.r.domElement, 0, 0, 300, 200); }
}
$('#b-garage').onclick = function garage() {
  const att = usato(), celle = [], lista = { ...AUTO, moto: 'Moto', piedi: 'A piedi' };
  const g = el('div', { className: 'griglia' }, ...Object.entries(lista).map(([k, t]) => { const cv = el('canvas', { width: 300, height: 200 }); celle.push([k, cv]); const b = el('button', { type: 'button', onclick: () => { if (k in AUTO) { S.auto = k; S.opz.modo = 'auto'; scrivi('auto', k); } else S.opz.modo = k; scrivi('opz', S.opz); mezzo.carica(usato(), tinta()); mezzi(); garage(); } }, cv, S.nomi[k] || t); b.ariaPressed = att === k; return b; }));
  const dai = (c) => { S.colore[att] = c; scrivi('colore', S.colore); mezzo.carica(att, c); };
  const libero = el('input', { type: 'color', value: tinta(), ariaLabel: 'Colore libero', oninput: (e) => dai(e.target.value), onchange: garage });
  const nome = el('input', { type: 'text', value: S.nomi[att] || lista[att], ariaLabel: 'Nome del veicolo', maxLength: 30, onchange: () => { S.nomi[att] = nome.value.trim(); scrivi('nomi', S.nomi); garage(); } });
  finestra('Garage', auto.schedaGarage(), nome, el('div', { className: 'colori' }, ...COLORI.map((c) => { const b = el('button', { type: 'button', ariaLabel: 'Colore ' + c, onclick: () => { dai(c); garage(); } }); b.style.background = c; b.ariaPressed = tinta() === c; return b; }), libero), g); anteprime(celle);
};
const privacyUI = () => el('a', { className: 'link', href: 'privacy.html', target: '_blank', rel: 'noopener', textContent: 'Privacy e condizioni', onclick: leggiCondizioni });
/** Le condizioni si leggono sopra la finestra aperta: chiudendole si torna dov'eri, con le scelte già fatte. Dall'app sulla schermata Home di iPhone una scheda nuova non ha il tasto per tornare. */
async function leggiCondizioni(e) {
  if (!/^https?:$/.test(location.protocol)) return; e.preventDefault(); // dal file sul computer resta la scheda nuova
  const testo = el('div', { className: 'testo' }, el('p', { className: 'nota', textContent: 'Carico…' })), P = el('dialog', { className: 'legge', onclose: () => P.remove(), onclick: (t) => { if (fuori(t, P)) P.close(); } }, el('h2', { textContent: 'Privacy e condizioni' }), testo, el('div', { className: 'torna' }, el('button', { type: 'button', className: 'grande', textContent: 'Torna indietro', onclick: () => P.close() })));
  P.ariaLabel = 'Privacy e condizioni'; document.body.append(P); P.showModal(); P.scrollTop = 0;
  try {
    const r = await fetch('privacy.html', { cache: 'no-cache', signal: AbortSignal.timeout(12000) }), m = r.ok ? new DOMParser().parseFromString(await r.text(), 'text/html').querySelector('main') : null; if (!m) throw Error('condizioni non trovate');
    for (const x of m.querySelectorAll('script,h1,.torna')) x.remove(); for (const x of m.querySelectorAll('h2')) { const h = el('h3'); h.append(...x.childNodes); x.replaceWith(h); } for (const x of m.querySelectorAll('a[href^=http]')) { x.target = '_blank'; x.rel = 'noopener'; } testo.replaceChildren(...m.childNodes);
  } catch { testo.replaceChildren(el('p', { className: 'nota', textContent: 'Per leggerle serve internet. Riprova quando sei collegato.' })); }
}
/** Dà un file alla persona: su iPhone con il foglio di condivisione, altrove lo scarica. */
async function consegna(f) { if (IPHONE && navigator.canShare?.({ files: [f] })) await navigator.share({ files: [f] }); else { const u = URL.createObjectURL(f); el('a', { href: u, download: f.name }).click(); setTimeout(() => URL.revokeObjectURL(u), 30000); } }
/** Un file con quello che c'è su questo dispositivo e, per chi è iscritto, sul sito. */
/** Riprende quello che c'è in un file salvato con «Scarica i miei dati», qui o nell'app Android. Quello che c'è già non si conta due volte. */
function riprendiDati(testo) {
  let j; try { j = JSON.parse(testo); } catch { throw new Error('Questo file non si legge.'); } if (j?.app !== 'partiora-dati') throw new Error('Non è un file completo di PartiOra: salvalo con “Scarica i miei dati”, dalla versione 2.10 in su.');
  const quanti = () => [quantiLuoghi()[0] + quantiLuoghi()[1], storico.viaggi.length, Math.round(diario.somme(false).metri / 1000)], prima = quanti(), num = (x) => typeof x === 'number' && Number.isFinite(x), str = (x, n) => typeof x === 'string' ? x.slice(0, n) : '';
  const l = (Array.isArray(j.luoghi) ? j.luoghi : []).slice(0, 3000).filter((v) => v && num(v.a) && num(v.o) && Math.abs(v.a) <= 90 && Math.abs(v.o) <= 180 && ['casa', 'lavoro', 'preferito', 'recente'].includes(v.t)).map((v) => ({ n: str(v.n, 200), d: str(v.d, 300), a: v.a, o: v.o, t: v.t, m: 1, c: num(v.c) ? v.c : 1 })); if (l.length) salva(...l);
  const [mezzi, righe] = j.veicoli?.veicoli?.length ? auto.daFile(j.veicoli) : [0, 0], q = copiaQui(), f = j.copia ?? {}; if (!S.copia) { q.tolti = {}; q.vuoto = 0; } // con la copia accesa quello che si è cancellato resta cancellato ovunque
  const c = unisciCopia(q, { viaggi: f.viaggi, diari: Object.fromEntries(Object.entries(f.diari ?? {}).filter(([, d]) => d).map(([k, d]) => [k, { ...d, dal: Math.max(num(d.dal) ? d.dal : 0, q.azzerato) }])) }); storico.daCopia(c); diario.daCopia(c); copiaPresto();
  const dopo = quanti(), d = dopo.map((x, i) => x - prima[i]), uno = (n, a, b) => n > 0 ? [n === 1 ? '1 ' + a : n.toLocaleString('it-IT') + ' ' + b] : [], t = [...uno(d[0], 'luogo', 'luoghi'), ...uno(righe, 'riga di spese e manutenzioni', 'righe di spese e manutenzioni'), ...uno(d[1], 'viaggio', 'viaggi'), ...uno(d[2], 'km di strada', 'km di strada')]; return t.length ? 'Ripresi: ' + t.join(', ') : 'Nel file non c’è niente di nuovo: hai già tutto';
}
const fileUI = () => { const file = el('input', { type: 'file', accept: '.json,application/json', hidden: true, ariaLabel: 'File dei miei dati', onchange: async () => { const f = file.files[0]; file.value = ''; if (!f) return; try { if (f.size > 6e7) throw new Error('Il file è troppo grande.'); avviso(riprendiDati(await f.text())); if (riscontro?.isConnected) riscontro.replaceWith(riscontroUI()); } catch (e) { avviso(e.message); } } }); return [el('h3', { textContent: 'I tuoi dati' }), el('div', { className: 'azioni' }, el('button', { type: 'button', className: 'mini', textContent: 'Scarica i miei dati', onclick: mieiDati }), file, el('button', { type: 'button', className: 'mini', textContent: 'Riprendi i dati da un file', onclick: () => file.click() })), el('p', { className: 'nota', textContent: 'Un solo file con preferiti, veicoli, spese, manutenzioni, viaggi e chilometri. Vale anche per l’app Android.' })]; };
let copia = null; async function mieiDati(e) {
  const b = e.currentTarget; b.disabled = true;
  try {
    if (!copia) copia = new File([JSON.stringify({ app: 'partiora-dati', v: 1, versione: VERSIONE, salvato: new Date().toISOString(), luoghi: luoghi.tutti.filter((v) => !v.x), veicoli: auto.perFile(), copia: copiaQui(), sito: gente.iscritto() ? await gente.sito('miei_dati') : null }, null, 1)], 'PartiOra-i-miei-dati.json', { type: 'application/json' });
    await consegna(copia);
    copia = null; avviso('File pronto: contiene anche i tuoi luoghi, conservalo con cura');
  } catch (x) { if (x.name === 'NotAllowedError') { b.textContent = 'Tocca di nuovo per salvare il file'; } else { copia = null; if (x.name !== 'AbortError') avviso(x.message); } } finally { b.disabled = false; }
}
function contoUI() {
  provaFinita(); if (gente.diProva()) return [el('div', { className: 'io fermo' }, volto(72), el('span', {}, el('b', { textContent: DI_PROVA }), el('small', { textContent: 'Persone e viaggi inventati' }))), el('p', { className: 'nota', textContent: 'Preferiti, veicoli e spese restano su questo dispositivo: qui non si usa Google Drive.' }), el('button', { type: 'button', className: 'grande', textContent: 'Esci', onclick: paginaEsci }), ...fileUI(), privacyUI()];
  return conto.dentro() || gente.iscritto() ? [el('div', { className: 'io fermo' }, volto(72), el('span', {}, el('b', { textContent: S.profilo.nome || 'Il tuo profilo' }), el('small', { textContent: S.conto }))), el('p', { className: 'nota', textContent: 'Preferiti, destinazioni, veicoli e spese sono salvati nel tuo Google Drive, in uno spazio che vede solo questa app.' }), copiaUI(), el('div', { className: 'riga' }, el('button', { type: 'button', className: 'grande', textContent: 'Sincronizza ora', onclick: async () => { try { if (!conto.dentro()) await accedi(); else await sincronizza(); } catch (e) { avviso(e.message); } } }), el('button', { type: 'button', className: 'grande', textContent: 'Esci', onclick: paginaEsci })), riscontroUI(), ...fileUI(), privacyUI(), ...(gente.iscritto() ? [(() => { const b = el('button', { type: 'button', className: 'link', textContent: 'Cancella la mia utenza dal sito' }); let si = false; b.onclick = async () => { if (!si) { si = true; b.textContent = 'Tocca di nuovo per cancellare utenza e amicizie'; return; } try { await gente.sito('cancella'); await gente.esci(); disegnaAmici(); D.close(); avviso('Utenza cancellata'); } catch (e) { avviso(e.message); } }; return b; })()] : [])]
    : [el('p', { className: 'nota', textContent: conto.possibile() ? 'Facoltativo: ritrovi preferiti, destinazioni, veicoli e spese sul telefono e sugli altri dispositivi.' : 'Funziona quando apri il navigatore da lenotedelfaro.it.' }), ...(conto.possibile() ? [...(S.conto ? [] : [scelteUI()]), el('button', { type: 'button', className: 'grande google', textContent: S.conto ? 'Riconnetti ' + S.conto : 'Accedi con Google', onclick: async () => { try { await accedi(!S.conto); D.close(); } catch (e) { avviso(e.message); } } }), ...(S.conto ? [] : [condizioni('Accedendo ' + PATTO), el('button', { type: 'button', className: 'link', textContent: 'Entra senza comparire agli altri', onclick: async () => { scrivi('chiestoAccordo', Date.now()); try { await accedi(false); D.close(); } catch (e) { avviso(e.message); } } })])] : []), ...(S.conto ? [] : linkProva()), ...fileUI()];
}
const schermoUI = () => [el('h3', { textContent: 'Schermo acceso' }), ...(navigator.wakeLock ? [tab({ guida: 'In guida', sempre: 'Sempre', mai: 'Mai' }, S.schermo, (k) => { S.schermo = k; scrivi('schermo', k); schermo(); $('#b-altro').onclick(); }), el('p', { className: 'nota', textContent: { guida: 'Resta acceso solo mentre ti guida.', sempre: 'Finché PartiOra è aperta lo schermo non si spegne. Consuma più batteria.', mai: 'Lo schermo si spegne come nelle altre app.' }[S.schermo] })] : [el('p', { className: 'nota', textContent: 'Questo browser non permette di tenere lo schermo acceso: allunga il blocco automatico nelle impostazioni del telefono.' })]),
  el('p', { className: 'nota', textContent: IPHONE ? 'Su iPhone la guida si ferma se passi a un’altra app o spegni lo schermo, e riprende quando torni: è un limite di Apple per le pagine web.' : 'La pagina guida solo quando è davanti. Per continuare a schermo spento usa l’app Android.' }),
  el('h3', { textContent: 'Musica mentre parla la guida' }), ...(navigator.audioSession ? [tab({ auto: 'Automatica', uguale: 'Resta uguale', pausa: 'In pausa' }, S.musica, (k) => { S.musica = k; scrivi('musica', k); canale(); $('#b-altro').onclick(); }), el('p', { className: 'nota', textContent: 'Vale per Spotify, radio e ogni altro lettore. Con “Automatica” decide il telefono. Se la voce non si sente, guarda la levetta del silenzioso sul fianco dell’iPhone. Con “In pausa” le voci da scaricare si sentono anche in silenzioso.' })] : [el('p', { className: 'nota', textContent: 'Qui decide il telefono. Nell’app Android puoi scegliere se abbassarla, lasciarla uguale o metterla in pausa.' })]), cursoreVoce()];
$('#b-altro').onclick = () => {
  const k = el('input', { type: 'text', id: 'k', value: S.chiave, placeholder: 'Incolla qui la chiave', autocomplete: 'off' });
  k.onchange = () => { S.chiave = k.value.trim(); scrivi('chiave', S.chiave); cambiaStile(); avviso(S.chiave ? 'Traffico attivato' : 'Traffico disattivato'); };
  const spunta = (t, k, dopo) => el('label', { className: 'spunta' }, el('input', { type: 'checkbox', checked: S[k], onchange: (e) => { S[k] = e.target.checked; scrivi(k, S[k]); dopo?.(); } }), t), carb = tab(strada.CARBURANTI, String(S.carburante), (k) => { S.carburante = +k; scrivi('carburante', S.carburante); intorno(); $('#b-altro').onclick(); }); carb.classList.add('quattro');
  const pilaUI = [el('h3', { textContent: 'Batteria' }), tab({ ...(navigator.getBattery ? { auto: 'Automatico' } : {}), sempre: 'Risparmia', mai: 'Normale' }, S.batteria === 'auto' && !navigator.getBattery ? 'mai' : S.batteria, (k) => { S.batteria = k; scrivi('batteria', k); parsimonia(); $('#b-altro').onclick(); }), el('p', { className: 'nota', textContent: 'Il risparmio toglie i palazzi in 3D e rende la mappa meno fluida. Guida, voce e avvisi restano uguali.' + (navigator.getBattery ? ' In automatico parte sotto il 25%.' : '') })];
  finestra('Impostazioni', versioneUI(), ...schermoUI(), ...pilaUI, ...(gente.iscritto() ? [notificheUI()] : []), el('h3', { textContent: 'Curve e discese' }), tab({ normale: 'Normale', tornanti: 'Solo tornanti', spenti: 'Spenti' }, S.curve, (k) => { S.curve = k; scrivi('curve', k); D3.r = null; $('#curva').hidden = true; const su = D.scrollTop; $('#b-altro').onclick(); D.scrollTop = su; }), el('p', { className: 'nota', textContent: { normale: 'Ti avviso a voce solo se vai troppo forte per la curva che arriva, e una volta sola se le curve sono tante. Le discese ripide te le dico sempre.', tornanti: 'Ti avviso solo prima dei tornanti, se vai troppo forte.', spenti: 'Nessun avviso, e niente giallo sulla strada.' }[S.curve] + (S.curve === 'spenti' ? '' : ' È una stima dalla forma della strada e dal terreno: guarda sempre i cartelli veri.') }), el('h3', { textContent: 'Autovelox' }), spunta('Avvisi rossi e a voce', 'velox', () => { C.r = null; }), spunta('Suono prima dell’avviso', 'suonoVelox', () => { strada.sveglia(); if (S.suonoVelox) strada.suona(); }), el('a', { className: 'link', target: '_blank', rel: 'noopener', href: 'https://www.poliziadistato.it/articolo/autovelox-e-tutor-dove-sono', textContent: 'Controlli mobili della Polizia di Stato' }), el('h3', { textContent: 'Il tuo carburante' }), carb, el('h3', { textContent: 'Traffico' }), interruttoreTraffico($('#b-altro').onclick), statoTraffico(), legenda(), el('p', { className: 'nota', textContent: 'I colori compaiono sulle strade della mappa, e i tempi dei percorsi ne tengono conto.' }), ...(S.chiaveSito ? [] : [el('details', { open: !!S.chiave }, el('summary', { textContent: 'Ho una mia chiave TomTom' }), k)]), el('h3', { textContent: 'Posizione' }), spunta('Usa anche giroscopio e bussola', sensori.serveTocco() ? 'moto' : 'sensori', () => { if (sensori.serveTocco() ? S.moto : S.sensori) sensori.accendi().then((si) => { if (!si && sensori.presenti()) avviso('Il permesso ai sensori è spento: chiudi e riapri PartiOra, poi riprova.'); }); else { sensori.spegni(); if (guida) guida.preciso = false; } }), el('p', { className: 'nota', textContent: sensori.presenti() ? sensori.serveTocco() ? 'Insieme al GPS: le curve si vedono subito e da fermi l’auto non si sposta. L’iPhone però chiede il permesso a ogni apertura: per questo parte spento.' : 'Insieme al GPS: le curve si vedono subito, da fermi l’auto non si sposta e in galleria si va avanti.' : 'Funziona sui telefoni: questo dispositivo non ha i sensori.' }), ...(IPHONE ? [el('details', {}, el('summary', { textContent: 'L’iPhone chiede la posizione ogni volta?' }), el('p', { className: 'nota', textContent: 'Lo decide Safari, non PartiOra. Apri questa pagina in Safari, tocca il simbolo accanto all’indirizzo, poi Impostazioni sito web, Posizione, e scegli Consenti. Nello stesso posto puoi consentire anche il microfono, per i comandi a voce.' }))] : []), ...(S.chiuse.length ? [el('h3', { textContent: 'Strade dove non si passa' }), ...[...S.chiuse].reverse().map((x) => el('div', { className: 'regione' }, el('span', {}, el('b', { textContent: x.n }), el('small', { textContent: diario.nomeComune([x.c[1], x.c[0]]) })), el('button', { type: 'button', className: 'mini', textContent: 'Riapri', onclick: () => { S.chiuse = S.chiuse.filter((y) => y !== x); scrivi('chiuse', S.chiuse); if (gente.iscritto()) gente.sito('riapri', { lat: x.c[0], lon: x.c[1] }).catch(() => {}); $('#b-altro').onclick(); } })))] : []), el('h3', { textContent: 'Privacy' }), privacyUI(), el('p', { className: 'nota', textContent: 'Dati: © collaboratori OpenStreetMap, OpenMapTiles, OpenFreeMap. Percorsi: BRouter e Valhalla (FOSSGIS). Traffico e ricerca: TomTom. Negozi e attività: Overture Maps, con dati di Meta, Microsoft, BrightQuery, AllThePlaces e altri; © 2024 Foursquare Labs. Prezzi dei carburanti: Ministero delle Imprese e del Made in Italy, licenza IODL 2.0.' }));
};
if ('serviceWorker' in navigator && (location.protocol === 'https:' || window.PROVA_SW)) navigator.serviceWorker.register(window.BASE?.includes('interno.invalid') || window.PROVA_SW ? 'partiora-sw.js' : 'sw.js').catch(() => {});
// un navigatore deve subito sapere dove sei. L'iPhone chiede il permesso a ogni caricamento: se sta per aprirsi una versione nuova lo si chiede solo su quella
if (window.top === window && !window.PROVA) { if (IPHONE && !navigator.serviceWorker?.controller) Promise.race([cambioPagina, pausa(navigator.onLine === false ? 0 : 3000, false)]).then((via) => { if (!via) gps(); }); else gps(); }
contaPunti(); addEventListener('keydown', (e) => { if (e.key === 'Escape' && !D.open) chiudiPunto(); });
// quello che serve alle pagine del veicolo
/** Vero se qui sotto c'è una strada e non un piazzale: fermi in coda davanti a un distributore non si sta facendo benzina. */
function inStrada(p) {
  const c = mappa.project(p); if (c.x < 0 || c.y < 0 || c.x > innerWidth || c.y > innerHeight || mappa.getZoom() < 13) return true; const mpp = 40075016.7 * Math.cos(p[1] * Math.PI / 180) / (512 * 2 ** mappa.getZoom()), k = Math.max(4, 12 / mpp);
  try { const strati = mappa.getStyle().layers.filter((l) => l.type === 'line' && l['source-layer'] === 'transportation').map((l) => l.id); return mappa.queryRenderedFeatures([[c.x - k, c.y - k], [c.x + k, c.y + k]], { layers: strati }).some((f) => !/service|track|path|pier|rail|transit|ferry/.test(f.properties.class ?? '') && (f.geometry.type === 'LineString' ? [f.geometry.coordinates] : f.geometry.type === 'MultiLineString' ? f.geometry.coordinates : []).some((l) => l.some((_, i) => i && proj(p, l[i - 1], l[i])[1] < 9))); } catch { return true; }
}
auto.avvia({ $, el, S, D, finestra, avviso, tab, leggi, scrivi, tempo, tratta, quando, cambiaMezzo, consegna, inStrada, intorno: () => { firmaPunti = ''; intorno(); }, nomeCambiato: () => mezzi(), rifaiFoglio: () => { if (!guida && percorsi.length && !$('#itinerari').hidden && meta) if (tutte) { ordina(); etichette(true); } else foglio(); }, guardaViaggio: (v) => guardaViaggio(v), casa: () => vivi(['casa', 'lavoro']).map((v) => [v.o, v.a]), tappaQui: (p) => !!guida && meta?.tipo === 'benzinaio' && dist(meta.p, p) < 90, get guida() { return guida; }, get demo() { return demo; }, get meta() { return meta; }, get finale() { return finale; }, get dopo() { return tratto2?.r ?? null; } }); mezzi();
window.NAV = { copiaViaggi, D3, tornanti, pericoli, guardaCitta, fraLeCase: (p) => fraLeCase(mappa, p), misuraCase: (p) => misura(mappa, p), get leggera() { return leggera; }, get mostrato() { return mostrato; }, confine, mezzo, get vetrina() { return vetrina; }, auto, punti, PUNTI, get gruppi() { return gruppi; }, menuPunti, schedaPunto, chiudiPunto, aggiungiSosta, saltaSosta, get tappa() { return { sosta, finale, meta, tratto2, riparte }; }, get segui() { return S.segui; }, comandi, esegui, viaQui, get via() { return viaOra; }, get libera() { return libera; }, attivita, pacchetti, paginaVoci, pronuncia, rientri: () => ({ pronti: anticipo?.pronti.map((b) => Math.round(b.at)), ricalcolo, dubbio: !!sospetto, fuori: guida?.fuori, at: Math.round(guida?.at) }), regioni, storico, sensori, paginaMappe, paginaStorico, guardaViaggio, quiNonSiPassa, get guida() { return guida; }, get percorsi() { return percorsi; }, get fonte() { return fonte; }, parsimonia, notificheUI, accendiPush, strada, C, intorno, diario, paginaStat, paginaSimula, annota, gente, disegnaAmici, S, luoghi, salva, notteOra, stileOra, occhio, posizione, vaiA, parti, fine, calcolati: (rs, altri) => { giroVie++; tutte = { a: rs, b: altri }; fonte = 'online'; aMano = null; cercaAltre = false; ordina(); inquadra(); }, get lista() { return lista; }, itinerari, scegli, get strategia() { return strategia; }, get cercando() { return cercaAltre; }, vigila, opzioni, pesa, CODA: coda, calcola, puntoA, mappa, passo: segui, cambiaStile };
