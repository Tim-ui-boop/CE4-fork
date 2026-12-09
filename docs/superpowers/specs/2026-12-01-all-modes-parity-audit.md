# All Randomizer Modes — Audit and PC-Parity Roadmap

Date: 2026-12-01
Branch audited: `true-randomizer` at `6a847eae` (CI run `46536077608`)
Scope: enemies, merchant, briefcase, items/key items, doors, weapons & gameplay

> **Historical audit (2026-12-09 pointer):** this December 2026 parity audit
> is retained for its source findings. Current shipped behaviour and the
> later retail-stock, weapon-display, and stand-in-audio corrections are in
> `2026-12-09-current-state-and-next-steps.md`.

This document records what was **verified in source**, what is an **inference**, and what
remains **unknown**. It exists because two earlier claims were wrong and are corrected here.

---

## 0. Corrections to earlier documentation

1. **"Merchant stock is rebuilt every room."** False.
   `merchantReleaseData()` (`port/whole/patches/0187-retail-merchant-balance.patch:387`)
   restores **price and tune-price tables only**. Stock lives in the persistent
   `MERCHANT_DATA` and is written back by `Merchant::save()` (`src/game/merchant.cpp:1140`)
   after each shop session. Consequences are in §2.
2. **"Loot, briefcase and merchant settings cannot softlock."** Too strong. Quantity
   settings are low risk; **key-item placement, persistent shop state and runtime drop
   wiring are not**. This document grades each item individually.

---

## 1. Method and limits

- PC settings and labels come from `Rnd_April_11_B/RE4_PC_Randomizer/Profiles/PC/*` and
  `Localization/en_US.txt`. Those give the **controls**, not the generator formulas.
- `RE4RND_v2.exe` is .NET NativeAOT: method bodies are native machine code, so exact
  formulas remain **unrecovered** (`port/docs/pc-randomizer-decompile-findings.md`).
- Therefore: settings can be matched; **seed-for-seed PC equivalence is not claimed**.
- The 169-key/52-preference comparison is **not** a parity percentage. Many PC keys are
  presentation state; many Android preferences encode whole pools.

---

## 2. Merchant — defects and gaps

### Verified defects in `6a847eae`

- **Repeated remapping.** `merchantRemapStock()` runs on every `MerchantApplyRandomizerConfig`
  and rewrites persistent stock ids. Because the mapping is a permutation *inside a pool*,
  the transformed values are themselves valid keys, so a later room entry maps them again
  (A→B becomes B→C). Purchased/saved stock drifts between visits.
- **Lost bonus stock.** `MerchantShuffle.appendConfig()` stopped emitting
  `merchant_stock_*`/`merchant_stock_num_*`, so the generated bonus items are printed in the
  seed log but never reach the engine.
- **Duplicate risk on later tables.** Vanilla stock tables are appended when a room is first
  passed; a newly appended table can add an id already produced by the remap.

### Parity gaps
- Replacement covers selected weapons and five supplies, not every shelf category.
- PC separates price ranges for weapons / cases / herbs-grenades-scopes; the port uses one
  buy range and one tune range.
- PC `newWeaponChanceTrackBar` is a chance of new weapon or case stock, not a fixed count.
- PC `randomizeMerchantStock` is documented as New Game only; the port does not enforce that.

---

## 3. Enemies — defects and gaps

### Verified mismatches
- **Plaga HP is the wrong mechanic.** `extraHpScale()` multiplies the *host enemy's* HP.
  PC `setPlagaCheckBox` scales the health of the plaga that emerges after a critical hit.
  Note the PC tooltip itself says enemies that spawn with an active plaga use base HP.
- **Shield "HP" is the wrong mechanic.** PC `shieldResCheckBox` changes the wooden shield's
  resistance to pistols/TMP; the port scales the carrier's HP instead.
- **Safe Bingo** filters candidate ids; PC describes relocating enemies near the exit door,
  for both day and night versions of the room.
- **HP range** is one global Low/Normal/High selector; PC exposes per-enemy min/max values.
- **Amount vs ratio** are different controls in PC; the port has one ratio word per member.

### Existing strengths to preserve
Script-owned rows, module budgets, parts limits, family casting, safe-room rules and the
post-deal verifier are real and must not be regressed while fixing the two mechanic errors.

---

## 4. Briefcase — defects and gaps

- Magnum ammunition is item id `0x00`; `appendConfig()` only writes ammo when `> 0`, and the
  patch rejects `id <= 0`, so the primary/secondary magnum magazine can be absent in game.
  `defaultAmmoDropCount` also has no `0x00` case but returns 5 by default (accidentally right).
- Weapon pool selects **classes**, not individual weapons (PC has a 17-entry weapon list).
- Player-supplied pools are not validated; conflicts silently fall back to "all weapons".
- `forceHandgun` can select a handgun outside the player's chosen pool (fallback indexes
  `WEAPONS[0..4]` directly).
- `startingWeaponsChanceTrackBar` semantics (chance vs count of starters) are inferred, not
  proven. Documented honestly rather than presented as PC parity.
