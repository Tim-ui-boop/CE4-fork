> **2026-12-09 historical-file notice:** this topic file records an earlier
> pool/enemy investigation. It is not the current project status or a pending
> task list. Read `.harness/memory.md` and
> `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md` first.

 for r111's blank room: four dealt enemy kinds no
  longer collide with Ashley's module.
- `port/tools/enemy_random_table.py` emits a Java `SPAWN` table; r117 rows 0x50/0x51 and r118 rows
  0x79-0x7f now join the ordinary enemy deal. r118 row 0x78 is kept DRIVEN: it is id 0x3b TRUCK
  and the script stores its pointer in `r118_work->em`. The real dogs are 0x82-0x84 (id 0x22),
  only their be_flag is cleared, so they stay eligible. Ashley's 0x03 is no longer a Java FORCED
  enemy module. The runtime `.inc` is deliberately unchanged.
- Design: `docs/superpowers/specs/2026-11-26-ashley-module-and-script-spawn-design.md`;
  plan: `docs/superpowers/plans/2026-11-26-ashley-module-and-script-spawns.md`.
- Offline checks all green: `check_ashley_slot.py` (patch applies), `check_enemy_rooms.py`
  (SPAWN/FORCED assertions), `check_script_spawns.py` (each SPAWN row changes in >=1 seed; 0x78
  and r102 0x4C never change identity), `check_enemy_java.py`, `run_all_lists.py` with
  `RE4_OPTIONS=31460375`, `check_module_guard.py`. `check_hooks.sh` showed the same two
  pre-existing errors on patched and base read.cpp/main.cpp; CI compiled the real patch.

Next: user installs build 6315 and playtests r111 (traps should spawn) plus the church interior and
storm rooms (Ganados should change family). If blank rooms persist, pull logcat and check the exact
`Em set failed` id and module count.



## 26 Nov 2026 — Phase 2 implemented OFFLINE, deliberately unpushed (user had to leave)
Local branch `feature/enemy-module-guard` at `e40f8be9` has uncommitted Phase 2 work; do NOT assume
it is on GitHub. User asked to stop after fixing checkpoints, before any push or CI build, and has
still not playtested build 6315. Resume by reviewing the working tree, then commit locally only if
still green; push/CI only after the user reports a playtest of 6315.

Local Phase 2 changes:
- `port/whole/patches/0257-count-alias.patch` (untracked): sce_com.cpp aliases 0x2B/0x2C/0x36/
  0x39/0x3C only for exact SceCountEmAlive/SceDestroyEm(0x10,0x20) while the gate is active. Never
  writes em->id. Patches 0255/0256 are already taken.
- `enemy_sidecar.cpp` exports `re4_randomizer_enemy_active()`; declared in `re4_runtime.h`; flag set
  only after a valid list is served, cleared when marker/list is missing or damaged.
- `enemy_random_table.py` emits Java `ALIAS` for rooms whose only SceCount/Destroy calls are the
  exact canonical range; single-id rooms (r11e/r207/r21d/r224/r307/r309/r30c/r310/r327) are false.
  Runtime `.inc` is deliberately unchanged. `EnemyShuffle.java` skips the `counted()` restriction
  only when `EnemyRooms.alias(room)` is true.
- Design `docs/superpowers/specs/2026-11-26-phase2-count-alias-design.md`; plan
  `docs/superpowers/plans/2026-11-26-phase2-count-alias.md`.
- New offline checks: `check_count_alias.py`, `check_count_gate.py`, `check_count_deal.py` all GREEN,
  plus check_enemy_rooms/java, script_spawns, module_guard, ashley_slot, and run_all_lists with
  `RE4_OPTIONS=31460375` GREEN. Count deal proves r101 gains a newly dealt 0x36 while vanilla
  boss rows in single-id-count rooms remain unchanged.
- User correction retained: r118 row 0x78 is TRUCK 0x3b with a stored pointer, not the dog; dogs
  0x82-0x84 stay eligible.



## 26 Nov 2026 — Phase 2 committed locally (16fffcd5), still not pushed

Resumed from Chat3. Re-ran the whole offline suite from the workspace root (the checks resolve
paths from the workspace root, not their own folder — running them from `.harness/analysis` gives
false "patch missing" / `ModuleNotFoundError: emlist_dump` failures). All nine green:
check_count_alias, check_count_gate, check_count_deal, check_enemy_java, check_enemy_rooms
(108 rooms, 45/11/52), check_script_spawns, check_module_guard, check_ashley_slot, run_all_lists
(seeds 1/42/777). The Phase 2 work was then committed locally on `feature/enemy-module-guard` as
**16fffcd5**, on top of pushed `e40f8be9`. Working tree clean apart from untracked `.harness/` and
`.superpowers/`. GitHub `feature/enemy-module-guard` and `ci/enemy-module-guard` are still at
`e40f8be9`; nothing of Phase 2 exists on GitHub.

**Wording correction (user pushed back):** do NOT call r111's symptom "traps don't spawn". The
user's report is that **the room does not render** (blank world, menus and sound fine). The
mechanism is that the dealer wrote a third kind whose module could not load — log
`EmSetFromList() Em set failed, Id = 2a` x3, and `0x2a` is the trap kind — so the list never
spawned and the room stayed empty. Say "blank room / room does not render" to the user; `0x2a`
traps are the internal cause, not the complaint. Ashley is NOT one of the four enemy slots
(cPlAshley is constructed directly, PlReadModule is separate, r111.cpp has no Ashley spawn), so
the blank room is a module-slot collision, not an Ashley slot.

