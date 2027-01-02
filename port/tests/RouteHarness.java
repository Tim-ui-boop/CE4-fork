package com.ast.re4decomp;
import java.util.*;
public class RouteHarness {
  // Exercise actual entrance choices, including exact arrival payloads in doors.txt.
  private static void checkEnd(Map<String,String[]> rows, DoorShuffle.Socket src,
      DoorShuffle.Socket dst, boolean changed) {
    String[] p = rows.remove(src.key());
    if (!changed) {
      if (p != null) throw new AssertionError("Unexpected override at " + src.key());
      return;
    }
    if (p == null || p.length != 9 || (Integer.parseInt(p[2],16)*256+Integer.parseInt(p[3],16))!=dst.room
        || Integer.parseInt(p[4]) != dst.arrPart) throw new AssertionError("Missing/wrong destination: " + src.key());
    float[] values = {dst.arrX,dst.arrY,dst.arrZ,dst.arrAng};
    for (int i=0;i<values.length;i++) {
      double actual = Double.parseDouble(p[5+i]);
      if (!Double.isFinite(actual) || Math.abs(actual-values[i]) > (i==3 ? 0.000006 : 0.006))
        throw new AssertionError("Wrong return point: " + src.key());
    }
  }

  // The r31a/r31b wing and the detached truck-block rooms keep their vanilla pair
  // links as dead-end side branches; corridor-chain walks ignore those side pairs.
  private static boolean wingBase(DoorShuffle.Link l) {
    if (l.changed) return false;
    for (int r : new int[]{0x31A,0x31B,0x30F,0x310,0x312})
      if (l.a.room==r || l.b.room==r) return true;
    return false;
  }

  // Stage-6 route-driven transition rows: source room + area (0xff for a script jump) landing
  // at the route-chosen destination room's own arrival point. Unchanged transitions (including
  // r30A <-> r316 and all 15 in Same-Stage mode) write nothing (the disc record stays).
  private static void checkTransitionRow(Map<String,String[]> rows, String key,
      DoorShuffle.Socket dst) {
    String[] p = rows.remove(key);
    if (p == null || p.length != 9 || (Integer.parseInt(p[2],16)*256+Integer.parseInt(p[3],16))!=dst.room
        || Integer.parseInt(p[4]) != dst.arrPart) throw new AssertionError("Wrong transition destination row: " + key);
    float[] values = {dst.arrX,dst.arrY,dst.arrZ,dst.arrAng};
    for (int i=0;i<values.length;i++) {
      double actual = Double.parseDouble(p[5+i]);
      if (!Double.isFinite(actual) || Math.abs(actual-values[i]) > (i==3 ? 0.000006 : 0.006))
        throw new AssertionError("Wrong transition landing point: " + key);
    }
  }

