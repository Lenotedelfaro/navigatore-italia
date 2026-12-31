package it.navigatore.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Percorsi online dal server pubblico Valhalla di FOSSGIS (OpenStreetMap). */
public final class ValhallaRouter {
  private ValhallaRouter() {}
  public static String server = "https://valhalla1.openstreetmap.de";
  private static final Pattern REF = Pattern.compile("(A|SS|SP|SR|RA|SC|E|T|NSA|SGC|D)\\s?\\d+.*");

  public static boolean isRef(String s) { return REF.matcher(s).matches() && s.length() <= 12; }

  public static List<Route> route(RouteRequest q) throws IOException {
    return parse(Http.post(server + "/route", request(q), Math.min(20000, q.attesa + 5000)), q.mode);
  }

  /** Per ogni posto {lat, lon}: secondi per arrivarci e quanto si allunga il viaggio passando di lì, null se non ci si arriva. */
  public static double[][] tempi(RouteRequest q, List<double[]> l, int attesa) throws IOException {
    Map<String, Object> f = new LinkedHashMap<>(); f.put("max_road_class", "primary"); f.put("exclude_ramp", true); List<Object> posti = new ArrayList<>(), a = new ArrayList<>(), da = new ArrayList<>(); // un bar accanto all'autostrada non si raggiunge dall'autostrada: vale la via da cui si entra
    for (double[] p : l) { Map<String, Object> m = punto(p[0], p[1]); m.put("search_filter", f); posti.add(m); } a.add(punto(q.toLat, q.toLon)); Map<String, Object> qui = punto(q.fromLat, q.fromLon); if (q.heading >= 0 && q.mode != RouteRequest.Mode.PIEDI) { qui.put("heading", Math.round(q.heading) % 360); qui.put("heading_tolerance", 60); } da.add(qui);
    List<Object> mete = new ArrayList<>(posti); mete.addAll(a); Map<String, Object> scelta = Json.obj(Json.parse(request(q))); List<Object> va = Json.arr(matrice(scelta, da, mete, attesa).get(0)), poi = matrice(scelta, posti, a, attesa); double dritto = tempo(va.get(l.size())); double[][] o = new double[l.size()][];
    for (int i = 0; i < l.size(); i++) { double x = tempo(va.get(i)), y = tempo(Json.arr(poi.get(i)).get(0)); if (x > 0 && y >= 0) o[i] = new double[]{x, dritto > 0 ? Math.max(0, x + y - dritto) : 0}; } return o;
  }
  private static Map<String, Object> punto(double la, double lo) { Map<String, Object> m = new LinkedHashMap<>(); m.put("lat", la); m.put("lon", lo); return m; }
  private static double tempo(Object x) { return Json.num(Json.obj(x).get("time"), -1); }
  private static List<Object> matrice(Map<String, Object> scelta, List<Object> da, List<Object> a, int attesa) throws IOException {
    Map<String, Object> m = new LinkedHashMap<>(); m.put("sources", da); m.put("targets", a); m.put("costing", scelta.get("costing")); m.put("costing_options", scelta.get("costing_options")); return Json.arr(Json.obj(Json.parse(Http.post(server + "/sources_to_targets", Json.write(m), attesa))).get("sources_to_targets"));
  }

