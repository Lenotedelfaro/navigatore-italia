package it.navigatore.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Il percorso nuovo a viaggio iniziato: si va avanti finché costa poco più che girarsi. Stesse regole della pagina (nucleo.js). */
public final class Avanti {
  private Avanti() {}
  /** Gli ultimi punti toccati, dal più vecchio: serve a non proporre di rifare la stessa strada all'indietro. */
  public static final class Scia {
    private final ArrayList<double[]> p = new ArrayList<>();
    public synchronized void lascia(double la, double lo) { double[] u = p.isEmpty() ? null : p.get(p.size() - 1); double d = u == null ? 1e9 : Geo.dist(u[0], u[1], la, lo); if (u != null && d > 400) p.clear(); if (d > 12) { p.add(new double[]{la, lo}); if (p.size() > 180) p.remove(0); } }
    public synchronized List<double[]> punti() { return new ArrayList<>(p); }
    public synchronized void svuota() { p.clear(); }
  }
  /** Quanti metri del nuovo percorso ripassano, in senso opposto, sulla strada appena fatta. */
  public static double ripassa(Route r, List<double[]> scia) {
    double m = 0; if (scia.size() < 2) return 0;
    for (double at = 15; at < Math.min(r.meters, 3000); at += 15) { double[] q = StreetNames.pointAt(r, at); double d = 1e9, g = 0; for (int i = 1; i < scia.size(); i++) { double[] a = scia.get(i - 1), b = scia.get(i); double x = Geo.project(q[0], q[1], a[0], a[1], b[0], b[1])[1]; if (x < d) { d = x; g = Geo.bearing(a[0], a[1], b[0], b[1]); } } if (d < 16 && Math.abs(Geo.angle(g, q[2])) > 125) m += 15; }
    return m;
  }
  /** Vero se il percorso comincia girandosi, oppure se dopo poco fa rifare all'indietro la strada appena fatta. */
  public static boolean gira(Route r, double rotta, List<double[]> scia) {
    if (!(rotta >= 0) || r.meters < 60) return false; double[] q = StreetNames.pointAt(r, Math.min(30, r.meters / 2)); if (Geo.dist(r.lat[0], r.lon[0], q[0], q[1]) > 8 && Math.abs(Geo.angle(rotta, Geo.bearing(r.lat[0], r.lon[0], q[0], q[1]))) > 125) return true;
    for (Maneuver m : r.maneuvers) if (m.type == Maneuver.Type.INVERSIONE && m.at < 60) return true; return ripassa(r, scia) >= 90;
  }
  private static double vale(Route r) { return r.peso >= 0 ? r.peso : r.seconds; }
  private static Route meglio(List<Route> l) { Route m = l.get(0); for (Route r : l) if (vale(r) < vale(m)) m = r; return m; }
  /** Fra più percorsi quello più veloce che va avanti, se non fa perdere più di [concessi] secondi rispetto a girarsi. */
  public static Route scegli(List<Route> rs, double rotta, List<double[]> scia, double concessi) {
    Route v = meglio(rs); if (!gira(v, rotta, scia)) return v; List<Route> l = new ArrayList<>(); for (Route r : rs) if (!gira(r, rotta, scia)) l.add(r); if (l.isEmpty()) return v; Route a = meglio(l); return vale(a) <= vale(v) + concessi ? a : v;
  }
  /**
   * Percorso nuovo da dove si è, il primo dell'elenco. Se le proposte tornano tutte indietro si chiede di nuovo chiudendo la strada alle spalle; se non c'è altro, ci si gira.
   * @param pesa quanto vale una strada per chi guida, null se conta solo il tempo
   */
  public static Planner.Result daQui(Planner piano, RouteRequest q, boolean online, List<double[]> scia, double concessi, ToDoubleFunction<Route> pesa) throws Exception {
    Planner.Result x = pesati(piano.plan(q, online), pesa); if (q.heading < 0 || q.mode == RouteRequest.Mode.PIEDI) return primo(x, meglio(x.routes));
    Route r = scegli(x.routes, q.heading, scia, concessi); if (!gira(r, q.heading, scia) || x.warning.contains("Torna indietro")) return primo(x, r);
    double g = Math.toRadians(q.heading), c = Math.cos(Math.toRadians(q.fromLat)); RouteRequest n = q.copy(); n.attesa = Math.min(q.attesa, 5000);
    for (double m : new double[]{18, 45}) { double lo = q.fromLon - m * Math.sin(g) / (111320 * c), la = q.fromLat - m * Math.cos(g) / 111320, h = 9 / 111320.0; n.dietro.add(new double[]{la - h, lo - h / c, la + h, lo + h / c}); }
    try { Planner.Result y = pesati(piano.plan(n, online), pesa); Route a = scegli(y.routes, q.heading, scia, 0); if (!gira(a, q.heading, scia) && vale(a) <= vale(r) + concessi) return primo(y, a); } catch (Exception e) { if (String.valueOf(e.getMessage()).contains("annullato")) throw e; }
    return primo(x, r);
  }
  private static Planner.Result pesati(Planner.Result x, ToDoubleFunction<Route> pesa) { if (pesa != null) for (Route r : x.routes) r.peso = pesa.applyAsDouble(r); return x; }
  private static Planner.Result primo(Planner.Result x, Route r) { List<Route> l = new ArrayList<>(x.routes); l.remove(r); l.add(0, r); x.routes = l; return x; }
}
