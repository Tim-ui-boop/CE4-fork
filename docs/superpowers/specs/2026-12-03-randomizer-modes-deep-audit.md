# True Randomizer — all-modes deep audit and fixes

> Historical snapshot. Current door, item and carrier handoff: `port/docs/unified-campaign.md` in this repository.

Date: 2026-12-03
Baseline: `0e05a637` on `true-randomizer`
Scope: enemies, merchant, starting briefcase, items/key items/enemy drops, doors, weapons/gameplay,
plus presets, settings persistence, generation results, sidecar reloads, and user-facing labels.

> **Current-state addendum, 2026-12-09:** this dated audit is retained as the historical
> record. Later work changed the current baseline to `ea4b3350`; see
> `2026-12-09-current-state-and-next-steps.md`. In particular, retail merchant stock now
> maps through `stockDataAddRetail`, the displayed weapon firing speed follows the real
> Experimental Motion rate, and stand-in enemy archives are translated to logical modules
> for sound decisions. Those later fixes were not part of the 2026-12-03 audit below.
>
> **Addendum, 2026-12-10 (Egg Surprise):** patch 0291 adds an experimental, default-off
> hatch for thrown white eggs (40% enemies / 40% short-lived loot / 20% lit dynamite with a
> randomized 1–2 second fuse measured against the live frame rate and a 9000-unit blast;
> 1–3 loaded-first enemies revived through the room-script respawn path; picks limited to
> kinds already loaded or fitting a free module slot; at most
> one fresh module per egg; loot fallback; Krauser human/mutated and Verdugo in the fresh
> pool; eggs/grenades also throw twice as fast while it is on). The briefcase deal adds ten 1×1 white eggs when it is on (native read cap 25).
> Phone testing: the revive fix, dynamite lighting/ticking, and loot expiry were
> user-confirmed on earlier builds; the measured-fuse/in-front-spawn build
> (`fc51ff61`) is not yet phone-tested. Full history, bugs, and test steps are in
> `2026-12-09-current-state-and-next-steps.md` §4.

## Outcome

Four confirmed defect areas were fixed after focused tests failed on the old code:

1. Merchant stock replacement did not correctly handle later shop tables and used a fragile
   process-wide latch/seed marker.
2. Generated magnum ammunition was rejected because item id `0x00` was treated as “no item.”
3. The displayed enemy-drop percentage was not the final drop rate: a declined roll fell back to
   the vanilla drop table, so even 0% could still drop something.
4. Config, item, and door sidecars could remain stale after a same-length rewrite within one file
   timestamp second.

The guide and door seed log were also corrected where they described removed merchant behavior,
old briefcase weapon classes, always-on animation randomization, or an unqualified “zero softlocks”
claim. No APK was installed and no real-phone playtest has occurred for these fixes.

## Mode-by-mode findings

