# Merchant, Briefcase, and Weapon-Motion Randomizer — Design

Date: 2026-12-01
Branch: `true-randomizer` (CI mirror `ci/true-randomizer`)
Baseline: `97c6393109860c799e5ca449fd3c280c415b8f8c`

## 1. Approved direction

The player chose:

1. Full merchant category-price parity plus a per-merchant new weapon/case chance.
2. Briefcase individual weapon selection and validated pools.
3. Fire-rate and reload randomization in both directions: **75–150% of vanilla motion speed**.
4. A complete audit of every randomizer mode after implementation and **before any commit**.

No implementation commit is allowed until that audit is written and its blocking findings are
resolved. Direct execution only; no subagents and no agent-installed APK.

## 2. Merchant category prices

Replace the shared percentage ranges with independent PC-style categories. Every roll is
seeded per item (and per upgrade type/level), stable across room visits, and rounded to 100
pesetas. A disabled category retains its vanilla price.

| Category | Low (0) | Normal (1) | High (2) |
|---|---:|---:|---:|
| Weapons | 1,000–40,000 | 1,000–75,000 | 1,000–160,000 |
| Attaché cases / Tactical Vest | 1,000–40,000 | 1,000–80,000 | 1,000–160,000 |
| Herbs / grenades / scopes / stocks | 100–8,000 | 100–15,000 | 100–50,000 |

Upgrade prices use five PC modes: random 1,000–20,000; random 5,000–40,000; random
10,000–80,000; fixed 25,000; fixed 50,000. Category toggles remain independent. Scope item
`0x40` remains protected; the Tactical Vest is recognized as both stock ID `0xFE` and purchase
ID `0x37`.

The case/supply/upgrade bands and normal weapon band come directly from the PC executable's
own strings. The low/high weapon bands reuse the adjacent case bounds in that data; this mapping
is recorded as an inference, not a claim of recovered PC formulas or identical PC seeds.

### Resale consistency

Purchase and resale hooks must use the same seeded item price. Resale retains the vanilla
weapon/ammo/grenade/case 50% or other-item 90% relationship, loaded ammo and tune-ups included.
This prevents buying a cheap randomized item and reselling it for its old vanilla value.
Ordinary discounts still apply to the randomized purchase price.

## 3. Per-merchant stock chance

Replace the current early bonus-stock-count adaptation with six explicit chance steps:
`1/14`, `1/10`, `1/7`, `1/5`, `1/3`, and `1/2`. These preserve the PC tooltip's 7–50% endpoints;
the intermediate ramp is an Android adaptation, not a claim about unrecovered PC formulas.

For each newly reached merchant room from the game’s own `MerchantRoomInit` room list:

- Make one deterministic roll for one new weapon or case.
- On success, choose a verified item that has not already been added by this schedule.
- Add it with `stockDataAddOnce`; a purchased zero-stock entry must never be restocked.
- Persist the resulting stock through the existing merchant save data. Revisits, purchases,
  app restarts, and save loads do not reroll or duplicate entries.
- Whole-stock replacement remains a one-time New-Game transform. Existing saved games are not
  remapped. Later per-shop additions are new stock and are not remapped again.
- Full Shop may already contain an item; add-once makes that harmless.

Older config files using `merchant_stock_*` remain readable. New deals emit the per-room
schedule and a new chance key instead of the old early bonus list.

## 4. Briefcase weapon selection and validated pools

Expose the PC order of **17 weapons**: Handgun, Matilda, Shotgun, Striker, Red9, Rifle,
Blacktail, Punisher, Riot Gun, Killer7, TMP, Broken Butterfly, Mine Thrower, Semi-Auto Rifle,
Rocket Launcher, Handcannon, and Chicago Typewriter. Use the GameCube `piece_info` dimensions
and verified ammo IDs, including magnum ID `0x00`, Handcannon ammo `0x6A`, and Chicago ammo
`0x1A`; Rocket Launcher is single-use and receives no ammunition stack.

Selection behavior follows the PC help text:

- **One selected:** exactly that weapon.
- **Two selected:** exactly those two weapons, ignoring the random second-gun chance.
- **More than two:** use the existing random one/two-weapon chance and pool rules.
- **Zero selected:** refuse the deal with a clear message; never silently substitute a pool.
- Force Handgun requires a selected handgun. Prevent Same Kind applies to random pools and
  requires enough distinct kinds to make a valid pair; direct pairs remain exactly as chosen.
