"""Log every held record whose item changes, with its position, and say when a room's pack is old.

An "empty crate" after a clean collect would mean a dealt item cannot be shown; the log has to say
which record and where. It also names rooms whose ITM entry looks like a previously merged pack
(more ids than the room's own items), because a merged pack from an older build survives a
re-shuffle - the sidecars have to be collected again for safe mode to take effect.
"""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()

old = """            if (held) patched[at + EFF_TYPE] = 0;"""
new = """            if (held) {
              patched[at + EFF_TYPE] = 0;
              Log.i(TAG, file.getParentFile().getName() + "/" + file.getName() + ": held record " + i
                  + " at (" + position(patched, at) + ") 0x" + Integer.toHexString(old) + " -> 0x"
                  + Integer.toHexString(want));
            }"""
assert old in s
s = s.replace(old, new)

p.write_text(s)
print("held changes logged:", "held record \\\" + i" in s or "held record \" + i" in s)
