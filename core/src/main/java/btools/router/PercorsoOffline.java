package btools.router;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import it.navigatore.core.Geo;
import it.navigatore.core.Maneuver;
import it.navigatore.core.Route;
import it.navigatore.core.RouteRequest;

/**
 * Ponte fra BRouter e il navigatore. Sta in questo pacchetto per leggere
 * le indicazioni di svolta, che BRouter non espone all'esterno.
 */
public final class PercorsoOffline {
  private final RoutingEngine engine;
  private final RoutingContext rc;
  private final RouteRequest q;

  public PercorsoOffline(File segmenti, File profili, RouteRequest q, int alternativa, int memoriaMb) {
    this.q = q;
    rc = new RoutingContext();
    rc.memoryclass = memoriaMb;
    String nome = q.mode == RouteRequest.Mode.PIEDI ? "piedi" : q.mode == RouteRequest.Mode.MOTO ? "moto" : "auto";
    rc.localFunction = new File(profili, nome + ".brf").getAbsolutePath();
    Map<String, String> kv = new HashMap<>();
    if (q.mode == RouteRequest.Mode.PIEDI) {
      kv.put("allow_ferries", q.avoidFerries ? "0" : "1");
      kv.put("SAC_scale_limit", q.unpaved == 2 ? "3" : q.unpaved == 1 ? "1" : "0");
      kv.put("iswet", q.unpaved == 0 ? "1" : "0");
      kv.put("hiking_routes_preference", q.unpaved == 2 ? "0.8" : q.unpaved == 1 ? "0.1" : "0");
      if (q.scenic) { kv.put("consider_forest", "1"); kv.put("consider_river", "1"); kv.put("consider_noise", "1"); }
    } else {
      kv.put("avoid_toll", b(q.avoidTolls));
      kv.put("avoid_motorways", b(q.avoidMotorways || q.scenic));
      kv.put("avoid_unpaved", b(q.unpaved == 0));
      kv.put("prefer_unpaved", b(q.unpaved == 2));
      kv.put("use_offroad", b(q.unpaved == 2));
      kv.put("avoid_ferries", b(q.avoidFerries));
      kv.put("curvy", b(q.scenic));
      kv.put("consider_forest", b(q.scenic));
      kv.put("consider_town", b(q.scenic));
    }
    rc.keyValues = kv;
    rc.setAlternativeIdx(alternativa);
    rc.turnInstructionMode = 1;
    if (q.heading >= 0) { rc.startDirection = (int) q.heading; rc.startDirectionValid = true; }
    if (!q.exclude.isEmpty()) {
      List<OsmNodeNamed> nogo = new ArrayList<>();
      for (double[] p : q.exclude) {
        OsmNogoPolygon g = new OsmNogoPolygon(true);
        for (int i = 0; i + 1 < p.length; i += 2) g.addVertex(ilon(p[i]), ilat(p[i + 1]));
        g.calcBoundingCircle();
        g.name = "ztl"; g.isNogo = true; g.nogoWeight = Double.NaN;
        nogo.add(g);
      }
      rc.nogopoints = nogo;
    }
    List<OsmNodeNamed> wp = new ArrayList<>();
    wp.add(node("from", q.fromLat, q.fromLon));
    int k = 1;
    for (double[] v : q.via) wp.add(node("via" + k++, v[0], v[1]));
    wp.add(node("to", q.toLat, q.toLon));
    engine = new RoutingEngine(null, null, segmenti, wp, rc);
    engine.quite = true;
  }

  private static String b(boolean v) { return v ? "1" : "0"; }
  private static int ilon(double v) { return (int) ((v + 180.) * 1000000. + 0.5); }
  private static int ilat(double v) { return (int) ((v + 90.) * 1000000. + 0.5); }

  private static OsmNodeNamed node(String n, double la, double lo) {
    OsmNodeNamed o = new OsmNodeNamed();
    o.name = n; o.ilon = ilon(lo); o.ilat = ilat(la);
    return o;
  }

  public void annulla() { engine.terminate(); }

