# What the PC randomizer does with enemies (research, 29 Nov 2026)

> **Build B correction:** The NativeAOT/no-method-bodies conclusion below is historical and incorrect for the embedded April 11 Build B application. Its managed method bodies can be inspected; start with the [Build B reference map](pc-build-b-port-map.md) and its enemy pages for the current evidence and limitations.

> **Current-state note (2026-12-09):** this is PC research, not a description
> of every option in the current Android fork. For implemented behaviour and
> known gaps, start with
> `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md`.

Research request: read the PC randomizer folder in this workspace and record what it randomizes
about enemies, appearances and weapons, and what our offline dealer does not yet do.

Primary sources: the files under `Rnd_April_11_B/RE4_PC_Randomizer/` in the workspace, the
extracted UI strings in `.harness/analysis/pc_user_strings.json`, and the earlier decompilation
notes in `port/docs/pc-randomizer-decompile-findings.md`. The PC executable is a 154 MB NativeAOT
binary; its method bodies are native code, so exact per-room eligibility logic is **not**
recovered. Claims below are what the tool's own data files and strings say.

## 1. Folder and files

- `Rnd_April_11_B/RE4_PC_Randomizer/Localization/en_US.txt` — UI labels and tooltips.
- `Profiles/PC/{Default,Hard,Normal}` — saved settings: master enemy toggle, max enemy types per
  room, per-enemy ratios, pool bitmask, HP ranges, drop settings.
- `Tools/ItemRandomizerData/Exclusions.txt` — enemy ID/subID/spawn-flag exclusions and a 17-room
  whitelist. Its own comments name `0x18` merchant, `0x00` no enemy, `0x2A` traps,
  `0x11..0x20 + 0x41/0x44` Ganados/sub-bosses.
- `Tools/ItemRandomizerData/StrictEslOutputs/*.txt` — hex ESL row offsets eligible for enemy drops
  (e.g. `emleon01_0111.txt:1-11` = `0x1400, 0x1440, ...`).
- `.../EnemyKeyItemEntries/r*.txt`, `.../EnemyRegularItemEntries/r*.txt` — ITA line offsets for
  key-item-capable and ordinary enemy drops (97 room files each).
- `.../DefinitiveItaFiles/r111_026.txt` — generated drops; line 1178 comments which enemy offset
  the block belongs to and line 1211 sets `ItemNumber = 0x46`.
- `EslData/*.esl`, `Tools/ItemRandomizerData/YourESLFiles/*.esl` — the 255x32-byte enemy lists.
- `Tools/MDT/`, `Tools/EmUdasFiles/`, `Tools/AEV_Fixes/`, `Tools/NewEnemyBlocks/` — binary
  room/model fixes (named story actors, r101 event, r207 block, em32/em3f modules).
- `Tools/DoorRandomizerData/Return/*.txt` is **door** arrival data, not enemy data.

No readable source code ships with the tool. `.harness/analysis/pc_user_strings.json` holds the
extracted .NET string heap used below.

## 2. Enemy kinds and pool

`en_US.txt:67-68` has the master "Randomize Enemies" switch; `:160-161` describes a **regular
enemy replacement pool** with per-room exceptions to prevent softlocks. The pool stored in
`Profiles/PC/Default:64` is a 27-bit mask. Recovered names (`.harness/analysis/pc_user_strings.json:7028-7112,
4532-4556`) include Villagers, Dr. Salvador + Bella Sisters, Zealots, Garrador, Island Soldiers,
Armored Island Soldiers, JJ, Super Salvador, Colmillo, Gigante, Verdugo, Saddler human form,
Chicken, Walking/Spider Plaga, Krauser (knife/mutated), Bass, bear/wire traps, drone, Mendez first
phase, NPC Salazar, plus restricted entries Novistador, Cow, Armadura, Iron Maiden, Regenerator.

`en_US.txt:47-48` exposes a **max enemy types per room** slider: old limit 3, values above 6 can
be unstable; Novistadors, crows and U3 were disabled at the time. Default profile uses 3, Hard 6.

## 3. Appearance and weapons

The PC tool treats a "variant" as a base enemy plus weapon/plaga flags. Recovered catalogue
(`.harness/analysis/pc_user_strings.json:8992-9184`): "Villager-Regular", "Jacket ganado Chainsaw",
"Hammer Man-Regular", "JJ Plaga", "Super Salvador Mace", "Merchant-dynamite/torch/axe",
"Cosmetic 1..14", "Dynamite F1/F2/T1/T2", "Torch", "Knife 1/2", "Crossbow 1/2", "Gondola RL",
"Axe", "Shield crossbow". `port/docs/pc-randomizer-decompile-findings.md:138-141` records the same
two-layer model.

Appearance controls (`en_US.txt:125-150`): chance of plaga on each Ganado, ballistic helmet for
regular zealots/island Ganados/JJ/Super Salvador, shields for zealots and island Ganados, Hammer
Man replacing military men, Salvador-to-villager and Garrador-to-zealot ratios. Profile values at
`Profiles/PC/Default:56-63`.

HP tab (`en_US.txt:163-274`) gives per-enemy ranges, random enemy health and progressive chapter
scaling. Names for specific substitutions include "Replace first Don José inside house by" and
"Replace Snake inside breakable crates by" (`en_US.txt:58-61`); the MDT paths next to those logs
identify the model files patched.

