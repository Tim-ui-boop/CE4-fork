#!/usr/bin/env python3
"""Real-ISO checks for the experimental per-room enemy sound planner and generation."""
import hashlib
import json
import pathlib
import shutil
import struct
import subprocess
import sys

WS = pathlib.Path(".").resolve()
REPO = WS / "CE4-fork"
APP = REPO / "port/android-decomp/app/src/main/java/com/ast/re4decomp"
WORK = WS / ".harness/enemy-sound-plan"
DISC = WS / "Resident Evil 4 (USA) (Disc 1)/Resident Evil 4 (USA) (Disc 1).iso"
DISC2 = WS / "Resident Evil 4 (USA) (Disc 2)/Resident Evil 4 (USA) (Disc 2).iso"
BASELINE = json.loads((WS / ".harness/analysis/enemy_sound_off_baseline.json").read_text())
sys.path.insert(0, str(REPO / "port/tools"))
sys.path.insert(0, str(REPO / "tools"))
from original_import.gcm import Disc  # noqa: E402
import drs  # noqa: E402

RUNNER = r'''
package com.ast.re4decomp;

import java.io.File;

public final class SoundPlanRunner {
  private static int failures = 0;
  private static void check(boolean ok, String message) {
    if (!ok) { System.out.println("FAIL: " + message); failures++; }
  }
  private static int[] ids(int... values) { return values; }

  public static void main(String[] args) throws Exception {
    EnemySoundPlanner planner = new EnemySoundPlanner(new File(args[0]));
    check(planner.bankId(0x1a) == 0x11 && planner.bankId(0x1b) == 0x11
        && planner.bankId(0x1c) == 0x11, "castle aliases must share bank 0x11");
    check(planner.bankId(0x1d) == 0x1d && planner.bankId(0x20) == 0x1d,
        "island aliases must share bank 0x1d");

    EnemySoundPlanner.RoomPlan r100 = planner.plan(0x100,
        ids(0x12, 0x21, 0x23, 0x2a), ids(0x12, 0x21, 0x1d, 0x36),
        ids(0x12), ids(-1, -1, 4, 7));
    check(r100.decision(0x1d) == EnemySoundPlanner.ALLOW, "r100 should allow JJ em1d");
    check(r100.decision(0x36) == EnemySoundPlanner.MUTE, "r100 must mute second large em36");
    check(r100.allowedBankCount() == 1, "r100 should enable exactly one bank");
    check(r100.decision(0x12) == EnemySoundPlanner.VANILLA,
        "kept vanilla officer/villager bank must remain vanilla");

    EnemySoundPlanner.RoomPlan r101 = planner.plan(0x101,
        ids(0x15, 0x26, 0x28), ids(0x15, 0x26, 0x1b, 0x2c),
        ids(0x15, 0x26), ids(-1, -1, 5, 13));
    check(r101.decision(0x2c) == EnemySoundPlanner.ALLOW,
        "r101 should prioritize boss Verdugo before elite Garrador");
    check(r101.decision(0x1b) == EnemySoundPlanner.MUTE,
        "r101 second large castle bank must be muted for budget");
    check(r101.allowedBankCount() == 1, "r101 should enable exactly one bank");
    check(r101.decision(0x15) == EnemySoundPlanner.VANILLA
        && r101.decision(0x26) == EnemySoundPlanner.VANILLA,
        "forced r101 event banks must stay vanilla");

    EnemySoundPlanner.RoomPlan shared = planner.plan(0x111,
        ids(0x17, 0x2a), ids(0x2a, 0x1a, 0x1b), ids(0x2a), ids(-1, 23, 5));
    check(shared.decision(0x1a) == EnemySoundPlanner.ALLOW
        && shared.decision(0x1b) == EnemySoundPlanner.ALLOW,
        "all modules on an enabled castle bank must get sound");
    check(shared.allowedBankCount() == 1, "shared castle aliases must consume one bank slot");

    EnemySoundPlanner.RoomPlan r111 = planner.plan(0x111,
        ids(0x17, 0x2a), ids(0x2a, 0x1b, 0x36, 0x16), ids(0x2a), ids(-1, 5, 7, 1));
    check(r111.decision(0x1b) == EnemySoundPlanner.ALLOW, "r111 should allow first elite em1b");
    check(r111.decision(0x36) == EnemySoundPlanner.MUTE,
        "r111 second elite must be rejected by ARAM");
    check(r111.decision(0x16) == EnemySoundPlanner.MUTE,
        "r111 basic Ganado must remain below elites and muted");
    check(r111.allowedBankCount() == 1, "r111 should enable exactly one bank");

    EnemySoundPlanner.RoomPlan capped = planner.plan(0x100,
        ids(0x12), ids(0x12, 0x2c, 0x25, 0x23), ids(0x12), ids(-1, 13, 38, -1));
    check(capped.decision(0x2c) == EnemySoundPlanner.ALLOW,
        "cap fixture should allow its boss first");
    check(capped.decision(0x25) == EnemySoundPlanner.ALLOW,
        "cap fixture should allow its second ranked small bank");
    check(capped.decision(0x23) == EnemySoundPlanner.MUTE,
        "third small bank must still be muted by the two-bank cap");
    check(capped.allowedBankCount() == 2, "two-bank cap must be exact when two banks fit");

    if (failures == 0) System.out.println("OK: real-ISO enemy sound planner checks passed");
    if (failures != 0) System.exit(1);
  }
}
'''

