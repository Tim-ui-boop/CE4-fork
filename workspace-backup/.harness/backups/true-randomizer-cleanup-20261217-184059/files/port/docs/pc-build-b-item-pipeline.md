# Build B: non-key item and enemy-drop pipeline (partial slice)

Evidence: selected methods of the embedded Build B assembly after verifying the executable SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc`. This page covers MethodDef 253 only for its `OriginalEnemyItaEntries` construction, 254 `MergeOriginalEnemyEntries`, 257 `CalculateAuraType`, 261 `AddUnconditionalNonKeyEntries`, 262 `MainItemRandomizer` orchestration, 263 `ManuallyPlaceJewel` direct write, 266 `SafelyPlaceItem`, the path helpers 267/268, 273–277 dump/position helpers, 278 `MergePreKeyRandoEntries`, 279 `MergePostKeyRandoEntries`, 280 `LoadEnemyDropWhitelistFromFile`, 281 `ManuallyPlaceItem`, 283 `UpdateAmmoDrops`, the UI entry gates 362/437/438, the static constructors 193/471, and 775 `ParseRoomFile` with its relevant lambdas. It is a connected slice, **not full pipeline coverage**: conditional-key placement (259/260/269/270/271/272/282) is in [conditional key placement](pc-build-b-conditional-keys.md), and the ticket/amount rules of 255/256/258 are in [regular items](pc-build-b-regular-items.md).

Coordinates below are hexadecimal IL offsets; integer constants are decimal unless prefixed with `0x`. All statements are static predictions from IL and static field data. No PC seed run was observed (`Seedlogs/` has no captured baseline); bundled files under `Tools/ItemRandomizerData` are used only to illustrate file formats and line coordinates. GameCube runtime item/door/ESL semantics and PC-to-G4BE08 offsets remain unverified.

To reproduce the selected traces from the workspace root (explicit nonzero rows only, never zero arguments/full atlas):

```sh
python3 .harness/analysis/build_b_reference.py 193 254 257 261 262 263 266 267 268 273 274 275 276 277 278 279 280 281 283 362 437 438 471 775 823 824 825 826 840 851 853
python3 .harness/analysis/build_b_reference.py 253 772 778 779 780 872 873 874
```

## 1. Entry gates and `MainItemRandomizer` order

### `GenerateSeedButtonClick` (362) and the checkbox handlers (437/438)

- The item pipeline is called only inside the `randomizeItemsCheckBox.Checked` branch: `362:031C–0327` reads the checkbox and `brfalse` jumps to `03B1`. When it is false, `03B1–03BF` logs `Item randomization not activated.` and `MainItemRandomizer` is never called. When it is true, `0352–0366` calls MethodDef 262 with `(this, rndInst, new List<Item>(), local5, enemiesDropKeyItemsCheckBox.Checked)`. `local1` is the `System.Random`; `local5` was created empty at `00F2–00F7` and passed by address to `RandomizeMerchant` (350) at `0263`, then passed by value here as the parameter named `soldWeaponList`. The call is inside a try/catch; `036D–038C` catches and reports `Item randomization failed: ...` then closes the form.
- Method 438 `randomizeItemsCheckBox_CheckedChanged`: `0000–0024` sets `randomizeKeyItemsCheckBox.Enabled = randomizeItemsCheckBox.Checked && !randomizeDoorsCheckBox.Checked` (the doors check is `ldc.i4.0; ceq` at `001E–001F`); `0029–004A` sets `randomizeKeyItemsCheckBox.Checked = randomizeItemsCheckBox.Checked && randomizeDoorsCheckBox.Checked`. Method 437 `randomizeKeyItemsCheckBox_CheckedChanged`: `0000–0021` and `0026–0047` set both `enemiesDropKeyItemsCheckBox.Enabled` and `.Checked` to `randomizeKeyItemsCheckBox.Checked && randomizeItemsCheckBox.Checked`. These are static handler bodies; WinForms event ordering was not run.

### `MainItemRandomizer` (262) signature and locals

Signature: `void MainItemRandomizer(Random rndInst, List<Item> keyItems, List<Item> soldWeaponList, bool enemiesDropKeyItemsChecked)`. An argument-use scan shows only `ldarg.1` (`rndInst`) and `ldarg.3` (`soldWeaponList`) are read. `ldarg.2` (`keyItems`) and `ldarg.s 4` (`enemiesDropKeyItemsChecked`) are never read in 262. The method reads the live form fields directly instead: `randomizeDoorsCheckBox.Checked` into local 4 at `02EE–02F9`, and `enemiesDropKeyItemsCheckBox.Checked` into local 5 at `02FB–0306`.

Other relevant locals: 0 `StreamWriter`; 1 `List<ItaRoom>` from `InitializeAllRooms` (253); 2 `Dictionary<string,ItaRoom>` room map; 3 `List<string>` room names; 6 output base path; 9 `HashSet<string>` for doors-ON `AllRooms`; 15 doors-OFF weapon target list; 16 loop `ItaRoom`; 17 room dump id.

### Ordered phases in 262

| Step | IL offsets | Action / gate / effect |
|---|---|---|
| Log and cleanup | `0000–00E9` | Opens `FullItemLogPath` (`0000–000F`). Deletes `FinalItaOutputPath\*.ITA` files (`0010–003D`, `SearchOption=0`), directories matching `r???_???` under `FinalItaOutputPath` (`003F–006C`), all directories under `MainParserOutputsPath` and `SecondaryParserOutputsPath` (`006E–00C0`), and files under `SecondaryItemNumberOffsetsPath` and `MainItemNumberOffsetsPath` (`00C2–0112`). All directory deletes pass recursive `true`. |
| Copy/start parser | `0114–0146` | `CopyFolder(OriginalItaPath, MainParserOutputsPath)` and `CopyFolder(OriginalItaPath, SecondaryParserOutputsPath)`; saves cwd, sets `MainItemRandomizerPath`, calls `ItaParser::Start` (224), restores cwd. |
| Probe outputs | `014B–0183` | Checks `MainParserOutputsPath + r100_030/r100_030.txt` and `...r332_025/r332_025.txt`. If either is missing, `Show` displays `Error: some .txt files from parser were not created.` at `0177–0181` and `0182–0183` calls `Close`; there is no `ret` there, so static flow continues into logging at `0188`. |
| Log header | `0188–01BA` | Writes the Full Item randomizer log banner. |
| Door context | `01BF–01CA` | `DoorRandoContext.set_IsEnabled(randomizeDoorsCheckBox.Checked)`. If enabled, `01CF–0241` loads `AllUsedRoomList.txt` into `AllRooms`, removes `r332`, and loads `MainPathRooms.txt` into `MainPathRooms`; if disabled, this whole block is skipped (stale/empty process behavior is detailed in [conditional keys](pc-build-b-conditional-keys.md)). |
| Rooms and dumps | `024C–025A` | `InitializeAllRooms()` -> local 1 (MethodDef 253); then `GenerateDefinitiveItaDumps(local0, local1)` (MethodDef 276) unconditionally. |
| Maps/tracker | `025B–02ED` | `roomMap = allRooms.ToDictionary(r => r.FileName, r => r)` (`025B–029F`, lambdas 814/815); `roomNames = roomMap.Keys.ToList()` (`02A0–02AB`). For every room, `ItaLists.OccupiedItaEntries.Add(room.FileName, new HashSet<int>())` (`02AC–02ED`). |
| Flags/reload dumps | `02EE–033B` | Reads local 4 doors checkbox, local 5 enemy-drop-key checkbox. For every room calls `LoadRoomItaTextDump(room)` (277), replacing `room.ItaTextDump` from `DefinitiveItaDumpPath`. |
| Early enemy merge | `033C–0348` | Calls 278 `MergePreKeyRandoEntries(local0, local1, local4, DoorRandoContext.AllRooms, local5)`. Method 278 itself returns immediately when local 5 is false. |
| Key randomization | `034D–036D` | Calls 260 `RunKeyItemRandomization(this, rndInst, local0, local1, local2, local3)` only if `randomizeKeyItemsCheckBox.Checked` (`034E–0358`) **or** `randomizeDoorsCheckBox.Checked` (`035A–0365`). Otherwise skips at `0372`. |
| Unconditional non-key entries | `0372–0374` | Calls 261 `AddUnconditionalNonKeyEntries(this, roomMap)` unconditionally. |
| Weapon drops | `0379–03B3` | Writes `Weapon list:` and `KeyItemLogger.LogLine("Weapon item drops:")`; if `soldWeaponList` (arg 3) contains `Rifle1I` or `Rifle2I`, adds `InfraredScope` to that same list (`038E–03B3`). |
| Sold weapons via 269 | `03B3–0414` | Calls 269 `ConditionallyPlaceKeyItems` with items `soldWeaponList`. Doors ON (`03B4–03BE`): target is `DoorRandoContext.AllRooms.ToList()` (`03C4` `get_AllRooms`, `03C9` `ToList`). Doors OFF: logs `INFO: Placing regular weapons into all available slots (Door Rando OFF).` (`03D6–03DC`) and target is `allRooms.Select(r => r.FileName).ToList()` (lambda 816, `03E1–040B`). |
| Post-key merge | `0419–041E` | Calls 279 `MergePostKeyRandoEntries(local0, local1, local5)` unconditionally. |
| Original enemy merge | `0423–0426` | Calls 254 `MergeOriginalEnemyEntries(local0, local2)` unconditionally. |
| Non-key randomization | `042B–0430` | Calls 258 `RandomizeNonKeyItems(rndInst, local0, local1, soldWeaponList)` unconditionally. |
| Final dumps | `0435–04BA` | Writes every room's `ItaTextDump` to `MainItemRandomizerPath + "ItaFinalOutput\\" + id + "\\" + id + ".txt"`, where `id = GetItaFileName(room.FileName).Substring(length - 12, 8)` (`045B–0474`); creates the directory and calls `File.WriteAllLines` (`0484–04A3`). |
| Repack | `04BC–04F5` | Progress bar steps; calls `ItaRepack.ProcessAndCopyItaFiles(local0, local1, statusLabel)` at `04DD–04E5` (227 is not expanded here); finally disposes the log writer at `04EA–04F5`. |

## 2. `AddUnconditionalNonKeyEntries` (261)

Signature `void AddUnconditionalNonKeyEntries(Dictionary<string,ItaRoom> roomMap)`, IL length 1294 bytes, no locals, no `Random` calls, no file writes. Every operation appends 1-based ITA line positions to `room.ItaEntriesList`; it does not inspect or modify `ItaTextDump` or `OccupiedItaEntries`. Values are therefore candidate positions for 258, not item IDs.

Two blocks are gated:

- `0212` calls `DoorRandoContext.get_IsEnabled` (755); `0217` is `brtrue.s -> 0245`. When true, the `r204` block `0219–0240` is skipped; when false it is added.
- `030B–0311` reads `randomizeDoorsCheckBox.Checked`; `0316` is `brtrue.s -> 0343`. When true, the `r20e` block `0318–033E` is skipped; when false it is added.

In the normal 262 path `DoorRandoContext.IsEnabled` was just set from the same checkbox at `01BF–01CA`, so both tests agree. Direct calls to 261 outside 262 could make them diverge.

| Room | Positions (in array order) | IL range | Source |
|---|---|---|---:|---|
| r102 | 130 | `0000–0015` | `Add` |
| r108 | 130 | `001A–002F` | `Add` |
| r10a | 271 | `0034–0049` | `Add` |
| r10b | 130 | `004E–0063` | `Add` |
| r11b | 224, 506 | `0068–0093` | explicit array |
| r11a | 36 | `0098–00AA` | `Add` |
| r119 | 694, 741, 788, 835, 882, 929 | `00AF–00D5` | field `0x04000277` |
| r118 | 130 | `00DA–00EF` | `Add` |
| r112 | 36, 788 | `00F4–011C` | explicit array |
| r113 | 36, 83 | `0121–0146` | explicit array |
| r11d | 318, 365, 412, 506, 553, 694 | `014B–0171` | field `0x04000226` |
| r11e | 36, 83, 130, 177, 224, 271, 318, 365, 412, 459, 506, 553 | `0176–019D` | field `0x04000262` |
| r11f | 506 | `01A2–01B7` | `Add` |
| r200 | 36, 412, 506 | `01BC–01E2` | field `0x04000273` |
| r201 | 224, 412, 553 | `01E7–020D` | field `0x04000243` |
| r204 | 506, 553, 600, 647, 694, 741, 788, 835, 882, 929, 976 | `0219–0240` | field `0x04000249`; only when `IsEnabled == false` |
| r205 | 506 | `0245–025A` | `Add` |
| r209 | 318, 365, 600, 647, 1070, 553, 741 | `025F–0285` | field `0x04000254` |
| r20a | 36, 412, 506, 788 | `028A–02B0` | field `0x04000280` |
| r20b | 647, 694, 741, 788, 835 | `02B5–02DB` | field `0x04000240` |
| r20d | 36, 83, 224, 365, 412, 459, 553 | `02E0–0306` | field `0x04000272` |
| r20e | 83, 224, 318, 130, 177 | `0318–033E` | field `0x04000229`; only when checkbox is false |
| r201 | 600, 694 | `0343–036E` | explicit array (second addition to r201) |
| r218 | 36, 83, 130, 224, 271, 412 | `0373–0399` | field `0x04000268` |
| r223 | 412, 459 | `039E–03C9` | explicit array |
| r21a | 271, 412, 459, 647, 835, 882, 929, 976 | `03CE–03F4` | field `0x0400025F` |
| r21d | 224 | `03F9–040E` | `Add` |
| r225 | 459 | `0413–0428` | `Add` |
| r21b | 177, 318, 365, 412, 459, 506, 553, 600, 647, 694, 741, 788, 835, 882, 929 | `042D–0454` | field `0x0400027C` |
| r307 | 177 | `0459–0473` | single-element `<>z__ReadOnlySingleElementList<int>` via `AddRange` |
| r308 | 130, 224, 271 | `0478–049E` | field `0x04000271` |
| r30b | 271 | `04A3–04B8` | `Add` |
| r30c | 83 | `04BD–04D4` | single-element `<>z__ReadOnlySingleElementList<int>` via `AddRange` |
| r31c | 976 | `04D9–04EE` | `Add` |
| r327 | 459 | `04F3–0508` | `Add` |

The array values above were read from the static field initializers (FieldRVA rows; the 91 field-RVA entries cover field tokens `0x04000226`–`0x04000280`). Some arrays are deliberately unsorted (`r209`, `r20e`); 258 sorts each `room.ItaEntriesList` at `0000–003E` before iterating. 261 performs no duplicate or occupied check; occupancy/conflict handling occurs later in `SafelyPlaceItem` and 258.

## 3. Original enemy drop entries (253 and 254)

`ItaLists` static constructor 193 (`0000–0014`) initializes `OriginalEnemyItaEntries = new Dictionary<string,List<int>>()` (`0000–0005`) and `OccupiedItaEntries = new Dictionary<string,HashSet<int>>()` (`000A–000F`).

Method 253 `InitializeAllRooms` adds 29 hardcoded `OriginalEnemyItaEntries` entries. Each entry builds a `List<int>` via compiler collection-expression `SetCount`/`AsSpan` helper calls and calls `Dictionary.Add(roomName, list)`. Block start offsets and decoded values:

| Room | Positions | `Add` block IL start |
|---|---|---:|
| r100 | 459, 506 | `00CA` |
| r101 | 36, 83 | `02F6` |
| r105 | 741 | `07DB` |
| r10c | 83 | `0CBE` |
| r119 | 177 | `0D94` |
| r117 | 1305 | `0EE5` |
| r11d | 83 | `11E5` |
| r11e | 694 | `1296` |
| r11f | 600 | `14B2` |
| r207 | 365 | `16DA` |
| r201 | 459 | `1853` |
| r208 | 177, 694 | `1969` |
| r20c | 130 | `1F78` |
| r216 | 224, 271, 318, 365, 412, 459 | `2759` |
| r214 | 224 | `29CA` |
| r221 | 271 | `2CC5` |
| r223 | 83 | `2E3B` |
| r224 | 271, 318 | `2EF9` |
| r21a | 318, 365 | `31B2` |
| r226 | 459 | `32D7` |
| r227 | 741 | `3456` |
| r228 | 553 | `36C5` |
| r306 | 365, 412 | `3B13` |
| r30a | 177, 271, 318 | `3EAE` |
| r310 | 130, 177, 271 | `3F6F` |
| r30d | 224, 271 | `40CB` |
| r31b | 36 | `461E` |
| r326 | 271 | `4A10` |
| r327 | 271 | `4B68` |

The values are 1-based line numbers in the room ITA text dump: for example the bundled `Tools/ItemRandomizerData/DefinitiveItaFiles/r101_030.txt` has `ItemNumber` lines at lines 36 and 83, and `r100_030.txt` at lines 459 and 506. These bundled dumps are shipped sample intermediates, not observed output for a seed.

Method 254 `MergeOriginalEnemyEntries(StreamWriter sw, Dictionary<string,ItaRoom> roomMap)`:

- `0000–0006` writes `\nINFO: Merging Original Enemy Drop Entries (Unconditional).`; `000B–000C` count = 0.
- `000D–003F` iterates `ItaLists.OriginalEnemyItaEntries`; for each `(roomName, positions)` it calls `roomMap.TryGetValue`.
- If the room is absent (`003F` false -> `0103–0114`), logs `\tWARNING: Room '<name>' found in ItaLists.OriginalEnemyItaEntries but not in roomMap.` and continues.
- If present, `0044–0066` creates a display class and copies `room.ItaEntriesList` into `existingEntries` with `new List<int>(room.ItaEntriesList)`. `006B–0084` computes `value.Where(offset => !existingEntries.Contains(offset)).ToList()` (lambda 840: `existingEntries.Contains(arg1)` then `ldc.i4.0; ceq`). If that list is non-empty (`0086–008D`), `0092–009B` calls `room.ItaEntriesList.AddRange(...)`, adds its count to the total (`00A0–00A9`), and logs `\t-> Added <count> original enemy drop slots to <FileName>.` (`00AA–0101`).
- `0135–016D` logs `INFO: Total of <count> original enemy drop entries were merged.` and a blank line.

There is no `Random` draw, no file write and no checkbox gate in 254. 262 calls it unconditionally at `0423–0426`, after 279 and before 258. Deduplication is only against a snapshot of the room's current `ItaEntriesList`, so it does not remove duplicates already present inside `OriginalEnemyItaEntries` itself or in other lists.

## 4. Definitive dumps and position lists (267, 268, 273–277)

### Path helpers

- 267 `GetItaFileName(string currentRoom)` (`0000–0018`) returns `Directory.GetFiles(MainParserOutputsPath, currentRoom + "_???.txt")[0]`. No empty/multiple-match guard; `[0]` would throw if none.
- 268 `GetFullItaPath(string currentRoom)` (`0000–000B`) returns `Path.GetFullPath(GetItaFileName(currentRoom))`.
- ItaRoom constructor 778 (`0000–0077`) initializes `SecondaryOffsetsUsed = new List<int>()` (`0000–0006`), `FileName` (`0011–0018`), reuses the supplied `ItaEntriesList`, `KeyItemEntries`, `KeyItems` when non-null or creates new empty lists (`0018–0044`), then loads the initial `ItaTextDump` with `File.ReadAllLines(GetFullItaPath(name))` (`0049–0057`); the handler at `005E–0076` wraps a load failure with `Failed to load ITA file for room ... Expected path: ...` and rethrows. 779/780 are shorter overloads delegating to 778 with new empty lists.

### 273 `GetItemCountFromDump(string[] lines)`

`0000–0025` calls `Enumerable.FirstOrDefault(lines, line => line.StartsWith("ItemDataCount"))` (lambda 823; no `Trim()`). If null, returns 0 (`0027` -> `0047–0048`). Otherwise `0029–0046` splits that line on char `=` (decimal 61), takes `Enumerable.Last<string>()` (`2B00005F`), calls `Trim()`, `int.TryParse`, and returns the parsed integer or 0 on parse failure.

### 274 `GetEnemyOffsetFromHeader(string headerLine)`

`0000–0027` calls `Regex.Match(headerLine, "# Item Data \d+ - New ITA entry linked to enemy offset: (0x[0-9A-Fa-f]+)")`. If `Success`, returns capture group 1's value (`Groups[1].Value`); otherwise returns null. The regex is unanchored and runs on the supplied line as-is.

### 275 `ExtractItemNumberPositions(string[] lines)`

Returns `List<int>`. `0000–0063` creates an empty list and loops 0-based index `i` over all lines. When `GetEnemyOffsetFromHeader(lines[i])` is non-null, it starts a second loop at `j = i + 1` (`0017–001A`):

- if `lines[j].Trim().StartsWith("ItemNumber =")` (`001D–002F`), it adds index `j` (zero-based) to the result and stops the inner scan for this header (`0031–0038`);
- else if `lines[j].Trim().StartsWith("# Item Data")` (`003A–004C`), it stops the inner scan without adding;
- otherwise increments `j` and continues (`004E–0056`).

The method returns zero-based line indexes. Both 276 write sites convert each index with `(index + 1).ToString()` (lambdas 824/825: `ldarg.1; ldc.i4.1; add; ToString`), producing 1-based line numbers.

### 276 `GenerateDefinitiveItaDumps(StreamWriter sw, List<ItaRoom> allRooms)`

IL length 1358 bytes, 32 locals. No `Random` calls. `000B–0031` assigns local 0 `DefinitiveItaDumpPath`, local 1 `EnemyKeyItemEntriesPath`, local 2 `EnemyRegularItemEntriesPath`, and creates all three directories. For each room (loop `0032–054D`):

1. `0047–0062`: `id = GetItaFileName(room.FileName).Substring(length - 12, 8)`.
2. `0064–00AA`: builds `secondaryPath = Combine(SecondaryParserOutputsPath, id, id + ".txt")`, `mainPath = Combine(MainParserOutputsPath, id, id + ".txt")`, `definitivePath = Combine(DefinitiveItaDumpPath, id + ".txt")`.
3. `00AC–00D1`: if `!File.Exists(secondaryPath)`, logs `\tWARNING: Secondary dump not found for <FileName>. Skipping merge.` and continues to the next room (`br 0531`). No definitive dump is written for this room.
4. `00D6–00FB`: reads secondary lines (local 9) and main lines (local 10); `secondaryCount = GetItemCountFromDump(secondaryLines)` (local 11), `mainCount = GetItemCountFromDump(mainLines)` (local 12).
5. `00FD–0101`: if `mainCount <= secondaryCount`, jumps to the copy branch at `0391`.
6. Main-greater branch `0106–038A`:
   - `0106–0148`: builds `HashSet<string> seenOffsets` from `secondaryLines` by adding every non-null `GetEnemyOffsetFromHeader(line)`.
   - `014A–0172`: builds `firstExtraItemHeader = "# Item Data " + secondaryCount`.
   - `0177–018B`: `firstIndex = Enumerable.FindIndex(mainLines, line => line.Trim().StartsWith(firstExtraItemHeader))` (lambda 851). If `firstIndex == -1`, `0192–01E9` logs `\tERROR: Could not find header <header> in Main dump for <FileName>. Skipping.` and leaves the room loop; no file is written.
   - `01EE–0217`: result list starts with `ItemDataCount = PLACEHOLDER`, adds `secondaryLines.Skip(1)` via `AddRange` (`0201–020B`), then adds `System.String.Empty` (`0210–0217`).
   - `021C–02B8`: walks `mainLines` from `firstIndex`. On each line whose `Trim()` starts with `# Item Data` (`0239–024A`), it flushes the previously collected block: if the block list is nonempty and `lastOffset != null` and `!seenOffsets.Contains(lastOffset)`, it calls `resultLines.AddRange(block)` (`0264–0268`); if the block is nonempty and `lastOffset != null` and `seenOffsets.Contains(lastOffset)`, it increments `removed` (`026F–0277`); a block with `lastOffset == null` is dropped without incrementing `removed`. It then clears the block buffer, adds the new header line, and stores `lastOffset = GetEnemyOffsetFromHeader(header.Trim())` (`0279–0296`). Non-header lines are appended to the block only while it is nonempty (`029A–02A7`).
   - `02BD–02EA`: flushes the final block with the same rule.
   - `02EA–031A`: `newCount = mainCount - removed`; sets `resultLines[0] = "ItemDataCount = " + newCount` via indexer `set_Item`.
   - `031F–038A`: logs `\t-> Created Definitive Dump for <FileName> with <newCount> entries (Removed <removed> duplicates).`; writes `definitivePath` with `File.WriteAllLines`.
