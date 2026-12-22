# CE4 True Randomizer — state and next steps

> Historical snapshot. Current door, item and carrier handoff: `port/docs/unified-campaign.md` in this repository.

Last verified: 2026-12-10
Current code commit: `f8e3314b` on `true-randomizer` and `ci/true-randomizer`
Current green CI: [run 48628714099](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/48628714099)
Current artifact: `CubeEvil4-core-debug-apk` 16448945578 (26,087,205 bytes)

> **Room Capture (NEW):** patch 0292 adds a default-OFF, read-only recorder
> (`runtime/room_capture.cpp`, launcher checkbox "Room Capture (test)") that journals
> per-room enemies, items/keys, doors, and merchant data to
> `<data>/randomizer-capture.txt` for a deliberate vanilla-baseline playthrough, then a
> randomized verification run. The user is about to do the vanilla run with this build;
> the next chat receives the error-report zip (capture file included as
> `capture/randomizer-capture.txt`) and compiles the room-by-room report. See
> "Room Capture (patch 0292)" under Critical current findings before changing it.

> **Egg Surprise status at this commit:** the measured-rate 1–2 second dynamite
> fuse and improved in-front/high spawn in `fc51ff61` are built and CI-green but
> **not yet phone-tested**. The immediately preceding build (`4c059fc5`) was
> phone-tested by the user: dynamite lighting/ticking sounds worked, but the
> 9–30-frame fuse was too fast and the spawn landed at the player's feet. See the
> Egg Surprise history under Critical current findings before changing it again.

This is the entry point for a new chat. Read it before older specs, plans, or
workspace handoffs. Older documents describe how a feature was designed or what
was true when they were written; they are not automatically the current state.

## How to use the project

- The user is not a programmer and has no PC. Explain results plainly, do the
  technical work directly, and never install an APK for them.
- Work only in `CE4-fork` (top-level checkout, moved there 2026-12-10; the old
  `.harness/clones/CE4-fork` location is retired). `true-randomizer` is the working
  branch; mirror the exact reviewed commit to `ci/true-randomizer` to trigger
  the normal `Android core APK` build.
- The randomizer deal is written before play into the app-private file tree.
  It does not modify the imported discs or saves. A rejected deal must preserve
  the previous valid configuration.
- US `G4BE08` data is the primary target. This fork is inspired by the PC tool
  but is not seed-for-seed compatible with it.
- Offline checks do not prove a complete phone playthrough. Always report the
  seed, options, room, new-game/save state, and exact symptom for a phone bug.

## What is implemented

- **Enemies:** offline dealt story enemy lists, pool/ratio choices, HP and
  stage scaling, safe-event rules, appearance extras, and honest host-HP
  multiplier labels for the Plaga/Shield settings. There is still no fully
  independent enemy master switch, and Plaga/Shield are not true PC mechanics.
- **Enemy sound:** by default, banks for introduced enemies are skipped;
  vanilla enemies, room sounds, and music remain. The optional
  **Experimental: Priority Enemy Sounds** plan can enable up to two new unique
  banks per enemy-list/room in boss > elite > basic order, only when offline
  MRAM/ARAM estimates and the live loader guard both allow them. Invalid,
  missing, stale, or mismatched plans fall back to the global mute.
- **Merchant:** category prices are independently randomized, stock can be
  replaced as an explicit option, a separate chance can add a weapon/case at a
  newly reached merchant, and Full Shop/Early Tune-Ups are available. Retail
  shelves use `stockDataAddRetail`; replacement is applied once on ingestion,
  preserved on revisits/loads, and disabled when Merchant is off. Bonus items
  generated for a room are not remapped again.
