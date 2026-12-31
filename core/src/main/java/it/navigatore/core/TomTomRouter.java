package it.navigatore.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Percorsi con traffico in tempo reale. La chiave sta sul sito, che inoltra le richieste senza mostrarla; chi ne ha una propria parla con TomTom direttamente. */
public final class TomTomRouter {
  private TomTomRouter() {}
  /** Al posto della chiave: le richieste passano dal sito, a questo indirizzo. */
  public static final String SITO = "sito"; public static volatile String casa = "";
  private static final int[] RIFIUTI = {429, 502, 508, 509};

  static String via(RouteRequest q) { StringBuilder b = new StringBuilder("/routing/1/calculateRoute/").append(pt(q.fromLat, q.fromLon)); for (double[] v : q.via) b.append(':').append(pt(v[0], v[1])); return b.append(':').append(pt(q.toLat, q.toLon)).append("/json").toString(); }
  /** Solo i parametri che il sito lascia passare. */
  static String domande(RouteRequest q) {
    boolean piedi = q.mode == RouteRequest.Mode.PIEDI; StringBuilder b = new StringBuilder("traffic=true&instructionsType=text&language=it-IT&sectionType=motorway&sectionType=tollRoad&sectionType=ferry&sectionType=speedLimit"); if (q.code) b.append("&sectionType=traffic");
    b.append("&travelMode=").append(piedi ? "pedestrian" : q.mode == RouteRequest.Mode.MOTO ? "motorcycle" : "car").append("&routeType=").append(q.scenic && !piedi ? "thrilling" : "fastest");
    if (!piedi) { if (q.avoidTolls) b.append("&avoid=tollRoads"); if (q.avoidMotorways) b.append("&avoid=motorways"); if (q.unpaved == 0) b.append("&avoid=unpavedRoads"); if (q.heading >= 0) b.append("&vehicleHeading=").append(Math.round(q.heading) % 360); }
    if (q.avoidFerries) b.append("&avoid=ferries"); if (q.alternatives > 0 && q.via.isEmpty() && !q.scenic) b.append("&maxAlternatives=").append(q.alternatives); return b.toString();
  }
  public static String url(RouteRequest q, String key) { return "https://api.tomtom.com" + via(q) + "?key=" + key + "&" + domande(q); }

  private static String pt(double la, double lo) { return String.format(Locale.US, "%.6f,%.6f", la, lo); }

  public static List<Route> route(RouteRequest q, String key) throws IOException {
    String aree = q.riquadri.isEmpty() ? null : evita(q.riquadri);
    // il servizio e il sito ogni tanto rifiutano una richiesta arrivata troppo vicina a un'altra: si riprova dopo un attimo, e in viaggio al massimo una volta
    int[] fra = q.attesa < 8000 ? new int[]{700} : new int[]{700, 1700};
    for (int k = 0; ; k++) try { return parse(SITO.equals(key) ? sito(via(q), domande(q), aree, q.attesa) : aree == null ? Http.get(url(q, key), q.attesa) : Http.post(url(q, key), aree, q.attesa)); }
      catch (IOException e) { boolean ancora = false; for (int r : RIFIUTI) if (String.valueOf(e.getMessage()).startsWith("HTTP " + r)) ancora = true; if (!ancora || k >= fra.length) throw e; try { Thread.sleep(fra[k]); } catch (InterruptedException x) { throw new IOException("annullato"); } }
  }
  /** Una richiesta inoltrata dal sito: le coordinate vanno nel corpo, così non restano scritte nei registri del server. */
  public static String sito(String via, String domande, String aree, int attesa) throws IOException {
    java.util.LinkedHashMap<String, Object> m = new java.util.LinkedHashMap<>(); m.put("azione", "tt"); m.put("via", via); m.put("u", domande); String j = Json.write(m); if (aree != null) j = j.substring(0, j.length() - 1) + ",\"corpo\":" + aree + "}"; return Http.post(casa, j, attesa);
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
        double perso = Json.num(e.get("delayInSeconds"), 0); if (t.equals("TRAFFIC") && perso > 0) r.code.add(new double[]{a < r.size() ? r.cum[a] : 0, perso});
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
