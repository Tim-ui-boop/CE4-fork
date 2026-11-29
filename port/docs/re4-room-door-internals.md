# Resident Evil 4 (G4BE08 / CE4) — Rooms, Doors, Transitions & Scripts Internals

Date: 2026-11-29  
Scope: Primary-source technical reference for how stages, rooms, `.das`/`.dat` archives, `.aev` door/event triggers, room transitions, locks, and room scripts work in the GameCube G4BE08 decompilation (`src/`, `include/`, `port/`).  
Companion docs: [re4-enemy-engine-internals.md](re4-enemy-engine-internals.md), [re4-item-merchant-internals.md](re4-item-merchant-internals.md), [pc-randomizer-deep-reference.md](pc-randomizer-deep-reference.md).

---

## 1. Room & Stage Architecture

### 1.1 Stage & Room ID Layout (`src/game/roomdata.cpp`, `src/game/dvd.cpp`)

- A room ID is a packed `u16`: `(stage_no << 8) | room_no` (`include/global.h:162-168`, `include/room_data.h:35-42`).
- Five stage tables are registered in `Room_data_tbl[10]` (`src/game/roomdata.cpp:16-72`):
  - **Stage 0** (`St0_data_tbl[67]`): debug/test rooms (`rel_file = 66`, `save_flg = 0`).
  - **Stage 1** (`St1_data_tbl[33]`, `r100`..`r120`): Village across 4 REL modules (`st1_0.rel`..`st1_3.rel`, `src/game/dvd.cpp:154-173`, `roomdata.cpp:31-38`).
  - **Stage 2** (`St2_data_tbl[46]`, `r200`..`r22d`): Castle across 5 REL modules (`st2_0.rel`..`st2_4.rel`, `dvd.cpp:155-251`, `roomdata.cpp:40-49`).
  - **Stage 3** (`St3_data_tbl[52]`, `r300`..`r333`): Island across 4 REL modules (`st3_0.rel`..`st3_3.rel`, `dvd.cpp:156-211`, `roomdata.cpp:51-61`).
  - **Stage 4** (`St4_data_tbl[18]`, `r400`..`r411`): Extra modes (Mercenaries / Assignment Ada), using `st4_0.rel` (`roomdata.cpp:63-67`).
  - *(Note: `r5xx` does not exist in GC G4BE08; `Room_data_tbl[5..9]` are null/zero at `roomdata.cpp:71`.)*
- Each `ROOM_DATA` entry (`0xC` bytes, `include/room_data.h:11-17`) holds `save_flg`, `rel_file`, `pInit`, and `pMain`. When a stage REL links via `cRoomData::linkRelData()` (`roomdata.cpp:279-317`), its `_prolog()` calls `setTbl()` to populate `RxxxInit` and `RxxxMain` (`src/st1/st1.cpp:74-124`).

### 1.2 Room Archive Format (`.das` / `.dat`) & Sub-files

- `ReadAreaData()` (`src/game/read.cpp:151-188`) loads `st%x/r%03x.das` and Yz2-decompresses it (`decodeData()`, `read.cpp:119-146`) into `pG->pRoom` (`ROOM_ARC_SIZE = 0x300000`).
- The decompressed container (`DataExtHeader`, `read.cpp:49-53`) stores `u32 num` at `+0x00`, 12 bytes padding, `u32 ofs[num]` at `+0x10`, followed by `num` 4-byte ASCII tags. `GetDataExt(pData, tag, no)` (`read.cpp:989-1016`) looks up sub-files by 3-character tag:
  - `RTP` (route points), `MDT` (room messages), `OSD` (OSD data), `EMI` (enemy/barrel info), `CNS` (manager allocation budgets: `ModInfoMgr`, `PartsMgr`, `EmMgr`, `ObjMgr`, `Esp`, `Espgen`, `CtrlMgr`, `LightMgr`, `SatMgr`, `EatMgr`, `nPrim`), `SMD`/`SMX` (map geometry), `LIT` (lighting), `SAT`/`EAT` (static & effect collision), **`AEV` / `ITA`** (triggers & items), `SHD` (shadows), `EFF`/`EAR`/`ETS` (effects, textures, item models, etc-models), `FSE` (floor sound), `ESE` (ambient sound), `CAM` (cameras), `BLK` (MRAM/ARAM block streaming), `EVS` (event scripts), `STB` (sound header/reverb).
