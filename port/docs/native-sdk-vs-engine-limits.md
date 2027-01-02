# Native Port vs. Dolphin SDK vs. RE4 Engine Limits

Recorded: 2026-12-27 (verified against `true-randomizer` at `267874394`).

This note answers a recurring architectural question for the CubeEvil4 True Randomizer fork:

> **If we make CE4 "more native" (less reliant on the Dolphin SDK), does that give us real freedom inside the RE4 engine — safely changing scripted enemies, cutscene actors, waves, events, sound budgets, and more enemy kinds per room?**

**Short answer:** CE4 does **not** run on the Dolphin *emulator*. It already compiles RE4 natively for ARM32/ARM64 Android on top of a thin native implementation of the GameCube **Dolphin SDK** API surface (`port/whole/runtime/`). Removing the Dolphin SDK layer wholesale would **not** give you freedom to safely modify scripted/cutscene enemies, room logic, or game behavior — it would just break compatibility with the 306 ordered patches.

What you actually want — **safe, broad freedom inside the RE4 engine** — comes from adding **thin runtime hooks and safer engine seams** in `port/whole/patches/` + `port/whole/runtime/`, not from stripping out the Dolphin SDK. This note separates:

1. **Engine-freedom & safety levers** (why scripted/cutscene enemies crash today, and how to make changes safe instead of just freezing rows);
2. **Capacity/budget levers** (>4 enemy kinds per room, fewer muted enemy sounds, MEM1 headroom);
3. **What isn't worth doing right now** (removing Dolphin SDK shims, or loading-time optimization — deferred for now).

This document is analysis and a scoped roadmap only — no code was changed to produce it.

---

## 1. How the port actually splits today

Out of the 82 C/C++ files in `port/whole/runtime/`, **25** implement or shim the Dolphin SDK/platform layer, and **57** implement game features, cheats, UI, graphics options, and the randomizer.

### Compiled almost unchanged from the GameCube SDK (`src/lib/`)

- Heap & arena (`OSAlloc.c`, `OSArena.c`)
- AX audio library (`AX*.c`)
- Memory card logic (`CARD*.c`)
- Controller clamp (`PADClamp`) and math/matrix helpers
- GX frontend (`GX*.c`, with write-gather pipe stores redirected to `re4_gx_put_*`)

### Replaced natively in `port/whole/runtime/`

- **OS, threads, memory:** `dolphin_os.cpp`, `os_thread.cpp` (cooperative stackful contexts on one host thread with 1 MB host stacks instead of 6–12 KB console stacks), `mem1.cpp` (reserves 48 MB at `0x80000000..0x83000000`).
- **Disc I/O:** `dvd.cpp` (reads extracted disc folders synchronously with instant callbacks; keeps a big-endian FST copy at the top of MEM1, max `0xC000` bytes).
- **REL modules:** `os_link.cpp` and `module_loader.cpp` (each of the 114 RELs is a native `libre4_<name>.so` loaded with `dlopen` / `android_dlopen_ext`; up to 256 tracked links).
- **Audio:** `dsp.cpp` (C++ replacement of the AX microcode) and `ai.cpp` (32 kHz ring buffer feeding Android audio).
- **ARAM / EXI / Memcard / VI / PAD:** `aram.cpp` (16 MB `calloc` buffer with synchronous `memcpy` DMA), `exi.cpp`, `memcard.cpp`, `vi.cpp`, `pad.cpp`.
- **Graphics & formats:** `gx_fifo.cpp`, `gx_decode.cpp` (command stream decoders for GLES/Vulkan), `yz2_decode.cpp`, and `formats/` (on-load big-endian → host-order converters).

### Why full SDK removal doesn't pay off

