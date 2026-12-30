// Negozi e attività di tutta Italia dall'archivio libero Overture Maps, divisi in zone piccole (tools/attivita.py).
// Il dispositivo scarica le zone vicine e quelle del comune scritto, le conserva e cerca da solo: quello che si scrive non esce da qui.
import { dist, parole } from './nucleo.js';
const SEDE = 'https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/attivita/', DEPOSITO = 'partiora-attivita', SETTIMANA = 7 * 864e5, MASSIMO = 100000, RAGGIO = 40000;
export const possibile = () => typeof DecompressionStream !== 'undefined';
let indice = null, attesa = null, riprova = 0; const zone = new Map(); // zone in memoria: nome -> foglio
const mazzo = () => caches.open(DEPOSITO), leggi = async (n) => { try { return await (await mazzo()).match('/attivita/' + n); } catch { return null; } }, scrivi = async (n, r) => { try { await (await mazzo()).put('/attivita/' + n, r); } catch { /* memoria piena o non permessa: si usa solo adesso */ } };
const inRete = () => navigator.onLine !== false;

/** L'elenco delle zone e dei comuni: si rinnova ogni settimana, senza rete vale quello salvato. */
async function elenco() {
  if (indice && (Date.now() - indice.preso < SETTIMANA || Date.now() < riprova)) return indice;
  return attesa ??= (async () => {
    try {
      const c = await leggi('indice.json'), v = c ? await c.json() : null; if (v) { v.preso = +c.headers.get('x-preso'); prepara(v); if (Date.now() - v.preso < SETTIMANA) return indice; }
      if (!inRete()) return indice; riprova = Date.now() + 6e5; const x = await fetch(SEDE + 'indice.json', { signal: AbortSignal.timeout(20000) }); if (!x.ok) return indice;
      const t = await x.text(), j = JSON.parse(t); j.preso = Date.now(); await scrivi('indice.json', new Response(t, { headers: { 'x-preso': String(j.preso) } })); prepara(j);
    } catch (e) { console.warn('attività', e); } finally { attesa = null; }
    return indice;
  })();
}
function prepara(j) { j.per = new Map(); j.comuni = j.comuni.map(([nome, sigla, la, lo, n]) => ({ nome, sigla, p: [lo, la], n, k: parole(nome).join(' ') })); if (indice && indice.data !== j.data) zone.clear(); indice = j; }

const lontana = (z, p) => { const [, s, w, l] = z; return dist(p, [Math.max(w, Math.min(w + l, p[0])), Math.max(s, Math.min(s + l, p[1]))]); };
/** Le zone intorno a un punto, dalla più vicina, finché bastano. */
const intorno = (p, raggio, quante) => { let n = 0; return indice.zone.map((z) => [lontana(z, p), z]).filter((x) => x[0] < raggio).sort((a, b) => a[0] - b[0]).filter((x) => (n += x[1][4]) - x[1][4] < quante).map((x) => x[1]); };

async function apri(z) {
  const [nome] = z; if (zone.has(nome)) return false; let r = await leggi(nome), b = null;
  if (!r || r.headers.get('x-data') !== indice.data) { // la copia vecchia vale solo se la nuova non arriva
    if (inRete()) try { const x = await fetch(SEDE + nome + '.gz', { signal: AbortSignal.timeout(20000) }); if (x.ok) { b = await x.arrayBuffer(); scrivi(nome, new Response(b, { headers: { 'x-data': indice.data } })); } } catch { /* si usa la copia */ }
    if (!b && !r) return false;
  }
  const t = await new Response(new Response(b ?? await r.arrayBuffer()).body.pipeThrough(new DecompressionStream('gzip'))).text(), l = t.split('\n'), [, s, w] = l[0].split('|').map(Number), f = { s, w, comuni: l[1].split('|'), generi: l[2].split(';'), righe: l.slice(3) };
  f.nomi = f.righe.map((x) => ' ' + parole(x.slice(0, x.indexOf('\t'))).join(' ') + ' '); f.kc = f.comuni.map((c) => ' ' + parole(c).join(' ') + ' '); f.kg = f.generi.map((g) => ' ' + parole(g).join(' ') + ' '); zone.set(nome, f); return true;
}
async function apriTutte(l) { let nuove = false, k = 0; const fai = async () => { while (k < l.length) try { nuove = await apri(l[k++]) || nuove; } catch (e) { console.warn('attività', e); } }; await Promise.all(Array.from({ length: 5 }, fai)); return nuove; }

