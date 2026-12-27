import it.navigatore.core.*; import java.util.*;
/** Chiusura subito davanti, da fermi e in marcia, in 60 punti sparsi di quattro città: quante volte si trova un'altra strada. */
public class ProvaChiuse {
  static RouteRequest rq(double la, double lo, double[] a) { RouteRequest q = new RouteRequest(); q.fromLat = la; q.fromLon = lo; q.toLat = a[0]; q.toLon = a[1]; q.alternatives = 0; return q; }
  public static void main(String[] a) throws Exception {
    double[][] c = {{44.4938, 11.3387}, {41.1530, 15.0890}, {41.1300, 14.7820}, {41.9000, 12.4900}}; Random z = new Random(7); int n = 0, ok = 0, avvisi = 0, indietro = 0, err = 0; long t0 = System.nanoTime();
    for (int i = 0; i < 40; i++) try {
      double[] k = c[i % 4]; double[] arr = {k[0] + (z.nextDouble() - .5) * .05, k[1] + (z.nextDouble() - .5) * .06}; Planner pl = new Planner(); Route r = pl.plan(rq(k[0] + (z.nextDouble() - .5) * .03, k[1] + (z.nextDouble() - .5) * .04, arr), true).routes.get(0); if (r.meters < 900) continue;
      double al = 60 + z.nextDouble() * (r.meters - 400); Maneuver v = null; for (Maneuver m : r.maneuvers) if (m.at > al + 1) { v = m; break; }
      double da = al + 8, lim = Math.max(da + 14, (v == null ? r.meters : v.at) - 4), b = Math.min(Math.min(da + 40, lim), r.meters - 1); double[] x = StreetNames.pointAt(r, (da + b) / 2), y = StreetNames.pointAt(r, da), w = StreetNames.pointAt(r, b), qui = StreetNames.pointAt(r, al);
      pl.segnalate = Vietate.di(List.of(new double[]{x[0], x[1], y[0], y[1], w[0], w[1]})); RouteRequest q = rq(qui[0], qui[1], arr); if (i % 2 == 0) q.heading = qui[2]; Thread.sleep(400);
      Planner.Result s = pl.plan(q, true); boolean si = pl.passabile(s.routes.get(0), RouteRequest.Mode.AUTO); n++; if (si) ok++; else if (s.warning.contains("passa per")) avvisi++; if (s.warning.contains("Torna indietro")) indietro++;
      if (!si) System.out.println("ESITO    non evitata: " + qui[0] + "," + qui[1] + " " + s.warning); Thread.sleep(400);
    } catch (Exception e) { err++; }
    System.out.println("ESITO " + a[0] + ": evitata " + ok + " volte su " + n + ", di cui tornando indietro " + indietro + "; con avviso " + avvisi + "; errori " + err + "; " + (System.nanoTime() - t0) / 1000000000 + " s");
  }
}
