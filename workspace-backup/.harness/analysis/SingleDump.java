package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Scratch: list catalog rooms by door count and their PC restriction classification. */
public class SingleDump {
  public static void main(String[] args) {
    Map<Integer, List<String>> doors = new LinkedHashMap<>();
    Set<Integer> all = new TreeSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { all.add(p.roomA); all.add(p.roomB); }
    for (int room : all) {
      List<String> list = new ArrayList<>();
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
        if (p.roomA == room) list.add(String.format("%d->r%03x:%d", p.areaA, p.roomB, p.areaB));
        if (p.roomB == room) list.add(String.format("%d->r%03x:%d", p.areaB, p.roomA, p.areaA));
      }
      doors.put(room, list);
      if (list.size() <= 2) {
        String kind = DoorParity.isSingle(room) ? "SINGLE"
            : DoorParity.isRegular(room) ? "REGULAR"
            : DoorParity.isOneWay(room) ? "ONEWAY" : "nolist";
        System.out.println(String.format("r%03x n=%d %-8s %s", room, list.size(), kind,
            String.join(" ", list)));
      }
    }
    int one = 0, two = 0, more = 0;
    for (int r : all) {
      int n = doors.get(r).size();
      if (n == 1) one++; else if (n == 2) two++; else more++;
    }
    System.out.println("one=" + one + " two=" + two + " more=" + more);
  }
}
