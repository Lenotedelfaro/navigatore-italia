package it.navigatore.core;

/** Segue la posizione lungo il percorso e decide che cosa dire e quando. */
public final class NavEngine {
  public static final class State {
    public double lat, lon, bearing, along, off;
    public double remainingMeters, remainingSeconds;
    public Maneuver next, after;
    public double toNext;
    public int limit;
    public boolean unpaved, motorway, arrived, offRoute;
    /** La posizione è agganciata al percorso. */
    public boolean su;
    /** Da pronunciare adesso, null se niente. */
    public String say;
  }

  public final Route route;
  private final RouteRequest.Mode mode;
  private int seg = 1, offCount = 0, spoken = -1, stage = 0;
  private double along = 0;
  private boolean started = false;

  public NavEngine(Route route, RouteRequest.Mode mode) { this.route = route; this.mode = mode; }
  /** Percorso rifatto mentre si guida: niente "Parti da", solo le svolte e, se serve, l'invito a girarsi. */
  public NavEngine ripresa() { ripresa = true; return this; }
  private boolean ripresa;
  /** Il percorso finisce a una sosta: non si dice “a destinazione”. */
  public boolean tappa;
  private String allaSosta(String t) { return !tappa || t == null ? t : t.replace("arriverai a destinazione", "arriverai alla sosta").replaceFirst("ei arrivato( a destinazione)?", "ei arrivato alla sosta"); }
  /** La direzione viene anche dal giroscopio: una svolta sbagliata si riconosce prima. */
  public boolean preciso;

