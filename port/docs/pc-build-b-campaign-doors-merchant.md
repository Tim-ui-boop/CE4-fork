# Build B campaign door storage: room parsing, return files and two-way links

Research only. This page traces the previously unexpanded door-room storage slice of the April 11 Build B PC randomizer: parsing room text files into triggers, categorizing and filtering the loaded room pool, reading and writing the `Return` destination records, applying two-way links, resolving destination room IDs and saving modified room files. It complements the existing path-selection pages; it does not re-trace [dependency cleanup and eligible-door selection](pc-build-b-door-selection.md), [main-path construction](pc-build-b-door-selection.md), [mandatory paths and route export](pc-build-b-route-keys.md) or [secondary paths](pc-build-b-secondary-paths.md). Merchant price, stock and initial-upgrade methods are covered separately by [merchant price writers](pc-build-b-merchant-prices.md) and the [merchant/weapon initial-upgrade audit](pc-build-b-merchant-weapon-audit.md) and are intentionally not repeated here.

**Evidence:** the embedded Build B assembly in `Rnd_April_11_B/RE4_PC_Randomizer/RE4RND_v2.exe`, SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc` (verified before decoding). Saved traces used first: `$HARNESS_SCRATCH/pc-door-trace.txt` (164/165), `b-main-route-174.il`, `b-secondary-176.il` and `b-path.il` (175/182–184). Additional explicit nonzero-row traces were produced for rows 119, 120, 148–152, 158–160, 166–173, 181, 185, 186, 360 and 362, plus lambdas 542, 591, 592, 601, 605 and 606 (`$HARNESS_SCRATCH/b-doors-parse-return-trace.il`, `il-annot-166-173.txt`, `il-annot-181-360.txt`). The existing merchant pages and saved merchant traces were checked only for coverage boundaries to avoid duplicating them. All statements below are static predictions from IL and shipped text formats; no PC application, `bio4.exe` or GameCube geometry was executed or observed, and no source, disc, save or game-data file was modified.

## Method map for this slice

| Row | Member | Role | IL extent |
|---:|---|---|---|
| 119 | `Trigger.ParseDestinationData` | Parse `Destination*` lines from raw trigger text into properties | `0000–010e` |
| 120 | `Trigger.UpdateIdentifiersAndDestination` | Rewrite existing `Destination*` lines from current properties before saving | `0000–0134` |
| 148 | `Room.Parse` | Split a room text file into header lines, event blocks and `AvailableDoors` | `0000–015e` |
| 149 | `Room.IsTriggerEventAllowedByRestrictions` | Initial event filter applied while parsing | `0000–009e` |
| 150 | `Room.FindTriggerByEventNumber` | First trigger with matching event number | `0000–0024` |
| 151 | `Room.WriteToFile` | Update destination lines and write header plus every trigger block | `0000–005a` |
| 158 | `DoorSwapper.SetKeyItemRequired` | Store `_enableKeyItemRequired` | `0000–0007` |
| 159 / 160 | `get_MainPathLength` / `set_MainPathLength` | Auto-property accessors for `<MainPathLength>k__BackingField` | `0000–0006` / `0000–0007` |
| 166 | `DoorSwapper.LoadFiles` | Construct, parse, categorize and register room files | `0000–04cc` |
| 167 | `DoorSwapper.ForceMirrorLinks` | Apply `ForcedMirrorLinks` from existing return files | `0000–02a7` |
| 168 | `DoorSwapper.LoadRoomData` | Clear the pool and load the four room directories in fixed order | `0000–0259` |
| 169 | `DoorSwapper.GetRoomIdFromStageAndRoomHex` | Convert destination stage/room strings to a lowercase `rXYZ` ID | `0000–005a` |
| 170 | `DoorSwapper.GetTriggerIdentifier` | Format `roomId:eventNumber` | `0000–0031` |
| 171 | `DoorSwapper.CreateReturnFiles` | Write reciprocal `Return` text files from room triggers | `0000–05e3` |
| 172 | `DoorSwapper.GetReturnDestinationData` | Parse the `# Return Door Trigger Destination Data` section | `0000–007e` |
| 173 | `DoorSwapper.CreateTwoWayLink` | Read both return files, rewrite destination properties/RawData and update the in-memory map | `0000–0432` |
| 181 | `DoorSwapper.DetectAmbiguousReturnFiles` | Group return files with identical return data and log ambiguity warnings | `0000–0288` |
| 185 | `DoorSwapper.GetNextRoomIdFromTrigger` | Prefer the in-memory link map, otherwise parse the raw destination data | `0000–024e` |
| 186 | `DoorSwapper.SaveChanges` | Write every modified room into `ShuffledRooms` | `0000–0063` |

Context constructors: `Trigger..ctor` (118, `0000–0026`) stores event number, trigger-type text and a copy of the raw block, then calls 119; `Room..ctor` (147, `0000–0086`) derives `RoomId` from the filename with regex `r\w{3}` on `Path.GetFileNameWithoutExtension(...)` lowercased, or `null` if no match, and initializes empty header/trigger/available/used lists and three false flags; `DoorSwapper..ctor` (152) is summarised below.

