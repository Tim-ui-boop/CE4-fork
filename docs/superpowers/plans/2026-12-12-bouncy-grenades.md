# Implementation Plan: Bouncy Player Grenades

**Status: approved; executing in the current `true-randomizer` working copy.** Design: [2026-12-12-bouncy-grenades-design.md](../specs/2026-12-12-bouncy-grenades-design.md).

This is one cohesive feature: launcher preference, shared runtime config, and native projectile behavior must agree for the checkbox to work both with and without a randomized deal.

## File map

- `port/tests/test_bouncy_grenades_sources.py` — focused regression for prepared game code, runtime fuse helpers, launcher/config persistence, and default-off behavior.
- `port/whole/patches/0293-bouncy-grenades.patch` — the only place to alter original-game behavior; it patches `src/game/objSubWep.cpp`. Do not edit matching `src/` or `include/` files directly.
- `port/whole/runtime/bouncy_grenades.cpp` — default-off config gate and conversion of the selected 1–10 second fuse into game frames using measured live FPS.
- `port/whole/CMakeLists.txt` — register the runtime helper in `re4_gamehooks_obj`.
- `port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyShuffle.java` — settings snapshot, persistent preference file, immediate config mirror, generated config lines, and Turn Off persistence.
- `port/android-decomp/app/src/main/java/com/ast/re4decomp/RandomizerUi.java` — default-off checkbox, fuse control, preset preservation, and Turn Off behavior.
- `README.md` — concise user-facing description and remaining phone-test caveat.

## Task 1: Native ricochet behavior and red-green regression

**Interfaces:** native runtime exports `extern "C" int re4_bouncy_grenades_enabled(void)` and `extern "C" int re4_bouncy_grenade_fuse_frames(void)`. Config keys are `bouncy_grenades` (fallback 0) and `bouncy_grenade_fuse_seconds` (clamped 1–10, fallback 5). The game patch calls these helpers; only subweapon types 0–2 are in scope.

First create `port/tests/test_bouncy_grenades_sources.py` after loading the relevant tests reference. It should prepare a temporary whole tree unless `RE4_WHOLE_TREE` is set, and group test names as `test_native_*` and `test_launcher_*` so each layer can be verified independently. Missing patch/runtime files should produce clear assertion failures rather than setup exceptions.

Native regression requirements:

- The default config value is off; the off path keeps released behavior.
- Only player types 0, 1, and 2 are affected; eggs/enemy projectiles remain unchanged.
- Enabled launch speed is 1.5×; scenario reflections retain 98%; floor contacts raise vertical speed to at least 50% of post-damping speed.
- Type 0 keeps its 45-frame fuse and traces its path through the vanilla knife hit path (`weapon_no=0x10`, flags `3`) for small contact hits.
- Types 1 and 2 receive configured fuse frames, trigger their existing effect at each ricochet without early destruction, then trigger the final effect and are destroyed at fuse expiry.
- Fuse conversion uses a measured FPS value, with safe handling of 30/60 FPS and seconds clamped to 1–10.

**RED:** Before production changes, run `python3 port/tests/test_bouncy_grenades_sources.py -k native`. Expected: assertion failures that specifically identify missing patch/runtime behavior; the patch-chain setup itself must succeed.

Then create the runtime helper, register it in `port/whole/CMakeLists.txt`, and add ordered patch `0293-bouncy-grenades.patch` for `objSubWep.cpp` only. Preserve water behavior, Egg Surprise hooks, vanilla behavior while disabled, and every non-player/egg object path. For incendiary/flash, call the existing effect on each floor/wall/ceiling contact without destroying the projectile; at timer expiry run the final effect and destroy it.

**GREEN:** Run `python3 port/tests/test_bouncy_grenades_sources.py -k native`.
**Expected:** all native tests pass against the patched output from `whole_prepare.py`.

## Task 2: Launcher setting, persistence and documentation

Add `PcSettings.bouncyGrenades` (false by default) and `PcSettings.bouncyGrenadeFuseSeconds` (5 by default), and copy them through deep snapshots. Load/save preferences as `pcBouncyGrenades` and `pcBouncyGrenadeFuseSeconds`. Preserve both values when applying PC Default/Normal/Hard presets, so a preset does not silently erase the experimental setting.

In the existing PC settings page, add a Bouncy Grenades checkbox and an accessible one-second `−/+` fuse control bounded to 1–10 seconds. Explain briefly that hand grenades use their normal fuse, while flash/incendiary effects repeat on ricochet. Every change saves preferences, writes `randomizer/bouncy_grenades.txt` (`enabled=0|1` and `fuse_seconds=1..10`), and immediately inserts/replaces both keys in `randomizer/config.txt` without dropping unrelated config entries. Generated configs must emit the same keys from the immutable `PcSettings` snapshot regardless of whether the briefcase randomizer is enabled.

On Turn Off, set the saved Bouncy toggle to false, retain the fuse seconds in preferences and the small preference file, then clear the generated config and dealt randomizer files. This makes the runtime immediately vanilla while preserving the selected fuse for later.

Add README text covering the default-off option, affected player grenades, repeat impact effects, fuse range/default, and the fact that full phone testing is still needed.

**RED/GREEN:** `python3 port/tests/test_bouncy_grenades_sources.py -k launcher` must fail before launcher changes and pass afterward. Then run the full `python3 port/tests/test_bouncy_grenades_sources.py`.
**Expected:** all regression tests pass; no preset or Turn Off path loses the stored fuse; generated config has the selected settings even with briefcase randomization off.

## Task 3: Local verification and reviewed commit

Run from the workspace root, in order:

```sh
python3 CE4-fork/port/tools/check_path_case.py
python3 CE4-fork/port/tools/whole_prepare.py --out "$HARNESS_SCRATCH/ce4-bouncy-verify"
python3 CE4-fork/port/tests/test_bouncy_grenades_sources.py
python3 CE4-fork/port/tests/test_egg_surprise_sources.py
python3 CE4-fork/port/tests/test_weapon_motion_sources.py
python3 .harness/analysis/check_ui_java.py
```

**Expected:** each command exits 0; the patch chain includes 0293; focused regressions pass; the Java UI harness compiles. Inspect the exact diff and verify no direct `src/` or `include/` edits. Commit the verified source/docs with a short factual message, then have a fresh independent reviewer review that exact commit before it is mirrored to CI. Any issue found must be fixed with a failing-first regression and the relevant checks rerun.

## Task 4: CI mirror and APK verification

Mirror the exact reviewed commit to `origin` branch `ci/true-randomizer` and wait for the Android core workflow. Verify the actual run passes path-case validation, ARM32 and ARM64 native builds, `:app:assembleCoreDebug`, and uploads `CubeEvil4-core-debug-apk`. Do not install an APK or build it on the phone. Report the real workflow run and artifact details; do not present CI/offline checks as proof of a complete phone playthrough.

**Expected:** the CI run for the mirrored commit succeeds and the named artifact is downloadable. If CI fails, diagnose the actual failure, add a regression if behavior is affected, and rerun the focused checks and workflow for the new exact commit.

## Review focus

- Disabled-mode and Egg Surprise behavior must remain unchanged.
- Incendiary/flash impact effects must not accidentally destroy the projectile before the selected fuse expires.
- The 1–10 second fuse must remain correct at both common 30 and 60 game FPS.
- Turn Off must disable the feature while retaining the selected fuse; generated configs and immediate UI changes must agree.

## Execution gate

The project owner approved this plan for inline execution in the current working copy. Follow the task order, use the failing-first regression, and record task evidence in the plan-scoped execution ledger.
