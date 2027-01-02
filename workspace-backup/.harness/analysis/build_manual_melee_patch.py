#!/usr/bin/env python3
"""Generate patch 0266 from real em10 melee routines and main-DOL integration."""
import difflib
from pathlib import Path

ROOT = Path(".").resolve()
REPO = ROOT / "CE4-fork"
OUT = REPO / "port/whole/patches/0290-manual-melee-actions.patch"
em = (REPO / "src/em10/em10.cpp").read_text()


def function(start, end, new_name):
    a = em.index(start + "\n{")  # skip same-signature forward declarations
    b = em.index(end, a)
    text = em[a:b]
    text = text.replace(start, "void " + new_name + "(cPlayer* pl)", 1)
    text = text.replace("pl->subArc = em->subArc;", "pl->subArc = em ? em->subArc : pG->pPlayer;")
    turn = "pl->ang.y += Muku(&pl->pos, &pl->pEmCatch->pos, pl->ang.y, 0.19634955f);"
    text = text.replace(turn, "if (pl->pEmCatch) {\n                " + turn + "\n            }")
    text = text.replace("plem10KickCamMove", "plMeleeKickCamMove")
    motion = {
        "plMeleeKick": "(pl->r_no_3 ? PL_ARC_PTR(pG->pPlayer, 0x25) : PL_ARC_PTR(pl->subArc, 0x29D))",
        "plMeleeKick2": "PL_ARC_PTR(pl->subArc, 0x29D)",
        "plMeleeKneeKick": "PL_ARC_PTR(pl->subArc, 0x2B4)",
        "plMeleeShowtay": "PL_ARC_PTR(pl->subArc, 0x2B4)",
        "plMeleeFS": "PL_ARC_PTR(pl->subArc, 0xD6)",
    }[new_name]
    trace = (f'    if (pl->r_no_2 == 0) re4_log("melee: motion {new_name} char=%d target=%d '
             f'arc=%p data=%p", pG->pl_type, pl->pEmCatch != 0, (void*) pl->subArc, {motion});\n')
    text = text.replace("    switch (pl->r_no_2) {", trace + "    switch (pl->r_no_2) {", 1)
    return text


shared = ["// Manual Strike/Grapple support. Shared current-character player routines, also used\n"
          "// with a null target for legal no-enemy whiffs (never for physical grabs).\n"
          "static void plMeleeKickCamMove(cPlayer* pl, int a)\n"
          "{\n"
          "    Vec pos;\n"
          "    Vec rot;\n"
          "    f32 tmp[2];\n"
          "    (void) pl;\n"
          "    (void) a;\n"
          "    (void) pos;\n"
          "    (void) rot;\n"
          "    (void) tmp;\n"
          "}\n\n"]
shared.append(function("static void plem10Kick(cPlayer* pl)", "// Player routine of Krauser's kick", "plMeleeKick"))
shared.append(function("static void plem10Kick2(cPlayer* pl)", "// Offers the suplex", "plMeleeKick2"))
shared.append(function("static void plem10KneeKick(cPlayer* pl)", "// Player routine of HUNK's neck break", "plMeleeKneeKick"))
shared.append(function("static void plem10Showtay(cPlayer* pl)", "// Robed type 6 Ganado", "plMeleeShowtay"))
fs = function("static void plem10FS(cPlayer* pl)", "// Player routine of the knee kick", "plMeleeFS")
fs = fs.replace("    Vec v;\n", "    Vec v;\n", 1) if "    Vec v;\n" in fs else fs
fs = fs.replace("    cEm* em = pl->pEmCatch;\n", "    cEm* em = pl->pEmCatch;\n"
                "    if (!em) {\n"
                "        EndPlDamage();\n"
                "        pl->dmg.set(0, 0xF);\n"
                "        return;\n"
                "    }\n", 1)
