# Build B: ITA parser, ESL scan and repack (MethodDef 209–230, 227)

Evidence: the embedded Build B assembly after verifying the executable SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc`. This page traces the previously unexpanded `ItaConfigLoader`, `EslParser`, `ItaModifier`, `ItaParser`, `ItaRepack` and `ItaRoomLoader` bodies: rows 209–230 and 227, with the lambdas 722–725, 728–736, 739–740, 743–744 and 747–749. Adjacent stages remain in [item pipeline](pc-build-b-item-pipeline.md) (253/262/273–280/282), [conditional keys](pc-build-b-conditional-keys.md) and [regular items](pc-build-b-regular-items.md).

All statements here are **static predictions from IL and shipped file bytes**. No PC seed run was observed and the bundled files under `Tools/ItemRandomizerData` are shipped intermediates, used only to illustrate formats and sample offsets. PC ITA line numbers, PC ESL byte offsets and PC block indices are **not** GameCube item slots, room offsets, ITA runtime fields or spawn slots; see the [USA GameCube item/door crosswalk](pc-build-b-gc-item-crosswalk.md) for what is actually checked on G4BE08. No source, disc, save or game-data file was modified for this page.

Reproduce the explicit nonzero rows from the workspace root (never zero arguments/full atlas):

```sh
python3 .harness/analysis/build_b_reference.py 190 191 208 209 210 211 212 213 214 215 216 217 218 219 220 221 222 223 224 225 226 227 228 229 230 722 723 724 725 728 729 730 731 732 733 734 735 736 739 740 743 744 747 748 749
```

Saved traces were used first (`$HARNESS_SCRATCH/b-item-pipeline.annotated.txt`, `b-775-826.il`, `b-parse-lambdas.il`); the parser bodies themselves were not in a saved trace, so the explicit list above was decoded into `$HARNESS_SCRATCH/b-ita-parser-197-230.il`. The script decoded 873 method bodies only after its pinned-hash assertion passed.

## Method inventory and direct callers

Rows 197–230 are the parser installation. Method names are metadata names; "no direct caller" means no direct `call`/`callvirt`/`newobj` token in the 873 bodies (the [call-sites atlas](pc-build-b-call-sites.md) excludes delegates, reflection and indirect dispatch).

| Row | Symbol | Role / direct callers |
|---:|---|---|
| 209 | `ItaConfigLoader.ParseHexList` | Split/trim/hex parse a config list; called by 210 at `0109` and `01BA`. |
| 210 | `ItaConfigLoader.LoadConfig` | Reads `ItemOptions.txt`, returns `ItaConfig`; called by 224 at `0000`. |
| 211 | `EslParser.GetRoomKey` | Formats `R<stage:X><room:X2>`; called directly by 217 at `00D0` and by lambda 732 at `0012` (`GetRoomKey(record[25],record[24])`). |
| 212 | `EslParser.GetRecordData` | Reads one 32-byte ESL record at an offset; called by 217 and lambda 736. |
| 213 | `EslParser.LoadExclusionsFromFile` | Defaults plus `Exclusions.txt` sections; called by 224 `0006`. |
| 214 | `EslParser.ShouldExcludeEnemy` | Byte/pair exclusion predicate; called by 216 and [port map](pc-build-b-port-map.md) already records its example vectors. |
| 215 | `EslParser.IsRoomWhitelisted` | Tests `(StageId*256)|RoomId` in `RoomWhitelist`; called by 216. |
| 216 | `EslParser.FindOffsetsInternal` | Scans one `.esl` in 32-byte records; called by 217. |
| 217 | `EslParser.ProcessEslDirectory` | Scans all `*.esl`, writes `StrictEslOutputs`, returns normal/strict maps; called by 224 `019D`. |
| 218 | `EslParser.WriteOffsetsToFile` | Writes one `0xXXXX` offset per line; called by 217. |
| 219 | `EslParser..cctor` | Initializes empty static sets and zero byte rule. |
| 220/221 | `ItaModifier.get_DefaultItemNumber` / `get_DefaultAuraType` | Return literal bytes `70` (`0x46`) and `3`; called by 223 `02C9`, `0355`. |
| 222 | `ItaModifier..cctor` | Compiles regexes, creates static `System.Random`, loads `ItaTemplate.txt`, computes line geometry. |
| 223 | `ItaModifier.ModifyItaFile` | Appends missing ITA blocks, rewrites headers/count, returns line numbers; called by 224 `04D3`, `06E1`. |
| 224 | `ItaParser.Start` | Full parser orchestration; direct call only `262:0141`. |
| 225/226 | `ItaParser..ctor` / `.cctor` | Empty instance ctor; static `ItaFileNameRegex`. No direct ctor caller. |
| 227 | `ItaRepack.ProcessAndCopyItaFiles` | Runs batch repacker, polls outputs, copies `*.ITA` to game data; direct call only `262:04E5`. |
| 228 | `ItaRepack..ctor` | Empty instance ctor; no direct caller. |
| 229 | `RE4RND_v2.ItaRoomLoader.ParseRoomFile` | Line-list to `List<int>`; called only by 230. |
| 230 | `RE4RND_v2.ItaRoomLoader.LoadRoomEntries` | Calls 229, builds `ItaRoom`; no direct caller. |

Related empty helpers `264 GetMainOffsetsFilePath` and `265 GetSecondaryOffsetsFilePath` also have no direct caller. `229` is reachable only through `230`. `229` is declared on `RE4RND_v2.ItaRoomLoader`; the distinct global-namespace `ItaRoomLoader.ParseRoomFile` (MethodDef 775, lambdas 872–874) used by 278/279 is documented in the [item pipeline](pc-build-b-item-pipeline.md) and is not this method.

## 1. Static fields, paths and inputs

### Globals paths (MethodDef 191 static initializer)

The parser uses process-relative paths. Method 191 (`0000`–`0224`) assigns `Globals.MainItemRandomizerPath = "./Tools/ItemRandomizerData/"` at `00E8`–`00ED`; the others are concatenations with trailing slashes:

| Field | Value / derivation | IL |
|---|---|---:|
| `DataPath` | `./../BIO4/Data/` | `0084`–`0093` |
| `MainItemRandomizerPath` | `./Tools/ItemRandomizerData/` | `00E8`–`00ED` |
| `OriginalItaPath` | `MainItemRandomizerPath + "ITA_Backup/"` | `00F2`–`0101` |
| `MainParserOutputsPath` | `MainItemRandomizerPath + "MainItaParserOutputs/"` | `0106`–`0115` |
| `SecondaryParserOutputsPath` | `MainItemRandomizerPath + "SecondaryItaParserOutputs/"` | `011A`–`0129` |
| `FinalItaOutputPath` | `MainItemRandomizerPath + "ItaFinalOutput/"` | `012E`–`013D` |
| `SecondaryItemNumberOffsetsPath` | `MainItemRandomizerPath + "SecondaryItemNumberOffsets/"` | `0142`–`0151` |
| `MainItemNumberOffsetsPath` | `MainItemRandomizerPath + "MainItemNumberOffsets/"` | `0156`–`0165` |
| `DefinitiveItaDumpPath` | `MainItemRandomizerPath + "DefinitiveItaFiles/"` | `017E`–`018D` |
| `EnemyKeyItemEntriesPath` | `MainItemRandomizerPath + "EnemyKeyItemEntries/"` | `0192`–`01A1` |
| `EnemyRegularItemEntriesPath` | `MainItemRandomizerPath + "EnemyRegularItemEntries/"` | `01A6`–`01B5` |

`262` runs `CopyFolder(OriginalItaPath, MainParserOutputsPath)` (`011E`) and `CopyFolder(OriginalItaPath, SecondaryParserOutputsPath)` (`012D`), then saves the current directory, calls `SetCurrentDirectory(MainItemRandomizerPath)` at `013C`, calls `ItaParser::Start` at `0141`, and restores the saved directory at `0146` (the saved string is held on the evaluation stack, not in a local; there is no `try/finally` around this restore). Therefore `Start`'s literal paths — `ItemOptions.txt`, `ItaTemplate.txt`, `ItaParserLog.txt`, `exclusions.txt`, `YourESLFiles`, `YourITAFiles` and the output directories — resolve under `./Tools/ItemRandomizerData/` in the normal 262 path. `CopyFolder`/`CopyAll` (245/246) recursively creates destination directories and copies files with overwrite `true`; `CopyFolder` is not used for `YourESLFiles`/`YourITAFiles`, which are read in place.

### ItaConfig fields (constructor 208) and LoadConfig inputs

`208` assigns its seven constructor arguments in this exact order: `RandomItemIds` (`IReadOnlyList<byte>`), `ItemSelectionMode` (`int`), `RandomAmountRange` (`ValueTuple<int,int>`), `AuraTypes` (`IReadOnlyList<byte>`), `AuraSetting` (`int`), `FolderNameMode` (`int`), `BatchMode` (`int`). Their defaults and `LoadConfig` sources:

| Config property | LoadConfig local/default | `ItemOptions.txt` data line (after comments/blanks removed) | Shipped file |
|---|---|---|---:|
| `RandomItemIds` | local 0 = `List<byte>{70}` | index 0, via 209 `ParseHexList` (`0101`–`010E`) | `0x46` |
| `ItemSelectionMode` | local 1 = `0` | index 1, `Int32.TryParse` (`0119`–`012C`) | `0` |
| `RandomAmountRange` | local 2 = `(1,1)` | index 2, split on `,` with `StringSplitOptions.None`, trim, exactly 2 ints (`0137`–`01A7`) | `0, 1` |
| `AuraTypes` | local 3 = `List<byte>{3}` | index 3, via 209 `ParseHexList` (`01B2`–`01BF`) | `0x03` |
| `AuraSetting` | local 4 = `0` | **not a file line**; set to `1` iff `AuraTypes.Count > 1` (`01FE`–`0207`) | `0` (count 1) |
| `FolderNameMode` | local 5 = `1` | index 4, `Int32.TryParse` (`01CA`–`01DD`) | `1` |
| `BatchMode` | local 6 = `0` | index 5, `Int32.TryParse` (`01E9`–`01FC`) | `1` |

`209 ParseHexList` (`0000`–`0088`) splits on char array `{44, 32}` (comma/space) with `RemoveEmptyEntries` (`ldc.i4.1`), maps lambda 722 `Replace("0x","")` + `Trim()`, filters `!IsNullOrEmpty` (lambda 723), and maps lambda 724 `Byte.TryParse(..., NumberStyles.HexNumber = 515, null, out b) ? b : 0`. The `"0x"` replacement is case-sensitive and is not a prefix-only operation; invalid/overflow tokens silently become byte `0`, not an exception.

`210 LoadConfig` (`0000`–`031C`):

- Defaults are built at `0000`–`002C`. If `File.Exists("ItemOptions.txt")` is false (`002E`–`0038`), it logs `\n[ERROR] Config file 'ItemOptions.txt' not found. Using safe default configuration.` (`003A`–`003F`) and returns the default `ItaConfig` (`0044`–`0053`).
- When the file exists, lines are read with `File.ReadAllLines` (`0066`–`006B`); each line is trimmed (`007C`), blank lines (`0083`–`008A`) and lines starting `#` after trim (`008C`–`0098`) are discarded (`0077`–`00A7`). If fewer than 6 data lines remain, it logs `[WARNING] ItemOptions.txt appears incomplete (<n> of 6 data lines found). Using default values for missing settings.` (`00B1`–`00F2`) and continues with the defaults for absent indexes. Extra lines beyond index 5 are ignored.
- It parses the six lines in the order shown by their list indexes `0`–`5` (`00F7`–`01FD`). Empty `RandomItemIds`/`AuraTypes` lists are replaced with `{70}`/`{3}` (`0209`–`0233`).
- A catch of `System.Exception` covers `0055`–`02EE` (`02EE`–`030D`), logging `[FATAL] Error loading configuration file: <message>. Reverting to safe defaults.` However the catch does not reset the locals: it returns `new ItaConfig(local0..local6)` using whatever values were assigned before the exception. (Only an exception after an earlier line succeeded can leave a partial non-default state; `ParseHexList` and `Int32.TryParse` failures themselves do not throw.)
- The final constructor call is at `030D`–`031C`.

