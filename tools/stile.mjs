// Genera gli stili della mappa, ognuno con la sua versione notturna, uguali per l'app Android e per la versione HTML.
// Schema dati: OpenMapTiles (OpenFreeMap online, file PMTiles offline).
import fs from 'node:fs';
const out = new URL('../app/src/main/assets/stili/', import.meta.url);
fs.mkdirSync(out, { recursive: true });
/** Distanza fra due nomi o cartelli uguali sulla stessa strada: da vicino raddoppia a ogni livello di zoom, così in metri resta la stessa. Con un numero fisso, nelle viste basse ce n'era uno ogni cinque metri. */
const passo = (b) => ['step', ['zoom'], b, ...[17, 18, 19, 20, 21, 22].flatMap((z, i) => [z, Math.round(b * 1.6 * 2 ** i)])];

const T = {
  giorno: { bg: '#eef0e6', res: '#ebe7dc', ind: '#e4e2dd', grass: '#cfe3a8', wood: '#a9cd86', sand: '#efe3bd', farm: '#e9e7c4', park: '#bfe0a0', water: '#8ecbe8', waterLine: '#7dbfe0', hosp: '#f6dcd8',
    road: '#ffffff', casing: '#c2c7cb', minor: '#ffffff', second: '#fff3c4', prim: '#ffe08a', moto: '#4aa36f', motoCase: '#1f7a4a', trunk: '#6f9fdc', trunkCase: '#3b6cb0', path: '#b98a52', dirt: '#b07a3c', rail: '#a9b0b5',
    wall: ['#f0dcb4', '#ecc79a', '#f3e6cc', '#e6b691', '#efe4d2'], roof: ['#c9795a', '#bd6b4e', '#d18d6d', '#b8745a'], flat: '#e2d3bb', text: '#23303a', halo: '#ffffff', place: '#14202b', waterText: '#2a6d92', route: '#1f5bff', routeCase: '#ffffff', alt: '#8697a8', altCase: '#ffffff', light: '#ffffff', li: .35, sky: '#a9d6ee', hor: '#eef4f2' },
  notte: { bg: '#262146', res: '#2b254f', ind: '#2d2852', grass: '#28395a', wood: '#23344f', sand: '#3a325a', farm: '#2b2a50', park: '#27405c', water: '#1c3566', waterLine: '#244680', hosp: '#4a2f55',
    road: '#4d4478', casing: '#1a1633', minor: '#453d6d', second: '#5b5088', prim: '#6d5f9c', moto: '#2f8f7c', motoCase: '#164a43', trunk: '#4f74c9', trunkCase: '#253a72', path: '#7f6a5c', dirt: '#a07850', rail: '#5a5180',
    wall: ['#5d5086', '#66588f', '#564a7e', '#705f98', '#6a5a8c'], roof: ['#4a3f70', '#534677', '#443a68', '#584a7c'], flat: '#3d3462', text: '#e9e4ff', halo: '#1d1838', place: '#ffffff', waterText: '#9cc4f0', route: '#6fd8ff', routeCase: '#1b4f8f', alt: '#8c82c4', altCase: '#1d1838', light: '#c9bcff', li: .3, sky: '#1d1838', hor: '#4a3866' },
  satellite: { sat: 1, bg: '#59633f', water: '#3f6068', road: '#ffffff', casing: '#000000', moto: '#7fe0a8', trunk: '#a8c8ff', prim: '#ffe9a8', dirt: '#e0b070',
    wall: ['#d8c8a8', '#cdb594', '#e0d6c2', '#c8a688', '#d9d3c8'], roof: ['#a5674c', '#96583f', '#b07a5e', '#9d8f84'], text: '#ffffff', halo: '#1a211c', place: '#ffffff', waterText: '#d5eefa', route: '#ffffff', routeCase: '#0a66ff', alt: '#c9d3dc', altCase: '#35424d', light: '#ffffff', li: .3, sky: '#9dbcd0', hor: '#dfe6e4' },
  plastico: { bg: '#e6eaec', res: '#eaedef', ind: '#e6e9eb', grass: '#cdeadb', wood: '#a9dcc3', sand: '#f0ece2', farm: '#e2efe8', park: '#bfe6d2', water: '#a9d9ea', waterLine: '#9acfe2', hosp: '#f3e0dc',
    road: '#ffffff', casing: '#c3cbd0', minor: '#fbfcfc', second: '#ffffff', prim: '#ffffff', moto: '#aab6bf', motoCase: '#82909b', trunk: '#bcc6cd', trunkCase: '#93a0a9', path: '#b3a58f', dirt: '#b99a70', rail: '#c0c8cd',
    wall: ['#ffffff', '#f8f9f9', '#f3f5f6', '#fbfbfb', '#f0f3f4'], roof: ['#ffffff', '#fafbfb', '#fdfdfd', '#f6f8f8'], flat: '#f4f6f7', text: '#2c3942', halo: '#ffffff', place: '#1c2730', waterText: '#3b7f98', route: '#ff5a26', routeCase: '#ffffff', alt: '#93a1ab', altCase: '#ffffff', light: '#ffffff', li: .5, sky: '#e3edf2', hor: '#f7f8f8' }
};
// vista da strada: asfalto, facciate con finestre e segnaletica
Object.assign(T, {
  realistico: { ...T.giorno, foto: 'f', bg: '#c9c5b8', res: '#c4c0b4', ind: '#bdbab1', grass: '#93b06a', wood: '#5f8a4a', sand: '#dccfa6', farm: '#c6c48e', park: '#86aa62', water: '#5f9bb8', waterLine: '#5f9bb8', hosp: '#cfc2b8',
    road: '#6f7276', casing: '#d8d5cc', minor: '#777a7d', second: '#696c70', prim: '#64676b', moto: '#5b5e63', motoCase: '#c9ccd0', trunk: '#606368', trunkCase: '#cfd1d3', path: '#b7ab97', dirt: '#a98a5e', rail: '#7d7a76',
    roof: ['#b5674a', '#a65b41', '#c07a59', '#9d5940'], flat: '#cdbb9d', place: '#16202a', sky: '#6fabe0', hor: '#dfeaf0', li: .45, linee: '#f4f4ef' },
  'realistico-notte': { ...T.notte, foto: 'n', bg: '#262536', res: '#282739', ind: '#2a293a', grass: '#22332f', wood: '#1b2b27', park: '#21352f', water: '#142a45', waterLine: '#142a45', road: '#3b3b48', casing: '#4b4a5a', minor: '#3f3f4d', second: '#3b3b48', prim: '#383845', moto: '#353542', motoCase: '#5a596b', trunk: '#373744', trunkCase: '#555466',
    roof: ['#3c2f3f', '#432f3b', '#382b3b', '#40323f'], flat: '#3a3350', sky: '#0f1030', hor: '#3b3355', li: .3, linee: '#b9b8c6' }
});
// altre viste e versioni notturne: ogni stile resta riconoscibile anche al buio
Object.assign(T, {
  'satellite-notte': { ...T.satellite, bg: '#10160f', raster: { 'raster-brightness-min': .05, 'raster-brightness-max': .66, 'raster-saturation': -.2, 'raster-contrast': .05 }, road: '#e8ecff', prim: '#ffd98a', moto: '#5fd49a', trunk: '#8db4ff',
    wall: ['#4a4640', '#45403a', '#504c45', '#443d36', '#4c4a45'], roof: ['#4a332a', '#432e27', '#50392f', '#44403b'], halo: '#0a0f0b', waterText: '#a8cbe0', route: '#6fd8ff', routeCase: '#0a3f7a', alt: '#93a0ab', altCase: '#151c22', light: '#bcc8ff', li: .25, sky: '#070b14', hor: '#1a2430' },
  'plastico-notte': { ...T.plastico, bg: '#22262b', res: '#262a30', ind: '#292d33', grass: '#24332d', wood: '#22372f', sand: '#33312c', farm: '#262f2b', park: '#24382f', water: '#1b3140', waterLine: '#234052', hosp: '#38292a',
    road: '#4a515a', casing: '#171a1e', minor: '#414750', second: '#515963', prim: '#59626d', moto: '#73808d', motoCase: '#14171b', trunk: '#66717d', trunkCase: '#14171b', path: '#6d6456', dirt: '#8a7354', rail: '#4d555e',
    wall: ['#3b4149', '#3f454e', '#373d45', '#434a53', '#394048'], roof: ['#4c545e', '#48505a', '#505963', '#454d56'], flat: '#3a4048', text: '#eef1f3', halo: '#171a1e', place: '#ffffff', waterText: '#8fc1d8', route: '#ff7a4a', routeCase: '#4d1c0a', alt: '#8d99a4', altCase: '#171a1e', light: '#ffffff', li: .3, sky: '#14171b', hor: '#30363d' },
  rilievo: { ...T.giorno, dem: .55, bg: '#e9ead2', res: '#e6dfcb', grass: '#cfe0a0', wood: '#8fbd72', farm: '#e2e2b8', park: '#a9d18a', water: '#6fb7dc', waterLine: '#5aa9d2', road: '#ffffff', casing: '#a89f8b', second: '#ffe9a0', prim: '#ffcf66', path: '#b4532a', dirt: '#9c5f24', sky: '#8fc4e6', hor: '#e8efe6' },
  'rilievo-notte': { ...T.notte, dem: .75, demScuro: 1, bg: '#17241f', res: '#1e2a26', ind: '#202b28', grass: '#1c3328', wood: '#153024', sand: '#2f3026', farm: '#1f2f25', park: '#1b3a2a', water: '#10314a', waterLine: '#17415f', hosp: '#3a2a30',
    road: '#5a6a62', casing: '#0c1411', minor: '#4c5b54', second: '#6d7560', prim: '#8a7a4a', moto: '#3a9a78', motoCase: '#0f3b2d', trunk: '#4f7fb0', trunkCase: '#17304a', path: '#c07a4e', dirt: '#b48a52', rail: '#55635c',
    wall: ['#33443c', '#374840', '#2f4038', '#3b4d44', '#354640'], roof: ['#43352e', '#3e312b', '#483a32', '#40362f'], flat: '#2c3a34', text: '#eaf3ec', halo: '#0c1411', place: '#ffffff', waterText: '#8fc6e6', route: '#6fe0ff', routeCase: '#0c4560', alt: '#8aa396', altCase: '#0c1411', light: '#d5e6dc', sky: '#0b1412', hor: '#24382f' },
  essenziale: { ...T.giorno, solo: 1, bg: '#f4f4f1', res: '#f4f4f1', ind: '#f1f1ee', grass: '#edf1e4', wood: '#e5ecda', sand: '#f3efe2', farm: '#f1f2ea', park: '#e8efde', water: '#cfe2ea', waterLine: '#cfe2ea', hosp: '#f1ecea',
    road: '#d9dcde', casing: '#f4f4f1', minor: '#e1e3e4', second: '#c9cdd0', prim: '#b7bcc0', moto: '#7d868d', motoCase: '#f4f4f1', trunk: '#939ba1', trunkCase: '#f4f4f1', path: '#d6cfc4', dirt: '#cdb999', rail: '#d5d8da', alt: '#9aa7b2', sky: '#dfe6ea', hor: '#f6f6f3' },
  'essenziale-notte': { ...T.notte, solo: 1, bg: '#000000', res: '#000000', ind: '#050505', grass: '#050805', wood: '#070b07', sand: '#080705', farm: '#040604', park: '#060a06', water: '#07141c', waterLine: '#0a1c27', hosp: '#0b0606',
    road: '#2b2e31', casing: '#000000', minor: '#232629', second: '#383c40', prim: '#474c51', moto: '#6b7379', motoCase: '#000000', trunk: '#596067', trunkCase: '#000000', path: '#2b2824', dirt: '#4a3d2a', rail: '#22262a', flat: '#0d0e0f', wall: ['#101113', '#121315', '#0f1011', '#131517', '#111214'], text: '#c9ced3', halo: '#000000', place: '#ffffff', waterText: '#4f8096', route: '#3fc4ff', routeCase: '#06324a', alt: '#5d676f', altCase: '#000000', sky: '#000000', hor: '#0c1013' },
  contrasto: { ...T.giorno, bg: '#ffffff', res: '#ffffff', ind: '#f3f3f3', grass: '#e2f2c9', wood: '#bfe39a', sand: '#fff3cf', farm: '#f8f8e4', park: '#c9ebab', water: '#5fb4ea', waterLine: '#3f9fdc', hosp: '#ffdcd6',
    road: '#ffffff', casing: '#3a4249', minor: '#ffffff', second: '#ffe35a', prim: '#ffc400', moto: '#00854a', motoCase: '#00331c', trunk: '#1762c4', trunkCase: '#07295a', path: '#8a4b14', dirt: '#8a4b14', rail: '#3a4249', wall: ['#d9dde0', '#cfd4d8', '#e2e5e7', '#c8ced2', '#dce0e3'], roof: ['#b9c0c6', '#aeb6bd', '#c2c8cd', '#a8b1b8'], flat: '#d5dade', text: '#000000', place: '#000000', waterText: '#003a63', route: '#d6007a', routeCase: '#ffffff', alt: '#5a6670', altCase: '#ffffff', sky: '#9fd0f0', hor: '#ffffff' },
  'contrasto-notte': { ...T.notte, bg: '#000000', res: '#000000', ind: '#0c0c0c', grass: '#0a1f0a', wood: '#0d2a0d', sand: '#201a08', farm: '#0a140a', park: '#0e2c10', water: '#003a66', waterLine: '#0059a0', hosp: '#3a0d0d',
    road: '#d8dde2', casing: '#000000', minor: '#a9b1b8', second: '#ffe35a', prim: '#ffc400', moto: '#19d27c', motoCase: '#003a20', trunk: '#5aa2ff', trunkCase: '#06224a', path: '#e0a060', dirt: '#e0a060', rail: '#8a949c', wall: ['#24282c', '#292d32', '#202428', '#2d3237', '#262a2f'], roof: ['#3a4046', '#353b41', '#40464d', '#31373c'], flat: '#24282c', text: '#ffffff', halo: '#000000', place: '#ffffff', waterText: '#8fd0ff', route: '#ff4fb0', routeCase: '#ffffff', alt: '#8a96a0', altCase: '#000000', light: '#ffffff', sky: '#000000', hor: '#1a1f24' }
});
const z = (...a) => ['interpolate', ['exponential', 1.5], ['zoom'], ...a];
const cls = (...c) => ['match', ['get', 'class'], c, true, false];
const NAME = ['coalesce', ['get', 'name:it'], ['get', 'name']];
const B = ['Overpass Bold'], M = ['Overpass Medium'];
const H = ['max', 4, ['coalesce', ['get', 'render_height'], 7]];
const pick = (cols) => { const e = ['match', ['%', ['+', ['round', ['*', H, 7]], ['round', ['*', 3, ['coalesce', ['get', 'render_min_height'], 0]]]], cols.length]]; cols.slice(0, -1).forEach((c, i) => e.push(i, c)); e.push(cols.at(-1)); return e; };

