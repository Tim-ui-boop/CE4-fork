package com.ast.re4decomp;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Scratch: the filtered PC pipeline measured against each legacy story-order check and the
 * anchor shuffle. Usage: PcStoryProbe [seeds] [straight] [verbose] */
public class PcStoryProbe {
  static boolean visitsInOrder(List<Integer> path, int... stops) {
    int next = 0;
    for (int room : path) {
      if (room == stops[next] && ++next == stops.length) return true;
    }
    return false;
  }

  static String names(List<Integer> rooms) {
    StringBuilder b = new StringBuilder();
    for (int r : rooms) b.append(String.format("r%03x ", r));
    return b.toString().trim();
  }

  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 100;
    int straight = args.length > 1 ? Integer.parseInt(args[1]) : 4;
    boolean verbose = args.length > 2 && args[2].equals("v");
    int gateOk = 0, gateRefused = 0, anchorOk = 0, anchorRefused = 0;
    Map<String, Integer> gateReasons = new LinkedHashMap<>();
    Map<String, Integer> checkFail = new LinkedHashMap<>();
    Map<String, Integer> anchorReasons = new LinkedHashMap<>();
    String[] names = {"village visit order", "castle visit order", "gallery approach",
        "grail approach", "island bridge", "holy beast gate", "waste disposal approach",
        "emergency lock approach", "emergency lock", "card lock approach",
        "locked door room approach"};
    for (int s = 0; s < seeds; s++) {
      DoorState state = PcDoorRoute.filteredState();
      Random r = new Random(s);
      DoorState.ShuffledOptions so = new DoorState.ShuffledOptions(r);
      so.mainPathLength = -1;
      DoorState.ShuffledResult sr = state.createShuffledPath(so);
      DoorState.SecondaryOptions sec = new DoorState.SecondaryOptions(r);
      sec.mainPathLength = -1;
      sec.maxStraightPaths = straight;
      state.createSecondaryPaths(sec);
      DoorShuffle.Deal deal;
      try {
        deal = PcDoorRoute.toDeal(state);
        PcDoorRoute.validate(deal);
        gateOk++;
      } catch (DoorShuffle.InvalidRoute ex) {
        gateRefused++;
        gateReasons.merge(ex.getMessage().split(" ")[0], 1, Integer::sum);
        continue;
      }
      boolean[] pass = {
          visitsInOrder(deal.pathTo(0x11F), 0x100, 0x101, 0x118, 0x112, 0x10F, 0x11F),
          visitsInOrder(deal.pathTo(0x203), 0x200, 0x202, 0x207, 0x203),
          deal.pathTo(0x209).contains(0x204),
          deal.pathTo(0x211).contains(0x219),
          deal.pathTo(0x321).contains(0x320),
          !deal.beforeGate(0x31C, 0).contains(0x321),
          deal.pathTo(0x30C).contains(0x30B),
          deal.pathTo(0x329).contains(0x327),
          !deal.beforeGate(0x327, 1).contains(0x329),
          deal.pathTo(0x327).contains(0x326),
          deal.pathTo(0x306).contains(0x305),
      };
      for (int i = 0; i < pass.length; i++) if (!pass[i]) checkFail.merge(names[i], 1, Integer::sum);
      // anchor shuffle redraw loop, exactly like the legacy post-step
      Random anchorRoll = new Random(0x5EED0000L + s);
      boolean anchorsPassed = false;
      String last = null;
      for (int redraw = 0; redraw < 32; redraw++) {
        deal.anchorDest = DoorAnchors.draw(anchorRoll, false);
        try {
          if (DoorAnchors.selfLanding(deal.anchorDest))
            throw new DoorShuffle.InvalidRoute("self");
          DoorProof.validate(deal);
          anchorsPassed = true;
          break;
        } catch (DoorShuffle.InvalidRoute ex) {
          last = ex.getMessage();
        }
      }
      if (anchorsPassed) anchorOk++;
      else {
        anchorRefused++;
        anchorReasons.merge(String.valueOf(last).split(" ")[0], 1, Integer::sum);
      }
      if (verbose && s < 3) {
        System.out.println("seed " + s + ": path174(" + sr.pathRoomIds.size() + ") "
            + names(sr.pathRoomIds));
        System.out.println("  pathTo r11f: " + names(deal.pathTo(0x11F)));
        System.out.println("  pathTo r203: " + names(deal.pathTo(0x203)));
        System.out.println("  pathTo r118: " + names(deal.pathTo(0x118)));
        System.out.println("  pathTo r10f: " + names(deal.pathTo(0x10F)));
        System.out.println("  r100 exits: " + names(deal.pathTo(0x101)));
        for (int i = 0; i < pass.length; i++)
          if (!pass[i]) System.out.println("  FAILED: " + names[i]);
      }
    }
    System.out.println("seeds=" + seeds + " straight=" + straight + " gate " + gateOk + " ok / "
        + gateRefused + " refused " + gateReasons);
    System.out.println("  failed legacy story checks: " + checkFail);
    System.out.println("  anchor shuffle: " + anchorOk + " ok / " + anchorRefused + " refused "
        + anchorReasons);
  }
}
