package prova;
import it.navigatore.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Confronta i percorsi dell'app con due riferimenti: TomTom (strada libera, adesso, ora di punta) e OSRM.
 * Per ogni percorso nostro chiede a TomTom quanto ci si mette sulla stessa strada: la differenza dal suo migliore sono i minuti persi.
 * Le risposte già ottenute restano nella cartella riservata "memoria"; qui si stampano solo misure.
 */
public class Confronto {
  static final Object[][] CITTA = { // nome, lat, lon, raggio urbano in km
    {"Roma",41.9028,12.4964,7.0},{"Milano",45.4642,9.1900,5.5},{"Napoli",40.8518,14.2681,4.5},{"Torino",45.0703,7.6869,5.0},{"Palermo",38.1157,13.3615,4.0},{"Genova",44.4072,8.9340,3.5},{"Bologna",44.4938,11.3387,4.0},{"Firenze",43.7731,11.2560,4.0},{"Bari",41.1171,16.8719,3.5},{"Catania",37.5079,15.0830,3.5},
    {"Verona",45.4384,10.9916,3.5},{"Venezia Mestre",45.4906,12.2380,3.0},{"Messina",38.1938,15.5540,2.0},{"Padova",45.4064,11.8768,3.5},{"Trieste",45.6495,13.7768,2.0},{"Brescia",45.5416,10.2118,3.5},{"Parma",44.8015,10.3279,3.0},{"Prato",43.8777,11.1023,3.0},{"Taranto",40.4644,17.2470,3.0},{"Modena",44.6471,10.9252,3.0},
    {"Reggio Calabria",38.1113,15.6473,2.5},{"Reggio Emilia",44.6989,10.6297,3.0},{"Perugia",43.1107,12.3908,3.5},{"Ravenna",44.4184,12.2035,2.5},{"Livorno",43.5485,10.3106,2.5},{"Rimini",44.0678,12.5695,2.5},{"Cagliari",39.2238,9.1217,3.0},{"Foggia",41.4622,15.5446,2.5},{"Ferrara",44.8381,11.6198,2.5},{"Salerno",40.6824,14.7681,2.5},
    {"Latina",41.4676,12.9037,2.5},{"Monza",45.5845,9.2744,2.5},{"Siracusa",37.0755,15.2866,2.5},{"Bergamo",45.6983,9.6773,2.5},{"Pescara",42.4618,14.2161,2.5},{"Trento",46.0667,11.1217,2.5},{"Vicenza",45.5455,11.5354,2.5},{"Terni",42.5636,12.6427,2.5},{"Novara",45.4469,8.6220,2.5},{"Ancona",43.6158,13.5189,2.5},
    {"Arezzo",43.4633,11.8796,2.5},{"Udine",46.0711,13.2346,2.5},{"Lecce",40.3515,18.1750,2.5},{"Pesaro",43.9098,12.9131,2.5},{"Como",45.8081,9.0852,2.5},{"La Spezia",44.1025,9.8240,2.0},{"Sassari",40.7259,8.5557,2.5},{"Cosenza",39.2983,16.2537,2.0},{"L'Aquila",42.3498,13.3995,2.5},{"Potenza",40.6404,15.8056,2.0},
    {"Campobasso",41.5603,14.6627,2.0},{"Aosta",45.7370,7.3201,1.8},{"Bolzano",46.4983,11.3548,2.0},{"Siena",43.3188,11.3308,2.0},{"Cuneo",44.3845,7.5427,2.0},{"Matera",40.6664,16.6043,2.0},{"Catanzaro",38.9098,16.5877,2.5},{"Viterbo",42.4207,12.1077,2.0},{"Grosseto",42.7635,11.1124,2.0},{"Asti",44.9008,8.2065,2.0}};
  public static String chiave; public static Path mem; public static int chieste = 0, saltate = 0;
  static long ultT, ultV, ultO;
  static Map<String, Object> o(Object x) { return Json.obj(x); }
  static double n(Object x) { return Json.num(x, -1); }
  static synchronized void piano(int quale, long ms) throws Exception { long t = System.currentTimeMillis(), u = quale == 0 ? ultT : quale == 1 ? ultV : ultO; if (t - u < ms) Thread.sleep(ms - (t - u)); t = System.currentTimeMillis(); if (quale == 0) ultT = t; else if (quale == 1) ultV = t; else ultO = t; }
  static String impronta(String s) throws Exception { StringBuilder b = new StringBuilder(); for (byte x : java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))) b.append(String.format("%02x", x)); return b.substring(0, 24); }
  static final int TETTO = Integer.parseInt(System.getenv().getOrDefault("TETTO", "2000"));
  /** Richiesta con memoria su disco; la chiave non entra né nel nome del file né nei messaggi. */
  public static String chiedi(int quale, String url, String corpo, long ms) throws Exception {
    Path f = mem.resolve(impronta(url + "|" + corpo) + ".json"); if (Files.exists(f)) return Files.readString(f);
    if (quale == 0 && (chieste >= TETTO || chiave.equals("manca"))) { saltate++; throw new IOException("risposta non in memoria"); }
    Exception e = null;
    for (int i = 0; i < 3; i++) try { piano(quale, ms); if (quale == 0) chieste++; String u = quale == 0 ? url + "&key=" + chiave : url; String r = corpo == null ? Http.get(u, 30000) : Http.post(u, corpo, 30000); Files.writeString(f, r); return r; }
      catch (IOException x) { e = new IOException(String.valueOf(x.getMessage()).replace(chiave, "***")); String m = e.getMessage(); if (m.contains("HTTP 4") && !m.contains("HTTP 429")) break; Thread.sleep(3000L * (i + 1)); }
    throw e;
  }
  static String pt(double la, double lo) { return String.format(Locale.US, "%.6f,%.6f", la, lo); }
  public static final String PUNTA = "2027-01-12T08:00:00", BASE = "https://api.tomtom.com/routing/1/calculateRoute/", FISSI = "/json?language=it-IT&instructionsType=text&computeTravelTimeFor=all&routeRepresentation=polyline&sectionType=motorway&sectionType=tollRoad&travelMode=car&routeType=fastest&avoid=unpavedRoads";
  public static class Rif { public Route r; public double libero, storico, vivo, scelto; }
  public static Rif leggi(String j) { Route r = TomTomRouter.parse(j).get(0); Map<String, Object> s = o(o(Json.arr(o(Json.parse(j)).get("routes")).get(0)).get("summary")); Rif x = new Rif(); x.r = r; x.libero = n(s.get("noTrafficTravelTimeInSeconds")); x.storico = n(s.get("historicTrafficTravelTimeInSeconds")); x.vivo = n(s.get("liveTrafficIncidentsTravelTimeInSeconds")); x.scelto = r.seconds; return x; }
  public static Rif tomtom(double[] p, String extra) throws Exception { return leggi(chiedi(0, BASE + pt(p[0], p[1]) + ":" + pt(p[2], p[3]) + FISSI + extra, null, 230)); }
  /** Quanto ci si mette, secondo TomTom, facendo proprio la nostra strada all'ora di punta e a strada libera. */
  public static Rif rifai(Route r) throws Exception {
    StringBuilder b = new StringBuilder("{\"supportingPoints\":["); int m = 0; double ult = -1e9;
    for (int i = 0; i < r.size(); i++) { if (i > 0 && i < r.size() - 1 && r.cum[i] - ult < 12) continue; ult = r.cum[i]; if (m++ > 0) b.append(','); b.append(String.format(Locale.US, "{\"latitude\":%.6f,\"longitude\":%.6f}", r.lat[i], r.lon[i])); }
    b.append("]}"); int e = r.size() - 1;
    Rif x = leggi(chiedi(0, BASE + pt(r.lat[0], r.lon[0]) + ":" + pt(r.lat[e], r.lon[e]) + FISSI.replace("&avoid=unpavedRoads", "") + "&traffic=true&departAt=" + PUNTA, b.toString(), 230));
    return Math.abs(x.r.meters / r.meters - 1) < 0.06 ? x : null; // se lo ha dovuto cambiare non vale
  }
  static Route osrm(double[] p) throws Exception { String j = chiedi(2, String.format(Locale.US, "https://routing.openstreetmap.de/routed-car/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=polyline6", p[1], p[0], p[3], p[2]), null, 1100); Map<String, Object> x = o(Json.arr(o(Json.parse(j)).get("routes")).get(0)); Route r = new Route(Geo.decode(Json.str(x.get("geometry"), ""), 1e6)); r.seconds = n(x.get("duration")); return r; }
  static List<Route> valhalla(RouteRequest q) throws Exception { java.lang.reflect.Method m = ValhallaRouter.class.getDeclaredMethod("request", RouteRequest.class); m.setAccessible(true); return ValhallaRouter.parse(chiedi(1, ValhallaRouter.server + "/route", (String) m.invoke(null, q), 1100), RouteRequest.Mode.AUTO); }
  static double[] sposta(double la, double lo, double km, double ang) { return new double[]{la + km * Math.cos(ang) / 111.32, lo + km * Math.sin(ang) / (111.32 * Math.cos(Math.toRadians(la)))}; }
  static String f(double v) { return Double.isNaN(v) ? "" : String.format(Locale.US, "%.3f", v); }
  public static double lontano(Route r, double[] p) { int e = r.size() - 1; return Math.max(Geo.dist(r.lat[0], r.lon[0], p[0], p[1]), Geo.dist(r.lat[e], r.lon[e], p[2], p[3])); }

  public static void main(String[] a) throws Exception {
    chiave = System.getenv("CHIAVE"); mem = Paths.get(a[1]); Files.createDirectories(mem); int quanti = Integer.parseInt(a[2]);
    OfflineRouter off = new OfflineRouter(new File(a[0]), new File("app/src/main/assets/brouter"), 700);
    Random z = new Random(Long.parseLong(System.getenv().getOrDefault("SEME", "20261225"))); int id = 0, scarti = 0; int[] fatti = new int[3], voglio = {quanti / 2, quanti / 4, quanti - quanti / 2 - quanti / 4};
    System.out.println("#CSV;id;tipo;citta;p;tt_km;tt_libero;tt_vivo;tt_punta;os_km;os_sec;os_tt;vh_km;vh_sec;vh_tt;vh_libero;vh_punta;of_km;of_sec;of_tt;of_libero;of_punta;vh_of;vh_n;of_n;vh_mbest;of_mbest");
    for (int g = 0; g < 2000 && id < quanti; g++) {
      int tipo = fatti[0] < voglio[0] && (g % 4 < 2 || fatti[1] >= voglio[1] && fatti[2] >= voglio[2]) ? 0 : fatti[1] < voglio[1] && (g % 4 == 2 || fatti[2] >= voglio[2]) ? 1 : 2; Object[] c = CITTA[g % CITTA.length]; double la = (Double) c[1], lo = (Double) c[2], ra = (Double) c[3]; double[] A, B; String nome = (String) c[0];
      double x1 = z.nextDouble(), x2 = z.nextDouble(), x3 = z.nextDouble(), x4 = z.nextDouble(); int k = z.nextInt(CITTA.length);
      if (fatti[tipo] >= voglio[tipo]) continue;
      if (tipo == 0) { A = sposta(la, lo, ra * Math.sqrt(x1), x2 * 6.2832); B = sposta(la, lo, ra * Math.sqrt(x3), x4 * 6.2832); if (Geo.dist(A[0], A[1], B[0], B[1]) < 1200) continue; }
      else if (tipo == 1) { A = sposta(la, lo, ra * 0.5 * Math.sqrt(x1), x2 * 6.2832); B = sposta(la, lo, 9 + 24 * x3, x4 * 6.2832); }
      else { Object[] d = null; for (int i = 0; i < CITTA.length; i++) { Object[] y = CITTA[(k + i) % CITTA.length]; double s = Geo.dist(la, lo, (Double) y[1], (Double) y[2]); if (s > 35000 && s < 230000) { d = y; break; } } if (d == null) continue; A = sposta(la, lo, ra * 0.4 * Math.sqrt(x1), x2 * 6.2832); B = sposta((Double) d[1], (Double) d[2], (Double) d[3] * 0.4 * Math.sqrt(x3), x4 * 6.2832); nome += " - " + d[0]; }
      double[] p = {A[0], A[1], B[0], B[1]};
      RouteRequest q = new RouteRequest(); q.fromLat = p[0]; q.fromLon = p[1]; q.toLat = p[2]; q.toLon = p[3];
      try {
        Route os = osrm(p); if (lontano(os, p) > 350 || os.meters < 1500) { scarti++; continue; } // mare, monti, boschi
        // si parte e si arriva sulla strada, così i motori non scelgono strade diverse per l'aggancio
        int e = os.size() - 1; p = new double[]{os.lat[0], os.lon[0], os.lat[e], os.lon[e]}; q.fromLat = p[0]; q.fromLon = p[1]; q.toLat = p[2]; q.toLon = p[3];
        List<Route> vh = valhalla(q); if (lontano(vh.get(0), p) > 200) { scarti++; continue; }
        List<Route> of = null; try { of = off.route(q); } catch (Exception x) { System.out.println("#OFF " + nome + " " + pt(p[0], p[1]) + " " + pt(p[2], p[3]) + ": " + x.getMessage()); }
        Rif lib = null, viv = null, pun = null; try { lib = tomtom(p, "&traffic=false"); viv = tomtom(p, "&traffic=true"); pun = tomtom(p, "&traffic=true&departAt=" + PUNTA); } catch (Exception x) { System.out.println("#TT " + nome + ": " + String.valueOf(x.getMessage()).split("\n")[0]); if (lib == null) { scarti++; continue; } }
        if (lontano(lib.r, p) > 200) { scarti++; continue; }
        Rif rv = null, ro = null; try { rv = rifai(vh.get(0)); } catch (Exception x) { System.out.println("#VH " + nome + ": " + String.valueOf(x.getMessage()).split("\n")[0]); }
        if (of != null) try { ro = rifai(of.get(0)); } catch (Exception x) { System.out.println("#OF " + nome + ": " + String.valueOf(x.getMessage()).split("\n")[0]); }
        double N = Double.NaN, vm = 0, om = 0; for (Route r : vh) vm = Math.max(vm, lib.r.overlap(r)); if (of != null) for (Route r : of) om = Math.max(om, lib.r.overlap(r));
        Route v = vh.get(0), w = of == null ? null : of.get(0); id++; fatti[tipo]++;
        double[] d = {lib.r.meters / 1000, lib.libero, viv == null ? N : viv.scelto, pun == null ? N : pun.scelto, os.meters / 1000, os.seconds, lib.r.overlap(os), v.meters / 1000, v.seconds, lib.r.overlap(v), rv == null ? N : rv.libero, rv == null ? N : rv.scelto,
          w == null ? N : w.meters / 1000, w == null ? N : w.seconds, w == null ? N : lib.r.overlap(w), ro == null ? N : ro.libero, ro == null ? N : ro.scelto, w == null ? N : v.overlap(w), vh.size(), of == null ? 0 : of.size(), vm, om};
        StringBuilder b = new StringBuilder("#CSV;" + id + ";" + tipo + ";" + nome + ";" + pt(p[0], p[1]) + "/" + pt(p[2], p[3])); for (double y : d) b.append(';').append(f(y)); System.out.println(b);
      } catch (Exception x) { scarti++; System.out.println("#NO " + nome + " " + tipo + ": " + String.valueOf(x.getMessage()).split("\n")[0]); if (scarti > 150 && id < 5) break; }
    }
    System.out.println("#FINE percorsi " + id + ", scartati " + scarti + ", richieste TomTom " + chieste + ", non fatte " + saltate);
  }
}
