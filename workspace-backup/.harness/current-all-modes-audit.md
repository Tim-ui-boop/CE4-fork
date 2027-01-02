# Current all-modes audit working ledger

> **Current-state note (2026-12-09):** this ledger is historical. The current
> tip is `ed8e9501` (documentation only over code commit `ea4b3350`); read `.harness/memory.md` and
> `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md` first.
> Later fixes include retail merchant stock, weapon speed display, and
> stand-in enemy sound archives.

Workspace `.harness/clones/CE4-fork`, branch `true-randomizer` baseline `0e05a637`. Direct execution only/no subagents. Never install APK. Audit/fix existing modes, then report; no commit/push yet.

## Recovery

README was restored exactly from HEAD after early rewind. Later interruption deleted this ledger and focused test; restored exact file-history copies. Latest tracked production changes are intentional and listed below. Always inspect `git status` after interruption; do not restore these fixes away.

## Verified audit results

- Initial 11 existing checks passed. Full Java deal: 500 briefcases, 100 item/key seeds, 200 door seeds, 106/106 modelled rooms.
- Briefcase suspicion disproven: empty pool refused pre-write, previous config preserved; all 136 direct pairs in smallest case have matching preflight/generator results. No Java generation bug fixed.
- Weapon seed-log suspicion disproven: motion rates already gated by experiment. No weapon mechanic change.

## Confirmed defects fixed and focused GREEN

Real prepared-source tests are `.harness/analysis/check_current_mode_audit.py`; final green log `.harness/current-audit-logs/current_mode_all_focused_green2.log`.

1. Merchant stock lifecycle: old patch 0262 remapped persistent array once via latch/seed marker; later tables bypassed/collided and latch could survive games. New model maps each vanilla table as ingested (`merchantReplacementId`); `stockDataAdd` maps entries and passes mapped entry to `add_stock`; `stockDataAddOnceMapped` handles Full Shop vanilla tables. Generated bonus items stay direct. Removed latch, marker, whole-array remap. Tests green for early/later/revisit/load/OFF, Full Shop + Replace, no restock/double map.
2. Magnum ammo: patch 0263 no longer rejects item id 0. Real `EmSetDropItem` test green.
3. Drop percentage: declined ordinary eligible rolls now return -1 and patch suppresses the drop; 0 means none, 100 means generated. Feature OFF/excluded enemy returns 0 => vanilla `RandomItemSet`; explicit key override remains 1 even at 0. Real runtime/call-site tests green.
4. Same-size/same-second cache: config/items/doors readers now compare `st_mtim.tv_nsec` in addition to seconds/size. Tests force same-length writes in same second with different ns; all reload correctly. Previously config stayed seed42 instead of43, item05 instead of06, door02 instead of03.
5. Documentation: `RandomizerUi` guide/drop note/door note now accurately describe category price bands, per-new-merchant stock, experimental animation, 17 individual briefcase weapons, ordinary drop suppression, and door graph vs real-game proof. `DoorShuffle` comments/seed log now scope zero-one-way/stranded-key claims to the graph.

## Production files intentionally modified

- `port/whole/patches/0262-true-merchant-randomizer.patch`
- `port/whole/patches/0263-true-item-randomizer.patch`
- `port/whole/runtime/randomizer_config.cpp`
- `port/whole/runtime/randomizer_items.cpp`
- `port/whole/runtime/randomizer_doors.cpp`
- `port/android-decomp/app/src/main/java/com/ast/re4decomp/RandomizerUi.java`
- `port/android-decomp/app/src/main/java/com/ast/re4decomp/DoorShuffle.java`

No Java mechanic changes. No README change. No APK install.

## Build/test evidence

- Fresh real preparation succeeded at `.harness/current-mode-audit-prepared4` after final merchant/drop patches.
- Actual ARM64 compilation succeeded for prepared merchant.cpp + em_sub.cpp and runtime randomizer_config/items/doors, objects in `$HARNESS_SCRATCH/current-mode-arm64`; used real whole-port include/prelude/flags.
- `git diff --check` clean before UI doc edits; rerun final.
- Post-fix original suite: 10 pass + obsolete merchant save-signal source check failed because it looked for removed latch/marker. Replaced `.harness/analysis/check_merchant_save_signal.py` with behavioral harness delegate; it passes.
- Final job 24 completed: all 13/13 checks pass. See `.harness/current-audit-logs/final_suite_summary.txt` and `final_*.log`.
- Final `check_path_case.py`: 4602 tracked paths, no clashes. `git diff --check` clean.
- Audit written: `docs/superpowers/specs/2026-12-03-randomizer-modes-deep-audit.md` (untracked until commit).
- CURRENT STATE: audit/fix work complete locally, seven modified production files + new audit doc, no commit/push/CI/APK install. Next decision is user review/publish, not more guessing at features.

## Helper files

- `.harness/analysis/check_current_mode_audit.py`: real Java + exact prepared native functions/runtime. Use `RE4_AUDIT_TREE=$PWD/.harness/current-mode-audit-prepared4/tree` for fast rerun; no env => fresh prepare. Executables must be in `$HARNESS_SCRATCH` (shared storage noexec).
- `.harness/analysis/regenerate_current_merchant_patch.py`: generated valid 0262 from real pre-0262 `.orig` + before/after source, avoiding hand hunk errors. Do not run blindly after base tree disappears.
- Patch 0262 was regenerated from actual prepared source; dry-run and full whole_prepare pass. Do not hand-edit hunk counts without validation.

## Remaining work/report

- Write new `docs/superpowers/specs/2026-12-03-randomizer-modes-deep-audit.md` after final suite result.
- Honest open limitations: real-phone full-game/save/revisit testing; independent enemy master toggle; true Plaga/shield mechanics; nine-room door model not geometry/script proof; experimental motion needs device test; no PC seed parity. No new CI build/commit/push yet.
