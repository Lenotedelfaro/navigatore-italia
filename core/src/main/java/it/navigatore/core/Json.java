package it.navigatore.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lettore e scrittore JSON minimo, senza dipendenze. */
public final class Json {
  private final String s;
  private int i;

  private Json(String s) { this.s = s; }

  public static Object parse(String s) {
    Json j = new Json(s);
    return j.value();
  }

  @SuppressWarnings("unchecked")
  public static Map<String, Object> obj(Object o) { return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>(); }
  @SuppressWarnings("unchecked")
  public static List<Object> arr(Object o) { return o instanceof List ? (List<Object>) o : new ArrayList<>(); }
  public static double num(Object o, double d) { return o instanceof Number ? ((Number) o).doubleValue() : d; }
  public static String str(Object o, String d) { return o == null ? d : o.toString(); }
  public static boolean bool(Object o) { return Boolean.TRUE.equals(o); }

  private void ws() { while (i < s.length() && s.charAt(i) <= ' ') i++; }

  private Object value() {
    ws();
    if (i >= s.length()) throw new IllegalArgumentException("JSON vuoto");
    char c = s.charAt(i);
    if (c == '{') {
      Map<String, Object> m = new LinkedHashMap<>();
      i++; ws();
      if (s.charAt(i) == '}') { i++; return m; }
      while (true) {
        ws(); String k = string(); ws(); expect(':');
        m.put(k, value()); ws();
        if (s.charAt(i) == ',') { i++; continue; }
        expect('}'); return m;
      }
    }
    if (c == '[') {
      List<Object> l = new ArrayList<>();
      i++; ws();
      if (s.charAt(i) == ']') { i++; return l; }
      while (true) {
        l.add(value()); ws();
        if (s.charAt(i) == ',') { i++; continue; }
        expect(']'); return l;
      }
    }
    if (c == '"') return string();
    if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
    if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
    if (s.startsWith("null", i)) { i += 4; return null; }
    int a = i;
    while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
    if (a == i) throw new IllegalArgumentException("JSON non valido alla posizione " + i);
    return Double.valueOf(s.substring(a, i));
  }

  private void expect(char c) {
    if (s.charAt(i) != c) throw new IllegalArgumentException("JSON: atteso " + c + " alla posizione " + i);
    i++;
  }

  private String string() {
    expect('"');
    StringBuilder b = new StringBuilder();
    while (true) {
      char c = s.charAt(i++);
      if (c == '"') return b.toString();
      if (c != '\\') { b.append(c); continue; }
      c = s.charAt(i++);
      switch (c) {
        case 'n': b.append('\n'); break;
        case 't': b.append('\t'); break;
        case 'r': b.append('\r'); break;
        case 'b': b.append('\b'); break;
        case 'f': b.append('\f'); break;
        case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break;
        default: b.append(c);
      }
    }
  }

  public static String write(Object o) {
    StringBuilder b = new StringBuilder();
    write(b, o);
    return b.toString();
  }

  private static void write(StringBuilder b, Object o) {
    if (o == null) b.append("null");
    else if (o instanceof Map) {
      b.append('{'); boolean f = true;
      for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
        if (!f) b.append(','); f = false;
        write(b, e.getKey().toString()); b.append(':'); write(b, e.getValue());
      }
      b.append('}');
    } else if (o instanceof Iterable) {
      b.append('['); boolean f = true;
      for (Object x : (Iterable<?>) o) { if (!f) b.append(','); f = false; write(b, x); }
      b.append(']');
    } else if (o instanceof Double) {
      double d = (Double) o;
      if (d == Math.rint(d) && Math.abs(d) < 1e15) b.append((long) d); else b.append(d);
    } else if (o instanceof Number || o instanceof Boolean) b.append(o);
    else {
      b.append('"');
      String t = o.toString();
      for (int k = 0; k < t.length(); k++) {
        char c = t.charAt(k);
        if (c == '"' || c == '\\') b.append('\\').append(c);
        else if (c < 32) b.append(String.format("\\u%04x", (int) c));
        else b.append(c);
      }
      b.append('"');
    }
  }
}
