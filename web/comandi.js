// Comandi a voce: dal testo riconosciuto a che cosa fare. Stesse regole dell'app (Comandi.kt), provate con tools/comandi.json.
const piatto = (t) => t.toLowerCase().normalize('NFD').replace(/\p{M}+/gu, '').replace(/[^a-z0-9]+/g, ' ').trim();
const VICINI = [['benzinai', 'benzinai|benzinaio|distributore|distributori|benzina|gasolio|diesel|carburante|rifornimento|fare benzina|fare rifornimento'], ['farmacie', 'farmacia|farmacie'], ['bar', 'bar|caffe|un caffe'], ['pizzerie', 'pizzeria|pizzerie|pizza'], ['ristoranti', 'ristorante|ristoranti|mangiare|trattoria'], ['commerciali', 'centro commerciale|centri commerciali'], ['parcheggi', 'parcheggio|parcheggi|parcheggiare'], ['tabacchi', 'tabacchi|tabaccaio|tabaccheria|tabaccherie|sigarette'], ['stazioni', 'stazione|stazioni|stazione dei treni|stazione ferroviaria|treno'], ['fermate', 'fermata|fermate|fermata dell autobus|fermata autobus|fermata del pullman|autobus|pullman'], ['negozi', 'negozio|negozi'], ['ricarica', 'colonnina|colonnine|ricarica|ricaricare|colonnina di ricarica']].map(([k, r]) => [k, new RegExp(`^(?:${r})$`)]);
const ART = "(?:(?:il|lo|la|l|i|gli|le|un|uno|una|del|della|dei|delle|qualche|di|per)\\s+)*";
const VAI = /^(?:portami|portaci|vai|andiamo|naviga|guidami|accompagnami|voglio andare|vorrei andare|devo andare|dobbiamo andare|fammi andare|imposta (?:la )?destinazione|destinazione|percorso|strada|indicazioni|come (?:arrivo|si arriva))\s+(?:(?:a|ad|al|allo|alla|all|ai|agli|alle|in|nel|nello|nella|nell|verso|da|dal|dallo|dalla|dall|per|fino)\s+)*(?:(?:il|lo|la|l)\s+)?(.+)$/;
const CERCA = /^(?:cerca|cercami|cerchiamo|trova|trovami|mostrami|fammi vedere|dov e|dove si trova|dove sta|dove c e|c e|ho bisogno di|mi serve|voglio|vorrei|devo)\s+(.+)$/;
const vicino = (t) => { const s = t.replace(/\s*\b(?:piu vicin[oaie]|qui vicino|vicin[oaie](?: a me)?|qui intorno|nei dintorni|in zona|nelle vicinanze|qui|apert[oaie]|di turno|adesso|ora)\b/g, '').replace(new RegExp('^' + ART), '').trim(); return VICINI.find(([, r]) => r.test(s))?.[0]; };
/** Che cosa vuole la persona: {az, ...}. Quello che non è un comando si cerca come luogo. */
export function capisci(testo) {
  const t = piatto(testo).replace(/^(?:ehi |ok |ciao )?(?:partiora|parti ora) (?=\S)/, '').replace(/^(?:per favore|puoi|potresti)\s+|\s+(?:per favore|grazie)$/g, ''); let m;
  if (!t) return { az: 'niente' };
  if (/^(?:aiuto|comandi|che comandi|(?:che )?(?:cosa|che cosa) (?:posso|devo) dire|quali comandi.*)$/.test(t)) return { az: 'aiuto' };
  if (/^(?:ferma|fermati|fermiamoci|termina|interrompi|annulla|stop|basta|chiudi|finisci|esci)(?: (?:il|la|lo|l|questo|questa|dal|dalla))?(?: (?:percorso|navigazione|guida|viaggio|itinerario|navigatore))?$/.test(t)) return { az: 'ferma' };
  if (/^(?:parti|partiamo|si parte|avvia|avviamo|inizia|iniziamo|comincia|andiamo|via|vai)(?: (?:ora|adesso|subito))?(?: (?:il|la|l))?(?: (?:percorso|navigazione|guida|viaggio|itinerario))?$/.test(t)) return { az: 'parti' };
  if (/^(?:muto|silenzio|zitt[oa]|non parlare(?: piu)?|(?:togli|spegni|disattiva|leva)(?: la| l)? (?:voce|audio))$/.test(t)) return { az: 'voce', si: false };
  if (/^(?:parla|torna a parlare|(?:metti|accendi|attiva|riattiva|rimetti)(?: la| l)? (?:voce|audio))$/.test(t)) return { az: 'voce', si: true };
  if (/^(?:dove (?:sono|siamo|mi trovo|ci troviamo)|(?:in )?che (?:via|strada|paese) (?:e|sono|siamo|e questa)|in (?:che|quale) (?:via|strada|paese) (?:sono|siamo|mi trovo)|come si chiama (?:questa|la) (?:via|strada))(?: (?:qui|adesso|ora))?$/.test(t)) return { az: 'dove' };
  if (/^(?:quanto (?:manca|ci vuole|ci metto|ci mettiamo|tempo|e lontano)|a che ora (?:arrivo|arriviamo|si arriva)|quando (?:arrivo|arriviamo|si arriva)|quanti chilometri)\b/.test(t)) return { az: 'quanto' };
  if (/\b(?:non si passa|(?:strada|via) (?:e )?(?:chiusa|interrotta|bloccata|sbarrata))\b/.test(t)) return { az: 'chiusa' };
  if (/\b(?:autovelox|velox|telelaser)\b/.test(t) && !/^(?:cerca|trova|dove)/.test(t)) return { az: 'velox' };
  if ((m = /^(?:(?:vado|andiamo|passa|metti|modalita|continuo|proseguo|prosegui)(?: a)? )?(a piedi|piedi|in moto|moto|in auto|auto|in macchina|macchina)$/.exec(t))) return { az: 'mezzo', k: /piedi/.test(m[1]) ? 'piedi' : /moto/.test(m[1]) ? 'moto' : 'auto' };
  if (/^(?:avvicina(?:ti)?|ingrandisci|zoom avanti|piu (?:vicino|grande))$/.test(t)) return { az: 'zoom', d: 1 };
  if (/^(?:allontana(?:ti)?|rimpicciolisci|zoom indietro|piu (?:lontano|piccolo))$/.test(t)) return { az: 'zoom', d: -1 };
  if ((m = VAI.exec(t))) { const x = m[1].trim(), k = vicino(x); if (k) return { az: 'vicini', k, primo: true }; if (/^casa(?: mia)?$/.test(x)) return { az: 'vai', a: 'casa' }; if (/^(?:lavoro|ufficio|lavorare)$/.test(x)) return { az: 'vai', a: 'lavoro' }; return { az: 'vai', a: x }; }
  if ((m = CERCA.exec(t))) { const x = m[1].replace(new RegExp('^' + ART), '').trim(), k = vicino(x); return k ? { az: 'vicini', k, primo: false } : { az: 'cerca', a: x }; }
  if (/^(?:a )?casa(?: mia)?$/.test(t)) return { az: 'vai', a: 'casa' }; if (/^(?:al )?lavoro$/.test(t)) return { az: 'vai', a: 'lavoro' };
  const k = vicino(t); return k ? { az: 'vicini', k, primo: false } : { az: 'cerca', a: t };
}
export const ESEMPI = ['Portami a casa', 'Portami a Benevento, via Roma', 'Cerca un benzinaio', 'Quanto manca?', 'Dove sono?', 'Segnala autovelox', 'Qui non si passa', 'Ferma il percorso'];

