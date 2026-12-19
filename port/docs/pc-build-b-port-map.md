# April 11 Build B PC randomizer → CE4 port map

> Current CE4 status: [Unified Campaign Generation](unified-campaign.md). Build B findings below are reference evidence.

Research only; no game files modified. [Settings and executable index](pc-build-b-settings-index.md) gives all 169 serialized control keys, the literal Default/Normal/Hard values and 310 named entry points. A saved control, an English tooltip, a method name, a decoded method and an observed seed are five different levels of evidence. In particular, stock profiles include cosmetic and settings-management keys; there are not 169 independent gameplay features.

## Find the right reference

Start with the relevant campaign reference, then use the focused pages for the specific setting or method. These are static PC Build B findings; a decoded rule is not by itself proof of a working GameCube port or an observed PC seed.

### Campaign references

- [Enemies](pc-build-b-complete-enemies.md)
- [Items, keys and enemy drops](pc-build-b-complete-items.md)
- [Doors, merchant and weapons](pc-build-b-complete-doors-merchant.md)

### Enemies

- [Controls, ratios and variations](pc-build-b-enemy-controls.md)
- [Enemy selection and replacement](pc-build-b-enemy-generation.md)
- [Health and progression](pc-build-b-enemy-hp.md)
- [Campaign enemy layout](pc-build-b-campaign-enemies.md)
- [Extra scripted enemies](pc-build-b-extra-enemies.md)

### Items and keys

- [Regular item rolls and quantities](pc-build-b-regular-items.md)
- [Campaign item pools and placement](pc-build-b-campaign-items.md)
- [Item and enemy-drop pipeline](pc-build-b-item-pipeline.md)
- [Item descriptors and key-use targets](pc-build-b-item-data.md)
- [Conditional key placement](pc-build-b-conditional-keys.md)
- [Route keys and mandatory paths](pc-build-b-route-keys.md)
- [ITA item slots by room](pc-build-b-ita-room-data.md)
- [ITA parser and repack](pc-build-b-ita-parser.md)

### Doors

- [Door selection and cleanup](pc-build-b-door-selection.md)
- [Room-specific door restrictions](pc-build-b-door-restriction-data.md)
- [Secondary paths and loop closure](pc-build-b-secondary-paths.md)
- [Campaign door storage and return links](pc-build-b-campaign-doors-merchant.md)
- [USA GameCube return-door crosswalk](pc-build-b-gc-return-crosswalk.md)

### Merchant, weapons and starting equipment

- [Merchant prices and stock rolls](pc-build-b-merchant-prices.md)
- [Merchant and weapon upgrade audit](pc-build-b-merchant-weapon-audit.md)
- [Weapon firepower](pc-build-b-firepower.md)
- [Weapon capacity](pc-build-b-capacity.md)
- [Initial upgrade arrays](pc-build-b-initial-upgrades.md)
- [Starting case and loadout](pc-build-b-starting-case.md)
- [Player, shield, Plaga and stack options](pc-build-b-player-options.md)

### Data, crosswalks and research aids

- [Saved settings and executable index](pc-build-b-settings-index.md)
- [Control-to-code atlas](pc-build-b-control-sites.md)
- [Application call sites](pc-build-b-call-sites.md)
- [Generic method operands](pc-build-b-generic-calls.md)
- [Room, shop and weapon constructor tables](pc-build-b-constructor-data.md)
- [USA GameCube item and door crosswalk](pc-build-b-gc-item-crosswalk.md)
- [CE4 randomizer mode audit](../../docs/superpowers/specs/2026-12-03-randomizer-modes-deep-audit.md)
- [Documentation resume handoff](../../docs/superpowers/handoffs/pc-build-b-documentation-resume.md)
- Earlier PC research: [enemy findings](pc-enemy-randomizer-research.md) and [decompilation findings](pc-randomizer-decompile-findings.md); read their correction notes before relying on historical claims.

## Detailed page notes

[Generic method operand lookup](pc-build-b-generic-calls.md) resolves the unnamed `2b` calls in the instruction trace.

[Door restriction initializer](pc-build-b-door-restriction-data.md) records room-specific event lists.

[Secondary paths, loop closure and cleanup links](pc-build-b-secondary-paths.md) traces method 176 and its mutable door pools.

