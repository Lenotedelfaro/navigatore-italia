import { tomtom, valhalla } from './nucleo26.js';
import { pedaggio } from './pedaggi.js';
import * as V from './veicolo.js';
import { dir, ang } from './nucleo.js';
/** Curve strette ogni 100 km: svolte del tracciato oltre 45 gradi in 60 metri, lontano dagli incroci. */
const curve = (r) => { let n = 0, ult = -1e9; for (let i = 1; i < r.pts.length - 1; i++) { let j = i, s = 0; while (j < r.pts.length - 1 && r.cum[j] - r.cum[i] < 60) { s += ang(dir(r.pts[j - 1], r.pts[j]), dir(r.pts[j], r.pts[j + 1])); j++; } if (Math.abs(s) > 45 && r.cum[i] - ult > 80 && !r.man.some((m) => Math.abs(m.at - r.cum[i]) < 90)) { n++; ult = r.cum[i]; } } return n; };
globalThis.ITI = { tomtom, valhalla, pedaggio, V, curve };
