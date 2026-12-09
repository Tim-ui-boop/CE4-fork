# True Randomizer (All Five Randomizers) — Design Specification

Date: 2026-11-29  
Branch: `true-randomizer` (branched from `feature/enemy-module-guard` at `4fd61010`; CI build mirror: `ci/true-randomizer`)  

> **Current-state pointer (2026-12-09):** this is the original design. The
> shipped behaviour, later fixes, open limitations, and next phone tests are
> consolidated in `2026-12-09-current-state-and-next-steps.md`.
Primary references:
- `port/docs/re4-enemy-engine-internals.md`
- `port/docs/re4-item-merchant-internals.md`
- `port/docs/re4-room-door-internals.md`
- `port/docs/pc-randomizer-deep-reference.md`

---

## 1. Intent & Why

Unify all five Resident Evil 4 randomizers — **Enemies, Merchant, Starting Briefcase Loadout, Items, and Doors** — into a single, reliable **"True Randomizer"** on CubeEvil4 Android, adapted as closely as possible to the PC randomizer (`Rnd_April_11_B`, April 11, 2026 Build B) while respecting GameCube G4BE08 engine realities.

Older non-enemy randomizer branches (`feature/offline-randomizer`, `feature/merchant-price-randomizer`) are broken and built on an older core. Starting fresh from the working `feature/enemy-module-guard` branch and building from our primary-source engine documentation lets us keep everything that already works while replacing fragile hacks with clean, verified code.

---

## 2. Goals, Non-Goals & Anti-Goals

### Goals
- **One unified launcher hub**: One shared seed, PC-style presets (`Default`, `Normal`, `Hard`, plus custom), five independent on/off toggles (Enemies, Merchant, Briefcase, Items, Doors), one "Deal seed" button, one "Turn off" button, and generated spoiler/seed logs (`<data>/randomizer/seedlog.txt`).
- **PC-parity settings & logic**: Mirror `Rnd_April_11_B`'s settings, ratios, HP scaling, safe-room rules, enemy-drop exclusions, shop/briefcase options, and door/key solvability wherever the GameCube engine supports them.
- **Clean C++ hooks instead of binary hex patches**: Where the PC tool binary-patches `Bio4.exe` (Merchant stock/prices/tune-ups, starting briefcase, Regenerator HP, backward ESL reload, Ashley door bypass, null-model item fallback), CE4 reads a single launcher-written config/table sidecar directly in C++ (`port/whole/runtime/`).
- **Pre-play verification**: Every generated seed is verified offline (reachability, module budgets, valid `piece_info[]` shapes, zero unsolvable key locks) before the launcher activates it.
- **Staged delivery**: Build and verify in four independent stages so each stage produces a working, testable GitHub Actions APK (`ci/true-randomizer`).

### Non-Goals
- PC-only enemy modules (`Em40..Em46`, Separate Ways Saddler) that do not exist on GameCube discs.
- PC-only binary assets (beta `r324` PC `.udas`, XACT `.xsb/.xwb` audio, closed-source `X3DAudio1_7.dll` knife parry).
- Fixing the parked low-priority disappearing Leon/Ashley model & Ganado weapon bug (per player decision, 29 Nov 2026).
- Installing APKs on the player's phone (always push to GitHub Actions for the player to install).

### Anti-Goals
- Never modify original imported GameCube disc files or player save files.
- Never blindly merge broken code from `feature/offline-randomizer` or `feature/merchant-price-randomizer`.
- Never break the existing working Enemy Randomizer (`EnemyShuffle`, `EnemyRooms`, patches `0256..0259`) while adding new stages.

---

## 3. Approaches Considered

1. **Approach A — Unified Hub, Staged Builds (Chosen)**  
   Branch `true-randomizer` from `feature/enemy-module-guard`. Build one unified hub and deliver the five randomizers in four clean stages (1: Hub + PC-parity Enemies → 2: Merchant + Briefcase → 3: Items + Enemy Drops → 4: Doors + Softlock Fixes). Each stage passes offline checks and can be playtested via GitHub Actions before moving to the next.
   - *Trade-off:* Four focused milestones instead of one giant drop, dramatically lowering bug risk and keeping every subsystem grounded in engine constraints.
2. **Approach B — All Five Subsystems in One Pass (Rejected)**  
   Implement all five randomizers simultaneously before the first build.
   - *Trade-off:* Too much untested interaction surface across ESL, ITA, AEV, Merchant, and Case code; hard to isolate crashes on phone.
3. **Approach C — Merge Existing Older Branches (Rejected)**  
   Merge `feature/offline-randomizer` and `feature/merchant-price-randomizer` onto `feature/enemy-module-guard`.
   - *Trade-off:* Those branches are broken, conflict heavily with newer core changes, and predate our primary-source engine findings.

---

## 4. Architecture & Staged Plan