| Mode | Audit result | Remaining limit |
|---|---|---|
| Enemies | Integrated deal and settings/preset/snapshot checks pass. No new enemy mechanic regression was found in this audit. | No independent enemy master switch yet. Plaga/Shield controls remain honestly labelled host-HP multipliers, not true Plaga/shield mechanics. Models, scripts, and full rooms still need phone testing. |
| Merchant | Fixed stock ingestion for early and later tables, revisits/loaded arrays, new games, and Full Shop + Replace Stock. Generated bonus items remain direct and are not remapped. Existing category prices, Tactical Vest handling, and single purchase/resale conversion still pass. | Save/restart, purchases, later merchants, and starting another seed/new game must be checked on the phone. Changing a seed in the middle of an existing save is not a supported way to rebuild its already-saved stock. |
| Starting briefcase | No reachable generator defect reproduced. Empty pools are refused before writing, a failed replacement preserves the previous valid config, and all 136 direct pairs in the smallest case have matching preflight/generator outcomes. Existing 500-deal packing and all-17-weapon checks pass. | Actual in-game case placement and loaded weapons/ammo still need visual phone checks. |
| Items, keys and drops | Fixed magnum drops and made ordinary drop percentages accurate. Randomizer OFF and excluded enemies preserve vanilla behavior; explicit key-item overrides survive even at 0% ordinary drops. Same-size item-sidecar rewrites now reload. Full offline campaign/key walk still passes. | The 106-room walk is a model, not proof of every pickup model, script, or reachable physical position. |
| Doors | Same-size door-sidecar rewrites now reload. Existing graph-isomorphism and two-way-link checks pass. Guide/log now scope their claims to the modelled graph. The permuted set now comes from the PC Build B door room pool, vetted by `.harness/analysis/door_pool_vet.py`: 19 rooms (12 two-door, 7 three-door) instead of 9. DoorCatalog gained 21 missing reciprocal sockets recovered from the PC room templates (`.harness/analysis/door_catalog_gap.py`), which also closed the duplicate-socket risk that was caught mid-change. | Still a whole-room permutation, not the PC destination-rewiring main-path generator. PC `RegularRoomRestrictions` allows more rooms than the GameCube event-type whitelist does, so the pool is narrower than the PC's 59. Scripted jumps, arrivals, Ashley interactions, chapter state, and geometry require full-game testing. The newly added rooms have not been phone-tested. |
| Weapons & gameplay | Existing Weapons OFF, firepower/capacity, motion opt-in/rate, and prepared-source timing checks pass. No new weapon mechanic change was needed. | Experimental animation speed remains default OFF and needs phone testing of recoil, reload cancellation, sound, and held-player-model synchronization. |
| Hub, presets, generation | Full-field preset/copy/snapshot checks, UI compilation, generation re-entry lock, current result display, and separate Seed Log action pass. Misleading guide text was updated. | Settings export/import and a fully independent enemy toggle are not implemented. |

## Merchant lifecycle correction

The old implementation remapped the finished persistent stock array once, using `g_stock_mapped`
and `randomizer/merchant-stock.txt`. Later vanilla progression tables could bypass replacement or
collide with an earlier mapped id, and the static latch could outlive the game for which it was set.

The new implementation maps each vanilla stock entry as it enters persistent stock:

- `stockDataAdd` maps ordinary progression tables and passes the mapped entry to `add_stock`.
- `stockDataAddOnceMapped` gives Full Shop's vanilla tables the same mapping without restocking.
- Generated bonus entries continue through the direct add-once path and are not mapped again.
- Saved arrays are never walked and remapped, eliminating A→B→C drift and the need for a latch or
  marker file.

## Drop behavior correction

`re4_randomizer_enemy_drop` now has three distinct results:

- `1`: create the generated item, including valid item id `0x00` (magnum ammunition).
- `-1`: the ordinary randomized roll declined, so deliberately drop nothing.
- `0`: use vanilla `RandomItemSet`, because the feature is off or the enemy is excluded.

Explicit item/drop overrides are processed before the ordinary percentage roll. This preserves a
placed key item even when ordinary randomized drops are set to 0%.

## Sidecar reload correction

The three readers previously compared only `st_size` and whole-second `st_mtime`. Tests rewrote
each file to different content of the same length, in the same second but with different
nanosecond timestamps. Before the fix they observed the old seed, old item, and old door. The
readers now also compare `st_mtim.tv_nsec`, and all three tests observe the new contents.

## Verification performed

The final suite completed with **13/13 checks passing**:

- `check_ui_java.py`
- `check_reliability_ui.py`
- `check_reliability_native.py`
- `check_loot_options.py`
- `check_briefcase_pools.py`
- `check_merchant_parity.py`
- `check_merchant_resale_once.py`
- `check_merchant_save_signal.py` (now delegates to behavioral save/revisit checks rather than
  asserting the removed marker/latch implementation)
