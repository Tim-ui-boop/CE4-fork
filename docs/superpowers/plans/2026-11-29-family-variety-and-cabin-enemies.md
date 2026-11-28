# Implementation plan — family variety + cabin attackers

Date: 2026-11-29
Spec: `docs/superpowers/specs/2026-11-29-family-variety-and-cabin-enemies.md`
Working branch: `feature/enemy-module-guard`; CI mirror `ci/enemy-module-guard`.

The tasks share `EnemyShuffle.java` and the offline harness, so they are one plan, executed in
order. Each task ends with a runnable check and a commit. Never commit with a red check.

## Task 0 — File map

| file | responsibility |
|---|---|
| `port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyShuffle.java` | pool, option gates, writer, r11c `set` exception |
| `port/android-decomp/app/src/main/java/com/ast/re4decomp/MainActivity.java` | second options word, second UI section, deal call |
| `port/tools/enemy_random_table.py` | SPAWN promotion for r11c rows `0xC9..0xD1` |
| `port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyRooms.java` | generated table; regenerate, never hand-edit |
| `.harness/analysis/check_family_variants.py` | NEW: proves the 19 variants and forced weapon/bit9 |
| `.harness/analysis/check_cabin_attackers.py` | NEW: proves the r11c deal preserves `set` and Luis |
| `.harness/analysis/check_enemy_rooms.py`, `check_new_spawns.py`, `check_special_fields.py` | update r11c expectations |
| `.harness/analysis/run_all_lists.py`, `stress_all_on.py`, `check_preview_deal.py`, `run_swap_deal.py`, `check_heavy_two.py` | pass options word 2 through |
| `.harness/analysis/check_enemy_java.py`, `check_hooks.sh`, `whole_prepare.py` | compile/patch gates |

## Task 1 — Write the two new checks first (RED)

Create `.harness/analysis/check_family_variants.py`:

1. Compile `EnemyShuffle.java` + `EnemyRooms.java` the way `check_enemy_java.py` does.
2. Add a Java runner that calls `EnemyShuffle.dealRooms(data, disc, seed, options, options2, ratios)`
   (the signature introduced in task 2) and prints `ok`, the written sidecar path and the detail log.
3. Use the real eight ESL files in `Resident Evil 4 (USA) (Disc 1)`.
4. Assert for seeds `1, 42, 777, 31337, 1148088`: every **high-confidence** variant from the spec
   table appears at least once across the deals; every row written by one of those members has its
   forced weapon bit and flag bit 9 set; no such row has two weapon bits; the four medium entries
   stay vanilla when their bit is off and become active when on.
5. Assert the existing byte-level protections still hold (only id/type/flag/hp/set may change).
   With only the experimental bits on, assert `0x2D` rows have TYPE in `{0,2}` and `SET=0`, `0x35`
   rows have TYPE `0` and `SET=0`, both are muted, and neither appears in a counted room.

Create `.harness/analysis/check_cabin_attackers.py`:

1. Deal seeds `1, 42, 777, 31337, 1148088` with the default words.
2. Assert r11c row `0xC8` is byte-identical to the disc.
3. Assert rows `0xC9..0xD1` change ID in at least one seed and keep their disc `set` (`0x1D` or
   `0x21`) in every seed; assert no `RESTORE`/`NO_FIT` for those rows in the detail log.
4. Run both checks now and record the expected failure (missing options2 API / SPAWN rows).

## Task 2 — Second options word (storage + UI + plumbing)

`EnemyShuffle.java`:

1. Add `NEW_DEFAULT_OPTIONS2` for the 15 high-confidence variants; medium entries stay 0.
2. Add `int word` to `Member` (0 = word 1, 1 = word 2) and keep existing members at 0.
3. Add an overload `dealRooms(File data, File disc, long seed, int options, int options2, int[] ratios)`;
   the old 5-arg signature delegates with `NEW_DEFAULT_OPTIONS2`. Thread `options2` through
   `makePlan`/`dealRoom` and change the enable test at `:614` to
   `((m.word == 0 ? options : options2) & m.bit) != 0`.
4. Log both words in `settings-debug.txt` and the deal report (`:319-320`, `:433-449`).

`MainActivity.java`:

1. Add `RAND_OPTIONS2 = "options2"`, read beside `options` at `:196-200`, default
   `EnemyShuffle.NEW_DEFAULT_OPTIONS2`.
2. In the existing grid loop (`:205-239`) branch on `EnemyShuffle.POOL[i].word` to read/write the
   right word and preference; add a second short heading and a second loop for word-2 members.
3. Pass `options2` at `:307`; include it in the deal-summary log.

Offline harness: add `RE4_OPTIONS2` env support and a sixth runner argument in
`run_all_lists.py`, `stress_all_on.py`, `check_preview_deal.py`, `run_swap_deal.py`,
`check_heavy_two.py`. Default word 2 to `NEW_DEFAULT_OPTIONS2` so old `RE4_OPTIONS=31460375`
runs keep compiling; new checks pass it explicitly.

