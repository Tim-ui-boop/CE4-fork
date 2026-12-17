# April 11 Build B: complete normal-campaign doors and merchant accounting

Research only. This page is the consolidated domain accounting for the normal (non-VR) April 11 Build B PC randomizer door and merchant/weapon/shop/shop-adjacent systems. It complements and cross-checks the existing decoded pages; it does not replace the exact path/search tables in [door selection](pc-build-b-door-selection.md), [secondary paths](pc-build-b-secondary-paths.md), [route export and key placement](pc-build-b-route-keys.md), [campaign door storage](pc-build-b-campaign-doors-merchant.md), [merchant price writers](pc-build-b-merchant-prices.md), [merchant/weapon initial-upgrade audit](pc-build-b-merchant-weapon-audit.md), [starting case](pc-build-b-starting-case.md), [firepower](pc-build-b-firepower.md) or [capacity](pc-build-b-capacity.md).

**Pinned evidence.** `Rnd_April_11_B/RE4_PC_Randomizer/RE4RND_v2.exe` SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc` (checked with `sha256sum`; embedded PE base / metadata root as in the [port map](pc-build-b-port-map.md)). Saved traces inspected first in `$HARNESS_SCRATCH`: `b-path.il` (175), `b-main-route-174.il` (174), `b-secondary-176.il` (176), `pc-door-trace.txt` (164/165), `b-merchant-complete.il` (326/327/350/348/351), `b-generate-362.il` / `il-annot-362.txt`, `b-final-350.il`, `b-final-352.il`, `b-final-348.il`, `b-final-349.il`, `b-final-351.il`, `b-final-353.il`, `b-weapons-347.il`, `b-settings-merchant.il`, `b-audit-final.il`, `b-doors-parse-return-trace.il`, `il-annot-166-173.txt`, `il-annot-171.txt`, `il-annot-181-360.txt`, `il-annot-362.txt`, `r99.il`, `b-assignment-358.il`, `pc-misc-key.il` (356), `b-verify-176-only.il` and `b-verify-176-360.il`. Read-only all-body scans of the same verified image were used for caller/field-reference questions; the full atlas generator was not run.

**Evidence boundary.** Every statement below is an instruction-level prediction from the embedded IL, shipped text templates/profiles and static constructor data. No PC application, `bio4.exe`, GameCube game or phone playthrough was executed; `Seedlogs/` contains no captured seed output. PC template files, PC executable offsets, PC ESL byte offsets and PC room text are not GameCube AEV offsets, G4BE08 arrival geometry, script state, item-slot reachability or proof of a playable campaign. See [port map](pc-build-b-port-map.md), [USA GameCube return comparison](pc-build-b-gc-return-crosswalk.md) and [GC item crosswalk](pc-build-b-gc-item-crosswalk.md) for the separate cross-platform boundary.

**Scope and corrections relative to earlier pages.** This page traces the previously cross-referenced merchant/weapon paths in full and records corrections/additions that follow from direct IL:

- Method 350's second fixed write at `0x811CE1` is **2 bytes (`00 01`)**, not the 3-byte `00 01 00` line in [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md); the three fixed writes total **18 bytes** (`8 + 2 + 8`). See §8.2.
- Method 350's supply-price pass does not use an untouched six-item gear list when weapon-price randomization is on: `local4` is overwritten with the 22-item weapon+equipment price list at `07FE–08FA`, so the supply pass overwrites **weapon and equipment** `PriceOffset` values in that case. If weapon-price randomization is off, `local4` is the original six-item list and has also been mutated in place by 348 removals during stock generation. See §8.4 and §8.5.
- Method 352 contains executable writes not listed on the earlier [starting-case](pc-build-b-starting-case.md) page (`0x307CED`, `0x307D21`, `0x307CFC`, `0x307D28`, `0x307D32`, `0x307D3B`, `0x307D3D`, `0x307D46`, `0x307D48`); see §9.3.
- Method 351 has **no** `"Chicago Typewriter"` branch and its `"Hand Cannon"` comparison does not match the shipped `HandCannonI` item name `"Handcannon (Balanced)"`. Its Hand Cannon branch is unreachable for the shipped descriptor; Chicago Typewriter, Rocket Launcher (Single use), PRL 412, Riot Gun and supply-item names all take the fallback branch. See §10.
- The same `"Handcannon (Balanced)"` vs `"Hand Cannon"` name mismatch affects 349 and 283; see §10, §11 and §13.
- `ForcedMirrorLinks` and `HardcodedPaths` are initialized empty in 99 and have no later writers anywhere in the 873 decoded bodies; 167 is therefore an empty-map no-op and 174's hardcoded-path blocks are inert in this build. `CreateReturnFiles` (171) has **no direct caller or `ldftn` reference** in all 873 decoded bodies. See §5.
- Method 176 never accesses its second `ref bool` parameter; 360's `Environment.Exit(1)` branch after `ProcessFilesAndRepack` is therefore not reachable through 176 in the traced flow. See §5.4.
- Method 358 stages/deletes room-template files before 360 counts the pool; the staging list and its effect on the count N are in §4.

## 1. Method map and where the decoded evidence lives

| Row | Method | Role in this domain | Detailed evidence |
|---:|---|---|---|
| 99 | `DoorRestrictionData..cctor` | Restriction/map initializer; creates empty `HardcodedPaths`, `ForcedMirrorLinks` | [door restriction initializer](pc-build-b-door-restriction-data.md); §5.2–5.3 |
| 119/120/148/149/150/151 | `Trigger.ParseDestinationData`, `Trigger.UpdateIdentifiersAndDestination`, `Room.Parse`, `IsTriggerEventAllowedByRestrictions`, `FindTriggerByEventNumber`, `WriteToFile` | Room text parsing/filtering/serialization | [campaign door storage](pc-build-b-campaign-doors-merchant.md) |
| 152/153–163 | `DoorSwapper..ctor` and setters/getters | Live door-graph fields, class/room sets, length/branch/loop/key flags | [campaign door storage](pc-build-b-campaign-doors-merchant.md); [port map](pc-build-b-port-map.md) |
| 164/165 | `ApplyDependencyCleanup`, `SelectEligibleDoor` | Main-path cleanup and source door choice | [door selection](pc-build-b-door-selection.md) |
| 166/168 | `LoadFiles`, `LoadRoomData` | Four-directory room load and category validation | [campaign door storage](pc-build-b-campaign-doors-merchant.md) |
| 167 | `ForceMirrorLinks` | Applies static mirror map (empty in shipped .cctor) | §5.2; [campaign door storage](pc-build-b-campaign-doors-merchant.md) |
| 169/170 | `GetRoomIdFromStageAndRoomHex`, `GetTriggerIdentifier` | Text destination IDs | [campaign door storage](pc-build-b-campaign-doors-merchant.md) |
| 171 | `CreateReturnFiles` | Return file writer (uncalled; ends with `Rooms.Clear()`) | §5.3; [campaign door storage](pc-build-b-campaign-doors-merchant.md) |
| 172/173 | `GetReturnDestinationData`, `CreateTwoWayLink` | Return-record input contract, two-way trigger/map updates, `RawData[15]` writes | [campaign door storage](pc-build-b-campaign-doors-merchant.md) |
| 174 | `CreateShuffledPath` | Main-path recovery, mandatory links, cleanup/quarantine | [door selection](pc-build-b-door-selection.md); §5.4 |
| 175 | `CreateMandatoryStraightPaths` | Mandatory straight segments and failure branches | [route export and key placement](pc-build-b-route-keys.md); §5.4 |
| 176 | `CreateSecondaryPaths` | Secondary branches, restrictions, terminus/cleanup links | [secondary paths](pc-build-b-secondary-paths.md); §5.4 |
| 177–186 | Logging/blocking/export/save helpers | Summary, used-room list, segment export, path search, save | [route export and key placement](pc-build-b-route-keys.md); [campaign door storage](pc-build-b-campaign-doors-merchant.md) |
| 181/185/186 | `DetectAmbiguousReturnFiles`, `GetNextRoomIdFromTrigger`, `SaveChanges` | Ambiguity log, link-map priority, `ShuffledRooms` save | [campaign door storage](pc-build-b-campaign-doors-merchant.md) |
| 253/260/261/262/269 | Item-side room/entry/key methods reading door checkbox | Door-mode-dependent item candidate lists and key placement | [conditional keys](pc-build-b-conditional-keys.md), [item pipeline](pc-build-b-item-pipeline.md), [ITA room data](pc-build-b-ita-room-data.md); §3.1 |
| 326/327 | `WriteMerchant`, `SetMerchants` | PC ESL merchant-placement writes (called by 344, not 350) | §7 (new) |
| 335 | `EnemyFilterB` | Door-dependent R20D variance assignment | [enemy controls](pc-build-b-enemy-controls.md); §3.1 |
| 344 | `RandomizeEnemies` | Calls 327/328/338 and has four door-checkbox reads | [enemy generation](pc-build-b-enemy-generation.md), [campaign enemies](pc-build-b-campaign-enemies.md); §3.1 |
| 347 | `RandomizeWeaponUpgrades` | Capacity and firepower curve writers | [firepower](pc-build-b-firepower.md), [capacity](pc-build-b-capacity.md); §12 |
| 348 | `GetNextGrenadeOrHealingItem` | Shelf helper RNG and list selection | §8.5 (full trace; earlier sentence in [port map](pc-build-b-port-map.md)) |
| 349 | `SetInitialUpgrade` | Fixed 8-byte initial-upgrade writes at caller offset | [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md); §12.2 |
| 350 | `RandomizeMerchant` | Fixed writes, stock slots, case upgrades, prices, `soldWeaponList` ref | [merchant prices](pc-build-b-merchant-prices.md), [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md); §8 (complete) |
| 351 | `SelectItemReplacement` | Starting-weapon companion/ammo selection | [starting case](pc-build-b-starting-case.md); §10 (complete) |
| 352 | `RandomizeInventory` | Case choice, weapon pools, second slot, executable writes, 353 trigger | [starting case](pc-build-b-starting-case.md); §9 (complete) |
| 353 | `SetUpgradesForNgPlusWeapons` | Six fixed NG+ upgrade writes | [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md); §12.3 |
| 356 | `SetExtraOptions` | Door-ON NOP patch block, other PC tweaks | §3.1; control atlas |
| 357/358/359 | `ToggleEnterRoomsWithoutAshleyOption`, `SetSelectedRooms`, `BoatFix` | Trainer INI toggle, template staging, ESL lake-boat fix | §4, §5.5 |
| 360 | `MainDoorRandomizer` | Door orchestration | [campaign door storage](pc-build-b-campaign-doors-merchant.md); §2.2 |
| 362 | `GenerateSeedButtonClick` | Normal-campaign call order and gates | [port map](pc-build-b-port-map.md); §2.1 |
| 62 | `ProcessFilesAndRepack` | External repack step called after save | Unresolved (not expanded; §15) |

## 2. Normal-campaign orchestration

### 2.1 `GenerateSeedButtonClick` (362)

Order below is the straight-line order of the traced body; branches noted in the action column. Offsets are hexadecimal IL offsets in 362. `local5` is the `List<Item>` that becomes `soldWeaponList`; `local6` is a newly constructed `RE4RND_v2.EnemySelectionChoices` (the `newobj` at `00F9` targets MethodDef row 797 `.ctor`, owner `EnemySelectionChoices`), shared by enemy generation and door staging.

| IL | Action |
|---|---|
| `0000–0030` | Verify `EtcPath` exists (`Directory.Exists`); error dialog + `Form.Close` if not. Check `CheckIfQingshengDLLFilesFound`; message + `ret` if false. |
| `0031–0059` | Disable `generateSeedButton`; status `Generating...`; show progress bar. |
| `0059–00AB` | Seed: if `seedHashCheckBox.Checked`, `seed = Convert.ToInt32(seedHashNumericBox.Value)` (`005A–0076`); else `Task.Delay(50).Wait()`, `new Random().Next(10000000,100000000)` (`0079–0099`) and write it back to `seedHashNumericBox.Value` (`009A–00A6`). Then `new Random(seed)` into local1 (`00AB–00B1`). |
| `00B2–00CD` | `Directory.CreateDirectory(SeedlogFolderPath)`; if `saveSettingsCheckBox.Checked`, `CheckForValidFileNameAndSave(this,false,true)`. |
| `00D2–00DA` | **First draw on the seeded generator:** `local1.Next(0,2)` → static `GlobalLuck`. Any port that starts at the first enemy roll is one draw behind. |
| `00DF–00F9` | Initialise `local2 = HandgunI`, `local3 = ShotgunI`, `local4 = AttacheCaseS`, `local5 = new List<Item>` (`newobj` MemberRef 0x0A000247), `local6 = new EnemySelectionChoices` (`00F9`, token 0x0600031D). |
| `0100–013C` | `local7 = File.AppendText(SeedlogTxtPath)`; write form text, `Seed # {seed}`, blank; `RestoreFiles(this,false,false,false)` at `0138–013C`. |
| `0141–0169` | If `randomizeEnemiesCheckBox.Checked` (`0142–014C`): `RandomizeEnemies(this, rnd, log, false, local6, false)` at `0156`. Else write `Enemy randomization not activated.` + blank. |
| `0170–0187` | If `randomEnemyHealthCheckBox.Checked` (`0171–017B`): `RandomizeEnemyHealth(this, rnd, log, false)` at `0182`. |
| `0187–021A` | For `i=0..7`, copy `Path.Combine(MainItemRandomizerPath, $"YourESLFiles/emleon0{i}.esl")` to `./../BIO4/Etc/emleon0{i}.esl` (`File.Copy` overwrite true). Host file copy; no RNG. |
| `021F–024A` | Progress bar steps; `RandomizeInventory(this, rnd, log, ref local2, ref local3, ref local4)` at `024A` **unconditionally** (352 itself checks `randomInventoryCheckBox`). |
| `024F–0256` | Store returned `local2`/`local3` into static `StartingWeapon1`/`StartingWeapon2`. |
| `025B–0265` | `RandomizeMerchant(this, rnd, log, local2, local3, local4, ref local5)` at `0265` **unconditionally** (350 gates its own stock/prices; fixed writes always run). |
| `026A–026E` | `RandomizeWeaponUpgrades(this, rnd, log)` at `026E` **unconditionally** (347 gates capacity/firepower internally; opens `Bio4Path` regardless). |
| `0273–02DD` | Door gate: if `randomizeDoorsCheckBox.Checked` (`0274–027E`) save cwd (`0280–0285`), call `MainDoorRandomizer(this, rnd, log, local6)` at `028D`, catch any exception: log/dialog `Error: door randomization failed: ...` and `Form.Close` (`0294–02B3`); restore cwd at `02B5–02B7`. If OFF: write `***Doors not randomized.***` + blank (`02DF–02ED`), skip 360 and its cleanup entirely. |
| `02F2–02F6` | `SetExtraOptions(this, rnd, log)` at `02F6` (unconditional; reads `randomizeItemsCheckBox`, `randomizeDoorsCheckBox`, etc.). |
| `0311–0317` | Progress bar refresh. |
| `031C–03BF` | Item gate: if `randomizeItemsCheckBox.Checked` (`031C–0327`): status `Swapping items...`, call `MainItemRandomizer(this, rnd, new List<Item>(), local5, enemiesDropKeyItemsCheckBox.Checked)` at `0366` in try/catch; catch reports `Item randomization failed: ...` and `Form.Close`. Else write `Item randomization not activated.` + blank. Note `local5` is passed **by value** here, after 350 has either replaced it (stock ON) or left the original empty list (stock OFF). |
| `03C4–0453` | Status `Finished.`; progress bar value=max; `Activate`; if static `GenerationSuccessful` show `SeedGeneratedSuccess` dialog. |
| `0453–04BB` | If `openLogCheckBox.Checked`: choose `KeyItemLogPath` when `randomizeItemsCheckBox.Checked` else `SeedlogTxtPath`; `Process.Start` (shell execute). Error path shows `Error while trying to access/open seedlog files.\n...`. |
| `04BE–04E8` | Delete `FullItemLogPath` if it exists; `Form.Close`; dispose local7 in `finally`; return. |

