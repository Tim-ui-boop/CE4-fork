# Build B: complete campaign items, keys and enemy drops — authoritative navigation and evidence reference

> Current CE4 status: [Unified Campaign Generation](unified-campaign.md). Build B findings below are reference evidence.

Scope: normal campaign item, key and enemy-drop behavior of the April 11 Build B PC randomizer (`Rnd_April_11_B/RE4_PC_Randomizer/RE4RND_v2.exe`, SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc`). VR and PC/Windows execution setup are outside this page. No PC seed run, phone run, disc write, APK build, install, commit or push was performed for this page.

This page is the index and reconciliation layer for the item/key/drop slice. It does not replace the detailed pages it links; it records exact static IL evidence, adds findings missing or ambiguous in existing pages, and marks every remaining gap. All statements are **instruction-predicted** from the fingerprinted executable plus shipped profiles/templates/data. No PC runtime output was observed (`Seedlogs/` has no captured baseline); bundled `Tools/ItemRandomizerData` files illustrate formats only. PC ITA line numbers, PC ESL byte offsets and PC executable offsets are **not** GameCube item slots, save flags, room offsets or G4BE08 data.

## 1. Navigation and evidence basis

| Page | Role in this slice |
|---|---|
| [port map](pc-build-b-port-map.md) | Whole Build B index, executable layout, reproduction rules, feature crosswalk. |
| [settings index](pc-build-b-settings-index.md) | All 169 saved controls, Default/Normal/Hard values, 310 named entry points and method rows. |
| [control sites](pc-build-b-control-sites.md) | Direct IL field references for every saved control. |
| [call sites](pc-build-b-call-sites.md) | Direct application call/construction sites (not an execution trace). |
| [item pipeline](pc-build-b-item-pipeline.md) | 253 (`OriginalEnemyItaEntries` construction), 254, 257, 261, 262, 263, 266–268, 273–283, 362/437/438, 193/471, 775; partial orchestration slice. |
| [campaign items](pc-build-b-campaign-items.md) | 255/256/258 full bodies, pools, starting/sold-weapon bonus ammo, ticket/amount/aura branches, placement failure, dead duplicate branch, lambda 812, `IsMagnum`. |
| [regular items](pc-build-b-regular-items.md) | Short ticket/amount summary and overlap observation. |
| [conditional keys](pc-build-b-conditional-keys.md) | 259/260/269/270/271/272/282 key groups, filters, `KeyUsedAtRoom`, doors-ON/OFF target lists and exclusions. |
| [route keys](pc-build-b-route-keys.md) | Path-segment model, 269/270 selection, exhaustion and path helper behavior. |
| [item data](pc-build-b-item-data.md) | All 130 `Item` descriptors, IDs, PC prices/offsets, 22 `KeyUsedAtRoom` entries. |
| [ITA room data](pc-build-b-ita-room-data.md) | 253 constructor regular/key positions for all 107 room objects (112 constructor variants). |
| [ITA parser](pc-build-b-ita-parser.md) | 209–230 and 227: `ItemOptions.txt`, `Exclusions.txt`, strict/normal ESL scan, template-based ITA block insertion and repack batch/copy path. |
| [USA GC crosswalk](pc-build-b-gc-item-crosswalk.md) | Selected static PC↔USA GameCube item/door identity matches only; no runtime or reachability proof. |
| [merchant weapon audit](pc-build-b-merchant-weapon-audit.md) | 350→349, 352→353, hidden `upgradePriceComboBox`; PC executable payloads. |
| [merchant prices](pc-build-b-merchant-prices.md) | 350 price writers and stock gates. |
| [starting case](pc-build-b-starting-case.md) | 352/351 case, weapon pools, second-slot chance, companion items and RNG sites. |
| [firepower](pc-build-b-firepower.md), [capacity](pc-build-b-capacity.md) | 347 upgrade formulas and writer boundaries. |
| [campaign doors/merchant](pc-build-b-campaign-doors-merchant.md), [door selection](pc-build-b-door-selection.md), [secondary paths](pc-build-b-secondary-paths.md), [enemy generation](pc-build-b-enemy-generation.md), [campaign enemies](pc-build-b-campaign-enemies.md) | Door/enemy stages that run before/after items and affect RNG, route segments or non-item files. |

Evidence used directly for this page:

- Fingerprinted image hash verified with `sha256sum` before any decode.
- Saved traces in `$HARNESS_SCRATCH`: `b-253.annotated.txt`, `b-258.annotated.txt`, `b-255-256.il`, `b-lambda812.il`, `b-771.il`, `b-items-complete.il`, `b-items-258.il`, `b-item-deep.il`, `b-item-pipeline.il`, `b-item-pipeline.annotated.txt`, `b-keys-260-270.il`, `b-260-audit-view.il`, `m260-annotated.txt`, `b-final-269.il`, `b-final-270.il`, `b-key-router-view.il`, `b-key-cctor-view.il`, `b-key-lambdas-view.il`, `b-ita-parser-197-230.il`, `b-ita-parser-209-230.annotated.txt`, `b-775-826.il`, `b-parse-lambdas.il`, `b-lambdas-823-825.il`, `b-audit-final.il`, `b-final-348.il`, `b-final-350.il`, `b-final-352.il`, `b-merchant-complete.il`, `b-inv352.annotated.txt`, `b-generate-362.annotated.txt`, `b-item-checkbox-handlers.il`, `b-260.il`, `b-260-audit-view.il`.
- New explicit-row decodes made only for this page (no zero-argument atlas run): `python3 .harness/analysis/build_b_reference.py` with explicit rows `62 255 256 257 263 264 265 266 267 268 269 270 271 272 276 277 278 279 280 281 282 283 350`; annotated views in `$HARNESS_SCRATCH/ann-269.txt`, `ann-270.txt`, `ann-350.txt`, `ann-352.txt`, `ann-356.txt`, `ann-360.txt`, `ann-362.txt`, `ann-347.txt`, `ann-282.txt`, `ann-router.txt`, `ann-helpers.txt`.
- Shipped profile values (`Profiles/PC/{Default,Normal,Hard}`), `Tools/ItemRandomizerData/{ItemOptions.txt,Exclusions.txt,ItaTemplate.txt}` and shipped sample entries. `Seedlogs/` is empty.

### 1.1 Corrections and additions this page contributes to existing item pages

These do not edit any other page; they are the reconciled authority for this slice:

1. **253 is not a fixed 107-room table without variants.** The 112 constructor calls in [ITA room data](pc-build-b-ita-room-data.md) collapse into 106 always-present room objects plus `r40e` only when `assignmentLeonModeCheckBox.Checked == true` (`253:5169–517A`, local 102 added at 5176–517A). Five rooms have two mutually exclusive constructor variants: `r20e` selected by `randomizeDoorsCheckBox.Checked` (`253:21B6–2255`) and `r216`, `r221`, `r228`, `r31b` selected by `enemiesDropKeyItemsCheckBox.Checked` (`253:25B6`, `2B90`, `3492`, `43BE`). Exact variants and max-line effects are in §6.1.
2. **Four of the 29 `OriginalEnemyItaEntries` entries are conditional.** `r216`, `r221`, `r228` and `r31b` are added only on the `enemiesDropKeyItemsCheckBox == false` branch (`253:2759`, `2CC5`, `36C5`, `461E`). The other 25 entries are unconditional. Therefore the dictionary has **45 positions across 29 rooms when off** and **36 positions across 25 rooms when on**. The ON branches instead splice those same positions into the room regular constructor list (and change `LastRegularItaEntry`). See §6.2/§6.3.
3. **`ItaRoom.KeyItemEntries` is not used for key placement and is not the key-item catalog.** The only method accesses besides constructors are `260:161B–1635`: after the yellow-herb calls and before the manual jewel calls, 260 does `room.ItaEntriesList.AddRange(room.KeyItemEntries); room.KeyItemEntries.Clear()` for every room (`ldarg.3`), provided 260 runs at all (`randomizeKeyItemsCheckBox || randomizeDoorsCheckBox`, `262:034D–036D`). Thus the 23 key-slot positions (doors off) or 21 (doors on) become ordinary candidate positions **after** all key-group placements, available to sold-weapon placement (269), later merges and 258 regular placement. If 260 is skipped, they stay in `KeyItemEntries` and are never consumed.
4. **270 assigns a special aura.** `270:0236–025C` sets aura `2` by default; if the ITA line at `room.ItaTextDump[entryLine - 34]` (header of the 47-line template block, index calculation `entry - 33 - 1`) contains `New ITA entry` and the key item is not the static `YellowHerb` instance, aura becomes `7`. There is no bounds guard on the header index. This is separate from 257/258 regular-item aura.
5. **270 retries after an occupied-place refusal.** On `SafelyPlaceItem == false`, it logs, `RemoveAt(selectedEntryIndex)` and loops with a fresh room and entry draw; success sets the placed flag and exits. The exact empty-room/empty-list branches differ from a simple "abort on exhaustion" description (§5.4).
6. **263 manual jewels do not update occupancy or `ItaEntriesList`.** `r31c` has constructor key positions `[83,130]`, transferred to the candidate list at `260:161B`; 263 then writes a jewel directly at line `83` without marking it occupied or removing it (`260:1695`, `263:0277–02E3`). The predicted outcomes are in §5.6. The `r20e` line-36 conditional jewel (`260:16E4–1727`) checks `Contains(36)`, which is false in the normal 253/260 state because `r20e` has no line 36 in its regular or key lists; treat it as unreachable without external list mutation.
7. **`350` populates `soldWeaponList` in a way that duplicates `StartingWeapon2`.** `350:033A–0341` replaces `soldWeaponList` with a new empty list only inside the stock-randomization branch (`019B` true → not `07CC`). `StartingWeapon1` is added with a `Contains` check in both `A_R104`/`B_R102` first-slot branches; `StartingWeapon2` is added with `Add` and no `Contains` in both slot-1 branches (`0596–059B`, `0640–0645`). With stock randomization on and both shelves processed, two copies of `StartingWeapon2` enter the list, changing 258's sold-weapon ammo entries. Generic first-slot weapon picks are added once with dedup; helper picks (`GetNextGrenadeOrHealingItem`) are logged but not added. With stock randomization off, the list stays the empty list built by 362 and no 350 stock/349 work runs.
8. **`283` and `349` disagree on two item names differently.** 283 (`UpdateAmmoDrops`) compares `Hand Cannon` but `HandCannonI.Name` is `Handcannon (Balanced)`, so Hand Cannon adds no ammo in 258; 283 does compare `Riot Gun` and matches `RiotGunI.Name` (`Riot Gun`), unlike 349 which compares `Riot gun` and fails. `HandCannonI` also misses 349's `Hand Cannon` match. See §8.3.
9. **`randomizeItemsCheckBox` has a direct write outside 262.** `356:007D–0099` writes byte `1` at PC executable offset `8462862` (`0x81220E`) when the box is checked. That numeric address equals the PriceOffset recorded for `DirtyPearlPendant` in [item data](pc-build-b-item-data.md); its game meaning and whether the collision is intentional remain unresolved.
10. **`PantherPiece` is never passed to any placement method.** All 130 item descriptors are referenced somewhere except that `PantherPiece` (`0x040003BE`) appears only in 772 `.cctor`; the r31c piece group at `260:1358–138A` passes a two-element collection `[SerpentPiece, EaglePiece]`, not Panther. This is a static gap/quirk, not proof the retail PC run repairs it.
11. **Static duplicate/overlap accounting.** Across all eight combinations of doors/enemiesDrop/assignment settings, the union of 253 regular+key positions, 261 unconditional additions and applicable 254 `OriginalEnemyItaEntries` contains **no duplicate line number** in any room (see §6.4). Duplicates can only enter from 278/279 parsed external files, direct malformed calls, or stale/partial files; 254 deduplicates against its current snapshot, 278/279 do not.
12. **Method 62 is a door AEV repack, not the item ITA repack.** 62 is called only by 360 at `0341` inside the door pipeline and invokes `RE4UHD_AEV_Tool.exe -p` over `ShuffledRooms`; the item repack is 227 (`ITA_Repack.bat` / `RE4UHD_ITA_Tool.exe -p`). Details are in §7.3. `62` is accessible in the embedded IL and was decoded for this page; its external tool and process behavior are still untraced.

## 2. End-to-end order, calls and RNG position

### 2.1 `GenerateSeedButtonClick` (362) order before the item stage

All rows are direct IL order from `362` (saved trace `b-generate-362.annotated.txt` and `ann-362.txt`):

| IL range | Action | Gate / item consequence |
|---|---|---|
| `001E–0030` | `CheckIfQingshengDLLFilesFound`; return if missing | early abort before all randomization |
| `0031–0059` | Disable generate button, show progress | UI only |
| `005A–00AB` | Seed number: `seedHashCheckBox.Checked` true → `seedHashNumericBox.Value` `ToInt32` (no draw); false → `Delay(50)`, `Wait()`, new `Random()`, `Next(10000000,100000000)`, write control; then `new Random(seed)` into local 1 | automatic-mode seed draw is on a separate unseeded generator; manual mode no draw |
| `00B2–00D2` | `CreateDirectory(SeedlogFolderPath)`; `saveSettingsCheckBox` may call `CheckForValidFileNameAndSave` | no item effect |
| `00D3–00DA` | `GlobalLuck = local1.Next(0,2)` | **one shared-generator draw always**, before enemy/item checks |
| `00DF–00F7` | `local2 = HandgunI`, `local3 = ShotgunI`, `local4 = AttacheCaseS`, `local5 = new List<Item>()`, `local6 = new EnemySelectionChoices()` | defaults for 352 and initial list ref for 350/262 |
| `00F9–013C` | Open/append seed log; `RestoreFiles(...)` | **called unconditionally** before enemy/item stages |
| `0141–016B` | If `randomizeEnemiesCheckBox.Checked`, call `RandomizeEnemies` (344); else log not activated | consumes shared RNG if enabled; see enemy pages |
| `0170–0187` | If `randomEnemyHealthCheckBox.Checked`, call `RandomizeEnemyHealth` (346) | shared RNG if enabled |
| `0187–0220` | Loop 8 iterations writing `emleon0*` files (`ldc.i4.s 25`, not `Random.Next`) | no RNG in this loop (362 has only `0094` and `00D5` Next sites) |
| `024A–0256` | `RandomizeInventory` (352) with `(rndInst, sw, &local2, &local3, &local4)`; store `local2`→`StartingWeapon1`, `local3`→`StartingWeapon2` | 352 always called even if `randomInventoryCheckBox` off; writes out params only inside its box branch, so default HandgunI/ShotgunI survive when off |
| `0265` | `RandomizeMerchant` (350) with `(this, rndInst, sw, StartingWeapon1, StartingWeapon2, local4, &local5)` | 350 resets `local5` to new empty list only when `randomizeMerchantStockCheckBox` on; always called |
| `026E` | `RandomizeWeaponUpgrades` (347) | always called; internal firepower/capacity gates |
| `0273–02DF` | If `randomizeDoorsCheckBox.Checked`, call `MainDoorRandomizer` (360) in try/catch; restore cwd | when on, consumes **two shared RNG draws** at 360 and runs door shuffle (and 62); when off skips both |
| `02F6` | `SetExtraOptions` (356) | no shared RNG; fixed PC bytes and, if `randomizeItemsCheckBox`, byte `1` at `0x81220E` |
| `031C–0327` | Read `randomizeItemsCheckBox.Checked`; false → `03B1` log `Item randomization not activated.` and skip 262 | item gate |
| `0352–0366` | Create empty `List<Item>` for `keyItems` arg; call `MainItemRandomizer` (262) with `(this, rndInst, new List<Item>(), local5, enemiesDropKeyItemsCheckBox.Checked)` | try/catch `036D–038C` logs `Item randomization failed: ...` and closes form |
| `03B1–03BF` | Items-off log branch | no 262/224/227/260/261/269/270/278/279/254/258 |
| `040B–04A2` | Success message if `GenerationSuccessful`; optional log open (`openLogCheckBox` chooses `KeyItemLogPath` if items checkbox on else `SeedlogTxtPath` at `0460–047D`) | UI/log only |
| `04D4` | `Close()` on form | normal GUI one generation per form; static state is not cleared for a second in-process call |

### 2.2 `MainItemRandomizer` (262) phase table

Detailed offsets are in [item pipeline §1](pc-build-b-item-pipeline.md); exact order:

| Step / IL range | Action | Gates and side effects |
|---|---|---|
| `0000–0112` | Open `FullItemLogPath`; delete `FinalItaOutputPath/*.ITA` (top directory), `FinalItaOutputPath/r???_???` dirs recursively, all dirs under `MainParserOutputsPath` and `SecondaryParserOutputsPath`, files under `SecondaryItemNumberOffsetsPath` and `MainItemNumberOffsetsPath` | does **not** delete `DefinitiveItaDumpPath`, `EnemyKeyItemEntriesPath`, `EnemyRegularItemEntriesPath` or `StrictEslOutputs`; stale files there can survive a partial run |
| `0114–0146` | `CopyFolder(OriginalItaPath, MainParserOutputsPath)` and same for secondary; save cwd; `SetCurrentDirectory(MainItemRandomizerPath)`; `ItaParser.Start` (224); restore cwd | parser runs before 253; cwd restore is not in a finally |
| `014B–0183` | Probe `MainParserOutputs/r100_030/r100_030.txt` and `r332_025/r332_025.txt`; missing shows error and calls `Close` but has no early `ret` | static flow continues into logging; probe is not proof 224 completed |
| `0188–01BA` | Write item log banner | no RNG |
| `01BF–0241` | `DoorRandoContext.set_IsEnabled(randomizeDoorsCheckBox.Checked)`; if enabled load `AllUsedRoomList.txt` into `AllRooms` (271), remove `"r332"`, load `MainPathRooms.txt` into `MainPathRooms` (271); if disabled skip all | doors OFF leaves empty `.cctor` collections on fresh process or values from previous doors-ON call in same process |
| `024C–025A` | `InitializeAllRooms` (253) → local 1; `GenerateDefinitiveItaDumps` (276) unconditionally | 253 reads live `randomizeDoorsCheckBox`, `enemiesDropKeyItemsCheckBox`, `assignmentLeonModeCheckBox` fields directly; 276 writes room definite dumps and both enemy entry lists |
| `025B–02ED` | `roomMap = allRooms.ToDictionary(FileName)`, `roomNames = roomMap.Keys.ToList()`, for every room `ItaLists.OccupiedItaEntries.Add(FileName, new HashSet<int>())` | duplicate FileName or existing dictionary key throws; normal active states have 106/107 unique names; dictionary key order is not a portability contract |
| `02EE–033B` | Read doors checkbox into local 4, enemiesDropKeyItems checkbox into local 5; for every room `LoadRoomItaTextDump` (277) from definitive dumps | throws `FATAL: Definitive ITA Text Dump not found...` if missing (unless a stale file exists) |
| `033C–0348` | `MergePreKeyRandoEntries(local0, local1, local4, DoorRandoContext.AllRooms, local5)` (278) | immediate skip/log if local5 false; subject to door whitelist + `Exclusions.txt` room whitelist |
| `034D–036D` | If `randomizeKeyItemsCheckBox.Checked` **or** `randomizeDoorsCheckBox.Checked`, `RunKeyItemRandomization(this, rndInst, local0, local1, local2, local3)` (260) | 260 is not gated by key checkbox alone; doors ON forces it |
| `0372–0374` | `AddUnconditionalNonKeyEntries(this, roomMap)` (261) | always; r204/r20e blocks independently check door context/checkbox |
| `0379–03B3` | Write weapon headers; if `soldWeaponList` (arg 3) contains `Rifle1I` or `Rifle2I`, add `InfraredScope` to that same list (`038E–03B3`) | only `soldWeaponList` contents matter, not static `StartingWeapon` fields; InfraredScope adds no ammo in 283 |
| `03B3–0414` | `ConditionallyPlaceKeyItems` (269) for `soldWeaponList`; doors ON target `DoorRandoContext.AllRooms.ToList()`, doors OFF `allRooms.Select(r => r.FileName).ToList()` | places sold weapons into current candidate lists |
| `0419–041E` | `MergePostKeyRandoEntries(local0, local1, local5)` (279) | always; unchecked adds unfiltered, checked filters only `SecondaryOffsetsUsed` |
| `0423–0426` | `MergeOriginalEnemyEntries(local0, local2)` (254) | always; dedups against current `ItaEntriesList` snapshot |
| `042B–0430` | `RandomizeNonKeyItems(rndInst, local0, local1, soldWeaponList)` (258) | always; sorts each room list, then fills candidates |
| `0435–04BA` | Write every active room's `ItaTextDump` to `MainItemRandomizerPath/ItaFinalOutput/<id>/<id>.txt`, `id = GetItaFileName(FileName).Substring(length-12,8)` | skips rooms absent from allRooms (e.g. r40e without Assignment Leon) |
| `04BC–04F5` | Progress; call `ItaRepack.ProcessAndCopyItaFiles(local0, local1, statusLabel)` (227); dispose writer in finally | 227 runs external batch and copies `*.ITA` into `DataPath/<room>/0000.ITA`; exceptions propagate to 362 handler |

262 argument scan: only `ldarg.1` (`rndInst`) and `ldarg.3` (`soldWeaponList`) are read; `ldarg.2 keyItems` and `ldarg.s 4 enemiesDropKeyItemsChecked` are ignored; live form fields are read at `02EE–0306` (after 253/276 have already run). This matters for direct callers and stale-checkbox fixtures.

## 3. Complete item/key/drop setting inventory

Values are `Default / Normal / Hard` from [settings index](pc-build-b-settings-index.md). Offsets are MethodDef row + hexadecimal IL offset; field-reference lists match [control sites](pc-build-b-control-sites.md). "OFF" means the saved false/zero value; dependent settings are named where they change the branch.

### 3.1 Campaign gates and structural dependencies

| Saved control | Default / Normal / Hard | Direct consumers (row:offset) | OFF / zero behavior and dependents | Unresolved / caveat |
|---|---|---|---|---|
| `randomizeItemsCheckBox` | `1/1/1` | `362:031D` gate, `362:0461` log path; `350:05B5,065F`; `356:007D`; `412`, `437:0014,003A`, `438:0007,0030`, `450`, `470` | False skips 262 entirely at `362:0327→03B1` (log `Item randomization not activated.`): no 224/227/253/254/255–283 item writes. Does **not** skip 352/350/347/356/360 (their own gates still apply). In 350 it switches A/B shelf slot 2 from `ShotgunI`+349 to helper; in 356 it suppresses byte `1` at `0x81220E`; 437/438 may uncheck key/enemies-drop controls in UI. | UI event ordering of 437/438 is unexecuted; direct calls with boxes inconsistent are possible. 356 offset meaning/collision with `DirtyPearlPendant` price offset is unresolved. |
| `randomizeKeyItemsCheckBox` | `1/1/1` | `262:034E`; `435`, `437:0007,002D`, `438:0001,002A`, `470` | With `randomizeDoorsCheckBox == false`, false skips 260 (`262:034D–036D`): no key-group placement, no `KeyUsedAtRoom`/jewel calls, no `KeyItemEntries` transfer into `ItaEntriesList`; 261/269 sold weapons/278/279/254/258 still run. With doors ON, 260 still runs because the gate is OR. | Handler 438 can force this box on when items+doors are on; no runtime handler order observed. 260 itself has no direct read of this checkbox. |
| `randomizeDoorsCheckBox` | `1/1/1` | `253:21B6` (r20e variant); `260:F7,392,682,7A9,86C,93F,B42,D26,DF1,10F5,119E,1219,1497`; `261:030C`; `262:01C0,02EF,035B,03B4`; `360:0274`; `362:0274`; also merchant/enemy/extra-options sites in control-sites | OFF: 262 skips AllUsedRoomList/MainPathRooms loads; DoorRandoContext.IsEnabled false (269 skips first-item override; 259 skips AllRooms intersection); 253 uses r20e regular `[412]` + key `[271,365]`; 261 adds r204 and r20e blocks; 260 uses doors-OFF target lists and Plaga targets stale/empty AllRooms; 269 soldWeaponList targets all room names; 278 skips door whitelist but still requires Exclusions room whitelist; 360 skipped (two shared draws not consumed; no door AEV repack). ON consumes two shared RNG draws in 360 and changes path/room filtering. | Same-process doors-ON→doors-OFF generation keeps stale `AllRooms`/`MainPathRooms` (no reset call); 260 yellow-herb count indexes `roomMap[name]` for each stale AllRooms name and can throw if a room is absent from active map. |
| `enemiesDropKeyItemsCheckBox` | `1/1/1` | `253:25B6,2B90,3492,43BE` (room variants + 4 conditional OriginalEnemy entries); `262:02FC`; `362:035C`; `437:0001,0027`; `470` | OFF: 253 uses smaller regular arrays for r216/r221/r228/r31b and adds their original-enemy positions to `OriginalEnemyItaEntries`; 278 logs skip and returns; 279 adds `EnemyRegularItemEntries` unfiltered (`AddRange` no filter/dedup); 254 still merges original entries; 261/276/258 unaffected. ON: original positions enter constructor regular lists earlier and 253's original dict excludes those 4 entries; 278 pre-key merge active (door + Exclusions room whitelist); 279 filters only offsets recorded in `SecondaryOffsetsUsed`. | 262 ignores its `enemiesDropKeyItemsChecked` arg and reads live field at `02FB–0306`; `Exclusions.txt` parsing has two independent consumers (213 and 280), see §6.5; whitelist static cctor runs once per process. |
| `assignmentLeonModeCheckBox` | `1/1/1` | `253:516A`; `260:13FB`; `358:0185,02A1,032B`; `360:000F,013D`; `448`, `449:0007,001D`, `470` | OFF: `r40e` is not added to allRooms (local 102 excluded): no constructor/definitive/repack/item-candidate processing for r40e; 260 Plaga Sample group skipped. ON: r40e appended last to allRooms (regular `[36,83,130]`, no key slots), Plaga group called targeting `AllRooms.ToList()` after loading/discarding `PathSegments/r40e.txt`; story templates/movies/audio branch in 358/360. | Plaga group target is AllRooms, which is empty on a fresh doors-OFF process (so all four PlagaSample names go to `ExcludedKeyItems`) but may be stale/nonempty after doors ON. `r40e` PathSegments load is discarded (`1411`, pop `1416`). |
| `enableSaddlerBossFightCheckBox` | `0/0/0` | `358:02AE`; `360:02AD`; `448:0014`, `449:0001`, `470` | Inside Assignment Leon ON, chooses `r112_015_single_door.txt` (off) vs `r112_015_to_Saddler.txt` (on) in 358; also affects door pool; does not control whether r40e enters the pool. Indirect only for key groups via route/path files. | No item-stage direct read; route effect unverified at runtime; door/path pages remain authority. |
| `randomizeKeyItemsCheckBox` / `enemiesDropKeyItemsCheckBox` handlers | — | `437` sets both enemiesDrop enabled+checked = key && items; `438` sets key enabled = items && !doors, key checked = items && doors | Static handler bodies; expected UI coupling not executed. | WinForms event firing order and disabled-state behavior are runtime-unverified. |

### 3.2 Regular item/key amount and selection controls

| Saved control | Default / Normal / Hard | Consumers / exact formula sites | OFF / zero behavior | Unresolved |
|---|---|---|---|---|
| `itemPesetaDropRatioTrackBar` | `6/6/12` | `255:0004–001B`: ticket bound `75 + 5*Value`; `441:000C`, `470` | Does not resize lists; value 6 → 105 tickets, 12 → 135; negative/zero bound not UI-clamped in decoded code | slider min/max not decoded; direct out-of-range bound would affect `Next(0,bound)` |
| `handgunAmmoTrackBar` | `40/40/40` | `258:059D` read, passed as 256 arg 3; `419:0007` label | M passed unclamped; 256 formula `Next(M/3, M+1)` for item ID 4 (`0x04`); M=0 predicts `Next(0,1)` → 0 under standard .NET | no runtime slider-range check |
| `tmpAmmoTrackBar` | `100/100/100` | `258:05A8` → 256 arg 4 | ID 32 (`0x20`) `Next(M/3,M+1)` | same |
| `magnumAmmoTrackBar` | `15/15/5` | `258:05B3` → 256 arg 5 | ID 0 (`0x00`) `Next(M/3,M+1)` | same |
| `rifleAmmoTrackBar` | `15/15/15` | `258:05BE` → 256 arg 6 | ID 7 (`0x07`) `Next(M/3,M+1)` | same |
| `shotgunShellsTrackBar` | `16/16/16` | `258:05C9` → 256 arg 7 | ID 24 (`0x18`) `Next(M/3,M+1)` | same |
| `handCannonAmmoTrackBar` | `15/15/10` | `258:05D4` → 256 arg 8 | ID 26 (`0x1A`) `Next(M/3,M+1)` | same; HandCannonI name mismatch is in 283/349, not 256 |
| `mineDartsTrackBar` | `15/15/15` | `258:05DF` → 256 arg 9 | ID 70 (`0x46`) `Next(M/3,M+1)` | same |
| `chicagoTwAmmoTrackBar` | `80/80/80` | `258:05EA` → 256 arg 10 | ID 106 (`0x6A`) `Next(M/3,M+1)` | same |
| `pesetaAmountTrackBar` | `1/1/1` | `258:05F5` → 256 arg 11; `407:0007` | ID 113 `GoldBars`: P=0 returns 1 **no draw** (`00CF–00D4`); P>0 `Next(1,5+P)` (`00D5–00E0`). ID 120 `TreasureBoxS` (255 fallback): always `Next((100*P)/10, 100*P)` (`00E1–00F4`), including P=0 which invokes `Next(0,0)`. At P=1: GoldBars 1–5, TreasureBoxS 10–99. | ID120 P=0 result relies on .NET `Next(0,0)` returning 0; not runtime-observed |
| `bonusAmmoChanceCheckBox` | `1/1/1` | `258:02D5–02E0` (`ldfld` `02D6`, `brfalse` `02E0`) | False skips the starting-weapon bonus loop for both `StartingWeapon1`/`StartingWeapon2`; it does **not** skip the `soldWeaponList` loop (`0350–0386`) or the `TreasureBoxS` fallback (`0387–0395`) | no direct branch on this box in 350/352 |
| `ammoBonusChanceTrackBar` | `3/3/2` | `258:0303,0308,032B,0330` (loops `02EB–0311` magnum = 3*V calls, `0313–0336` non-magnum = V calls) | V=0 makes both starting-weapon bonus loops zero iterations | magnum determination is reference equality `Item.IsMagnum` (771) over `{BrokenButterflyI, Killer7I}` lists; no custom `Equals` in 766–772 |
| `yellowHerbAmountTrackBar` | `15/15/15` | `260:14ED,1532,15EF`; `447:0007` | Doors OFF: adds exactly `Value` `YellowHerb` copies (`15D5–1603`) with no available-entry cap. Doors ON: counts `roomMap[name].ItaEntriesList.Count` over `AllRooms` (`14A6–14C9`), takes `Math.Min(total, Value)` (`14EA–14FC`), builds that many copies and passes target `AllRooms.ToList()` (`15CE`). Value 0 yields empty key-item list and no placement. | Doors-ON comparison at `14FE–1502` (`ldloc.s45` vs `ldloc.s21`) is unreachable when min <= total, so the "less available entries..." MessageBox branch is dead as written; `roomMap[name]` unguarded indexer can throw on stale AllRooms names. |

### 3.3 Starting loadout, merchant and upgrade controls that feed item results / prior RNG

| Saved control | Default / Normal / Hard | Consumers (row:offset) | OFF / zero behavior and item consequence | Unresolved |
|---|---|---|---|---|
| `randomInventoryCheckBox` | `1/1/1` | `352:00D6`; `382`; `470` | False: 352 skips its weapon/supply/351 block (`→090D`), so out params remain caller defaults `HandgunI`/`ShotgunI`; 352 still performs case switch and writes case ItemID to PC offset `0x307CED` before this gate. `StartingWeapon1/2` are still stored by 362 and read by 258, so default Handgun/Shotgun still contributes binary bonus-ammo entries when bonus checkbox on. | case selection draw at `0038` occurs before gate if `attacheCaseSizeComboBox` index 0; 351/352 branch RNG counts unresolved |
| `forceHandgunCheckBox` | `0/0/1` | `352:02D4,0778`; `379`, `382:0017`, `470` | Only inside 352's `randomInventoryCheckBox == true` path; changes first prefix pool and later companion pool selection; affects StartingWeapon items feeding 258 | all-unchecked forced subpool empty branch has no guard before indexed access (predicted exception; see starting-case) |
| `preventSameWeaponKindRollCheckBox` | `1/1/1` | `352:0379`; `380`, `470` | When on, 352 checks/redraws weapon kind for first roll; affects selected weapon and RNG; off skips that branch | exact second-weapon kind switch branches in starting-case; no runtime |
| `weaponPoolCheckedListBox` | `11111111111111100` all | `350:0319`; `352:0145,016F,01BF,01EC,0213,0247,0354`; `361`, `379`, `380`, `382:002D`, `470` | Determines allowed weapon pool for 350 stock (`local8`) and 352 starting weapons; checked positions 0–14 by default, 15/16 off; index 17 RiotGun has no saved mask bit per starting-case. Controls whether 352 calls 353 (Matilda/HandCannon/Chicago checked). | runtime pool name vs item name; 350 stock helper path; full RNG count unresolved |
| `attacheCaseSizeComboBox` | `0/0/1` | `352:000D`; `361:0025`; `470` | Index 0 draws `Next(1,100)` before inventory gate (49/49/1 M/L/XL ranges; S impossible); indices 1–4 select S/M/L/XL without draw. Selected case determines 350's local9 case-upgrade list and PC writes. | UI out-of-range preserves incoming case reference; no runtime |
| `startingWeaponsChanceTrackBar` | `3/3/3` | `352:073C`; `379:000D`, `382:0001`, `470` | 352 always draws `Next(0,5)` inside inventory branch regardless of slider; slider 0 always declines, 1 accepts roll 0, 2 accepts 1–4, default accepts all; acceptance chooses from main/companion pool or inserts Egg2 on empty. Affects `StartingWeapon2` and 258 ammo. | full branch RNG not aggregate-enumerated here |
| `randomizeMerchantStockCheckBox` | `1/1/1` | `350:019B`; `386`, `470` | OFF: 350 still writes 19 fixed bytes (`0122–0195`) and reaches price section at `07D2`/closes stream, but skips stock loop, all six 349 calls, `soldWeaponList` reset/population and stock RNG gates. `soldWeaponList` stays 362's empty list. ON: resets list at `033A` and performs stock/gates/sold additions (§8). | exact 350 stock RNG count branch-dependent; A/B shelves fixed regardless of pool |
| `newWeaponChanceTrackBar` | `3/3/3` | `350:04A5,06C5`; `386`, `468`, `470` | Bounds first-slot gate `Next(0,15-4*s)` and slot-1 gate `Next(0,5-s)`; larger values shrink acceptance ranges; gates draw before pool-count checks; affects which weapons reach `soldWeaponList` and RNG stream. | formula static; no runtime |
| `ghItemRatio` | `0/0/0` | `348:0001`; `361:006D`, `386:0017`, `439:01DC,01E8,020B,0237`, `470` | Selects 348 roll range: index 1 `Next(0,60)`, index 2 `Next(36,101)`, otherwise `Next(0,100)`. Roll `<46` picks `allGrenadeList`; 46–50 picks/removes from `allMiscItemList` if nonempty else `allHealingItemList`; `>50` picks `allHealingItemList`. Every 348 call draws roll + index (`Next(0,count)` even count 1); extra draw only 46–50 with nonempty misc. | 348 does not guard empty lists (`Next(0,0)` then `get_Item(0)` predicted throw); 350 supplies nonempty lists; 348 RNG count not aggregated into 350 total |
| `randomWeaponPriceCheckBox` | `1/1/1` | `350:07D3`; `399`, `470` | OFF skips ordinary/equipment and Chicago price writers (`→0A99`); still allows independent herb/grenade/case price writers. ON writes `10*Next(10,U)` per ordinary item and `P=Next(1000,U)` + `P/2` for Chicago (merchant-prices page). | price writes change RNG stream before items; PC addresses/consumer semantics unresolved |
| `randomHerbGrenadeCheckBox` | `1/1/1` | `350:0A9A`; `400`, `470` | Independent of weapon price gate; writes `10*Next(1,U)` using **`weaponPriceComboBox`** at `0AF3` (not `herbGrenadePriceComboBox`); overwrites overlapping scope/stock/vest price offsets if both gates on, both draws still occur. | existing page; no runtime |
| `randomAttacheCasePriceCheckBox` | `1/1/1` | `350:0BA3`; `401`, `470` | Independent; writes `10*Next(10,400*(savedCasePriceIndex+1))` for M/L/XL; S absent. | existing page; no runtime |
| `weaponPriceComboBox` | `1/1/2` | `350:0924,09D4,0AF3`; `361:0031`, `399`, `470` | Index 0/2/other select U=360/1550/680 ordinary, 40000/160000/70000 Chicago, 80/500/150 supply writer. | existing page |
| `attacheCasePriceComboBox` | `1/1/2` | `350:0C05`; `361:0049`, `401`, `470` | `400*(index+1)` upper bound. | existing page |
| `herbGrenadePriceComboBox` | `1/1/1` | `361:003D`, `400:0001`, `470` only | **No generation read in traced code**; 350 uses `weaponPriceComboBox` for herb/grenade/supply prices. | saved index UI-only in traced generator |
| `upgradePriceComboBox` | `0/0/0` | `361:0061`, `470` only | Hidden/disabled UI control; no generation read in 347/349/350/352/353. | UI-only; do not infer upgrade price algorithm |
| `randomFirepowerCheckBox`, `randomCapacityCheckBox` | `1/1/1` both | `347:064A` and `347:013C`; handlers `402`/`403`, `470` | Control 347 upgrade rolls (run after 350 and before 360/262 when upgrades called). OFF skips corresponding branch; 347 called via 362 regardless of item checkbox. | full 347 RNG count/upgrade addresses in firepower/capacity docs; not re-enumerated |
| `firepowerIncTrackBar`, `capacityIncTrackBar` | `1/1/1` both | `347:0669` and `347:0123`; `468`, `470` | Slider bounds in 347 formulas; affect RNG values and PC executable writes, not item pool directly. | as above |
| `balancedChicagoTWCheckBox` | `1/1/1` | `355:001C`, `356:01B4`, `470` | Tweaks/merchant extra-option side; no direct read in 255/256/258/350/352. | outside item placement |

### 3.4 Route/door controls that change key-group inputs (indirect)

`roomListCheckedListBox` (`11101` all; read 363–367 and via `358` IsR* calls; five bits r21d,r317,r31b,r320,r324, r328 getter always false; `361:0090,A2,B4`, `470`), `pathLengthCheckBox` (`1/1/1`; `360:0164`), `minimumRoomsNumericUpDown` (`7/7/25`; `360:0171`), `straightBranchesCheckBox` (`1/1/1`; `360:0188`), `straightBranchesNumericUpDown` (`3/3/10`; `360:0195`), `allowMoreLoopsCheckBox` (`1/1/1`; `360:02C5`), `enterDoorsWithoutAshleyCheckBox` (`1/1/1`; `360:00B4`), and `doorRandoHashCheckBox`/`numericUpDown47` (`0/0/0`; `470` only, UI-only in traced code). These do not write item records directly, but when `randomizeDoorsCheckBox` is on they shape the room graph and exported `PathSegments`, which feed 260 key-group target lists, 278 door whitelist and 282 main-path restriction. `enableSaddlerBossFightCheckBox` is in §3.1. `useCustomVoiceAudioCheckBox` (`360:0045`, `448`, `449`) affects audio copies only.

Controls not in this item/key/drop domain (all enemy composition/chance/HP/player-options/UI/language/profile keys in the 169-key index) have their own direct sites in [control sites](pc-build-b-control-sites.md) and other pages; they matter here only if they consume shared RNG before 262 (§8.4). `LanguageIndex`/`GlobalColorIndex` have no exact same-name field reference (per control-sites).

## 4. Regular non-key items: 255 / 256 / 257 / 258

Full bodies and offsets are in [campaign items](pc-build-b-campaign-items.md) and [item pipeline](pc-build-b-item-pipeline.md). Reconciled facts:

### 4.1 `RandomizeNonKeyItems` (258) pools and pre-selection state

- `0000–003E`: logs `Regular items:` and sorts each room's `ItaEntriesList`; room order is the `allRooms` list from 253 (locals 0–101 then r22c, r324, r328, r215, and r40e last when Assignment Leon on).
- Local 1 grenades: `FlashGrenade`, `HandGrenade`, `IncendiaryGrenade` (`0041–0067`).
- Local 2 `allAmmoTypeItems` (`0068–006D`, starts empty; populated at `0282–0386`).
- Local 3 consumables (14): `GGHerb`, `GreenHerb` ×3, `RedHerb`, local 1 ×2 (6), `Egg1`, `Egg2`, `Egg3` (`006E–00E4`).
- Local 4 type A (20), local 5 type B (12), local 6 type C (3); exact member lists are in campaign-items §2.
- Local 7 `weaponList = new List<Item>()` (`027B–0280`) is **never written again**; passed to 255 as unused `arg2`. Duplicate check at `258:054B–058E` is dead in this build (scan: only assignment to local 7 in 258 is `0280 stloc.s 7`).
- Local 8 (`039A–03C4`) is `local2.Where(anItem => anItem.Name != MagnumAmmo.Name).ToList()` (lambda 812); passed as 255's `allAmmoTypeItems` for entries `> room.LastRegularItaEntry` (`0516–0527` uses local8; `0533–0541` uses local2 for `<=`). This is the only difference in item source for late lines.

Starting-weapon bonus ammo (`0282–034F`): builds `{StartingWeapon1, StartingWeapon2}`; for each, tests `bonusAmmoChanceCheckBox` at `02D5–02E0`; if checked and `weapon.IsMagnum()` (`771`, `Contains` over `{BrokenButterflyI, Killer7I}` using reference equality) calls `UpdateAmmoDrops(local2, weapon)` `3*V` times (`02EB–0311`); otherwise V times (`0313–0336`); V is `ammoBonusChanceTrackBar.Value`. `UpdateAmmoDrops` adds list entries by exact `Name` counts (`283`, table in §8.3), not a separate roll. Then `0350–0386` calls `UpdateAmmoDrops(local2, soldWeapon)` once per `soldWeaponList` entry unconditionally; `0387–0395` adds `TreasureBoxS` once if local2 is still empty. Local8 can still be empty if local2 contains only `MagnumAmmo` entries.

### 4.2 `SelectRegularItem` (255) and `CalculateItemAmount` (256)

- Ticket: `0000–001B` draws `rndInst.Next(0, 75 + 5 * itemPesetaDropRatioTrackBar.Value)` once and stores it in local 2; default 6 → 105 tickets; Hard 12 → 135.
- Test order (`001C–00E6`), first match and return:
  1. ticket 0–11 → `consumableItems[Next(0,Count)]`; **no count guard** (empty list → `Next(0,0)` then `get_Item(0)` predicted throw; normal 258 supplies 14 entries).
  2. ticket 12–47 → if `allAmmoTypeItems.Count > 0`, `Next(0,Count)` index; else fall through.
  3. ticket 45–54 → if `treasureItemsTypeC.Count > 0`, index; else fall through.
  4. ticket 55–70 → if `treasureItemsTypeB.Count > 0`, index; else fall through.
  5. ticket 71–74 → if `treasureItemsTypeA.Count > 0`, index; else fall through.
  6. `00E1–00E6`: static `TreasureBoxS`, no index draw.
  Because 45–47 lies inside both 12–47 and 45–54, a nonempty ammo list wins 45–47; if ammo list empty, 45–47 can return type C. With all lists nonempty and slider 6: counts are 12 supplies, 36 ammo, 7 type C (45–54 would be 10 but 45–47 taken), 16 type B, 4 type A, 30 fallback; Hard 135 tickets keeps list counts and raises fallback to 60.
- `weaponList` (`ldarg.2`) is never read in 255; no duplicate-item retry exists.
- 256 branches (`0000–00F6`):

| ID dec / hex | Descriptor | Dedicated max argument | Amount formula |
|---:|---|---|---|
| 0 / `0x00` | MagnumAmmo | `magnumAmmoMax` (5) | `Next(M/3,M+1)` |
| 4 / `0x04` | HandgunAmmo | `handgunAmmoMax` (3) | `Next(M/3,M+1)` |
| 7 / `0x07` | RifleAmmo | `rifleAmmoMax` (6) | `Next(M/3,M+1)` |
| 24 / `0x18` | ShotgunShells | `shotgunShellsMax` (7) | `Next(M/3,M+1)` |
| 26 / `0x1A` | HandCannonAmmo | `handCannonAmmoMax` (8) | `Next(M/3,M+1)` |
| 32 / `0x20` | TMPAmmo | `tmpAmmoMax` (4) | `Next(M/3,M+1)` |
| 70 / `0x46` | MineThrowerAmmo | `mineDartsMax` (9) | `Next(M/3,M+1)` |
| 106 / `0x6A` | ChicagoTWAmmo | `chicagoTwAmmoMax` (10) | `Next(M/3,M+1)` |
| 113 / `0x71` | GoldBars | `pesetaAmountMax` (11) | P=0 → 1 no draw; else `Next(1,5+P)` |
| 120 / `0x78` | TreasureBoxS | `pesetaAmountMax` (11) | `Next((100*P)/10, 100*P)` always (no P=0 shortcut) |
| any other | — | — | returns 1, no draw |

At default maxima, inclusive ammo ranges: Handgun 13–40, TMP 33–100, Magnum 5–15 (Hard M=5 → 1–5), Rifle 5–15, Shotgun 5–16, HandCannon 5–15 (Hard M=10 → 3–10), Mine 5–15, Chicago 26–80. Sliders are passed directly from 258 (`059D–05FA`) without clamping.

### 4.3 `CalculateAuraType` (257)

`0000–0098` branch tree returns fixed aura 6 for IDs `{0,4,7,24,26,70,106,114}` (`0x00,0x04,0x07,0x18,0x1A,0x46,0x6A,0x72`), fixed 4 for `{5,6,8,9,10,18,25,28,168}` (`0x05,0x06,0x08,0x09,0x0A,0x12,0x19,0x1C,0xA8`), fixed 3 for `{195}` (`0xC3`), and `Next(1,3)` (1 or 2) with one draw for every other byte. ID **114 (`0x72`)** has no descriptor among the 130 items in [item data](pc-build-b-item-data.md); it is an orphan fixed branch until another table or runtime item proves a name. `TreasureBoxS` (0x78) is not fixed → gets `Next(1,3)`. Fixed-table items consume no aura draw. Exact switch targets: first switch `000B` cases IDs 0–10: 0→`008A`(6), 4→6, 5/6→`008C`(4), 7→6, 8/9/10→4; then `003F` ID18→4; second switch `0047` on ID-24: 24→6,25→4,26→6,27 default,28→4; then `0063` ID70→6; `006F` ID106→6; `0074` ID114→6; `007E` ID168→4; `0086` ID195→3; default `Next(1,3)` at `0092–0093`.

### 4.4 258 placement loop, buffer boundary, failures and retries

Per snapshot entry (`041C–0726`):

1. **Buffer guard before draws** (`0438–044A`): continues only if `entry + 3 < room.ItaTextDump.Length`; otherwise logs warning, removes entry from live `ItaEntriesList` via `FindIndex`/`RemoveAt`, no RNG, no text write. **Off-by-one:** 266's furthest write is array index `entry+4` (AuraType), so a dump of length `entry+4` passes the guard and predicts an `IndexOutOfRangeException` at 266 `stelem` (`00FC`).
2. **Item choice** (`0508–0546`): 255 with local8 if `entry > LastRegularItaEntry`, else local2; 255 draws ticket and optional index.
3. **Dead duplicate check** (`054B–058E`): local7 never populated → never fires, no RNG/ammo effect.
4. **Amount** (`058E–0604`): 256 draws according to chosen ID.
5. **Aura** (`0606–0619`): 257 draws only if ID outside fixed tables.
6. **Write** (`061B–0635`): `SafelyPlaceItem` (266). On true: logs `-<Name> (<amount>) at line <entry>`, increments placement counter, removes entry from live list, next snapshot entry. On false: logs pre-occupied debug, shows blocking modal `Occupied Entry Conflict Detected` (`06EA–06F9`), removes entry, **no replacement draw/retry** for this snapshot entry; item/amount/aura draws were already consumed. A missing occupancy-tracker room also returns false and is reported with the same conflict text.
7. **Empty rooms** (`073B`): header + blank line only; no warning, no draw, no count increment.
8. `075D–07B0`: `**Total Non-Key Items Shuffled: <count>**` counts only true 266 results. No catch in 258; exceptions propagate to 262's writer finally and 362's `Item randomization failed:` handler.

Duplicate candidates: if the live sorted list contains `N` twice (only possible from 278/279 external lists or malformed input because static sets have no duplicates), the snapshot visits both; first can write and count, second still calls 255/256/257 then 266 returns false and removes the remaining live occurrence, logging conflict and adding 0; total count 1 with extra RNG consumed. Contrast with 270 key placement, which **does** retry after an occupied failure.

### 4.5 Predicted regular-item fixtures

- **Filtered-magnum boundary:** `StartingWeapon1=BrokenButterflyI`, `bonusAmmoChanceCheckBox=true`, V=3, `soldWeaponList=[]`: local2 has 27 `MagnumAmmo` entries; local8 is empty. For an entry `N <= LastRegularItaEntry`, ticket 12–47 returns `MagnumAmmo` (magnum slider default 15 → 5–15; 257 returns aura 6 with no draw). For `N > LastRegularItaEntry`, ticket 12–44 skips empty local8 and reaches static `TreasureBoxS` at 255 `00E1` (no index draw), 256 draws `Next(10,100)` at P=1, and 257 consumes `Next(1,3)`; ticket 45–47 instead matches nonempty type C and returns its index (a type-C item), and 48–74 follow normal type C/B/A/fallback intervals.
- **Ticket overlap 45–47:** with nonempty ammo list, ticket 45 returns an ammo index; clear `allAmmoTypeItems` (direct call/filtered local8) and ticket 45 returns a type-C item index. If type C also empty, falls through type B/A then fallback.
- **Amount quirks:** chosen `TreasureBoxS` (0x78) at P=1 draws 10–99, not 1; `GoldBars` (0x71) at P=1 draws 1–5; P=0 makes GoldBars amount 1 with no draw but `TreasureBoxS` calls `Next(0,0)`.
- **Duplicate line:** live list `[N,N]` → first writes/counts (if free), second consumes 255/256/257 then fails 266; total 1 and conflict log/modal.
- **Buffer edge:** dump length `N+4` passes `N+3 < len` then 266 writes index `N+4` → predicted exception; length `<= N+3` logs buffer warning and removes entry without RNG.
- **Empty candidate room:** `ItaEntriesList` empty after merges → header/blank only; no writes and no count.

## 5. Key items: 259 / 260 / 269 / 270 / 282 and jewel placement

### 5.1 260 key groups

`RunKeyItemRandomization` (260) calls `ConditionallyPlaceKeyItems` (269) 51 times in control-flow order (exact offsets `00EE` through `1603`, listed in `$HARNESS_SCRATCH/ann-260.txt` and `b-260-audit-view.il`). Every call passes `(this, rndInst, sw, roomList=arg3, targetNameList, keyItems)`. Each group can still be skipped by 269 (empty target names, excluded names, path filter). Door-ON vs OFF target lists and `KeyUsedAtRoom` overrides are detailed in [conditional keys](pc-build-b-conditional-keys.md); reconciled group inventory:

| Group | Member item(s) | Target / doors-ON vs OFF behavior | Gate / notable detail |
|---|---|---|---|
| Emblem pair | `EmblemLeftHalf`, `EmblemRightHalf` | `{r104}` unconditional | both descriptors carry `KeyUsedAtRoom=r104`; first-item override only when doors ON; `00EE` |
| Insignia Key | `InsigniaKey` | doors ON: `PathSegments/r101.txt` or divergence `FindRoomsAfterDivergence(MainPathRooms, r101)` depending `MainPathRooms.Contains("r101")` (`00EE–0198`); OFF `{r100,r105,r101,r103}` | two 269 calls in ON branch (`015F`,`0198`), one OFF (`02D7`) |
| Round Insignia | `RoundInsignia` | doors ON r118 path/divergence; OFF `{r11b,r10c,r11a,r119,r10d}` | distinct from InsigniaKey; `01F6/0232/038C` |
| Old Key | `OldKey` | doors ON `MainPathRooms` plus first-item key-use override `r11e`; OFF `{r11c,r11d,r11e}` | three separate calls; `03D2/04CE` |
| Camp Key | `CampKey` | doors ON `MainPathRooms` + override `r11d`; OFF same `{r11c,r11d,r11e}` | `0408/0559` |
| False Eye | `FalseEye` | doors ON `MainPathRooms` + override `r10f`; OFF `{r11c,r11e,r11d,r10f,r11f}` | `043E/060E` |
| Castle Gate Key | `CastleGateKey` | doors ON 282 on key-use `r203` then override `[r203]`; OFF `{r207,r203}` | `06AC/0720` |
| Prison Key | `PrisonKey` | doors ON 282 on `r201` then override `[r201]`; OFF `{r203,r201}` | `06CF/076C` |
| Gallery Key | `GalleryKey` | doors ON 282 on `r209` when key-use nonempty; OFF `{r209}` | `07E1/081A` |
| Moonstones | `MoonstoneLeftHalf`, `MoonstoneRightHalf` | first item `KeyUsedAtRoom=r20b`; ON 282 on `r20b`; OFF `{r20b}` | `08A4/08DD` |
| Salazar family insignia | `SalazarFamilyInsignia` | doors ON branch uses r20d path/segment decision (`094E–09DC`); OFF `{r20d,r20e}` | OFF call order: Stone tablet first (`0A6E`), Salazar (`0AE4`) |
| Stone tablet | `StoneTablet` | doors ON `PathSegments/r20e.txt`; OFF `{r20d}` | `09DC`, `0A6E` details in conditional-keys |
| Three ornaments | `GoatOrnament`, `LionOrnament`, `SerpentOrnament` | doors ON r201 path or divergence; OFF 14-room list `{r200,r207,r203,r201,r208,r204,r205,r209,r20a,r20b,r20c,r20f,r210,r222}` | no `KeyUsedAtRoom`; `0B7D/0B8F/0CDD` |
| Kings/Queens grails | `KingsGrail`, `QueensGrail` | doors ON r211 path or divergence; OFF `{r219,r211,r212,r216}` | `0D61/0D73/0DEB` |
| Dynamite + Rocket Launcher (Single use) | `Dynamite`, `RocketLauncherSU_I` | doors ON 282 `r223` then override `[r223]`; OFF `{r220,r223}` | first item Dynamite key-use `r223`; `0E60/0FB2` |
| Key to the Mine | `KeyToTheMine` | ON `0EC1`, OFF `1028` `{r225,r21a}` | separate call from Dynamite group |
| Stone of Sacrifice | `StoneOfSacrifice` | ON `0F22`, OFF `10B3` `{r225,r21a,r21b}` | `10B3` |
| Freezer card key | `FreezerCardKey` | doors ON r306 path/divergence; OFF `{r306}` | `1122/1131/116A` |
| Waste disposal card key | `WasteDisposalKeyCard` | doors ON r306 path/divergence; OFF `{r306}` | `11CB/11DA/1213` |
| Storage room card key | `StorageRoomCardKey` | doors ON `MainPathRooms` + override `[r30c]`; OFF `{r30b,r30c,r30e,r309,r30a}` | `1256/1310` |
| Holy beast pieces | `SerpentPiece`, `EaglePiece` (**not `PantherPiece`**) | `{r31c}` (`1315–138A`) | `PantherPiece` has `KeyUsedAtRoom=r31c` but zero method references outside 772; `FullCrown`/`FullLynx` only used by 263/772 |
| Rocket Launcher (Single use) | `RocketLauncherSU_I` | `r332` at `138F–13F5` | draws `Next(0,2)` on shared `rndInst` at `1392`; skips if nonzero; with doors ON `r332` removed from AllRooms so 259 filters it out; doors OFF skips intersection |
| Plaga Samples | four × `PlagaSample` | one call at `1487`, target `AllRooms.ToList()` (`ldloc.2`) | gated by `assignmentLeonModeCheckBox.Checked` at `13FB`; loads `PathSegments/r40e.txt` at `1411` then pops/discards at `1416`; not a doors branch; fresh doors-OFF AllRooms empty → all names added to `ExcludedKeyItems` |
| Yellow Herbs | `YellowHerb` × count | Doors ON target `AllRooms.ToList()` with `min(available, slider)` count (`14A6–15CE`); OFF target `arg5` room-name list with `slider` copies (`15D5–1603`) | capacity/warning quirk in §3.2; calls at `15CE` and `1603` |
| Manual jewels (not 269) | 263 random jewel | fixed rooms/lines at `1662–170A` | see §5.6 |

Group target lists are room **names**/room objects, not a single scalar; a room hit does not prove all members fit or that a member is reachable before its lock. Offsets and branch decisions are also in [conditional keys](pc-build-b-conditional-keys.md) and [route keys](pc-build-b-route-keys.md). 271 `LoadRoomListFromFile` combines `.\Tools\DoorRandomizerData\` with filename, returns empty list if file missing (`0012–001B`), otherwise trims/lowercases/filters lines (lambdas 821/822); catch logs `ERROR reading...` and returns current list. 272 `FindRoomsAfterDivergence` finds longest shared prefix index; no shared prefix returns empty list; otherwise returns `[lastShared] + suffixA + suffixB` with duplicates removed via `Distinct` (MethodSpec8) — do not treat the returned order as a portable RNG ordering contract. 282 exact body is in §5.3.

### 5.2 `ConditionallyPlaceKeyItems` (269) exact gates

- `0000–002E`: tests `keyItems.Any(item => !item.KeyUsedAtRoom.IsNullOrEmpty()) && DoorRandoContext.IsEnabled`; if true `0033–0059` records the first matching item's key-use room in local 4 for the log block (`0066–00D8`), while `00D9–00EC` separately reads `keyItems.FirstOrDefault()?.KeyUsedAtRoom` into local 1.
- `00ED–0167`: target local2 starts as `ldarg.s 4`; only when `get_IsEnabled()` true and local1 nonempty does it log `Constraint Applied...` and replace target with a new one-element list containing local1. Only the **first** item's `KeyUsedAtRoom` matters; later items' key-use fields do not trigger replacement.
- `0168–0178`: calls 259 `GetRoomsByNames(this, sw, masterList, targetNames)` and tests `Any` at `0173`; 259 lowercases target names/room names, filters master list by desired set, and when doors ON intersects with `DoorRandoContext.AllRooms` (`008E–00A3`); when OFF skips intersection (`008F→00A9`).
- Empty result (`017D–0291`): enumerates `keyItems`, calls `get_ExcludedKeyItems` and `Add`s each `Item.Name`; logs exclusion reason and returns. The excluded set stores **item names**, not rooms; it is a static list initialized in 763 `.cctor`, never cleared by any decoded method (accumulates across repeated in-process calls).
- Nonempty: calls 270 with `(rndInst, sw, matchedRoomList, keyItems)` at `0298`.
- `get_IsEnabled`/setter 755/756 over field `04000324`; initialized false in 763; only direct setter is `262:01CA` from doors checkbox. With doors OFF 269 keeps caller target and skips AllRooms intersection; if caller target is empty (e.g. Plaga with empty AllRooms) it still excludes names.

### 5.3 `GetPathRestrictedTargetRooms` (282)

Exact body (`ann-282.txt`): if `!allAccessibleRooms.Contains(targetRoomName)` (`0000–0007`), logs blank + `** Key target room <target> is not in the accessible room set (AllRooms). Skipping path restriction.` and returns an empty list. Otherwise starts empty result, walks `mainPathRoomsList` in order: adds each room that is in accessible set (`004B–0056`), and after comparing the candidate string to target (`005B–0065`) stops after including the first equal target. If the target was never found (`0081–00A2`), logs `WARNING: Key target room <target> not found in MainPath sequence. Falling back to placement in target room only.` and returns a new one-element list `[targetRoomName]` (discarding accumulated prefix). Empty list reaches 269 as empty targets → exclusion; `[target]` still goes through 259/269 filters (if target not in AllRooms return was already empty; if target in AllRooms but omitted from main path, `[target]` survives 259 when doors ON intersection includes target if in AllRooms).

### 5.4 `RandomizeKeyItems` (270) exact selection, aura, retry and exhaustion

- `0000–0031`: filters `keyItems` with lambda 820 `!ExcludedKeyItems.Contains(item.Name)` and materializes a list; excluded names from any earlier group are silently skipped.
- Outer `foreach` over filtered key items:
  - `0045–004B`: if target room list local1 is empty, logs `CRITICAL FAILURE: Cannot place key item '<Name>'. All target rooms are exhausted.` and `leave 0420` returns from **all** of 270 (remaining key items are not attempted).
  - local4 initialized false at `006D`; loop enters `0075` via `03FD–03FF` (`ldloc.s4; brfalse 0075`).
  - `0075–0087`: room index `Next(0,roomList.Count)`, gets room; `008C–009A`: if `room.ItaEntriesList.Count == 0`, logs `WARNING: Room <FileName> exhausted. Removing from selection pool.`, `RemoveAt(roomIndex)` (`00BB`); if list still nonempty `00C6 brtrue 03FD` loops; if list now empty `00CB br 0404` moves to the **next key item without logging the critical-failure message for the current item**. At the top of the next item's iteration the empty list logs critical failure and returns.
  - `00D0–00F3`: entry index `Next(0,room.ItaEntriesList.Count)` and entry value local0. It does not sort the list; order is constructor/merge/append order from 253/260 transfer/261/278/279.
  - `00F7–0234`: builds a 14-element array of static key `Item` refs (CampKey, CastleGateKey, EmergencyLockKeyCard, FreezerCardKey, GalleryKey, InsigniaKey, JetSkiKey, KeyToTheMine, OldKey, PlagaSample, PrisonKey, StoneOfSacrifice, StoneTablet, WasteDisposalKeyCard) and loops local12=0..13 assigning each into the array; array is popped at `0235` and no later read was found in the body. Its exact purpose is unresolved; it has no apparent effect on placement or RNG.
  - Aura is set to 2 at `0236–0237`; `0239–025C`: reads `room.ItaTextDump[entry - 34]` (no bounds guard); if it contains `"New ITA entry"` and current item reference != `YellowHerb`, sets aura 7. Entry lines below 34 would throw before calling 266.
  - `025E–026C`: calls `SafelyPlaceItem(room, sw, entry, item, amount=1, aura=local9)`.
  - Success (`0271–039C`): writes two log lines (only if item.Name != `"-"`); `Flush`; `room.ItaEntriesList.RemoveAt(entryIndex)` at `038B–0394`; local4=true; branch `03FD` sees true → next key item.
  - Failure (`039E–03F8`): logs `\tDEBUG: Removing already occupied entry <entry> from available slots in <FileName>.`; `RemoveAt(entryIndex)`; local4 stays false; `03FD` → `0075` retries same key item with new room/entry draws. No rollback; 266 only writes after its occupancy check.
- 270 has no catch; exceptions propagate through 260/262 to 362. Its "all target rooms exhausted" and warning logs are static message predictions, not observations. `SafelyPlaceItem` returns false for missing tracker or already-occupied line; 270 treats both as occupied and retries.

### 5.5 `SafelyPlaceItem` (266) and `ManuallyPlaceItem` (281)

266 (`0000–0115`): if `ItaLists.OccupiedItaEntries` lacks `room.FileName`, logs `CRITICAL ERROR: Room '<FileName>' not initialized in OccupiedItaEntries tracker.` and returns false (`0012–002E`); if room set already contains `entryLineNumber`, logs `CRITICAL WARNING: Attempted to overwrite occupied entry at line ... Placement SKIPPED.` and returns false (`0047–0098`); otherwise writes three `room.ItaTextDump` indexes: `entryLineNumber-1 = "ItemNumber = 0x<ID:X>"`, `entryLineNumber+2 = "Amount = 0x<amount:X>"`, `entryLineNumber+4 = "AuraType = 0x<aura:X>"` (`0099–00FC`), adds line to occupancy set, returns true. No bounds check; no update of `ItaEntriesList`.

281 (`0000–01A0`, unreferenced directly in 873 bodies): roomMap missing logs error/returns; `entryLine + 4 < ItaTextDump.Length` strict guard else logs error/returns; writes same three lines; logs `MANUAL...`; no occupancy/list update; delegate/reflection callers not checked.

### 5.6 Manual jewel placement (263) and candidate interactions

`ManuallyPlaceJewel` (`263:0000–034A`, called 9 times from 260: `r105` line 694 at `1662`; `r201` line 36 at `1673`; `r307` line 36 at `1684`; `r31c` line 83 at `1695`; `r22c` lines 36/83/130/177 at `16A6/16B7/16CB/16DF`; `r20e` line 36 conditional at `170A`). It builds a 13-gem list (local0: BlueEye, BlueStone, GreenCatsEye, GreenEye, GreenGem, GreenStone, PurpleGem, RedCatsEye, RedEye, RedGem, RedStone, YellowCatsEye, Emerald) and an 11-item list (local1: Beerstein, Crown, CrownInsignia, CrownJewel, FullCrown, ElegantPerfume, ElegantChessboard, FullLynx, GoldenLynx, IlluminadosPendant, StaffOfLoyalty). If `roomName == "r22c"` draws `Next(0, local1.Count)` (11); otherwise `Next(0, local0.Count)` (13), **before** the roomMap check (`01D5–01F6`), so a missing room still consumes one draw. Then strict bounds `entryLine + 4 < len` (`0200–0276`); failure logs and returns. Writes `ItemNumber = 0x<ID:X>`, `Amount = 0x1`, `AuraType = 0x1` (`0277–02E3`); logs `MANUAL: Random jewel ...` (`02E4–034A`); does **not** check or update `OccupiedItaEntries` and does not remove from `ItaEntriesList`.

Predicted interactions:

- `r31c` has constructor key positions `[83,130]`, transferred into `ItaEntriesList` at `260:161B` before the `r31c` jewel write at line 83. If line 83 is still in the list when 269/258 later runs, 266 overwrites the jewel with a regular/sold item (263 never marked it occupied). If an earlier key piece placement at line 83 already marked occupancy, 263 overwrites the key's three fields without checking occupancy; later 269/258 see line 83 occupied and skip it, so the jewel survives over the key's fields. If 83 was chosen by 270 and removed from the list, same occupancy case. This is instruction-predicted; no PC run exists.
- `r105:694`, `r201:36`, `r307:36`, `r22c:36/83/130/177` are not in the corresponding 253 regular/key lists (and r22c has no static candidates), so only external entries or other direct writes could claim them; 263 still writes them.
- `r20e:36`: 253 gives r20e regular `[83,224,318,365,412]` (doors ON) or `[412]` and key `[271,365]` (doors OFF); line 36 is absent, and 260 does not add it before `16E4`, so the `Contains(36)` branch is predicted false in every normal 262 path. If true via external mutation, it writes a jewel and removes 36 from the list without occupancy.

## 6. Enemy-drop entries, slot sources and static overlap

### 6.1 253 room variants and active room set

`InitializeAllRooms` (253) constructs 107 local room objects (0–106). Final list at `4E22–5167` adds locals `0..101`, then local106=`r22c`, local103=`r324`, local104=`r328`, local105=`r215`, and, only if `assignmentLeonModeCheckBox.Checked` (`516A–517A`), local102=`r40e`. Conditional blocks write the same local slot (e.g. r216 always local49, r20e always local43), not two room objects. Exact arrays (all 112 constructor calls match [ITA room data](pc-build-b-ita-room-data.md)):

| Room | Gate / branch | Regular positions | Key positions (`KeyItemEntries`) | `LastRegularItaEntry` |
|---|---|---|---|---:|
| `r40e` | included only when `assignmentLeonModeCheckBox` ON (`4D52`, local102 added last) | `36,83,130` | — | 130 |
| `r20e` | `randomizeDoorsCheckBox` ON (`21C5`) | `83,224,318,365,412` | — | 412 |
| `r20e` | `randomizeDoorsCheckBox` OFF (`2255`) | `412` | `271,365` | 412 |
| `r216` | `enemiesDropKeyItemsCheckBox` ON (`25C5`) | `83,130,177,224,271,318,365,412,459` | `36` | 459 |
| `r216` | `enemiesDropKeyItemsCheckBox` OFF (`26D1`) | `83,130,177` | `36` | 177 |
| `r221` | `enemiesDropKeyItemsCheckBox` ON (`2B9F`) | `36,83,130,177,224,271` | — | 271 |
| `r221` | `enemiesDropKeyItemsCheckBox` OFF (`2C3F`) | `36,83,130,177,224` | — | 224 |
| `r228` | `enemiesDropKeyItemsCheckBox` ON (`34A1`) | `36,83,130,177,224,271,318,365,412,459,506,553` | — | 553 |
| `r228` | `enemiesDropKeyItemsCheckBox` OFF (`35C0`) | `36,83,130,177,224,271,318,365,412,459,506` | — | 506 |
| `r31b` | `enemiesDropKeyItemsCheckBox` ON (`43CD`) | `36,83,130,177,224,271,318,365,412,459,506,553,600` | — | 600 |
| `r31b` | `enemiesDropKeyItemsCheckBox` OFF (`4501`) | `83,130,177,224,271,318,365,412,459,506,553,600` | — | 600 |

All other rooms fixed; rooms with no constructor regular positions: `r320`, `r324`, `r328`, `r22c` (`LastRegularItaEntry` default 0); `r40e` absent from allRooms/roomMap when Assignment Leon OFF. `LastRegularItaEntry` is set at `253:5193–51B4` to max of each room regular list only if nonempty; excludes `KeyItemEntries` and later merges. Key positions by room (18 rooms; r216 carries 36 in both variants; 23 slots doors OFF / 21 ON): r104 741,788; r10c 36; r11d 36; r11e 741; r11f 36; r203 271; r209 130; r20b 36,83; r20e 271,365 only OFF; r222 36; r212 83; r216 36; r223 36; r21a 36; r21b 36; r308 177; r309 36,177; r31c 83,130.

### 6.2 253 `OriginalEnemyItaEntries` complete list and conditions

All 29 `Dictionary.Add` blocks; entries marked `OFF-only` are inside the `enemiesDropKeyItemsCheckBox == false` branch and absent when ON:

`r100` 459,506 (`00CA`); `r101` 36,83 (`02F6`); `r105` 741 (`07DB`); `r10c` 83 (`0CBE`); `r119` 177 (`0D94`); `r117` 1305 (`0EE5`); `r11d` 83 (`11E5`); `r11e` 694 (`1296`); `r11f` 600 (`14B2`); `r207` 365 (`16DA`); `r201` 459 (`1853`); `r208` 177,694 (`1969`); `r20c` 130 (`1F78`); **`r216` 224,271,318,365,412,459 (`2759`, OFF-only)**; `r214` 224 (`29CA`); **`r221` 271 (`2CC5`, OFF-only)**; `r223` 83 (`2E3B`); `r224` 271,318 (`2EF9`); `r21a` 318,365 (`31B2`); `r226` 459 (`32D7`); `r227` 741 (`3456`); **`r228` 553 (`36C5`, OFF-only)**; `r306` 365,412 (`3B13`); `r30a` 177,271,318 (`3EAE`); `r310` 130,177,271 (`3F6F`); `r30d` 224,271 (`40CB`); **`r31b` 36 (`461E`, OFF-only)**; `r326` 271 (`4A10`); `r327` 271 (`4B68`).

Counts: OFF → 29 rooms / 45 positions; ON → 25 rooms / 36 positions. `ItaLists` cctor 193 creates both static dictionaries; 253 only `Add`s (no clear/overwrite), 254 only reads. Static `OccupiedItaEntries` cctor creates empty; 262 adds each active room once (no clear; second in-process call would duplicate-key throw).

### 6.3 261 unconditional additions (complete compact table)

`AddUnconditionalNonKeyEntries` (261) appends 1-based candidate positions to room lists; no RNG, no text/occupancy edits. r204 block gated by `DoorRandoContext.IsEnabled == false` at `0212–0217`; r20e block gated by `randomizeDoorsCheckBox.Checked == false` at `030B–0316`; normally coincide, direct calls can diverge. Full positions (126 with doors OFF; 110 with doors ON):

```
r102 130; r108 130; r10a 271; r10b 130; r112 36,788; r113 36,83; r118 130;
r119 694,741,788,835,882,929; r11a 36; r11b 224,506;
r11d 318,365,412,506,553,694;
r11e 36,83,130,177,224,271,318,365,412,459,506,553; r11f 506;
r200 36,412,506; r201 224,412,553 and 600,694 (two blocks);
r204 506,553,600,647,694,741,788,835,882,929,976 [doors OFF only];
r205 506; r209 318,365,600,647,1070,553,741; r20a 36,412,506,788;
r20b 647,694,741,788,835; r20d 36,83,224,365,412,459,553;
r20e 83,224,318,130,177 [doors OFF only]; r218 36,83,130,224,271,412;
r21a 271,412,459,647,835,882,929,976;
r21b 177,318,365,412,459,506,553,600,647,694,741,788,835,882,929;
r21d 224; r223 412,459; r225 459; r307 177; r308 130,224,271;
r30b 271; r30c 83; r31c 976; r327 459.
```

Some arrays unsorted (r209/r20e etc); 261 adds in this order; 269/270 before 258 sees that order, 258 sorts at entry. 261 never checks duplicate/occupied; occupancy only in 266.

### 6.4 Static candidate counts, overlap and 260 transfer

Using verified constructor variants, 261 gates and conditional 254 entries, static counts per state (active rooms / constructor regular / constructor key / 261 additions / 254 original entries):

| doors | enemiesDrop | assignment | rooms | cons regular | key slots | 261 | orig entries | total if 260 runs (key transferred) |
|---|---|---|---:|---:|---:|---:|---:|---:|
| OFF | OFF | OFF | 106 | 595 | 23 | 126 | 45 | 789 |
| OFF | OFF | ON | 107 | 598 | 23 | 126 | 45 | 792 |
| OFF | ON | OFF | 106 | 604 | 23 | 126 | 36 | 789 |
| OFF | ON | ON | 107 | 607 | 23 | 126 | 36 | 792 |
| ON | OFF | OFF | 106 | 599 | 21 | 110 | 45 | 775 |
| ON | OFF | ON | 107 | 602 | 21 | 110 | 45 | 778 |
| ON | ON | OFF | 106 | 608 | 21 | 110 | 36 | 775 |
| ON | ON | ON | 107 | 611 | 21 | 110 | 36 | 778 |

If 260 skipped (only when both key and doors OFF), constructor key positions are not transferred: subtract 23 for doors-OFF states (766/769). `261` additions and `254` entries depend as shown; `254` later dedups against current list, but because static sets are disjoint (verified), all 36/45 original entries are added in normal paths. **No duplicate line number exists within or across static constructor/261/original sets for any state** (per-room check across all eight states). Constructor key positions also do not overlap regular/261/original positions. They become candidates only through 260 transfer; 260 runs when key or doors checkbox on. `enemiesDropKeyItemsCheckBox` ON vs OFF changes timing and `LastRegularItaEntry` for r216/r221/r228 (and order for r31b's 36): ON positions in constructor lists before 260/269; OFF positions for those four added only at 254 after 269, and r216/r221/r228 entries above smaller max use local8 filtered-ammo pool in 258. r31b max stays 600, but line 36 moves from constructor regular (available to earlier key/sold placements) to 254 merge (not available to 269).

### 6.5 254 / 278 / 279 / 280 and enemy entry files

- **254** (`MergeOriginalEnemyEntries`): logs header (`\nINFO: Merging Original Enemy Drop Entries (Unconditional).`), current count 0; iterates `ItaLists.OriginalEnemyItaEntries`; `TryGetValue` roomMap missing logs `\tWARNING: Room '<name>' found in ItaLists.OriginalEnemyItaEntries but not in roomMap.` and skips; present room: copies `room.ItaEntriesList` into `existingEntries`, computes `positions.Where(o => !existingEntries.Contains(o)).ToList()` (lambda 840), if any `room.ItaEntriesList.AddRange(list)`, adds count to total, logs `\t-> Added <count> original enemy drop slots to <FileName>.`; finally logs total and blank line. No RNG/write/checkbox gate. Dedups only against snapshot at that moment; no dedup within original list or later lists.
- **278** (`MergePreKeyRandoEntries`): early returns/logs if `isEnemiesDropKeyItemsEnabled` false. For each room: lowercases FileName; if doors enabled and `DoorRandoContext.AllRooms` lacks lower name skip; if static `ENEMY_DROP_WHITELIST` lacks lower name skip; parses `EnemyKeyItemEntriesPath/<room.FileName>.txt` with global `ItaRoomLoader.ParseRoomFile` (775: `ReadLines` → `Select(Trim)` → `Where(!IsNullOrWhiteSpace)` → `Select(int.Parse)` → `ToList`, lambdas 872–874; three catch handlers return empty list). If nonempty (`Any`, MethodSpec12) adds same list to both `room.ItaEntriesList` and `room.get_SecondaryOffsetsUsed()` (`006E–008C`). No dedup against existing list/list self; no RNG.
- **279** (`MergePostKeyRandoEntries`): logs header/blank at end; for each room ignores computed `FileName.ToLower()` and `ItaEntriesList.Count` results (popped), parses `EnemyRegularItemEntriesPath/<room.FileName>.txt` via 775; if entries any: if `!isEnemiesDropKeyItemsEnabled` → `room.ItaEntriesList.AddRange(entries)` unfiltered (no SecondaryOffsetsUsed filter, no dedup); if enabled → builds `HashSet<int>` from `SecondaryOffsetsUsed` (`008B–00AC`), lambda 853 keeps entries whose offset is not in set, then if nonempty `AddRange(filtered)`; does not update SecondaryOffsetsUsed or dedup against ItaEntriesList/OriginalEnemy. No door/Exclusions whitelist check; called unconditionally.
- **280 / 471**: `LoadEnemyDropWhitelistFromFile` reads `MainItemRandomizerPath + "Exclusions.txt"` (`./Tools/ItemRandomizerData/` from 191), returns empty `HashSet<string>` if missing; `File.ReadLines` wrapped in try/catch that swallows exceptions and returns accumulated set. Trims lines, skips null/empty, checks `line.Equals("[ROOM_WHITELIST]", StringComparison.OrdinalIgnoreCase)` (value 5); ignores nonempty lines before marker; after marker, on the **first nonempty line** splits `,` `RemoveEmptyEntries`, trims/lowercases via lambda 826, constructs `HashSet<string>`, stores result and jumps to loop end (`009A br 00A4`), so later lines ignored. If no marker, empty set. `471` `.cctor` (`0000–0005`) runs 280 once per process; static field not reloaded by later generations. Shipped `Exclusions.txt` ends with `[ROOM_WHITELIST]\r\nr100,r103,r107,r105,r109,r11a,r111,r113,r201,r20f,r216,r218,r225,r21a,r303,r326,r330` (no trailing newline observed; last line parsed). Missing/empty/short file → empty whitelist, 278 skips every room even with enemy-drop on; 279 unaffected.
- **Dual Exclusions use:** 213 also reads `exclusions.txt` (lowercase literal; Windows matches `Exclusions.txt`) for ESL filtering: defaults then sections `[BYTE_01]`, `[BYTE_02]`, `[TWO_BYTE_GROUPS]`, `[BYTE_00_EXCLUSION]`, `[ROOM_WHITELIST]`; shipped file has global include list 27 byte1 values (`0x11,0x12,0x13,0x14,0x15,0x16,0x17,0x19,0x1A,0x1B,0x1C,0x1D,0x1E,0x1F,0x20,0x41,0x44,0x22,0x26,0x2C,0x2D,0x35,0x36,0x3A,0x3C,0x39,0x3F`), byte2 exclusion `0x06`, pair exclusions `0x3500,0x3801,0x3802,0x3901,0x3A00,0x123F,0x1E3F`, byte0 requirement `0`, and same 17-room whitelist. 213 parses all room-whitelist tokens across lines; 280 only first line. Do not conflate ESL byte filter with room whitelist used by 278.
- **276 enemy-list generation:** for each active room, if secondary dump missing logs `\tWARNING: Secondary dump not found for <FileName>. Skipping merge.` and continues (no definitive/enemy files written for that room; stale files may remain); otherwise reads secondary/main lines, counts via 273 (`FirstOrDefault(lines, line => line.StartsWith("ItemDataCount"))`, lambda 823, if null 0, else split `=`, take last, Trim, `int.TryParse`); if `mainCount <= secondaryCount`, `File.Copy(secondaryPath, definitivePath, true)` logs; if `mainCount > secondaryCount`, builds `seenOffsets` set from non-null `GetEnemyOffsetFromHeader` on secondary lines (274 regex `# Item Data \d+ - New ITA entry linked to enemy offset: (0x[0-9A-Fa-f]+)`, unanchored), finds first main line whose Trim starts with `"# Item Data " + secondaryCount` (lambda 851; `StartsWith` can match longer count, e.g. 1 vs 10; `-1` logs error/skip room/no write); builds result starting `ItemDataCount = PLACEHOLDER`, secondaryLines.Skip(1), empty line, then walks main from that index, flushing blocks headed `# Item Data` when block nonempty and lastOffset != null and not in seenOffsets (add block) or in seenOffsets (removed++); blocks with lastOffset null dropped without incrementing removed; non-header lines appended only while block nonempty; final block flushed; new count = mainCount - removed; `resultLines[0] = "ItemDataCount = " + newCount`; logs `\t-> Created Definitive Dump for <FileName> with <newCount> entries (Removed <removed> duplicates).` and `File.WriteAllLines`. Then `regularPositions = ExtractItemNumberPositions(definitiveLines)` (275: scans lines; when header matches 274, inner j starts i+1, stops at first trimmed `ItemNumber =` adding zero-based j, or at next trimmed `# Item Data`; returns zero-based; 276 lambdas 824 add +1) writes `EnemyRegularItemEntries/<room>.txt` one decimal 1-based per line; `keyPositions = ExtractItemNumberPositions(secondaryLines)` (**secondary lines, not definitive**) writes `EnemyKeyItemEntries/<room>.txt` (lambda 825 +1). Per-room exceptions caught and logged `\tFATAL ERROR merging <FileName>: <message>`, loop continues. No `Random` calls in 254/261/266/273–280/775; 257 only for non-fixed IDs; 263 one draw/call; 258 ticket/index/amount/aura; 269/270 room/entry draws; 255/256 as above.
- **Duplicate mechanics:** because 278/279 files are parsed line lists with no dedup, duplicates can enter from a file containing a line twice, or overlap with constructor/261/original lists (e.g., 278 adds entries before 254; 254 will dedup original entries against existing snapshot, but 278's own duplicates remain; 279 unfiltered can overlap anything). 258's duplicate consequence is §4.4; 270 key placement with duplicate line numbers: 266 occupancy after first failure/success causes retry/removal behavior in 270's loop, consuming extra room/entry draws; no duplicate text write. Static sets alone cannot create duplicates.
- **Unexplained ranged settings / static list files:** `Tools/DoorRandomizerData/AllUsedRoomList.txt` (shipped 67 lines) and `MainPathRooms.txt` (shipped 25 lines) are sample lists; when doors ON, 360 writes used-room/segment files during its run (180/182), so 262 reads runtime files, not proof the shipped lists are used. `PathSegments` shipped has 11 files; 260 loads 9 names. These are PC static/runtime files, no GC mapping.

## 7. Parsers, repack, helpers and method 62

### 7.1 209–230 and 227 summary (details in ITA parser page)

The full static trace is in [ITA parser](pc-build-b-ita-parser.md). Reconciled boundaries and gaps:

- **Paths/config:** `Globals` 191 sets `MainItemRandomizerPath = "./Tools/ItemRandomizerData/"`; all parser inputs/outputs resolve under it after 262 sets cwd (`MainItemRandomizerPath`). `ItemOptions.txt` shipped 6 data lines: `RandomItemIds=0x46`, `ItemSelectionMode=0`, `RandomAmountRange=0,1`, `AuraTypes=0x03`, `FolderNameMode=1`, `BatchMode=1` (comments say amount "from 0 to x" but IL static counter `local13` starts 1 and increments per new block; first block amount 1). Missing/incomplete config falls back partially (catch does not reset locals); shipped `FolderNameMode=1` nested output dirs; `BatchMode=1` skips the `Console.ReadLine` overwrite prompt.
- **ESL exclusion/whitelist:** 213 defaults include byte1 24 (`0x18`), exclude byte2 6 (`0x06`), pair `0x3901`, required byte0 0; file exists path clears three sets and parses all sections; inner `FormatException` skips invalid token; outer `Exception` resets sets/defaults but leaves already-added `RoomWhitelist` entries; `ShouldExcludeEnemy` 214 checks null/short, required byte0, include byte1, exclude byte2, pair; `IsRoomWhitelisted` 215 uses `(StageId*256)|RoomId`; `GetRoomKey` 211 formats `R<stage:X><room:X2>`. `216` scans 32-byte records; `217`/`218` write strict files only into `StrictEslOutputs` (not read by 262); no catch in 217. Missing `Exclusions.txt`/`exclusions.txt` gives defaults; on case-sensitive FS literal `"exclusions.txt"` differs from shipped `Exclusions.txt`; Windows case-insensitive assumption unobserved.
- **224 Start:** order `LoadConfig` (210), `LoadExclusionsFromFile("exclusions.txt")` (213), truncates `ItaParserLog.txt` after config/exclusion logs, checks `YourESLFiles`/`YourITAFiles` dirs, creates 5 output dirs, overwrite prompt/batch mode, builds 156 criteria (stage 1–3, room 0–51), `ProcessEslDirectory` (217), primary dedup (HashSet per room, counts collisions), secondary selection (strict list when present else empty), `Directory.GetFiles("YourITAFiles","r*.txt")` unsorted, primary pass and secondary pass copy + `ModifyItaFile` (223), writes offset files via 743/744, logs complete. It catches only offset-file write exceptions (`Exception` around each write), not copy/modify exceptions.
- **223 ModifyItaFile:** scans existing blocks for `AppearanceType = 0x1` and parseable `ETS_ID`; builds missing block set from ESL byte offsets `/ 32` (signed division), sorted ascending; item ID from config mode (mode 1 random ID `Next(RandomItemIds.Count)` if count>1 else first/default 70; else default/first), amount (mode 1 `Next(range.Item1, range.Item2+1)` upper inclusive; else local13 starting 1), aura (AuraSetting==1 && AuraTypes.Count>1 → `Next(count)` else default/first 3); template `String.Format` args [ItemDataCount, DataBlockIndex, ETS_ID, Amount, ItemNumber, AuraType, enemy byte offset X4]; line number formula `lines.Count+2 + k*LinesPerBlock + RelativeItemNumberLine`; rewrites first `ItemDataCount` and `# Item Data ` headers (index0 header not renumbered), drops trailing whitespace-only lines; uses separate static `ItaModifier.Random` (parameterless created in 222), not `rndInst`; shipped config has ItemSelectionMode=0 and one aura type → **no draws** in 223. Template 222 requires marker `ItemNumber = 0x{4}`, shipped template 1168 bytes 46 CRLF lines → `LinesPerBlock=47`, `RelativeItemNumberLine=33`; missing/marker errors throw.
- **227 ProcessAndCopyItaFiles:** status text; creates `Process` with working directory full `FinalItaOutputPath`, file `ITA_Repack.bat`, no arguments, `UseShellExecute=false`, minimized; deletes root `*.ITA`; starts batch (no catch); sleeps 15*allRoomList.Count ms; polls root `*.ITA` count against allRoomList.Count with 50 ms sleep (`->` equality exits; `>=` exits on next `brtrue` branch after logging negative remaining; `<` loops forever — **no timeout**); sleeps 100 ms; `CloseMainWindow` (no kill/dispose); dead list of room full paths built via `GetFullItaPath`; logs `Repacking/copying:`; for each room computes id, copies `FinalItaOutputPath+id+".ITA"` → `DataPath+room.FileName+"/0000.ITA"` (overwrite true), creates directory; logs copied count. External tool `ITA_Repack.bat` (`RE4UHD_ITA_Tool.exe -p`) and polling outcome unobserved; shipped `ItaFinalOutput` has 107 sample `.ITA` and 107 `r???_???` dirs.
- **229/230 legacy:** `RE4RND_v2.ItaRoomLoader.ParseRoomFile`/`LoadRoomEntries` have no direct caller in 873 bodies; distinct from global `ItaRoomLoader.ParseRoomFile` (775) used by 278/279. `264 GetMainOffsetsFilePath`, `265 GetSecondaryOffsetsFilePath` no direct caller. `281` no direct caller.
- **209–230/227 unresolved ledger:** external tool behavior, filesystem enumeration/case, prompt/Console behavior, `Directory.GetFiles(...)[0]` missing match (`267` uses SearchOption AllDirectories `(SearchOption)1` and `[0]`), duplicate/multiple-match order, `ToDictionary` duplicate, stale `DefinitiveItaDumpPath`/`Enemy*EntryPath`/`StrictEslOutputs` files after partial runs, and all runtime paths not observed.

### 7.2 273–283 helper ledger

| Row / method | Exact behavior | Unresolved / branch caveat |
|---|---|---|
| 273 `GetItemCountFromDump` | first line `StartsWith("ItemDataCount")` via lambda 823 (no Trim); null→0; split `=`, `Last()`, `Trim()`, `int.TryParse`; fail→0 | no observed malformed dump; no Trim on header match |
| 274 `GetEnemyOffsetFromHeader` | `Regex.Match(header, "# Item Data \\d+ - New ITA entry linked to enemy offset: (0x[0-9A-Fa-f]+)")`; no match → null; returns group 1 | unanchored regex; a line containing extra text still matches |
| 275 `ExtractItemNumberPositions` | scans 0-based i; on header match scans j=i+1; adds first trimmed `ItemNumber =` index j (0-based) and stops; stops at next trimmed `# Item Data` without adding; returns list of 0-based indices | caller 276 adds +1; malformed header without ItemNumber yields no position |
| 276 `GenerateDefinitiveItaDumps` | full logic in §6.5 | prefix ambiguity on `# Item Data <count>`; count comparison copy branch; stale file risk; per-room catch continues |
| 277 `LoadRoomItaTextDump` | id = `GetItaFileName(room.FileName).Substring(len-12,8)`; path `DefinitiveItaDumpPath/<id>.txt`; `File.ReadAllLines`; `FileNotFoundException` wrapped as new `Exception` with FATAL message; other exceptions propagate | `GetItaFileName` itself can throw if no match/dir missing; stale file masks missing definitive |
| 278 `MergePreKeyRandoEntries` | §6.5 | no dedup; door/whitelist order; first-line whitelist parser |
| 279 `MergePostKeyRandoEntries` | §6.5 | no dedup; unchecked unfiltered; filtered only against SecondaryOffsetsUsed |
| 280 `LoadEnemyDropWhitelistFromFile` | §6.5 | first nonempty line only; static cctor once; swallows read exceptions |
| 281 `ManuallyPlaceItem` | §5.5 | unreferenced direct; no occupancy check |
| 282 `GetPathRestrictedTargetRooms` | §5.3 | empty target return log; target fallback `[target]`; order-dependent target list |
| 283 `UpdateAmmoDrops` | §8.3 | HandCannonI name mismatch; null name returns at 02F3; unknown names no add |
| 257/263/266/267/268 | covered in §4/§5 | 267 SearchOption=1 AllDirectories, `[0]`; 268 wrapper |

### 7.3 Method 62 `ProcessFilesAndRepack` (decoded for this page)

Method 62 is a **door AEV** repack, not item ITA repack. Full decoded trace saved at `$HARNESS_SCRATCH/b-62.il` (174 lines). It is called only by 360 at `0341`; call-sites map confirms no other direct caller. Order:

1. Writes `Starting file processing and repacking...` to stdout; local0 = `GetCurrentDirectory() + "\\ShuffledRooms"`, local1 = `GetFullPath(".\\..\\..\\..\\BIO4\\Data\\")` (360 changed cwd to DoorRandoPath before this call).
2. Prints `Moving .txt files into individual folders...`; calls `Directory.GetFiles(local0, "*.txt")`; for each file, takes filename without extension, creates `local0\<stem>` if missing, and moves the txt from `local0` into `local0\<stem>\<filename>` (`GetFileName` + `Combine`).
3. Prints `Executing AEV Tool. Please wait...`; builds FileName by combining `local0` with `RE4UHD_AEV_Tool.exe` (`local2`); creates a `Process` (`local5`), sets `WindowStyle=2` (minimized), `UseShellExecute=false`, `CreateNoWindow=false`, `WorkingDirectory=local0`, `Arguments="-p"`, FileName=local2; calls `Start()` (no arguments beyond `-p`) and discards result. Reads `Directory.GetDirectories(local0)` length into local4; then loops: `Sleep(200)` and compares `Directory.GetFiles(local0,"*.AEV").Length` against the directory count; if fewer, loops again (`011F–013A`), **no timeout** and no fresh directory refresh. On exit prints `AEV processing has finished and the window is closed.`
4. Prints `Organizing generated AEV files...`; for each `*.AEV` file in `local0`, takes the substring before the first `_` (or full name if no `_`; `IndexOf('_')` result passed to `Substring(0, index)`), creates `local1\<folder>` if missing, copies the AEV to `local1\<folder>\0000.AEV` with overwrite true; kills the process (`Kill` at `01E2`); prints `All tasks completed successfully!`. No item/ITA files and no shared RNG draws.

Unresolved: external `RE4UHD_AEV_Tool.exe -p` semantics/outputs, whether `IndexOf('_')` can be -1 (`Substring(0,-1)` would throw; filenames likely contain `_`), the polling count outcome, exact `Kill` behavior, and `360:0346–034B`'s conditional `Environment.Exit(1)` after 62 (door-stage condition not traced here; refer door docs). 62 returns no value; its exceptions propagate to 360's try/catch around the door stage (which displays `Error when attempting to swap doors:` and returns to 362 to continue to 356/262).

## 8. Player weapon/shop interactions feeding items

### 8.1 `RandomizeInventory` (352) and `SelectItemReplacement` (351)

- 352 signature `(rndInst, sw, ref StartingWeapon1, ref StartingWeapon2, ref StartingAttacheCase)` (`param_names.py 352`). Called unconditionally by 362; writes out params only when `randomInventoryCheckBox.Checked` true. When false, caller's initialized `HandgunI`/`ShotgunI`/`AttacheCaseS` values flow through: 362 stores `StartingWeapon1=HandgunI`, `StartingWeapon2=ShotgunI`; 258 still consumes these in bonus-ammo loop, so Handgun/Shotgun ammo additions occur even with inventory randomization off if item randomization and bonus ammo are on.
- Case selection runs before the checkbox (`00C`–`00B1`): switch on `attacheCaseSizeComboBox.SelectedIndex`: 0 → draw `Next(1,100)` (1–49 M, 50–98 L, 99 XL; S impossible; probabilities 49/99, 49/99, 1/99), indices 1–4 select S/M/L/XL; then seek `0x307CED` and write case `ItemID`; log. So default profile index 0 consumes one shared draw even when inventory randomization is off.
- Inside checkbox true (`00E5` onward): builds 6-supply list `[Egg1,Egg2,Egg3,FlashGrenade,HandGrenade,IncendiaryGrenade]`; builds checked weapon pool from `AllWeapons` indices according to `weaponPoolCheckedListBox`; if pool contains `MatildaI`, `HandCannonI`, or `ChicagoTWI`, calls 353 to write six fixed 8-byte payloads at PC offsets (merchant audit page); builds forced-handgun pools; early pick draws `Next(0,2)` for supply; first weapon draw/gates; second slot draws `Next(0,5)` always and uses `startingWeaponsChanceTrackBar` switch; calls 351 twice (`0837` for slot1, `08A6` for slot2) to choose companion item+amount; writes PC offsets `0x307D21/0x307D28/0x307D3B/0x307D3D/0x307D46/0x307D48` etc. Exact branch table and formulas in [starting case](pc-build-b-starting-case.md).
- 351 signature `(rndInst, weapon, ref amount, grenadeHealingItemList)` returns companion `Item`: defaults amount=1; always draws coin `Next(0,2)` before dispatch; table in starting-case page: Handgun/Red9/TMP may pick stock/silencer on coin 0 else ammo by tens; Shotgun 10–25 by fives; Matilda/Punisher/Blacktail 60–110 tens; Rifle/Semi-auto 10–35 fives; Broken Butterfly/Killer7 15–35 fives; Mine Thrower/HandCannon 20 or 30; unknown/null picks uniform from supplied fallback list (six supplies) and amount 1. These are PC executable inventory writes, not GC items. Full aggregate RNG count remains branch-dependent/unobserved.
- 352/351 write companions and starting case to PC offsets; `StartingWeapon1/2` static fields are the only outputs 258 sees.

### 8.2 `RandomizeMerchant` (350) and `soldWeaponList`

Signature `(rndInst, sw, startingWeapon1, startingWeapon2, startingAttacheCase, ref List<Item> soldWeaponList)` (param_names 350). Called unconditionally by 362 at `0265`.

- Fixed byte writes at `0122–0195` (offsets `0x811CC0` 8 bytes FF plus zeros, `0x811CE1` `00 01 00`, `0x811960` 8 bytes FF plus zeros) happen even when stock randomization off.
- Stock loop is gated by `randomizeMerchantStockCheckBox` at `019B`: false jumps to `07CC`, skipping `033A–07BC`; true executes:
  - `0333–0341`: creates new empty `List<Item>` and stores it through `soldWeaponList` ref (`ldarg.s6; newobj; stind.ref`) — resets even though 362 allocated an empty list.
  - `0342–03C3`: selects attache-case upgrade list local9 based on `startingAttacheCase.Name` (`Attache Case S` → M,L,XL; M → L,XL; L → XL; other → empty).
  - Loop over shop records (`local7` list; A_R104, B_R102, C.. etc) at `03D4–07B7`; per record logs room; first slot:
    - A_R104 (`0418`): `local12 = startingWeapon1`; calls 349 with offset `0x811950`; adds to soldWeaponList if not already (`0446–0457`, uses Contains); removes from weapon pool local8 if present (`045C–0465`).
    - B_R102 (`0426`): same startingWeapon1, 349 offset `0x811968`; adds to soldWeaponList if not contained; removes from local8. Since A_R104 runs first, list gets one copy.
    - other rooms: first-slot gate `Next(0, 15 - 4*newWeaponChanceTrackBar.Value)` at `04A4–04B1`; if result <2 and pool local8.Count>0 (`04B8–04C5`) pick uniform index `Next(0,pool.Count)` (`04C9–04D2`), add selected weapon to soldWeaponList if absent (`04DE–04EF`), remove from local8 (`04F4–04FD`); otherwise call 348 helper (`0500–050B`) and assign local12 (not added to soldWeaponList).
    - Writes selected item ID one byte at record offset+0 (`0518–0520`), adds `local12.Name` to local6 log names (`0525–052E`); advances offset 8; increments slot index local16 starting at 1 (`0539–053A`, loop `075B–0764` while `< record.itemAmount`).
  - Later slots (`0541–075F`):
    - A_R104: slot index1 (`057D...`) local12=startingWeapon2; if pool local8 contains it remove; **unconditionally Add to soldWeaponList** (`0596–059B`); 349 offset `0x811958`. Slot index2: if `randomizeItemsCheckBox.Checked == false` local12=ShotgunI, remove from local8 if present, 349 offset `0x811980`; if checked calls 348 helper (no 349/Shotgun). Other slots call 348 helper.
    - B_R102: slot index1 local12=startingWeapon2; remove from local8 if present; **unconditionally Add to soldWeaponList** (`0640–0645`) → second copy when both A/B processed; 349 offset `0x811970`. Slot index2 same Shotgun-vs-helper branch with offset `0x811980`. Other slots helper.
    - all other records: slot index1 has gate `Next(0, 5 - s)` (`06C1–06D0`); if result <2 and local9 case list Count>0 pick/remove case upgrade (`06DC–070A`); else helper (`070D–0718`); slots >1 call helper (`071C–0727`). Case/helper picks are not added to soldWeaponList (only weapon selections from first slot/A-B slots are).
    - Each slot writes ItemID at record offset, adds Name to local6 log, advances 8.
  - After loop: sorts local6 names (`0769–076B`) for logging only, not shelf order.
- Price section after `07CC` (through stream close) runs regardless of stock checkbox and is gated separately by `randomWeaponPriceCheckBox` (`07D3`), `randomHerbGrenadeCheckBox` (`0A9A`), `randomAttacheCasePriceCheckBox` (`0BA3`); formulas in [merchant prices](pc-build-b-merchant-prices.md). These draws occur before 262 and change the shared RNG stream.
- 349 initial upgrades: six call sites in 350 (`0441`,`0478`,`05AA`,`05EA`,`0654`,`0694`) with offsets `0x811950`,`0x811968`,`0x811958`,`0x811980`,`0x811970`,`0x811980`; 349 does not consume RNG. Name mismatches `Riot gun` vs item name `Riot Gun`, `Hand Cannon` vs `Handcannon (Balanced)` already reported in [merchant weapon audit](pc-build-b-merchant-weapon-audit.md); note 283's comparisons differ (Riot Gun matches in 283, Hand Cannon still fails).
- 262 adds `InfraredScope` to soldWeaponList if it contains `Rifle1I` or `Rifle2I` (`038E–03B3`); `InfraredScope` adds no ammo in 283.

**Predicted soldWeaponList fixture:** `randomInventoryCheckBox=false` (StartingWeapon1=HandgunI, StartingWeapon2=ShotgunI), `randomizeItemsCheckBox=true`, `randomizeMerchantStockCheckBox=true`, `weaponPoolCheckedListBox` all unchecked: stock loop resets list; A_R104 first adds Handgun; B_R102 first Contains skips; A_R104 slot1 adds Shotgun; B_R102 slot1 adds Shotgun; generic first-slot gates fail/helper or pool empty so no weapon added; case slot1 pick or helper not added; slot2 helper because items on. Result `[Handgun, Shotgun, Shotgun]` (order `Handgun, Shotgun, Shotgun`; helper names only in log). Then 258 local2 with `bonusAmmoChanceCheckBox=true`, V=3 adds 3×HandgunAmmo + 6×ShotgunShells from starting weapons, then sold list adds 1×HandgunAmmo + 2×ShotgunShells for Handgun + 2×ShotgunShells for each of two Shotgun entries = 4×HandgunAmmo + 10×ShotgunShells total (assuming no other pool additions). With bonus checkbox off → 1×HandgunAmmo + 4×ShotgunShells; with stock checkbox off → list empty and only bonus entries (3 HandgunAmmo + 6 ShotgunShells); with both off local2 remains empty and 258 adds `TreasureBoxS` once at `0390–0395`. This is instruction-predicted, not an observed seed.

### 8.3 `UpdateAmmoDrops` (283) exact dispatch and name mismatch

IL `0000–02F3`; reads `newWeapon.Name` (`ldfld` at 0001? null returns at 02F3); switches on name length, checks chars, validates exact names with `String.op_Equality` (`00C0–01C1`), adds via `ammoList.Add` (4 list refs, counts):

| Exact `Name` compared | Added |
|---|---|
| `Handgun`, `Matilda`, `Red 9`, `Blacktail`, `Punisher` | 1× `HandgunAmmo` |
| `Shotgun`, `Striker`, `Riot Gun` | 2× `ShotgunShells` |
| `TMP` | 5× `TMPAmmo` |
| `Killer 7`, `Broken Butterfly` | 3× `MagnumAmmo` |
| `Mine Thrower` | 4× `MineThrowerAmmo` |
| `Rifle`, `Semi-auto Rifle` | 2× `RifleAmmo` |
| `Hand Cannon` | 3× `HandCannonAmmo` |
| `Chicago Typewriter` | 4× `ChicagoTWAmmo` |
| any other / null | none (null returns at 02F3) |

**Predicted mismatch:** item descriptor `HandCannonI` PC name is `Handcannon (Balanced)` per [item data](pc-build-b-item-data.md); it does not equal `Hand Cannon`, so 283 adds nothing for a starting/sold Hand Cannon (bonus loop still calls 283 V times as non-magnum, each a no-op). Conversely `RiotGunI` PC name is `Riot Gun`, matching 283 (unlike 349). `BrokenButterflyI`/`Killer7I` are the only `IsMagnum` references (771 `Contains`, default reference equality; no `Equals` override in 766–772). No `Random` call in 283.

### 8.4 `SetExtraOptions` (356) player-option interaction

356 writes fixed PC bytes and branches on `randomizeItemsCheckBox` at `007D`: if true seeks `0x81220E` (`8462862`) and writes byte `1` (`0089–0099`); if false skips. That address equals `DirtyPearlPendant` PriceOffset in item-data; whether this enables an item patch or overlaps a price field is unresolved. 356 has no RNG. Other 356 branches (player options) are documented in [player options](pc-build-b-player-options.md).

## 9. Shared RNG order and counts

The generation uses one `System.Random` created from seed (362 local1) except where noted. Order for a full item run (doors + items + inventory + stock + upgrades all on):

1. **362**: automatic seed draw (`Next(10000000,100000000)`) only on a separate unseeded generator if `seedHashCheckBox` off; then `GlobalLuck = Next(0,2)` always on seeded generator. No other 362 `Next` sites (verified `ann-362.txt`).
2. **344/346** (if checkboxes on): their draws; not enumerated here (see enemy pages).
3. **352**: case `Next(1,100)` if case index 0 (even inventory off); if inventory on: supply early `Next(0,2)`; first-weapon pool draw/gate; second-slot `Next(0,5)` and chosen pool draw; 351 twice (one coin each + branch draws). Full branch count depends on settings/pools.
4. **350**: if stock on: first-slot gate `Next(0,15-4*s)` per non-A/B record, optional pool index draw, slot1 gate `Next(0,5-s)` per non-A/B record, optional case index draw; every `GetNextGrenadeOrHealingItem` call (348) draws one range roll plus one index draw (plus one extra index draw if roll 46–50 and misc list nonempty); price writers add draws when their checkboxes on (weapon price loop per weapon/Chicago, supply loop, three case draws). If stock off: no stock draws; price draws still occur if price boxes on.
5. **347** (if firepower/capacity branches): upgrade draws; exact counts in firepower/capacity pages.
6. **360** (if doors on): `Next(3, N/2)` at `0129` and `Next(0,100000000)` at `0136` on shared generator; then creates its own `Random(seed)` at `02A7` for door algorithm (not shared). No door draws when doors off.
7. **356**: no RNG.
8. **262 → 224 parser**: `ItaModifier.Random` is a separate static parameterless Random; 223 draws only if `ItemSelectionMode == 1 && RandomItemIds.Count > 1` (ID), or `ItemSelectionMode == 1` (amount), or `AuraSetting == 1 && AuraTypes.Count > 1` (aura; AuraSetting set iff AuraTypes.Count>1). Shipped `ItemOptions.txt` has mode 0 and one aura type → no parser draws. File order from `Directory.GetFiles("YourITAFiles","r*.txt")` is unsorted if draws were enabled.
9. **262 → 260** (if key or doors checkbox): key groups call 269/270; every key item placement draws room index and entry index per attempt; retries after occupied/empty rooms draw again; Rocket Launcher `Next(0,2)` at `1392`; yellow herbs copies call 270 per copy; manual jewels 263 each draw **one** `Next(0,13)` or `Next(0,11)` for r22c before roomMap/bounds checks: 8 unconditional jewel calls + 1 conditional r20e call (normal state r20e Contains false → 8 draws; if true 9). No draws in 259/261/254/278/279/280/281/282/276.
10. **262 → 269 sold weapons**: 269/270 draw room/entry per placement of each sold weapon; retries draw again; if `soldWeaponList` empty no draws; 262 does not use `enemiesDropKeyItemsChecked` arg.
11. **258**: for each sorted snapshot entry (except buffer-skipped): 255 draws ticket always, optional index draw if eligible list nonempty; 256 draws amount if ID in ammo table or ID120 (always) or ID113 with P>0; 257 draws aura only if ID outside fixed table; 266 failure consumes those draws too; duplicate second occurrence consumes all draws again; 258 has no draws for empty rooms. Exact number is candidate-count and branch dependent; no fixed total.
12. **227/62 external tools** are launched outside managed RNG; no managed draws after 258.

Unresolved RNG accounting: complete aggregate draw count across 344/346/347/350/352/351 is not enumerated in this page (branch-dependent and partly documented in other pages); no observed seed baseline exists to compare stream positions. All `.NET Random.Next` semantics (`Next(0,0)`, inclusive/exclusive bounds, consumption on count 1) are assumed standard and not runtime-verified on Windows.

## 10. Explicit unresolved facts and branch ledger

No item below is claimed resolved by this page. All are static-IL predictions; none was executed on Windows/PC, Android, or GameCube.

| Method/area | Unresolved method/branch or fact | Reason / evidence boundary |
|---|---|---|
| Whole pipeline | No observed PC seed run, no PC runtime output, no Android/GC playthrough; all branches/RNG/file outcomes are instruction predictions | `Seedlogs/` empty; shipped `Tools/ItemRandomizerData` directories are sample intermediates; no Windows execution in scope |
| 224/223 parser | `ItemOptions.txt` missing/incomplete fallback, `Console.ReadLine` overwrite prompt, batch mode behavior, `Directory.GetFiles` unsorted order, trailing-blank-line line-number drift, `FormatException`/`OverflowException` distinctions, `ItaModifier.Random` draw order if random mode enabled, external `ItaTemplate.txt` changes | Not executed; shipped config uses mode0/aura1 so no draws; file-system/template runtime unverified |
| 227/62 external tools | `ITA_Repack.bat`/`RE4UHD_ITA_Tool.exe -p` packing, output counts, polling timeout/hang, `CloseMainWindow`; `RE4UHD_AEV_Tool.exe -p` output/behavior, 62 polling count and exit conditions; `360:0346–034B` `Environment.Exit(1)` condition | Native/external executables not in managed IL; process behavior unobserved; 360 exit condition belongs to door slice |
| 209–230/775/229/230 | 213/214/215/216/217/218/220/221/222/223/224 detailed branches only static; 229/230 legacy unreferenced; 264/265 unreferenced; stale `StrictEslOutputs`/definitive/enemy files across runs; case-sensitive `"exclusions.txt"` literal vs shipped `Exclusions.txt` | No PC run; no filesystem behavior observed; stale files depend on prior directory contents |
| 253 | Conditional room variant selection, r40e last-position addition, OriginalEnemy four conditional entries, stale `OriginalEnemyItaEntries`/`OccupiedItaEntries` on second in-process call (Dictionary.Add would throw) | Static IL; normal GUI closes form at 362:04D4, so repeated call only via programmatic/in-process path |
| 254 | Dedup only versus current snapshot; no dedup inside original lists; static sets disjoint checked but runtime external entries can overlap | Static IL; no runtime dump lists |
| 255 | Empty consumable/type lists direct-call exception (`Next(0,0)` then `get_Item(0)`); ticket overlap 45–47; no `weaponList` read | Static IL; normal 258 nonempty lists; no observed exception |
| 256 | Slider min/max not decoded; `Next(0,0)` for P=0 TreasureBoxS and M=0 ammo assumed .NET returns 0; P=1 ranges; `GoldBars` vs `TreasureBoxS` | No runtime; .NET semantics assumed |
| 257 | ID 114 (`0x72`) fixed aura 6 has no descriptor among 130 item IDs; purpose unknown | Only literal branch in 257; item-data 130 descriptors |
| 258 | Buffer guard off-by-one (`N+4` write vs `N+3 < len`), duplicate snapshot draw/conflict, no retry, dead `weaponList` duplicate branch, `TreasureBoxS` filtered-pool fallback, no catch, buffer-skipped entries removed from live list without text restore | Static IL; truncated dump/duplicate input not observed; `weaponList` local7 write scan only 0280 |
| 258/266 | Missing OccupiedItaEntries tracker returns false but 258 labels pre-occupied conflict; no bounds check in 266; 258 sorts and snapshots before live removals; live removals do not alter the snapshot | Static IL; no runtime exception observation |
| 259/269 | First-item `KeyUsedAtRoom` override only when door context enabled; later items ignored; empty target adds all item `Name`s to static `ExcludedKeyItems` which is never cleared; `KeyUsedAtRoom` first matching for log; case/string comparisons | Static IL; repeated in-process calls could accumulate exclusions (no clear site found) |
| 260 | `PantherPiece` descriptor never passed or referenced outside 772; r31c group only `[SerpentPiece,EaglePiece]`; `r40e` path file loaded then popped; Plaga target `AllRooms` stale across runs; yellow-herb warning branch unreachable as written; `roomMap[name]` unguarded; 270 array of 14 static key refs built then popped (purpose unresolved/dead) | Static IL; no runtime to tell if Panther is intentional omission or later script fix |
| 263 | No occupancy/list update; `r31c:83` jewel can be overwritten by later item or overwrite earlier key occupancy; `r20e:36` conditional predicted dead in normal state; draw before roomMap check; no runtime evidence of resulting seed state | Static IL; sequence predicted only |
| 270 | `ItaTextDump[entry-34]` no bounds guard; `New ITA entry` header check; YellowHerb special aura; retry loop and empty-room-removal branch skips critical log then next item exits; no sort; current list order; 266 false retries indefinitely until resources exhausted or success | Static IL; no runtime exception/hang observed |
| 273–283 | 276 `StartsWith` prefix ambiguity, mainCount<=secondary copy branch, missing header skip, stale files; 273 no Trim on filter; 274/275 line index quirks; 277 exceptions; 278/279 no dedup; 280 only first line after marker + cctor once + swallowed exceptions; 281 unreferenced; 283 HandCannon name mismatch | Static IL; all file/dump edge cases unexecuted |
| 282/271/272 | 282 empty target log/fallback; `Distinct`/hash ordering not portable; 271 missing file returns empty/no log; 272 shared prefix empty; AllRooms/MainPathRooms static persistence; path segment contents are shipped samples | Static IL + shipped sample files; no PC run |
| 350/352/351/348/353/349 | Complete aggregate RNG count across branches unresolved; 350 soldWeaponList duplicate StartingWeapon2 effect; 349 name mismatches (`Riot gun`/`Hand Cannon`); 283 only `Hand Cannon` mismatch; 352 forced-empty pool predicted out-of-range; 351 branch RNG counts; 348 empty-list throw; 349/353 PC executable addresses/effect unverified; 350 fixed writes meaning unverified | Static IL; `bio4.exe` runtime not observed |
| 347/356 | Full 347 RNG count/upgrade address effects; 356 `0x81220E` byte write purpose and collision with DirtyPearlPendant price offset; `upgradePriceComboBox`/`herbGrenadePriceComboBox` UI-only in traced code | Static IL; runtime PC data not executed |
| 62/door stage | 364/360 door pipeline and 62 external AEV tool not fully traced; 62 process loop exact; `Environment.Exit(1)` branch; door failure catch behavior | Out of item slice; door pages and external tool unobserved |
| GC boundary | No G4BE08 item slot, room offset, save flag, ESL row, pickup/drop behavior, door geometry, key reachability, or playable campaign proof | Static PC IL vs USA disc survey selected matches only; see §11 and crosswalk page |

## 11. PC static placement vs PC game runtime vs GameCube reachability

- **PC static record placement:** IL predicts which PC ITA text lines receive ItemNumber/Amount/AuraType bytes in `Tools/ItemRandomizerData/...` copies, which PC ESL records are scanned, and which PC executable/file offsets are written. It does not prove that the PC game loads those records, that a pickup is collectible, that a door works, or that a key precedes its lock.
- **PC game runtime:** not observed. All outcomes (file order, exceptions, modal prompts, RNG values, external batch/tool output, PC executable effects) are unexecuted. No statement in this page is an observed PC seed or playthrough.
- **GameCube reachability:** separate and not demonstrated. [USA GC crosswalk](pc-build-b-gc-item-crosswalk.md) records selected static USA Disc 1 matches only: Insignia key `0x3B` at r105 slot14; Round Insignia `0x3C` at r10c slot0 and r118 slot0; Old key `0x8B` r11e slot15; Castle Gate key `0xA7` r203 slot10; Gallery key `0xA3` at r206 held slot2 and r209 slots11/15; ornaments `0x6F` r212, `0x6E` r216, Queen grail `0x7B` r21a; Dynamite `0x82` r21b and Key to Mine `0x8D` r223; Freezer `0x83` r309 slots0/3 and Emergency `0x74` r327 slot14 held. Raw GC count/ctrl/held fields are not interpreted here as runtime quantities or safe pickups; PC `KeyUsedAtRoom` strings and PC ITA lines are not GC slots/offsets; GC item/drop runtime is CE4's own code/sidecar behavior. No GC key reachability, room geometry, AEV arrival, Ashley segment, save state, or phone playability claim follows from this page.
- **Porting boundary:** keep the four concepts separate (PC key origin descriptor, PC required/target room, PC path segment, actual GC slot/flag). Keep CE4's safe activation/validation and fail-safe behavior; do not translate PC offsets or PC ITA line numbers into GC addresses or reproduce PC crash edges deliberately.

## 12. Reproduction, verification and checks

Equivalently reproducible from workspace root with this explicit nonzero-row invocation (never zero arguments/full atlas; the work used several equivalent explicit-row calls):

```sh
python3 .harness/analysis/build_b_reference.py 255 256 257 263 264 265 266 267 268 269 270 271 272 276 277 278 279 280 281 282 283 350 62
```

It asserted SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc` before decoding. Saved traces read first: see §1 list. Additional annotated scratch views created for this page: `$HARNESS_SCRATCH/ann-269.txt`, `ann-270.txt`, `ann-350.txt`, `ann-352.txt`, `ann-356.txt`, `ann-360.txt`, `ann-362.txt`, `ann-347.txt`, `ann-282.txt`, `ann-router.txt`, `ann-helpers.txt`, plus `b-62.il`, `b-helpers-named.il`, `b-items-more-named.il`, `b-350-named.il`, `b-270-269-named.il`.

Self-checks performed for this page:

- Verified `sha256sum Rnd_April_11_B/RE4_PC_Randomizer/RE4RND_v2.exe` equals the pinned hash.
- Parsed all 112 constructor calls in saved `b-253.annotated.txt` and compared room/regular/key arrays to `pc-build-b-ita-room-data.md`: 112/112 exact matches; verified five conditional room pairs and r40e final-list gate from IL.
- Re-read saved `b-260`/`ann-260` and `b-270`/`b-269`/`ann-270` for: KeyItemEntries transfer, 270 aura7/header index, retries/exhaustion, jewel calls and `PantherPiece` absence; scanned all 873 decoded method bodies for item field references (only `PantherPiece` has one reference, 772; `FullCrown`/`FullLynx` two each 263/772; all 130 item symbols have at least one reference).
- Checked all eight doors/enemiesDrop/assignment state combinations for static duplicates: zero duplicate line numbers across constructor regular+key, 261 and applicable 254 original entries; computed counts in §6.4.
- Re-read `ann-350`, `ann-352`, `ann-348` and `b-350-named` for soldWeaponList reset/add paths, startingWeapon defaults, 283 name comparisons, 348 branch ranges and 356 item-checkbox write.
- Checked relative links in this file resolve to existing files; checked UTF-8/LF/no CR and final newline with `file_info`/byte inspection. No other repository file was edited by this page's work; existing unrelated dirty files were preserved.

Unverified after this page: no PC Build B seed/output run, no Windows execution of `RE4RND_v2.exe`/`RE4UHD_ITA_Tool.exe`/`RE4UHD_AEV_Tool.exe`, no Android boot/playthrough, no GC runtime or reachability test. All remaining gaps are listed in §10.
