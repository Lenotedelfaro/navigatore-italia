// Prezzi dei carburanti, farmacie aperte, autovelox e aree di servizio: gli stessi dati dell'app.
import { dist, ang, dir, proj, puntoA, Vietate, conCalma } from './nucleo.js';
export const CARBURANTI = ['Benzina', 'Diesel', 'GPL', 'Metano'], euro = (x) => (Math.abs(x) / 1000).toLocaleString('it-IT', { minimumFractionDigits: 3, maximumFractionDigits: 3 });
export const dati = { benzinai: [], farmacie: [], velox: [], aree: [] };
const RISERVE = ['https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/dati/', 'https://cdn.jsdelivr.net/gh/Lenotedelfaro/navigatore-italia@dati/'], pausa = (s) => new Promise((r) => setTimeout(r, s * 1000));
const conserva = (n, r) => caches.open('partiora-dati').then((c) => c.put('/dati/' + n, r)).catch(() => {}), copia = async (n) => { try { return await (await caches.open('partiora-dati')).match('/dati/' + n); } catch { return null; } };
async function prendi(n) {
  const casa = window.SITO ?? 'api.php', fonti = [...(/^https?:/.test(location.protocol) || window.SITO ? [`${casa}?dati=${n}.json`] : []), ...RISERVE.map((r) => r + n + '.json')];
  // se nessuna copia risponde si riprova più tardi, senza disturbare
  for (const attesa of [0, 15, 60, 300]) { if (attesa) await pausa(attesa); for (const u of fonti) try { const chiedi = async () => { const x = await fetch(u); if (!x.ok) return null; const y = x.clone(), j = await x.json(); return j.quando ? { y, j } : null; }, x = await (RISERVE.some((r) => u.startsWith(r)) ? chiedi() : conCalma(chiedi)); if (x) { conserva(n + '.json', x.y); return x.j; } } catch { /* si prova l'altra copia */ }
    const c = await copia(n + '.json'); if (c) return c.json(); } // senza rete valgono i dati dell'ultima volta
  throw new Error(n + ' non disponibile');
}
let chiuse = null, aperto = false; const MEZZA_GIORNATA = 12 * 36e5;
async function scaricaChiuse() {
  const casa = window.SITO ?? 'api.php', fonti = [...(/^https?:/.test(location.protocol) || window.SITO ? [`${casa}?dati=vietate.bin`] : []), ...RISERVE.map((r) => r + 'vietate.bin')];
  for (const u of fonti) try { const x = await fetch(u, { signal: AbortSignal.timeout(20000) }); if (x.ok) { const b = await x.arrayBuffer(), v = new Vietate(b); conserva('vietate.bin', new Response(b, { headers: { 'x-preso': String(Date.now()) } })); return v; } } catch { /* si prova l'altra copia */ }
  return null;
}
/**
 * Elenco delle strade dove auto e moto non passano. Cambia poco e pesa: se il telefono ne ha una copia
 * il percorso usa quella, e l'elenco nuovo si scarica dopo, con calma.
 */
