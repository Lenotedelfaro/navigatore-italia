import it.navigatore.core.*;
import java.nio.file.*;
import java.util.*;

/** Gli stessi conti di confronta.mjs, con il motore nativo. */
public class Confronta {
  static List<String> out = new ArrayList<>();
  static void riga(Object... x) { StringJoiner j = new StringJoiner(" | "); for (Object o : x) j.add(String.valueOf(o)); out.add(j.toString()); }
  static String n(double x) { double v = Math.round(x * 1000) / 1000.0; return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v); }
  /** I percorsi inventati da confronta.mjs. */
  static List<Route> percorsi(Path d) throws Exception { List<Route> l = new ArrayList<>();
    for (Object o : Json.arr(Json.parse(new String(Files.readAllBytes(d.resolve("percorsi.json")), "UTF-8")))) {
      Map<String, Object> j = Json.obj(o); List<double[]> p = new ArrayList<>(); for (Object x : Json.arr(j.get("pts"))) p.add(new double[]{Json.num(Json.arr(x).get(1), 0), Json.num(Json.arr(x).get(0), 0)}); Route r = new Route(p); List<Object> t = Json.arr(j.get("time")), li = Json.arr(j.get("limit")), mo = Json.arr(j.get("mot")), ca = Json.arr(j.get("casello"));
      for (int i = 0; i < r.size(); i++) { r.time[i] = Json.num(t.get(i), 0); r.limit[i] = (short) Json.num(li.get(i), 0); if (!mo.isEmpty() && Json.num(mo.get(i), 0) != 0) r.flags[i] |= Route.AUTOSTRADA; if (!ca.isEmpty() && Json.bool(ca.get(i))) r.flags[i] |= Route.PEDAGGIO; }
      for (Object x : Json.arr(j.get("man"))) { Map<String, Object> m = Json.obj(x); Maneuver k = new Maneuver(Maneuver.Type.valueOf(Json.str(m.get("tipo"), "").toUpperCase()), (int) Json.num(m.get("idx"), 0)); k.at = Json.num(m.get("at"), 0); k.ref = Json.str(m.get("ref"), ""); k.street = Json.str(m.get("via"), ""); r.maneuvers.add(k); }
      r.motorway = !mo.isEmpty(); r.toll = Json.bool(j.get("pedaggio")); r.meters = Json.num(j.get("metri"), 0); r.seconds = Json.num(j.get("secondi"), 0); r.ref = Json.str(j.get("ref"), ""); l.add(r);
    }
    return l;
  }
  public static void main(String[] a) throws Exception {
    Path d = Paths.get(a[0]); Pedaggi.leggi(new String(Files.readAllBytes(d.resolve("tariffe.json")), "UTF-8")); List<Route> l = percorsi(d);
    for (int i = 0; i < l.size(); i++) { Route r = l.get(i); Tornanti.Curve c = new Tornanti.Curve(r, false); c.avanti(0); StringJoiner s = new StringJoiner("; ");
      for (Tornanti.Curva x : c.tutte()) s.add(x.tipo + " " + (x.destra ? "destra" : "sinistra") + " " + Math.round(x.da) + " " + Math.round(x.a) + " " + Math.round(x.dove) + " " + Math.round(x.giro) + " " + Math.round(x.raggio) + " " + (x.quanti > 0 ? x.numero + "," + x.quanti : "")); riga(i, "curve", s);
      Tornanti.Avvisi av = new Tornanti.Avvisi(); double t = 0; for (int at = 0; at < Math.min(r.meters, 9000); at += 25) { t += 1000; Tornanti.Avviso x = av.guarda(c, at, 25, t, false); if (x != null) riga(i, "avviso", at, String.join(", ", Tornanti.scritta(x.c, x.d)), x.di); }
      s = new StringJoiner("; "); for (Itinerari.Strada x : Itinerari.strade(r, 6)) s.add(x.nome + " " + Math.round(x.metri)); riga(i, "strade", s, Itinerari.inBreve(r, 22));
      double[] q = Itinerari.quota(r), z = Itinerari.dentro(r, true); riga(i, "conti", n(q[0]), Math.round(q[1]), Math.round(z[0]) + "," + Math.round(z[1]), Itinerari.curve(r));
      Pedaggi.Conto p = Pedaggi.conta(r, false); riga(i, "pedaggio", n(p.tot), n(p.km), p.stimata, n(Pedaggi.finoA(p, r, r.meters * .4)), n(Pedaggi.conta(r, true).tot)); }
    for (int i = 0; i + 4 <= l.size(); i += 4) for (String peso : new String[]{"tempo", "equilibrio", "spesa"}) { List<Itinerari.Voce> v = new ArrayList<>(); for (int k = 0; k < 4; k++) v.add(new Itinerari.Voce(l.get(i + k), k == 2 ? Double.NaN : l.get(i + k).meters / 1000 * .12, 0, false)); v.add(v.get(0));
      StringJoiner s = new StringJoiner("; "); for (Itinerari.Scelta x : Itinerari.scegli(v, peso)) s.add(x.k + "," + x.nome + "," + x.anche + "," + l.indexOf(x.x.r)); riga(i, "scelta", peso, s); }
    for (int i = 0; i < 40; i++) { Route r = l.get(i), u = l.get((i + 1) % 40); int k = (int) Math.floor(r.size() * (.5 + i / 80.0)); List<double[]> p = new ArrayList<>(); for (int x = 0; x < k; x++) p.add(new double[]{r.lat[x], r.lon[x]}); if (i % 2 == 0) for (int x = 0; x < 40; x++) p.add(new double[]{u.lat[x], u.lon[x]});
      Route b = new Route(p); riga(i, "comune", n(Itinerari.comune(r, b)), Itinerari.uguali(r, b, .88), Itinerari.uguali(r, b, .5)); }
    Tornanti.Prendi prendi = u -> { String[] x = u.replace(".png", "").split("/"); return Files.readAllBytes(d.resolve("tessere/" + x[x.length - 2] + "-" + x[x.length - 1] + ".png")); };
    for (int i = 0; i < 40; i++) for (Tornanti.Discesa c : Tornanti.discese(l.get(i), 0, l.get(i).meters + 1, prendi)) riga(i, "discesa", Math.round(c.da), Math.round(c.a), c.pendenza, Tornanti.frasePendio(c, 300), String.join(", ", Tornanti.scrittaPendio(c, 300)));
    Files.write(d.resolve("nativo.txt"), (String.join("\n", out) + "\n").getBytes("UTF-8"));
  }
}