## Generate gate and call order

`GenerateSeedButtonClick` (362) is the only traced entry that calls `MainDoorRandomizer` (360). At `0274–027E` it reads `randomizeDoorsCheckBox.Checked` and `brfalse.s` to `02DF` when OFF. The OFF block writes `***Doors not randomized.***` (`02E1–02ED`) and jumps to `02F2`; **360, and every door load/link/export/save/repack operation inside it, is skipped**, and the cleanup that 360 performs on old output is not executed by this branch. The existing door output tree is left as it was by this branch. The OFF branch still continues to `SetExtraOptions` (356) at `02F6` and the later item stage; the item pipeline's doors-OFF handling is separate (see [conditional keys](pc-build-b-conditional-keys.md) and [item pipeline](pc-build-b-item-pipeline.md)).

When ON, 362 saves the current directory (`0280–0285`), calls `MainDoorRandomizer` at `028D`, and catches any exception (`0294–02B3`) to log `Error: door randomization failed: ...` and close the form; the saved directory is restored at `02B5–02B7` on both normal and exception paths. The door branch runs after `RandomizeInventory`/`RandomizeMerchant`/`RandomizeWeaponUpgrades` and before `SetExtraOptions` and `MainItemRandomizer`; the exact Generate call list and the 360 seed/path/branch draws (`Next(3, N/2)`, `Next(0,100000000)`, length and branch overrides) are already documented in the [port map](pc-build-b-port-map.md) and are not repeated.

Inside `MainDoorRandomizer` (360), the traced order after the seed shape is:

| IL | Action |
|---|---|
| `0000–0009` | `BoatFix` (359) and `SetSelectedRooms` (358) run **before** room files are loaded. 358's staged/removed room files therefore determine what 168 finds; its template table is in the [port map](pc-build-b-port-map.md). |
| `000E–00B1` | Assignment Leon movie/voice asset copies. Setup-only; not part of the door graph model. |
| `00B1–00BE` | `ToggleEnterRoomsWithoutAshleyOption` (357) using `enterDoorsWithoutAshleyCheckBox.Checked`. |
| `00C3–015E` | Count the room-file pool, draw main length and door seed, then apply length/branch overrides (covered in [port map](pc-build-b-port-map.md)). |
| `01E0–027C` | `Initialize`; `SetCurrentDirectory(DoorRandoPath)` (`01EF–01F4`); delete old `ShuffledRooms` text files, subdirectories and top-level `*.AEV` files (`01F9–027C`). |
| `02A5–02B7` | `new Random(seed)` and `new DoorSwapper(random, enableSaddlerBossFightCheckBox.Checked)` (constructor 152). |
| `02BD` | `SetKeyItemRequired(true)` — a hardcoded literal, not a checkbox. The call-site atlas lists 360 at `02BE` as the caller of 158, so the 175 guard at `b-path.il` `0050–0055` → `0061–006B` (which skips mandatory branches when `_enableKeyItemRequired` is false) is satisfied on the normal 362→360 path. |
| `02C4–02CF` | `SetAllowMoreLoops(allowMoreLoopsCheckBox.Checked)`. |
| `02D4–02D5` | `SetDebugLogging(false)`. |
| `02DB` | `DetectAmbiguousReturnFiles` (181), before any room load. |
| `02E1–02EB` | `SetMaxStraightPaths` (162), `SetMainPathLength` (161); 161 calls the plain setter 160 at `08`, and 162 calls 156 at `08` (the `max(-1, input)`/`max(1, input)` limits are in the port map). |
| `02F1` | `LoadRoomData` (168). |
| `02F7` | `ForceMirrorLinks` (167). |
| `030D` | Log the numeric hash. |
| `0313–0321` | `CreateShuffledPath(0)` (174), then a local `bool` initialized true is passed by reference to `CreateSecondaryPaths(enableAssignmentLeon, ref flag)` (176). |
| `0327–0332` | `WriteUsedRoomList` (180), `ExportPathSegments` (182), `SaveChanges` (186). |
| `033C–034B` | Log `Door Swapping complete.`, call `ProcessFilesAndRepack` (62), then `Environment.Exit(1)` if the reference flag passed to 176 is false. |

`DoorSwapper..ctor` (152) context: stores the `Random` argument and `KeepSaddlerBossFight = arg2`; sets `StartingRoom = r100`, `RoomLeadingToSaddler = r112`, `MainPathFinalRoomId = r11f`; initializes `AshleyRequiredRooms` to `{r113, r208, r30d}` (`0028–0073`) and `CandidateRoomsLeadingToSaddler` to `{r112}` (`007F–00A6`); initializes `Rooms` and `ShuffledDestinationMap`, defaults `MaxStraightPaths = 1`, `_allowMoreLoops = true`, and `<MainPathLength>k__BackingField = -1` (`00AB–0109`). Later setters and 173 read these live fields.

## Room parsing and initial door availability

`Room.Parse` (148) is the only creator of trigger objects in this slice. Its exact flow:

1. `0000–0022`: if `File.Exists(FileName)` is false, log `Error: File not found at ...` and return; the room remains empty.
2. `0023–0033`: read all lines and hold them in a list.
3. `0034–0072`: copy every line before the first line whose `Trim()` starts with `# Event` into `HeaderData`. The header is therefore not interpreted here (the shipped files put `EventCount`, blank lines and event-type comments there).
4. `0077–00D5`: at the first `# Event` block, apply regex `# Event (\d+)` (`0080–0085`) to the line. If the match fails, the method returns immediately at `015E` without logging and without parsing later blocks. Otherwise `EventNumber = int.Parse(group[1])` (`0096–00AC`). The trigger-type text is the following line, if present, after `TrimStart('#').Trim()`; if no next line exists it is `String.Empty` (`00AE–00D5`).
5. `00D7–0119`: advance to the next line starting with `# Event` (trimmed) or EOF, take that range with `GetRange` (`0102–010C`), construct `Trigger(eventNumber, typeText, blockLines)` (`010E–0114`), and append it to `Triggers` (`011B–0123`). Thus every trigger keeps its complete raw event block, including its `# Event` and type lines.
6. `0128–014D`: only if `TriggerType == "Door Way (Room Change)"` **and** `IsTriggerEventAllowedByRestrictions(room, eventNumber)` is true is the trigger appended to `AvailableDoors`. Other trigger types remain in `Triggers` but never enter the door pool.
7. `0152–015E`: continue while the block index is below the line count.

`IsTriggerEventAllowedByRestrictions` (149) is an initial parse-time filter with a fixed precedence, not a path-time check:

- `0000–0033`: if `SingleDoorRestrictions` contains `RoomId`, take `EligibleSourceEvents`. A null list returns false; otherwise return `Contains(eventNumber)`.
- `0034–0080`: else if `OneWayRoomRestrictions` contains `RoomId`, return `(EligibleSourceEvents != null && Contains) || (EligibleDestinationEvents != null && Contains)`.
- `0081–009C`: else if `SecondaryShuffleRestrictions.TryGetValue(RoomId, out list)`, return `list.Contains(eventNumber)` (no explicit null guard on this value in the IL).
- `009D–009E`: otherwise return true; an unrestricted room keeps every `Door Way (Room Change)` trigger.

Consequences: a room category record with a null or empty eligible list produces no door in `AvailableDoors`, not an unrestricted door. `OneWayRoomRestrictions` admits both source and destination events at load time; `SelectEligibleDoor` later distinguishes the two directions (existing [door-selection page](pc-build-b-door-selection.md)). `SecondaryShuffleRestrictions` is initialized from `RegularRoomRestrictions` in 99 (see [door-restriction data](pc-build-b-door-restriction-data.md)); `LoadFiles` does not consult it, so a regular room file is accepted while its `AvailableDoors` still honours that record.

`Trigger.ParseDestinationData` (119) runs inside the `Trigger` constructor (`118:0020–0021`). It applies regex `^(Destination(Point_.)|DestinationFacingAngle|DestinationStage|DestinationRoom)\s*=\s*(.*)$` (`0000–0005`) to every raw block line after `Trim()` (`0024–002B`). On a match it reads group 1 and group 2 and sets the matching property `DestinationPoint_X`, `_Y`, `_Z`, `DestinationFacingAngle`, `DestinationStage` or `DestinationRoom` (`00B8–00F2`); unrecognised `Destination*` names are ignored. Properties are therefore parsed from the room block and are not recomputed from geometry.

`Trigger.UpdateIdentifiersAndDestination` (120) is the reverse path used by `Room.WriteToFile`: it walks `RawData` and tests each line's `StartsWith` in the fixed order `DestinationPoint_X`, `_Y`, `_Z`, `DestinationFacingAngle`, `DestinationStage`, `DestinationRoom` (`001A–010F`). A matching line is replaced with `<key> = <current property>` (`003D`, `006B`, `0099`, `00C4`, `00EF`, `011A`). It **only edits lines that already exist**; it never inserts a missing destination line. A caller that changes a property on a block without a corresponding raw line will not serialise it.

`Room.FindTriggerByEventNumber` (150) returns the first trigger whose `EventNumber` equals the argument (lambda 542 at `0000–000E`), regardless of trigger type; it does not filter `AvailableDoors`. `Room.WriteToFile` (151) builds a line list from `HeaderData` (`0006–0012`), then for every trigger calls 120 and appends its updated `RawData` (`0013–0041`), and writes the whole list with `File.WriteAllLines(filePath, lines)` (`0053–0055`). Header lines are preserved verbatim; existing destination lines are refreshed from live properties on each save.

Shipped-format evidence: `Tools/DoorRandomizerData/RegularRooms/r103_015.txt` shows header lines (`EventCount = 13`, blank lines, event-type comments), followed by blocks headed by `# Event 0` and `# Door Way (Room Change)`. In that block `RawData[15]` (zero-based) is the line `Offset[52] = 0x3`; the destination lines later in the same block follow the syntax 119 parses. The PC IL treats a block's second line as the trigger type and index 15 as a mutable `Offset[52]` line (see 173 below). This is a PC text-template fact, not a GameCube AEV offset.

