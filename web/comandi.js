// Comandi a voce: dal testo riconosciuto a che cosa fare. Stesse regole dell'app (Comandi.kt), provate con tools/comandi.json.
const piatto = (t) => t.toLowerCase().normalize('NFD').replace(/\p{M}+/gu, '').replace(/[^a-z0-9]+/g, ' ').trim();
const VICINI = [['benzinai', 'benzinai|benzinaio|distributore|distributori|benzina|gasolio|diesel|carburante|rifornimento|fare benzina|fare rifornimento|stazione di servizio|stazioni di servizio|pompa di benzina'], ['farmacie', 'farmacia|farmacie'], ['bar', 'bar|caffe|un caffe'], ['pizzerie', 'pizzeria|pizzerie|pizza'], ['ristoranti', 'ristorante|ristoranti|mangiare|trattoria'], ['commerciali', 'centro commerciale|centri commerciali'], ['parcheggi', 'parcheggio|parcheggi|parcheggiare'], ['tabacchi', 'tabacchi|tabaccaio|tabaccheria|tabaccherie|sigarette'], ['stazioni', 'stazione|stazioni|stazione dei treni|stazione ferroviaria|treno'], ['fermate', 'fermata|fermate|fermata dell autobus|fermata autobus|fermata del pullman|autobus|pullman|fermate del bus|fermate dell autobus|fermate degli autobus|fermate bus|fermata del bus|fermata bus'], ['negozi', 'negozio|negozi'], ['ricarica', 'colonnina|colonnine|ricarica|ricaricare|colonnina di ricarica'], ['ps', 'pronto soccorso'], ['ospedali', 'ospedale|ospedali'], ['supermercati', 'supermercato|supermercati|spesa'], ['bancomat', 'bancomat|sportello bancomat|prelevare|contanti'], ['poste', 'poste|posta|ufficio postale|uffici postali|poste italiane'], ['aree', 'area di servizio|aree di servizio|autogrill|area di sosta|aree di sosta'], ['chiese', 'chiesa|chiese'], ['intesa', 'intesa san paolo|banca intesa|intesa sanpaolo'], ['inpost', 'inpost|in post'], ['ups', 'ups'], ['gls', 'gls'], ['brt', 'brt|bartolini'], ['semafori', 'semaforo|semafori'], ['autovelox', 'autovelox|velox']].map(([k, r]) => [k, new RegExp(`^(?:${r})$`)]);
const ART = "(?:(?:il|lo|la|l|i|gli|le|un|uno|una|del|della|dei|delle|qualche|di|per)\\s+)*";
const VAI = /^(?:portami|portaci|vai|andiamo|naviga|guidami|accompagnami|voglio andare|vorrei andare|devo andare|dobbiamo andare|fammi andare|imposta (?:la )?destinazione|destinazione|percorso|strada|indicazioni|come (?:arrivo|si arriva))\s+(?:(?:a|ad|al|allo|alla|all|ai|agli|alle|in|nel|nello|nella|nell|verso|da|dal|dallo|dalla|dall|per|fino)\s+)*(?:(?:il|lo|la|l)\s+)?(.+)$/;
const CERCA = /^(?:cerca|cercami|cerchiamo|trova|trovami|mostrami|fammi vedere|dov e|dove si trova|dove sta|dove c e|dove sono|c e|ho bisogno di|mi serve|voglio|vorrei|devo)\s+(.+)$/;
const vicino = (t) => { const s = t.replace(/\s*\b(?:piu vicin[oaie]|qui vicino|vicin[oaie](?: a me)?|qui intorno|nei dintorni|in zona|nelle vicinanze|qui|apert[oaie]|di turno|adesso|ora)\b/g, '').replace(new RegExp('^' + ART), '').trim(); return VICINI.find(([, r]) => r.test(s))?.[0]; };
// --- dalla 2.9: soste, strade da evitare, costi, simboli sulla mappa, curve ---
const VERBO = '(?:(?:voglio|vorrei|vogliamo|vorremmo|devo|dobbiamo|posso|possiamo|mi puoi|ci puoi|puoi) )?', A_UN = "(?:(?:a|ad|al|allo|alla|all|ai|in|nel|nella|nell|da|dal|dallo|dalla|dall|per|presso|il|lo|la|l|un|uno|una|primo|prima|prossimo|prossima)\\s+)+";
const SOSTA = new RegExp(`^${VERBO}(?:(?:fare|fai|fammi fare|facciamo|aggiungi|aggiungere|metti|mettere|inserisci|prevedi)(?: (?:una|un altra|la))? (?:sosta|fermata|tappa)|fermarmi|fermarci|fermati|fermiamoci|mi fermo|ci fermiamo|sosta|tappa|passare|passa|passiamo|(?:una|un altra) (?:sosta|fermata|tappa)) ${A_UN}(.+)$`);
const STRADE = '(?:autostrad[ae]|pedaggi[o]?|casell[oi]|strade a pagamento)', pagate = (t) => /pedagg|casell|pagamento/.test(t) ? 'caselli' : 'autostrade';
const NIENTE = new RegExp(`^${VERBO}(?:evita|evitare|evitiamo|evitami|niente|senza|togli|non (?:prendere|fare|usare|voglio(?: fare| prendere)?|voglio l)|esci dall|usciamo dall)(?: (?:il|i|la|le|l|dall))?(?: (?:percorso|strada))?(?: senza)? (${STRADE})$`), USA = new RegExp(`^${VERBO}(?:usa|usare|prendi|prendere|prendiamo|torna in|riprendi|fai|passa per|vanno bene|va bene|permetti)(?: (?:il|i|la|le|l|anche))* (${STRADE})$`), SENZA = new RegExp(`^${VERBO}(?:un |una |il |la )?(?:percorso|strada|itinerario|andare|vai|andiamo|passa|passiamo) senza (${STRADE})$`), CODA = new RegExp(`^(.+?) (?:senza|evitando|evita|ed evita|e evita)(?: (?:il|i|la|le|l|prendere|fare|passare))* (${STRADE})$`);
const VEDI = /^(?:mostra|mostrami|fammi vedere|fai vedere|visualizza|attiva|accendi|metti|vedi)(?: (?:la visualizzazione (?:di|del|dei|delle|degli)|i simboli (?:di|del|dei|delle|degli)))?(?: (?:i|gli|le|il|la|lo|l|un|tutti|tutte))* (.+?)(?: sulla mappa)?$/, NASCONDI = /^(?:nascondi|togli|disattiva|spegni|leva|elimina|non mostrare(?: piu)?)(?: (?:la visualizzazione (?:di|del|dei|delle|degli)|i simboli (?:di|del|dei|delle|degli)))?(?: (?:i|gli|le|il|la|lo|l|tutti|tutte))* (.+?)(?: (?:dalla|sulla) mappa)?$/, TUTTI = /^(?:punti(?: di interesse)?|poi|simboli|icone)$/;
function nuovi(t) {
  let m; const k = (x) => vicino(x);
  if (/^(?:salta|togli|annulla|elimina|cancella|leva)(?: la| l)? (?:sosta|fermata|tappa)$|^(?:niente|basta) (?:sosta|soste)$|^non (?:mi )?ferm(?:o|iamoci|arti)(?: piu)?$/.test(t)) return { az: 'salta' };
  if ((m = NIENTE.exec(t) ?? SENZA.exec(t))) return { az: 'evita', k: pagate(m[1]), si: true }; if ((m = USA.exec(t))) return { az: 'evita', k: pagate(m[1]), si: false };
  if (/\b(?:altr[oi]|divers[oi]) (?:percors[oi]|itinerar[io]+|strad[ae])\b|\b(?:un )?altra strada\b|\b(?:percorso|strada|itinerario) (?:divers[oa]|alternativ[oa])\b|^cambia (?:strada|percorso|itinerario)$|^(?:itinerari|alternative|percorsi)$/.test(t) && !/^(?:portami|vai)\b/.test(t)) return { az: 'altro' };
  if (/\b(?:curva|curve|tornante|tornanti|discesa|discese)\b/.test(t) && /^(?:quanto|quando|dove|dov|tra quanto|fra quanto|a quanto|a che distanza|ci sono|c e|che|quali|prossim[ae])\b/.test(t)) return { az: 'curva' };
  if (/\bautonomia\b|\bquanti (?:chilometri|km) (?:posso|riesco|possiamo|riusciamo|faccio ancora|mi restano nel)\b|\bbasta (?:la benzina|il gasolio|il diesel|il carburante|il pieno|il gpl|il metano)\b/.test(t)) return { az: 'autonomia' };
  if (/^(?:quant[oaie]|che)\b(?! costa\b| prezzo\b).*\b(?:carburante|benzina|gasolio|diesel|gpl|metano|litri|litro|corrente|batteria)\b|^(?:quanto|quali) (?:sto )?(?:consum\w+|sono i consumi)\b|^consumi(?: del viaggio)?$/.test(t)) return { az: 'consumo' };
  if (/^quant(?:[oi]| e)\b(?! costa (?:il |la |l )?(?:benzina|gasolio|diesel|gpl|metano|carburante)).*\b(?:cost\w+|spend\w+|spes[oaie]|pag\w+|pedaggi?o?|soldi|euro)\b/.test(t)) return { az: 'costo' };
  if ((m = NASCONDI.exec(t))) { if (TUTTI.test(m[1])) return { az: 'punti', k: '', si: false }; const x = k(m[1]); if (x) return { az: 'punti', k: x, si: false }; }
  if ((m = VEDI.exec(t))) { if (TUTTI.test(m[1])) return { az: 'punti', k: '', si: true }; const x = /^(?:mostra|visualizza|attiva|accendi|metti)/.test(t) || /sulla mappa$/.test(t) || k(m[1]) === 'semafori' ? k(m[1]) : null; if (x) return { az: 'punti', k: x, si: true }; }
  if (/^(?:ripeti|ripetimi|ripeti(?:lo)? .*|(?:che|cosa|che cosa|come) hai detto|non ho (?:sentito|capito)|dimmelo di nuovo|di nuovo)$/.test(t)) return { az: 'ripeti' }; if (/^(?:c e|ci sono|quanto|quanta|com e|come e|trovo|trovero|ce)\b.*\b(?:traffico|coda|code|rallentamenti|fila)\b|^traffico$/.test(t)) return { az: 'traffico' };
  if ((m = /^(?:quanto costa|che prezzo ha|a quanto sta|prezzo (?:del|della|dei)|prezzi (?:del|della|dei))\s+(?:(?:il|la|l|al)\s+)?(?:benzina|gasolio|diesel|gpl|metano|carburante|litro)\b/.exec(t)) || (m = /^(?:.*\s)?(?:benzinaio|distributore|benzina|gasolio|diesel|gpl|metano)\s+(?:piu economic[oa]|meno car[oa]|al prezzo piu basso|che costa meno)\b/.exec(t))) return { az: 'vicini', k: 'benzinai', primo: false, eco: true };
  if (new RegExp(`^${VERBO}(?:(?:fare|fai|facciamo|aggiungi|metti|inserisci)(?: una| un altra)? |una )?(?:sosta|fermata|tappa|pausa)$`).test(t)) return { az: 'sosta' }; if ((m = /^(?:aggiungi|metti|inserisci)(?: una)? (?:sosta|fermata|tappa) (.+)$/.exec(t)) && !SOSTA.test(t)) return k(m[1]) ? { az: 'sosta', k: k(m[1]) } : { az: 'sosta', a: m[1] };
  if ((m = SOSTA.exec(t))) { const x = m[1].trim(), y = k(x); return y ? { az: 'sosta', k: y } : /^casa(?: mia)?$/.test(x) ? { az: 'sosta', a: 'casa' } : { az: 'sosta', a: x }; }
  return null;
}
/** Sì o no, detto alla domanda appena fatta. Null se è altro. */
export function risposta(testo) {
  const t = piatto(testo).replace(/^(?:ehi |ok )?(?:partiora|parti ora)\s*/, ''); if (/^(?:no|non|niente|lascia|annulla|nemmeno|meglio di no|non importa)\b/.test(t)) return false;
  return /^(?:si|ok|okay|okei|va bene|certo|certamente|d accordo|esatto|perfetto|conferma|confermo|vai(?: pure)?$|aggiungi(?:la|lo)?|fallo|procedi|volentieri|come no|giusto|bene)\b/.test(t) ? true : null;
}
/** Che cosa vuole la persona: {az, ...}. Quello che non è un comando si cerca come luogo. */
export function capisci(testo) {
  const t = piatto(testo).replace(/^(?:ehi |ok |ciao )?(?:partiora|parti ora) (?=\S)/, '').replace(/^(?:per favore|puoi|potresti|dimmi(?: se)?|mi dici(?: se)?|sai(?: dirmi)?(?: se)?)\s+|\s+(?:per favore|grazie)$/g, ''); let m;
  if (!t) return { az: 'niente' };
  if (/^(?:aiuto|comandi|che comandi|(?:che )?(?:cosa|che cosa) (?:posso|devo) dire|quali comandi.*)$/.test(t)) return { az: 'aiuto' };
  if (/^(?:ferma|fermati|fermiamoci|termina|interrompi|annulla|stop|basta|chiudi|finisci|esci)(?: (?:il|la|lo|l|questo|questa|dal|dalla))?(?: (?:percorso|navigazione|guida|viaggio|itinerario|navigatore))?$/.test(t)) return { az: 'ferma' };
  if (/^(?:parti|partiamo|si parte|avvia|avviamo|inizia|iniziamo|comincia|andiamo|via|vai)(?: (?:ora|adesso|subito))?(?: (?:il|la|l))?(?: (?:percorso|navigazione|guida|viaggio|itinerario))?$/.test(t)) return { az: 'parti' };
  if (/^(?:muto|silenzio|zitt[oa]|non parlare(?: piu)?|(?:togli|spegni|disattiva|leva)(?: la| l)? (?:voce|audio))$/.test(t)) return { az: 'voce', si: false };
  if (/^(?:parla|torna a parlare|(?:metti|accendi|attiva|riattiva|rimetti)(?: la| l)? (?:voce|audio))$/.test(t)) return { az: 'voce', si: true };
  if (/^(?:dove (?:sono|siamo|mi trovo|ci troviamo)|(?:in )?che (?:via|strada|paese) (?:e|sono|siamo|e questa)|in (?:che|quale) (?:via|strada|paese) (?:sono|siamo|mi trovo)|come si chiama (?:questa|la) (?:via|strada))(?: (?:qui|adesso|ora))?$/.test(t)) return { az: 'dove' };
  if (/^(?:quanto (?:manca|ci vuole|ci metto|ci mettiamo|tempo|e lontano)|a che ora (?:arrivo|arriviamo|si arriva)|quando (?:arrivo|arriviamo|si arriva)|quanti chilometri)\b/.test(t) && !/\b(?:posso|riesco|possiamo|riusciamo|faccio ancora)\b/.test(t)) return { az: 'quanto' };
  if (/\b(?:non si passa|(?:strada|via) (?:e )?(?:chiusa|interrotta|bloccata|sbarrata))\b/.test(t)) return { az: 'chiusa' };
  if (/\b(?:autovelox|velox|telelaser)\b/.test(t) && !/^(?:cerca|trova|dove|mostra|nascondi|togli|visualizza|attiva|disattiva|spegni|accendi|fammi vedere)/.test(t)) return { az: 'velox' };
  if ((m = /^(?:(?:vado|andiamo|passa|metti|modalita|continuo|proseguo|prosegui)(?: a)? )?(a piedi|piedi|in moto|moto|in auto|auto|in macchina|macchina)$/.exec(t))) return { az: 'mezzo', k: /piedi/.test(m[1]) ? 'piedi' : /moto/.test(m[1]) ? 'moto' : 'auto' };
  if (/^(?:avvicina(?:ti)?|ingrandisci|zoom avanti|piu (?:vicino|grande))$/.test(t)) return { az: 'zoom', d: 1 };
  if (/^(?:allontana(?:ti)?|rimpicciolisci|zoom indietro|piu (?:lontano|piccolo))$/.test(t)) return { az: 'zoom', d: -1 };
  const n = nuovi(t); if (n) return n;
  if ((m = VAI.test(t) && CODA.exec(t))) { const r = capisci(m[1]); if (r.az === 'vai' || r.az === 'vicini') return { ...r, evita: pagate(m[2]) }; }
  if ((m = VAI.exec(t))) { const x = m[1].trim(), k = vicino(x); if (k) return { az: 'vicini', k, primo: true }; if (/^casa(?: mia)?$/.test(x)) return { az: 'vai', a: 'casa' }; if (/^(?:lavoro|ufficio|lavorare)$/.test(x)) return { az: 'vai', a: 'lavoro' }; return { az: 'vai', a: x }; }
  if ((m = CERCA.exec(t))) { const x = m[1].replace(new RegExp('^' + ART), '').trim(), k = vicino(x); return k ? { az: 'vicini', k, primo: false } : { az: 'cerca', a: x }; }
  if (/^(?:a )?casa(?: mia)?$/.test(t)) return { az: 'vai', a: 'casa' }; if (/^(?:al )?lavoro$/.test(t)) return { az: 'vai', a: 'lavoro' };
  const k = vicino(t); return k ? { az: 'vicini', k, primo: false } : { az: 'cerca', a: t };
}
export const ESEMPI = { 'Dove andare': ['Portami a casa', 'Portami a Benevento, via Roma', 'Portami a Roma senza autostrade', 'Cerca un benzinaio'], 'Durante il viaggio': ['Voglio fare una sosta in farmacia', 'Togli la sosta', 'Evita le autostrade', 'Fammi scegliere un altro percorso', 'Quanto manca?', 'C’è traffico?', 'Quanto dista la prossima curva pericolosa?', 'Ripeti', 'Ferma il percorso'], 'Soldi e carburante': ['Quanto mi costerà il viaggio?', 'Quanto carburante consumerò?', 'Quanta autonomia ho?', 'Dov’è il benzinaio più economico?'], 'Mappa e segnalazioni': ['Mostra i semafori', 'Togli i punti', 'Dove sono?', 'Segnala autovelox', 'Qui non si passa'] };

