package it.navigatore.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** La copia di viaggi e statistiche nello spazio dell'app su Google Drive. Due copie diventano una, e il risultato è lo stesso in qualunque ordine arrivino. La pagina web ha gli stessi conti in copia.js. */
public final class Copia {
  private Copia() {}
  public static final int VIAGGI = 1000, TOLTI = 3000;
  private static final Pattern ID = Pattern.compile("[0-9a-f]{12}"), DISP = Pattern.compile("[0-9a-f]{16}|file"), MESE = Pattern.compile("\\d{4}-\\d{2}"), COMUNE = Pattern.compile("[1-9]\\d{0,4}"), ZONA = Pattern.compile("[a-z-]{2,30}");
  private static final String[] NEL_MESE = {"m", "a", "u", "e", "p", "s", "v", "x"}, NEL_COMUNE = {"m", "n", "u"};

  private static double n(Map<String, Object> x, String k) { double v = Json.num(x.get(k), 0); return v > 0 && v < 1e14 ? v : 0; }
  private static String s(Map<String, Object> x, String k, int max) { Object v = x.get(k); String t = v instanceof String ? (String) v : ""; return t.length() > max ? t.substring(0, max) : t; }

  /** Un viaggio con i soli campi conosciuti; null se non torna. */
  static Map<String, Object> viaggio(Map<String, Object> v) {
    String id = s(v, "id", 20), m = s(v, "m", 10); double i = n(v, "i"), f = n(v, "f"), k = n(v, "k");
    if (!ID.matcher(id).matches() || !(m.equals("auto") || m.equals("moto") || m.equals("piedi")) || i <= 0 || f < i || k <= 0 || k >= 5e6) return null;
    Map<String, Object> o = new LinkedHashMap<>(); o.put("id", id); o.put("i", i); o.put("f", f); o.put("m", m); o.put("k", (double) Math.round(k)); o.put("s", (double) Math.round(n(v, "s"))); o.put("x", (double) Math.round(n(v, "x")));
    o.put("da", s(v, "da", 120)); o.put("a", s(v, "a", 120)); o.put("ca", s(v, "ca", 60)); o.put("cb", s(v, "cb", 60)); o.put("p", s(v, "p", 20000)); return o;
  }
  /** Dello stesso viaggio vale quello con i nomi più completi: la via arriva dopo il comune. */
  private static boolean meglio(Map<String, Object> q, Map<String, Object> p) { String a = "" + q.get("da") + q.get("a"), b = "" + p.get("da") + p.get("a"); return a.length() != b.length() ? a.length() > b.length() : a.compareTo(b) > 0; }

  private static Map<String, Object> campi(Map<String, Object> o, Pattern chiave, String[] campi) {
    Map<String, Object> r = new TreeMap<>(); for (Map.Entry<String, Object> e : o.entrySet()) { if (!chiave.matcher(e.getKey()).matches() || !(e.getValue() instanceof Map)) continue; Map<String, Object> x = Json.obj(e.getValue()), y = new LinkedHashMap<>(); for (String c : campi) { double v = n(x, c); if (v > 0) y.put(c, v); } if (!y.isEmpty()) r.put(e.getKey(), y); } return r;
  }
  /** Le statistiche di un dispositivo: [t] quando sono cambiate, [dal] quando sono state azzerate, in millisecondi. */
  public static Map<String, Object> diario(Map<String, Object> d) { Map<String, Object> o = new LinkedHashMap<>(); o.put("t", n(d, "t")); o.put("dal", n(d, "dal")); o.put("mesi", campi(Json.obj(d.get("mesi")), MESE, NEL_MESE)); o.put("comuni", campi(Json.obj(d.get("comuni")), COMUNE, NEL_COMUNE)); return o; }
  private static double strada(Map<String, Object> d) { double t = 0; for (Object x : Json.obj(d.get("mesi")).values()) t += n(Json.obj(x), "m") + n(Json.obj(x), "p"); return t; }

