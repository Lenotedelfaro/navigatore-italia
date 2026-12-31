// L'avviso della versione nuova: mentre si scarica dice a che punto è, poi si apre con un tocco. In guida e mentre si sceglie un percorso resta nascosto (ci pensa lo stile).
const el = (t, p = {}, ...c) => { const e = Object.assign(document.createElement(t), p); e.append(...c); return e; };
const MIA = +(document.querySelector('meta[name=versione]')?.content ?? 0), sw = navigator.serviceWorker;
let carta = null, stato = null, chiuso = false, attesa = 0;
function disegna() {
  const { fase, nome = '', note = [], parte = 0 } = stato, pronta = fase === 'pronta', persa = fase === 'persa', p = Math.round(parte * 100), icona = document.querySelector('link[rel=apple-touch-icon]')?.href, tasto = (t, c, f) => el('button', { type: 'button', className: c, textContent: t, onclick: f });
  if (!carta) { carta = el('section', { id: 'novita' }); carta.setAttribute('role', 'status'); document.querySelector('#posizione').after(carta); }
  if (carta.dataset.fase !== fase + nome) {
    const i = el('img', { src: icona, alt: '', width: 46, height: 46, onerror: () => { i.onerror = null; i.src = document.querySelector('link[rel=icon]')?.href ?? ''; } }); carta.dataset.fase = fase + nome;
    carta.replaceChildren(el('div', { className: 'capo' }, i, el('div', {}, el('b', { textContent: pronta ? `PartiOra ${nome}`.trim() + ' è pronta' : persa ? 'Aggiornamento interrotto' : `Arriva PartiOra ${nome}`.trim() }), el('small', { textContent: pronta ? 'Si apre in un attimo, i tuoi dati restano.' : persa ? 'La connessione si è fermata. La versione che usi va bene.' : 'La scarico intanto che usi la mappa.' }))),
      ...(note.length ? [el('ul', {}, ...note.slice(0, 3).map((t) => el('li', { textContent: t })))] : []), ...(pronta || persa ? [] : [el('div', { className: 'avanza' }, el('div', { className: 'pista' }, el('i')), el('span'))]),
      el('div', { className: 'azioni' }, ...(pronta ? [tasto('Più tardi', 'mini', nascondi), tasto('Apri adesso', 'mini pieno', apri)] : persa ? [tasto('Chiudi', 'mini', nascondi), tasto('Riprova', 'mini pieno', scarica)] : [tasto('Nascondi', 'mini', nascondi)])));
  }
  const b = carta.querySelector('.pista'); if (b) { b.setAttribute('role', 'progressbar'); b.ariaValueNow = p; b.ariaLabel = 'Scaricamento'; b.firstChild.style.width = Math.max(3, p) + '%'; carta.querySelector('.avanza span').textContent = p + '%'; }
}
const nascondi = () => { chiuso = true; carta?.remove(); carta = null; }; // la copia nuova resta pronta: si apre da sola la volta dopo
const apri = (e) => { e.target.disabled = true; e.target.textContent = 'Apro…'; location.replace(location.pathname); };
const mostra = (s) => { stato = s; if (!chiuso) disegna(); };
/** Chiede alla copia della pagina di scaricare la versione nuova. Falso se qui non si può: allora si ricarica la pagina. */
export function scarica(senza) {
  if (!sw?.controller) return false; chiuso = false; mostra({ fase: 'scarica' }); sw.controller.postMessage({ chiedi: 'rinnova', mia: MIA }); clearTimeout(attesa); if (typeof senza === 'function') attesa = setTimeout(senza, 12000); return true;
}
/** La stessa cosa all'apertura, senza mostrare niente finché non arriva il primo pezzo. */
export const controlla = () => sw.controller.postMessage({ chiedi: 'rinnova', mia: MIA });
/** “nuova” non dice quale: si guarda la copia salvata, che può essere proprio quella già aperta. */
async function guarda() {
  const t = await (await (await (await caches.open('partiora-1')).match('partiora.html'))?.blob())?.slice(0, 4000).text() ?? '', m = (n) => RegExp(`<meta name="${n}" content="([^"]*)"`).exec(t)?.[1] ?? '';
  if (+m('versione') > MIA && stato?.fase !== 'pronta') mostra({ fase: 'pronta', nome: m('nome-versione'), note: m('novita').split('|').filter(Boolean) });
}
sw?.addEventListener('message', ({ data: m }) => {
  if (m === 'nuova') { guarda().catch(() => {}); return; } if (!m?.novita) return; clearTimeout(attesa);
  if (m.novita === 'niente') { if (stato && stato.fase !== 'pronta') nascondi(); return; } if (m.novita === 'persa') { if (stato) mostra({ ...stato, fase: 'persa' }); return; } if (m.n === MIA) return;
  if (m.novita === 'pronta') mostra({ fase: 'pronta', nome: m.nome, note: m.note }); else if (m.novita === 'scarica') mostra({ fase: 'scarica', nome: m.nome, note: m.note, parte: m.peso ? Math.min(.99, m.fatti / m.peso) : 0 });
});