Build 6315 (CI 45722497791) is still uninstalled and unplaytested. Gate unchanged: playtest 6315
before pushing 16fffcd5 or starting CI.



## 26 Nov 2026 — CRASH r118 on build 6315: root cause found (sound-bank silencing of a vanilla module)

User report: "Game crashes on build 6315 as soon as you leave the church (r118)".

Logcat (pid 21765, crash 16:51:27, process uptime 60s, installed versionCode 6315):
```
16:51:27.709  randomizer: em/em17.drs: sound bank skipped (dealt enemy list)
16:51:27.710  OSReport: DVD: Read File: em/em17.drs
16:51:27.716  formats: archive em/em17.drs part 0.0 (0x812cefc0..0x81680640) overlaps em/pl11.drs ... stale
16:51:27.718  formats: em/em17.drs part 0.0: archive
16:51:27.719  SIGSEGV fault addr 0x58fe02fe (SEGV_MAPERR)
```
Native stack: `R118Init()+540` -> `EmSetFromList2+524` -> `cManager<cEm>::create+176` ->
`cEmMgr::construct+76` -> `EmReadSearch+564` -> `setEmModule+268` -> `DLL_Link+16` -> `OSLink+268`.

### Root cause (NOT the Ashley patch, NOT Phase 2)

The dealer writes every id it dealt into `randomizer/enemies/no-sound.txt`, and `dvd.cpp` rewrites
that module's DRS part table on read: the type-4 sound-bank record becomes the empty marker
`0xFFFFFFFE, size 0, offset = file size`. That is correct ONLY when the module was introduced by
the deal. It is WRONG for a module the retail disc already loads in that room, because the marker
sets the part's offset to EOF, so the part's length becomes `fileSize - 0x400` instead of the real
`body_len`. `readEmData` then computes `bssSize = len - dataSize` from that inflated length:

| module | real REL | vanilla bssSize | silenced bssSize | inflation |
|---|---|---|---|---|
| em17 | 0x678d8 | 0x678e0 (exact) | 0x1fac00 | 4.9x |
| em1d | 0x67c1c | 0x67c20 (exact) | 0x220140 | 5.2x |
| em36 | 0x142dc | 0x142e0 (exact) | 0x1aaf80 | 21.2x |

`setEmModule` then copies that many bytes out of a much smaller REL and `OSLink` relocates garbage
-> SIGSEGV. (The `DLL_BSS_MAX 0x80` check does not catch it: it tests `pDll->bssSize` from the REL
header, which is still the real 0x2b.)

### Why r118 specifically

r118's rows 0x79-0x80 are vanilla id **0x17** (`Ganado 1-c2`, torch) and 0x82-0x84 are id 0x22.
`EmFileTbl[23] = {0x32,...}` -> `FileTbl[50] = em/em17.das`, so **enemy id 0x17 -> em17**.
`R118Init` calls `EmSetFromList2(0x79..0x7F, 1)` only when `SCF_R117_FIND_ASHLEY` is set, i.e.
exactly when the player leaves the church. Seed 2355 dealt r118 rows to 0x1b plus left row 0x7d at
0x17, and `no-sound.txt` contained em17 -> the room's own vanilla module got its part table broken
-> crash on room entry.

### The real bug is broader than r118

Silencing is applied per dealt id, not per *newly introduced* id. Of the 13 modules seed 2355
silenced, **10 are modules the retail disc already uses** (em12, em13, em15, em16, em17, em1b,
em1d, em20, em2b, em39). Only em36, em2c, em3c are genuinely new. Any room whose vanilla ids
survive a deal can hit this. Seed sweep: every one of seeds 1/42/777/2355 silences em17.

### Fix

`no-sound.txt` must list only ids the deal *introduced* into a room, never an id that is the
vanilla id of a row still present in that room (and never an id any vanilla list uses). Safest
minimal fix: emit `moduleName(chosen)` only when `chosen` is not a vanilla id in the room being
dealt. Cheapest correct rule: skip any id present in the disc's own ESL files for that room.

Secondary hardening (do both): in `dvd.cpp`, when the empty marker is written, also verify the
part-0 extent still covers `body_len`; and/or refuse the rewrite unless the module is not already
used by the vanilla list. Even better: don't rewrite the table at all for modules the disc already
loads — silence only modules absent from the vanilla lists.



## 26 Nov 2026 — CORRECTION to the r118 crash analysis + fix shipped (mute disabled)

The previous note's "part-size inflation" mechanism was WRONG. The log shows em17's part 0 spans
exactly its real body length (0x3B1680); `readEmData`'s `len` is record 0's size, which silencing
never touches, so bssSize is identical muted or not. Also disproved: "muting generically breaks
linking" — the r100 phone test (run 45418178825, user-confirmed) loaded and fought MUTED em36.
And "libre4_em17.so missing" is dead too: em17 is in config.yml, CI was green, so it built.

What the crash log actually supports: r118's ACTIVE dog rows (0x82-0x84, alive=1, dealt to
0x17/0x1b/0x1b) spawn before R118Init's scripted 0x79-0x7F rows, so em17 was the FIRST enemy
module OSLink of that session (explains zero prior "OSLink: module em*" lines). It crashed inside
OSLink (pc OSLink+268, fault 0x58fe02fe = byteswap of platform-space 0xfe02fe58) on the
first-ever em17 load on the phone. The mute line in the log may be a red herring — it fires
whenever a muted module is read, causal or not.

