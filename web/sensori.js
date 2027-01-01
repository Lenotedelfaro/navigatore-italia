// Giroscopio, accelerometro e bussola del telefono, uniti al GPS. Su iPhone il permesso si può chiedere solo dopo un tocco.
import { Fusione } from './nucleo.js';
export const fusione = new Fusione();
const APPLE = /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1), DECLINO = 3.7, R = Math.PI / 180, adesso = () => performance.now() / 1000;
let acceso = false, dato = 0, provato = false, segno = APPLE ? -1 : 1, tInclina = -9; const su = [0, 0, 1], alto = [0, 0, 1];
/** Vero se il telefono sta mandando le rotazioni. */
export const attivi = () => acceso && adesso() - dato < 2;
export const presenti = () => 'DeviceMotionEvent' in window && (APPLE || navigator.maxTouchPoints > 0);
export const serveTocco = () => typeof window.DeviceMotionEvent?.requestPermission === 'function';
function moto(e) {
  const t = adesso(), g = e.accelerationIncludingGravity, r = e.rotationRate, a = e.acceleration; if (!g || g.x == null || !r || r.alpha == null) return; dato = t;
  // iPhone dà la gravità con il segno opposto: lo si riconosce confrontandola con l'inclinazione del telefono
  const m = Math.hypot(g.x, g.y, g.z), acc = (g.x * alto[0] + g.y * alto[1] + g.z * alto[2]) / (m || 1); if (t - tInclina < 1 && Math.abs(acc) > .7) segno = Math.sign(acc);
  if (m > 7 && m < 13) [g.x, g.y, g.z].forEach((v, i) => { su[i] += (segno * v / m - su[i]) * .1; }); // la verticale, lisciata: frenate e buche non la spostano
  const n = Math.hypot(...su) || 1, y = (r.alpha * su[0] + r.beta * su[1] + r.gamma * su[2]) / n, tot = r.alpha ** 2 + r.beta ** 2 + r.gamma ** 2;
  fusione.giro(-y, Math.sqrt(Math.max(0, tot - y * y)), t); fusione.scossa(a && a.x != null ? Math.hypot(a.x, a.y, a.z) : Math.abs(m - 9.81), t);
}
let ultima = 0;
function verso(e) {
  const t = adesso(); if (e.beta != null && e.gamma != null) { const b = e.beta * R, g = e.gamma * R; alto[0] = -Math.cos(b) * Math.sin(g); alto[1] = Math.sin(b); alto[2] = Math.cos(b) * Math.cos(g); tInclina = t; }
  if (t - ultima < .09) return; let d = null, err = 20; const schermo = screen.orientation?.angle ?? window.orientation ?? 0;
  if (e.webkitCompassHeading != null) { if (e.webkitCompassAccuracy < 0) return; err = e.webkitCompassAccuracy || 20; d = e.webkitCompassHeading + (Math.abs(e.beta) < 50 ? schermo : 0); }
  else if (e.absolute && e.alpha != null) { if (Math.abs(e.beta) < 45 && Math.abs(e.gamma) < 45) d = 360 - e.alpha + schermo; else { // telefono in piedi: conta dove guarda la fotocamera
    const [a, b, g] = [e.alpha * R, e.beta * R, e.gamma * R], x = -Math.cos(a) * Math.sin(g) - Math.sin(a) * Math.sin(b) * Math.cos(g), y = -Math.sin(a) * Math.sin(g) + Math.cos(a) * Math.sin(b) * Math.cos(g); d = Math.atan2(x, y) / R; } }
  if (d == null) return; ultima = t; fusione.bussola(((d + DECLINO) % 360 + 360) % 360, err, t);
}
/** Da chiamare dentro un tocco: su iPhone compare la richiesta la prima volta. */
export async function accendi() {
  if (acceso) return true; if (!presenti()) return false;
  if (serveTocco()) { if (provato) return false; try { provato = true; const l = [DeviceMotionEvent.requestPermission()]; if (window.DeviceOrientationEvent?.requestPermission) l.push(DeviceOrientationEvent.requestPermission()); if ((await Promise.all(l)).some((x) => x !== 'granted')) return false; } catch { provato = false; return false; } }
  if (acceso) return true; acceso = true; addEventListener('devicemotion', moto); addEventListener('ondeviceorientationabsolute' in window ? 'deviceorientationabsolute' : 'deviceorientation', verso); return true;
}
export function spegni() { if (!acceso) return; acceso = false; removeEventListener('devicemotion', moto); removeEventListener('deviceorientationabsolute', verso); removeEventListener('deviceorientation', verso); provato = false; }
