package it.navigatore.core;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Le velocità vere imparate dai viaggi. La zona è divisa in quadretti di circa 200 metri, con otto direzioni e dieci fasce orarie:
 * di ogni passaggio restano solo metri e secondi, mai la traccia.
 */
public final class Strade {
  /** Tutta Italia. */
  public static final double SUD = 35.3, NORD = 47.3, OVEST = 6.4, EST = 18.8;
  private static final double PLA = 0.002, PLO = 0.0027; private static final int COL = 4600;

  /** Una media: passaggi, metri e secondi. */
  public static final class Media { public int n; public double metri, secondi; public Media(int n, double m, double s) { this.n = n; metri = m; secondi = s; } }

  public static boolean dentro(double la, double lo) { return la >= SUD && la < NORD && lo >= OVEST && lo < EST; }
  public static int verso(double gradi) { return (int) Math.floor(((gradi + 22.5) % 360 + 360) % 360 / 45); }
  /** Numero del quadretto con la direzione, -1 fuori zona. */
  public static int cella(double la, double lo, double gradi) { return !dentro(la, lo) ? -1 : ((int) ((la - SUD) / PLA) * COL + (int) ((lo - OVEST) / PLO)) * 8 + verso(gradi); }
  /** Notte, mattina, giorno, sera, tarda sera; più cinque nei fine settimana e nelle feste. */
  public static int fascia(Calendar c) {
    int h = c.get(Calendar.HOUR_OF_DAY), w = c.get(Calendar.DAY_OF_WEEK);
    return (h < 6 ? 0 : h < 10 ? 1 : h < 16 ? 2 : h < 20 ? 3 : 4) + (w == Calendar.SATURDAY || w == Calendar.SUNDAY || Aperture.festa(c) ? 5 : 0);
  }
  /** Quadretto della prima versione, che copriva solo il Lazio, nella numerazione di oggi. */
  public static int daVecchia(int c) { int q = c / 8; return cella(40.7 + (q / 1000 + 0.5) * 0.002, 11.4 + (q % 1000 + 0.5) * 0.0027, c % 8 * 45); }
  public static long chiave(int cella, int fascia) { return cella * 16L + fascia; }

  // --- raccolta ---
  private final Map<Long, Media> viaggio = new HashMap<>();
  private int ora = -1, fas; private double metri, secondi, totale; private final List<double[]> tratti = new ArrayList<>();
  /** Un tratto di strada appena fatto in auto, con la guida attiva. */
  public void passo(double la, double lo, double gradi, double m, double s, Calendar c) {
    totale += m; int k = cella(la, lo, gradi);
    if (k != ora) { chiudi(); ora = k; fas = fascia(c); }
    metri += m; secondi += s;
  }
  private void chiudi() { // si tiene solo un attraversamento vero; una sosta lunga non è traffico
    if (ora >= 0 && metri >= 90 && secondi > 2 && secondi < 420 && metri / secondi < 55) tratti.add(new double[]{ora, fas, metri, secondi, totale});
    ora = -1; metri = secondi = 0;
  }
  /** Fine del viaggio: restituisce {quadretto, fascia, metri, secondi}. Partenza e arrivo si buttano, per non dire dove abiti. */
  public List<double[]> fine() {
    chiudi(); List<double[]> o = new ArrayList<>();
    for (double[] t : tratti) if (t[4] > 700 && t[4] < totale - 500) o.add(new double[]{t[0], t[1], Math.round(t[2]), Math.round(t[3])});
    tratti.clear(); totale = 0; return o;
  }

  // --- uso ---
  private volatile Map<Long, Media> mie = new HashMap<>(), comuni = new HashMap<>();
  public void mie(Map<Long, Media> m) { mie = m; }
  public void comuni(Map<Long, Media> m) { comuni = m; }

  private static double[] cerca(Map<Long, Media> m, int cella, int fascia) { // {passaggi pesati, metri al secondo}
    int base = cella / 8 * 8, v = cella % 8;
    for (int d : new int[]{0, 1, 7}) { // la strada può curvare al confine fra due direzioni
      int k = base + (v + d) % 8; Media x = m.get(chiave(k, fascia)); if (x != null && x.n > 0) return new double[]{x.n, x.metri / x.secondi};
      int n = 0; double me = 0, s = 0; int da = fascia / 5 * 5; for (int f = da; f < da + 5; f++) { Media y = f == fascia ? null : m.get(chiave(k, f)); if (y != null) { n += y.n; me += y.metri; s += y.secondi; } }
      if (n > 0) return new double[]{n * 0.35, me / s}; // altro orario: vale meno
    }
    return null;
  }
  /** Quota di metri su strade che si fanno spesso: proprie, oppure percorse da molti iscritti. */
  public double abituale(Route r) {
    Map<Long, Media> a = mie, b = comuni; if (a.isEmpty() && b.isEmpty() || r.size() < 2 || r.meters <= 0) return 0; double si = 0, tot = 0;
    for (double x = 60; x < r.meters; x += Math.max(150, r.meters / 400)) {
      double[] p = StreetNames.pointAt(r, x); int k = cella(p[0], p[1], p[2]); tot++; if (k < 0) continue; int base = k / 8 * 8, v = k % 8, mio = 0, loro = 0;
      for (int d : new int[]{0, 1, 7}) for (int f = 0; f < 10; f++) { long c = chiave(base + (v + d) % 8, f); Media y = a.get(c), z = b.get(c); if (y != null) mio += y.n; if (z != null) loro += z.n; }
      if (mio >= 3 || loro >= 12) si++;
    }
    return tot == 0 ? 0 : si / tot;
  }
  /** Corregge i tempi del percorso dove le strade sono conosciute. Restituisce la quota di metri conosciuti. */
  public double applica(Route r, Calendar c) {
    Map<Long, Media> a = mie, b = comuni; if (a.isEmpty() && b.isEmpty() || r.size() < 2 || r.meters <= 0) return 0;
    int f = fascia(c); double noti = 0, prima = r.time[0], t = prima;
    for (int i = 1; i < r.size(); i++) {
      double m = r.cum[i] - r.cum[i - 1], dt = r.time[i] - prima; prima = r.time[i]; double n = dt;
      if (m > 0 && dt > 0) {
        int passi = Math.max(1, (int) Math.ceil(m / 120)); double g = Geo.bearing(r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]); n = 0;
        for (int s = 0; s < passi; s++) {
          double w = (s + 0.5) / passi, pm = m / passi, pt = dt / passi; int k = cella(r.lat[i - 1] + (r.lat[i] - r.lat[i - 1]) * w, r.lon[i - 1] + (r.lon[i] - r.lon[i - 1]) * w, g);
          double peso = 0, somma = 0;
          if (k >= 0) for (Map<Long, Media> x : new Map[]{a, b}) { double[] y = cerca(x, k, f); if (y != null) { double p = Math.min(y[0], 12); peso += p; somma += p * pm / y[1]; } }
          if (peso > 0) { double vero = Math.max(pt * 0.6, Math.min(pt * 3, somma / peso)), q = peso / (peso + 2); n += pt * (1 - q) + vero * q; noti += pm; } else n += pt;
        }
      }
      t += n; r.time[i] = t;
    }
    r.seconds = t - r.time[0]; return r.noti = noti / r.meters;
  }
}
