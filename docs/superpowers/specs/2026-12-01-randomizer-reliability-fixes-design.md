# True Randomizer Reliability Fixes — Design

Date: 2026-12-01
Branch: `true-randomizer`
Baseline: `41d98e3680c587a93dcde4a20a3c3c085b772852`

## Intent

Make the controls already shown in the launcher honest and predictable before adding more
randomizer features. This is the repair scope approved by the player after the source audit
of the latest successful APK build.

## Goals

1. **Weapons OFF means all weapon/gameplay changes are off.** Firepower, capacity, firing
   speed, knife damage, ammunition/grenade stack caps, and Leon/Ashley starting health must
   all return their vanilla values when `weapons=0`.
2. **The merchant case/armor price toggle covers the real Tactical Vest purchase.** Preserve
   the special merchant stock ID `0xFE` mapping and protect key items, but do not exclude the
   actual vest item ID `0x37` from that category.
3. **A preset is a complete settings replacement.** Copy every nested setting and every
   per-randomizer enable switch, then save the result. Enemy pool/ratio options that live in
   separate preference stores remain explicit user choices rather than being silently reset.
4. **One generation uses one immutable settings snapshot.** Disable settings, preset, seed,
   Roll, Randomize Now, and Turn Off while a deal runs. Snapshot every setting before starting
   the worker. The completion dialog must always contain the current deal's result; the Seed
   Log is a separate, explicitly labelled action and must never replace an error message.
5. **Enemy labels describe current behavior.** Plaga/Shield HP settings are host-health
   multipliers, not true Plaga-health or shield-resistance mechanics.

## Non-goals

- No new merchant, briefcase, enemy-type, or door generator features in this repair.
- No claim of PC seed-for-seed parity or real Plaga/shield mechanics.
- No changes to the enemy model/module research or Ashley/model behavior.
- No APK installation by the agent; the player installs and playtests the CI artifact.

## Approaches

1. **Selected: targeted reliability patch.** Add focused regression tests, make the smallest
   changes in the existing Java/C++ paths, and verify the whole current deal. This isolates
   user-facing defects without mixing them with unfinished roadmap phases.
2. **Rejected: implement every missing PC feature at once.** That combines unrelated merchant,
   inventory, combat, and progression risks and would make playtest failures difficult to
   attribute.
3. **Rejected: hide unfinished controls.** Existing settings and seeds remain usable; only
   misleading descriptions change. Real new mechanics remain a later, separately tested phase.

## Verification and handoff

Add tests that fail on the baseline for each repaired behavior, then show them passing after
the fix. Re-run Java compilation, native C++ tests, loot/briefcase checks, the complete offline
campaign/door checks, and patch application/compilation checks available on the phone. Review
the complete diff before committing. Push `true-randomizer` and `ci/true-randomizer`, wait for
the real GitHub Actions APK build, and report exactly which behavior still needs a phone
playtest.
