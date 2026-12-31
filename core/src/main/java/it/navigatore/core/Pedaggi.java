package it.navigatore.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Pedaggio stimato di un percorso: chilometri a pedaggio per la tariffa della concessionaria, come nella pagina web (pedaggi.js). È una stima, non il prezzo del casello. */
public final class Pedaggi {
  private Pedaggi() {}
  private static final class Tariffe { int anno; double base, fisso; List<Object[]> tratti = new ArrayList<>(); /** {lon, lat, euro} */ List<double[]> barriere = new ArrayList<>(); final Map<Long, Set<Long>> griglia = new HashMap<>(); }
  private static volatile Tariffe T;
  private static final double Q = .01;
  private static long cella(double x, double y) { return (long) Math.floor(x / Q) * 100_000L + (long) Math.floor(y / Q); }
  /** Legge le tariffe; quelle più vecchie di quelle in uso si ignorano. */
  public static void leggi(String json) {
    Map<String, Object> j = Json.obj(Json.parse(json)); Tariffe t = new Tariffe(); t.anno = (int) Json.num(j.get("anno"), 0); t.base = Json.num(j.get("base"), 0); t.fisso = Json.num(j.get("fisso"), 0); Tariffe ora = T; if (Json.num(j.get("v"), 0) != 1 || t.base <= 0 || ora != null && t.anno < ora.anno) return;
    for (Object o : Json.arr(j.get("tratti"))) { List<Object> x = Json.arr(o); t.tratti.add(new Object[]{Json.num(x.get(1), 0), Json.num(x.get(2), 0), Json.num(x.get(3), 0) != 0 || Boolean.TRUE.equals(x.get(3)), Geo.decode(Json.str(x.get(4), ""), 1e5)}); }
    for (Object o : Json.arr(j.get("barriere"))) { List<Object> x = Json.arr(o); t.barriere.add(new double[]{Json.num(x.get(1), 0), Json.num(x.get(2), 0), Json.num(x.get(3), 0)}); }
    for (int k = 0; k < t.tratti.size(); k++) { List<double[]> l = linea(t, k);
      for (int i = 1; i < l.size(); i++) { double[] a = l.get(i - 1), b = l.get(i); int n = Math.max(1, (int) Math.ceil(Geo.dist(a[0], a[1], b[0], b[1]) / 400)); for (int s = 0; s <= n; s++) t.griglia.computeIfAbsent(cella(a[1] + (b[1] - a[1]) * s / n, a[0] + (b[0] - a[0]) * s / n), z -> new LinkedHashSet<>()).add(k * 100_000L + i); } }
    T = t;
  }
  public static int anno() { Tariffe t = T; return t == null ? 0 : t.anno; }
  @SuppressWarnings("unchecked") private static List<double[]> linea(Tariffe t, int k) { return (List<double[]>) t.tratti.get(k)[3]; }
  /** Il tratto con una tariffa sua che passa da qui, oppure -1. */
  private static int quale(Tariffe t, double la, double lo) {
    int m = -1; double dm = 300; for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) { Set<Long> g = t.griglia.get(cella(lo + x * Q, la + y * Q)); if (g != null) for (long v : g) { int k = (int) (v / 100_000), i = (int) (v % 100_000); double[] a = linea(t, k).get(i - 1), b = linea(t, k).get(i); double d = Geo.project(la, lo, a[0], a[1], b[0], b[1])[1]; if (d < dm) { dm = d; m = k; } } } return m;
  }
  private static final Pattern LIBERE = Pattern.compile("^(A\\s?(2|19|29|34|5[0-5]|90|91)(\\D|$)|RA).*"), AUTOSTRADA = Pattern.compile("^A\\s?\\d.*"), A33 = Pattern.compile("^A\\s?33(\\D.*|$)"), A3 = Pattern.compile("^A\\s?(3|18)(\\D.*|$)");

  /** [tot] in euro, [e] quanto si è speso arrivati a ogni punto; [senza] se il percorso si paga ma non so quanto. */
  public static final class Conto { public double tot, km; public double[] e; public boolean stimata, senza; }
  /** [dentro] è vero per un ricalcolo fatto quando si era già entrati in autostrada: l'ingresso non si paga due volte. */
  public static Conto conta(Route r, boolean dentro) {
    int n = r.size(); Conto o = new Conto(); o.e = new double[n]; Tariffe t = T; if (!r.toll || t == null) { o.senza = r.toll; return o; }
    boolean segni = false; for (byte f : r.flags) if ((f & Route.PEDAGGIO) != 0) { segni = true; break; } double[] e = o.e; double s = 0, km = 0, uLa = 0, uLo = 0; int k = -2, im = -1, primo = -1; boolean visto = false, barriera = false; Set<Integer> fissi = new HashSet<>(), passate = new HashSet<>(); Map<Integer, Double> kmDi = new HashMap<>(); boolean[] alle = new boolean[n];
    for (int i = 1; i < n; i++) {
      double d = (r.cum[i] - r.cum[i - 1]) / 1000, la = (r.lat[i - 1] + r.lat[i]) / 2, lo = (r.lon[i - 1] + r.lon[i]) / 2; while (im + 1 < r.maneuvers.size() && r.maneuvers.get(im + 1).at <= r.cum[i - 1] + 1) im++;
      if (!visto || Geo.dist(uLa, uLo, la, lo) > 120 || d > .3) { k = quale(t, la, lo); uLa = la; uLo = lo; visto = true; } boolean forza = k >= 0 && (Boolean) t.tratti.get(k)[2], paga = segni && ((r.flags[i] & Route.PEDAGGIO) != 0 || forza); String ref = im >= 0 ? r.maneuvers.get(im).ref : "";
      if (!segni) { double v = d / Math.max(1e-6, (r.time[i] - r.time[i - 1]) / 3600); boolean a = AUTOSTRADA.matcher(ref).matches(); paga = v > 55 && (k >= 0 && (a || ref.isEmpty() || forza) || a && !LIBERE.matcher(ref).matches() && !(k < 0 && A3.matcher(ref).matches())); }
      if (paga && d > 0) {
        km += d; s += d * (k >= 0 ? (Double) t.tratti.get(k)[0] : t.base); if (k < 0 && A33.matcher(ref).matches()) o.stimata = true;
        if (k >= 0 && (Double) t.tratti.get(k)[1] != 0) { double x = kmDi.merge(k, d, Double::sum); if (x > 2 && fissi.add(k) && (!dentro || r.cum[i] > 3000)) s += (Double) t.tratti.get(k)[1]; }
        for (int b = 0; b < t.barriere.size(); b++) { double[] x = t.barriere.get(b); if (!passate.contains(b) && x[0] > Math.min(r.lon[i - 1], r.lon[i]) - .02 && x[0] < Math.max(r.lon[i - 1], r.lon[i]) + .02 && x[1] > Math.min(r.lat[i - 1], r.lat[i]) - .02 && x[1] < Math.max(r.lat[i - 1], r.lat[i]) + .02 && Geo.project(x[1], x[0], r.lat[i - 1], r.lon[i - 1], r.lat[i], r.lon[i])[1] < 800) { passate.add(b); s += x[2]; if (x[2] < 5) barriera = true; } }
      }
      e[i] = s; alle[i] = paga; if (paga && primo < 0) primo = i;
    }
    if (!segni) for (int i = 1; i < n; i++) if (alle[i]) r.flags[i] |= Route.PEDAGGIO; // serve a chi riprende questo percorso dopo una deviazione
    // l'ingresso in un'autostrada senza barriera di città aggiunge qualche chilometro convenzionale
    if (!dentro && !barriera && fissi.isEmpty() && km > 8) { for (int i = Math.max(0, primo); i < n; i++) e[i] += t.fisso; s += t.fisso; }
    if (s < .05) { o.e = new double[n]; o.senza = true; return o; } o.km = km; o.tot = Math.max(.1, Math.round(s * 10) / 10.0); double c = o.tot / s; for (int i = 0; i < n; i++) e[i] *= c; return o;
  }
  /** Quanto si è pagato arrivati a [at] metri dall'inizio. */
  public static double finoA(Conto p, Route r, double at) { if (p.tot == 0) return 0; return Geo.lungo(r.cum, p.e, at); }
}