- **Separate from `.das`**: Enemy lists (`.esl`) live outside `.das` (`etc/emleon00..07.esl`, `etc/omake00..02.esl`) and are loaded by `StageSet()` → `readEmList(1)` (`src/game/stage.cpp:225-251`).
- **CE4 Port differences**: `port/src/engine_loader.cpp:473-521` replaces raw heap Yz2 decode with a SHA-256-keyed `decodedCache` + bounded big-endian `GetDataExt`, and `port/src/game_runtime.cpp:95-125` activates native compiled room modules instead of GC `OSLink`.

---

## 2. Door & Event Triggers (`AEV` / `SceAt`)

### 2.1 Binary Container Format (`SceAtFileHead`, `src/game/sce_at.cpp:184-190, 266-316`)

- `+0x00`: `char magic[4]` — `"AEV\0"` (version **`0x104`**) or `"ITA\0"` (version **`0x105`**).
- `+0x04`: `u16 version`, `+0x06`: `u16 num`, `+0x08`: `u8 pad_8[8]`.
- `+0x10`: `SCE_AT_DATA work[num]` — **`0x9C` bytes** each (`SCE_AT_UNIT` `0x5C` + payload `0x40`). All records are bucketed into `SceAtSys.ot[w->priority]` (`0..15`).

### 2.2 Common Header (`SCE_AT_UNIT`, `0x5C` bytes, `include/sce_at.h:218-244`)

- `+0x04..0x33`: `AREA_HIT_DATA area` (`0x30` bytes, `include/area.h:18-56`): `type` (`1 = XZ4` quad prism, `2 = CYLINDER`, `3 = EYE` view cone), `floor`, `height`, `radius`, plus shape coordinates.
- `+0x34`: `be_flg` (bit 0 enabled, bit 1 set, bit 2 dynamic, bit 3 ignore parent rotation).
- `+0x35`: `id` (`SCEAT_ID` `0..20`, `include/sce_at.h:185-209`, dispatched via `sceAtFunc_tbl[21]` at `sce_at.cpp:239-261`).
- `+0x36`: `no` (area index for `SceAtPtr(at_no)`).
- `+0x37`: `hit_type` (bit 0 front point `z + 550`, bit 1 facing angle check).
- `+0x38`: `trg_type` (bit 0 touch/walk-in, bit 1/2 `STA_PL_CHECK`, **bit 3 action button**, bit 7 one-shot disable, `sce_at.cpp:535-596`).
- `+0x39`: `target_type` (`1` player, `2` enemy, `8` Ashley, `sce_at.cpp:430-460`).
- `+0x44..0x53`: `priority`, `kind`, waiting links, facing angles, `act_type`, `pParent`, `parts_no`, `country`, `act_color`.

### 2.3 `SCE_AT_DATA_DOOR` Payload (`id == 1`, offset `+0x5C`, `include/sce_at.h:49-62`)

| Rel. Offset | Record Offset | Type | Field | Meaning |
|---|---|---|---|---|
| `0x00` | `0x5C` | `Vec` (3×`f32`) | `next_pos` | Destination `(X, Y, Z)` (`pG->NextPos`) |
| `0x0C` | `0x68` | `f32` | `next_ang_y` | Destination Y rotation in radians (`pG->NextY`) |
| `0x10` | `0x6C` | `u8` | `next_stage_no` | Target stage (`pG->Stage_next`) |
| `0x11` | `0x6D` | `u8` | `next_room_no` | Target room (`pG->Room_next`) |
| `0x12` | `0x6E` | `u8` | `key_id` | `0` = unlocked, `1` = locked, `2` = one-way latch (unlocks on inspect) |
| `0x13` | `0x6F` | `u8` | `key_flg` | Bit index (`0..63`) in `pG->Key_flg[2]` (`0x51DC`) — **NOT an item ID** |
| `0x14` | `0x70` | `TaskFunc` | `pExitFunc` | Runtime callback set by `SceAtSetDoorFunc()` → `SceSys.pDoorFunc` |
| `0x18` | `0x74` | `u8` | `next_part_no` | Spawn/part index (`pG->Part_next`) |
| `0x19` | `0x75` | `s8` | `key_se` | SE ID in block 6 played when locked/unlatching |
| `0x1A` | `0x76` | `u8` | `open_se` | Copied to `pG->door_se` (door sound index) |
| `0x1B` | `0x77` | `u8` | `fade_eff` | `0` = 120f stop-filter, `1` = 15f black fade, `2` = instant (`SceChapterEnd`) |
| `0x1C` | `0x78` | `void*` | `pExitParam` | Runtime arg for `pExitFunc` |