- `port/whole/patches/` currently holds **306 ordered patches** layered over the untouched matching `src/` tree by `port/tools/whole_prepare.py`.
- RE4 itself casts pointers to `u32` in ~3,000 places and checks bit 31 / `0x80000000..0x82FFFFFF` for pointer validity (`port/docs/arm64-bestandsaufnahme.md`, `port/whole/patches/0037-valid-ptr-port-memory.patch`, `port/whole/runtime/re4_mem1_map.h`). Moving off the fixed MEM1 base is a rewrite of RE4's code, not just dropping a Dolphin header.
- Replacing `OS*`, `GX*`, `PAD*`, `VI*`, `CARD*`, or `EXI*` would break patch compatibility without raising any enemy, sound, item, or door limit.

---

## 2. Where randomizer limits actually live

| Layer | Constraint | Code evidence | Randomizer benefit if changed |
| --- | --- | --- | --- |
| Dolphin SDK / HW | 48 MB MEM1 ceiling (`0x80000000..0x83000000`) | `runtime/re4_mem1_map.h`, `runtime/mem1.cpp`, `patches/0245-room-heap-larger.patch` | Low today — room heap 4 already gained ~14–15 MB via patch 0245 |
| Dolphin SDK / HW | 16 MB ARAM (`kAramSize = 0x01000000`) | `runtime/aram.cpp:29` | Only helps when paired with RE4's `snd.cpp` / `datactrl.cpp` changes below |
| Dolphin SDK / HW | Big-endian FST & synchronous DVD/ARQ callbacks | `runtime/dvd.cpp`, `runtime/aram.cpp` | Minimal — reads already run as direct file I/O + `memcpy` |
| Dolphin SDK / HW | REL `.so` window above `0x80000000` (LP64) | `runtime/module_loader.cpp:24-40` | None — already solved for all 114 modules |
| Dolphin SDK / HW | Cooperative single-thread `OSThread` scheduler | `runtime/os_thread.cpp` | Low — changing it risks data races in RE4 scripts |
| RE4 engine logic | 4-slot `EmReadModule[4]` (no eviction per room visit) | `src/game/read.cpp:78,510-573`, `include/read.h:30` | **High** — lifts the 4-enemy-kind cap per room |
| RE4 engine logic | Sound ARAM layout (`0x1F4100` base, `0x700000` stream, `0x50BF00` budget, `0xD00000` `ARAM_END`), `0x10000` MRAM enemy pool, `SND_ISS_BLK_MAX 14` (6 enemy blocks), `SND_SEQ_MAX 8` | `src/game/snd.cpp:46,146-151,1555-1569,2721-2733`, `src/game/datactrl.cpp:31,678,856`, `include/snd_drv.h:18,20` | **High** — reduces muted enemy banks alongside `aram.cpp` |
| RE4 engine logic | ESL 256×32 format, script-owned rows, `set` motion presets | `include/global.h:66-81,211`, `runtime/enemy_sidecar.cpp` | High for deeper enemy swaps, but requires per-room/script work |
| RE4 engine logic | `item_save[256]`, `Key_flg[2]` (64 bits), `merchant[64]` | `include/global.h:208,212`, `src/game/merchant.cpp:11` | Moderate — fixed save/game structs |
| RE4 engine logic | `SceAtExecRoomJump` / `SceChapterEnd` & u8 door/room/area fields | `patches/0320-anchor-shuffle.patch`, `runtime/randomizer_doors.cpp` | Already addressed via patches + Stage 6 rework |
| Port sidecar caps | `doors.txt` 256 rows, `items.txt` 512 rows, `config.txt` 16 KB / 256 keys | `runtime/randomizer_doors.cpp:36`, `runtime/randomizer_items.cpp:37`, `runtime/randomizer_config.cpp:26-27` | Easy win if a feature hits a cap |

---

## 3. How to get real freedom inside the RE4 engine (safely)

The reason the randomizer currently freezes or restricts so many enemies and events isn't the Dolphin SDK — it's that **RE4's room scripts, cutscene code, and enemy AI assume specific concrete classes, animations, and slots** (documented in `port/docs/enemy-room-architecture-research.md` and `docs/superpowers/specs/2026-11-28-special-field-protection-and-phase2.md`).

