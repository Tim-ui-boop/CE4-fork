#!/usr/bin/env python3
"""Model the US catalog graph plus the 15 anchor transitions: how often does DoorProof's
strong-connectivity gate accept (a) a fully free destination permutation, (b) permutations
restricted to the vanilla destination-stage buckets (same-stage door mode)?"""
import pathlib
import random
import re

ROOT = pathlib.Path(__file__).resolve().parents[2]
APP = ROOT / "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp"


def catalog_pairs():
    cat = (APP / "DoorCatalog.java").read_text()
    pairs = []
    for row in re.findall(r"new Pair\((.*?)\),\n", cat):
        f = [x.strip() for x in row.split(",")]
        pairs.append(((int(f[0], 16), int(f[1], 16)), (int(f[7], 16), int(f[8], 16))))
    return pairs


def transitions():
    txt = (APP / "DoorParity.java").read_text()
    body = re.search(r"TRANSITIONS\s*=\s*\{(.*?)\n\s*\};", txt, re.S).group(1)
    return [(int(a, 16), int(b, 16)) for a, b in
            re.findall(r"\{(0x[0-9A-Fa-f]+),\s*(0x[0-9A-Fa-f]+)\}", body)]


def reach(adj, start):
    seen = {start}
    stack = [start]
    while stack:
        x = stack.pop()
        for y in adj.get(x, ()):
            if y not in seen:
                seen.add(y)
                stack.append(y)
    return seen


def main():
    pairs = catalog_pairs()
    trans = transitions()
    rooms = {r for p in pairs for r in (p[0][0], p[1][0])}
    base = {}
    for a, b in pairs:
        base.setdefault(a[0], set()).add(b[0])
        base.setdefault(b[0], set()).add(a[0])
    old = {k: set(v) for k, v in base.items()}
    for a, b in trans:
        old.setdefault(a, set()).add(b)
        old.setdefault(b, set()).add(a)
    nodes = reach(old, 0x100) | rooms
    print("nodes", len(nodes))
    dests = [t[1] for t in trans]
    stage = [d >> 8 for d in dests]
    buckets = {}
    for i, s in enumerate(stage):
        buckets.setdefault(s, []).append(i)
    print("destination-stage buckets:", {k: v for k, v in buckets.items()})

    def proof(assign):
        adj = {k: set(v) for k, v in base.items()}
        for (src, _), dst in zip(trans, assign):
            adj.setdefault(src, set()).add(dst)
        fwd = reach(adj, 0x100)
        rev = {}
        for a, bs in adj.items():
            for b in bs:
                rev.setdefault(b, set()).add(a)
        back = reach(rev, 0x100)
        return fwd == nodes and back == nodes

    ident = dests[:]
    rng = random.Random(20261225)
    free = 0
    for _ in range(4000):
        a = ident[:]
        rng.shuffle(a)
        free += proof(a)
    print("free permutations pass:", free, "/4000")

    buck = 0
    for _ in range(4000):
        a = ident[:]
        for idxs in buckets.values():
            vals = [ident[i] for i in idxs]
            rng.shuffle(vals)
            for i, v in zip(idxs, vals):
                a[i] = v
        buck += proof(a)
    print("dst-stage-bucket permutations pass:", buck, "/4000")

    # only stage-1 and stage-2 buckets vary, stage 3 fixed
    alt = 0
    for _ in range(2000):
        a = ident[:]
        for s in (1, 2):
            idxs = buckets[s]
            vals = [ident[i] for i in idxs]
            rng.shuffle(vals)
            for i, v in zip(idxs, vals):
                a[i] = v
        alt += proof(a)
    print("stage1+2 buckets only pass:", alt, "/2000")


if __name__ == "__main__":
    main()
