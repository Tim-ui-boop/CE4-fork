# True Randomizer Reliability Fixes Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the existing Weapons, merchant, preset, generation, and enemy-health controls behave exactly as their labels promise.

**Architecture:** Keep the existing launcher-generated config and native runtime hooks. Add a focused regression harness, then make targeted changes in `randomizer_weapons.cpp`, `randomizer_config.cpp`, merchant patch `0262`, and `RandomizerUi.java` without adding new randomizer systems.

**Tech Stack:** Java/Android `SharedPreferences`, C++17 native runtime, GNU patch files, Python offline verification, GitHub Actions Android build.

**Spec:** `docs/superpowers/specs/2026-12-01-randomizer-reliability-fixes-design.md`

## Global Constraints

- Work on `true-randomizer`; push the same commit to `ci/true-randomizer` for CI.
- Do not install an APK on the player's phone and do not use subagents.
- Preserve the separate enemy pool/ratio preferences when applying a PC preset.
- Do not mix new merchant, briefcase, enemy-mechanics, or door features into this repair.
- All app-facing text remains English; explain the result to the player in plain language.

## Review Focus

- Weapons OFF must also neutralize non-default knife/stack/HP values, not merely omit their keys.
- Tactical Vest must be categorized by both its stock ID `0xFE` and purchase item ID `0x37`; scope item `0x40` stays protected.
- Every field in `PcSettings`, including future nested option fields and enable switches, must survive preset copying consistently.
- A running deal must see one seed and one complete settings snapshot even if the user navigates away.
- A failed or successful deal must show its own message, never an older `seedlog.txt`.

---

### Task 1: Reproduce the native Weapons and merchant defects

**Files:**
- Create: `.harness/analysis/check_reliability_native.py`
- Modify: `port/whole/runtime/randomizer_weapons.cpp`
- Modify: `port/whole/runtime/randomizer_config.cpp`
- Modify: `port/whole/patches/0262-true-merchant-randomizer.patch`

**Interfaces:**
- Consumes: existing `re4_randomizer_config_int`, merchant price scaler, and Weapons runtime functions.
- Produces: unchanged public C function signatures; `weapons=0` is the single master gate.

- [ ] **Step 1: Write the failing native regression test.** Configure every Weapons feature ON, then set `weapons=0`; assert vanilla power, capacity, shot frame, knife damage, stack caps, and start HP. Set `merchant_price_cases=0` and assert IDs `0x7D`, `0xFE`, and `0x37` stay unscaled while weapon prices still scale and ID `0x40` remains protected by the merchant hook. Assert the patch no longer excludes `0x37` from its price hook.
- [ ] **Step 2: Run `python3 .harness/analysis/check_reliability_native.py`.** Expected: FAIL on Weapons OFF and Tactical Vest before product edits.
- [ ] **Step 3: Add the Weapons master gate.** Return the original base value from knife damage, stack cap, and start HP when `weapons=0`.
- [ ] **Step 4: Fix vest categorization.** Include `0x37` in the case/armor category and remove only the `0x37` exclusion in merchant patch `0262`; retain `0x40` protection and the existing `0xFE` handling.
- [ ] **Step 5: Re-run the focused test and `python3 .harness/analysis/test_p1_cpp.py`.** Expected: PASS.

### Task 2: Make presets complete and generation immutable

**Files:**
- Create: `.harness/analysis/check_reliability_ui.py`
- Modify: `port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyShuffle.java`
- Modify: `port/android-decomp/app/src/main/java/com/ast/re4decomp/RandomizerUi.java`

**Interfaces:**
- Consumes: `EnemyShuffle.PcSettings`, `RandomizerUi.copyPreset`, Android view controls, and the existing `dealRooms` worker.
- Produces: `PcSettings.copyFrom(PcSettings source)` for complete settings replacement and `PcSettings.snapshot()` for worker capture; no change to `dealRooms` output files.

