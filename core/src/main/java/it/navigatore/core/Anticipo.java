package it.navigatore.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Prepara in anticipo la risposta agli errori di strada. Mentre si guida guarda gli incroci più avanti e, per ogni via che si potrebbe
 * imboccare per sbaglio, calcola come riprendere il percorso: il resto del viaggio non si tocca. Quando l'errore succede la strada è già pronta.
 */
public final class Anticipo {
  /** Chi calcola: il motore dell'app, oppure lo stesso motore dentro la pagina web. */
  public interface Motore {
    /** Un solo percorso. */
    Route uno(RouteRequest q) throws Exception;
    /** Un tratto corto con le strade laterali di ogni incrocio. */
    Tratto tratto(RouteRequest q) throws Exception;
  }
  public static final class Tratto { public Route route; public List<Bivio> bivi = new ArrayList<>(); }
  /** Una strada che lascia il percorso dopo {@code at} metri. */
  public static final class Bivio {
    public double at; public final List<double[]> punti; Route pronta; boolean provata, svolta, detta, rifinita; String motivo;
    /** Distingue le strade che partono dallo stesso incrocio. */
    public int id;
    public Bivio(double at, List<double[]> punti) { this.at = at; this.punti = punti; }
    /** Il rientro, che comincia dall'incrocio; null se non è ancora pronto o non esiste. */
    public Route pronta() { return pronta; }
  }

  private final Motore motore; private final StreetNames nomi; private final java.util.function.Predicate<Route> ammesso;
  private int conta; private Route r; private double fino; private final List<Bivio> bivi = new ArrayList<>(); private Bivio dubbio; private int conferme;
  /** Millesimi di secondo dedicati al massimo a un calcolo: se serve di più si passa oltre. */
  public long massimo = 4000;
  /** Solo per le prove: racconta ogni decisione. */
  public List<String> spia;
  /** Quanti rientri sono stati preparati, per le prove. */
  public int preparati;

  public Anticipo(Motore motore, StreetNames nomi, java.util.function.Predicate<Route> ammesso) { this.motore = motore; this.nomi = nomi; this.ammesso = ammesso; }

  /** I rientri pronti da quando lo si è chiesto l'ultima volta: la pagina web li tiene da parte e decide da sola. */
  public synchronized List<Bivio> nuovi() { List<Bivio> l = new ArrayList<>(); for (Bivio b : bivi) if (b.pronta != null && !b.detta) { b.detta = true; l.add(b); } return l; }

  /** Che cosa si sa delle strade laterali vicino a un punto del percorso. */
  public synchronized String stato(double at) {
    StringBuilder s = new StringBuilder("guardato fino a " + Math.round(fino)); for (Bivio b : bivi) if (Math.abs(b.at - at) < 40) s.append("; a ").append(Math.round(b.at)).append(b.pronta != null ? " pronta" : b.provata ? " non riuscita" + (b.motivo == null ? "" : " (" + b.motivo + ")") : " da fare").append(b.svolta ? ", svolta" : ""); return s.toString();
  }

  private synchronized void segui(Route nuovo) { if (nuovo == r) return; r = nuovo; fino = 0; bivi.clear(); dubbio = null; conferme = 0; }

  /**
   * Fa un pezzetto di lavoro, il più urgente. Lento: va chiamato da un filo a bassa priorità, finché restituisce vero.
   * @param metri a che punto del percorso si è; @param soloSvolte per risparmiare batteria guarda solo gli incroci dove si deve girare
   */
  public boolean lavora(Route percorso, double metri, double v, RouteRequest q, boolean soloSvolte) throws Exception {
    segui(percorso); boolean piedi = q.mode == RouteRequest.Mode.PIEDI; double avanti = piedi ? 160 : Math.max(400, Math.min(2600, v * 32));
    if (fino < metri) fino = Math.max(0, metri - 10);
    if (fino < metri + avanti && fino < percorso.meters - 80) { esplora(percorso, metri, Math.min(percorso.meters - 30, fino + (v > 22 ? 1800 : piedi ? 250 : 700)), q); return true; }
    Bivio b = null; double m = 1e9;
    synchronized (this) {
      for (int i = bivi.size() - 1; i >= 0; i--) if (bivi.get(i).at < metri - 200) bivi.remove(i);
      for (Bivio x : bivi) { if (x.provata || x.at < metri - 15 || x.at > metri + avanti || soloSvolte && !x.svolta) continue; double u = (x.at - metri) * (x.svolta ? 0.4 : 1); if (u < m) { m = u; b = x; } }
      // finiti quelli urgenti, dove il rientro chiede di girarsi si cerca una via che prosegua
      if (b == null && !soloSvolte) for (Bivio x : bivi) if (x.pronta != null && !x.rifinita && x.at > metri + v * 2 && x.at < metri + avanti && x.pronta.maneuvers.get(0).type == Maneuver.Type.INVERSIONE && x.at - metri < m) { m = x.at - metri; b = x; }
      if (b != null) { if (b.provata) b.rifinita = true; else b.provata = true; }
    }
    if (b == null) return false;
    try { Route p = rientro(percorso, b, q, !b.rifinita); synchronized (this) { if (percorso == r && p != null) { b.pronta = p; b.detta = false; preparati++; } } }
    catch (Exception e) { if (String.valueOf(e.getMessage()).contains("annullato")) { if (b.rifinita) b.rifinita = false; else b.provata = false; throw e; } b.motivo = e.getMessage(); /* da lì non si rientra: si farà il calcolo completo */ }
    return true;
  }