[Player, shield, Plaga and stack options](pc-build-b-player-options.md) records the PC writer values separately from CE4 approximations.

[Regular and key item slots by room](pc-build-b-ita-room-data.md).

[Conditional key-group filters and route gates](pc-build-b-conditional-keys.md) explains why a setting name alone does not guarantee that a PC key was randomized.

[All item descriptors and key-use targets](pc-build-b-item-data.md).

[USA GameCube item/door crosswalk](pc-build-b-gc-item-crosswalk.md) distinguishes matching IDs from proven playable placements.

[Room, shop and weapon constructor tables](pc-build-b-constructor-data.md) lists the actual per-descriptor constants.

[Initial-upgrade array writer](pc-build-b-initial-upgrades.md) records fixed PC executable writes and the unread upgrade-price selector; the [merchant/weapon initial-upgrade audit](pc-build-b-merchant-weapon-audit.md) supersedes its per-weapon offset/length table where they disagree.

[Enemy cap, chance and variation controls](pc-build-b-enemy-controls.md) maps each descriptor to the actual controls read by the PC setters and records the GetNextGanadoVariation (317) name-specific variant pools, eight ratio trackbars and draw order.

[Extra scripted and extra enemy writers](pc-build-b-extra-enemies.md) records the three 32-byte writer overloads, the four fixed PC ESL checkbox branches, exact seek ranges and record counts, record layout, the static R324 array and the two `Next(-16384,16383)` sites; runtime spawn semantics, template overwrite effects and G4BE08 mapping remain unresolved.

[Selected Ganados, enemy bytes and spawn/replacement controls](pc-build-b-enemy-generation.md) traces the two `GetSelectedGanados` overloads (315/316), `GetNextEnemyBytes` (318) dispatch and output contract, `RandomizeBosses` (339) fixed-count writes, and selected `RandomizeEnemies` (344) blocks (master gate, snake/Don José replacements, early-spawn byte write) plus a compact `safeBingoRoomSpawnsCheckBox` note from 328; it also records 13-byte fallback caller consumption and notes `requiresExtraByte`/`Byte1A` are stored in the row-799 constructor but not read in the traced enemy rows. Static IL only: PC `Bio4Path` offsets and ESL bytes are not G4BE08 mapping, and runtime spawn/geometry effects, exhaustive 344/328 coverage and any `requiresExtraByte`/`Byte1A` consumers remain unresolved.

[Campaign enemy layout: MoveAndRemoveEnemies (328)](pc-build-b-campaign-enemies.md) expands that compact 328 note with the full static row-328 trace: caller 344 at `0AD4`, the single `safeBingoRoomSpawnsCheckBox` gate, fixed seek/write inventories across `emleon00`–`emleon07`, six row-330 record overwrites, FieldRVA coordinate/rotation payloads, shipped-template room tags and the seek-only `emleon07` loop. Static IL/template analysis only (PC/Windows execution is out of the user’s chosen scope): no observed PC seed or output comparison, later 344/338 overwrites are not simulated, and EtcPath/file identity, runtime record semantics/spawn geometry and G4BE08 mapping remain unresolved.

### Weapon firepower: roll versus stored value

See the [full firepower increment formulas and boundary examples](pc-build-b-firepower.md) and the [capacity increments and exclusive rules](pc-build-b-capacity.md) for the four level/slider branches.

MethodDef 347 (`RandomizeWeaponUpgrades`), IL 064A–0843: enabling firepower removes the Mine Thrower from this pass. Each weapon initializes its own running value from `FirepowerStart`; each selected integer increment is converted to single precision and divided by ten before addition. The running value is capped at 99.9. **The ordinary Handgun is a special case:** level index zero overwrites the result with exactly 1.0 *after* the roll. That reset affects the starting point for subsequent increments but does not refund the consumed random draw. Each entry writes four bytes; the log formats the number to one decimal place, not an integer damage multiplier. The loop stops at that weapon’s own `FirepowerSteps`. Compare stored values and subsequent rolls, not just displayed decimals. This does not describe capacity, upgrade costs or nonnumeric exclusives.

[Regular loot and quantities](pc-build-b-regular-items.md) distinguishes ticket weights from final drop rates.