7. Copy branch `0391–03E8`: `File.Copy(secondaryPath, definitivePath, true)` and logs `\t-> Used Secondary Dump as Definitive for <FileName> (<secondaryCount> entries).`
8. Common output `03ED–0503`:
   - `03ED–03F9`: reads `definitiveLines = File.ReadAllLines(definitivePath)`; `regularPositions = ExtractItemNumberPositions(definitiveLines)`.
   - `0400–047A`: writes `Combine(EnemyRegularItemEntriesPath, room.FileName + ".txt")` with `regularPositions.Select(p => (p + 1).ToString())` (lambda 824), then logs `\t-> Generated Regular Enemy Entries list (<count> entries).`
   - `047F–0503`: `keyPositions = ExtractItemNumberPositions(secondaryLines)` (secondary lines, not definitive lines); writes `Combine(EnemyKeyItemEntriesPath, room.FileName + ".txt")` with `keyPositions.Select(p => (p + 1).ToString())` (lambda 825), then logs `\t-> Generated Key Enemy Entries list (<count> entries).`
   - `0508` leaves to next room; `050A–052F` catches an exception, logs `\tFATAL ERROR merging <FileName>: <message>`, and continues to the next room.

Both generated lists are one decimal 1-based line number per line, not item IDs.

### 277 `LoadRoomItaTextDump(ItaRoom room)`

