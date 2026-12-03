# Manual character melee actions on the touch overlay

Date: 2026-12-03; implementation verified offline 2026-12-04
Status: implemented; focused offline checks passed, full Android CI and phone playtest pending
Baseline: all-modes audit fixes plus manual melee on `true-randomizer`

## Player behavior

Add two independent actions to the existing RetroTouch overlay editor:

- **Strike** — the current character's native **head-stagger** action.
- **Grapple** — the current character's native **leg-stagger** action.

The buttons select action categories, never another character's named animation:

| Character | Strike (head category) | Grapple (leg category) |
|---|---|---|
| Leon | Roundhouse Kick | Twist/Side Kick or enemy-family-appropriate Suplex |
| Ada | Fan Kick (Senpukyaku) | Back Kick (Kaitenkyaku) |
| Krauser | Double Roundhouse Kick | Knee strike |
| HUNK | Neckbreaker | Thrust/Riot Kick |
| Wesker | Thrust Punch / Shotei | Chikyo Chagi / Axe Kick |

HUNK's Neckbreaker is exclusive to HUNK. No character receives another character's motion by
assignment, substitution, or fallback. Enemy-family and character dispatch remains in the game's
native routines. Ashley has no melee action and refuses the request safely.

The player can add, position, resize, and remove these buttons through the same overlay editor used
for the other controls. Existing saved layouts are not modified automatically. The knife, normal
QTE/action button, and Krauser's charged mutated-arm button remain unchanged.

A tap is a one-shot request, not an auto-repeat. With a valid supported Ganado nearby, the game
selects the closest candidate and starts the real native action without requiring a stagger first.
Most moves can also be used with no target and visibly miss (a whiff), with their native motion and
hit checks intact. The initial target-required exceptions are **HUNK's Neckbreaker** and **Leon's
Grapple**, because that category includes his physically grabbing Suplex. No dummy enemy is created
and no other character's animation is substituted.

## Supported characters and enemies

Use the existing native action routines rather than copying animations or inventing damage. Manual
Strike uses `em10KickAction`. Grapple uses `em10FSAction` for Leon's enemy-family Suplex and
Krauser's Knee, and `em10KneeDownAction` for the other native leg kicks. Their own `pG->pl_type`
and enemy-family dispatch selects only the current character's native behavior; no callback is
used to substitute another character's move.

The first version supports enemies handled by those existing Ganado routines. It does not promise
melee attacks on bosses, objects, dogs, Novistadors, or unrelated enemy modules. Ashley and other
states without a supported normal melee action refuse the request without changing player state.

## No-target whiffs versus grab-dependent actions

For a non-grab move, a request with no eligible enemy starts the same current-character player
routine with a null target. The native motion, sounds, effects, timing, and normal `PlWepHitCheck3`
hit checks still run, so a target entering the strike can be hit normally. The routine is made
null-safe: it uses the player's own archive, skips turning toward a missing target, and never reads
through a null `pEmCatch`.

The first version deliberately refuses no-target activation only for:

- **HUNK's Strike/Neckbreaker**, which physically grabs a target.
- **Leon's Grapple**, whose target-dependent native selection can be a Suplex. With no enemy the
  button will not guess a grab or substitute a different move.

Ada, Krauser, and Wesker can whiff both buttons; Leon, Ada, Krauser, and Wesker can whiff Strike.
With a valid target, every character still uses their normal target-dependent action. The normal
prompt paths and their stagger requirements are unchanged.

## Targeting and safety

The request is processed on the game thread inside the enemy-module update, where the real melee
callbacks and enemy objects are valid.

For the requested action, inspect the active enemy manager list and choose the nearest candidate
that passes shared checks derived from the normal prompt path:

- living supported Ganado with HP remaining;
- player facing the target within the game's melee cone and action-specific reach;
- clear line of sight using the game's own collision check;
- target not already dead/destroyed or in an incompatible scripted/damage state;
- player alive and allowed to act (`actCheck`/normal prompt rules), not in a cutscene, another
  melee, catch, death, or incompatible weapon state;
- grapple-specific requirements such as no existing damage action on that target.

The normal prompt's stagger/kneeling state is **not** required for manual Strike or Grapple. This is
the only deliberate relaxation. The callbacks still establish the proper enemy and player damage
routines, camera flags, motion, sounds, scoring, and damage timing.

Only one pending request can execute. The request is consumed even if no target is eligible, so an
old tap cannot trigger unexpectedly later. Requests arriving while enemy updates are stopped by a
cutscene/event are also consumed and refused without a whiff. Holding the button does not queue
repeated attacks.
Other prompts and QTEs keep their vanilla behavior. A non-grab request with no target executes a
whiff instead of being dropped; a grab-dependent request with no valid target does nothing.

## Android and native flow

1. Register `Strike` and `Grapple` as new RetroTouch actions with text labels that make sense for all
   characters. They are available through the editor's Add action, not forced into saved layouts.
2. `CoreTouch` sends a press-edge event for the corresponding action and does not emit a GameCube A,
   B, L, or R button. This avoids accidental firing, knife use, or normal action activation.
