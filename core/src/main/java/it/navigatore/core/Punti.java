package it.navigatore.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Punti di interesse sulla mappa: le categorie che si accendono e si spengono, unite quando si sovrappongono. Stesse regole della pagina (punti.js). */
public final class Punti {
  private Punti() { }

  /** [zoom]: ingrandimento da cui compare; [largo]: metri dal percorso in viaggio. */
  public static final class Categoria { public final String k, gruppo, uno, icona; public final double zoom, largo; Categoria(String k, String gruppo, String uno, String icona, double zoom, double largo) { this.k = k; this.gruppo = gruppo; this.uno = uno; this.icona = icona; this.zoom = zoom; this.largo = largo; } }
  private static final Categoria[] TUTTE = {
    new Categoria("farmacie", "Farmacie", "Farmacia", "farmacia", 11, 150),
    new Categoria("ospedali", "Ospedali", "Ospedale", "ospedale", 10, 300),
    new Categoria("ps", "Pronto soccorso", "Pronto soccorso", "ps", 9.5, 500),
    new Categoria("benzinai", "Benzinai", "Distributore", "carburante", 11, 90),
    new Categoria("ricarica", "Ricarica", "Ricarica elettrica", "ricarica", 11.5, 120),
    new Categoria("autovelox", "Autovelox", "Autovelox", "autovelox", 11, 25),
    new Categoria("semafori", "Semafori", "Semaforo", "semaforo", 14, 22),
    new Categoria("parcheggi", "Parcheggi", "Parcheggio", "parcheggio", 13.5, 90),
    new Categoria("aree", "Aree di servizio", "Area di servizio", "area", 9.5, 300),
    new Categoria("ristoranti", "Ristoranti", "Ristorante", "ristorante", 13.5, 70),
    new Categoria("bar", "Bar", "Bar", "bar", 13.5, 50),
    new Categoria("supermercati", "Supermercati", "Supermercato", "supermercato", 12.5, 120),
    new Categoria("bancomat", "Bancomat", "Bancomat", "bancomat", 13, 60),
    new Categoria("poste", "Poste Italiane", "Ufficio postale", "posta", 12.5, 100),
    new Categoria("intesa", "Intesa Sanpaolo", "Intesa Sanpaolo", "intesa", 12.5, 80),
    new Categoria("inpost", "InPost", "Punto InPost", "inpost", 12.5, 80),
    new Categoria("ups", "UPS", "Punto UPS", "ups", 11.5, 100),
    new Categoria("gls", "GLS", "GLS", "gls", 10, 200),
    new Categoria("brt", "BRT (Bartolini)", "BRT (Bartolini)", "brt", 10, 200),
    new Categoria("stazioni", "Stazioni", "Stazione", "stazione", 11.5, 250),
    new Categoria("chiese", "Chiese", "Chiesa", "chiesa", 13.5, 80)
  };
  public static final Map<String, Categoria> CATEGORIE = new LinkedHashMap<>();
  static { for (Categoria c : TUTTE) CATEGORIE.put(c.k, c); }
  /** Categorie che la mappa disegna da sé. */
  public static final Map<String, String> ALTRE = new LinkedHashMap<>();
  static { for (String[] a : new String[][]{{"fermate", "Fermate bus"}, {"pizzerie", "Pizzerie"}, {"tabacchi", "Tabacchi"}, {"negozi", "Negozi"}, {"commerciali", "Centri commerciali"}, {"iscritti", "Dagli iscritti"}}) ALTRE.put(a[0], a[1]); }
  /** Nel menu: il nome del gruppo e poi le sue categorie. */
  public static final String[][] GRUPPI = {
    {"In viaggio", "benzinai", "semafori", "stazioni", "autovelox", "ricarica", "parcheggi", "aree", "fermate"},
    {"Emergenza", "farmacie", "ospedali", "ps"},
    {"Banca, posta e pacchi", "bancomat", "intesa", "poste", "inpost", "ups", "gls", "brt"},
    {"Mangiare", "ristoranti", "pizzerie", "bar"},
    {"Negozi e servizi", "supermercati", "commerciali", "negozi", "tabacchi", "chiese", "iscritti"}
  };
  /** Chi resta quando due simboli si coprono: prima le emergenze. */
  public static final List<String> ORDINE = Arrays.asList("ps", "ospedali", "farmacie", "autovelox", "benzinai", "ricarica", "stazioni", "semafori", "aree", "parcheggi", "poste", "intesa", "inpost", "ups", "gls", "brt", "bancomat", "supermercati", "chiese", "ristoranti", "bar");
  public static final List<String> ACCESE = Arrays.asList("benzinai", "semafori", "stazioni", "autovelox", "aree", "parcheggi", "bar", "ps"), FERMI = Arrays.asList("semafori", "autovelox");
  public static final int[] RAGGI = {1, 5, 10, 25};
  public static final int MASSIMO = 26, PASSO = 4;
  /** Il disegno di ogni simbolo: categoria, fondo, bordo, tratto, spessore, pieno, raggio degli angoli, disegno in un quadrato di 26. */
  public static final String[][] SEGNI = {
    {"farmacie", "#00803f", "#fff", "#fff", "2.2", "none", "7", "M13 7.500v11M7.500 13h11"},
    {"ospedali", "#c8171e", "#fff", "#fff", "2.2", "none", "7", "M9 7.500v11M17 7.500v11M9 13h8"},
    {"ps", "#fff", "#c8171e", "#c8171e", "4.2", "none", "7", "M13 8v10M8 13h10"},
    {"benzinai", "#c2570c", "#fff", "#fff", "2", "none", "7", "M8 19V8.500A1.500 1.500 0 0 1 9.500 7h4A1.500 1.500 0 0 1 15 8.500V19M7 19h9M8 12h7M15 11.500h1.500a1.500 1.500 0 0 1 1.500 1.500v2.500a1 1 0 0 0 2 0V10l-2-2"},
    {"ricarica", "#00798c", "#fff", "#fff", "1.4", "#fff", "7", "M14.500 6.500L8.500 14h4l-1 5.500 6-7.500h-4z"},
    {"autovelox", "#fff", "#c8171e", "#14202b", "1.2", "#14202b", "12", "M7.500 10.500h7.500v5.500H7.500zM15 12.200l4.500-2v6l-4.500-2z"},
    {"semafori", "#2b3540", "#fff", "#fff", "2.2", "none", "7", "M11.500 5.800h3a2 2 0 0 1 2 2v10.400a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2V7.800a2 2 0 0 1 2-2zM13 9.300v.01M13 13v.01M13 16.700v.01"},
    {"parcheggi", "#0b4ea2", "#fff", "#fff", "2.4", "none", "7", "M10 19V7.500h4a3.200 3.200 0 0 1 0 6.500h-4"},
    {"aree", "#124e57", "#fff", "#fff", "2", "none", "7", "M6.500 9.500h13M8.500 9.500V19M17.500 9.500V19M11 19v-4.500h4V19"},
    {"ristoranti", "#94690a", "#fff", "#fff", "1.9", "none", "7", "M8 7v4a2 2 0 0 0 4 0V7M10 7v12.500M17.500 19.500V7c-2 1-2.600 3.800-2.600 6.200h2.600"},
    {"bar", "#6b4226", "#fff", "#fff", "2", "none", "7", "M7.500 10.500h8.500v5a3 3 0 0 1-3 3h-2.500a3 3 0 0 1-3-3zM16 11.700h1.300a2 2 0 0 1 0 4H16M10.200 7.800v-.9M13.300 7.800v-.9"},
    {"supermercati", "#547000", "#fff", "#fff", "2", "none", "7", "M6.500 8h2l1.600 7.500h7.200L19 10H9M11 18.800v.01M16.300 18.800v.01"},
    {"bancomat", "#465aa5", "#fff", "#fff", "2", "none", "7", "M17 9a4.800 4.800 0 1 0 0 8M7 11.700h7M7 14.300h6.500"},
    {"intesa", "#00713d", "#fff", "#fff", "1.9", "none", "7", "M6.500 11L13 6.500 19.500 11zM8.500 11v6M13 11v6M17.500 11v6M6.500 19h13"},
    {"inpost", "#ffcd00", "#fff", "#14202b", "2.6", "none", "7", "M7.500 11.500v6M7.500 8v.01M12 17.500v-6M12 14.300a3 3 0 0 1 6 0v3.200"},
    {"ups", "#4b2a14", "#fff", "#ffc52e", "1.8", "none", "7", "M5 9v5.500a2 2 0 0 0 4 0V9M11.300 17V9h2a2.200 2.200 0 0 1 0 4.500h-2M21 10.300c-.4-.8-1.100-1.200-1.900-1.200-1.100 0-1.900.7-1.900 1.800 0 2.500 4 1.700 4 4.200 0 1.200-.9 1.900-2.100 1.900-1 0-1.800-.5-2.100-1.300"},
    {"gls", "#061ab1", "#fff", "#ffd100", "1.8", "none", "7", "M9 10.400A2.400 2.400 0 0 0 4.600 11.600v2.700a2.300 2.300 0 0 0 4.600 0V13.300H7.400M11.800 9v8h3.200M21 10.300c-.4-.8-1.100-1.200-1.900-1.200-1.100 0-1.900.7-1.900 1.800 0 2.500 4 1.700 4 4.200 0 1.200-.9 1.900-2.100 1.900-1 0-1.800-.5-2.100-1.300"},
    {"brt", "#c4002b", "#fff", "#fff", "1.8", "none", "7", "M4.800 17V9h2.100a1.900 1.900 0 0 1 0 3.800H4.800M6.900 12.800h.4a2.100 2.100 0 0 1 0 4.200H4.800M11.500 17V9h2a2.100 2.100 0 0 1 0 4.200h-2M13.500 13.200L15.500 17M17 9h4.600M19.300 9v8"},
    {"stazioni", "#39597a", "#fff", "#fff", "2.2", "none", "7", "M11 6.500h4a2.500 2.500 0 0 1 2.500 2.500v5a2.500 2.500 0 0 1-2.500 2.500h-4a2.500 2.500 0 0 1-2.500-2.500V9a2.500 2.500 0 0 1 2.500-2.500zM9 12h8M9.500 19.500l1.500-2.500M16.500 19.500L15 17"},
    {"fermate", "#1f7ab5", "#fff", "#fff", "2.2", "none", "7", "M9.500 6.800h7a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2h-7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2zM7.500 12.300h11M9.500 17v2M16.500 17v2"},
    {"pizzerie", "#b3261e", "#fff", "#fff", "2", "none", "7", "M6.500 9.500c4-3 9-3 13 0L13 20zM11.500 11.500v.1M14.500 11.800v.1M13 15v.1"},
    {"commerciali", "#7a3fa0", "#fff", "#fff", "2.2", "none", "7", "M7.500 10h11l-.8 9H8.300zM10.200 12V9a2.800 2.800 0 0 1 5.600 0v3"},
    {"negozi", "#a0326f", "#fff", "#fff", "2", "none", "7", "M7.500 7.500h11l1.300 4H6.200zM7.800 12v7h10.400v-7M11.500 19v-4h3v4"},
    {"tabacchi", "#1d2b3a", "#fff", "#fff", "3", "none", "7", "M8 8.500h10M13 8.500v10.500"},
    {"iscritti", "#0a7d74", "#fff", "#fff", "2.2", "none", "12", "M13 7.500a2.700 2.700 0 1 1 0 5.400 2.700 2.700 0 0 1 0-5.400zM8 19a5 5 0 0 1 10 0"},
    {"poste", "#ffd21f", "#fff", "#14202b", "1.9", "none", "7", "M7 9h12v8.500H7zM7 9.500l6 4.500 6-4.500"},
    {"chiese", "#6d5a86", "#fff", "#fff", "1.9", "none", "7", "M13 5.500v4M11.200 7h3.600M8 19.500v-6l5-4 5 4v6zM13 19.500v-3"}
  };
  public static String nome(String k) { Categoria c = CATEGORIE.get(k); return c != null ? c.gruppo : ALTRE.getOrDefault(k, k); }

