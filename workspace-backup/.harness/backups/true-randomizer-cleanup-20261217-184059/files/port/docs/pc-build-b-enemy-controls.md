# Build B enemy settings: which enemy actually receives each control?

Reproduce with MethodDef 341 (SetMaxEnemyAmount), 342 (SetEnemyChances) and 343 (room eligibility) using the workspace Build B reader. Each row is a direct field write to an enemy descriptor; offsets are hex IL within the corresponding method. A dash means no assignment in that setter, not zero or unlimited. This table is not a spawn frequency table. Eligibility, room-specific guards, available rows and model limits determine whether a descriptor can be used.

| PC descriptor | MaxAmount source @ IL | EnemyChance source @ IL |
|---|---|---|
| `Wolf` | `dogAmountNumericUpDown @0000` | `dogSpawnChanceTrackBar @0000` |
| `Armadura` | `armaduraAmountNumericUpDown @001a` | `armaduraChanceTrackBar @0015` |
| `Regenerator` | `regeneratorAmountNumericUpDown @0034` | `regeneratorChanceTrackBar @002a` |
| `IronMaiden` | `ironMaidenAmountNumericUpDown @004e` | `ironMaidenSpawnChanceTrackBar @003f` |
| `Gigante` | `giganteAmountNumericUpDown @0068` | `giganteSpawnChanceTrackBar @0054` |
| `Verdugo` | `verdugoAmountNumericUpDown @0082` | `verdugoSpawnChanceTrackBar @0069` |
| `KrauserMutated` | `mutatedKrauserAmountNumericUpDown @009c` | `mutatedKrauserSpawnChanceTrackBar @007e` |
| `NovistadorA` | `saddlerAmountNumericUpDown @00b6` | `saddlerSpawnChanceTrackBar @0093` |
| `NovistadorB` | `saddlerAmountNumericUpDown @00d0` | `saddlerSpawnChanceTrackBar @00a8` |
| `Cow` | `cowAmountNumericUpDown @00ea` | `cowSpawnChanceTrackBar @00bd` |
| `Crow` | `crowChickenAmountNumericUpDown @0104` | `crowChickenSpawnChanceTrackBar @00d2` |
| `Chicken` | `crowChickenAmountNumericUpDown @011e` | `crowChickenSpawnChanceTrackBar @00e7` |
| `GroundRobot` | `groundRobotAmountNumericUpDown @0138` | `groundRobotSpawnChanceTrackBar @00fc` |
| `GroundPlaga` | `spiderPlagaAmountNumericUpDown @0152` | `spiderPlagaSpawnChanceTrackBar @0111` |
| `BearTrap` | `bearTrapAmountNumericUpDown @016c` | `bearTrapSpawnChanceTrackBar @0126` |
| `WireTrap` | `wireTrapAmountNumericUpDown @0186` | `wireTrapSpawnChanceTrackBar @013b` |
| `Drone` | `droneAmountNumericUpDown @01a0` | `droneSpawnChanceTrackBar @0150` |
| `Mendez1` | `mendezAmountNumericUpDown @01ba` | `mendezSpawnChanceTrackBar @0165` |
| `U3` | `npcSalazarAmountNumericUpDown @01d4` | `npcSalazarSpawnChanceTrackBar @018f` |
| `NPCSalazar` | `npcSalazarAmountNumericUpDown @01ee` | `npcSalazarSpawnChanceTrackBar @017a` |
| `KrauserKnife` | `knifeKrauserAmountNumericUpDown @0208` | `knifeKrauserSpawnChanceTrackBar @01a4` |
| `Saddler_SW` | `—` | `saddlerSpawnChanceTrackBar @01b9` |

Porting consequence: UI labels are insufficient. The Saddler controls also feed Novistador descriptors; the NPC Salazar chance feeds U3. The distinct enable checks can still rule an enemy out. Row 343 compares the assigned chance against a roll bounded by the **maximum** of the dog chance slider; category weights from another version or CE4 are not interchangeable with this predicate. Test descriptor assignments before testing final spawns.

## What happens when the safe Ganado pool is empty

Build B has two different fallbacks. Row 332 checks the **parameterless** selected-Ganado getter first. If any are selected, it delegates to row 334, which builds its list using the **parameterized** getter. When any selected non-Ganados exist, row 334 removes `IslandGanado1D` and `IslandGanado20` before rolling. A nonempty remaining list uses one `Next(0,count)` to choose a descriptor. An empty list instead returns the entry’s `DefaultEnemy`. If the default fails the Ganado name test it first assigns `DefaultEnemy.MaxAmount = 255`; it is not choosing an arbitrary villager. The assignment is to the descriptor, not a new local cap. If the initial parameterless getter is empty, row 332 takes a different path through filtered non-Ganados; if that list is empty it returns `NoEnemy`. Thus “no eligible replacements” does not have a universal result.

