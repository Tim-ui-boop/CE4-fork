#!/usr/bin/env python3
"""Regression checks for Egg Surprise (patch 0291).

Verifies, against the real patched sources, that:
  - the game's objSubWep.cpp gains exactly the hatch hook and nothing else changes
    in the egg splat (effect/SndCall/hit-check order preserved), white eggs only;
  - the briefcase deal writes exactly ten white-egg entries when enabled, the
    config cap reads 25, and the seed log names the feature;
  - the native hatch runtime gates on egg_surprise=0 before any game state,
    excludes the partner/parasite back-spawns, Ashley, stand-in player archives
    and the egg-layer bird, pools Krauser human/mutated and Verdugo in the fresh
    list, caps fresh pulls at one module per egg, and falls back to loot when a
    hatch places nothing.

Set RE4_WHOLE_TREE to an existing whole_prepare output tree for a fast focused run.
"""
import os
from pathlib import Path
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
PATCH = ROOT / "port/whole/patches/0291-egg-surprise.patch"
RUNTIME = ROOT / "port/whole/runtime/egg_hatch.cpp"
JAVA_BRIEF = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/BriefcaseShuffle.java"
JAVA_UI = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/RandomizerUi.java"
JAVA_ENEMY = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyShuffle.java"
PATCH_0284 = ROOT / "port/whole/patches/0284-true-briefcase-loadout.patch"


def section(text, start, end):
    begin = text.index(start)
    return text[begin:text.index(end, begin)]


