package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/** Scratch: list the single-door rooms of the CE4 filtered pool and the 176 cleanup pool. */
public class PcFilterRooms {
  public static void main(String[] args) {
    DoorState state = PcDoorRoute.filteredState();
    System.out.println("== single-door rooms (catalog sockets / any available)");
    for (DoorState.Room room : state.rooms()) {
      int total = 0;
      for (DoorState.Door d : state.doors()) if (d.room == room.id) total++;
      boolean pcSingle = DoorParity.isSingle(room.id);
      int us = DoorParity.usSingleArea(room.id);
      if (!room.singleDoor && us < 0) continue;
      StringBuilder areas = new StringBuilder();
      for (DoorState.Door d : state.doors()) if (d.room == room.id) areas.append(d.area).append(' ');
      System.out.println(String.format("r%03x total=%d single=%s pcSingle=%s usArea=%d oneWay=%s areas=[%s]",
          room.id, total, room.singleDoor, pcSingle, us, room.oneWay, areas.toString().trim()));
    }
    System.out.println("== rooms with >=3 catalog sockets");
    Map<Integer, List<Integer>> byRoom = new TreeMap<>();
    for (DoorState.Door d : state.doors())
      byRoom.computeIfAbsent(d.room, k -> new ArrayList<>()).add(d.area);
    for (Map.Entry<Integer, List<Integer>> e : byRoom.entrySet()) {
      if (e.getValue().size() < 3) continue;
      DoorState.Room room = state.room(e.getKey());
      System.out.println(String.format("r%03x areas=%s regular=%s oneWay=%s single=%s", e.getKey(), e.getValue(),
          DoorParity.isRegular(e.getKey()), room.oneWay, room.singleDoor));
    }
    // one seed: after 174 + 176, list remaining available doors per room
    DoorState run = PcDoorRoute.filteredState();
    Random random = new Random(0);
    DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
    so.mainPathLength = -1;
    run.createShuffledPath(so);
    DoorState.SecondaryOptions sec = new DoorState.SecondaryOptions(random);
    sec.mainPathLength = -1;
    sec.maxStraightPaths = 4;
    DoorState.SecondaryResult secr = run.createSecondaryPaths(sec);
    System.out.println("== seed 0 after 176: " + secr.branchesCompleted + " branches, single " + secr.cleanupSingleDoorLinks
        + " pair " + secr.cleanupPairLinks + " self " + secr.cleanupSelfLinks + " skipped " + secr.singleDoorSkipped
        + " budget " + secr.singleDoorBudget);
    System.out.println("== rooms still holding available doors");
    for (DoorState.Room room : run.rooms()) {
      if (room.available.isEmpty()) continue;
      StringBuilder b = new StringBuilder();
      for (DoorState.Door d : room.available) b.append(d.area).append(' ');
      System.out.println(String.format("r%03x single=%s regular=%s oneWay=%s avail=[%s]", room.id, room.singleDoor,
          DoorParity.isRegular(room.id), room.oneWay, b.toString().trim()));
    }
  }
}