// --- ascolto ---
const Riconosce = typeof window === 'undefined' ? null : window.SpeechRecognition ?? window.webkitSpeechRecognition;
export const possibile = () => !!Riconosce;
let r = null;
export const basta = () => { try { r?.abort(); } catch { /* già fermo */ } r = null; };
/** Ascolta una frase sola. [mentre] riceve il testo provvisorio. Rifiuta con il codice dell'errore del browser. */
export function ascolta(mentre) {
  basta(); return new Promise((si, no) => {
    const io = r = new Riconosce(); io.lang = 'it-IT'; io.interimResults = true; io.maxAlternatives = 1; io.continuous = false; let testo = '', fatto = false;
    const chiudi = (f, x) => { if (fatto) return; fatto = true; clearTimeout(limite); if (r === io) r = null; try { io.stop(); } catch { /* già fermo */ } f(x); }, limite = setTimeout(() => (testo ? chiudi(si, testo) : chiudi(no, 'no-speech')), 12000);
    io.onresult = (e) => { testo = [...e.results].map((x) => x[0].transcript).join(' ').trim(); mentre(testo); if (e.results[e.results.length - 1].isFinal) chiudi(si, testo); };
    io.onerror = (e) => chiudi(no, e.error); io.onend = () => (testo ? chiudi(si, testo) : chiudi(no, 'no-speech')); try { io.start(); } catch { chiudi(no, 'service-not-allowed'); }
  });
}
