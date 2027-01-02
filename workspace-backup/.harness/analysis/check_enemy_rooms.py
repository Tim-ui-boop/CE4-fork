"""Check the generated Java room-safety table for the all-room enemy dealer.

    python3 .harness/analysis/check_enemy_rooms.py

Generates the table into a scratch file, verifies the 46/52/10 split, compiles the Java,
and compares it with the checked-in source file.
"""
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile

WS = pathlib.Path(".").resolve()
REPO = WS / "CE4-fork"
GEN = REPO / "port/tools/enemy_random_table.py"
JAVA = (REPO / "port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyRooms.java")

with tempfile.TemporaryDirectory() as td:
    tmp = pathlib.Path(td) / "EnemyRooms.java"
    p = subprocess.run([sys.executable, str(GEN), "--java-out", str(tmp)],
                       cwd=WS, capture_output=True, text=True)
    if p.returncode or not tmp.is_file():
        print("generator failed:", p.stdout.strip(), p.stderr.strip())
        sys.exit(1)
    text = tmp.read_text()
    p = subprocess.run(["javac", "-Xlint:all", "-d", td, str(tmp)],
                       capture_output=True, text=True)
    if p.returncode:
        print(p.stderr.strip())
        sys.exit(p.returncode)

rooms = re.search(r"static final int\[\] ROOM = \{(.*?)\};", text, re.S)
kinds = re.search(r"static final byte\[\] KIND = \{(.*?)\};", text, re.S)
driven = re.search(r"static final int\[\]\[\] DRIVEN = \{(.*?)\n  \};", text, re.S)
spawn = re.search(r"static final int\[\]\[\] SPAWN = \{(.*?)\n  \};", text, re.S)
forced = re.search(r"static final int\[\]\[\] FORCED = \{(.*?)\n  \};", text, re.S)
alias = re.search(r"static final boolean\[\] ALIAS = \{(.*?)\n  \};", text, re.S)
if not (rooms and kinds and driven and spawn and forced and alias):
    print("generated Java is missing ROOM/KIND/DRIVEN/SPAWN/FORCED/ALIAS arrays")
    sys.exit(1)

room_ids = [int(x, 16) for x in re.findall(r"0x[0-9a-fA-F]+", rooms.group(1))]
kind_vals = [int(x) for x in re.findall(r"\b[012]\b", kinds.group(1))]
counts = {k: kind_vals.count(k) for k in (0, 1, 2)}
print("rooms=%d kinds=%s" % (len(room_ids), counts))
if (len(room_ids), counts) != (108, {0: 46, 1: 10, 2: 52}):
    print("expected 108 rooms, 46 open / 10 untouched / 52 places-only")
    sys.exit(1)
if len(set(room_ids)) != len(room_ids) or 0x101 not in room_ids:
    print("room ids are not unique or r101 is missing")
    sys.exit(1)

if not JAVA.is_file():
    print("checked-in EnemyRooms.java is missing:", JAVA)
    sys.exit(1)
if JAVA.read_text() != text:
    print("checked-in EnemyRooms.java is out of date")
    sys.exit(1)
def table_entries(block):
    out = {}
    for nums, room in re.findall(r"\{([^}]*)\}, // r([0-9a-f]{3})", block):
        out[int(room, 16)] = {int(x, 16) for x in re.findall(r"0x[0-9a-fA-F]+", nums)}
    return out

driven_by_room = table_entries(driven.group(1))
spawn_by_room = table_entries(spawn.group(1))
forced_by_room = table_entries(forced.group(1))
if spawn_by_room.get(0x117) != {0x50, 0x51}:
    print("r117 SPAWN is wrong:", spawn_by_room.get(0x117))
    sys.exit(1)
if spawn_by_room.get(0x118) != set(range(0x79, 0x80)):
    print("r118 SPAWN is wrong:", spawn_by_room.get(0x118))
    sys.exit(1)
if spawn_by_room.get(0x100) != {0x03, 0x04, 0x05, 0x12, 0x13, 0x25, 0x26, 0x27,
                               0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x1D, 0x7A}:
    print("r100 SPAWN is wrong:", spawn_by_room.get(0x100))
    sys.exit(1)
keep = re.search(r"static final int\[\]\[\] KEEPROWS = \{(.*?)\n  \};", text, re.S)
if not keep:
    print("generated Java is missing the KEEPROWS array")
    sys.exit(1)
keep_by_room = table_entries(keep.group(1))
if keep_by_room.get(0x100) != {0x09} or keep_by_room.get(0x103) != {0x56}:
    print("KEEP rows are wrong:", {hex(k): v for k, v in keep_by_room.items() if v})
    sys.exit(1)
if 6 in spawn_by_room.get(0x100, set()) or 7 in spawn_by_room.get(0x100, set()) \
        or 8 in spawn_by_room.get(0x100, set()):
    print("r100 rows 6/7/8 (setEvtMotion cEmGanado cast) must not join the deal")
    sys.exit(1)
if 9 in spawn_by_room.get(0x100, set()):
    print("r100 row 9 (the story dog) must not join the deal")
    sys.exit(1)
if keep_by_room.get(0x100, set()) & spawn_by_room.get(0x100, set()):
    print("KEEP and SPAWN overlap in r100")
    sys.exit(1)
if 3 in forced_by_room.get(0x117, set()):
    print("Ashley's 0x03 must not be a Java FORCED enemy module")
    sys.exit(1)
