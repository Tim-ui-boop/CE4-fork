package com.ast.re4decomp;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Scratch: which catalog rooms can the active legacy Campaign (+anchor shuffle) actually
 * rewire, and which stay vanilla? Counts changed links per room over both modes. */
public class ActiveShuffleAudit {
  public static void main(String[] args) {
    int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 120;
    Map<Integer, Integer> changedDeals = new TreeMap<>();
    Set<Integer> all = new TreeSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) { all.add(p.roomA); all.add(p.roomB); }
    Map<Integer, Integer> roomDeals = new TreeMap<>();
    DoorShuffle.Deal first = null;
    int deals = 0;
    for (boolean local : new boolean[]{false, true}) {
      for (int s = 0; s < seeds; s++) {
        DoorShuffle.Options o = new DoorShuffle.Options();
        o.sameStageOnly = local;
        DoorShuffle.Deal d;
        try {
          d = DoorShuffle.generate(s, o);
        } catch (RuntimeException e) {
          continue;
        }
        if (!d.proven) continue;
        if (first == null) first = d;
        deals++;
        Set<Integer> touched = new TreeSet<>();
        for (DoorShuffle.Link l : d.links) {
          if (!l.changed) continue;
          touched.add(l.a.room);
          touched.add(l.b.room);
        }
        for (DoorShuffle.VanillaEdge e : d.vanillaEdges) {
          touched.add(e.from.room);
          touched.add(e.to.room);
        }
        if (d.anchorDest != null) {
          for (int i = 0; i < d.anchorDest.length; i++)
            if (d.anchorDest[i] != i) touched.add(DoorAnchors.ALL[i].srcRoom);
        }
        for (int r : touched) changedDeals.merge(r, 1, Integer::sum);
        for (int r : all) if (!touched.contains(r)) roomDeals.merge(r, 1, Integer::sum);
      }
    }
    System.out.println("deals=" + deals);
    System.out.println("=== rooms whose doors/anchor changed in at least one deal ===");
    StringBuilder a = new StringBuilder(), b = new StringBuilder();
    for (int r : all) {
      int c = changedDeals.getOrDefault(r, 0);
      if (c > 0) a.append(String.format("r%03x:%d ", r, c));
      else b.append(String.format("r%03x ", r));
    }
    System.out.println("CHANGED (" + changedDeals.size() + "): " + a);
    System.out.println("NEVER CHANGED (" + (all.size() - changedDeals.size()) + "): " + b);
    // static classification
    Set<Integer> corridor = new LinkedHashSet<>();
    for (int r : DoorParity.DRAWN_REGULAR) corridor.add(r);
    for (int r : DoorParity.DRAWN_DIRECTIONAL) corridor.add(r);
    Set<Integer> roleOrder = new LinkedHashSet<>();
    for (int r : DoorParity.ROLE_ORDER) roleOrder.add(r);
    Set<Integer> seam = new LinkedHashSet<>();
    for (int r : DoorParity.SEAM_ROOMS) seam.add(r);
    Set<Integer> transitions = new LinkedHashSet<>();
    for (int[] t : DoorParity.TRANSITIONS) { transitions.add(t[0]); transitions.add(t[1]); }
    Set<Integer> keyed = new LinkedHashSet<>();
    for (int[] row : DoorShuffle.KEYED_DOOR_ROOMS) keyed.add(row[0]);
    System.out.println("=== static sets ===");
    System.out.println("corridor pool (" + corridor.size() + "): " + names(corridor));
    System.out.println("ROLE_ORDER (" + roleOrder.size() + "): " + names(roleOrder));
    System.out.println("SEAM (" + seam.size() + "): " + names(seam));
    System.out.println("TRANSITIONS rooms (" + transitions.size() + "): " + names(transitions));
    System.out.println("KEYED_DOOR_ROOMS (" + keyed.size() + "): " + names(keyed));
    System.out.println("=== never changed detail ===");
    for (int r : all) {
      if (changedDeals.getOrDefault(r, 0) > 0) continue;
      StringBuilder tags = new StringBuilder();
      if (corridor.contains(r)) tags.append("CORRIDOR ");
      if (roleOrder.contains(r)) tags.append("ROLE_ORDER ");
      if (seam.contains(r)) tags.append("SEAM ");
      if (keyed.contains(r)) tags.append("KEY_LOCKED ");
      for (int[] t : DoorParity.TRANSITIONS)
        if (t[0] == r || t[1] == r) tags.append(String.format("TRANSITION(%s%03x->%s%03x) ",
            t[0] == r ? "*" : "", t[0], t[1] == r ? "*" : "", t[1]));
      System.out.println(String.format("r%03x %s", r, tags));
    }
  }

  static String names(Iterable<Integer> rooms) {
    StringBuilder b = new StringBuilder();
    for (int r : rooms) {
      if (b.length() > 0) b.append(' ');
      b.append(String.format("r%03x", r));
    }
    return b.toString();
  }
}