  /** Calcola il percorso; lancia un'eccezione con il motivo se non ci riesce. */
  public Route calcola() {
    engine.doRun(0);
    if (engine.getErrorMessage() != null) throw new IllegalStateException(engine.getErrorMessage());
    OsmTrack t = engine.getFoundTrack();
    if (t == null || t.nodes.size() < 2) throw new IllegalStateException("percorso non trovato");
    List<double[]> pts = new ArrayList<>();
    for (OsmPathElement e : t.nodes) pts.add(new double[]{e.getILat() / 1e6 - 90, e.getILon() / 1e6 - 180});
    Route r = new Route(pts);
    r.offline = true;
    r.ascent = t.ascend;
    MessageData m = null;
    for (int i = r.size() - 1; i > 0; i--) {
      if (t.nodes.get(i).message != null) m = t.nodes.get(i).message;
      if (m != null && m.wayKeyValues != null) tags(r, i, " " + m.wayKeyValues + " ");
    }
    double t0 = t.nodes.get(0).getTime();
    if (q.mode == RouteRequest.Mode.PIEDI) {
      // 4,7 km/h più 6 secondi per metro di dislivello (già filtrato dal rumore)
      double k = r.meters <= 0 ? 0 : (r.meters / 1.3 + Math.max(0, r.ascent) * 6) / r.meters;
      for (int i = 1; i < r.size(); i++) r.time[i] = r.cum[i] * k;
    } else for (int i = 1; i < r.size(); i++) r.time[i] = Math.max(r.time[i - 1], t.nodes.get(i).getTime() - t0);
    r.seconds = r.time[r.size() - 1];

    r.maneuvers.add(new Maneuver(Maneuver.Type.PARTI, 0));
    if (t.voiceHints != null) for (VoiceHint h : t.voiceHints.list) {
      Maneuver.Type ty = tipo(h.cmd);
      if (ty == null || h.indexInTrack <= 0 || h.indexInTrack >= r.size() - 1) continue;
      Maneuver v = new Maneuver(ty, h.indexInTrack);
      if (ty == Maneuver.Type.ROTATORIA) v.exit = Math.abs(h.getExitNumber());
      r.maneuvers.add(v);
    }
    r.maneuvers.add(new Maneuver(Maneuver.Type.ARRIVO, r.size() - 1));
    r.finish();
    return r;
  }

  private static Maneuver.Type tipo(int c) {
    switch (c) {
      case VoiceHint.TL: return Maneuver.Type.SX;
      case VoiceHint.TSLL: return Maneuver.Type.LEGG_SX;
      case VoiceHint.TSHL: return Maneuver.Type.STR_SX;
      case VoiceHint.TR: return Maneuver.Type.DX;
      case VoiceHint.TSLR: return Maneuver.Type.LEGG_DX;
      case VoiceHint.TSHR: return Maneuver.Type.STR_DX;
      case VoiceHint.KL: return Maneuver.Type.TIENI_SX;
      case VoiceHint.KR: return Maneuver.Type.TIENI_DX;
      case VoiceHint.TLU: case VoiceHint.TRU: case VoiceHint.TU: return Maneuver.Type.INVERSIONE;
      case VoiceHint.RNDB: case VoiceHint.RNLB: return Maneuver.Type.ROTATORIA;
      case VoiceHint.EL: return Maneuver.Type.USCITA_SX;
      case VoiceHint.ER: return Maneuver.Type.USCITA_DX;
      default: return null;
    }
  }

  private static final String[] STERRATI = {"unpaved", "gravel", "fine_gravel", "compacted", "dirt", "ground", "earth", "grass", "sand", "mud", "pebblestone"};

  static void tags(Route r, int i, String t) {
    int f = 0;
    for (String s : STERRATI) if (t.contains(" surface=" + s + " ")) f |= Route.STERRATO;
    if (t.contains(" highway=track ") && !t.contains(" tracktype=grade1 ") && !t.contains(" surface=asphalt ") && !t.contains(" surface=paved ")) f |= Route.STERRATO;
    if (t.contains(" toll=yes ")) f |= Route.PEDAGGIO;
    if (t.contains(" highway=motorway ") || t.contains(" highway=motorway_link ")) f |= Route.AUTOSTRADA;
    if (t.contains(" route=ferry ")) f |= Route.TRAGHETTO;
    r.flags[i] = (byte) f;
    int lim = 0;
    boolean rev = t.contains(" reversedirection=yes ");
    String[] keys = {rev ? " maxspeed:backward=" : " maxspeed:forward=", " maxspeed="};
    for (String k : keys) {
      int p = t.indexOf(k);
      if (p < 0) continue;
      String v = t.substring(p + k.length(), t.indexOf(' ', p + k.length()));
      try { lim = Integer.parseInt(v); break; } catch (NumberFormatException e) {
        if (v.toLowerCase(Locale.ROOT).contains("urban")) { lim = 50; break; }
        if (v.toLowerCase(Locale.ROOT).contains("rural")) { lim = 90; break; }
      }
    }
    if (lim == 0 && (f & Route.AUTOSTRADA) != 0 && t.contains(" highway=motorway ")) lim = 130;
    r.limit[i] = (short) lim;
  }
}