The exact Ganado name test in row 333 requires length 11 and compares the first eight characters with `Villager`, `Cultists`, or `Military`. GameCube enemy IDs are not inputs to this predicate. Regression pair: exhaust the parameterized pool with a non-Ganado default after entering 334; expect the default with cap 255 and no candidate roll. Exhaust the non-Ganado-only path in 332; expect `NoEnemy`. These are helper-level predictions, not evidence that an arbitrary room can reach both states.

## Non-Ganado threshold and boss candidates

The predicate used by row 332 on selected non-Ganados is MethodDef 827: `MaxAmount > 6`, not `>= 6`, and not the chance slider. With all other inputs unchanged, cap 6 fails this filter; cap 7 passes. Passing does not force selection by the caller.

`GetSafeBosses` (336) constructs the following list in order, with no RNG call or checkbox read in the method itself: `Villager12`, `Villager16`, `Zealot1C`, `IslandGanado1D`, `IslandGanado1E`, `IslandGanado1F`, `IslandGanado20`, `Villager44`, `Wolf`, `Armadura`, `Regenerator`, `IronMaiden`, `Gigante`, `Verdugo`, `KrauserMutated`, `Chicken`. Chicken really is the final entry. This list is an input to filtering, not a promise that any of these descriptors can replace every boss. Inspect `BossFilter` (337) and `RandomizeBosses` (339) before treating it as a per-room allowlist.

## BossFilter: eight room prefixes

MethodDef 337 uses the first four characters of the room name. It copies the incoming candidates for iteration, then removes rejected descriptors from the caller’s list. A listed descriptor is **not injected** just because a branch permits it.

| Prefix | IL target | Filter on incoming candidates |
|---|---|---|
| R119 | `0122` | Keep selected Ganados, KrauserMutated, Regenerator and IronMaiden. |
| R11E | `01C8` | Keep selected Ganados, KrauserMutated and Saddler_SW. |
| R216 | `0259` | Intersect with GetSafeBosses, then explicitly remove Cow, Chicken and Crow. Chicken would otherwise survive. |
| R309, R11F, R221, R218 | `02C6` | Intersect with GetSafeBosses; unlike R216 there is no subsequent chicken removal. |
| R224 | `030D` | Keep only Zealot1C, IslandGanado20, U3, KrauserKnife and KrauserMutated. |

At R224 only, an empty filtered result calls `GetSafeSelectedGanado` and adds its return value (0389–039C). The common tail at 03A1–03B5 adds the room’s `DefaultEnemy` if the list is still empty. Other room prefixes have no room-specific pruning in this method. For example, starting with Chicken alone, R216 falls back to its default; R218 retains Chicken. With no candidates, R224 takes the safe-Ganado path before the common default. These predictions cover the filter, not the downstream boss actually spawned.

## Actual boss swaps: R224 bypasses its own filter

MethodDef 339 is a separate consumer, not a clone of 337. In instruction order it prints the R119, R11E, R11F, R221 and R224 encounter labels. Direct calls to `BossFilter` occur for the **first four** at 0042, 00B4, 0126 and 0247, each followed by `Next(0,count)` and list indexing. In the R11F two-phase encounter, before drawing the second descriptor, the code removes the first selection only when more than one candidate remains (017F–019D). With one candidate the same descriptor can be selected again; this is not a universal no-repeat policy.

For the R224 lava-room swap, 02BA–031D explicitly clears the working list, appends `GetSelectedGanados`, adds mutated Krauser and knife Krauser separately if their own switches are enabled, and **adds Gigante if the resulting list is empty**. It still calls `Next(0,count)` for a singleton. It then calls `GetNextEnemyBytes` with the R224 descriptor and writes seven bytes, not a whole ESL entry. Thus R224 with all Ganados and both Krausers disabled falls back to Gigante in this writer, *not* the safe-Ganado fallback from the R224 branch of method 337. Port tests should exercise both entry points independently. These predictions are static; they do not establish whether GameCube can load the selected module or complete the encounter.

## Multi-enemy pool conflict: Méndez and regenerators

At the tail of `EnemyFilterB` (335:09F4–0A61), if the current pool contains Mendez1 **and** at least one of Regenerator and IronMaiden, and its count is **greater than three**, draw `Next(0,2)`. Zero removes Regenerator and IronMaiden; one removes Mendez1. Removing a missing family member is harmless. With exactly three candidates this block does not draw or remove either side. Example: `[Mendez1, Regenerator, IronMaiden, Wolf]` leaves `[Mendez1, Wolf]` on zero or `[Regenerator, IronMaiden, Wolf]` on one. With the same first three and no Wolf, it leaves all three intact. This is a late pool-size guard, not a global prohibition on these enemies sharing a room. Earlier room-specific branches can change which candidates reach this point.

## EnemyFilterB room-branch index

Row 335 is a different consumer from the boss filter. The following exact string comparisons and true-branch offsets are from IL 0257–049A. Rooms on the same line jump to the same entry block; they need not have identical final results, since later code consults the candidate pool and RNG. Use this index to trace a named room rather than borrowing the boss-filter allowlist. This table excludes the earlier string-array initializer and does not claim all earlier predicates are satisfied.