- **Briefcase:** starting case/loadout generation, checked packing, individual
  weapon selection for up to two direct weapons, the 17-weapon pool, Force
  Handgun, Prevent Same Kind, and matching ammunition rules. When **Egg Surprise**
  (default OFF) is on, the deal also adds ten separate 1×1 white-egg slots on top
  of the normal heal/grenade extras (egg entries may exceed the usual 16-entry list;
  the native reader cap is 25 and the game's slot array is far larger). Eggs that
  cannot fit alongside the chosen weapons are simply not dealt; the mandatory
  weapons/ammo/heal/grenade deal is never disturbed.
- **Egg Surprise (experimental, patch 0291):** default OFF, white eggs only. A
  thrown white egg that breaks on the ground rolls 40% enemies / 40% loot / 20% lit
  dynamite: 1–3 enemies hatch at the
  splat spot (facing the player), one short-lived loot drop (gone in ~3 seconds
  if unpicked) appears there, or a lit
  dynamite drops a little way in front of the player (~1–2 second randomized fuse
  measured against the live frame rate, 9000-unit blast vs a Ganado dynamite's
  5000, so fleeing is not a safe answer). While it is on, eggs and grenades also
  throw twice as fast (wep19 motion at double speed). Enemy
  choice is loaded-first (the room's own not-live enemy-list entries for the
  current stage/room, revived through the room-script respawn path, excluding
  partner/parasite back-spawns, Ashley, stand-in
  player archives 0x2E–0x31, scripted/object kinds, and the egg-layer bird 0x24);
  only an enemy-free room pulls a fresh type, and at most one fresh module per egg
  (only four enemy modules load at once). The fresh pool includes Krauser human
  (0x39 types 0/1), Krauser mutated (0x39 type 2), and Verdugo (0x2C) alongside
  basic families and elites. A hatch that places nothing falls back to loot, so an
  egg never fizzles. Gold/brown eggs and eaten eggs never hatch; never during
  Ashley's segment or extra modes. The latest measured-fuse/in-front-spawn build
  is untested on the phone; see the Egg Surprise history below.
- **Items, doors, and drops:** world/key-item placement, enemy drops, crate
  snakes, ammo/peseta adjustments, and the conservative verified two-way door
  permutation. The modelled door graph is not proof of exact geometry, script
  jumps, Ashley segments, or full-game solvability.
- **Weapons:** firepower and capacity upgrade randomizers, knife multiplier,
  ammo/grenade stack rules, and starting HP options. The displayed firing
  speed now follows the actual experimental motion rate.
- **Room Capture (patch 0292, default OFF):** a read-only playthrough journal
  (launcher checkbox "Room Capture (test): record this playthrough", persisted in prefs
  and mirrored into `config.txt` as `capture=1`; the journal switch itself lives in
  `randomizer/capture.txt` so "Turn off" does not lose it). Prepared for one vanilla
  baseline run, then a randomized verification run, to ground further enemy/item/door/
  merchant work in observed room behaviour. See the Room Capture section below.
- **Weapon motion:** **Experimental: animation speed** is default OFF. Fire
  and reload animation randomization requires that master switch, regeneration,
  and a new game. When it is on, each sub-option rolls 75–150% independently.
- **Manual melee:** optional Strike/Grapple actions are implemented for the
  supported characters and enemy families. The user confirmed all character
  melees, including elites, on the phone. Do not rewrite this working system.

## Critical current findings

### 1. Stand-in enemy archives and sound decisions

When Leon is replaced by Ada, HUNK, Krauser, or Wesker, `readEmData` loads
different files for several logical enemies:

| Logical enemy | Ada | HUNK/Wesker | Krauser |
|---|---|---|---|
| `em16` | `em46` | `em56` | `em66` |
| `em1c` | `em4c` | `em5c` | `em6c` |
| `em1d` | `em4d` | `em5d` | `em6d` |
| `em1f` | `em4f` | `em5f` | `em6f` |
| `em20` | `em50` | `em60` | `em70` |

The physical Leon and stand-in files have identical appended sound banks on
the checked US disc. The randomizer plans and mute list use logical names, so
`re4_randomizer_enemy_sound_module` now maps these physical filenames before
the global mute, per-room allow/mute decision, and live budget guard are
applied. Regression coverage is
`port/tests/test_enemy_sound_archives.py`.

### 2. Reported Wesker audio loop

During seed `284203`, the user heard constant high-pitched looping Ganado
voices while using the Wesker character cheat. Two longer Leon runs appeared
not to have the symptom, but there has been no controlled same-room Leon/
Wesker comparison.

The available logcat showed no crash and no black-screen hang. It did show
Wesker active, several enemy-bank skips, three illegal room-SE requests, and
audio clipping/underrun activity. The priority-sound setting for that run was
not recorded.

The stand-in archive bypass above is a verified defect and a plausible
contributor, but it is **not yet proven to be the cause of the audible loop**.
Do not claim the loop is fixed until it is tested on the phone. If it persists,
capture the seed, all sound options, room/player, enemy types, and whether the
sound starts immediately, after melee, after damage, or only with particular
enemies.

### 3. Retail merchant stock

The retail loader previously bypassed pin 0262's replacement map, leaving US
retail shelves vanilla even when replacement was enabled. Patch 0262 now
maps incoming retail entries through `merchantReplacementId`, preserves the
European Professional Tactical Vest exclusion, and does not remap generated
bonus items. Saved shelves are intentionally not remapped after generation;
stock behaviour should be tested from a New Game.

### 4. Egg Surprise (patch 0291) — history, bugs found, current state

Egg Surprise is an experimental, default-OFF runtime feature. It is dealt
before play (ten separate 1×1 **white** eggs, weapon `0x19`, obj type 3) and
implemented in `port/whole/runtime/egg_hatch.cpp` plus patch 0291
(`objSubWep.cpp` hook, `emwep.cpp` big-blast hunk, `em_sub.cpp` wider
`PlBombHitCk` reach, `pl_grenade.cpp` throw-speed wrap). Gold/brown eggs and
eaten eggs never trigger it; it never runs in Ashley's segment or extra
modes, and with `egg_surprise=0` every hook returns before touching game
state. Current roll: **40% enemies / 40% loot / 20% lit dynamite**.

Enemy hatching:
- Loaded-first: candidates are the room's own not-live enemy-list entries
  for the current stage/room, revived through `EmSetFromList2` with the death
  check off (the room-script respawn path), then marked alive. Exclusions:
  partner/parasite back-spawns (`0x0F`/`0x25`), Ashley, stand-in player
  archives `0x2E–0x31`, scripted/object kinds, egg-layer bird `0x24`.
- Module-aware: only kinds already loaded in `EmReadModule[4]`, or fitting a
  free slot, are ever rolled. The game keeps four enemy modules; spawning a
  fifth kind fails silently.
- Only an enemy-free room pulls a fresh type from `kFreshPool` (basic
  families, elites, Krauser human `0x39` types 0/1, Krauser mutated `0x39`
  type 2, Verdugo `0x2C`), at most **one** fresh module per egg. A hatch that
  places nothing falls back to loot. There is also a deliberate live-enemy
  cap (`kMaxAlive = 24`) plus the game's own per-room work pool; both make
  eggs fall back to loot rather than overcrowding a fight.
- **Bug fixed in `29f77e61`:** the first implementation spawned fresh
  `EmSetEvent` copies of room enemies. Once a room enemy had been created
  (and especially once killed, which records it in the death-bit table), the
  game refused those copies, so hatching died permanently for the room once
  its originals were all dead — exactly the user's first report ("killed all
  enemies at the start, no more spawns, loot still drops"). Reviving the
  list entries is the fix; do not regress to `EmSetEvent` copies for room
  enemies. Phone logcat after the fix showed remaining
  `Em set failed, Id = 15/36/39…` lines, which led to the module-aware
  picking above (blind rolls against four full module slots wasted most
  hatches). Diagnostic lines are tagged `EggSurprise:` in logcat.

Loot:
- Uses `SceAtCreateItemAt` from the standard enemy-drop pool, then converts
  the drop to the game's short-lived expiry: `disappear_timer = 6`
  (half-seconds = ~3 seconds, with the normal disappear effect) and clears
  any persistent room save record (`item_save`), freeing the vanilla save
  slot. Unpicked egg loot must never become a permanent room item or pile up
  in save slots; normal enemy drops are untouched.

Lit dynamite (added in `3927480c`, refined since):
- Model: Ganado dynamite archive entries `0xA2/0xA3` of module `0x12`,
  created with `SetWeapon`, thrown with the game's own `setBombThrow`.
  Module `0x12` is loaded on demand when a slot is free; with all four slots
  taken the outcome falls back to loot (seen in logcat as
  `dynamite skipped, no free enemy module slot`).
- Presentation (fixed in `4c059fc5` after the user reported an "unlit"
  dynamite): set `pEm_old = pPL` so BombThrow's ticking SE (`0x95` every 6
  frames) and explosion SE (`0x96`) play; apply the Ganado ignition
  treatment — `setEffAlways(0x10, 0x2D)` flame, `setEffAlways2(0x10, 0x2F,
  …)` smoke, `be_flag |= 2` (visible, which the per-frame emitters check),
  and ignition `SndCall(8, 0x94, …)`.
