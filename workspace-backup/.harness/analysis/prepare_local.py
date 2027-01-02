"""Run the port's whole_prepare.py locally (GNU patch is installed, so this mirrors CI).

  python3 .harness/analysis/prepare_local.py .harness/prep
"""
import pathlib
import subprocess
import sys

sys.path.insert(0, "port/tools")
import whole_prepare  # noqa: E402

out = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else ".harness/prep")
try:
    whole_prepare.prepare(out)
    print("prepare: ok")
except SystemExit as exc:
    print("prepare stopped:", exc)
    staged = out / "staging" / "src/game/game.cpp"
    if staged.exists():
        lines = staged.read_text(errors="surrogateescape").split("\n")
        for i, line in enumerate(lines):
            if "Rno0" in line and "u32" in line:
                print("  staged %d: %s" % (i + 1, line.strip()))
    raise
