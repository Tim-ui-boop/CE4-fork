"""Add a human-readable item-shuffle log (and the item-kind tables it needs) to ItemShuffle."""
import pathlib
import re

ROOT = pathlib.Path("CE4-fork")
src = (ROOT / "src/game/item.cpp").read_text().splitlines()
start = next(i for i, l in enumerate(src) if l.startswith("void itemInfo("))
end = next(i for i in range(start + 1, len(src)) if src[i].startswith("}"))
pending, type_of = [], {}
for line in src[start:end]:
    m = re.match(r"\s*case (0x[0-9A-Fa-f]+):", line)
    if m:
        pending.append(int(m.group(1), 16))
        continue
    m = re.match(r"\s*info->type = (\d+);", line)
    if m:
        for i in pending:
            type_of[i] = int(m.group(1))
        pending = []

groups = {"WEAPON": [1, 3, 14], "AMMO": [2], "HEAL": [6], "MONEY": [8], "TREASURE": [5, 12]}


def array(name):
    ids = sorted(i for i, t in type_of.items() if t in groups[name])
    body = ", ".join(f"0x{i:02X}" for i in ids)
    lines, line = [], "      "
    for token in body.split(", "):
        if len(line) + len(token) + 2 > 104:
            lines.append(line.rstrip())
            line = "      "
        line += token + ", "
    lines.append(line.rstrip().rstrip(","))
    return f"  private static final int[] {name}_IDS = {{\n" + "\n".join(lines) + "\n  };\n"


p = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/ItemShuffle.java"
s = p.read_text()

# 1) the kind tables next to the ids that may not move
anchor = """  /** No model bigger than this goes into a room:"""
tables = "".join(array(n) for n in ("WEAPON", "AMMO", "HEAL", "MONEY", "TREASURE")) + "\n"
assert anchor in s
s = s.replace(anchor, tables + anchor)

# 2) readable labels and the log reader, before the public steps
anchor = """  // ---- the two public steps"""
helpers = '''  /** A readable word for an item id: its name where the port's docs name it, else the kind itemInfo gives it. */
  static String itemLabel(int id) {
    String name = null;
    if (id == 0x57) {
      name = "Spinell";                       // ITEM-EFFECTS-M37.md: 0x57 has type 12
    } else if (id == 0x71 || id == 0x78 || id == 0x79) {
      name = "Pesetas";                        // cheats.cpp: the three bags (thousands, tens, hundreds)
    }
    String kind = has(WEAPON_IDS, id) ? "weapon"
        : has(AMMO_IDS, id) ? "ammo"
        : has(HEAL_IDS, id) ? "recovery"
        : has(MONEY_IDS, id) ? "money"
        : has(TREASURE_IDS, id) ? "treasure"
        : has(KEYS_AND_FILES, id) ? "key/file"
        : "item";
    return (name == null ? kind : name) + String.format(" 0x%02x", id);
  }

  /** How an item record is placed: free on the floor, held by a crate/enemy, or hanging for a shot. */
  private static String placement(int waiting, int eff) {
    if (eff == 8) return "ceiling";
    if (waiting == 0) return "floor";
    return waiting == 1 ? "crate/enemy" : "held";
  }

  /** The last shuffle's log, or a line saying there is none yet. */
  static String readLog(File root) {
    File file = new File(root, "randomizer/items.txt");
    if (!file.isFile()) return "No shuffle log yet: shuffle the items once.";
    try {
      byte[] bytes = readAll(file);
      return new String(bytes, StandardCharsets.UTF_8);
    } catch (IOException | RuntimeException e) {
      return "The log could not be read: " + e;
    }
  }

''' + anchor
assert anchor in s
s = s.replace(anchor, helpers)

# 3) the log itself: header, per-room blocks, written at the end
anchor = """    int rooms = 0, areas = 0, added = 0;"""
assert anchor in s
s = s.replace(anchor, """    StringBuilder log = new StringBuilder();
    int rooms = 0, areas = 0, added = 0, changed = 0;""")

