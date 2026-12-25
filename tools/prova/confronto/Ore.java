package prova;
import it.navigatore.core.*;
import java.nio.file.*;
import java.util.*;
/** Quanto si allungano i viaggi nelle diverse ore, su un campione. */
public class Ore {
  public static void main(String[] a) throws Exception { Confronto.chiave = System.getenv("CHIAVE"); Confronto.mem = Paths.get(a[0]); String[] ore = {"2027-01-12T06:30:00", "2027-01-12T10:30:00", "2027-01-12T13:00:00", "2027-01-12T18:00:00", "2027-01-12T21:30:00", "2027-01-16T11:00:00", "2027-01-17T17:00:00"};
    int[] n = new int[3]; for (String l : Files.readAllLines(Paths.get("tools/prova/confronto/punti.csv"))) { String[] x = l.split(";"), p = x[2].split(","); int t = Integer.parseInt(x[1]); if (n[t]++ >= (t == 0 ? 24 : 12)) continue; double[] c = new double[4]; for (int i = 0; i < 4; i++) c[i] = Double.parseDouble(p[i]); StringBuilder b = new StringBuilder("#ORE;" + x[0] + ";" + t); try { b.append(';').append(Confronto.tomtom(c, "&traffic=false").scelto); for (String o : ore) { Confronto.Rif r = Confronto.tomtom(c, "&traffic=true&departAt=" + o); b.append(';').append(r.scelto / r.libero); } b.append(';').append(Confronto.tomtom(c, "&traffic=true&departAt=" + Confronto.PUNTA).scelto / Confronto.tomtom(c, "&traffic=true&departAt=" + Confronto.PUNTA).libero); System.out.println(b); } catch (Exception e) { System.out.println("#NO ore " + x[0] + " " + e.getMessage()); } }
    System.out.println("#FINE ore, richieste " + Confronto.chieste); }
}
