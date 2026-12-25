package com.ast.re4decomp;

/** Anchor shuffle table: the 15 fixed one-way transitions the campaign door planner may
 * permute among themselves.
 *
 * One row per DoorParity.TRANSITIONS entry, in the same order (test-enforced). Each row holds
 * the transition source, the vanilla destination room and the arrival payload written to reach
 * it (part, point, facing angle):
 *
 * - door-record rows: the source is a US disc door area. The payload is the door record's own
 *   arrival data from the retail disc (port/tests/gc_door_returns.json, 265 records read by
 *   .harness/analysis/gc_door_returns.py).
 * - script-jump rows (srcArea = -1): the transition is a SceAtExecRoomJump call inside the
 *   source room code with no door record. The payload is the position / angle constants that
 *   call passes (port/docs/pc-build-b-scripted-transitions.md): r221 -> r22B (after the insect
 *   boss lift), r30B -> r310 (crane escape drop), r30A <-> r316 (the lift pair).
 * - r225 -> r226 is both: the chapter-end door area 1 (first ride) and the SceElevator_r225
 *   SceAtExecRoomJump to d->roomNo = 0x226 on later rides (jumpTarget).
 *
 * The shuffle only permutes the destination payloads among the rows: a source room keeps its
 * script and its SceSetChapterEnd(chapter, door_at) call, so the chapter that ends, the chapter
 * screen shown and the room flags stay attached to the source. Chapter numbers never move.
 */
final class DoorAnchors {
  /** doors.txt area value that marks a SceAtExecRoomJump anchor (disc door areas reach 0x21). */
  static final int JUMP_AREA = 0xFF;

  static final class Anchor {
    final int srcRoom;       // transition source room (stage << 8 | room)
    final int srcArea;       // door record area, or -1 when the anchor has no door record
    final int jumpTarget;    // vanilla SceAtExecRoomJump target room (0 = no jump call)
    final int dstRoom;       // vanilla destination room (stage << 8 | room)
    final int dstPart;       // arrival part (pG->Part in the destination room)
    final float x, y, z;     // arrival point in the destination room
    final float ang;         // arrival facing angle (rot.y)

    Anchor(int srcRoom, int srcArea, int jumpTarget, int dstRoom, int dstPart,
        float x, float y, float z, float ang) {
      this.srcRoom = srcRoom;
      this.srcArea = srcArea;
      this.jumpTarget = jumpTarget;
      this.dstRoom = dstRoom;
      this.dstPart = dstPart;
      this.x = x; this.y = y; this.z = z; this.ang = ang;
    }

    boolean hasDoor() { return srcArea >= 0; }
    boolean hasJump() { return jumpTarget != 0; }
  }