Policy change shipped anyway (defensible on its own): sound-bank muting is DISABLED in
EnemyShuffle.dealRoom. Reasons: (1) every pool kind is a kind the retail disc uses somewhere
(all 14 pool ids verified against all 13 ESL files, id byte at EM_LIST+0x01), so a global mute
always rewrites a module vanilla rooms can load; (2) no-sound.txt is global per module and cannot
express per-room muting, which is what the ARAM concern actually needs; (3) muting never proven
to fix anything (the r101 synth-crash experiment was left open). With muting off, every module
load is byte-identical to the vanilla disc. If ARAM overruns show up later, design per-room bank
relief then.

New check: `.harness/analysis/check_no_silent_vanilla.py` — deals seeds 1/42/777/2355/31337 and
asserts no-sound.txt is empty. GREEN. Full suite green (9 checks).

State: fix committed locally on `feature/enemy-module-guard` on top of 16fffcd5 (Phase 2 count
alias, offline-green, gate satisfied since 6315 was playtested and crashed). r118's ALIAS is
false so Phase 2 is inert there — attribution stays clean. Next: push + CI build; if r118 STILL
crashes with muting off, the mute is exonerated and the em17 module load itself needs a host
runtime repro (port/whole host build with the real em17.drs) — do NOT re-enable muting.



## 27 Nov 2026 — r118 crash ROOT CAUSE PROVEN (port engine bug, NOT the randomizer) + fix

Mute fix (2264eb57, build 6317) did NOT fix it: same crash, same fault addr 0x58fe02fe, seed 1111.
That exonerated muting completely. Deeper diagnosis with the fresh 6317 log + disc math PROVED the
real bug in `port/whole/runtime/os_link.cpp`:

1. r117's church cutscene links pl11 (its REL header lives INSIDE its archive in the game heap) ->
   OSLink inserted that header into the GameCube module list at MEM1+0x30C8.
2. r117 ends, pl11's archive is freed by the game heap.
3. r118 init: em17's 3.9 MB body allocation lands on the same heap memory. The log line
   "archive em/em17.drs part 0.0 (0x812cefc0..0x81680640) overlaps em/pl11.drs part 0.0
   (0x812c8740..0x813ce500)" proves the reuse.
4. OSLink for em17 walked the module list (its "linked twice" diagnostic + inList), reached the
   dangling pl11 node, read `next` from the freed header — which now holds em17 archive bytes —
   and dereferenced it. PROOF: pl11's header address = 0x812c8740 + rel_offset 0x105420 =
   0x813cdb60, which is em17 body offset 0xfeba0; the disc bytes there are
   `02a801f8 fe02fe58 012ffff6 00000016` -> ->next = 0x58fe02fe = EXACTLY the fault address.
   Also matches registers: x19=0x81618d60 = em17 header (0x812cefc0+0x349da0), x23=0x800030c8
   (list head), x24=0x58fe02fe. Reproduced identically on 6315 and 6317.

So: vanilla would crash here too — this is a port engine bug on the church-exit path that the
randomizer playthrough merely surfaced. The GC original never walks this list during gameplay, so
its dangling entries were harmless; the port's added walk turned them fatal.

Fix shipped (local commit on feature/enemy-module-guard): os_link.cpp keeps a port-owned registry
(sListed[256], address-only scan) for membership; the "linked twice" diagnostic walk is deleted;
OSLink/OSUnlink no longer read or chain through game-memory nodes; the GameCube list is left
untouched (nothing else in the port reads it — verified by grep). Membership semantics are
unchanged (address set), finalize-on-unlink preserved. Syntax-checked with clang -fsyntax-only.

Caveat: no offline runtime repro of the full module load (host build too heavy); CI compilation +
user playtest is the verification. If the church exit still crashes on the next build, the next
suspect is the same class of bug elsewhere (e.g., something else reading MEM1 globals) — but the
fault-address math made this diagnosis near-certain.



## 27 Nov 2026 — r118 crash layer 2 PROVEN and fixed: patch 0256's private slot dangles across doors

Build 6318 (module-list registry fix) got PAST em17/em3b OSLink — both linked, the registry fix
worked — and crashed one layer deeper: `cSubAshley::modelSet` → `cModel::modelInit` at
0xf102bf46, reading Ashley's archive pointers (SUB_ARC base+0x3E0 / +0x14EA0, the crash registers
x1/x2) from memory em17's body had recycled.

Full mechanism, proven from the heap log + src/game/main_mem.cpp + game.cpp:
1. pl11 (Ashley companion, enemy id 3) is loaded during the r117 church cutscene via the patch
   0256 private slot `AshleyReadModule`; `construct` calls `EmReadSearch(id, 0, 0)` — size 0 — so
   the slot's `DataSize >= malloc_size` guard always passes. Block: 0x812c8740, 0x105dc0 (heap log
   "DVD: Mem Alloc: 812c8740 Size:00105dc0").
2. At EVERY door transition game.cpp runs `EmReadInit()` (clears the four enemy slots) and then
   `gameRoomMemInit()` → `MemReplaceHeap(3, 4)`. Heap 3's handle is already -1 after the first
   door, so MemReplaceHeap takes the else branch and **recreates heap 4 over its full original
   range** — every block the previous room allocated dies with no free call (main_mem.cpp
   MemReplaceHeap/MemCreateHeap; MemCheckHeapEnd only matters while heap 3 is alive).