3. `TouchControls`/`CoreActivity` forward the event to a new `CoreBridge.meleeAction(kind)` native
   method (`1` Strike, `2` Grapple).
4. The core queues an atomic request. The enemy-module hook consumes it and calls the existing
   character-specific callback for the selected target.
5. No randomizer config, seed, save-data field, cheat bitmask, or persistent gameplay setting is
   needed. Adding a button to a layout is the opt-in.

## Implementation boundaries

Keep the work separate from the completed randomizer audit fixes:

- Android: `CoreTouch`, `TouchControls`, `CoreActivity`, `CoreBridge`, and the native bridge.
- Core: a small request queue/API, plus focused patches at the enemy manager/module boundary.
- Reuse existing touch styles with readable text labels; no new RetroTouch dependency and no
  replacement of the knife action.
- Preserve ordinary prompt eligibility and callbacks. Manual validation should share helper code
  with those paths where practical so ranges and facing do not drift.

## Tests before phone build

- Java unit tests: new actions appear in the editor registry; taps send only melee requests; hold,
  release, reset, menu, and touch-hide do not emit GameCube buttons or duplicate requests.
- Native targeting tests with a small manager fixture: nearest valid target wins; dead, behind,
  blocked, too-far, unsupported, and already-engaged targets are rejected; one tap executes once.
  No-target non-grab requests use the correct player's own motion and null-safe hit checks, while
  HUNK's Neckbreaker and Leon's Grapple refuse without modifying player state.
- Character dispatch tests: each supported `pl_type` reaches only its real native head/leg action;
  HUNK's Neckbreaker cannot leak to Wesker or anyone else, Wesker uses Shotei/Axe Kick, and
  Krauser's charged arm path is not called.
- Existing CoreTouch, CoreInput, ActionMap, randomizer UI/full-deal, and native audit suites still
  pass.
- Fresh whole-port preparation and ARM64 compilation of changed native units locally or in CI. No
  claim of working animations or damage without a real-phone playtest.

## Implementation verification — 2026-12-04

Tasks 1–3 are implemented. The em10 consumer chooses the nearest valid supported Ganado using HP,
active/alive state, action-specific range, facing, height, enemy type/family, collision lines, and
existing damage/melee state. Rejected requests are consumed once, including requests rejected by
player state and requests arriving while enemy updates are stopped.

Character dispatch remains native: HUNK Strike enters `Dm_NeckBreak`, whose real reaction installs
`plem10NeckBreak`; parasite/core/kneeling restrictions refuse Neckbreaker instead of substituting a
kick. Leon Grapple enters `Dm_FS` with shared `plMeleeFS` for Suplex-capable enemy families and uses
his native Side Kick otherwise. Ordinary prompt callbacks use the same shared player routines.

Offline evidence on the final cutscene-fixed tree:

- `check_manual_melee.py`, `check_manual_melee_whiff.py`, `check_manual_melee_empty_room.py`, and
  `check_manual_melee_targeting.py` all pass. Coverage includes one-shot consumption, empty rooms,
  nearest-target choice, all rejection classes, cutscene refusal, per-character dispatch, native
  motion IDs, hit checks, HUNK's player/enemy Neckbreaker sequence, and Leon's family dispatch.
- All 13 final randomizer audit checks pass, including Java generation, merchant lifecycle, drop
  semantics, cache reloads, door/item generation, and weapon-motion regressions.
- Fresh `whole_prepare.py` succeeds with the complete patch chain. `check_path_case.py` reports
  4,602 tracked paths with no case clashes.
- Prepared `src/game/pl_sub.cpp` and `src/em10/em10.cpp` compiled locally for Android ARM64 with the
  whole-port flags before the review; the later cutscene fix changed only `src/game/em.cpp`.

At the project owner's request, the full Android host suite and remaining native/APK compilation are
left to GitHub Actions rather than installing local CMake/Ninja tooling. Full ARM32/ARM64 core
builds, the complete Android host suite, APK assembly, and real-phone animation/camera/damage/
targeting behavior remain unproven until those CI and phone checks finish.

## Phone acceptance test

Add both buttons in the overlay editor. For Leon, Krauser, and Wesker, approach a normal unstaggered
Ganado and tap Strike and Grapple separately. Also test each button with no enemy nearby: non-grab
moves must whiff safely with the current character's own animation, while HUNK's Neckbreaker and
Leon's Grapple must refuse. Verify the appropriate real animation, camera, enemy reaction, sound,
and damage; verify the nearest target is selected; verify walls, dead targets, cutscenes, and
already-running actions refuse cleanly. Confirm knife, normal QTE/action, and Krauser's charged arm
controls are unchanged.

## Out of scope

- Manual melee on bosses or enemies without these native routines.
- New custom animations or approximate damage-only imitations.
- Replacing the knife button or auto-answering ordinary QTE prompts.
- Physical-controller/keyboard mappings in the first version (can be added later using the same
  native request API).
