# Build B campaign enemy layout pass: `MoveAndRemoveEnemies` (MethodDef 328)

Research only. This page records a static IL trace of `RE4RND_v2.MainForm.MoveAndRemoveEnemies` (MethodDef 328) in the fingerprinted April 11 Build B executable (SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc`), plus its caller and the fixed PC ESL files it rewrites. It expands the compact `safeBingoRoomSpawnsCheckBox` note in [Selected Ganados, enemy bytes and spawn/replacement controls](pc-build-b-enemy-generation.md) and the row-330 pointer in [Extra scripted and extra enemy writers](pc-build-b-extra-enemies.md). It does not replace the 317/318 variation trace in [Enemy settings and the GetNextGanadoVariation pool](pc-build-b-enemy-controls.md), and it does not claim a PC seed run, an observed PC output file, or any GameCube/phone runtime behavior.

Saved traces used: `$HARNESS_SCRATCH/fresh-328.il` (full row 328), `$HARNESS_SCRATCH/b-enemy-328-338.il` (rows 328 and 338), `$HARNESS_SCRATCH/b-audit-final.il`, `$HARNESS_SCRATCH/fresh-344.il` and `$HARNESS_SCRATCH/b-344-decoded.txt` (caller context), and `$HARNESS_SCRATCH/b-enemy-writers.il` (rows 329–331). The executable hash was verified before resolving FieldRVA payloads and metadata parameter names. Coordinates below are hexadecimal IL offsets unless marked otherwise; file offsets are shown in decimal and hex. Record indexes are zero-based and derived as `fileOffset / 32` for the 32-byte PC ESL record grid.

## Method identity and evidence boundary

| Property | Value |
|---|---|
| MethodDef | 328 `RE4RND_v2.MainForm.MoveAndRemoveEnemies` |
| Shape | instance method, no parameters, returns `void` |
| RVA / code size | `0x1D534`; `0xE4E` bytes (3662), 1499 instructions |
| Header / locals | fat header flags `0x13` (`InitLocals`, no `MoreSects`), 42 locals (ints, `byte[]`, `short`, `FileStream`, `List<byte[]>`, `int[]`) |
| Exception handlers | none: no extra sections (`MoreSects` bit clear); no `try`/`finally` around streams |
| Direct field reads | `Globals.EtcPath` at `0000`, `03F0`, `0578`, `06A9`, `077E`, `0A04`, `0A6F`, `0B23`, `0D66`, `0DCA`; `MainForm.safeBingoRoomSpawnsCheckBox` only at `00B5` and `0407` |
| App-method calls | `WriteNewEnemyEntry` (row 330) six times: `0040`, `006F`, `009A`, `0713`, `0743`, `0773` |
| Randomness | none: no `Random.Next`, no `rndInst` parameter, no `GlobalLuck` read |
| File copies / logging | none: only `File.Open`, `Seek`, `Write`, `WriteByte`, `Close`; no `File.Copy`, no `StreamWriter`, no log line |

A direct scan of all 873 decoded method bodies found only one app caller of Method 328: `344 RandomizeEnemies` at IL `0AD4`. The same scan found row 330 called only from 328 at the six offsets above, and `safeBingoRoomSpawnsCheckBox` direct field references only at 328 `00B5`/`0407` plus `InitializeComponent` (470) UI setup. The generated [application call-sites atlas](pc-build-b-call-sites.md) and [control-to-code atlas](pc-build-b-control-sites.md) agree.

## Caller context inside `RandomizeEnemies` (344)

`RandomizeEnemies` opens `EtcPath + "emleon00.esl"` at `0000–0015`, seeks offset 1 and writes byte 0 at `0016–0021`, then closes it at `0026` before testing `randomizeEnemiesCheckBox` at `002B–0036` ([enemy-generation page](pc-build-b-enemy-generation.md)). That entry-side byte clear is separate from 328. With the master checkbox off, `0036` branches directly to the method's single `ret` at `2836`, so 328 is not called and none of its writes occur.

With the master checkbox on, the straight-line call sequence near `0ACD` is:

| IL | Call |
|---|---|
| `0ACE` | `SetMerchants` (327) |
| `0AD4` | `MoveAndRemoveEnemies` (328) |
| `0ADB` | `WriteEntriesForExtraEnemies` (338) |
| `0AE3` | `GetSelectedGanados` (315), beginning the selection/main-loop setup |

`snakeReplacementComboBox`'s skip branches at `0934`, `093A` and `0941` target `0ACD` (the `ldarg.s 5` `isVrGeneration` test is at `093F`), not a later point; they bypass only the snake block. No branch before `0AD4` jumps past `0AD4` except the master gate at `0036`, and the method has only one `ret` (`2836`). Therefore, on the traced control flow, **every invocation of 344 that passes the master enemy checkbox reaches 328**, independent of the snake replacement selection, `isEmergencyRoll`, `isVrGeneration` or room/pool selections. 328 takes no arguments, so it does not even see those flags.

328 runs before the main per-room ESL loop, which loads `EtcPath` at `0CA3` and opens `room.EmFile` at `0CB5`, and before 338 writes its fixed emleon01/emleon07 records. Its writes therefore land on the same PC files that 344 later rewrites; the net effect after all of 344 is not simulated here (see [Unresolved limits](#unresolved-limits)).

## Settings gates and enabled versus disabled behavior

328 reads exactly one setting: `safeBingoRoomSpawnsCheckBox`. The [settings index](pc-build-b-settings-index.md) lists shipped Default / Normal / Hard values `1` / `1` / `1`, and its tooltip reads “If enabled, the enemies close to the exit door will be moved to a safe position. It applies for both day and night time versions of the room.” The control atlas lists only 328 `00B5`/`0407` and UI setup as direct sites; 344 itself never reads the checkbox.

| State | What 328 does |
|---|---|
| `randomizeEnemiesCheckBox` off | 328 is never called. 344's separate byte-1 clear of `emleon00.esl` at `0016–0021` still happens, as documented on the enemy-generation page. |
| Master on, `safeBingoRoomSpawnsCheckBox` **checked** | Every unconditional fixed seek/write below runs, plus the six safe-Bingo 10-byte writes in `emleon00.esl` and `emleon01.esl`. |
| Master on, `safeBingoRoomSpawnsCheckBox` **unchecked** | `00BF` branches to `0148` and `0411` branches to `049A`, skipping only the six safe-Bingo seeks and writes. The rest of 328 is unchanged. No substitute zeroing occurs. |

The checkbox has no random draw of its own and no path changes RNG consumption: checked and unchecked executions of 328 both consume zero draws. Toggling it cannot shift any later PC seed outcome through 328 (whether later code reads the modified bytes back is a separate runtime question not traced here).

## File sequence and failure behavior

Every file is opened with `File.Open(EtcPath + "emleon0N.esl", FileMode.Open)` (`ldc.i4.3` at `000F` and every subsequent open). A missing file therefore throws rather than being created; this is a static IL prediction, not an observed run. The method has no exception handlers, so any exception inside one file block would skip the remaining files and leave the current stream unclosed. There are 10 open/close cycles for eight files (`emleon03.esl` and `emleon04.esl` are each opened twice):

| File | Open IL | Close IL | Notes |
|---|---|---|---|
| `emleon00.esl` | `0000–0015` | `03EB` | first stream local 3 |
| `emleon01.esl` | `03F0–0405` | `0573` | |
| `emleon02.esl` | `0578–058D` | `06A4` | |
| `emleon03.esl` | `06A9–06BE` | `0779` | reopened at `0A04–0A19`, closed `0A6A` |
| `emleon04.esl` | `077E–0793` | `09FF` | reopened at `0A6F–0A84`, closed `0B1E` |
| `emleon05.esl` | `0B23–0B38` | `0D61` | |
| `emleon06.esl` | `0D66–0D7B` | `0DC5` | |
| `emleon07.esl` | `0DCA–0DDF` | `0E48` | `ret` at `0E4D` |

The shipped PC `Rnd_April_11_B/RE4_PC_Randomizer/EslData/emleon00.esl` through `emleon07.esl` are each 8160 bytes, i.e. 255 × 32-byte records. Every offset 328 touches is inside 8160 bytes. `EtcPath` resolution is not traced here; [extra-enemies](pc-build-b-extra-enemies.md) already notes the same open mode and unresolved path resolution for row 338. 328 never touches `omake00–07.esl`.

## Record layout and payload constants

The [row 329–331 32-byte record layout](pc-build-b-extra-enemies.md) places record byte 0 at `+0` (`spawnByte` for row 330), kind at `+1` (`enemyId`), subtype at `+2` (`subId`), `0xD0` at `+8`, `7` at `+9`, little-endian x/y/z at `+12/+14/+16`, two zero bytes at `+18`, little-endian r at `+20`, two zero bytes at `+22`, `byte0x18`/`byte0x19` at `+24/+25`, `0x1A` at `+26`, and zero at `+27..+31`. The [enemy HP page](pc-build-b-enemy-hp.md) independently records kind and subtype at bytes `+1/+2` for the same 32-byte grid. Those facts define the decoded x/y/z/r fields in the tables below; they do not prove the runtime meaning of the coordinate units or of `spawnByte`.

Payloads are read from FieldRVA rows in the embedded image via `RuntimeHelpers.InitializeArray`. Tokens below are metadata field tokens; their compiler-generated field names are SHA-256-like strings. All payload bytes are exact. Write lengths map to record offsets as follows: 6 bytes cover `+12..+17` (x/y/z), 10 bytes cover `+12..+21` (x/y/z, pad, r), and 12 bytes cover `+12..+23` (adding `+22..+23`, which are zero in every listed 12-byte payload).

| Field token | Len | Raw bytes (hex) | Decoded at record `+12..` (signed 16-bit x, y, z; pad at `+18`; r at `+20`) |
|---|---:|---|---|
| `0x04000260` | 10 | `9F 08 D8 00 AA F4 00 00 00 00` | x=2207, y=216, z=-2902, pad=0, r=0 |
| `0x04000255` | 10 | `98 08 D9 00 74 F4 00 00 00 00` | x=2200, y=217, z=-2956, pad=0, r=0 |
| `0x04000257` | 10 | `18 08 D9 00 AA F4 00 00 00 10` | x=2072, y=217, z=-2902, pad=0, r=4096 |
| `0x04000266` | 6 | `42 04 07 00 40 FC` | x=1090, y=7, z=-960 (leaves `+18..+31` untouched) |
| `0x04000239` | 6 | `2D 05 07 00 BC FD` | x=1325, y=7, z=-580 |
| `0x04000259` | 6 | `2E 04 07 00 BC FD` | x=1070, y=7, z=-580 |
| `0x0400024F` | 10 | `6A 04 07 00 F8 F8 00 00 00 00` | x=1130, y=7, z=-1800, pad=0, r=0 |
| `0x0400022D` | 6 | `2E 04 07 00 CE FA` | x=1070, y=7, z=-1330 |
| `0x0400024D` | 10 | `00 05 07 00 F8 F8 00 00 00 00` | x=1280, y=7, z=-1800, pad=0, r=0 |
| `0x0400023C` | 6 | `32 05 07 00 CE FA` | x=1330, y=7, z=-1330 |
| `0x04000269` | 6 | `28 05 07 00 40 FC` | x=1320, y=7, z=-960 |
| `0x04000246` | 12 | `B0 FF 00 00 20 E5 00 00 00 00 00 00` | x=-80, y=0, z=-6880, pad=0, r=0, extra `+22..+23`=0 |
| `0x04000267` | 12 | `24 FF 00 00 88 E6 00 00 00 00 00 00` | x=-220, y=0, z=-6520, pad=0, r=0 |
| `0x04000279` | 12 | `96 00 00 00 20 E5 00 00 00 00 00 00` | x=150, y=0, z=-6880, pad=0, r=0 |
| `0x04000228` | 12 | `06 FA 00 00 38 EB 00 00 02 E6 00 00` | x=-1530, y=0, z=-5320, pad=0, r=-6654 |
| `0x04000264` | 12 | `D0 07 BC 02 49 EB 00 00 08 DA 00 00` | x=2000, y=700, z=-5303, pad=0, r=-9720 |
| `0x0400024B` | 12 | `09 02 00 00 8E EA 00 00 A5 FF 00 00` | x=521, y=0, z=-5490, pad=0, r=-91 |
| `0x0400023E` | 12 | `24 FA 00 00 28 E7 00 00 4A FF 00 00` | x=-1500, y=0, z=-6360, pad=0, r=-182 |
| `0x04000251` | 12 | `00 00 C2 01 60 FA 00 00 11 01 00 00` | x=0, y=450, z=-1440, pad=0, r=273 |
| `0x04000250` | 12 | `48 F4 C8 00 58 02 00 00 1F F6 00 00` | x=-3000, y=200, z=600, pad=0, r=-2529 |
| `0x04000258` | 12 | `30 F8 20 03 60 09 00 00 24 3E 00 00` | x=-2000, y=800, z=2400, pad=0, r=15908 |
| `0x0400026A` | 12 | `78 05 34 03 00 00 00 00 00 00 00 00` | x=1400, y=820, z=0, pad=0, r=0 |
| `0x04000270` | 12 | `B0 04 34 03 2C 01 00 00 4A FF 00 00` | x=1200, y=820, z=300, pad=0, r=-182 |
| `0x04000234` | 12 | `20 03 20 03 CA FE 00 00 4A FF 00 00` | x=800, y=800, z=-310, pad=0, r=-182 |
| `0x0400026D` | 12 | `4C 04 2A 03 02 FE 00 00 4A FF 00 00` | x=1100, y=810, z=-510, pad=0, r=-182 |
| `0x0400027B` | 12 | `02 F3 5E 01 50 04 00 00 2C CC 00 00` | x=-3326, y=350, z=1104, pad=0, r=-13268 |
| `0x04000256` | 12 | `7E F3 12 01 40 03 00 00 28 CC 00 00` | x=-3202, y=274, z=832, pad=0, r=-13272 |
| `0x04000263` | 12 | `D9 F2 5E 01 DA 02 00 00 28 CC 00 00` | x=-3367, y=350, z=730, pad=0, r=-13272 |
| `0x04000244` | 10 | `CC 0A EF FA 3B F6 00 00 01 C0` | x=2764, y=-1297, z=-2501, pad=0, r=-16383 |
| `0x04000232` | 20 | `C0 05 00 00 E0 05 00 00 00 06 00 00 40 09 00 00 60 0A 00 00` | `int[5]` = 1472, 1504, 1536, 2368, 2656 (seek-only loop) |

Two 12-byte list payloads in `emleon04.esl` are built inline rather than from FieldRVA: `newarr System.Byte` length 12 at `08E2` followed by `stelem.i4` index 4 = 244 and index 5 = 232 (`08E9–08F6`), and another at `094B` with index 4 = 232 and index 5 = 227 (`0952–095F`). `stelem.i4` (`0x9C`) on a `byte[]` is type-unsafe IL, and neither its exact NativeAOT byte placement nor whether the runtime rejects it was observed. If interpreted as 4-byte int32 stores at scaled int32 positions, the payloads are `00 00 00 00 F4 00 00 00 E8 00 00 00` and `00 00 00 00 E8 00 00 00 E3 00 00 00`; a port should treat these two payloads as unverified byte-for-byte rather than assuming the scaling.

## `WriteNewEnemyEntry` (row 330) calls

All six calls use row 330's instance overload. Param metadata names are `(byte byte0x18, byte byte0x19, byte enemyId, byte subId, short x, short y, short z, short r, FileStream eslFile, byte spawnByte)`. Per the [extra-enemies writer layout](pc-build-b-extra-enemies.md), row 330 writes one freshly allocated 32-byte record at the stream's current position: byte 0 is `spawnByte`; bytes 1/2 are `enemyId`/`subId`; bytes 8/9 are `0xD0`/`7`; bytes 12/14/16/20 are little-endian x/y/z/r; bytes 24/25/26 are `byte0x18`/`byte0x19`/`0x1A`; all remaining bytes are 0. Every call in 328 passes `spawnByte = 0` (`ldc.i4.0` immediately before the call), so all six resulting records have byte 0 = 0, unlike row 329's literal 1.

| Call IL | Seek IL | File / offset | Record | byte0x18 | byte0x19 | enemyId | subId | x | y | z | r | spawnByte |
|---:|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `0040` | `001E` | `emleon00` `192` (`0x00C0`) | 6 | 0 | 1 | 18 (`0x12`) | 0 | 8332 | -613 | 194 | 4096 | 0 |
| `006F` | `004D` | `emleon00` `224` (`0x00E0`) | 7 | 0 | 1 | 18 | 0 | 8193 | -614 | 398 | 4096 | 0 |
| `009A` | `007C` | `emleon00` `256` (`0x0100`) | 8 | 0 | 1 | 18 | 0 | 8626 | -612 | 393 | 0 | 0 |
| `0713` | `06F0` | `emleon03` `6496` (`0x1960`) | 203 | 12 | 2 | 27 (`0x1B`) | 7 | 3802 | 350 | 1840 | -12188 | 0 |
| `0743` | `0720` | `emleon03` `6528` (`0x1980`) | 204 | 12 | 2 | 27 | 7 | 3788 | 350 | 1358 | -4096 | 0 |
| `0773` | `0750` | `emleon03` `6720` (`0x1A40`) | 210 | 12 | 2 | 27 | 7 | 2625 | 350 | 1833 | 4096 | 0 |

Both sets write 32-byte-aligned records: the three `emleon00` records carry template room tag `(byte24, byte25) = (0, 1)`, matching constructor `R100` (“R100, Game start”), and the three `emleon03` records carry `(12, 2)`, matching `R20C_A` (“R20C, Gallery 1/Dining room” before the Ashley rescue). See [Affected PC room groups](#affected-pc-room-groups-from-the-shipped-pc-template) for the source and limits of that tag correlation.

## `emleon00.esl` write inventory

Open `0000–0015`; close `03EB`. Operations are in IL order. Zero fills are `WriteByte(0)` loops writing one zero per iteration; lengths and loop ranges are listed.

| Seek IL → write IL | Offset (dec / hex) | Record(s) | Action |
|---|---|---|---|
| `001E` → `0040` | 192 / `0x00C0` | 6 | row 330 overwrite (32 bytes) |
| `004D` → `006F` | 224 / `0x00E0` | 7 | row 330 overwrite (32 bytes) |
| `007C` → `009A` | 256 / `0x0100` | 8 | row 330 overwrite (32 bytes) |
| `00A7` → `00AF` | 494 / `0x01EE` | 15 +14 | `WriteByte(0)`, 1 byte (low byte of y only; high byte unchanged) |
| `00DF` → `00EB` | 844 / `0x034C` | 26 +12 | if safeBingo: `Write` 10 bytes `0x04000260` |
| `010B` → `0117` | 876 / `0x036C` | 27 +12 | if safeBingo: 10 bytes `0x04000255` |
| `0137` → `0143` | 908 / `0x038C` | 28 +12 | if safeBingo: 10 bytes `0x04000257` |
| `0150` → `015D` (loop `0156–016C`) | 1088 / `0x0440` | 34–36 | zero 96 bytes (3 records) |
| `0176` → `0183` (loop `017C–0192`) | 2560 / `0x0A00` | 80–82 | zero 96 bytes (3 records) |
| `01A2` → `01B1` | 4110 / `0x100E` | 128 +14 | `BitConverter.GetBytes((short)-823)` → 2 bytes |
| `01C4` → `01D3` | 4142 / `0x102E` | 129 +14 | short `-920` |
| `01E0` → `01EF` | 4238 / `0x108E` | 132 +14 | short `-920` (note record order 128, 129, 132, 130) |
| `0202` → `0211` | 4174 / `0x104E` | 130 +14 | short `-828` |
| `021E` → `022B` (loop `0224–023D`) | 6944 / `0x1B20` | 217–222 | zero 192 bytes (6 records) |
| `0247` → `0254` (loop `024D–0266`) | 5344 / `0x14E0` | 167–173 | zero 224 bytes (7 records) |
| `0270` → `027D` (loop `0276–028C`) | 6784 / `0x1A80` | 212–214 | zero 96 bytes (3 records) |
| `0296` → `02A3` (loop `029C–02B2`) | 3552 / `0x0DE0` | 111–113 | zero 96 bytes (3 records) |
| `02BC` → `02C9` (loop `02C2–02D8`) | 3712 / `0x0E80` | 116–118 | zero 96 bytes (3 records) |
| `02E2` → `02EF` (loop `02E8–02FE`) | 3808 / `0x0EE0` | 119 | zero 32 bytes (1 record) |
| `0308` → `0315` (loop `030E–0324`) | 3648 / `0x0E40` | 114–115 | zero 64 bytes (2 records) |
| `032E` → `033B` (loop `0334–034A`) | 4256 / `0x10A0` | 133–134 | zero 64 bytes (2 records) |
| `0354` → `0361` (loop `035A–0370`) | 5088 / `0x13E0` | 159 | zero 32 bytes (1 record) |
| `037A` → `0387` (loop `0380–0396`) | 5568 / `0x15C0` | 174 | zero 32 bytes (1 record) |
| `03A0` → `03AD` (loop `03A6–03BF`) | 6272 / `0x1880` | 196–199 | zero 128 bytes (4 records) |
| `03C9` → `03D6` (loop `03CF–03E8`) | 5984 / `0x1760` | 187–192 | zero 192 bytes (6 records) |

`emleon00` summary: 14 zero-fill spans = 1440 bytes = 45 records, unconditionally; three whole-record row 330 overwrites; four 2-byte y rewrites; one single-byte zero; and (only when safeBingo is checked) three 10-byte coordinate/rotation writes.

## `emleon01.esl` write inventory

Open `03F0–0405`; close `0573`.

| Seek IL → write IL | Offset (dec / hex) | Record(s) | Action |
|---|---|---|---|
| `0431` → `043D` | 5196 / `0x144C` | 162 +12 | if safeBingo: 10 bytes `0x04000260` |
| `045D` → `0469` | 5484 / `0x156C` | 171 +12 | if safeBingo: 10 bytes `0x04000255` |
| `0489` → `0495` | 5516 / `0x158C` | 172 +12 | if safeBingo: 10 bytes `0x04000257` |
| `04B5` → `04C4` (loop `04A6–04D2`, `i=0..4`) | `1134 + 32*i`: `0x046E`, `0x048E`, `0x04AE`, `0x04CE`, `0x04EE` | 35–39 +14 | `BitConverter.GetBytes((short)-1452)` → 2 bytes each (y field) |
| `04DC` → `04E9` (loop `04E2–04FB`) | 1344 / `0x0540` | 42–45 | zero 128 bytes (4 records) |
| `0505` → `0512` (loop `050B–0521`) | 1568 / `0x0620` | 49 | zero 32 bytes (1 record) |
| `052B` → `0538` (loop `0531–0547`) | 1632 / `0x0660` | 51–52 | zero 64 bytes (2 records) |
| `0551` → `055E` (loop `0557–0570`) | 6080 / `0x17C0` | 190–195 | zero 192 bytes (6 records) |

The loop base `local0 = 1134` is set at `049A–049F`, the short constant `local2 = -1452` at `04A0–04A5`, and each iteration seeks `local0 + 32*i` at `04B5`. `emleon01` summary: 13 zeroed records (416 bytes); five y-field rewrites; three safeBingo-gated coordinate/rotation writes.

## `emleon02.esl` write inventory

Open `0578–058D`; close `06A4`.

| Seek IL → write IL | Offset (dec / hex) | Record(s) | Action |
|---|---|---|---|
| `0596` → `05A3` (loop `059C–05B2`) | 2784 / `0x0AE0` | 87 | zero 32 bytes (1 record) |
| `05BF` → `05CE` | 2766 / `0x0ACE` | 86 +14 | short `-100` (y) |
| `05E1` → `05F0` | 364 / `0x016C` | 11 +12 | short `2000` (x) |
| `05FD` → `060C` | 396 / `0x018C` | 12 +12 | short `2000` (x) |
| `0619` → `0628` | 5612 / `0x15EC` | 175 +12 | short `2000` (x) |
| `0635` → `0644` | 5644 / `0x160C` | 176 +12 | short `2000` (x) |
| `0657` → `0666` | 812 / `0x032C` | 25 +12 | short `-2000` (x) |
| `0673` → `0682` | 844 / `0x034C` | 26 +12 | short `-2000` (x) |
| `068F` → `069E` | 876 / `0x036C` | 27 +12 | short `-2000` (x) |

`emleon02` summary: one zeroed record, one y rewrite (`R201` template group), seven x rewrites (`R208` template group).

## `emleon03.esl` write inventory

Open `06A9–06BE`; close `0779`; reopen `0A04–0A19`; close `0A6A`.

| Seek IL → write IL | Offset (dec / hex) | Record(s) | Action |
|---|---|---|---|
| `06C7` → `06D4` (loop `06CD–06E6`) | 5024 / `0x13A0` | 157–160 | zero 128 bytes (4 records) |
| `06F0` → `0713` | 6496 / `0x1960` | 203 | row 330 overwrite (32 bytes) |
| `0720` → `0743` | 6528 / `0x1980` | 204 | row 330 overwrite (32 bytes) |
| `0750` → `0773` | 6720 / `0x1A40` | 210 | row 330 overwrite (32 bytes) |
| `0A22` → `0A2F` (loop `0A28–0A3E`) | 6400 / `0x1900` | 200–201 | zero 64 bytes (2 records) |
| `0A48` → `0A55` (loop `0A4E–0A67`) | 7680 / `0x1E00` | 240–244 | zero 160 bytes (5 records) |

The reopen happens after `emleon04`'s first block; the 64- and 160-byte zero fills in `emleon03` occur after that `emleon04` block in IL order. `emleon03` summary: 11 zeroed records (352 bytes) plus three row 330 overwrites.

## `emleon04.esl` write inventory

Open `077E–0793`; close `09FF`; reopen `0A6F–0A84`; close `0B1E`.

| Seek IL → write IL | Offset (dec / hex) | Record(s) | Action |
|---|---|---|---|
| `079C` → `07B6` | 6988 / `0x1B4C` | 218 +12 | 6 bytes token `0x04000266` (x/y/z) |
| `07C3` → `07DD` | 7212 / `0x1C2C` | 225 +12 | 6 bytes `0x04000239` (x/y/z) |
| `07EA` → `0804` | 7244 / `0x1C4C` | 226 +12 | 6 bytes `0x04000259` (x/y/z) |
| `0811` → `082D` | 7276 / `0x1C6C` | 227 +12 | 10 bytes `0x0400024F` (x/y/z/pad/r) |
| `083A` → `0854` | 7340 / `0x1CAC` | 229 +12 | 6 bytes `0x0400022D` (x/y/z) |
| `0861` → `087D` | 7372 / `0x1CCC` | 230 +12 | 10 bytes `0x0400024D` (x/y/z/pad/r) |
| `088A` → `08A4` | 7404 / `0x1CEC` | 231 +12 | 6 bytes `0x0400023C` (x/y/z) |
| `08B1` → `08CB` | 7436 / `0x1D0C` | 232 +12 | 6 bytes `0x04000269` (x/y/z) |
| `09D3` → `09E6` (loop `09C9–09FC`, `i=0..8`) | `6220 + 32*i`: `0x184C` … `0x194C` | 194–202 +12 | 12-byte payloads from list below |

The nine 12-byte list payloads, in list index order (each written at `6220 + 32*i`):

| `i` | Record | Payload source | Raw bytes / note |
|---:|---:|---|---|
| 0 | 194 | inline `newarr byte[12]`, `08E2–08F7` | `stelem.i4` index 4 = 244, index 5 = 232 (runtime bytes unverified; see caveat) |
| 1 | 195 | token `0x04000246` | 12 bytes from table |
| 2 | 196 | token `0x04000267` | 12 bytes |
| 3 | 197 | token `0x04000279` | 12 bytes |
| 4 | 198 | inline `newarr byte[12]`, `094B–0960` | `stelem.i4` index 4 = 232, index 5 = 227 |
| 5 | 199 | token `0x04000228` | 12 bytes |
| 6 | 200 | token `0x04000264` | 12 bytes |
| 7 | 201 | token `0x0400024B` | 12 bytes |
| 8 | 202 | token `0x0400023E` | 12 bytes |

After closing at `09FF`, 328 reopens `emleon04` at `0A6F` and zero-fills:

| Seek IL → write IL | Offset (dec / hex) | Record(s) | Action |
|---|---|---|---|
| `0A8D` → `0A9A` (loop `0A93–0AA9`) | 4128 / `0x1020` | 129 | zero 32 bytes (1 record) |
| `0AB3` → `0AC0` (loop `0AB9–0ACF`) | 4224 / `0x1080` | 132–133 | zero 64 bytes (2 records) |
| `0AD9` → `0AE6` (loop `0ADF–0AF5`) | 4640 / `0x1220` | 145–147 | zero 96 bytes (3 records) |
| `0AFF` → `0B0C` (loop `0B05–0B1B`) | 6752 / `0x1A60` | 211–213 | zero 96 bytes (3 records) |

`emleon04` summary: 17 coordinate/rotation-edited records (218, 225, 226, 227, 229, 230, 231, 232, 194–202) and 9 zeroed records (288 bytes).

## `emleon05.esl` write inventory

Open `0B23–0B38`; close `0D61`.

| Seek IL → write IL | Offset (dec / hex) | Record(s) | Action |
|---|---|---|---|
| `0BE7` → `0BFA` (loop `0BE0–0C0F`, `i=0..5`) | `652 + 32*i`: `0x028C` … `0x032C` | 20–25 +12 | 12-byte payloads from list A |
| `0C8D` → `0CA0` (loop `0C86–0CB5`, `j=0..3`) | `876 + 32*j`: `0x036C` … `0x03CC` | 27–30 +12 | 12-byte payloads from list B |
| `0D1A` → `0D2D` (loop `0D13–0D42`, `k=0..2`) | `1196 + 32*k`: `0x04AC` … `0x04EC` | 37–39 +12 | 12-byte payloads from list C |
| `0D4C` → `0D54`, `0D5B` | 4513 / `0x11A1` | 141 +1, +2 | two sequential `WriteByte(0)`: bytes `+1` and `+2` (kind and subtype positions) zeroed |

Payload lists in add order (built and written with `Write(byte[], 0, 12)`):

- List A (6): `0x04000251`, `0x04000250`, `0x04000251`, `0x04000251`, `0x04000258`, `0x04000251`.
- List B (4): `0x0400026A`, `0x04000270`, `0x04000234`, `0x0400026D`.
- List C (3): `0x0400027B`, `0x04000256`, `0x04000263`.

`emleon05` summary: 13 records get coordinate/rotation fields rewritten; record 141 bytes `+1/+2` are zeroed. No whole-record zero fill.

## `emleon06.esl` and `emleon07.esl` write inventories

`emleon06.esl` opens `0D66–0D7B`, closes `0DC5`:

| Seek IL → write IL | Offset (dec / hex) | Record(s) | Action |
|---|---|---|---|
| `0D84` → `0D91` (loop `0D8A–0DA0`) | 2592 / `0x0A20` | 81–82 | zero 64 bytes (2 records) |
| `0DB0` → `0DBF` | 3476 / `0x0D94` | 108 +20 | `BitConverter.GetBytes((short)-4096)` → 2 bytes (r field) |

`emleon07.esl` opens `0DCA–0DDF`, closes `0E48`, `ret` at `0E4D`:

| Seek IL → write IL | Offset (dec / hex) | Record(s) | Action |
|---|---|---|---|
| `0DE8` → `0E08` | 5676 / `0x162C` | 177 +12 | 10 bytes `0x04000244` via `op_Implicit` to `ReadOnlySpan<byte>` and `Stream.Write(ReadOnlySpan<byte>)` |
| `0E33` seek-only (loop `0E20–0E45`) | 1473, 1505, 1537, 2369, 2657 (`1472+1`, `1504+1`, `1536+1`, `2368+1`, `2656+1`) | 46, 47, 48, 74, 83 +1 | Seeks to byte `+1` of five records from `int[5]` `0x04000232`; no write call occurs between the seeks and `Close` (`0E48`) |

The `emleon07` loop is a verified no-op for file contents: every iteration calls `Stream.Seek(local41 + 1, SeekOrigin.Begin)` at `0E33` and then only increments/compares the loop counter (`0E39–0E45`); there is no `Write` or `WriteByte`. Its target records are 46, 47, 48 (all template room `R320`), 74 (`R320`), and 83 (`R320`). Do not invent a write when porting this method; whether the missing write is an original bug or intentional no-op is unknown from static IL.

## Safe-Bingo branch in detail

The two checkbox checks are identical: `ldfld safeBingoRoomSpawnsCheckBox` (`00B5` / `0407`), `callvirt get_Checked` (`00BA` / `040C`), `brfalse +132` (`00BF` → `0148`; `0411` → `049A`). When checked, each branch builds three 10-byte arrays with `newarr System.Byte` (`ldc.i4.s 10`) and `RuntimeHelpers.InitializeArray` from tokens `0x04000260`, `0x04000255`, `0x04000257`, then for each one calls `Seek` and `Write(bytes, 0, bytes.Length)` (full `ldlen` length 10). When unchecked, both seeks and writes are skipped; execution resumes at `0148`/`049A`.

| File | Seek IL → Write IL | Offset (dec / hex) | Record + field | Token | Decoded x / y / z / r |
|---|---|---:|---|---|---|
| `emleon00.esl` | `00DF` → `00EB` | 844 / `0x034C` | 26 +12 | `0x04000260` | 2207 / 216 / -2902 / 0 |
| `emleon00.esl` | `010B` → `0117` | 876 / `0x036C` | 27 +12 | `0x04000255` | 2200 / 217 / -2956 / 0 |
| `emleon00.esl` | `0137` → `0143` | 908 / `0x038C` | 28 +12 | `0x04000257` | 2072 / 217 / -2902 / 4096 |
| `emleon01.esl` | `0431` → `043D` | 5196 / `0x144C` | 162 +12 | `0x04000260` | 2207 / 216 / -2902 / 0 |
| `emleon01.esl` | `045D` → `0469` | 5484 / `0x156C` | 171 +12 | `0x04000255` | 2200 / 217 / -2956 / 0 |
| `emleon01.esl` | `0489` → `0495` | 5516 / `0x158C` | 172 +12 | `0x04000257` | 2072 / 217 / -2902 / 4096 |

Each 10-byte write covers record bytes `+12..+21` (x, y, z, the two bytes at `+18..+19`, and r) and leaves bytes `+0..+11` and `+22..+31` unchanged. Thus the safe-Bingo branch does not change a record's kind, subtype, spawn byte or other record metadata; it only writes position/rotation fields of existing slots. In the shipped `EslData` templates those record tags are `(1, 1)` in `emleon00` (constructor `R101, Bingo room`) and `(17, 1)` in `emleon01` (constructor `R111, Bingo room (night)`), matching the tooltip's “both day and night time versions.” That mapping is a static template correlation, not proof of runtime spawn placement or GameCube behavior.

## Affected PC room groups (from the shipped PC template)

The [room constructor table](pc-build-b-constructor-data.md) lists Byte24/Byte25 for every PC room and assigns rooms to `emleonNN.esl`; the [extra-enemies writers](pc-build-b-extra-enemies.md) put those two bytes at record offsets 24/25. In the shipped `EslData/emleon0N.esl` copies, every record whose bytes 24/25 were inspected at a touched offset matches exactly one constructor room pair. The table below summarizes which PC room groups are touched, using that shipped-template correlation. It is **not** proof that a live PC game file still has those records, that a room encounter triggers, or that GameCube rooms correspond.

| File | PC room group (template tag) | Touched records | Operations in 328 |
|---|---|---|---|
| `emleon00.esl` | R100 Game start `(0,1)` | 6–8, 15 | row 330 overwrites 6–8; `+14` byte zero on 15 |
| `emleon00.esl` | R101 Bingo room `(1,1)` | 26–28, 34–36 | safeBingo coords on 26–28 (gated); zero 34–36 (unconditional) |
| `emleon00.esl` | R103 Farm `(3,1)` | 80–82 | zero 80–82 |
| `emleon00.esl` | R105 Chief Mendez House `(5,1)` | 111–113, 116–119 | zero 111–113, 116–119 |
| `emleon00.esl` | R10A Swamp (Daytime) `(10,1)` | 114–115, 133–134, 159, 174, 187–192, 196–199 | all zeroed |
| `emleon00.esl` | R106 The old house `(6,1)` | 128–130, 132 | y = -823 (128), -920 (129), -828 (130), -920 (132) |
| `emleon00.esl` | R107 Factory `(7,1)` | 167–173, 212–214 | all zeroed |
| `emleon00.esl` | R104 Quarry `(4,1)` | 217–222 | all zeroed |
| `emleon01.esl` | R111 Bingo room (night) `(17,1)` | 162, 171–172 | safeBingo coords (gated) |
| `emleon01.esl` | R10E Canal (Merchant before Gigante boss) `(14,1)` | 35–39, 42–45, 49, 51–52 | y `-1452` on 35–39; zero 42–45, 49, 51–52 |
| `emleon01.esl` | R113 Farm (night) `(19,1)` | 190–195 | zero 190–195 |
| `emleon02.esl` | R208 Water hall `(8,2)` | 11–12, 25–27, 175–176 | x `2000` on 11–12, 175–176; x `-2000` on 25–27 |
| `emleon02.esl` | R201 Hall/Garrador 1 `(1,2)` | 86–87 | y `-100` on 86; zero 87 |
| `emleon03.esl` | R209 Reception room `(9,2)` | 157–160 | zero 157–160 |
| `emleon03.esl` | R20C_A Gallery 1/Dining room `(12,2)` | 200–201, 203–204, 210 | zero 200–201; row 330 overwrite 203, 204, 210 |
| `emleon03.esl` | R20F Gallery 2/Bridge `(15,2)` | 240–244 | zero 240–244 |
| `emleon04.esl` | R217 Clock tower, inside `(23,2)` | 129, 132–133 | zero |
| `emleon04.esl` | R20C_B Gallery 1/Dining room after rescue `(12,2)` | 145–147 | zero |
| `emleon04.esl` | R213 Novistador nest `(19,2)` | 194–202 | 12-byte payloads for all 9 records |
| `emleon04.esl` | R214 Clock tower, outside `(20,2)` | 211–213 | zero |
| `emleon04.esl` | R216 Armor room `(22,2)` | 218, 225–227, 229–232 | 6/10-byte coordinate/rotation payloads |
| `emleon05.esl` | R21D Novistador ravine (Novis 3) `(29,2)` | 20–25, 27–30, 37–39 | 12-byte payloads for all 13 records |
| `emleon05.esl` | R221 Novistador boss (Verdugo boss fight) `(33,2)` | 141 | bytes `+1/+2` zeroed |
| `emleon06.esl` | R30C Electrical room (Ashley cell) `(12,3)` | 81–82 | zero |
| `emleon06.esl` | R30A Communication tower `(10,3)` | 108 | r short `-4096` |
| `emleon07.esl` | R320 Complex (Mike area) `(32,3)` | 46–48, 74, 83 | seek to byte `+1` only; no bytes changed |
| `emleon07.esl` | R31D Pass through `(29,3)` | 177 | 10-byte payload `0x04000244` |

In the shipped templates the target slots carry these raw kind bytes: village-area kinds `0x12`, `0x13`, `0x15`, `0x23`, `0x26`, `0x27`, `0x2A` in `emleon00`; `0x17`, `0x27`, `0x29`, `0x2A` in `emleon01`; castle kinds `0x1A`, `0x1B`, `0x25`, `0x2D`, `0x3C` in `emleon02`–`emleon04`; `0x2D`/`0x2C` in `emleon05`; `0x23`/`0x25` in `emleon06`; and `0x1D`/`0x1E` in `emleon07`. Row 330 instead writes kind byte `0x12` (three `emleon00` records; template subtypes were 1, 3 and 0, while all three calls write subtype 0) and kind byte `0x1B` (three `emleon03` records, subtype 7 as in the template). These are raw PC kind bytes only: the mapping to descriptor names and GameCube modules is not established here.

Totals by write action across the eight files: 81 records zeroed by `WriteByte(0)` loops (2592 bytes), 6 whole records overwritten by row 330 (192 bytes data), 18 two-byte coordinate/r rewrites (36 bytes), 1 single-byte zero, 2 bytes zeroed at record 141, 17 records in `emleon04` and 13 in `emleon05` get coordinate/rotation payloads, 1 record in `emleon07` gets a 10-byte payload, and 5 records in `emleon07` receive only a seek. Distinct record indexes intersected by this method's operations: 56 (`emleon00`) + 21 (`emleon01`) + 9 (`emleon02`) + 14 (`emleon03`) + 26 (`emleon04`) + 14 (`emleon05`) + 3 (`emleon06`) + 6 (`emleon07`) = 149 of the 2040 records in the eight 255-record files.

## Unresolved limits

- **Static IL only.** No Build B run, no seed capture and no PC output file comparison was performed. The `Seedlogs/` directory had no independent runs at last check ([port map](pc-build-b-port-map.md)).
- **Final file contents are not established.** 328 runs before 344's main per-room loop and before row 338; later 344 writes to `EtcPath + room.EmFile` and 338 fixed records can overwrite or duplicate portions of 328's changes. Whether a given record retains 328's bytes after the full `RandomizeEnemies` pass needs a full 344 simulation or an observed PC output. 328 also runs after whatever file restoration `RestoreFiles` performed earlier in generation; that restore source was not traced here.
- **EtcPath and runtime file identity.** `EtcPath` resolution, whether the files are the shipped 8160-byte `EslData` templates or copies of installed game files, and any case/path quirks on Windows were not traced. The room-group table uses the shipped templates plus constructor Byte24/Byte25 pairing as a static correlation only.
- **Record semantics.** The 32-byte record layout is known from the row 329–331 writers and the enemy HP loop, but the runtime meanings of byte 0 (`spawnByte`), byte 8/9, byte 24/25, coordinate units, `r`, and record ordering/trigger behavior in the PC engine were not traced. All six row 330 calls pass `spawnByte = 0`; what that means for spawning or visibility is unknown.
- **Two inline 12-byte payloads.** The `stelem.i4` writes into `newarr System.Byte` at `08E9–08F6` and `0952–095F` are type-unsafe IL; their exact byte footprint in the native Build B runtime was not observed, so those two payloads remain unverified byte-for-byte.
- **Single-byte and two-byte edits.** The `WriteByte(0)` at `emleon00` `0x01EE` clears only byte `+14` of record 15 (low byte of y), leaving the high byte unchanged. Whether that is intentional is unknown. The two zero bytes at `emleon05` `0x11A1–0x11A2` clear record 141 bytes `+1/+2`; in the shipped template byte 0 was already 0, so after 328's writes that record has zero in bytes `+0..+2`, but runtime behavior is unverified and later 344 loop writes could still change it.
- **The `emleon07` seek-only loop.** `int[5]` token `0x04000232` produces five seeks to record offsets `+1` and no writes. Whether this is dead code, an original bug or a placeholder is unknown; static behavior is no file change.
- **External/indirect references.** The direct field scan covers explicit metadata field references in all 873 decoded bodies; reflection, UI wiring or generated helpers beyond `InitializeComponent` were not exhaustively ruled out. Only 328 was found to read `safeBingoRoomSpawnsCheckBox` in the generation path.
- **No GameCube or phone mapping.** PC ESL offsets, record bytes, room tags and `EtcPath` files are not G4BE08 disc structures. This page is not evidence that any enumerated PC room has a matching GameCube spawn, script trigger or safe relocation.

## Plain-language implications for CE4 porting

- **328 is a fixed template-rewrite pass, not a random generator.** It consumes no random numbers and branches only on `safeBingoRoomSpawnsCheckBox`. For the same input ESL files, every seed and every other setting produces the same 328 output; only the six Bingo coordinate writes differ between checked and unchecked. A port should not expect seed parity or RNG-order changes from this method.
- **Turning off “Safe enemy spawns for Bingo room” does not turn off the rest of 328.** The checkbox skips only six 10-byte coordinate/rotation writes in `emleon00` and `emleon01`. The other fixed writes — record zeroing, whole-record rewrites, coordinate edits and the `emleon07` seek-only loop — still run whenever `RandomizeEnemies` passes its master checkbox. Any CE4 option labeled like this checkbox should be scoped honestly to the Bingo relocation, not to the whole hardcoded cleanup.
- **Most of 328 is PC-build-specific template sanitation.** It hardcodes record indexes and coordinates for specific PC room groups across `emleon00`–`emleon07` (village/farm/quarry/factory, canal, castle water hall/gallery/clocks/armor/Novistador rooms, Verdugo room, island rooms, R320/R31D). Without the PC engine's runtime semantics and actual trigger/room-script behavior, these numbers cannot be transferred to GameCube. Translate the intent room-by-room against G4BE08 data with explicit guards, not by copying offs.
- **Safe-Bingo itself is the only user-facing feature here.** Its six writes only reposition existing records' x/y/z/r fields (`+12..+21`) and leave kind/subtype/spawn bytes untouched. A GameCube implementation would need to identify the actual day/night Bingo-room enemy rows in G4BE08 and validate that new coordinates are safe/navigable; the PC coordinates `(2207,216,-2902)`, `(2200,217,-2956)`, `(2072,217,-2902)` with `r` 0/0/4096 are PC data, not GameCube coordinates.
- **Do not port the no-op or the odd single-byte zero by accident.** A faithful port must decide explicitly whether to reproduce the `emleon07` seek-only loop (no changes) and the low-byte-only zero at `emleon00` `0x01EE`; these look suspicious as game logic and are candidates for a documented PC quirk or bug rather than a GameCube feature. Likewise decide separately whether `spawnByte = 0` rows are meant to be disabled or hidden.
- **Testing guidance for any future port.** Use instruction-predicted unit vectors first: master checkbox off must perform no 328 writes; master on plus safeBingo off must match the full static diff minus the six 10-byte writes; toggling safeBingo must not consume RNG; a mock file stream should reproduce the listed seeks, writes and the five trailing seek-only operations. Label these predicted until a real PC Build B run or an actual Android playtest confirms in-game results.

## Source evidence and reproduction

- Pinned executable: `Rnd_April_11_B/RE4_PC_Randomizer/RE4RND_v2.exe`, SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc` (verified before resolving rows/payloads).
- Traces: `$HARNESS_SCRATCH/fresh-328.il` (1499 instructions), `$HARNESS_SCRATCH/b-enemy-328-338.il`, `$HARNESS_SCRATCH/b-audit-final.il`; caller: `$HARNESS_SCRATCH/fresh-344.il` / `$HARNESS_SCRATCH/b-344-decoded.txt`; row 329–331 context: `$HARNESS_SCRATCH/b-enemy-writers.il`; row 317/318/335/339 context remains in the linked pages.
- Cross-checks run while preparing this page: metadata field/parameter resolution and FieldRVA bytes read from the embedded image; direct call/field scan over all 873 decoded bodies; static byte/size inspection of the eight shipped `EslData/emleon00–07.esl` templates (each 8160 bytes) and constructor Byte24/Byte25 correlation; link/LF/CR validation of this page. No source, game, ISO, build, install, commit or push changes were made.
