# Resident Evil 4 (G4BE08 / CE4) — Enemy Engine Internals

Date: 2026-11-29  
Scope: Primary-source technical reference for how enemies work in the GameCube G4BE08 decompilation (`src/`, `include/`) and how the CE4 offline enemy randomizer (`port/whole/`) interacts with them.  
Companion docs: [enemy-randomizer-foundations.md](enemy-randomizer-foundations.md), [enemy-room-architecture-research.md](enemy-room-architecture-research.md), [re4-item-merchant-internals.md](re4-item-merchant-internals.md), [re4-room-door-internals.md](re4-room-door-internals.md), [pc-randomizer-deep-reference.md](pc-randomizer-deep-reference.md).

---

## 1. ESL Format & Enemy List Loading

### 1.1 `EM_LIST` Struct Layout (32 bytes / `0x20`, big-endian on disc)

Defined in `include/global.h:67-81`. Up to 256 entries live in `pG->Em_list[256]` (`0x2000` bytes at `GLOBAL_WK+0x52E8`, `include/global.h:211`).

| Offset | Size | Type | Field | Semantics & Conversion (`src/game/em_set.cpp:57-77, 137-237`) |
|---|---|---|---|---|
| `0x00` | 1 | `u8` | `be_flag` | Bitfield: **bit 0 (`0x01`)** = alive/enabled for `EmSetFromList()` (`EmListSetAlive` toggles it, `em_set.cpp:301-316`); **bit 1 (`0x02`)** = already spawned in current room visit (set on spawn, cleared for all 256 entries by `EmSetRoomInit()`, `em_set.cpp:345-354`); **bits 2/3 (`0x04`/`0x08`)** = spawn-count toggles (first spawn sets `0x04`, second spawn swaps `0x04 -> 0x08`, `em_set.cpp:178-183, 227-232`). |
| `0x01` | 1 | `u8` | `id` | Enemy module/class ID (`0` = empty slot; `0x0F` / `0x25` created at back of `EmMgr` pool via `EmMgr.createBack()`, `em_set.cpp:48-54`). |
| `0x02` | 1 | `u8` | `type` | Model/variant selector copied to `cModel::type` (`em_set.cpp:63`). |
| `0x03` | 1 | `u8` | `set` | Initial routine / motion preset copied to `cEm::set` (`cEm+0x38D`, `em_set.cpp:64`). |
| `0x04` | 4 | `u32` | `flag` | Per-enemy behavior/equipment/accessory bitfield copied to `cEm::flag` (`cEm+0x3C8`, `em_set.cpp:65`). |
| `0x08` | 2 | `u16` | `hp` | Copied to both `cEm::hp` and `cEm::hp_max` (`em_set.cpp:68`). |
| `0x0A` | 1 | `u8` | `emset_no` | Unused on disc (`include/global.h:74`); `EmSetWork` stores the ESL array index `0..255` (or `0xFF` for `EmSetEvent`) into `cEm::emset_no` (`cEm+0x398`, `em_set.cpp:76, 252`). |
| `0x0B` | 1 | `u8` | `Character` | AI personality/role byte copied to `cEm::Character` (`cEm+0x3D0`, `em_set.cpp:66`; e.g., `1`/`3` selects `Keeper` over `Wait` in `em10.cpp:2923`, `5` disables fence climbing in `em10.cpp:19031`). |
| `0x0C` | 6 | `s16[3]` | `pos[3]` | World position multiplied by **`10.0f`** into `em->pos` and `em->pos_old` (`em_set.cpp:61, 72-75`). |
| `0x12` | 6 | `s16[3]` | `rot[3]` | Euler angles multiplied by **`pi / 16384.0f`** (`3.1415927f / 0x4000`) into `em->ang` (`em_set.cpp:60, 69-71`). |
| `0x18` | 2 | `u16` | `room` | `(stage_no << 8) | room_no`; checked against `pG->stage_no` and `pG->room_no` (`em_set.cpp:154-159, 200-205`). |
| `0x1A` | 2 | `s16` | `Guard_r` | Guard radius multiplied by **`1000.0f`** into `cEm::Guard_r` (`cEm+0x3CC`, `em_set.cpp:59, 67`). |
| `0x1C` | 4 | `u8[4]` | `pad_1C[4]` | Padding / unused. |

