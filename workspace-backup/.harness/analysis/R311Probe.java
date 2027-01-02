package com.ast.re4decomp;

/** Scratch: print r311/r312/r30d/r310 links on PC-route deals and the socket rules. */
public class R311Probe {
  public static void main(String[] args) {
    System.out.println("ignoredSource r311:8=" + DoorParity.ignoredSource(0x311, 8)
        + " r311:0=" + DoorParity.ignoredSource(0x311, 0)
        + " | noReturn r311:8=" + DoorParity.noReturn(0x311, 8)
        + " r311:0=" + DoorParity.noReturn(0x311, 0));
    for (int seed = 0; seed < 10; seed++) {
      DoorShuffle.Options o = new DoorShuffle.Options();
      DoorShuffle.Deal d = DoorShuffle.generate(seed, o);
      System.out.println("seed " + seed + " proven=" + d.proven + " refused=" + d.refusedLinks);
      for (DoorShuffle.Link l : d.links) {
        if (l.a.room == 0x311 || l.b.room == 0x311 || l.a.room == 0x30D || l.b.room == 0x30D
            || l.a.room == 0x310 || l.b.room == 0x310)
          System.out.printf("  %s r%03x:%d <-> r%03x:%d%n", l.changed ? "changed" : "kept   ",
              l.a.room, l.a.area, l.b.room, l.b.area);
      }
      for (DoorShuffle.VanillaEdge e : d.vanillaEdges)
        if (e.from.room == 0x311 || e.to.room == 0x311 || e.from.room == 0x30D || e.to.room == 0x30D)
          System.out.printf("  vanilla r%03x:%d -> r%03x:%d%n", e.from.room, e.from.area, e.to.room, e.to.area);
    }
  }
}
