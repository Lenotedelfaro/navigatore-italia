package it.navigatore.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Ricalcolo veloce quando si sbaglia strada: invece di rifare tutto il viaggio cerca, con i dati del telefono,
 * il modo migliore per rientrare sul percorso che si stava seguendo, e unisce i due pezzi.
 */
public final class Rientro {
  private Rientro() {}
  private static final double[] AVANTI = {250, 700, 1600, 3500, 8000, 16000};

  /** @param metri a che punto del vecchio percorso si era arrivati */
  public static Route cerca(Planner piano, Route vecchio, double metri, RouteRequest q) throws Exception { return cerca(piano.offline, piano.names, x -> piano.passabile(x, q.mode), vecchio, metri, q, false); }
  /** @param svelto si accetta anche un rientro che comincia girandosi, senza cercare di meglio */
  public static Route cerca(Anticipo.Motore motore, StreetNames nomi, java.util.function.Predicate<Route> ammesso, Route vecchio, double metri, RouteRequest q, boolean svelto) throws Exception {
    Route meglio = null; Exception errore = null; int peggio = 0;
    for (double d : AVANTI) {
      double at = metri + d; boolean fine = at > vecchio.meters - 120;
      if (!fine) at = lontanoDalleSvolte(vecchio, at);
      double[] x = fine ? null : StreetNames.pointAt(vecchio, at);
      // si guida a destra: mirare al lato giusto evita la carreggiata opposta
      if (x != null) { double a = Math.toRadians(x[2] + 90); x[0] += 2.5 * Math.cos(a) / 111320; x[1] += 2.5 * Math.sin(a) / (111320 * Math.cos(Math.toRadians(x[0]))); }
      if (x != null && Geo.dist(q.fromLat, q.fromLon, x[0], x[1]) < 30) continue;
      RouteRequest c = q.copy(); c.alternatives = 0; c.via.clear();
      if (x != null) { c.toLat = x[0]; c.toLon = x[1]; }
      try {
        Route p;
        if (x == null) p = avanti(motore, c, svelto);
        else try { c.suStrada = true; p = avanti(motore, c, svelto); } catch (Exception e) { if (String.valueOf(e.getMessage()).contains("annullato")) throw e; c.suStrada = false; p = avanti(motore, c, svelto); }
        if (!p.adattato) Orario.adatta(p, q.mode, java.util.Calendar.getInstance());
        Route t = fine ? p : unisci(p, vecchio, at, nomi);
        if (t == null || !ammesso.test(t)) continue; // ci si arriverebbe contromano, o da una strada chiusa
        if (fine && nomi != null) nomi.apply(p);
        if (meglio == null || t.seconds < meglio.seconds - 5) { meglio = t; peggio = 0; } else if (++peggio == 2) break;
        if (fine) break;
      } catch (Exception e) { if (String.valueOf(e.getMessage()).contains("annullato")) throw e; errore = e; if (fine) break; }
    }
    if (meglio == null) throw errore != null ? errore : new Exception("Rientro non trovato");
    return meglio;
  }

  /** Secondi in più che si accettano pur di non far girare l'auto in mezzo alla strada. */
  static final double INVERSIONE = 100;
  /** Il percorso migliore; se comincia con un'inversione si guarda se proseguendo ci si mette quasi lo stesso tempo. */
  static Route avanti(Anticipo.Motore motore, RouteRequest q, boolean svelto) throws Exception {
    Route p = motore.uno(q); if (svelto || q.mode == RouteRequest.Mode.PIEDI || q.heading < 0 || p.maneuvers.isEmpty() || p.maneuvers.get(0).type != Maneuver.Type.INVERSIONE) return p;
    // si chiude la strada pochi metri alle spalle
    double g = Math.toRadians(q.heading), kx = 111320 * Math.cos(Math.toRadians(q.fromLat)), ky = 111320; RouteRequest c = q.copy(); double[] box = new double[8]; double[][] v = {{-7, -8}, {-7, 8}, {-12, 8}, {-12, -8}};
    for (int i = 0; i < 4; i++) { double lungo = v[i][0], lato = v[i][1]; box[2 * i] = q.fromLon + (lungo * Math.sin(g) + lato * Math.cos(g)) / kx; box[2 * i + 1] = q.fromLat + (lungo * Math.cos(g) - lato * Math.sin(g)) / ky; }
    c.exclude.add(box);
    try { Route a = motore.uno(c); if (!a.maneuvers.isEmpty() && a.maneuvers.get(0).type != Maneuver.Type.INVERSIONE && a.seconds < p.seconds + INVERSIONE) return a; }
    catch (Exception e) { if (String.valueOf(e.getMessage()).contains("annullato")) throw e; /* davanti la strada è chiusa: ci si deve girare */ }
    return p;
  }

