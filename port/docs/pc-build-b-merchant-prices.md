# April 11 Build B: merchant price writers

Evidence: `MainForm.RandomizeMerchant` (MethodDef 350). From workspace root, inspect with `python3 .harness/analysis/build_b_reference.py 350`. All addresses below refer to IL offsets in this method, not GameCube addresses. `Next(a,b)` excludes b. Stock availability and retail price are separate decisions.

## Four writers, three switches

| Writer | Gate | Stored value | What the PC seed log prints |
|---|---|---|---|
| Ordinary weapons and equipment (07D2–09D2) | `randomWeaponPriceCheckBox` | 16-bit: `10 * Next(10,U)`. `weaponPriceComboBox`: index 0 → U=360; 2 → 1550; otherwise 680. | Stored value ×10. The tool warns that actual weapon prices also depend on ammo capacity. |
| Chicago Typewriter (09D3–0A98) | Same weapon switch | 32-bit: `P=Next(1000,U)`. Index 0 → U=40000; 2 → 160000; otherwise 70000. Another 32-bit site receives integer `P/2` without a second draw. | P directly, **not** P×10. The second site's consumer must be checked separately before calling it a verified resale price. |
| Supplies and gear (0A99–0BA2) | `randomHerbGrenadeCheckBox`, independent of the weapon gate | 16-bit: `10 * Next(1,U)`. Uses the **weapon** price combo even when weapon randomization is off. Index 0 → U=80; 2 → 500; otherwise 150. | Stored value ×10. |
| Cases M, L, XL (0BA3–0C70) | `randomAttacheCasePriceCheckBox` | 16-bit: `10 * Next(10,400*(casePriceIndex+1))` independently for each case. S is not in this list. | Stored value ×10. No monotonic price guarantee. |

The supply pass concatenates four lists in order: bass/eggs/three-herb mixtures; remaining herbs; flash/hand/incendiary grenades; then `local4`. When weapon prices are on, 350 replaces `local4` with the ordinary 22-item weapon/equipment list at 07FE–08FA; the later supply pass therefore writes those items' `PriceOffset` values again, and **both rolls still occurred**. When weapon prices are off, `local4` is the six-item gear list, potentially reduced by earlier helper removals. The branch at 07DD jumps to 0A99, not past all prices. With only case prices on, the three case rolls are still independent of those earlier gates. See the [merchant/weapon reference](pc-build-b-complete-doors-merchant.md) §8.4–8.5 for the list construction and its static-evidence limits.

## Two distinct stock rolls precede the price writes

Do not implement `newWeaponChanceTrackBar` as a single global per-room probability. At 049F the gate draws `Next(0,15-4*s)` and accepts 0 or 1; at 06C1 it draws `Next(0,5-s)` and also accepts 0 or 1. Both gates draw **before** checking their respective pool counts. For example, at slider s=1 and with an available candidate, these conditional probabilities are 2/11 and 2/4 respectively. They are not the final probability of a gun on any given shelf: other branches decide whether execution reaches either gate. At both sites success draws a uniform pool index and removes the selected entry; failure or an empty pool calls `GetNextGrenadeOrHealingItem`. The first success also adds the item to the caller-provided list if absent. CE4's `NEW_STOCK_DENOMINATORS` array is not evidence of equivalent PC draws.

## Room-specific shelves, not a universal shop roll

In 350:040D–050B the labels `A_R104` and `B_R102` bypass the normal first-slot probability check. Both use the incoming first weapon (argument 3), set its initial upgrade using a room-specific table location, record it if absent from the caller's list, and remove it from the remaining pool. In the later slot loop, index 1 in either named shelf uses the incoming second weapon (argument 4). Index 2 uses the Shotgun and calls `SetInitialUpgrade` **when item randomization is off**; with item randomization on, that slot instead uses the grenade/healing helper. Other indices on these two shelves call the supply helper. Slot writes advance eight bytes; the loop stops at that merchant record's `itemAmount`. Sorting at 076B sorts the names for logging **after** writing, not the order on the actual shelf.

For other shelves, the first-slot chance uses the `15-4*s` gate above. Only later slot index 1 reaches the `5-s` gate; subsequent slots use supplies. Therefore applying the second probability to every remaining shelf slot would overproduce weapons. These are PC table labels and slot indices, not proof a corresponding merchant is reachable under the same story flags on GameCube.

CE4's `MerchantShuffle.java` instead permutes stock by category, protects the real vest when mapping the shop sentinel, and chooses at most one new item per room from a global used-ID set. Preserve those protections while testing PC selection separately. Regression case: same seed and starting weapons, toggle only item randomization at `A_R104` or `B_R102`; compare slot 2 and subsequent draws, not merely the final sorted list of names.

**Boundary checks for a faithful port:** at weapon index 0, the largest ordinary stored value is 3590 (seed-log 35900), while the largest Chicago value is 39999 (second write 19999). At supply index 2 the smallest stored value is 10 and the largest is 4990 (seed-log 100–49900). At case index 0 a roll of 399 stores 3990 and prints 39900. These are predictions from `Next` bounds and the write/log instructions, not observed shop screenshots. Never multiply every GameCube shop value by ten on the strength of the PC log format.
