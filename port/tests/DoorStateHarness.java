package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Regression fixtures for the PC Build B door state model (route-generator stage 1).
 * Run after check_ui_java.py compiles the deal classes:
 *   javac -cp .harness/uijavac/classes -d .harness/uijavac/classes \
 *       CE4-fork/port/tests/DoorStateHarness.java
 *   java -cp .harness/uijavac/classes com.ast.re4decomp.DoorStateHarness
 */
public class DoorStateHarness {
  private static final class CountingRandom extends Random {
    private static final long serialVersionUID = 1L;
    int calls;
    int lastBound = -1;
    final int value;

    CountingRandom(int value) { this.value = value; }

    @Override public int nextInt(int bound) {
      calls++;
      lastBound = bound;
      if (bound <= 0) throw new IllegalArgumentException("bound " + bound);
      return value % bound;
    }
  }

  private static void check(boolean ok, String message) {
    if (!ok) throw new AssertionError(message);
  }

  private static void testAbcAndRestrictions() {
    DoorState s = DoorState.empty();
    DoorState.Room plain = s.addRoom(0x700, false, null, null);
    DoorState.Door a = s.addDoor(plain, 2);
    DoorState.Door b = s.addDoor(plain, 2);
    DoorState.Door c = s.addDoor(plain, 7);
    CountingRandom rnd = new CountingRandom(0);
    DoorState.Door picked = s.selectEligibleDoor(plain, a, false, rnd);
    check(picked == b, "unrestricted ABC must keep B (same event) and pick B");
    check(rnd.calls == 1 && rnd.lastBound == 2, "unrestricted ABC must draw Next(2)");

    DoorState.Room noRecord = s.addRoom(0x701, true, null, null);
    DoorState.Door na = s.addDoor(noRecord, 2);
    DoorState.Door nb = s.addDoor(noRecord, 2);
    s.addDoor(noRecord, 7);
    rnd = new CountingRandom(0);
    picked = s.selectEligibleDoor(noRecord, na, false, rnd);
    check(picked == nb && rnd.calls == 1 && rnd.lastBound == 2,
        "one-way room with no restriction record must stay unfiltered");

    DoorState.Room restricted = s.addRoom(0x702, true, new int[]{2}, new int[0]);
    DoorState.Door ra = s.addDoor(restricted, 2);
    DoorState.Door rb = s.addDoor(restricted, 2);
    s.addDoor(restricted, 7);
    rnd = new CountingRandom(0);
    picked = s.selectEligibleDoor(restricted, ra, false, rnd);
    check(picked == rb, "source allowlist [2] must leave B only");
    check(rnd.calls == 1 && rnd.lastBound == 1, "one candidate still calls Next(1)");
    int before = rnd.calls;
    picked = s.selectEligibleDoor(restricted, ra, true, rnd);
    check(picked == null && rnd.calls == before,
        "empty destination allowlist must return null without drawing");
    check(restricted.available.size() == 3 && restricted.used.isEmpty()
        && restricted.blocked.isEmpty(), "selector must not remove candidates or bookkeep");
    check(s.changedDoors().isEmpty(), "selector must not write a two-way link");

    DoorState.Room flipped = s.addRoom(0x703, true, new int[0], new int[]{7});
    DoorState.Door fa = s.addDoor(flipped, 2);
    s.addDoor(flipped, 2);
    DoorState.Door fc = s.addDoor(flipped, 7);
    rnd = new CountingRandom(0);
    picked = s.selectEligibleDoor(flipped, fa, false, rnd);
    check(picked == null && rnd.calls == 0,
        "empty source allowlist must differ from empty destination: null, no draw");
    picked = s.selectEligibleDoor(flipped, fa, true, rnd);
    check(picked == fc && rnd.calls == 1 && rnd.lastBound == 1,
        "destination allowlist [7] must select C after one Next(1)");
    check(flipped.available.size() == 3 && s.changedDoors().isEmpty(),
        "empty source/destination fixture must not remove candidates or link");

    DoorState.Room one = s.addRoom(0x704, false, null, null);
    DoorState.Door only = s.addDoor(one, 5);
    rnd = new CountingRandom(0);
    picked = s.selectEligibleDoor(one, null, false, rnd);
    check(picked == only && rnd.calls == 1 && rnd.lastBound == 1,
        "single available door must still draw Next(1)");
  }

