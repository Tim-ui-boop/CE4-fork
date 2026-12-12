# Playable Luis (patch 0294) — design and limits

Luis plays the story as `pl_type` 6 through the existing character replacement
cheat (patch 0195): the cheat menu's "Player character" row gains Luis beside
Leon (bits 32..224 of the switches already hold types 0..7, so 6 fits without a
format change; saves keep Leon, as with every stand-in).

## How he is built

- `cPlLuis` (game/pl_leon.cpp, patch 0294) is Leon's player construction —
  init, weapon load, camera, briefcase, doors, saves are all the player's own.
- His model and motions come from his partner archive `em/pl14.drs`, read by
  the runtime at the room start into the cheat MEM1 gap after Leon's archive
  (`re4_luis_arc`, cheats.cpp). At pl_type 6 `pG->pPlayer` is Leon's archive.
- His own animations are kept: footwork (idle/walk/run/turns/turn-180 slots),
  hair cloth, and the handgun draw/aim/fire/holster/reload (wep/pl_handgun.cpp).
- Leon's animations fill what Luis has none of: knife and back step (weapon
  archives), ladder, crouch, damaged sets, neck motions, every non-handgun
  weapon. His cabin body carries its hands, so no hand models are swapped
  while his archive is present. Without the archive he is Leon throughout.

## Known limits (need phone testing)

- Borrowed motions were authored for Leon's skeleton; if part layouts differ,
  a borrowed motion can move the wrong parts. The cabin fight is the test:
  walk/run/aim/fire/reload are his own there, knife/back/ladder are Leon's.
- The handgun reload plays his motion but refills on the weapon level's timing.
- Cutscenes and radio still show Leon (patch 0195's event bodies); the cabin
  partner Luis does not spawn while Luis is the player (he is the player).
- Ganado melee reactions stay Leon's (he has no Mercenaries move set).

Regression: `port/tests/test_luis_player_sources.py`.

## Phone test of c48b2581, fixed by patch 0295

The first build's case screen never opened, sound streaming stalled and the
life meter was wrong; the core log filled with endless DVD read retries. All
`pl_type` switches with no case 6: the sub screen's weapon filename (garbage
name retried forever in the shared disc queue), its preview model builders and
weapon-change request, the life meter's unit select, and `getLifeLevel`'s
 UNKNOWN-PL-TYPE danger default. Patch 0295 gives Luis Leon's filenames and
life meter, his own case-screen model (`luisModelInit`), and his 1200 life
scale. The case screen now shows Luis himself, not Leon.

Second phone test (build 7041151a): healthbar and inventory fixed, but he
could not aim/shoot/throw and had overlapping wrong sounds until a weapon
switch. Patch 0296: `joyKamae` defaulted to 0 for pl_type 6, so every weapon
routine holstered instantly — he joins the gun characters' arm in both
branches. And his motions' sound keys now dispatch as `cSubLuis::seqSeCtrl`
dispatches them (foot bank +7, his bank 8), detected by the motion pointer
falling in his archive; the player's dispatch had played them in Leon's banks
(illegal SE numbers in the log until a weapon switch restored Leon's
footwork). Regression: 13 tests.
