#!/usr/bin/env python3
"""One-time migration of motion regression config fixtures to explicit opt-in."""
from pathlib import Path
p = Path('.harness/analysis/check_weapon_motion_randomizer.py')
s = p.read_text()
marker = r'\nweapons_motion_experiment=1'
for prefix in (
    r' cfg("seed=42\nweapons=0',
    r' cfg("seed=42\nweapons=1\nweapons_rand_speed=0\nweapons_rand_reload=0',
):
    assert prefix in s, prefix
    s = s.replace(prefix, prefix + marker, 1)
p.write_text(s)
print('Migrated Weapons-OFF and individual-toggle fixtures to opt in explicitly')
