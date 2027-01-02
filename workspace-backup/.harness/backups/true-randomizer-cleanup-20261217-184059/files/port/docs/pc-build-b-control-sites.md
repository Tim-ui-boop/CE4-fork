# Build B: control-to-code atlas

Verified against the fingerprint in the [port map](pc-build-b-port-map.md). Each heading is a serialized PC setting. Sites below are direct IL field accesses (reads, addresses **or writes**), not inferred behavior. Coordinates are MethodDef row and hexadecimal IL offset. Reflection, indirect references through aliases, generated helpers and calls through other methods need separate tracing. An empty match is not proof a setting is unused. UI descriptions are the shipped English tooltip, not code evidence. For compactness `.InitializeComponent` offsets are counted separately.

Profiles below are Default / Normal / Hard, in that order.

### `LanguageIndex`

Saved: `0` / `0` / `0`.

Direct sites: no exact same-name field reference.

### `GlobalColorIndex`

Saved: `0` / `0` / `0`.

Direct sites: no exact same-name field reference.

### `saveSettingsCheckBox`

Saved: `1` / `1` / `1`.

Direct sites: `362 GenerateSeedButtonClick` `be`; `453 CheckForValidFileNameAndSave` `89`; `461 vrEnemyRandoButton_Click` `ae`; `470 InitializeComponent` (12 UI references).

### `seedHashCheckBox`

Saved: `0` / `0` / `0`.

PC tooltip: This is used to create the exact same roll everytime.  For other people to replicate the seed, it's needed: -The same version of the randomizer. -The seed number. -The same settings. To share the settings, you can use the Settings.cfg file.

Direct sites: `361 SetDefaultValues` `27f`; `362 GenerateSeedButtonClick` `5a`; `396 SeedHashCheckBoxCheckedChanged` `7`; `461 vrEnemyRandoButton_Click` `4a`; `470 InitializeComponent` (12 UI references).

### `openLogCheckBox`

Saved: `0` / `0` / `0`.

PC tooltip: Used for testing.

Direct sites: `362 GenerateSeedButtonClick` `454`; `470 InitializeComponent` (11 UI references).

### `seedHashNumericBox`

Saved: `1` / `1` / `1`.

Direct sites: `361 SetDefaultValues` `279`; `362 GenerateSeedButtonClick` `67`, `9b`; `396 SeedHashCheckBoxCheckedChanged` `1`; `461 vrEnemyRandoButton_Click` `57`, `8b`; `470 InitializeComponent` (13 UI references).

### `profileListComboBox`

Saved: `-1` / `-1` / `-1`.

Direct sites: `361 SetDefaultValues` `1`; `372 RefreshProfileList` `83`, `a6`, `112`, `128`; `452 profileListComboBox_SelectedIndexChanged` `b`, `1c`, `27`, `b1`; `456 profileListComboBox_DropDown` `1`, `14`; `470 InitializeComponent` (14 UI references).

### `safeBingoRoomSpawnsCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: If enabled, the enemies close to the exit door will be moved to a safe position. It applies for both day and night time versions of the room.

Direct sites: `328 MoveAndRemoveEnemies` `b5`, `407`; `470 InitializeComponent` (13 UI references).

### `betaRoomR324ExtraEnemiesCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: For Door Rando only.

Direct sites: `338 WriteEntriesForExtraEnemies` `3a4`; `344 RandomizeEnemies` `882`; `470 InitializeComponent` (13 UI references).

### `luisCabinExtraEnemiesCheckBox`

Saved: `1` / `1` / `1`.

Direct sites: `338 WriteEntriesForExtraEnemies` `17`; `470 InitializeComponent` (12 UI references).

### `earlyEnemySpawnsCheckBox`

Saved: `0` / `0` / `0`.

PC tooltip: Makes enemies that spawn after a cutscene or event spawn immediately. Example: waves of enemies in R101 Bingo room, R20B Maze.

Direct sites: `344 RandomizeEnemies` `3c9`, `22d1`; `358 SetSelectedRooms` `ff`; `470 InitializeComponent` (10 UI references).

### `safeLuisCabinCheckBox`

Saved: `0` / `0` / `1`.

PC tooltip: Prevents spawn of certain enemies that can kill Luis: Gigante, Regenerators, Iron Maiden and Dr. Salvador.

Direct sites: `335 EnemyFilterB` `52e`; `470 InitializeComponent` (11 UI references).

### `donJoseReplacementComboBox`

Saved: `0` / `0` / `2`.

Direct sites: `344 RandomizeEnemies` `1428`, `1670`, `16b6`; `361 SetDefaultValues` `19`; `470 InitializeComponent` (12 UI references).

### `snakeReplacementComboBox`

Saved: `1` / `1` / `2`.

Direct sites: `344 RandomizeEnemies` `929`, `95b`; `361 SetDefaultValues` `d`; `470 InitializeComponent` (12 UI references).

### `saddlerBossExtraEnemiesCheckBox`

Saved: `1` / `1` / `1`.

Direct sites: `338 WriteEntriesForExtraEnemies` `2be`; `344 RandomizeEnemies` `8cd`; `470 InitializeComponent` (12 UI references).

### `u3ExtraEnemiesCheckBox`

Saved: `1` / `1` / `1`.

Direct sites: `338 WriteEntriesForExtraEnemies` `cf`; `344 RandomizeEnemies` `8b4`; `470 InitializeComponent` (12 UI references).

### `randomizeEnemiesCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Check this to enable enemy swap. Uncheck to play with default enemies.

Direct sites: `344 RandomizeEnemies` `2c`; `362 GenerateSeedButtonClick` `142`; `405 RandomizeEnemiesCheckBoxCheckedChanged` `7`; `470 InitializeComponent` (14 UI references).

### `enemyVarietyTrackBar`

Saved: `3` / `3` / `6`.

