package it.navigatore.core;

import java.text.Normalizer;
import java.util.*;
import java.util.function.ToDoubleBiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * I conti del veicolo: consumo stimato, prezzi, spese, autonomia, importazione. Stesse regole e stesse righe della pagina web (veicolo.js), perché la copia su Google Drive è una sola.
 * Un veicolo e una spesa sono mappe JSON con le stesse lettere della pagina. Tutto è una stima fatta con GPS, velocità e tipo di strada: niente arriva dalla centralina.
 */
public final class Veicoli {
  private Veicoli() {}
  public static final String[] ALIMENTAZIONI = {"Benzina", "Diesel", "GPL", "Metano", "Ibrida benzina", "Ibrida diesel", "Ibrida con la spina", "Elettrica"};
  private static final int[] PREZZO = {0, 1, 2, 3, 0, 1, 0, -1};
  public static final Map<String, String> TIPI = new LinkedHashMap<>(), GRUPPO = new HashMap<>();
  static { String[] t = {"t", "Tagliando", "Manutenzione", "r", "Riparazione", "Manutenzione", "g", "Gomme", "Manutenzione", "v", "Revisione", "Revisione", "b", "Bollo", "Bollo", "a", "Assicurazione", "Assicurazione", "x", "Altro", "Altro", "c", "Carburante", "Carburante"}; for (int i = 0; i < t.length; i += 3) { TIPI.put(t[i], t[i + 1]); GRUPPO.put(t[i], t[i + 2]); } }

  // --- lettura delle mappe ---
  public static double n(Map<String, Object> m, String k) { return m == null ? 0 : Json.num(m.get(k), 0); }
  public static String s(Map<String, Object> m, String k) { return m == null ? "" : Json.str(m.get(k), ""); }
  public static boolean via(Map<String, Object> m) { Object x = m.get("x"); return x != null && !Boolean.FALSE.equals(x) && !(x instanceof Number && ((Number) x).doubleValue() == 0); }
  public static int al(Map<String, Object> v) { return (int) n(v, "al"); }
  /** I tre consumi: città, extraurbano, autostrada; null se non si sanno. */
  public static double[] c(Map<String, Object> v) { if (v == null) return null; List<Object> l = Json.arr(v.get("c")); if (l.size() != 3) return null; double[] o = new double[3]; for (int i = 0; i < 3; i++) o[i] = Json.num(l.get(i), 0); return o; }
  /** Il carburante della mappa (0 benzina, 1 diesel, 2 GPL, 3 metano); -1 se va a corrente. */
  public static int pompa(int al) { return al >= 0 && al < 8 ? PREZZO[al] : 0; }
  public static boolean elettrica(Map<String, Object> v) { return v != null && al(v) == 7; }
  /** Quello che entra nel serbatoio quando si fa rifornimento: la corrente è il 4. */
  public static int carbDi(Map<String, Object> v) { return elettrica(v) ? 4 : v == null ? 0 : pompa(al(v)); }
  public static String nomeCarb(int f) { return f >= 0 && f < 5 ? new String[]{"benzina", "diesel", "GPL", "metano", "corrente"}[f] : "carburante"; }
  public static String unita(int f) { return f == 3 ? "kg" : f == 4 ? "kWh" : "litri"; }