## Loading the room pool and category validation

`LoadRoomData` (168) first clears `Rooms` (`0000–0006`), then tries four directories in this fixed order:

| Order | Directory | Search | `LoadFiles` flags (`isOneWay`, `isSingleDoor`, `isSecondaryExclusiveOneWay`) | IL |
|---:|---|---|---|---|
| 1 | `SingleDoorRooms` | `r*.txt`, `SearchOption.AllDirectories` | `(false, true, false)` | `000B–0089` |
| 2 | `SecondaryOnlyOneWayRooms` | `r*.txt`, `SearchOption.AllDirectories` | `(true, false, true)` | `008E–010C` |
| 3 | `TwoDoorOneWayRooms` | `r*.txt`, `SearchOption.AllDirectories` | `(true, false, false)` | `0111–018F` |
| 4 | `RegularRooms` | `r*.txt`, default top-directory only (two-argument `GetFiles`) | `(false, false, false)` | `0194–0219` |

A missing directory logs a warning and is skipped; after all four it logs the total unique room count (`0219–0259`). Because earlier directories are loaded first and duplicates are rejected, a room ID present in two directories keeps the first category encountered. The shipped package contains nested subdirectories under `SingleDoorRooms`, `SecondaryOnlyOneWayRooms` and `TwoDoorOneWayRooms`; the recursive search is why those files are visible, while `RegularRooms` has 24 top-level files matching the 24 `RegularRoomRestrictions` entries. 358's staging/removal happens before this method (360 `0009` before `02F1`), so the set of files present at 168 time is already affected by Assignment Leon and boss selections (see [port map](pc-build-b-port-map.md)).

`LoadFiles` (166) accepts a file array, `isOneWay`, `isSingleDoor` and `isSecondaryExclusiveOneWay` (the `ldarg.s 4` flag at `0027`), and for each path:

1. Constructs `Room(path)`, calls `Parse`, and assigns the three flags from the arguments (`000C–0029`). Parsing occurs before category validation.
2. If `RoomId` is null (filename did not match `r\w{3}`), skips the file without adding it (`002E–0034`, branch to `04BF`). If `Rooms` already contains the ID, logs `Warning: Room ID ... already loaded. Skipping.` (`0039–004A`, `046B–04BA`).
3. Category gate:
   - single-door: requires `SingleDoorRestrictions.ContainsKey(RoomId)`; otherwise logs `... is not defined as a single door room. File skipped.` (`004F–012B`).
   - secondary-only one-way: requires `OneWayRoomRestrictions.ContainsKey(RoomId)` **and** membership in the local six-string set `{r208, r214, r228, r316, r31c, r327}` built at `013B–01D0`; otherwise logs `... is not defined as a 'secondary only one way room'. File skipped.` (`0130–02B2`).
   - one-way: requires `OneWayRoomRestrictions.ContainsKey(RoomId)`; otherwise logs `... is not defined as a one way room. File skipped.` (`02B7–0393`).
   - regular: requires `RegularRoomRestrictions.ContainsKey(RoomId)`; otherwise logs `... is not defined as a regular room. File skipped.` (`0398–0469`).
4. Only on success does it add `Rooms[RoomId] = room` and log `Room ID ... correctly loaded`.

Thus the PC pool is not every room file on disk: a file in the wrong directory or for a room ID absent from the corresponding restriction dictionary is parsed for logging but not registered. Any port that copies room names without copying this category table will load a different pool.

## Return records: parsing, writing and ambiguity

`GetRoomIdFromStageAndRoomHex` (169) is the conversion used by the return pipeline. If either argument is null or empty, it returns null (`0000–0011`). It removes every `0x` with `Replace` (`0012–0033`), pads the room string with a leading `0` only when its length is one (`0034–0048`), and returns `"r" + stage + room`, lowercased (`0049–005A`). It performs no validation; for example, `stage="0x1", room="0x2"` becomes `r102`, and a room component already two characters is left as-is. `GetTriggerIdentifier` (170) builds `$"{roomId}:{eventNumber}"` using an interpolated-string handler (`0000–0031`) and is used for bypass matching, hardcoded pairings, conflict avoidance and log messages.

`GetReturnDestinationData` (172) reads a return file path:

- missing file returns null (`0000–0009`);
- otherwise reads all lines into a list and starts a dictionary plus a boolean `inReturnSection=false` (`000A–0018`);
- each line is examined in order (`0019–007B`): `Trim() == "# Return Door Trigger Destination Data"` sets the boolean true and continues; while the boolean is false, lines are ignored; while true, a line is split with `String.Split(new[] { " = " }, StringSplitOptions.RemoveEmptyEntries)` (`003E–0052`) and only a result with exactly two parts is stored as `dictionary[part0.Trim()] = part1.Trim()` (`0054–006E`);
- returns the dictionary (`007D–007E`). Lines before the marker, including the `# Original Door Trigger Destination Data` section, are never read by this method. There is no stop at a later `#` heading; every later line with exactly two ` = `-separated parts is considered.

