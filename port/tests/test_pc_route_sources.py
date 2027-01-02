#!/usr/bin/env python3
"""Source and PC-package regression for the PC Build B route generator.

The bridge that converts the PC Build B door state model into the campaign Deal, the PC
182/183 segment export and the shared CE4 safety inspector (DoorProof, used by both door
planners) live in PcDoorRoute.java / DoorProof.java. The Java fixtures in
port/tests/PcRouteHarness.java exercise behaviour; this file guards the rules and the PC
evidence they were built from:
- the link rule allows reserved key doors (174/176 draw them) but never ignored source
  events or no-return sockets, and the legacy checkLinks rule is not reused;
- the PC 182 export target list matches the shipped PathSegments files;
- stage 5/6: DoorShuffle.generate uses the filtered-pool PC pipeline (route-driven one-way
  transitions, r331/r332 arena tail attached last, vanilla-scale Auto route, directed trap
  check, shared gate, 32-attempt retry) unless the same-stage option keeps the legacy segment
  planner;
- the item side runs on the PC deal's lock model and the route-level retry.
"""
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
APP = ROOT / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
ROUTE = APP / "PcDoorRoute.java"
DOOR_PROOF = APP / "DoorProof.java"
DOOR_SHUFFLE = APP / "DoorShuffle.java"
DOOR_STATE = APP / "DoorState.java"
DOOR_PARITY = APP / "DoorParity.java"
PC_SEGMENTS = (ROOT.parent / "Rnd_April_11_B/RE4_PC_Randomizer/Tools/DoorRandomizerData"
               / "PathSegments")


def key_locked_rooms(text):
    match = re.search(r"\bKEY_LOCKED\s*=\s*\{(.*?)\n\s*\};", text, re.S)
    if not match:
        raise AssertionError("missing KEY_LOCKED table")
    return {int(a, 16) for a, _ in re.findall(r"\{(0x[0-9A-Fa-f]+),\s*(\d+)\}", match.group(1))}


