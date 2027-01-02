package com.ast.re4decomp;

import java.util.List;

/** Scratch: catalog sockets and parity tables for the 15 transition rooms. */
public class TransitionRoomDump {
  public static void main(String[] args) {
    int[] src = {0x106, 0x108, 0x10B, 0x215, 0x221, 0x225, 0x226, 0x22A, 0x22B, 0x30A, 0x30B, 0x316, 0x30F, 0x312};
    for (int room : src) {
      System.out.printf("r%03x:%n", room);
      StringBuilder pairs = new StringBuilder();
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
        if (p.roomA == room)
          pairs.append(String.format("  pair r%03x:%d <-> r%03x:%d%n", p.roomA, p.areaA, p.roomB, p.areaB));
        if (p.roomB == room)
          pairs.append(String.format("  pair r%03x:%d <-> r%03x:%d%n", p.roomA, p.areaA, p.roomB, p.areaB));
      }
      System.out.print(pairs.length() == 0 ? "  (no catalog pair)\n" : pairs.toString());
      System.out.printf("  parity: regular=%s single=%s oneWay=%s filteredSingle=%d%n",
          DoorParity.isRegular(room), DoorParity.isSingle(room), DoorParity.isOneWay(room),
          DoorParity.filteredSingleArea(room));
      if (DoorParity.isOneWay(room)) {
        System.out.println("     oneWayDest=" + java.util.Arrays.toString(DoorParity.oneWayDestinationAreas(room))
            + " oneWaySrc=" + java.util.Arrays.toString(DoorParity.oneWaySourceAreas(room)));
      }
      for (int[] t : DoorParity.TRANSITIONS)
        if (t[0] == room) System.out.printf("  transition -> r%03x%n", t[1]);
    }
    System.out.println("\nAll DoorCatalog rooms:");
    List<Integer> rooms = new java.util.ArrayList<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      if (!rooms.contains(p.roomA)) rooms.add(p.roomA);
      if (!rooms.contains(p.roomB)) rooms.add(p.roomB);
    }
    java.util.Collections.sort(rooms);
    StringBuilder b = new StringBuilder();
    for (int r : rooms) b.append(String.format("r%03x ", r));
    System.out.println(b);
    for (int room : new int[] {0x227, 0x228, 0x226, 0x22A, 0x22B, 0x221, 0x222}) {
      System.out.printf("r%03x in catalog=%s%n", room, rooms.contains(room));
    }
  }
}
