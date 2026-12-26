package it.navigatore.core;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Legge gli orari di apertura scritti come in OpenStreetMap. Se c'è qualcosa che non capisce lo dice, senza indovinare. */
public final class Aperture {
  public static final int CHIUSO = 0, APERTO = 1, IGNOTO = -1;
  private static final String G = "(?:Mo|Tu|We|Th|Fr|Sa|Su|PH|SH)";
  private static final String GIORNI = G + "(?:-" + G + ")?(?:\\s*,\\s*" + G + "(?:-" + G + ")?)*";
  private static final String ORA = "\\d{1,2}:\\d\\d\\s*-\\s*\\d{1,2}:\\d\\d";
  private static final Pattern REGOLA = Pattern.compile("^(?:(" + GIORNI + ")\\s*:?\\s*)?((?:" + ORA + ")(?:\\s*,\\s*" + ORA + ")*|off|closed|24/7|00:00-24:00)?$");
  private static final String[] SETTIMANA = {"Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"};

  private Aperture() {}

  /** Feste nazionali, compresa Pasquetta. */
  public static boolean festa(Calendar c) {
    int m = c.get(Calendar.MONTH) + 1, g = c.get(Calendar.DAY_OF_MONTH), a = c.get(Calendar.YEAR);
    switch (m * 100 + g) { case 101: case 106: case 425: case 501: case 602: case 815: case 1004: case 1101: case 1208: case 1225: case 1226: return true; default: }
    int x = a % 19, b = a / 100, d = a % 100, e = b / 4, f = b % 4, h = (b + 8) / 25, i = (b - h + 1) / 3, j = (19 * x + b - e - i + 15) % 30, k = d / 4, l = d % 4, n = (32 + 2 * f + 2 * k - j - l) % 7, o = (x + 11 * j + 22 * n) / 451, p = j + n - 7 * o + 114;
    Calendar q = (Calendar) c.clone(); q.add(Calendar.DAY_OF_MONTH, -1);
    boolean pasqua = m == p / 31 && g == p % 31 + 1, pasquetta = q.get(Calendar.MONTH) + 1 == p / 31 && q.get(Calendar.DAY_OF_MONTH) == p % 31 + 1;
    return pasqua || pasquetta;
  }

  /** Aperto adesso, chiuso oppure ignoto. */
  public static int stato(String s, Calendar ora) {
    if (s == null || s.trim().isEmpty()) return IGNOTO;
    if (sempre(s)) return APERTO;
    int m = ora.get(Calendar.HOUR_OF_DAY) * 60 + ora.get(Calendar.MINUTE);
    List<int[]> oggi = giorno(s, ora); if (oggi == null) return IGNOTO;
    for (int[] t : oggi) if (m >= t[0] && m < t[1]) return APERTO;
    if (m < 12 * 60) { // turno cominciato ieri sera
      Calendar i = (Calendar) ora.clone(); i.add(Calendar.DAY_OF_MONTH, -1);
      List<int[]> ieri = giorno(s, i); if (ieri == null) return IGNOTO;
      for (int[] t : ieri) if (m + 1440 < t[1]) return APERTO;
    }
    return CHIUSO;
  }

  public static boolean sempre(String s) { return s != null && s.trim().matches("(24/7|(Mo-Su )?00:00-24:00)(\\s*;?\\s*PH( 24/7| 00:00-24:00| open)?)?"); }

  /** Vero nelle ore in cui le farmacie di solito sono chiuse: sera, notte e feste. */
  public static boolean fuoriOrario(Calendar c) {
    int h = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    return h >= 20 * 60 || h < 8 * 60 || c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY || festa(c);
  }

  /** A che ora chiude oggi, per esempio "20:00"; vuoto se non si sa o se resta aperto tutta la notte. */
  public static String chiude(String s, Calendar ora) {
    if (sempre(s)) return ""; int m = ora.get(Calendar.HOUR_OF_DAY) * 60 + ora.get(Calendar.MINUTE);
    List<int[]> l = giorno(s, ora); if (l == null) return "";
    for (int[] t : l) if (m >= t[0] && m < t[1]) return String.format(java.util.Locale.ROOT, "%d:%02d", t[1] / 60 % 24, t[1] % 60);
    return "";
  }

  /** Fasce del giorno in minuti (oltre 1440 se passano la mezzanotte); null se la scritta non è chiara. */
  static List<int[]> giorno(String s, Calendar c) {
    // "Mo-Fr 09:00-13:00, Sa 09:00-12:00" sono due regole separate da una virgola
    String t = s.trim().replaceAll("[–—]", "-").replaceAll("(\\d)\\s*,\\s*(" + G + ")", "$1 ; $2");
    int w = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7; boolean festa = festa(c), dettoFeste = false; List<int[]> out = new ArrayList<>(); boolean trovato = false;
    for (String r : t.split(";")) {
      r = r.trim(); if (r.isEmpty()) continue;
      Matcher m = REGOLA.matcher(r); if (!m.matches() || m.group(2) == null) return null;
      boolean vale; String g = m.group(1);
      if (g == null) vale = !festa || !dettoFeste;
      else {
        vale = false; boolean ph = false;
        for (String p : g.split("\\s*,\\s*")) {
          if (p.equals("PH")) { ph = true; continue; } if (p.equals("SH")) return null;
          String[] ab = p.split("-"); int a = indice(ab[0]), b = indice(ab[ab.length - 1]); if (a < 0 || b < 0) return null;
          if (a <= b ? w >= a && w <= b : w >= a || w <= b) vale = true;
        }
        if (ph) dettoFeste = true;
        if (festa) vale = ph;
      }
      if (!vale) continue;
      String o = m.group(2);
      if (trovato && !stessaRiga(s, r)) out.clear();
      trovato = true;
      if (o.equals("off") || o.equals("closed")) { out.clear(); continue; }
      if (o.equals("24/7")) { out.clear(); out.add(new int[]{0, 1440}); continue; }
      for (String f : o.split("\\s*,\\s*")) { String[] x = f.split("\\s*-\\s*"); int a = min(x[0]), b = min(x[1]); if (a > 1440 || b > 2880) return null; if (b <= a) b += 1440; out.add(new int[]{a, b}); }
    }
    // nelle feste, se la scritta non ne parla, non si può sapere
    if (festa && !dettoFeste) return null;
    return out;
  }
  /** Le regole unite da una virgola si sommano, quelle dopo il punto e virgola sostituiscono. */
  private static boolean stessaRiga(String s, String r) { int i = s.indexOf(r); return i > 0 && s.substring(0, i).trim().endsWith(","); }
  private static int indice(String g) { for (int i = 0; i < 7; i++) if (SETTIMANA[i].equals(g)) return i; return -1; }
  private static int min(String s) { String[] p = s.split(":"); return Integer.parseInt(p[0].trim()) * 60 + Integer.parseInt(p[1].trim()); }
}