class PcRouteSources(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.route = ROUTE.read_text()
        cls.proof = DOOR_PROOF.read_text()
        cls.shuffle = DOOR_SHUFFLE.read_text()
        cls.state = DOOR_STATE.read_text()
        cls.parity = DOOR_PARITY.read_text()

    def test_bridge_present(self):
        for marker in (
                "final class PcDoorRoute",
                "static Set<Integer> poolRooms()",
                "static DoorState poolState()",
                "static DoorState filteredState()",
                "static DoorShuffle.Deal toDeal(DoorState state)",
                "static void validate(DoorShuffle.Deal deal)",
                "static List<Integer> segmentTo(DoorShuffle.Deal deal, int target)",
                "static Map<Integer, List<Integer>> exportSegments(DoorShuffle.Deal deal)",
                "static List<Integer> segmentTargets()",
                "static DoorShuffle.Deal attempt(long seed, int straightPaths)"):
            self.assertIn(marker, self.route)

    def test_link_rule_allows_reserved_key_doors(self):
        check = self.proof.split("static void checkLink", 1)[1]
        check = check.split("static void validate", 1)[0]
        self.assertIn("DoorParity.pcCleanupSource", check)
        self.assertIn("DoorParity.pcDestination", check)
        self.assertIn("DoorParity.ignoredSource", check)
        self.assertIn("DoorParity.noReturn", check)
        self.assertIn("cleanup = srcA && srcB", check)
        # The legacy rule refuses reserved key doors; the shared gate must not call it.
        self.assertNotIn("DoorParity.checkLinks", self.proof)
        self.assertNotIn("DoorParity.checkLinks", self.route)
        self.assertNotIn("DoorParity.pcSource(", check)

    def test_legacy_rule_still_used_by_legacy_campaign(self):
        self.assertIn("DoorParity.checkLinks(deal.links);", self.shuffle)

    def test_gate_keeps_ce4_proof(self):
        gate = self.proof.split("static void validate", 1)[1]
        for marker in ("!ends.equals(sockets.keySet())", "DoorParity.TRANSITIONS",
                       "deal.transitionLandings",
                       "DoorShuffle.buildDirected(deal.links, deal.vanillaEdges,",
                       "Trap room r",
                       "DoorShuffle.keysReachableBeforeLockedDoors(fromStart)",
                       "for (int target : segmentTargets())",
                       "PcDoorRoute.REQUIRED_CAMPAIGN_ROOMS",
                       "deal.transitionRowCount()", "deal.proven = true"):
            self.assertIn(marker, gate)
        # Stage 6 dropped strong connectivity / anchor permutation in favor of the directed trap check.
        self.assertNotIn("DoorShuffle.buildAdj(base)", gate)
        self.assertNotIn("deal.anchorDest", gate)

    def test_gate_is_shared_by_both_planners(self):
        self.assertIn("DoorProof.validate(deal);", self.route)
        self.assertIn("DoorProof.validate(deal);", self.shuffle)
        # The legacy planner no longer carries its own copy of the reachability proof.
        self.assertNotIn("Lost room r", self.shuffle)
        self.assertNotIn("reachableFrom(actual", self.shuffle)

    def test_conversion_marks_blocked_partner(self):
        conv = self.route.split("static DoorShuffle.Deal toDeal", 1)[1]
        conv = conv.split("static void validate", 1)[0]
        self.assertIn("new DoorShuffle.Link(a, b, true)", conv)
        self.assertIn("new DoorShuffle.Link(a, a, true)", conv)
        self.assertIn("new DoorShuffle.VanillaEdge(sockets.get(from), sockets.get(to))", conv)
        self.assertIn("One-way PC link", conv)
        self.assertIn("new DoorShuffle.Link(sockets.get(ka), sockets.get(kb), false)", conv)

    def test_segment_export_is_used_door_bfs(self):
        self.assertIn("return deal.pathTo(target);", self.route)
        self.assertIn("return DoorProof.segmentTargets();", self.route)
        compat = self.proof.split("static List<Integer> segmentTargets()", 1)[1]
        compat = compat.split("}", 1)[0]
        for marker in ("DoorParity.KEY_LOCKED", "targets.add(0x112)", "targets.add(0x40E)",
                       "targets.add(0x20E)", "targets.remove(0x30D)", "targets.remove(0x31B)",
                       "targets.remove(0x31C)"):
            self.assertIn(marker, compat)

    def test_export_targets_match_shipped_pc_segments(self):
        files = sorted(p.stem for p in PC_SEGMENTS.glob("r*.txt"))
        expected = key_locked_rooms(self.parity) | {0x112, 0x40E, 0x20E}
        expected -= {0x30D, 0x31B, 0x31C}
        self.assertEqual(sorted("r%03x" % room for room in expected), files)

    def test_pc_route_generator_wired(self):
        self.assertIn("if (o.sameStageOnly) return generateLegacy(seed, o);", self.shuffle)
        self.assertIn("return generatePc(seed, o);", self.shuffle)
        self.assertIn("PcDoorRoute.attemptFiltered(attemptSeed, o.minimumRooms, o.straightPaths)",
                      self.shuffle)
        pc = self.shuffle.split("private static Deal generatePc", 1)[1]
        for marker in ("PcDoorRoute.AUTO_MIN_ARENA_HOPS",
                       "attempt + 1 >= maxAttempts", "refusedLinks = attempt",
                       "bestShallow"):
            self.assertIn(marker, pc)
        self.assertIn("DoorProof.validate(deal);", self.route)
        self.assertIn("filterReachableBeforeLock", self.shuffle)
        # Stage 6 removed anchor permutation completely.
        self.assertNotIn("DoorAnchors.draw", pc)
        self.assertNotIn("DoorAnchors.selfLanding", pc)
        # The PC pipeline never runs the legacy fixed-spine story checks.
        self.assertNotIn("Required story segment bypassed", pc)
        self.assertIn("static DoorState fromCatalogPool(Set<Integer> pool)", self.state)
        self.assertIn("int eligiblePathRoomCount()", self.state)
        self.assertIn("boolean holdArenaTail;", self.state)
        self.assertIn("deal.pcRoute = true;", self.route)
        self.assertIn("boolean pcRoute;", self.shuffle)
        self.assertIn("Socket[] transitionLandings;", self.shuffle)
        self.assertIn("assignTransitionLandings(", self.route)
        self.assertIn("attachArenaTailLast(", self.route)
        self.assertIn("attachRequiredRooms(", self.route)
        self.assertIn("closeShortcutVanillaEdges(", self.route)
        self.assertNotIn("closeOrphans(", self.state)

    def test_pc_option_mapping_matches_pc_360(self):
        attempt = self.route.split("static DoorShuffle.Deal attemptFiltered", 1)[1]
        for marker in (
                "filteredState(true)",
                "state.eligiblePathRoomCount()",
                "if (roomTarget > 0) length = Math.min(roomTarget, eligible);",
                "int lo = Math.min(eligible, 52);",
                "int hi = Math.min(eligible, 68);",
                "if (pathLimit > 0) branches = Math.min(length, pathLimit);",
                "else branches = Math.min(length, length / 3 + 1);",
                "branches = Math.max(1, branches);",
                "new Random(DoorShuffle.randBound(seed, 802, 100000000))",
                "shuffled.mainPathLength = length;",
                "secondary.mainPathLength = length;",
                "secondary.maxStraightPaths = branches;",
                "attachRequiredRooms(",
                "assignTransitionLandings(",
                "attachArenaTailLast(",
                "closeShortcutVanillaEdges("):
            self.assertIn(marker, attempt)

    def test_pc_route_lock_model_and_item_retry(self):
        # Per-socket lock gating (the keyed socket's own room event) and transition edges.
        closure = self.shuffle.split("Closure closure(", 1)[1]
        for marker in ("if (unlocked(link.a, held, freezerOpen, wasteOpen))",
                       "if (unlocked(link.b, held, freezerOpen, wasteOpen))",
                       "addTransitions(adj);", "out.complete = true;"):
            self.assertIn(marker, closure)
        item = (APP / "ItemShuffle.java").read_text()
        self.assertIn("static final class RouteDeadlock", item)
        self.assertIn("static boolean vanillaSolvable(DoorShuffle.Deal route)", item)
        self.assertIn("route.beforeGate(0x101, 25)", item)
        self.assertNotIn("villagePath", item)
        self.assertNotIn("mainCorridors", item)
        enemy = (APP / "EnemyShuffle.java").read_text()
        self.assertIn("ItemShuffle.vanillaSolvable(candidate)", enemy)
        self.assertIn("catch (ItemShuffle.RouteDeadlock ex)", enemy)
        self.assertIn("ItemShuffle.generate(attemptSeed, cfg.items, itemSource, candidate)",
                      enemy)

    def test_helpers_shared_with_legacy(self):
        for name in ("addEdge", "buildDirected", "reachableFrom"):
            self.assertNotIn("private static " + ("void " if name == "addEdge" else
                             "Map<Integer, Set<Integer>> " if name == "buildDirected"
                             else "Set<Integer> ") + name + "(", self.shuffle)
            self.assertIn("DoorShuffle." + name + "(", self.proof)
        self.assertNotIn("private static boolean keysReachableBeforeLockedDoors", self.shuffle)


if __name__ == "__main__":
    unittest.main()