  private static void testCatalogAndSampleLinkFacts() {
    DoorState s = DoorState.fromCatalog();
    check(s.doors().size() == DoorCatalog.PAIRS.length * 2, "catalog door count");
    check(s.changedDoors().isEmpty(), "catalog starts with every door unchanged/vanilla");
    for (DoorState.Door door : s.doors()) {
      check(s.vanilla(door) != null && s.destination(door) == s.vanilla(door),
          "catalog destination map must start at vanilla for " + door.key());
      check(s.vanilla(s.vanilla(door)) == door, "catalog vanilla pair not reciprocal");
    }

    DoorState.Door r101_25 = s.find(0x101, 25);
    DoorState.Door r20a_0 = s.find(0x20A, 0);
    check(r101_25 != null && r20a_0 != null, "sample cleanup pair must exist in catalog");
    check(DoorParity.keyLocked(0x101, 25), "r101:25 must be a reserved key source door");
    check(!DoorParity.pcSource(0x101, 25) && DoorParity.pcCleanupSource(0x101, 25),
        "reserved key door excluded from draws but still cleanup-linkable");
    check(!DoorState.drawSource(r101_25), "reserved key door is not a random draw source");
    check(DoorState.cleanupLinkAllowed(r101_25, r20a_0)
        && !DoorState.pathLinkAllowed(r101_25, r20a_0),
        "source-source sample pair is cleanup-only, not a path allowlist pair");
    check(s.createTwoWayLink(r101_25, r20a_0),
        "source-source sample pair must be linkable by the primitive");
    check(s.destination(r101_25) == r20a_0 && s.destination(r20a_0) == r101_25,
        "successful link must be reciprocal");
    check(s.isChanged(r101_25) && s.isChanged(r20a_0), "linked doors must be changed");
    check(s.room(0x101).available.contains(r101_25)
        && s.room(0x20A).available.contains(r20a_0)
        && s.room(0x101).used.isEmpty(), "CreateTwoWayLink must not move availability");

    DoorState.Door r30d_1 = s.find(0x30D, 1);
    DoorState.Door r203_0 = s.find(0x203, 0);
    check(r30d_1 != null && r203_0 != null, "reserved key sample pair must exist");
    check(!DoorParity.pcSource(0x30D, 1) && DoorParity.pcCleanupSource(0x30D, 1),
        "r30d:1 reservation semantics");
    check(DoorState.pathLinkAllowed(r30d_1, r203_0) && !DoorState.drawSource(r30d_1),
        "reserved key source is legal for a required/path link but not a random draw");
    check(s.createTwoWayLink(r30d_1, r203_0), "reserved key door must be linkable");
    check(s.destination(r30d_1) == r203_0 && s.destination(r203_0) == r30d_1,
        "reserved key link must be reciprocal");
  }

  private static void testReturnGateAndBypass() {
    DoorState noReturn = DoorState.empty();
    DoorState.Room roomA = noReturn.addRoom(0x10B, false, null, null);
    DoorState.Door missingSource = noReturn.addDoor(roomA, 6);
    DoorState.Room okRoom = noReturn.addRoom(0x101, false, null, null);
    DoorState.Door ok = noReturn.addDoor(okRoom, 0);
    DoorState.Room roomB = noReturn.addRoom(0x312, false, null, null);
    DoorState.Door missingDest = noReturn.addDoor(roomB, 0);
    check(DoorParity.noReturn(0x10B, 6) && DoorParity.noReturn(0x312, 0),
        "US no-return sockets must be listed");
    check(!noReturn.createTwoWayLink(missingSource, ok),
        "missing source Return data must refuse the link");
    check(noReturn.changedDoors().isEmpty() && noReturn.destination(ok) == ok,
        "refused source link must leave destination map unchanged");
    check(!noReturn.createTwoWayLink(ok, missingDest),
        "missing destination Return data must refuse the link");
    check(noReturn.changedDoors().isEmpty() && noReturn.destination(ok) == ok
        && noReturn.destination(missingDest) == missingDest,
        "refused destination link must leave destination map unchanged");

    int[][] expectedMissing = {
      {0x10B, 6}, {0x10E, 4}, {0x10E, 5}, {0x214, 8}, {0x215, 2},
      {0x217, 7}, {0x312, 0}, {0x312, 1}, {0x331, 2},
    };
    for (int[] row : expectedMissing) {
      check(DoorParity.noReturn(row[0], row[1]),
          "missing US no-return socket r" + Integer.toHexString(row[0]) + ":" + row[1]);
    }
    check(!DoorParity.noReturn(0x21D, 12) && !DoorParity.noReturn(0x221, 0)
        && !DoorParity.noReturn(0x326, 0),
        "stale duplicate PC events must not mark linkable US sockets");

    DoorState bypass = DoorState.fromCatalog();
    DoorState.Door source = bypass.find(0x101, 1);
    DoorState.Door destination = bypass.find(0x332, 0);
    check(source != null && destination != null, "bypass sample sockets must exist");
    DoorState.Door vanilla = bypass.vanilla(destination);
    check(vanilla != null && vanilla.room == 0x331 && vanilla.area == 1,
        "r332:0 vanilla destination must be r331:1");
    check(bypass.createTwoWayLink(source, destination),
        "r332:0 bypass must still update the source side");
    check(bypass.destination(source) == destination && bypass.isChanged(source),
        "bypass source update");
    check(bypass.destination(destination) == vanilla && !bypass.isChanged(destination),
        "bypass must skip the destination-side update");
  }

  private static void testBookkeeping() {
    DoorState s = DoorState.empty();
    DoorState.Room r1 = s.addRoom(0x710, false, null, null);
    DoorState.Room r2 = s.addRoom(0x711, false, null, null);
    DoorState.Door a = s.addDoor(r1, 0);
    DoorState.Door b = s.addDoor(r1, 1);
    DoorState.Door c = s.addDoor(r2, 0);
    s.markUsed(a);
    check(!r1.available.contains(a) && r1.used.contains(a) && r2.available.contains(c),
        "markUsed must move only the chosen door");
    s.markBlocked(b);
    check(!r1.available.contains(b) && r1.blocked.contains(b) && r1.used.contains(a),
        "markBlocked must quarantine only the chosen door");
    check(s.changedDoors().isEmpty() && s.destination(a) == a && s.destination(b) == b,
        "bookkeeping must not write a reciprocal transition");
  }