for room, entries in spawn_by_room.items():
    if entries & driven_by_room.get(room, set()):
        print("SPAWN and DRIVEN overlap in", hex(room))
        sys.exit(1)
for room, entry in ((0x118, 0x78), (0x102, 0x4C), (0x20F, 0xED), (0x226, 0xB9)):
    if entry not in driven_by_room.get(room, set()):
        print("protected row is no longer DRIVEN:", hex(room), hex(entry))
        sys.exit(1)
# The 28 Nov audited SPAWN promotions, and the identity-reading rows that must stay DRIVEN.
for room, rows in ((0x104, {0xF2, 0xF8, 0xF9, 0xFA, 0xFB, 0xFE}),
                   (0x105, {0x59, 0x64, 0x65, 0x66, 0x68, 0x69, 0x6B, 0x6C, 0x6D, 0x6E}),
                   (0x10A, {0xB1, 0xB2, 0xB3, 0xB4, 0xB5, 0xB6, 0xB7, 0xB8, 0xB9, 0xBA}),
                   (0x10C, {0x04, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0x0C}),
                   (0x205, {0x58, 0x68, 0x69, 0x6A, 0x6B, 0x6C, 0x6D, 0x6E, 0x6F, 0x70}),
                   (0x209, {0x79, 0x7B, 0x7C, 0x7E, 0x7F, 0x88, 0x89, 0x8B}),
                   (0x226, {0xAA, 0xAB, 0xAC, 0xB3, 0xB4, 0xB5, 0xB6, 0xB7, 0xB8})):
    if rows - spawn_by_room.get(room, set()):
        print("audited SPAWN rows missing in", hex(room))
        sys.exit(1)
for room, entry in ((0x104, 0x5E), (0x104, 0xFC), (0x104, 0xFD), (0x10C, 0x02),
                    (0x209, 0x7D), (0x226, 0xAE), (0x226, 0xAF), (0x226, 0xB0)):
    if entry in spawn_by_room.get(room, set()):
        print("identity-reading row was promoted:", hex(room), hex(entry))
        sys.exit(1)
# Island SPAWN promotions and the identity-reading rows excluded by the island audit.
for room, rows in ((0x300, {0x00, 0x01, 0x02, 0x03, 0x04, 0x07, 0x0B}),
                   (0x305, {0x47, 0x48, 0xBC}), (0x306, {0x30, 0x31}),
                   (0x30B, {0x5D, 0x60, 0x63}), (0x30D, {0x5C, 0x5E}),
                   (0x30E, {0x76, 0x77, 0x78, 0x79, 0x7A, 0x7B}),
                   (0x316, {0x04, 0x06, 0x07}), (0x321, {0x67, 0x68, 0x69, 0x6A})):
    if rows - spawn_by_room.get(room, set()):
        print("audited island SPAWN rows missing in", hex(room))
        sys.exit(1)
for room, entry in ((0x300, 0x55), (0x306, 0x2E), (0x307, 0x32), (0x30C, 0x40),
                    (0x310, 0x5A), (0x320, 0x64)):
    if entry in spawn_by_room.get(room, set()):
        print("identity-reading island row was promoted:", hex(room), hex(entry))
        sys.exit(1)
alias_vals = re.findall(r"\b(true|false)\b", alias.group(1))
if len(alias_vals) != len(room_ids):
    print("ALIAS has", len(alias_vals), "values for", len(room_ids), "rooms")
    sys.exit(1)
alias_by_room = dict(zip(room_ids, [x == "true" for x in alias_vals]))
for room in (0x101, 0x104, 0x107, 0x108, 0x200):
    if not alias_by_room.get(room):
        print("room with canonical (0x10,0x20) counts is not ALIAS:", hex(room))
        sys.exit(1)
for room in (0x11E, 0x207, 0x21D, 0x224, 0x307, 0x309, 0x30C, 0x310, 0x327):
    if room in alias_by_room and alias_by_room[room]:
        print("single-id count room must not be ALIAS:", hex(room))
        sys.exit(1)
# The cabin keeps only Luis's special-type story row; the nine ordinary attackers are SPAWN.
if keep_by_room.get(0x11C) != {0xC8}:
    print("r11c KEEP rows are wrong:", keep_by_room.get(0x11C))
    sys.exit(1)
if driven_by_room.get(0x11C):
    print("r11c attackers must not be DRIVEN:", driven_by_room.get(0x11C))
    sys.exit(1)
if spawn_by_room.get(0x11C) != set(range(0xC9, 0xD2)):
    print("r11c attackers must be SPAWN:", spawn_by_room.get(0x11C))
    sys.exit(1)
# r11d waits for SceCountEmAlive(0x10,0x20) <= 10: its wave rows stay DRIVEN and the count is
# alias-safe, so a full deal cannot silently change the wave gate.
if not alias_by_room.get(0x11D):
    print("r11d wave gate needs ALIAS for counted ids")
    sys.exit(1)
if set(range(0xD2, 0xDC)) - driven_by_room.get(0x11D, set()):
    print("r11d wave rows are no longer DRIVEN:", sorted(set(range(0xD2, 0xDC))
          - driven_by_room.get(0x11D, set())))
    sys.exit(1)
print("SPAWN/FORCED/ALIAS table OK")
print("room table OK")
