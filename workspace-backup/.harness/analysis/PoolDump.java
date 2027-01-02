package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Scratch: classify the 82-room PC-row US pool against CE4 holds. */
public class PoolDump {
  static String names(int[] a) {
    StringBuilder b = new StringBuilder();
    for (int r : a) {
      if (b.length() > 0) b.append(' ');
      b.append(String.format("r%03x", r));
    }
    return b.toString();
  }

  static boolean in(int[] a, int v) {
    for (int x : a) if (x == v) return true;
    return false;
  }

  static boolean areaIn(int[][] table, int room, int area) {
    for (int[] row : table) if (row[0] == room && row[1] == area) return true;
    return false;
  }

  static boolean roomIn(int[][] table, int room) {
    for (int[] row : table) if (row[0] == room) return true;
    return false;
  }

  public static void main(String[] args) {
    Set<Integer> pool = PcDoorRoute.poolRooms();
    System.out.println("pool size " + pool.size());
    Set<Integer> transitionRooms = new LinkedHashSet<>();
    for (int[] t : DoorParity.TRANSITIONS) { transitionRooms.add(t[0]); transitionRooms.add(t[1]); }
    for (int room : new java.util.TreeSet<>(pool)) {
      List<String> flags = new ArrayList<>();
      if (DoorParity.isRegular(room)) flags.add("REGULAR");
      if (DoorParity.isSingle(room)) flags.add("SINGLE");
      if (DoorParity.isOneWay(room)) flags.add("ONEWAY");
      if (DoorParity.isSecondary(room)) flags.add("SECONDARY");
      if (roomIn(DoorParity.KEY_LOCKED, room)) flags.add("KEY_LOCKED");
      if (transitionRooms.contains(room)) flags.add("TRANSITION");
      if (in(DoorParity.DRAWN_REGULAR, room)) flags.add("DRAWN_REG");
      if (in(DoorParity.DRAWN_DIRECTIONAL, room)) flags.add("DRAWN_DIR");
      if (in(DoorParity.ROLE_ORDER, room)) flags.add("ROLE");
      if (in(DoorParity.SEAM_ROOMS, room)) flags.add("SEAM");
      for (int[] d : DoorParity.PINNED) if (d[0] == room) flags.add("PINNED_" + d[1]);
      int doors = 0;
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS)
        if (p.roomA == room || p.roomB == room) doors++;
      System.out.println(String.format("r%03x doors=%d %s", room, doors, String.join(" ", flags)));
    }
  }
}