- Blast: patch 0291 marks egg dynamites in `Timer3` (`0xE66`); the
  `emWep_R1_BombThrow` hunk then blasts at **9000** instead of the normal
  5000, and the `PlBombHitCk` hunk grants the wider player reach (the game's
  6000-unit cap would otherwise swallow it) plus a wider full-damage ring
  (`lim = 4500`). Walls still block player damage via the existing
  `EatMgr.hitCheck`.
- Fuse history — the frame-rate trap: the game logic ticks at 30 fps, but
  the port's 60 FPS mode runs two game frames per display frame. The first
  dynamite used 180 frames expecting 60 fps and measured ~6 seconds in the
  owner's log. `4c059fc5` then used a randomized 9–30 frames (assuming
  30 fps); logcat proved that build ran at 60 fps (fuse 21 exploded 0.72 s
  later, fuse 28 after 0.95 s) and the user found it too fast. **Current**
  (`fc51ff61`): a frame hook measures live fps from `Frame_cnt` over wall
  time (default 30 until the first full second), and the fuse rolls
  **1.0–2.0 seconds converted at the measured rate** (30–60 frames at
  30 fps, 60–120 at 60 fps). The log line is
  `EggSurprise: dynamite lit (fuse N @ M fps) at (…)` — use it to verify the
  measurement on the phone. This build is **not yet phone-tested**.
