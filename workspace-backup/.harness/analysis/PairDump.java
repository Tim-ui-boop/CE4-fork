package com.ast.re4decomp;

/** Scratch: dump catalog pairs for a few rooms to see which story links are vanilla. */
public class PairDump {
  public static void main(String[] args) {
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      boolean show = args.length == 0;
      for (String a : args) {
        int r = Integer.parseInt(a.replace("r", ""), 16);
        if (p.roomA == r || p.roomB == r) show = true;
      }
      if (!show) continue;
      System.out.println(String.format("r%03x:%-2d <-> r%03x:%-2d", p.roomA, p.areaA, p.roomB, p.areaB));
    }
  }
}
