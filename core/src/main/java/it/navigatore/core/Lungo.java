package it.navigatore.core;

import java.util.ArrayList;
import java.util.List;

/** Trova quello che c'è lungo un percorso: autovelox, aree di servizio, segnalazioni. */
public final class Lungo {
  public static final class Punto {
    /** Metri dall'inizio del percorso. */
    public double at; public int indice; public double lato;
  }
  private Lungo() {}

  /**
   * Punti a meno di {@code largo} metri dal percorso, in ordine di marcia.
   * @param destra true per tenere solo quelli sul lato destro o quasi sulla strada: le aree di servizio dall'altra parte non si raggiungono
   */
  public static List<Punto> cerca(Route r, double[][] p, double largo, boolean destra, boolean soloAutostrada) {
    List<Punto> out = new ArrayList<>(); int n = r.size(); if (n < 2) return out;
    // griglia di celle da circa un chilometro e mezzo, per non confrontare tutto con tutto
    double q = 0.015; java.util.HashMap<Long, List<Integer>> g = new java.util.HashMap<>();
    for (int i = 0; i < p.length; i++) g.computeIfAbsent(chiave(p[i][0], p[i][1], q, 0, 0), k -> new ArrayList<>()).add(i);
    double[] meglio = new double[p.length], at = new double[p.length], lato = new double[p.length]; java.util.Arrays.fill(meglio, 1e9);
    for (int i = 1; i < n; i++) {
      if (soloAutostrada && (r.flags[i] & Route.AUTOSTRADA) == 0) continue;
      double lung = r.cum[i] - r.cum[i - 1]; int passi = Math.max(1, (int) Math.ceil(lung / 900)); java.util.HashSet<Integer> visti = new java.util.HashSet<>();
      for (int s = 0; s <= passi; s++) {
        double la = r.lat[i - 1] + (r.lat[i] - r.lat[i - 1]) * s / passi, lo = r.lon[i - 1] + (r.lon[i] - r.lon[i - 1]) * s / passi;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { List<Integer> l = g.get(chiave(la, lo, q, a, b)); if (l != null) visti.addAll(l); }
      }
      for (int k : visti) {
        double[] d = Geo.project(p[k][0], p[k][1], r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]);
        if (d[1] >= largo || d[1] >= meglio[k]) continue;
        double c = Math.cos(Math.toRadians(p[k][0])), dx = (r.lon[i] - r.lon[i - 1]) * c, dy = r.lat[i] - r.lat[i - 1], px = (p[k][1] - r.lon[i - 1]) * c, py = p[k][0] - r.lat[i - 1];
        meglio[k] = d[1]; at[k] = r.cum[i - 1] + d[0] * lung; lato[k] = (dy * px - dx * py >= 0 ? 1 : -1) * d[1]; // positivo a destra
      }
    }
    for (int k = 0; k < p.length; k++) if (meglio[k] < 1e9 && (!destra || lato[k] > -25)) { Punto x = new Punto(); x.at = at[k]; x.indice = k; x.lato = lato[k]; out.add(x); }
    out.sort((a, b) -> Double.compare(a.at, b.at));
    return out;
  }
  private static long chiave(double la, double lo, double q, int a, int b) { return ((long) Math.floor(la / q) + a) * 1000003L + (long) Math.floor(lo / q) + b; }
}