  private static void testParityTables() {
    check(DoorParity.isOneWay(0x101) && !DoorParity.isOneWay(0x103),
        "one-way table membership");
    check(Arrays.equals(DoorParity.oneWaySourceAreas(0x101), new int[]{2, 25}),
        "r101 source allowlist");
    check(Arrays.equals(DoorParity.oneWayDestinationAreas(0x101), new int[]{0}),
        "r101 destination allowlist");
    check(DoorParity.oneWaySourceAreas(0x103) == null, "regular room has no one-way record");
    check(DoorParity.returnBypass(0x332, 0) && !DoorParity.returnBypass(0x331, 1),
        "ReturnBypassIdentifiers is r332:0 only");
    check(DoorParity.ignoredSource(0x10E, 4) && !DoorParity.pcSource(0x10E, 4)
        && !DoorParity.pcCleanupSource(0x10E, 4),
        "ignored self-teleport events stay out of both draw and cleanup sources");
    check(DoorParity.keyLocked(0x30D, 1) && !DoorParity.pcSource(0x30D, 1)
        && DoorParity.pcCleanupSource(0x30D, 1),
        "key-locked source doors are excluded from draws but cleanup-linkable");
    check(DoorParity.pcDestination(0x203, 0) && !DoorParity.pcSource(0x203, 0),
        "one-way destination-only event");
  }

  private static void testDependencyCleanup() {
    DoorState s = DoorState.empty();
    DoorState.Room required = s.addRoom(0x720, false, null, null);
    DoorState.Door requiredOne = s.addDoor(required, 1);
    DoorState.Door requiredFive = s.addDoor(required, 5);
    DoorState.Room dependent = s.addRoom(0x721, false, null, null);
    s.addDoor(dependent, 1);
    DoorState.Room pruned = s.addRoom(0x723, false, null, null);
    s.addDoor(pruned, 0);
    s.addDoor(pruned, 7);
    DoorState.Room mainOnly = s.addRoom(0x724, false, null, null);
    s.addDoor(mainOnly, 0);

    Set<Integer> main = new HashSet<>(Arrays.asList(0x724));
    Set<Integer> reserved = new HashSet<>(Arrays.asList(0x720, 0x721));
    List<DoorState.Dependency> deps = new ArrayList<>();
    deps.add(new DoorState.Dependency(0x720, 0x721, "prefixIgnored:1"));
    List<Integer> onlyRooms = new ArrayList<>(Arrays.asList(0x720, 0x723, 0x724, 0x799));
    DoorState.CleanupResult result =
        s.applyDependencyCleanup(main, reserved, deps, onlyRooms);
    check(result.dependencyDoorsRemoved == 1, "164 dependency must remove one available door");
    check(required.available.size() == 1 && required.available.get(0) == requiredFive,
        "164 dependency must remove only the matching event, not every door");
    check(!required.available.contains(requiredOne) && required.used.isEmpty(),
        "164 dependency removal is not a used-door move");
    check(result.sparedReservedRooms == 1, "164 reserved-only room must be spared");
    check(result.prunedRooms == 1 && result.prunedDoors == 2 && pruned.available.isEmpty(),
        "164 room in neither set must have AvailableDoors cleared");
    check(pruned.used.isEmpty() && pruned.blocked.isEmpty()
        && pruned.available.isEmpty(), "164 prune must not delete the room or write links");
    check(result.keptMainRooms == 1 && mainOnly.available.size() == 1,
        "164 main-path room must be kept");
    check(result.skippedUnknownRooms == 1, "164 unknown room must be skipped");
    check(s.changedDoors().isEmpty(), "164 cleanup must not write reciprocal links");

    DoorState moved = DoorState.empty();
    DoorState.Room req2 = moved.addRoom(0x720, false, null, null);
    DoorState.Door keepDoor = moved.addDoor(req2, 1);
    DoorState.Room dep2 = moved.addRoom(0x721, false, null, null);
    moved.addDoor(dep2, 1);
    Set<Integer> mainWithDependent = new HashSet<>(Arrays.asList(0x721));
    Set<Integer> reserved2 = new HashSet<>(Arrays.asList(0x720, 0x721));
    List<DoorState.Dependency> deps2 = new ArrayList<>();
    deps2.add(new DoorState.Dependency(0x720, 0x721, "r720:1"));
    DoorState.CleanupResult movedResult = moved.applyDependencyCleanup(
        mainWithDependent, reserved2, deps2, new ArrayList<Integer>());
    check(movedResult.dependencyDoorsRemoved == 0 && req2.available.contains(keepDoor),
        "164 moving dependent onto main path must prevent the removal");

    DoorState malformed = DoorState.empty();
    DoorState.Room dup = malformed.addRoom(0x725, false, null, null);
    DoorState.Door firstTwo = malformed.addDoor(dup, 2);
    DoorState.Door secondTwo = malformed.addDoor(dup, 2);
    DoorState.Door five = malformed.addDoor(dup, 5);
    Set<Integer> dupMain = new HashSet<>(Arrays.asList(0x725, 0x998));
    List<DoorState.Dependency> bad = new ArrayList<>();
    bad.add(new DoorState.Dependency(0x725, 0x799, "bad"));
    bad.add(new DoorState.Dependency(0x725, 0x799, "prefixIgnored:2"));
    bad.add(new DoorState.Dependency(0x725, 0x799, "r725:notAnInt"));
    bad.add(new DoorState.Dependency(0x725, 0x799, "a:2:extra"));
    bad.add(new DoorState.Dependency(0x998, 0x799, "x:5"));
    DoorState.CleanupResult badResult = malformed.applyDependencyCleanup(
        dupMain, new HashSet<Integer>(), bad, new ArrayList<Integer>());
    check(badResult.malformedIdentifiers == 3, "164 malformed identifiers must be skipped");
    check(badResult.dependencyDoorsRemoved == 1, "164 valid identifier removes one match");
    check(dup.available.size() == 2 && dup.available.contains(secondTwo)
        && dup.available.contains(five) && !dup.available.contains(firstTwo),
        "164 duplicate event numbers lose exactly one matching door");
    check(badResult.skippedUnknownRooms == 1, "164 unknown required room is skipped");
  }

