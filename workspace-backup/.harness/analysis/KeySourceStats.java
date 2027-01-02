package com.ast.re4decomp;

import java.io.File;
import java.util.*;

public class KeySourceStats {
  static final int[] KEYS = {0x3B,0x3C,0x8B,0xA7,0xA3,0x6F,0x6E,0x7B,0x82,0x8D,0x83,0x74};

  static boolean contains(int[] a, int v) { for (int x : a) if (x == v) return true; return false; }

  public static void main(String[] args) {
    File lists = new File(args[0]);
    int seeds = args.length > 1 ? Integer.parseInt(args[1]) : 60;
    int itaKeys = 0, pickups = 0, containers = 0, safeOnly = 0, shoot = 0, dropped = 0, enemy = 0;
    Map<Integer, Integer> enemyByKey = new TreeMap<>();
    Map<Integer, Integer> roomCount = new TreeMap<>();
    for (long seed = 1; seed <= seeds; seed++) {
      DoorShuffle.Options dopt = new DoorShuffle.Options();
      DoorShuffle.Deal route = DoorShuffle.generate(seed, dopt);
      ItemShuffle.Options o = new ItemShuffle.Options();
      o.enemiesDropKeyItems = true;
      ItemShuffle.Deal d = ItemShuffle.generate(seed, o, lists, route);
      Set<String> seen = new HashSet<>();
      for (ItemShuffle.OverrideEntry e : d.itaOverrides) {
        if (!seen.add(e.room + ":" + e.index)) throw new AssertionError("dup slot");
        if (!contains(KEYS, e.itemId)) continue;
        itaKeys++;
        roomCount.merge(e.room, 1, Integer::sum);
        if (contains(ItemShuffle.keyContainers(e.room), e.index)) containers++;
        else if (contains(ItemShuffle.keyPickups(e.room), e.index)) {
          pickups++;
          System.out.printf("P %03x %02x%n", e.room, e.index);
        } else safeOnly++;
      }
      for (ItemShuffle.OverrideEntry e : d.enemyOverrides) {
        if (!contains(KEYS, e.itemId)) continue;
        enemy++;
        enemyByKey.merge(e.itemId, 1, Integer::sum);
      }
    }
    System.out.println("seeds=" + seeds);
    System.out.println("ITA key placements=" + itaKeys + " pickups=" + pickups + " (shoot-down="
        + shoot + ", dropped=" + dropped + ") containers=" + containers + " safeSpot-only=" + safeOnly);
    System.out.println("enemy key drops=" + enemy + " " + enemyByKey);
    System.out.println("rooms used for keys=" + roomCount.size());
  }

  // ctrl flags are classified from gc_survey.json on the Python side.
  static int[] ctrlOf(int room, int area) { return new int[] {0}; }
}
