package btools.util;

import java.io.File;

/** Nel browser non serve: al posto di quello di BRouter, che usa funzioni del sistema assenti qui. */
public class StackSampler extends Thread {
  public StackSampler(File logfile, int interval) {}
  public void close() {}
}