### 1.2 ESL File Selection, Loading & Death Persistence (`src/game/stage.cpp`, `src/game/em_set.cpp`)

- **11 ESL files** (`src/game/stage.cpp:136-140`):
  - `0..7`: `etc/emleon00.esl` .. `etc/emleon07.esl` (story lists; **255 entries = `0x1FE0` bytes** on disc, zero-padded to `0x2000` in memory; `port/whole/runtime/enemy_sidecar.cpp:50-55`).
  - `8..10`: `etc/omake00.esl` (Assignment Ada), `etc/omake01.esl`, `etc/omake02.esl`.
- **Monotonic reload rule** (`readEmList(1)`, `src/game/stage.cpp:225-251`, called at end of `StageSet()` at `stage.cpp:219`):
  - Only reloads an ESL file when `no > pG->em_list_no` (monotonically forward), OR `SYS_NEW_GAME`, OR `pG->SaveKind == 3`, OR (`DBG_ROOMJMP && em_list_no != no`).
  - Issues an uncompressed raw `DvdReadN(name, pG->Em_list, 0, 0, 0, proc | 0x10, ...)`. On failure, zeroes all `0x2000` bytes.
- **Death persistence** (`include/global.h:202`, `src/game/em_set.cpp:18-40, 320-335`):
  - `pG->Em_flg[12][8]` (12 lists × 256 bits, MSB-first `0x80000000 >> (no & 31)`) records dead ESL indices via `EmSetDie(em)` so killed enemies stay dead on room re-entry.

---

## 2. Enemy Manager, Module Slots, Parts & Sound Architecture

### 2.1 `EmMgr` & `cEm` Pool (`src/game/em.cpp`, `include/em.h`)

- `cEmMgr EmMgr` (`src/game/em.cpp:59-63, 460`) is a `cManager<cEm>` pool with fixed work stride **`EM_WORK_SIZE = 0xDE0` bytes** (`include/em.h:162`): `cModel` (`0x000..0x31F`) + `cEm` (`0x320..0x3DF`) + per-enemy free work (`0x3E0..0xDDF`).
- `cEmMgr::construct(cEm* pEm, u32 id)` (`src/game/em.cpp:76-206`):
  - `id == 0`: player (`cPlLeon`, `cPlAshley`, or `PlInitFunc` for Ada/HUNK/Krauser/Wesker).
  - `id == 0x40..0x51`: built-in object enemies (`cEmObj`, `cEmDoor`, `cEmWep`, `cEmBox`, `cEmRack`, `cEmWindow`, `cEmTorch`, `cEmItem`, etc.).
  - `id == 0x10..0x20` (except `0x18` Merchant): all construct `cEm10` via the shared `em10` library, then line 202 restores `pEm->id = id` so each enemy keeps its original species ID.

### 2.2 The 4 Enemy Module Slots (`EmReadModule[4]`) & Sound Banks

- **4-slot per-room cap**: `EmReadModule[4]` (`src/game/read.cpp`) holds at most four dynamically loaded enemy modules per room visit. `pullEmModule()` returns a free slot or `NULL` — there is no eviction.
- **Cleared on every door transition**: `EmReadInit()` (`src/game/read.cpp:510-517`), called during `gameDoordemo()` (`src/game/game.cpp:1259`), unlinks and frees all 4 slots.
- **ARAM sound banks**: Enemy sound banks live in ARAM from `0x1F4100` up to the music/stream region at `0x700000`. There are 6 enemy sound-block slots (`blk 8..13`, `SndBlkInit`, `src/game/snd.cpp:2484`) and 8 sequence works (`SND_SEQ_MAX`, `snd_drv.h:20`). `SndNextRoomInit()` (`src/game/snd.cpp:1538-1570`) clears blocks 5, 6, and 8..13 and resets `aram_base_addr = 0x1F4100` on every door transition.

### 2.3 CE4 Port Patches for the Enemy Randomizer (`port/whole/`)