### Shared Runtime Contract
- All sidecar files live under `<data>/randomizer/`:
  - `enemies/` — dealt `etc/emleon00..07.esl` + `active` marker (existing).
  - `config.txt` — plain key=value config written by the launcher and parsed once by `port/whole/runtime/randomizer_config.cpp` (seed, active flags for each of the 5 subsystems, Merchant/Briefcase tables, HP/rule flags).
  - `rooms/` — dealt `.ita` / `.aev` room sidecars (Stages 3–4).
  - `seedlog.txt` — human-readable summary of the dealt seed (starting loadout, merchant changes, key item locations, door connections).
- Turning the randomizer off deletes `<data>/randomizer/` completely, restoring 100% vanilla behavior.

### Stage 1 — Unified Hub + PC-Parity Enemy Randomizer
- **Launcher UI (`MainActivity.java`)**: Upgrade the existing Enemy Randomizer section into the **True Randomizer** hub with shared seed, preset selector (`Default` / `Normal` / `Hard` / `Custom`), and subsystem toggles (Stages 2–4 toggles clearly marked or unlocked as each stage lands).
- **PC-Parity Enemy Features (`EnemyShuffle.java`)**:
  - Per-enemy HP ranges `[min, max]` + **Progressive HP scaling** by stage (Village `1×`, Castle `1 + X%`, Island `1 + 2X%`).
  - **Safe Bingo Room** (`r101` exit clearance) and **Safe Luis Cabin** (`r11c` boss filter) toggles matching `Profiles/PC/{Default,Normal,Hard}`.
  - Unified Plaga / Helmet / Shield ratio controls and Don José (`r100`) option.