Direct sites: `335 EnemyFilterB` `7be`; `344 RandomizeEnemies` `426`, `ef7`, `1109`, `1235`, `1244`, `125c`; `417 UpdateEnemyVarietyLabel` `7`; `470 InitializeComponent` (13 UI references).

### `knifeKrauserAmountNumericUpDown`

Saved: `1` / `1` / `1`.

Direct sites: `341 SetMaxEnemyAmount` `20e`; `470 InitializeComponent` (11 UI references).

### `npcSalazarAmountNumericUpDown`

Saved: `3` / `3` / `3`.

Direct sites: `341 SetMaxEnemyAmount` `1da`, `1f4`; `470 InitializeComponent` (11 UI references).

### `mendezAmountNumericUpDown`

Saved: `1` / `1` / `5`.

Direct sites: `341 SetMaxEnemyAmount` `1c0`; `470 InitializeComponent` (11 UI references).

### `droneAmountNumericUpDown`

Saved: `5` / `5` / `5`.

Direct sites: `341 SetMaxEnemyAmount` `1a6`; `470 InitializeComponent` (11 UI references).

### `wireTrapAmountNumericUpDown`

Saved: `5` / `5` / `5`.

Direct sites: `341 SetMaxEnemyAmount` `18c`; `470 InitializeComponent` (11 UI references).

### `bearTrapAmountNumericUpDown`

Saved: `5` / `5` / `5`.

Direct sites: `341 SetMaxEnemyAmount` `172`; `470 InitializeComponent` (11 UI references).

### `spiderPlagaAmountNumericUpDown`

Saved: `5` / `5` / `5`.

Direct sites: `341 SetMaxEnemyAmount` `158`; `470 InitializeComponent` (11 UI references).

### `groundRobotAmountNumericUpDown`

Saved: `5` / `5` / `10`.

Direct sites: `341 SetMaxEnemyAmount` `13e`; `470 InitializeComponent` (11 UI references).

### `crowChickenAmountNumericUpDown`

Saved: `5` / `5` / `5`.

Direct sites: `341 SetMaxEnemyAmount` `10a`, `124`; `470 InitializeComponent` (11 UI references).

### `cowAmountNumericUpDown`

Saved: `5` / `5` / `5`.

Direct sites: `341 SetMaxEnemyAmount` `f0`; `470 InitializeComponent` (11 UI references).

### `saddlerAmountNumericUpDown`

Saved: `1` / `1` / `1`.

Direct sites: `341 SetMaxEnemyAmount` `bc`, `d6`; `470 InitializeComponent` (11 UI references).

### `mutatedKrauserAmountNumericUpDown`

Saved: `1` / `1` / `1`.

Direct sites: `341 SetMaxEnemyAmount` `a2`; `470 InitializeComponent` (11 UI references).

### `verdugoAmountNumericUpDown`

Saved: `1` / `1` / `1`.

Direct sites: `341 SetMaxEnemyAmount` `88`; `470 InitializeComponent` (11 UI references).

### `giganteAmountNumericUpDown`

Saved: `1` / `1` / `1`.

Direct sites: `341 SetMaxEnemyAmount` `6e`; `470 InitializeComponent` (11 UI references).

### `ironMaidenAmountNumericUpDown`

Saved: `2` / `2` / `5`.

Direct sites: `341 SetMaxEnemyAmount` `54`; `470 InitializeComponent` (11 UI references).

### `regeneratorAmountNumericUpDown`

Saved: `5` / `5` / `10`.

Direct sites: `341 SetMaxEnemyAmount` `3a`; `470 InitializeComponent` (11 UI references).

### `armaduraAmountNumericUpDown`

Saved: `2` / `2` / `5`.

Direct sites: `341 SetMaxEnemyAmount` `20`; `470 InitializeComponent` (11 UI references).

### `dogAmountNumericUpDown`

Saved: `5` / `5` / `6`.

Direct sites: `341 SetMaxEnemyAmount` `6`; `470 InitializeComponent` (11 UI references).

### `knifeKrauserSpawnChanceTrackBar`

Saved: `2` / `2` / `1`.

Direct sites: `342 SetEnemyChances` `1aa`; `468 AlignLabelsToControls` `2`, `15`; `470 InitializeComponent` (12 UI references).

### `npcSalazarSpawnChanceTrackBar`

Saved: `5` / `5` / `7`.

Direct sites: `342 SetEnemyChances` `180`, `195`; `470 InitializeComponent` (12 UI references).

### `mendezSpawnChanceTrackBar`

Saved: `2` / `2` / `6`.

Direct sites: `342 SetEnemyChances` `16b`; `470 InitializeComponent` (12 UI references).

### `droneSpawnChanceTrackBar`

Saved: `5` / `5` / `5`.

Direct sites: `342 SetEnemyChances` `156`; `470 InitializeComponent` (12 UI references).

### `wireTrapSpawnChanceTrackBar`

Saved: `3` / `3` / `3`.

Direct sites: `342 SetEnemyChances` `141`; `470 InitializeComponent` (12 UI references).

### `bearTrapSpawnChanceTrackBar`

Saved: `7` / `7` / `6`.

Direct sites: `342 SetEnemyChances` `12c`; `470 InitializeComponent` (12 UI references).

### `spiderPlagaSpawnChanceTrackBar`

Saved: `5` / `5` / `6`.

Direct sites: `342 SetEnemyChances` `117`; `470 InitializeComponent` (12 UI references).

### `groundRobotSpawnChanceTrackBar`

Saved: `5` / `5` / `6`.

Direct sites: `342 SetEnemyChances` `102`; `470 InitializeComponent` (12 UI references).

### `ironMaidenSpawnChanceTrackBar`

Saved: `3` / `3` / `8`.

Direct sites: `342 SetEnemyChances` `45`; `470 InitializeComponent` (12 UI references).

