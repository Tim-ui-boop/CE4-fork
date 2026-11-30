# CubeEvil4 True Randomizer — Current Status and Handoff

Date: 2026-11-29  
Audience: the next AndroidHarness chat and the player  
Companion references: `re4-enemy-engine-internals.md`, `re4-item-merchant-internals.md`, `re4-room-door-internals.md`, `pc-randomizer-deep-reference.md`, and `../docs/superpowers/specs/2026-11-29-true-randomizer-design.md`.

---

## 1. Latest verified build

- **Game branch:** `true-randomizer`
- **CI mirror:** `ci/true-randomizer`
- **Commit:** **`3f0e6fc3`** — `Key items, full PC settings, and redesigned per-randomizer settings UI`
- **GitHub Actions run:** **`46459724333`** — **Success** (ARM32 and ARM64 native cores plus APK)
- **Artifact:** `CubeEvil4-core-debug-apk`
- **Artifact ID:** **`15399035972`** (about 24.7 MB)
- **Base branch:** originally `feature/enemy-module-guard` at `4fd61010`
- **Current worktree:** clean except the harness's own untracked `.harness/` analysis folder

Use this build, not an older one. Install `app-core-debug.apk` from the artifact ZIP, choose settings and a seed in the launcher, tap **Randomize Now**, then start a **New Game**.

`master` remains documentation-only. Do not install an APK built from `master`.

## 2. Working rules and user preferences

- The player is not a programmer and has no PC. Explain changes in plain language and perform technical steps directly.
- Do not install APKs on the user's phone. Push to GitHub Actions and let the user install and playtest.
- Verify before every commit. Check patch application, C++ compilation, Java compilation, offline tests, and the final CI result.
- `master` is for documentation. Game changes belong on `true-randomizer` and its CI mirror.
- Avoid subagents unless the user explicitly allows them.
- Offline models prove reachability and compilation, not real cutscene behavior, collision geometry, or device-specific crashes. The final check is always a real-phone playtest.

## 3. Current launcher design

`MainActivity.randomizerSection()` now mounts `RandomizerUi.attach()` instead of displaying hundreds of controls in one long list.

The main randomizer page has:

1. **PC Default / PC Normal / PC Hard** preset buttons.
2. Six per-randomizer settings buttons in a two-column grid with ON/OFF badges:
   - Enemies
   - Merchant
   - Weapons & Gameplay
   - Briefcase
   - Items & Key Items
   - Doors & Rooms
3. **Guide — What Each Setting Does**, a plain-language explanation page.
4. A large **Randomize Now** button.
5. **Seed** input and **Roll** directly beneath Randomize Now.
6. **Turn Off** and a live status line.

A successful deal writes:

- `<data>/randomizer/config.txt`
- `<data>/randomizer/items.txt`
- `<data>/randomizer/doors.txt`
- `<data>/randomizer/seedlog.txt`
- Enemy-list sidecars under `<data>/randomizer/enemies/`

The seed log contains the chosen settings, key-item locations, bonus enemy drops, and door links. Turn Off removes the active sidecars/config so the game reads the original disc again.

## 4. What each randomizer currently does

### 4.1 Enemies

- Deals all eight story ESL files from the player's GameCube disc.
- Keeps protected story/script rows and the four-enemy-module-per-room budget.
- Random HP with selectable ranges: Low (50–100%), Normal (70–135%), High (100–200%).
- Progressive HP scaling for Castle and Island.
- Safe Village Square (`r101`) and Safe Luis Cabin (`r11c`).
- Plaga, helmet, and shield percentages, with helmet priority over plaga.
- Plaga HP multiplier (1.5x or 2x) and shield HP multiplier (2x or 3x).
- Large pool of Ganado families, elites, variants, and bosses, plus opt-in Dogs (`0x22`), Novistadors (`0x2D`), Spider Plagas (`0x25`), and Saddler (`0x3F`). Experimental entries remain opt-in.
- Patch `0260` lets Regenerators/Iron Maidens honor dealt HP across their weak points.

