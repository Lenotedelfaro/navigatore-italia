package it.navigatore.core;

/**
 * Unisce il GPS ai sensori del telefono. Il giroscopio segue le curve nell'istante in cui avvengono, mentre il GPS le vede un secondo dopo;
 * l'accelerometro distingue chi è fermo da un segnale che balla; la bussola dice dove si guarda quando si cammina o si è fermi;
 * in galleria si va avanti alla velocità di prima. Se i sensori mancano resta il solo GPS, con le regole di {@link Stabile}.
 */
public final class Fusione {
  public double lat, lon, velocita;
  /** Direzione in gradi, -1 se non si conosce. */
  public double rotta = -1;
  public boolean fermo;
  /** Il GPS tace: la posizione è calcolata. */
  public boolean stimata;
  /** Nessun percorso in corso: da fermi il veicolo resta inchiodato dov'è, perché non c'è una strada che nasconda il segnale che balla. */
  public boolean libera;
  /** Vero se il veicolo è inchiodato: posizione e direzione non cambiano finché non ci si muove davvero. */
  public boolean ancorata;
  /** Quanto può sbagliare la velocità misurata, in metri al secondo; zero se il telefono non lo dice. Va scritta prima di {@link #gps}. */
  public double erroreV;
  private double aLat, aLon, aAcc, dPrima, tPrima; private int via, veloci, lontano;
  private final Stabile base = new Stabile();
  private boolean piedi, incerta = true, pronta;
  private double tGps = -1e9, vGps, tAvanza = -1, passo;
  // giroscopio: deriva imparata da fermi, e le ultime direzioni per confrontarle con il GPS, che arriva in ritardo
  private double tBussola = -1e9; // la prima lettura della bussola
  private double deriva, tGiro = -1e9, tMano = -1e9, girato; private int sbagli;
  private final double[] st = new double[96], sr = new double[96]; private int si;
  // accelerometro: quanto vibra il telefono in marcia e da fermo, imparato strada facendo
  private double scossa = -1, tScossa = -1e9, quietoDa = -1, inMarcia = -1, inSosta = -1;

  public void azzera() { base.azzera(); rotta = -1; incerta = true; pronta = false; stimata = false; tGps = -1e9; tAvanza = -1; sbagli = 0; ancorata = false; tBussola = -1e9; }
  /** Vero se il giroscopio sta lavorando. */
  public boolean gira(double t) { return t - tGiro < 0.5; }

  /**
   * @param g velocità di rotazione attorno alla verticale, gradi al secondo, positiva in senso orario
   * @param altro rotazione attorno agli altri assi: se è forte il telefono è in mano, non è l'auto che curva
   */
  public void giro(double g, double altro, double t) {
    double dt = t - tGiro; tGiro = t; if (dt <= 0 || dt > 0.5) return;
    girato = Math.max(Math.abs(g - deriva), Math.abs(altro));
    if (fermo && quieto(t) && Math.abs(g) < 4) { deriva += (g - deriva) * Math.min(1, dt * 0.5); return; }
    if (!piedi && (Math.abs(altro) > 45 || Math.abs(g) > 80)) tMano = t;
    if (rotta < 0 || !piedi && (t - tMano < 0.8 || (fermo || ancorata) && velocita < 0.3)) return;
    rotta = norma(rotta + (g - deriva) * dt);
    if (t - st[(si + 95) % 96] >= 0.045) { st[si] = t; sr[si] = rotta; si = (si + 1) % 96; }
  }

