package it.navigatore.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.InflaterInputStream;

/**
 * Curve strette, tornanti e discese ripide lungo il percorso: stesse regole della pagina web (curve.js). Le curve si ricavano dalla forma della strada,
 * quindi anche senza rete; la pendenza dalle altezze del terreno. Sono stime, non cartelli.
 */
public final class Tornanti {
  private Tornanti() {}
  private static final double DOPO = 120_000, K = Math.PI / 180, PASSO = 5, PEZZO = 20_000, AVANTI = 8000;
  /** Metri al secondo quadrato con cui una curva si fa senza sforzo. */
  private static final double LATERALE = 3;

  public static final class Curva {
    public double da, a, dove, lat, lon, giro, raggio, v; public boolean destra; public String tipo;
    public List<Curva> serie; public int numero, quanti; boolean ripetuta;
  }

  private static int segmento(Route r, double m) { int a = 1, b = r.size() - 1; while (a < b) { int c = (a + b) >> 1; if (r.cum[c] < m) a = c + 1; else b = c; } return a; }
  /** Punti del percorso a distanza regolare: {lat, lon, indice}. */
  private static double[][] campiona(Route r, double da, double a, double passo) {
    List<double[]> l = new ArrayList<>(); int i = segmento(r, da);
    for (double m = da; m <= a; m += passo) {
      while (i < r.size() - 1 && r.cum[i] < m) i++;
      double q = r.cum[i] - r.cum[i - 1], f = q > 0 ? Math.max(0, Math.min(1, (m - r.cum[i - 1]) / q)) : 0;
      l.add(new double[]{r.lat[i - 1] + (r.lat[i] - r.lat[i - 1]) * f, r.lon[i - 1] + (r.lon[i] - r.lon[i - 1]) * f, i});
    }
    return l.toArray(new double[0][]);
  }

  /** Le curve che cominciano fra [da] e [a], in metri dalla partenza. */
  public static List<Curva> trova(Route r, double da, double a) {
    double da0 = Math.max(0, da - 100); double[][] l = campiona(r, da0, Math.min(r.meters, a + 400), PASSO); int n = l.length, W = 3; List<Curva> out = new ArrayList<>(); if (n < 8) return out;
    double[] h = new double[n], k = new double[n], s = new double[n];
    for (int i = 0; i < n; i++) { double[] p = l[Math.max(0, i - W)], z = l[Math.min(n - 1, i + W)]; h[i] = Math.atan2((z[1] - p[1]) * Math.cos(p[0] * K), z[0] - p[0]); }
    for (int i = 1; i < n; i++) k[i] = ((h[i] - h[i - 1] + 3 * Math.PI) % (2 * Math.PI)) - Math.PI;
    for (int i = 0; i < n; i++) { double t = 0; int c = 0; for (int j = Math.max(1, i - 2); j <= Math.min(n - 1, i + 2); j++) { t += k[j]; c++; } s[i] = t / Math.max(1, c) / PASSO; } // quanto gira ogni metro, in media su 25 metri
    for (int i = 0; i < n;) {
      if (Math.abs(s[i]) < 1.0 / 150) { i++; continue; }
      double g = Math.signum(s[i]), giro = 0, mx = 0; int j = i, d = i;
      while (j < n && Math.signum(s[j]) == g && Math.abs(s[j]) >= 1.0 / 150) { giro += Math.abs(s[j]) * PASSO; if (Math.abs(s[j]) > mx) { mx = Math.abs(s[j]); d = j; } j++; }
      Curva c = new Curva(); c.da = da0 + i * PASSO; c.a = da0 + j * PASSO; c.dove = da0 + d * PASSO; c.lat = l[d][0]; c.lon = l[d][1]; c.giro = giro / K; c.raggio = 1 / mx; c.destra = g > 0;
      Curva u = out.isEmpty() ? null : out.get(out.size() - 1); i = j;
      if (u != null && u.destra == c.destra && c.da - u.a <= 25) { u.a = c.a; u.giro += c.giro; if (c.raggio < u.raggio) { u.raggio = c.raggio; u.dove = c.dove; u.lat = c.lat; u.lon = c.lon; } } else out.add(c);
    }
    // dove si svolta a un incrocio lo dice già la guida: lì la strada gira, ma non è una curva
    List<double[]> svolte = new ArrayList<>(); for (Maneuver m : r.maneuvers) if (m.type != Maneuver.Type.DRITTO) svolte.add(new double[]{m.at - 60, m.at + (m.type == Maneuver.Type.ROTATORIA ? 130 : 60)});
    List<Curva> buone = new ArrayList<>();
    for (Curva c : out) {
      if (c.da < da || c.da >= a || c.giro < 25) continue; boolean incrocio = false; for (double[] x : svolte) if (c.dove > x[0] && c.dove < x[1]) { incrocio = true; break; } if (incrocio) continue;
      c.v = Math.sqrt(LATERALE * c.raggio); c.tipo = c.giro >= 135 && c.raggio < 35 ? "tornante" : c.raggio < 50 && c.giro > 45 ? "stretta" : "ampia"; buone.add(c);
    }
    return buone;
  }
  public static String nome(Curva c) { return (c.tipo.equals("tornante") ? "Tornante a " : c.tipo.equals("stretta") ? "Curva stretta a " : "Curva a ") + verso(c); }
  private static String verso(Curva c) { return c.destra ? "destra" : "sinistra"; }
  /** Oltre questa velocità, in metri al secondo, la curva merita un avviso; chi è stato avvisato da poco sa già di essere fra le curve. */
  public static double troppo(Curva c, boolean dopo) { return c.v + (13 + Math.max(0, Math.min(15, (c.raggio - 50) / 4)) + (dopo ? 15 : 0)) / 3.6; }
  /** A quanti metri dalla curva si parla: il tempo di sentire l'avviso e poi di rallentare senza inchiodare. */
  public static double quando(Curva c, double v) { return Math.min(400, Math.max(v * 6, v * 4 + Math.max(0, v * v - c.v * c.v) / 5)); }