Whenever we want more freedom to change enemies/scripts/events **without crashing**, there are two different strategies:
- **Offline freezing** (what we mostly do now via `EnemyRooms.java`: `DRIVEN`, `KEEPROWS`, `UNTOUCHED`, `PLACES_ONLY`, `SPECIAL_TYPE_KEPT`) — safe, zero engine risk, but leaves lots of rooms and actors vanilla.
- **Engine-level safety seams** (runtime hooks / patches in `port/whole/patches/` + `port/whole/runtime/`) — decouple what the script *asks for* from what *physically spawns*, and guard bad assumptions at runtime.

### The five main crash/lock mechanisms (and the engine-side fix for each)

| Crash / lock mechanism | Evidence in RE4 | Why changing it breaks today | Safe engine-level approach |
| --- | --- | --- | --- |
| **1. Cutscene & event-driven actors (`cEmGanado` hard casts + private fields)** | `r100.cpp:1039-1051` (`setEvtMotion` casts rows 6/7/8 to `cEmGanado`); `r11c` Luis `0x13`/`0x06` uses `R11c_in_ck`; `St_pos`/`St_set`/`Reset_enable`/`evtMot` fields only exist on `cEmGanado` | Swapping a cutscene/scripted actor to a non-Ganado class crashes or hangs the scene when the script reads Ganado-only fields or calls Ganado-only virtuals | **Separate visual/combat identity from script actor.** Either (a) keep a lightweight real/hidden script actor for the cutscene/flag trigger and spawn a randomized enemy separately, or (b) add a guarded script helper / type-checked dispatch instead of raw casts. Real-time cutscenes that animate a specific rig stay safest when decoupled (swap *gameplay* actors, not cutscene rigs). |
| **2. Missing motion presets (`set` byte + swapped event archives)** | `r101` rows `0x3c-0x46` use `set` `0x05..0x0E` whose motions live in `em15` event data; moving them to `em1b` crashed in `MotionSetCore` → `HermiteInterpolation` | `set` indexes a motion preset inside the *destination* module's own archive; a foreign index dereferences null | **Runtime null-safe motion fallback + `set=0` rule.** Guard `MotionSetCore` / `HermiteInterpolation` against missing preset pointers (fall back to idle/default motion and log instead of crashing), and reset `set` whenever an enemy's `id` changes (except rooms whose script requires that preset). |
| **3. Hard-coded kill/alive count gates** | 60 `SceCountEmAlive` call sites across `src/st1..st3`; already partially solved by `patches/0280-count-alias.patch` (aliases `0x2B,0x2C,0x36,0x39,0x3C` into `(0x10,0x20)` checks) | Changing an enemy's `id` makes a room's wave/door/bell check never reach its threshold, soft-locking progression | **Track "logical slot / original row" or general room-count alias.** Extend the `0280-count-alias` pattern (or track original-vs-replacement ID / per-row group tags at spawn time) so scripts ask "are the enemies from this wave dead?" rather than "is id `0x10` dead?" — works for **any** enemy class, including single-id gates (`0x1D`, `0x36`, `0x2B`). |
| **4. Hand-built / code-spawned enemies (`EmSetEvent`)** | 36 `EmSetEvent(` call sites across `src/st1..st3` (e.g. `r100.cpp:164-185`, `r106.cpp:187-233,555-638`) | Bypass `etc/emleonNN.esl` entirely, so offline ESL sidecars can never touch them | **Intercept `EmSetEvent` at runtime** (or hook room spawn wrappers) keyed by `(room, tag/call-site/index)` from a sidecar, skipping cutscene/story-flagged calls explicitly. |
| **5. Slot/budget exhaustion & side-effect bugs** | `EmReadModule[4]` (no eviction), `readEm()` blank-room `Disp_flg` bug (fixed in `0258`), ARAM `0x700000` / MRAM `0x10000` sound overflows (`0289`) | Even a valid enemy choice silently disappears (`Em set failed`), mutes, or crashes sound synth | Expand module slots (Goal A) + sound budgets (Goal B) and keep fail-safe runtime guards (restore flags, null-check allocations, fall back to silent/default instead of crashing). |
| **6. One-shot room flags (`Rsf`/`Scf`) & route-driven jump/door desync** | Confirmed on build `838e11851` at the Verdugo elevator (`r221` ↔ `r220`). `r221.cpp:1065` checks `RsfCheck(G_ROOM_ID, 6)` before unlocking/showing the elevator (`0x41`); entering `r221` backwards from a shuffled room leaves bit 6 (and power bit 5) unset so the gate stays locked. On the first ride down, `r221.cpp:526-531` sets bit 10 and calls `SceAtExecRoomJump(0x22B, ...)` (area `0xFF` jump override), while later rides call `SceAtExecute(0xF)` (the normal `r221:0F` door override). Because Stage 6 picks the `r221` jump row and the `r221:0F` door row independently, the **first ride down** goes to one room and **every later ride down** goes to a different room. Across RE4, rooms also gate props, models, doors, and item pickups on `Rsf`/`Scf` flags set in earlier vanilla rooms (or on `room_id_prev`, e.g. `r220.cpp:172` and `r221.cpp:1078`). | Skipping vanilla order leaves doors/elevators locked, models hidden, and items missing; independent `area 0xFF` jump rows vs. paired door rows split one physical elevator into two different destinations. | **Two-part fix:** (1) Keep `r221` jump (`0xFF`) and `r221:0F` synced (same rule for any dual door+jump transition like `r225:01` + `r225` jump); (2) add a **global/per-room progression-flag unlock layer** — audit `RsfCheck`/`Scf` gates that hide geometry, unlock elevators/doors, or spawn items when entered out of order (and `room_id_prev` checks on elevators/animations), then either seed those non-cutscene/non-key-lock state bits or add a runtime unlock helper so shuffled rooms behave consistently regardless of visit order. |

