// Pacchetti vocali: voci da scaricare e la propria voce registrata. Una frase della guida diventa una fila di registrazioni brevi.
import FRASI from './frasi.js';
import { contesto, scorre } from './strada.js';
export { FRASI };
const SEDE = 'https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/voci/', MAZZO = 'partiora-voci';
const mazzo = () => caches.open(MAZZO), nome = (id, k) => `/voci/${id}/${k}`;
const leggi = () => { try { return JSON.parse(localStorage['nav.pacchetti'] ?? '[]'); } catch { return []; } }, scrivi = (l) => { try { localStorage['nav.pacchetti'] = JSON.stringify(l); } catch { /* memoria piena */ } };
/** I pacchetti su questo dispositivo: {id, nome, nota, frasi}. */
export const miei = leggi, trova = (id) => leggi().find((p) => p.id === id);
const metti = (p) => scrivi([...leggi().filter((x) => x.id !== p.id), p]);

// --- dal testo della guida alle registrazioni (stesse regole di Pacchetto.kt) ---
const DISTANZE = FRASI.map((f) => /^d(\d+)$/.exec(f.k)?.[1]).filter(Boolean).map(Number), ORD = ['prima', 'seconda', 'terza', 'quarta', 'quinta', 'sesta'];
const MANOVRE = [['svolta leggermente a sinistra', 'legg_sx'], ['svolta leggermente a destra', 'legg_dx'], ['svolta stretta a sinistra', 'str_sx'], ['svolta stretta a destra', 'str_dx'], ['svolta a sinistra', 'sx'], ['svolta a destra', 'dx'], ['mantieni la sinistra', 'tieni_sx'], ['mantieni la destra', 'tieni_dx'], ['fai inversione', 'inversione'], ['appena puoi', 'inversione'], ['entra nella rotatoria', 'rotatoria'], ['prendi l\'uscita a destra', 'uscita_dx'], ['prendi l\'uscita a sinistra', 'uscita_sx'], ['immettiti', 'immissione'], ['prendi il traghetto', 'traghetto'], ['sei arrivato', 'arrivo'], ['arriverai a destinazione', 'arriverai'], ['prosegui dritto', 'dritto'], ['parti', 'parti'], ['ricalcolo', 'ricalcolo']];
const manovra = (t) => { const r = /^alla rotatoria prendi la (\S+) uscita/.exec(t); if (r) { const i = ORD.indexOf(r[1]); return i < 0 ? 'rotatoria' : 'rot' + (i + 1); } return MANOVRE.find(([x]) => t.startsWith(x))?.[1] ?? null; };
const distanza = (t) => { const m = /^(un chilometro|([\d,]+) (metri|chilometri))/.exec(t); if (!m) return null; const v = m[2] ? parseFloat(m[2].replace(',', '.')) * (m[3] === 'metri' ? 1 : 1000) : 1000; return ['d' + DISTANZE.reduce((a, b) => Math.abs(Math.log(b / v)) < Math.abs(Math.log(a / v)) ? b : a), t.slice(m[0].length).replace(/^[,\s]+/, '')]; };
/** Le registrazioni che servono per una frase, oppure null se il pacchetto non può dirla. */
export function chiavi(testo) {
  const o = []; for (const f of testo.toLowerCase().replaceAll('’', '\'').split(/[.!]\s*/).filter(Boolean)) {
    let t = f.trim(); if (/^limite \d+/.test(t)) { if (!o.some((k) => k === 'velox')) o.push('limite'); continue; }
    const v = /^autovelox( mobile segnalato)? tra /.exec(t); if (v) { const d = distanza(t.slice(v[0].length)); if (!d) return null; o.push(v[1] ? 'mobile' : 'velox', 'tra', d[0]); continue; }
    const p = /^prosegui per (.*)/.exec(t); if (p) { const d = distanza(p[1]); if (!d) return null; o.push('per', d[0]); continue; }
    if (t.startsWith('tra ')) { const d = distanza(t.slice(4)); if (!d) return null; o.push('tra', d[0]); t = d[1]; if (!t) continue; }
    for (const [i, x] of t.split(', poi ').entries()) { const k = manovra(x); if (!k) return i ? o : null; if (i) o.push('poi'); o.push(k); }
  } return o.length ? o : null;
}

