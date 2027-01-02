"""Which line records exist for sce_at.cpp, so a patch can be placed without pushing one out of its window."""
import json

RECORDS = "port/whole/byte_views.json"

rows = [r for r in json.load(open(RECORDS)) if "sce_at" in r.get("file", "")]
lines = sorted(r["line"] for r in rows)
print("records:", len(rows))
print("first 12:", lines[:12])
print("700..840:", [l for l in lines if 700 <= l <= 840])
print("lowest:", lines[0] if lines else None, "highest:", lines[-1] if lines else None)

fixed = json.load(open("port/whole/fixed_form.json"))
for name, spec in fixed.get("structs", {}).items():
    print("fixed_form:", name, spec)
