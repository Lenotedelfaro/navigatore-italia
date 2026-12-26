package btools.router;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import btools.mapaccess.OsmNode;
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
    if (q.heading >= 0) { rc.startDirection = (int) q.heading; rc.forceUseStartDirection = true; } // senza "force" il motore la ignora e chi ha sbagliato strada si sente dire di tornare indietro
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

  /**
   * La stessa richiesta con partenza e arrivo sulla strada aperta più vicina, se cadono in un centro storico chiuso, in un cortile o sul molo di un porto.
   * La stessa richiesta, non una copia, se non si è trovato di meglio.
   */
  public static RouteRequest aperta(File segmenti, File profili, RouteRequest q, int memoriaMb) {
    RouteRequest c = q.copy(); double[] p, a;
    try { p = collegato(segmenti, profili, q, q.fromLat, q.fromLon, false, memoriaMb); a = collegato(segmenti, profili, q, q.toLat, q.toLon, true, memoriaMb); }
    catch (RuntimeException e) { if (String.valueOf(e.getMessage()).contains("position not mapped")) throw e; return q; /* si prova con i punti così come sono */ }
    if (p == null || a == null) return q;
    double d = it.navigatore.core.Geo.dist(p[0], p[1], q.fromLat, q.fromLon); if (d > 25) { c.fromLat = p[0]; c.fromLon = p[1]; if (d > 60) c.heading = -1; }
    if (it.navigatore.core.Geo.dist(a[0], a[1], q.toLat, q.toLon) > 25) { c.toLat = a[0]; c.toLon = a[1]; }
    return c;
  }

  /**
   * Il punto più vicino da cui si può davvero partire, o a cui si può davvero arrivare: {lat, lon}.
   * Molti punti cadono in piazze, cortili o vie chiuse da cui non si esce: cercare da lì può durare minuti e girare mezza Italia.
   * Null se attorno è tutto chiuso, per esempio su un'isoletta.
   */
  public static double[] collegato(File segmenti, File profili, RouteRequest q, double la, double lo, boolean arrivo, int memoriaMb) {
    RouteRequest c = q.copy(); c.avoidFerries = true; c.via.clear(); c.heading = -1; // un traghetto non è un'uscita
    PercorsoOffline p = new PercorsoOffline(segmenti, profili, c, 0, memoriaMb);
    double[] raggi = {0, 45, 90, 150, 230, 330, 460, 640, 850, 1100, 1450}; double k = Math.cos(Math.toRadians(la));
    boolean strade = false;
    for (int giro = 0; giro < 4; giro++) { // prima solo il punto indicato, poi i dintorni, poi più lontano
      if (giro == 3 && strade) break; // ci sono strade ma non portano da nessuna parte: è un'isoletta, serve il traghetto
      List<OsmNodeNamed> l = new ArrayList<>(); l.add(node("p0", la, lo));
      for (int r = giro == 3 ? 8 : giro == 2 ? 5 : 1; giro > 0 && r < (giro == 1 ? 5 : giro == 2 ? 8 : raggi.length); r++) for (int d = 0; d < 8 + r; d++) {
        double a = 2 * Math.PI * d / (8 + r) + r; l.add(node("p" + r + "_" + d, la + raggi[r] * Math.cos(a) / 111320, lo + raggi[r] * Math.sin(a) / (111320 * k)));
      }
      OsmNode n = p.engine.collegato(l, arrivo, 1500);
      strade |= p.engine.stradeVicine > 0;
      if (n != null) return new double[]{n.ilat / 1e6 - 90, n.ilon / 1e6 - 180};
    }
    if (!strade) throw new IllegalStateException("position not mapped"); // in mezzo al mare o a un bosco: senza questo si finirebbe su un traghetto
    return null;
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

  /**
   * Le strade che lasciano il percorso appena calcolato, incrocio per incrocio: ci si può finire per sbaglio.
   * Ognuna è fatta dai metri a cui si trova l'incrocio e dai punti {lat, lon} fino all'incrocio dopo.
   */
  public List<it.navigatore.core.Anticipo.Bivio> bivi(Route r) {
    List<it.navigatore.core.Anticipo.Bivio> out = new ArrayList<>(); OsmTrack t = engine.getFoundTrack(); if (t == null) return out;
    for (int i = 1; i < t.nodes.size() - 1 && i < r.size(); i++) {
      OsmPathElement n = t.nodes.get(i);
      for (OsmTrack.OsmPathElementHolder h = t.getFromDetourMap(n.getIdFromPos()); h != null; h = h.nextHolder) {
        List<double[]> p = new ArrayList<>(); MessageData m = null; int giri = 0;
        for (OsmPathElement e = h.node; e != null && giri++ < 5000; e = e.origin) {
          p.add(0, new double[]{e.getILat() / 1e6 - 90, e.getILon() / 1e6 - 180}); if (e.getILat() == n.getILat() && e.getILon() == n.getILon()) break; m = e.message;
        }
        // contromano o vietata: chi sbaglia non ci finisce
        if (p.size() < 2 || m == null || m.isBadOneway() || m.costfactor >= 9999) continue;
        out.add(new it.navigatore.core.Anticipo.Bivio(r.cum[i], p));
      }
    }
    return out;
  }

  /** Calcola il percorso; lancia un'eccezione con il motivo se non ci riesce. */
  public Route calcola() {
    engine.doRun(q.massimo);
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

    // il percorso comincia alle spalle: chi guida deve saperlo
    boolean dietro = q.heading >= 0 && q.mode != RouteRequest.Mode.PIEDI && Math.abs(Geo.angle(q.heading, it.navigatore.core.StreetNames.pointAt(r, Math.min(15, r.meters / 2))[2])) > 130;
    r.maneuvers.add(new Maneuver(dietro ? Maneuver.Type.INVERSIONE : Maneuver.Type.PARTI, 0));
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
