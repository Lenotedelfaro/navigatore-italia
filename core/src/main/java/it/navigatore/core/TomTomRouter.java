package it.navigatore.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Percorsi con traffico in tempo reale. Serve una chiave TomTom personale (gratuita). */
public final class TomTomRouter {
  private TomTomRouter() {}

  public static String url(RouteRequest q, String key) {
    StringBuilder b = new StringBuilder("https://api.tomtom.com/routing/1/calculateRoute/");
    b.append(pt(q.fromLat, q.fromLon));
    for (double[] v : q.via) b.append(':').append(pt(v[0], v[1]));
    b.append(':').append(pt(q.toLat, q.toLon)).append("/json?key=").append(key)
      .append("&traffic=true&instructionsType=text&language=it-IT&computeTravelTimeFor=all&routeRepresentation=polyline")
      .append("&sectionType=motorway&sectionType=tollRoad&sectionType=ferry&sectionType=speedLimit");
    b.append("&travelMode=").append(q.mode == RouteRequest.Mode.PIEDI ? "pedestrian" : q.mode == RouteRequest.Mode.MOTO ? "motorcycle" : "car");
    if (q.scenic && q.mode != RouteRequest.Mode.PIEDI) b.append("&routeType=thrilling&hilliness=normal&windingness=normal"); else b.append("&routeType=fastest");
    if (q.mode != RouteRequest.Mode.PIEDI) {
      if (q.avoidTolls) b.append("&avoid=tollRoads");
      if (q.avoidMotorways) b.append("&avoid=motorways");
      if (q.unpaved == 0) b.append("&avoid=unpavedRoads");
      if (q.heading >= 0) b.append("&vehicleHeading=").append(Math.round(q.heading) % 360);
    }
    if (q.avoidFerries) b.append("&avoid=ferries");
    if (q.alternatives > 0 && q.via.isEmpty() && !q.scenic) b.append("&maxAlternatives=").append(q.alternatives);
    return b.toString();
  }

  private static String pt(double la, double lo) { return String.format(Locale.US, "%.6f,%.6f", la, lo); }

  public static List<Route> route(RouteRequest q, String key) throws IOException {
    return parse(q.riquadri.isEmpty() ? Http.get(url(q, key), q.attesa) : Http.post(url(q, key), evita(q.riquadri), q.attesa));
  }

  /** Il corpo della richiesta con le aree da evitare. */
  static String evita(List<double[]> riquadri) {
    StringBuilder b = new StringBuilder("{\"avoidAreas\":{\"rectangles\":[");
    for (int i = 0; i < Math.min(10, riquadri.size()); i++) { double[] r = riquadri.get(i);
      b.append(i > 0 ? "," : "").append(String.format(Locale.US, "{\"southWestCorner\":{\"latitude\":%.6f,\"longitude\":%.6f},\"northEastCorner\":{\"latitude\":%.6f,\"longitude\":%.6f}}", r[0], r[1], r[2], r[3])); }
    return b.append("]}}").toString();
  }

