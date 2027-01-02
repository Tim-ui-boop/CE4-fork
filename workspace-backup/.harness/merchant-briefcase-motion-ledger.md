# SDD ledger — plan: docs/superpowers/plans/2026-12-01-merchant-briefcase-animation-parity.md

> **Historical ledger (2026-12-09):** the feature work below landed long ago.
> The current project tip is `ed8e9501` (documentation only over code commit
> `ea4b3350`); use `.harness/memory.md` and
> `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md` as the
> current status source.

Workspace: dedicated `.harness/clones/CE4-fork`, baseline `97c63931`; direct/native execution, no subagents.
Approved design: separate absolute merchant category prices plus per-shop chance; exact direct one/two briefcase selections from 17 weapons; fire/reload 75–150% with synchronized motion; full six-mode audit before the first commit.
Pre-flight: Task 1 merchant options and Task 2 briefcase mask both extend `PcSettings.copyFrom`/`snapshot`; apply edits in sequence and run the reflective full-field test after each. Task 3 extends WeaponStats options independently. No interface conflict.
Ruling: the six merchant chance steps preserve the PC 1/14–1/2 endpoints and are documented as an Android ramp, not recovered PC formulas. Exact direct pairs ignore chance and Force Handgun; impossible fixed-case mandatory loadouts are errors before activation.
Commit gate: no per-task commits. All implementation and the post-feature audit land in one reviewed commit only after every blocking regression is closed.

Handoff saved in `.harness/memory/randomizer-feature-handoff.md` at user request before new chat. Merchant and briefcase offline implemented/tested; motion numeric tests pass but full semantics/patch-chain/real compilation and mandatory audit remain. No feature commit/push/CI. Design and plan restored from exact history copies after automatic rewind.

2026-12-02: user explicitly approved stopping full motion synchronization work. New independent Experimental animation-speed switch is default OFF; Java generation and native both gate it. Removed all unproven TMP/rifle state-transition rewrites and regenerated patch 0265 as five minimal speed hunks. Numeric opt-in/toggle/bounds tests pass. Audit found/fixed two real merchant defects: resale applied a second randomization, and `game_cnt` was incorrectly used as a save-load signal (now `SYS_LOAD_GAME`). Regression checks pass. Nine changed native sources compiled for ARM64 using actual whole-port flags/prelude. Fresh full preparation uses exact Git blob contents to preserve `src/Tools` and `src/tools` on Android's case-insensitive filesystem. Audit written at `docs/superpowers/specs/2026-12-01-randomizer-modes-post-feature-audit.md`. No commit/push/APK install yet.
