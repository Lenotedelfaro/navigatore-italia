package it.navigatore.core;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import btools.router.PercorsoOffline;

/** Calcolo sul telefono: ogni alternativa gira su un core diverso del processore. */
public final class OfflineRouter {
  private final File segments, profiles;
  private final int memoryMb;
  private final List<PercorsoOffline> running = new ArrayList<>();

  public OfflineRouter(File segments, File profiles, int memoryMb) {
    this.segments = segments; this.profiles = profiles; this.memoryMb = memoryMb;
  }

  /** Nome del file stradale che contiene il punto, per esempio E10_N40.rd5. */
  public static String segment(double lat, double lon) {
    int x = (int) Math.floor(lon / 5) * 5, y = (int) Math.floor(lat / 5) * 5;
    return (x < 0 ? "W" + -x : "E" + x) + "_" + (y < 0 ? "S" + -y : "N" + y) + ".rd5";
  }

  public boolean covers(double lat, double lon) { return new File(segments, segment(lat, lon)).length() > 0; }

  public void cancel() {
    synchronized (running) { for (PercorsoOffline p : running) p.annulla(); }
  }

  public List<Route> route(RouteRequest q) throws Exception {
    if (q.mode == RouteRequest.Mode.PIEDI || q.suStrada) return calcola(q);
    // partenza o arrivo in un centro storico chiuso, in un cortile, sul molo di un porto: si usa la strada aperta più vicina
    RouteRequest c = q.copy(); boolean noto = false; double[] p = null, a = null;
    try {
      p = PercorsoOffline.collegato(segments, profiles, q, q.fromLat, q.fromLon, false, Math.min(96, memoryMb));
      a = PercorsoOffline.collegato(segments, profiles, q, q.toLat, q.toLon, true, Math.min(96, memoryMb));
      noto = p != null && a != null;
    } catch (RuntimeException e) { if (String.valueOf(e.getMessage()).contains("position not mapped")) throw new Exception(message(e), e); /* altrimenti si prova con i punti così come sono */ }
    if (p != null && Geo.dist(p[0], p[1], q.fromLat, q.fromLon) > 25) { c.fromLat = p[0]; c.fromLon = p[1]; if (Geo.dist(p[0], p[1], q.fromLat, q.fromLon) > 60) c.heading = -1; }
    if (a != null && Geo.dist(a[0], a[1], q.toLat, q.toLon) > 25) { c.toLat = a[0]; c.toLon = a[1]; }
    try { return calcola(noto ? c : q); }
    catch (Exception e) { if (!noto || String.valueOf(e.getMessage()).contains("annullato")) throw e; return calcola(q); }
  }

  private List<Route> calcola(RouteRequest q) throws Exception {
    int n = Math.max(1, Math.min(3, q.alternatives + 1));
    int cores = Math.max(1, Math.min(n, Runtime.getRuntime().availableProcessors() - 1));
    ExecutorService ex = Executors.newFixedThreadPool(cores, r -> new Thread(null, r, "percorso", 1 << 22));
    List<Route> out = new ArrayList<>();
    Exception first = null;
    List<PercorsoOffline> miei = new ArrayList<>(); // durante la guida possono correre due calcoli insieme: ognuno ferma solo i suoi
    try {
      List<Future<Route>> fs = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        PercorsoOffline p = new PercorsoOffline(segments, profiles, q, i, Math.max(48, memoryMb / cores));
        miei.add(p); synchronized (running) { running.add(p); }
        fs.add(ex.submit(p::calcola));
      }
      long t0 = System.nanoTime(), limit = 0;
      for (int i = 0; i < n; i++) try {
        // trovato il percorso migliore, le alternative hanno ancora poco tempo
        Route r = i == 0 ? fs.get(0).get() : fs.get(i).get(Math.max(1, limit - (System.nanoTime() - t0) / 1000000), java.util.concurrent.TimeUnit.MILLISECONDS);
        if (i == 0) limit = (System.nanoTime() - t0) / 1000000 * 17 / 10 + 1500;
        boolean dup = false;
        for (Route o : out) if (r.overlap(o) > 0.9 && Math.abs(r.meters - o.meters) < 0.05 * o.meters) dup = true;
        if (!dup && i > 0 && q.mode != RouteRequest.Mode.PIEDI) { // un'alternativa deve valere la pena
          double k = out.get(0).toll && !r.toll ? 2.3 : 1.6;
          if (r.seconds > out.get(0).seconds * k + 240) dup = true;
        }
        if (!dup) out.add(r);
        if (i == 0 && n > 1 && q.prima != null) q.prima.accept(r); // il migliore si mostra subito, le alternative arrivano dopo
      } catch (java.util.concurrent.TimeoutException e) {
        break;
      } catch (java.util.concurrent.ExecutionException e) {
        if (i == 0) first = new Exception(message(e.getCause()), e.getCause());
      }
    } finally {
      for (PercorsoOffline p : miei) p.annulla();
      ex.shutdownNow();
      synchronized (running) { running.removeAll(miei); }
    }
    if (out.isEmpty()) throw first != null ? first : new Exception("Percorso non trovato");
    return out;
  }

  static String message(Throwable t) {
    String m = t == null ? "" : String.valueOf(t.getMessage());
    if (m.contains("datafile") && m.contains("not found")) return "Per questa zona mancano le strade offline: scaricale da Mappe offline.";
    if (m.contains("position not mapped")) return "Il punto scelto è lontano da una strada percorribile.";
    if (m.contains("target island") || m.contains("no track found")) return "Con queste opzioni non esiste un percorso. Prova a togliere qualche divieto.";
    if (m.contains("terminated") || m.contains("killed")) return "Calcolo annullato";
    return "Calcolo offline non riuscito: " + m;
  }
}