// --- lettore ---
let pronte = new Map(), attivo = '', carico = null, coda = 0, manopola = null, forza = 1;
/** Volume delle registrazioni: 1 è quello normale, fino a 2. */
export function volume(x) { forza = x; if (manopola) manopola.gain.value = x; }
const uscita = (c) => { if (!manopola || manopola.context !== c) { manopola = c.createGain(); manopola.gain.value = forza; manopola.connect(c.destination); } return manopola; }; const suonano = new Set();
/** Porta in memoria le registrazioni del pacchetto; senza rete valgono quelle salvate. */
export function carica(id) {
  if (id === attivo && (carico || pronte.size)) return carico ?? Promise.resolve(pronte.size); attivo = id; pronte = new Map(); carico = null; if (!id) return Promise.resolve(0);
  const p = carico = (async () => { // si leggono senza accendere l'audio, così sono pronte prima del primo tocco
    const O = window.OfflineAudioContext ?? window.webkitOfflineAudioContext, c = O ? new O(1, 1, 44100) : contesto(), m = await mazzo(), mie = new Map(); if (!c) return 0;
    for (const { k } of FRASI) { const r = await m.match(nome(id, k)); if (r) try { mie.set(k, await c.decodeAudioData(await r.arrayBuffer())); } catch (e) { console.warn('voce', k, e); } } if (carico === p) pronte = mie; return mie.size;
  })(); p.catch(() => {}).then(() => { if (carico === p) { carico = null; if (!pronte.size) attivo = ''; } }); return p;
}
const PAUSA = { tra: .02, per: .03, poi: .03 };
/** Dice la frase con il pacchetto scelto; falso se non può, e allora parla la voce del dispositivo. Se l'audio della pagina non si accende chiama [altrimenti]; [fine] quando ha finito. */
let finita = 0;
export function di(testo, altrimenti, fine) {
  const c = contesto(), l = chiavi(testo); if (!c || !l || !pronte.size || l.some((k) => !pronte.has(k))) return false; if (c.state !== 'running') c.resume().catch(() => {}); const prima = c.currentTime;
  // se dopo poco l'audio non è andato avanti la frase non si sente: si riaccende e si ripete, altrimenti la dice la voce del telefono
  if (altrimenti) setTimeout(async () => { if (c.state === 'running' && c.currentTime > prima + .1) return; zitto(); if (await scorre() && di(testo)) return; altrimenti(); }, 700);
  let t = Math.max(c.currentTime + .03, coda); for (const [i, k] of l.entries()) { const s = c.createBufferSource(); s.buffer = pronte.get(k); s.connect(uscita(c)); if (k === 'poi' && i) t += .12; s.start(t); suonano.add(s); s.onended = () => suonano.delete(s); t += s.buffer.duration + (PAUSA[k] ?? .1); } coda = t + .25; clearTimeout(finita); if (fine) finita = setTimeout(fine, (coda - c.currentTime) * 1000 + 300); return true;
}
export const suona = () => suonano.size > 0;
export function zitto() { for (const s of suonano) try { s.stop(); } catch { /* già finita */ } suonano.clear(); coda = 0; }
export async function ascolta(id, k) { const c = contesto(), r = await (await mazzo()).match(nome(id, k)); if (!c || !r) return; await c.resume(); const s = c.createBufferSource(); s.buffer = await c.decodeAudioData(await r.arrayBuffer()); s.connect(c.destination); zitto(); s.start(); suonano.add(s); return new Promise((f) => { s.onended = f; }); }