### `crowChickenSpawnChanceTrackBar`

Saved: `5` / `5` / `5`.

Direct sites: `342 SetEnemyChances` `d8`, `ed`; `470 InitializeComponent` (12 UI references).

### `cowSpawnChanceTrackBar`

Saved: `7` / `7` / `7`.

Direct sites: `342 SetEnemyChances` `c3`; `470 InitializeComponent` (12 UI references).

### `saddlerSpawnChanceTrackBar`

Saved: `5` / `5` / `5`.

Direct sites: `342 SetEnemyChances` `99`, `ae`, `1bf`; `470 InitializeComponent` (12 UI references).

### `mutatedKrauserSpawnChanceTrackBar`

Saved: `3` / `3` / `6`.

Direct sites: `342 SetEnemyChances` `84`; `470 InitializeComponent` (12 UI references).

### `verdugoSpawnChanceTrackBar`

Saved: `2` / `2` / `2`.

Direct sites: `342 SetEnemyChances` `6f`; `470 InitializeComponent` (12 UI references).

### `giganteSpawnChanceTrackBar`

Saved: `3` / `3` / `2`.

Direct sites: `342 SetEnemyChances` `5a`; `470 InitializeComponent` (12 UI references).

### `regeneratorChanceTrackBar`

Saved: `5` / `5` / `9`.

Direct sites: `342 SetEnemyChances` `30`; `470 InitializeComponent` (12 UI references).

### `armaduraChanceTrackBar`

Saved: `5` / `5` / `5`.

Direct sites: `342 SetEnemyChances` `1b`; `470 InitializeComponent` (12 UI references).

### `dogSpawnChanceTrackBar`

Saved: `5` / `5` / `5`.

Direct sites: `342 SetEnemyChances` `6`; `343 IsEnemyAllowedForCurrentRoomShuffle` `3`; `470 InitializeComponent` (12 UI references).

### `plagaRatioTrackBar`

Saved: `5` / `5` / `10`.

Direct sites: `317 GetNextGanadoVariation` `d0a`; `468 AlignLabelsToControls` `28`, `3b`; `470 InitializeComponent` (13 UI references).

### `helmetRatioTrackBar`

Saved: `1` / `1` / `3`.

Direct sites: `317 GetNextGanadoVariation` `ce4`; `470 InitializeComponent` (13 UI references).

### `shieldRatioTrackBar`

Saved: `7` / `7` / `12`.

Direct sites: `317 GetNextGanadoVariation` `77b`, `8a8`, `9ec`, `b0d`, `c32`; `381 RefreshShieldRatioLabel` `7`; `470 InitializeComponent` (14 UI references).

### `hammerManToMilitaryRatioTrackBar`

Saved: `10` / `10` / `16`.

Direct sites: `317 GetNextGanadoVariation` `a39`; `389 RefreshEnemyRatioLabels` `ba`; `470 InitializeComponent` (13 UI references).

### `megasToMilitaryRatioTrackBar`

Saved: `8` / `8` / `15`.

Direct sites: `317 GetNextGanadoVariation` `b5e`; `344 RandomizeEnemies` `1142`; `389 RefreshEnemyRatioLabels` `8f`; `470 InitializeComponent` (13 UI references).

### `jjToMilitaryRatioTrackBar`

Saved: `2` / `2` / `8`.

Direct sites: `317 GetNextGanadoVariation` `918`; `344 RandomizeEnemies` `1151`; `389 RefreshEnemyRatioLabels` `64`; `470 InitializeComponent` (13 UI references).

### `garradorToZealotRatioTrackBar`

Saved: `8` / `8` / `13`.

Direct sites: `317 GetNextGanadoVariation` `68f`; `389 RefreshEnemyRatioLabels` `39`; `470 InitializeComponent` (13 UI references).

### `salvadorToVillagerRatioTrackBar`

Saved: `12` / `12` / `16`.

Direct sites: `315 GetSelectedGanados` `f`; `317 GetNextGanadoVariation` `5d3`; `389 RefreshEnemyRatioLabels` `e`; `470 InitializeComponent` (13 UI references).

### `enemyPoolCheckedListBox`

Saved: `111111111111101111111111101` / `111111111111100111111111101` / `111111111111111111111011111`.

Direct sites: `284 IsRegularVillagerEnabled` `1`; `285 IsDrSalvadorEnabled` `1`; `286 IsZealotEnabled` `1`; `287 IsGarradorEnabled` `1`; `289 IsRegularIslandGanadoEnabled` `1`; `290 IsArmoredGanadoEnabled` `1`; `291 IsJJEnabled` `1`; `292 IsSuperSalvadorEnabled` `1`; `293 IsArmaduraEnabled` `1`; `294 IsWolfEnabled` `1`; `295 IsRegeneratorEnabled` `1`; `296 IsIronMaidenEnabled` `1`; `297 IsGiganteEnabled` `1`; `298 IsVerdugoEnabled` `1`; `300 IsHumanSaddlerEnabled` `1`; `301 IsCowEnabled` `1`; `303 IsChickenEnabled` `1`; `304 IsGroundRobotEnabled` `1`; `305 IsParasiteEnabled` `1`; `306 IsKrauserMutatedEnabled` `1`; `307 IsKnifeKrauserEnabled` `1`; `308 IsBassEnabled` `1`; `309 IsBearTrapEnabled` `1`; `310 IsWireTrapEnabled` `1`; `311 IsDroneEnabled` `1`; `312 IsMendezEnabled` `1`; `313 IsNPCSalazarEnabled` `1`; `361 SetDefaultValues` `150`, `166`, `178`, `186`, `194`; `405 RandomizeEnemiesCheckBoxCheckedChanged` `1`; `416 EnemyPoolCheckedListBoxSelectedIndexChanged` `1`; `470 InitializeComponent` (13 UI references).

