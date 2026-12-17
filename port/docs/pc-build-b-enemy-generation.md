# Build B enemy generation: selected Ganados, byte output and spawn/replacement settings

Research only. This page records static IL findings from the fingerprinted Build B executable (SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc`) for the enemy-byte output path (rows 315, 316, 318, 339 and 344) and the spawn/replacement controls consumed by `RandomizeEnemies` (344). Coordinates are hexadecimal IL offsets. See [enemy controls](pc-build-b-enemy-controls.md) for the `GetNextGanadoVariation` (317) pools, ratio-slider branches and shared `ByteArray` mutation, and the [port map](pc-build-b-port-map.md) for the wider evidence rules. No PC run, captured seed, GameCube mapping or phone playability is claimed here.

Saved scratch traces used: `$HARNESS_SCRATCH/b-ganado-variation-317.il` (315–317), `b-audit-final.il` (318 and 344), `b-344-decoded.txt` / `pc344trace`, `b-boss-339.il`, `b-emvariant-ctors.il` (798–800), `b-enemy-writers.il`, `b-enemy-328-338.il` and `b-safe-prediction.il`/`b-safe-selection.il`. Fresh explicit row decodes from the workspace root with `build_b_reference.py` (which verifies the pinned hash) were written to `$HARNESS_SCRATCH/fresh-315-316-318.il`, `fresh-323.il`, `fresh-328.il`, `fresh-339.il` and `fresh-344.il`.

## Method signatures used by this slice

| Row | Method | Signature (parameter metadata names) | IL bytes |
|---:|---|---|---:|
| 315 | `MainForm.GetSelectedGanados` | instance, one argument `currentChoices` | 200 |
| 316 | `MainForm.GetSelectedGanados` | instance, no arguments | 141 |
| 318 | `MainForm.GetNextEnemyBytes` | instance, `(Random rndInst, Enemy currentEnemy, EnemyRoom currentRoom)` | 552 |
| 323 | `MainForm.GetAllSelectedEnemies` | instance, `(bool includeNonGanadosB, currentSeedChoices)` | 44 |
| 339 | `MainForm.RandomizeBosses` | instance, `(Random rndInst, StreamWriter sw, allGanadoList, nonGanadoEnemyList, currentSeedChoices)` | 851 |
| 344 | `MainForm.RandomizeEnemies` | instance, `(Random rndInst, StreamWriter sw, bool isEmergencyRoll, EnemySelectionChoices enemyChoices, bool isVrGeneration)` | 10,295 |

The two rows named `GetSelectedGanados` are different overloads, not duplicates. Row 315 reads the choice object's `get_ChosenJJOrSuperSalvador`; row 316 takes no argument. Both start with a new `List<Enemy>` in local 0 and append in the fixed order below.

## GetSelectedGanados overloads (315 and 316)

| Condition | 315 behavior (IL) | 316 behavior (IL) |
|---|---|---|
| `IsRegularVillagerEnabled()` | Append `Villager12` only if `salvadorToVillagerRatioTrackBar.Value == 0` (`0006–0021`; the slider read at `000f–0014` and `brtrue` at `0019` skip the append for every nonzero value) | Append `Villager12` whenever enabled (`0006–0014`) |
| `IsDrSalvadorEnabled()` | Append `Villager16` (`0026–0034`) | Append `Villager16` (`0019–0027`) |
| `IsZealotOrGarradorEnabled()` | Append `Zealot1C` (`0039–0047`) | Append `Zealot1C` (`002c–003a`) |
| `IsRegularIslandGanadoEnabled()` | If regular island Ganado is enabled: when `IsArmoredGanadoEnabled()` is also true, append `IslandGanado1F` when `GlobalLuck == 0`, otherwise `IslandGanado1E` (`004c–007b`); when armored is false append `IslandGanado1E` (`007d–0083`). If regular is false but armored is true, append `IslandGanado1F` (`008a–0098`) | Append `IslandGanado1E` whenever enabled (`003f–004d`) |
| `IsArmoredGanadoEnabled()` | Handled with the regular-island branch above; never appends both `1E` and `1F` from that branch | Append `IslandGanado1F` whenever enabled (`0052–0060`) |
| `IsJJEnabled()` | Not a separate append. If `IsJJEnabled()` **or** `IsSuperSalvadorEnabled()` (`009d–00ab`), append `currentChoices.ChosenJJOrSuperSalvador` only when it is not `NoEnemy` (`00ad–00c1`) | Append `IslandGanado1D` whenever `IsJJEnabled()` (`0065–0073`) |
| `IsSuperSalvadorEnabled()` | Included in the same chose-one branch above (`009d–00c1`) | Append `IslandGanado20` whenever enabled (`0078–0086`) |

Consequences visible in the IL:

- With regular island and armored Ganado both enabled, 315 contributes one descriptor selected by `GlobalLuck` (`1F` for zero, `1E` otherwise); 316 contributes both `1E` and `1F` independently.
- In 315 the villager entry is suppressed by any nonzero `salvadorToVillagerRatioTrackBar.Value`, even though the regular-villager checkbox is enabled. Row 316 has no slider read.
- The JJ/Super Salvador entries are not the two named descriptors in 315; the chosen descriptor is whatever `get_ChosenJJOrSuperSalvador()` returns. Row 316 instead appends `IslandGanado1D` for JJ and `IslandGanado20` for Super Salvador.
- Both methods can return an empty list if every relevant enable is false (or, in 315, if the slider/JJ-Super conditions remove the only entries).

`GetAllSelectedEnemies` (323: `0000–002b`) calls 315 with `currentSeedChoices` (`0007–000d`), then `AddRange(GetSelectedNonGanados(this, currentSeedChoices))` (`000e–0016`), and if `includeNonGanadosB` is true adds `GetSelectedNonGanadosB` (`001b–0025`). Caller sites from the [call-sites atlas](pc-build-b-call-sites.md): 315 is called from 323:0008, 334:0002, 337:017c/020d, 339:02c6 and 344:0ae3/0b21; 316 is called from 332:0001, 335:05b1/0683/070d and 344:11a5. A port must not collapse these two overloads into one list builder.

## GetNextEnemyBytes (318): exact output contract

`GetNextEnemyBytes(Random rndInst, Enemy currentEnemy, EnemyRoom currentRoom)` builds two small variant lists before dispatch:

- local 0 is the output `List<byte>` created at `0000–0005`; local 1 (`0006–002C`) is `[MerchantAxe, MerchantDynamite, MerchantTorch]` in that order.
- local 2 (`002d–008a`): `[GondolaShield, GondolaShield, GondolaDynamite, GondolaDynamite, GondolaAxe, GondolaCrossbow, GondolaRL, GondolaShieldCrossbow]` in that order (the repeated Shield and Dynamite entries are intentional).
- The output list is seeded with `EnemyID` at `008b–0092`.
- `currentEnemy.Name` is loaded once into local 4 at `0097–009d`.

### Name dispatch

String equality is tested in this order:

| Name | Branch target | What is returned |
|---|---|---|
| `Ground robot` | `00DF` | `output.AddRange(DefaultVariation.ByteArray)` and immediately `ToArray` at `0221`. No subtype draw and no subtype overwrite of output[1]. |
| `Merchant (enemy)` | `00F5` | First `output.Add(SubTypes[rnd.Next(0, SubTypes.Count)])` (`00F5–0113`), then pick `local1[rnd.Next(0, 3)]` (`0118–012b`) and `AddRange(variant.ByteArray)` (`0133`). Draw order is subtype then variant. |
| `Gondola Mix` | `013D` | First pick `local2[rnd.Next(0, 8)]` (`013D–0150`), then `output.Add(SubTypes[rnd.Next(0, SubTypes.Count)])` (`0152–016F`), then `AddRange(variant.ByteArray)` (`017B`). Draw order is variant then subtype. |
| `Custom Enemy` | `0185` | Allocates `new byte[7]` (`0185–0186`), sets index 0 to `EnemyID` (`018C–0193`) and index 1 to `SubTypes[0]` (`0195–01A2`), and returns it directly (`01A3`). No random draw, no `DefaultVariation` copy and no `GlobalLuck` read; bytes 2–6 stay zero. |

Any other name falls through the branch at `00DA` to the numeric dispatch at `01A4`. The condition is exactly:

1. `EnemyID <= 0x10` goes to `01B8` (`01A4–01AC`).
2. Otherwise, `EnemyID < 0x21` goes to `01CC` (`01AE–01B6`), so IDs `0x11–0x20` call 317.
3. At `01B8`, `EnemyID < 0x40` goes to the default block `01D6` (`01B8–01C0`).
4. Otherwise, `EnemyID > 0x45` also goes to `01D6` (`01C2–01CA`); IDs `0x40–0x45` fall through to `01CC`.

At `01CC–01D5`, 318 loads `this`, `rndInst`, `currentEnemy`, `currentRoom` and calls `GetNextGanadoVariation` (317), then executes `ret` immediately. It does **not** copy, truncate, validate or append to the array returned by 317. In particular, the 13-byte result from the `Cultists 1B`/`Cultists 1C` fallback path in 317 reaches 318's caller unchanged. 317's only caller is 318 at `01D0` (call-sites atlas; the saved 318 body ends at `01D5`).

The default path at `01D6–0221` is:

1. `output.AddRange(currentEnemy.DefaultVariation.ByteArray)` (`01D6–01E2`).
2. If `SubTypes.Count > 1`, overwrite `output[1] = SubTypes[GlobalLuck]` (`01E7–0207`, `ldsfld GlobalLuck` is at `01FD`); if `SubTypes.Count <= 1`, overwrite `output[1] = SubTypes[0]` (`020E–021C`).
3. Return `output.ToArray()` (`0221–0227`).

`GlobalLuck` is the static field seeded by method 362's `Next(0,2)` draw (port map, rule checked in 362), so under the shipped generation path the index is 0 or 1. The default block does not guard against `SubTypes.Count == 0`: the `<= 1` branch still attempts `get_Item(0)`. Its output length is `1 + DefaultVariation.ByteArray.Count` (expected 7 when that array is the 6-byte enemy variation documented on the [enemy-controls page](pc-build-b-enemy-controls.md)).

### `requiresExtraByte` and `Byte1A`

The `EmVariant` constructor saved in `b-emvariant-ctors.il` (rows 798–800) has a four-argument constructor at row 799 that stores `Name` (`040003F7` at `0008`), `ByteArray` (`040003F8` at `000F`), `requiresExtraByte` (`040003F9` at `0016`) and `Byte1A` (`040003FA` at `001E`). The first constructor at row 798 only stores `Name` and `ByteArray`.

In the saved enemy traces and the fresh bodies for 315, 316, 318, 339 and 344, the tokens `040003F9` and `040003FA` appear only as those two `stfld` instructions in constructor 799: 315/316/317/318/339/344 do not read either field. Thus `requiresExtraByte`/`Byte1A` do not select branches in this output path; the byte-array lengths used by 317/318 are whatever the stored `ByteArray` contains. No app-wide exhaustive scan of the other methods was performed for these two field tokens; any consumer outside the traced rows remains unresolved.

## How callers consume the bytes (339 and 344)

### RandomizeBosses (339)

All six `GetNextEnemyBytes` call sites in 339 pass a fixed count of **7** to `Stream.Write(byte[], int, int)` with array index 0. No `ldlen` or `.Length` read of the returned array occurs in 339.

| Boss route | `GetNextEnemyBytes` call | Stored seek, then write | Notes |
|---|---:|---|---|
| R119 | `006E–0076` (`R119`) | Seek `0x501` (`007D`), `Write(bytes, 0, 7)` (`008A–008E`) | |
| R11E | `00E0–00E8` | Seek `0x1E01` (`00EF`), `Write(bytes, 0, 7)` (`00FC–0100`) | The room argument at `00E3` is `ldsfld R119`, not `R11E`. |
| R11F first | `0158–0160` (`R11F`) | Seek `0x1F01` (`0152–0157` stores it), `Write(bytes, 0, 7)` (`0170–0174`) | |
| R11F second | `01BE–01C6` (`R11E` at `01C1`) | Loop writes at `0x1F41 + i*0x20`, `i=0,1` (`0179–017E`, Seek `01CC–01DB`, `Write(bytes, 0, 7)` `01DC–01E0`) | The same selected descriptor is used, but 318 is called again on each iteration; if 317 is entered its draws are repeated, so the two written records need not have identical variation bytes. |
| R221 | `0262–026A` (`R221`) | Seek `0x1181` (`0217–021F`), `Write(bytes, 0, 7)` (`0270–0274`) | Opens/closes `emleon05.esl` around this route. |
| R224 | `0323–032B` (`R224`) | Seek `0x1921` (`02AC–02B4`), `Write(bytes, 0, 7)` (`0331–0335`) | The pool is cleared and rebuilt from `GetSelectedGanados` (315) plus enabled Krauser entries and Gigante fallback (`02BA–031D`; existing enemy-controls page records this flow). |

The two room-argument substitutions are exact IL facts. For the current 317 room-name branches (`R320`, `R11D`, `R229`, `R30A`) neither `R119` nor `R11E` selects a special branch, so they do not change the traced 317 branch decision; they still matter for any future port that keys room behavior by descriptor.

### RandomizeEnemies (344)

344 calls 318 at three sites, all with fixed-count writes:

| Site | Call | Writes and indices | Room argument / gate |
|---|---|---|---|
| Snake replacement | `0A79–0A82` | `Bio4Path` seek `0x2B5501`; `WriteByte(bytes[0])` (`0A98–0A9E`) and `WriteByte(bytes[1])` (`0AA3–0AA9`). Only indices 0 and 1 are consumed. | Always passes `R100` (`0A7D`); gated as below. |
| Don José replacement | `1746–174C` | `Bio4Path` seek `0x4DC112`; `WriteByte(bytes[0])` (`1762–1768`), `WriteByte(bytes[1])` (`176D–1773`); seek `0x4DC117`; conditional byte based on `currentEnemy.EnemyID` (`1787–17AB`); seek `0x4DC11B`; `WriteByte(bytes[3])`, `[4]`, `[5]`, `[6]` (`17BF–17E6`). Indices 0, 1, 3, 4, 5, 6 are consumed; index 2 is skipped. | Passes current room `local40` (`174A`, R100 by the gate at `1652–166A`); gated as below. The initial seek to `0x4DC10F` at `169A–16A8` is overwritten by the `0x4DC112` seek before any write. |
| Main room loop | `22C9` | See below: fixed 7, or two fixed sub-writes after `Seek(local2+1)`. | Selected room; 255-record loop with `local2` stepping `0x20` per record. |

For the Don José `0x4DC117` byte, IL `1787–17AB` writes `0` when `EnemyID` is in `0x21–0x40` inclusive, and writes `0x13` otherwise (`EnemyID <= 0x20` or `>= 0x41`). After closing the stream, 344 also copies one of three MDT files into `DataPath + "r100/0000.MDT"` based on the returned bytes (`181F–18A9`): if `bytes[0]` is in `0x21–0x3F` inclusive it copies `Tools/MDT/r100_its/0000.MDT`; otherwise if `bytes[0]` is `0x15`, `0x16` or `0x44` **and** `bytes[1]` is `0x0A` or `0x0B` it copies `Tools/MDT/r100_she/0000.MDT`; all other cases copy `Tools/MDT/r100_he/0000.MDT` (the `CreateDirectory(DataPath + "r100")` is at `180A–1819`).

In the main loop, the 318 call stores `local7`. After the common `Seek(local2+1)` at `2431–243D`, if `local40.KeepAnimation` is true and the selected enemy is in `local0` and is not `DeadEnemy` (`244C–2469`):

- room prefix `R206`: `Write(bytes, 0, 2)` (`2485–248B`), `Seek(current + 2)` (`2492–24A2`), `Write(bytes, 4, 3)` (`24A3–24A9`) — indices 0, 1, 4, 5, 6;
- otherwise: `Write(bytes, 0, 2)` (`24B0–24B6`), `Seek(current + 1)` (`24BD–24CD`), `Write(bytes, 3, 4)` (`24CE–24D4`) — indices 0, 1, 3, 4, 5, 6.

Otherwise it executes `Write(bytes, 0, 7)` (`24DB–24E1`) after the same common seek. In every branch the maximum array index read is 6 and the write counts are literal constants; 344 never reads the returned array's length.

### 13-byte fallback handling

The 13-byte return from 317's `Cultists 1B`/`Cultists 1C` fallback (`local10` = `[EnemyID]` followed by the same 6-byte `local11` twice) is passed unchanged through 318 (`01CC–01D5`). Every caller consumes only indices 0–6:

- 339 writes exactly 7 bytes from index 0 at every call site.
- 344's snake path reads only 0–1; Don José reads 0, 1, 3, 4, 5, 6; the main loop reads either 0–6 or a subset of 0–6.
- The first seven bytes of the 13-byte array are exactly the normal 7-byte fallback form `[EnemyID, Sub, variation bytes 0–4]` because the duplicate 6-byte block begins at index 7. A fixed 7-byte write therefore drops the duplicated trailing six bytes rather than spilling them into the next record. This is an instruction-derived prediction; no PC seed/run or GameCube ESL reader was exercised.
- Truncating at the write does not skip random draws: for the 13-byte Cultists fallback, 317 still performs its subtype, variant, template, shield and tail draws before returning the array, and 339's R11F second-phase loop calls 318 twice. A port must preserve the draw consumption even though only the first 7 bytes are stored.

## RandomizeEnemies (344): master gate and replacement/spawn controls

### Master checkbox and entry side effect

344 always opens `EtcPath + "emleon00.esl"` at `0000–0015`, seeks **offset 1** (`ldc.i4.1` at `0016`, `conv.i8` at `0017`, `ldc.i4.0` origin at `0018`), writes byte `0` there (`001F–0021`) and closes it (`0026`) **before** testing `randomizeEnemiesCheckBox`. At `002B–0036` a false `get_Checked` branches by `brfalse` directly to `2836` (`ret`). Thus with enemy randomization off, 344 still clears byte 1 of `emleon00.esl`, but skips `SetMaxEnemyAmount`/`SetEnemyChances` (`003C`/`0042`), all selection and replacement blocks below, the main ESL loop, and the call to `RandomizeBosses` at `282A`. All settings below are inside this master gate.

### `snakeReplacementComboBox`

Guard at `0928–0941`: the block is skipped entirely if `SelectedIndex == 3` (`0933–0934`), if `isEmergencyRoll` (`ldarg.3`) is true (`0939–093A`), or if `isVrGeneration` (`ldarg.s 5`) is true (`093F–0941`). If not skipped, 344 opens `Bio4Path` (`094D–0958`) and switches on `SelectedIndex` (`095A–0982`):

| SelectedIndex target | Replacement selection | IL |
|---:|---|---|
| 0 (`0987`) | `GetAllSelectedEnemies(includeNonGanadosB=true, currentSeedChoices)` (`0987–0990`), remove `Snake` (`0992–099E`); if list nonempty pick one with `Next(0, Count)` (`09A9–09BE`), else `NoEnemy` (`09C5–09CA`) | `0987–09CC` |
| 1 (`09D1`) | Build literal list `[Cow, Chicken, BearTrap, WireTrap]` and pick `Next(0, 4)` (`09D1–0A13`). This branch constructs the four descriptors directly; it does not read the individual enabled checkboxes for them. | `09D1–0A15` |
| 2 (`0A17`) | `GetSelectedBosses(returnGanadoIfNoneSelected=false, currentSeedChoices, rndInst)` (`0A17–0A21`), remove `NovistadorA` and `NovistadorB` (`0A23–0A3C`); if nonempty pick `Next(0, Count)` (`0A47–0A5C`), else fallback `Snake` (`0A60–0A65`) | `0A17–0A67` |
| 3 (`0A69`, also switch default `0982`) | `Snake` (`0A69–0A70`). Index 3 is already skipped by the `0933` guard, so reaching the switch with an out-of-range value selects Snake. | `0A69–0A70` |
| 4 (`0A72`) | `NoEnemy` (`0A72–0A77`) | `0A72–0A77` |

All paths join `0A79`, call `GetNextEnemyBytes(this, rndInst, selected, R100)` at `0A82`, then write only bytes 0 and 1 to `Bio4Path` offset `0x2B5501` (`0A98–0AA9`). The log line at `0AB5–0AC2` reports the chosen descriptor's `Name`. When the guard skips, the block does not open `Bio4Path` and writes nothing. Because only bytes 0/1 are written, the 318/317 variation tail is discarded; draws inside 317 are still consumed when the selected descriptor reaches it.

### `donJoseReplacementComboBox`

`donJoseReplacementComboBox` has two distinct effects.

**1. R100 room-specific variety cap (`1427–147A`).** After the room-prefix switch at `12C0`/`12F2`, the `R100` branch at `1308` compares the combo index to zero: index 0 caps `local41` with `Min(local41, 5)` (`1434–1437`); any other index uses `Min(local41, 4)` (`1440–1443`). The other room branches in the same switch use fixed caps independent of this combo: `R103` cap 2 (`144C–1454`); `R203`/`R209`/`R21D`/`R20B` cap 3 (`1458–1460`); `R113`/`R109`/`R108`/`R10C`/`R111`/`R221`/`R216` cap 4 (`1470–1478`); `R31B`/`R332` cap 5 (`1464–146C`); all other prefixes skip the room-specific cap (`147A`). This cap is applied before the add-enemy loop at `147A–14DA` and is independent of the replacement write gate below, so index 3 or VR/emergency still gets the index-dependent R100 cap.

**2. Don José replacement writes (`166F–18A9`).** The block is skipped if the current room prefix is not `R100` (`1652–166A`), if `SelectedIndex == 3` (`166F–167B`), if `isEmergencyRoll` (`1680–1681`), or if `isVrGeneration` (`1686–1688`). When active, it opens `Bio4Path`, seeks `0x4DC10F` (later overwritten), calls `GetSelectedBosses(false, currentSeedChoices, rndInst)` into local 62 (`16A9–16B3`), then switches on the combo index (`16B5–16D9`):

| SelectedIndex target | Selection written to local13 | IL |
|---:|---|---|
| 0 (`16D9`) and switch default (any index >= 4 falls through here) | `local12[0]` (`ldloc.s 12; ldc.i4.0; get_Item`), with no guard in this block | `16D9–16E3` |
| 1 (`16E5`) | `local62.AddRange(local12)`; then add a one-element `AddRange` constructed from `MerchantE`; pick `Next(0, local62.Count)` | `16E5–1716` |
| 2 (`1718`) | Add `Saddler_SW` to `local62`; pick `Next(0, local62.Count)` | `1718–173B` |
| 3 (`173D`) | `local40.DefaultEnemy` — this switch arm is unreachable because `166F–167B` already skips index 3 | `173D–1744` |

The chosen descriptor is passed to 318 at `1746–1751` with the current room (`local40`) and stored in local 7. The stream writes are: seek `0x4DC112`, write `bytes[0]` and `bytes[1]`; seek `0x4DC117`, write `0` if the selected `EnemyID` is `0x21–0x40` inclusive else `0x13`; seek `0x4DC11B`, write `bytes[3]`, `bytes[4]`, `bytes[5]`, `bytes[6]`; close (`17EB–17ED`). The subsequent MDT copy is based on returned bytes 0/1 as described above, not on the descriptor's name. The log line is ` Don José was replaced by: {0}. ` (`17F2–17FF`).

### `earlyEnemySpawnsCheckBox`

The checkbox is read at two separate sites in 344.

**Room variance and AEV fix (`03C8–0453`).**

- When checked (`03D3` falls through): `R101.EnemyVarianceLevel` is set to `"Mixed Ganados"` unconditionally (`03D5–03DF`). If `randomizeDoorsCheckBox.Checked` is false (`03EF` not taken) and `isVrGeneration` is false (`03F3` not taken), 344 creates `DataPath + "r101"` and copies `Tools/AEV_Fixes/r101/0000.AEV` to `DataPath + "r101/0000.AEV"` (`03F5–041E`). Any checked door or VR generation skips only that copy (`03EF`/`03F3` branch to `0453`).
- When unchecked (`03C8–03D3` branch to `0425`): 344 reads `enemyVarietyTrackBar.Value`; if `Value >= 5` it sets `R101.EnemyVarianceLevel = "Multiple"` (`0431–044E` branch to `0444`), otherwise it sets `"Mixed Ganados"` (`0433–043D`). No AEV copy happens on this path.
- `0453` continues with other room variance assignments that do not read this checkbox.

**Per-record byte 0 write (`22D0–242F`).** Immediately after the 318 call at `22C9`, if `earlyEnemySpawnsCheckBox.Checked` is false (`22DB` branches to `2431`) this block is skipped and byte 0 of the current record is not touched by 344. If checked, 344 builds a 13-element string collection (`22E0–2408`) with the exact order:

`R101, R208, R20B, R217, R226, R306, R304, R305, R306, R30B, R30C, R30E, R311`

(`R306` appears twice, at positions 6 and 9). It computes `currentRoom.Name.Substring(0, 4)` (`2409–2412`) and calls `Contains` (`2417`). If the prefix is not present, `brfalse.s` at `241C` goes to `2431` and skips the write. If present, it seeks the ESL stream `local15` to the current record offset `local2` (`241E–2428`) and writes byte `1` (`2429–242C`). Only then does the common path at `2431` seek to `local2 + 1` and write the 318 bytes from index 0. Thus the checkbox sets record byte 0 to 1 only for those 13 prefixes and only on rows reached through the main loop; it does not change indices 1–7 beyond the common write. The unchecked path does not explicitly zero byte 0; whether stale bytes exist depends on caller file restoration (`RestoreFiles` in the generate sequence), which is outside this method.

### `safeBingoRoomSpawnsCheckBox` (328, compact note)

`safeBingoRoomSpawnsCheckBox` is not read by 344; its direct consumers are in 328 `MoveAndRemoveEnemies` at `00B5` and `0407` (also called from 344 at `0AD4`, inside the master gate). In 328 the first stream is `EtcPath + "emleon00.esl"` (`0000–0015`); after closing it at `03EB`, 328 reopens `EtcPath + "emleon01.esl"` into the same stream local at `03F0–0405`. When the checkbox is checked (`00BF` falls through), it writes three 10-byte FieldRVA arrays (`00C4–0143`) at `emleon00.esl` offsets `0x34C`, `0x36C`, `0x38C`; after reopening, the second checked branch (`0411` falls through) writes the same three arrays (`0416–0495`) at `emleon01.esl` offsets `0x144C`, `0x156C`, `0x158C`. The arrays are:

| Field token | 10 bytes | File offsets (emleon00 / emleon01) |
|---|---|---|
| `0x04000260` | `9F 08 D8 00 AA F4 00 00 00 00` | `0x34C` / `0x144C` |
| `0x04000255` | `98 08 D9 00 74 F4 00 00 00 00` | `0x36C` / `0x156C` |
| `0x04000257` | `18 08 D9 00 AA F4 00 00 00 10` | `0x38C` / `0x158C` |

Each array is written with its full `ldlen` length (`00E5–00EB`, `0111–0117`, `013D–0143` and `0437–043D`, `0463–0469`, `048F–0495`). When unchecked, `brfalse` at `00BF` goes to `0148` and at `0411` goes to `049A`, skipping those six writes while the rest of 328 continues. The 10-byte payloads sit at offset `0x0C` within 32-byte record positions (`0x340`, `0x360`, `0x380` and `0x1440`, `0x1560`, `0x1580` in the two files). This page records the bytes and offsets only; interpreting them as coordinates or proving relocation safety needs the not-yet-traced geometry/room consumer.

`safeLuisCabinCheckBox` is a separate 335 `EnemyFilterB` condition already documented on the [enemy-controls page](pc-build-b-enemy-controls.md) (R11C branch).

## Unresolved limits

- All findings are instruction-predicted from the pinned Build B executable. No PC Build B seed was run, and no `Seedlogs` capture was compared.
- `requiresExtraByte` and `Byte1A` are stored only in the row-799 constructor in the traced enemy rows; no reader was found in 315/316/317/318/339/344. An exhaustive scan of the other methods for those field tokens was not performed here.
- The mapping of `EmVariant.ByteArray` bytes to GameCube modules, animations or spawn fields is not established. The default/Ground robot/317 output lengths depend on the stored `ByteArray` length; `GetNextEnemyBytes` assumes nonempty `SubTypes` in its default branch and performs no guard.
- The room-argument substitutions in 339 (`R119` passed for the R11E call, `R11E` passed for the R11F second phase) are exact, but no current 317 special-prefix branch matches them. Their effect on future room-name logic is unresolved.
- The snake and Don José writes target PC `Bio4Path` offsets, not G4BE08 disc data. The MDT copy is a fixed PC tool-file copy; its overwrite behavior and runtime effect are not verified. SelectedIndex UI labels were not found in `Localization/en_US.txt`; the index-to-branch mappings above are the evidence, not assumed names.
- The early-spawn record byte at record offset 0 is not proven to mean "spawn immediately" on PC; the unchecked path does not clear it in 344. The `earlyEnemySpawnsCheckBox` direct site at `358:00FF` was not traced here.
- The safe-bingo 10-byte payloads are recorded as raw bytes and fixed offsets; their geometry meaning, day/night placement relationship and actual enemy relocation behavior were not traced. The rest of 328 beyond the two checkbox branches was not expanded here.
- No GameCube/phone runtime behavior is claimed; the PC ESL/record grid and offsets are not a G4BE08 mapping.
