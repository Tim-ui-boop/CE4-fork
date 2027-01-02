package com.ast.re4decomp;

import java.io.File;
import java.lang.reflect.Method;
import java.util.*;

public class KeySourceProbe {
  public static void main(String[] args) throws Exception {
    File lists = new File(args[0]);
    Method scan = ItemShuffle.class.getDeclaredMethod("scanLiveByRoom", File.class);
    scan.setAccessible(true);
    @SuppressWarnings("unchecked")
    Map<Integer, List<Integer>> live = (Map<Integer, List<Integer>>) scan.invoke(null, lists);
    System.out.println("scanned rooms with slots: " + live.size());
    List<Integer> withSlots = new ArrayList<>();
    for (Map.Entry<Integer, List<Integer>> e : live.entrySet())
      if (!e.getValue().isEmpty()) withSlots.add(e.getKey());
    System.out.println("eligible rooms: " + withSlots.size());
    for (int r : withSlots) System.out.printf("r%03x %s%n", r, live.get(r).stream()
        .map(v -> String.format("%02x", v)).toList());
    for (int r : new int[] {0x21A, 0x30C, 0x203, 0x11E, 0x209, 0x327, 0x219, 0x211, 0x212})
      System.out.printf("probe r%03x -> %s%n", r, live.get(r));
  }
}
