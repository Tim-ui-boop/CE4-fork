# True Randomizer — post-feature six-mode audit

Date: 2026-12-02
Baseline: `97c6393109860c799e5ca449fd3c280c415b8f8c`
Scope: merchant categories/schedule, exact briefcase pools, optional experimental motion, and all existing randomizer modes.

> **Later correction (2026-12-09):** retail stock replacement is implemented
> through `stockDataAddRetail`; the earlier retail bypass is fixed. The
> displayed firing speed now follows the actual motion rate. See
> `2026-12-09-current-state-and-next-steps.md`.

## Decision and scope correction

The player requested that animation work no longer block the feature release. **Experimental:
animation speed** is therefore an independent, default-off switch in Weapons & Gameplay. Its
fire and reload preferences do nothing unless that switch is deliberately enabled. It is not a
claim of fully corrected recoil/state timing. The TMP/scoped-rifle state-machine rewrites explored
in the previous session were removed. The shipped patch only applies the rate to existing
player/held-model fire/reload motions; all original game state transitions remain unchanged.

No APK was installed by the agent. No real-phone playtest has occurred for this feature set.

## Common UI/config lifecycle

`RandomizerUi` loads/saves the new merchant category/schedule keys, complete briefcase mask, and
`pcWepMotionExperiment`. `PcSettings.copyFrom` copies every new field, including deep arrays/lists,
and `snapshot` uses that same copy for the background generation. Default/normal/hard presets use
that lifecycle; the experimental motion default is false in every new preset.

`dealRooms` writes the merchant schedule to `merchant_room_stock_<room>_<slot>`, all four category
bands and five upgrade modes, the briefcase list/ammo, item/key/door sidecars, and weapon settings.
The `weapons` master switch remains the first native gate; it is not implicitly turned on by the
experimental switch. Generated results are shown separately from the View Seed Log action.

## Six-mode matrix

| Mode | UI → preset/snapshot → generated data | Native/data consumer and persistence | Truthful limits / verification |
|---|---|---|---|
| Enemies | Existing pool options, HP bands, progressive HP, safe Cabin/Bingo, ratios, Plaga/helmet/shield controls are copied by presets/snapshots. | `EnemyShuffle` writes selected GC ESL rows with family/script/count/module guards; patch `0257` aliases allowed counts and `0258` restores display on a failed module load. | Full Java deal classes compile. Existing enemy-only harnesses are stale because they do not compile the newer merchant/door/room classes; the current integrated suite covers enemy output as part of the live deal. True Plaga emergence and shield behavior remain unfinished; labels say **Host HP**, not an invented PC mechanic. |
| Merchant | Four category toggles, Low/Normal/High ranges, five upgrade modes, and per-new-merchant chance are saved/copied and emitted with the seed. | Native prices hash seed + item/category/level and round to 100. Add-once stock entries do not restock on revisit. Existing saved merchant arrays are not remapped after a load. | Found and fixed a **double randomization on resale**; a single seeded purchase→resale conversion now matches the native test. Found and fixed use of `game_cnt` as a load signal: `SYS_LOAD_GAME` is now checked, including a first-play loaded save. Revisit/save must still be checked on a real phone. |
| Starting briefcase | All 17 weapons are individually selectable. One/two selected means exactly those choices; more than two use the chance/pool rules. Empty/incompatible/fixed-case-invalid pools refuse the deal. | Java grid packing includes mandatory matching ammunition and complete case sizes. The generated inventory is written before play; it is not rerolled on every room visit. | Focused pool checks pass for every weapon, direct selection, refusal cases, fixed-case fits and deterministic random pools. Large fixed-case deal fuzz and integrated starting inventory deal also pass. Real Android inventory touch behavior still needs phone testing. |
| Items & keys | Existing world/enemy drop, replacement, key-item and supply options remain in the deep snapshot/config. | `ItemShuffle` deals GC-disc slots/ESL drops; native patches apply configured ammo/peseta/enemy drop rules. Moved keys are included in reachability verification. | Integrated item/key checks pass: all eight DROP sidecars match raw big-endian GC ESL bytes, 12 distinct keys are moved, and 106/106 rooms plus all key items are reachable in the checked campaign deal. Runtime-only Plaga/shield mechanics are not claimed. |
| Doors | Existing same-stage option and master switch are copied. The generated pair map is persisted in `randomizer/doors.txt`. | Native two-way door-pair rewiring and Ashley/backward-ESL/cross-disc patches consume the map. | Integrated proof: 200/200 seeds graph-isomorphic with zero generated one-way traps; checked full campaign walk 106/106 with 38 rewired door ends. Real geometry/scripted jumps and every particular map still require playtesting; no PC door path generator is claimed. |
| Weapons/gameplay | Firepower/capacity/knife/stacks/start-HP options plus **default-off Experimental: animation speed** are saved/copied/emitted. | Native weapon power/capacity/knife/stack/HP consumers remain gated by Weapons OFF. Motion has an additional native opt-in gate; at default it returns exactly 1.0 and changes no timing. | Numeric motion-rate test covers 100 seeds, both directions, separate fire/reload rolls, individual switches, and master OFF. Experimental range is 75–150%. The original shop shot-frame conversion remains and needs a later separate review if changed. Do not infer that optional slower/faster recoil is synchronized with every game action. |

