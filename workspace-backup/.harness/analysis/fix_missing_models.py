"""Shuffle: only copy models for ids that exist somewhere; never fail a room over one.

The log showed 53 rooms shuffled of 114 and repeated
`java.io.IOException: no model for item 0x1002`.
0x1002 is one of the game's own random-drop markers, which stays where it is (it is
excluded from the pool). The room's pack still tried to copy a model for it, found
none, threw, and the whole room was skipped. A room must simply keep its own pack
for ids it already had, and only add models it can actually source.
"""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()

old = """        byte[] patched = original.clone();
        int base = arc.offsets[itaEntry];
        int count = be16(patched, base + 6);
        int[] needed = new int[count];
        int neededCount = 0;
        boolean touched = false;"""
new = """        byte[] patched = original.clone();
        int[] ownAll = itmEntry < 0 ? new int[0] : ownIds(original, arc, itmEntry);
        int base = arc.offsets[itaEntry];
        int count = be16(patched, base + 6);
        int[] needed = new int[count];
        int neededCount = 0;
        boolean touched = false;"""
assert old in s
s = s.replace(old, new)

old = """          put16(patched, at + ITEM_ID, want);
          int found = ownIndex(needed, want);
          if (found >= 0) continue;
          needed[neededCount++] = want;"""
new = """          put16(patched, at + ITEM_ID, want);
          // the room's own pack already carries it, or nothing on the discs can supply its model: leave it alone
          if (ownIndex(ownAll, want) >= 0 || !index.containsKey(want) || ownIndex(needed, want) >= 0) continue;
          needed[neededCount++] = want;"""
assert old in s
s = s.replace(old, new)

old = """        int[] all = new int[neededCount + (itmEntry < 0 ? 0 : ownIds(original, arc, itmEntry).length)];
        int used = 0;
        if (itmEntry >= 0) {
          for (int id : ownIds(original, arc, itmEntry)) all[used++] = id;
        }"""
new = """        int[] all = new int[neededCount + ownAll.length];
        int used = 0;
        for (int id : ownAll) all[used++] = id;"""
assert old in s
s = s.replace(old, new)

old = """      Model model = index.get(ids[i]);
      if (model == null || model.file == null) {
        throw new IOException("no model for item 0x" + Integer.toHexString(ids[i]));
      }"""
new = """      Model model = index.get(ids[i]);
      if (model == null || model.file == null) {
        // nothing to copy: the id keeps its own place in the room's original pack
        continue;
      }"""
assert old in s
s = s.replace(old, new)

p.write_text(s)
print("three edits applied:", s.count("ownAll"), "references to ownAll")