### `progressiveHpComboBox`

Saved: `0` / `0` / `0`.

Direct sites: `346 RandomizeEnemyHealth` `6`; `361 SetDefaultValues` `79`; `465 RefreshHPIncrementComboBoxStatus` `1`; `470 InitializeComponent` (11 UI references).

### `numericUpDown39`

Saved: `100` / `100` / `100`.

Direct sites: `346 RandomizeEnemyHealth` `99d`, `9bf`; `470 InitializeComponent` (14 UI references).

### `numericUpDown40`

Saved: `1000` / `1000` / `1000`.

Direct sites: `346 RandomizeEnemyHealth` `9a8`, `9ca`; `470 InitializeComponent` (14 UI references).

### `numericUpDown37`

Saved: `100` / `100` / `100`.

Direct sites: `346 RandomizeEnemyHealth` `8a6`, `8c8`; `470 InitializeComponent` (14 UI references).

### `numericUpDown38`

Saved: `1000` / `1000` / `1000`.

Direct sites: `346 RandomizeEnemyHealth` `8b1`, `8d3`; `470 InitializeComponent` (14 UI references).

### `numericUpDown35`

Saved: `1000` / `1000` / `1000`.

Direct sites: `346 RandomizeEnemyHealth` `750`, `772`; `470 InitializeComponent` (14 UI references).

### `numericUpDown36`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `745`, `767`; `470 InitializeComponent` (14 UI references).

### `numericUpDown33`

Saved: `4000` / `4000` / `4000`.

Direct sites: `346 RandomizeEnemyHealth` `707`, `729`; `470 InitializeComponent` (14 UI references).

### `numericUpDown34`

Saved: `1000` / `1000` / `1000`.

Direct sites: `346 RandomizeEnemyHealth` `6fc`, `71e`; `470 InitializeComponent` (14 UI references).

### `numericUpDown31`

Saved: `10` / `10` / `10`.

Direct sites: `346 RandomizeEnemyHealth` `b8`, `112`, `134`, `6be`, `6e0`; `470 InitializeComponent` (14 UI references).

### `numericUpDown32`

Saved: `10` / `10` / `10`.

Direct sites: `346 RandomizeEnemyHealth` `107`, `129`, `6b3`, `6d5`; `470 InitializeComponent` (14 UI references).

### `numericUpDown25`

Saved: `8000` / `8000` / `8000`.

Direct sites: `346 RandomizeEnemyHealth` `675`, `697`; `470 InitializeComponent` (14 UI references).

### `numericUpDown26`

Saved: `4000` / `4000` / `4000`.

Direct sites: `346 RandomizeEnemyHealth` `66a`, `68c`; `470 InitializeComponent` (14 UI references).

### `numericUpDown27`

Saved: `3000` / `3000` / `3000`.

Direct sites: `346 RandomizeEnemyHealth` `62c`, `64e`; `470 InitializeComponent` (14 UI references).

### `numericUpDown28`

Saved: `1000` / `1000` / `1000`.

Direct sites: `346 RandomizeEnemyHealth` `621`, `643`; `470 InitializeComponent` (14 UI references).

### `numericUpDown29`

Saved: `1500` / `1500` / `1500`.

Direct sites: `346 RandomizeEnemyHealth` `5e3`, `605`; `470 InitializeComponent` (14 UI references).

### `numericUpDown30`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `d7`, `5d8`, `5fa`; `470 InitializeComponent` (14 UI references).

### `humanSaddlerMaxHpNumericUpDown`

Saved: `1250` / `1250` / `1500`.

Direct sites: `346 RandomizeEnemyHealth` `551`, `573`; `470 InitializeComponent` (14 UI references).

### `humanSaddlerMinHpNumericUpDown`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `546`, `568`, `9e3`, `9ee`, `a05`, `a10`; `470 InitializeComponent` (14 UI references).

### `numericUpDown19`

Saved: `4000` / `4000` / `4000`.

Direct sites: `346 RandomizeEnemyHealth` `19c`, `1be`, `505`, `527`; `470 InitializeComponent` (14 UI references).

### `numericUpDown20`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `191`, `1b3`, `4fa`, `51c`; `470 InitializeComponent` (14 UI references).

### `numericUpDown21`

Saved: `4000` / `4000` / `4000`.

Direct sites: `346 RandomizeEnemyHealth` `4bc`, `4de`; `470 InitializeComponent` (14 UI references).

### `numericUpDown22`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `4b1`, `4d3`; `470 InitializeComponent` (14 UI references).

### `numericUpDown23`

Saved: `1000` / `1000` / `1000`.

Direct sites: `346 RandomizeEnemyHealth` `473`, `495`; `470 InitializeComponent` (14 UI references).

### `numericUpDown24`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `468`, `48a`; `470 InitializeComponent` (14 UI references).

### `numericUpDown9`

Saved: `3000` / `3000` / `3000`.

Direct sites: `346 RandomizeEnemyHealth` `42a`, `44c`; `470 InitializeComponent` (14 UI references).

### `numericUpDown10`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `41f`, `441`; `470 InitializeComponent` (14 UI references).

### `numericUpDown11`

Saved: `2000` / `2000` / `2000`.

Direct sites: `346 RandomizeEnemyHealth` `3e1`, `403`; `470 InitializeComponent` (14 UI references).

### `numericUpDown12`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `3d6`, `3f8`; `470 InitializeComponent` (14 UI references).

### `numericUpDown13`

Saved: `2500` / `2500` / `2500`.

Direct sites: `346 RandomizeEnemyHealth` `398`, `3ba`; `470 InitializeComponent` (14 UI references).

### `numericUpDown14`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `38d`, `3af`; `470 InitializeComponent` (14 UI references).

### `numericUpDown15`

Saved: `2500` / `2500` / `2500`.

