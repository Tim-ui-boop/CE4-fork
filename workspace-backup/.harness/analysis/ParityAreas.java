package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Scratch: check DoorParity restriction areas against the US catalog socket areas. */
public class ParityAreas {
  static Map<Integer, TreeSet<Integer>> catalogAreas() {
    Map<Integer, TreeSet<Integer>> m = new LinkedHashMap<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      m.computeIfAbsent(p.roomA, k -> new TreeSet<>()).add(p.areaA);
      m.computeIfAbsent(p.roomB, k -> new TreeSet<>()).add(p.areaB);
    }
    return m;
  }

  static void check(String table, int[][] rows, Map<Integer, TreeSet<Integer>> cat, boolean oneWay) {
    for (int[] row : rows) {
      int room = row[0];
      TreeSet<Integer> areas = cat.get(room);
      List<Integer> listed = new ArrayList<>();
      boolean source = false;
      for (int i = 1; i < row.length; i++) {
        if (oneWay && row[i] == -1) { source = true; continue; }
        listed.add(row[i]);
      }
      if (areas == null) {
        System.out.println(table + String.format(" r%03x has no US catalog socket; listed=%s", room, listed));
        continue;
      }
      for (int a : listed)
        if (!areas.contains(a))
          System.out.println(String.format("%s r%03x listed area %d not in US catalog %s%s",
              table, room, a, areas, oneWay ? (source ? " (source list)" : " (destination list)") : ""));
    }
  }

  public static void main(String[] args) {
    Map<Integer, TreeSet<Integer>> cat = catalogAreas();
    check("REGULAR", DoorParity.REGULAR, cat, false);
    check("SINGLE", DoorParity.SINGLE, cat, false);
    check("ONEWAY", DoorParity.ONEWAY, cat, true);
    check("KEY_LOCKED", DoorParity.KEY_LOCKED, cat, false);
    check("IGNORED_SOURCE", DoorParity.IGNORED_SOURCE, cat, false);
    check("NO_RETURN", DoorParity.NO_RETURN, cat, false);
    check("SEAM", DoorParity.SEAM, cat, true);
  }
}