// --- pacchetti: scaricare, importare, mandare ---
export async function catalogo() { const r = await fetch(SEDE + 'indice.json', { signal: AbortSignal.timeout(15000) }); if (!r.ok) throw new Error('Elenco delle voci non disponibile.'); return r.json(); }
async function apri(id, j) {
  const m = await mazzo(); let n = 0; for (const { k } of FRASI) { const b = j.clip?.[k]; if (typeof b !== 'string' || b.length > 1.5e6) continue; await m.put(nome(id, k), new Response(Uint8Array.from(atob(b), (c) => c.charCodeAt(0)), { headers: { 'Content-Type': j.formato === 'mp3' ? 'audio/mpeg' : 'audio/wav' } })); n++; }
  if (!n) throw new Error('In questo file non ci sono registrazioni per PartiOra.'); metti({ id, nome: String(j.nome ?? 'Voce').slice(0, 30), nota: String(j.nota ?? '').replace(/^Registrata da te/, '').slice(0, 60), di: j.di === 'uomo' || j.di === 'donna' ? j.di : '', frasi: n }); if (attivo === id) attivo = ''; return trova(id);
}
export async function scarica(p) { const r = await fetch(SEDE + p.id + '.json', { signal: AbortSignal.timeout(60000) }); if (!r.ok) throw new Error('La voce non si scarica: riprova fra poco.'); return apri(p.id, await r.json()); }
export async function importa(file) { if (file.size > 3e7) throw new Error('Il file è troppo grande.'); let j; try { j = JSON.parse(await file.text()); } catch { throw new Error('Questo file non è una voce di PartiOra.'); } return apri('x' + Date.now().toString(36), j); }
export async function esporta(id) {
  const m = await mazzo(), p = trova(id), clip = {}; let formato = 'wav'; for (const { k } of FRASI) { const r = await m.match(nome(id, k)); if (!r) continue; if (r.headers.get('Content-Type') === 'audio/mpeg') formato = 'mp3'; const b = new Uint8Array(await r.arrayBuffer()); let s = ''; for (let i = 0; i < b.length; i += 8192) s += String.fromCharCode(...b.subarray(i, i + 8192)); clip[k] = btoa(s); }
  return new File([JSON.stringify({ nome: p.nome, nota: p.mia ? '' : p.nota, di: p.di ?? '', formato, clip })], `PartiOra-voce-${p.nome.normalize('NFD').replace(/[^\w]+/g, '') || 'mia'}.json`, { type: 'application/json' });
}
export async function togli(id) { const m = await mazzo(); for (const { k } of FRASI) await m.delete(nome(id, k)); scrivi(leggi().filter((p) => p.id !== id)); if (attivo === id) { attivo = ''; pronte = new Map(); } }

