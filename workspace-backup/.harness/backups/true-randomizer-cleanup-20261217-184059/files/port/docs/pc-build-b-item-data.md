# Build B: item IDs, use rooms and price fields

All 130 item constructions in MethodDef 772. Constructor 768 sets KeyUsedAtRoom; this is a **use** target, not a promise that the item is generated there. Constructor 767 sets a price and a PC offset; zero is preserved, not treated as a real table address. Constructor 769 sets only name and ID. IDs are hexadecimal. References: rows 767–769, 772; for actual placement follow row 260. The two starting-weapon aliases and two collection fields after the constructors are not extra items.

## Key-use descriptors

| Symbol | PC name | ID | Use target | IL |
|---|---|---:|---|---|
| EmblemLeftHalf | Emblem (left half) | A4 | r104 | 08a1 |
| EmblemRightHalf | Emblem (right half) | A5 | r104 | 08ba |
| CampKey | Camp key (left path key) | 8C | r11d | 08f5 |
| OldKey | Old key (right path key) | 8B | r11e | 090e |
| FalseEye | False eye | 3D | r10f | 0924 |
| PlatinumSword | Platinum sword | C4 | r207 | 093d |
| GoldenSword | Golden sword | 80 | r207 | 0956 |
| CastleGateKey | Castle gate key | A7 | r203 | 096f |
| PrisonKey | Prison key | C3 | r201 | 0988 |
| GalleryKey | Gallery key | A3 | r209 | 09d4 |
| MoonstoneLeftHalf | Moonstone (left half) | 69 | r20b | 09ea |
| MoonstoneRightHalf | Moonstone (right half) | 3A | r20b | 0a00 |
| StoneTablet | Stone tablet | 1D | r20e | 0a16 |
| SalazarFamilyInsignia | Salazar family insignia | 0F | r20d | 0a2c |
| Dynamite | Dynamite | 8D | r223 | 0a67 |
| KeyToTheMine | Key to the mine | 7B | r21a | 0a91 |
| StorageRoomCardKey | Storage room card key | 83 | r30c | 0ad2 |
| PantherPiece | Piece of the holy beast Panther | 85 | r31c | 0aeb |
| SerpentPiece | Piece of the holy beast Serpent | 86 | r31c | 0b04 |
| EaglePiece | Piece of the holy beast Eagle | 87 | r31c | 0b1d |
| EmergencyLockKeyCard | Emergency lock card key | 74 | r327 | 0b33 |
| JetSkiKey | Jet Ski key | 88 | r332 | 0b4c |

## Items with price arguments

| Symbol | PC name | ID | Raw price; PC offset | IL |
|---|---|---:|---|---|
| AttacheCaseS | Attache Case S | 7C | 0; 0x0 | 000e |
| AttacheCaseM | Attache Case M | 7D | 2400; 0x81208E | 0029 |
| AttacheCaseL | Attache Case L | 7E | 4000; 0x812088 | 0044 |
| AttacheCaseXL | Attache Case XL | 7F | 7300; 0x812082 | 005f |
| HandgunI | Handgun | 23 | 700; 0x8120EE | 007a |
| PunisherI | Punisher | 21 | 1900; 0x812100 | 0095 |
| Red9I | Red 9 | 25 | 1320; 0x8120F4 | 00b0 |
| BlacktailI | Blacktail | 27 | 2250; 0x812106 | 00cb |
| BrokenButterflyI | Broken Butterfly | 29 | 3200; 0x812112 | 00e6 |
| Killer7I | Killer 7 | 2A | 7070; 0x812118 | 0101 |
| ShotgunI | Shotgun | 2C | 1856; 0x812124 | 011c |
| StrikerI | Striker | 2D | 4012; 0x812130 | 0137 |
| RiotGunI | Riot Gun | 94 | 3032; 0x81212A | 0155 |
| Rifle1I | Rifle | 2E | 1050; 0x812136 | 0170 |
| Rifle2I | Semi-auto Rifle | 2F | 3200; 0x81213C | 018b |
| TMPI | TMP | 30 | 880; 0x812142 | 01a6 |
| MineThrowerI | Mine Thrower | 36 | 2250; 0x812148 | 01c1 |
| RocketLauncherSU_I | Rocket Launcher (Single use) | 35 | 3000; 0x812154 | 01dc |
| MatildaI | Matilda | 03 | 6850; 0x81210C | 01f6 |
| HandCannonI | Handcannon (Balanced) | 37 | 0; 0x81211E | 020d |
| ChicagoTWI | Chicago Typewriter | 34 | 0; 0x0 | 0220 |
| PRLI | PRL 412 | 41 | 0; 0x812166 | 0237 |
| GreenHerb | Green herb | 06 | 100; 0x8121B4 | 024e |
| RedHerb | Red herb | 19 | 200; 0x8121BA | 0269 |
| YellowHerb | Yellow herb | 1C | 600; 0x8121C0 | 0284 |
| GGHerb | GG herb | 12 | 250; 0x8121C6 | 029f |
| GGGHerb | GGG herb | 13 | 400; 0x8121CC | 02ba |
| GRHerb | GR herb | 14 | 400; 0x8121D2 | 02d5 |
| GYRHerb | GYR herb | 15 | 2000; 0x8121E4 | 02f0 |
| GYHerb | GY herb | 16 | 9000; 0x8121D8 | 030b |
| RYHerb | RY herb | A8 | 1000; 0x8121DE | 0329 |
| Egg1 | Chicken egg | 08 | 60; 0x812196 | 0340 |
| Egg2 | Brown egg | 09 | 120; 0x81219C | 0358 |
| Egg3 | Golden egg | 0A | 600; 0x8121A2 | 0373 |
| BlackBass | Bass | 95 | 150; 0x8121A8 | 0391 |
| BigBlackBass | Large Bass | 97 | 460; 0x8121AE | 03af |
| FAS | FAS | 05 | 500; 0x8121EA | 03c9 |
| HandGrenade | Hand grenade | 01 | 400; 0x8120E8 | 03e3 |
| IncendiaryGrenade | Incendiary grenade | 02 | 200; 0x8120E2 | 03fd |
| FlashGrenade | Flash grenade | 0E | 100; 0x8120DC | 0415 |
| Red9Stock | Red 9 stock | 42 | 400; 0x812172 | 0430 |
| TMPStock | TMP stock | 43 | 400; 0x812178 | 044b |
| Rifle1Scope | Rifle scope | 44 | 700; 0x81217E | 0466 |
| Rifle2Scope | SA Rifle scope | 45 | 1000; 0x812184 | 0481 |
| MTScope | Mine Thrower scope | AA | 700; 0x81218A | 049f |
| InfraredScope | Infrared scope | C5 | 2000; 0x812166 | 04bd |
| Silencer | Handgun silencer | 3F | 0; 0x0 | 04d0 |
| RifleAmmo | Rifle ammo | 07 | 0; 0x0 | 04e2 |
| MagnumAmmo | Magnum rounds | 00 | 0; 0x0 | 04f4 |
| MineThrowerAmmo | Dart mines for Mine Thrower | 46 | 0; 0x0 | 0507 |
| TMPAmmo | TMP ammo | 20 | 0; 0x0 | 051a |
| HandgunAmmo | Handgun bullets | 04 | 0; 0x0 | 052c |
| ShotgunShells | Shotgun shells | 18 | 0; 0x0 | 053f |
| HandCannonAmmo | Hand Cannon ammo | 1A | 0; 0x0 | 0552 |
| ChicagoTWAmmo | Chicago TW ammo | 6A | 0; 0x0 | 0565 |
| Vest | Vest | FE | 6000; 0x812166 | 0583 |
| DirtyPearlPendant | Dirty pearl pendant | 89 | 100; 0x81220E | 077a |