`0000–003A` computes `id = GetItaFileName(room.FileName).Substring(length - 12, 8)` and `path = Combine(DefinitiveItaDumpPath, id + ".txt")`. `003B–0042` assigns `room.ItaTextDump = File.ReadAllLines(path)`. A `FileNotFoundException` (`0049–00B2`) is caught and rethrown as a new `Exception` (`opcode 007A` at `00B2`) with the message `FATAL: Definitive ITA Text Dump not found at <path> for <FileName>. Ensure GenerateDefinitiveItaDumps ran successfully. Original error: <message>`. 262 calls 277 for every room at `0308–033B`; this throw aborts 262 and is caught by 362's outer handler.

## 5. Enemy-drop merge gates (278, 279, 280)

### 280 `LoadEnemyDropWhitelistFromFile()` and `.cctor` 471

- 280 is `static HashSet<string> LoadEnemyDropWhitelistFromFile()` (no parameters, IL length 183 bytes). `0000–0015` computes `MainItemRandomizerPath + "Exclusions.txt"` and creates an empty `HashSet<string>` local 1. If the file does not exist (`0016–001F`), returns the empty set.
- Otherwise it enumerates lines (`0023–002F`), trims each line (`0031–003C`), skips null/empty (`003E–0045`), checks `line.Equals("[ROOM_WHITELIST]", StringComparison.OrdinalIgnoreCase)` because `004E` loads `ldc.i4.5` (`0054–0058` sets local 2 flag and continues). Before the marker, nonempty lines are ignored (`005A–005B`).
- On the first nonempty line after the marker, `005D–006B` calls `Split(new char[] { ',' }, StringSplitOptions.RemoveEmptyEntries)`, then `Select(s => s.Trim().ToLower())` (lambda 826) and constructs `HashSet<string>`. At `0099–009A` it stores the set and jumps to `00A4`, **leaving the foreach loop** (`00A2` is the loop back-edge to `0031`). Thus only the first nonempty line after `[ROOM_WHITELIST]` is parsed; later lines are ignored. If the file exists but never contains the marker, the returned set is empty.
- Method 471 `.cctor` at `0000–0005` executes `ENEMY_DROP_WHITELIST = LoadEnemyDropWhitelistFromFile()`. Standard CLR semantics would run this once per process (static field not reloaded by generation if the file changes); not observed at runtime. Missing file or empty set makes `ENEMY_DROP_WHITELIST.Contains(lower)` false in 278 for every room.
- Shipped `Tools/ItemRandomizerData/Exclusions.txt` has the marker followed by one comma-separated line: `r100,r103,r107,r105,r109,r11a,r111,r113,r201,r20f,r216,r218,r225,r21a,r303,r326,r330`. That is a shipped data-file example, not proof of all profile runs; the parser quirk above means a multi-line replacement would not be fully read.

