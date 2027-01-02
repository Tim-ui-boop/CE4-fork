"""Shuffle by VALID SWAPS only: presence and models are then guaranteed by construction.

The global permutation dealt an id into a room that could not show it; safe mode put the room's
own id back, which dropped the dealt id from the game - the four weapons vanished (log: 744
changed, no 0x17/0x29/0x2C/0x35 at all). A seed must contain every id it started with.

A swap between two slots is only allowed when each room carries the other item's model. Weapons
can then only trade with a slot in the room that carries their model (so they always stay in
the game), while ammo, herbs and treasures - which most rooms carry - still cross rooms freely.
"""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()

# 1) the slot remembers which models its room carries
old = """  private static final class Slot {
    File file;
    int at;
    int id;
    /** Held by a crate, a barrel, an enemy or an etc model (waiting_type / ctrl_flag set). */
    boolean held;
  }"""
new = """  private static final class Slot {
    File file;
    int at;
    int id;
    /** Held by a crate, a barrel, an enemy or an etc model (waiting_type / ctrl_flag set). */
    boolean held;
    /** The item models this room carries: what it can actually show (its ITM pack's ids). */
    int[] models;
  }"""
assert old in s
s = s.replace(old, new)

# 2) slots() reads the room's ITM ids once and hands them to every slot of that room
old = """        for (int i = 0; i < count; i++) {
          int at = base + ITA_RECORDS + i * RECORD;
          int id = be16(b, at + ITEM_ID);"""
new = """        int itmEntry = arc.find(b, "ITM", 0);
        int[] roomModels = itmEntry < 0 ? new int[0] : ownIds(b, arc, itmEntry);
        for (int i = 0; i < count; i++) {
          int at = base + ITA_RECORDS + i * RECORD;
          int id = be16(b, at + ITEM_ID);"""
assert old in s
s = s.replace(old, new)

old = """          slot.id = id;
          slot.held = held;
          result.add(slot);"""
new = """          slot.id = id;
          slot.held = held;
          slot.models = roomModels;
          result.add(slot);"""
assert old in s
s = s.replace(old, new)

# 3) the shuffle itself: valid swaps instead of one global permutation
old = """    int[] dealt = movable.stream().mapToInt(s -> s.id).toArray();
    long[] state = {seed};
    for (int i = dealt.length - 1; i > 0; i--) {
      int j = below(state, i + 1);
      int swap = dealt[i];
      dealt[i] = dealt[j];
      dealt[j] = swap;
    }
    Map<String, Integer> changed = new HashMap<>();
    for (int i = 0; i < movable.size(); i++) {
      Slot slot = movable.get(i);
      if (dealt[i] != slot.id) changed.put(key(slot.file, slot.at), dealt[i]);
    }"""
new = """    // A swap is allowed only when each room carries the other item's model. That keeps every id in the game
    // (a weapon can only trade with a slot of the room that has its model, so it stays findable) and keeps
    // every item visible (nothing lands where it has no model). Common ids still cross rooms freely.
    int[] dealt = movable.stream().mapToInt(s -> s.id).toArray();
    long[] state = {seed};
    int swaps = 0;
    int attempts = movable.size() * 12;
    for (int k = 0; k < attempts; k++) {
      int a = below(state, movable.size());
      int b = below(state, movable.size());
      if (a == b) continue;
      if (!carries(movable.get(a), dealt[b]) || !carries(movable.get(b), dealt[a])) continue;
      int swap = dealt[a];
      dealt[a] = dealt[b];
      dealt[b] = swap;
      swaps++;
    }
    Map<String, Integer> changed = new HashMap<>();
    for (int i = 0; i < movable.size(); i++) {
      Slot slot = movable.get(i);
      if (dealt[i] != slot.id) changed.put(key(slot.file, slot.at), dealt[i]);
    }"""
assert old in s
s = s.replace(old, new)

# 4) the helper used by the swap test
old = """  /** The first blob start above `at`"""
new = """  /** Whether a slot's room carries the model of item `id`, so the room can show it. */
  private static boolean carries(Slot slot, int id) {
    return slot.models != null && ownIndex(slot.models, id) >= 0;
  }

  /** The first blob start above `at`"""
assert old in s
s = s.replace(old, new)

p.write_text(s)
print("valid swaps in place; braces:", s.count("{") - s.count("}"), "parens:", s.count("(") - s.count(")"))
