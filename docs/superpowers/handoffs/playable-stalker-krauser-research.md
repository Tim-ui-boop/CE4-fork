# Playable stalker Krauser — feasibility research

**Scope:** The human Krauser who stalks Leon in the ruins (`em39`, types 0/1). Not the final mutated boss body (`em39`, type 2), and not a rename of the existing Mercenaries-based story stand-in (`pl_type` 4).

**Result:** The original discs contain a distinct human boss model and usable candidate motions, including the standing grenade wind-up. The strongest candidate is to reuse the existing playable Krauser controller and adapt selected boss assets to it. This was an offline asset and source investigation, not a playable prototype.

## Model and attachments

[`em39_R0_Init`](../../../src/em39/em39.cpp#L662) uses body BIN/TPL `0x015/0x017` for the human form, adds mesh pieces, attaches the cap (`0x016/0x019`) to part 4, and initializes separate hand and knife models. Type 2 takes a separate body pair (`0x01A/0x01D`). [`em39HandSet`](../../../src/em39/em39.cpp#L910) swaps hand models, while [`em39WepSet`](../../../src/em39/em39.cpp#L7538) controls boss weapon visibility. A body-only swap would not reproduce the assembled boss.

I read `em/em39.drs`, `em/pl0a.drs` and `em/pl00.drs` from both supplied US GameCube discs without writing to either ISO. The `em39.drs` copies matched by SHA-256 (prefix `f039891a36770277`); each was `0x4D97A0` bytes with 301 entries. The table below compares parts at the same index on the human boss body:

| Body compared with human boss | Parts | Different parent indices | Different rest positions |
| --- | ---: | ---: | ---: |
| Mercenaries Krauser (`pl0a`, entry `0x004`) | 127 | 0 of 127 | 116 of 127 |
| Leon (`pl00`, entry `0x004`) | 119 | 47 of 119 | 119 of 119 |
| Mutated boss (`em39`, entry `0x01A`) | 127 | 0 of 127 | 119 of 127 |

The hierarchy match favors playable Krauser over Leon as the starting point. It does **not** prove animation or attachment alignment: hands, weapon grips, knife blade, camera and the inventory preview still need visual testing.

## Native boss motions

These are game archive indices from [`include/arc/em39.h`](../../../include/arc/em39.h), not zero-based parser entries. The decoded FCV motion and SEQ event data agreed on both discs. Frames below are animation frames, not wall-clock timings.

| Action | FCV / SEQ | Verified event markers |
| --- | --- | --- |
| Walk / run | `03C/03D`, `03E/03F` | 49 / 22 frame motion lengths, respectively |
| Wait | `0D6` | 135-frame motion; used by the boss's wait routine |
| Standing grenade | `09B/09C` | Frame 11: hand setup; 17: release; 32: follow-through branch |
| Grenade from a perch | `094/095` | Frame 10: hand setup; 38: release |
| Alternate appearance throws | `097/098`, `099/09A` | Release at 17 and 28, respectively |
| Flash escape | `09B/09C` | Same standing clip and release marker, different enemy behavior |

The standing throw attaches the grenade to part `0xA` and uses sequence events instead of the normal player's fixed frame-5 trigger. Its AI turns toward Leon or uses ruin-specific points. The flash escape uses the same clip but transitions the enemy into hiding. The boss also has separate [knife](../../../src/em39/em39.cpp#L2748), [knife combo](../../../src/em39/em39.cpp#L3229), and [bow](../../../src/em39/em39.cpp#L4334) routines. Those routines are not player controls; they contain enemy targeting and state transitions. Sources: [boss standing throw](../../../src/em39/em39.cpp#L4201), [flash escape](../../../src/em39/em39.cpp#L4519), [normal player throw and inventory path](../../../src/wep/pl_grenade.cpp#L393).

## Recommended first prototype

1. Keep the existing story stand-in and player controller. Give Stalker Krauser a separate selection from the existing Mercenaries Krauser. The menu's three-bit selection has an unused value 7, but the live switching code only handles active stand-ins through type 6. Do not treat 7 as wired up: either map it to the existing type-4 controller with an explicit variant, or audit the full player-type dispatch before using it as a new engine type. See [`cheats.cpp`](../../../port/whole/runtime/cheats.cpp#L1036), [story-character patch](../../../port/whole/patches/0195-story-character.patch), and [playable Krauser's body/hand initialization](../../../src/pl0a/pl_klauser.cpp#L233).
2. Load selected, validated model, texture, motion and sequence entries independently of the enemy module. The full `0x4D97A0` DRS is larger than Luis's `0xE8000` archive slot and contains a REL and sound bank; do not copy it wholesale into the existing stand-in memory map or retain pointers into a room-owned enemy archive. Reuse the Luis precedent for fallback and check preview, audio routing and hand/knife visibility explicitly. See [runtime allocation](../../../port/whole/runtime/cheats.cpp#L655) and [Luis handoff](2026-12-13-luis-and-weapon-progression.md).
3. Prove the human body, walk/run, and one standing grenade throw first. Drive the throw through player input and inventory, using the boss clip's release event and the player's grenade spawn/consumption path. Verify the spawn transform uses the visible hand; do not import the boss's target selection, retreat, room coordinates or enemy projectile ownership. Leave the perch throws, knife combo and other boss-only actions for later. Keep the story encounter intact.

Phone acceptance for the first prototype: body, cap, hands and blade visible; stable walk/run and camera; grenade releases from the hand once, in the chosen direction, consuming one item; character switching, inventory preview, doors and save/reload still work. Check the original ruins encounter without changing its enemy state.

## First implementation slice (patch 0305)

The menu now has a separate Stalker Krauser preference, value 7. The story still runs engine type 4 for both Krausers; the loader provides only selected human boss assets and never changes the enemy encounter. The variant uses the human body, cap, bare hands, walk/run, basic knife slash, and standing grenade throw. The drawn blade currently uses the playable Krauser prop, not the boss's stowed knife. The inventory preview still uses the existing Krauser path.

Story cross-reference:

- [`cPlayer::actionSelect`](../../../src/game/pl_class.cpp#L547) handles push, ledge, fence, and window prompts. Patch 0305 leaves that dispatch alone. A Stalker room restart waits for free footwork and defers during grabs, scenario control, boat control, or action-button locks.
- [`sceAtFunc_ladder`](../../../src/game/sce_at.cpp#L1838) and the [Ashley door checks](../../../src/game/sce_at.cpp#L773) stay on their original paths. The Stalker X-button hook gives Ashley commands priority over a character attack.
- [`pl_event.cpp`](../../../src/game/pl_event.cpp) and the [existing story stand-in patch](../../../port/whole/patches/0195-story-character.patch) retain scenario control, event assets, and save conversion. A generic scripted walk reads the normal walk slot, so the patch leaves the shared motion table unchanged. The boss clips are selected only by the player walk/run routines outside scenario control. Actual story handoffs still need gameplay testing.
- Standing throws and slashes fall back to normal player paths under protected conditions. New combat paths reuse player inventory and hit detection. Enemy callbacks, scripted capture routines, retreat and reappearance logic are not called.

Locally checked: full patch preparation, host syntax for the changed native units, 23 Luis source regressions, 3 weapon-motion regressions, and 4 Stalker checks including byte-for-byte selected assets on both US discs. Not checked in a running build: attachment alignment and stability, inventory preview, switching and save/continue, ladders/windows/doors/fences, Ashley transitions, QTEs, and the original ruins encounter. Remaining moves (combo and grab, evasions, cover/perch actions, gun bursts, bow volley, flash retreat, and alternate traversal) are not implemented. No CI APK was produced.

## Follow-up: manual actions, contextual throws and weapons (0306–0310)

The touch editor exposes ROLL, STEP, FLIP, COMBO, VOLLEY and the Stalker GRAB as separate buttons. GRAB uses the existing target-only Ganado path and Mercenaries Krauser's paired reaction; it does nothing when no supported target is eligible. The three evasions use player collision and a ground check without granting boss invulnerability. COMBO uses four human boss clips with ordinary player knife hits, not the scripted paired reactions. VOLLEY fires up to three ordinary arrows while aiming the equipped bow, using Mercenaries Krauser's shot and re-nock animation. The machine-gun controller uses boss fire and reload poses with native firing and ammo handling. Grenade throws choose cover/perch poses only when nearby scenery checks qualify; otherwise they keep the standing throw. A boss exertion cue is used if the room already has the correct enemy bank loaded; otherwise the player uses Mercenaries Krauser's cue. No enemy bank is reserved or evicted.

Offline evidence: full patch preparation, focused Stalker checks (including both US discs), three weapon-motion and 23 Luis regressions, and native syntax checks. No APK or live gameplay test. The original boss knife-grab animation pair and traversal replacements remain open; keep the native ladder path until its landing and trigger behavior can be preserved. Flash retreat still belongs to the encounter; the playable variant can throw flash grenades without entering its hide state.

## Verification method and limits

Used [`gcm.Disc`](../../../port/tools/original_import/gcm.py) to read the disc file table and archive bytes, [`drs.Drs`](../../../tools/drs.py) for the big-endian container, [`modelbin.parse`](../../../tools/motion/modelbin.py) and `Model.check_tree()` for the model hierarchies, and [`fcv.parse` / `parse_seq`](../../../tools/motion/fcv.py) for motion and event data. `Drs.entries[index - 4]` resolves the engine's archive indices. Compared the model parent numbers and rest positions by indexed part. The original research did not test EU/JP data, runtime animation playback, APK builds or phone gameplay. The subsequent port changes are described above. Neither disc image was modified.
