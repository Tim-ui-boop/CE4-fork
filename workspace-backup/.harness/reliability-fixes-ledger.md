# SDD ledger — plan: docs/superpowers/plans/2026-12-01-randomizer-reliability-fixes.md

> **Historical ledger (2026-12-09):** the reliability work below landed in
> `97c63931` and later. The current tip is `ed8e9501` (documentation only over
> code commit `ea4b3350`); read
> `.harness/memory.md` and
> `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md` first.

Workspace: existing dedicated `.harness/clones/CE4-fork` clone on `true-randomizer` at `41d98e36`; no master work and no linked worktree needed. Baseline offline UI, loot, native, and full True Randomizer checks all passed before these edits.
Pre-flight: Task 2 produces `PcSettings.copyFrom`/`snapshot`; Task 3 consumes the same UI result flow. No signature conflict. Task 1 is native-only.
Ruling: complete PC presets cover `PcSettings` and all per-randomizer enable switches, but preserve the separately stored enemy pool/ratio options — this matches the approved design; wrong inclusion would silently erase the player's enemy pool choices.
Execution: direct/native as explicitly requested; no subagents.

Progress: native and UI regression tests watched RED then GREEN. Complete native, UI, loot, and True Randomizer offline checks passed. Merchant patch 0262 dry-run applied successfully to `$HARNESS_SCRATCH/ce4prepare2/tree`. Legacy `check_true_stage2.py` remains stale (omits current EnemyShuffle dependencies); the complete `check_true_fixes.py` covers those sources.
Recovery: automatic interruption rewind restored baseline Java and deleted the UI harness; exact completed versions were recovered from file history and re-verified before commit.
Commit: `97c6393109860c799e5ca449fd3c280c415b8f8c`, pushed to `true-randomizer` and `ci/true-randomizer` without force.
CI: run `46704355254` succeeded in 8m59s. Artifact `15517718820` (24,711,338 bytes), versionCode `12360`; ARM32/ARM64, signing setup, APK assembly and upload verified. Work is ready for user installation/playtest; no APK installed by the agent.
