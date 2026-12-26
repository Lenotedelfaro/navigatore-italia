package btools.router;

import it.navigatore.core.*;
import prova.Confronto;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Prova varianti del profilo offline sui percorsi già misurati e raccoglie i tempi reali per tipo di strada. */
public class Esame {
  static OsmTrack traccia(PercorsoOffline p) throws Exception { java.lang.reflect.Field f = PercorsoOffline.class.getDeclaredField("engine"); f.setAccessible(true); return ((RoutingEngine) f.get(p)).getFoundTrack(); }
  static String tag(String t, String k) { int i = t.indexOf(" " + k + "="); if (i < 0) return ""; i += k.length() + 2; return t.substring(i, t.indexOf(' ', i)); }
  /** Tipo di tratto: strada, limite, abitato, traffico stimato. */
  static String classe(String w) {
    if (w == null) return "?"; String t = " " + w + " ", h = tag(t, "highway"); if (!tag(t, "route").isEmpty() && h.isEmpty()) return "traghetto"; String m = tag(t, "maxspeed"); if (m.isEmpty()) m = tag(t, tag(t, "reversedirection").equals("yes") ? "maxspeed:backward" : "maxspeed:forward"); if (m.isEmpty()) m = "0";
    if (!tag(t, "junction").isEmpty()) h += "+rot"; return h + "/" + m + "/" + (tag(t, "lit").equals("yes") ? "l" : "") + (tag(t, "sidewalk").matches("both|left|right|yes|separate") ? "s" : "") + (t.contains("rban") ? "u" : "") + (t.contains("rural") ? "r" : "") + "/" + (tag(t, "lanes").isEmpty() ? "0" : tag(t, "lanes")) + (tag(t, "oneway").equals("yes") ? "o" : "");
  }
  /** Secondi passati su strade lente, medie e veloci. */
  static String fasce(Route z) { double S = 0, F = 0, A = 0; for (int k = 1; k < z.size(); k++) { double dt = z.time[k] - z.time[k - 1], g = z.cum[k] - z.cum[k - 1]; if ((z.flags[k] & Route.AUTOSTRADA) != 0) A += dt; else if (g > dt * 15) F += dt; else S += dt; } return String.format(Locale.US, "%.0f;%.0f;%.0f", S, F, A); }
  static RouteRequest q(String[] x) { String[] p = x[2].split(","); RouteRequest q = new RouteRequest(); q.fromLat = Double.parseDouble(p[0]); q.fromLon = Double.parseDouble(p[1]); q.toLat = Double.parseDouble(p[2]); q.toLon = Double.parseDouble(p[3]); return q; }
  static void pezzi(String id, PercorsoOffline po, Route r) throws Exception {
    Confronto.Rif t = Confronto.rifai(r); if (t == null || Math.abs(t.r.meters / r.meters - 1) > 0.02) return; OsmTrack k = traccia(po); int n = r.size(); String[] c = new String[n]; boolean[] sem = new boolean[n]; MessageData m = null;
    for (int i = n - 1; i > 0; i--) { MessageData y = k.nodes.get(i).message; if (y != null) { m = y; if (y.nodeKeyValues != null && y.nodeKeyValues.contains("traffic_signals")) sem[i] = true; } c[i] = classe(m == null ? null : m.wayKeyValues); }
    double s = r.meters / t.r.meters; List<double[]> tagli = new ArrayList<>(); for (Maneuver y : t.r.maneuvers) { int i = Math.min(y.index, t.r.size() - 1); tagli.add(new double[]{t.r.cum[i] * s, t.r.time[i]}); } if (tagli.size() < 2) return; int j = 1;
    for (int z = 1; z < tagli.size(); z++) { double a = tagli.get(z - 1)[0], b = tagli.get(z)[0]; if (b - a < 40) { tagli.get(z)[0] = a; tagli.get(z)[1] = tagli.get(z - 1)[1]; continue; }
      Map<String, Double> l = new TreeMap<>(); int ns = 0; double nostro = 0; for (int i = 1; i < n; i++) { double u = Math.max(a, r.cum[i - 1]), v = Math.min(b, r.cum[i]); if (v <= u) continue; l.merge(c[i], v - u, Double::sum); double g = r.cum[i] - r.cum[i - 1]; nostro += g > 0 ? (r.time[i] - r.time[i - 1]) * (v - u) / g : 0; if (sem[i] && r.cum[i] > a && r.cum[i] <= b) ns++; }
      StringBuilder o = new StringBuilder(); l.forEach((x, y) -> o.append(o.length() > 0 ? "," : "").append(x).append(':').append(Math.round(y)));
      System.out.printf(Locale.US, "#PEZZO;%s;%d;%.0f;%.0f;%.0f;%d;%s%n", id, z, tagli.get(z)[1] - tagli.get(z - 1)[1], nostro, b - a, ns, o); }
    System.out.printf(Locale.US, "#TOTALE;%s;%.0f;%.0f;%.0f%n", id, t.libero, t.scelto, r.seconds);
  }
  /** Prova opzioni diverse per il calcolo in rete. */
  static void valhalla() throws Exception {
    String[][] v = {{"ora", ""}, {"x1", "\"use_tolls\":1,\"maneuver_penalty\":10,\"service_penalty\":120,\"use_living_streets\":0,"}, {"x2", "\"use_tolls\":1,\"maneuver_penalty\":3,\"gate_penalty\":600,\"destination_only_penalty\":900,\"use_living_streets\":0,"}};
    java.lang.reflect.Method m = ValhallaRouter.class.getDeclaredMethod("request", RouteRequest.class); m.setAccessible(true);
    for (String l : Files.readAllLines(Paths.get("tools/prova/confronto/punti.csv"))) { String[] x = l.split(";"); if (Integer.parseInt(x[0]) % 2 == 1) continue; RouteRequest q = q(x); double[] c = {q.fromLat, q.fromLon, q.toLat, q.toLon};
      try { Route t = Confronto.tomtom(c, "&traffic=false").r, u = Confronto.tomtom(c, "&traffic=true&departAt=" + Confronto.PUNTA).r;
        for (String[] y : v) { String j = (String) m.invoke(null, q); if (!y[1].isEmpty()) j = j.replace("\"use_tolls\":0.6,", y[1]); List<Route> r = ValhallaRouter.parse(Confronto.chiedi(1, ValhallaRouter.server + "/route", j, 1050), RouteRequest.Mode.AUTO); for (int i = 0; i < r.size(); i++) { double S = 0, F = 0, A = 0; Route z = r.get(i); for (int k = 1; k < z.size(); k++) { double dt = z.time[k] - z.time[k - 1], g = z.cum[k] - z.cum[k - 1]; if ((z.flags[k] & Route.AUTOSTRADA) != 0) A += dt; else if (g > dt * 15) F += dt; else S += dt; } System.out.printf(Locale.US, "#VAL;%s;%s;%s;%d;%.3f;%.3f;%.1f;%.0f;%.0f;%.0f;%.0f%n", y[0], x[0], x[1], i, t.overlap(z), u.overlap(z), z.meters / 1000, z.seconds, S, F, A); } }
      } catch (Exception e) { System.out.println("#NO " + x[0] + " " + String.valueOf(e.getMessage()).split("\n")[0]); } }
  }
  public static void main(String[] a) throws Exception {
    Confronto.chiave = System.getenv("CHIAVE"); Confronto.mem = Paths.get(a[1]); File seg = new File(a[0]); boolean misura = a.length > 2 && a[2].equals("pezzi"), perdite = a.length > 2 && a[2].equals("perdite");
    if (a.length > 2 && a[2].equals("valhalla")) { valhalla(); return; }
    List<String[]> punti = new ArrayList<>(); for (String l : Files.readAllLines(Paths.get("tools/prova/confronto/punti.csv"))) punti.add(l.split(";"));
    File[] var = new File("tools/prova/confronto/varianti").listFiles(File::isDirectory); if (var == null) var = new File[0]; Arrays.sort(var); List<File> prof = new ArrayList<>(); prof.add(new File("app/src/main/assets/brouter")); prof.addAll(Arrays.asList(var));
    int cp = Runtime.getRuntime().availableProcessors(); long t0 = System.currentTimeMillis();
    for (File d : prof) { String nome = d.getName(); ExecutorService ex = Executors.newFixedThreadPool(cp, r -> new Thread(null, r, "x", 1 << 23)); List<Future<Object[]>> f = new ArrayList<>();
      if (!new File(d, "lookups.dat").exists()) Files.copy(Paths.get("app/src/main/assets/brouter/lookups.dat"), new File(d, "lookups.dat").toPath());
      for (String[] x : punti) f.add(ex.submit(() -> { PercorsoOffline p = new PercorsoOffline(seg, d, q(x), 0, 128); Route r = p.calcola(); double[] c = {q(x).fromLat, q(x).fromLon, q(x).toLat, q(x).toLon}; Confronto.Rif l, u; synchronized (Esame.class) { l = Confronto.tomtom(c, "&traffic=false"); try { u = Confronto.tomtom(c, "&traffic=true&departAt=" + Confronto.PUNTA); } catch (Exception e) { u = l; } } return new Object[]{p, r, l.r.overlap(r), u.r.overlap(r)}; }));
      double sl = 0, su = 0; int n = 0; for (int i = 0; i < f.size(); i++) try { Object[] o = f.get(i).get(); Route r = (Route) o[1]; n++; sl += (Double) o[2]; su += (Double) o[3]; System.out.printf(Locale.US, "#VAR;%s;%s;%s;%.3f;%.3f;%.3f;%.0f%n", nome, punti.get(i)[0], punti.get(i)[1], (Double) o[2], (Double) o[3], r.meters / 1000, r.seconds); if (perdite) { Confronto.Rif w = null; try { w = Confronto.rifai(r); } catch (Exception e) { /* strada che TomTom non riconosce */ } if (w != null) System.out.printf(Locale.US, "#PERD;%s;%s;%s;%.0f;%.0f;%.0f;%s%n", nome, punti.get(i)[0], punti.get(i)[1], w.libero, w.scelto, r.seconds, fasce(r)); } if (misura && d == prof.get(0)) pezzi(punti.get(i)[0], (PercorsoOffline) o[0], r); } catch (Exception e) { System.out.println("#ERR " + nome + " " + punti.get(i)[0] + ": " + e.getMessage()); }
      ex.shutdown(); System.out.printf(Locale.US, "#MEDIA;%s;%d;%.4f;%.4f;%d s%n", nome, n, sl / n, su / n, (System.currentTimeMillis() - t0) / 1000);
    }
    System.out.println("#FINE richieste TomTom " + Confronto.chieste);
  }
}
