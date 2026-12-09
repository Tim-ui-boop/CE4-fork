# Manual character melee actions on the touch overlay

Date: 2026-12-03; implementation verified offline 2026-12-04; phone-debug follow-up added 2026-12-04
Status: implemented and phone-confirmed by the user 2026-12-04; see the 2026-12-09 current-state addendum in
`2026-12-09-current-state-and-next-steps.md` for later randomizer/audio work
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
The USA disc review disproved the earlier assumption that most moves could whiff: **every Strike
requires a target**, because its motion belongs to the enemy melee archive, not the ordinary player
archive. **Leon and Krauser Grapples also require a target** for their paired reactions. Only
**Ada, HUNK, and Wesker Grapples** may safely whiff with player motion `0x25`. No dummy enemy is
created and no other character's animation is substituted.

## Supported characters and enemies

Use the existing native action routines rather than copying animations or inventing damage. Manual
Strike uses `em10KickAction`. Grapple uses `em10FSAction` for Leon's enemy-family Suplex and
Krauser's Knee, and `em10KneeDownAction` for the other native leg kicks. Their own `pG->pl_type`
and enemy-family dispatch selects only the current character's native behavior; no callback is
used to substitute another character's move.

Manual melee supports all 16 modules of the shared em10 Ganado implementation, IDs `0x10` through
`0x20` except Trader `0x18`. This includes villager, zealot/Garrador, military, JJ, Super Salvador,
and oversized/elite model variants. Ordinary prompt-only type exclusions are deliberately relaxed
for manual actions because their shared Strike/Suplex reaction data exists. Non-Ganado bosses,
objects, dogs, Novistadors, and unrelated enemy modules remain out of scope. Ashley and states
without a supported normal melee action refuse the request without changing player state.

## No-target whiffs versus grab-dependent actions

Only **Ada, HUNK, and Wesker Grapples** may use a null-target whiff. The native leg-kick motion,
sounds, effects, timing, and normal `PlWepHitCheck3` hit checks still run, so a target entering the
strike can be hit normally. These routines use the player's own archive, skip turning toward a
missing target, and never read through a null `pEmCatch`.

Every Strike and Leon/Krauser Grapple requires a valid target. The Strike needs the enemy archive;
Leon/Krauser Grapples use paired target reactions. With a valid target, every character still uses
their normal target-dependent action. The normal prompt paths and their stagger requirements are
unchanged.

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

The normal prompt's stagger/kneeling state is **not** required for manual Strike or Grapple. Its
oversized/elite model-type exclusions are also lifted only for manual actions; all of these variants
use the shared em10 reaction implementation and archives. Ordinary prompts keep both restrictions.
The callbacks still establish the proper enemy and player damage routines, camera flags, motion,
sounds, scoring, and damage timing.

Only one pending request can execute. The request is consumed even if no target is eligible, so an
old tap cannot trigger unexpectedly later. Requests arriving while enemy updates are stopped by a
cutscene/event are also consumed and refused without a whiff. Holding the button does not queue
repeated attacks.
Other prompts and QTEs keep their vanilla behavior. Ada/HUNK/Wesker Grapple can execute a whiff
with no target; target-dependent actions refuse instead.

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
  No-target requests use a native motion only when the current player's own archive actually
  contains it. Every Strike, Leon's Grapple, and Krauser's Grapple refuse safely without a target;
  Ada/HUNK/Wesker Grapples retain their own motion and null-safe hit checks.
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

## Phone-debug follow-up — 2026-12-04

The first phone build exposed a native SIGSEGV in `plMeleeKneeKick -> MotionMove ->
cParts::move` when Krauser used Grapple without an enemy. The native Knee action is a paired
enemy grab/reaction, so it now refuses without a valid target instead of starting with null motion.
The user also reported that Leon's actions did nothing with and without enemies; the old build had
no request-path logs, so that specific failure is **not claimed fixed**.

The USA GameCube disc archives (`G4BE08`, read with the project's bounded reader) established the
actual motion-table boundary. `pl00.drs`, `pl0b.drs`, `pl06.drs`, `pl0a.drs`, and `pl0d.drs` have
133, 125, 133, 146, and 133 entries respectively; all end before `0x29D` and `0x2B4`. Their `0x25`
leg-kick entries exist. The enemy `em12.drs` archive contains the Strike motions. Therefore the
unsafe player-archive fallback was removed for every Strike, rather than substituting another
motion or accepting an out-of-table pointer.

The diagnostic build logs one `melee:` line for each tap, readiness/target-required refusal,
selected target/callback, and shared motion's archive/data pointer. This distinguishes an ignored
request, rejected targeting, native callback dispatch, and invalid motion data on the next phone
test. Targeted native action logic is otherwise unchanged.

The captured audio history shows 7 underruns in 30,000 blocks and increasing compressor/clipping
activity, but no DSP over-budget blocks and no proof of a melee-specific cause. No mixer/compressor
change is made from that evidence alone. The next log should be compared against the timestamped
`melee:` events before attributing audio problems to this feature.

## Second phone-log follow-up — 2026-12-04

The first diagnostic phone test still showed mostly `target=0`. Its spawn log explained why: many
enemies were `0x1b`, while the manual selector had incorrectly accepted only `0x10..0x17`. The
selector and manager fallback now cover the complete shared-em10 family (`0x10..0x20` except
Trader `0x18`). Regression cases prove `0x1b` and `0x20` are accepted and Trader/boss IDs remain
rejected.

The same test also covered the ordinary prompt's oversized types `10`, `13`, `2`, and `0x16`.
Their archives contain the shared Strike/Suplex reaction data, and the project owner explicitly
requested Ganado elite coverage. Manual-only checks now accept these variants through the same
native callbacks without changing ordinary QTE prompts. Selected-target logs include enemy ID and
model type so any remaining range/facing/collision refusal can be distinguished from family
filtering.

## Phone acceptance test

Add both buttons in the overlay editor. Test every character with a valid nearby Ganado and again
with no enemy. Every Strike plus Leon/Krauser Grapple must refuse safely when no target is valid;
Ada/HUNK/Wesker Grapple must use their own leg-kick motion. With a target, verify the real
animation, camera, enemy reaction, sound, and damage, nearest-target selection, and clean rejection
for walls, dead targets, cutscenes, and already-running actions. Preserve the `melee:` logcat lines
from these tests. Confirm knife, normal QTE/action, and Krauser's charged arm controls are unchanged.

## Out of scope

- Manual melee on bosses or enemies without these native routines.
- New custom animations or approximate damage-only imitations.
- Replacing the knife button or auto-answering ordinary QTE prompts.
- Physical-controller/keyboard mappings in the first version (can be added later using the same
  native request API).
