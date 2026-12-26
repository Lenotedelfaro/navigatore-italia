import it.navigatore.core.*;
import java.io.File;
import java.util.*;

/** Calcola viaggi veri con i soli dati offline e controlla che i risultati siano plausibili. */
public class ProvaPercorsi {
  static int errori = 0;
  public static void main(String[] a) throws Exception {
    File seg = new File(a[0]);
    OfflineRouter o = new OfflineRouter(seg, new File("app/src/main/assets/brouter"), 256);
    List<PmTiles> m = new ArrayList<>(); for (File f : seg.listFiles()) if (f.getName().endsWith("pmtiles")) m.add(new PmTiles(f));
    StreetNames nomi = new StreetNames(m);
    Object[][] v = {
      // nome, da, a, modo, sterrate, caselli, panoramiche, km minimi, km massimi
      {"Bologna - Fiera", 44.4938, 11.3387, 44.5100, 11.3600, "AUTO", 0, false, false, 2.5, 12.0},
      {"Bologna - Firenze", 44.4938, 11.3387, 43.7731, 11.2560, "AUTO", 0, false, false, 85.0, 135.0},
      {"Bologna - Firenze senza caselli", 44.4938, 11.3387, 43.7731, 11.2560, "AUTO", 0, true, false, 90.0, 180.0},
      {"Bologna - Firenze moto panoramica", 44.4938, 11.3387, 43.7731, 11.2560, "MOTO", 0, false, true, 90.0, 180.0},
      {"Firenze - Siena sterrate", 43.7731, 11.2560, 43.3188, 11.3308, "AUTO", 2, false, false, 60.0, 140.0},
      {"Siena - Montalcino moto sterrate", 43.3188, 11.3308, 43.0586, 11.4893, "MOTO", 2, false, false, 35.0, 80.0},
      {"Firenze - Roma", 43.7731, 11.2560, 41.9028, 12.4964, "AUTO", 0, false, false, 250.0, 330.0},
      {"Roma - Napoli", 41.9028, 12.4964, 40.8518, 14.2681, "AUTO", 0, false, false, 200.0, 270.0},
      {"Venezia - Milano", 45.4386, 12.3185, 45.4642, 9.1900, "AUTO", 0, false, false, 250.0, 320.0},
      {"Napoli centro - porto, senza finire su un traghetto", 40.85044, 14.26142, 40.84323, 14.26158, "AUTO", 0, false, false, 0.5, 5.0},
      {"Amalfi, meta su una scalinata", 40.63457, 14.59917, 40.63093, 14.60188, "AUTO", 0, false, false, 0.2, 8.0},
      {"Fiesole - Monte Senario a piedi", 43.8063, 11.2944, 43.8993, 11.3316, "PIEDI", 1, false, false, 10.0, 25.0},
      {"Centro di Firenze a piedi", 43.7766, 11.2480, 43.7650, 11.2650, "PIEDI", 0, false, false, 1.0, 4.5},
    };
    for (Object[] x : v) {
      RouteRequest q = new RouteRequest(); q.fromLat = (Double) x[1]; q.fromLon = (Double) x[2]; q.toLat = (Double) x[3]; q.toLon = (Double) x[4];
      q.mode = RouteRequest.Mode.valueOf((String) x[5]); q.unpaved = (Integer) x[6]; q.avoidTolls = (Boolean) x[7]; q.scenic = (Boolean) x[8];
      if (!o.covers(q.fromLat, q.fromLon) || !o.covers(q.toLat, q.toLon)) { System.out.println("--  " + x[0] + ": dati non scaricati"); continue; }
      long t = System.currentTimeMillis();
      try {
        List<Route> rs = o.route(q); long ms = System.currentTimeMillis() - t; for (Route r : rs) nomi.apply(r);
        Route r = rs.get(0); double km = r.meters / 1000; boolean ok = km >= (Double) x[9] && km <= (Double) x[10] && (!q.avoidTolls || !r.toll);
        if (!ok) errori++;
        int e = r.size() - 1; double gap = Geo.dist(r.lat[e], r.lon[e], q.toLat, q.toLon);
        System.out.println((ok ? "ok  " : "NO  ") + x[0] + " in " + ms + " ms, ultimo punto a " + Math.round(gap) + " m dalla meta");
        for (Route y : rs) System.out.printf(Locale.ITALY, "      %.1f km, %s, %s, pedaggio %s, sterrato %.1f km, salita %.0f m, %d manovre%n", y.meters / 1000, NavEngine.shortTime(y.seconds), y.via, y.toll, y.unpavedMeters / 1000, y.ascent, y.maneuvers.size());
        if (km < 12) for (Maneuver z : r.maneuvers) System.out.println("        " + NavEngine.shortDistance(z.at) + "  " + z.phrase());
      } catch (Throwable e) { errori++; System.out.println("NO  " + x[0] + ": " + e.getMessage() + " | " + (e.getCause() == null ? "" : e.getCause().getMessage()) + " dopo " + (System.currentTimeMillis() - t) + " ms"); }
    }
    System.exit(errori > 0 ? 1 : 0);
  }
}
