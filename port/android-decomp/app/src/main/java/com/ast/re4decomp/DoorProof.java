package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** CE4 safety inspector over the dealt door destination map.
 *
 * One gate for both door planners: the legacy Campaign route and the PC Build B pipeline
 * (PcDoorRoute). PC Build B checks nothing - its shipped sample loses 24 rooms and its 176
 * cleanup pairs leftover doors without a destination allowlist - so CE4 keeps this proof so
 * a deal cannot strand a room, cut a key door off, or break a PC 182 route segment on the
 * phone.
 *
 * The deal is read as a destination map:
 * - links are two-way: kept catalog pairs, drawn pairs, and a 176 leftover self-link;
 * - vanillaEdges are the PC-blocked partner ends: one-way vanilla destination only;
 * - DoorParity.TRANSITIONS are the fixed scripted jumps and one-way door records. The anchor
 *   shuffle (deal.anchorDest, DoorAnchors.ALL) permutes their destination rooms among the
 *   sources; the source rooms and their chapter-end scripts never move.
 * Reachability is compared against the vanilla catalog component, so a one-way edge that
 * strands or isolates a room fails here instead of in play.
 */
final class DoorProof {
  private DoorProof() {}

  static int key(int room, int area) { return room << 8 | (area & 0xFF); }

  static String name(int key) { return String.format("r%03x:%d", key >> 8, key & 0xFF); }

  /** PC 182 export targets: the KeyItemRequiredSourceDoors rooms plus r112, r40e and r20e,
   * with r30d, r31b and r31c removed. Matches the 11 shipped PathSegments files. The gate
   * checks the ones that have a US door socket; PcDoorRoute exports the same list. */
  static List<Integer> segmentTargets() {
    Set<Integer> targets = new java.util.LinkedHashSet<>();
    for (int[] row : DoorParity.KEY_LOCKED) targets.add(row[0]);
    targets.add(0x112);
    targets.add(0x40E);
    targets.add(0x20E);
    targets.remove(0x30D);
    targets.remove(0x31B);
    targets.remove(0x31C);
    return new ArrayList<>(targets);
  }

