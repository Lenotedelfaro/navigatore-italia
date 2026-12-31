// Il motore dell'app fuori dal browser: calcola un percorso sui quadrati .strade di una cartella.
import fs from 'node:fs'; import path from 'node:path';
const R = path.resolve(import.meta.dirname, '../..'), D = path.resolve(process.env.STRADE ?? '.');
class H { constructor(f) { this.fd = fs.openSync(f, 'r'); this.l = fs.fstatSync(this.fd).size; } getSize() { return this.l; } read(b, { at }) { return fs.readSync(this.fd, b, 0, b.byteLength, at); } }
let src = fs.readFileSync(R + '/web/lavoratore.js', 'utf8'); src = src.slice(src.indexOf('let M = null;'), src.indexOf('// --- ricerca di luoghi')).replace(/async function prepara[\s\S]*?\n\}\n/, '');
globalThis.self = globalThis; const w = new Function(src.replace('let M = null;', 'let M = null; globalThis.setM = (x) => { M = x; };') + '\nreturn { calcola, quadri };')();
const M = await import(R + '/web/motore/motore.js'); setM(M);
for (const n of ['auto', 'moto', 'piedi']) M.profilo(n + '.brf', fs.readFileSync(`${R}/app/src/main/assets/brouter/${n}.brf`, 'utf8')); M.profilo('lookups.dat', fs.readFileSync(`${R}/app/src/main/assets/brouter/lookups.dat`, 'utf8'));
const q = fs.readdirSync(D).filter((f) => f.endsWith('.strade')).map((f) => f.slice(0, -7)); for (const n of q) w.quadri.set(n, new H(`${D}/${n}.strade`));
const file = new Set(q.map((k) => { const [, x, y] = /^E(\d+)_N(\d+)/.exec(k).map(Number); return `E${Math.floor(x / 5) * 5}_N${Math.floor(y / 5) * 5}.rd5`; })); const e = M.dati([...file].join(), ''); if (e) throw new Error(e);
globalThis.window = globalThis; globalThis.location ??= { href: 'https://x/' }; const { daMotore } = await import(R + '/web/nucleo.js');
export const calcola = (da, a, o = {}) => w.calcola({ da, a, direzione: -1, modo: 'auto', scelte: '', sterrate: 0, alternative: 0, ...o }, () => {}).map((j) => { const r = daMotore(j); r.casello = j.flag.map((f) => !!(f & 2)); r.auto = j.flag.map((f) => !!(f & 4)); return r; });
