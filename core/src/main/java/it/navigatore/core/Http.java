package it.navigatore.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class Http {
  private Http() {}
  public static String userAgent = "NavigatoreItalia/1.0";

  public static String get(String url, int timeoutMs) throws IOException { return call(url, null, timeoutMs); }
  public static String post(String url, String json, int timeoutMs) throws IOException { return call(url, json, timeoutMs); }

  /** Un file intero, per esempio l'elenco delle strade chiuse. */
  public static byte[] file(String url, int timeoutMs) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    try {
      c.setConnectTimeout(Math.min(timeoutMs, 8000)); c.setReadTimeout(timeoutMs); c.setRequestProperty("User-Agent", userAgent);
      int code = c.getResponseCode(); if (code != 200) throw new IOException("HTTP " + code);
      return all(c.getInputStream());
    } finally { c.disconnect(); }
  }

  private static String call(String url, String body, int timeoutMs) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    try {
      c.setConnectTimeout(Math.min(timeoutMs, 6000));
      c.setReadTimeout(timeoutMs);
      c.setRequestProperty("User-Agent", userAgent);
      c.setRequestProperty("Accept", "application/json");
      if (body != null) {
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
      }
      int code = c.getResponseCode();
      InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
      String t = in == null ? "" : new String(all(in), StandardCharsets.UTF_8);
      if (code >= 400) throw new IOException("HTTP " + code + " " + (t.length() > 200 ? t.substring(0, 200) : t));
      return t;
    } finally { c.disconnect(); }
  }

  static byte[] all(InputStream in) throws IOException {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    byte[] b = new byte[16384]; int n;
    while ((n = in.read(b)) > 0) o.write(b, 0, n);
    return o.toByteArray();
  }
}
