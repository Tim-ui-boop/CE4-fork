# RE4 PC Randomizer (`Rnd_April_11_B`) — Deep Technical Reference & CE4 Portability Matrix

Date: 2026-11-29  
Primary sources: `Rnd_April_11_B/` (`RE4_PC_Randomizer/` and `Bin32/`), Build **April 11th, 2026 Build B** (`Profiles/PC/Default:1`), building on [pc-randomizer-decompile-findings.md](pc-randomizer-decompile-findings.md) and [pc-enemy-randomizer-research.md](pc-enemy-randomizer-research.md).  
Note: `RE4RND_v2.exe` is a 154 MB `.NET NativeAOT` binary whose method bodies are native x86-64 machine code; claims below are strictly verified from its data files, configs, localization strings, and extracted `#US` string heap, with opaque native-code logic explicitly flagged.

---

## 1. Inventory & Three-Layer Hybrid Architecture

### 1.1 Directory & Binary Inventory

- **`Bin32/`** (deployed into RE4 UHD `Bin32/`):
  - `dinput8.dll` (11.76 MB) — **`re4_tweaks`** (QOL, framerate, debug menu, trainer hooks).
  - `X3DAudio1_7.dll` (282 KB) + `X3DAudio1_7.ini` — Qingsheng's RE4 UHD **loose-file sideloader & engine limit-breaker DLL**.
  - `re4_tweaks/` — `imgui.ini`, `trainer.ini`, `default_settings/`, `sideload/{event/, op/}` (subtitle/radio fixes).
- **`RE4_PC_Randomizer/`**:
  - `RE4RND_v2.exe` (154.27 MB) — .NET NativeAOT randomizer generator/patcher (141 types, 874 methods, 2,439 `#US` string literals).
  - `EslData/` — 18 base ESL binaries (`emleon00..07.esl`, `omake00..09.esl`).
  - `Localization/` — `Default_strings.txt`, `en_US.txt`, `es_ES.txt`, `it_IT.txt`, `ja_JP.txt`, `pt_BR.txt`.
  - `Profiles/PC/` — `Default`, `Normal`, `Hard` presets (170 lines each).
  - `Seedlogs/` — writes timestamped `EnemyMerchantLog.txt`, `FullItemLog.txt`, `KeyItemLog.txt`, `DoorLog.txt`, `Settings.cfg` on generation.
  - `Tools/` — clean base images (`bio4106`, `bio4106xp.dat`), `RandoITM_Full.ITM` (12.3 MB Master ITM), `MasterETM.ETM` (3.78 MB), UI texture packs (`0f000001.pack.lfs`), `EmUdasFiles/` (`em32`, `em3f`), `AEV_Fixes/r101/0000.AEV`, `NewEnemyBlocks/r207_block.bin`, `StFiles/r324/` (restored beta Siege Tower), `MDT/` (Don José & Luis cabinet text patches), `AssignmentLeonAudio/`, `AssignmentLeonSFD/`, `ItemRandomizerData/`, and `DoorRandomizerData/`.

### 1.2 Three-Layer Hybrid Architecture

Unlike a pure offline disc patcher, the PC randomizer relies on three layers working together:
1. **Offline Binary & Data Patcher (`RE4RND_v2.exe`)**:
   - Directly binary-patches `../Bin32/Bio4.exe` from `Tools/bio4106xp.dat` for merchant stock, item/upgrade prices, weapon firepower/capacity, starting loadout/case, Leon/Ashley HP, knife damage, shield resistance, plaga HP, ammo/grenade stacks, and engine bugfixes (e.g., `r104` Merchant skip fix, ESL load on retry, persistent drops, Regenerator HP-from-ESL, lake boat fix).
   - Writes randomized `emleon00..07.esl` into `../BIO4/Etc/`.
   - Generates text AEV/ITA files and repacks them (`RE4UHD_AEV_Tool.exe`, `ITA_Repack.bat`) into loose `0000.AEV` and `0000.ITA` files per room.