## ID-only descriptors

| Symbol | PC name | ID | Additional arguments | IL |
|---|---|---:|---|---|
| Crown | Crown | 9A | — | 0597 |
| CrownJewel | Crown jewel | 9B | — | 05ab |
| CrownInsignia | Crown insignia | 9C | — | 05bf |
| Beerstein | Beerstein | 5E | — | 05d0 |
| GreenCatsEye | Green cats eye (gem) | 5F | — | 05e1 |
| RedCatsEye | Red cats eye | 60 | — | 05f2 |
| YellowCatsEye | Yellow cats eye | 61 | — | 0603 |
| ButterflyLamp | Butterfly lamp | B8 | — | 0617 |
| GreenEye | Green eye | B9 | — | 062b |
| RedEye | Red eye | BA | — | 063f |
| BlueEye | Blue eye | BB | — | 0653 |
| ElegantMask | Elegant mask | C6 | — | 0667 |
| GreenGem | Green gem | C7 | — | 067b |
| RedGem | Red gem | C8 | — | 068f |
| PurpleGem | Purple gem | C9 | — | 06a3 |
| GoldenLynx | Golden lynx | D1 | — | 06b7 |
| GreenStone | Green stone of judgement | D2 | — | 06cb |
| RedStone | Red stone of faith | D3 | — | 06df |
| BlueStone | Blue stone of treason | D4 | — | 06f3 |
| Hourglass1B | Hourglass (0x1B) | 1B | — | 0704 |
| Hourglass96 | Hourglass (0x96) | 96 | — | 0718 |
| Spinel | Spinel | 57 | — | 0729 |
| VelvetBlue | Velvet blue | 56 | — | 073a |
| Emerald | Emerald | A1 | — | 074e |
| PearlPendant | Pearl pendant | 58 | — | 075f |
| BrassPocketWatch | Brass pocket watch | 59 | — | 078b |
| ElegantHeaddress | Elegant headdress | 5A | — | 079c |
| AntiquePipe | Antique pipe | 5B | — | 07ad |
| GoldBangleWithPearls | Gold bangle with pearls | 5C | — | 07be |
| AmberRing | Amber ring | 5D | — | 07cf |
| StaffOfLoyalty | Staff of loyalty | 70 | — | 07e0 |
| Ruby | Ruby | 77 | — | 07f1 |
| ElegantChessboard | Elegant chessboard | 93 | — | 0805 |
| ElegantPerfume | Elegant perfume bottle | 90 | — | 0819 |
| IlluminadosPendant | Illuminados pendant | 98 | — | 082d |
| FullCrown | Salazar family crown | 9F | — | 0841 |
| FullLynx | Lynx with RGB jewels | DB | — | 0855 |
| TreasureBoxS | Treasure box S | 78 | — | 0866 |
| TreasureBoxL | Treasure box L | 79 | — | 0877 |
| GoldBars | Gold bars | 71 | — | 0888 |
| InsigniaKey | Insignia Key | 3B | — | 08cb |
| RoundInsignia | Round insignia | 3C | — | 08dc |
| LionOrnament | Lion ornament | 1E | — | 0999 |
| GoatOrnament | Goat ornament | 1F | — | 09aa |
| SerpentOrnament | Serpent ornament | 39 | — | 09bb |
| KingsGrail | King's grail | 6E | — | 0a3d |
| QueensGrail | Queen's grail | 6F | — | 0a4e |
| StoneOfSacrifice | Stone of sacrifice | 82 | — | 0a7b |
| FreezerCardKey | Freezer card key | 84 | — | 0aa5 |
| WasteDisposalKeyCard | Waste disposal card key | 92 | — | 0ab9 |
| PlagaSample | Plaga Sample | 0C | — | 0b5d |