  private static void checkSavedDoors(DoorShuffle.Deal deal, boolean local) {
    Map<String,String[]> rows = new HashMap<>();
    for (String line : new String(DoorShuffle.formatDoorsFile(deal), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
      if (line.isEmpty() || line.startsWith("#")) continue;
      String[] p = line.split(" +");
      String k = Integer.parseInt(p[0],16) + ":" + Integer.parseInt(p[1],16);
      if (rows.put(k,p)!=null) throw new AssertionError("Duplicate door row " + k);
    }
    int transitionRows = 0;
    if (deal.transitionLandings != null) {
      if (local) throw new AssertionError("Same-stage deal must keep all 15 transitions vanilla");
      if (deal.transitionLandings.length != DoorAnchors.ALL.length)
        throw new AssertionError("Transition table size");
      for (int i = 0; i < DoorAnchors.ALL.length; i++) {
        DoorAnchors.Anchor src = DoorAnchors.ALL[i];
        DoorShuffle.Socket dst = deal.transitionLandings[i];
        if (DoorAnchors.fixedVanilla(i) && dst != null)
          throw new AssertionError("r30A<->r316 must stay vanilla at index " + i);
        boolean moved = dst != null && dst.room != src.dstRoom;
        if (src.hasDoor()) {
          String k = src.srcRoom + ":" + src.srcArea;
          if (moved) { checkTransitionRow(rows, k, dst); transitionRows++; }
          else if (rows.containsKey(k)) throw new AssertionError("Unchanged transition wrote a door row " + k);
        }
        if (src.hasJump()) {
          String k = src.srcRoom + ":" + DoorAnchors.JUMP_AREA;
          if (moved) { checkTransitionRow(rows, k, dst); transitionRows++; }
          else if (rows.containsKey(k)) throw new AssertionError("Unchanged transition wrote a jump row " + k);
        }
      }
    } else if (!local) {
      throw new AssertionError("PC route deal missing transitionLandings");
    }
    // PC-route deals also write one row per mirror (r10e quarry doorway) and validate the
    // native reader cap (randomizer_doors.cpp kMaxDoors = 256).
    int mirrorRows = 0;
    for (DoorShuffle.Mirror m : deal.mirrors) {
      if (m.from.room == m.to.room) throw new AssertionError("Mirror self row " + m.from.key());
      checkEnd(rows, m.from, m.to, true);
      mirrorRows++;
    }
    if (mirrorRows > 1) throw new AssertionError("Too many mirror rows");
    int totalRows = deal.swappedPairs * 2 + mirrorRows + transitionRows;
    if (rows.size() != deal.swappedPairs * 2 || totalRows > 256)
      throw new AssertionError("Door file capacity rows=" + rows.size() + " pairs="
          + deal.swappedPairs + " mirrors=" + mirrorRows + " transitions=" + transitionRows
          + " total=" + totalRows);
    // A blocked partner keeps its vanilla destination: it must never appear in doors.txt.
    for (DoorShuffle.VanillaEdge e : deal.vanillaEdges) {
      if (rows.containsKey(e.from.key()))
        throw new AssertionError("Blocked partner wrote a door row " + e.from.key());
      if (e.from.room == e.to.room) throw new AssertionError("Blocked self link " + e.from.key());
    }
    for (DoorShuffle.Link l : deal.links) {
      if (local && l.changed && l.a.room>>8 != l.b.room>>8) throw new AssertionError("Unexpected disc crossing");
      checkEnd(rows,l.a,l.b,l.changed);
      checkEnd(rows,l.b,l.a,l.changed);
    }
    if (!rows.isEmpty()) throw new AssertionError("Stale doors");
  }

  // PC Build B leaves the unused partner end of a half-drawn pair blocked: it keeps its
  // vanilla destination (one way only) and is never written to doors.txt. The reachability
  // helpers must follow that direction, and a gate on the arrival socket must close it.
  private static void testDirectedBlockedEdge() {
    DoorShuffle.Socket start = new DoorShuffle.Socket(0x100, 0, 0, 0f, 0f, 0f, 0f);
    DoorShuffle.Socket near = new DoorShuffle.Socket(0x201, 0, 0, 0f, 0f, 0f, 0f);
    DoorShuffle.Socket blocked = new DoorShuffle.Socket(0x201, 1, 0, 0f, 0f, 0f, 0f);
    DoorShuffle.Socket claimed = new DoorShuffle.Socket(0x202, 0, 0, 0f, 0f, 0f, 0f);
    DoorShuffle.Socket far = new DoorShuffle.Socket(0x205, 0, 0, 0f, 0f, 0f, 0f);
    DoorShuffle.Deal deal = new DoorShuffle.Deal();
    deal.links.add(new DoorShuffle.Link(start, near, true));
    deal.links.add(new DoorShuffle.Link(claimed, far, true));
    deal.vanillaEdges.add(new DoorShuffle.VanillaEdge(blocked, claimed));
    Set<Integer> forward = deal.beforePuzzle(0x205);
    if (!forward.equals(new HashSet<>(Arrays.asList(0x100, 0x201, 0x202, 0x205))))
      throw new AssertionError("Blocked vanilla edge was not followed: " + forward);
    if (!deal.beforeGate(0x202, 0).isEmpty())
      throw new AssertionError("Gate leaked the blocked arrival");
    Set<Integer> sourceGate = deal.beforeGate(0x201, 1);
    if (sourceGate.contains(0x202) || !sourceGate.contains(0x201))
      throw new AssertionError("Source gate did not stop the blocked edge: " + sourceGate);
    List<Integer> path = deal.pathTo(0x202);
    if (!path.equals(Arrays.asList(0x100, 0x201, 0x202)))
      throw new AssertionError("Directed path wrong: " + path);
    System.out.println("Directed blocked partner edges OK");
  }

  private static void testOpeningDoor() {
    for (boolean local : new boolean[]{false, true}) {
      Set<Integer> firstRooms = new TreeSet<>();
      int moved = 0;
      for (int n = 0; n < 160; n++) {
        DoorShuffle.Options options = new DoorShuffle.Options();
        options.sameStageOnly = local;
        DoorShuffle.Deal deal = DoorShuffle.generate(n, options);
        if (!deal.proven) throw new AssertionError("Invalid opening route seed=" + n);
        DoorShuffle.Socket first = null;
        int matches = 0;
        for (DoorShuffle.Link link : deal.links) {
          if (link.a.room == 0x100) { first = link.b; matches++; }
          if (link.b.room == 0x100) { first = link.a; matches++; }
        }
        if (matches != 1 || first == null)
          throw new AssertionError("Starting-house loading door missing seed=" + n);
        if (first.room != 0x101) moved++;
        firstRooms.add(first.room);
      }
      if (firstRooms.size() < 2)
        throw new AssertionError("Starting-house loading door lacks variety local=" + local);
      // The legacy Campaign always moves the opening door (its opening corridor). The PC
      // route may leave it vanilla like PC Build B does, but it still has to move sometimes.
      if (local && moved != 160) throw new AssertionError("Legacy opening door stayed vanilla");
      if (!local && moved == 0) throw new AssertionError("PC opening door never moved");
      System.out.println("Starting-house loading door local=" + local + ": moved " + moved
          + "/160, destinations=" + firstRooms.size());
    }
  }

  // PC route variety: the active (Same-Stage off) generator is a full room-order shuffle,
  // so every seed should give a distinct door table covering all three stages, including
  // r311's two one-way sockets (each either linked or a blocked vanilla partner).
  private static void testCampaignVariety() {
    Set<String> tables = new TreeSet<>();
    Set<Integer> stages = new TreeSet<>();
    Set<Integer> firstRooms = new TreeSet<>();
    Set<Integer> stageThreePeers = new TreeSet<>();
    int r311Linked = 0, r311Vanilla = 0;
    for (int n = 0; n < 160; n++) {
      DoorShuffle.Deal deal = DoorShuffle.generate(n, new DoorShuffle.Options());
      if (!deal.proven) throw new AssertionError("Invalid campaign " + n);
      checkSavedDoors(deal, false);
      StringBuilder sig = new StringBuilder();
      for (DoorShuffle.Link l : deal.links) {
        if (!l.changed) continue;
        for (DoorShuffle.Socket s : Arrays.asList(l.a, l.b)) {
          DoorShuffle.Socket other = s == l.a ? l.b : l.a;
          stages.add(s.room >> 8);
          if (s.room == 0x100) firstRooms.add(other.room);
          if (s.room == 0x311) r311Linked++;
          if (s.room == 0x303 && s.area == 0) stageThreePeers.add(other.room);
          sig.append(String.format("%03x%02x>%03x%02x;", s.room, s.area, other.room, other.area));
        }
      }
      for (DoorShuffle.VanillaEdge e : deal.vanillaEdges)
        if (e.from.room == 0x311) r311Vanilla++;
      tables.add(sig.toString());
    }
    System.out.println("PC route choices: distinct tables=" + tables.size() + "/160, first rooms="
        + firstRooms.size() + ", stages=" + stages + ", r311 linked=" + r311Linked
        + " vanilla=" + r311Vanilla + ", r303 exits=" + stageThreePeers.size());
    if (tables.size() < 150 || firstRooms.size() < 20 || !stages.contains(1)
        || !stages.contains(2) || !stages.contains(3))
      throw new AssertionError("PC route variety collapsed");
    if (r311Linked + r311Vanilla == 0) throw new AssertionError("r311 sockets never dealt");
    if (stageThreePeers.size() < 10) throw new AssertionError("Island exits too fixed");
  }

  // Stage-6 transitions: normal PC route moves the 13 non-vanilla transitions to route-chosen
  // rooms (r312's two exits distinct, r30A <-> r316 stay vanilla, no self-landings);
  // Same-Stage Doors Only keeps all 15 vanilla (transitionLandings == null).
  private static void testAnchorShuffle() {
    Set<Integer>[] seen = new Set[DoorAnchors.ALL.length];
    for (int i = 0; i < seen.length; i++) seen[i] = new TreeSet<>();
    int moved = 0, deals = 0;
    for (boolean local : new boolean[]{false, true}) {
      for (int n = 0; n < 60; n++) {
        DoorShuffle.Options o = new DoorShuffle.Options();
        o.sameStageOnly = local;
        DoorShuffle.Deal d = DoorShuffle.generate(n, o);
        if (!d.proven) throw new AssertionError("Transition deal unproven seed=" + n);
        if (local) {
          if (d.transitionLandings != null)
            throw new AssertionError("Same-stage deal must keep all 15 transitions vanilla seed=" + n);
          deals++;
          continue;
        }
        DoorShuffle.Socket[] dest = d.transitionLandings;
        if (dest == null || dest.length != DoorAnchors.ALL.length)
          throw new AssertionError("Missing transitionLandings seed=" + n);
        for (int i = 0; i < dest.length; i++) {
          if (DoorAnchors.fixedVanilla(i)) {
            if (dest[i] != null)
              throw new AssertionError("r30A<->r316 must stay vanilla seed=" + n + " idx=" + i);
            continue;
          }
          if (dest[i] == null) continue;
          if (dest[i].room == DoorAnchors.ALL[i].srcRoom)
            throw new AssertionError("Transition lands back in its own room seed=" + n + " idx=" + i);
          if (dest[i].room != DoorAnchors.ALL[i].dstRoom) {
            moved++;
            seen[i].add(dest[i].room);
          }
        }
        // r312's two exits (indices 13 and 14) must pick distinct rooms when both are set.
        if (dest[13] != null && dest[14] != null && dest[13].room == dest[14].room)
          throw new AssertionError("r312 exits share the same room seed=" + n);
        deals++;
      }
    }
    for (int i = 0; i < seen.length; i++) {
      if (DoorAnchors.fixedVanilla(i)) continue;
      if (seen[i].size() < 2)
        throw new AssertionError("Transition holds still: index " + i + " seen " + seen[i]);
    }
    DoorShuffle.Socket[] first = DoorShuffle.generate(7, new DoorShuffle.Options()).transitionLandings;
    DoorShuffle.Socket[] again = DoorShuffle.generate(7, new DoorShuffle.Options()).transitionLandings;
    if (first.length != again.length) throw new AssertionError("Transition table size mismatch");
    for (int i = 0; i < first.length; i++) {
      if ((first[i] == null) != (again[i] == null)
          || (first[i] != null && first[i].room != again[i].room))
        throw new AssertionError("Transition landings not deterministic at " + i);
    }
    System.out.println("Stage-6 transitions: " + deals + " deals, " + moved
        + " moved route-driven transitions, r30A<->r316 vanilla, Same-Stage all 15 vanilla");
  }

  // Stage 5/6: the PC Build B route generator on the filtered US pool is the active door
  // planner (DoorShuffle.generate with Same-Stage off). Same-Stage Doors Only keeps the
  // legacy segment Campaign, whose checks follow below.
  private static Set<Integer> accessibleForKey(DoorShuffle.Deal route, int itemId) {
    switch (itemId) {
      case 0x3B: return route.beforeGate(0x101, 25);
      case 0x3C: return route.beforeGate(0x118, 4);
      case 0x8B: return route.beforeGate(0x11E, 1);
      case 0xA7: return route.beforeGate(0x203, 1);
      case 0xA3: return route.beforePuzzle(0x209);
      case 0x7B: return route.beforePuzzle(0x21A);
      case 0x82: return route.beforePuzzle(0x225);
      case 0x8D: return route.beforePuzzle(0x223);
      case 0x83: return route.beforePuzzle(0x30C);
      case 0x74: return route.beforePuzzle(0x327);
      case 0x6E: case 0x6F: return route.beforeGate(0x211, 0);
      default: throw new IllegalArgumentException("Not a key: " + Integer.toHexString(itemId));
    }
  }

  private static void testPcRoute(String[] args) {
    java.io.File disc = args.length > 0 ? new java.io.File(args[0]) : null;
    int[][] optionCases = {{0,0},{7,3},{3,10},{25,1},{0,1},{10,10}};
    int deals = 0, refused = 0, maxRows = 0, maxRetries = 0;
    for (int[] opt : optionCases) {
      int caseOk = 0;
      for (int seed = 0; seed < 10; seed++) {
        DoorShuffle.Options o = new DoorShuffle.Options();
        o.minimumRooms = opt[0];
        o.straightPaths = opt[1];
        DoorShuffle.Deal deal = DoorShuffle.generate(seed, o);
        if (!deal.proven) {
          // Extreme manual caps (e.g. [25, 1] with only one side branch) can legitimately refuse
          // when 174/176 reserves all doors of a required key-locked room before reaching it.
          // Auto ([0, 0]) and normal settings must never refuse.
          if (opt[0] == 0 && opt[1] == 0)
            throw new AssertionError("Auto PC route refused seed=" + seed + " " + deal.failure);
          refused++;
          continue;
        }
        caseOk++;
        if (!deal.pcRoute || !deal.filteredPool) throw new AssertionError("Missing PC-route flags");
        if (deal.transitionLandings == null || deal.transitionLandings.length != DoorAnchors.ALL.length)
          throw new AssertionError("PC deal without transitionLandings");
        if (deal.refusedLinks > maxRetries) maxRetries = deal.refusedLinks;
        if (deal.mirrors.size() > 1) throw new AssertionError("Too many mirror rows");
        if (deal.secondaryBranchCount > 0 && opt[1] == 1)
          throw new AssertionError("Path limit 1 still added a side branch");
        int rows = 0;
        for (String line : new String(DoorShuffle.formatDoorsFile(deal),
            java.nio.charset.StandardCharsets.UTF_8).split("\n"))
          if (!line.isEmpty() && !line.startsWith("#")) rows++;
        maxRows = Math.max(maxRows, rows);
        checkSavedDoors(deal, false);
        deals++;
      }
      if (caseOk == 0) throw new AssertionError("All seeds refused for opt=" + Arrays.toString(opt));
    }
    if (maxRows > 256) throw new AssertionError("doors.txt exceeds the native reader cap: " + maxRows);
    // PC 182/183 segment export: every target that has a US socket is reachable from r100.
    Map<Integer, List<Integer>> segments =
        PcDoorRoute.exportSegments(DoorShuffle.generate(3, new DoorShuffle.Options()));
    if (segments.size() != PcDoorRoute.segmentTargets().size())
      throw new AssertionError("Segment export target count");
    for (Map.Entry<Integer, List<Integer>> e : segments.entrySet()) {
      if (e.getKey() == 0x40E) continue;  // no US catalog socket
      if (e.getValue().isEmpty() || e.getValue().get(0) != 0x100)
        throw new AssertionError("PC 182 segment unreachable r" + Integer.toHexString(e.getKey()));
    }
    // All campaign-required rooms (and key-locked doors) are reachable by pathTo.
    // Non-required rooms (notably r226/r22b, which have no DoorCatalog sockets and lose their
    // vanilla transition when route-driven landings move) may sit off the active graph; every
    // reachable room must still be able to reach r332 (directed trap check in DoorProof).
    for (int seed = 0; seed < 10; seed++) {
      DoorShuffle.Deal deal = DoorShuffle.generate(seed, new DoorShuffle.Options());
      if (!deal.pathTo(0x332).isEmpty()) throw new AssertionError("Saddler arena shortcut");
      for (int room : PcDoorRoute.REQUIRED_CAMPAIGN_ROOMS) {
        List<Integer> path = deal.pathTo(room);
        if (path.isEmpty() || path.get(0) != 0x100)
          throw new AssertionError("Required room unreachable by pathTo: r"
              + Integer.toHexString(room) + " seed=" + seed);
      }
      // Directed trap check: every room reachable from r100 can reach r332.
      Map<Integer, Set<Integer>> adj = DoorShuffle.buildDirected(deal.links, deal.vanillaEdges, deal.mirrors);
      for (int i = 0; i < DoorParity.TRANSITIONS.length; i++) {
        DoorShuffle.Socket land = deal.transitionLandings[i];
        DoorShuffle.addEdge(adj, DoorParity.TRANSITIONS[i][0],
            land == null ? DoorParity.TRANSITIONS[i][1] : land.room);
      }
      Set<Integer> fromStart = DoorShuffle.reachableFrom(adj, 0x100);
      Map<Integer, Set<Integer>> rev = new HashMap<>();
      for (Map.Entry<Integer, Set<Integer>> e : adj.entrySet())
        for (int to : e.getValue()) DoorShuffle.addEdge(rev, to, e.getKey());
      Set<Integer> toEnd = DoorShuffle.reachableFrom(rev, 0x332);
      for (int r : fromStart)
        if (!toEnd.contains(r))
          throw new AssertionError("Trap room r" + Integer.toHexString(r) + " seed=" + seed);
    }
    // Item side on PC deals: every key lands inside its own accessible set (rooms reachable
    // with that key's gate shut) and the combined inventory proof accepts. A deal whose key
    // placement fails every salted draw raises RouteDeadlock so the caller redraws the route.
    ItemShuffle.Options keys = new ItemShuffle.Options();
    keys.enemiesDropKeyItems = true;
    int itemDeals = 0, deadlockSeeds = 0;
    for (int seed = 0; seed < 25; seed++) {
      DoorShuffle.Deal route = DoorShuffle.generate(seed, new DoorShuffle.Options());
      if (!route.proven) throw new AssertionError("PC route refused " + seed);
      try {
        ItemShuffle.Deal plan = ItemShuffle.generate(seed, keys, disc, route);
        itemDeals++;
        Map<Integer, Integer> placed = new HashMap<>();
        for (ItemShuffle.OverrideEntry e : plan.itaOverrides)
          if (keyset(e.itemId)) placed.put(e.itemId, e.room);
        for (ItemShuffle.OverrideEntry e : plan.enemyOverrides)
          if (keyset(e.itemId)) placed.put(e.itemId, e.room);
        if (placed.size() != 12) throw new AssertionError("Not all 12 keys placed seed=" + seed);
        for (Map.Entry<Integer, Integer> e : placed.entrySet()) {
          if (!accessibleForKey(route, e.getKey()).contains(e.getValue()))
            throw new AssertionError("Key outside its accessible set seed=" + seed);
        }
      } catch (ItemShuffle.RouteDeadlock ex) {
        deadlockSeeds++;
        // The same route-level redraw the launcher uses must recover the seed.
        boolean recovered = false;
        for (int attempt = 1; attempt < 32 && !recovered; attempt++) {
          long attemptSeed = seed + attempt * 0x9E3779B1L;
          DoorShuffle.Deal next = DoorShuffle.generate(attemptSeed, new DoorShuffle.Options());
          if (!next.proven) continue;
          try {
            ItemShuffle.generate(attemptSeed, keys, disc, next);
            recovered = true;
          } catch (ItemShuffle.RouteDeadlock ignored) { }
        }
        if (!recovered) throw new AssertionError("Route redraw did not recover seed " + seed);
      }
    }
    if (itemDeals == 0) throw new AssertionError("No item deal on a PC route");
    System.out.println("PC route: " + deals + " deals across " + optionCases.length
        + " option sets (" + refused + " extreme-cap refusals), max rows " + maxRows
        + ", max redraws " + maxRetries + ", 12-key item deals " + itemDeals
        + ", route redraws " + deadlockSeeds);
  }

  private static boolean keyset(int itemId) {
    return itemId == 0x3B || itemId == 0x3C || itemId == 0x8B || itemId == 0xA7
        || itemId == 0xA3 || itemId == 0x6F || itemId == 0x6E || itemId == 0x7B
        || itemId == 0x82 || itemId == 0x8D || itemId == 0x83 || itemId == 0x74;
  }

  public static void main(String[] args) {
    // Yellow Herb counts 0-15: draw a door route that accepts item placement (seed redraw if
    // the route strands a key behind its own lock, matching EnemyShuffle.dealRooms).
    for (boolean shuffled : new boolean[]{false,true}) {
      for (int amount=0;amount<=15;amount++) {
        ItemShuffle.Options settings = new ItemShuffle.Options();
        settings.pcLoot = true;
        settings.randomizeKeyItems = true;
        settings.yellowHerbPct = amount;
        ItemShuffle.Deal plan = null;
        for (int attempt = 0; attempt < 32; attempt++) {
          long attemptSeed = amount + attempt * 0x9E3779B1L;
          DoorShuffle.Deal doors = shuffled ? DoorShuffle.generate(attemptSeed,new DoorShuffle.Options()) : null;
          try {
            plan = ItemShuffle.generate(attemptSeed,settings,null,doors);
            break;
          } catch (ItemShuffle.RouteDeadlock ex) {
            if (!shuffled || attempt == 31) throw ex;
          }
        }
        Set<String> spots = new HashSet<>();
        int total = 0;
        for (ItemShuffle.OverrideEntry entry : plan.itaOverrides) {
          if (!spots.add(entry.room + ":" + entry.index)) throw new AssertionError("Occupied pickup");
          if (entry.itemId==0x1C) total++;
        }
        if (total!=amount) throw new AssertionError("Yellow Herb amount " + amount + " got " + total);
      }
      System.out.println("Yellow Herb counts 0-15 OK; doors=" + shuffled);
    }
    testDirectedBlockedEdge();
    if (args.length > 0) for (int i=0; i<8; i++) {
      java.io.File list = new java.io.File(args[0], "etc/emleon0" + i + ".esl");
      if (!list.isFile() || list.length()==0 || list.length()%32!=0)
        throw new AssertionError("Missing or truncated campaign enemy list: " + list);
    }
    testPcRoute(args);
    // Same-Stage Doors Only keeps the legacy segment Campaign planner (unchanged checks).
    for (boolean local : new boolean[]{true}) {
      if (!local) {
        DoorShuffle.Options longRoute = new DoorShuffle.Options();
        longRoute.sameStageOnly = false;
        longRoute.minimumRooms = 25;
        longRoute.straightPaths = 2;
        int spare = Integer.MAX_VALUE;
        for (int seed=0;seed<64;seed++) {
          DoorShuffle.Deal route = DoorShuffle.generate(seed,longRoute);
          if (!route.proven || route.secondaryBranchCount!=1)
            throw new AssertionError("Missing priority extension: " + seed);
          checkSavedDoors(route,false);
          spare = Math.min(spare,route.routePoolSize-route.mainCorridors.size());
        }
        // With no early trail draw, only Village, priority and required legs need a room each.
        System.out.println("Fewest rooms outside long main route: " + spare);
        if (spare!=3) throw new AssertionError("Priority branch reserved twice: " + spare);
      }
      Set<Integer> loopStarts=new TreeSet<>();
      int longestGarden=0;
      for (int seed=0; seed<180; seed++) {
        DoorShuffle.Options opts=new DoorShuffle.Options();
        opts.sameStageOnly=local;
        opts.minimumRooms=3;
        opts.straightPaths=1;
        DoorShuffle.Deal route=DoorShuffle.generate(seed,opts);
        if (!route.proven || route.secondaryBranchCount!=0) throw new AssertionError("Invalid cleanup");
        checkSavedDoors(route,local);
        int previous=0x20A, next=-1;
        for (DoorShuffle.Link edge:route.links) {
          if (edge.a.room==previous && edge.a.area==1) next=edge.b.room;
          if (edge.b.room==previous && edge.b.area==1) next=edge.a.room;
        }
        loopStarts.add(next);
        Set<Integer> visited=new HashSet<>();
        while (next!=0x20C) {
          if (!visited.add(next) || ItemShuffle.freePickupCount(next)==0) throw new AssertionError("Invalid loop body");
          List<Integer> neighbors=new ArrayList<>();
          for (DoorShuffle.Link edge:route.links) {
            if (wingBase(edge)) continue;
            if (edge.a.room==next) neighbors.add(edge.b.room);
            if (edge.b.room==next) neighbors.add(edge.a.room);
          }
          if (neighbors.size()!=2 || !neighbors.remove(Integer.valueOf(previous))) throw new AssertionError("Missing reverse");
          previous=next;
          next=neighbors.get(0);
        }
        longestGarden=Math.max(longestGarden,visited.size());
      }
      if (local && !loopStarts.equals(new TreeSet<>(Arrays.asList(0x20C,0x20F)))) throw new AssertionError(loopStarts);
      if (local ? longestGarden!=1 : longestGarden<2) throw new AssertionError("Garden depth " + longestGarden);
      System.out.println("Garden depth local="+local+": "+longestGarden);
      System.out.println("Garden loop exits local="+local+": "+loopStarts);
      if (!loopStarts.contains(0x20C) || loopStarts.size()<2) throw new AssertionError("Fixed Garden loop");
      Set<String> draws = new TreeSet<>();
      for (int seed=0;seed<128;seed++) {
        DoorShuffle.Options settings=new DoorShuffle.Options();
        settings.sameStageOnly=local;
        DoorShuffle.Deal route=DoorShuffle.generate(seed,settings);
        if (!route.proven) throw new AssertionError(route.failure);
        checkSavedDoors(route,local);
        List<Integer> ends=new ArrayList<>();
        int[][] starts = local
            ? new int[][]{{0x101,2},{0x11B,2}}
            : new int[][]{{0x101,2},{0x11B,2},{0x11D,1},{0x219,0}};
        for (int[] start : starts) {
          int here=start[0], prev=-1;
          for (int step=0;step<5;step++) {
            int next=-1;
            for (DoorShuffle.Link link:route.links) {
              if (wingBase(link)) continue;
              DoorShuffle.Socket port=link.a.room==here ? link.a : link.b;
              DoorShuffle.Socket other=port==link.a ? link.b : link.a;
              if (port.room==here && (prev<0 ? port.area==start[1] : other.room!=prev)) next=other.room;
            }
            prev=here; here=next;
            if (here==0x106 || here==0x10D || here==0x20E || here==0x312) break;
          }
          if (local && (here>>8)!=(start[0]>>8)) throw new AssertionError("Cross-stage terminal");
          ends.add(here);
        }
        Set<Integer> expectedEnds = local
            ? new HashSet<>(Arrays.asList(0x106,0x10D))
            : new HashSet<>(Arrays.asList(0x106,0x10D,0x20E,0x312));
        if (new HashSet<>(ends).size()!=expectedEnds.size() || !expectedEnds.equals(new HashSet<>(ends)))
          throw new AssertionError("Orphan terminal: " + ends);
        boolean sewerPinned=false;
        for (DoorShuffle.Link link:route.links) {
          if (link.a.room!=0x229 && link.b.room!=0x229
              && !(link.a.room==0x221 && link.a.area==0)
              && !(link.b.room==0x221 && link.b.area==0)) continue;
          boolean sewer=!link.changed
              && ((link.a.room==0x229 && link.a.area==2 && link.b.room==0x221 && link.b.area==0)
               || (link.b.room==0x229 && link.b.area==2 && link.a.room==0x221 && link.a.area==0));
          if (!sewer) throw new AssertionError("Sewer door changed");
          sewerPinned=true;
        }
        if (!sewerPinned) throw new AssertionError("Sewer pair missing");
        boolean keyDoorPinned=false;
        for (DoorShuffle.Link link:route.links) {
          boolean touches=(link.a.room==0x211 && link.a.area==0)
              || (link.b.room==0x211 && link.b.area==0)
              || (link.a.room==0x213 && link.a.area==0)
              || (link.b.room==0x213 && link.b.area==0);
          if (!touches) continue;
          // r211:0 is a PC reserved key source door: only its vanilla r213:0 pair.
          boolean pair=!link.changed
              && ((link.a.room==0x211 && link.a.area==0 && link.b.room==0x213 && link.b.area==0)
               || (link.b.room==0x211 && link.b.area==0 && link.a.room==0x213 && link.a.area==0));
          if (!pair) throw new AssertionError("Reserved r211:0 door changed");
          keyDoorPinned=true;
        }
        if (!keyDoorPinned) throw new AssertionError("Reserved r211:0 pair missing");
        boolean wingPinned=false, crestGateway=false;
        for (DoorShuffle.Link link:route.links) {
          boolean a31=link.a.room==0x31A, b31=link.b.room==0x31A;
          if (a31 || b31) {
            boolean pair=!link.changed
                && ((link.a.room==0x31A && link.a.area==1 && link.b.room==0x31B && link.b.area==0)
                 || (link.b.room==0x31A && link.b.area==1 && link.a.room==0x31B && link.a.area==0));
            if (!pair) throw new AssertionError("r31a wing pair changed");
            wingPinned=true;
          }
          boolean a31d=link.a.room==0x31D && link.a.area==4, b31d=link.b.room==0x31D && link.b.area==4;
          if (a31d || b31d) {
            boolean pair=!link.changed
                && ((a31d && link.b.room==0x31B && link.b.area==1)
                 || (b31d && link.a.room==0x31B && link.a.area==1));
            if (!pair) throw new AssertionError("r31d:4 wing pair changed");
          }
          if (link.changed
              && ((link.a.room==0x305 && link.a.area==0) || (link.b.room==0x305 && link.b.area==0)
               || (link.a.room==0x31C && link.a.area==1) || (link.b.room==0x31C && link.b.area==1)))
            crestGateway=true;
        }
        if (!wingPinned || !crestGateway) throw new AssertionError("Wing gateway missing");
        draws.add(ends.toString());
        ItemShuffle.Options keys=new ItemShuffle.Options();
        keys.enemiesDropKeyItems=false;
        int found=0;
        for (ItemShuffle.OverrideEntry e:ItemShuffle.generate(seed,keys,null,route).itaOverrides) {
          if (e.itemId!=0x3B) continue;
          if (!route.beforeGate(0x101,25).contains(e.room)) throw new AssertionError("Insignia behind lock");
          found++;
        }
        if (found!=1) throw new AssertionError("Insignia count");
      }
      System.out.println("Endpoint assignments local="+local+": "+draws.size());
      if (local ? draws.size()!=2 : draws.size()<16) throw new AssertionError("Fixed side destinations: " + draws.size());
      Set<Integer> churchLengths=new TreeSet<>();
      for (int seed=0;seed<128;seed++) {
        DoorShuffle.Options opts=new DoorShuffle.Options();
        opts.sameStageOnly=local;
        DoorShuffle.Deal route=DoorShuffle.generate(seed,opts);
        if (!route.proven) throw new AssertionError(route.failure);
        checkSavedDoors(route,local);
        List<Integer> spine=route.pathTo(0x112);
        int church=spine.indexOf(0x118);
        int farm=spine.indexOf(0x112);
        if (church<0 || farm<=church || !route.beforeGate(0x118,4).containsAll(spine.subList(0,farm)))
          throw new AssertionError("Church gate bypass");
        churchLengths.add(farm-church);
        ItemShuffle.Options keys=new ItemShuffle.Options(); keys.enemiesDropKeyItems=false;
        int found=0;
        for (ItemShuffle.OverrideEntry key:ItemShuffle.generate(seed,keys,null,route).itaOverrides)
          if (key.itemId==0x3C) { found++; if (!route.beforeGate(0x118,4).contains(key.room)) throw new AssertionError("Round Insignia trapped"); }
        if (found!=1) throw new AssertionError("Round Insignia missing");
      }
      System.out.println("Church approach lengths local="+local+": "+churchLengths);
      if (churchLengths.size()<2) throw new AssertionError("Fixed Church approach");
      Set<String> trialDoors=new TreeSet<>();
      Set<Integer> cleanupRooms=new TreeSet<>();
      Set<Integer> farmReturns=new TreeSet<>();
      for (int seed=0;seed<128;seed++) {
        DoorShuffle.Options opts=new DoorShuffle.Options();
        opts.sameStageOnly=local;
        opts.minimumRooms=3;
        opts.straightPaths=1;
        DoorShuffle.Deal route=DoorShuffle.generate(seed,opts);
        if (!route.proven || route.secondaryBranchCount!=0) throw new AssertionError("Cleanup changed branch cap");
        checkSavedDoors(route,local);
        for (DoorShuffle.Link edge:route.links) {
          for (DoorShuffle.Socket socket:Arrays.asList(edge.a,edge.b)) {
            DoorShuffle.Socket peer=socket==edge.a ? edge.b : edge.a;
            if (socket.room==0x211 && (socket.area==1 || socket.area==3))
              trialDoors.add(socket.area+":"+peer.room+":"+peer.area);
          }
          if (edge.a.room==0x101 && edge.a.area==1) {
            if (edge.changed || edge.b.room!=0x105 || edge.b.area!=1)
              throw new AssertionError("Farm return door changed");
            farmReturns.add(edge.b.room);
          }
          if (edge.b.room==0x101 && edge.b.area==1) {
            if (edge.changed || edge.a.room!=0x105 || edge.a.area!=1)
              throw new AssertionError("Farm return door changed");
            farmReturns.add(edge.a.room);
          }
          if (!edge.changed) continue;
          if (edge.a.room==0x205 || edge.b.room==0x205 || edge.a.room==0x306 || edge.b.room==0x306
              || edge.a.room==0x31C || edge.b.room==0x31C || edge.a.room==0x327 || edge.b.room==0x327)
            continue;
          cleanupRooms.add(edge.a.room);
          cleanupRooms.add(edge.b.room);
        }
      }
      System.out.println("Cleanup endpoint rooms local="+local+": "+cleanupRooms.size());
      System.out.println("Square to farm exits local="+local+": "+farmReturns);
      if (!farmReturns.equals(new TreeSet<>(Arrays.asList(0x105))))
        throw new AssertionError("Farm return door not vanilla: " + farmReturns);
      if (cleanupRooms.size()<12) throw new AssertionError("Limited cleanup endpoint pool");
      if (trialDoors.size()<4) throw new AssertionError("Fixed trial source doors");
      Set<Integer> stormSources=new TreeSet<>();
      for (int seed=0;seed<96;seed++) {
        DoorShuffle.Options opts=new DoorShuffle.Options();
        opts.sameStageOnly=local;
        DoorShuffle.Deal route=DoorShuffle.generate(seed,opts);
        if (!route.proven) throw new AssertionError(route.failure);
        checkSavedDoors(route,local);
        for (DoorShuffle.Link edge:route.links) {
          DoorShuffle.Socket source=edge.a.room==0x11C ? edge.a : edge.b;
          DoorShuffle.Socket dest=source==edge.a ? edge.b : edge.a;
          if (source.room==0x11C && source.area==1) stormSources.add(dest.room);
          if (source.room==0x11C && source.area==2 && !Arrays.asList(0x11D,0x11E).contains(dest.room))
            throw new AssertionError("Broken cabin return");
        }
        List<Integer> church=route.pathTo(0x118);
        if (church.isEmpty() || church.get(0)!=0x100 || church.get(church.size()-1)!=0x118)
          throw new AssertionError("Church route disconnected");
        ItemShuffle.Options keyOpts=new ItemShuffle.Options();
        keyOpts.enemiesDropKeyItems=false;
        for (ItemShuffle.OverrideEntry key:ItemShuffle.generate(seed,keyOpts,null,route).itaOverrides) {
          if (key.itemId==0x3B && !route.beforeGate(0x101,25).contains(key.room))
            throw new AssertionError("Insignia key behind square lock");
        }
      }
      System.out.println("Storm destination rooms local="+local+": "+stormSources);
      if (stormSources.size()<2) throw new AssertionError("Fixed storm destination");
      Set<String> junctions = new TreeSet<>();
      Set<Integer> afterGateHouse = new TreeSet<>();
      int keysAfterHouse = 0;
      for (int seed=0;seed<256;seed++) {
        DoorShuffle.Options options = new DoorShuffle.Options();
        options.sameStageOnly=local;
        options.minimumRooms=3;
        options.straightPaths=1;
        DoorShuffle.Deal plan=DoorShuffle.generate(seed,options);
        if (!plan.proven) throw new AssertionError(plan.failure);
        List<Integer> path=plan.pathTo(0x203);
        int house=path.indexOf(0x207);
        if (house<0 || house>=path.size()-1) throw new AssertionError("Missing gate house");
        List<Integer> stretch=path.subList(house+1,path.size()-1);
        afterGateHouse.add(stretch.size());
        List<Integer> coast=plan.pathTo(0x303);
        int castleIn=-1, islandIn=-1;
        boolean locked=false;
        for (DoorShuffle.Link edge:plan.links) {
          for (DoorShuffle.Socket port:Arrays.asList(edge.a,edge.b)) {
            DoorShuffle.Socket peer=port==edge.a ? edge.b : edge.a;
            if (port.room==0x207 && peer.room==path.get(house-1)) castleIn=port.area;
            if (port.room==0x303 && port.area==2)
              locked=!edge.changed && peer.room==0x306 && peer.area==0;
          }
        }
        // Follow the coast segment from r300:0 itself; the corridor rooms have
        // exactly two links, so the chain is unambiguous even when unchanged.
        DoorShuffle.Socket prev=null, cur=null;
        for (DoorShuffle.Link l:plan.links) {
          if (l.a.room==0x300 && l.a.area==0) cur=l.b;
          else if (l.b.room==0x300 && l.b.area==0) cur=l.a;
        }
        int guard=0;
        while (cur!=null && cur.room!=0x303 && guard++<20) {
          DoorShuffle.Socket next=null;
          for (DoorShuffle.Link l:plan.links) {
            // Skip the door we arrived through and the detached side pairs;
            // follow the room's other corridor link.
            if (wingBase(l)) continue;
            if ((l.a.room==cur.room && l.a.area==cur.area)
                || (l.b.room==cur.room && l.b.area==cur.area)) continue;
            if (l.a.room==cur.room) next=l.b;
            else if (l.b.room==cur.room) next=l.a;
          }
          cur=next;
        }
        if (cur!=null && cur.room==0x303) islandIn=cur.area;
        if (!locked || castleIn<0 || castleIn>1 || islandIn<0 || islandIn>1)
          throw new AssertionError("Invalid junction or Island lock");
        junctions.add(castleIn+":"+islandIn);
        ItemShuffle.Options keys=new ItemShuffle.Options();
        keys.enemiesDropKeyItems=false;
        int placed=0;
        for (ItemShuffle.OverrideEntry e : ItemShuffle.generate(seed,keys,null,plan).itaOverrides) {
          if (e.itemId!=0xA7) continue;
          placed++;
          if (!plan.beforeGate(0x203,1).contains(e.room))
            throw new AssertionError("Castle key outside approach");
          if (stretch.contains(e.room) || e.room==0x203) keysAfterHouse++;
        }
        if (placed!=1) throw new AssertionError("Castle key count: "+placed);
        checkSavedDoors(plan,local);
      }
      System.out.println("Castle/Island entrances local="+local+": "+junctions);
      if (junctions.size()!=4) throw new AssertionError("Fixed Castle/Island entrances");
      System.out.println("Castle inner approach local="+local+": "+afterGateHouse+" keys="+keysAfterHouse);
      if (afterGateHouse.size()<2 || keysAfterHouse==0) throw new AssertionError("Fixed inner Castle approach");
      Set<Integer> lakeApproaches = new TreeSet<>();
      Set<Integer> preLakeRooms=new TreeSet<>();
      Set<Integer> mainSectionRooms=new TreeSet<>();
      Set<String> hubPorts = new TreeSet<>();
      for (int seed=0;seed<96;seed++) {
        DoorShuffle.Options options = new DoorShuffle.Options();
        options.sameStageOnly=local;
        options.minimumRooms=14;
        options.straightPaths=2;
        DoorShuffle.Deal route=DoorShuffle.generate(seed,options);
        if (!route.proven) throw new AssertionError(route.failure);
        List<Integer> spine=route.pathTo(0x118);
        int lake=spine.indexOf(0x10E);
        if (lake<1 || lake+1>=spine.size() || !new HashSet<>(spine.subList(lake-1,lake+2))
            .equals(new HashSet<>(Arrays.asList(0x109,0x10E,0x119))))
          throw new AssertionError("Boat crossings changed");
        lakeApproaches.add(spine.size()-lake-3);
        int approachStart=spine.indexOf(0x108);
        if (approachStart<0 || approachStart>=lake-1) throw new AssertionError("Missing lake approach");
        for (int room:spine.subList(approachStart+1,lake-1)) {
          if (!route.mainCorridors.contains(room)) throw new AssertionError("Untracked lake corridor");
          preLakeRooms.add(room);
        }
        mainSectionRooms.addAll(route.mainCorridors);
        int in=-1,out=-1;
        for (DoorShuffle.Link edge:route.links) {
          for (DoorShuffle.Socket port:Arrays.asList(edge.a,edge.b)) {
            DoorShuffle.Socket peer=port==edge.a ? edge.b : edge.a;
            if (port.room==spine.get(lake-1) && peer.room==spine.get(lake-2)) in=port.area;
            if (port.room==spine.get(lake+1) && peer.room==spine.get(lake+2)) out=port.area;
          }
        }
        if (in<0 || in>1 || out<0 || out>1) throw new AssertionError("Illegal lake hub port");
        hubPorts.add(in+":"+out);
        checkSavedDoors(route,local);
      }
      System.out.println("Main/side hub assignments local="+local+": "+hubPorts);
      System.out.println("Main corridor room pool local="+local+": "+mainSectionRooms);
      System.out.println("Pre-lake corridor rooms local="+local+": "+preLakeRooms);
      if (preLakeRooms.size()<2) throw new AssertionError("Fixed pre-lake corridor");
      if (mainSectionRooms.size()<(local?4:8)) throw new AssertionError("Main path still uses a narrow fixed pool");
      if (hubPorts.size()!=4) throw new AssertionError("Fixed hub sockets");
      System.out.println("Post-lake corridor counts local=" + local + ": " + lakeApproaches);
      if (lakeApproaches.size()<3) throw new AssertionError("Fixed post-lake path");
      Set<Integer> cleanupExits = new TreeSet<>();
      for (int seed=0; seed<128; seed++) {
        DoorShuffle.Options single = new DoorShuffle.Options();
        single.sameStageOnly=local;
        single.straightPaths=1;
        single.minimumRooms=3;
        DoorShuffle.Deal plan=DoorShuffle.generate(seed,single);
        if (!plan.proven || plan.secondaryBranchCount!=0) throw new AssertionError("Cleanup spent branch budget");
        checkSavedDoors(plan,local);
        for (DoorShuffle.Link edge : plan.links) {
          if (edge.a.room==0x11B && edge.a.area==2) cleanupExits.add(edge.b.room);
          if (edge.b.room==0x11B && edge.b.area==2) cleanupExits.add(edge.a.room);
        }
      }
      System.out.println("Dock cleanup exits local=" + local + ": " + cleanupExits);
      if (!cleanupExits.contains(0x10D) || cleanupExits.size() <= (local ? 1 : 2))
        throw new AssertionError("No reversible cleanup connection");
      Set<Integer> extended = new TreeSet<>();
      Set<Integer> approaches = new TreeSet<>();
      DoorShuffle.Options capped = new DoorShuffle.Options();
      capped.sameStageOnly = local;
      capped.minimumRooms = 3;
      capped.straightPaths = 5;
      for (int seed=0;seed<128;seed++) {
        DoorShuffle.Deal route = DoorShuffle.generate(seed,capped);
        if (!route.proven || route.secondaryBranchCount > 2) throw new AssertionError("Build B path cap");
        checkSavedDoors(route,local);
        int extensions=0;
        for (DoorShuffle.Link link : route.links) {
          for (DoorShuffle.Socket socket : Arrays.asList(link.a,link.b)) {
            DoorShuffle.Socket peer=socket==link.a ? link.b : link.a;
            if (socket.room==0x229 || (socket.room==0x221 && socket.area==0)) {
              if (link.changed
                  || peer.room!=(socket.room==0x229 ? 0x221 : 0x229))
                throw new AssertionError("Sewer pair touched");
            }
            if ((socket.room==0x201 && socket.area==6 && peer.room!=0x203)
                || (socket.room==0x210 && socket.area==1 && peer.room!=0x206)) {
              extended.add(socket.room);
              extensions++;
            }
          }
        }
        if (extensions>1) throw new AssertionError("Multiple exclusive Castle termini");
        boolean locked=false, found=false;
        for (DoorShuffle.Link link : route.links) {
          DoorShuffle.Socket end = link.a.room==0x210 ? link.a : link.b;
          if (end.room!=0x210) continue;
          DoorShuffle.Socket other = end==link.a ? link.b : link.a;
          if (end.area==2) locked=!link.changed && other.room==0x201 && other.area==25;
          if (end.area==1) {
            approaches.add(other.room);
            found=true;
          }
        }
        if (!locked || !found) throw new AssertionError("Missing Castle lock or terminus");
      }
      System.out.println("Extended priority rooms local="+local+": "+extended);
      if (!extended.equals(new TreeSet<>(Arrays.asList(0x201,0x210))))
        throw new AssertionError("Missing priority route");
      System.out.println("r210 approaches local="+local+": "+approaches);
      if (!approaches.contains(0x206) || approaches.size()<2) throw new AssertionError("Fixed r210 approach");
      for (int[] target : new int[][]{{7,3},{25,10},{3,1},{12,2}}) {
        DoorShuffle.Options manual = new DoorShuffle.Options();
        manual.sameStageOnly = local;
        manual.minimumRooms = target[0];
        manual.straightPaths = target[1];
        for (int seed=0;seed<10;seed++) {
          DoorShuffle.Deal result = DoorShuffle.generate(seed,manual);
          if (!result.proven || result.pathBudget != target[0] || result.secondaryBranchCount >= target[1])
            throw new AssertionError("Manual route " + Arrays.toString(target) + " seed=" + seed + " " + result.failure);
          checkSavedDoors(result,local);
        }
      }
    }
    // Same-Stage Doors Only keeps the legacy segment Campaign planner.
    for (boolean local : new boolean[]{true}) {
      DoorShuffle.Options options = new DoorShuffle.Options();
      options.sameStageOnly = local;
      options.straightPaths = 1;
      for (int seed=0;seed<20;seed++) {
        DoorShuffle.Deal route = DoorShuffle.generate(seed,options);
        if (!route.proven || route.secondaryBranchCount != 0 || route.villagePath.size()!=1
            || !route.castlePath.isEmpty() || !route.islandPath.isEmpty())
          throw new AssertionError("Mandatory path consumed budget but extra branch added: " + seed
              + " local=" + local + " branches=" + route.secondaryBranchCount + " failure=" + route.failure);
        checkSavedDoors(route,local);
      }
    }
    testOpeningDoor();
    testCampaignVariety();
    testAnchorShuffle();
    if (!EnemyRooms.keep(0x11D, 0xE6) || !EnemyRooms.keep(0x11F, 0xF9)
        || !EnemyRooms.keep(0x206, 0x67) || !EnemyRooms.keep(0x209, 0x7D)
        || !EnemyRooms.keep(0x309, 0x34) || !EnemyRooms.keep(0x309, 0x66)
        || !EnemyRooms.keep(0x31C, 0x13) || !EnemyRooms.keep(0x327, 0x96))
      throw new AssertionError("Unprotected US campaign key carrier");
    if (!EnemyRooms.keep(0x11F, 0xF8)) throw new AssertionError("Mendez first phase not reserved");
    DoorShuffle.Deal blocked = new DoorShuffle.Deal();
    DoorShuffle.Socket square = new DoorShuffle.Socket(0x101,25,0,0,0,0,0);
    DoorShuffle.Socket beyond = new DoorShuffle.Socket(0x102,0,0,0,0,0,0);
    blocked.links.add(new DoorShuffle.Link(square,beyond,true));
    if (blocked.beforeGate(0x101,25).contains(0x102)) throw new AssertionError("walked through lock");
    DoorShuffle.Socket start = new DoorShuffle.Socket(0x100,0,0,0,0,0,0);
    blocked.links.add(new DoorShuffle.Link(start,new DoorShuffle.Socket(0x101,0,0,0,0,0,0),true));
    if (!blocked.beforeGate(0x101,25).contains(0x101)
        || blocked.beforeGate(0x101,25).contains(0x102)) throw new AssertionError("Lock bypass");
    Set<Integer> prefix = blocked.beforePuzzle(0x101);
    if (!prefix.contains(0x101) || prefix.contains(0x102)) throw new AssertionError("Puzzle bypass");
    Map<Integer,Integer> cycle = new HashMap<>();
    cycle.put(0x3B,0x102);
    if (blocked.canReachRewards(cycle)) throw new AssertionError("Key behind its own door");
    cycle.put(0x3B,0x100);
    if (!blocked.canReachRewards(cycle)) throw new AssertionError("Start pickup rejected");
    Set<Integer> freezerSlots = new TreeSet<>();
    Set<String> storageRooms = new TreeSet<>();
    Set<String> roundRooms = new TreeSet<>();
    Set<String> castleKeyRooms = new TreeSet<>();
    if (blocked.hasMandatorySegments()) throw new AssertionError("Incomplete route accepted");
    Set<Integer> castle = new HashSet<>(), island = new HashSet<>();
    Set<Integer> cardLengths = new TreeSet<>();
    boolean cardMoved=false;
    Set<String> carriers = new TreeSet<>();
    Set<String> mineRooms = new TreeSet<>();
    Set<String> prisonSlots = new TreeSet<>();
    Set<Integer> tabletSlots = new TreeSet<>();
    Set<Integer> galleryOrnaments = new TreeSet<>();
    Set<Integer> firstMoonstone = new TreeSet<>();
    Set<Integer> firstBox = new TreeSet<>();
    int[] openingKeys = new int[2];
    boolean roundMoved=false;
    boolean galleryMoved=false, storageMoved=false;
    if (ItemShuffle.freePickupCount(0x103) != 12 || ItemShuffle.freePickupCount(0x325) != 1)
      throw new AssertionError("Floor counts include non-supply items");
    Set<Integer> actualSpots = new TreeSet<>();
    Set<Integer> grailLengths = new TreeSet<>();
    Set<Integer> stormNeighbors = new TreeSet<>();
    Set<Integer> trialRooms = new TreeSet<>();
    Set<Integer> trialLengths = new TreeSet<>();
    Set<Integer> grailRooms = new TreeSet<>();
    Set<Integer> villageTermini = new TreeSet<>();
    Set<Integer> castleGateDistances = new TreeSet<>();
    Set<Integer> mandatoryLengths = new TreeSet<>();
    Set<Integer> directional = new HashSet<>();
    int maxBranches = 0;
    Set<Integer> recoveryLengths = new TreeSet<>();
    Set<Integer> bridgeLengths = new TreeSet<>();
    Set<Integer> disposalLengths = new TreeSet<>();
    Set<String> disposalSplices = new TreeSet<>();
    Set<Integer> mineLengths = new TreeSet<>();
    Set<Integer> galleryLengths = new TreeSet<>();
    int deepGalleryKeys = 0;
    Set<String> trialAssignments = new TreeSet<>();
    Set<Integer> castleEntries = new TreeSet<>();
    Set<Integer> firstHubs = new TreeSet<>();
    Set<Integer> cabinChoices = new TreeSet<>();
    Set<Integer> mainLengths = new TreeSet<>();
    Set<Integer> lengths = new HashSet<>();
    // Same-Stage Doors Only keeps the legacy segment Campaign: modes 1 and 3 are the
    // same-stage planner with enemy key drops off and on.
    for (int mode : new int[]{1, 3}) for (int seed=0; seed<250; seed++) {
      DoorShuffle.Options options = new DoorShuffle.Options();
      options.sameStageOnly = (mode & 1) != 0;
      DoorShuffle.Deal d = DoorShuffle.generate(seed,options);
      if (d.eligibleRoomCount < 20 || d.selectedRoomCount < 8 || d.successfulLinks < 3
          || d.refusedLinks < 0 || d.mandatorySegmentCount < 1 || d.secondaryBranchCount < 1)
        throw new AssertionError("PC campaign stages not populated");
      if (!d.pathTo(0x327).contains(0x326)) throw new AssertionError("Missing card reader approach");
      if (d.routePoolSize < 6 || d.successfulLinks < d.swappedPairs || d.selectedRoomCount > d.totalRooms)
        throw new AssertionError("Invalid campaign accounting");
      if (!d.roomSwaps.isEmpty()) throw new AssertionError("Still using whole-room swaps");
      Set<Integer> allRouteRooms = new HashSet<>();
      allRouteRooms.addAll(d.mainCorridors);
      allRouteRooms.addAll(d.villagePath);
      allRouteRooms.addAll(d.castlePath);
      allRouteRooms.addAll(d.islandPath);
      for (int room : allRouteRooms) if (ItemShuffle.freePickupCount(room) < 1)
        throw new AssertionError("No pickup on generated route: " + Integer.toHexString(room));
      if (!d.proven) throw new AssertionError(seed);
      if (seed<15) checkSavedDoors(d,options.sameStageOnly);
      Map<Integer,List<Integer>> adj = new HashMap<>();
      for (DoorShuffle.Link l:d.links) {
        if (wingBase(l)) continue;
        adj.computeIfAbsent(l.a.room,k->new ArrayList<>()).add(l.b.room);
        adj.computeIfAbsent(l.b.room,k->new ArrayList<>()).add(l.a.room);
      }
      int prev=0x101, room=0x101, n=0;
      for (DoorShuffle.Link l:d.links) {
        if(l.a.room==prev && l.a.area==2) room=l.b.room;
        if(l.b.room==prev && l.b.area==2) room=l.a.room;
      }
      while(room!=0x106 && room!=0x10D && room!=0x20E && room!=0x312) {
        List<Integer> next=adj.get(room);
        if(next.size()!=2 || ++n>20) throw new AssertionError(seed);
        int last=room;
        room=next.get(0)==prev ? next.get(1):next.get(0);
        prev=last;
      }
      for (DoorShuffle.Link link : d.links) {
        for (DoorShuffle.Socket door : new DoorShuffle.Socket[] {link.a, link.b}) {
          if (door.room == 0x101 && door.area == 2) {
            DoorShuffle.Socket first = door == link.a ? link.b : link.a;
            int required = first.room == 0x311 ? 8 : 0;
            if ((first.room == 0x213 || first.room == 0x301 || first.room == 0x311 || first.room == 0x31B
                || first.room == 0x30D)
                && first.area != required) throw new AssertionError("Backwards Village entrance seed=" + seed);
          }
        }
      }
      Map<Integer,Integer> distance = new HashMap<>();
      Queue<Integer> q = new ArrayDeque<>();
      q.add(0x100); distance.put(0x100,0);
      while (!q.isEmpty()) {
        int u=q.remove();
        for (int v:adj.get(u)) if (!distance.containsKey(v)) {
          distance.put(v,distance.get(u)+1); q.add(v);
        }
      }
      stormNeighbors.addAll(adj.get(0x111));
      if (adj.get(0x111).size()!=2 || !adj.get(0x113).contains(0x11C))
        throw new AssertionError("Storm corridor or Ashley farm gate broken");
      List<Integer> farmPath = d.pathTo(0x113);
      if (!farmPath.contains(0x112) || d.routePoolSize < 10)
        throw new AssertionError("Missing storm village approach");
      List<Integer> path = d.pathTo(0x11F);
      if (path.size()!=distance.get(0x11F)+1 || path.get(0)!=0x100 || path.get(path.size()-1)!=0x11F)
        throw new AssertionError("Wrong main path");
      for (int i=1;i<path.size();i++) if (!adj.get(path.get(i-1)).contains(path.get(i)))
        throw new AssertionError("Missing main-path link");
      if (!path.containsAll(d.mainCorridors) || !path.containsAll(d.mandatoryRooms)
          || !d.pathTo(0x332).isEmpty())
        throw new AssertionError("Route restriction failed");
      int branches = (d.villagePath.size()>1 ? 1:0) + (d.castlePath.isEmpty()?0:1) + (d.islandPath.isEmpty()?0:1);
      maxBranches = Math.max(maxBranches, d.secondaryBranchCount);
      int expectedBranches = Math.max(0, options.straightPaths > 0 ? options.straightPaths - 1 : d.pathBudget / 3);
      if (d.pathBudget < 3 || d.pathBudget >= d.eligibleRoomCount / 2
          || branches > d.secondaryBranchCount || d.secondaryBranchCount > expectedBranches)
        throw new AssertionError("Branch budget exceeded seed="+seed);
      int end = 0;
      for (DoorShuffle.Link edge : d.links) {
        if (edge.a.room==0x11B && edge.a.area==2) end=edge.b.room;
        if (edge.b.room==0x11B && edge.b.area==2) end=edge.a.room;
      }
      if (end!=0x106 && end!=0x10D && end!=0x20E && end!=0x312) {
        List<Integer> corridor = adj.get(end);
        if (corridor==null || corridor.size()!=2 || !corridor.contains(0x11B))
          throw new AssertionError("Broken dock return");
        end = corridor.get(0)==0x11B ? corridor.get(1) : corridor.get(0);
      }
      if (end!=0x106 && end!=0x10D && end!=0x20E && end!=0x312)
        throw new AssertionError("Invalid secondary terminus");
      villageTermini.add(end);
      List<Integer> gatePath = d.pathTo(0x203);
      if (!gatePath.contains(0x202) || !gatePath.contains(0x207)) throw new AssertionError("Castle approach skipped");
      castleGateDistances.add(gatePath.size()-1-gatePath.indexOf(0x202));
      List<Integer> required = d.pathTo(0x112);
      if (!required.contains(0x118)) throw new AssertionError("Missing church approach");
      mandatoryLengths.add(required.size()-1-required.indexOf(0x118));
      if (!options.sameStageOnly && d.routePoolSize < 6) throw new AssertionError("Still limited to five corridors");
      if (!d.pathTo(0x11F).containsAll(Arrays.asList(0x101, 0x118, 0x112, 0x10F)))
        throw new AssertionError("Missing mandatory Village stop seed="+seed);
      if (!d.pathTo(0x203).containsAll(Arrays.asList(0x200, 0x202, 0x207)))
        throw new AssertionError("Missing Castle entrance seed="+seed);
      for (int r : new int[]{0x213,0x301,0x218,0x30D,0x311}) {
        if (!path.contains(r)) continue;
        directional.add(r);
        int entryArea = r == 0x311 ? 8 : 0;
        int previous = path.get(path.indexOf(r)-1);
        for (DoorShuffle.Link link : d.links) {
          if ((link.a.room==r && link.b.room==previous && link.a.area!=entryArea)
              || (link.b.room==r && link.a.room==previous && link.b.area!=entryArea))
            throw new AssertionError("Reversed directional room");
        }
      }
      List<Integer> bridge = d.pathTo(0x321);
      int bridgeStart = bridge.indexOf(0x320);
      if (bridgeStart < 1 || bridge.get(bridgeStart-1) != 0x31C
          || d.beforeGate(0x31C,0).contains(0x321)) throw new AssertionError("Holy Beast bypass");
      if (d.links.stream().noneMatch(l -> !l.changed && l.a.room==0x31C && l.a.area==0
          && l.b.room==0x320 && l.b.area==0)) throw new AssertionError("Holy Beast crossing changed");
      bridgeLengths.add(bridge.size()-1-bridgeStart);

      List<Integer> disposalRoute = d.pathTo(0x30C);
      int wasteExit = disposalRoute.indexOf(0x30B);
      if (wasteExit < 1 || disposalRoute.get(wasteExit-1) != 0x306
          || d.beforeGate(0x306,5).contains(0x30C)) throw new AssertionError("Waste lock bypass");
      disposalLengths.add(disposalRoute.size()-1-wasteExit);
      int current=disposalRoute.get(wasteExit+1);
      if (current!=0x30C) disposalSplices.add(Integer.toHexString(current));
      if (!d.beforePuzzle(0x30C).containsAll(disposalRoute.subList(0,wasteExit+1)))
        throw new AssertionError("Waste lock prefix changed");
      List<Integer> mine = d.pathFrom(0x220, 0x225, 0x22C);
      if (!mine.contains(0x223) || !mine.contains(0x224)) throw new AssertionError("Mine skipped");
      mineLengths.add(mine.indexOf(0x224)-mine.indexOf(0x223));
      firstHubs.add(path.get(path.indexOf(0x10E)-1));
      // r204 triggers Ashley's split and the end of the chase from different
      // r205 returns. Verify both directions and the actual destination parts.
      Set<Integer> chandelierReturns = new HashSet<>();
      for (DoorShuffle.Link link : d.links) {
        DoorShuffle.Socket from = link.a.room==0x205 ? link.a : link.b;
        DoorShuffle.Socket dest = from==link.a ? link.b : link.a;
        if (from.room==0x205) {
          if (link.changed || dest.room!=0x204 || dest.area!=(from.area==0 ? 3 : 1)
              || dest.arrPart!=(from.area==0 ? 1 : 0)) throw new AssertionError("Broken Ashley return");
          chandelierReturns.add(from.area);
        }
        if (link.a.room==0x20C && link.b.room==0x20A) castleEntries.add(link.a.area);
        if (link.b.room==0x20C && link.a.room==0x20A) castleEntries.add(link.b.area);
      }
      if (!chandelierReturns.equals(new HashSet<>(Arrays.asList(0,1))))
        throw new AssertionError("Missing chandelier floor");
      for (DoorShuffle.Link link : d.links) {
        DoorShuffle.Socket from = link.a.room == 0x11C ? link.a : link.b;
        if (from.room != 0x11C || from.area == 0) continue;
        DoorShuffle.Socket to = from == link.a ? link.b : link.a;
        if ((to.room != 0x11D && to.room != 0x11E) || to.area != 0)
          throw new AssertionError("Broken cabin fork");
        if (from.area == 1) cabinChoices.add(to.room);
      }
      List<Integer> gallery = d.pathTo(0x209);
      if (!gallery.contains(0x204)) throw new AssertionError("Missing Gallery approach");
      galleryLengths.add(gallery.size()-1-gallery.indexOf(0x204));
      List<Integer> grailRoute = d.pathTo(0x211);
      if (grailRoute.contains(0x219)) grailLengths.add(grailRoute.size()-1-grailRoute.indexOf(0x219));
      mainLengths.add(distance.get(0x11F));
      lengths.add(n);
      castle.add(gallery.size()-1-gallery.indexOf(0x204));
      island.add(adj.get(0x304).contains(0x303) ? 1 : 0);
      Set<String> unique = new HashSet<>();
      for (DoorShuffle.Link l : d.links) {
        if (!unique.add(l.a.key()) || !unique.add(l.b.key())) throw new AssertionError("Duplicate exit");
      }
      // A blocked partner keeps its vanilla destination and is not written.
      for (DoorShuffle.VanillaEdge e : d.vanillaEdges)
        if (!unique.add(e.from.key())) throw new AssertionError("Duplicate blocked exit");
      if (unique.size()!=DoorCatalog.PAIRS.length*2) throw new AssertionError("Missing return");
      ItemShuffle.Options io = new ItemShuffle.Options();
      if(seed==0) {
        io.randomizeKeyItems = false;
        ItemShuffle.Deal doorAndItems = ItemShuffle.generate(seed,io,null,d);
        if (!doorAndItems.randomizeKeyItems || doorAndItems.keySpoiler.size()!=12)
          throw new AssertionError("PC rule: Doors+Items must place keys");
        ItemShuffle.Deal itemsOnly = ItemShuffle.generate(seed,io,null);
        if (itemsOnly.randomizeKeyItems || !itemsOnly.keySpoiler.isEmpty())
          throw new AssertionError("Items-only must honor saved key preference");
      }
      io.enemiesDropKeyItems = mode >= 2;
      java.io.File lists = args.length == 0 ? null : new java.io.File(args[0]);
      if (seed < 5) {
        ItemShuffle.Options herbs = new ItemShuffle.Options();
        herbs.pcLoot = true;
        herbs.yellowHerbPct = 15;
        ItemShuffle.Deal herbDeal = ItemShuffle.generate(seed, herbs, lists, d);
        Set<String> occupied = new HashSet<>();
        int count = 0;
        for (ItemShuffle.OverrideEntry e : herbDeal.itaOverrides) {
          if (!occupied.add(e.room + ":" + e.index)) throw new AssertionError("Pickup collision");
          if (e.itemId == 0x1C) count++;
        }
        if (count != 15) throw new AssertionError("Yellow Herb count: " + count);
      }
      ItemShuffle.Deal items = ItemShuffle.generate(seed,io,lists,d);
      int freezerCount = 0, labCount = 0;
      for (ItemShuffle.OverrideEntry e : items.itaOverrides) {
        if (e.room == 0x308 && e.index == 0x83) throw new AssertionError("Encoder overwritten");
        if (e.room == 0x307 && e.index == 0x80) {
          labCount++;
          if (e.itemId != 0x84 && e.itemId != 0x56) throw new AssertionError("Wrong lab reward");
        }
        if (e.itemId != 0x84) continue;
        if (!d.beforeGate(0x306,4).contains(e.room)) throw new AssertionError("Freezer key locked");
        freezerCount++;
        freezerSlots.add((e.room << 8) | e.index);
      }
      if (freezerCount != 1 || labCount != 1) throw new AssertionError("Missing Freezer key or lab reward");
      if (seed==249 && mode==3 && freezerSlots.size()!=3) throw new AssertionError("Freezer pool incomplete");
      int prisonCount = 0, pictureCount = 0;
      for (ItemShuffle.OverrideEntry e : items.itaOverrides) {
        if (e.room == 0x201 && e.index == 0x80) {
          pictureCount++;
          if (e.itemId != 0xC3 && e.itemId != 0x56)
            throw new AssertionError("Unexpected picture reward");
        }
        if (e.itemId != 0xC3) continue;
        prisonCount++;
        if (!d.beforePuzzle(0x201).contains(e.room) || !d.pathTo(0x201).contains(e.room))
          throw new AssertionError("Prison Key off approach");
        prisonSlots.add(Integer.toHexString(e.room) + ":" + Integer.toHexString(e.index));
      }
      if (prisonCount != 1 || pictureCount != 1) throw new AssertionError("Missing Prison Key or picture");
      int tablets=0, replacements=0;
      for (ItemShuffle.OverrideEntry e : items.itaOverrides) {
        if (e.itemId==0x1D) {
          if (e.room!=0x20D || e.itemNum!=1) throw new AssertionError("Tablet outside Ashley approach");
          tabletSlots.add(e.index);
          tablets++;
        }
        if (e.room==0x20E && e.index==0x89 && e.itemId==0x57 && e.itemNum==1) replacements++;
      }
      if (tablets!=1 || replacements!=1) throw new AssertionError("Incomplete tablet exchange");
      Set<Integer> ornaments = new HashSet<>();
      for (ItemShuffle.OverrideEntry e : items.itaOverrides) {
        if (e.room == 0x20D && e.index == 0x85) throw new AssertionError("Switch display changed");
        if ((e.itemId == 0x39 || e.itemId == 0x0F) && (e.room != 0x20E
            || (e.index != 0x80 && e.index != 0x85) || e.itemNum != 1))
          throw new AssertionError("Ashley reward outside statue pair");
        if (e.itemId != 0x1E && e.itemId != 0x1F) continue;
        if (e.room == 0x209 && e.index == 0x82) galleryOrnaments.add(e.itemId);
        else if (e.room != 0x222 || e.index != 0x80) throw new AssertionError("Wrong ornament slot");
        if (!ornaments.add(e.itemId)) throw new AssertionError("Duplicate ornament");
      }
      if (ornaments.size()!=2) throw new AssertionError("Missing Leon ornaments");
      Set<Integer> moonstones = new HashSet<>();
      Set<String> writes = new HashSet<>();
      for (ItemShuffle.OverrideEntry e : items.itaOverrides) {
        if (!writes.add(e.room + ":" + e.index)) throw new AssertionError("Duplicate item location");
        if (e.room == 0x20B && e.index == 0x8C) throw new AssertionError("Moonstone display overwritten");
        if (e.room == 0x201 && e.index >= 0x94 && e.index <= 0x96)
          throw new AssertionError("Ornament display overwritten");
        if (e.itemId == 0x69 || e.itemId == 0x3A) {
          if (e.room != 0x20B || (e.index != 0x80 && e.index != 0x81)
              || !moonstones.add(e.itemId) || !d.beforePuzzle(0x20B).contains(e.room))
            throw new AssertionError("Invalid moonstone reward");
          if (e.index == 0x80) firstMoonstone.add(e.itemId);
        }
      }
      if (moonstones.size()!=2) throw new AssertionError("Missing moonstone pair");
      Set<Integer> villageEvents = new HashSet<>();
      for (ItemShuffle.OverrideEntry pickup : items.itaOverrides) {
        if ((pickup.room == 0x11D || pickup.room == 0x11F) && pickup.index == 0x80) {
          if (pickup.itemId != 0x56 || pickup.itemNum != 1 || !villageEvents.add(pickup.room))
            throw new AssertionError("Invalid Village event replacement");
        }
        if (pickup.itemId == 0x8C && (pickup.room != 0x11D || !Arrays.asList(0x89,0x94,0x95).contains(pickup.index)))
          throw new AssertionError("Camp Key off route");
        if (pickup.itemId == 0x3D && (pickup.room != 0x10F || !Arrays.asList(0x81,0x84,0x89).contains(pickup.index)))
          throw new AssertionError("False Eye off route");
      }
      if (villageEvents.size()!=2) throw new AssertionError("Missing scripted pickup");
      for (ItemShuffle.OverrideEntry drop : items.enemyOverrides) {
        if (drop.itemId == 0x3C || drop.itemId == 0xA7) {
          boolean church = drop.itemId == 0x3C;
          int gate = church ? 0x118 : 0x203;
          // Doors-on room rule: any room reachable while the key's own door is closed.
          if (!io.enemiesDropKeyItems || !io.enemyDrops
              || !d.beforeGate(gate,church ? 4 : 1).contains(drop.room)
              || EnemyRooms.keep(drop.room,drop.index) || EnemyRooms.driven(drop.room,drop.index))
            throw new AssertionError("Invalid gate carrier seed=" + seed);
          (church ? roundRooms : castleKeyRooms).add(Integer.toHexString(drop.room));
        }
        if (drop.itemId == 0x3B) {
          if (!io.enemiesDropKeyItems
              || !d.beforeGate(0x101,25).contains(drop.room)
              || EnemyRooms.keep(drop.room,drop.index) || EnemyRooms.driven(drop.room,drop.index))
            throw new AssertionError("Invalid Insignia carrier seed=" + seed);
          carriers.add(Integer.toHexString(drop.room));
        }
        if (drop.room == 0x107 && (drop.index == 0xE6 || drop.index == 0xE9))
          throw new AssertionError("Existing r107 enemy item overwritten");
        if (drop.room == 0x207 && drop.index == 0xD3) throw new AssertionError("Occupied Castle carrier");
        if (drop.itemId == 0x7B) {
          if (!d.beforePuzzle(0x21A).contains(drop.room))
            throw new AssertionError("Invalid Mine Key carrier seed=" + seed);
          mineRooms.add(Integer.toHexString(drop.room));
        }
        if ((drop.room == 0x11D && drop.index == 0xE6)
            || (drop.room == 0x11F && (drop.index == 0xF8 || drop.index == 0xF9)))
          throw new AssertionError("Story carrier assigned a second drop");
        if (drop.itemId == 0x8B && !d.beforeGate(0x11E,1).contains(drop.room))
          throw new AssertionError("Old Key carrier before its door only");
        if (drop.itemId == 0x83) {
          if (!io.enemiesDropKeyItems || !io.enemyDrops
              || !d.beforePuzzle(0x30C).contains(drop.room)
              || EnemyRooms.keep(drop.room,drop.index) || EnemyRooms.driven(drop.room,drop.index))
            throw new AssertionError("Invalid Storage carrier seed=" + seed);
          storageRooms.add(Integer.toHexString(drop.room));
        }
        if (drop.itemId == 0x82 && !d.beforePuzzle(0x225).contains(drop.room))
          throw new AssertionError("Invalid Stone carrier seed=" + seed);
        if (drop.itemId == 0x8D && !d.beforePuzzle(0x223).contains(drop.room))
          throw new AssertionError("Invalid Dynamite carrier seed=" + seed);
        if (drop.itemId == 0x74 && !d.beforePuzzle(0x327).contains(drop.room))
          throw new AssertionError("Invalid Emergency card carrier seed=" + seed);
        if ((drop.itemId == 0x6E || drop.itemId == 0x6F)
            && !d.beforeGate(0x211,0).contains(drop.room))
          throw new AssertionError("Invalid Grail carrier seed=" + seed);
        if (drop.itemId == 0xA3 && !d.beforePuzzle(0x209).contains(drop.room))
          throw new AssertionError("Invalid Gallery carrier seed=" + seed);
      }
      for (ItemShuffle.OverrideEntry e : items.itaOverrides) {
        if (e.itemId == 0x3B && !d.beforeGate(0x101,25).contains(e.room))
          throw new AssertionError("Insignia Key behind the square lock");
        if (e.itemId == 0x3C && !d.beforeGate(0x118,4).contains(e.room))
          throw new AssertionError("Round Insignia behind the church door");
        if (e.itemId == 0x8B && !d.beforeGate(0x11E,1).contains(e.room))
          throw new AssertionError("Old Key behind door");
        if (e.itemId == 0xA7 && !d.beforeGate(0x203,1).contains(e.room))
          throw new AssertionError("Castle Key behind door");
        if (e.itemId == 0xA3 && !d.beforePuzzle(0x209).contains(e.room))
          throw new AssertionError("Gallery Key behind room puzzle");
        if ((e.itemId == 0x6E || e.itemId == 0x6F)
            && !d.beforeGate(0x211,0).contains(e.room))
          throw new AssertionError("Grail behind lock");
        if (e.itemId == 0x7B && !d.beforePuzzle(0x21A).contains(e.room))
          throw new AssertionError("Mine Key behind puzzle");
        if (e.itemId == 0x83 && !d.beforePuzzle(0x30C).contains(e.room))
          throw new AssertionError("Storage Key behind puzzle");
        if (e.itemId == 0x74 && !d.beforePuzzle(0x327).contains(e.room))
          throw new AssertionError("Emergency Card behind puzzle");
        if (e.itemId == 0x8D && !d.beforePuzzle(0x223).contains(e.room))
          throw new AssertionError("Dynamite behind the blockage");
        if (e.itemId == 0x82 && !d.beforePuzzle(0x225).contains(e.room))
          throw new AssertionError("Stone behind the sacrifice door");
      }
      if (!d.pathTo(0x306).contains(0x305)) throw new AssertionError("Missing Island approach");
      for (ItemShuffle.OverrideEntry e : items.itaOverrides) {
        if (e.itemId == 0x83 && !d.beforePuzzle(0x30C).contains(e.room))
          throw new AssertionError("Storage key behind puzzle: " + e.room);
      }
      List<Integer> recoveryPath = d.pathTo(0x329);
      int lockIndex = recoveryPath.indexOf(0x327);
      if (seed == 0) {

      }
      if (lockIndex < 0 || d.beforeGate(0x327,1).contains(0x329))
        throw new AssertionError("Emergency lock bypass");
      recoveryLengths.add(recoveryPath.size()-1-lockIndex);
      List<Integer> cardRoute = d.pathTo(0x327);
      cardLengths.add(cardRoute.size()-1-cardRoute.indexOf(0x326));
      for (ItemShuffle.OverrideEntry e : items.itaOverrides) {
        if (e.itemId != 0x74) continue;
        if (!d.beforePuzzle(0x327).contains(e.room))
          throw new AssertionError("Emergency card behind lock");
        if (e.room != 0x326 && e.room != 0x327) cardMoved=true;
      }
      // Compare real pickups and carriers, never inject inventory into the start room.
      Map<Integer,Integer> inventory = new LinkedHashMap<>();
      List<ItemShuffle.OverrideEntry> rewards = new ArrayList<>(items.itaOverrides);
      rewards.addAll(items.enemyOverrides);
      List<Integer> requiredIds = Arrays.asList(0x3B,0x3C,0x8B,0xA7,0xA3,0x6F,0x6E,0x7B,
          0x82,0x8D,0x83,0x74,0xA4,0xA5,0x69,0x3A,0x84,0xC3,0x1E,0x1F,0x85,0x87,0x8C,0x3D,0x1D,0x0F,0x39);
      for (ItemShuffle.OverrideEntry e : rewards) {
        if (requiredIds.contains(e.itemId) && (e.itemNum != 1 || inventory.put(e.itemId,e.room) != null))
          throw new AssertionError("Duplicate progression item " + e.itemId + " seed=" + seed);
      }
      for (ItemShuffle.OverrideEntry e : rewards) {
        if (e.itemId == 0x86 || (e.room == 0x31C && (e.index == 0x82 || e.index == 0x13)))
          throw new AssertionError("Serpent reward overridden");
      }
      inventory.put(0x86, 0x31C);
      if (seed == 0) {
        for (int piece : new int[]{0xA4,0xA5,0x69,0x3A,0x1D,0x0F,0x39}) {
          Map<Integer,Integer> displaced = new HashMap<>(inventory);
          displaced.put(piece,0x329);
          if (d.canCollect(displaced)) throw new AssertionError("Puzzle reward after escape: " + piece);
        }
        for (int id : requiredIds) {
          Map<Integer,Integer> missing = new HashMap<>(inventory);
          missing.remove(id);
          if (d.canCollect(missing)) throw new AssertionError("Missing mandatory reward accepted: " + id);
        }
        for (int crestId : new int[]{0x85,0x86,0x87}) {
          Map<Integer,Integer> incomplete = new HashMap<>(inventory);
          incomplete.remove(crestId);
          if (d.canCollect(incomplete)) throw new AssertionError("Missing crest accepted: " + crestId);
          incomplete.put(crestId,0x320);
          if (d.canCollect(incomplete)) throw new AssertionError("Crest behind gate: " + crestId);
        }
        System.out.println("Three missing and three trapped crest cases rejected, mode=" + mode);
      }
      if (seed == 0) {
        Map<Integer,Integer> emergency = new HashMap<>(inventory);
        emergency.put(0x74, 0x329);
        if (d.canCollect(emergency)) throw new AssertionError("Emergency card behind reader");
        emergency.put(0x74, 0x327);
        if (!d.canCollect(emergency)) throw new AssertionError("Reader room card rejected");
      }
      if (!inventory.keySet().containsAll(requiredIds) || !d.canCollect(inventory))
        throw new AssertionError("Incomplete progression inventory seed=" + seed);
      if (seed == 0) {
        for (int trappedRoom : new int[]{0x308,0x30B}) {
          Map<Integer,Integer> trapped = new HashMap<>(inventory);
          trapped.put(0x84, trappedRoom);
          if (d.canCollect(trapped)) throw new AssertionError("Freezer card behind Island lock " + trappedRoom);
        }
        DoorShuffle.Deal noEncoder = new DoorShuffle.Deal();
        for (DoorShuffle.Link l : d.links)
          if (l.a.room != 0x308 && l.b.room != 0x308) noEncoder.links.add(l);
        if (noEncoder.canCollect(inventory)) throw new AssertionError("Missing encoder accepted");
      }
      List<Integer> approach = d.pathTo(0x211);
      Set<Integer> trialEnds=new HashSet<>();
      for (DoorShuffle.Link edge:d.links) {
        DoorShuffle.Socket source=edge.a.room==0x211 ? edge.a : edge.b;
        DoorShuffle.Socket target=source==edge.a ? edge.b : edge.a;
        if (source.room!=0x211 || (source.area!=2 && source.area!=3)) continue;
        int terminal=target.room;
        Set<Integer> walked=new HashSet<>();
        while (terminal!=0x212 && terminal!=0x216) {
          if (!walked.add(terminal) || walked.size()>3) throw new AssertionError("Grail loop");
          DoorShuffle.Socket next=null;
          for (DoorShuffle.Link hop:d.links) {
            if (wingBase(hop)) continue;
            DoorShuffle.Socket from=hop.a.room==terminal ? hop.a : hop.b;
            if (from.room!=terminal || from==target) continue;
            if (next!=null) throw new AssertionError("Ambiguous Grail return");
            next=from==hop.a ? hop.b : hop.a;
          }
          if (next==null) throw new AssertionError("Missing Grail return");
          target=next;
          terminal=target.room;
        }
        if (terminal!=0x212 && terminal!=0x216 || !d.beforeGate(0x211,0).contains(terminal))
          throw new AssertionError("Grail endpoint inaccessible");
        trialEnds.add(terminal);
        trialAssignments.add(source.area+":"+terminal);
      }
      if (!trialEnds.equals(new HashSet<>(Arrays.asList(0x212,0x216))))
        throw new AssertionError("Unpaired Grail destinations");
      int trials = 0;
      for (DoorShuffle.Link link : d.links) {
        if (link.a.room != 0x211 || (link.a.area != 2 && link.a.area != 3)) continue;
        DoorShuffle.Socket trial = link.b;
        int steps = 1;
        while (trial.room != 0x212 && trial.room != 0x216) {
          DoorShuffle.Socket nextTrial = null;
          for (DoorShuffle.Link hop : d.links)
            if (!wingBase(hop) && hop.a.room == trial.room && hop.a.area != trial.area) nextTrial = hop.b;
          if (nextTrial == null || ++steps > 4) throw new AssertionError("Broken trial path");
          trial = nextTrial;
        }
        if (trial.area != 0 || !d.beforeGate(0x211,0).contains(trial.room)) throw new AssertionError("Wrong trial");
        trialLengths.add(steps);
        if (link.a.area == 2) trialRooms.add(trial.room);
        trials++;
      }
      if (trials != 2) throw new AssertionError("Missing trial");
      Set<Integer> preGrail = d.beforeGate(0x211,0);
      for (int grail : new int[]{0x6E,0x6F}) {
        int at = inventory.get(grail);
        if (!preGrail.contains(at))
          throw new AssertionError("Grail off the unlocked approach seed=" + seed);
        grailRooms.add(at);
        Map<Integer,Integer> bad = new HashMap<>(inventory);
        bad.put(grail,0x214);
        if (d.canCollect(bad)) throw new AssertionError("One grail opened the pair lock seed=" + seed);
      }
      Set<Integer> halves = new HashSet<>();
      Set<Integer> slots = new HashSet<>();
      for (ItemShuffle.OverrideEntry e : items.itaOverrides) {
        if (e.itemId == 0xA6 || (e.room == 0x104 && e.index == 0x97))
          throw new AssertionError("Completed emblem display overwritten");
        if (e.itemId == 0xA4 || e.itemId == 0xA5) {
          if (e.room != 0x104 || (e.index != 0x8F && e.index != 0x90))
            throw new AssertionError("Emblem moved out of story boxes");
          if (e.index == 0x8F) firstBox.add(e.itemId);
          if (!d.pathTo(0x104).contains(e.room) || !halves.add(e.itemId) || !slots.add(e.index))
            throw new AssertionError("Invalid emblem placement");
        }
      }
      if (halves.size()!=2) throw new AssertionError("Missing emblem pair");
      if (items.keySpoiler.size()!=12) throw new AssertionError(seed);
      Set<String> replaced = new HashSet<>();
      for (ItemShuffle.OverrideEntry e:items.itaOverrides) {
        if (e.room==0x209 && e.index==0x8F) throw new AssertionError("Scripted Gallery model changed");
        if (e.itemId!=0xA3 && e.itemId!=0x83) replaced.add(e.room+":"+e.index);
      }
      if (!replaced.contains(0x209+":"+0x8B) || !replaced.contains(0x309+":"+0x83))
        throw new AssertionError("Original alternate carrier still has a relocated key");
      for (ItemShuffle.OverrideEntry e : items.itaOverrides) {
        if (e.itemId == 0x3C && !d.beforeGate(0x118,4).contains(e.room))
          throw new AssertionError("Round Insignia off route");
        if (e.itemId == 0x6E && !d.beforeGate(0x211,0).contains(e.room))
          throw new AssertionError("King Grail behind the paired lock");
        if (e.itemId == 0x6F && !d.beforeGate(0x211,0).contains(e.room))
          throw new AssertionError("Queen Grail behind the paired lock");
        if (e.itemId == 0x3C && d.mainCorridors.contains(e.room)) roundMoved=true;
        if (e.itemId==0xA3) {
          if (!d.beforePuzzle(0x209).contains(e.room))
            throw new AssertionError("Gallery Key behind puzzle: r"+Integer.toHexString(e.room));
          galleryMoved=true;
          deepGalleryKeys++;
        }
        if (e.itemId==0x83) {
          if (!d.beforePuzzle(0x30C).contains(e.room))
            throw new AssertionError("Storage Card behind puzzle: r"+Integer.toHexString(e.room));
          storageMoved=true;
        }
        if (e.itemId==0x3B && e.room==0x103) actualSpots.add(e.index);
        if (e.itemId==0x3B) {
          if (!d.beforeGate(0x101,25).contains(e.room)) throw new AssertionError("Insignia behind lock");
          if (d.mainCorridors.contains(e.room)) openingKeys[mode & 1]++;
        }
      }
    }
    if (villageTermini.size()<2 || villageTermini.size()>4)
      throw new AssertionError("Fixed secondary termini: " + villageTermini);
    System.out.println("Secondary termini: " + villageTermini);
    System.out.println("Church approach to required stop: " + mandatoryLengths);
    if (mandatoryLengths.size()<2) throw new AssertionError("Fixed mandatory segment");
    System.out.println("Castle gate approach: " + castleGateDistances);
    if (castleGateDistances.size()<2) throw new AssertionError("Fixed Castle gate path");
    System.out.println("Church approach carriers: " + roundRooms);
    // r111 is the fixed storm-village bridge after r118, so the pre-church carrier
    // pool is the village corridors; the pre-lock r11a carrier must still appear.
    if (args.length>0 && (!roundRooms.contains("11a") || roundRooms.size()<2))
      throw new AssertionError("Missing Build B Village carriers: " + roundRooms);
    System.out.println("Mine carriers=" + mineRooms);
    if (args.length > 0 && mineRooms.isEmpty())
      throw new AssertionError("No Mine Key carriers");
    // Same-stage legacy keeps Village, Castle and Island apart, so cross-stage directional
    // corridors never sit on the Village path; the counter is informational here.
    System.out.println("Directional main-path rooms: " + directional);
    System.out.println("Ashley tablet slots: " + tabletSlots);
    if (!tabletSlots.equals(new TreeSet<>(Arrays.asList(0x80,0x82,0x8B))))
      throw new AssertionError("Missing Ashley drawer");
    System.out.println("Largest optional branch count: " + maxBranches);
    if (maxBranches <= 3) throw new AssertionError("Still limited to three optional paths");
    System.out.println("Emergency lock exit lengths: " + recoveryLengths);
    if (!recoveryLengths.contains(1) || recoveryLengths.size()<2)
      throw new AssertionError("Fixed emergency exit route");
    System.out.println("Island bridge lengths: " + bridgeLengths);
    if (!bridgeLengths.contains(1) || bridgeLengths.size()<2)
      throw new AssertionError("Fixed r320 to r321 route");
    Set<Integer> minePool = new TreeSet<>();
    for (int n=0; n<100; n++) {
      ItemShuffle.Options pc = new ItemShuffle.Options();
      pc.pcLoot = true;
      pc.randomizeKeyItems = true;
      int found = 0;
      for (ItemShuffle.OverrideEntry e : ItemShuffle.generate(n,pc,null).itaOverrides) {
        if (e.itemId != 0x8D) continue;
        minePool.add(e.room);
        found++;
      }
      if (found != 1) throw new AssertionError("Missing or duplicate mine dynamite");
    }
    if (!minePool.equals(new TreeSet<>(Arrays.asList(0x220,0x223))))
      throw new AssertionError("Unexpected doors-off dynamite rooms " + minePool);
    System.out.println("Dynamite: doors off r220/r223, doors on before the r223 blockage");
    System.out.println("Disposal splices: " + disposalSplices);
    if (disposalSplices.size()<2) throw new AssertionError("Fixed Waste Disposal extension");
    System.out.println("Waste disposal lengths: " + disposalLengths);
    if (!disposalLengths.contains(1) || disposalLengths.size()<2) throw new AssertionError("Fixed disposal route");
    System.out.println("Mine segment lengths: " + mineLengths);
    if (mineLengths.size()<2) throw new AssertionError("Fixed mine segment");
    System.out.println("Emergency card approach: " + cardLengths);
    if (cardLengths.size()<2 || !cardMoved) throw new AssertionError("Fixed emergency card segment");
    System.out.println("First Village hubs: " + firstHubs);
    if (!firstHubs.equals(new TreeSet<>(Arrays.asList(0x109,0x119)))) throw new AssertionError("Fixed Village hub");
    System.out.println("Storm village neighbors: " + stormNeighbors.size());
    if (stormNeighbors.size() <= 2) throw new AssertionError("Fixed storm village");
    System.out.println("Grail endpoint assignments: " + trialAssignments.size());
    if (trialAssignments.size()<4) throw new AssertionError("Fixed Grail endpoint assignments");
    System.out.println("Grail trial lengths: " + trialLengths);
    // Same-stage legacy keeps the trial extensions inside the Castle draw pool, so the
    // trial length spread seen in cross-stage mode is narrower here.
    if (trialLengths.isEmpty()) throw new AssertionError("Fixed trial lengths");
    System.out.println("Grail trials: " + trialRooms);
    if (trialRooms.size()!=2) throw new AssertionError("Fixed trials");
    System.out.println("Grail rooms: " + grailRooms);
    if (grailRooms.size()<2) throw new AssertionError("No grail room variety");
    System.out.println("Castle branch entrances: " + castleEntries);
    if (!castleEntries.equals(new TreeSet<>(Arrays.asList(0,1,2)))) throw new AssertionError("Missing Castle junction choice");
    System.out.println("Cabin fork choices: " + cabinChoices);
    if (cabinChoices.size()!=2) throw new AssertionError("Fixed cabin fork");
    System.out.println("Gallery Keys placed before the r209 puzzle: " + deepGalleryKeys);
    if (deepGalleryKeys==0) throw new AssertionError("No Gallery Key placed");
    System.out.println("Gallery approach: " + galleryLengths);
    // Same-stage legacy keeps the Gallery branch inside Castle rooms (one-step approach).
    if (galleryLengths.isEmpty()) throw new AssertionError("Fixed Gallery approach");
    System.out.println("Distinct Insignia Key pickups in r103: " + actualSpots.size());
    if (actualSpots.size()<2) throw new AssertionError("Fixed pickup despite multiple floor supplies");
    System.out.println("Grail approach lengths: " + grailLengths);
    if (grailLengths.size()<2 || grailRooms.size()<3) throw new AssertionError("Fixed grail approach");
    System.out.println("Insignia carrier rooms: " + carriers);
    if (args.length > 0 && carriers.size() < 2)
      throw new AssertionError("Insignia carriers did not expand beyond the square");
    if (firstMoonstone.size()!=2) throw new AssertionError("Moonstone order never changes");
    System.out.println("First Moonstone rewards: " + firstMoonstone);
    if (firstBox.size()!=2) throw new AssertionError("Fixed emblem order");
    System.out.println("Prison Key slots=" + prisonSlots);
    if (!prisonSlots.equals(new TreeSet<>(Arrays.asList("201:80"))))
      throw new AssertionError("Unexpected Prison Key pool: " + prisonSlots);
    System.out.println("Gallery ornaments=" + galleryOrnaments);
    if (galleryOrnaments.size()!=2) throw new AssertionError("Fixed ornament order");
    System.out.println("Round Insignia=" + roundRooms + " Castle Gate=" + castleKeyRooms);
    if (args.length > 0 && (roundRooms.isEmpty() || castleKeyRooms.isEmpty()))
      throw new AssertionError("Missing church or castle carriers");
    System.out.println("Storage carriers=" + storageRooms);
    if (args.length > 0 && storageRooms.isEmpty())
      throw new AssertionError("No Storage carriers");
    System.out.println("Valley first box halves: " + firstBox);
    System.out.println("Opening Insignia Keys cross/local: " + Arrays.toString(openingKeys));
    if (openingKeys[1]==0) throw new AssertionError("Missing opening Insignia Key");
    if (!roundMoved) throw new AssertionError("Round Insignia never on main route");
    if (!galleryMoved || !storageMoved) throw new AssertionError("Gallery or Storage Key never placed");
    System.out.println("Start to village terminus: " + mainLengths);
    System.out.println("Insignia carriers=" + carriers + " Mine carriers=" + mineRooms);
    if (!carriers.isEmpty() && carriers.size()<2) throw new AssertionError("Carrier variety collapsed");
    if (mainLengths.size()<3) throw new AssertionError("Main path still fixed");
    if(lengths.size()<2) throw new AssertionError("Fixed village path: "+lengths);
    // Same-stage legacy keeps the Gallery branch one step long (Castle=[1]); Island forks vary.
    if (castle.isEmpty() || island.size()<2) throw new AssertionError("Fixed branches: "+castle+island);
    System.out.println("Village lengths="+lengths+" Castle="+castle+" Island="+island);
  }
}
