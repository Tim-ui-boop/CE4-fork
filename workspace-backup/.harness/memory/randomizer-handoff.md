> **2026-12-09 historical-file notice:** this topic file is a long chronological
> record and is no longer the current-status source. Read `.harness/memory.md`
> and `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md` first.
> Do not revive removed PC-style spine door work or old formats from below.

cat capture.** Background logcat process 7 wrote `.harness/cutscene-log.txt` while the user
reproduced. The game process (PID 16305) emitted **no** native `re4`/`RE4Core` lines at all after
18:25; only activity/battery lines at 19:04. `CoreLog.java:33-46` documents that this game writes
core lines to `logs/core-log.txt` without logcat on some devices and has an in-game switch for the
error log. Next step depends on the user pasting `core-log.txt` or enabling the error log and
reproducing again. Do NOT assume the randomizer is the cause from this evidence.

**Cutscene research verdict.** The opening car/video-call scene is `src/st1/r120.cpp:63-101`, with
no dealt enemies (`room-debug.txt` has no r120 section) and `EvtReadExec(...,0,...)` — no enemy
module. Leon's cutscene body comes from the player archive via `PlReadModule`
(`read.cpp:78-80,578-706`), **not** the four enemy module slots, so freeing enemy modules cannot
restore his model. The real enemy-module coupling is `EvtReadSub` borrowing one specific module's
archive (`event.cpp:2327-2353`); r100 reserves that id (0x12) and the dealer keeps ≤4 kinds.
Free/respawn hooks are high risk and would not fix a missing pl00 model.

**Krauser preview investigation.** `preview()` and `dealRooms()` call the same `makePlan()` with the
same seed/options/ratios (`EnemyShuffle.java:268-275`). `check_preview_deal.py` compared report
claims to written id-0x39 rows across 120 seeds: **0 mismatches** after fixing the test's own
duplicate-room bug (r20d appears in two lists). The reported mismatch is therefore most likely the
game not reloading a same-group ESL until a new game or a higher group transition, not a false
preview. (Original over-budget report hypothesis was not reproduced.)

**Delivered UI change.** Removed the read-only Preview button; the Deal button now reads
`randomizer/enemies/enemies.txt` after a successful deal and opens a scrollable dialog with the
actual result plus pool note. Spec `docs/superpowers/specs/2026-11-28-deal-and-show.md`. Check
`check_deal_and_show.py` is green; 64-seed, 43-seed stress and whole_prepare green. Pushed
`656d45d4` to both branches; CI pending at handoff time.

**Still needed from user:** `logs/core-log.txt` (or error log enabled) from the failing cutscene,
plus the seed/toggles if they want settings reviewed. The game's settings folder is app-private and
cannot be read from the workspace.

CI for `656d45d4` finished green: run **46143649577** (run 180), all 17 steps success, artifact
`CubeEvil4-core-debug-apk` id **15262443447** (~24.6 MB). User installs and playtests themselves.
The background logcat capture (job 7) was stopped after saving `.harness/cutscene-log.txt`; restart
it if the user reproduces with the error log enabled.



## 28 Nov 2026 (chat6, core-log diagnosis) — parts pool + two heavy IDs (77db045a)

**User attached** `.harness/attachments/1128-193027-dea6c06b-core-log.txt`. At 19:04:47 in r100:
`Event::ExePacket_SetOm : om set failed`, three `Event::GetMod : mod failed[pl0000]`,
`ExePacket_Mot/Mot/Pos` failures; earlier repeated `ModelInit()  Parts allocate was failed`.
Root cause: the room's `cParts` pool is exhausted by the randomized cast, so `SetObj18` fails,
`SetMod("pl0000")` at `event.cpp:921` is never reached, and the cutscene has no Leon model and
stalls. NOT the four enemy module slots — freeing those would not restore pl00. `game.cpp:383-393`
already doubles ModInfoMgr/PartsMgr under `DBG_APP_USE_DBMEM`.

**Also found** the 25 Nov "shotgun/laser crash" the user remembered: plan
`docs/superpowers/plans/2026-11-25-all-rooms-enemy-randomizer.md:169-183`, commit `d3998c8a6ab...`
— Krauser `0x39` + Regenerator/Iron `0x36` exhausted cParts, shotgun had no parts, laser sight
dereferenced null in `cObjWep::drawLaserSight`. The `HEAVY_IDS` one-per-room cap was the
conservative response; no per-id `nParts` survey exists.

**Delivered:** patch `0259-randomizer-parts-pool.patch` doubles ModInfoMgr/PartsMgr when
`re4_randomizer_enemy_active()` (all rooms, randomizer only; vanilla unchanged). Dealer now allows
`MAX_HEAVY=2` distinct heavy IDs, with El Gigante `0x2B` exclusive, keeping four-module budget,
`massiveUsed`, `eliteModuleUsed`, counted/alias and all story/merchant rules. Test caught and fixed
a regression where 0x2B could share a room with another heavy (`heavyFits()` helper).

**Important implementation trap:** patch 0259 must be line-count neutral — adding a line at
game.cpp:292 shifts a recorded byte-view site at old line 1029 outside its ±40 search window and
`whole_prepare` fails. The extern declaration was appended to an existing line instead.
`check_parts_patch.py` runs whole_prepare from the case-sensitive `$HARNESS_SCRATCH/ce4case`
with its output also on that case-sensitive filesystem (a workspace `--out` fails the
src/tools-vs-src/Tools check).