/** Il comune scritto insieme al nome, per esempio "calzature ariano". */
function comuneDetto(q, p) {
  if (!indice || q.length < 2) return null; let m = null;
  for (let i = 0; i < q.length; i++) for (let j = q.length; j > i; j--) {
    if (j - i === q.length) continue; const t = q.slice(i, j).join(' '); if (t.length < 4) continue;
    for (const c of indice.comuni) { if (!c.k.startsWith(t) || c.k.length > t.length && c.k[t.length] !== ' ' && j !== q.length) continue; const v = (c.k === t ? 6 : 0) + t.length + Math.log10(c.n + 1) * 2 - Math.log1p(dist(p, c.p) / 60000) * 3; if (!m || v > m.v) m = { v, c }; }
  }
  return m?.c ?? null;
}
const VUOTE = new Set(['di', 'del', 'della', 'dei', 'a', 'ad', 'al', 'in', 'il', 'la', 'e', 'da', 'negozio', 'negozi']);
const domanda = (t) => { const q = parole(t, false), u = q.filter((x) => !VUOTE.has(x)); return u.length ? u : q; };

/** Porta in memoria le zone che servono; vero se ne è arrivata qualcuna nuova. */
export async function porta(t, p) {
  if (!possibile() || !await elenco()) return false; const q = domanda(t), c = comuneDetto(q, p), l = [...(c ? intorno(c.p, 9000, 30000) : []), ...intorno(p, RAGGIO, MASSIMO)]; let nuove = false;
  if (c) nuove = await apriTutte(intorno(c.p, 9000, 30000)); nuove = await apriTutte([...new Set(l)]) || nuove;
  if (zone.size > 120) { const tieni = new Set(l.map((z) => z[0])); for (const k of zone.keys()) if (!tieni.has(k)) zone.delete(k); } return nuove;
}
/** Scarica in anticipo le attività intorno a sé, così si trovano anche senza rete. All'apertura si leggono solo le più vicine, le altre si mettono da parte: leggerle tutte rallenterebbe il telefono. */
export async function scalda(p, tutte = true) {
  try {
    if (tutte) return await porta('', p); if (!possibile() || !await elenco()) return; const pausa = () => new Promise((f) => setTimeout(f, 120)), vicine = intorno(p, 6000, 12000); for (const z of vicine) { await apri(z); await pausa(); }
    if (inRete()) for (const [n] of intorno(p, RAGGIO, MASSIMO)) if (!zone.has(n) && (await leggi(n))?.headers.get('x-data') !== indice.data) { const x = await fetch(SEDE + n + '.gz', { signal: AbortSignal.timeout(30000) }); if (x.ok) await scrivi(n, new Response(await x.arrayBuffer(), { headers: { 'x-data': indice.data } })); await pausa(); }
  } catch (e) { console.warn(e); }
}
// --- quelle che si vedono sulla mappa ---
const TIPI = { ristoranti: 'Ristorante;Ristorante di pesce;Ristorante giapponese;Ristorante cinese;Braceria', bar: 'Bar;Caffetteria;Pub;Birreria;Lounge bar;Cocktail bar', tabacchi: 'Tabaccheria;Bar tabacchi', negozi: 'Abbigliamento;Abbigliamento bambini;Abbigliamento donna;Abbigliamento firmato;Abbigliamento sportivo;Abbigliamento uomo;Abbigliamento usato;Abiti da sposa;Accessori moda;Alimentari;Apparecchi acustici;Articoli da regalo;Articoli per feste;Articoli per l\'infanzia;Articoli sportivi;Arredamento;Biancheria;Biciclette;Biologico;Boutique;Bricolage;Caccia e pesca;Caramelle;Cartoleria;Casalinghi;Colorificio;Dischi;Discount;Edicola;Elettrodomestici;Elettronica;Enoteca;Erboristeria;Ferramenta;Fioraio;Fiori e regali;Frutta e verdura;Fumetteria;Gelateria;Giocattoli;Gioielleria;Illuminazione;Intimo;Libreria;Macelleria;Materassi;Materiale elettrico;Mercatino dell\'usato;Mercato;Minimarket;Mobilificio;Negozio;Negozio di animali;Negozio di computer;Negozio di fotografia;Negozio di scarpe;Orologeria;Ottica;Panificio;Parafarmacia;Pasticceria;Pelletteria;Pescheria;Prodotti per capelli;Prodotti tipici;Profumeria;Ricambi auto;Salumeria;Sanitaria;Sigarette elettroniche;Souvenir;Strumenti musicali;Telefonia;Tessuti;Usato;Valigeria;Videogiochi;Vivaio' };
const TIPO = new Map(Object.entries(TIPI).flatMap(([k, l]) => l.split(';').map((x) => [x, k])));
/** Bar, tabacchi e negozi entro [raggio] metri: solo quelli con la posizione precisa, i più sicuri per primi. */
export function sullaMappa(c, raggio, quali, max = 260) {
  const o = []; for (const f of zone.values()) {
    f.punti ??= f.righe.flatMap((r, i) => { const d = r.split('\t'), k = TIPO.get(f.generi[+d[3]]?.split('|')[0]); return k && !d[6].endsWith('i') ? [[f.w + d[5] / 1e5, f.s + d[4] / 1e5, k, parseInt(d[6]), i]] : []; });
    for (const x of f.punti) { if (Math.abs(x[1] - c[1]) * 111000 > raggio || !quali.includes(x[2])) continue; const d = dist(c, x); if (d < raggio) o.push([d / raggio * 6 - x[3], x, f]); }
  }
  return o.sort((a, b) => a[0] - b[0]).slice(0, max).map(([v, x, f]) => ({ p: [x[0], x[1]], tipo: x[2], nome: f.righe[x[4]].split('\t')[0], v }));
}
/** Apre le zone attorno a ciò che si guarda; vero se ne è arrivata una nuova. */
export const attorno = async (p, raggio) => possibile() && !!await elenco() && await apriTutte(intorno(p, raggio, 25000));

