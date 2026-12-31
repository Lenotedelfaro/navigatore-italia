// In città o fuori, letto dalla mappa che è già sullo schermo: niente rete in più e nessuna posizione inviata.
import { dist } from './nucleo.js';
const CASE = ['residential', 'suburb', 'quarter', 'neighbourhood', 'commercial', 'retail', 'garages', 'school', 'kindergarten', 'university', 'college', 'hospital', 'library', 'stadium'], FABBRICHE = ['industrial', 'railway', 'bus_station', 'cemetery', 'military', 'pitch', 'playground', 'track', 'zoo', 'theme_park'];
const dentro = (p, anelli) => { let si = false; for (const a of anelli) for (let i = 0, j = a.length - 1; i < a.length; j = i++) if (a[i][1] > p[1] !== a[j][1] > p[1] && p[0] < (a[j][0] - a[i][0]) * (p[1] - a[i][1]) / (a[j][1] - a[i][1]) + a[i][0]) si = !si; return si; };
/** Il riquadro già arrivato in cui cade il punto, il più dettagliato; niente se la mappa lì non c'è ancora. */
const riquadro = (mappa, p) => { const s = Math.sin(p[1] * Math.PI / 180), X = (p[0] + 180) / 360, Y = .5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI); let t = null; for (const r of mappa.style?.tileManagers?.mappa?._inViewTiles?.getAllTiles() ?? []) { const c = r.tileID.canonical, n = 2 ** c.z; if (Math.floor(X * n) === c.x && Math.floor(Y * n) === c.y && r.hasData() && !(t && t.r.tileID.canonical.z >= c.z)) t = { r, x: X * n - c.x, y: Y * n - c.y, n }; } return t; };
const forme = (t, strato) => { const l = []; t.r.querySourceFeatures(l, { sourceLayer: strato }); return l; };
/** Quanta parte del terreno attorno, in un quadrato di duecento metri, è coperta da edifici. */
export function coperto(t, lat) {
  let area = 0, quanti = 0; for (const f of forme(t, 'building')) { const v = f._vectorTileFeature, e = v.extent, m = 40075016.7 * Math.cos(lat * Math.PI / 180) / t.n / e, x = t.x * e, y = t.y * e, k = 100 / m, [a, b, c, d] = v.bbox(); if (Math.abs((a + c) / 2 - x) > k || Math.abs((b + d) / 2 - y) > k) continue; quanti++; for (const g of v.loadGeometry()) { let s = 0; for (let i = 0, j = g.length - 1; i < g.length; j = i++) s += (g[j].x - g[i].x) * (g[j].y + g[i].y); area += s / 2 * m * m; } }
  return { parte: Math.abs(area) / 40000, quanti };
}
/** Vero fra le case, falso in campagna, null dove non si può dire: zone industriali, ferrovie, campi sportivi, o mappa non ancora arrivata. La strada spesso resta fuori dai contorni delle case: si guarda anche a cinquanta metri attorno. Molti centri storici sulla mappa non hanno un contorno: lì si contano gli edifici. */
export function fraLeCase(mappa, p) {
  const t = riquadro(mappa, p); if (!t) return null; const y = 50 / 111320, x = y / Math.cos(p[1] * Math.PI / 180), punti = [p]; for (let i = 0; i < 8; i++) punti.push([p[0] + x * Math.cos(i * Math.PI / 4), p[1] + y * Math.sin(i * Math.PI / 4)]);
  const case1 = new Set(), altro = new Set();
  for (const f of forme(t, 'landuse')) { const s = CASE.includes(f.properties.class) ? case1 : FABBRICHE.includes(f.properties.class) ? altro : null; if (!s) continue; const g = f.geometry, l = g.type === 'Polygon' ? [g.coordinates] : g.type === 'MultiPolygon' ? g.coordinates : []; for (const a of l) for (let i = 0; i < 9; i++) if (!s.has(i) && dentro(punti[i], a)) s.add(i); }
  if (case1.size >= 3) return true; if (case1.size + altro.size >= 3) return null; return t.r.tileID.canonical.z >= 14 && coperto(t, p[1]).parte >= .12;
}
export const misura = (mappa, p) => { const t = riquadro(mappa, p); return t && { z: t.r.tileID.canonical.z, ...coperto(t, p[1]) }; };
/** Ricorda da che parte del confine si è. Per cambiare idea servono 300 metri di seguito fra le case, o 500 fuori: fermi al semaforo o davanti a un parco non cambia niente. */
export class Confine {
  constructor() { this.riparti(); }
  riparti() { this.fuori = null; this.metri = 0; this.conta = false; this.p = null; }
  /** [qui]: vero fra le case, falso fuori, null se non si sa. Dice se è cambiato qualcosa. */
  guarda(qui, p) {
    const passo = this.p ? dist(this.p, p) : 0; this.p = p; if (qui === null) { if (this.conta) this.metri += passo; return false; }
    if (this.fuori === null) { this.fuori = !qui; return true; }
    if (qui !== this.fuori) { this.metri = 0; this.conta = false; return false; }
    if (this.conta) this.metri += passo; this.conta = true; if (this.metri < (qui ? 300 : 500)) return false; this.fuori = !qui; this.metri = 0; this.conta = false; return true;
  }
}