### 278 `MergePreKeyRandoEntries`

Signature `void MergePreKeyRandoEntries(StreamWriter sw, List<ItaRoom> allRoomList, bool isDoorRandoEnabled, HashSet<string> doorRandoWhitelist, bool isEnemiesDropKeyItemsEnabled)`.

- `0000–000F`: if `!isEnemiesDropKeyItemsEnabled`, logs `INFO: Early enemy drop merge skipped ('enemiesDropKeyItems' is off).` and returns. This is the only direct early-return gate on the `enemiesDropKeyItemsCheckBox` value in this pipeline.
- `0010–001C`: `local0 = EnemyKeyItemEntriesPath`; enumerates `allRoomList`.
- For each room: `0027–0032` lowercases `room.FileName`; if `isDoorRandoEnabled` and `!doorRandoWhitelist.Contains(lower)` skip (`0033–003E`); then if `!ENEMY_DROP_WHITELIST.Contains(lower)` skip (`0040–004B`).
- `004D–006C`: reads `ItaRoomLoader.ParseRoomFile(Combine(EnemyKeyItemEntriesPath, room.FileName + ".txt"))` (775; note path uses original-case `FileName`, only the whitelist test lowercases).
- `006E–0075`: if returned list has any elements (`Enumerable.Any`, `2B00000C`), `0077–008C` adds it to both `room.ItaEntriesList` and `room.get_SecondaryOffsetsUsed()` (`ItaRoom.<SecondaryOffsetsUsed>k__BackingField`, type `List<int>`).
- `0091–00AA` loops; no return value.

