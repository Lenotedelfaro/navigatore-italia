package it.navigatore.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Un percorso calcolato, qualunque sia il motore che lo ha prodotto. */
public final class Route {
  public static final int STERRATO = 1, PEDAGGIO = 2, AUTOSTRADA = 4, TRAGHETTO = 8;

  public double[] lat, lon;
  /** Metri dall'inizio, per ogni punto. */
  public double[] cum;
  /** Secondi dall'inizio, per ogni punto. */
  public double[] time;
  /** Limite in km/h del tratto che arriva al punto, 0 se ignoto. */
  public short[] limit;
  /** Caratteristiche del tratto che arriva al punto. */
  public byte[] flags;
  public List<Maneuver> maneuvers = new ArrayList<>();
  public double meters, seconds;
  /** Ritardo dovuto al traffico, in secondi; -1 se il traffico non è noto. */
  public double delay = -1;
  public double ascent;
  public double unpavedMeters;
  /** I tempi tengono già conto dell'ora. */
  public boolean adattato;
  /** Quota del percorso su strade di cui si conosce la velocità vera, fra 0 e 1. */
  public double noti;
  public boolean toll, motorway, ferry, offline;
  /** Strada principale, per esempio A1 oppure Via Emilia. */
  public String via = "", ref = "";
  public String label = "";
  /** Le code segnalate dal servizio con il traffico: {metri dall'inizio, secondi persi}. Vuoto se non si sono chieste. */
  public List<double[]> code = new ArrayList<>();
  /** Con una sosta, le due strade di cui è fatto il viaggio; null se è una strada sola. Tempi, metri e pedaggi sono la somma. */
  public Route[] tratti;
  /** Quanto vale per chi guida, in secondi; negativo se nessuno l'ha pesato. */
  public double peso = -1;

  public Route(List<double[]> pts) {
    int n = pts.size();
    lat = new double[n]; lon = new double[n]; cum = new double[n]; time = new double[n];
    limit = new short[n]; flags = new byte[n];
    for (int i = 0; i < n; i++) {
      lat[i] = pts.get(i)[0]; lon[i] = pts.get(i)[1];
      if (i > 0) cum[i] = cum[i - 1] + Geo.dist(lat[i - 1], lon[i - 1], lat[i], lon[i]);
    }
    meters = n == 0 ? 0 : cum[n - 1];
  }

  public int size() { return lat.length; }

  /** Da chiamare dopo aver riempito manovre e caratteristiche. */
  public void finish() {
    unpavedMeters = 0;
    for (int i = 1; i < size(); i++) {
      double d = cum[i] - cum[i - 1];
      if ((flags[i] & STERRATO) != 0) unpavedMeters += d;
      if ((flags[i] & PEDAGGIO) != 0) toll = true;
      if ((flags[i] & AUTOSTRADA) != 0) motorway = true;
      if ((flags[i] & TRAGHETTO) != 0) ferry = true;
    }
    for (Maneuver m : maneuvers) m.at = cum[Math.max(0, Math.min(size() - 1, m.index))];
    summarize();
  }

  /** Ricava la strada principale dalle manovre. */
  public void summarize() {
    Map<String, Double> len = new LinkedHashMap<>();
    Map<String, String> refs = new LinkedHashMap<>();
    for (int i = 0; i < maneuvers.size(); i++) {
      Maneuver m = maneuvers.get(i);
      double d = (i + 1 < maneuvers.size() ? maneuvers.get(i + 1).at : meters) - m.at;
      String k = !m.ref.isEmpty() ? m.ref : m.street;
      if (k.isEmpty()) continue;
      len.merge(k, d, Double::sum);
      if (!m.ref.isEmpty()) refs.put(k, m.ref);
    }
    double best = 0; via = ""; ref = "";
    for (Map.Entry<String, Double> e : len.entrySet())
      if (e.getValue() > best) { best = e.getValue(); via = e.getKey(); ref = refs.getOrDefault(e.getKey(), ""); }
  }

  /** Quota di percorso in comune con un altro, fra 0 e 1. */
  public double overlap(Route o) {
    int hit = 0, tot = 0;
    double step = Math.max(50, meters / 120), next = 0;
    for (int i = 0; i < size(); i++) {
      if (cum[i] < next) continue;
      next = cum[i] + step; tot++;
      for (int j = 1; j < o.size(); j++) {
        if (Math.abs(o.lat[j] - lat[i]) > 0.02 && Math.abs(o.lat[j - 1] - lat[i]) > 0.02) continue;
        if (Geo.project(lat[i], lon[i], o.lat[j - 1], o.lon[j - 1], o.lat[j], o.lon[j])[1] < 25) { hit++; break; }
      }
    }
    return tot == 0 ? 0 : (double) hit / tot;
  }

  /** Distanza di un punto dai primi metri del percorso. */
  public double vicino(double la, double lo, double entro) {
    double d = 1e9; for (int i = 1; i < size() && cum[i - 1] <= entro; i++) d = Math.min(d, Geo.project(la, lo, lat[i - 1], lon[i - 1], lat[i], lon[i])[1]);
    return d;
  }

  public String toGeoJson() {
    StringBuilder b = new StringBuilder("{\"type\":\"Feature\",\"properties\":{},\"geometry\":{\"type\":\"LineString\",\"coordinates\":[");
    for (int i = 0; i < size(); i++) b.append(i > 0 ? "," : "").append('[').append(r(lon[i])).append(',').append(r(lat[i])).append(']');
    return b.append("]}}").toString();
  }

  private static double r(double v) { return Math.round(v * 1e6) / 1e6; }
}