The writer `CreateReturnFiles` (171) has a notably complete static specification, but **no direct caller appears in the 873 decoded method bodies or the direct call-site atlas, and 360 does not call it**. It is described here because it defines the `Return` format read by 172/173/167 and because its side effects matter if a future port invokes it:

1. Ensure directory `Return` exists, creating it and logging `Created directory: Return` if absent (`0000–002D`). Create the closure state with a collection `usedReturnDoorIdentifiers` (`0032–0038`), used at `02E1–0301` and in lambda 606.
2. For every room in `Rooms.Values` and every trigger in `room.Triggers` (`0048–0083`):
   - `identifier = GetTriggerIdentifier(room.RoomId, trigger)` (`008D–00A0`).
   - If `IgnoredSourceEvents` has the room and its list contains `trigger.EventNumber`, log `Skipping ignored event: ...` and skip (`00A2–0119`).
   - If `ReturnBypassIdentifiers.Contains(identifier)`, log `Skipping return file creation for critical door: ...` and skip (`011E–013D`).
   - Require `TriggerType == "Door Way (Room Change)"` (`0142–0153`).
   - `destinationRoomId = GetRoomIdFromStageAndRoomHex(trigger.DestinationStage, trigger.DestinationRoom)` (`0158–017D`). If null or not in `Rooms`, log the literal `Skipping loop in line 357` and skip (`0182–01AB`). There is no equality check against the source room ID here.
   - Find the reciprocal trigger in `destinationRoom.Triggers`:
     - If `GuaranteedReciprocalPairings.TryGetValue(identifier, out requiredEvent)`, find the first trigger with `EventNumber == requiredEvent` (lambda 605). If found, log `Hardcoded match used: ... successfully paired with ...`; if not found, log the error and fall back (`01B0–02B1`).
     - If no match yet, use the first trigger accepted by lambda 606 (`02B6–02D8`): `TriggerType == "Door Way (Room Change)"`, its destination room ID via 169 equals the **source** room ID, and `!usedReturnDoorIdentifiers.Contains(GetTriggerIdentifier(destinationRoomId, candidate))` (`606:0000–0080`). This is a first match in list order, not a random pick.
   - If a reciprocal trigger was found (`02DA–054F`): add its identifier to `usedReturnDoorIdentifiers` (`02E1–0301`); build path `Path.Combine("Return", $"{room.RoomId}_{trigger.EventNumber}_return.txt")` (`0307–035C`); build these lines in order (`035E–052C`): `# Return File for <room> Event <srcEvent> to <destRoom> Event <destEvent>`, blank, `# Original Door Trigger Destination Data`, six `DestinationPoint_X/Y/Z`, `DestinationFacingAngle`, `DestinationStage`, `DestinationRoom` lines taken from the **source** trigger, blank, `# Return Door Trigger Destination Data`, the same six lines taken from the **reciprocal** trigger. Write with `File.WriteAllLines` and log `Created return file: <filename>` (`052E–0548`).
   - If none found, log `Warning: No unique reciprocal door found for <identifier> in <destinationRoomId>. Skipping return file creation.` (`054F–059B`).
3. After all rooms/triggers, **`Rooms.Clear()`** (`05D8–05E3`) and return. Calling this method inside a live pipeline would empty the room dictionary used by later linking/saving steps.

A shipped sample, `Tools/DoorRandomizerData/Return/r101_25_return.txt`, confirms the two-section layout: its Original section has `DestinationStage = 0x1`, `DestinationRoom = 0x2` and its Return section has `0x1`/`0x1`; the paired `r102_0_return.txt` swaps the two sections. The package ships 242 top-level `Return/*_return.txt` files. They are bundled data, not proof of a captured run or of any GameCube transform.

`DetectAmbiguousReturnFiles` (181) is called by 360 before room loading. If `Return` is missing it logs and returns (`0000–0018`). It enumerates `Directory.GetFiles("Return", "*_return.txt")` (top-level only; the `_test` subdirectory is not searched), reads each file, and collects trimmed lines after the `# Return Door Trigger Destination Data` marker that contain `Destination` and are not white space, stopping at a later `#` heading that is not the marker (`002B–00D6`). It joins the collected strings with `_` after filtering out white-space entries (lambda 591), groups filenames by that joined key (`00E6–0153`), and selects groups with more than one file (lambda 592, `0158–017D`). When any exist it logs `Repeated return blocks detected. (AMBIGUITY)` and `ACTION REQUIRED: Add these source door IDs (e.g., r105:4) to GuaranteedReciprocalPairings.` with the grouped filenames (`0183–027D`); otherwise it logs `Debug:No ambiguous return file duplicates detected.` (`027E–0288`). It only logs; it does not repair or edit data.

## Forced mirror links

`ForceMirrorLinks` (167) iterates the static `ForcedMirrorLinks` map (`000A–0015`). The initializer 99 contains no literal `Add` entry for this map (see [door-restriction data](pc-build-b-door-restriction-data.md)), so the shipped initial map is empty; no evaluated seed is claimed. For each `(roomId, mirrorEvent)` pair it:

- looks up `Rooms[roomId]` and logs an error stating `LoadFiles()` must run first if absent (`003D–0062`);
- selects the first trigger in that room's `AvailableDoors` whose `EventNumber == mirrorEvent` (lambda 601, `0067–007F`); a null result logs `Warning: Mirror link skipped. Door ... is not available (already used or does not exist).` and skips (`0081–00D4`);
- reads `Path.Combine("Return", $"{roomId}_{mirrorEvent}_return.txt")` through 172 (`00D9–0126`); if absent, logs `ERROR: Cannot force mirror link for ... Required return file not found at: ...` and skips (`012D–0189`);
- copies all six `# Return Door Trigger Destination Data` values from that dictionary into the trigger's destination properties (`018E–01FB`);
- removes that trigger from `AvailableDoors` (`0200–0209`) and logs `SUCCESS: Forced mirror link applied: ... (Self-Link using Return Data).` (`020F–0286`).

It changes the trigger object only; the raw destination text is rewritten later by 120 during `WriteToFile`. It does not create or edit return files. The map entry key is `roomId` and value is the single mirror event number; the method does not add new reciprocal entries to `ShuffledDestinationMap` or write a second room file.

## Two-way link application and saving

`CreateTwoWayLink` (173) is the central link writer called by the path builders (for example 174:1A2F; see [door-selection](pc-build-b-door-selection.md) and [secondary paths](pc-build-b-secondary-paths.md)). It takes two room-ID/event pairs: `(arg1=sourceRoomId, arg2=sourceEvent, arg3=destinationRoomId, arg4=destinationEvent)`. Its exact flow:

1. `0000–001E`: look up both strings in `Rooms`; if either is absent, log `Error: One of the rooms (...) was not found.` and return with no changes.
2. `006B–008C`: `FindTriggerByEventNumber` on each room; if either trigger is missing, log `Error: One or both triggers not found.` and return. There is no `TriggerType` check and no RNG.
3. `008D–00BA`: build `destIdentifier = $"{arg3}:{arg4}"`.
4. `00BC–0151`: call `GetReturnDestinationData` twice: source path `Return/{arg1}_{arg2}_return.txt` → local5; destination path `Return/{arg3}_{arg4}_return.txt` → local6.
5. `0153–0195`: if source return data is null, log `Error: Required return file not found for source door: ...` and return.
6. `0196–0236`: if destination return data is null:
   - if `ReturnBypassIdentifiers.Contains(destIdentifier)` (the shipped initializer has only `r332:0`), log `Info: Required return file not found for destination door: ... (bypassed return).` and return;
   - otherwise log `Error: Required return file not found for destination door: ...` and return.
   **Nothing has been modified before these two null returns.**
7. With both dictionaries present:
   - `0237–029E`: overwrite the **source** trigger's six destination properties from the **destination** return dictionary's Return section (i.e. source uses local6).
   - `02A3–02AB`: set `ShuffledDestinationMap[sourceTrigger] = arg3`.
   - `02B0–0330`: create a local five-room array `{r11c, r11f, r203, r212, r311}`.
   - `0332–0352`: if `AshleyRequiredRooms.Contains(arg3)` (initial `AshleyRequiredRooms` is `{r113, r208, r30d}` from 152), set `sourceTrigger.RawData[15] = "Offset[52] = 0x9"`; else `0354–0379`: if the five-room array contains `arg1` or `AshleyRequiredRooms.Contains(arg1)`, set `sourceTrigger.RawData[15] = "Offset[52] = 0x7"`.
   - `037E–038A`: if `ReturnBypassIdentifiers.Contains(destIdentifier)`, return now, **skipping** the destination-side update and map entry.
   - `038F–03F6`: otherwise overwrite the **destination** trigger's six destination properties from the **source** return dictionary (local5).
   - `03FB–0403`: set `ShuffledDestinationMap[destinationTrigger] = arg1`.
   - `0408–042D`: if `AshleyRequiredRooms.Contains(arg3)` or the five-room array contains `arg3`, set `destinationTrigger.RawData[15] = "Offset[52] = 0x7"`.
   - `0432`: return.

Important properties of 173:

- It **reads** return files; it never creates or rewrites them. The destination transform for a source door comes from the **destination** return record's `# Return Door Trigger Destination Data` section, and the reciprocal side comes from the **source** record. The Return files shipped in the package are therefore an input contract for linking.
- It writes no files and does not call 151/186. It mutates trigger properties, two `RawData[15]` lines and the in-memory `ShuffledDestinationMap`. `Room.WriteToFile` (151) later calls 120 to project the properties into the existing `Destination*` raw lines and writes the room file; any room not saved by 186 keeps only in-memory changes.
- The `RawData[15]` assignments are direct list indexer writes with no length check in the IL. In the shipped door block layout index 15 is the `Offset[52]` line (sample `r103_015.txt` has `Offset[52] = 0x3`); a room block with fewer than 16 raw lines would throw on that write. No PC run was observed for such a block.
- For the bypass identifier `r332:0`, a present destination return file still causes the source update/map at step 7, but the destination trigger/update is skipped; a missing destination return file causes an immediate no-op return (step 6). Do not model bypass as symmetrical.
- It has no check that a trigger was already linked or used; the callers' `AvailableDoors`/`UsedDoors` pool discipline in 174/176 is what prevents reuse. There is no rollback if a later link fails.