- Spawn history: first at the splat spot, then "just in front" using the
  player matrix `+Z` column with `SatMgr.getFloor` + 200 — the user reported
  it landing on the ground they stood on, invisible. Logs showed spawns at
  the player's own Y (e.g. `y = -0`/`200` with floor at 0, 300 units ahead,
  buried in the player model). **Current:** forward is derived from the aim
  (player → splat direction, which is current at hatch time even if the
  player matrix is stale), **800 units (~8 m) ahead**, and **500 units
  (~5 m) above the floor**, so it visibly falls. Also not yet phone-tested.

Throw speed:
- While Egg Surprise is on, `PlGrenadeMove` is wrapped by
  `re4_egg_throw_begin/end` (patch 0291): the wep19 throw motion plays at
  double speed (release at motion frame 5, next-ready at 15/25/30), so eggs
  and grenades throw about twice as fast. Same idiom as the Rapid fire
  cheat; nested safely, restores the prior speed exactly, and is a no-op
  when Egg Surprise is off.

Verification for Egg Surprise: `port/tests/test_egg_surprise_sources.py`
(14 checks: hook order, white-egg gate, 40/40/20 roll, dynamite model/fuse/
ignition/spawn/big-blast, quick loot expiry, module-aware picking, revive
path, throw-speed doubling, briefcase deal, read cap, launcher switch).
Green CI runs: `48566417110` (`29f77e61`, revive fix), `48576991920`
(`3927480c`, dynamite + throw speed), `48587079898` (`4c059fc5`, short fuse
+ lit presentation + loot expiry), `48596411523` (`fc51ff61`, measured fuse
+ spawn). Phone-tested so far: hatching after clearing a room, dynamite
lighting/ticking sounds, and (negatively) the too-fast fuse and foot-level
spawn of `4c059fc5`. Still to test on `fc51ff61`: fuse really 1–2 s at the
phone's mode, visible in-front drop from height, hatch/loot/dynamite
balance, and switch OFF = vanilla eggs.