  /** Un punto. [x0] e [y0]: dove cade sullo schermo; [m]: quanto dista; [at]: a che punto del percorso. */
  public static final class Punto {
    public final String k; public final double lat, lon; public String nome = "", via = "", comune = "", telefono = "", orari = "", altro = "", testo = "", sotto = "";
    public double x0, y0, m, at; public boolean solo, accesa, spenta, archivio; public int limite; public Object x;
    public Punto(String k, double lat, double lon, String nome) { this.k = k; this.lat = lat; this.lon = lon; this.nome = nome; }
  }
  /** Un simbolo sulla mappa, con tutti i punti che raccoglie. */
  public static final class Gruppo { public final String k; public final double x, y; public final List<Punto> tutti = new ArrayList<>(); double[][] r; Gruppo(Punto p) { k = p.k; x = p.x0; y = p.y0; tutti.add(p); } }

  /** Il nome del quadrato di un quarto di grado in cui cade un posto. */
  public static String quadrato(double la, double lo) { return (int) Math.floor(la * PASSO) + "_" + (int) Math.floor(lo * PASSO); }
  public static List<String> intorno(double la, double lo, double raggio) {
    double a = raggio / 111000, o = a / Math.cos(Math.toRadians(la)); List<String> l = new ArrayList<>();
    for (int y = (int) Math.floor((la - a) * PASSO); y <= (int) Math.floor((la + a) * PASSO); y++) for (int x = (int) Math.floor((lo - o) * PASSO); x <= (int) Math.floor((lo + o) * PASSO); x++) l.add(y + "_" + x);
    return l;
  }
  private static final Pattern NON_PS = Pattern.compile("social|veterin", Pattern.CASE_INSENSITIVE);
  private static String c(String[] d, int i) { return d.length > i ? d[i] : ""; }
  /** Un quadrato dell'elenco, come lo scrive tools/punti.py. */
  public static List<Punto> apri(String t) {
    String[] l = t.split("\n"), q = l[0].split("\\|"), comuni = l[1].split("\\|", -1); double s = Double.parseDouble(q[1]), w = Double.parseDouble(q[2]); List<Punto> o = new ArrayList<>();
    for (int i = 2; i < l.length; i++) {
      String[] d = l[i].split("\t", -1);
      if (d[0].equals("semafori")) { for (String x : d[1].split(";")) { String[] ab = x.split(","); o.add(new Punto("semafori", s + Double.parseDouble(ab[0]) / 1e5, w + Double.parseDouble(ab[1]) / 1e5, "Semaforo")); } continue; }
      if (!CATEGORIE.containsKey(d[0]) || d[0].equals("ps") && NON_PS.matcher(d[3]).find()) continue;
      Punto p = new Punto(d[0], s + Double.parseDouble(d[1]) / 1e5, w + Double.parseDouble(d[2]) / 1e5, d[3]); p.via = c(d, 4); String n = c(d, 5); if (!n.isEmpty()) { int k = Integer.parseInt(n.trim()); if (k < comuni.length) p.comune = comuni[k]; } p.telefono = c(d, 6); p.orari = c(d, 7); p.altro = c(d, 8); o.add(p);
    }
    return o;
  }

