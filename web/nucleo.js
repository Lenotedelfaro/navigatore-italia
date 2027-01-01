// Percorsi e guida: stessa logica dell'app Android, versione JavaScript.
const K = Math.PI / 180, R = 6371008.8;
export const dist = (a, b) => { const x = (b[0] - a[0]) * K * Math.cos((a[1] + b[1]) / 2 * K), y = (b[1] - a[1]) * K; return Math.hypot(x, y) * R; };
export const dir = (a, b) => { const d = (b[0] - a[0]) * K, y = Math.sin(d) * Math.cos(b[1] * K), x = Math.cos(a[1] * K) * Math.sin(b[1] * K) - Math.sin(a[1] * K) * Math.cos(b[1] * K) * Math.cos(d); return (Math.atan2(y, x) / K + 360) % 360; };
export const ang = (a, b) => { let d = (b - a) % 360; return d > 180 ? d - 360 : d < -180 ? d + 360 : d; };
export const proj = (p, a, b) => { const c = Math.cos(p[1] * K), m = K * R, bx = (b[0] - a[0]) * c * m, by = (b[1] - a[1]) * m, px = (p[0] - a[0]) * c * m, py = (p[1] - a[1]) * m, l = bx * bx + by * by, t = l ? Math.max(0, Math.min(1, (px * bx + py * by) / l)) : 0; return [t, Math.hypot(px - t * bx, py - t * by)]; };
export function decode(s) { const o = []; let i = 0, la = 0, lo = 0; const v = () => { let r = 0, m = 1, b; do { b = s.charCodeAt(i++) - 63; r += (b & 31) * m; m *= 32; } while (b >= 32); return r % 2 ? -(r + 1) / 2 : r / 2; }; while (i < s.length) { la += v(); lo += v(); o.push([lo / 1e6, la / 1e6]); } return o; }
const ORD = ['prima', 'seconda', 'terza', 'quarta', 'quinta', 'sesta', 'settima', 'ottava'];
export const nomeVia = (m) => m.ref && m.via && !m.via.includes(m.ref) ? m.ref + ' ' + m.via : m.via || m.ref || '';
export function frase(m) {
  const s = nomeVia(m), i = !s ? '' : !m.via ? ' sulla ' + s : ' in ' + s, p = s ? ' per ' + s : '';
  return ({ parti: s ? 'Parti da ' + s : 'Parti', sx: 'Svolta a sinistra' + i, dx: 'Svolta a destra' + i, legg_sx: 'Svolta leggermente a sinistra' + i, legg_dx: 'Svolta leggermente a destra' + i, str_sx: 'Svolta stretta a sinistra' + i, str_dx: 'Svolta stretta a destra' + i, tieni_sx: 'Mantieni la sinistra' + p, tieni_dx: 'Mantieni la destra' + p, inversione: 'Appena puoi torna indietro', rotatoria: m.exit ? `Alla rotatoria prendi la ${ORD[Math.min(m.exit, 8) - 1]} uscita` + p : 'Entra nella rotatoria', uscita_dx: "Prendi l'uscita a destra" + p, uscita_sx: "Prendi l'uscita a sinistra" + p, immissione: 'Immettiti' + (s ? ' su ' + s : ''), traghetto: 'Prendi il traghetto', arrivo: 'Sei arrivato a destinazione' })[m.tipo] ?? 'Prosegui dritto' + (s ? ' su ' + s : '');
}
export const metri = (m) => m >= 1e4 ? Math.round(m / 1000) + ' km' : m >= 950 ? (Math.round(m / 100) / 10).toFixed(1).replace('.', ',') + ' km' : (m > 250 ? Math.round(m / 50) * 50 : Math.round(m / 10) * 10) + ' m';
export const voceMetri = (m) => { if (m >= 950) { const k = Math.round(m / 100) / 10; if (k >= 10 || Number.isInteger(k)) { const v = Math.round(m / 1000); return v === 1 ? 'un chilometro' : v + ' chilometri'; } return String(k).replace('.', ',') + ' chilometri'; } return Math.max(10, m > 300 ? Math.round(m / 100) * 100 : m > 50 ? Math.round(m / 50) * 50 : Math.round(m / 10) * 10) + ' metri'; };
export const tempo = (s) => { const m = Math.max(1, Math.round(s / 60)); return m < 60 ? m + ' min' : m < 1440 ? Math.floor(m / 60) + ' h' + (m % 60 ? ' ' + String(m % 60).padStart(2, '0') : '') : (Math.round(m / 144) / 10 + '').replace('.', ',') + ' giorni'; };
const isRef = (s) => /^(A|SS|SP|SR|RA|SC|E|T|NSA|D)\s?\d+/.test(s) && s.length <= 12;

function crea(pts) { const r = { pts, cum: [0], time: new Array(pts.length).fill(0), limit: new Array(pts.length).fill(0), sterrato: new Array(pts.length).fill(false), man: [], ritardo: -1, casello: null }; for (let i = 1; i < pts.length; i++) r.cum[i] = r.cum[i - 1] + dist(pts[i - 1], pts[i]); r.metri = r.cum.at(-1); return r; }
export function chiudi(r) { const len = {}; r.man.forEach((m, i) => { m.at = r.cum[Math.min(m.idx, r.cum.length - 1)]; }); r.man.forEach((m, i) => { const k = m.ref || m.via; if (k) { len[k] ??= [0, m.ref]; len[k][0] += (r.man[i + 1]?.at ?? r.metri) - m.at; } }); const b = Object.entries(len).sort((a, c) => c[1][0] - a[1][0])[0]; r.via = b?.[0] ?? ''; r.ref = b?.[1][1] ?? ''; r.sterrati = r.sterrato.reduce((s, v, i) => s + (v && i ? r.cum[i] - r.cum[i - 1] : 0), 0); return r; }
const riempi = (r, a, b, ta, tb) => { const l = r.cum[b] - r.cum[a]; for (let i = a; i <= b; i++) r.time[i] = ta + (l ? (tb - ta) * (r.cum[i] - r.cum[a]) / l : 0); };

const VT = { 1: 'parti', 2: 'parti', 3: 'parti', 4: 'arrivo', 5: 'arrivo', 6: 'arrivo', 9: 'legg_dx', 10: 'dx', 11: 'str_dx', 12: 'inversione', 13: 'inversione', 14: 'str_sx', 15: 'sx', 16: 'legg_sx', 18: 'uscita_dx', 20: 'uscita_dx', 19: 'uscita_sx', 21: 'uscita_sx', 23: 'tieni_dx', 24: 'tieni_sx', 25: 'immissione', 37: 'immissione', 38: 'immissione', 26: 'rotatoria', 28: 'traghetto' };
const nomi = (m) => { let via = '', ref = ''; for (const s of m.street_names ?? []) if (isRef(s)) { if (!ref || (ref[0] === 'E' && s[0] !== 'E')) ref = s; } else via ||= s; if (!via && !ref) for (const k of ['exit_branch_elements', 'exit_toward_elements', 'exit_name_elements']) if (m.sign?.[k]?.[0]) { via = m.sign[k][0].text; break; } return { via, ref }; };
function daValhalla(t) {
  const l = t.legs[0], r = crea(decode(l.shape)), sigle = {}; let tot = 0;
  // la A1 a tratti è indicata solo come E 35: si usa sempre la sigla italiana
  for (const m of l.maneuvers) { const a = (m.street_names ?? []).filter(isRef), i = a.find((x) => x[0] !== 'E'); if (i) for (const x of a) if (x[0] === 'E') sigle[x] ??= i; }
  for (const m of l.maneuvers) {
    riempi(r, m.begin_shape_index, m.end_shape_index, tot, tot + m.time); tot += m.time;
    if (m.type === 27) { const u = r.man.at(-1); if (u?.tipo === 'rotatoria') Object.assign(u, nomi(m)); continue; }
    if (m.type === 7) continue;
    const v = { tipo: VT[m.type] ?? 'dritto', idx: m.begin_shape_index, exit: m.roundabout_exit_count ?? 0, ...nomi(m) };
    if (v.tipo === 'rotatoria') v.via = v.ref = '';
    r.man.push(v);
  }
  for (const m of r.man) m.ref = sigle[m.ref] ?? m.ref;
  r.secondi = t.summary.time; r.pedaggio = t.summary.has_toll; r.autostrada = t.summary.has_highway;
  return chiudi(r);
}
const mezzoV = (q) => ({ auto: 'auto', moto: 'motorcycle', piedi: 'pedestrian' })[q.modo], sceltaV = (q) => q.modo === 'piedi'
    ? { use_tracks: [.1, .5, 1][q.sterrate], max_hiking_difficulty: q.sterrate === 2 ? 3 : 1, use_ferry: q.traghetti ? 0 : .5 }
    : { use_tolls: q.caselli ? 0 : .6, ...(q.caselli ? { toll_booth_penalty: 3600 } : {}), use_highways: q.autostrade ? 0 : q.panoramiche ? .1 : 1, use_ferry: q.traghetti ? 0 : .5, use_tracks: [0, .3, 1][q.sterrate], ...(q.sterrate === 0 ? { exclude_unpaved: true } : {}), ...(q.modo === 'moto' ? { use_trails: q.sterrate === 2 ? .8 : 0 } : {}) };
