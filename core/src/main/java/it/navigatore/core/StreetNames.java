package it.navigatore.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Nomi delle vie letti dalle mappe offline (schema OpenMapTiles). */
public final class StreetNames {
  private final List<PmTiles> maps;
  private final Map<Long, List<Road>> cache = new LinkedHashMap<Long, List<Road>>(16, .75f, true) {
    @Override protected boolean removeEldestEntry(Map.Entry<Long, List<Road>> e) { return size() > 48; }
  };

  public static final class Road { public String name = "", ref = ""; double[] pts; }

  public StreetNames(List<PmTiles> maps) { this.maps = maps; }

  /** Dà un nome alla strada imboccata dopo ogni manovra. */
  public void apply(Route r) {
    for (int k = 0; k < r.maneuvers.size(); k++) {
      Maneuver m = r.maneuvers.get(k);
      if (m.type == Maneuver.Type.ARRIVO || !m.streetLabel().isEmpty()) continue;
      double end = k + 1 < r.maneuvers.size() ? r.maneuvers.get(k + 1).at : r.meters;
      double skip = m.type == Maneuver.Type.ROTATORIA ? 60 : 25;
      double[] p = pointAt(r, Math.min(m.at + skip, (m.at + end) / 2));
      Road w = near(p[0], p[1], p[2]);
      if (w != null) { m.street = w.name; m.ref = w.ref; }
    }
    // indicazioni inutili: si resta sulla stessa strada
    for (int k = r.maneuvers.size() - 2; k > 0; k--) {
      Maneuver m = r.maneuvers.get(k), p = r.maneuvers.get(k - 1);
      boolean soft = m.type == Maneuver.Type.LEGG_DX || m.type == Maneuver.Type.LEGG_SX || m.type == Maneuver.Type.TIENI_DX || m.type == Maneuver.Type.TIENI_SX || m.type == Maneuver.Type.DRITTO;
      if (soft && !m.streetLabel().isEmpty() && m.streetLabel().equals(p.streetLabel())) r.maneuvers.remove(k);
    }
    r.summarize();
    main(r);
  }

  /** Strada principale del percorso, letta in punti a distanza regolare. */
  private void main(Route r) {
    int n = 40;
    Map<String, Integer> c = new LinkedHashMap<>(); Map<String, String> refs = new HashMap<>();
    for (int i = 0; i < n; i++) {
      double[] p = pointAt(r, r.meters * (i + 0.5) / n);
      Road w = near(p[0], p[1], p[2]);
      if (w == null) continue;
      String k = w.ref.isEmpty() ? w.name : w.ref;
      c.merge(k, 1, Integer::sum);
      if (!w.ref.isEmpty()) refs.put(k, w.ref);
    }
    int best = 0;
    for (Map.Entry<String, Integer> e : c.entrySet()) if (e.getValue() > best) { best = e.getValue(); r.via = e.getKey(); r.ref = refs.getOrDefault(e.getKey(), ""); }
  }