  /** Le curve di un percorso, cercate un pezzo alla volta davanti a chi guida. */
  public static final class Curve {
    private final Route r; private final boolean soloTornanti; private double fin; private volatile List<Curva> tutte = new ArrayList<>(); private volatile List<Curva> forti = new ArrayList<>();
    public Curve(Route r, boolean soloTornanti) { this.r = r; this.soloTornanti = soloTornanti; }
    /** Guarda avanti da [at]. Vero se ne ha trovate di nuove. */
    public synchronized boolean avanti(double at) {
      boolean nuove = false; if (at - fin > 1000) fin = Math.max(0, at - 200); List<Curva> l = new ArrayList<>(tutte), f = new ArrayList<>(forti);
      while (fin < r.meters && (fin < at + AVANTI || fin < at + 60_000 && (f.isEmpty() ? -1e9 : f.get(f.size() - 1).a) > fin - 400)) {
        double a = Math.min(r.meters + 1, fin + PEZZO); for (Curva c : trova(r, fin, a)) if (!soloTornanti || c.tipo.equals("tornante")) { l.add(c); if (!c.tipo.equals("ampia")) f.add(c); } fin = a; nuove = true; }
      if (nuove) { raduna(f); tutte = l; forti = f; } return nuove;
    }
    public List<Curva> tutte() { return tutte; }
    public List<Curva> forti() { return forti; }
    /** Fin dove si è guardato, in metri. */
    public double fino() { return fin; }
    /** Tre o più curve forti, a meno di 400 metri una dall'altra, sono una serie: si annuncia una volta sola. */
    private static void raduna(List<Curva> l) {
      for (int i = 0; i < l.size();) { int j = i + 1; while (j < l.size() && l.get(j).da - l.get(j - 1).a <= 400) j++; List<Curva> g = new ArrayList<>(l.subList(i, j)); int t = 0, nt = 0; for (Curva c : g) if (c.tipo.equals("tornante")) nt++;
        for (Curva c : g) { if (c.tipo.equals("tornante")) t++; c.serie = g.size() > 2 ? g : null; boolean conta = c.serie != null && c.tipo.equals("tornante") && nt > 2; c.numero = conta ? t : 0; c.quanti = conta ? nt : 0; } i = j; }
    }
  }

