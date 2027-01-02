"""Test: the launcher shows the real deal result, not a read-only preview.

    python3 .harness/analysis/check_deal_and_show.py

RED while MainActivity still has a Preview button calling EnemyShuffle.preview(). GREEN when the
deal button reads enemies.txt after a successful deal and shows it in a scrollable dialog.
"""
import pathlib
import sys

REPO = pathlib.Path("CE4-fork")
APP = REPO / "port/android-decomp/app/src/main/java/com/ast/re4decomp/MainActivity.java"
STRINGS = REPO / "port/android-decomp/app/src/main/res/values/strings.xml"
src = APP.read_text()
strings = STRINGS.read_text()

problems = []
ui_path = REPO / "port/android-decomp/app/src/main/java/com/ast/re4decomp/RandomizerUi.java"
ui = ui_path.read_text() if ui_path.exists() else ""

if "EnemyShuffle.preview(" in src or "EnemyShuffle.preview(" in ui:
    problems.append("MainActivity/RandomizerUi still calls the read-only preview")
if "launch_rand_preview" in src or 'name="launch_rand_preview"' in strings:
    problems.append("the Preview button/string still exists")
if "RandomizerUi.attach(" not in src:
    problems.append("MainActivity does not mount the RandomizerUi hub")
for needle in ("Randomize Now", "Guide", "seedField", "EnemyShuffle.dealRooms("):
    if needle not in ui:
        problems.append(f"RandomizerUi is missing {needle!r}")
if "new ScrollView(act)" not in ui:
    problems.append("no scrollable result dialog after a successful deal")
for needle in ("launch_rand_deal", "launch_rand_active"):
    if 'name="%s"' % needle not in strings and needle not in ui:
        problems.append("missing string " + needle)

for p in problems:
    print("FAIL:", p)
print("RESULT:", "deal-and-show is wired" if not problems else "PROBLEMS FOUND")
sys.exit(0 if not problems else 1)