  private static void testMandatoryBranches() {
    // Empty segment pool: direct link using the destination's first available door.
    DoorState directState = DoorState.empty();
    DoorState.Room dest = directState.addRoom(0x750, false, null, null);
    dest.singleDoor = true;
    DoorState.Door destDoor = directState.addDoor(dest, 3);
    DoorState.Room finalRoom = directState.addRoom(0x751, false, null, null);
    DoorState.Door finalDoor = directState.addDoor(finalRoom, 4);
    CountingRandom directRandom = new CountingRandom(0);
    DoorState.MandatoryOptions direct = new DoorState.MandatoryOptions(directRandom);
    direct.mainPathLength = 14;
    direct.candidateRoomsLeadingToSaddler.add(0x750);
    direct.singleDoorRooms.add(dest);
    direct.reservedSourceDoors.add(finalDoor);
    DoorState.MandatoryResult directResult = directState.createMandatoryStraightPaths(direct);
    check(directResult.directLinks == 1 && directResult.completedBranches == 0,
        "175 empty segment pool must take the direct-link path");
    check(directResult.nextBranchNumber == 2, "175 direct link increments branch number");
    check(directState.destination(finalDoor) == destDoor
        && directState.destination(destDoor) == finalDoor, "175 direct link is reciprocal");
    check(!finalRoom.available.contains(finalDoor) && finalRoom.used.contains(finalDoor),
        "175 direct link moves reserved final door to used");
    check(!dest.available.contains(destDoor) && dest.used.contains(destDoor)
        && !direct.singleDoorRooms.contains(dest), "175 direct link consumes terminus room");
    check(directRandom.calls == 2, "175 direct path does not draw a segment count");

    // Nonempty segment pool but no eligible start door: abandon after consuming final door.
    DoorState noStartState = DoorState.empty();
    DoorState.Room noStartDest = noStartState.addRoom(0x750, false, null, null);
    noStartDest.singleDoor = true;
    DoorState.Door noStartDestDoor = noStartState.addDoor(noStartDest, 3);
    DoorState.Room noStartFinal = noStartState.addRoom(0x751, false, null, null);
    DoorState.Door noStartFinalDoor = noStartState.addDoor(noStartFinal, 4);
    DoorState.Room segment = noStartState.addRoom(0x752, false, null, null);
    noStartState.addDoor(segment, 0);
    noStartState.addDoor(segment, 1);
    CountingRandom noStartRandom = new CountingRandom(0);
    DoorState.MandatoryOptions noStart = new DoorState.MandatoryOptions(noStartRandom);
    noStart.mainPathLength = 14;
    noStart.candidateRoomsLeadingToSaddler.add(0x750);
    noStart.singleDoorRooms.add(noStartDest);
    noStart.reservedSourceDoors.add(noStartFinalDoor);
    DoorState.MandatoryResult noStartResult =
        noStartState.createMandatoryStraightPaths(noStart);
    check(noStartResult.abandonedNoStart == 1 && noStartResult.nextBranchNumber == 2,
        "175 empty eligible start-door list abandons segment and increments branch number");
    check(!noStartFinal.available.contains(noStartFinalDoor)
        && noStartFinal.used.contains(noStartFinalDoor), "175 final door consumed before start check");
    check(noStartDest.available.contains(noStartDestDoor)
        && noStart.singleDoorRooms.contains(noStartDest), "175 abandon leaves destination untouched");
    check(noStartState.changedDoors().isEmpty(), "175 abandon must not write a link");
    check(noStartRandom.calls == 3, "175 start failure drew lead, final and segment count");

    // No auxiliary door on the reserved room: segment link exists, then path compromised.
    DoorState noAuxState = DoorState.empty();
    DoorState.Room noAuxDest = noAuxState.addRoom(0x750, false, null, null);
    noAuxDest.singleDoor = true;
    DoorState.Door noAuxDestDoor = noAuxState.addDoor(noAuxDest, 3);
    DoorState.Room noAuxFinal = noAuxState.addRoom(0x751, false, null, null);
    noAuxFinal.singleDoor = true;
    DoorState.Door noAuxFinalDoor = noAuxState.addDoor(noAuxFinal, 4);
    DoorState.Room sourceRoom = noAuxState.addRoom(0x752, false, null, null);
    DoorState.Door sourceDoor = noAuxState.addDoor(sourceRoom, 0);
    noAuxState.addDoor(sourceRoom, 1);
    DoorState.Room candidateRoom = noAuxState.addRoom(0x753, false, null, null);
    DoorState.Door candidateEntry = noAuxState.addDoor(candidateRoom, 0);
    DoorState.Door candidateExit = noAuxState.addDoor(candidateRoom, 1);
    CountingRandom noAuxRandom = new CountingRandom(1);
    DoorState.MandatoryOptions noAux = new DoorState.MandatoryOptions(noAuxRandom);
    noAux.mainPathLength = 14;
    noAux.candidateRoomsLeadingToSaddler.add(0x750);
    noAux.singleDoorRooms.add(noAuxDest);
    noAux.reservedSourceDoors.add(noAuxFinalDoor);
    noAux.eligibleSourceRooms.add(sourceRoom);
    noAux.pathDoorPool.add(sourceDoor);
    DoorState.MandatoryResult noAuxResult =
        noAuxState.createMandatoryStraightPaths(noAux);
    check(noAuxResult.abandonedNoAuxDoor == 1 && noAuxResult.nextBranchNumber == 2,
        "175 missing auxiliary door must abandon branch");
    check(noAuxResult.segmentLinks == 1
        && noAuxState.destination(sourceDoor) == candidateExit
        && noAuxState.destination(candidateExit) == sourceDoor,
        "175 segment link made before auxiliary failure remains");
    check(noAuxState.destination(candidateEntry) == candidateEntry
        && noAuxState.destination(noAuxFinalDoor) == noAuxFinalDoor
        && noAuxDest.available.contains(noAuxDestDoor), "175 auxiliary failure rolls nothing back");
    check(noAuxRandom.calls == 7, "175 auxiliary failure draw count");

    // Terminus has no available door after the auxiliary link consumes its only door.
    DoorState noFinalState = DoorState.empty();
    DoorState.Room noFinalDest = noFinalState.addRoom(0x750, false, null, null);
    noFinalDest.singleDoor = true;
    DoorState.Door noFinalDoor = noFinalState.addDoor(noFinalDest, 4);
    DoorState.Door noFinalOther = noFinalState.addDoor(noFinalDest, 5);
    DoorState.Room noFinalSource = noFinalState.addRoom(0x752, false, null, null);
    DoorState.Door noFinalSourceDoor = noFinalState.addDoor(noFinalSource, 0);
    noFinalState.addDoor(noFinalSource, 1);
    CountingRandom noFinalRandom = new CountingRandom(0);
    DoorState.MandatoryOptions noFinal = new DoorState.MandatoryOptions(noFinalRandom);
    noFinal.mainPathLength = 14;
    noFinal.candidateRoomsLeadingToSaddler.add(0x750);
    noFinal.singleDoorRooms.add(noFinalDest);
    noFinal.reservedSourceDoors.add(noFinalDoor);
    noFinal.eligibleSourceRooms.add(noFinalSource);
    noFinal.pathDoorPool.add(noFinalSourceDoor);
    DoorState.MandatoryResult noFinalResult =
        noFinalState.createMandatoryStraightPaths(noFinal);
    check(noFinalResult.abandonedNoFinalDoor == 1 && noFinalResult.nextBranchNumber == 2,
        "175 terminus with no door abandons after auxiliary link");
    check(noFinalState.destination(noFinalSourceDoor) == noFinalOther
        && noFinalState.destination(noFinalOther) == noFinalSourceDoor,
        "175 auxiliary link remains when final link is skipped");
    check(noFinalState.destination(noFinalDoor) == noFinalDoor
        && noFinalDest.available.isEmpty(), "175 final link must not be made");
    check(noFinal.singleDoorRooms.contains(noFinalDest), "175 failed final link keeps terminus pool entry");

    // Full successful branch: segment link, auxiliary link, final link.
    DoorState okState = DoorState.empty();
    DoorState.Room okDest = okState.addRoom(0x750, false, null, null);
    okDest.singleDoor = true;
    DoorState.Door okDestDoor = okState.addDoor(okDest, 3);
    DoorState.Room okFinal = okState.addRoom(0x751, false, null, null);
    okFinal.singleDoor = true;
    DoorState.Door okFinalDoor = okState.addDoor(okFinal, 4);
    DoorState.Door okAuxDoor = okState.addDoor(okFinal, 5);
    DoorState.Room okCandidate = okState.addRoom(0x752, false, null, null);
    DoorState.Door okEntry = okState.addDoor(okCandidate, 0);
    DoorState.Door okExit = okState.addDoor(okCandidate, 1);
    DoorState.Room okSource = okState.addRoom(0x753, false, null, null);
    DoorState.Door okSourceDoor = okState.addDoor(okSource, 0);
    okState.addDoor(okSource, 1);
    CountingRandom okRandom = new CountingRandom(0);
    DoorState.MandatoryOptions ok = new DoorState.MandatoryOptions(okRandom);
    ok.mainPathLength = 14;
    ok.candidateRoomsLeadingToSaddler.add(0x750);
    ok.singleDoorRooms.add(okDest);
    ok.reservedSourceDoors.add(okFinalDoor);
    ok.eligibleSourceRooms.add(okSource);
    ok.pathDoorPool.add(okSourceDoor);
    DoorState.MandatoryResult okResult = okState.createMandatoryStraightPaths(ok);
    check(okResult.completedBranches == 1 && okResult.directLinks == 0
        && okResult.segmentLinks == 1 && okResult.nextBranchNumber == 2,
        "175 full mandatory branch completes");
    check(okState.destination(okSourceDoor) == okEntry
        && okState.destination(okEntry) == okSourceDoor, "175 segment link");
    check(okState.destination(okExit) == okAuxDoor
        && okState.destination(okAuxDoor) == okExit, "175 auxiliary link");
    check(okState.destination(okFinalDoor) == okDestDoor
        && okState.destination(okDestDoor) == okFinalDoor, "175 final link");
    check(!ok.singleDoorRooms.contains(okDest) && !okFinal.available.contains(okFinalDoor)
        && !okFinal.available.contains(okAuxDoor) && okFinal.used.contains(okFinalDoor)
        && okFinal.used.contains(okAuxDoor), "175 success bookkeeping");
    check(okDest.used.contains(okDestDoor) && okCandidate.used.contains(okEntry)
        && okCandidate.used.contains(okExit), "175 destination and segment rooms moved to used");

    // Destination unavailable/already linked: skip and do not increment branch number.
    DoorState skipState = DoorState.empty();
    DoorState.Room emptyDest = skipState.addRoom(0x750, false, null, null);
    emptyDest.singleDoor = true;
    DoorState.Room skipFinal = skipState.addRoom(0x751, false, null, null);
    DoorState.Door skipFinalDoor = skipState.addDoor(skipFinal, 4);
    CountingRandom skipRandom = new CountingRandom(0);
    DoorState.MandatoryOptions skip = new DoorState.MandatoryOptions(skipRandom);
    skip.mainPathLength = 14;
    skip.candidateRoomsLeadingToSaddler.add(0x750);
    skip.singleDoorRooms.add(emptyDest);
    skip.reservedSourceDoors.add(skipFinalDoor);
    DoorState.MandatoryResult skipResult = skipState.createMandatoryStraightPaths(skip);
    check(skipResult.destinationsSkipped == 1 && skipResult.nextBranchNumber == 1,
        "175 unavailable destination skips without branch increment");
    check(skip.reservedSourceDoors.contains(skipFinalDoor)
        && skipFinal.available.contains(skipFinalDoor)
        && skipState.changedDoors().isEmpty(), "175 unavailable destination changes nothing");
    check(skipRandom.calls == 1, "175 unavailable destination stops before final door draw");

    DoorState noneState = DoorState.empty();
    DoorState.Room noneDest = noneState.addRoom(0x750, false, null, null);
    noneDest.singleDoor = true;
    DoorState.Door noneDestDoor = noneState.addDoor(noneDest, 3);
    CountingRandom noneRandom = new CountingRandom(0);
    DoorState.MandatoryOptions none = new DoorState.MandatoryOptions(noneRandom);
    none.candidateRoomsLeadingToSaddler.add(0x750);
    none.singleDoorRooms.add(noneDest);
    DoorState.MandatoryResult noneResult = noneState.createMandatoryStraightPaths(none);
    check(noneResult.stoppedForNoReservedDoors && noneResult.nextBranchNumber == 1
        && noneState.changedDoors().isEmpty() && noneDest.available.contains(noneDestDoor),
        "175 empty reserved source pool stops before branch creation");
    check(noneRandom.calls == 1, "175 still drew the leading room before the guard");

    DoorState offState = DoorState.empty();
    DoorState.Room offDest = offState.addRoom(0x750, false, null, null);
    offDest.singleDoor = true;
    offState.addDoor(offDest, 3);
    DoorState.Room offFinal = offState.addRoom(0x751, false, null, null);
    DoorState.Door offFinalDoor = offState.addDoor(offFinal, 4);
    CountingRandom offRandom = new CountingRandom(0);
    DoorState.MandatoryOptions off = new DoorState.MandatoryOptions(offRandom);
    off.enableKeyItemRequired = false;
    off.candidateRoomsLeadingToSaddler.add(0x750);
    off.singleDoorRooms.add(offDest);
    off.reservedSourceDoors.add(offFinalDoor);
    DoorState.MandatoryResult offResult = offState.createMandatoryStraightPaths(off);
    check(offResult.stoppedForKeyItemRequiredOff && !offResult.stoppedForNoReservedDoors
        && offResult.nextBranchNumber == 1 && off.reservedSourceDoors.contains(offFinalDoor)
        && offState.changedDoors().isEmpty() && offRandom.calls == 1,
        "175 Key Item Required off skips after drawing the leading room");
  }