### Practical mental model: "Decoupled Randomizer Layer"

Rather than rewriting RE4's 108 room scripts one by one or stripping out the Dolphin SDK, the cleanest way to gain **complete control** over the engine is to build one thin **runtime interception layer** underneath RE4's existing APIs (`EmSetFromList*`, `EmSetEvent`, `SceCountEmAlive`/`SceDestroyEm`, `MotionSetCore`, `sceAtFunc_door`, `EmSetDropItem`, item setup, `readEm`):

- Scripts keep running unmodified and stay compatible with the matching `src/` tree and 306-patch chain.
- Sidecars can express rules by logical identity (original room/row/wave), not fragile raw bytes.
- Real-time cutscenes stay intact (or swap visuals only where rigs are compatible), because a script-owned actor is decoupled from the enemy pool.
- Failures degrade cleanly (log + safe fallback) instead of crashing or blanking a room.

> **Important caveat (from `2026-11-28-special-field-protection-and-phase2.md`):** a generic `cEmGanado` dispatcher alone does **not** fake missing Ganado-only work fields (`St_pos`, `St_set`, `Reset_enable`, `R11c_in_ck`, `evtMot`). Keep those genuinely script-owned actors protected or decoupled at the **spawn/event boundary** rather than pretending a chainsaw/boss/spider object *is* a `cEmGanado`.

### Progression flags & missing models/items when rooms are visited out of order (added 2027-01-02)

Real phone test on Stage 6 (`838e11851`) exposed a **sixth** engine-freedom category that door randomization hits immediately: **hidden progression state (`Rsf` room flags, `Scf` scenario flags, and `room_id_prev` checks)**.

**Confirmed example — Verdugo elevator (`r221` ↔ `r220`):**

