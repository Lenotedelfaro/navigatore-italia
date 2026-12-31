// In città o fuori, letto dalla mappa che è già sullo schermo: niente rete in più e nessuna posizione inviata.
import { dist } from './nucleo.js';
const CASE = ['residential', 'suburb', 'quarter', 'neighbourhood', 'commercial', 'retail', 'garages', 'school', 'kindergarten', 'university', 'college', 'hospital', 'library', 'stadium'], FABBRICHE = ['industrial', 'railway', 'bus_station', 'cemetery', 'military', 'pitch', 'playground', 'track', 'zoo', 'theme_park'];
export const FILTRO = ['match', ['get', 'class'], [...CASE, ...FABBRICHE], true, false];
const dentro = (p, anelli) => { let si = false; for (const a of anelli) for (let i = 0, j = a.length - 1; i < a.length; j = i++) if (a[i][1] > p[1] !== a[j][1] > p[1] && p[0] < (a[j][0] - a[i][0]) * (p[1] - a[i][1]) / (a[j][1] - a[i][1]) + a[i][0]) si = !si; return si; };
/** Vero fra le case, falso in campagna, null dove non si può dire (zone industriali, ferrovie, campi sportivi). La strada spesso resta fuori dai contorni delle case: si guarda anche a cinquanta metri attorno. */
export function abitato(p, forme) {
  const y = 50 / 111320, x = y / Math.cos(p[1] * Math.PI / 180), punti = [p]; for (let i = 0; i < 8; i++) punti.push([p[0] + x * Math.cos(i * Math.PI / 4), p[1] + y * Math.sin(i * Math.PI / 4)]);
  const case1 = new Set(), altro = new Set();
  for (const f of forme) { const g = f.geometry, l = g.type === 'Polygon' ? [g.coordinates] : g.type === 'MultiPolygon' ? g.coordinates : [], s = CASE.includes(f.properties.class) ? case1 : altro; for (const a of l) for (let i = 0; i < 9; i++) if (!s.has(i) && dentro(punti[i], a)) s.add(i); }
  return case1.size >= 3 ? true : case1.size + altro.size >= 3 ? null : false;
}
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
