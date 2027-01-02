package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/** Scratch: why does the CE4 filtered pool lose rooms? Runs the PC pipeline (174 then 176)
 * on PcDoorRoute.filteredState() and breaks the lost rooms down by class.
 * Usage: PcFilterDiag [seeds] [straight] [verboseSeeds] */
public class PcFilterDiag {
  static String names(Iterable<Integer> rooms) {
    StringBuilder b = new StringBuilder();
    for (int r : rooms) {
      if (b.length() > 0) b.append(' ');
      b.append(String.format("r%03x", r));
    }
    return b.toString();
  }

  static String doorState(DoorState state, DoorState.Door door) {
    DoorState.Door dest = state.destination(door);
    DoorState.Room room = state.room(door.room);
    StringBuilder b = new StringBuilder();
    b.append(String.format("r%03x:%d", door.room, door.area));
    if (dest == null || dest == door) b.append("(unset)");
    else if (dest == door.vanilla) b.append("(vanilla->" + String.format("r%03x:%d", dest.room, dest.area) + ")");
    else b.append(String.format("(->r%03x:%d)", dest.room, dest.area));
    if (room != null) {
      if (room.available.contains(door)) b.append("[avail]");
      if (room.used.contains(door)) b.append("[used]");
      if (room.blocked.contains(door)) b.append("[block]");
    }
    return b.toString();
  }

  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 10;
    int straight = args.length > 1 ? Integer.parseInt(args[1]) : 4;
    int verboseSeeds = args.length > 2 ? Integer.parseInt(args[2]) : 2;
    int ok = 0;
    Map<String, Integer> lostClass = new LinkedHashMap<>();
    int termsSum = 0, eligibleSum = 0, pathSum = 0;
    int singleBudgetSum = 0, singleLinksSum = 0, skippedSum = 0, branchSum = 0, branchBudgetSum = 0;
    int pairsSum = 0, selfSum = 0, cleanupPrioritySum = 0, cleanupPoolSum = 0;
    int orphanRoomsSum = 0, orphanLinksSum = 0, orphanUnresolvedSum = 0;
    for (int s = 0; s < seeds; s++) {
      DoorState state = PcDoorRoute.filteredState();
      Random random = new Random(s);
      DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
      so.mainPathLength = -1;
      DoorState.ShuffledResult sr = state.createShuffledPath(so);
      int pathRooms = sr.pathRoomIds.size();
      // Termini pool as 176 will see it.
      int terminiBefore = 0;
      List<Integer> terminiRooms = new ArrayList<>();
      for (DoorState.Room room : state.rooms()) {
        if (!room.singleDoor) continue;
        if (room.available.size() != 1) continue;
        if (room.id == 0x100) continue;
        if (state.mainPathFinalRoomId == room.id) continue;
        terminiBefore++;
        terminiRooms.add(room.id);
      }
      DoorState.SecondaryOptions sec = new DoorState.SecondaryOptions(random);
      sec.mainPathLength = -1;
      sec.maxStraightPaths = straight;
      DoorState.SecondaryResult secr = state.createSecondaryPaths(sec);
      DoorShuffle.Deal deal;
      try {
        deal = PcDoorRoute.toDeal(state);
      } catch (DoorShuffle.InvalidRoute e) {
        System.out.println("seed " + s + " toDeal refused: " + e.getMessage());
        continue;
      }
      boolean pass;
      try {
        PcDoorRoute.validate(deal);
        pass = true;
        ok++;
      } catch (DoorShuffle.InvalidRoute e) {
        pass = false;
      }
      pathSum += pathRooms;
      termsSum += terminiBefore;
      eligibleSum += sr.eligibleRoomCount;
      singleBudgetSum += secr.singleDoorBudget;
      singleLinksSum += secr.cleanupSingleDoorLinks;
      skippedSum += secr.singleDoorSkipped;
      branchSum += secr.branchesCompleted;
      branchBudgetSum += secr.branchBudget;
      pairsSum += secr.cleanupPairLinks;
      selfSum += secr.cleanupSelfLinks;
      cleanupPrioritySum += secr.cleanupPriorityLinks;
      orphanRoomsSum += secr.orphanRooms;
      orphanLinksSum += secr.orphanLinks;
      orphanUnresolvedSum += secr.orphanUnresolved;
      Set<Integer> lost = PcFilterExp.lostRooms(deal);
      if (!lost.isEmpty()) {
        StringBuilder b = new StringBuilder();
        for (int r : lost) {
          DoorState.Room room = state.room(r);
          String cls;
          if (room == null) cls = "n/a";
          else if (room.singleDoor) {
            cls = room.available.size() == 1 ? (terminiRooms.contains(r) ? "single-in-termini" : "single-1-avail-not-termini")
                : "single-avail" + room.available.size();
          } else if (room.oneWay) cls = "oneway";
          else cls = "other-deg" + (room.available.size() + room.used.size());
          lostClass.merge(cls, 1, Integer::sum);
          b.append(' ').append(String.format("r%03x", r)).append('(').append(cls).append(')');
        }
        boolean verbose = s < verboseSeeds;
        System.out.println("seed " + s + " lost:" + b + " (orphans " + secr.orphanRooms
            + ", links " + secr.orphanLinks + ", unresolved " + secr.orphanUnresolved + ")");
        if (verbose) {
          for (int r : lost) {
            DoorState.Room room = state.room(r);
            if (room == null) continue;
            StringBuilder d = new StringBuilder();
            d.append(String.format("  r%03x single=%s oneWay=%s mainPath=%s :", r, room.singleDoor,
                room.oneWay, state.mainPathRoomsUsed.contains(r)));
            for (DoorState.Door door : state.doors())
              if (door.room == r) d.append(' ').append(doorState(state, door));
            System.out.println(d);
            System.out.println("     available=" + room.available.size() + "/" + (room.available.size() + room.used.size() + room.blocked.size()));
          }
        }
      }
    }
    System.out.println("seeds=" + seeds + " straight=" + straight + " ok=" + ok + "/" + seeds);
    System.out.println("avg path=" + String.format("%.1f", pathSum / (double) seeds)
        + " eligible=" + String.format("%.1f", eligibleSum / (double) seeds)
        + " termini=" + String.format("%.1f", termsSum / (double) seeds));
    System.out.println("avg branchBudget=" + String.format("%.1f", branchBudgetSum / (double) seeds)
        + " branches=" + String.format("%.1f", branchSum / (double) seeds)
        + " singleBudget=" + String.format("%.1f", singleBudgetSum / (double) seeds)
        + " singleLinks=" + String.format("%.1f", singleLinksSum / (double) seeds)
        + " skipped=" + String.format("%.1f", skippedSum / (double) seeds)
        + " pairLinks=" + String.format("%.1f", pairsSum / (double) seeds)
        + " selfLinks=" + String.format("%.1f", selfSum / (double) seeds)
        + " priority=" + String.format("%.1f", cleanupPrioritySum / (double) seeds)
        + " orphanRooms=" + String.format("%.1f", orphanRoomsSum / (double) seeds)
        + " orphanLinks=" + String.format("%.1f", orphanLinksSum / (double) seeds)
        + " orphanUnresolved=" + String.format("%.1f", orphanUnresolvedSum / (double) seeds));
    System.out.println("lost classes: " + lostClass);
  }
}