  /** @param a accelerazione senza la gravità, in metri al secondo quadrato */
  public void scossa(double a, double t) {
    double dt = Math.max(0.005, Math.min(0.5, t - tScossa)); tScossa = t; double k = Math.min(1, dt / 0.6);
    scossa = scossa < 0 ? a * a : scossa + (a * a - scossa) * k; double r = Math.sqrt(scossa), k2 = Math.min(1, dt / 12);
    if (t - tGps < 1.5) { if (vGps > 4) inMarcia = inMarcia < 0 ? r : inMarcia + (r - inMarcia) * k2; else if (vGps >= 0 && vGps < 0.25) inSosta = inSosta < 0 ? r : inSosta + (r - inSosta) * k2; }
    double soglia = inMarcia > 0 && inSosta > 0 && inMarcia > inSosta * 1.6 ? Math.max(0.05, Math.min(0.45, Math.sqrt(inMarcia * inSosta))) : 0.12;
    if (r < soglia && girato < 1.5) { if (quietoDa < 0) quietoDa = t; } else quietoDa = -1;
  }
  /** Il telefono non trema e non gira da almeno un secondo. */
  public boolean quieto(double t) { return quietoDa >= 0 && t - tScossa < 1 && t - quietoDa > 1.2; }

  /** @param dir dove punta il telefono, gradi dal nord vero; @param errore incertezza in gradi */
  public void bussola(double dir, double errore, double t) {
    if (errore > 35) return;
    if (piedi) { rotta = rotta < 0 || incerta ? dir : norma(rotta + Geo.angle(rotta, dir) * 0.12); incerta = false; }
    else if (incerta && velocita < 1.5) { // da fermi vale solo all'inizio: vicino al motore balla, e col telefono in mano l'auto girerebbe a ogni movimento
      if (rotta < 0) tBussola = t; else if (t - tBussola > 2.5) return;
      rotta = rotta < 0 ? dir : norma(rotta + Geo.angle(rotta, dir) * 0.1); } // solo per il disegno: la prima direzione vera la dà il movimento
  }
  /** La direzione viene dalla bussola di un'auto ferma: non basta per scegliere da che parte partire. */
  public boolean incerta() { return incerta; }

