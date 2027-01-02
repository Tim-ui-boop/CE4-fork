package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/** Scratch: inspect the CE4 closure step on one seed. Usage: PcFilterClosure [seed] [straight] */
public class PcFilterClosure {
  public static void main(String[] args) {
    int seed = args.length > 0 ? Integer.parseInt(args[0]) : 6;
    int straight = args.length > 1 ? Integer.parseInt(args[1]) : 4;
    DoorState state = PcDoorRoute.filteredState();
    Random random = new Random(seed);
    DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
    so.mainPathLength = -1;
    DoorState.ShuffledResult sr = state.createShuffledPath(so);
    DoorState.SecondaryOptions sec = new DoorState.SecondaryOptions(random);
    sec.mainPathLength = -1;
    sec.maxStraightPaths = straight;
    DoorState.SecondaryResult secr = state.createSecondaryPaths(sec);
    DoorShuffle.Deal deal = PcDoorRoute.toDeal(state);
    Set<Integer> all = new TreeSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { all.add(p.roomA); all.add(p.roomB); }
    Map<Integer, Set<Integer>> act = DoorShuffle.buildDirected(deal.links, deal.vanillaEdges, deal.mirrors);
    for (int[] t : DoorParity.TRANSITIONS)
      act.computeIfAbsent(t[0], k -> new HashSet<Integer>()).add(t[1]);
    Set<Integer> fwd = DoorShuffle.reachableFrom(act, 0x100);
    Map<Integer, Set<Integer>> rev = new HashMap<>();
    for (Map.Entry<Integer, Set<Integer>> e : act.entrySet())
      for (int to : e.getValue()) rev.computeIfAbsent(to, k -> new HashSet<Integer>()).add(e.getKey());
    Set<Integer> back = DoorShuffle.reachableFrom(rev, 0x100);
    System.out.println("seed " + seed + " orphans=" + secr.orphanRooms + " links=" + secr.orphanLinks
        + " unresolved=" + secr.orphanUnresolved + " branches=" + secr.branchesCompleted
        + " single=" + secr.cleanupSingleDoorLinks + " budget=" + secr.singleDoorBudget);
    System.out.println("rooms with available doors after the pipeline:");
    for (DoorState.Room room : state.rooms()) {
      if (room.available.isEmpty()) continue;
      StringBuilder b = new StringBuilder();
      for (DoorState.Door d : room.available) {
        boolean src = DoorParity.pcCleanupSource(d.room, d.area, true);
        boolean dst = DoorParity.pcDestination(d.room, d.area, true);
        b.append(String.format("%d%s%s ", d.area, src ? "S" : "-", dst ? "D" : "-"));
      }
      boolean unsafe = !fwd.contains(room.id) || !back.contains(room.id);
      System.out.println(String.format("  %sr%03x single=%s oneWay=%s reg=%s avail=[%s]",
          unsafe ? "UNSAFE " : "", room.id, room.singleDoor, room.oneWay,
          DoorParity.isRegular(room.id), b.toString().trim()));
    }
    System.out.println("unsafe rooms: " + PcFilterExp.lostRooms(deal));
    Set<Integer> unsafeIds = PcFilterExp.lostRooms(deal);
    System.out.println("links/edges touching unsafe rooms:");
    for (DoorShuffle.Link l : deal.links) {
      if (l.changed && (unsafeIds.contains(l.a.room) || unsafeIds.contains(l.b.room)))
        System.out.println(String.format("  link  r%03x:%d <-> r%03x:%d", l.a.room, l.a.area, l.b.room, l.b.area));
    }
    for (DoorShuffle.VanillaEdge e : deal.vanillaEdges)
      if (unsafeIds.contains(e.from.room) || unsafeIds.contains(e.to.room))
        System.out.println(String.format("  edge  r%03x:%d -> r%03x", e.from.room, e.from.area, e.to.room));
    for (DoorShuffle.Mirror m : deal.mirrors)
      if (unsafeIds.contains(m.from.room) || unsafeIds.contains(m.to.room))
        System.out.println(String.format("  mirror r%03x:%d -> r%03x:%d", m.from.room, m.from.area, m.to.room, m.to.area));
  }
}