Direct sites: `346 RandomizeEnemyHealth` `95f`, `981`; `470 InitializeComponent` (14 UI references).

### `numericUpDown16`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `954`, `976`; `470 InitializeComponent` (14 UI references).

### `numericUpDown5`

Saved: `1500` / `1500` / `1500`.

Direct sites: `346 RandomizeEnemyHealth` `911`, `933`; `470 InitializeComponent` (14 UI references).

### `numericUpDown6`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `906`, `928`; `470 InitializeComponent` (14 UI references).

### `numericUpDown7`

Saved: `2500` / `2500` / `2500`.

Direct sites: `346 RandomizeEnemyHealth` `868`, `88a`; `470 InitializeComponent` (14 UI references).

### `numericUpDown8`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `85d`, `87f`; `470 InitializeComponent` (14 UI references).

### `numericUpDown4`

Saved: `2500` / `2500` / `2500`.

Direct sites: `346 RandomizeEnemyHealth` `7db`; `470 InitializeComponent` (14 UI references).

### `numericUpDown3`

Saved: `250` / `250` / `250`.

Direct sites: `346 RandomizeEnemyHealth` `7ae`, `7b9`, `7d0`; `470 InitializeComponent` (14 UI references).

### `progressiveHpCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: HP for most enemies will be increased by the selected factor in Castle and Island areas.  This option also takes effect for the door rando in the same way.

Direct sites: `346 RandomizeEnemyHealth` `a6e`; `398 RandomEnemyHealthCheckBoxCheckedChanged` `1`; `465 RefreshHPIncrementComboBoxStatus` `7`; `470 InitializeComponent` (14 UI references).

### `numericUpDown2`

Saved: `2000` / `2000` / `2000`.

Direct sites: `346 RandomizeEnemyHealth` `802`, `824`; `470 InitializeComponent` (14 UI references).

### `numericUpDown1`

Saved: `100` / `100` / `100`.

Direct sites: `346 RandomizeEnemyHealth` `7f7`, `819`; `470 InitializeComponent` (14 UI references).

### `randomEnemyHealthCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: If checked, all enemies will have their HP randomized, based on the range set for each enemy. You can also set non random values putting the same value in both boxes.  If not checked, all enemies will have the HP of the enemy they replaced, like the old versions. Enemies not listed here are either disabled in this patch (SW Saddler), or will have low hp (drones, chickens...)  Hover the cursor over each enemy name to see the default values for each.

Direct sites: `362 GenerateSeedButtonClick` `171`; `398 RandomEnemyHealthCheckBoxCheckedChanged` `7`, `3f`; `461 vrEnemyRandoButton_Click` `11c`; `470 InitializeComponent` (13 UI references).

### `ashleyStartingHealthTrackBar`

Saved: `1` / `1` / `1`.

Direct sites: `356 SetExtraOptions` `87c`; `451 setAshleyStartingHealthCheckBox_CheckedChanged` `1`; `470 InitializeComponent` (12 UI references).

### `setAshleyStartingHealthCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Set directly if she starts with minimum, medium or max. health.

Direct sites: `356 SetExtraOptions` `85e`; `451 setAshleyStartingHealthCheckBox_CheckedChanged` `7`; `470 InitializeComponent` (15 UI references).

### `enableParryCheckBox`

Saved: `0` / `0` / `0`.

PC tooltip: If enabled, press space bar in-game to parry enemy attacks. Works mostly against villagers, zealots and island ganados.  Note that, if there are chainsaws in the area, the knife aiming may get bugged with this option activated.

Direct sites: `356 SetExtraOptions` `b64`, `b85`; `470 InitializeComponent` (10 UI references).

### `grenadeStackCheckBox`

Saved: `1` / `1` / `0`.

Direct sites: `356 SetExtraOptions` `b34`; `470 InitializeComponent` (13 UI references).

### `ammoStackCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: All ammunition types can hold up to 250 bullets per stack.

Direct sites: `356 SetExtraOptions` `ae4`; `470 InitializeComponent` (14 UI references).

### `startingHealthComboBox`

Saved: `1` / `1` / `0`.

Direct sites: `356 SetExtraOptions` `3c1`; `361 SetDefaultValues` `55`; `404 RandomLeonHealthCheckBoxCheckedChanged` `1`; `470 InitializeComponent` (12 UI references).

### `plagaHealthTrackBox`

Saved: `1` / `1` / `4`.

Direct sites: `356 SetExtraOptions` `a6e`; `385 SetPlagaCheckBoxCheckedChanged` `1`; `470 InitializeComponent` (12 UI references).

### `setPlagaCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: This affects the hp of the plagas that come from Armaduras and Ganados after critical damage. Use this slider to change it.  Note: when you enter a new area, some ganados may spawn inmediately with plagas. For these, the base hp of the enemy is used instead.

Direct sites: `356 SetExtraOptions` `a5c`; `385 SetPlagaCheckBoxCheckedChanged` `7`; `470 InitializeComponent` (15 UI references).

### `knifeDamageTrackBar`

Saved: `3` / `3` / `1`.

Direct sites: `356 SetExtraOptions` `934`; `383 KnifeDamageCheckBoxCheckedChanged` `1`; `470 InitializeComponent` (12 UI references).

### `shieldResTrackBar`

Saved: `3` / `3` / `3`.

Direct sites: `356 SetExtraOptions` `9be`; `384 ShieldResCheckBoxCheckedChanged` `1`; `470 InitializeComponent` (12 UI references).

### `shieldResCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: This makes zealot/island ganado shield more weak or resistant to all pistols and TMP.

Direct sites: `356 SetExtraOptions` `9ae`; `384 ShieldResCheckBoxCheckedChanged` `7`; `470 InitializeComponent` (15 UI references).

### `knifeDamageCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Some enemies (like el Gigante) are not affected by this setting.

