# Experimental priority enemy sounds

Date: 2026-12-06
Status: implemented; offline verification and Android CI passed, phone testing pending

> **2026-12-09 correction:** stand-in characters load different physical
> archives for logical `em16`, `em1c`, `em1d`, `em1f`, and `em20`. On the
> checked US disc those files contain identical sound banks, but the old
> filename-based mute lookup missed the alternate names. The runtime now
> translates them to the logical module before applying the global mute, the
> per-room plan, and the live allocation guard. See the implementation addendum
> below and `2026-12-09-current-state-and-next-steps.md`.

## Purpose

Add a default-off **Experimental: Priority Enemy Sounds** option to the enemy settings. It restores
some randomized enemies' real GameCube sounds without changing which enemies spawn, without using
PC-only DLLs or assets, and without muting vanilla enemies, room sounds, or music to make space.

The current behavior remains unchanged while the option is off: every introduced enemy sound bank
is skipped. The experiment is not a claim that all randomized enemies can safely have sound.

## Evidence and constraints

The current blanket mute follows real phone crashes in r100, r101, and r111. A disc-data audit found
that the original room sound budgets fit, while the recorded randomized combinations exceed the
`0x10000`-byte main-memory sound area when room, footstep, music, and enemy banks are all counted.
Some combinations also exceed the ARAM region below the music/stream area. The measured corruption
is strong evidence for a memory-budget failure, but a phone test is still required; this document
does not claim that every synth crash has been root-caused.

Two introduced banks are not always safe:

- r100: one large introduced bank fits both measured budgets; two do not.
- r101: Verdugo's introduced bank fits; adding the castle/Garrador bank does not.
- r111: two elite banks fit main memory but exceed ARAM; only one fits both.

Banks belong to enemy modules, not stages. Moving castle enemies to a village room does not remove
the village room's own sound banks. Different enemy types can nevertheless share one bank:

- village aliases `em10`/`em12`/`em13`: bank id `0x10`;
- castle zealots and Garrador (`em1a`/`em1b`/`em1c`): bank id `0x11`;
- island aliases `em1d`/`em1e`/`em1f`/`em20`: bank id `0x1d`;
- Regenerator and Iron Maiden (`em36`): bank id `0x36`.

Therefore the cap counts **new unique bank ids**, not enemy types or module filenames. All dealt
rows that use an enabled bank receive sound.

## Selected approach

Use a per-room priority plan plus a native runtime budget guard.

### 1. Per-room priority plan

After each room's enemy deal is final, identify its introduced bank ids and their highest-priority
pool members. Select at most two new unique bank ids in this order:

1. bosses: Krauser human/mutated (entries 10 and 15), El Gigante (11), Verdugo (13),
   Mendez (36), and Saddler (39);
2. elites and other non-basic creatures: entries 3..9, 12, 14, 35, 37, and 38;
3. basic Ganado families and their cosmetic variants: entries 0..2 and 16..34.

Within one class, use pool order as the deterministic tie-breaker; generation must not depend on
set/hash iteration order. Kept vanilla and forced banks are never muted by this feature and do not
consume either introduced-bank slot. If an introduced module uses an already resident bank, it adds
no bank and needs no slot.

If a selected bank is shared, every dealt enemy type using it gets sound. For example, one enabled
castle bank covers both zealots and Garrador, while Verdugo consumes a second, separate bank slot.
Unselected introduced enemies remain silent; their spawns, HP, models, scripts, and drops do not
change.

The launcher writes a staged, validated plan keyed by **enemy list and room**, naming each
introduced module as `allow` or `mute`. Duplicate rooms in different story-state enemy lists keep
independent decisions. A module allowed in one list/room must not become audible in another merely
because the same `emXX.drs` file is reused there. With the experiment off, generation and native
behavior stay on the existing global-mute path.

### 2. Offline budget estimates

Use the real US disc data to estimate both budgets for every candidate selection:

- main memory: room bank + footstep bank + resident/default music bank + kept/forced enemy banks +
  selected introduced bank MRAM parts, each 32-byte aligned;
- ARAM: the same banks' sample parts, with the enemy region starting at `0x1F4100` and the
  music/stream boundary at `0x700000`, accounting for the resident/default music sample part.

A candidate that exceeds either estimate is not selected; try the next priority bank. Record the
selected and skipped banks, sizes, and reason in the enemy/seed diagnostics. These estimates guide
generation, but are not treated as proof of the runtime state.

### 3. Native runtime guard

Before the game allocates an allowed enemy sound block, check the **actual** current allocation
pointers against both the MRAM music allocation and the ARAM music/stream boundary. Decide from the
MRAM and following PCM part sizes together; either load both parts or skip both. Never load one half
of a bank after the other half fails its budget.

