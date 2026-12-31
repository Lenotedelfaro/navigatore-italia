import it.navigatore.core.*;
import java.nio.file.*;

/** Le stesse frasi di comandi.mjs, con il motore nativo. */
public class ConfrontaComandi {
  public static void main(String[] a) throws Exception {
    Path d = Paths.get(a[0]); StringBuilder b = new StringBuilder(); long t0 = System.currentTimeMillis();
    for (Object x : Json.arr(Json.parse(new String(Files.readAllBytes(d.resolve("frasi.json")), "UTF-8")))) b.append(x).append(" | ").append(Comandi.capisci(x.toString())).append(" | ").append(Comandi.risposta(x.toString())).append('\n');
    Files.write(d.resolve("nativo-c.txt"), b.toString().getBytes("UTF-8")); System.out.println(System.currentTimeMillis() - t0 + " ms");
  }
}