- **`port/whole/patches/0256-ashley-module-slot.patch`**: Moves Ashley (`id = 0x03`, alt `0x05`) out of `EmReadModule[4]` into a dedicated `AshleyReadModule` slot (`ReleaseAshleyModule()` on soft reset `main.cpp:574` and door transitions `game.cpp:1265`), so escort rooms keep all 4 enemy module slots free.
- **`port/whole/patches/0257-count-alias.patch`**: Patches `SceCountEmAlive()` and `SceDestroyEm()` (`src/game/sce_com.cpp:396-450`). While `re4_randomizer_enemy_active()` is true, exact Ganado-range queries `(0x10, 0x20)` also count/destroy randomized boss IDs `{0x2B, 0x2C, 0x36, 0x39, 0x3C}` without mutating `em->id`.
- **`port/whole/patches/0258-readem-restore-display-flags.patch`**: Fixes a vanilla bug in `readEm()` (`src/game/read.cpp:259-262`): when `pullEmModule()` returned `NULL` (all 4 slots full), vanilla returned without restoring `pG->Disp_flg = flags`, leaving `Disp_flg = 0xFFFFFFFF` and blanking the entire room while audio and menus kept running.
- **`port/whole/patches/0259-randomizer-parts-pool.patch`**: In `gameRoomInit()` (`src/game/game.cpp:408-424`), multiplies `ModInfoMgr` and `PartsMgr` capacities by **4×** while `re4_randomizer_enemy_active()` is true, preventing parts-pool exhaustion when multi-part enemies/bosses replace simpler Ganados.
- **`port/whole/runtime/enemy_sidecar.cpp`**: Intercepts whole-file offset-0 DVD reads of the 11 ESL filenames (`kLists[]`, lines 60-64) when `<data>/randomizer/enemies/active` exists. Accepts `0x1FE0` or `0x2000` bytes (zero-padding if needed) and runs `recordsSane()` (lines 112-160): every record must have `id <= 0x60`, active entries (`id != 0 && (be_flag & 1)`) must have valid `room` (stage `1..4`), and at most **4 distinct active enemy IDs per room** (`if (++kinds > 4) return false`, line 153). On failure, falls back to disc ESL and clears `randomizerEnemyActive = 0`.

---

## 3. Ganado Families, Weapons, Helmets, Shields & Plagas

### 3.1 Shared `em10.cpp` & Per-Module `emXX_set.cpp`

All 16 Ganado modules (`em10..em17`, `em19..em1f`, `em20`; **not `em18`**, which is the standalone Merchant) link `src/em10/em10.cpp` (`include/em10.h:22-24`). Each module's `emXX_set.cpp` sets `w->mot[0..40]` (body/head/hand/accessory models), selects a voice table via `Em10SetSeTbl(em, 0..3)` (`em10.cpp:17933-18027`), sets **`w->Ganado` (`0` = Village, `1` = Castle/Zealot, `2` = Island/Soldier)**, and calls `EmXXWeaponSet()` to populate `w->mot[41..78]` (weapon `.bin`/`.tpl` pairs; `0` means absent from that module's archive). **An unknown `em->type` is silently forced to the module's default type.**

