// Accesso facoltativo con Google: preferiti e recenti finiscono nello spazio privato dell'app su Google Drive.
import { unisci } from './nucleo.js';
const AMBITI = 'openid email profile https://www.googleapis.com/auth/drive.appdata';
let gettone = null, scade = 0, senzaDrive = false;
export const pass = () => gettone;
// codice pubblico del progetto Google; funziona solo dai siti autorizzati nella console
const ID = '558249912702-tha9hkph79fnsbji913sclqh7fjtvsk2.apps.googleusercontent.com';
export const possibile = () => /(^|\.)lenotedelfaro\.it$/.test(location.hostname) && location.protocol === 'https:';
export const dentro = () => gettone && Date.now() < scade;
function carica() { return window.google?.accounts?.oauth2 ? Promise.resolve() : new Promise((si, no) => { const s = document.createElement('script'); s.src = 'https://accounts.google.com/gsi/client'; s.onload = si; s.onerror = () => no(new Error('Google non è raggiungibile.')); document.head.append(s); }); }
export async function prepara() { if (possibile()) await carica(); }
export async function entra(email) {
  if (!possibile()) throw new Error('L’accesso Google funziona aprendo il navigatore da lenotedelfaro.it.');
  await carica();
  await new Promise((si, no) => google.accounts.oauth2.initTokenClient({ client_id: ID, scope: AMBITI, login_hint: email || undefined, callback: (r) => { if (r.error) return no(new Error('Accesso non riuscito.')); if (!google.accounts.oauth2.hasGrantedAllScopes(r, AMBITI.split(' ')[3])) senzaDrive = true; gettone = r.access_token; scade = Date.now() + (r.expires_in - 60) * 1000; si(); }, error_callback: () => no(new Error('Accesso annullato.')) }).requestAccessToken({ prompt: '' }));
  const u = await (await chiama('https://www.googleapis.com/oauth2/v3/userinfo')).json(); return { email: u.email ?? '', nome: u.name ?? '', foto: /^https:\/\/[\w.-]+\.googleusercontent\.com\//.test(u.picture ?? '') ? u.picture : '' };
}
export function esci() { gettone = null; }
async function chiama(u, o = {}) { const r = await fetch(u, { ...o, headers: { ...o.headers, Authorization: 'Bearer ' + gettone } }); if (!r.ok) throw new Error('Google ha risposto con un errore (' + r.status + ').'); return r; }
/** Un documento dell'app su Drive: si legge, si unisce a quello che c'è qui e si riscrive. */
async function documento(nome, fondi) {
  if (senzaDrive) throw new Error('Per salvare i preferiti consenti a Google lo spazio dell’app su Drive.');
  const l = (await (await chiama(`https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id)&q=${encodeURIComponent(`name='${nome}'`)}`)).json()).files ?? [];
  let lontano = null; if (l[0]) try { lontano = await (await chiama(`https://www.googleapis.com/drive/v3/files/${l[0].id}?alt=media`)).json(); } catch (e) { if (!(e instanceof SyntaxError)) throw e; }
  const [tutto, dati] = fondi(lontano), corpo = JSON.stringify(dati); if (lontano && corpo === JSON.stringify(lontano)) return tutto;
  if (l[0]) await chiama(`https://www.googleapis.com/upload/drive/v3/files/${l[0].id}?uploadType=media`, { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: corpo });
  else await chiama('https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart', { method: 'POST', headers: { 'Content-Type': 'multipart/related; boundary=NAV' }, body: `--NAV\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${JSON.stringify({ name: nome, parents: ['appDataFolder'] })}\r\n--NAV\r\nContent-Type: application/json\r\n\r\n${corpo}\r\n--NAV--` });
  return tutto;
}
/** Unisce i luoghi di questo dispositivo con quelli salvati e restituisce l'elenco completo. */
export const sincronizza = (locali) => documento('navigatore.json', (x) => { const luoghi = unisci(locali, x?.luoghi ?? []); return [luoghi, { versione: 1, luoghi }]; });
/** Lo stesso per i veicoli e le spese, in un documento a parte; [fondi] mette insieme le due copie. */
export const veicoli = (fondi) => documento('veicoli.json', (x) => { const g = fondi(x?.garage ?? null); return [g, { versione: 1, garage: g }]; });
/** Viaggi e statistiche, solo per chi lo ha scelto. */
export const viaggi = (fondi) => documento('viaggi.json', (x) => { const c = fondi(x); return [c, { versione: 1, ...c }]; });
export async function togliViaggi() { const l = (await (await chiama(`https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id)&q=${encodeURIComponent("name='viaggi.json'")}`)).json()).files ?? []; for (const x of l) await chiama(`https://www.googleapis.com/drive/v3/files/${x.id}`, { method: 'DELETE' }); }
