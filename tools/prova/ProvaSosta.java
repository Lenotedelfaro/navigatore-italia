import it.navigatore.core.*;
import java.io.*;
import java.util.*;

/** Auto ferma senza percorso, con un GPS che balla: quanto si muove il disegno, e quanto tarda a ripartire. Scrive i segnali per confrontare la pagina web (core/sosta.mjs). */
public class ProvaSosta {
  static final double LA = 41.9, LO = 12.5, KX = 111320 * Math.cos(Math.toRadians(LA));
  public static void main(String[] a) throws Exception {
    PrintWriter w = a.length > 0 ? new PrintWriter(a[0]) : null; int male = 0;
    String[] nomi = {"GPS buono e sensori", "GPS buono senza sensori", "GPS scarso (garage, palazzi)", "GPS che non dà la velocità", "primo punto di rete, poi GPS", "prima della correzione", "telefono in mano", "in casa, telefono in mano"};
    for (int caso = 0; caso < 8; caso++) { List<Double> cammino = new ArrayList<>(), giri = new ArrayList<>(), ritardo = new ArrayList<>(), salti = new ArrayList<>(), dopo = new ArrayList<>();
      for (int seme = 0; seme < 30; seme++) { Random z = new Random(seme * 7 + caso); Fusione f = new Fusione(); f.libera = caso != 5; boolean sens = caso == 0 || caso >= 4, mano = caso >= 6, casa = caso == 7; double sig = caso == 2 ? 14 : casa ? 9 : 4, mx0 = 0, vf = 0, tau = 40, ex = z.nextGaussian() * sig, ey = z.nextGaussian() * sig, at = 0, v = 0, bu = 40 + z.nextDouble() * 200, eb = 0;
        double pLa = 0, pLo = 0, pr = -1, tot = 0, rot = 0; int mosse = 0; double part = 600, rip = -1;
        for (double t = 0; t < 640; t += 0.1) { if (t > part) v = Math.min(12, v + 1.8 * 0.1); at += v * 0.1;
          if (sens) { double sc = v > 0 ? 0.35 + Math.abs(z.nextGaussian()) * .2 : Math.abs(z.nextGaussian()) * 0.05, g = z.nextGaussian() * .4 + .3, altro = .2; if (mano) { mx0 += -mx0 * .1 / 3 + z.nextGaussian() * 25 * Math.sqrt(2 * .1 / 3); g += mx0 * .6; altro = Math.abs(mx0) * .8; sc = Math.max(sc, .15 + Math.abs(z.nextGaussian()) * .4); } f.giro(g, altro, t); f.scossa(sc, t); eb += -eb * 0.1 / 15 + z.nextGaussian() * 12 * Math.sqrt(2 * 0.1 / 15); double b = (bu + eb + (mano ? mx0 : 0) + 720) % 360; f.bussola(b, 15, t); if (w != null) w.printf(Locale.ROOT, "s %d %d %s %.12f %.12f %.12f %.12f%n", caso, seme, t, g, sc, b, altro); }
          if (Math.round(t * 10) % 25 == 0) { double dt = 2.5; ex += -ex * dt / tau + z.nextGaussian() * sig * Math.sqrt(2 * dt / tau); ey += -ey * dt / tau + z.nextGaussian() * sig * Math.sqrt(2 * dt / tau);
            boolean rete = caso == 4 && t < 6; double mx = ex + (rete ? 25 : 0), my = at + ey + (rete ? 15 : 0), acc = rete ? 30 : caso == 2 || casa ? (casa ? 12 : 16) + Math.abs(z.nextGaussian()) * 6 : 4 + Math.abs(z.nextGaussian()) * 2, vm = caso == 3 || rete ? -1 : Math.abs(v + (vf = casa ? vf * .5 + z.nextGaussian() * 1.1 : z.nextGaussian() * (caso == 2 ? .5 : .25))), di = vm > 1 ? (v > 1 ? (z.nextGaussian() * 4 + 360) % 360 : z.nextDouble() * 360) : -1;
            f.erroreV = caso == 3 || rete ? 0 : casa ? 1 + Math.abs(z.nextGaussian()) * .4 : caso == 2 ? .6 : .3; double la = LA + my / 111320, lo = LO + mx / KX; f.gps(la, lo, acc, vm, di, t, false); if (w != null) w.printf(Locale.ROOT, "g %d %d %s %.12f %.12f %.10f %.10f %.10f %.9f %.9f %.4f %.4f %.6f%n", caso, seme, t, la, lo, acc, vm, di, f.lat, f.lon, f.rotta, f.velocita, f.erroreV);
            if (t >= 10 && t < part && pLa != 0) { double d = Geo.dist(pLa, pLo, f.lat, f.lon); tot += d; if (d > .05) mosse++; } pLa = f.lat; pLo = f.lon;
            if (t > part && rip < 0 && f.velocita > 1) rip = t - part; if (t > part + 25) dopo.add(Math.hypot((f.lat - LA) * 111320 - at, (f.lon - LO) * KX)); }
          if (t >= 10 && t < part) { if (pr >= 0 && f.rotta >= 0) rot += Math.abs(Geo.angle(pr, f.rotta)); pr = f.rotta; } }
        cammino.add(tot); giri.add(rot); salti.add((double) mosse); ritardo.add(rip < 0 ? 99 : rip); }
      Collections.sort(cammino); Collections.sort(giri); Collections.sort(ritardo); Collections.sort(salti); Collections.sort(dopo); boolean si = caso == 5 || cammino.get(26) < 1 && giri.get(caso == 7 ? 26 : 29) < 1 && ritardo.get(29) < (caso == 3 ? 13 : caso == 7 ? 14 : 9) && dopo.get(dopo.size() / 2) < 2 * (caso == 2 || caso == 7 ? 14 : 5); if (!si) male++;
      System.out.printf(Locale.ROOT, "%s %-32s strada finta in 10 minuti: metà %.1f m, 9 su 10 %.1f m, massimo %.1f m (spostamenti massimo %.0f); rotazione massima %.0f gradi; riparte in %.1f s, al peggio %.1f s; errore in marcia %.1f m%n", caso == 5 ? "--" : si ? "OK" : "NO", nomi[caso], cammino.get(15), cammino.get(26), cammino.get(29), salti.get(29), giri.get(29), ritardo.get(15), ritardo.get(29), dopo.get(dopo.size() / 2)); }
    if (w != null) w.close(); System.exit(male > 0 ? 1 : 0);
  }
}
