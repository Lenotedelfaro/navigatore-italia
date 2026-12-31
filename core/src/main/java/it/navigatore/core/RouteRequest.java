package it.navigatore.core;

import java.util.ArrayList;
import java.util.List;

public final class RouteRequest {
  public enum Mode { AUTO, MOTO, PIEDI }

  public Mode mode = Mode.AUTO;
  public double fromLat, fromLon, toLat, toLon;
  /** Tappe intermedie {lat, lon}. */
  public List<double[]> via = new ArrayList<>();
  /** Direzione di marcia in gradi, -1 se ignota. */
  public double heading = -1;
  public boolean avoidTolls, avoidMotorways, avoidFerries, scenic, avoidZtl = true;
  /** 0 evita, 1 consenti, 2 preferisci. */
  public int unpaved = 0;
  public int alternatives = 2;
  /** Aree vietate, poligoni {lon, lat, lon, lat, ...}. */
  public List<double[]> exclude = new ArrayList<>();
  /** Punti chiusi {lat, lon}: Valhalla li usa al posto delle aree che li contengono, perché valgono anche sulla via in cui ci si trova. */
  public List<double[]> punti = new ArrayList<>();
  /** Riquadri da evitare {sud, ovest, nord, est}, per il servizio con il traffico: al massimo dieci. */
  public List<double[]> riquadri = new ArrayList<>();
  /** Partenza e arrivo sono già su strade percorse: non serve cercare un punto collegato. */
  public boolean suStrada;
  /** Millesimi di secondo dopo cui il calcolo sul telefono rinuncia; 0 = mai. */
  public long massimo;
  /** Riceve il percorso migliore appena trovato sul telefono, mentre si cercano ancora le alternative. */
  public java.util.function.Consumer<Route> prima;
  /** Attesa massima della rete in millisecondi: poca quando si sta guidando. */
  public int attesa = 15000;
  /** Riquadri {sud, ovest, nord, est} appena dietro chi guida: chiudendoli il servizio cerca una strada in avanti. */
  public List<double[]> dietro = new ArrayList<>();
  /** Si vogliono anche i punti in cui c'è coda. */
  public boolean code;

  public RouteRequest copy() {
    RouteRequest r = new RouteRequest();
    r.mode = mode; r.fromLat = fromLat; r.fromLon = fromLon; r.toLat = toLat; r.toLon = toLon;
    r.via = new ArrayList<>(via); r.heading = heading; r.avoidTolls = avoidTolls; r.avoidMotorways = avoidMotorways;
    r.avoidFerries = avoidFerries; r.scenic = scenic; r.avoidZtl = avoidZtl; r.unpaved = unpaved;
    r.alternatives = alternatives; r.exclude = new ArrayList<>(exclude); r.riquadri = new ArrayList<>(riquadri); r.punti = new ArrayList<>(punti); r.attesa = attesa; r.suStrada = suStrada; r.massimo = massimo; r.prima = prima; r.code = code; r.dietro = new ArrayList<>(dietro);
    return r;
  }
}
