package it.navigatore.core;

import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Lettore di archivi PMTiles versione 3 su file locale. */
public final class PmTiles implements Closeable {
  private final RandomAccessFile f;
  private final long rootOff, rootLen, leafOff, dataOff;
  private final int intComp, tileComp;
  public final int minZoom, maxZoom;
  public final double west, south, east, north;
  private final Map<Long, long[][]> cache = new LinkedHashMap<Long, long[][]>(16, .75f, true) {
    @Override protected boolean removeEldestEntry(Map.Entry<Long, long[][]> e) { return size() > 32; }
  };

  public PmTiles(File file) throws IOException {
    f = new RandomAccessFile(file, "r");
    byte[] h = read(0, 127);
    if (!new String(h, 0, 7, "US-ASCII").equals("PMTiles") || h[7] != 3) { f.close(); throw new IOException("file mappa non valido"); }
    rootOff = le(h, 8, 8); rootLen = le(h, 16, 8); leafOff = le(h, 40, 8); dataOff = le(h, 56, 8);
    intComp = h[97]; tileComp = h[98];
    minZoom = h[100]; maxZoom = h[101];
    west = (int) le(h, 102, 4) / 1e7; south = (int) le(h, 106, 4) / 1e7; east = (int) le(h, 110, 4) / 1e7; north = (int) le(h, 114, 4) / 1e7;
  }

  private static long le(byte[] b, int o, int n) {
    long v = 0;
    for (int i = n - 1; i >= 0; i--) v = v << 8 | (b[o + i] & 255);
    return v;
  }

  private synchronized byte[] read(long off, int len) throws IOException {
    byte[] b = new byte[len];
    f.seek(off); f.readFully(b);
    return b;
  }

  private static byte[] gunzip(byte[] b, int comp) throws IOException {
    if (comp == 2 || (b.length > 2 && (b[0] & 255) == 0x1f && (b[1] & 255) == 0x8b)) return Http.all(new GZIPInputStream(new ByteArrayInputStream(b)));
    return b;
  }

  static long tileId(int z, int x, int y) {
    long acc = ((1L << (2 * z)) - 1) / 3;
    long n = 1L << z, d = 0, tx = x, ty = y;
    for (long s = n / 2; s > 0; s /= 2) {
      long rx = (tx & s) > 0 ? 1 : 0, ry = (ty & s) > 0 ? 1 : 0;
      d += s * s * ((3 * rx) ^ ry);
      if (ry == 0) {
        if (rx == 1) { tx = n - 1 - tx; ty = n - 1 - ty; }
        long t = tx; tx = ty; ty = t;
      }
    }
    return acc + d;
  }

  private long[][] dir(long off, long len) throws IOException {
    long[][] c = cache.get(off);
    if (c != null) return c;
    byte[] b = gunzip(read(off, (int) len), intComp);
    int[] p = {0};
    int n = (int) varint(b, p);
    long[] id = new long[n], run = new long[n], ln = new long[n], of = new long[n];
    long last = 0;
    for (int i = 0; i < n; i++) { last += varint(b, p); id[i] = last; }
    for (int i = 0; i < n; i++) run[i] = varint(b, p);
    for (int i = 0; i < n; i++) ln[i] = varint(b, p);
    for (int i = 0; i < n; i++) { long v = varint(b, p); of[i] = v == 0 && i > 0 ? of[i - 1] + ln[i - 1] : v - 1; }
    c = new long[][]{id, run, ln, of};
    cache.put(off, c);
    return c;
  }

  static long varint(byte[] b, int[] p) {
    long v = 0; int s = 0;
    while (true) { byte x = b[p[0]++]; v |= (long) (x & 127) << s; if (x >= 0) return v; s += 7; }
  }

  /** Dati decompressi della tessera, null se assente. */
  public synchronized byte[] tile(int z, int x, int y) throws IOException {
    long t = tileId(z, x, y), off = rootOff, len = rootLen;
    for (int depth = 0; depth < 4; depth++) {
      long[][] d = dir(off, len);
      int lo = 0, hi = d[0].length - 1;
      while (lo <= hi) { int m = (lo + hi) >>> 1; if (d[0][m] <= t) lo = m + 1; else hi = m - 1; }
      if (hi < 0) return null;
      if (d[1][hi] == 0) { off = leafOff + d[3][hi]; len = d[2][hi]; continue; }
      if (t - d[0][hi] >= d[1][hi]) return null;
      return gunzip(read(dataOff + d[3][hi], (int) d[2][hi]), tileComp);
    }
    return null;
  }

  public boolean covers(double lat, double lon) { return lon >= west && lon <= east && lat >= south && lat <= north; }

  @Override public void close() throws IOException { f.close(); }
}
