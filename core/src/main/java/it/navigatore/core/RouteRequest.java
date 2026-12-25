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

  public RouteRequest copy() {
    RouteRequest r = new RouteRequest();
    r.mode = mode; r.fromLat = fromLat; r.fromLon = fromLon; r.toLat = toLat; r.toLon = toLon;
    r.via = new ArrayList<>(via); r.heading = heading; r.avoidTolls = avoidTolls; r.avoidMotorways = avoidMotorways;
    r.avoidFerries = avoidFerries; r.scenic = scenic; r.avoidZtl = avoidZtl; r.unpaved = unpaved;
    r.alternatives = alternatives; r.exclude = new ArrayList<>(exclude);
    return r;
  }
}
