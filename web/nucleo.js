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
  return ({ parti: s ? 'Parti da ' + s : 'Parti', sx: 'Svolta a sinistra' + i, dx: 'Svolta a destra' + i, legg_sx: 'Svolta leggermente a sinistra' + i, legg_dx: 'Svolta leggermente a destra' + i, str_sx: 'Svolta stretta a sinistra' + i, str_dx: 'Svolta stretta a destra' + i, tieni_sx: 'Mantieni la sinistra' + p, tieni_dx: 'Mantieni la destra' + p, inversione: 'Fai inversione a U', rotatoria: m.exit ? `Alla rotatoria prendi la ${ORD[Math.min(m.exit, 8) - 1]} uscita` + p : 'Entra nella rotatoria', uscita_dx: "Prendi l'uscita a destra" + p, uscita_sx: "Prendi l'uscita a sinistra" + p, immissione: 'Immettiti' + (s ? ' su ' + s : ''), traghetto: 'Prendi il traghetto', arrivo: 'Sei arrivato a destinazione' })[m.tipo] ?? 'Prosegui dritto' + (s ? ' su ' + s : '');
}
export const metri = (m) => m >= 1e4 ? Math.round(m / 1000) + ' km' : m >= 950 ? (Math.round(m / 100) / 10).toFixed(1).replace('.', ',') + ' km' : (m > 250 ? Math.round(m / 50) * 50 : Math.round(m / 10) * 10) + ' m';
export const voceMetri = (m) => { if (m >= 950) { const k = Math.round(m / 100) / 10; if (k >= 10 || Number.isInteger(k)) { const v = Math.round(m / 1000); return v === 1 ? 'un chilometro' : v + ' chilometri'; } return String(k).replace('.', ',') + ' chilometri'; } return Math.max(10, m > 300 ? Math.round(m / 100) * 100 : m > 50 ? Math.round(m / 50) * 50 : Math.round(m / 10) * 10) + ' metri'; };
export const tempo = (s) => { const m = Math.max(1, Math.round(s / 60)); return m < 60 ? m + ' min' : m < 1440 ? Math.floor(m / 60) + ' h' + (m % 60 ? ' ' + String(m % 60).padStart(2, '0') : '') : (Math.round(m / 144) / 10 + '').replace('.', ',') + ' giorni'; };
const isRef = (s) => /^(A|SS|SP|SR|RA|SC|E|T|NSA|D)\s?\d+/.test(s) && s.length <= 12;