1. **Why the elevator gate was locked in `r221`:** In `src/st2/r221.cpp:1065-1093`, the elevator cage (`0x41`) stays hidden and the gate stays shut (`r221_moveElevatoDoor(0, 1)`) until `RsfCheck(G_ROOM_ID, 6)` is set (which normally happens only after throwing the switchboard power lever — bit 5 — and surviving the elevator arrival countdown). Entering `r221` from `r220` out of order skips those triggers, so the gate is locked.
2. **Why going down went to a *different* room than the merchant room (`r220`):** `r221.cpp:526-531` switches destinations based on a one-shot flag:
   - First ride down (`RsfCheck(G_ROOM_ID, 10) == 0`): sets bit 10 and calls `SceAtExecRoomJump(0x22B, ...)` (which reads the `r221` **`area 0xFF` jump override** in `doors.txt`).
   - Every later ride down (`bit 10 == 1`): calls `SceAtExecute(0xF)` (which reads the normal **`r221:0F` door override** in `doors.txt`).
   - In `838e11851`, `PcDoorRoute.assignTransitionLandings` picks the `r221` jump row independently from the `r221:0F` link, so the same physical elevator can take you to **room A on the first ride** and **room B on the second ride**. (`r225`'s lift has the same dual door + `SceAtExecRoomJump` pattern in `src/st2/r225.cpp:579`.)
3. **Why models and items can vanish elsewhere too:** RE4 scripts don't just lock elevators on `Rsf`/`Scf` flags — they also hide props, barriers, doors, and item pickups (and check `pG->room_id_prev`, e.g. `r220.cpp:172` and `r221.cpp:1078`) assuming you arrived along the vanilla story path.

**Planned engine-side direction (audit before changing code):**

- **Keep dual door+jump transitions in sync** (`r221:0F` + `r221` jump; `r225:01` + `r225` jump) so a single elevator always leads to the same room on the first ride and every repeat ride (and check whether the `r221` first-ride chapter-end jump `r22B` should be skipped or always routed to `r221:0F`'s partner).
- **Survey all `RsfCheck`, `ScfFlagChk`/`ScfCheck`, and `room_id_prev` gates across `src/st1..st3`** that control:
  - door/elevator/shutter open state & visibility;
  - item/pickup spawn visibility;
  - required-room entry state (`r220`/`r221`/`r225`, etc.).
- **Separate "should be unlocked when randomized" from "real progression locks":** never blindly flip every flag (that would skip key-item doors, puzzles, or break boss events/cutscenes). Instead, target a curated/runtime-gated set — similar to how PC randomizers set safe quality-of-life progression flags or bypass one-shot `room_id_prev` checks when doors are shuffled.
- **Keep `doors.txt` arrival/animation behavior sane:** when `room_id_prev` isn't vanilla (e.g. entering `r220` or `r221` from a random room), decide whether elevator animations should auto-skip to "doors open at landing" instead of leaving the player trapped or confused.

---

## 4. Capacity & budget roadmap

### Goal A — More enemy types per room (bypass `EmReadModule[4]`)

**Real owner:** RE4 engine (`src/game/read.cpp`), mirrored by launcher & sidecar guards. Not a Dolphin SDK limit.

- **Current state:** `EmReadModule[4]` holds four slots with no eviction; `EmReadInit()` clears all four on every door transition (`src/game/read.cpp:510-573`). Ashley already got a dedicated slot via `patches/0279-ashley-dedicated-module.patch` (`AshleyReadModule`), proving the slot pattern is cleanly patchable.
- **What has to change together:**
  1. New patch enlarging `EmReadModule` (e.g., 4 → 8 or 16) in `include/read.h` and `src/game/read.cpp` (`EmReadInit`, `SearchEmModule`, `pullEmModule`, and any callers iterating `< 4`, including `src/game/exception.cpp`).
  2. Update `runtime/enemy_sidecar.cpp:153` (`++kinds > 4`) to match the new slot count.
  3. Update `EnemyShuffle.java` (`fits`, `overBudgetRooms`, `verify`) and its tests.
  4. Audit **both** room heap 4 usage (`RE4_MEM1_HEAP_END`, already expanded by patch 0245) and enemy sound bank limits (Goal B) — otherwise extra enemy kinds either fail heap allocation or spawn silent / risk synth crashes.
- **Verification needed:** fresh `whole_prepare.py`, `check_enemy_java.py`, sidecar tests, and phone testing of crowded rooms (e.g., r101, r11c, castle halls) with >4 active enemy kinds.
- **Watch out for:** the `set` motion-preset rule, heavy model family cap (2 heavy kinds / 1 El Gigante), and script-owned rows remain separate engine limits even with more module slots.

### Goal B — Fewer muted enemy sounds (expand ARAM + sound driver limits)

**Real owner:** Split between the Dolphin SDK shim (`runtime/aram.cpp`) and RE4's sound subsystem (`src/game/snd.cpp`, `src/game/datactrl.cpp`, `include/snd_drv.h`).

- **Current state:**
  - `runtime/aram.cpp:29` allocates `kAramSize = 0x01000000` (16 MB).
  - `src/game/snd.cpp` hardcodes the entire ARAM map: enemy/room base `0x1F4100` (room budget `0x50BF00` up to `0x700000`), streams `0x700000..0x800000` (`SndStrAramAddr[4]`), `ARAM_FREE_BASE = 0x800000`, subscreen/swap `0xD00000..0x1000000` (`cDataSwap.cpp`, `sscrn.cpp`, `datactrl.cpp` `ARAM_END 0xD00000`).
  - Enemy MRAM metadata pool starts at `SndMem.mram_end` with `mram_base_addr_bgm = SndMem.mram_end + 0x10000` (`snd.cpp:150,1513`) — **64 KB**, tight even when ARAM has space.
  - `include/snd_drv.h:18,20` caps total blocks at `SND_ISS_BLK_MAX 14` (only 6 enemy blocks, slots 8..13) and sequences at `SND_SEQ_MAX 8`.
  - Expanding `kAramSize` in `aram.cpp` alone changes **nothing** for RE4 sound until the hardcoded addresses in `snd.cpp` / `datactrl.cpp` / `cDataSwap.cpp` / `sscrn.cpp` move too.
- **Note on the two observed sound failures:** `port/docs/enemy-randomizer-foundations.md` §3.2 documents both (1) ARAM overrun past `0x700000` (`__SYNSetupSample` crash) and (2) synth voice lookup crash (`__SYNGetWavetableData` on r101 `em1b`). Budget growth directly solves (1) and MRAM pressure; whether it completely eliminates (2) still needs live phone confirmation with `patches/0289-experimental-enemy-sounds.patch` and `runtime/enemy_sound.cpp`.
- **What has to change together:**
  1. Grow `kAramSize` in `runtime/aram.cpp` (e.g., 32 MB or 64 MB) and confirm `mainMemory` / DMA bounds checks keep matching.
  2. Patch `src/game/snd.cpp` to place enemy/room banks into a wider ARAM region (either shifting `0x700000`/`0x800000`/`0xD00000` cleanly alongside `datactrl.cpp`, `cDataSwap.cpp`, and `sscrn.cpp`, or moving only the enemy pool above `0x1000000` so vanilla regions never shift).
  3. Expand the `0x10000` MRAM metadata slice between `SndMem.mram_end` and `mram_base_addr_bgm` (remembering `str_buf[i]` starts right after `0x10000` in `snd.cpp:126`!).
  4. Raise enemy block slots beyond 6 (raising `SND_ISS_BLK_MAX` and updating `snd_em_id[6]`, `UseAramSize[14]`, `callErr[14][32]`, `SndReadInit`, `SndEmDataReadCheck`, and `patches/0289-experimental-enemy-sounds.patch`) only if pairing with Goal A (>4 enemy kinds).
  5. Keep `runtime/enemy_sound.cpp`'s allocation guard and the global-mute fallback intact until real-phone testing proves the expanded pool + synth stability.

### Goal C — Faster loading and generation (deferred by owner)

*Deferred for now — owner is not prioritizing load-time optimization yet.* Kept here briefly for reference: `runtime/dvd.cpp` and `runtime/aram.cpp` are already synchronous file I/O + `memcpy`. If revisited later, profile `re4_formats_timed` and Java retry loops first before adding caching.

### Goal D — Lifting the 48 MB MEM1 ceiling

**Real owner:** Deep RE4 engine constraint (not just `runtime/mem1.cpp`).

- **Current state:**
  - `mem1.cpp` maps 48 MB at `0x80000000..0x83000000` (already double a retail GameCube's 24 MB).
  - Patch `0245-room-heap-larger.patch` already raised `SysMem.Heap_end_addr` from `0x817F4000` to `0x826F4000` (`RE4_MEM1_HEAP_END`), giving room heap 4 an extra ~15 MB (ILP32) / ~14 MB (LP64).
  - Above `0x826F4000` lie the port's fixed MEM1 slots (`runtime/re4_mem1_map.h`): FST (`48 KB`), cheats (`5 MB`), EU `core.das` alt (`3 MB`), EU `option.dat` alt (`1 MB`), ending at `0x83000000`.
  - `VALID_PTR` / `VALID_PTR2` (`patches/0037-valid-ptr-port-memory.patch`) and dozens of engine checks hardcode `0x80000000..0x82FFFFFF`, and bit 31 of `u32` addresses is used as a flag/pointer discriminator across RE4.
- **Practical approach (low risk first):**
  1. **Step 1 (easy, if needed):** relocate the port-only regions (`RE4_MEM1_CHEAT_ADDR`, `CORE_ALT`, `OPTION_ALT`) out of `0x82700000..0x83000000` into host memory (accepted via `re4_valid_port_ptr`) or higher inside the LP64 `< 4 GB` window. That frees ~9 MB inside `0x80000000..0x83000000` for room heap 4 with minimal engine risk.
  2. **Step 2 (medium):** audit whether expanding MEM1 past `0x83000000` (e.g., to `0x84000000` or `0x88000000`) is safe on both ARM32 and ARM64 (`module_loader.cpp` / `game_window.cpp` window layout, `VALID_PTR`, `VALID_PTR2`, `mem1.cpp`, `re4_mem1_map.h`, `gx_fifo.cpp`, `aram.cpp`). Only do this if Step 1 + patch 0245 still actually run out of room heap 4 in real logs.
  3. **Do NOT** try to remove the fixed `0x80000000` base itself — the payoff is zero relative to rewriting ~3,000 `u32` pointer casts in RE4.

---

## 5. Recommended order

1. **Keep the Dolphin SDK shim layer as-is.** Treat `dolphin_os`, `gx_*`, `vi`, `pad`, `memcard`, `exi`, and `os_link` as a stable floor.
2. **Finish Stage 6 door/route rework first** (`docs/superpowers/handoffs/2026-12-27-stage6-prep-handoff.md`) — highest immediate gameplay payoff, unrelated to SDK limits.
3. **Build engine-freedom seams incrementally (Section 3)** — prioritize the **progression-flag (`Rsf`/`Scf`/`room_id_prev`) and dual door+jump transition audit** (starting with `r221`/`r220` and `r225`, plus missing models/items when rooms are visited out of order), then general wave/count-alias tracking (extending `0280-count-alias.patch`), null-safe `MotionSetCore` fallback, and optional `EmSetEvent` interception; keep cutscene/story-owned actors decoupled rather than forcing raw `cEmGanado` casts.
4. **Goal B (enemy sounds: ARAM + `snd.cpp` MRAM/ARAM budgets)** — smallest capacity win with immediate audible benefit, once real-phone testing confirms which sound failures are pure budget pressure.
5. **Goal A (>4 enemy kinds: `EmReadModule` expansion)** — biggest enemy-variety unlock; do after (or alongside) Goal B and verify room heap 4 headroom.
6. **Goal D (MEM1 beyond 48 MB)** — defer unless room heap 4 actually overflows after Goals A and B; reclaim the 9 MB of port-only slots first before extending `RE4_MEM1_END`.
7. **Sidecar caps** (`doors.txt` 256, `items.txt` 512, `config.txt` 16 KB / 256 keys) — bump writer, reader, and tests together only when a feature approaches a cap.
8. **Goal C (loading/generation speed)** — deferred by owner until needed.
