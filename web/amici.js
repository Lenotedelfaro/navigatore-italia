// Utenze e amicizie, gestite dal sito. Mappa e percorsi restano su questo dispositivo.
import { dist, decode, proj } from './nucleo.js';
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
/** L'accesso di prova, per chi controlla l'app: il sito risponde con persone inventate, da un archivio a parte. */
export const diProva = () => chiave.startsWith('prova');
export async function entraProva(utente, password) { const r = await sito('entra_prova', { utente, password }); tieni(r.chiave); stato.io = r.io; }
export async function esci() { try { await sito('esci'); } catch { /* si esce comunque */ } tieni(''); stato.io = null; stato.amici = []; }
const avuti = (l) => { const t = performance.now(); for (const a of l) if (a.viaggio) a.viaggio.avuto = t; };
export async function aggiorna() { if (chiave) { const x = await sito('elenco', { presente: 1 }); avuti(x.amici); Object.assign(stato, x); } return stato; }
export const inViaggio = () => stato.amici.some((a) => a.viaggio);
/** Solo le posizioni degli amici in viaggio. Vero se qualcuno è partito, arrivato o ha cambiato strada: allora serve l'elenco intero. */
export async function segui() {
  const { viaggi } = await sito('segui'), per = new Map(viaggi.map((v) => [v.id, v])); let cambia = false;
  for (const a of stato.amici) { const v = per.get(a.id); per.delete(a.id); if (!v && !a.viaggio) continue; if (!v || !a.viaggio || v.giro !== a.viaggio.giro) { cambia = true; continue; } Object.assign(a.viaggio, v, { avuto: performance.now() }); }
  return cambia || per.size > 0;
}
/** Dov'è adesso un amico: dall'ultima posizione si avanza lungo il suo percorso con la velocità che aveva. */
export function adesso(v) {
  if (v.linea?.di !== v.percorso) { const p = decode(v.percorso), cum = [0]; for (let i = 1; i < p.length; i++) cum[i] = cum[i - 1] + dist(p[i - 1], p[i]); v.linea = { di: v.percorso, p, cum }; v.su = null; }
  const { p, cum } = v.linea, q = [v.posto.lon, v.posto.lat]; if (p.length < 2) return q;
  if (v.su?.di !== v.posto) { let m = null; for (let i = 1; i < p.length; i++) { const [t, d] = proj(q, p[i - 1], p[i]); if (!m || d < m.d) m = { d, at: cum[i - 1] + (cum[i] - cum[i - 1]) * t }; } v.su = { di: v.posto, ...m }; }
  if (v.su.d > 60) return q; const sec = Math.min(25, (v.fa ?? 0) + (performance.now() - (v.avuto ?? performance.now())) / 1000), at = Math.min(cum.at(-1), v.su.at + (v.posto.vel ?? 0) * sec);
  // il puntino non torna indietro per un piccolo errore di stima, e recupera con dolcezza
  const da = v.visto?.di === v.percorso ? v.visto.at : at; let ora = Math.abs(at - da) > 250 ? at : at < da ? da : da + (at - da) * .6; v.visto = { di: v.percorso, at: ora };
  let i = 1; while (i < p.length - 1 && cum[i] < ora) i++; const l = cum[i] - cum[i - 1], t = l ? Math.min(1, (ora - cum[i - 1]) / l) : 0; return [p[i - 1][0] + (p[i][0] - p[i - 1][0]) * t, p[i - 1][1] + (p[i][1] - p[i - 1][1]) * t];
}
/** Percorso alleggerito: bastano poche centinaia di punti per mostrarlo a un amico. */
export function comprimi(pts, max = 300) {
  let p = pts; if (p.length > max) { let len = 0; for (let i = 1; i < p.length; i++) len += dist(p[i - 1], p[i]); const passo = len / (max - 2); let a = passo; p = [pts[0]]; for (let i = 1; i < pts.length - 1; i++) { a += dist(pts[i - 1], pts[i]); if (a >= passo) { p.push(pts[i]); a = 0; } } p.push(pts.at(-1)); }
  let o = '', la = 0, lo = 0; const w = (v) => { v = v < 0 ? ~(v << 1) : v << 1; while (v >= 32) { o += String.fromCharCode((32 | (v & 31)) + 63); v >>= 5; } o += String.fromCharCode(v + 63); };
  for (const [x, y] of p) { const a = Math.round(y * 1e6), b = Math.round(x * 1e6); w(a - la); w(b - lo); la = a; lo = b; } return o;
}