### 5. Weapon speed display

`WeaponId2ShotFrame` feeds the item/shop display. It previously used an
independent firing-frame roll, so the displayed value could change while the
real animation remained vanilla with Experimental Motion off. It now divides
by the same motion rate used by gameplay and returns the vanilla frame when
the experiment or fire-speed option is off. The seed log also only reports
fire/reload speed as active when Experimental Motion and the sub-option are
both enabled.

### 6. Room Capture (patch 0292) — purpose, mechanics, and pending phone run

> **2026-12-21 update:** extended to the features added since it was written; see "Room
> Capture v2" in `port/docs/unified-campaign.md`. In short: the journal header now copies
> every `config.txt` line (`CFG`) and lists the sidecars (`SIDE`), each room adds a
> `PLAYER` line, items log the disc and dealt values (`ITEM-FIN`), doors log the vanilla
> destination beside the dealt one (`DOOR ... vanilla ... actual`), and Egg Surprise and
> bouncy grenades log their outcomes (`EGG`, `GRENADE`). Weapon-stat and enemy-sound hooks
> were dropped because those runtime files live in the lower `libre4_platform` library and
> cannot link against the recorder in `libre4_main` (CI run 51076049879).
> `test_room_capture_sources.py` now has 10 tests, including the library-boundary guard.

**Why:** the enemy/item/door/merchant tables in this project were derived from
offline script reads. The owner-approved plan is to ground the next round of
work in one observed playthrough: first a completely vanilla run (all
randomizers OFF) so room scripts, gates, item placements, door arrivals, and
merchant behaviour are seen as the game itself does them; the capture then
also serves the later randomized verification run once promotions are built.
The run the user is about to do uses **cheats only** (Infinite Health,
Infinite Ammo, Leon speed 2x) and normal play — no skipping scripted fights.

**Mechanics:** `port/whole/runtime/room_capture.cpp` (registered in
`re4_gamehooks_obj`, declarations in `runtime/re4_runtime.h`, public header
`port/whole/include/re4_room_capture.h`). Patch 0292 hooks only existing
randomizer touch points and only reads: `EmSetFromList2`/`EmListSetAlive`/
`EmSetDie` (em_set.cpp), `readEmList` (stage.cpp), `SceCountEmAlive`/
`SceDestroyEm` matched-vs-counted (sce_com.cpp), item setup before the item
override (sce_at.cpp), door destinations after the door override with
Ashley-blocked handling (sce_at.cpp), enemy drops in all three paths
(em_sub.cpp), merchant stock/level snapshots on every `MerchantRoomInit`
return path and sell prices in `Merchant::buyup` (merchant.cpp), and
buy/tune transactions in `ss_shop.cpp` (buyItem, LvUpConfirm at the existing
tune-up log site). A per-frame poll (`re4_capture_frame`, via
`re4_add_frame_hook`) adds room enter/exit, the room's loaded ESL rows, room
save-flag words, item areas at room start, enemy module slots, enemy
alive/dead transitions, and peseta changes. Everything writes one journal,
`<data>/randomizer-capture.txt`, appended with a per-line sequence number,
rotating at 64 MB (`.1`, `.2`) like `runtime/log.cpp`; `CoreLog.writeReport`
packs it into the error report as `capture/randomizer-capture.txt` whenever
present. With `capture=0` (default) every hook returns immediately; the
recorder never writes game memory, never calls game functions, and never
rolls RNG, so it cannot change gameplay. If the journal file cannot be
opened, capture disables itself silently.

