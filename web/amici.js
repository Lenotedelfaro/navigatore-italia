// Utenze e amicizie, gestite dal sito. Mappa e percorsi restano su questo dispositivo.
import { dist } from './nucleo.js';
const URL_SITO = window.SITO ?? 'api.php';
let chiave = '';
try { // fino alla 1.8 l'accesso stava in nav.chiaveSito, dove finiva anche la chiave del traffico: se quello vero c'è ancora si salva
  const v = localStorage['nav.chiaveSito']; if (/^[0-9a-f]{64}$/.test(v ?? '') && !localStorage['nav.accesso']) localStorage['nav.accesso'] = v; delete localStorage['nav.chiaveSito']; chiave = localStorage['nav.accesso'] ?? '';
} catch { /* memoria non disponibile */ }
const tieni = (k) => { chiave = k; try { if (k) localStorage['nav.accesso'] = k; else delete localStorage['nav.accesso']; } catch { /* solo per questa visita */ } };
export const chiaveOra = () => chiave;
export const stato = { io: null, amici: [], arrivate: [], inviate: 0, classifica: [], bloccati: [], admin: false };
export const iscritto = () => !!chiave;
export async function sito(azione, dati = {}) {
  let r; try { r = await fetch(URL_SITO, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ azione, chiave, ...dati }) }); } catch { throw new Error('Il sito non è raggiungibile.'); }
  const j = await r.json().catch(() => null); if (r.status === 401 && azione !== 'entra') tieni('');
  if (!r.ok || !j) throw new Error(j?.errore ?? 'Il servizio amicizie non è ancora attivo sul sito.'); return j;
}
/** [scelte]: che cosa ha accettato la persona, oppure niente se vuole solo entrare. */
export async function entra(gettone, scelte) { const r = await sito('entra', { gettone, ...(scelte ?? {}) }); tieni(r.chiave); stato.io = r.io; }
export async function esci() { try { await sito('esci'); } catch { /* si esce comunque */ } tieni(''); stato.io = null; stato.amici = []; }
export async function aggiorna() { if (chiave) Object.assign(stato, await sito('elenco', { presente: 1 })); return stato; }
/** Percorso alleggerito: bastano poche centinaia di punti per mostrarlo a un amico. */
export function comprimi(pts, max = 300) {
  let p = pts; if (p.length > max) { let len = 0; for (let i = 1; i < p.length; i++) len += dist(p[i - 1], p[i]); const passo = len / (max - 2); let a = passo; p = [pts[0]]; for (let i = 1; i < pts.length - 1; i++) { a += dist(pts[i - 1], pts[i]); if (a >= passo) { p.push(pts[i]); a = 0; } } p.push(pts.at(-1)); }
  let o = '', la = 0, lo = 0; const w = (v) => { v = v < 0 ? ~(v << 1) : v << 1; while (v >= 32) { o += String.fromCharCode((32 | (v & 31)) + 63); v >>= 5; } o += String.fromCharCode(v + 63); };
  for (const [x, y] of p) { const a = Math.round(y * 1e6), b = Math.round(x * 1e6); w(a - la); w(b - lo); la = a; lo = b; } return o;
}