function crea(pts) { const r = { pts, cum: [0], time: new Array(pts.length).fill(0), limit: new Array(pts.length).fill(0), sterrato: new Array(pts.length).fill(false), man: [], ritardo: -1 }; for (let i = 1; i < pts.length; i++) r.cum[i] = r.cum[i - 1] + dist(pts[i - 1], pts[i]); r.metri = r.cum.at(-1); return r; }
function chiudi(r) { const len = {}; r.man.forEach((m, i) => { m.at = r.cum[Math.min(m.idx, r.cum.length - 1)]; }); r.man.forEach((m, i) => { const k = m.ref || m.via; if (k) { len[k] ??= [0, m.ref]; len[k][0] += (r.man[i + 1]?.at ?? r.metri) - m.at; } }); const b = Object.entries(len).sort((a, c) => c[1][0] - a[1][0])[0]; r.via = b?.[0] ?? ''; r.ref = b?.[1][1] ?? ''; r.sterrati = r.sterrato.reduce((s, v, i) => s + (v && i ? r.cum[i] - r.cum[i - 1] : 0), 0); return r; }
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
async function valhalla(q) {
  const c = { auto: 'auto', moto: 'motorcycle', piedi: 'pedestrian' }[q.modo], o = q.modo === 'piedi'
    ? { use_tracks: [.1, .5, 1][q.sterrate], max_hiking_difficulty: q.sterrate === 2 ? 3 : 1, use_ferry: q.traghetti ? 0 : .5 }
    : { use_tolls: q.caselli ? 0 : .6, ...(q.caselli ? { toll_booth_penalty: 3600 } : {}), use_highways: q.autostrade ? 0 : q.panoramiche ? .1 : 1, use_ferry: q.traghetti ? 0 : .5, use_tracks: [0, .3, 1][q.sterrate], ...(q.sterrate === 0 ? { exclude_unpaved: true } : {}), ...(q.modo === 'moto' ? { use_trails: q.sterrate === 2 ? .8 : 0 } : {}) };
  const da = { lon: q.da[0], lat: q.da[1], type: 'break' }; if (q.direzione >= 0 && q.modo !== 'piedi') Object.assign(da, { heading: Math.round(q.direzione) % 360, heading_tolerance: 60 });
  const S = 'https://valhalla1.openstreetmap.de';
  const post = async (p, b) => { const x = await fetch(S + p, { method: 'POST', body: JSON.stringify(b) }); if (!x.ok) throw new Error((await x.json().catch(() => ({}))).error ?? 'errore ' + x.status); return x.json(); };
  const j = await post('/route', { locations: [da, { lon: q.a[0], lat: q.a[1], type: 'break' }], costing: c, costing_options: { [c]: o }, language: 'it-IT', units: 'kilometers', alternates: 2 });
  const rs = [j.trip, ...(j.alternates ?? []).map((a) => a.trip)].map(daValhalla);
  await Promise.all(rs.slice(0, 1).map(async (r) => { if (r.metri > 18e4 || r.pts.length > 15000) return; try {
    const t = await post('/trace_attributes', { shape: r.pts.map((p) => ({ lon: p[0], lat: p[1] })), costing: c, shape_match: 'walk_or_snap', filters: { action: 'include', attributes: ['edge.speed_limit', 'edge.unpaved', 'edge.end_shape_index', 'shape'] } });
    const sh = decode(t.shape), cu = [0]; for (let i = 1; i < sh.length; i++) cu[i] = cu[i - 1] + dist(sh[i - 1], sh[i]); const k = r.metri / cu.at(-1); let n = 1; if (k < .9 || k > 1.1) return;
    for (const e of t.edges) { const f = cu[e.end_shape_index] * k + 1; while (n < r.cum.length && r.cum[n] <= f) { if (e.speed_limit > 0 && e.speed_limit <= 130) r.limit[n] = e.speed_limit; r.sterrato[n] = !!e.unpaved; n++; } } chiudi(r);
  } catch { /* informazioni facoltative */ } }));
  return rs;
}
const TT = { DEPART: 'parti', ARRIVE: 'arrivo', ARRIVE_LEFT: 'arrivo', ARRIVE_RIGHT: 'arrivo', TURN_RIGHT: 'dx', TURN_LEFT: 'sx', BEAR_RIGHT: 'legg_dx', BEAR_LEFT: 'legg_sx', SHARP_RIGHT: 'str_dx', SHARP_LEFT: 'str_sx', KEEP_RIGHT: 'tieni_dx', KEEP_LEFT: 'tieni_sx', MAKE_UTURN: 'inversione', TRY_MAKE_UTURN: 'inversione', TAKE_EXIT: 'uscita_dx', MOTORWAY_EXIT_RIGHT: 'uscita_dx', MOTORWAY_EXIT_LEFT: 'uscita_sx', TAKE_FERRY: 'traghetto', ENTER_MOTORWAY: 'immissione', ENTER_FREEWAY: 'immissione', ENTER_HIGHWAY: 'immissione', ENTRANCE_RAMP: 'immissione' };
async function tomtom(q, chiave, riquadri = []) {
  const f = (p) => p[1].toFixed(6) + ',' + p[0].toFixed(6), u = new URLSearchParams({ key: chiave, traffic: 'true', instructionsType: 'text', language: 'it-IT', travelMode: { auto: 'car', moto: 'motorcycle', piedi: 'pedestrian' }[q.modo], routeType: q.panoramiche && q.modo !== 'piedi' ? 'thrilling' : 'fastest' });
  for (const s of ['motorway', 'tollRoad', 'speedLimit']) u.append('sectionType', s);
  if (q.modo !== 'piedi') { if (q.caselli) u.append('avoid', 'tollRoads'); if (q.autostrade) u.append('avoid', 'motorways'); if (!q.sterrate) u.append('avoid', 'unpavedRoads'); }
  if (q.traghetti) u.append('avoid', 'ferries'); if (!q.panoramiche) u.append('maxAlternatives', '2');
  const x = await fetch(`https://api.tomtom.com/routing/1/calculateRoute/${f(q.da)}:${f(q.a)}/json?${u}`, riquadri.length ? { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ avoidAreas: { rectangles: riquadri.slice(0, 10).map(([s, w, n, e]) => ({ southWestCorner: { latitude: s, longitude: w }, northEastCorner: { latitude: n, longitude: e } })) } }) } : undefined); if (!x.ok) throw new Error('traffico ' + x.status);
  return (await x.json()).routes.map((o) => {
    const r = crea(o.legs.flatMap((l) => l.points.map((p) => [p.longitude, p.latitude]))); let li = 0, lt = 0;
    for (const i of o.guidance?.instructions ?? []) { const idx = Math.min(i.pointIndex, r.pts.length - 1); riempi(r, li, idx, lt, i.travelTimeInSeconds); li = idx; lt = i.travelTimeInSeconds; r.man.push({ tipo: i.maneuver.startsWith('ROUNDABOUT') ? 'rotatoria' : TT[i.maneuver] ?? 'dritto', idx, exit: i.roundaboutExitNumber ?? 0, via: i.street ?? '', ref: i.roadNumbers?.[0] ?? '' }); }
    r.secondi = o.summary.travelTimeInSeconds; r.ritardo = o.summary.trafficDelayInSeconds; riempi(r, li, r.pts.length - 1, lt, r.secondi);
    for (const s of o.sections ?? []) { if (s.sectionType.startsWith('TOLL')) r.pedaggio = true; if (s.sectionType === 'MOTORWAY') r.autostrada = true; if (s.sectionType === 'SPEED_LIMIT') r.limit.fill(s.maxSpeedLimitInKmh ?? 0, s.startPointIndex + 1, s.endPointIndex + 1); }
    return chiudi(r);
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
  lungo(r, modo) {
    const o = [], visti = new Set(); if (modo === 'piedi') return o;
    for (let i = 1; i < r.pts.length; i++) { const a = r.pts[i - 1], b = r.pts[i], d = r.cum[i] - r.cum[i - 1]; if (d > 3000) continue; const passi = Math.max(1, Math.ceil(d / 100));
      for (let k = 0; k <= passi; k++) { const q = [a[0] + (b[0] - a[0]) * k / passi, a[1] + (b[1] - a[1]) * k / passi], y = Math.floor(q[1] / .002), x = Math.floor(q[0] / .002);
        for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) for (const j of this.g.get(this.k(y + dy, x + dx)) ?? []) if (!visti.has(j) && dist(q, this.p(j)) < 120) { visti.add(j); const t = this.prova(r, i, j, modo); if (t) o.push(t); } } }
    return o;
  }
  prova(r, i, j, modo) {
    const o = 12 + j * 19, v = this.v, tipo = v.getUint8(o + 18); if (tipo === 4 && modo === 'moto') return null;
    const p = this.p(j), da = [p[0] + v.getInt16(o + 10) / 1e5, p[1] + v.getInt16(o + 8) / 1e5], a = [p[0] + v.getInt16(o + 14) / 1e5, p[1] + v.getInt16(o + 12) / 1e5], lungo = v.getUint16(o + 16), largo = 260 + lungo, n = r.pts.length;
    const vicino = (s, z, q) => { let d = 1e9, at = 0, dr = 0; for (let k = Math.max(1, s); k <= z; k++) { const [t, w] = proj(q, r.pts[k - 1], r.pts[k]); if (w < d) { d = w; at = r.cum[k - 1] + (r.cum[k] - r.cum[k - 1]) * t; dr = dir(r.pts[k - 1], r.pts[k]); } } return [at, d, dr]; };
    let s = i, z = i; while (s > 1 && r.cum[i] - r.cum[s - 1] < largo) s--; while (z < n - 1 && r.cum[z] - r.cum[i] < largo) z++;
    const m = vicino(s, z, p); if (m[1] > 7) return null; const giro = lungo * 1.3 + 15; let e = z; while (s < z && r.cum[s] < m[0] - giro) s++; while (e > s && r.cum[e - 1] > m[0] + giro) e--;
    const u = vicino(s, e, da), w = vicino(s, e, a); if (u[1] > 9 || w[1] > 9 || u[1] + w[1] + m[1] > 17) return null;
    const corda = dist(da, a), fatto = Math.abs(w[0] - u[0]); if (fatto < .6 * corda || fatto > lungo * 1.7 + 8 || (m[0] - u[0]) * (w[0] - m[0]) <= 0) return null;
    if (corda > 3) { let c = Math.abs(ang(dir(da, a), m[2])); if (c > 90) c = 180 - c; if (c > (lungo < 25 ? 28 : 50)) return null; }
    if (tipo !== 1 && (m[0] < 150 || r.metri - m[0] < 150)) return null;
    const h = Math.max(4, Math.min(12, lungo / 4)) / 111320, l = h / Math.cos(p[1] * K); return { p, tipo, lungo, at: m[0], riquadro: [p[1] - h, p[0] - l, p[1] + h, p[0] + l], nome: { 1: 'una scalinata', 2: 'una via pedonale', 3: 'una strada chiusa ai veicoli' }[tipo] ?? 'una strada molto stretta' };
  }
}
/** Percorsi con il traffico solo su strade che auto e moto possono fare; se passano da un tratto chiuso si richiedono evitandolo. */
async function percorribili(q, chiave, vietate) {
  let rs = await tomtom(q, chiave), chiusi = []; const primi = rs; if (!vietate) return { rs };
  for (let giro = 0; ; giro++) {
    const buoni = [], nuovi = []; for (const r of rs) { const t = vietate.lungo(r, q.modo); if (t.length) nuovi.push(...t); else buoni.push(r); }
    if (buoni.length) return { rs: buoni, nota: giro ? `Ho cambiato strada: la più veloce passava per ${chiusi[0].nome}.` : '' };
    for (const t of nuovi) if (!chiusi.some((c) => c.p[0] === t.p[0] && c.p[1] === t.p[1])) chiusi.push(t);
    if (giro === 3 || chiusi.length > 10) break; try { rs = await tomtom(q, chiave, chiusi.map((t) => t.riquadro)); } catch (e) { console.warn(e); break; } if (!rs.length) break;
  }
  return { rs: primi, chiusa: chiusi[0].nome };
}
export async function calcola(q, chiave, vietate) {
  let rs, fonte, nota = '', dubbio = null; const piedi = q.modo === 'piedi'; // a piedi contano sentieri e scale, che OpenStreetMap conosce meglio
  if (chiave && !piedi) try { const x = await percorribili(q, chiave, vietate); if (x.chiusa) dubbio = x; else { rs = x.rs; fonte = 'traffico'; nota = x.nota ?? ''; } } catch (e) { console.warn(e); }
  if (!rs?.length) try { rs = await valhalla(q); fonte = 'online'; for (const r of rs) adattaOrario(r, q.modo);
    if (dubbio) { // partenza o arrivo dove le auto non entrano: stesso viaggio dalla prima strada aperta, di nuovo con il traffico
      nota = `Il percorso con il traffico passava per ${dubbio.chiusa}: questo la evita, ma i tempi sono senza traffico.`; const da = rs[0].pts[0], a = rs[0].pts.at(-1), lontano = dist(da, q.da);
      if (lontano > 12 || dist(a, q.a) > 12) try { const x = await percorribili({ ...q, da, a, direzione: lontano > 60 ? -1 : q.direzione }, chiave, vietate); if (!x.chiusa && x.rs.length) { rs = x.rs; fonte = 'traffico'; nota = `Ho cambiato strada: la più veloce passava per ${dubbio.chiusa}.`; } } catch (e) { console.warn(e); }
    } } catch (e) {
    if (dubbio) { rs = dubbio.rs; fonte = 'traffico'; nota = `Attenzione: il percorso passa per ${dubbio.chiusa}.`; } else if (piedi && chiave) { rs = await tomtom(q, chiave); fonte = 'online'; } else throw e;
  }
  const v = rs.reduce((a, b) => b.secondi < a.secondi ? b : a), c = rs.reduce((a, b) => b.metri < a.metri ? b : a);
  for (const r of rs) r.nome = r === v ? 'Più veloce' : !r.pedaggio && v.pedaggio ? 'Senza pedaggio' : r === c && r.metri < v.metri * .95 ? 'Più corto' : 'Alternativa';
  return { rs, fonte, nota };
}
export const puntoA = (r, at) => { let i = 1; while (i < r.pts.length - 1 && r.cum[i] < at) i++; const a = r.pts[i - 1], b = r.pts[i], l = r.cum[i] - r.cum[i - 1], t = l ? Math.max(0, Math.min(1, (at - r.cum[i - 1]) / l)) : 0; return { p: [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t], dir: dir(a, b) }; };