- A fixed case/loadout combination that cannot fit is an explicit error, not a dropped weapon.
  Random rolls accept only combinations whose weapons and mandatory matching ammo fit.
- Optional healing/grenade/peseta extras may still be omitted by grid packing and are logged.

All presets and snapshots copy the complete 17-bit selection mask and every new option.

## 5. Fire-rate and reload motion randomization

Add an independent **Randomize Reload Speed** switch under Weapons & Gameplay. Fire-rate
randomization remains independently switchable; the Weapons master switch disables both.

For each weapon and applicable upgrade level, derive a deterministic integer speed percentage
from 75 through 150, with separate hash salts for fire and reload. 100 means vanilla; above 100
is faster; below 100 is slower. Seed logs show the rolled percentages.

Apply the multiplier to the actual `MOTION_INFO.Seq_speed` only while:

- the equipped player weapon routine is in fire (`r_no_2 == 2`) or reload (`r_no_2 == 4`), and
- the held weapon object is in fire (`r_no_0 == 2`) or reload (`r_no_0 == 4`).

All other player motions, walking, aiming, cutscenes, enemies, and NPCs stay at normal speed.
Set an absolute per-state rate rather than multiplying the existing rate every frame.

Timing rules:

- Motion-frame thresholds stay in animation-frame coordinates, so visual frames, sound/sequence
  events, magazine refill, recoil, pump/bolt motion, and exit thresholds advance together.
- Real-frame counters, notably the rifle shot counter, use `base frames / motion rate`, clamped
  to at least four real frames.
- The handgun motion threshold remains the vanilla motion-frame value; it must not also be
  shortened, which would apply the speed roll twice.
- Machine guns and shotguns use the same motion-rate mechanism even though the old patch only
  changed handgun/rifle timing.
- A motion-set/reset may establish the rate again; it is never accumulated across frames.

This is source-level synchronization, not proof that every costume and weapon animation is
correct. Chicago Typewriter/Mafia Leon and every weapon family need explicit phone playtesting.

## 5a. Release scope amendment (2026-12-02, player-approved)

Animation synchronization no longer blocks the release. Add an independent **Experimental:
animation speed** switch, **off by default**. Fire/reload preferences apply only after deliberate
opt-in; no stock preset activates them. The warning states that weapon recoil and shot timing
still need phone testing. Do not include the unproven TMP/scoped-rifle state-machine rewrites;
the patch only applies the rate to existing fire/reload motions. Ordinary merchant/briefcase work
is unaffected. The required six-mode audit records this limitation explicitly.

**Later display correction (2026-12-09):** `WeaponId2ShotFrame` now follows
the same motion rate as gameplay. With Experimental Motion off it stays
vanilla; it no longer uses an unrelated firing-frame roll.

## 6. Required verification and pre-commit audit

Use test-driven development: watch focused tests fail on the baseline before product edits.

1. Merchant category bands, toggles, deterministic prices, fixed upgrade tiers, and resale ratio.
2. Merchant schedule bounds, no duplicates/restocks, old-config compatibility, and save/revisit
   source-path checks; patch dry-run on the prepared tree.
3. All 17 briefcase weapons, direct one/two selection, invalid empty/force/pair pools, grid fits,
   mandatory ammo, complete preset/snapshot copying, and deterministic seeds.
4. Fire/reload rate bounds, master/individual toggles, real-frame conversion, no double-scaling,
   and source hooks for every player/held-object weapon family.
5. Re-run all existing Java/native/loot/item/key/door/enemy checks.
6. Write a six-mode audit covering UI preferences → complete presets/snapshots → generated config
   → native consumer → save/revisit behavior → labels and remaining limits. Fix any new blocking
   regression with a failing test first. Record pre-existing unfinished mechanics separately.
7. Only after that audit and a clean full-diff review: commit, push both branches, watch CI, and
   provide the artifact for user installation/playtesting.

## 7. Non-goals

- No claim of PC seed-for-seed equivalence or recovered hidden PC formulas.
- No PC-style door path generator, true Plaga/shield mechanics, or independent enemy master
  switch in this change.
- No rewriting of animation assets; use the game's own motions at synchronized speeds.
- No commit before the requested post-implementation audit.