### Exclusions input (213) and predicate (214/215)

`219 EslParser..cctor` (`0000`–`002E`) creates empty `IncludeBytes1: HashSet<byte>`, `ExcludeBytes2: HashSet<byte>`, `ExcludedBytePairs: HashSet<ushort>`, `RoomWhitelist: HashSet<ushort>`, and `RequiredByte0Value = 0`.

`213 LoadExclusionsFromFile(string filePath)` first **adds** these defaults without clearing the sets: `IncludeBytes1.Add(24)` (`0x18`, `0000`–`000C`), `ExcludeBytes2.Add(6)` (`0012`–`0018`), `ExcludedBytePairs.Add(14593)` (`0x3901`, `001E`–`0028`), `RequiredByte0Value = 0` (`0029`–`002A`), `RoomWhitelist.Clear()` (`002F`–`0034`). If `File.Exists(filePath)` is false (`0039`–`003F`), it logs `\n[INFO] Exclusions file '<path>' not found. Using default exclusions.` (`0041`–`0051`) and returns. Note the literal passed by 224 is `"exclusions.txt"` (lowercase); the shipped file is `Exclusions.txt`. On Windows this matches case-insensitively; on a case-sensitive filesystem the missing-file branch would run.

When the file exists (`0058`–`03D6`):

- Logs `[INFO] Loading exclusions from '<path>'...`; clears all three exclusion sets (`006D`–`0086`), sets current section null, reads all lines (`008D`–`0093`), and loops (`0096`–`0306`). For each line: trim; skip empty and lines starting `#`; a line starting `[` and ending `]` sets `currentSection = line.ToUpperInvariant()` and continues (`00BF`–`00E0`). Data before any header is ignored. Section names are compared exactly as uppercase bracket strings.
- `[BYTE_00_EXCLUSION]` (`00EB`–`0114`): the first non-comment line is parsed with decimal `Byte.TryParse(string, out byte)` (not hex). Only `0` or `1` is stored in `RequiredByte0Value`; whether the parse succeeds or not, the section is cleared to null at `0112` (`ldnull; stloc.0`), so a second data line is ignored.
- Other data lines are split on `{',' , ' '}` with `RemoveEmptyEntries`; each token goes through lambda 728 (`Replace("0x","")` + `Trim()`) and lambda 729 (`!IsNullOrEmpty`), then is processed in order (`0187`–`02F9`):
  - `[BYTE_01]` / `[BYTE_02]`: `Byte.Parse(token, NumberStyles.HexNumber=515)` (`01C7`–`01D3`), add to `IncludeBytes1` or `ExcludeBytes2` according to the section (`01D5`–`020C`).
  - `[TWO_BYTE_GROUPS]`: `UInt16.Parse(token, NumberStyles.HexNumber=515)` (`0211`–`021D`), add to `ExcludedBytePairs` (`021F`–`022B`).
  - `[ROOM_WHITELIST]`: token must start with `r` (`StringComparison.OrdinalIgnoreCase` = 5) and length >= 3 (`022E`–`0245`); stage is one character `Substring(1,1)` and room is the remainder `Substring(2)` (`0247`–`0258`); both are parsed with `Byte.TryParse(..., NumberStyles.HexNumber=515, InvariantCulture)` (`025A`–`0280`); if both succeed the key `(stage*256)|room` is added (`0282`–`029C`). Thus `r100` -> `0x0100`, `r21d` -> `0x021D`, `r40e` -> `0x040E`.
  - An inner catch of `FormatException` (`018E`–`029F`, handler `029F`–`02ED`) logs `[ERROR] Invalid hex value/format '<token>' found in section <section>. Skipping.` and continues with the next token. Note `Byte.Parse` overflow is `OverflowException`, not this inner catch.
