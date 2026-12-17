# Build B: regular item selection and stack sizes

Evidence: MethodDef 255 (`SelectRegularItem`), 256 (`CalculateItemAmount`) and their caller 258 (`RandomizeNonKeyItems`). Coordinates below refer to the fingerprinted PC executable; they do not describe enemy death drops in the GameCube runtime.

## One ticket draw, ordered tests, sometimes a second draw

At 255:0000–001B the ticket is `Next(0,75+5*s)` where s is the item/peseta ratio slider. Intervals below are inclusive. Test in order; return on the first match whose list is eligible. Picking from a list draws one uniform index; returning the fallback consumes no index draw.

| Ticket | Return source | Empty behavior |
|---|---|---|
| 0–11 | Argument 3: regular supplies | No count guard here |
| 12–47 | Argument 4: alternate pool passed by caller | Continue testing |
| 45–54 | Argument 7 | Continue testing |
| 55–70 | Argument 6 | Continue testing |
| 71–74 | Argument 5 | Continue testing |
| Otherwise | `TreasureBoxS` | No reroll |

The overlap 45–47 is deliberate in the instructions: argument 4 wins when nonempty. If it is empty, tickets 12–44 go to the fallback but 45–47 can select argument 7. The caller at 258:0508–0546 passes a different argument 4 when the entry index exceeds `LastRegularItaEntry`; do not reuse a global item pool for both kinds of slots. The first supply list includes green herb three times and the three-grenade list twice, plus GG herb, red herb and each of three eggs once. Sampling distinct IDs instead of list entries changes the weights.

With **all candidate lists nonempty**, the shipped Default/Normal slider 6 gives 105 tickets: list counts 12,36,7,16,4, and 30 fallback. Hard slider 12 gives 135 tickets with the same list counts and 60 fallback. These counts are exact for the helper under the stated precondition, not unconditional campaign drop rates.

## Amounts

Row 256 uses integer division for ammo: `Next(M/3,M+1)` for maximum M. The caller passes handgun, TMP, magnum, rifle, shotgun, hand cannon, mine dart and Chicago slider values in that order (258:059D–05EF). For decimal item ID 113, peseta slider P=0 returns one without a draw; otherwise `Next(1,5+P)`. ID 120 instead draws `Next((100*P)/10,100*P)`. At the shipped P=1, those ranges are 1–5 and 10–99 respectively. Other unhandled item IDs return one. Different items named “money” in a guide should not be assigned a common formula without checking their numeric IDs.
