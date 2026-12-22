package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.List;

/** PC Build B door restriction tables (DoorRestrictionData) in US GameCube door areas.
 *
 * Source: port/docs/pc-build-b-door-restriction-data.md. PC events map onto US areas through
 * port/docs/pc-build-b-gc-return-crosswalk.md; the remapped rows are marked. Sockets the PC
 * data does not list are US-only seams (see SEAM): the planner still needs them, but the PC
 * randomizer leaves the matching doors on disc.
 */
final class DoorParity {
  /** RegularRoomRestrictions: {room, areas...}. */
  static final int[][] REGULAR = {
    {0x10A, 0, 1}, {0x11A, 0, 1}, {0x20C, 0, 1, 2}, {0x20F, 0, 2}, {0x30B, 0, 1},
    {0x30E, 0, 1}, {0x31D, 4, 5, 8}, {0x103, 0, 1}, {0x107, 0, 1}, {0x109, 0, 1, 3},
    {0x111, 2, 25},                      // PC event 20 is US area 25
    {0x119, 0, 1, 6}, {0x205, 0, 1}, {0x207, 0, 1}, {0x219, 0, 1}, {0x303, 0, 1},
    {0x304, 0, 1}, {0x309, 0, 1}, {0x317, 0, 1}, {0x318, 0, 16}, {0x321, 0, 1},
    {0x325, 0, 1},
    {0x326, 0, 1},                       // PC event 7 is US area 0
    {0x330, 0, 1, 2},
  };

  /** OneWayRoomRestrictions: {room, destination areas..., -1, source areas...}. */
  static final int[][] ONEWAY = {
    {0x11D, 0, -1, 1}, {0x11E, 0, -1, 1},
    {0x101, 0, -1, 2, 25},
    {0x118, 3, -1, 1, 4}, {0x201, 6, -1, 7, 33}, {0x203, 0, -1, 1},
    {0x209, 1, -1, 0}, {0x211, 1, -1, 0, 2, 3, 11}, {0x21A, 0, -1, 14},
    {0x223, 0, -1, 15}, {0x306, 1, 3, -1, 4, 5},
    {0x225, 0, -1, 6, 1},                // PC event 18 is US area 1 (chapter 4-3 exit)
    {0x10B, 0, -1, 6},                   // PC event 8 is US area 6 (chapter 1-3 exit)
    {0x10C, 0, -1, 2}, {0x11C, 0, -1, 1, 2},
    {0x20A, 1, -1, 0, 6},                // PC event 4 is US area 6
    {0x20B, 1, -1, 0},
    {0x20D, 27, -1, 10, 16},             // PC destination 27 has no US socket
    {0x21D, 11, -1, 12},                 // PC event 24 is US area 12
    {0x105, 0, -1, 1}, {0x202, 0, -1, 1},
    {0x204, 3, -1, 0, 4, 24},
    {0x213, 0, -1, 1}, {0x214, 3, -1, 1}, {0x217, 0, -1, 1}, {0x218, 0, -1, 1},
    {0x220, 1, 4, -1, 1, 4}, {0x224, 0, -1, 1}, {0x301, 0, -1, 1},
    {0x305, 5, -1, 0, 1}, {0x311, 8, -1, 0}, {0x31B, 0, -1, 1}, {0x320, 0, -1, 1},
    {0x331, 0, -1, 1}, {0x113, 0, -1, 2}, {0x208, 0, -1, 1},
    {0x30D, 0, -1, 1, 28},               // PC event 26 is US area 28
    {0x316, 0, -1, 1}, {0x31C, 1, -1, 0}, {0x327, 0, -1, 1},
    {0x228, 3, -1, 4},                   // PC events 1/2 are US areas 3/4
    {0x324, 0, -1, 1},
  };

  /** SingleDoorRestrictions: {room, area}. */
  static final int[][] SINGLE = {
    {0x10D, 0}, {0x10E, 0}, {0x11F, 0}, {0x20E, 0}, {0x40E, 0}, {0x100, 0},
    {0x104, 0}, {0x106, 0}, {0x212, 0}, {0x215, 0}, {0x216, 0}, {0x229, 2},
    {0x307, 0}, {0x308, 0},
    {0x312, 28},                         // PC event 26 is US area 28
    {0x112, 1}, {0x210, 1},
    {0x221, 0},                          // PC event 27 is US area 0
  };