3. Patch 0256 deliberately keeps the private slot out of EmReadInit, so the slot survives the door
   holding a pointer into the destroyed heap. Pre-patch the companion lived in a normal enemy
   slot, which EmReadInit cleared right there — coherent by construction.
4. r118: em17's 3.9 MB alloc (0x812cefc0, inside the dead block's range — the allocator naturally
   reuses it) recycles Ashley's data; `EmReadSearch(3)` hits the stale slot (pData != NULL, id == 3,
   DataSize >= 0); cSubAshley::modelSet reads garbage → SIGSEGV. Also explains why r117 itself
   works: the module loads and is used within one room, no door crossed.

Fix shipped (3837c592): game.cpp door path calls `ReleaseAshleyModule()` right after
`EmReadInit()` — while the block's heap is still current (Mem_free frees to CurrentHeap; after
gameRoomMemInit the heap is gone, so the order matters). The next SubCharInit re-reads the module,
exactly like the four enemy slots. Within-room r117/r11c event swaps unaffected. Design doc
corrected ("released only at hard/soft reset" was wrong — the memory never survives doors).

Diagnostic chain so far: layer 1 = port's OSLink walked stale module-list nodes (fixed with the
port-owned registry, 7f903fdc); layer 2 = patch 0256's slot vs the per-door heap recreation
(fixed 3837c592). Both are port/patch bugs, NOT randomizer bugs — the randomizer playthrough
surfaced them. Remaining risk: another latent layer; if the next build crashes elsewhere, pull
logcat and repeat the same method (crash registers + heap log + main_mem.cpp).



## 27 Nov 2026 — r111 crash (build 6320): the synth fault muting prevents; muting restored (059393cb)

User report: Ashley fix works (r118 passes; pl11 re-reads cleanly at every door — the fix proven in
the log), but r111 now crashes immediately on entry.

Crash: SIGSEGV in `iss_new_voice_work` <- `Snd_iss_manager` <- the audio frame callback, fault
0x101e47b6f0, 15 ms after r111's dealt kinds loaded and linked (em36, em1b, em16, em2a — the log
shows all four OSLinks finishing at 03:54:42.8–43.0, crash at 43.009). This is the documented
synth fault for dealt banks ("fault in the synth when their voices play"); em36 (Regenerator) is
the r101-era known faulter. r111's four kinds + Ashley's own slot = no slot pressure; the crash is
purely audio.

Conclusion: removing muting (2264eb57) was based on a suspicion the later fixes disproved. The
muting mechanism itself was always mechanically safe (the "part-extent inflation" theory was wrong;
byte geometry proved bssSize identical muted or not; r100/r101/r103/r104 playtests ran muted for
weeks). Fix 059393cb restores `silent.add(moduleName(chosen))` for every dealt id — the exact
proven r100/r101 behaviour (seed 2355's mute list matches the recorded pre-6317 one).

check_no_silent_vanilla.py (wrong premise) deleted; new check_dealt_muted.py asserts every seed's
mute list is non-empty and pool-only. Full suite green (javac, rooms, script spawns, module guard,
Ashley slot, run_all_lists).

Open issue (documented, not blocking): WHY dealt banks fault the synth (r101: __SYNGetWavetableData
bad pointer with ~1.4 MB ARAM free; r111: iss_new_voice_work). A real per-room bank design could
sound dealt enemies, but the global mute is the proven safe state.

State: feature/enemy-module-guard at 059393cb, pushed to feature + ci branches; CI run pending
after 165 (6320). Version chain: 6315 e40f8be9 → 6320 4e101e42 (all green except the failed
3837c592 build, superseded). The player's confirmed-good path now: r111 renders? (mute restored),
r117/r118 + church exit fixed.



## 27 Nov 2026 — two playtest fixes shipped (0f423e4d, CI 167): trader protection + speed cheat off Ashley

User reports after 6321: r111 renders correctly now (mute restoration worked). Two urgent issues:

1. **Merchants were randomized.** The deal loop swapped every row's id with NO check of what the
   row was (poolId() was only used for the module budget). The disc's own name table
   (src/t_emlist/t_emlist.cpp EmListIdTbl) calls enemy id **0x18 "Trader"** (module em18). Trader
   rows sit in ordinary rooms the dealer touches -> the r102 underground-passage merchant became a
   pool enemy. Fix: dealRoom skips id 0x18 rows entirely (before the driven/appearance branch);
   the budget loop already reserved their slot (!poolId). New check check_trader_untouched.py:
   5 seeds x all lists, all 105 trader-row instances byte-identical. GREEN.

2. **Leon speed cheat sped Ashley too** (ladder climbs broke). pl_npc.cpp cSubChar::move had its
   own UNGUARDED Kaiouken repeat (player.cpp's copy got the r_no_0==0 && r_no_1<=5 guard in patch
   0255, the sub-char copy got nothing). The global DBG_KAIOUKEN/PlKaiou flag repeated the
   partner's whole state machine per frame. Fix: block deleted from pl_npc.cpp (partner never
   repeats); player.cpp guard untouched (Leon still works). byte_views.json pl_npc.cpp entry
   3203 -> 3192 (line shift).