Key consequences: the order of shared-RNG consumers in a normal run is `GlobalLuck` (`Next(0,2)`) → 344 (if enabled) → 346 (if enabled) → 352 → 350 → 347 → 360 (if doors enabled) → 356 → 262 (if items enabled). Inventory/merchant/weapon-upgrade calls occur even when their checkboxes are off, because they gate internally; this matters for executable/ESL writes and RNG draws. `randomizeItemsCheckBox` gates only the 262 stage (plus 350's A/B slot-2 Shotgun branch at `05B5`/`065F` and 356 at `007D`).

### 2.2 `MainDoorRandomizer` (360)

| IL | Action |
|---|---|
| `0000–0009` | `BoatFix(this, log)` (359) then `SetSelectedRooms(this, local6)` (358) **before** any room load/count. |
| `000E–00B1` | If `assignmentLeonModeCheckBox.Checked` (`000F–0019`): copy HD or SD `adaend_m_eng.sfd` from `Tools/AssignmentLeonSFD/{HD,SD}/` to `./../BIO4/movie/adaend_m_eng.sfd` based on `UsingHdProjectMod` (`001B–0032`/`0034–003F`); if `useCustomVoiceAudioCheckBox.Checked` (`0045–004F`) copy `title.xsb`/`title.xwb` from `Tools/AssignmentLeonAudio/` to `./../BIO4/snd/` (`0051–006C`), else copy `./../BIO4/snd/backup/title.xsb/.xwb` to `./../BIO4/snd/` (`0073–008E`). If Assignment Leon is off and `./../BIO4/movie/adaend_m_eng.bak` exists, copy it to `adaend_m_eng.sfd` (`0095–00AC`). Host asset operations, no RNG. |
| `00B1–00BE` | `ToggleEnterRoomsWithoutAshleyOption(this, log, enterDoorsWithoutAshleyCheckBox.Checked)` (357). |
| `00C3–00EC` | Pool count N = `Directory.GetFiles(".\\Tools\\DoorRandomizerData\\RegularRooms\\").Length` + `Directory.GetFiles(DoorRandoPath + "TwoDoorOneWayRooms", "r*.txt", SearchOption.AllDirectories).Length`. Both 358 staging changes and shipped files under those two directories determine N. |
| `00ED–011F` | Log `Eligible rooms for main path: N.` |
| `0124–012E` | Main-path length draw `Next(3, N/2)` (integer division), local1. |
| `012F–013B` | Door seed draw `Next(0,100000000)`, local3. |
| `013C–0147` | local4 = `assignmentLeonModeCheckBox.Checked`. |
| `0149–0162` | Construct/log `"` + full path of `SeedlogFolderPath` + `"` (no RNG; result popped). |
| `0163–0180` | If `pathLengthCheckBox.Checked`: local1 = `Convert.ToInt32(minimumRoomsNumericUpDown.Value)`, **after** both initial draws. |
| `0181–0186` | local2 = `local1 / 3 + 1` (default straight-branch count). |
| `0187–01A4` | If `straightBranchesCheckBox.Checked`: local2 = `Convert.ToInt32(straightBranchesNumericUpDown.Value)`. |
| `01A5–01AC` | local2 = `Math.Min(local1, local2)` (cap at path length). |
| `01AD–01D0` | Status `Shuffling doors...`; local6=length (local1), local7=branches (local2), local8=door seed (local3), local9=assignment bool (local4). |
| `01E0–01EA` | `Initialize`; log `Starting Door Swap.`; `SetCurrentDirectory(DoorRandoPath)` (`01EF–01F4`). |
| `01F9–027C` | Cleanup: delete `ShuffledRooms\\*.txt`, delete subdirectories recursively (`Directory.Delete(dir,true)`), delete `ShuffledRooms\\*.AEV`; catch logs dialog `Error while cleaning AEV text files: ...` and continues; log `Removed old AEV files.` |
| `02A5–02B7` | `new Random(local8)` and `new DoorSwapper(random, enableSaddlerBossFightCheckBox.Checked)` (152). |
| `02BC–02CF` | `SetKeyItemRequired(true)` (literal; not a checkbox), `SetAllowMoreLoops(allowMoreLoopsCheckBox.Checked)` (157). |
| `02D4–02D5` | `SetDebugLogging(false)`. |
| `02DA–02DB` | `DetectAmbiguousReturnFiles` (181). |
| `02E0–02EB` | `SetMaxStraightPaths(local7)` (162 → setter 156), `SetMainPathLength(local6)` (161 → setter 160). |
| `02F0–02F7` | `LoadRoomData` (168), `ForceMirrorLinks` (167). |
| `02FC–030D` | Log `Hash # = {local8}`. |
| `0312–0314` | `CreateShuffledPath(false)` (174; its single bool parameter is `ldc.i4.0`). |
| `0319–0321` | local10 = `true`; `CreateSecondaryPaths(local9, ref local10)` (176). |
| `0326–0332` | `WriteUsedRoomList` (180), `ExportPathSegments` (182), `SaveChanges` (186). |
| `0337–034B` | Log `\nDoor Swapping complete.`; `ProcessFilesAndRepack` (62); if `local10` is false call `Environment.Exit(1)`; then status `Repacking AEV files...` + two `Refresh`. (176 never writes its second parameter; see §5.4.) |
| `0376–03AE` | Catch block logs `Error when attempting to swap doors: ...` via `MessageBox.Show`; then `arg2.WriteLine()` (blank line) and return. |

`DoorSwapper..ctor` (152) initial state: `StartingRoom=r100`, `RoomLeadingToSaddler=r112`, `MainPathFinalRoomId=r11f`, `AshleyRequiredRooms={r113,r208,r30d}`, `KeepSaddlerBossFight=arg2`, `CandidateRoomsLeadingToSaddler={r112}`, `Rooms`/`ShuffledDestinationMap` new empty collections, `MaxStraightPaths=1`, `_allowMoreLoops=true`, `MainPathLength=-1`. `SetKeyItemRequired` stores `_enableKeyItemRequired` (157), read by 174/175/176 guards; `SetAllowMoreLoops` (157) stores `_allowMoreLoops`, read only by 176 at `1BD1`; `SetMainPathLength` clamps to `max(-1,input)` and `SetMaxStraightPaths` to `max(1,input)` (see [port map](pc-build-b-port-map.md)).

## 3. Door and merchant/weapon saved controls

Profiles: Default / Normal / Hard column order as in [settings index](pc-build-b-settings-index.md). "Direct sites" are MethodDef row and hexadecimal IL offsets from the [control atlas](pc-build-b-control-sites.md) and the all-body field scan.

### 3.1 Door controls and every cross-subsystem door read

| Saved control / field | Saved Default/Normal/Hard | Direct generation sites and exact behavior | Enabled vs disabled |
|---|---|---|---|
| `randomizeDoorsCheckBox` | 1/1/1 | 362 `0274` gate around 360; 327 `006F`; 335 `0814`; 344 `03E5`, `0454`, `0481`, `088F`; 356 `0221`; 410 `003C`; item pipeline 253 `21B6`, 260 `00F7,0392,0682,07A9,086C,093F,0B42,0D26,0DF1,10F5,119E,1219,1497`, 261 `030C`, 262 `01C0,02EF,035B,03B4`; UI 435/438/450/470. | ON: 360 runs full door pipeline; 327 also writes 10-byte record-140 payload into emleon01.esl (`0x118C`); 335 skips R20D Zealot19 assignment; 344 sets R20D `Multiple`, skips R103 `Single`/R229 `No enemy` branches, skips R101 AEV fix copy, and allows R324 in its list when beta checkbox is on; 356 executes three 6-byte `90` NOP patches at `0x4908E5`,`0x48CF58`,`0x48AAD4`; 410 calls BoatFix after reroll; item path uses doors-ON room/segment lists. OFF: 362 logs `***Doors not randomized.***` and skips 360/cleanup; 327 skips record-140 payload; 335 assigns R20D slot 0 = Zealot19; 344 sets R103 `Single`, sets R229 `No enemy`, copies `Tools/AEV_Fixes/r101/0000.AEV`; 356 skips NOP block; item path uses doors-OFF lists (see [conditional keys](pc-build-b-conditional-keys.md)). |
| `assignmentLeonModeCheckBox` | 1/1/1 | 360 `000F` (movie/voice block), `013D` (local4/secondary budget parameter); 358 `0185,02A1,032B`; also 253 `516A`, 260 `13FB`, UI 448/449/470. | ON: `SetSelectedRooms` keeps r40e in `SingleDoorRooms` and removes r228/r31c from `ForSaddlerPathOnly`; r112 template depends on Saddler checkbox; 360 copies HD/SD ending movie and custom/backup voice; 176 receives `true`, subtracting 2 instead of 1 from `MaxStraightPaths`. OFF: removes r40e from `SingleDoorRooms`; stages r228/r31c in `ForSaddlerPathOnly`; copies `r112_015_to_Saddler.txt` to `Reserved/r112_015.txt`; restores backup ending movie if present; 176 receives `false`, subtracts 1. |
| `enableSaddlerBossFightCheckBox` | 0/0/0 | 358 `02AE`; 360 `02AD` passed as `DoorSwapper` ctor arg2 → `KeepSaddlerBossFight`; field read only at 175 `0D6F` for a log line (`Room ... leads to r332` vs `Saddler boss fight was disabled...`), both branches continue at `0D9C`. | ON (and Assignment Leon on): r112 uses `r112_015_to_Saddler.txt`; OFF + Assignment Leon on: uses `r112_015_single_door.txt`. Assignment Leon off always copies `to_Saddler`. Only logs differ inside 175. |
| `useCustomVoiceAudioCheckBox` | 1/1/1 | 360 `0045`; UI 448/449/470. | Within Assignment Leon on: ON copies `Tools/AssignmentLeonAudio/title.xsb/.xwb`; OFF copies backup `title.*` under the PC `snd/backup` folder. Not a door graph input. |
| `allowMoreLoopsCheckBox` | 1/1/1 | 360 `02C5` → 157 stores `_allowMoreLoops`; read only at 176 `1BD1`. | In 176 leftover cleanup-link stage: `count = Min(remaining source doors, remaining single-door rooms)` (`1BBB–1BCE` stores local 22); if `_allowMoreLoops` is **true**, local22 = that Min `* 3` (`1BD8–1BED`); if false, keeps the plain Min. The loop logs `- Attempting to link {local22} source doors to remaining Single Door Rooms.` and runs up to that many attempts. It does not change the earlier secondary branch budget (which uses the bool parameter). |
| `enterDoorsWithoutAshleyCheckBox` | 1/1/1 | 360 `00B4` → `ToggleEnterRoomsWithoutAshleyOption` (357); 357 `[PATCHES] AllowEnterDoorsWithoutAshley` `SetIniValue` in `TrainerIniPath` using bool `ToString().ToLower()`. | Writes PC trainer.ini setting; no RNG/graph change in 360. |
| `roomListCheckedListBox` | 11101/11101/11101 | 363–367 `IsR21dEnabled`…`IsR324Enabled` read checked items; 368 `IsR328Enabled` always false; consumed in 358 staging (`0387–05E3`). UI/default 361/470. | Bits in order r21d, r317, r31b, r320, r324. True copies the corresponding template into the door directories; false deletes it. r328 is always deleted (`368` false). Default `11101`: r21d on, r317 on, r31b on, r320 off, r324 on. |
| `pathLengthCheckBox` | 1/1/1 | 360 `0164`; UI 442/470. | ON replaces the already-drawn `Next(3,N/2)` result with `minimumRoomsNumericUpDown.Value` (after draws). OFF keeps the draw. |
| `minimumRoomsNumericUpDown` | 7/7/25 | 360 `0171`; UI 443/470. | Value used as path length only if `pathLengthCheckBox.Checked`. |
| `straightBranchesCheckBox` | 1/1/1 | 360 `0188`; UI 444/470. | ON replaces `length/3+1` with `straightBranchesNumericUpDown.Value`, then `Math.Min(length,branches)`. OFF uses `length/3+1`, then cap. |
| `straightBranchesNumericUpDown` | 3/3/10 | 360 `0195`; UI 445/470. | Value used only when `straightBranchesCheckBox.Checked`; final cap `Math.Min(length, branches)`. |
| `doorRandoHashCheckBox` | 0/0/0 | Only 470 UI (`0x32EA` etc.); no generation method reference. | Saved/UI-only in the decoded generator; not a verified door hash override. |
| `numericUpDown47` | 0/0/0 | Only 470 UI; no generation method reference. | Saved/UI-only; not a verified seed/hash override. |

Other 362 orchestration/logging controls (not door/merchant settings but read in this flow): `seedHashCheckBox` `005A`, `seedHashNumericBox` `0067,009B`, `saveSettingsCheckBox` `00BE`, `openLogCheckBox` `0454`, `randomizeEnemiesCheckBox` `0142`, `randomEnemyHealthCheckBox` `0171`, `randomizeItemsCheckBox` `031D,0461`, `enemiesDropKeyItemsCheckBox` `035C` (passed to 262). Run-relevant 362/410 read: 410 `RerollEnemiesButtonClick` at `003C` reads `randomizeDoorsCheckBox` and calls `BoatFix` at `004A` only when doors are checked.

Door-checkbox cross-subsystem details decoded for this page:

- **253 `InitializeAllRooms` (`21B6`)**: `brfalse` to `2255` when doors OFF. Doors ON builds r20e regular positions `[83,224,318,365,412]` (`21C5–2251`); doors OFF builds r20e regular `[412]` and key `[271,365]` (`2255+`). This changes which ITA positions candidate 258 can fill; see [ITA room data](pc-build-b-ita-room-data.md).
- **327 `SetMerchants` (`006F`)**: doors ON writes 10-byte payload field `0x0400027A` at emleon01.esl `0x118C`; doors OFF skips only that block. Full placement table in §7.
- **335 `EnemyFilterB` (`0814`)**: at `081E` `brtrue` skips the block and continues at `09B6`; doors OFF executes `0823–082B` setting candidate list item 0 to `Zealot19`, then jumps `09B6`. See [enemy controls](pc-build-b-enemy-controls.md) R20D row.
- **344 `RandomizeEnemies` (`03E5`, `0454`, `0481`, `088F`)**: `03E5` in early-spawn block controls the r101 AEV copy (doors ON skips, doors OFF copies unless VR); `0454` sets `R20D.EnemyVarianceLevel = "Multiple"` when ON, else `R103.EnemyVarianceLevel = "Single"`; `0481` when OFF sets `R229.EnemyVarianceLevel = "No enemy"` (ON skips); `088F` when `betaRoomR324ExtraEnemiesCheckBox.Checked && randomizeDoorsCheckBox.Checked` adds `R324` to the local extra-room list before unconditional `R328`, optional `R31B` (U3 checkbox) and `R332` (Saddler checkbox). These are static descriptor edits before subsequent enemy selection; see [enemy generation](pc-build-b-enemy-generation.md) and [campaign enemies](pc-build-b-campaign-enemies.md).
- **356 `SetExtraOptions` (`0221`)**: doors ON writes 6-byte FieldRVA payload field `0x0400027F` = `90 90 90 90 90 90` at offsets `0x4908E5`, `0x48CF58`, `0x48AAD4` (three seeks/writes `0230–02B0`); doors OFF branches `02B1`. Meaning of these executable patches is not established by the randomizer IL.
- **410 `RerollEnemiesButtonClick` (`003C`)**: after `RandomizeEnemies` (`002D`) and `RandomizeEnemyHealth` (`0036`), if doors ON calls `BoatFix(this, log)` (`004A`) inside try/finally disposing writer.
- **Item pipeline** (`253/260/261/262/269`): see [conditional keys](pc-build-b-conditional-keys.md), [item pipeline](pc-build-b-item-pipeline.md) and the cross-subsystem notes above; doors ON/OFF changes key target lists, `AllRooms` intersection, r204/r20e entries and sold-weapon placement targets. These interactions are not repeated wholesale here.

### 3.2 Merchant, weapon, shop and starting-loadout controls

| Saved control | Default/Normal/Hard | Direct generation readers | Enabled vs disabled behavior |
|---|---|---|---|
| `randomizeMerchantStockCheckBox` | 1/1/1 | 350 `019B`; UI 386/470. | OFF: 350 skips shelf loop and all six 349 calls and skips replacing `soldWeaponList` (`01A5→07CC`); **still** writes the three fixed blocks at `0122–0195` and still runs price sections; stream closes at `0C80`. ON: replaces `arg6` with a new `List<Item>` at `033A–0341`, iterates A_R104…Q, applies slot rules, fills shelf bytes and arg6. |
| `newWeaponChanceTrackBar` | 3/3/3 | 350 `04A5` (first-slot gate), `06C5` (slot-1 gate); UI 386/468/470. | Value s: generic first-slot gate `Next(0, 15-4*s)` accepts <2; non-A/B slot-1 gate `Next(0, 5-s)` accepts <2. Both draws occur before pool-count check; s values ≥4 or ≥5 can make bounds non-positive/unusual (no guard; unresolved edge). |
| `ghItemRatio` | 0/0/0 | 348 `0001`; UI 361/386/439/470. | SelectedIndex switch: 1 → roll `Next(0,60)`; 2 → `Next(36,101)`; anything else → `Next(0,100)`. Then roll bands select arg2/arg3/arg4 as in §8.5. |
| `randomWeaponPriceCheckBox` | 1/1/1 | 350 `07D3`; UI 399/470. | ON: builds 22-item list into `local4` (`07FE–08FA`), writes two-byte `10*Next(10,U)` at each `PriceOffset` (`U=360/1550/680` by weaponPriceComboBox index 0/2/else), then unconditional Chicago Typewriter 32-bit writes and `/2` second write. OFF: skips entire block `07E2–0A98` (jumps `0A99`); does not alter `local4` (it remains whatever stock helper left). |
| `weaponPriceComboBox` | 1/1/2 | 350 `0924` (ordinary+equipment), `09D4` (Chicago bounds), `0AF3` (supply bounds); UI 361/399/470. | Index 0/2/else selects bounds: ordinary U=360/1550/680; Chicago U=40000/160000/70000 (P=Next(1000,U)); supply U=80/500/150 (10*Next(1,U)). Also used for supply prices even when weapon-price checkbox is off. |
| `randomHerbGrenadeCheckBox` | 1/1/1 | 350 `0A9A`; UI 400/470. | ON: builds list by `AddRange(local1,local2,local3,local4)` where local4 is the six-item gear list if weapon-price off, or the 22-item weapon+gear list if weapon-price on; writes 2-byte `10*Next(1,U)` at each item.PriceOffset using weaponPriceComboBox. OFF: skips `0AA9–0B9C`. |
| `herbGrenadePriceComboBox` | 1/1/1 | No generation read in 350; only 361 default, 400 handler, 470 UI, generic profile load/save. | Saved/UI-only for this generator; supply prices intentionally use `weaponPriceComboBox`, not this combo. |
| `randomAttacheCasePriceCheckBox` | 1/1/1 | 350 `0BA3`; UI 401/470. | ON: writes 2 bytes at each of AttacheCaseM/L/XL PriceOffset with `10*Next(10,400*(attacheCasePriceComboBox.SelectedIndex+1))` (three independent draws). OFF: jumps `0BA2→0C75`, logs `Prices not randomized` and closes stream—even if weapon/supply price gates were on. |
| `attacheCasePriceComboBox` | 1/1/2 | 350 `0C05`; UI 361/401/470. | SelectedIndex+1 multiplies 400 as upper bound for case price rolls. |
| `upgradePriceComboBox` | 0/0/0 | No generator read; 361 `0061` sets index 0, 470 has 14 UI refs, generic profile load/save. Disabled and hidden in UI. | Saved/UI-only; no decoded generation method reads it or its name. Do not infer a price algorithm from saved index or CE4 behavior. |
| `randomizeItemsCheckBox` | 1/1/1 | 350 `05B5` (A_R104 slot 2), `065F` (B_R102 slot 2); 362 `031D,0461`; 356 `007D`; item pipeline 262/435/437/438/450. | In 350 A/B slot 2 only: ON calls 348 helper instead of ShotgunI/349/0x811980; OFF uses ShotgunI + 349 at 0x811980. In 362 gates 262 entirely; ON also chooses `KeyItemLogPath` for open log. |
| `randomInventoryCheckBox` | 1/1/1 | 352 `00D6`; UI 382/470. | OFF: still runs case switch and case ItemID write at 0x307CED, logs case, then jumps `090D`; 362 defaults `StartingWeapon1=HandgunI`, `StartingWeapon2=ShotgunI` remain. ON: full 352 selection and executable writes. |
| `attacheCaseSizeComboBox` | 0/0/1 | 352 `000D`; UI 361/470. | Index 0: `Next(1,100)` → 1–49 M, 50–98 L, 99 XL; 1–4 select S/M/L/XL; out-of-range leaves incoming case reference (362 initialized `AttacheCaseS`). Applies even when inventory randomization is OFF. |
| `weaponPoolCheckedListBox` | 11111111111111100 | 350 `0319` (only `GetItemChecked(15)`); 352 `0145,016F,01BF,01EC,0213,0247,0354`; 361 list population; UI refresh handlers. | UI list is built by 361 from `AllWeapons[0..14]` checked true and `AllWeapons[15..16]` checked false (RiotGun index17 not added): index 15 is `HandCannonI`, 16 `PRLI`. 352 uses checked indices to build lists. 350's hardcoded merchant pool only tests index 15 to add `ChicagoTWI` (see §8.2). |
| `forceHandgunCheckBox` | 0/0/1 | 352 `02D4` first slot, `0778` second slot; UI 379/382/470. | ON: first pool = checked indices 0–3 + Matilda(index12); companion pool = checked 4–11 and 13..Items.Count-1 (index 17 absent); if first pool nonempty choose/remove from it, else fallback to main list then remove from main+companion. Second slot switches `local4` to companion pool before empty-check/draw. |
| `startingWeaponsChanceTrackBar` | 3/3/3 | 352 `073C`; UI 379/382/470. | Second slot draws `Next(0,5)` regardless of value; switch: 0 always decline; 1 accepts roll 0; 2 accepts roll 1–4; default accepts all. |
| `preventSameWeaponKindRollCheckBox` | 1/1/1 | 352 `0379`; UI 380/470. | Only on unforced first-weapon path; removes same-kind companions from `local4` and the chosen item (table §9.2). Forced paths skip this block. |
| `randomFirepowerCheckBox` | 1/1/1 | 347 `064A`; UI 402/470. | ON: removes MineThrower from local0 and runs firepower pass per §12.1. OFF: skips pass (`064A→086A`). Stream still closed. |
| `firepowerIncTrackBar` | 1/1/1 | 347 `0669`; UI 402/470. | Slider S for firepower formulas. |
| `randomCapacityCheckBox` | 1/1/1 | 347 `013C`; UI 403/470. | ON: runs capacity pass per §12.1. OFF: skips (`0146→0649`). |
| `capacityIncTrackBar` | 1/1/1 | 347 `0123`; UI 403/468/470. | Slider S for capacity formulas. |
| `balancedChicagoTWCheckBox` | 1/1/1 | Not read by 347/350/352; read at 356 `01B4` and 355 `001C`, UI 470. | PC tweak patch via SetExtraOptions/DisableBalancedCTWFromTweaks; no effect inside merchant/upgrade generator. |
| Cross-system controls consumed by 258 after soldWeaponList: `bonusAmmoChanceCheckBox`, `ammoBonusChanceTrackBar`, `handgunAmmoTrackBar`, `shotgunShellsTrackBar`, `tmpAmmoTrackBar`, `rifleAmmoTrackBar`, `magnumAmmoTrackBar`, `mineDartsTrackBar`, `chicagoTwAmmoTrackBar`, `handCannonAmmoTrackBar`, `pesetaAmountTrackBar`, `itemPesetaDropRatioTrackBar` | 1/1/1; 3/3/2; 40/40/40; 16/16/16; 100/100/100; 15/15/15; 15/15/5; 15/15/15; 80/80/80; 15/15/10; 1/1/1; 6/6/12 | 258 `02D6`, `0303/0308/032B/0330`, `059D–05FA`; 255 `0004`; see [campaign items](pc-build-b-campaign-items.md). | These do not alter 350 stock; they alter the ammo pool/weights and amounts once `StartingWeapon1/2` and `soldWeaponList` have been produced. |
| `randomizeEnemiesCheckBox`, `betaRoomR324ExtraEnemiesCheckBox`, `earlyEnemySpawnsCheckBox` | 1/1/1; 1/1/1; 0/0/0 | 344 `002C` master gate; 344 `0882` & 338 `03A4` beta; 344 `03C9/22D1`, 358 `00FF` early; 338 extra enemies; see enemy pages. | Gate 327 merchant placement (inside 344 master); beta + doors ON adds R324 to 344 local list; early spawn chooses 358 r101 template and affects 344/358. |
| `enemiesDropKeyItemsCheckBox` | 1/1/1 | 362 `035C` passes arg to 262 (unused there); 262 `02FC` reads live field; 253/278 consumers. | Changes key/drop candidate occupancy before 258; see [item pipeline](pc-build-b-item-pipeline.md). |
| `saveSettingsCheckBox`, `seedHashCheckBox`, `seedHashNumericBox`, `openLogCheckBox` | 1/1/1; 0/0/0; 1/1/1; 0/0/0 | 362 `00BE`, `005A/0067/009B`, `0454`. | Orchestration/logging only; seed choice affects entire stream as described in §2.1. |

## 4. `SetSelectedRooms` (358) complete template staging

358 runs from 360 `0009` before the pool count and before 168. It mutates files under `DoorRandoPath` and `DataPath`; copy calls use overwrite `true` (`ldc.i4.1`), deletes are guarded by `File.Exists`. No RNG, no logging. Paths below are exactly the IL string pairs (concatenated with `DoorRandoPath` or as literals).

| IL | Condition | Operation |
|---|---|---|
| `0000–005A` | `SelectedLanguage == 0` | Copy `AllFiles/Extra/r106/r106_015_w_message.txt` → `SingleDoorRooms/r106_015.txt`; `CreateDirectory(DataPath + "r106")`; copy `Tools/MDT/r106_cabinet/0000.MDT` → `DataPath + "r106/0000.MDT"`. |
| `005C–0080` | `SelectedLanguage != 0` | Copy `AllFiles/Extra/r106/r106_015_no_message.txt` → `SingleDoorRooms/r106_015.txt` (no MDT copy in this branch). |
| `0080–00FE` | each file exists | Delete `SingleDoorRooms/r30a_015.txt`, `SingleDoorRooms/r222_015.txt`, `SingleDoorRooms/r332_015.txt`. |
| `00FE–014B` | `earlyEnemySpawnsCheckBox.Checked` true / false | True: copy `AllFiles/Extra/r101/NoMendezDoor_noCutscene/r101_015.txt` → `TwoDoorOneWayRooms/NeedKey/r101_015.txt` (the IL uses the literal `Tools/DoorRandomizerData/TwoDoorOneWayRooms/NeedKey/r101_015.txt` destination); false: copy `AllFiles/Extra/r101/NoMendezDoor/r101_015.txt` → `TwoDoorOneWayRooms/NeedKey/r101_015.txt`. |
| `014B–0235` | `assignmentLeonModeCheckBox.Checked` false / true | False: for names `r228_015`,`r31c_015`, copy `AllFiles/{name}.txt` → `SecondaryOnlyOneWayRooms/ForSaddlerPathOnly/{name}.txt`. True: delete those two files if present. |
| `0236–029F` | `choices.ChosenBoss` equals `Regenerator` or `IronMaiden` | Copy `AllFiles/r307_015.txt` → `SingleDoorRooms/r307_015.txt`; else delete `SingleDoorRooms/r307_015.txt` if present. |
| `02A0–0329` | Assignment Leon ON + Saddler ON / Assignment Leon ON + Saddler OFF / Assignment Leon OFF | Copy `AllFiles/Extra/r112/r112_015_to_Saddler.txt` → `SingleDoorRooms/Reserved/r112_015.txt` / copy `.../r112_015_single_door.txt` → same / copy `r112_015_to_Saddler.txt` → same. |
| `032A–0386` | Assignment Leon true / false | Copy `AllFiles/Extra/r40e_015.txt` → `SingleDoorRooms/r40e_015.txt` / delete that file if exists. |
| `0387–03DE` | `IsR21dEnabled` true / false | Copy `AllFiles/Extra/r21d_015.txt` → `TwoDoorOneWayRooms/r21d_015.txt` / delete if exists. |
| `03DF–042D` | unconditional | Copy `AllFiles/Extra/r221_015.txt` → `SingleDoorRooms/r221_015.txt`; delete `SecondaryOnlyOneWayRooms/BreakPath/r228_015.txt` if exists. |
| `042D–0485` | `IsR317Enabled` true / false | Copy `AllFiles/r317_015.txt` → `RegularRooms/r317_015.txt` / delete if exists. |
| `0486–04DD` | `IsR31bEnabled` true / false | Copy `AllFiles/r31b_015.txt` → `TwoDoorOneWayRooms/Special/r31b_015.txt` / delete if exists. |
| `04DD–0535` | `IsR320Enabled` true / false | Copy `AllFiles/r320_015.txt` → `TwoDoorOneWayRooms/r320_015.txt` / delete if exists. |
| `0536–058D` | `IsR324Enabled` true / false | Copy `AllFiles/Extra/r324_015.txt` → `TwoDoorOneWayRooms/Special/r324_015.txt` / delete if exists. |
| `058D–05B1` | unconditional | Copy `AllFiles/Extra/r326_015.txt` → `RegularRooms/r326_015.txt`. |
| `05B1–05E3` | `IsR328Enabled` (368 always false) | Delete `TwoDoorOneWayRooms/Special/r328_015.txt` if exists. |

Because 360's count uses `RegularRooms` top-level files plus recursive `TwoDoorOneWayRooms/r*.txt` after 358, staging r317/r326, r21d/r31b/r320/r324, and the delete of r328 can change N and therefore the `Next(3,N/2)` draw. Files in `SingleDoorRooms`, `SecondaryOnlyOneWayRooms` and `Reserved` change the loaded pool/category only, not N. Staging persists in the tool tree between runs; no cleanup/restore method was traced here (unresolved, §15).

## 5. Door graph/storage deep checks and new findings

### 5.1 Already-decoded storage and linking slice

`119/120/148/149/150/151/166/168/172/173/181/185/186` and the room/storage formats are traced in [campaign door storage](pc-build-b-campaign-doors-merchant.md) with exact offsets. Key confirmed behavior for this accounting: `Room.Parse` applies `IsTriggerEventAllowedByRestrictions` (149) at parse time with precedence SingleDoor → OneWay → Secondary dictionary → true; `LoadFiles` requires category-dictionary membership plus the six-room secondary-only allowlist `{r208,r214,r228,r316,r31c,r327}`; `CreateTwoWayLink` (173) requires source return file (`Return/{src}_{ev}_return.txt`) and destination return file (except `r332:0` bypass), reads only `# Return Door Trigger Destination Data`, copies destination→source and source→destination, writes `RawData[15]` strings `Offset[52] = 0x9`/`0x7` for room arrays, and updates `ShuffledDestinationMap`; it has no RNG and no rollback.

### 5.2 167 `ForceMirrorLinks` and its map: verified empty

All-body field scan: field token `0x0400002E` (`ForcedMirrorLinks`) is referenced in exactly two instruction sites across all 873 decoded bodies:

- 99 `.cctor` `0x0219`: `newobj Dictionary...` (`0x0214`) then `stsfld ForcedMirrorLinks` (`0x0219`). No `Add` call is made between construction and store.
- 167 `ForceMirrorLinks` `0x000A`: `ldsfld ForcedMirrorLinks`; 167 then logs `Debug: Applying Forced Mirror Links ---` and enumerates the dictionary.

There is no later writer, no `Add`/`set_Item` reference, and no other method that loads the field. `HardcodedPaths` (`0x0400002D`) is equally empty in 99 (`0x020A newobj`, `0x020F stsfld`) and referenced only by 174 `049B,073C,1BFF` and lambda 613 `0014` (reads only; no `Add`). Therefore in the shipped binary 167 applies zero mirror links, and 174's hardcoded-path branches are inert. The behavior *if* entries were added is in [campaign door storage §Forced mirror links](pc-build-b-campaign-doors-merchant.md): lookup room in `Rooms`, find first `AvailableDoors` trigger with matching event, read `Return/{room}_{event}_return.txt` via 172, copy all six Return destination values, remove trigger from `AvailableDoors`, log success; missing room/return/trigger logs and skips. Whether the empty maps are intentional or unfinished Build B data is unresolved.

### 5.3 171 `CreateReturnFiles`: no caller, destructive end, shipped input files

All-body scan for MethodDef token `0x060000AB` (row 171) across the 873 decoded bodies found **zero** `call`/`callvirt`/`newobj`/`ldftn`/`ldvirtftn` instructions. 360 does not call it; 174/176/173/167/168/186 do not call it. Its static behavior remains the complete specification in [campaign door storage](pc-build-b-campaign-doors-merchant.md): creates `Return`, walks every `Rooms.Values` trigger, filters `IgnoredSourceEvents`, `ReturnBypassIdentifiers`, trigger type, destination ID resolvable in `Rooms`, uses `GuaranteedReciprocalPairings` then lambda 606 first unused reciprocal, writes two-section return files, logs, and finally **`Rooms.Clear()`** at `05D8–05E3`. Therefore:

- Shipped `Tools/DoorRandomizerData/Return/` files (242 `*_return.txt` files; `Return/` also contains `_test/`) are the input contract actually consumed by 167/172/173 in this binary. They are bundled data, not proof of an observed generation run.
- Any port that invokes 171 must do so before 168/174/176/173/186, must supply `Rooms` populated with all triggers (not just `AvailableDoors`), and must account for its clearing `Rooms`; regenerating Return files after loading would destroy the live graph. `CreateReturnFiles` creates the directory if absent but does not restore previous files. No regeneration trigger in the normal 362→360 path was found; external/reflection invocation or a future caller is unresolved.

### 5.4 174/175/176/360 remaining paths and new field/signature findings

Existing pages already decode the branch interiors: 164 cleanup gate `required in (M∪R) AND dependent not in M` and `MainPathOnlyRooms` clearing ([door selection](pc-build-b-door-selection.md)); 165 object-identity candidate exclusion, one-way allowlist only when `IsOneWayRoom` and record nonnull, `Next(candidates.Count)` even for one candidate; 174 source-vs-destination failure difference, anchor recovery skipping draws, final-link `CreateTwoWayLink` at `1A2F`, terminus doors moved to used, hardcoded quarantine ([door selection](pc-build-b-door-selection.md)); 175 failure branches including empty segment pool direct-link, no eligible start, no auxiliary, no final door ([route keys](pc-build-b-route-keys.md)); 176 restriction passes quarantine in place, exclusive terminus draw/forced cleanup, regular/one-way/single-door destination rules, leftover pair/self-link cleanup ([secondary paths](pc-build-b-secondary-paths.md)); 182–184 export/search/empty-file behavior ([route keys](pc-build-b-route-keys.md)).

Findings added/verified in this pass:

- **176 signature and unused ref parameter.** Method signature blob for 176 is `(bool enableAssignmentLeon, bool& unusedFlag)`. The body has zero occurrences of `ldarg.2`/`ldarg.s 2`/`ldarga` or `stind.i1` for the second parameter. 360 at `0319–0321` initializes local10=`true` and passes `ref local10`; local10 therefore remains true on every traced 176 path, so 360's `0346 ldloc.s 10; brtrue` / `034A Environment.Exit(1)` branch is dead in the shipped IL. If the ref was intended as a failure flag, its intended writers are missing/unresolved. Do not port "exit on failure" as proven PC behavior without deciding the intended contract.
- **`_allowMoreLoops` real effect in 176.** At `1BB7–1BCE` local21 is the remaining single-door list and local18 the remaining source-door list; local22 = `Min(local18.Count, local21.Count)` (`1BBB–1BCE`). At `1BD0–1BED`: if `_allowMoreLoops` is nonzero, local22 becomes `Min(local18.Count,local21.Count) * 3`; log at `1BEF–1C21` prints the resulting number and the cleanup loop from `1C29` runs up to local22 attempts. This is the only read of `_allowMoreLoops`; the earlier branch budget subtracts 1 or 2 based on the bool parameter, not this field.
- **176/175/174 field references (all-body scan).** `_enableKeyItemRequired` is read at 174 `00E4`, 175 `0050`, 176 `0947` (and stored by 158 from 360 `02BE`); `KeyItemRequiredSourceDoors` is read by 163 `0000`, 176 `095A/099F`, 182 `0074`, and initialized in 99; `MainPathFinalRoomId` read by 174 `0496/1BB3/1F0D` and 176 `0389`; `RoomLeadingToSaddler` read by 175 `0037/009D/0D50/0D5D/0D7C`; `KeepSaddlerBossFight` only at 175 `0D6F` (log message only, both branches join `0D9C`); `CandidateRoomsLeadingToSaddler` at 175 `0016/0023`; `_allowMoreLoops` only 176 `1BD1`; `OneWayRoomRestrictions` read by 165 `000F`, 166 `01D2/02C2`, 174 `0B5A/0EFC/0F20/106F/1091`, 175 `0781`, 176 `05FC/144F`, 177/179 logging; `RegularRoomRestrictions` read by 166 `0398`, 174 `0E99/1183/1982`; `SecondaryShuffleRestrictions` read by 176 `0491/13A8/13C4`, 177; `SingleDoorRestrictions` read by 166 `005A`, 176 `0F99/1C89`, 177 `0071`; `HardcodedPaths` only 174/613 as above.
- **174 argument convention.** 174's one bool parameter is passed `false` from 360 `0313`. Its internal meaning is not named by the IL and there is no second caller; the method's path/search behavior is the [door-selection page](pc-build-b-door-selection.md), not re-derived here.
- **360 cleanup scope.** 360 deletes old `ShuffledRooms` text files/subdirectories/AEVs before `LoadRoomData`, but `SaveChanges` (186) does not create `ShuffledRooms`; it writes via `Room.WriteToFile` (151) which only updates existing `Destination*` lines and preserves raw block lines such as `RawData[15]`. `Build`/repack 62 is called after 186 at `0341`; 62 was not expanded here (unresolved §15).
- **Door-off cleanup gap.** Because 362's OFF branch jumps to `02F2`, none of 360's `ShuffledRooms`/AEV cleanup, parse, linking, export or repack runs. Stale prior door outputs remain; item pipeline doors-OFF behavior is separately documented and can see stale process-static `AllRooms`/`MainPathRooms` ([conditional keys](pc-build-b-conditional-keys.md)).

### 5.5 359 BoatFix and 357 trainer toggle (360 helpers)

`BoatFix` (359) opens `Path.Combine(EtcPath, "emleon00.esl")` with FileMode.Open (`ldc.i4.3`), seeks `0x1400`, writes a 32-byte `byte[]` initialized from FieldRVA field `0x04000230`, seeks `0x1480`, writes 32 bytes from field `0x04000252`, closes, and writes `Fix for lake boat applied` to the log writer. The payload bytes are PC ESL template data; their GameCube meaning is not established. `ToggleEnterRoomsWithoutAshleyOption` (357) writes `[PATCHES]` / `AllowEnterDoorsWithoutAshley` = `value.ToString().ToLower()` through `SetIniValue` to `TrainerIniPath`; no RNG or graph effect.

## 6. Merchant/weapon method coverage summary

- 326/327 trace in §7 (new; previously only listed as call sites).
- 348 full trace in §8.5.
- 349/353 payload tables remain in [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md); this page records caller/stream/name-reachability interactions in §12.2–12.3.
- 350 full trace in §8.
- 351 full trace in §10.
- 352 full trace in §9.
- 347 structure + interactions in §12.1, formulas linked to [firepower](pc-build-b-firepower.md)/[capacity](pc-build-b-capacity.md).
- 355/356 read `balancedChicagoTWCheckBox` only for PC executable tweak patches; 356 also contains the door-ON NOP block (§3.1).
- 62 `ProcessFilesAndRepack` is only called from 360 `0341`; not expanded.

## 7. Merchant placement in the enemy pass: 326 `WriteMerchant` and 327 `SetMerchants`

`SetMerchants` (327) is called only by 344 `RandomizeEnemies` at `0ACE` (verified by all-body call scan), so it runs only when `randomizeEnemiesCheckBox` is checked (344's master gate at `002B–0036`). It is **not** the shop-stock writer 350; it rewrites fixed PC `emleon*.esl` records. It has no RNG. It opens files with `File.Open(EtcPath + name, FileMode.Open)` (`ldc.i4.3`) and has no exception handlers; missing `EtcPath` files throw and leave remaining files untouched. `EtcPath` resolution is not traced here.

`WriteMerchant` (326) signature is `void WriteMerchant(FileStream stream, byte first, byte second, int offset)`: seek `offset` (`SeekOrigin.Begin`), `WriteByte(first)`, `WriteByte(second)`, then `Write(new byte[5],0,5)` — exactly **7 bytes**: `[first, second, 0,0,0,0,0]`. In 327 every call passes offset = record_start + 1, writing record bytes +1..+7 (record grid is 32 bytes; shipped ESL files 8160 bytes = 255 records, all offsets below fit).

| ESL | Record (base = offset-1) | IL / call | Bytes written at offset | Condition |
|---|---|---:|---|---|
| emleon00.esl | record 94 (`0xBC0`) | `0016–0020`, offset `0xBC1` | `18 00 00 00 00 00 00` (WriteMerchant 24,0) | unconditional inside 327 |
| emleon01.esl | record 61 (`0x7A0`) | `0041–004B`, offset `0x7A1` | `18 00 00 00 00 00 00` | unconditional |
| emleon01.esl | record 73 (`0x920`) | `0050–005A`, offset `0x921` | `18 00 00 00 00 00 00` | unconditional |
| emleon01.esl | record 200 (`0x1900`) | `005F–0069`, offset `0x1901` | `18 00 00 00 00 00 00` | unconditional |
| emleon01.esl | record 140 (`0x1180`) +12 | `006E–00A4` | 10 bytes field `0x0400027A`: `BA F8 00 00 DA F9 00 00 28 23` (x=-1862, y=0, z=-1574, pad=0, r=9000 if interpreted as the row-329 layout) at `0x118C` | only when `randomizeDoorsCheckBox.Checked` |
| emleon02.esl | record 85 (`0xAA0`) | `00C0–00DC` | 7-byte array `[24,0,0,0,0,0,0]` at `0xAA1` | unconditional |
| emleon03.esl | record 85 (`0xAA0`) | `00FD–0119` | 7-byte `[24,0,0,0,0,0,0]` at `0xAA1` | unconditional |
| emleon03.esl | record 219 (`0x1B60`) +1..7, +12..13 | `011E–015C` | 7-byte `[24,0,0,0,0,0,0]` at `0x1B61`; then `BitConverter.GetBytes((short)0x20D0)` first 2 bytes `D0 20` at `0x1B6C` | unconditional |
| emleon04.esl | record 187 (`0x1760`) | `017D–0186` | `00 00 00 00 00 00 00` (WriteMerchant 0,0) at `0x1761` | unconditional |
| emleon04.esl | record 228 (`0x1C80`) | `018B–0195` | `18 00 00 00 00 00 00` at `0x1C81` | unconditional |
| emleon05.esl | record 169 (`0x1520`) | `01B6–01D2` | 7-byte `[24,0,0,0,0,0,0]` at `0x1521` | unconditional |
| emleon05.esl | record 239 (`0x1DE0`) | `01D7–01F3` | 7-byte `[24,0,0,0,0,0,0]` at `0x1DE1` | unconditional |
| emleon06.esl | record 33 (`0x420`) +1..7, +12..13 | `0214–0230`, `0235–0252` | 7-byte `[24,0,0,0,0,0,0]` at `0x421`; `BitConverter.GetBytes((short)0x0AC8)` first 2 bytes `C8 0A` at `0x42C` | unconditional |
| emleon06.esl | record 45 (`0x5A0`) | `0257–027C` | `WriteNewEnemyEntry` row 329 32-byte record at `0x5A0`: `byte0x18=5, byte0x19=3, enemyId=24, subId=0, x=250, y=0, z=200, r=-12188` (so byte0=1, byte1=24, byte2=0, byte8=0xD0, byte9=7, x/y/z LE, r LE, byte24=5, byte25=3, byte26=0x1A) | unconditional |
| emleon06.esl | record 187 (`0x1760`) | `0281–028B` | `18 00 00 00 00 00 00` at `0x1761` | unconditional |
| emleon07.esl | record 177 (`0x1620`) | `02AC–02CC` | 7-byte array `[30,6,0,0,0,0,0]` at `0x1621` (`byte1=30`, `byte2=6`) | unconditional |

The doors-ON record-140 payload matches the 10-byte `+12..+21` field layout used in [campaign enemies](pc-build-b-campaign-enemies.md) for 328 safe-Bingo writes; that is a structural correlation, not proof of runtime semantics. The shipped template at `emleon01.esl` record 140 already has byte1=24 (Merchant18) and different coordinates; the 327 write only overwrites `+12..+21`. Other `WriteMerchant` rows rewrite byte1 to 24/0 and bytes2–7 to zero (or `30,6` for emleon07 record 177) while leaving byte0 and bytes ≥8 unchanged; row 329 overwrites a full 32-byte record for emleon06 record 45. No PC runtime spawn/merchant behavior or GameCube mapping is asserted.

## 8. `RandomizeMerchant` (350) complete normal-campaign trace

Signature inferred by argument use: `RandomizeMerchant(Random rndInst, TextWriter log, Item startingWeapon1, Item startingWeapon2, Item startingCase, ref List<Item> soldWeaponList)` (362 passes `local2, local3, local4, ref local5` as args 3–6; `arg4` = StartingWeapon2, `arg5` = StartingCase, `arg6` = ref `List<Item>`). It opens `Bio4Path` with FileMode.Open at `0000–000B`; there is no try/finally and no `Close` on exception; normal path closes at `0C80`.

### 8.1 Item lists built before any write (local1–local4)

| Local | IL | Exact contents in order |
|---|---:|---|
| local1 | `000C–005E` | `BigBlackBass, BlackBass, Egg1, Egg2, Egg3, GGGHerb, GYRHerb` (7) |
| local2 | `005F–00B1` | `GGHerb, GRHerb, GYHerb, GreenHerb, YellowHerb, RedHerb, RYHerb` (7) |
| local3 | `00B2–00D8` | `FlashGrenade, HandGrenade, IncendiaryGrenade` (3) |
| local4 | `00D9–0120` | `MTScope, Red9Stock, Rifle1Scope, Rifle2Scope, TMPStock, Vest` (6); later overwritten at `07FE–08FA` with 22-item price list when weapon-price checkbox ON |

### 8.2 Fixed writes (always run, before the stock gate)

| Offset | IL | Length | Exact bytes |
|---:|---:|---:|---|
| `0x811CC0` | `0122–0149` | 8 | `FF FF 00 00 00 00 00 00` (byte[8]: index0=0xFF, index1=0xFF) |
| `0x811CE1` | `014E–0169` | **2** | `00 01` (byte[2]: index1=1; count constants `0018` at `015D` and `0168`) |
| `0x811960` | `016E–0195` | 8 | `FF FF 00 00 00 00 00 00` |

These writes occur on the open stream even when `randomizeMerchantStockCheckBox` is false and regardless of price checkboxes. They total **18 bytes**, correcting the earlier audit's 3-byte middle write / 19-byte total. The code relationship to shop records (A_R104 at `0x811C98` 5 slots, B_R102 at `0x811CC8` 6 slots; `0x811CC0 = A_R104+0x28`, `0x811CE1 = B_R102+0x19`) is recorded as raw PC write positions; game meaning is unresolved.

At `019B` `randomizeMerchantStockCheckBox.Checked` is tested; false branches `01A5 → 07CC` (skips all shelf stock and all 349 calls and skips the `arg6` list replacement at `033A–0341`). It still reaches `07CC` blank log and price sections. True proceeds to build the shop records and case list.

### 8.3 Stock generation when enabled

Record list `local7` order (17 records, `01AA–026A`): `A_R104, B_R102, C, D, E, F_R112, G, H, I, J, K_R200, L, M_R20F, N, O, P_R301, Q`. Per-record metadata (`Offset` PC executable offset and `itemAmount` slot count) is in [constructor data](pc-build-b-constructor-data.md); slot writes advance `local11` from `record.Offset` by 8 bytes each slot and write one `ItemID` byte at `Seek(local11, Begin)` (`050D–0537` for slot 0; `0729–0753` loop). Names are collected in local6 `List<string>`, sorted at `0769`, then logged `-{name}`; sorting happens after writes and does not reorder shelf slots.

**Hardcoded weapon pool local8 (`026C–0338`)**: `BlacktailI, BrokenButterflyI, HandgunI, Killer7I, MatildaI, MineThrowerI, PunisherI, Red9I, Rifle1I, Rifle2I, RiotGunI, RocketLauncherSU_I, ShotgunI, StrikerI, TMPI` (15 items) plus, **only if `weaponPoolCheckedListBox.GetItemChecked(15)` is true**, `ChicagoTWI` at `0318–0331`. Since 361 builds UI items `[0..14] = AllWeapons[0..14]` true and `[15..16] = AllWeapons[15..16]` false (RiotGun index17 not added), UI index 15 is `HandCannonI` (display name `"Handcannon (Balanced)"`), not `ChicagoTWI`. Thus in the shipped static UI order:

- `HandCannonI` and `PRLI` are never in 350's pool even if checked;
- toggling checkboxes 0–14 or 16 does not remove/add pool entries (pool is literal);
- `RiotGunI` and `RocketLauncherSU_I` are always in the pool;
- `ChicagoTWI` is added only when checkbox 15 (`HandCannonI`) is checked; with default mask `11111111111111100`, checkbox 15 is off, so Chicago Typewriter is absent from merchant weapon stock generation.

This is a static IL/UI-order prediction (a likely PC quirk/bug); runtime UI cannot reorder the list except by its own item collection changes not seen in 361/470. Treat as unresolved-for-intent but certain-for-static-flow.

**Case upgrade list local9 (`0333–03C3`)**: based on `arg5.Name`:
- `"Attache Case S"` → `[AttacheCaseM, AttacheCaseL, AttacheCaseXL]`
- `"Attache Case M"` → `[AttacheCaseL, AttacheCaseXL]`
- `"Attache Case L"` → `[AttacheCaseXL]`
- anything else (including `"Attache Case XL"`) → empty list.

**Per-record slot loop** (slot index 0 handled before loop; loop starts index 1 while `i < record.itemAmount`):

| Record / slot | IL | Item chosen | `SetInitialUpgrade` / arg6 effects |
|---|---|---|---|
| A_R104 slot 0 | `0434–0466` | `arg3` (`StartingWeapon1`) | calls 349 with offset `0x811950`; if arg6 does not contain arg3, adds arg3; then removes arg3 from local8 (`Remove` unconditional) |
| B_R102 slot 0 | `046B–049D` | `arg3` (`StartingWeapon1`) | calls 349 with offset `0x811968`; adds arg3 to arg6 if absent (already present from A); removes arg3 from local8 |
| Non-A/B slot 0 | `049F–050B` | gate `Next(0,15-4*s)`; if result <2 and local8.Count>0: `Next(0,local8.Count)` from local8, remove it, add to arg6 if absent; else 348 helper | gate and index draws occur before local8 count check; no 349 |
| A_R104 slot 1 | `057D–05A9` | `arg4` (`StartingWeapon2`) | if local8.Contains(arg4): remove from local8 **and** add arg4 to arg6; if not Contains: neither remove nor add; then 349 offset `0x811958` unconditionally |
| B_R102 slot 1 | `0627–0653` | `arg4` (`StartingWeapon2`) | same Contains block; 349 offset `0x811970` unconditionally |
| A_R104/B_R102 slot 2 | `05B4–0601` / `065E–06AB` | if `randomizeItemsCheckBox.Checked == false`: `ShotgunI`; remove ShotgunI from local8 if present; 349 offset `0x811980`; **no arg6 Add**. If true: call 348 helper (`local3, ref local4, local1`) | branch decision uses `randomizeItemsCheckBox` at `05B5`/`065F` |
| Non-A/B slot 1 | `06BC–071A` | gate `Next(0,5-s)`; if result <2 and local9.Count>0: draw/remove from local9 (case upgrades); else 348 helper | cases are sold in slot 1, not weapon pool |
| Any slot index ≥2 (A/B or non-A/B), or non-A/B slot1 when gate fails/cases empty | `06AD–06B8`, `070D–0718`, `071C–0727` | `GetNextGrenadeOrHealingItem(this, rnd, local3, ref local4, local1)` | helper result is **not** added to arg6 |

Every slot then seeks `local11`, writes `ItemID` byte, appends `Name` to local6, advances `local11 += 8`, increments index. A/B records are first in the list, so their slot-0/slot-1 `349` calls happen before other records.

**349 call table in 350 (verified all 6 sites)**:

| Room | Slot | Item | IL | Offset arg | Condition |
|---|---|---:|---:|---:|---|
| A_R104 | 0 | StartingWeapon1 (arg3) | `0441` | `0x811950` | stock ON; no RNG |
| B_R102 | 0 | StartingWeapon1 (arg3) | `0478` | `0x811968` | stock ON; no RNG |
| A_R104 | 1 | StartingWeapon2 (arg4) | `05AA` | `0x811958` | stock ON; no RNG |
| B_R102 | 1 | StartingWeapon2 (arg4) | `0654` | `0x811970` | stock ON; no RNG |
| A_R104 | 2 | ShotgunI | `05EA` | `0x811980` | stock ON and `randomizeItemsCheckBox.Checked == false` |
| B_R102 | 2 | ShotgunI | `0694` | `0x811980` | same |

`349` writes into the same open stream at the passed offset; it uses no RNG. Because A and B records both execute, a matched `StartingWeapon1`/`StartingWeapon2` item gets two initial-upgrade writes (at A's and B's offsets); ShotgunI gets the same payload written twice at `0x811980` when both slots-2 run. The fixed `ShotgunI` slot-2 branch removes ShotgunI from local8 but does not add it to arg6; arg6 may already contain it only if it was a starting weapon or drawn earlier.

### 8.4 Price sections (always reached after stock loop)

All price writes use the same open stream. `PriceOffset` is the `Item` PC offset from [item data](pc-build-b-item-data.md); the formulas are the exact raw IL transcribed against [merchant prices](pc-build-b-merchant-prices.md) with the interactions below.

1. **Weapon and equipment gate** `randomWeaponPriceCheckBox` at `07D3`; false jumps `0A99`. When ON:
   - Logs headers at `07E2–07F9`.
   - Builds **22-item** list into `local4` at `07FE–08FA`: 16 weapons (`BlacktailI, BrokenButterflyI, HandgunI, HandCannonI, Killer7I, MatildaI, MineThrowerI, PunisherI, Red9I, Rifle1I, Rifle2I, RiotGunI, RocketLauncherSU_I, ShotgunI, StrikerI, TMPI`) plus six gear items (`MTScope, Red9Stock, Rifle1Scope, Rifle2Scope, TMPStock, Vest`). This overwrites the earlier six-item local4 reference.
   - For each item in local4: write 2 bytes at `PriceOffset` = `Convert.ToInt16(10 * Next(10,U))`; `weaponPriceComboBox.SelectedIndex`: 0 → U=360 (`0x168`), 2 → U=1550 (`0x60E`), otherwise U=680 (`0x2A8`); log `{Name}: {stored*10}`.
   - Chicago Typewriter block `09D3–0A98` runs unconditionally within this gate (independent of stock/pool): read `weaponPriceComboBox`; index 0 → U=40000 (`0x9C40`), 2 → U=160000 (`0x27100`), else U=70000 (`0x11170`); `P = Convert.ToInt32(Next(1000,U))`; seek `0x312F38`, write 4 bytes `BitConverter.GetBytes(P)`; log `Chicago Typewriter: {P} ` (not ×10); then `P = Convert.ToInt32(P / 2)` (integer divide), seek `0x31438C`, write 4 bytes; log blank. No draw for the second write.
2. **Herb/grenade/gear gate** `randomHerbGrenadeCheckBox` at `0A9A`; false jumps `0BA2`. When ON:
   - `new List<Item>` then `AddRange(local1)`, `AddRange(local2)`, `AddRange(local3)`, `AddRange(local4)` in that order (`0AA9–0AC6`). Therefore list membership is: 7 bass/eggs/triple-herbs + 7 remaining herbs + 3 grenades + either (a) 22 weapon/gear items if weapon-price was ON, or (b) the original 6 gear list (possibly reduced by 348 removals) if weapon-price was OFF.
   - For every item in that list: `Convert.ToInt16(10 * Next(1,U))` with `weaponPriceComboBox` index 0→U=80 (`0x50`), 2→U=500 (`0x1F4`), else U=150 (`0x96`) at `0AF3–0B46`; write 2 bytes at `PriceOffset`; log `{Name}: {stored*10}`. Both ordinary and supply rolls execute for duplicated entries; the later supply write overwrites the ordinary value for all items in its list (including all 16 weapons if weapon-price ON).
3. **Cases gate** `randomAttacheCasePriceCheckBox` at `0BA3`; false jumps `0C75`, logs `Prices not randomized`, then closes at `0C80`. When ON: builds fresh `[AttacheCaseM, AttacheCaseL, AttacheCaseXL]` (independent of starting case), each gets `10 * Next(10, 400 * (attacheCasePriceComboBox.SelectedIndex + 1))` (`400` constant `0x190` at `0BFF`), writes 2 bytes at its `PriceOffset`, logs `{Name}: {stored*10}`; blank line at `0C6D`; close `0C80`.

### 8.5 `GetNextGrenadeOrHealingItem` (348) exact RNG/list contract

Signature from 350 call stack (`0500` etc): instance method with args `(Random rndInst, List<Item> arg2, ref List<Item> arg3, List<Item> arg4)`; 350 passes **arg2 = `local3` (3 grenades)**, **arg3 = `ref local4` (6 gear items during stock loop)**, **arg4 = `local1` (7 bass/eggs/triple-herbs)**. `local2` (7 herbs) is **never passed to 348**; herbs appear only in the price supply pass. The implementation (`0000–00B8`):

1. `ghItemRatio.SelectedIndex` (`0001–000B`) into local2:
   - index == 1: `Next(0,60)` → 0..59;
   - index == 2: `Next(36,101)` → 36..100;
   - else: `Next(0,100)` → 0..99.
2. Roll < 46 (`0039–0052`): return random item `arg2[Next(0,arg2.Count)]`. With 350's lists arg2 always has 3 grenades; no removal; one extra draw.
3. Roll 46..50 (`0054–005C`: checks `roll >= 46`, then `roll <=45` impossible branch, then `roll <51`): if the list referenced by `arg3` has `Count > 0` (`005E–0067`; there is no null guard before `get_Count`): pick `arg3[Next(0,arg3.Count)]`, `Remove` that item from the caller's `arg3` list (`007E–0081`) and return. Else (`0089–009F`) pick `arg4[Next(0,arg4.Count)]`. Note the `arg3` removal mutates 350's `local4` in place; later 348 calls see the shrunken gear list, and if weapon-price is off the later supply price pass sees the shrunken list.
4. Roll ≥51 (`00A1–00B6`): pick `arg4[Next(0,arg4.Count)]`.

Every call consumes **2 `Random.Next` calls** in the shipped 350 state (one range roll + one list index; if arg3 became empty, the second draw comes from arg4, not skipped). Ranges (arg2=3 items, arg3 starts at 6, arg4=7):
- index 0: roll 0–45 (46/100) grenades; 46–50 (5/100) gear w/o replacement or fish/eggs fallback; 51–99 (49/100) fish/eggs/triple-herbs.
- index 1: roll 0–45 (46/60) grenades; 46–50 (5/60) gear; 51–59 (9/60) fish/eggs/triple-herbs.
- index 2: Next(36,101): roll 36–45 (10/65) grenades; 46–50 (5/65) gear; 51–100 (50/65) fish/eggs/triple-herbs.
No empty-list guard exists for arg2/arg4 in 348; with 350's lists they are always 3/7, so no throw; direct callers with empty arg2/arg4 would call `Next(0,0)` and `get_Item(0)` (predicted exception). `local2` herbs are not reachable through 348 in this call pattern.

## 9. `RandomizeInventory` (352) complete trace and `SetUpgradesForNgPlusWeapons` (353)

352 signature from 362 call: `(Random rndInst, TextWriter log, ref Item startingWeapon1, ref Item startingWeapon2, ref Item startingCase)`; it opens `Bio4Path` at `0000–000B` and closes at `0914`.

### 9.1 Case selection and unconditional write

`attacheCaseSizeComboBox.SelectedIndex` switch at `0018–0094`:

- case 0: `Next(1,100)` → `1..49` M, `50..98` L, `99` XL (49/99, 49/99, 1/99); never S;
- case 1 → `AttacheCaseS`, case 2 → `AttacheCaseM`, case 3 → `AttacheCaseL`, case 4 → `AttacheCaseXL`; default leaves incoming `arg5` (362 initialized `AttacheCaseS`);
- always seeks `0x307CED` and writes case `ItemID` byte (`0095–00AC`); logs `Starting loadout log:`, blank, `Starting attache case is: {Name}.` (`00B1–00D0`);
- at `00D5–00E0` if `randomInventoryCheckBox.Checked == false`, jumps `090D` (writes blank, closes, returns). Thus OFF still selects/writes the case and leaves `StartingWeapon1/2` at 362 defaults (`HandgunI`/`ShotgunI`). ON enters full block.

### 9.2 Pool construction and selection (inventory ON)

- `local3` supply list (`00F0–0137`): `Egg1, Egg2, Egg3, FlashGrenade, HandGrenade, IncendiaryGrenade` (6).
- `local4` main pool (`0138–017E`): for `i=0..weaponPoolCheckedListBox.Items.Count-1` if `GetItemChecked(i)` add `AllWeapons[i]`. UI items are 17 entries (index 0..16); `AllWeapons[17] = RiotGunI` is not a UI item and cannot be selected here.
- 353 trigger (`0180–01B2`): if `local4.Contains(MatildaI) || local4.Contains(HandCannonI) || local4.Contains(ChicagoTWI)`, call `SetUpgradesForNgPlusWeapons(this, log, stream)` once at `01AD`; all six writes occur when triggered, irrespective of which item matched. No RNG.
- `local5` forced-handgun first pool (`01B2–0206`): checked indices 0–3 add `HandgunI,PunisherI,Red9I,BlacktailI`; if `GetItemChecked(12)` add `MatildaI`. `local6` companion pool (`0206–027C`): checked indices 4..11 add `AllWeapons[4..11]` (`BrokenButterflyI,Killer7I,ShotgunI,StrikerI,Rifle1I,Rifle2I,MineThrowerI,TMPI`), then indices 13..16 (`AllWeapons.Count-2` inclusive, i.e. 13,14,15,16) add checked `RocketLauncherSU_I, ChicagoTWI, HandCannonI, PRLI`; RiotGun index17 excluded. First pool and companion pool are not complements (Matilda is added to first if index12 checked, and remains in main local4 too).
- Fixed stream writes before first selection (`027E–0290`): seek `0x307D21`; write byte `6` (`ldc.i4.6`). Meaning not interpreted by IL.
- First supply pick (`0293–02CE`): seek `0x307CFC`; `Next(0,2)` into local0; choose `local3[local0]` (only `Egg1` or `Egg2` possible); write ItemID at `0x307CFC`; log `-{Name}`. This draw/display write happens before any force-handgun/weapon selection and before first-weapon draw.
- First weapon (`02D3–0343`):
  - If `forceHandgunCheckBox.Checked` (`02D4–02DE`): if `local5.Count > 0` (`02E0–02E8`): `Next(0,local5.Count)`, `arg3 = local5[roll]`, remove from local5; jump `0705`. If `local5.Count <= 0`: `Next(0,local4.Count)`, `arg3 = local4[roll]`, remove from local4 and remove arg3 from local6; jump `0705`. Note no empty-main guard on this fallback (if all unchecked, `local4.Count=0` → `Next(0,0)` then `get_Item(0)` predicted exception; forced mode with all unchecked).
  - If force off (`0344–0377`): `Next(0,local4.Count)` **before** checking `weaponPoolCheckedListBox.CheckedItems.Count` (`0344–0352`); if `CheckedItems.Count == 0` assign `arg3 = Egg3` (no index into empty list), else `arg3 = local4[roll]`. Then if `preventSameWeaponKindRollCheckBox.Checked` (`0378–0383`) run same-kind removal (below); else remove only arg3 from local4 (`06FB–0704`).
  - `0705–072F`: seek `0x307D32`, write `arg3.ItemID`, log `-{arg3.Name}`.
- Same-kind removal table for unforced path (`0388–06F8`): switch on `arg3.Name` characters/length; each branch removes the listed companions from `local4` and then removes `arg3` itself:
  - Handgun, Punisher, Red 9, Blacktail, Matilda → remove `HandgunI, PunisherI, Red9I, BlacktailI, MatildaI` (all five; then arg3 already among them removed).
  - Shotgun → remove `StrikerI`, then arg3 (Shotgun).
  - Striker → remove `ShotgunI`, then arg3.
  - Rifle → remove `Rifle2I`, then arg3.
  - Semi-auto Rifle → remove `Rifle1I`, then arg3.
  - Broken Butterfly → remove `Killer7I`, `HandCannonI`, then arg3.
  - Killer 7 → remove `BrokenButterflyI`, `HandCannonI`, then arg3.
  - Hand Cannon → remove `BrokenButterflyI`, `Killer7I`, then arg3 (name-match caveat: shipped item is `Handcannon (Balanced)`, so this branch is unreachable for shipped HandCannonI; it falls default and removes only arg3).
  - TMP → remove `ChicagoTWI`, then arg3.
  - Chicago Typewriter → remove `TMPI`, then arg3.
  - Any other/null name → remove only arg3.
- Second slot chance (`0732–0775`): `roll = Next(0,5)` always drawn regardless of slider; slider value `startingWeaponsChanceTrackBar.Value` into local2; switch (verified targets):
  - index 0 → decline always (local7=0);
  - index 1 → decline unless `roll == 0` (accept 1/5);
  - index 2 → accept iff `roll > 0` (roll 1..4 = 4/5);
  - default/other → accept always (local7=1).
  At `0773` if local7 true (accept):
  - if `forceHandgunCheckBox.Checked` (`0777–0782`) replace `local4` with `local6` (companion pool);
  - if `local4.Count ==0` add `Egg2` (`0788–0798`);
  - draw `Next(0,local4.Count)`, `arg4 = local4[roll]`; seek `0x307D28`, write `arg4.ItemID`; log `-{arg4.Name}`; jump `082D`.
  If local7 false (decline, `07E8–082D`): seek `0x307D28`; draw `Next(0,local3.Count)` (6 supplies); `arg4 = local3[roll]`; write ItemID at `0x307D28`; log.
- Companion/ammo selection (`082D–0908`): calls 351 twice:
  - first: `SelectItemReplacement(this, rnd, arg3, out qty local8, local3)` at `0837`; seek `0x307D3D` write returned ItemID; seek `0x307D3B` write qty byte; log `-{Name}` (+ ` ({qty})` if qty>1);
  - second: `SelectItemReplacement(this, rnd, arg4, out qty local8, local3)` at `08A6`; seek `0x307D48` write ItemID; seek `0x307D46` write qty byte; log same format.
  Finally blank line `090D`, close stream `0914`.

RNG draw order for 352 when inventory ON: (1) case draw only if `attacheCaseSizeComboBox.SelectedIndex == 0` (`Next(1,100)`); (2) 353 no draws; (3) early supply `Next(0,2)`; (4) first weapon draw (1 draw: `Next(0,local5.Count)`, `Next(0,local4.Count)`, or forced-else/forced-off `Next(0,local4.Count)` even before checked-count check); (5) second-slot chance `Next(0,5)`; (6) if accepted: second-slot index `Next(0,local4.Count)` after possible Egg2 add; if declined: supply index `Next(0,6)`; (7) 351 first: coin `Next(0,2)` + optional quantity/fallback draw; (8) 351 second: coin `Next(0,2)` + optional quantity/fallback draw. No other RNG in 352/351.

### 9.3 352 executable write inventory (PC offsets; meaning not independently established)

| IL | Offset | Width | Value / condition |
|---|---:|---:|---|
| `0095–00AC` | `0x307CED` | 1 | case `ItemID`; always, even inventory checkbox OFF |
| `027E–0290` | `0x307D21` | 1 | constant `6`; inventory ON only, before first selection draw |
| `0293–02B7` | `0x307CFC` | 1 | `local3[Next(0,2)].ItemID` (Egg1 or Egg2); inventory ON |
| `0705–071B` | `0x307D32` | 1 | `arg3.ItemID` (first starting weapon/supply); inventory ON; all force/unforced paths reach here |
| `07B7–07CE` / `07E8–0811` | `0x307D28` | 1 | second slot output ItemID: accepted `arg4.ItemID` or declined supply ItemID; inventory ON |
| `083E–0854` | `0x307D3D` | 1 | first companion ItemID from 351 |
| `0859–086A` | `0x307D3B` | 1 | first companion quantity byte from 351 |
| `08AD–08C3` | `0x307D48` | 1 | second companion ItemID from 351 |
| `08C8–08D9` | `0x307D46` | 1 | second companion quantity byte from 351 |

`353` writes six 8-byte FieldRVA arrays on the already-open `Bio4Path` stream, in IL order, with addresses/payloads in [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md): `0x8119E0`, `0x811A10`, `0x811A18`, `0x811B98`, `0x811BA0`, `0x811BB0` (Chicago Typewriter, Matilda, Hand Cannon pairs). Trigger condition is the checked weapon-pool list containing any of `MatildaI`/`HandCannonI`/`ChicagoTWI`, not the rolled output; no RNG, log or close.

## 10. `SelectItemReplacement` (351) exact branches and name audit

Signature `Item SelectItemReplacement(Random rndInst, Item weaponItem, ref byte quantity, List<Item> fallbackList)`; 352 passes `local3` (six supplies) as fallback. Entry always sets `*quantity = 1` (`0000–0002`) and always draws `coin = Next(0,2)` (`0003–000B`) before looking at `weaponItem.Name` (`000C–0012`).

| Exact input `Item.Name` match | IL branch | Companion Item and draw | Number of RNG draws |
|---|---|---:|---:|
| `Handgun` | `01D0–01F7` | coin 0 → `Silencer`, qty 1; coin 1 → `HandgunAmmo`, qty = `Next(7,13)*10` (70–120 by tens) | 1 if coin 0; 2 if coin 1 |
| `Red 9` | `01FC–0223` | coin 0 → `Red9Stock`, qty 1; coin 1 → `HandgunAmmo`, qty = `Next(7,10)*10` (70/80/90) | 1 / 2 |
| `TMP` | `0228–0250` | coin 0 → `TMPStock`, qty 1; coin 1 → `TMPAmmo`, qty = `Next(10,13)*10` (100/110/120) | 1 / 2 |
| `Mine Thrower` | `0255–026D` | always `MineThrowerAmmo`, qty = `Next(2,4)*10` (20 or 30); coin drawn but unused | 2 |
| `Rifle` or `Semi-auto Rifle` | `0272–0289` | `RifleAmmo`, qty = `Next(2,8)*5` (10–35 by fives) | 2 |
| `Broken Butterfly` or `Killer 7` | `028B–02A2` | `MagnumAmmo`, qty = `Next(3,8)*5` (15–35 by fives) | 2 |
| `Striker` | `02A4–02BB` | `ShotgunShells`, qty = `Next(2,6)*5` (10–25 by fives) | 2 |
| `Punisher`, `Blacktail` or `Matilda` | `02BD–02D6` | `HandgunAmmo`, qty = `Next(6,12)*10` (60–110 by tens) | 2 |
| `Hand Cannon` | `02D8–02F0` | `HandCannonAmmo`, qty = `Next(2,4)*10` (20 or 30) | 2 (branch unreachable for shipped `HandCannonI`; see note) |
| null or anything else | `02F2–0309` | `fallbackList[Next(0,fallbackList.Count)]`, qty stays 1 | 2 |

**Name audit (shipped items from 772 `.cctor`)**: 349/351/283 compare strings vs shipped `Item.Name` fields:

- `HandCannonI` is named `"Handcannon (Balanced)"` (`772:01FB`), so 351's `"Hand Cannon"` branch, 349's `"Hand Cannon"` branch and 283's `"Hand Cannon"` name test all fail for this Item. A starting or sold `HandCannonI` takes 351 fallback (random 6-supply item, qty 1), writes no 349 payload, and adds no `HandCannonAmmo` in 283.
- `"Chicago Typewriter"` has no switch entry in 351 (name length 18; 351's length switch has only 14 cases); 349 *does* handle `"Chicago Typewriter"` (matching `ChicagoTWI`); 351 falls to fallback; 283 handles it (adds 4 `ChicagoTWAmmo`).
- `"Rocket Launcher (Single use)"` (`RocketLauncherSU_I`) and `"PRL 412"` (`PRLI`) and `"Riot Gun"` (`RiotGunI`) have no 351 branch → fallback random supply item qty 1. 349 compares `"Riot gun"` (lowercase g) vs shipped `"Riot Gun"` (`772:013C`), and `RiotGunI` is not in the starting-weapon UI list anyway; 349's Riot branch is therefore unreachable via normal 350 calls.
- `"Handgun"`, `"Punisher"`, `"Red 9"`, `"Blacktail"`, `"Broken Butterfly"`, `"Killer 7"`, `"Matilda"`, `"Shotgun"`, `"Striker"`, `"Rifle"`, `"Semi-auto Rifle"`, `"TMP"`, `"Mine Thrower"` match shipped names exactly.
- Supply items (`Egg1`, `Egg2`, `Egg3`, `FlashGrenade`, `HandGrenade`, `IncendiaryGrenade`) have no 351 branch → fallback picks another random supply item qty 1 (two draws). A fallback branch's resulting quantity is always 1, not the selected supply's default.

Because the coin is drawn on every 351 call, toggling any starting item name changes subsequent 352 companion RNG consumption as well as the chosen companion; 351 doesn't use the fallback list for quantity.

## 11. `soldWeaponList` and starting-ammo interaction

1. 362 creates `local5 = new List<Item>` at `00F2–00F7` and passes it **by reference** to 350 at `0263`. At `033A–0341` inside 350 (only when `randomizeMerchantStockCheckBox.Checked` is true), 350 executes `ldarg.s 6; newobj List<Item>; stind.ref`, replacing 362's list object with a fresh empty list. When stock is OFF, the original 362 empty list remains and no 350 item writes are added to it.
2. Additions to this `soldWeaponList` in 350 (only with stock ON):
   - `StartingWeapon1` added at A_R104 slot 0 if not already present (`0446–0457`) and at B_R102 slot 0 if not already present (`047D–048E`); `Contains`/`Add` use List reference identity; `StartingWeapon1` is removed from local8 unconditionally.
   - `StartingWeapon2` added at A_R104 slot 1 and B_R102 slot 1 **only inside the `if (local8.Contains(StartingWeapon2))` block** (`0581–059B`, `062B–0645`); if not in local8 at that moment, it is not added (but 349 is still called). With both A and B records present and `StartingWeapon2` in local8, A adds/removes it, B skips the add (already present) and still calls 349 at `0x811970`.
   - Generic non-A/B slot 0 drawn weapons from local8 are added if not already present (`04DE–04EF`) and removed from local8 (`04F4–04F8`).
   - `ShotgunI` in A/B slot 2 when `randomizeItemsCheckBox.Checked == false` is **not** added to arg6 (`05C1–05EA`, `066B–0694`); it is removed from local8 and 349 called, but no `Add` to arg6. It can be in arg6 only by being a starting weapon or drawn earlier.
   - `GetNextGrenadeOrHealingItem` results are never added to arg6.
3. 262 receives `local5` by value as `soldWeaponList`; at `038E–03B3` if it Contains `Rifle1I` or `Rifle2I`, adds `InfraredScope` to the same list before `ConditionallyPlaceKeyItems` (269) places `soldWeaponList` items (doors ON target `AllRooms.ToList()`; doors OFF target all room filenames; see [item pipeline](pc-build-b-item-pipeline.md)), then passes it to 258.
4. 258 `0350–0386` calls `UpdateAmmoDrops(local2, soldWeapon)` once per entry in `soldWeaponList`, unconditionally (no checkbox, no magnum multiplier, no ammo for `InfraredScope` or unknown names). Starting weapons independently add ammo only when `bonusAmmoChanceCheckBox.Checked`; magnums (`BrokenButterflyI`/`Killer7I` only, via `IsMagnum` reference equality) multiply `ammoBonusChanceTrackBar.Value` by 3. If local2 is still empty, `TreasureBoxS` is added once (`0390–0395`). See [campaign items](pc-build-b-campaign-items.md) for the full list and amount formulas.
5. Interaction examples (predicted):
   - Default profile, stock OFF: `soldWeaponList` stays empty; 258's sold loop does nothing; starting weapons default `HandgunI`/`ShotgunI` still add bonus ammo if checkbox on. 350 fixed writes still occur and price sections still run.
   - Stock ON, default profile, inventory OFF: `StartingWeapon1=HandgunI`, `StartingWeapon2=ShotgunI`; A_R104 adds Handgun then Shotgun to arg6, removes both from local8; B_R102 re-calls 349 for both offsets but adds nothing new; `ShotgunI` slot 2 also removed if present. `soldWeaponList` includes Handgun, Shotgun plus shelf weapons drawn in slot 0; med/gear/grenade helper items are not in it.
   - Stock ON with `StartingWeapon2 = HandCannonI` (only possible if checkbox 15 checked): 350 calls 349 with offsets `0x811958`/`0x811970` but 349's name mismatch writes no bytes; local8 does not contain `HandCannonI`, so it is not added to arg6; 351 fallback picks a supply item qty 1; 258 adds no HandCannonAmmo for it. This is a consistent predicted chain from three name/Contains guards.
   - 258 ammo list size is dynamic: starting magnum with bonus checkbox on adds `3 * ammoBonusChanceTrackBar` calls × 3 MagnumAmmo entries (27 entries at Default/Normal), shifting 255/258 index mapping; sold weapon entries add their ammo entries at one call each regardless of checkbox. These are static list counts, not observed drops.

## 12. Weapon upgrades (347), initial-upgrade writer (349) and NG+ writer (353)

### 12.1 347 `RandomizeWeaponUpgrades` complete structure

- Signature from 362 call: `(Random rndInst, TextWriter log)`. Local0 weapon list construction `0000–00B5`: `Handgun, Punisher, Red9, Blacktail, BrokenButterfly, Killer7, Shotgun, RiotGun, Striker, Rifle1, Rifle2, TMP, MineThrower, Matilda, HandCannon, ChicagoTW` (16 `Weapon` descriptors; distinct from `Item` list and from 350's merchant pool). Local1 is a 4-element array `[BrokenButterfly, Killer7, HandCannon, Rifle1]` (`00B6–0121`) used only for the i=6 firepower special test.
- Opens `Bio4Path` FileMode.Open at `012E–0139` **before** both gates; closes at `0870–0872`; no try/finally.
- Capacity pass gate `randomCapacityCheckBox` at `013B–0146`; when ON reads `capacityIncTrackBar.Value` into local3 at `0122–012D`; iterates local0; per weapon: `CapOffset` local2, `CapacityStart` local8, index i=0..`CapacitySteps-1`; name switch at `01A3–045B` classifies into group formulas; rounds TMP/MineThrower/ChicagoTW increment up to next multiple of 5, Matilda to next multiple of 3, and Striker i==6 multiplies increment by 10; adds to running total; writes one byte `Convert.ToByte(total)` at `CapOffset` (`0524–0538`); mirrors same byte at `CapOffset+22` for Handgun/Red9/TMP/MineThrower (`059C–05B8`), and at `+22` and `+44` for Rifle/S.A. Rifle (`05BA–05F1`); logs `{total} ` via `D2`; advances base by 2 (`0609–060C`); loop i++ while i<`CapacitySteps`. No explicit 250 clamp: totals >255 throw on `Convert.ToByte`; tooltip 250 is not enforced here. Full formulas are [capacity](pc-build-b-capacity.md) (group list: Handgun/Matilda/Red 9/Rifle/Punisher/Blacktail; Shotgun/Striker/Killer 7/Riot Gun/B. Butterfly/Hand Cannon/S.A. Rifle; Chicago TW/TMP; other incl Mine Thrower).
- Firepower pass gate `randomFirepowerCheckBox` at `0649–0654`; when ON: `local0.Remove(MineThrower)` at `0659–0664`; local3 = `firepowerIncTrackBar.Value` at `0668–0673`; iterates remaining local0; per weapon `FpOffset` local2, running total local15 = `FirepowerStart`, i=0..`FirepowerSteps-1`; branches:
  - i=0: `A = ToInt32(FirepowerStart * 8 * (S * 5))`; `D = Next(1 + S/2, A/2 + S/2 + 3)` (`06D5–0705`);
  - i=6: if `local1.Contains(weapon)` (reference equality on the four descriptors; only `Rifle1` of the rifles) `A = ToInt32(FirepowerScale * 100)` else `A = ToInt32(FirepowerScale * 20)`; `D = Next(A/2, A/2 + 4*S + 5) + 3` (`070A–0756`);
  - other i, S=0: `A = ToInt32((FirepowerScale * 8) * 2.5f)`; `D = Next(1, A/2)` (`0758–0787`);
  - other i, S≠0: `A = ToInt32(FirepowerScale * 5 * (3*S))`; `D = Next(1 + S, A/2 + S/2 + 4 + i)` (`0789–07B8`).
  - `D` is `ToSingle(D) * 0.1f` added to running total; cap at 99.9f via branch (`07D0–07DE`); if `weapon.Name == "Handgun" && i == 0`, overwrite total with `1.0f` **after** the roll (`07EB–0807`); write 4 bytes `BitConverter.GetBytes(total)` at `FpOffset` (`0809–0814`); log `{total,5} |`; advance base by 4 (`0830–0833`); loop i<`FirepowerSteps`. Exact formulas and name strings are [firepower](pc-build-b-firepower.md); the i=6 string test uses `Weapon.Name` (`B. Butterfly`, `Killer 7`, `Hand Cannon`, `Rifle`), not Item names and not purchase/exclusive flags.
- Neither pass reads `upgradePriceComboBox`, `balancedChicagoTWCheckBox`, `startingWeapon` or stock lists; 347's descriptors' `CapOffset`/`FpOffset` are PC `Weapon` table offsets (constructor data decimal values), not G4BE08 offsets and not overlapping 349/353 address families (checked in [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md)).

### 12.2 349 `SetInitialUpgrade` call/reachability summary

Existing full payload table: 16 matched name branches, each `new byte[8]` + `RuntimeHelpers.InitializeArray` + `stream.Write(array,0,8)` at `Seek(arg3)`, then log; null/unmatched logs without writing; no RNG/flush/close. Six direct call sites all in 350 (table §8.3). Name-reachability against the actual `Item` objects passed by 350:

- StartingWeapon1/2 can be any checked UI item (`AllWeapons[0..16]`; excludes RiotGunI index17) or a supply item when inventory randomization produces one. 349 receives those Items and matches by `Item.Name`.
- Matched shipped starting items: Handgun, Punisher, Red 9, Blacktail, Broken Butterfly, Killer 7, Shotgun, Striker, Rifle, Semi-auto Rifle, Mine Thrower, TMP, Matilda, Chicago Typewriter (14 names) — plus ShotgunI slot-2 uses Shotgun.
- Unmatchable via normal calls: `Riot gun` (shipped Item is `Riot Gun`; also RiotGunI is not a UI-starting item), and `Hand Cannon` (shipped Item is `Handcannon (Balanced)`). Both still execute 349's `Seek` and logging line but write no bytes.
- A supply item or fallback-supply companion name matches no 349 branch and writes none.
- The meaning of the PC executable offsets `0x811950–0x811CE1` and effect on `bio4.exe`/gameplay remain unobserved.

### 12.3 353 `SetUpgradesForNgPlusWeapons` summary

Triggered only from 352 `01AD` when `randomizeInventoryCheckBox.Checked` and the checked weapon-pool list contains any of `MatildaI`, `HandCannonI`, `ChicagoTWI`; when called, six fixed 8-byte writes occur in fixed order at `0x8119E0`, `0x811A10`, `0x811A18`, `0x811B98`, `0x811BA0`, `0x811BB0` (payload table in [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md)). No RNG, log, flush or close; runs before 352's first weapon roll (`0180–01AD`). With inventory randomized off it is never called.

## 13. Predicted fixtures (instruction-derived, not PC run captures)

Every item below is a prediction from the verified IL. "Draw" means a `System.Random.Next` call on the shared generator; exact internal .NET state is not simulated.

1. **362 seed/draw order**: with `seedHashCheckBox=0`, seed is `new Random().Next(10000000,100000000)` (separate RNG), then `new Random(seed).Next(0,2)` sets `GlobalLuck` before any enemy roll; two runs with identical fixed seed and options must consume `GlobalLuck` first. If `randomizeEnemiesCheckBox=0`, 344/327/328/338 are skipped; if `randomizeItemsCheckBox=0`, 262 is skipped but 352/350/347 still run and 350 still writes fixed/shop/price bytes depending on their own checkboxes.
2. **360 path draws/overrides**: with `pathLengthCheckBox=1` and `minimumRoomsNumericUpDown=10`, `Next(3,N/2)` and `Next(0,100000000)` still occur first, then length=10; `straightBranchesCheckBox=1` with value 10 yields branches=`min(10, 10)=10`; default branches without override = `10/3+1=4` capped at 10 =4. With `straightBranchesCheckBox=1` value 99 and length 10, branches=10.
3. **360 count N after 358**: N counts only top-level `RegularRooms` files plus recursive `TwoDoorOneWayRooms/r*.txt` after 358. Enabling/disabling r317/r326/r21d/r31b/r320/r324 changes file existence in those directories and therefore can change N and the `Next(3,N/2)` outcome even for identical seed/options; r112/r221/r307/r40e in SingleDoorRooms do not change N.
4. **358 staging matrix**: Assignment Leon ON + Saddler ON → `SingleDoorRooms/Reserved/r112_015.txt` equals `r112_015_to_Saddler.txt`; Assignment Leon ON + Saddler OFF → `r112_015_single_door.txt`; Assignment Leon OFF → `to_Saddler`. r307 copied only when chosen boss is Regenerator or IronMaiden (otherwise deleted). r40e copied only when Assignment Leon ON (else deleted). r328 always deleted because 368 returns false. earlyEnemySpawns ON picks `NoMendezDoor_noCutscene/r101_015.txt`, OFF picks `NoMendezDoor/r101_015.txt`.
5. **167/171/174 static maps**: with shipped .cctor, 167 logs the header and applies zero mirror changes; `ShuffledDestinationMap` gains entries only from 173 calls. 171 never runs from 362→360; if invoked directly it writes Return files and leaves `Rooms` empty, so a subsequent 168/173/176 in the same run would fail/skip room lookups.
6. **176 loop flag**: construct a 176 state where remaining source doors=2 and remaining single-door termini=2. With `_allowMoreLoops=false`, local22=min(2,2)=2 cleanup attempts logged/attempted; with `_allowMoreLoops=true`, local22=6. Secondary branch budget earlier is unchanged by `_allowMoreLoops` (it depends on bool parameter only). With 360 always passing local10=true by ref and 176 never writing it, `Environment.Exit(1)` is not reached.
7. **327 merchant records**: `randomizeEnemiesCheckBox=1`, `randomizeDoorsCheckBox=0`: 327 writes the listed `WriteMerchant` records and 32-byte record but does not write emleon01.esl `0x118C`; doors ON adds `BA F8 00 00 DA F9 00 00 28 23` at `0x118C`. `emleon04` record 187 bytes become 7 zeros from offset `0x1761`; emleon06 record 45 becomes full row-329 record with byte0=1, byte1=24, byte2=0, x=250, y=0, z=200, r=-12188, byte24=5, byte25=3, byte26=0x1A. `randomizeEnemiesCheckBox=0` skips 327 entirely.
8. **350 fixed/stock-off**: `randomizeMerchantStockCheckBox=0`: stream opens and writes `FF FF 00 00 00 00 00 00` at `0x811CC0`, `00 01` at `0x811CE1`, `FF FF 00 00 00 00 00 00` at `0x811960` (18 bytes); makes no 349 calls or shelf writes; `soldWeaponList` remains the caller's original list (empty from 362); price sections still execute per their checkboxes; stream closes.
9. **350 shelf algorithms**: with stock ON, default weapon-price off/on configurations: A_R104 slot0 writes StartingWeapon1 at record offset and calls 349 at `0x811950`; B_R102 slot0 calls 349 at `0x811968`; A/B slot1 call 349 at `0x811958`/`0x811970`; slot2 with items ON calls 348 (consumes 2 draws) instead of Shotgun/349; with items OFF writes ShotgunI ItemID and calls 349 `0x811980`. Non-A/B slot0 `Next(0,15-4s)` accepts rolls 0/1 and then draws 1 pool index (2 draws total) if local8 nonempty; non-A/B slot1 `Next(0,5-s)` accepts rolls 0/1 then draws 1 case index (2 draws total) if local9 nonempty; failed gates/empty pools call 348 (2 draws). With slider 3 at default: slot0 bound 3 accepts 2/3; slot1 bound 2 accepts 2/2 (always) unless side effects alter; keep exact gate values rather than assuming fixed probabilities.
10. **350 case list dependency**: StartingCase S/M/L/XL determined by 352 produces local9 sizes 3/2/1/0 respectively; with local9 empty every non-A/B slot1 falls to 348 helper (2 draws). Starting case XL has empty local9.
11. **350 hardcoded pool quirk**: default profile (`weaponPoolCheckedListBox=11111111111111100`) gives local8 without ChicagoTWI; checking HandCannon checkbox index15 makes local8 include ChicagoTWI; checking/unchecking any other weapon checkbox does not change local8; HandCannonI and PRLI never appear in local8; RiotGunI and RocketLauncherSU_I always appear. This is static flow; actual UI event ordering not run.
12. **350 price overwrite**: with both `randomWeaponPriceCheckBox=1` and `randomHerbGrenadeCheckBox=1` and weaponPriceComboBox=1, ordinary pass writes 22 `PriceOffset` values with `10*Next(10,680)` then supply pass builds 39 entries (7+7+3+22) and overwrites all 22 prices again with `10*Next(1,150)`; total draws = 22 + 39 = 61 before case block (plus 3 if case checkbox on). With weapon-price OFF and supply-ON, local4 contains only remaining gear items after 348 removals; removed gear items receive no supply PriceOffset write. With case checkbox OFF, `Prices not randomized` is logged and stream closes, even if weapon/supply wrote prices.
13. **348 helper**: `ghItemRatio=0`, six successive 348 calls with rolls in 46..50 remove one gear item from `local4` each (6→5→4→3→2→1→0); a seventh call with a roll in 46..50 sees the empty list and takes the `local1` fallback, consuming `Next(0,7)` (still 2 draws total). Roll 10 picks from local3 (grenade only); roll 80 picks from local1 (fish/egg/triple-herb), never local2 herbs. Each call has exactly 2 Next calls.
14. **352 inventory write/case**: `attacheCaseSizeComboBox=0` with `Next(1,100)` outcomes 49→M, 50→L, 98→L, 99→XL; case ItemID written at `0x307CED` even when `randomInventoryCheckBox=0`. With inventory ON and no checked weapons: early supply `Next(0,2)` writes Egg1/Egg2 at `0x307CFC`; unforced first draw `Next(0,0)` is called then `arg3=Egg3` written at `0x307D32`; second slot chance draws; forced mode with no handgun pool/empty main is predicted to throw at `get_Item(0)`.
15. **351 branch draws**: starting `Handgun` with coin 0 → Silencer qty1 (1 draw); coin 1 → HandgunAmmo qty in {70,80,90,100,110,120} (2 draws). `Mine Thrower` → MineThrowerAmmo 20/30 with coin ignored (2 draws). `Handcannon (Balanced)` (shipped HandCannonI) → falls fallback to `local3` random supply qty1 (2 draws), not HandCannonAmmo. `Chicago Typewriter`, `Rocket Launcher (Single use)`, `PRL 412`, `Riot Gun`, egg/grenade starting items → same fallback qty1. Any fallback item assignment does not change quantity unless a matched ammo branch sets it.
16. **349/353/name**: `SetInitialUpgrade(Item{Name="Riot Gun"},...)` and `Handcannon (Balanced)` perform Seek/log and write zero bytes; `SetInitialUpgrade(Item{Name="Riot gun"},...)` would write the Riot payload (8 bytes) but no shipped Item reaches 350 with that name. 353 runs iff `randomizeInventoryCheckBox` ON and checked pool contains Matilda/HandCannon/Chicago; writes all six payloads even if only one triggered.
17. **347 gates/edges**: both `randomCapacityCheckBox` and `randomFirepowerCheckBox` off: 347 still opens/closes Bio4Path, consumes no draws and writes nothing. Capacity running total >255 on `Convert.ToByte` predicted exception; no 250 clamp. Firepower MineThrower is excluded only when firepower pass is ON; Handgun i=0 overwrites result with 1.0 after consuming draw. i=6 special only for `BrokenButterfly`, `Killer7`, `HandCannon`, `Rifle1` descriptor names.
18. **soldWeaponList linkage**: stock ON + inventory OFF defaults → soldWeaponList gains HandgunI and ShotgunI at A_R104 (including A slot1 Contains/Add) and then shelf weapons drawn from slot0; B_R102 calls 349 for StartingWeapon1/2 and ShotgunI again but adds no new instance/duplicates; `ShotgunI` slot-2 isn't added if not already; helper outputs never enter soldWeaponList; 262 adds InfraredScope iff Rifle1I/Rifle2I present; 258 adds ammo for each sold entry once, plus starting-weapon bonus ammo (magnum 3×).
19. **Cross-check door item fixtures** already in [conditional keys](pc-build-b-conditional-keys.md) and [secondary paths](pc-build-b-secondary-paths.md) remain valid; this page adds 253 r20e doors-ON/OFF difference (`[83,224,318,365,412]` vs `[412]`+key `[271,365]`) and 344 R103/R20D/R229 variance difference.

## 14. Cross-page consistency notes

- [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md) formerly gave three bytes at `0x811CE1`; it has been corrected to match direct IL (`newarr byte` count 2 at `015D`/`0168`; index1=1): 2 bytes `00 01` and an 18-byte total.
- [merchant prices](pc-build-b-merchant-prices.md) formerly described the supply fourth list as only six gear items; it has been corrected to reflect the conditional overwrite of `local4` to the 22-item list at `07FE–08FA` when weapon-price is ON and the possible in-place 348 removal mutation when weapon-price is OFF.
- [starting case](pc-build-b-starting-case.md) retains the `Hand Cannon` comparison string but now flags that shipped `HandCannonI.Name` is `"Handcannon (Balanced)"`, so that branch is unreachable without a name change. The earlier page did not list 352 executable write offsets or the no-branch status of Chicago Typewriter/Rocket Launcher/PRL/Riot Gun; details are in §9.3/§10.
- [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md) and [initial-upgrades](pc-build-b-initial-upgrades.md) remain consistent on 349/353 writes after the audit's superseding table; this page adds that normal 350 calls make the Riot gun branch unreachable and the Hand Cannon branch name-mismatched for shipped Items.
- [campaign door storage](pc-build-b-campaign-doors-merchant.md) already documents 119–186 storage; this page verifies 167 map emptiness, 171 zero callers, 358 full staging, and 176 unused ref bool / `_allowMoreLoops` effect.
- [port map](pc-build-b-port-map.md) summary of Generate call order is confirmed; note `RandomizeInventory`/`RandomizeMerchant`/`RandomizeWeaponUpgrades` run unconditionally in 362 before checkbox gates.
- [conditional keys](pc-build-b-conditional-keys.md) and [item pipeline](pc-build-b-item-pipeline.md) remain the evidence for doors-OFF item behavior; this page adds 327 doors-ON payload, 344 variance edits, 253 r20e split, and 356 NOP block.

## 15. Explicit unresolved behavior and evidence limits

1. **No observed PC execution or seed output.** `Seedlogs/` is empty; all formulas, branch decisions and fixtures here are IL predictions. No same-build/same-profile/same-seed PC comparison, `bio4.exe` execution, or screenshot/shop observation exists.
2. **No GameCube mapping or gameplay proof.** PC room text (`# Event`, `Offset[52]`), Return files, PC ESL 32-byte records, PC executable offsets and PC `Bio4Path` files are not G4BE08 room/script/AEV data. Arrival coordinates/facing, stage/room encodings, Ashley segments, story jumps, key order, item pickup reachability, merchant reachability and phone playability are unverified.
3. **62 `ProcessFilesAndRepack` unexpanded; external repack tooling unverified.** The external `ITA_Repack`/repack batch/tool, file enumeration/case sensitivity, and how 62 consumes `ShuffledRooms`/`AEV` outputs were not traced; missing-file/exception behavior not observed.
4. **171 `CreateReturnFiles` caller/regeneration unresolved.** Zero direct call/`ldftn` references in 873 bodies; whether it is dead, invoked externally/reflectively or intended for future use is unknown. Its clearing `Rooms` and lack of rollback/restore make mid-pipeline use destructive; the shipped 242 Return files remain the only traced input contract.
5. **ForcedMirrorLinks/HardcodedPaths emptiness unresolved in intent.** No later writes/Add calls exist in decoded IL; whether Build B omits intended entries or intentionally ships empty maps is unknown. Any future ported map needs 167/174 behavior verified against a real PC run.
6. **176 failure flag and retry semantics.** Second `ref bool` parameter is never read/written by 176; 360's `Environment.Exit(1)` is unreachable in traced flow. Whether a failure flag was intended, how seed-wide retry/abort should behave, and unreachable/exception paths in 174/175/176 not simulated.
7. **358 file staging persistence and errors.** 358 copies/deletes tool templates before counting; no cleanup/restore in traced path, so repeated runs diverge from shipped file state; missing source files, read-only directories, `SelectedLanguage` enumeration/value mapping, MDT copy effect and case-insensitive filesystem behavior (`Tools` vs `tools`, literal `.\Tools\...` path) are untested.
8. **327/326 merchant placement semantics.** The exact meaning of 7-byte writes at record+1, the 32-byte row-329 record at emleon06 record45, the coordinate payload at emleon01 record140, short writes `0x20D0`/`0x0AC8`, record fields byte0/byte8/9/24–26, `EtcPath` resolution, and runtime merchant/enemy spawn behavior are not established. Whether 327's writes conflict with 328/338/344 later writes in the same run is not simulated.
9. **350 fixed/shop executable writes and meaning.** Destination meaning of `0x811CC0`, `0x811CE1`, `0x811960`, shop record `Offset` and item `PriceOffset` writes; whether executable writes change the running game or are pre-generation patches; no PC `bio4.exe` observation. The hardcoded pool vs checkbox-15 mismatch, price overwrite ordering, case-slot semantics and `soldWeaponList` quirks are static facts but their intended game effect/PC bug status is unconfirmed.
10. **350 edge input values.** `newWeaponChanceTrackBar` values ≥4/≥5 make `Next(0,15-4s)`/`Next(0,5-s)` bounds non-positive; `Random.Next` exception/edge behavior not observed. `attacheCasePriceComboBox`/`weaponPriceComboBox` out-of-range indices fall into else branches by static switch; UI profile loading could supply out-of-range values; not tested.
11. **348 RNG/empty-list/general caller limitations.** Only 350's call pattern (arg2=3, arg3=ref local4, arg4=7) is modeled; direct callers with empty lists predicted to throw at `Next(0,0)`+`get_Item(0)`; `ghItemRatio` indices outside 0/1/2 all take the 0..99 branch; whether `ghItemRatio` has other combo entries in shipped UI not fully resolved (saved 0 and UI handler only range tested statically).
12. **352 executable writes/semantics.** Meaning of `0x307CED`, `0x307D21` (constant 6), `0x307CFC`, `0x307D28`, `0x307D32`, `0x307D3B/3D/46/48` not established; whether they target base executable bytes before/after `bio4.exe` load; whether runtime reads modified bytes; observed PC output unavailable. Forced-all-unchecked exception, `Random.Next` zero-bound behavior in .NET version, and UI checkbox/item ordering at runtime beyond traced 361/470 are unverified.
13. **351/349/283 name-mismatch impact.** Shipped `HandCannonI` name `"Handcannon (Balanced)"` and `RiotGunI` `"Riot Gun"` make 351/349 branches unreachable and 283 skips Hand Cannon ammo; whether any runtime setter/profile/language changes `Item.Name`, adds/renames items or bypasses UI order before 351/349/283 is unknown. The Hand Cannon/Riot branches' behavior is known only for hypothetical items. `Chicago Typewriter`/Rocket/PRL/Riot fallback behavior is static.
14. **349/353 payload meaning and access.** Fixed 8-byte payloads at `0x811950–0x811BB0`, `0x312F38`, `0x31438C`, `0x307...` are raw PC locations; payload bytes (enumerated in audit) and their game effect, whether runtime reads them or they only matter for a patched `bio4.exe`, and `Item.Name` changes before 349 remain unobserved. `upgradePriceComboBox` UI/profile round-trip observed in metadata only; no runtime UI reflection was executed.
15. **347 upgrade arithmetic/consumer limits.** No explicit 250 clamp; `Convert.ToByte` overflow exception threshold, exact float rounding (`ToSingle`, cap 99.9), `Weapon.Name` descriptor strings vs runtime names, `FirepowerSteps`/`CapacitySteps` per weapon table constants and `CapOffset`/`FpOffset` destination meaning are static; downstream game effects and exclusive-upgrade interaction/flags are not traced. CE4's 999 capacity fork is not PC parity.
16. **347/350/352/362 stream safety.** No try/finally around `Bio4Path` streams in 347/350/352; exception behavior (file missing, `Next` invalid bounds, byte overflow) leaves stream state/partial writes unobserved. 350 normal path closes; `Bio4Path`/`EtcPath` resolution not traced.
17. **Cross-subsystem door reads not fully simulated.** 253 r20e position set, 260/261/262/269 doors-ON/OFF key/item behavior, 335 R20D assignment, 344 variance/R324 list/AEV copy, 356 NOP patch, 410 BoatFix are static edits; downstream item placement counts, enemy selection, AEV geometry and actual crash/fix effects are not executed. 356 NOP target meaning and 359 ESL payload meaning unverified.
18. **349/353/347 `SetInitialUpgrade`/`Weapon` data table completeness.** Constructor data tables in [constructor-data](pc-build-b-constructor-data.md) are static declarations; whether other methods add items/weapons or alter Name/ID/offsets at runtime (e.g., through unpacked assets/profile) is not exhaustively established. 261/278/279/254 item merges and ITA parser behavior remain on linked pages, not re-proved here.

## 16. Reproduction and evidence locations

All static traces above are reproducible from the workspace root with explicit nonzero rows; do not run the atlas generator with zero arguments casually. Examples used/checked for this page:

```sh
python3 .harness/analysis/build_b_reference.py 99 119 120 148 149 150 151 152 157 158 159 160 161 162 163 164 165 166 167 168 169 170 171 172 173 174 175 176 181 185 186 326 327 347 348 349 350 351 352 353 356 357 358 359 360 362
sha256sum Rnd_April_11_B/RE4_PC_Randomizer/RE4RND_v2.exe
```
(Selected raw traces were already saved in `$HARNESS_SCRATCH`; new scans were read-only Python over the same verified image. No source/game/ISO/build/atlas files were modified.)

Local related pages: [port map](pc-build-b-port-map.md), [settings index](pc-build-b-settings-index.md), [control sites](pc-build-b-control-sites.md), [call sites](pc-build-b-call-sites.md), [door selection](pc-build-b-door-selection.md), [secondary paths](pc-build-b-secondary-paths.md), [route keys](pc-build-b-route-keys.md), [door restriction data](pc-build-b-door-restriction-data.md), [campaign door storage](pc-build-b-campaign-doors-merchant.md), [merchant prices](pc-build-b-merchant-prices.md), [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md), [constructor data](pc-build-b-constructor-data.md), [starting case](pc-build-b-starting-case.md), [firepower](pc-build-b-firepower.md), [capacity](pc-build-b-capacity.md), [initial upgrades](pc-build-b-initial-upgrades.md), [campaign items](pc-build-b-campaign-items.md), [item data](pc-build-b-item-data.md), [conditional keys](pc-build-b-conditional-keys.md), [item pipeline](pc-build-b-item-pipeline.md), [ITA room data](pc-build-b-ita-room-data.md), [GC return crosswalk](pc-build-b-gc-return-crosswalk.md), [GC item crosswalk](pc-build-b-gc-item-crosswalk.md).
