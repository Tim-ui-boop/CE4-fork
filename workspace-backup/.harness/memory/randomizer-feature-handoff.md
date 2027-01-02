# CE4 True Randomizer — uncommitted feature handoff for next chat

> **SUPERSEDED 2026-12-09:** the merchant, briefcase, weapon-motion, and enemy-
> sound work described below has been committed and CI-verified. The current
> tip is `ed8e9501` (documentation only over code commit `ea4b3350`); read `.harness/memory.md` and
> `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md` first.
> This file is retained only as the historical record of that work.

Saved at user request before moving to a new chat. Read this plus `randomizer-handoff.md` first.
Direct execution only, **NO SUBAGENTS**. User is not a programmer, has no PC; explain plainly and do technical steps directly. Never install the APK for the user. Push to CI and let user install/playtest.

## Stable shipped baseline

Current GitHub commit is **`97c6393109860c799e5ca449fd3c280c415b8f8c`** on `true-randomizer` and `ci/true-randomizer`. CI run **46704355254** green, artifact **15517718820**, versionCode **12360**. This is Weapons OFF, Tactical Vest pricing, complete presets/snapshots/generation lock/results, honest host-HP labels.

The new merchant/briefcase/animation work below is **UNCOMMITTED and UNPUSHED**. User explicitly requires full post-implementation audit **before committing**. Do not commit partial work just to save it; it is already saved in the clone's working tree and the slow file history has exact recovery copies.

## Approved design and plan (restored after rewind)

- `CE4-fork/docs/superpowers/specs/2026-12-01-merchant-briefcase-animation-parity-design.md`
- `CE4-fork/docs/superpowers/plans/2026-12-01-merchant-briefcase-animation-parity.md`
- workspace ledger `.harness/merchant-briefcase-motion-ledger.md`

User selected: full category price + per-new-merchant weapon/case chance; exact 17-weapon briefcase selection; fire/reload **75–150% both faster and slower**, actual animations and timing synchronized. No fake PC formulas/seed parity.

## Uncompleted work current files

Tracked modified:
- `BriefcaseShuffle.java`, `MerchantShuffle.java`, `EnemyShuffle.java`, `RandomizerUi.java`, `WeaponStatsShuffle.java`
- `port/whole/runtime/randomizer_config.cpp`, `randomizer_weapons.cpp`
- `port/whole/patches/0262-true-merchant-randomizer.patch`, `0265-true-weapon-stats-and-gameplay.patch`

Untracked intended design/plan docs above. Do not stage `.harness/` analysis artifacts.

## Task 1 merchant — offline implemented and checked

Java generates absolute price modes, per-merchant schedule (`merchant_room_stock_<room>_<slot>`), 6 chance steps (1/14,1/10,1/7,1/5,1/3,1/2). Whole-stock remap preserved; protected cases/scope/vest never enter ordinary permutations. Special explicit `0xFE -> 0x37` sentinel-to-real-vest map is intentional and tested; `0x37` itself not remapped. Per-shop schedule chooses weapons or case+vest, unique IDs, at most one new item per listed room. New deals no longer emit early bonus stock. Legacy `merchant_stock_*` loader remains.

Native absolute category prices are exact 100-peseta steps; independent toggles; upgrade fixed 25k/50k; `re4_randomizer_merchant_resale()` avoids cheap-buy/high-resale exploit. Legacy percentage config works if new mode keys absent. Merchant patch 0262 applies and merchant.cpp passed native syntax check with `check_hooks.sh`.

Passing checks: `check_merchant_parity.py`, `check_reliability_native.py`, `check_reliability_ui.py`, `check_loot_options.py`, `check_true_fixes.py` (106/106 graph, 200 door seeds, 500 briefcase etc). UI compiler was fixed to `-implicit:none` so stale generated classes cannot produce false success.

Caveat: whole-stock `0xFE->0x37` maps 0xFE to 0x37 while protected-list tests now have a precise special exception, not a general protected-ID weakening. Audit this path on phone eventually.

## Task 2 briefcase — offline implemented and checked

17 PC-order weapons with correct GameCube piece_info dimensions/ammo. Default mask excludes Rocket & Chicago (PC default 15). Exact one = weapon; exact two = both, no chance; >2 random pool. Zero pool and invalid force/same-kind configs refused. Fixed-case mandatory weapons+ammo checked with current greedy/rotation fit. All 136 direct pairs fit all fixed cases in available data; do not invent an impossible pair. `validate()`/Deal.error used; `EnemyShuffle.makePlan` rejects invalid loadout before activation.

Special IDs: magnum 0x00, Handcannon 0x6A, Chicago 0x1A; Rocket no ammo. UI saves exact `pcBriefWeaponMask`, migrates old broad class mask only if new key missing. Complete presets/snapshot reflection test passes.

Passing: `check_briefcase_pools.py`, UI, loot, full deal tests. Old tests were updated only for new schedule/mask/special vest exception, not uniqueness/geometric assertions.

