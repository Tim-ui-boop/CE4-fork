package com.ast.re4decomp;

/** PC Build B door restriction tables (DoorRestrictionData), in US GameCube door areas.
 *
 * Source: port/docs/pc-build-b-door-restriction-data.md. PC events equal US areas except
 * r111 event 20 (US 25), r20A event 4 (US 6), r21D event 24 (US 12), r326 event 7 (US 0)
 * and r221 event 27 (US 0); see port/docs/pc-build-b-gc-return-crosswalk.md.
 *
 * The drawable arrays are the only rooms the current campaign draws randomly, and their
 * order is the draw order (changing it changes deals). Every other PC table entry sits in a
 * room the planner leaves on its vanilla pair; the checks below enforce that.
 */
final class DoorParity {
  /** RegularRoomRestrictions rows for the drawable corridor pool: {room, areas...}. */
  static final int[][] DRAWN_REGULAR = {
    {0x103, 0, 1}, {0x107, 0, 1}, {0x10A, 0, 1}, {0x11A, 0, 1}, {0x30E, 0, 1}, {0x325, 0, 1},
    {0x20F, 0, 2}, {0x111, 2, 25},
  };

  /** OneWayRoomRestrictions rows for the drawable pool: {room, inArea, outAreas...}. */
  static final int[][] DRAWN_DIRECTIONAL = {
    {0x213, 0, 1}, {0x218, 0, 1}, {0x301, 0, 1},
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

  /** The one reserved key door the campaign still rewires on purpose: r211:0 is the
   * grail-locked passage source, and ItemShuffle enforces its key checks (beforeGate). */
  static final int[][] KEY_LOCKED_DEVIATIONS = {
    {0x211, 0},
  };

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