  private void esplora(Route p, double metri, double a, RouteRequest q) throws Exception {
    double da = fino; List<Bivio> nuovi = new ArrayList<>();
    double[] x = StreetNames.pointAt(p, da), y = StreetNames.pointAt(p, a); RouteRequest c = q.copy(); c.fromLat = x[0]; c.fromLon = x[1]; c.heading = x[2]; c.toLat = y[0]; c.toLon = y[1]; c.via.clear(); c.alternatives = 0; c.suStrada = true; c.prima = null; c.massimo = massimo;
    Tratto t = null; try { t = motore.tratto(c); } catch (Exception e) { if (String.valueOf(e.getMessage()).contains("annullato")) throw e; }
    boolean uguale = t != null && Math.abs(t.route.meters - (a - da)) < 60 + 0.1 * (a - da);
    if (uguale) for (double k = 10; k < t.route.meters - 10 && uguale; k += 35) { double[] w = StreetNames.pointAt(t.route, k); if (tratto(p, da - 40, a + 40, w[0], w[1])[1] > 16) uguale = false; }
    if (!uguale && System.getProperty("spiega") != null) { double p1 = 0; if (t != null) for (double k = 10; k < t.route.meters - 10; k += 35) { double[] w = StreetNames.pointAt(t.route, k); p1 = Math.max(p1, tratto(p, da - 40, a + 40, w[0], w[1])[1]); } System.out.printf("  diverso %.0f-%.0f: %s, lontano %.0f%n", da, a, t == null ? "niente" : Math.round(t.route.meters), p1); }
    if (!uguale) { if (a - da > 260) { esplora(p, metri, da + (a - da) / 2, q); return; } synchronized (this) { fino = a; } return; } // la mappa del telefono qui è diversa: si passa oltre
    for (Bivio b : t.bivi) {
      double[] g = b.punti.get(0), at = tratto(p, da + b.at - 60, da + b.at + 60, g[0], g[1]); if (at[1] > 14) continue; b.at = at[0];
      // una corsia che corre accanto non è una strada sbagliata
      double[] f = lungo(b.punti, 45); if (lunga(b.punti) > 40 && tratto(p, b.at - 60, b.at + 90, f[0], f[1])[1] < 11) continue;
      for (Maneuver m : p.maneuvers) if (Math.abs(m.at - b.at) < 30 && m.type != Maneuver.Type.PARTI && m.type != Maneuver.Type.ARRIVO) b.svolta = true;
      b.id = ++conta; nuovi.add(b);
    }
    synchronized (this) { if (p == r) { bivi.addAll(nuovi); fino = a; } }
  }

  /** Dall'incrocio si entra nella strada sbagliata, poi si rientra. */
  private Route rientro(Route p, Bivio b, RouteRequest q, boolean svelto) throws Exception {
    double qui = Math.min(q.mode == RouteRequest.Mode.PIEDI ? 15 : 30, lunga(b.punti) * 0.7); double[] s = lungo(b.punti, qui); RouteRequest c = q.copy(); c.fromLat = s[0]; c.fromLon = s[1]; c.heading = s[2]; c.suStrada = false; c.prima = null; c.massimo = massimo;
    Route x = Rientro.cerca(motore, nomi, ammesso, p, b.at, c, svelto);
    // davanti si aggiunge il pezzo dall'incrocio al punto di partenza
    List<double[]> l = new ArrayList<>(); double m = 0; l.add(b.punti.get(0));
    for (int i = 1; i < b.punti.size(); i++) { double[] a = b.punti.get(i - 1), z = b.punti.get(i); m += Geo.dist(a[0], a[1], z[0], z[1]); if (m >= qui - 3) break; l.add(z); }
    if (Geo.dist(s[0], s[1], x.lat[0], x.lon[0]) > 25) return null; // la partenza è stata spostata su un'altra strada
    int n = l.size(); for (int i = 0; i < x.size(); i++) l.add(new double[]{x.lat[i], x.lon[i]});
    Route o = new Route(l); o.adattato = true; o.offline = x.offline; o.ascent = x.ascent; o.delay = x.delay; o.label = x.label; double t = o.cum[n] / 7;
    for (int i = 0; i < n; i++) o.time[i] = o.cum[i] / 7; for (int i = 0; i < x.size(); i++) { o.time[i + n] = t + x.time[i]; o.limit[i + n] = x.limit[i]; o.flags[i + n] = x.flags[i]; } if (x.size() > 1) for (int i = 0; i <= n; i++) o.limit[i] = x.limit[1];
    o.seconds = t + x.seconds; for (Maneuver v : x.maneuvers) { Maneuver w = new Maneuver(v.type, v.type == Maneuver.Type.PARTI || v.index == 0 ? 0 : v.index + n); w.exit = v.exit; w.street = v.street; w.ref = v.ref; o.maneuvers.add(w); }
    o.finish(); o.via = x.via; o.ref = x.ref; return o;
  }