### 2.4 Other Trigger Types & Physical Doors

- **Auto-defaults (`SceAtRoomSet()`, `sce_at.cpp:2053-2117`)**: If a door lacks both `trg_type & 1` (walk-in) and `trg_type & 8` (button), `SceAtRoomSet` sets `act_color = 1, act_type = 0x10, trg_type |= 8, priority = 2`. Walk-in doors (`trg_type & 1`) fire automatically on contact.
- **Ladders (`SCEAT_ID_LADDER = 16`)**: `PlSetLadder(&pos, ang, height)` + camera task (`sce_at.cpp:1838-1849`).
- **In-room teleport (`SCEAT_ID_POS_JUMP = 19`)**: Teleports `pPL` within the same room without reload (`sce_at.cpp:2021-2040`).
- **Physical Doors (`cEmDoor`, enemy `0x41`)**: Separate from AEV triggers (`src/game/emdoor.cpp:84-120`); kickable/chain-locked physical doors can also check `pG->Key_flg` (`emDoorKeyCk`, `emdoor.cpp:75-80`).

---

## 3. Transition Lifecycle & State Resets

The main loop `GameTask()` (`src/game/game.cpp:214-234`) dispatches `pG->Rno0`: `0=gameInit`, `1=gameStageInit`, `2=gameRoomInit`, `3=gameMainLoop`, `4=gameDoordemo`, `5=gameEnding`, `6=gameOption`.

### 3.1 Step-by-Step Transition Sequence

1. **Trigger (`Rno0 == 3`)**:
   - **AEV door**: `sceAtFunc_door(w, pModel)` (`sce_at.cpp:801-848`).
   - **Scripted jump**: `SceAtExecRoomJump(room, pos, rot, part)` (`sce_at.cpp:2584-2598`) builds a stack `SCE_AT_DATA` and calls `sceAtFunc_door(&w, 0)`.
   - Checks `CheckDoorJumpWithAshley()` and `key_id`/`key_flg`, stores `NextPos`, `NextY`, `Stage_next`, `Room_next`, `Part_next`, records `room_id_prev = room_id`, and sets **`Rno0 = 4`**.
2. **Teardown (`Rno0 == 4`, `gameDoordemo()`, `src/game/game.cpp:1207-1289`)**:
   - Sets `SYS_ROOMJUMP`, `Stop_flg = 0xFFFFFFFF`, fades out, runs `pDoorFunc` and `pExitFunc`, cancels DVD/ARAM DMA.
   - **Clears enemy modules**: `EmReadInit()` (`read.cpp:510-517`) frees all 4 `EmReadModule[0..3]` slots; `ReleaseAshleyModule()` (`game.cpp:1265`, patch 0256) frees Ashley's dedicated slot.
   - **Clears sound banks**: `SndNextRoomInit()` (`src/game/snd.cpp:1538-1570`) clears ARAM blocks **5 (footsteps)**, **6 (room SE)**, and **8..13 (enemy SEs)** and resets `aram_base_addr = 0x1F4100`.
   - Commits `pl_pos = NextPos`, `pl_ang_y = NextY`, `room_id = RoomNo_next`, `Part = Part_next`, sets **`Rno0 = 1`**.
3. **Stage & REL Setup (`Rno0 == 1`, `gameStageInit()` + `StageSet()`, `game.cpp:292-350`, `stage.cpp:183-220`)**:
   - Checks disc boundary (`Dvd.DiscChange(0/1)` unless `DBG_SINGLE_DISK`).
   - Auto-saves RAM checkpoint (`GameSave.save(pSaveData, -1)`).
   - Replaces **stage heap (heap 2)** if stage changed, replaces **REL heap (heap 3)** and links new stage REL if needed, then calls `readEmList(1)`. Sets **`Rno0 = 2`**.
