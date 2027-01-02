package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/** Scratch: where does the PC 174 main-path walk stop on the full catalog state? */
public class PcDeadEnd {
  static Map<Integer, List<Integer>> doorAreas() {
    Map<Integer, List<Integer>> m = new LinkedHashMap<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      m.computeIfAbsent(p.roomA, k -> new ArrayList<>()).add(p.areaA);
      m.computeIfAbsent(p.roomB, k -> new ArrayList<>()).add(p.areaB);
    }
    return m;
  }

  static DoorState build() {
    DoorState state = DoorState.fromCatalog();
    Map<Integer, List<Integer>> doors = doorAreas();
    for (Map.Entry<Integer, List<Integer>> e : doors.entrySet())
      if (e.getValue().size() <= 1) state.room(e.getKey()).singleDoor = true;
    for (Map.Entry<Integer, List<Integer>> e : doors.entrySet()) {
      int room = e.getKey();
      for (int area : e.getValue()) {
        if (!DoorParity.ignoredSource(room, area) && !DoorParity.noReturn(room, area)) continue;
        DoorState.Room r = state.room(room);
        for (DoorState.Door d : new ArrayList<>(r.available))
          if (d.area == area) {
            r.available.remove(d);
            if (!r.blocked.contains(d)) r.blocked.add(d);
          }
      }
    }
    return state;
  }

  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 60;
    Map<String, Integer> stuck = new TreeMap<>();
    int total = 0;
    for (int s = 0; s < seeds; s++) {
      DoorState state = build();
      Random random = new Random(s);
      DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
      so.mainPathLength = -1;
      DoorState.ShuffledResult sr = state.createShuffledPath(so);
      total += sr.pathRoomIds.size();
      if (sr.failedNoAvailableDoor > 0) {
        int last = sr.pathRoomIds.get(sr.pathRoomIds.size() - 1);
        DoorState.Room room = state.room(last);
        StringBuilder b = new StringBuilder();
        b.append(String.format("r%03x", last));
        b.append("(oneWay=").append(room.oneWay).append(",areas=");
        for (DoorState.Door d : room.blocked) b.append("b").append(d.area).append(",");
        for (DoorState.Door d : room.used) b.append("u").append(d.area).append(",");
        b.append(")");
        stuck.merge(b.toString(), 1, Integer::sum);
      }
      if (s < 8) {
        System.out.println(String.format("seed=%d path=%d failedNoDoor=%d selectedEnd=r%03x skipMiss=%d skipNoDoor=%d",
            s, sr.pathRoomIds.size(), sr.failedNoAvailableDoor, sr.selectedEndRoom,
            sr.destinationSkippedMissingDoor, sr.destinationSkippedNoDoor));
      }
    }
    System.out.println("avg path " + (total / (double) seeds));
    for (Map.Entry<String, Integer> e : stuck.entrySet())
      System.out.println("  " + e.getValue() + " x stuck at " + e.getKey());
  }
}