- [ ] **Step 1: Write the failing UI regression test.** Set every `PcSettings` field and nested option to values different from PC Hard, invoke preset copying, and recursively compare all fields. Verify `snapshot()` is deeply independent. Inspect the click handler to require a generation guard, immutable local snapshot, and no automatic Seed Log replacement.
- [ ] **Step 2: Run `python3 .harness/analysis/check_reliability_ui.py`.** Expected: FAIL on the old partial `copyPreset` and mutable worker capture.
- [ ] **Step 3: Implement complete copying and snapshots in `PcSettings`.** Copy all scalar fields, all five enable switches, and every field of the merchant, briefcase, items, doors, and weapons option objects. Keep implementation explicit enough for Java 7/Android compatibility and add new fields to both methods together.
- [ ] **Step 4: Replace `RandomizerUi.copyPreset` with `pc.copyFrom(s)`.** Leave the separate enemy `options`, `options2`, and `ratios` stores untouched.
- [ ] **Step 5: Lock generation and capture immutable inputs.** Guard against a second tap; capture the seed and `pc.snapshot()` before starting the worker; disable and re-enable all relevant controls in one place, including on failure. Keep the existing deal staging/activation behavior unchanged; atomic replacement of a previous active deal is outside this repair.
- [ ] **Step 6: Re-run the focused UI test and `python3 .harness/analysis/check_ui_java.py`.** Expected: PASS.

### Task 3: Make results and enemy descriptions truthful

**Files:**
- Modify: `port/android-decomp/app/src/main/java/com/ast/re4decomp/RandomizerUi.java`
- Modify: `docs/superpowers/specs/2026-12-01-all-modes-parity-audit.md`
- Test: `.harness/analysis/check_reliability_ui.py`

**Interfaces:**
- Consumes: the current `EnemyShuffle.Result` and optional `randomizer/seedlog.txt`.
- Produces: current-result dialog text and a separate `View Seed Log` action.

- [ ] **Step 1: Extend the failing UI checks.** Require the current result text on both success and failure, a user-initiated Seed Log view, and labels containing `Host HP` for Plaga/Shield instead of implying independent mechanics.
- [ ] **Step 2: Implement result/report separation.** The generation dialog always displays `r.message` for the deal just run; a separate button reads the log and reports a missing/unreadable log plainly. Update the settings page and guide to say `Plaga Host HP` and `Shield Host HP`.
- [ ] **Step 3: Update the audit document.** Mark the Weapons/master-switch, preset, result-display, and vest defects repaired in this commit; keep real Plaga/shield mechanics and larger roadmap features open.
- [ ] **Step 4: Run both reliability harnesses and the UI compiler.** Expected: PASS.

### Task 4: Whole-change verification and CI handoff

**Files:**
- Review: all modified files and the two new design/plan documents.

**Interfaces:**
- Consumes: Tasks 1–3.
- Produces: one reviewed commit on both randomizer branches and a GitHub Actions APK artifact for the player.

- [ ] **Step 1: Run the complete offline suite:** `check_reliability_native.py`, `check_reliability_ui.py`, `check_ui_java.py`, `check_loot_options.py`, `test_p1_cpp.py`, `check_true_fixes.py`, and available patch/compilation checks.
- [ ] **Step 2: Inspect `git diff --check`, the full diff, and `git status`.** Confirm no generated analysis output or unrelated files are staged and every claimed fix has corresponding evidence.
- [ ] **Step 3: Commit the repair with a descriptive message and push `true-randomizer` plus `ci/true-randomizer`.** Do not force-push.
- [ ] **Step 4: Watch the new GitHub Actions run.** Confirm ARM32/ARM64 compilation, signing setup, APK assembly, and artifact availability; investigate any failure instead of claiming success.
- [ ] **Step 5: Hand over the exact run/artifact.** Ask the player to test Weapons OFF, case/vest pricing, preset replacement, generation errors/results, and a normal New Game; state that real Plaga/shield mechanics and larger roadmap features remain unfinished.
