package com.ast.re4decomp;

/** Scratch: dump the filtered-pool state of a few rooms. */
public class PcStateDump {
  public static void main(String[] args) {
    DoorState state = PcDoorRoute.filteredState();
    for (String a : args) {
      int room = Integer.parseInt(a.replace("r", ""), 16);
      DoorState.Room r = state.room(room);
      StringBuilder b = new StringBuilder(String.format("r%03x single=%s avail=", room, r.singleDoor));
      for (DoorState.Door d : r.available) b.append(d.area).append(',');
      b.append(" used=");
      for (DoorState.Door d : r.used) b.append(d.area).append(',');
      b.append(" blocked=");
      for (DoorState.Door d : r.blocked) b.append(d.area).append(',');
      System.out.println(b);
    }
  }
}
