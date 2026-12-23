package com.ast.re4decomp;

import java.util.Arrays;
import java.util.Random;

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

  public static void main(String[] args) {
    testAbcAndRestrictions();
    testCatalogAndSampleLinkFacts();
    testReturnGateAndBypass();
    testBookkeeping();
    testParityTables();
    System.out.println("DoorStateHarness: all stage-1 door state fixtures passed");
  }
}
