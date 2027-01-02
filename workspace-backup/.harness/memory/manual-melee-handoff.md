# CE4 manual melee — confirmed-working handoff (2026-12-04)

> **Current-state addendum (2026-12-09):** manual melee remains phone-confirmed
> and should not be rewritten. The project tip is now `ed8e9501` (documentation
> only over code commit `ea4b3350`); read
> `.harness/memory.md` and
> `docs/superpowers/specs/2026-12-09-current-state-and-next-steps.md` first.

## Current state

Latest commit: `26b0fc6d945b29f8afe4e9b9d0ed929196a21371` (`Support all Ganado families for manual melee`), on both `true-randomizer` and `ci/true-randomizer`. Working tree clean. GitHub Actions run **47354304361** is green. Artifact **15851882528**, `CubeEvil4-core-debug-apk`, 24,702,765 bytes. User installed and explicitly confirmed: **all melees work correctly, including elites**. No APK was installed by the agent.

Earlier commits in the same feature:
- `7fe8e2d0c96242e69c27e06cd809c55996e7c028`: initial optional HIT/GRAB overlay, native request queue, character routines, targeting, randomizer audit fixes.
- `b54ac9ddbf98392bfeb3bf6df25e9bb02343f93e`: fixed unsafe no-target actions and added `melee:` diagnostics after Krauser crash/Leon inactivity.
- `26b0fc6d945b29f8afe4e9b9d0ed929196a21371`: full Ganado-family and elite-model coverage after second phone log showed excluded id `0x1b`.

## Final player behavior

Buttons are optional RetroTouch actions added through the layout editor, not forced into old layouts. They do not replace knife, ordinary QTE/action controls, or Krauser's charged arm.

| Character | Strike (kind 1) | Grapple (kind 2) | No-target behavior |
|---|---|---|---|
| Leon | Roundhouse | Side Kick or enemy-family Suplex | Both require a valid target |
| Ada | Fan Kick | Back Kick | Strike requires target; Grapple may whiff |
| Krauser | Double Roundhouse | Knee strike | Both require a valid target |
| HUNK | Neckbreaker | Thrust/Riot Kick | Strike requires target; Grapple may whiff |
| Wesker | Shotei/palm strike | Chikyo Chagi/Axe Kick | Strike requires target; Grapple may whiff |
| Ashley | none | none | refuses safely |

Every Strike requires an enemy because its motion comes from the enemy archive. Leon/Krauser Grapples require paired enemy reactions. Only Ada/HUNK/Wesker Grapple uses player motion `0x25`, which exists in their player archives, and may safely whiff. No dummy enemies, custom damage approximations, or cross-character animations.

Targeted requests choose the nearest valid enemy using HP/alive state, range, facing, height, enemy family/type, collision lines, existing damage/melee state, and player readiness. Requests are one-shot and consumed even when rejected, including enemy-stopped cutscenes/events, so old taps cannot fire later. Busy/dead/caught players refuse safely. Ordinary QTE prompts keep their vanilla requirements.

Enemy coverage is all 16 shared-em10 modules, ids `0x10..0x20` except Trader `0x18`: villagers, zealots/Garrador, military Ganados, JJ, Super Salvador, and oversized/elite types. Manual-only prompt restrictions for oversized types `10`, `13`, `2`, and `0x16` are lifted because their shared Strike/Suplex reaction archives exist. Ordinary prompts retain those restrictions. Non-Ganado bosses, dogs, Novistadors, objects, and unrelated modules remain out of scope.

## Root causes learned from phone logs and USA disc evidence

