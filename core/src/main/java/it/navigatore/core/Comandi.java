package it.navigatore.core;

import java.text.Normalizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Comandi a voce: dal testo riconosciuto a che cosa fare. Stesse regole della pagina web (comandi.js), provate a confronto con lei. */
public final class Comandi {
  private Comandi() { }

  /** Che cosa vuole la persona: [az] che cosa fare, [a] dove o che cosa cercare, [k] categoria o mezzo, [evita] autostrade o caselli. */
  public static final class Comando {
    public final String az; public String a = "", k = "", evita = ""; public boolean si, primo, eco; public int d;
    Comando(String az) { this.az = az; }
    Comando a(String v) { a = v; return this; }
    Comando k(String v) { k = v; return this; }
    Comando si(boolean v) { si = v; return this; }
    Comando primo(boolean v) { primo = v; return this; }
    Comando d(int v) { d = v; return this; }
    Comando eco() { eco = true; return this; }
    Comando evita(String v) { evita = v; return this; }
    @Override public String toString() { return az + " a=" + a + " k=" + k + " si=" + si + " primo=" + primo + " eco=" + eco + " d=" + d + " evita=" + evita; }
  }

  public static String piatto(String t) { return Normalizer.normalize(t.toLowerCase(java.util.Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replaceAll("[^a-z0-9]+", " ").trim(); }
  private static Pattern p(String s) { return Pattern.compile(s); }
  private static final String[][] VOCI = {
    {"benzinai", "benzinai|benzinaio|distributore|distributori|benzina|gasolio|diesel|carburante|rifornimento|fare benzina|fare rifornimento|stazione di servizio|stazioni di servizio|pompa di benzina"},
    {"farmacie", "farmacia|farmacie"},
    {"bar", "bar|caffe|un caffe"},
    {"pizzerie", "pizzeria|pizzerie|pizza"},
    {"ristoranti", "ristorante|ristoranti|mangiare|trattoria"},
    {"commerciali", "centro commerciale|centri commerciali"},
    {"parcheggi", "parcheggio|parcheggi|parcheggiare"},
    {"tabacchi", "tabacchi|tabaccaio|tabaccheria|tabaccherie|sigarette"},
    {"stazioni", "stazione|stazioni|stazione dei treni|stazione ferroviaria|treno"},
    {"fermate", "fermata|fermate|fermata dell autobus|fermata autobus|fermata del pullman|autobus|pullman|fermate del bus|fermate dell autobus|fermate degli autobus|fermate bus|fermata del bus|fermata bus"},
    {"negozi", "negozio|negozi"},
    {"ricarica", "colonnina|colonnine|ricarica|ricaricare|colonnina di ricarica"},
    {"ps", "pronto soccorso"},
    {"ospedali", "ospedale|ospedali"},
    {"supermercati", "supermercato|supermercati|spesa"},
    {"bancomat", "bancomat|sportello bancomat|prelevare|contanti"},
    {"poste", "poste|posta|ufficio postale|uffici postali|poste italiane"},
    {"aree", "area di servizio|aree di servizio|autogrill|area di sosta|aree di sosta"},
    {"chiese", "chiesa|chiese"},
    {"intesa", "intesa san paolo|banca intesa|intesa sanpaolo"},
    {"inpost", "inpost|in post"},
    {"ups", "ups"},
    {"gls", "gls"},
    {"brt", "brt|bartolini"},
    {"semafori", "semaforo|semafori"},
    {"autovelox", "autovelox|velox"}
  };
  private static final Pattern[] VICINI = new Pattern[VOCI.length];
  static { for (int i = 0; i < VOCI.length; i++) VICINI[i] = p("^(?:" + VOCI[i][1] + ")$"); }
  private static final String ART = "(?:(?:il|lo|la|l|i|gli|le|un|uno|una|del|della|dei|delle|qualche|di|per)\\s+)*";
  private static final Pattern VAI = p("^(?:portami|portaci|vai|andiamo|naviga|guidami|accompagnami|voglio andare|vorrei andare|devo andare|dobbiamo andare|fammi andare|imposta (?:la )?destinazione|destinazione|percorso|strada|indicazioni|come (?:arrivo|si arriva))\\s+(?:(?:a|ad|al|allo|alla|all|ai|agli|alle|in|nel|nello|nella|nell|verso|da|dal|dallo|dalla|dall|per|fino)\\s+)*(?:(?:il|lo|la|l)\\s+)?(.+)$");
  private static final Pattern CERCA = p("^(?:cerca|cercami|cerchiamo|trova|trovami|mostrami|fammi vedere|dov e|dove si trova|dove sta|dove c e|dove sono|c e|ho bisogno di|mi serve|voglio|vorrei|devo)\\s+(.+)$");
  private static final Pattern CONTORNO = p("\\s*\\b(?:piu vicin[oaie]|qui vicino|vicin[oaie](?: a me)?|qui intorno|nei dintorni|in zona|nelle vicinanze|qui|apert[oaie]|di turno|adesso|ora)\\b"), CAPO = p("^" + ART);
  /** La categoria di posti nominata, oppure null. */
  static String vicino(String t) { String s = CAPO.matcher(CONTORNO.matcher(t).replaceAll("")).replaceFirst("").trim(); for (int i = 0; i < VICINI.length; i++) if (VICINI[i].matcher(s).find()) return VOCI[i][0]; return null; }

  // --- soste, strade da evitare, costi, simboli sulla mappa, curve ---
  private static final String VERBO = "(?:(?:voglio|vorrei|vogliamo|vorremmo|devo|dobbiamo|posso|possiamo|mi puoi|ci puoi|puoi) )?";
  private static final String A_UN = "(?:(?:a|ad|al|allo|alla|all|ai|in|nel|nella|nell|da|dal|dallo|dalla|dall|per|presso|il|lo|la|l|un|uno|una|primo|prima|prossimo|prossima)\\s+)+";
  private static final Pattern SOSTA = p("^" + VERBO + "(?:(?:fare|fai|fammi fare|facciamo|aggiungi|aggiungere|metti|mettere|inserisci|prevedi)(?: (?:una|un altra|la))? (?:sosta|fermata|tappa)|fermarmi|fermarci|fermati|fermiamoci|mi fermo|ci fermiamo|sosta|tappa|passare|passa|passiamo|(?:una|un altra) (?:sosta|fermata|tappa)) " + A_UN + "(.+)$");
  private static final String STRADE = "(?:autostrad[ae]|pedaggi[o]?|casell[oi]|strade a pagamento)";
  private static final Pattern NIENTE = p("^" + VERBO + "(?:evita|evitare|evitiamo|evitami|niente|senza|togli|non (?:prendere|fare|usare|voglio(?: fare| prendere)?|voglio l)|esci dall|usciamo dall)(?: (?:il|i|la|le|l|dall))?(?: (?:percorso|strada))?(?: senza)? (" + STRADE + ")$"), USA = p("^" + VERBO + "(?:usa|usare|prendi|prendere|prendiamo|torna in|riprendi|fai|passa per|vanno bene|va bene|permetti)(?: (?:il|i|la|le|l|anche))* (" + STRADE + ")$"), SENZA = p("^" + VERBO + "(?:un |una |il |la )?(?:percorso|strada|itinerario|andare|vai|andiamo|passa|passiamo) senza (" + STRADE + ")$"), CODA = p("^(.+?) (?:senza|evitando|evita|ed evita|e evita)(?: (?:il|i|la|le|l|prendere|fare|passare))* (" + STRADE + ")$");
  private static final Pattern VEDI = p("^(?:mostra|mostrami|fammi vedere|fai vedere|visualizza|attiva|accendi|metti|vedi)(?: (?:la visualizzazione (?:di|del|dei|delle|degli)|i simboli (?:di|del|dei|delle|degli)))?(?: (?:i|gli|le|il|la|lo|l|un|tutti|tutte))* (.+?)(?: sulla mappa)?$"), NASCONDI = p("^(?:nascondi|togli|disattiva|spegni|leva|elimina|non mostrare(?: piu)?)(?: (?:la visualizzazione (?:di|del|dei|delle|degli)|i simboli (?:di|del|dei|delle|degli)))?(?: (?:i|gli|le|il|la|lo|l|tutti|tutte))* (.+?)(?: (?:dalla|sulla) mappa)?$"), TUTTI = p("^(?:punti(?: di interesse)?|poi|simboli|icone)$");
  private static String pagate(String t) { return p("pedagg|casell|pagamento").matcher(t).find() ? "caselli" : "autostrade"; }
  private static boolean c(String t, String r) { return p(r).matcher(t).find(); }
  private static Matcher m(Pattern p, String t) { Matcher m = p.matcher(t); return m.find() ? m : null; }
  private static Comando az(String s) { return new Comando(s); }

  private static Comando nuovi(String t) {
    Matcher m; String x;
    if (c(t, "^(?:salta|togli|annulla|elimina|cancella|leva)(?: la| l)? (?:sosta|fermata|tappa)$|^(?:niente|basta) (?:sosta|soste)$|^non (?:mi )?ferm(?:o|iamoci|arti)(?: piu)?$")) return az("salta");
    if ((m = m(NIENTE, t)) != null || (m = m(SENZA, t)) != null) return az("evita").k(pagate(m.group(1))).si(true);
    if ((m = m(USA, t)) != null) return az("evita").k(pagate(m.group(1))).si(false);
    if (c(t, "\\b(?:altr[oi]|divers[oi]) (?:percors[oi]|itinerar[io]+|strad[ae])\\b|\\b(?:un )?altra strada\\b|\\b(?:percorso|strada|itinerario) (?:divers[oa]|alternativ[oa])\\b|^cambia (?:strada|percorso|itinerario)$|^(?:itinerari|alternative|percorsi)$") && !c(t, "^(?:portami|vai)\\b")) return az("altro");
    if (c(t, "\\b(?:curva|curve|tornante|tornanti|discesa|discese)\\b") && c(t, "^(?:quanto|quando|dove|dov|tra quanto|fra quanto|a quanto|a che distanza|ci sono|c e|che|quali|prossim[ae])\\b")) return az("curva");
    if (c(t, "\\bautonomia\\b|\\bquanti (?:chilometri|km) (?:posso|riesco|possiamo|riusciamo|faccio ancora|mi restano nel)\\b|\\bbasta (?:la benzina|il gasolio|il diesel|il carburante|il pieno|il gpl|il metano)\\b")) return az("autonomia");
    if (c(t, "^(?:quant[oaie]|che)\\b(?! costa\\b| prezzo\\b).*\\b(?:carburante|benzina|gasolio|diesel|gpl|metano|litri|litro|corrente|batteria)\\b|^(?:quanto|quali) (?:sto )?(?:consum\\w+|sono i consumi)\\b|^consumi(?: del viaggio)?$")) return az("consumo");
    if (c(t, "^quant(?:[oi]| e)\\b(?! costa (?:il |la |l )?(?:benzina|gasolio|diesel|gpl|metano|carburante)).*\\b(?:cost\\w+|spend\\w+|spes[oaie]|pag\\w+|pedaggi?o?|soldi|euro)\\b")) return az("costo");
    if ((m = m(NASCONDI, t)) != null) { if (TUTTI.matcher(m.group(1)).find()) return az("punti").si(false); if ((x = vicino(m.group(1))) != null) return az("punti").k(x).si(false); }
    if ((m = m(VEDI, t)) != null) { if (TUTTI.matcher(m.group(1)).find()) return az("punti").si(true); x = vicino(m.group(1)); if (x != null && (c(t, "^(?:mostra|visualizza|attiva|accendi|metti)") || c(t, "sulla mappa$") || x.equals("semafori"))) return az("punti").k(x).si(true); }
    if (c(t, "^(?:ripeti|ripetimi|ripeti(?:lo)? .*|(?:che|cosa|che cosa|come) hai detto|non ho (?:sentito|capito)|dimmelo di nuovo|di nuovo)$")) return az("ripeti");
    if (c(t, "^(?:c e|ci sono|quanto|quanta|com e|come e|trovo|trovero|ce)\\b.*\\b(?:traffico|coda|code|rallentamenti|fila)\\b|^traffico$")) return az("traffico");
    if (c(t, "^(?:quanto costa|che prezzo ha|a quanto sta|prezzo (?:del|della|dei)|prezzi (?:del|della|dei))\\s+(?:(?:il|la|l|al)\\s+)?(?:benzina|gasolio|diesel|gpl|metano|carburante|litro)\\b") || c(t, "^(?:.*\\s)?(?:benzinaio|distributore|benzina|gasolio|diesel|gpl|metano)\\s+(?:piu economic[oa]|meno car[oa]|al prezzo piu basso|che costa meno)\\b")) return az("vicini").k("benzinai").primo(false).eco();
    if (c(t, "^" + VERBO + "(?:(?:fare|fai|facciamo|aggiungi|metti|inserisci)(?: una| un altra)? |una )?(?:sosta|fermata|tappa|pausa)$")) return az("sosta");
    if ((m = m(p("^(?:aggiungi|metti|inserisci)(?: una)? (?:sosta|fermata|tappa) (.+)$"), t)) != null && !SOSTA.matcher(t).find()) return (x = vicino(m.group(1))) != null ? az("sosta").k(x) : az("sosta").a(m.group(1));
    if ((m = m(SOSTA, t)) != null) { String y = m.group(1).trim(); return (x = vicino(y)) != null ? az("sosta").k(x) : c(y, "^casa(?: mia)?$") ? az("sosta").a("casa") : az("sosta").a(y); }
    return null;
  }

  /** Sì o no, detto alla domanda appena fatta. Null se è altro. */
  public static Boolean risposta(String testo) {
    String t = piatto(testo).replaceFirst("^(?:ehi |ok )?(?:partiora|parti ora)\\s*", "");
    if (c(t, "^(?:no|non|niente|lascia|annulla|nemmeno|meglio di no|non importa)\\b")) return false;
    return c(t, "^(?:si|ok|okay|okei|va bene|certo|certamente|d accordo|esatto|perfetto|conferma|confermo|vai(?: pure)?$|aggiungi(?:la|lo)?|fallo|procedi|volentieri|come no|giusto|bene)\\b") ? true : null;
  }

  /** Quello che non è un comando si cerca come luogo. */
  public static Comando capisci(String testo) {
    String t = piatto(testo).replaceFirst("^(?:ehi |ok |ciao )?(?:partiora|parti ora) (?=\\S)", "").replaceAll("^(?:per favore|puoi|potresti|dimmi(?: se)?|mi dici(?: se)?|sai(?: dirmi)?(?: se)?)\\s+|\\s+(?:per favore|grazie)$", ""); Matcher m;
    if (t.isEmpty()) return az("niente");
    if (c(t, "^(?:aiuto|comandi|che comandi|(?:che )?(?:cosa|che cosa) (?:posso|devo) dire|quali comandi.*)$")) return az("aiuto");
    if (c(t, "^(?:ferma|fermati|fermiamoci|termina|interrompi|annulla|stop|basta|chiudi|finisci|esci)(?: (?:il|la|lo|l|questo|questa|dal|dalla))?(?: (?:percorso|navigazione|guida|viaggio|itinerario|navigatore))?$")) return az("ferma");
    if (c(t, "^(?:parti|partiamo|si parte|avvia|avviamo|inizia|iniziamo|comincia|andiamo|via|vai)(?: (?:ora|adesso|subito))?(?: (?:il|la|l))?(?: (?:percorso|navigazione|guida|viaggio|itinerario))?$")) return az("parti");
    if (c(t, "^(?:muto|silenzio|zitt[oa]|non parlare(?: piu)?|(?:togli|spegni|disattiva|leva)(?: la| l)? (?:voce|audio))$")) return az("voce").si(false);
    if (c(t, "^(?:parla|torna a parlare|(?:metti|accendi|attiva|riattiva|rimetti)(?: la| l)? (?:voce|audio))$")) return az("voce").si(true);
    if (c(t, "^(?:dove (?:sono|siamo|mi trovo|ci troviamo)|(?:in )?che (?:via|strada|paese) (?:e|sono|siamo|e questa)|in (?:che|quale) (?:via|strada|paese) (?:sono|siamo|mi trovo)|come si chiama (?:questa|la) (?:via|strada))(?: (?:qui|adesso|ora))?$")) return az("dove");
    if (c(t, "^(?:quanto (?:manca|ci vuole|ci metto|ci mettiamo|tempo|e lontano)|a che ora (?:arrivo|arriviamo|si arriva)|quando (?:arrivo|arriviamo|si arriva)|quanti chilometri)\\b") && !c(t, "\\b(?:posso|riesco|possiamo|riusciamo|faccio ancora)\\b")) return az("quanto");
    if (c(t, "\\b(?:non si passa|(?:strada|via) (?:e )?(?:chiusa|interrotta|bloccata|sbarrata))\\b")) return az("chiusa");
    if (c(t, "\\b(?:autovelox|velox|telelaser)\\b") && !c(t, "^(?:cerca|trova|dove|mostra|nascondi|togli|visualizza|attiva|disattiva|spegni|accendi|fammi vedere)")) return az("velox");
    if ((m = m(p("^(?:(?:vado|andiamo|passa|metti|modalita|continuo|proseguo|prosegui)(?: a)? )?(a piedi|piedi|in moto|moto|in auto|auto|in macchina|macchina)$"), t)) != null) return az("mezzo").k(m.group(1).contains("piedi") ? "piedi" : m.group(1).contains("moto") ? "moto" : "auto");
    if (c(t, "^(?:avvicina(?:ti)?|ingrandisci|zoom avanti|piu (?:vicino|grande))$")) return az("zoom").d(1);
    if (c(t, "^(?:allontana(?:ti)?|rimpicciolisci|zoom indietro|piu (?:lontano|piccolo))$")) return az("zoom").d(-1);
    Comando n = nuovi(t); if (n != null) return n;
    if (VAI.matcher(t).find() && (m = m(CODA, t)) != null) { Comando r = capisci(m.group(1)); if (r.az.equals("vai") || r.az.equals("vicini")) return r.evita(pagate(m.group(2))); }
    String x, k;
    if ((m = m(VAI, t)) != null) { x = m.group(1).trim(); if ((k = vicino(x)) != null) return az("vicini").k(k).primo(true); if (c(x, "^casa(?: mia)?$")) return az("vai").a("casa"); if (c(x, "^(?:lavoro|ufficio|lavorare)$")) return az("vai").a("lavoro"); return az("vai").a(x); }
    if ((m = m(CERCA, t)) != null) { x = CAPO.matcher(m.group(1)).replaceFirst("").trim(); return (k = vicino(x)) != null ? az("vicini").k(k).primo(false) : az("cerca").a(x); }
    if (c(t, "^(?:a )?casa(?: mia)?$")) return az("vai").a("casa"); if (c(t, "^(?:al )?lavoro$")) return az("vai").a("lavoro");
    return (k = vicino(t)) != null ? az("vicini").k(k).primo(false) : az("cerca").a(t);
  }
}
