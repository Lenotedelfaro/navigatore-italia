package btools.router;
import it.navigatore.core.*;
import java.io.File;
import java.util.*;
/** Partenze e arrivi in centri storici chiusi alle auto. */
public class Isole {
  public static void main(String[] a) throws Exception { File s = new File(a[0]), p = new File("app/src/main/assets/brouter"); OfflineRouter o = new OfflineRouter(s, p, 700);
    double[][] v = {{44.858165,11.620639,44.842333,11.601714},{43.621711,13.520072,44.845417,11.618897},{43.775790,11.263690,45.545926,11.532961},{45.4384,10.9916,45.4300,11.0300},{45.4343,12.3388,45.4906,12.2380},{41.8992,12.4731,41.9100,12.5300},{43.3183,11.3316,43.3300,11.3200}};
    for (double[] x : v) { RouteRequest q = new RouteRequest(); q.fromLat = x[0]; q.fromLon = x[1]; q.toLat = x[2]; q.toLon = x[3]; q.alternatives = 0;
      String e1; long t = System.currentTimeMillis(); try { new PercorsoOffline(s, p, q, 0, 200).calcola(); e1 = "ok"; } catch (Exception e) { e1 = e.getMessage(); } long t1 = System.currentTimeMillis() - t;
      RouteRequest z = q.copy(); z.fromLat = x[2]; z.fromLon = x[3]; z.toLat = x[0]; z.toLon = x[1]; String e2; try { new PercorsoOffline(s, p, z, 0, 200).calcola(); e2 = "ok"; } catch (Exception e) { e2 = e.getMessage(); }
      t = System.currentTimeMillis(); String e3; try { Route r = o.route(q).get(0); int n = r.size() - 1; e3 = String.format("ok %.1f km, capi a %.0f e %.0f m", r.meters / 1000, Geo.dist(r.lat[0], r.lon[0], x[0], x[1]), Geo.dist(r.lat[n], r.lon[n], x[2], x[3])); } catch (Exception e) { e3 = e.getMessage() + " | " + e.getCause(); }
      System.out.println("#ISOLA " + Arrays.toString(x) + " diretto: " + e1 + " (" + t1 + " ms), inverso: " + e2 + ", app: " + e3 + " in " + (System.currentTimeMillis() - t) + " ms"); } }
}
