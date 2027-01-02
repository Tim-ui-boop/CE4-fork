package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Read-only probe: which US catalog rooms map onto PC pool categories. */
public class PcStateProbe {
  public static void main(String[] args) {
    Set<Integer> rooms = new LinkedHashSet<>();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      rooms.add(p.roomA);
      rooms.add(p.roomB);
    }
    System.out.println("catalog pairs: " + DoorCatalog.PAIRS.length + ", rooms: " + rooms.size());
    List<Integer> regular = new ArrayList<>(), single = new ArrayList<>(), oneWay = new ArrayList<>();
    List<Integer> none = new ArrayList<>();
    for (int r : rooms) {
      boolean any = false;
      if (DoorParity.isRegular(r)) { regular.add(r); any = true; }
      if (DoorParity.isSingle(r)) { single.add(r); any = true; }
      if (DoorParity.isOneWay(r)) { oneWay.add(r); any = true; }
      if (!any) none.add(r);
    }
    System.out.println("REGULAR " + regular.size() + ": " + hex(regular));
    System.out.println("SINGLE " + single.size() + ": " + hex(single));
    System.out.println("ONEWAY " + oneWay.size() + ": " + hex(oneWay));
    System.out.println("NO ROW " + none.size() + ": " + hex(none));
    DoorState s = DoorState.fromCatalog();
    System.out.println("state rooms: " + s.rooms().size() + ", doors: " + s.doors().size());
  }

  private static String hex(List<Integer> list) {
    StringBuilder b = new StringBuilder();
    for (int v : list) {
      if (b.length() > 0) b.append(' ');
      b.append(String.format("r%03x", v));
    }
    return b.toString();
  }
}
