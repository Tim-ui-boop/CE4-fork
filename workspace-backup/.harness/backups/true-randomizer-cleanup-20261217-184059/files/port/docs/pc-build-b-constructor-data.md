# Build B: constructor data for CE4 porting

Source: embedded PC assembly. Read MethodDefs 765,774,809 and constructors 764,773,805,807,808 with `python3 .harness/analysis/build_b_reference.py ROW`. Offsets in the weapon/shop table are Windows file offsets (decimal), not GameCube memory addresses. Room declarations alone do not establish an active encounter.

## Room configuration

| Symbol | PC label | Byte24 | Byte25 | Variance | ESL | KeepAnimation argument | Default enemy | Offset restriction | Assignment IL |
|---|---|---|---|---|---|---|---|---|---|
| R100 | R100, Game start | 0 | 1 | Multiple | emleon00.esl | not passed | Villager12 | not passed | 001b |
| R101 | R101, Bingo room/Bingo room after Mendez house | 1 | 1 | Mixed Ganados | emleon00.esl | not passed | Villager15 | not passed | 003b |
| R103 | R103, Farm | 3 | 1 | Multiple | emleon00.esl | not passed | Villager12 | not passed | 005b |
| R106 | R106, The old house | 6 | 1 | Multiple | emleon00.esl | not passed | Villager12 | not passed | 007b |
| R104 | R104, Quarry | 4 | 1 | Multiple | emleon00.esl | not passed | Villager13 | not passed | 009b |
| R107 | R107, Factory | 7 | 1 | Multiple | emleon00.esl | not passed | Villager12 | not passed | 00bb |
| R105 | R105, Chief Mendez House | 5 | 1 | Single | emleon00.esl | not passed | Villager15 | not passed | 00db |
| R102 | R102, Underground passage | 2 | 1 | Single | emleon00.esl | not passed | Merchant18 | not passed | 00fb |
| R108 | R108, Graveyard (Daytime) | 8 | 1 | Multiple | emleon00.esl | not passed | Villager17 | not passed | 011b |
| R109 | R109, Colliseum (Daytime) | 9 | 1 | Multiple | emleon00.esl | not passed | Crow | not passed | 013c |
| R10A | R10A, Swamp (Daytime) | 10 | 1 | Single | emleon00.esl | not passed | Villager12 | not passed | 015d |
| R11B | R11B, Lake save room | 27 | 1 | Single | emleon01.esl | not passed | Wolf | not passed | 017e |
| R11A | R11A, Swamp (Night) | 26 | 1 | Mixed Ganados | emleon01.esl | not passed | Villager12 | not passed | 019f |
| R10C | R10C, Waterfall | 12 | 1 | Multiple | emleon01.esl | not passed | Villager12 | not passed | 01c0 |
| R10E | R10E, Canal (Merchant before Gigante boss) | 14 | 1 | Single | emleon01.esl | not passed | Bat | not passed | 01e1 |
| R119 | R119, Gigante boss fight | 25 | 1 | Multiple | emleon01.esl | not passed | Gigante | not passed | 0202 |
| R118 | R118, Graveyard (night) | 24 | 1 | Multiple | emleon01.esl | not passed | Villager17 | not passed | 0223 |
| R117 | R117, Church (inside) | 23 | 1 | No enemy | emleon01.esl | not passed | Zealot11 | not passed | 0244 |
| R111 | R111, Bingo room (night) | 17 | 1 | Multiple | emleon01.esl | not passed | Villager17 | not passed | 0265 |
| R113 | R113, Farm (night) | 19 | 1 | Multiple | emleon01.esl | not passed | Villager17 | not passed | 0286 |
| R11C | R11C, Luis cabin | 28 | 1 | Multiple | emleon01.esl | 1 | Villager13 | not passed | 02a8 |
| R11E | R11E, Split road, right side | 30 | 1 | Multiple | emleon01.esl | 1 | Gigante | not passed | 02ca |
| R11D | R11D, Split road, left side | 29 | 1 | Mixed Ganados | emleon01.esl | 1 | Villager16 | not passed | 02ec |
| R10F | R10F, Góndola | 15 | 1 | Default | emleon01.esl | 1 | Villager16 | not passed | 030e |
| R11F | R11F, Mendez Barn | 31 | 1 | Boss | emleon01.esl | 1 | Mendez1 | not passed | 0330 |
| R200 | R200, Truck before castle | 0 | 2 | Single | emleon01.esl | not passed | Villager12 | not passed | 0350 |
| R202 | R202, Siege area | 2 | 2 | Mixed Ganados | emleon02.esl | 1 | Zealot11 | not passed | 0371 |
| R207 | R207, Swords room | 7 | 2 | No enemy | emleon02.esl | not passed | Zealot11 | not passed | 0391 |
| R203 | R203, Castle gate | 3 | 2 | Multiple | emleon02.esl | not passed | Zealot11 | not passed | 03b1 |
| R201 | R201, Hall/Garrador 1 | 1 | 2 | Mixed Ganados | emleon02.esl | 1 | Zealot1B | not passed | 03d2 |
| R208 | R208, Water hall | 8 | 2 | Multiple | emleon02.esl | 1 | Zealot1A | 96, 5504, 736, 768 | 0421 |
| R205 | R205, Prison/Novis 1 | 5 | 2 | Mixed Ganados | emleon03.esl | not passed | NovistadorA | not passed | 0441 |
| R204_B | R204, Main corridor (after prison) | 4 | 2 | Mixed Ganados | emleon03.esl | 1 | Zealot14 | not passed | 0462 |
| R209 | R209, Reception room | 9 | 2 | Multiple | emleon03.esl | not passed | Zealot1A | not passed | 0483 |
| R20A | R20A, Hallway | 10 | 2 | Mixed Ganados | emleon03.esl | not passed | Crow | not passed | 04a4 |
| R20B_A | R20B, Maze | 11 | 2 | Multiple | emleon03.esl | not passed | Wolf | not passed | 04c5 |
| R20C_A | R20C, Gallery 1/Dining room | 12 | 2 | Multiple | emleon03.esl | 1 | Zealot1B | not passed | 04e7 |
| R20F | R20F, Gallery 2/Bridge | 15 | 2 | Multiple | emleon03.esl | not passed | Zealot14 | not passed | 0508 |
| R206 | R206, Main Hall/Save Ashley | 6 | 2 | Mixed Ganados | emleon03.esl | 1 | Zealot11 | not passed | 0529 |
| R20D | R20D, Ashley section 1 | 13 | 2 | Single | emleon03.esl | not passed | Zealot19 | not passed | 054a |
| R20E | R20E, Ashley section 2 | 14 | 2 | No enemy | emleon03.esl | not passed | Armadura | not passed | 056b |
| R20C_B | R20C, Gallery 1/Dining room (after Ashley rescue) | 12 | 2 | Multiple | emleon04.esl | not passed | Zealot1B | not passed | 058c |
| R20B_B | R20B, Maze (after Ashley rescue) | 11 | 2 | Mixed Ganados | emleon04.esl | not passed | Wolf | not passed | 05ad |
| R222 | R222, Dragons' room | 34 | 2 | Default | emleon04.esl | 1 | Zealot11 | not passed | 05cf |
| R211 | R211, Main hall | 17 | 2 | Multiple | emleon04.esl | 1 | Zealot14 | not passed | 05f1 |
| R212 | R212, Armoury | 18 | 2 | Single | emleon04.esl | 1 | Zealot11 | not passed | 0613 |
| R216 | R216, Armor room | 22 | 2 | Multiple | emleon04.esl | not passed | Armadura | not passed | 0634 |
| R213 | R213, Novistador nest | 19 | 2 | Multiple | emleon04.esl | not passed | NovistadorB | not passed | 0655 |
| R214 | R214, Clock tower, outside | 20 | 2 | Single | emleon04.esl | 1 | Zealot14 | not passed | 0677 |
| R217 | R217, Clock tower, inside | 23 | 2 | Multiple | emleon04.esl | not passed | Zealot11 | not passed | 0698 |
| R218 | R218, Gatekeeper (double Garrador room) | 24 | 2 | Bosses | emleon04.esl | 1 | Zealot1C | not passed | 06ba |
| R229 | R229, Spike pit | 41 | 2 | Single | emleon05.esl | not passed | Bat | not passed | 06db |
| R221 | R221, Novistador boss (Verdugo boss fight) | 33 | 2 | Multiple | emleon05.esl | not passed | Verdugo | not passed | 06fc |
| R223 | R223, Mine shaft | 35 | 2 | Multiple | emleon05.esl | not passed | Villager16 | not passed | 071d |
| R224 | R224, El Gigante lava arena (double Gigante boss fight) | 36 | 2 | Single | emleon05.esl | 1 | ChainedGigante | 6432 | 074f |
| R21D | R21D, Novistador ravine (Novis 3) | 29 | 2 | Multiple | emleon05.esl | not passed | NovistadorB | not passed | 0770 |
| R225 | R225, Dungeon entrance (Ruins) | 37 | 2 | Multiple | emleon05.esl | not passed | Villager13 | not passed | 0791 |
| R21A | R21A, Dungeon A | 26 | 2 | Multiple | emleon05.esl | not passed | Villager15 | not passed | 07b2 |
| R21B | R21B, Minecart ride | 27 | 2 | Mixed Ganados | emleon05.esl | 1 | Villager15 | not passed | 07d4 |
| R226 | R226, Cathedral | 38 | 2 | Multiple | emleon05.esl | not passed | Zealot11 | not passed | 07f5 |
| R227 | R227, Tower | 39 | 2 | Mixed Ganados | emleon05.esl | 1 | Zealot14 | not passed | 0817 |
| R228 | R228, Salazar fight | 40 | 2 | Mixed Ganados | emleon05.esl | not passed | GroundPlaga | not passed | 0838 |
| R300 | R300, Island | 0 | 3 | Single | emleon06.esl | not passed | IslandGanado1D | not passed | 0858 |
| R301 | R301, Second Island level | 1 | 3 | Single | emleon06.esl | not passed | IslandGanado1E | not passed | 0878 |
| R303 | R303, Prison kitchen | 3 | 3 | Mixed Ganados | emleon06.esl | 1 | IslandGanado1E | not passed | 0899 |
| R304 | R304, Cellar/Merchant area | 4 | 3 | Single | emleon06.esl | not passed | IslandGanado1F | not passed | 08b9 |
| R305 | R305, Locker room | 5 | 3 | Default | emleon06.esl | 1 | IslandGanado1E | not passed | 08da |
| R306 | R306, Main hall | 6 | 3 | Multiple | emleon06.esl | not passed | Regenerator | not passed | 08fa |
| R308 | R308, Cryo storage | 8 | 3 | Multiple | emleon06.esl | not passed | Regenerator | not passed | 091a |
| R30B | R30B, Garbage room | 11 | 3 | Mixed Ganados | emleon06.esl | 1 | IslandGanado1F | not passed | 093c |
| R30C | R30C, Electrical room (Ashley cell) | 12 | 3 | Multiple | emleon06.esl | not passed | IslandGanado1F | not passed | 095d |
| R30E | R30E, Reading room | 14 | 3 | Multiple | emleon06.esl | not passed | IslandGanado1E | not passed | 097e |
| R309 | R309, Lab | 9 | 3 | Multiple | emleon06.esl | not passed | IronMaiden | not passed | 099f |
| R30A | R30A, Communication tower | 10 | 3 | Default | emleon06.esl | not passed | Crow | not passed | 09c0 |
| R310 | R310, Garbage bottom room | 16 | 3 | Multiple | emleon06.esl | not passed | IronMaiden | not passed | 09e1 |
| R311 | R311, Cooling system (wrecking ball) | 17 | 3 | Mixed Ganados | emleon06.esl | 1 | IslandGanado1F | not passed | 0a03 |
| R30D | R30D, Employee area (before truck) | 13 | 3 | Multiple | emleon06.esl | not passed | Regenerator | not passed | 0a24 |
| R30F | R30F, Truck room | 15 | 3 | Mixed Ganados | emleon06.esl | 1 | IslandGanado1F | not passed | 0a46 |
| R316 | R316, Chapel | 22 | 3 | Multiple | emleon07.esl | not passed | IslandGanado1E | not passed | 0a67 |
| R31B | R31B, U3 | 27 | 3 | Multiple | emleon07.esl | not passed | BearTrap | not passed | 0a88 |
| R31D | R31D, Pass through | 29 | 3 | Single | emleon07.esl | 1 | IslandGanado1E | not passed | 0aaa |
| R31C | R31C, Krauser fight | 28 | 3 | Single | emleon07.esl | not passed | Drone | not passed | 0acb |
| R320 | R320, Complex (Mike area) | 32 | 3 | Mixed Ganados | emleon07.esl | 1 | IslandGanado1D | not passed | 0aed |
| R321 | R321, Mike cutscene | 33 | 3 | Multiple | emleon07.esl | not passed | IslandGanado1F | not passed | 0b0e |
| R326 | R326, Prison | 38 | 3 | Multiple | emleon07.esl | not passed | Regenerator | not passed | 0b2f |
| R327 | R327, Courtyard (War room) | 39 | 3 | Default | emleon07.esl | not passed | IslandGanado1D | not passed | 0b50 |
| R330 | R330, Leon electric chair | 48 | 3 | Multiple | emleon07.esl | not passed | IslandGanado1F | not passed | 0b71 |
| R332 | R332, Saddler fight | 50 | 3 | Multiple | emleon07.esl | not passed | NoEnemy | not passed | 0b92 |
| R324 | R324, Beta room A - Siege Tower | 36 | 3 | Single | emleon07.esl | not passed | NoEnemy | not passed | 0bb3 |
| R328 | R328, Beta room B - Unfinished area | 40 | 3 | No enemy | emleon07.esl | not passed | Zealot1C | not passed | 0bd4 |
| R400 | R400, Mercenaries - Pueblo | 0 | 4 | Mercenaries | omake01.esl | not passed | Villager16 | not passed | 0bf4 |
| R402 | R402, Mercenaries - Castle | 2 | 4 | Mercenaries | omake01.esl | not passed | Zealot1C | not passed | 0c14 |
| R403 | R403, Mercenaries - Island map | 3 | 4 | Mercenaries | omake02.esl | not passed | IslandGanado1D | not passed | 0c34 |
| R404 | R404, Mercenaries - Water map | 4 | 4 | Mercenaries | omake02.esl | not passed | IslandGanado20 | not passed | 0c54 |