  /** US-only sockets outside the PC restriction data: {room, in areas..., -1, out areas...}.
   * These are the reviewed seams the US route needs; every one of them is left vanilla on
   * PC, so treat a rewrite here as a deliberate CE4 adapter, not PC behaviour. */
  static final int[][] SEAM = {
    {0x101, -1, 1},                      // farm return r101:1 (PC source list is 2, 25 only)
    {0x214, 0, -1},                      // passage arrival r214:0 (PC destination is 3; see DEVIATIONS)
    {0x102, 1, -1, 1},                   // tunnel: PC pool has no r102 row
    {0x108, 1, 3, -1, 1, 3},             // graveyard seams (out of PC pool)
    {0x112, 0, -1, 0},                   // US r112 second door to r111:25 (PC single is event 1)
    {0x11B, 0, 2, -1, 0, 2},             // lake dock exits (out of PC pool)
    {0x206, 5, 7, -1, 5, 7},             // Luis room returns (out of PC pool)
    {0x300, 0, -1, 0},                   // chapter 4-4 arrival (out of PC pool)
    {0x30C, 0, 1, -1, 0, 1},             // waste disposal corridor (no PC row)
    {0x31A, 1, -1},                      // r31a single door to r31b:0 (PC pool has no r31a)
    {0x329, 0, -1},                      // emergency lock return (PC leaves r329 vanilla)
  };

  /** Reviewed sockets our symmetric two-way model uses although PC's source/destination
   * split would not accept them. Every one is a concrete adapter choice, not an oversight. */
  static final int[][] DEVIATIONS = {
    {0x214, 0},   // passage arrival: PC uses destination event 3, which is a forced source
                  // pair with r217:1 (RECIPROCAL) and cannot be linked symmetrically
    {0x118, 1},   // lake exit arrival: PC lists r118:1 as a source, r118 destination is 3
    {0x118, 3},   // church departure: PC lists r118:3 as a destination event
    {0x211, 1},   // left trial departure: PC lists r211:1 as the r211 destination event
    {0x211, 2},   // grail arrival: PC r211 destination is 1 (2 is a source)
    {0x101, 1},   // farm return seam: PC r101 sources are 2 and 25 only
    {0x112, 0},   // US r112 second door to r111:25 (PC single is event 1)
  };

  /** Drawable corridor pool in PC draw order; changing the order changes deals. r213 is not
   * drawable here: its eligible source r213:1 starts the required passage, so both of its
   * sockets are claimed (r213:0 stays paired with the reserved r211:0). */
  static final int[] DRAWN_REGULAR = {0x103, 0x107, 0x10A, 0x11A, 0x30E, 0x325, 0x20F, 0x111};
  static final int[] DRAWN_DIRECTIONAL = {0x218, 0x301};

  /** PC SecondaryOnlyOneWayRooms. */
  static final int[] SECONDARY = {0x214, 0x327};

  /** Rooms given a role before the eligible-room count, in the previous hand-written order. */
  static final int[] ROLE_ORDER = {
    0x213, 0x109, 0x119, 0x20C, 0x207, 0x219, 0x303, 0x304, 0x309,
    0x101, 0x105, 0x10B, 0x118, 0x11C, 0x11D, 0x11E, 0x202, 0x203, 0x204, 0x209, 0x20A,
    0x20B, 0x211, 0x223, 0x224, 0x306, 0x31A, 0x31B, 0x31C, 0x320, 0x225, 0x21D, 0x305,
    0x31D, 0x329, 0x214, 0x327, 0x100, 0x104, 0x106, 0x10D, 0x11F, 0x112, 0x113, 0x212,
    0x216, 0x215, 0x229,
  };

  /** US-only seam endpoints, defined after the eligible-room count. */
  static final int[] SEAM_ROOMS = {
    0x102, 0x108, 0x11B, 0x206, 0x210, 0x201, 0x221, 0x300, 0x30B, 0x30C, 0x321, 0x326,
  };

  /** IgnoredSourceEvents: self-teleport events that never enter the door pool. */
  static final int[][] IGNORED_SOURCE = {
    {0x10E, 4}, {0x10E, 5}, {0x206, 0}, {0x206, 1}, {0x206, 2}, {0x214, 8},
    {0x217, 7}, {0x210, 3}, {0x210, 4}, {0x219, 2}, {0x219, 3},
  };