  private static String vicini(double d) { return d < 95 ? Math.max(10, Math.round(d / 10) * 10) + " metri" : NavEngine.distance(d); }
  private static String minuscolo(String s) { return Character.toLowerCase(s.charAt(0)) + s.substring(1); }
  /** Che cosa dire: la curva, o tutta la serie che comincia con lei. */
  public static String frase(Curva c, double d, double v) {
    boolean vicina = d < v * 5; List<Curva> g = c.serie == null ? new ArrayList<>() : c.serie.subList(c.serie.indexOf(c), c.serie.size()); String tra = vicina ? "" : " tra " + vicini(d); double lungo = g.isEmpty() ? 0 : g.get(g.size() - 1).a - c.da;
    if (g.size() < 3) return c.tipo.equals("ampia") ? "Rallenta, curva a " + verso(c) + tra + "." : "Attenzione, " + minuscolo(nome(c)) + tra + ".";
    int t = 0; for (Curva x : g) if (x.tipo.equals("tornante")) t++; String per = NavEngine.distance(lungo > 1500 ? Math.round(lungo / 1000) * 1000 : lungo); boolean to = c.tipo.equals("tornante");
    return t > 2 && t * 2 >= g.size() ? "Attenzione, " + t + " tornanti in " + per + "." + (vicina ? "" : " " + (to ? "Il primo" : "Prima una curva stretta") + " a " + verso(c) + tra + ".")
        : "Attenzione, curve strette per " + per + "." + (vicina ? "" : " " + (to ? "Prima un tornante" : "La prima") + " a " + verso(c) + tra + ".");
  }
  /** Titolo e riga sotto del riquadro. */
  public static String[] scritta(Curva c, double d) { return new String[]{nome(c), "tra " + NavEngine.shortDistance(Math.max(10, d)) + (c.quanti > 0 ? ", " + c.numero + " di " + c.quanti : "")}; }

  public static final class Avviso { public Curva c; public double d; /** Che cosa dire, vuoto se si mostra soltanto. */ public String di = ""; Avviso(Curva c, double d, String di) { this.c = c; this.d = d; this.di = di; } }
  /** Decide, a ogni posizione, se c'è da avvisare. Ricorda le curve già dette anche quando il percorso si ricalcola. */
  public static final class Avvisi {
    private final List<double[]> dette = new ArrayList<>(); private double ultima = -1e9; private Curva mostra;
    private boolean detta(Curva c) { for (double[] p : dette) if (Geo.dist(p[0], p[1], c.lat, c.lon) < 40) return true; return false; }
    /** [occupata]: la guida sta già parlando. */
    public Avviso guarda(Curve curve, double at, double v, double ora, boolean occupata) {
      boolean poco = ora - ultima < DOPO; Avviso vista = null;
      for (Curva c : curve.tutte()) {
        if (c.dove <= at) continue; double d = Math.max(0, c.da - at); if (d > 450) break; boolean gia = detta(c), corre = v > troppo(c, poco), qui = d < quando(c, v);
        // dentro una serie già annunciata si vedono i tornanti, e le altre curve solo se si corre
        if (vista == null && gia && (c == mostra || d <= Math.max(100, v * 7) && (c.tipo.equals("tornante") || v > troppo(c, false)))) vista = new Avviso(c, d, "");
        if (gia && !(corre && !poco && !c.ripetuta) || !corre || !qui || d < v * 3 || ora - ultima < 12_000) continue; // chi va già piano non viene disturbato, e un avviso troppo tardi distrarrebbe e basta
        if (occupata && d > v * 4) break; ultima = ora; mostra = c; if (gia) { c.ripetuta = true; return new Avviso(c, d, "Rallenta, " + minuscolo(nome(c)) + "."); }
        List<Curva> g = c.serie == null ? new ArrayList<>() : c.serie.subList(c.serie.indexOf(c), c.serie.size()); if (g.size() > 2) for (Curva x : g) dette.add(new double[]{x.lat, x.lon}); else dette.add(new double[]{c.lat, c.lon});
        if (dette.size() > 400) dette.subList(0, 200).clear(); c.ripetuta = true; return new Avviso(c, d, frase(c, d, v));
      }
      return vista;
    }
  }

