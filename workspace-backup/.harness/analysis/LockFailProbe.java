package com.ast.re4decomp;

import java.io.File;
import java.util.*;

public class LockFailProbe {
  public static void main(String[] args) throws Exception {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 256;
    for (boolean local : new boolean[] {false, true}) {
      int fail = 0, total = 0;
      Map<String, Integer> msgs = new TreeMap<>();
      for (int seed = 0; seed < seeds; seed++) {
        DoorShuffle.Options options = new DoorShuffle.Options();
        options.sameStageOnly = local;
        options.minimumRooms = 3;
        options.straightPaths = 1;
        DoorShuffle.Deal route = DoorShuffle.generate(seed, options);
        if (!route.proven) continue;
        total++;
        ItemShuffle.Options io = new ItemShuffle.Options();
        io.enemiesDropKeyItems = false;
        try {
          ItemShuffle.Deal d = ItemShuffle.generate(seed, io, null, route);
          for (int k : new int[] {0x3B,0x3C,0x8B,0xA7,0xA3,0x6F,0x6E,0x7B,0x82,0x8D,0x83,0x74}) {
            boolean found = false;
            for (ItemShuffle.OverrideEntry e : d.itaOverrides) if (e.itemId == k) found = true;
            for (ItemShuffle.OverrideEntry e : d.enemyOverrides) if (e.itemId == k) found = true;
            if (!found) throw new RuntimeException("missing key " + Integer.toHexString(k));
          }
        } catch (RuntimeException ex) {
          fail++;
          msgs.merge(ex.getMessage() == null ? ex.toString() : ex.getMessage(), 1, Integer::sum);
        }
      }
      System.out.println("local=" + local + " dealt=" + total + " fail=" + fail + " " + msgs);
    }
    // Also default options, items+doors, enemy keys off and on.
    for (boolean enemy : new boolean[] {false, true}) {
      for (boolean local : new boolean[] {false, true}) {
        int fail = 0, total = 0;
        Map<String, Integer> msgs = new TreeMap<>();
        for (int seed = 0; seed < seeds; seed++) {
          DoorShuffle.Options options = new DoorShuffle.Options();
          options.sameStageOnly = local;
          DoorShuffle.Deal route = DoorShuffle.generate(seed, options);
          if (!route.proven) continue;
          total++;
          ItemShuffle.Options io = new ItemShuffle.Options();
          io.enemiesDropKeyItems = enemy;
          try {
            ItemShuffle.generate(seed, io, new File(".harness/alllists/disc/files"), route);
          } catch (RuntimeException ex) {
            fail++;
            msgs.merge(ex.getMessage() == null ? ex.toString() : ex.getMessage(), 1, Integer::sum);
          }
        }
        System.out.println("default local=" + local + " enemyKeys=" + enemy + " dealt=" + total
            + " fail=" + fail + " " + msgs);
      }
    }
  }
}
