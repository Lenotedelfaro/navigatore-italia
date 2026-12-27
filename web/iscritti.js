// Luoghi aggiunti dagli iscritti: un archivio comune sul sito, uguale per tutti e senza il nome di chi li ha aggiunti.
import { dist, somiglia } from './nucleo.js';
import { sito, iscritto } from './amici.js';
export const TIPI = { mangiare: 'Ristorante o pizzeria', bar: 'Bar', negozio: 'Negozio', servizio: 'Officina o servizio', parcheggio: 'Parcheggio', fontana: 'Fontana', panorama: 'Panorama', sosta: 'Area di sosta', sport: 'Sport', visita: 'Da visitare', salute: 'Salute', altro: 'Altro' };
export const MOTIVI = { chiuso: 'Non c’è più', posizione: 'È nel posto sbagliato', offensivo: 'Non dovrebbe esserci' };
const CASSETTO = 'nav.luoghiTutti', FRESCO = 6e5, cella = (p) => Math.floor(p[1]) * 100 + Math.floor(p[0]);
let zone = {}; try { zone = JSON.parse(localStorage[CASSETTO]) ?? {}; } catch { /* prima volta */ }
const conserva = () => { const l = Object.entries(zone).sort((a, b) => b[1].t - a[1].t).slice(0, 24); zone = Object.fromEntries(l); try { localStorage[CASSETTO] = JSON.stringify(zone); } catch { /* memoria piena: valgono finché la pagina è aperta */ } };
const luogo = ([id, tipo, nome, dove, la, lo]) => ({ iscritto: id, categoria: tipo, nome, dove: [TIPI[tipo] ?? TIPI.altro, dove].filter(Boolean).join(', '), p: [lo, la] });
export const tutti = () => Object.values(zone).flatMap((z) => z.l).map(luogo);
export const trova = (id) => tutti().find((x) => x.iscritto === id);
let attesa = null;
/** Scarica le zone attorno ai punti dati, se quelle salvate hanno più di dieci minuti. Vero se è cambiato qualcosa. */
export async function porta(punti, subito = false) {
  const v = [...new Set(punti.map(cella))].filter((c) => subito || !(zone[c]?.t > Date.now() - FRESCO)).slice(0, 9); if (!v.length || navigator.onLine === false || attesa) return false;
  attesa = sito('luoghi', { zone: v }); try { const r = await attesa; let nuovo = false; for (const c of v) { const l = r.zone?.[c] ?? []; if (JSON.stringify(l) !== JSON.stringify(zone[c]?.l ?? [])) nuovo = true; zone[c] = { t: Date.now(), l }; } conserva(); return nuovo; } catch { return false; } finally { attesa = null; }
}
export const cerca = (t, p, quanti = 5) => tutti().filter((x) => somiglia(t, x.nome + ' ' + x.dove)).map((x) => ({ ...x, km: dist(p, x.p) })).sort((a, b) => a.km - b.km).slice(0, quanti);
/** Quelli aggiunti da me, anche se nascosti dopo le segnalazioni. */
let mie = null; export const mio = (id) => !!mie?.some((x) => x.id === id);
export async function miei() { if (!iscritto()) return (mie = []); mie = (await sito('miei_luoghi')).luoghi; return mie; }
export async function aggiungi({ nome, tipo, dove, p }) { const r = await sito('luogo_aggiungi', { nome, tipo, dove, lat: p[1], lon: p[0] }); (mie ??= []).unshift({ id: r.id, tipo, nome, dove, lat: p[1], lon: p[0], visto: true }); await porta([p], true); return r.id; }
export async function togli(x) { await sito('luogo_togli', { luogo: x.id }); mie = mie?.filter((y) => y.id !== x.id) ?? null; for (const z of Object.values(zone)) z.l = z.l.filter((y) => y[0] !== x.id); conserva(); }
export async function segnala(id, motivo) { await sito('luogo_segnala', { luogo: id, motivo }); }