## Findings closed during this audit

1. **Merchant resale rolled twice.** A regression test failed against the original two-pass return.
   The return now calls `re4_randomizer_merchant_resale` once. That check and the complete merchant
   category/resale test pass.
2. **First-play loaded saves could remap stock.** `game_cnt` counts cleared rounds, not load state.
   `GameLoad` sets `SYS_LOAD_GAME`, and `gameInit` reads that flag after loading the merchant block.
   The merchant latch now uses the load flag, preserving the saved stock in every playthrough.
3. **Experimental motion was too broad to certify.** The user explicitly approved scoping it behind
   a default-off warning. Experimental state-transition rewrites were discarded; no unproven TMP or
   rifle recoil rewrite is included.

## Verification evidence

The following checks have run successfully against the final behavior or its exact consumer:

- `check_merchant_parity.py`, `check_merchant_resale_once.py`, `check_merchant_save_signal.py`.
- `check_briefcase_pools.py`, `check_ui_java.py`, `check_reliability_ui.py`.
- `check_experimental_motion.py` and `check_weapon_motion_randomizer.py` (explicit opt-in fixtures).
- `test_p1_cpp.py`, `check_reliability_native.py`, `check_loot_options.py`.
- `check_true_fixes.py`: full Java compilation, 500 briefcase deals, 100 weapon/merchant/item
  seeds, 200 proven door seeds, live eight-drop sidecar byte checks, and a 106/106-room key walk.
- Enemy table/room/alias/read/module/script checks in the previous suite that use the current
  source; old enemy-only Java harness compilation failures are not evidence of native regressions.
- Nine changed native game files compile for ARM64 using the whole-port prelude and the actual
  prepared sources: `game/merchant`, `game/item`, `game/em_dm_val`, `game/player`, `game/objWep`,
  `wep/pl_handgun`, `wep/pl_machine`, `wep/pl_rifle`, `wep/pl_shotgun`.
- At the time of this audit, full patch preparation ran from exact Git blob contents through
  `.harness/analysis/prepare_local_validation.py`, because Android merged the former `src/Tools`
  with `src/tools`. Follow-up: the module folder is now `src/tools_rel`, so current checkouts run
  `port/tools/whole_prepare.py` directly in the normal workspace; that workaround is no longer needed.

The final full test/prepared-source/compile/whitespace results must be recorded with the commit
and CI run; no old test output substitutes for the GitHub build.

## Explicit phone test list

1. Normal generation with Experimental motion OFF: handgun, shotgun, TMP, both rifles and reload
   should look/behave vanilla. Toggle Weapons OFF and compare knife, ammo stacks and start HP.
2. Merchant: record a weapon price and its resale; leave/re-enter the merchant, save, restart the
   app and load that save. Stock, prices, sold items and resale must not reroll or restock.
3. Select exactly one briefcase weapon, then a pair (including a magnum, Rocket Launcher and
   Chicago Typewriter in separate seeds): inspect weapons, ammo and case placement in game.
4. Experimental motion ON: test handguns/TMP/shotgun/rifles at fast and slow rolls, rapid firing,
   releasing aim mid-recoil, reloading, and canceling reload. This is experimental because some
   weapon recoil and action timing still need device validation.
5. Randomized items/doors/enemies: play a full seed, not just its graph proof; report any scripted
   room jump, unreachable key, blank room, missing model, or Ashley-script problem with the seed.

## Still not promised

- No PC seed-for-seed parity or recovered hidden PC formulas.
- No real-phone assurance until the user plays the build.
- No true Plaga emergence/shield mechanics, independent enemy master toggle, PC door-path
  generator, or fully corrected optional recoil-state timing.

## 2026-12-03 weapon-motion timing follow-up

The optional experimental feature remains default-off. A focused source audit found and corrected
three timing defects without restoring the abandoned TMP/rifle state-machine rewrite:

- The generic non-fire/reload reset no longer overwrites the Striker's own 1.4x draw speed. The
  original shotgun ready routine still restores 1.0 when the draw ends.
- Held-model speed is selected after `moveFire`/`moveReload` initializes its motion. This matters
  for the bolt-action rifle object, whose fire routine deliberately resets `Seq_speed` to 1.0.
- Rifle recoil, aim-release, and post-shot lockout thresholds now convert animation frames to real
  game frames with `vanilla frames / motion rate`. At rate 1.0 these are the original comparisons
  and 10-frame lockout; faster/slower opt-in motion shortens/lengthens the waits accordingly.

`port/tests/test_weapon_motion_sources.py` was run red against the previous prepared tree for all
three defects, then green after the change. Its standalone mode prepares the real patched sources
from scratch. `whole_prepare.py`, the existing native rate/opt-in checks, path-case validation, and
Android ARM64 compilation of all five weapon-motion source units pass locally. These checks do not
replace phone playtesting of recoil appearance, animation transitions, or sound synchronization.

Focused phone test: compare Experimental motion OFF and ON using the same seed. Draw/fire/reload a
Striker; fire a bolt-action rifle while holding aim, then release aim during recoil; fire a
semi-auto rifle repeatedly and cancel a reload. Watch the player and held gun together, check that
the magazine refills at the visible reload event, and compare slow and fast rolls. Report the seed,
weapon, upgrade levels, approximate speed, and exactly which animation or timing looks wrong.