- After the loop, logs counts and `Byte 00 Requirement` (`030B`–`03D6`). An outer catch of `System.Exception` (`0058`–`03DD`, handler `03DD`–`0449`) logs `[FATAL] Error loading exclusions file: <message>. Reverting to safe defaults.`, clears `IncludeBytes1`, `ExcludeBytes2`, `ExcludedBytePairs`, sets `RequiredByte0Value=0`, and re-adds the same defaults `24`, `6`, `14593` — but it does **not** clear `RoomWhitelist`, so entries parsed before the exception remain.

`214 ShouldExcludeEnemy(byte[] enemyRecord)` (`0000`–`005C`) returns `true` (exclude) when: record is null or length < 3 (`0000`–`000A`); `RequiredByte0Value == 1` and byte 0 != 1 (`0017`–`0024`); `!IncludeBytes1.Contains(byte1)` or `ExcludeBytes2.Contains(byte2)` (`0025`–`0040`); or `ExcludedBytePairs.Contains((ushort)((byte1*256)|byte2))` (`0041`–`005A`). Otherwise returns `false` at `005B`. The port map's shipped-file examples (`01 11 00` pass; `01 11 06`, `01 18 00`, `01 35 00` fail) are consistent with these branches; the predicate alone is not a whole-item-drop or placement guarantee.

### Template and static RNG (222)

`222 ItaModifier..cctor` (`0000`–`00D1`) creates four `Regex` objects with `RegexOptions.Compiled` (value 8):

| Field | Pattern |
|---|---|
| `EtsIdRegex` | `ETS_ID = 0x([0-9A-Fa-f]+)` |
| `ItemDataCountRegex` | `ItemDataCount = (\d+)` |
| `DataBlockIndexRegex` | `(DataBlockIndex\|Offset\[126\.\.127\]) = 0x([0-9A-Fa-f]+)` |
| `AppearanceTypeRegex` | `AppearanceType = 0x([0-9A-Fa-f]+)` |

At `0040`–`0045` it creates **`Random = new System.Random()`** (parameterless; a separate time/thread-seeded generator, not the generation `Random` passed into 262/362). At `004A`–`0054` it reads `ItaTemplate.txt` from the current directory into `ItaTemplate`; at `0059`–`0075` it splits on `Environment.NewLine` and stores the array length in `LinesPerBlock`; at `007A`–`008F` it finds the first line index whose `Trim().StartsWith("ItemNumber = 0x{4}")` (lambda 739) and stores it in `RelativeItemNumberLine`.

The shipped `ItaTemplate.txt` bytes are 46 CRLF-terminated lines (`1168` bytes); splitting on `Environment.NewLine` with `StringSplitOptions.None` yields **47** entries (the trailing empty element is included), so `LinesPerBlock = 47`, and `ItemNumber = 0x{4}` is at 0-based index **33** (`RelativeItemNumberLine = 33`). These are static file-derived values; a different template file changes both numbers.

If the marker index is `-1` (`0094`–`00A6`) it throws `InvalidOperationException` with message `FATAL: ItaTemplate.txt must contain the line 'ItemNumber = 0x{4}' exactly once to determine line offsets.` (the code uses `FindIndex`, so it does not actually test for multiple occurrences). The throw at `00A6` is inside the `004A`–`00A9` try region; the general catch at `00BA`–`00D1` therefore wraps it in `InvalidOperationException("FATAL: Failed to read template file 'ItaTemplate.txt'. Error: " + ex.Message)`. A missing file is caught specifically at `00A9`–`00BA` and replaced by `new FileNotFoundException("FATAL: The required template file 'ItaTemplate.txt' was not found in the executable directory.", "ItaTemplate.txt")`. The static constructor runs on first use of `ItaModifier` (223), which occurs inside `Start` after 262 has set the directory to `MainItemRandomizerPath`.

### Parser file regex (226)

`226 ItaParser..cctor` assigns `ItaFileNameRegex = new Regex("r([0-9A-Fa-f])([0-9A-Fa-f]{2})_\\d+\\.txt$", RegexOptions.IgnoreCase | RegexOptions.Compiled)` (`0000`–`000C`, option value 9). This is applied only to `Path.GetFileName` results; it requires a single hex stage digit, two hex room digits, `_digits.txt`, and end of name.

## 2. ESL record reading, keys and scans (211–218)

### 211 `GetRoomKey(byte stageId, byte roomId)`

Interpolated handler (`0000`–`0036`) builds `"R" + stageId.ToString("X") + roomId.ToString("X2")`: the stage gets no fixed width (`"X"`), the room is at least two uppercase hex digits (`"X2"`). Examples: `(1, 0x00)` -> `R100`; `(2, 0x0A)` -> `R20A`. Callers pass `record[25]` as `stageId` and `record[24]` as `roomId` (`217:00C6`–`00D0`, lambda 732).

### 212 `GetRecordData(string filePath, int offset)`

`0000`–`0014` opens `new FileStream(filePath, FileMode.Open = 3, FileAccess.Read = 1)` and `new BinaryReader(stream, Encoding.Default)`. It seeks to `offset` from `SeekOrigin.Begin` (`0015`–`001E`). At `001F`–`002F`, if `stream.Position > stream.Length - 32`, it skips the read and returns `null` (`003C` -> `0059`); otherwise it calls `ReadBytes(32)` (`0031`–`0039`) and returns that array (`005B`). Nested `using` finally blocks dispose the reader and stream (`003E`–`0054`). A catch-all clause for `System.Object` (`0000`–`0056`, handler `0056`–`0059`) returns `null` on any exception (including seek/read/argument failures). It does not validate that offset is non-negative or aligned; callers supply 32-byte aligned positions.

### 215 `IsRoomWhitelisted(EntityCriteria criteria)`

`0000`–`0022`: computes `(criteria.StageId * 256) | criteria.RoomId` as `ushort` and returns `RoomWhitelist.Contains(key)`. `EntityCriteria` constructor 200 assigns arg 1 to `StageId`, arg 2 to `RoomId`.

### 216 `FindOffsetsInternal(string filePath, List<EntityCriteria> criteriaList, bool isStrict)`