  static String request(RouteRequest q) {
    Map<String, Object> r = new LinkedHashMap<>();
    List<Object> loc = new ArrayList<>();
    Map<String, Object> a = point(q.fromLat, q.fromLon, "break");
    if (q.heading >= 0 && q.mode != RouteRequest.Mode.PIEDI) { a.put("heading", Math.round(q.heading) % 360); a.put("heading_tolerance", 60); }
    loc.add(a);
    for (double[] v : q.via) loc.add(point(v[0], v[1], "through"));
    loc.add(point(q.toLat, q.toLon, "break"));
    r.put("locations", loc);
    String c = q.mode == RouteRequest.Mode.PIEDI ? "pedestrian" : q.mode == RouteRequest.Mode.MOTO ? "motorcycle" : "auto";
    r.put("costing", c);
    Map<String, Object> o = new LinkedHashMap<>();
    if (q.mode == RouteRequest.Mode.PIEDI) {
      o.put("use_tracks", q.unpaved == 0 ? 0.1 : q.unpaved == 1 ? 0.5 : 1);
      o.put("max_hiking_difficulty", q.unpaved == 2 ? 3 : 1);
      o.put("use_ferry", q.avoidFerries ? 0 : 0.5);
    } else {
      o.put("use_tolls", q.avoidTolls ? 0 : 0.6);
      if (q.avoidTolls) o.put("toll_booth_penalty", 3600);
      o.put("use_highways", q.avoidMotorways ? 0 : q.scenic ? 0.1 : 1);
      o.put("use_ferry", q.avoidFerries ? 0 : 0.5);
      o.put("use_tracks", q.unpaved == 2 ? 1 : q.unpaved == 1 ? 0.3 : 0);
      if (q.unpaved == 0) o.put("exclude_unpaved", true);
      if (q.mode == RouteRequest.Mode.MOTO) o.put("use_trails", q.unpaved == 2 ? 0.8 : 0);
    }
    Map<String, Object> co = new LinkedHashMap<>(); co.put(c, o);
    r.put("costing_options", co);
    r.put("language", "it-IT");
    r.put("units", "kilometers");
    if (q.alternatives > 0 && q.via.isEmpty()) r.put("alternates", q.alternatives);
    if (!q.exclude.isEmpty()) {
      List<Object> polys = new ArrayList<>();
      for (double[] p : q.exclude) {
        boolean punto = false; for (double[] x : q.punti) if (Geo.inside(x[0], x[1], p)) punto = true;
        if (punto) continue;
        List<Object> ring = new ArrayList<>();
        for (int i = 0; i < p.length; i += 2) ring.add(Arrays.asList(p[i], p[i + 1]));
        polys.add(ring);
      }
      if (!polys.isEmpty()) r.put("exclude_polygons", polys);
    }
    if (!q.punti.isEmpty()) {
      List<Object> l = new ArrayList<>();
      for (double[] x : q.punti) if (l.size() < 50) { Map<String, Object> m = new LinkedHashMap<>(); m.put("lat", x[0]); m.put("lon", x[1]); l.add(m); }
      r.put("exclude_locations", l);
    }
    return Json.write(r);
  }

