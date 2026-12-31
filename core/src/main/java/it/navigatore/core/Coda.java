package it.navigatore.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Code in viaggio: si chiede di nuovo il traffico e si guarda se la strada scelta conviene ancora. Stesse regole della pagina (coda.js). */
public final class Coda {
  private Coda() {}
  /** Ogni quattro minuti e mezzo, finché mancano almeno otto chilometri. */
  public static final long OGNI = 270000; public static final double MINIMO = 8000;

  /** Il pezzo di un percorso fra due distanze: solo la strada. */
  public static Route tra(Route r, double da, double a) {
    List<double[]> p = new ArrayList<>(); p.add(punto(r, da)); for (int i = 1; i < r.size(); i++) if (r.cum[i] > da && r.cum[i] < a) p.add(new double[]{r.lat[i], r.lon[i]}); p.add(punto(r, a)); return new Route(p);
  }
  private static double[] punto(Route r, double at) { return StreetNames.pointAt(r, at); }
  /** Quello che resta del percorso che si sta seguendo, come una strada intera: [secondi] sono quelli che mancano secondo la guida. */
  public static Route resto(Route r, double at, double secondi) {
    int k = 1, n = r.size(); while (k < n - 1 && r.cum[k] <= at) k++; double l = r.cum[k] - r.cum[k - 1], t = r.time[k - 1] + (l > 0 ? (r.time[k] - r.time[k - 1]) * Math.max(0, at - r.cum[k - 1]) / l : 0);
    List<double[]> p = new ArrayList<>(); p.add(punto(r, at)); for (int i = k; i < n; i++) p.add(new double[]{r.lat[i], r.lon[i]}); Route x = new Route(p); x.meters = r.meters - at; boolean segni = false;
    for (int i = 0; i < x.size(); i++) { int j = Math.max(k, k + i - 1); x.cum[i] = i == 0 ? 0 : r.cum[j] - at; x.time[i] = i == 0 ? 0 : r.time[j] - t; x.limit[i] = r.limit[j]; x.flags[i] = i == 0 ? 0 : r.flags[j]; } for (int i = 1; i < n; i++) if ((r.flags[i] & Route.PEDAGGIO) != 0) segni = true;
    Maneuver prima = null; for (Maneuver m : r.maneuvers) if (m.at <= at) prima = m; if (prima != null) x.maneuvers.add(copia(prima, 0)); for (Maneuver m : r.maneuvers) if (m.at > at) x.maneuvers.add(copia(m, m.index - k + 1));
    x.offline = r.offline; x.finish(); if (!segni) x.toll = r.toll; x.seconds = secondi; x.delay = -1; x.label = r.label; return x;
  }
  /** Secondi che mancano da quel punto, secondo il percorso. */
  public static double manca(Route r, double at) { int k = tratto(r, at); double l = r.cum[k] - r.cum[k - 1]; return Math.max(0, r.seconds - r.time[k - 1] - (l > 0 ? (r.time[k] - r.time[k - 1]) * (at - r.cum[k - 1]) / l : 0)); }
  private static int tratto(Route r, double at) { int k = 1; while (k < r.size() - 1 && r.cum[k] <= at) k++; return k; }
  /** Il tempo che manca diventa quello di adesso, senza toccare la strada né le indicazioni. */
  public static boolean correggi(Route r, double at, double secondi) {
    double m = manca(r, at), k = secondi / m; if (!(m > 60) || !(k > .4 && k < 4)) return false; double t0 = r.seconds - m; for (int i = tratto(r, at); i < r.size(); i++) if (r.time[i] > t0) r.time[i] = t0 + (r.time[i] - t0) * k; r.seconds = t0 + secondi; return true;
  }
  private static Maneuver copia(Maneuver m, int i) { Maneuver k = new Maneuver(m.type, i); k.exit = m.exit; k.street = m.street; k.ref = m.ref; return k; }
  /** La stessa strada, quasi metro per metro. */
  public static boolean stessa(Route a, Route b) { return Math.abs(a.meters - b.meters) < Math.max(150, a.meters * .02) && Itinerari.comune(a, b) > .95; }
  /** Il tratto più lungo di [r] che [b] non fa: {da, a} in metri, oppure null. */
  public static double[] diverso(Route r, Route b) {
    Map<Long, List<double[]>> g = new HashMap<>(); // i punti di b per caselle, per non cercare ogni volta su tutta la strada
    for (int i = 1; i < b.size(); i++) { int n = Math.max(1, (int) Math.ceil((b.cum[i] - b.cum[i - 1]) / 60)); for (int k = 0; k <= n; k++) { double la = b.lat[i - 1] + (b.lat[i] - b.lat[i - 1]) * k / n, lo = b.lon[i - 1] + (b.lon[i] - b.lon[i - 1]) * k / n; g.computeIfAbsent(casella(la, lo, 0, 0), z -> new ArrayList<>()).add(new double[]{la, lo}); } }
    double passo = Math.max(100, r.meters / 200), da = -1; double[] m = null;
    for (double at = 0; ; at += passo) { boolean fine = at > r.meters, vicino = fine; if (!fine) { double[] p = punto(r, at); cerca: for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) { List<double[]> l = g.get(casella(p[0], p[1], i, j)); if (l != null) for (double[] q : l) if (Geo.dist(p[0], p[1], q[0], q[1]) < 90) { vicino = true; break cerca; } } }
      if (vicino) { double a = fine ? r.meters : at; if (da >= 0 && (m == null || a - da > m[1] - m[0])) m = new double[]{da, a}; da = -1; } else if (da < 0) da = at; if (fine) break; }
    return m != null && m[1] - m[0] > 300 ? m : null;
  }
  private static long casella(double la, double lo, int i, int j) { return (Math.round(lo / .004) + i) * 1_000_003L + Math.round(la / .003) + j; }

  /** Chiede i percorsi con il traffico di adesso fra due punti {lat, lon}. */
  public interface Chiedi { List<Route> fra(double[] da, double[] a, double direzione) throws Exception; }
  /** [mia]: la strada che si sta facendo con i tempi di adesso, null se il servizio non la conosce. Non si inventa un tempo. */
  public static final class Esito { public Route mia; public List<Route> altre = new ArrayList<>(); }
  /** Quanto ci vuole adesso per la strada in corso, e quali altre ci sono. Se il servizio non la propone più, si misura passando da un punto che ha solo lei. */
  public static Esito guarda(Route r, double at, double[] p, double rotta, Chiedi chiedi) throws Exception {
    Route qui = tra(r, at, r.meters); int u = r.size() - 1; double[] a = {r.lat[u], r.lon[u]}; List<Route> rs = chiedi.fra(p, a, rotta); if (rs.isEmpty()) return null; Esito e = new Esito(); for (Route x : rs) if (e.mia == null && stessa(qui, x)) e.mia = x; else e.altre.add(x); if (e.mia != null) return e;
    Route veloce = rs.get(0); for (Route x : rs) if (x.seconds < veloce.seconds) veloce = x; double[] d = diverso(qui, veloce); if (d == null) return e;
    double m = (d[0] + d[1]) / 2; double[] q = punto(qui, m), qp = {q[0], q[1]}; Route x = uguale(tra(qui, 0, m), chiedi.fra(p, qp, rotta)); if (x == null) return e; Route y = uguale(tra(qui, m, qui.meters), chiedi.fra(qp, a, q[2])); if (y == null) return e;
    e.mia = Itinerari.somma(x, y); for (double[] c : x.code) e.mia.code.add(c); for (double[] c : y.code) e.mia.code.add(new double[]{c[0] + x.meters, c[1]}); return e;
  }
  private static Route uguale(Route r, List<Route> l) { for (Route x : l) if (stessa(r, x)) return x; return null; }

  /** La coda che pesa di più. */
  public static final class Fila { public int minuti; public String dove = ""; public double fra; }
  private static String chiama(Maneuver m) { return !m.ref.isEmpty() ? m.ref : m.street; }
  public static Fila peggiore(Route mia, Route r, double at) {
    double[] p = null; if (mia != null) for (double[] c : mia.code) if (c[1] >= 60 && (p == null || c[1] > p[1])) p = c; if (p == null) return null;
    Fila f = new Fila(); double dove = at + p[0] + 5; for (Maneuver m : r.maneuvers) if (m.at <= dove) f.dove = chiama(m); f.minuti = (int) Math.round(Math.max(p[1], mia.delay) / 60); f.fra = p[0]; return f;
  }
  private static boolean e(String s, String r) { return Pattern.compile(r).matcher(s).find(); }
  /** «sull’A16», «sulla SS96», «su Via Roma» */
  public static String sulla(String s) { return s.isEmpty() ? "più avanti" : e(s, "^(A|E)\\s?\\d") ? "sull’" + s : e(s, "^(SS|SP|SR|RA|SC|S)\\s?\\d") ? (s.startsWith("RA") ? "sul " : "sulla ") + s : "su " + s; }
  /** «per l’A16», «per la SS96», «per Via Roma» */
  public static String perLa(String s) { return e(s, "^(A|E)\\s?\\d") ? "per l’" + s : e(s, "^(SS|SP|SR|SC|S)\\s?\\d") ? "per la " + s : s.startsWith("RA") ? "per il " + s : "per " + s; }
  /** La strada più lunga nel pezzo che cambia: serve a dire di dove si passa. */
  public static String nome(Route b, double[] d) {
    if (d == null) return ""; Map<String, Double> m = new LinkedHashMap<>(); for (int i = 0; i < b.maneuvers.size(); i++) { Maneuver x = b.maneuvers.get(i); double da = Math.max(d[0], x.at), a = Math.min(d[1], i + 1 < b.maneuvers.size() ? b.maneuvers.get(i + 1).at : b.meters); String n = chiama(x); if (!n.isEmpty() && a > da) m.merge(n, a - da, Double::sum); }
    String s = ""; double l = 0; for (Map.Entry<String, Double> x : m.entrySet()) if (x.getValue() > l) { l = x.getValue(); s = x.getKey(); } return s;
  }
  /** Quanto manca prima del bivio, negativo se non c'è: chi ci è già sopra non fa in tempo a decidere. */
  public static double bivio(Route b, Route qui) { double[] d = diverso(b, qui); return d == null ? -1 : d[0]; }
}
