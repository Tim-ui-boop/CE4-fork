#!/usr/bin/env python3
"""Read the GameCube return-record data straight from the US discs.

Every SCE_AT door event (unit type 1) stores its own destination payload:
next_pos (3 floats at 0x5C), next_ang_y (0x68), next_stage_no (0x6C),
next_room_no (0x6D), key_id (0x6E), key_flg (0x6F), next_part_no (0x74),
key_se (0x75), open_se (0x76), fade_eff (0x77). That is the content PC Build B
keeps in Tools/DoorRandomizerData/Return/rXXX_N_return.txt, but here it is
native US disc evidence instead of PC data.

Usage:
  python3 .harness/analysis/gc_door_returns.py            # dump json + summary
  python3 .harness/analysis/gc_door_returns.py --check    # compare with DoorCatalog/TRANSITIONS
"""
import json
import pathlib
import re
import struct
import sys
import time

HERE = pathlib.Path(".harness/analysis")
OUT = HERE / "gc_door_returns.json"
SURVEY = HERE / "gc_survey.json"


def load_gc_rooms():
    sys.path.insert(0, str(HERE))
    import gc_rooms
    return gc_rooms


def extract():
    G = load_gc_rooms()
    survey = json.loads(SURVEY.read_text())
    # Disc 1 carries st1, st2 and st4; Disc 2 carries st3, st4 and st2/r22c. Index files
    # the same way the survey did (first disc wins) so each room is read from its own disc.
    order = [G.Disc(G.DISC), G.Disc(G.DISC2)]
    owner = {}
    for disc in order:
        for f in disc.files:
            m = re.search(r"(?:^|/)(st[1-4]/r[0-9a-f]{3})\.das$", f["path"].lower())
            if m and m.group(1) not in owner:
                owner[m.group(1)] = disc
    rows = []
    errors = []
    started = time.time()
    for n, key in enumerate(survey, 1):
        prefix, name = key.split("/")
        room = int(name[1:], 16)
        disc = owner.get(key)
        if disc is None:
            errors.append({"key": key, "error": "no disc has this room file"})
            continue
        try:
            body = G.room_body(disc, name)
            ev = G.chunk(body, "AEV")
        except Exception as exc:  # missing room file, bad chunk
            errors.append({"key": key, "error": str(exc)})
            continue
        if ev is None:
            errors.append({"key": key, "error": "no AEV chunk"})
            continue
        for i, rec in G.aev_records(ev):
            if rec[0x35] != 1:
                continue
            x, y, z, ang = struct.unpack(">4f", rec[0x5C:0x6C])
            rows.append({
                "room": room,
                "area": rec[0x36],
                "rec": i,
                "dest_stage": rec[0x6C],
                "dest_room": rec[0x6D],
                "dest_part": rec[0x74],
                "key_id": rec[0x6E],
                "key_flg": rec[0x6F],
                "fade": rec[0x77],
                "key_se": struct.unpack("b", rec[0x75:0x76])[0],
                "open_se": rec[0x76],
                "x": x,
                "y": y,
                "z": z,
                "ang": ang,
            })
        if n % 10 == 0:
            print("  %3d/%d rooms, %d records, %.0fs" % (n, len(survey), len(rows),
                                                         time.time() - started), flush=True)
    rows.sort(key=lambda r: (r["room"], r["area"]))
    return rows, errors


def main():
    rows, errors = extract()
    OUT.write_text(json.dumps({"count": len(rows), "errors": errors, "records": rows},
                              indent=0) + "\n")
    zero = [r for r in rows if (r["x"], r["y"], r["z"]) == (0.0, 0.0, 0.0)]
    seen = {}
    dupes = []
    for r in rows:
        k = (r["room"], r["area"])
        if k in seen:
            dupes.append(k)
        seen[k] = r
    print("rooms skipped: %d" % len(errors))
    for e in errors:
        print("  %s: %s" % (e["key"], e["error"]))
    print("door records: %d  unique sockets: %d  duplicates: %s"
          % (len(rows), len(seen), sorted("%03x:%02x" % d for d in dupes)))
    print("zero destination point: %d" % len(zero))
    selfdest = [r for r in rows if (r["dest_stage"] << 8 | r["dest_room"]) == r["room"]]
    print("doors whose destination room is their own room: %d" % len(selfdest))
    for r in selfdest:
        print("  r%03x area %d -> self part %d nextpos (%.1f, %.1f, %.1f)"
              % (r["room"], r["area"], r["dest_part"], r["x"], r["y"], r["z"]))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