| PC room prefix tested | True branch IL |
|---|---|
| R100 | `0499` |
| R320 | `09B6` |
| R330 | `0982` |
| R11C | `052D` |
| R31C | `0959` |
| R101 | `05B0` |
| R111, R103, R113, R203, R213, R105, R205, R106, R109, R229, R21D, R30A | `0682` |
| R211 | `0835` |
| R223, R104 | `070C` |
| R216 | `088F` |
| R306 | `092E` |
| R209 | `07BD` |
| R30D, R107 | `06FA` |
| R20D | `0813` |
| R202 | `0784` |
| R218 | `08D7` |
| R31B | `093D` |

## Regenerator-family pruning before the final conflict roll

At 335:09B6–09F3, first check the four-character room prefix against this 20-entry list: R100, R101, R104, R107, R109, R111, R11C, R208, R20C, R216, R218, R21A, R226, R306, R308, R30C, R30E, R327, R330, R332. Membership skips this particular removal. Outside the list, if `GetAllSelectedNonGanados` returns **more than three** descriptors, remove Regenerator and IronMaiden from the working list. Otherwise leave it unchanged here. The count is taken from the broader selection, not from the already-filtered working list. There is no RNG call in this block. It runs before the Méndez conflict test at 09F4, which tests the size of the *current* pool and may draw.

Example: outside the list, four selected non-Ganados can cause a two-entry working pool containing Regenerator and Wolf to lose Regenerator. In a listed room the same selection skips this removal, but the earlier room rules still apply. This is an exemption from a filter, **not** a 20-room spawn allowlist.

## EnemyFilterB: actions taken by each room branch

Read these operations in order, then apply the shared tail at 09B6. `SafeGanado` means method 334, not a fixed villager. All descriptor removals are list `Remove` calls (one matching entry per call). The pool is an ordered list; duplicate entries are not a typo.

| Rooms | Entry IL | What happens before the shared tail |
|---|---|---|
| R100 | `0499` | Draw Next(0,50). On 1–49 remove KrauserKnife, KrauserMutated and Gigante; on zero skip those three removals. Always remove Verdugo, Mendez1 and Saddler_SW. This is a 49/50 removal gate, not a 1/50 spawn chance. |
| R320 | `09B6` | No room-specific mutation here; enter the common tail. |
| R330 | `0982` | Remove KrauserKnife, KrauserMutated, Verdugo and Saddler_SW. |
| R11C | `052D` | Only when Safe Luis Cabin is on: if the first candidate name is exactly `Villager 16`, replace slot 0 with SafeGanado. Remove Gigante, Regenerator and IronMaiden. If exactly one entry remains, append that same entry a second time. |
| R31C | `0959` | Remove KrauserKnife, KrauserMutated and U3. |
| R101 | `05B0` | If more than two Ganados are selected and the first candidate name is `Military 1D`, replace slot 0 with SafeGanado. Remove KrauserKnife, KrauserMutated, Verdugo, Gigante, Mendez1, Regenerator, IronMaiden and GroundPlaga. |
| R111, R103, R113, R203, R213, R105, R205, R106, R109, R229, R21D, R30A | `0682` | If more than two Ganados are selected and room variance is exactly `Multiple`, replace slot 0 with SafeGanado. Remove NovistadorA, NovistadorB, GroundPlaga, U3 and Mendez1. |
| R211 | `0835` | When the working pool count exceeds one and variance is `Multiple`, assign SafeGanado to slot 0. Remove NovistadorA, NovistadorB and GroundPlaga. |
| R223, R104 | `070C` | Same slot-0 condition as 0682. Remove NovistadorA, NovistadorB, GroundPlaga, U3 and **Verdugo** (not Mendez1). |
| R216 | `088F` | Intersect with GetSafeBosses. Does not explicitly remove Chicken here, unlike R216 in method 337. |
| R306 | `092E` | Remove NPCSalazar. |
| R209 | `07BD` | When enemy variety exceeds two, remove Mendez1, Verdugo and Wolf. Regardless of the slider, if exactly one entry remains, append it again. |
| R30D, R107 | `06FA` | Remove Gigante. |
| R20D | `0813` | If door randomization is OFF, assign Zealot19 to slot 0. ON skips the assignment. This reads the door checkbox, not seed reachability. |
| R202 | `0784` | When the working count is below two and room variance is `Multiple`, assign SafeGanado to slot 0. This uses an indexed setter, not Add; it does not repair an empty list. |
| R218 | `08D7` | Intersect with GetSafeBosses, then remove Chicken. Do not substitute R218’s method-337 behavior. |
| R31B | `093D` | Remove Verdugo and U3. |

**Regression predictions:** with chicken as the only candidate, 335 retains it in R216 and removes it in R218; 337 has the opposite chicken-specific restriction and its own fallback. With `[Wolf]` at R209 and variety two, the singleton becomes `[Wolf,Wolf]`; with variety three Wolf is removed and no duplicate is appended. Row 335 has no universal empty-list repair before returning. Whether callers can supply an initially empty list to indexed branches or subsequently refill it must be tested separately.

