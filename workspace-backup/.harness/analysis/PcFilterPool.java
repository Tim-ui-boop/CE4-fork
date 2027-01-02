package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Scratch: what source doors are left after 174 (PC 176 cleanup pool vs every legal leftover)? */
public class PcFilterPool {
  static boolean hasUsedTrigger(DoorState state, DoorState.Room room) {
    for (DoorState.Door d : state.usedDoors) if (d.room == room.id) return true;
    return false;
  }

  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 3;
    for (int s = 0; s < seeds; s++) {
      DoorState state = PcDoorRoute.filteredState();
      Random random = new Random(s);
      DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
      so.mainPathLength = -1;
      DoorState.ShuffledResult sr = state.createShuffledPath(so);
      int pcCleanup = 0, allUsedTriggerSources = 0, allLeftoverSources = 0, allLeftoverDest = 0;
      StringBuilder extra = new StringBuilder();
      int termini = 0;
      for (DoorState.Room room : state.rooms()) {
        if (room.singleDoor && room.available.size() == 1 && room.id != 0x100
            && state.mainPathFinalRoomId != room.id) termini++;
      }
      for (DoorState.Room room : state.rooms()) {
        boolean used = hasUsedTrigger(state, room);
        boolean regular = DoorParity.isRegular(room.id);
        boolean oneWay = room.oneWay;
        int[] allowed = regular ? DoorParity.regularAreas(room.id)
            : oneWay ? DoorParity.oneWaySourceAreas(room.id) : null;
        for (DoorState.Door d : room.available) {
          if (state.usedDoors.contains(d)) continue;
          if (used && (regular || oneWay) && allowed != null) {
            boolean in = false;
            for (int a : allowed) if (a == d.area) in = true;
            if (in) pcCleanup++;
          }
          boolean src = DoorParity.pcCleanupSource(d.room, d.area, true);
          boolean dst = DoorParity.pcDestination(d.room, d.area, true);
          if (used && src) allUsedTriggerSources++;
          if (src) allLeftoverSources++;
          if (dst) allLeftoverDest++;
          if (!used && src && extra.length() < 400) {
            extra.append(String.format(" r%03x:%d(%s%s)", room.id, d.area, src ? "S" : "-", dst ? "D" : "-"));
          }
        }
      }
      System.out.println("seed " + s + ": termini=" + termini + " pcCleanupPool=" + pcCleanup
          + " usedTriggerSources(all rooms)=" + allUsedTriggerSources
          + " leftoverSources(all)=" + allLeftoverSources + " leftoverDest(all)=" + allLeftoverDest);
      System.out.println("   unused-room leftover sources:" + extra);
    }
  }
}
