// In città o fuori, letto dalla mappa che è già sullo schermo: niente rete in più e nessuna posizione inviata.
import { dist } from './nucleo.js';
const CASE = ['residential', 'suburb', 'quarter', 'neighbourhood', 'commercial', 'retail', 'garages', 'school', 'kindergarten', 'university', 'college', 'hospital', 'library', 'stadium'], FABBRICHE = ['industrial', 'railway', 'bus_station', 'cemetery', 'military', 'pitch', 'playground', 'track', 'zoo', 'theme_park'];
const dentro = (p, anelli) => { let si = false; for (const a of anelli) for (let i = 0, j = a.length - 1; i < a.length; j = i++) if (a[i][1] > p[1] !== a[j][1] > p[1] && p[0] < (a[j][0] - a[i][0]) * (p[1] - a[i][1]) / (a[j][1] - a[i][1]) + a[i][0]) si = !si; return si; };
/** Il riquadro già arrivato in cui cade il punto, il più dettagliato; niente se la mappa lì non c'è ancora. */
export const riquadro = (mappa, p) => { const s = Math.sin(p[1] * Math.PI / 180), X = (p[0] + 180) / 360, Y = .5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI); let t = null; for (const r of mappa.style?.tileManagers?.mappa?._inViewTiles?.getAllTiles() ?? []) { const c = r.tileID.canonical, n = 2 ** c.z; if (Math.floor(X * n) === c.x && Math.floor(Y * n) === c.y && r.hasData() && !(t && t.r.tileID.canonical.z >= c.z)) t = { r, x: X * n - c.x, y: Y * n - c.y, n }; } return t; };
const forme = (r, strato) => { const l = []; r.querySourceFeatures(l, { sourceLayer: strato }); return l; };
// ogni riquadro si legge una volta sola: le zone con i loro contorni, e quanti metri quadri di edifici cadono in ogni casella di una scacchiera
const N = 64, letti = new WeakMap();
function leggi(t) {
  const k = t.r.latestFeatureIndex; let o = k && letti.get(k); if (o) return o; o = { zone: [], edifici: new Float32Array(N * N) }; if (k) letti.set(k, o);
  for (const f of forme(t.r, 'landuse')) { const c = f.properties.class, casa = CASE.includes(c); if (!casa && !FABBRICHE.includes(c)) continue; const g = f.geometry; for (const anelli of g.type === 'Polygon' ? [g.coordinates] : g.type === 'MultiPolygon' ? g.coordinates : []) { let w = 180, e = -180, s = 90, n = -90; for (const [x, y] of anelli[0]) { w = Math.min(w, x); e = Math.max(e, x); s = Math.min(s, y); n = Math.max(n, y); } o.zone.push({ casa, anelli, w, e, s, n }); } }
  // sulla mappa tanti edifici stanno in un'unica forma: si guardano i contorni uno per uno. I cortili hanno il verso opposto e si tolgono da soli
  for (const f of forme(t.r, 'building')) { const v = f._vectorTileFeature, e = v.extent; for (const g of v.loadGeometry()) { let a = 0, x = 0, y = 0; for (let i = 0, j = g.length - 1; i < g.length; j = i++) { a += (g[j].x - g[i].x) * (g[j].y + g[i].y); x += g[i].x; y += g[i].y; } const X = Math.floor(x / g.length / e * N), Y = Math.floor(y / g.length / e * N); if (X >= 0 && Y >= 0 && X < N && Y < N) o.edifici[Y * N + X] += a / 2 / e / e; } }
  return o;
}
/** Quanta parte del terreno attorno, in un quadrato di circa duecento metri, è coperta da edifici. */
function coperto(t, lat) {
  const m = 40075016.7 * Math.cos(lat * Math.PI / 180) / t.n, k = 100 / m * N, { edifici } = leggi(t); let area = 0, caselle = 0; // [m]: metri del lato del riquadro
  for (let Y = Math.max(0, Math.round(t.y * N - k)); Y < Math.min(N, Math.round(t.y * N + k)); Y++) for (let X = Math.max(0, Math.round(t.x * N - k)); X < Math.min(N, Math.round(t.x * N + k)); X++) { area += edifici[Y * N + X]; caselle++; } return caselle ? Math.abs(area) * N * N / caselle : 0;
}
/** Vero fra le case, falso in campagna, null dove non si può dire: zone industriali, ferrovie, campi sportivi, o mappa non ancora arrivata. La strada spesso resta fuori dai contorni delle case: si guarda anche a cinquanta metri attorno. Molti centri storici sulla mappa non hanno un contorno: lì si contano gli edifici. */
export function fraLeCase(mappa, p) {
  const t = riquadro(mappa, p); if (!t) return null; const y = 50 / 111320, x = y / Math.cos(p[1] * Math.PI / 180), punti = [p]; for (let i = 0; i < 8; i++) punti.push([p[0] + x * Math.cos(i * Math.PI / 4), p[1] + y * Math.sin(i * Math.PI / 4)]);
  const case1 = new Set(), altro = new Set();
  for (const z of leggi(t).zone) { if (p[0] < z.w - x || p[0] > z.e + x || p[1] < z.s - y || p[1] > z.n + y) continue; const s = z.casa ? case1 : altro; for (let i = 0; i < 9; i++) if (!s.has(i) && dentro(punti[i], z.anelli)) s.add(i); }
  if (case1.size >= 3) return true; if (case1.size + altro.size >= 3) return null; return t.r.tileID.canonical.z >= 14 && coperto(t, p[1]) >= .08; // sulla mappa vera: centri dal 25 al 75%, paesi radi dall'8%, campagna fra 0 e 1%
}
export const misura = (mappa, p) => { const t = riquadro(mappa, p); return t && { z: t.r.tileID.canonical.z, parte: coperto(t, p[1]) }; };
/** Ricorda da che parte del confine si è. Per cambiare idea servono 600 metri di seguito fra le case, o 500 fuori: i paesini che si passano in un minuto restano con la mappa semplice, e fermi al semaforo o davanti a un parco non cambia niente. */
export class Confine {
  constructor() { this.riparti(); }
  riparti() { this.fuori = null; this.metri = 0; this.conta = false; this.p = null; }
  /** [qui]: vero fra le case, falso fuori, null se non si sa. Dice se è cambiato qualcosa. */
  guarda(qui, p) {
    const passo = this.p ? dist(this.p, p) : 0; this.p = p; if (qui === null) { if (this.conta) this.metri += passo; if (this.fuori === null) this.p = null; return false; } // alla partenza, se la mappa non è ancora arrivata, si riguarda anche da fermi
    if (this.fuori === null) { this.fuori = !qui; return true; }
    if (qui !== this.fuori) { this.metri = 0; this.conta = false; return false; }
    if (this.conta) this.metri += passo; this.conta = true; if (this.metri < (qui ? 600 : 500)) return false; this.fuori = !qui; this.metri = 0; this.conta = false; return true;
  }
}