### 4.2 Merchant

- Hooks retail, cleared-game, and debug `MerchantRoomInit()` paths, including the early return added by retail patch `0187`.
- Randomized buy prices and tune-up prices using Low, Normal, High, or Chaotic ranges.
- Separate toggles for weapon/part prices, upgrade prices, case/vest prices, and herb/grenade/map prices.
- Adds randomized early stock (4, 8, or 12 items, split between weapons and gear).
- Optional early tune-ups or Full Shop with all guns and all non-empty upgrade tables.
- Idempotent stock/level helpers prevent room transitions from duplicating stock, restocking bought items, or clearing purchase state.

### 4.3 Starting Briefcase

- Random case size S/M/L/XL or a forced size.
- One or two loaded starting firearms, matching ammo, healing, grenade, and optional random starting pesetas.
- Grid-fit validation before a loadout is written; items are packed largest-first using the actual case index (`caseId - 0x7C`).
- Prevent two weapons of the same class and/or force a handgun.
- Weapon-class pool toggles: Handguns, Shotguns, Rifles, TMP, Magnums, Mine Thrower.
- Every starting firearm gets a loaded magazine. Starting pesetas are applied after the game's normal zeroing step.

### 4.4 Weapons and gameplay rules

- Random Firepower upgrade curves with Low/Normal/High growth, capped at 99.9. Basic Handgun Lv1 stays 1.0.
- Random Magazine Capacity upgrade curves, capped at 250 and keyed by `weapon_no` so stock/scope variants match. Endless ammo (`0x8000`) is preserved.
- Random Firing Speed with an animation-safe frame clamp so firing cannot exceed the recoil animation.
- Knife damage multiplier from 1x to 5x.
- Optional 250-round ammo stacks and stackable grenades (10) / Rocket Launchers (5).
- Leon and Ashley starting HP choices.
- Merchant and Examine screens use the same randomized stats as actual gameplay.

### 4.5 Items, supplies, enemy drops, and key items

- Randomizes ordinary world supplies and all dynamic container drops (`0x1001`–`0x1005`).
- Optional crate-snake replacement.
- Enemy drops use verified live ESL records and PC-style exclusion rules.
- Eight bonus weapon/treasure drops per deal from live non-scripted enemy slots.
- Optional starting-weapon ammo bias, configurable peseta ratio, and ammo quantity scaling.
- Key Item Randomizer moves these 12 progression keys into verified pre-gate pickups/crates (or eligible live enemies when enabled):
  - Insignia Key `0x3B`
  - Round Insignia `0x3C`
  - Old Key `0x8B`
  - Castle Gate Key `0xA7`
  - Gallery Key `0xA3`
  - Lion Ornament `0x6F`
  - Goat Ornament `0x6E`
  - Queen's Grail `0x7B`
  - Dynamite `0x82`
  - Key to the Mine `0x8D`
  - Freezer Card Key `0x83`
  - Emergency Lock Card Key `0x74`
- Each old key slot gets a supply/treasure replacement, avoiding duplicate keys.
- Exact moved-key locations are listed in `seedlog.txt`.

### 4.6 Doors and rooms

- Uses degree-preserving whole-room bijections on nine verified open, key-free, script-free bidirectional rooms:
  - Two-door: `r103`, `r107`, `r10a`, `r20f`, `r30e`
  - Three-door: `r109`, `r119`, `r20c`, `r31d`
- Randomizes room assignments and doorway orientation while preserving the campaign's connected components.
- Optional Same-Stage Only mode.
- Keeps silent `cDvd::DiscChange()` active because Android swaps Disc 1 and Disc 2 instantly in the background; suppressing it breaks cross-stage room loads.
- Ashley distance bypass and backward ESL reload remain enabled when doors are active.
- Works with the 12-key item pool because none of those nine permuted rooms is used as a cross-chapter key destination.

This is deliberately not the PC randomizer's full door graph. The restricted room set is what currently has an offline zero-softlock proof.

## 5. Important root causes already fixed