Check: `python3 .harness/analysis/check_enemy_java.py` (javac clean); old `run_all_lists.py 42`
still passes with word 2 at its default. Commit.

## Task 3 — The 21 pool entries

`EnemyShuffle.java`:

1. Append the 19 family `Member`s from the spec table to `POOL` (indices 16..34, `word=1`). Use the
   exact `ids`, `types`, forced weapon bit and `FLAG_HELMET` from the table; high-confidence ratios
   8, medium ratios 0. Do not reorder existing members.
2. Append the two experimental entries from the spec (indices 35/36, `word=1`, bits `1<<19` and
   `1<<20`, ratio 0, off by default): Novistador `0x2D` types `{0,2}`, `flag=0`, `massive=false`;
   real Mendez `0x35` type `{0}`, `flag=0`, `massive=true`. Add `0x35` to `HEAVY_IDS` at `:151-152`.
   In both candidate loops (`:612-624`, `:636-649`) skip these two members unless
   `EnemyRooms.kind(room) == EnemyRooms.OPEN`; the alias escape does not cover their ids.
2. Add `forceWeapon` to `Member`; set it for these entries only.
3. Add `FORCED_WEAPON_CLEAR = WEAPON_MASK | (1<<14) | (1<<15) | (1<<26) | (1<<13)`. At `:680-681`,
   when `pick.forceWeapon != 0`, write
   `(flag & ~FORCED_WEAPON_CLEAR) | pick.forceWeapon | extra`; otherwise keep the current writer.
   This guarantees the weapon and helmet, and removes the `0x2000` bit that can suppress weapons.
   Never change the global `WEAPON_MASK`.
4. Keep `set=0` for these rows (`:683`); `verify()` at `:777-784` already checks type membership,
   and `TYPES` at `:128-147` is built from `POOL`, so new ids/types become valid automatically.
5. Extend hard-coded 16-entry ratio arrays in `check_count_deal.py`, `check_dealt_muted.py`,
   `check_trader_untouched.py`, `check_heavy_two.py` and the budget runners to 18 entries, and add
   an assertion that the experimental ids only appear in OPEN rooms and are muted.

Check: `python3 .harness/analysis/check_family_variants.py` GREEN; `check_heavy_two.py`,
`check_special_fields.py`, `check_enemy_java.py` GREEN. Commit.

## Task 4 — Cabin attackers back into the deal

1. `port/tools/enemy_random_table.py:65-107`: add `0x11c: {0xC9..0xD1}` to `SPAWN`; keep
   `KEEP_ROWS` `0x11c:{0xC8}` at `:47-55`.
2. Regenerate `EnemyRooms.java` with
   `python3 port/tools/enemy_random_table.py --java-out port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyRooms.java`
   from the clone directory; confirm only r11c rows moved.
3. `EnemyShuffle.java:678-684`: for `(room == 0x11c && 0xC9 <= no && no <= 0xD1)` skip the `set=0`
   write and the `A_SET` allowance, leaving disc `0x1D/0x21` intact. Luis stays protected by
   `KEEP_ROWS` and `merchant()` at `:379-381,587`.
4. Update the checks that encoded the freeze: `check_enemy_rooms.py:152-157` (attackers now SPAWN,
   `{0xC8}` still KEEP), `check_special_fields.py:153-171` (full deals allowed for the nine rows,
   Luis still byte-exact), `check_new_spawns.py` (`PROMOTED` includes r11c `0xC9..0xD1`).

Check: `check_cabin_attackers.py` GREEN; `check_enemy_rooms.py`, `check_new_spawns.py`,
`check_special_fields.py`, `check_script_spawns.py` GREEN. Commit.

## Task 5 — Full gate and build

Run, in order, from the workspace root:

```
python3 .harness/analysis/check_enemy_java.py
python3 .harness/analysis/check_enemy_rooms.py
python3 .harness/analysis/check_script_spawns.py
python3 .harness/analysis/check_new_spawns.py
python3 .harness/analysis/check_special_fields.py
python3 .harness/analysis/check_module_guard.py
python3 .harness/analysis/check_trader_untouched.py
python3 .harness/analysis/check_count_gate.py
python3 .harness/analysis/check_count_alias.py
python3 .harness/analysis/check_readem_flags.py
python3 .harness/analysis/check_dealt_muted.py
python3 .harness/analysis/check_family_variants.py
python3 .harness/analysis/check_cabin_attackers.py
python3 .harness/analysis/run_all_lists.py
python3 .harness/analysis/stress_all_on.py
bash .harness/analysis/check_hooks.sh
python3 .harness/analysis/whole_prepare.py   # from case-sensitive scratch tree
```

Fix the failing stage before rerunning. Then check `git status`, `git diff --check`, confirm no
unintended files, and only then push both `feature/enemy-module-guard` and
`ci/enemy-module-guard`. GitHub Actions builds `ci/**`; report the artifact ID to the player.
**Do not install any APK on the phone.**

## Definition of done

All checks green, CI green, artifact reported, and the player has been told: test with the
invisibility cheat OFF first, then watch for the named weapon/helmet combinations and for the
cabin attackers entering before the 40-kill gate times out.