## How the main placement loop consumes the pool

MethodDef 344:11DF–121D takes the selected non-Ganados, walks a copy and removes each candidate failing method 343. The variety calculation follows this thinning; it does not roll every category afresh for every ESL write. At 156A it passes the working list by reference to `EnemyFilterB`. The VR/alternate flag branch at 156F may then filter unsafe descriptors; the room filter is not necessarily the last constraint.

At the draw path starting 2211, draw a uniform index, **then redraw once if it is positive**. The replacement index stands even if positive. For N>0 this particular path produces index zero with probability (2N−1)/N² and each other index with probability (N−1)/N². For N=3 that is 5/9, 2/9, 2/9, not a uniform 1/3 each. Other branches jump straight to 2236 (including a forced zero); these probabilities are conditional on entering 2211, not campaign spawn rates.

At 2236–22C9 an empty pool uses the room’s DefaultEnemy; otherwise the chosen descriptor’s TimesUsed is incremented. If TimesUsed reaches or exceeds MaxAmount and local flag 14 is clear, remove the chosen **index**. In a `Multiple` room, if that leaves exactly one entry, append the same remaining descriptor again. The current row still calls GetNextEnemyBytes on the selection saved *before* removal. Thus a cap is not a reason to reroll this row. Protected/script-owned writes elsewhere in the method must be examined separately. See [constructor data](pc-build-b-constructor-data.md) for the defaults, variance labels and descriptor bindings.

## Order of the non-Ganado-only fallback

The generic call at MethodDef 332:005A resolves to `First`, not a random picker. After `Where(candidate.MaxAmount > 6)` and `ToList`, a nonempty filtered list returns its **first** descriptor with no extra selection draw here. With otherwise eligible `[A(cap 6), B(cap 7), C(cap 10)]` this returns B, not the highest cap and not a uniform choice of B or C. This finding applies only to the non-Ganado-only path in 332; 334 explicitly calls `Next`. Evidence: MethodSpec rows 0x66=Where, 0x67=ToList, 0x68=First, predicate 827.

## Variant choice and RNG order in GetNextEnemyBytes

Method 318 begins with the enemy ID. Special names dispatch before the numeric family test. `Merchant (enemy)` picks a subtype first and then picks one of MerchantAxe, MerchantDynamite and MerchantTorch. `Gondola Mix` reverses that order: first pick a variation from `[Shield, Shield, Dynamite, Dynamite, Axe, Crossbow, RL, ShieldCrossbow]`, then pick a subtype. The two repeated entries give Shield and Dynamite 2/8 each and the other four 1/8 each. Both cases append the variation bytes after the subtype. Two uniform draws in the opposite order do not reproduce a fixed seed. The `Ground robot` branch instead appends its default variation directly. `Custom Enemy` returns a zero-initialized seven-byte array with the ID and the **first** subtype in positions zero and one; it does not select a random subtype here. For other names, IDs 0x11–0x20 and 0x40–0x45 inclusive are delegated to `GetNextGanadoVariation`. Do not confuse this numeric dispatch with the separate length-and-prefix test in method 333. Source: 318:0000–01D5.

## GetNextGanadoVariation (317): ratio sliders and name-specific pools

MethodDef 317 is `byte[] GetNextGanadoVariation(Random, Enemy, EnemyRoom)` (instance method). Its only direct caller is 318 at `01D0`; `01A4–01D5` routes `EnemyID` 17–32 (`0x11–0x20`) and 64–69 (`0x40–0x45`) to 317 and returns its array directly. Argument 1 is the `Random`, argument 2 the `Enemy` (`EnemyID`, `Name`, `SubTypes`, `DefaultVariation`), argument 3 the `EnemyRoom` (only `Name` is read, at `0D3A–0D47`). Method 317 reads no master enable checkbox; callers decide whether it runs. Everything below is instruction-derived; no PC seed run is claimed.

### Pools built from `EmVariant` statics (0000–02E7)

`EmVariant` has `Name`, `ByteArray` (`List<byte>`), and on its second constructor `requiresExtraByte`/`Byte1A` (constructor 799). Its `.cctor` (800, IL `0000–0EB5`) creates 63 static instances. 317 builds these working lists (locals are reused later):