  /** KeyItemRequiredSourceDoors: reserved, never drawn or linked by PC Build B. */
  static final int[][] KEY_LOCKED = {
    {0x101, 25}, {0x118, 4}, {0x201, 33}, {0x211, 0}, {0x306, 4}, {0x306, 5},
    {0x208, 1}, {0x20D, 16}, {0x31B, 1}, {0x31C, 0}, {0x30D, 1}, {0x316, 1},
  };

  /** GuaranteedReciprocalPairings, both ends: ambiguous partners kept paired. */
  static final int[][] RECIPROCAL = {
    {0x204, 1}, {0x205, 1}, {0x204, 3}, {0x205, 0},
    {0x117, 0}, {0x118, 4}, {0x117, 11}, {0x118, 0},
    {0x206, 6}, {0x20D, 16},
    {0x210, 3}, {0x210, 4},
    {0x214, 2}, {0x217, 0}, {0x214, 3}, {0x217, 1},
    {0x219, 2}, {0x219, 3}, {0x219, 4}, {0x219, 5},
    {0x329, 1}, {0x330, 0}, {0x329, 2}, {0x330, 1},
  };

  /** Reserved key doors the campaign still rewires on purpose. Empty: r211:0 is now pinned
   * with r213:0, so every key-locked socket stays vanilla. */
  static final int[][] KEY_LOCKED_DEVIATIONS = {};

  private static int[] row(int[][] table, int room) {
    for (int[] r : table) if (r[0] == room) return r;
    return null;
  }

  static boolean isRegular(int room) { return row(REGULAR, room) != null; }
  static boolean isSingle(int room) { return row(SINGLE, room) != null; }

  static boolean isSecondary(int room) {
    for (int r : SECONDARY) if (r == room) return true;
    return false;
  }

  private static void add(List<Integer> list, int area) {
    if (!list.contains(area)) list.add(area);
  }

  /** Arrival (destination) areas of a room, in table order. */
  static int[] inAreas(int room) {
    List<Integer> list = new ArrayList<>();
    int[] r = row(REGULAR, room);
    if (r != null) for (int i = 1; i < r.length; i++) add(list, r[i]);
    r = row(SINGLE, room);
    if (r != null) add(list, r[1]);
    r = row(ONEWAY, room);
    if (r != null) for (int i = 1; i < r.length && r[i] != -1; i++) add(list, r[i]);
    r = row(SEAM, room);
    if (r != null) for (int i = 1; i < r.length && r[i] != -1; i++) add(list, r[i]);
    return toArray(list);
  }

  /** Departure (source) areas of a room, in table order. */
  static int[] outAreas(int room) {
    List<Integer> list = new ArrayList<>();
    int[] r = row(REGULAR, room);
    if (r != null) for (int i = 1; i < r.length; i++) add(list, r[i]);
    r = row(SINGLE, room);
    if (r != null) add(list, r[1]);
    r = row(ONEWAY, room);
    if (r != null) {
      int i = 1;
      while (i < r.length && r[i] != -1) i++;
      for (i++; i < r.length; i++) add(list, r[i]);
    }
    r = row(SEAM, room);
    if (r != null) {
      int i = 1;
      while (i < r.length && r[i] != -1) i++;
      for (i++; i < r.length; i++) add(list, r[i]);
    }
    return toArray(list);
  }

  private static int[] toArray(List<Integer> list) {
    int[] out = new int[list.size()];
    for (int i = 0; i < out.length; i++) out[i] = list.get(i);
    return out;
  }

  private static boolean listed(int[][] table, int room, int area) {
    for (int[] row : table) if (row[0] == room && row[1] == area) return true;
    return false;
  }

  /** Refuse a deal that rewrites a PC-reserved, ignored or guaranteed-pair socket. */
  static void checkLinks(java.util.List<DoorShuffle.Link> links) {
    for (DoorShuffle.Link link : links) {
      if (!link.changed) continue;
      for (DoorShuffle.Socket socket : new DoorShuffle.Socket[] {link.a, link.b}) {
        boolean deviation = listed(KEY_LOCKED_DEVIATIONS, socket.room, socket.area);
        if (listed(IGNORED_SOURCE, socket.room, socket.area))
          throw new DoorShuffle.InvalidRoute("Ignored source event " + socket.key());
        if (listed(KEY_LOCKED, socket.room, socket.area) && !deviation)
          throw new DoorShuffle.InvalidRoute("Reserved key door " + socket.key());
        if (listed(RECIPROCAL, socket.room, socket.area))
          throw new DoorShuffle.InvalidRoute("Guaranteed pair " + socket.key());
      }
    }
  }
}
