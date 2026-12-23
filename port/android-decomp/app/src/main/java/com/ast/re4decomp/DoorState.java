package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** PC Build B door state model and link primitives (route-generator stage 1).
 *
 * One immutable door object per catalog socket, per-room ordered available/used/blocked
 * lists, and a destination map initialised to the vanilla catalog pairs. The link writer
 * follows PC method 173 and the door selector follows method 165. Route construction
 * (174/175/176) and the CE4 reachability proof are later stages; this class only carries
 * the sample facts the generator must start with:
 * - a socket in {@link DoorParity#NO_RETURN} can never be linked (only r332:0 bypasses the
 *   destination-side update after a source write);
 * - reserved key source doors stay out of random source draws ({@link DoorParity#pcSource})
 *   but remain linkable through cleanup/required links ({@link DoorParity#pcCleanupSource});
 * - pool rooms may stay untouched; the model never forces every room into a deal.
 */
final class DoorState {
  static final class Door {
    final int room;
    final int area;
    final int arrPart;
    final float arrX, arrY, arrZ, arrAng;
    Door vanilla;

    Door(int room, int area, int arrPart, float arrX, float arrY, float arrZ, float arrAng) {
      this.room = room;
      this.area = area;
      this.arrPart = arrPart;
      this.arrX = arrX;
      this.arrY = arrY;
      this.arrZ = arrZ;
      this.arrAng = arrAng;
    }

    String key() { return room + ":" + area; }
  }

  static final class Room {
    final int id;
    final boolean oneWay;
    final boolean oneWayRecord;
    final int[] oneWaySource;
    final int[] oneWayDestination;
    final List<Door> available = new ArrayList<>();
    final List<Door> used = new ArrayList<>();
    final List<Door> blocked = new ArrayList<>();

    Room(int id, boolean oneWay, boolean oneWayRecord, int[] oneWaySource,
        int[] oneWayDestination) {
      this.id = id;
      this.oneWay = oneWay;
      this.oneWayRecord = oneWayRecord;
      this.oneWaySource = oneWaySource;
      this.oneWayDestination = oneWayDestination;
    }
  }

  private final Map<Integer, Room> rooms = new LinkedHashMap<>();
  private final List<Door> doors = new ArrayList<>();
  private final Set<Door> known = Collections.newSetFromMap(new IdentityHashMap<Door, Boolean>());
  private final Map<Door, Door> destinations = new IdentityHashMap<>();
  private final Map<Integer, Door> byKey = new LinkedHashMap<>();

  /** Build the full US door model from the verified catalog pairs. DoorCatalog order is the
   * per-room available order; a catalog pair starts as both directions' vanilla destination. */
  static DoorState fromCatalog() {
    DoorState state = new DoorState();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      Room ra = state.productionRoom(p.roomA);
      Room rb = state.productionRoom(p.roomB);
      Door a = new Door(p.roomA, p.areaA, p.partToA,
          p.xToA, p.yToA, p.zToA, p.angToA);
      Door b = new Door(p.roomB, p.areaB, p.partToB,
          p.xToB, p.yToB, p.zToB, p.angToB);
      a.vanilla = b;
      b.vanilla = a;
      state.register(ra, a);
      state.register(rb, b);
      state.destinations.put(a, b);
      state.destinations.put(b, a);
    }
    return state;
  }

  /** Empty fixture state; tests and later stages may add rooms and doors directly. */
  static DoorState empty() {
    return new DoorState();
  }

  Room addRoom(int id, boolean oneWay, int[] sourceAreas, int[] destinationAreas) {
    if (rooms.containsKey(id))
      throw new IllegalArgumentException("Duplicate room r" + Integer.toHexString(id));
    boolean record = oneWay && (sourceAreas != null || destinationAreas != null);
    Room room = new Room(id, oneWay, record, sourceAreas, destinationAreas);
    rooms.put(id, room);
    return room;
  }

  Door addDoor(Room room, int area) {
    return addDoor(room, area, 0, 0f, 0f, 0f, 0f);
  }

  Door addDoor(Room room, int area, int arrPart, float x, float y, float z, float angle) {
    if (room == null || rooms.get(room.id) != room)
      throw new IllegalArgumentException("Room is not part of this state");
    Door door = new Door(room.id, area, arrPart, x, y, z, angle);
    door.vanilla = door;
    register(room, door);
    destinations.put(door, door);
    return door;
  }

  private Room productionRoom(int id) {
    Room room = rooms.get(id);
    if (room == null) {
      boolean oneWay = DoorParity.isOneWay(id);
      room = new Room(id, oneWay, oneWay,
          oneWay ? DoorParity.oneWaySourceAreas(id) : null,
          oneWay ? DoorParity.oneWayDestinationAreas(id) : null);
      rooms.put(id, room);
    }
    return room;
  }

  private void register(Room room, Door door) {
    if (!known.add(door)) throw new IllegalArgumentException("Door already registered " + door.key());
    room.available.add(door);
    doors.add(door);
    int key = key(door.room, door.area);
    if (!byKey.containsKey(key)) byKey.put(key, door);
  }

  private static int key(int room, int area) { return room << 8 | (area & 0xFF); }

  Room room(int id) { return rooms.get(id); }

  Door find(int room, int area) { return byKey.get(key(room, area)); }

  List<Room> rooms() { return new ArrayList<>(rooms.values()); }

  List<Door> doors() { return Collections.unmodifiableList(doors); }

  Door vanilla(Door door) { return door == null ? null : door.vanilla; }

  Door destination(Door door) { return destinations.get(door); }

  boolean isChanged(Door door) {
    Door current = destinations.get(door);
    return current != null && current != door.vanilla;
  }

  List<Door> changedDoors() {
    List<Door> changed = new ArrayList<>();
    for (Door door : doors) if (isChanged(door)) changed.add(door);
    return changed;
  }

  private static boolean containsArea(int[] areas, int area) {
    if (areas == null) return false;
    for (int value : areas) if (value == area) return true;
    return false;
  }

  /** True when the door has Return data and may appear in a link at all. */
  static boolean returnable(Door door) {
    return door != null && !DoorParity.noReturn(door.room, door.area);
  }

  /** Random source draw eligibility: reserved key doors are excluded; use the raw source
   * allowlist helpers below only for required links and cleanup pairing. */
  static boolean drawSource(Door door) {
    return returnable(door) && DoorParity.pcSource(door.room, door.area);
  }

  /** Link rule case 1 (path/required): a source-allowlisted door may arrive at a
   * destination-allowlisted door, including a reserved key source used by a required link. */
  static boolean pathLinkAllowed(Door source, Door destination) {
    return returnable(source) && returnable(destination)
        && DoorParity.pcCleanupSource(source.room, source.area)
        && DoorParity.pcDestination(destination.room, destination.area);
  }

  /** Link rule case 3 (176 leftover cleanup): any two remaining source-allowlisted doors,
   * with no destination allowlist filter. */
  static boolean cleanupLinkAllowed(Door a, Door b) {
    return returnable(a) && returnable(b)
        && DoorParity.pcCleanupSource(a.room, a.area)
        && DoorParity.pcCleanupSource(b.room, b.area);
  }

  /** PC 165 SelectEligibleDoor. Starts from the room's current available list, excludes the
   * passed door by object (never all doors sharing its event number), applies a direction
   * allowlist only for a one-way room with a restriction record, and returns null without
   * calling nextInt when the candidate list is empty. A one-element list still calls
   * nextInt(1). The helper does not remove the door or write any link. */
  Door selectEligibleDoor(Room room, Door exclude, boolean destinationDirection, Random random) {
    if (room == null) throw new IllegalArgumentException("Missing room");
    if (random == null) throw new IllegalArgumentException("Missing random source");
    boolean restricted = room.oneWay && room.oneWayRecord;
    int[] allowed = restricted
        ? (destinationDirection ? room.oneWayDestination : room.oneWaySource) : null;
    if (restricted && (allowed == null || allowed.length == 0)) return null;
    List<Door> candidates = new ArrayList<>();
    for (Door door : room.available) {
      if (door == exclude) continue;
      if (restricted && !containsArea(allowed, door.area)) continue;
      candidates.add(door);
    }
    if (candidates.isEmpty()) return null;
    return candidates.get(random.nextInt(candidates.size()));
  }

  /** PC 173 CreateTwoWayLink, modelled on the destination map.
   *
   * Both doors must exist in the state. A missing Return file on either side leaves the
   * model untouched; the r332:0 destination bypass still returns without a link when its
   * own Return data is missing, and when present it updates only the source side. A normal
   * link writes both destination entries. Like PC 173 this method does not require the doors
   * to be unused or move them between available/used lists; callers own that bookkeeping. */
  boolean createTwoWayLink(Door source, Door destination) {
    if (source == null || destination == null) return false;
    if (!known.contains(source) || !known.contains(destination)) return false;
    if (DoorParity.noReturn(source.room, source.area)) return false;
    if (DoorParity.noReturn(destination.room, destination.area)) return false;
    destinations.put(source, destination);
    if (DoorParity.returnBypass(destination.room, destination.area)) return true;
    destinations.put(destination, source);
    return true;
  }

  /** Move one door from available to used without writing or changing a link. */
  void markUsed(Door door) {
    Room room = owner(door);
    room.available.remove(door);
    if (!room.used.contains(door)) room.used.add(door);
  }

  /** Quarantine one door: available becomes blocked, destination stays vanilla. */
  void markBlocked(Door door) {
    Room room = owner(door);
    room.available.remove(door);
    if (!room.blocked.contains(door)) room.blocked.add(door);
  }

  private Room owner(Door door) {
    if (door == null || !known.contains(door))
      throw new IllegalArgumentException("Door is not part of this state");
    return rooms.get(door.room);
  }
}
