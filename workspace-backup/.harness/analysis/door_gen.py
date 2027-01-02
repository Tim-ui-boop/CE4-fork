"""Reference generator for the door + key shuffle (the algorithm the app's DoorShuffle.java follows).

  python3 .harness/analysis/door_gen.py [seeds] [cross]

Reads .harness/analysis/gc_survey.json (the real rooms) and checks every seed with the gate rule:
a room holding a use area for item X may only be left once X is held.

Data model that matters for the patch (include/sce_at.h SCE_AT_DATA_DOOR):
  * a door record carries its OWN lock (key_id 0x6E, key_flg 0x6F) and a DESTINATION payload
    (position 0x5C..0x67, angle 0x68, stage 0x6C, room 0x6D, part 0x74);
  * the destination payload of a record belongs to the room it leads into, so swapping destinations
    must swap the payloads of the four records in the cycle: A<-C, C<-A, B<-D, D<-B.
    Locks never travel: a door stays locked where it is.
"""
import collections
import json
import pathlib
import random
import sys

SURVEY = pathlib.Path(".harness/analysis/gc_survey.json")
START = "r100"

data = json.loads(SURVEY.read_text())
rooms = {}
for full, info in data.items():
    if "error" in info:
        continue
    short = full.split("/")[1]
    rooms[short] = {
        "doors": [{"rec": d["rec"], "target": "r%d%02x" % (d["stage"], d["room"]), "stage": d["stage"],
                   "part": d["part"], "key_id": d["key_id"], "key_flg": d["key_flg"]}
                  for d in (info.get("event") or {}).get("doors") or []],
        "gates": [u["item"] for u in (info.get("event") or {}).get("uses") or []],
        "items": [i["id"] for i in info.get("items") or []],
    }

by_room = {r: collections.defaultdict(list) for r in rooms}
for r, info in rooms.items():
    for d in info["doors"]:
        by_room[r][d["target"]].append(d)

pairs, one_way = [], []
for r in sorted(rooms):
    for d in rooms[r]["doors"]:
        t = d["target"]
        if t == r:
            continue
        back = by_room.get(t, {}).get(r)
        if not back:
            one_way.append((r, d))
            continue
        if (r, d["rec"]) <= (t, back[0]["rec"]):
            pairs.append({"a": r, "b": t, "rec_a": d["rec"], "rec_b": back[0]["rec"],
                          "cross": int(r[1]) != int(t[1])})

fixed = [(r, d["target"]) for r, d in one_way] + [(p["a"], p["b"]) for p in pairs if p["cross"]]


def reach(edge_list, with_fixed=True):
    adj = collections.defaultdict(set)
    for a, b in edge_list:
        if a in rooms and b in rooms and a != b:
            adj[a].add(b)
            adj[b].add(a)
    if with_fixed:
        for a, b in fixed:
            if a in rooms and b in rooms:
                adj[a].add(b)
                adj[b].add(a)
    seen, stack = set(), [START]
    while stack:
        r = stack.pop()
        if r in seen or r not in rooms:
            continue
        seen.add(r)
        stack.extend(adj.get(r, ()))
    return seen


VANILLA = reach([(p["a"], p["b"]) for p in pairs])
print("rooms %d | two-way pairs %d (cross-stage %d) | one-way %d | door-reachable %d"
      % (len(rooms), len(pairs), sum(1 for p in pairs if p["cross"]), len(one_way), len(VANILLA)))

BASE = [(p["a"], p["b"]) for p in pairs if p["a"] in VANILLA and p["b"] in VANILLA and not p["cross"]]


def shuffle(rng, allow_cross, swaps=4000):
    """Two-door destination swap; kept only while every door-reachable room stays reachable."""
    edges = list(BASE) + ([(p["a"], p["b"]) for p in pairs if p["cross"] and p["a"] in VANILLA and p["b"] in VANILLA]
                          if allow_cross else [])
    for _ in range(swaps):
        i, j = rng.randrange(len(edges)), rng.randrange(len(edges))
        if i == j:
            continue
        (a, b), (c, d) = edges[i], edges[j]
        cand = [(a, d), (c, b)]
        if any(x == y or x in rooms and (x, y) in edges for x, y in cand):
            continue
        if not allow_cross and any(int(x[1]) != int(y[1]) for x, y in cand):
            continue
        edges[i], edges[j] = cand
        if not VANILLA <= reach(edges):
            edges[i], edges[j] = (a, b), (c, d)
    return edges


def bfs(edges):
    adj = collections.defaultdict(set)
    for a, b in edges + fixed:
        if a in rooms and b in rooms:
            adj[a].add(b)
            adj[b].add(a)
    dist, q = {START: 0}, collections.deque([START])
    while q:
        r = q.popleft()
        for n in adj.get(r, ()):
            if n not in dist:
                dist[n] = dist[r] + 1
                q.append(n)
    return dist


def place_keys(rng, edges):
    dist = bfs(edges)
    out = {}
    for key in sorted({g for info in rooms.values() for g in info["gates"]}):
        gates = [r for r, info in rooms.items() if key in info["gates"]]
        limit = min((dist.get(r, 10 ** 6) for r in gates), default=10 ** 6)
        picks = [r for r in rooms if dist.get(r, 10 ** 6) < limit and key not in rooms[r]["gates"]]
        out[key] = rng.choice(picks or [r for r in rooms if r in VANILLA])
    return out


def walk(edges, placement, held):
    adj = collections.defaultdict(set)
    for a, b in edges + fixed:
        if a in rooms and b in rooms:
            adj[a].add(b)
            adj[b].add(a)
    seen, stack = set(), [START]
    while stack:
        r = stack.pop()
        if r in seen or r not in rooms:
            continue
        seen.add(r)
        if [g for g in rooms[r]["gates"] if g not in held]:
            continue                      # cannot leave this room yet
        stack.extend(adj.get(r, ()))
    return seen


def run(seed, allow_cross):
    rng = random.Random(seed)
    edges = shuffle(rng, allow_cross)
    placement = place_keys(rng, edges)
    held = set()
    for _ in range(20):
        got = walk(edges, placement, held)
        more = {k for k, room in placement.items() if room in got}
        if more <= held:
            break
        held |= more
    final = walk(edges, placement, held)
    missing = sorted(VANILLA - final)
    vanilla_edges = list(BASE) + [(p["a"], p["b"]) for p in pairs if p["cross"]]
    changed = sum(1 for e in edges if e not in vanilla_edges and (e[1], e[0]) not in vanilla_edges)
    return {"seed": seed, "edges": edges, "placement": placement, "missing": missing,
            "rooms": len(final), "changed": changed,
            "cross": sum(1 for a, b in edges if int(a[1]) != int(b[1]))}


if __name__ == "__main__":
    n = int(sys.argv[1]) if len(sys.argv) > 1 else 6
    cross = "cross" in sys.argv
    print("mode:", "cross-stage allowed" if cross else "same-stage only")
    ok = 0
    for s in range(1, n + 1):
        r = run(s, cross)
        status = "ok" if not r["missing"] else "UNREACHABLE " + ",".join(r["missing"][:6])
        ok += not r["missing"]
        print("seed %2d  %3d/%3d rooms  doors changed %3d  cross-stage %2d  %s" %
              (s, r["rooms"], len(VANILLA), r["changed"], r["cross"], status))
    print("accepted %d/%d" % (ok, n))
