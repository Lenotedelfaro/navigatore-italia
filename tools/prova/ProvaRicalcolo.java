import it.navigatore.core.*;
import java.io.File;
import java.util.*;

/** Sbaglia strada apposta in viaggi veri e confronta il vecchio ricalcolo completo con il rientro veloce. */
public class ProvaRicalcolo {
  public static void main(String[] a) throws Exception {
    File seg = new File(a[0]), prof = new File(a[1]); int quanti = Integer.parseInt(a[2]); boolean lunghi = a.length > 3;
    OfflineRouter o = new OfflineRouter(seg, prof, 256); Planner piano = new Planner(); piano.offline = o; Random z = new Random(7);
    double[][] citta = {{41.90, 12.49}, {44.49, 11.34}, {43.77, 11.25}, {40.85, 14.26}, {42.35, 13.40}, {41.13, 14.78}, {43.11, 12.39}};
    List<Double> tv = new ArrayList<>(), tn = new ArrayList<>(), extra = new ArrayList<>(); int indietroV = 0, indietroN = 0, fatti = 0, falliti = 0;
    for (int k = 0; k < quanti * 6 && fatti < quanti; k++) {
      double[] c = citta[z.nextInt(citta.length)], d = lunghi ? citta[z.nextInt(citta.length)] : c; if (lunghi && c == d) continue;
      RouteRequest q = new RouteRequest(); q.alternatives = 0; q.fromLat = c[0] + (z.nextDouble() - .5) * .06; q.fromLon = c[1] + (z.nextDouble() - .5) * .08; q.toLat = d[0] + (z.nextDouble() - .5) * .06; q.toLon = d[1] + (z.nextDouble() - .5) * .08;
      Route r; try { r = o.route(q).get(0); } catch (Exception e) { continue; } if (r.meters < 1500 || r.maneuvers.size() < 5) continue;
      // si tira dritto a una svolta
      Maneuver m = r.maneuvers.get(1 + z.nextInt(r.maneuvers.size() - 3)); if (m.at < 200 || m.at > r.meters - 500) continue;
      double[] p = StreetNames.pointAt(r, m.at - 60), s = StreetNames.pointAt(r, m.at - 15); double g = Math.toRadians(s[2]);
      RouteRequest w = q.copy(); w.fromLat = p[0]; w.fromLon = p[1]; w.heading = p[2]; w.toLat = s[0] + 450 * Math.cos(g) / 111320; w.toLon = s[1] + 450 * Math.sin(g) / (111320 * Math.cos(Math.toRadians(s[0])));
      Route t; try { t = o.route(w).get(0); } catch (Exception e) { continue; }
      double at = -1; for (double x = 80; x < t.meters - 20; x += 10) { double[] y = StreetNames.pointAt(t, x); if (r.vicino(y[0], y[1], 1e9) > 40) { at = x + 20; break; } } if (at < 0 || at > t.meters - 5) continue;
      double[] io = StreetNames.pointAt(t, at);
      RouteRequest n = q.copy(); n.fromLat = io[0]; n.fromLon = io[1];
      Route v; long t0 = System.nanoTime(); try { v = o.route(n).get(0); } catch (Exception e) { continue; } double msV = (System.nanoTime() - t0) / 1e6;
      n.heading = io[2]; Route nn; t0 = System.nanoTime(); try { nn = Rientro.cerca(piano, r, m.at, n); } catch (Exception e) { falliti++; System.out.println("rientro non riuscito: " + e.getMessage()); continue; } double msN = (System.nanoTime() - t0) / 1e6;
      Route pieno = o.route(n).get(0); fatti++; tv.add(msV); tn.add(msN); extra.add(nn.seconds - pieno.seconds);
      if (indietro(v, io[2])) indietroV++; if (indietro(nn, io[2])) indietroN++;
      if (a.length > 4) System.out.printf("%.0f km: completo %.0f ms, rientro %.0f ms, tempo in più %.0f s%n", r.meters / 1000, msV, msN, nn.seconds - pieno.seconds);
    }
    for (List<Double> l : Arrays.asList(tv, tn, extra)) Collections.sort(l);
    System.out.printf("casi %d, falliti %d%n", fatti, falliti);
    System.out.printf("prima: mediana %.0f ms, 90%% %.0f ms, massimo %.0f ms; dice di tornare indietro %d volte%n", q(tv, .5), q(tv, .9), q(tv, 1), indietroV);
    System.out.printf("ora:   mediana %.0f ms, 90%% %.0f ms, massimo %.0f ms; dice di tornare indietro %d volte%n", q(tn, .5), q(tn, .9), q(tn, 1), indietroN);
    boolean male = fatti < quanti / 2 || falliti > fatti / 20 || indietroN > fatti * 0.45 || q(tn, .9) > 1500;
    System.out.printf("viaggio più lungo del migliore possibile: mediana %.0f s, 90%% %.0f s, massimo %.0f s%n", q(extra, .5), q(extra, .9), q(extra, 1));
    if (male) { System.out.println("::error::Il ricalcolo veloce non va come dovrebbe"); System.exit(1); }
  }
  static double q(List<Double> l, double k) { return l.isEmpty() ? 0 : l.get((int) Math.min(l.size() - 1, l.size() * k)); }
  static boolean indietro(Route r, double dir) { double[] y = StreetNames.pointAt(r, Math.min(20, r.meters / 2)); return Math.abs(Geo.angle(dir, y[2])) > 120; }
}