[Non-key item and enemy-drop pipeline](pc-build-b-item-pipeline.md) is a partial static IL trace of `MainItemRandomizer` orchestration, dumps/merges, whitelist and placement helpers, and failure paths. It cross-links conditional keys (259/260/269/270/271/272/282) and regular items (255/256/258); its referenced 227 `ProcessAndCopyItaFiles` and 209–230 ITA parser are traced separately in [ITA parser, ESL scan and repack](pc-build-b-ita-parser.md), and a partial merchant/weapon initial-upgrade slice is in [Merchant and weapon initial-upgrade audit](pc-build-b-merchant-weapon-audit.md); the full merchant/weapon paths feeding `soldWeaponList` and GameCube runtime mapping remain unverified.

[Non-key item campaign path (255/256/258)](pc-build-b-campaign-items.md) completes the static trace of `SelectRegularItem` (255), `CalculateItemAmount` (256), `RandomizeNonKeyItems` (258), lambda 812 and `IsMagnum` (771): candidate pools, starting/sold-weapon bonus ammo, ticket branches, amount branches, placement/failure and buffer edge cases, dead duplicate branch, settings gates and instruction-predicted fixtures. Static IL only (PC/Windows execution is out of the user’s chosen scope): no observed PC seed or output, no key or campaign reachability proof, and PC ITA lines/slots are not G4BE08 slots, offsets or geometry.

[ITA parser, ESL scan and repack](pc-build-b-ita-parser.md) is a static IL trace of methods 209–230 and 227 with lambdas 722–725, 728–736, 739–740, 743–744 and 747–749: `ItemOptions.txt`/`Exclusions.txt` parsing, strict/normal ESL offset scanning, template-driven ITA block insertion and the repack batch/copy path. Its scope remains partial: no PC run/seed or GameCube mapping; `ITA_Repack.bat`/`RE4UHD_ITA_Tool.exe` packing behavior, filesystem case/enumeration behavior, the `Console.ReadLine` prompt and polling outcome are unverified, and 229 is on `RE4RND_v2.ItaRoomLoader`, distinct from the global-namespace `ItaRoomLoader.ParseRoomFile` (775) used by the item pipeline.

[Merchant price writers](pc-build-b-merchant-prices.md) distinguishes raw values, seed-log units, and overlapping equipment rolls.

[Merchant and weapon initial-upgrade audit](pc-build-b-merchant-weapon-audit.md) traces 350→349 and 352→353: all matched 349 branches write 8-byte FieldRVA payloads at the caller-supplied PC executable offset (superseding the earlier [initial-upgrade page](pc-build-b-initial-upgrades.md) where they disagree), lists 350's fixed writes/stock gates/349 call table and 353's six NG+ writes, and confirms `upgradePriceComboBox` is UI/profile-only in the traced generator. Static IL only: the meaning of the PC executable addresses, runtime `Item.Name` differences, full `GetNextGrenadeOrHealingItem` RNG use and observed PC outputs remain unverified.

[Starting case and loadout](pc-build-b-starting-case.md) covers case-size probabilities, forced-handgun eligibility, empty pools and second-slot chances.

Detailed follow-ups: [route export and key placement](pc-build-b-route-keys.md), [US GameCube return comparison](pc-build-b-gc-return-crosswalk.md), and [enemy HP dispatch and progression](pc-build-b-enemy-hp.md).

For door candidate filtering, one-way event lists, and post-main-path dependencies, read [Door selection and cleanup](pc-build-b-door-selection.md).

[Campaign door storage: room parsing, return files and two-way links](pc-build-b-campaign-doors-merchant.md) traces 119/120/148–152/158–160/166–173/181/185/186 plus the 360/362 door gate: room text parsing into triggers, load-time restriction filtering and four-directory pool validation, `Return` parsing/writing/ambiguity checks, forced mirror links, two-way link application, destination resolution and `ShuffledRooms` saving. Merchant price/stock/initial-upgrade methods are deliberately cross-referenced to the existing merchant pages rather than retraced. Static IL/shipped-text analysis only (PC/Windows execution is out of the user’s chosen scope): no observed PC seed/output or G4BE08 AEV, arrival geometry, Ashley or playability claim follows. Method 62's managed process flow is traced in the [item reference](pc-build-b-complete-items.md), §7.3; external tool behavior remains unverified. The [door and merchant reference](pc-build-b-complete-doors-merchant.md), §5.3, reports no direct traced caller for 171; its intended regeneration behavior remains unresolved.