const facciate = (l, zz) => pick([0, 1, 2, 3, 4].map((v) => `${l}${v}-${zz}`));

for (const [id, t] of Object.entries(T)) {
  const L = [], V = (o) => L.push({ source: 'mappa', ...o });
  L.push({ id: 'sfondo', type: 'background', paint: { 'background-color': t.bg } });
  if (t.sat) L.push({ id: 'satellite', type: 'raster', source: 'satellite', paint: { 'raster-fade-duration': 150, ...t.raster } });
  else {
    V({ id: 'suolo-uso', type: 'fill', 'source-layer': 'landuse', paint: { 'fill-color': ['match', ['get', 'class'], ['residential', 'suburb', 'neighbourhood'], t.res, ['industrial', 'commercial', 'retail'], t.ind, ['hospital'], t.hosp, ['cemetery', 'pitch', 'playground', 'stadium'], t.park, t.bg], 'fill-opacity': ['interpolate', ['linear'], ['zoom'], 6, .4, 12, 1] } });
    V({ id: 'suolo', type: 'fill', 'source-layer': 'landcover', paint: { 'fill-color': ['match', ['get', 'class'], 'wood', t.wood, 'grass', t.grass, 'farmland', t.farm, 'sand', t.sand, 'ice', '#ffffff', 'wetland', t.grass, 'rock', t.sand, t.bg], 'fill-opacity': ['interpolate', ['linear'], ['zoom'], 5, .5, 11, .9] } });
    V({ id: 'parchi', type: 'fill', 'source-layer': 'park', minzoom: 8, paint: { 'fill-color': t.park, 'fill-opacity': .35 } });
    if (t.dem) L.push({ id: 'rilievo', type: 'hillshade', source: 'rilievo', maxzoom: 17, paint: { 'hillshade-exaggeration': t.dem, 'hillshade-shadow-color': t.demScuro ? '#000000' : '#4a4a35', 'hillshade-highlight-color': t.demScuro ? '#6f9a86' : '#ffffff', 'hillshade-accent-color': t.demScuro ? '#0a1a14' : '#7d7a55' } });
    V({ id: 'acqua', type: 'fill', 'source-layer': 'water', filter: ['!=', ['get', 'brunnel'], 'tunnel'], paint: { 'fill-color': t.water } });
    V({ id: 'corsi', type: 'line', 'source-layer': 'waterway', minzoom: 8, filter: ['!=', ['get', 'brunnel'], 'tunnel'], paint: { 'line-color': t.waterLine, 'line-width': z(9, .6, 14, 2, 18, 9) } });
    V({ id: 'piste', type: 'line', 'source-layer': 'aeroway', minzoom: 11, filter: cls('runway', 'taxiway'), paint: { 'line-color': t.casing, 'line-width': ['match', ['get', 'class'], 'runway', 8, 2], 'line-opacity': .6 } });
    V({ id: 'confini', type: 'line', 'source-layer': 'boundary', filter: ['all', ['<=', ['get', 'admin_level'], 4], ['!=', ['get', 'maritime'], 1]], paint: { 'line-color': t.rail, 'line-width': ['match', ['get', 'admin_level'], 2, 1.6, .7], 'line-dasharray': [4, 2] } });
  }
  const tr = 'transportation', w = {
    minor: z(12.5, .5, 14, 3, 16, 9, 18, 26, 20, 90), tert: z(10, .5, 13, 3, 16, 12, 18, 32, 20, 110), sec: z(9, .6, 13, 4, 16, 15, 18, 38, 20, 125), prim: z(7, .6, 12, 4, 16, 17, 18, 42, 20, 135), moto: z(5, .8, 11, 4, 15, 13, 18, 44, 20, 145)
  };
  const plus = (e, n) => { const c = structuredClone(e); for (let i = 4; i < c.length; i += 2) c[i] = c[i] * 1.16 + n; return c; };
  const sat = t.sat ? { 'line-opacity': .38 } : {};
  const road = (rid, classes, width, col, cas, min) => {
    const f = ['all', cls(...classes), ['!=', ['get', 'indoor'], 1]];
    if (!t.sat) V({ id: rid + '-bordo', type: 'line', 'source-layer': tr, minzoom: min, filter: f, layout: { 'line-cap': 'butt', 'line-join': 'round' }, paint: { 'line-color': cas, 'line-width': plus(width, 1), 'line-opacity': ['match', ['get', 'brunnel'], 'tunnel', .35, 1] } });
    return () => V({ id: rid, type: 'line', 'source-layer': tr, minzoom: min, filter: f, layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': col, 'line-width': width, ...(t.sat ? sat : { 'line-opacity': ['match', ['get', 'brunnel'], 'tunnel', .45, 1] }) } });
  };
  V({ id: 'sentieri', type: 'line', 'source-layer': tr, minzoom: 13, filter: cls('path', 'pedestrian'), layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': t.path ?? t.dirt, 'line-width': z(13, .7, 16, 2, 19, 7), 'line-dasharray': [2, 1.3], ...(t.sat ? { 'line-opacity': .7 } : {}) } });
  V({ id: 'sterrate', type: 'line', 'source-layer': tr, minzoom: 11.5, filter: ['any', cls('track'), ['==', ['get', 'surface'], 'unpaved']], layout: { 'line-cap': 'butt', 'line-join': 'round' }, paint: { 'line-color': t.dirt, 'line-width': z(12, .8, 15, 3, 18, 14), 'line-opacity': t.sat ? .6 : .9 } });
  V({ id: 'binari', type: 'line', 'source-layer': tr, minzoom: 10, filter: cls('rail', 'transit'), paint: { 'line-color': t.rail ?? '#dddddd', 'line-width': z(10, .5, 15, 1.6, 18, 4), 'line-dasharray': [3, 2], ...(t.sat ? { 'line-opacity': .5 } : {}) } });
  V({ id: 'traghetti', type: 'line', 'source-layer': tr, minzoom: 6, filter: cls('ferry'), paint: { 'line-color': t.waterText, 'line-width': 1.4, 'line-dasharray': [3, 3] } });
  const fills = [
    road('strade-minori', ['minor', 'service'], w.minor, t.minor ?? t.road, t.casing, 12), road('strade-terziarie', ['tertiary'], w.tert, t.road, t.casing, 9.5),
    road('strade-secondarie', ['secondary'], w.sec, t.second ?? t.road, t.casing, 8.5), road('strade-primarie', ['primary'], w.prim, t.prim, t.casing, 6.5),
    road('strade-statali', ['trunk'], w.prim, t.trunk, t.trunkCase ?? t.casing, 6), road('autostrade', ['motorway'], w.moto, t.moto, t.motoCase ?? t.casing, 4.5)];
  fills.forEach((f) => f());
  if (t.linee) V({ id: 'mezzeria', type: 'line', 'source-layer': tr, minzoom: 15.5, filter: ['all', cls('motorway', 'trunk', 'primary', 'secondary', 'tertiary', 'minor'), ['!=', ['get', 'ramp'], 1], ['!=', ['get', 'brunnel'], 'tunnel']], paint: { 'line-color': t.linee, 'line-width': z(15.5, .5, 18, 1.8, 20, 6), 'line-dasharray': [6, 7], 'line-opacity': .85 } });
  // il percorso e il traffico vengono inseriti qui dal programma, prima di "ancora-percorso"
  L.push({ id: 'ancora-percorso', type: 'background', paint: { 'background-opacity': 0 }, layout: { visibility: 'none' } });
  V({ id: 'nomi-vie', type: 'symbol', 'source-layer': 'transportation_name', minzoom: 13.5, filter: ['has', 'name'], layout: { 'symbol-placement': 'line', 'text-field': NAME, 'text-font': M, 'text-size': z(13, 11, 17, 15, 19, 18), 'symbol-spacing': passo(320), 'text-pitch-alignment': 'map', 'text-max-angle': 35 }, paint: { 'text-color': t.text, 'text-halo-color': t.halo, 'text-halo-width': 1.6 } });
  V({ id: 'case', type: 'fill', 'source-layer': 'building', minzoom: 13, maxzoom: 15, paint: { 'fill-color': t.flat ?? t.wall[0], 'fill-opacity': t.sat ? .25 : ['interpolate', ['linear'], ['zoom'], 13, .3, 14.5, .9] } });
  const show = ['!=', ['get', 'hide_3d'], true];
  const grow = (v) => ['interpolate', ['linear'], ['zoom'], 14.6, 0, 15.3, v];
  V({ id: 'palazzi', type: 'fill-extrusion', 'source-layer': 'building', minzoom: 14.6, filter: show, paint: { ...(t.foto ? { 'fill-extrusion-pattern': ['step', ['zoom'], facciate(t.foto, 0), 17, facciate(t.foto, 17), 18, facciate(t.foto, 18), 19, facciate(t.foto, 19), 20, facciate(t.foto, 20), 21, facciate(t.foto, 21)] } : { 'fill-extrusion-color': pick(t.wall) }), 'fill-extrusion-height': grow(H), 'fill-extrusion-base': grow(['coalesce', ['get', 'render_min_height'], 0]), 'fill-extrusion-opacity': t.sat ? .82 : t.foto ? 1 : .94, 'fill-extrusion-vertical-gradient': true } });
  V({ id: 'tetti', type: 'fill-extrusion', 'source-layer': 'building', minzoom: 15.3, filter: show, paint: { 'fill-extrusion-color': ['case', ['>', H, 32], t.foto ? t.flat : t.wall[2], pick(t.roof)], 'fill-extrusion-height': ['+', H, 0.9], 'fill-extrusion-base': H, 'fill-extrusion-opacity': t.sat ? .82 : .96, 'fill-extrusion-vertical-gradient': false } });
  const shield = (sid, re, img, min) => V({ id: sid, type: 'symbol', 'source-layer': 'transportation_name', minzoom: min, filter: ['all', ['has', 'ref'], ['<=', ['length', ['get', 'ref']], 7], re], layout: { 'symbol-placement': 'line', 'symbol-spacing': passo(420), 'text-field': ['get', 'ref'], 'text-font': B, 'text-size': 11.5, 'text-offset': [0, .12], 'icon-image': img, 'icon-text-fit': 'both', 'icon-text-fit-padding': [2, 4, 1, 4], 'text-rotation-alignment': 'viewport', 'icon-rotation-alignment': 'viewport', 'text-pitch-alignment': 'viewport', 'icon-pitch-alignment': 'viewport' }, paint: { 'text-color': '#ffffff' } });
  shield('sigle-strade', cls('primary', 'secondary', 'trunk', 'tertiary'), 'targa-blu', 9);
  shield('sigle-autostrade', cls('motorway'), 'targa-verde', 6.5);
  V({ id: 'civici', type: 'symbol', 'source-layer': 'housenumber', minzoom: 17, layout: { 'text-field': ['get', 'housenumber'], 'text-font': M, 'text-size': 11 }, paint: { 'text-color': t.text, 'text-halo-color': t.halo, 'text-halo-width': 1.2, 'text-opacity': .75 } });
  V({ id: 'luoghi-utili', type: 'symbol', 'source-layer': 'poi', minzoom: 14, filter: cls('hospital', 'pharmacy'), layout: { 'icon-image': ['match', ['get', 'class'], 'hospital', 'ospedale', 'farmacia'], 'icon-size': ['interpolate', ['linear'], ['zoom'], 14, .7, 17, 1], 'text-field': ['step', ['zoom'], '', 16, NAME], 'text-font': M, 'text-size': 11.5, 'text-offset': [0, 1.35], 'text-anchor': 'top', 'text-optional': true, 'text-max-width': 8 }, paint: { 'text-color': t.text, 'text-halo-color': t.halo, 'text-halo-width': 1.4 } });
  // categorie che la persona accende o spegne
  // [da] è l'ingrandimento da cui compare il simbolo, [scritta] quello da cui compare il nome: guidando i negozi restano senza nome, per non riempire lo schermo
  const utile = (uid, icona, filtro, da = 12, scritta = 15, k = 1) => V({ id: 'utile-' + uid, type: 'symbol', 'source-layer': 'poi', minzoom: da, filter: filtro, layout: { 'icon-image': icona, 'icon-size': ['interpolate', ['linear'], ['zoom'], 13, .8 * k, 17, 1.15 * k], 'icon-padding': 1, 'symbol-sort-key': ['coalesce', ['get', 'rank'], 99], 'text-field': ['step', ['zoom'], '', scritta, NAME], 'text-font': B, 'text-size': 12, 'text-offset': [0, 1.4], 'text-anchor': 'top', 'text-optional': true, 'text-max-width': 8 }, paint: { 'text-color': t.text, 'text-halo-color': t.halo, 'text-halo-width': 1.5 } });
  const sub = (...c) => ['match', ['get', 'subclass'], c, true, false], esclusi = ['tobacco', 'mall', 'department_store', 'nightclub'];
  utile('negozi', 'negozio', ['all', cls('shop', 'grocery', 'clothing_store', 'alcohol_shop', 'bakery', 'butcher', 'ice_cream', 'florist', 'music'), ['!', sub(...esclusi)]], 15, 17.6, .8);
  utile('bar', 'bar', ['all', cls('bar', 'cafe', 'beer'), ['!', sub('nightclub')]], 14.5, 17.6, .85);
  utile('tabacchi', 'tabacchi', sub('tobacco'), 14.5, 17.6, .85);
  utile('fermate', 'autobus', cls('bus'), 14.5, 17, .85);
  utile('parcheggi', 'parcheggio', cls('parking'), 14, 17, .9);
  utile('stazioni', 'stazione', ['all', cls('railway'), sub('station', 'halt', 'subway', 'tram_stop')], 12, 14.5);
  utile('pizzerie', 'pizzeria', ['all', cls('restaurant', 'fast_food'), ['in', 'izz', ['downcase', ['to-string', NAME]]]]);
  utile('commerciali', 'commerciale', ['match', ['get', 'subclass'], ['mall', 'department_store'], true, false]);
  utile('benzinai', 'carburante', cls('fuel'));
  V({ id: 'nomi-acqua', type: 'symbol', 'source-layer': 'water_name', filter: ['==', ['geometry-type'], 'Point'], layout: { 'text-field': NAME, 'text-font': M, 'text-size': 13, 'text-max-width': 6 }, paint: { 'text-color': t.waterText, 'text-halo-color': t.halo, 'text-halo-width': t.sat ? 1.2 : 0 } });
  const place = (pid, classes, min, max, size, font = B) => V({ id: pid, type: 'symbol', 'source-layer': 'place', minzoom: min, ...(max ? { maxzoom: max } : {}), filter: cls(...classes), layout: { 'text-field': NAME, 'text-font': font, 'text-size': size, 'text-max-width': 8, 'symbol-sort-key': ['coalesce', ['get', 'rank'], 99] }, paint: { 'text-color': t.place, 'text-halo-color': t.halo, 'text-halo-width': 1.8 } });
  place('quartieri', ['suburb', 'neighbourhood', 'quarter', 'hamlet', 'isolated_dwelling'], 12.5, 17, 13, M);
  place('paesi', ['village'], 10.5, 16, z(10, 12, 15, 18), M);
  place('cittadine', ['town'], 7.5, 15, z(7, 12, 14, 21));
  place('citta', ['city'], 4, 14, z(4, 12, 12, 26));
  const style = {
    version: 8, name: id, center: [12.5, 42.3], zoom: 5.2,
    metadata: { colori: { percorso: t.route, bordo: t.routeCase, alternativa: t.alt, bordoAlternativa: t.altCase, cielo: t.sky, orizzonte: t.hor, scuro: id.includes('notte') } },
    light: { anchor: 'viewport', color: t.light, intensity: t.li, position: [1.3, 210, 35] },
    glyphs: 'asset://glyphs/{fontstack}/{range}.pbf', sprite: 'asset://sprite/' + (t.foto ? 'strada' : 'icone'),
    sources: { mappa: { type: 'vector', url: 'https://tiles.openfreemap.org/planet' }, ...(t.sat ? { satellite: { type: 'raster', tileSize: 256, maxzoom: 14, tiles: ['https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2020_3857/default/g/{z}/{y}/{x}.jpg'], attribution: 'Sentinel-2 cloudless © EOX' } } : {}), ...(t.dem ? { rilievo: { type: 'raster-dem', encoding: 'terrarium', tileSize: 256, maxzoom: 13, tiles: ['https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png'], attribution: 'Rilievi: Mapzen, EU-DEM, SRTM' } } : {}) },
    layers: t.solo ? L.filter((l) => !['case', 'palazzi', 'tetti', 'civici', 'confini', 'piste'].includes(l.id)) : L
  };
  fs.writeFileSync(new URL(id + '.json', out), JSON.stringify(style));
  console.log(id, L.length, 'livelli');
}
