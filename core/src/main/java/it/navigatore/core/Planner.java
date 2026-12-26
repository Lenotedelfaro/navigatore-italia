package it.navigatore.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Sceglie il motore giusto: traffico, online oppure calcolo sul telefono. */
public final class Planner {
  public interface Ztl { List<double[]> near(double south, double west, double north, double east); }

  public OfflineRouter offline;
  public StreetNames names;
  public Ztl ztl;
  public Strade strade;
  public String tomtomKey = "";
  /** true per non usare mai la rete. */
  public boolean onlyOffline;

  public static final class Result {
    public List<Route> routes = new ArrayList<>();
    /** TRAFFICO, ONLINE oppure OFFLINE. */
    public String source = "";
    public String warning = "";
  }

  public Result plan(RouteRequest q, boolean online) throws Exception {
    Result r = once(q, online);
    if (q.avoidZtl && q.mode != RouteRequest.Mode.PIEDI && ztl != null && !r.routes.isEmpty()) {
      // la ZTL della partenza o dell'arrivo non si può evitare: si avvisa soltanto
      Set<double[]> hit = new HashSet<>(); boolean end = false;
      for (Route x : r.routes) for (double[] p : ztl.near(min(x.lat), min(x.lon), max(x.lat), max(x.lon))) if (crosses(x, p)) {
        if (Geo.inside(q.toLat, q.toLon, p) || Geo.inside(q.fromLat, q.fromLon, p)) end = true; else hit.add(p);
      }
      if (!hit.isEmpty()) {
        RouteRequest c = q.copy(); c.exclude.addAll(hit);
        Planner sub = new Planner(); sub.offline = offline; sub.names = names; sub.onlyOffline = onlyOffline; // TomTom non accetta aree libere
        try { Result s = sub.once(c, online); s.warning = r.warning; r = s; }
        catch (Exception e) { r.warning = "Attenzione: il percorso attraversa una ZTL."; }
      }
      if (end) r.warning = "Partenza o arrivo sono in una ZTL: controlla gli orari.";
    }
    if (q.mode != RouteRequest.Mode.PIEDI && !r.routes.isEmpty()) {
      Route x = r.routes.get(0); int e = x.size() - 1;
      double gap = Geo.dist(x.lat[e], x.lon[e], q.toLat, q.toLon);
      if (gap > 200) r.warning = (r.warning.isEmpty() ? "" : r.warning + " ") + "Con questo mezzo si arriva a " + NavEngine.shortDistance(gap) + " dalla destinazione: il resto è a piedi.";
    }
    if (!r.source.equals("TRAFFICO")) {
      java.util.Calendar ora = java.util.Calendar.getInstance();
      for (Route x : r.routes) { Orario.adatta(x, q.mode, ora); if (strade != null && q.mode == RouteRequest.Mode.AUTO) strade.applica(x, ora); }
    }
    label(r.routes);
    if (strade != null && q.mode == RouteRequest.Mode.AUTO && r.routes.size() > 1) { // la strada che si fa sempre si riconosce, se non fa perdere troppo tempo
      Route solita = null; double m = 0.6, min = Double.MAX_VALUE; for (Route x : r.routes) min = Math.min(min, x.seconds);
      for (Route x : r.routes) { double a = strade.abituale(x); if (a > m && x.seconds < min * 1.12 + 60) { m = a; solita = x; } }
      if (solita != null && solita.label.equals("Alternativa")) solita.label = "Strada abituale";
    }
    return r;
  }

  private Result once(RouteRequest q, boolean online) throws Exception {
    Result r = new Result();
    Exception err = null;
    boolean net = online && !onlyOffline;
    if (net && !tomtomKey.isEmpty() && q.exclude.isEmpty()) try {
      r.routes = TomTomRouter.route(q, tomtomKey);
      if (!r.routes.isEmpty()) { r.source = "TRAFFICO"; return r; }
    } catch (Exception e) {
      err = e;
      if (String.valueOf(e.getMessage()).contains("HTTP 403")) r.warning = "La chiave del traffico non è valida: controllala nelle impostazioni.";
    }
    // senza traffico il motore del telefono sceglie meglio di quello in rete (verificato su 300 percorsi): si usa quando la zona è salvata
    boolean qui = offline != null && offline.covers(q.fromLat, q.fromLon) && offline.covers(q.toLat, q.toLon);
    if (net && qui && Geo.dist(q.fromLat, q.fromLon, q.toLat, q.toLon) < 250000) try { return locale(q, r); } catch (Exception e) { if (String.valueOf(e.getMessage()).contains("annullato")) throw e; err = e; }
    if (net) try {
      r.routes = ValhallaRouter.route(q);
      if (!r.routes.isEmpty()) {
        r.source = "ONLINE";
        for (Route x : r.routes) ValhallaRouter.enrich(x, q.mode);
        return r;
      }
    } catch (Exception e) { err = e; }
    if (qui) return locale(q, r);
    if (!online) throw new Exception("Sei senza internet e per questa zona mancano le strade offline: scaricale da Mappe offline.");
    throw new Exception("Nessun percorso trovato con queste opzioni.", err);
  }

  private Result locale(RouteRequest q, Result r) throws Exception {
    r.routes = offline.route(q);
    r.source = "OFFLINE";
    if (names != null) for (Route x : r.routes) names.apply(x);
    return r;
  }

  static boolean crosses(Route r, double[] poly) {
    double in = 0;
    for (int i = 1; i < r.size(); i++) {
      double la = (r.lat[i] + r.lat[i - 1]) / 2, lo = (r.lon[i] + r.lon[i - 1]) / 2;
      if (Geo.inside(la, lo, poly) && (in += r.cum[i] - r.cum[i - 1]) > 15) return true;
    }
    return false;
  }

  static void label(List<Route> rs) {
    if (rs.isEmpty()) return;
    Route fast = rs.get(0), shortest = rs.get(0);
    for (Route r : rs) { r.label = ""; if (r.seconds < fast.seconds) fast = r; if (r.meters < shortest.meters) shortest = r; }
    for (Route r : rs) if (!r.toll && fast.toll) r.label = "Senza pedaggio";
    if (shortest != fast && shortest.label.isEmpty() && shortest.meters < fast.meters * 0.95) shortest.label = "Più corto";
    fast.label = "Più veloce";
    for (Route r : rs) if (r.label.isEmpty()) r.label = "Alternativa";
  }

  private static double min(double[] a) { double m = a[0]; for (double v : a) m = Math.min(m, v); return m; }
  private static double max(double[] a) { double m = a[0]; for (double v : a) m = Math.max(m, v); return m; }
}