## Normal-campaign domain references

The following three pages are the most comprehensive current static references for the requested normal-campaign systems. They inventory settings and decoded branches and identify unresolved evidence. Their coverage has not yet had a full independent setting-by-setting and branch-by-branch audit; a page title or an index entry is not proof that every behavior has been decoded or that runtime behavior or game compatibility has been proven.

- [Complete enemy randomizer reference](pc-build-b-complete-enemies.md): normal-campaign enemy controls and consumers, pools, special encounters, health and extra-spawn paths, with per-branch evidence and an unresolved ledger. PC ESL record meaning, final writer interactions, actual spawns and G4BE08 mapping remain unverified.
- [Complete item, key and enemy-drop reference](pc-build-b-complete-items.md): regular item selection/amounts, key groups and route gates, enemy-drop/original-entry processing, ITA pipeline and repacking, shared RNG accounting, and settings disposition. PC item placement is not proof of in-game pickup, key reachability, drop runtime or GameCube slot equivalence.
- [Complete door and merchant/weapon reference](pc-build-b-complete-doors-merchant.md): door orchestration, restrictions, room/return storage, linking, merchant/weapon settings, stock/prices and upgrade writes, with a detailed unresolved ledger. PC graph links are not proof of arrival geometry, Ashley/story flow, or a playable GameCube campaign.

All three references are static analysis of the pinned Build B image and shipped data. VR and PC/Windows execution are intentionally out of the user’s scope; no observed PC seed output is available, and no complete G4BE08/phone playthrough has established runtime parity.

[Control-to-code atlas](pc-build-b-control-sites.md): look up the exact saved key, three shipped values, English tooltip where available, and the methods/instruction offsets that actually touch its field. [Application call sites](pc-build-b-call-sites.md): follow those methods into the generator and back to callers. Both are generated from the fingerprinted binary, not reconstructed from CE4. Field references alone include UI setup; a settings field is not necessarily read during generation. The two unmatched same-name keys are `LanguageIndex` and `GlobalColorIndex`.

## Additional rules checked in the shipped instructions

