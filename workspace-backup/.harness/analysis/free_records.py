"""Deal only the records that lie free; a crate's or enemy's record keeps its item.

sce_at.h SCE_AT_UNIT: waiting_type at 0x46 (1 = held by an enemy list entry, 2 = etc model),
SCE_AT_DATA_ITEM ctrl_flag at 0x5C+0x28 = 0x84 (bit0 handed to an enemy). A held record's item
comes with the holder's placement (its eff_type, its flags), so a foreign item there can end up
shooting out of the ceiling or never showing at all - the runtime cheat (cheats.cpp) leaves those
alone for exactly that reason. Free-standing records are the ones a shuffle may move.

Also: only name ids the deal actually brought into the room (an untouched 0x1002 marker is not
a missing model).
"""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()

old = """  private static final int ITEM_ID = 0x78;"""
new = """  private static final int ITEM_ID = 0x78;
  /** SCE_AT_UNIT: 1 = held by an enemy list entry (a crate, a Ganado), 2 = etc model. */
  private static final int WAITING_TYPE = 0x46;
  /** SCE_AT_DATA_ITEM.ctrl_flag (0x5C + 0x28): bit0 = handed to an enemy, bit3 = save work. */
  private static final int CTRL_FLAG = 0x84;"""
assert old in s
s = s.replace(old, new)

old = """          int id = be16(b, at + ITEM_ID);
          if (id == 0 || id == 0xFFFF) continue;   // "nothing here\""""
new = """          int id = be16(b, at + ITEM_ID);
          if (id == 0 || id == 0xFFFF) continue;   // "nothing here"
          // a held record belongs to its holder: the item there is placed by a crate/enemy, with that holder's
          // effect and flags, so it keeps it (port/docs, cheats.cpp re4_item_random leaves them alone too)
          if ((b[at + WAITING_TYPE] & 0xFF) != 0 || (b[at + CTRL_FLAG] & 0xFF) != 0) continue;"""
assert old in s
s = s.replace(old, new)

old = """          if (!index.containsKey(want)) {
            if (missing.isEmpty()) Log.i(TAG, file.getParentFile().getName() + "/" + file.getName()
                + ": no model on the discs for");
            if (missing.size() < 8) missing.add(String.format("0x%02x", want));
            continue;
          }"""
new = """          if (!index.containsKey(want)) {
            // only a id the deal brought here is a surprise; an untouched marker (0x1002) needs no model
            if (changed.containsKey(key(file, at)) && missing.size() < 8) {
              missing.add(String.format("0x%02x", want));
            }
            continue;
          }"""
assert old in s
s = s.replace(old, new)

old = """        if (!missing.isEmpty()) {
          Log.i(TAG, file.getParentFile().getName() + "/" + file.getName() + ": no model for " + missing);
        }"""
new = """        if (!missing.isEmpty()) {
          Log.i(TAG, file.getParentFile().getName() + "/" + file.getName() + ": no model for " + missing);
        }"""
s = s.replace(old, new)

p.write_text(s)
print("free records only:", "WAITING_TYPE" in s, "| log limited:", "changed.containsKey(key(file, at))" in s)