  // --- nome corto ---
  private static final Pattern MARCHE = Pattern.compile("^(alfa romeo|alfa|aprilia|aston martin|audi|benelli|bmw|byd|chevrolet|chrysler|citro[eë]n|cupra|dacia|daewoo|daihatsu|dodge|dr|ds|ducati|ferrari|fiat|ford|great wall|harley[- ]davidson|honda|husqvarna|hyundai|infiniti|isuzu|iveco|jaguar|jeep|kawasaki|kia|ktm|kymco|lada|lamborghini|lancia|land rover|lexus|lynk ?& ?co|mahindra|maserati|mazda|mercedes[- ]benz|mercedes|mg|mini|mitsubishi|moto guzzi|nissan|omoda|opel|peugeot|piaggio|polestar|porsche|renault|rover|royal enfield|saab|seat|[sš]koda|smart|ssangyong|subaru|suzuki|sym|tesla|toyota|triumph|volkswagen|vw|volvo|yamaha)\\s+(?=\\S)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
  private static final Pattern CON_DUE = Pattern.compile("(?i)serie|classe|class|grande|gran|grand|model|range|santa|land|id\\.?|monster|street"), DAVANTI = Pattern.compile("(?i)new|nuova|nuovo|the"), CILINDRATA = Pattern.compile("^(.*[A-Za-z].*?|\\d{3})\\d\\.\\d.*$");
  private static String bello(String x) {
    if (x.matches("[A-ZÀ-Ý!'-]{4,}")) { StringBuilder b = new StringBuilder(x.toLowerCase(Locale.ITALY)); boolean su = true; for (int i = 0; i < b.length(); i++) { if (su) b.setCharAt(i, Character.toUpperCase(b.charAt(i))); su = b.charAt(i) == '-'; } return b.toString(); }
    return x.matches("[a-zà-ý]{2,}") ? Character.toUpperCase(x.charAt(0)) + x.substring(1) : x;
  }
  /** Il nome corto di un veicolo, da leggere al volo: «KIA SORENTO 2.5 CRDi» diventa «Sorento». */
  public static String breve(String nome) {
    String n = nome.replaceAll("[\"“”]", "").trim().replaceAll("\\s+", " "); Matcher m = MARCHE.matcher(n);
    if (!m.find()) { if (!n.isEmpty() && !Pattern.compile("[A-Z\\s]").matcher(n).find()) return Character.toUpperCase(n.charAt(0)) + n.substring(1); if (n.length() <= 14 || !n.contains(" ")) return n; String a = ""; for (String x : n.split(" ")) { String b = (a + " " + x).trim(); if (b.length() <= 14) a = b; } return a.isEmpty() ? n : a; }
    String marca = m.group(1); List<String> l = new ArrayList<>(Arrays.asList(n.substring(marca.length()).trim().split(" "))); Matcher z = CILINDRATA.matcher(l.get(0)); if (z.matches()) l.set(0, z.group(1));
    if (l.size() > 1 && DAVANTI.matcher(l.get(0)).matches()) l.remove(0); int k = l.size() > 1 && CON_DUE.matcher(l.get(0)).matches() ? 2 : 1; StringBuilder b = new StringBuilder(); for (int i = 0; i < k; i++) b.append(i > 0 ? " " : "").append(bello(l.get(i)));
    String x = b.toString().replaceAll("[,;(]+$", ""); return x.length() < 2 ? (bello(marca) + " " + x).trim() : x;
  }
  /** Un numero scritto a mano, con la virgola o con il punto; null se non è un numero. Con [piccolo] il punto è sempre una virgola: 1.659 al litro non è milleseicento. */
  public static Double numero(Object x, boolean piccolo) {
    if (x instanceof Number) return ((Number) x).doubleValue(); String t = x == null ? "" : x.toString().replaceAll("[\\s\\u00a0€]", ""); if (!piccolo && t.matches("\\d{1,3}(\\.\\d{3})+(,\\d*)?")) t = t.replace(".", ""); t = t.replaceFirst(",", "."); return t.matches("\\d+\\.?\\d*|\\.\\d+") ? Double.valueOf(t) : null;
  }
  private static double tra(double x, double a, double b) { return Math.max(a, Math.min(b, x)); }
  private static double giro1(double x) { return Math.round(x * 10) / 10.0; }

  // --- consumo ---
  /** Di quanto il consumo su strada supera quello ufficiale, per anno: ICCT "From laboratory to road" per la prova vecchia, Commissione europea per quella nuova. */
  private static final double[][] SCARTO = {{2001, 1.08}, {2008, 1.18}, {2014, 1.36}, {2015, 1.39}, {2016, 1.40}, {2017, 1.39}};
  private static double scarto(double anno, boolean nuova) { if (nuova) return 1.2; double y = tra(anno == 0 ? 2008 : anno, 2001, 2017); for (int i = 1; i < SCARTO.length; i++) if (y <= SCARTO[i][0]) { double a = SCARTO[i - 1][0], p = SCARTO[i - 1][1]; return p + (SCARTO[i][1] - p) * (y - a) / (SCARTO[i][0] - a); } return 1.39; }
  /** Una riga dell'elenco ufficiale. */
  public static final class Versione { public String marca, vers, cambio; public int al, kw, da, a; public double citta, fuori, misto, kwh, autostrada; public boolean nuovo; public double ufficiale() { return misto != 0 ? misto : kwh; } }
  /** I tre consumi di partenza da una riga dell'elenco; null per le ibride con la spina, il cui dato ufficiale è lontanissimo dal vero. */
  public static double[] daArchivio(Versione a, int anno) {
    double k = scarto(tra(anno == 0 ? a.da : anno, a.da, a.a), a.nuovo), m = a.misto; if (a.al == 7) return new double[]{giro1(a.kwh * .85 * 1.12), giro1(a.kwh * .92 * 1.12), giro1(a.kwh * 1.3 * 1.12)}; if (a.al == 6) return null; boolean ibr = a.al == 4 || a.al == 5; double[] f;
    if (a.citta != 0 && a.fuori != 0) f = new double[]{a.citta, a.fuori, a.autostrada != 0 ? a.autostrada : m}; else f = a.nuovo ? ibr ? new double[]{m * .9, m * .9, m * 1.25} : new double[]{m * 1.08, m * .9, m * 1.15} : ibr ? new double[]{m, m * .97, m * 1.1} : new double[]{m * 1.27, m * .85, m};
    return new double[]{giro1(f[0] * k), giro1(f[1] * k), giro1(f[2] * k)};
  }
  public static double media(double[] c) { return c == null ? 0 : c[0] * .35 + c[1] * .4 + c[2] * .25; }
  public static double media(Map<String, Object> v) { return media(c(v)); }
  /** Porta i tre valori a una media vera, tenendo le proporzioni. */
  public static double[] riporta(double[] c, double vera) { double m = media(c); return m > 0 ? new double[]{giro1(c[0] * vera / m), giro1(c[1] * vera / m), giro1(c[2] * vera / m)} : new double[]{giro1(vera), giro1(vera), giro1(vera)}; }
  /** Che strada è: 0 città, 1 extraurbana, 2 autostrada o superstrada. */
  public static int strada(double limite, boolean autostrada, double v) { return autostrada || limite >= 110 ? 2 : limite > 0 ? limite <= 50 ? 0 : 1 : v > 100 / 3.6 ? 2 : v > 42 / 3.6 ? 1 : 0; }
  private static final double[] RIF = {28, 70, 112};
  /** Litri (o kWh) ogni 100 km a [v] metri al secondo di media su quel tipo di strada. */
  public static double consumo(double[] c, int tipo, double v) {
    double k = Math.max(3, v * 3.6), x = k / RIF[tipo]; return c[tipo] * (tipo == 0 ? tra(.62 + .38 / x, .85, 1.9) : tipo == 1 ? x < .75 ? tra(1 + (.75 - x) * .8, 1, 1.5) : x < 1 ? 1 : tra(1 + .35 * (x - 1) * (x - 1), 1, 1.6) : x < .5 ? .95 : tra(.5 + .5 * x * x, .7, 1.6));
  }
  private static final Pattern AUTO = Pattern.compile("^(A|RA)\\s?\\d.*");
  /** Consumo lungo un percorso: litri arrivati a ogni punto; l'ultimo è il totale. */
  public static double[] lungo(double[] c, Route r) {
    int n = r.size(), m = -1, da = 1, tipo = -1; double[] q = new double[n]; if (c == null) return q; double s = 0, km = 0, t = 0;
    for (int i = 1; i <= n; i++) {
      boolean fine = i == n; int k = tipo; double d = 0, dt = 0; if (!fine) { while (m + 1 < r.maneuvers.size() && r.maneuvers.get(m + 1).at <= r.cum[i - 1] + 1) m++; d = r.cum[i] - r.cum[i - 1]; dt = r.time[i] - r.time[i - 1]; k = strada(r.limit[i], m >= 0 && AUTO.matcher(r.maneuvers.get(m).ref).matches() || (r.flags[i] & Route.PEDAGGIO) != 0, d / Math.max(dt, .01)); }
      if (km > 0 && (fine || tipo >= 0 && k != tipo || km > 400)) { double x = consumo(c, tipo, t > 0 ? km / t : 13) / 1e5, b = s; for (int j = da; j < i; j++) q[j] = b + (r.cum[j] - r.cum[da - 1]) * x; s = q[i - 1]; da = i; km = t = 0; }
      if (fine) break; tipo = k; km += d; t += dt;
    }
    return q;
  }
  /** Consumo di un viaggio di cui si sanno solo metri e secondi. */
  public static double stimaViaggio(double[] c, double m, double s) {
    if (c == null || !(m > 0)) return 0; double v = m / Math.max(1, s), k = v * 3.6, km = m / 1e5; if (k <= 28) return km * consumo(c, 0, v); if (k < 48) { double x = (k - 28) / 20; return km * (consumo(c, 0, v) * (1 - x) + consumo(c, 1, v) * x); } if (k <= 78) return km * consumo(c, 1, v); if (k < 98) { double x = (k - 78) / 20; return km * (consumo(c, 1, v) * (1 - x) + consumo(c, 2, v) * x); } return km * consumo(c, 2, v);
  }
  /** Conta il consumo mentre si va: ogni 300 metri, con la velocità media vera, soste brevi ai semafori comprese. */
  public static final class Conta {
    public double q, km, m, s, ora; public int tipo = -1;
    public Conta() {}
    public Conta(Map<String, Object> d) { q = n(d, "q"); km = n(d, "km"); m = n(d, "m"); s = n(d, "s"); ora = n(d, "ora"); tipo = (int) Json.num(d.get("tipo"), -1); }
    public Map<String, Object> mappa() { Map<String, Object> d = new LinkedHashMap<>(); d.put("q", q); d.put("km", km); d.put("m", m); d.put("s", s); d.put("tipo", tipo); d.put("ora", ora); return d; }
    public void passo(double[] c, double me, double se, double limite, boolean autostrada) {
      if (c == null || !(me >= 0) || !(se >= 0) || se > 900 || me < 1 && se > 180) return; int k = strada(limite, autostrada, me / Math.max(se, .5)); if (tipo >= 0 && k != tipo && m > 60) chiudi(c); if (tipo < 0 || me > 3) tipo = k; m += me; s = Math.min(s + se, 240); if (m >= 300) chiudi(c);
    }
    private void chiudi(double[] c) { if (m > 0 && c != null) { double x = consumo(c, Math.max(0, tipo), m / Math.max(1, s)); q += x * m / 1e5; km += m / 1000; ora = ora > 0 ? ora * .55 + x * .45 : x; } m = s = 0; tipo = -1; }
    /** Il viaggio era di un altro veicolo: gli stessi chilometri con i consumi di questo. */
    public void passa(double[] da, double[] a) { chiudi(da); double x = da == null ? 0 : (da[0] + da[1] + da[2]) / 3, y = a == null ? 0 : (a[0] + a[1] + a[2]) / 3; q = x > 0 ? q * y / x : km * y / 100; ora = 0; }
    public double totale(double[] c) { return q + (m > 0 && c != null ? consumo(c, Math.max(0, tipo), m / Math.max(1, s)) * m / 1e5 : 0); }
    public double metri() { return km * 1000 + m; }
  }

  // --- spese ---
  public static List<Map<String, Object>> vive(List<Map<String, Object>> l, String v) { List<Map<String, Object>> o = new ArrayList<>(); for (Map<String, Object> x : l) if (!via(x) && (v == null || v.equals(s(x, "v")))) o.add(x); return o; }
  private static double ora(Map<String, Object> x) { return x.get("h") != null ? n(x, "h") : n(x, "m"); }
  /** Dalla più recente. */
  public static List<Map<String, Object>> ordina(List<Map<String, Object>> l) { List<Map<String, Object>> o = new ArrayList<>(l); o.sort((a, b) -> { int c = s(b, "d").compareTo(s(a, "d")); return c != 0 ? c : Double.compare(ora(b), ora(a)); }); return o; }
  private static List<Map<String, Object>> rovescia(List<Map<String, Object>> l) { Collections.reverse(l); return l; }
  public static String giorno(long t) { Calendar c = Calendar.getInstance(); c.setTimeInMillis(t); return String.format(Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)); }
  private static double millis(String d, int ore) { Calendar c = Calendar.getInstance(); c.clear(); c.set(Integer.parseInt(d.substring(0, 4)), Integer.parseInt(d.substring(5, 7)) - 1, Integer.parseInt(d.substring(8, 10)), ore, 0, 0); return c.getTimeInMillis(); }
  /** Righe con i chilometri che non tornano con le date: restano fuori dalla successione crescente più lunga. */
  public static Set<String> dubbi(List<Map<String, Object>> righe) {
    List<Map<String, Object>> l = new ArrayList<>(); for (Map<String, Object> x : righe) if (!via(x) && n(x, "km") > 0) l.add(x); l.sort((a, b) -> { int c = s(a, "d").compareTo(s(b, "d")); return c != 0 ? c : Double.compare(n(a, "km"), n(b, "km")); });
    int n = l.size(), best = 0; Set<String> o = new HashSet<>(); if (n < 3) { if (n == 2 && n(l.get(1), "km") < n(l.get(0), "km")) o.add(s(l.get(1), "id")); return o; } int[] lung = new int[n], da = new int[n];
    for (int i = 0; i < n; i++) { lung[i] = 1; da[i] = -1; for (int j = 0; j < i; j++) if (n(l.get(j), "km") <= n(l.get(i), "km") && lung[j] + 1 > lung[i]) { lung[i] = lung[j] + 1; da[i] = j; } if (lung[i] >= lung[best]) best = i; }
    boolean[] buone = new boolean[n]; for (int i = best; i >= 0; i = da[i]) buone[i] = true; for (int i = 0; i < n; i++) if (!buone[i]) o.add(s(l.get(i), "id")); return o;
  }
  /** Consumo vero, dai rifornimenti; null se i dati non bastano. */
  public static final class Vero { public double l100, km; public boolean pieni; }
  private static Vero vero(List<Map<String, Object>> l, int a, int b, boolean pieni, double minimo) { double km = n(l.get(b), "km") - n(l.get(a), "km"), q = 0; for (int i = a + 1; i <= b; i++) q += n(l.get(i), "l"); double r = q / km * 100; if (!(km >= minimo) || !(r > 1) || !(r < 60)) return null; Vero v = new Vero(); v.l100 = r; v.km = km; v.pieni = pieni; return v; }
  private static int f(Map<String, Object> x, int senza) { return x.get("f") == null ? senza : (int) n(x, "f"); }
  public static Vero consumoVero(List<Map<String, Object>> spese, String vid, int f) {
    List<Map<String, Object>> tutte = vive(spese, vid), l = new ArrayList<>(); Set<String> male = dubbi(tutte); for (Map<String, Object> x : ordina(tutte)) if (s(x, "t").equals("c") && f(x, f) == f && n(x, "l") > 0) l.add(x); rovescia(l);
    // tutti i rifornimenti devono avere i litri: se ne manca uno in mezzo il conto verrebbe più basso del vero
    List<Integer> pieni = new ArrayList<>(), buoni = new ArrayList<>(); for (int i = 0; i < l.size(); i++) { Map<String, Object> x = l.get(i); if (!(n(x, "km") > 0) || male.contains(s(x, "id"))) continue; buoni.add(i); if (n(x, "pieno") != 0 || Json.bool(x.get("pieno"))) pieni.add(i); }
    if (pieni.size() > 1) { int fino = pieni.get(pieni.size() - 1), inizio = pieni.get(0); String d = s(l.get(fino), "d"), prima = (Integer.parseInt(d.substring(0, 4)) - 2) + d.substring(4); for (int i : pieni) if (s(l.get(i), "d").compareTo(prima) >= 0) { inizio = i; break; } Vero v = vero(l, inizio, fino, true, 150); if (v != null) return v; }
    return buoni.size() < 5 ? null : vero(l, buoni.get(0), buoni.get(buoni.size() - 1), false, 1000);
  }
  /** Prezzo da usare e da dove viene: "tuo", "vicini" oppure "italia". */
  public static final class Prezzo { public final double p; public final String da; public Prezzo(double p, String da) { this.p = p; this.da = da; } }
  private static double mezzo(double[] l) { List<Double> self = new ArrayList<>(), c = new ArrayList<>(); for (double x : l) if (Math.abs(x) > 200) { c.add(Math.abs(x)); if (x > 0) self.add(x); } List<Double> s = self.size() > 2 ? self : c; if (s.isEmpty()) return 0; Collections.sort(s); return s.get(s.size() >> 1) / 1000; }
  /** L'ultimo prezzo pagato se è recente, poi i distributori vicini, poi la media italiana. I prezzi sono in millesimi, con il meno davanti se sono del servito. */
  public static Prezzo prezzo(List<Map<String, Object>> spese, String vid, int f, double[] vicini, double[] tutti, String oggi) {
    Map<String, Object> u = null; for (Map<String, Object> x : ordina(vive(spese, vid))) if (s(x, "t").equals("c") && f(x, f) == f && n(x, "p") > 0) { u = x; break; }
    if (u != null && Math.round((millis(oggi, 12) - millis(s(u, "d"), 12)) / 864e5) <= 30) return new Prezzo(n(u, "p"), "tuo"); double a = mezzo(vicini); if (a > 0 && vicini.length > 2) return new Prezzo(a, "vicini"); double b = mezzo(tutti); return b > 0 ? new Prezzo(b, "italia") : u != null ? new Prezzo(n(u, "p"), "tuo") : null;
  }
  public static double quando(Map<String, Object> x) { return n(x, "h") > 0 ? n(x, "h") : millis(s(x, "d"), 12) / 1000; }
  /** Quanta strada si può ancora fare, contando dall'ultimo pieno: {km, litri}. Senza un pieno segnato non si sa: null. */
  public static double[] autonomia(Map<String, Object> v, List<Map<String, Object>> spese, ToDoubleBiFunction<Double, Double> consumati, double media100) {
    double cap = n(v, elettrica(v) ? "batt" : "serb"), m = media100 > 0 ? media100 : media(v); if (!(cap > 0) || !(m > 0)) return null; int f = carbDi(v), i = -1; List<Map<String, Object>> l = new ArrayList<>(); for (Map<String, Object> x : ordina(vive(spese, s(v, "id")))) if (s(x, "t").equals("c") && f(x, f) == f) l.add(x); rovescia(l);
    for (int k = 0; k < l.size(); k++) if (n(l.get(k), "pieno") != 0) i = k; if (i < 0) return null;
    // fra due rifornimenti valgono i viaggi contati, oppure i chilometri segnati se sono di più
    double livello = cap, t = quando(l.get(i)), k = n(l.get(i), "km"); for (int j = i + 1; j < l.size(); j++) { Map<String, Object> x = l.get(j); double q = quando(x), kx = n(x, "km"), via = kx > k && k > 0 ? (kx - k) * m / 100 : 0; livello = Math.min(cap, Math.max(0, livello - Math.max(consumati.applyAsDouble(t, q), via)) + n(x, "l")); t = q; k = kx; }
    livello = Math.max(0, livello - consumati.applyAsDouble(t, Double.POSITIVE_INFINITY)); return new double[]{livello / m * 100, livello};
  }
  /** Un periodo è "sempre", "2026" oppure "2026-12". */
  public static boolean nel(String d, String p) { return p.equals("sempre") || d.startsWith(p); }
  public static final class Riepilogo { public double tot, km, alKm; public int quante, senza; }
  public static Riepilogo riepilogo(List<Map<String, Object>> spese, String vid, String periodo, double km) {
    Riepilogo o = new Riepilogo(); List<Map<String, Object>> tutte = vive(spese, vid); Set<String> male = dubbi(tutte); double a = 1e18, b = -1; int k = 0;
    for (Map<String, Object> x : tutte) { if (!nel(s(x, "d"), periodo)) continue; o.quante++; if (n(x, "e") > 0) o.tot += n(x, "e"); else o.senza++; double q = n(x, "km"); if (q > 0 && !male.contains(s(x, "id"))) { k++; a = Math.min(a, q); b = Math.max(b, q); } }
    // chilometri del contachilometri, se nel periodo ce ne sono almeno due buoni; altrimenti quelli contati da PartiOra
    o.km = Math.max(k > 1 ? b - a : 0, km); o.alKm = o.km >= 100 && o.tot > 0 ? o.tot / o.km : 0; return o;
  }

