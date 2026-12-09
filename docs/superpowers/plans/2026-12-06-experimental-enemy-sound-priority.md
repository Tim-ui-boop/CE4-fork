# Experimental priority enemy sounds — implementation plan

> **Completion note (2026-12-09):** this plan was implemented in December. A
> later stand-in archive mapping fix (`ea4b3350`) and its regression test are
> recorded in the spec addendum. For current status and open phone tests, see
> `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md`.

**Goal:** ship the approved default-off experiment that enables at most two new unique enemy sound
banks per room in boss > elite > basic order, only while both offline estimates and the native
runtime budget allow them.

**Architecture:** a package-private Java planner reads the imported disc's real DRS/DAS/BGM records
and writes an enemy-list/room allow/mute plan. Duplicate rooms in different story-state lists keep
independent decisions. The native file reader uses that plan instead of the global mute only when
the plan is valid and belongs to the active seed. A reviewed game-loader patch makes a final
allocation-pointer check before loading an allowed bank. Spawns and vanilla audio do not change.

**Spec:** `docs/superpowers/specs/2026-12-06-experimental-enemy-sound-priority.md`
**Execution:** native, in this session; no subagents. Build/test first, then commit and push the
reviewed result for GitHub Actions. Do not install the APK on the owner's phone.

## File map

Create:

- `port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemySoundPlanner.java` — disc sound-bank
  reader, unique-bank grouping, priority selection, and per-room plan text/diagnostics.
- `port/whole/runtime/enemy_sound.cpp` — validated seed-matched plan reader, per-room decisions, and
  overflow-safe native budget predicate.
- `port/whole/patches/0266-experimental-enemy-sounds.patch` — final guard in the enemy
  `TRANS_SND_BLK` path before either sound part is allocated.
- `.harness/analysis/check_enemy_sound_plan.py` — real-ISO Java generation regressions.
- `.harness/analysis/check_enemy_sound_native.py` — native parser/fallback/budget regressions.
- `docs/superpowers/plans/2026-12-06-experimental-enemy-sound-priority.md` — this plan.

Modify:

- `EnemyShuffle.java` — snapshot setting, final-room planner handoff, staged `sound-plan.txt`, seed
  log/config diagnostics; preserve the existing global `no-sound.txt` as the safe fallback.
- `RandomizerUi.java` — preference, default-off checkbox, preset preservation, and honest guide text.
- `port/whole/runtime/dvd.cpp` — replace only the mute decision with the plan-aware helper; retain
  the proven empty-bank rewrite.
- `port/whole/runtime/re4_runtime.h`, `port/whole/CMakeLists.txt` — declarations and runtime unit.
- `port/docs/enemy-randomizer-foundations.md`, `port/docs/r101-enemy-test-findings.md` — replace the
  incomplete enemy-only space explanation with the measured complete budgets and current guard.
- `.harness/analysis/check_enemy_java.py`, `run_all_lists.py`, `check_dealt_muted.py` — compile the
  new planner and prove option-off output/behavior remains unchanged.

## Plan format

`sound-plan.txt` is UTF-8/LF with `version 1`, `seed <decimal>`, then one row per introduced module:

```text
emleon00 r101 0x11 em1b mute
emleon00 r101 0x2c em2c allow
```

The first field identifies the active enemy list, so duplicate rooms in different story states do
not share decisions.

A valid plan covers only introduced modules. An unlisted module keeps disc/vanilla behavior. An
`allow` applies only to its exact enemy-list/room/module/bank row. The global mute list is still written for
all dealt modules and is used whenever the active marker or a valid seed-matching plan is absent.

## Task 1 — Java sound catalog and planner, test-first

1. Write `check_enemy_sound_plan.py` with fixtures read from the real US ISO. Initially fail because
   `EnemySoundPlanner.java` does not exist.
2. Implement the Java reader for outer DRS type-4 banks and inner type-1/type-2 records. Record
   `sndArg` as the bank id plus aligned MRAM/ARAM sizes. Read room/foot banks from `stX/rNNN.das` and
   the default music id/size from `bgmtbl.dat`, `bio4midi.hed`, and `bio4midi.dat`.
3. Implement deterministic planning over final room rows: resident vanilla/forced banks cost no
   introduced slot; candidates are final bank ids absent from that resident set. Rank bosses first,
   elites second, basics third, then pool order. Count unique bank ids, not ids or module names.
4. Enforce at most two introduced bank ids and both offline budgets. Emit allow/mute rows for every
   introduced module and detailed size/reason diagnostics. Never mute a vanilla/forced module.
5. Prove with focused cases:
   - r100 selects only `em1d` before `em36` in the recorded two-large-bank example;
   - r101 selects boss `em2c`, while second-priority `em1b` is muted for budget;
   - r111 selects first elite `em1b`, while `em36` is rejected by ARAM;
   - castle aliases share bank `0x11`, island aliases share `0x1d`, and all modules on an enabled
     shared bank receive the same decision without spending another slot.

Run:

```sh
python3 .harness/analysis/check_enemy_sound_plan.py
```

Commit after green: `Add per-room enemy sound priority planner`.

## Task 2 — Generation, settings, and atomic sidecars, test-first

1. Extend the Java regression runner to generate with the experiment OFF and ON. Assert OFF output
   and `no-sound.txt` are unchanged, ON output ESLs are identical to OFF, and only sound decisions
   differ. Assert at most two allowed unique banks per enemy-list/room state and no cross-list or
   cross-room allow leakage.
2. Add `PcSettings.enemySoundExperiment` (default false), include it in `copyFrom`/`snapshot`, and
   preserve its previous value explicitly around each preset button's `copyFrom` call so presets do
   not silently erase the independent experimental choice.
