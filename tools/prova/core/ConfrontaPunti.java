import it.navigatore.core.*;
import java.nio.file.*;
import java.util.*;

/** Gli stessi punti di punti.mjs, con il motore nativo; se ci sono, apre anche i quadrati veri. */
public class ConfrontaPunti {
  public static void main(String[] a) throws Exception {
    Path d = Paths.get(a[0]); Map<String, Object> j = Json.obj(Json.parse(new String(Files.readAllBytes(d.resolve("punti.json")), "UTF-8"))); StringBuilder b = new StringBuilder(); int g = 0;
    for (Object q : Json.arr(j.get("prove"))) { Map<String, Object> z = Json.obj(q); List<Punti.Punto> l = new ArrayList<>(); Map<Punti.Punto, Integer> n = new IdentityHashMap<>();
      for (Object y : Json.arr(z.get("l"))) { List<Object> v = Json.arr(y); Punti.Punto p = new Punti.Punto(v.get(0).toString(), Json.num(v.get(7), 0), Json.num(v.get(8), 0), ""); p.x0 = Json.num(v.get(1), 0); p.y0 = Json.num(v.get(2), 0); p.m = Json.num(v.get(3), 0); p.accesa = Json.bool(v.get(4)); p.solo = Json.bool(v.get(5)); p.testo = v.get(6).toString(); p.at = Json.num(v.get(9), 0); n.put(p, l.size()); l.add(p); }
      StringJoiner o = new StringJoiner(" "); o.add("" + g); for (Punti.Gruppo y : Punti.raduna(l, (int) Json.num(z.get("max"), 0), 42)) { StringJoiner t = new StringJoiner("+"); for (Punti.Punto p : y.tutti) t.add("" + n.get(p)); o.add(y.k + t); } b.append(o).append('\n');
      o = new StringJoiner(" "); o.add("" + g++); for (Punti.Punto p : Punti.sfoltisci(l, 45)) o.add("" + n.get(p)); b.append(o).append('\n'); }
    for (Object o : Json.arr(j.get("O"))) b.append(o).append(" = ").append(Punti.orari(o.toString())).append('\n'); Files.write(d.resolve("nativo-p.txt"), b.toString().getBytes("UTF-8"));
    if (a.length > 1) { Map<String, Object> celle = Json.obj(Json.obj(Json.parse(new String(Files.readAllBytes(Paths.get(a[1], "indice.json")), "UTF-8"))).get("celle")); for (Path f : Files.newDirectoryStream(Paths.get(a[1]), "*.gz")) { long t0 = System.nanoTime(); List<Punti.Punto> l = Punti.apri(new String(new java.util.zip.GZIPInputStream(Files.newInputStream(f)).readAllBytes(), "UTF-8")); Map<String, Integer> c = new TreeMap<>(); for (Punti.Punto p : l) c.merge(p.k, 1, Integer::sum); System.out.println(f.getFileName() + ": " + l.size() + " punti, nell'indice " + celle.get(f.getFileName().toString().replace(".gz", "")) + ", " + (System.nanoTime() - t0) / 1000000 + " ms " + c); } }
  }
}
