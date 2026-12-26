package it.navigatore.core;

import java.util.Calendar;

/**
 * Tempi realistici quando il traffico vero non è disponibile: dipendono dall'ora, dal giorno e dal tipo di strada.
 * I coefficienti vengono dal confronto di 400 percorsi italiani con le misure di TomTom.
 */
public final class Orario {
  private Orario() {}
  // quanto pesa il traffico tipico, ora per ora: 0 strada libera, 1 le otto di un giorno feriale
  private static final double[] FERIALE = {0, 0, 0, 0, 0, .03, .15, .7, 1, .85, .78, .78, .72, .65, .68, .75, .9, 1.08, 1.1, .8, .4, .15, .08, .03},
      SABATO = {0, 0, 0, 0, 0, 0, .05, .15, .3, .45, .55, .6, .55, .45, .4, .45, .55, .6, .6, .45, .3, .15, .1, .08},
      FESTIVO = {.03, 0, 0, 0, 0, 0, 0, .05, .08, .15, .3, .4, .35, .3, .25, .3, .4, .4, .45, .4, .25, .15, .1, .03};
  // correzione su strade lente, scorrevoli e autostrade: a strada libera e all'ora di punta
  private static final double[][] TELEFONO = {{.80, .88, .96}, {1.10, .93, 1.04}}, RETE = {{.69, .865, .85}, {.925, .90, .91}};

  static double peso(Calendar c) {
    int g = c.get(Calendar.DAY_OF_WEEK), m = c.get(Calendar.MONTH) + 1, d = c.get(Calendar.DAY_OF_MONTH), h = c.get(Calendar.HOUR_OF_DAY);
    double[] t = g == Calendar.SUNDAY || festa(c.get(Calendar.YEAR), m, d) ? FESTIVO : g == Calendar.SATURDAY ? SABATO : FERIALE;
    double x = c.get(Calendar.MINUTE) / 60.0;
    return t[h] * (1 - x) + t[(h + 1) % 24] * x;
  }

  /** Feste nazionali italiane, compreso il lunedì dell'Angelo. */
  static boolean festa(int anno, int m, int d) {
    int k = m * 100 + d;
    for (int f : new int[]{101, 106, 425, 501, 602, 815, 1004, 1101, 1208, 1225, 1226}) if (f == k && (f != 1004 || anno >= 2026)) return true;
    int a = anno % 19, b = anno / 100, c = anno % 100, e = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30, l = (32 + 2 * (b % 4) + 2 * (c / 4) - e - c % 4) % 7, n = (a + 11 * e + 22 * l) / 451;
    int pm = (e + l - 7 * n + 114) / 31, pd = (e + l - 7 * n + 114) % 31 + 2; // Pasqua più un giorno
    if (pd > 31 && pm == 3) { pd = 1; pm = 4; }
    return pm == m && pd == d;
  }

  public static void adatta(Route r, RouteRequest.Mode modo, Calendar quando) {
    if (modo == RouteRequest.Mode.PIEDI || r.size() < 2) return;
    r.adattato = true;
    double w = peso(quando) * (modo == RouteRequest.Mode.MOTO ? 0.5 : 1); // in moto le code pesano meno
    double[][] k = r.offline ? TELEFONO : RETE; double prima = r.time[0], nuovo = prima;
    for (int i = 1; i < r.size(); i++) {
      double dt = r.time[i] - prima, d = r.cum[i] - r.cum[i - 1]; prima = r.time[i];
      int c = (r.flags[i] & Route.TRAGHETTO) != 0 ? -1 : (r.flags[i] & Route.AUTOSTRADA) != 0 ? 2 : d > dt * 15 ? 1 : 0;
      nuovo += c < 0 ? dt : dt * (k[0][c] + (k[1][c] - k[0][c]) * w);
      r.time[i] = nuovo;
    }
    r.seconds = nuovo - r.time[0];
  }
}