  /** Punto a una certa distanza dall'inizio: {lat, lon, direzione}. */
  public static double[] pointAt(Route r, double at) {
    int i = 1;
    while (i < r.size() - 1 && r.cum[i] < at) i++;
    double d = r.cum[i] - r.cum[i - 1], t = d <= 0 ? 0 : Math.max(0, Math.min(1, (at - r.cum[i - 1]) / d));
    return new double[]{r.lat[i - 1] + (r.lat[i] - r.lat[i - 1]) * t, r.lon[i - 1] + (r.lon[i] - r.lon[i - 1]) * t,
      Geo.bearing(r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i])};
  }

  /** Via più vicina con direzione compatibile, entro 18 metri. */
  public Road near(double lat, double lon, double bearing) {
    int z = 14;
    double n = 1 << z, fx = (lon + 180) / 360 * n, la = Math.toRadians(lat);
    double fy = (1 - Math.log(Math.tan(la) + 1 / Math.cos(la)) / Math.PI) / 2 * n;
    Road best = null; double bd = 18;
    for (Road w : tile(z, (int) fx, (int) fy)) {
      for (int i = 2; i < w.pts.length; i += 2) {
        if (Double.isNaN(w.pts[i]) || Double.isNaN(w.pts[i - 2])) continue;
        double d = Geo.project(lat, lon, w.pts[i - 1], w.pts[i - 2], w.pts[i + 1], w.pts[i])[1];
        if (d > bd + 6) continue;
        double a = Math.abs(Geo.angle(bearing, Geo.bearing(w.pts[i - 1], w.pts[i - 2], w.pts[i + 1], w.pts[i])));
        if (a > 90) a = 180 - a;
        d += a / 6; // penalizza le vie trasversali
        if (d < bd) { bd = d; best = w; }
      }
    }
    return best;
  }

  private synchronized List<Road> tile(int z, int x, int y) {
    long k = ((long) x << 32) | y;
    List<Road> l = cache.get(k);
    if (l != null) return l;
    l = new ArrayList<>();
    for (PmTiles m : maps) try {
      byte[] b = m.tile(z, x, y);
      if (b != null) l.addAll(decode(b, z, x, y));
    } catch (IOException | RuntimeException ignored) { /* mappa danneggiata o assente */ }
    cache.put(k, l);
    return l;
  }

  static List<Road> decode(byte[] b, int z, int x, int y) {
    int[] p = {0};
    while (p[0] < b.length) {
      long tag = PmTiles.varint(b, p);
      if (tag >> 3 == 3 && (tag & 7) == 2) {
        int len = (int) PmTiles.varint(b, p), end = p[0] + len;
        List<Road> r = layer(b, p[0], end, z, x, y);
        if (r != null) return r;
        p[0] = end;
      } else skip(b, p, (int) (tag & 7));
    }
    return new ArrayList<>();
  }

  private static void skip(byte[] b, int[] p, int wire) {
    if (wire == 0) PmTiles.varint(b, p);
    else if (wire == 1) p[0] += 8;
    else if (wire == 2) { int l = (int) PmTiles.varint(b, p); p[0] += l; }
    else p[0] += 4;
  }

  private static String str(byte[] b, int o, int l) { return new String(b, o, l, java.nio.charset.StandardCharsets.UTF_8); }

  private static List<Road> layer(byte[] b, int from, int to, int z, int x, int y) {
    int[] p = {from};
    String name = ""; int extent = 4096;
    List<int[]> feats = new ArrayList<>(); List<String> keys = new ArrayList<>(), vals = new ArrayList<>();
    while (p[0] < to) {
      long tag = PmTiles.varint(b, p); int f = (int) (tag >> 3), w = (int) (tag & 7);
      if (w == 2) {
        int l = (int) PmTiles.varint(b, p), o = p[0]; p[0] += l;
        if (f == 1) { name = str(b, o, l); if (!name.equals("transportation_name")) return null; }
        else if (f == 2) feats.add(new int[]{o, o + l});
        else if (f == 3) keys.add(str(b, o, l));
        else if (f == 4) {
          int[] q = {o}; String v = null;
          while (q[0] < o + l) { long t = PmTiles.varint(b, q); if (t >> 3 == 1) { int n = (int) PmTiles.varint(b, q); v = str(b, q[0], n); q[0] += n; } else skip(b, q, (int) (t & 7)); }
          vals.add(v);
        }
      } else if (f == 5) extent = (int) PmTiles.varint(b, p);
      else skip(b, p, w);
    }
    if (!name.equals("transportation_name")) return null;
    List<Road> out = new ArrayList<>();
    double n = 1 << z;
    for (int[] ft : feats) {
      Map<String, String> a = new HashMap<>(); double[] g = null;
      p[0] = ft[0];
      while (p[0] < ft[1]) {
        long tag = PmTiles.varint(b, p); int f = (int) (tag >> 3), w = (int) (tag & 7);
        if (w != 2) { skip(b, p, w); continue; }
        int l = (int) PmTiles.varint(b, p), end = p[0] + l;
        if (f == 2) while (p[0] < end) { int k = (int) PmTiles.varint(b, p), v = (int) PmTiles.varint(b, p); if (k < keys.size() && v < vals.size() && vals.get(v) != null) a.put(keys.get(k), vals.get(v)); }
        else if (f == 4) {
          double[] t = new double[2 * l + 4]; int c = 0; long cx = 0, cy = 0;
          while (p[0] < end) {
            int cmd = (int) PmTiles.varint(b, p), id = cmd & 7, cnt = cmd >> 3;
            if (id == 7) continue;
            for (int i = 0; i < cnt; i++) {
              long dx = PmTiles.varint(b, p), dy = PmTiles.varint(b, p);
              cx += (dx >> 1) ^ -(dx & 1); cy += (dy >> 1) ^ -(dy & 1);
              if (id == 1 && c > 0) { t[c++] = Double.NaN; t[c++] = Double.NaN; }
              if (c + 4 > t.length) t = java.util.Arrays.copyOf(t, t.length * 2);
              t[c++] = (x + (double) cx / extent) / n * 360 - 180;
              t[c++] = Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * (y + (double) cy / extent) / n))));
            }
          }
          g = java.util.Arrays.copyOf(t, c);
        }
        p[0] = end;
      }
      if (g == null || g.length < 4) continue;
      Road r = new Road();
      r.name = a.getOrDefault("name", ""); r.ref = a.getOrDefault("ref", "");
      int semi = r.ref.indexOf(';'); if (semi > 0) r.ref = r.ref.substring(0, semi);
      if (!r.ref.isEmpty() && !ValhallaRouter.isRef(r.ref)) r.ref = ""; // sigle di binari e banchine
      r.pts = g;
      if (!r.name.isEmpty() || !r.ref.isEmpty()) out.add(r);
    }
    return out;
  }
}