## Task 3 weapon motion — PARTIAL, do not call complete

Java `randReload` default true, UI/prefs/presets/snapshot/config/seed log added. Native `re4_randomizer_weapon_motion_rate(wep,lv,is_reload)` returns 75–150%, independent fire/reload salts, honors Weapons/individual OFF. `check_weapon_motion_randomizer.py` passes numeric bounds/toggles and source-presence checks.

Patch 0265 was rebuilt by `assemble_weapon_patch.py` from baseline `97c63931` plus generated source hunks. Generated helper at start of each player state dispatcher (`PlHandgunMove`, `PlMachineMove`, `PlRifleMove`, `PlShotgunMove`) sets absolute `Seq_speed` in fire/reload and sets `Mot_frame = Mot_frame_sav + rate * pG->Speed`; reset to 1 outside these states. Held `cObjWep::move` sets fire/reload rate or 1.0. Vanilla motion-frame thresholds remain unchanged (no double scaling); old rifle real-frame shot delay remains.

**Still needed before commit:**
1. Carefully audit absolute-frame helper vs MotionSetCore/motionMove/SequenceMove semantics. Do not assume hand-written version is right. Ensure each motion starts with intended speed and no stale/accumulated rates or wrong `Mot_frame_sav` behavior. Current dispatcher-hook version is mechanically generated, not proved on-device.
2. Full patch 0265 dry-run on correct fresh prepared tree. Existing ce4prepare2 tree became inconsistent during checking (older baseline / prior applied hunks), so `Reversed...` and item.cpp failures were observed. DO NOT claim full patch application green. `0265` was assembled mechanically to avoid malformed manual hunks; `git diff --check` trailing whitespace was cleaned. Validate on fresh correct tree/CI.
3. `check_hooks.sh` on motion-after and motion-before BOTH gives same pre-existing `include/math_sub.h:19:33 invalid output constraint '=f' in asm`; not proof of new-code compilation. Use project real CI/cmake target for actual compilation or solve target-specific syntax without masking new errors.
4. Add stronger source/parser tests: all four dispatcher hooks, object hook, reload randomization, OFF paths, and native C++ actual motion timing tests if feasible. Machine gun/shotgun were absent from old patch; new patch now covers them.
5. Update guide/parity docs to new category prices/chance/briefcase direct selection/motion behavior. Currently only feature design/plan written, no post-feature audit.

## Recovery/interruption warning (important)

The app has repeatedly rewound newly written Java/docs/test files on "Resume interrupted task" despite completed tool results. Check `git status` and actual contents after every resume. Restore exact versions via `file_history` + `file_restore` (with SHA when file exists), do NOT rewrite from memory or blindly repeat operations.

New merchant test had to be restored; MerchantShuffle itself had to be restored after rewind. Design/plan were restored at final save. If files are missing again, recover the latest history version matching the state below.

## Test helpers/slow work

- `.harness/analysis/check_merchant_parity.py`
- `.harness/analysis/check_briefcase_pools.py`
- `.harness/analysis/check_weapon_motion_randomizer.py`
- `.harness/analysis/generate_motion_patch.py` — creates `$HARNESS_SCRATCH/motion-before`, `motion-after`, `motion-hunks.patch` from prepared sources; deletes/recreates these scratch dirs only.
- `.harness/analysis/assemble_weapon_patch.py` — reassembles current 0265 from baseline + generated hunks. Do not rerun blindly after editing 0265; it will overwrite newer edits.

## Next steps

1. Inspect actual current files after resume, recover any rewind from history.
2. Complete and verify weapon motion implementation + full patch chain first.
3. Run whole native/UI/loot/item/key/door/enemy suite; audit every randomizer mode (enemy, merchant, briefcase, items/keys, doors, weapons/gameplay) from UI->preset/snapshot->config->native->save/revisit and labels. Resolve confirmed regressions test-first.
4. Write required `docs/superpowers/specs/2026-12-01-randomizer-modes-post-feature-audit.md`.
5. Only then full diff review, commit all intended source/doc files (not `.harness`), push both branches, watch CI, offer artifact for user playtest.

No commit/push/CI was made for this feature work. No APK installed.


## 2026-12-03 current weapon-motion follow-up (supersedes the old uncommitted status above)

Commit **3a4851b70adbcfb619ae87926faee541906ef9f5**, `Synchronize experimental weapon motion timing`, is committed and pushed without force to both `true-randomizer` and `ci/true-randomizer`. It changes only patch 0265, adds `port/tests/test_weapon_motion_sources.py`, and appends findings/phone tests to the post-feature audit. No APK was installed.

Three confirmed fixes: preserve the Striker's original 1.4x draw; select held-model speed after `moveFire`/`moveReload` initialization (the sniper resets speed itself); convert rifle recoil, aim-release, and post-shot lockout thresholds using `vanilla frames / motion rate`, with the lockout rounded up. The abandoned TMP/rifle state-machine rewrite was not restored. Experimental motion remains default OFF and honestly labelled pending real-phone testing.