// --- registrare la propria voce ---
export const registrate = async (id) => { const m = await mazzo(), o = new Set(); for (const { k } of FRASI) if (await m.match(nome(id, k))) o.add(k); return o; };
/** Toglie il silenzio, porta il volume alla stessa altezza delle altre voci e salva a 24 kHz. Torna null se non si sente parlare. */
export function pulisci(a, f) {
  const n = Math.round(f * .01), e = []; for (let i = 0; i + n <= a.length; i += n) { let s = 0; for (let j = i; j < i + n; j++) s += a[j] * a[j]; e.push(Math.sqrt(s / n)); }
  const o = [...e].sort((x, y) => x - y), fondo = o[Math.floor(o.length * .15)] ?? 0, cima = o[Math.floor(o.length * .97)] ?? 0, soglia = Math.max(.006, fondo * 2.5, cima * .07); if (cima < .012 || cima < fondo * 3) return null;
  let da = e.findIndex((x, i) => x > soglia && e[i + 1] > soglia), al = e.length - 1; while (al > 0 && !(e[al] > soglia && e[al - 1] > soglia)) al--; if (da < 0 || (al - da) * .01 < .12) return null; da = Math.max(0, da * n - Math.round(f * .03)); al = Math.min(a.length, (al + 1) * n + Math.round(f * .06));
  const m = Math.floor((al - da) * 24000 / f), b = new Float32Array(m); let q = 0, picco = 0; for (let i = 0; i < m; i++) { const x = da + i * f / 24000, k = Math.floor(x); b[i] = a[k] + ((a[k + 1] ?? 0) - a[k]) * (x - k); q += b[i] * b[i]; picco = Math.max(picco, Math.abs(b[i])); }
  const g = Math.min(.12 / Math.sqrt(q / m), .97 / picco), v = new DataView(new ArrayBuffer(44 + m * 2)), w = (p, s) => { for (let i = 0; i < s.length; i++) v.setUint8(p + i, s.charCodeAt(i)); };
  w(0, 'RIFF'); v.setUint32(4, 36 + m * 2, true); w(8, 'WAVEfmt '); v.setUint32(16, 16, true); v.setUint16(20, 1, true); v.setUint16(22, 1, true); v.setUint32(24, 24000, true); v.setUint32(28, 48000, true); v.setUint16(32, 2, true); v.setUint16(34, 16, true); w(36, 'data'); v.setUint32(40, m * 2, true);
  const sf = Math.round(24000 * .008); for (let i = 0; i < m; i++) v.setInt16(44 + i * 2, Math.max(-1, Math.min(1, b[i] * g * Math.min(1, i / sf, (m - 1 - i) / sf))) * 32767, true); return v.buffer;
}
export class Microfono {
  async apri() { const z = navigator.audioSession; if (z) try { this.prima = z.type; z.type = 'auto'; } catch { /* decide il sistema */ } this.flusso = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: false, noiseSuppression: true, autoGainControl: true, channelCount: 1 } }); const c = this.c = contesto(); await c.resume(); this.s = c.createMediaStreamSource(this.flusso); this.p = c.createScriptProcessor(2048, 1, 1); this.muto = c.createGain(); this.muto.gain.value = 0; this.p.onaudioprocess = (e) => this.dentro(e.inputBuffer.getChannelData(0)); this.s.connect(this.p); this.p.connect(this.muto); this.muto.connect(c.destination); }
  dentro(d) { let s = 0; for (const x of d) s += x * x; const l = Math.sqrt(s / d.length); this.livello?.(l); if (!this.pezzi) return; this.pezzi.push(Float32Array.from(d)); const t = this.pezzi.length * d.length / this.c.sampleRate; if (l > .02) { this.sentito = t; } if (this.sentito && t - this.sentito > .9 || t > 7) this.basta(); }
  /** Registra finché si smette di parlare. */
  registra() { this.pezzi = []; this.sentito = 0; return new Promise((si) => { this.si = si; }); }
  basta() { if (!this.pezzi) return; const p = this.pezzi, a = new Float32Array(p.reduce((s, x) => s + x.length, 0)); let i = 0; for (const x of p) { a.set(x, i); i += x.length; } this.pezzi = null; this.si?.(pulisci(a, this.c.sampleRate)); }
  chiudi() { this.pezzi = null; this.flusso?.getTracks().forEach((t) => t.stop()); if (this.prima) try { navigator.audioSession.type = this.prima; } catch { /* decide il sistema */ } try { this.s.disconnect(); this.p.disconnect(); this.muto.disconnect(); } catch { /* già chiuso */ } }
}
/** Chi parla in un pacchetto: “uomo”, “donna” o vuoto se non si sa. */
export const chiParla = (p) => p.di || (/\buomo\b/i.test(p.nota ?? '') ? 'uomo' : /\bdonna\b/i.test(p.nota ?? '') ? 'donna' : '');
export const segna = (id, dati) => { const p = trova(id); if (p) metti({ ...p, ...dati }); };
export async function salvaFrase(id, chi, k, wav, chiParla = '') { await (await mazzo()).put(nome(id, k), new Response(wav, { headers: { 'Content-Type': 'audio/wav' } })); metti({ id, nome: chi, nota: 'Registrata da te', di: chiParla, mia: true, frasi: (await registrate(id)).size }); if (attivo === id) attivo = ''; }
