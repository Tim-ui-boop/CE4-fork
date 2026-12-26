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
    {0x209, 1, -1, 0}, {0x211, 1, -1, 0, 2, 3, 11}, {0x21A, 0, -1, 1},  // PC event 14 is a duplicate return of r21a:1 -> r21b:0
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

  /** SingleDoorRestrictions: {room, area}.
   *
   * Two PC rows do not describe the US GameCube room (owner-confirmed, 2026-12-26):
   * - r10e (lake shack) has three US sockets but two real access points: r10e:0 -> r109:3
   *   (Quarry day) and r10e:1 -> r119:6 (Quarry night) are the same quarry doorway in the
   *   day/night quarry room, plus r10e:2 -> r10c:2 (lake/boat side). PC's row {r10e: 0}
   *   is only a generator rule, its room file has the same three door events.
   * - r112 (night tunnel) is a normal two-way corridor on the US disc (r112:0 -> r111:25
   *   night village, r112:1 -> r118:3 church). PC's {r112: 1} matches the staged
   *   AllFiles/Extra/r112/r112_015_single_door.txt template, which rewrites event 0 into a
   *   self-loop back into r112 (so only the church door stays usable).
   * The CE4 filtered pool drops the single-door class for r112 and models r10e as its two
   * real doorways (see {@link #filteredSingleArea}); the legacy Campaign roles keep reading
   * this table unchanged. */
  static final int[][] SINGLE = {
    {0x10D, 0}, {0x10E, 0}, {0x11F, 0}, {0x20E, 0}, {0x40E, 0}, {0x100, 0},
    {0x104, 0}, {0x106, 0}, {0x212, 0}, {0x215, 0}, {0x216, 0}, {0x229, 2},
    {0x307, 0}, {0x308, 0},
    {0x312, 28},                         // PC event 26 is US area 28
    {0x112, 1}, {0x210, 1},
    {0x221, 0},                          // PC event 27 is US area 0
  };

  /** US single-door rows for the CE4 filtered pool (DoorState.usSingles).
   *
   * 1. Catalog rooms with one door whose event PC lists under another name: PC's own template
   *    gives them a second event (r10B event 6 chapter end, r227 event 21, r22A event 4, and
   *    the r300/r30A/r30F/r310/r315/r31A/r318 scripted one-ways), so they are missing from
   *    PC SingleDoorRooms. The route generator only treats single-door rooms as termini, so
   *    these US leaves would never be attached without a row.
   * 2. The endgame tail room left with one usable socket once the Sadler bypass pair is held:
   *    r331 (r331:1 held with r332:0). r329 and r330 keep all three of their sockets and draw
   *    as ordinary rooms.
   *
   * Areas are US door areas from DoorCatalog. Used only by the filtered-pool state, never by
   * the legacy Campaign roles. */
  static final int[][] US_SINGLE = {
    {0x10B, 0}, {0x222, 0}, {0x227, 7}, {0x22A, 0}, {0x300, 0}, {0x30A, 0},
    {0x30F, 1}, {0x310, 4}, {0x315, 0}, {0x318, 0}, {0x31A, 1}, {0x331, 0},
  };

  /** US-only sockets outside the PC restriction data: {room, in areas..., -1, out areas...}.
   * These are the reviewed seams the US route needs; every one of them is left vanilla on
   * PC, so treat a rewrite here as a deliberate CE4 adapter, not PC behaviour. */
  static final int[][] SEAM = {
    {0x102, 1, -1, 1},                   // tunnel: PC pool has no r102 row
    {0x108, 1, 3, -1, 1, 3},             // graveyard seams (out of PC pool)
    {0x11B, 0, 2, -1, 0, 2},             // lake dock exits (out of PC pool)
    {0x206, 5, 7, -1, 5, 7},             // Luis room returns (out of PC pool)
    {0x300, 0, -1, 0},                   // chapter 4-4 arrival (out of PC pool)
    {0x30C, 0, 1, -1, 0, 1},             // waste disposal corridor (no PC row)
    {0x31A, 1, -1},                      // r31a single door to r31b:0 (PC pool has no r31a)
    {0x329, 0, -1},                      // emergency lock return (PC leaves r329 vanilla)
  };

  /** PC-eligible sockets the campaign holds on their vanilla pair instead of drawing them.
   * These are deliberate connectivity holds, not link-rule exceptions. */
  static final int[][] PINNED = {
    {0x31D, 4},   // r31d:4 stays with r31b:1 to keep the r31a/r31b wing reachable
  };


  /** Non-door room transitions on the US disc: {from, to}. One-way door records
   * (AEV kind 1 with no return door) and SceAtExecRoomJump script jumps, from
   * port/docs/pc-build-b-scripted-transitions.md. Only rooms that own a DoorCatalog
   * port are listed; the chapter-exit jumps into r120/r333 stay outside the campaign
   * graph. No deal rewrites these edges: the reachability proof adds them to both the
   * vanilla and the dealt graph, which is what joins the three detached components
   * ({r30d,r30f,r310,r311,r312}, {r315..r318}, {r227,r228,r22a}) to the r100 component. */
  static final int[][] TRANSITIONS = {
    {0x106, 0x104},   // chapter 1-1 end
    {0x108, 0x117},   // locked one-way into the church interior
    {0x10B, 0x11B},   // chapter 1-3 end
    {0x215, 0x229},   // Salazar pit drop into the sewer
    {0x221, 0x22B},   // after the insect boss elevator
    {0x225, 0x226},   // chapter 4-3 end
    {0x226, 0x227},   // statue chase into the cargo lift room
    {0x22A, 0x300},   // chapter 4-4 end
    {0x22B, 0x220},   // chapter 4-1 end
    {0x30B, 0x310},   // crane escape drop, the only way into the truck block
    {0x30A, 0x316},   // lift room jump
    {0x316, 0x30A},   // the door area 2 path back to the lift
    {0x30F, 0x315},   // bulldozer ride into the first-entry cut room
    {0x312, 0x311},   // small island treasure room exits
    {0x312, 0x30F},
  };

  /** Drawable corridor pool in PC draw order; changing the order changes deals.
   * r213 is not drawable: its eligible source r213:1 starts the required passage, so both
   * of its sockets are claimed (r213:0 stays paired with the reserved r211:0).
   * r31d draws through sockets 5 and 8 only: its event 4 is held with r31b:1 (PINNED).
   * r20E joins the single-door side-terminus pool and r11D:1 (PC source) starts a third
   * side branch to it outside same-stage mode. r118:4 and r217:1 were rejected: r118:4
   * is a reserved key source door and r217 hangs off r214, so it reopens the grail gate
   * (r211:0).
   * r30d (PC TwoDoorOneWayRooms/NeedAshley) and r311 (Special) are the two PC-vetted
   * rooms of the truck-block component: r30d arrives at 0 and leaves through 28, r311
   * arrives at 8 and leaves through 0. Drawing r30d moves r312's only entrance (r30d:28),
   * so r312 joins the single-door terminus pool (PC SingleDoorRooms) outside same-stage
   * mode; same-stage mode keeps all three vanilla. r315..r318 stay anchored: r316's only
   * source is a reserved key door, r317 is the Krauser knife arena and r318 has a single
   * door with no free PC source.
   * Anchored PC-pool rooms and why: r111 (storm-village bridge r112/r113), r305 (crest
   * gateway and freezer approach), r204 (Gallery branch source), r205 (r204 return parts
   * 1/0), r225 and r21D (Stone of Sacrifice mine approach), r220 (only entry to the mine
   * cluster), r10C (lake side room), r330/r331 (the Saddler tail's single r332 door),
   * r208 (its only source event is a reserved key door), r30F/r310 (out of the PC pool,
   * only reached through the detached truck block) and r315..r318. */
  static final int[] DRAWN_REGULAR = {
    0x103, 0x107, 0x10A, 0x11A, 0x30E, 0x325, 0x20F, 0x31D,
  };
  static final int[] DRAWN_DIRECTIONAL = {
    0x218, 0x301, 0x30D, 0x311,
  };
  // r208's only eligible source event (1) is a reserved key door, so it stays a
  // destination-only room outside the through-room draw.
  static final int[] DRAWN_SECONDARY = {};

  /** PC SecondaryOnlyOneWayRooms. */
  static final int[] SECONDARY = {0x214, 0x327};

  /** Rooms given a role before the eligible-room count, in the previous hand-written order. */
  static final int[] ROLE_ORDER = {
    0x213, 0x109, 0x119, 0x20C, 0x207, 0x219, 0x303, 0x304, 0x309,
    0x101, 0x105, 0x10B, 0x118, 0x11C, 0x11D, 0x11E, 0x202, 0x203, 0x204, 0x209, 0x20A,
    0x20B, 0x211, 0x223, 0x224, 0x225, 0x21D, 0x306, 0x31A, 0x31B, 0x31C, 0x320,
    0x305, 0x111, 0x329, 0x214, 0x327, 0x100, 0x104, 0x106, 0x10D, 0x11F, 0x112, 0x113,
    0x212, 0x216, 0x215, 0x229, 0x20E, 0x312,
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

  /** KeyItemRequiredSourceDoors: reserved from random source draws, not unlinkable.
   * The shipped PC sample links six of the eleven events; 176 cleanup and required links
   * may still consume them while {@link #pcSource} keeps them out of ordinary draws. */
  static final int[][] KEY_LOCKED = {
    {0x101, 25}, {0x118, 4}, {0x201, 33}, {0x211, 0}, {0x306, 4}, {0x306, 5},
    {0x208, 1}, {0x20D, 16}, {0x31B, 1}, {0x31C, 0}, {0x30D, 1}, {0x316, 1},
  };

  /** PC pool door events without a matching Return/<room>_<event>_return.txt file.
   * PC CreateTwoWayLink refuses them as source or destination; the only bypass identifier
   * is r332:0. The PC evidence lists 16 events; these nine are the US sockets that exist
   * on the disc. The other seven do not: r21d:12, r221:0 and r326:0 are stale duplicate
   * PC template events whose US areas 12/0/0 correspond to linkable PC events 24/27/7,
   * while r311:14, r318:1, r324:2 and r324:3 have no US door socket. */
  static final int[][] NO_RETURN = {
    {0x10B, 6}, {0x10E, 4}, {0x10E, 5}, {0x214, 8}, {0x215, 2},
    {0x217, 7}, {0x312, 0}, {0x312, 1}, {0x331, 2},
  };

  /** GuaranteedReciprocalPairings rows. PC uses them only when it rebuilds Return files
   * (CreateReturnFiles has no caller in Build B), so they document the default partner and
   * do not restrict door linking. */
  static final int[][] RECIPROCAL = {
    {0x204, 1}, {0x205, 1}, {0x204, 3}, {0x205, 0},
    {0x117, 0}, {0x118, 4}, {0x117, 11}, {0x118, 0},
    {0x206, 6}, {0x20D, 16},
    {0x210, 3}, {0x210, 4},
    {0x214, 2}, {0x217, 0}, {0x214, 3}, {0x217, 1},
    {0x219, 2}, {0x219, 3}, {0x219, 4}, {0x219, 5},
    {0x329, 1}, {0x330, 0}, {0x329, 2}, {0x330, 1},
  };

  /** PC 187 static _roomDependencies: {dependent room, required room}. Used by 174's
   * pool quarantine / required-room pass and by 176's dependency door blocking. */
  static final int[][] ROOM_DEPENDENCIES = {
    {0x210, 0x201}, {0x306, 0x303}, {0x221, 0x220}, {0x214, 0x217},
  };

  /** PC 187 static GuaranteedEndRoomIds initial contents. 176 adds r210/r221 when the
   * corresponding rooms have no used doors. */
  static final int[] GUARANTEED_END_ROOMS = {0x10D};

  private static int[] row(int[][] table, int room) {
    for (int[] r : table) if (r[0] == room) return r;
    return null;
  }

  /** RegularRoomRestrictions allowed events/areas for a room, or null. Build B's
   * SecondaryShuffleRestrictions is a copy of the same dictionary. */
  static int[] regularAreas(int room) {
    int[] r = row(REGULAR, room);
    if (r == null) return null;
    int[] areas = new int[r.length - 1];
    System.arraycopy(r, 1, areas, 0, areas.length);
    return areas;
  }

  /** SingleDoorRestrictions eligible event/area for a room, or -1 when unlisted. */
  static int singleArea(int room) {
    int[] r = row(SINGLE, room);
    return r == null ? -1 : r[1];
  }

  /** US single-door area: the PC SingleDoorRestrictions row when present, else the US_SINGLE
   * leaf row, else -1. Used by the CE4 filtered-pool pipeline only. */
  static int usSingleArea(int room) {
    int area = singleArea(room);
    if (area >= 0) return area;
    int[] r = row(US_SINGLE, room);
    return r == null ? -1 : r[1];
  }

  static boolean isUsSingle(int room) {
    return usSingleArea(room) >= 0;
  }

  /** Filtered-pool single-door area (DoorState.usSingles): {@link #usSingleArea} without the
   * two PC rows that do not describe the US GameCube room (owner-confirmed 2026-12-26).
   * - r112 (night tunnel) is an ordinary two-door corridor: r112:0 <-> r111:25 (night
   *   village) and r112:1 <-> r118:3 (church), the same as PC's default r112_015 template.
   * - r10e (lake shack) has two real doorways: the quarry door (r10e:0 -> r109:3 Quarry day
   *   and r10e:1 -> r119:6 Quarry night are the same physical door) and the lake door
   *   (r10e:2 -> r10c:2). The generator draws it as r10e:0 + r10e:2; when r10e:0 moves, the
   *   PcDoorRoute conversion mirrors the destination onto r10e:1. */
  static int filteredSingleArea(int room) {
    if (room == 0x112 || room == 0x10E) return -1;
    return usSingleArea(room);
  }

  static boolean isFilteredSingle(int room) {
    return filteredSingleArea(room) >= 0;
  }

  /** Restriction listing for the filtered pool: r112 and r10e count as unlisted, so every
   * US socket of theirs is a legal source and destination like the US-only seam rooms. */
  private static boolean listedFor(int room, boolean filtered) {
    if (filtered && (room == 0x112 || room == 0x10E)) return false;
    return pcListed(room);
  }

  static boolean pcSource(int room, int area, boolean filtered) {
    if (!listedFor(room, filtered)) return true;
    if (listed(IGNORED_SOURCE, room, area) || listed(KEY_LOCKED, room, area)) return false;
    return pcSourceAllowlisted(room, area);
  }

  static boolean pcCleanupSource(int room, int area, boolean filtered) {
    if (!listedFor(room, filtered)) return true;
    if (listed(IGNORED_SOURCE, room, area)) return false;
    return pcSourceAllowlisted(room, area);
  }

  static boolean pcDestination(int room, int area, boolean filtered) {
    if (!listedFor(room, filtered)) return true;
    int[] r = row(REGULAR, room);
    if (r != null) return contains(r, 1, r.length, area);
    r = row(SINGLE, room);
    if (r != null) return r[1] == area;
    r = row(ONEWAY, room);
    if (r != null) {
      int end = 1;
      while (end < r.length && r[end] != -1) end++;
      return contains(r, 1, end, area);
    }
    return false;
  }

  /** True when KeyItemRequiredSourceDoors has at least one reserved event for the room. */
  static boolean hasKeyLocked(int room) {
    for (int[] r : KEY_LOCKED) if (r[0] == room) return true;
    return false;
  }

  static boolean isRegular(int room) { return row(REGULAR, room) != null; }
  static boolean isSingle(int room) { return row(SINGLE, room) != null; }
  static boolean isOneWay(int room) { return row(ONEWAY, room) != null; }

  static boolean isSecondary(int room) {
    for (int r : SECONDARY) if (r == room) return true;
    return false;
  }

  /** OneWayRoomRestrictions EligibleSourceEvents, or null when the room has no record. */
  static int[] oneWaySourceAreas(int room) {
    int[] r = row(ONEWAY, room);
    if (r == null) return null;
    int i = 1;
    while (i < r.length && r[i] != -1) i++;
    List<Integer> list = new ArrayList<>();
    for (i++; i < r.length; i++) add(list, r[i]);
    return toArray(list);
  }

  /** OneWayRoomRestrictions EligibleDestinationEvents, or null when there is no record. */
  static int[] oneWayDestinationAreas(int room) {
    int[] r = row(ONEWAY, room);
    if (r == null) return null;
    List<Integer> list = new ArrayList<>();
    for (int i = 1; i < r.length && r[i] != -1; i++) add(list, r[i]);
    return toArray(list);
  }

  static boolean noReturn(int room, int area) {
    return listed(NO_RETURN, room, area);
  }

  static boolean returnBypass(int room, int area) {
    return room == 0x332 && area == 0;
  }

  static boolean keyLocked(int room, int area) {
    return listed(KEY_LOCKED, room, area);
  }

  static boolean ignoredSource(int room, int area) {
    return listed(IGNORED_SOURCE, room, area);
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

  private static boolean contains(int[] row, int from, int to, int area) {
    for (int i = from; i < to; i++) if (row[i] == area) return true;
    return false;
  }

  /** True when the room has a PC restriction record. Unlisted rooms are US-only seams. */
  static boolean pcListed(int room) {
    return row(REGULAR, room) != null || row(ONEWAY, room) != null || row(SINGLE, room) != null;
  }

  private static boolean pcSourceAllowlisted(int room, int area) {
    int[] r = row(REGULAR, room);
    if (r != null) return contains(r, 1, r.length, area);
    r = row(SINGLE, room);
    if (r != null) return r[1] == area;
    r = row(ONEWAY, room);
    if (r != null) {
      int i = 1;
      while (i < r.length && r[i] != -1) i++;
      return contains(r, i + 1, r.length, area);
    }
    return false;
  }

  /** Path-draw EligibleSourceEvents: reserved key doors stay out of ordinary source draws. */
  static boolean pcSource(int room, int area) {
    return pcSource(room, area, false);
  }

  /** Cleanup/required source bypass: PC links reserved key doors; it only excludes the
   * self-teleport events that never enter the parsed door pool. */
  static boolean pcCleanupSource(int room, int area) {
    return pcCleanupSource(room, area, false);
  }

  /** PC EligibleDestinationEvents for a socket (unlisted seam rooms allow every socket). */
  static boolean pcDestination(int room, int area) {
    return pcDestination(room, area, false);
  }

  /** PC Build B link rule: a changed pair is legal when one socket is an eligible source
   * event of its room and the other an eligible destination event. Ignored source events
   * and reserved key doors never enter the pool. */
  static void checkLinks(java.util.List<DoorShuffle.Link> links) {
    for (DoorShuffle.Link link : links) {
      if (!link.changed) continue;
      DoorShuffle.Socket a = link.a, b = link.b;
      if (listed(IGNORED_SOURCE, a.room, a.area) || listed(IGNORED_SOURCE, b.room, b.area))
        throw new DoorShuffle.InvalidRoute("Ignored source event " + a.key() + " - " + b.key());
      if (listed(KEY_LOCKED, a.room, a.area) || listed(KEY_LOCKED, b.room, b.area))
        throw new DoorShuffle.InvalidRoute("Reserved key door " + a.key() + " - " + b.key());
      boolean forward = pcSource(a.room, a.area) && pcDestination(b.room, b.area);
      boolean backward = pcSource(b.room, b.area) && pcDestination(a.room, a.area);
      if (!forward && !backward)
        throw new DoorShuffle.InvalidRoute("Not a PC door pair " + a.key() + " - " + b.key());
    }
  }
}