The new test was observed RED on the previous prepared tree for all three defects, then GREEN. Fresh final verification passed: `whole_prepare.py`; the 3 focused source regressions; existing native motion-rate bounds/toggles and experimental opt-in checks; `check_path_case.py` (4601 paths); ARM64 Android compilation of objWep, pl_handgun, pl_machine, pl_rifle and pl_shotgun with actual whole-port flags; and `git diff --check`. GitHub Actions run **46958082427** was started for the exact commit; check its final result before calling the CI build green.

The older `.harness/analysis/check_motion_semantics.py` targets the abandoned rewrite and is not a valid current gate. The old post-feature/final-core logs also contain pre-rename/pre-case-fix Java failures and are not current verification. Current focused patch rebuild helper: `.harness/analysis/update_weapon_motion_patch.py`; focused ARM64 compiler: `.harness/analysis/compile_weapon_motion_sources.py` (accepts `RE4_WHOLE_TREE`). Do not blindly rerun the older motion patch generators over this fix.


README commit **0e05a637da98891d37eb9e7888113321d3a5395e** (`Document the True Randomizer fork [skip ci]`) is pushed to both current branches. GitHub's default branch was changed from feature/offline-randomizer to **true-randomizer**, and the default README was verified through the API. It adds a natural-language fork overview, beta/experimental distinctions, limitations, usage and CI artifact instructions while retaining the upstream documentation. Weapon-motion run **46958082427** completed successfully; artifact **15647882279**, `CubeEvil4-core-debug-apk`, 24,723,080 bytes, is the APK for commit 3a4851b7. The docs-only commit deliberately started no replacement CI build.



## 6 Dec 2026 — Experimental priority enemy sounds shipped to CI

- User approved a default-off **Experimental: Priority Enemy Sounds** option: bosses (Krauser, El Gigante, Verdugo, Mendez, Saddler), then elites, then basic Ganados/cosmetic variants. At most two **new unique sound-bank ids** per enemy-list/room; fewer when memory is tight. Shared aliases count once (castle 0x11, island 0x1d, village 0x10), so zealots+Garrador can share one enabled bank.
- Commits: 0b674d83 planner; 86d02d16 settings/generation; 93eaaad2 native guard; 0d25dc9e safe fallbacks; d5adfe5f build integration; 01663922 direct game-hook declarations. Docs tip 993dd92a (`[skip ci]`). Both `true-randomizer` and `ci/true-randomizer` match at 993dd92a.
- Java `EnemySoundPlanner` reads real DRS/DAS/BGM headers across disc1+disc2, checks MRAM (`0x10000`) and ARAM (`0x50bf00`) estimates, and writes seed-matched `randomizer/enemies/sound-plan.txt` keyed by `emleonXX + room + bank + module`. OFF preserves old ESL/no-sound bytes (hash-verified). Invalid/missing plan, invalid enemy sidecar, extra-mode list, or nonnumeric seed => current global mute. `StageSet` publishes list/room after the sidecar loads.
- Patch 0266 checks live `Snd.mram_top/mram_base_addr_bgm` and ARAM boundaries before either sound part allocates; rejection skips both records. Platform `runtime/dvd.cpp` uses a current-context API and no game-only includes. Game hooks are direct `extern "C"` declarations (two CI include-path failures fixed).
- Evidence corrected old audio notes: vanilla r100/r101/r111 MRAM budgets fit (`0xb100`/`0xcb80`/`0x9a40`), recorded randomized combinations exceed MRAM and sometimes ARAM. r100 two large banks `0x116a0`; r101 all four `0x12f60`; r111 two elites MRAM fits at `0xbf80` but ARAM `0x52ec10` exceeds `0x50bf00`. Strong budget evidence, not proof every synth crash is solved.
- Verified: all 13 current randomizer checks; real-ISO planner/OFF baseline; native parser/budget/extra-mode/stale-seed tests; multi-seed enemy/script/module guards; `whole_prepare.py`; path case (4613 paths). CI run 47708789286 green (ARM32+ARM64, APK assembly/upload), artifact 16012688653 `CubeEvil4-core-debug-apk`, 24,723,329 bytes. No APK installed by agent. Owner phone test is still required; report seed/room/options and exact audio result/crash.

## 2026-12-09 documentation and later fixes

- `f6a09f30` fixed the US retail merchant replacement bypass and made the displayed weapon firing speed follow the actual Experimental Motion rate.
- `ea4b3350` fixed stand-in enemy archive names escaping logical sound decisions; see `.harness/memory.md`.
- The current documentation entry point is `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md`.
- The reported Wesker looping-voice symptom remains unproven and requires a controlled phone retest; do not treat the archive fix as a confirmed cure.
