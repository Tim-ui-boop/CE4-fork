"""Exercise the C++ compact archive reader on the user-supplied US discs."""
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
sys.path[:0] = [str(ROOT / 'tools'), str(ROOT / 'port/tools/original_import')]
from gcm import Disc
from drs import Drs

PROBE = r'''
#include "stalker_archive.h"
#include <cassert>
#include <fstream>
#include <iterator>
#include <vector>
int main(int argc, char** argv) {
    assert(argc == 3);
    std::ifstream in(argv[1], std::ios::binary);
    std::vector<unsigned char> data((std::istreambuf_iterator<char>(in)), {}), out(0xe8000);
    auto read = [&](unsigned at, unsigned n, unsigned char* dst) {
        if (at > data.size() || n > data.size() - at) return false;
        std::memcpy(dst, data.data() + at, n); return true;
    };
    const bool outfit = data.size() > 8 && std::memcmp(data.data(), "event/", 6) == 0;
    auto extract = [&](unsigned capacity) {
        return outfit ? stalker_archive::extractOutfit(read, data.size(), out.data(), capacity)
                      : stalker_archive::extract(read, data.size(), out.data(), capacity);
    };
    unsigned size = extract(out.size());
    if (argv[2][0] == '-') { assert(!size); return 0; }
    assert(size && !extract(size - 1));
    assert(extract(out.size()) == size);
    std::ofstream(argv[2], std::ios::binary).write(reinterpret_cast<char*>(out.data()), size);
}
'''