  public static Map<String, Object> unisci(Map<String, Object> a, Map<String, Object> b) {
    List<Map<String, Object>> due = new ArrayList<>(); if (a != null) due.add(a); if (b != null) due.add(b);
    double vuoto = 0, azzerato = 0; for (Map<String, Object> x : due) { vuoto = Math.max(vuoto, n(x, "vuoto")); azzerato = Math.max(azzerato, n(x, "azzerato")); }
    // viaggi cancellati: [vuoto] è quando si è cancellato tutto lo storico
    TreeMap<String, Double> tolti = new TreeMap<>(); for (Map<String, Object> x : due) { Map<String, Object> l = Json.obj(x.get("tolti")); for (String id : l.keySet()) { double t = n(l, id); if (ID.matcher(id).matches() && t > vuoto) tolti.merge(id, t, Math::max); } }
    if (tolti.size() > TOLTI) { List<String> l = new ArrayList<>(tolti.keySet()); l.sort((p, q) -> { int c = Double.compare(tolti.get(q), tolti.get(p)); return c != 0 ? c : p.compareTo(q); }); for (String id : l.subList(TOLTI, l.size())) tolti.remove(id); }
    Map<String, Map<String, Object>> v = new LinkedHashMap<>(); for (Map<String, Object> x : due) for (Object y : Json.arr(x.get("viaggi"))) { Map<String, Object> q = viaggio(Json.obj(y)); if (q == null || tolti.containsKey(q.get("id")) || n(q, "f") <= vuoto) continue; Map<String, Object> p = v.get(q.get("id")); if (p == null || meglio(q, p)) v.put((String) q.get("id"), q); }
    List<Map<String, Object>> viaggi = new ArrayList<>(v.values()); viaggi.sort((p, q) -> { int c = Double.compare(n(q, "i"), n(p, "i")); return c != 0 ? c : ((String) p.get("id")).compareTo((String) q.get("id")); }); if (viaggi.size() > VIAGGI) viaggi = new ArrayList<>(viaggi.subList(0, VIAGGI));
    // ogni dispositivo ha le sue statistiche: vale la copia più recente, e quelle di prima dell'azzeramento spariscono
    Map<String, Object> diari = new TreeMap<>(); for (Map<String, Object> x : due) for (Map.Entry<String, Object> e : Json.obj(x.get("diari")).entrySet()) { if (!DISP.matcher(e.getKey()).matches()) continue; Map<String, Object> q = diario(Json.obj(e.getValue())), p = Json.obj(diari.get(e.getKey())); if (n(q, "dal") < azzerato || Json.obj(q.get("mesi")).isEmpty()) continue; if (p.isEmpty() || n(q, "t") > n(p, "t") || n(q, "t") == n(p, "t") && strada(q) > strada(p)) diari.put(e.getKey(), q); }
    // delle mappe si tiene solo l'elenco, per proporre di riscaricarle
    Map<String, Object> zone = new TreeMap<>(); for (Map<String, Object> x : due) for (Map.Entry<String, Object> e : Json.obj(x.get("zone")).entrySet()) { if (!DISP.matcher(e.getKey()).matches()) continue; Map<String, Object> q = Json.obj(e.getValue()), p = Json.obj(zone.get(e.getKey())); if (!p.isEmpty() && n(q, "t") <= n(p, "t")) continue; java.util.TreeSet<String> l = new java.util.TreeSet<>(); for (Object z : Json.arr(q.get("l"))) if (z instanceof String && ZONA.matcher((String) z).matches() && l.size() < 40) l.add((String) z); Map<String, Object> y = new LinkedHashMap<>(); y.put("t", n(q, "t")); y.put("che", "web".equals(q.get("che")) ? "web" : "app"); y.put("l", new ArrayList<Object>(l)); zone.put(e.getKey(), y); }
    Map<String, Object> o = new LinkedHashMap<>(); o.put("vuoto", vuoto); o.put("azzerato", azzerato); o.put("tolti", new TreeMap<String, Object>(tolti)); o.put("viaggi", new ArrayList<Object>(viaggi)); o.put("diari", diari); o.put("zone", zone); return o;
  }
  /** Le zone scaricate su altri dispositivi dello stesso tipo e non su questo. */
  public static List<String> mancanti(Map<String, Object> copia, String disp, String che, List<String> qui) { java.util.TreeSet<String> l = new java.util.TreeSet<>(); for (Map.Entry<String, Object> e : Json.obj(copia == null ? null : copia.get("zone")).entrySet()) { Map<String, Object> x = Json.obj(e.getValue()); if (!e.getKey().equals(disp) && che.equals(x.get("che"))) for (Object z : Json.arr(x.get("l"))) l.add(String.valueOf(z)); } l.removeAll(qui); return new ArrayList<>(l); }
}