4. **Room Allocation & Init (`Rno0 == 2`, `gameRoomInit()`, `game.cpp:354-559`)**:
   - `gameRoomMemInit()` (`game.cpp:1294-1322`) replaces **room heap (heap 4)**, zeroes `0x4E00` bytes of room-scoped `GLOBAL_WK` (`Room_flg[0..3]`, `Stop_flg`, room sub-file pointers, etc.), and zeroes `Status_flg[0..2]` while **preserving `Status_flg[3]`** (which holds `STA_SUB_ASHLEY = 101`, `include/global.h:515`).
   - Decompresses `.das` (`ReadAreaData`), initializes all managers (`CNS`, `SMD`, `LIT`, `SAT`, `EAT`, `AEV`/`ITA`, `EvtMgr`, `EmMgr`, `SHD`, `EFF`, `CAM`, `BLK`, `EVS`, audio).
   - `ScenarioRoomInit()` (`src/game/sce_sys.cpp:49-87`): clears `SceSys` callbacks, kills scenario tasks `5..17`, restores `item_save[]`, runs `RxxxInit` + one scheduler tick, spawns Ashley if `STA_SUB_ASHLEY`, spawns enemies via `EmSetFromList()`, runs `SceAtRoomSet()`. Sets **`Rno0 = 3`**.

---

## 4. Constraints for Offline Door/Room Randomization

1. **Compiled room jumps (`SceAtExecRoomJump`) bypass `.aev` completely**: Examples include `r120.cpp:99` (intro), `r221.cpp:528` (trapdoor to `r22b`), `r225.cpp:579` and all `SceElevator` rooms (`r225`, `r226`, `r318`, `r31a`, `r332` via `src/game/sce_com.cpp:1310`), `r30a.cpp:254`, `r30b.cpp:908`, `r316.cpp:262`, `r331.cpp:90,115`.
2. **Script-overridden doors (`SceAtDataSet_exec` / `SceAtSetDoorFunc`)**: Rooms that register `SceAtDataSet_exec(door_at_no, ...)` (e.g., key-item doors in `r10f.cpp:76-85`, elevators, cutscene doors) intercept `sceAtFunc_door` until `SceAtDataReset`. Rooms using `SceAtSetDoorFunc` (`r205`, `r305`, `r310`, `r316`, `r40d`) run exit hooks expecting the vanilla target room.
3. **`room_id_prev`-dependent room init**: Scripts like `r11b.cpp:115,146` and elevator rooms (`r225`, `r226`, `r318`, `r31a`) branch on `pG->room_id_prev` to pick spawn geometry or arrival cutscenes. Rewiring incoming doors changes `room_id_prev`.
4. **Monotonic `.esl` loading (`readEmList`, `src/game/stage.cpp:235-239`)**: Jumping backward from a later stage/chapter (e.g., Stage 3 `em_list_no = 6/7`) into Stage 1 (`no = 0/1`) will **not reload the earlier ESL**, leaving the wrong enemy list in `pG->Em_list` unless patched in C++.
5. **Disc-boundary & Ashley checks**: Crossing Stage 1/2 ↔ Stage 3 triggers `Dvd.DiscChange()` unless `DBG_SINGLE_DISK` is set (`game.cpp:327-343`). Carrying Ashley into rooms not designed for her, or entering Ashley-gated rooms (`r208`, etc.) without her, can softlock or be blocked by `CheckDoorJumpWithAshley()` (disabled in CE4 by patch `0240` while `randomizer/doors.active` exists).

---

### CE4 Port & PC `DoorRandomizerData` Notes (2026-11-30 Audit)

- **`cDvd::DiscChange()` on Android CE4 (`runtime/dvd.cpp:1015`)**: `DVDChangeDiskAsync` switches Disc 1 ↔ Disc 2 silently and instantaneously (`kStateEnd`). Do **not** suppress `cDvd::DiscChange()` during cross-stage door randomization; Stage 3 `.das` room archives only exist on Disc 2 and Stage 1/2 `.das` archives only exist on Disc 1.
- **Disconnected unlocked door components & PC room taxonomy**: The 89 retail-verified unlocked bidirectional door pairs span 8 disconnected progression components (including Ashley's solo `r20d/r20e`) and overlap 30+ rooms classified in `Rnd_April_11_B/Tools/DoorRandomizerData/` as `TwoDoorOneWayRooms`, `NeedKey`, `NeedAshley`, `Special`, or `SecondaryOnlyOneWayRooms`. Unrestricted cross-component pair swaps strand campaign progression and key items; degree-preserving whole-room bijections across verified open, key-free, script-free `RegularRooms` (`{r103, r107, r10a, r20f, r30e, r317, r321}`, `{r109, r119, r20c, r31d}`, `{r212, r216}`) preserve 100% 106-room campaign isomorphism with zero one-way traps.
