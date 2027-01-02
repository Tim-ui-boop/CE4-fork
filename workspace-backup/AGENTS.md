# Agent guide for the RE4 Android randomizer workspace

**Doors, items, enemy-held keys or PC parity:** read `CE4-fork/port/docs/unified-campaign.md` first, and **for stage 6 start at `CE4-fork/docs/superpowers/handoffs/2026-12-27-stage6-prep-handoff.md`**. Preserve local route/key edits. Older interrupted status is historical. Owner wants one integrated campaign pass, not room-by-room updates. The latest verified build is **`838e11851`** (CI run `53352157103`, artifact `CubeEvil4-core-debug-apk` id `18488441012`, `26,246,792` bytes, expires `2027-01-09T20:24:33Z`) on `true-randomizer` and `ci/true-randomizer`: **stage 6 complete & CI green** — anchor permutation removed everywhere; 13 transitions route-driven (`r312` exits distinct; `r30A<->r316` vanilla; Same-Stage all 15 vanilla; patch 0320 hooks stay); `closeOrphans`/strong connectivity dropped for directed trap check (every room reachable from `r100` can reach `r332` with all locks open); `holdArenaTail` attaches `r331:0` last on a vanilla-scale Auto route (`52..68`, `minHops=24`, up to 12 Auto hop-floor attempts); directed v1 `filterReachableBeforeLock`; `attachRequiredRooms` (29 required rooms, iterates all free legal entry sockets); `closeShortcutVanillaEdges` + `DoorState.setOneWayDestination`; `ItemShuffle` converts empty Freezer Card (`r307`/`r305`) and empty key pickup room pools to `KeyDeadlock` for clean route redraw; `EnemyShuffle` retries `IllegalStateException` on `pcRoute`. Checks green on `838e11851`: `DoorStateHarness`, `PcRouteHarness`, `RouteHarness` (57/60 manual deals; 3 extreme `[25,1]`/`[10,2]` cap refusals, 0 Auto refusals, 24/25 single-draw item deals + 1 redraw), `CampaignStress` 150 seeds/mode (0 refusals), `test_pc_route_sources` (12/12), `test_door_returns` (9/9), `test_door_state` (10/10), `test_key_sources` (4/4), `test_weapon_motion_sources` (3/3), `check_path_case` (4,826 paths), `whole_prepare`, `check_ui_java`, `check_reliability_ui`, `check_reliability_native`, `check_loot_options`, `check_briefcase_pools`, `check_merchant_parity`, `check_true_fixes` (99/106 rooms, all 32 required + `r332`), `check_current_mode_audit`, `check_enemy_sound_native`, `check_experimental_motion`, `check_weapon_motion_randomizer`, `check_merchant_save_signal`, `check_enemy_java`. `check_merchant_resale_once` needs a prepared audit tree (`[RED] Actual prepared merchant source is unavailable`). Not yet phone-tested. **Previous build:** `475f34bae` (stage 5, CI run `52100989664`, artifact id `17972926959`). **NEXT:** phone playtest `838e11851` (Auto route length, transitions, keys, Saddler arena tail).

## Project and scope

This file applies to the whole workspace. The authoritative Git checkout is **`CE4-fork`**; run Git commands there, not against the surrounding workspace folders. Below, **`REPO`** means that checkout.

The project is a beta **CubeEvil4 True Randomizer fork** for Resident Evil 4 on GameCube/Android. It combines:

- reconstructed GameCube game code;
- a whole-program native port that runs the original game logic on ARM;
- a Java Android launcher and gameplay shell;
- launcher-side randomizer generation plus native runtime hooks and app-private sidecar files.

The randomizer is adapted primarily for US `G4BE08` data. It is not seed-for-seed compatible with the PC randomizer, and offline generation or graph checks do not prove that a complete game is playable on a phone.

## Workspace map

