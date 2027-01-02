# Build B merchant/weapon initial-upgrade slice: methods 350 → 349, 352 → 353 and the hidden upgrade-price selector

Evidence: embedded Build B IL, `RE4RND_v2.exe` SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc` (hash verified with `sha256sum`). Saved traces used first: `$HARNESS_SCRATCH/b-merchant-complete.il` (326/327/350/348/351), `b-final-349.il`, `b-final-352.il`, `b-final-353.il`, `b-weapons-347.il`, `b-generate-362.il`, `b-settings-merchant.il`. Additional explicit nonzero-row decodes were run for 369 (`LoadSettings`), 371 (`SaveSettings`), 399–403 (checkbox handlers) and 470 (`InitializeComponent`). The 16 + 6 FieldRVA payloads below were read from the field table and FieldRVA table of the same verified image. All findings are instruction-predicted; no PC application or `bio4.exe` was executed, and the destination meaning of the PC executable offsets is not observed.

This page supersedes the earlier [initial-upgrade page](pc-build-b-initial-upgrades.md) where they disagree: method 349 does not select a per-weapon base offset, and every matched 349 branch writes exactly 8 bytes. It links to [merchant price writers](pc-build-b-merchant-prices.md), [constructor data](pc-build-b-constructor-data.md), [firepower](pc-build-b-firepower.md), [capacity](pc-build-b-capacity.md), [control sites](pc-build-b-control-sites.md), [call sites](pc-build-b-call-sites.md), [settings index](pc-build-b-settings-index.md) and the [port map](pc-build-b-port-map.md).

## Call order and who calls 349/353

`GenerateSeedButtonClick` (362) calls `RandomizeInventory` (352) at IL 024A, stores its local results into `StartingWeapon1`/`StartingWeapon2`, then calls `RandomizeMerchant` (350) at 0265, and `RandomizeWeaponUpgrades` (347) at 026E. Both `StartingWeapon1` and `StartingWeapon2` are fields of class `.Item` and are passed as 350's `arg3`/`arg4`. Thus the static write order is 352/353 → 350 → 347 when each branch is reached.

`SetInitialUpgrade` (349) has exactly six direct call sites, all in 350 (IL 0441, 0478, 05AA, 05EA, 0654, 0694). `SetUpgradesForNgPlusWeapons` (353) has exactly one direct caller: 352 at 01AD. Method 347 has no read of `upgradePriceComboBox` and none of its `CapOffset`/`FpOffset` constants (0x721A60–0x721D62 and 0x7FE534–0x7FE8B4 from [constructor data](pc-build-b-constructor-data.md)) overlaps the 0x811950–0x811CE1 addresses used here.

## Method 349 `SetInitialUpgrade`

Arguments are an `Item` (`arg1`; `.Name` is field token 0x0400033D declared on class `.Item`), the open `FileStream` (`arg2`), an integer PC executable offset (`arg3`), and a `TextWriter` (`arg4`).

1. 0000–0009: `Seek(stream, arg3, SeekOrigin.Begin)`, then pop the returned position. This happens before the name is examined.
2. 000A–0020: read `arg1.Name`; if null jump to the logging block; otherwise switch on `Name.Length - 3` and run case-sensitive `string.op_Equality` checks (00DC–0227).
3. 022C–03F6: the 16 matched branches each do `new byte[8]`, `RuntimeHelpers.InitializeArray(array, token)`, and `stream.Write(array, 0, 8)`. No branch has a different array length or write count.
4. 03FB–0419: write `Initial upgrade for {0} -> bio4.exe offset 0x{1}` through `arg4` and return. A null or unmatched name reaches this log without writing any bytes; a matched name also logs. There is no RNG use, no flush and no close in this method.

The 8-byte payloads are FieldRVA data. The first two bytes are the little-endian `Item` ID (matching the constructor table's weapon IDs):

| Exact `Name` match | IL compare | Write block | FieldRVA token | Field RVA | 8 written bytes | Item ID |
|---|---:|---:|---|---:|---|---:|
| `Handgun` | 00DD | 022C | 0x04000236 (RID 566) | 0x98C30 | `23 00 02 02 02 02 00 00` | 35 |
| `Punisher` | 0131 | 024A | 0x0400024C (RID 588) | 0x98D70 | `21 00 02 02 02 02 00 00` | 33 |
| `Red 9` | 0170 | 0268 | 0x04000274 (RID 628) | 0x99000 | `25 00 02 02 02 02 00 00` | 37 |
| `Blacktail` | 019A | 0286 | 0x0400024A (RID 586) | 0x98D58 | `27 00 02 02 02 02 00 00` | 39 |
| `Broken Butterfly` | 01AF | 02A4 | 0x0400023D (RID 573) | 0x98C78 | `29 00 02 01 01 02 00 00` | 41 |
| `Killer 7` | 0146 | 02C2 | 0x0400022A (RID 554) | 0x98B60 | `2A 00 02 01 01 02 00 00` | 42 |
| `Shotgun` | 00F2 | 02E0 | 0x04000253 (RID 595) | 0x98DE0 | `2C 00 02 01 01 02 00 00` | 44 |
| `Riot gun` | 015B | 02FE | 0x04000265 (RID 613) | 0x98F28 | `94 00 02 01 01 02 00 00` | 148 |
| `Striker` | 0107 | 031C | 0x0400027D (RID 637) | 0x990A8 | `2D 00 02 01 02 02 00 00` | 45 |
| `Rifle` | 0185 | 033A | 0x0400027E (RID 638) | 0x990B0 | `2E 00 02 01 02 02 00 00` | 46 |
| `Semi-auto Rifle` | 01C4 | 0358 | 0x0400025A (RID 602) | 0x98E50 | `2F 00 02 01 02 02 00 00` | 47 |
| `Mine Thrower` | 01D9 | 0376 | 0x0400022E (RID 558) | 0x98B90 | `36 00 02 01 02 02 00 00` | 54 |
| `TMP` | 01EE | 0391 | 0x0400023F (RID 575) | 0x98C90 | `30 00 02 01 01 02 00 00` | 48 |
| `Matilda` | 011C | 03AC | 0x0400025D (RID 605) | 0x98E78 | `03 00 03 01 01 02 00 00` | 3 |
| `Hand Cannon` | 0203 | 03C7 | 0x04000276 (RID 630) | 0x99010 | `37 00 03 01 01 02 00 00` | 55 |
| `Chicago Typewriter` | 0218 | 03E2 | 0x0400024E (RID 590) | 0x98D88 | `34 00 03 01 00 02 00 00` | 52 |

**Name-table boundary:** the shipped `Item` objects are built in `MainForm` `.cctor` (772). Their names match 14 of the 16 comparisons, but two differ case-sensitively:

- 349 compares `Riot gun`; the only shipped `RiotGunI` Item is named `Riot Gun` (772:013C), and no other decoded method loads the string `Riot gun`. Unless an Item's `Name` is changed outside the traced static constructors, 349 cannot select this branch for that Item.
- 349 compares `Hand Cannon`; `HandCannonI` is named `Handcannon (Balanced)` (772:01FB). The string `Hand Cannon` is a `Weapon` descriptor name (774:02AE), not an `Item` name; no other `Item` construction with that string was found (the 46 `Item` constructor calls are all in 772 `.cctor`).

Both mismatches still execute the 349 `Seek` and logging line, but write no bytes. This is a static name-match prediction, not a PC runtime observation. Also note the reverse distinction: `Semi-auto Rifle` matches the `Item` name (772:0175), while 347's capacity-name tests use the `Weapon` name `S.A. Rifle` (774:01D0; 347:038E/058E).

## Method 353 `SetUpgradesForNgPlusWeapons`

352 opens `Bio4Path` at 0000 and keeps the stream open until 0914. Only when `randomizeInventoryCheckBox.Checked` is true does it reach 01AD. Before that call it builds a list (local 4) of `AllWeapons[i]` for every checked entry in `weaponPoolCheckedListBox` (013F–016C), then tests whether that list contains `MatildaI`, `HandCannonI`, or `ChicagoTWI`. If any one of the three is present, it calls 353 once at 01AD; otherwise the six writes are skipped. The condition tests the allowed weapon pool, not the two rolled starting-weapon slots. When the call is taken, all six writes occur regardless of which of the three items triggered it.

353 performs only Seek/InitializeArray/Write pairs on the already-open stream; it has no RNG use, no log and no close. Its six exact 8-byte writes, in IL order, are:

| Order | Executable offset | FieldRVA token (RID) | Field RVA | 8 written bytes | First two bytes (Item) |
|---:|---:|---|---:|---|---|
| 1 | 0x8119E0 | 0x04000241 (577) | 0x98CB0 | `34 00 04 01 01 04 00 00` | Chicago Typewriter (52) |
| 2 | 0x811A10 | 0x0400026C (620) | 0x98F80 | `03 00 04 01 02 04 00 00` | Matilda (3) |
| 3 | 0x811A18 | 0x0400026E (622) | 0x98F98 | `37 00 04 01 02 04 00 00` | Hand Cannon (55) |
| 4 | 0x811B98 | 0x04000247 (583) | 0x98D18 | `34 00 06 01 01 06 00 00` | Chicago Typewriter (52) |
| 5 | 0x811BA0 | 0x04000238 (568) | 0x98C50 | `03 00 06 01 03 07 00 00` | Matilda (3) |
| 6 | 0x811BB0 | 0x04000233 (563) | 0x98C10 | `37 00 07 01 03 06 00 00` | Hand Cannon (55) |

The two sets for each weapon use distinct addresses; none of the six addresses overlaps 350's or 347's addresses.

## Method 350: fixed writes, stock gates and SetInitialUpgrade calls

350 opens `Bio4Path` at 0000–000B and closes it at 0C80 on the normal path. Before testing `randomizeMerchantStockCheckBox` it writes three fixed byte arrays (0122–0195); these happen even when stock randomization is off:

| Executable offset | IL range | Exact bytes written |
|---:|---|---|
| 0x811CC0 | 0122–0149 | `FF FF 00 00 00 00 00 00` |
| 0x811CE1 | 014E–0169 | `00 01` |
| 0x811960 | 016E–0195 | `FF FF 00 00 00 00 00 00` |

The 0x811CC0/0x811CE1 addresses are in the same executable data region as the shop records initialized by 765 `.cctor`: A_R104 offset 0x811C98 with 5 slots and B_R102 offset 0x811CC8 with 6 slots (so 0x811CC0 = A_R104 + 0x28 and 0x811CE1 = B_R102 + 0x19). They are recorded here as raw executable writes; their game meaning is not established by the randomizer IL.

At 019B (`randomizeMerchantStockCheckBox`), a false checkbox branches to 07CC, skipping the entire stock-record loop and all six 349 calls. It does not skip the fixed writes above or the independent price section at 07D2 onward; the stream is still closed at 0C80.

When stock randomization is on, 350 iterates the shop records in the order A_R104, B_R102, C, D, E, F_R112, G, H, I, J, K_R200, L, M_R20F, N, O, P_R301, Q. A_R104/B_R102 take special first-slot branches; their later slots follow the slot loop (slot index starts at 1). Other rooms use the generic first-slot gate at 049F (`Next(0, 15 - 4*s)` accepts 0 or 1) and, at slot index 1 only, the gate at 06C1 (`Next(0, 5 - s)` accepts 0 or 1). Both gate draws occur before the pool-count check; success draws a uniform pool index and removes that item, while failure or an empty pool calls `GetNextGrenadeOrHealingItem`. Generic shelf selections do not call 349.

The only 349 calls in 350 are:

| Room | Slot | Item passed | 349 call IL | Offset arg | Gate / condition |
|---|---|---:|---:|---:|---|
| A_R104 | 0 (first) | `arg3` (`StartingWeapon1`, Item) | 0441 | 0x811950 | bypasses generic first-slot gate; no RNG; adds/removes item in caller list |
| B_R102 | 0 (first) | `arg3` (`StartingWeapon1`, Item) | 0478 | 0x811968 | same bypass; no RNG |
| A_R104 | 1 | `arg4` (`StartingWeapon2`, Item) | 05AA | 0x811958 | no RNG |
| B_R102 | 1 | `arg4` (`StartingWeapon2`, Item) | 0654 | 0x811970 | no RNG |
| A_R104 | 2 | `ShotgunI` Item | 05EA | 0x811980 | only when `randomizeItemsCheckBox.Checked == false` |
| B_R102 | 2 | `ShotgunI` Item | 0694 | 0x811980 | only when `randomizeItemsCheckBox.Checked == false` |

With `randomizeItemsCheckBox.Checked == true`, both slot-2 special branches skip the Shotgun and `SetInitialUpgrade` and call `GetNextGrenadeOrHealingItem` instead (helper calls at 05FA and 06A4; branches span 05F4–0601 and 069E–06AB). Other slots on A_R104/B_R102 call the same helper and do not call 349. All six 349 calls pass the open stream and the log writer; 349 does not consume RNG, so these calls add no draws. A_R104 is processed before B_R102, so 0x811980 can be written twice with the same Shotgun payload when both slot-2 branches are active.

For each written slot, 350 writes one byte ItemID at `record.Offset + 8*slot` (slot stride 8), adds the item name to the caller's list if absent, then sorts the names at 076B for logging only. Sorting does not change the slot order on the shelf.

## Price-selector audit connected to 350

The four price selectors use the following exact controls; formulas below are repeated from the saved 350 trace for comparison with [merchant price writers](pc-build-b-merchant-prices.md). `Next` excludes its upper bound.

| Selector (field) | Initialized items | Default index / saved profiles | Read in 350? |
|---|---|---|---:|
| `weaponPriceComboBox` | `1000-40000`, `1000-75000`, `1000-160000` | 1; Default/Normal/Hard = 1/1/2 | Yes: 0924 (ordinary+equipment), 09D4 (Chicago), 0AF3 (supplies) |
| `herbGrenadePriceComboBox` | `100-8000`, `100-15000`, `100-50000` | 1; 1/1/1 | No. Only 361:003D default, 400:0001 enable toggle and 470 UI initialization (plus generic LoadSettings/SaveSettings) |
| `attacheCasePriceComboBox` | `1000-40000`, `1000-80000`, `1000-160000` | 1; 1/1/2 | Yes: 0C05 |
| `upgradePriceComboBox` | `Default`, `Random, low (1k-20k)`, `Random, medium (5k-40k)`, `Random, high (10k-80k)`, `Fixed (25k)`, `Fixed (50k)` | 0; 0/0/0 | No (see next section) |

350's price gates and bounds (all inside the final section after the stock loop):

- `randomWeaponPriceCheckBox` at 07D3: false branches to 0A99, skipping both the ordinary/equipment pass and the Chicago Typewriter writes. Otherwise the ordinary pass writes 2 bytes per item with `10 * Next(10, U)` at `item.PriceOffset`; `weaponPriceComboBox` index 0 → U=360, index 2 → U=1550, otherwise U=680. Chicago writes 4 bytes at 0x312F38 with `P = Next(1000, U)`, U = 40000/160000/70000 by the same index rule, then writes `P / 2` at 0x31438C without another draw.
- `randomHerbGrenadeCheckBox` at 0A9A: independent of the weapon checkbox. It writes 2 bytes at `PriceOffset` with `10 * Next(1, U)` using **`weaponPriceComboBox` at 0AF3**, not `herbGrenadePriceComboBox`: index 0 → U=80, index 2 → U=500, otherwise U=150.
- `randomAttacheCasePriceCheckBox` at 0BA3: writes 2 bytes per case at `PriceOffset` with `10 * Next(10, 400 * (attacheCasePriceComboBox.SelectedIndex + 1))`.

## `upgradePriceComboBox` is UI-only in the traced generator

All 873 decoded method bodies were scanned for field token 0x040000D3. There are exactly 15 direct references:

- 361 `SetDefaultValues` 0x61: sets `SelectedIndex = 0`.
- 470 `InitializeComponent`: 14 references at 03EF (new field assignment), 4C79 (Controls.Add), 524C/5258/5264/5270/528D/5299/52DF/52F9/530D/531D/5334/5341 (property setup and item list). No read of `SelectedIndex`.

The control is also initialized as `Enabled = false` (470:5258–5263) and `Visible = false` (470:5341–534C); its adjacent label `label25` (`- Prices for weapon upgrades are:`) is likewise `Visible = false` (470:53D9–53E4). Its Items collection is populated at 5299–52D9 with the six strings listed above. The only `ldstr` occurrence of `upgradePriceComboBox` is the UI control name at 470:5312; no generator method contains that string or the field token.

Profile persistence does not change this into a generation input:

- `LoadSettings` (369) parses profile lines into a dictionary, iterates its key/value pairs, looks up controls by name with `Controls.Find(key, true)` (014F–0158), and for a `ComboBox` assigns `SelectedIndex = int.Parse(value)` (01BE–01D9). It has no direct field reference to `upgradePriceComboBox`; any ComboBox with that name is handled generically. Malformed/out-of-range values are caught and reported as skipped components.
- `SaveSettings` (371) walks tab pages and their controls, and for a `ComboBox` writes `name=SelectedIndex` (01E4–0229); it likewise works by control name, not a direct field reference.
- All three shipped profiles store `upgradePriceComboBox=0`, matching `SetDefaultValues`.

**Conclusion for this Build B path:** `upgradePriceComboBox` is a hidden, disabled selector whose saved value can round-trip through the generic profile loader/saver, but no traced generation method reads it. The labels describe intended upgrade-price ranges, but no decoded body reads this selector or its name string; in particular, do not infer a generation-time range algorithm from the saved index or from CE4 behavior. This is static instruction evidence; runtime UI reflection outside the decoded metadata was not executed.

## CE4 fork boundary

CE4 is a separate implementation, not a port of these PC executable writes:

- CE4's launcher exposes its own `Upgrade prices:` choices in `RandomizerUi.java` (lines 853–863: `Random 1,000-20,000`, `Random 5,000-40,000`, `Random 10,000-80,000`, `Fixed 25,000`, `Fixed 50,000`; there is no `Default` entry) and emits `merchant_upgrade_price_mode` / `merchant_price_upgrades` in `MerchantShuffle.java` (lines 191, 198). `randomizer_config.cpp` applies its own category-3 scaling (toggle at line 211, mode lookup at 220, fixed modes 3/4 at 234–235). Those are CE4 sidecar/native behaviors, not evidence about PC method 349 or `upgradePriceComboBox`.
- CE4 stock handling is `MerchantShuffle` category permutation/one-new-stock selection with the vest sentinel and used-ID set, not PC's named A_R104/B_R102 slots and fixed executable offsets. Do not apply the PC offsets/payloads above to the US GameCube disc or to CE4's sidecar.
- CE4 weapon progression is implemented in `WeaponStatsShuffle.java` and `randomizer_weapons.cpp` with its own seeded curves (power cap 99.9, ordinary capacity cap 250, and the explicit progression-v2 Striker/Matilda-style exclusive capacity path up to 999 at `randomizer_weapons.cpp:154–162,219–225`). That 999-path is a CE4 fork feature, not PC method 347 parity; PC 347 writes to descriptor `CapOffset`/`FpOffset` addresses and has no 349/353 initial-upgrade array writes.

## Predicted checks and remaining unknowns

These are static vectors for a future PC test or a port regression; none is an observed PC seed:

1. `SetInitialUpgrade(Item{Name="Handgun"}, stream, 0x811950, log)` seeks 0x811950 and writes exactly `23 00 02 02 02 02 00 00`, then logs; `Name="Unknown"` writes nothing and still logs; the RNG is untouched.
2. An `Item` named `Riot Gun` or `Handcannon (Balanced)` does not match the `Riot gun` / `Hand Cannon` string comparisons; it logs and writes no bytes.
3. With `randomizeMerchantStockCheckBox` off, 350 still writes the 18 fixed bytes at 0x811CC0/0x811CE1/0x811960, makes no 349 calls and skips all shelf writes, but still reaches the price section and closes the stream.
4. With stock and item randomization on, B_R102's first slot passes `StartingWeapon1` with offset 0x811968, its slot 1 passes `StartingWeapon2` with 0x811970, and its slot 2 uses the helper instead of `ShotgunI`/0x811980; A_R104 uses 0x811950/0x811958/0x811980 respectively.
5. With `randomizeInventoryCheckBox` on and any of `MatildaI`/`HandCannonI`/`ChicagoTWI` checked in the weapon pool, 352:01AD writes the six 353 arrays in the order listed; with none of the three checked, it writes none.
6. Changing a profile's `upgradePriceComboBox` from 0 to another value changes only the loaded ComboBox state; no 347/349/350/352/353 instruction consumes it.

The [door and merchant reference](pc-build-b-complete-doors-merchant.md) §8.5 now traces the helper's static RNG and list behavior. Still unverified without a PC `bio4.exe` run: the meaning and game effect of the executable addresses (0x811950–0x811CE1, 0x312F38, 0x31438C), whether any runtime path changes an `Item.Name` before 349, and whether a full PC generation run shows the `Riot gun`/`Hand Cannon` name mismatches expected from the static strings.
