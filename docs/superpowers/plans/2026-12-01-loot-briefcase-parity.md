# Implementation Plan — Loot & Briefcase PC Parity

Spec: `docs/superpowers/specs/2026-12-01-loot-briefcase-parity.md`
Branch: `true-randomizer` + `ci/true-randomizer`. Verify before every commit.

## Stage 1 — Briefcase options (Java only)

Files: `BriefcaseShuffle.java`, `RandomizerUi.java`, `EnemyShuffle.java` (PcSettings).

1. `Options`: add `weaponChance` (0..5, default 3), `ghRatio` (0..5, default 3).
   Keep `twoWeapons` for backward compatibility; `weaponChance` supersedes it when > 0.
2. `generate()`: primary gun always; roll the second against `weaponChance`
   (percent ramp 0,15,30,45,60,75). When the second slot does not roll a gun, fill it
   from the grenade/healing ratio ramp (0..5 → 0..100% grenade).
3. Seed log: print the chance setting and what the fill slot became.
4. UI: two stepper buttons on the Briefcase page.
5. Persist both keys in `RandomizerUi` save/load.

Test: 500 deals — every loadout packs in its case, a handgun appears when
`forceHandgun`, second-gun frequency tracks the chance within ±8%, and the fill slot
is a consumable with the configured ratio.

## Stage 2 — Item drop options

Files: `ItemShuffle.java`, `RandomizerUi.java`.

1. `Options`: `bonusAmmoChance` (0..5, replaces the boolean's fixed 35%),
   `yellowHerbCount` (0..15), `ammoMax[8]` per ammo id, `pesetaMax`.
2. Supply pool: include `0x1C` (yellow herb) when `yellowHerbCount > 0`, never more
   than its `maxNum` of 1 per entry; add `yellowHerbCount` entries.
3. Write the new config keys; keep the old boolean working when the new key is absent.
4. UI: steppers for ammo caps (Low/Normal/High shorthand plus exact values), yellow
   herb count, max pesetas, bonus ammo chance.

Test: pool never emits an id outside the verified supply list; yellow herbs never exceed
`maxNum`; two runs on one seed produce identical pools.

## Stage 3 — Merchant full stock replacement

Files: `MerchantShuffle.java`, `RandomizerUi.java`, `0262` patch,
`randomizer_config.cpp`.

1. `Options`: `replaceStock` (default false, opt-in like PC).
2. Java: emit `merchant_replace_stock=1` and `merchant_rep_<old>=<new>` pairs for every
   candidate id, category-preserving (weapon→weapon, ammo→ammo, healing→healing).
   Protected ids are never emitted as a source or a destination.
3. C++: parse `merchant_rep_*` at config load into a fixed table; in
   `merchantApplyRandomizerConfig()` remap `stock.e[].id` in place, stopping at `0xFFFF`.
4. Log each remap through `re4_log` and into the seed log summary.
5. UI: "Replace Merchant Stock (PC style)" checkbox on the Merchant page.

Test (offline): a simulation of `stock_r104` proves the entry count and sentinel are
unchanged, protected ids survive, and no two slots collide into a duplicate id.

## Stage 4 — C++ drop caps and Chicago Typewriter

Files: `0263` patch, `randomizer_items.cpp`, `randomizer_weapons.cpp`.

1. `re4_randomizer_ammo_cap(id, num)` — lower-only cap, applied at the three drop
   creation sites (`em_sub.cpp` RandomItemSet and the two container paths).
2. Peseta clamp using the same helper.
3. `weapons_balanced_ct=1` — give item `0x37` a sane firepower ramp and capacity.

Test: `clang++ -Wall -Wextra -Werror`; a table test proving caps never raise a value and
never turn a non-zero drop into zero.

## Stage 5 — Gate

`javac` all randomizer classes, patch fuzz check, C++ compile, existing offline checks,
commit, push both branches, wait for Actions, report the artifact ID. Update the handoff
and memory only with what the run actually proved.
