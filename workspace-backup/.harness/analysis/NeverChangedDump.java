package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Scratch: detail the catalog rooms that never change in the active planner. */
public class NeverChangedDump {
  public static void main(String[] args) {
    Set<Integer> never = new TreeSet<>();
    for (String s : args) never.add(Integer.parseInt(s.replace("r", ""), 16));
    for (int room : never) {
      List<String> doors = new ArrayList<>();
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
        if (p.roomA == room) doors.add(String.format("%d->r%03x:%d", p.areaA, p.roomB, p.areaB));
        if (p.roomB == room) doors.add(String.format("%d->r%03x:%d", p.areaB, p.roomA, p.areaA));
      }
      StringBuilder tr = new StringBuilder();
      for (int i = 0; i < DoorParity.TRANSITIONS.length; i++) {
        int[] t = DoorParity.TRANSITIONS[i];
        if (t[0] == room) {
          DoorAnchors.Anchor a = DoorAnchors.ALL[i];
          tr.append(String.format(" AS_SRC(area=%s dst=r%03x jump=%s)", a.srcArea < 0 ? "jump" : a.srcArea,
              a.dstRoom, a.jumpTarget == 0 ? "none" : String.format("r%03x", a.jumpTarget)));
        }
        if (t[1] == room) {
          tr.append(String.format(" AS_DST(from=r%03x)", t[0]));
        }
      }
      StringBuilder key = new StringBuilder();
      for (int[] row : DoorShuffle.KEYED_DOOR_ROOMS)
        if (row[0] == room) key.append(" key:").append(row[1]);
      System.out.println(String.format("r%03x doors=[%s]%s%s", room, String.join(" ", doors),
          tr, key));
    }
  }
}