  /** @param v velocità misurata in metri al secondo, negativa se manca; @param dir direzione, negativa se manca; @param t secondi */
  public void gps(double la, double lo, double acc, double v, double dir, double t, boolean aPiedi) {
    if (aPiedi != piedi) { piedi = aPiedi; incerta = true; }
    boolean quieto = quieto(t); stimata = false; tAvanza = -1; passo = 0; vGps = v; tGps = t;
    boolean mosso = ancorata && libera && parte(la, lo, acc, v, quieto, t); if (mosso) { ancorata = false; base.riparti(acc); }
    // il telefono è immobile: una velocità piccola è solo rumore del segnale
    if (quieto && v < 1.6 && pronta) { base.segnale(la, lo, acc, 0, -1, t, piedi); base.ferma(acc); } else base.segnale(la, lo, acc, v, dir, t, piedi);
    boolean primo = !pronta; pronta = true; lat = base.lat; lon = base.lon; velocita = base.velocita; fermo = base.fermo;
    if (!libera) ancorata = false; else if (!mosso) inchioda(la, lo, acc, v, quieto, primo); tPrima = t;
    if (fermo || dir < 0 || v < (piedi ? 0.9 : 1.8)) return;
    if (piedi && !incerta && t - tGiro < 1) return; // camminando conta dove si guarda
    if (rotta < 0 || incerta || !gira(t) || t - tMano < 1.5) { corregge(dir, 1); incerta = false; sbagli = 0; return; }
    double e = Geo.angle(allora(t - 0.5), dir);
    if (Math.abs(e) > 45) { if (++sbagli >= 2) { corregge(dir, 1); sbagli = 0; } }
    else { sbagli = 0; double k = Math.max(0.06, 0.3 * v / (v + 5)); corregge(norma(rotta + e * k), 0); for (int i = 0; i < 96; i++) sr[i] = norma(sr[i] + e * k); }
  }
  /**
   * Vero se ci si sta muovendo davvero. Al chiuso il GPS inventa anche la velocità: perciò, se non è alta e sicura, ci si deve anche allontanare
   * di quanto quella velocità promette, per due segnali di fila.
   */
  private boolean parte(double la, double lo, double acc, double v, boolean quieto, double t) {
    double d = Geo.dist(aLat, aLon, la, lo), cresce = d - dPrima, atteso = v * Math.max(0.5, Math.min(10, t - tPrima));
    if (v - erroreV <= (piedi ? 0.55 : 1.4) || quieto && v < 3) { via = veloci = 0; return false; }
    v -= 2 * erroreV; if (v > (piedi ? 2 : 5) && acc <= 15 && !quieto) return true;
    veloci = v > (piedi ? 1.8 : 3.5) ? veloci + 1 : 0; if (veloci >= 2) return true;
    via = cresce > 0.4 * atteso ? via + 1 : 0; return via >= 2 && d > Math.max(piedi ? 4 : 6, 0.6 * acc);
  }
  /** Da fermi il punto disegnato non segue il segnale: si sposta una volta sola se ne arriva uno molto più preciso, o se resta lontano a lungo. */
  private void inchioda(double la, double lo, double acc, double v, boolean quieto, boolean primo) {
    acc = Math.max(3, acc);
    if (!ancorata) { if (!fermo && !(primo && v < (piedi ? 0.55 : 1.4))) return; ancorata = true; aLat = lat; aLon = lon; aAcc = acc; via = veloci = lontano = 0; dPrima = 0; }
    else { double d = Geo.dist(aLat, aLon, la, lo); lontano = v < 0 ? d > Math.max(18, 2.5 * acc) ? lontano + 1 : 0 : d > Math.max(25, 3 * acc) && !(quieto && d < 60 + 2 * acc) ? lontano + 1 : 0; double cresce = d - dPrima; dPrima = d;
      if (v < 0 && lontano >= 2 && cresce > 3) { ancorata = false; lat = la; lon = lo; base.riparti(acc); return; } // chi non dà la velocità si capisce dallo spostamento
      if (d > 3 * (acc + aAcc) && d > 40 || lontano >= 8 || aAcc > 12 && acc <= aAcc * 0.5 && d > 3) { aLat = la; aLon = lo; aAcc = acc; lontano = 0; } else if (d <= 3) aAcc = Math.min(aAcc, acc); }
    lat = aLat; lon = aLon; velocita = 0; fermo = true;
  }
  private void corregge(double r, int tutto) { rotta = norma(r); if (tutto == 1) for (int i = 0; i < 96; i++) sr[i] = rotta; }
  private double allora(double t) { double d = 1e9, r = rotta; for (int i = 0; i < 96; i++) if (Math.abs(st[i] - t) < d) { d = Math.abs(st[i] - t); r = sr[i]; } return d < 0.3 ? r : rotta; }

  /**
   * Metri fatti dall'ultima chiamata mentre il GPS tace, zero se risponde. Da chiamare circa una volta al secondo durante la guida.
   * In coda dentro una galleria ci si ferma, quando il telefono smette di vibrare, e poi si riparte piano.
   */
  public double avanza(double t) {
    double muto = t - tGps; if (muto < 2.5 || muto > 900 || !pronta) { if (muto > 900) stimata = false; return 0; }
    if (tAvanza < 0) { if (fermo || vGps < 3) return 0; tAvanza = tGps; passo = vGps; }
    double dt = Math.min(5, t - tAvanza); tAvanza = t; stimata = true;
    if (scossa >= 0 && quieto(t)) passo = 0; else if (passo < vGps) passo = Math.min(vGps, passo + 1.2 * dt);
    velocita = passo; return passo * dt;
  }
  /** Senza percorso si va dritti, o dove dice il giroscopio, per non più di venti secondi. */
  public void prolunga(double metri, double t) { if (t - tGps > 20 || rotta < 0) return; double a = Math.toRadians(rotta); lat += metri * Math.cos(a) / 111320; lon += metri * Math.sin(a) / (111320 * Math.cos(Math.toRadians(lat))); }

  private static double norma(double d) { d %= 360; return d < 0 ? d + 360 : d; }
}
