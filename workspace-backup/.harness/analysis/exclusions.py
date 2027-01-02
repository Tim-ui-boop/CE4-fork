"""Which ids a room slot may NOT shuffle freely, from the survey and item.cpp's types.

type 7  default of itemInfo: key / quest / misc items (the softlock-sensitive class)
type 9  weapon parts   type 10 files (their models are megabytes)
Id 0xFFFF and 0x00 are "nothing here".
"""
import json
import pathlib
import re

ROOT = pathlib.Path("CE4-fork")
survey = json.loads(pathlib.Path(".harness/analysis/survey.json").read_text())
src = (ROOT / "src/game/item.cpp").read_text().splitlines()
start = next(i for i, l in enumerate(src) if l.startswith("void itemInfo("))
end = next(i for i in range(start + 1, len(src)) if src[i].startswith("}"))
pending, type_of = [], {}
for line in src[start:end]:
    m = re.match(r"\s*case (0x[0-9A-Fa-f]+):", line)
    if m:
        pending.append(int(m.group(1), 16))
        continue
    m = re.match(r"\s*info->type = (\d+);", line)
    if m:
        for i in pending:
            type_of[i] = int(m.group(1))
        pending = []

in_slots = set()
models = {}
for room in survey:
    for slot in room.get("ita", {}).get("slots", []):
        if slot[0] not in (0, 0xFFFF):
            in_slots.add(slot[0])
    for model in room.get("itm", {}).get("models", []):
        models.setdefault(model[0], []).append(model[1] + model[2])

excluded = sorted(i for i in in_slots if type_of.get(i, 7) in (7, 9, 10))
print("ids in slots:", len(in_slots))
print("excluded (key/quest, part, file):", ", ".join(f"0x{i:02x}" for i in excluded))
print("types of the excluded:", {f"0x{i:02x}": type_of.get(i, 7) for i in excluded})
big = sorted((i for i in in_slots if models.get(i) and min(models[i]) > 512 * 1024))
print("ids whose smallest model exceeds 512 KiB:", ", ".join(f"0x{i:02x}" for i in big))
print("pool size after both rules:", len([i for i in in_slots if i not in excluded and min(models.get(i, [0])) <= 512 * 1024]))
print("java array:", "{" + ", ".join(f"0x{i:02X}" for i in excluded) + "}")
