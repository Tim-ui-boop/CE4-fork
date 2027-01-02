"""Where each weapon-ish id sits: which stage and room. Shows whether an id is story or extras."""
import json
import pathlib

survey = json.loads(pathlib.Path(".harness/analysis/survey.json").read_text())
watch = [0x0C, 0x17, 0x29, 0x2C, 0x35, 0x01, 0x02, 0x0E]
for room in survey:
    path = room.get("path", "?")
    for slot in room.get("ita", {}).get("slots", []):
        item, count = slot
        if item in watch:
            print(f"0x{item:02x} x{count}  in {path}")
print()
stages = {}
for room in survey:
    stage = room.get("path", "?")[:3]
    stages[stage] = stages.get(stage, 0) + 1
print("rooms per stage:", stages)
extras = [r["path"] for r in survey if r.get("path", "").startswith(("st3", "st4", "st4"))]
print("st4 rooms:", [r["path"] for r in survey if r.get("path", "").startswith("st4")])
