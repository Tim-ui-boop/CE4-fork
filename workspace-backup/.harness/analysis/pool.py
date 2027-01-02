"""What actually sits in the room item slots: ids, types, and model coverage.

Reads the survey (survey.json) and item.cpp's itemInfo switch (the type of each id),
then prints the pool that a full shuffle would deal with.
"""
import json
import pathlib
import re
import struct

ROOT = pathlib.Path("CE4-fork")
survey = json.loads(pathlib.Path(".harness/analysis/survey.json").read_text())


def types():
    src = (ROOT / "src/game/item.cpp").read_text().splitlines()
    start = next(i for i, l in enumerate(src) if l.startswith("void itemInfo("))
    end = next(i for i in range(start + 1, len(src)) if src[i].startswith("}"))
    pending, out = [], {}
    for line in src[start:end]:
        m = re.match(r"\s*case (0x[0-9A-Fa-f]+):", line)
        if m:
            pending.append(int(m.group(1), 16))
            continue
        m = re.match(r"\s*info->type = (\d+);", line)
        if m:
            for i in pending:
                out[i] = int(m.group(1))
            pending = []
    return out


type_of = types()

ids = {}
models = {}
for room in survey:
    if "error" in room:
        continue
    for slot in room.get("ita", {}).get("slots", []):
        item, count = slot
        if item in (0, 0xFFFF):
            continue
        ids.setdefault(item, []).append((room["path"], count))
    for model in room.get("itm", {}).get("models", []):
        item, binlen, tpllen = model
        models.setdefault(item, []).append(binlen + tpllen)

rooms = sum(1 for r in survey if "error" not in r)
print(f"{rooms} rooms surveyed, {sum(len(v) for v in ids.values())} item areas with an item, "
      f"{len(ids)} distinct ids in room slots")
print(f"{len(models)} distinct ids have a model somewhere in a room pack\n")

print("id   type  slots  model-rooms  smallest model")
for item in sorted(ids):
    t = type_of.get(item, -1)
    where = models.get(item, [])
    smallest = min(where) if where else 0
    flag = ""
    if t in (1, 3, 14):
        flag = "  WEAPON"
    elif t in (9,):
        flag = "  part"
    elif t == 10:
        flag = "  file"
    elif t in (5, 12):
        flag = "  treasure"
    elif t == 8:
        flag = "  money"
    elif t == 6:
        flag = "  recovery"
    elif t == 2:
        flag = "  ammo"
    print(f"0x{item:02x}  {t:4d}  {len(ids[item]):5d}  {len(where):11d}  {smallest:9d}{flag}")

print("\nids in slots without any model:", [f"0x{i:02x}" for i in sorted(ids) if i not in models])
