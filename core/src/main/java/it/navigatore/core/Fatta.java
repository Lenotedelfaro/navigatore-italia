package it.navigatore.core;

import java.util.ArrayList;
import java.util.List;

/** La strada già percorsa in questo viaggio, da disegnare di un altro colore. Resta anche dopo un ricalcolo. */
public final class Fatta {
  private static final double PEZZO = 800;
  /** Tratti chiusi, separati da null. */
  private final List<double[]> chiusi = new ArrayList<>();
  private Route r; private double da, prima, ultimo; private boolean libera;
  /** Cambia quando si allunga la parte chiusa. */
  public int versione;

  public synchronized void azzera() { chiusi.clear(); r = null; da = prima = ultimo = 0; libera = false; versione++; }

  /** Posizione sicura lungo il percorso. */
  public synchronized void lungo(Route nuovo, double at) {
    if (nuovo != r || libera) {
      if (nuovo != r) chiudi();
      double inizio = nuovo != r && at < 40 ? 0 : at;
      r = nuovo; libera = false; da = prima = inizio; ultimo = inizio; 
      double[] u = chiusi.isEmpty() ? null : chiusi.get(chiusi.size() - 1), v = StreetNames.pointAt(r, inizio);
      if (u != null && Geo.dist(u[0], u[1], v[0], v[1]) < 150) chiusi.add(v);
      versione++;
    }
    ultimo = Math.max(ultimo, at);
    // il pezzo recente si ridisegna spesso, quindi resta corto; i due pezzi si sovrappongono così non si vede il cambio
    if (ultimo - da > PEZZO) { double fin = ultimo - 60; pezzo(da, fin); prima = da; da = fin; versione++; }
  }

  /** Posizione fuori dal percorso: si segue il segnale del GPS. */
  public synchronized void fuori(double la, double lo) {
    if (r != null && !libera) chiudi();
    libera = true;
    double[] u = chiusi.isEmpty() ? null : chiusi.get(chiusi.size() - 1);
    if (u == null || Geo.dist(u[0], u[1], la, lo) > 6) { chiusi.add(new double[]{la, lo}); versione++; }
  }

  private void chiudi() { if (r != null && !libera && ultimo > da) pezzo(da, ultimo); da = prima = ultimo; }

  private void pezzo(double a, double b) {
    List<double[]> l = tratto(r, a, b), s = new ArrayList<>(); if (l.size() < 2) return;
    snellisci(l, 0, l.size() - 1, 1.0, s); s.add(l.get(l.size() - 1));
    double[] u = chiusi.isEmpty() ? null : chiusi.get(chiusi.size() - 1);
    if (u != null && Geo.dist(u[0], u[1], s.get(0)[0], s.get(0)[1]) > 150) chiusi.add(null); // due viaggi lontani non si uniscono con una riga dritta
    chiusi.addAll(s);
  }

  private static void snellisci(List<double[]> l, int a, int b, double tol, List<double[]> out) {
    double m = 0; int k = -1; double[] p = l.get(a), q = l.get(b);
    for (int i = a + 1; i < b; i++) { double d = Geo.project(l.get(i)[0], l.get(i)[1], p[0], p[1], q[0], q[1])[1]; if (d > m) { m = d; k = i; } }
    if (m > tol) { snellisci(l, a, k, tol, out); snellisci(l, k, b, tol, out); } else out.add(p);
  }

  /** I punti del percorso fra due distanze, estremi compresi. */
  static List<double[]> tratto(Route r, double a, double b) {
    List<double[]> o = new ArrayList<>(); if (b <= a) return o;
    double[] p = StreetNames.pointAt(r, a); o.add(new double[]{p[0], p[1]});
    int lo = 0, hi = r.size() - 1; while (lo < hi) { int m = (lo + hi) >>> 1; if (r.cum[m] <= a) lo = m + 1; else hi = m; }
    for (int i = lo; i < r.size() && r.cum[i] < b; i++) if (r.cum[i] > a) o.add(new double[]{r.lat[i], r.lon[i]});
    p = StreetNames.pointAt(r, b); o.add(new double[]{p[0], p[1]}); return o;
  }

  /** La parte chiusa, in GeoJSON. */
  public synchronized String chiusa() {
    List<List<double[]>> l = new ArrayList<>(); List<double[]> c = new ArrayList<>();
    for (double[] p : chiusi) if (p == null) { l.add(c); c = new ArrayList<>(); } else c.add(p);
    l.add(c); return geo(l);
  }

  /** La parte recente fino al punto in cui è disegnato il veicolo, più qualche metro che farà prima del prossimo disegno, in GeoJSON. */
  public synchronized String recente(double la, double lo, double avanti) {
    List<List<double[]>> l = new ArrayList<>();
    if (libera && !chiusi.isEmpty()) { double[] u = chiusi.get(chiusi.size() - 1); List<double[]> c = new ArrayList<>(); c.add(u); c.add(new double[]{la, lo}); l.add(c); }
    else if (r != null) l.add(tratto(r, prima, Math.max(prima, Math.min(r.meters, fino(la, lo) + avanti))));
    return geo(l);
  }

  private double fino(double la, double lo) {
    double d = 1e9, at = ultimo; int i = 1; while (i < r.size() - 1 && r.cum[i] < ultimo - 90) i++;
    for (; i < r.size() && r.cum[i - 1] < ultimo + 90; i++) { double[] p = Geo.project(la, lo, r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]); if (p[1] < d - 0.01) { d = p[1]; at = r.cum[i - 1] + (r.cum[i] - r.cum[i - 1]) * p[0]; } }
    return d < 40 ? at : ultimo;
  }

  private static String geo(List<List<double[]>> l) {
    StringBuilder b = new StringBuilder("{\"type\":\"FeatureCollection\",\"features\":["); boolean primo = true;
    for (List<double[]> c : l) { if (c.size() < 2) continue;
      b.append(primo ? "" : ",").append("{\"type\":\"Feature\",\"properties\":{},\"geometry\":{\"type\":\"LineString\",\"coordinates\":["); primo = false;
      for (int i = 0; i < c.size(); i++) b.append(i > 0 ? "," : "").append('[').append(Math.round(c.get(i)[1] * 1e6) / 1e6).append(',').append(Math.round(c.get(i)[0] * 1e6) / 1e6).append(']');
      b.append("]}}"); }
    return b.append("]}").toString();
  }
}
