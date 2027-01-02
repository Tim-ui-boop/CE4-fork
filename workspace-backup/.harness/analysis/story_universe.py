"""Does the shuffle universe survive when only st1..st3 are collected (113 rooms, what the phone had)?"""
import collections
import json
import pathlib

data = json.loads(pathlib.Path(".harness/analysis/gc_survey.json").read_text())
rooms, doors = {}, collections.defaultdict(list)
for full, info in data.items():
    if "error" in info:
        continue
    short = full.split("/")[1]
    rooms[short] = [d for d in (info.get("event") or {}).get("doors") or []]

story = {r for r in rooms if r[:2] in ("r1", "r2", "r3")}      # st1..st3 only: what the phone collects


def target(d):
    return "r%d%02x" % (d["stage"], d["room"])


pairs, one_way = [], []
by = collections.defaultdict(list)
for r in story:
    for d in rooms[r]:
        by[r].append(d)

for r in story:
    for d in rooms[r]:
        t = target(d)
        if t == r:
            continue
        back = [x for x in by.get(t, []) if target(x) in story and target(x) == r]
        if back:
            pairs.append((r, t))
        else:
            one_way.append((r, t))

adj = collections.defaultdict(set)
for a, b in pairs + one_way + [(p[0], p[1]) for p in []]:
    if a in story and b in story:
        adj[a].add(b)
        adj[b].add(a)
# doors whose target is not collected still matter for the pairing, but not for the walk
for a, b in pairs:
    if b in story:
        adj[a].add(b)
        adj[b].add(a)

seen, stack = {"r100"}, ["r100"]
while stack:
    r = stack.pop()
    for n in adj.get(r, ()):
        if n not in seen:
            seen.add(n)
            stack.append(n)

print("story rooms:", len(story), " doors:", sum(len(rooms[r]) for r in story))
print("reachable from r100:", len(seen))
print("missing:", sorted(story - seen)[:12])
orphans = sorted({b for a, b in pairs + one_way if b not in story})
print("targets outside the collection:", len(orphans), orphans[:8])