shared.append(fs)
shared.append(r'''
int plManualMeleeReady(int kind)
{
    cPlayer* pl = pPL;
    if (!pl) {
        re4_log("melee: refuse kind=%d: no player", kind);
        return 0;
    }
    int act = pl->actCheck();
    int spf = SpfFlagChk(pG, SPF_ACTBTN);
    int caught = StaFlagChk(pG, STA_PL_CATCHED);
    int died = StaFlagChk(pG, STA_DIEDEMO);
    int ready = pG->pl_type != 1 && pl->hp > 0 && pl->r_no_0 == 0 && act && !spf && !caught && !died;
    ready = ready && (kind == 1 || kind == 2);
    if (!ready) {
        re4_log("melee: refuse char=%d kind=%d hp=%d routine=%d/%d act=%d flags=%d/%d/%d",
                pG->pl_type, kind, pl->hp, pl->r_no_0, pl->r_no_1, act, spf, caught, died);
    }
    return ready;
}

static int plManualTargetRequired(int kind)
{
    // USA disc proof: pl00/pl0b/pl06/pl0a/pl0d all end before 0x29D and 0x2B4.
    // Every Strike needs the enemy archive, not the player's ordinary archive.
    if (kind == 1) return 1;
    // Leon's Grapple and Krauser's Knee use paired target-driven enemy reactions.
    return kind == 2 && (pG->pl_type == 0 || pG->pl_type == 4);
}

int plManualMelee(int kind, cEm* target)
{
    cPlayer* pl = pPL;
    if (!plManualMeleeReady(kind)) return 0;
    if (target && target->hp <= 0) return 0;
    if (!target && plManualTargetRequired(kind)) {
        re4_log("melee: target required char=%d kind=%d", pG->pl_type, kind);
        return 0;
    }

    if (kind == 1) {
        switch (pG->pl_type) {
        case 3:
            return 0;  // HUNK's target-driven Neckbreaker sequence is wired by the em10 path.
        case 4:
            SetPlDamage(target, plMeleeKick2);
            break;
        case 5:
            SetPlDamage(target, plMeleeShowtay);
            break;
        case 0:
        case 2:
            SetPlDamage(target, plMeleeKick);
            pl->r_no_3 = 0;
            break;
        default:
            return 0;
        }
    } else {
        switch (pG->pl_type) {
        case 0:
            return 0;  // Leon's enemy-family Suplex/Grapple is selected by the em10 path.
        case 4:
            SetPlDamage(target, plMeleeKneeKick);
            break;
        case 2:
        case 3:
        case 5:
            SetPlDamage(target, plMeleeKick);
            pl->r_no_3 = 1;
            break;
        default:
            return 0;
        }
    }
    pl->dmg.set(0, 0x1E);
    if (pSUB && !pSUB->dmg.isDamage()) pSUB->dmg.set(0, 0x1E);
    return 1;
}

''')
shared_text = "".join(shared)

pl_path = REPO / "src/game/pl_sub.cpp"
old_pl = pl_path.read_text()
insert = old_pl.index("// Shows / hides the weapon hand model")
new_pl = old_pl[:insert] + shared_text + old_pl[insert:]
new_pl = new_pl.replace('#include "math_sub.h"\n', '#include "math_sub.h"\n#include "motion.h"\n#include "pl_wep.h"\n#include "game.h"\n', 1)

new_pl = new_pl.replace('#include "read.h"\n', '#include "read.h"\n\nextern "C" void re4_log(const char* fmt, ...);\n', 1)

h_path = REPO / "include/pl_sub.h"
old_h = h_path.read_text()
new_h = old_h.replace("void EndPlDamage();\n", """void EndPlDamage();
// Shared current-character melee routines and manual Strike (1) / Grapple (2) dispatch.
void plMeleeKick(cPlayer* pl);
void plMeleeKick2(cPlayer* pl);
void plMeleeShowtay(cPlayer* pl);
void plMeleeKneeKick(cPlayer* pl);
void plMeleeFS(cPlayer* pl);
int plManualMeleeReady(int kind);
int plManualMelee(int kind, cEm* target);
""", 1)

em_path = REPO / "src/game/em.cpp"
old_em = em_path.read_text()
new_em = old_em.replace('#include "player.h"\n', '#include "player.h"\n#include "pl_sub.h"\n', 1)
new_em = new_em.replace('#include "em_sub.h"\n', '#include "em_sub.h"\n\nextern "C" int re4_melee_take(void);\nextern "C" void re4_log(const char* fmt, ...);\n', 1)
needle = """    if (!SpfFlagChk(pG, SPF_EM)) {
        applyFuncAll(emMove);
    } else if (pSUB && !SpfFlagChk(pG, SPF_SUBCHAR)) {
        emMove(pSUB);
    }
"""
replacement = """    bool emStopped = SpfFlagChk(pG, SPF_EM);
    if (!emStopped) {
        applyFuncAll(emMove);
    } else if (pSUB && !SpfFlagChk(pG, SPF_SUBCHAR)) {
        emMove(pSUB);
    }
    // Never leave a tap pending while cutscenes or events stop enemy updates.
    // Refuse it without starting a whiff; it must not fire after the event.
    if (emStopped) {
        int kind = re4_melee_take();
        if (kind) re4_log("melee: refused while enemies are stopped kind=%d", kind);
        return;
    }
    // A whiff must work in a room with no Ganado module to consume the overlay request.
    // With Ganados present, em10's targeting path consumes it instead.
    bool ganadoPresent = false;
    for (cEm* em = getActiveWork(); em; em = getNext(em)) {
        // All 16 shared-em10 Ganado modules: em10..em20, except Trader em18.
        if (em->isAlive() && em->id >= 0x10 && em->id <= 0x20 && em->id != 0x18) {
            ganadoPresent = true;
            break;
        }
    }
    if (!ganadoPresent) {
        int kind = re4_melee_take();
        if (kind) plManualMelee(kind, 0);
    }
"""
assert needle in new_em
new_em = new_em.replace(needle, replacement, 1)