`GetNextRoomIdFromTrigger` (185) resolves a trigger's next room during path search/export. It first checks `ShuffledDestinationMap.TryGetValue(trigger, out destRoomId)` (`0000–0021`) and returns the mapped room ID if present (with a debug log). Otherwise it falls back to the trigger's raw `DestinationStage`/`DestinationRoom` (`0022–004F`): if `Rooms` contains the raw room string it returns it directly (`00A7–00C6`); otherwise it requires the raw room string to start with `0x` and have length > 2, strips the first two characters (`00C7–00FD`), optionally strips `0x` from the stage (`00FE–0120`), parses the stage first with `NumberStyles.HexNumber` (literal 515 = `0x203`, leading/trailing white plus hex) and then as decimal (`0122–0155`), zero-pads a one-character room component (`0156–016A`), builds lowercase `"r" + stageInt + roomHex` (`016B–01A1`), and returns it only if present in `Rooms` (`01A3–0200`). Otherwise it logs and returns null (`0201–024E`). The in-memory map therefore takes precedence over raw destination data while a generation is live; after reload, only raw text remains unless links are re-applied.

`SaveChanges` (186) iterates `Rooms.Values` and calls `WriteToFile` on `Path.Combine("ShuffledRooms", Path.GetFileName(room.FileName))` (`0000–0051`), logging `Debug: Saved modified file: ...`. It does **not** create the `ShuffledRooms` directory; 360 only deletes files/subdirectories inside it before the pipeline (`01F9–027C`) and relies on the package's existing directory. `Room.WriteToFile` updates each trigger's destination lines from current properties via 120 before writing `HeaderData` and all trigger blocks (`151:0006–0055`). `SaveChanges` writes only room text; it does not write `Return` files, does not call 62, and does not update AEV files. 360 calls `ProcessFilesAndRepack` (62) afterward at `0341` to perform the external PC repack/packaging step, whose file processing was not expanded here.

## Predicted checks and discriminating cases

These are vectors predicted from the IL, not observed PC seeds:

1. **Parse filter precedence:** a room in `SingleDoorRestrictions` with `EligibleSourceEvents` containing `[0]` keeps event 0 in `AvailableDoors`; a door trigger with event 1 stays in `Triggers` but not `AvailableDoors`. If a one-way record has `EligibleDestinationEvents = []` and `EligibleSourceEvents = [1]`, a parsed event 0 door is absent from `AvailableDoors` while event 1 is present. An unlisted room keeps all `Door Way (Room Change)` triggers. A non-door trigger type never enters `AvailableDoors`.
2. **Load category gate:** a file `r999_staged.txt` where `r999` is not in any category dictionary is parsed but skipped with a category error and absent from `Rooms`; a duplicate ID in a later directory logs `already loaded` and keeps the earlier object. A file whose basename does not contain an `rXYZ` match is skipped before category checks. A file in `SecondaryOnlyOneWayRooms` is rejected unless its ID is in the six-room set and in `OneWayRoomRestrictions`; if its ID was already loaded from an earlier directory, the duplicate check rejects it first.
3. **Return parser:** `GetReturnDestinationData` on a file with the marker returns only later `key = value` lines with exactly two parts; a line before the marker or with a value containing another ` = ` is absent; a missing file returns null.
4. **CreateTwoWayLink missing input:** missing source return file → error log, no trigger properties/RawData/map changed. Missing destination return file with destination ID not in `ReturnBypassIdentifiers` → error log, no changes. Missing destination return file with `r332:0` → info bypass log, no changes. With both files present, source properties come from the destination return file and destination properties from the source return file; map entries point to the opposite room IDs.
5. **Bypass with both files present:** destination ID `r332:0` updates the source trigger from the destination return file and adds the source map entry, then returns before updating the destination trigger or adding its map entry. A port that treats bypass as a full no-op or a full symmetric link fails this case.
6. **RawData index:** with a door block whose index 15 is `Offset[52] = 0x3`, 173 replaces it with `0x9` or `0x7` according to the room arrays; `UpdateIdentifiersAndDestination` does not touch this line, and `WriteToFile` preserves it in the written block.
7. **Resolution priority:** after a successful 173, `GetNextRoomIdFromTrigger` returns the mapped room ID even when the trigger's raw destination still names its original room; with no map entry it falls back to the raw `DestinationStage`/`DestinationRoom` parsing described above.

## CE4 port boundary and campaign implications

