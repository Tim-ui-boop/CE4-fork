package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.List;

/** Scratch: PC-route graph shape — main path target vs. BFS distance r100 -> final arena,
 * loops (self-links) and room counts, across seeds and room-target options. */
public class RouteLengthProbe {
  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 100;
    int roomTarget = args.length > 1 ? Integer.parseInt(args[1]) : 0;
    int pathLimit = args.length > 2 ? Integer.parseInt(args[2]) : 0;
    int[] buckets = new int[6]; // 0:<=5 1:6-10 2:11-15 3:16-20 4:21-30 5:>30
    List<Integer> mainLen = new ArrayList<>();
    List<Integer> finalDist = new ArrayList<>();
    int selfLinks = 0, changedPairs = 0, linksTotal = 0;
    int sameStageSelf = 0;
    for (int s = 0; s < seeds; s++) {
      DoorShuffle.Options o = new DoorShuffle.Options();
      o.minimumRooms = roomTarget;
      o.straightPaths = pathLimit;
      DoorShuffle.Deal d = DoorShuffle.generate(s, o);
      if (!d.proven) continue;
      mainLen.add(d.selectedRoomCount);
      // Shortest room chain from the start house to the Saddler arena over the dealt graph
      // (links, blocked vanilla ends, mirror, transitions with the shuffled anchors).
      List<Integer> path = d.pathFrom(0x100, 0x332, -1);
      int dist = path.isEmpty() ? -1 : path.size() - 1;
      finalDist.add(dist);
      if (dist >= 0) {
        if (dist <= 5) buckets[0]++;
        else if (dist <= 10) buckets[1]++;
        else if (dist <= 15) buckets[2]++;
        else if (dist <= 20) buckets[3]++;
        else if (dist <= 30) buckets[4]++;
        else buckets[5]++;
      }
      for (DoorShuffle.Link l : d.links) {
        linksTotal++;
        if (l.changed) changedPairs++;
        if (l.a.room == l.b.room) selfLinks++;
      }
    }
    System.out.println("seeds=" + seeds + " roomTarget=" + roomTarget + " pathLimit=" + pathLimit);
    int mMin = 999, mMax = 0, mSum = 0;
    for (int v : mainLen) { mMin = Math.min(mMin, v); mMax = Math.max(mMax, v); mSum += v; }
    System.out.println("  rooms on main path min/avg/max = " + mMin + "/"
        + String.format("%.1f", mSum / (double) mainLen.size()) + "/" + mMax);
    int fMin = 999, fMax = 0, fSum = 0;
    for (int v : finalDist) { fMin = Math.min(fMin, v); fMax = Math.max(fMax, v); fSum += v; }
    System.out.println("  r100 -> r332 rooms min/avg/max = " + fMin + "/"
        + String.format("%.1f", fSum / (double) finalDist.size()) + "/" + fMax);
    System.out.println("  final-arena distance buckets <=5:" + buckets[0] + " 6-10:" + buckets[1]
        + " 11-15:" + buckets[2] + " 16-20:" + buckets[3] + " 21-30:" + buckets[4] + " >30:" + buckets[5]);
    System.out.println("  self-links=" + selfLinks + " changedPairs=" + changedPairs
        + " links=" + linksTotal);
  }
}