  private static void addUsedDoor(DoorState state, DoorState.Room room, int area) {
    DoorState.Door door = state.addDoor(room, area);
    state.markUsed(door);
    state.usedDoors.add(door);
  }

  private static final int[] BUDGET_TERMINI = {0x10E, 0x11F, 0x20E, 0x40E, 0x104};

  /** Regular source rooms (7 allowed doors total) and optional single-door termini. */
  private static DoorState budgetState(int terminiCount) {
    DoorState state = DoorState.empty();
    DoorState.Room r10a = state.addRoom(0x10A, false, null, null);
    state.addDoor(r10a, 0);
    state.addDoor(r10a, 1);
    addUsedDoor(state, r10a, 7);
    DoorState.Room r11a = state.addRoom(0x11A, false, null, null);
    state.addDoor(r11a, 0);
    state.addDoor(r11a, 1);
    addUsedDoor(state, r11a, 7);
    DoorState.Room r20c = state.addRoom(0x20C, false, null, null);
    state.addDoor(r20c, 0);
    state.addDoor(r20c, 1);
    state.addDoor(r20c, 2);
    addUsedDoor(state, r20c, 7);
    for (int i = 0; i < terminiCount; i++) {
      DoorState.Room single = state.addRoom(BUDGET_TERMINI[i], false, null, null);
      state.addDoor(single, 0);
    }
    return state;
  }