export const vietate = () => chiuse ??= (async () => {
  let c = null, eta = Infinity; try { const r = await copia('vietate.bin'); if (r) { eta = Date.now() - +(r.headers.get('x-preso') ?? Date.parse(r.headers.get('date') ?? 0)); c = new Vietate(await r.arrayBuffer()); } } catch { /* copia rovinata */ }
  if (c) { if (eta > MEZZA_GIORNATA) setTimeout(() => scaricaChiuse().then((v) => { if (v) chiuse = Promise.resolve(v); }), eta > 14 * 864e5 ? 0 : 20000); aperto = true; return c; }
  const v = await scaricaChiuse(); aperto = !!v; if (!v) chiuse = null; return v;
})();
/** Vero se l'elenco c'è già. */
export const pronta = () => aperto;
/** Dopo l'avvio l'elenco si apre da solo, così il primo percorso non lo aspetta; se va scaricato si lascia finire prima la mappa. */
export const prepara = async () => { segnalate(); setTimeout(vietate, await copia('vietate.bin') ? 0 : 10000); };
/** Tratti dove gli iscritti hanno detto che non si passa. */
let dette = [], quando = 0, chiedo = null;
const nuove = () => chiedo ??= (async () => {
  try { const x = await fetch(window.SITO ?? 'api.php', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{"azione":"chiuse"}', signal: AbortSignal.timeout(6000) }), y = x.clone(), j = await x.json(); if (j.chiuse) { dette = j.chiuse; quando = Date.now(); conserva('chiuse.json', y); } } catch { /* si usa la copia */ }
  chiedo = null; quando ||= Date.now() - 5.8 * 36e5;
})();
/** Si chiedono poco dopo l'avvio; un percorso cercato prima usa quelle dell'ultima volta e non aspetta. */
export async function segnalate() {
  if (Date.now() - quando > 6 * 36e5) { const rete = nuove(), c = quando ? null : await copia('chiuse.json').then((r) => r?.json()).catch(() => null); if (c?.chiuse && !quando) dette = c.chiuse; else await rete; }
  return dette;
}
/** Scarica tutto e avvisa ogni volta che arriva qualcosa. */
export function carica(arrivato) {
  const giorno = (g) => new Date(Date.UTC(2026, 0, 1 + g)).toLocaleDateString('it-IT', { day: 'numeric', month: 'numeric', timeZone: 'UTC' });
  prendi('prezzi').then((j) => { dati.benzinai = j.benzinai.map((b) => ({ p: [b[1], b[0]], nome: j.marche[b[2]], prezzi: b.slice(3, 7), giorno: giorno(b[7]), autostrada: !!b[8] })); arrivato('prezzi'); }).catch(console.warn);
  prendi('strada').then((j) => { dati.velox = j.velox.map((v) => ({ p: [v[1], v[0]], limite: v[2] })); dati.aree = j.aree.map((a) => ({ p: [a[1], a[0]], nome: a[2] })); arrivato('strada'); }).catch(console.warn);
  Promise.all([prendi('farmacie'), prendi('turni').catch(() => ({ turni: [] }))]).then(([j, t]) => {
    const ora = Date.now() / 1000, turno = t.turni.filter((x) => x[5] <= ora && ora < x[6]).map((x) => ({ p: [x[1], x[0]], nome: x[2], telefono: x[3], via: x[4], orari: '', turno: true }));
    dati.farmacie = [...j.farmacie.map((f) => ({ p: [f[1], f[0]], nome: f[2], orari: f[3], telefono: f[4], via: f[5] })).filter((f) => !turno.some((x) => dist(x.p, f.p) < 80)), ...turno]; arrivato('farmacie');
  }).catch(console.warn);
}
export function vicini(l, p, raggio, max) { const a = raggio / 111000, o = a / Math.cos(p[1] * Math.PI / 180); return l.filter((x) => Math.abs(x.p[1] - p[1]) < a && Math.abs(x.p[0] - p[0]) < o).map((x) => [dist(x.p, p), x]).sort((x, y) => x[0] - y[0]).slice(0, max).map((x) => x[1]); }
export const scritta = (b, k) => b.prezzi[k] ? `${CARBURANTI[k]} ${euro(b.prezzi[k])}${b.prezzi[k] < 0 ? ' servito' : ''}` : '';

// --- orari di apertura, stesse regole dell'app: se qualcosa non è chiaro si dice "non si sa" ---
const G = '(?:Mo|Tu|We|Th|Fr|Sa|Su|PH|SH)', GG = `${G}(?:-${G})?(?:\\s*,\\s*${G}(?:-${G})?)*`, O = '\\d{1,2}:\\d\\d\\s*-\\s*\\d{1,2}:\\d\\d', REGOLA = new RegExp(`^(?:(${GG})\\s*:?\\s*)?((?:${O})(?:\\s*,\\s*${O})*|off|closed|24/7|00:00-24:00)$`), SETT = ['Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa', 'Su'];
export function festa(d) {
  const a = d.getFullYear(), k = (d.getMonth() + 1) * 100 + d.getDate(); if ([101, 106, 425, 501, 602, 815, 1004, 1101, 1208, 1225, 1226].includes(k)) return true;
  const x = a % 19, b = Math.floor(a / 100), c = a % 100, h = Math.floor((b + 8) / 25), i = Math.floor((b - h + 1) / 3), j = (19 * x + b - Math.floor(b / 4) - i + 15) % 30, n = (32 + 2 * (b % 4) + 2 * Math.floor(c / 4) - j - c % 4) % 7, o = Math.floor((x + 11 * j + 22 * n) / 451), p = j + n - 7 * o + 114, pasqua = new Date(a, Math.floor(p / 31) - 1, p % 31 + 1);
  return [0, 1].some((q) => { const y = new Date(pasqua); y.setDate(y.getDate() + q); return y.toDateString() === d.toDateString(); });
}
export const sempre = (s) => /^(24\/7|(Mo-Su )?00:00-24:00)(\s*;?\s*PH( 24\/7| 00:00-24:00| open)?)?$/.test((s ?? '').trim());
const minuti = (t) => { const [h, m] = t.trim().split(':').map(Number); return h * 60 + m; };
function giornata(s, d) {
  const t = s.trim().replace(/[–—]/g, '-').replace(new RegExp(`(\\d)\\s*,\\s*(${G})`, 'g'), '$1 ; $2'), w = (d.getDay() + 6) % 7, f = festa(d); let dette = false, trovato = false, out = [];
  for (let r of t.split(';')) {
    r = r.trim(); if (!r) continue; const m = REGOLA.exec(r); if (!m) return null; let vale = !m[1] && (!f || !dette);
    if (m[1]) { let ph = false; for (const p of m[1].split(/\s*,\s*/)) { if (p === 'PH') { ph = true; continue; } if (p === 'SH') return null; const ab = p.split('-').map((x) => SETT.indexOf(x)), a = ab[0], b = ab.at(-1); if (a < 0 || b < 0) return null; if (a <= b ? w >= a && w <= b : w >= a || w <= b) vale = true; } if (ph) dette = true; if (f) vale = ph; }
    if (!vale) continue; const i = s.indexOf(r); if (trovato && !(i > 0 && s.slice(0, i).trim().endsWith(','))) out = []; trovato = true;
    if (m[2] === 'off' || m[2] === 'closed') { out = []; continue; } if (m[2] === '24/7') { out = [[0, 1440]]; continue; }
    for (const x of m[2].split(/\s*,\s*/)) { let [a, b] = x.split('-').map(minuti); if (a > 1440 || b > 2880) return null; if (b <= a) b += 1440; out.push([a, b]); }
  }
  return f && !dette ? null : out;
}
/** 1 aperto, 0 chiuso, -1 non si sa. */
export function stato(s, d = new Date()) {
  if (!s?.trim()) return -1; if (sempre(s)) return 1; const m = d.getHours() * 60 + d.getMinutes(), o = giornata(s, d); if (!o) return -1; if (o.some(([a, b]) => m >= a && m < b)) return 1;
  if (m < 720) { const i = new Date(d); i.setDate(i.getDate() - 1); const y = giornata(s, i); if (!y) return -1; if (y.some(([, b]) => m + 1440 < b)) return 1; } return 0;
}
export const fuoriOrario = (d = new Date()) => d.getHours() >= 20 || d.getHours() < 8 || d.getDay() === 0 || festa(d);
export const aperta = (f, d) => f.turno ? 1 : stato(f.orari, d);
export function detto(f, d = new Date()) {
  if (f.turno) return 'Di turno oggi'; if (sempre(f.orari)) return 'Aperta 24 ore'; const s = stato(f.orari, d); if (s < 0) return 'Orari non indicati'; if (!s) return 'Chiusa adesso';
  const m = d.getHours() * 60 + d.getMinutes(), t = (giornata(f.orari, d) ?? []).find(([a, b]) => m >= a && m < b); return t ? `Aperta fino alle ${Math.floor(t[1] / 60) % 24}:${String(t[1] % 60).padStart(2, '0')}` : 'Aperta adesso';
}

// --- lungo il percorso ---
/** Punti entro "largo" metri dal percorso, in ordine di marcia; con "destra" si scartano quelli dall'altra parte della carreggiata. */
export function lungo(r, l, largo, destra) {
  const q = .015, g = new Map(), ch = (la, lo) => Math.floor(la / q) * 1000003 + Math.floor(lo / q), m = new Map(); l.forEach((x, i) => { const k = ch(x.p[1], x.p[0]); (g.get(k) ?? g.set(k, []).get(k)).push(i); });
  for (let i = 1; i < r.pts.length; i++) {
    const a = r.pts[i - 1], b = r.pts[i], lg = r.cum[i] - r.cum[i - 1], n = Math.max(1, Math.ceil(lg / 900)), visti = new Set();
    for (let s = 0; s <= n; s++) for (let x = -1; x <= 1; x++) for (let y = -1; y <= 1; y++) for (const k of g.get(ch(a[1] + (b[1] - a[1]) * s / n + x * q, a[0] + (b[0] - a[0]) * s / n + y * q)) ?? []) visti.add(k);
    for (const k of visti) { const p = l[k].p, [t, d] = proj(p, a, b); if (d >= largo || d >= (m.get(k)?.d ?? 1e9)) continue; const c = Math.cos(p[1] * Math.PI / 180), lato = ((b[1] - a[1]) * (p[0] - a[0]) * c - (b[0] - a[0]) * c * (p[1] - a[1]) >= 0 ? 1 : -1) * d; m.set(k, { d, lato, at: r.cum[i - 1] + t * lg, x: l[k] }); }
  }
  return [...m.values()].filter((x) => !destra || x.lato > -25).sort((a, b) => a.at - b.at);
}
export const stessoVerso = (r, at, d) => Math.abs(ang(puntoA(r, at).dir, d)) < 70;

// --- suono degli autovelox: due note morbide. Il browser lo permette solo dopo un tocco ---
let audio = null;
export const sveglia = () => { try { audio ??= new (window.AudioContext ?? window.webkitAudioContext)(); audio.resume(); } catch { /* senza audio resta la voce */ } };
addEventListener('pointerdown', sveglia, { once: true });
// su iPhone l'audio parte solo da un tocco finito, e dopo una telefonata va riacceso
for (const e of ['touchend', 'click', 'keydown']) addEventListener(e, () => { if (!audio) return; if (audio.state !== 'running') sveglia(); else if (performance.now() - sentito > 3000) scorre(); }, { capture: true, passive: true });
let sentito = 0;
/** Su iPhone l'audio può dirsi acceso e restare fermo, dopo un'altra app o una telefonata. Vero se scorre davvero; se è fermo prova a riaccenderlo. */
export async function scorre() {
  const c = audio; if (!c) return false; const va = async (ms) => { if (c.state !== 'running') return false; const t = c.currentTime; await new Promise((f) => setTimeout(f, ms)); return c.currentTime > t; }, entro = (p) => Promise.race([p, new Promise((f) => setTimeout(f, 500))]).catch(() => {});
  if (await va(160)) { sentito = performance.now(); return true; } await entro(c.suspend()); await entro(c.resume()); if (await va(200)) { sentito = performance.now(); return true; }
  if (audio === c && c.state === 'running') { audio = null; c.close().catch(() => {}); } return false; // il prossimo tocco ne apre uno nuovo
}
document.addEventListener('visibilitychange', () => { if (!document.hidden && audio) scorre(); });
/** Il canale audio della pagina, lo stesso per suoni e voci registrate. */
export const contesto = () => { if (!audio) sveglia(); return audio; };
export function suona() {
  if (!audio) return; const t0 = audio.currentTime + .02;
  for (const [hz, da, forza] of [[659.25, 0, .5], [987.77, .17, .55]]) for (const [k, v, dura] of [[1, 1, .9], [4, .28, .3], [2, .12, .5]]) {
    const o = audio.createOscillator(), g = audio.createGain(), t = t0 + da; o.frequency.value = hz * k; g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(forza * v, t + .008); g.gain.exponentialRampToValueAtTime(.0006, t + dura); o.connect(g).connect(audio.destination); o.start(t); o.stop(t + dura + .05);
  }
}