- **Merchant did nothing on retail discs:** patch `0187` returns early in `MerchantRoomInit()`. The randomizer now runs on that path too.
- **Merchant restocking/duplication:** random stock/levels are added idempotently instead of repeatedly on every room entry.
- **Tactical Vest ID:** correct ID is `0xFE`, not `0xA9` (Village Treasure Map).
- **Full Shop had no upgrades:** `level_r329` is empty. All 21 non-empty level tables are now included.
- **Briefcase money reset:** starting pesetas were wiped by `gameInit()` immediately after inventory creation; now applied after that reset.
- **Second starting gun empty:** every starting weapon now receives a magazine.
- **Case packing:** actual case index and largest-first packing are used.
- **Items re-randomized on container/enemy triggers:** each ITA record is marked once per room load using `pad2[0]` bit `0x40`.
- **Script crashes and Ashley/Mercenaries contamination:** `pl_type == 1`, extra modes, hanging/special items, key/script items, and `SceAtItemModelPtr` rooms (including `r31c`) are protected.
- **Cross-room item model memory pressure:** missing local models use vanilla light-pillar effects rather than dummy-cube objects.
- **Enemy drops corrupting ITA flags or filling saved-item storage:** synthesized drops use the normal `RandomItemSet` branch and a non-`item_save` pool (ammo, healing, grenades, pesetas).
- **Guessed enemy drop indices:** replaced with live GameCube ESL scanning.
- **Cross-disc hangs:** silent disc switching was restored.
- **Door softlocks:** unrestricted swaps across eight disconnected components and one-way/Ashley/key rooms were replaced by graph-isomorphic room bijections. `r212`, `r216`, `r317`, and `r321` were explicitly excluded after script review.
- **32/64-bit seed differences:** config seeds are parsed as unsigned 64-bit values.

## 6. Build history

| Change | Commit | Verified CI run / artifact |
|---|---|---|
| Initial four True Randomizer stages compiled | `275abb66` | Run `46202865591`, artifact `15286917280` |
| Merchant/item/door/briefcase root-cause fixes | `daa0af26` | Run `46258734414`, artifact `15309134133` |
| Seven deep-audit fixes | `484afba3` | Run `46262162476`, artifact `15310568840` |
| Weapon stats and PC gameplay/shop options | `a030e288` | Run `46273779869`, artifact `15315293730` |
| Key items, remaining settings, redesigned UI | `3f0e6fc3` | Run `46459724333`, artifact `15399035972` |

Useful documentation commits on `master`:

- `faa37a61`: four deep engine/PC references.
- `50fc84ad`: retail Merchant and silent cross-disc findings.

## 7. Verification already performed

For the latest changes:

- Patches `0261`–`0265` applied with `--fuzz=0`.
- `clang++` passed on all four randomizer runtime `.cpp` files with `-Wall -Wextra -Werror`.
- `clang++` passed on all nine touched game `.cpp` files in LP64 configuration.
- `javac` passed for all eight randomizer Java classes.
- `test_p1_cpp.py`: native 100-seed C++ test passed.
- `check_true_fixes.py` passed, including:
  - 500 Briefcase loadouts with grid packing, force-handgun and duplicate-kind checks.
  - 100 WeaponStats deals.
  - 100 Merchant deals.
  - 100 Item deals against real big-endian GameCube ESL records.
  - Exactly 12 distinct moved progression keys per tested seed.
  - 200/200 DoorShuffle seeds proven graph-isomorphic.
  - Full campaign walk with 106/106 rooms and all key items reachable.
- `check_deal_and_show.py` confirmed the new UI mounts the real deal and spoiler-log flow.
- GitHub Actions run `46459724333` completed successfully.

## 8. What is not proven or not yet complete

