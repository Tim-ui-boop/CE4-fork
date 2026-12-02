# Merchant, Briefcase, and Weapon-Motion Randomizer Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add PC-style merchant price/category controls and per-shop stock rolls, direct selectable briefcase weapon pools, and animation-synchronized fire/reload randomization, then audit every randomizer mode before committing.

**Architecture:** Keep launcher-generated deterministic config plus native runtime hooks. Java owns merchant schedules and briefcase pool validation; native code owns stable category/resale prices and per-state weapon motion rates. No commits occur until the final six-mode audit is complete.

**Tech Stack:** Java/Android preferences and grid-packing, C++17 native runtime, GNU patches, Python regression harnesses, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-01-merchant-briefcase-animation-parity-design.md`

## Global Constraints

- Baseline `97c6393109860c799e5ca449fd3c280c415b8f8c`; no commit before the requested audit.
- Fire/reload speed is 75–150%; only equipped fire/reload motion states change speed.
- Direct one/two briefcase selections are exact; impossible mandatory loadouts are clear errors.
- Merchant purchases/resales use the same seeded price; stock never rerolls/restocks on revisit.
- Preserve old configs where practical; all new settings join complete presets and snapshots.
- Direct execution only, no subagents, no APK installation by the agent.

## Review Focus

- Empty or incompatible briefcase pool: Task 2 tests refusal before any output activation.
- Cheap purchase versus vanilla resale exploit: Task 1 tests the randomized resale ratio.
- Purchased bonus item or app restart: Task 1 tests add-once/seed-marker source invariants.
- Fire/reload motion threshold applied twice: Task 3 tests handgun vanilla motion threshold and rifle real-frame conversion separately.
- Ada/Mafia/special weapon animation left at an incorrect rate: Task 3 checks state-scoped reset to 100%, and the final audit records required real-phone coverage.

---

### Task 1: Merchant category prices and persistent per-shop stock

**Files:**
- Modify: `MerchantShuffle.java`, `RandomizerUi.java`, `EnemyShuffle.java`
- Modify: `port/whole/runtime/randomizer_config.cpp`, `re4_runtime.h`
- Modify: `port/whole/patches/0262-true-merchant-randomizer.patch`
- Create: `.harness/analysis/check_merchant_parity.py`

**Interfaces:**
- Produces config: `merchant_weapon_price_mode`, `merchant_case_price_mode`, `merchant_item_price_mode`, `merchant_upgrade_price_mode`, `merchant_new_stock_chance`, and `merchant_room_stock_<room>_<slot>`.
- Produces native: `re4_randomizer_merchant_scale(base_price,item_id,salt)` with absolute category prices for salt 1/2 and `re4_randomizer_merchant_resale(base_resale,item_id,base_purchase)` for the matching resale ratio.
- Keeps legacy `merchant_stock_*`, whole-stock `merchant_rep_*`, and early/full-shop behavior readable.

- [ ] **Step 1: Write the failing merchant harness.** Assert all category bands/toggles, fixed upgrade 25k/50k tiers, deterministic values, matching resale, six chance denominators, at most one scheduled addition per listed merchant, no duplicate IDs per room, and complete preset/snapshot fields. Require source hooks for resale and add-once schedule loading.
- [ ] **Step 2: Run `python3 .harness/analysis/check_merchant_parity.py`.** Expected: FAIL on old percentage config and missing schedule/resale support.
- [ ] **Step 3: Implement Java options, per-room schedule, UI labels, preferences, presets, and snapshots.** Use one roll per listed merchant and one unused weapon/case on success; do not emit early bonus stock in new deals.
- [ ] **Step 4: Implement native absolute prices/resale and patch purchase, resale, and schedule paths.** Preserve key/scope protections and merchant saved-stock rules.
- [ ] **Step 5: Re-run the focused harness, native reliability test, UI compiler, loot checks, and patch dry-run.** Expected: PASS; do not commit.

### Task 2: Briefcase direct selection and validated 17-weapon pools

**Files:**
- Modify: `BriefcaseShuffle.java`, `RandomizerUi.java`, `EnemyShuffle.java`
- Modify: `port/whole/patches/0261-true-briefcase-loadout.patch` only if runtime validation requires it
- Create: `.harness/analysis/check_briefcase_pools.py`

**Interfaces:**
- Produces `BriefcaseShuffle.Options.weaponMask` (17 bits), `BriefcaseShuffle.validate(Options):String`, and `Deal.error`.
- `EnemyShuffle.makePlan` rejects a non-null validation error before writing or activating files.

- [ ] **Step 1: Write the failing pool harness.** Cover all 17 weapons, exact one/two selection, zero selection, force-handgun and same-kind validation, direct-pair case failures, mandatory ammo (including IDs `0x00`, `0x6A`, `0x1A`), no rocket ammo, grid fits, determinism, and complete preset/snapshot copying.
- [ ] **Step 2: Run `python3 .harness/analysis/check_briefcase_pools.py`.** Expected: FAIL on the old 14-weapon/six-class pool and absent validation.
- [ ] **Step 3: Implement the ordered 17-weapon UI mask and generation.** Direct pairs ignore chance; random pairs accept only grid-valid mandatory loadouts; optional extras remain best-effort and logged.
- [ ] **Step 4: Wire validation before the deal and persist/copy every new field.** Update guide and seed log with direct/random selection and any rejected combination.
- [ ] **Step 5: Re-run focused pool/UI/loot/full-deal tests.** Expected: PASS; do not commit.

### Task 3: Animation-matched fire and reload randomization

**Files:**
- Modify: `WeaponStatsShuffle.java`, `RandomizerUi.java`, `EnemyShuffle.java`
- Modify: `port/whole/runtime/randomizer_weapons.cpp`, `re4_runtime.h`
- Modify: `port/whole/patches/0265-true-weapon-stats-and-gameplay.patch`
- Create: `.harness/analysis/check_weapon_motion_randomizer.py`

**Interfaces:**
- Produces config `weapons_rand_reload=0|1` and seed-log fire/reload percentages.
- Produces native `float re4_randomizer_weapon_motion_rate(int wep_no,int lv,int is_reload)` and retains `re4_randomizer_weapon_shot_frame` for real-frame counters only.

- [ ] **Step 1: Write the failing motion harness.** Assert 75–150% bounds/determinism, master/individual toggles, separate fire/reload rolls, `base/rate` real frames with four-frame clamp, handgun vanilla motion threshold, and player/object state hooks for handgun, machine gun, rifle, shotgun, and `cObjWep`.
- [ ] **Step 2: Run `python3 .harness/analysis/check_weapon_motion_randomizer.py`.** Expected: FAIL on missing reload and motion-rate hooks.
- [ ] **Step 3: Implement seeded rates and UI/preset/snapshot/log support.** Default new deals to the approved random reload setting while keeping the master switch authoritative.
- [ ] **Step 4: Patch absolute per-state motion rates.** Cover all four player families and held objects; keep non-fire/reload states at 1.0 and avoid cumulative scaling or double-shortened handgun thresholds.
- [ ] **Step 5: Re-run focused/native/UI tests and patch dry-run.** Expected: PASS; do not commit.

### Task 4: Integrated generation and documentation

**Files:**
- Modify: affected seed-log/guide/audit/design documentation and any integration defects found.

**Interfaces:**
- Consumes: Tasks 1–3.
- Produces: one current config/seed log with all new settings and honest labels.

- [ ] **Step 1: Add integrated assertions for new config keys, preset round-trips, independent snapshots, and complete generation.** Watch any new regression test fail before fixing it.
- [ ] **Step 2: Run all existing Java/native/loot/item/key/door/enemy checks and patch dry-runs.** Investigate failures by root cause; do not bypass them.
- [ ] **Step 3: Update documentation to distinguish verified mappings, Android adaptations, and phone-only animation/stock checks.**

### Task 5: Mandatory post-implementation six-mode audit, then commit and CI

**Files:**
- Create: `docs/superpowers/specs/2026-12-01-randomizer-modes-post-feature-audit.md`

**Interfaces:**
- Consumes: all uncommitted Tasks 1–4 changes.
- Produces: audit evidence and, only if no blocking regression remains, one reviewed commit and CI artifact.

- [ ] **Step 1: Audit enemies, merchant, briefcase, items/keys, doors, and weapons/gameplay through UI preferences → complete presets/snapshots → config → native consumer → save/revisit behavior → truthful labels.** Check interactions among new stock, key placement, door deals, and starting inventory.
- [ ] **Step 2: Resolve every confirmed new blocking regression test-first; record older unfinished Plaga/shield, independent-enemy-toggle, and PC-door-path work separately.** Do not commit before this audit exists and blockers are closed.
- [ ] **Step 3: Re-run the full verification suite, inspect the complete diff and `git diff --check`, then commit all intended files.** No generated analysis output or unrelated files.
- [ ] **Step 4: Push `true-randomizer` and `ci/true-randomizer` without force; watch GitHub Actions and verify ARM32/ARM64, signing setup, APK assembly, and artifact upload.** Hand the exact build to the player with a focused phone-test list.
