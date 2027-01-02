# Next chat: Stalker Krauser controls and combat fixes

**Historical section.** Snapshot: 2026-12-14 02:07 +07:00. The current baseline and next actions are in “Latest handoff” at the end. This older section records earlier phone feedback, not verified causes or fixes.

## Baseline

- Read workspace `AGENTS.md`, then [the Stalker research and implementation handoff](playable-stalker-krauser-research.md) for patches 0305–0310 and the asset IDs. This follow-up supersedes the earlier controls design and “not yet phone tested” status.
- The reported build is commit `a6106586` from `ci/true-randomizer`: [successful CI run 49146749799](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/49146749799), [APK artifact 16689854915](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/49146749799/artifacts/16689854915). At handoff, the local `true-randomizer` branch is at that commit, with unrelated Luis documentation edits and two untracked Luis handoffs; leave them alone.
- Scope is human ruins stalker Krauser (`em39`, types 0/1) in the main story. Keep ordinary Mercenaries Krauser separate; its assets are acceptable fallbacks. Work in English, without subagents, and update tasks only at meaningful milestones. Build APKs through GitHub Actions; the user installs and plays them.

## User requests and phone results

| Area | Requested behavior or reported symptom |
| --- | --- |
| Backflip | Replace the dedicated button with two backward flicks of the movement/left stick. |
| Side-step | Replace the dedicated button with two left or two right flicks of the movement/left stick; step in the same direction. Do not treat a held stick as two flicks or mix directions. |
| Roll | Use the Stalker roll as his default **combat QTE dodge animation** in place of Leon's roll (the user cited some Verdugo QTEs). Preserve the real QTE trigger, timing, outcome and follow-up. Do not replace unrelated story QTE moves. |
| Knife | Make the existing standalone four-hit combo part of normal knife use, retaining his current single slash for a five-animation chain. The user reports the combo currently does **no damage** and is too slow. Target a pace only slightly faster than Leon's knife, not the current long pauses. Determine the chaining and cancel behavior against the native knife state machine. |
| Grenade | With a **hand grenade**, the animation looked like the boss's flash retreat but no grenade visibly released. Do not assume it was actually a flash or that a given clip was selected. Verify selection, release, actual projectile creation, and whether exactly one inventory item is spent. Earlier static checks do not prove any of these at runtime. |
| TMP | The user mostly sees Leon's default firing pose; a bit of the unique animation flashes just before the shot. Make the boss firing motion visible during the burst while preserving native aim, ammo and hit handling. No new reload symptom was reported. |
| Bow volley | User is unsure whether it works. Reproduce with bow equipped, arrows available and aim held; verify arrows actually launch and are consumed, rather than assuming failure or success. |

The old design gave every move a touch button. The new requests replace that design where specified above. No new input change was specified for Grab or Volley; keep their existing routes while investigating. Preserve old saved layouts and other characters' input. If removing/rebinding old touch actions, handle old action IDs deliberately.

## Resume in this order

1. Confirm baseline and gather any missing reproduction details that matter (room, seed/options, weapon levels, 30/60 FPS, controller versus touch, and what the ammo counter did). Use the `re4` log via `read_logcat` if a relevant reproduction is available. These details were not supplied in the report.
2. Trace the existing Stalker input and player/QTE paths before editing. Check movement-stick neutral/deadzone and reset on events or character/room transitions. Use the existing protected action gates and keep ladders, doors, windows, Ashley, scripts and saves on their established paths.
3. Reproduce each combat problem independently. Starting points: 0305/0307 and `src/wep/pl_grenade.cpp` for the release event and normal throw path; 0305/0308 and `src/game/pl_knife.cpp` for slash and hit handling; 0309 and `src/wep/pl_machine.cpp` / `src/wep/pl_bow.cpp` for shot-state and ammo timing. These are leads, not diagnoses. Stay in numbered port patches/runtime rather than editing matching source or generated trees. Keep the existing boss audio when safely available and Mercenaries fallback; no new audio symptom was reported.
4. Add focused behavioral regressions and run the complete patch preparation, Stalker, weapon-motion and Luis checks. Distinguish source checks and CI compilation from phone validation. For the next phone build, include a short reproduction checklist for the listed inputs and combat moves, plus at least one unchanged contextual story action and a Mercenaries Krauser comparison.

Suggested skills on resume: `superpowers:systematic-debugging`, `superpowers:test-driven-development`, `superpowers:verification-before-completion`, and `android-build` when requested (GitHub Actions only).

---

## Latest handoff — phone feedback on `a28a1c28`

This section supersedes the older baseline and phone results above. The user requested documentation only after this test. Resume implementation in a new chat.

### Baseline and builds

