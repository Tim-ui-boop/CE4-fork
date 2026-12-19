# Unified Campaign Generation — next chat handoff

Owner decision: tackle doors, items and actual randomized enemies together. Randomize enemy-held progression keys as well as floor pickups. Work directly without subagents, in English, on the US normal campaign. Batch changes into one substantial milestone, not room-by-room updates. Resume coding when asked.

## Integrated campaign milestone

The three reviewed single-door destinations now draw from remaining compatible sources. Grail and Gallery branches compete for reversible corridors. Garden cleanup can reuse multiple corridors across stages. The planner retains story anchors and does not implement unrestricted PC loops or self-links.

The combined validation requires 28 modeled rewards and checks room restrictions for Valley halves, Moonstones and Ashley. Enemy-held keys work independently of ordinary random drops. In 1,000 deals per mode, cross-stage and local runs yielded 1,259 and 1,362 explicit drops respectively with no refusals. The seed-1 prepared pickup fixture exercised the randomized Storage Card carrier. These tests do not establish physical access, save/revisit behavior across the full campaign, or identical Build B seeds.

## Historical baseline before integration

Check `git -C CE4-fork status -sb` and the diff. At handoff true-randomizer HEAD was `7bd22ec6f`. [Verified build](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/50477127161) and [APK](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/50477127161/artifacts/17305103752). Native preparation and 13/13 checks passed for that commit (`.harness/heldloot.0ZWX37/results`), not the newer work. That build includes Ashley’s three tablet slots and PC Loot Magnum filtering for eligible enemy-bound pickups, separate from death rolls.

Preserve uncommitted DoorShuffle.java and ItemShuffle.java under `port/android-decomp/app/src/main/java/com/ast/re4decomp/` and `port/tests/RouteHarness.java`. Do not reset or clean. The duplicate-role failure and 19-room permutation notes are historical. The last important1 message was only partially retrievable. Use current source and owner direction.

Local Campaign uses canJoin/extend for live corridor eligibility, variable lake approaches, Castle and Island entrances, shared Village/dock/annex and separate Grail pools, Garden and farm returns, longer branches and opening Insignia Key placements. Last local harness `.harness/shared-eligible.log` passed with eight enemy lists. Six cross-stage and two local assignments concern only the three-terminal pool. The 54/52 figures count changed endpoints, not cleanup-only rooms. No full integration or APK yet for these local edits.

## Original targets and remaining verification

1. **Campaign graph.** Use [port map](pc-build-b-port-map.md), [restrictions](pc-build-b-door-restriction-data.md), [secondary rules](pc-build-b-secondary-paths.md) and [route keys](pc-build-b-route-keys.md). Compare Build B methods 164–176 and 360 with active Campaign, not obsoleteGenerator. Vary actual room order, not just corridors between fixed anchors. Draw main, mandatory and secondary paths from live eligible doors. Respect reserved events, directions, stage, arrival parts, boat, Ashley and chapter transitions. Generate loops and reciprocal leftover pairs. Account for every socket once; keep unsupported pairs intact or reject. PC self-links remain unverified on US discs.
2. **Shared key and carrier pool.** Compare [items](pc-build-b-complete-items.md), [conditional keys](pc-build-b-conditional-keys.md) and [US crosswalk](pc-build-b-gc-item-crosswalk.md). Match EnemyKeyItemEntries to US ITA, ESL and scripts. Check EnemyShuffle’s staged randomized encounters, not just original lists. Randomize both key and carrier where enabled. Reserve occupied floor, container, scripted and held slots together. Require accessible spawn, defeat and collectible reward before the gate. Exclude despawns, protected actors and conflicting drops. Test explicit key priority with ordinary drops suppressed, revisits and retries. Use reachable alternatives or refuse safely.
3. **Progression.** From actual starting inventory iterate accessible rooms, obtainable pickups, enemy rewards, puzzle combinations, transformed keys and story transitions until no further progress. Require modeled finish and all mandatory rewards. Reject cycles, missing carriers, lock bypasses and stranded branches. Bound retries and preserve previous valid activation. Graph tests cannot prove physical playability.
4. **Delivery.** Batch focused checks then stress thousands of combined seeds in both modes. Measure unique route sequences, actual cleanup links, key/carrier diversity and refusals. Test determinism and serialized reciprocal coordinates. Run the 13 checks in `docs/superpowers/specs/2026-12-03-randomizer-modes-deep-audit.md`, path case, native loot and door tests. Freshly prepare native edits; RE4_AUDIT_TREE must point to OUT/tree containing src/game/merchant.cpp. Review one integrated commit and mirror it to ci/true-randomizer. Verify ARM32/64, assembly and upload. GitHub Actions only; owner installs and tests. No PC seed equivalence claimed.

## Focused reproduction from workspace root

```sh
set -e
python3 .harness/analysis/check_ui_java.py
c=.harness/uijavac/classes
d=CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp
javac -cp "$c" -d "$c" "$d/DoorShuffle.java" "$d/ItemShuffle.java" CE4-fork/port/tests/RouteHarness.java
java -Xmx384m -cp "$c" com.ast.re4decomp.RouteHarness .harness/alllists/disc/files
```

This fixture does not prove randomized encounter viability. Keep both USA discs and Rnd_April_11_B read-only.