INTEGRATION_RUNNER = r'''
package com.ast.re4decomp;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SoundIntegrationRunner {
  private static int failures = 0;
  private static void check(boolean ok, String message) {
    if (!ok) { System.out.println("FAIL: " + message); failures++; }
  }
  private static byte[] read(File root, String name) throws Exception {
    return Files.readAllBytes(new File(root, "randomizer/enemies/" + name).toPath());
  }

  public static void main(String[] args) throws Exception {
    File disc = new File(args[0]), off = new File(args[1]), on = new File(args[2]);
    int[] ratios = new int[16];
    Arrays.fill(ratios, 1);
    EnemyShuffle.PcSettings offCfg = EnemyShuffle.PcSettings.presetDefault();
    offCfg.enemySoundExperiment = false;
    EnemyShuffle.Result offResult = EnemyShuffle.dealRooms(off, disc, 42, -1, 0x1FFCF, ratios, offCfg);
    check(offResult.ok, "OFF deal refused: " + offResult.message);
    EnemyShuffle.PcSettings onCfg = EnemyShuffle.PcSettings.presetDefault();
    onCfg.enemySoundExperiment = true;
    check(onCfg.snapshot().enemySoundExperiment, "generation snapshot must retain the experiment");
    EnemyShuffle.Result onResult = EnemyShuffle.dealRooms(on, disc, 42, -1, 0x1FFCF, ratios, onCfg);
    check(onResult.ok, "ON deal refused: " + onResult.message);
    if (failures != 0) System.exit(1);

    for (int i = 0; i < 8; i++) {
      String name = String.format("etc/emleon%02d.esl", i);
      check(Arrays.equals(read(off, name), read(on, name)), name + " changed between OFF and ON");
    }
    check(Arrays.equals(read(off, "no-sound.txt"), read(on, "no-sound.txt")),
        "global mute fallback changed between OFF and ON");
    File offPlan = new File(off, "randomizer/enemies/sound-plan.txt");
    File onPlan = new File(on, "randomizer/enemies/sound-plan.txt");
    check(!offPlan.exists(), "OFF must not leave an experimental sound plan");
    check(onPlan.isFile(), "ON must write sound-plan.txt");
    if (!onPlan.isFile()) System.exit(1);
    List<String> lines = Files.readAllLines(onPlan.toPath(), StandardCharsets.UTF_8);
    check(lines.contains("version 1") && lines.contains("seed 42"), "plan version/seed missing");
    Map<String, Set<String>> allowed = new HashMap<>();
    Set<String> exactRows = new HashSet<>();
    for (String line : lines) {
      if (!line.startsWith("emleon") || !line.endsWith(" allow")) continue;
      String[] parts = line.split(" ");
      check(parts.length == 5, "bad allow row: " + line);
      if (parts.length != 5) continue;
      check(exactRows.add(line), "duplicate plan row: " + line);
      String roomKey = parts[0] + "/" + parts[1];
      Set<String> banks = allowed.get(roomKey);
      if (banks == null) { banks = new HashSet<>(); allowed.put(roomKey, banks); }
      banks.add(parts[2]);
    }
    for (Map.Entry<String, Set<String>> entry : allowed.entrySet()) {
      check(entry.getValue().size() <= 2,
          entry.getKey() + " exceeds two unique allowed banks in one story state");
    }
    String config = new String(Files.readAllBytes(
        new File(on, "randomizer/config.txt").toPath()), StandardCharsets.UTF_8);
    check(config.contains("enemy_sound_experiment=1"), "config must record the experiment");
    if (failures == 0) System.out.println("OK: OFF/ON generation and sound-plan checks passed");
    if (failures != 0) System.exit(1);
  }
}
'''