2. **Runtime Sideloading & Limit-Breaking (`X3DAudio1_7.dll` + `X3DAudio1_7.ini`)**:
   - **Sideloads (`X3DAudio1_7.ini:1-26`)**: `AEV=1`, `ITA=1`, `MDT=1`, **`Master ITM=1`** (loads `RandoITM_Full.ITM` globally as `0000.ITM` so any item model renders in any room without repacking `.udas`).
   - **Engine limit overrides (`X3DAudio1_7.ini:27-54`)**:
     - `More emxx.udas files can be loaded=1` (lifts the vanilla 4-enemy-module-per-room cap).
     - `Fix mute caused by loading more emxx.udas=1` (prevents sound-bank mute when >4 enemy modules load).
     - `Allocate more memory for bones=1` (prevents skeleton/bone buffer overflow).
     - `Customize stage constant table=1` (`enemy num=150`, `obj num=500`, `esp num=8192`, `espgen num=8192`, `parts num=5900`, `model info num=1150`, `prim num=10000000`, `sat=30`, `eat=30`).
     - `Number of enemies that one orange aura can spawn=5`; optional `Remake Counterattack` (knife parry).
3. **Runtime Trainer/QOL Hooks (`dinput8.dll` = `re4_tweaks`)**:
   - Sets `AllowEnterDoorsWithoutAshley = true` in `re4_tweaks/trainer.ini` (`Tools/trainer.ini:47`) so Ashley cannot softlock door-randomized rooms.

---

## 2. Enemy Randomizer Data & Rules

### 2.1 Profile Settings (`Profiles/PC/{Default, Normal, Hard}`, `Localization/en_US.txt:29-275`)

| Setting | `Default` | `Normal` | `Hard` | Meaning |
|---|---|---|---|---|
| `enemyVarietyTrackBar` | `3` | `3` | `6` | Max distinct enemy types per room (>6 unstable) |
| `safeBingoRoomSpawnsCheckBox` | `1` | `1` | `1` | Moves enemies away from `r101` exit door (day & night) |
| `safeLuisCabinCheckBox` | `0` | `0` | `1` | Blocks Gigante, Regenerator, Iron Maiden, Dr. Salvador in `r11c` |
| `earlyEnemySpawnsCheckBox` | `0` | `0` | `0` | Wave/cutscene-gated enemies (`r101`, `r20b`) spawn immediately |
| `donJoseReplacementComboBox` | `0` | `0` | `2` | Replaces first `r100` house villager + swaps `MDT/r100_{he,she,its}` |
| `snakeReplacementComboBox` | `1` | `1` | `2` | Replaces snakes inside breakable crates |
| `plagaRatioTrackBar` | `5` | `5` | `10` | Per-Ganado plaga chance (helmet has priority) |
| `helmetRatioTrackBar` | `1` | `1` | `3` | Ballistic helmet chance (Zealots, Island, J.J., Super Salvador) |
| `shieldRatioTrackBar` | `7` | `7` | `12` | Shield chance (regular Zealots & Island Ganados) |
| Sub-boss ratios (Salvador / Garrador / JJ / Super Salvador / Hammer) | `12 / 8 / 2 / 8 / 10` | `12 / 8 / 2 / 8 / 10` | `16 / 13 / 8 / 15 / 16` | Ratio of each sub-boss relative to its base family |

### 2.2 Non-Ganado Caps, HP Scaling & Drop Exclusions