  private static void testShuffledPathRollsAndFinalLink() {
    DoorState state = DoorState.empty();
    DoorState.Room r100 = state.addRoom(0x100, false, null, null);
    state.addDoor(r100, 0);
    DoorState.Room r10a = state.addRoom(0x10A, false, null, null);
    state.addDoor(r10a, 0);
    state.addDoor(r10a, 1);
    DoorState.Room r11a = state.addRoom(0x11A, false, null, null);
    state.addDoor(r11a, 0);
    state.addDoor(r11a, 1);
    DoorState.Room r11f = state.addRoom(0x11F, false, null, null);
    state.addDoor(r11f, 0);
    DoorState.ShuffledOptions options = new DoorState.ShuffledOptions(new CountingRandom(0));
    options.mainPathLength = 2;
    DoorState.ShuffledResult result = state.createShuffledPath(options);
    check(result.eligibleRoomCount == 2 && result.targetPathLength == 2,
        "174 draws min(MainPathLength, eligible count) rooms");
    check(result.protectedCriticalRooms == 0 && result.forcedAnchors == 0,
        "174 fixture has no key rooms or multi-door anchors");
    check(result.selectedEndRoom == 0x11F,
        "174 chooses r11f from {r11f,r212} with Next(2)");
    check(result.mainPathLinks == 2, "174 links the two rolled rooms");
    check(result.pathRoomIds.equals(Arrays.asList(0x100, 0x10A, 0x11A, 0x11F)),
        "174 path holds start, rolled rooms and final end room");
    check(state.destination(state.find(0x100, 0)) == state.find(0x10A, 0)
        && state.destination(state.find(0x10A, 0)) == state.find(0x100, 0),
        "174 first path link is two-way");
    check(state.destination(state.find(0x10A, 1)) == state.find(0x11A, 0)
        && state.destination(state.find(0x11A, 0)) == state.find(0x10A, 1),
        "174 second path link uses the filtered destination doors");
    check(state.destination(state.find(0x11A, 1)) == state.find(0x11F, 0)
        && state.destination(state.find(0x11F, 0)) == state.find(0x11A, 1),
        "174 final link joins the last room to the chosen end room");
    check(result.cleanup != null && result.cleanup.prunedRooms == 0,
        "174 empty dependency table leaves cleanup without pruning");
  }