775 `ItaRoomLoader.ParseRoomFile(string filePath)` (`0000–0096`) wraps `File.ReadLines` -> `Select(Trim)` -> `Where(!IsNullOrWhiteSpace)` -> `Select(int.Parse)` -> `ToList()`. It has three catch handlers at `007B`, `0084`, `008D` that each construct an empty `List<int>`; malformed or missing files therefore yield an empty list rather than throwing out of `ParseRoomFile`. (The lambdas are 872 Trim, 873 `!IsNullOrWhiteSpace`, 874 `int.Parse`.)

### 279 `MergePostKeyRandoEntries`

Signature `void MergePostKeyRandoEntries(StreamWriter sw, List<ItaRoom> allRoomList, bool isEnemiesDropKeyItemsEnabled)`. It has **no** early return for the checkbox and no `ENEMY_DROP_WHITELIST` or door-whitelist filter.

- `0000–0006` logs `\nINFO: Merging late external item entries (Catch-all for regular items).`; `000B–0010` sets `local0 = EnemyRegularItemEntriesPath`.
- For each room (`0011–0107`): `0025–0030` computes `room.FileName.ToLower()` and discards it; `0031–003C` reads `room.ItaEntriesList.Count` and discards it; `003D–0055` parses `Combine(EnemyRegularItemEntriesPath, room.FileName + ".txt")` into `entries` via 775. If `!entries.Any()` (`005C–0063`), skip.
- Disabled setting branch (`0068–0078`): if `isEnemiesDropKeyItemsEnabled` is false, `room.ItaEntriesList.AddRange(entries)` unconditionally (no `SecondaryOffsetsUsed` filter, no dedup against existing entries) and continues.
- Enabled setting branch (`007D–00F1`): builds a `HashSet<int>` from `room.get_SecondaryOffsetsUsed()` (`008B–00AC`), filters `entries.Where(offset => !secondaryOffsets.Contains(offset))` (lambda 853: `Contains` then `ldc.i4.0; ceq`), calls `ToList()`, and if nonempty calls `room.ItaEntriesList.AddRange(filtered)`. This removes positions already recorded in `SecondaryOffsetsUsed` by 278, but does not update `SecondaryOffsetsUsed`, nor dedup against `ItaEntriesList` or `OriginalEnemyItaEntries`.
- `011C–0132` logs `**External entry merge complete**` and a blank line, then returns.

