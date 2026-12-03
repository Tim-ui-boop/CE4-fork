# Manual melee overlay implementation plan

> Execute directly in this session; no subagents (standing user constraint). Follow TDD: write each
> focused regression first, watch it fail for the expected reason, then implement the smallest fix.
> Do not install an APK. Do not commit/push this feature or the existing audit fixes until the user
> asks after final review.

**Design:** `docs/superpowers/specs/2026-12-03-manual-melee-overlay-design.md` (approved, including
no-target whiffs; HUNK Neckbreaker and Leon Grapple require a target).
**Baseline:** `true-randomizer` at `0e05a637` plus the uncommitted all-modes audit fixes. Preserve
those fixes and do not mix their tests into feature behavior.

**Completion update (2026-12-04):** Tasks 1–3 and the available Task 4 offline checks are complete.
Review found and fixed one extra cutscene case: enemy-stopped frames now consume and refuse a tap so
it cannot fire later. All four melee suites and all 13 randomizer checks pass on the final tree. At
the owner's request, the full Android host/native/APK verification is deferred to GitHub Actions;
the owner also requested the final commit and CI run. See the design document's verification section.

## File map

- `port/android-decomp/app/src/main/java/com/ast/re4decomp/CoreTouch.java`: register `Strike` and
  `Grapple`, route press edges to a host callback without emitting GameCube buttons.
- `port/android-decomp/tests/CoreTouchTests.java`: host-side proof of labels/callbacks/no GC input.
- `TouchControls.java`: expose the new host callback to `CoreActivity`.
- `TouchStyle.java`: readable character-neutral labels/fallback looks for all four skins.
- `CoreActivity.java`: forward overlay requests to the existing native cheat-action command.
- `CoreBridge.java`: `meleeAction(kind)` wrapper: command 26 Strike, 27 Grapple.
- `port/whole/runtime/core_api.cpp`: commands 26/27 queue the native request using existing IPC.
- `port/whole/runtime/cheats.cpp`: atomic pending-kind request, consumed once on the game thread.
- `include/pl_sub.h` and `src/game/pl_sub.cpp` through new patch `0266`: shared character-native
  player routines and no-target whiff dispatch, available both with and without em10 loaded.
- `src/game/em.cpp` through patch `0266`: when no supported enemy can consume a request, perform a
  legal whiff/refusal on the main game thread.
- `src/em10/em10.cpp` through patch `0266`: nearest-target selection, normal callback dispatch, and
  null-safe shared player routines. Preserve ordinary prompt paths and HUNK's target sequence.
- `.harness/analysis/check_manual_melee.py`: behavioral native tests using the real prepared
  functions with small engine-boundary stubs, plus source preparation and compilation gates.
- `docs/superpowers/specs/2026-12-03-manual-melee-overlay-design.md`: record final behavior and
  verification after implementation.

## Task 1 — Overlay actions and native command, test first

1. Extend `CoreTouchTests` with a fake host expecting `melee(1)`/`melee(2)`. Assert Strike/Grapple
   are registered with RetroTouch labels, a down event calls only the requested host action, up does
   not repeat it, ordinary buttons are unchanged, and `reset()` emits no melee request.
2. Run the focused host test and watch it fail because the actions do not exist.
3. Add `STRIKE`/`GRAPPLE` action ids and labels in `CoreTouch`; route only `down` to `Host.melee`.
   Add the callback through `TouchControls.Host` and `CoreActivity.touchHost`. Add readable
   character-neutral labels in `TouchStyle` without changing knife/QTE/charged-arm actions.
4. Add `CoreBridge.meleeAction(int kind)` as a small Java wrapper over `cheatAction(25 + kind)`.
   `CoreActivity` calls it only for kinds 1/2. Do not add physical-controller/keyboard mappings or
   force buttons into existing saved layouts.
5. Run `CoreTouchTests` and the existing CoreInput/ActionMap host tests. Compile the Android Java
   sources with the existing stubs/checks.

## Task 2 — Atomic native request and no-target behavior, test first

1. In `.harness/analysis/check_manual_melee.py`, compile the real request functions and shared
   player-dispatch routine with small fixtures. Required failing cases:
   - command kind 1 queues Strike once, kind 2 queues Grapple once, invalid kinds are ignored;
   - no-target Leon/Ada/Krauser/Wesker Strike uses only that character's native player routine;
   - no-target Ada/Krauser/HUNK/Wesker Grapple uses only the appropriate leg-category routine;
   - no-target HUNK Strike and Leon Grapple refuse without changing player state;
   - Ashley and a busy/dead/cutscene player refuse;
   - null `pEmCatch` never dereferences a target, uses the player's own archive, and retains the
     normal hit checks.
