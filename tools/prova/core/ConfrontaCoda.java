import it.navigatore.core.*;
import java.nio.file.*;
import java.util.*;

/** Gli stessi conti di coda.mjs, con il motore nativo. */
public class ConfrontaCoda {
  static List<String> out = new ArrayList<>();
  static void riga(Object... x) { StringJoiner j = new StringJoiner(" | "); for (Object o : x) j.add(String.valueOf(o)); out.add(j.toString()); }
  static String r1(double x) { double v = new java.math.BigDecimal(x).setScale(1, java.math.RoundingMode.HALF_UP).doubleValue(); return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v); }
  static String n(Route r) { return r1(r.meters) + " " + r1(r.seconds) + " " + r.ref + "/" + r.via + " " + (r.toll ? 1 : 0); }
  static String g(double[] d) { return d == null ? "null" : r1(d[0]) + " " + r1(d[1]); }
  static double at(double x) { return x; }
  public static void main(String[] a) throws Exception {
    Path d = Paths.get(a[0]); List<Route> P = Confronta.percorsi(d); for (Route r : P) r.finish(); int N = P.size();
    for (int i = 0; i < N; i++) { Route r = P.get(i); double at = r.meters * .3; Route q = Coda.resto(r, at, 1234), t = Coda.tra(r, at, r.meters); StringJoiner s = new StringJoiner(","); for (Itinerari.Strada x : Itinerari.strade(q, 6)) s.add(x.nome + r1(x.metri));
      riga("resto", i, n(q), q.size(), q.maneuvers.size(), r1(Itinerari.quota(q)[0] * 1000), s); riga("tra", i, r1(t.meters), t.size(), Coda.stessa(t, q));
      Route b = P.get((i + 1) % N), so = Itinerari.somma(r, b); riga("somma", i, n(so), r1(Itinerari.quota(so)[0] * 1000), Itinerari.curve(r) + Itinerari.curve(b)); riga("diverso", i, g(Coda.diverso(r, b)), g(Coda.diverso(b, r)), Coda.bivio(b, r) < 0 ? "null" : r1(Coda.bivio(b, r))); riga("nome", i, Coda.nome(b, Coda.diverso(b, r)));
      Route mia = new Route(Arrays.asList(new double[]{0, 0}, new double[]{0, 1})); mia.code.add(new double[]{100, 50}); mia.code.add(new double[]{r.meters * .2, 400}); mia.code.add(new double[]{r.meters * .4, 200}); mia.delay = 300 + i; Coda.Fila p = Coda.peggiore(mia, r, at); riga("peggiore", i, p.minuti, Coda.sulla(p.dove), Coda.perLa(p.dove), r1(p.fra));
      List<double[]> scia = new ArrayList<>(); for (double m = Math.min(1500, r.meters); m > 0; m -= 20) { double[] x = StreetNames.pointAt(r, m); scia.add(new double[]{x[0], x[1]}); } double v = StreetNames.pointAt(r, 1)[2]; List<double[]> no = new ArrayList<>(); riga("indietro", i, Avanti.gira(r, v, no), Avanti.gira(r, (v + 180) % 360, no), Avanti.gira(r, v, scia), r1(Avanti.ripassa(r, scia))); }
    for (int k = 0; k < N; k++) { Route r = P.get(k); double at = r.meters * .1; List<String> chieste = new ArrayList<>(); int kk = k; double[] p = StreetNames.pointAt(r, at);
      Coda.Esito e = Coda.guarda(r, at, new double[]{p[0], p[1]}, 90, (da, aa, dir) -> { chieste.add(r1(da[0] * 1e4) + " " + r1(da[1] * 1e4) + " " + r1(aa[0] * 1e4) + " " + r1(aa[1] * 1e4) + " " + Math.round(dir)); Route f = P.get((kk + 1) % N); f = Coda.resto(f, 0, f.seconds); return chieste.size() == 1 ? kk % 3 == 0 ? Arrays.asList(f, Coda.resto(r, at, 999)) : Arrays.asList(f) : chieste.size() == 2 ? Arrays.asList(Coda.resto(r, at, 500)) : new ArrayList<>(); });
      riga("guarda", k, e.mia == null ? "null" : n(e.mia), e.altre.size(), chieste.size(), chieste.get(0), chieste.size() > 1 ? chieste.get(1) : ""); }
    Files.write(d.resolve("nativo-k.txt"), (String.join("\n", out) + "\n").getBytes("UTF-8")); System.out.println(out.size() + " righe");
  }
}
