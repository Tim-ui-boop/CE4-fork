# Build B: initial-upgrade array writer and price selector

Method 349 is named `SetInitialUpgrade`. It does **not** read `upgradePriceComboBox`; the only direct references for that control are profile loading/default setup and UI initialization. The saved profile index therefore does not establish a selectable in-generator upgrade-price curve. This PC Build B path instead writes fixed initialization arrays at hardcoded `bio4.exe` addresses based on a weapon-name switch. It is an executable patch, not a direct port of GameCube upgrade pricing.

## What the method writes

The switch accepts these exact display-name strings, case-sensitive. Unknown names fall through and do not receive a matched array. The writer logs the weapon name and base executable offset at 03FB–0424.

| Weapon name | PC base offset | Fixed array byte count | Evidence |
|---|---:|---:|---|
| Handgun | 0x8119E0 | 11 | IL 00DC–00F1; array RVA token 0x395 |
| Shotgun | 0x811980 | 10 | 00F2–0106; token 0x363 |
| Striker | 0x8119A0 | 9 | 0107–011B; token 0x3A3 |
| Matilda | 0x811A40 | 8 | 011C–0130; token 0x33B |
| Punisher | 0x8119C0 | 5 | 0131–0145; token 0x35F |
| Killer 7 | 0x8119F0 | 5 | 0146–015A; token 0x383 |
| Riot gun | 0x8119D0 | 5 | 015B–016F; token 0x36F |
| Red 9 | 0x8119B0 | 5 | 0170–0184; token 0x32E |
| Rifle | 0x811A30 | 10 | 0185–0199; token 0x387 |
| Blacktail | 0x8119B0 | 5 | 019A–01AE; token 0x36D |
| Broken Butterfly | 0x8119D0 | 5 | 01AF–01C3; token 0x372 |
| Semi-auto Rifle | 0x811A20 | 8 | 01C4–01D8; token 0x373 |
| Mine Thrower | 0x811A10 | 7 | 01D9–01ED; token 0x398 |
| TMP | 0x8119D0 | 5 | 01EE–0202; token 0x3A7 |
| Hand Cannon | 0x811A00 | 5 | 0203–0217; token 0x3B0 |
| Chicago Typewriter | 0x811A50 | 5 | 0218–022C; token 0x3B6 |

The writer allocates a zero-initialized byte array, copies the embedded resource, seeks to the selected executable offset, and writes exactly that array’s length. The array sizes and offsets are static; the contents are Build B resources referenced by the embedded metadata. Do **not** patch a GameCube DOL/REL at these PC offsets, or call this a tunable price multiplier.

Some distinct weapon names intentionally share a base offset (e.g. Red 9/Blacktail and TMP/Riot/BB). Later `SetInitialUpgrade` calls can overwrite bytes from an earlier writer. The initialization call list and call order matter. This describes the PC operation, not whether all such calls occur in a particular seed; the caller must be traced before assuming the final bytes for a combination.

## CE4 boundary

CE4 `WeaponStatsShuffle` randomizes per-level stat curves and has separate exclusive gating; its data is generated for GameCube sidecar/native consumers. Those are deliberate port behavior, not Build B seed-compatible writes. For faithful porting compare the resulting **upgrade levels and purchase progression** on the US game, not PC PE offsets. Current Build B evidence establishes no independent range formula for `upgradePriceComboBox`; do not infer one from its saved index without a consumer in the generation path.
