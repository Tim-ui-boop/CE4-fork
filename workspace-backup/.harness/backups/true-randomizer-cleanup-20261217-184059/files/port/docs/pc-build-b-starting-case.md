# April 11 Build B: starting case and loadout

Evidence: `MainForm.RandomizeInventory`, MethodDef 352. Offsets below are IL offsets, not addresses to patch in CE4. To inspect without running the PC tool: `python3 .harness/analysis/build_b_reference.py 352`. `Next(a,b)` includes `a` and excludes `b`.

## Case selection is separate from item selection

The case switch and item-ID write run **before** the inventory checkbox at 00D5. Index 0 draws `Next(1,100)`: rolls 1–49 select M, 50–98 L, 99 XL. S is impossible in this random branch. Probabilities are therefore 49/99, 49/99 and 1/99, not 50/49/1 percent. Indices 1–4 set S/M/L/XL respectively without this draw. An out-of-range index preserves the incoming case reference. This describes a call to 352, not a claim the caller invokes it with every configuration.

## The 17 saved weapon switches

The profile mask indexes `AllWeapons` from left to right, starting at zero. MethodDef 772, IL 0B7C–0C41, builds this list in the following order:

| Index | PC item | Index | PC item |
|---:|---|---:|---|
| 0 | Handgun | 9 | Semi-auto Rifle |
| 1 | Punisher | 10 | Mine Thrower |
| 2 | Red 9 | 11 | TMP |
| 3 | Blacktail | 12 | Matilda |
| 4 | Broken Butterfly | 13 | RocketLauncherSU_I |
| 5 | Killer 7 | 14 | Chicago Typewriter |
| 6 | Shotgun | 15 | Hand Cannon |
| 7 | Striker | 16 | PRL |
| 8 | Rifle | 17 | Riot Gun (internal; no saved bit) |

Default, Normal and Hard all save `11111111111111100`: positions 0–14 on, 15–16 off. No shipped profile here has an eighteenth bit for the Riot Gun. Do not shift the indices to fit a GameCube weapon list: doing that can select the wrong weapon even when the persisted mask matches exactly.

## Building and drawing the pools

- At 00F0–0137 the supply list order is Egg1, Egg2, Egg3, flash, hand, incendiary. The early pick at 02A1 is `Next(0,2)`, so it cannot pick the third egg or any grenade. Later picks from the same list can use its full count. These names are executable symbols, not assumed GameCube item IDs.
- At 0138–017E each checked UI index contributes `AllWeapons[index]` in UI order. If that pool contains Matilda, Handcannon, or Chicago Typewriter, the NG+ upgrade helper runs **before the weapon roll**, not only if the gun is selected (0180–01AD).
- For forced-handgun mode the first pool contains checked indices 0–3 plus Matilda if index 12 is checked. Its companion pool uses checked indices 4–11 and 13 up to, but excluding, `AllWeapons.Count-1` (01B2–027C). Do not equate “not a handgun” to a plain complement of the first pool.
- With forced handgun on and its subpool nonempty, choose one uniformly and remove it from that subpool. If the handgun subpool is empty the code at 0312 instead selects from the main list, then removes the selection from both main and companion lists. If *everything* is unchecked on this branch, there is no empty-list guard before indexed access. The instructions predict an out-of-range access if this state reaches 352; whether the normal UI prevents it or a caller catches it has not been established. CE4 should refuse safely rather than deliberately reproducing a crash.
- With forced handgun off, 0344 calls `Next(0,main.Count)` **before** checking the UI checked count. For zero checked entries it assigns Egg3 instead of indexing the list. Thus “empty pool always gives an egg” is incorrect. The prevent-same-kind branch starts at 0378 on this unforced path; the earlier forced paths jump past it.

## The second slot is not the CE4 chance table

IL 0732–0773 draws `Next(0,5)` regardless of slider value. Slider 0 always declines; 1 accepts roll 0 only (20%); 2 accepts rolls 1–4 (80%); the switch default accepts all rolls (100%). On acceptance use the remaining main pool or, in forced-handgun mode, its companion pool. If that selected pool is empty, **insert Egg2** before drawing. On decline, draw a supply from the six-entry list. These branches write the same slot, not two independent gifts. IL 0830 and 089E then call `SelectItemReplacement` separately with the first and second output references; the item and quantity writes are distinct.

CE4's `BriefcaseShuffle.java` declares `CHANCE_PCT = {0,15,30,45,60,75}`. Do not reuse that array to claim equivalence to the PC second-slot switch. Conversely, inventory fit checks and safe empty-pool handling are valuable CE4 protections and should be tested independently of PC roll parity.

Regression vectors (instruction-derived, not PC run captures): case index 0 with rolls 49/50/98/99 → M/L/L/XL. At chance index 1 a roll of 0 accepts and 1 declines; at index 2 those outcomes reverse. Unforced empty pool → Egg3 first, Egg2 on an accepted empty second pool. Forced with only Matilda checked → Matilda first, Egg2 on accepted second slot. These vectors test selection only; they do not prove rendering, inventory geometry or upgrade state.

## Starting weapon companions

`SelectItemReplacement` (351) initializes quantity to one and always draws a coin (`Next(0,2)`) before dispatching on the exact weapon name. Only some branches use that coin. The table follows the equality branch targets, not the order of adjacent names. Amount endpoints are inclusive.

| Input name in PC binary | Companion and quantity |
|---|---|
| Handgun | Silencer (coin 0) or handgun rounds 70–120 by tens |
| Striker | ShotgunShells: 10–25 by fives |
| Matilda | HandgunAmmo: 60–110 by tens |
| Red 9 | Red9Stock (coin 0) or handgun rounds 70–90 by tens |
| Rifle | RifleAmmo: 10–35 by fives |
| TMP | TMPStock (coin 0) or TMP rounds 100–120 by tens |
| Mine Thrower | MineThrowerAmmo: 20 or 30 |
| Semi-auto Rifle | RifleAmmo: 10–35 by fives |
| Broken Butterfly | MagnumAmmo: 15–35 by fives |
| Killer 7 | MagnumAmmo: 15–35 by fives |
| Punisher | HandgunAmmo: 60–110 by tens |
| Blacktail | HandgunAmmo: 60–110 by tens |
| Hand Cannon | HandCannonAmmo: 20 or 30 |

The table gives exact comparison strings, not a guarantee that each branch is reached with a shipped descriptor. The shipped `HandCannonI.Name` is `Handcannon (Balanced)`, which does not match `Hand Cannon`; without a name change it follows the fallback below. See the [merchant/weapon reference](pc-build-b-complete-doors-merchant.md) §10 for the static name audit.

Unrecognized or null name: select a random entry from the supplied fallback list, quantity one (02F2–0309). This is not a lookup by weapon ID. Do not skip the initial coin when the result is always ammo: later seed output can change. `SetUpgradesForNgPlusWeapons` (353) writes fixed arrays to PC executable offsets; it is not a per-weapon random level roll.
