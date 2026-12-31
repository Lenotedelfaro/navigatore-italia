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
  /** Scalinate e strade chiuse, null se non ancora scaricate. */
  public Vietate vietate;
  /** Tratti dove chi guida ha detto che non si passa, null se non ce ne sono. */
  public Vietate segnalate;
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
        Planner sub = new Planner(); sub.offline = offline; sub.names = names; sub.onlyOffline = onlyOffline; sub.vietate = vietate; sub.segnalate = segnalate; // TomTom non accetta aree libere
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
      for (Route x : r.routes) { if (!x.adattato) Orario.adatta(x, q.mode, ora); if (strade != null && q.mode == RouteRequest.Mode.AUTO) strade.applica(x, ora); }
    }
    label(r.routes);
    if (strade != null && q.mode == RouteRequest.Mode.AUTO && r.routes.size() > 1) { // la strada che si fa sempre si riconosce, se non fa perdere troppo tempo
      Route solita = null; double m = 0.6, min = Double.MAX_VALUE; for (Route x : r.routes) min = Math.min(min, x.seconds);
      for (Route x : r.routes) { double a = strade.abituale(x); if (a > m && x.seconds < min * 1.12 + 60) { m = a; solita = x; } }
      if (solita != null && solita.label.equals("Alternativa")) solita.label = "Strada abituale";
    }
    return r;
  }

  /** Solo il servizio con il traffico, e solo strade che si possono fare: errore se non risponde o se non ce ne sono. */
  public Result soloTraffico(RouteRequest q) throws Exception {
    Result r = new Result(); r.routes = TomTomRouter.route(conDietro(q), tomtomKey); r.source = "TRAFFICO"; if (r.routes.isEmpty() || q.mode != RouteRequest.Mode.PIEDI && (vietate != null || segnalate != null) && !percorribili(q, r)) throw new Exception("Nessuna strada aperta.");
    if (q.avoidZtl && q.mode != RouteRequest.Mode.PIEDI && ztl != null) { List<Route> l = new ArrayList<>(); for (Route x : r.routes) if (!inZtl(q, x)) l.add(x); r.routes = l; if (l.isEmpty()) throw new Exception("Passano tutte da una ZTL."); }
    label(r.routes); return r;
  }
  /** Attraversa una ZTL che non è quella della partenza o dell'arrivo. */
  private boolean inZtl(RouteRequest q, Route x) { for (double[] p : ztl.near(min(x.lat), min(x.lon), max(x.lat), max(x.lon))) if (!Geo.inside(q.toLat, q.toLon, p) && !Geo.inside(q.fromLat, q.fromLon, p) && crosses(x, p)) return true; return false; }
  private static RouteRequest conDietro(RouteRequest q) { if (q.dietro.isEmpty()) return q; RouteRequest c = q.copy(); c.riquadri = new ArrayList<>(q.dietro); c.riquadri.addAll(q.riquadri); return c; }
  private static RouteRequest conAree(RouteRequest q) { if (q.dietro.isEmpty()) return q; RouteRequest c = q.copy(); for (double[] d : q.dietro) c.exclude.add(new double[]{d[1], d[0], d[3], d[0], d[3], d[2], d[1], d[2], d[1], d[0]}); return c; }

  private Result once(RouteRequest q, boolean online) throws Exception {
    boolean net = online && !onlyOffline; String chiave = "";
    // a piedi il traffico non conta, contano sentieri, scale e passaggi: OpenStreetMap li conosce meglio
    if (!net || tomtomKey.isEmpty() || !q.exclude.isEmpty() || q.mode == RouteRequest.Mode.PIEDI) return senzaTraffico(q, online, chiave, null);
    Result r = new Result(); Exception err;
    try {
      r.routes = TomTomRouter.route(conDietro(q), tomtomKey); r.source = "TRAFFICO";
      if (!r.routes.isEmpty() && (vietate == null && segnalate == null || percorribili(q, r))) return r;
      err = null;
    } catch (Exception e) {
      err = e; r.routes = new ArrayList<>();
      if (String.valueOf(e.getMessage()).contains("HTTP 403")) chiave = "La chiave del traffico non è valida: controllala nelle impostazioni.";
    }
    if (r.routes.isEmpty()) return senzaTraffico(q, online, chiave, err);
    // si passa per forza da una strada chiusa: di solito partenza o arrivo sono dentro una zona dove le auto non entrano
    String cosa = r.warning; r.warning = "Attenzione: il percorso passa per " + cosa + ".";
    Result s; try { s = senzaTraffico(q, online, "", null); } catch (Exception e) { if (String.valueOf(e.getMessage()).contains("annullato")) throw e; return r; }
    Route x = s.routes.get(0);
    if (s.warning.contains("Torna indietro")) return s;
    int u = x.size() - 1; RouteRequest c = q.copy(); c.fromLat = x.lat[0]; c.fromLon = x.lon[0]; c.toLat = x.lat[u]; c.toLon = x.lon[u];
    double da = Geo.dist(c.fromLat, c.fromLon, q.fromLat, q.fromLon), a = Geo.dist(c.toLat, c.toLon, q.toLat, q.toLon);
    if (da > 12 || a > 12) try { // stesso viaggio dalla prima strada aperta, di nuovo con il traffico
      if (da > 60) c.heading = -1; Result v = new Result(); v.routes = TomTomRouter.route(conDietro(c), tomtomKey); v.source = "TRAFFICO";
      if (!v.routes.isEmpty() && percorribili(c, v)) { v.warning = "Ho cambiato strada: la più veloce passava per " + cosa + "."; return v; }
    } catch (Exception e) { /* resta il percorso senza traffico */ }
    // se nemmeno questo la evita, l'avviso di chi lo ha calcolato deve arrivare com'è
    if (passabile(x, q.mode)) s.warning = "Il percorso con il traffico passava per " + cosa + ": questo la evita, ma i tempi sono senza traffico."; return s;
  }

  /** Tratti chiusi lungo il percorso. Con soloNuovi si guardano quelli che OpenStreetMap non conosce: gli altri il motore li evita già. */
  private List<Vietate.Tratto> chiusi(Route x, RouteRequest.Mode modo, boolean soloNuovi) {
    List<Vietate.Tratto> l = new ArrayList<>();
    if (vietate != null) for (Vietate.Tratto t : vietate.lungo(x, modo)) if (!soloNuovi || t.nuova) l.add(t);
    if (segnalate != null) l.addAll(segnalate.lungo(x, modo));
    return l;
  }
  /** Vero se il percorso non passa per un tratto che la mappa crede aperto e invece non lo è. */
  public boolean passabile(Route x, RouteRequest.Mode modo) { return modo == RouteRequest.Mode.PIEDI || chiusi(x, modo, true).isEmpty(); }

  /** Senza traffico, togliendo i percorsi che finiscono su una scalinata o una strada chiusa sconosciuta alla mappa. */
  private Result senzaTraffico(RouteRequest q0, boolean online, String avviso, Exception err) throws Exception {
    RouteRequest q = conAree(q0); Result r = cerca(q, online, avviso, err); if (q.mode == RouteRequest.Mode.PIEDI) return r;
    RouteRequest c = q; String cosa = null;
    for (int giro = 0; ; giro++) {
      List<Route> buoni = new ArrayList<>(); List<Vietate.Tratto> nuovi = new ArrayList<>();
      for (Route x : r.routes) { List<Vietate.Tratto> t = chiusi(x, q.mode, true); if (t.isEmpty()) buoni.add(x); else nuovi.addAll(t); }
      if (cosa == null && !nuovi.isEmpty()) cosa = nuovi.get(0).nome();
      if (!buoni.isEmpty()) { r.routes = buoni; if (giro > 0) r.warning = (r.warning.isEmpty() ? "" : r.warning + " ") + "Ho cambiato strada: la più veloce passava per " + cosa + "."; return r; }
      Result s = null; boolean indietro = false, qui = true; for (Vietate.Tratto t : nuovi) if (Geo.dist(t.lat, t.lon, q.fromLat, q.fromLon) > 150) qui = false;
      if (giro < 4) { c = c.copy(); for (Vietate.Tratto t : nuovi) { c.exclude.add(t.poligono(giro)); if (giro < 2) c.punti.add(new double[]{t.lat, t.lon}); else c.punti.clear(); }
        // se andando avanti si finisce ancora lì, si prova a tornare indietro
        double avanti = partenza(r.routes.get(0)), dietro = (avanti + 180) % 360;
        for (double verso : q.heading >= 0 ? new double[]{q.heading, -1, dietro} : new double[]{-1, dietro}) try {
          c.heading = verso; Result t = cerca(c, online, avviso, err); if (t.routes.isEmpty()) continue;
          boolean libero = false; for (Route x : t.routes) if (chiusi(x, q.mode, true).isEmpty()) libero = true;
          if (libero || s == null) s = t; if (libero) { indietro = qui && Math.abs(Geo.angle(avanti, partenza(t.routes.get(0)))) > 120; break; }
        } catch (Exception e) { if (String.valueOf(e.getMessage()).contains("annullato")) throw e; } }
      // un senso unico chiuso subito davanti: allargare l'area da evitare non serve
      boolean fermo = s != null && qui && giro > 0; if (fermo) for (Route x : s.routes) if (chiusi(x, q.mode, true).isEmpty()) fermo = false;
      if (s == null || s.routes.isEmpty() || fermo) { r.warning = "Attenzione: il percorso passa per " + cosa + "." + (qui ? " Se puoi torna indietro: ricalcolo dal primo incrocio." : ""); return r; }
      if (indietro) { s.routes.removeIf(x -> !chiusi(x, q.mode, true).isEmpty()); s.warning = (s.warning.isEmpty() ? "" : s.warning + " ") + "Torna indietro: davanti la strada è chiusa."; return s; }
      r = s;
    }
  }

  /** La direzione in cui parte un percorso, guardando i primi metri. */
  private static double partenza(Route x) { int i = 1; while (i < x.size() - 1 && x.cum[i] < 12) i++; return Geo.bearing(x.lat[0], x.lon[0], x.lat[i], x.lon[i]); }

  /** Il telefono se la zona è salvata, altrimenti Valhalla. */
  private Result cerca(RouteRequest q, boolean online, String avviso, Exception err) throws Exception {
    Result r = new Result(); r.warning = avviso;
    boolean net = online && !onlyOffline, piedi = q.mode == RouteRequest.Mode.PIEDI;
    boolean qui = offline != null && offline.covers(q.fromLat, q.fromLon) && offline.covers(q.toLat, q.toLon);
    // senza traffico il motore del telefono sceglie meglio di quello in rete (verificato su 300 percorsi): si usa quando la zona è salvata
    if (net && qui && Geo.dist(q.fromLat, q.fromLon, q.toLat, q.toLon) < (piedi ? 60000 : 250000)) try { return locale(q, r); } catch (Exception e) { if (String.valueOf(e.getMessage()).contains("annullato")) throw e; err = e; }
    if (net) try {
      r.routes = ValhallaRouter.route(q);
      if (!r.routes.isEmpty()) {
        r.source = "ONLINE";
        for (Route x : r.routes) ValhallaRouter.enrich(x, q.mode);
        return r;
      }
    } catch (Exception e) { err = e; }
    if (net && piedi && !tomtomKey.isEmpty() && q.exclude.isEmpty()) try {
      r.routes = TomTomRouter.route(conDietro(q), tomtomKey);
      if (!r.routes.isEmpty()) { r.source = "ONLINE"; return r; }
    } catch (Exception e) { err = e; }
    if (qui) return locale(q, r);
    if (!online) throw new Exception("Sei senza internet e per questa zona mancano le strade offline: scaricale da Mappe offline.");
    throw new Exception("Nessun percorso trovato con queste opzioni.", err);
  }

  /**
   * Tiene solo i percorsi su strade che auto e moto possono fare davvero. Se non ce ne sono, li richiede evitando i tratti trovati.
   * Falso se non c'è riuscito: allora warning dice che cosa si attraversa.
   */
  private boolean percorribili(RouteRequest q, Result r) throws Exception {
    List<Vietate.Tratto> chiusi = new ArrayList<>(); List<Route> prima = r.routes;
    for (int giro = 0; ; giro++) {
      List<Route> buoni = new ArrayList<>(); List<Vietate.Tratto> nuovi = new ArrayList<>();
      for (Route x : r.routes) { List<Vietate.Tratto> t = chiusi(x, q.mode, false); if (t.isEmpty()) buoni.add(x); else nuovi.addAll(t); }
      if (!buoni.isEmpty()) { r.routes = buoni; if (giro > 0) r.warning = "Ho cambiato strada: la più veloce passava per " + chiusi.get(0).nome() + "."; return true; }
      for (Vietate.Tratto t : nuovi) { boolean c = false; for (Vietate.Tratto y : chiusi) if (y.lat == t.lat && y.lon == t.lon) c = true; if (!c) chiusi.add(t); }
      if (giro == 3 || chiusi.size() > 10) break;
      RouteRequest c = q.copy(); for (Vietate.Tratto t : chiusi) c.riquadri.add(t.riquadro(giro));
      try { r.routes = TomTomRouter.route(conDietro(c), tomtomKey); } catch (Exception e) { break; }
      if (r.routes.isEmpty()) break;
    }
    r.routes = prima; r.warning = chiusi.get(0).nome(); return false;
  }

  private Result locale(RouteRequest q, Result r) throws Exception {
    RouteRequest c = q.copy();
    if (q.prima != null) c.prima = x -> { if (!passabile(x, q.mode)) return; if (names != null) names.apply(x); Orario.adatta(x, q.mode, java.util.Calendar.getInstance()); x.label = "Più veloce"; q.prima.accept(x); };
    r.routes = offline.route(c);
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