  // --- mettere insieme due copie, per esempio telefono e Google Drive ---
  public static Map<String, Object> vuoto() { Map<String, Object> g = new LinkedHashMap<>(); g.put("veicoli", new ArrayList<>()); g.put("spese", new ArrayList<>()); g.put("costi", new LinkedHashMap<>()); g.put("uso", new LinkedHashMap<>()); return g; }
  @SuppressWarnings("unchecked") public static List<Map<String, Object>> lista(Map<String, Object> g, String k) { List<Map<String, Object>> o = new ArrayList<>(); if (g != null) for (Object x : Json.arr(g.get(k))) if (x instanceof Map) o.add((Map<String, Object>) x); return o; }
  /** Vince sempre la riga cambiata più di recente; quelle cancellate restano segnate, così non ritornano. */
  public static Map<String, Object> unisci(Map<String, Object> a, Map<String, Object> b, long adesso) {
    Map<String, Object> g = new LinkedHashMap<>(); for (String k : new String[]{"veicoli", "spese"}) { Map<String, Map<String, Object>> m = new LinkedHashMap<>(); for (Map<String, Object> q : Arrays.asList(a, b)) for (Map<String, Object> x : lista(q, k)) { if (!(x.get("id") instanceof String)) continue; String id = s(x, "id"); Map<String, Object> v = m.get(id); if (v == null || n(x, "m") > n(v, "m")) m.put(id, x); } List<Object> l = new ArrayList<>(); for (Map<String, Object> x : m.values()) if (!via(x) || adesso - n(x, "m") < 400 * 864e5) l.add(x); g.put(k, l); }
    Map<String, Object> costi = new LinkedHashMap<>(b == null ? Collections.emptyMap() : Json.obj(b.get("costi"))); costi.putAll(a == null ? Collections.emptyMap() : Json.obj(a.get("costi"))); g.put("costi", costi); Map<String, Object> ua = a == null ? new LinkedHashMap<>() : Json.obj(a.get("uso")), ub = b == null ? new LinkedHashMap<>() : Json.obj(b.get("uso")); g.put("uso", new LinkedHashMap<>(n(ub, "m") > n(ua, "m") ? ub : ua)); return g;
  }