1. **Krauser no-target Grapple crash:** native SIGSEGV in `plMeleeKneeKick -> MotionMove -> HermiteInterpolation/cParts::move`. Knee is a paired enemy grab/reaction and cannot start with null motion/target.
2. **Unsafe no-target Strikes:** player archives cannot supply the Strike motions. USA `G4BE08` disc tables have `pl00` 133, `pl0b` 125, `pl06` 133, `pl0a` 146, and `pl0d` 133 entries, all ending before `0x29D` and `0x2B4`. The required Strike data exists in enemy archives. Only player motion `0x25` is valid for safe whiffs.
3. **Mostly `target=0` in the second diagnostic build:** many spawned enemies were `0x1b`, but the selector wrongly accepted only `0x10..0x17`. Expanding to the full shared-em10 family fixed it. User confirms the result on phone.
4. **Oversized/elite exclusions:** these are ordinary prompt restrictions, not missing shared em10 implementation/reaction data. Manual-only inclusion is valid; ordinary prompts were not changed.
5. **Cutscene delay:** enemy-stopped frames could leave a tap pending. They now consume and refuse it without a whiff.
6. **Audio:** old logs showed occasional underruns and compressor/clipping activity but no DSP over-budget blocks. No mixer/compressor change was made. User now confirms **audio is fine and Krauser melee no longer breaks audio**. The separate general enemy-randomizer audio problem is outside this melee feature and must not be used as evidence against it.

## Important implementation files

- `port/whole/patches/0266-manual-melee-actions.patch`: shared player routines, `plManualMeleeReady`, target requirements, `cEmMgr::move` fallback/cutscene consumption, full-family em10 selector, native callbacks, `melee:` diagnostics.
- `port/whole/runtime/manual_melee_request.cpp`: atomic one-slot request queue (`re4_melee_request`/`re4_melee_take`).
- `port/whole/runtime/core_api.cpp`: commands 26/27 -> kinds 1/2.
- `port/whole/CMakeLists.txt`: registers the request unit.
- Java: `CoreTouch.java`, `TouchControls.java`, `TouchStyle.java`, `CoreActivity.java`, `CoreBridge.java`, `CoreTouchTests.java`.
- Design/debug record: `docs/superpowers/specs/2026-12-03-manual-melee-overlay-design.md`.
- Generator: `.harness/analysis/build_manual_melee_patch.py` (workspace-level, not repo). It preserves unified-diff context and cleans only added-line trailing whitespace.
- Tests: `.harness/analysis/check_manual_melee.py`, `check_manual_melee_whiff.py`, `check_manual_melee_empty_room.py`, `check_manual_melee_targeting.py`.
- Prepared tree for quick tests: `.harness/manual-melee-prepared/tree`.
- USA disc evidence/extracted archives: workspace `Resident Evil 4 (USA) (Disc 1)/...iso`, Disc 2 equivalent, and `.harness/disc-melee/`. Use `port/tools/original_import/gcm.py` and `tools/drs.py` bounded readers; do not modify ISOs.

## Verification already completed

- All four melee suites pass, including one-shot queue, null safety, no-target matrix, cutscene refusal, full family `0x1b`/`0x20`, Trader rejection, oversized/elite types, per-character native callbacks, and motion archives.
- All 13 randomizer regression checks pass on the final tree.
- Fresh `whole_prepare.py` succeeds with all patches.
- `check_path_case.py`: 4,608 tracked paths, no clashes; staged diff checks clean.
- ARM64 compilation passed for `src/game/pl_sub.cpp`, `src/game/em.cpp`, and `src/em10/em10.cpp` with whole-port flags.
- GitHub run 47354304361: ARM32 and ARM64 native builds, APK assembly, and upload all green.
- User phone acceptance: **all melees and elites working correctly**.

## Next chat guidance

Do not re-diagnose or rewrite the working melee system. Start from commit `26b0fc6d` and its artifact. User has confirmed all character melee actions, elites, and melee audio are working. Remaining work is only optional broader playtesting; the general enemy-randomizer audio issue is a separate topic. Keep target requirements unless a safe enemy-archive loading design is deliberately requested for no-target Strikes. Use GitHub Actions for full builds and never install the APK for the user.
