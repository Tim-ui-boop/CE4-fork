# Stalker Krauser combined phone fixes

## Scope

Prepare one CI test build for the reported Stalker Krauser phone issues:

- select the Stalker run motion;
- fire the bow volley as three rapid arrows while preserving native ammo and hit handling;
- make the Stalker grenade release and inventory consumption occur once;
- label the ordinary and Stalker grab touch actions separately;
- use the paired human Krauser knife capture for the Stalker grab and make the captured enemy fatal;
- add double-flick evasions, the Verdugo combat QTE roll, a five-animation normal knife chain, and sustained Stalker TMP poses;
- investigate the opening knife-fight outfit. The cutscene uses the same actor name and a matching body hierarchy, but its assets differ from the current ruins assembly. No outfit swap is included in this build.

Mercenaries Krauser, HUNK, ordinary bow fire, ordinary grenade behavior, story action dispatch, and unrelated character controls remain unchanged.

## Implementation units

1. Add source regressions covering the new patch markers and the two distinct touch labels.
2. Update the numbered native patches at the owning seams: player run/bow/grenade, manual melee target routing, and the em39/em10 capture handoff.
3. Add Stalker side-step and finish animation tracks to the compact archive; keep the current model assembly.
4. Run the focused Stalker tests, path-case check, full `whole_prepare.py`, and the nearest existing randomizer/source checks.

## Phone acceptance checks

On the resulting APK, verify walk/run; double-flick back, left and right; a Verdugo combat QTE; the normal knife chain on an enemy; a sustained TMP burst; ordinary bow fire versus rapid Volley; and a hand grenade with the count before and after. Try ordinary Grab and Knife Grab on an eligible Ganado: the latter should kill it without a mash prompt and return control. Compare Mercenaries Krauser and an unchanged story action afterward.
