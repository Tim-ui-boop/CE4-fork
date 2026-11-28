# Family weapon/appearance variety + cabin attackers — design

Date: 2026-11-29
Status: implemented and verified offline on 29 Nov 2026; GitHub Actions build pending; player playtest pending
Scope: offline enemy data dealer only; no engine patch, no APK install by the agent.

## Goal

Across many seeds the player should see much more variety in **village Ganados, castle zealots and
island soldiers**: different looks, weapons from the disc's own set, and helmet/weapon combinations.
The Luis cabin attackers should be dealt like other scripted rooms again.

The disappearing Leon/Ashley models and carried weapons are explicitly **out of scope** for this
pass (player decision, 29 Nov 2026).

## In scope

1. **21 new pool entries**: 19 family variants (six village, six castle, seven island), each with
   a forced weapon and the head-armour bit (bit 9), plus two experimental enemies (Novistador and
   the real Mendez boss) requested by the player for testing.
2. A **second settings word** in the launcher (a new "More variants" section) because the current
   32-bit options word has only seven free bits.
3. Promotion of r11c rows `0xC9..0xD1` from DRIVEN to SPAWN, preserving their vanilla `set`.
4. Offline verification, a GitHub Actions build for the player to install and playtest.

## Out of scope

- Spawn timing/counts, HP scaling, enemy-held drops, hand-built actors, island shields as a new
  engine feature, r100 `EmSetEvent` actors, r101 `0x3c..0x46` motion work.
- Removing the campaign-wide special-TYPE guard: it protects 438 DRIVEN rows, including Luis.
- Non-zero `set` values. Research shows weapons use `set=0` safely; the non-zero presets are the
  known `MotionSetCore` crash source, so the dealer keeps writing `set=0` (except r11c below).

## Design

### 1. The 19 variants

All entries are appended to the **end** of `POOL` (indices 16..34), so existing bit meanings and
hash salts do not move. All are `basic=false`, `massive=false`; all IDs are vanilla GameCube
modules. Bit 9 means hat (village), gold mask (castle) or full face guard (island).

| family | label | id(s) | type(s) | forced weapon bit | confidence |
|---|---|---|---|---|---|
| village | Sickle woman (hat) | `0x16` | `11,12` | 27 sickle | high |
| village | Torch villager (hat) | `0x12,0x13` | `0,1,3` | 11 torch | high |
| village | Axe villager (hat) | `0x12,0x13` | `0,1,3` | 29 hatchet | high |
| village | Hoe villager (hat) | `0x12,0x13` | `0,1,3` | 31 hoe | high |
| village | Bowgun villager (hat) | `0x13` | `0,1,3` | 15 bowgun | medium |
| village | Knife villager (hat) | `0x15,0x16` | `3,4`/`11,12` | 14 knife | medium |
| castle | Throwing scythe zealot (helmet) | `0x1B,0x1C` | `7,8`/`7,9` | 26 scythe | high |
| castle | Rocket zealot (helmet) | `0x1A` | `7,8,9` | 30 rocket | high |
| castle | Shield zealot (helmet) | `0x1B,0x1C` | `7,8`/`7,9` | 31 shield | high |
| castle | Torch zealot (helmet) | `0x1B,0x1C` | `7,8`/`7,9` | 11 torch | high |
| castle | Mace zealot (helmet) | `0x1B,0x1C` | `7,8`/`7,9` | 29 mace | high |
| castle | Bowgun zealot (helmet) | `0x1B,0x1C` | `7,8`/`7,9` | 15 bowgun | high |
| island | Stun-rod soldier (guard) | `0x1D` | `14..21` | 26 stun rod | high |
| island | Hammer/club soldier (guard) | `0x1D` | `14..21` | 11 club | high |
| island | Axe soldier (guard) | `0x1D` | `14..21` | 27 axe | high |
| island | Rocket soldier (guard) | `0x1D` | `14..21` | 30 rocket | high |
| island | Mace soldier (guard) | `0x1D` | `14..21` | 29 mace | high |
| island | Tall gas-mask hammer (guard) | `0x1E` | `23,25` | 11 club | medium |
| island | Tall "End of Century" hammer (guard) | `0x1F` | `24` | 11 club | medium |

Evidence: `src/t_emlist/t_emlist.cpp:31-37,53-69,92-98,124-130,135-141,150-163`;
`src/em10/em10.cpp:18029-18113` (flag → weapon type), `:18241-18245,18276-18281` (helmet),
`:2909-2913` (`set`), `:18680-18725` (shield), `:9656-9745` (throwing scythe),
`:10338-10341,3287-3306` (hammer/club and tall scale); model slots in each `src/emXX/*_set.cpp`.
The castle rocket works on `0x1A` even though `mot[67]=0`: `em10.cpp:18043-18050` maps bit 30 to
`Wep_type 0xC` from the archive. All weapons work with `set=0`.

### Experimental entries (player request, 29 Nov 2026)

