# CE4 True Randomizer — state and next steps

Last verified: 2026-12-09
Current code commit: `ea4b3350` on `true-randomizer` and `ci/true-randomizer`
Current green CI: [run 48355326004](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/48355326004)
Current artifact: `CubeEvil4-core-debug-apk` 16309343383 (24,723,686 bytes)

This is the entry point for a new chat. Read it before older specs, plans, or
workspace handoffs. Older documents describe how a feature was designed or what
was true when they were written; they are not automatically the current state.

## How to use the project

- The user is not a programmer and has no PC. Explain results plainly, do the
  technical work directly, and never install an APK for them.
- Work only in `CE4-fork` (top-level checkout, moved there 2026-12-10; the old
  `.harness/clones/CE4-fork` location is retired). `true-randomizer` is the working
  branch; mirror the exact reviewed commit to `ci/true-randomizer` to trigger
  the normal `Android core APK` build.
- The randomizer deal is written before play into the app-private file tree.
  It does not modify the imported discs or saves. A rejected deal must preserve
  the previous valid configuration.
- US `G4BE08` data is the primary target. This fork is inspired by the PC tool
  but is not seed-for-seed compatible with it.
- Offline checks do not prove a complete phone playthrough. Always report the
  seed, options, room, new-game/save state, and exact symptom for a phone bug.

## What is implemented

- **Enemies:** offline dealt story enemy lists, pool/ratio choices, HP and
  stage scaling, safe-event rules, appearance extras, and honest host-HP
  multiplier labels for the Plaga/Shield settings. There is still no fully
  independent enemy master switch, and Plaga/Shield are not true PC mechanics.
- **Enemy sound:** by default, banks for introduced enemies are skipped;
  vanilla enemies, room sounds, and music remain. The optional
  **Experimental: Priority Enemy Sounds** plan can enable up to two new unique
  banks per enemy-list/room in boss > elite > basic order, only when offline
  MRAM/ARAM estimates and the live loader guard both allow them. Invalid,
  missing, stale, or mismatched plans fall back to the global mute.
- **Merchant:** category prices are independently randomized, stock can be
  replaced as an explicit option, a separate chance can add a weapon/case at a
  newly reached merchant, and Full Shop/Early Tune-Ups are available. Retail
  shelves use `stockDataAddRetail`; replacement is applied once on ingestion,
  preserved on revisits/loads, and disabled when Merchant is off. Bonus items
  generated for a room are not remapped again.