export class Guida {
  constructor(r, modo) { Object.assign(this, { r, modo, seg: 1, at: 0, fuori: 0, detta: -1, fase: 0, via: false }); }
  passo(p, rotta, v, acc) {
    const r = this.r, n = r.pts.length; let best = 1e9, bi = this.seg, bt = 0, d0 = 0;
    for (let giro = 0, a = Math.max(1, this.seg - 3); giro < 2; giro++, a = 1) {
      for (let i = a; i < n; i++) { if (!giro && r.cum[i - 1] > this.at + 600 + v * 10) break; const [t, d] = proj(p, r.pts[i - 1], r.pts[i]); let c = d; if (v > 2.5 && rotta >= 0) { const x = Math.abs(ang(rotta, dir(r.pts[i - 1], r.pts[i]))); if (x > 60) c += (x - 60) / 2; } if (c < best - .01) { best = c; bi = i; bt = t; d0 = d; } }
      if (best < 60) break;
    }
    const tol = (this.modo === 'piedi' ? 25 : 28) + Math.min(acc, 35), giro = rotta < 0 ? 0 : Math.abs(ang(rotta, dir(r.pts[bi - 1], r.pts[bi])));
    // ha girato in un'altra via: la direzione lo dice prima della distanza; con un segnale pessimo si aspetta quello dopo
    if (acc <= 50) { const devia = v > 3 && giro > 45 && d0 > 14 + Math.min(acc, 30) * .6; if (devia || d0 > tol || (v > 4 && rotta >= 0 && best - d0 > 35)) this.fuori += devia && acc < 16 ? 2 : 1; else this.fuori = 0; } else if (d0 <= tol) this.fuori = 0;
    const s = { fuori: this.fuori >= 3, su: !this.fuori };
    if (!this.fuori) { this.seg = bi; this.at = r.cum[bi - 1] + (r.cum[bi] - r.cum[bi - 1]) * bt; Object.assign(s, puntoA(r, this.at)); } else { s.p = p; s.dir = rotta >= 0 ? rotta : 0; }
    s.limite = r.limit[this.seg]; s.sterrato = r.sterrato[this.seg]; s.resta = Math.max(0, r.metri - this.at);
    const l = r.cum[this.seg] - r.cum[this.seg - 1]; s.secondi = Math.max(0, r.secondi - r.time[this.seg - 1] - (l ? (r.time[this.seg] - r.time[this.seg - 1]) * (this.at - r.cum[this.seg - 1]) / l : 0));
    let k = r.man.findIndex((m) => m.tipo !== 'parti' && m.at > this.at + 1); if (k < 0) k = r.man.length - 1;
    s.man = r.man[k]; s.poi = r.man[k + 1]; s.tra = Math.max(0, s.man.at - this.at); s.arrivato = s.resta < (this.modo === 'piedi' ? 12 : 25);
    if (!this.fuori) s.di = this.parla(k, s, v);
    return s;
  }
  parla(k, s, v) {
    const lungo = this.modo === 'piedi' ? 60 : v > 25 ? 1500 : v > 15 ? 600 : 250, ora = this.modo === 'piedi' ? 18 : Math.max(35, v * 4.5), min = (t) => t[0].toLowerCase() + t.slice(1);
    if (!this.via) { this.via = true; if (s.tra > 400) { this.detta = k; this.fase = s.tra > lungo ? 1 : 2; return frase(this.r.man[0]) + '. Prosegui per ' + voceMetri(s.tra) + '.'; } }
    if (k !== this.detta) { this.detta = k; this.fase = 0; }
    if (this.fase < 3 && s.tra <= ora) { this.fase = 3; let t = frase(s.man); if (s.poi && s.poi.at - s.man.at < Math.max(60, v * 6)) t += ', poi ' + min(s.poi.tipo === 'arrivo' ? 'sei arrivato' : frase(s.poi)); return t + '.'; }
    if (this.fase < 2 && s.tra <= lungo) { this.fase = 2; return s.man.tipo === 'arrivo' ? `Tra ${voceMetri(s.tra)} arriverai a destinazione.` : `Tra ${voceMetri(s.tra)}, ${min(frase(s.man))}.`; }
    if (this.fase < 1) { this.fase = 1; if (s.tra > lungo * 2.5) return `Prosegui per ${voceMetri(s.tra)}.`; }
  }
}
const unici = (l) => l.filter((a, i) => a.nome && !l.slice(0, i).some((b) => b.nome === a.nome && (b.dove === a.dove || !a.dove) && dist(a.p, b.p) < 400));
export async function cerca(t, vicino, segnale) {
  const u = new URLSearchParams({ q: t, limit: '8', bbox: '6.6,35.4,18.6,47.1' }); if (vicino) { u.set('lat', vicino[1]); u.set('lon', vicino[0]); }
  let f = null;
  try { const x = await fetch('https://photon.komoot.io/api/?' + u, { signal: segnale }); if (x.ok) f = (await x.json()).features.map((e) => { const p = e.properties, via = [p.street, p.housenumber].filter(Boolean).join(' '); return { nome: p.name ?? via, dove: [p.name && via, p.city ?? p.district, p.county !== p.city && p.county].filter(Boolean).join(', '), p: e.geometry.coordinates }; }); } catch (e) { if (e.name === 'AbortError') throw e; }
  if (f) return unici(f);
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
export const UTILI = { benzinai: ['Benzinai', '["amenity"="fuel"]', 'Distributore', 6000], farmacie: ['Farmacie', '["amenity"="pharmacy"]', 'Farmacia', 3000], bar: ['Bar', '["amenity"~"^(bar|cafe)$"]', 'Bar', 2000], pizzerie: ['Pizzerie', '["amenity"~"restaurant|fast_food"]["cuisine"~"pizza"]', 'Pizzeria', 3000], ristoranti: ['Ristoranti', '["amenity"="restaurant"]', 'Ristorante', 2500], commerciali: ['Centri commerciali', '["shop"~"^(mall|department_store)$"]', 'Centro commerciale', 20000], parcheggi: ['Parcheggi', '["amenity"="parking"]["access"!~"private|customers"]', 'Parcheggio', 1500], ricarica: ['Colonnine', '["amenity"="charging_station"]', 'Colonnina di ricarica', 6000] };
const TAG = { benzinai: ['amenity:fuel'], farmacie: ['amenity:pharmacy'], bar: ['amenity:bar', 'amenity:cafe'], ristoranti: ['amenity:restaurant'], commerciali: ['shop:mall', 'shop:department_store'], parcheggi: ['amenity:parking'], ricarica: ['amenity:charging_station'], pizzerie: ['amenity:restaurant', 'amenity:fast_food'] };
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

/** Toglie il tremolio del GPS: stesse regole dell'app (Stabile.java). */
export class Stabile {
  constructor() { this.pronto = false; this.rotta = -1; this.fermo = false; this.via = this.lontano = this.quieto = 0; }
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