/** Cerca fra le zone già in memoria: ogni parola deve stare nel nome, nel genere o nel comune. */
export function cerca(t, p, quanti = 8) {
  const q = domanda(t); if (!q.length || !zone.size) return []; const o = [], k = q.map((x) => ' ' + x), uno = q.length === 1 && q[0].length < 3;
  for (const f of zone.values()) {
    const dc = f.kc.map((c) => k.map((x) => c.includes(x))), dg = f.kg.map((g) => k.map((x) => g.includes(x)));
    for (let i = 0; i < f.nomi.length; i++) {
      const n = f.nomi[i]; let v = 0, forte = false, paese = false, c = -1, g = -1, dati = null, no = false;
      for (let j = 0; j < k.length; j++) {
        const a = n.indexOf(k[j]); if (a >= 0) { v += n[a + k[j].length] === ' ' ? 3 : 2; forte = true; continue; } if (uno) { no = true; break; }
        if (!dati) { dati = f.righe[i].split('\t'); c = +dati[2]; g = +dati[3]; }
        if (dg[g][j]) { v += 1.7; forte = true; } else if (dc[c][j]) { v += .4; paese = true; } else { no = true; break; }
      }
      if (no || !forte) continue; dati ??= f.righe[i].split('\t'); const x = [f.w + dati[5] / 1e5, f.s + dati[4] / 1e5], km = dist(p, x) / 1000;
      o.push([v / k.length * 10 + parseInt(dati[6]) * .35 - Math.log1p((paese ? Math.min(km, 5) : km) / 3) * 3.2 + (n.startsWith(k.join('')) ? 4 : 0), dati, f, x]);
    }
  }
  return o.sort((a, b) => b[0] - a[0]).slice(0, quanti).map(([, d, f, x]) => { const c = f.comuni[+d[2]]; return { nome: d[0], dove: [f.generi[+d[3]].split('|')[0], d[1], c].filter(Boolean).join(', '), p: x, via: d[1], comune: c, incerto: d[6].endsWith('i') }; });
}

/** Le attività di una regione intera, quando se ne salva la mappa: [confine] è il suo contorno. */
const della = (confine) => { let s = 90, n = -90, w = 180, e = -180; for (const [x, y] of confine) { s = Math.min(s, y); n = Math.max(n, y); w = Math.min(w, x); e = Math.max(e, x); } const dentro = (x, y) => { let c = false; for (let i = 0, j = confine.length - 1; i < confine.length; j = i++) if ((confine[i][1] > y) !== (confine[j][1] > y) && x < (confine[j][0] - confine[i][0]) * (y - confine[i][1]) / (confine[j][1] - confine[i][1]) + confine[i][0]) c = !c; return c; };
  return indice.zone.filter(([, a, b, l]) => a < n && a + l > s && b < e && b + l > w && ([[0, 0], [0, 1], [1, 0], [1, 1], [.5, .5]].some(([i, j]) => dentro(b + l * i, a + l * j)) || confine.some(([x, y]) => x >= b && x <= b + l && y >= a && y <= a + l))); };
export async function regione(confine) {
  if (!possibile() || !await elenco()) return; const l = della(confine); let k = 0, mancano = 0;
  await Promise.all(Array.from({ length: 6 }, async () => { while (k < l.length) { const [n] = l[k++]; try { if ((await leggi(n))?.headers.get('x-data') === indice.data) continue; const x = await fetch(SEDE + n + '.gz', { signal: AbortSignal.timeout(30000) }); if (x.ok) await scrivi(n, new Response(await x.arrayBuffer(), { headers: { 'x-data': indice.data } })); else mancano++; } catch { mancano++; } } }));
  return { zone: l.length, mancano };
}
export const quante = () => [...zone.values()].reduce((s, f) => s + f.righe.length, 0);