- **Briefcase:** starting case/loadout generation, checked packing, individual
  weapon selection for up to two direct weapons, the 17-weapon pool, Force
  Handgun, Prevent Same Kind, and matching ammunition rules. When **Egg Surprise**
  (default OFF) is on, the deal also adds ten separate 1×1 white-egg slots on top
  of the normal heal/grenade extras (egg entries may exceed the usual 16-entry list;
  the native reader cap is 25 and the game's slot array is far larger). Eggs that
  cannot fit alongside the chosen weapons are simply not dealt; the mandatory
  weapons/ammo/heal/grenade deal is never disturbed.
- **Egg Surprise (experimental, patch 0291):** default OFF, white eggs only. A
  thrown white egg that breaks on the ground rolls 40% enemies / 40% loot / 20% lit
  dynamite: 1–3 enemies hatch at the
  splat spot (facing the player), one short-lived loot drop (gone in ~3 seconds
  if unpicked) appears there, or a lit
  dynamite drops a little way in front of the player (~1–2 second randomized fuse,
  9000-unit blast vs a Ganado dynamite's
  5000, so fleeing is not a safe answer). While it is on, eggs and grenades also
  throw twice as fast (wep19 motion at double speed). Enemy
  choice is loaded-first (the room's own not-live enemy-list entries for the
  current stage/room, revived through the room-script respawn path, excluding
  partner/parasite back-spawns, Ashley, stand-in
  player archives 0x2E–0x31, scripted/object kinds, and the egg-layer bird 0x24);
  only an enemy-free room pulls a fresh type, and at most one fresh module per egg
  (only four enemy modules load at once). The fresh pool includes Krauser human
  (0x39 types 0/1), Krauser mutated (0x39 type 2), and Verdugo (0x2C) alongside
  basic families and elites. A hatch that places nothing falls back to loot, so an
  egg never fizzles. Gold/brown eggs and eaten eggs never hatch; never during
  Ashley's segment or extra modes.
- **Items, doors, and drops:** world/key-item placement, enemy drops, crate
  snakes, ammo/peseta adjustments, and the conservative verified two-way door
  permutation. The modelled door graph is not proof of exact geometry, script
  jumps, Ashley segments, or full-game solvability.
- **Weapons:** firepower and capacity upgrade randomizers, knife multiplier,
  ammo/grenade stack rules, and starting HP options. The displayed firing
  speed now follows the actual experimental motion rate.
- **Weapon motion:** **Experimental: animation speed** is default OFF. Fire
  and reload animation randomization requires that master switch, regeneration,
  and a new game. When it is on, each sub-option rolls 75–150% independently.
- **Manual melee:** optional Strike/Grapple actions are implemented for the
  supported characters and enemy families. The user confirmed all character
  melees, including elites, on the phone. Do not rewrite this working system.

## Critical current findings

### 1. Stand-in enemy archives and sound decisions

When Leon is replaced by Ada, HUNK, Krauser, or Wesker, `readEmData` loads
different files for several logical enemies:

| Logical enemy | Ada | HUNK/Wesker | Krauser |
|---|---|---|---|
| `em16` | `em46` | `em56` | `em66` |
| `em1c` | `em4c` | `em5c` | `em6c` |
| `em1d` | `em4d` | `em5d` | `em6d` |
| `em1f` | `em4f` | `em5f` | `em6f` |
| `em20` | `em50` | `em60` | `em70` |

The physical Leon and stand-in files have identical appended sound banks on
the checked US disc. The randomizer plans and mute list use logical names, so
`re4_randomizer_enemy_sound_module` now maps these physical filenames before
the global mute, per-room allow/mute decision, and live budget guard are
applied. Regression coverage is
`port/tests/test_enemy_sound_archives.py`.

### 2. Reported Wesker audio loop

During seed `284203`, the user heard constant high-pitched looping Ganado
voices while using the Wesker character cheat. Two longer Leon runs appeared
not to have the symptom, but there has been no controlled same-room Leon/
Wesker comparison.

The available logcat showed no crash and no black-screen hang. It did show
Wesker active, several enemy-bank skips, three illegal room-SE requests, and
audio clipping/underrun activity. The priority-sound setting for that run was
not recorded.

The stand-in archive bypass above is a verified defect and a plausible
contributor, but it is **not yet proven to be the cause of the audible loop**.
Do not claim the loop is fixed until it is tested on the phone. If it persists,
capture the seed, all sound options, room/player, enemy types, and whether the
sound starts immediately, after melee, after damage, or only with particular
enemies.

### 3. Retail merchant stock

The retail loader previously bypassed pin 0262's replacement map, leaving US
retail shelves vanilla even when replacement was enabled. Patch 0262 now
maps incoming retail entries through `merchantReplacementId`, preserves the
European Professional Tactical Vest exclusion, and does not remap generated
bonus items. Saved shelves are intentionally not remapped after generation;
stock behaviour should be tested from a New Game.

### 4. Weapon speed display

`WeaponId2ShotFrame` feeds the item/shop display. It previously used an
independent firing-frame roll, so the displayed value could change while the
real animation remained vanilla with Experimental Motion off. It now divides
by the same motion rate used by gameplay and returns the vanilla frame when
the experiment or fire-speed option is off. The seed log also only reports
fire/reload speed as active when Experimental Motion and the sub-option are
both enabled.

## Verification status

At commit `ea4b3350`, these actually passed:

- `python3 port/tools/check_path_case.py`
- Full `port/tools/whole_prepare.py` patch chain
- The established 13-check randomizer regression set
- The new stand-in archive regression
- Focused experimental enemy-sound planner, native parser/budget, and OFF
  hash-baseline checks
- GitHub Actions run `48355326004`: path cases, ARM32 and ARM64 native builds,
  APK assembly, and artifact upload

Earlier merchant-save failures in the local audit were caused by a stale or
incorrect prepared fixture. The same audit passed when supplied with the fresh
`whole_prepare` tree. Do not patch fixtures to make them agree; regenerate
them from the current source.

No APK was installed by the agent. Phone testing remains required for the
merchant changes, weapon motion/display changes, stand-in sound fix, the
reported audio loop, and **Egg Surprise** (both the hatch and the loot half).

## Immediate next steps

1. Test the current artifact on the phone with a **New Game**:
   - the merchant retail shelf replacement and revisit/save behaviour;
   - weapon firing/reload display and actual animation with Experimental
     Motion both OFF and ON;
   - seed `284203` with Wesker and the exact options used in the report;
   - **Egg Surprise**: 10 white eggs in the case; thrown-egg hatches/loot in an
     enemy room, in an empty room (fresh pulls incl. Krauser/Verdugo), and with
     the switch OFF (vanilla eggs).
2. If the loop remains, reproduce it in one room, switch the same save/room
   between Leon and Wesker if possible, note whether it starts at room entry
   or after a specific enemy action, and capture fresh logcat without first
   generating a new seed.
3. Continue broader phone playtesting: priority enemy sounds ON/OFF in the
   recorded r100/r101/r111 cases, merchant save/revisit behaviour, drops,
   briefcase edge cases, and full randomized runs.
4. Keep this document, the `2026-12-03-randomizer-modes-deep-audit` addendum,
   the experimental enemy-sound spec, and the foundations guide aligned when
   their behaviour changes. Treat dated plans and room-test logs as history.

## Important limitations still open

- A complete randomized game has not yet been proven playable on a phone.
- Experimental enemy sounds have not yet received sufficient phone testing.
- Door checks are graph checks, not proof of physical portal placement,
  scripted jumps, Ashley segments, battle balance, or full progression.
- There is no independent enemy master toggle yet.
- Plaga and Shield options are host-HP multipliers, not true Plaga emergence
  or shield-resistance mechanics.
- PC seed-for-seed parity and hidden PC formulas are not claimed.
- Extra modes and non-US discs are not equally verified.