**Merchant table, verified against the user's disc** (they confirmed the installed app uses the
retail NA GameCube discs they imported; the workspace ISO hash-matches files-us.tsv, so disc
parity holds). Trader (id 0x18) rows exist in 16 rooms:
r102, r105, r10d, r10e (2 story lists), r112, r200 (3 lists), r202 (3 lists), r20b (2 lists),
r220, r229, r22a, r30a, r312, r31a, r329, r331.
The user's Google list (retail placement) names 29 rooms; 18 of them have NO trader ESL row in
this disc (r107, r118, r11c, r11d, r10f, r204, r20a, r20c, r207, r210, r21d, r217, r300, r303,
r306, r316, r31d, r326) — if those merchants exist, they are script-spawned (EmCreate directly),
which the dealer never touches anyway. Conversely the disc has traders their list lacks (r105,
r112, r20b, r30a, r329). The ESL rows are what the dealer could corrupt; all protected now.

Verification: full offline suite green (javac, rooms, script spawns, module guard, ashley slot,
dealt-muted, run_all_lists) + whole_prepare.py on a case-sensitive clone (catches line shifts) —
this is now the standard pre-push gate. CI run 167 green, artifact versionCode 6322.
User must RE-DEAL after installing (trader protection lives in the dealt lists).



## 27 Nov 2026 — farm budget fix + r100 opened (3d5c8818, plan 2026-11-27-farm-budget-dog-r100.md)

User reports on 6322: every seed looks the same (farm = all villagers, no bosses/elites); r100's
crows/traps never randomize; "old seed enemies" after re-dealing. User decisions: animals
INCLUDING CROWS and traps are safe to randomize; the dog Leon saves must stay a dog.

**Farm root cause (reproduced offline):** dealRoom's budget loop reserved a module slot for every
row whose id wasn't a pool id (`|| !poolId(id)`). r103's vanilla cows 0x26 / birds 0x28 / dog 0x21
+ the forced corpse 0x12 filled all four slots before any pick -> every row hit the reuse fallback
(`kinds.iterator().next()` = 0x12) -> 18 rows of villagers under every seed. The "old seed" report
was this saturation (every seed converged to the same villagers), not staleness — the sidecar
reads the dealt lists fresh per room load.

Fixes: (1) the budget reserves slots only for rows that KEEP their id (driven, bomb, set 0x25,
trader 0x18, keep rows); swappable rows are budgeted by their NEW id via fits(). (2) The
reuse-fallback skip (`pick == null && kinds.isEmpty()`) now adds the row's vanilla id to the
budget — run_all_lists caught the leak as a five-module room (r20a seed 42: {0x15,0x16,0x23,0x2b,
0x2d}) under its elite-only options (RE4_OPTIONS default 0x18011 — basics off; the harness deals
differently from the launcher's 31460375). (3) r100 opened: KEEP cleared, OPEN_HAND override (its
script counts/indexes Em_list so it would auto-classify PLACES_ONLY), SPAWN[0x100] = horde rows
3,4,5,0x12,0x13,0x26,0x27 + house 0x25 + after-state 0xA-0xE,0x1D,0x7A (verified r100.cpp:
W->ems[] + r100_trap_set). Rows 6,7,8 stay DRIVEN — r100_trap_set hard-casts them to cEmGanado
for setEvtMotion (a non-Ganado id there = corruption). Row 9 = the story dog in the village fight.

**Story-dog protection:** new KEEPROWS table (generator KEEP_ROWS dict) — r103 row 0x56 (the trap
rescue) and r100 row 0x09 (the after-state fight); exact disc bytes, never dealt, slot reserved.
check_trader_untouched now guards trader + story rows (115 rows x 5 seeds byte-identical).

check_enemy_rooms: 46 open / 10 untouched / 52 places-only + r100 SPAWN/KEEP assertions (rows
6/7/8/9 must not join the deal). Farm probe (VILLAGE off): r103 now 1 legit Salvador-pick villager
vs 18 forced before. Full suite green. CI run pending after 167; versionCode will be 6323.

Launcher facts confirmed: dealRooms(dataRoot, discFiles, seed, options, ratios); MainActivity
passes the toggle-built opts + ratio steppers; run_all_lists uses its own 0x18011. RE4 disc parity
(user statement): the installed app uses the retail NA discs the user imported; the workspace ISO
hash-matches files-us.tsv, so local analysis = device data.



## 27 Nov 2026 — "nothing randomized" report: deals succeeded; pool nearly empty on phone (002bd262, CI 170)

User report after 6323: two seeds, played to farm, "nothing randomized at all", suspects broken logic.

Logcat evidence (authoritative; phone uses the same retail discs as the workspace ISO):
- `EnemyShuffle: Dealt all story rooms from the pool. Seed 1110` and `Seed 114808` — both deals succeeded and wrote lists.
- `randomizer: etc/emleon00.esl: the launcher's dealt enemy list (8160 bytes)` for both sessions — the sidecar SERVED them; the game used the dealt lists.
- `randomizer: em/em12.drs / em15.drs: sound bank skipped` and OSLinks: em2a (traps), em26 (cows), em28 (chickens), em21 (dog), em23 (crows), em12 (villagers), em15 (Dr Salvador), em2b. i.e. vanilla farm families + exactly ONE pool family (em15). No zealot/soldier/JJ/Garrador/Regen/Verdugo module ever linked.
- Offline reproduction of the SAME seeds with VILLAGE-off options produced massive variety (seed 1110: r100 16 Verdugos, r103 4 Salvador + 13 JJ; seed 114808: r100 20 JJ, r103 14 Verdugo) — so the Java deal logic is NOT broken.