  public State update(double lat, double lon, double heading, double speed, double accuracy) {
    Route r = route;
    double best = Double.MAX_VALUE; int bi = seg; double bt = 0;
    int a = Math.max(1, seg - 3), b = r.size() - 1;
    for (int pass = 0; pass < 2; pass++) {
      for (int i = a; i <= b; i++) {
        if (pass == 0 && r.cum[i - 1] > along + 600 + speed * 10) break;
        double[] p = Geo.project(lat, lon, r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]);
        double cost = p[1];
        if (speed > 2.5 && heading >= 0) {
          double d = Math.abs(Geo.angle(heading, Geo.bearing(r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i])));
          if (d > 60) cost += (d - 60) / 2;
        }
        if (cost < best - 0.01) { best = cost; bi = i; bt = p[0]; }
      }
      if (best < 60) break;
      a = 1; // forse abbiamo saltato un tratto: cerca su tutto il percorso
    }
    State s = new State();
    double[] pr = Geo.project(lat, lon, r.lat[bi - 1], r.lon[bi - 1], r.lat[bi], r.lon[bi]);
    double giro = heading < 0 ? 0 : Math.abs(Geo.angle(heading, Geo.bearing(r.lat[bi - 1], r.lon[bi - 1], r.lat[bi], r.lon[bi])));
    double tol = (mode == RouteRequest.Mode.PIEDI ? 25 : 28) + Math.min(accuracy, 35);
    s.off = pr[1];
    boolean wrongWay = speed > 4 && heading >= 0 && best - pr[1] > 35;
    // ha girato in un'altra via: la direzione lo dice prima della distanza
    boolean devia = speed > 3 && giro > 45 && pr[1] > 14 + Math.min(accuracy, 30) * 0.6;
    boolean gira = preciso && speed > 3 && giro > 50 && pr[1] > 9 + Math.min(accuracy, 30) * 0.35;
    // con un segnale pessimo non si può dire che ha sbagliato strada: si aspetta quello dopo
    if (accuracy <= 50) { if (pr[1] > tol || wrongWay || devia || gira) offCount += devia && accuracy < 16 ? 2 : 1; else offCount = 0; } else if (pr[1] <= tol) offCount = 0;
    s.offRoute = offCount >= 3;
    if (offCount == 0) { seg = bi; along = r.cum[bi - 1] + (r.cum[bi] - r.cum[bi - 1]) * bt; }
    s.along = along; s.su = offCount == 0;
    s.lat = offCount > 0 ? lat : r.lat[bi - 1] + (r.lat[bi] - r.lat[bi - 1]) * bt;
    s.lon = offCount > 0 ? lon : r.lon[bi - 1] + (r.lon[bi] - r.lon[bi - 1]) * bt;
    s.bearing = offCount > 0 && heading >= 0 ? heading : Geo.bearing(r.lat[bi - 1], r.lon[bi - 1], r.lat[bi], r.lon[bi]);
    s.limit = r.limit[seg];
    s.unpaved = (r.flags[seg] & Route.STERRATO) != 0;
    s.motorway = (r.flags[seg] & Route.AUTOSTRADA) != 0;
    s.remainingMeters = Math.max(0, r.meters - along);
    double segLen = r.cum[seg] - r.cum[seg - 1];
    double t = r.time[seg - 1] + (segLen <= 0 ? 0 : (r.time[seg] - r.time[seg - 1]) * (along - r.cum[seg - 1]) / segLen);
    s.remainingSeconds = Math.max(0, r.seconds - t);
    int k = nextIndex(along);
    if (k >= 0) {
      s.next = r.maneuvers.get(k);
      s.toNext = Math.max(0, s.next.at - along);
      if (k + 1 < r.maneuvers.size()) s.after = r.maneuvers.get(k + 1);
      if (!s.offRoute && offCount == 0) s.say = allaSosta(speech(k, s, speed));
    }
    s.arrived = s.remainingMeters < (mode == RouteRequest.Mode.PIEDI ? 12 : 25);
    return s;
  }

  private int nextIndex(double at) {
    for (int i = 0; i < route.maneuvers.size(); i++) {
      Maneuver m = route.maneuvers.get(i);
      if (m.type == Maneuver.Type.PARTI || i == 0 && m.type == Maneuver.Type.INVERSIONE) continue;
      if (m.at > at + 1 || i == route.maneuvers.size() - 1) return i;
    }
    return -1;
  }

  private String speech(int k, State s, double speed) {
    if (!started) {
      started = true;
      if (ripresa) { if (route.maneuvers.get(0).type == Maneuver.Type.INVERSIONE) { spoken = k; stage = s.toNext > far(speed) ? 1 : 2; return "Appena puoi fai inversione."; } } else
      if (s.toNext > 400) { spoken = k; stage = s.toNext > far(speed) ? 1 : 2; return route.maneuvers.get(0).phrase() + ". Prosegui per " + distance(s.toNext) + "."; }
    }
    if (k != spoken) { spoken = k; stage = 0; }
    double now = mode == RouteRequest.Mode.PIEDI ? 18 : Math.max(35, speed * 4.5), far = far(speed);
    Maneuver m = s.next;
    if (stage < 3 && s.toNext <= now) {
      stage = 3;
      String t = m.phrase();
      if (s.after != null && m.type != Maneuver.Type.ARRIVO && s.after.at - m.at < Math.max(60, speed * 6)) t += ", poi " + lower(s.after.type == Maneuver.Type.ARRIVO ? "sei arrivato" : s.after.phrase());
      return t + ".";
    }
    if (stage < 2 && s.toNext <= far) { stage = 2; if (m.type == Maneuver.Type.ARRIVO) return "Tra " + distance(s.toNext) + " arriverai a destinazione."; return "Tra " + distance(s.toNext) + ", " + lower(m.phrase()) + "."; }
    if (stage < 1) {
      stage = 1;
      if (s.toNext > far * 2.5) return "Prosegui per " + distance(s.toNext) + ".";
    }
    return null;
  }

  private double far(double speed) { return mode == RouteRequest.Mode.PIEDI ? 60 : speed > 25 ? 1500 : speed > 15 ? 600 : 250; }

  private static String lower(String s) { return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1); }

  /** Distanza da pronunciare. */
  public static String distance(double m) {
    if (m >= 950) {
      double k = Math.round(m / 100) / 10.0;
      if (k >= 10 || k == Math.rint(k)) { long v = Math.round(m / 1000); return v == 1 ? "un chilometro" : v + " chilometri"; }
      return String.valueOf(k).replace('.', ',') + " chilometri";
    }
    long v = m > 300 ? Math.round(m / 100) * 100 : m > 50 ? Math.round(m / 50) * 50 : Math.round(m / 10) * 10;
    return Math.max(10, v) + " metri";
  }

  /** Distanza da mostrare. */
  public static String shortDistance(double m) {
    if (m >= 10000) return Math.round(m / 1000) + " km";
    if (m >= 950) return String.valueOf(Math.round(m / 100) / 10.0).replace('.', ',') + " km";
    long v = m > 250 ? Math.round(m / 50) * 50 : Math.round(m / 10) * 10;
    return v + " m";
  }

  public static String shortTime(double sec) {
    long min = Math.max(1, Math.round(sec / 60));
    if (min < 60) return min + " min";
    if (min < 60 * 24) return min / 60 + " h" + (min % 60 > 0 ? " " + String.format("%02d", min % 60) : "");
    return Math.round(min / 1440.0 * 10) / 10.0 + " giorni";
  }
}
