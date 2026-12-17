# PC Build B player and equipment modifiers

Source: `SetExtraOptions` (MethodDef 356). The following are the values the PC writer encodes, **not** Android player statistics measured in combat. Each slider has a separate enable checkbox. A disabled block skips its writes; it is not necessarily the operation that restores the original game.

| Setting | Enabled behavior | PC IL |
|---|---|---|
| Knife damage | Slider positions 0,1,2,3,4 select 0.1, 0.5, 1, 3, 5 respectively; unrecognized positions use 1. Writes a float. | 0916–0996 |
| Shield resistance | Two distinct byte sites. Index 0 → 0/0; 1 → 1/1; 2 → 2/2; 3 → 4/4; 4 → **8/10**; default → 2/2. The tool describes the pair as hits per piece. | 09AE–0A56 |
| Plaga health | Writes 1000 × (slider + 1) as a 16-bit value. The enabled block also makes a second write whose log says ground parasites live longer. Do not mistake this for a host-enemy HP multiplier. | 0A5C–0ADE |
| Grenade stacking | Writes a byte with value 30 on the grenade-stack path. This does not prove that every inventory item stacks, or that the Android inventory parser accepts the same maximum. | 0B34–0B51 |

The shipped Default profile has knife and shield sliders at 3 and Plaga at 1: predictions for these enabled writes are knife 3.0, shield 4/4 and parasite HP 2000. CE4 should verify the corresponding GameCube consumer separately. For example a host HP increase cannot establish that the shield takes four hits per piece. These constants are not observations from a phone run.

## Starting-health branches

With Leon HP enabled, row 356:03CF dispatches on the combo index. Entries below are in draw order starting at zero; no-write means the writer leaves the current value alone, **not** that the player starts at zero HP. The fixed choices do not consume a roll in this block.

| Index | Draw outcomes | Branch results |
|---:|---:|---|
| 0 | 6 | 240, 480, 720, 960, 960, 960 |
| 1 | 5 | 1440, 1680, 1920, 2160, 2400 |
| 2 | 4 | 720, 960, 1440, 1680 |
| 3 | 9 | 240, 480, 720, 960, 1440, 1680, 1920, 2160, 2400 |
| 4 | fixed | 2400 |
| 5 | fixed | 1 |

Ashley uses an independent checkbox and a deterministic three-entry switch (088A). Index 0 writes little-endian 0x0078 (120) at both sites; index 1 branches past both writes; index 2 writes 0x04B0 (1200) at both sites. Parry does not use either HP table: the writer sets `Remake Counterattack` in the PC auxiliary INI to `1` or `0` according to its own checkbox. This is configuration evidence, not a GameCube implementation of the parry input or timing.
