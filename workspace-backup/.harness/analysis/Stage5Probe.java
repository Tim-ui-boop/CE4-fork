package com.ast.re4decomp;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Scratch: stage-5 DoorShuffle.generate PC route (filtered pool, PC 174/176 options from
 * the launcher, anchor shuffle, 32-attempt retry) + ItemShuffle on the deal.
 * Usage: Stage5Probe [seeds] [roomTarget] [pathLimit] [discDir] */
public class Stage5Probe {
  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 100;
    int roomTarget = args.length > 1 ? Integer.parseInt(args[1]) : 0; // 0 = Auto
    int pathLimit = args.length > 2 ? Integer.parseInt(args[2]) : 0; // 0 = Auto
    File disc = args.length > 3 ? new File(args[3]) : null;
    int ok = 0, refused = 0;
    Map<Integer, Integer> attemptsHist = new TreeMap<>();
    Map<String, Integer> failReasons = new TreeMap<>();
    List<Integer> lengths = new ArrayList<>();
    int itemOk = 0, itemFail = 0, unreachable = 0;
    Map<String, Integer> itemReasons = new TreeMap<>();
    for (int s = 0; s < seeds; s++) {
      DoorShuffle.Options o = new DoorShuffle.Options();
      o.enabled = true;
      o.sameStageOnly = false;
      o.minimumRooms = roomTarget;
      o.straightPaths = pathLimit;
      DoorShuffle.Deal plan = DoorShuffle.generate(s, o);
      if (!plan.proven) {
        refused++;
        failReasons.merge(String.valueOf(plan.failure), 1, Integer::sum);
        continue;
      }
      ok++;
      attemptsHist.merge(plan.refusedLinks + 1, 1, Integer::sum);
      lengths.add(plan.pathBudget);
      if (!plan.pcRoute || !plan.filteredPool) {
        System.out.println("seed " + s + " missing pcRoute/filteredPool flags");
      }
      List<Integer> all = new ArrayList<>();
      for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
        if (!all.contains(p.roomA)) all.add(p.roomA);
        if (!all.contains(p.roomB)) all.add(p.roomB);
      }
      int missing = 0;
      for (int room : all) if (plan.pathTo(room).isEmpty()) missing++;
      if (missing > 0) {
        unreachable++;
        if (unreachable <= 3) System.out.println("  seed " + s + " pathTo missing " + missing + " rooms");
      }
      if (disc != null) {
        try {
          ItemShuffle.Options io = new ItemShuffle.Options();
          io.enemiesDropKeyItems = true;
          ItemShuffle.Deal id = ItemShuffle.generate(s, io, disc, plan);
          itemOk++;
        } catch (RuntimeException ex) {
          itemFail++;
          itemReasons.merge(String.valueOf(ex.getMessage()), 1, Integer::sum);
          System.out.println("  item fail seed " + s + ": " + ex.getMessage());
        }
      }
    }
    System.out.println("seeds=" + seeds + " roomTarget=" + roomTarget + " pathLimit=" + pathLimit
        + " -> ok=" + ok + " refused=" + refused);
    System.out.println("  attempts histogram: " + attemptsHist);
    System.out.println("  fail reasons: " + failReasons);
    int minL = Integer.MAX_VALUE, maxL = 0, sumL = 0;
    for (int l : lengths) { minL = Math.min(minL, l); maxL = Math.max(maxL, l); sumL += l; }
    if (!lengths.isEmpty())
      System.out.println("  mainPathTarget min/avg/max=" + minL + "/"
          + String.format("%.1f", sumL / (double) lengths.size()) + "/" + maxL);
    System.out.println("  deals with rooms unreachable by pathTo: " + unreachable);
    if (disc != null)
      System.out.println("  ItemShuffle: ok=" + itemOk + " fail=" + itemFail + " " + itemReasons);
  }
}