const verso1 = (q) => q.direzione >= 0 && q.modo !== 'piedi' ? { heading: Math.round(q.direzione) % 360, heading_tolerance: 60 } : {}, SV = 'https://valhalla1.openstreetmap.de';
/** Per ognuno dei posti [l]: quanto ci vuole ad arrivarci da [q.da] e quanto si allunga per andare in [q.a], in secondi e senza traffico. Serve a scegliere il più comodo fra tanti con due domande sole. */
export async function tempiSosta(q, l, attesa = 4500) {
  const c = mezzoV(q), P = ([lon, lat]) => ({ lon, lat }), posti = l.map((p) => ({ ...P(p), search_filter: { max_road_class: 'primary', exclude_ramp: true } })), chiedi = async (sources, targets) => { const x = await fetch(SV + '/sources_to_targets', { method: 'POST', body: JSON.stringify({ sources, targets, costing: c, costing_options: { [c]: sceltaV(q) } }), signal: AbortSignal.timeout(attesa) }); if (!x.ok) throw new Error('tempi ' + x.status); return (await x.json()).sources_to_targets; };
  // un bar accanto all'autostrada non si raggiunge dall'autostrada: vale la via da cui si entra
  const [[va], poi] = await Promise.all([chiedi([{ ...P(q.da), ...verso1(q) }], [...posti, P(q.a)]), chiedi(posti, [P(q.a)])]), dritto = va.at(-1).time;
  return l.map((_, i) => va[i].time > 0 && poi[i][0].time >= 0 ? { va: va[i].time, piu: dritto > 0 ? Math.max(0, va[i].time + poi[i][0].time - dritto) : 0 } : null);
}
async function valhalla(q) {
  const c = mezzoV(q), o = sceltaV(q);
  if (q.escludi?.length && q.modo !== 'piedi') { // i punti valgono anche sulla via in cui ci si trova, le aree no
    const u = q.punti ?? [], a = q.escludi.filter((r) => !u.some(([x, y]) => x >= r[0][0] && x <= r[2][0] && y >= r[0][1] && y <= r[2][1])); q = { ...q, aree: { ...(a.length ? { exclude_polygons: a } : {}), ...(u.length ? { exclude_locations: u.slice(0, 50).map(([lon, lat]) => ({ lon, lat })) } : {}) } };
  }
  const da = { lon: q.da[0], lat: q.da[1], type: 'break', ...verso1(q) }, S = SV;
  const post = async (p, b) => { const x = await fetch(S + p, { method: 'POST', body: JSON.stringify(b), signal: AbortSignal.timeout(q.attesa ?? 25000) }); if (!x.ok) throw new Error((await x.json().catch(() => ({}))).error ?? 'errore ' + x.status); return x.json(); };
  const j = await post('/route', { locations: [da, { lon: q.a[0], lat: q.a[1], type: 'break' }], costing: c, costing_options: { [c]: o }, language: 'it-IT', units: 'kilometers', alternates: 2, ...q.aree });
  const rs = [j.trip, ...(j.alternates ?? []).map((a) => a.trip)].map(daValhalla);
  await Promise.all(rs.slice(0, 1).map(async (r) => { if (r.metri > 18e4 || r.pts.length > 15000) return; try {
    const t = await post('/trace_attributes', { shape: r.pts.map((p) => ({ lon: p[0], lat: p[1] })), costing: c, shape_match: 'walk_or_snap', filters: { action: 'include', attributes: ['edge.speed_limit', 'edge.unpaved', 'edge.toll', 'edge.end_shape_index', 'shape'] } });
    const sh = decode(t.shape), cu = [0]; for (let i = 1; i < sh.length; i++) cu[i] = cu[i - 1] + dist(sh[i - 1], sh[i]); const k = r.metri / cu.at(-1); let n = 1; if (k < .9 || k > 1.1) return;
    if (r.pedaggio && t.edges.some((e) => e.toll)) r.casello = new Array(r.pts.length).fill(false); // quali tratti si pagano
    for (const e of t.edges) { const f = cu[e.end_shape_index] * k + 1; while (n < r.cum.length && r.cum[n] <= f) { if (e.speed_limit > 0 && e.speed_limit <= 130) r.limit[n] = e.speed_limit; r.sterrato[n] = !!e.unpaved; if (r.casello) r.casello[n] = !!e.toll; n++; } } chiudi(r);
  } catch { /* informazioni facoltative */ } }));
  return rs;
}
const TT = { DEPART: 'parti', ARRIVE: 'arrivo', ARRIVE_LEFT: 'arrivo', ARRIVE_RIGHT: 'arrivo', TURN_RIGHT: 'dx', TURN_LEFT: 'sx', BEAR_RIGHT: 'legg_dx', BEAR_LEFT: 'legg_sx', SHARP_RIGHT: 'str_dx', SHARP_LEFT: 'str_sx', KEEP_RIGHT: 'tieni_dx', KEEP_LEFT: 'tieni_sx', MAKE_UTURN: 'inversione', TRY_MAKE_UTURN: 'inversione', TAKE_EXIT: 'uscita_dx', MOTORWAY_EXIT_RIGHT: 'uscita_dx', MOTORWAY_EXIT_LEFT: 'uscita_sx', TAKE_FERRY: 'traghetto', ENTER_MOTORWAY: 'immissione', ENTER_FREEWAY: 'immissione', ENTER_HIGHWAY: 'immissione', ENTRANCE_RAMP: 'immissione' };
// Con una chiave personale si parla con TomTom direttamente; con 'sito' risponde il sito, che ci mette la sua chiave senza mostrarla.
const casa = () => new URL(globalThis.SITO ?? 'api.php', location.href).href;
/** Indirizzo dei riquadri di traffico e satellite. */
export const riquadriTT = (via, chiave) => chiave === 'sito' ? `sito://${casa()}?tt=${via}` : `https://api.tomtom.com${via}?key=${encodeURIComponent(chiave)}`;
// Il sito serve quattro richieste alla volta: oltre fa aspettare fino a otto secondi, poi rifiuta. Percorsi e ricerca passano subito; mappa del traffico, satellite e dati aspettano qui il loro turno.
const fila = { dentro: 0, vie: 0, coda: [] }, RIFIUTI = [429, 502, 508, 509], attimo = (ms) => new Promise((r) => setTimeout(r, ms));
function avanza() { while (fila.coda.length && fila.dentro < (fila.vie ? 1 : 2)) { const x = fila.coda.shift(); if (x.via?.aborted) { x.no(new DOMException('annullato', 'AbortError')); continue; } fila.dentro++; x.fai().then(x.si, x.no).finally(() => { fila.dentro--; avanza(); }); } }
export const conCalma = (fai, via) => new Promise((si, no) => { fila.coda.push({ fai, si, no, via }); avanza(); });
const subito = (p) => { fila.vie++; return p.finally(() => { fila.vie--; avanza(); }); };
/** Un riquadro della mappa preso dal sito, come lo vuole MapLibre. Quello già chiesto si lascia finire: fermarlo non libera il sito, che lo prepara lo stesso. */
export async function riquadro(url, via) {
  for (let k = 0; ; k++) { const x = await conCalma(async () => { const r = await fetch(url); return r.ok ? { data: await r.arrayBuffer(), cacheControl: r.headers.get('cache-control'), expires: r.headers.get('expires') } : r.status; }, via); if (typeof x !== 'number') return x; if (k > 1 || !RIFIUTI.includes(x)) throw new Error('riquadro ' + x); await attimo(1500 * (k + 1)); }
}
/** Percorsi, ricerca e velocità: al sito le coordinate vanno nel corpo, così non restano scritte nei registri del server. */
export const chiediTT = (via, chiave, u, { signal, corpo } = {}) => chiave === 'sito' ? subito(fetch(casa(), { signal, method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ azione: 'tt', via, u: String(u).replaceAll('+', '%20'), corpo }) }))
  : fetch(`https://api.tomtom.com${via}?key=${encodeURIComponent(chiave)}&${u}`, corpo ? { signal, method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(corpo) } : { signal });
