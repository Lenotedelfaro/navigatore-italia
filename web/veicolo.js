// I conti del veicolo: consumo stimato, prezzi, spese, autonomia, importazione. Niente pagina qui: si prova da solo con node.
// Tutto quello che esce da questo file è una stima fatta con GPS, velocità e tipo di strada: niente arriva dalla centralina.

export const ALIMENTAZIONI = ['Benzina', 'Diesel', 'GPL', 'Metano', 'Ibrida benzina', 'Ibrida diesel', 'Ibrida con la spina', 'Elettrica'];
const PREZZO = [0, 1, 2, 3, 0, 1, 0, -1];
/** Il carburante della mappa (0 benzina, 1 diesel, 2 GPL, 3 metano) per un'alimentazione; -1 se va a corrente. */
export const pompa = (al) => PREZZO[al] ?? 0;
export const elettrica = (v) => v?.al === 7;
export const nomeCarb = (f) => ['benzina', 'diesel', 'GPL', 'metano', 'corrente'][f] ?? 'carburante';
export const unita = (f, n = 2) => f === 3 ? 'kg' : f === 4 ? 'kWh' : n === 1 ? 'litro' : 'litri';
const MARCHE = /^(alfa romeo|alfa|aprilia|aston martin|audi|benelli|bmw|byd|chevrolet|chrysler|citro[eë]n|cupra|dacia|daewoo|daihatsu|dodge|dr|ds|ducati|ferrari|fiat|ford|great wall|harley[- ]davidson|honda|husqvarna|hyundai|infiniti|isuzu|iveco|jaguar|jeep|kawasaki|kia|ktm|kymco|lada|lamborghini|lancia|land rover|lexus|lynk ?& ?co|mahindra|maserati|mazda|mercedes[- ]benz|mercedes|mg|mini|mitsubishi|moto guzzi|nissan|omoda|opel|peugeot|piaggio|polestar|porsche|renault|rover|royal enfield|saab|seat|[sš]koda|smart|ssangyong|subaru|suzuki|sym|tesla|toyota|triumph|volkswagen|vw|volvo|yamaha)\s+(?=\S)/i;
const CON_DUE = /^(serie|classe|class|grande|gran|grand|model|range|santa|land|id\.?|monster|street)$/i, DAVANTI = /^(new|nuova|nuovo|the)$/i;
/** Il nome corto di un veicolo, da leggere al volo: «KIA SORENTO 2.5 CRDi» diventa «Sorento». */
export function breve(nome) {
  const n = String(nome ?? '').replace(/["“”]/g, '').trim().replace(/\s+/g, ' '), marca = MARCHE.exec(n)?.[1] ?? ''; if (!marca) return !/[A-Z\s]/.test(n) && n ? n[0].toUpperCase() + n.slice(1) : n.length > 14 && n.includes(' ') ? n.split(' ').reduce((a, x) => (a + ' ' + x).trim().length <= 14 ? (a + ' ' + x).trim() : a, '') || n : n;
  let l = n.slice(marca.length).trim().split(' ').map((x, i) => i ? x : x.replace(/^(.*[A-Za-z].*?|\d{3})\d\.\d.*$/, '$1')); // negli elenchi la cilindrata a volte è attaccata: «PANDA1.3»
  if (l.length > 1 && DAVANTI.test(l[0])) l = l.slice(1); const k = l.length > 1 && CON_DUE.test(l[0]) ? 2 : 1;
  const bello = (x) => /^[A-ZÀ-Ý!'-]{4,}$/.test(x) ? x.toLowerCase().replace(/(^|-)./g, (y) => y.toUpperCase()) : /^[a-zà-ý]{2,}$/.test(x) ? x[0].toUpperCase() + x.slice(1) : x, x = l.slice(0, k).map(bello).join(' ').replace(/[,;(]+$/, '');
  return x.length < 2 ? `${bello(marca)} ${x}`.trim() : x;
}
/** Il carburante che entra nel serbatoio quando si fa rifornimento: la corrente è il 4. */
export const carbDi = (v) => elettrica(v) ? 4 : pompa(v?.al ?? 0);
/** Un numero scritto a mano, con la virgola o con il punto; null se non è un numero. Con [piccolo] il punto è sempre una virgola: 1.659 al litro non è milleseicento. */
export const numero = (x, piccolo) => { if (typeof x === 'number') return Number.isFinite(x) ? x : null; let t = String(x ?? '').replace(/[\s€]/g, ''); if (!piccolo && /^\d{1,3}(\.\d{3})+(,\d*)?$/.test(t)) t = t.replaceAll('.', ''); t = t.replace(',', '.'); return /^(\d+\.?\d*|\.\d+)$/.test(t) ? parseFloat(t) : null; };
const tra = (x, a, b) => Math.max(a, Math.min(b, x)), giro1 = (x) => Math.round(x * 10) / 10;

// --- consumo ---
/** Di quanto il consumo su strada supera quello ufficiale, per anno: ICCT "From laboratory to road" per la prova vecchia, Commissione europea per quella nuova. */
const SCARTO = [[2001, 1.08], [2008, 1.18], [2014, 1.36], [2015, 1.39], [2016, 1.40], [2017, 1.39]];
export function scarto(anno, nuova) { if (nuova) return 1.2; const y = tra(anno || 2008, 2001, 2017); for (let i = 1; i < SCARTO.length; i++) if (y <= SCARTO[i][0]) { const [a, p] = SCARTO[i - 1], [b, q] = SCARTO[i]; return p + (q - p) * (y - a) / (b - a); } return 1.39; }
/** I tre consumi di partenza (città, extraurbano, autostrada) da una riga dell'archivio ufficiale. */
export function daArchivio(a, anno) {
  const k = scarto(tra(anno || a.da, a.da, a.a), a.nuovo), m = a.misto, d = (x) => giro1(x * k);
  if (a.al === 7) return [a.kwh * .85, a.kwh * .92, a.kwh * 1.3].map((x) => giro1(x * 1.12));
  const ibr = a.al === 4 || a.al === 5 || a.al === 6; if (a.al === 6) return null; // il dato ufficiale di un'ibrida con la spina è lontanissimo dal vero: lo scrive chi guida
  if (a.citta && a.fuori) return [d(a.citta), d(a.fuori), d(a.autostrada || m)];
  return a.nuovo ? (ibr ? [d(m * .9), d(m * .9), d(m * 1.25)] : [d(m * 1.08), d(m * .9), d(m * 1.15)]) : ibr ? [d(m), d(m * .97), d(m * 1.1)] : [d(m * 1.27), d(m * .85), d(m)];
}
export const media = (v) => v?.c?.length === 3 ? v.c[0] * .35 + v.c[1] * .4 + v.c[2] * .25 : 0;
/** Porta i tre valori a una media vera, tenendo le proporzioni. */
export const riporta = (c, vera) => { const m = media({ c }); return m ? c.map((x) => giro1(x * vera / m)) : [vera, vera, vera].map(giro1); };
/** Che strada è: 0 città, 1 extraurbana, 2 autostrada o superstrada. */
export const strada = (limite, autostrada, v) => autostrada || limite >= 110 ? 2 : limite > 0 ? limite <= 50 ? 0 : 1 : v > 100 / 3.6 ? 2 : v > 42 / 3.6 ? 1 : 0;
const RIF = [28, 70, 112];
/** Litri (o kWh) ogni 100 km a [v] metri al secondo di media su quel tipo di strada. */
export function consumo(vei, tipo, v) {
  const k = Math.max(3, v * 3.6), c = vei.c[tipo], x = k / RIF[tipo];
  return c * (tipo === 0 ? tra(.62 + .38 / x, .85, 1.9) : tipo === 1 ? (x < .75 ? tra(1 + (.75 - x) * .8, 1, 1.5) : x < 1 ? 1 : tra(1 + .35 * (x - 1) ** 2, 1, 1.6)) : (x < .5 ? .95 : tra(.5 + .5 * x * x, .7, 1.6)));
}
const AUTO = /^(A|RA)\s?\d/;
/** Consumo lungo un percorso: q[i] litri arrivati al punto i, tot in tutto. */
export function lungo(vei, r) {
  const n = r.pts.length, q = new Float64Array(n); if (!vei?.c) return { q, tot: 0 }; let s = 0, m = -1, km = 0, t = 0, da = 1, tipo = -1;
  const chiudi = (i) => { if (km > 0) { const c = consumo(vei, tipo, t > 0 ? km / t : 13) / 1e5, b = s; for (let j = da; j <= i; j++) q[j] = b + (r.cum[j] - r.cum[da - 1]) * c; s = q[i]; } da = i + 1; km = t = 0; };
  for (let i = 1; i < n; i++) {
    while (m + 1 < r.man.length && r.man[m + 1].at <= r.cum[i - 1] + 1) m++; const d = r.cum[i] - r.cum[i - 1], dt = r.time[i] - r.time[i - 1], k = strada(r.limit[i], AUTO.test(r.man[m]?.ref ?? '') || !!r.casello?.[i], d / Math.max(dt, .01));
    if (tipo >= 0 && k !== tipo && km) chiudi(i - 1); tipo = k; km += d; t += dt; if (km > 400) chiudi(i);
  }
  if (km) chiudi(n - 1); return { q, tot: s };
}
export function finoA(q, r, at) { let a = 0, b = r.cum.length - 1; while (a < b) { const m = (a + b + 1) >> 1; if (r.cum[m] <= at) a = m; else b = m - 1; } const c = r.cum[a + 1], t = c > r.cum[a] ? (at - r.cum[a]) / (c - r.cum[a]) : 0; return q[a] + ((q[a + 1] ?? q[a]) - q[a]) * tra(t, 0, 1); }
/** Consumo di un viaggio di cui si sanno solo metri e secondi. */
export function stimaViaggio(vei, m, s) {
  if (!vei?.c || !(m > 0)) return 0; const v = m / Math.max(1, s), k = v * 3.6, km = m / 1e5, f = (a, b, x) => consumo(vei, a, v) * (1 - x) + consumo(vei, b, v) * x;
  return km * (k <= 28 ? consumo(vei, 0, v) : k < 48 ? f(0, 1, (k - 28) / 20) : k <= 78 ? consumo(vei, 1, v) : k < 98 ? f(1, 2, (k - 78) / 20) : consumo(vei, 2, v));
}
/** Conta il consumo mentre si va: ogni 300 metri, con la velocità media vera, soste brevi ai semafori comprese. */
export class Conta {
  constructor(d = {}) { Object.assign(this, { q: 0, km: 0, m: 0, s: 0, tipo: -1, ora: 0 }, d); }
  passo(vei, m, s, limite, autostrada) {
    if (!vei?.c || !(m >= 0) || !(s >= 0) || s > 900) return; if (m < 1 && s > 180) return; const k = strada(limite, autostrada, m / Math.max(s, .5)); if (this.tipo >= 0 && k !== this.tipo && this.m > 60) this.chiudi(vei); if (this.tipo < 0 || m > 3) this.tipo = k; this.m += m; this.s = Math.min(this.s + s, 240); if (this.m >= 300) this.chiudi(vei);
  }
  chiudi(vei) { if (this.m > 0) { const c = consumo(vei, Math.max(0, this.tipo), this.m / Math.max(1, this.s)); this.q += c * this.m / 1e5; this.km += this.m / 1000; this.ora = this.ora ? this.ora * .55 + c * .45 : c; } this.m = this.s = 0; this.tipo = -1; }
  /** Il viaggio era di un altro veicolo: gli stessi chilometri con i consumi di questo. */
  passa(da, a) { this.chiudi(da); const media = (v) => v?.c ? (v.c[0] + v.c[1] + v.c[2]) / 3 : 0, x = media(da), y = media(a); this.q = x ? this.q * y / x : this.km * y / 100; this.ora = 0; }
  totale(vei) { return this.q + (this.m > 0 && vei?.c ? consumo(vei, Math.max(0, this.tipo), this.m / Math.max(1, this.s)) * this.m / 1e5 : 0); }
  metri() { return this.km * 1000 + this.m; }
}

// --- spese ---
export const TIPI = { c: 'Carburante', b: 'Bollo', t: 'Tagliando', r: 'Riparazione', g: 'Gomme', v: 'Revisione', a: 'Assicurazione', x: 'Altro' };
export const GRUPPO = { c: 'Carburante', t: 'Manutenzione', r: 'Manutenzione', g: 'Manutenzione', b: 'Bollo', v: 'Revisione', a: 'Assicurazione', x: 'Altro' };
export const vive = (l, v) => l.filter((x) => !x.x && (!v || x.v === v));
export const ordina = (l) => [...l].sort((a, b) => a.d === b.d ? (b.h ?? b.m ?? 0) - (a.h ?? a.m ?? 0) : a.d < b.d ? 1 : -1);
export const giorno = (t = Date.now()) => { const d = new Date(t); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`; };
/** Righe con i chilometri che non tornano: restano fuori dalla successione crescente più lunga. Ritorna { id: { prima, dopo } }. */
export function dubbi(righe) {
  const l = righe.filter((x) => !x.x && x.km > 0).sort((a, b) => a.d === b.d ? a.km - b.km : a.d < b.d ? -1 : 1), n = l.length, o = {}; if (n < 3) return n === 2 && l[1].km < l[0].km ? { [l[1].id]: { prima: l[0].km, dopo: null } } : o;
  const lung = new Array(n).fill(1), da = new Array(n).fill(-1); let best = 0; for (let i = 0; i < n; i++) { for (let j = 0; j < i; j++) if (l[j].km <= l[i].km && lung[j] + 1 > lung[i]) { lung[i] = lung[j] + 1; da[i] = j; } if (lung[i] >= lung[best]) best = i; }
  const buone = new Set(); for (let i = best; i >= 0; i = da[i]) buone.add(i); let prima = null;
  for (let i = 0; i < n; i++) { if (buone.has(i)) { prima = l[i].km; continue; } let dopo = null; for (let j = i + 1; j < n; j++) if (buone.has(j)) { dopo = l[j].km; break; } o[l[i].id] = { prima, dopo }; } return o;
}
/** Consumo vero, dai rifornimenti: { l100, km, da: 'pieni' | 'tutti' } oppure null se i dati non bastano. */
export function consumoVero(spese, vid, f) {
  const tutte = vive(spese, vid), male = dubbi(tutte), l = ordina(tutte.filter((x) => x.t === 'c' && (f == null || (x.f ?? f) === f) && x.l > 0)).reverse(), ok = (x) => x.km > 0 && !male[x.id];
  // tutti i rifornimenti devono avere i litri: se ne manca uno in mezzo il conto verrebbe più basso del vero
  const pieni = l.map((x, i) => [x, i]).filter(([x]) => x.pieno && ok(x)); if (pieni.length > 1) { const fino = pieni.at(-1), inizio = pieni.find(([x]) => x.d >= anniPrima(fino[0].d, 2)) ?? pieni[0], km = fino[0].km - inizio[0].km, q = l.slice(inizio[1] + 1, fino[1] + 1).reduce((s, x) => s + x.l, 0); if (km >= 150) { const r = q / km * 100; if (r > 1 && r < 60) return { l100: r, km, da: 'pieni' }; } }
  const buoni = l.map((x, i) => [x, i]).filter(([x]) => ok(x)); if (buoni.length < 5) return null; const a = buoni[0], b = buoni.at(-1), km = b[0].km - a[0].km, q = l.slice(a[1] + 1, b[1] + 1).reduce((s, x) => s + x.l, 0), r = q / km * 100; return km >= 1000 && r > 1 && r < 60 ? { l100: r, km, da: 'tutti' } : null;
}
const anniPrima = (d, n) => String(+d.slice(0, 4) - n) + d.slice(4);
/** Prezzo da usare: l'ultimo pagato se è recente, poi i distributori vicini, poi la media italiana. */
export function prezzo(spese, vid, f, vicini = [], tutti = [], oggi = giorno()) {
  const u = ordina(vive(spese, vid)).find((x) => x.t === 'c' && (x.f ?? f) === f && x.p > 0); if (u && (Date.parse(oggi) - Date.parse(u.d)) / 864e5 <= 30) return { p: u.p, da: 'tuo' };
  // i prezzi con il meno davanti sono del servito: valgono solo dove il self non c'è, come spesso per GPL e metano
  const m = (l) => { const c = l.filter((x) => Math.abs(x) > 200), self = c.filter((x) => x > 0), s = (self.length > 2 ? self : c.map(Math.abs)).map((x) => x / 1000).sort((a, b) => a - b); return s.length ? s[s.length >> 1] : 0; }; const a = m(vicini); if (a && vicini.length > 2) return { p: a, da: 'vicini' }; const b = m(tutti); return b ? { p: b, da: 'italia' } : u ? { p: u.p, da: 'tuo' } : null;
}
/** Quanta strada si può ancora fare, contando dall'ultimo pieno. Senza un pieno non si sa: null. */
export function autonomia(vei, spese, consumati, media100) {
  const cap = elettrica(vei) ? vei.batt : vei.serb, m = media100 || media(vei); if (!(cap > 0) || !(m > 0)) return null; const f = carbDi(vei), l = ordina(vive(spese, vei.id)).filter((x) => x.t === 'c' && (x.f ?? f) === f).reverse(), i = l.map((x) => !!x.pieno).lastIndexOf(true); if (i < 0) return null;
  // fra due rifornimenti valgono i viaggi contati, oppure i chilometri segnati se sono di più: la pagina può essere rimasta chiusa
  let livello = cap, t = quando(l[i]), k = l[i].km || 0; for (const x of l.slice(i + 1)) { const q = quando(x), via = x.km > k && k ? (x.km - k) * m / 100 : 0; livello = Math.min(cap, Math.max(0, livello - Math.max(consumati(t, q), via)) + (x.l || 0)); t = q; k = x.km || 0; } livello = Math.max(0, livello - consumati(t, Infinity)); return { km: livello / m * 100, litri: livello };
}
export const quando = (x) => x.h ? x.h : Date.parse(x.d + 'T12:00:00') / 1000;
/** Da quando a quando va un periodo: 'sempre', '2026' oppure '2026-12'. */
export const nel = (d, p) => p === 'sempre' || d.startsWith(p);
export function riepilogo(spese, vid, periodo, km) {
  const l = vive(spese, vid).filter((x) => nel(x.d, periodo)), voci = {}; let tot = 0, senza = 0; for (const x of l) { if (!(x.e > 0)) { senza++; continue; } const g = GRUPPO[x.t] ?? 'Altro'; voci[g] = (voci[g] ?? 0) + x.e; tot += x.e; }
  // chilometri del contachilometri, se nel periodo ce ne sono almeno due buoni; altrimenti quelli contati da PartiOra
  const male = dubbi(vive(spese, vid)), k = l.filter((x) => x.km > 0 && !male[x.id]).map((x) => x.km), segnati = k.length > 1 ? Math.max(...k) - Math.min(...k) : 0, strada = Math.max(segnati, km); return { tot, voci, n: l.length, senza, km: strada, alKm: strada >= 100 && tot > 0 ? tot / strada : 0 };
}
/** Raggruppa i viaggi per tratta, andata e ritorno insieme. */
export function tratte(viaggi, costo) {
  const m = new Map(); for (const v of viaggi) { const [a, b] = [v.da, v.a].sort((x, y) => x.localeCompare(y)), k = a + '\n' + b, g = m.get(k) ?? m.set(k, { nomi: [v.da, v.a], n: 0, km: 0, e: 0, viaggi: [] }).get(k); g.n++; g.km += v.k; g.e += costo(v); g.viaggi.push(v); if (v.da === 'Casa') g.nomi = [v.da, v.a]; } return [...m.values()].sort((x, y) => y.e - x.e || y.km - x.km);
}

// --- mettere insieme due copie, per esempio telefono e Google Drive ---
const DURA = 400 * 864e5;
/** Vince sempre la riga cambiata più di recente; quelle cancellate restano segnate, così non ritornano. */
export function unisci(a, b) {
  const l = (k) => { const m = new Map(); for (const x of [...(a?.[k] ?? []), ...(b?.[k] ?? [])]) { if (!x || typeof x.id !== 'string') continue; const v = m.get(x.id); if (!v || (x.m ?? 0) > (v.m ?? 0)) m.set(x.id, x); } return [...m.values()].filter((x) => !x.x || Date.now() - (x.m ?? 0) < DURA); };
  const nuovo = (b?.uso?.m ?? 0) > (a?.uso?.m ?? 0) ? b : a; return { veicoli: l('veicoli'), spese: l('spese'), costi: { ...(b?.costi ?? {}), ...(a?.costi ?? {}) }, uso: { ...(nuovo?.uso ?? {}) } };
}
export const vuoto = () => ({ veicoli: [], spese: [], costi: {}, uso: {} });

// --- file: iGarage e quello di PartiOra ---
const testo = (x, n = 80) => String(x ?? '').replace(/[\u0000-\u001f<>]/g, ' ').replace(/\s+/g, ' ').trim().slice(0, n), data = (x) => { const t = String(x ?? '').slice(0, 10); return /^\d{4}-\d{2}-\d{2}$/.test(t) && !Number.isNaN(Date.parse(t)) && +t.slice(0, 4) > 1950 && +t.slice(0, 4) < 2100 ? t : null; }, pos = (x, max) => { const n = numero(x, max <= 20); return n > 0 && n < max ? n : null; };
/** Che manutenzione è, dalle parole scritte a mano. */
export function classifica(t) {
  const s = t.toLowerCase(); if (/\bbollo\b/.test(s)) return 'b'; if (/assicura|polizza|\brca?\b/.test(s)) return 'a'; if (/^\s*revisione(?!\s+\w*(compress|motor|cambi|freni|testa))/.test(s) || /collaudo annuale/.test(s)) return 'v';
  if (/tagliando/.test(s)) return 't'; if (/gomm[ea]|pneumatic|copertone|equilibratura|convergenza/.test(s)) return 'g'; if (/olio|filtr[oi]|candele/.test(s) && !/iniettor|testata|cinghia|ammortizz|catena|frizione/.test(s)) return 't'; return 'r';
}
const alimenta = (x) => { const s = String(x ?? '').toLowerCase(); return /plug|spina|phev/.test(s) ? 6 : /ibrid|hybrid/.test(s) ? (/diesel|gasolio/.test(s) ? 5 : 4) : /elettr|electric|\bbev\b/.test(s) ? 7 : /gpl|lpg/.test(s) ? 2 : /metano|cng/.test(s) ? 3 : /diesel|gasolio/.test(s) ? 1 : 0; };
/** Legge un file: { da: 'igarage' | 'partiora', veicoli: [{ v, spese, viaggi }] }. Se non è un file conosciuto dà errore con parole semplici. */
export function leggi(txt) {
  let j; if (txt.length > 12e6) throw new Error('Il file è troppo grande.'); try { j = JSON.parse(txt); } catch { throw new Error('Questo file non si legge: non è un JSON.'); }
  if (j?.app === 'partiora-veicoli' && Array.isArray(j.veicoli)) return { da: 'partiora', veicoli: j.veicoli.filter((v) => v && typeof v.id === 'string').slice(0, 60).map((v) => ({ v: pulisci(v), spese: (Array.isArray(j.spese) ? j.spese : []).filter((s) => s && s.v === v.id && typeof s.id === 'string' && data(s.d) && TIPI[s.t]).map(spesaPulita), viaggi: (Array.isArray(j.viaggi) ? j.viaggi : []).filter((x) => x && x.v === v.id) })) };
  if (Array.isArray(j?.vehicles) && (j.app === 'igarage' || Array.isArray(j.maintenance))) return { da: 'igarage', veicoli: j.vehicles.filter((v) => v && v.id != null).slice(0, 60).map((v) => daIgarage(v, j)) };
  throw new Error('Questo file non viene da iGarage né da PartiOra.');
}
const spesaPulita = (s) => ({ id: s.id.slice(0, 60), v: s.v, t: s.t, d: data(s.d), ...(s.h > 0 ? { h: +s.h } : {}), e: pos(s.e, 1e6), ...(pos(s.p, 20) ? { p: pos(s.p, 20) } : {}), ...(pos(s.l, 1000) ? { l: pos(s.l, 1000) } : {}), ...(s.t === 'c' ? { f: [0, 1, 2, 3, 4].includes(s.f) ? s.f : 0 } : {}), ...(s.pieno ? { pieno: 1 } : {}), ...(pos(s.km, 3e6) ? { km: Math.round(pos(s.km, 3e6)) } : {}), ...(s.n ? { n: testo(s.n, 300) } : {}), ...(s.dove ? { dove: testo(s.dove) } : {}), m: +s.m || Date.now() });
const pulisci = (v) => ({ id: v.id.slice(0, 60), nome: testo(v.nome, 40) || 'Veicolo', anno: pos(v.anno, 2100) ?? null, al: ALIMENTAZIONI[v.al] ? v.al : 0, moto: v.moto ? 1 : 0, c: Array.isArray(v.c) && v.c.length === 3 && v.c.every((x) => x > 0 && x < 100) ? v.c.map(Number) : null, ...(pos(v.serb, 500) ? { serb: pos(v.serb, 500) } : {}), ...(pos(v.batt, 500) ? { batt: pos(v.batt, 500) } : {}), ...(pos(v.kwh, 5) ? { kwh: pos(v.kwh, 5) } : {}), ...(pos(v.kw, 2000) ? { kw: Math.round(v.kw) } : {}), ...(v.cambio ? { cambio: testo(v.cambio, 4) } : {}), ...(pos(v.uff, 100) ? { uff: pos(v.uff, 100) } : {}), chiedi: v.chiedi === 0 ? 0 : 1, m: +v.m || Date.now() });
function daIgarage(v, j) {
  const id = 'ig:' + testo(v.id, 50), al = alimenta(v.fuel), f = al === 7 ? 4 : pompa(al), di = (l) => (Array.isArray(l) ? l : []).filter((x) => x && x.vehicleId === v.id && data(x.date)), nome = testo(v.name, 40) || 'Veicolo';
  const spese = [...di(j.maintenance).map((x) => { const t = testo(x.type, 300); return { id: 'ig:' + testo(x.id, 50), v: id, t: classifica(t), d: data(x.date), e: pos(x.cost, 1e6), ...(pos(x.km, 3e6) ? { km: Math.round(pos(x.km, 3e6)) } : {}), ...(t ? { n: t } : {}), m: +x.u || 1 }; }),
    ...di(j.fuel).map((x) => { const e = pos(x.cost, 1e5), p = pos(x.price, 20); return { id: 'ig:' + testo(x.id, 50), v: id, t: 'c', f, d: data(x.date), e, ...(p ? { p } : {}), ...(e && p ? { l: Math.round(e / p * 100) / 100 } : {}), ...(pos(x.km, 3e6) ? { km: Math.round(pos(x.km, 3e6)) } : {}), ...(x.place ? { dove: testo(x.place) } : {}), m: +x.u || 1 }; })];
  return { v: { id, nome, anno: pos(v.year, 2100) ?? null, al, moto: /scooter|\bmoto\b|vespa|yamaha|ducati|piaggio|kawasaki|aprilia|harley|husqvarna|triumph|guzzi|kymco|\bsym\b|beverly|burgman|scarabeo|[tx]-?max|majesty|cygnus|agility|downtown|symphony|medley|\bsh ?\d{3}\b|x-?adv|\bcbr?\d|v-?strom|monster|ninja/i.test(nome + ' ' + (v.description ?? '')) ? 1 : 0, c: null, chiedi: 1, m: +v.u || 1 }, spese, viaggi: [] };
}
/** Quanto già c'è e che cosa entra, senza toccare niente. [meta] dice in quale veicolo di qui finisce ognuno. */
export function importa(g, scelti) {
  const o = { ...g, veicoli: [...g.veicoli], spese: [...g.spese] }, ho = new Map(g.spese.map((x) => [x.id, x])); let nuove = 0, gia = 0;
  for (const { v, spese, meta } of scelti) { const id = meta || v.id; if (!meta) { const i = o.veicoli.findIndex((x) => x.id === v.id); if (i < 0) o.veicoli.push({ ...v, m: Date.now() }); else if (o.veicoli[i].x) o.veicoli[i] = { ...v, m: Date.now() }; }
    for (const s of spese) { const c = ho.get(s.id); if (c && !c.x) { gia++; continue; } const n = { ...s, v: id, m: Date.now() }; if (c) o.spese[o.spese.indexOf(c)] = n; else o.spese.push(n); ho.set(s.id, n); nuove++; } }
  return { g: o, nuove, gia };
}
/** Il file da salvare. I viaggi solo se la persona li ha scelti: dicono dove si va. */
export function esporta(g, { vid = null, spese = true, carb = true, viaggi = null, versione = '' } = {}) {
  const V = vive(g.veicoli).filter((v) => !vid || v.id === vid), si = new Set(V.map((v) => v.id)); return JSON.stringify({ app: 'partiora-veicoli', v: 1, versione, salvato: new Date().toISOString(), veicoli: V.map(({ x, ...v }) => v), spese: g.spese.filter((s) => !s.x && si.has(s.v) && (s.t === 'c' ? carb : spese)), ...(viaggi ? { viaggi: viaggi.filter((x) => si.has(x.v)) } : {}) }, null, 1);
}

// --- cercare la propria auto nell'elenco ufficiale ---
const piatto = (t) => String(t).normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/[^a-z0-9.]+/g, ' ').trim();
/** Da righe compatte a schede. */
export const scheda = (j, x) => ({ marca: j.marche[x[0]], vers: x[1], al: x[2], kw: x[3], cambio: x[4], citta: x[5], fuori: x[6], misto: x[7], kwh: x[8], autostrada: x[9], nuovo: !!x[10], da: x[11], a: x[12] });
export function cerca(j, q, max = 40) {
  let p = piatto(q).split(' ').filter(Boolean); const anni = p.filter((x) => /^(19|20)\d\d$/.test(x)).map(Number), anno = anni[0] ?? 0; p = p.filter((x) => +x !== anno || !anno); if (!p.length) return { l: [], anno, vicino: 0 }; j.piane ??= j.auto.map((x) => ' ' + piatto(j.marche[x[0]] + ' ' + x[1] + ' ' + ['benzina', 'diesel', 'gpl', 'metano', 'ibrida benzina', 'ibrida diesel', 'plug in', 'elettrica'][x[2]]));
  const l = []; for (let i = 0; i < j.auto.length; i++) { const t = j.piane[i]; let v = 0; for (const w of p) { const k = (w.length < 2 ? t + ' ' : t).indexOf(' ' + w + (w.length < 2 ? ' ' : '')); if (k < 0) { v = -1; break; } v += t[k + w.length + 1] === ' ' || k + w.length + 1 === t.length ? 2 : 1; } if (v < 0) continue; const x = j.auto[i], d = !anno ? 0 : anno < x[11] ? x[11] - anno : anno > x[12] ? anno - x[12] : 0; if (d > 6) continue; l.push([d, -v, t.length, i]); }
  const m = l.length ? Math.min(...l.map((x) => x[0])) : 0, buone = l.filter((x) => x[0] <= m); buone.sort((a, b) => a[0] - b[0] || a[1] - b[1] || (!anno ? j.auto[b[3]][12] - j.auto[a[3]][12] : 0) || a[2] - b[2] || j.auto[a[3]][3] - j.auto[b[3]][3]); return { l: buone.slice(0, max).map((x) => scheda(j, j.auto[x[3]])), tutte: buone.length, anno, vicino: m };
}
/** Passando da un carburante all'altro cambia l'energia di un litro: con il GPL ne servono circa un quarto in più che con la benzina, con il metano bastano due terzi, in chili. */
export const RESA = [1, 1, 1.28, .67]; export const converti = (c, da, a) => { const k = (RESA[a] ?? 1) / (RESA[da] ?? 1); return c.map((x) => giro1(x * k)); };
/** Le righe dell'elenco che possono essere questo veicolo; per il GPL si parte dalla stessa auto a benzina. */
export function ufficiale(j, v) {
  if (v.moto || !v.nome) return null; const y = v.anno ? ' ' + v.anno : '', marche = new Set(j.marche.map(piatto)), modello = (p) => p.some((w) => !marche.has(w) && !/^\d\.\d$/.test(w)), tutte = piatto(v.nome).split(' ').filter((w) => +w !== v.anno);
  for (const [al, k] of v.al === 2 || v.al === 3 ? [[v.al, 1], [0, RESA[v.al]]] : [[v.al, 1]]) {
    const trova = (p) => modello(p) ? cerca(j, p.join(' ') + y, 400).l.filter((x) => x.al === al && (x.misto || x.kwh)) : []; let p = tutte, l = trova(p);
    if (!l.length && modello(p)) { p = p.filter((w) => (w.length > 2 || marche.has(w)) && cerca(j, w + y, 1).l.length); l = trova(p); while (!l.length && modello(p)) { p = p.slice(0, -1); l = trova(p); } } // via le parole che nell'elenco non ci sono, come un soprannome o il colore
    if (!l.length) continue; l.sort((a, b) => (a.misto || a.kwh) - (b.misto || b.kwh)); const a = l[l.length >> 1], c = daArchivio(a, v.anno); if (c) return { c: c.map((x) => giro1(x * k)), uff: giro1((a.misto || a.kwh) * k), quante: l.length };
  } return null;
}
export const cv = (kw) => kw ? Math.round(kw * 1.35962) : 0;
export const cambioDi = (c) => c?.[0] === 'M' ? 'manuale' : c?.[0] === 'A' ? 'automatica' : '';
