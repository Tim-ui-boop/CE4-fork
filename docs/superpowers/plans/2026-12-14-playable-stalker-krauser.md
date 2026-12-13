# Playable Stalker Krauser implementation plan

## Goal

Add the human ruins stalker Krauser as a separate playable variant while keeping the current Mercenaries Krauser option unchanged. The first slice must prove the stalker body, cap, hands, knife visibility, walk/run, camera, and one player-controlled standing grenade throw. The mutated boss and its arm attacks are out of scope.

## Current boundaries

- Existing character choices use `pl_type` values 2..6. Type 4 is the current Mercenaries Krauser controller (`cPlKlauser`); type 6 is Luis. The next free bit value is 7, but current runtime validation deliberately accepts only 2..6. Use 7 only as the menu preference, and resolve it to engine type 4 with a separate active variant flag. A change between 4 and 7 must still restart the room; leave the saved character format unchanged.
- `em39` is an enemy archive and includes enemy REL code, sounds, enemy AI, and both human and mutated boss assets. Its full size cannot be copied into the Luis-sized stand-in slot. Load only the required entries into a dedicated validated buffer, or use a deliberate shared archive adapter.
- The source of truth for the human boss body is `em39` entries `0x015/0x017`; its cap is `0x016/0x019`, hand sets are selected by `em39HandSet`, and its stowed knife model is `0x009/0x010`. The player model builder must own cleanup and visibility for every attachment.
- Boss throw AI must not be reused. The player must use normal inventory and aim direction. Reuse only the boss animation and its release event timing, with an explicit player-side spawn path.

## Files to inspect or change

1. `port/whole/runtime/cheats.cpp`
   - Extend character naming/selection and archive loading through one new Stalker variant state.
   - Add a size-checked, entry-aware loader for the selected `em39` model/motion/TPL entries. Never map the enemy REL or sound bank as player data.
   - Preserve Leon fallback, story event ownership, save behavior, and existing Mercenaries Krauser behavior.
2. `src/pl0a/pl_klauser.cpp` (through the numbered port patch)
   - Add a stalker model setup path behind the variant state. Reuse the current Krauser player controller and hand APIs where their skeleton contract is valid.
   - Add only the human body, cap, hands, and knife attachments needed by the first slice. Leave mutation glow/arm models disabled for this variant.
3. `src/wep/pl_grenade.cpp` and the Krauser throwable path (`src/wep42/wep42.cpp`), through the numbered port patch
   - Add a stalker-only standing motion path to the common player throwable routine, limiting it to grenades, not eggs. Keep the existing equipped weapon and player release function.
   - Apply walk/run FCV/SEQ pairs `03C/03D` and `03E/03F` after weapon initialization populates the footwork table; verify the override survives re-equipping. Do not call `em39` enemy routines or enemy target-point logic.
4. `port/android-decomp/app/src/main/java/com/ast/re4decomp/CoreMenu.java`, `CoreBridge.java`, and `CoreActivity.java`
   - Add a separate visible label and stable preference/bit encoding for Stalker Krauser only after the native value is fully wired.
   - Keep the current Krauser label and value backward compatible.
5. `port/whole/patches/`
   - Put original-engine behavioral changes into a new numbered patch. Do not edit generated preparation output or matching source for port behavior.
6. `port/tests/test_stalker_krauser_sources.py`
   - Add source-level regression coverage for separate selection, size checking, human entry IDs, no mutated-body entries, grenade event path, and preservation of type 4.
7. `docs/superpowers/handoffs/playable-stalker-krauser-research.md`
   - Update with implementation decisions and verified limits after the slice.

## Task sequence

### 1. Lock the native variant contract

Write the regression first and run it red. The test should require a named stalker variant distinct from type 4, an explicit loader state, the human body/cap/knife entry IDs, and rejection of the mutated body entry `0x01A`. Audit every `wantedChar`, room-restart comparison, and active stand-in transition to ensure the menu variant never becomes an engine `pl_type` of 7. Also audit `pl_type` save/continue behavior and confirm the variant is represented outside the save format if that is the existing stand-in convention.

### 2. Build the minimal archive adapter

Implement the smallest loader that reads only the body, cap, hand, knife, required TPLs, motions, and sequences. Validate file size, entry offsets, alignment, and each selected entry before publishing the buffer. Keep enemy REL and sound data out of the player archive. On failure, leave the prior valid player configuration active and log the reason.

