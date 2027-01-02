package com.ast.re4decomp;

import java.util.Random;

/** Scratch: print the 174 ShuffledResult summary and path for one seed. */
public class PcFilterShuffled {
  static String names(Iterable<Integer> rooms) {
    StringBuilder b = new StringBuilder();
    for (int r : rooms) {
      if (b.length() > 0) b.append(' ');
      b.append(String.format("r%03x", r));
    }
    return b.toString();
  }

  public static void main(String[] args) {
    int seed = args.length > 0 ? Integer.parseInt(args[0]) : 0;
    DoorState state = PcDoorRoute.filteredState();
    Random random = new Random(seed);
    DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
    so.mainPathLength = -1;
    DoorState.ShuffledResult sr = state.createShuffledPath(so);
    System.out.println("eligible=" + sr.eligibleRoomCount + " target=" + sr.targetPathLength
        + " protectedCritical=" + sr.protectedCriticalRooms + " forcedAnchors=" + sr.forcedAnchors
        + " end=r" + Integer.toHexString(sr.selectedEndRoom) + " mainLinks=" + sr.mainPathLinks);
    System.out.println("skippedMissingDoor=" + sr.destinationSkippedMissingDoor
        + " skippedNoDoor=" + sr.destinationSkippedNoDoor
        + " anchorRecovery=" + sr.anchorRecoveryLinks + "/" + sr.anchorRecoveryMissingDoor
        + " failedNoAvailable=" + sr.failedNoAvailableDoor
        + " lastRemaining=r" + Integer.toHexString(sr.lastRemainingRoom)
        + " quarantinedDependents=" + sr.quarantinedDependents
        + " requiredLinks=" + sr.requiredLinks + "/" + sr.requiredSkippedNoDestination
        + " failedRequiredSource=" + sr.failedRequiredSourceRoom
        + " failedFinal=" + sr.failedFinalRoomDoor + " failedEnd=" + sr.failedEndRoomDoor
        + " quarantinedTerminusDoors=" + sr.quarantinedTerminusDoors);
    System.out.println("path(" + sr.pathRoomIds.size() + "): " + names(sr.pathRoomIds));
    for (int r : new int[] {0x101, 0x208, 0x20d, 0x332}) {
      DoorState.Room room = state.room(r);
      if (room == null) continue;
      StringBuilder b = new StringBuilder();
      for (DoorState.Door d : room.available) b.append(d.area).append(' ');
      System.out.println(String.format("r%03x available=[%s] used=%d mainPath=%s", r, b.toString().trim(),
          room.used.size(), state.mainPathRoomsUsed.contains(r)));
    }
  }
}
