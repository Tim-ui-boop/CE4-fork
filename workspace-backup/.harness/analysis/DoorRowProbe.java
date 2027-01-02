package com.ast.re4decomp;

/** Scratch: max doors.txt rows and changed pairs for DoorShuffle PC-route deals. */
public class DoorRowProbe {
  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 200;
    int rooms = args.length > 1 ? Integer.parseInt(args[1]) : 0;
    int limit = args.length > 2 ? Integer.parseInt(args[2]) : 0;
    int maxRows = 0, maxPairs = 0, maxAnchor = 0, maxMirror = 0, refusals = 0;
    int worstSeed = -1;
    for (int s = 0; s < seeds; s++) {
      DoorShuffle.Options o = new DoorShuffle.Options();
      o.enabled = true;
      o.minimumRooms = rooms;
      o.straightPaths = limit;
      DoorShuffle.Deal d = DoorShuffle.generate(s, o);
      if (!d.proven) { refusals++; continue; }
      String[] lines = new String(DoorShuffle.formatDoorsFile(d),
          java.nio.charset.StandardCharsets.UTF_8).split("\n");
      int rows = 0;
      for (String l : lines) if (!l.isEmpty() && !l.startsWith("#")) rows++;
      int anchors = 0;
      if (d.anchorDest != null)
        for (int i = 0; i < d.anchorDest.length; i++) {
          if (d.anchorDest[i] == i) continue;
          DoorAnchors.Anchor a = DoorAnchors.ALL[i];
          if (a.hasDoor()) anchors++;
          if (a.hasJump()) anchors++;
        }
      if (rows > maxRows) { maxRows = rows; worstSeed = s; }
      maxPairs = Math.max(maxPairs, d.swappedPairs);
      maxAnchor = Math.max(maxAnchor, anchors);
      maxMirror = Math.max(maxMirror, d.mirrors.size());
    }
    System.out.println("seeds=" + seeds + " roomTarget=" + rooms + " pathLimit=" + limit
        + " refusals=" + refusals + " maxRows=" + maxRows + " (seed " + worstSeed + ")"
        + " maxPairs=" + maxPairs + " maxMirrors=" + maxMirror + " maxAnchorRows=" + maxAnchor);
  }
}
