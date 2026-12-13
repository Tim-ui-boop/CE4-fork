#!/usr/bin/env python3
"""Regression checks for Playable Luis (patch 0294).

Luis plays the story as pl_type 6 through the stand-in cheat (runtime
cheats.cpp wantedChar/standIn), with his own model and motions from the
partner archive (em/pl14.drs, loaded by the runtime) and Leon's motions
where he has none (knife, back step, ladder, crouch, damaged set).
Set RE4_WHOLE_TREE to an existing whole_prepare output for a focused run.
"""
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
PATCH = ROOT / "port/whole/patches/0294-luis-player.patch"
PATCH2 = ROOT / "port/whole/patches/0295-luis-subscreen-life.patch"
PATCH3 = ROOT / "port/whole/patches/0296-luis-aim-sound.patch"
CHEATS = ROOT / "port/whole/runtime/cheats.cpp"
COREMENU = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/CoreMenu.java"


def read_optional(path):
    return path.read_text(encoding="utf-8") if path.is_file() else ""


def section(text, start, end):
    begin = text.index(start)
    return text[begin:text.index(end, begin)]


class LuisPlayerSources(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        supplied = os.environ.get("RE4_WHOLE_TREE")
        if supplied:
            cls.tree = Path(supplied).resolve()
            cls.temp = None
        else:
            cls.temp = tempfile.TemporaryDirectory(prefix="ce4-luis-player-")
            out = Path(cls.temp.name) / "prepared"
            proc = subprocess.run(
                [sys.executable, str(ROOT / "port/tools/whole_prepare.py"), "--out", str(out)],
                capture_output=True, text=True)
            if proc.returncode != 0:
                raise AssertionError(f"whole_prepare failed:\n{proc.stdout}\n{proc.stderr}")
            cls.tree = out / "tree"
        cls.patch = read_optional(PATCH)
        cls.cheats = CHEATS.read_text(encoding="utf-8")
        cls.menu = COREMENU.read_text(encoding="utf-8")
        cls.em = (cls.tree / "src/game/em.cpp").read_text(encoding="utf-8")
        cls.leon = (cls.tree / "src/game/pl_leon.cpp").read_text(encoding="utf-8")
        cls.player_h = (cls.tree / "include/player.h").read_text(encoding="utf-8")
        cls.read = (cls.tree / "src/game/read.cpp").read_text(encoding="utf-8")
        cls.player = (cls.tree / "src/game/player.cpp").read_text(encoding="utf-8")
        cls.handgun = (cls.tree / "src/wep/pl_handgun.cpp").read_text(encoding="utf-8")
        cls.ss_model = (cls.tree / "src/Sscrn/ss_model.cpp").read_text(encoding="utf-8")
        cls.ss_main = (cls.tree / "src/Sscrn/ss_main.cpp").read_text(encoding="utf-8")
        cls.cockpit = (cls.tree / "src/game/cockpit.cpp").read_text(encoding="utf-8")
        cls.pl_class = (cls.tree / "src/game/pl_class.cpp").read_text(encoding="utf-8")
        cls.cam_ctrl = (cls.tree / "src/game/cam_ctrl.cpp").read_text(encoding="utf-8")
        cls.pl_sub = (cls.tree / "src/game/pl_sub.cpp").read_text(encoding="utf-8")

    @classmethod
    def tearDownClass(cls):
        if cls.temp is not None:
            cls.temp.cleanup()

    def test_patch_and_player_class(self):
        self.assertTrue(PATCH.is_file(), "missing ordered patch 0294-luis-player.patch")
        self.assertIn("class cPlLuis : public cPlayer", self.player_h)
        self.assertIn("new (pEm) cPlLuis", self.em)
        self.assertIn("cPlLuis::cPlLuis()", self.leon)
        self.assertIn("re4_luis_arc()", self.leon)

    def test_player_data_is_leons_archive(self):
        body = section(self.read, "void ReadPlayerData(int type, int costume)\n{", "void ReleasePlData()\n{")
        self.assertIn("case 6:", body)
        init = section(self.player, "void PlayerInit()", "// Life by the player character")
        self.assertIn("case 6:", init)

    def test_luis_model_from_partner_archive(self):
        model = section(self.leon, "void cPlLuis::setModel()", "void cPlLuis::setMotion()")
        # partner archive entries (byte offsets in pl14 comments are entry*4):
        # body 4/5, hair 6/7, face 8/7, parts 9/10/11 with the body texture 5
        for entry in ("4", "5", "6", "7", "8", "9", "10", "11"):
            self.assertIn(f"PL_ARC_PTR(luis, {entry})", model)
        self.assertIn("Body->m_pFace = info;", model)
        self.assertIn("re4_luis_knife_arc()", model)
        self.assertIn("PL_ARC_PTR(knifeArc, 0xE)", model)
        self.assertIn("PL_ARC_PTR(knifeArc, 9)", model)
        self.assertIn("Body->setKnife(false);", model)
        # without the archive the model is Leon's (the debug start path)
        self.assertIn("luis == 0", model)

    def test_luis_footwork_motions_keep_leon_gaps(self):
        motion = section(self.leon, "void cPlLuis::setMotion()", "void cPlLuis::move()")
        # Leon's damaged/ladder set stays (player archive pG->pPlayer)
        self.assertIn("PLA_MOT(this, 0x5F, 0x32);", motion)
        self.assertIn("PLA_MOT(this, 0x67, 0x3C);", motion)
        # Luis's own footwork (partner entries: idle 0x10, walk 0x16, run 0x1A,
        # turn180 0x1C, turn left 0x12, turn right 0x14)
        self.assertIn("LUIS_MOT(this, 0x00, 0x10);", motion)
        self.assertIn("LUIS_MOT(this, 0x01, 0x11);", motion)
        self.assertIn("LUIS_MOT(this, 0x02, 0x16);", motion)
        self.assertIn("LUIS_MOT(this, 0x03, 0x17);", motion)
        self.assertIn("LUIS_MOT(this, 0x06, 0x1A);", motion)
        self.assertIn("LUIS_MOT(this, 0x07, 0x1B);", motion)
        self.assertIn("LUIS_MOT(this, 0x0B, 0x1C);", motion)
        self.assertIn("LUIS_MOT(this, 0x0C, 0x1D);", motion)
        self.assertIn("LUIS_MOT(this, 0x0D, 0x12);", motion)
        self.assertIn("LUIS_MOT(this, 0x0E, 0x13);", motion)
        self.assertIn("LUIS_MOT(this, 0x0F, 0x14);", motion)
        self.assertIn("LUIS_MOT(this, 0x10, 0x15);", motion)
        # no Luis back step / knife: slots 0x08..0x0A and 0x55.. stay the weapon's
        self.assertNotIn("LUIS_MOT(this, 0x08", motion)
        self.assertNotIn("LUIS_MOT(this, 0x55", motion)
        self.assertNotIn("LUIS_MOT(this, 0x59", motion)

    def test_luis_hands_and_cloth(self):
        hands = section(self.leon, "void cPlLuis::setRightHand(int type)", "void cPlLuis::move()")
        self.assertIn("luisArcOn()", hands)
        cloth = section(self.leon, "void cPlLuis::initCloth()", "int cPlLuis::checkXbutton()")
        self.assertIn("PlClothSetLuis(this, &luisHair);", cloth)
        self.assertIn("PlClothMoveLuis(this, &luisHair);", cloth)

    def test_luis_handgun_motions(self):
        # draw 0x1E, aim idle level/up/down 0x1F/0x25/0x26, fire 0x3D/0x3E/0x3F,
        # holster 0x22, reload 0x40 (partner entries)
        for luis_no in ("0x1E", "0x25", "0x1F", "0x26", "0x3D", "0x3E", "0x3F", "0x22", "0x40"):
            self.assertIn(f"luisWepMot({luis_no},", self.handgun)
        self.assertIn("pG->pl_type == 6", self.handgun)
        self.assertIn("re4_luis_arc()", self.handgun)

    def test_luis_aim_blend_matches_cabin_order(self):
        # cRoutine::moveWepSet uses level, positive pitch, negative pitch:
        # 0x7C, 0x94, 0x98 -> Luis entries 0x1F, 0x25, 0x26.
        aim = ("luisWepMot(0x1F, PL_ARC_PTR(arc, 0x26)), "
               "luisWepMot(0x25, PL_ARC_PTR(arc, 0x27)), "
               "luisWepMot(0x26, PL_ARC_PTR(arc, 0x28))")
        self.assertEqual(self.handgun.count(aim), 2)  # initial aim and after reload
        self.assertIn("luisWepMot(0x3D, PL_ARC_PTR(arc, 0x29)), luisWepMot(0x3E, PL_ARC_PTR(arc, 0x2A))", self.handgun)

    def test_luis_rifle_scope_does_not_reopen_after_release(self):
        rifle = (self.tree / "src/wep/pl_rifle.cpp").read_text(encoding="utf-8")
        # The release branch and the reopen branch share a frame. Reopening must
        # require the aim key still being held.
        self.assertIn("if (joyKamae() && pl->Motion.Seq_frame >=", rifle)
        self.assertIn("/* PORT (patch 0297): release during rifle reload must not reopen the scope. */", rifle)

    def test_luis_hurt_voice_and_bank_reload(self):
        sound = (self.tree / "src/game/snd.cpp").read_text(encoding="utf-8")
        self.assertIn("re4_luis_hurt_voice(blk, no)", sound)
        self.assertIn("id = 4;", sound)
        self.assertIn("int re4_luis_hurt_voice", self.cheats)
        loader = section(self.cheats, "void loadLuis()", "// The type re4_story_char_room")
        self.assertNotIn("if (gLuisArcLoaded)", loader)
        self.assertIn("each room", loader)

    def test_rifle_timer_is_initialized_before_use(self):
        rifle = (self.tree / "src/wep/pl_rifle.cpp").read_text(encoding="utf-8")
        self.assertNotIn("pl->m_Work4 = pl->m_Work4 + motionRate", rifle)
        self.assertIn("pl->m_Work4++;", rifle)

    def test_runtime_stand_in_switch(self):
        self.assertIn('"Leon", "Ashley", "Ada", "HUNK", "Krauser", "Wesker", "Luis", "Stalker Krauser"', self.cheats)
        self.assertIn("type <= kStalkerChoice ? type : 0", self.cheats)
        self.assertIn("if (wantsStalker) want = 4;", self.cheats)
        self.assertIn("pG->pl_type <= 6 && storyGame()", self.cheats)
        self.assertIn('"em/pl14.drs"', self.cheats)
        self.assertIn("kLuisArcAddr", self.cheats)
        self.assertIn("void* re4_luis_arc(void)", self.cheats)
        room = section(self.cheats, "void re4_story_char_room(void)", "// Patch 0228")
        self.assertIn("loadLuis();", room)

    def test_subscreen_weapon_filename_and_preview(self):
        # patch 0295: the case screen's weapon data filename switch had no case 6, so it
        # read a garbage name forever (the DVD queue jammed: inventory hung, sound
        # streaming stalled, the HUD froze) and the preview switch built no model at all
        self.assertTrue(PATCH2.is_file(), "missing ordered patch 0295-luis-subscreen-life.patch")
        fname = section(self.ss_model, "void weaponFilename(char* name, int no)", "// Every model gets")
        self.assertIn("case 6:", fname)
        preview = section(self.ss_model, "void playerModelInit()", "// Place the character model")
        self.assertIn("case 6:", preview)
        self.assertIn("luisModelInit(no, type);", preview)
        init = section(self.ss_model, "void luisModelInit(u16 no, u16 type)", "void leonModelInit(u16 no, u16 type)")
        for entry in ("4", "5", "6", "7", "8", "9", "10", "11"):
            self.assertIn(f"PL_ARC_PTR(luis, {entry})", init)
        self.assertIn("wep02Init(type);", init)
        change = section(self.ss_main, "void weaponChangeRequest(u16 no, u16 type)", "// 1 when no weapon change")
        self.assertIn("case 6:", change)
        wchange = section(self.ss_main, "void weaponChangeTask()", "case 6: {")
        self.assertIn("luisModelInit(wep_no, wep_type);", wchange)

    def test_life_meter_and_level(self):
        room = section(self.cockpit, "void LifeMeter::roomInit()", "disp(1);")
        self.assertIn("case 6:", room)
        self.assertIn("case 0:", room)
        level = section(self.pl_class, "getLifeLevel()", "// Event start: interrupt")
        self.assertIn("case 6:", level)
        self.assertIn("max = 1200;", level)

    def test_camera_attr_leon_for_luis(self):
        # patch 0201 routes every stand-in (standIn() covers 6 since 0294) to Leon here
        attr = section(self.cam_ctrl, "if (SubCharGetStatus() & 0x20000000) {", "attr = 0x40;")
        self.assertIn("re4_story_char_stand_in() ? 0 : pG->pl_type", attr)

    def test_aim_gate_accepts_luis(self):
        # patch 0296: joyKamae defaulted to 0 for pl_type 6, so every weapon routine
        # holstered the moment it readied (no aim, no fire, no grenade/egg throw)
        self.assertTrue(PATCH3.is_file(), "missing ordered patch 0296-luis-aim-sound.patch")
        kamae = section(self.pl_sub, "int joyKamae()", "// Knife stance key")
        self.assertGreaterEqual(kamae.count("case 6:"), 2)

    def test_luis_motion_sounds_use_his_dispatch(self):
        # patch 0296: his motions' sound keys dispatch as cSubLuis dispatches them
        # (blk5 +7 footsteps, blk8 the rest), not in the player's banks
        seq = section(self.pl_class, "void cPlayer::seqSeCtrl()", "// Aiming: the aim key held")
        self.assertIn("re4_luis_arc()", seq)
        self.assertIn("0x120000", seq)
        self.assertIn("SndCall(kind94", seq)
        self.assertIn("kind94 = 8;", seq)

    def test_luis_sequence_slots_are_sequences(self):
        motion = section(self.leon, "void cPlLuis::setMotion()", "void cPlLuis::move()")
        for slot, entry in ((1, 0x11), (3, 0x17), (7, 0x1B), (0xC, 0x1D),
                            (0xE, 0x13), (0x10, 0x15)):
            self.assertIn(f"LUIS_MOT(this, 0x{slot:02X}, 0x{entry:02X});", motion)

    def test_luis_handgun_never_uses_motion_as_sequence(self):
        self.assertIn("mot1 = (pG->pl_type == 6 && re4_luis_arc()) ? 0 : WEP_ARC_PTR(0x23);", self.handgun)
        self.assertIn("luisWepMot(0x23, WEP_ARC_PTR(0x25))", self.handgun)

    def test_luis_borrowed_motion_bounds_before_flip_and_lookup(self):
        motion = (self.tree / "src/game/motion.cpp").read_text(encoding="utf-8")
        body = section(motion, "void MotionMoveCore(", "void MotionHokan(")
        guard = body.index("pG->pl_type == 6 && re4_luis_arc()")
        self.assertIn("pEm == pPL || (pEm->kindid == 2 && pEm->nParts == 90)", body[guard:guard + 250])
        self.assertIn("pno >= pEm->nParts", body[guard:guard + 250])
        self.assertIn("continue;", body[guard:guard + 300])
        self.assertLess(guard, body.index("u16 fp = flipTbl[pno]"))
        self.assertLess(guard, body.index("p = pEm->getPartsPtr(pno)"))

    def test_luis_knife_input_and_archive(self):
        knife_key = section(self.pl_sub, "int joyLKamae()", "// Player in water")
        self.assertEqual(knife_key.count("pG->pl_type == 6"), 2)
        gun_key = section(self.pl_sub, "int joyKamae()", "// Knife stance key")
        self.assertIn("case 6:", gun_key[:gun_key.index("if (joyLKamae()")])
        knife = (self.tree / "src/game/pl_knife.cpp").read_text()
        self.assertIn("re4_luis_knife_arc()", knife)
        self.assertIn('DVDOpen((char*) "em/pl0a.drs"', self.cheats)
        self.assertIn("void* re4_luis_knife_arc()", self.cheats)

    def test_starting_bonus_weapons_are_base_level(self):
        item = (self.tree / "src/game/item.cpp").read_text()
        deal = section(item, 'int caseId = re4_randomizer_config_int("briefcase_case"', 'return caseSize;')
        self.assertIn("wp->lv = 0;", deal)
        self.assertIn("arm(primary);", deal)
        self.assertIn('"briefcase_primary"', deal)
        java = (ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/BriefcaseShuffle.java").read_text()
        self.assertIn('new WeaponSpec(0x37, "Handcannon"', java)
        self.assertIn('new WeaponSpec(0x34, "Chicago Typewriter"', java)

    def test_unified_progression_integration(self):
        item = (self.tree / "src/game/item.cpp").read_text()
        self.assertIn("re4_randomizer_weapon_progression()", item)
        self.assertIn("re4_randomizer_weapon_reload_frame", item)
        construct = section(item, "void cItemMgr::construct(", "// Slot by index")
        self.assertIn("p->lv = 0;", construct)
        merchant = (self.tree / "src/game/merchant.cpp").read_text()
        self.assertIn("re4_randomizer_weapon_progression()", merchant)

    def test_launcher_character_row(self):
        self.assertIn('{"Leon", "Luis", "Ada", "HUNK", "Krauser", "Wesker", "Stalker Krauser"}', self.menu)
        self.assertIn("{0, 6, 2, 3, 4, 5, 7}", self.menu)


if __name__ == "__main__":
    unittest.main()