## Shop records

| Symbol | PC file offset | Label | Slots | Assignment IL |
|---|---|---|---|---|
| A_R104 | 8461464 | A_R104 | 5 | 0010 |
| B_R102 | 8461512 | B_R102 | 6 | 0025 |
| C | 8461568 | C | 1 | 003a |
| D | 8461584 | D | 1 | 004f |
| E | 8461600 | E | 1 | 0064 |
| F_R112 | 8461616 | F_R112 | 3 | 0079 |
| G | 8461648 | G | 1 | 008e |
| H | 8461664 | H | 1 | 00a3 |
| I | 8461680 | I | 1 | 00b8 |
| J | 8461696 | J | 1 | 00cd |
| K_R200 | 8461712 | K_R200 | 19 | 00e3 |
| L | 8461872 | L | 1 | 00f8 |
| M_R20F | 8461888 | M_R20F | 2 | 010d |
| N | 8461912 | N | 2 | 0122 |
| O | 8461936 | O | 1 | 0137 |
| P_R301 | 8461952 | P_R301 | 21 | 014d |
| Q | 8462128 | Q | 2 | 0162 |

## Weapon table

| Symbol | PC name | Item ID | Price | Capacity offset | Firepower offset | Initial capacity | Capacity steps | Capacity scale | Initial firepower | Firepower steps | Firepower scale | Assignment IL |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Handgun | Handgun | 35 | 700 | 7477856 | 8381776 | 7 | 6 | 2 | 1 | 7 | 0.60000002 | 0029 |
| Punisher | Punisher | 33 | 1900 | 7477966 | 8381748 | 5 | 6 | 2 | 0.80000001 | 7 | 0.69999999 | 0057 |
| Red9 | Red 9 | 37 | 1320 | 7477900 | 8381804 | 5 | 6 | 2 | 1 | 7 | 0.89999998 | 0085 |
| Blacktail | Blacktail | 39 | 1320 | 7478010 | 8381832 | 14 | 6 | 3 | 0.89999998 | 7 | 0.80000001 | 00b4 |
| BrokenButterfly | B. Butterfly | 41 | 3200 | 7478032 | 8381860 | 2 | 4 | 2 | 6 | 7 | 2.5 | 00e2 |
| Killer7 | Killer 7 | 42 | 7070 | 7478318 | 8381888 | 2 | 3 | 2 | 7.6999998 | 3 | 6 | 0110 |
| Shotgun | Shotgun | 44 | 1856 | 7478054 | 8381916 | 1 | 6 | 2 | 1.2 | 7 | 1.2 | 013e |
| RiotGun | Riot Gun | 148 | 3032 | 7478626 | 8382644 | 1 | 6 | 2 | 2.5 | 7 | 2.5 | 016f |
| Striker | Striker | 45 | 4012 | 7478076 | 8381944 | 1 | 7 | 2 | 1.2 | 6 | 1.2 | 019d |
| Rifle1 | Rifle | 46 | 1050 | 7478098 | 8381972 | 2 | 6 | 3 | 2.5 | 7 | 3.5 | 01cb |
| Rifle2 | S.A. Rifle | 47 | 3200 | 7478164 | 8382000 | 2 | 6 | 3 | 1.5 | 6 | 1.6 | 01f9 |
| TMP | TMP | 48 | 880 | 7478230 | 8382028 | 5 | 6 | 5 | 0.1 | 7 | 0.30000001 | 0227 |
| MineThrower | Mine Thrower | 54 | 480 | 7478274 | 0 | 5 | 3 | 5 | 0 | 0 | 0 | 0251 |
| Matilda | Matilda | 3 | 6850 | 7477944 | 8382196 | 6 | 7 | 3 | 0.80000001 | 6 | 0.40000001 | 027e |
| ChicagoTW | Chicago TW | 52 | 0 | 7478340 | 8382056 | 10 | 6 | 3 | 0.5 | 7 | 0.40000001 | 02a9 |
| HandCannon | Hand Cannon | 55 | 0 | 7478428 | 8382140 | 2 | 7 | 2 | 6 | 7 | 4 | 02d3 |