Direct sites: `356 SetExtraOptions` `916`; `383 KnifeDamageCheckBoxCheckedChanged` `7`; `470 InitializeComponent` (15 UI references).

### `randomLeonHealthCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: This increases or decreases within a range the starting hp Leon starts with. Default starting value is 1200, being the maximum 2400.

Direct sites: `356 SetExtraOptions` `3a3`; `404 RandomLeonHealthCheckBoxCheckedChanged` `7`; `470 InitializeComponent` (14 UI references).

### `allowMoreLoopsCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: If enabled, each branch may be connected by multiple doors besides their common path, making the gameplay more varied.

Direct sites: `360 MainDoorRandomizer` `2c5`; `470 InitializeComponent` (12 UI references).

### `useCustomVoiceAudioCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Changes sound effect when selecting the difficulty at the main menu.

Direct sites: `360 MainDoorRandomizer` `45`; `448 assignmentLeonModeCheckBox_CheckedChanged` `20`; `449 RefreshDoorRandoCheckBoxes` `17`; `470 InitializeComponent` (12 UI references).

### `enableSaddlerBossFightCheckBox`

Saved: `0` / `0` / `0`.

PC tooltip: If this is checked, then both Krauser and Saddler can be beaten to finish the game. Up to you which way to take.  If this is unchecked then the Saddler boss area won't be accessible as a random room while Assignment Leon is activated.

Direct sites: `358 SetSelectedRooms` `2ae`; `360 MainDoorRandomizer` `2ad`; `448 assignmentLeonModeCheckBox_CheckedChanged` `14`; `449 RefreshDoorRandoCheckBoxes` `1`; `470 InitializeComponent` (10 UI references).

### `straightBranchesNumericUpDown`

Saved: `3` / `3` / `10`.

Direct sites: `360 MainDoorRandomizer` `195`; `445 RefreshStraightBranchesNumericUpDown` `1`; `470 InitializeComponent` (11 UI references).

### `straightBranchesCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Enable this to set manually the amount of branches resulting from the main path. Having more branches usually results in less linear routing.  If this is unchecked, this will be automatically adjusted based on the minimum amount of rooms (less branches for short paths, more for longer paths).

Direct sites: `360 MainDoorRandomizer` `188`; `445 RefreshStraightBranchesNumericUpDown` `7`; `470 InitializeComponent` (13 UI references).

### `roomListCheckedListBox`

Saved: `11101` / `11101` / `11101`.

Direct sites: `361 SetDefaultValues` `90`, `a2`, `b4`; `363 IsR21dEnabled` `1`; `364 IsR317Enabled` `1`; `365 IsR31bEnabled` `1`; `366 IsR320Enabled` `1`; `367 IsR324Enabled` `1`; `470 InitializeComponent` (9 UI references).

### `pathLengthCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Check this to set directly how long the new path should be.  If this is unchecked, the path length will be random.

Direct sites: `360 MainDoorRandomizer` `164`; `443 RefreshAverageRoomsNumericUpDown` `7`; `470 InitializeComponent` (13 UI references).

### `enterDoorsWithoutAshleyCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: With random doors, Ashley will follow us in places she could get stuck.  Enable this option for the game to skip Ashley checks for doors.

Direct sites: `360 MainDoorRandomizer` `b4`; `470 InitializeComponent` (13 UI references).

### `assignmentLeonModeCheckBox`

Saved: `1` / `1` / `1`.

Direct sites: `253 InitializeAllRooms` `516a`; `260 RunKeyItemRandomization` `13fb`; `358 SetSelectedRooms` `185`, `2a1`, `32b`; `360 MainDoorRandomizer` `f`, `13d`; `448 assignmentLeonModeCheckBox_CheckedChanged` `7`; `449 RefreshDoorRandoCheckBoxes` `7`, `1d`; `470 InitializeComponent` (12 UI references).

### `doorRandoHashCheckBox`

Saved: `0` / `0` / `0`.

PC tooltip: Used mostly for testing.

Direct sites: `470 InitializeComponent` (12 UI references).

### `numericUpDown47`

Saved: `0` / `0` / `0`.

Direct sites: `470 InitializeComponent` (11 UI references).

### `minimumRoomsNumericUpDown`

Saved: `7` / `7` / `25`.

Direct sites: `360 MainDoorRandomizer` `171`; `443 RefreshAverageRoomsNumericUpDown` `1`; `470 InitializeComponent` (11 UI references).

### `randomizeDoorsCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: This will make all the doors lead to different places in game.

Direct sites: `253 InitializeAllRooms` `21b6`; `260 RunKeyItemRandomization` `f7`, `392`, `682`, `7a9`, `86c`, `93f`, `b42`, `d26`, `df1`, `10f5`, `119e`, `1219`, `1497`; `261 AddUnconditionalNonKeyEntries` `30c`; `262 MainItemRandomizer` `1c0`, `2ef`, `35b`, `3b4`; `327 SetMerchants` `6f`; `335 EnemyFilterB` `814`; `344 RandomizeEnemies` `3e5`, `454`, `481`, `88f`; `356 SetExtraOptions` `221`; `362 GenerateSeedButtonClick` `274`; `410 RerollEnemiesButtonClick` `3c`; `435 RefreshItemCheckBoxes` `7`, `1a`, `2d`; `438 randomizeItemsCheckBox_CheckedChanged` `14`, `3d`; `450 RefreshRandomizeItemsCheckBox` `1`; `470 InitializeComponent` (14 UI references).

### `ammoBonusChanceTrackBar`

Saved: `3` / `3` / `2`.

Direct sites: `258 RandomizeNonKeyItems` `303`, `32b`; `470 InitializeComponent` (14 UI references).

### `bonusAmmoChanceCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: You can select below how much the ratio for these ammunition types will increase.

Direct sites: `258 RandomizeNonKeyItems` `2d6`; `470 InitializeComponent` (12 UI references).

