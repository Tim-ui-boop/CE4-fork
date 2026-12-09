# Manual melee overlay — Task 2 handoff for the next chat

> **Completion addendum (2026-12-04):** Task 3 is now implemented and offline-verified, including
> nearest-target selection, HUNK's real Neckbreaker, Leon's enemy-family Grapple, and one-shot
> cutscene refusal. The Task 3 instructions below are retained only as historical context. Current
> behavior and final evidence are in `2026-12-03-manual-melee-overlay-design.md`.

> **Current-state addendum (2026-12-09):** the user confirmed all character melees, including
> elites, on the phone. The verified stand-in archive sound-mapping fix in `ea4b3350` does not
> change the melee system. Start from
> `2026-12-09-current-state-and-next-steps.md` for the current project state.

Date: 2026-12-03
Workspace: `.harness/clones/CE4-fork` on `true-randomizer`
Execution constraint: work directly, **no subagents**. User is not a programmer and has no PC. Never
install the APK for them. Do not commit/push until they review the completed feature.

## 1. Completed earlier in this chat: randomizer audit fixes

The all-modes audit and four defect fixes remain uncommitted. Final audit results were **13/13 checks
passing**, fresh source preparation, five changed native units compiled for ARM64, clean diff check,
and 4,602 paths without case clashes.

Report: `docs/superpowers/specs/2026-12-03-randomizer-modes-deep-audit.md`.

Do not revert or duplicate these files:

- `RandomizerUi.java`, `DoorShuffle.java`
- patches `0262` / `0263`
- runtime `randomizer_config.cpp`, `randomizer_items.cpp`, `randomizer_doors.cpp`

## 2. Manual melee: approved behavior

Two optional RetroTouch actions are added through the editor, never forced into old layouts:

- **HIT** = Strike (head category).
- **GRAB** = Grapple (leg category). Short labels were required by the existing five-character
  RetroTouch layout constraint.

They do not emit GameCube A/B/L/R input and do not replace knife, ordinary QTE/action, or Krauser's
charged arm. With a valid target, no stagger is required (targeting is Task 3). Non-grab actions can
whiff with no enemy. Only HUNK's Neckbreaker and Leon's Grapple require a target.

Character-exclusive dispatch must remain exact:

| Character | Strike | Grapple | No-target Strike | No-target Grapple |
|---|---|---|---|---|
| Leon | Roundhouse | Side Kick or enemy-family Suplex | Yes | **No** |
| Ada | Fan Kick | Back Kick | Yes | Yes |
| Krauser | Double Roundhouse | Knee strike | Yes | Yes |
| HUNK | Neckbreaker | Riot Kick | **No** | Yes |
| Wesker | Shotei / Thrust Punch | Axe Kick | Yes | Yes |
| Ashley | None | None | No | No |

Do not let HUNK's Neckbreaker or any other exclusive motion leak into another character. In
particular, Ada's Strike uses `plMeleeKick`, **not** Wesker's `plMeleeShowtay`.

Approved design: `docs/superpowers/specs/2026-12-03-manual-melee-overlay-design.md`.
Implementation plan: `docs/superpowers/plans/2026-12-03-manual-melee-overlay.md`.

## 3. Task 1 — COMPLETE: overlay and command bridge

Changed:

- `CoreTouch.java`: registered `strike` / `grapple`, app-only press-edge callbacks, labels HIT/GRAB.
- `CoreTouchTests.java`: new input/layout expectations.
- `TouchControls.java`, `CoreActivity.java`: host callback.
- `TouchStyle.java`: text looks for the two actions.
- `CoreBridge.java`: `meleeAction(kind)` maps kind 1/2 to commands 26/27.
- `core_api.cpp`: forwards commands 26/27 to `re4_melee_request(kind)`.

Verified:

- `CoreTouchTests`: **384 checks passed**.
- `ActionMapTests`: **70 checks passed**.
- `CoreInputTests`: **1,861 checks passed**.
- `check_ui_java.py`: no warnings/errors; RandomizerUi and eight deal classes compile.

## 4. Task 2 — COMPLETE: atomic requests and no-target routines

### Request queue

New `port/whole/runtime/manual_melee_request.cpp` implements:

- `re4_melee_request(kind)`: accepts only 1/2, stores one pending request, returns queued result 3.
- `re4_melee_take()`: atomically consumes the request once.

Registered in `port/whole/CMakeLists.txt`. `core_api.cpp` and the request unit compile for ARM64.

### Shared player routines

`port/whole/patches/0266-manual-melee-actions.patch` is a **valid, freshly prepared patch**, 461
lines/15,239 bytes at handoff. It adds:

- declarations in `include/pl_sub.h`;
- shared routines in `src/game/pl_sub.cpp`, extracted from the full real em10 functions:
  - `plMeleeKick` (Leon/Ada and leg-category HUNK/Wesker),
  - `plMeleeKick2` (Krauser double roundhouse),
  - `plMeleeShowtay` (Wesker palm strike),
  - `plMeleeKneeKick` (Krauser knee),
  - `plMeleeFS` (Leon target-dependent Grapple, with a null guard for later Task 3 use);
