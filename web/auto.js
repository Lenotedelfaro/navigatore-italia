// Il mio veicolo: dati, consumi, spese, viaggi e rifornimenti. I conti stanno in veicolo.js, qui ci sono le pagine.
import * as V from './veicolo.js';
import * as pedaggi from './pedaggi.js';
import { dist } from './nucleo.js';
import * as storico from './storico.js';
import * as strada from './strada.js';
import * as conto from './conto.js';
import * as diario from './diario.js';

let A = null, G = V.vuoto(), $, el, S, finestra, avviso, tab, modifiche = 0; // A: quello che serve della pagina principale
const SEDI = ['https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/auto/', 'https://cdn.jsdelivr.net/gh/Lenotedelfaro/navigatore-italia@auto/'];
const intero = (x) => Math.round(x).toLocaleString('it-IT', { useGrouping: 'always' }), dec = (x, n = 1) => x.toLocaleString('it-IT', { minimumFractionDigits: n, maximumFractionDigits: n, useGrouping: 'always' }), soldi = (x) => dec(x, 2) + ' €', prezzoTxt = (x) => dec(x, 3) + ' €';
const chilometri = (m) => (m < 1e5 && m % 1000 ? dec(m / 1000) : intero(m / 1000)) + ' km', maiuscola = (t) => t.replace(/^./, (c) => c.toUpperCase()), uso = (n, uno, tanti) => n === 1 ? '1 ' + uno : intero(n) + ' ' + tanti;
const dataLunga = (d) => new Date(d + 'T12:00:00').toLocaleDateString('it-IT', { day: 'numeric', month: 'long', year: 'numeric' }), CHI = (v) => /^((la|il|lo|le|i|gli|mia|mio) |l['’])/i.test(v.nome) ? v.nome[0].toLowerCase() + v.nome.slice(1) : (/^[aeiou]/i.test(v.nome) ? 'l’' : 'la ') + v.nome, con = (v) => 'con ' + CHI(v), per = (v) => 'per ' + CHI(v);
const nomeAl = (v) => { const t = V.ALIMENTAZIONI[v.al] ?? ''; return t === 'GPL' ? t : t.toLowerCase(); }, a100 = (v) => V.elettrica(v) ? 'kWh ogni 100 km' : V.pompa(v.al) === 3 ? 'kg ogni 100 km' : 'litri ogni 100 km', quanti = (q, f) => `${dec(q)} ${V.unita(f)}`;

// --- dati: in questo browser e, per chi entra con Google, in una copia sul suo Drive ---
/** Il nome corto di quello che si sta guidando; se due si chiamano uguale c'è anche l'anno. */
export function nomeBreve(modo) { const v = inUso(modo); if (!v) return ''; const b = V.breve(v.nome); return v.anno && veicoli().some((x) => x.id !== v.id && V.breve(x.nome) === b) ? `${b} ’${String(v.anno).slice(-2)}` : b; }
function salva(tocca = true) {
  modifiche++; try { localStorage['nav.garage'] = JSON.stringify(G); } catch { avviso('La memoria del browser è piena: questi dati non sono stati salvati. Usa “Salva dati” per tenerne una copia.'); }
  A?.nomeCambiato?.(); if (tocca && conto.dentro()) { clearTimeout(salva.t); salva.t = setTimeout(() => sincronizza().catch(console.warn), 2500); }
}
/** Due copie diventano una sola: vince la riga cambiata per ultima. */
export async function sincronizza() { const prima = modifiche, chi = conto.pass(); const g = await conto.veicoli((x) => V.unisci(G, x)); if (conto.pass() !== chi) return g; // nel frattempo si è usciti
  G = prima === modifiche ? g : V.unisci(G, g); salva(false); segueCarburante(); return g; }
/** Via da questo browser: la copia su Drive resta. */
export function dimentica() { clearTimeout(salva.t); T = W = null; G = V.vuoto(); A.scrivi('tratta', null); A.scrivi('sostaBenzina', null); salva(false); mostraSpesi(); }
/** Quanti veicoli, rifornimenti e manutenzioni ci sono in una copia; senza dirla, in quella di qui. */
export function quanti3(g = G) { const v = new Set(V.vive(g.veicoli).map((x) => x.id)), s = V.vive(g.spese).filter((x) => v.has(x.v)), c = s.filter((x) => x.t === 'c').length; return [v.size, c, s.length - c]; }
/** Veicoli e spese per il file con tutti i dati, e di ritorno da un file così. Quello che c'è già resta com'è. */
export const perFile = () => ({ ...JSON.parse(V.esporta(G, {})), costi: G.costi });
export function daFile(x) {
  const l = V.leggi(JSON.stringify(x)).veicoli, r = V.importa(G, l); G = r.g; for (const [k, c] of Object.entries(x.costi ?? {})) if (!G.costi[k] && Array.isArray(c) && c.length < 9 && typeof c[0] === 'string' && c.slice(1).every((n) => typeof n === 'number')) G.costi[k] = c;
  salva(); segueCarburante(); return [l.length, r.nuove];
}
export const veicoli = () => V.vive(G.veicoli), veicolo = (id) => veicoli().find((v) => v.id === id);
const spese = (v) => V.vive(G.spese, v.id), nuovoId = () => [...crypto.getRandomValues(new Uint8Array(6))].map((x) => x.toString(16).padStart(2, '0')).join('');
/** Il veicolo con cui si sta andando, in auto o in moto; null a piedi o se non è stato ancora scelto. */
export function inUso(modo = S.opz.modo) { if (modo === 'piedi') return null; const l = veicoli().filter((v) => !!v.moto === (modo === 'moto')); return l.find((v) => v.id === G.uso[modo]) ?? (l.length === 1 ? l[0] : null); }
function segueCarburante() { const v = inUso(), f = v ? V.pompa(v.al) : -1; if (f >= 0 && S.carburante !== f) { S.carburante = f; A.scrivi('carburante', f); A.intorno(); } }
/** Da adesso si va con questo. I viaggi già fatti restano a chi li ha fatti. */
function usa(v, strade = true) {
  const modo = v.moto ? 'moto' : 'auto', prima = inUso(modo), ora = Math.round(Date.now() / 1000), dal = G.uso.dal?.[modo] ?? 0;
  if (prima && prima.id !== v.id) for (const x of storico.viaggi) if (x.m === modo && !G.costi[x.id] && (ora - dal > 86400 || x.i >= dal)) G.costi[x.id] = [prima.id];
  if (prima?.id !== v.id || G.uso[modo] !== v.id) G.uso = { ...G.uso, [modo]: v.id, dal: { ...G.uso.dal, [modo]: ora }, m: Date.now() };
  // chi si accorge in viaggio di aver lasciato un altro veicolo: tutto il viaggio in corso è di quello giusto
  if (T && S.opz.modo === modo && T.v?.id !== v.id) { T.conta.passa(T.v, v); T.v = v; } if (W && storico.inizio() === W.i && W.v !== v.id && !!veicolo(W.v)?.moto === !!v.moto) { W.conta.passa(veicolo(W.v), v); W.v = v.id; tieniW(); }
  salva(); mostraSpesi(); if (strade && S.opz.modo !== modo) A.cambiaMezzo(modo); segueCarburante(); A.rifaiFoglio();
}
export function mezzoCambiato() { segueCarburante(); if (T && !T.v && inUso()) T.v = inUso(); }

// --- quanto costa ---
let pz = { k: '', p: null };
function prezzo(v, f = V.carbDi(v)) {
  if (f === 4) return v.kwh > 0 ? { p: v.kwh, da: 'tuo' } : null; const q = S.qui, k = [v.id, f, modifiche, strada.dati.benzinai.length, q ? q.map((x) => x.toFixed(1)) : ''].join(); if (pz.k === k) return pz.p;
  const l = strada.dati.benzinai.filter((b) => !b.autostrada), p = V.prezzo(G.spese, v.id, f, q ? strada.vicini(l, q, 12000, 40).map((b) => b.prezzi[f]) : [], l.map((b) => b.prezzi[f])); pz = { k, p }; return p;
}
const lunghi = new WeakMap(), caselli = new WeakMap(), pedaggioDi = (r) => { let p = caselli.get(r); if (!p) caselli.set(r, p = pedaggi.pedaggio(r)); return p; };
function lungo(v, r) { const c = lunghi.get(r), k = v.id + (v.m ?? 0); if (c?.k === k) return c.x; const x = V.lungo(v, r); lunghi.set(r, { k, x }); return x; }
export { soldi };
/** Stima di un percorso, con la strada dopo la sosta se c'è: { v, q, ped, tot, senza }. Senza un veicolo c'è solo il pedaggio. */
export function costo(r, dopo) {
  if (S.opz.modo === 'piedi') return null; const l = [r, ...(dopo ? [dopo] : [])], v = inUso(), ped = l.reduce((s, x) => s + pedaggioDi(x).tot, 0), senza = l.some((x) => x.pedaggio && !pedaggioDi(x).tot);
  if (!v?.c) return { v: null, ped, senza }; const q = l.reduce((s, x) => s + lungo(v, x).tot, 0), p = prezzo(v); return { v, q, f: V.carbDi(v), p, ped, senza, tot: p ? q * p.p + ped : null };
}
/** «diesel circa 5,5 litri» */
export const litri = (c) => `${V.nomeCarb(c.f)} circa ${quanti(c.q, c.f)}`;
export const nomeCarburante = (c) => maiuscola(V.nomeCarb(c.f)), elettrico = (c) => V.elettrica(c?.v);
/** Le parole sotto gli itinerari: da dove viene la stima. */
export function notaCosto(l) {
  const c = l.find((x) => x?.v); if (!c) return S.opz.modo === 'piedi' ? null : { t: 'Dimmi che veicolo hai e ti dico quanto spendi per ogni viaggio.', invito: true };
  return { t: `Costo stimato ${per({ nome: V.breve(c.v.nome) })}${c.p ? `, con ${V.nomeCarb(c.f) === 'corrente' ? 'la corrente' : 'il ' + V.nomeCarb(c.f).replace('benzina', 'prezzo della benzina')} a ${prezzoTxt(c.p.p)}` : ''}${l.some((x) => x?.senza) ? '. Il pedaggio, o una sua parte, qui non riesco a stimarlo.' : l.some((x) => x?.ped > 0) ? '. Anche il pedaggio è una stima.' : '.'}` };
}

// --- in viaggio: i soldi spesi finora ---
let T = null;
export function inizia(r) { const v = inUso(); T = S.opz.modo === 'piedi' ? null : { v, conta: new V.Conta(), r, ped: pedaggioDi(r), pagato: 0, base: 0, at: 0 }; mostraSpesi(); }
/** Il percorso è cambiato: quello che si è già speso resta. */
export function cambiato(r) { if (!T || T.r === r) return; let i = T.r.cum.findIndex((c) => c > T.at); if (i < 0) i = T.r.cum.length - 1; const dentro = !!T.r.casello?.[i] && T.pagato > 0; T.base = T.pagato; T.ped = pedaggi.pedaggio(r, dentro); T.r = r; T.at = 0; T.vera = false; mostraSpesi(); }
export function finito() { T = null; mostraSpesi(); }
/** I soldi già contati, per riprendere un viaggio interrotto dalla chiusura della pagina senza ripartire da zero. */
export function spesaOra() { if (!T) return null; let i = T.r.cum.findIndex((c) => c > T.at); if (i < 0) i = T.r.cum.length - 1; return { v: T.v?.id, conta: { ...T.conta }, pagato: T.pagato, dentro: !!T.r.casello?.[i] && T.pagato > 0 }; }
export function riprendi(x) { if (!T || !x || x.v !== T.v?.id) return; T.conta = new V.Conta(x.conta); T.pagato = T.base = x.pagato; T.ped = pedaggi.pedaggio(T.r, x.dentro); mostraSpesi(); }
/** Un passo della guida: [d] metri in [s] secondi. Se il segnale è mancato ([salto]) vale la strada fra i due punti del percorso. */
export function passo({ d, s, salto, at, limite, autostrada }) {
  if (!T) return; if (T.v?.c) { if (!salto) T.conta.passo(T.v, d, s, limite, autostrada); else if (T.vera && at > T.at + 50) { const { q } = lungo(T.v, T.r); T.conta.q += V.finoA(q, T.r, at) - V.finoA(q, T.r, T.at); T.conta.km += (at - T.at) / 1000; } }
  if (T.ped.tot) { const p = Math.max(T.pagato, T.base + pedaggi.finoA(T.ped, T.r, at)); if (!A.demo && W) W.ped += p - T.pagato; T.pagato = p; } T.at = at; T.vera = true; mostraSpesi();
}
/** Il carburante consumato fin qui, in euro. Il pedaggio si conta a parte: sta in «Consumi del viaggio». */
const speso = () => { const p = T?.v?.c ? prezzo(T.v) : null; return p ? T.conta.totale(T.v) * p.p : null; };
function mostraSpesi() { const n = $('#spesi'), e = speso(); n.hidden = e == null; document.body.classList.toggle('con-spesi', e != null); if (e == null) return; n.querySelector('b').textContent = e < 99.995 ? soldi(e) : `${Math.round(e)} €`; const c = V.elettrica(T.v) ? 'Corrente' : 'Carburante'; n.querySelector('.su').textContent = c; n.querySelector('.corta').textContent = c.toLowerCase(); }
export const voceMenu = () => { const e = speso(); return e == null ? 'Quanto spendi in questo viaggio' : `${soldi(e)} di carburante${T.pagato > 0 ? ` e ${soldi(T.pagato)} di pedaggio` : ''}`; };
/** Quello che si sa del viaggio in corso: { v, f, p, q, resta, ped, pagato, au, media }. Null senza un veicolo con i suoi consumi. */
export function conti() {
  if (!T?.v?.c) return null; const v = T.v, f = V.carbDi(v), q = T.conta.totale(v), x = lungo(v, T.r);
  return { v, f, p: prezzo(v)?.p ?? 0, q, resta: Math.max(0, x.tot - V.finoA(x.q, T.r, T.at)) + (A.dopo ? lungo(v, A.dopo).tot : 0), ped: T.pagato + Math.max(0, T.ped.tot - pedaggi.finoA(T.ped, T.r, T.at)) + (A.dopo ? pedaggioDi(A.dopo).tot : 0), pagato: T.pagato, au: autonomia(v, q), media: V.media(v) };
}
/** «5,5 litri di diesel» */
export const quantita = (q, f) => `${quanti(q, f)} di ${V.nomeCarb(f)}`.replace(/ di corrente$/, '');
export function paginaConsumi() {
  if (!T?.v?.c) { finestra('Consumi del viaggio', nota(T?.v ? 'Manca il consumo del tuo veicolo: scrivilo e ti dico quanto spendi.' : 'Dimmi che veicolo hai: dal prossimo viaggio ti dico quanto spendi.'), grande(T?.v ? 'Completa i dati' : 'Scegli il veicolo', () => T?.v ? paginaDati(T.v) : paginaVeicoli())); return; }
  const v = T.v, f = V.carbDi(v), arrivo = (A.finale ?? A.meta)?.nome ?? 'arrivo', celle = {}, cella = (k, t) => el('div', {}, celle[k] = el('b'), celle[k + '2'] = el('small', { textContent: t })), T0 = 'Consumi del viaggio';
  const scrivi = () => {
    if (!T || !A.D.open || A.D.dataset.pagina !== T0) { clearInterval(giro); return; } const { p, q, resta, ped, au } = conti(), m = T.conta.metri(), u = V.unita(f);
    celle.a.textContent = p ? soldi(q * p + T.pagato) : quanti(q, f); celle.a2.textContent = `spesi finora${T.pagato > 0 ? ' con il pedaggio' : ''}, ${quanti(q, f)}`; celle.b.textContent = p ? soldi((q + resta) * p + ped) : quanti(q + resta, f); celle.b2.textContent = `in tutto fino a ${arrivo}${ped > 0 ? ' con il pedaggio' : ''}, ${quanti(q + resta, f)}`;
    celle.c.textContent = T.conta.ora ? `${dec(T.conta.ora)} ${u}` : '–'; celle.d.textContent = m > 500 ? `${dec(q / m * 1e5)} ${u}` : '–'; celle.e.textContent = au ? `${intero(au.km)} km` : '–'; celle.f.textContent = au ? `${intero(Math.max(0, au.km - resta / V.media(v) * 100))} km` : '–';
    celle.e2.textContent = au ? 'autonomia adesso' : 'autonomia: la so dopo un pieno segnato'; celle.g.hidden = !(ped > 0); celle.g.textContent = `Pedaggio: ${soldi(T.pagato)} finora su ${soldi(ped)} stimati.`;
  };
  celle.g = nota(''); finestra(T0, el('p', { className: 'nota', style: 'margin-top:-6px', textContent: `Verso ${arrivo}, ${con(v)}` }), el('div', { className: 'celle' }, cella('a', ''), cella('b', ''), cella('c', 'ogni 100 km, adesso'), cella('d', 'ogni 100 km, media del viaggio'), cella('e', ''), cella('f', `autonomia a ${arrivo}`)), celle.g, nota('Sono stime fatte con GPS, velocità e tipo di strada. Non sono dati letti dall’auto.'), grande('Torna alla guida', () => A.D.close())); const giro = setInterval(scrivi, 2000); scrivi();
}

// --- il costo di ogni viaggio, anche senza guida ---
let W = null, scritto = 0;
const tieniW = () => { scritto = Date.now(); A.scrivi('tratta', W); };
/** Ogni tratto di strada vero, con o senza guida. */
export function annota(m, s, limite, autostrada, salto) {
  const i = storico.inizio(); if (!i) return; if (W?.i !== i) { const v = inUso(); W = v ? { i, v: v.id, ped: 0, conta: new V.Conta() } : null; if (!W) return; } const v = veicolo(W.v); if (!v?.c) return;
  if (salto) { W.conta.q += V.stimaViaggio(v, m, s); W.conta.km += m / 1000; } else W.conta.passo(v, m, s, limite, autostrada); if (Date.now() - scritto > 20000) tieniW();
}
function chiudiViaggio(t) { const w = W?.i === t.i ? W : null; if (w) { W = null; tieniW(); } return (x) => { const v = w && veicolo(w.v); if (v?.c) { const q = w.conta.totale(v), p = prezzo(v)?.p ?? 0; G.costi[x.id] = [v.id, +q.toFixed(3), +(q * p).toFixed(2), +w.ped.toFixed(2)]; } else { const u = v ?? inUso(x.m); if (!u) return; G.costi[x.id] = [u.id]; } const ho = new Set(storico.viaggi.map((y) => y.id)), ids = Object.keys(G.costi); if (ids.length > 1500) for (const id of ids) if (!ho.has(id)) delete G.costi[id]; salva(); }; }
/** Che cosa è costato un viaggio già fatto; se allora non si contava si stima da chilometri e velocità media. */
export function costoViaggio(x) { if (x.m === 'piedi') return null; const c = G.costi[x.id], v = c ? veicolo(c[0]) : inUso(x.m); if (!v) return null; if (c?.length > 1) return { v, q: c[1], e: c[2] + (c[3] || 0), ped: c[3] || 0 }; if (!v.c) return { v, q: 0, e: 0, ped: 0 }; const q = V.stimaViaggio(v, x.k, x.s); return { v, q, e: q * (prezzo(v)?.p ?? 0), ped: 0 }; }
const viaggiDi = (v) => storico.viaggi.filter((x) => { const c = costoViaggio(x); return c?.v.id === v.id; });
function autonomia(v, inCorso = 0) {
  const l = V.ordina(spese(v)).filter((x) => x.t === 'c' && x.pieno); if (!l.length || Date.now() - V.quando(l[0]) * 1000 > 45 * 864e5) return null;
  const vero = V.consumoVero(G.spese, v.id, V.carbDi(v)), mio = W?.v === v.id && v.c ? W.conta.totale(v) : 0; return V.autonomia(v, G.spese, (a, b) => viaggiDi(v).reduce((s, x) => s + (x.f > a && x.i < b ? costoViaggio(x).q : 0), 0) + (b === Infinity ? Math.max(mio, inCorso) : 0), vero?.l100);
}
/** Nella scheda di un viaggio: quanto è costato e con che veicolo, che si può cambiare. */
export function rigaViaggio(x, rifai) {
  const c = costoViaggio(x), l = veicoli().filter((v) => !!v.moto === (x.m === 'moto')); if (!l.length || x.m === 'piedi') return []; const f = c ? V.carbDi(c.v) : 0;
  return [...(c?.e > 0 ? [nota(`Costo stimato ${soldi(c.e)}: ${quanti(c.q, f)} di ${V.nomeCarb(f)}${c.ped ? ` e ${soldi(c.ped)} di pedaggio` : ''}.`)] : []), ...(l.length > 1 || !c ? [scelta('Fatto con', Object.fromEntries([...(c ? [] : [['', 'Scegli']]), ...l.map((v) => [v.id, v.nome])]), c?.v.id ?? '', (id) => { if (!id) return; const v = veicolo(id), q = v.c ? V.stimaViaggio(v, x.k, x.s) : 0; G.costi[x.id] = v.c ? [id, +q.toFixed(3), +(q * (prezzo(v)?.p ?? 0)).toFixed(2), c?.ped ?? 0] : [id]; salva(); rifai(); })] : [])];
}

// --- pezzi delle pagine ---
const nota = (t, c = 'nota') => el('p', { className: c, textContent: t }), h3 = (t) => el('h3', { textContent: t }), grande = (t, f) => el('button', { type: 'button', className: 'grande', textContent: t, onclick: f }), mini = (t, f, pieno) => el('button', { type: 'button', className: pieno ? 'mini pieno' : 'mini', textContent: t, onclick: f }), link = (t, f) => el('button', { type: 'button', className: 'link centro', textContent: t, onclick: f });
function campo(t, valore, { un = '', tipo = 'decimal', max = 12, cambia, ...p } = {}) { const i = el('input', { type: 'text', value: valore ?? '', maxLength: max, autocomplete: 'off', oninput: () => cambia?.(i.value), ...p }); if (tipo) i.inputMode = tipo; const n = el('label', { className: 'campo' }, t, el('span', {}, i, ...(un ? [el('i', { textContent: un })] : []))); n.i = i; return n; }
function scelta(t, voci, ora, cambia) { const s = el('select', { onchange: () => cambia?.(s.value) }, ...Object.entries(voci).map(([k, x]) => el('option', { value: k, textContent: x, selected: k === String(ora) }))), n = el('label', { className: 'campo' }, t, el('span', {}, s)); n.i = s; return n; }
const giornoCampo = (t, d) => { const i = el('input', { type: 'date', value: d, max: V.giorno() }), n = el('label', { className: 'campo data' }, t, el('span', {}, i)); n.i = i; return n; }, spunta = (t, si, cambia) => { const i = el('input', { type: 'checkbox', checked: si, onchange: () => cambia?.(i.checked) }), n = el('label', { className: 'spunta' }, i, t); n.i = i; return n; }, fila = (...c) => el('div', { className: 'fila' }, ...c);
const dato = (g, p) => el('div', {}, el('b', { textContent: g }), el('small', { textContent: p })), voce = (t, v) => el('div', { className: 'voce' }, el('span', { textContent: t }), el('b', { textContent: v })), testoVirgola = (x, n) => x ? dec(x, n ?? (x % 1 ? 1 : 0)).replaceAll('.', '') : '';
const conferma = (t, due, f) => { let si = false; const b = el('button', { type: 'button', className: 'link centro rosso', textContent: t, onclick: () => { if (!si) { si = true; b.textContent = due; return; } f(); } }); return b; };
const descritto = (v) => [v.anno, nomeAl(v), v.moto ? 'moto' : ''].filter(Boolean).join(', ');

// --- schede in Garage e nel profilo ---
export function schedaGarage() {
  const v = inUso() ?? inUso(S.opz.modo === 'moto' ? 'auto' : 'moto'); if (!v) return veicoli().length ? el('div', { className: 'mio' }, el('small', { textContent: 'Il mio veicolo' }), el('b', { textContent: 'Quale usi adesso?' }), el('div', { className: 'azioni' }, mini('Scegli', () => paginaVeicoli(), true))) : invito();
  const vero = V.consumoVero(G.spese, v.id, V.carbDi(v)), a = autonomia(v); return el('div', { className: 'mio' }, el('small', { textContent: 'Il mio veicolo' }), el('b', { textContent: v.nome }), el('small', { textContent: [v.anno, nomeAl(v), v.c ? `${dec(vero?.l100 ?? V.media(v))} ${a100(v)}` : ''].filter(Boolean).join(', ') }), ...(a ? [el('small', { textContent: `Autonomia stimata: circa ${intero(Math.round(a.km / 10) * 10)} km` })] : []), mini('Km, carburante e manutenzioni', () => paginaVeicolo(v), true), mini(v.c ? 'Modifica' : 'Completa i dati', () => paginaDati(v)));
}
const invito = () => el('div', { className: 'mio' }, el('small', { textContent: 'Il mio veicolo' }), el('b', { textContent: 'Che veicolo hai?' }), el('small', { textContent: 'Dimmelo e ti dico quanto spendi in ogni viaggio.' }), el('div', { className: 'azioni' }, mini('Cerca la tua auto', () => paginaCerca(), true), mini('Importa dati', () => paginaImporta())));
export function schedaProfilo() {
  const v = inUso() ?? inUso(S.opz.modo === 'moto' ? 'auto' : 'moto') ?? veicoli()[0]; if (!v) return invito(); const y = V.giorno().slice(0, 4), r = riassunto(v, 'sempre'), a = r.tot ? riassunto(v, y).tot : 0;
  return el('div', { className: 'mio' }, el('b', { textContent: v.nome }), el('small', { textContent: r.tot ? `Spesi in tutto ${soldi(r.tot)}, nel ${y} ${soldi(a)}` : 'Nessuna spesa segnata' }), treVoci(v, r, (k) => paginaVeicolo(v, k)), mini('Aggiungi una manutenzione', () => paginaSpesa(null, v), true), el('div', { className: 'azioni' }, mini('Importa dati', () => paginaImporta()), mini('Salva dati', () => paginaSalva())), link('Cambia veicolo', () => paginaVeicoli()));
}
const nelPeriodo = (x, p) => V.nel(V.giorno(x.i * 1000), p), riassunto = (v, p) => { const l = viaggiDi(v).filter((x) => nelPeriodo(x, p)); return { ...V.riepilogo(G.spese, v.id, p, l.reduce((s, x) => s + x.k, 0) / 1000), viaggi: l, spese: spese(v).filter((x) => V.nel(x.d, p)) }; };

// --- l'elenco ufficiale delle auto ---
let elenco = null, caricando = null;
function archivio() {
  if (elenco) return Promise.resolve(elenco); return caricando ??= (async () => {
    const apri = async (b) => { const j = await new Response(new Blob([b]).stream().pipeThrough(new DecompressionStream('gzip'))).json(); if (!Array.isArray(j.auto)) throw new Error('elenco rovinato'); return j; };
    let copia = null; try { copia = await (await caches.open('partiora-dati')).match('/dati/auto.json.gz'); } catch { /* senza deposito */ }
    if (!copia || Date.now() - +(copia.headers.get('x-preso') ?? 0) > 30 * 864e5) for (const s of SEDI) try { const x = await fetch(s + 'auto.json.gz', { signal: AbortSignal.timeout(20000) }); if (!x.ok) continue; const b = await x.arrayBuffer(), j = await apri(b); try { await (await caches.open('partiora-dati')).put('/dati/auto.json.gz', new Response(b, { headers: { 'x-preso': String(Date.now()) } })); } catch { /* si riscarica la prossima volta */ } return elenco = j; } catch { /* si prova l'altra copia */ }
    if (copia) return elenco = await apri(await copia.arrayBuffer()); throw new Error('Per cercare la tua auto serve internet.');
  })().finally(() => { caricando = null; });
}
/** [di] è un veicolo che c'è già e a cui mancano i consumi. */
export function paginaCerca(di = null, testo = null) {
  const esito = el('div', { className: 'versioni' }), conta = el('p', { className: 'conta', role: 'status' }), vai = grande('Usa questa auto', () => scelto && prendi()), q = campo('Marca, modello e anno', testo ?? (di ? [di.nome, di.anno].filter(Boolean).join(' ') : ''), { tipo: 'text', max: 60, placeholder: 'Per esempio Fiat Panda 2015', cambia: () => { clearTimeout(rit); rit = setTimeout(mostra, 180); } }); let rit = 0, scelto = null, anno = 0, tante = 40; vai.disabled = true;
  const prendi = () => { const a = scelto, y = anno && anno >= a.da - 6 && anno <= a.a + 6 ? anno : a.da === a.a ? a.a : null, dati = { al: a.al, c: V.daArchivio(a, y), uff: a.misto || a.kwh, kw: a.kw || undefined, cambio: a.cambio || undefined }; paginaDati(di ? { ...di, ...dati, anno: y ?? di.anno } : { id: nuovoId(), nome: `${a.marca} ${a.vers}`, anno: y, moto: 0, chiedi: 1, ...dati }, { nuovo: !di, elenco: true }); };
  const mostra = async () => {
    scelto = null; vai.disabled = true; let j; try { if (!elenco) conta.textContent = 'Carico l’elenco…'; j = await archivio(); } catch (e) { conta.textContent = e.message; return; } if (!q.isConnected) return;
    const t = q.i.value.trim(); if (t.length < 2) { conta.textContent = `${intero(j.auto.length)} versioni, dal 2001 a oggi. Scrivi la tua.`; esito.replaceChildren(); return; } const r = V.cerca(j, t, tante); anno = r.anno;
    conta.replaceChildren(el('span', { textContent: r.tutte ? r.vicino ? `Del ${r.anno} non c’è: ecco gli anni vicini` : uso(r.tutte, 'versione trovata', 'versioni trovate') : 'Nessuna versione con questo nome' }), ...(r.tutte ? [el('span', { textContent: r.l.every((a) => a.al === 7) ? 'kWh ogni 100 km' : 'litri ogni 100 km' })] : []));
    esito.replaceChildren(...r.l.map((a) => { const b = el('button', { type: 'button', className: 'versione-auto', onclick: () => { for (const x of esito.children) x.ariaPressed = x === b; scelto = a; vai.disabled = false; } }, el('span', {}, el('b', { textContent: `${a.marca} ${a.vers}` + (V.cambioDi(a.cambio) ? ', ' + V.cambioDi(a.cambio) : '') }), el('small', { textContent: [a.da === a.a ? a.da : `${a.da}–${a.a}`, nomeAl(a), a.kw ? V.cv(a.kw) + ' CV' : ''].filter(Boolean).join(', ') })), el('strong', { textContent: dec(a.misto || a.kwh) })); b.ariaPressed = false; return b; }), ...(r.tutte > r.l.length ? [mini('Mostra altre', () => { tante += 60; mostra(); })] : []));
  };
  finestra('Cerca la tua auto', q, conta, esito, nota('Consumi ufficiali dagli archivi pubblici di Francia (ADEME) e Olanda (RDW). Il serbatoio non c’è: lo scrivi tu nella pagina dopo.'), vai, link('Non la trovo, scrivo i dati a mano', () => paginaDati(di ?? { id: nuovoId(), nome: '', anno: null, al: S.carburante, moto: S.opz.modo === 'moto' ? 1 : 0, c: null, chiedi: 1 }, { nuovo: !di }))); mostra(); if (!q.i.value) q.i.focus();
}
/** Consumi, serbatoio e alimentazione. */
function paginaDati(v0, { nuovo = false, elenco: daElenco = false } = {}) {
  const v = { ...v0 }, corpo = el('div', { className: 'dati' }); let c = v.c ? [...v.c] : [null, null, null], toccati = false, aperti = !v.uff || !v.nome; const T0 = nuovo ? 'Nuovo veicolo' : 'Il mio veicolo';
  const disegna = () => {
    const e = V.elettrica(v), kg = V.pompa(v.al) === 3, nome = campo('Nome', v.nome, { tipo: 'text', max: 40, placeholder: 'Per esempio Fiat Panda', cambia: (t) => { v.nome = t; } }), anno = campo('Anno', v.anno ?? '', { tipo: 'numeric', max: 4, cambia: (t) => { v.anno = +t || null; } }), tipo = scelta('Tipo', { 0: 'Auto', 1: 'Moto' }, v.moto ? 1 : 0, (k) => { v.moto = +k; });
    const con3 = ['Città', 'Extraurbano', 'Autostrada'].map((t, i) => campo(t, testoVirgola(c[i], 1), { max: 5, cambia: (x) => { c[i] = V.numero(x, true); toccati = true; } })), serb = e ? campo('Batteria', testoVirgola(v.batt), { un: 'kWh', max: 6, cambia: (t) => { v.batt = V.numero(t, true) ?? undefined; } }) : campo('Serbatoio', testoVirgola(v.serb), { un: kg ? 'kg' : 'litri', max: 6, cambia: (t) => { v.serb = V.numero(t, true) ?? undefined; } }), corr = campo('Quanto paghi la corrente', testoVirgola(v.kwh, 2), { un: '€ al kWh', max: 6, cambia: (t) => { v.kwh = V.numero(t, true) ?? undefined; } });
    corpo.replaceChildren(el('div', { className: 'mio in-riga' }, el('span', {}, el('b', { textContent: v.nome || 'Il tuo veicolo' }), el('small', { textContent: [v.anno, v.kw ? V.cv(v.kw) + ' CV' : '', V.cambioDi(v.cambio)].filter(Boolean).join(', ') })), mini(v.uff ? 'Cambia' : 'Cerca', () => paginaCerca(nuovo ? null : v, nuovo ? [v.nome, v.anno].filter(Boolean).join(' ') : null))), ...(aperti ? [nome, fila(anno, tipo)] : [link('Cambia nome o anno', () => { aperti = true; disegna(); })]),
      scelta('Alimentazione', Object.fromEntries(V.ALIMENTAZIONI.map((t, i) => [i, t])), v.al, (k) => { const da = V.pompa(v.al), prima = V.elettrica(v); v.al = +k; if (V.elettrica(v) !== prima) c = [null, null, null]; else if (c.every((x) => x > 0) && !V.elettrica(v)) c = V.converti(c, da, V.pompa(v.al)); disegna(); }), h3(`Consumo, ${a100(v)}`), el('div', { className: 'fila tre-campi' }, ...con3), serb, ...(e ? [corr] : []),
      nota(v.al === 6 && !c.every(Boolean) ? 'Per un’ibrida con la spina il dato ufficiale è molto più basso del vero: scrivi quello che vedi sul cruscotto.' : daElenco || v.uff && !toccati ? 'Partono dai dati ufficiali, aumentati di quanto si consuma di più su strada secondo gli studi europei. Se conosci i tuoi, scrivili.' + (e ? '' : ' Il prezzo lo prendo dai distributori.') : 'Scrivi quello che sai: se hai un solo consumo medio, mettilo in tutti e tre.' + (e ? '' : ' Il prezzo lo prendo dai distributori.')), ...(e ? [] : [spunta('Chiedimi quanto ho messo quando mi fermo a un distributore', v.chiedi !== 0, (si) => { v.chiedi = si ? 1 : 0; })]), grande('Salva', fatto), ...(nuovo ? [] : [conferma('Elimina questo veicolo', 'Tocca di nuovo: elimino anche le sue spese', () => { const m = Date.now(); G.veicoli = G.veicoli.map((x) => x.id === v.id ? { id: x.id, x: 1, m } : x); G.spese = G.spese.map((x) => x.v === v.id && !x.x ? { id: x.id, v: x.v, x: 1, m } : x); salva(); A.rifaiFoglio(); avviso('Veicolo eliminato'); veicoli().length ? paginaVeicoli() : A.D.close(); })]));
  };
  const fatto = () => {
    v.nome = v.nome.trim(); if (!v.nome) { avviso('Scrivi il nome del veicolo'); aperti = true; disegna(); return; } const e = V.elettrica(v), si = c.filter((x) => x > 0); if (si.length && si.some((x) => x < (e ? 4 : .8) || x > (e ? 90 : 60))) { avviso('Controlla i consumi: un numero non torna'); return; }
    if (v.anno && (v.anno < 1900 || v.anno > new Date().getFullYear() + 1)) { avviso('Controlla l’anno'); return; } if (v.serb > 400 || v.batt > 400) { avviso('Controlla il serbatoio'); return; }
    if (si.length === 1) c = [si[0], si[0], si[0]]; else if (si.length === 2) { avviso('Manca un consumo: riempi tutti e tre, o solo uno'); return; } v.c = c.every((x) => x > 0) ? c.map(Number) : null; if (toccati) v.mio = 1;
    v.m = Date.now(); const i = G.veicoli.findIndex((x) => x.id === v.id); if (i < 0) G.veicoli.push(v); else G.veicoli[i] = v; const ora = inUso(v.moto ? 'moto' : 'auto'); if (i < 0 || !ora) usa(v, i < 0); else { salva(); if (T?.v?.id === v.id) T.v = v; segueCarburante(); A.rifaiFoglio(); }
    if (T && !T.v && inUso()?.id === v.id) T.v = v; avviso(v.c ? 'Salvato' : 'Salvato. Senza il consumo non posso stimare la spesa'); paginaVeicolo(v);
  };
  disegna(); finestra(T0, corpo);
}
export function paginaVeicoli() {
  const l = veicoli(), ora = inUso(); if (!l.length) { finestra('I miei veicoli', invito()); return; } let scelto = ora ?? l[0]; const vai = grande('Usa questo', () => { usa(scelto); const n = { nome: V.breve(scelto.nome) }; avviso(`Adesso usi ${CHI(n)}`); A.D.close(); }), righe = el('div', { className: 'versioni' });
  const disegna = () => righe.replaceChildren(...l.map((v) => { const b = el('button', { type: 'button', className: 'versione-auto', onclick: () => { scelto = v; disegna(); } }, el('span', {}, el('b', { textContent: v.nome }), el('small', { textContent: descritto(v) })), el('em', { textContent: v === ora ? 'In uso' : '' })); b.ariaPressed = v === scelto; return b; })); disegna();
  finestra('I miei veicoli', righe, nota('Il veicolo in uso decide consumi, prezzo del carburante sulla mappa e a chi vanno viaggi e rifornimenti. Con una moto anche le strade sono quelle da moto.'), vai, el('div', { className: 'azioni' }, mini('Km e spese', () => paginaVeicolo(scelto)), mini('Dati', () => paginaDati(scelto))), link('Aggiungi un veicolo', () => paginaCerca()));
}

// --- chilometri, viaggi e spese ---
const MESI = ['Gennaio', 'Febbraio', 'Marzo', 'Aprile', 'Maggio', 'Giugno', 'Luglio', 'Agosto', 'Settembre', 'Ottobre', 'Novembre', 'Dicembre'], nomePeriodo = (p) => p === 'sempre' ? 'Da sempre' : p.length > 4 ? `${MESI[+p.slice(5, 7) - 1]} ${p.slice(0, 4)}` : p, nelTempo = (p) => p === 'sempre' ? 'da sempre' : p.length > 4 ? `a ${nomePeriodo(p).toLowerCase()}` : `nel ${p}`;
function periodi(date, mesi) { const o = V.giorno(), l = new Set([o.slice(0, 4), ...date.map((d) => d.slice(0, 4))]), m = mesi ? [...new Set([o.slice(0, 7), ...date.map((d) => d.slice(0, 7))])].sort().reverse().slice(0, 12) : []; return Object.fromEntries([...m, ...[...l].sort().reverse(), 'sempre'].map((k) => [' ' + k, nomePeriodo(k)])); } // lo spazio tiene l'ordine: le chiavi fatte di sole cifre un oggetto le mette davanti
const scegliPeriodo = (voci, p, f) => scelta('Periodo', voci, ' ' + p, (k) => f(k.trim()));
/** Le tre voci di un veicolo, ognuna si tocca: chilometri, carburante, manutenzioni (dentro ci sono anche bollo, revisioni e il resto). */
const eCarb = (x) => x.t === 'c', somma = (l) => l.reduce((s, x) => s + (x.e || 0), 0), nomeC = (v) => V.elettrica(v) ? 'Corrente' : 'Carburante', quanteC = (v, n) => V.elettrica(v) ? uso(n, 'ricarica', 'ricariche') : uso(n, 'rifornimento', 'rifornimenti');
function treVoci(v, r, vai) {
  const c = r.spese.filter(eCarb), m = r.spese.filter((x) => !eCarb(x)), riga = (k, t, sotto, g) => el('button', { type: 'button', className: 'spesa apre', onclick: () => vai(k) }, el('span', {}, el('b', { textContent: t }), el('small', { textContent: sotto })), el('span', {}, el('b', { textContent: g })));
  return el('div', { className: 'tre-voci' }, riga('v', 'Km', r.viaggi.length ? `${uso(r.viaggi.length, 'viaggio', 'viaggi')} con PartiOra` : 'Chilometri e viaggi', `${intero(r.km)} km`), riga('c', nomeC(v), quanteC(v, c.length), soldi(somma(c))), riga('m', 'Manutenzioni', (m.length ? uso(m.length, 'voce', 'voci') + ', con' : 'Con') + ' bollo e revisioni', soldi(somma(m))));
}
export function paginaVeicolo(v0, pagina = 'r', stato = {}) {
  const v = veicolo(v0.id); if (!v) return; const p = stato.p ?? 'sempre', vai = (k, s = {}) => paginaVeicolo(v, k, s), schede = tab({ r: 'Totale', v: 'Km', c: nomeC(v), m: 'Manutenzioni' }, pagina, (k) => vai(k, { p: k === 'v' ? p : p === 'sempre' ? p : p.slice(0, 4) })), f = V.carbDi(v), tutte = spese(v), qui = (x) => vai(x ? eCarb(x) ? 'c' : 'm' : pagina, !x || V.nel(x.d, p) ? { ...stato, p, ...(x && stato.q && stato.q !== x.t ? { q: 'tutte' } : {}) } : { p: 'sempre' }); schede.classList.add('sezioni');
  const nuovaM = () => paginaSpesa(null, v, qui), nuovoC = () => paginaSpesa(null, v, qui, 'c');
  if (pagina === 'r') {
    const r = riassunto(v, p), vero = V.consumoVero(G.spese, v.id, f), a = autonomia(v), stim = r.viaggi.reduce((s, x) => { const c = costoViaggio(x); return s + c.e - c.ped; }, 0), male = Object.keys(V.dubbi(tutte)).length;
    const celle = [r.alKm ? dato(soldi(r.alKm), 'al km, contando le spese segnate') : null, v.c || vero ? dato(`${dec(vero?.l100 ?? V.media(v))} ${V.unita(f)}`, vero ? 'ogni 100 km, dai rifornimenti' : 'ogni 100 km, stimati') : null, a ? dato(`${intero(Math.round(a.km / 10) * 10)} km`, 'autonomia stimata') : null].filter(Boolean);
    finestra(v.nome, schede, scegliPeriodo(periodi(tutte.map((x) => x.d)), p, (k) => vai('r', { p: k })), el('div', { className: 'somma' }, el('b', { textContent: soldi(r.tot) }), el('small', { textContent: `spesi ${nelTempo(p)}` })), treVoci(v, r, (k) => vai(k, { p })), el('div', { className: 'azioni meta' }, mini('+ Manutenzione', nuovaM, true), mini(V.elettrica(v) ? '+ Ricarica' : '+ Rifornimento', nuovoC, true)), ...(celle.length ? [el('div', { className: 'celle' }, ...celle)] : []), ...propostaVero(v, vero, () => vai('r', { p })),
      ...(stim > .005 ? [nota(`I viaggi fatti con PartiOra: ${chilometri(r.viaggi.reduce((s, x) => s + x.k, 0))}, circa ${soldi(stim)} di ${V.nomeCarb(f)} stimati. Non li sommo a quello che hai pagato davvero.`)] : []), ...(r.senza ? [nota(uso(r.senza, 'spesa non ha', 'spese non hanno') + ' l’importo: non entra' + (r.senza === 1 ? '' : 'no') + ' nel totale.')] : []), ...(male ? [nota(uso(male, 'riga ha chilometri che non tornano', 'righe hanno chilometri che non tornano') + ' con le date: non uso quei numeri nei calcoli.')] : []), ...(v.c ? [] : [nota('Manca il consumo: senza non posso stimare quanto spendi in viaggio.', 'nota evidenza')]), link('Dati dell’auto', () => paginaDati(v)));
    return;
  }
  if (pagina === 'v') {
    const miei = viaggiDi(v), modo = stato.m ?? 't', l = miei.filter((x) => nelPeriodo(x, p)), c = new Map(l.map((x) => [x.id, costoViaggio(x)])), e = l.reduce((s, x) => s + c.get(x.id).e, 0), ped = l.reduce((s, x) => s + c.get(x.id).ped, 0), k = l.reduce((s, x) => s + x.k, 0), gruppi = V.tratte(l, (x) => c.get(x.id).e), quante = stato.n ?? 25, segnati = V.riepilogo(G.spese, v.id, p, 0).km;
    const riga = (t, sotto, g, s2, fai) => el(fai ? 'button' : 'div', { ...(fai ? { type: 'button', onclick: fai } : {}), className: 'spesa' }, el('span', {}, el('b', { textContent: t }), el('small', { textContent: sotto })), el('span', {}, el('b', { textContent: g }), el('small', { textContent: s2 }))), euro = (x) => v.c ? soldi(x) : '';
    finestra(v.nome, schede, scegliPeriodo(periodi([...miei.map((x) => V.giorno(x.i * 1000)), ...tutte.map((x) => x.d)], true), p, (q) => vai('v', { p: q, m: modo })), ...(segnati ? [el('div', { className: 'somma' }, el('b', { textContent: `${intero(segnati)} km` }), el('small', { textContent: `sul contachilometri, ${nelTempo(p)}` }))] : []), h3('Viaggi fatti con PartiOra'), el('div', { className: 'celle' }, dato(chilometri(k), 'in ' + uso(l.length, 'viaggio', 'viaggi')), dato(v.c ? soldi(e) : '–', `di ${V.nomeCarb(f)}${ped ? ' e pedaggi' : ''}, stimati`)), ...(l.length ? [tab({ t: 'Per tratta', u: 'Uno per uno' }, modo, (q) => vai('v', { p, m: q })), ...(modo === 't' ? gruppi.slice(0, quante).map((g) => riga(g.nomi[0] === g.nomi[1] ? g.nomi[0] : g.nomi.join(' – '), uso(g.n, 'viaggio', 'viaggi') + (v.c && g.n > 1 ? `, ${soldi(g.e / g.n)} l’uno` : ''), euro(g.e), chilometri(g.km))) : l.slice(0, quante).map((x) => riga(A.tratta(x), A.quando(x.i) + ', ' + A.tempo(x.s), euro(c.get(x.id).e), chilometri(x.k), () => A.guardaViaggio(x)))), ...((modo === 't' ? gruppi.length : l.length) > quante ? [mini('Mostra altri', () => vai('v', { p, m: modo, n: quante + 50 }))] : [])] : [nota('Nessun viaggio in questo periodo.')]), nota('Sono i viaggi che PartiOra ricorda, dal chilometro in su. Il costo è una stima: quello che hai pagato davvero è in ' + nomeC(v) + '.'));
    return;
  }
  // carburante, oppure manutenzioni: il tasto per aggiungere sta in alto, poi tutti gli anni in fila con il loro totale
  const c = pagina === 'c', mie = V.ordina(tutte).filter((x) => eCarb(x) === c), tipi = c ? [] : ORDINE.filter((k) => mie.some((x) => x.t === k)), q = tipi.includes(stato.q) ? stato.q : 'tutte', l = mie.filter((x) => V.nel(x.d, p) && (q === 'tutte' || x.t === q)), altre = l.length ? 0 : mie.length, male = V.dubbi(tutte), quante = stato.n ?? 40, vero = c ? V.consumoVero(G.spese, v.id, f) : null, anni = {}; for (const x of l) anni[x.d.slice(0, 4)] = (anni[x.d.slice(0, 4)] ?? 0) + (x.e || 0);
  const riga = (x) => el('button', { type: 'button', className: 'spesa', onclick: () => paginaSpesa(x, v, qui) }, el('span', {}, el('b', { textContent: titoloSpesa(x) }), el('small', { className: male[x.id] ? 'dubbio' : '', textContent: [dataLunga(x.d), x.dove, x.km ? `${intero(x.km)} km${male[x.id] ? ', da controllare' : ''}` : ''].filter(Boolean).join(', ') })), el('span', {}, el('b', { textContent: x.e > 0 ? soldi(x.e) : 'senza importo' }))); let anno = p === 'sempre' ? '' : p;
  const righe = l.slice(0, quante).flatMap((x) => { const y = x.d.slice(0, 4), nuovo = y !== anno && p === 'sempre'; anno = y; return [...(nuovo ? [el('h3', { className: 'anno' }, el('span', { textContent: y }), el('span', { textContent: soldi(anni[y]) }))] : []), riga(x)]; }), periodo = scegliPeriodo(periodi(mie.map((x) => x.d)), p, (k) => vai(pagina, { p: k, q }));
  finestra(v.nome, schede, grande(c ? V.elettrica(v) ? 'Aggiungi una ricarica' : 'Aggiungi un rifornimento' : 'Aggiungi una manutenzione', c ? nuovoC : nuovaM), ...(c ? [] : [nota('Tagliandi, riparazioni, gomme, revisione, bollo e assicurazione.')]), tipi.length > 1 ? fila(periodo, scelta('Mostra', { tutte: 'Tutte', ...Object.fromEntries(tipi.map((k) => [k, V.TIPI[k]])) }, q, (k) => vai(pagina, { p, q: k }))) : periodo,
    el('div', { className: 'celle' }, dato(soldi(somma(l)), c ? 'in ' + quanteC(v, l.length) : 'in ' + uso(l.length, 'voce', 'voci')), ...(vero ? [dato(`${dec(vero.l100)} ${V.unita(f)}`, 'ogni 100 km, dai rifornimenti')] : [])), ...righe, ...(l.length > quante ? [mini('Mostra altre', () => vai(pagina, { p, q, n: quante + 80 }))] : []), ...(l.length ? [] : [nota(`${c ? V.elettrica(v) ? 'Nessuna ricarica' : 'Nessun rifornimento' : 'Nessuna manutenzione'} ${p === 'sempre' ? 'ancora' : nelTempo(p)}.`), ...(altre ? [el('div', { className: 'azioni' }, mini(`Mostra tutti gli anni (${intero(altre)})`, () => vai(pagina)))] : [])]), nota('Tocca una riga per correggerla o cancellarla. Le spese restano su questo telefono. Se entri con Google, una copia va nel tuo Drive, come per i preferiti.'));
}
const ORDINE = ['t', 'r', 'g', 'v', 'b', 'a', 'x'];
const titoloSpesa = (x) => x.t === 'c' ? [maiuscola(V.nomeCarb(x.f ?? 0)) + (x.l ? `, ${quanti(x.l, x.f)}` : ''), x.pieno ? 'pieno' : ''].filter(Boolean).join(', ') : x.n && x.t !== 'b' ? x.n : V.TIPI[x.t];
/** Quando i rifornimenti dicono un consumo diverso da quello in uso lo si propone, senza cambiarlo da soli. */
function propostaVero(v, vero, dopo, sempre = false) {
  if (!vero) return []; const mio = V.media(v), diverso = !v.c || Math.abs(vero.l100 - mio) / mio > .04; if (!diverso || !sempre && v.no === Math.round(vero.l100 * 10)) return []; const f = V.carbDi(v), x = dec(vero.l100), chiudi = (d) => { const i = G.veicoli.findIndex((y) => y.id === v.id); G.veicoli[i] = { ...v, ...d, m: Date.now() }; salva(); A.rifaiFoglio(); dopo(); };
  return [el('div', { className: 'proposta' }, el('b', { textContent: `I tuoi rifornimenti dicono ${x} ${V.unita(f)} ogni 100 km` }), el('small', { textContent: `Calcolati su ${intero(vero.km)} km.${v.c ? ` Adesso uso ${dec(mio)}${v.uff ? `, l’archivio ufficiale dice ${dec(v.uff)}` : ''}.` : ''}` }), el('div', { className: 'azioni' }, mini(`Usa ${x}`, () => chiudi({ c: V.riporta(v.c ?? [1.25, .85, 1], vero.l100), mio: 1 }), true), ...(v.c ? [mini(`Tieni ${dec(mio)}`, () => chiudi({ no: Math.round(vero.l100 * 10) }))] : [])))];
}
/** Una spesa nuova o da correggere; per il carburante anche prezzo, litri e pieno. */
export function paginaSpesa(x, v, torna = null, tipo = 't') {
  const s = x ? { ...x } : { id: nuovoId(), v: v.id, t: tipo, d: V.giorno() }, f0 = V.carbDi(v), corpo = el('div', { className: 'dati' }); let importo = testoVirgola(s.e, s.e % 1 ? 2 : 0), prezzoL = s.p ? dec(s.p, 3) : '', kmT = s.km ? String(s.km) : ''; if (x?.t === 'c' && !s.p && s.l && s.e) prezzoL = dec(s.e / s.l, 3); if (!x && tipo === 'c') { const q = prezzo(v); if (q) prezzoL = dec(q.p, 3); } const dopo = torna ?? (() => paginaVeicolo(v, eCarb(s) ? 'c' : 'm'));
  const conti = () => { const e = V.numero(importo), p = V.numero(prezzoL, true); return { e, p, l: e > 0 && p > 0 ? Math.round(e / p * 100) / 100 : null, km: V.numero(kmT) }; };
  const disegna = () => {
    const c = s.t === 'c', f = s.f ?? f0, litri = el('p', { className: 'litri' }), vero = el('p', { className: 'vero' }), aggiorna = () => { if (!c) return; const k = conti(); litri.textContent = k.l ? `${quanti(k.l, f)} di ${V.nomeCarb(f)}` : s.l && k.e === s.e ? `${quanti(s.l, f)} di ${V.nomeCarb(f)}` : `Scrivi spesa e prezzo, i ${V.unita(f)} li calcolo io`; const prova = [...G.spese.filter((y) => y.id !== s.id), { ...s, f, d: giorno.i.value || s.d, e: k.e, p: k.p, l: k.l ?? s.l, km: k.km, pieno: pieno.i.checked ? 1 : 0 }], q = pieno.i.checked && k.km ? V.consumoVero(prova, v.id, f0) : null; vero.hidden = q?.da !== 'pieni'; vero.textContent = q ? `Contando ${intero(q.km)} km da un pieno all’altro: consumo vero ${dec(q.l100)} ${V.unita(f)} ogni 100 km.` : ''; };
    const eur = campo(c ? 'Quanto hai speso' : 'Quanto hai pagato', importo, { un: '€', max: 9, cambia: (t) => { importo = t; aggiorna(); } }), pr = campo(f === 4 ? 'Prezzo al kWh' : f === 3 ? 'Prezzo al kg' : 'Prezzo al litro', prezzoL, { un: '€', max: 6, cambia: (t) => { prezzoL = t; aggiorna(); } }), giorno = giornoCampo('Data', s.d); giorno.i.onchange = () => { s.d = giorno.i.value || s.d; aggiorna(); };
    const pieno = spunta(f === 4 ? 'Ho caricato la batteria fino in cima' : 'Ho riempito il serbatoio', !!s.pieno, (si) => { s.pieno = si ? 1 : 0; aggiorna(); }), chil = campo('Chilometri segnati dal veicolo, se vuoi', kmT, { un: 'km', tipo: 'numeric', max: 9, cambia: (t) => { kmT = t; aggiorna(); } }), n = campo('Descrizione, se vuoi', s.n ?? '', { tipo: 'text', max: 300, placeholder: 'Per esempio olio e filtri', cambia: (t) => { s.n = t; } }), dove = campo('Dove, se vuoi', s.dove ?? '', { tipo: 'text', max: 80, cambia: (t) => { s.dove = t; } }), doppio = V.pompa(v.al) === 2 || V.pompa(v.al) === 3;
    corpo.replaceChildren(...(c ? x ? [el('p', { className: 'nota', style: 'margin-top:-6px', textContent: [dataLunga(s.d), s.dove].filter(Boolean).join(', ') })] : [] : [scelta('Che cosa', Object.fromEntries(ORDINE.map((k) => [k, V.TIPI[k]])), s.t, (k) => { s.t = k; })]), ...(c && doppio ? [tab({ [V.pompa(v.al)]: maiuscola(V.nomeCarb(V.pompa(v.al))), 0: 'Benzina' }, String(f), (k) => { s.f = +k; prezzoL = ''; const q = prezzo(v, +k); if (q) prezzoL = dec(q.p, 3); disegna(); })] : []), ...(c ? [fila(eur, pr), litri, pieno, fila(chil, giorno), vero, dove] : [n, fila(eur, giorno), chil]), grande('Salva', fatto), ...(x ? [conferma(c ? 'Cancella questo rifornimento' : 'Cancella questa voce', 'Tocca di nuovo per cancellare', () => { G.spese = G.spese.map((y) => y.id === s.id ? { id: s.id, v: s.v, x: 1, m: Date.now() } : y); salva(); avviso('Cancellata'); dopo(); })] : [])); aggiorna();
  };
  const fatto = () => {
    const k = conti(), c = s.t === 'c'; if (importo.trim() && k.e == null || kmT.trim() && k.km == null || c && prezzoL.trim() && k.p == null) { avviso('Controlla i numeri: uno non si legge'); return; } if (!(k.e > 0) && !(x && !x.e)) { avviso('Scrivi l’importo'); return; } if (k.e > 1e6 || k.km > 3e6) { avviso('Controlla i numeri: uno è troppo grande'); return; }
    const o = { id: s.id, v: s.v, t: s.t, d: s.d, ...(s.h && V.giorno(s.h * 1000) === s.d ? { h: s.h } : {}), e: k.e || null, ...(k.km ? { km: Math.round(k.km) } : {}), ...(s.n?.trim() ? { n: s.n.trim() } : {}), ...(s.dove?.trim() ? { dove: s.dove.trim() } : {}), ...(c ? { f: s.f ?? f0, ...(k.p ? { p: k.p } : {}), ...(k.l ?? s.l ? { l: k.l ?? s.l } : {}), ...(s.pieno ? { pieno: 1 } : {}) } : {}), m: Date.now() };
    const i = G.spese.findIndex((y) => y.id === o.id); if (i < 0) G.spese.push(o); else G.spese[i] = o; salva(); avviso(o.km && V.dubbi(spese(v))[o.id] ? 'Salvata. I chilometri non tornano con le altre date: controllali' : 'Salvata'); dopo(o);
  };
  disegna(); finestra(eCarb(s) ? V.elettrica(v) ? 'Ricarica' : 'Rifornimento' : x ? 'Correggi la manutenzione' : 'Aggiungi una manutenzione', corpo);
}

// --- caricare e salvare i dati ---
export function paginaImporta() {
  const file = el('input', { type: 'file', accept: '.json,application/json', hidden: true, onchange: async () => { const f = file.files[0]; file.value = ''; if (!f) return; try { quali(f.name, V.leggi(await f.text())); } catch (e) { avviso(e.message); } } });
  finestra('Importa dati', nota('Scegli il file dei tuoi veicoli: quello di iGarage, oppure uno salvato da PartiOra. Resta sul telefono, non passa dal sito.'), grande('Scegli il file', () => file.click()), file); archivio().catch(() => {});
}
function quali(nomeFile, letto) {
  if (!letto.veicoli.length) { avviso('Nel file non ci sono veicoli'); return; } const miei = veicoli(), ho = new Map(G.spese.filter((s) => !s.x).map((s) => [s.id, s.v])), parole = (t) => t.toLowerCase().split(/[^a-z0-9]+/).filter((w) => w.length > 2);
  const l = letto.veicoli.map((x) => { const gia = x.spese.map((s) => ho.get(s.id)).find((id) => id && veicolo(id)), uguale = veicolo(x.v.id), simile = miei.find((v) => V.pompa(v.al) === V.pompa(x.v.al) && (!v.anno || !x.v.anno || Math.abs(v.anno - x.v.anno) < 2) && parole(x.v.nome).some((w) => parole(v.nome).includes(w) && !/^\d+$/.test(w))); return { ...x, si: letto.veicoli.length === 1, dove: gia ?? uguale?.id ?? simile?.id ?? (x.v.moto ? 'moto' : 'auto') }; });
  const n = (x) => [uso(x.spese.filter((s) => s.t !== 'c').length, 'spesa', 'spese'), uso(x.spese.filter((s) => s.t === 'c').length, 'rifornimento', 'rifornimenti'), x.viaggi.length ? uso(x.viaggi.length, 'viaggio', 'viaggi') : ''].filter((t) => t && !t.startsWith('0 ')).join(', ') || 'nessuna spesa';
  finestra('Importa dati', el('p', { className: 'file', textContent: nomeFile }), h3('Quali veicoli vuoi importare?'), ...l.map((x) => { const s = scelta('', { auto: 'Auto', moto: 'Moto', ...Object.fromEntries(miei.map((v) => [v.id, 'Unisci a ' + v.nome])) }, x.dove, (k) => { x.dove = k; }); s.i.ariaLabel = 'Come importare ' + x.v.nome; return el('div', { className: 'importa' }, el('label', {}, el('input', { type: 'checkbox', checked: x.si, onchange: (e) => { x.si = e.target.checked; } }), el('span', {}, el('b', { textContent: x.v.nome }), el('small', { textContent: [x.v.anno, nomeAl(x.v)].filter(Boolean).join(', ') }), el('small', { textContent: n(x) }))), s); }),
    nota('Se importi di nuovo lo stesso file aggiungo solo le righe nuove, senza doppioni. Le foto non passano.'), grande('Avanti', () => { const s = l.filter((x) => x.si); if (!s.length) { avviso('Scegli almeno un veicolo'); return; } daGuardare(s); }), link('Scegli un altro file', () => paginaImporta()));
}
/** I chilometri che non tornano si possono correggere prima di importare. */
function daGuardare(l) {
  const dubbie = l.flatMap((x) => { const d = V.dubbi(x.spese); return x.spese.filter((s) => d[s.id]).map((s) => ({ s, x, ...d[s.id] })); }), senza = l.reduce((n, x) => n + x.spese.filter((s) => !(s.e > 0)).length, 0); if (!dubbie.length) { metti(l); return; } const NUM = ['', 'Una riga', 'Due righe', 'Tre righe', 'Quattro righe', 'Cinque righe', 'Sei righe', 'Sette righe', 'Otto righe', 'Nove righe', 'Dieci righe'];
  finestra(`${NUM[dubbie.length] ?? dubbie.length + ' righe'} da guardare`, nota('Questi chilometri non tornano con le date vicine. Se sai quelli giusti, correggili.'), ...dubbie.map(({ s, x, prima, dopo }) => { const c = campo('Chilometri', String(s.km), { un: 'km', tipo: 'numeric', max: 9, cambia: (t) => { const n = V.numero(t); if (n > 0) s.km = Math.round(n); else delete s.km; const male = !!s.km && !!V.dubbi(x.spese)[s.id]; av.hidden = !male; } }), av = el('small', { className: 'dubbio', textContent: 'Se resta così lo tengo, ma non lo uso nei calcoli.' }); return el('div', { className: 'mio' }, el('b', { textContent: `${s.t === 'c' ? 'Rifornimento' : (s.n ?? V.TIPI[s.t]).slice(0, 60)}, ${dataLunga(s.d)}` }), el('small', { textContent: `${l.length > 1 ? x.v.nome + '. ' : ''}Nel file c’è ${intero(s.km)}.${prima ? ` Prima ${prima === 1 ? 'era' : 'erano'} ${intero(prima)}${dopo ? `, dopo ${intero(dopo)}` : ''}.` : dopo ? ` Dopo erano ${intero(dopo)}.` : ''}` }), c, av); }),
    ...(senza ? [nota(uso(senza, 'riga non ha', 'righe non hanno') + ' l’importo: le importo lo stesso, ma non entrano nella spesa.')] : []), grande('Importa', () => metti(l)));
}
async function metti(l) {
  const j = await Promise.race([archivio().catch(() => null), new Promise((r) => setTimeout(r, 4000, null))]), r = V.importa(G, l.map((x) => { const nuovo = x.dove === 'auto' || x.dove === 'moto', v = { ...x.v, ...(nuovo ? { moto: x.dove === 'moto' ? 1 : 0 } : {}) }, u = nuovo && !v.c && j ? V.ufficiale(j, v) : null; return { v: u ? { ...v, c: u.c, uff: u.uff } : v, spese: x.spese, meta: nuovo ? null : x.dove }; })); G = r.g; const via = l.reduce((n, x) => n + storico.riprendi(x.viaggi.map((y) => { if (Array.isArray(y.costo)) G.costi[y.id] ??= [x.dove === 'auto' || x.dove === 'moto' ? x.v.id : x.dove, ...y.costo]; return y; })), 0);
  const id = (x) => x.dove === 'auto' || x.dove === 'moto' ? x.v.id : x.dove, finiti = [...new Set(l.map(id))].map(veicolo).filter(Boolean); // in uso ci va quello con la spesa più recente
  for (const moto of [0, 1]) if (!inUso(moto ? 'moto' : 'auto')) { const c = finiti.filter((v) => !!v.moto === !!moto).sort((a, b) => (V.ordina(spese(a))[0]?.d ?? '') < (V.ordina(spese(b))[0]?.d ?? '') ? 1 : -1)[0]; if (c) usa(c, false); } salva(); segueCarburante(); A.rifaiFoglio(); importati(l, finiti, r, via);
}
function importati(l, finiti, r, via) {
  const rivedi = () => importati(l, finiti.map((v) => veicolo(v.id)).filter(Boolean), r, via);
  finestra('Importati', ...finiti.flatMap((v) => { const s = l.filter((x) => (x.dove === 'auto' || x.dove === 'moto' ? x.v.id : x.dove) === v.id).flatMap((x) => x.spese), c = s.filter((x) => x.t === 'c'), m = s.filter((x) => x.t !== 'c'), somma = (q) => q.reduce((t, x) => t + (x.e || 0), 0), vero = V.consumoVero(G.spese, v.id, V.carbDi(v));
    return [el('div', { className: 'mio' }, el('b', { textContent: v.nome }), el('small', { textContent: [m.length ? uso(m.length, 'spesa', 'spese') : '', c.length ? uso(c.length, 'rifornimento', 'rifornimenti') : ''].filter(Boolean).join(' e ') || 'nessuna spesa' })), ...(s.length ? [el('div', { className: 'celle' }, ...(c.length ? [dato(soldi(somma(c)), 'di ' + V.nomeCarb(V.carbDi(v)))] : []), ...(m.length ? [dato(soldi(somma(m)), 'di manutenzione e altre spese')] : []))] : []), ...propostaVero(v, vero, rivedi, true), ...(v.c || vero ? [] : [el('div', { className: 'azioni' }, mini('Scrivi il suo consumo', () => paginaDati(v)))])]; }),
    nota([`Righe nuove: ${intero(r.nuove)}.`, r.gia ? `C’erano già: ${intero(r.gia)}.` : '', via ? `Viaggi ritrovati: ${intero(via)}.` : ''].filter(Boolean).join(' ')), nota('I dati sono in questo telefono. Se sei entrato con Google, una copia va nel tuo Drive e li ritrovi sugli altri telefoni.'), grande('Vedi le spese', () => finiti.length === 1 ? paginaVeicolo(finiti[0]) : paginaVeicoli()));
}
let pronto = null;
export function paginaSalva() {
  const l = veicoli(); if (!l.length) { avviso('Non ci sono ancora veicoli da salvare'); return; } const o = { vid: '', spese: true, carb: true, viaggi: false }, nome = `PartiOra-veicoli-${V.giorno()}.json`, togli = () => { pronto = null; vai.textContent = 'Salva il file'; };
  const vai = grande('Salva il file', async () => { try {
    if (!pronto) { const v = o.viaggi ? storico.viaggi.map((x) => ({ x, c: costoViaggio(x) })).filter((y) => y.c).map(({ x: { u, ...x }, c }) => ({ ...x, v: c.v.id, ...(G.costi[x.id]?.length > 1 ? { costo: G.costi[x.id].slice(1) } : {}) })) : null; pronto = new File([V.esporta(G, { vid: o.vid || null, spese: o.spese, carb: o.carb, viaggi: v })], nome, { type: 'application/json' }); }
    await A.consegna(pronto); pronto = null; avviso('File pronto'); } catch (x) { if (x.name === 'NotAllowedError') vai.textContent = 'Tocca di nuovo per salvare il file'; else { pronto = null; if (x.name !== 'AbortError') avviso(x.message); } } }); pronto = null;
  finestra('Salva dati', scelta('Di quale veicolo', { '': 'Tutti i veicoli', ...Object.fromEntries(l.map((v) => [v.id, v.nome])) }, '', (k) => { o.vid = k; togli(); }), spunta('Manutenzioni, bollo e altre spese', true, (si) => { o.spese = si; togli(); }), spunta('Rifornimenti', true, (si) => { o.carb = si; togli(); }), spunta('Viaggi', false, (si) => { o.viaggi = si; via.hidden = !si; togli(); }), el('p', { className: 'file', textContent: nome }), nota('È un file JSON. Lo puoi reimportare qui o su un altro telefono, con lo stesso pulsante Importa dati.'), vai); const via = nota('Nei viaggi c’è dove sei andato, casa compresa: conserva il file con cura.', 'nota evidenza'); via.hidden = true; vai.before(via);
}

// --- fermi a un distributore ---
const F = { p: null, t: 0, staz: null, chiesto: '', aspetta: null, ultimo: null };
const chiave = (b) => b.p.map((x) => x.toFixed(4)).join(), ripensa = () => A.leggi('senzaChiedere', {});
/** Il distributore dove ci si è fermati; quelli di chi abita accanto o di chi ha già detto due volte no non contano. */
function distributore(p) { const b = strada.vicini(strada.dati.benzinai, p, 170, 6).find((x) => dist(x.p, p) <= (x.autostrada ? 160 : 60)); return !b || (ripensa()[chiave(b)] ?? 0) >= 2 || A.casa().some((q) => dist(q, p) < 70) ? null : b; }
const chiede = () => { const v = inUso(); return v && !V.elettrica(v) && v.chiedi !== 0 ? v : null; }, pannello = () => $('#pieno');
/** Ogni posizione vera. Da fermi si guarda se c'è un distributore; quando si riparte la domanda sparisce e torna alla fine del viaggio. */
export function posizione(p, v, acc) {
  const t = Date.now(); if (acc > 60) return; F.ultimo = { p, t, v }; if (!chiede() || !strada.dati.benzinai.length) return;
  if (v > 2.5 || F.p && dist(F.p, p) > 70) { if (!pannello().hidden && F.staz) { F.aspetta = { b: F.staz, t: F.t }; pannello().hidden = true; } F.p = null; F.staz = null; if (v > 2.5) return; }
  if (v < 1.2 && !F.p) { F.p = p; F.t = t; } if (!F.p) return; const fermo = (t - F.t) / 1000;
  if (!F.staz && fermo >= 20 && A.D.open === false) { const b = distributore(p), attesa = A.tappaQui(p) ? 20 : A.inStrada(p) ? 120 : 40; if (b && fermo >= attesa && F.chiesto !== chiave(b) + Math.floor(F.t / 18e5)) { F.staz = b; F.chiesto = chiave(b) + Math.floor(F.t / 18e5); F.aspetta = null; domanda(b, F.t); return; } }
  if (F.aspetta && !A.guida && fermo >= 8 && pannello().hidden && !A.D.open) dopo();
}
function dopo() { const a = F.aspetta; F.aspetta = null; A.scrivi('sostaBenzina', null); if (a && Date.now() - a.t < 12 * 36e5 && chiede()) domanda(a.b, a.t, true); }
/** La pagina non si vede più: ci si ricorda dov'era, perché su iPhone a schermo spento la pagina dorme. */
function nascosta() {
  if (document.hidden) { const u = F.ultimo; if (!A.demo && u && Date.now() - u.t < 60000 && u.v < 2.5 && chiede()) { const b = distributore(u.p); if (b && F.chiesto !== chiave(b) + Math.floor((F.t || u.t) / 18e5)) A.scrivi('sostaBenzina', { b: { p: b.p, nome: b.nome, prezzi: b.prezzi, autostrada: b.autostrada }, t: F.t || u.t, via: Date.now() }); } return; }
  const a = A.leggi('sostaBenzina', null); if (!a) return; A.scrivi('sostaBenzina', null); if (Date.now() - a.via < 90000 || Date.now() - a.t > 12 * 36e5 || !pannello().hidden) return; F.chiesto = chiave(a.b) + Math.floor(a.t / 18e5); F.aspetta = a;
}
/** La domanda in fondo allo schermo: quanto hai messo? */
export function domanda(b, t, tardi = false) {
  const v = chiede() ?? inUso(); if (!v) return; const n = pannello(), doppio = [2, 3].includes(V.pompa(v.al)); let f = V.pompa(v.al), taglio = 0, altro = '', pieno = false, testoP = '';
  const val = (k) => Math.abs(b.prezzi?.[k] ?? 0) / 1000, luogo = [b.nome, diario.nomeComune(b.p)].filter(Boolean).join(', '), chiudi = () => { n.hidden = true; F.staz = null; }, prendi = () => { testoP = val(f) ? dec(val(f), 3) : ''; }; prendi();
  const salvaB = grande('', () => { const k = conti(); if (!(k.e > 0)) return; const d = V.giorno(t), o = { id: nuovoId(), v: v.id, t: 'c', f, d, h: Math.round(t / 1000), e: k.e, ...(k.p ? { p: k.p, l: Math.round(k.e / k.p * 100) / 100 } : {}), ...(pieno ? { pieno: 1 } : {}), dove: luogo, m: Date.now() }; G.spese.push(o); salva(); chiudi(); const m = { ...ripensa() }; if (m[chiave(b)]) { delete m[chiave(b)]; A.scrivi('senzaChiedere', m); } avviso(`Salvato: ${soldi(o.e)} di ${V.nomeCarb(f)}`); });
  const conti = () => ({ e: altro.trim() ? V.numero(altro) : taglio, p: V.numero(testoP, true) }), aggiorna = () => { const k = conti(), l = k.e > 0 && k.p > 0 ? k.e / k.p : 0; salvaB.disabled = !(k.e > 0) || k.e > 1000 || !!testoP.trim() && !(k.p > .2 && k.p < 6); salvaB.textContent = salvaB.disabled ? 'Scegli l’importo' : l ? `Salva, ${quanti(l, f)}` : `Salva ${soldi(k.e)}`; };
  const disegna = () => {
    const tagli = el('div', { className: 'tagli' }, ...[20, 30, 50, 60].map((x) => { const q = el('button', { type: 'button', textContent: x + ' €', onclick: () => { taglio = x; altro = ''; a.i.value = ''; for (const y of tagli.children) y.ariaPressed = y === q; aggiorna(); } }); q.ariaPressed = taglio === x; return q; })), a = campo('Altro importo', altro, { un: '€', max: 7, cambia: (x) => { altro = x; for (const y of tagli.children) y.ariaPressed = !x && y.textContent === taglio + ' €'; aggiorna(); } }), p = campo(f === 3 ? 'Prezzo al kg' : 'Prezzo al litro', testoP, { un: '€', max: 6, cambia: (x) => { testoP = x; aggiorna(); } }), nomi = [f, ...(doppio ? [f === 0 ? V.pompa(v.al) : 0] : [])].filter(val).map((k) => `${V.nomeCarb(k)} a ${prezzoTxt(val(k))}`);
    n.replaceChildren(el('h2', { textContent: tardi ? 'Hai fatto benzina?' : 'Quanto hai messo?' }), el('p', { className: 'nota', style: 'margin-top:2px', textContent: `${tardi ? `Alle ${new Date(t).toLocaleTimeString('it-IT', { hour: 'numeric', minute: '2-digit' })} ti sei fermato da ${luogo}` : luogo}.${nomi.length ? ' ' + maiuscola(nomi.join(', ')) : ''}` }), ...(doppio ? [tab({ [V.pompa(v.al)]: maiuscola(V.nomeCarb(V.pompa(v.al))), 0: 'Benzina' }, String(f), (k) => { f = +k; prendi(); disegna(); })] : []), tagli, fila(a, p), spunta('Ho riempito il serbatoio', pieno, (si) => { pieno = si; }), el('div', { className: 'riga' }, salvaB, el('button', { type: 'button', className: 'grande', textContent: 'No', onclick: () => { const m = { ...ripensa() }, k = chiave(b); m[k] = (m[k] ?? 0) + 1; A.scrivi('senzaChiedere', m); chiudi(); if (m[k] === 2) avviso('Va bene: qui non te lo chiedo più'); } }))); aggiorna();
  };
  disegna(); n.hidden = false; n.scrollTop = 0;
}

/** Quello che finisce nel file “I miei dati”. */
export const tutto = () => G;
export function avvia(app) {
  A = app; ({ $, el, S, finestra, avviso, tab } = app); const g = app.leggi('garage', null); if (g && typeof g === 'object') G = { ...V.vuoto(), ...g, costi: g.costi ?? {}, uso: g.uso ?? {} };
  const w = app.leggi('tratta', null); if (w?.i && w.conta) W = { ...w, conta: new V.Conta(w.conta) }; storico.contaCosto(chiudiViaggio); addEventListener('pagehide', () => { if (W) tieniW(); nascosta(); }); document.addEventListener('visibilitychange', () => { if (document.hidden && W) tieniW(); nascosta(); });
  nascosta(); segueCarburante(); mostraSpesi();
}
