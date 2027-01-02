import difflib, os, pathlib, sys

BASE = pathlib.Path(os.environ["HARNESS_SCRATCH"]) / "ce4-luis-verify2/tree"
OUT = pathlib.Path("CE4-fork/port/whole/patches/0296-luis-aim-sound.patch")

EDITS = {
    "src/game/pl_sub.cpp": [
        ("""        case 2:
        case 3:
        case 5:
            break;
        default:
            return 0;
        }
        wep = pPL->Wep;""",
         """        case 2:
        case 3:
        case 5:
        case 6:  /* PORT (patch 0296): Luis, a gun character like Ada / HUNK / Wesker */
            break;
        default:
            return 0;
        }
        wep = pPL->Wep;"""),
        ("""        switch (pG->pl_type) {
        case 0:
        case 2:
        case 3:
        case 4:
        case 5:
            break;""",
         """        switch (pG->pl_type) {
        case 0:
        case 2:
        case 3:
        case 4:
        case 5:
        case 6:  /* PORT (patch 0296) */
            break;"""),
    ],
    "src/game/pl_class.cpp": [
        ('#include "atari.h"',
         '#include "atari.h"\nextern "C" void* re4_luis_arc();  /* PORT (patch 0296): runtime/cheats.cpp */'),
        ("""    no = Motion.Seq_old.Se - 1;
    switch (no) {""",
         """    no = Motion.Seq_old.Se - 1;
    /* PORT (patch 0296): Luis's own motions (his partner archive, patches 0294) carry his
       cabin sound keys, dispatched as his NPC self dispatches them (cSubLuis::seqSeCtrl,
       pl14.cpp): footsteps in the foot bank at his +7 ids, the rest in his own bank 8.
       Through the player's dispatch below they played in Leon's banks instead: wrong
       sounds at his steps and Illegal SE numbers (the phone log: blk 6 No.84, blk 1
       No.95) until a weapon switch put Leon's footwork motions back. The current
       motion's data pointer tells whose motion it is. */
    if (pG->pl_type == 6) {
        PlArc* luis94 = (PlArc*) re4_luis_arc();
        u8* mot94 = (u8*) Motion.pMot;

        if (luis94 && mot94 >= (u8*) luis94 && mot94 < (u8*) luis94 + 0x120000) {
            int parts94;
            u16 kind94;
            u32 se94 = no;

            switch (no) {
            case 0:
            case 2:
                parts94 = 0x14;
                kind94 = 5;
                se94 += 7;
                break;
            case 1:
            case 3:
                parts94 = 0x18;
                kind94 = 5;
                se94 += 7;
                break;
            case 4:
            case 5:
                parts94 = 0;
                kind94 = 5;
                se94 += 7;
                break;
            default:
                parts94 = 0;
                kind94 = 8;
                break;
            }
            SndCall(kind94, (u16) se94, &getPartsPtr(parts94)->world, id, 0, 0);
            Motion.Seq_old.Se = 0;
            return;
        }
    }
    switch (no) {"""),
    ],
}

HEADER = """# Playable Luis: aim gate and motion sounds (patch 0296, follows 0294/0295).
# A phone test of build 7041151a: Luis could not aim or shoot at all (and no
# grenades or eggs), and overlapping wrong sounds played from entering until a
# weapon switch. Its core log shows the archive read fine and repeated
# "SndCall : blk 6 No.84 / blk 1 No.95 Illegal SE No." Two pl_type 6 gaps:
# - game/pl_sub.cpp joyKamae: both branches default-return 0 for him, and every
#   weapon routine (handgun ready/set, grenade throw) holsters at once when
#   joyKamae()==0, so he could never stay aimed. Case 6 joins the gun
#   characters' arm in both branches (not Leon's/Krauser's L-trigger arm: his
#   aim key behaves like Ada's).
# - game/pl_class.cpp cPlayer::seqSeCtrl: his motions' sound keys were authored
#   for cSubLuis::seqSeCtrl (footsteps blk5 at +7 ids, the rest his blk8), but
#   the player's dispatch played them in Leon's banks (kind from the key's sub
#   field, raw numbers): wrong sounds at his steps and illegal numbers, until
#   weaponInit put a weapon file's footwork motions in the slots. Now a key
#   from a motion inside his partner archive (detected by Motion.pMot against
#   re4_luis_arc) dispatches his way; every other motion keeps the player's.
# At every other pl_type, and for Leon's motions at pl_type 6, nothing changes.
# A port feature; the GameCube matching sources stay untouched.
"""

out = [HEADER]
for rel, edits in EDITS.items():
    base = (BASE / rel).read_text(encoding="utf-8", errors="surrogateescape")
    text = base
    for old, new in edits:
        n = text.count(old)
        if n != 1:
            sys.exit(f"{rel}: anchor found {n} times (expected 1): {old[:80]!r}")
        text = text.replace(old, new)
    diff = difflib.unified_diff(base.splitlines(keepends=True), text.splitlines(keepends=True),
                                f"a/{rel}", f"b/{rel}", n=3)
    out.extend(diff)

OUT.write_text("".join(out), encoding="utf-8")
print("wrote", OUT)
