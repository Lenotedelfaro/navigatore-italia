package it.navigatore.web;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import org.teavm.jso.JSExport;

import btools.router.PercorsoOffline;
import it.navigatore.core.Geo;
import it.navigatore.core.Maneuver;
import it.navigatore.core.PmTiles;
import it.navigatore.core.Route;
import it.navigatore.core.RouteRequest;
import it.navigatore.core.StreetNames;

/** Lo stesso motore dei percorsi dell'app Android, dentro la pagina web. */
public final class MotoreWeb {
  private static final File SEG = new File("/segmenti"), PROF = new File("/profili");
  private static StreetNames nomi;

  public static void main(String[] a) {}

  /** Regole di auto, moto e a piedi. */
  @JSExport public static void profilo(String nome, String testo) throws IOException { scrivi(new File(PROF, nome), testo.getBytes("UTF-8")); }

  /** Dice quali strade e quali mappe ci sono: nomi separati da virgola. */
  @JSExport public static String dati(String segmenti, String mappe) {
    try {
      for (String s : segmenti.split(",")) if (!s.isEmpty()) scrivi(new File(SEG, s), new byte[]{1});
      List<PmTiles> l = new ArrayList<>();
      for (String m : mappe.split(",")) if (!m.isEmpty()) try { l.add(new PmTiles(new File(m))); } catch (IOException e) { /* una mappa rovinata non ferma le altre */ }
      nomi = l.isEmpty() ? null : new StreetNames(l); return "";
    } catch (Exception e) { return String.valueOf(e); }
  }

  private static void scrivi(File f, byte[] b) throws IOException { f.getParentFile().mkdirs(); try (OutputStream o = new FileOutputStream(f)) { o.write(b); } }

  /** @param n partenza e arrivo (lat, lon), direzione o -1, poi le tappe; @param scelte caselli, autostrade, traghetti, panoramica, strada già nota */
  @JSExport public static String calcola(double[] n, String modo, String scelte, int sterrate, int alternativa, String evita) {
    try {
      RouteRequest q = new RouteRequest(); q.fromLat = n[0]; q.fromLon = n[1]; q.toLat = n[2]; q.toLon = n[3]; q.heading = n[4]; q.alternatives = 0;
      for (int i = 5; i + 1 < n.length; i += 2) q.via.add(new double[]{n[i], n[i + 1]});
      q.mode = modo.equals("piedi") ? RouteRequest.Mode.PIEDI : modo.equals("moto") ? RouteRequest.Mode.MOTO : RouteRequest.Mode.AUTO; q.unpaved = sterrate;
      q.avoidTolls = scelte.contains("c"); q.avoidMotorways = scelte.contains("a"); q.avoidFerries = scelte.contains("t"); q.scenic = scelte.contains("p"); q.suStrada = scelte.contains("s");
      for (String p : evita.split(";")) if (!p.isEmpty()) { String[] s = p.split(","); double[] v = new double[s.length]; for (int i = 0; i < v.length; i++) v[i] = Double.parseDouble(s[i]); q.exclude.add(v); }
      Route r = new PercorsoOffline(SEG, PROF, q, alternativa, 96).calcola();
      if (nomi != null) nomi.apply(r);
      return testo(r);
    } catch (Throwable e) { return "{\"errore\":\"" + pulisci(String.valueOf(e.getMessage())) + "\"}"; }
  }

  /** Il punto più vicino su una strada collegata alla rete: "lat,lon" oppure vuoto. */
  @JSExport public static String collegato(double la, double lo, String modo, boolean arrivo) {
    try {
      RouteRequest q = new RouteRequest(); q.mode = modo.equals("moto") ? RouteRequest.Mode.MOTO : RouteRequest.Mode.AUTO;
      double[] p = PercorsoOffline.collegato(SEG, PROF, q, la, lo, arrivo, 48); return p == null ? "" : p[0] + "," + p[1];
    } catch (Throwable e) { return "!" + e.getMessage(); }
  }

  /** Nome della via in un punto, per dire dove ci si trova senza rete. */
  @JSExport public static String via(double la, double lo, double dir) { if (nomi == null) return ""; StreetNames.Road r = nomi.near(la, lo, dir); return r == null ? "" : r.name.isEmpty() ? r.ref : r.name; }

  private static String pulisci(String s) { StringBuilder b = new StringBuilder(); for (char c : s.toCharArray()) if (c == '"' || c == '\\') b.append('\\').append(c); else if (c < 32) b.append(' '); else b.append(c); return b.toString(); }
  private static String testo(Route r) {
    StringBuilder b = new StringBuilder("{\"pts\":[");
    for (int i = 0; i < r.size(); i++) b.append(i > 0 ? ",[" : "[").append(Math.round(r.lon[i] * 1e6) / 1e6).append(',').append(Math.round(r.lat[i] * 1e6) / 1e6).append(']');
    b.append("],\"t\":["); for (int i = 0; i < r.size(); i++) b.append(i > 0 ? "," : "").append(Math.round(r.time[i] * 10) / 10.0);
    b.append("],\"lim\":["); for (int i = 0; i < r.size(); i++) b.append(i > 0 ? "," : "").append(r.limit[i]);
    b.append("],\"flag\":["); for (int i = 0; i < r.size(); i++) b.append(i > 0 ? "," : "").append(r.flags[i]);
    b.append("],\"man\":["); boolean primo = true;
    for (Maneuver m : r.maneuvers) { b.append(primo ? "" : ",").append("{\"tipo\":\"").append(m.type.name()).append("\",\"i\":").append(m.index).append(",\"uscita\":").append(m.exit).append(",\"via\":\"").append(pulisci(m.street)).append("\",\"ref\":\"").append(pulisci(m.ref)).append("\"}"); primo = false; }
    return b.append("],\"sec\":").append(Math.round(r.seconds)).append(",\"salita\":").append(Math.round(r.ascent)).append(",\"via\":\"").append(pulisci(r.via)).append("\",\"ref\":\"").append(pulisci(r.ref)).append("\"}").toString();
  }
}