* **Seed and roll order** (362, IL 005A–00DA): fixed mode converts the numeric value to an integer. Automatic mode waits 50 ms, draws `Next(10000000,100000000)` on a newly constructed generator, and writes that value into the control. Both branches construct the seeded generator from the resulting integer. Before testing the enemy checkbox it consumes `Next(0,2)` into `GlobalLuck`. A port that starts its stream at the first enemy roll is already one draw behind.
* **Door shape** (360, IL 00C3–01AC): count the files in `RegularRooms` plus recursive `r*.txt` in `TwoDoorOneWayRooms`. With count N, draw a main-path length `Next(3,N/2)` (integer division), then draw a door seed `Next(0,100000000)`. Only **after both draws** does the path-length override replace the length. The default straight-branch count is `length/3 + 1`; a checked branch override replaces it, then it is capped at `length`. For length 7, default branches = 3; an override of 10 is capped at 7. Do not skip the initial draws even with manual lengths. `doorRandoHashCheckBox` and `numericUpDown47` have direct field references only in UI initialization: do not describe them as verified working overrides without indirect-path evidence.
* **Assignment Leon** (360, IL 000E–00BE): mode on copies the HD or SD ending movie according to `UsingHdProjectMod`. The custom voice switch then selects replacement **or backup** title sound banks (`.xsb` and `.xwb`). With the mode off this block instead restores the ending movie if the backup exists. Enter-without-Ashley is applied after those branches, from its own checkbox. A GameCube port needs equivalent game events, not Windows path copies.
* **Enemy HP** (345, 346): the progressive-health predicate returns false for integer IDs `0x31`, `0x32`, `0x38` and true for other byte IDs. Row 346 IL 09E2–0A26 reads `humanSaddlerMinHpNumericUpDown` for **all four** inputs to Min/Max. This block therefore selects equal bounds irrespective of the displayed maximum; it is not proof of the final HP after progression. Test the PC quirk separately from any intentional CE4 correction.
* **Item amounts** (256, IL 0000–00CE): decimal item IDs 0, 7, 24, 26, 70, 4, 32 and 106 respectively use IL argument slots 5, 6, 7, 8, 9, 3, 4 and 10 as maximum M. Each returns `Next(M/3,M+1)` with integer division. Thus M=10 yields 3 through 10 inclusive; this is not a 1-to-M roll. The default branch at 00F5 returns one. IDs 113 and 120 instead use argument 11 and separate formulas; do not reuse the ammo rule for them.
* **Starting supplies** (348, IL 0000–00B8): ratio index 1 rolls 0–59, index 2 rolls 36–100, otherwise 0–99, inclusive. Rolls below 46 pick from argument 2; 46–50 pick from the list referenced by argument 3 and remove that item, or fall back to argument 4 when that list is empty. Higher rolls pick from argument 4. This gives a five-value no-repeat band, not a blanket no-duplicates policy.
* **Merchant** (350, IL 0923–0987): one price-writing loop branches on `weaponPriceComboBox`. Index 0 produces `10 * Next(10,360)`; index 2 `10 * Next(10,1550)`; otherwise `10 * Next(10,680)`. Stored values are multiples of ten, with maxima 3590, 15490 and 6790 respectively. Other loops read the same selector at 09D4 and 0AF3: do not generalize these ranges to every shelf or to resale.
* **Weapons** (347, IL 0659–0705): the firepower pass removes the Mine Thrower before enumerating weapons. The first level uses the weapon's `FirepowerStart`, not the previous weapon's result. With slider S and start F the random integer at IL 06FE is drawn from `[1 + S/2, Convert.ToInt32(F*8*(S*5))/2 + S/2 + 3)` (integer divisions). This is an intermediate roll, not the displayed final firepower; level index 6 and intermediate levels branch elsewhere.

### Reproduce and interpret the references

In the full local workspace, run `python3 .harness/analysis/build_b_reference.py 256 348 360 362` from the workspace root to print selected MethodDef rows with resolved names. The PC executable and workspace-local decoder are not included in this Git repository. The reader verifies the executable SHA-256, walks method headers, and checks branch and switch targets; it does not execute the Windows application. Running the script with no row arguments regenerates the atlases, so do that only when intentionally updating them. For each future change record a setting, its actual consumer, the branch conditions including disabled behavior, inputs and outputs, and a small regression vector. Record whether that vector was **predicted from instructions** or **observed from a PC run**.

## Which releases are being compared?

PC: workspace `Rnd_April_11_B/RE4_PC_Randomizer`, `RE4RND_v2.exe` SHA-256 `87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc`. Sources: `Profiles/PC/{Default,Normal,Hard}`, `Localization/en_US.txt`, `Tools/{DoorRandomizerData,ItemRandomizerData}` and the executable itself. `Seedlogs/` contained no captured runs. Bundled intermediate files can illustrate formats but are not baseline results for any particular settings/seed.

