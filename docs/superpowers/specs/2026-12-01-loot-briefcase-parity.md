# Loot & Briefcase PC Parity — Design Specification

Date: 2026-12-01
Branch: `true-randomizer` (CI mirror: `ci/true-randomizer`), base `3f0e6fc3`
Scope owner: the player (chose "Loot & briefcase parity" from the audit)

> **Current-state pointer (2026-12-09):** this is the original parity design.
> For the shipped merchant, briefcase, drop, and weapon behaviour and the
> remaining phone tests, see
> `2026-12-09-current-state-and-next-steps.md`.

## 1. Problem

The launcher claims "full PC settings" but only 52 settings are persisted, against
169 keys in `Rnd_April_11_B/Profiles/PC/{Default,Normal,Hard}`. That ratio is not a parity
percentage: many PC keys are presentation state and many Android preferences encode whole
pools. See `2026-12-01-all-modes-parity-audit.md`.

These gaps are **not uniformly low risk**. Quantity settings are low risk; merchant stock
continuity, key-item placement and runtime drop wiring are not, and were audited separately.

## 2. What the PC does, and what we will do

| PC setting | PC meaning | Our implementation |
|---|---|---|
| `randomizeMerchantStockCheckBox` | Swap every item a merchant offers | In-place remap of existing `MERCHANT_DATA.stock.e[]` ids, category-preserving. Applied **once per stock entry set**, never re-applied on revisit |
| `handCannonAmmoTrackBar` … `handgunAmmoTrackBar` (8) | Max units per ammo drop | Per-id cap applied after the drop is rolled, lowering only |
| `yellowHerbAmountTrackBar` | How many yellow-herb placements are made | Frequency weighting in the supply pool (a hard placement quota needs a verified free-slot database, which does not exist yet) |
| `pesetaAmountTrackBar` | Max pesetas per drop | Clamp the peseta multiplier payload |
| `ammoBonusChanceTrackBar` | Chance a drop is starting-gun ammo | Replace the fixed 35% with a 0–5 chance setting |
| `startingWeaponsChanceTrackBar` | Chance of a second starter gun | Second gun rolled against a 0–5 chance |
| `ghItemRatio` | Grenade vs healing in **merchant stock** | Briefcase spare-slot fill — an **adaptation**, not a demonstrated PC equivalent |
| `balancedChicagoTWCheckBox` | Give 0x37 sane firepower/capacity | Special-case 0x37 in the weapon hook |

## 3. Non-goals (explicitly out of scope)

- Door geometry, enemy density, parry, custom voice audio, beta room r324, VR export.
- Reload-speed randomization: **not a PC setting**, so it is not a parity gap.
- Replacing merchant stock by *adding* items. The table must be remapped in place so
  `STOCK_MAX` (64) and the `0xFFFF` sentinel can never be overrun.

## 4. Merchant stock replacement — the risky one, and why it is safe

`MERCHANT_DATA.stock.e` is a fixed 64-entry array terminated by `id == 0xFFFF`
(`src/game/merchant.cpp:1002 stockDataAdd`). Vanilla tables are small: `stock_r104`
has 9 entries, `stock_2st_general` has 1.

Design: after the vanilla tables are built and immediately before
`merchantChar.setChar(...)`, walk entries until the sentinel and rewrite `id` for
purchasable categories. `num`/`isNew` are untouched. Because ids are only *replaced*,
the entry count, the sentinel position and the buy/tune bookkeeping are unchanged.
This is why it cannot duplicate stock or overflow the array.

Protected ids are never remapped: cases `0x7C..0x7F`, treasure maps `0xA9`, the
Infinite Launcher `0x40` and Chicago Typewriter `0x37` (both 1,000,000 and gated,
`merchant.cpp:1392`, `:1651`), and the two ids the price hook already excludes.

Mapping source: the launcher writes explicit `merchant_rep_<old>=<new>` pairs for every
candidate id it knows, so the C++ side contains no item-table opinions and the seed log
stays exact. An id absent from the mapping stays vanilla — a safe default when a table
holds an id we did not enumerate.

## 5. Config contract (new keys)

```
merchant_replace_stock=0|1
merchant_rep_<dec old id>=<dec new id>     (repeatable)
items_max_ammo_<dec item id>=<units>      (e.g. items_max_ammo_4=40)
items_yellow_herb=<count>
items_peseta_max=<units>
items_bonus_ammo_chance=0..5
briefcase_weapon_chance=0..5
briefcase_gh_ratio=0..5                    (0 = all healing, 5 = all grenades)
weapons_balanced_ct=0|1
```

All keys default to "off/vanilla" when absent, so an older `config.txt` keeps working.

## 6. Verification plan

- `javac` clean on all randomizer classes (existing stub harness).
- Determinism: same seed ⇒ identical mapping/pools across two runs.
- Merchant remap invariant test: entry count and sentinel position unchanged; protected
  ids untouched; every mapped id is in the verified pool.
- Ammo/peseta caps: cap only lowers, never zeroes a valid drop; caps respect `maxNum`.
- C++: `clang++ -Wall -Wextra -Werror` on the touched runtime translation units.
- Patch application: every touched patch still applies with zero fuzz.
- GitHub Actions green before the build is offered to the player.

## 7. Honest limits

Merchant replacement is verified offline and by symbol-level tests; it needs a real
playtest at `r104` to confirm the shop shows replaced items and that tune-ups still work.
Yellow herbs, ammo caps and peseta caps are only observable by playing, and the caps act
on vanilla drops that the sidecar does not otherwise touch.