## 4. Spawns, counts and scripted scenes

- `en_US.txt:42-43` "Hidden scripted enemies spawn early" — waves after cutscenes/events (r101
  bingo, r20b maze) spawn immediately.
- `:34-35` moves enemies near the exit to a safe position in the bingo room; `:37-43` adds extra
  enemies in beta room r324, the Luis cabin and boss fights; `:45` "Add extra enemies to".
- `:52-53` safe cabin enemies exclude Gigante, Regenerator, Iron Maiden and Dr. Salvador so Luis
  cannot be killed.
- `:72-117` per-type spawn chance and population cap for non-Ganado types (Krauser, Salazar,
  Mendez, drones, traps, spiders, robots, Iron Maiden, chickens, cows, Saddler, Verdugo, Gigante,
  regenerators, armaduras, dogs).
- `.harness/analysis/pc_user_strings.json:4328-4380` names explicit boss swaps: r119, r11e,
  r11f, r221, r224.
- `:55-56` "Reroll enemies only" lets a player reseed one problematic area.

## 5. Enemy-held drops

`en_US.txt:375-376` lets randomized enemies drop key items, excluding invincible/no-drop enemies.
`ItaTemplate.txt:1,34,37,39` links a new ITA item block to a hex enemy ESL offset and writes
`ItemNumber`, `Amount`, `AuraType`. `ItaParserLog.txt:6-30,86-88,400-402` records the generated
offsets and merged original drops; extracted strings call aura 7 the regular-enemy drop marker.
The 17-room whitelist in `Exclusions.txt:52-55` is used for the stricter key-item drop set.

## 6. What our offline dealer does not do yet

Compared with `port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyShuffle.java` and
`EnemyRooms.java`:

1. No spawn timing, position, count or extra-enemy changes. Our writer changes only ID, TYPE,
   FLAG, HP and SET and must leave every other byte disc-identical.
2. No named story-actor substitution (Don José, snakes in crates) and no hand-built `EmSetEvent`
   actor dealing.
3. No per-enemy HP range or progressive chapter scaling; HP is fixed per pool member.
4. No population/spawn-chance controls for traps, drones, chickens, cows and other non-Ganado types.
5. No enemy-drop ITA generation pipeline; our item dealer handles existing enemy-held slots only.
6. No user-facing max-types slider; we enforce four module kinds per room and one basic family.
7. Different protection model: PC uses byte-level exclusions and room whitelists; we use
   source-derived room classes, DRIVEN/SPAWN/KEEP/FORCED rows, the four-module budget and the
   parts/heavy caps.

PC-only IDs `0x42/0x44/0x45/0x46` and modules `Em40..Em46` do not exist on our GameCube discs
(`port/docs/enemy-type-randomizer-research.md:157-158,272-274`), so those entries cannot be copied.

## 7. Uncertainty

The exact rules behind `ShouldExcludeEnemy`, `IsEnemyAllowedForCurrentRoomShuffle`,
`GetNonSafeEnemies` and `GetSafeBosses` are native machine code and were not recovered
(`port/docs/pc-randomizer-decompile-findings.md:186-193`). No seed log is present, so specific
per-seed swaps cannot be quoted. This document describes declared and data-visible behaviour.

## 8. Unconventional enemies — GameCube feasibility (29 Nov 2026)

The PC tool has spawn-chance controls for drones, Novistadors, Mendez, spider plagas, chickens,
cows, traps and ground robots (`Localization/en_US.txt:85-95`; `Profiles/PC/Default:18-29`;
`.harness/analysis/pc_user_strings.json:4532-4556,7076-7112`). Its own warning says Novistadors
can crash and are disabled by default (`en_US.txt:47-48`; `pc_user_strings.json:5228`). It never
places key items on drones, traps or NPCs (`en_US.txt:375-376`).

Our GameCube disc:

- **Novistador `0x2D` / em2d:** models and winged type 4 exist (`src/em2d/em2d.cpp:980-1015`,
  `src/t_emlist/t_emlist.cpp:238-243`) and live rows exist in r205/r20a/r21d. Not a pool member;
  needs its own `Air`/`Ceiling` presets and has a known crash history. Out of scope for this pass.
- **Drone-like `0x3A` / em3a:** `src/em3a/em3a.cpp:1-2,144-201,290-313` describes a hovering
  type 2 ("Bomb Robbot"); `em3d` is a support helicopter driven by room scripts
  (`src/em3d/em3d.cpp:1-2,887-922`), not a drone. No live ESL rows to copy and `set` is script-owned.
- **Mendez `0x34`:** id table names `"No.1 Mayor"/"No.2 Salazar"/"Insect Boss"` but
  `src/em34/em34.cpp:204-263` loads models that are not the boss. The real boss is `0x35`
  (`src/em35/em35.cpp:1-3`), locked to r11f by room flags. PC uses an explicit r11F boss swap,
  not a generic pool roll (`pc_user_strings.json:4368`). Correctly absent from our pool.
- **Spider/plaga `0x25`** has live rows; `0x2E` has a module but no live row. Chickens, cows and
  traps are live source rows but are not pool targets. Iron Maiden (`0x36` types 2/3) is already
  a pool member (`EnemyShuffle.java:94-97`).

None of these is part of the approved 19-variant pass. Adding them later would need the same
second options word, a module/parts/sound audit and a scripted-spawn test.
