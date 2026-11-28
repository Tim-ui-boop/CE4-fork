# True Randomizer — Stage 1 Implementation Plan (Unified Hub + PC-Parity Enemies)

> **For agentic workers:** Follow TDD/verification discipline — test every piece offline before committing or pushing. Keep all existing `feature/enemy-module-guard` checks green.

**Goal:** Build the shared True Randomizer runtime contract (`config.txt` + `seedlog.txt`), upgrade the launcher into the unified True Randomizer hub with PC presets (`Default`, `Normal`, `Hard`), add PC-parity enemy settings (HP ranges, progressive stage scaling, Plaga/Helmet/Shield percentages, Safe Luis Cabin, Safe Bingo Room), and add `0260-regenerator-esl-hp.patch` so Regenerators/Iron Maidens honor dealt ESL HP.

**Branch:** `true-randomizer` (CI mirror: `ci/true-randomizer`)  
**Spec:** `docs/superpowers/specs/2026-11-29-true-randomizer-design.md`

---

## File Structure

1. **Create `port/whole/runtime/randomizer_config.cpp`** — Lightweight C/C++ parser for `<data>/randomizer/config.txt` (`key=value` lines). Exposes `re4_randomizer_config_reload()`, `re4_randomizer_config_int(key, fallback)`, and `re4_randomizer_config_str(key, buf, len)` via `port/whole/runtime/re4_runtime.h` and registers in `port/whole/CMakeLists.txt`.
2. **Create `port/whole/patches/0260-regenerator-esl-hp.patch`** — Patches `src/em36/em36.cpp` (`em36WeakSet`): while `re4_randomizer_enemy_active()` is true and `em->hp > 0`, distributes the ESL `em->hp` across active weak points (`l->hp`) so `em->hp` and `em->hp_max` honor the dealt ESL value instead of hardcoding `1000` per weak point.
3. **Modify `port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyShuffle.java`**:
   - Add `PcSettings` value object (defaults matching PC `Default` profile: `randomHp=true`, `progressiveHpPct=25`, `safeCabin=false`, `safeBingo=true`, `plagaPct=5`, `helmetPct=1`, `shieldPct=7`; presets `DEFAULT`, `NORMAL`, `HARD`).
   - Add backward-compatible overloads `deal(..., PcSettings pc)` so all existing offline harnesses (`run_all_lists.py`, `check_family_variants.py`, etc.) continue compiling and passing unchanged.
   - Implement per-member HP ranges (`[min, max]` around `pick.hp`) + progressive stage multiplier (`stage 1 -> 100%`, `stage 2 -> 100 + pct`, `stage 3 -> 100 + 2*pct`, clamped `100..60000`).
   - Implement configurable `plagaPct`, `helmetPct`, `shieldPct` (with helmet taking priority over plaga, matching PC).
   - Implement `safeCabin` (blocks Gigante `0x2B`, Regenerator `0x36`, Chainsaw/Bella in `r11c`) and `safeBingo` (blocks heavy/chainsaw spawns on `r101` entry rows).
   - Write `<data>/randomizer/config.txt` and `<data>/randomizer/seedlog.txt` on successful deal; clean `<data>/randomizer/` on `clear()`.
4. **Modify `port/android-decomp/app/src/main/java/com/ast/re4decomp/MainActivity.java` & `strings.xml`**:
   - Upgrade `randomizerSection()` into the **True Randomizer** hub: shared seed, PC Preset buttons (`Default` / `Normal` / `Hard`), 5 subsystem checkboxes (Enemies active; Merchant/Briefcase/Items/Doors shown as staged placeholders), PC Enemy rules toggles (Random HP, Progressive HP, Safe Cabin, Safe Bingo) and Plaga/Helmet/Shield % controls.
5. **Add offline test `.harness/analysis/check_true_stage1.py`** — Verifies:
   - `0260-regenerator-esl-hp.patch` applies cleanly via `whole_prepare.py`.
   - `EnemyShuffle.java` & `MainActivity.java` compile cleanly (`javac`).
   - Across multiple seeds: HP ranges vary and scale progressively from Stage 1 → Stage 2 → Stage 3; `safeCabin=true` blocks Gigante/Regenerator/Chainsaw in `r11c`; `plagaPct`/`helmetPct`/`shieldPct` respect configured rates and helmet-over-plaga priority; `config.txt` and `seedlog.txt` are written and cleaned up by `clear()`.
   - Existing offline enemy checks (`check_enemy_java.py`, `check_enemy_rooms.py`, `check_family_variants.py`, `check_cabin_attackers.py`, `check_parts_patch.py`, `check_readem_flags.py`) all remain green.

---

## Tasks

### Task 1: Shared runtime config (`randomizer_config.cpp`) & Regenerator HP patch (`0260`)
- Add `re4_randomizer_config_*` declarations to `port/whole/runtime/re4_runtime.h`.
- Implement `port/whole/runtime/randomizer_config.cpp` (safe bounded file read, max 16 KB, zero heap allocations, auto-reloads if mtime/path changes).
- Register `runtime/randomizer_config.cpp` in `port/whole/CMakeLists.txt` right next to `runtime/enemy_sidecar.cpp`.
- Inspect prepared `src/em36/em36.cpp` line numbers and create `port/whole/patches/0260-regenerator-esl-hp.patch`.
- Verify with `whole_prepare.py` that all patches apply cleanly.

### Task 2: PC-Parity Enemy Settings in `EnemyShuffle.java`
- Add `PcSettings` class + `PcSettings.presetDefault()`, `presetNormal()`, `presetHard()`.
- Add `deal(..., PcSettings pc)` overload while keeping existing `deal(...)` signature intact.
- Implement HP range roll + progressive stage multiplier, Plaga/Helmet/Shield %, `safeCabin`, `safeBingo`, and `config.txt` / `seedlog.txt` writers.
- Verify with `check_enemy_java.py` and new `check_true_stage1.py`.

### Task 3: Unified True Randomizer Hub in `MainActivity.java`
- Add string resources in `res/values/strings.xml` for True Randomizer hub, presets, subsystem toggles, and PC enemy options.
- Update `MainActivity.java` `randomizerSection()` to persist `PcSettings` in `SharedPreferences`, wire the `Default`/`Normal`/`Hard` preset buttons, and pass `PcSettings` to `EnemyShuffle.deal(...)`.
- Verify `MainActivity.java` compiles cleanly with `javac` (matching Android stubs in `check_enemy_java.py`).

### Task 4: Full Offline Verification, Commit & GitHub Actions Build
- Run the full offline gate (`check_true_stage1.py`, `check_enemy_java.py`, `check_enemy_rooms.py`, `check_family_variants.py`, `check_cabin_attackers.py`, `check_parts_patch.py`, `check_readem_flags.py`, `whole_prepare.py`).
- Commit cleanly on `true-randomizer`, mirror to `ci/true-randomizer`, push both to GitHub, and watch GitHub Actions until the APK build is green.