Thus with `enemiesDropKeyItemsCheckBox` off: 276 still generates both enemy entry files, 278 logs and skips early merge, 279 adds the regular enemy entry list **unfiltered**, and 254 still merges `OriginalEnemyItaEntries`. With it on, 278 merges pre-key entries (subject to door/`Exclusions.txt` whitelists) and records their offsets, and 279 filters only those offsets from its post-key regular list.

## 6. Regular non-key helpers and direct ITA writes

### 258 `RandomizeNonKeyItems` call surface (helper context only)

Selection and amount formulas for 255/256 are in [regular items](pc-build-b-regular-items.md); this page records only how 258 invokes the supporting helpers and handles failures:

- `0000–003E`: logs `Regular items:` and sorts every room's `ItaEntriesList`.
- `0404–0410`: iterates a snapshot `room.ItaEntriesList.ToList()` (the `ToList<int>` at `040B`), not the live list.
- `0438–0503`: checks `nextEntry + 3 < room.ItaTextDump.Length`; if false, logs `-> WARNING: Skipping entry at line <nextEntry> in <FileName>. Buffer size (<len>) is too small to write AuraType (requires index <nextEntry + 3>).`, removes the entry from `room.ItaEntriesList` via `FindIndex`/`RemoveAt` (`04DE–04FE`), and continues.
- `0508–0546`: chooses `nextItem` via `SelectRegularItem` (255); when `nextEntry > room.LastRegularItaEntry` it passes the alternate argument-4 pool at `0527`, otherwise the regular argument-4 pool at `0541` (branch at `0516` `ble` -> `0533`; exact pool selection is in [regular items](pc-build-b-regular-items.md)).
- `054B–058E`: if `nextItem` is already in the candidate list (local 7), finds and removes it (`FindIndex` lambda `b__3`/`RemoveAt`), then calls `UpdateAmmoDrops` (283) at `0589` with `ldloca.s 2` (one of the ammo lists) and `nextItem`. If not present, `058E` continues without that removal.
- `059D–05FF`: reads the eight ammo sliders and `pesetaAmountTrackBar`, then calls `CalculateItemAmount` (256) and stores amount local 23 (`0604`).
- `0606–0619`: calls `CalculateAuraType` (257) with `nextItem.ItemID` and stores aura local 24 (`0619`).
- `061B–0635`: calls `SafelyPlaceItem(room, sw, nextEntry, nextItem, amount, aura)` (266). On success (`0637–068A`): writes `-<Name> (<amount>) at line <entry>`, increments the count, removes that entry from `room.ItaEntriesList` (`FindIndex` lambda `b__2`/`RemoveAt`), and continues. On false (`068F–071A`): logs `\tDEBUG: Removing pre-occupied entry <entry> from available slots in <FileName>. (Conflict prevented)`, shows `Occupied Entry Conflict Detected` (`06EA–06F4`), removes the entry (`FindIndex` lambda `b__4`/`RemoveAt`), and continues.
- `075D–07B0`: writes the shuffle total and flushes the log.

### 257 `CalculateAuraType(Random rndInst, byte itemID)`

IL length 153 bytes, no locals. Branch tree at `0000–0098` returns deterministic aura values for specific byte IDs, or calls `rndInst.Next(1, 3)` at `0092–0093` for everything else. Under standard .NET `Random.Next(1,3)` semantics the fallback returns 1 or 2 (upper bound exclusive) and consumes one draw; fixed-value returns consume no draw.

| Aura | Item IDs (decimal shown as IL constants; hex in parentheses) |
|---:|---|
| 6 | `0`, `4`, `7`, `24`, `26`, `70`, `106`, `114` (`0x00`, `0x04`, `0x07`, `0x18`, `0x1A`, `0x46`, `0x6A`, `0x72`) at `008A` |
| 4 | `5`, `6`, `8`, `9`, `10`, `18`, `25`, `28`, `168` (`0x05`, `0x06`, `0x08`, `0x09`, `0x0A`, `0x12`, `0x19`, `0x1C`, `0xA8`) at `008C` |
| 3 | `195` (`0xC3`) at `008E` |
| 1 or 2 | every other byte, via `Next(1, 3)` at `0090–0098` |

