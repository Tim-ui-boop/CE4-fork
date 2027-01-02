# Luis follow-up handoff — 2026-12-13

This summary reflects the state at writing time; check GitHub and the repository before acting because CI or source may have moved on.

## Current state

Playable Luis was implemented in patches 0294–0297. Latest commit: `7f904bca` on `true-randomizer`, also pushed to `ci/true-randomizer`. GitHub Actions run [49016661177](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/49016661177) succeeded; artifact `CubeEvil4-core-debug-apk`, 26,101,280 bytes. User explicitly says this build is **not yet phone-tested**.

## What the latest build changes

- Correct Luis handgun pitch-blend order in patch 0297.
- Initialize rifle firing timer (the previous code used `motionRate` before assigning it).
- Prevent rifle scope from reopening after aim is released during reload.
- Route the three regular player hurt-grunt cues to Luis's loaded partner bank when available; reload Luis archive at room entry because the room transition clears enemy sound banks.

Earlier fixes: patch 0295 fixed case-screen/weapon-change/life-meter bugs caused by absent `pl_type` 6 cases and an invalid disc read loop. Patch 0296 added Luis to the gun-aim gate and dispatched his own motion-key sounds through partner banks.

## Evidence / remaining uncertainty

- Latest local checks passed before CI: `whole_prepare.py`; `port/tests/test_luis_player_sources.py` (17 tests); `port/tests/test_weapon_motion_sources.py` (3 tests); `port/tools/check_path_case.py` (4,723 tracked paths); staged diff whitespace check allowed blank-at-EOL in unified patch context.
- Prior phone log had 7 `MotionMoveCore(): Pl, Invalid parts 110` occurrences; relation to aim/laser/scope behavior is unproven.
- Hurt cue 9 is confirmed by `cSubLuis::moveDie()` (`src/pl14/pl14.cpp`); the regular hurt grunts (player IDs 9–11) were mapped to it, but this mapping has not been validated on the phone. Other Luis voice lines may still be Leon's or absent.
- Scope release guard covers release during rifle reload. More general scope/zoom exit and other zoom-capable weapons still need testing.
- Latest build has no phone results yet. Avoid claiming the reported issues are resolved until the user reports results.

## Next session

First confirm commit/workflow state and ask the user to test build 49016661177. Focus on: handgun/magnum aim (laser and hands), rifle scope entry/exit, firing and reload, hurt and other Luis voices, and whether the invalid-parts warning persists. Ask for the exact weapon/action/state if a bug remains, plus a fresh error-report log. If an actual root cause is established, add a focused source regression before editing; keep patches in `port/whole/patches/` and preserve reconstructed `src/`/`include/` matching sources.

## Useful references

- Design and detailed patch history: `docs/superpowers/specs/2026-12-12-playable-luis.md`
- Luis regressions: `port/tests/test_luis_player_sources.py`
- Newest patch: `port/whole/patches/0297-luis-aim-pose.patch`

## Suggested skills

- `systematic-debugging`
- `test-driven-development`
- `verification-before-completion`
- `android-build` (for CI/build workflow guidance; project policy requires GitHub Actions and no phone installation by the agent)