- The **grenade/healing ratio is not a briefcase option in PC**. In PC it belongs to
  merchant stock generation. The port's spare-slot fill is an adaptation and is now
  labelled as such.

---

## 5. Items, keys and drops — defects and gaps

### Verified defects
- **Key-on-enemy placement uses original disc enemies.** `ItemShuffle.scanLiveByRoom()` reads
  the imported disc, but the enemies actually spawned are the dealt lists. A key can be
  assigned to an ESL row whose final id/type is excluded at runtime by
  `enemyDropAllowed()`, losing the key.
- **Vanilla magnum ammo drops are discarded.** Patch 0263's call site tests
  `drop_id != 0`, but `0x00` is a valid item id.
- **Shown percentages overstate reality.** When the sidecar declines a roll, the engine
  falls back to its vanilla drop table, so `items_enemy_drop_pct` is not the final rate.
- Yellow-herb "amount" was planned as a per-pickup stack. PC strings instead speak of
  **available placement entries** for a selected amount, i.e. a number of placements.
  No verified free-slot database exists yet for a hard quota, so any implementation must
  say which of the two it provides.

### Missing PC settings
Per-ammo maximum drop amounts (8: handgun, shotgun, TMP, rifle, magnum, mine darts,
Chicago Typewriter, Handcannon), maximum pesetas per drop, yellow-herb amount, and an
adjustable starting-ammo drop chance (`ammoBonusChanceTrackBar`, currently fixed at 35%).

---

## 6. Doors — status

The current mode is a **nine-room degree-preserving permutation**, proven isomorphic on the
door catalogue only. It is not the PC generator (main-path length, branch count, extra loops,
room inclusion list, separate door seed, Assignment Leon).

The proof does **not** cover internal one-way geometry, locks and key consumption,
Ashley-dependent traversal, scripted room jumps, chapter state or arrival safety, so
"zero softlocks possible" is not an accurate claim. Expansion requires a progression model,
not more sliders.

---

## 7. Presets and hub

- `copyPreset()` copies a subset of settings and leaves enemy pool bits, appearance ratios,
  per-subsystem options and weapon thresholds untouched, so "PC Hard" after custom edits is
  a blend, not the PC preset.
- No independent enemy toggle; generation always runs the enemy dealer.
- No immutable settings snapshot, so editing while a deal runs can mix settings.
- No settings export/import, unlike the PC `Settings.cfg` workflow.

---

## 8. Update roadmap (agreed direction)

| Phase | Content | Proof required |
|---|---|---|
| **1. Reliability (this change)** | One-time merchant stock transform; restore bonus stock; dealt-list key validation; valid item id `0x00`; honest labels | Revisit/purchase/save simulation, key placement against dealt lists, magnum-only start |
| **2. Shared settings** | Validated snapshot, independent toggles, complete presets, export/import, generation lock | Preset round-trips, each mode alone, failed deal keeps prior state |
| **3. Items & drops (this change)** | Ammo maxima, peseta maximum, yellow-herb frequency, starting-ammo chance, explicit fallback | Quantities generated vs applied, exclusions, reload persistence |
| **4. Merchant parity** | Category price ranges, weapon/case chance, New-Game rule | First shop, later shops, revisits, retail variants |
| **5. Briefcase & weapons** | Individual weapon list, validated pools, Chicago Typewriter, separate toggles | Inserted inventory, magazines, damage/capacity vs shop display |
| **6. Enemies** | Correct Plaga/shield hooks, per-type HP/amount/chance | Script rows untouched, budget checks, room playtests |
| **7. Doors** | Separate PC-style path generator with progression model | Forward progression, arrival, save/reload, cross-disc |

Each PC setting must be labelled **supported**, **GameCube-adapted**, **missing**,
**unsupported (asset absent)** or **not yet understood**.

---

## 9. Reliability repair follow-up (after `41d98e36`)

The focused repair design is `2026-12-01-randomizer-reliability-fixes-design.md`. Source-level
repairs below do not replace CI compilation or an on-phone playtest:

- **Weapons master switch:** `weapons=0` now also returns vanilla knife damage, stack caps,
  and Leon/Ashley starting HP. Firepower/capacity/firing speed already honored this gate.
- **Tactical Vest prices:** the case/armor category recognizes both shop-stock ID `0xFE` and
  purchase item ID `0x37`; the merchant price hook no longer excludes `0x37`. Scope ID `0x40`
  remains protected.
- **Complete presets:** `PcSettings.copyFrom` copies every master switch and nested option,
  including a cloned ammo-maxima array. Separate enemy pool/ratio preference stores remain
  user-controlled and are not reset by PC presets.
- **Generation consistency:** the worker receives a deep settings snapshot and cloned ratios;
  relevant launcher controls lock while a deal runs. The completion dialog displays the current
  result on success or failure instead of silently substituting an older Seed Log. `View Seed
  Log` is a separate user action.
- **Honest enemy labels:** the controls now say `Plaga Host HP` and `Shield Host HP` and explain
  that they multiply the dealt host's total HP. Correct Plaga emergence/health and physical
  shield-resistance mechanics remain open in Phase 6.

Phases 4–7 and the independent enemy master switch remain future work; none is claimed complete
by this reliability patch.
