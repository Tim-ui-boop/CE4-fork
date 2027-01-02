"""Generate port/whole/patches/0240-ashley-door-skip.patch from the real sources.

Runs from the workspace root. The runtime half of the change (re4_randomizer_doors in room_raw.cpp) is port
code and lives in the repository itself; only the decomp source (src/game/sce_at.cpp) needs a patch hunk,
because the prepare step stages src/ alone."""
import pathlib
import subprocess

CLONE = pathlib.Path("CE4-fork")
SCE = CLONE / "src/game/sce_at.cpp"
OUT = CLONE / "port/whole/patches/0240-ashley-door-skip.patch"
SCRATCH = pathlib.Path(".harness/tmp-patch-check/0240")

DECL_ANCHOR = 'cObj* setItemObj(void* bin, void* tpl, Vec* pos, Vec* rot);  // game/obj19.cpp'
DECL_NEW = DECL_ANCHOR + '\nextern "C" int re4_randomizer_doors(void);               // port (patch 0240): runtime/room_raw.cpp'

CHECK_OLD = '    if (pSUB != 0 && !ScfFlagChk(pG, SCF_NO_ASHLEY_DIST_CK)) {'
CHECK_NEW = ('    /* port (patch 0240): a shuffled map has no "back room" to leave her in, so the pair check is off */\n'
             '    if (pSUB != 0 && !ScfFlagChk(pG, SCF_NO_ASHLEY_DIST_CK) && re4_randomizer_doors() == 0) {')

HEADER = '''# Port patch (branch feature/offline-randomizer): with shuffled doors, let the player through a door even when
# Ashley cannot follow.
#
# The vanilla door handler refuses the door when the partner is present but too far behind
# (src/game/sce_at.cpp CheckDoorJumpWithAshley, message 0x67). That is what keeps the pair together in a fixed
# map. Once the doors are shuffled, the same check strands her in a room that no longer connects back, which is
# exactly what the PC randomizer's "Allow entering doors without Ashley" option is for (its shipping profile has
# it on).
#
# Not a blanket removal: the port asks re4_randomizer_doors(), implemented in port/whole/runtime/room_raw.cpp
# (not a patch: the prepare step stages src/ only). It reports whether <data>/randomizer/doors.active exists;
# DoorShuffle writes that marker only when it accepted a seed, and a refusal or "Restore original rooms" deletes
# it again. Without the marker the check behaves exactly as the disc does, and the flag the disc itself offers
# (SCF_NO_ASHLEY_DIST_CK) still wins when a scenario sets it.
#
# Two small edits in this file: one file-scope declaration, and the condition of the existing check. sce_at.cpp
# carries no byte-view record, so the prepare step cannot be pushed out of its window.
'''


def main():
    SCRATCH.mkdir(parents=True, exist_ok=True)

    sce = SCE.read_text()
    if DECL_ANCHOR not in sce or CHECK_OLD not in sce:
        raise SystemExit("sce_at.cpp: an anchor is missing (did the file change?)")
    sce_new = sce.replace(DECL_ANCHOR, DECL_NEW, 1).replace(CHECK_OLD, CHECK_NEW, 1)
    (SCRATCH / "sce_at.cpp").write_text(sce_new)

    rel = "src/game/sce_at.cpp"
    proc = subprocess.run(
        ["diff", "-u", "--label", "a/" + rel, "--label", "b/" + rel,
         str(SCE), str(SCRATCH / "sce_at.cpp")],
        capture_output=True, text=True)
    if proc.returncode not in (0, 1):
        raise SystemExit("diff failed: " + proc.stderr.strip())

    OUT.write_text(HEADER + proc.stdout)
    print("wrote", OUT, len(OUT.read_text().splitlines()), "lines")


if __name__ == "__main__":
    main()

