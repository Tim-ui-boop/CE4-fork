#!/usr/bin/env python3
"""Compare the disc return records with DoorCatalog, DoorParity and the hand lists.

Reads .harness/analysis/gc_door_returns.json (from gc_door_returns.py) and reports:
  - catalog arrival payloads versus the disc records of their vanilla partner;
  - every disc door socket missing from DoorCatalog, classified by reciprocity;
  - one-way doors derived from the disc versus DoorParity.TRANSITIONS;
  - the PC NO_RETURN / IGNORED_SOURCE sockets against the disc records.

Usage:
  python3 .harness/analysis/gc_return_check.py
  python3 .harness/analysis/gc_return_check.py --emit   # write DoorReturns.java
"""
import json
import pathlib
import re
import sys

HERE = pathlib.Path(".harness/analysis")
APP = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp")
CATALOG = APP / "DoorCatalog.java"
PARITY = APP / "DoorParity.java"
DATA = HERE / "gc_door_returns.json"
OUT_JAVA = APP / "DoorReturns.java"


def rows_by_socket():
    data = json.loads(DATA.read_text())
    out = {}
    for r in data["records"]:
        out[(r["room"], r["area"])] = r
    return out


def dest_room(row):
    return (row["dest_stage"] << 8) | row["dest_room"]


def catalog():
    text = CATALOG.read_text()
    pairs = []
    for row in re.findall(r"new Pair\((.*?)\),\n", text):
        f = [x.strip() for x in row.split(",")]
        a = (int(f[0], 16), int(f[1], 16))
        b = (int(f[7], 16), int(f[8], 16))
        # arrival AT a is (partToA, xToA..angToA); arrival AT b is (partToB, xToB..angToB)
        arr_a = (int(f[9]), float(f[10][:-1]), float(f[11][:-1]), float(f[12][:-1]), float(f[13][:-1]))
        arr_b = (int(f[2]), float(f[3][:-1]), float(f[4][:-1]), float(f[5][:-1]), float(f[6][:-1]))
        pairs.append((a, b, arr_a, arr_b))
    return pairs


def parity_table(name):
    text = PARITY.read_text()
    m = re.search(r"\b" + name + r"\s*=\s*\{(.*?)\n\s*\};", text, re.S)
    if not m:
        raise SystemExit("missing table " + name)
    return [[int(v, 0) for v in re.findall(r"0x[0-9A-Fa-f]+|\b\d+\b", row)]
            for row in re.findall(r"\{([^{}]*)\}", m.group(1))]


def close(a, b, eps=0.05):
    return abs(a - b) <= eps


def main():
    emit = "--emit" in sys.argv
    rows = rows_by_socket()
    pairs = catalog()
    cat_sockets = {}
    for a, b, arr_a, arr_b in pairs:
        cat_sockets[a] = (b, arr_a)
        cat_sockets[b] = (a, arr_b)

    print("disc records: %d   catalog sockets: %d" % (len(rows), len(cat_sockets)))

    # 1. catalog arrival payloads versus the disc record of the vanilla partner
    ok = bad = missing = 0
    problems = []
    for socket, (partner, arr) in sorted(cat_sockets.items()):
        if socket not in rows:
            missing += 1
            problems.append(("catalog socket not on disc", socket, None))
            continue
        if partner not in rows:
            missing += 1
            problems.append(("catalog partner not on disc", socket, partner))
            continue
        pr = rows[partner]
        part, x, y, z, ang = arr
        if (close(pr["x"], x) and close(pr["y"], y) and close(pr["z"], z)
                and close(pr["ang"], ang, 0.0005) and pr["dest_part"] == part):
            ok += 1
        else:
            bad += 1
            problems.append(("arrival payload differs", socket,
                             (part, round(x, 2), round(y, 2), round(z, 2), round(ang, 5),
                              pr["dest_part"], round(pr["x"], 2), round(pr["y"], 2),
                              round(pr["z"], 2), round(pr["ang"], 5))))
    print("catalog arrival payloads equal the partner disc record: %d, differ: %d, missing: %d"
          % (ok, bad, missing))
    for kind, socket, detail in problems[:20]:
        print("  %s r%03x:%02x %s" % (kind, socket[0], socket[1], detail))

    # 2. disc sockets missing from the catalog
    missing_sockets = sorted(set(rows) - set(cat_sockets))
    print("\ndisc sockets missing from DoorCatalog: %d" % len(missing_sockets))
    cat_pairs_of_room = {}
    for a, b, _, _ in pairs:
        cat_pairs_of_room.setdefault(a[0], set()).add(b)
    reciprocal = []
    oneway = []
    selfloop = []
    for socket in missing_sockets:
        r = rows[socket]
        d = dest_room(r)
        back = [s for s in missing_sockets
                if s[0] == d and dest_room(rows[s]) == socket[0] and s != socket]
        zero = (r["x"], r["y"], r["z"]) == (0.0, 0.0, 0.0)
        if d == socket[0]:
            selfloop.append(socket)
        elif back:
            reciprocal.append((socket, d, back))
        else:
            oneway.append((socket, d, zero))
    print("  reciprocal among the missing: %d sockets" % sum(1 + len(b) for _, _, b in reciprocal))
    for socket, d, back in reciprocal:
        r = rows[socket]
        print("    r%03x:%02x -> r%03x:%02x  payload (%.1f, %.1f, %.1f) ang %.5f part %d"
              % (socket[0], socket[1], d >> 8, d & 0xFF, r["x"], r["y"], r["z"], r["ang"],
                 r["dest_part"]))
    print("  one-way only: %d" % len(oneway))
    for socket, d, zero in oneway:
        r = rows[socket]
        print("    r%03x:%02x -> r%03x destpart %d payload (%.1f, %.1f, %.1f) ang %.5f%s"
              % (socket[0], socket[1], d, r["dest_part"], r["x"], r["y"], r["z"], r["ang"],
                 "  ZERO" if zero else ""))
    print("  self destination: %s" % ["%03x:%02x" % s for s in selfloop])

    # 3. one-way transitions versus DoorParity.TRANSITIONS
    transitions = parity_table("TRANSITIONS")
    derived = {}
    for socket, d, zero in oneway:
        derived.setdefault(socket[0], set()).add(d)
    hand = {}
    for t in transitions:
        hand.setdefault(t[0], set()).add(t[1])
    print("\nTRANSITIONS hand table: %d rows; disc one-way rooms: %d"
          % (len(transitions), len(derived)))
    for room in sorted(set(hand) | set(derived)):
        h = hand.get(room, set())
        d = derived.get(room, set())
        mark = "" if h == d else "   <-- DIFF"
        print("  r%03x hand %s disc %s%s"
              % (room, ["%03x" % v for v in sorted(h)], ["%03x" % v for v in sorted(d)], mark))

    # 4. hand lists versus the disc
    for table in ("NO_RETURN", "IGNORED_SOURCE", "KEY_LOCKED"):
        print("\n%s:" % table)
        for row in parity_table(table):
            socket = (row[0], row[1])
            r = rows.get(socket)
            if r is None:
                print("  r%03x:%02x  NOT ON DISC" % socket)
                continue
            d = dest_room(r)
            back = [s for s in rows if s[0] == d and dest_room(rows[s]) == socket[0] and s != socket]
            print("  r%03x:%02x -> r%03x part %d payload (%.0f, %.0f, %.0f) key %d flg %d fade %d back %s"
                  % (socket[0], socket[1], d, r["dest_part"], r["x"], r["y"], r["z"],
                     r["key_id"], r["key_flg"], r["fade"],
                     ["%03x:%02x" % s for s in back] or "none"))

    if emit:
        emit_java(rows)
    return 0