  // --- file: iGarage e quello di PartiOra ---
  private static String testo(Object x, int n) { String t = (x == null ? "" : x instanceof Double && (Double) x == Math.rint((Double) x) ? String.valueOf(((Double) x).longValue()) : x.toString()).replaceAll("[\\x00-\\x1f<>]", " ").replaceAll("[\\s\\u00a0]+", " ").trim(); return t.length() > n ? t.substring(0, n) : t; }
  private static String data(Object x) { String t = x == null ? "" : x.toString(); if (t.length() > 10) t = t.substring(0, 10); if (!t.matches("\\d{4}-\\d{2}-\\d{2}")) return null; int y = Integer.parseInt(t.substring(0, 4)), m = Integer.parseInt(t.substring(5, 7)), g = Integer.parseInt(t.substring(8)); return y > 1950 && y < 2100 && m > 0 && m < 13 && g > 0 && g < 32 ? t : null; }
  private static Double pos(Object x, double max) { Double n = numero(x, max <= 20); return n != null && n > 0 && n < max ? n : null; }
  private static void metti(Map<String, Object> m, String k, Object v) { if (v != null && !v.equals("")) m.put(k, v); }
  private static final Pattern MOTO = Pattern.compile("scooter|\\bmoto\\b|vespa|yamaha|ducati|piaggio|kawasaki|aprilia|harley|husqvarna|triumph|guzzi|kymco|\\bsym\\b|beverly|burgman|scarabeo|[tx]-?max|majesty|cygnus|agility|downtown|symphony|medley|\\bsh ?\\d{3}\\b|x-?adv|\\bcbr?\\d|v-?strom|monster|ninja", Pattern.CASE_INSENSITIVE);
  private static boolean c(String t, String r) { return Pattern.compile(r).matcher(t).find(); }
  /** Che manutenzione è, dalle parole scritte a mano. */
  public static String classifica(String t) {
    String s = t.toLowerCase(Locale.ITALY); if (c(s, "\\bbollo\\b")) return "b"; if (c(s, "assicura|polizza|\\brca?\\b")) return "a"; if (c(s, "^\\s*revisione(?!\\s+\\w*(compress|motor|cambi|freni|testa))") || c(s, "collaudo annuale")) return "v";
    if (c(s, "tagliando")) return "t"; if (c(s, "gomm[ea]|pneumatic|copertone|equilibratura|convergenza")) return "g"; return c(s, "olio|filtr[oi]|candele") && !c(s, "iniettor|testata|cinghia|ammortizz|catena|frizione") ? "t" : "r";
  }
  private static int alimenta(Object x) { String s = x == null ? "" : x.toString().toLowerCase(Locale.ITALY); return c(s, "plug|spina|phev") ? 6 : c(s, "ibrid|hybrid") ? c(s, "diesel|gasolio") ? 5 : 4 : c(s, "elettr|electric|\\bbev\\b") ? 7 : c(s, "gpl|lpg") ? 2 : c(s, "metano|cng") ? 3 : c(s, "diesel|gasolio") ? 1 : 0; }
  public static final class Letto { public Map<String, Object> v; public List<Map<String, Object>> spese = new ArrayList<>(); public List<Object> viaggi = new ArrayList<>(); /** In quale veicolo di qui finisce; null se resta sé stesso. */ public String meta; }
  /** Legge un file di iGarage o di PartiOra. Se non è un file conosciuto dà errore con parole semplici. */
  public static List<Letto> leggi(String txt, long adesso) {
    if (txt.length() > 12_000_000) throw new IllegalArgumentException("Il file è troppo grande."); Object o; try { o = Json.parse(txt); } catch (RuntimeException e) { throw new IllegalArgumentException("Questo file non si legge: non è un JSON."); } Map<String, Object> j = Json.obj(o); List<Letto> out = new ArrayList<>();
    if ("partiora-veicoli".equals(j.get("app")) && j.get("veicoli") instanceof List) {
      for (Map<String, Object> v : lista(j, "veicoli")) { if (!(v.get("id") instanceof String) || out.size() >= 60) continue; Letto l = new Letto(); l.v = pulisci(v, adesso); String id = s(v, "id"); for (Map<String, Object> x : lista(j, "spese")) if (id.equals(s(x, "v")) && x.get("id") instanceof String && data(x.get("d")) != null && TIPI.containsKey(s(x, "t"))) l.spese.add(spesaPulita(x, adesso)); for (Map<String, Object> x : lista(j, "viaggi")) if (id.equals(s(x, "v"))) l.viaggi.add(x); out.add(l); } return out; }
    if (j.get("vehicles") instanceof List && ("igarage".equals(j.get("app")) || j.get("maintenance") instanceof List)) { for (Map<String, Object> v : lista(j, "vehicles")) if (v.get("id") != null && out.size() < 60) out.add(daIgarage(v, j)); return out; }
    throw new IllegalArgumentException("Questo file non viene da iGarage né da PartiOra.");
  }
  private static Map<String, Object> spesaPulita(Map<String, Object> s, long adesso) {
    Map<String, Object> o = new LinkedHashMap<>(); String id = s(s, "id"), t = s(s, "t"); o.put("id", id.length() > 60 ? id.substring(0, 60) : id); o.put("v", s.get("v")); o.put("t", t); o.put("d", data(s.get("d"))); if (n(s, "h") > 0) o.put("h", n(s, "h")); o.put("e", pos(s.get("e"), 1e6)); metti(o, "p", pos(s.get("p"), 20)); metti(o, "l", pos(s.get("l"), 1000));
    if (t.equals("c")) { double f = Json.num(s.get("f"), -1); o.put("f", f >= 0 && f <= 4 && f == Math.rint(f) ? f : 0.0); } if (n(s, "pieno") != 0 || Json.bool(s.get("pieno"))) o.put("pieno", 1.0); Double km = pos(s.get("km"), 3e6); if (km != null) o.put("km", (double) Math.round(km)); metti(o, "n", testo(s.get("n"), 300)); metti(o, "dove", testo(s.get("dove"), 80)); o.put("m", n(s, "m") > 0 ? n(s, "m") : (double) adesso); return o;
  }
  private static Map<String, Object> pulisci(Map<String, Object> v, long adesso) {
    Map<String, Object> o = new LinkedHashMap<>(); String id = s(v, "id"), nome = testo(v.get("nome"), 40); int al = al(v); o.put("id", id.length() > 60 ? id.substring(0, 60) : id); o.put("nome", nome.isEmpty() ? "Veicolo" : nome); o.put("anno", pos(v.get("anno"), 2100)); o.put("al", (double) (al >= 0 && al < 8 ? al : 0)); o.put("moto", n(v, "moto") != 0 ? 1.0 : 0.0);
    double[] c = c(v); boolean si = c != null; if (si) for (double x : c) if (!(x > 0 && x < 100)) si = false; o.put("c", si ? tre(c) : null); metti(o, "serb", pos(v.get("serb"), 500)); metti(o, "batt", pos(v.get("batt"), 500)); metti(o, "kwh", pos(v.get("kwh"), 5)); Double kw = pos(v.get("kw"), 2000); if (kw != null) o.put("kw", (double) Math.round(kw)); metti(o, "cambio", testo(v.get("cambio"), 4)); metti(o, "uff", pos(v.get("uff"), 100)); o.put("chiedi", v.get("chiedi") != null && n(v, "chiedi") == 0 ? 0.0 : 1.0); o.put("m", n(v, "m") > 0 ? n(v, "m") : (double) adesso); return o;
  }
  public static List<Object> tre(double[] c) { return c == null ? null : new ArrayList<>(Arrays.asList((Object) c[0], c[1], c[2])); }
  private static Letto daIgarage(Map<String, Object> v, Map<String, Object> j) {
    Letto l = new Letto(); Object vid = v.get("id"); String id = "ig:" + testo(vid, 50), nome = testo(v.get("name"), 40); int al = alimenta(v.get("fuel")); double f = al == 7 ? 4 : pompa(al); if (nome.isEmpty()) nome = "Veicolo";
    for (Map<String, Object> x : lista(j, "maintenance")) { if (!vid.equals(x.get("vehicleId")) || data(x.get("date")) == null) continue; String t = testo(x.get("type"), 300); Map<String, Object> o = new LinkedHashMap<>(); o.put("id", "ig:" + testo(x.get("id"), 50)); o.put("v", id); o.put("t", classifica(t)); o.put("d", data(x.get("date"))); o.put("e", pos(x.get("cost"), 1e6)); Double km = pos(x.get("km"), 3e6); if (km != null) o.put("km", (double) Math.round(km)); metti(o, "n", t); o.put("m", n(x, "u") != 0 ? n(x, "u") : 1.0); l.spese.add(o); }
    for (Map<String, Object> x : lista(j, "fuel")) { if (!vid.equals(x.get("vehicleId")) || data(x.get("date")) == null) continue; Double e = pos(x.get("cost"), 1e5), p = pos(x.get("price"), 20), km = pos(x.get("km"), 3e6); Map<String, Object> o = new LinkedHashMap<>(); o.put("id", "ig:" + testo(x.get("id"), 50)); o.put("v", id); o.put("t", "c"); o.put("f", f); o.put("d", data(x.get("date"))); o.put("e", e); metti(o, "p", p); if (e != null && p != null) o.put("l", Math.round(e / p * 100) / 100.0); if (km != null) o.put("km", (double) Math.round(km)); metti(o, "dove", testo(x.get("place"), 80)); o.put("m", n(x, "u") != 0 ? n(x, "u") : 1.0); l.spese.add(o); }
    Map<String, Object> o = new LinkedHashMap<>(); o.put("id", id); o.put("nome", nome); o.put("anno", pos(v.get("year"), 2100)); o.put("al", (double) al); o.put("moto", MOTO.matcher(nome + " " + Json.str(v.get("description"), "")).find() ? 1.0 : 0.0); o.put("c", null); o.put("chiedi", 1.0); o.put("m", n(v, "u") != 0 ? n(v, "u") : 1.0); l.v = o; return l;
  }
  /** Aggiunge a [g] i veicoli scelti. Restituisce {spese nuove, spese che c'erano già}. */
  @SuppressWarnings("unchecked") public static int[] importa(Map<String, Object> g, List<Letto> scelti, long adesso) {
    List<Object> V = Json.arr(g.get("veicoli")), S = Json.arr(g.get("spese")); Map<String, Map<String, Object>> ho = new HashMap<>(); for (Object x : S) ho.put(s((Map<String, Object>) x, "id"), (Map<String, Object>) x); int nuove = 0, gia = 0;
    for (Letto l : scelti) { String id = l.meta != null ? l.meta : s(l.v, "id"); if (l.meta == null) { int i = -1; for (int k = 0; k < V.size(); k++) if (s((Map<String, Object>) V.get(k), "id").equals(id)) i = k; Map<String, Object> v = new LinkedHashMap<>(l.v); v.put("m", (double) adesso); if (i < 0) V.add(v); else if (via((Map<String, Object>) V.get(i))) V.set(i, v); }
      for (Map<String, Object> x : l.spese) { Map<String, Object> c = ho.get(s(x, "id")); if (c != null && !via(c)) { gia++; continue; } Map<String, Object> q = new LinkedHashMap<>(x); q.put("v", id); q.put("m", (double) adesso); if (c != null) S.set(S.indexOf(c), q); else S.add(q); ho.put(s(x, "id"), q); nuove++; } }
    return new int[]{nuove, gia};
  }
  /** Il file da salvare. I viaggi solo se la persona li ha scelti: dicono dove si va. */
  public static String esporta(Map<String, Object> g, String vid, boolean spese, boolean carb, List<Object> viaggi, String versione, String adesso) {
    Map<String, Object> j = new LinkedHashMap<>(); j.put("app", "partiora-veicoli"); j.put("v", 1); j.put("versione", versione); j.put("salvato", adesso); List<Object> V = new ArrayList<>(), S = new ArrayList<>(); Set<String> si = new HashSet<>(); for (Map<String, Object> v : lista(g, "veicoli")) if (!via(v) && (vid == null || vid.equals(s(v, "id")))) { V.add(v); si.add(s(v, "id")); }
    for (Map<String, Object> x : lista(g, "spese")) if (!via(x) && si.contains(s(x, "v")) && (s(x, "t").equals("c") ? carb : spese)) S.add(x); j.put("veicoli", V); j.put("spese", S); if (viaggi != null) { List<Object> W = new ArrayList<>(); for (Object x : viaggi) if (si.contains(s(Json.obj(x), "v"))) W.add(x); j.put("viaggi", W); } return Json.write(j);
  }