3. Collect final dealt-room sets after any over-budget room restoration. Run the planner on those
   final lists, not on rows later restored to disc.
4. Stage and read back `sound-plan.txt` with the enemy lists. Write the global mute fallback and the
   active marker last. Delete a stale plan when OFF while the marker is absent. Add the setting and
   per-room decisions to `config.txt`, `seedlog.txt`, and `room-debug.txt` without claiming all
   enemies are audible.
5. Add the **Experimental: Priority Enemy Sounds** checkbox, load/save `pcEnemySoundExperiment`, and
   explain “up to two unique introduced banks; fewer when memory is tight; vanilla audio stays.”

Run:

```sh
python3 .harness/analysis/check_enemy_sound_plan.py
python3 .harness/analysis/check_enemy_java.py
python3 .harness/analysis/check_dealt_muted.py
python3 .harness/analysis/check_ui_java.py
python3 .harness/analysis/check_reliability_ui.py
```

Commit after green: `Add experimental priority enemy sound setting`.

## Task 3 — Native plan reader and final loader guard, test-first

1. Write `check_enemy_sound_native.py`; initially fail because the new runtime unit/API is missing.
   Compile `enemy_sound.cpp` with small `re4_data_dir`/`re4_log` stubs, following
   `check_reliability_native.py`.
2. Implement strict plan parsing: exact tokens/ranges, matching active seed, no duplicate ambiguous
   rows, and safe global-mute fallback for absent, stale, or malformed input. A valid plan returns
   mute only for an exact introduced `mute`; an unlisted module is vanilla and is not globally
   muted. No filesystem writes or disc/save modifications.
3. Implement the budget predicate with subtraction (not addition that can overflow): aligned MRAM
   and ARAM sizes must each fit between the supplied next allocation and limit. Test exact fit,
   one-byte/32-byte overflow, MRAM-only failure, ARAM-only failure, combined failure, and unmanaged
   vanilla input.
4. In `runtime/dvd.cpp`, pass `pG->em_list_no` and `pG->room_id` plus the existing global-mute
   result through the decision helper. Keep the existing DRS type-4 to `0xFFFFFFFE` rewrite
   byte-for-byte.
5. Add patch `0266`: in `src/game/dvd.cpp` `TRANS_SND_BLK` case 8, after the existing free-slot check
   and before `SndMem.blk_mram[t]`/`Snd.mram_top` allocation, call the guard with
   `(*ph)->size`, `(*ph)[1].size`, `Snd.mram_top`, `Snd.mram_base_addr_bgm`,
   `Snd.aram_base_addr`, and `Snd.aram_base_addr_bgm`, together with the active enemy-list index
   and room. On rejection use the existing
   `*ph += 2; return;` skip path so neither part loads and no sound slot is registered. Log once per
   rejected room/bank. Unmanaged vanilla loads and experiment-OFF behavior stay unchanged.

Run:

```sh
python3 .harness/analysis/check_enemy_sound_native.py
cd .harness/clones/CE4-fork
python3 port/tools/whole_prepare.py --out "$HARNESS_SCRATCH/ce4-enemy-sound"
python3 port/tools/check_path_case.py
```

Inspect the prepared `src/game/dvd.cpp` to confirm the guard precedes both allocations and that the
full patch chain applies. Commit after green: `Guard experimental enemy sound bank loading`.

## Task 4 — Documentation and complete regression pass

1. Update the older audio notes: enemy-only ARAM arithmetic omitted room, footstep, and music banks;
   document the measured r100/r101/r111 main-memory totals and the fact that r111's two elites also
   exceed ARAM. Describe the experiment as budgeted and unproven on phone, not as a general fix.
2. Run the focused checks above plus the complete current randomizer regression set enumerated in
   `docs/superpowers/specs/2026-12-03-randomizer-modes-deep-audit.md`, including item/door/native/
   reliability checks and `port/tests/test_weapon_motion_sources.py`. Do not patch fixtures to make
   a regression pass; regenerate them with `whole_prepare.py` when stale.
3. Review the diff for one-deal snapshots, protected enemy fields, vanilla audio preservation,
   atomic activation, per-room isolation, and no edits to imported ISOs or generated trees.

Run from the workspace root as required by the drivers, and from the repo for source checks:

```sh
cd .harness/clones/CE4-fork
python3 port/tools/check_path_case.py
python3 port/tools/whole_prepare.py --out "$HARNESS_SCRATCH/ce4-enemy-sound-final"
python3 port/tests/test_weapon_motion_sources.py
```

Commit documentation and any test-only fixes separately if needed: `Document enemy sound memory budgets`.

## Task 5 — Push, CI, and handoff

1. Confirm `true-randomizer` and a clean reviewed tree. Push the final commit, mirror that exact
   commit to `ci/true-randomizer`, and push the mirror to trigger **Android core APK**.
2. Require path-case validation, ARM32/ARM64 native builds, core APK assembly, and artifact upload
   to succeed. Report the workflow run and `CubeEvil4-core-debug-apk` artifact only after success.
3. Give the owner a short phone-test matrix: the recorded r100/r101/r111 cases with the experiment
   OFF then ON, a shared-bank castle/island room, and a two-bank room. Ask for seed, room, exact
   sound result/crash, and the generated sound-plan diagnostics. Do not install the APK.

Completion means the option is implemented, offline regressions and CI are green, and the artifact
is available. It does **not** mean all randomized sounds or crash-free gameplay are proven; real
phone playtesting remains the final gate.
