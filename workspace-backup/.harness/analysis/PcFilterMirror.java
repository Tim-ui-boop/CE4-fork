package com.ast.re4decomp;

import java.nio.charset.StandardCharsets;
import java.util.Random;

/** Scratch: seeds 0..n-1 of the filtered pipeline - accepted? mirror row written? */
public class PcFilterMirror {
  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 10;
    for (int s = 0; s < seeds; s++) {
      DoorState state = PcDoorRoute.filteredState();
      Random random = new Random(s);
      DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(random);
      so.mainPathLength = -1;
      so.enableKeyItemRequired = true;
      state.createShuffledPath(so);
      DoorState.SecondaryOptions sec = new DoorState.SecondaryOptions(random);
      sec.mainPathLength = -1;
      sec.enableKeyItemRequired = true;
      sec.maxStraightPaths = 4;
      state.createSecondaryPaths(sec);
      DoorShuffle.Deal deal = PcDoorRoute.toDeal(state);
      String out;
      try {
        PcDoorRoute.validate(deal);
        out = "ok";
      } catch (DoorShuffle.InvalidRoute e) {
        out = "REFUSED " + e.getMessage();
      }
      String text = new String(DoorShuffle.formatDoorsFile(deal), StandardCharsets.UTF_8);
      int rows = 0;
      String quarry = "";
      for (String line : text.split("\n")) {
        if (line.startsWith("#") || line.isEmpty()) continue;
        rows++;
        if (line.startsWith("10e ")) quarry += "\n      " + line;
      }
      System.out.println("seed " + s + ": " + out + " links=" + deal.links.size() + " edges="
          + deal.vanillaEdges.size() + " mirrors=" + deal.mirrors.size() + " rows=" + rows
          + " changed=" + deal.swappedPairs + quarry);
    }
  }
}
