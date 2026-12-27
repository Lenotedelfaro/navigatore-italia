import it.navigatore.core.*; import java.util.*;
public class ProvaFelicini {
  static RouteRequest rq(double la, double lo) { RouteRequest q = new RouteRequest(); q.fromLat = la; q.fromLon = lo; q.toLat = 44.51; q.toLon = 11.36; return q; }
  static String vie(Route r) { StringBuilder s = new StringBuilder(); int n = 0; for (Maneuver m : r.maneuvers) if (n++ < 5) s.append(m.streetLabel()).append(" @").append(Math.round(m.at)).append(", "); return s.toString(); }
  public static void main(String[] a) throws Exception {
    double[][] parti = {{44.4938,11.3387},{44.49395,11.33796},{44.49357,11.3381},{44.49354,11.3383}};
    for (double[] p : parti) try {
      Planner pl = new Planner(); RouteRequest q = rq(p[0], p[1]); q.alternatives = 0; Route r = pl.plan(q, true).routes.get(0); double al = Math.min(83, r.meters / 3); Maneuver n = null; for (Maneuver m : r.maneuvers) if (m.at > al + 1) { n = m; break; }
      double da = al + 8, lim = Math.max(da + 14, (n == null ? r.meters : n.at) - 4), b = Math.min(Math.min(da + 40, lim), r.meters - 1); double[] x = StreetNames.pointAt(r, (da + b) / 2), y = StreetNames.pointAt(r, da), z = StreetNames.pointAt(r, b), qui = StreetNames.pointAt(r, al);
      System.out.println("ESITO == da " + p[0] + "," + p[1] + " a " + Math.round(al) + " m " + qui[0] + "," + qui[1] + " verso " + Math.round(qui[2]) + " chiuso da " + Math.round(da) + " a " + Math.round(b) + " | " + vie(r));
      Vietate v = Vietate.di(List.of(new double[]{x[0], x[1], y[0], y[1], z[0], z[1]})); RouteRequest c = rq(qui[0], qui[1]); c.alternatives = 0;
      for (int g = 0; g < 4; g++) { Route w = r; List<Vietate.Tratto> l = v.lungo(w, RouteRequest.Mode.AUTO); for (Vietate.Tratto t : l) c.exclude.add(t.poligono(g));
        for (double h : new double[]{qui[2], -1}) { c.heading = h; try { List<Route> s = ValhallaRouter.route(c); Route u = s.get(0); System.out.println("ESITO   giro " + g + " verso " + Math.round(h) + ": " + Math.round(u.meters) + " m, tratti chiusi " + v.lungo(u, RouteRequest.Mode.AUTO).size() + ", parte a " + Math.round(Geo.dist(qui[0], qui[1], u.lat[0], u.lon[0])) + " m | " + vie(u)); } catch (Exception e) { System.out.println("ESITO   giro " + g + " verso " + Math.round(h) + ": " + String.valueOf(e.getMessage()).replace('\n', ' ')); } Thread.sleep(1200); } }
    } catch (Exception e) { System.out.println("ESITO errore " + e); }
  }
}