Diagnosis: the effective pool on the phone was almost empty — most enemy checkboxes off, or their ratio steppers on Off. RATIO_STEPS = {0,2,4,8,12,20}: one click past 20 wraps to Off; easy to hit. An empty pool still "succeeds": every row falls into the reuse/vanilla fallback, and the only picks were Dr Salvador's, whose ids are villager models — so the game looks completely vanilla. This also explains seeds looking identical.

Response shipped (002bd262, CI 170 green): MainActivity's deal result now shows the exact enabled pool with each member's ratio, warns loudly when the pool is empty, and logs `deal summary: options=... enabled=... ratios=[...]` for the next session. One CI failure on the way (169): Java name collision — a local `note` TextView already existed in randomizerSection; renamed to poolNote; whole_prepare and native build were green throughout.

Next step (user): install run 170 build, RE-DEAL, read the status line. If it names a healthy pool and the game still looks vanilla -> real bug; the log's options/ratios + served-list lines are the evidence. If it says EMPTY pool -> turn on members / raise ratios (steppers wrap 20 -> Off).



## 27 Nov 2026 — FULL HANDOFF for next chat: open mystery — "nothing randomized with villagers off"

Repo: CE4-fork, branch feature/enemy-module-guard (and ci/enemy-module-guard),
HEAD 002bd262, CI run 170 green, versionCode 6324. User is NOT a programmer; explain in plain
language; NEVER install an APK on their phone (they install and playtest); build via GitHub Actions
only. Standard gates before every push: full offline suite from workspace root + whole_prepare.py
on a case-sensitive clone (HARNESS_SCRATCH) + CI.

> OBSOLETE since f8ab7924 (2026-12-02): every `ce4case` / "case-sensitive clone" gate below was
> workaround for `src/Tools` colliding with `src/tools`. The module folder is now
> `src/tools_rel`, so `port/tools/whole_prepare.py` runs in the normal workspace and
> `port/tools/check_path_case.py` enforces the rule. The lines stay as history.

### The open bug (highest priority)
User report after 6324: "I toggled most settings except the villager option and the pool says ready,
but played to the farm with nothing randomized at all. When I enabled the villager option I saw
some enemies randomized. There's definitely something broken."

What is PROVEN:
- Offline deals with VILLAGE off + elites on produce massive variety (verified seeds 1110/114808:
  r100 gets 16 Verdugos / 20 JJs; r103 gets 13 JJ / 14 Verdugo). The Java dealer itself is fine in
  isolation.
- Phone log: deals succeed, sidecar serves lists, sound-bank mute lines appear. The game DOES read
  the dealt lists.
- Phone log, both sessions: the ONLY randomizer module that linked was em15 (Dr Salvador, whose
  ids 0x12/0x13/0x15/0x16/0x17 include villager models). No zealot/soldier/JJ/Garrador/Regen/
  Verdugo modules linked.
- User's new observation: with villagers ON, some randomization becomes visible. That is the key
  asymmetry the next chat must explain.

### Prime suspect (not yet proven — TEST THIS FIRST)
EnemyShuffle.dealRoom, the no-hit fallback (~lines 468-500):
```
if (pick == null) {
  List<Member> bases = ...
  for (int i = 0; i < 3; i++) {   // ONLY the three basic families: POOL[0..2]
    if ((options & POOL[i].bit) == 0) continue;
    if (i == basicFamily(id)) continue;
    ...
  }
  if (bases.isEmpty()) -> reuse kinds.iterator().next() (the first reserved module)
```
With villagers off, the fallback cannot write a villager to a villager row (i == basicFamily(id)
= 0 for village ids) and, if no elite hit passed its ratio/fits checks, EVERY ordinary row falls
back to the reused reserved module = vanilla villager 0x12. That is exactly "nothing randomized;
turn villagers on and some appear". The offline harness uses ratio=1 for all members (hits always
fire), so it NEVER exercises this path — that's why all offline checks stay green while the phone
(with default ratios like Garrador 1-in-8, JJ 1-in-2) shows the bug.

### Next-chat plan (concrete)
1. Reproduce EXACTLY: deal via the Java runner with DEFAULT_RATIOS (not all 1s! see
   EnemyShuffle.DEFAULT_RATIOS) + the user's options (all members except VILLAGE) on seeds
   1110/114808, and dump r100/r103 written ids. Expect all 0x12 — that proves the mechanism.
2. Fix: in the fallback, let any pool member (not just POOL[0..2]) supply a base family, and/or
   when no pool member can be written, leave the row at its exact vanilla bytes instead of
   rewriting it to a reused id; consider a deterministic "at least one elite per room" guarantee.
   Add a regression check with REAL default ratios and villagers off: assert r100/r103 ids differ
   from vanilla in >N rows. The ratio=1 harness is blind to this class of bug.
3. Also re-check: default ratios may explain the user's "pool says ready" — the summary counts
   enabled toggles but not effective ratio, though the user says most were enabled.
4. Save the exact logcat evidence from this session (already in memory file above).

### Everything else that IS fixed and verified (do not regress)
- Crashes, all proven and fixed: OSLink stale module-list walk (7f903fdc); Ashley slot dangling
  across door heap recreation (3837c592); audio synth fault => mute re-enabled (059393cb);
  build line-shift repairs (4e101e42).
