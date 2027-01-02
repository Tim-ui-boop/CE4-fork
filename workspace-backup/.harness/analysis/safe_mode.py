"""Safe mode: no model merging, no archive rebuild. A room only takes items it can already show.

Evidence: after the exact-span fix the farm room (r103, the cesspit) still crashed in
cModel::modelInit, and crates emptied again. Both come from rebuilding a room's ITM pack and
re-laying its archive: models moved out of their pack are not reliably self-contained (their
fields may reach past their table span into the neighbouring model's bytes), and the port's
converter bounds a model by its next blob.

So: MERGE_MODELS = false. A room keeps its own ITM entry and its archive layout untouched;
a dealt item whose model the room does not have is reverted to the item the disc had. Only
the ITA ids change in place - the safest patch the sidecar can carry.
"""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()

old = """  /** Debug test: the first held record of each of these rooms shows DEBUG_HELD_ITEM, so a known crate can be
   *  checked by eye. r100 and r101 are the village's first houses (the first Ganado). */"""
new = """  /** Whether a room may receive models it does not have (a rebuilt ITM pack). OFF: a dealt item the room has no
   *  model for is reverted to the disc's own item, and the room's pack and archive layout stay untouched.
   *  Measured 20.11.2026: merged packs crash cModel::modelInit in r103's cesspit (the script sets item 0x89 and
   *  builds its model) and emptied crates again, so a copied model is not reliably self-contained. */
  private static final boolean MERGE_MODELS = false;

  /** Debug test: the first held record of each of these rooms shows DEBUG_HELD_ITEM, so a known crate can be
   *  checked by eye. r100 and r101 are the village's first houses (the first Ganado). */"""
assert old in s
s = s.replace(old, new)

old = """          boolean held = (patched[at + WAITING_TYPE] & 0xFF) != 0;"""
new = """          boolean held = (patched[at + WAITING_TYPE] & 0xFF) != 0;
          if (!MERGE_MODELS && want != old && ownIndex(ownAll, want) < 0) {
            want = old;   // the room has no model for it: keep the disc's own item
          }"""
assert old in s
s = s.replace(old, new)

old = """        byte[] pack = itmEntry < 0 ? null : buildPack(original, arc, itmEntry, all, index, sources);
        byte[] out = pack == null ? patched : rebuild(patched, arc, itmEntry, pack);"""
new = """        byte[] pack = !MERGE_MODELS || itmEntry < 0 ? null : buildPack(original, arc, itmEntry, all, index, sources);
        byte[] out = pack == null ? patched : rebuild(patched, arc, itmEntry, pack);"""
assert old in s
s = s.replace(old, new)

p.write_text(s)
print("safe mode:", "MERGE_MODELS = false" in s)