  private static Map<String, Object> point(double lat, double lon, String type) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("lat", lat); m.put("lon", lon); m.put("type", type);
    return m;
  }

  public static List<Route> parse(String json, RouteRequest.Mode mode) {
    Map<String, Object> o = Json.obj(Json.parse(json));
    List<Route> out = new ArrayList<>();
    if (o.containsKey("trip")) out.add(trip(Json.obj(o.get("trip")), mode));
    for (Object a : Json.arr(o.get("alternates"))) out.add(trip(Json.obj(Json.obj(a).get("trip")), mode));
    return out;
  }

  private static Route trip(Map<String, Object> t, RouteRequest.Mode mode) {
    List<double[]> pts = new ArrayList<>();
    List<Maneuver> ms = new ArrayList<>();
    Map<String, String> alias = new java.util.HashMap<>(); // la A1 a tratti è indicata solo come E 35
    List<double[]> times = new ArrayList<>();
    double total = 0;
    List<Object> legs = Json.arr(t.get("legs"));
    boolean toll = false, ferry = false;
    List<int[]> tollSpans = new ArrayList<>(), hwSpans = new ArrayList<>(), ferrySpans = new ArrayList<>();
    for (int l = 0; l < legs.size(); l++) {
      Map<String, Object> leg = Json.obj(legs.get(l));
      int base = Math.max(0, pts.size() - 1);
      List<double[]> g = Geo.decode(Json.str(leg.get("shape"), ""), 1e6);
      if (!pts.isEmpty() && !g.isEmpty()) g.remove(0);
      pts.addAll(g);
      for (Object x : Json.arr(leg.get("maneuvers"))) {
        Map<String, Object> m = Json.obj(x);
        int a = base + (int) Json.num(m.get("begin_shape_index"), 0), b = base + (int) Json.num(m.get("end_shape_index"), 0);
        int ty = (int) Json.num(m.get("type"), 8);
        double sec = Json.num(m.get("time"), 0);
        times.add(new double[]{a, b, total, total + sec});
        total += sec;
        if (Json.bool(m.get("toll"))) tollSpans.add(new int[]{a, b});
        if (Json.bool(m.get("highway"))) hwSpans.add(new int[]{a, b});
        if (ty == 28 || Json.bool(m.get("ferry"))) { ferrySpans.add(new int[]{a, b}); ferry = true; }
        Maneuver.Type mt = type(ty);
        if (mt == null || (mt == Maneuver.Type.ARRIVO && l < legs.size() - 1) || (mt == Maneuver.Type.PARTI && l > 0)) {
          // uscita dalla rotatoria: il nome passa alla manovra di ingresso
          if (ty == 27 && !ms.isEmpty() && ms.get(ms.size() - 1).type == Maneuver.Type.ROTATORIA) names(ms.get(ms.size() - 1), m, alias);
          continue;
        }
        Maneuver mv = new Maneuver(mt, a);
        mv.exit = (int) Json.num(m.get("roundabout_exit_count"), 0);
        names(mv, m, alias);
        if (mt == Maneuver.Type.ROTATORIA) { mv.street = ""; mv.ref = ""; }
        ms.add(mv);
      }
    }
    Route r = new Route(pts);
    Map<String, Object> sum = Json.obj(t.get("summary"));
    r.seconds = Json.num(sum.get("time"), total);
    for (double[] s : times) {
      int a = (int) s[0], b = Math.min((int) s[1], r.size() - 1);
      double len = r.cum[b] - r.cum[a];
      for (int i = a; i <= b; i++) r.time[i] = s[2] + (len <= 0 ? 0 : (s[3] - s[2]) * (r.cum[i] - r.cum[a]) / len);
    }
    span(r, tollSpans, Route.PEDAGGIO); span(r, hwSpans, Route.AUTOSTRADA); span(r, ferrySpans, Route.TRAGHETTO);
    for (Maneuver m : ms) m.ref = alias.getOrDefault(m.ref, m.ref);
    r.maneuvers = ms;
    r.toll = toll || Json.bool(sum.get("has_toll"));
    r.motorway = Json.bool(sum.get("has_highway"));
    r.ferry = ferry || Json.bool(sum.get("has_ferry"));
    r.finish();
    return r;
  }

  private static void span(Route r, List<int[]> spans, int flag) {
    for (int[] s : spans) for (int i = s[0] + 1; i <= s[1] && i < r.size(); i++) r.flags[i] |= flag;
  }

  private static void names(Maneuver mv, Map<String, Object> m, Map<String, String> alias) {
    String name = "", ref = "";
    for (Object n : Json.arr(m.get("street_names"))) {
      String s = Json.str(n, "").trim();
      if (isRef(s)) { if (ref.isEmpty() || (ref.startsWith("E") && !s.startsWith("E"))) ref = s; } else if (name.isEmpty()) name = s;
    }
    if (!ref.isEmpty() && !ref.startsWith("E")) for (Object n : Json.arr(m.get("street_names"))) {
      String s = Json.str(n, "").trim();
      if (isRef(s) && s.startsWith("E")) alias.putIfAbsent(s, ref);
    }
    Map<String, Object> sign = Json.obj(m.get("sign"));
    if (name.isEmpty() && ref.isEmpty()) for (String k : new String[]{"exit_branch_elements", "exit_toward_elements", "exit_name_elements"}) {
      List<Object> e = Json.arr(sign.get(k));
      if (!e.isEmpty()) { name = Json.str(Json.obj(e.get(0)).get("text"), ""); break; }
    }
    mv.street = name; mv.ref = ref;
  }

  private static Maneuver.Type type(int t) {
    switch (t) {
      case 1: case 2: case 3: return Maneuver.Type.PARTI;
      case 4: case 5: case 6: return Maneuver.Type.ARRIVO;
      case 7: case 27: return null;
      case 9: return Maneuver.Type.LEGG_DX;
      case 10: return Maneuver.Type.DX;
      case 11: return Maneuver.Type.STR_DX;
      case 12: case 13: return Maneuver.Type.INVERSIONE;
      case 14: return Maneuver.Type.STR_SX;
      case 15: return Maneuver.Type.SX;
      case 16: return Maneuver.Type.LEGG_SX;
      case 18: case 20: return Maneuver.Type.USCITA_DX;
      case 19: case 21: return Maneuver.Type.USCITA_SX;
      case 23: return Maneuver.Type.TIENI_DX;
      case 24: return Maneuver.Type.TIENI_SX;
      case 25: case 37: case 38: return Maneuver.Type.IMMISSIONE;
      case 26: return Maneuver.Type.ROTATORIA;
      case 28: return Maneuver.Type.TRAGHETTO;
      default: return Maneuver.Type.DRITTO;
    }
  }

  /** Aggiunge limiti di velocità e fondo stradale. Se il server non risponde il percorso resta valido. */
  public static void enrich(Route r, RouteRequest.Mode mode) {
    if (r.meters > 180000 || r.size() > 15000) return;
    try {
      List<Object> shape = new ArrayList<>();
      for (int i = 0; i < r.size(); i++) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("lat", r.lat[i]); p.put("lon", r.lon[i]); shape.add(p);
      }
      Map<String, Object> q = new LinkedHashMap<>();
      q.put("shape", shape);
      q.put("costing", mode == RouteRequest.Mode.PIEDI ? "pedestrian" : mode == RouteRequest.Mode.MOTO ? "motorcycle" : "auto");
      q.put("shape_match", "walk_or_snap");
      Map<String, Object> f = new LinkedHashMap<>();
      f.put("action", "include");
      f.put("attributes", Arrays.asList("edge.speed_limit", "edge.unpaved", "edge.toll", "edge.begin_shape_index", "edge.end_shape_index", "shape"));
      q.put("filters", f);
      applyEdges(r, Http.post(server + "/trace_attributes", Json.write(q), 20000));
    } catch (Exception ignored) { /* informazioni facoltative */ }
  }

  public static void applyEdges(Route r, String json) {
    Map<String, Object> o = Json.obj(Json.parse(json));
    List<double[]> sh = Geo.decode(Json.str(o.get("shape"), ""), 1e6);
    if (sh.isEmpty()) return;
    int cur = 1;
    double[] c = new double[sh.size()];
    for (int i = 1; i < c.length; i++) c[i] = c[i - 1] + Geo.dist(sh.get(i - 1)[0], sh.get(i - 1)[1], sh.get(i)[0], sh.get(i)[1]);
    double k = c[c.length - 1] <= 0 ? 1 : r.meters / c[c.length - 1];
    if (k < 0.9 || k > 1.1) return;
    for (Object x : Json.arr(o.get("edges"))) {
      Map<String, Object> e = Json.obj(x);
      double end = c[Math.min(c.length - 1, (int) Json.num(e.get("end_shape_index"), 0))] * k;
      int lim = (int) Json.num(e.get("speed_limit"), 0);
      while (cur < r.size() && r.cum[cur] <= end + 1) {
        if (lim > 0 && lim <= 130) r.limit[cur] = (short) lim;
        if (Json.bool(e.get("unpaved"))) r.flags[cur] |= Route.STERRATO;
        if (Json.bool(e.get("toll"))) r.flags[cur] |= Route.PEDAGGIO;
        cur++;
      }
    }
    r.finish();
  }
}
