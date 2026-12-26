import it.navigatore.core.*;
import java.io.File;
import java.nio.file.*;
import java.util.*;

/** I percorsi del telefono non passano mai per le scale: ogni segnalazione su di loro è un falso allarme. E una strada finta sulle scale deve essere riconosciuta. */
public class ProvaVietate {
  public static void main(String[] a) throws Exception {
    long t0 = System.nanoTime(); Vietate v = new Vietate(Files.readAllBytes(Paths.get(a[2]))); System.out.printf("%d tratti letti in %.0f ms%n", v.quante(), (System.nanoTime() - t0) / 1e6);
    OfflineRouter o = new OfflineRouter(new File(a[0]), new File(a[1]), 256); Random z = new Random(3); int n = Integer.parseInt(a[3]);
    double[][] citta = {{41.90, 12.49}, {44.49, 11.34}, {43.77, 11.25}, {40.85, 14.26}, {42.35, 13.40}, {40.63, 14.60}, {43.11, 12.39}, {43.32, 11.33}, {41.92, 12.80}};
    int fatti = 0, falsi = 0; double km = 0, ms = 0;
    for (int k = 0; k < n * 3 && fatti < n; k++) { double[] c = citta[k % citta.length]; RouteRequest q = new RouteRequest(); q.alternatives = 0; q.fromLat = c[0] + (z.nextDouble() - .5) * .08; q.fromLon = c[1] + (z.nextDouble() - .5) * .1; q.toLat = c[0] + (z.nextDouble() - .5) * .08; q.toLon = c[1] + (z.nextDouble() - .5) * .1;
      if (k % 4 == 0) q.mode = RouteRequest.Mode.MOTO;
      Route r; try { r = o.route(q).get(0); } catch (Exception e) { continue; } fatti++; km += r.meters / 1000; long t = System.nanoTime(); List<Vietate.Tratto> l = v.lungo(r, q.mode); ms += (System.nanoTime() - t) / 1e6;
      if (!l.isEmpty()) { falsi++; for (Vietate.Tratto x : l) System.out.printf(Locale.US, "  falso: %s di %.0f m a %.6f,%.6f%n", x.nome(), x.metri, x.lat, x.lon); } }
    System.out.printf("%d percorsi, %.0f km: %d falsi allarmi, %.2f ms a controllo%n", fatti, km, falsi, ms / fatti);
    // a piedi le scale si usano: gli stessi percorsi, letti come auto, devono dare allarmi veri
    int piedi = 0, con = 0; for (int k = 0; k < n; k++) { double[] c = citta[k % citta.length]; RouteRequest q = new RouteRequest(); q.mode = RouteRequest.Mode.PIEDI; q.alternatives = 0; q.fromLat = c[0] + (z.nextDouble() - .5) * .02; q.fromLon = c[1] + (z.nextDouble() - .5) * .02; q.toLat = c[0] + (z.nextDouble() - .5) * .02; q.toLon = c[1] + (z.nextDouble() - .5) * .02;
      Route r; try { r = o.route(q).get(0); } catch (Exception e) { continue; } piedi++; if (!v.lungo(r, RouteRequest.Mode.AUTO).isEmpty()) con++; }
    System.out.printf("%d percorsi a piedi, %d passano davvero per scale o vie chiuse alle auto%n", piedi, con);
    if (falsi > fatti / 50 + 1 || con < piedi / 5) { System.out.println("::error::Il controllo delle strade chiuse sbaglia troppo"); System.exit(1); }
  }
}
