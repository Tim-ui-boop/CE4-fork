"""Generate port/whole/patches/0241-null-model-guard.patch from the real sources.

Runs from the workspace root. The runtime half (re4_null_model in room_raw.cpp) is port code and lives in the
repository; only the decomp source needs a patch hunk.
"""
import pathlib
import subprocess

CLONE = pathlib.Path("CE4-fork")
SRC = CLONE / "src/game/model.cpp"
OUT = CLONE / "port/whole/patches/0241-null-model-guard.patch"
SCRATCH = pathlib.Path(".harness/tmp-patch-check/0241")

DECL_ANCHOR = "void drawBoundingBox(Mtx m, cBoundingBox* bound);"
DECL_NEW = DECL_ANCHOR + '\nextern "C" int re4_null_model(const void* p);   // port (patch 0241): runtime/room_raw.cpp'

POS_OLD = """void cModel::setPos(Vec* newPos)
{
    Vec d;
    cParts* p;

    PSVECSubtract(newPos, &this->pos, &d);"""
POS_NEW = """void cModel::setPos(Vec* newPos)
{
    Vec d;
    cParts* p;

    if (re4_null_model(this) != 0) {   /* port (patch 0241): EmSetFromList2 hands out a null when it refuses */
        return;
    }
    PSVECSubtract(newPos, &this->pos, &d);"""

ANG_OLD = """void cModel::setAng(Vec* ang)
{
    this->ang = *ang;
    matUpdate();
}"""
ANG_NEW = """void cModel::setAng(Vec* ang)
{
    if (re4_null_model(this) != 0) {   /* port (patch 0241): same guard, same reason */
        return;
    }
    this->ang = *ang;
    matUpdate();
}"""

HEADER = '''# Port patch (branch feature/offline-randomizer): a model pointer a room script never checked.
#
# src/game/em_set.cpp EmSetFromList2 returns `errEm`, which is a null pointer, whenever it does not create an
# enemy: the list entry belongs to another room, is switched off, or - the case a shuffled map hits - it was
# already created (`d->be_flag & 2`). Several room scripts then write through the result without asking
# (src/st1/r11b.cpp:127/138 `boat->setPos`, for instance), and a null cModel faults inside setPos at the offset
# of its `pos` member (0xa4), which is what the phone logged on 21.11.:
#
#   C_VECSubtract ... fault addr 0xa4
#   R11bInit()+876 -> ScenarioRoomInit -> gameRoomInit -> GameTask
#
# The guard cannot live in the method as a plain `if (this == 0)`: a C++ compiler is allowed to assume that
# `this` is never null and removes the branch. So the method asks re4_null_model() (runtime/room_raw.cpp), a
# call it cannot see through, and returns when the pointer is null. setPos and setAng are the two entry points
# every script uses; both are protected here, and the port logs the first five occurrences so a broken room
# can be identified from logcat.
#
# Nothing changes for a non-null model: the functions keep their exact behaviour, only the null call is dropped.
'''


def main():
    SCRATCH.mkdir(parents=True, exist_ok=True)

    text = SRC.read_text()
    for anchor in (DECL_ANCHOR, POS_OLD, ANG_OLD):
        if anchor not in text:
            raise SystemExit("model.cpp: an anchor is missing (did the file change?)")
    new = text.replace(DECL_ANCHOR, DECL_NEW, 1).replace(POS_OLD, POS_NEW, 1).replace(ANG_OLD, ANG_NEW, 1)
    (SCRATCH / "model.cpp").write_text(new)

    rel = "src/game/model.cpp"
    proc = subprocess.run(
        ["diff", "-u", "--label", "a/" + rel, "--label", "b/" + rel, str(SRC), str(SCRATCH / "model.cpp")],
        capture_output=True, text=True)
    if proc.returncode not in (0, 1):
        raise SystemExit("diff failed: " + proc.stderr.strip())

    OUT.write_text(HEADER + proc.stdout)
    print("wrote", OUT, len(OUT.read_text().splitlines()), "lines")


if __name__ == "__main__":
    main()