This guard covers script-triggered music/enemy loads and other runtime state that an offline
estimate cannot know. If a bank no longer fits, skip it, leave that enemy silent, and emit one clear
diagnostic naming the room/module and failed budget. Do not mute an existing vanilla bank, evict a
playing bank, or refuse the whole enemy deal. The guard is active only for this experiment; the
existing default-off path is unchanged.

### 4. Settings and diagnostics

- The checkbox is off by default and clearly labelled experimental.
- Its value is part of the immutable generation snapshot and is not silently reset by presets.
- The setting and selected per-room sound plan are staged and read back before activation; the
  active marker is still written last. Invalid or missing plans fall back to the existing all-muted
  introduced-enemy behavior, never to partially enabled audio.
- The result text does not claim all enemies have sound. The seed log lists audible and silent
  introduced banks per room, including priority, sharing, cap, and budget decisions.
- The guide explains that up to two **unique introduced banks**, not two enemy types, may be
  enabled and that fewer may fit.

## Verification

Add focused regressions and run them before any push:

- option off reproduces the current generated lists and global mute behavior;
- at most two new unique bank ids are selected per room, with boss > elite > basic priority;
- shared-bank enemies are all enabled without consuming another slot;
- vanilla/forced banks remain audible and are not charged an introduced slot;
- enabling a module in one enemy-list/room state does not enable it in another;
- both offline budgets are enforced using real Disc 1 fixtures, including the recorded r100/r101/
  r111 examples;
- the native guard accepts a bank that fits and rejects MRAM-only, ARAM-only, and combined
  overflows before either part is allocated;
- invalid/missing plans fail back to the safe muted behavior and preserve the previous active deal.

Run the complete current randomizer regression set, path-case validation, and the full
`whole_prepare.py` patch chain. Push the reviewed commit to `true-randomizer` and mirror it to
`ci/true-randomizer`; require the Android core APK workflow and artifact to succeed.

The owner installs the artifact. Phone-test the recorded crash rooms and seeds with the experiment
on and off, then test ordinary rooms with shared-bank and two-bank deals. A successful offline
budget check is not a claim that gameplay or every sound is proven.

## Explicit non-goals

- No Windows DLL, XAudio replacement, PC sound assets, or third-party Android injection add-on.
- No increase of the four enemy module slots or two heavy-model limits.
- No change to enemy selection or room scripting to accommodate sound.
- No guarantee that all randomized enemies can be audible in every room.

## Implementation record

Commits `0b674d83`, `86d02d16`, `93eaaad2`, `0d25dc9e`, `d5adfe5f`, and `01663922` implement the
planner, settings/sidecars, native guard, safe fallbacks, and build integration. The full 13-check
randomizer suite passed, as did the real-ISO sound planner, OFF hash baseline, native parser/budget
tests, multi-seed enemy deals, script-spawn and module guards, `whole_prepare.py`, and path-case
validation. Logs are in `.harness/current-audit-logs/` under the `enemy-sound-` prefix.

GitHub Actions run `47708789286` passed path-case validation, ARM32/ARM64 native builds, core APK
assembly, and artifact upload. Artifact `16012688653` is `CubeEvil4-core-debug-apk`, 24,723,329
bytes. No APK was installed by the agent; owner phone testing remains the final gate.

## Stand-in archive addendum — 2026-12-09

Commit `ea4b3350` (`Respect sound mutes for stand-in enemy archives`) fixes a
separate decision-mapping defect found after the original feature shipped:

- `readEmData` chooses `em46/56/66`, `em4c/5c/6c`, `em4d/5d/6d`,
  `em4f/5f/6f`, and `em50/60/70` for Ada, HUNK/Wesker, and Krauser instead of
  logical `em16`, `em1c`, `em1d`, `em1f`, and `em20`.
- The launcher's `no-sound.txt` and every `sound-plan.txt` row use logical
  names. Without translation, the alternate archives bypassed the global mute
  and could become audible without a room decision or the live budget guard.
- `re4_randomizer_enemy_sound_module` now maps those fifteen physical names
  before both decisions. Unknown names and Leon filenames are unchanged.
- Coverage: `port/tests/test_enemy_sound_archives.py`, added RED first and
  then GREEN. It exercises the real DVD filter and enemy-sound parser.
- The 13-check randomizer set, focused enemy-sound native/planner checks,
  fresh `whole_prepare.py`, path-case validation, and GitHub run
  `48355326004` passed. Artifact `16309343383` is
  `CubeEvil4-core-debug-apk`, 24,723,686 bytes.

This fix does not by itself prove the cause of the reported constant,
high-pitched looping Ganado voices on seed `284203` with Wesker. That symptom
has not had a controlled Leon-versus-Wesker phone comparison and still needs a
retest with the new build.
