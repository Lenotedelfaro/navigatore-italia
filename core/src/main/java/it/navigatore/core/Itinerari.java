package it.navigatore.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.regex.Pattern;

/** Gli itinerari da proporre, con le stesse regole della pagina web (itinerari.js): percorsi già calcolati e percorribili, mai inventati. */
public final class Itinerari {
  private Itinerari() {}
  public static final String CONSIGLIATO = "Consigliato", ALTRA = "Alternativa", NO_A = "No autostrade";
  private static final double A_SENZA_VEICOLO = .1; // euro al chilometro, solo per mettere in fila i percorsi: non si mostra mai
  /** Quanti euro vale un'ora in meno, secondo che cosa conta di più per chi guida. */
  public static double peso(String s) { return s.equals("tempo") ? 40 : s.equals("spesa") ? 5 : 15; }

  /** I numeri di un percorso. [tot] è la spesa in euro, NaN se manca il veicolo o il prezzo. */
  public static final class Voce { public Route r; public double q, tot = Double.NaN, ped; public int curve; public boolean senza;
    public Voce(Route r, double tot, double ped, boolean senza) { this.r = r; this.tot = tot; this.ped = ped; this.senza = senza; q = quota(r)[0]; if (r.tratti == null) curve = curve(r); else for (Route t : r.tratti) curve += curve(t); } }
  /** Una strada proposta: [k] dà il colore, [anche] dice che cosa altro è la consigliata. */
  public static final class Scelta { public String k, nome, anche; public Voce x; public Scelta(String k, String nome, String anche, Voce x) { this.k = k; this.nome = nome; this.anche = anche; this.x = x; } }

