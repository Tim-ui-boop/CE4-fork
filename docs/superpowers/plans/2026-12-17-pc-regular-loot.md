# PC-style regular loot for GameCube

Date: 2026-12-17
Branch: `true-randomizer`
Approved scope: full PC-style regular loot, including fixed-treasure results. PC seed-for-seed compatibility is not claimed.

## Behavior

- Add an independent **PC Loot Rules** switch in Items & Key Items Settings. It defaults off so an existing deal is not silently changed. A new deal and New Game are required.
- For ordinary world pickups and crates that the current runtime already protects and randomizes, use Build B `SelectRegularItem` (255): draw a ticket in `Next(0, 75 + 5 * pesetaRatioSlider)`, then test consumables 0–11, ammo 12–47, treasure C 45–54, treasure B 55–70, treasure A 71–74, with the documented overlap and peseta fallback.
- Use the PC 14-entry consumable pool, including duplicate healing/grenade entries. Build the ammo pool from the dealt starting guns and merchant stock. Bonus starting ammo uses `UpdateAmmoDrops` multiplicities, the chance slider, and the three-times magnum multiplier. Merchant-sold weapons add their ammo regardless of the starting-ammo bonus switch.
- Map PC item identities to the GameCube IDs used by the current disc; do not copy unknown numeric IDs. Type C maps to Spinel `0x57`, Velvet Blue `0x56`, and Emerald `0xA1`. Other fixed treasure results are limited to GameCube identities confirmed present in the item-name system and the imported disc (`Ruby 0x77`, `Red Catseye 0x5F`, `Green Catseye 0x60`, and `Yellow Catseye 0x61`). Do not invent equivalents for PC-only treasure identities. Existing Emerald floor pickups are eligible only at the individually reviewed USA-disc locations r301/0x88, r318/0x81 and r31a/0x83; Ruby, held/container treasures and other fixed-treasure locations stay vanilla. These are possible replacement results, not movement of story/cutscene-owned treasure locations.
- Use `CalculateItemAmount` (256) for the eight ammo types and peseta-style amounts. Keep the GameCube inventory engine's real unit multipliers and stack limits. Guard the PC's empty-list/zero-range edge cases rather than reproducing an exception or zero item.
- Existing yellow-herb and ammo-scale adaptations stay available but explicitly separate from the recovered PC formulas. Enemy drops retain their safe non-save pool and current percentage control; explicit key/weapon drop overrides, key placement, door generation, Ashley/extra-mode protection and script/model protections remain unchanged.
- The seed log records whether PC Loot Rules is on, the category rule, and the starting/merchant ammo pool size. This is deterministic CE4 behavior using its own seed stream, not PC RNG-stream equivalence.

## Evidence and boundaries

- Rules: `port/docs/pc-build-b-campaign-items.md`, `pc-build-b-regular-items.md`, `pc-build-b-item-pipeline.md`, and `pc-build-b-starting-case.md`.
- GameCube item behavior: `src/game/item.cpp`, `src/game/item_model.cpp`, `src/game/sce_at.cpp` and the read-only USA disc survey.
- Ordinary supplies currently enter through `runtime/randomizer_items.cpp`; protected original treasure/script locations remain excluded unless independently verified.
- Static PC instructions do not prove actual PC output, and offline tests do not prove a phone campaign. In-game pickup names, model/glow behavior and pickup amounts still require a phone test.

## Tasks

1. **Failing regression tests.** Add `port/tests/test_pc_regular_loot.py` with a small native harness around the real loot implementation. Verify ticket boundaries and overlap, empty-pool fallthrough, exact consumable counts, magnum/ordinary ammo multiplicities, merchant additions, GameCube treasure mapping, stack ranges and OFF/legacy compatibility. Add launcher source checks for the preference, snapshot, config and seed log.
2. **Native implementation.** Keep the existing pool function as the legacy path. Add a PC ticket/pool path in `port/whole/runtime/randomizer_items.cpp`, with bounded fixed arrays and explicit safe fallbacks. Call it only for ordinary world/crate supplies when `items_pc_loot=1`.
3. **Generation and settings.** Add `pcLoot` to `ItemShuffle.Options`/`Deal`, immutable snapshot copying, `RandomizerUi` load/save/UI/help, `EnemyShuffle` config generation and seed log. Snapshot merchant stock and the briefcase ammo identity/multiplicity into the same deal. Preserve OFF behavior and invalid-option fallback.
4. **Verification.** Watch the new tests fail before production edits, then pass after them. Run `test_pc_regular_loot.py`, `port/tests/test_egg_surprise_sources.py`, `port/tests/test_weapon_motion_sources.py`, `port/tools/check_path_case.py`, a fresh `whole_prepare.py`, `.harness/analysis/check_ui_java.py`, `.harness/analysis/check_reliability_ui.py`, `.harness/analysis/check_reliability_native.py`, and `.harness/analysis/check_loot_options.py`. Report unrelated pre-existing failures rather than weakening assertions.
5. **Delivery.** Review the actual diff for protected data and budget regressions, commit only this feature, push `true-randomizer`, mirror the same reviewed commit to `ci/true-randomizer`, and require ARM32/ARM64/APK/upload success. Supply the `CubeEvil4-core-debug-apk` link. Phone test with PC Loot OFF for compatibility and ON in a New Game; record seed/settings and exact treasure/ammo outcomes.
