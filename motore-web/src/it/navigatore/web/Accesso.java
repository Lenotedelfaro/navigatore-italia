package it.navigatore.web;

import java.io.Closeable;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSByRef;

/** Fa le veci di RandomAccessFile: i byte stanno nella memoria del browser e li legge il lavoratore che ospita il motore. */
public final class Accesso implements Closeable {
  private final String nome; private long pos;

  public Accesso(File f, String modo) throws IOException {
    nome = f.getName(); if (lunghezza(nome) <= 0) throw new IOException("datafile " + nome + " not found");
  }
  public long length() { return (long) lunghezza(nome); }
  public void seek(long p) { pos = p; }
  public void readFully(byte[] b) throws IOException { readFully(b, 0, b.length); }
  public void readFully(byte[] b, int off, int n) throws IOException {
    if (n == 0) return;
    if (leggi(nome, pos, b, off, n) != n) throw new EOFException("pezzo non scaricato");
    pos += n;
  }
  /** Falso se quel pezzo di file non è stato scaricato: si salva solo la regione che interessa. */
  public static boolean presente(String nome, long da, int n) { return presente0(nome, da, n); }
  @Override public void close() throws IOException {}

  @JSBody(params = "n", script = "return self.PARTIORA.lunghezza(n);") private static native double lunghezza(String n);
  @JSBody(params = {"n", "da", "q"}, script = "return self.PARTIORA.presente(n, da, q);") private static native boolean presente0(String n, double da, int q);
  @JSBody(params = {"n", "da", "b", "off", "q"}, script = "return self.PARTIORA.leggi(n, da, b, off, q);") private static native int leggi(String n, double da, @JSByRef byte[] b, int off, int q);
}
