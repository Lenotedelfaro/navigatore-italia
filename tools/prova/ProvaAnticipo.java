import it.navigatore.core.*;
import java.io.File;
import java.util.*;

/**
 * Errori di strada simulati su strade vere, con il GPS che sbaglia di qualche metro: quanto ci mette a riconoscerli, quante volte il rientro è già pronto,
 * quante volte crede a un errore che non c'è. Uso: java ProvaAnticipo cartella-dati cartella-profili quanti [quante volte il telefono è più lento di questo computer]
 */
public class ProvaAnticipo {
  static final class Esito { String stato; double visto = -1, pronto = -1; Route nuovo; double latP, lonP, dirP; boolean falso; }
  static double lento = 6; static List<Double> lavori = new ArrayList<>(); static int preparati = 0, buoni = 0;

  public static void main(String[] a) throws Exception {
    File seg = new File(a[0]), prof = new File(a[1]); int quanti = Integer.parseInt(a[2]); if (a.length > 3) lento = Double.parseDouble(a[3]);
    OfflineRouter o = new OfflineRouter(seg, prof, 256); Planner piano = new Planner(); piano.offline = o; Random z = new Random(11);
    double[][] citta = {{41.90, 12.49}, {44.49, 11.34}, {43.77, 11.25}, {40.85, 14.26}, {42.35, 13.40}, {41.13, 14.78}, {43.11, 12.39}, {45.46, 9.19}};
    for (int tipo = 0; tipo < 2; tipo++) {
      List<Double> pronti = new ArrayList<>(), prima = new ArrayList<>(), extra = new ArrayList<>(); int fatti = 0, giusti = 0, falsi = 0, viaggi = 0, altre = 0, altreGiuste = 0, girati = 0;
      for (int k = 0; k < quanti * 8 && fatti < quanti; k++) {
        double[] c = citta[z.nextInt(citta.length)]; boolean largo = z.nextInt(3) == 0; double w = largo ? .5 : .06;
        RouteRequest q = new RouteRequest(); q.alternatives = 0; q.fromLat = c[0] + (z.nextDouble() - .5) * w; q.fromLon = c[1] + (z.nextDouble() - .5) * w * 1.3; q.toLat = c[0] + (z.nextDouble() - .5) * w; q.toLon = c[1] + (z.nextDouble() - .5) * w * 1.3;
        Route r; try { r = o.uno(q); } catch (Exception e) { continue; } Orario.adatta(r, q.mode, Calendar.getInstance()); if (r.meters < 1500 || r.maneuvers.size() < 5) continue;
        double at; List<double[]> vera = new ArrayList<>();
        if (tipo == 0) { // si sbaglia a una svolta
          Maneuver m = r.maneuvers.get(1 + z.nextInt(r.maneuvers.size() - 3)); if (m.at < 500 || m.at > r.meters - 400) continue; at = m.at;
        } else at = 500 + z.nextDouble() * (r.meters - 900); // si gira dove si doveva tirare dritto
        double da = Math.max(0, at - 100), fin = Math.min(r.meters, at + 600); double[] x = StreetNames.pointAt(r, da), y = StreetNames.pointAt(r, fin);
        RouteRequest t = q.copy(); t.fromLat = x[0]; t.fromLon = x[1]; t.heading = x[2]; t.suStrada = true; t.toLat = y[0]; t.toLon = y[1]; Anticipo.Tratto tr; try { tr = o.tratto(t); } catch (Exception e) { continue; }
        List<Anticipo.Bivio> l = new ArrayList<>(); for (Anticipo.Bivio b : tr.bivi) if (tipo == 0 ? Math.abs(da + b.at - at) < 12 : b.at > 60 && svolta(r, da + b.at) > 40) l.add(b); if (l.isEmpty()) continue;
        Anticipo.Bivio b = l.get(z.nextInt(l.size())); at = da + b.at;
        double[] u = b.punti.get(b.punti.size() - 1), v = b.punti.get(b.punti.size() - 2); double g = Math.toRadians(Geo.bearing(v[0], v[1], u[0], u[1]));
        RouteRequest e = q.copy(); e.fromLat = u[0]; e.fromLon = u[1]; e.heading = Math.toDegrees(g); e.toLat = u[0] + 500 * Math.cos(g) / 111320; e.toLon = u[1] + 500 * Math.sin(g) / (111320 * Math.cos(Math.toRadians(u[0]))); Route s; try { s = o.uno(e); } catch (Exception ex) { continue; }
        for (int i = 0; i < r.size() && r.cum[i] < at - 1; i++) vera.add(new double[]{r.lat[i], r.lon[i]}); vera.addAll(b.punti); for (int i = 0; i < s.size(); i++) vera.add(new double[]{s.lat[i], s.lon[i]});
        Route strada = new Route(vera); double lontano = 0; for (double j = at; j < at + 200 && j < strada.meters; j += 10) { double[] p = StreetNames.pointAt(strada, j); lontano = Math.max(lontano, r.vicino(p[0], p[1], 1e9)); } if (lontano < 45 || Math.abs(strada.meters - at) < 260) continue;
        Route ideale = r; if (fatti % 2 == 1) { r = altraMappa(r, z); if (tipo == 0) at = vicinoA(r, b.punti.get(0)); altre++; }
        double incrocio = vicinoA(strada, b.punti.get(0)); Esito es = guida(piano, r, strada, q, incrocio, incrocio + 240, z, largo ? 22 : 11); fatti++; if (es.falso) falsi++;
        prima.add(es.visto < 0 ? 99 : es.visto); if (es.pronto >= 0) { giusti++; if (es.nuovo.maneuvers.get(0).type == Maneuver.Type.INVERSIONE) girati++; if (r != ideale) altreGiuste++; pronti.add(es.pronto); RouteRequest n = q.copy(); n.fromLat = es.latP; n.fromLon = es.lonP; n.heading = es.dirP; try { Route pieno = o.uno(n); Orario.adatta(pieno, q.mode, Calendar.getInstance()); double piu = resta(es.nuovo, es.latP, es.lonP) - pieno.seconds; extra.add(piu); if (piu > 60 && a.length > 4) System.out.printf(Locale.ROOT, "lungo di %.0f s: da %.6f,%.6f verso %.0f a %.6f,%.6f; pronto %.0f m %.0f s, completo %.0f m %.0f s, vecchio %.0f m a %.0f%n", piu, es.latP, es.lonP, es.dirP, q.toLat, q.toLon, es.nuovo.meters, es.nuovo.seconds, pieno.meters, pieno.seconds, r.meters, at); } catch (Exception ex) { } }
        else if (a.length > 4) System.out.printf(Locale.ROOT, "non pronto: %.6f,%.6f svolta %.0f, metri %.0f: %s%n", b.punti.get(0)[0], b.punti.get(0)[1], svolta(r, at), at, es.stato);
        // lo stesso viaggio senza sbagliare: non deve mai credere a un errore
        double qui = vicinoA(ideale, b.punti.get(0)); Esito ok = guida(piano, r, ideale, q, qui, Math.min(ideale.meters - 60, qui + 240), z, largo ? 22 : 11); viaggi++; if (ok.pronto >= 0 || ok.falso) { falsi++; if (a.length > 4) System.out.printf(Locale.ROOT, "falso allarme: %.6f,%.6f altra mappa %b%n", b.punti.get(0)[0], b.punti.get(0)[1], r != ideale); }
      }
      Collections.sort(pronti); Collections.sort(prima); Collections.sort(extra);
      System.out.printf(Locale.ROOT, "%s: %d errori, rientro già pronto %d (%.0f%%), con il percorso di un'altra mappa %d su %d%n", tipo == 0 ? "sbaglia a una svolta" : "gira dove doveva andare dritto", fatti, giusti, 100.0 * giusti / Math.max(1, fatti), altreGiuste, altre);
      System.out.printf(Locale.ROOT, "  secondi dopo l'incrocio: strada pronta mediana %.0f, 90%% %.0f; con il sistema di prima l'errore si vedeva a %.0f, 90%% %.0f (e poi si calcolava)%n", q(pronti, .5), q(pronti, .9), q(prima, .5), q(prima, .9));
      System.out.printf(Locale.ROOT, "  più lungo del migliore possibile: mediana %.0f s, 90%% %.0f s; falsi allarmi %d su %d viaggi giusti; inversioni %d%n", q(extra, .5), q(extra, .9), falsi, viaggi, girati);
      if (fatti < quanti / 2 || giusti < fatti * 0.75 || falsi > viaggi * 0.03) { System.out.println("::error::I rientri preparati in anticipo non vanno come dovrebbero"); male = true; }
    }
    Collections.sort(lavori); System.out.printf(Locale.ROOT, "lavoro per ogni passo su questo computer: mediana %.0f ms, 90%% %.0f ms, massimo %.0f ms; %d passi%n", q(lavori, .5), q(lavori, .9), q(lavori, 1), lavori.size());
    if (male) System.exit(1);
  }
  static boolean male = false;