em10_path = REPO / "src/em10/em10.cpp"
old_em10 = em10_path.read_text()
new_em10 = old_em10.replace('#include "pl_sub.h"\n',
                            '#include "pl_sub.h"\n\nextern "C" int re4_melee_take(void);\n', 1)
new_em10 = new_em10.replace("static void em10FSAction(cEm10* em);\n",
                            "static void em10FSAction(cEm10* em);\nstatic void em10ManualMeleeRequest();\n", 1)
new_em10 = new_em10.replace("void cEm10::move()\n{\n    FREE_EM10* w = EM10_WK(this);",
                            "void cEm10::move()\n{\n    em10ManualMeleeRequest();\n    FREE_EM10* w = EM10_WK(this);", 1)
for old, new in [("SetPlDamage(em, plem10Kick);", "SetPlDamage(em, plMeleeKick);"),
                 ("SetPlDamage(em, plem10Kick2);", "SetPlDamage(em, plMeleeKick2);"),
                 ("SetPlDamage(em, plem10Showtay);", "SetPlDamage(em, plMeleeShowtay);"),
                 ("SetPlDamage(em, plem10KneeKick);", "SetPlDamage(em, plMeleeKneeKick);"),
                 ("SetPlDamage(em, plem10FS);", "SetPlDamage(em, plMeleeFS);")]:
    assert old in new_em10
    new_em10 = new_em10.replace(old, new)

