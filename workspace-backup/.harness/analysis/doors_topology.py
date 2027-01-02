"""Door topology of the GC discs: which door records are mutual pairs, which are one-way.

A door record's destination is (stage, room, part). A two-way door is two records pointing at each
other; a one-way door is a chapter break / drop / scripted transition and must not be shuffled away.
This runs over .harness/analysis/gc_survey.json.
"""
import collections
import json
import pathlib

SURVEY = pathlib.Path(".harness/analysis/gc_survey.json")
data = json.loads(SURVEY.read_text())

doors = []   # (room, rec, target, stage, roombyte, part, key_id, key_flg)
for room, info in sorted(data.items()):
    if "error" in info:
        continue
    short = room.split("/")[1]
    for d in (info.get("event") or {}).get("doors") or []:
        target = "r%d%02x" % (d["stage"], d["room"])
        doors.append((short, d["rec"], target, d["stage"], d["room"], d["part"], d["key_id"], d["key_flg"]))

by_room = collections.defaultdict(list)
for d in doors:
    by_room[d[0]].append(d)

pairs, one_way, selfs = [], [], []
for d in doors:
    room, rec, target = d[0], d[1], d[2]
    if target == room:
        selfs.append(d)
        continue
    back = [o for o in by_room.get(target, []) if o[2] == room]
    if back:
        pairs.append((d, back[0]))
    else:
        one_way.append(d)

print("door records: %d   mutual pairs: %d (%d records)   one-way: %d   self: %d" %
      (len(doors), len(pairs), len(pairs) * 2, len(one_way), len(selfs)))

print("\n== one-way links (chapter breaks / scripted transitions: keep fixed) ==")
for d in sorted(one_way):
    print("  %s rec %2d -> %s part=%d key_id=%d key_flg=%d" % (d[0], d[1], d[2], d[5], d[6], d[7]))

print("\n== mutual pairs (the shuffle candidates) ==")
seen = set()
for a, b in sorted(pairs):
    key = tuple(sorted([a[2], b[2]]))
    line = "%s rec %2d <-> %s rec %2d" % (a[0], a[1], b[0], b[1])
    if a[6] or b[6]:
        line += "   locked: key_id %d/%d flg %d/%d" % (a[6], b[6], a[7], b[7])
    print("  " + line)

print("\n== rooms with a single door (dead ends) ==")
solo = [room for room in by_room if len(by_room[room]) == 1]
print("  " + ", ".join(sorted(solo)) if solo else "none")

print("\n== rooms with no door record at all ==")
none = [room.split("/")[1] for room, info in data.items()
        if "error" not in info and not ((info.get("event") or {}).get("doors"))]
print("  " + (", ".join(sorted(none)) or "none"))