  /** Every catalog socket, keyed room<<8|area, carrying the arrival payload written to
   * reach it. */
  static Map<Integer, DoorShuffle.Socket> sockets() {
    Map<Integer, DoorShuffle.Socket> out = new LinkedHashMap<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      out.put(key(p.roomA, p.areaA), new DoorShuffle.Socket(p.roomA, p.areaA, p.partToA,
          p.xToA, p.yToA, p.zToA, p.angToA));
      out.put(key(p.roomB, p.areaB), new DoorShuffle.Socket(p.roomB, p.areaB, p.partToB,
          p.xToB, p.yToB, p.zToB, p.angToB));
    }
    return out;
  }

  /** PC link eligibility: a path-draw source-allowlisted socket into a destination-allowlisted
   * one, or the 176 leftover cleanup pairing of two source-allowlisted sockets. Reserved key
   * doors are legal (174 and 176 draw them); ignored source events and no-return sockets
   * never are. {@code filtered} applies the CE4 filtered-pool rows (r112/r10e are ordinary
   * rooms there, so all of their US sockets are legal link ends). */
  static void checkLink(DoorShuffle.Socket a, DoorShuffle.Socket b, boolean filtered) {
    if (DoorParity.ignoredSource(a.room, a.area) || DoorParity.ignoredSource(b.room, b.area))
      throw new DoorShuffle.InvalidRoute("Ignored source event " + a.key() + " - " + b.key());
    if (DoorParity.noReturn(a.room, a.area) || DoorParity.noReturn(b.room, b.area))
      throw new DoorShuffle.InvalidRoute("No-return socket " + a.key() + " - " + b.key());
    boolean srcA = DoorParity.pcCleanupSource(a.room, a.area, filtered);
    boolean srcB = DoorParity.pcCleanupSource(b.room, b.area, filtered);
    boolean dstA = DoorParity.pcDestination(a.room, a.area, filtered);
    boolean dstB = DoorParity.pcDestination(b.room, b.area, filtered);
    boolean path = (srcA && dstB) || (srcB && dstA);
    boolean cleanup = srcA && srcB;
    if (!path && !cleanup)
      throw new DoorShuffle.InvalidRoute("Not a PC door pair " + a.key() + " - " + b.key());
  }

  static void checkLink(DoorShuffle.Socket a, DoorShuffle.Socket b) {
    checkLink(a, b, false);
  }

  /** CE4 gate for a deal: socket coverage, PC link eligibility, the reachability proof the
   * legacy campaign already enforces (every room keeps its vanilla component, r100 reaches
   * the graph, every key-locked door owner is reachable) and the PC 182 route segments.
   * Sets {@code deal.proven}. */
  static void validate(DoorShuffle.Deal deal) {
    if (deal == null || deal.links.isEmpty())
      throw new DoorShuffle.InvalidRoute("Empty door deal");
    for (DoorShuffle.Link l : deal.links) if (l.changed) checkLink(l.a, l.b, deal.filteredPool);
    Map<Integer, DoorShuffle.Socket> sockets = sockets();
    Set<Integer> ends = new HashSet<>();
    for (DoorShuffle.Link l : deal.links) {
      int ka = key(l.a.room, l.a.area), kb = key(l.b.room, l.b.area);
      if (!ends.add(ka))
        throw new DoorShuffle.InvalidRoute("Duplicate destination " + name(ka));
      if (kb != ka && !ends.add(kb))
        throw new DoorShuffle.InvalidRoute("Duplicate destination " + name(kb));
    }
    for (DoorShuffle.VanillaEdge e : deal.vanillaEdges) {
      int k = key(e.from.room, e.from.area);
      if (!ends.add(k))
        throw new DoorShuffle.InvalidRoute("Duplicate blocked destination " + name(k));
    }
    for (DoorShuffle.Mirror m : deal.mirrors) {
      checkLink(m.from, m.to, deal.filteredPool);
      int k = key(m.from.room, m.from.area), to = key(m.to.room, m.to.area);
      if (!ends.add(k))
        throw new DoorShuffle.InvalidRoute("Duplicate mirrored destination " + name(k));
      if (!sockets.containsKey(to))
        throw new DoorShuffle.InvalidRoute("Mirror leaves the catalog " + name(k) + " -> " + name(to));
    }
    if (ends.size() != sockets.size() || !ends.equals(sockets.keySet())
        || deal.swappedPairs == 0 || deal.swappedPairs * 2 > 256)
      throw new DoorShuffle.InvalidRoute("Door table size");

    List<DoorShuffle.Link> base = new ArrayList<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      base.add(new DoorShuffle.Link(sockets.get(key(p.roomA, p.areaA)),
          sockets.get(key(p.roomB, p.areaB)), false));
    }
    Map<Integer, Set<Integer>> old = DoorShuffle.buildAdj(base);
    Map<Integer, Set<Integer>> actual = DoorShuffle.buildDirected(deal.links, deal.vanillaEdges,
        deal.mirrors);
    // Anchor shuffle: source anchor i lands at anchor anchorDest[i]'s destination room.
    // null (PC pipeline deals) keeps the vanilla transitions.
    int[] anchors = deal.anchorDest;
    if (anchors != null) {
      if (anchors.length != DoorParity.TRANSITIONS.length)
        throw new DoorShuffle.InvalidRoute("Anchor table size");
      boolean[] placed = new boolean[anchors.length];
      for (int j : anchors) {
        if (j < 0 || j >= anchors.length || placed[j])
          throw new DoorShuffle.InvalidRoute("Anchor permutation");
        placed[j] = true;
      }
    }
    for (int i = 0; i < DoorParity.TRANSITIONS.length; i++) {
      int[] t = DoorParity.TRANSITIONS[i];
      if (DoorAnchors.ALL[i].srcRoom != t[0] || DoorAnchors.ALL[i].dstRoom != t[1])
        throw new DoorShuffle.InvalidRoute("Anchor table order r" + Integer.toHexString(t[0]));
      DoorShuffle.addEdge(old, t[0], t[1]);
      DoorShuffle.addEdge(old, t[1], t[0]);
      int dst = anchors == null ? t[1] : DoorAnchors.ALL[anchors[i]].dstRoom;
      DoorShuffle.addEdge(actual, t[0], dst);
    }
    Set<Integer> rooms = new HashSet<>();
    for (DoorShuffle.Socket s : sockets.values()) rooms.add(s.room);
    Set<Integer> checked = new HashSet<>();
    for (int room : rooms) {
      if (checked.contains(room)) continue;
      Set<Integer> component = DoorShuffle.reachableFrom(old, room);
      for (int member : component) {
        if (!component.equals(DoorShuffle.reachableFrom(actual, member)))
          throw new DoorShuffle.InvalidRoute("Lost room r" + Integer.toHexString(member));
      }
      checked.addAll(component);
    }
    Set<Integer> fromStart = DoorShuffle.reachableFrom(actual, 0x100);
    deal.totalRooms = rooms.size();
    deal.r100Reachable = fromStart.size();
    if (!DoorShuffle.keysReachableBeforeLockedDoors(fromStart))
      throw new DoorShuffle.InvalidRoute("Key inventory walk");
    // PC 182 segment targets that this door graph contains must stay reachable. r40e is a
    // PC export target with no US catalog socket, so it cannot be checked here.
    for (int target : segmentTargets()) {
      if (rooms.contains(target) && !fromStart.contains(target))
        throw new DoorShuffle.InvalidRoute(
            "Route segment unreachable r" + Integer.toHexString(target));
    }
    deal.proven = true;
  }
}