  private static void testSecondaryBudgetCounts() {
    DoorState state = budgetState(5);
    DoorState.SecondaryOptions options =
        new DoorState.SecondaryOptions(new CountingRandom(0));
    options.enableKeyItemRequired = false;
    options.maxStraightPaths = 3;
    DoorState.SecondaryResult result = state.createSecondaryPaths(options);
    check(result.branchBudget == 2,
        "176 false assignment budget = min(3-1, min(7,5)) = 2");

    state = budgetState(5);
    options = new DoorState.SecondaryOptions(new CountingRandom(0));
    options.enableKeyItemRequired = false;
    options.maxStraightPaths = 3;
    options.enableAssignmentLeon = true;
    result = state.createSecondaryPaths(options);
    check(result.branchBudget == 1,
        "176 true assignment budget = min(3-2, min(7,5)) = 1");

    state = budgetState(2);
    options = new DoorState.SecondaryOptions(new CountingRandom(0));
    options.enableKeyItemRequired = false;
    options.maxStraightPaths = 9;
    result = state.createSecondaryPaths(options);
    check(result.branchBudget == 2,
        "176 terminus count caps the budget = min(9-1, min(7,2)) = 2");
  }

  private static void testSecondaryEmptyTermini() {
    DoorState state = budgetState(0);
    DoorState.SecondaryOptions options =
        new DoorState.SecondaryOptions(new CountingRandom(0));
    options.enableKeyItemRequired = false;
    options.maxStraightPaths = 4;
    DoorState.SecondaryResult result = state.createSecondaryPaths(options);
    check(result.branchBudget == 0, "176 empty terminus list yields a zero budget");
    check(result.branchesAttempted == 0, "176 runs no branch without termini");
    check(result.cleanupPairLinks == 3 && result.cleanupSelfLinks == 1,
        "176 still pairs and self-links the remaining cleanup doors");
  }