anchor = """        boolean debugHeld = false;
        for (int i = 0; i < count; i++) {"""
assert anchor in s
s = s.replace(anchor, """        boolean debugHeld = false;
        StringBuilder roomLog = new StringBuilder();
        int roomChanges = 0;
        for (int i = 0; i < count; i++) {""")

anchor = """          boolean held = (patched[at + WAITING_TYPE] & 0xFF) != 0;
          if (!MERGE_MODELS"""
assert anchor in s
s = s.replace(anchor, """          boolean held = (patched[at + WAITING_TYPE] & 0xFF) != 0;
          int eff = patched[at + EFF_TYPE] & 0xFF;
          String where = placement(held ? (patched[at + WAITING_TYPE] == 1 ? 1 : 2) : 0, eff);
          if (!MERGE_MODELS""")

anchor = """            if (held) {
              patched[at + EFF_TYPE] = 0;
              Log.i(TAG, file.getParentFile().getName() + "/" + file.getName() + ": held record " + i
                  + " at (" + position(patched, at) + ") 0x" + Integer.toHexString(old) + " -> 0x"
                  + Integer.toHexString(want));
            }"""
assert anchor in s
s = s.replace(anchor, """            if (held) {
              patched[at + EFF_TYPE] = 0;
              Log.i(TAG, file.getParentFile().getName() + "/" + file.getName() + ": held record " + i
                  + " at (" + position(patched, at) + ") 0x" + Integer.toHexString(old) + " -> 0x"
                  + Integer.toHexString(want));
            }
            roomChanges++;
            roomLog.append(String.format("  %2d  %-11s (%s)  %s -> %s%n", i, where, position(patched, at),
                itemLabel(old), itemLabel(want)));""")

anchor = """        if (!missing.isEmpty()) {"""
assert anchor in s
s = s.replace(anchor, """        if (roomChanges > 0) {
          log.append('\\n').append(file.getParentFile().getName()).append('/').append(file.getName())
              .append("  (").append(count).append(" areas, ").append(roomChanges).append(" changed)\\n")
              .append(roomLog);
        }
        changed += roomChanges;
        if (!missing.isEmpty()) {""")

anchor = """    String fingerprint = fingerprint(mapping.toString());"""
assert anchor in s
s = s.replace(anchor, """    String fingerprint = fingerprint(mapping.toString());
    String head = "RE4 offline randomizer - item shuffle\\nseed " + seed + "   fingerprint " + fingerprint
        + "\\n" + rooms + " rooms, " + changed + " item areas changed of " + areas
        + ", models merged: " + (MERGE_MODELS ? "yes" : "no") + "\\n"
        + "  record  placement   position                 was -> now\\n";
    try {
      writeAll(new File(root, "randomizer/items.txt"), (head + log).getBytes(StandardCharsets.UTF_8));
    } catch (IOException e) {
      Log.i(TAG, "the shuffle log could not be written: " + e);
    }""")

anchor = """    String summary = "Shuffled " + areas + " item areas in " + rooms + " rooms (seed " + seed + ", fingerprint """
assert anchor in s
s = s.replace(anchor, """    String summary = "Shuffled " + changed + " of " + areas + " item areas in " + rooms + " rooms (seed " + seed
        + ", fingerprint """)

anchor = """        + fingerprint + "), models +" + Math.max(0, added) + " bytes, rooms +" + Math.max(0, grew) + " bytes";"""
assert anchor in s
s = s.replace(anchor, """        + fingerprint + "), models +" + Math.max(0, added) + " bytes, rooms +" + Math.max(0, grew)
        + " bytes; the log is at randomizer/items.txt";""")

p.write_text(s)
print("tables and log added; braces:", s.count("{") - s.count("}"), "parens:", s.count("(") - s.count(")"))
