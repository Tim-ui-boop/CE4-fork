# CubeEvil4 handoff — Luis, starting briefcase, and weapon progression

Snapshot: 2026-12-13 22:22 +07:00 (device time). Check current Git, CI, and phone reports before acting; this document is not live state.

## Where to resume

- Authoritative checkout: `CE4-fork/`, branch `true-randomizer`. At handoff, `fa25c50e` was pushed to both that branch and `ci/true-randomizer`. [GitHub Actions run 49125396301](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/49125396301) verified ARM32, ARM64, APK assembly, and upload. [Core debug APK artifact 16680999540](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/49125396301/artifacts/16680999540). No need to rebuild just to resume.
- **No phone result for `fa25c50e` was received.** The previous build was phone-tested: the user said the fixes were in, then reported that Luis could animate with the knife but the blade itself did not show. That observation predates patch 0301.
- Read workspace `AGENTS.md`. Use numbered port patches and runtime code for gameplay changes; preserve original matching sources and regenerate prepared trees. Build APKs through GitHub Actions; the user downloads, installs, and plays. Leave ISO/import/save data untouched. Use `read_logcat` with game tag `re4`.
- The older `2026-12-13-luis-followup.md` and local edits to `docs/superpowers/specs/2026-12-12-playable-luis.md` were present before this work and deliberately left uncommitted. This handoff supersedes their build status, not their history. Do not stage or discard them wholesale.

## What changed and what held up under investigation

### Luis startup sounds and shared weapon motions

Commits `7fa565f5` and `e335da7c`, following the aim/scope/voice work in `7f904bca`.

- The shotgun-start log showed invalid sequence frames, illegal SE 84/95, and invalid part 110. Shared Luis footwork had FCV animation pointers in SEQ slots. Handgun draw also passed an FCV as a sequence; the draw actually needs no sequence, and the holster uses SEQ `0x23`. When comparing raw archive tag indices with in-game entries, account for the four header words.
- A read-only scan of `wep00`–`wep47` found part 110 in many motions; Luis has 90 parts. Patch 0298 skips out-of-range joints before flip/part lookups on Luis's game model and the matching preview model. A direct `ssPlModel` reference failed linking on both ABIs; the replacement avoids that cross-module dependency. This was an archive/source audit, not a complete phone test of all weapons.

### Knife control and starting briefcase