> OBSOLETE since f8ab7924 (2026-12-02): `src/Tools` was renamed `src/tools_rel`, so no tracked
> paths differ only in case. `check_parts_patch.py` now runs `whole_prepare.py` from the normal
> clone and passes there; do not recreate `ce4case`.

**Verified:** 18 offline checks green (incl. new `check_parts_patch.py`, `check_heavy_two.py`,
`check_deal_and_show.py`), 64-seed suite with updated heavy bound, 43/43 stress, whole_prepare into
`ce4final`. Pushed `77db045a` to both branches; CI pending at handoff time.

**User still must:** install, re-deal, test the opening codec cutscene and a two-heavy room while
aiming the shotgun. If `Parts allocate was failed` returns, revert the Java relaxation and keep
the patch.

CI for `77db045a` finished green: run **46151549943** (run 181), all steps success, artifact
`CubeEvil4-core-debug-apk` id **15266430147** (~24.6 MB). User installs and playtests themselves:
opening codec cutscene must show Leon, and a two-heavy room must not crash when aiming the shotgun.



## COMPREHENSIVE HANDOFF — end of 28 Nov 2026 (chat6)

### Goal and standing rules
Offline item + room + enemy randomizer for CubeEvil4 (RE4 G4BE08 GameCube decomp on Android). Work
in `CE4-fork`; user is Tim-ui-boop/CE4-fork. Branches `feature/enemy-module-guard`
(working) and `ci/enemy-module-guard` (workflow builds master and ci/**). Artifact name
`CubeEvil4-core-debug-apk`. User: NOT a programmer, no PC, plain language; agent does all technical
steps and **never installs an APK on the phone** — user installs and playtests. Build only via
GitHub Actions.

### Design decisions that must not be re-litigated
- Offline data patching via sidecars, not runtime hooks: lets us validate a seed before play.
- Doors/items: PC-style main path from r100 + pair-swap deal, forward-walk proof written to
  `randomizer/doors.txt`. Items cross chapters freely; variety via real pool deal.
- Kept/reserved rooms are leaves in the plan. Only r11b/r10f/r208 are kept; r30a/r309 are shuffled.
- Enemies: 4 module slots per room, one basic family + one id per pool member per room, `set` reset
  to 0 on a new id (motion archives), ≤4 distinct ids, script-owned rows stay vanilla id.
- Scripts that read identity/call Ganado-only virtuals cannot be safely randomized; promoting them
  needs a per-row audit. No engine-level Ganado dispatcher (researched and rejected).

### What shipped this session (all verified, CI green)
- `f4106f02`: general special-TYPE guard in `appearanceOnly()` — any disc TYPE outside
  `variantTypes(id)` keeps that byte; r11c keeps only Luis's 0xC8 byte-exact, nine attackers get
  safe look changes. Root cause of the old cabin hang: Luis is id 0x13 TYPE 0x06, not `set`.
- `c4cb8dfa`: merchant figures (id 0x13/0x14/0x1E + TYPE 0x06, e.g. r10f 0x3D/0x49 outside Mendez)
  now protected — the old `id == 0x18` guard missed them; 89 SPAWN rows promoted in village/castle.
- `4ed693ac`: 36 island SPAWN rows promoted in r300/r303/r304/r305/r306/r30b/r30d/r30e/r316/r321.
  Total 125 promoted rows. Island had no SPAWN rows at all before.
- `656d45d4`: read-only Preview button removed; Deal button shows the result read from written files.
- `77db045a`: patch 0259 doubles model-info/parts pools when a dealt list is active (all rooms,
  vanilla untouched); two heavy IDs per room.
- `0bef1ae9` (current tip): El Gigante limited to **one dealt unit per room** (user's clarification:
  it is about in-game size), but other heavy IDs may join him; patch 0259 multiplier raised 2x→4x
  because r100 still logged `Parts allocate was failed` / `mod failed[pl0000]`.

### Current build (NOT installed by the agent)
Tip `0bef1ae9`; CI run **46160008784** green; artifact **15268594951** (~24.6 MB). User to install,
re-deal, then verify: opening codec cutscene shows Leon, models/weapons (rocket, shields) are back,
two-heavy rooms don't crash, only one Gigante per room.

### Hard-won debugging facts
- Two past crashes had the SAME root cause: r100 codec cutscene `Event::ExePacket_SetOm : om set
  failed` + `mod failed[pl0000]`, and the 25 Nov shotgun/laser crash (`cParts` exhausted → shotgun
  had no parts → null matrix in `drawLaserSight`). Both are the room's `cParts` pool, NOT the four
  enemy module slots. Freeing slots before cutscenes would NOT help: pl00 comes from the player
  archive (`PlReadModule`), while room scripts borrow an enemy module's archive (`EvtReadSub`).
- `game.cpp:383-393` sizes ModInfoMgr/PartsMgr; the game already doubles under `DBG_APP_USE_DBMEM`.
  Patch 0259 must be **line-count neutral** at game.cpp:292 — adding a line shifts a recorded byte
  view at old line 1029 outside its ±40 window and `whole_prepare` fails. Declaration was appended
  to an existing line.
- OBSOLETE since f8ab7924: `whole_prepare` no longer needs a case-sensitive copy. `src/Tools` is
  now `src/tools_rel`, so it runs in the normal workspace (this entry described the old limit).
- Krauser "preview said he appears but he didn't in play": preview and deal use the same `makePlan`;
  `check_preview_deal.py` compared report text to written id-0x39 rows over 120 seeds, 0 mismatches.
  Likely the game needs a new game/higher list-group transition to reload a same-group ESL.
- Merchant outside Mendez is a villager in TYPE 0x06 clothes, not id 0x18.
- r11e/r224 already contain TWO vanilla 0x2B script rows; count only newly dealt Gigantes when
  testing the one-unit limit.
- Missing Leon/Ashley models and carried weapons in build 77db045a: log still showed parts failures;
  raise randomizer multiplier to 4x. If they still vanish after 0bef1ae9, next suspect is
  fragmentation in `cModel::makePartsList`/`createSequential` (needs contiguous parts), not the deal.

### Verification gate (run from workspace root)
18 offline checks: `check_enemy_java`, `check_enemy_rooms`, `check_script_spawns`, `check_new_spawns`,
`check_module_guard`, `check_ashley_slot`, `check_dealt_muted`, `check_trader_untouched`,
`check_count_alias`, `check_count_gate`, `check_count_deal`, `check_speed_cheat`,
`check_readem_flags`, `check_special_fields`, `check_parts_patch`, `check_heavy_two`,
`check_deal_and_show`, `check_preview_deal`. Plus `run_all_lists.py` (64 seeds), `stress_all_on.py`
(43 seeds), and `whole_prepare.py` from `ce4case`. All green at handoff.

### Next chat, in order
1. Ask the user for the playtest result of artifact 15268594951 (cutscene, models/weapons, Gigante).
2. If parts failures return: consider reverting the two-heavy relaxation (keep 0259) before raising
   the multiplier again; investigate fragmentation.
3. If models/weapons are fixed, resume content work: more audited SPAWN rooms, r101 late rows
   0x3c-0x46, and richer heavy variety only after a parts-cost survey.
4. Docs are in `port/docs/enemy-randomizer-foundations.md`, `enemy-room-architecture-research.md`
   and `docs/superpowers/{specs,plans}/`. Logs/handoffs in `.harness/memory/`.



## 28 Nov 2026 (final) — docs mirrored to master

The user asked to update docs on master too. Master was at `64ed185a` and lacked the whole
`docs/superpowers/` tree plus the newer enemy docs. Copied **17 documentation files only** from
`feature/enemy-module-guard` onto master (specs, plans, `enemy-randomizer-foundations.md`,
`enemy-room-architecture-research.md`, `offline-enemy-randomizer.md`); no code or sidecar rules.
Committed on master as `bdda2045` ("Bring enemy randomizer docs up to date on master", 1444 lines
added) and pushed. Clone switched back to `feature/enemy-module-guard` afterwards. CI run
**46161777220** on master and **46161373321** on ci/enemy-module-guard were in progress at that
moment; check their conclusions before claiming green.

Both CI runs finished green: ci/enemy-module-guard docs commit `e0e7ed4d` run **46161373321**
success; master docs commit `bdda2045` run **46161777220** success. Code tip remains `0bef1ae9`
with artifact **15268594951** — the later commits were documentation only, so the playable APK is
unchanged. Clone is back on `feature/enemy-module-guard`.



## 29 Nov 2026 (install failure) — versionCode fix (5271b101)

User could not install the new build; "package appears invalid". They confirmed they used the
**master** artifact from run 46161777220 (bdda2045, artifact 15270163207). Master has no
`signingConfigs` and its workflow does not pass `-Pre4.versionCode`, so that APK is debug-signed
with versionCode 124 — impossible to install over the installed app (`dumpsys package`:
versionCode **6336**, permanent signature). **Master builds are docs-only, not playable.**
The correct builds come from `ci/enemy-module-guard` (permanent key, signing step).

Second issue: installed versionCode 6336 was higher than the CI builds from the 4000+count formula
(6330-6333), so even the correct CI artifacts would be treated as downgrades. Changed
`.github/workflows/android.yml` to `VERSION_CODE=$((10000 + COUNT))` (new build ~12334), keeping
the permanent signing key. Test `.harness/analysis/check_version_code.py` RED at 4000, GREEN at
10000. Committed `5271b101`, pushed to feature and ci branches; CI run pending at handoff.
Next artifact from the new CI run is the one to install; extract `app-core-debug.apk` from the zip.

CI run **46170018601** for `5271b101` finished green. New installable artifact
`CubeEvil4-core-debug-apk` id **15273860643** (~24.6 MB), versionCode ~12334, permanent signature.
This is the APK the user should install (extract `app-core-debug.apk` from the zip). Game code is
unchanged from `0bef1ae9`; only the CI versionCode formula changed. Master's artifact
15270163207 must never be used for installation.


## 29 Nov 2026 (late) — enemy family variety + cabin siege, built and pushed

Approved spec `docs/superpowers/specs/2026-11-29-family-variety-and-cabin-enemies.md` and plan
`docs/superpowers/plans/2026-11-29-family-variety-and-cabin-enemies.md`. Branch
`feature/enemy-module-guard` and CI mirror `ci/enemy-module-guard` now at **4fd61010** (four commits
from 5271b101: f9987cb2 second options word, 60d250cd 21 variants, 66f4dd43 cabin, 4fd61010 review
fixes). Master remains docs-only; never install master's APK.

- 21 appended pool entries: 19 family variants (village/castle/island looks, each forces one weapon
  bit + helmet bit 9 via a `FORCE_WEAPON` array and `FORCE_WEAPON_CLEAR`), plus two experimental
  toggles OFF by default: Novistador `0x2D` types `{0,2}` and real Mendez boss `0x35` type `{0}`,
  OPEN rooms only, `0x35` added to HEAVY_IDS. 15 high-confidence variants are on by default; four
  medium ones and both experiments need the checkbox AND a nonzero 1-in-N stepper.
- A second preferences word `enemyRandomizer/options2` (default `0x1FFCF`) adds a "More variants"
  section. Old word-1 settings, ratio keys `r0..r15` and `RE4_OPTIONS=31460375` keep their meaning;
  old seeds will deal differently because the new variants are on by default.
- r11c cabin: rows `0xC9..0xD1` promoted to SPAWN and fully dealt; their vanilla `set 0x1D/0x21` is
  preserved so they still enter the cabin. Luis's `0xC8` stays byte-exact via KEEP + merchant guard.
  Playtest with the invisibility cheat OFF first; the old freeze was Luis's special TYPE, not proven
  to be the cheat.
- Fresh-context review: no Critical findings. Fixed SHIELD bit 31 on forced rows, unsupported
  `0x1B/0x1C` types (now type 7 only), launcher pool note reading word 1, harness options2 threading,
  and check/spec drift. Deferred minors: index-based word split, pre-existing heavyKinds undercount.
- Verification: all offline checks green (`check_family_variants`: 15/15 variants seen; 49 Novistador
  and 13 Mendez rows when enabled; `check_cabin_attackers`: 9/9 attackers changed, set preserved;
  `check_hooks.sh` now checks `enemy_sidecar.cpp` because the removed cheat files no longer exist;
  `whole_prepare.py` green from case-sensitive scratch).
- GitHub Actions run **46190388165** green, artifact `CubeEvil4-core-debug-apk` id **15281254737**
  (~24.6 MB, not expired). The user installs `app-core-debug.apk` from that zip; do not install APKs
  for them. Research written to `port/docs/pc-enemy-randomizer-research.md` (PC tool randomizes far
  more than we can offline; Novistadors crash-prone even on PC, em3d is a helicopter, Mendez `0x34`
  was the wrong model).
- User decision: Ashley/Leon models and Ganado weapons still disappearing in the previous build is
  LOW PRIORITY and deliberately left unaddressed in this pass.



## 2026-11-29 — True Randomizer project handoff (for next chat)

Branch `true-randomizer` = `ci/true-randomizer` at commit `275abb66`; green GitHub Actions run `46202865591`, artifact `CubeEvil4-core-debug-apk` id `15286917280` (~24.7 MB). Base was `feature/enemy-module-guard` at `4fd61010`. Master docs commit `faa37a61` holds the four deep references: `port/docs/re4-enemy-engine-internals.md`, `re4-item-merchant-internals.md`, `re4-room-door-internals.md`, `pc-randomizer-deep-reference.md`.

Stages: 1 `4ddfc415` unified hub + PC presets + `randomizer_config.cpp` + patch `0260` (Regenerator ESL HP) + PC HP/ratios/safe rooms. 2 `7f919da4` `BriefcaseShuffle.java` (grid-packed) + `MerchantShuffle.java` + patches `0261`/`0262`. 3 `009e3799` `ItemShuffle.java` + `randomizer_items.cpp` + patch `0263`. 4 `2de78208` `DoorCatalog.java` (89 GC pairs) + `DoorShuffle.java` (100/100 seeds BFS-proven) + `randomizer_doors.cpp` + patch `0264`. Three CI fixes followed (`7c768d35`, `951c0f04`, `275abb66`): byte_views line shift, patch context after `0259`, missing `extern "C"` in `stage.cpp`.

USER PLAYTEST REPORT (top priority next chat): Merchant does not randomize at all despite toggle ON; Items and Doors randomizers broken / prone to softlocks. Investigate first: (a) `merchant=1` config parse and patch `0262` hooks on prepared `merchant.cpp` — does `MerchantRoomInit`/`sellPrice`/`levelupPrice` actually see config; (b) `0263` item hook at `sce_at.cpp:4018` (`re4_item_random` call site) — per-area timing, protect `SceAtItemFlgCk(0x80+idx)` gates and ITA enemy-linked drops; (c) `0264` door override in `sceAtFunc_door` — 89 pair catalog excludes keyed doors, so key progression can break; pair swaps must preserve key/lock gates and scripts. Do not install APKs on the phone (saved preference); push to GitHub Actions and let the user install.



## 2026-11-29 (part 2) — True Randomizer playtest bugfixes (`daa0af26`, CI run `46258734414`)

- **Branch:** `true-randomizer` = `ci/true-randomizer` at `daa0af26`. Green GitHub Actions run **`46258734414`**, artifact `CubeEvil4-core-debug-apk` id **`15309134133`** (~24.7 MB). Master docs updated at `50fc84ad` (`[skip ci]`).
- **Root causes found & fixed:**
  1. **Merchant didn't randomize (`0262` + `MerchantShuffle.java` + `MainActivity.java`)**: Patch `0187` returns early for retail discs at the top of `MerchantRoomInit()` (`merchantRoomInitRetail()`), so `0262` at the tail never ran on US/EU/JP retail discs. Moved into `merchantApplyRandomizerConfig()` on all 3 paths using idempotent `stockDataAddOnce` + `levelDataAddQuiet` (prevents room-entry restocking/duplication), fixed Tactical Vest ID (`0xFE`, not `0xA9`), split 5 weapons + 3 gear, and synced preset price/tune multipliers in `MainActivity`.
  2. **Briefcase case-size packing (`0261` + `BriefcaseShuffle.java`)**: `PutInCase` now receives `caseId - 0x7C` (`0..3`) instead of hardcoded `0` (Case S) and items sort largest-first.
  3. **Items & Enemy Drops (`0263` + `randomizer_items.cpp` + `ItemShuffle.java`)**: Added once-per-room `pad2[0]` bit `0x40` mark so container/enemy re-triggers never double-roll; added 188 `0x1001..0x1005` dynamic container drops; protected Ashley (`pl_type==1`), Extra modes, and the 15 `SceAtItemModelPtr` rooms; replaced `CORE_DUMMY_BIN` ground cubes with `sceAtCheckItemEffectCol` light pillars; moved synthesized enemy drops into `EmSetDropItem`'s `RandomItemSet` (`else`) branch so `Item_flg` is never touched; replaced guessed `BONUS_ENEMY_SLOTS` with live (`be_flag & 1`) ESL slot scanning from the player's disc.
  4. **Doors softlocks & cross-disc hangs (`0264` + `DoorShuffle.java`)**: Restored `cDvd::DiscChange()` in `game.cpp` (`DVDChangeDiskAsync` swaps Disc 1 ↔ Disc 2 silently on Android; suppressing it broke every Stage 1/2 ↔ Stage 3 door); replaced unrestricted swaps across the 8 disconnected components and 30+ `TwoDoorOneWayRooms`/`NeedKey`/`NeedAshley` rooms with degree-preserving whole-room bijections on verified open key-free `RegularRooms` (`{r103, r107, r10a, r20f, r30e, r317, r321}`, `{r109, r119, r20c, r31d}`, `{r212, r216}`). Verified offline by `.harness/analysis/check_true_fixes.py` (106/106 GC rooms & all keys reachable, 200/200 seeds proven).



## 2026-11-29 (part 3) — Full-Randomizer Deep Audit Fixes (`484afba3`, CI run `46262162476`)

- **Branch:** `true-randomizer` = `ci/true-randomizer` at `484afba3`. Green GitHub Actions run **`46262162476`**, artifact `CubeEvil4-core-debug-apk` id **`15310568840`** (~24.7 MB).
- **7 additional real bugs caught & fixed across all randomizers:**
  1. **Briefcase starting pesetas wiped to 0 (`0261`):** `cItemMgr::gameInit()` ran `pG->peseta = pG->peseta_bak = 0;` right after `set_game(0)`. Moved `briefcase_peseta` application into `gameInit()` right after that zeroing line.
  2. **Briefcase 2nd starting firearm unloaded (`0261`):** `setBullet(..., WeaponId2ChargeNum(...))` was inside `if (!armed)`, so the 2nd gun started with 0 rounds in its magazine. Now every starting firearm is loaded.
  3. **Merchant `fullShop` unlocked ZERO tune-ups & `earlyTune` missed 4 guns (`0262`):** `level_r329` in `merchant.cpp` is literally `{0xFFFF}` (empty)! `fullShop` now loads all 21 non-empty `level_*` tables + `stock_ext_normal` (Matilda), and `earlyTune` adds `level_r10e_day` (Punisher), `level_r229` (Striker), `level_r305` (Killer7), and `level_ext_normal` (Matilda).
  4. **Merchant buy/sell price clamp (`randomizer_config.cpp`):** Clamped buy-price multiplier floor to `>= 55%` so `sellPrice` always exceeds vanilla `50%` `buyupPrice` (prevents buy-sell infinite money exploit).
  5. **Items `r31c` null-deref & `item_save[256]` exhaustion (`randomizer_items.cpp`):** Added `r31c` (`SceAtItemModelPtr(0x80)->setNoSuspend` without null check) to `hasItemModelPtrScript()`, and split `kEnemyDropPool` (strictly `sceAtCheckSaveItem == 0` ammo/healing/grenades/pesetas) from `kSupplyPool` so uncollected enemy drops never exhaust `pG->item_save[256]`.
  6. **Doors 3 hidden room-script traps (`DoorShuffle.java`):** Removed `r212`/`r216` (`r212` requires Ashley for shutter switches — hard softlock if entered in `r216`'s Leon-only slot), `r317` (Krauser knife QTE arena + 2-floor elevator), and `r321` (sets cross-room `SCF_R321_HERI_DOWN` helicopter flag early). Kept the 9 100%-clean RegularRooms (`{r103, r107, r10a, r20f, r30e}` + `{r109, r119, r20c, r31d}`).
  7. **64-bit seed parity (`randomizer_config.cpp` / `re4_runtime.h`):** Added `re4_randomizer_config_seed()` using `strtoull` so >2.14B seeds hash identically on ARM32 and ARM64.



## 2026-11-29 (part 4) — Phase 1 PC-Parity: Weapon Stats, Gameplay Rules & Shop/Briefcase/Item Options (`a030e288`, CI run `46273779869`)

- **Branch:** `true-randomizer` = `ci/true-randomizer` at `a030e288`. Green GitHub Actions run **`46273779869`**, artifact `CubeEvil4-core-debug-apk` id **`15315293730`** (~24.7 MB).
- **Implemented:**
  - `WeaponStatsShuffle.java`, `port/whole/runtime/randomizer_weapons.cpp`, and `port/whole/patches/0265-true-weapon-stats-and-gameplay.patch`:
    - **Firepower upgrades** (`em_dm_val.cpp` + `item.cpp::getPowerRatio`): monotonic Lv1..Lv7 curves with Low/Normal/High increment tiers, Handgun Lv1 locked at 1.0, capped at 99.9 (fits 3-digit shop UI), shotgun pellet ratio scaled cleanly.
    - **Magazine Capacity upgrades** (`item.cpp::WeaponId2ChargeNum`): keyed by `wep_info[i].weapon_no` (so stock/scope variants match), monotonic up to 250, preserves `0x8000` endless ammo.
    - **Firing Speed** (`pl_handgun.cpp`, `pl_rifle.cpp`, `item.cpp::getSpeedRatio`): safe frame clamp `[4, base_frame]` so recoil animations never hang.
    - **Knife damage multiplier** (`1.0x..5.0x`), **250-round ammo stacks**, **stackable grenades (x10) & Rocket Launchers (x5)** (`item.cpp::itemInfo`), and **Leon/Ashley starting HP** (`player.cpp::PlayerLifeReset`).
  - **Briefcase PC options:** `preventSameKind` (no duplicate gun classes) and `forceHandgun` (guaranteed starter handgun).
  - **Merchant PC options:** independent price randomization toggles for Weapons, Upgrades, Cases/Vest, and Herbs/Grenades.
  - **Item PC options:** starting-weapon ammo drop boost (35% bias toward `briefcase_ammo_0/1`) and configurable Peseta drop ratio (15%/25%/45%/65%).
- **Verified:** `--fuzz=0` on all 5 patches `0261`–`0265`, `clang++` LP64 clean on 9 game `.cpp` + `-Wall -Wextra -Werror` on 4 runtime `.cpp`, native ARM64 C++ 100-seed unit test (`test_p1_cpp.py`), `javac` + `check_true_fixes.py` (all checks green), and green GitHub Actions run `46273779869`.
- **Next:** Phase 2 Enemy expansion (Dogs, Novistadors, Spider Plagas, Animals, Traps, Bosses + Plaga HP/Shield tuning).



## 2026-11-29 (part 5) — Key Items, Full PC Settings & Redesigned UI (`3f0e6fc3`, CI run `46459724333`)

- **Branch:** `true-randomizer` = `ci/true-randomizer` at `3f0e6fc3`. Green GitHub Actions run **`46459724333`**, artifact `CubeEvil4-core-debug-apk` id **`15399035972`** (~24.7 MB).
- **Implemented:**
  - **Key Item Randomization** (new `ItemShuffle.KEY_SPECS` + `randomizer_items.cpp::re4_randomizer_item_override` `ITA` lines): Relocates all 12 progression keys within verified pre-gate pools (never in `hasItemModelPtrScript` rooms, never cross-chapter, never in the 9 DoorShuffle-permuted rooms). Every vanilla key slot gets a treasure/supply replacement, so no duplicates spawn and the key is provably reachable before its `ItemMgr.check()` gate. Locations logged as a spoiler in `seedlog.txt`.
  - **`RandomizerUi.java` (new)** + `MainActivity.randomizerSection()` reduced to one call:
    - Preset row: PC Default | PC Normal | PC Hard
    - 2-column grid of 6 per-randomizer Settings buttons with live ON/OFF badges
    - Guide button — plain-language explanation for every setting
    - Bold primary **Randomize Now** button; **Seed** field + **Roll** button right below it
    - **Turn Off** button + live status line at the bottom
  - **Enemies Settings page:** Random HP + HP Range (Low 50-100%, Normal 70-135%, High 100-200%), Stage HP Scaling stepper, Safe Village Square & Safe Luis Cabin, Plaga/Helmet/Shield % steppers, Plaga HP multiplier (1.5x / 2.0x), Shield HP multiplier (2.0x / 3.0x), and full enemy pool checkboxes + 1-in-N ratio steppers (now including Phase 2 Dogs, Novistadors, Spider Plagas, Saddler).
  - **Merchant Settings page:** Buy/Upgrade price range presets (Low 55-90%, Normal 60-160%, High 110-220%, Chaotic 55-250%), per-category price toggles (Weapons/Upgrades/Cases/Items), Early Bonus Stock count (4/8/12), Early Tune-Ups & Full Shop checkboxes.
  - **Weapons & Gameplay Settings page:** Random Firepower/Capacity/Firing Speed with growth tier steppers, Knife damage 1.0x-5.0x, 250 ammo stacks, stackable grenades/RL, Leon & Ashley start HP.
  - **Briefcase Settings page:** Case size (S/M/L/XL/Random), 1 or 2 weapons, Prevent-Same-Kind, Force-Handgun, Random Starting Pesetas, and 6 gun-class checkboxes (Handguns/Shotguns/Rifles/TMP/Magnums/Mine Thrower).
  - **Items & Key Items Settings page:** Randomize Key Items, Enemies Can Drop Key Items, PC-Style Enemy Drops + drop chance stepper, Replace Crate Snakes, Start-gun Ammo Boost, Peseta drop ratio stepper (15/25/45/65%), Ammo Drop Amount (Low/Normal/High).
  - **Doors & Rooms Settings page:** Enable toggle + Same-Stage-Only toggle + explanation of how the graph-isomorphic design avoids softlocks.
  - **Merchant preset alignment:** Normal = 60-160%, Hard = 110-220% (matching the new Price Range preset table).
- **Verified:** `--fuzz=0` on all 5 patches (`0261`-`0265`), `clang++` clean on 4 runtime `.cpp` (`-Wall -Wextra -Werror`) and 9 game `.cpp`, native ARM64 C++ 100-seed test, `javac` clean, `check_true_fixes.py` (all checks green, including **12 distinct key IDs per seed** + full 106/106-room campaign walk with moved keys), and `check_deal_and_show.py` (RandomizerUi deal wiring).



## 2026-11-29 — Consolidated next-chat handoff (`65f9aacd` on master)

- **Read first:** `port/docs/true-randomizer-current-status.md` on `master` (commit `65f9aacd`). It consolidates the latest verified build, every implemented feature, all major root causes, verification evidence, file map, remaining limitations, and the next playtest plan.
- **Current game baseline:** `true-randomizer` = `ci/true-randomizer` at `3f0e6fc3`. Green CI run `46459724333`; artifact `CubeEvil4-core-debug-apk` id `15399035972`.
- **Do not repeat completed work.** The six-page settings UI + guide + Randomize Now + seed/roll, 12-key relocation, weapon stats, merchant/briefcase/item options, graph-isomorphic 9-room door shuffle, and opt-in Phase 2 enemies are already implemented and built.
- **Next action:** user installs the artifact and playtests merchant, starting briefcase, moved keys, item/enemy drops, and two-way/cross-disc doors. Use `seedlog.txt` for moved-key and door locations. Real-phone results are still required before treating those systems as playtest-proven.


## 2026-12-01 — Loot & briefcase parity, stages 1 and 3 (`6a847eae`, CI `46536077608`)

**Scope chosen by the player** from a full 169-key PC profile audit: loot & briefcase parity.

**Audit finding:** the old "full PC settings" claim overstated it — 52 settings were persisted
against 169 PC keys. Corrections to earlier docs: **reload-speed randomization is not a PC
setting at all** (not a parity gap), and doors were not merely "limited" but a fixed 9-room
bijection versus the PC's variable main-path graph.

**Shipped and CI-verified:**
- `f744291f` briefcase: `weaponChance` 0..5 -> 0/15/30/45/60/75% second starter gun, and
  `ghRatio` 0..5 grenade-vs-healing spare-slot fill. Seed log prints both.
- `6a847eae` merchant: PC `randomizeMerchantStock` now replaces stock instead of appending.
  Java builds a category-preserving **bijection** (weapons among weapons, heal/grenade among
  themselves) → `merchant_rep_<old>=<new>`; patch 0262 rewrites `stock.e[].id` in place and
  stops at the `0xFFFF` sentinel, so entry count/order/buy-tune bookkeeping cannot change.
  Protected and never key or value: `0x7C..0x7F` cases, `0xA9` treasure map, `0xFE` vest,
  `0x40` Infinite Launcher, `0x37` Chicago Typewriter.
  Hook fires exactly once per `merchantApplyRandomizerConfig` (before the fullShop `return`,
  and at the end of the normal path) — `merchantReleaseData()` rebuilds stock each room, so
  there is no double-mapping chain.

**New local gates (workspace `.harness/analysis`, not in the repo):**
- `check_ui_java.py` — compiles `RandomizerUi.java` against generated Android stubs + an `R`
  stand-in. This did not exist before; the launcher UI had only been inspected.
- `check_loot_options.py` — 400-seed behavioural harness: chance/ratio curves, determinism,
  pack-fit, and the merchant bijection invariants (19 pairs, 0 duplicates, 0 self-maps,
  0 protected ids).
- Patch bookkeeping: headers in `0262` were recomputed from hunk bodies (+36 lines). Verified
  structurally (declared counts == actual body counts). CI applying and compiling it is the
  real proof.

**Still open from the agreed package (stage 2):** per-ammo-type max drop amounts (PC has 8
sliders; port still has one Low/Normal/High), yellow-herb amount (vanilla never drops `0x1C`;
sidecar-only, needs `maxNum` hook for >1), max pesetas per drop (vanilla only emits `0x78`
num*10), and bonus-ammo **chance** (still a boolean; fixed 35% of sidecar ammo picks).
Research already done: `GetDropBullet` (`em_sub.cpp:2619-3010`) returns literals from ~20
arms, so caps must be applied at the 3 drop-creation sites, never inside it.

**Next:** playtest merchant replacement at `r104` (shelves show replaced items, tune-ups still
work) and the briefcase chance, then implement stage 2.


## 2026-12-01 — All-modes audit + Phase 1 reliability + item drops (`41d98e36`)

**CI:** run `46643598915` green (7m45s), artifact `15487856251` (24.7 MB).
**Docs:** `docs/superpowers/specs/2026-12-01-all-modes-parity-audit.md` (findings,
parity matrix, phases 1-7). The older loot spec was corrected: it no longer claims
merchant stock is rebuilt every room or that loot settings cannot softlock.

### Corrections that matter for future work
- `merchantReleaseData()` restores **price/tune tables only**; stock persists in
  `MERCHANT_DATA` and `Merchant::save()` writes it back. Any post-pass remap drifts.
- Enemy "Plaga HP" and "Shield HP" currently scale the **host enemy's HP**. PC means the
  emerged plaga's HP and the wooden shield's resistance. Wrong mechanic, still unfixed.
- Yellow-herb "amount" is a **placement quota** in PC, not a stack size. No verified
  free-slot database exists, so the port ships a **frequency** and says so.
- Percentage settings (`items_enemy_drop_pct`) are not the final drop rate: declined
  rolls fall back to the vanilla table.

### Shipped
1. **Merchant one-time transform**: static latch + `randomizer/merchant-stock.txt` seed
   marker; loaded saves (`game_cnt != 0`) are never re-mapped, new games are.
   Bonus `merchant_stock_*` lines restored (they had been dropped).
2. **Key placement** now reads the **dealt** enemy lists (`randomizer/enemies/...`) so a
   key can never land on an enemy the runtime drop rules reject.
3. **Briefcase magnum ammo (id 0)**: `briefcase_item_count` bounds the list and the
   loader accepts id 0; `briefcase_ammo_0` is written even when it is 0.
4. **Item drops**: 8 per-ammo maxima (handgun…Handcannon, ids 0x04,0x18,0x20,0x07,0x00,
   0x46,0x1A,0x6A), `items_peseta_max`, `items_yellow_herb`, `items_bonus_ammo_chance`
   (0..5 → 0/15/25/35/50/65%), caps lower-only and never zero a drop.

### Verification (workspace `.harness/analysis`, not in repo)
`check_ui_java`, `check_loot_options` (curves, bijection, config emission, magnum ammo),
`test_p1_cpp` (caps: 57 ammo + 190 peseta drops clamped, yellow herbs suppressed) and
`check_true_fixes` (200 door seeds, 106/106 walk) all green. Patch 0262 re-validated by
applying to the prepared tree (`APPLY=0`).
**CI lesson:** patch hunks must declare every runtime symbol they use
(`re4_randomizer_config_seed` was missing → both ABIs failed); and never leave a blank
line between hunks in a generated patch, or GNU patch silently stops parsing.

### Not done (agreed stop point)
Phases 4-7: merchant category price ranges/chance, briefcase individual weapon list and
pool validation, enemy mechanics + per-type HP/amount/chance, PC-style door path
generator. Briefcase spare-slot grenade/heal ratio is an adaptation, not PC parity.



## 1 Dec 2026 — PAUSED reliability repair (saved stopping point)

User approved the audit's repair order, then explicitly asked to pause and save. Do NOT continue until asked.
Design/plan committed nowhere yet, but saved in clone:
- `docs/superpowers/specs/2026-12-01-randomizer-reliability-fixes-design.md`
- `docs/superpowers/plans/2026-12-01-randomizer-reliability-fixes.md`
Execution ledger: workspace `.harness/reliability-fixes-ledger.md`. Direct execution only, NO subagents.

Completed native fixes in the working tree (uncommitted, not pushed):
- `randomizer_weapons.cpp`: `weapons=0` now gates knife damage, ammo/grenade stack caps, Leon/Ashley start HP.
- `randomizer_config.cpp`: merchant case/armor category includes actual vest item `0x37` as well as stock sentinel `0xFE`.
- patch `0262`: purchase price hook excludes only key item `0x40`, no longer vest `0x37`.
New test: `.harness/analysis/check_reliability_native.py`. RED on baseline for knife, both stack caps, both start HP values, vest scaling, and patch exclusion. GREEN after fixes; `test_p1_cpp.py` also GREEN. `git diff --check` clean.

Not started: complete PcSettings copy/snapshot, generation lock/result reporting, Plaga/Shield label changes, docs audit updates, UI regression harness, full suite, commit/push/CI. Latest GitHub APK remains baseline `41d98e36`, run `46643598915`; no new build triggered and no APK installed.



## 1 Dec 2026 — reliability repair SHIPPED, playtest pending

Commit `97c6393109860c799e5ca449fd3c280c415b8f8c` is pushed to both `true-randomizer` and `ci/true-randomizer`. CI run `46704355254` succeeded in 8m59s: signing key, ARM32+ARM64 native build, APK assembly and upload all green. Artifact `15517718820`, `CubeEvil4-core-debug-apk`, 24,711,338 bytes, versionCode `12360`; direct link `https://github.com/Tim-ui-boop/CE4-fork/actions/runs/46704355254/artifacts/15517718820`. No APK installed by agent.

Implemented the five approved repairs: Weapons OFF gates all weapon/gameplay effects; Tactical Vest purchase ID 0x37 joins case/armor pricing while 0xFE stock sentinel remains supported; all PcSettings fields and master switches copy on presets; generation uses deep snapshots/cloned ratios and locks relevant controls; current result is shown directly with separate View Seed Log; Plaga/Shield Host HP labels are honest. Eight intended source/doc files committed.

Fresh verification: `check_reliability_native.py`, `test_p1_cpp.py`, `check_loot_options.py`, `check_reliability_ui.py`, `check_ui_java.py`, `check_true_fixes.py` all green; patch 0262 dry-run applies to ce4prepare2. Legacy `check_true_stage2.py` remains stale (does not compile current dependencies) and was not used as proof. Automatic rewind briefly removed Java/UI-test edits; exact file-history versions restored and re-verified before commit.

Next: user installs artifact and playtests Weapons OFF (knife, stacks, Leon/Ashley HP), Tactical Vest price toggle, PC presets after custom edits, generation failure/result text, and normal New Game. Do not claim real-phone behavior until reported. Phases 4-7 and independent enemy toggle remain open.



## 2 Dec 2026 — merchant/briefcase features shipped, animation opt-in

Commit `e9b6d8e2` is pushed to `true-randomizer` and `ci/true-randomizer`. GitHub CI `46897968961`
is green (ARM32+ARM64 native build, APK assembly/upload). Artifact `15614783335`, 24,722,988 bytes.
User installs/playtests; no APK installed by agent.

Merchant category prices/per-shop chance and exact 17-weapon briefcase selection shipped. Fixed
double-randomized resale and wrong `game_cnt` save detection: merchant uses `SYS_LOAD_GAME` so
first-play saves do not remap. Experimental fire/reload 75–150% is independently OFF by default;
only existing motion speeds change, no unproven state-machine rewrites. Needs device testing.
Audit: `docs/superpowers/specs/2026-12-01-randomizer-modes-post-feature-audit.md`.

Local validation note (OBSOLETE since f8ab7924): Android used to alias `src/Tools` with
`src/tools` in mirrored output trees, so preparation needed a case-sensitive staging tree. The
rename to `src/tools_rel` removed the collision; `port/tools/check_path_case.py` now guards it and
full-tree preparation works in the normal workspace on this phone. Current
Java/native/merchant/briefcase/item/key/door/UI tests passed; nine changed native files compiled
ARM64 using the whole-port flags. Temporary validation `.harness` trees are not in the commit.
