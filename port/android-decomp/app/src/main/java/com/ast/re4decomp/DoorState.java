package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** PC Build B door state model, link primitives, and route-generator stages 1-2.
 *
 * One immutable door object per catalog socket, per-room ordered available/used/blocked
 * lists, and a destination map initialised to the vanilla catalog pairs. The link writer
 * follows PC method 173, the door selector follows 165, dependency cleanup follows 164 and
 * the mandatory straight-path pass follows 175. Main route 174, secondary paths 176 and the
 * CE4 reachability proof remain later stages. The model carries the sample facts the
 * generator must start with:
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
    boolean singleDoor;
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
      this.singleDoor = DoorParity.isSingle(id);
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

  /** PC 164 PostMainPathDependencies row. */
  static final class Dependency {
    final int requiredRoom;
    final int dependentRoom;
    final String doorIdToBlock;

    Dependency(int requiredRoom, int dependentRoom, String doorIdToBlock) {
      this.requiredRoom = requiredRoom;
      this.dependentRoom = dependentRoom;
      this.doorIdToBlock = doorIdToBlock;
    }
  }

  static final class CleanupResult {
    int dependencyDoorsRemoved;
    int malformedIdentifiers;
    int skippedUnknownRooms;
    int prunedRooms;
    int prunedDoors;
    int sparedReservedRooms;
    int keptMainRooms;
  }

  /** PC 164 ApplyDependencyCleanup.
   *
   * Dependency gate is exactly `required in (M union R) AND dependent not in M`; a reserved
   * dependent off the main route does not keep the door. The required room's available list
   * loses one matching event number only (not every duplicate), after the identifier splits
   * into exactly two `:` parts and the second part parses as an integer; the prefix is not
   * used for the lookup. Then MainPathOnlyRooms are walked: a main-route room is kept, an
   * unknown room is skipped, a reserved-only room is spared, and any other known room has
   * AvailableDoors.Clear() with no reciprocal preview removed and no disc/save change. */
  CleanupResult applyDependencyCleanup(Set<Integer> mainRooms, Set<Integer> reservedRooms,
      List<Dependency> dependencies, List<Integer> mainPathOnlyRooms) {
    CleanupResult result = new CleanupResult();
    Set<Integer> main = mainRooms == null ? Collections.<Integer>emptySet() : mainRooms;
    Set<Integer> reserved = reservedRooms == null ? Collections.<Integer>emptySet() : reservedRooms;
    if (dependencies != null) {
      for (Dependency dependency : dependencies) {
        if (dependency == null) continue;
        boolean gate = (main.contains(dependency.requiredRoom)
            || reserved.contains(dependency.requiredRoom))
            && !main.contains(dependency.dependentRoom);
        if (!gate) continue;
        Room required = rooms.get(dependency.requiredRoom);
        if (required == null) {
          result.skippedUnknownRooms++;
          continue;
        }
        String identifier = dependency.doorIdToBlock;
        String[] parts = identifier == null ? new String[0] : identifier.split(":", -1);
        if (parts.length != 2) {
          result.malformedIdentifiers++;
          continue;
        }
        int event;
        try {
          event = Integer.parseInt(parts[1].trim());
        } catch (NumberFormatException ex) {
          result.malformedIdentifiers++;
          continue;
        }
        for (int i = 0; i < required.available.size(); i++) {
          if (required.available.get(i).area == event) {
            required.available.remove(i);
            result.dependencyDoorsRemoved++;
            break;
          }
        }
      }
    }
    if (mainPathOnlyRooms != null) {
      for (Integer idValue : mainPathOnlyRooms) {
        if (idValue == null) continue;
        int id = idValue;
        Room room = rooms.get(id);
        if (room == null) {
          result.skippedUnknownRooms++;
          continue;
        }
        if (main.contains(id)) {
          result.keptMainRooms++;
          continue;
        }
        if (reserved.contains(id)) {
          result.sparedReservedRooms++;
          continue;
        }
        int count = room.available.size();
        room.available.clear();
        result.prunedDoors += count;
        result.prunedRooms++;
      }
    }
    return result;
  }

  /** Inputs for PC 175 CreateMandatoryStraightPaths. The pools mirror the PC reference
   * parameters: pathDoorPool is the available path-door pool (arg3), reservedSourceDoors is
   * the KeyItemRequiredSourceDoors list built by 176 (arg4), and singleDoorRooms is the
   * single-door room pool (arg5). */
  static final class MandatoryOptions {
    final Random random;
    boolean enableKeyItemRequired = true;
    boolean assignmentLeon;
    int mainPathLength;
    final List<Integer> candidateRoomsLeadingToSaddler = new ArrayList<>();
    final List<Room> eligibleSourceRooms = new ArrayList<>();
    final Set<Integer> protectedSecondaryPathRooms = new LinkedHashSet<>();
    final List<Door> pathDoorPool = new ArrayList<>();
    final List<Door> reservedSourceDoors = new ArrayList<>();
    final List<Room> singleDoorRooms = new ArrayList<>();

    MandatoryOptions(Random random) {
      if (random == null) throw new IllegalArgumentException("Missing random source");
      this.random = random;
    }
  }

  static final class MandatoryResult {
    int nextBranchNumber = 1;
    int destinationsSkipped;
    int directLinks;
    int completedBranches;
    int abandonedNoStart;
    int abandonedNoSegmentDoor;
    int abandonedNoAuxDoor;
    int abandonedNoFinalDoor;
    int skippedOneWayWithoutRecord;
    int segmentLinks;
    boolean stoppedForNoReservedDoors;
    boolean stoppedForKeyItemRequiredOff;
  }

  private static boolean containsRoom(List<Room> rooms, Room wanted) {
    for (Room room : rooms) if (room == wanted) return true;
    return false;
  }

  /** PC 175 CreateMandatoryStraightPaths.
   *
   * The successful branch builds optional straight segments to a final reserved door and
   * then links that reserved door to the destination room's first available door. The four
   * documented failure branches each advance the outer destination enumerator without
   * rolling back earlier links: unavailable destination (skip, no branch-number increment),
   * empty segment pool (direct link using the destination's first available door, no random
   * candidate draw), no eligible start door (increment and abandon), no auxiliary door on
   * the reserved room (increment and abandon), and no final destination door (increment and
   * abandon). */
  MandatoryResult createMandatoryStraightPaths(MandatoryOptions options) {
    if (options == null) throw new IllegalArgumentException("Missing options");
    if (options.candidateRoomsLeadingToSaddler.isEmpty())
      throw new IllegalArgumentException("Missing RoomLeadingToSaddler candidates");
    MandatoryResult result = new MandatoryResult();
    int leadingRoomId = options.candidateRoomsLeadingToSaddler.get(
        options.random.nextInt(options.candidateRoomsLeadingToSaddler.size()));
    int maxPathLength = options.mainPathLength > 14 ? Integer.MAX_VALUE : 8;
    if (!options.enableKeyItemRequired) {
      result.stoppedForKeyItemRequiredOff = true;
      return result;
    }
    if (options.reservedSourceDoors.isEmpty()) {
      result.stoppedForNoReservedDoors = true;
      return result;
    }

    List<Integer> destinations = new ArrayList<>();
    destinations.add(leadingRoomId);
    if (options.assignmentLeon) {
      destinations.add(0x40E);
    } else {
      Room r40e = null;
      for (Room room : options.singleDoorRooms) {
        if (room.id == 0x40E) { r40e = room; break; }
      }
      if (r40e != null) options.singleDoorRooms.remove(r40e);
    }

    Set<Integer> reservedRoomIds = new LinkedHashSet<>(options.protectedSecondaryPathRooms);
    reservedRoomIds.add(0x113);
    reservedRoomIds.add(0x228);
    reservedRoomIds.add(0x30D);
    reservedRoomIds.add(0x31B);
    reservedRoomIds.add(0x31C);
    reservedRoomIds.add(0x316);

    List<Room> segmentRooms = new ArrayList<>();
    for (Room room : rooms.values()) {
      if (room.available.size() >= 2 && room.used.isEmpty() && !room.singleDoor
          && !reservedRoomIds.contains(room.id)) segmentRooms.add(room);
    }

    for (int destRoomId : destinations) {
      if (options.reservedSourceDoors.isEmpty()) {
        result.stoppedForNoReservedDoors = true;
        break;
      }
      Room destRoom = null;
      for (Room room : options.singleDoorRooms) {
        if (room.id == destRoomId) { destRoom = room; break; }
      }
      if (destRoom == null || destRoom.available.isEmpty()) {
        result.destinationsSkipped++;
        continue;
      }

      Door finalLinkDoor = options.reservedSourceDoors.get(
          options.random.nextInt(options.reservedSourceDoors.size()));
      options.reservedSourceDoors.remove(finalLinkDoor);
      Room finalRoom = rooms.get(finalLinkDoor.room);
      if (finalRoom != null) {
        finalRoom.available.remove(finalLinkDoor);
        if (!finalRoom.used.contains(finalLinkDoor)) finalRoom.used.add(finalLinkDoor);
      }

      int maxBranch = Math.min(segmentRooms.size(), maxPathLength);
      if (maxBranch < 1) {
        Door destDoor = destRoom.available.get(0);
        createTwoWayLink(finalLinkDoor, destDoor);
        destRoom.available.remove(destDoor);
        if (!destRoom.used.contains(destDoor)) destRoom.used.add(destDoor);
        options.singleDoorRooms.remove(destRoom);
        result.directLinks++;
        result.nextBranchNumber++;
        continue;
      }

      int branchLow = Math.max(1, maxBranch / 5);
      int branchHigh = Math.max(branchLow, maxBranch / 4);
      int branchRoomCount = branchLow + options.random.nextInt(branchHigh + 1 - branchLow);

      List<Door> startCandidates = new ArrayList<>();
      for (Door door : options.pathDoorPool) {
        if (!known.contains(door)) continue;
        Room owner = rooms.get(door.room);
        if (owner == null || !containsRoom(options.eligibleSourceRooms, owner)) continue;
        if (options.protectedSecondaryPathRooms.contains(owner.id)) continue;
        startCandidates.add(door);
      }
      if (startCandidates.isEmpty()) {
        result.abandonedNoStart++;
        result.nextBranchNumber++;
        continue;
      }

      Door sourceDoor = startCandidates.get(options.random.nextInt(startCandidates.size()));
      Room sourceRoom = rooms.get(sourceDoor.room);
      if (sourceRoom != null) {
        sourceRoom.available.remove(sourceDoor);
        if (!sourceRoom.used.contains(sourceDoor)) sourceRoom.used.add(sourceDoor);
      }
      options.pathDoorPool.remove(sourceDoor);
      Door previousDoor = sourceDoor;
      Room previousRoom = sourceRoom;
      List<Room> branchCandidates = new ArrayList<>(segmentRooms);

      for (int i = 0; i < branchRoomCount; i++) {
        if (branchCandidates.isEmpty()) break;
        Room candidate = branchCandidates.get(options.random.nextInt(branchCandidates.size()));
        boolean restricted = candidate.oneWay;
        if (restricted && !candidate.oneWayRecord) {
          result.skippedOneWayWithoutRecord++;
          continue;
        }
        int[] allowedDest = restricted ? candidate.oneWayDestination : null;
        int[] allowedSrc = restricted ? candidate.oneWaySource : null;
        List<Door> available = new ArrayList<>(candidate.available);
        Door entryDoor = null;
        if (restricted) {
          List<Door> entries = new ArrayList<>();
          for (Door door : available) {
            if (containsArea(allowedDest, door.area)) entries.add(door);
          }
          if (!entries.isEmpty()) entryDoor = entries.get(options.random.nextInt(entries.size()));
        } else if (!available.isEmpty()) {
          entryDoor = available.get(options.random.nextInt(available.size()));
        }
        if (entryDoor == null) {
          result.abandonedNoSegmentDoor++;
          break;
        }
        Door exitDoor = null;
        List<Door> exits = new ArrayList<>();
        for (Door door : available) {
          if (door == entryDoor) continue;
          if (restricted && !containsArea(allowedSrc, door.area)) continue;
          exits.add(door);
        }
        if (!exits.isEmpty()) exitDoor = exits.get(options.random.nextInt(exits.size()));
        if (exitDoor == null) {
          result.abandonedNoSegmentDoor++;
          break;
        }
        createTwoWayLink(previousDoor, entryDoor);
        if (previousRoom != null) {
          previousRoom.available.remove(previousDoor);
          if (!previousRoom.used.contains(previousDoor)) previousRoom.used.add(previousDoor);
        }
        candidate.available.remove(entryDoor);
        if (!candidate.used.contains(entryDoor)) candidate.used.add(entryDoor);
        candidate.available.remove(exitDoor);
        if (!candidate.used.contains(exitDoor)) candidate.used.add(exitDoor);
        options.pathDoorPool.remove(entryDoor);
        segmentRooms.remove(candidate);
        branchCandidates.remove(candidate);
        previousRoom = candidate;
        previousDoor = exitDoor;
        result.segmentLinks++;
      }

      if (finalRoom == null) {
        result.abandonedNoAuxDoor++;
        result.nextBranchNumber++;
        continue;
      }
      Door auxDoor = selectEligibleDoor(finalRoom, finalLinkDoor, true, options.random);
      if (auxDoor == null) {
        result.abandonedNoAuxDoor++;
        result.nextBranchNumber++;
        continue;
      }
      createTwoWayLink(previousDoor, auxDoor);
      if (previousRoom != null) {
        previousRoom.available.remove(previousDoor);
        if (!previousRoom.used.contains(previousDoor)) previousRoom.used.add(previousDoor);
      }
      finalRoom.available.remove(auxDoor);
      if (!finalRoom.used.contains(auxDoor)) finalRoom.used.add(auxDoor);
      options.pathDoorPool.remove(auxDoor);

      if (destRoom.available.isEmpty()) {
        result.abandonedNoFinalDoor++;
        result.nextBranchNumber++;
        continue;
      }
      Door destDoor = destRoom.available.get(0);
      destRoom.available.remove(destDoor);
      if (!destRoom.used.contains(destDoor)) destRoom.used.add(destDoor);
      options.singleDoorRooms.remove(destRoom);
      createTwoWayLink(finalLinkDoor, destDoor);
      reservedRoomIds.remove(finalRoom.id);
      result.completedBranches++;
      result.nextBranchNumber++;
    }
    return result;
  }
}