- The newest build still needs a real-phone playtest. In particular, the previous user report that key items did not move was addressed in code, but it has not yet been confirmed on-device.
- Key Randomizer intentionally covers 12 progression keys, not every key-like/story item. Ashley-specific and script-sensitive items remain protected/vanilla.
- Door randomization is intentionally limited to nine safe rooms; it is not the PC version's complete door system.
- Reload Speed is still vanilla. Randomized Firepower, Capacity, and Firing Speed are implemented; reload-speed randomization is a future option.
- Merchant adds randomized early stock rather than replacing every vanilla stock table per chapter.
- Phase 2 enemy work is partial. Dogs, Novistadors, Spider Plagas, and Saddler are opt-in pool members; the full PC animal/trap expansion and deeper per-enemy tuning remain future work.
- The earlier low-priority issue with some Leon/Ashley models and Ganado weapons disappearing was deliberately left alone.
- PC-only DLL features (knife parry, custom sideload tricks, PC-only enemy modules/assets) are not portable as-is.

## 9. Recommended next playtest

1. Install the artifact from run `46459724333` and deal a fresh seed with all desired systems enabled.
2. Start a New Game and check the rolled case size, guns, loaded ammo, healing/grenade, and starting pesetas.
3. Visit the first Merchant (`r104`) and check randomized stock, buy prices, tune-up prices, and upgrade availability.
4. Read `seedlog.txt` for the moved Insignia Key and confirm it is collectible at the listed location. Check another Castle/Island key if convenient.
5. Check world pickups, crate/barrel drops, enemy drops, and any bonus weapon drops listed in the log.
6. Enable Doors and traverse several shuffled doors in both directions, including a Village/Castle ↔ Island transition if the seed allows it.
7. If anything fails, report the seed, room, exact symptom, and `seedlog.txt`; logcat is useful for crashes or a refused seed.

## 10. File map for the next chat

### Launcher / Java

- `port/android-decomp/app/src/main/java/com/ast/re4decomp/RandomizerUi.java` — new hub, settings pages, guide, Randomize Now, seed/roll
- `MainActivity.java` — mounts `RandomizerUi.attach()`
- `EnemyShuffle.java` — enemy pool, HP/ratio/safety rules, shared config and seed log
- `MerchantShuffle.java` — stock, price ranges, category toggles
- `BriefcaseShuffle.java` — grid-packed starting loadout and weapon pool
- `WeaponStatsShuffle.java` — weapon/gameplay settings
- `ItemShuffle.java` — supplies, live ESL drops, 12-key relocation
- `DoorShuffle.java` and `DoorCatalog.java` — safe room bijections and verified door coordinates

### C++ runtime

- `port/whole/runtime/randomizer_config.cpp` — config loading, 64-bit seed parsing, merchant price scaling
- `randomizer_items.cpp` — once-per-room item overrides, supply/crate/drop pools, key overrides
- `randomizer_doors.cpp` — door override table and logging
- `randomizer_weapons.cpp` — power, capacity, firing speed, stacks, knife, start HP
- `re4_runtime.h` — runtime declarations

### Game patches

- `0260-regenerator-esl-hp.patch`
- `0261-true-briefcase-loadout.patch`
- `0262-true-merchant-randomizer.patch`
- `0263-true-item-randomizer.patch`
- `0264-true-door-randomizer.patch`
- `0265-true-weapon-stats-and-gameplay.patch`

### Offline checks

- `.harness/analysis/test_p1_cpp.py`
- `.harness/analysis/check_true_fixes.py`
- `.harness/analysis/check_deal_and_show.py`
- `.harness/analysis/gc_survey.json`
- `.harness/memory/randomizer-handoff.md` — chronological research and implementation notes

## 11. How to resume without repeating work

1. Read this document and `.harness/memory/randomizer-handoff.md`.
2. Treat `3f0e6fc3` / run `46459724333` / artifact `15399035972` as the current baseline.
3. Do not redo the completed implementation or rebuild unchanged code.
4. Start with the user's playtest results. If a problem remains, reproduce it from the exact seed and inspect the relevant room/ITA/ESL/script before editing.
5. Keep future changes on `true-randomizer` and `ci/true-randomizer`; verify locally, push, and watch CI. Documentation can go to `master` with `[skip ci]`.