| Path | Role and editing rule |
| --- | --- |
| `CE4-fork/` | The only authoritative application, port, decompilation, and randomizer source tree. |
| `REPO/src/`, `REPO/include/` | Reconstructed GameCube DOL/REL sources and declarations. Matching rules apply. |
| `REPO/config/G4BE08/` | Hand-maintained module/unit configuration, symbols, splits, and linker data. Do not edit generated splits or manifests. |
| `REPO/port/whole/` | Native runtime, overlays, reviewed numbered patches, and whole-core build integration. |
| `REPO/port/android-decomp/` | Android `:app` and `:packer` modules. The randomizer-enabled game is the `:app` **core** flavor. |
| `REPO/tools/`, `REPO/port/tools/` | Matching, generation, preparation, and validation tools. |
| `Resident Evil 4 (USA) (Disc 1)/`, `Resident Evil 4 (USA) (Disc 2)/` | User-supplied ISO data used by some offline analysis. Treat as read-only; never rewrite or commit it. |
| `Rnd_April_11_B/` | PC randomizer executable and reference data. Useful for behavioral research, not Android source or proof of GameCube compatibility. |
| `.harness/analysis/` | Workspace-local investigation and regression drivers. These are not substitutes for production source or phone tests. |
| `.harness/memory/` | Handoffs and historical research. Useful leads, but verify against current code before relying on a design or format. |
| `.harness/current-audit-logs/` | Historical check output, not evidence that the current tree still passes. |
| Other `.harness/*prepared*`, `regress*`, `scratch`, `tmp`, extraction, and patch-check trees | Generated copies, fixtures, or experiments. Never edit these as if they were source. |
| `builds/` | Scratch/build output location, not an authoritative source tree. |

Also ignore generated `build/`, `.gradle/`, `.cxx/`, Android `app/build/`, `app/src/core/jniLibs/`, generated core assets, `build.ninja`, and `objdiff.json` when looking for code to change.

## Read the right instructions first

- Start with `REPO/README.md` for current user-facing behavior, limitations, and the CI download path.
- For Android and whole-port work, read the technical rules in `REPO/CLAUDE.md` and the relevant `REPO/port/docs/` material. `CLAUDE.md` also contains old PC/Retroid and owner-specific workflows; those do not override current user instructions or this file.
- For changes to reconstructed `src/` or `include/`, read `REPO/CONTRIBUTING.md`, `REPO/docs/matching.md`, and `REPO/docs/naming.md` **before editing**. Byte identity is mandatory for that workflow.
- Use `REPO/docs/overview.md` to navigate the original engine.
- For PC randomizer parity work (enemies, items/keys, merchant, doors, starting inventory, weapons, player settings or alternate modes), start with `REPO/port/docs/pc-build-b-port-map.md` and its linked settings index. All 169 saved controls are indexed; only selected behaviors are decoded. Treat remaining algorithms as open and distinguish PC evidence, CE4 adaptations and verified seed output.
- For randomizer verification and known limits, read `REPO/docs/superpowers/specs/2026-12-03-randomizer-modes-deep-audit.md` and current source/tests. Older specs and handoffs may describe removed designs.
- When documentation and current code disagree, treat the code and its current tests as authoritative and update the documentation rather than mixing old and new formats.

## Collaboration and delivery rules

- The project owner is not a programmer and has no PC. Explain outcomes plainly in the user's language, perform edits/Git/CI steps directly, and do not assign Android Studio, WSL, Gradle, or PowerShell chores to the user.
- Ask before fundamental architecture or convention changes. Make narrow technical decisions within the existing design directly.
- Use GitHub Actions for APK builds. Do not install APKs on the user's phone; provide the successful workflow/artifact details so the user can install and playtest.
- Never modify the user's ISOs, imported disc data, saves, or unrelated app-data files. Never commit game data, APKs, signing material, generated native libraries, or prepared source trees.
- Preserve the case-insensitive path rule: no two tracked files **or directories** may differ only by letter case. In particular, shared tool sources are in `src/tools/`, the Tools REL source is in `src/tools_rel/`, and the module/config name remains `Tools`.
- Keep changes focused. Do not reformat the tree, rename unrelated identifiers, rewrite working randomizer systems from an old handoff, or weaken validation merely to make a seed/check pass.

## Where to make changes

### Android UI and launcher