| option-word-2 bit | label | id | types | notes |
|---|---|---|---|---|
| `1<<19` | Novistador (experimental) | `0x2D` | `0,2` | ground/crawling types only with `set=0`; winged/air presets are unavailable |
| `1<<20` | Mendez boss (experimental) | `0x35` | `0` | standalone whole-boss form with `set=0`; add `0x35` to `HEAVY_IDS` |

Both are **off by default** (bit off and ratio 0): the player must tick the box **and** raise the
1-in-N stepper before they can appear. They are restricted to OPEN rooms: counted-room scripts and
the engine count-alias patch do not know these ids, and forcing them into counted rooms could leave
a kill-all gate shut. `0x35` is a heavy parts cost; `0x34` is the wrong model and stays removed.

**Composition.** A `FORCE_WEAPON` array keyed by the appended pool index holds each member's forced
weapon plus bit 9. For these rows the writer clears every weapon bit **and** the `0x2000` "Pickup
waist" bit from the source, then writes that forced flag. This guarantees the named combination.
We do **not** change the global `WEAPON_MASK`, so existing families keep their current weapon
behaviour. Never put two weapon bits in one entry: later `em10WeaponInit` checks overwrite the
earlier `Wep_type`. The SHIELD modifier is masked out on forced rows because bit 31 would be a
second weapon bit; the HELMET modifier (1-in-10) stays for other enemies and is harmless here.
The four `0x1B/0x1C` zealots use type 7 only, the one type both models support
(`src/em1b/em1b_set.cpp:43-54`, `src/em1c/em1c_set.cpp:43-54`).

### 2. Second settings word

- New preference `enemyRandomizer/options2` (`MainActivity.java:33`), read/written beside `options`
  at `:196-202,215,258,307`, with a second labelled section of checkboxes and 1-in-N steppers at
  `:203-266`. Ratios use new keys `r16..r34`.
- `EnemyShuffle.java`: new default word for the high-confidence entries, threaded through the deal
  entry points (`:271,276,387,417,426,525`) and `(options2 & bit)` tests. Old word-1 bits and
  `RE4_OPTIONS=31460375` keep their exact meaning.
- **Behaviour change:** enabling the new variants by default makes old seeds deal differently.
  That is intended for a content update; no saved settings are deleted, and the old word still
  controls the old 16 members. The **four** medium-confidence entries start off (ratio 0).
- Offline harness runners gain an options-2 argument (`run_all_lists.py`, `stress_all_on.py`,
  `check_preview_deal.py`, `run_swap_deal.py`, `check_heavy_two.py`).

### 3. Cabin attackers

- `port/tools/enemy_random_table.py:65-107`: add `0x11c: {0xC9..0xD1}` to `SPAWN`; leave
  `KEEP_ROWS` `0x11c:{0xC8}` at `:47-55` unchanged. Regenerate `EnemyRooms.java` with `--java-out`.
- `EnemyShuffle.java:678-684`: for `(room == 0x11c && 0xC9 <= no && no <= 0xD1)` do **not** write
  `set=0`; keep the disc's `0x1D/0x21`. Those values become the cabin-route flags at
  `src/em10/em10.cpp:2909-2913,16714-16749`.
- Luis stays protected twice: `KEEP_ROWS` and `merchant(id 0x13, type 0x06)` at `:379-381,587`.
- The invisibility cheat is a plausible contributor to the old hang but not a proven cause;
  playtest with it **off** first, then once on.

### 4. Verification before any push

Offline: `check_enemy_java.py`, `check_enemy_rooms.py`, `check_script_spawns.py`,
`check_new_spawns.py`, `check_special_fields.py`, `check_module_guard.py`, `check_trader_untouched.py`,
`check_count_gate.py`, `check_count_alias.py`, `check_readem_flags.py`, `check_dealt_muted.py`,
then `run_all_lists.py`, `stress_all_on.py` and `whole_prepare.py` from the case-sensitive scratch
tree. New assertions: each high-confidence variant appears in at least one seed, always carries its
forced weapon + bit 9, never carries two weapon bits; medium entries stay vanilla until enabled;
r11c attackers change ID while `set` and Luis's row stay disc-identical.

Build: push `feature/enemy-module-guard` and `ci/enemy-module-guard` only after the offline gate is
green; GitHub Actions artifact for the player to install and playtest. No APK is installed by the
agent.

## Risks

- Tall island IDs `0x1E/0x1F` and bowgun/knife villagers are medium confidence; if a deal fails
  the offline generator assertions or playtest catches it, and those entries can be switched off
  without touching the rest.
- Throwing scythe and club motions use existing `set=0` routines, but a full campaign wave is still
  only proven by a playtest.
- Four-module budget: new IDs compete for slots; `fits()`/`overBudgetRooms()` still refuse or
  restore over-budget rooms, checked by `run_all_lists.py`.
- Novistador has a documented random-crash history on PC; it is experimental and off by default.
- Mendez has no recorded parts measurement; it is heavy, muted, and off by default.
- Old seeds change when the new defaults are enabled; intended, but worth telling the player.

## Approval

Implement only after the player approves this document. Then use the writing-plans workflow to
turn it into an ordered implementation plan.