async function tomtom(q, chiave, riquadri = []) {
  riquadri = [...(q.dietro ?? []), ...riquadri];
  const f = (p) => p[1].toFixed(6) + ',' + p[0].toFixed(6), u = new URLSearchParams({ traffic: 'true', instructionsType: 'text', language: 'it-IT', travelMode: { auto: 'car', moto: 'motorcycle', piedi: 'pedestrian' }[q.modo], routeType: q.panoramiche && q.modo !== 'piedi' ? 'thrilling' : 'fastest' });
  for (const s of ['motorway', 'tollRoad', 'speedLimit', ...(q.code ? ['traffic'] : [])]) u.append('sectionType', s);
  if (q.modo !== 'piedi') { if (q.caselli) u.append('avoid', 'tollRoads'); if (q.autostrade) u.append('avoid', 'motorways'); if (!q.sterrate) u.append('avoid', 'unpavedRoads'); }
  if (q.traghetti) u.append('avoid', 'ferries'); if (!q.panoramiche) u.append('maxAlternatives', String(q.quanti ?? 2));
  // senza la direzione di marcia il servizio propone volentieri di tornare indietro
  if (q.direzione >= 0 && q.modo !== 'piedi') u.set('vehicleHeading', String(Math.round(q.direzione) % 360));
  const chiedi = () => chiediTT(`/routing/1/calculateRoute/${f(q.da)}:${f(q.a)}/json`, chiave, u, { signal: AbortSignal.timeout(q.attesa ?? 25000), corpo: riquadri.length ? { avoidAreas: { rectangles: riquadri.slice(0, 10).map(([s, w, n, e]) => ({ southWestCorner: { latitude: s, longitude: w }, northEastCorner: { latitude: n, longitude: e } })) } } : undefined });
  // il servizio e il sito ogni tanto rifiutano una richiesta arrivata troppo vicina a un'altra: si riprova dopo un attimo, e in viaggio al massimo una volta
  let x = await chiedi(); for (const fra of (q.attesa ?? 25000) < 8000 ? [700] : [700, 1700]) { if (!RIFIUTI.includes(x.status)) break; await attimo(fra); x = await chiedi(); } if (!x.ok) throw new Error('traffico ' + x.status);
  return (await x.json()).routes.map((o) => {
    const r = crea(o.legs.flatMap((l) => l.points.map((p) => [p.longitude, p.latitude]))); let li = 0, lt = 0;
    for (const i of o.guidance?.instructions ?? []) { const idx = Math.min(i.pointIndex, r.pts.length - 1); riempi(r, li, idx, lt, i.travelTimeInSeconds); li = idx; lt = i.travelTimeInSeconds; r.man.push({ tipo: i.maneuver.startsWith('ROUNDABOUT') ? 'rotatoria' : TT[i.maneuver] ?? 'dritto', idx, exit: i.roundaboutExitNumber ?? 0, via: i.street ?? '', ref: i.roadNumbers?.[0] ?? '' }); }
    r.secondi = o.summary.travelTimeInSeconds; r.ritardo = o.summary.trafficDelayInSeconds; riempi(r, li, r.pts.length - 1, lt, r.secondi);
    for (const s of o.sections ?? []) { if (s.sectionType.startsWith('TOLL')) { r.pedaggio = true; (r.casello ??= new Array(r.pts.length).fill(false)).fill(true, s.startPointIndex + 1, s.endPointIndex + 1); } if (s.sectionType === 'MOTORWAY') { r.autostrada = true; (r.mot ??= new Uint8Array(r.pts.length)).fill(1, s.startPointIndex + 1, s.endPointIndex + 1); } if (s.sectionType === 'TRAFFIC' && s.delayInSeconds > 0) (r.code ??= []).push({ i: s.startPointIndex, ritardo: s.delayInSeconds }); if (s.sectionType === 'SPEED_LIMIT') r.limit.fill(s.maxSpeedLimitInKmh ?? 0, s.startPointIndex + 1, s.endPointIndex + 1); }
    chiudi(r); for (const c of r.code ?? []) c.at = r.cum[c.i] ?? 0; return r;
  });
}
// senza traffico vero i tempi seguono l'ora e il giorno: coefficienti ricavati dal confronto di 400 percorsi (come nell'app)
const PESO = { f: [0, 0, 0, 0, 0, .03, .15, .7, 1, .85, .78, .78, .72, .65, .68, .75, .9, 1.08, 1.1, .8, .4, .15, .08, .03], s: [0, 0, 0, 0, 0, 0, .05, .15, .3, .45, .55, .6, .55, .45, .4, .45, .55, .6, .6, .45, .3, .15, .1, .08], d: [.03, 0, 0, 0, 0, 0, 0, .05, .08, .15, .3, .4, .35, .3, .25, .3, .4, .4, .45, .4, .25, .15, .1, .03] };
function adattaOrario(r, modo, t = new Date()) {
  if (modo === 'piedi' || r.man.some((m) => m.tipo === 'traghetto')) return; const g = t.getDay(), p = PESO[g === 0 || /^(1-1|1-6|4-25|5-1|6-2|8-15|10-4|11-1|12-8|12-25|12-26)$/.test(`${t.getMonth() + 1}-${t.getDate()}`) ? 'd' : g === 6 ? 's' : 'f'], x = t.getMinutes() / 60, h = t.getHours(), w = (p[h] * (1 - x) + p[(h + 1) % 24] * x) * (modo === 'moto' ? .5 : 1);
  let prima = r.time[0], n = prima; for (let i = 1; i < r.time.length; i++) { const dt = r.time[i] - prima; prima = r.time[i]; const v = r.cum[i] - r.cum[i - 1] > dt * 15; n += dt * (v ? .86 + .045 * w : .69 + .235 * w); r.time[i] = n; } r.secondi = n - r.time[0];
}
/** Scalinate, vie pedonali, strade chiuse e vicoli stretti da OpenStreetMap: stesse regole dell'app (Vietate.java). */
export class Vietate {
  constructor(dati) {
    this.v = new DataView(dati); this.n = this.v.getInt32(4); if (this.v.getUint32(0) !== 0x56494531 || dati.byteLength < 12 + this.n * 19) throw new Error('elenco delle strade chiuse non leggibile'); this.g = new Map();
    for (let i = 0; i < this.n; i++) { const p = this.p(i), k = this.k(Math.floor(p[1] / .002), Math.floor(p[0] / .002)), l = this.g.get(k); if (l) l.push(i); else this.g.set(k, [i]); }
  }
  k(y, x) { return y * 1e6 + x; }
  p(i) { const o = 12 + i * 19; return [this.v.getInt32(o + 4) / 1e5, this.v.getInt32(o) / 1e5]; }
  /** Un elenco fatto dai tratti segnalati: [lat, lon, daLat, daLon, aLat, aLon]. */
  static di(l) { const v = new DataView(new ArrayBuffer(12 + l.length * 19)); v.setUint32(0, 0x56494531); v.setInt32(4, l.length); l.forEach((t, i) => { const o = 12 + i * 19, d = (k, r) => Math.round((t[k] - t[r]) * 1e5); v.setInt32(o, Math.round(t[0] * 1e5)); v.setInt32(o + 4, Math.round(t[1] * 1e5)); v.setInt16(o + 8, d(2, 0)); v.setInt16(o + 10, d(3, 1)); v.setInt16(o + 12, d(4, 0)); v.setInt16(o + 14, d(5, 1)); v.setUint16(o + 16, Math.round(dist([t[3], t[2]], [t[1], t[0]]) + dist([t[1], t[0]], [t[5], t[4]]))); v.setUint8(o + 18, 21); }); return new Vietate(v.buffer); }
  lungo(r, modo) {
    const o = [], visti = new Set(); if (modo === 'piedi') return o;
    for (let i = 1; i < r.pts.length; i++) { const a = r.pts[i - 1], b = r.pts[i], d = r.cum[i] - r.cum[i - 1]; if (d > 3000) continue; const passi = Math.max(1, Math.ceil(d / 100));
      for (let k = 0; k <= passi; k++) { const q = [a[0] + (b[0] - a[0]) * k / passi, a[1] + (b[1] - a[1]) * k / passi], y = Math.floor(q[1] / .002), x = Math.floor(q[0] / .002);
        for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) for (const j of this.g.get(this.k(y + dy, x + dx)) ?? []) if (!visti.has(j) && dist(q, this.p(j)) < 120) { visti.add(j); const t = this.prova(r, i, j, modo); if (t) o.push(t); } } }
    return o;
  }
  prova(r, i, j, modo) {
    const o = 12 + j * 19, v = this.v, tipo = v.getUint8(o + 18) & 15, nuova = v.getUint8(o + 18) > 15; if (tipo === 4 && modo === 'moto') return null;
    const p = this.p(j), da = [p[0] + v.getInt16(o + 10) / 1e5, p[1] + v.getInt16(o + 8) / 1e5], a = [p[0] + v.getInt16(o + 14) / 1e5, p[1] + v.getInt16(o + 12) / 1e5], lungo = v.getUint16(o + 16), largo = 260 + lungo, n = r.pts.length;
    const vicino = (s, z, q) => { let d = 1e9, at = 0, dr = 0; for (let k = Math.max(1, s); k <= z; k++) { const [t, w] = proj(q, r.pts[k - 1], r.pts[k]); if (w < d) { d = w; at = r.cum[k - 1] + (r.cum[k] - r.cum[k - 1]) * t; dr = dir(r.pts[k - 1], r.pts[k]); } } return [at, d, dr]; };
    let s = i, z = i; while (s > 1 && r.cum[i] - r.cum[s - 1] < largo) s--; while (z < n - 1 && r.cum[z] - r.cum[i] < largo) z++;
    const m = vicino(s, z, p); if (m[1] > 7) return null; const giro = lungo * 1.3 + 15; let e = z; while (s < z && r.cum[s] < m[0] - giro) s++; while (e > s && r.cum[e - 1] > m[0] + giro) e--;
    const u = vicino(s, e, da), w = vicino(s, e, a); if (u[1] > 9 || w[1] > 9 || u[1] + w[1] + m[1] > 17) return null;
    const corda = dist(da, a), fatto = Math.abs(w[0] - u[0]); if (fatto < .6 * corda || fatto > lungo * 1.7 + 8 || (m[0] - u[0]) * (w[0] - m[0]) <= 0) return null;
    if (corda > 3) { let c = Math.abs(ang(dir(da, a), m[2])); if (c > 90) c = 180 - c; if (c > (lungo < 25 ? 28 : 50)) return null; }
    if (tipo !== 1 && tipo !== 5 && (m[0] < 150 || r.metri - m[0] < 150)) return null;
    const h = Math.max(4, Math.min(12, lungo / 4)) / 111320, l = h / Math.cos(p[1] * K); return { p, tipo, nuova, lungo, at: m[0], riquadro: [p[1] - h, p[0] - l, p[1] + h, p[0] + l], area: (giro) => { if (!nuova) return [p[1] - h, p[0] - l, p[1] + h, p[0] + l]; const a = [5, 8, 12, 16][Math.min(3, giro)] / 111320, b = a / Math.cos(p[1] * K); return [p[1] - a, p[0] - b, p[1] + a, p[0] + b]; }, nome: { 1: 'una scalinata', 2: 'una via pedonale', 3: 'una strada chiusa ai veicoli', 5: 'una strada segnalata come non percorribile' }[tipo] ?? 'una strada molto stretta' };
  }
}
/** Più elenchi di strade chiuse insieme: quello di OpenStreetMap, quello degli iscritti e il mio. */
export const divieti = (...v) => { const l = v.filter(Boolean); return l.length ? { lungo: (r, m) => l.flatMap((x) => x.lungo(r, m)) } : null; };
/** Un percorso calcolato sul dispositivo, dal testo del motore dell'app. */
export function daMotore(j) {
  const r = crea(j.pts); r.time = j.t; r.limit = j.lim; r.sterrato = j.flag.map((f) => !!(f & 1)); r.man = j.man.map((m) => ({ tipo: m.tipo.toLowerCase(), idx: m.i, exit: m.uscita, via: m.via, ref: m.ref })); r.secondi = j.sec; r.casello = j.flag.map((f) => !!(f & 2)); r.pedaggio = r.casello.some(Boolean); r.autostrada = j.flag.some((f) => f & 4); r.mot = Uint8Array.from(j.flag, (f) => f & 4 ? 1 : 0); r.motVero = true; chiudi(r); if (j.via) { r.via = j.via; r.ref = j.ref ?? ''; } return r;
}
/** Senza traffico: sul dispositivo se la regione è salvata, altrimenti in rete. Le scalinate che la mappa non conosce si evitano rifacendo il conto. */
async function senzaTraffico(q, vietate, locale) {
  vietate = await vietate; // l'elenco può essere ancora in arrivo
  const qui = !!locale?.copre(q.da) && locale.copre(q.a), rete = navigator.onLine !== false && !q.soloQui, corto = dist(q.da, q.a) < 40000; let c = q, cosa = '';
  const grezzi = async (c) => {
    if (qui && (corto && locale.nomi?.(q.da) !== false || !rete)) try { return ['offline', await locale.calcola(c)]; } catch (e) { if (!rete) throw e; console.warn(e); }
    if (!rete) throw new Error('Senza internet serve la mappa della regione: scaricala da Mappe offline.');
    try { return ['online', await valhalla(qui ? { attesa: 9000, ...c } : c)]; } catch (e) { if (qui) return ['offline', await locale.calcola(c)]; throw e; }
  };
  let prima = null, vicini = false; const libero = ([, l]) => l.some((r) => !vietate.lungo(r, q.modo).some((x) => x.nuova)), passa = () => ({ ...prima, nota: `Attenzione: il percorso passa per ${cosa}.` + (vicini ? ' Se puoi torna indietro: ricalcolo dal primo incrocio.' : '') });
  for (let giro = 0; ; giro++) {
    let g = null, indietro = false;
    if (!prima) g = await grezzi(c); else {
      // se andando avanti si finisce ancora lì, si prova a tornare indietro
      const verso = (r) => { let i = 1; while (i < r.pts.length - 1 && r.cum[i] < 12) i++; return dir(r.pts[0], r.pts[i]); }, avanti = verso(prima.rs[0]), dietro = (avanti + 540) % 360;
      for (const direzione of q.direzione >= 0 ? [q.direzione, -1, dietro] : [-1, dietro]) try { const x = await grezzi({ ...c, direzione }); if (!x[1]?.length) continue; const si = libero(x); if (si || !g) g = x; if (si) { indietro = vicini && Math.abs(ang(avanti, verso(x[1][0]))) > 120; break; } } catch (e) { if (e.message === 'annullato' || e.name === 'AbortError') throw e; }
      // un senso unico chiuso subito davanti: allargare l'area da evitare non serve
      if (!g || vicini && giro > 1 && !libero(g)) return passa();
    }
    const [fonte, rs] = g; prima = { fonte, rs }; for (const r of rs) adattaOrario(r, q.modo); if (q.modo === 'piedi' || !vietate) return { rs, fonte, nota: '' };
    const buoni = [], nuovi = []; for (const r of rs) { const t = vietate.lungo(r, q.modo).filter((x) => x.nuova); if (t.length) nuovi.push(...t); else buoni.push(r); }
    cosa ||= nuovi[0]?.nome ?? ''; if (buoni.length) return { rs: buoni, fonte, nota: indietro ? 'Torna indietro: davanti la strada è chiusa.' : giro ? `Ho cambiato strada: la più veloce passava per ${cosa}.` : '' };
    if (giro === 4) return passa(); vicini = nuovi.every((t) => dist(t.p, q.da) < 150);
    c = { ...c, escludi: [...(c.escludi ?? []), ...nuovi.map((t) => { const [s, w, n, e] = t.area(giro); return [[w, s], [e, s], [e, n], [w, n], [w, s]]; })], punti: giro < 2 ? [...(c.punti ?? []), ...nuovi.map((t) => t.p)] : [] };
  }
}
/** Quanti metri del nuovo percorso ripassano, in senso opposto, sulla strada appena fatta. [scia]: gli ultimi punti toccati, dal più vecchio. */
export function ripassa(r, scia) {
  let m = 0; if (scia.length < 2) return 0;
  for (let at = 15; at < Math.min(r.metri, 3000); at += 15) { const q = puntoA(r, at); let d = 1e9, g = 0; for (let i = 1; i < scia.length; i++) { const [, x] = proj(q.p, scia[i - 1], scia[i]); if (x < d) { d = x; g = dir(scia[i - 1], scia[i]); } } if (d < 16 && Math.abs(ang(g, q.dir)) > 125) m += 15; }
  return m;
}
/** Vero se il percorso comincia girandosi, oppure se dopo poco fa rifare all'indietro la strada appena fatta. */
export function tornaIndietro(r, rotta, scia = []) {
  if (!(rotta >= 0) || r.metri < 60) return false; const q = puntoA(r, Math.min(30, r.metri / 2)).p; if (dist(r.pts[0], q) > 8 && Math.abs(ang(rotta, dir(r.pts[0], q))) > 125) return true;
  return r.man.some((m) => m.tipo === 'inversione' && m.at < 60) || ripassa(r, scia) >= 90;
}
/** Quanto vale un percorso, in secondi: il tempo, oppure quello che conta per la strada scelta se chi chiede l'ha pesato. */
const vale = (r) => r.peso ?? r.secondi;
/** Fra più percorsi quello più veloce che va avanti, se non fa perdere più di [concessi] secondi rispetto a girarsi. */
export function avanti(rs, rotta, scia, concessi) { const v = rs.reduce((a, b) => vale(b) < vale(a) ? b : a); if (!tornaIndietro(v, rotta, scia)) return v; const l = rs.filter((r) => !tornaIndietro(r, rotta, scia)); if (!l.length) return v; const a = l.reduce((x, y) => vale(y) < vale(x) ? y : x); return vale(a) <= vale(v) + concessi ? a : v; }
/**
 * Percorso nuovo a viaggio iniziato: si prosegue nella direzione di marcia finché costa poco più che girarsi. Se le proposte tornano tutte indietro
 * si chiede di nuovo chiudendo la strada alle spalle; se non c'è altro, ci si gira.
 */
