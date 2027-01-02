#!/usr/bin/env python3
"""RED/GREEN gate for opt-in, explicitly experimental weapon-motion settings."""
from pathlib import Path
import os
import subprocess

repo = Path('CE4-fork')
java = repo / 'port/android-decomp/app/src/main/java/com/ast/re4decomp'
ui = (java / 'RandomizerUi.java').read_text()
options = (java / 'WeaponStatsShuffle.java').read_text()
settings = (java / 'EnemyShuffle.java').read_text()
rt = (repo / 'port/whole/runtime/randomizer_weapons.cpp').read_text()
patch = (repo / 'port/whole/patches/0288-true-weapon-stats-and-gameplay.patch').read_text()
failures = []

def expect(ok, message):
    if not ok:
        print('[RED]', message)
        failures.append(message)
    else:
        print('[OK]', message)

for text, name in ((options, 'WeaponStatsShuffle'), (ui, 'RandomizerUi'), (settings, 'EnemyShuffle')):
    expect('motionExperiment' in text, name + ' has the experimental switch')
expect('boolean motionExperiment = false;' in options, 'Experimental motion is OFF by default')
expect('d.motionExperiment = o.motionExperiment;' in options, 'Generated deal preserves the experimental opt-in')
expect('d.randSpeed = o.randSpeed;' in options, 'Fire-rate roll preserves its independent setting')
expect('d.randReload = o.randReload;' in options, 'Reload roll preserves its independent setting')
expect('weapons_motion_experiment=' in options, 'Generated config records the independent opt-in')
expect('weapons_motion_experiment' in rt, 'Native motion-rate consumer gates the independent opt-in')
expect('Randomize Fire Rate (base + tune-ups)' in ui, 'Launcher exposes the independent fire-rate setting')
expect('Randomize Reload Speed (base + tune-ups)' in ui, 'Launcher exposes the independent reload setting')
expect('need phone testing' in ui, 'Launcher warns that fire/reload timing needs phone testing')
expect('shot timing' in ui or 'needs phone testing' in ui, 'Launcher honestly names timing/phone-test limitation')

# Minimal real runtime function test; unrelated baseline shot timer is preserved.
driver = r'''
#include "re4_runtime.h"
#include <math.h>
#include <stdio.h>
#include <string.h>
static char d[512];
extern "C" const char* re4_data_dir(void) { return d; }
extern "C" void re4_log(const char*, ...) {}
extern "C" float re4_randomizer_weapon_motion_rate(int,int,int);
static void cfg(const char *s) {
  char p[512]; snprintf(p, sizeof(p), "%s/randomizer/config.txt", d);
  FILE *f = fopen(p, "wb"); fwrite(s, 1, strlen(s), f); fclose(f);
  re4_randomizer_config_reload();
}
int main(int argc, char **argv) {
  (void)argc; snprintf(d, sizeof(d), "%s", argv[1]);
  cfg("seed=42\nweapons=1\nweapons_rand_speed=1\nweapons_rand_reload=1\nweapons_motion_experiment=0\n");
  if (fabsf(re4_randomizer_weapon_motion_rate(0x23,0,0)-1.0f) > 0.001f) return 1;
  if (fabsf(re4_randomizer_weapon_motion_rate(0x23,0,1)-1.0f) > 0.001f) return 1;
  cfg("seed=42\nweapons=1\nweapons_rand_speed=1\nweapons_rand_reload=1\nweapons_motion_experiment=1\n");
  float a = re4_randomizer_weapon_motion_rate(0x23,0,0);
  printf("opt-in fire=%f\\n", a);
  if (a < 0.75f || a > 1.50f || fabsf(a-1.0f) < 0.001f) return 1;
  cfg("seed=42\nweapons=0\nweapons_rand_speed=1\nweapons_rand_reload=1\nweapons_motion_experiment=1\n");
  if (fabsf(re4_randomizer_weapon_motion_rate(0x23,0,0)-1.0f) > 0.001f) return 1;
  puts("[OK] Experimental motion defaults off, deliberate opt-in works, master OFF wins");
  return 0;
}
'''
scratch = Path(os.environ['HARNESS_SCRATCH']) / 'experimental_motion'
scratch.mkdir(parents=True, exist_ok=True)
(scratch / 'randomizer').mkdir(exist_ok=True)
(scratch / 'driver.cpp').write_text(driver)
prefix = os.environ.get('PREFIX', '')
incs = []
for sub in [('include','aarch64-linux-android'), ('include',)]:
    p = Path(prefix, *sub)
    if p.exists(): incs += ['-isystem', str(p)]
libs = ['-L', str(Path(prefix, 'lib'))] if Path(prefix, 'lib').exists() else []
result = subprocess.run(['clang++','-std=c++17','-Wall','-Wextra','-Werror'] + incs + libs + [
    '-I', str(repo/'port/whole/runtime'), str(scratch/'driver.cpp'),
    str(repo/'port/whole/runtime/randomizer_config.cpp'), str(repo/'port/whole/runtime/randomizer_weapons.cpp'),
    '-lm','-o',str(scratch/'native')])
expect(result.returncode == 0, 'Native opt-in test compiles')
if result.returncode == 0:
    expect(subprocess.run([str(scratch/'native'),str(scratch)]).returncode == 0, 'Native gate behaves exactly as opted in')
if failures:
    raise SystemExit(1)
print('ALL EXPERIMENTAL MOTION CHECKS PASSED')