  /**
   * Da chiamare a ogni segnale: se si è entrati in una strada sbagliata già prevista restituisce il rientro pronto, altrimenti null.
   * @param metri a che punto del percorso si era; @param preciso la direzione viene anche dal giroscopio
   */
  public synchronized Route sbagliata(Route percorso, double lat, double lon, double dir, double v, double acc, double metri, boolean preciso) {
    if (percorso != r || bivi.isEmpty() || dir < 0 || acc > 30 || v < (0.8)) { dubbio = null; conferme = 0; return null; }
    double[] mio = tratto(r, metri - 60, metri + 120 + v * 3, lat, lon); double giroMio = Math.abs(Geo.angle(dir, mio[2])), limite = Math.max(8, Math.min(14, acc * 0.9)); Bivio b = null; double[] suo = null;
    for (Bivio x : bivi) { if (x.pronta == null || x.at > metri + 70 + v * 2 || x.at < metri - 120) continue; double[] d = verso(x.pronta, 260, lat, lon, dir); if (d == null || d[0] < 6 || d[1] > limite) continue; if (suo == null || d[1] < suo[1]) { suo = d; b = x; } }
    if (spia != null) { StringBuilder s = new StringBuilder(String.format(java.util.Locale.ROOT, "m %.0f v %.0f dir %.0f acc %.0f mio %.0f a %.0f giro %.0f", metri, v, dir, acc, mio[1], mio[0], giroMio)); for (Bivio x : bivi) if (Math.abs(x.at - metri) < 130) { double[] d = x.pronta == null ? null : verso(x.pronta, 260, lat, lon, dir); s.append(String.format(java.util.Locale.ROOT, " [%.0f %s]", x.at, d == null ? "-" : Math.round(d[0]) + "/" + Math.round(d[1]))); } spia.add(s.toString()); }
    // la strada giusta spiega la posizione altrettanto bene: nessun errore; con un segnale scarso servono più prove
    boolean scarso = acc > 13, certo = b != null && mio[1] > Math.max(10, acc * 0.9) && mio[1] > suo[1] + Math.max(5, acc * 0.5) && giroMio > 32, probabile = b != null && mio[1] > suo[1] + Math.max(8, acc) && mio[1] > acc * 1.3;
    if (!certo && !probabile) { dubbio = null; conferme = 0; return null; }
    conferme = b == dubbio ? conferme + 1 : 1; dubbio = b;
    return conferme >= (certo ? preciso && !scarso ? 1 : 2 : scarso ? 4 : 3) ? b.pronta : null;
  }

  /** Punto più vicino fra due distanze del percorso: {metri, distanza, direzione}. */
  private static double[] tratto(Route r, double da, double a, double la, double lo) {
    double d = 1e9, at = 0, dir = 0; for (int i = 1; i < r.size(); i++) { if (r.cum[i] < da) continue; if (r.cum[i - 1] > a) break; double[] p = Geo.project(la, lo, r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]); if (p[1] < d - 0.01) { d = p[1]; at = r.cum[i - 1] + (r.cum[i] - r.cum[i - 1]) * p[0]; dir = Geo.bearing(r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]); } }
    return new double[]{at, d, dir};
  }
  /** Come sopra dall'inizio del rientro, ma solo dove si va nella stessa direzione: un rientro può cominciare girandosi sulla stessa strada. */
  private static double[] verso(Route r, double a, double la, double lo, double dir) {
    double[] m = null; for (int i = 1; i < r.size() && r.cum[i - 1] <= a; i++) { double g = Geo.bearing(r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]); if (r.cum[i] - r.cum[i - 1] < 0.5 || Math.abs(Geo.angle(dir, g)) > 32) continue; double[] p = Geo.project(la, lo, r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]); if (m == null || p[1] < m[1]) m = new double[]{r.cum[i - 1] + (r.cum[i] - r.cum[i - 1]) * p[0], p[1], g}; }
    return m;
  }
  private static double lunga(List<double[]> p) { double l = 0; for (int i = 1; i < p.size(); i++) l += Geo.dist(p.get(i - 1)[0], p.get(i - 1)[1], p.get(i)[0], p.get(i)[1]); return l; }
  /** Punto dopo tanti metri di una linea, con la direzione. */
  private static double[] lungo(List<double[]> p, double m) {
    for (int i = 1; i < p.size(); i++) { double[] a = p.get(i - 1), b = p.get(i); double l = Geo.dist(a[0], a[1], b[0], b[1]); if (l >= m || i == p.size() - 1) { double k = l <= 0 ? 0 : Math.min(1, m / l); return new double[]{a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, Geo.bearing(a[0], a[1], b[0], b[1])}; } m -= l; }
    return new double[]{p.get(0)[0], p.get(0)[1], 0};
  }
}