- Local `true-randomizer` is at `a28a1c28` (Improve Stalker aim and melee flow). Recheck status and branch before acting. Preserve the unrelated modified Luis spec and untracked Luis handoffs.
- Latest [Android core APK run 49321769720](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/49321769720) succeeded on the exact commit, including path case, ARM32/ARM64 native builds, APK assembly and upload. [CubeEvil4-core-debug-apk artifact 16773912826](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/49321769720/artifacts/16773912826).
- Earlier session builds: `c882c9f2` / run `49169397939` / artifact `16700125692`; `da2e9b49` / run `49253135551` / artifact `16736156375`; `1c2e4b7b` / run `49265422832` / artifact `16739469318`. Each run succeeded.
- On the latest code, the full `whole_prepare.py` chain, 17 Stalker tests, 3 weapon-motion tests, 23 Luis tests, path-case check and syntax checks for changed game units passed locally. These checks do not establish phone behavior.
- All application changes belong in the numbered port patches/runtime layer, not the matching tree or prepared output. Builds use GitHub Actions; the user installs and tests APKs. No subagents, as requested in the earlier handoff.

### Latest user-reported phone results

- **TMP steering is fixed.** The player can aim while firing in the latest build.
- **TMP reload sound remains doubled.** The user confirmed the two sounds are back-to-back, not simultaneous. Patch 0316 removed the custom Stalker reload motion, restoring player motion 0x1E/0x23/0x24. Independently, the TMP object always runs `cObjMachinegun::moveReload`, which calls sound `(2, 2)` at reload start and `(2, 4)` at `weapon_lv_reload` frame 40/33/19, alongside `ItemMgr.reload()`. These are two stock reload-phase cues; the source trace does not yet prove whether either is the extra sound the user hears. Patch 0317 tentatively suppresses only the latter cue for Stalker, preserving the refill event and all other characters. Phone confirmation is required for both loaded/empty reloads and reload levels; also check whether `cPlayer::seqSeCtrl` emits an additional motion-key cue.
- **The cutscene costume displays properly in gameplay**, but Krauser appears to have four hands, close together, when holding any weapon. The runtime confirms three outfit meshes are attached to the original Krauser rig (`3/3 clothing meshes attached`); the base character's `setRightHand`/`setLeftHand` and weapon `setMotion` also replace hand models for weapon grips. This makes the outfit overlays plus normal weapon hands the likely interaction, but the exact extra mesh is not identified: the event outfit archive contains full overlay models (each 81 parts), and hierarchy data alone does not establish which rendered parts are hands. Inspect actual BIN/TPL geometry or test hiding each overlay one at a time; retain valid grips.
- **The requested blur/impact effect is still not visible** on dodges and knife hits. Reference: Wesker's launching punch and Krauser's double kicks. Stock source confirms Krauser kick and the knee kick use `EFF_PL00, 9`; Stalker does call `EspDataLoad(PL_ARC(0x1A), EFF_PL00, 0)` from `cPlKlauser` construction. Patch 0316 spawns effect 9 only when `EspGetEstAddr(EFF_PL00, 9, 1)` reports it already loaded, and only during dodge start or the first knife hit window. Since runtime `EspDataLoad` should populate that same effect group, the current root cause is not yet proven; inspect effect-table readiness/ID translation and effect lifetime before changing the guard or ID.

### Other behavior and latest phone confirmation (2026-12-15)

The user confirmed on the current build: the red beret is gone; dodge chaining works; the knife combo works fine; grenade and Volley work fine. These are accepted and should not be retested unless a change risks regression. TMP aim steering remains fixed. The user reports the impact blur/effect is still absent. The cutscene clothing is visible; extra/double hands when holding weapons remain a reported problem. TMP reload sound remains doubled as above.

Remaining verification: check briefcase preview with and without equipped weapons; verify ordinary story interactions such as ladder/window prompts. Earlier phone feedback also confirmed the unique run works and the long-run weapon glitch was fixed by `1c2e4b7b`. Special knife-grab remains unconfirmed, but was not reported as a new failure.

### Logcat and evidence

Live `read_logcat(tag="re4", filter="Stalker")` on the latest session returned `Stalker: first knife-fight outfit loaded, 437568 bytes` and `Stalker: cutscene body active, 3/3 clothing meshes attached` twice. The log also identified Stalker Krauser and automatic QTEs enabled. Successful loading and attachment does not identify the source of the extra hands. Capture fresh logs if still available when work resumes; do not treat an old exported core log as the newest test.

Before `1c2e4b7b`, the user authorized backing up five locally modified Stalker-support files and restoring those files to the then-tested commit. The reported backups were `.harness/backups/stalker-local-before-resume-20261214-165806/` and `.harness/backups/pre-0316-local-20261214-215856/`. They are historical backups, not source; inspect before recovery. Preserve the unrelated Luis documentation work.