  // --- cercare la propria auto nell'elenco ufficiale ---
  private static String piatto(String t) { return Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("[\\u0300-\\u036f]", "").toLowerCase(Locale.ITALY).replaceAll("[^a-z0-9.]+", " ").trim(); }
  public static final class Elenco {
    private final List<Versione> auto = new ArrayList<>(); private final List<String> piane = new ArrayList<>(); private final Set<String> marche = new HashSet<>(); public int quante() { return auto.size(); }
    private static final String[] AL = {"benzina", "diesel", "gpl", "metano", "ibrida benzina", "ibrida diesel", "plug in", "elettrica"};
    public Elenco(String json) {
      Map<String, Object> j = Json.obj(Json.parse(json)); List<Object> m = Json.arr(j.get("marche")); for (Object x : m) marche.add(piatto(x.toString()));
      for (Object o : Json.arr(j.get("auto"))) { List<Object> x = Json.arr(o); Versione v = new Versione(); v.marca = m.get((int) Json.num(x.get(0), 0)).toString(); v.vers = Json.str(x.get(1), ""); v.al = (int) Json.num(x.get(2), 0); v.kw = (int) Json.num(x.get(3), 0); v.cambio = Json.str(x.get(4), ""); v.citta = Json.num(x.get(5), 0); v.fuori = Json.num(x.get(6), 0); v.misto = Json.num(x.get(7), 0); v.kwh = Json.num(x.get(8), 0); v.autostrada = Json.num(x.get(9), 0); v.nuovo = Json.bool(x.get(10)) || Json.num(x.get(10), 0) != 0; v.da = (int) Json.num(x.get(11), 0); v.a = (int) Json.num(x.get(12), 0); auto.add(v); piane.add(" " + piatto(v.marca + " " + v.vers + " " + AL[v.al])); }
      if (auto.isEmpty()) throw new IllegalArgumentException("elenco rovinato");
    }
    /** Le versioni trovate; [vicino] è di quanti anni si è lontani dall'anno chiesto. */
    public static final class Trovate { public List<Versione> l = new ArrayList<>(); public int tutte, anno, vicino; }
    public Trovate cerca(String q, int max) {
      Trovate o = new Trovate(); List<String> p = new ArrayList<>(); for (String w : piatto(q).split(" ")) { if (w.isEmpty()) continue; if (w.matches("(19|20)\\d\\d")) { if (o.anno == 0) o.anno = Integer.parseInt(w); if (Integer.parseInt(w) == o.anno) continue; } p.add(w); } if (p.isEmpty()) return o;
      List<int[]> l = new ArrayList<>(); int m = 99;
      for (int i = 0; i < auto.size(); i++) { String t = piane.get(i); int v = 0; for (String w : p) { boolean corta = w.length() < 2; int k = (corta ? t + " " : t).indexOf(" " + w + (corta ? " " : "")); if (k < 0) { v = -1; break; } int e = k + w.length() + 1; v += e == t.length() || e < t.length() && t.charAt(e) == ' ' ? 2 : 1; } if (v < 0) continue; Versione x = auto.get(i); int d = o.anno == 0 ? 0 : o.anno < x.da ? x.da - o.anno : o.anno > x.a ? o.anno - x.a : 0; if (d > 6) continue; l.add(new int[]{d, -v, t.length(), i}); m = Math.min(m, d); }
      if (l.isEmpty()) return o; final int min = m, anno = o.anno; l.removeIf(x -> x[0] > min); l.sort((a, b) -> { Versione x = auto.get(a[3]), y = auto.get(b[3]); int c = Integer.compare(a[1], b[1]); if (c == 0 && anno == 0) c = Integer.compare(y.a, x.a); if (c == 0) c = Integer.compare(a[2], b[2]); return c != 0 ? c : Integer.compare(x.kw, y.kw); });
      for (int i = 0; i < Math.min(max, l.size()); i++) o.l.add(auto.get(l.get(i)[3])); o.tutte = l.size(); o.vicino = min; return o;
    }
    private boolean modello(List<String> p) { for (String w : p) if (!marche.contains(w) && !w.matches("\\d\\.\\d")) return true; return false; }
    private List<Versione> trova(List<String> p, int al, String y) { List<Versione> o = new ArrayList<>(); if (modello(p)) for (Versione x : cerca(String.join(" ", p) + y, 400).l) if (x.al == al && x.ufficiale() != 0) o.add(x); return o; }
    /** I consumi di un veicolo dal suo nome e anno: {città, extraurbano, autostrada, ufficiale, quante versioni}; per il GPL si parte dalla stessa auto a benzina. Null se non si trova. */
    public double[] ufficiale(Map<String, Object> v) {
      if (n(v, "moto") != 0 || s(v, "nome").isEmpty()) return null; int anno = (int) n(v, "anno"), al0 = al(v); String y = anno > 0 ? " " + anno : ""; List<String> tutte = new ArrayList<>(); for (String w : piatto(s(v, "nome")).split(" ")) if (!w.equals(String.valueOf(anno)) && !w.isEmpty()) tutte.add(w);
      for (double[] g : al0 == 2 || al0 == 3 ? new double[][]{{al0, 1}, {0, RESA[al0]}} : new double[][]{{al0, 1}}) { int al = (int) g[0]; double k = g[1]; List<String> p = tutte; List<Versione> l = trova(p, al, y);
        // via le parole che nell'elenco non ci sono, come un soprannome o il colore
        if (l.isEmpty() && modello(p)) { List<String> q = new ArrayList<>(); for (String w : p) if ((w.length() > 2 || marche.contains(w)) && !cerca(w + y, 1).l.isEmpty()) q.add(w); p = q; l = trova(p, al, y); while (l.isEmpty() && modello(p)) { p = p.subList(0, p.size() - 1); l = trova(p, al, y); } }
        if (l.isEmpty()) continue; l.sort(Comparator.comparingDouble(Versione::ufficiale)); Versione a = l.get(l.size() >> 1); double[] c = daArchivio(a, anno); if (c != null) return new double[]{giro1(c[0] * k), giro1(c[1] * k), giro1(c[2] * k), giro1(a.ufficiale() * k), l.size()}; }
      return null;
    }
  }
  /** Passando da un carburante all'altro cambia l'energia di un litro. */
  private static final double[] RESA = {1, 1, 1.28, .67};
  public static double[] converti(double[] c, int da, int a) { double k = (a >= 0 && a < 4 ? RESA[a] : 1) / (da >= 0 && da < 4 ? RESA[da] : 1); return new double[]{giro1(c[0] * k), giro1(c[1] * k), giro1(c[2] * k)}; }
  public static int cv(double kw) { return (int) Math.round(kw * 1.35962); }
  public static String cambioDi(String c) { return c.startsWith("M") ? "manuale" : c.startsWith("A") ? "automatica" : ""; }
}