- Merchants protected (id 0x18 Trader, 105 rows checked); Leon speed cheat off Ashley (pl_npc
  unguarded repeat removed); r100 opened, animals/crows/traps deal, story dog protected (r100 row
  9, r103 row 56, KEEPROWS); farm module budget fixed (non-pool ids no longer reserve slots);
  debug summary in launcher (002bd262).
- Offline checks: .harness/analysis/{check_enemy_java, check_enemy_rooms, check_script_spawns,
  check_module_guard, check_ashley_slot, check_dealt_muted, check_trader_untouched,
  check_count_alias, check_count_gate, check_count_deal, run_all_lists}.py — all green at handoff.
- Disc parity: workspace ISO hash-matches files-us.tsv; user imported the same retail NA discs.
- Room table: 46 open / 10 untouched / 52 places-only, 108 rooms. SPAWN: r117, r118, r100.
- KEEP_ROWS: r100 0x09, r103 0x56 (the rescued dog). KEEP dict is now empty; OPEN_HAND has r100.


## 28 Nov 2026 — RESOLVED: villagers-off fallback bug (commit 2286398c, CI 45972390530 green)

Root cause reproduced exactly with REAL DEFAULT_RATIOS + all toggles except VILLAGE (seeds
1110/114808): EnemyShuffle.dealRoom's no-hit fallback only considered POOL[0..2] (village/castle/
island). With VILLAGE off a village row was excluded by `i == basicFamily(id)`; once those basic
slots filled, later rows had no base and the `pick == null` path repointed EVERY unmatched row to
`kinds.iterator().next()` — the first reserved module, vanilla villager 0x12. Seed 114808's r100
became 22 villager rows of 24; only em15 linked; all seeds looked the same. This is why turning
VILLAGE on made some variety appear. The ratio=1 harness never exercised this path.

Fix (EnemyShuffle.java): fallback now considers every enabled pool member with the same ratio,
counted-room, massive/heavy and fits() guards; a dormant row may only reuse a module already in
kinds; if nothing fits, the row keeps its exact vanilla bytes instead of being repointed. Also
guard `ratio[i] <= 0`. Docs updated: port/docs/enemy-randomizer-foundations.md.

Regression in .harness/analysis/run_all_lists.py: deal with VILLAGE off + real default ratios and
all other toggles on (0x1FFFFFFF & ~(1<<22)); refuse a farm where >1/3 of r100/r103 rows are 0x12
(only the 3 script-driven trap rows per room legitimately keep it). Proven: ORIGINAL fails on seed
114808 (22 of 43 villager rows), FIXED passes. Harness module counting also corrected to match the
Java verifier's active/driven/spawn/bomb/named-motion rule ( dormant rows no longer cause false
five-module warnings, e.g. seed 42 r20a).

Verified before push: check_enemy_java/rooms/script_spawns/module_guard/ashley_slot/dealt_muted/
trader_untouched/count_alias/count_gate/count_deal/speed_cheat all green; run_all_lists 64 seeds
green; all-on stress 43/43 seeds dealt; whole_prepare on case-sensitive $HARNESS_SCRATCH/ce4case
green. Pushed feature/enemy-module-guard + ci/enemy-module-guard at 2286398c; CI run 45972390530
success, artifact CubeEvil4-core-debug-apk id 15186370992 (~24.6 MB). User has NOT installed it yet.


## 28 Nov 2026 (2nd fix) — animals and farm still vanilla: module-budget over-reservation (745c97c4, CI 45990508793 green)

User replayed build 6326 (commit 2286398c) with seed 1148088, options=128564223 (VILLAGE off,
15 members enabled, CUSTOM ratios [8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]) — farm looked vanilla.
Logcat: dealt list WAS served (`the launcher's dealt enemy list (8160 bytes)`, OSLinks em12/em15).
The first fallback fix was present but irrelevant: the real cause was different.

ROOT CAUSE (reproduced offline with the exact logcat seed/options/ratios):
- makePlan called `kinds()`, and if ANY one room needed >4 modules it restored EVERY dealt room in
  that list (`for (int room : dealt)`). One over-budget room wiped the farm and all good rooms.
- dealRoom reserved every script-spawn row's VANILLA id up front. In r100 that filled all four slots
  with 0x12 villagers + 0x2a traps + 0x21 dog, so no pick could fit: 12 villagers, crows/traps/cows
  kept their disc ids. Same pattern across rooms (animals never randomized).

FIX (EnemyShuffle.java):
- `overBudgetRooms()` replaces `kinds()`; restore ONLY rooms actually over budget.
- Removed the blanket script-spawn vanilla-id reservation; a dealt row's NEW id is budgeted by fits().
- Safety: `ganadoId()` + `scriptGanado` flag — a script-spawned row whose vanilla id is Ganado-family
  skips the elite/boss roll and stays a basic family, so r100.cpp's cEmGanado virtual calls stay valid.
  Animals/traps may become any id. This reproduces the proven r100 test (villagers -> 0x1D soldiers).
- Docs updated in enemy-randomizer-foundations.md.

EVIDENCE: with user's exact deal, r100 went from {'0x12':12, crows/traps} to
{'0x12':3, '0x1d':20, '0x21':1, '0x36':1} — 20 island soldiers, no boss in script rows.
Animals now change: emleon00 58/78, emleon01 13/14, emleon03 11/11, emleon06 6/6. r21a stays
vanilla genuinely (22 DRIVEN rows, >4 modules — hardware limit). r103 also genuinely over 4.

