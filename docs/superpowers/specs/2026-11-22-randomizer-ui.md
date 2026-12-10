# Randomizer UI — launcher redesign

Scope: the Android randomizer controls only. Do not redesign Start game, disc import, the room browser or the in-game menus. Replace the long launcher button list with one Randomizer entry opening a scrollable native panel. Opening, closing or switching layouts never writes rooms.

## Default panel
- **Room collection**: Collect rooms, with a short explanation that collection adds missing editable copies and leaves existing copies alone.
- **Shuffle items and doors**: choose Main path with branches (default) or Swap door pairs. Give each a one-line explanation. One primary **Shuffle items and doors** button runs the selected existing generator. Label the seed control **New random seed**; support reusing a signed seed. Show region mixing only for layouts which implement it.
- **Result**: keep the latest action's feedback readable in the panel. Distinguish “nothing written” from “rooms written; route check incomplete.” Preserve the underlying report and offer the door report when relevant. A room-route check is not a playthrough guarantee.
- **Enemies**: a short location hint in the core build: Cheats & Mods → Game. No fake offline enemy checkbox or shared-seed claim.

## Secondary controls
- **Advanced** (collapsed): items only, doors and keys, room exceptions for doors/items, and the two existing reports with distinct names. The old item patch test and unsafe spine are not visible; keep their implementation.
- **Manage collected rooms** (separate): Delete collected rooms, with cancel-first confirmation explaining that copies must be recollected; discs and saves stay intact. No automatic cleanup.

## Visual and verification criteria
Use the existing native theme and sentence-case labels, one prominent action, aligned full-width sections, generous touch targets and no fixed-height text containers. Keep long reports out of button captions. Check narrow/landscape layout and larger text. Verify handler mappings for both layouts and advanced actions, signed seed input, mode-specific options and the cancel path. Do not run a destructive action against the player's collection to test the UI. No generator, data-format or save changes in this redesign.