IL `0000`–`0162`; return type `List<(int Offset, string FileName)>`; parameter name for arg 3 is `isStrict`. Local 1 is `Path.GetFileName(filePath)` (not full path). Local 2 is a `HashSet<ushort>` built by `criteriaList.Select(c => (c.StageId*256)|c.RoomId)` via lambda 730 (so `Start`'s criteria set is the filter). It opens the file with the same `FileStream(path, FileMode.Open, FileAccess.Read)` + `BinaryReader(stream, Encoding.Default)` (`0038`–`004C`), starting an implicit file-position loop at `0` (`long local5`).

Loop condition at `00E8`–`00F8` is `stream.Position <= stream.Length - 32` (`ble` to body at `0057`). Each iteration:

1. Reads 32 bytes (`0057`–`0060`); `byte24 = record[24]` (local 7), `byte25 = record[25]` (local 8).
2. If both are zero (`0070`–`0080`), skips the record and advances position by 32.
3. If `!criteriaSet.Contains((ushort)((byte25*256)|byte24))` (`0082`–`0094`), skips to the position advance.
4. `isStrict == false` (`00C1`–`00CC`): accepts iff `!ShouldExcludeEnemy(record)`.
   `isStrict == true` (`009C`–`00BF`): requires `IsRoomWhitelisted(new EntityCriteria(byte25, byte24))` **and** `!ShouldExcludeEnemy(record)` **and** `record[0] == 1`.
5. If accepted, adds `(int)position, fileName` to the result list (`00D1`–`00DB`). Every iteration advances position by 32 (`00E0`–`00E6`); thus positions are the raw 32-byte record starts, not indices.

A filter clause (`0038`–`0119`, filter at `0119`, handler `0142`–`0161`) catches `IOException` or `FileNotFoundException`; its handler logs `Error reading <fileName>: <message>` and returns the records accumulated so far. Other exception types propagate. The method disposes the reader and stream via finally clauses (`00FF`–`0117`). It performs no random draw and no writes.

### 217 `ProcessEslDirectory(string eslSourceDirectory, List<EntityCriteria> criteriaList, string strictOutputDirectory)`

IL `0000`–`0320`; returns a tuple of two dictionaries: `Dictionary<string,List<(int Offset,string FileName)>>` (normal scan, keyed by room key) and `Dictionary<string,List<int>>` (strict scan, keyed by room key, deduped against earlier ESL files).

- `000C`–`0018`: `Directory.GetFiles(eslSourceDirectory, "*.esl", SearchOption.TopDirectoryOnly = 0)`; logs `\nStarting ESL batch processing (<n> files found)...`.
- For each ESL path (`0057`–`0303`):
  - `local7 = Path.GetFileNameWithoutExtension(eslFilePath)` (`006F`–`007B`).
  - Calls `FindOffsetsInternal(eslFilePath, criteriaList, false)` at `0084`–`0086` and `FindOffsetsInternal(..., true)` at `0092`–`0094` (strict result stored local 8).
  - Iterates the **normal** result list (`009B`–`0106`): calls `GetRecordData(eslFilePath, tuple.Item1)` (`00BB`), skips null (`00C2`–`00C4`), computes `key = GetRoomKey(record[25], record[24])` (`00C8`–`00D5`), and appends the tuple `(Offset, FileName)` to `local0[key]`, creating the list if needed (`00D7`–`00F8`). The tuple's FileName comes from 216's `Path.GetFileName`, not the full path.
  - Processes the **strict** result list (`0116`–`02FD`) with LINQ: `Select` lambda 736 creates `{ Offset = tuple.Item1, RowData = GetRecordData(eslFilePath, tuple.Item1) }`; `Where` lambda 731 keeps `RowData != null`; `GroupBy` lambda 732 groups by `GetRoomKey(RowData[25], RowData[24])`.
  - First enumeration of the groups (`017D`–`01E9`): for each group key, gets/creates `local1[key]` and calls `AddRange(group.Select(lambda733 Offset).Except(existing))` (`01AE`–`01DD`, with lambda 733 returning `Offset`). `Except` yields distinct source offsets not already in the existing list, so `local1` accumulates distinct strict offsets per room key across all ESL files. (Because `GroupBy` is deferred over a `Select` that reads the file, the second enumeration below re-reads the same strict record offsets.)
  - Second enumeration (`01F9`–`02EF`): builds `new EntityCriteria(firstRow[25], firstRow[24])` (`0210`–`0230`), takes `group.Select(lambda734 Offset).ToList()` (lambda 734 also returns `Offset`, `0256`–`025B`), formats a filename with `Path.GetFileNameWithoutExtension(eslPath) + "_" + stageId.ToString("X2") + roomId.ToString("X2") + ".txt"` (`0260`–`02C9`; e.g. `emleon00_0100.txt`), combines it with `strictOutputDirectory` (`02D2`–`02DA`), and calls `218 WriteOffsetsToFile(offsets, path)` at `02DE`. This written list is the group's full offset list for that ESL/room (not the cross-file `Except` result in `local1`).
- `0318`–`031F`: returns `new ValueTuple(local0, local1)`. There are no catch clauses in 217 (only foreach finally blocks); IO errors not swallowed inside 212/216/218 can propagate out.

### 218 `WriteOffsetsToFile(List<int> offsets, string outputFilePath)`

`0000`–`0008`: if `offsets.Count == 0`, returns immediately without creating the file. `000A`–`0010` opens `new StreamWriter(outputFilePath)`. For each `int offset` (`001A`–`005C`), builds `"0x" + offset.ToString("X4")` (`002B`–`004B`) and writes it as a line (`004C`–`004E`). After disposal (`0011`–`0078`), logs `-> Wrote <offsets.Count> offsets to: <outputFilePath>` (`0078`–`00B6`). A catch of `System.IO.IOException` (`000A`–`00BD`, handler `00BD`–`00D7`) logs `An error occurred while writing the file: <message>` and returns; other exception types propagate.

## 3. Start (224), template line offsets and ModifyItaFile (223)

### 224 `ItaParser.Start()`

IL `0000`–`07DE`; no parameters, `void`. It has no direct caller other than 262 `0141`. Ordered phases:

| IL offsets | Action |
|---|---|
| `0000`–`0005` | `local0 = ItaConfigLoader.LoadConfig()`; logs from this call go to `ItaParserLog.txt` via 196 `File.AppendAllLines`. |
| `0006`–`000F` | `EslParser.LoadExclusionsFromFile("exclusions.txt")`. |
| `0010`–`001F` | `File.WriteAllText("ItaParserLog.txt", "")` — **this truncates the log after the config and exclusions messages were already appended**, so those messages are not preserved in the final log. |
| `001F`–`0041` | Checks `Directory.Exists("YourESLFiles")` and `Directory.Exists("YourITAFiles")`. If either is missing, logs `\n[ERROR] Please ensure both 'YourESLFiles' (ESL) and 'YourITAFiles' (ITA) directories exist.` and returns immediately (`0041`). |
| `0042`–`0078` | Creates `MainItaParserOutputs`, `MainItemNumberOffsets`, `SecondaryItemNumberOffsets`, `StrictEslOutputs`, `SecondaryItaParserOutputs` (relative to cwd). |
| `0079`–`00B9` | Logs `Starting Consolidated Parser. Output Mode: <Single Root Folder or Unique Subfolders>. Batch Mode: <OFF (Manual Confirmation) or ON (Auto-Overwrite)>.` using `FolderNameMode == 1` and `BatchMode == 1`. |
| `00B9`–`015A` | Overwrite gate: `mainEmpty = !Directory.EnumerateFileSystemEntries("MainItaParserOutputs").Any()`, `secondaryEmpty = !...SecondaryItaParserOutputs...Any()`. If either directory is non-empty and `BatchMode == 0`, logs `\n!!! WARNING !!!\nOne or more output folders are NOT empty.`, writes `Proceeding will OVERWRITE any matching files. Continue? (Y/N): ` with `Console.Write`, reads `Console.ReadLine()` and compares `.Equals("Y", OrdinalIgnoreCase)`; if not equal logs `\nOperation cancelled by user. Exiting program.` and returns (`0133`–`013D`). Both-empty also skips the prompt even when `BatchMode == 0`. Any nonzero `BatchMode` skips the prompt (`0106`–`010B`); if `BatchMode == 1` and at least one is non-empty, logs `\n[INFO] Batch Mode is ON. Proceeding with automatic file overwrite.` (`0150`–`0155`). The `ReadLine()` result has no null guard (`String.Equals` is called on it). In the 262 path `CopyFolder` has just populated both output directories, so a missing/invalid `ItemOptions.txt` (BatchMode fallback 0) enters this console prompt. |
| `015A`–`0192` | Builds `local1 = new List<EntityCriteria>` for every stage byte `1..3` and room byte `0..51` inclusive (`stage` loop at `0165`–`0191`: stage `< 4`, room `< 52`) — 156 entries — by `EntityCriteria(stage, room)`. |
| `0192`–`01AE` | `ProcessEslDirectory("YourESLFiles", local1, "StrictEslOutputs")`; stores its normal dictionary in `local2` and strict dictionary in `local3`. |
| `01AF`–`02AC` | **Primary deduplication:** for each `local2` key/value, inserts each `tuple.Item1` offset into a `HashSet<int>` (`01F9`–`0216`), counts collisions in `local5`, stores `local4[key] = set.ToList()` (`0231`–`023C`). If collisions > 0 logs `WARNING: <n> duplicated offsets were found across different ESL files for the same room. They have been ignored.`; otherwise logs `- No duplicate offsets detected in primary data.` |
| `02AC`–`039D` | **Secondary selection:** for every key in `local4` (`02C3`–`0335`), increments total count `local7`; if `local3.TryGetValue(key)` succeeds and its list is non-empty, stores `local6[key] = local3List.Distinct().ToList()` and increments `local8`; otherwise stores an empty `List<int>` for that key. Logs `- Total rooms with primary data considered for Secondary Output: <local7>` and `- Rooms where Strict Priority offsets were used: <local8>`. |
| `039D`–`03B3` | `files9 = Directory.GetFiles("YourITAFiles", "r*.txt")` (default top-directory search; no sort); logs `\n--- ITA File Modification (Primary and Secondary) ---`. |
| `03B8`–`05C1` | **Primary pass** over `files9`: for each file, `fileName = Path.GetFileName(file)`, match `ItaFileNameRegex` (`03D4`–`03E9`); derive `key = ("R" + group1 + group2).ToUpper()` (`03EE`–`0429`, e.g. `r100_030.txt` -> `R100`); skip if `!local4.TryGetValue(key, out offsets)` (`042B`–`0436`). Logs `\n--- Processing PRIMARY ITA file: <fileName> (Key: <key>) ---` (`043B`–`0482`). With `FolderNameMode == 1`, creates `MainItaParserOutputs/<Path.GetFileNameWithoutExtension(fileName)>` (`0491`–`04AF`); otherwise uses `MainItaParserOutputs` flat (`04B2`–`04B7`). Output path is `Combine(baseDir, fileName)` (`04B9`–`04C2`); `File.Copy(sourceFile, outputPath, true)` (`04C4`–`04C9`) then `ModifyItaFile(outputPath, offsets, local0)` (`04CE`–`04D8`). If the returned list count > 0 (`04DA`–`04E2`), writes `MainItemNumberOffsets/<key.ToLower()>.txt` with one decimal value per line (`04E7`–`0530`; lambdas 743 convert int to string with no +1) and logs `-> Saved <n> ItemNumber line offsets to MainItemNumberOffsets/<file>.` (`0535`–`058D`). Writing errors are caught (`Exception` around `0508`–`0594`, handler `0594`–`05B5`) and logged `[ERROR] Failed to write offset file <file>: <message>`; copy/Modify exceptions are not caught here. |
| `05C6`–`07CF` | **Secondary pass** over the same `files9`: same regex/key derivation (`05D9`–`0637`), now `if (!local6.TryGetValue(key, out offsets)) skip` (`0639`–`0644`). Logs `\n--- Processing SECONDARY ITA file: <fileName> (Key: <key>) ---` (`0649`–`0690`); same `FolderNameMode` output-directory choice under `SecondaryItaParserOutputs` (`0695`–`06D0`); copies the source file from `YourITAFiles` with overwrite `true` (`06D2`–`06D7`) and calls `ModifyItaFile(outputPath, offsets, local0)` (`06DC`–`06E6`). If returned count > 0, writes `SecondaryItemNumberOffsets/<key.ToLower()>.txt` via lambda 744 (`06E8`–`0743`) and logs the analogous saved message; write exceptions caught and logged `[ERROR] Failed to write offset file <file>: <message>` (`0708`–`07C3`). |
| `07D4`–`07DE` | Logs `\nAll processing complete.` and returns. |

There is no checkbox read in 224; it can run whenever called. `Start` does not sort the `files9` array from `Directory.GetFiles`, so cross-room processing/log order follows filesystem enumeration; per-room new blocks are sorted by 223. `YourItaFiles`/`YourESLFiles` sources are only read; the modified files are the copies in `MainItaParserOutputs`/`SecondaryItaParserOutputs`.

### 223 `ItaModifier.ModifyItaFile(string itaFilePath, List<int> eslOffsets, ItaConfig config)`

IL `0000`–`05FE`; returns `List<int>` of new 1-based ItemNumber line numbers. There are no catch clauses; only the three foreach finally clauses (`0045`–`0182`, `01B4`–`01E0`, `026A`–`0447`).

1. **Missing file guard** (`0000`–`001D`): if `!File.Exists(itaFilePath)`, logs `Error: ITA file not found at <itaFilePath>` and returns a new empty `List<int>` (no write).
2. **Read and first scan** (`001E`–`01A4`): `lines = File.ReadAllLines(itaFilePath).ToList()`. Locals: `local2` ItemDataCount (initial 0), `local3` maximum DataBlockIndex (initial -1), `local4` in-block flag (false), `local5` appearance-is-1 flag (false), `local6` last ETS_ID (`-1`), `local1` `HashSet<int>`.
   - For each line, if `line.StartsWith("# Item Data ")` at `0053`–`005F`: flush previous block into `local1` if `local4 && local5 && local6 != -1` (`0061`–`0075`, `local1.Add(local6)`), then set `local4=true`, `local5=false`, `local6=-1` (`0076`–`007D`). The check is on the untrimmed line, and `local4` stays true after the first block.
   - `ItemDataCountRegex.Match(line)` (`007F`–`0094`): if group 1 parses as decimal int, `local2 = parsed` (`0096`–`00B3`); last matching line wins.
   - While `local4` (`00B4`–`0134`): `AppearanceTypeRegex.Match(line)` (`00B8`–`00CD`), parse group 1 as hex (`NumberStyles.HexNumber=515`, `IFormatProvider null`) with `Int32.TryParse`; set `local5 = true` only when value == 1 (`00F0`–`00F6`). `EtsIdRegex.Match(line)` (`00F8`–`010D`), parse group 1 as hex and store in `local6` on success (`010F`–`0132`). It never sets `local5` back to false within a block.
   - Independently of `local4`, `DataBlockIndexRegex.Match(line)` (`0134`–`0149`) parses group 2 as hex (`014B`–`016A`); if parsed > `local3`, `local3 = parsed` (`016C`–`0173`). The pattern matches either `DataBlockIndex` or `Offset[126..127]` assignments on any line; max over the whole file.
   - After the loop, flush the last block into `local1` under the same `local4 && local5 && local6 != -1` condition (`0190`–`01A4`). Thus an existing `ETS_ID` suppresses a new block only if its block has `AppearanceType = 0x1` and a parseable `ETS_ID`; stray or non-1-appearance blocks do not enter `local1`.
3. **Missing block list** (`01A5`–`01F5`): for each `offset` in `eslOffsets` (arg 2), compute **`block = offset / 32`** (`01BD`–`01C0`, signed integer division); if `!local1.Contains(block)`, append `block` to `local7` (`01C2`–`01D0`). If `local7.Count == 0` (`01EE`–`01F6`), logs `- No missing ETS_IDs found in <Path.GetFileName(itaFilePath)>. No modifications made.` (`01F7`–`020C`) and returns a new empty `List<int>` (`0211`–`0216`); no write.
4. **Per-file state** (`0217`–`023D`): `local8 = lines.Count + 2`; `local9 = new List<int>()` (returned line numbers); `local10 = new StringBuilder()`; `local11 = local3 + 1` (next DataBlockIndex, `0` if no previous match); `local12 = local2` (ItemDataCount counter); `local13 = 1` (static amount counter); `local14 = 0` (new block counter).
5. **New-block loop** (`023D`–`0445`): iterates `local7.OrderBy(x => x)` (lambda 740 returns the int unchanged, so ascending missing block index). For each missing block `local35`:
   - `local36 = local35 * 32` (byte offset).
   - Item ID `local37`: `027F`–`02D3`. If `config.ItemSelectionMode == 1` and `RandomItemIds.Count > 1`, draw `ItaModifier.Random.Next(RandomItemIds.Count)` (`0298`–`02AE`) and take that index; otherwise `RandomItemIds.FirstOrDefault(ItaModifier.DefaultItemNumber = 70)` (empty list -> `0x46`).
   - Amount `local38`: `02D5`–`030B`. If `config.ItemSelectionMode == 1`, draw `Random.Next(RandomAmountRange.Item1, RandomAmountRange.Item2 + 1)` (`02DF`–`0303`, so the upper bound is effectively inclusive); otherwise use `local13` (`1, 2, 3, ...` per new block within this file; it is incremented at `042D`–`0431`).
   - Aura `local39`: `030B`–`0361`. If `config.AuraSetting == 1` and `AuraTypes.Count > 1`, draw `Random.Next(AuraTypes.Count)` (`0324`–`034A`); otherwise `AuraTypes.FirstOrDefault(ItaModifier.DefaultAuraType = 3)` (empty list -> `3`).
   - Line number `local40 = local8 + local14*LinesPerBlock + RelativeItemNumberLine` (`0361`–`0372`); append to `local9` (`0374`–`0378`).
   - Build formatting argument strings (`037D`–`03D8`) and `String.Format(ItaTemplate, [7 args])` (`03DA`–`040D`): arg 0 = `local12.ToString()` (`ItemDataCount` header number), arg 1 = `local11.ToString("X")` (`DataBlockIndex`), arg 2 = `local35.ToString("X")` (`ETS_ID`), arg 3 = `local38.ToString("X")` (`Amount`), arg 4 = `local37.ToString("X")` (`ItemNumber`), arg 5 = `local39.ToString("X")` (`AuraType`), arg 6 = `local36.ToString("X4")` (enemy byte offset in header). Append formatted block and `AppendLine()` to `local10` (`040F`–`0420`); increment `local12`, `local11`, `local13`, `local14` (`0421`–`0437`).
6. **Rewrite original lines** (`0453`–`053B`): `local15 = new StringBuilder()`; `local16 = local2 + local7.Count` (new total block count); `local17 = 0` (renumbered `# Item Data ` header counter); `local18 = false` (ItemDataCount replaced flag); `local19 = lines.Count - 1`, decremented while `>= 0 && IsNullOrWhiteSpace(lines[local19])` (`0475`–`048F`). Loop `i = 0..local19` (`0494`–`0537`):
   - if `!local18 && ItemDataCountRegex.IsMatch(line)`: output line `"ItemDataCount = " + local16`, set `local18=true` (`04A7`–`04E4`);
   - else if `line.StartsWith("# Item Data ") && i > 0`: output line `"# Item Data " + local17`, increment `local17` (`04E6`–`0525`);
   - append the original/output line (`0527`–`0530`). Only the first matching `ItemDataCount` line is rewritten; `# Item Data ` headers at index 0 are not renumbered; trailing whitespace-only lines are dropped by the `local19` bound.
7. **Write output** (`0540`–`05F9`): `local15.AppendLine()` (`0540`–`0547`); `local20 = local10.ToString().TrimEnd('\r','\n')` (`0548`–`0564`); append it (`0566`–`056F`); `local21 = local15.ToString().TrimEnd() + Environment.NewLine` (`0570`–`058A`); `File.WriteAllText(itaFilePath, local21)` (`058C`–`058F`); log `-> Successfully added <local7.Count> new blocks to <Path.GetFileName(itaFilePath)>. Total blocks: <local16>.` (`0594`–`05F9`); return `local9` (`05FE`).

The returned values are 1-based line numbers in the rewritten ITA file under the no-trailing-blank-line layout used by the shipped `YourItaFiles`: `local8 = lines.Count + 2` plus `k*LinesPerBlock + RelativeItemNumberLine`. For the shipped template (`LinesPerBlock=47`, `RelativeItemNumberLine=33`) and the shipped `r100_030.txt` (`1129` lines, no trailing blank lines), the first formula value is `1129 + 2 + 33 = 1164`; the bundled `MainItemNumberOffsets/r100.txt` begins `1164` and then increments by 47; the bundled `MainItaParserOutputs/r100_030/r100_030.txt` has its new `ItemNumber` lines at those positions (sample intermediate, not a PC run). If an input file *did* have trailing blank lines, the rewrite loop drops them (`local19`) while `local8` still uses `lines.Count`, so the returned positions would overstate the actual line numbers by the number of dropped trailing blank lines.

**RNG boundary:** 223 uses only `ItaModifier.Random`, created once in 222 `0040`–`0045` with `new System.Random()`; it never reads `rndInst` from 262/362. With shipped `ItemOptions.txt` (`ItemSelectionMode=0`, `AuraTypes.Count=1`, `AuraSetting=0`), there are **no random draws** in 223: item ID is the first/default `0x46`, amount is the per-block increment, aura is `3`. With random mode, draws occur in ascending missing-block order per file, and file order comes from `Directory.GetFiles` (unsorted). PC seed parity therefore does not pin these parser draws.

## 4. ProcessAndCopyItaFiles (227) and the 262 handoff

### Caller state before 227

`262 MainItemRandomizer`:
- At `0010`–`003D` deletes `FinalItaOutputPath/*.ITA`; `003F`–`006C` deletes directories matching `FinalItaOutputPath/r???_???` recursively; `006E`–`00C0` deletes directories under `MainParserOutputsPath` and `SecondaryParserOutputsPath`; `00C2`–`0112` deletes files under `SecondaryItemNumberOffsetsPath` and `MainItemNumberOffsetsPath`.
- `0114`–`0146` copies `OriginalItaPath` into both parser output roots, changes cwd to `MainItemRandomizerPath`, calls 224 `Start`, restores cwd.
- After 276/253/etc., `0435`–`04BA` writes every room's `ItaTextDump` to `MainItemRandomizerPath + "ItaFinalOutput\\" + id + "\\" + id + ".txt"` where `id = GetItaFileName(room.FileName).Substring(length-12, 8)` (for a path ending `r100_030.txt`, `r100_030`).
- At `04DD`–`04E5` calls `ItaRepack.ProcessAndCopyItaFiles(local0, local1, statusLabel)`: `local0` is the open `FullItemLog` `StreamWriter`, `local1` is the `List<ItaRoom>` from 253 `InitializeAllRooms`, and `statusLabel` is the form label. 262 wraps the body in a writer-disposal finally (`0010`–`04EC`, handler `04EC`–`04F6`); an exception from 227 propagates after that finally and is caught by `362`'s `Exception` handler around `0352`–`036D`, which reports `Item randomization failed: ...`.

### 227 exact behavior

Signature `void ProcessAndCopyItaFiles(StreamWriter sw, List<ItaRoom> allRoomList, Label statusLabel)`; IL `0000`–`02B7`, no catch clauses (only three foreach finally clauses at `007E`–`00A5`, `0183`–`01C8`, `01E9`–`029B`). It receives no parser paths as parameters; it reads the Globals paths.

1. `0000`–`0006`: `statusLabel.Text = "Repacking item files..."`.
2. `000B`–`0058`: creates `Process`; sets `StartInfo.WindowStyle = 2` (`ProcessWindowStyle.Minimized`, `0017`–`0018`), `WorkingDirectory = Path.GetFullPath(FinalItaOutputPath)` (`001E`–`002D`), `FileName = Path.Combine(Path.GetFullPath(FinalItaOutputPath), "ITA_Repack.bat")` (`0033`–`004C`), `UseShellExecute = false` (`0052`–`0058`). No `Arguments` are set.
3. `005D`–`0062`: local 1 = `new List<string>()` (see dead list below).
4. `0063`–`00A4`: deletes every root file matching `Directory.GetFiles(FinalItaOutputPath, "*.ITA")` (`String.ToList` via `Enumerable.ToList` at `0072`) with `File.Delete` (`0087`). It does not recurse and does not delete subdirectories or other files.
5. `00A5`–`00AF`: `local2 = allRoomList.Count`; `local3 = 0`; `local4 = false`.
6. `00B1`–`00D9`: `sw.WriteLine("Starting Ita file repacking:")`; status text `"Repacking item files..."`; `statusLabel.Refresh()` twice (`00C8`, `00CE`); calls `Process.Start()` and discards its bool result (`00D3`–`00D9`). `Process.Start()` is inside no catch; a missing/non-startable batch throws out of 227.
7. `00DA`–`00DE`: `Thread.Sleep(15 * allRoomList.Count)` milliseconds.
8. **Polling loop** `00E3`–`0155`:
   - At `00E5`–`00F6` computes `local3 = Directory.GetFiles(FinalItaOutputPath, "*.ITA").Length`.
   - At `00F7`–`00FF` sets `local4 = (local3 == local2)`; if equal jumps to `0153` and leaves the loop. Otherwise (`0101`–`013E`) writes `"-<local3> files processed,<local2-local3> files remaining."` to `sw`, sleeps 50 ms (`0143`–`0145`), recomputes `local4 = !(local3 < local2)` (`014a`–`0151`, i.e. `local3 >= local2`), and goes back to the `0153`/`00E5` check. Thus it terminates when the count equals `local2` on the equality check, or after that progress log when count is >= `local2`; if the batch produces fewer `*.ITA` files than `allRoomList.Count` and never reaches it, this loop has **no timeout** and runs indefinitely. There is no cancellation check.
9. `0157`–`0168`: if `local4` true, writes `Ita repacking completed ({0} files processed.)` with the last `local3` value.
10. `016D`–`017A`: `Thread.Sleep(100)`; `Process.CloseMainWindow()` and discards the bool result; no `Kill`, `WaitForExit` or `Dispose`.
11. `017B`–`01C7`: enumerates `allRoomList`, calls `MainForm.GetFullItaPath(room.FileName)` (`0191`) and adds `fullPath.Substring(0, fullPath.Length - 4)` to local 1 (`0198`–`01AA`). **This local list is never read afterwards** (only `stloc.1` at `0062`, `ldloc.1` at `0198`, and `Add` at `01AA`); it is a dead store except for the path-resolution side effect, which can throw if `GetItaFileName` finds no match (267 uses `[0]`).
12. `01C8`–`01D4`: writes `Repacking/copying: ` to `sw`; sets `local7 = 0` (copied count).
13. `01D6`–`01DC`: status text `"Copying ITA files..."`.
14. `01E1`–`0286`: for each `ItaRoom` in `allRoomList`:
    - `id = MainForm.GetItaFileName(room.FileName).Substring(length - 12, 8)` (`01F7`–`0212`; e.g. `r100_030`).
    - `local12 = FinalItaOutputPath + id + ".ITA"` (`0214`–`0225`).
    - `local13 = DataPath + room.FileName + "/0000.ITA"` (`0227`–`023D`); with `DataPath = "./../BIO4/Data/"` this is `./../BIO4/Data/<room.FileName>/0000.ITA`.
    - `sw.WriteLine("Copying: " + local12 + " -> " + local13)` (`023F`–`0253`).
    - `Directory.CreateDirectory(DataPath + room.FileName)` (`0258`–`026E`), return value discarded.
    - `File.Copy(local12, local13, true)` (`026F`–`0274`, overwrite true); increment `local7` (`0279`–`027D`).
15. `029B`–`02B7`: `sw.WriteLine("Copied " + local7 + " ITA files correctly.")`; returns.

**Repack writes/process boundary:** the managed code does not implement ITA packing. It launches the shipped `Tools/ItemRandomizerData/ItaFinalOutput/ITA_Repack.bat` (file bytes `RE4UHD_ITA_Tool.exe -p`, no trailing newline) with `WorkingDirectory` equal to the full `ItaFinalOutput` path; the adjacent shipped `RE4UHD_ITA_Tool.exe` is a separate native/external program whose packing behavior is not in managed IL and was not traced. 227's only output-file writes are the deletion of root `*.ITA` and the `File.Copy` overwrite into `DataPath/<room>/0000.ITA`; the batch/tool process creates the intermediate `*.ITA` root files. The shipped `ItaFinalOutput` contains 107 sample `.ITA` files, 107 `r???_???` subdirectories, 109 regular files total (including the batch and tool), while the shipped `YourItaFiles` has 112 `r*.txt` room files; these sample counts are not a baseline run and are not proof that the poll completes for a given configuration.

**Failure behavior:** no catch in 227. Missing batch/tool (`Process.Start`), missing source `.ITA` (`File.Copy`), missing output directory creation errors, or a missing room path in `GetItaFileName` propagate to 262's finally and then to 362's `Item randomization failed` handler. If a batch runs but emits too few/many files, the poll's behavior is as described above; too few hangs, and an overshoot exits on the `>=` branch after logging a negative remaining count. `CloseMainWindow` does not guarantee termination.

## 5. Unreferenced room-loader helpers (229/230) and constructors

- `225 ItaParser..ctor` (`0000`–`0006`) and `228 ItaRepack..ctor` (`0000`–`0006`) only call `System.Object..ctor`; no direct caller creates instances.
- `229 RE4RND_v2.ItaRoomLoader.ParseRoomFile(string filePath)` (`0000`–`00CB`): `File.ReadLines(filePath)` -> `Select(lambda 747 Trim)` -> `Where(lambda 748 !IsNullOrWhiteSpace)` -> `Select(lambda 749 Int32.Parse)` -> `ToList()` (`0000`–`0077`). Three catches return new empty `List<int>`: `FileNotFoundException` (`007A`–`0093`) prints `Error: Room file not found at <path>` to `Console.WriteLine`; `FormatException` (`0093`–`00AC`) prints `Error: Invalid integer format found in file at <path>`; `Exception` (`00AC`–`00CA`) prints `An unexpected error occurred while reading the file: <message>`. It uses `Console`, not `ItaParserLogger`, and has no direct caller other than 230.
- `230 RE4RND_v2.ItaRoomLoader.LoadRoomEntries(string roomName, bool isKeyItemEntries, string entriesFilePath)` (`0000`–`002E`): parses `entriesFilePath` with 229 into `local0`; creates `local1` and `local2` empty lists; if `isKeyItemEntries` is true adds all entries to `local2`, otherwise to `local1` (`0013`–`0021`); returns `new ItaRoom(roomName, local1, local2)` through constructor 779 (`0026`–`002E`). Constructor 779 passes `local1` -> `ItaEntriesList` and `local2` -> `KeyItemEntries`, creates empty `KeyItems`, and chains to 778, which loads `ItaTextDump` from `MainForm.GetFullItaPath(roomName)` via `File.ReadAllLines` and wraps load failures as `Failed to load ITA file for room <name>. Expected path: <path>` (`778:0049`–`0076`). No direct call token to 230 exists in the 873 bodies; treat it as a legacy/unreferenced helper unless an indirect path is later identified.

## 6. Gates, disabled behavior and unresolved points

| Condition | Proven static effect in this slice |
|---|---|
| `randomizeItemsCheckBox.Checked == false` | `362:031C`–`0327` skips 262 entirely (`brfalse` to `03B1`); 224 `Start` and 227 `ProcessAndCopyItaFiles` are never called and no parser/repack input or output in this page is touched by the item path. |
| `randomizeKeyItemsCheckBox.Checked` or `enemiesDropKeyItemsCheckBox.Checked` | No direct read in 209–230 or 227; these settings affect later 260/278/279 stages, not parser discovery/insertion or repack. |
| VR generation (`461`) | No call to 262/224/227 in the VR handler's direct call list; this parser/repack slice is not part of the VR pipeline. |
| `YourESLFiles` or `YourITAFiles` missing | 224 logs the error and returns before criteria scanning; it does not create the parser output directories itself. 262 had already copied `ITA_Backup` into `MainParserOutputsPath`/`SecondaryParserOutputsPath` and its probe (`r100_030/r100_030.txt`, `r332_025/r332_025.txt`) can therefore still see pre-copied files even when `Start` returned early; the probe is not proof that 224 completed. |
| `ItemOptions.txt` missing | 210 returns the built-in defaults (RandomItemIds `{70}`, ItemSelectionMode `0`, Range `(1,1)`, AuraTypes `{3}`, AuraSetting `0`, FolderNameMode `1`, BatchMode `0`) and logs the missing-file error. In the 262 path the two parser output dirs are populated by `CopyFolder`, so BatchMode `0` reaches the `Console.ReadLine` overwrite prompt described above. |
| `ItemOptions.txt` incomplete/malformed | Missing data lines retain defaults; `<6` lines logs a warning. `ParseHexList` invalid tokens silently become `0`; `Int32.TryParse` failures leave prior defaults. The `Exception` catch logs “reverting to safe defaults” but returns current locals without resetting them. |
| `FolderNameMode` | `1` (shipped/default) writes `MainItaParserOutputs/<roomFileStem>/<fileName>` and `SecondaryItaParserOutputs/<roomFileStem>/<fileName>`; `0` writes flat into the output roots. `262`'s hardcoded probe and 276 build the nested `r100_030/r100_030.txt` / `<id>/<id>.txt` paths; with flat mode the pre-copied `ITA_Backup` nested files from `CopyFolder` remain untouched and 276 would read those instead of the modified flat file (the probe may still pass on the seeded copy). `GetItaFileName` (267) uses `Directory.GetFiles(..., (SearchOption)1)` (AllDirectories), so it searches both layouts, contrary to a top-directory-only reading. |
| `BatchMode` | `0` prompts only when `MainItaParserOutputs` or `SecondaryItaParserOutputs` is non-empty; any nonzero value skips the prompt, and only literal `1` additionally logs the batch-mode notice (`013E`–`0155`). The prompt uses `Console.ReadLine()` with no null guard. `FolderNameMode`/`BatchMode` are read from config, not directly from UI fields. |
| `Exclusions.txt` absent | 213 adds defaults without clearing existing static sets: IncludeBytes1 `{0x18}`, ExcludeBytes2 `{0x06}`, ExcludedBytePairs `{0x3901}`, RequiredByte0Value `0`, RoomWhitelist cleared. With only byte1 `0x18` included, `ShouldExcludeEnemy` rejects nearly every record; strict scan also sees an empty `RoomWhitelist` (no strict offsets). The literal is lowercase `exclusions.txt`; Windows matches the shipped `Exclusions.txt` case-insensitively. |
| `Exclusions.txt` exists | 213 clears the three sets (and earlier `RoomWhitelist`), then loads sections. A file with no data sections leaves the sets empty (so every record fails the include test). Inner `FormatException` skips a bad token; outer `Exception` resets the three sets/RequiredByte0Value to defaults but leaves `RoomWhitelist` entries already added. |
| `ItaTemplate.txt` missing or marker absent | `ItaModifier..cctor` throws before 223 runs; missing file is rethrown as `FileNotFoundException` with the required-template message; marker `-1` throws `InvalidOperationException` (wrapped by the general catch with the `Failed to read template file` prefix). `Start` does not catch exceptions from `ModifyItaFile`, so the exception leaves 224/262 (writer finally runs; cwd restore at 262 `0146` is skipped because it is not in a finally). |
| `ModifyItaFile` file missing / no missing ETS_IDs | Missing path: logs error, returns empty list, no write. No missing blocks: logs `- No missing ETS_IDs found...`, returns empty, no write. With missing blocks: appends blocks, rewrites headers/count, writes the file once, and returns 1-based ItemNumber line numbers. |
| Offset-file write failure in 224 | Caught per pass (`Exception`) and logged as `[ERROR] Failed to write offset file ...`; the output ITA copy remains written. Copy/Modify failures are not caught in 224. |
| 227 batch/copy failure or wrong output count | No catch in 227; exceptions propagate out (262 finally disposes writer; 362 catches). Too few `*.ITA` files causes an unbounded 50 ms polling loop; overshoot follows the `>=` exit branch. The batch file and `RE4UHD_ITA_Tool.exe` behavior are external to the managed IL and not traced. |
| Output offset files (`MainItemNumberOffsets/*.txt`, `SecondaryItemNumberOffsets/*.txt`) | Written by 224 via lambdas 743/744 as decimal values, one per line; 262 deletes old files at startup. Besides 262's startup cleanup, direct field-reference scanning shows only helper 264/265 read `MainItemNumberOffsetsPath`/`SecondaryItemNumberOffsetsPath`, and neither helper has a direct caller in the 873 bodies; 276 builds its own lists from the definitive dumps. Do not assume 262 consumes these parser offset files without indirect-path evidence. |
| `StrictEslOutputs` files | 217 writes them via 218 (`0x%04X` per line); 262's cleanup does not delete files in this directory, and 218 skips zero-count lists without removing an existing file, so stale files can persist across runs. They are diagnostic/strict-scan outputs in the traced direct graph; 262's primary/secondary pass does not read them. |

### Evidence boundary

- **PC vs GameCube:** every line number in `MainItemNumberOffsets`/`SecondaryItemNumberOffsets`, every `# Item Data` block and every offset in `StrictEslOutputs` belongs to the PC ITA/ESL file format (`Tools/ItemRandomizerData`). None is a GameCube `sce_at` record offset, runtime item slot, save flag, room-script gate or G4BE08 ESL row. The GameCube crosswalk page records only selected static matches; no same-seed or playable-campaign equivalence is established.
- **Observed vs predicted:** no Windows execution, PC Build B seed run, Android build/install or phone playthrough was performed for this page. `Seedlogs/` has no captured baseline; the bundled `ItemOptions.txt`, `Exclusions.txt`, `ItaTemplate.txt`, `StrictEslOutputs`, `MainItaParserOutputs`, `MainItemNumberOffsets` and `ItaFinalOutput` files are shipped intermediates illustrating formats, not results for a selected seed. File enumeration order, Windows case-insensitive behavior, `Console.ReadLine` behavior in a GUI process, batch/tool packing behavior and the real polling outcome remain runtime-unverified.
- **Not expanded here:** `241` etc text/localization, 262's non-key placement rules (see [item pipeline](pc-build-b-item-pipeline.md), [regular items](pc-build-b-regular-items.md), [conditional keys](pc-build-b-conditional-keys.md)), `276` definitive dump merging (already in item-pipeline), and the merchant/weapon paths feeding `soldWeaponList`.