- `check_true_fixes.py`
- `check_experimental_motion.py`
- `check_weapon_motion_randomizer.py`
- `check_current_mode_audit.py`
- `port/tests/test_weapon_motion_sources.py`

Notable coverage includes 500 briefcase deals, all 17 individual starting weapons, all 136 direct
pairs in the smallest case, 100 item/key seeds, 200 door seeds, and a 106/106-room offline campaign
walk with 38 rewired door ends.

Focused native tests compile the real prepared merchant and enemy-drop functions with small engine
boundary stubs. Cache and drop-rate tests execute the real runtime source. The complete patch chain
was prepared successfully from scratch, and these five changed units compiled for Android ARM64
with the whole-port flags:

- `src/game/merchant.cpp`
- `src/game/em_sub.cpp`
- `randomizer_config.cpp`
- `randomizer_items.cpp`
- `randomizer_doors.cpp`

Logs and the focused harness are retained under the workspace `.harness/current-audit-logs/` and
`.harness/analysis/check_current_mode_audit.py`. These offline checks are not a substitute for a
phone playtest or a GitHub Actions APK build.

**Combined follow-up, 2026-12-04:** all 13 checks passed again on the tree containing the completed
manual-melee integration and its cutscene-request fix. The separate final review did not revert or
change the audit behavior. Full Android host/native/APK verification is assigned to GitHub Actions.

**Later follow-up, 2026-12-07 to 2026-12-09:** the same 13 checks passed again for the retail
merchant-stock fix, the weapon shot-frame display fix, and the stand-in archive sound fix.
The focused merchant audit must be supplied with a freshly prepared tree (`RE4_AUDIT_TREE`);
an older prepared fixture can produce misleading retail failures. GitHub run `47824956218`
verified the merchant/weapon commit `f6a09f30`, and run `48355326004` verified the current
stand-in sound commit `ea4b3350`. Phone confirmation is still pending for these changes.

## Phone test priorities

1. **Merchant:** use Replace Stock and note early versus later merchant inventories. Buy/sell,
   leave/re-enter, save, restart, and load. Repeat with Full Shop + Replace Stock. Stock must not
   reroll, duplicate, or restock unexpectedly. Start a different seed with a New Game as well.
2. **Drops:** compare ordinary eligible enemy drops at 0% and 100%. At 0%, scripted/key overrides
   must still work. Watch specifically for magnum ammunition when it is rolled.
3. **Quick successive deals:** generate two seeds of the same text length (for example 42 and 43)
   without restarting the launcher, then immediately play the second. Verify its items, doors, and
   runtime seed match the second result rather than the first.
4. **Briefcase:** inspect exact one- and two-weapon selections, matching ammo (including magnum,
   Handcannon, Chicago Typewriter), and case placement.
5. **Full run:** play a complete randomized seed and report any unreachable key, wrong arrival,
   script/geometry problem, missing model, or Ashley issue with the seed and room.
6. **Experimental motion:** separately compare OFF and ON for fire/reload, recoil, reload
   cancellation, sound, Striker draw, and both rifles. Also verify that the item/shop firing
   speed displayed with Motion ON matches the animation.
7. **Stand-in characters:** test Ada, HUNK, Krauser, and Wesker with randomized enemies,
   especially logical `em16`, `em1c`, `em1d`, `em1f`, and `em20`. Confirm the intended mute
   or priority-sound decision follows the logical module. The reported Wesker Ganado loop
   on seed `284203` remains unconfirmed and is not yet proven to have the same cause.

## Still not claimed

- No PC seed-for-seed parity or recovered hidden PC formulas.
- No full-game or real-phone assurance until the user plays the build.
- No true Plaga emergence/shield-resistance mechanics or independent enemy master toggle yet.
- No proof that the modelled door graph eliminates every possible real-game softlock.
- No proof that the stand-in archive sound fix resolves the reported looping Ganado voices;
  that symptom still requires a controlled phone retest.