### `yellowHerbAmountTrackBar`

Saved: `15` / `15` / `15`.

Direct sites: `260 RunKeyItemRandomization` `14ed`, `1532`, `15ef`; `447 RefreshYellowHerbAmountLabel` `7`; `470 InitializeComponent` (12 UI references).

### `itemPesetaDropRatioTrackBar`

Saved: `6` / `6` / `12`.

Direct sites: `255 SelectRegularItem` `4`; `441 RefreshItemPesetaDropRatioLabel` `c`; `470 InitializeComponent` (12 UI references).

### `enemiesDropKeyItemsCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: If enabled, random enemies (in specific sections) can drop key items.  The randomizer will never assign key items to enemies that are invincible or won't drop items like drones, traps or NPC enemies.  Note that, if doors are not random, then the amount of enemies that can drop key items is lower, considering how key items have to be placed.

Direct sites: `253 InitializeAllRooms` `25b6`, `2b90`, `3492`, `43be`; `262 MainItemRandomizer` `2fc`; `362 GenerateSeedButtonClick` `35c`; `437 randomizeKeyItemsCheckBox_CheckedChanged` `1`, `27`; `470 InitializeComponent` (11 UI references).

### `handCannonAmmoTrackBar`

Saved: `15` / `15` / `10`.

Direct sites: `258 RandomizeNonKeyItems` `5d4`; `419 UpdateItemDropLabels` `d9`; `470 InitializeComponent` (15 UI references).

### `chicagoTwAmmoTrackBar`

Saved: `80` / `80` / `80`.

Direct sites: `258 RandomizeNonKeyItems` `5ea`; `419 UpdateItemDropLabels` `bb`; `470 InitializeComponent` (14 UI references).

### `mineDartsTrackBar`

Saved: `15` / `15` / `15`.

Direct sites: `258 RandomizeNonKeyItems` `5df`; `419 UpdateItemDropLabels` `9d`; `470 InitializeComponent` (15 UI references).

### `magnumAmmoTrackBar`

Saved: `15` / `15` / `5`.

Direct sites: `258 RandomizeNonKeyItems` `5b3`; `419 UpdateItemDropLabels` `7f`; `470 InitializeComponent` (15 UI references).

### `rifleAmmoTrackBar`

Saved: `15` / `15` / `15`.

Direct sites: `258 RandomizeNonKeyItems` `5be`; `419 UpdateItemDropLabels` `61`; `470 InitializeComponent` (15 UI references).

### `tmpAmmoTrackBar`

Saved: `100` / `100` / `100`.

Direct sites: `258 RandomizeNonKeyItems` `5a8`; `419 UpdateItemDropLabels` `43`; `470 InitializeComponent` (14 UI references).

### `shotgunShellsTrackBar`

Saved: `16` / `16` / `16`.

Direct sites: `258 RandomizeNonKeyItems` `5c9`; `419 UpdateItemDropLabels` `25`; `470 InitializeComponent` (15 UI references).

### `handgunAmmoTrackBar`

Saved: `40` / `40` / `40`.

Direct sites: `258 RandomizeNonKeyItems` `59d`; `419 UpdateItemDropLabels` `7`; `470 InitializeComponent` (15 UI references).

### `pesetaAmountTrackBar`

Saved: `1` / `1` / `1`.

Direct sites: `258 RandomizeNonKeyItems` `5f5`; `407 RefreshPesetaAmountLabel` `7`; `470 InitializeComponent` (14 UI references).

### `randomizeKeyItemsCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: You can choose if key items should be randomized or kept at their original locations.

Direct sites: `262 MainItemRandomizer` `34e`; `435 RefreshItemCheckBoxes` `1`, `27`; `437 randomizeKeyItemsCheckBox_CheckedChanged` `7`, `2d`; `438 randomizeItemsCheckBox_CheckedChanged` `1`, `2a`; `470 InitializeComponent` (14 UI references).

### `randomizeItemsCheckBox`

Saved: `1` / `1` / `1`.

Direct sites: `350 RandomizeMerchant` `5b5`, `65f`; `356 SetExtraOptions` `7d`; `362 GenerateSeedButtonClick` `31d`, `461`; `412 ItemTabMouseClick` `e`, `14`; `437 randomizeKeyItemsCheckBox_CheckedChanged` `14`, `3a`; `438 randomizeItemsCheckBox_CheckedChanged` `7`, `30`; `450 RefreshRandomizeItemsCheckBox` `e`, `1a`, `27`; `470 InitializeComponent` (13 UI references).

### `balancedChicagoTWCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Applies correctly the firepower and capacity values for this weapon.  The RE4 Tweaks option that does the same has to be *disabled* for this to work correctly.  **Note: the reload animation of this weapon won't work if ""Mafia Leon"" costume is used.

Direct sites: `355 DisableBalancedCTWFromTweaks` `1c`; `356 SetExtraOptions` `1b4`; `470 InitializeComponent` (11 UI references).

### `preventSameWeaponKindRollCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: If enabled, it won't be allowed to get 2 magnums/rifles/shotguns or pistols as starting weapons. This requires 9 weapons or more to be selected above to work.

Direct sites: `352 RandomizeInventory` `379`; `380 RefreshPreventSameWeaponKindCheckBox` `2c`, `3b`, `48`, `4e`; `470 InitializeComponent` (13 UI references).

### `forceHandgunCheckBox`

Saved: `0` / `0` / `1`.

PC tooltip: (When 2 weapons rolled) Use this to force the randomizer to give a random handgun, based on the selections. Otherwise, it will take any of these that were selected.

Direct sites: `352 RandomizeInventory` `2d4`, `778`; `379 RefreshForceHandgunCheckBox` `1`, `7`, `75`, `82`, `88`; `382 RandomInventoryCheckBoxCheckedChanged` `17`; `470 InitializeComponent` (11 UI references).

