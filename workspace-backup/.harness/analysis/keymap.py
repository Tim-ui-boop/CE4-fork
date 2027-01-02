"""Turn the room survey into the key <-> door map the randomizer needs.

  python3 .harness/analysis/keymap.py

Reads .harness/analysis/gc_survey.json (from gc_rooms.py survey) and prints, for every item
that some room's AEV "use" area requires: where the disc puts it, and which rooms want it.
Also lists every locked door (key_id != 0) and the room-to-room graph, so the seed rules can be
checked against reachability.
"""
import collections
import json
import pathlib

SURVEY = pathlib.Path(".harness/analysis/gc_survey.json")
data = json.loads(SURVEY.read_text())

needed = collections.defaultdict(set)     # item id -> rooms that require it
found = collections.defaultdict(set)      # item id -> rooms that hold it
locked = []                               # (room, target, key_id, key_flg)
graph = collections.defaultdict(set)      # room -> target rooms
uses_by_room = collections.defaultdict(list)

for room, info in sorted(data.items()):
    if "error" in info:
        continue
    short = room.split("/")[1]
    event = info.get("event") or {}
    for use in event.get("uses") or []:
        needed[use["item"]].add(short)
        uses_by_room[short].append(use["item"])
    for door in event.get("doors") or []:
        target = "r%d%02x" % (door["stage"], door["room"])
        graph[short].add(target)
        if door["key_id"]:
            locked.append((short, target, door["key_id"], door["key_flg"], door["part"]))
    for item in info.get("items") or []:
        found[item["id"]].add(short)

print("rooms: %d   keyed/locked doors: %d   item-gated uses: %d ids in %d rooms" %
      (len(data), len(locked), len(needed), sum(len(v) for v in uses_by_room.values())))

print("\n== items a room's use area requires (the progression keys) ==")
print("%-8s %-8s %s" % ("id", "placed in", "required in"))
for iid in sorted(needed):
    print("0x%02x     %-18s %s" % (iid, ",".join(sorted(found.get(iid, []))) or "NOWHERE",
                                   ",".join(sorted(needed[iid]))))

print("\n== locked doors (key_id set) ==")
if locked:
    for room, target, key_id, key_flg, part in locked:
        print("%s -> %s  key_id=%d key_flg=%d part=%d" % (room, target, key_id, key_flg, part))
else:
    print("none on the story rooms: every gate is an item-use area")

print("\n== room graph ==")
for room in sorted(graph):
    print("%s -> %s" % (room, ",".join(sorted(graph[room]))))

missing = [i for i in needed if i not in found]
print("\nrequired but never placed on the disc (script given): %s" %
      (", ".join("0x%02x" % i for i in missing) or "none"))
