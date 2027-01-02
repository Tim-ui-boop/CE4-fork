**Doors, items, enemy-held keys or PC parity:** read `CE4-fork/port/docs/unified-campaign.md` first. The authoritative checkout is `CE4-fork/` on branch `true-randomizer`.

# Current verified handoff

- **Latest verified code/build commit:** `4fedfd7a5` (`Randomize the starting-house loading door with an opening corridor`); documentation-only commits may be ahead on both branches. The working tree was clean at handoff.
- **Latest build:** GitHub Actions run `50659693214`, successful ARM32/ARM64 build, core APK assembly and upload; artifact `CubeEvil4-core-debug-apk` id `17380400716` (expires; re-run if missing).
- **Latest source commits:** `4fedfd7a5` randomizes the starting-house loading door; `4d8aaa2df` reorganizes the launcher; `d0273ac62` is the integrated campaign route/progression/key-carrier milestone.
- **Opening loading door:** the opening segment is fixed `r100 -> r101`. It previously could be empty, so the starting house kept the vanilla Village Square transition. `DoorShuffle` now reserves and randomly selects an eligible opening corridor before other segments consume rooms. `RouteHarness` checks 160 seeds per door mode have a non-vanilla first loading destination and variety; 1,000 combined stress deals per mode passed after this change. This is the loading transition, not normal non-loading doors inside the house.
- **Launcher:** the True Randomizer hub now puts Randomize Now, seed and Turn Off first; shows a Next New Game summary and changed-settings notice; separates section settings (Enemies, Items & Keys, Doors & Rooms, Starting Case, Merchant, Weapons), Extra Rules (Bouncy Grenades, Egg Surprise) and Tools & Help (Room Capture, Guide, Seed Log); keeps PC presets at the bottom. Duplicate Enable switches in five detail pages were replaced by one section status button using the same setting as the hub. Layout is compile/check verified but not phone-tested.
- **Integrated campaign:** live secondary-door pairing for reviewed Village/dock/annex termini; Grail/Gallery routes compete for reversible corridors; Garden cleanup can reuse multiple corridors across stages; validation requires all 28 modeled rewards and checks Valley halves, Moonstones and Ashley room restrictions; enemy-held key items work independently when ordinary randomized enemy drops are off. The prepared native death/pickup fixture passed with the randomized Storage Card carrier `1C/07`.

## Verified checks at `4fedfd7a5`

- `check_ui_java.py`: launcher and 8 deal classes compile cleanly.
- `RouteHarness .harness/alllists/disc/files`: passed, including the starting-house opening-door test and existing campaign/key/Grail checks.
- `CampaignStress`: 1,000 deals in each of cross-stage and local modes, zero refusals, active-file preservation on deliberately refused deals; latest offline drop counts cross 1,264 / local 1,347 (distinct assignments 641 / 705).
- `check_reliability_ui.py`, `check_deal_and_show.py`, `check_true_fixes.py`, `check_path_case.py`, `git diff --check`: passed.
- GitHub Actions `50659693214`: case check, ARM32/ARM64 native builds, APK assembly and artifact upload passed.

The full 13-check suite was last run green at `d0273ac62` before the launcher/opening-door changes. Rerun it after the next shared generation or native change; do not describe the legacy `check_true_fixes.py` 106-room walk as proof of the latest full campaign.

## What remains

The planner still keeps many story anchors and fixed connections. It does not yet implement Build B's wider room pool, fully dynamic main-route selection/order or unrestricted leftover-door pairing and loops. The user's complaint that doors and keys still feel boring is valid; the latest fix only removed the constant vanilla first loading transition. Physical geometry, Ashley chapters, chapter transitions, save/revisit behavior and full phone playability remain unverified. No PC seed-for-seed equivalence is claimed. The latest APK has not been phone-tested. Keep both US discs and `Rnd_April_11_B/` read-only; never install APKs on the owner's phone—build via GitHub Actions and give the artifact link.

## Historical notes

Older handoff sections describing duplicate room categories, 9/19-room pools, whole-room swaps and uncommitted DoorShuffle/ItemShuffle work are obsolete. Use current source, `port/docs/unified-campaign.md`, and fresh tests. Do not reset or clean the checkout to revisit old drafts.