| Local | Exact elements in order | Built at |
|---|---|---|
| `local0` = `local3` | 21: `Cosmetic1, Cosmetic2, Cosmetic3, Cosmetic1, Cosmetic2, Cosmetic3, Knife1, Cosmetic4, Cosmetic5, Cosmetic7, Cosmetic8, Cosmetic9, Cosmetic10, Cosmetic11, Cosmetic4, Cosmetic5, Cosmetic7, Cosmetic8, Cosmetic9, Cosmetic10, Cosmetic11`. `local3` is an alias of `local0` (`00C5–00C6`) and appends to it. | `0000–0047`, `00C5–0167` |
| `local1` | 4: `TorchBlowMace1, TorchBlowMace2, TorchHit1, TorchHit2`. | `0048–0079` |
| `local2` | 15: `Knife1, Knife2` + `local0` before the alias mutation (6 entries) + `local1` (4) + `Cosmetic6V, DynamiteFollow1, DynamiteThrow2`. | `007A–00C4` |
| `local4` | 27: `Crossbow1, Crossbow2` + final `local0` (21) + `local1` (4). | `016C–0195` |
| `local5` | 1: `Garrador` when `GlobalLuck == 0`, otherwise `ArmoredGarrador` (`01BD–01D0`). | `0197–01D1` |
| `local6` | 28: final `local0` (21) + `local1` (4) + `Cosmetic12M, Cosmetic13M, Cosmetic14M`. | `01D3–0297` |
| `local7` | 2: `JJNormal, JJPlaga`. | `0299–02B4` |
| `local8` | 4: `SuperSalvador, SuperSalvadorPlaga, SuperSalvadorMace, SuperSalvadorPlagaMace`. | `02B6–02E7` |

`local10` starts as `[entry.EnemyID]` (`02E9–02FA`); `local11` starts empty (`02FC–0301`); `local24 = entry.Name` (`0309–030F`). The relevant static `ByteArray` values from the 800 `.cctor` (hex; 5 bytes for cosmetic/attack variants, 6 bytes for enemy variants):

| EmVariant | ByteArray | EmVariant | ByteArray |
|---|---|---|---|
| `Cosmetic1` | `00 00 00 04 00` | `Garrador` | `0a 00 00 00 00 00` |
| `Cosmetic2` | `00 00 00 08 00` | `ArmoredGarrador` | `0d 00 00 00 00 00` |
| `Cosmetic3` | `00 00 00 20 00` | `JJNormal` | `02 00 00 00 00 00` |
| `Cosmetic4` | `00 02 00 04 00` | `JJPlaga` | `02 30 00 00 00 00` |
| `Cosmetic5` | `00 02 00 80 00` | `SuperSalvador` | `16 00 00 00 00 00` |
| `Cosmetic6V` | `00 00 02 00 00` | `SuperSalvadorPlaga` | `16 30 00 00 00 00` |
| `Cosmetic7` | `00 00 10 00 00` | `SuperSalvadorMace` | `16 00 08 0c 00 00` |
| `Cosmetic8` | `00 02 40 00 00` | `SuperSalvadorPlagaMace` | `16 30 08 0c 00 00` |
| `Cosmetic9` | `00 00 10 00 00` | `Knife1` | `00 00 60 20 01` |
| `Cosmetic10` | `00 00 10 04 00` | `Knife2` | `00 00 77 04 01` |
| `Cosmetic11` | `00 02 00 00 00` | `Crossbow1` | `00 02 80 04 01` |
| `Cosmetic12M` | `00 00 01 00 00` | `Crossbow2` | `00 02 80 08 01` |
| `Cosmetic13M` | `00 00 01 04 00` | `TorchBlowMace1` | `00 00 08 08 01` |
| `Cosmetic14M` | `00 00 01 80 00` | `TorchBlowMace2` | `00 00 08 20 01` |
| `DynamiteFollow1` | `22 00 00 02 01` | `TorchHit1` | `00 00 18 08 01` |
| `DynamiteThrow2` | `24 00 01 27 01` | `TorchHit2` | `00 00 18 20 01` |

The FieldRVA byte tables used for byte substitution (selected from the embedded image):

| Field token | Bytes | Used at |
|---|---|---|
| `0x04000261` | `00 01 08 09 20 21 40 41 80 81` (10) | Villager fallback, index 4 (`0669–0677`) |
| `0x0400026F` | `00 00 00 00 04 05 09 20 40 21` (10) | `07FD`, when `Name == "Cultists 1A"` (`0852–085C`) |
| `0x0400025B` | `00 00 00 00 04 05 09 20 21` (9) | `07FD` otherwise (including `Em 40`/`Em 41`) |
| `0x04000245` | `00 00 04 05 08 09 20 21 40` (9) | `0913`, `0A34`, `0B59` fallback |
| `0x04000248` | `05 09 21` (3) | `0A34` special `Military 1F` path |
| `0x04000235` | `00 00 00 00 04 05 20 21` (8) | `068A` fallback |
| `0x04000237` | `00 0c 0d 0d 0d 0d 0e 0e 0e 1d 1d 22 22 22 22 23 2e 2e 2e` (19) | common tail default |
| `0x0400023A` | `0c 0d 0e 16 17 1d 30` (7) | common tail when `Next(0,12) == 0` |

### Name dispatch (0311–033F, 03A5–056A)

- `Name == null` goes to the default path at `0C77`.
- Length 5: `name[4] == '0'` checks exact `Em 40` (`0543`, true → `07FD`); `'1'` checks exact `Em 41` (`0559`, true → `07FD`); anything else → `0C77`. Both checks route to the `07FD` block.
- Length 11: `switch (name[10] - '0')` (`033A–033F`); each target compares the full string by equality and falls to `0C77` on mismatch:

| `name[10]` case | Exact name(s) | Block |
|---:|---|---|
| `'0'` (0) | `Military 20` | `0B59` |
| `'1'` (1) | `Cultists 11` | `07FD` |
| `'2'` (2) | `Villager 12`, `Villager 42` | `056F` |
| `'3'` (3) | `Villager 13` | `056F` |
| `'4'` (4) | `Villager 44` → `056F`; `Cultists 14` → `07FD` | both |
| `'5'` (5) | `Villager 15`, `Villager 45` | `056F` |
| `'6'` (6) | `Villager 16` | `056F` |
| `'7'` (7) | `Villager 17` | `056F` |
| `'8'` (8) | none | `0C77` |
| `'9'` (9) | `Cultists 19` | `07FD` |
| `'A'` (17) | `Cultists 1A` | `07FD` |
| `'B'` (18) | `Cultists 1B` | `068A` |
| `'C'` (19) | `Cultists 1C` | `068A` |
| `'D'` (20) | `Military 1D` | `0913` |
| `'E'` (21) | `Military 1E` | `0A34` |
| `'F'` (22) | `Military 1F` | `0A34` |

Any other character/length or failed full-name comparison goes to `0C77`. Suffix letters map through ASCII offsets 17–22; cases 10–16 are default `0C77`.

### Branch behavior and draw order

Write `Sub` for `entry.SubTypes[rng.Next(0,entry.SubTypes.Count)]`. Unless a block jumps straight to `AddRange`, `local11` receives `Sub` first and `local10` receives `local11` at the end.

- **Villager block `056F`** (reached by the eight `Villager ...` names above):
  - `local10.Add(Sub)` (`056F–058E`).
  - `Villager 12`, `Villager 13`, `Villager 17` set `local9 = false` with **no ratio draw** (`0593–05C9`). Other villagers draw `rng.Next(0, 21 - salvadorToVillagerRatioTrackBar.Value)`: nonzero → `local9 = !IsRegularVillagerEnabled()`; zero → `local9 = IsDrSalvadorEnabled() ? true : !IsRegularVillagerEnabled()` (`05CE–05F9`).
  - `local9` true: pick `local3[rng.Next(0,21)]`, set `local11 = variant.ByteArray`, then `local11[4] = 0x10` (`05FF–0627`).
  - `local9` false: pick `local2[rng.Next(0,15)]`, set `local11 = variant.ByteArray`; use table `0x04000261`; only if `local11[4] != 1`, set `local11[4] = table[rng.Next(0,10)]` (`0629–0677`).
  - `local10.AddRange(local11)` (`067C–0680`), then branch to `0C89`. Result is 7 bytes (`EnemyID + Sub + 5-byte ByteArray`).

- **Block `07FD`** (`Em 40`, `Em 41`, `Cultists 11`, `Cultists 14`, `Cultists 19`, `Cultists 1A`):
  - `local11.Add(Sub)` (`07FD–081C`); pick `local4[rng.Next(0,27)]` (`0821–0836`).
  - Template is `0x0400026F` only for exact `Cultists 1A`; otherwise `0x0400025B` (`0838–0872`).
  - `local11.AddRange(variant.ByteArray)` (`0874–087D`, copies bytes). If `local11[5] != 1`, overwrite `local11[5] = template[rng.Next(0,template.Length)]` (`0882–089E`).
  - Draw `rng.Next(0, 20 - shieldRatioTrackBar.Value)` (`08A3–08BC`). If zero, `local11[5] = Convert.ToByte(Convert.ToInt32(local11[5]) + 128)` (`08BE–08DD`).
  - If `local11[5] == 128`, set `local11[1] = 0x24` and `local11[4] = 0x67` (`08E2–0900`).
  - `local10.AddRange(local11)` (`0905–0909`); branch `0C89`. Result 7 bytes.

- **Cultists 1B/1C block `068A`**:
  - Draw `rng.Next(0, 21 - garradorToZealotRatioTrackBar.Value)`: nonzero → `local9 = !IsZealotEnabled()`; zero → `local9 = IsGarradorEnabled() ? true : !IsZealotEnabled()` (`068A–06B5`).
  - If `local9` **and** `room.Name.Substring(0,4) != "R320"`: pick the singleton `local5[rng.Next(0,1)]`, set `local11 = variant.ByteArray` (6 bytes), jump to `07EF` and add once (`06B7–06F4`, `07EF–07F8`). Result 7 bytes; no shield draw.
  - Otherwise at `06F9`: `local11.Add(Sub)`; pick `local4[rng.Next(0,27)]`; template `0x04000235`; `local11.AddRange(variant.ByteArray)`; if `local11[5] != 1` overwrite from the template (`rng.Next(0,8)`); draw `rng.Next(0,20 - shieldRatioTrackBar.Value)`; if zero add 128; **then** draw `rng.Next(0,4)` (`07B5–07C1`); if that is zero and `local11[5] == 128`, set `local11[1] = 0x24` and `local11[4] = 0x64` (`07C3–07E1`).
  - **Two AddRange calls:** `local10.AddRange(local11)` at `07EA` and again at `07F3` (`07EF` is the jump target from the singleton path as well). The fallback path therefore returns 13 bytes (`1 + 2*6`); the singleton path adds once and returns 7 bytes.

