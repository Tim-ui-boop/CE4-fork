# Build B: optional scripted and extra enemy writers

Evidence: `WriteEntriesForExtraEnemies` (MethodDef 338), `WriteNewEnemyEntry` overloads (329–331), and the direct call sites in `RandomizeEnemies` (344), `MoveAndRemoveEnemies` (328) and `SetMerchants` (327) from the [call-sites atlas](pc-build-b-call-sites.md). Reproduce the selected rows from the workspace root with `python3 .harness/analysis/build_b_reference.py 338 329 330 331`. These routines overwrite **fixed PC ESL locations**; they are not entries from the random room replacement loop, and the file offsets are relative to PC ESL files (`emleon01.esl`, `emleon07.esl`), not G4BE08 disc offsets. Read the selected room/row constraints in [room constructors](pc-build-b-constructor-data.md) before porting any write to the GameCube. Coordinates below are hexadecimal IL offsets; integer constants are decimal unless prefixed with `0x`.

## `WriteNewEnemyEntry` overloads (329–331)

All three overloads are instance methods on `RE4RND_v2.MainForm`. Each allocates a new `byte[32]`, fills selected offsets from its arguments, and calls `Stream.Write(buffer, 0, 32)` at the stream position set by its caller. None of the three calls `Seek`, `Random.Next` or `Close`; each returns after that single write. IL sizes are 148 bytes (329), 149 bytes (330) and 181 bytes (331). `BitConverter.GetBytes(short)` (`MemberRef 0x0A000295`) supplies the two-byte little-endian values for `x`, `y`, `z`, `r`.

| Row | Signature (parameter names from Param metadata) | Role / caller |
|---|---|---|
| 329 | `void WriteNewEnemyEntry(byte byte0x18, byte byte0x19, byte enemyId, byte subId, short x, short y, short z, short r, FileStream eslFile)` | Base 32-byte form; byte 0 is literal `1`. Called by 327 `SetMerchants` at 0x27C and by 338 at 13 call sites. |
| 330 | Same nine parameters plus trailing `byte spawnByte` | Byte 0 is `spawnByte` instead of literal `1`; all other bytes match row 329. Called only by 328 `MoveAndRemoveEnemies` (0x40, 0x6F, 0x9A, 0x713, 0x743, 0x773); method 338 never calls it. |
| 331 | `void WriteNewEnemyEntry(byte byte0x18, byte byte0x19, byte[] byteArray, short x, short y, short z, short r, byte byte0x1A, FileStream eslFile)` | Copies `byteArray[0..6]` into bytes 1–7; bytes 24/25 receive `byte0x18`/`byte0x19`, byte 26 receives `byte0x1A`. Called only by 338 at the ten R324 sites. |

Row 331 reads only seven elements from `byteArray`; byte 9 remains the literal `7` (there is no `byteArray[7]` read). Untouched positions in the freshly allocated array are zero. Names such as `enemyId` and `subId` are the executable's parameter metadata names; the mapping from each byte offset to runtime enemy/spawn semantics is not independently proved by these writers.

### 32-byte record layout

| Offset | Size | Row 329 | Row 330 | Row 331 |
|---|---|---|---|---|
| 0 | 1 | `1` | `spawnByte` | `1` |
| 1 | 1 | `enemyId` | `enemyId` | `byteArray[0]` |
| 2 | 1 | `subId` | `subId` | `byteArray[1]` |
| 3–7 | 5 | 0 | 0 | `byteArray[2..6]` |
| 8 | 1 | `0xD0` (208) | `0xD0` | `0xD0` |
| 9 | 1 | `7` | `7` | `7` |
| 10–11 | 2 | 0 | 0 | 0 |
| 12–13 | 2 | `x` (int16 LE) | `x` | `x` |
| 14–15 | 2 | `y` (int16 LE) | `y` | `y` |
| 16–17 | 2 | `z` (int16 LE) | `z` | `z` |
| 18–19 | 2 | 0 | 0 | 0 |
| 20–21 | 2 | `r` (int16 LE) | `r` | `r` |
| 22–23 | 2 | 0 | 0 | 0 |
| 24 | 1 | `byte0x18` | `byte0x18` | `byte0x18` |
| 25 | 1 | `byte0x19` | `byte0x19` | `byte0x19` |
| 26 | 1 | `0x1A` (26) | `0x1A` (26) | `byte0x1A` |
| 27–31 | 5 | 0 | 0 | 0 |

## Method 338: gates, fixed seeks, records and random draws

`WriteEntriesForExtraEnemies` (MethodDef 338, RVA `0x1F684`, IL length 1439/`0x59F` bytes) has signature `void WriteEntriesForExtraEnemies(System.Random rndInst)` and seven locals (`System.IO.FileStream` local 0; int32 locals 1–6 for seek bases and loop counters). It has no exception handlers. `RandomizeEnemies` (344) calls it at IL `0xADB` after `ldarg.0`/`ldarg.1` at `0xAD9`–`0xADA`, so 338 receives 344's `rndInst` (`System.Random`) parameter. Files are opened with `System.IO.File.Open(path, FileMode.Open)` (`ldc.i4.3`), so a missing file throws rather than being created; this is static IL reading, not an observed run. `EtcPath` is loaded through `ldsfld` at 0000, 00DE, 02CD and 03B3.