  // --- discese ---
  private static final int Z = 11, FINESTRA = 10, OGNI = 20; private static final double LATO = (1 << Z) * 256.0; // riquadri da circa 14 km: più fitti non danno pendenze migliori
  /** Da un indirizzo ai suoi byte: rete o copia sul telefono. */
  public interface Prendi { byte[] da(String indirizzo) throws IOException; }
  public static final class Discesa { public double da, a, lat, lon; public int pendenza; /** Vero se è sopra una galleria o su un ponte; null finché la mappa non lo dice. */ public Boolean no; public boolean detta; }
  private static final Map<String, float[]> tessere = new LinkedHashMap<String, float[]>(16, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, float[]> e) { return size() > 8; } };
  private static String indirizzo(int x, int y) { return "https://s3.amazonaws.com/elevation-tiles-prod/terrarium/" + Z + "/" + x + "/" + y + ".png"; }
  private static int u32(byte[] b, int o) { return (b[o] & 255) << 24 | (b[o + 1] & 255) << 16 | (b[o + 2] & 255) << 8 | b[o + 3] & 255; }
  /** PNG a colori pieni letto a mano, senza le correzioni di colore del sistema: qui un tono in più sono centinaia di metri. */
  public static float[] altezze(byte[] b) throws IOException {
    if (b.length < 33) throw new IOException("altezze non leggibili"); int W = u32(b, 16), H = u32(b, 20), n = b[25] == 6 ? 4 : 3; if (b[24] != 8 || b[25] != 2 && b[25] != 6 || b[28] != 0 || W != 256 || H != 256) throw new IOException("altezze non leggibili");
    ByteArrayOutputStream z = new ByteArrayOutputStream(); for (int o = 8; o + 8 <= b.length;) { int l = u32(b, o); if (l < 0 || o + 12 + l > b.length) break; if (u32(b, o + 4) == 0x49444154) z.write(b, o + 8, l); o += 12 + l; }
    byte[] d = Http.all(new InflaterInputStream(new ByteArrayInputStream(z.toByteArray()))); int R = W * n; if (d.length < H * (R + 1)) throw new IOException("altezze incomplete"); float[] q = new float[W * H]; int su = -1;
    for (int y = 0; y < H; y++) { int f = d[y * (R + 1)], g = y * (R + 1) + 1;
      for (int i = 0; i < R; i++) { int a = i >= n ? d[g + i - n] & 255 : 0, s = su >= 0 ? d[su + i] & 255 : 0, c = i >= n && su >= 0 ? d[su + i - n] & 255 : 0, p = 0;
        if (f == 1) p = a; else if (f == 2) p = s; else if (f == 3) p = (a + s) >> 1; else if (f == 4) { int e = a + s - c, A = Math.abs(e - a), S = Math.abs(e - s), C = Math.abs(e - c); p = A <= S && A <= C ? a : S <= C ? s : c; } d[g + i] = (byte) (d[g + i] + p); }
      for (int x = 0; x < W; x++) q[y * W + x] = (d[g + x * n] & 255) * 256 + (d[g + x * n + 1] & 255) + (d[g + x * n + 2] & 255) / 256f - 32768; su = g; }
    return q;
  }
  private static float[] tessera(int x, int y, Prendi prendi) throws IOException { String k = x + "/" + y; synchronized (tessere) { float[] t = tessere.get(k); if (t != null) return t; } float[] t = altezze(prendi.da(indirizzo(x, y))); synchronized (tessere) { tessere.put(k, t); } return t; }
  private static double quota(double la, double lo, Prendi prendi) throws IOException {
    double X = (lo + 180) / 360 * LATO - .5, s = Math.tan(la * K), Y = (1 - Math.log(s + Math.sqrt(s * s + 1)) / Math.PI) / 2 * LATO - .5; int x = (int) Math.floor(X), y = (int) Math.floor(Y); double f = X - x, g = Y - y, o = 0;
    double[] w = {(1 - f) * (1 - g), f * (1 - g), (1 - f) * g, f * g}; for (int i = 0; i < 4; i++) { int a = x + (i & 1), c = y + (i >> 1); o += tessera(a >> 8, c >> 8, prendi)[(c & 255) * 256 + (a & 255)] * w[i]; } return o;
  }
  private static final Pattern VELOCE = Pattern.compile("^(A|RA)\\s?\\d.*");
  /** Lenta. Le discese ripide che cominciano fra [da] e [a]: almeno 400 metri, almeno il 7% in media. Autostrade e superstrade restano fuori: gallerie e viadotti non seguono il terreno. */
  public static List<Discesa> discese(Route r, double da, double a, Prendi prendi) throws IOException {
    double da0 = Math.max(0, da - 600); double[][] l = campiona(r, da0, Math.min(r.meters, a + 4000), OGNI); int n = l.length, im = -1; List<Discesa> out = new ArrayList<>(); double[] q = new double[n]; boolean qualcuna = false; boolean[] no = new boolean[n];
    for (int i = 0; i < n; i++) { double at = da0 + i * OGNI; while (im + 1 < r.maneuvers.size() && r.maneuvers.get(im + 1).at <= at) im++; int k = (int) l[i][2]; no[i] = (r.flags[k] & Route.AUTOSTRADA) != 0 || im >= 0 && VELOCE.matcher(r.maneuvers.get(im).ref).matches() || r.limit[k] >= 100; if (!no[i]) qualcuna = true; }
    if (!qualcuna) return out; for (int i = 0; i < n; i++) q[i] = no[i] ? Double.NaN : quota(l[i][0], l[i][1], prendi);
    double[] p = new double[n]; for (int i = 0; i < n; i++) { double x = 0, y = 0, xy = 0, xx = 0; int c = 0; for (int j = Math.max(0, i - FINESTRA); j <= Math.min(n - 1, i + FINESTRA); j++) { if (Double.isNaN(q[j])) continue; double u = (j - i) * OGNI; x += u; y += q[j]; xy += u * q[j]; xx += u * u; c++; } p[i] = c > FINESTRA ? (c * xy - x * y) / (c * xx - x * x) * 100 : Double.NaN; }
    for (int i = 0; i < n;) {
      if (!(p[i] < -6)) { i++; continue; } int j = i, buco = 0, fine = i; while (j < n && buco <= 5) { if (p[j] < -6) { fine = j; buco = 0; } else buco++; j++; } // un respiro sotto i cento metri non la interrompe
      double lungo = (fine - i) * OGNI, media = (q[i] - q[fine]) / lungo * 100; Discesa c = new Discesa(); c.da = da0 + i * OGNI; c.a = da0 + fine * OGNI; c.pendenza = (int) Math.round(media); c.lat = l[i][0]; c.lon = l[i][1];
      int ripidissima = 0, salita = 0; for (int k = i; k <= fine; k++) if (p[k] < -20) ripidissima++; for (int k = Math.max(0, i - 25); k < i; k++) if (p[k] > 12) salita++; i = Math.max(j, i + 1);
      // un muro, o una salita forte subito prima di una discesa forte, è il monte sopra una galleria
      if (lungo >= 400 && media >= 7 && ripidissima == 0 && salita == 0 && c.da >= da && c.da < a) out.add(c);
    }
    return out;
  }
  public static String frasePendio(Discesa c, double d) { return "Discesa ripida tra " + NavEngine.distance(d) + ", per " + NavEngine.distance(c.a - c.da) + ". Usa una marcia bassa."; }
  public static String[] scrittaPendio(Discesa c, double d) { return new String[]{"Discesa ripida", "tra " + NavEngine.shortDistance(Math.max(10, d)) + ", circa " + c.pendenza + "% per " + NavEngine.shortDistance(c.a - c.da)}; }
}