- **Military 1D block `0913`**:
  - Draw `rng.Next(0, 21 - jjToMilitaryRatioTrackBar.Value)`: nonzero → `local9 = !IsRegularIslandGanadoEnabled()`; zero → `local9 = IsJJEnabled() ? true : !IsRegularIslandGanadoEnabled()` (`0913–093E`).
  - `local9` true: pick `local7[rng.Next(0,2)]`, set `local11 = variant.ByteArray` (6 bytes), jump `0964 → 0A26`, add once. Result 7 bytes (`EnemyID + 6`, no `Sub`); no shield draw.
  - Otherwise `0969`: `local11.Add(Sub)`; template `0x04000245`; pick `local6[rng.Next(0,28)]`; `local11.AddRange(variant.ByteArray)`; if `local11[5] != 1` overwrite from template (`rng.Next(0,9)`); shield draw `rng.Next(0,20-shield)`; if zero add 128; `0A26` add once. Result 7 bytes.

- **Military 1E/1F block `0A34`**:
  - Draw `rng.Next(0, 21 - hammerManToMilitaryRatioTrackBar.Value)`: nonzero → `local9 = false`; zero → if `!IsArmoredGanadoEnabled()` then `local9 = false`, else `local9 = (Name == "Military 1F")` (`0A34–0A66`). There is no `!IsRegular...` fallback here; `Military 1E` never sets `local9` true.
  - `local9` true: `local11.Add(0x18)` (no `Sub` draw), template `0x04000248` (3 bytes), jump `0AC2` (`0A68–0A88`).
  - Otherwise `0A8A`: `local11.Add(Sub)`, template `0x04000245` (9 bytes).
  - Common at `0AC2`: pick `local6[rng.Next(0,28)]`, `local11.AddRange(variant.ByteArray)`; if `local11[5] != 1` overwrite from template (`rng.Next(0,len)`); draw `rng.Next(0,20-shield)`; if zero **and** `!local9`, add 128 (`0B21–0B25` skips this when `local9` true); `0B4B` add once. Result 7 bytes.

- **Military 20 block `0B59`**:
  - Draw `rng.Next(0, 21 - megasToMilitaryRatioTrackBar.Value)`: nonzero → `local9 = !IsRegularIslandGanadoEnabled()`; zero → `local9 = IsSuperSalvadorEnabled() ? true : !IsRegularIslandGanadoEnabled()` (`0B59–0B84`).
  - `local9` true: pick `local8[rng.Next(0,4)]`, set `local11 = variant.ByteArray` (6 bytes), jump `0BAA → 0C6C`, add once. Result 7 bytes (no `Sub`); no shield draw.
  - Otherwise `0BAF`: `local11.Add(Sub)`; template `0x04000245`; pick `local6[rng.Next(0,28)]`; `local11.AddRange(variant.ByteArray)`; if `local11[5] != 1` overwrite (`rng.Next(0,9)`); shield draw; if zero add 128; `0C6C` add once. Result 7 bytes.

- **Default `0C77`**: `local10.AddRange(entry.DefaultVariation.ByteArray)` (6 bytes) → result 7 bytes; no `Sub`, no ratio draw; falls into `0C89`.

- **Common tail `0C89–0DBB`** (all paths):
  1. `rng.Next(0,12)` → local14; template = `0x04000237` (19 bytes), or `0x0400023A` (7 bytes) when local14 is zero.
  2. If `local10[2] == 0`, set `local10[2] = template[rng.Next(0, template.Length)]`.
  3. Draw `rng.Next(0, 22 - 2 * helmetRatioTrackBar.Value)`; if zero, `local10[4] = 2`.
  4. Draw `rng.Next(0, 22 - 2 * plagaRatioTrackBar.Value)`; if zero, `local10[5] = Convert.ToByte(Convert.ToInt32(local10[5]) + 16)`.
  5. `prefix = room.Name.Substring(0,4)` (`0D3A–0D47`, no null/length guard). If prefix is `R11D`, `R229` or `R30A`: when `local10[2] >= 128`, write `local10[4] = conv.u1(local10[4] - 128)`; otherwise leave it. For every other prefix: `local10[2] = 14` and `local10[6] = 0`.
  6. Return `local10.ToArray()`.

### Ratio control map in 317

All eight ratio trackbars have direct reads in 317 (matching the [control atlas](pc-build-b-control-sites.md)). Bounds are computed from the trackbar `Value`; the saved profile literals from the [settings index](pc-build-b-settings-index.md) are listed only to show the resulting Default bound. There is no clamp or validation in 317.

