"""Log every held record of the debug rooms with its position, so the crate is identifiable."""
import pathlib

p = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java")
s = p.read_text()

anchor = """          if (DEBUG_HELD_ROOMS.length > 0 && !debugHeld && held && old != 0 && old != 0xFFFF && debugRoom(file)) {"""
replacement = """          if (held && debugRoom(file)) {
            // the position names the crate: item_pos at 0x5C, three big-endian floats
            Log.i(TAG, file.getName() + ": held record " + i + " holds 0x" + Integer.toHexString(old) + " at ("
                + position(patched, at) + ")");
          }
""" + anchor
assert anchor in s
s = s.replace(anchor, replacement)

doc = """  /** Whether `file` is one of the debug rooms. */"""
helper = """  /** The record's item position (item_pos at 0x5C, three big-endian floats), for the debug log. */
  private static String position(byte[] b, int at) {
    return Float.intBitsToFloat(be32(b, at + 0x5C)) + ", " + Float.intBitsToFloat(be32(b, at + 0x60)) + ", "
        + Float.intBitsToFloat(be32(b, at + 0x64));
  }

""" + doc
assert doc in s
s = s.replace(doc, helper)
p.write_text(s)
print("positions logged:", "private static String position" in s)