2. Watch these tests fail before production changes.
3. Add atomic `re4_melee_request(kind)` / `re4_melee_take()` to `cheats.cpp`. Map core commands
   26/27 in `core_api.cpp`; return the existing queued-result convention. Do not use a cheat bit or
   persistent randomizer config.
4. Through `port/whole/patches/0266-manual-melee-actions.patch`, move the reusable player-side
   `plem10Kick`, `plem10Kick2`, `plem10Showtay`, `plem10FS`, and `plem10KneeKick` logic into shared
   main-DOL routines in `pl_sub.cpp`. Keep names/signatures explicit in `pl_sub.h`. Make target
   access null-safe: use the player's own archive and skip target-turning when `pEmCatch == 0`.
   Keep the original hit volumes, sounds, motion ids, hand visibility, timing, and cleanup.
5. Add `plMeleeWhiff(kind)` and a common player-eligibility check. Refuse HUNK Strike and Leon
   Grapple without a target; dispatch all other approved no-target combinations exactly as the
   design table requires. Never substitute another character's routine.
6. In `cEmMgr::move`, if no live supported Ganado can consume the pending request, consume it and
   perform the legal whiff/refusal. This makes whiffs work in genuinely empty rooms.
7. Run the focused native tests red-to-green and compile the changed main units for ARM64 with the
   real whole-port flags.

## Task 3 — Nearest-target selection and character-native callbacks, test first

1. Add real prepared-function tests with two or more candidate enemies. Verify nearest valid wins;
   dead, unsupported-type, behind, too-far, vertically incompatible, blocked-line, and incompatible
   damage-state targets are rejected. Verify a rejected target does not prevent a legal whiff.
2. Verify callback dispatch independently for every supported `pl_type`:
   - Strike: Leon/Ada normal strike, Krauser double roundhouse, Wesker Shotei, HUNK only his
     Neckbreaker sequence; no cross-character fallback.
   - Grapple: Leon's native enemy-family Grapple, Ada Back Kick, Krauser Knee, HUNK Riot Kick,
     Wesker Axe Kick.
   - HUNK Strike rejects a target whose active parasite rules out the normal Neckbreaker rather
     than borrowing another character's action.
   - Ordinary prompt callbacks still have their original behavior.
3. Watch the targeting/dispatch tests fail before implementation.
4. In the em10 hook, consume one pending request on the game thread. Inspect `EmMgr`'s active list
   using shared validation derived from `em10ActEvtSetKick`/`em10ActEvtSetFS`, deliberately omitting
   only the stagger prerequisite. Choose the nearest valid target.
5. With a target, call the existing `em10KickAction`/`em10FSAction`. Change their reusable
   `SetPlDamage` callbacks to the shared main-DOL routines from Task 2; preserve HUNK's special
   target-driven Neckbreaker path and all enemy reaction routines. With no valid target, call the
   shared whiff/refusal function instead.
6. Run all focused native tests, fresh `whole_prepare.py`, and ARM64 compilation of every changed
   prepared/main/runtime unit. Check patch hunk validity with a real preparation, not text claims.

## Task 4 — Full regression, review, and handoff

1. Run the new manual-melee suite plus `port/android-decomp/tools/test_host.sh`, the 13-check final
   randomizer suite used by the completed audit, `check_path_case.py`, and `git diff --check`.
2. Review the complete diff separately as (a) prior randomizer fixes and (b) this feature. Confirm
   no audit behavior was reverted and no cross-character motion assignment exists.
3. Update the design/audit notes with actual test evidence and explicit phone steps. Save a concise
   workspace ledger for interruption recovery.
4. Report exactly what is implemented and verified, what remains unproven on a phone, and that no
   commit/push/CI/APK installation has occurred. Ask for review before publishing both work sets.

## Phone acceptance checks after a CI build is requested

- Add Strike and Grapple through the overlay editor; verify saved positioning and no forced changes
  to old layouts.
- Test Leon, Ada, Krauser, HUNK, and Wesker with targets and empty rooms. Confirm only the current
  character's moves; HUNK Neckbreaker and Leon Grapple refuse with no valid target.
- Confirm nearest-target selection, wall/dead/busy-target refusal, normal damage/reactions/sound,
  and one action per tap.
- Confirm knife, ordinary QTE/action button, grapple escapes, and Krauser's charged arm are
  unchanged.
