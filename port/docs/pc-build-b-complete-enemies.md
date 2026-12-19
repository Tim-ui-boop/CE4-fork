# Build B campaign enemy randomizer: complete static setting and branch inventory

> Current CE4 status: [Unified Campaign Generation](unified-campaign.md). Build B findings below are reference evidence.

Research only. This page is a static instruction-level inventory of the normal-campaign enemy path in the fingerprinted April 11 Build B executable (SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc`). It uses the embedded managed IL, shipped profile values and PC templates. It does not run the PC binary, does not compare a PC seed, and does not map any PC ESL byte to G4BE08 disc data. Existing topic pages remain the detailed evidence for their own slices:
[port map](pc-build-b-port-map.md), [settings index](pc-build-b-settings-index.md), [control atlas](pc-build-b-control-sites.md), [call atlas](pc-build-b-call-sites.md), [constructor data](pc-build-b-constructor-data.md), [enemy controls](pc-build-b-enemy-controls.md), [enemy generation](pc-build-b-enemy-generation.md), [campaign layout 328](pc-build-b-campaign-enemies.md), [extra enemy writers](pc-build-b-extra-enemies.md), [enemy HP](pc-build-b-enemy-hp.md).

Coordinates are hexadecimal IL offsets unless marked otherwise. Record indexes are zero-based; a PC ESL record is 32 bytes. "Static prediction" below means derived from IL and metadata only. No `Seedlogs/` capture exists in the shipped PC folder at inspection (directory empty), so no observed Build B seed/output is used anywhere on this page.

## What this page adds and corrects

- It inventories every saved enemy/HP/boss/ratio/safety/special-spawn control from the 169-key settings index, with its direct consumer, disabled/default behavior and unresolved points, plus the two directly referenced but non-serialized HP fields `numericUpDown41`/`numericUpDown42` (absent from all three shipped profiles).
- It traces the **whole** `RandomizeEnemies` (344) flow, including previously unexpanded branches: group pre-selection draws and the unconditional `Next(0,6)`; the `Zealot1C.SubTypes` rewrite from `GlobalLuck`; the door/early-spawn room-variance rewrites; the exact 80-room base list plus `R324`/`R328`/`R31B`/`R332`/mercenary additions; per-room mixed/Ganado/Mercenaries pools; the non-Ganado cap and error dialog; the record-level tag filter and protected-kind list; the complete per-room record-selection table; special record writes for `Wire Trap`, `R10F`, `Novistador (Normal)/(Flying)` and the random `r` write at record `+20`; and the exception edges.
- It resolves the earlier open `requiresExtraByte`/`Byte1A` question by scanning all 873 decoded bodies: field tokens `0x040003F9`/`0x040003FA` are stored only in constructor 799 and are read nowhere in the executable's IL.
- It records the static data-flow problem with `EnemySelectionChoices.ChosenBoss`: 344 builds a **new** choices object in local 17, ignores its `enemyChoices` argument, and at the end only executes a dead `starg.s 4`; 362 passes its own untouched choices object to 360/358. The 358 `get_ChosenBoss` gate therefore sees `NoEnemy` under the traced normal path. Other choice fields are either internal to 344 or unused.
- It clarifies that 344's `156F` branch is `isEmergencyRoll`, not a VR/alternate flag, and that `isEmergencyRoll` also skips the snake and Don José blocks.
- It records 344's `SetMerchants`/`MoveAndRemoveEnemies`/`WriteEntriesForExtraEnemies` call order and the static overlap between their 32-byte writes and 344's later per-room loop (tags of 328/338 records match rooms; the final bytes need a full simulation).
- It expands 346 `RandomizeEnemyHealth`: the `skipBio4Exe` parameter, the gated `Bio4Path` 2-byte write at `0x0E7EE7`, the unconditional `omake00.esl` writes at `0x1BA8`/`0x1BC8` with ×3 clamp, the 254-record loop (record 254 is never HP-written), and the per-file/per-tier progression cap. It also notes that `ProgressiveHealthCheck` reads only byte+1 (its `byte02` parameter is unused).
- It records the early-spawn door-template copy at 358 `00FF`, and the `enemyVarietyTrackBar`/`randomizeDoorsCheckBox` variance rewrites at 344 `03C8–049C`.
- Where an older page is ambiguous rather than contradictory, this page gives the exact branch; no older page was edited.

## Generator phase order (normal campaign path)

`GenerateSeedButtonClick` (362, IL length 1257) is the normal campaign entry. Its static order is:

| Step | 362 IL | Action / settings gate |
|---:|---|---|
| 1 | `0000–0018` | Require `EtcPath` exists; `CheckIfQingshengDLLFilesFound`; disable Generate button/status UI. |
| 2 | `0059–00B1` | Seed: if `seedHashCheckBox` is checked, use `seedHashNumericBox.Value` as int; otherwise wait 50 ms, construct an unseeded `Random`, draw `Next(10000000,100000000)`, store it in `seedHashNumericBox`; construct `new Random(seed)` into local 1. |
| 3 | `00B2–00D1` | Create `SeedlogFolderPath`; if `saveSettingsCheckBox`, call `CheckForValidFileNameAndSave`. |
| 4 | `00D2–00DA` | **Always** `GlobalLuck = local1.Next(0,2)` — even if enemy randomization is later off. This draw precedes the enemy checkbox and shifts the stream seen by every later system. |
| 5 | `00DF–0131` | Cache `HandgunI`/`ShotgunI`/`AttacheCaseS`, allocate starting-supply list and `EnemySelectionChoices` local 6, append seed header to `SeedlogTxtPath`. |
| 6 | `0138–013C` | `RestoreFiles(false,false,false)` → `CopyEslFiles` + `PrepareFilesA`/`B` (251 restores `OriginalEslData` into `EtcPath` and removes `.esl.lfs` artifacts; path resolution not traced). |
| 7 | `0141–016F` | If `randomizeEnemiesCheckBox` checked: `RandomizeEnemies(344)(local1, sw, isEmergencyRoll=false, local6, isVrGeneration=false)`. Else append `"Enemy randomization not activated."` to the log. |
| 8 | `0170–0186` | If `randomEnemyHealthCheckBox` checked: `RandomizeEnemyHealth(346)(local1, sw, skipBio4Exe=false)`. |
| 9 | `0187–021E` | Loop i=0..7 copies `YourESLFiles/emleon0{i}.esl` (path built with `MainItemRandomizerPath`) to `./../BIO4/Etc/emleon0{i}.esl` with overwrite; this copy happens regardless of the enemy checkbox. Exact path resolution is unresolved. |
| 10 | `0240–026E` | `RandomizeInventory(352)`, store `StartingWeapon1/2`, `RandomizeMerchant(350)` (with supplies), `RandomizeWeaponUpgrades(347)`. |
| 11 | `0273–02DD` | If `randomizeDoorsCheckBox`: save cwd, `MainDoorRandomizer(360)(local1, sw, local6)`, catch exception → message/Close, restore cwd. Else log `***Doors not randomized.***`. |
| 12 | `02F2–02FA` | `SetExtraOptions(356)(local1, sw)` unconditionally. |
| 13 | `031C–03C3` | If `randomizeItemsCheckBox`: `MainItemRandomizer(262)` (passes `enemiesDropKeyItemsCheckBox.Checked`); else log not activated. |
| 14 | `03C4–04E8` | UI finish; show success dialog if `GenerationSuccessful`; optionally open log; delete `FullItemLogPath`; close stream. |

Inside 344 the static order is: (1) open `EtcPath/emleon00.esl` and write 0 at offset 1 (record 0 byte+1) **before** the master checkbox (`0000–0026`); (2) `randomizeEnemiesCheckBox` gate → return at `0036` if off; (3) `SetMaxEnemyAmount(341)` and `SetEnemyChances(342)` (`003C`,`0042`); (4) build `EnemySelectionChoices` groups/pre-selections and call `LogExclusionChoices(340)` (`0066–03C3`); (5) apply early-spawn/door/variety variance rewrites and AEV copy, then rewrite `Zealot1C.SubTypes` from `GlobalLuck` (`03C8–050A`); (6) build room list local 25 (`050A–0917`); (7) snake replacement (`0928–0AC8`); (8) `SetMerchants(327)` (`0ACE`), `MoveAndRemoveEnemies(328)` (`0AD4`), `WriteEntriesForExtraEnemies(338)` (`0ADB`); (9) build pool local 0/local 1 (`0AE1–0B2A`); (10) per-room loop over local 25 (`0B30–281E`); (11) `RandomizeBosses(339)` (`282A`); (12) dead `starg.s 4` and return (`282F–2836`).

Other UI entry points touching this subsystem:
- `RerollEnemiesButtonClick` (410): constructs an unseeded `Random()`; calls `CopyEslFiles`; creates `RerolledEnemies.txt` StreamWriter; calls 344 with `isEmergencyRoll=true`, fresh choices, `isVrGeneration=false`; calls 346 **unconditionally** (not gated by `randomEnemyHealthCheckBox`) with `skipBio4Exe=true`; calls `BoatFix` only if `randomizeDoorsCheckBox`. No inventory/merchant/weapon/door/item calls.
- `vrEnemyRandoButton_Click` (461): restores files, calls 344 (internal master gate still applies) with `isVrGeneration=true`, then 346 if `randomEnemyHealthCheckBox` with `skipBio4Exe=true`; VR OBB packaging is out of scope.
- `RandomizeEnemiesCheckBoxCheckedChanged` (405) and `EnemyPoolCheckedListBoxSelectedIndexChanged` (416) only refresh UI/generate button state.

## File outputs of the enemy/HP path

| Producer | Path(s) / PC offsets | Writes |
|---|---|---|
| 344 entry | `EtcPath/emleon00.esl` offset 1 | one byte `0` (record 0 byte+1), before master gate |
| 344 snake block | `Bio4Path` offset `0x2B5501` | bytes [0], [1] of `GetNextEnemyBytes(selected,R100)` when combo active and not emergency/VR/index 3 |
| 344 Don José | `Bio4Path` offsets `0x4DC112`, `0x4DC117`, `0x4DC11B`; `DataPath/r100/0000.MDT` | two bytes, conditional byte (`0` for EnemyID 0x21–0x40, else `0x13`), bytes [3],[4],[5],[6]; copies one of `Tools/MDT/r100_its`, `r100_she`, `r100_he` 0000.MDT (overwrite) |
| 344 early-spawn | `DataPath/r101/0000.AEV` | created directory + copy `Tools/AEV_Fixes/r101/0000.AEV` only if `earlyEnemySpawnsCheckBox` checked, doors off, not VR |
| 327 SetMerchants | `EtcPath/emleon00..07.esl` | fixed merchant bytes plus one row-329 enemy record in `emleon06.esl` at `0x5A0` (`spawnByte=1`, tag `(5,3)`, enemyId 24 `Merchant18`, sub 0, x=250,y=0,z=200,r=-12188) |
| 328 MoveAndRemoveEnemies | `EtcPath/emleon00..07.esl` | full fixed inventory in [campaign-enemies](pc-build-b-campaign-enemies.md): 81 zeroed records, 6 row-330 overwrites, 18 two-byte edits, six 10-byte safe-Bingo writes gated by `safeBingoRoomSpawnsCheckBox`, payload edits, 5 seek-only ops |
| 338 WriteEntriesForExtraEnemies | `EtcPath/emleon01.esl`, `emleon07.esl` | 5 cabin, 14 U3, 13 Saddler, 10 R324 records (32 bytes each) gated by four checkboxes; see [extra-enemies](pc-build-b-extra-enemies.md) |
| 344 main loop | `EtcPath/<room.EmFile>` (`emleon00..07`, `omake01..02` for R400–404) | record bytes +1..+7 (or KeepAnimation subsets), optional byte0=1 for 13 early-spawn prefixes, optional `Wire Trap` +8 (2 bytes `64 00`), `R10F` +11=0 and +26=4, name-driven +20 random rotation and/or +26 fixed values; logs |
| 339 RandomizeBosses | `EtcPath/emleon01.esl`, `emleon05.esl` | six fixed 7-byte writes at `0x501`, `0x1E01`, `0x1F01`, `0x1F41`+32i, `0x1181`, `0x1921` (existing boss detail page) |
| 346 RandomizeEnemyHealth | `Bio4Path`, `EtcPath/omake00.esl`, `EtcPath/emleon00..07.esl` | `Bio4Path` offset `0x0E7EE7` 2 bytes when `!skipBio4Exe` and gates; `omake00.esl` at `0x1BA8` and `0x1BC8` 2 bytes each; for each of 8 files, records 0..253 byte+8 2 bytes when kind recognized |
| 362 post-HP loop | `./../BIO4/Etc/emleon00..07.esl` | copies generated `YourESLFiles` copies over game path (8 iterations) |
| 362 / 410 log | `SeedlogTxtPath`; `RerolledEnemies.txt` on 410 | enemy/HP log lines and seed header |

Every `File.Open` in 327/328/338/344/346 uses `FileMode.Open` (`ldc.i4.3`); a missing file throws, no create. 344 room loop opens per room and has no catch; 328/338 have no exception handlers; 346 opens each file in a loop with no visible catch. The single explicit catch in 344 is around the non-Ganado add loop (`147F–14D0`) and only shows the "run out of enemies" message.

## Exhaustive saved-control disposition

### Master, composition, safety, boss and special-spawn controls

| Saved control (Default/Normal/Hard) | Direct consumer(s) | Disabled / default behavior | Effect and static branches | Unresolved |
|---|---|---|---|---|
| `randomizeEnemiesCheckBox` (1/1/1) | 362:142 gate; 344:02C master gate; 405 UI | 362 skips 344 and logs `Enemy randomization not activated.`; direct calls (410/461) still enter 344, which clears emleon00 offset 1 then returns. | Master enable for 341/342, choices, variance rewrites, room list, snake, 327/328/338, room loop and 339. | Reroll/VR unchecked behavior is static only; 362 still runs the post-HP ESL copy and later systems. |
| `enemyPoolCheckedListBox` (Default `111111111111101111111111101`, Normal `111111111111100111111111101`, Hard `111111111111111111111011111`) | getters 284–313 (see bit map below); 361/405/416 UI | 27 chars; Default disables Verdugo(13), Mendez1(25); Normal also HumanSaddler(14); Hard only Bass(21). Getter 299/302/314 always false regardless list. | Feeds 315/316/321/317/335/337/339/344 pools and branch conditions. | Bit positions vs UI labels not independently tested; Crow/Flying Novistador/U3 have no effective pool selection. |
| `enemyVarietyTrackBar` (3/3/6) | 335:7BE; 344:426, EF7, 1109, 1235, 1244, 125C; 417 UI | Default 3. `344:426`: when `earlyEnemySpawns` unchecked, `Value >= 5` sets `R101.EnemyVarianceLevel="Multiple"`, otherwise `"Mixed Ganados"`. | 335 R209 removes Mendez1/Verdugo/Wolf only when `Value > 2`; 344 mixed/Mercenaries adds non-Ganados until the pool reaches `Min(nonGanadoCount,Value)` (so added count = `max(0, Min(nonGanadoCount,Value) - initialGanadoCount)`), then trims a shuffled pool while count > Value; 344 cap `local41 = Min(filteredNonGanadoCount+1, Value)` when count <= `Maximum-1`, else `Value`. | `TrackBar.Maximum` and minimum not extracted from UI metadata; cap/error formulas use them symbolically. |
| `safeBingoRoomSpawnsCheckBox` (1/1/1) | 328:00B5,0407 only; 470 UI | Unchecked skips the six 10-byte coordinate/rotation writes at `00BF`/`0411`; all other fixed 328 writes still run when 344 master passes. | Checked writes tokens `0x04000260/255/257` to `emleon00` offsets `0x34C/0x36C/0x38C` and `emleon01` `0x144C/0x156C/0x158C` (records 26–28,162,171–172); no RNG in 328. | Coordinate geometry/runtime relocation and template room tags are static correlations only; [campaign-enemies](pc-build-b-campaign-enemies.md). |
| `safeLuisCabinCheckBox` (0/0/1) | 335:052E only | Disabled: R11C skips the **entire** R11C block (slot replacement, removals, singleton duplication). | Enabled R11C: if slot0 name exactly `Villager 16` → `GetSafeSelectedGanado(room,choices,rng)`; remove Gigante/Regenerator/IronMaiden; if exactly one remains append it again. | Hard-only default; runtime list effects not phone-verified. |
| `earlyEnemySpawnsCheckBox` (0/0/0) | 344:03C9,22D1; 358:00FF; 470 UI | Off: no AEV copy; R101 variance uses `enemyVariety >=5` threshold; record byte0 is not written by 344 at any room; door R101 template uses `NoMendezDoor`. | On: forces R101 variance `Mixed Ganados`; copies `Tools/AEV_Fixes/r101/0000.AEV` to `DataPath/r101/0000.AEV` if doors off and not VR; for processed records in 13 prefixes writes record byte0=`1` (list below); 358 copies the `NoMendezDoor_noCutscene` r101 door template when 358 runs. | Runtime "spawn immediately" timing not simulated; the 13-prefix byte0 meaning is static; 358 path copy uses cwd-relative strings. |
| `luisCabinExtraEnemiesCheckBox` (1/1/1) | 338:0017 only | Off: cabin branch skipped; 338 still opens/closes `emleon01.esl`. | On: five row-329 32-byte records in `emleon01` offsets `0x11A0–0x123F`, tag `(28,1)` (`R11C`), enemyId 42; no RNG. | Later 344 R11C loop can match tag `(28,1)` and overwrite bytes +1..+7; see overlap section. |
| `u3ExtraEnemiesCheckBox` (1/1/1) | 338:00CF; 344:08B4; 470 UI | Off: skips 14 U3 records in `emleon07` and does not add `R31B` to 344 room list. | On: writes 14 row-329 records `emleon07` `0x16E0–0x189F`, tag `(27,3)` (`R31B`), enemyId 42, 5 `Next(-16384,16383)` draws; adds `R31B` to room list. | Later R31B main loop can overwrite bytes +1..+7; U3 descriptor itself remains unreachable via pool getter 314 (`false`). |
| `saddlerBossExtraEnemiesCheckBox` (1/1/1) | 338:02BE; 344:08CD; 470 UI | Off: skips 13 Saddler records and does not add `R332` to room list. | On: writes 13 row-329 records `emleon07` `0x1900–0x1A9F`, tag `(50,3)` (`R332`), enemyId 42, 5 `Next(-16384,16383)` draws; adds `R332` to room list. | Later R332 loop can overwrite bytes +1..+7; Saddler_SW descriptor remains non-enemy in 344. |
| `betaRoomR324ExtraEnemiesCheckBox` (1/1/1) | 338:03A4; 344:0882; 470 UI | Off: skips 10 R324 records; 344 does not add R324. | 338 on: writes 10 row-331 records at `emleon07` `0x1E80–0x1FBF`, tag `(36,3)` (`R324`), fixed bytes `1C 07 0D 00 80 00 00`; no RNG. 344 adds R324 only if **also** `randomizeDoorsCheckBox` checked. | 338 gate lacks the doors check; with beta on/doors off, records are written but R324 is not in 344 room list. With both on, later loop can overwrite +1..+7. |
| `snakeReplacementComboBox` (1/1/2) | 344:0929,095B; 361 defaults; 470 UI | Block skipped entirely if index `3`, `isEmergencyRoll`, or `isVrGeneration` (no `Bio4Path` open/write). Switch default/index<0/>4 → `Snake` (`0A69`). | Active index: 0 = `GetAllSelectedEnemies(true,choices)` minus Snake; if nonempty `Next(0,count)` else `NoEnemy`; 1 = fixed `[Cow,Chicken,BearTrap,WireTrap]` with `Next(0,4)`; 2 = `GetSelectedBosses(false,choices,rng)` minus NovistadorA/B, nonempty `Next(0,count)` else `Snake`; 4 = `NoEnemy`. Writes bytes [0],[1] of 318 output to `Bio4Path` `0x2B5501`. | UI index labels not found in shipped `en_US.txt`; selected index 3 skips only block. |
| `donJoseReplacementComboBox` (0/0/2) | 344:1428,1670,16B6; 361 defaults; 470 UI | R100 cap: index 0 → cap 5, any other index → cap 4 (independent of write gates). Replacement skipped if room prefix != `R100`, index 3, emergency, or VR. | Active index 0 (and default index >=4): `local12[0]`; 1: `local12` + `GetSelectedBosses(false,...)` + one `MerchantE` singleton, draw `Next(0,count)`; 2: `GetSelectedBosses(false,...)` + `Saddler_SW`, draw `Next(0,count)`; 3: `room.DefaultEnemy` (unreachable because index3 skips earlier). Writes bytes 0,1 at `0x4DC112`, one byte at `0x4DC117`, bytes3–6 at `0x4DC11B`, then copies an r100 MDT variant. | Index labels absent; `0x4DC117` writes 0 for EnemyID 0x21–0x40 else 0x13; MDT selection uses returned bytes[0]/[1]. |
| `randomEnemyHealthCheckBox` (1/1/1) | 362:171 gate; 410 unconditional call; 461 VR gate; 398 UI | Off in 362/VR: no 346 call, no HP writes and no 346 RNG draws. Reroll 410 calls 346 regardless. | 346 reads ranges/progressive controls but does not read this checkbox itself. | Reroll behavior appears unconditional; no PC run to confirm intended. |
| `progressiveHpCheckBox` (1/1/1) | 346:0A6E only | Off: skips the three `Contains`/`ProgressiveHealthCheck` progression blocks; final 32767 cap still applies. | On: for files 02/03,04/05,06/07 and kinds except 0x31,0x32,0x38, multiplies base by `(1 + P*T)` with T=1/2/3; files 00/01 never progress. | Static formula; rounding uses double→ToUInt16 ties-to-even behavior of runtime. |
| `progressiveHpComboBox` (0/0/0) | 346:0006 only; 361/465 UI | Index 0 → P=0.5. | `P = 0.5 + 0.5*SelectedIndex`; no clamp; used only if progressive health checked. | UI option count/labels not extracted. |

#### Pool bit map (27 saved bits; getters 284–313)

| Bit | Getter row | Descriptor(s) / role |
|---:|---|---|
| 0 | 284 `IsRegularVillagerEnabled` | Villager12/16 condition, 317 villager branch |
| 1 | 285 `IsDrSalvadorEnabled` | Villager16, 317 chainsaw branch |
| 2 | 286 `IsZealotEnabled` | Zealot1C / 317 |
| 3 | 287 `IsGarradorEnabled` | 317 garrador branch |
| 4 | 289 `IsRegularIslandGanadoEnabled` | IslandGanado1E/1F |
| 5 | 290 `IsArmoredGanadoEnabled` | IslandGanado1F |
| 6 | 291 `IsJJEnabled` | IslandGanado1D / `ChosenJJOrSuperSalvador` |
| 7 | 292 `IsSuperSalvadorEnabled` | IslandGanado20 / same choice |
| 8 | 293 `IsArmaduraEnabled` | Armadura |
| 9 | 294 `IsWolfEnabled` | Wolf |
| 10 | 295 `IsRegeneratorEnabled` | Regenerator |
| 11 | 296 `IsIronMaidenEnabled` | IronMaiden |
| 12 | 297 `IsGiganteEnabled` | Gigante |
| 13 | 298 `IsVerdugoEnabled` | Verdugo |
| 14 | 300 `IsHumanSaddlerEnabled` | Saddler_SW |
| 15 | 301 `IsCowEnabled` | Cow |
| 16 | 303 `IsChickenEnabled` | Chicken |
| 17 | 304 `IsGroundRobotEnabled` | GroundRobot |
| 18 | 305 `IsParasiteEnabled` | GroundPlaga |
| 19 | 306 `IsKrauserMutatedEnabled` | KrauserMutated |
| 20 | 307 `IsKnifeKrauserEnabled` | KrauserKnife |
| 21 | 308 `IsBassEnabled` | Bass |
| 22 | 309 `IsBearTrapEnabled` | BearTrap |
| 23 | 310 `IsWireTrapEnabled` | WireTrap |
| 24 | 311 `IsDroneEnabled` | Drone |
| 25 | 312 `IsMendezEnabled` | Mendez1 |
| 26 | 313 `IsNPCSalazarEnabled` | NPCSalazar |

Additional getters not read from the list: 288 `IsZealotOrGarradorEnabled` = 286||287; 299 `IsFlyingNovistadorEnabled` returns false; 302 `IsCrowEnabled` returns false; 314 `IsU3Enabled` returns false. 321 never appends NovistadorB/Crow/U3 because of these fixed false getters; 335 R218/R216 only see them if a caller puts them in a list (none does via normal selection).

### Amount controls (`SetMaxEnemyAmount` 341, inside master gate)

All 18 controls write `Enemy.MaxAmount` via `ToInt16`. No amount control writes `Saddler_SW.MaxAmount`; U3 and NPCSalazar share the npcSalazar control; NovistadorA/B share saddler; Crow/Chicken share crowChicken.

| Control (D/N/H) | Descriptor(s) assigned (341 ldfld IL) |
|---|---|
| `dogAmountNumericUpDown` 5/5/6 | Wolf `0006` |
| `armaduraAmountNumericUpDown` 2/2/5 | Armadura `0020` |
| `regeneratorAmountNumericUpDown` 5/5/10 | Regenerator `003A` |
| `ironMaidenAmountNumericUpDown` 2/2/5 | IronMaiden `0054` |
| `giganteAmountNumericUpDown` 1/1/1 | Gigante `006E` |
| `verdugoAmountNumericUpDown` 1/1/1 | Verdugo `0088` |
| `mutatedKrauserAmountNumericUpDown` 1/1/1 | KrauserMutated `00A2` |
| `saddlerAmountNumericUpDown` 1/1/1 | NovistadorA `00BC`, NovistadorB `00D6` |
| `cowAmountNumericUpDown` 5/5/5 | Cow `00F0` |
| `crowChickenAmountNumericUpDown` 5/5/5 | Crow `010A`, Chicken `0124` |
| `groundRobotAmountNumericUpDown` 5/5/10 | GroundRobot `013E` |
| `spiderPlagaAmountNumericUpDown` 5/5/5 | GroundPlaga `0158` |
| `bearTrapAmountNumericUpDown` 5/5/5 | BearTrap `0172` |
| `wireTrapAmountNumericUpDown` 5/5/5 | WireTrap `018C` |
| `droneAmountNumericUpDown` 5/5/5 | Drone `01A6` |
| `mendezAmountNumericUpDown` 1/1/5 | Mendez1 `01C0` |
| `npcSalazarAmountNumericUpDown` 3/3/3 | U3 `01DA`, NPCSalazar `01F4` |
| `knifeKrauserAmountNumericUpDown` 1/1/1 | KrauserKnife `020E` |

`MaxAmount` is consumed by (a) 344 `TimesUsed >= MaxAmount` pool-index removal (local14 always 0, so removal always active; see 344), (b) 332 non-Ganado filter predicate 827 `MaxAmount > 6`, and (c) 334 fallback sets `room.DefaultEnemy.MaxAmount=255` only when default name fails `IsEnemyGanado`. Default `Enemy` constructor 801 sets `MaxAmount=255` and `EnemyChance=2`; 341/342 overwrite listed descriptors only when master gate is on.

### Chance controls (`SetEnemyChances` 342, inside master gate)

All 18 write `Enemy.EnemyChance`; the only read in the executable is `IsEnemyAllowedForCurrentRoomShuffle` 343 at 344:1203 (one draw per candidate, bound `dogSpawnChanceTrackBar.Maximum`, strict `EnemyChance > Next(0,Maximum)`). It is used only in the 344 Multiple/Bosses/null path while filtering selected non-Ganados; it does not affect Mixed Ganados, Single, Default, No enemy, Dead enemies, or 339 bosses directly.

| Control (D/N/H) | Descriptor(s) assigned (342 ldfld IL) |
|---|---|
| `dogSpawnChanceTrackBar` 5/5/5 | Wolf `0006`; also supplies the `Maximum` bound in 343 |
| `armaduraChanceTrackBar` 5/5/5 | Armadura `001B` |
| `regeneratorChanceTrackBar` 5/5/9 | Regenerator `0030` |
| `ironMaidenSpawnChanceTrackBar` 3/3/8 | IronMaiden `0045` |
| `giganteSpawnChanceTrackBar` 3/3/2 | Gigante `005A` |
| `verdugoSpawnChanceTrackBar` 2/2/2 | Verdugo `006F` |
| `mutatedKrauserSpawnChanceTrackBar` 3/3/6 | KrauserMutated `0084` |
| `saddlerSpawnChanceTrackBar` 5/5/5 | NovistadorA `0099`, NovistadorB `00AE`, Saddler_SW `01BF` |
| `cowSpawnChanceTrackBar` 7/7/7 | Cow `00C3` |
| `crowChickenSpawnChanceTrackBar` 5/5/5 | Crow `00D8`, Chicken `00ED` |
| `groundRobotSpawnChanceTrackBar` 5/5/6 | GroundRobot `0102` |
| `spiderPlagaSpawnChanceTrackBar` 5/5/6 | GroundPlaga `0117` |
| `bearTrapSpawnChanceTrackBar` 7/7/6 | BearTrap `012C` |
| `wireTrapSpawnChanceTrackBar` 3/3/3 | WireTrap `0141` |
| `droneSpawnChanceTrackBar` 5/5/5 | Drone `0156` |
| `mendezSpawnChanceTrackBar` 2/2/6 | Mendez1 `016B` |
| `npcSalazarSpawnChanceTrackBar` 5/5/7 | NPCSalazar `0180`, U3 `0195` |
| `knifeKrauserSpawnChanceTrackBar` 2/2/1 | KrauserKnife `01AA` |

### Ratio controls (317 `GetNextGanadoVariation` and related)

All eight are read in 317; 315 also reads `salvadorToVillagerRatioTrackBar` at `000F`; 344 reads `megasToMilitaryRatioTrackBar` `1142` and `jjToMilitaryRatioTrackBar` `1151`, computes `(megas > 14) || (jj > 14)` and immediately `pop`s the result (`1162`), so those two 344 reads have no effect. Full name dispatch and draw-order detail is in [enemy-controls](pc-build-b-enemy-controls.md); this table is the complete saved-control inventory.

| Control (D/N/H) | 317 read site(s) | Bound `Next(0, ...)` | Draw == 0 special | Default bound |
|---|---|---|---:|---:|
| `salvadorToVillagerRatioTrackBar` 12/12/16 | 05D3 | `21 - Value` | Villager `local9` branch (Villager12/13/17 skip draw) | 9 |
| `garradorToZealotRatioTrackBar` 8/8/13 | 068F | `21 - Value` | Cultists1B/1C garrador branch (and room `R320` suppresses it) | 13 |
| `shieldRatioTrackBar` 7/7/12 | 077B,08A8,09EC,0B0D,0C32 | `20 - Value` | add 128 to variation byte (plus `Next(0,4)` in 068A block) | 13 |
| `jjToMilitaryRatioTrackBar` 2/2/8 | 0918 | `21 - Value` | Military1D JJ branch (344:1151 read discarded) | 19 |
| `hammerManToMilitaryRatioTrackBar` 10/10/16 | 0A39 | `21 - Value` | Military1F only with Armored enabled | 11 |
| `megasToMilitaryRatioTrackBar` 8/8/15 | 0B5E | `21 - Value` | Military20 Super Salvador branch (344:1142 read discarded) | 13 |
| `helmetRatioTrackBar` 1/1/3 | 0CE4 | `22 - 2*Value` | common tail `local10[4]=2` | 20 |
| `plagaRatioTrackBar` 5/5/10 | 0D0A | `22 - 2*Value` | common tail `local10[5]+=16` | 12 |

No clamp/validation exists in 317; UI slider min/max ranges are not extracted here.

### HP controls (`RandomizeEnemyHealth` 346, `ProgressiveHealthCheck` 345)

`randomEnemyHealthCheckBox`, `progressiveHpCheckBox`, `progressiveHpComboBox` are detailed above. 346 reads 38 serialized `numericUpDown` controls, `humanSaddlerMinHpNumericUpDown`, `humanSaddlerMaxHpNumericUpDown`, and two non-serialized controls `numericUpDown41`/`numericUpDown42` (field rows 248/250; no heading in the 169-key control atlas/profile files — their runtime defaults are unresolved). `sw` is unused inside 346; `345 ProgressiveHealthCheck(byte01,byte02)` reads only byte+1 and returns false exactly for kinds `0x31`, `0x32`, `0x38`, true otherwise.

Kind/subtype dispatch (switch at `02B2`, 52 entries; default `0A3F` sets skip flag local8=1 → record write skipped):

| PC kind byte +1 (hex) | 346 IL target | Low/high inputs (low = Min of first pair, high = Max of second) |
|---|---:|---|
| 22 | 038C | `N14,N13` / `N14,N13` |
| 3C | 03D5 | `N12,N11` / `N12,N11` |
| 36 | 041E | `N10,N9` / `N10,N9` |
| 2B | 0467 | `N24,N23` / `N24,N23` |
| 2C | 04B0 | `N22,N21` / `N22,N21` |
| 39 | 04F9 | `N20,N19` / `N20,N19` |
| 2D subtype 00 | 0542 | `Smin,Smax` / `Smin,Smax` |
| 2D other subtypes | 0542 | `N41,N42` / `N41,N42` (non-serialized) |
| 23,26 | 05D7 | `N30,N29` / `N30,N29` |
| 38 | 0620 | `N28,N27` / `N28,N27` |
| 31 | 0669 | `N26,N25` / `N26,N25` |
| 2F | 06B2 | `N32,N31` / `N32,N31` |
| 32 | 06FB | `N34,N33` / `N34,N33` |
| 35 | 0744 | `N36,N35` / `N36,N35` |
| 12,13,15,16,17,44 | 078D | reads record byte+7: if 0x10/0x11 low=`Min(N3,N3)`, high=`Max(N3,N4)`; otherwise low=`Min(N1,N2)`, high=`Max(N1,N2)` |
| 11,14,1A,1B,1C | 083F | reads subtype byte+2: if 0A/0D low=`Min(N8,N7)`, high=`Max(N8,N7)`; else `Min(N37,N38)`/`Max(N37,N38)` |
| 1D,1E,1F,20 | 08EE | reads subtype byte+2: if 02 `N6,N5`; if 16 `N16,N15`; else `N39,N40` (min/max same pair) |
| 3F | 09E2 | reads `humanSaddlerMinHpNumericUpDown` four times → equal bounds, no draw |
| 34 | 0A28 | fixed `10..500` inclusive |
| 3A | 0A35 | fixed `10..15` inclusive |
| 18,19,21,24,25,27,28,29,2A,2E,30,33,37,3B,3D,3E,40,41,42,43 | 0A3F | skip record (no HP write) |

Control-value defaults (all profiles unless noted): N1=100, N2=2000, N3=250, N4=2500, N5=1500, N6=250, N7=2500, N8=250, N9=3000, N10=250, N11=2000, N12=250, N13=2500, N14=250, N15=2500, N16=250, N19=4000, N20=250, N21=4000, N22=250, N23=1000, N24=250, N25=8000, N26=4000, N27=3000, N28=1000, N29=1500, N30=250, N31=10, N32=10, N33=4000, N34=1000, N35=1000, N36=250, N37=100, N38=1000, N39=100, N40=1000, `humanSaddlerMin`=250, `humanSaddlerMax`=1250/1250/1500; N41/N42 not saved (defaults unresolved).

346 extra writes and loop details:
- `Bio4Path` write at `016E–018B`: gate is `numericUpDown31.Value != 1000` AND `numericUpDown30.Value != 1000` AND `skipBio4Exe == false`; opens `Bio4Path` (Open), low=`Min(N32,N31)`, high=`Max(N32,N31)`, draws `Next(low,high+1)` only if unequal, converts to ushort, seeks `0x0E7EE7`, writes 2 bytes, closes. (Note the gate checks N31/N30 while the range uses N32/N31.)
- `omake00.esl`: always opened (`0190–025A`) when 346 runs. Low=`Min(N20,N19)`, high=`Max(N20,N19)`, draw if unequal, `ToUInt16`, then `ToUInt16(Min(32767, value*3))`; writes the same 2 bytes at offsets `0x1BA8` and `0x1BC8`; closes.
- File loop (`0260–0BA1`): files `emleon00..07`; each opened with `FileMode.Open`; loop counter `< 254` at `0B7E–0B85`, offsets start 0 and add 32 → records 0..253 only; record 254 is never HP-written. Per record: seek offset+1, ReadByte→kind local2, ReadByte→subtype local3; switch selects bounds/skip; equal bounds no `Next`; unequal calls `Next(low,high+1)`; progressive gate at `0A6D–0B58` in this order: if checkbox on then `(files 02/03 and 345 true) → Min(32767, value + value*P)`; else `(04/05 and 345 true) → Min(32767, value + value*P*2)`; else `(06/07 and 345 true) → Min(32767, value + value*P*3)`; then unconditional `Min(32767,value)` at `0B4D–0B56`; converts to ushort and writes 2 bytes at offset+8. Files 00/01 skip all progression. Kind 31/32/38 skip progression even in files 02–07.
- No logging in 346; missing file throws.

### Cross-mode and adjacent saved controls affecting enemies/bosses

| Control (D/N/H) | Direct sites | Relationship / limit |
|---|---|---|
| `randomizeDoorsCheckBox` (1/1/1) | 335:0814; 344:03E5,0454,0481,088F; 327:006F; 358 via 360 gate; 362:274 | When off: 344 sets `R103.EnemyVarianceLevel="Single"` and `R229="No enemy"`; when on: sets `R20D="Multiple"`; `betaRoomR324` room-list add requires doors on; 335 R20D assigns Zealot19 slot0 only when doors off; 327 has a doors branch; R101 AEV copy requires doors off. |
| `enableSaddlerBossFightCheckBox` (0/0/0) | 358:02AE; 360:02AD; 448/449 UI | Only selects r112/r307 door templates inside Assignment Leon; does not affect 344 boss swaps or 339. |
| `assignmentLeonModeCheckBox` (1/1/1) | 253,260,358,360,448,449 | Room/template path mode and Ashley rules; not an enemy generator input. |
| `roomListCheckedListBox` (11101) | 363–368 getters; 358 calls | Optional room bits for r21d,r317,r31b,r320,r324; r328 getter 368 always false. Not 344's enemy room list. |
| `enemiesDropKeyItemsCheckBox` (1/1/1) | 253,262,362,437 UI | Enemy drop whitelist/item pipeline only; no 344/346 read. See [item pipeline](pc-build-b-item-pipeline.md) / [campaign items](pc-build-b-campaign-items.md). |
| `setPlagaCheckBox` (1/1/1), `plagaHealthTrackBox` (1/1/4) | 356 SetExtraOptions, 385 UI | PC executable patches for plaga HP, not 344/346; see [player options](pc-build-b-player-options.md). |
| `shieldResCheckBox`, `shieldResTrackBar`, `knifeDamageCheckBox`, `knifeDamageTrackBar`, `enableParryCheckBox` | 356/383/384 UI | PC player-combat patches; not enemy generator/HP loop; CE4 approximations noted in port map. |
| `setAshleyStartingHealthCheckBox`, `ashleyStartingHealthTrackBar`, `randomLeonHealthCheckBox`, `startingHealthComboBox` | 356/404/451 UI | Player health patches; not enemy HP loop. |
| `seedHashCheckBox`, `seedHashNumericBox` | 362:005A–00B1; 361/396/461 UI | Choose/seed `Random`; `GlobalLuck` draw occurs after seed construction before enemy gate. |
| `saveSettingsCheckBox`, `openLogCheckBox` | 362 | Profile/log side effects only. |
| `itemPesetaDropRatioTrackBar`, ammo/weapon drop controls | 255/258/283/etc | Item/drop systems, not enemy selection; see [regular items](pc-build-b-regular-items.md). |

358 `earlyEnemySpawnsCheckBox` door-template copy (`00FE–0146`): checked copies `DoorRandoPath/AllFiles/Extra/r101/NoMendezDoor_noCutscene/r101_015.txt` to literal `Tools/DoorRandomizerData/TwoDoorOneWayRooms/NeedKey/r101_015.txt`; unchecked copies `DoorRandoPath/AllFiles/Extra/r101/NoMendezDoor/r101_015.txt` to `DoorRandoPath/TwoDoorOneWayRooms/NeedKey/r101_015.txt` (overwrite true). Exact cwd/path resolution is unresolved; 358 itself is reached through 360 only when doors randomization is on.

## Critical helper paths

### Pool and boss helper methods (static summaries)

- **315 `GetSelectedGanados(choices)`**: fixed append order Villager12 (only if `salvadorToVillagerRatioTrackBar.Value == 0`), Villager16 (Dr Salvador), Zealot1C (Zealot OR Garrador), island Ganado (regular+armored picks `IslandGanado1F` if `GlobalLuck==0` else `1E`; regular only → 1E; armored only → 1F), then `ChosenJJOrSuperSalvador` only if it is not `NoEnemy` when JJ OR Super enabled. Uses 291/292/294 etc.
- **316 `GetSelectedGanados()`**: appends Villager12 (when regular enabled, no ratio read), Villager16, Zealot1C, IslandGanado1E, IslandGanado1F, IslandGanado1D, IslandGanado20 independently.
- **321 `GetSelectedNonGanados(choices)`** (parameter unused): fixed order Armadura, Wolf, Regenerator, IronMaiden, Gigante, Verdugo, Saddler_SW, KrauserMutated, NovistadorB only if 299 (always false), Cow, Chicken, GroundRobot, GroundPlaga, Bass, BearTrap, WireTrap, Drone, Mendez1, KrauserKnife, NPCSalazar, U3 only if 314 (always false). **322** always returns an empty list. **323** = 315 + AddRange 321 + optional 322 (currently no-op); **324** = 321 + 322.
- **319 `GetNonSafeEnemies()`**: 17 descriptors: NovistadorA, NovistadorB, Crow, Snake, GroundPlaga, Bass, Bat, BearTrap, WireTrap, Drone, Mendez1, KrauserKnife, NPCSalazar, U3, MerchantE, Luis, Ashley.
- **320 `GetRestrictedRooms()`**: returns 14 room prefixes (`R103,R106,R104,R109,R10A,R111,R113,R10F,R202,R211,R213,R229,R223,R21D`). 344 calls it at `0060` and immediately `pop`s the result at `0065`; no consumer/effect.
- **325 `GetSelectedBosses(returnGanadoIfNoneSelected, choices, rng)`**: starts from `[Armadura,Gigante,IronMaiden,KrauserMutated,Regenerator,Verdugo,Wolf]`, filters with lambda 830 `GetSelectedNonGanados(choices).Contains(enemy)` (so only pool-enabled non-Ganados survive), and if empty and flag true adds `GetSafeSelectedGanado(R11D,choices,rng)`. 344 calls it with flag false twice (snake index2, Don José); no draw inside 325 then.
- **332 `GetSafeSelectedEnemy(room,choices,rng)`**: if 316 count >0 → 334; else builds 321, `Where(lambda827 MaxAmount >6).ToList()`, if nonempty returns `First` (MethodSpec 0x68; existing control page), else `NoEnemy`.
- **333 `IsEnemyGanado(enemy)`**: Name length exactly 11 and first 8 chars in `{Villager,Cultists,Military}`.
- **334 `GetSafeSelectedGanado(room,choices,rng)`**: copy 315; if 321 count >0 remove IslandGanado1D and IslandGanado20; if remaining list nonempty draw `Next(0,count)` and return item; else if room.DefaultEnemy passes 333 return it unchanged; otherwise set `room.DefaultEnemy.MaxAmount=255` and return it.
- **336 `GetSafeBosses()`**: fixed list `Villager12,Villager16,Zealot1C,IslandGanado1D,IslandGanado1E,IslandGanado1F,IslandGanado20,Villager44,Wolf,Armadura,Regenerator,IronMaiden,Gigante,Verdugo,KrauserMutated,Chicken`.
- **343 `IsEnemyAllowedForCurrentRoomShuffle(enemy,rng)`**: always draws `rng.Next(0, dogSpawnChanceTrackBar.Maximum)` then returns `enemy.EnemyChance > draw`.

### 344: pre-loop choices, RNG, mutation and room list

**Group pre-selection (`006D–03C3`)**:

| Step / IL | Condition | Action / RNG |
|---|---|---|
| `006D–00D0` | JJ OR Super enabled | list `[IslandGanado1D if JJ, IslandGanado20 if Super]`; if count>0 draw `Next(0,count)`, store `ChosenJJOrSuperSalvador` |
| `00D5–0148` | Crow/Cow/Chicken enabled | list can contain at most Cow+Chicken (302 Crow always false); if count>0 and count>2 (unreachable in current executable with 302 false) draw `Next(0,count)` and `RemoveAt` chosen; otherwise no draw; store `ChosenCrowCowChickenGroup` (list may be empty) |
| `014D–01AD` | BearTrap/WireTrap | if count>1 draw `Next(0,count)` else index0 without draw; store `ChosenTrap` (never read anywhere) |
| `01B2–0212` | KrauserKnife/KrauserMutated | if >1 draw `Next(0,count)` else index0; store `ChosenKrauser` (never read) |
| `0217–0277` | Regenerator/IronMaiden | if >1 draw `Next(0,count)` else index0; store `ChosenRegenOrMaiden` |
| `027C–02DC` | Verdugo/Mendez1 | if >1 draw `Next(0,count)` else index0; store `ChosenVerdugoOrMendez` |
| `02E1–0359` | boss selection | local23: if Regen/Maiden list nonempty add `ChosenVerdugoOrMendez`; if Verdugo/Mendez list nonempty add `ChosenRegenOrMaiden`. **Unconditionally draw `Next(0,6)` at `031B`**; if local23 count>0: if result>0 && count>1 pick local23[1], else local23[0]; store `ChosenBoss`. If only one pair enabled, the added field is the other pair's default `NoEnemy`. |
| `035E–03B9` | GroundPlaga/Bass | if >1 draw `Next(0,count)` else index0; store `ChosenParasiteOrBass` (never read) |
| `03C3` | `LogExclusionChoices` | no RNG; if not VR and ChosenCrowCowChickenGroup nonempty, logs its `LogName` values joined `, `; logs banner otherwise. |

`EnemySelectionChoices` constructor 797 sets all single-value fields to `NoEnemy` and `ChosenCrowCowChickenGroup` to a new empty list. App-wide IL scan of property getters/setters: only 315 reads `ChosenJJOrSuperSalvador`; 340 reads the crow/cow/chicken group (logging); 344 reads/writes the two boss-pair fields internally; 358 reads `ChosenBoss`; setters are only in 344. `ChosenTrap`, `ChosenKrauser`, `ChosenParasiteOrBass` have no reader. Because 344 constructs a new local-17 object and its final `starg.s 4` only rebinds its own parameter slot, `ChosenBoss` never reaches 362's local-6 object passed to 360/358; under the traced normal path 358's `get_ChosenBoss` sees the constructor default `NoEnemy`.

**Variance/early/door rewrites (`03C8–050A`)**:
- `earlyEnemySpawnsCheckBox` checked: `R101.EnemyVarianceLevel = "Mixed Ganados"`; if doors off AND `isVrGeneration` false, create `DataPath/r101` and copy `Tools/AEV_Fixes/r101/0000.AEV` to `DataPath/r101/0000.AEV`.
- `earlyEnemySpawnsCheckBox` unchecked: `enemyVarietyTrackBar.Value >= 5` → `R101="Multiple"`, else `R101="Mixed Ganados"` (default value 3 → Mixed).
- Doors checkbox off → `R103="Single"`, `R229="No enemy"`; doors checkbox on → `R20D="Multiple"`. (These overwrite constructor defaults in memory for the process.)
- After those, `04A3–050A` replaces `Zealot1C.SubTypes` with a new one-element `List<int>`: element `0` = `7` if `GlobalLuck == 0`, else `9` (built with `new List<int>(1)`, `SetCount`, `AsSpan`, `stind.i4`, `stfld SubTypes`). This affects every later 317/318/default-path use of Zealot1C in the process.

**Room list local 25 (`050A–0917`)**: exactly 80 base rooms in order:
`R100,R101,R103,R106,R104,R107,R105,R108,R109,R10A,R11B,R11A,R10C,R10E,R118,R117,R111,R113,R11C,R11D,R10F,R200,R202,R207,R203,R201,R208,R205,R204_B,R209,R20A,R20B_A,R20C_A,R20F,R206,R20D,R20E,R20C_B,R20B_B,R222,R211,R212,R216,R213,R214,R217,R218,R229,R223,R21D,R225,R21A,R21B,R226,R227,R228,R300,R301,R303,R304,R305,R306,R308,R30B,R30C,R30E,R309,R30A,R310,R311,R30D,R30F,R316,R31D,R31C,R320,R321,R326,R327,R330`.
Then: if `betaRoomR324ExtraEnemiesCheckBox` AND `randomizeDoorsCheckBox`, add `R324`; **always** add `R328`; if `u3ExtraEnemiesCheckBox` add `R31B`; if `saddlerBossExtraEnemiesCheckBox` add `R332`; then addRange `[R400,R402,R403,R404]` unconditionally. Minimum list 85 rooms (80+R328+4 mercenaries), maximum 88 with all three optional additions. Rooms absent from base (`R102,R119,R11E,R11F,R224`) are not randomized by the main loop; `R119/R11E/R11F/R224` are handled by 339.

**Surrounding call order**:
- Snake block (`0928–0AC8`) as table above; switch at 0969 has 5 targets in order `0x987,0x9D1,0xA17,0xA69,0xA72` (indices 0–4); out-of-range/negative falls through `0982` to `0A69` (Snake), and index 3 also targets `0A69` but is skipped by the earlier guard. At `0A79–0AC2` it calls 318(selected, `R100`), writes bytes 0,1 to `Bio4Path` offset `0x2B5501`.
- `SetMerchants(327)` at `0ACE`: writes fixed merchant bytes and one row-329 record to `emleon06.esl` at `0x5A0` as described in output table; uses no RNG.
- `MoveAndRemoveEnemies(328)` at `0AD4`, then `WriteEntriesForExtraEnemies(338)` at `0ADB` with 344's `rndInst`; both run unconditionally inside the master gate (328's own writes depend only on safeBingo; 338's four checkbox gates). Their detailed write tables are in [campaign enemies](pc-build-b-campaign-enemies.md) and [extra enemies](pc-build-b-extra-enemies.md).
- Pool setup (`0AE1–0B2A`): if 315(choices) count is zero, local0 = one-element list `[DeadEnemy]` (constructed via `List<Enemy>` count1), else local0 = 315(choices) (315 is called twice in the nonzero path, no RNG). local1 = 321(choices).

### 344: per-room pool construction, filtering, caps and errors

For each room local40 in local25, the file `EtcPath + room.EmFile` is opened (`FileMode.Open`). `local6` modified-record counter, `local2` byte offset, `local63` record index, `local14` = 0 are reset. `local14` is never written again in 344 (grep of fresh trace: `stloc.s 14` only at `0CC4`), so the `local14 == 0` cap-removal condition at `228A` is always true.

Variance switch (`0CC6–0E52`) accepts exact strings; null or unknown string falls to the default Multiple-style block at `1141`:

| `EnemyVarianceLevel` (len) | IL path | Initial pool `local12` / what happens |
|---|---|---|
| `No enemy` (8) | `0DE4–0DF4` → `1531` | `[NoEnemy]`; no 1518 duplicate; no 1078 shuffle/trim; proceeds through 335/record loop |
| `Dead enemies` (12) | `0DF5–0E01` → `1531` | `[DeadEnemy]`; same |
| `Default` (7) | `0E06–0E14` → `1531` | `[room.DefaultEnemy]`; same |
| `Single` (6) | `0E19–0E33` → `1531` | `[local0[rng.Next(0,local0.Count)]]` (1 draw); same |
| `Bosses` (6) | `1141` path | Multiple-style block; after adding pool if variance exactly `"Bosses"` call 337 BossFilter at `14F7`; empty → `[DeadEnemy]`; then 1518 duplicate if count==1 |
| `Multiple` (8) | `1141` path | Multiple-style block; no BossFilter; empty → `[DeadEnemy]`; 1518 duplicate if count==1 |
| null/other | `0D08`/`0EE` default → `1141` | Same as Multiple (no BossFilter) |
| `Mercenaries` (11) | `0E38`; non-VR → `0E52`; VR → `0E52` | 0E52 Ganado pool + non-Ganado add + fallback + 1078 shuffle/trim |
| `Mixed Ganados` (13) | `0E38`; non-VR → `0F88`; VR → `0E52` | non-VR 0F88 Ganado-only pool + fallback + R101 removal + 1078 shuffle/trim; VR 0E52 path |

Multiple/Bosses/unknown path (`1141–14DA`):
1. Reads `megasToMilitaryRatioTrackBar` and `jjToMilitaryRatioTrackBar` and discards comparison `(megas>14)||(jj>14)` (`1142–1162`); no RNG.
2. `local12.Add(local0[rng.Next(0,local0.Count)])` (`1168–1178`): one Ganado draw.
3. If local1 (selected non-Ganados) is empty → `local44=0`. Else if chosen Ganado is `IslandGanado1D` or `IslandGanado20`: read 316 count; if <=2 set local44=1; if >2 call `Next(0,2)` at `11BA` and discard result, still set local44=1. Else local44=1. (`11D5` branches to 14DC if local44=0.)
4. If local44=1: local56 = `GetSelectedNonGanados(choices).ToList()`; for each candidate call 343 (one `Next(0,dogSpawnChance.Maximum)` per candidate) and remove if false. Cap `local41`: if filtered count <= `enemyVarietyTrackBar.Maximum-1` → `Min(count+1, Value)` else `Value` (`1234–126B`). Room caps apply: R100 5 if `donJoseReplacementComboBox.SelectedIndex==0` else 4; R103 2; R203/R209/R21D 3; R113/R109/R108/R10C/R111/R221/R216 4; R31B/R332 5 (switch at `12C0`/`12F2`, all other prefixes no cap).
5. `147A–14DA`: loop local60=1..local41 draws `Next(0,local56.Count)`, adds `local56[idx]` to local12, removes index. If local56 is exhausted before local41 iterations, `get_Item(0)` throws; catch at `14AA–14D0` shows `Error: run out of enemies to add to room {prefix}. Try selecting more enemies from the enemy pool, or set the max. enemy variety to a lower number.` and then continues the loop (modal behavior is static; no PC run). This error is reachable whenever the cap exceeds the number of available filtered non-Ganados (e.g. count+1 <= Value).
6. If variance == `Bosses`: `BossFilter(337)(room, local12, choices, rng)` at `14F7`. If local12 count <1 → `[DeadEnemy]`. Then at `1518–152C` if count ==1 append the same entry again (duplicate reference) for every 1141-path variance (including Multiple/Bosses).
7. `1531–1550`: set `TimesUsed=0` on every `Enemy` in local12.
8. `1562–156A`: call `EnemyFilterB(335)(room, ref local12, choices, rng)`.
9. `156F–15DB`: if `isEmergencyRoll`: for each of the 17 `GetNonSafeEnemies()` entries present in local12, replace local12 with `local12.Where(x => x.Name != entry.Name).ToList()` (lambda 832 compares Name; no RNG).
10. `15DC–1603`: if local12 count <2 AND variance == `Multiple`, append local12[0]. **If local12 count is 0, `get_Item(0)` throws here for a Multiple room; for any other variance 1608 also immediately indexes `local12[0].Name` and throws.** 335 has no universal empty-list repair; a filter that empties the pool is an unhandled exception edge.
11. `1608–1643`: if local12[0] name is `Military 1D` or `Military 20`, `local11.Remove(24)` (local11 is the protected-kind list; this unprotects kind 24 for this room only). Then `local42 = local12.Distinct().ToList()` at `1644`.
12. `1652–18A9`: R100 Don José block as table above; then MDT copy based on returned bytes.

`0E52` (VR all Mixed/Mercenaries; non-VR Mercenaries): if regular villager OR Dr Salvador → add Villager16; if Zealot OR Garrador → add Zealot1C; if JJ AND VR → add IslandGanado1D; if Super Salvador → add IslandGanado20; if variance `Mixed Ganados` AND regular island enabled → add IslandGanado1F. local47=321; local48=`Min(local47.Count, Variety)`; loop `local49=local12.Count .. local48-1` draws `Next(0,local47.Count)`, adds item, removes from local47. Then if local12 empty: if local0 count>0 draw `local0[Next(0,local0.Count)]` else add NoEnemy. Then 1078.

`0F88` (non-VR Mixed Ganados): add Villager16 if regular OR Salvador; Zealot1C if Zealot OR Garrador; if regular island enabled then add IslandGanado1F if armored && `GlobalLuck==0` else IslandGanado1E (if armored false), else no island entry. If empty: local0 draw fallback or NoEnemy. If room prefix `R101` and count>2: draw `Next(0,count)`, `RemoveAt` chosen (`105F–1073`). Then 1078.

`1078–113C` (only 0E52 and 0F88 paths): if local12 count>0, save `local50=local12.ToList()`, clear local12, build index list 0..N-1, then N times draw `Next(0,local51.Count)`, append local50[idx], remove idx (a permutation shuffle). Then `10FF–113A`: local43=count; local55=Variety; while local55 < local43: draw `Next(0,local12.Count)` and `RemoveAt`; so final pool size is `Min(count,Value)` and each removal is a draw. Then 1531.

### 344: record loop

For each room, after setup, the loop runs `local63=0..254` (`2758`, `<255`) with `local2=local63*32`. Per record:
1. Seek `local2+24`, ReadByte → local9 (Byte24); ReadByte → local10 (Byte25); seek `local2+1`, ReadByte → local8 (byte+1).
2. Skip (`274D`) if Byte24 != room.Byte24 OR Byte25 != room.Byte25 OR `local11.Contains(local8)`. `local11` is a 12-value protected kind list built per room (capacity 12): `{0,15,24,43,44,47,49,50,56,57,59,61}`; for room prefix `R11B`, it additionally appends `39` at `0C55`. (Raw values; known descriptor-ID coincidences: 0=NoEnemy/Custom, 24=Merchant18/0x18, 43=Gigante/0x2B, 44=Verdugo/0x2C, 50=U3/0x32, 57=Krauser/0x39, 39=Bass/0x27; other values 47,49,56,59,61,15 are raw IDs without a matching descriptor declaration.) As noted, R100/R20C paths can remove 24 from this list at `163A` before the loop.
3. If variance == `Mixed Ganados`: draw `Next(0,local12.Count)` at `1940`, store index, jump to `2236` (no redraw). Otherwise exact 4-char prefix dispatch at `195A–198A` selects a room block; all other rooms/prefixes/names go to `2211`.

Per-room record selection table. Byte offsets are `local2` values (record = offset/32); `pool` = local12 count. `draw0`=`Next(0,pool)`, `draw1`=`Next(1,pool)`, `double0`=draw0 then if result==0 draw0 again, `forced0`=index 0 without draw, `redraw` (default `2211`)=draw0 then if result>0 draw0 again. All then jump to `2236`.

| Room prefix (branch IL) | Selected offset/index conditions | Action; other offsets |
|---|---|---|
| `R100` (`1B52–1BE8`) | offsets `{288,320,352,384,416,448,480,512,544,928,1024,1056}` (hex `0x120,0x140,0x160,0x180,0x1A0,0x1C0,0x1E0,0x200,0x220,0x3A0,0x400,0x420`) | draw0; others forced0 |
| `R101` (`1BED–1CE0`) | `{832,864,896,960,992,1920,1952,1984,2016,2048,2080,2112,2144,2176,2208,2240}` (`0x340,0x360,0x380,0x3C0,0x3E0,0x780,0x7A0,0x7C0,0x7E0,0x800,0x820,0x840,0x860,0x880,0x8A0,0x8C0`) | draw0; others forced0 |
| `R104` (`1CE5–1D92`) | `{7680,7712,7776,7808,7840,7872,7904,7936,7968,8000,8032,8128}` (`0x1E00,0x1E20,0x1E60,0x1E80,0x1EA0,0x1EC0,0x1EE0,0x1F00,0x1F20,0x1F40,0x1F60,0x1FC0`) | double0; others forced0 |
| `R10C` (`1D9A–1DBD`) | record index `local63` in `{2,3,4}` | forced0; all other records draw0 |
| `R11C` (`1DC1–1DEA`) | `local2` between `6432` and `6688` inclusive (`0x1920–0x1A20`) | forced0; others draw0 |
| `R11D` (`1DEE–1E7C`) | `{7072,7136,7168,7200,7232,7264,7296,7328,7392,7424,7840}` (`0x1BA0,0x1BE0,0x1C00,0x1C20,0x1C40,0x1C60,0x1C80,0x1CA0,0x1CE0,0x1D00,0x1EA0`) | draw0; others forced0 |
| `R118` (`1E81–1EB3`) | offsets `{3936,4160}` (`0xF60,0x1040`) | if pool>1 draw1 else forced0; others forced0 |
| `R208` (`1EB8–1F94`) | `{0,32,64,96,128,160,192,224,256,736,768,5440,5472,5504,5536,5568}` (`0x0,0x20,0x40,0x60,0x80,0xA0,0xC0,0xE0,0x100,0x2E0,0x300,0x1540,0x1560,0x1580,0x15A0,0x15C0`) | draw0; others forced0 |
| `R205` (`1F9C–1FE3`) | `{2752,2784,3456,3488,3584}` (`0xAC0,0xAE0,0xD80,0xDA0,0xE00`) | draw0; others forced0 |
| `R209` (`1FEB–200B`) | offset `4000` (`0xFA0`) | forced0 for 4000; all other records draw0 |
| `R20B` (`2010–2059`) | `{96,128,160,192}` (`0x60,0x80,0xA0,0xC0`) | draw1 (no count guard; if pool==1 runtime edge); others forced0 |
| `R20C` (`205E–20A0`) | `{6496,6528,6720,6816}` (`0x1960,0x1980,0x1A40,0x1AA0`) | draw1; others forced0 |
| `R20F` (`20A5–2109`) | `{7136,7168,7200,7232,7520,7552}` (`0x1BE0,0x1C00,0x1C20,0x1C40,0x1D60,0x1D80`); offset `7040` explicitly forced0 | draw0 for set; all others including 7040 forced0 |
| `R217` (`210E–2140`) | `{7008,7040}` (`0x1B60,0x1B80`); 7072 explicitly forced0 | draw0 for set; others forced0 |
| `R218` (`2145–2180`) | `{0,32,64,96}` | draw0; others forced0 |
| `R223` (`2185–21D1`) | `{6720,6752,6944,7008,7168,7200}` (`0x1A40,0x1A60,0x1B20,0x1B60,0x1C00,0x1C20`) | draw0; others forced0 |
| `R316` (`21D6–2208`) | `{0,32,64,160,384}` (`0x0,0x20,0x40,0xA0,0x180`) | draw0; others forced0 |
| default (`2211–2234`) | all prefixes/records not above | redraw: draw0 then if result>0 draw0 again |

4. At `2236–22C9`: if pool count <=0 use `room.DefaultEnemy` without incrementing TimesUsed; else selected=pool[local4], increment selected.TimesUsed; if `selected.TimesUsed >= selected.MaxAmount` AND `local14 == 0` remove chosen index, and if variance == `Multiple` and remaining count ==1 append remaining entry again. The current row still calls 318 with the selected descriptor saved before removal.
5. `22C9`: `GetNextEnemyBytes(318)(this, rndInst, selected, room)` → 7-byte (or 13-byte for Cultists1B/1C fallback) result; callers consume at most indices 0..6. `GetNextEnemyBytes` dispatch/variation rules and 317 pools are in [enemy-controls](pc-build-b-enemy-controls.md) and [enemy-generation](pc-build-b-enemy-generation.md).
6. `22D0–242F`: if `earlyEnemySpawnsCheckBox` checked, build 13-string list `[R101,R208,R20B,R217,R226,R306,R304,R305,R306,R30B,R30C,R30E,R311]` (R306 duplicated), test `room.Name.Substring(0,4)` with List.Contains; if present seek local2 and `WriteByte(1)` (record byte0). If unchecked, skip; byte0 is not cleared by 344.
7. `2431–24E1`: seek local2+1. If local2 == `3136` (`0xC40`, record 98) call `Thread.Sleep(1)` (`243E–2447`); otherwise skip. Then write 318 result:
   - If `room.KeepAnimation` AND `local0.Contains(selected)` AND selected != `DeadEnemy`: if room prefix `R206`, write bytes [0..1] at +1,+2, seek to +5, write bytes [4..6] (`Write(bytes,4,3)`); else write bytes [0..1] at +1,+2, seek to +4, write bytes [3..6] (`Write(bytes,3,4)`). The skipped output bytes leave record bytes +3/+4 (R206) or +3 (other) untouched.
   - Else write `Write(bytes,0,7)` at +1..+7.
8. `24E6–251D`: if `selected.Name == WireTrap.Name`, seek +8 and write first 2 bytes of FieldRVA payload at field token `0x0400023B` (`64 00` at file offset `0x9D9E68`) → record bytes +8=0x64,+9=0x00.
9. `251F–2565`: else if room prefix `R10F` (not executed when selected is WireTrap because of the `251D` branch), seek +11 write byte `0`; seek +26 write byte `4` (`0x1A` opcode = ldc.i4.4).
10. `2565–2742` name dispatch on `selected.Name` (length-3, length 8..11 switch, length-19 char12): exact matches produce:
    - `Cow` (len3), `Armadura` (len8), `Wire Trap` (len9), `Iron Maiden`/`Regenerator` (len11 first char I/R): seek +20, draw `Next(-16384,16383)`, `BitConverter.GetBytes(short)`, write 2 bytes at +20.
    - `Novistador (Normal)` (len19 char12 N): seek +26 write byte `26` (`0x1A`).
    - `Novistador (Flying)` (len19 char12 F): seek +26 write byte `40` (`0x28`).
    - All other names (default `26C8–2742`): build one-element `List<string>{"R20C"}` and test `List<string>.Contains(room.Name.Substring(0,4))`; if `local0.Contains(selected)` AND room prefix is not `R20C`, seek +20, draw `Next(-16384,16383)`, write 2 bytes at +20. Otherwise no rotation write. (Special names above take precedence over this default test.)
11. `2747–2756`: increment modified-record counter local6; `274D` skipped records jump here; then local2 +=32 and local63++. After loop, log unique local42 entries with TimesUsed>0, adjust log stream by -3 and write `.`, close room file, write ` ({count})`, flush. Then next room.

Failure/logging details: `File.Open(FileMode.Open)` missing room file throws out of 344 (no catch around room loop); `get_Item`/`set_Item` on an empty pool can throw at `15F9` (Multiple 0/1 duplication), `1608` (any variance, `local12[0].Name`), or 335 R202's indexed set. Because `local12[0]` is indexed after 335, an empty 335 result is not repaired before 344 dereferences it. The 14AA catch covers only the non-Ganado add loop and shows a message box; 344 has try/finally around enumerator disposal (`15CC`, `280D`) but no catch for IO/list errors. Log output includes `"Enemy randomizer log:"`, optional snake line, `"Extra enemies for boss fights:"` when room prefix `R31B` (at `0C7E–0C86`), per-room `-{room.Name}: `, and final names/count; `SeedlogTxtPath` is opened by 362.

### 335 EnemyFilterB (verified against primary IL)

Signature `(room, ref List<Enemy>, choices, rnd)`. Exact room dispatch at `0255–049A`; filters are in-place removes except R216/R218 snapshots/intersections; no empty repair. Shared tail `09B6–0A61`: if room prefix is in 20-room list `[R100,R101,R104,R107,R109,R111,R11C,R208,R20C,R216,R218,R21A,R226,R306,R308,R30C,R30E,R327,R330,R332]` skip Regen/Iron removal; otherwise if `GetAllSelectedNonGanados(choices).Count >3` remove Regenerator and IronMaiden. Then if pool contains Mendez1 AND (Regenerator OR IronMaiden) AND pool.Count>3: draw `Next(0,2)`; 0 removes Regenerator+IronMaiden, nonzero removes Mendez1. Only RNG sites in 335: `R100` `Next(0,50)` and tail `Next(0,2)`.

Room branches confirmed (some older wording clarified):
- `R100` `0499`: draw `Next(0,50)`; if nonzero remove KrauserKnife/KrauserMutated/Gigante; always remove Verdugo/Mendez1/Saddler_SW.
- `R320` `09B6`: no branch mutation.
- `R330` `0982`: remove KrauserKnife/KrauserMutated/Verdugo/Saddler_SW.
- `R11C` `052D`: whole block gated by `safeLuisCabinCheckBox`; when on: if slot0 name `Villager 16` replace with 334; remove Gigante/Regenerator/IronMaiden; if count==1 append slot0 again.
- `R31C` `0959`: remove KrauserKnife/KrauserMutated/U3.
- `R101` `05B0`: conditional >2 Ganados && slot0 `Military 1D` → replace slot0 with 334 (removals below are unconditional); remove KrauserKnife/KrauserMutated/Verdugo/Gigante/Mendez1/Regenerator/IronMaiden/GroundPlaga.
- `R111,R103,R113,R203,R213,R105,R205,R106,R109,R229,R21D,R30A` `0682`: conditional >2 Ganados && variance `Multiple` → slot0=334; remove NovistadorA/NovistadorB/GroundPlaga/U3/Mendez1.
- `R211` `0835`: conditional pool.Count>1 && variance `Multiple` → slot0=334; remove NovistadorA/NovistadorB/GroundPlaga.
- `R223,R104` `070C`: same slot0 condition (variance Multiple) → 334; remove NovistadorA/NovistadorB/GroundPlaga/U3/Verdugo.
- `R216` `088F`: intersect pool with `GetSafeBosses()` (snapshot copy local0 loop); does not remove Chicken.
- `R306` `092E`: remove NPCSalazar.
- `R209` `07BD`: if `enemyVarietyTrackBar.Value >2` remove Mendez1/Verdugo/Wolf; regardless, if count==1 append same entry.
- `R30D,R107` `06FA`: remove Gigante.
- `R20D` `0813`: if doors checkbox off set slot0=`Zealot19`; doors on skip.
- `R202` `0784`: if pool.Count<=1 && variance `Multiple` set slot0=334 (does not repair empty; indexed set).
- `R218` `08D7`: intersect with `GetSafeBosses()`, then remove Chicken.
- `R31B` `093D`: remove Verdugo/U3.

### 337 BossFilter and 339 RandomizeBosses

337 signature `(room, List<Enemy> candidates, choices, rnd)`; it snapshots candidates into local0 and removes rejected entries from the caller's list. Prefix switch at `003D`: `R119` keeps selected Ganados (via 315) + KrauserMutated/Regenerator/IronMaiden; `R11E` keeps selected Ganados + KrauserMutated/Saddler_SW; `R216` intersects with `GetSafeBosses()` then removes Cow/Chicken/Crow; `R309,R11F,R221,R218` intersect with `GetSafeBosses()`; `R224` keeps only `Zealot1C,IslandGanado20,U3,KrauserKnife,KrauserMutated`; other prefixes untouched. At `03A1` common tail adds room.DefaultEnemy if empty. At `0389–039C` only when the R224 filtered list is empty, it calls 334 `GetSafeSelectedGanado(room,choices,rnd)` and adds its return (this can consume 334's RNG if its Ganado pool is nonempty); then common tail may still add default. 337 itself has no direct `Next` call elsewhere.

339 signature `(rndInst, sw, allGanadoList, nonGanadoEnemyList, currentSeedChoices)`; **args 3 and 4 are never read**; it re-fetches lists from 323/315. It prints route labels, opens `EtcPath/emleon01.esl` for R119, R11E, R11F (closes at `01F0`), opens `EtcPath/emleon05.esl` for R221, closes at `0285`, opens it again for R224, closes at `0346`. Static writes/arguments:
- R119 `002C–008E`: `GetAllSelectedEnemies(false? includeNonGanadosB=0, choices)`, `BossFilter(R119)`, draw `Next(0,count)`, get item; `GetNextEnemyBytes(selected, R119)`; seek `0x501`; write 7 bytes.
- R11E `0093–0100`: same with `BossFilter(R11E)`, draw, `GetNextEnemyBytes(selected, R119)` (room argument is `R119`, not R11E), seek `0x1E01`, write 7 bytes.
- R11F first `0105–0174`: `BossFilter(R11F)`, draw, `GetNextEnemyBytes(selected,R11F)`, seek `0x1F01`, write 7 bytes.
- R11F second `0179–01E0`: seek `0x1F41`; if list count>1 remove first selected; draw `Next(0,list.Count)` (called even when count==1 after removal? yes `Next(0,count)`), log; loop i=0..1: call `GetNextEnemyBytes(selected, R11E)` each iteration (room arg `R11E`), seek `0x1F41 + i*32`, write 7 bytes (`Write(bytes,0,7)`). Thus 318 is called twice and may consume variation RNG twice.
- R221 `01F6–0274`: after opening emleon05, seek `0x1181`; clear list; `GetAllSelectedEnemies(0,choices)` AddRange; `BossFilter(R221)`; draw; `GetNextEnemyBytes(selected,R221)`; write 7 bytes at current position `0x1181` (no second seek); log; close.
- R224 `028B–0341`: after opening emleon05, seek `0x1921`; clear list; AddRange `GetSelectedGanados(choices)` (315); if `IsKrauserMutatedEnabled` add KrauserMutated; if `IsKnifeKrauserEnabled` add KrauserKnife; if list empty add Gigante; draw `Next(0,count)`; `GetNextEnemyBytes(selected,R224)`; write 7 bytes; log; close. It does **not** call BossFilter; with all disabled it falls back to Gigante (not 337's safe-Ganado fallback).
No `GetNextEnemyBytes` length >6 consumed; fixed 7-byte writes.

### 346/345 health: exact branch and failure notes

Covered in HP control table above. Additional verified details: `ProgressiveHealthCheck` (345, 16 IL bytes) signature `(byte01,byte02)` but only reads byte01; `slow`/`sw` arg of 346 unused. 346 does not read `randomEnemyHealthCheckBox`; caller gates. 346 has no logging (`sw` unused). If `skipBio4Exe` true, only the first `Bio4Path` write is skipped; `omake00.esl` and all eight `emleon` file writes still run. 346 opens `omake00.esl` and all eight `emleon` files with `FileMode.Open`; missing files throw. The 254-record loop leaves record 254 untouched in every file; the HP write overwrites record bytes +8/+9 after 344's +1..+7 writes, so for recognized kinds 344's coordinate/variation region (+1..+7) and HP region (+8/+9) are separate. Files 00/01 never receive progressive scaling; files 02/03/04/05/06/07 scale only when `ProgressiveHealthCheck` passes (kind not 0x31/0x32/0x38) and checkbox on. Final 32767 clamp is `Min(32767, ...)` before `Convert.ToUInt16`.

### Scripted/extra spawn paths and static overlaps

- **328** (full trace in [campaign enemies](pc-build-b-campaign-enemies.md)): called at 344 `0AD4` before the room loop and before 338; no RNG; one gate `safeBingoRoomSpawnsCheckBox`; writes across all eight `emleon00..07`; 328 zero-filled records write tag `(0,0)`, which matches no room tag (all rooms have Byte24/25 nonzero) so 344's per-record tag filter skips them; however 328's nonzero records with tags matching rooms (e.g. row-330 overwrites at emleon00 records 6–8 tag `(0,1)` = `R100`; emleon03 records 203/204/210 tag `(12,2)` = `R20C_A`) remain in the loop range and can have bytes +1..+7 replaced by 344's selection (and +20/+26 by name rules). `emleon03` record offsets 6496/6528/6720 are in `R20C` draw1 set; `emleon00` offsets 192/224/256 in `R100` are forced0. Thus 328's final files are not simply its own writes; full 344 simulation is required.
- **338** (full trace in [extra enemies](pc-build-b-extra-enemies.md)): called at 344 `0ADB` after 328 and before the room loop; four checkboxes, fixed writes described in output table. All four written tag pairs match actual room tags (`R11C=(28,1)`, `R31B=(27,3)`, `R332=(50,3)`, `R324=(36,3)`), and all record offsets are within the 255-record loop (cabin 141–145; U3 183–196; Saddler 200–212; R324 244–253); kinds 42/28 are not in local11's protected list. Therefore when the corresponding room is in the room list (R11C always; R31B only if u3 checkbox; R332 only if saddler checkbox; R324 only if beta **and** doors), 344's record loop reads those records and can overwrite bytes +1..+7 (and name-driven +20/+26); `spawnByte=1` at byte0 is untouched by 344 (none of these prefixes is in the early-spawn 13-list). When a room is not in the list (e.g. beta on/doors off R324), its 338 records survive 344. This is a static intersection, not a final-file simulation.
- **327 row-329 merchant enemy**: called at 344 `0ACE`; writes one full 32-byte record to `emleon06` at `0x5A0` (record 45, tag `(5,3)` = `R305`, enemyId 24 Merchant18, subId 0, x=250,y=0,z=200,r=-12188, byte0=1, bytes8=0xD0,9=7,26=0x1A). R305 is in the base room list; kind 24 is in local11 protected list, so the row is normally skipped by 344 unless the room's 163A `Remove(24)` branch removes 24 from the protected list (requiring local12[0].Name `Military 1D`/`Military 20`).
- **328/338 missing file behavior**: both open with `FileMode.Open`, so absent files throw out of 344 (no catch).

## RNG call inventory (enemy/HP path)

This is an IL-call inventory, not a claim about .NET `Random` internal state when bounds collapse (e.g. `Next(0,1)` is still invoked by IL at some paths). All calls share the `Random` object local1 created in 362 (or the unseeded Random in 410, etc.), except where noted.

1. 362 `00D5`: `Next(0,2)` → `GlobalLuck` always, even enemy off.
2. 344 group setup: 315/316 no RNG; 00C0 `Next(0,count)` for JJ/Super if enabled; 0134 `Next(0,count)` for Crow/Cow/Chicken only if count>2 (currently unreachable due 302 false); 019B trap if count>1; 0200 krauser if count>1; 0265 regen/maiden if count>1; 02CA verdugo/mendez if count>1; **031B `Next(0,6)` always**; 03A7 parasite/bass if count>1.
3. 344 snake (if not skipped): index0 `Next(0,count)` if list nonempty; index1 `Next(0,4)`; index2 `Next(0,count)` if list nonempty after removing NovistadorA/B; then 318 may consume variation draws; index3/4/skip no snake-list draw.
4. 344 room setup: 0E24 Single `Next(0,local0.Count)`; 0E52 fallback `Next(0,local0.Count)` at 0F63 when pool empty and local0 nonempty; 0F88 fallback `Next(0,local0.Count)` at 101E when pool empty and local0 nonempty; 1068 R101 removal `Next(0,count)` when count>2; 1078 shuffle N calls `Next(0,remaining)` at 10C8; trim loop calls `Next(0,currentCount)` at 1120 while count > variety; 0E52 non-Ganado add loop calls `Next(0,local47.Count)` at 0F17 for each added non-Ganado.
5. 344 Multiple/Bosses path: 11BA `Next(0,2)` discarded when chosen JJ/Super && 316 count>2; 1203 343 loop calls one `Next(0,dogSpawnChance.Maximum)` per candidate; 1488 add loop `Next(0,local56.Count)` per local41 iteration (including failing iterations before catch); 15F9 duplication no RNG; 335 R100 `Next(0,50)` and tail `Next(0,2)` conditional as above; 334 calls from 335/337 can draw `Next(0,count)` if their 315 list nonempty (and callers 332/337 fallback).
6. 344 Don José active: if index1/2 draw `Next(0,local62.Count)` once; 318 calls may draw.
7. 344 record loop: per matching non-protected record, 318 calls 317 only when `EnemyID` is 0x11–0x20 or 0x40–0x45; those calls consume the ratio/subtype/variant draws described in [enemy-controls](pc-build-b-enemy-controls.md). Selection draw per room table (0, 1 or 2 `Next` calls; R118/R20B/R20C use `Next(1,count)` when applicable); if selected name is one of five special names or generic Ganado outside R20C → `Next(-16384,16383)` once for +20; `Novistador Normal/Flying` no extra draw; other names/IDs (including NoEnemy ID 0) use 318's non-317 paths, which may still draw for `Merchant (enemy)`, `Gondola Mix`, or specified IDs.
8. 339: each route draws `Next(0,filteredCount)` (R119,R11E,R11F first, R221,R224, R11F second after list change); 337 R224 fallback 334 may draw; each 318 call may draw; R11F second loop invokes 318 twice.
9. 346 (only if called): Bio4Path optional draw `Next(low,high+1)` if unequal; omake00 draw if unequal; file loop draws `Next(low,high+1)` for every recognized record with unequal bounds over 8×254 records; progression has no RNG.
10. 362/410 seed draws as above; 410 reroll uses unseeded Random and invokes 344/346 with emergency=true/skipBio4Exe=true; 461 VR does not share 362's stream.

## Failure, disabled and default behavior summary

- Master off: 362 skips 344 entirely and logs; 344 direct calls clear `emleon00` offset 1 then return; no 341/342/choice/room/328/338/339 writes.
- 344 file open failure: throws before master gate if `EtcPath/emleon00.esl` missing; room file missing throws inside loop; no catch.
- 328/338/346 missing files: throw; 328/338/346 have no exception handlers in the traced IL.
- 335 empty filter result can cause unhandled get_Item exceptions at 344 `15F9` (Multiple) or `1608` (any variance); 335 has no universal empty-list repair.
- Add-loop error at 147F–14D0 is caught, shows a modal message string and continues; it is reachable when local41 exceeds available filtered non-Ganados.
- Snake/Don José/emergency/VR gates are explicit; index 3 skips snake/Don José even when combo value is 3; emergency suppresses snake/Don José and filters unsafe descriptors; VR suppresses snake/Don José, AEV copy, LogExclusionChoices list print, and takes 0E52 Mixed/Merc path.
- `enemyPoolCheckedListBox` empty and all amounts/chances zero etc. lead to fallbacks as documented (local0=[DeadEnemy] when no Ganados; 334 default MaxAmount=255; 339 R224 Gigante fallback; 339 boss default via 337).
- `EnemySelectionChoices` `ChosenBoss` is not propagated from 344 to 358 under the traced 362 path (static data-flow); `ChosenTrap`/`ChosenKrauser`/`ChosenParasiteOrBass` have no readers.
- `numericUpDown41`/`42` are not saved in profiles; their defaults are unresolved and only affect kind `2D` non-zero subtypes in 346.

## PC static evidence versus runtime, G4BE08 and observed seeds

- **What is proven statically**: IL branch structure, saved-control direct references, metadata parameter/field names, FieldRVA bytes for the listed payloads, fixed file offsets, and the shipped profile literals. The executable SHA-256 was verified before fresh row decodes.
- **What is not proven**: runtime execution of .NET `Random` stream consumption at degenerate bounds; actual PC ESL parser/spawn/trigger behavior; `EtcPath`/`Bio4Path`/`DataPath`/`MainItemRandomizerPath` filesystem resolution and case behavior; whether the generated PC files actually alter live encounters; PC final bytes after sequential 327→328→338→344→339→346 passes; final `enemy` selection counts when multiple overwrites intersect; modal MessageBox behavior.
- **No PC seed observation**: `Seedlogs/` is empty; no Build B seed run or observed output file is available. Every draw-order claim is instruction-predicted, not observed.
- **G4BE08 incompatibility**: PC ESL records (32-byte grid, bytes +1/+2 kinds/subtypes, +12/+14/+16 x/y/z, +20 r, +24/25 room tags, +26 extra byte) are not GameCube event/ITA/AEV data. PC enemy IDs, room tags, fixed offsets, MDT/AEV copies and 254-record loop lengths do not establish GameCube modules, spawn triggers, animation/parts budgets, Ashley segments, timing, or safe Bingo geometry. The [GameCube item crosswalk](pc-build-b-gc-item-crosswalk.md) and [return crosswalk](pc-build-b-gc-return-crosswalk.md) cover selected static identifiers only; no PC randomizer seed is compatible with the CE4 `G4BE08` generator, and offline IL checks do not prove phone playability.
- **Module constraints**: no GameCube module/model/parts/family budget check exists in the traced PC enemy methods; the only family test is 333's 11-char `Villager`/`Cultists`/`Military` prefix, and descriptor ByteArray bytes are opaque PC bytes. Any CE4 mapping must add its own G4BE08 guards.

## Unresolved gaps (explicit, not claimed complete)

1. **Runtime/observed**: no Build B execution, seed capture, observed Seedlog or output-file comparison. All selection/RNG/error behavior above is static; deferred modal/MessageBox effects and exception propagation to WinForms are unverified.
2. **Final file bytes**: the exact final content after 327/328/338/344/339/346 and 362's post-HP copy is not simulated; overlapping tags/protected-list `Remove(24)` effects and name-driven +20/+26 writes require a full emulator or PC run, especially for the 328/338 record overlaps documented above.
3. **Path identity**: `EtcPath`, `Bio4Path`, `DataPath`, `MainItemRandomizerPath`, `OriginalEslData`, `YourESLFiles`, `DoorRandoPath` and the 362 copy loop's source/destination are not resolved beyond the literal constants; whether `omake01/02.esl` are present at a user's EtcPath and whether the 362 copy overwrites the same files 344/346 wrote is unresolved.
4. **Concrete settings without serialized keys/UI bounds**: `numericUpDown41`/`numericUpDown42` default values (not in any profile/control atlas heading); `enemyVarietyTrackBar.Maximum`/minimum; combo labels/ranges for snake/Don José; TrackBar slider min/max values for ratio controls. UI `InitializeComponent` (470) was not decoded here.
5. **Non-IL/data semantics**: PC record byte meanings (byte0 spawnByte, byte8/9 0xD0/7, byte26 0x1A, byte27–31 zero, x/y/z/r units, rotation randomness); actual ESL runtime parser/spawn timing; whether `R324`/`R31B`/`R332` extra records are intended to be re-randomized by the room loop; whether `Remove(24)` unprotection and R100/R101 forced offsets are intentional; `ChosenBoss` non-propagation and `ChosenTrap`/`ChosenKrauser`/`ChosenParasiteOrBass` dead fields; `GetRestrictedRooms` discarded result; `GetSelectedNonGanadosB` empty list; dead `starg.s 4`.
6. **GC mapping**: no G4BE08 enemy IDs, modules, spawn triggers, timers, event flags, safe-Bingo coordinates, boss scripts, U3/Saddler/Ashley cutscenes or module budgets; no proof any PC room offset corresponds to a GC room/row. Phone playability and full-game solvability are unverified.
7. **Cross-mode**: door/item/merchant/weapon RNG and file interactions after 344/346 are only listed by phase order; full RNG stream parity across all later generators (Inventory/Merchant/Weapons/Doors/Items) was not recomputed from a seed.

## Reproduction and verification notes

- Fingerprinted executable: `Rnd_April_11_B/RE4_PC_Randomizer/RE4RND_v2.exe` SHA-256 verified `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc`.
- Existing saved traces used: `fresh-344.il`, `b-344-decoded.txt`, `b-audit-final.il`, `fresh-328.il`, `b-enemy-328-338.il`, `b-enemy-writers.il`, `b-enemy-329-331-338.regen.il`, `b-filter335.il`, `b-boss-337.il`, `b-boss-339.il`, `fresh-339.il`, `b-generate-362.annotated.txt`, `b-hp.il`, `b-enemy-caps-chances.il`, `b-safe-selection.il`, `b-assignment-358.il`, `b-vr-entry.il`, `b-emvariant-ctors.il`, `b-ganado-variation-317.il`.
- Fresh explicit-row scratch decodes made from workspace root with `python3 .harness/analysis/build_b_reference.py ROW...` (nonzero rows only; hash asserted by reader): `worker-319-343.il` (rows 343,345,319,320,322,324,325), `worker-321-410.il` (321,340,410,247,251), `worker-enemy-lambdas.il` (797,828,830,832), `worker-827-831.il` (827,829,831), `worker-setmerchants.il` (327,326). Pre-existing `$HARNESS_SCRATCH` traces were used first.
- This page was validated for relative Markdown links, UTF-8 with LF endings and trailing final newline, and consistency with the linked topic pages. Spot-checks against fresh IL covered the 344 variance switch, group pre-selection, Zealot1C rewrite, per-room selection blocks, special +20/+26/+8 writes, 346 extra writes/bounds/SkipBio4Exe, 337/339 room arguments and writes, and 358 early-spawn/ChosenBoss paths.

## Related pages

- [Port map and evidence boundary](pc-build-b-port-map.md)
- [Settings and executable index](pc-build-b-settings-index.md)
- [Control-to-code atlas](pc-build-b-control-sites.md)
- [Application call-sites atlas](pc-build-b-call-sites.md)
- [Room, shop and weapon constructor data](pc-build-b-constructor-data.md)
- [Enemy controls and GetNextGanadoVariation 317](pc-build-b-enemy-controls.md)
- [Selected Ganados, enemy bytes and spawn/replacement](pc-build-b-enemy-generation.md)
- [Campaign layout MoveAndRemoveEnemies 328](pc-build-b-campaign-enemies.md)
- [Extra scripted and extra enemy writers 338/329–331](pc-build-b-extra-enemies.md)
- [Enemy HP dispatch and progression](pc-build-b-enemy-hp.md)
- [Player, shield, Plaga and stack options](pc-build-b-player-options.md)
- [Conditional key groups](pc-build-b-conditional-keys.md)
- [Regular loot and quantities](pc-build-b-regular-items.md)
- [Campaign non-key item path](pc-build-b-campaign-items.md)
- [Non-key item and enemy-drop pipeline](pc-build-b-item-pipeline.md)
- [Campaign doors and merchant path](pc-build-b-campaign-doors-merchant.md)
- [USA GameCube item/door crosswalk](pc-build-b-gc-item-crosswalk.md)
- [USA GameCube return crosswalk](pc-build-b-gc-return-crosswalk.md)