targeting = r'''// Manual melee targeting. One request is consumed at the first Ganado move, then the closest
// valid enemy receives the same native action callback as the corresponding ordinary prompt.
static int em10ManualTargetState(cEm10* em)
{
    if (!em->isAlive() || em->hp <= 0 || em->dmg.isDamage()) return 0;
    if (em->r_no_0 == 2 && (em->r_no_1 == 0x10 || em->r_no_1 == 0x14 || em->r_no_1 == 0x15)) return 0;
    return 1;
}

static int em10ManualKickCheck(cEm10* em)
{
    Vec a;
    Vec b;
    if (!em10ManualTargetState(em)) return 0;
    switch (pG->pl_type) {
    case 4:
        if (em->l_pl > 4000000.0f) return 0;
        break;
    default:
        if (em->l_pl > 2250000.0f) return 0;
        break;
    }
    if (fabsf(Muku(&pPL->pos, &em->pos, pPL->ang.y, 3.1415927f)) > 1.0471976f) return 0;
    // Manual melee deliberately includes oversized/elite em10 variants too. Their shared
    // reaction archives exist; only the ordinary prompt excludes them for game balance.
    if (fabsf(em->pos.y - pPL->pos.y) > 700.0f) return 0;
    EM10_KICK_LINE(a, b, em);
    if (SatMgr.hitCheck(&a, &b, 0, 0, 0, 0)) return 0;
    if (pG->pl_type == 3) {
        EM10_KICK_LINE(a, b, em);
        if (EatMgr.hitCheck(&a, &b, 0, 0, 0, 0)) return 0;
    }
    return 1;
}

static int em10ManualFSCheck(cEm10* em)
{
    FREE_EM10* w = EM10_WK(em);
    Vec a;
    Vec b;
    if (!em10ManualTargetState(em)) return 0;
    if (em->l_pl > 1000000.0f) return 0;
    if (fabsf(Muku(&pPL->pos, &em->pos, pPL->ang.y, 3.1415927f)) > 1.0471976f) return 0;
    // Manual melee deliberately includes oversized/elite em10 variants too. Their shared
    // reaction archives exist; only the ordinary prompt excludes them for game balance.
    if (pG->pl_type != 4 && w->Ganado == 0) return 0;
    if (fabsf(em->pos.y - pPL->pos.y) > 700.0f) return 0;
    a = em->pos;
    b = pPL->pos;
    a.y += 1500.0f;
    b.y += 1500.0f;
    if (SatMgr.hitCheck(&a, &b, 0, 0, 0, 0)) return 0;
    a = em->pos;
    b = pPL->pos;
    a.y += 1500.0f;
    b.y += 1500.0f;
    if (EatMgr.hitCheck(&a, &b, 0, 0, 0, 0)) return 0;
    return 1;
}

static int em10ManualUsesFS(int kind, cEm10* em)
{
    return kind == 2 && (pG->pl_type == 4 || (pG->pl_type == 0 && EM10_WK(em)->Ganado));
}

static int em10ManualTargetValid(int kind, cEm10* em)
{
    FREE_EM10* w = EM10_WK(em);
    if (em10ManualUsesFS(kind, em)) return em10ManualFSCheck(em);
    if (!em10ManualKickCheck(em)) return 0;
    if (kind == 1 && pG->pl_type == 3
        && ((w->Be_flg & 0x40000000) || w->pCore || w->pParasite || (w->Be_flg & 0x80))) return 0;
    return 1;
}

static cEm10* em10ManualTarget(int kind)
{
    cEm10* best = 0;
    for (cEm* em = EmMgr.getActiveWork(); em; em = EmMgr.getNext(em)) {
        // All 16 shared-em10 Ganado modules: em10..em20, except Trader em18.
        if (em->id < 0x10 || em->id > 0x20 || em->id == 0x18) continue;
        cEm10* candidate = (cEm10*) em;
        if (!em10ManualTargetValid(kind, candidate)) continue;
        if (!best || candidate->l_pl < best->l_pl) best = candidate;
    }
    return best;
}

static void em10ManualMeleeRequest()
{
    int kind = re4_melee_take();
    if (!kind) return;
    re4_log("melee: tap char=%d kind=%d routine=%d/%d hp=%d",
            pG ? pG->pl_type : -1, kind, pPL ? pPL->r_no_0 : -1, pPL ? pPL->r_no_1 : -1,
            pPL ? pPL->hp : -1);
    if (!plManualMeleeReady(kind)) return;
    cEm10* target = em10ManualTarget(kind);
    re4_log("melee: request char=%d kind=%d routine=%d/%d target=%d id=%02x type=%d dist2=%.0f arc=%p",
            pG->pl_type, kind, pPL->r_no_0, pPL->r_no_1, target != 0,
            target ? target->id : 0, target ? target->type : -1,
            target ? target->l_pl : -1.0f, target ? (void*) target->subArc : 0);
    if (!target) {
        plManualMelee(kind, 0);
        return;
    }
    if (kind == 1) {
        em10KickAction(target);
        re4_log("melee: callback em10KickAction char=%d", pG->pl_type);
    } else if (em10ManualUsesFS(kind, target)) {
        em10FSAction(target);
        re4_log("melee: callback em10FSAction char=%d", pG->pl_type);
    } else {
        em10KneeDownAction(target);
        re4_log("melee: callback em10KneeDownAction char=%d variant=%d", pG->pl_type, pPL->r_no_3);
    }
    re4_log("melee: after callback player=%d/%d enemy=%d/%d dmg=%d",
            pPL->r_no_0, pPL->r_no_1, target->r_no_0, target->r_no_1, target->dmg.isDamage());
}
// End manual melee targeting.

'''
# Keep the large addition after the original unit: lp64_int_casts.json records prepared line
# positions and whole_prepare searches only 40 lines around each reviewed cast.
new_em10 = new_em10 + targeting
assert "em10ManualMeleeRequest();\n    FREE_EM10* w" in new_em10
assert 'extern "C" int re4_melee_take(void);' in new_em10

parts = ["# Manual character-native melee actions (Strike/Grapple overlay commands).\n",
         "# Shared main-DOL routines, safe no-target whiffs, and em10 nearest-target dispatch.\n"]
for old, new, rel in [(old_h, new_h, "include/pl_sub.h"),
                      (old_pl, new_pl, "src/game/pl_sub.cpp"),
                      (old_em, new_em, "src/game/em.cpp"),
                      (old_em10, new_em10, "src/em10/em10.cpp")]:
    diff = "".join(difflib.unified_diff(old.splitlines(True), new.splitlines(True),
                                        fromfile="a/" + rel, tofile="b/" + rel, n=3))
    # Unified-diff context lines keep their required leading space. Only remove trailing
    # whitespace from added lines, including added blank lines whose '+' becomes the line itself.
    diff = "\n".join(line.rstrip() if line.startswith("+") else line
                     for line in diff.split("\n"))
    while "\n \n" in diff:
        diff = diff.replace("\n \n", "\n\n")
    parts.append(diff)
OUT.write_text("".join(parts))
print(f"Generated {OUT} with {len(shared_text.splitlines())} shared/dispatch lines")
