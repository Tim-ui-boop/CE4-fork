package com.ast.re4decomp;

import java.io.File;
import java.util.*;

public class KeyRuleSweep {
  public static void main(String[] args) throws Exception {
    File lists = new File(args[0]);
    int seeds = args.length > 1 ? Integer.parseInt(args[1]) : 200;
    for (boolean local : new boolean[] {false, true}) {
      int ok = 0, fail = 0, enemy = 0, containers = 0, pickups = 0, safeOnly = 0;
      Map<String, Integer> failures = new TreeMap<>();
      Map<Integer, Integer> roomsUsed = new TreeMap<>();
      for (int seed = 0; seed < seeds; seed++) {
        DoorShuffle.Options dopt = new DoorShuffle.Options();
        dopt.sameStageOnly = local;
        DoorShuffle.Deal route = DoorShuffle.generate(seed, dopt);
        if (!route.proven) { fail++; failures.merge("route:" + route.failure, 1, Integer::sum); continue; }
        ItemShuffle.Options o = new ItemShuffle.Options();
        o.enemiesDropKeyItems = true;
        try {
          ItemShuffle.Deal d = ItemShuffle.generate(seed, o, lists, route);
          ok++;
          Set<Integer> keys = new HashSet<>();
          for (ItemShuffle.OverrideEntry e : d.itaOverrides) {
            roomsUsed.merge(e.room, 1, Integer::sum);
            if (!isKey(e.itemId)) continue;
            keys.add(e.itemId);
            if (contains(ItemShuffle.keyContainers(e.room), e.index)) containers++;
            else if (contains(ItemShuffle.keyPickups(e.room), e.index)) pickups++;
            else safeOnly++;
          }
          for (ItemShuffle.OverrideEntry e : d.enemyOverrides) {
            if (!isKey(e.itemId)) continue;
            enemy++; keys.add(e.itemId);
            roomsUsed.merge(e.room, 1, Integer::sum);
          }
          if (keys.size() != 12) throw new AssertionError("placed keys " + keys.size());
        } catch (RuntimeException ex) {
          fail++;
          failures.merge(ex.getMessage() == null ? ex.toString() : ex.getMessage(), 1, Integer::sum);
        }
      }
      System.out.println("local=" + local + " seeds=" + seeds + " ok=" + ok + " fail=" + fail
          + " itaPickups=" + pickups + " containers=" + containers + " safeOnly=" + safeOnly
          + " enemy=" + enemy + " roomsUsed=" + roomsUsed.size());
      for (Map.Entry<String, Integer> e : failures.entrySet())
        System.out.println("  fail x" + e.getValue() + ": " + e.getKey());
    }
  }

  static boolean isKey(int id) {
    for (int k : new int[] {0x3B,0x3C,0x8B,0xA7,0xA3,0x6F,0x6E,0x7B,0x82,0x8D,0x83,0x74})
      if (id == k) return true;
    return false;
  }

  static boolean contains(int[] a, int v) { for (int x : a) if (x == v) return true; return false; }
}
