package it.navigatore.core;

/** Una manovra lungo il percorso. */
public final class Maneuver {
  public enum Type { PARTI, DRITTO, SX, DX, LEGG_SX, LEGG_DX, STR_SX, STR_DX, TIENI_SX, TIENI_DX, INVERSIONE, ROTATORIA, USCITA_DX, USCITA_SX, IMMISSIONE, TRAGHETTO, ARRIVO }

  public Type type;
  /** Indice del punto della geometria in cui avviene. */
  public int index;
  /** Metri dall'inizio del percorso. */
  public double at;
  /** Uscita della rotatoria, 0 se non applicabile. */
  public int exit;
  /** Strada in cui si entra, vuota se sconosciuta. */
  public String street = "";
  /** Sigla della strada (A1, SS64), vuota se sconosciuta. */
  public String ref = "";

  public Maneuver(Type type, int index) { this.type = type; this.index = index; }

  public String streetLabel() {
    if (!ref.isEmpty() && !street.isEmpty() && !street.contains(ref)) return ref + " " + street;
    return street.isEmpty() ? ref : street;
  }

  /** Frase breve, senza distanza. */
  public String phrase() {
    String s = streetLabel(), su = s.isEmpty() ? "" : " in " + s;
    if (!ref.isEmpty() && street.isEmpty()) su = " sulla " + ref;
    switch (type) {
      case PARTI: return s.isEmpty() ? "Parti" : "Parti da " + s;
      case SX: return "Svolta a sinistra" + su;
      case DX: return "Svolta a destra" + su;
      case LEGG_SX: return "Svolta leggermente a sinistra" + su;
      case LEGG_DX: return "Svolta leggermente a destra" + su;
      case STR_SX: return "Svolta stretta a sinistra" + su;
      case STR_DX: return "Svolta stretta a destra" + su;
      case TIENI_SX: return "Mantieni la sinistra" + (s.isEmpty() ? "" : " per " + s);
      case TIENI_DX: return "Mantieni la destra" + (s.isEmpty() ? "" : " per " + s);
      case INVERSIONE: return "Fai inversione a U";
      case ROTATORIA: return exit > 0 ? "Alla rotatoria prendi la " + ORD[Math.min(exit, ORD.length) - 1] + " uscita" + (s.isEmpty() ? "" : " per " + s) : "Entra nella rotatoria";
      case USCITA_DX: return "Prendi l'uscita a destra" + (s.isEmpty() ? "" : " per " + s);
      case USCITA_SX: return "Prendi l'uscita a sinistra" + (s.isEmpty() ? "" : " per " + s);
      case IMMISSIONE: return "Immettiti" + (s.isEmpty() ? "" : " su " + s);
      case TRAGHETTO: return "Prendi il traghetto";
      case ARRIVO: return "Sei arrivato a destinazione";
      default: return "Prosegui dritto" + (s.isEmpty() ? "" : " su " + s);
    }
  }

  private static final String[] ORD = {"prima", "seconda", "terza", "quarta", "quinta", "sesta", "settima", "ottava", "nona", "decima"};
}
