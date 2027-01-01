package it.navigatore.core;

/**
 * Toglie il tremolio del GPS. Da fermi la posizione resta dov'è e migliora piano piano con la media dei segnali;
 * in movimento ogni segnale conta secondo la sua precisione. Si riparte appena la velocità o la distanza lo confermano.
 */
public final class Stabile {
  public double lat, lon, velocita;
  /** Direzione di marcia in gradi, -1 se non si conosce. */
  public double rotta = -1;
  public boolean fermo;
  private boolean pronto; private double varianza, tempo, peso; private int via, lontano, quieto;

  public void azzera() { pronto = false; fermo = false; rotta = -1; via = lontano = quieto = 0; }

  /** I sensori dicono che il telefono è immobile: ci si ferma subito, senza aspettare altri segnali. */
  public void ferma(double acc) { velocita = 0; if (!pronto) return; peso = Math.max(peso, 30 / Math.pow(Math.max(3, acc), 2)); if (fermo) return; fermo = true; via = lontano = 0; }

  /** Ci si sta muovendo di sicuro: il prossimo segnale conta tutto, senza aspettarne altri. */
  void riparti(double acc) { if (!fermo) return; fermo = false; via = lontano = quieto = 0; acc = Math.max(3, acc); varianza = acc * acc * 4; }

  /** @param v velocità misurata in metri al secondo, negativa se manca; @param dir direzione, negativa se manca; @param t secondi */
  public void segnale(double la, double lo, double acc, double v, double dir, double t, boolean piedi) {
    acc = Math.max(3, acc); double dt = Math.max(0.05, Math.min(30, t - tempo));
    // dopo un buco lungo si riparte da capo, ma chi era fermo e si ritrova lì vicino resta dov'era
    if (!pronto || t - tempo > 60 && !(fermo && Geo.dist(lat, lon, la, lo) < 40)) { boolean prima = pronto; pronto = true; lat = la; lon = lo; varianza = acc * acc; tempo = t; velocita = Math.max(0, v); if (dir >= 0) rotta = dir; else if (!prima) rotta = -1; fermo = false; via = lontano = quieto = 0; peso = 0; return; }
    double d = Geo.dist(lat, lon, la, lo), parte = piedi ? 0.55 : 1.4, sosta = piedi ? 0.3 : 0.8; tempo = t;
    // senza velocità misurata si usa lo spostamento, ma solo se supera l'errore del segnale
    double u = v >= 0 ? v : d > acc ? d / dt : 0;
    if (fermo) {
      double soglia = Math.max(piedi ? 10 : 14, Math.min(60, acc * 1.4));
      via = u > parte ? via + 1 : 0; lontano = d > soglia ? lontano + 1 : 0;
      if (lontano >= 4 && v >= 0 && via == 0) { // il segnale è scivolato via ma la velocità dice fermo, o coda lentissima: ci si avvicina piano, senza scatti
        double k = Math.min(1, 0.7 * dt / d); lat += (la - lat) * k; lon += (lo - lon) * k; velocita = 0; return;
      }
      if (via >= 2 || u > parte * 3 || lontano >= 4) { fermo = false; via = lontano = quieto = 0; varianza = acc * acc * 4; }
      else { // media pesata: più segnali arrivano, meno la posizione si muove
        velocita = 0; if (d <= soglia) { double p = 1 / (acc * acc); peso = Math.min(peso + p, 60 * p); double k = p / peso * 0.5; lat += (la - lat) * k; lon += (lo - lon) * k; }
        return;
      }
    }
    // filtro semplice: l'incertezza cresce con la velocità e cala con ogni segnale
    varianza += dt * Math.pow(Math.max(piedi ? 1.2 : 2.5, u * 1.3), 2);
    double k = varianza / (varianza + acc * acc); lat += (la - lat) * k; lon += (lo - lon) * k; varianza *= 1 - k;
    velocita = u; if (dir >= 0 && u > (piedi ? 0.7 : 1.5)) rotta = dir;
    quieto = u < sosta ? quieto + 1 : 0;
    if (quieto >= 3) { fermo = true; peso = 1 / (acc * acc) * 4; velocita = 0; via = lontano = 0; }
  }
}
