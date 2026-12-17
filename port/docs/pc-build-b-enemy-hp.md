# Build B enemy HP: dispatch and progression

Source: `RandomizeEnemyHealth` (346), `ProgressiveHealthCheck` (345). Run `python3 .harness/analysis/build_b_reference.py 345 346`. The table decodes all 52 switch entries at IL 02B2; entries sharing a target share a decision block, not necessarily identical final HP. Recheck the subtype and additional record reads at 078D, 083F and 08EE. A type/subtype-only emulator cannot reproduce those blocks.

| PC enemy byte(s), hex | IL branch target |
|---|---|
| 22 | `038C` |
| 3C | `03D5` |
| 36 | `041E` |
| 2B | `0467` |
| 2C | `04B0` |
| 39 | `04F9` |
| 2D | `0542` |
| 23, 26 | `05D7` |
| 38 | `0620` |
| 31 | `0669` |
| 2F | `06B2` |
| 32 | `06FB` |
| 35 | `0744` |
| 12, 13, 15, 16, 17, 44 | `078D` |
| 11, 14, 1A, 1B, 1C | `083F` |
| 1D, 1E, 1F, 20 | `08EE` |
| 3F | `09E2` |
| 34 | `0A28` |
| 3A | `0A35` |
| 18, 19, 21, 24, 25, 27, 28, 29, 2A, 2E, 30, 33, 37, 3B, 3D, 3E, 40, 41, 42, 43 | `0A3F` |

The file loop processes emleon00 through emleon07; 254 iterations per file, 32-byte records. Kind and subtype are bytes +1/+2. Where the switch selects bounds, equal bounds use no draw; unequal bounds consume Next(low, high+1). A skip does not write HP. Successful writes use two bytes at +8. Do not transfer PC offsets or byte order to GameCube blindly.

Progressive HP: P = 0.5 + 0.5 × combo index. For eligible enemy kinds (all except hex 31,32,38), file pairs 00/01, 02/03, 04/05 and 06/07 respectively use tier T=0,1,2,3. New HP = base + base × P × T. Progressed values are capped at 32767 before Convert.ToUInt16 (ties to even); final output is capped at 32767 even with progression off. Example: base 101, index 0 gives 101,152,202,252. Source: 346:0000–001F and 0A42–0B73. These are static predictions, not measured game health. The separate executable writes before the file loop are not described by this formula.

## Bounds selected by each code branch

N3 means `numericUpDown3`; Smin/Smax are the named human Saddler controls. The low bound is the minimum of the first pair; the high bound is the maximum of the second. These columns deliberately retain repeated reads. A port that always sorts the two displayed sliders changes PC behavior.

| PC case (IDs hex; groups from table above) | Low inputs | High inputs |
|---|---|---|
| 22 | N14, N13 | N14, N13 |
| 3C | N12, N11 | N12, N11 |
| 36 | N10, N9 | N10, N9 |
| 2B | N24, N23 | N24, N23 |
| 2C | N22, N21 | N22, N21 |
| 39 | N20, N19 | N20, N19 |
| 2D: subtype 00 | Smin, Smax | Smin, Smax |
| 2D: other subtypes | N41, N42 | N41, N42 |
| 23,26 | N30, N29 | N30, N29 |
| 38 | N28, N27 | N28, N27 |
| 31 | N26, N25 | N26, N25 |
| 2F | N32, N31 | N32, N31 |
| 32 | N34, N33 | N34, N33 |
| 35 | N36, N35 | N36, N35 |
| 078D group: byte +7 is 10 or 11 hex | N3, N3 | N3, N4 |
| 078D group: other +7 | N1, N2 | N1, N2 |
| 083F group: subtype 0A or 0D | N8, N7 | N8, N7 |
| 083F group: other subtypes | N37, N38 | N37, N38 |
| 08EE group: subtype 02 | N6, N5 | N6, N5 |
| 08EE group: subtype 16 | N16, N15 | N16, N15 |
| 08EE group: other subtypes | N39, N40 | N39, N40 |
| 3F | Smin, Smin | Smin, Smin |

Fixed cases: 34 rolls 10–500 and 3A rolls 10–15, both inclusive. Default dispatch outside the 52-entry switch jumps to the skip block at 0A3F. A concrete boundary vector for the 078D group: with byte +7 = 0x10, N3 = 900 and N4 = 100, both endpoints are 900; the equal-bound branch consumes no draw. Changing +7 to 0x12 uses N1/N2 instead. In contrast, 2D subtype zero uses both named Saddler endpoints; do not generalize the 3F minimum-only rule to it.