export async function daQui(q, chiave, vietate, locale, scia = [], concessi = 480) {
  const pesa = (x) => { if (q.pesa) for (const r of x.rs) r.peso = q.pesa(r); return x; }, x = pesa(await calcola(q, chiave, vietate, locale)); if (!(q.direzione >= 0) || q.modo === 'piedi') return { ...x, r: x.rs.reduce((a, b) => vale(b) < vale(a) ? b : a) };
  const r = avanti(x.rs, q.direzione, scia, concessi); if (!tornaIndietro(r, q.direzione, scia) || /Torna indietro/.test(x.nota)) return { ...x, r };
  const g = q.direzione * K, p = q.da, c = Math.cos(p[1] * K), dietro = [18, 45].map((m) => { const o = p[0] - m * Math.sin(g) / (111320 * c), a = p[1] - m * Math.cos(g) / 111320, h = 9 / 111320; return [a - h, o - h / c, a + h, o + h / c]; });
  try { // le aree chiuse valgono per il servizio con il traffico; gli altri le ricevono come poligoni
    const y = pesa(await calcola({ ...q, attesa: Math.min(q.attesa ?? 5000, 5000), dietro, escludi: [...(q.escludi ?? []), ...dietro.map(([s, w, n, e]) => [[w, s], [e, s], [e, n], [w, n], [w, s]])] }, chiave, vietate, locale)), a = avanti(y.rs, q.direzione, scia, 0);
    if (!tornaIndietro(a, q.direzione, scia) && vale(a) <= vale(r) + concessi) return { ...y, r: a };
  } catch (e) { if (e.message === 'annullato') throw e; }
  return { ...x, r, gira: true };
}
/** Percorsi con il traffico solo su strade che auto e moto possono fare; se passano da un tratto chiuso si richiedono evitandolo. */
async function percorribili(q, chiave, vietate, risponde) {
  let rs = await tomtom(q, chiave), chiusi = []; risponde?.(); const primi = rs; vietate = await vietate; if (!vietate) return { rs }; // l'elenco delle strade chiuse si scarica mentre il servizio calcola
  for (let giro = 0; ; giro++) {
    const buoni = [], nuovi = []; for (const r of rs) { const t = vietate.lungo(r, q.modo); if (t.length) nuovi.push(...t); else buoni.push(r); }
    if (buoni.length) return { rs: buoni, nota: giro ? `Ho cambiato strada: la più veloce passava per ${chiusi[0].nome}.` : '' };
    for (const t of nuovi) if (!chiusi.some((c) => c.p[0] === t.p[0] && c.p[1] === t.p[1])) chiusi.push(t);
    if (giro === 3 || chiusi.length > 10) break; try { rs = await tomtom(q, chiave, chiusi.map((t) => t.area(giro))); } catch (e) { console.warn(e); break; } if (!rs.length) break;
  }
  return { rs: primi, chiusa: chiusi[0].nome };
}
export async function calcola(q, chiave, vietate, locale) {
  if (q.soloTraffico) { const x = await percorribili(q, chiave, vietate); if (x.chiusa || !x.rs.length) throw new Error('nessuna strada aperta'); return { rs: x.rs, fonte: 'traffico', nota: x.nota ?? '' }; } // la prima strada, mentre la richiesta intera è ancora in viaggio
  let rs, fonte, nota = '', dubbio = null; const piedi = q.modo === 'piedi'; // a piedi contano sentieri e scale, che OpenStreetMap conosce meglio
  let riserva = null; const senza = () => riserva ??= senzaTraffico(q, vietate, locale);
  if (chiave && !piedi && navigator.onLine !== false && !q.soloQui) try {
    // se il servizio con il traffico non risponde per qualche secondo si calcola anche senza, e vale quello che arriva prima
    let zitto = true; const parla = () => { zitto = false; }, tt = percorribili(q, chiave, vietate, parla); tt.catch(parla);
    const x = await (q.attesa ? tt : Promise.race([tt, attimo(locale?.copre(q.da) && locale.copre(q.a) ? 6000 : 8000).then(() => zitto ? senza().then((y) => ({ senza: y }), () => tt) : tt)]));
    if (x.senza) ({ rs, fonte, nota } = x.senza); else if (x.chiusa) dubbio = x; else { rs = x.rs; fonte = 'traffico'; nota = x.nota ?? ''; }
  } catch (e) { console.warn(e); }
  if (!rs?.length) try { ({ rs, fonte, nota } = await senza());
    if (dubbio) { // partenza o arrivo dove le auto non entrano: stesso viaggio dalla prima strada aperta, di nuovo con il traffico
      // se bisogna girarsi, o se nemmeno questo la evita, l'avviso di chi lo ha calcolato deve arrivare com'è
      const gira = nota.includes('Torna indietro'); if (!gira && !nota.startsWith('Attenzione')) nota = `Il percorso con il traffico passava per ${dubbio.chiusa}: questo la evita, ma i tempi sono senza traffico.`; const da = rs[0].pts[0], a = rs[0].pts.at(-1), lontano = dist(da, q.da);
      if (!gira && (lontano > 12 || dist(a, q.a) > 12)) try { const x = await percorribili({ ...q, da, a, direzione: lontano > 60 ? -1 : q.direzione }, chiave, vietate); if (!x.chiusa && x.rs.length) { rs = x.rs; fonte = 'traffico'; nota = `Ho cambiato strada: la più veloce passava per ${dubbio.chiusa}.`; } } catch (e) { console.warn(e); }
    } } catch (e) {
    if (dubbio) { rs = dubbio.rs; fonte = 'traffico'; nota = `Attenzione: il percorso passa per ${dubbio.chiusa}.`; } else if (piedi && chiave && navigator.onLine !== false) { rs = await tomtom(q, chiave); fonte = 'online'; } else throw e;
  }
  const v = rs.reduce((a, b) => b.secondi < a.secondi ? b : a), c = rs.reduce((a, b) => b.metri < a.metri ? b : a);
  for (const r of rs) r.nome = r === v ? 'Più veloce' : !r.pedaggio && v.pedaggio ? 'Senza pedaggio' : r === c && r.metri < v.metri * .95 ? 'Più corto' : 'Alternativa';
  return { rs, fonte, nota };
}
export const puntoA = (r, at) => { let i = 1; while (i < r.pts.length - 1 && r.cum[i] < at) i++; const a = r.pts[i - 1], b = r.pts[i], l = r.cum[i] - r.cum[i - 1], t = l ? Math.max(0, Math.min(1, (at - r.cum[i - 1]) / l)) : 0; return { p: [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t], dir: dir(a, b) }; };