  public static List<Route> parse(String json) {
    List<Route> out = new ArrayList<>();
    for (Object x : Json.arr(Json.obj(Json.parse(json)).get("routes"))) {
      Map<String, Object> o = Json.obj(x);
      List<double[]> pts = new ArrayList<>();
      for (Object l : Json.arr(o.get("legs"))) for (Object p : Json.arr(Json.obj(l).get("points"))) {
        double la = Json.num(Json.obj(p).get("latitude"), 0), lo = Json.num(Json.obj(p).get("longitude"), 0);
        if (!pts.isEmpty() && pts.get(pts.size() - 1)[0] == la && pts.get(pts.size() - 1)[1] == lo) { pts.add(new double[]{la, lo}); continue; }
        pts.add(new double[]{la, lo});
      }
      Route r = new Route(pts);
      Map<String, Object> s = Json.obj(o.get("summary"));
      r.seconds = Json.num(s.get("travelTimeInSeconds"), 0);
      r.delay = Json.num(s.get("trafficDelayInSeconds"), 0);
      int lastIdx = 0; double lastT = 0;
      for (Object y : Json.arr(Json.obj(o.get("guidance")).get("instructions"))) {
        Map<String, Object> i = Json.obj(y);
        int idx = Math.min(r.size() - 1, (int) Json.num(i.get("pointIndex"), 0));
        double t = Json.num(i.get("travelTimeInSeconds"), 0);
        fill(r, lastIdx, idx, lastT, t); lastIdx = idx; lastT = t;
        Maneuver m = new Maneuver(type(Json.str(i.get("maneuver"), "")), idx);
        m.street = Json.str(i.get("street"), "");
        List<Object> n = Json.arr(i.get("roadNumbers"));
        if (!n.isEmpty()) m.ref = Json.str(n.get(0), "");
        if (m.street.isEmpty() && m.ref.isEmpty()) m.street = Json.str(i.get("signpostText"), "");
        m.exit = (int) Json.num(i.get("roundaboutExitNumber"), 0);
        r.maneuvers.add(m);
      }
      fill(r, lastIdx, r.size() - 1, lastT, r.seconds);
      for (Object y : Json.arr(o.get("sections"))) {
        Map<String, Object> e = Json.obj(y);
        int a = (int) Json.num(e.get("startPointIndex"), 0), b = (int) Json.num(e.get("endPointIndex"), 0);
        String t = Json.str(e.get("sectionType"), "");
        for (int i = a + 1; i <= b && i < r.size(); i++) {
          if (t.equals("MOTORWAY")) r.flags[i] |= Route.AUTOSTRADA;
          else if (t.startsWith("TOLL")) r.flags[i] |= Route.PEDAGGIO;
          else if (t.equals("FERRY")) r.flags[i] |= Route.TRAGHETTO;
          else if (t.equals("SPEED_LIMIT")) r.limit[i] = (short) Json.num(e.get("maxSpeedLimitInKmh"), 0);
        }
      }
      r.finish();
      out.add(r);
    }
    return out;
  }

  private static void fill(Route r, int a, int b, double ta, double tb) {
    double l = r.cum[b] - r.cum[a];
    for (int i = a; i <= b; i++) r.time[i] = ta + (l <= 0 ? 0 : (tb - ta) * (r.cum[i] - r.cum[a]) / l);
  }

  private static Maneuver.Type type(String m) {
    switch (m) {
      case "DEPART": return Maneuver.Type.PARTI;
      case "ARRIVE": case "ARRIVE_LEFT": case "ARRIVE_RIGHT": return Maneuver.Type.ARRIVO;
      case "TURN_RIGHT": return Maneuver.Type.DX;
      case "TURN_LEFT": return Maneuver.Type.SX;
      case "BEAR_RIGHT": return Maneuver.Type.LEGG_DX;
      case "BEAR_LEFT": return Maneuver.Type.LEGG_SX;
      case "SHARP_RIGHT": return Maneuver.Type.STR_DX;
      case "SHARP_LEFT": return Maneuver.Type.STR_SX;
      case "KEEP_RIGHT": return Maneuver.Type.TIENI_DX;
      case "KEEP_LEFT": return Maneuver.Type.TIENI_SX;
      case "MAKE_UTURN": case "TRY_MAKE_UTURN": return Maneuver.Type.INVERSIONE;
      case "TAKE_EXIT": case "MOTORWAY_EXIT_RIGHT": return Maneuver.Type.USCITA_DX;
      case "MOTORWAY_EXIT_LEFT": return Maneuver.Type.USCITA_SX;
      case "ENTER_MOTORWAY": case "ENTER_FREEWAY": case "ENTER_HIGHWAY": case "SWITCH_PARALLEL_ROAD": case "SWITCH_MAIN_ROAD": case "ENTRANCE_RAMP": return Maneuver.Type.IMMISSIONE;
      case "TAKE_FERRY": return Maneuver.Type.TRAGHETTO;
      default: return m.startsWith("ROUNDABOUT") ? (m.equals("ROUNDABOUT_BACK") ? Maneuver.Type.INVERSIONE : Maneuver.Type.ROTATORIA) : Maneuver.Type.DRITTO;
    }
  }
}