class EggSurpriseSources(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        supplied = os.environ.get("RE4_WHOLE_TREE")
        if supplied:
            cls.tree = Path(supplied).resolve()
            cls.temp = None
        else:
            import subprocess
            import sys
            cls.temp = tempfile.TemporaryDirectory(prefix="ce4-egg-surprise-")
            out = Path(cls.temp.name) / "prepared"
            proc = subprocess.run(
                [sys.executable, str(ROOT / "port/tools/whole_prepare.py"), "--out", str(out)],
                capture_output=True, text=True)
            if proc.returncode != 0:
                raise AssertionError(f"whole_prepare failed:\n{proc.stdout}\n{proc.stderr}")
            cls.tree = out / "tree"
        cls.obj = (cls.tree / "src/game/objSubWep.cpp").read_text()
        cls.patch = PATCH.read_text(encoding="utf-8")
        cls.runtime = RUNTIME.read_text()
        cls.brief = JAVA_BRIEF.read_text()
        cls.ui = JAVA_UI.read_text()
        cls.enemy = JAVA_ENEMY.read_text()
        cls.patch0284 = PATCH_0284.read_text()

    @classmethod
    def tearDownClass(cls):
        if cls.temp is not None:
            cls.temp.cleanup()

    def test_patch_hook_and_vanilla_splat_order(self):
        # The hook runs after the whole vanilla splat, inside cObjEgg::explode.
        splat = section(self.obj, "void cObjEgg::explode()", "// Nothing: an egg just sinks.")
        i_eff = splat.index("EstSet(")
        i_snd = splat.index("SndCall(1, 6")
        i_hit = splat.index("PlWepHitCheck2(")
        i_type = splat.index("pG->SeInfo.type = 1;")
        i_hook = splat.index("re4_egg_hatch(&pos, type);")
        self.assertTrue(i_eff < i_snd < i_hit < i_type < i_hook)
        # Exactly one hook call site, and the declaration lives in the includes.
        self.assertEqual(self.obj.count("re4_egg_hatch(&pos, type);"), 1)
        self.assertIn('extern "C" void re4_egg_hatch(Vec* pos, int eggType);', self.obj)

    def test_runtime_feature_gate_before_rng(self):
        # Off by default: the gate must precede every Rnd() call and spawn.
        hatch = section(self.runtime, "void eggHatch(Vec* pos)", "}  // namespace")
        gate = hatch.index('re4_randomizer_config_int("egg_surprise", 0)')
        first_rnd = hatch.index("Rnd()")
        self.assertLess(gate, first_rnd)
        # Ashley's segment and extra-mode guards live in stageRoomNow().
        guards = section(self.runtime, "bool stageRoomNow()", "int aliveEnemyCount()")
        self.assertIn("pl_type != 1", guards)
        self.assertIn("SYS_OMAKE_ADA_GAME", guards)
        self.assertIn("SYS_OMAKE_ETC_GAME", guards)
        self.assertIn("if (!stageRoomNow()) return;", hatch)

    def test_runtime_white_egg_gate(self):
        tail = self.runtime[self.runtime.index('extern "C" void re4_egg_hatch'):]
        self.assertIn("eggType != 3", tail)

    def test_runtime_forty_forty_twenty_and_count(self):
        hatch = section(self.runtime, "void eggHatch(Vec* pos)", "}  // namespace")
        self.assertIn("Rnd() % 100", hatch)
        self.assertIn("roll >= 80", hatch)          # top fifth is the dynamite
        self.assertIn("placeEggDynamite(pos)", hatch)
        self.assertIn("roll >= 40", hatch)          # next slice is loot
        self.assertIn("1 + (int)(Rnd() % 3)", hatch)  # 1..3 enemies

    def test_runtime_dynamite_and_big_blast(self):
        # The dynamite outcome: the Ganado dynamite model (module 0x12 loaded
        # on demand, free slot required), BombThrow with a randomized 1-2
        # second fuse converted from the live measured frame rate (the hook
        # counts Frame_cnt over wall time, so it is 1-2 s at both 30 and
        # 60 fps - a hardcoded frame count was wrong in one mode), the
        # thrower pointer set so the ticking/explosion sounds play, the lit-fuse
        # Ganado ignition effects + sound, dropped a little way in front of
        # the player (along the aim, player -> splat) a little above the
        # floor, and Timer3-marked for patch 0291's 9000-unit
        # blast (the emwep/em_sub hunks of the same patch).
        dyn = section(self.runtime, "bool placeEggDynamite(", "void eggHatch(")
        self.assertIn("EmReadSearch(0x12, 0, 0)", dyn)
        self.assertIn("PL_ARC_PTR(arc, 0xA2)", dyn)
        self.assertIn("PL_ARC_PTR(arc, 0xA3)", dyn)
        self.assertIn("eggFuseFrames()", dyn)            # measured-rate fuse
        fuse = section(self.runtime, "int eggFuseFrames()", "/* The lit-dynamite outcome")
        self.assertIn("gEggFps * 2", fuse)               # up to 2 seconds
        self.assertIn("re4_add_frame_hook(eggFpsHook)", self.runtime)
        self.assertIn("Frame_cnt", self.runtime)         # measured, not assumed
        self.assertIn("pEm_old = pPL", dyn)                 # tick gating (thrower)
        self.assertIn("setEffAlways(0x10, 0x2D)", dyn)      # Ganado ignition flame
        self.assertIn("setEffAlways2(0x10, 0x2F, 0, &ofs, 3)", dyn)  # fuse smoke
        self.assertIn("SndCall(8, 0x94", dyn)               # ignition sound
        self.assertIn("SatMgr.getFloor", dyn)               # a little above the floor
        self.assertIn("dx * 800.0f", dyn)                   # a little way in front
        self.assertIn("Timer3 = 0xE66", dyn)                # big-blast mark
        self.assertIn("Timer3 == 0xE66 ? 9000.0f : 5000.0f", self.patch)
        self.assertIn("radius > 6000.0f", self.patch)       # wider player reach
        self.assertIn("lim = 4500.0f", self.patch)          # wider full-damage ring

    def test_runtime_egg_loot_expires_quickly(self):
        # Egg loot is converted to the game's short-lived drop: 6 half-seconds
        # (3 s) with the disappear effect, save record cleared - unpicked egg
        # loot must not pile up as persistent room items.
        loot = section(self.runtime, "void dropEggLoot(", "bool moduleLoaded(")
        self.assertIn("SceAtCreateItemAt(", loot)
        self.assertIn("disappear_timer = 6", loot)
        self.assertIn("ctrl_flag |= 0x20", loot)
        self.assertIn("memset(&pG->item_save[it.save_no]", loot)

    def test_runtime_throw_speed_doubling(self):
        # While Egg Surprise is on, the wep19 throw motion doubles (patch 0291
        # wraps PlGrenadeMove): eggs/grenades throw twice as fast.
        self.assertIn("re4_egg_throw_begin(pl);", self.patch)
        self.assertIn("re4_egg_throw_end(pl);", self.patch)
        self.assertIn('extern "C" void re4_egg_throw_begin(cPlayer* pl);', self.patch)
        tail = section(self.runtime, "void re4_egg_throw_begin", "void re4_egg_throw_end")
        self.assertIn('re4_randomizer_config_int("egg_surprise", 0)', tail)
        self.assertIn("gEggThrowSpeed * 2.0f", self.runtime)

    def test_runtime_module_aware_picking(self):
        # Picks only kinds whose module is loaded or fits a free slot: the game
        # keeps four enemy modules, and a fifth kind's spawn fails silently
        # (the Id=15/36/39 failures the phone logs showed).
        mods = section(self.runtime, "bool moduleLoaded(", "bool hatchableId(")
        self.assertIn("EmReadModule[i].pData", mods)
        hatch = section(self.runtime, "void eggHatch(Vec* pos)", "}  // namespace")
        self.assertIn("hatchableId(e->id)", hatch)
        self.assertIn("hatchableId(kFreshPool[pi].id)", hatch)

    def test_runtime_exclusions_and_fresh_pool(self):
        elig = section(self.runtime, "bool hatchEligibleId", "bool stageRoomNow")
        self.assertIn("id == 0x24", elig)                    # egg-layer bird
        self.assertIn("id >= 0x2E && id <= 0x31", elig)      # stand-in player archives
        self.assertIn("id == 0xF || id == 0x25", elig)       # partner / parasite back-spawns
        fresh = section(self.runtime, "kFreshPool[]", ";")
        for needle in ("0x39, 0,", "0x39, 1,", "0x39, 2,", "0x2C, 0,"):
            self.assertIn(needle, fresh)  # Krauser human x2, mutated, Verdugo

    def test_runtime_one_fresh_module_and_loot_fallback(self):
        hatch = section(self.runtime, "void eggHatch(Vec* pos)", "}  // namespace")
        self.assertIn("freshModulePulled", hatch)
        self.assertIn("if (placed == 0) dropEggLoot(pos);", hatch)
        self.assertIn("SceAtCreateItemAt(", self.runtime)

    def test_runtime_room_hatches_revive_list_entries(self):
        # Loaded room enemies must hatch by reviving their own list slot
        # (EmSetFromList2, death check off): a fresh EmSetEvent copy is refused
        # by the game once the entry was created/killed, so hatches died for
        # good once a room's originals were all dead. Fresh-pool pulls still
        # use EmSetEvent, and revive failures are logged for diagnosis.
        revive = section(self.runtime, "bool reviveEgg(", "bool hatchAt(")
        self.assertIn("EmSetFromList2(pick.listNo, 0)", revive)
        self.assertIn("EmListSetAlive(pick.listNo, 1)", revive)
        self.assertIn("EggSurprise: revive failed", revive)
        spawn = section(self.runtime, "bool placeEgg(", "bool reviveEgg(")
        self.assertIn("EmSetEvent(&d)", spawn)
        self.assertIn("EggSurprise: spawn failed", spawn)
        hatch = section(self.runtime, "void eggHatch(Vec* pos)", "}  // namespace")
        self.assertIn("hatchAt(&spot, cands[at], angY)", hatch)
        self.assertIn("cands[ncand].listNo = i;", hatch)
        self.assertIn('extern "C" void re4_log(const char* fmt, ...);', self.runtime)

    def test_briefcase_deals_ten_white_eggs(self):
        deal = section(self.brief, "if (o.eggSurprise)", "d.items.sort(")
        self.assertIn("tryAddEgg(d, new Entry(0x08, 1,", deal)
        self.assertIn("for (int k = 0; k < 10; k++)", deal)
        self.assertIn('c.append("egg_surprise=")', self.brief)
        self.assertIn("i < 25", self.brief)  # config emission cap matches the native read cap

    def test_native_read_cap_raised(self):
        self.assertIn("if (itemCount > 25) itemCount = 25;", self.patch0284)

    def test_launcher_switch_and_snapshot(self):
        self.assertIn('"pcEggSurprise"', self.ui)
        self.assertIn("pc.briefcase.eggSurprise = on", self.ui)
        self.assertIn("cfg.briefcase.eggSurprise = cfg.eggSurprise;", self.enemy)
        self.assertIn('c.append("egg_surprise=0\\n");', self.enemy)


if __name__ == "__main__":
    unittest.main()