**Launcher:** checkbox in the True Randomizer section
(`RandomizerUi.java`), preference `capture` (default false), plus
`EnemyShuffle.captureEnabled/setCapture`: the switch persists in
`randomizer/capture.txt` and is mirrored into `config.txt` as `capture=1`
immediately, so a vanilla (no-deal) run started right after flipping it
already records. Dealt runs also snapshot `capture=` in the header written by
`writeConfigAndSeedLog`.

**Build/verification:** commits `d0fb8a33` (feature), `1ca6fa14` (compile
fixes from CI run 48624447856), `f8e3314b` (expect the journal's `__open_real`
stub in `port/whole/stubs-expected.txt`). Verified locally: full
`whole_prepare.py` chain, `port/tests/test_room_capture_sources.py` (6 tests:
observe-only hooks, count matched/counted, door destination recorded after
override, item setup before override, merchant snapshots/txs,
registration/default-off), `test_weapon_motion_sources.py`,
`check_path_case.py`, and `.harness/analysis/check_ui_java.py`. CI run
48628714099 is green (path cases, ARM32, ARM64, APK, artifact
16448945578, 26,087,205 bytes); no APK was installed by the agent. Two
pre-existing `eggSurprise` failures in `check_reliability_ui.py` reproduce on
the clean tree and are unrelated. **Not yet phone-tested:** the vanilla
capture run itself is the pending test.

**Exact run the user will do (give these settings; do not improvise):**
install the `f8e3314b` artifact; launcher: **Room Capture ON**, tap **Turn
Off** if a deal is active so all randomizers are OFF (vanilla); in-game
cheats Infinite Health + Infinite Ammo ON, Leon speed 2x; New Game, Leon
main story; play normally to the end (do not rocket through scripted waves —
let fights trigger); afterwards send the app's **error report** zip, which
contains `capture/randomizer-capture.txt` (plus `config.txt`/`seedlog.txt`
context under the data folder if asked).

**When the results arrive (next chat):** compile a room-by-room report for
enemies, items/keys, doors, and merchant from the journal plus the room
scripts (`port/tools/enemy_random_table.py` conventions): current
classification, rows dealt/protected, count gates observed, door
departure→arrival pairs incl. any entrance mismatch, item/key placements and
enemy drops, merchant stock/price/tune observations. Show proposed safe
promotions and get the owner's approval **before** changing any table/dealer;
then regenerate, retest focused rooms, and only then do the randomized
verification capture run. Door evidence here is still not a solvability
proof (see limitations below).

## Verification status

At commit `ea4b3350`, these actually passed:

- `python3 port/tools/check_path_case.py`
- Full `port/tools/whole_prepare.py` patch chain
- The established 13-check randomizer regression set
- The new stand-in archive regression
- Focused experimental enemy-sound planner, native parser/budget, and OFF
  hash-baseline checks
- GitHub Actions run `48355326004`: path cases, ARM32 and ARM64 native builds,
  APK assembly, and artifact upload

For Egg Surprise at `fc51ff61` (2026-12-10), these actually passed:

- `python3 port/tools/check_path_case.py`
- Full `port/tools/whole_prepare.py` patch chain (twice, fresh trees)
- `port/tests/test_egg_surprise_sources.py` — 14 tests OK
  (`RE4_WHOLE_TREE` pointed at the freshly prepared tree)
- `port/tests/test_weapon_motion_sources.py` — OK
- GitHub Actions run `48596411523`: path cases, ARM32 and ARM64 native builds,
  APK assembly, and artifact upload (`CubeEvil4-core-debug-apk`, 26,071,969
  bytes). No APK was installed by the agent.

For Room Capture at `f8e3314b` (2026-12-10), these actually passed:

- Full `port/tools/whole_prepare.py` patch chain (patch 0292 applies cleanly)
- `port/tests/test_room_capture_sources.py` — 6 tests OK
  (`RE4_WHOLE_TREE` pointed at the freshly prepared tree)