  /** Sposta il punto di rientro a metà fra due manovre, dove la direzione è certa. */
  private static double lontanoDalleSvolte(Route r, double at) {
    for (Maneuver m : r.maneuvers) if (Math.abs(m.at - at) < 50) {
      double dopo = r.meters; for (Maneuver n : r.maneuvers) if (n.at > m.at + 1) { dopo = n.at; break; }
      return Math.min((m.at + dopo) / 2, m.at + 60);
    }
    return at;
  }

  /** Pezzo nuovo più il resto del vecchio percorso da {@code at} in poi; null se il raccordo richiede di girarsi. */
  static Route unisci(Route nuovo, Route vecchio, double at, StreetNames nomi) {
    int k = 1; while (k < vecchio.size() - 1 && vecchio.cum[k] <= at) k++;
    double[] arrivo = StreetNames.pointAt(nuovo, Math.max(0, nuovo.meters - 6)), li = StreetNames.pointAt(vecchio, at); int u = nuovo.size() - 1;
    if (Math.abs(Geo.angle(arrivo[2], li[2])) > 50 || Geo.dist(nuovo.lat[u], nuovo.lon[u], li[0], li[1]) > 25) return null;
    if (nomi != null) nomi.apply(nuovo);
    List<double[]> p = new ArrayList<>();
    for (int i = 0; i <= u; i++) p.add(new double[]{nuovo.lat[i], nuovo.lon[i]});
    for (int i = k; i < vecchio.size(); i++) p.add(new double[]{vecchio.lat[i], vecchio.lon[i]});
    Route r = new Route(p); r.adattato = true; r.offline = nuovo.offline && vecchio.offline; r.ascent = nuovo.ascent; r.delay = vecchio.delay; r.label = vecchio.label;
    double seg = vecchio.cum[k] - vecchio.cum[k - 1], tAt = vecchio.time[k - 1] + (seg <= 0 ? 0 : (vecchio.time[k] - vecchio.time[k - 1]) * (at - vecchio.cum[k - 1]) / seg);
    for (int i = 0; i <= u; i++) { r.time[i] = nuovo.time[i]; r.limit[i] = nuovo.limit[i]; r.flags[i] = nuovo.flags[i]; }
    for (int i = k, j = u + 1; i < vecchio.size(); i++, j++) { r.time[j] = nuovo.seconds + Math.max(0, vecchio.time[i] - tAt); r.limit[j] = vecchio.limit[i]; r.flags[j] = vecchio.flags[i]; }
    r.seconds = r.time[r.size() - 1];
    for (Maneuver m : nuovo.maneuvers) if (m.type != Maneuver.Type.ARRIVO) r.maneuvers.add(m);
    for (Maneuver m : vecchio.maneuvers) if (m.index >= k) {
      Maneuver n = new Maneuver(m.type, m.index - k + u + 1); n.exit = m.exit; n.street = m.street; n.ref = m.ref; r.maneuvers.add(n);
    }
    r.finish(); if (!vecchio.via.isEmpty()) { r.via = vecchio.via; r.ref = vecchio.ref; }
    return r;
  }
}