def emit_java(rows):
    lines = []
    for socket in sorted(rows):
        r = rows[socket]
        lines.append("    new Row(0x%03x, 0x%02x, 0x%03x, %d, %d, %d, %d, %.2ff, %.2ff, %.2ff, %.5ff),"
                     % (r["room"], r["area"], dest_room(r), r["dest_part"], r["key_id"],
                        r["key_flg"], r["fade"], r["x"], r["y"], r["z"], r["ang"]))
    text = JAVA_HEAD + "\n".join(lines) + "\n  };\n" + JAVA_TAIL
    OUT_JAVA.write_text(text)
    print("\nwrote %s (%d rows, %d bytes)" % (OUT_JAVA, len(rows), len(text)))


JAVA_HEAD = '''package com.ast.re4decomp;

/** US GameCube door return records read from the disc (SCE_AT door events).
 *
 * GENERATED by .harness/analysis/gc_return_check.py --emit from
 * .harness/analysis/gc_door_returns.json; do not hand-edit. Each row is one door record of
 * the retail discs: its destination room and part, its own arrival payload (next_pos and
 * next_ang_y, in the destination room coordinates), and the door flags. This is the US
 * counterpart of the PC Build B Tools/DoorRandomizerData/Return files. */
final class DoorReturns {
  static final class Row {
    final int room, area, destRoom, destPart, keyId, keyFlg, fade;
    final float x, y, z, ang;
    Row(int room, int area, int destRoom, int destPart, int keyId, int keyFlg, int fade,
        float x, float y, float z, float ang) {
      this.room = room; this.area = area; this.destRoom = destRoom; this.destPart = destPart;
      this.keyId = keyId; this.keyFlg = keyFlg; this.fade = fade;
      this.x = x; this.y = y; this.z = z; this.ang = ang;
    }
  }

  static final Row[] ROWS = {
'''

JAVA_TAIL = '''
  private static Row[] byKey() {
    Row[] out = new Row[0x50000];
    for (Row r : ROWS) out[key(r.room, r.area)] = r;
    return out;
  }

  private static final Row[] INDEX = byKey();

  private static int key(int room, int area) { return (room << 8) | (area & 0xFF); }

  /** The disc record of a socket, or null when the disc has no such door. */
  static Row find(int room, int area) { return INDEX[key(room, area)]; }

  /** Disc record of the partner that points back into this socket (the arrival source). */
  static Row returnOf(int room, int area) {
    for (Row r : ROWS) {
      if (r.destRoom == room && r.area != area && r.room != room) {
        Row back = find(room, area);
        if (back != null && back.destRoom == r.room) return r;
      }
    }
    return null;
  }
}
'''

if __name__ == "__main__":
    raise SystemExit(main())
