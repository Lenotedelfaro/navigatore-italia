package it.navigatore.core;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** In città o fuori, letto dalla mappa che è già sullo schermo: niente rete in più e nessuna posizione inviata. Stesse regole della pagina (citta.js). */
public final class Citta {
  private Citta() {}
  public static final Set<String> CASE = new HashSet<>(Arrays.asList("residential", "suburb", "quarter", "neighbourhood", "commercial", "retail", "garages", "school", "kindergarten", "university", "college", "hospital", "library", "stadium"));
  public static final Set<String> FABBRICHE = new HashSet<>(Arrays.asList("industrial", "railway", "bus_station", "cemetery", "military", "pitch", "playground", "track", "zoo", "theme_park"));

  /** Un contorno con i suoi buchi: ogni anello è {lat, lon, lat, lon, ...}. */
  public static final class Zona {
    public final boolean casa; public final List<double[]> anelli; final double s, w, n, e;
    public Zona(boolean casa, List<double[]> anelli) { this.casa = casa; this.anelli = anelli; double s = 90, w = 180, n = -90, e = -180; double[] a = anelli.get(0); for (int i = 0; i + 1 < a.length; i += 2) { s = Math.min(s, a[i]); n = Math.max(n, a[i]); w = Math.min(w, a[i + 1]); e = Math.max(e, a[i + 1]); } this.s = s; this.w = w; this.n = n; this.e = e; }
    boolean dentro(double la, double lo) { boolean si = false; for (double[] a : anelli) for (int i = 0, j = a.length - 2; i + 1 < a.length; j = i, i += 2) if (a[i] > la != a[j] > la && lo < (a[j + 1] - a[i + 1]) * (la - a[i]) / (a[j] - a[i]) + a[i + 1]) si = !si; return si; }
  }
  /** Metri quadri di un contorno, con il segno che dice il verso: i cortili si tolgono da soli. */
  public static double area(double[] a) { if (a.length < 6) return 0; double k = 111320 * Math.cos(Math.toRadians(a[0])), s = 0; for (int i = 0, j = a.length - 2; i + 1 < a.length; j = i, i += 2) s += (a[j + 1] - a[i + 1]) * k * (a[j] + a[i] - 2 * a[0]) * 111320; return s / 2; }

  /**
   * Vero fra le case, falso in campagna, null dove non si può dire. La strada spesso resta fuori dai contorni delle case: si guarda anche a cinquanta metri attorno.
   * [coperto]: quanta parte del terreno attorno è coperta da edifici, negativo se la mappa lì non li ha.
   */
  public static Boolean fraLeCase(List<Zona> zone, double coperto, double la, double lo) {
    double y = 50 / 111320.0, x = y / Math.cos(Math.toRadians(la)); double[][] p = new double[9][]; p[0] = new double[]{la, lo}; for (int i = 0; i < 8; i++) p[i + 1] = new double[]{la + y * Math.sin(i * Math.PI / 4), lo + x * Math.cos(i * Math.PI / 4)};
    Set<Integer> case1 = new HashSet<>(), altro = new HashSet<>();
    for (Zona z : zone) { if (lo < z.w - x || lo > z.e + x || la < z.s - y || la > z.n + y) continue; Set<Integer> s = z.casa ? case1 : altro; for (int i = 0; i < 9; i++) if (!s.contains(i) && z.dentro(p[i][0], p[i][1])) s.add(i); }
    if (case1.size() >= 3) return true; if (case1.size() + altro.size() >= 3) return null; return coperto >= .08;
  }

  /** Ricorda da che parte del confine si è. Per cambiare idea servono 600 metri di seguito fra le case, o 500 fuori: i paesini restano con la mappa semplice, e fermi al semaforo non cambia niente. */
  public static final class Confine {
    /** Vero fuori dalle città, null finché non si sa. */
    public Boolean fuori; public double[] p; private double metri; private boolean conta;
    public void riparti() { fuori = null; metri = 0; conta = false; p = null; }
    /** [qui]: vero fra le case, falso fuori, null se non si sa. Dice se è cambiato qualcosa. */
    public boolean guarda(Boolean qui, double la, double lo) {
      double passo = p != null ? Geo.dist(p[0], p[1], la, lo) : 0; p = new double[]{la, lo}; if (qui == null) { if (conta) metri += passo; if (fuori == null) p = null; return false; }
      if (fuori == null) { fuori = !qui; return true; }
      if (qui != fuori) { metri = 0; conta = false; return false; }
      if (conta) metri += passo; conta = true; if (metri < (qui ? 600 : 500)) return false; fuori = !qui; metri = 0; conta = false; return true;
    }
  }
}
