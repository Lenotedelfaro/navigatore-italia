package it.navigatore.core;

import java.util.ArrayList;
import java.util.List;

/** Tiene la traccia del viaggio in corso: comincia quando ci si muove e finisce all'arrivo o dopo una sosta lunga. */
public final class Registro {
  /** Sotto il chilometro non è un viaggio da ricordare. */
  public static final double MINIMO = 1000;
  public static final class Traccia {
    public String modo = "auto";
    /** Secondi dal 1970. */
    public long inizio, fine;
    /** Metri, secondi in movimento, metri al secondo. */
    public double metri, secondi, massima;
    public final List<double[]> punti = new ArrayList<>();
  }
  public Traccia ora;

  private static long pausa(String modo) { return modo.equals("piedi") ? 600 : 300; }
  /** Vero se la sosta dura da troppo: il viaggio va chiuso. */
  public boolean scaduto(long t) { return ora != null && t - ora.fine > pausa(ora.modo); }

  /** Un tratto percorso. Restituisce il viaggio di prima, se con questo tratto ne comincia un altro. */
  public Traccia passo(double lat, double lon, double metri, double secondi, double velocita, long t, String modo) {
    Traccia prima = null; if (ora != null && (scaduto(t) || !ora.modo.equals(modo))) prima = chiudi();
    if (ora == null) { ora = new Traccia(); ora.modo = modo; ora.inizio = t - Math.round(secondi); }
    ora.fine = t; ora.metri += metri; ora.secondi += secondi;
    // una velocità letta male non deve diventare il record del viaggio: conta solo se regge anche con lo spostamento
    if (velocita > ora.massima && (secondi <= 0 || velocita < metri / secondi * 1.25 + 3)) ora.massima = velocita;
    double[] u = ora.punti.isEmpty() ? null : ora.punti.get(ora.punti.size() - 1);
    if (u == null || Geo.dist(u[0], u[1], lat, lon) > 12) ora.punti.add(new double[]{lat, lon});
    if (ora.punti.size() > 6000) { List<double[]> s = semplifica(ora.punti, 2000); ora.punti.clear(); ora.punti.addAll(s); }
    return prima;
  }

  /** Chiude il viaggio; null se era troppo corto. */
  public Traccia chiudi() { Traccia t = ora; ora = null; return t == null || t.metri < MINIMO || t.punti.size() < 2 ? null : t; }

  /** Riduce i punti tenendo la forma della strada. */
  public static List<double[]> semplifica(List<double[]> p, int max) {
    List<double[]> o = p; for (double e = 4; ; e *= 1.6) { o = dritti(p, e); if (o.size() <= max) return o; }
  }
  private static List<double[]> dritti(List<double[]> p, double e) {
    int n = p.size(); if (n < 3) return p; boolean[] tieni = new boolean[n]; tieni[0] = tieni[n - 1] = true; java.util.ArrayDeque<int[]> pila = new java.util.ArrayDeque<>(); pila.push(new int[]{0, n - 1});
    while (!pila.isEmpty()) { int[] s = pila.pop(); double m = e; int k = -1; double[] a = p.get(s[0]), b = p.get(s[1]);
      for (int i = s[0] + 1; i < s[1]; i++) { double d = Geo.project(p.get(i)[0], p.get(i)[1], a[0], a[1], b[0], b[1])[1]; if (d > m) { m = d; k = i; } }
      if (k > 0) { tieni[k] = true; pila.push(new int[]{s[0], k}); pila.push(new int[]{k, s[1]}); } }
    List<double[]> o = new ArrayList<>(); for (int i = 0; i < n; i++) if (tieni[i]) o.add(p.get(i)); return o;
  }
  /** Percorso compresso in testo, al centomillesimo di grado. */
  public static String comprimi(List<double[]> p) {
    StringBuilder s = new StringBuilder(); long la = 0, lo = 0;
    for (double[] q : p) { long a = Math.round(q[0] * 1e5), b = Math.round(q[1] * 1e5); scrivi(s, a - la); scrivi(s, b - lo); la = a; lo = b; }
    return s.toString();
  }
  private static void scrivi(StringBuilder s, long x) { long v = x < 0 ? ~(x << 1) : x << 1; while (v >= 32) { s.append((char) ((32 | (v & 31)) + 63)); v >>= 5; } s.append((char) (v + 63)); }
}