// --- ascolto ---
const Riconosce = typeof window === 'undefined' ? null : window.SpeechRecognition ?? window.webkitSpeechRecognition;
export const possibile = () => !!Riconosce;
let r = null;
export const basta = () => { try { r?.abort(); } catch { /* già fermo */ } r = null; };
/** Ascolta una frase sola. [mentre] riceve il testo provvisorio. Rifiuta con il codice dell'errore del browser. */
export function ascolta(mentre) {
  basta(); return new Promise((si, no) => {
    const io = r = new Riconosce(); io.lang = 'it-IT'; io.interimResults = true; io.maxAlternatives = 1; io.continuous = false; let testo = '', fatto = false, limite = 0;
    // si ferma a mano solo se il tempo è scaduto: gli iPhone che si interrompono a metà possono restare sordi alla volta dopo
    const chiudi = (f, x, ferma) => { if (fatto) return; fatto = true; clearTimeout(limite); if (r === io) r = null; if (ferma) try { io.stop(); } catch { /* già fermo */ } f(x); }, aspetta = (ms) => { clearTimeout(limite); limite = setTimeout(() => (testo ? chiudi(si, testo, true) : chiudi(no, 'no-speech', true)), ms); };
    io.onspeechstart = () => aspetta(12000); io.onresult = (e) => { testo = [...e.results].map((x) => x[0].transcript).join(' ').trim(); mentre(testo); aspetta(4000); if (testo && e.results[e.results.length - 1].isFinal) chiudi(si, testo); };
    io.onerror = (e) => chiudi(no, e.error); io.onend = () => (testo ? chiudi(si, testo) : chiudi(no, 'no-speech')); aspetta(8000); try { io.start(); } catch { chiudi(no, 'service-not-allowed'); }
  });
}