| Control | 317 read site(s) | Bound passed to `Next(0, ...)` | Special when draw == 0 | Default / Normal / Hard | Default bound |
|---|---|---:|---|---|---:|
| `salvadorToVillagerRatioTrackBar` | `05D3` | `21 - Value` | `local9` Villager special (unless forced names skip the draw) | 12 / 12 / 16 | 9 |
| `garradorToZealotRatioTrackBar` | `068F` | `21 - Value` | `local9` Cultists 1B/1C garrador branch | 8 / 8 / 13 | 13 |
| `shieldRatioTrackBar` | `077B`, `08A8`, `09EC`, `0B0D`, `0C32` | `20 - Value` | add 128 to variation byte (+ extra `Next(0,4)` at `07B5` in `068A`) | 7 / 7 / 12 | 13 |
| `jjToMilitaryRatioTrackBar` | `0918` | `21 - Value` | `local9` Military 1D JJ branch | 2 / 2 / 8 | 19 |
| `hammerManToMilitaryRatioTrackBar` | `0A39` | `21 - Value` | `local9` Military 1F only (with Armored enabled) | 10 / 10 / 16 | 11 |
| `megasToMilitaryRatioTrackBar` | `0B5E` | `21 - Value` | `local9` Military 20 Super Salvador branch | 8 / 8 / 15 | 13 |
| `helmetRatioTrackBar` | `0CE4` | `22 - 2*Value` | common tail `local10[4] = 2` | 1 / 1 / 3 | 20 |
| `plagaRatioTrackBar` | `0D0A` | `22 - 2*Value` | common tail `local10[5] += 16` | 5 / 5 / 10 | 12 |

Other direct reads from the atlas are outside or discarded by this slice: `315:000F` reads `salvadorToVillagerRatioTrackBar`; `344:1142` and `344:1151` read `megasToMilitaryRatioTrackBar` and `jjToMilitaryRatioTrackBar`, compute a `(megas > 14) || (jj > 14)` bool and immediately `pop` it at `1162` (discarded; no field write or downstream use in this block). Label sites (`389`, `468`) and `470` UI references are not generation consumers.

### Shared `ByteArray` mutation and regression vectors

Unlike the other blocks, which copy `variant.ByteArray` into `local11` with `AddRange` before editing, the two Villager paths (ByteArray loads at `0614` and `0652`, local11 assignments at `061B` and `0659`) read `variant.ByteArray` directly and then call `List<byte>.set_Item` at `0622` (`local11[4] = 0x10`) or `0677` (template byte). Across all 873 decoded bodies, the `ByteArray` field is assigned only in the `EmVariant` constructors (798/799) and the `EmVariant` statics only in `.cctor` (800); no clone occurs in 317. Therefore these writes mutate the shared static variant's list for later calls in the same process (for example, a later fallback sees the already-written byte[4]). A port must decide deliberately whether to reproduce or avoid this shared-state side effect.

Instruction-predicted vectors (not observed from a PC run):

- `Cultists 1B` or `Cultists 1C` with `local9` false, or with room prefix `R320` even when `local9` true: uses `local4`, consumes `Sub`, local4, optional template, shield and `Next(0,4)` draws, and returns **13 bytes** because of the `07EA` + `07F3` double `AddRange`. With `local9` true and prefix not `R320`, it picks the singleton `local5` via `Next(0,1)`, skips shield draws, and returns **7 bytes**.
- `Villager 12`/`13`/`17`: no `salvadorToVillagerRatioTrackBar` draw; always `local9 = false`; returns 7 bytes from `local2`. Other villagers with the special disabled: if `IsRegularVillagerEnabled()` is also false, `local9` still becomes true and selects `local3` with byte[4] = `0x10`; the off checkbox alone does not force the fallback branch.
- `Military 1F` reaches `local9 = true` only with hammer draw zero, `IsArmoredGanadoEnabled()` true and the exact name; it adds `0x18`, draws from `local6`, and skips the shield byte +128 step. `Military 1E` never reaches `local9 = true`.
- `Military 1D` with `local9` true returns `[EnemyID] + 6-byte ByteArray` (no subtype byte), whereas its fallback returns `[EnemyID] + Sub + 5-byte ByteArray`.
- Common tail example: if `local10[2] = 0x80` and `local10[4] = 0x20`, prefix `R11D` gives `local10[4] = 0xA0` (`conv.u1(0x20 - 0x80)`), while prefix `R100` instead sets `local10[2] = 14` and `local10[6] = 0`.

### Evidence boundary for 317

Traced from the fingerprinted Build B executable (SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc`); fresh scratch traces: `$HARNESS_SCRATCH/b-ganado-variation-317.il` (rows 315–317) and `$HARNESS_SCRATCH/b-emvariant-ctors.il` (rows 798–800); 318 body is also in the saved `b-audit-final.il`. Not established here: how callers 339/344 consume an unexpectedly 13-byte return from the `068A` fallback; mapping of `EmVariant.ByteArray` bytes to GameCube modules/animations; `requiresExtraByte`/`Byte1A` use (not read by 317); UI slider minimum/maximum ranges; and runtime behavior on PC or Android. The claim that shared `ByteArray` writes persist is a static prediction from the field references, not an observed PC run.