  /** Guida lungo la strada vera, con il GPS disturbato, mentre il navigatore crede al percorso. */
  static Esito guida(Planner piano, Route r, Route strada, RouteRequest q, double incrocio, double fine, Random z, double vmax) throws Exception {
    Esito e = new Esito(); NavEngine n = new NavEngine(r, q.mode); n.preciso = true; Anticipo an = new Anticipo(piano.offline, piano.names, x -> piano.passabile(x, q.mode));
    double m = Math.max(0, incrocio - (vmax > 15 ? 900 : 450)), v = vmax * .8, ex = 0, ey = 0, credito = 0, dir = -1; int sec = 0; double passato = -1;
    an.spia = new ArrayList<>(); // si comincia già in viaggio
    double along = m;
    for (; m < fine; sec++) {
      double[] p = StreetNames.pointAt(strada, m), dopo = StreetNames.pointAt(strada, Math.min(strada.meters - 1, m + 25)); double curva = Math.abs(Geo.angle(p[2], dopo[2])); double vuole = curva > 25 ? 6 : vmax; v += Math.max(-3, Math.min(2, vuole - v)); m += v;
      p = StreetNames.pointAt(strada, Math.min(m, strada.meters - 1)); ex = ex * .92 + z.nextGaussian() * 1.7; ey = ey * .92 + z.nextGaussian() * 1.7; double acc = 5 + z.nextDouble() * 7;
      double la = p[0] + ey / 111320, lo = p[1] + ex / (111320 * Math.cos(Math.toRadians(p[0]))); dir = p[2] + z.nextGaussian() * 6; dir = (dir + 360) % 360;
      if (passato < 0 && m > incrocio) passato = m - incrocio < v ? sec : sec;
      // il telefono lavora fra un segnale e l'altro
      credito = Math.min(credito + 1000 / lento, 1000 / lento); while (credito > 0) { long t0 = System.nanoTime(); boolean altro = an.lavora(r, along, v, q, false); double ms = (System.nanoTime() - t0) / 1e6; if (!altro) break; credito -= ms; lavori.add(ms); }
      NavEngine.State s = n.update(la, lo, dir, v, acc); along = s.along; Route x = e.pronto >= 0 ? null : an.sbagliata(r, la, lo, dir, v, acc, s.along, true);
      if (x != null) { if (strada == r || passato < 0) { e.falso = true; e.pronto = sec; if (strada == r) return e; } e.pronto = sec - passato; e.nuovo = x; e.latP = p[0]; e.lonP = p[1]; e.dirP = p[2]; }
      if (s.offRoute && e.visto < 0 && strada != r) e.visto = passato < 0 ? 0 : sec - passato;
      if (e.visto >= 0 && e.pronto >= 0) break;
    }
    e.stato = an.stato(incrocio); if (e.pronto < 0 && e.stato.contains("pronta")) for (String s : an.spia.subList(Math.max(0, an.spia.size() - 30), an.spia.size())) e.stato += "\n      " + s; return e;
  }
  /** Lo stesso percorso come lo disegnerebbe un'altra mappa: spostato di qualche metro e con meno punti, come quelli che arrivano con il traffico. */
  static Route altraMappa(Route r, Random z) {
    List<double[]> l = new ArrayList<>(); double[] fx = {z.nextDouble() * 6.3, z.nextDouble() * 6.3, z.nextDouble() * 6.3, z.nextDouble() * 6.3};
    for (int i = 0; i < r.size(); i++) { double m = r.cum[i], x = 3 * Math.sin(m / 170 + fx[0]) + 2 * Math.sin(m / 61 + fx[1]), y = 3 * Math.sin(m / 190 + fx[2]) + 2 * Math.sin(m / 53 + fx[3]); l.add(new double[]{r.lat[i] + y / 111320, r.lon[i] + x / (111320 * Math.cos(Math.toRadians(r.lat[i])))}); }
    Route o = new Route(l); for (int i = 0; i < r.size(); i++) { o.time[i] = r.time[i]; o.limit[i] = r.limit[i]; o.flags[i] = r.flags[i]; } o.seconds = r.seconds; for (Maneuver m : r.maneuvers) { Maneuver w = new Maneuver(m.type, m.index); w.exit = m.exit; w.street = m.street; w.ref = m.ref; o.maneuvers.add(w); } o.finish(); o.adattato = true; return o;
  }
  static double vicinoA(Route r, double[] p) { double d = 1e9, at = 0; for (int i = 1; i < r.size(); i++) { double[] x = Geo.project(p[0], p[1], r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]); if (x[1] < d - .5) { d = x[1]; at = r.cum[i - 1] + (r.cum[i] - r.cum[i - 1]) * x[0]; } } return at; }
  static double resta(Route r, double la, double lo) { double d = 1e9, t = 0; for (int i = 1; i < r.size() && r.cum[i - 1] < 500; i++) { double[] p = Geo.project(la, lo, r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i]); if (p[1] < d) { d = p[1]; t = r.time[i - 1] + (r.time[i] - r.time[i - 1]) * p[0]; } } return r.seconds - t; }
  /** Metri fra questo punto e la svolta più vicina. */
  static double svolta(Route r, double at) { double d = 1e9; for (Maneuver m : r.maneuvers) d = Math.min(d, Math.abs(m.at - at)); return d; }
  static double q(List<Double> l, double k) { return l.isEmpty() ? 0 : l.get((int) Math.min(l.size() - 1, l.size() * k)); }
}
