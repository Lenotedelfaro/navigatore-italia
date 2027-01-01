import it.navigatore.core.*;
import java.nio.file.*;
import java.util.*;

/** Gli stessi casi di copia.mjs, con il motore nativo. */
public class ConfrontaCopia {
  static String ord(Object x) { if (x == null) return "null"; if (x instanceof List) { StringJoiner j = new StringJoiner(",", "[", "]"); for (Object o : (List<?>) x) j.add(ord(o)); return j.toString(); } if (x instanceof Map) { StringJoiner j = new StringJoiner(",", "{", "}"); for (Map.Entry<?, ?> e : new TreeMap<>((Map<?, ?>) x).entrySet()) j.add(e.getKey() + ":" + ord(e.getValue())); return j.toString(); } if (x instanceof Number) { double v = Math.round(((Number) x).doubleValue() * 1000) / 1000.0; return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v); } return x.toString(); }
  static Map<String, Object> o(Object x) { return x == null ? null : Json.obj(x); }
  public static void main(String[] a) throws Exception {
    Path d = Paths.get(a[0]); List<String> out = new ArrayList<>();
    for (Object q : Json.arr(Json.parse(new String(Files.readAllBytes(d.resolve("copia.json")), "UTF-8")))) { List<Object> c = Json.arr(q); Map<String, Object> u = Copia.unisci(o(c.get(0)), o(c.get(1))); u = Json.obj(Json.parse(Json.write(u))); out.add(ord(u)); out.add(ord(Copia.unisci(u, o(c.get(2))))); out.add(String.join(",", Copia.mancanti(u, "0000000000000001", "app", Arrays.asList("sud")))); }
    Files.write(d.resolve("nativo-copia.txt"), (String.join("\n", out) + "\n").getBytes("UTF-8"));
  }
}
