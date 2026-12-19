#!/usr/bin/env python3
"""Behavior checks for the PC-inspired world-loot rules and existing safety guards."""

import os
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
RUNTIME = ROOT / "port/whole/runtime"
HARNESS = ROOT / "port/tests/pc_regular_loot_harness.cpp"


class PcRegularLoot(unittest.TestCase):
    def test_real_item_hook_obeys_pc_ticket_rules_and_preserves_protected_data(self):
        scratch = os.environ.get("HARNESS_SCRATCH")
        self.assertTrue(scratch, "HARNESS_SCRATCH must be an executable directory")
        with tempfile.TemporaryDirectory(prefix="ce4-pc-loot-", dir=scratch) as directory:
            executable = Path(directory) / "pc-loot-test"
            flags = []
            if os.environ.get("PREFIX"):
                prefix = Path(os.environ["PREFIX"])
                for include in (prefix / "include/c++/v1", prefix / "include/aarch64-linux-android",
                                prefix / "include"):
                    if include.is_dir():
                        flags += ["-isystem", str(include)]
                flags += ["-L", str(prefix / "lib")]
            compile_result = subprocess.run(
                ["clang++", "-std=c++17", "-Wall", "-Wextra", "-O2", *flags, "-I", str(RUNTIME),
                 str(HARNESS), str(RUNTIME / "randomizer_items.cpp"), "-o", str(executable)],
                text=True, capture_output=True)
            self.assertEqual(compile_result.returncode, 0, compile_result.stderr)
            randomizer = Path(directory) / 'randomizer'
            randomizer.mkdir()
            (randomizer / 'items.txt').write_text(
                'DROP 305 BC 83 1\nITA 20D 82 1D 1\nITA 20E 89 57 1\n'
                'ITA 20D 85 57 1\nITA 20E 85 57 1\nITA 20E 80 57 1\n', encoding='ascii')
            # Compile the prepared death handler and pickup creator against engine test doubles.
            tree = os.environ.get('RE4_WHOLE_TREE')
            if tree:
                def body(unit, signature):
                    source = (Path(tree) / 'src/game' / unit).read_text()
                    start = source.index(signature)
                    return source[start:source.index('\n}', start)+2]
                death_executable = Path(directory) / 'death-test'
                driver = Path(directory) / 'death.cpp'
                driver.write_text('#define main loot_main\n#include "pc_regular_loot_harness.cpp"\n#undef main\n'
                                  + (ROOT / 'port/tests/death_fixture.inc').read_text() + '\n'
                                  + body('sce_at.cpp', 'int SceAtCreateItemAt(Vec* pos,') + '\n'
                                  + body('em_sub.cpp', 'void EmSetDropItem(cEm* pEm)') + '\n')
                build = subprocess.run(['clang++', '-std=c++17', *flags, '-I', str(RUNTIME),
                                        '-I', str(HARNESS.parent), str(driver), str(RUNTIME / 'randomizer_items.cpp'),
                                        '-o', str(death_executable)], text=True, capture_output=True)
                self.assertEqual(build.returncode, 0, build.stderr)
                death = subprocess.run([str(death_executable), str(directory)], text=True, capture_output=True)
                self.assertEqual(death.returncode, 0, death.stderr)
                print(death.stdout)
                # Optional seed-1 dealRooms output, not the synthetic sidecar above.
                if os.environ.get('RE4_CARRIER_ROOT'):
                    root = Path(os.environ['RE4_CARRIER_ROOT'])
                    data = root / 'randomizer'
                    cfg = (data / 'config.txt').read_text().splitlines()
                    keys = ('items', 'items_key_items', 'items_enemy_keys', 'items_enemy_drops')
                    values = [next(line.split('=', 1)[1] for line in cfg if line.startswith(k + '='))
                              for k in keys]
                    self.assertEqual(values, ['1', '1', '1', '0'])
                    self.assertIn('DROP 305 bc 83 1', (data / 'items.txt').read_text().splitlines())
                    esl = (data / 'enemies/etc/emleon06.esl').read_bytes()
                    row = esl[0xbc * 32:0xbd * 32]
                    self.assertEqual(int.from_bytes(row[24:26], 'big'), 0x305)
                    self.assertTrue(row[0] & 1)
                    self.assertNotEqual(row[1:3], bytes([0x1e, 14]))
                    reward = next(line for line in (data / 'items.txt').read_text().splitlines()
                                  if line == 'DROP 305 bc 83 1')
                    self.assertEqual(reward.split()[3:], ['83', '1'])
                    result = subprocess.run([str(death_executable), str(root), str(row[1]), str(row[2]),
                                             *values], text=True, capture_output=True)
                    self.assertEqual(result.returncode, 0, result.stderr)
                    print('Generated carrier %02x/%02x:' % (row[1], row[2]), result.stdout)
            path = randomizer / 'items.txt'
            base = path.read_text().split('ITA 20E 85')[0]
            for mode, rows in {
                'drawer': '',
                'far': '',
                'original': 'ITA 20E 80 0F 1\nITA 20E 85 39 1\n',
                'swap': 'ITA 20E 80 39 1\nITA 20E 85 0F 1\n',
                'partial': 'ITA 20E 80 39 1\n',
                'duplicate': 'ITA 20E 80 39 1\nITA 20E 85 0F 1\nITA 20E 80 39 1\n',
            }.items():
                with self.subTest(mode=mode):
                    slot = {'drawer': '80', 'far': '8B'}.get(mode, '82')
                    path.write_text(base.replace('20D 82', '20D ' + slot) + rows, encoding='ascii')
                    result = subprocess.run([str(executable), str(directory), mode], text=True, capture_output=True)
                    self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                    print('Ashley statue reader:', mode, 'OK')

    def test_deal_snapshot_and_weighted_starting_and_merchant_ammo(self):
        scratch = os.environ.get("HARNESS_SCRATCH")
        self.assertTrue(scratch, "HARNESS_SCRATCH must be an executable directory")
        app = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
        names = ("EnemyShuffle", "EnemyRooms", "EnemySoundPlanner", "BriefcaseShuffle",
                 "MerchantShuffle", "ItemShuffle", "DoorCatalog", "DoorShuffle", "WeaponStatsShuffle")
        with tempfile.TemporaryDirectory(prefix="ce4-pc-loot-java-", dir=scratch) as directory:
            temp = Path(directory)
            log = temp / "Log.java"
            log.write_text("package android.util; public class Log { "
                           "public static int i(String a,String b){return 0;} "
                           "public static int w(String a,String b){return 0;} "
                           "public static int e(String a,String b){return 0;} "
                           "public static int e(String a,String b,Throwable c){return 0;} }\n")
            cmd = ["javac", "-d", str(temp), str(log), str(ROOT / "port/tests/PcLootSettingsHarness.java")]
            cmd += [str(app / (name + ".java")) for name in names]
            compiled = subprocess.run(cmd, text=True, capture_output=True)
            self.assertEqual(compiled.returncode, 0, compiled.stdout + compiled.stderr)
            run = subprocess.run(["java", "-cp", str(temp), "com.ast.re4decomp.PcLootSettingsHarness", str(temp)],
                                 text=True, capture_output=True)
            self.assertEqual(run.returncode, 0, run.stdout + run.stderr)


if __name__ == "__main__":
    unittest.main()