export class Guida {
  constructor(r, modo) { Object.assign(this, { r, modo, seg: 1, at: 0, fuori: 0, detta: -1, fase: 0, via: false }); }
  /** Vero se si è sul percorso. */
  get su() { return !this.fuori; }
  passo(p, rotta, v, acc) {
    const r = this.r, n = r.pts.length; let best = 1e9, bi = this.seg, bt = 0, d0 = 0;
    for (let giro = 0, a = Math.max(1, this.seg - 3); giro < 2; giro++, a = 1) {
      for (let i = a; i < n; i++) { if (!giro && r.cum[i - 1] > this.at + 600 + v * 10) break; const [t, d] = proj(p, r.pts[i - 1], r.pts[i]); let c = d; if (v > 2.5 && rotta >= 0) { const x = Math.abs(ang(rotta, dir(r.pts[i - 1], r.pts[i]))); if (x > 60) c += (x - 60) / 2; } if (c < best - .01) { best = c; bi = i; bt = t; d0 = d; } }
      if (best < 60) break;
    }
    const tol = (this.modo === 'piedi' ? 25 : 28) + Math.min(acc, 35), giro = rotta < 0 ? 0 : Math.abs(ang(rotta, dir(r.pts[bi - 1], r.pts[bi])));
    // ha girato in un'altra via: la direzione lo dice prima della distanza; con un segnale pessimo si aspetta quello dopo
    if (acc <= 50) { const devia = v > 3 && giro > 45 && d0 > 14 + Math.min(acc, 30) * .6, gira = this.preciso && v > 3 && giro > 50 && d0 > 9 + Math.min(acc, 30) * .35; if (devia || gira || d0 > tol || (v > 4 && rotta >= 0 && best - d0 > 35)) this.fuori += devia && acc < 16 ? 2 : 1; else this.fuori = 0; } else if (d0 <= tol) this.fuori = 0;
    const s = { fuori: this.fuori >= 3, su: !this.fuori };
    if (!this.fuori) { this.seg = bi; this.at = r.cum[bi - 1] + (r.cum[bi] - r.cum[bi - 1]) * bt; Object.assign(s, puntoA(r, this.at)); } else { s.p = p; s.dir = rotta >= 0 ? rotta : 0; }
    s.limite = r.limit[this.seg]; s.sterrato = r.sterrato[this.seg]; s.resta = Math.max(0, r.metri - this.at);
    const l = r.cum[this.seg] - r.cum[this.seg - 1]; s.secondi = Math.max(0, r.secondi - r.time[this.seg - 1] - (l ? (r.time[this.seg] - r.time[this.seg - 1]) * (this.at - r.cum[this.seg - 1]) / l : 0));
    let k = r.man.findIndex((m) => m.tipo !== 'parti' && m.at > this.at + 1); if (k < 0) k = r.man.length - 1;
    s.man = r.man[k]; s.poi = r.man[k + 1]; s.tra = Math.max(0, s.man.at - this.at); s.arrivato = s.resta < (this.modo === 'piedi' ? 12 : 25);
    if (!this.fuori) s.di = this.parla(k, s, v);
    return s;
  }
  /** Con [tappa] il percorso finisce a una sosta: non si dice “a destinazione”. */
  parla(k, s, v) { const t = this.di(k, s, v); return this.tappa && t ? t.replace('arriverai a destinazione', 'arriverai alla sosta').replace(/ei arrivato( a destinazione)?/, 'ei arrivato alla sosta') : t; }
  di(k, s, v) {
    const lungo = this.modo === 'piedi' ? 60 : v > 25 ? 1500 : v > 15 ? 600 : 250, ora = this.modo === 'piedi' ? 18 : Math.max(35, v * 4.5), min = (t) => t[0].toLowerCase() + t.slice(1);
    if (!this.via) { this.via = true; if (s.tra > 400) { this.detta = k; this.fase = s.tra > lungo ? 1 : 2; return frase(this.r.man[0]) + '. Prosegui per ' + voceMetri(s.tra) + '.'; } }
    if (k !== this.detta) { this.detta = k; this.fase = 0; }
    if (this.fase < 3 && s.tra <= ora) { this.fase = 3; let t = frase(s.man); if (s.poi && s.poi.at - s.man.at < Math.max(60, v * 6)) t += ', poi ' + min(s.poi.tipo === 'arrivo' ? 'sei arrivato' : frase(s.poi)); return t + '.'; }
    if (this.fase < 2 && s.tra <= lungo) { this.fase = 2; return s.man.tipo === 'arrivo' ? `Tra ${voceMetri(s.tra)} arriverai a destinazione.` : `Tra ${voceMetri(s.tra)}, ${min(frase(s.man))}.`; }
    if (this.fase < 1) { this.fase = 1; if (s.tra > lungo * 2.5) return `Prosegui per ${voceMetri(s.tra)}.`; }
  }
}
/** Punto del percorso più vicino, fra due distanze: [metri, distanza, direzione]. */
const tratto = (r, da, a, p) => { let d = 1e9, at = 0, g = 0; for (let i = 1; i < r.pts.length; i++) { if (r.cum[i] < da) continue; if (r.cum[i - 1] > a) break; const [t, x] = proj(p, r.pts[i - 1], r.pts[i]); if (x < d - .01) { d = x; at = r.cum[i - 1] + (r.cum[i] - r.cum[i - 1]) * t; g = dir(r.pts[i - 1], r.pts[i]); } } return [at, d, g]; };
/** Quanto passa vicino a un punto nei primi metri. */
export const passaDa = (r, p, entro = 700) => tratto(r, 0, entro, p)[1];
/** Rientri preparati prima dell'errore: a ogni segnale decide se si è entrati in una strada sbagliata già prevista. Stesse regole dell'app (Anticipo.java). */
export class Anticipo {
  constructor(r) { Object.assign(this, { r, pronti: [], dubbio: null, conferme: 0 }); }
  sbagliata(p, rotta, v, acc, metri, preciso) {
    const no = () => { this.dubbio = null; this.conferme = 0; return null; }; if (!this.pronti.length || !(rotta >= 0) || acc > 30 || v < .8) return no();
    const mio = tratto(this.r, metri - 60, metri + 120 + v * 3, p), giro = Math.abs(ang(rotta, mio[2])), limite = Math.max(8, Math.min(14, acc * .9)); let b = null, suo = null;
    for (const x of this.pronti) { if (x.at > metri + 70 + v * 2 || x.at < metri - 120) continue; const d = this.verso(x.r, 260, p, rotta); if (!d || d[0] < 6 || d[1] > limite) continue; if (!suo || d[1] < suo[1]) { suo = d; b = x; } }
    // la strada giusta spiega la posizione altrettanto bene: nessun errore; con un segnale scarso servono più prove
    const scarso = acc > 13, certo = b && mio[1] > Math.max(10, acc * .9) && mio[1] > suo[1] + Math.max(5, acc * .5) && giro > 32, probabile = b && mio[1] > suo[1] + Math.max(8, acc) && mio[1] > acc * 1.3; if (!certo && !probabile) return no();
    this.conferme = b === this.dubbio ? this.conferme + 1 : 1; this.dubbio = b; return this.conferme >= (certo ? preciso && !scarso ? 1 : 2 : scarso ? 4 : 3) ? b.r : null;
  }
  verso(r, a, p, rotta) { let m = null; for (let i = 1; i < r.pts.length && r.cum[i - 1] <= a; i++) { const g = dir(r.pts[i - 1], r.pts[i]); if (r.cum[i] - r.cum[i - 1] < .5 || Math.abs(ang(rotta, g)) > 32) continue; const [t, d] = proj(p, r.pts[i - 1], r.pts[i]); if (!m || d < m[1]) m = [r.cum[i - 1] + (r.cum[i] - r.cum[i - 1]) * t, d]; } return m; }
}
const piatto = (t) => t.toLowerCase().normalize('NFD').replace(/\p{M}+/gu, '').replace(/[^a-z0-9]+/g, ' ').trim();
/** Le parole di un nome senza accenti; le sigle puntate contano anche unite: "P.M. Calzature" vale "pm calzature". */
export function parole(t, sigle = true) { const l = piatto(t).split(' ').filter(Boolean); if (!sigle) return l; const o = []; let u = ''; for (const x of [...l, '..']) { if (x.length === 1 && x >= 'a') { u += x; continue; } if (u.length > 1) o.push(u); u = ''; } return [...o, ...l]; }
const DA_POCO = new Set(['srl', 'srls', 'snc', 'sas', 'spa', 's', 'r', 'l', 'n', 'c', 'a', 'p', 'di', 'e', 'il', 'la', 'da', 'del', 'della', 'dei']);
/** Toglie i doppioni, anche da fonti diverse: stesse parole nel nome e stesso posto, oppure un nome che contiene l'altro a pochi passi. */
export function unisciLuoghi(...l) {
  const o = [], k = []; for (const x of l.flat()) {
    const n = piatto(x.nome ?? ''); if (!n) continue; let a = new Set(n.split(' ').filter((w) => !DA_POCO.has(w))); if (!a.size) a = new Set(n.split(' '));
    if (!o.some((y, i) => { const b = k[i], d = dist(x.p, y.p); if (d >= (x.paese || y.paese ? 4000 : 400)) return false; const [c, g] = a.size < b.size ? [a, b] : [b, a]; return [...c].every((w) => g.has(w)) && (c.size === g.size || c.size > 1 && d < 120); })) { o.push(x); k.push(a); }
  } return o.slice(0, 20);
}
/** Mette insieme due elenchi alternandoli, prima i luoghi che contengono tutte le parole scritte. */
export function intreccia(t, a, b) { const o = []; for (let i = 0; i < Math.max(a.length, b.length); i++) { if (a[i]) o.push(a[i]); if (b[i]) o.push(b[i]); } const si = (x) => x.paese || somiglia(t, x.nome + ' ' + (x.dove ?? '')); return [...o.filter(si), ...o.filter((x) => !si(x))]; }
/** Vero se ogni parola scritta comincia una parola del luogo. */
export function somiglia(t, nome) { const q = parole(t, false), p = parole(nome); return !!q.length && q.every((a) => p.some((b) => b.startsWith(a))); }
/** Negozi, vie, numeri civici e paesi da TomTom, che conosce molte attività assenti in OpenStreetMap. */
/** Il testo cercato: al sito va com'è, ci pensa lui a scriverlo nell'indirizzo. */
const cerco = (t, chiave) => chiave === 'sito' ? t.replace(/[/?#]/g, ' ').slice(0, 100) : encodeURIComponent(t);
const trovati = new Map(); // le ultime ricerche riuscite: cancellando una lettera non si richiedono di nuovo
export async function cercaTomTom(t, vicino, segnale, chiave) {
  const k = [t.trim().toLowerCase(), ...(vicino ?? []).map((x) => x.toFixed(2))].join('|'), pronti = trovati.get(k); if (pronti) return pronti.map((x) => ({ ...x }));
  const u = new URLSearchParams({ typeahead: 'true', countrySet: 'IT', language: 'it-IT', limit: '8' }); if (vicino) { u.set('lat', vicino[1].toFixed(4)); u.set('lon', vicino[0].toFixed(4)); }
  const x = await chiediTT(`/search/2/search/${cerco(t, chiave)}.json`, chiave, u, { signal: segnale }); if (!x.ok) return [];
  const l = (await x.json()).results.map((o) => {
    const d = o.address, via = [d.streetName, d.streetNumber].filter(Boolean).join(' '), paese = o.type === 'Geography', c = d.municipality ?? '', nome = o.poi?.name ?? (paese || !via ? (d.freeformAddress ?? '').replace(/^\d{5} /, '').split(',')[0] : via);
    const q = o.entryPoints?.find((e) => e.type === 'main')?.position ?? o.position; // di un negozio conta l'ingresso
    return { nome, dove: (o.poi ? [via, c] : [nome === c ? '' : c, d.countrySecondarySubdivision === c ? '' : d.countrySecondarySubdivision]).filter(Boolean).join(', '), p: [q.lon, q.lat], paese, negozio: !!o.poi };
  }).filter((o) => o.nome); trovati.set(k, l); if (trovati.size > 40) trovati.delete(trovati.keys().next().value); return l.map((x) => ({ ...x }));
}
/** Posizione esatta di un'attività di cui si conosce solo il centro della via o del paese; se non si trova torna null. */
export async function esatta(l, chiave) {
  const vicino = (p) => dist(p, l.p) < 12000, qui = `lat=${l.p[1].toFixed(4)}&lon=${l.p[0].toFixed(4)}`, s = AbortSignal.timeout(5000);
  if (chiave) {
    const r = (await cercaTomTom(l.nome + ' ' + l.comune, l.p, s, chiave)).find((x) => x.negozio && vicino(x.p) && somiglia(l.nome, x.nome)); if (r) return { ...l, p: r.p, dove: r.dove || l.dove, incerto: false };
    if (l.via) { const x = await chiediTT(`/search/2/geocode/${cerco(l.via + ', ' + l.comune, chiave)}.json`, chiave, `countrySet=IT&limit=1&${qui}`, { signal: s }), o = x.ok ? (await x.json()).results[0] : null; if (o && /Address|Street|Cross/.test(o.type)) { const q = o.entryPoints?.find((e) => e.type === 'main')?.position ?? o.position; if (vicino([q.lon, q.lat])) return { ...l, p: [q.lon, q.lat], incerto: false }; } }
  } else if (l.via) { const r = (await cerca(l.via + ' ' + l.comune, l.p, s, false)).find((x) => vicino(x.p)); if (r) return { ...l, p: r.p, incerto: false }; }
  return null;
}
const unici = (l) => l.filter((a, i) => a.nome && !l.slice(0, i).some((b) => b.nome === a.nome && (b.dove === a.dove || !a.dove) && dist(a.p, b.p) < 400));
/** [riserva]: Nominatim non ammette ricerche a ogni lettera, quindi si usa solo per un testo completo e se non c'è altro. */
export async function cerca(t, vicino, segnale, riserva = true) {
  const u = new URLSearchParams({ q: t, limit: '8', bbox: '6.6,35.4,18.6,47.1' }); if (vicino) { u.set('lat', vicino[1]); u.set('lon', vicino[0]); }
  let f = null;
  try { const x = await fetch('https://photon.komoot.io/api/?' + u, { signal: segnale }); if (x.ok) f = (await x.json()).features.map((e) => { const p = e.properties, via = [p.street, p.housenumber].filter(Boolean).join(' '); return { nome: p.name ?? via, dove: [p.name && via, p.city ?? p.district, p.county !== p.city && p.county].filter(Boolean).join(', '), p: e.geometry.coordinates }; }); } catch (e) { if (e.name === 'AbortError') throw e; }
  if (f) return unici(f); if (!riserva) return [];
  const x = await fetch('https://nominatim.openstreetmap.org/search?' + new URLSearchParams({ q: t, format: 'jsonv2', countrycodes: 'it', limit: '8', 'accept-language': 'it' }), { signal: segnale });
  return unici((await x.json()).map((e) => { const [a, ...b] = e.display_name.split(', '); return { nome: a, dove: b.slice(0, 3).join(', '), p: [+e.lon, +e.lat] }; }));
}

// --- sole: alba e tramonto per il giorno e il luogo dati ---
export function sole(p, quando = new Date()) {
  const rad = Math.PI / 180, sin = (g) => Math.sin(g * rad), g = new Date(quando); g.setHours(12, 0, 0, 0);
  const n = Math.round(g / 864e5 + 2440587.5 - 2451545), js = n - p[0] / 360, M = (357.5291 + .98560028 * js) % 360, C = 1.9148 * sin(M) + .02 * sin(2 * M) + .0003 * sin(3 * M), L = (M + C + 282.9372) % 360, jt = 2451545 + js + .0053 * sin(M) - .0069 * sin(2 * L), d = Math.asin(sin(L) * sin(23.44));
  const w = Math.acos(Math.max(-1, Math.min(1, (sin(-.833) - sin(p[1]) * Math.sin(d)) / (Math.cos(p[1] * rad) * Math.cos(d))))) / rad / 360, data = (j) => new Date((j - 2440587.5) * 864e5);
  return [data(jt - w), data(jt + w)];
}

// --- luoghi salvati: preferiti e destinazioni recenti, uniti fra più dispositivi ---
// voce: { n: nome, d: dove, a: latitudine, o: longitudine, t: casa|lavoro|preferito|recente, m: momento, x: eliminata }
export const chiaveVoce = (v) => v.t === 'casa' || v.t === 'lavoro' ? v.t : v.t + ':' + v.a.toFixed(4) + ',' + v.o.toFixed(4);
export function unisci(...liste) {
  const m = new Map(), vecchio = Date.now() - 90 * 864e5;
  for (const v of liste.flat()) { if (!v || !Number.isFinite(v.a) || !Number.isFinite(v.o)) continue; const k = chiaveVoce(v), p = m.get(k); if (!p) { m.set(k, v); continue; } const w = v.m > p.m ? v : p; m.set(k, w.x ? w : { ...w, c: Math.max(v.c ?? 1, p.c ?? 1) }); }
  const tutte = [...m.values()].filter((v) => !v.x || v.m > vecchio).sort((a, b) => b.m - a.m); let r = 0;
  return tutte.filter((v) => v.t !== 'recente' || v.x || ++r <= 40);
}

// --- luoghi utili intorno a un punto (OpenStreetMap) ---
export const UTILI = { benzinai: ['Benzinai', '["amenity"="fuel"]', 'Distributore', 6000], farmacie: ['Farmacie', '["amenity"="pharmacy"]', 'Farmacia', 3000], bar: ['Bar', '["amenity"~"^(bar|cafe)$"]', 'Bar', 2000], pizzerie: ['Pizzerie', '["amenity"~"restaurant|fast_food"]["cuisine"~"pizza"]', 'Pizzeria', 3000], ristoranti: ['Ristoranti', '["amenity"="restaurant"]', 'Ristorante', 2500], commerciali: ['Centri commerciali', '["shop"~"^(mall|department_store)$"]', 'Centro commerciale', 20000], parcheggi: ['Parcheggi', '["amenity"="parking"]["access"!~"private|customers"]', 'Parcheggio', 1500], stazioni: ['Stazioni', '["railway"~"^(station|halt)$"]', 'Stazione', 15000], fermate: ['Fermate autobus', '["highway"="bus_stop"]', 'Fermata', 1500], tabacchi: ['Tabacchi', '["shop"="tobacco"]', 'Tabaccheria', 3000], negozi: ['Negozi', '["shop"]', 'Negozio', 1500], ricarica: ['Colonnine', '["amenity"="charging_station"]', 'Colonnina di ricarica', 6000] };
const TAG = { benzinai: ['amenity:fuel'], farmacie: ['amenity:pharmacy'], bar: ['amenity:bar', 'amenity:cafe'], ristoranti: ['amenity:restaurant'], commerciali: ['shop:mall', 'shop:department_store'], parcheggi: ['amenity:parking'], ricarica: ['amenity:charging_station'], stazioni: ['railway:station', 'railway:halt'], fermate: ['highway:bus_stop'], tabacchi: ['shop:tobacco'], negozi: ['shop'], pizzerie: ['amenity:restaurant', 'amenity:fast_food'] };
/** Riserva quando i server di OpenStreetMap sono sovraccarichi: lo stesso servizio che cerca gli indirizzi. */
async function viciniPhoton(tipo, p) {
  const [, , generico, r] = UTILI[tipo], u = new URLSearchParams({ lat: p[1].toFixed(5), lon: p[0].toFixed(5), limit: 30 }); for (const t of TAG[tipo]) u.append('osm_tag', t);
  if (tipo === 'pizzerie') u.append('q', 'pizzeria'); else u.append('radius', Math.ceil(r * 4 / 1000));
  const x = await fetch('https://photon.komoot.io/' + (tipo === 'pizzerie' ? 'api/' : 'reverse') + '?' + u, { signal: AbortSignal.timeout(12000) }); if (!x.ok) throw new Error('photon ' + x.status);
  const l = (await x.json()).features.map((e) => { const q = e.properties, c = e.geometry.coordinates; return { nome: q.name ?? generico, dove: [[q.street, q.housenumber].filter(Boolean).join(' '), q.city].filter(Boolean).join(', '), p: c, km: dist(p, c) }; }).filter((e) => e.km < r * 4).sort((a, b) => a.km - b.km).slice(0, 15);
  if (!l.length) throw new Error('nessuno'); return l;
}
export async function vicini(tipo, p) { // se il primo servizio tarda più di tre secondi parte anche la riserva: vince chi risponde
  let fine = false; const primo = viciniOverpass(tipo, p).finally(() => { fine = true; }), riserva = new Promise((si, no) => { const via = () => viciniPhoton(tipo, p).then(si, no); primo.then((l) => { if (!l.length) via(); }, via); setTimeout(() => { if (!fine) via(); }, 3000); });
  try { return await Promise.any([primo.then((l) => { if (!l.length) throw new Error('nessuno'); return l; }), riserva]); } catch { return primo; }
}
async function viciniOverpass(tipo, p) {
  const [, f, generico, r0] = UTILI[tipo];
  for (const r of [r0, r0 * 4]) {
    const q = `[out:json][timeout:12];nwr${f}(around:${r},${p[1].toFixed(5)},${p[0].toFixed(5)});out center 120;`; let j = null;
    for (const s of ['https://overpass-api.de/api/interpreter', 'https://overpass.private.coffee/api/interpreter']) try { const x = await fetch(s, { method: 'POST', body: new URLSearchParams({ data: q }), signal: AbortSignal.timeout(13000) }); if (x.ok) { j = await x.json(); break; } } catch { /* si prova l'altro server */ }
    if (!j) throw new Error('Il servizio dei luoghi non risponde. Riprova fra poco.');
    const l = j.elements.map((e) => { const t = e.tags ?? {}, c = e.center ?? e; return { nome: t.name ?? t.brand ?? t.operator ?? generico, dove: [[t['addr:street'], t['addr:housenumber']].filter(Boolean).join(' '), t['addr:city']].filter(Boolean).join(', '), p: [c.lon, c.lat], km: dist(p, [c.lon, c.lat]) }; }).sort((a, b) => a.km - b.km);
    if (l.length || r > r0) return l.slice(0, 15);
  }
}

/** GPS e sensori insieme: stesse regole dell'app (Fusione.java). Il giroscopio segue le curve, l'accelerometro dice se si è fermi, la bussola dove si guarda. */
const norma = (d) => ((d % 360) + 360) % 360;
export class Fusione {
  constructor() { this.base = new Stabile(); Object.assign(this, { p: null, velocita: 0, rotta: -1, fermo: false, stimata: false, piedi: false, incerta: true, tGps: -1e9, vGps: 0, tAvanza: -1, passo: 0, deriva: 0, tGiro: -1e9, tMano: -1e9, girato: 0, sbagli: 0, st: new Float64Array(96), sr: new Float64Array(96), si: 0, sc: -1, tSc: -1e9, quietoDa: -1, inMarcia: -1, inSosta: -1, libera: false, ancorata: false, via: 0, lontano: 0, erroreV: 0, veloci: 0, tPrima: -1e9, tBussola: -1e9 }); } // libera: nessun percorso in corso, da fermi il veicolo resta inchiodato dov'è
  gira(t) { return t - this.tGiro < .5; }
  giro(g, altro, t) {
    const dt = t - this.tGiro; this.tGiro = t; if (dt <= 0 || dt > .5) return; this.girato = Math.max(Math.abs(g - this.deriva), Math.abs(altro));
    if (this.fermo && this.quieto(t) && Math.abs(g) < 4) { this.deriva += (g - this.deriva) * Math.min(1, dt * .5); return; }
    if (!this.piedi && (Math.abs(altro) > 45 || Math.abs(g) > 80)) this.tMano = t; if (this.rotta < 0 || (!this.piedi && (t - this.tMano < .8 || ((this.fermo || this.ancorata) && this.velocita < .3)))) return;
    this.rotta = norma(this.rotta + (g - this.deriva) * dt); if (t - this.st[(this.si + 95) % 96] >= .045) { this.st[this.si] = t; this.sr[this.si] = this.rotta; this.si = (this.si + 1) % 96; }
  }
  scossa(a, t) {
    const dt = Math.max(.005, Math.min(.5, t - this.tSc)), k = Math.min(1, dt / .6), k2 = Math.min(1, dt / 12); this.tSc = t; this.sc = this.sc < 0 ? a * a : this.sc + (a * a - this.sc) * k; const r = Math.sqrt(this.sc);
    if (t - this.tGps < 1.5) { if (this.vGps > 4) this.inMarcia = this.inMarcia < 0 ? r : this.inMarcia + (r - this.inMarcia) * k2; else if (this.vGps >= 0 && this.vGps < .25) this.inSosta = this.inSosta < 0 ? r : this.inSosta + (r - this.inSosta) * k2; }
    const soglia = this.inMarcia > 0 && this.inSosta > 0 && this.inMarcia > this.inSosta * 1.6 ? Math.max(.05, Math.min(.45, Math.sqrt(this.inMarcia * this.inSosta))) : .12;
    if (r < soglia && this.girato < 1.5) { if (this.quietoDa < 0) this.quietoDa = t; } else this.quietoDa = -1;
  }
  quieto(t) { return this.quietoDa >= 0 && t - this.tSc < 1 && t - this.quietoDa > 1.2; }
  bussola(d, errore, t) {
    if (errore > 35) return; if (this.piedi) { this.rotta = this.rotta < 0 || this.incerta ? d : norma(this.rotta + ang(this.rotta, d) * .12); this.incerta = false; }
    else if (this.incerta && this.velocita < 1.5) { if (this.rotta < 0) this.tBussola = t; else if (t - this.tBussola > 2.5) return; /* da fermi vale solo all'inizio: vicino al motore balla, e col telefono in mano l'auto girerebbe a ogni movimento */
      this.rotta = this.rotta < 0 ? d : norma(this.rotta + ang(this.rotta, d) * .1); }
  }
  gps(q, acc, v, d, t, piedi) {
    if (piedi !== this.piedi) { this.piedi = piedi; this.incerta = true; } const b = this.base; this.stimata = false; this.tAvanza = -1; this.passo = 0; this.vGps = v; this.tGps = t;
    const quieto = this.quieto(t), primo = !this.p, mosso = this.ancorata && this.libera && this.parte(q, acc, v, quieto, t); if (mosso) { this.ancorata = false; b.riparti(acc); }
    if (quieto && v < 1.6 && this.p) { b.segnale(q, acc, 0, -1, t, piedi); b.ferma(acc); } else b.segnale(q, acc, v, d, t, piedi);
    this.p = b.p.slice(); this.velocita = b.velocita; this.fermo = b.fermo; if (!this.libera) this.ancorata = false; else if (!mosso) this.inchioda(q, acc, v, quieto, primo); this.tPrima = t;
    if (this.fermo || d < 0 || v < (piedi ? .9 : 1.8) || (piedi && !this.incerta && t - this.tGiro < 1)) return this;
    if (this.rotta < 0 || this.incerta || !this.gira(t) || t - this.tMano < 1.5) { this.corregge(d); this.incerta = false; this.sbagli = 0; return this; }
    const e = ang(this.allora(t - .5), d); if (Math.abs(e) > 45) { if (++this.sbagli >= 2) { this.corregge(d); this.sbagli = 0; } } else { this.sbagli = 0; const k = Math.max(.06, .3 * v / (v + 5)); this.rotta = norma(this.rotta + e * k); for (let i = 0; i < 96; i++) this.sr[i] = norma(this.sr[i] + e * k); } return this;
  }
  /** Vero se ci si sta muovendo davvero. Al chiuso il GPS inventa anche la velocità: se non è alta e sicura ci si deve anche allontanare di quanto promette, per due segnali di fila. */
  parte(q, acc, v, quieto, t) {
    const d = dist(this.qui, q), cresce = d - (this.dPrima ?? 0), atteso = v * Math.max(.5, Math.min(10, t - this.tPrima));
    if (v - this.erroreV <= (this.piedi ? .55 : 1.4) || (quieto && v < 3)) { this.via = this.veloci = 0; return false; } v -= 2 * this.erroreV; if (v > (this.piedi ? 2 : 5) && acc <= 15 && !quieto) return true;
    this.veloci = v > (this.piedi ? 1.8 : 3.5) ? this.veloci + 1 : 0; if (this.veloci >= 2) return true;
    this.via = cresce > .4 * atteso ? this.via + 1 : 0; return this.via >= 2 && d > Math.max(this.piedi ? 4 : 6, .6 * acc);
  }
  /** Da fermi il punto disegnato non segue il segnale: si sposta una volta sola se ne arriva uno molto più preciso, o se resta lontano a lungo. */
  inchioda(q, acc, v, quieto, primo) {
    acc = Math.max(3, acc);
    if (!this.ancorata) { if (!this.fermo && !(primo && v < (this.piedi ? .55 : 1.4))) return; this.ancorata = true; this.qui = this.p; this.aAcc = acc; this.via = this.veloci = this.lontano = this.dPrima = 0; }
    else { const d = dist(this.qui, q); this.lontano = (v < 0 ? d > Math.max(18, 2.5 * acc) : d > Math.max(25, 3 * acc) && !(quieto && d < 60 + 2 * acc)) ? this.lontano + 1 : 0; const cresce = d - (this.dPrima ?? 0); this.dPrima = d;
      if (v < 0 && this.lontano >= 2 && cresce > 3) { this.ancorata = false; this.p = q.slice(); this.base.riparti(acc); return; } // chi non dà la velocità si capisce dallo spostamento
      if ((d > 3 * (acc + this.aAcc) && d > 40) || this.lontano >= 8 || (this.aAcc > 12 && acc <= this.aAcc * .5 && d > 3)) { this.qui = q.slice(); this.aAcc = acc; this.lontano = 0; } else if (d <= 3) this.aAcc = Math.min(this.aAcc, acc); }
    this.p = this.qui.slice(); this.velocita = 0; this.fermo = true;
  }
  corregge(d) { this.rotta = norma(d); this.sr.fill(this.rotta); }
  allora(t) { let d = 1e9, r = this.rotta; for (let i = 0; i < 96; i++) if (Math.abs(this.st[i] - t) < d) { d = Math.abs(this.st[i] - t); r = this.sr[i]; } return d < .3 ? r : this.rotta; }
  /** Metri fatti dall'ultima chiamata mentre il GPS tace, per esempio in galleria. */
  avanza(t) {
    const muto = t - this.tGps; if (muto < 2.5 || muto > 900 || !this.p) { if (muto > 900) this.stimata = false; return 0; } if (this.tAvanza < 0) { if (this.fermo || this.vGps < 3) return 0; this.tAvanza = this.tGps; this.passo = this.vGps; }
    const dt = Math.min(5, t - this.tAvanza); this.tAvanza = t; this.stimata = true; if (this.sc >= 0 && this.quieto(t)) this.passo = 0; else if (this.passo < this.vGps) this.passo = Math.min(this.vGps, this.passo + 1.2 * dt); this.velocita = this.passo; return this.passo * dt;
  }
}
/** Tiene la traccia del viaggio in corso: stesse regole dell'app (Registro.java). */
export class Registro {
  ora = null;
  scaduto(t) { return !!this.ora && t - this.ora.f > (this.ora.m === 'piedi' ? 600 : 300); }
  passo(q, metri, secondi, v, t, m) {
    let prima = null; if (this.ora && (this.scaduto(t) || this.ora.m !== m)) prima = this.chiudi(); const o = this.ora ??= { m, i: t - Math.round(secondi), f: t, k: 0, s: 0, x: 0, l: [] };
    o.f = t; o.k += metri; o.s += secondi; if (v > o.x && (secondi <= 0 || v < metri / secondi * 1.25 + 3)) o.x = v; if (!o.l.length || dist(o.l.at(-1), q) > 12) o.l.push(q); if (o.l.length > 6000) o.l = semplifica(o.l, 2000); return prima;
  }
  chiudi() { const o = this.ora; this.ora = null; return o && o.k >= 1000 && o.l.length > 1 ? o : null; }
}
export function semplifica(p, max) { for (let e = 4; ; e *= 1.6) { const o = dritti(p, e); if (o.length <= max) return o; } }
function dritti(p, e) { const n = p.length; if (n < 3) return p; const si = new Uint8Array(n), pila = [[0, n - 1]]; si[0] = si[n - 1] = 1; while (pila.length) { const [a, b] = pila.pop(); let m = e, k = -1; for (let i = a + 1; i < b; i++) { const d = proj(p[i], p[a], p[b])[1]; if (d > m) { m = d; k = i; } } if (k > 0) { si[k] = 1; pila.push([a, k], [k, b]); } } return p.filter((_, i) => si[i]); }
export function comprimi5(p) { let o = '', la = 0, lo = 0; const w = (v) => { v = v < 0 ? ~(v << 1) : v << 1; while (v >= 32) { o += String.fromCharCode((32 | (v & 31)) + 63); v >>= 5; } o += String.fromCharCode(v + 63); }; for (const [x, y] of p) { const a = Math.round(y * 1e5), b = Math.round(x * 1e5); w(a - la); w(b - lo); la = a; lo = b; } return o; }
export const decode5 = (s) => decode(s).map(([x, y]) => [x * 10, y * 10]);

/** Toglie il tremolio del GPS: stesse regole dell'app (Stabile.java). */
export class Stabile {
  constructor() { this.pronto = false; this.rotta = -1; this.fermo = false; this.via = this.lontano = this.quieto = 0; }
  /** I sensori dicono che il dispositivo è immobile: ci si ferma subito. */
  /** Ci si sta muovendo di sicuro: il prossimo segnale conta tutto, senza aspettarne altri. */
  riparti(acc) { if (!this.fermo) return; this.fermo = false; this.via = this.lontano = this.quieto = 0; this.varianza = Math.max(3, acc) ** 2 * 4; }
  ferma(acc) { this.velocita = 0; if (!this.pronto) return; this.peso = Math.max(this.peso ?? 0, 30 / Math.max(3, acc) ** 2); if (this.fermo) return; this.fermo = true; this.via = this.lontano = 0; }
  segnale(q, acc, v, d0, t, piedi) {
    acc = Math.max(3, acc); const dt = Math.max(.05, Math.min(30, t - this.tempo));
    if (!this.pronto || (t - this.tempo > 60 && !(this.fermo && dist(this.p, q) < 40))) { Object.assign(this, { pronto: true, p: q.slice(), varianza: acc * acc, tempo: t, velocita: Math.max(0, v), fermo: false, via: 0, lontano: 0, quieto: 0, peso: 0 }); if (d0 >= 0) this.rotta = d0; return this; }
    const d = dist(this.p, q), parte = piedi ? .55 : 1.4, sosta = piedi ? .3 : .8, u = v >= 0 ? v : d > acc ? d / dt : 0, verso = (k) => { this.p = [this.p[0] + (q[0] - this.p[0]) * k, this.p[1] + (q[1] - this.p[1]) * k]; }; this.tempo = t;
    if (this.fermo) {
      const soglia = Math.max(piedi ? 10 : 14, Math.min(60, acc * 1.4)); this.via = u > parte ? this.via + 1 : 0; this.lontano = d > soglia ? this.lontano + 1 : 0;
      if (this.lontano >= 4 && v >= 0 && !this.via) { verso(Math.min(1, .7 * dt / d)); this.velocita = 0; return this; }
      if (this.via >= 2 || u > parte * 3 || this.lontano >= 4) { this.fermo = false; this.via = this.lontano = this.quieto = 0; this.varianza = acc * acc * 4; }
      else { this.velocita = 0; if (d <= soglia) { const p = 1 / (acc * acc); this.peso = Math.min(this.peso + p, 60 * p); verso(p / this.peso * .5); } return this; }
    }
    this.varianza += dt * Math.max(piedi ? 1.2 : 2.5, u * 1.3) ** 2; const k = this.varianza / (this.varianza + acc * acc); verso(k); this.varianza *= 1 - k;
    this.velocita = u; if (d0 >= 0 && u > (piedi ? .7 : 1.5)) this.rotta = d0; this.quieto = u < sosta ? this.quieto + 1 : 0;
    if (this.quieto >= 3) { this.fermo = true; this.peso = 4 / (acc * acc); this.velocita = 0; this.via = this.lontano = 0; } return this;
  }
}