  private static void testSecondaryCleanupPairsAndSelfLink() {
    DoorState state = DoorState.empty();
    DoorState.Room r10a = state.addRoom(0x10A, false, null, null);
    state.addDoor(r10a, 0);
    state.addDoor(r10a, 1);
    addUsedDoor(state, r10a, 7);
    DoorState.Room r11a = state.addRoom(0x11A, false, null, null);
    state.addDoor(r11a, 0);
    state.addDoor(r11a, 1);
    addUsedDoor(state, r11a, 7);
    DoorState.Room r20c = state.addRoom(0x20C, false, null, null);
    state.addDoor(r20c, 0);
    addUsedDoor(state, r20c, 7);
    DoorState.SecondaryOptions options =
        new DoorState.SecondaryOptions(new CountingRandom(0));
    options.enableKeyItemRequired = false;
    DoorState.SecondaryResult result = state.createSecondaryPaths(options);
    check(result.branchBudget == 0 && result.branchesAttempted == 0,
        "termini-less fixture runs no branch");
    check(result.cleanupPairLinks == 2 && result.cleanupSelfLinks == 1,
        "four cleanup doors pair twice; the fifth self-links");
    check(state.destination(state.find(0x10A, 0)) == state.find(0x10A, 1)
        && state.destination(state.find(0x10A, 1)) == state.find(0x10A, 0),
        "first cleanup pair links two-way");
    check(state.destination(state.find(0x11A, 0)) == state.find(0x11A, 1)
        && state.destination(state.find(0x11A, 1)) == state.find(0x11A, 0),
        "second cleanup pair links two-way");
    check(state.destination(state.find(0x20C, 0)) == state.find(0x20C, 0),
        "single leftover self-links on its own room/event");
    check(state.room(0x10A).available.isEmpty() && state.room(0x11A).available.isEmpty()
        && state.room(0x20C).available.isEmpty(),
        "cleanup removes paired and self-linked doors from available");
  }

  private static void testSecondaryCleanupSingleRemainder() {
    DoorState state = DoorState.empty();
    DoorState.Room r10a = state.addRoom(0x10A, false, null, null);
    state.addDoor(r10a, 0);
    addUsedDoor(state, r10a, 7);
    DoorState.SecondaryOptions options =
        new DoorState.SecondaryOptions(new CountingRandom(0));
    options.enableKeyItemRequired = false;
    DoorState.SecondaryResult result = state.createSecondaryPaths(options);
    check(result.cleanupPairLinks == 0 && result.cleanupSelfLinks == 1,
        "a one-door remainder takes the separate self-link branch");
    check(state.destination(state.find(0x10A, 0)) == state.find(0x10A, 0),
        "self-link writes the same door at both ends");
  }

  private static void testSecondaryReservedKeyCleanupPair() {
    DoorState state = DoorState.empty();
    // The static 187 dependency r306 -> r303 would block r306 unless r303 is on the path.
    DoorState.Room r303 = state.addRoom(0x303, false, null, null);
    addUsedDoor(state, r303, 0);
    DoorState.Room r306 = state.addRoom(0x306, true, new int[]{4, 5}, new int[]{1, 3});
    state.addDoor(r306, 4);
    state.addDoor(r306, 5);
    addUsedDoor(state, r306, 1);
    DoorState.SecondaryOptions options =
        new DoorState.SecondaryOptions(new CountingRandom(0));
    options.enableKeyItemRequired = false;
    DoorState.SecondaryResult result = state.createSecondaryPaths(options);
    check(result.branchBudget == 0, "no termini leaves a zero budget");
    check(result.cleanupPairLinks == 1 && result.cleanupSelfLinks == 0,
        "two reserved key source doors pair in cleanup without destination filter");
    check(state.destination(state.find(0x306, 4)) == state.find(0x306, 5)
        && state.destination(state.find(0x306, 5)) == state.find(0x306, 4),
        "reserved key cleanup pair is written two-way");
  }

  public static void main(String[] args) {
    testAbcAndRestrictions();
    testCatalogAndSampleLinkFacts();
    testReturnGateAndBypass();
    testBookkeeping();
    testParityTables();
    testDependencyCleanup();
    testMandatoryBranches();
    testShuffledPathRollsAndFinalLink();
    testSecondaryBudgetCounts();
    testSecondaryEmptyTermini();
    testSecondaryCleanupPairsAndSelfLink();
    testSecondaryCleanupSingleRemainder();
    testSecondaryReservedKeyCleanupPair();
    System.out.println(
        "DoorStateHarness: all stage-1, stage-2 and stage-3 door state fixtures passed");
  }
}
