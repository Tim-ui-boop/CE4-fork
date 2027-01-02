"""Read itemInfo() from the decomp and print id -> type, plus a check of the shuffle's keep-out list."""
import re
import sys

SRC = "CE4-fork/src/game/item.cpp"
START = "void itemInfo("

text = open(SRC, encoding="utf-8", errors="replace").read()
body = text[text.index(START):]
# itemInfo ends at the first line that is exactly "}" at column 0
end = body.index("\n}\n")
body = body[:end]

ids = []
table = {}
for line in body.splitlines():
    for cid in re.findall(r"case\s+(0x[0-9A-Fa-f]+)", line):
        ids.append(int(cid, 16))
    t = re.search(r"info->type\s*=\s*(\d+)", line)
    if t and ids:
        for i in ids:
            table[i] = int(t.group(1))
        ids = []
    if "default:" in line:
        ids = []
    elif re.search(r"info->type\s*=\s*itemType", line):
        ids = []

print("ids mapped: %d" % len(table))
kinds = {}
for i, t in sorted(table.items()):
    kinds.setdefault(t, []).append(i)
for t in sorted(kinds):
    ids_t = kinds[t]
    print("type %2d : %2d ids : %s%s" % (t, len(ids_t), " ".join("%02X" % i for i in ids_t[:14]),
                                        " ..." if len(ids_t) > 14 else ""))

KEEP = [0x0F, 0x1D, 0x1E, 0x1F, 0x39, 0x3A, 0x3B, 0x3C, 0x3D, 0x47, 0x48, 0x49, 0x4A, 0x4B, 0x4C,
        0x4D, 0x4E, 0x4F, 0x50, 0x69, 0x6E, 0x6F, 0x74, 0x7A, 0x7B, 0x80, 0x82, 0x83, 0x84, 0x85,
        0x86, 0x87, 0x88, 0x8B, 0x8C, 0x8D, 0x92, 0xA3, 0xA4, 0xA5, 0xA6, 0xA7, 0xAE, 0xAF, 0xB0,
        0xB1, 0xB2, 0xB3, 0xB4, 0xB5, 0xB6, 0xB7, 0xC3, 0xC4, 0xC5, 0xF4, 0xF5, 0xF6, 0xF7, 0xF8,
        0xF9, 0xFA, 0xFB]

print()
print("keep-out list (%d ids) by itemInfo type:" % len(KEEP))
kinds2 = {}
for i in KEEP:
    kinds2.setdefault(table.get(i, "unmapped"), []).append(i)
for t in sorted(kinds2, key=str):
    print("  %-10s %2d : %s" % (t, len(kinds2[t]), " ".join("%02X" % i for i in kinds2[t])))

print()
print("type 11 (key per the item.cpp comment) ids missing from the keep-out list:")
missing = [i for i, t in table.items() if t == 11 and i not in KEEP]
print("  " + (", ".join("%02X" % i for i in missing) if missing else "none"))
print("type 5 ids missing from the keep-out list:")
missing5 = [i for i, t in table.items() if t == 5 and i not in KEEP]
print("  " + (", ".join("%02X" % i for i in missing5) if missing5 else "none"))
print("type 7 ids missing from the keep-out list:")
missing7 = [i for i, t in table.items() if t == 7 and i not in KEEP]
print("  " + (", ".join("%02X" % i for i in missing7) if missing7 else "none"))