- **Per-room caps & spawn chances (`Enemy settings B`, `en_US.txt:72-117`)**: Configures explicit `Max. Amount` and spawn-chance sliders for 18 non-Ganado types: Knife/Mutated Krauser, Mendez, Human Saddler, Verdugo, Gigante, Iron Maiden, Regenerator, Armadura, Colmillo, Invincible Salazar NPC, Drones, Wire Traps, Bear Traps, Ground Spider Plagas, Ground Robots, Chickens/Crows, Cows. Novistadors (normal & flying) are **disabled by default** due to random crashes; Crows and U3 were temporarily disabled.
- **HP scaling (`en_US.txt:163-274`)**: Optional uniform `[min, max]` HP roll per enemy class plus **Progressive HP** scaling by stage (Castle `+X%`, Island `+2X%`). Patches `Bio4.exe` so Regenerators read HP from ESL.
- **PC-only modules**: `Em40..Em46` (`0x41`, `0x44`, Separate Ways Saddler) do **not** exist on GameCube discs.
- **Enemy drop exclusions (`Tools/ItemRandomizerData/Exclusions.txt:21-55`)**:
  - Whitelists `0x11..0x17, 0x19..0x20, 0x41, 0x44, 0x22, 0x26, 0x2C, 0x2D, 0x35, 0x36, 0x39, 0x3A, 0x3C, 0x3F`.
  - Excludes `0x00` (empty), `0x18` (Merchant), `0x2A` (traps), `BYTE_02 = 0x06` (embedded Merchant), and 2-byte pairs `0x3500` (Mendez P1), `0x3801/0x3802` (Salazar tentacles), `0x3901` (Knife Krauser), `0x3A00` (Drone), `0x123F/0x1E3F`.
- **Opaque native code**: Exact per-room filter methods (`ShouldExcludeEnemy`, `IsEnemyAllowedForCurrentRoomShuffle`, `GetNonSafeEnemies`, `GetSafeBosses`) are compiled x86-64 native code and not recoverable from data files.

---

## 3. Item & Merchant Randomizer Pipeline (`Tools/ItemRandomizerData/`)

Rather than only shuffling existing world pickups, the PC randomizer **synthesizes new ITA item blocks linked to ESL enemy offsets**:

1. **ESL Filtering**: Parses `YourESLFiles/emleon00..07.esl` against `Exclusions.txt` and outputs strict whitelisted room offsets (`StrictEslOutputs/`, 17 rooms) plus primary/secondary lists for 83 rooms (`ItaParserLog.txt:6-31`).
2. **ITA Block Synthesis (`ItaTemplate.txt` + `ItemOptions.txt`)**: Starts from 112 vanilla room dumps (`YourItaFiles/`, with `Notes.txt` stripping snakes in `r10a`/`r20a` and all default items in `r320` to prevent infinite spawns). Appends a 46-line block per eligible enemy with `Category = 0x2`, `DataBlockType = 0x3`, `AppearanceType = 0x1`, `ETS_ID = <esl_index>`, `ItemNumber`, `Amount`, and `AuraType = 0x03/0x07`.
3. **Definitive Merge**: Merges into `DefinitiveItaFiles/` (107 rooms) and splits enemy-drop `ItemNumber` line indices into `EnemyKeyItemEntries/r*.txt` and `EnemyRegularItemEntries/r*.txt` (107 files each).
4. **Repack**: Shuffles items into `ItaFinalOutput/` and runs `ITA_Repack.bat` → sideloaded via `X3DAudio1_7.ini` alongside `RandoITM_Full.ITM` (Master ITM).
5. **Merchant & Weapons**: Patched directly into `Bio4.exe` (stock, prices, tune-ups, ammo stacks, starting loadout).

---

## 4. Door & Room Randomizer (`Tools/DoorRandomizerData/`)

- **Room Graph Classification**:
  - `MainPathRooms.txt` — ordered 25-room main path spine.
  - `PathSegments/` — ordered progression segments used to guarantee key-item solvability before gates.
  - `RegularRooms/`, `SingleDoorRooms/`, `TwoDoorOneWayRooms/{NeedKey, NeedAshley, Special}`.
  - `Return/` — exact arrival payload `(X, Y, Z, angle)` for every `(room, area, target)` trio so the PC tool can synthesize return doors cleanly.