### `weaponPoolCheckedListBox`

Saved: `11111111111111100` / `11111111111111100` / `11111111111111100`.

Direct sites: `350 RandomizeMerchant` `319`; `352 RandomizeInventory` `145`, `16f`, `1bf`, `1ec`, `213`, `247`, `354`; `361 SetDefaultValues` `1b5`, `1e5`; `379 RefreshForceHandgunCheckBox` `25`, `33`, `41`, `4f`, `5d`; `380 RefreshPreventSameWeaponKindCheckBox` `7`; `382 RandomInventoryCheckBoxCheckedChanged` `2d`; `470 InitializeComponent` (11 UI references).

### `attacheCaseSizeComboBox`

Saved: `0` / `0` / `1`.

Direct sites: `352 RandomizeInventory` `d`; `361 SetDefaultValues` `25`; `470 InitializeComponent` (12 UI references).

### `startingWeaponsChanceTrackBar`

Saved: `3` / `3` / `3`.

Direct sites: `352 RandomizeInventory` `73c`; `379 RefreshForceHandgunCheckBox` `d`; `382 RandomInventoryCheckBoxCheckedChanged` `1`; `470 InitializeComponent` (13 UI references).

### `randomInventoryCheckBox`

Saved: `1` / `1` / `1`.

Direct sites: `352 RandomizeInventory` `d6`; `382 RandomInventoryCheckBoxCheckedChanged` `7`, `1d`, `33`; `470 InitializeComponent` (13 UI references).

### `firepowerIncTrackBar`

Saved: `1` / `1` / `1`.

Direct sites: `347 RandomizeWeaponUpgrades` `669`; `402 RandomFirepowerCheckBoxCheckedChanged` `1`; `470 InitializeComponent` (12 UI references).

### `upgradePriceComboBox`

Saved: `0` / `0` / `0`.

Direct sites: `361 SetDefaultValues` `61`; `470 InitializeComponent` (14 UI references).

### `capacityIncTrackBar`

Saved: `1` / `1` / `1`.

Direct sites: `347 RandomizeWeaponUpgrades` `123`; `403 RandomCapacityCheckBoxCheckedChanged` `1`; `468 AlignLabelsToControls` `4e`, `61`; `470 InitializeComponent` (12 UI references).

### `randomCapacityCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Capacity upgrades cap at 250.

Direct sites: `347 RandomizeWeaponUpgrades` `13c`; `403 RandomCapacityCheckBoxCheckedChanged` `7`; `470 InitializeComponent` (14 UI references).

### `randomFirepowerCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Basic Handgun initial firepower is always 1.0 to prevent bugs.  Maximum firepower caps at 99.9. Some weapons can reach this value before their exclusive with a big increment setting.

Direct sites: `347 RandomizeWeaponUpgrades` `64a`; `402 RandomFirepowerCheckBoxCheckedChanged` `7`; `470 InitializeComponent` (14 UI references).

### `ghItemRatio`

Saved: `0` / `0` / `0`.

Direct sites: `348 GetNextGrenadeOrHealingItem` `1`; `361 SetDefaultValues` `6d`; `386 RandomizeMerchantStockCheckBoxCheckedChanged` `17`; `439 languageComboBox_SelectedIndexChanged` `1dc`, `1e8`, `20b`, `237`; `470 InitializeComponent` (13 UI references).

### `newWeaponChanceTrackBar`

Saved: `3` / `3` / `3`.

Direct sites: `350 RandomizeMerchant` `4a5`, `6c5`; `386 RandomizeMerchantStockCheckBoxCheckedChanged` `1`; `468 AlignLabelsToControls` `74`, `87`; `470 InitializeComponent` (12 UI references).

### `attacheCasePriceComboBox`

Saved: `1` / `1` / `2`.

Direct sites: `350 RandomizeMerchant` `c05`; `361 SetDefaultValues` `49`; `401 RandomAttacheCasePriceCheckBoxCheckedChanged` `1`; `470 InitializeComponent` (12 UI references).

### `randomAttacheCasePriceCheckBox`

Saved: `1` / `1` / `1`.

Direct sites: `350 RandomizeMerchant` `ba3`; `401 RandomAttacheCasePriceCheckBoxCheckedChanged` `7`; `470 InitializeComponent` (13 UI references).

### `herbGrenadePriceComboBox`

Saved: `1` / `1` / `1`.

Direct sites: `361 SetDefaultValues` `3d`; `400 RandomHerbGrenadeCheckBoxCheckedChanged` `1`; `470 InitializeComponent` (12 UI references).

### `weaponPriceComboBox`

Saved: `1` / `1` / `2`.

Direct sites: `350 RandomizeMerchant` `924`, `9d4`, `af3`; `361 SetDefaultValues` `31`; `399 RandomWeaponPriceCheckBoxCheckedChanged` `1`; `470 InitializeComponent` (12 UI references).

### `randomHerbGrenadeCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Select to change the price of healing items, scopes, stocks and grenades.

Direct sites: `350 RandomizeMerchant` `a9a`; `400 RandomHerbGrenadeCheckBoxCheckedChanged` `7`; `470 InitializeComponent` (14 UI references).

### `randomWeaponPriceCheckBox`

Saved: `1` / `1` / `1`.

Direct sites: `350 RandomizeMerchant` `7d3`; `399 RandomWeaponPriceCheckBoxCheckedChanged` `7`; `470 InitializeComponent` (13 UI references).

### `randomizeMerchantStockCheckBox`

Saved: `1` / `1` / `1`.

PC tooltip: Check this to swap all items available to buy. Only works on New game mode.

Direct sites: `350 RandomizeMerchant` `19b`; `386 RandomizeMerchantStockCheckBoxCheckedChanged` `7`, `1d`; `470 InitializeComponent` (14 UI references).
