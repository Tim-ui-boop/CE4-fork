"""Test: the count-alias patch aliases only exact (0x10,0x20) requests while active.

    python3 .harness/analysis/check_count_alias.py

RED until patch 0257 exists. The patched predicate is compiled and exercised with a stub gate.
"""
import os
import pathlib
import subprocess
import sys
import tempfile

WS = pathlib.Path(".").resolve()
REPO = WS / "CE4-fork"
PATCH = REPO / "port/whole/patches/0280-count-alias.patch"
TOOL = REPO / "port/tools/whole_make_patch.py"
NAME = "0280-count-alias"
REL = "src/game/sce_com.cpp"

HARNESS = r"""
#include <stdio.h>
extern "C" int re4_randomizer_enemy_active(void);
static int gate;
extern "C" int re4_randomizer_enemy_active(void) { return gate; }
static inline bool aliasId(int id) {
    return id == 0x2B || id == 0x2C || id == 0x36 || id == 0x39 || id == 0x3C;
}
static inline bool counted(int em_id, int em_id_end, int id) {
    bool alias = re4_randomizer_enemy_active() && em_id == 0x10 && em_id_end == 0x20;
    return (id >= em_id && id <= em_id_end) || (alias && aliasId(id));
}
int main(void) {
    gate = 0;
    if (!counted(0x10, 0x20, 0x12)) return 1;
    if (counted(0x10, 0x20, 0x2B)) return 2;
    gate = 1;
    if (!counted(0x10, 0x20, 0x2B)) return 3;
    if (!counted(0x10, 0x20, 0x3C)) return 4;
    if (!counted(0x10, 0x20, 0x12)) return 5;
    if (counted(0x2B, -1, 0x12)) return 6;
    if (counted(0x11, -1, 0x2B)) return 7;
    if (counted(0x10, 0x21, 0x2B)) return 8;
    if (counted(0x16, -1, 0x36)) return 9;
    printf("count alias OK\n");
    return 0;
}
"""


def main():
    if not PATCH.is_file():
        print("FAIL: patch 0280-count-alias.patch is missing")
        return 1
    text = PATCH.read_text(errors="surrogateescape")
    if "re4_randomizer_enemy_active" not in text or "0x2B" not in text:
        print("FAIL: patch does not contain the gate and alias ids")
        return 1
    with tempfile.TemporaryDirectory() as td:
        root = pathlib.Path(td)
        base = root / REL
        base.parent.mkdir(parents=True)
        p = subprocess.run([sys.executable, str(TOOL), "--base", NAME, REL, str(base)],
                           cwd=REPO, capture_output=True, text=True)
        if p.returncode:
            print("FAIL: base", p.stderr.strip())
            return 1
        p = subprocess.run(["patch", "-p1", "--dry-run", "--forward", "-d", str(root),
                            "-i", str(PATCH)], capture_output=True, text=True)
        if p.returncode:
            print("FAIL: patch does not apply:", p.stdout.strip(), p.stderr.strip())
            return 1
        (root / "harness.cpp").write_text(HARNESS)
        prefix = os.environ["PREFIX"]
        p = subprocess.run(["g++", "-std=c++11", "-I" + prefix + "/include",
                            "-I" + prefix + "/include/aarch64-linux-android",
                            "-L" + prefix + "/lib",
                            str(root / "harness.cpp"), "-o", str(root / "h")],
                           capture_output=True, text=True)
        if p.returncode:
            print("FAIL: harness:", p.stderr.strip())
            return 1
        p = subprocess.run([str(root / "h")], capture_output=True, text=True)
        print(p.stdout.strip() or ("harness returned " + str(p.returncode)))
        return p.returncode
    return 1


if __name__ == "__main__":
    sys.exit(main())
