// L'assistente a voce: ascolta una frase, la fa eseguire alla pagina e risponde. Prima di cambiare strada chiede, e senza risposta non cambia niente.
// Le parole le trasforma in testo il servizio del browser (Apple o Google): da qui non parte né la posizione né altro.
import * as comandi from './comandi.js';
const el = (t, p = {}, ...c) => { const e = Object.assign(document.createElement(t), p); e.append(...c.filter(Boolean)); return e; }, dopo = (ms) => new Promise((r) => setTimeout(r, ms));
const MIC = '<svg viewBox="0 0 26 26" aria-hidden="true"><path d="M13 3.500a3.500 3.500 0 0 1 3.500 3.500v6a3.500 3.500 0 0 1-7 0V7A3.500 3.500 0 0 1 13 3.500zM5.500 12.500a7.500 7.500 0 0 0 15 0M13 20v3"/></svg>', VOCE = '<svg viewBox="0 0 26 26" aria-hidden="true"><path d="M4 10v6h4l6 5V5L8 10zM18 9.500a5 5 0 0 1 0 7M21 6.500a9 9 0 0 1 0 13"/></svg>', CROCE = '<svg viewBox="0 0 20 20" aria-hidden="true"><path d="M4 4l12 12M16 4L4 16"/></svg>';
/** Perché non si è sentito niente, e che cosa farci. */
const GUASTI = { 'not-allowed': ['Il microfono è spento', 'Accendilo dai permessi del browser. Intanto tocca:'], 'service-not-allowed': ['Qui non posso ascoltarti', 'Tocca quello che ti serve'], 'language-not-supported': ['Qui non posso ascoltarti', 'Tocca quello che ti serve'], 'audio-capture': ['Non trovo il microfono', 'Tocca quello che ti serve'], network: ['Per la voce serve internet', 'Tocca quello che ti serve'], 'no-speech': ['Non ti sento', 'Tocca quello che ti serve'] };
let A = null, giro = 0, sveglia = 0, frase = '', sordo = false, ora = null; // [ora]: il comando che si sta eseguendo; chi tocca la croce non ne vuole più la risposta
const P = () => document.querySelector('#ascolto');
/** [x]: { canale, libera, zitti, pronuncia, parlando, esegui, esempi, tasti, nota, avviso, cenno } */
export function avvia(x) { A = x; }
export const aperto = () => !P().hidden;
export function chiudi() { giro++; clearTimeout(sveglia); comandi.basta(); if (!P().hidden) { P().hidden = true; A.canale(); } }
const stato = (io) => { const p = P(), i = p.querySelector('i'); p.dataset.io = io; if (i) i.innerHTML = io === 'parla' ? VOCE : MIC; };
function mostra({ io, detto = '', testo, sotto = '', tasti = [], colonne = 2, nota = '', croce = true }) {
  clearTimeout(sveglia); P().replaceChildren(el('div', { className: 'capo' }, el('i'), el('div', {}, detto && el('small', { textContent: `“${detto}”` }), el('b', { textContent: testo }), sotto && el('small', { textContent: sotto })), croce && el('button', { type: 'button', className: 'croce', ariaLabel: 'Chiudi', innerHTML: CROCE, onclick: () => { if (ora) ora.no = true; A.zitti(); chiudi(); } })),
    ...(tasti.length ? [el('div', { className: 'tasti9 c' + colonne }, ...tasti.map(([t, f, c = '']) => el('button', { type: 'button', className: c, textContent: t, onclick: f })))] : []), ...(nota ? [el('p', { textContent: nota })] : []));
  stato(io); P().hidden = false;
}
/** Un tasto vale come la frase detta. [t, frase] */
const voci = (l) => l.map(([t, f = t]) => [t, () => fai(f, t)]);
const griglia = ([testo, sotto]) => { giro++; const io = giro; mostra({ io: 'fermo', testo, sotto, tasti: voci(A.tasti()), nota: A.nota() }); sveglia = setTimeout(() => { if (io === giro) chiudi(); }, 20000); };
async function fai(t, detto = t) {
  const io = ++giro, questo = ora = {}; comandi.basta(); frase = detto; mostra({ io: 'pensa', detto, testo: 'Un attimo…' }); A.canale();
  try { await A.esegui(comandi.capisci(t)); if (io === giro) chiudi(); } catch (e) { console.warn('assistente', e); if (io === giro) rispondi('Adesso non ci riesco. Riprova fra poco.'); } finally { if (ora === questo) ora = null; }
}
/** Il tocco sul microfono: si ascolta una frase sola. */
export async function parte() {
  if (aperto()) { const era = P().dataset.io; if (ora) ora.no = true; A.zitti(); chiudi(); if (era === 'ascolta') return; } A.zitti(); const io = ++giro; frase = '';
  if (!comandi.possibile()) { griglia(GUASTI['service-not-allowed']); return; }
  A.libera(); mostra({ io: 'ascolta', testo: 'Ti ascolto…', sotto: 'Parla, oppure tocca', tasti: voci(A.esempi()), colonne: 3 }); const b = P().querySelector('b');
  if (sordo) { await A.cenno(); if (io !== giro) return; } // su alcuni iPhone il microfono, dopo la prima volta, resta muto: una parola detta prima di ascoltare lo risveglia
  try { const t = await comandi.ascolta((x) => { if (io === giro) b.textContent = x; }); sordo = false; if (io === giro) await fai(t); } catch (e) {
    if (io !== giro) return; if (typeof e !== 'string') console.warn(e); if (e === 'aborted') { chiudi(); return; } sordo = e === 'no-speech'; griglia(GUASTI[e] ?? ['Non ho capito', 'Riprova, oppure tocca']); }
}
/** Aspetta che la voce abbia finito: il microfono acceso prima sentirebbe la domanda. */
async function zitta(io, t) { const fine = performance.now() + 3000 + t.length * 110; await dopo(400); while (io === giro && A.parlando() && performance.now() < fine) await dopo(120); await dopo(150); }
/** Una risposta: si legge, si sente, e se ne va da sola. */
export function rispondi(t) { if (ora?.no) return; const io = ++giro; comandi.basta(); mostra({ io: 'parla', detto: frase, testo: t }); A.zitti(); A.pronuncia(t); zitta(io, t).then(() => { if (io === giro) sveglia = setTimeout(() => { if (io === giro) chiudi(); }, 3500); }); }
/** Una domanda da sì o no: si risponde a voce o con un tocco. Senza risposta resta tutto com'era. */
export function chiedi(t, si, nota = '') {
  if (ora?.no) return; const io = ++giro, mio = () => io === giro, scegli = (v) => { if (!mio()) return; A.zitti(); chiudi(); if (v) si(); else A.avviso(v === false ? 'Va bene, non cambio niente' : 'Non hai risposto: non cambio niente'); };
  comandi.basta(); mostra({ io: 'parla', detto: frase, testo: t, tasti: [['Sì', () => scegli(true), 'si'], ['No', () => scegli(false)]], nota: nota || 'Rispondi a voce o tocca. Se non rispondi, non cambia niente.', croce: false }); A.zitti(); A.pronuncia(t);
  (async () => {
    await zitta(io, t); if (!mio()) return; sveglia = setTimeout(() => scegli(null), 16000); if (!comandi.possibile()) { stato('fermo'); return; }
    for (let k = 0; k < 2 && mio(); k++) {
      A.libera(); stato('ascolta'); let x = ''; try { x = await comandi.ascolta(() => {}); } catch { break; } if (!mio()) return; const r = comandi.risposta(x); if (r !== null) { scegli(r); return; }
      const c = comandi.capisci(x); if (!['cerca', 'niente'].includes(c.az)) { fai(x); return; } // ha cambiato idea e chiede un'altra cosa
    }
    if (mio()) { stato('fermo'); A.canale(); }
  })();
}
/** Una domanda con più risposte pronte: [testo del tasto, frase]. */
export function scegli(t, l) { if (ora?.no) return; const io = ++giro; comandi.basta(); mostra({ io: 'parla', detto: frase, testo: t, tasti: voci(l) }); A.zitti(); A.pronuncia(t); sveglia = setTimeout(() => { if (io === giro) chiudi(); }, 20000); }

// --- le frasi: numeri scritti come si dicono ---
export const euro = (x) => { const c = Math.round(x * 10) * 10, e = Math.floor(c / 100), r = c % 100; return e ? `${e} euro${r ? ` e ${r}` : ''}` : r ? `${r} centesimi` : 'quasi niente'; };
export const minuti = (s) => { const m = Math.round(s / 60), h = Math.floor(m / 60), r = m % 60, a = h ? (h === 1 ? 'un’ora' : `${h} ore`) : '', b = r ? (r === 1 ? 'un minuto' : `${r} minuti`) : ''; return [a, b].filter(Boolean).join(' e ') || 'meno di un minuto'; };
export const inPiu = (s) => s < 45 ? 'senza allungare' : `${minuti(s)} in più`;
export const confronto = (s) => Math.abs(s) < 60 ? 'più o meno come adesso' : s > 0 ? `${minuti(s)} in più` : `${minuti(-s)} in meno`;
