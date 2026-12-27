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

/** PC Build B door state model, link primitives, and route-generator stages 1-3.
 *
 * One immutable door object per catalog socket, per-room ordered available/used/blocked
 * lists, and a destination map initialised to the vanilla catalog pairs. The link writer
 * follows PC method 173, the door selector follows 165, dependency cleanup follows 164, the
 * mandatory straight-path pass follows 175, the main path follows 174 and the secondary
 * paths and cleanup follow 176. The CE4 reachability proof and activation gate remain later
 * stages. The model carries the sample facts the generator must start with:
 * - a socket in {@link DoorParity#NO_RETURN} can never be linked (only r332:0 bypasses the
 *   destination-side update after a source write);
 * - PC 174/176 filter with the restriction dictionaries directly; reserved key doors stay
 *   in the ordinary pools and can be drawn (stage 3 IL evidence), while 174 protects up to
 *   two key-source rooms from the main pool and 176 reserves protected rooms' key doors for
 *   175;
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

  /** PC DoorSwapper instance state shared by 174 and 176. */
  final Set<Door> usedDoors =
      Collections.newSetFromMap(new IdentityHashMap<Door, Boolean>());
  final Set<Integer> mainPathRoomsUsed = new LinkedHashSet<>();
  final Set<Integer> protectedSecondaryPathRooms = new LinkedHashSet<>();
  final Set<Integer> guaranteedEndRoomIds = new LinkedHashSet<>();
  int mainPathFinalRoomId = -1;
  /** CE4 filtered-pool mode: catalog leaf rooms missing from PC SingleDoorRooms carry a
   * US_SINGLE row (DoorParity.filteredSingleArea) and count as single-door termini; r112 and
   * r10e are ordinary rooms here (see DoorParity.filteredSingleArea), and the
   * SecondaryOnlyOneWayRooms (r214, r327) draw as ordinary one-way rooms so the 174 walk
   * can cover them. */
  boolean usSingles;

  private boolean secondaryOnly(int id) {
    return DoorParity.isSecondary(id) && !usSingles;
  }

  DoorState() {
    for (int id : DoorParity.GUARANTEED_END_ROOMS) guaranteedEndRoomIds.add(id);
  }

  /** Build the full US door model from the verified catalog pairs. DoorCatalog order is the
   * per-room available order; a catalog pair starts as both directions' vanilla destination. */
  static DoorState fromCatalog() {
    return fromCatalog(false);
  }

  /** Full catalog state; {@code usSingles} adds the US_SINGLE leaf rows (CE4 filtered pool). */
  static DoorState fromCatalog(boolean usSingles) {
    DoorState state = new DoorState();
    state.usSingles = usSingles;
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

  /** Build the PC Build B working state: only the rooms in {@code pool} exist and take part
   * in the 174/176 draw pools. A door whose vanilla partner room is outside the pool is
   * quarantined (blocked, destination unchanged) so the pool rooms keep their US seam. */
  static DoorState fromCatalogPool(Set<Integer> pool) {
    DoorState state = new DoorState();
    for (DoorCatalog.Pair p : DoorCatalog.PAIRS) {
      boolean inA = pool.contains(p.roomA), inB = pool.contains(p.roomB);
      if (!inA && !inB) continue;
      Door a = null, b = null;
      if (inA) {
        Room ra = state.productionRoom(p.roomA);
        a = new Door(p.roomA, p.areaA, p.partToA,
            p.xToA, p.yToA, p.zToA, p.angToA);
        state.register(ra, a);
      }
      if (inB) {
        Room rb = state.productionRoom(p.roomB);
        b = new Door(p.roomB, p.areaB, p.partToB,
            p.xToB, p.yToB, p.zToB, p.angToB);
        state.register(rb, b);
      }
      if (a != null && b != null) {
        a.vanilla = b;
        b.vanilla = a;
        state.destinations.put(a, b);
        state.destinations.put(b, a);
      } else {
        Door kept = a != null ? a : b;
        kept.vanilla = kept;
        state.destinations.put(kept, kept);
        Room owner = state.rooms.get(kept.room);
        owner.available.remove(kept);
        if (!owner.blocked.contains(kept)) owner.blocked.add(kept);
      }
    }
    return state;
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
      if (usSingles) room.singleDoor = DoorParity.filteredSingleArea(id) >= 0;
      rooms.put(id, room);
    }
    return room;
  }

  /** Single-door area for the branch terminus and cleanup links: PC SingleDoorRestrictions,
   * plus the US_SINGLE rows in CE4 filtered-pool mode (without r112/r10e, see
   * DoorParity.filteredSingleArea). */
  private int singleAreaFor(int room) {
    return usSingles ? DoorParity.filteredSingleArea(room) : DoorParity.singleArea(room);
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

  /* ---------- Stage 3: PC 174 CreateShuffledPath and 176 CreateSecondaryPaths ---------- */

  /** One HardcodedPaths entry: source room, source event, destination room and the
   * destination event to quarantine. Build B initializes this map empty and has no writer,
   * so both 174 hardcoded branches are inert in the shipped binary; the model keeps the
   * input so a future map can still be exercised and tested. */
  static final class HardcodedPath {
    final int sourceRoom;
    final int exitEvent;
    final int destinationRoom;
    final int destinationEventToBlock;

    HardcodedPath(int sourceRoom, int exitEvent, int destinationRoom,
        int destinationEventToBlock) {
      this.sourceRoom = sourceRoom;
      this.exitEvent = exitEvent;
      this.destinationRoom = destinationRoom;
      this.destinationEventToBlock = destinationEventToBlock;
    }
  }

  /** Inputs for PC 174 CreateShuffledPath. default roomDependencies is the static 187 table
   * and hardcodedPaths starts empty, matching the shipped initializer. */
  static final class ShuffledOptions {
    final Random random;
    boolean enableKeyItemRequired = true;
    int mainPathLength = -1;
    final Map<Integer, Integer> roomDependencies = new LinkedHashMap<>();
    final List<HardcodedPath> hardcodedPaths = new ArrayList<>();

    ShuffledOptions(Random random) {
      if (random == null) throw new IllegalArgumentException("Missing random source");
      this.random = random;
      for (int[] row : DoorParity.ROOM_DEPENDENCIES)
        roomDependencies.put(row[0], row[1]);
    }
  }

  static final class ShuffledResult {
    int eligibleRoomCount;
    int targetPathLength;
    int protectedCriticalRooms;
    int forcedAnchors;
    int selectedEndRoom;
    int mainPathLinks;
    int destinationSkippedMissingDoor;
    int destinationSkippedNoDoor;
    int anchorRecoveryLinks;
    int anchorRecoveryMissingDoor;
    int failedNoAvailableDoor;
    int lastRemainingRoom;
    int quarantinedDependents;
    int requiredLinks;
    int requiredSkippedNoDestination;
    int failedRequiredSourceRoom;
    int failedFinalRoomDoor;
    int failedEndRoomDoor;
    int quarantinedTerminusDoors;
    int quarantinedHardcodedDoors;
    int quarantinedHardcodedRooms;
    final List<Integer> pathRoomIds = new ArrayList<>();
    CleanupResult cleanup;
  }

  private static boolean hasArea(int[] areas, int area) {
    if (areas == null) return false;
    for (int value : areas) if (value == area) return true;
    return false;
  }

  private Door firstAvailableDoor(Room room, int area) {
    if (room == null) return null;
    for (Door door : room.available) if (door.area == area) return door;
    return null;
  }

  /** PC FindTriggerByEventNumber: searches the room's full trigger list, not only its
   * available doors. */
  private Door findTrigger(int roomId, int area) {
    for (Door door : doors) if (door.room == roomId && door.area == area) return door;
    return null;
  }

  private void blockAllDoors(Room room) {
    for (Door door : new ArrayList<>(room.available)) {
      room.available.remove(door);
      if (!room.blocked.contains(door)) room.blocked.add(door);
    }
  }

  private boolean roomHasUsedTrigger(Room room) {
    for (Door door : usedDoors) if (door.room == room.id) return true;
    return false;
  }

  /** LINQ OrderBy(_ => _random.Next()): one unbounded draw per element, stable order. */
  private static <T> List<T> pcOrderByRandom(List<T> input, Random random) {
    int n = input.size();
    int[] keys = new int[n];
    for (int i = 0; i < n; i++) keys[i] = random.nextInt() & 0x7fffffff;
    List<T> out = new ArrayList<>(input);
    for (int i = 1; i < n; i++) {
      T value = out.get(i);
      int key = keys[i];
      int j = i - 1;
      while (j >= 0 && keys[j] > key) {
        keys[j + 1] = keys[j];
        out.set(j + 1, out.get(j));
        j--;
      }
      keys[j + 1] = key;
      out.set(j + 1, value);
    }
    return out;
  }

  /** PC 174 CreateShuffledPath.
   *
   * Build B's main route state machine. It draws a random subset of the eligible multi-door
   * rooms (eligible = not single-door and not SecondaryOnlyOneWay), protects up to two
   * critical key-source rooms and one multi-door anchor (r204/r306/r211), picks the end room
   * from {r11f,r212} (or {r210} when r201 is protected), then walks the path: each iteration
   * filters the current room's available doors by its restriction record, draws a source
   * door, draws a destination index from a filtered copy of the remaining pool (the index is
   * removed from availablePathRooms, not from the filtered copy), and links two-way. Empty
   * source doors return immediately; empty destination doors remove that pool index; empty
   * selectable pool tries anchor recovery and otherwise stops the loop without rolling back
   * earlier links. Remaining dependency-dependent rooms can be quarantined, required rooms
   * are appended, and the final link joins the last room to the chosen end room, whose
   * remaining doors move to used without links. No hardcoded-path entry exists in Build B. */
  /** PC 360's "Eligible rooms for main path: N." count: every room that can join the 174
   * main-path pool (not a single-door leaf, not secondary-only in the legacy pool model).
   * Same predicate as the allEligibleRooms list createShuffledPath builds. */
  int eligiblePathRoomCount() {
    int n = 0;
    for (Room room : rooms.values())
      if (!room.singleDoor && !secondaryOnly(room.id)) n++;
    return n;
  }

  ShuffledResult createShuffledPath(ShuffledOptions options) {
    if (options == null) throw new IllegalArgumentException("Missing options");
    Random random = options.random;
    ShuffledResult result = new ShuffledResult();
    // PC creates the ShuffledRooms directory and writes files here; the model stays in memory.
    mainPathRoomsUsed.clear();

    List<Room> allEligibleRooms = new ArrayList<>();
    for (Room room : rooms.values())
      if (!room.singleDoor && !secondaryOnly(room.id)) allEligibleRooms.add(room);
    List<Room> availablePathRooms = new ArrayList<>();
    result.eligibleRoomCount = allEligibleRooms.size();
    int target = allEligibleRooms.size();
    if (options.mainPathLength > -1)
      target = Math.min(options.mainPathLength, allEligibleRooms.size());
    result.targetPathLength = target;
    for (int i = 0; i < target; i++)
      availablePathRooms.add(allEligibleRooms.remove(random.nextInt(allEligibleRooms.size())));

    if (options.enableKeyItemRequired) {
      List<Room> critical = new ArrayList<>();
      Set<Integer> seen = new LinkedHashSet<>();
      for (int[] row : DoorParity.KEY_LOCKED) {
        int roomId = row[0];
        if (!seen.add(roomId)) continue;
        if (roomId == 0x100) continue;
        Room room = rooms.get(roomId);
        if (room != null) critical.add(room);
      }
      int protect = Math.min(2, critical.size());
      List<Room> selected = new ArrayList<>();
      for (int i = 0; i < protect; i++)
        selected.add(critical.remove(random.nextInt(critical.size())));
      for (Room room : selected) {
        availablePathRooms.remove(room);
        protectedSecondaryPathRooms.add(room.id);
        result.protectedCriticalRooms++;
      }
    }

    List<Integer> multiDoorAnchors = new ArrayList<>();
    multiDoorAnchors.add(0x204);
    for (int anchor : new int[] {0x306, 0x211})
      if (!protectedSecondaryPathRooms.contains(anchor)) multiDoorAnchors.add(anchor);
    if (target > 1) {
      List<Room> candidates = new ArrayList<>();
      for (int anchor : multiDoorAnchors) {
        Room room = rooms.get(anchor);
        if (room == null) continue;
        if (!availablePathRooms.contains(room) && !allEligibleRooms.contains(room)) continue;
        if (protectedSecondaryPathRooms.contains(room.id)) continue;
        candidates.add(room);
      }
      boolean alreadyInPath = false;
      for (Room room : candidates)
        if (availablePathRooms.contains(room)) {
          alreadyInPath = true;
          break;
        }
      if (!candidates.isEmpty() && !alreadyInPath) {
        Room chosen = candidates.get(random.nextInt(candidates.size()));
        Room swapOut = null;
        for (Room room : availablePathRooms)
          if (!multiDoorAnchors.contains(room.id)) {
            swapOut = room;
            break;
          }
        if (swapOut != null) {
          availablePathRooms.remove(swapOut);
          allEligibleRooms.add(swapOut);
          if (allEligibleRooms.contains(chosen)) {
            availablePathRooms.add(chosen);
            allEligibleRooms.remove(chosen);
            result.forcedAnchors++;
          }
        }
      }
    }

    List<Integer> endCandidates = new ArrayList<>();
    if (protectedSecondaryPathRooms.contains(0x201)) {
      endCandidates.add(0x210);
    } else {
      endCandidates.add(0x11F);
      endCandidates.add(0x212);
    }
    int endId = endCandidates.get(random.nextInt(endCandidates.size()));
    Room endRoom = rooms.get(endId);
    if (endRoom == null) throw new IllegalArgumentException("Missing main path end room");
    mainPathFinalRoomId = endId;
    result.selectedEndRoom = endId;

    for (HardcodedPath hardcoded : options.hardcodedPaths) {
      Room source = rooms.get(hardcoded.sourceRoom);
      if (source != null) {
        Door sourceDoor = firstAvailableDoor(source, hardcoded.exitEvent);
        if (sourceDoor != null) {
          source.available.remove(sourceDoor);
          if (!source.blocked.contains(sourceDoor)) source.blocked.add(sourceDoor);
        }
      }
      Room dest = rooms.get(hardcoded.destinationRoom);
      if (dest == null) continue;
      Door destDoor = firstAvailableDoor(dest, hardcoded.destinationEventToBlock);
      if (destDoor != null) {
        dest.available.remove(destDoor);
        if (!dest.blocked.contains(destDoor)) dest.blocked.add(destDoor);
      }
      if (!availablePathRooms.contains(dest) && allEligibleRooms.contains(dest)) {
        availablePathRooms.add(dest);
        allEligibleRooms.remove(dest);
      }
    }

    List<Integer> path = new ArrayList<>();
    path.add(0x100);
    Room currentRoom = rooms.get(0x100);
    if (currentRoom == null) throw new IllegalArgumentException("Missing starting room r100");

    while (!availablePathRooms.isEmpty()) {
      Room current = currentRoom;
      List<Door> available = new ArrayList<>(current.available);

      HardcodedPath hardcoded = null;
      for (HardcodedPath entry : options.hardcodedPaths)
        if (entry.sourceRoom == current.id) {
          hardcoded = entry;
          break;
        }
      if (hardcoded != null) {
        Room dest = rooms.get(hardcoded.destinationRoom);
        if (dest != null) {
          mainPathRoomsUsed.add(dest.id);
          path.add(dest.id);
          Door sourceTrigger = findTrigger(current.id, hardcoded.exitEvent);
          if (sourceTrigger != null) {
            Door destTrigger = findTrigger(dest.id, hardcoded.destinationEventToBlock);
            if (destTrigger != null) {
              createTwoWayLink(sourceTrigger, destTrigger);
              current.available.remove(sourceTrigger);
              if (!current.used.contains(sourceTrigger)) current.used.add(sourceTrigger);
              dest.available.remove(destTrigger);
              if (!dest.used.contains(destTrigger)) dest.used.add(destTrigger);
            }
          }
          availablePathRooms.remove(dest);
          currentRoom = dest;
          continue;
        }
      }

      List<Room> preFilter = new ArrayList<>(availablePathRooms);
      Room hardcodedDest = null;
      for (Room room : preFilter) {
        for (HardcodedPath entry : options.hardcodedPaths)
          if (entry.destinationRoom == room.id) {
            hardcodedDest = room;
            break;
          }
        if (hardcodedDest != null) break;
      }
      if (hardcodedDest != null) preFilter.remove(hardcodedDest);
      List<Room> selectable = new ArrayList<>();
      for (Room room : preFilter) {
        Integer requiredId = options.roomDependencies.get(room.id);
        if (requiredId == null) {
          selectable.add(room);
          continue;
        }
        Room required = rooms.get(requiredId);
        if (required != null && preFilter.contains(required)) selectable.add(room);
      }

      if (selectable.isEmpty()) {
        Room anchorRoom = null;
        for (Room room : availablePathRooms)
          if (multiDoorAnchors.contains(room.id)) {
            anchorRoom = room;
            break;
          }
        if (anchorRoom != null) {
          if (available.isEmpty()) {
            result.anchorRecoveryMissingDoor++;
            break;
          }
          Door sourceDoor = available.get(random.nextInt(available.size()));
          int[] destEvents = DoorParity.oneWayDestinationAreas(anchorRoom.id);
          if (destEvents == null || destEvents.length == 0) continue;
          int requiredArea = destEvents[random.nextInt(destEvents.length)];
          Door anchorDoor = firstAvailableDoor(anchorRoom, requiredArea);
          if (anchorDoor == null) {
            result.anchorRecoveryMissingDoor++;
            continue;
          }
          current.available.remove(sourceDoor);
          if (!current.used.contains(sourceDoor)) current.used.add(sourceDoor);
          anchorRoom.available.remove(anchorDoor);
          if (!anchorRoom.used.contains(anchorDoor)) anchorRoom.used.add(anchorDoor);
          createTwoWayLink(sourceDoor, anchorDoor);
          usedDoors.add(sourceDoor);
          usedDoors.add(anchorDoor);
          mainPathRoomsUsed.add(anchorRoom.id);
          path.add(anchorRoom.id);
          availablePathRooms.remove(anchorRoom);
          currentRoom = anchorRoom;
          result.anchorRecoveryLinks++;
          continue;
        }
        if (availablePathRooms.size() == 1)
          result.lastRemainingRoom = availablePathRooms.get(0).id;
        break;
      }

      if (DoorParity.isRegular(current.id)) {
        int[] allowed = DoorParity.regularAreas(current.id);
        List<Door> filtered = new ArrayList<>();
        for (Door door : available) if (hasArea(allowed, door.area)) filtered.add(door);
        available = filtered;
      } else if (DoorParity.isOneWay(current.id)) {
        int[] allowed = DoorParity.oneWaySourceAreas(current.id);
        List<Door> filtered = new ArrayList<>();
        for (Door door : available) if (hasArea(allowed, door.area)) filtered.add(door);
        available = filtered;
      }
      if (available.isEmpty()) {
        result.failedNoAvailableDoor++;
        result.pathRoomIds.addAll(path);
        return result;
      }
      Door sourceDoor = available.get(random.nextInt(available.size()));
      int destIndex = random.nextInt(selectable.size());
      Room nextRoom = selectable.get(destIndex);
      mainPathRoomsUsed.add(nextRoom.id);
      Door destDoor;
      if (DoorParity.isOneWay(nextRoom.id)) {
        int[] destEvents = DoorParity.oneWayDestinationAreas(nextRoom.id);
        int requiredArea = destEvents != null && destEvents.length > 0 ? destEvents[0] : 0;
        destDoor = firstAvailableDoor(nextRoom, requiredArea);
        if (destDoor == null) {
          result.destinationSkippedNoDoor++;
          availablePathRooms.remove(destIndex);
          continue;
        }
      } else {
        List<Door> destDoors = new ArrayList<>(nextRoom.available);
        if (DoorParity.isRegular(nextRoom.id)) {
          int[] allowed = DoorParity.regularAreas(nextRoom.id);
          List<Door> filtered = new ArrayList<>();
          for (Door door : destDoors) if (hasArea(allowed, door.area)) filtered.add(door);
          destDoors = filtered;
        }
        if (destDoors.isEmpty()) {
          result.destinationSkippedMissingDoor++;
          availablePathRooms.remove(destIndex);
          continue;
        }
        destDoor = destDoors.get(random.nextInt(destDoors.size()));
      }
      current.available.remove(sourceDoor);
      if (!current.used.contains(sourceDoor)) current.used.add(sourceDoor);
      nextRoom.available.remove(destDoor);
      if (!nextRoom.used.contains(destDoor)) nextRoom.used.add(destDoor);
      createTwoWayLink(sourceDoor, destDoor);
      usedDoors.add(sourceDoor);
      usedDoors.add(destDoor);
      path.add(nextRoom.id);
      availablePathRooms.remove(nextRoom);
      currentRoom = nextRoom;
      result.mainPathLinks++;
    }

    for (int dependentId : options.roomDependencies.keySet()) {
      Room dependent = rooms.get(dependentId);
      if (dependent == null) continue;
      if (mainPathRoomsUsed.contains(dependentId)) continue;
      if (protectedSecondaryPathRooms.contains(dependentId)) continue;
      if (availablePathRooms.remove(dependent)) result.quarantinedDependents++;
    }

    List<Room> requiredRooms = new ArrayList<>();
    for (Map.Entry<Integer, Integer> entry : options.roomDependencies.entrySet()) {
      int dependentId = entry.getKey();
      int requiredId = entry.getValue();
      if (!mainPathRoomsUsed.contains(dependentId)
          && !protectedSecondaryPathRooms.contains(dependentId)) continue;
      if (mainPathRoomsUsed.contains(requiredId)) continue;
      Room required = rooms.get(requiredId);
      if (required == null) continue;
      if (required.available.isEmpty() || required.singleDoor
          || secondaryOnly(required.id)) continue;
      requiredRooms.add(required);
      mainPathRoomsUsed.add(requiredId);
    }

    if (!requiredRooms.isEmpty()) {
      requiredRooms = pcOrderByRandom(requiredRooms, random);
      Room lastRoom = currentRoom;
      for (Room nextRoom : requiredRooms) {
        List<Door> sourceCandidates = new ArrayList<>();
        if (DoorParity.isRegular(lastRoom.id)) {
          int[] allowed = DoorParity.regularAreas(lastRoom.id);
          for (Door door : lastRoom.available)
            if (hasArea(allowed, door.area)) sourceCandidates.add(door);
        } else {
          sourceCandidates.addAll(lastRoom.available);
        }
        if (sourceCandidates.isEmpty()) {
          result.failedRequiredSourceRoom++;
          result.pathRoomIds.addAll(path);
          return result;
        }
        Door sourceDoor = sourceCandidates.get(random.nextInt(sourceCandidates.size()));
        int[] oneWayDest = DoorParity.oneWayDestinationAreas(nextRoom.id);
        Door destDoor = null;
        for (Door door : nextRoom.available) {
          if (oneWayDest != null && !hasArea(oneWayDest, door.area)) continue;
          destDoor = door;
          break;
        }
        if (destDoor == null) {
          result.requiredSkippedNoDestination++;
          continue;
        }
        createTwoWayLink(sourceDoor, destDoor);
        lastRoom.available.remove(sourceDoor);
        if (!lastRoom.used.contains(sourceDoor)) lastRoom.used.add(sourceDoor);
        nextRoom.available.remove(destDoor);
        if (!nextRoom.used.contains(destDoor)) nextRoom.used.add(destDoor);
        path.add(nextRoom.id);
        lastRoom = nextRoom;
        result.requiredLinks++;
      }
      currentRoom = lastRoom;
    }

    Room finalRoom = currentRoom;
    List<Door> finalCandidates = new ArrayList<>(finalRoom.available);
    if (DoorParity.isRegular(finalRoom.id)) {
      int[] allowed = DoorParity.regularAreas(finalRoom.id);
      List<Door> filtered = new ArrayList<>();
      for (Door door : finalCandidates) if (hasArea(allowed, door.area)) filtered.add(door);
      finalCandidates = filtered;
    }
    Door finalDoor = finalCandidates.isEmpty() ? null : finalCandidates.get(0);
    if (finalDoor == null) {
      result.failedFinalRoomDoor++;
      result.pathRoomIds.addAll(path);
      return result;
    }
    Door endDoor = endRoom.available.isEmpty() ? null : endRoom.available.get(0);
    if (endDoor == null) {
      result.failedEndRoomDoor++;
      result.pathRoomIds.addAll(path);
      return result;
    }
    createTwoWayLink(finalDoor, endDoor);
    usedDoors.add(finalDoor);
    usedDoors.add(endDoor);
    finalRoom.available.remove(finalDoor);
    if (!finalRoom.used.contains(finalDoor)) finalRoom.used.add(finalDoor);
    endRoom.available.remove(endDoor);
    if (!endRoom.used.contains(endDoor)) endRoom.used.add(endDoor);
    for (Door door : new ArrayList<>(endRoom.available)) {
      endRoom.available.remove(door);
      if (!endRoom.used.contains(door)) endRoom.used.add(door);
      result.quarantinedTerminusDoors++;
    }
    path.add(endRoom.id);

    for (HardcodedPath hardcoded : options.hardcodedPaths) {
      if (mainPathRoomsUsed.contains(hardcoded.sourceRoom)) continue;
      Room dest = rooms.get(hardcoded.destinationRoom);
      if (dest != null) {
        if (availablePathRooms.remove(dest)) result.quarantinedHardcodedRooms++;
        for (Door door : new ArrayList<>(dest.available)) {
          dest.available.remove(door);
          if (!dest.blocked.contains(door)) dest.blocked.add(door);
          result.quarantinedHardcodedDoors++;
        }
      }
      Room source = rooms.get(hardcoded.sourceRoom);
      if (source != null) {
        Door sourceDoor = firstAvailableDoor(source, hardcoded.exitEvent);
        if (sourceDoor != null) {
          source.available.remove(sourceDoor);
          if (!source.blocked.contains(sourceDoor)) source.blocked.add(sourceDoor);
          result.quarantinedHardcodedDoors++;
        }
      }
    }

    result.cleanup = applyDependencyCleanup(mainPathRoomsUsed, protectedSecondaryPathRooms,
        Collections.<Dependency>emptyList(), Collections.<Integer>emptyList());
    result.pathRoomIds.addAll(path);
    return result;
  }

  /** Inputs for PC 176 CreateSecondaryPaths. In Build B the method takes the assignment-Leon
   * boolean and an unused by-reference argument; protectedSecondaryPathRooms, usedDoors,
   * mainPathRoomsUsed, mainPathFinalRoomId and guaranteedEndRoomIds live on this state. */
  static final class SecondaryOptions {
    final Random random;
    boolean enableKeyItemRequired = true;
    boolean allowMoreLoops = true;
    boolean enableAssignmentLeon;
    int mainPathLength = -1;
    int maxStraightPaths = 1;
    final List<Integer> candidateRoomsLeadingToSaddler = new ArrayList<>();
    final Map<Integer, Integer> roomDependencies = new LinkedHashMap<>();

    SecondaryOptions(Random random) {
      if (random == null) throw new IllegalArgumentException("Missing random source");
      this.random = random;
      candidateRoomsLeadingToSaddler.add(0x112);
      for (int[] row : DoorParity.ROOM_DEPENDENCIES)
        roomDependencies.put(row[0], row[1]);
    }
  }

  static final class SecondaryResult {
    int reservedDoorPoolSize;
    int excludedBySecondaryPass;
    int excludedByOneWayPass;
    int blockedDependentRooms;
    int branchBudget;
    int branchesAttempted;
    int branchesCompleted;
    int exclusiveTerminusUsed;
    int selectedExclusiveTerminus;
    int intermediateLinks;
    int segmentsSkippedNoIntermediateDoor;
    int singleDoorSkipped;
    int cleanupPriorityLinks;
    int singleDoorBudget;
    int cleanupSingleDoorLinks;
    int cleanupPairLinks;
    int cleanupSelfLinks;
    int orphanRooms;
    int orphanLinks;
    int orphanUnresolved;
    MandatoryResult mandatory;
  }

  /** PC 176 CreateSecondaryPaths.
   *
   * Build B's secondary-branch pass. It derives source rooms from rooms whose triggers
   * already appear in usedDoors (regular restricted rooms with more than two total doors,
   * plus one-way non-secondary rooms), blocks rooms whose dependency was not used on the
   * main path, builds the single-door terminus pool, applies the SecondaryShuffleRestrictions
   * and OneWayRoomRestrictions passes to the live room lists, reserves key doors for
   * protected rooms, calls 175, then runs the branch loop with budget
   * min(MaxStraightPaths - (assignmentLeon ? 2 : 1), min(sources, termini)).
   * A guaranteed terminus (initial r10d, plus r210 when r201 is unused and r221 when r220 is
   * unused) is drawn first and assigned exclusively to path 1. In this build the closing-loop
   * flag is always zero, so each branch always picks its terminus from the single-door pool
   * (SingleDoorRestrictions[room].EligibleSourceEvents); the established-map closing block is
   * unreachable. Branches draw zero to four intermediate rooms from the one-way non-secondary
   * rooms plus the secondary destination rooms and link them in order. Remaining cleanup
   * doors are first offered to an unused exclusive terminus, then paired to single-door rooms,
   * then paired among themselves and finally self-linked when one remainder is left. */
  SecondaryResult createSecondaryPaths(SecondaryOptions options) {
    if (options == null) throw new IllegalArgumentException("Missing options");
    Random random = options.random;
    SecondaryResult result = new SecondaryResult();
    int maxSegment = options.mainPathLength <= 14 ? 4 : Integer.MAX_VALUE;

    Set<Integer> mainPathRoomIds = new LinkedHashSet<>();
    for (Door door : usedDoors) mainPathRoomIds.add(door.room);

    List<Room> eligibleSourceRooms = new ArrayList<>();
    for (Room room : rooms.values()) {
      if (room.available.size() + room.used.size() <= 2) continue;
      if (!DoorParity.isRegular(room.id)) continue;
      if (room.oneWay) continue;
      if (room.singleDoor) continue;
      if (!mainPathRoomIds.contains(room.id)) continue;
      eligibleSourceRooms.add(room);
    }
    for (Room room : rooms.values()) {
      if (!room.oneWay) continue;
      if (secondaryOnly(room.id)) continue;
      if (!mainPathRoomIds.contains(room.id)) continue;
      if (!eligibleSourceRooms.contains(room)) eligibleSourceRooms.add(room);
    }
    List<Room> secondaryRooms = new ArrayList<>();
    for (Room room : rooms.values()) {
      if (room.oneWay || room.singleDoor) continue;
      if (mainPathRoomIds.contains(room.id)) continue;
      if (room.available.size() < 2) continue;
      secondaryRooms.add(room);
    }

    for (int dependentId : options.roomDependencies.keySet()) {
      int requiredId = options.roomDependencies.get(dependentId);
      if (mainPathRoomIds.contains(requiredId)) continue;
      Room dependent = rooms.get(dependentId);
      if (dependent == null) continue;
      Room required = rooms.get(requiredId);
      if (required == null) {
        blockAllDoors(dependent);
        result.blockedDependentRooms++;
        continue;
      }
      if (protectedSecondaryPathRooms.contains(requiredId)) continue;
      blockAllDoors(dependent);
      result.blockedDependentRooms++;
    }

    List<Room> termini = new ArrayList<>();
    for (Room room : rooms.values())
      if (room.singleDoor && room.available.size() == 1) termini.add(room);
    Room r100 = rooms.get(0x100);
    if (r100 != null) termini.remove(r100);
    if (mainPathFinalRoomId != -1) {
      Room finalRoom = null;
      for (Room room : termini)
        if (room.id == mainPathFinalRoomId) {
          finalRoom = room;
          break;
        }
      if (finalRoom != null) termini.remove(finalRoom);
    }

    List<Door> availableSourceDoors = new ArrayList<>();
    for (Room room : eligibleSourceRooms) {
      if (!room.oneWay) {
        if (DoorParity.isRegular(room.id)) {
          int[] allowed = DoorParity.regularAreas(room.id);
          for (Door door : room.available)
            if (hasArea(allowed, door.area)) availableSourceDoors.add(door);
        } else {
          availableSourceDoors.addAll(room.available);
        }
      } else if (DoorParity.isOneWay(room.id)) {
        int[] allowed = DoorParity.oneWaySourceAreas(room.id);
        for (Door door : room.available)
          if (hasArea(allowed, door.area)) availableSourceDoors.add(door);
      }
    }

    for (int[] row : DoorParity.REGULAR) {
      Room room = rooms.get(row[0]);
      if (room == null) continue;
      if (room.oneWay) continue;
      if (room.singleDoor) continue;
      int[] allowed = DoorParity.regularAreas(room.id);
      for (Door door : new ArrayList<>(room.available)) {
        if (hasArea(allowed, door.area)) continue;
        room.available.remove(door);
        if (!room.used.contains(door)) room.used.add(door);
        result.excludedBySecondaryPass++;
      }
    }
    for (int[] row : DoorParity.ONEWAY) {
      int roomId = row[0];
      Room room = rooms.get(roomId);
      if (room == null) continue;
      if (roomId == 0x118 || roomId == 0x101) continue;
      int[] destination = DoorParity.oneWayDestinationAreas(roomId);
      int[] source = DoorParity.oneWaySourceAreas(roomId);
      for (Door door : new ArrayList<>(room.available)) {
        if (hasArea(destination, door.area) || hasArea(source, door.area)) continue;
        room.available.remove(door);
        if (!room.used.contains(door)) room.used.add(door);
        result.excludedByOneWayPass++;
      }
    }

    List<Room> oneWayRooms = new ArrayList<>();
    for (Room room : rooms.values())
      if (room.oneWay && !secondaryOnly(room.id)) oneWayRooms.add(room);

    List<Door> reservedDoorPool = new ArrayList<>();
    if (options.enableKeyItemRequired) {
      for (int roomId : protectedSecondaryPathRooms) {
        if (!DoorParity.hasKeyLocked(roomId)) continue;
        Room room = rooms.get(roomId);
        if (room == null) continue;
        for (Door door : room.available)
          if (DoorParity.keyLocked(roomId, door.area)) reservedDoorPool.add(door);
      }
      result.reservedDoorPoolSize = reservedDoorPool.size();
    }

    MandatoryOptions mandatory = new MandatoryOptions(random);
    mandatory.enableKeyItemRequired = options.enableKeyItemRequired;
    mandatory.assignmentLeon = options.enableAssignmentLeon;
    mandatory.mainPathLength = options.mainPathLength;
    mandatory.candidateRoomsLeadingToSaddler.addAll(options.candidateRoomsLeadingToSaddler);
    mandatory.eligibleSourceRooms.addAll(eligibleSourceRooms);
    mandatory.protectedSecondaryPathRooms.addAll(protectedSecondaryPathRooms);
    mandatory.pathDoorPool.addAll(availableSourceDoors);
    mandatory.reservedSourceDoors.addAll(reservedDoorPool);
    mandatory.singleDoorRooms.addAll(termini);
    result.mandatory = createMandatoryStraightPaths(mandatory);
    availableSourceDoors.clear();
    availableSourceDoors.addAll(mandatory.pathDoorPool);
    reservedDoorPool.clear();
    reservedDoorPool.addAll(mandatory.reservedSourceDoors);
    termini.clear();
    termini.addAll(mandatory.singleDoorRooms);

    Room exclusiveRoom = null;
    Room r201 = rooms.get(0x201);
    if (r201 != null && r201.used.isEmpty()) guaranteedEndRoomIds.add(0x210);
    Room r220 = rooms.get(0x220);
    if (r220 != null && r220.used.isEmpty()) guaranteedEndRoomIds.add(0x221);
    List<Room> guaranteed = new ArrayList<>();
    for (Room room : termini)
      if (guaranteedEndRoomIds.contains(room.id)) guaranteed.add(room);
    if (!guaranteed.isEmpty()) {
      exclusiveRoom = guaranteed.get(random.nextInt(guaranteed.size()));
      termini.remove(exclusiveRoom);
      result.selectedExclusiveTerminus = exclusiveRoom.id;
    }

    boolean hasExclusive = exclusiveRoom != null;
    int sourceTerminiMin = Math.min(availableSourceDoors.size(), termini.size());
    int deduction = options.enableAssignmentLeon ? 2 : 1;
    int branchBudget = Math.min(options.maxStraightPaths - deduction, sourceTerminiMin);
    result.branchBudget = branchBudget;
    int branchIndex = 0;
    for (branchIndex = 0; branchIndex < branchBudget; branchIndex++) {
      if (availableSourceDoors.isEmpty()) break;
      if (termini.isEmpty() && !hasExclusive) break;
      Door sourceDoor = availableSourceDoors.get(random.nextInt(availableSourceDoors.size()));
      Room terminusRoom;
      if (branchIndex == 0 && hasExclusive) {
        terminusRoom = exclusiveRoom;
        hasExclusive = false;
        result.exclusiveTerminusUsed++;
      } else {
        if (termini.isEmpty()) break;
        terminusRoom = termini.get(random.nextInt(termini.size()));
      }
      int singleArea = singleAreaFor(terminusRoom.id);
      if (singleArea < 0) {
        if (terminusRoom != exclusiveRoom) termini.remove(terminusRoom);
        branchBudget--;
        continue;
      }
      Door terminusDoor = findTrigger(terminusRoom.id, singleArea);
      if (terminusRoom != exclusiveRoom) termini.remove(terminusRoom);
      Room sourceRoom = rooms.get(sourceDoor.room);
      if (sourceRoom == null) {
        availableSourceDoors.remove(sourceDoor);
        branchIndex--;
        continue;
      }
      if (!sourceRoom.available.contains(sourceDoor)) {
        availableSourceDoors.remove(sourceDoor);
        branchIndex--;
        continue;
      }
      sourceRoom.available.remove(sourceDoor);
      if (!sourceRoom.used.contains(sourceDoor)) sourceRoom.used.add(sourceDoor);

      Door previousDoor = sourceDoor;
      Room previousRoom = sourceRoom;
      List<Room> intermediatePool = new ArrayList<>(oneWayRooms);
      intermediatePool.addAll(secondaryRooms);
      int segmentLength = 0;
      if (intermediatePool.size() > 1) {
        int half = intermediatePool.size() / 2;
        int drawn = half <= 1 ? 1 : 1 + random.nextInt(half - 1);
        segmentLength = Math.max(1, Math.min(drawn, maxSegment));
      }
      List<Room> intermediates = new ArrayList<>();
      for (int i = 0; i < segmentLength && !intermediatePool.isEmpty(); i++)
        intermediates.add(intermediatePool.remove(random.nextInt(intermediatePool.size())));
      result.branchesAttempted++;

      for (Room intermediate : intermediates) {
        Door entry;
        Door exit;
        if (!intermediate.oneWay && !intermediate.singleDoor) {
          List<Door> doors = new ArrayList<>();
          for (Door door : intermediate.available)
            if (!usedDoors.contains(door)) doors.add(door);
          if (DoorParity.isRegular(intermediate.id)) {
            int[] allowed = DoorParity.regularAreas(intermediate.id);
            List<Door> filtered = new ArrayList<>();
            for (Door door : doors) if (hasArea(allowed, door.area)) filtered.add(door);
            doors = filtered;
          }
          if (doors.size() < 2) {
            result.segmentsSkippedNoIntermediateDoor++;
            continue;
          }
          entry = doors.remove(random.nextInt(doors.size()));
          exit = doors.get(random.nextInt(doors.size()));
        } else {
          if (!DoorParity.isOneWay(intermediate.id)) continue;
          int[] allowedDest = DoorParity.oneWayDestinationAreas(intermediate.id);
          int[] allowedSource = DoorParity.oneWaySourceAreas(intermediate.id);
          entry = null;
          for (Door door : intermediate.available)
            if (!usedDoors.contains(door) && hasArea(allowedDest, door.area)) {
              entry = door;
              break;
            }
          exit = null;
          for (Door door : intermediate.available)
            if (door != entry && !usedDoors.contains(door)
                && hasArea(allowedSource, door.area)) {
              exit = door;
              break;
            }
          if (entry == null || exit == null) continue;
        }
        createTwoWayLink(previousDoor, entry);
        usedDoors.add(entry);
        usedDoors.add(exit);
        intermediate.available.remove(entry);
        if (!intermediate.used.contains(entry)) intermediate.used.add(entry);
        intermediate.available.remove(exit);
        if (!intermediate.used.contains(exit)) intermediate.used.add(exit);
        previousDoor = exit;
        previousRoom = intermediate;
        result.intermediateLinks++;
      }

      createTwoWayLink(previousDoor, terminusDoor);
      if (terminusDoor != null) {
        usedDoors.add(previousDoor);
        usedDoors.add(terminusDoor);
        previousRoom.available.remove(previousDoor);
        if (!previousRoom.used.contains(previousDoor)) previousRoom.used.add(previousDoor);
        terminusRoom.available.remove(terminusDoor);
        if (!terminusRoom.used.contains(terminusDoor)) terminusRoom.used.add(terminusDoor);
        if (terminusRoom.singleDoor) termini.remove(terminusRoom);
        result.branchesCompleted++;
      }
    }

    List<Door> cleanupPool = new ArrayList<>();
    for (Room room : rooms.values()) {
      if (!DoorParity.isRegular(room.id)) continue;
      if (!roomHasUsedTrigger(room)) continue;
      int[] allowed = DoorParity.regularAreas(room.id);
      for (Door door : room.available)
        if (!usedDoors.contains(door) && hasArea(allowed, door.area)) cleanupPool.add(door);
    }
    for (Room room : rooms.values()) {
      if (!DoorParity.isOneWay(room.id)) continue;
      if (!roomHasUsedTrigger(room)) continue;
      int[] allowed = DoorParity.oneWaySourceAreas(room.id);
      for (Door door : room.available)
        if (!usedDoors.contains(door) && hasArea(allowed, door.area)) cleanupPool.add(door);
    }
    List<Door> distinct = new ArrayList<>();
    for (Door door : cleanupPool) if (!distinct.contains(door)) distinct.add(door);
    cleanupPool = distinct;

    if (exclusiveRoom != null && !exclusiveRoom.available.isEmpty()) {
      if (!cleanupPool.isEmpty()) {
        Door sourceDoor = cleanupPool.get(random.nextInt(cleanupPool.size()));
        Room sourceRoom = rooms.get(sourceDoor.room);
        Door destDoor = exclusiveRoom.available.get(0);
        if (sourceRoom != null && destDoor != null) {
          createTwoWayLink(sourceDoor, destDoor);
          sourceRoom.available.remove(sourceDoor);
          if (!sourceRoom.used.contains(sourceDoor)) sourceRoom.used.add(sourceDoor);
          cleanupPool.remove(sourceDoor);
          usedDoors.add(sourceDoor);
          exclusiveRoom.available.remove(destDoor);
          if (!exclusiveRoom.used.contains(destDoor)) exclusiveRoom.used.add(destDoor);
          usedDoors.add(destDoor);
          termini.remove(exclusiveRoom);
          result.cleanupPriorityLinks++;
        }
      }
    }

    int singleDoorBudget = Math.min(cleanupPool.size(), termini.size());
    if (!options.allowMoreLoops) singleDoorBudget /= 3;
    result.singleDoorBudget = singleDoorBudget;
    for (int i = 0; i < singleDoorBudget; i++) {
      Door sourceDoor = cleanupPool.remove(random.nextInt(cleanupPool.size()));
      Room destRoom = termini.remove(random.nextInt(termini.size()));
      int singleArea = singleAreaFor(destRoom.id);
      if (singleArea < 0) {
        result.singleDoorSkipped++;
        continue;
      }
      Door destTrigger = findTrigger(destRoom.id, singleArea);
      if (destTrigger == null) {
        result.singleDoorSkipped++;
        continue;
      }
      Room sourceRoom = rooms.get(sourceDoor.room);
      createTwoWayLink(sourceDoor, destTrigger);
      usedDoors.add(sourceDoor);
      usedDoors.add(destTrigger);
      sourceRoom.available.remove(sourceDoor);
      if (!sourceRoom.used.contains(sourceDoor)) sourceRoom.used.add(sourceDoor);
      availableSourceDoors.remove(sourceDoor);
      destRoom.available.remove(destTrigger);
      if (!destRoom.used.contains(destTrigger)) destRoom.used.add(destTrigger);
      result.cleanupSingleDoorLinks++;
    }

    while (cleanupPool.size() >= 2) {
      Door door1 = cleanupPool.remove(random.nextInt(cleanupPool.size()));
      Door door2 = cleanupPool.remove(random.nextInt(cleanupPool.size()));
      Room room1 = rooms.get(door1.room);
      Room room2 = rooms.get(door2.room);
      createTwoWayLink(door1, door2);
      usedDoors.add(door1);
      usedDoors.add(door2);
      room1.available.remove(door1);
      if (!room1.used.contains(door1)) room1.used.add(door1);
      room2.available.remove(door2);
      if (!room2.used.contains(door2)) room2.used.add(door2);
      result.cleanupPairLinks++;
    }
    if (cleanupPool.size() == 1) {
      Door leftover = cleanupPool.get(0);
      Room room = rooms.get(leftover.room);
      createTwoWayLink(leftover, leftover);
      usedDoors.add(leftover);
      room.available.remove(leftover);
      if (!room.used.contains(leftover)) room.used.add(leftover);
      result.cleanupSelfLinks++;
    }
    if (usSingles) {
      OrphanResult orphans = closeOrphans(random);
      result.orphanRooms = orphans.foundRooms;
      result.orphanLinks = orphans.links;
      result.orphanUnresolved = orphans.unresolved;
    }
    return result;
  }

  static final class OrphanResult {
    int foundRooms;
    int links;
    int unresolved;
  }

  /** CE4 filtered-pool closure (usSingles only).
   *
   * PC 176 leaves rooms unattached whenever its branch and cleanup draws run out (PC's
   * shipped sample loses 24 rooms) and CE4's shared gate (DoorProof) needs every US room on
   * one strongly connected door graph. This step runs after the PC passes and only spends
   * still-available doors: it finds each room that cannot reach r100 or be reached from it
   * in the dealt door graph (plus the scripted transitions) and links one of its remaining
   * sockets two-way to a remaining socket of a room that is already connected, using only
   * pairs the PC link rule accepts (source <-> destination, or source <-> source for 176's
   * leftover pairing). Reserved key doors stay legal here; ignored-source and no-return
   * sockets are never used. PC's own draws are unchanged. */
  OrphanResult closeOrphans(Random random) {
    OrphanResult result = new OrphanResult();
    Set<Integer> reported = new LinkedHashSet<>();
    for (int pass = 0; pass <= rooms.size(); pass++) {
      Set<Integer> safeIds = safeRooms();
      List<Room> unsafe = new ArrayList<>();
      for (Room room : rooms.values()) if (!safeIds.contains(room.id)) unsafe.add(room);
      if (unsafe.isEmpty()) return result;
      if (unsafe.size() > result.foundRooms) result.foundRooms = unsafe.size();
      boolean progress = false;
      for (Room orphan : unsafe) {
        List<Door> targets = orphanSockets(orphan);
        if (targets.isEmpty()) continue;
        List<Door> donors = new ArrayList<>();
        for (Room room : rooms.values()) {
          if (!safeIds.contains(room.id)) continue;
          for (Door door : room.available) {
            if (!returnable(door) || DoorParity.ignoredSource(door.room, door.area)) continue;
            donors.add(door);
          }
        }
        if (donors.isEmpty()) break;
        java.util.Collections.shuffle(donors, random);
        for (Door target : targets) {
          for (Door donor : donors) {
            if (!legalFilteredLink(donor, target)) continue;
            Door oldDonor = destinations.get(donor), oldTarget = destinations.get(target);
            createTwoWayLink(donor, target);
            Set<Integer> after = safeRooms();
            // The link must keep every connected room connected and pull at least one more
            // room into the component (the donor might be a room's last connection).
            if (after.containsAll(safeIds) && after.size() > safeIds.size()) {
              Room donorRoom = rooms.get(donor.room);
              usedDoors.add(donor);
              usedDoors.add(target);
              donorRoom.available.remove(donor);
              if (!donorRoom.used.contains(donor)) donorRoom.used.add(donor);
              orphan.available.remove(target);
              if (!orphan.used.contains(target)) orphan.used.add(target);
              result.links++;
              progress = true;
              reported.add(orphan.id);
              break;
            }
            destinations.put(donor, oldDonor);
            destinations.put(target, oldTarget);
          }
          if (progress) break;
        }
        if (progress) break;
      }
      if (!progress) {
        for (Room orphan : unsafe) if (reported.add(orphan.id)) result.unresolved++;
        return result;
      }
    }
    result.unresolved = Math.max(result.unresolved, 1);
    return result;
  }

  /** Rooms reachable from r100 and able to reach it in the dealt door graph plus the
   * scripted transitions. */
  private Set<Integer> safeRooms() {
    Map<Integer, Set<Integer>> adj = dealtGraph();
    Set<Integer> forward = reachableIn(adj, 0x100);
    Map<Integer, Set<Integer>> back = new LinkedHashMap<>();
    for (Room room : rooms.values()) back.put(room.id, new LinkedHashSet<Integer>());
    for (Map.Entry<Integer, Set<Integer>> e : adj.entrySet())
      for (int to : e.getValue()) {
        Set<Integer> set = back.get(to);
        if (set == null) { set = new LinkedHashSet<>(); back.put(to, set); }
        set.add(e.getKey());
      }
    Set<Integer> reverse = reachableIn(back, 0x100);
    Set<Integer> safe = new LinkedHashSet<>();
    for (Room room : rooms.values())
      if (forward.contains(room.id) && reverse.contains(room.id)) safe.add(room.id);
    return safe;
  }

  /** The sockets of an unattached room the closure may link: still available, returnable,
   * destination areas first (entered like a 174 destination), then source areas (176
   * cleanup pairing). */
  private List<Door> orphanSockets(Room room) {
    List<Door> dest = new ArrayList<>();
    List<Door> src = new ArrayList<>();
    for (Door door : room.available) {
      if (!returnable(door) || DoorParity.ignoredSource(door.room, door.area)) continue;
      if (DoorParity.pcDestination(door.room, door.area, true)) dest.add(door);
      else if (DoorParity.pcCleanupSource(door.room, door.area, true)) src.add(door);
    }
    dest.addAll(src);
    return dest;
  }

  /** The filtered-pool PC link rule (same predicate as DoorProof.checkLink). */
  private static boolean legalFilteredLink(Door a, Door b) {
    if (!returnable(a) || !returnable(b)) return false;
    if (DoorParity.ignoredSource(a.room, a.area) || DoorParity.ignoredSource(b.room, b.area))
      return false;
    boolean srcA = DoorParity.pcCleanupSource(a.room, a.area, true);
    boolean srcB = DoorParity.pcCleanupSource(b.room, b.area, true);
    boolean dstA = DoorParity.pcDestination(a.room, a.area, true);
    boolean dstB = DoorParity.pcDestination(b.room, b.area, true);
    return (srcA && dstB) || (srcB && dstA) || (srcA && srcB);
  }

  /** Directed door graph of the current destination map plus the scripted transitions: every
   * socket points at its destination room (vanilla partner, linked partner or self), which
   * is the same graph toDeal converts for DoorProof. In the filtered pool the r10e night
   * quarry socket r10e:1 follows r10e:0's destination (PcDoorRoute mirror row), not its
   * vanilla r119:6 partner. */
  private Map<Integer, Set<Integer>> dealtGraph() {
    Map<Integer, Set<Integer>> adj = new LinkedHashMap<>();
    for (Room room : rooms.values()) adj.put(room.id, new LinkedHashSet<Integer>());
    Door quarryDay = find(0x10E, 0);
    Door quarryNight = find(0x10E, 1);
    boolean mirrored = false;
    if (usSingles && quarryDay != null && quarryNight != null) {
      Door dayDest = destinations.get(quarryDay), nightDest = destinations.get(quarryNight);
      mirrored = dayDest != null && dayDest != quarryDay.vanilla && dayDest != quarryNight
          && nightDest == quarryNight.vanilla;
    }
    for (Door door : doors) {
      Door dest = destinations.get(door);
      if (mirrored && door == quarryNight) dest = destinations.get(quarryDay);
      if (dest == null || dest.room == door.room) continue;
      Set<Integer> out = adj.get(door.room);
      if (out == null) { out = new LinkedHashSet<>(); adj.put(door.room, out); }
      out.add(dest.room);
    }
    for (int[] t : DoorParity.TRANSITIONS) {
      Set<Integer> out = adj.get(t[0]);
      if (out == null) { out = new LinkedHashSet<>(); adj.put(t[0], out); }
      out.add(t[1]);
    }
    return adj;
  }

  private static Set<Integer> reachableIn(Map<Integer, Set<Integer>> adj, int start) {
    Set<Integer> seen = new LinkedHashSet<>();
    java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
    seen.add(start);
    queue.add(start);
    while (!queue.isEmpty()) {
      Integer here = queue.remove();
      Set<Integer> next = adj.get(here);
      if (next == null) continue;
      for (int to : next) if (seen.add(to)) queue.add(to);
    }
    return seen;
  }
}
