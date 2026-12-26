package it.navigatore.core;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Scalinate, vie pedonali, strade chiuse ai motori e vicoli troppo stretti, da OpenStreetMap.
 * I percorsi con il traffico usano un'altra mappa, che a volte segna come strada una scalinata: qui si controlla.
 */
public final class Vietate {
  public static final int SCALE = 1, PEDONALE = 2, CHIUSA = 3, STRETTA = 4, SEGNALATA = 5;
  /** Si somma al tipo quando OpenStreetMap non lo sa: allora nessun motore la evita da solo. */
  public static final int NUOVA = 16;
  private static final double CELLA = 0.002;

  /** Un tratto che il percorso attraversa e non dovrebbe. */
  public static final class Tratto {
    public double lat, lon, daLat, daLon, aLat, aLon, metri, lungo; public int tipo; public boolean nuova;
    public String nome() { return tipo == SCALE ? "una scalinata" : tipo == PEDONALE ? "una via pedonale" : tipo == CHIUSA ? "una strada chiusa ai veicoli" : tipo == SEGNALATA ? "una strada segnalata come non percorribile" : "una strada molto stretta"; }
    /** Riquadro da evitare, attorno al centro: {sud, ovest, nord, est}. */
    public double[] riquadro() {
      return quadrato(Math.max(4, Math.min(12, metri / 4)));
    }
    /** Per i tratti segnalati si comincia da un'area piccola, che non copra l'incrocio lì accanto, e si allarga solo se non basta. */
    public double[] riquadro(int giro) { return nuova ? quadrato(new double[]{5, 8, 12, 16}[Math.min(3, giro)]) : riquadro(); }
    private double[] quadrato(double m) { double a = m / 111320, o = a / Math.cos(Math.toRadians(lat)); return new double[]{lat - a, lon - o, lat + a, lon + o}; }
    /** Lo stesso riquadro come poligono {lon, lat, ...}. */
    public double[] poligono(int giro) { double[] r = riquadro(giro); return new double[]{r[1], r[0], r[3], r[0], r[3], r[2], r[1], r[2], r[1], r[0]}; }
  }

  private final ByteBuffer b; private final int n;
  private final Map<Long, int[]> griglia = new HashMap<>();
  public final long quando;

  public Vietate(byte[] dati) {
    b = ByteBuffer.wrap(dati);
    if (dati.length < 12 || dati[0] != 'V' || dati[1] != 'I' || dati[2] != 'E' || dati[3] != '1') throw new IllegalArgumentException("Elenco delle strade chiuse non leggibile");
    n = b.getInt(4); quando = b.getInt(8);
    if (n < 0 || dati.length < 12 + n * 19) throw new IllegalArgumentException("Elenco delle strade chiuse incompleto");
    Map<Long, Integer> quanti = new HashMap<>();
    for (int i = 0; i < n; i++) quanti.merge(cella(la(i), lo(i)), 1, Integer::sum);
    for (int i = 0; i < n; i++) { long k = cella(la(i), lo(i)); int[] v = griglia.get(k); if (v == null) { v = new int[quanti.get(k) + 1]; griglia.put(k, v); } v[++v[0]] = i; }
  }

  /** Un elenco fatto dai tratti dati, per esempio quelli segnalati da chi guida: {lat, lon, daLat, daLon, aLat, aLon}. */
  public static Vietate di(List<double[]> tratti) {
    ByteBuffer o = ByteBuffer.allocate(12 + tratti.size() * 19); o.put(new byte[]{'V', 'I', 'E', '1'}).putInt(tratti.size()).putInt((int) (System.currentTimeMillis() / 1000));
    for (double[] t : tratti) {
      o.putInt((int) Math.round(t[0] * 1e5)).putInt((int) Math.round(t[1] * 1e5)); for (int i = 2; i < 6; i++) o.putShort((short) Math.round((t[i] - t[i % 2]) * 1e5));
      o.putShort((short) Math.round(Geo.dist(t[2], t[3], t[0], t[1]) + Geo.dist(t[0], t[1], t[4], t[5]))).put((byte) (SEGNALATA | NUOVA));
    }
    return new Vietate(o.array());
  }

  public int quante() { return n; }
  private double la(int i) { return b.getInt(12 + i * 19) / 1e5; }
  private double lo(int i) { return b.getInt(16 + i * 19) / 1e5; }
  private static long cella(double la, double lo) { return chiave((int) Math.floor(la / CELLA), (int) Math.floor(lo / CELLA)); }
  private static long chiave(int y, int x) { return (long) y << 32 ^ (x & 0xffffffffL); }