- **PC room files are text templates, not GameCube AEV records.** The `# Event` parser, `Offset[52]` line index 15, `DestinationStage = 0x1`/`DestinationRoom = 0x2` text fields and `Return/*_return.txt` files are Build B PC data formats. `GetRoomIdFromStageAndRoomHex` and `GetNextRoomIdFromTrigger` only decode those text strings. The [US GameCube return comparison](pc-build-b-gc-return-crosswalk.md) matches endpoint area IDs against a disc survey; it does not prove GameCube arrival coordinates, facing angles, stage/room encodings, door scripts or Ashley segment safety.
- **Load categories are part of the algorithm.** A PC room reaches the shuffle pool only through a directory-specific category flag and a matching restriction-dictionary entry (and, for secondary-only one-way rooms, the six-room allowlist). Copying room names or counts without these gates changes behaviour. The port must decide which of these categories map to verified G4BE08 rooms rather than assuming all 127 survey rooms are eligible.
- **Return records are precomputed destination data, not a graph by themselves.** `CreateTwoWayLink` refuses links when the required source or destination `Return` file is missing; for the `r332:0` destination identifier a missing destination return file is logged as a bypass and still returns without linking. It reads only the `# Return Door Trigger Destination Data` section. The package ships those files, while the writer 171 has no traced caller and calls `Rooms.Clear()` at its end. A faithful PC model should treat Return files as an input contract or explicitly decide when/if to regenerate them; a CE4 implementation must not assume the PC return text is physically valid on the GameCube.
- **Destination changes are two-stage.** 173 changes in-memory properties and two raw `RawData` lines and builds an in-memory map; 120/151 later serialise existing `Destination*` lines, and 186 writes to `ShuffledRooms`. The PC pipeline deleted old `ShuffledRooms` output at 360:01F9–027C, but an early return from `CreateTwoWayLink` for missing data applies no partial change for that link. Do not model partial link failure as a rollback or as a completed reciprocal link.
- **Door-disabled behaviour is a clean skip, not a vanilla rewrite.** With `randomizeDoorsCheckBox` off, 362 jumps around 360 and logs `***Doors not randomized.***`; no door room file is parsed, linked, saved, exported or repacked, and old door output is not cleaned by that branch. The item stage then uses its doors-OFF paths. This is distinct from building a path and failing midway.
- **The `0x7`/`0x9` offset rewrite is PC-only metadata.** 173's `RawData[15]` assignments for `AshleyRequiredRooms` (`{r113, r208, r30d}` initially) and the local `{r11c, r11f, r203, r212, r311}` set are unexplained PC template edits to an `Offset[52]` line; they are not established GameCube flags or Ashley rules. Preserve the distinction between the static PC template convention and verified G4BE08 script/geometry behaviour.
- **No seed parity or playability follows.** No PC output files or seed logs were observed, and these storage helpers alone do not prove reachability, key order, chapter transitions, Ashley behaviour or physical door traversal. See the existing [door selection](pc-build-b-door-selection.md), [secondary paths](pc-build-b-secondary-paths.md), [route keys](pc-build-b-route-keys.md) and [GC crosswalk](pc-build-b-gc-return-crosswalk.md) pages for the separate path and geometry limits.

## Related pages and reproduction

- [Build B port map](pc-build-b-port-map.md) — index, Generate call order, seed/path draws, Assignment Leon template table, door settings summary.
- [Door selection and cleanup](pc-build-b-door-selection.md) — 164 dependency cleanup, 165 eligible-door selection, 174 main-path recovery and quarantine.
- [Secondary paths and loop closure](pc-build-b-secondary-paths.md) — 176 branch budgets, restriction passes and cleanup links.
- [Route export and key placement](pc-build-b-route-keys.md) — 175 mandatory paths, 182–184 segment export, 183 used-door graph and 185/282 consumers.
- [Door restriction initializer](pc-build-b-door-restriction-data.md) — initial `KeyItemRequiredSourceDoors`, `IgnoredSourceEvents`, `GuaranteedReciprocalPairings`, `RegularRoomRestrictions`, `OneWayRoomRestrictions`, `SingleDoorRestrictions`, `ReturnBypassIdentifiers` (`r332:0`) and empty `ForcedMirrorLinks`/`HardcodedPaths` initial blocks.
- [US GameCube return comparison](pc-build-b-gc-return-crosswalk.md) — endpoint area matches versus unverified arrival transforms.
- [Control-to-code atlas](pc-build-b-control-sites.md), [call-sites atlas](pc-build-b-call-sites.md) and [settings index](pc-build-b-settings-index.md) — direct field/call coordinates; the 360/362 call list is consistent with those atlases.
- [Merchant price writers](pc-build-b-merchant-prices.md) and [merchant/weapon initial-upgrade audit](pc-build-b-merchant-weapon-audit.md) — merchant-side pages; intentionally not duplicated here.

Reproduce selected methods from the workspace root with explicit nonzero rows, for example `python3 .harness/analysis/build_b_reference.py 119 120 148 149 150 151 152 158 159 160 166 167 168 169 170 171 172 173 181 185 186 360 362` (or use the saved traces in `$HARNESS_SCRATCH`). Do not invoke the reference script with no arguments casually; it regenerates the full atlases after verifying the executable hash. These are static instruction predictions only; no PC seed comparison or phone playtest was performed for this page.