Commit `ca462331`, patches 0299–0300, [build 49093663116](https://github.com/Tim-ui-boop/CE4-fork/actions/runs/49093663116).

- Both `joyLKamae` modes excluded Luis; the fix also makes gun aim yield to the knife key where appropriate. The loader borrows Krauser's knife animation archive from the first MRAM part of `em/pl0a.drs` without loading his sound bank. It reuses Ada's grip-buffer region and invalidates the Ada cache. Leon is the motion fallback; normal knife damage/reach were not changed. A later phone log confirmed `Luis borrows Krauser knife motions (1272224 bytes)`.
- Striker is `0x2D` / `wep08`, ammo `0x18`; Chicago Typewriter is `0x34` / `wep12`, ammo `0x6A`; Handcannon is `0x37` / `wep15`, ammo `0x1A`. `0x3E` is a TMP-row item. The bonus entries in `BriefcaseShuffle.java` had incorrect mappings. Striker's ID was already correct and was not swapped. The log confirmed Typewriter loaded before a later switch to Striker, but not exactly why that particular deal selected it first.
- The generator now writes `briefcase_primary`, and native code arms that item after packing rather than letting size-sorted placement choose it. Randomized starting guns are reset to level 0. Earlier theories about a pre-existing vanilla handgun or `pzlPlayer::save()` moving slots were not proven.

### Visible knife and weapon progression v2

Commit `fa25c50e`, patches 0301–0304.

- Luis now sets `Body->m_pKnife` from Krauser's actual drawn knife BIN `0x0E` and TPL `9`, using `src/pl0a/pl_klauser.cpp` as the reference. Leon BIN `0x0D` / TPL `5` is the fallback. Earlier suggested Krauser entries `0x0D` / `0x0F` were incorrect. Live visibility and hand alignment remain unverified.
- **Accepted design:** new guns at internal level 0 (UI level 1); deterministic base stats and merchant tune-ups for firepower, capacity, fire rate, and reload speed. Starting, found, and purchased copies share the seed-derived curve, while save loads retain their recorded tune levels. Numeric exclusives should be seeded too; the user specifically asked for Striker capacity up to 999. Distinct nonnumeric effects should remain tied to the native final purchase, not assumed to all use the same level or stat.
- `WeaponStatsShuffle.java` writes `weapons_progression=2`. New deals use independent stat switches, no separate Experimental Motion gate; existing generated configs without the version retain legacy stat formulas. Some older AGENTS/memory wording describes the old timing gate. `randomizer_weapons.cpp` owns the curves; canonical native weapon numbers are not item IDs. Scope/stock variants normally share a weapon number. Striker and Matilda's capacity exclusives roll above their final normal roll through 999; normal cap is 250. Keep the 13-bit loaded-round field and three-digit display intact; `0x8000` denotes infinite ammo. Chicago and Handcannon should be finite before the final capacity upgrade.
- Patch 0302 connects item construction, reload display, numeric capacity exclusives, and bonus tune entries. Patch 0303 permits tuning owned weapons even if not stocked, provided a level entry exists; adds bonus price fallback; and maps Mine Thrower “power” to its actual blast radius. Homing remains on its native trigger. Patch 0304 adds Mine Thrower timing, bounds table reads, and previews the final values on the exclusive row. The native merchant checks all normal maxima before the exclusive and writes the existing four level nibbles; no save-format change. Do not treat these hooks and curve tests as proof that every exclusive or weapon family works on-device.
- PC reference: `Rnd_April_11_B/RE4_PC_Randomizer/Localization/en_US.txt`, `Profiles/PC/Normal`, and `Tools/dinput8.ini` document PC firepower/capacity tune-ups, caps of 99.9/250, basic Handgun base firepower 1.0, and Balanced Chicago. See `port/docs/pc-randomizer-decompile-findings.md` for the native/AOT executable. No PC executable run or exact formula/seed parity was established; v2 extends the documented behavior per the user's request.

## Verification record

- Fresh `port/tools/whole_prepare.py` passed. `port/tests/test_luis_player_sources.py`: 23 passed. `python3 -m unittest discover -s port/tests -p 'test_weapon*.py'`: 7 passed, including real native curve checks across 2,000 seeds and a Striker 999 result. `port/tools/check_path_case.py` checked 4,732 tracked paths. The staged whitespace check used `git -c core.whitespace=-blank-at-eol diff --cached --check` for unified-patch context lines.
- Java compilation, briefcase pools, loot options, merchant parity, legacy motion, and the revised merchant full-shop/bonus-tune checks passed. The local `.harness/analysis/check_current_mode_audit.py` was updated to exercise bonus levels with stock randomization off. Its overall run was not green: extracted drop code still lacked Room Capture stubs (`re4_capture_on` / `re4_capture_drop`). Other broader failures were stale clone paths, an unavailable resale fixture, pre-existing Egg Surprise preset/snapshot assertions, and an obsolete experimental-toggle UI expectation. Do not claim the whole audit passed or weaken assertions to make it green.
- No APK was installed or launched by the agent. Existing documented constraints and user permissions still apply after a chat restart.

## Next phone checks

1. Use the latest user report first. If needed collect seed, enabled options, room, disc edition, weapon and upgrade levels, new-game/save state, and exact symptom. Generate a v2 deal and start a separate New Game; rerolling under an existing save is unsupported.
2. Check Luis knife draw, swing, and stow for blade visibility/alignment, then shotgun-start audio and Striker-only startup. An earlier archive scan is not a substitute for gameplay with each gun.
3. Verify all four stats at base and after a regular purchase. Compare exclusive preview, purchased result, reload, HUD, and save/reload for capacity above 255. Check Chicago/Handcannon finite before and infinite after final purchase, and Mine Thrower homing and blast radius. Test on representative gun families and scoped/unscoped forms; also spot-check disabled/legacy configs.
4. For new merchant item-ID reports, verify `MerchantShuffle.java` and the retail/Punisher/vest remapping separately from briefcase metadata. Use workspace root for `.harness/analysis` scripts and `CE4-fork` for repo Git. After interruption, inspect Git state, CI head SHA and pending jobs before repeating a mutation.

## Suggested skills

`superpowers:systematic-debugging` for new phone reports; `superpowers:test-driven-development` for confirmed fixes; `superpowers:verification-before-completion` for test and CI claims; `git` and `android-build` for publication (workspace policy requires CI rather than local APK builds). Use AndroidHarness's recovery reference for interrupted jobs.