  /** I tratti chiusi che il percorso segue davvero, non quelli che incrocia o costeggia. */
  public List<Tratto> lungo(Route r, RouteRequest.Mode modo) {
    List<Tratto> out = new ArrayList<>();
    if (modo == RouteRequest.Mode.PIEDI || r.size() < 2) return out;
    Set<Integer> visti = new HashSet<>();
    for (int i = 1; i < r.size(); i++) {
      double d = r.cum[i] - r.cum[i - 1]; int passi = Math.max(1, (int) Math.ceil(d / 100));
      if (d > 3000) continue; // traghetti e tratti senza geometria
      for (int k = 0; k <= passi; k++) {
        double la = r.lat[i - 1] + (r.lat[i] - r.lat[i - 1]) * k / passi, lo = r.lon[i - 1] + (r.lon[i] - r.lon[i - 1]) * k / passi;
        int y = (int) Math.floor(la / CELLA), x = (int) Math.floor(lo / CELLA);
        for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
          int[] v = griglia.get(chiave(y + dy, x + dx)); if (v == null) continue;
          for (int j = 1; j <= v[0]; j++) if (Geo.dist(la, lo, la(v[j]), lo(v[j])) < 120 && visti.add(v[j])) { Tratto t = prova(r, i, v[j], modo); if (t != null) out.add(t); }
        }
      }
    }
    return out;
  }

  private Tratto prova(Route r, int i, int q, RouteRequest.Mode modo) {
    int p = 12 + q * 19; Tratto t = new Tratto(); t.tipo = b.get(p + 18) & 15; t.nuova = (b.get(p + 18) & NUOVA) != 0;
    if (t.tipo == STRETTA && modo == RouteRequest.Mode.MOTO) return null;
    t.lat = la(q); t.lon = lo(q); t.metri = b.getShort(p + 16) & 0xffff;
    t.daLat = t.lat + b.getShort(p + 8) / 1e5; t.daLon = t.lon + b.getShort(p + 10) / 1e5; t.aLat = t.lat + b.getShort(p + 12) / 1e5; t.aLon = t.lon + b.getShort(p + 14) / 1e5;
    double largo = 260 + t.metri; int a = i, z = i;
    while (a > 1 && r.cum[i] - r.cum[a - 1] < largo) a--;
    while (z < r.size() - 1 && r.cum[z] - r.cum[i] < largo) z++;
    double[] m = vicino(r, a, z, t.lat, t.lon); if (m[1] > 7) return null;
    double giro = t.metri * 1.3 + 15; int s = a, e = z;
    while (s < z && r.cum[s] < m[0] - giro) s++;
    while (e > s && r.cum[e - 1] > m[0] + giro) e--;
    double[] u = vicino(r, s, e, t.daLat, t.daLon), v = vicino(r, s, e, t.aLat, t.aLon);
    // il percorso deve passare per tutti e due i capi e nel mezzo, percorrendo circa la stessa distanza e nella stessa direzione
    if (u[1] > 9 || v[1] > 9 || u[1] + v[1] + m[1] > 17) return null;
    double corda = Geo.dist(t.daLat, t.daLon, t.aLat, t.aLon), fatto = Math.abs(v[0] - u[0]);
    if (fatto < 0.6 * corda || fatto > t.metri * 1.7 + 8 || (m[0] - u[0]) * (v[0] - m[0]) <= 0) return null;
    if (corda > 3) {
      double c = Math.abs(Geo.angle(Geo.bearing(t.daLat, t.daLon, t.aLat, t.aLon), m[2])); if (c > 90) c = 180 - c;
      if (c > (t.metri < 25 ? 28 : 50)) return null;
    }
    t.lungo = m[0];
    // partenza o arrivo dentro una zona pedonale: lì il percorso deve per forza finire
    if (t.tipo != SCALE && t.tipo != SEGNALATA && (m[0] < 150 || r.meters - m[0] < 150)) return null;
    return t;
  }

  /** {metri lungo il percorso, distanza, direzione} del punto più vicino fra i segmenti da a fino a z. */
  private static double[] vicino(Route r, int a, int z, double la, double lo) {
    double d = 1e9, at = 0, dir = 0;
    for (int i = Math.max(1, a); i <= z; i++) {
      double[] p = Geo.project(la, lo, r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]);
      if (p[1] < d) { d = p[1]; at = r.cum[i - 1] + (r.cum[i] - r.cum[i - 1]) * p[0]; dir = Geo.bearing(r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]); }
    }
    return new double[]{at, d, dir};
  }
}