def sparse(out, disc, entry, chunks):
    out.parent.mkdir(parents=True, exist_ok=True)
    with out.open("wb") as f:
        for offset, data in chunks:
            f.seek(offset)
            f.write(data)
        f.truncate(entry["size"])


def extract_one(iso, root, with_lists):
    disc = Disc(iso)
    midi_offsets = []
    if with_lists:
        hed_entry = next(f for f in disc.files if f["path"].lower() == "bgm/bio4midi.hed")
        hed_data = disc.read(hed_entry["offset"], hed_entry["size"])
        midi_offsets = struct.unpack(">%dI" % (len(hed_data) // 4), hed_data)
    for f in disc.files:
        path = f["path"].lower()
        out = root / path
        if with_lists and path.startswith("etc/emleon") and path.endswith(".esl"):
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_bytes(disc.read(f["offset"], f["size"]))
        elif with_lists and path in {"bgm/bgmtbl.dat", "bgm/bio4midi.hed"}:
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_bytes(disc.read(f["offset"], f["size"]))
        elif (path.startswith("em/") and path.endswith(".drs")) or (
                path.startswith("st") and "/r" in path and path.endswith(".das")):
            outer = disc.read(f["offset"], 0x400)
            _, records = drs.read_records(outer)
            sound = next((r for r in records if r[0] == 4), None)
            chunks = [(0, outer)]
            if sound is not None:
                chunks.append((sound[3], disc.read(f["offset"] + sound[3], 0x400)))
            sparse(out, disc, f, chunks)
        elif with_lists and path == "bgm/bio4midi.dat":
            chunks = [(offset, disc.read(f["offset"] + offset, 0x400))
                      for offset in midi_offsets if offset and offset + 0x400 <= f["size"]]
            chunks.append((0, disc.read(f["offset"], 0x400)))
            sparse(out, disc, f, chunks)


def extract():
    primary = WORK / "disc1/files"
    extract_one(DISC, primary, True)
    extract_one(DISC2, WORK / "disc2/files", False)
    return primary


def compile_sources(classes):
    stub = WORK / "stub/android/util/Log.java"
    stub.parent.mkdir(parents=True)
    stub.write_text("""package android.util;
public final class Log {
  public static int i(String t, String m) { return 0; }
  public static int i(String t, String m, Throwable x) { return 0; }
  public static int e(String t, String m) { return 0; }
  public static int e(String t, String m, Throwable x) { return 0; }
  public static int w(String t, String m) { return 0; }
  public static int d(String t, String m) { return 0; }
}
""")
    names = ["EnemyShuffle.java", "EnemyRooms.java", "EnemySoundPlanner.java",
             "BriefcaseShuffle.java", "MerchantShuffle.java", "ItemShuffle.java",
             "DoorCatalog.java", "DoorShuffle.java", "DoorParity.java", "DoorAnchors.java", "DoorProof.java", "DoorState.java", "PcDoorRoute.java", "WeaponStatsShuffle.java"]
    sources = [APP / name for name in names]
    sources += [stub, WORK / "SoundPlanRunner.java", WORK / "SoundIntegrationRunner.java"]
    proc = subprocess.run(["javac", "-Xlint:all", "-d", str(classes)] + [str(f) for f in sources],
                          capture_output=True, text=True)
    print(proc.stdout.strip())
    print(proc.stderr.strip())
    return proc.returncode


def main():
    if WORK.exists():
        shutil.rmtree(WORK)
    WORK.mkdir(parents=True)
    disc = extract()
    (WORK / "SoundPlanRunner.java").write_text(RUNNER)
    (WORK / "SoundIntegrationRunner.java").write_text(INTEGRATION_RUNNER)
    classes = WORK / "classes"
    classes.mkdir()
    rc = compile_sources(classes)
    if rc:
        return rc
    run = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.SoundPlanRunner", str(disc)],
                         capture_output=True, text=True)
    print(run.stdout.strip())
    print(run.stderr.strip())
    if run.returncode:
        return run.returncode
    off, on = WORK / "off", WORK / "on"
    off.mkdir(); on.mkdir()
    run = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.SoundIntegrationRunner",
                          str(disc), str(off), str(on)], capture_output=True, text=True)
    print(run.stdout.strip())
    print(run.stderr.strip())
    if run.returncode:
        return run.returncode
    failures = 0
    for name, expected in BASELINE.items():
        actual = hashlib.sha256((off / "randomizer/enemies" / name).read_bytes()).hexdigest()
        if actual != expected:
            print("FAIL: OFF baseline changed for", name)
            failures += 1
    if not failures:
        print("OK: OFF output matches the pre-feature hashes")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