- **Engine Patch**:
  - `0260-regenerator-esl-hp.patch`: When `re4_randomizer_enemy_active()` is true, `em36` (Regenerator / Iron Maiden) uses its ESL `hp` instead of a hardcoded constant (matching PC's Regenerator HP-from-ESL patch).
- **Preserved**: All existing `0256..0259` patches (Ashley slot, count-alias, display-flag restore, 4× parts pool) and `recordsSane()` 4-module validation.

### Stage 2 — Merchant & Starting Briefcase Loadout Randomizers
- **Starting Briefcase Loadout (`BriefcaseShuffle.java` + C++ hook on `gameInit` / `cItemMgr`)**:
  - PC-style options: randomize starting weapon(s) (Handgun / Shotgun / Rifle / TMP / Magnum pools), matching starting ammo, healing/grenades, starting attache case size (`S/M/L/XL`), and starting pesetas.
  - Every generated loadout is **grid-packed and validated offline** against exact `piece_info[]` dimensions (`src/game/puzzle.cpp:34-94`) so `PutInCase()` can never overflow or hit a `NULL` `m_extra` crash.
- **Merchant Randomizer (`MerchantShuffle.java` + C++ hook on `src/game/merchant.cpp`)**:
  - Randomizes shop stock per unlock milestone (`stock_rXXX`), buy/sell prices (`g_item_price_tbl` & `level_price` within configurable min/max multipliers), and optional **early tune-ups** (unlocking `LevelEntry` alongside any owned/early weapon so early weapons aren't stuck un-upgradable).
  - Optional PC-style ammo stack-size & weapon balance toggles via `config.txt`.
  - Free Punisher (`0x40`) and Infrared Scope (`0xC5`) special rules preserved.

### Stage 3 — Item & Enemy-Drop Randomizer
- **Clean room `.ita` sidecar pipeline** (grounded in `re4-item-merchant-internals.md`):
  - Serves patched `.ita` data cleanly at `SceAtInit` time (intercepting `GetDataExt(pG->pRoom, "ITA", 0)` via a lightweight sidecar hook, avoiding full `.das` recompression overhead).
  - **Engine safety patch**: Null-model fallback guard for `SceAtItemModelPtr(0x80 + idx)` so cross-room randomized items whose 3D model isn't in that room's `ITM` pack fall back safely to the sparkle effect (`eff_type = 1`) instead of crashing in the 15 script-manipulated rooms.
  - **Progression & script safety**: Protects all 21 `SceAtItemFlgCk(0x80 + idx)` event gates, isolates Ashley's `m_char == 1` segment (`r20e` Stone Tablet `0x1D`), accounts for script-granted items (`0x85`, `0x88`), and supports PC-style `Exclusions.txt` enemy-held drops (`waiting_type = 1, waiting_no = esl_idx`) plus crate-snake replacement (`0x1000`).
  - Verifies every key item is reachable before its `ItemMgr.check()` gate before activating the seed.

### Stage 4 — Door & Room Randomizer (PC Graph + Solvability)
- **Clean room `.aev` sidecar pipeline** (grounded in `re4-room-door-internals.md` & `Rnd_April_11_B/Tools/DoorRandomizerData/`):
  - Intercepts `GetDataExt(pG->pRoom, "AEV", 0)` via the same lightweight sidecar hook.
  - Adapts PC's `MainPathRooms`, `PathSegments`, `RegularRooms`, `SingleDoorRooms`, `TwoDoorOneWayRooms`, and `Return` arrival coordinates, verified against retail GameCube `.AEV` indices.
  - Jointly validates **door graph + key-item reachability** (strict forward walk from `r100`) before activating the seed.
- **Required Engine Patches (ported cleanly onto `true-randomizer`)**:
  - Ashley door bypass (`CheckDoorJumpWithAshley` disabled when door randomizer is active).
  - Monotonic `readEmList` fix (`src/game/stage.cpp:235`): allow reloading earlier ESL files when jumping backward across stages (e.g., Stage 3 → Stage 1).
  - Cross-stage disc transition safety (`DBG_SINGLE_DISK` when doors cross Disc 1 ↔ Disc 2).

---

## 5. Builder Calls & Open Checks

The following engineering calls are settled in this spec (please tell me if you want any changed):
1. **Branch & CI naming**: Work on `true-randomizer`, mirror to `ci/true-randomizer` so GitHub Actions builds installable APKs.
2. **Intercept `.ita` / `.aev` at `SceAtInit` in C++** rather than repacking multi-megabyte `.das` archives on the phone — faster seed generation, tiny storage footprint, and zero Yz2 compression bugs.
3. **Verify every stage offline** with automated Python/Java tests (`javac`, seed stress tests, reachability/grid-packing proofs, `whole_prepare.py` patch checks) before every push to GitHub Actions.
4. **Keep `master` docs-only**; never install APKs on your phone.

---

## 6. Playtest Root-Cause Audit & Engine Findings (2026-11-30)

1. **Merchant on Retail Discs (`patch 0187` + `patch 0262`)**:
   - Patch `0187` returns early at the top of `MerchantRoomInit()` whenever `re4_disc_retail()` is true (`merchantRoomInitRetail()`). Hooking only the tail of `MerchantRoomInit()` never runs on retail US/EU/JP discs.
   - `MerchantRoomInit()` runs on every room entry, so randomizer stock/level injection must use idempotent `stockDataAddOnce` / `levelDataAddQuiet` helpers rather than `stockDataAdd` (which would increment consumables, restock sold-out items, and clobber `isNew` flags on every room transition).
   - Tactical Vest is `0xFE` (`0xA9` is Village Treasure Map).
2. **Starting Briefcase Case Size (`patch 0261`)**:
   - `PutInCase(id, num, size)` takes `size = caseId - 0x7C` (`0..3` for S/M/L/XL) and items must be inserted largest-area-first to match greedy 2D packing.
3. **Items & Enemy Drops (`patch 0263`)**:
   - `sceAtSetItem()` runs on room load and again when breakable containers (`waiting_type == 2`) or enemy drops (`waiting_type == 1`) trigger; each ITA record must be marked once per room load (`SCE_AT_UNIT::pad2[0]` bit `0x40`, coexisting with `cheats.cpp`'s `0xA5`).
   - Dynamic container drops (`0x1001..0x1005`, 188 records across GC rooms) must be included in world supply randomization; free-standing items in the 15 `SceAtItemModelPtr` rooms and Ashley's `pl_type == 1` segment must be left untouched.
   - Ground items whose 3D model is absent from the local room `ITM` pack should use `sceAtCheckItemEffectCol(id)` light pillars rather than spawning `CORE_DUMMY_BIN` objects (which consume fixed `CNS` `PartsMgr`/`ModInfoMgr` slots).
   - Synthesized enemy drops for `pEm->Item_id == 0` must run in the `RandomItemSet` (`else`) branch of `EmSetDropItem()`, never the `Item_id != 0` ITA-linked branch (which checks/sets `Item_flg` / `Auto_item_flg`), and explicit `DROP` overrides must target verified live (`be_flag & 1`) ESL indices from the disc.
4. **Doors & Cross-Disc Swaps (`patch 0264` + `DoorShuffle.java`)**:
   - On Android CE4, `DVDChangeDiskAsync` (`runtime/dvd.cpp`) swaps Disc 1 ↔ Disc 2 silently and instantaneously. Suppressing `cDvd::DiscChange()` in `gameStageInit()` broke every Stage 1/2 ↔ Stage 3 door transition because Stage 3 `.das` archives only exist on Disc 2.
   - Unlocked bidirectional doors in `DoorCatalog` form 8 disconnected components (including Ashley's solo `r20d/r20e`) and include 30+ rooms classified by PC `DoorRandomizerData` as `TwoDoorOneWayRooms`, `NeedKey`, `NeedAshley`, or `Special`. Unrestricted cross-component pair swaps strand campaign progression and keys.
   - Applying degree-preserving whole-room bijections across verified open, key-free, script-free `RegularRooms` (`{r103, r107, r10a, r20f, r30e, r317, r321}` + `{r109, r119, r20c, r31d}` + `{r212, r216}`) keeps the entire 106-room GC campaign strictly graph-isomorphic to vanilla with 0 one-way traps and 0 stranded keys.