The ID-to-name reading from [item descriptors](pc-build-b-item-data.md) is: aura 6 IDs include MagnumAmmo `0x00`, HandgunAmmo `0x04`, RifleAmmo `0x07`, ShotgunShells `0x18`, HandCannonAmmo `0x1A`, MineThrowerAmmo `0x46`, ChicagoTWAmmo `0x6A`; aura 4 IDs include FAS `0x05`, GreenHerb `0x06`, Egg1/2/3 `0x08`/`0x09`/`0x0A`, GGHerb `0x12`, RedHerb `0x19`, YellowHerb `0x1C`, RYHerb `0xA8`; aura 3 is PrisonKey `0xC3`. No item descriptor with ID `0x72` appears in the item-data page; treat it as the literal IL branch value until checked against another table. The exact switch targets are: first switch at `000B` (11 cases, IDs 0–10): 0->`008A` (6), 4->`008A`, 5/6->`008C` (4), 7->`008A`, 8/9/10->`008C`, then `003F` checks ID 18->`008C`; second switch at `0047` on `ID-24` (5 cases, IDs 24–28): 24->`008A`, 25->`008C`, 26->`008A`, 27->default `0090`, 28->`008C`, then `0063` checks ID 70->`008A`; `006F`/`0074` check IDs 106/114->`008A`; `007E`/`0086` check 168->`008C`, 195->`008E`.

### 266 `SafelyPlaceItem(ItaRoom room, StreamWriter sw, int entryLineNumber, Item item, int amount, int aura)`

Static `bool`, IL length 278 bytes. It writes exactly three lines into `room.ItaTextDump` and updates the occupancy tracker; it does **not** check array bounds itself and does not touch `ItaEntriesList`.

- `0000–0010`: `ItaLists.OccupiedItaEntries.ContainsKey(room.FileName)`. If false, `0012–002E` writes `CRITICAL ERROR: Room '<FileName>' not initialized in OccupiedItaEntries tracker.` and returns false.
- `002F–0045`: tests `OccupiedItaEntries[room.FileName].Contains(entryLineNumber)`. If true, `0047–0098` writes `CRITICAL WARNING: Attempted to overwrite occupied entry at line <entryLineNumber> in <FileName>. Placement SKIPPED.` and returns false.
- `0099–00FC`: writes three `string[]` elements (zero-based indexes):
  - index `entryLineNumber - 1` = `"ItemNumber = 0x" + item.ItemID.ToString("X")` (`00A2–00BC`),
  - index `entryLineNumber + 2` = `"Amount = 0x" + amount.ToString("X")` (`00C6–00DC`),
  - index `entryLineNumber + 4` = `"AuraType = 0x" + aura.ToString("X")` (`00E6–00FC`).
  For a 1-based line number `N`, these are the `ItemNumber` line `N`, the `Amount` line `N+3`, and the `AuraType` line `N+5` (confirmed by the bundled ITA template/file layout).
- `00FD–0115`: adds `entryLineNumber` to `OccupiedItaEntries[room.FileName]` and returns true.

### 283 `UpdateAmmoDrops(ref List<Item> ammoList, Item newWeapon)`

IL length 756 bytes, no random calls. `0000–0006` reads `newWeapon.Name`; null returns at `02F3`. It dispatches by `Name.Length` (switch at `0017`), then char checks at `005D–009D`, and validates exact names with `op_Equality` before returning. It calls `ammoList.Add(...)` on the dereferenced ref list (`ldarg.1; ldind.ref; ... Add`) with these counts:

| `newWeapon.Name` | Added |
|---|---|
| Handgun, Matilda, Red 9, Blacktail, Punisher | 1× `HandgunAmmo` (`01CC–01D8`) |
| Shotgun, Striker, Riot Gun | 2× `ShotgunShells` (`01D9–01F1`) |
| TMP | 5× `TMPAmmo` (`01F2–022E`) |
| Killer 7, Broken Butterfly | 3× `MagnumAmmo` (`022F–0253`) |
| Mine Thrower | 4× `MineThrowerAmmo` (`0254–0284`) |
| Rifle, Semi-auto Rifle | 2× `RifleAmmo` (`0285–029D`) |
| Hand Cannon | 3× `HandCannonAmmo` (`029E–02C2`) |
| Chicago Typewriter | 4× `ChicagoTWAmmo` (`02C3–02F3`) |
| any other name/unknown length | none |

258 calls 283 at `02F5`, `031D`, `0369` (bonus-ammo loop) and `0589` (duplicate candidate removal).

### 281 `ManuallyPlaceItem` (unreferenced in this build)

Signature `void ManuallyPlaceItem(StreamWriter sw, Dictionary<string,ItaRoom> roomMap, string roomName, int entryLine, Item item, int amount, int auraType)`, IL length 417 bytes. A scan of all 873 method bodies found no direct `call`/`callvirt`/`newobj` token for MethodDef 281; it is documented here as a utility but is not on the 262 path (delegate/reflection use was not checked).

- `0000–001F`: if `roomMap` lacks `roomName`, logs `ERROR: Failed manual placement. Room '<name>' not found in roomMap.` and returns.
- `0028–0034`: checks `entryLine + 4 < room.ItaTextDump.Length` (strict); otherwise `0036–009D` logs `ERROR: Failed manual placement in '<room>'. Entry line <entryLine> is out of bounds for dump size <len>.` and returns.
- `009E–0105`: writes index `entryLine - 1` = `ItemNumber = 0x<ItemID:X>`, index `entryLine + 2` = `Amount = 0x<amount:X>`, index `entryLine + 4` = `AuraType = 0x<auraType:X>`.
- `0106–01A0`: logs `MANUAL: Item '<Name>' set to 0x<amount> with Aura 0x<aura> in room <room> at entry line <entryLine>.` and returns. It does not check or update `OccupiedItaEntries`.

### 263 `ManuallyPlaceJewel` (direct write called by 260)