class StalkerArchive(unittest.TestCase):
    def test_knife_uses_player_hit_path(self):
        patch = (ROOT / 'port/whole/patches/0305-stalker-krauser.patch').read_text()
        self.assertIn('+++ b/src/game/pl_knife.cpp', patch)
        knife = patch.split('+++ b/src/game/pl_knife.cpp', 1)[1]
        for token in ('re4_stalker_entry(0xa1)', 're4_stalker_entry(0xa2)',
                      'STA_ACT_DONT_FIRE', 'Seq_old.Free & 1', 'hitCheck(pl, 2,',
                      'pl->r_no_2 = 1;', 'pl->r_no_3 = 4;'):
            self.assertTrue(token in knife, token)
        self.assertNotIn('EmCatchPLSet', knife)

    def test_room_switch_waits_for_free_footwork(self):
        runtime = (ROOT / 'port/whole/runtime/cheats.cpp').read_text()
        switch = runtime.split('void switchNow()\n{', 1)[1].split('\n}\n', 1)[0]
        guard = switch.split('const bool touchesStalker', 1)[1].split('tried = want;', 1)[0]
        for token in ('gStalkerSelected', 'kStalkerChoice', 'pPL->r_no_0 != 0',
                      'pPL->r_no_1 > 4', 'STA_PL_CATCHED', 'STA_EVENT_SYSYTEM'):
            self.assertTrue(token in guard, token)
        self.assertLess(switch.index('const bool touchesStalker'), switch.index('SceAtExecRoomJump'))

    def test_no_story_action_dispatch_overrides(self):
        patch = (ROOT / 'port/whole/patches/0305-stalker-krauser.patch').read_text()
        self.assertIn('+++ b/src/game/player.cpp', patch)
        self.assertNotIn('+++ b/src/game/pl_wep.cpp', patch)
        for name in ('act_btn.cpp', 'pl_class.cpp', 'pl_event.cpp', 'sce_at.cpp', 'game.cpp'):
            self.assertNotIn(f'/src/game/{name}', patch)

    def test_evasion_buttons_and_story_gate(self):
        patch = ROOT / 'port/whole/patches/0306-stalker-evasions.patch'
        self.assertTrue(patch.is_file(), 'missing Stalker evasion integration')
        source = patch.read_text()
        for token in ('0x44', '0x6f', '0x75', 'STA_PL_CATCHED', 'SPF_ACTBTN', 'SatMgr.getFloor', 'SatMgr.hitCheck'):
            self.assertIn(token, source)
        menu = ROOT / 'port/android-decomp/app/src/main/java/com/ast/re4decomp/CoreTouch.java'
        for action in ('stalker_roll', 'stalker_step', 'stalker_flip'):
            self.assertIn(action, menu.read_text())

    def test_contextual_throws_keep_player_inventory(self):
        patch = ROOT / 'port/whole/patches/0307-stalker-cover-and-voice.patch'
        self.assertTrue(patch.is_file())
        text = patch.read_text()
        for marker in ('0x94', '0x97', '0x99', 'SatMgr.hitCheck', 'SatMgr.getFloor',
                       're4_stalker_voice', 'STA_ACT_DONT_FIRE'):
            self.assertIn(marker, text)
        self.assertNotIn('setGrenadeThrow', text)
        self.assertNotIn('em39_R1_', text)

    def test_combo_uses_player_hits_without_capture(self):
        patch = ROOT / 'port/whole/patches/0308-stalker-combo.patch'
        self.assertTrue(patch.is_file(), 'missing standalone combo')
        text = patch.read_text()
        for marker in ('0xba, 0xbc, 0xbe, 0xc0', 'MotionCheckCrossFrame',
                       'hitCheck(pl, 2, 8)', 'setKnife(false)', 'kind == 6'):
            self.assertIn(marker, text)
        self.assertNotIn('EmCatchPLSet', text)

    def test_weapon_adapters_preserve_player_paths(self):
        patch = ROOT / 'port/whole/patches/0309-stalker-weapons.patch'
        self.assertTrue(patch.is_file(), 'missing weapon adapters')
        source = patch.read_text()
        for marker in ('0x92', '0x90', 'pl->Wep->m_pWep->bulletNum()', 'm_Work7 = 3', 'joyKamae()', 'STA_EVENT_SYSYTEM'):
            self.assertIn(marker, source)
        self.assertNotIn('em39_R1_', source)

    def test_grab_routes_to_target_queue_not_dodge_queue(self):
        request = (ROOT / 'port/whole/runtime/manual_melee_request.cpp').read_text()
        api = (ROOT / 'port/whole/runtime/core_api.cpp').read_text()
        manager = (ROOT / 'port/whole/patches/0290-manual-melee-actions.patch').read_text()
        self.assertIn('what == 26 || what == 27 || what == 33', api)
        self.assertIn('re4_melee_request(what - 25)', api)
        self.assertIn('kind != 1 && kind != 2 && kind != 8', request)
        self.assertIn('kind < 3 || kind > 7', request)
        self.assertIn('if (!ganadoPresent) {\n+        int kind = re4_melee_take();', manager)
        self.assertIn('if (emStopped) {\n+        int kind = re4_melee_take();', manager)

    def test_touch_actions_keep_unique_ids_and_aligned_labels(self):
        source = (ROOT / 'port/android-decomp/app/src/main/java/com/ast/re4decomp/CoreTouch.java').read_text()
        arrays = [source.split(name + ' = {', 1)[1].split('};', 1)[0].split(',')
                  for name in ('ACTIONS', 'LABELS', 'COLOURS')]
        actions = [action.strip() for action in arrays[0]]
        self.assertEqual(len(set(actions)), len(actions))
        self.assertEqual([len(array) for array in arrays], [len(actions)] * 3)
        self.assertEqual(actions[-6:], ['ROLL', 'STEP', 'FLIP', 'COMBO', 'VOLLEY', 'GRAB'])

    def test_grab_requires_supported_target(self):
        patch = ROOT / 'port/whole/patches/0312-stalker-knife-grab.patch'
        self.assertTrue(patch.is_file(), 'missing target-only fallback')
        source = patch.read_text()
        for marker in ('kind == 8', 're4_stalker_grab_ready()', 'em10StalkerGrabValid',
                       'EmCatchPLSet', 'plem10StalkerKnifeGrab', 'target->setRno(2, 0x15, 0, 1);',
                       're4_stalker_entry(0xae)', 're4_stalker_entry(0x114)'):
            self.assertIn(marker, source)
        self.assertNotIn('kind = 2;', '\n'.join(line for line in source.splitlines() if line.startswith('+')))

    def test_phone_followup_release_and_run(self):
        path = ROOT / 'port/whole/patches/0311-stalker-run-grenade-volley.patch'
        patch = path.read_text() if path.exists() else ''
        self.assertIn('MotionSetCore(pEm, &pEm->Motion, stalkerRun', patch)
        self.assertIn('pl->Motion.Seq_frame >= pl->m_Work0', patch)
        self.assertIn('pl->Motion.Seq_frame >= 2.0f', patch)
        touch = (ROOT / 'port/android-decomp/app/src/main/java/com/ast/re4decomp/CoreTouch.java').read_text()
        self.assertIn('"VOLLEY", "KNIFE GRAB"', touch)

    def test_combined_controls_and_motion(self):
        path = ROOT / 'port/whole/patches/0313-stalker-controls.patch'
        source = path.read_text() if path.exists() else ''
        for marker in ('stalkerStickFlick', '0x6d', 'stalkerKnifeChain', 'stalkerRoll', 'stalkerBurstElapsed'):
            self.assertIn(marker, source)

    def test_second_phone_fix_integration(self):
        patch = ROOT / 'port/whole/patches/0314-stalker-phone-motion.patch'
        text = patch.read_text() if patch.exists() else ''
        for marker in ('re4_stalker_entry(0x40)', 'kind == 4 ? 0x6d',
                       'stalkerMachineClip(pl, 0x7f)', 'stalkerComboRehit',
                       're4_stalker_outfit_entry'):
            self.assertIn(marker, text)

    def test_cutscene_outfit(self):
        self.assertIn('extractOutfit', (ROOT / 'port/whole/runtime/stalker_archive.h').read_text())
        runtime = (ROOT / 'port/whole/runtime/cheats.cpp').read_text()
        self.assertIn('kStalkerOutfitAddr = RE4_MEM1_CHEAT_ADDR + 0x280000u', runtime)
        self.assertIn('extractOutfit(read, length, base, kStalkerOutfitMax)', runtime)
        self.assertIn('RE4_MEM1_CHEAT_ADDR + 0x280000u);', runtime)
        # Weapon ends at +0x270000, outfit at +0x300000, character grips start at +0x300000.
        self.assertLessEqual(0x200000 + 0x70000, 0x280000)
        self.assertLessEqual(0x280000 + 0x80000, 0x300000)

    def test_tmp_raise_and_weapon_motion(self):
        patch = ROOT / 'port/whole/patches/0315-stalker-tmp-raise.patch'
        text = patch.read_text() if patch.exists() else ''
        for marker in ('stalkerTmpRaise', 'stalkerMachineClip(pl, 0x7c)', 'MotionBlendOff(pEm)', 'cutscene body active'):
            self.assertIn(marker, text)

    def test_latest_phone_followup(self):
        path = ROOT / 'port/whole/patches/0316-stalker-aim-chain-preview.patch'
        text = path.read_text() if path.exists() else ''
        for marker in ('stalkerRecovering', 'move < 4', 'EFF_PL00, 9', 'stalkerFirePose',
                       'stalkerPreview', 'mot3.move(m3r)', 'drawLaserSight(1, stalkerBurst ? 0 : 1)'):
            self.assertIn(marker, text)
        self.assertIn('stalkerKnifeChain[(move + 1) % 4]', text)
        self.assertIn('-            if (cObj12* cap = SetObj12', text)
        self.assertNotIn('+            if (cObj12* cap = SetObj12', text)

    def test_extract(self):
        with tempfile.TemporaryDirectory(dir=os.environ.get('HARNESS_SCRATCH')) as tmp:
            tmp = Path(tmp)
            (tmp / 'probe.cpp').write_text(PROBE)
            exe = tmp / 'probe'
            flags = []
            if 'PREFIX' in os.environ:
                prefix = Path(os.environ['PREFIX'])
                for include in (prefix / 'include/c++/v1', prefix / 'include/aarch64-linux-android', prefix / 'include'):
                    if include.is_dir():
                        flags += ['-isystem', str(include)]
                flags += ['-L', str(prefix / 'lib')]
            subprocess.run(['clang++', '-std=c++11', *flags, '-I', str(ROOT / 'port/whole/runtime'),
                            tmp / 'probe.cpp', '-o', exe], check=True)
            images = sorted(ROOT.parent.glob('Resident Evil 4 (USA) (Disc *)/*.iso'))
            if not images:
                self.skipTest('US discs unavailable')
            previous = None
            for image in images:
                disc = Disc(image)
                row = next(f for f in disc.files if f['path'] == 'em/em39.drs')
                raw = disc.read(row['offset'], row['size'])
                src, dst = tmp / 'source', tmp / 'output'
                src.write_bytes(raw)
                subprocess.run([exe, src, dst], check=True)
                packed = dst.read_bytes()
                self.assertEqual(packed[4:16], bytes(12))
                offsets = [int.from_bytes(packed[4*i:4*i+4], 'big') for i in range(4, 305)]
                selected = set()
                original = Drs(raw)
                for i, (lo, hi) in enumerate(zip(offsets, offsets[1:] + [len(packed)])):
                    if lo != hi:
                        selected.add(i + 4)
                        self.assertEqual(packed[lo:hi], original.entries[i][1])
                self.assertEqual(selected, {5, 6, 7, 9, 10, 11, 12, 13, 14, 15, 16, 18, 20, 21, 22, 23, 24, 25,
                                            0x3c, 0x3d, 0x3e, 0x3f, 0x40, 0x41, 0x44, 0x45, 0x6d, 0x6e, 0x6f, 0x70, 0x75, 0x76, 0x7c, 0x7d, 0x7e, 0x7f, 0x80, 0x81, 0x90, 0x92, 0x93, 0x94, 0x95, 0x97, 0x98, 0x99, 0x9a, 0x9b, 0x9c, 0xa1, 0xa2, 0xae, 0xaf, 0x114, *range(0xba, 0xc2), 0xd6})
                if previous is not None:
                    self.assertEqual(previous, packed)
                previous = packed
                for malformed in (raw[:0x460], raw[:0x410] + bytes(4) + raw[0x414:]):
                    src.write_bytes(malformed)
                    subprocess.run([exe, src, '-'], check=True)
            print(f'Validated em39 on {len(images)} US discs: {len(previous):#x} bytes')
            disc2 = Disc(next(image for image in images if 'Disc 2' in str(image)))
            row = next(f for f in disc2.files if f['path'].lower() == 'evd/r317s00.evd')
            raw = disc2.read(row['offset'], row['size'])
            src.write_bytes(raw)
            subprocess.run([exe, src, dst], check=True)
            packed = dst.read_bytes()
            self.assertEqual(int.from_bytes(packed[:4], 'big'), 8)
            count = int.from_bytes(raw[0x48:0x4c], 'big')
            table = int.from_bytes(raw[0x4c:0x50], 'big')
            records = [(raw[p:p+48].split(b'\0')[0].decode(), int.from_bytes(raw[p+48:p+52], 'big'))
                       for p in range(table, table + 64 * count, 64)]
            ends = sorted({at for _, at in records} | {len(raw)})
            offsets = [int.from_bytes(packed[16+4*i:20+4*i], 'big') for i in range(8)] + [len(packed)]
            from motion.modelbin import parse
            for i, suffix in enumerate(('1.bin', '2.bin', '4.bin', '1.tpl', '2.tpl', '4.tpl')):
                name, at = next((name, at) for name, at in records if name == 'event/model/ev3900/ev390' + suffix)
                expected = raw[at:next(end for end in ends if end > at)]
                self.assertEqual(packed[offsets[i]:offsets[i+1]], expected)
                if i < 3:
                    mesh = parse(expected)
                    mesh.check_tree()
                    self.assertTrue(all(part.attach < 127 for part in mesh.parts))
            for i, name in ((6, 'em/em39/em3900.bin'), (7, 'em/em39/em3900.tpl')):
                at = next(at for source, at in records if source == name)
                self.assertEqual(packed[offsets[i]:offsets[i+1]], raw[at:next(end for end in ends if end > at)])
            self.assertLessEqual(len(packed), 0x80000)
            src.write_bytes(raw[:0x2000])
            subprocess.run([exe, src, '-'], check=True)
            print(f'Validated first QTE outfit: {len(packed):#x} bytes, eight exact assets')


if __name__ == '__main__':
    unittest.main()
