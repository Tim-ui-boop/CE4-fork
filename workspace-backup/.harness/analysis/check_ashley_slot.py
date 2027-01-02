"""Test: the native patch routes Ashley's companion module to a dedicated slot.

    python3 .harness/analysis/check_ashley_slot.py

RED until patch 0256 exists; GREEN when it applies cleanly and keeps the four enemy slots intact.
"""
import pathlib
import re
import subprocess
import sys
import tempfile

WS = pathlib.Path(".").resolve()
REPO = WS / "CE4-fork"
PATCH = REPO / "port/whole/patches/0279-ashley-dedicated-module.patch"
TOOL = REPO / "port/tools/whole_make_patch.py"
NAME = "0279-ashley-dedicated-module"
FILES = ("src/game/read.cpp", "include/read.h", "src/game/main.cpp")


def main():
    if not PATCH.is_file():
        print("FAIL: patch 0279-ashley-dedicated-module.patch is missing")
        return 1
    text = PATCH.read_text(errors="surrogateescape")
    required = (
        "AshleyReadModule", "readAshleyModule", "ReleaseAshleyModule",
        "id == 3 || id == 5", "EmReadModule[4]",
    )
    for word in required:
        if word not in text:
            print("FAIL: patch is missing", word)
            return 1
    with tempfile.TemporaryDirectory() as td:
        root = pathlib.Path(td)
        for rel in FILES:
            target = root / rel  # patch -p1 strips the "a/" prefix
            target.parent.mkdir(parents=True, exist_ok=True)
            p = subprocess.run([sys.executable, str(TOOL), "--base", NAME, rel, str(target)],
                               cwd=REPO, capture_output=True, text=True)
            if p.returncode:
                print("FAIL: base", rel, p.stderr.strip())
                return 1
        p = subprocess.run(["patch", "-p1", "--dry-run", "--forward", "-d", str(root),
                            "-i", str(PATCH)], capture_output=True, text=True)
        if p.returncode:
            print("FAIL: patch does not apply:", p.stdout.strip(), p.stderr.strip())
            return 1
    print("ashley slot patch applies cleanly")
    return 0


if __name__ == "__main__":
    sys.exit(main())
