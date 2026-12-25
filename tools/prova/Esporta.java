import it.navigatore.core.*;
import java.io.File;
import java.nio.file.*;
import java.util.*;
/** Scrive in GeoJSON il percorso offline di prova, per analizzarne la geometria. */
public class Esporta {
  public static void main(String[] a) throws Exception {
    OfflineRouter o = new OfflineRouter(new File(a[0]), new File("app/src/main/assets/brouter"), 256); RouteRequest q = new RouteRequest(); q.fromLat = 44.4938; q.fromLon = 11.3387; q.toLat = 44.5100; q.toLon = 11.3600; q.mode = RouteRequest.Mode.AUTO;
    int i = 0; for (Route r : o.route(q)) Files.write(Paths.get("schermate/percorso" + i++ + ".json"), r.toGeoJson().getBytes("UTF-8"));
  }
}