| Module(s) | `w->Ganado` | Supported `em->type` values (default first) | Source |
|---|---|---|---|
| `em10`, `em12` | `0` (Village) | `0`, `1` (female), `3`, `4` (chainsaw) | `em10_set.cpp:51-232`, `em12_set.cpp:43-54` |
| `em13` | `0` (Village) | `0`, `1`, `3`, `4`, **`6` (Merchant)** | `em13_set.cpp:43-54` |
| `em15` | `0` (Village) | `0`, `11` (female chainsaw/Bella), `3`, `4` | `em15_set.cpp:43-54` |
| `em16` | `0` (Village) | `12` (Bella), `11`, `3`, `4` | `em16_set.cpp:43-54` |
| `em17` | `0` (Village) | `0`, `1`, `3`, `12` | `em17_set.cpp:43-54` |
| `em11`, `em19`, `em1a` | `1` (Zealot) | `7`, `8`, `9` | `em11_set.cpp:43-54`, `em19_set.cpp:43-54`, `em1a_set.cpp:43-54` |
| `em14` | `1` (Zealot) / `0` (`type 6`) | `7`, `8`, `9`, **`6` (Merchant)** | `em14_set.cpp:43-54` |
| `em1b` | `1` (Zealot) | `7`, `8`, `10` (Garrador) | `em1b_set.cpp:43-54` |
| `em1c` | `1` (Zealot) | `7`, `9`, `10` (Garrador), `13` (armored Garrador) | `em1c_set.cpp:43-54` |
| `em1d` | `2` (Soldier) | `14`/`18`, `15`/`19`, `16`/`20`, `17`/`21`, **`2` (Gatling/J.J.)** | `em1d_set.cpp:45-64` |
| `em1e` | `2` (Soldier) / `0` (`type 6`) | `14`, `15`, `23`, `25`, **`6` (Merchant)** | `em1e_set.cpp:45-58` |
| `em1f` | `2` (Soldier) | `14`, `15`, `16`, `24` (giant/Mercs) | `em1f_set.cpp:45-58` |
| `em20` | `2` (Soldier) | `14`/`18`, `15`/`19`, `16`/`20`, `17`/`21`, **`22` (Super Salvador)** | `em20_set.cpp:45-64` (sets chainsaw bit 28) |

### 3.2 Weapon, Shield, Helmet & Plaga Resolution (`em10MakeWeapon`, `src/em10/em10.cpp:18032-18419`)

Skipped for `type == 0xA`, `0xD` (Garrador), and `2` (J.J.). Evaluated in priority order — later bits overwrite `Wep_type` if their `mot[]` slots exist:

