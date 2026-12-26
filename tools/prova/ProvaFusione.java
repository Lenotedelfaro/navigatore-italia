import it.navigatore.core.*;
import java.util.*;

/** Un'auto finta con GPS, giroscopio e accelerometro rumorosi: quanto sbaglia il solo GPS e quanto la fusione dei sensori. */
public class ProvaFusione {
  static double[] punto(double[][] p, double[] c, double at) { int i = 1; while (i < p.length - 1 && c[i] < at) i++; double k = Math.max(0, Math.min(1, (at - c[i - 1]) / (c[i] - c[i - 1]))); return new double[]{p[i - 1][0] + (p[i][0] - p[i - 1][0]) * k, p[i - 1][1] + (p[i][1] - p[i - 1][1]) * k}; }
  static double rms(List<Double> l) { double s = 0; for (double x : l) s += x * x; return Math.sqrt(s / Math.max(1, l.size())); }
  static double pct(List<Double> l, double q) { if (l.isEmpty()) return 0; List<Double> m = new ArrayList<>(l); Collections.sort(m); return m.get((int) (q * (m.size() - 1))); }
  static final double LA = 41.9, LO = 12.5, KX = 111320 * Math.cos(Math.toRadians(LA));

  public static void main(String[] a) {
    List<Double> dirS = new ArrayList<>(), dirF = new ArrayList<>(), curvaS = new ArrayList<>(), curvaF = new ArrayList<>(), fermoS = new ArrayList<>(), fermoF = new ArrayList<>(), posS = new ArrayList<>(), posF = new ArrayList<>(), svoltaS = new ArrayList<>(), svoltaF = new ArrayList<>(), galleria = new ArrayList<>(), falsi = new ArrayList<>();
    int partenze = 0, partiti = 0;
    for (int seme = 0; seme < 60; seme++) { Random z = new Random(seme);
      // strada: tratti dritti da 80 a 500 metri con curve arrotondate
      List<double[]> l = new ArrayList<>(); double x = 0, y = 0, h = z.nextDouble() * 360; l.add(new double[]{0, 0});
      for (int k = 0; k < 14; k++) { double m = 80 + z.nextDouble() * 420; for (double d = 0; d < m; d += 5) { x += 5 * Math.sin(Math.toRadians(h)); y += 5 * Math.cos(Math.toRadians(h)); l.add(new double[]{x, y}); }
        double g = (z.nextBoolean() ? 1 : -1) * (30 + z.nextDouble() * 70); int n = 8; for (int i = 0; i < n; i++) { h += g / n; x += 2.2 * Math.sin(Math.toRadians(h)); y += 2.2 * Math.cos(Math.toRadians(h)); l.add(new double[]{x, y}); } }
      double[][] p = l.toArray(new double[0][]); double[] c = new double[p.length]; for (int i = 1; i < p.length; i++) c[i] = c[i - 1] + Math.hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]);
      Stabile s = new Stabile(); Fusione f = new Fusione(); double at = 0, v = 0, ex = 0, ey = 0, bias = (z.nextDouble() - .5) * 2, sosta = 6, prossima = 300, hPrima = -1, tFine = 0, gpsH = 0; boolean buio = false; double daBuio = 0, fatto = 0, vero0 = 0;
      double inMarcia = 0.25 + z.nextDouble() * .5, inSosta = 0.03 + z.nextDouble() * .06; int k = 0; double fx = 0, fy = 0, sx = 0, sy = 0; boolean eraFermo = true; double tPart = -1; boolean contaS = false, contaF = false;
      double tuC = 0, girS = 0, girF = 0;
      for (double t = 0; at < c[c.length - 1] - 60; t += 0.02, k++) {
        // velocità: accelera, rallenta nelle curve, si ferma ogni tanto
        double[] q = punto(p, c, at), q2 = punto(p, c, at + 3), q0 = punto(p, c, Math.max(0, at - 1)); double hv = (Math.toDegrees(Math.atan2(q2[0] - q0[0], q2[1] - q0[1])) + 360) % 360;
        double w = hPrima < 0 ? 0 : Geo.angle(hPrima, hv) / 0.02; hPrima = hv; double lim = Math.abs(w) > 3 ? 7 : 14;
        if (sosta > 0) { sosta -= 0.02; v = Math.max(0, v - 4 * 0.02); if (sosta <= 0) prossima = at + 250 + z.nextDouble() * 700; } else { v += (v < lim ? 1.8 : -3) * 0.02; if (at > prossima) sosta = 8 + z.nextDouble() * 25; }
        at += v * 0.02;
        if (seme % 2 == 1 && !buio && at > c[c.length - 1] * .55 && v > 8 && fatto == 0) { buio = true; daBuio = t; vero0 = at; }
        // giroscopio e accelerometro a 50 Hz
        f.giro(w + bias + z.nextGaussian() * .35, z.nextGaussian() * (v > .3 ? 3 : .3), t); f.scossa(Math.abs(z.nextGaussian()) * (v > .3 ? inMarcia : inSosta) + (v > .3 ? .05 : 0), t);
        if (k % 50 == 0) { double r = Math.exp(-1 / 20.0); ex = ex * r + z.nextGaussian() * 4 * Math.sqrt(1 - r * r); ey = ey * r + z.nextGaussian() * 4 * Math.sqrt(1 - r * r);
          if (buio) { double m = f.avanza(t); fatto += m; if (t - daBuio > 45) { galleria.add(Math.abs(fatto - (at - vero0)) / (at - vero0) * 100); buio = false; } }
          else { double[] d0 = punto(p, c, Math.max(0, at - Math.max(.5, v))); double hd = v > .5 ? (Math.toDegrees(Math.atan2(q[0] - d0[0], q[1] - d0[1])) + z.nextGaussian() * 25 / Math.max(1, v) + 720) % 360 : z.nextDouble() * 360, vm = Math.max(0, v + z.nextGaussian() * (v < .3 ? .55 : .3));
            double la = LA + (q[1] + ey + z.nextGaussian()) / 111320, lo = LO + (q[0] + ex + z.nextGaussian()) / KX, acc = 5 + z.nextDouble() * 5; boolean primaS = s.fermo, primaF = f.fermo;
            s.segnale(la, lo, acc, vm, vm > .3 ? hd : -1, t, false); f.gps(la, lo, acc, vm, vm > .3 ? hd : -1, t, false);
            if (v < .05 && t > 4) { if (primaS && !s.fermo) falsi.add(1.0); if (primaF && !f.fermo) falsi.add(-1.0); } } }
        if (t < 12 || buio) continue;
        if (k % 5 == 0 && s.rotta >= 0 && f.rotta >= 0 && v > 2) { double eS = Math.abs(Geo.angle(s.rotta, hv)), eF = Math.abs(Geo.angle(f.rotta, hv)); dirS.add(eS); dirF.add(eF); if (Math.abs(w) > 8) { curvaS.add(eS); curvaF.add(eF); } }
        // quanto tempo passa prima che si capisca la svolta
        if (Math.abs(w) > 8) { if (tuC == 0) { tuC = t; girS = girF = 0; } } else if (tuC > 0) { if (girS == 0 && Math.abs(Geo.angle(s.rotta, hv)) < 15) { girS = t - tuC; svoltaS.add(girS); } if (girF == 0 && Math.abs(Geo.angle(f.rotta, hv)) < 15) { girF = t - tuC; svoltaF.add(girF); } if (girS > 0 && girF > 0 || t - tuC > 12) tuC = 0; }
        double px = (f.lon - LO) * KX, py = (f.lat - LA) * 111320, qx = (s.lon - LO) * KX, qy = (s.lat - LA) * 111320;
        if (v < .01) { if (!eraFermo) { eraFermo = true; tFine = t; } else if (t - tFine > 3 && k % 50 == 25) { if (t - tFine > 4.1) { fermoS.add(Math.hypot(qx - sx, qy - sy)); fermoF.add(Math.hypot(px - fx, py - fy)); } sx = qx; sy = qy; fx = px; fy = py; } } else { if (eraFermo && v > 1.4) { eraFermo = false; tPart = t; partenze++; } if (tPart > 0 && !f.fermo) { partiti += t - tPart < 3 ? 1 : 0; tPart = -1; } else if (tPart > 0 && t - tPart > 8) tPart = -1; }
      }
    }
    long fs = falsi.stream().filter(d -> d > 0).count(), ff = falsi.stream().filter(d -> d < 0).count();
    System.out.printf(Locale.US, "direzione in marcia, errore medio quadratico: solo GPS %.1f gradi, con i sensori %.1f%n", rms(dirS), rms(dirF));
    System.out.printf(Locale.US, "in curva: solo GPS %.1f gradi, con i sensori %.1f%n", rms(curvaS), rms(curvaF));
    System.out.printf(Locale.US, "secondi per capire una svolta: solo GPS %.1f (90%% entro %.1f), con i sensori %.1f (90%% entro %.1f)%n", pct(svoltaS, .5), pct(svoltaS, .9), pct(svoltaF, .5), pct(svoltaF, .9));
    System.out.printf(Locale.US, "fermi: spostamento al secondo %.2f m contro %.2f; ripartenze false %d contro %d%n", pct(fermoS, .95), pct(fermoF, .95), fs, ff);
    System.out.printf(Locale.US, "partenze riconosciute entro 3 secondi: %d su %d%n", partiti, partenze);
    System.out.printf(Locale.US, "galleria di 45 secondi, errore sulla distanza: tipico %.0f%%, 90%% entro %.0f%%%n", pct(galleria, .5), pct(galleria, .9));
    if (rms(curvaF) > rms(curvaS) * .7 || ff > fs || partiti < partenze * .85) { System.out.println("::error::La fusione dei sensori non migliora il GPS"); System.exit(1); }
  }
}
