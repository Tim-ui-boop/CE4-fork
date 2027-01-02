"""Check the readEm() display-flag leak fix is present.

When all four enemy module slots are taken, readEm() returns NULL. Without patch 0258 it leaves
pG->Disp_flg at 0xFFFFFFFF (hide everything), which blanks the game world while audio and the
Android menu keep working. The patch restores the saved flags on that path.

    python3 .harness/analysis/check_readem_flags.py
"""
import pathlib
import sys

ROOT = pathlib.Path("CE4-fork")
src = (ROOT / "src/game/read.cpp").read_text()
patch = ROOT / "port/whole/patches/0281-readem-restore-display-flags.patch"

ok = True
if not patch.is_file():
    print("FAIL: patch 0258 is missing")
    sys.exit(1)
text = patch.read_text()
if "pG->Disp_flg = flags;" not in text or "return NULL;" not in text:
    print("FAIL: patch 0258 does not restore Disp_flg on the no-slot path")
    ok = False
if "@@ -279,6 +279,7 @@" not in text:
    print("WARN: patch 0258 hunk header changed")
if "pG->Disp_flg = 0xFFFFFFFF;" not in src:
    print("FAIL: the original readEm() flag save/restore shape is gone")
    ok = False
if "if (m == NULL) {" not in src:
    print("FAIL: readEm() no-slot path not found in the base source")
    ok = False

print("check_readem_flags:", "patch present, no-slot path restores display flags"
      if ok else "PROBLEMS FOUND")
sys.exit(0 if ok else 1)