| `flag` Bit | Hex | `Wep_type` | Weapon / Equipment Resolved |
|---|---|---|---|
| bit 31 | `0x80000000` | `1` (`Ganado == 0`) | **Pitchfork / Hoe** (`mot[41,42]`, `em10.cpp:18059-18061`). For `Ganado != 0`, **bit 31 = Shield** (`em10ShieldSet`, `em10.cpp:18680-18725`, `subArc[0x163, 0x164]`, skipped for types `2, 10, 13, 22, 24`). |
| bit 30 | `0x40000000` | `5` (`Ganado == 0`) / `0xC` (`Ganado != 0`) | **Bucket** (`mot[43,44]`) for Village; **Rocket Launcher** (`subArc[0x18C, 0x18D]`, `em10.cpp:18397-18399`; fired projectile comes from `pG->pPlayer` `[0x70, 0x71]`, fixed for Ada/Wesker/Krauser by `0211-ganado-rocket-model.patch`) for Castle/Island. |
| bit 29 | `0x20000000` | `2` (`Ganado == 0`) / `0xB` (`Ganado != 0`) | **Hatchet / Axe** (Village) or **Flail / Mace** (`0xB`, with cloth) (Castle/Island) (`mot[65,66]`, `em10.cpp:18062-18071`). |
| bit 28 | `0x10000000` | `4` | **Chainsaw** (`mot[67,68]`, `em10.cpp:18082-18084`). Also triggers `em10SackSet()` (`em10.cpp:18980-19006`, attaches burlap sack `mot[21,22]`, hides head for Bella types `11`/`12`) and prevents decapitation (`em10.cpp:17609-17611`). |
| bit 27 | `0x08000000` | `3` (`Ganado != 2`) / `2` (`Ganado == 2`) | **Sickle / Hand weapon** (`mot[63,64]`, `em10.cpp:18072-18078`). |
| bit 26 | `0x04000000` | `6` (`Ganado != 2`) / `0xF` (`Ganado == 2`) | **Scythe / Halberd** (Village/Castle) or **Stun Rod** (`0xF`, constant spark `0xCD` and buzz SE `0x60`, `em10.cpp:18052-18058, 18373-18381`) (Island) (`mot[69,70]`). |
| bit 24 | `0x01000000` | — | **Left-handed** (mirrors weapon & shield placement). |
| bit 9 | `0x00000200` | — | **Head armour / helmet** (ballistic helmet / mask where supported by the family's `mot[]`). |

---

## 4. Scripted Enemies & Special Actors

### 4.1 Room Script Controls (`src/game/sce_com.cpp`, `src/st1/r11c.cpp`)

- **`SceCheckEmAlive(cEm*)`** (`src/game/sce_com.cpp:383-395`): returns `1` iff `pEm != NULL && pEm->isAlive() && pEm->checkStatus(EM_STATUS_ACTIVE)`.
- **`SceCountEmAlive(int em_id, int em_id_end)`** (`sce_com.cpp:398-415`): counts live active enemies in `[em_id, em_id_end]` (`-1` = single ID). Room scripts poll `SceCountEmAlive(0x10, 0x20)` to advance waves or unlock doors (hence patch `0257`).
- **`SceDestroyEm(int em_id, int em_id_end)`** (`sce_com.cpp:418-437`): destroys matching live enemies and clears `be_flag &= ~1` on their `EM_LIST` entry.
- **Wave spawning & respawning**: Room scripts spawn wave enemies with `EmSetFromList2(no, chkDead)` (`em_set.cpp:192-237`), toggle `be_flag` bit 0 via `EmListSetAlive(no, 0/1)` (`em_set.cpp:301-316`), or clear `pG->Em_list[no].be_flag &= ~2` before respawning (`r11c.cpp:581-582`).
- **`r11c` Cabin Siege (`src/st1/r11c.cpp:355-583`)**:
  - Spawns Luis (`EmReadSearch(4, 0, 0x120000); EmMgr.create(4)`) and 9 ESL entries (`0xC9..0xD1`) via `EmSetFromList2()`, casting them to `cEmGanado*` to call `ckResetEnable()`, `chgSet()`, and `setReset()`.
  - Those 9 attackers rely on **`set = 0x1D`** (`w->R11c_in_ck = 1`) and **`set = 0x21`** (`w->R11c_in_ck2 = 1`) (`src/em10/em10.cpp:2909-2914, 2929-2937`): in `em10RouteCk()` (`em10.cpp:16714-16743`), those flags force `Route_target` to hardcoded cabin entry coordinates `(109672, 500, -48196)` and `(113323, 500, -51441)` until within `2000` units or line-of-sight is clear.
  - Recycles the same 9 `cEm` slots until `kill > 39` or `t > 8999`, switching to `chgSet(0xE)` at `t == 3600` (upstairs phase).
  - Also swaps cutscene `.evd` archives into `SearchEmModule(3)` / `SearchEmModule(0x13)`'s `pData` buffer via `MemorySwap()` (`r11c.cpp:351, 558-571`).

### 4.2 Special Actors & Bosses

- **Ashley (`id = 0x03`, alt costume `0x05`)**: Spawned by `SubCharInit(1, &pos, ang_y)` (`src/game/pl_sub.cpp:408-454`) via `EmMgr.createBack(3)` (or `5` if `pG->game_costume == 1`), forced to `sub->id = 3` in global `pSUB` (`cSubChar`, `src/game/pl_npc.cpp`).
- **Merchant (`id = 0x18` OR Ganado `type == 6`)**: Standalone `src/em18/em18.cpp` (`id = 0x18`, `cEm18`, 1-hit kill by most weapons except mine/flash, `em18.cpp:74-80`), OR embedded inside Ganado modules `em13`, `em14`, `em1e` as `em->type == 6` (`em10.cpp:3229-3231, 3342-3352, 3490-3494`: `hp = 1`, `EM_STATUS_LOCKOFF`, `EM_STATUS_ASHLEY_NO_HELP`, `EM_STATUS_ACTIVE` cleared so he isn't counted by `SceCountEmAlive`).
- **Mendez (`id = 0x34` `"MAYOR"` / `0x35` `"MAYOR AFTER"`)**: `src/em35/em35.cpp:1-3, 832-919`: `type 0` = whole boss (walks floor), `type 1` = upper body (swings on the **hardcoded barn beam graph** via `em35Beam*Ck()`, `em35.cpp:4633-4906`), `type 2` = divided legs. `set 0` starts normal; `set 1` starts in the divide scene. Spawning `em35` in arbitrary rooms works for phase 1 floor walking, but phase 2 beam traversal depends on `r11e`'s beam graph geometry.
- **Novistador (`id = 0x2D` `"INSECT HUMAN"`)**: `src/em2d/em2d.cpp:1-3, 983-1084`: `type 0..3` = crawling/camouflaged (`TexRender` refraction `Refract_ratio = 0xFF`), `type 4` = winged flying variant (IK-off on wing parts `0x1E..0x38`). `r_no_1 = 0x00` (`em2d_R1_R213NestWait`) is a room-213-specific nest state (`hp 1`).
- **Hostile Drones / Gunship (`0x3A`) vs. Mike's Support Helicopter (`0x3D`)**:
  - **`id = 0x3A`** (`src/em3a/em3a.cpp:1-70`, `EmFileTbl[0x3A] = em3a.das / em3a.rel`; `idName[0x3A]` misleadingly reads `"NO3 AFTER"` in `em.cpp:44`): hostile hovering drone/gunship (`type 0/1` patrols & shoots player; `type 2` hides and circles).
  - **`id = 0x3D`** (`src/em3d/em3d.cpp:1-56`, `EmFileTbl[0x3D] = em3d.das / em3d.rel`, `idName[0x3D] = "HELICOPTER"`): Mike's invincible friendly support helicopter, driven by room scripts via `cEm3d` virtual methods and playing pilot voice lines from room sound bank `6` (`SndCall(6, ...)`).

---

## 5. What Offline ESL Patching Can and Cannot Control

### What Offline ESL Patching **Can** Control
1. **Species (`id`), variant (`type`), and equipment (`flag`)**: Changing Ganado families, weapons, shields, helmets, and Plaga bits within each room's 4-module, parts, and ARAM budgets.
2. **HP (`hp`)**: Any 16-bit HP value per row (except enemies whose init code overrides `hp`, such as Merchant `type == 6` or Regenerator constants).
3. **Safe motion preset (`set`)**: Resetting `set = 0` avoids `MotionSetCore` archive-mismatch crashes, while preserving specific `set` values where required (e.g., `r11c` cabin walk-in `0x1D`/`0x21`).
4. **Spawn position/rotation/guard radius (`pos`, `rot`, `Guard_r`, `Character`)**.

### What Offline ESL Patching **Cannot** Control Alone
1. **Enemy-held item drops**: `EM_LIST` has no item fields; drops live in `.ita` files linked by ESL index (`waiting_type = 1, waiting_no = esl_idx`). Moving an enemy to a different ESL index breaks its `ITA` binding; keeping the index preserves the drop (unless `be_flag |= 0x10000` suppresses `EmSetDropItem`, `em_sub.cpp:3038`).
2. **Scripted wave timing, respawn loops, and non-ESL actors**:
   - Rows with `be_flag & 1 == 0` spawn at script-chosen times via `EmSetFromList2(index, chkDead)` using hardcoded indices (e.g., `r11c.cpp:435-479` casts `0xC9..0xD1` to `cEmGanado*` — putting a non-Ganado there will misbehave or crash).
   - Actors spawned via `EmMgr.create()`, `SubCharInit()`, or `EmSetEvent()` bypass `pG->Em_list` completely.
   - Room scripts that swap `.evd` data into `SearchEmModule(id)->pData` (`r11c.cpp:351, 558`) assume that module ID is loaded.
3. **Missing weapon models & room-geometry dependencies**: Setting a weapon `flag` bit whose `mot[]` slot is `0` in `EmXXWeaponSet` yields an unarmed Ganado (`em10.cpp:18108-18110`). Bosses/operators with hardcoded room geometry (Mendez `em35` beams, `r222` dragon operators `set 0x27..0x29`, `r11c` walk-in targets) cannot be freely relocated via ESL alone.
4. **Backward ESL reloads & mid-stage saves**: Because `readEmList()` (`stage.cpp:235`) only reloads when `no > pG->em_list_no` and `pG->Em_list` is persisted inside save data (`GLOBAL_WK+0x52E8`, `global.h:149, 211`), loading an existing mid-stage save uses the saved `Em_list` until the next higher ESL index is crossed.