## Enemy descriptor and variant bindings

Literal constructor inputs in evaluation order. Brackets denote ordered lists, not sets; symbols prefixed with @ reference another descriptor. Constructor row is decimal, assignment offset is hexadecimal. No PC executable or asset copied.

| Descriptor | Constructor row | Inputs | Assignment IL |
|---|---:|---|---|
| `Villager12` | 801 | `['Villager 12', 'Villager (regular)', 18, [1, 3, 4], '@VillagerRegular']` | 0030 |
| `Villager13` | 801 | `['Villager 13', 'Villager 13 (regular)', 19, [1, 3, 4], '@VillagerRegular']` | 0065 |
| `Villager15` | 801 | `['Villager 15', 'Villager 15 or Dr.Salvador', 21, [3, 4, 11], '@VillagerRegular']` | 009b |
| `Villager16` | 801 | `['Villager 16', 'Villager or Dr.Salvador', 22, [2, 3, 11], '@VillagerRegular']` | 00d1 |
| `Villager17` | 801 | `['Villager 17', 'Villager 17 (regular)', 23, [0, 1, 3, 12], '@VillagerRegular']` | 010e |
| `Em40` | 801 | `['Em 40', 'Em40', 64, [0, 1, 2, 3, 7, 8, 7, 8, 11, 12], '@Em4041']` | 0176 |
| `Em41` | 801 | `['Em 41', 'Em41', 65, [0, 1, 2, 3, 7, 8, 7, 8, 11, 12], '@Em4041']` | 01de |
| `Villager42` | 801 | `['Villager 42', 'Em42', 66, [1, 3, 11, 12], '@VillagerRegular']` | 021c |
| `Villager44` | 801 | `['Villager 44', 'Villager or Leon Jacket Ganado', 68, [0, 4, 11, 26], '@VillagerRegular']` | 025a |
| `Villager45` | 801 | `['Villager 45', 'Em45', 69, [0, 1, 2, 3, 11, 12], '@VillagerRegular']` | 02a6 |
| `Villager46` | 801 | `['Villager 46', 'Em46', 70, [2, 3, 4, 11], '@VillagerRegular']` | 02e3 |
| `Zealot11` | 801 | `['Cultists 11', 'Zealots 11', 17, [7, 8], '@ZealotRegular']` | 0311 |
| `Zealot14` | 801 | `['Cultists 14', 'Zealots 14', 20, [7, 8], '@ZealotRegular']` | 033f |
| `Zealot19` | 801 | `['Cultists 19', 'Zealots 19', 25, [7], '@ZealotRegular']` | 0366 |
| `Zealot1A` | 801 | `['Cultists 1A', 'Zealots 1A', 26, [7, 8, 9], '@ZealotRegular']` | 039c |
| `Zealot1B` | 801 | `['Cultists 1B', 'Zealots 1B or Garrador', 27, [7], '@ZealotRegular']` | 03c3 |
| `Zealot1C` | 801 | `['Cultists 1C', 'Zealots 1C or Garrador', 28, [7, 9], '@ZealotRegular']` | 03f2 |
| `ZealotAA` | 801 | `['Cultists AA', 'Cultists AA', 170, [7], '@ZealotRegular']` | 041c |
| `IslandGanado1D` | 801 | `['Military 1D', 'Military men or JJ', 29, [14, 15], '@IslandGanadoRegular']` | 044c |
| `IslandGanado1E` | 801 | `['Military 1E', 'Military men 1E (regular)', 30, [14, 23], '@IslandGanadoRegular']` | 047c |
| `IslandGanado1F` | 801 | `['Military 1F', 'Military men or Armored Soldier', 31, [14, 15], '@IslandGanadoRegular']` | 04ac |
| `IslandGanado20` | 801 | `['Military 20', 'Military men or Super Salvador', 32, [14, 15], '@IslandGanadoRegular']` | 04dc |
| `CustomEnemy` | 801 | `['Custom', 'Custom enemy', 0, [0], '@Default']` | 0502 |
| `GondolaMix` | 801 | `['Gondola Mix', 'Gondola enemy group', 30, [6, 14, 15, 16, 17], '@IslandGanadoRegular']` | 0549 |
| `JJ` | 801 | `['JJ', 'JJ', 29, [2], '@JJNormal']` | 0570 |
| `Garrador` | 801 | `['Garrador', 'Garrador', 28, [10], '@Garrador']` | 0598 |
| `Ashley` | 802 | `['Ashley', 3, [0], '@Default', 1]` | 05ba |
| `Luis` | 802 | `['Luis', 4, [0], '@Default', 1]` | 05dc |
| `Merchant18` | 802 | `['Merchant 18', 24, [6], '@Default', 1]` | 05ff |
| `MerchantE` | 802 | `['Merchant (enemy)', 30, [6], '@MerchantAxe', 255]` | 0626 |
| `Wolf` | 802 | `['Wolf', 34, [0], '@Default', 5]` | 0649 |
| `Crow` | 802 | `['Crow', 35, [0], '@Default', 5]` | 066c |
| `Snake` | 802 | `['Snake', 36, [0], '@ParasiteSnakeDefault', 5]` | 068f |
| `GroundPlaga` | 802 | `['Ground Plaga', 37, [0], '@ParasiteSnakeDefault', 5]` | 06b2 |
| `Cow` | 802 | `['Cow', 38, [0, 1], '@Default', 5]` | 06dc |
| `Bass` | 802 | `['Black Bass', 39, [0, 1], '@Default', 5]` | 0706 |
| `Chicken` | 802 | `['Chicken', 40, [0, 1], '@Default', 3]` | 0730 |
| `Bat` | 802 | `['Bat', 41, [0], '@Default', 5]` | 0753 |
| `BearTrap` | 802 | `['Bear Trap', 42, [0], '@Default', 3]` | 0776 |
| `WireTrap` | 802 | `['Wire Trap', 42, [2], '@Default', 3]` | 0799 |
| `Gigante` | 802 | `['Gigante', 43, [0], '@Default', 1]` | 07bc |
| `MaskedGigante` | 802 | `['Masked Gigante', 43, [1], '@GiganteBoss', 1]` | 07df |
| `ChainedGigante` | 802 | `['Chained Gigante', 43, [3], '@GiganteBoss', 1]` | 0802 |
| `Verdugo` | 802 | `['Verdugo', 44, [0], '@Default', 1]` | 0825 |
| `NovistadorA` | 803 | `['Novistador (Normal)', 45, [0], '@Default', 5, 1]` | 0849 |
| `NovistadorB` | 803 | `['Novistador (Flying)', 45, [4], '@NovistadorFlying', 5, 1]` | 086d |
| `U3` | 802 | `['U3', 50, [0], '@Default', 1]` | 0890 |
| `NPCSalazar` | 802 | `['NPC Salazar', 52, [1], '@Default', 2]` | 08b3 |
| `Mendez1` | 802 | `['Mendez 1', 53, [0], '@Default', 1]` | 08d6 |
| `Regenerator` | 802 | `['Regenerator', 54, [0], '@Default', 3]` | 08f9 |
| `IronMaiden` | 802 | `['Iron Maiden', 54, [2], '@IronMaiden', 2]` | 091c |
| `KrauserKnife` | 802 | `['Krauser (knife)', 57, [1], '@KrauserKnife', 1]` | 093f |
| `KrauserMutated` | 802 | `['Krauser (mutated)', 57, [2], '@KrauserMutated', 1]` | 0962 |
| `Drone` | 802 | `['Drone', 58, [0], '@Default', 5]` | 0985 |
| `GroundRobot` | 802 | `['Ground robot', 58, [2], '@GroundRobot', 6]` | 09a8 |
| `Armadura` | 802 | `['Armadura', 60, [0, 1], '@Default', 10]` | 09d3 |
| `Saddler_SW` | 802 | `['Saddler SW', 63, [0], '@Default', 1]` | 09f6 |
| `NoEnemy` | 802 | `['No enemy', 0, [0], '@Default', 255]` | 0a1c |
| `DeadEnemy` | 802 | `['Dead enemy', 29, [0], '@DeadGanado', 255]` | 0a43 |

