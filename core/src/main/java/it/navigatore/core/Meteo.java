package it.navigatore.core;

import java.util.List;
import java.util.Map;

/** Avviso di neve e ghiaccio lungo il percorso, da Open-Meteo. */
public final class Meteo {
  private Meteo() {}

  /** Frase di avviso, vuota se non c'è nulla da segnalare. Chiamata di rete. */
  public static String check(Route r, long nowMs) throws Exception {
    int n = r.meters < 20000 ? 1 : r.meters < 80000 ? 3 : 5;
    StringBuilder la = new StringBuilder(), lo = new StringBuilder();
    double[] t = new double[n];
    for (int i = 0; i < n; i++) {
      double at = r.meters * (i + 0.5) / n;
      double[] p = StreetNames.pointAt(r, at);
      t[i] = r.seconds * at / Math.max(1, r.meters);
      la.append(i > 0 ? "," : "").append(Math.round(p[0] * 1000) / 1000.0); lo.append(i > 0 ? "," : "").append(Math.round(p[1] * 1000) / 1000.0);
    }
    String j = Http.get("https://api.open-meteo.com/v1/forecast?latitude=" + la + "&longitude=" + lo + "&hourly=temperature_2m,snowfall,precipitation&forecast_days=2&timeformat=unixtime", 8000);
    return parse(j, t, nowMs);
  }

  public static String parse(String json, double[] offset, long nowMs) {
    Object o = Json.parse(json);
    List<Object> l = o instanceof List ? Json.arr(o) : java.util.Collections.singletonList(o);
    boolean snow = false, ice = false;
    for (int i = 0; i < l.size() && i < offset.length; i++) {
      Map<String, Object> h = Json.obj(Json.obj(l.get(i)).get("hourly"));
      List<Object> ts = Json.arr(h.get("time")), te = Json.arr(h.get("temperature_2m")), sn = Json.arr(h.get("snowfall")), pr = Json.arr(h.get("precipitation"));
      double when = nowMs / 1000.0 + offset[i];
      for (int k = 0; k < ts.size(); k++) {
        if (Math.abs(Json.num(ts.get(k), 0) - when) > 1800) continue;
        if (Json.num(sn.get(k), 0) > 0) snow = true;
        else if (Json.num(te.get(k), 99) <= 1 && Json.num(pr.get(k), 0) > 0) ice = true;
      }
    }
    return snow ? "Possibile neve lungo il percorso." : ice ? "Possibile ghiaccio lungo il percorso." : "";
  }
}