  /** In DoorParity.TRANSITIONS order. */
  static final Anchor[] ALL = {
    // 0: r106:3 -> r104, chapter 1-1 end (SceSetChapterEnd(0, 3))
    new Anchor(0x106, 3, 0, 0x104, 0, -3442.60f, -0.00f, 12338.32f, -1.58053f),
    // 1: r108:0 -> r117, locked one-way (key 1 / flag 7) into the church interior
    new Anchor(0x108, 0, 0, 0x117, 0, 10891.31f, -1317.54f, 6706.90f, 2.93584f),
    // 2: r10b:6 -> r11b, chapter 1-3 end
    new Anchor(0x10B, 6, 0, 0x11B, 0, 125762.15f, -175.00f, 171957.02f, 1.50287f),
    // 3: r215:2 -> r229, Salazar pit drop into the sewer
    new Anchor(0x215, 2, 0, 0x229, 0, -2290.20f, -15833.09f, 15297.52f, 1.82842f),
    // 4: r221 -> r22B, script jump after the insect boss lift (SceAtExecRoomJump(0x22B, 0, 0))
    new Anchor(0x221, -1, 0x22B, 0x22B, 0, 0.00f, 0.00f, 0.00f, 0.00000f),
    // 5: r225:1 -> r226, chapter 4-3 end; the r225 lift also jumps to 0x226 on later rides
    new Anchor(0x225, 1, 0x226, 0x226, 0, -3506.70f, 5000.00f, 21664.85f, 3.06323f),
    // 6: r226:1 -> r227, statue chase into the cargo lift room
    new Anchor(0x226, 1, 0, 0x227, 0, 11654.98f, 62.51f, -102.70f, -1.72134f),
    // 7: r22a:1 -> r300, chapter 4-4 end
    new Anchor(0x22A, 1, 0, 0x300, 0, 28979.02f, -17000.00f, -41165.48f, -2.43380f),
    // 8: r22b:0 -> r220, chapter 4-1 end
    new Anchor(0x22B, 0, 0, 0x220, 0, 1660.82f, 1162.08f, 7852.48f, -2.16125f),
    // 9: r30B -> r310, crane escape drop (pos -6200, 0, -26100)
    new Anchor(0x30B, -1, 0x310, 0x310, 0, -6200.00f, 0.00f, -26100.00f, 0.00000f),
    // 10: r30A -> r316, lift room (pos 12717, 2000, 7351, ang 1.466)
    new Anchor(0x30A, -1, 0x316, 0x316, 0, 12717.00f, 2000.00f, 7351.00f, 1.46600f),
    // 11: r316 -> r30A, the door area 2 path back to the lift
    new Anchor(0x316, -1, 0x30A, 0x30A, 0, 0.00f, 0.00f, 0.00f, 0.00000f),
    // 12: r30f:0 -> r315, bulldozer ride into the first-entry cut room
    new Anchor(0x30F, 0, 0, 0x315, 0, 8010.80f, -0.00f, -4538.02f, -0.43981f),
    // 13: r312:0 -> r311, small island treasure room exits
    new Anchor(0x312, 0, 0, 0x311, 0, 509.60f, -0.00f, 3693.90f, 3.03143f),
    // 14: r312:1 -> r30f
    new Anchor(0x312, 1, 0, 0x30F, 0, -57068.00f, -34520.00f, 109157.05f, 1.47108f),
  };

  private DoorAnchors() {}

  /** Destination permutation for one deal: element i is the anchor index whose destination
   * payload source anchor i takes (Fisher-Yates; identity gives the vanilla transitions).
   * In same-stage mode the draw stays inside the vanilla destination stage of each group
   * (village / castle / island), so stage travel stays as vanilla. */
  static int[] draw(java.util.Random roll, boolean sameStageOnly) {
    int[] p = new int[ALL.length];
    for (int i = 0; i < p.length; i++) p[i] = i;
    if (!sameStageOnly) {
      shuffle(p, roll);
      return p;
    }
    java.util.Map<Integer, java.util.List<Integer>> byStage = new java.util.LinkedHashMap<>();
    for (int i = 0; i < p.length; i++) {
      Integer stage = ALL[i].dstRoom >> 8;
      java.util.List<Integer> bucket = byStage.get(stage);
      if (bucket == null) { bucket = new java.util.ArrayList<>(); byStage.put(stage, bucket); }
      bucket.add(i);
    }
    for (java.util.List<Integer> bucket : byStage.values()) {
      int[] idx = new int[bucket.size()];
      for (int k = 0; k < idx.length; k++) idx[k] = bucket.get(k);
      shuffle(idx, roll);
      for (int k = 0; k < idx.length; k++) p[bucket.get(k)] = idx[k];
    }
    return p;
  }

  private static void shuffle(int[] a, java.util.Random roll) {
    for (int i = a.length - 1; i > 0; i--) {
      int j = roll.nextInt(i + 1);
      int t = a[i];
      a[i] = a[j];
      a[j] = t;
    }
  }

  /** True when a source would land back in its own room (e.g. the r226 door taking r226's own
   * destination, the r30a/r316/r30f pairs): a room transition into itself. Redrawn. */
  static boolean selfLanding(int[] dest) {
    for (int i = 0; i < dest.length; i++) {
      if (ALL[dest[i]].dstRoom == ALL[i].srcRoom) return true;
    }
    return false;
  }
}
