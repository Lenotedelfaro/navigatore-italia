package it.navigatore.core;

import java.util.ArrayList;
import java.util.List;

/** Geometria di base su coordinate WGS84. */
public final class Geo {
  private Geo() {}
  public static final double R = 6371008.8;

  public static double dist(double la1, double lo1, double la2, double lo2) {
    double k = Math.PI / 180, x = (lo2 - lo1) * k * Math.cos((la1 + la2) / 2 * k), y = (la2 - la1) * k;
    if (Math.abs(la2 - la1) + Math.abs(lo2 - lo1) < 0.5) return Math.sqrt(x * x + y * y) * R;
    double a = Math.pow(Math.sin(y / 2), 2) + Math.cos(la1 * k) * Math.cos(la2 * k) * Math.pow(Math.sin((lo2 - lo1) * k / 2), 2);
    return 2 * R * Math.asin(Math.min(1, Math.sqrt(a)));
  }

  public static double bearing(double la1, double lo1, double la2, double lo2) {
    double k = Math.PI / 180, dl = (lo2 - lo1) * k;
    double y = Math.sin(dl) * Math.cos(la2 * k);
    double x = Math.cos(la1 * k) * Math.sin(la2 * k) - Math.sin(la1 * k) * Math.cos(la2 * k) * Math.cos(dl);
    return (Math.atan2(y, x) / k + 360) % 360;
  }

  /** Differenza con segno fra due direzioni, fra -180 e 180. */
  public static double angle(double from, double to) {
    double d = (to - from) % 360;
    if (d > 180) d -= 360;
    if (d < -180) d += 360;
    return d;
  }

  /** Proiezione di p sul segmento ab: {t fra 0 e 1, distanza in metri}. */
  public static double[] project(double pla, double plo, double ala, double alo, double bla, double blo) {
    double c = Math.cos(pla * Math.PI / 180), m = Math.PI / 180 * R;
    double bx = (blo - alo) * c * m, by = (bla - ala) * m, px = (plo - alo) * c * m, py = (pla - ala) * m;
    double l = bx * bx + by * by, t = l == 0 ? 0 : Math.max(0, Math.min(1, (px * bx + py * by) / l));
    return new double[]{t, Math.hypot(px - t * bx, py - t * by)};
  }

  /** Decodifica una polyline: restituisce coppie {lat, lon}. */
  public static List<double[]> decode(String s, double precision) {
    List<double[]> out = new ArrayList<>();
    int i = 0; long la = 0, lo = 0;
    while (i < s.length()) {
      long[] v = new long[2];
      for (int k = 0; k < 2; k++) {
        long r = 0; int sh = 0, b;
        do { b = s.charAt(i++) - 63; r |= (long) (b & 31) << sh; sh += 5; } while (b >= 32);
        v[k] = (r & 1) != 0 ? ~(r >> 1) : r >> 1;
      }
      la += v[0]; lo += v[1];
      out.add(new double[]{la / precision, lo / precision});
    }
    return out;
  }

  /** Valore di [v] a [at] metri dall'inizio, dove [cum] sono i metri di ogni punto. */
  public static double lungo(double[] cum, double[] v, double at) {
    int a = 0, b = cum.length - 1; while (a < b) { int m = (a + b + 1) >> 1; if (cum[m] <= at) a = m; else b = m - 1; }
    if (a + 1 >= cum.length) return v[a]; double q = cum[a + 1] - cum[a], t = q > 0 ? Math.max(0, Math.min(1, (at - cum[a]) / q)) : 0; return v[a] + (v[a + 1] - v[a]) * t;
  }

  /** Punto dentro un poligono dato come {lon, lat, lon, lat, ...}. */
  public static boolean inside(double lat, double lon, double[] poly) {
    boolean in = false; int n = poly.length / 2;
    for (int i = 0, j = n - 1; i < n; j = i++) {
      double xi = poly[2 * i], yi = poly[2 * i + 1], xj = poly[2 * j], yj = poly[2 * j + 1];
      if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) in = !in;
    }
    return in;
  }
}
