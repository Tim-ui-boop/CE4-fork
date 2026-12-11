# Bouncy Player Grenades — Design

**Status: approved by the project owner.**

## Intent

Add an optional, lively ricochet mode for player-thrown grenades. The owner wants normal hand grenades to launch faster, bounce repeatedly, and nick enemies on contact; incendiary and flash grenades should also bounce, triggering their effects on every ricochet, then stop after a configurable fuse instead of bouncing forever.

## Approaches considered

1. **Hand grenades only:** smallest behavioral change; leave floor-triggered incendiary and flash behavior vanilla. This was the safe initial recommendation.
2. **All three player grenade types (chosen):** meet the requested behavior by preserving the hand grenade's native fuse and making incendiary/flash impact-triggered effects repeat while they ricochet, with a configurable timed stop.
3. **All thrown explosives, including enemy projectiles:** broader physics and encounter changes; excluded for this feature. Eggs also remain vanilla.

## Proposed behavior

- Add a default-off launcher setting, **Bouncy Grenades**, plus an adjustable ricochet fuse for incendiary and flash grenades. Proposed control: 1–10 seconds in 1-second steps, default 5 seconds. The choice is saved independently and mirrored into `randomizer/config.txt`, so it does not require pressing Randomize Now. Generated configs snapshot the same settings.
- **Turn Off interaction (owner decision):** the current button deletes `config.txt`; it will also disable and uncheck Bouncy Grenades, while keeping the selected fuse time saved for later.
- When enabled, player grenade types 0–2 (hand, incendiary, flash) launch at 1.5× their normal velocity and retain 98% of impact speed after each scenery bounce. Floor contacts also get an upward rebound of at least half the post-damping speed; wall and ceiling contacts reflect from their collision normals.
- The hand grenade keeps its released 45-frame fuse. While it travels, a swept contact check uses the game's knife-strength hit path (`0x10`) to deal a small, ordinary enemy hit; the game's hit cooldown and enemy-specific damage rules remain in force.
- Incendiary and flash grenades use the selected fuse, measured in real seconds using the live game-frame rate. Each floor, wall, or ceiling ricochet runs that grenade's existing effect without destroying it. When the fuse expires, the normal final effect runs and the grenade is destroyed.
- This deliberately reuses the released effects: incendiary impacts register their existing 75-frame fire damage area; flash impacts run the existing flash hit check. Repeated impacts can therefore reapply damage or flash/stun effects before the final fuse. This is an intended consequence of “trigger the effects on each ricochet,” not a cosmetic-only bounce.
- With the option off, or for eggs/enemy-thrown explosives, released behavior is unchanged. Existing water handling and Egg Surprise behavior remain separate.

## Constraints and verification

- Do not edit matching `src/`/`include/` files directly. Implement gameplay through ordered whole-port patch **0293**, a registered native runtime helper, and launcher-side settings/config plumbing.
- Add a regression that checks the default-off gate, the three player grenade types, repeated impact effects without early destruction, timed final detonation, live-FPS fuse conversion, contact-damage flags, and config persistence. Run it, path-case validation, and the complete `whole_prepare.py` patch chain.
- Build the reviewed commit through the project's GitHub Actions route for ARM32, ARM64, core APK assembly, and artifact upload. A full phone playthrough is still outstanding; source checks/build success will not be described as gameplay proof.