- `port/tests/test_weapon_motion_sources.py` — OK
- `python3 port/tools/check_path_case.py`
- `.harness/analysis/check_ui_java.py` — compiles cleanly
- GitHub Actions run `48628714099`: path cases, ARM32 and ARM64 native builds,
  APK assembly, and artifact upload (`CubeEvil4-core-debug-apk` 16448945578,
  26,087,205 bytes). The two earlier runs for this feature failed first on
  compile errors (`48624447856`) and then on the unexpected `__open_real`
  stub (`48626814731`); both causes were fixed in `1ca6fa14`/`f8e3314b`.
  No APK was installed by the agent; the capture run is not yet phone-tested.

Earlier merchant-save failures in the local audit were caused by a stale or
incorrect prepared fixture. The same audit passed when supplied with the fresh
`whole_prepare` tree. Do not patch fixtures to make them agree; regenerate
them from the current source.

No APK was installed by the agent. Phone testing remains required for the
merchant changes, weapon motion/display changes, stand-in sound fix, the
reported audio loop, and **Egg Surprise** — specifically the untested
`fc51ff61` measured-fuse/in-front-spawn build (see the Egg Surprise history
above for what earlier builds proved and disproved).

## Immediate next steps

0. **Room Capture run (owner, pending):** install the `f8e3314b` artifact
   (run 48628714099). Launcher: tick **Room Capture**, tap **Turn Off** so all
   randomizers are OFF (pure vanilla). Cheats: Infinite Health + Infinite
   Ammo ON, Leon speed 2x. New Game, Leon main story, play normally to the
   end (let scripted fights happen). Then send the app's error-report zip —
   it must contain `capture/randomizer-capture.txt`. **Next chat:** compile
   the room-by-room enemies/items/doors/merchant report from that journal
   plus the room scripts, and propose safe promotions for owner approval
   before changing any table. See "Room Capture (patch 0292)" above for the
   full mechanics and the exact settings.
1. Test the current artifact on the phone with a **New Game**:
   - the merchant retail shelf replacement and revisit/save behaviour;
   - weapon firing/reload display and actual animation with Experimental
     Motion both OFF and ON;
   - seed `284203` with Wesker and the exact options used in the report;
   - **Egg Surprise** (NEW GAME, switch ON): 10 white eggs in the case. Kill
     all enemies in the first room, then throw — hatches must keep working.
     Throw in an enemy room (loaded revives), an empty room (fresh pulls
     incl. Krauser human/mutated and Verdugo), and check unpicked loot
     vanishes in ~3 seconds. Throw repeatedly for the lit dynamite: it must
     drop visibly ~8 m in front of you from above the floor, burn/tick, and
     explode after 1–2 real seconds; confirm with logcat
     (`dynamite lit (fuse N @ M fps)`, then `dynamite exploded`) and note the
     phone's FPS mode. Finally switch Egg Surprise OFF, regenerate, and
     confirm vanilla eggs/grenades (normal throw speed, no hatches).
2. If the loop remains, reproduce it in one room, switch the same save/room
   between Leon and Wesker if possible, note whether it starts at room entry
   or after a specific enemy action, and capture fresh logcat without first
   generating a new seed.
3. Continue broader phone playtesting: priority enemy sounds ON/OFF in the
   recorded r100/r101/r111 cases, merchant save/revisit behaviour, drops,
   briefcase edge cases, and full randomized runs.
4. Keep this document, the `2026-12-03-randomizer-modes-deep-audit` addendum,
   the experimental enemy-sound spec, and the foundations guide aligned when
   their behaviour changes. Treat dated plans and room-test logs as history.

## Important limitations still open

- A complete randomized game has not yet been proven playable on a phone.
- Experimental enemy sounds have not yet received sufficient phone testing.
- Door checks are graph checks, not proof of physical portal placement,
  scripted jumps, Ashley segments, battle balance, or full progression.
- There is no independent enemy master toggle yet.
- Plaga and Shield options are host-HP multipliers, not true Plaga emergence
  or shield-resistance mechanics.
- PC seed-for-seed parity and hidden PC formulas are not claimed.
- Extra modes and non-US discs are not equally verified.