- original motion/hit/sound/effect/cleanup logic, not shortcut approximations;
- null-safe archive selection (`em ? em->subArc : pG->pPlayer`) and null-safe turning;
- `plManualMelee(kind, target)` dispatch and player-state checks;
- an empty-room fallback in `cEmMgr::move`.

Actual native motion IDs verified: Leon/Ada head Strike `0x29D`, leg category `0x25`, Krauser Strike
`0x29D`/`0x29E`, Krauser Knee `0x2B4`, Wesker Shotei `0x2B4`. Do not substitute the earlier draft's
shortcut motions.

### Important incomplete boundary

Task 2 deliberately does **not** implement nearest-enemy targeting yet:

- With no live Ganado id `0x10..0x17`, `cEmMgr::move` consumes the request and calls
  `plManualMelee(kind, 0)`, producing a legal whiff or target-required refusal.
- With a live Ganado, the request remains pending for Task 3.
- `plManualMelee` currently returns 0 for HUNK Strike and Leon Grapple even with a target; those
  target-driven native sequences must be wired in Task 3.
- Therefore **the feature is not ready for phone playtesting or release yet**.

## 5. Task 2 verification actually run

All of these passed after the final patch:

```sh
python3 .harness/analysis/check_manual_melee.py
RE4_MELEE_TREE="$PWD/.harness/manual-melee-prepared/tree" \
  python3 .harness/analysis/check_manual_melee_whiff.py
python3 .harness/analysis/check_manual_melee_empty_room.py
python3 .harness/analysis/check_ui_java.py
```

Results:

- request queue validates kinds and consumes each tap exactly once;
- character-specific no-target routines and native motion IDs pass;
- null-target routines use the player's own archive, do not dereference `pEmCatch`, and retain native
  hit checks (Krauser Knee uses its native enemy-reaction path rather than a direct hit-volume check);
- HUNK Strike and Leon Grapple refuse no-target activation without changing player state;
- Ashley, dead player, and busy player refuse;
- empty rooms consume one request once; unsupported/dead enemies do not block fallback; a live
  Ganado leaves the request for Task 3;
- fresh `whole_prepare.py` succeeded with patch 0266;
- ARM64 compilation succeeded for prepared `game/pl_sub.cpp`, `game/em.cpp`,
  `manual_melee_request.cpp`, and `core_api.cpp` with the real port flags;
- `git diff --check` clean.

Support scripts:

- `.harness/analysis/check_manual_melee.py`
- `.harness/analysis/check_manual_melee_whiff.py`
- `.harness/analysis/check_manual_melee_empty_room.py`
- `.harness/analysis/build_manual_melee_patch.py` generated the current 0266 from real em10 source.
  **Do not rerun it blindly after starting Task 3**, because it would overwrite targeted additions.

Prepared tree for quick tests: `.harness/manual-melee-prepared/tree`.

## 6. Next chat: start Task 3, test-first

1. Read this handoff plus the design/plan. Check `git status` and file_history after any interruption;
   do not restore away the existing audit or melee work.
2. Write failing native targeting tests using real prepared em10 functions and a small enemy-manager
   fixture: nearest valid target wins; dead, behind, too-far, blocked-line, unsupported, and engaged
   targets reject; a rejected target still allows a legal whiff.
3. Add the em10 consumer for `re4_melee_take()` so Ganado rooms consume each request once even when
   targeting fails. Consume on the game thread; never leave a rejected tap pending for a later room.
4. Use `EmMgr.getActiveWork()/getNext()` and checks derived from `em10ActEvtSetKick` /
   `em10ActEvtSetFS` (range, facing, height, supported type, clear line, HP/player state), deliberately
   omitting only the stagger prerequisite. Choose the nearest valid target.
5. With no valid target, call the Task 2 whiff/refusal path. With a target, preserve the real
   character/enemy callbacks:
   - ordinary Leon/Ada/Krauser/Wesker callbacks can use the shared Task 2 routines;
   - **trace and reuse HUNK's actual target-driven Neckbreaker sequence**, including
     `plem10NeckBreak`, enemy reaction state, and parasite restrictions; `plManualMelee` intentionally
     refuses it until this is wired;
   - **wire Leon's enemy-family Grapple correctly** through the native `em10FSAction` logic and the
     shared `plMeleeFS`; do not guess Suplex with no target.
6. Replace em10 callback pointers with the shared routines where appropriate, avoiding divergent
   duplicate player logic. Preserve HUNK's target-only routine and ordinary prompt behavior.
7. Prove per-`pl_type` dispatch, no cross-character animations, no repeated requests, then fresh
   preparation and ARM64 compilation of every changed unit.

## 7. Remaining after Task 3

- Task 4: full Android host suite, the audit's 13-check randomizer suite, new melee tests,
  `check_path_case.py`, diff check, and all changed ARM64 units.
- Task 5: separate review of audit fixes versus melee feature; update design/verification docs and
  report. No commit/push/CI/APK installation without the user's approval after review.

## 8. Current repository state

Everything is **uncommitted**. There is no new CI build and no APK installed. In addition to the
completed audit files, the melee work modifies the Task 1 Java files, `CMakeLists.txt`, `core_api.cpp`,
and adds `manual_melee_request.cpp`, patch `0266`, the design/plan/handoff documents, and `.harness`
test helpers. Preserve all of them when continuing.