The four checkbox blocks run in this order:

| Block | Checkbox field | Gate | File and seek/write span | Writer; records per enabled block | `Random.Next` draws |
|---|---|---|---|---|---|
| Luis cabin | `luisCabinExtraEnemiesCheckBox` | `ldfld` 0017; `brfalse` 0021 → 00C8 | Opens `emleon01.esl` **before** the check (0000–0015); seeks 0x11A0, 0x11C0, 0x11E0+32i (i=0..2) | 329; 5 records (0x11A0–0x123F) | 0 |
| U3 | `u3ExtraEnemiesCheckBox` | `ldfld` 00CF; `brfalse` 00D9 → 02BD | Opens `emleon07.esl` 00DE–00F3; seeks 0x16E0+32i (i=0..2), 0x1740, 0x1760, 0x1780, 0x17A0, 0x17C0, 0x17E0, 0x1800+32i (i=0..4) | 329; 14 records (0x16E0–0x189F) | 5 |
| Saddler | `saddlerBossExtraEnemiesCheckBox` | `ldfld` 02BE; `brfalse` 02C8 → 03A3 | Opens `emleon07.esl` 02CD–02E2; seeks 0x1900+32i (i=0..7), 0x1A00+32i (i=0..4) | 329; 13 records (0x1900–0x1A9F) | 5 |
| R324 beta room | `betaRoomR324ExtraEnemiesCheckBox` | `ldfld` 03A4; `brfalse` 03AE → 059E | Opens `emleon07.esl` 03B3–03C8; one seek to 0x1E80, then ten sequential 32-byte writes | 331; 10 records (0x1E80–0x1FBF) | 0 |

Details:

- Every call writes exactly 32 bytes. The ranges above are record spans (`seek` plus 32 bytes per write, or the loop union); all fit inside the shipped 8160-byte `EslData/emleon01.esl` and `EslData/emleon07.esl` copies. `EtcPath` resolution is not traced here, and no claim is made that these fixed offsets match any particular original record.
- The cabin `emleon01.esl` stream is opened at 0000–0015 and closed at 00C8–00C9 on both checked and unchecked paths; only the writes/seeks are skipped when unchecked. `emleon07.esl` is opened and closed independently inside each enabled U3/Saddler/R324 branch (`Close` at 02B8, 039E and 0599); if all three checkboxes are false it is never opened.
- Branch direction follows directly from the `brfalse` offsets above. Only two `Random.Next` call sites exist in method 338: 029C in the U3 second loop and 0382 in the Saddler second loop. Both call `System.Random.Next(int32, int32)` (MemberRef `0x0A000133`, parent TypeRef 50 `System.Random`, signature `20 02 08 08 08`) with arguments `-16384` and `16383`, followed by `System.Convert.ToInt16(int32)` (`MemberRef 0x0A0002A3`, signature `00 01 06 08`). For .NET `Random.Next(minValue, maxValue)` the lower bound is inclusive and the upper bound exclusive, so the predicted result range is `[-16384, 16382]`; all values fit `short`. Each enabled U3/Saddler block draws five times (one per iteration of its second loop); disabled blocks skip those call sites; cabin and R324 contain no random call. With both U3 and Saddler enabled, the draw order is U3 loop 0..4 then Saddler loop 0..4 (10 draws). Those draws use the caller's `rndInst` passed from 344 and therefore advance that shared stream when 338 is invoked from 344. This is a static control-flow prediction, not an observed PC seed.

### Cabin block (`emleon01.esl`, row 329)

Gate: `brfalse` at 0021 jumps to 00C8. When enabled, `local1` is the seek base; each call is row 329 with `byte0x18=28`, `byte0x19=1`, `enemyId=42`:

| Call IL | Seek | Count | `subId` | `x` | `y` | `z` | `r` |
|---|---|---|---|---|---|---|---|
| 004A | 0x11A0 | 1 | 0 | 11316 | 0 | -5349 | 0 |
| 0077 | 0x11C0 | 1 | 0 | 11654 | 0 | -5169 | -8192 |
| 00BB | 0x11E0+32i, i=0..2 | 3 | 2 | 11200−100i | 318 | -4863 | 16384 |

The 00BB loop increments local2 from 0 while `local2 < 3` (increment 00C0–00C3, `blt.s` at 00C6); its seek expression at 0086–0094 is `local1 + local2*32`.

### U3 block (`emleon07.esl`, row 329)

Gate: `brfalse` at 00D9 jumps to 02BD. Enabled calls are row 329 with `byte0x18=27`, `byte0x19=3`, `enemyId=42`, `subId=0`:

