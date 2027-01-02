"""Which doors of a room are link material (paired) and which are one-way, from the disc survey."""
import json

SURVEY = ".harness/analysis/gc_survey.json"
ROOMS = ("r100", "r101", "r102", "r103", "r104", "r105", "r106", "r107", "r22c", "r207", "r211", "r223", "r303", "r31d")


def key(stage, room):
    return "st%d/r%d%02x" % (stage, stage, room)


def short(k):
    return k.split("/")[1]


data = json.load(open(SURVEY))
doors = {k: (v.get("event") or {}).get("doors") or [] for k, v in data.items()}
back = {}
for k, ds in doors.items():
    for d in ds:
        if d.get("stage"):
            back.setdefault((k, key(d["stage"], d["room"])), []).append(d["area"])

for name in ROOMS:
    matches = [k for k in doors if short(k) == name]
    if not matches:
        continue
    k = matches[0]
    print("==", k)
    for d in doors[k]:
        dest = key(d["stage"], d["room"])
        back_doors = back.get((dest, k))
        tag = "paired" if back_doors and dest in doors else "ONE-WAY"
        print("   area %2d -> %-7s %-8s part %s key_id %s" % (d["area"], dest, tag, d["part"], d["key_id"]))