  private static final Pattern A = Pattern.compile("^(A|RA)\\s?\\d.*"), E = Pattern.compile("^(E|T)\\s?\\d.*");
  private static final Map<Route, double[]> quote = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
  /** {quota di strada che è davvero autostrada, metri di autostrada subito alla partenza}. TomTom segna così anche le superstrade: vale solo se lo dice pure la sigla, o se si paga. */
  public static double[] quota(Route r) {
    double[] o = quote.get(r); if (o != null) return o; double s = 0, prima = 0; int k = 0; boolean si = false, segni = r.motorway;
    for (int i = 1; i < r.size(); i++) {
      while (k < r.maneuvers.size() && r.maneuvers.get(k).at <= r.cum[i - 1] + 1) { String f = r.maneuvers.get(k++).ref; if (A.matcher(f).matches()) si = true; else if (!f.isEmpty() && !E.matcher(f).matches() || f.isEmpty() && !segni) si = false; }
      boolean mot = (r.flags[i] & Route.AUTOSTRADA) != 0, casello = (r.flags[i] & Route.PEDAGGIO) != 0;
      if (r.offline ? mot : segni ? mot && (si || casello) : si || casello) { s += r.cum[i] - r.cum[i - 1]; if (r.cum[i - 1] - prima < 400) prima = r.cum[i]; }
    }
    o = new double[]{r.meters > 0 ? s / r.meters : 0, prima}; quote.put(r, o); return o;
  }
  /** Metri di autostrada, o a pedaggio, e quanti di questi sono subito alla partenza: chi c'è già dentro deve pur arrivare all'uscita. */
  public static double[] dentro(Route r, boolean pagate) {
    if (!pagate) { double[] q = quota(r); return new double[]{q[0] * r.meters, q[1]}; } if (!r.toll) return new double[]{0, 0};
    boolean segni = false; double s = 0, p = 0; for (int i = 1; i < r.size(); i++) if ((r.flags[i] & Route.PEDAGGIO) != 0) { segni = true; s += r.cum[i] - r.cum[i - 1]; if (r.cum[i - 1] - p < 400) p = r.cum[i]; } return segni ? new double[]{s, p} : new double[]{r.meters, 0};
  }
  /** Curve strette: la strada gira più di 50 gradi in 60 metri, lontano dagli incroci e dalle rotatorie. È una stima dalla forma della strada. */
  public static int curve(Route r) {
    int n = r.size(), c = 0, k = 0, j = 1; double ultima = -1e9, s = 0; double[] g = new double[n];
    for (int i = 1; i < n - 1; i++) g[i] = r.cum[i] - r.cum[i - 1] > .5 && r.cum[i + 1] - r.cum[i] > .5 ? Geo.angle(Geo.bearing(r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]), Geo.bearing(r.lat[i], r.lon[i], r.lat[i + 1], r.lon[i + 1])) : 0;
    for (int i = 1; i < n - 1; i++) { s += g[i]; while (r.cum[i] - r.cum[j] > 60) s -= g[j++]; while (k < r.maneuvers.size() && r.maneuvers.get(k).at < r.cum[i] - 120) k++; if (Math.abs(s) > 50 && r.cum[i] - ultima > 90 && !(k < r.maneuvers.size() && r.maneuvers.get(k).at <= r.cum[i] + 90)) { c++; ultima = r.cum[i]; } }
    return c;
  }
  private static final Map<Route, Set<Long>> celle = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
  private static Set<Long> celle(Route r) {
    Set<Long> s = celle.get(r); if (s != null) return s; s = new HashSet<>();
    for (int i = 1; i < r.size(); i++) { int n = Math.max(1, (int) Math.ceil((r.cum[i] - r.cum[i - 1]) / 250)); for (int k = 0; k <= n; k++) s.add(Math.round((r.lon[i - 1] + (r.lon[i] - r.lon[i - 1]) * k / n) / .004) * 100_000L + Math.round((r.lat[i - 1] + (r.lat[i] - r.lat[i - 1]) * k / n) / .003)); }
    celle.put(r, s); return s;
  }
  /** Quanta strada hanno in comune due percorsi, da 0 a 1. */
  public static double comune(Route a, Route b) { Set<Long> x = celle(a), y = celle(b); if (x.isEmpty() || y.isEmpty()) return 0; int n = 0; for (Long c : x) if (y.contains(c)) n++; return (double) n / Math.min(x.size(), y.size()); }
  /** Lo stesso viaggio con differenze che non si notano. */
  public static boolean uguali(Route a, Route b, double quanto) { return a == b || Math.abs(a.meters - b.meters) < Math.max(300, a.meters * .15) && comune(a, b) > quanto; }

  /** Due tratti come una strada sola, che si vede e si conta tutta. In guida si segue un tratto per volta. */
  public static Route somma(Route a, Route b) {
    List<double[]> p = new ArrayList<>(); for (int i = 0; i < a.size(); i++) p.add(new double[]{a.lat[i], a.lon[i]}); for (int i = 0; i < b.size(); i++) p.add(new double[]{b.lat[i], b.lon[i]}); Route r = new Route(p); int n = a.size(); r.meters = a.meters + b.meters;
    for (int i = 0; i < r.size(); i++) { Route x = i < n ? a : b; int k = i < n ? i : i - n; r.cum[i] = x.cum[k] + (i < n ? 0 : a.meters); r.time[i] = x.time[k] + (i < n ? 0 : a.seconds); r.limit[i] = x.limit[k]; r.flags[i] = k == 0 ? 0 : x.flags[k]; }
    for (Route x : new Route[]{a, b}) for (Maneuver m : x.maneuvers) { Maneuver k = new Maneuver(m.type, m.index + (x == a ? 0 : n)); k.at = m.at + (x == a ? 0 : a.meters); k.exit = m.exit; k.street = m.street; k.ref = m.ref; r.maneuvers.add(k); }
    r.seconds = a.seconds + b.seconds; r.delay = a.delay >= 0 && b.delay >= 0 ? a.delay + b.delay : -1; r.toll = a.toll || b.toll; r.motorway = a.motorway || b.motorway; r.ferry = a.ferry || b.ferry; r.offline = a.offline && b.offline; r.unpavedMeters = a.unpavedMeters + b.unpavedMeters; r.ascent = a.ascent + b.ascent;
    Route lungo = a.meters >= b.meters ? a : b; r.via = lungo.via; r.ref = lungo.ref; r.label = a.label; r.tratti = new Route[]{a, b}; quote.put(r, new double[]{r.meters > 0 ? (quota(a)[0] * a.meters + quota(b)[0] * b.meters) / r.meters : 0, quota(a)[1]}); return r;
  }
  /** Una strada del percorso con i suoi metri. */
  public static final class Strada { public final String nome; public double metri; Strada(String n) { nome = n; } }
  /** Le strade principali nell'ordine in cui si fanno. Restano fuori quelle di pochi metri. */
  public static List<Strada> strade(Route r, int quante) {
    Map<String, Strada> m = new LinkedHashMap<>(); for (int i = 0; i < r.maneuvers.size(); i++) { Maneuver x = r.maneuvers.get(i); String n = !x.ref.isEmpty() ? x.ref : x.street; double l = (i + 1 < r.maneuvers.size() ? r.maneuvers.get(i + 1).at : r.meters) - x.at; if (!n.isEmpty() && l > 0) m.computeIfAbsent(n, Strada::new).metri += l; }
    List<Strada> lunghe = new ArrayList<>(m.values()); lunghe.sort((a, b) -> Double.compare(b.metri, a.metri)); double poco = Math.max(300, r.meters * .03); Set<Strada> scelte = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    for (Strada x : lunghe) if (x.metri >= poco && scelte.size() < quante) scelte.add(x); if (scelte.isEmpty() && !lunghe.isEmpty()) scelte.add(lunghe.get(0)); List<Strada> o = new ArrayList<>(); for (Strada x : m.values()) if (scelte.contains(x)) o.add(x); return o;
  }
  /** Le stesse strade in poche lettere, «SS90, A16, A1»: se non ci stanno tutte restano le più lunghe. */
  public static String inBreve(Route r, int lettere) {
    for (int n = 4; n > 1; n--) { StringBuilder b = new StringBuilder(); for (Strada x : strade(r, n)) b.append(b.length() > 0 ? ", " : "").append(x.nome); if (b.length() <= lettere) return b.toString(); } List<Strada> l = strade(r, 1); return l.isEmpty() ? "" : l.get(0).nome;
  }
  /** Quanto pesa un percorso: spesa, tempo e curve insieme. Il più basso è il migliore. */
  public static double punti(Voce x, double ora) { return (Double.isNaN(x.tot) ? x.ped + x.r.meters / 1000 * A_SENZA_VEICOLO : x.tot) + x.r.seconds / 3600 * ora + x.curve * .05 + (x.r.unpavedMeters > 50 ? x.r.unpavedMeters / 200 : 0); }
  private static Voce min(Collection<Voce> l, ToDoubleFunction<Voce> f) { Voce m = null; for (Voce x : l) if (m == null || f.applyAsDouble(x) < f.applyAsDouble(m)) m = x; return m; }
  private static boolean sola(List<Voce> l, Voce x, ToDoubleFunction<Voce> f, double meno) { for (Voce y : l) if (y != x && !(f.applyAsDouble(x) < f.applyAsDouble(y) * meno)) return false; return true; }

  /** Mette in fila le strade trovate, fino a quattro: prima la consigliata, poi le altre dalla più veloce, ognuna con il suo pregio. Non se ne scarta nessuna, tranne i doppioni. */
  public static List<Scelta> scegli(List<Voce> voci, String peso) {
    List<Scelta> out = new ArrayList<>(); if (voci.isEmpty()) return out; double ora = peso(peso); List<Voce> tutte = new ArrayList<>(voci), v = new ArrayList<>(); tutte.sort((a, b) -> Double.compare(punti(a, ora), punti(b, ora)));
    for (Voce x : tutte) { boolean gia = false; for (Voce y : v) if (uguali(y.r, x.r, .95)) { gia = true; break; } if (!gia) v.add(x); }
    Voce veloce = min(v, x -> x.r.seconds), c = v.get(0); double t = veloce.r.seconds;
    // la strada che si propone da sola non può far perdere troppo tempo: al massimo il 15% in più della più veloce, mai oltre venti minuti
    if (!peso.equals("tempo") && !peso.equals("spesa")) for (Voce x : v) if (x.r.seconds <= t + Math.min(1200, Math.max(300, t * .15))) { c = x; break; }
    List<Voce> l = new ArrayList<>(v); l.remove(c); l.sort((a, b) -> Double.compare(a.r.seconds, b.r.seconds)); if (l.size() > 3) l = new ArrayList<>(l.subList(0, 3)); l.add(0, c);
    boolean conA = false, conP = false; for (Voce x : l) { conA |= x.q > .25; conP |= x.r.toll; } Set<String> usati = new HashSet<>(), presi = new HashSet<>(); String anche = "";
    if (l.size() > 1) for (String n : pregi(l, c, c, veloce, conA, conP)) if (!n.equals("Più veloce") && !n.startsWith("Via ")) { anche = n; break; } if (!anche.isEmpty() && c != veloce) usati.add(anche);
    for (Voce x : l) {
      if (x == c) { out.add(new Scelta("c", CONSIGLIATO, c == veloce ? "" : anche, x)); continue; } String nome = ALTRA; for (String n : pregi(l, x, c, veloce, conA, conP)) if (!usati.contains(n)) { nome = n; break; } usati.add(nome);
      String k = "d"; if (nome.equals(NO_A)) k = "n"; else for (String q : new String[]{"a", "b", "d"}) if (!presi.contains(q)) { k = q; break; } presi.add(k); out.add(new Scelta(k, nome, "", x));
    }
    return out;
  }
  private static List<String> pregi(List<Voce> l, Voce x, Voce c, Voce veloce, boolean conA, boolean conP) {
    List<String> o = new ArrayList<>(); if (conA && x.q < .01 && !x.r.toll) o.add(NO_A); if (conP && !x.r.toll) o.add("Senza pedaggio"); if (x == veloce) o.add("Più veloce"); if (sola(l, x, y -> y.r.meters, .95)) o.add("Più corto"); if (sola(l, x, y -> Double.isNaN(y.tot) ? 1e9 : y.tot, .97)) o.add("Meno spesa");
    if (!conA && sola(l, x, y -> y.curve, .8)) o.add("Meno curve"); if (!x.r.ref.isEmpty() && !x.r.ref.equals(c.r.ref)) o.add("Via " + x.r.ref); return o;
  }
  /** I colori delle strade proposte, sulla mappa chiara e su quella scura. */
  public static int colore(String k, boolean scuro) { int i = Math.max(0, "cabnd".indexOf(k)); return scuro ? new int[]{0xff5aa2ff, 0xff35c47c, 0xffc08bff, 0xffff9d42, 0xffff7aad}[i] : new int[]{0xff1450ff, 0xff0a7d3c, 0xff8a2bd0, 0xffd96400, 0xffc2185b}[i]; }
  /** Il confronto fra la consigliata e la più veloce o, se è lei, la più economica: secondi in più, euro in meno, curve in meno. */
  public static final class Perche { public Voce contro; public double t, e; public int curve; }
  private static double spesa(Voce x) { return Double.isNaN(x.tot) ? x.ped : x.tot; }
  public static Perche perche(List<Scelta> l) {
    Voce c = null; List<Voce> altre = new ArrayList<>(); for (Scelta v : l) if (v.k.equals("c") && c == null) c = v.x; else if (!v.k.equals("c")) altre.add(v.x); if (c == null || altre.isEmpty()) return null;
    Perche p = new Perche(); Voce v = min(altre, x -> x.r.seconds); if (!(v.r.seconds < c.r.seconds - 60)) { v = min(altre, Itinerari::spesa); if (!(spesa(v) < spesa(c) - .3)) return p; }
    p.contro = v; p.t = c.r.seconds - v.r.seconds; p.e = spesa(v) - spesa(c); p.curve = v.curve - c.curve; return p;
  }
  /** Quanti secondi in più del più veloce. */
  public static double ritardo(List<Scelta> l, Scelta s) { double m = 1e18; for (Scelta v : l) m = Math.min(m, v.x.r.seconds); return s.x.r.seconds - m; }
}