| Call IL | Seek | Count | `x` | `y` | `z` | `r` |
|---|---|---|---|---|---|---|
| 013B | 0x16E0+32i, i=0..2 | 3 | 475 | 0 | 500−400i | -8191i |
| 016E | 0x1740 | 1 | 2000 | 0 | -380 | 16383 |
| 0199 | 0x1760 | 1 | 2000 | 0 | -420 | 8192 |
| 01C4 | 0x1780 | 1 | 1630 | 0 | -200 | 16383 |
| 01EF | 0x17A0 | 1 | 6120 | 426 | 2320 | 0 |
| 021E | 0x17C0 | 1 | 6287 | 426 | 2249 | 4096 |
| 024D | 0x17E0 | 1 | 6408 | 426 | 2110 | 8192 |
| 02A7 | 0x1800+32i, i=0..4 | 5 | 7239 | 426 | 300+200i | `ToInt16(Next(-16384,16383))` |

Loop bounds: first loop `local3 < 3` (`blt.s` -74 at 0146), second loop `local4 < 5` (`blt.s` -90 at 02B5). Both seek to `local1 + local*32` (00FE–0107 and 025D–0267). The second loop's `Next` call is at 0291–02A1.

### Saddler block (`emleon07.esl`, row 329)

Gate: `brfalse` at 02C8 jumps to 03A3. Enabled calls are row 329 with `byte0x18=50`, `byte0x19=3`, `enemyId=42`, `subId=0`:

| Call IL | Seek | Count | `x` | `y` | `z` | `r` |
|---|---|---|---|---|---|---|
| 0328 | 0x1900+32i, i=0..7 | 8 | -3500 | 1581 | 8000−200i | 16383 |
| 038D | 0x1A00+32i, i=0..4 | 5 | -5200 | 1731 | 8200−300i | `ToInt16(Next(-16384,16383))` |

Loop bounds: first loop `local5 < 8` (`blt.s` -74 at 0336), second loop `local6 < 5` (`blt.s` -90 at 039B). The second loop's `Next` call is at 0377–0387.

### R324 block (`emleon07.esl`, row 331)

Gate: `brfalse` at 03AE jumps to 059E (`ret`). When enabled, one seek at 03C9–03D8 positions the stream at 0x1E80. Ten row-331 calls follow at 0401, 042E, 045B, 0488, 04B5, 04E2, 050F, 0539, 0566 and 0593 with `byte0x18=36`, `byte0x19=3`, `byte0x1A=26` and `r=0`.

Each call creates a new `byte[7]`, fills it from `ldtoken 0x04000275` through `RuntimeHelpers.InitializeArray`, and passes the same array. Field row 0x275 has `HasFieldRVA`; its FieldRVA row 80 has RVA 0x99008, mapping in the embedded image `.text` section to package file offset 0x9DA208. The first seven bytes there are `1C 07 0D 00 80 00 00`, so bytes 1–7 of every R324 record are `1C 07 0D 00 80 00 00`. The `x`/`y`/`z` values are:

| Call IL | `x` | `y` | `z` |
|---|---|---|---|
| 0401 | -1077 | 1552 | 357 |
| 042E | -1094 | 1630 | -146 |
| 045B | -815 | 1638 | -169 |
| 0488 | -776 | 1640 | -365 |
| 04B5 | -1178 | 1627 | -288 |
| 04E2 | -834 | -369 | -1085 |
| 050F | -795 | 226 | -922 |
| 0539 | -71 | 237 | 285 |
| 0566 | 2041 | 336 | 326 |
| 0593 | 1840 | -279 | -2091 |

Because only one seek precedes the ten writes, the record starts are 0x1E80+32k for k=0..9, spanning 0x1E80–0x1FBF.

## Scope, corrected old assumptions and remaining gaps

- The earlier statement that row 329 invokes `GetNextEnemyBytes` was wrong: rows 329–331 build their own 32-byte buffers, and `GetNextEnemyBytes` is MethodDef 318, not called from method 338. Method 338 contains no random candidate array or pool selection; its only arrays are the ten identical seven-byte `InitializeArray` buffers for row 331.
- The cabin and U3/Saddler branches use fixed parameters plus loop arithmetic; only the `r` fields in the U3/Saddler second loops consume random draws. `IsU3Enabled` (MethodDef 314) still returns `false` (IL `ldc.i4.0`; `ret`); the dedicated `u3ExtraEnemiesCheckBox` read in 338 is separate. U3 absent from the regular pool does not mean this batch is off.
- Verified only statically here: the four checkbox checks, fixed seek/write spans, record bytes, static array contents and two `Random.Next` sites. **Not yet established:** how the PC executable parses these 32-byte records into live enemies (kind, position, spawn trigger), whether these writes overwrite original template content at those offsets, story reachability, or any G4BE08 equivalent. The [enemy HP page](pc-build-b-enemy-hp.md) documents a separate PC HP loop over 32-byte records; it is not evidence for these writers' spawn semantics. No PC run capture or phone test was observed for this page.