CE4: [GitHub development baseline](https://github.com/Tim-ui-boop/CE4-fork/tree/fa25c50e61537c12a914544663e673f8cd778dcf); [CI branch and local HEAD](https://github.com/Tim-ui-boop/CE4-fork/tree/a28a1c289a8502486c7a4fd37c4cf775d2ae1f26) at inspection. The latter was five commits ahead, not the same checkout as the published development branch. Existing uncommitted work was not used as proof of published features. See also [mode audit](../../docs/superpowers/specs/2026-12-03-randomizer-modes-deep-audit.md) for limitations rather than current test receipts.

## The game logic can be read

The prior [executable anatomy](pc-randomizer-decompile-findings.md) evaluated method addresses against the wrong executable image. The outer launcher has an empty CLR directory; an embedded PE starts at file offset `0x943000`. Its CLR directory is RVA `0x2000`, size 72. Its CLI metadata RVA `0x4143C` maps exactly to the previously found metadata signature at `0x98263C`. For methods in its `.text`, outer offset = `0x943000 + 0x200 + RVA - 0x2000`. Do not apply that shortcut to arbitrary sections or other builds. Use the embedded image's own section headers.

For reproduction from workspace root, parse `.harness/analysis/dotnet_meta.py`'s `Meta(EXE.read_bytes(), 0x98263c).methods()`; translate each RVA as above. Tiny headers use the high six bits of the first byte as length. Fat headers use the top nibble of the first 16-bit word as header length in words and the 32-bit value at +4 as IL byte count. Branches are relative to the following instruction. Resolve token table and RID from the high byte and low 24 bits. For example `GetNonSafeEnemies` starts at outer `0x95DEA4` with 328 bytes of IL; `RandomizeEnemies` at `0x961654` has 10,295. Recovering instructions is not the same as recovering original comments or proving runtime output.

## Rules recovered from instruction bodies

- **Enemy pool order** (MethodDef 284–314): zero-based indices 0–26 are regular villager, Dr Salvador, zealot, Garrador, regular island Ganado, armored Ganado, JJ, Super Salvador, Armadura, wolf, Regenerator, Iron Maiden, Gigante, Verdugo, human Saddler, cow, chicken, ground robot, parasite, mutated Krauser, knife Krauser, bass, bear trap, wire trap, drone, Méndez, NPC Salazar. The getters load the checked list and literal index. Zealot-or-Garrador combines two getters. The separate flying-Novistador, crow and U3 getters return false; that does **not** disable original encounters, other spawn paths or the U3 extra-enemies checkbox. Default's two unset pool indices are 13 and 25 (Verdugo and Méndez).

## Evidence boundary for future agents
- **Optional rooms** (363–368): the five saved bits correspond to `r21d`, `r317`, `r31b`, `r320`, `r324` in order; the getter for `r328` always returns false. Default `11101` excludes `r320` from that selection. This is not a complete list of shuffleable rooms.
- **Door limits** (161, 162): the main length setter stores `max(-1, input)`; maximum straight paths stores `max(1, input)`. A zero branch cap is not expressible through that setter. The meaning of the length sentinel must be traced at its consumers.
- **Room-shuffle enemy chance** (343): accepts iff `candidate.EnemyChance > rng.Next(0, dogSpawnChanceTrackBar.Maximum)`. The bound comes from the slider's **maximum**, not its selected value; the random upper bound is exclusive. This helper is not the regular per-entry chance roll or a complete generation probability. At default maximum 100: chance 0 never passes, 100 always passes, and 1–99 pass the same count of outcomes as their value. More generally c≤0 never passes, c≥M always passes, otherwise c of M outcomes pass. Calls remain conditional on room and spawn path.
- **Item scanner, not the enemy-spawn filter** (214, `ShouldExcludeEnemy`): rejects null/short (<3-byte) records. With `RequiredByte0Value == 1`, rejects byte 0 other than 1. Next rejects if byte 1 is absent from `IncludeBytes1` **or** byte 2 is present in `ExcludeBytes2`. Finally rejects an explicitly excluded `(byte1 << 8) | byte2`; otherwise accepts. IL_0030 branches to the reject at IL_003F on an inclusion miss. With shipped `Exclusions.txt` (byte-0 check off), hex `01 11 00` passes; `01 11 06`, `01 18 00` and `01 35 00` fail. These are predictions for this method, not guarantees of a drop: callers, whitelists and placement passes impose additional constraints. Do not silently copy a PC quirk into GameCube protected-room logic.

### Generate button: call sites in the shipped binary

In instruction order, these are the direct app-method calls in `GenerateSeedButtonClick` (IL offset: symbol). This is a static list across branches, **not** a claim that all calls always run. Calls to framework methods are omitted.

`0x1e: CheckIfQingshengDLLFilesFound`, `0xcd: CheckForValidFileNameAndSave`, `0xf9: .ctor`, `0x13c: RestoreFiles`, `0x156: RandomizeEnemies`, `0x182: RandomizeEnemyHealth`, `0x24a: RandomizeInventory`, `0x265: RandomizeMerchant`, `0x26e: RandomizeWeaponUpgrades`, `0x28d: MainDoorRandomizer`, `0x2f6: SetExtraOptions`, `0x366: MainItemRandomizer`, `0x430: GetMessage`, `0x435: .ctor`.

## Feature crosswalk: what would actually need porting?

Android class names below refer to `port/android-decomp/app/src/main/java/com/ast/re4decomp/`. Method numbers are exact Build B metadata rows in the companion index. A range identifies where to continue reading, not proof of every formula in that range.

| System | PC evidence and logic boundary | CE4 equivalent / gap to close |
|---|---|---|
| Seed, profiles and modes | 361–375: defaults, generate, load/save settings, VR gating. English fixed-hash tooltip requires identical build, number and settings. Door hash is a separate persisted switch and input. | Shared seed and settings snapshot in `EnemyShuffle`/`RandomizerUi`. Neither the same hash nor similarly named presets establish identical roll order. Trace seed creation, RNG consumption and conditional skips before promising seed parity. |
| Enemy composition and exceptions | 284–344 separate enabled pools, variety, unsafe entries, restricted rooms, safe bosses, extra entries, exclusion rolls, caps, chances and replacement. The profile separately controls village exits, cabin safety/extras, early spawns, Don José/snake replacements and extra boss-room enemies. | `EnemyShuffle` builds GameCube ESL replacements under field, family, script and module guards. Audit PC eligibility by room/row and reason; classify absent assets separately from ordinary disabled options. Enemy master enable is not equivalent to turning off the whole deal. |
| HP, equipment and player rules | 345–346 progressive/random HP; individual serialized ranges and progression control. 355–357 extra options/Chicago/Ashley. Parry, stacking, Ashley/Leon health, shields, knife and plaga are distinct controls. | CE4 includes approximations (notably shield/plaga host HP); a matching label is insufficient. Verify HP bounds/rounding by family, actual shield break and parasite health separately. PC executable patches cannot be applied as offsets to ARM. |
| Door graph and campaign | 149–186 include event restrictions, dependency cleanup, eligible door selection, forced mirrors, return records, two-way links, main/mandatory straight/secondary paths, path search and export. 358–360 select rooms, boat fix, orchestrate. Package distinguishes regular/single/secondary-only one-way/two-door one-way and generated path segments. Assignment Leon has separate mode, voice, boss and Ashley controls; audio/video assets ship in Tools. | `DoorShuffle` permutes a conservative verified set, not these PC paths. Translate event identity, arrivals, flags, one-way progression and special rooms on G4BE08. A software graph cannot verify a physical exit or chapter jump. Treat the campaign variant as a separate port target, not a door checkbox alias. |
| Items, money, ammo and keys | 209–230 ESL scanner/ITA writer; 255–283 regular item/amount/aura, path-restricted keys, enemy whitelist, pre/post-key merge, manual jewel placement and ammo updates. `ItemOptions.txt` describes duplicate entries as weights in that tool; its supplied mine-dart setting is not a claim that all gameplay drops are mine darts. | `ItemShuffle` plus native deterministic drop rolls and sidecar overrides. Compare keys by reachable region before lock, permitted enemy/slot, unique placement, ammo per class and quantity. PC door path changes feed item placement; don't validate these two systems in isolation. |
| Starting case | 348–349, 352–353 and UI controls separate initial upgrade, supply selection, case size, allowed weapon mask, starting chance, forced handgun, duplicate-kind suppression, NG+ handling. | `BriefcaseShuffle` has explicit grids, chance array and fit checks. Compare empty/one-entry pools, forced handgun outside pool, insufficient space, supplies and starting tune levels. |
| Shop and weapon progression | 326–327 merchant placement/writing is distinct from 347 weapon upgrades, 350–351 stock/replacements. Method 349 writes a fixed 8-byte initial-upgrade payload selected by weapon name at the caller-supplied PC executable offset; `upgradePriceComboBox` has no generation-time read in the traced path (see [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md)). | `MerchantShuffle`, `WeaponStatsShuffle` and native shop hooks. Test shelf unlock, same-category substitution, resale, per-level curve and exclusive separately. Numeric firepower/capacity systems exist in both products but use different data and consumers; do not label them fork-only. Experimental motion/reload behavior is a separate setting, not PC parity. |
| Host operations and alternate targets | Restore/preparation 247–254; localization/profile/logging; VR-only OBB packaging 458–462. PC packs executable fixes, trainer/tweaks config, HD textures, stage/model assets. | Separate gameplay semantics from installer work. PC restore/Windows DLLs and VR OBB output are not prerequisites for native Android gameplay parity. Keep imported discs read-only. |

### VR is a separate generation path

The VR button does not run the desktop Generate pipeline (row 461 vs 362). It looks for `*.obb` under `VR/Files/OriginalObb`, uses the seed controls, restores files, calls `RandomizeEnemies` at IL 0116 and checks `randomEnemyHealthCheckBox` before `RandomizeEnemyHealth` at 012C. On the packaging path it calls `CreatePak` (0167) then `ProcessObbFile` (0197). There are no direct inventory, merchant, weapon-upgrade, door or item generation calls in this handler. In particular, “enemies only” does not mean HP is always left vanilla. This is evidence about the button and its calls, not proof that every enemy option works in VR. The OBB and Pak workflow is a Quest distribution requirement, not a feature to reproduce for G4BE08.

### Assignment Leon: room templates before door generation

`SetSelectedRooms` (358) changes the pool **before** the path is built. Do not implement Assignment Leon as just a different ending movie. These are PC template choices, not a proof that corresponding GameCube scripts or arrivals work:

| Assignment Leon | Enable Saddler fight | Reserved r112 template | r40e single-door candidate |
|---|---|---|---|
| Off | Either | `r112_015_to_Saddler.txt` | Remove if present |
| On | Off | `r112_015_single_door.txt` | Include |
| On | On | `r112_015_to_Saddler.txt` | Include |

Source: 358:02A0–0382. The boss checkbox only selects the r112 template **inside** Assignment Leon. It does not control whether r40e enters the pool. Inclusion is not a guarantee the path visits that room. At 0185–0218 the campaign-off branch stages r228 and r31c in `SecondaryOnlyOneWayRooms/ForSaddlerPathOnly`; the campaign-on branch removes them there. This is distinct from removing the copy of r228 under `BreakPath` later in the same method. At 0236–029B a different gate selects r307 for `SingleDoorRooms` only when the already chosen boss is Regenerator or Iron Maiden. A door-only seed fixture that omits the chosen boss will miss this cross-mode input.

## Evidence boundary for future agents

**Indexed:** all 169 saved PC profile controls; direct field/call sites; room, weapon, shop, item and variant declarations. **Decoded:** the specific branches and formulas cited by MethodDef and IL offset in each linked page. A function appearing in an index is not evidence that all its branches have been specified. Main-path recovery, mandatory paths and secondary-path pools have now been traced from methods 174–176, but the full seed-wide retry behavior, every room-script exception, and cross-mode RNG consumption across an entire campaign are not independently established.

**Observed vs predicted:** the GameCube door comparison tests identifiers against US disc data. It does not establish arrival geometry, encounter safety or key reachability. The PC package’s `Seedlogs` directory has no independent seed run to compare. The [USA disc item/door crosswalk](pc-build-b-gc-item-crosswalk.md) confirms selected static item IDs, slots and door endpoints only; it does not prove pickup runtime, key reachability or geometry. For an end-to-end claim, retain a Build B profile and seed alongside actual PC outputs, compare first differing decisions in generation order, and verify GameCube-specific progression separately. Until then use these pages as a static porting reference, not a certification of same-seed or playable-campaign parity.

## Verification sequence

1. Trace the remaining PC enemy row writers and extra/scripted-spawn branches; relate them to room descriptors and G4BE08 constraints without claiming parity from similarly named IDs.
2. Finish the item/merchant interaction trace, including remaining conditional key placement and places where one random draw changes the later stream. The saved upgrade-price selector is indexed as a UI/default field but not read in the traced `SetInitialUpgrade` method; its saved index does not establish a generation-time price algorithm. The initial-upgrade writer is documented separately in the [merchant/weapon audit](pc-build-b-merchant-weapon-audit.md).
3. Establish small method-level reference cases for each still-uncovered branch; label them instruction-predicted until checked against an actual PC Build B run.
4. PC execution and VR are outside the current user's scope; an independent PC seed/output would be useful if one becomes available, but is not a prerequisite for further static documentation. Test GameCube chapter transitions, Ashley and required pickups separately on Android when a gameplay build is ready. No Windows execution, randomized phone playthrough, or cross-platform identical-seed comparison was performed for this map.