- **AEV Softlock Fixes**: Pre-patched `AEV` files fix `r101` (`AEV_Fixes/r101/0000.AEV`), `r20d` (orange entry door), `r326` (prison entry for Ashley), `r221` (Verdugo door reusable), `r21d` (chapter-end removed so crushers don't block), `r210` (lava platform disabled without Ashley), `r311` (extra climb-up), `r215` (single-door loop), and `r101`/`r105` decoupling.
- **Runtime Ashley bypass**: `AllowEnterDoorsWithoutAshley = true` in `re4_tweaks/trainer.ini`.
- **Assignment Leon Mode**: Door-rando-exclusive mode requiring 5 Plaga Samples (Krauser in `r40e` always drops one), using custom `AssignmentLeonAudio/` and `AssignmentLeonSFD/` assets.

---

## 5. Portability Matrix: PC Randomizer vs. CE4 (GameCube Android)

Because CE4 compiles the full GameCube C++ decompilation natively for Android ARM64, it does **not** need fragile executable hex patches (`Bio4.exe`) — features either work as pure offline sidecars in Java (`EnemyShuffle.java` / `DoorShuffle.java` / `ItemShuffle.java`) or as clean, small C++ engine patches.

| PC Randomizer Feature / Data | CE4 Portability | Path & Technical Reasoning |
|---|---|---|
| **Sub-boss, plaga, helmet & shield ratios; safe Bingo/Cabin rules** | **Direct Offline Sidecar** | Pure ESL byte generation (`id`, `type`, `flag`, `set`, `pos`). Already partially implemented; remaining ratios and safe-room filters port directly. |
| **Per-enemy HP ranges & progressive stage scaling** | **Direct Offline Sidecar** | ESL stores 16-bit `hp` per row. `EnemyShuffle.java` can roll `[min, max]` HP and scale by stage (`r1xx` 1×, `r2xx` 1+X, `r3xx` 1+2X). |
| **Regenerator HP from ESL** | **Small C++ Patch** | In GC `src/em36/`, read ESL `hp` instead of hardcoded constant when `re4_randomizer_enemy_active()` is true. |
| **Named story-actor swaps (`r100` Don José, crate snakes)** | **Direct Offline Sidecar** | ESL override for `r100` + ITA edits (`0x1000` snake replacement); `MDT` text swaps are optional. |
| **Unconventional enemies (`0x2D` Novistador, `0x25` Spider Plaga, `0x26/0x28` Animals, `0x2A` Traps, `0x3A` Drones)** | **Offline Sidecar + C++ Audit** | GC modules exist for all of these; each needs per-type `set`/height/AI presets, parts/ARAM checks, and drop-exclusion rules. |
| **>4 Enemy Modules per Room (`More emxx.udas`) & Sound-Mute Fix** | **Medium C++ Patch** | GC hard-caps `EmReadModule[4]` (`read.cpp`) and 6 enemy ARAM sound blocks. Raising both in CE4 C++ is feasible because we own the source, but requires auditing ARAM/bone/parts budgets. |
| **PC-only Enemy Modules (`Em40..Em46`, `0x41/0x44`, SW Saddler)** | **Impossible (PC-Only)** | Absent from GameCube discs (added in PS2/UHD ports). |
| **Enemy-Drop ITA Synthesis (`Exclusions.txt`, `ItaTemplate.txt`)** | **Offline Sidecar + C++ Patch** | ESL-index linking (`waiting_type = 1, waiting_no = esl_idx`) works identically on GC `.ita`, **but** needs a GC Master ITM or C++ item-model fallback so cross-room drops never hit `pModel == NULL` crashes. |
| **Merchant Stock/Prices, Weapon Stats, Stack Caps, Starting Loadout** | **Small C++ Patch** | On PC these hex-patch `Bio4.exe`; in CE4 we own `src/game/merchant.cpp` and `src/game/item.cpp`, so a clean config-driven C++ hook replaces all binary patching. |
| **Door Graph, `Return/` Coords, `PathSegments/`, AEV Fixes** | **Offline Sidecar + Small C++ Patch** | Room topology and coordinates match GC (verify AEV indices against GC `.AEV` files). Needs Ashley bypass (already patch `0240`), monotonic `readEmList` fix for backward jumps, and softlock cutscene skips. |
| **Beta Rooms (`r324` Siege Tower), PC SFD/XWB Audio** | **PC-Only Assets** | PC UHD little-endian `.udas` and XACT audio banks cannot be loaded directly by the GC engine. |
| **Knife Parry (`Remake Counterattack`)** | **PC-Only (Closed DLL)** | Lives inside closed-source `X3DAudio1_7.dll`; would need to be written from scratch in CE4 C++. |