Run the focused source test and the archive parser against both US discs. Confirm the selected entry bytes and sizes match Disc 1 and Disc 2.

### 3. Add the human model to the existing player controller

Add a variant-aware `setModel` path using the human boss entries. Show the cap, the correct hand model for the selected weapon, and the knife model when drawn. Keep `cPlKlauser`’s ordinary controller, camera, door, case, and save paths until those are proven incompatible. Do not enable the mutated arm or glow models.

Run the focused test and prepare the complete patch chain. The source test must confirm the type-4 path remains present and the stalker path does not request mutated assets.

### 4. Add the first grenade action

Use the stalker standing grenade FCV/SEQ pair `0x09B/0x09C` only as animation data. At its hand setup event, attach the ordinary player grenade model to the visible hand. At its release event, call the player grenade release path using current aim direction and consume one inventory item. Do not use boss routines `em39_R1_ThrowGR`, ruin coordinates, target tracking, hiding, invulnerability, or enemy-owned grenade lifetime.

Add regression assertions for setup/release event handling and for the absence of boss AI calls from the player path. Verify normal grenade types and existing Bouncy Grenades behavior remain routed through the player path.

### 5. Add the UI choice

Only after native selection works, add the separate Stalker Krauser label and encoding. Keep old saved settings decoding to Mercenaries Krauser. Make the new option default off and ensure changing it requests the same safe room restart flow as other stand-ins.

Run the UI source check and translation check if any localized strings change.

### 6. Verify the complete first slice

Run:

```sh
python3 port/tools/check_path_case.py
python3 port/tools/whole_prepare.py --out "$HARNESS_SCRATCH/stalker-krauser-verify"
python3 port/tests/test_stalker_krauser_sources.py
# Run this next command from the workspace root, not CE4-fork:
# python3 .harness/analysis/check_ui_java.py
```

If the patch touches weapon timing or motion source contracts, also run the relevant existing motion test. Build through GitHub Actions on the reviewed commit; do not install an APK on the phone.

Phone acceptance remains manual: start a New Game with the new option, verify body/cap/hands/blade, walk/run and camera, draw and throw one normal grenade in an aimed direction, verify inventory decrement, then switch back to Mercenaries Krauser and confirm his existing appearance and mutation attack are unchanged.

## Unique stalker moves to preserve for a later slice

The human boss source has these distinct actions beyond the current playable Mercenaries controller:

- **Knife grab / hold:** routines `1/0x1A` and `1/0x1B`. They put Leon into a paired reaction, so reusing them as a player move would need new target handling. The separate scripted duel setup is not part of this proposal.
- **Enemy knife attack and four-hit knife attack:** routines `1/0x18` and `1/0x1C`, including boss damage and enemy state transitions. They are separate from the current Mercenaries Krauser mutation slash.
- **Evasive roll:** routine `1/0xD`, selected when Leon aims at him and routed around walls.
- **Back flip:** routine `1/0xE`, with chained variants.
- **Quick side movement / side attack:** routine `1/0xF` and nearby movement routines.
- **Diagonal dodge run and traversal:** `1/0x10` is a diagonal dodge; `1/0x13`–`1/0x17` cover drops, climbs, jumps to perches and fence vaulting. Do not include the final-form dash `1/0x11`.
- **Machine-gun bursts and reload:** `1/0x1D`–`1/0x20` include standing, perch and swing-out-from-cover attacks. `1/0x22` is a cover grenade throw, not a gun burst.
- **Standing grenade throw:** routine `1/0x23`, distinct from the ordinary player grenade animation and from the perch throw.
- **Perch grenade throw:** routine `1/0x21`, with rising-from-crouch animation and distance-scaled tracking.
- **Perch bow volley:** routine `1/0x24`, firing 3–5 arrows toward the player from cover.
- **Flash grenade escape:** routine `1/0x25`, with boss invulnerability and a hide transition.
- **Crouch/perch ambush and relocation:** routines `1/5`, `1/6`, `1/7`, `1/9`, and `1/0xA`; these are encounter AI and should not be made player actions without redesign.

The final boss-only mutated-arm routines `1/0x27` through `1/0x2E` are excluded from this list and from the playable stalker plan.
