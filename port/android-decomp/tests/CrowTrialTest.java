package com.ast.re4decomp;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public class CrowTrialTest {
  public static void main(String[] args) throws Exception {
    byte[] retail = Files.readAllBytes(Paths.get(args[0]));
    byte[] trial = CrowTrial.swap(retail); byte[] expected = retail.clone();
    System.arraycopy(retail,0x20c,expected,0x40c,6); System.arraycopy(retail,0x40c,expected,0x20c,6);
    if (!Arrays.equals(trial,expected) || Arrays.equals(trial,retail)) throw new AssertionError();
    byte[] bad = retail.clone(); bad[1] ^= 1;
    try { CrowTrial.swap(bad); throw new AssertionError("accepted wrong list"); } catch(IOException ok) {}
    System.out.println("PASS retail perch swap, no unrelated bytes changed, wrong source rejected");
  }
}
