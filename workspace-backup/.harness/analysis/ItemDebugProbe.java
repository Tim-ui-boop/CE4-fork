package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Scratch: per-key accessible sets and fixed-placement checks on a PC-route deal. */
public class ItemDebugProbe {
  static String names(Iterable<Integer> rooms) {
    StringBuilder b = new StringBuilder();
    for (int r : rooms) {
      if (b.length() > 0) b.append(' ');
      b.append(String.format("r%03x", r));
    }
    return b.toString();
  }
  static final int[][] KEY_GATES = {
    {0x3B, 0, 0x101, 25}, {0x3C, 0, 0x118, 4}, {0x8B, 0, 0x11E, 1},
    {0xA7, 0, 0x203, 1}, {0xA3, 1, 0x209, 0}, {0x7B, 1, 0x21A, 0},
    {0x82, 1, 0x225, 0}, {0x8D, 1, 0x223, 0}, {0x83, 1, 0x30C, 0},
    {0x74, 1, 0x327, 0}, {0x6E, 0, 0x211, 0}, {0x6F, 0, 0x211, 0},
  };
  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 5;
    for (int s = 0; s < seeds; s++) {
      DoorShuffle.Options o = new DoorShuffle.Options();
      o.enabled = true;
      DoorShuffle.Deal plan = DoorShuffle.generate(s, o);
      System.out.println("== seed " + s + " proven=" + plan.proven + " target=" + plan.pathBudget
          + " mainRooms=" + plan.selectedRoomCount + " links=" + plan.links.size()
          + " refused=" + plan.refusedLinks);
      for (int[] g : KEY_GATES) {
        Set<Integer> acc = g[1] == 0 ? plan.beforeGate(g[2], g[3]) : plan.beforePuzzle(g[2]);
        int sources = 0;
        for (int room : acc) sources += ItemShuffle.keyPickups(room).length + ItemShuffle.keyContainers(room).length;
        System.out.printf("  key 0x%02X gate r%03x:%d acc=%d [%s] sources=%d%n",
            g[0], g[2], g[3], acc.size(), names(acc), sources);
      }
      List<Integer> path = plan.pathTo(0x11F);
      System.out.println("  pathTo r11f: " + names(path));
      System.out.println("  contains r10f: " + path.contains(0x10F)
          + " | pathTo r11d: " + names(plan.pathTo(0x11D)));
      System.out.println("  beforeGate r306:4 -> " + names(plan.beforeGate(0x306, 4)));
      System.out.println("  beforePuzzle r201 -> " + names(plan.beforePuzzle(0x201)));
    }
  }
}