## Variant constructor arguments

Literal constructor inputs in evaluation order. Brackets denote ordered lists, not sets; symbols prefixed with @ reference another descriptor. Constructor row is decimal, assignment offset is hexadecimal. No PC executable or asset copied.

| Descriptor | Constructor row | Inputs | Assignment IL |
|---|---:|---|---|
| `Em4041` | 798 | `['Em4041', [0, 0, 0, 0, 0, 0]]` | 0039 |
| `VillagerRegular` | 798 | `['Villager-Regular', [3, 0, 0, 0, 0, 0]]` | 0077 |
| `JacketGanadoRegular` | 798 | `['Jacket ganado-Regular', [26, 0, 0, 0, 0, 0]]` | 00b6 |
| `Chainsaw` | 798 | `['Salvador/Bella Sister', [2, 0, 0, 0, 0, 16]]` | 00f5 |
| `JacketGanadoChainsaw` | 798 | `['Jacket ganado Chainsaw', [26, 0, 0, 0, 0, 16]]` | 0135 |
| `ZealotRegular` | 798 | `['Cultists-Regular', [7, 0, 0, 0, 0, 0]]` | 0173 |
| `IslandGanadoRegular` | 798 | `['Island ganado-Regular', [14, 0, 0, 0, 0, 0]]` | 01b2 |
| `Garrador` | 798 | `['Garrador', [10, 0, 0, 0, 0, 0]]` | 01f1 |
| `ArmoredGarrador` | 798 | `['Armored Garrador', [13, 0, 0, 0, 0, 0]]` | 0230 |
| `ArmoredManRegular` | 798 | `['Hammer Man-Regular', [24, 0, 0, 0, 0, 0]]` | 026f |
| `JJNormal` | 798 | `['JJ', [2, 0, 0, 0, 0, 0]]` | 02ad |
| `JJPlaga` | 798 | `['JJ Plaga', [2, 48, 0, 0, 0, 0]]` | 02ec |
| `SuperSalvador` | 798 | `['Super Salvador', [22, 0, 0, 0, 0, 0]]` | 032b |
| `SuperSalvadorPlaga` | 798 | `['Super Salvador Plaga', [22, 48, 0, 0, 0, 0]]` | 036b |
| `SuperSalvadorMace` | 798 | `['Super Salvador Mace', [22, 0, 8, 12, 0, 0]]` | 03ab |
| `SuperSalvadorPlagaMace` | 798 | `['Super Salvador Plaga + Mace', [22, 48, 8, 12, 0, 0]]` | 03ec |
| `MerchantDynamite` | 798 | `['Merchant-dynamite', [6, 36, 0, 36, 3, 0]]` | 042c |
| `MerchantTorch` | 798 | `['Merchant-torch', [6, 35, 0, 8, 32, 0]]` | 046c |
| `MerchantAxe` | 798 | `['Merchant-axe', [6, 45, 0, 36, 1, 32]]` | 04ad |
| `Default` | 798 | `['', [0, 0, 0, 0, 0, 0]]` | 04eb |
| `GroundRobot` | 798 | `['', [2, 0, 0, 0, 0, 0]]` | 0529 |
| `NovistadorFlying` | 798 | `['', [4, 1, 0, 0, 0, 0]]` | 0567 |
| `GiganteBoss` | 798 | `['', [1, 3, 0, 0, 0, 0]]` | 05a5 |
| `ArmaduraAggressive` | 798 | `['', [0, 1, 0, 0, 0, 0]]` | 05e3 |
| `ParasiteSnakeDefault` | 798 | `['', [0, 1, 0, 0, 0, 0]]` | 0621 |
| `IronMaiden` | 798 | `['', [2, 0, 0, 0, 0, 0]]` | 065f |
| `KrauserKnife` | 798 | `['', [1, 1, 0, 0, 0, 0]]` | 069d |
| `KrauserMutated` | 798 | `['', [2, 1, 0, 0, 0, 0]]` | 06db |
| `DeadGanado` | 798 | `['', [0, 63, 0, 0, 0, 0]]` | 071a |
| `Cosmetic1` | 798 | `['Cosmetic 1', [0, 0, 0, 4, 0]]` | 0751 |
| `Cosmetic2` | 798 | `['Cosmetic 2', [0, 0, 0, 8, 0]]` | 0788 |
| `Cosmetic3` | 798 | `['Cosmetic 3', [0, 0, 0, 32, 0]]` | 07c0 |
| `Cosmetic4` | 798 | `['Cosmetic 4', [0, 2, 0, 4, 0]]` | 07f7 |
| `Cosmetic5` | 798 | `['Cosmetic 5', [0, 2, 0, 128, 0]]` | 0832 |
| `Cosmetic7` | 798 | `['Cosmetic 7', [0, 0, 16, 0, 0]]` | 086a |
| `Cosmetic8` | 798 | `['Cosmetic 8', [0, 2, 64, 0, 0]]` | 08a2 |
| `Cosmetic9` | 798 | `['Cosmetic 9', [0, 0, 16, 0, 0]]` | 08da |
| `Cosmetic10` | 798 | `['Cosmetic 10', [0, 0, 16, 4, 0]]` | 0912 |
| `Cosmetic11` | 798 | `['Cosmetic 11', [0, 2, 0, 0, 0]]` | 0949 |
| `Cosmetic12M` | 798 | `['Cosmetic 12', [0, 0, 1, 0, 0]]` | 0980 |
| `Cosmetic13M` | 798 | `['Cosmetic 13', [0, 0, 1, 4, 0]]` | 09b7 |
| `Cosmetic14M` | 798 | `['Cosmetic 14', [0, 0, 1, 128, 0]]` | 09f2 |
| `Cosmetic6V` | 798 | `['Cosmetic 6', [0, 0, 2, 0, 0]]` | 0a29 |
| `DynamiteFollow1` | 798 | `['Dynamite F1', [34, 0, 0, 2, 1]]` | 0a61 |
| `DynamiteFollow2` | 798 | `['Dynamite F2', [34, 0, 1, 6, 1]]` | 0a99 |
| `DynamiteThrow1` | 798 | `['Dynamite T1', [36, 0, 0, 35, 1]]` | 0ad2 |
| `DynamiteThrow2` | 798 | `['Dynamite T2', [36, 0, 1, 39, 1]]` | 0b0b |
| `DynamiteCrouch1` | 799 | `['Dynamite Cr1', [43, 16, 36, 7, 1], 1, 3]` | 0b47 |
| `DynamiteCrouch2` | 799 | `['Dynamite Cr2', [43, 16, 36, 11, 1], 1, 3]` | 0b84 |
| `TorchBlowMace1` | 798 | `['Torch B/Mace1', [0, 0, 8, 8, 1]]` | 0bbb |
| `TorchBlowMace2` | 798 | `['Torch B/Mace2', [0, 0, 8, 32, 1]]` | 0bf3 |
| `TorchHit1` | 798 | `['Torch H1', [0, 0, 24, 8, 1]]` | 0c2b |
| `TorchHit2` | 798 | `['Torch H2', [0, 0, 24, 32, 1]]` | 0c64 |
| `Knife1` | 798 | `['Knife 1', [0, 0, 96, 32, 1]]` | 0c9d |
| `Knife2` | 798 | `['Knife 2', [0, 0, 119, 4, 1]]` | 0cd5 |
| `Crossbow1` | 798 | `['Crossbow 1', [0, 2, 128, 4, 1]]` | 0d10 |
| `Crossbow2` | 798 | `['Crossbow 2', [0, 2, 128, 8, 1]]` | 0d4b |
| `GondolaRL` | 798 | `['Gondola RL', [0, 112, 0, 0, 64]]` | 0d84 |
| `GondolaAxe` | 798 | `['Gondola Axe', [45, 80, 32, 65, 9]]` | 0dc0 |
| `GondolaShieldCrossbow` | 798 | `['Gondola Shield crossbow', [0, 0, 128, 96, 129]]` | 0e00 |
| `GondolaShield` | 798 | `['Gondola Shield', [0, 0, 2, 0, 129]]` | 0e3b |
| `GondolaDynamite` | 798 | `['Gondola Dynamite', [45, 112, 32, 7, 0]]` | 0e75 |
| `GondolaCrossbow` | 798 | `['Gondola Crossbow', [0, 2, 128, 8, 1]]` | 0eb0 |