- Java sources are under `REPO/port/android-decomp/app/src/main/java/com/ast/re4decomp/`.
- Local JVM tests are under `REPO/port/android-decomp/app/src/test/`.
- `RandomizerUi.java` is the settings hub. `EnemyShuffle.java` coordinates generation with `BriefcaseShuffle`, `MerchantShuffle`, `ItemShuffle`, `DoorShuffle`, and `WeaponStatsShuffle`.
- The current APK target is `:app:assembleCoreDebug`. `classic` is the legacy partial port; `car` and `sideload` have deliberate manifest/storage differences. Do not apply one flavor's permissions or behavior indiscriminately to another.

### Whole-program native port

- Put portable runtime behavior in `REPO/port/whole/runtime/` and register new units in `REPO/port/whole/CMakeLists.txt` when required.
- Change original game behavior through reviewed, ordered patches in `REPO/port/whole/patches/` and overlays in `REPO/port/whole/include/`, not by editing generated preparation output.
- `REPO/port/tools/whole_prepare.py` copies the original sources, applies mechanical rewrites/overlays/patches, and emits a generated tree. Always test the complete patch chain after changing it.
- For an Android/gameplay feature, do not directly fork behavior in `src/` or `include/`: keep the original matching tree intact and implement the port change through the preparation/patch/runtime layer.

### Reconstructed GameCube sources

A decompilation/readability task is different from an Android feature. For `src/` and `include/` work, follow `CONTRIBUTING.md` exactly:

- output bytes must remain identical, including for comments, renames, and refactors;
- use the documented clean rebuild, `dtk shasum`, per-unit `bytecmp.py`, and `asmcheck.py` checks;
- do not add instruction-emitting assembly to functions originally written in C;
- preserve load-bearing `#line` directives and `// COMPILER-DIFF:` tags;
- vendor names keep their spelling, and placeholder renames require evidence;
- do not assume the workspace's US ISOs replace the original debug-disc/toolchain requirements of the matching build.

## Randomizer invariants

The current design generates before play and writes app-private files under `<import-root>/randomizer/`; native readers consume them. It does not patch the imported discs or saves.

Preserve these behaviors when changing generation or runtime code:

1. **One deal, one immutable snapshot.** A generation uses one seed and a deep copy of all relevant settings. Presets must not silently erase separately stored enemy pool/ratio choices.
2. **Validate before activation.** Build and validate plans in memory, stage generated enemy ESLs, read them back, promote them, and write the active marker last. A refusal must leave the previous valid configuration intact.
3. **Preserve protected game data.** Enemy generation may change only approved fields. Keep script-owned rows/fields, module/model/parts budgets, family compatibility, and special-event guards intact.
4. **Keep door links two-way.** Write both ends of every changed link and preserve the checked graph invariants. The active `DoorShuffle.Campaign` rewires destinations around protected anchors; it is not a complete Build B generator. Never present a graph proof as proof of real geometry, Ashley segments, story jumps, or full-game solvability.
5. **Preserve reload correctness.** Config, item, and door readers must notice same-length rewrites within one timestamp second; size plus seconds/nanoseconds cache validation is deliberate.
6. **Fail safely.** Invalid or missing sidecars fall back to disc behavior where that is the existing contract. Do not activate partially written output.
7. **Describe the implementation accurately.** Item/drop behavior includes deterministic native runtime rolls as well as offline overrides; it is not a wholly precomputed room-file patch. Experimental weapon-motion randomization remains separate and defaults off. Egg Surprise (patch 0291) is likewise a separate default-off runtime hatch: thrown white eggs roll 40/40/20 into 1–3 loaded-first enemies, short-lived loot (~3-second expiry), or a lit dynamite (randomized 1–2 second fuse measured against the live frame rate, 9000-unit blast vs a Ganado dynamite's 5000, wider player reach in PlBombHitCk), with at most one fresh enemy module per egg and a loot fallback, and eggs/grenades throw twice as fast while it is on; describe it that way, never as offline precomputation.
8. **Check current formats.** Current outputs include `config.txt`, `items.txt`, `doors.txt`, `seedlog.txt`, and enemy ESL/diagnostic files. Do not resurrect early `pins.txt`, raw room-sidecar, or other removed formats from old notes without changing and testing both writer and reader deliberately.

## Style and conventions

- Match the surrounding module; avoid cosmetic churn.
- New original game C/C++ follows `REPO/.clang-format`: four spaces, function brace on its own line, `T* x`, and a 110-column limit. Do not run the formatter over existing files. Vendor `src/lib/` keeps its tab-indented style.
- Android randomizer Java currently uses two-space indentation and continuation alignment; native runtime C++ uses the surrounding runtime's four-space style. Do not apply the original game's formatter wholesale to Android code.
- Python uses four spaces. Text uses UTF-8/LF with a final newline; TSV data retains tabs.
- Do not reorder includes in matching source: include order can affect byte identity.
- Keep comments focused on non-obvious engine constraints, evidence, and limitations. Put long research in the appropriate docs rather than large source-comment essays.
- New launcher/randomizer messages and diagnostic filenames are English. Localized in-game menu text belongs in `app/src/main/res/values*/strings_ingame.xml`; run the translation checker when changing it.
- Commit messages are short, factual English, normally one line, with no trailers or signatures. Say “bytes unchanged” only after proving it.

## Verification

Add or update a focused regression for behavior changes. Run the checks relevant to the changed layer and report only results actually observed.

### Lightweight and source-level checks

From the workspace root:

```sh
cd CE4-fork
python3 port/tools/check_path_case.py
python3 port/tools/whole_prepare.py --out "$HARNESS_SCRATCH/ce4-verify"
python3 port/tests/test_weapon_motion_sources.py
```

Use `whole_prepare.py` for native/patch-chain changes and the weapon-motion test for motion changes. Its output is generated; do not edit it. When changing localized strings, also run:

```sh
cd CE4-fork/port/android-decomp
python3 tools/check_translations.py
```

When a compatible Android SDK/Gradle environment is available, the core JVM test task is:

```sh
cd CE4-fork/port/android-decomp
./gradlew --no-daemon :app:testCoreDebugUnitTest
```

### Randomizer regression checks

Run workspace-local drivers from the **workspace root**, because several hardcode workspace-relative paths. For shared randomizer changes, run the full 13-check set enumerated in `REPO/docs/superpowers/specs/2026-12-03-randomizer-modes-deep-audit.md`; its scripts are under `.harness/analysis/`, ending with `REPO/port/tests/test_weapon_motion_sources.py`.

Typical focused entry points include:

```sh
python3 .harness/analysis/check_ui_java.py
python3 .harness/analysis/check_reliability_ui.py
python3 .harness/analysis/check_reliability_native.py
python3 .harness/analysis/check_loot_options.py
python3 .harness/analysis/check_briefcase_pools.py
python3 .harness/analysis/check_merchant_parity.py
python3 .harness/analysis/check_true_fixes.py
python3 .harness/analysis/check_current_mode_audit.py
```

Some checks need `javac`, `clang++`, an executable `$HARNESS_SCRATCH`, the Disc 1 ISO, or a freshly prepared fixture. If a fixture is stale, regenerate it through `whole_prepare.py`; never patch the fixture to agree with a regression. Historical “13/13” logs are not a current test run.

### APK build and gameplay verification

- The default working branch for this fork work is `true-randomizer`; confirm the actual branch/status before changing or pushing anything.
- To request the normal test build, mirror the **exact reviewed commit** to `ci/true-randomizer`. The `Android core APK` workflow builds pushes to `master` and `ci/**`.
- Require path-case validation, ARM32 and ARM64 native builds, core APK assembly, and artifact upload to succeed. The expected artifact is **`CubeEvil4-core-debug-apk`**.
- Do not confuse an upstream/master APK with the randomizer build, and do not claim a build exists until its workflow run has succeeded.
- Offline checks do not replace user phone testing. For gameplay reports, capture the seed, all enabled options, room, new-game/save state, and exact symptom; include weapon and upgrade levels for motion/weapon issues.
- A completion report should state what changed, which checks actually ran and their results, the CI run/artifact when applicable, and what remains unverified on a real phone.