Signature `void ManuallyPlaceJewel(Random rndInst, StreamWriter sw, Dictionary<string,ItaRoom> roomMap, string roomName, int entryLine)`, IL length 843 bytes. Method 260 calls it at `1662`, `1673`, `1684`, `1695`, `16A6`, `16B7`, `16CB`, `16DF`, `170A`; the 260 group logic is in [conditional keys](pc-build-b-conditional-keys.md). The method itself:

- `0000–0094` builds a 13-item gem list (BlueEye, BlueStone, GreenCatsEye, GreenEye, GreenGem, GreenStone, PurpleGem, RedCatsEye, RedEye, RedGem, RedStone, YellowCatsEye, Emerald) into local 0.
- `0095–0194` builds an 11-item list into local 1 (Beerstein, Crown, CrownInsignia, CrownJewel, FullCrown, ElegantPerfume, ElegantChessboard, FullLynx, GoldenLynx, IlluminadosPendant, StaffOfLoyalty).
- `0195–01D4`: if `roomName == "r22c"` chooses `rndInst.Next(0, local1.Count)` from the 11-item list (`01A3–01BA`); otherwise chooses `rndInst.Next(0, local0.Count)` from the 13-item list (`01BD–01D4`). This draw executes before the roomMap check at `01D5–01F6`, so it consumes one RNG draw even when the room is later reported missing.
- `0200–0276`: bounds check `entryLine + 4 < room.ItaTextDump.Length` (strict); failure logs `ERROR: Failed jewel placement in '<room>'. Entry line <entryLine> is out of bounds for dump size <len>.` and returns.
- `0277–02E3`: writes index `entryLine - 1` = `ItemNumber = 0x<chosen ItemID:X>`, index `entryLine + 2` = `Amount = 0x1`, index `entryLine + 4` = `AuraType = 0x1`.
- `02E4–034A`: logs `MANUAL: Random jewel '<Name>' placed in room <room>, at entry line <entryLine>.` and returns; no `OccupiedItaEntries` update.

## 7. Failure behavior, setting matrix, gaps

### Failure behavior observed in IL

- Missing secondary dump in 276: warning, no definitive dump written (`00AC–00D1`). Later 262's `LoadRoomItaTextDump` for that room throws at 277 `00B2`, aborting 262.
- Main>secondary but missing `# Item Data <secondaryCount>` header in main: 276 logs error and skips room, no file written; 277 later throws for that room.
- Per-room exception in 276: caught at `050A–052F`, logged `FATAL ERROR`, loop continues to next room; no explicit cleanup of partial files.
- `ParseRoomFile` (775) catches three failure paths and returns an empty `List<int>`; 278/279 then skip that file because `Any()` is false.
- Missing room key in 254 logs a warning and skips. Missing room in 266 logs `CRITICAL ERROR` and returns false. Occupied line in 266 logs warning and returns false.
- 258 removes invalid-buffer and pre-occupied entries from `room.ItaEntriesList` rather than aborting; `SafelyPlaceItem` writes only after the occupancy check.

### Setting effects

| Condition | Effect in this slice |
|---|---|
| `randomizeItemsCheckBox.Checked == false` | 362 skips 262 entirely (~0327 -> 03B1): no other item/key/dump/merge/non-key work runs. |
| `randomizeKeyItemsCheckBox.Checked == false` and `randomizeDoorsCheckBox.Checked == false` | 262 skips 260 (`034D–036D`), but 261/276/278/279/254/258 still run. |
| `randomizeDoorsCheckBox.Checked == false` | `DoorRandoContext.IsEnabled == false` (by 262 `01BF–01CA`); AllRooms/MainPathRooms not loaded; 259 skips intersection; 261 adds `r204` and `r20e` blocks; 278 skips the door-whitelist test but still requires `ENEMY_DROP_WHITELIST`; 269 for `soldWeaponList` targets `allRooms.Select(FileName).ToList()`. |
| `enemiesDropKeyItemsCheckBox.Checked == false` | 278 logs `Early enemy drop merge skipped...` and returns; 279 takes unfiltered `AddRange` branch; 276/254/258 unaffected. |
| `Exclusions.txt` absent/empty or no `[ROOM_WHITELIST]` | `ENEMY_DROP_WHITELIST` empty; 278 skips every room even with enemy-drop-key enabled; 279 unaffected. |
| `enemiesDropKeyItemsCheckBox` passed as arg 4 to 262 | Ignored inside 262; local 5 is read directly from the form field at `02FB–0306`. Arg 2 `keyItems` is likewise unused. |

No `Random` call exists in 254, 261, 266, 273–280, or 775. 257 consumes a draw only for IDs outside its fixed table. 263 consumes one `Next(0,count)` per call. 258 calls 255/256/257 and therefore advances the shared RNG in item-entry order; exact draw counts belong to the [regular-items](pc-build-b-regular-items.md) and [conditional-keys](pc-build-b-conditional-keys.md) pages.

### Not covered / unresolved

- Methods 255, 256 and the full body of 258 are only summarized here; see [regular items](pc-build-b-regular-items.md).
- Conditional key placement, 260 key groups, 269/270 room-entry mechanics, 259/271/272/282 path filtering and `ExcludedKeyItems` are covered in [conditional-keys](pc-build-b-conditional-keys.md); this page does not re-audit them.
- 227 `ProcessAndCopyItaFiles`, the ITA parser itself (209–230), the merchant/weapon paths feeding `soldWeaponList`, and the 253 room constructor tables (already in [ITA room data](pc-build-b-ita-room-data.md)) are only referenced, not expanded.
- No PC run was executed, so all branches, RNG stream positions, file-system outcomes, exception paths and duplicate-key behavior are instruction predictions. In particular, `roomMap = allRooms.ToDictionary(...)` will throw on duplicate `FileName` under standard LINQ semantics, and `Directory.GetFiles(...)[0]` has no empty-match handling; neither behaviour was observed.
- PC ITA line numbers, PC `OriginalEnemyItaEntries` values, `ENEMY_DROP_WHITELIST` rooms and the bundled `Tools/ItemRandomizerData` sample files are not GameCube offsets, item slots, ESL spawn rules, save flags, geometry or reachability proof for G4BE08. Porting must separately map ITA lines, item IDs, key rooms and runtime pickup/drop semantics on the GameCube side.