Verified: all 11 offline checks green; run_all_lists 64 seeds green; all-on stress 43/43;
whole_prepare on $HARNESS_SCRATCH/ce4case green. Pushed feature/enemy-module-guard +
ci/enemy-module-guard at 745c97c4; CI 45990508793 success, artifact CubeEvil4-core-debug-apk
id 15194086258 (~24.6 MB). User has NOT installed this build yet.


## 28 Nov 2026 (3rd fix) — one family/id per room, r101 bell waves (cf2f42ef, CI 46056058964 green)

User feedback: r100 now randomized incl traps/crows; r101 Verdugos but LATE spawns stayed vanilla;
r103 farm still vanilla; a "render problem" in the last room. Subagents (foreground, background
delegation disabled) found: (a) NO render error in the final room r108 — clean GX load, no crash;
earlier soft `ModelInit() Parts allocate was failed` lines are swapped-model visual glitches, not a
crash; (b) r101 late waves were DRIVEN (appearance-only), SPAWN table empty; (c) r103 genuinely
needs >4 modules with vanilla cows/chickens/dog/forced corpse.

User's design insight (adopted): a room with one basic family randomized in shouldn't also have a
second different basic family — that wastes a module slot that could hold an elite/boss. Extended
to: one id per POOL MEMBER per room (Dr Salvador has five ids; picking per-row consumed several
slots). Implementation in EnemyShuffle.dealRoom: `roomBasic` (one enabled basic family per room) and
`roomId[]` (one id per member per room), used in both hit and fallback loops and the final write.

Also: rooms with script-driven Ganados let elites claim at most ONE new module (`hasScriptGanado`
+ `eliteModuleUsed`), reserving a slot for the basic family. r101 bell waves rows 0x22,0x23,0x24,
0x28-0x2c,0x2e-0x32,0x36-0x3a moved DRIVEN -> SPAWN in EnemyRooms.java AND in the generator's
SPAWN dict (port/tools/enemy_random_table.py) so CI regeneration matches. Excluded 0x3c-0x46 —
their event motions live in em15's archive. Dealer resets set=0 on dealt rows (motion lesson).

EVIDENCE with user's exact deal (seed 1148088, options 128564223, ratios [8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]):
r100 20 zealots + 3 villagers + dog + Iron Maiden; r101 34 zealots (late waves now randomized) +
11 vanilla 0x15 (excluded event rows) + Armadura; r103 16 Dr Salvador + dog + El Gigante (no cows
or chickens). Full suite 64 seeds green, all-on stress 43/43, all 11 offline checks green,
whole_prepare green on case-sensitive clone; generator output tables match hand edit.
Pushed feature/enemy-module-guard + ci/enemy-module-guard at cf2f42ef; CI 46056058964 success,
artifact CubeEvil4-core-debug-apk id 15226398413 (~24.6 MB). User installs/plays themselves.


## 28 Nov 2026 (4th fix + research) — blank-room root cause found (91bbeaf9, CI 46065582508 green after rerun)

User reported recurring "hear sounds, open menu, game shows nothing outside that", believed module-related,
and asked for deep research on rooms/enemies/spawns/scripts plus the old "phase 2" promise. Four foreground
subagents (background delegation is disabled in this app):
1. Render log: no fatal render error in the current session; only soft ModelInit()/Parts failures. But
   prior handoff recorded the exact symptom: blank world + sound + menu, log `Em set failed, Id = 2a`.
2. Phase 2 = count-alias patch 0257 (SceCountEmAlive/DestroyEm (0x10,0x20) sees 0x2B/2C/36/39/3C while
   randomizer marker active). DONE; remaining: grow SPAWN beyond 4 rooms, r101 0x3c-0x46, r100 6/7/8,
   hand-built actors, stale tools/docs (run_deal.py still calls old deal()).
3. Architecture: ESL list vs room .das, 4 module slots (EmReadModule[4], cleared each door), Ashley
   private slot patch 0256, 10 spawn mechanisms, DRIVEN/SPAWN/KEEP/FORCED/UNTOUCHED classes, set=motion
   preset tied to module archive, alias rules. Full doc written: `port/docs/enemy-room-architecture-research.md`.
4. Audit: remaining vanilla rows are r100 6/7/8 + dog, r101 0x3c-0x46, r103 dog, r106 forced saturation,
   traders, 10 untouched rooms, whole-room restores — mostly intentional/hardware limits.

ROOT CAUSE OF BLANK ROOM (verified in source): `readEm()` sets `pG->Disp_flg = 0xFFFFFFFF` (hide all
drawing) while loading a module, but the `pullEmModule() == NULL` path returned WITHOUT restoring the
saved flags (src/game/read.cpp:252-270). All-ones Disp_flg hides the whole world while audio and
Android menu overlay keep working. Fix = build-time patch `0258-readem-restore-display-flags.patch`
(restores flags on that path). Added `.harness/analysis/check_readem_flags.py`.
Gate: all 11 offline checks + 5-seed suite + whole_prepare green with patch applied (prepared read.cpp
shows restored flag at line 282). Committed 91bbeaf9, pushed both branches, artifact 15230694158.
CI first run failed for unrelated infra (apt 403 packages.microsoft.com); rerun 46065582508 success.

Important: patch hunk must target the PREPARED tree line numbers (@@ -279,6 +279,7 @@), not base source.
User installs/plays themselves. If blank room still occurs, capture `Em set failed, Id = XX` logcat —
patch 0258 now guarantees the world renders even if an enemy fails to spawn.
