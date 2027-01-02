# Build B: firepower upgrade curve

Use `python3 .harness/analysis/build_b_reference.py 347` from workspace root. This is a transcription of the firepower pass, not an inferred equivalent based on CE4's weapon stats. `Next(lo,hi)` excludes hi. `I(x)` below is `Convert.ToInt32`, rounding to nearest with midpoint ties to even, not truncation. Divisions between integers truncate. S is the firepower slider, F the weapon's `FirepowerStart`, K its `FirepowerScale`, and i the zero-based entry index. Execute only while i < `FirepowerSteps`.

| Entry | Integer increment D, measured in tenths | Source IL |
|---|---|---|
| i = 0 | A = I(F × 8 × (S × 5)); D = Next(1 + S/2, A/2 + S/2 + 3) | 06D5–0705 |
| i = 6 | A = I(K × 100) for Broken Butterfly, Killer7, Hand Cannon and **Rifle1**; A = I(K × 20) otherwise. D = Next(A/2, A/2 + 4×S + 5) + 3 | 00B6–0121, 070A–0756 |
| Other i, S = 0 | A = I((K × 8) × 2.5); D = Next(1, A/2) | 0758–0787 |
| Other i, S ≠ 0 | A = I(K × 5 × (3×S)); D = Next(1+S, A/2 + S/2 + 4 + i) | 0789–07B8 |

**Apply each roll to the running total.** Initialize it to F per weapon. Add `float(D)/10`, cap at 99.9, then, for `Name == "Handgun"` and i=0 only, overwrite with 1.0. This overwrite occurs after the draw. Write the resulting four-byte float, advance the destination by four bytes, and use that same total for the following level. The human-readable seed log uses one decimal, not the exact float bits. A weapon with fewer than seven entries never enters the i=6 branch. A seventh entry is not a generic rule to unlock every special weapon effect. Mine Thrower is removed before this pass. Source: 064A–06C2, 07BA–0843.

**Name gate:** the i=6 special-multiplier test compares the descriptor's human-readable `Name` field, not ItemID. The accepted strings in the IL are `B. Butterfly`, `Killer 7`, `Hand Cannon`, and `Rifle` (the Rifle1 descriptor); `Semi-auto Rifle` is not an alias. See the [descriptor table](pc-build-b-constructor-data.md). The method does not directly test whether an exclusive upgrade was purchased or enabled; it only modifies the serialized firepower progression.

 with S=0, F=1 the first draw is `Next(1,3)`. A Handgun consequently stores 1.0 regardless of which value was drawn. At i=6 with S=1, K=1, the special four use `Next(50,59)+3`, yielding +5.3 to +6.1; another eligible gun uses `Next(10,19)+3`, yielding +1.3 to +2.1 before the cap. An implementation that chooses this branch for both rifles instead of Rifle1 alone will diverge. These examples test the formula, not the actual per-gun K constants or CE4 damage at runtime.