  private static boolean tocca(double[] a, double[] b) { return a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3]; }
  /**
   * Che cosa si disegna. I vicini della stessa categoria diventano un simbolo solo con il numero; semafori, autovelox e farmacie aperte restano singoli.
   * In tutto non se ne vedono più di [max]: prima un po' di posto a ogni categoria accesa, poi quello che resta alle più importanti.
   */
  public static List<Gruppo> raduna(Collection<Punto> l, int max, double lato) {
    Map<String, List<Punto>> per = new LinkedHashMap<>(); for (String k : ORDINE) per.put(k, new ArrayList<>()); for (Punto x : l) per.get(x.k).add(x);
    int quante = 0; for (List<Punto> v : per.values()) if (!v.isEmpty()) quante++; int tetto = quante > 1 ? Math.max(6, (int) Math.round(max * .4)) : max; List<Gruppo> messi = new ArrayList<>(); List<List<Gruppo>> pronti = new ArrayList<>();
    for (Map.Entry<String, List<Punto>> e : per.entrySet()) {
      List<Gruppo> g = new ArrayList<>(); Map<Long, List<Gruppo>> q = new HashMap<>(); boolean fermo = FERMI.contains(e.getKey()); e.getValue().sort((a, b) -> a.accesa != b.accesa ? a.accesa ? -1 : 1 : Double.compare(a.m, b.m)); // i più vicini fanno da centro
      for (Punto x : e.getValue()) {
        long i = (long) Math.floor(x.x0 / lato), j = (long) Math.floor(x.y0 / lato); Gruppo v = null;
        if (!x.solo && !fermo) for (int a = -1; a < 2 && v == null; a++) for (int b = -1; b < 2 && v == null; b++) for (Gruppo y : q.getOrDefault((i + a) * 9999 + j + b, new ArrayList<>())) if (Math.hypot(y.x - x.x0, y.y - x.y0) < lato) { v = y; break; }
        if (v != null) { v.tutti.add(x); continue; } Gruppo n = new Gruppo(x); g.add(n); if (!x.solo) q.computeIfAbsent(i * 9999 + j, z -> new ArrayList<>()).add(n);
      }
      pronti.add(g);
    }
    for (int fino : quante > 1 ? new int[]{Math.max(2, max / quante), tetto} : new int[]{max}) for (List<Gruppo> g : pronti) {
      int n = 0; for (Gruppo y : g) if (y.r != null) n++;
      for (Gruppo y : g) {
        if (messi.size() >= max || n >= fino) break; if (y.r != null) continue; boolean m = y.tutti.size() > 1; double[] base = {y.x - 17, y.y - (m ? 25 : 17), y.x + (m ? 25 : 17), y.y + 17}; double[][] r = !y.tutti.get(0).testo.isEmpty() && !m ? new double[][]{base, {y.x - 22, y.y + 14, y.x + 22, y.y + 32}} : new double[][]{base};
        boolean urta = false; for (Gruppo o : messi) for (double[] a : o.r) for (double[] b : r) if (tocca(a, b)) urta = true; if (urta) continue; y.r = r; messi.add(y); n++;
      }
    }
    return messi;
  }
  /** In viaggio i simboli stanno fermi sulla strada: uno per volta, senza ammucchiarsi. Ogni punto ha già il suo [at]. */
  public static List<Punto> sfoltisci(List<Punto> l, double passo) {
    List<Punto> o = new ArrayList<>(), s = new ArrayList<>(l); s.sort((a, b) -> { int k = Integer.compare(ORDINE.indexOf(a.k), ORDINE.indexOf(b.k)); return k != 0 ? k : Double.compare(a.at, b.at); });
    for (Punto x : s) { boolean vicino = false; for (Punto y : o) if (Math.abs(y.at - x.at) < 400 && Geo.dist(y.lat, y.lon, x.lat, x.lon) < (x.k.equals(y.k) ? passo * 1.6 : passo)) { vicino = true; break; } if (!vicino) o.add(x); }
    o.sort((a, b) -> Double.compare(a.at, b.at)); return o;
  }

  private static final String[][] GIORNI = {{"Mo", "lun"}, {"Tu", "mar"}, {"We", "mer"}, {"Th", "gio"}, {"Fr", "ven"}, {"Sa", "sab"}, {"Su", "dom"}, {"PH", "festivi"}, {"SH", "vacanze"}};
  /** Gli orari come li scrive OpenStreetMap, letti in italiano; se la scrittura è complicata non si mostra niente. */
  public static String orari(String t) {
    if (t == null || t.isEmpty()) return ""; String s = t.trim(); if (s.matches("24/7|Mo-Su 00:00-24:00")) return "Sempre aperto"; if (s.matches("Mo-Su (off|closed)")) return "Risulta chiuso tutti i giorni";
    if (Pattern.compile("[a-z]{3,}|\"|\\[|\\|\\|").matcher(t.replaceAll("\\boff\\b|\\bclosed\\b", "")).find()) return ""; for (String[] g : GIORNI) t = t.replaceAll("\\b" + g[0] + "\\b", g[1]);
    t = t.replaceAll("\\boff\\b|\\bclosed\\b", "chiuso").replaceAll("([a-z]),(?=[a-z])", "$1, ").replaceAll("\\b0(\\d:\\d\\d)", "$1").replaceAll("\\s*;\\s*", ", ").replaceAll("(\\d)\\s*,\\s*(\\d)", "$1 e $2"); return t.isEmpty() ? t : t.substring(0, 1).toUpperCase() + t.substring(1);
  }
}
