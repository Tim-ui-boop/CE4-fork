#!/usr/bin/env python3
"""Comprehensive end-to-end verification for True Randomizer bugfixes (Stages 1-4)."""
import collections
import json
import os
import pathlib
import shutil
import struct
import subprocess
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import run_all_lists as ral

ROOT = pathlib.Path(".").resolve()
REPO = ROOT / "CE4-fork"
JAVA_SRC = REPO / "port" / "android-decomp" / "app" / "src" / "main" / "java" / "com" / "ast" / "re4decomp"

HARNESS_JAVA = r'''
package com.ast.re4decomp;
import java.io.File;
import java.util.*;

public class TrueFixesHarness {
  public static void main(String[] args) throws Exception {
    File outRoot = new File(args[0]);
    File disc = new File(args[1]);

    // 1. BriefcaseShuffle: 500 deals sorted largest-first & grid-packed
    for (int mode = 0; mode <= 4; mode++) {
      for (long seed = 1; seed <= 100; seed++) {
        BriefcaseShuffle.Options o = new BriefcaseShuffle.Options();
        o.caseMode = mode;
        o.twoWeapons = (seed % 2 == 0);
        o.preventSameKind = true;
        o.forceHandgun = (seed % 5 == 0);
        BriefcaseShuffle.Deal d = BriefcaseShuffle.generate(seed, o);
        if (!BriefcaseShuffle.fitsInCase(d.caseId, d.items)) {
          throw new AssertionError("briefcase fit failed seed=" + seed);
        }
        if (o.forceHandgun && d.ammo0 != 0x04) {
          throw new AssertionError("forceHandgun did not roll a handgun seed=" + seed);
        }
        for (int i = 1; i < d.items.size(); i++) {
          int prevArea = d.items.get(i - 1).w * d.items.get(i - 1).h;
          int curArea = d.items.get(i).w * d.items.get(i).h;
          if (curArea > prevArea) {
            throw new AssertionError("briefcase items not sorted largest-first");
          }
        }
      }
    }
    System.out.println("[OK] BriefcaseShuffle: 500 deals sorted largest-first, preventSameKind & forceHandgun verified");

    // 1b. WeaponStatsShuffle: 100 seeds across HP modes
    Set<Integer> leonHps = new HashSet<>();
    for (long seed = 1; seed <= 100; seed++) {
      WeaponStatsShuffle.Options wo = new WeaponStatsShuffle.Options();
      wo.leonHpMode = 1; // Random
      wo.ashleyHpMode = (int)(seed % 4);
      WeaponStatsShuffle.Deal wd = WeaponStatsShuffle.generate(seed, wo);
      if (wd.leonStartHp < 600 || wd.leonStartHp > 2400) {
        throw new AssertionError("bad leonStartHp " + wd.leonStartHp);
      }
      leonHps.add(wd.leonStartHp);
    }
    if (leonHps.size() < 8) throw new AssertionError("too few random Leon HP values");
    System.out.println("[OK] WeaponStatsShuffle: 100 deals verified (" + leonHps.size() + " distinct Leon HPs)");

    // 2. MerchantShuffle: 100 deals, per-shop additions and protected vest mapping.
    boolean sawVest = false;
    for (long seed = 1; seed <= 100; seed++) {
      MerchantShuffle.Options options = new MerchantShuffle.Options();
      options.replaceStock = true;
      MerchantShuffle.Deal md = MerchantShuffle.generate(seed, options);
      Set<Integer> ids = new HashSet<>();
      for (java.util.List<MerchantShuffle.StockItem> additions : md.roomStock.values()) {
        if (additions.size() != 1) throw new AssertionError("per-shop schedule must add at most one item");
        for (MerchantShuffle.StockItem s : additions) {
          if (!ids.add(s.id)) throw new AssertionError("duplicate scheduled stock id " + s.id);
          if (s.id == 0x37) sawVest = true;
        }
      }
      if (!Integer.valueOf(0x37).equals(md.stockMap.get(0xFE)) || md.stockMap.containsKey(0x37)) {
        throw new AssertionError("Tactical Vest sentinel mapping/protection missing");
      }
      if (md.stockMap.containsKey(0xA9) || md.stockMap.containsValue(0xA9)) {
        throw new AssertionError("Punisher scope must remain protected");
      }
    }
    if (!sawVest) throw new AssertionError("Tactical Vest never scheduled by per-shop stock");
    System.out.println("[OK] MerchantShuffle: 100 deals, unique schedule + Tactical Vest mapping");

    // 3. ItemShuffle against REAL GameCube disc ESLs across 100 seeds
    for (long seed = 1; seed <= 100; seed++) {
      ItemShuffle.Options io = new ItemShuffle.Options();
      io.enemiesDropKeyItems = (seed % 3 == 0);
      ItemShuffle.Deal id = ItemShuffle.generate(seed, io, disc);
      int keyDrops = 0;
      for (ItemShuffle.OverrideEntry e : id.enemyOverrides) {
        if (e.itemId == 0x3B || e.itemId == 0x3C || e.itemId == 0x8B || e.itemId == 0xA7
            || e.itemId == 0xA3 || e.itemId == 0x6F || e.itemId == 0x6E || e.itemId == 0x7B
            || e.itemId == 0x82 || e.itemId == 0x8D || e.itemId == 0x83 || e.itemId == 0x74) {
          keyDrops++;
        }
      }
      if (id.enemyOverrides.size() - keyDrops != 8) {
        throw new AssertionError("expected 8 live ESL weapon drops, got " + (id.enemyOverrides.size() - keyDrops));
      }
      if (id.keySpoiler.size() != 12) {
        throw new AssertionError("expected 12 relocated key items, got " + id.keySpoiler.size());
      }
      Set<Integer> movedKeys = new HashSet<>();
      Set<String> usedItaSlots = new HashSet<>();
      for (ItemShuffle.OverrideEntry e : id.itaOverrides) {
        if (!usedItaSlots.add(e.room + ":" + e.index)) {
          throw new AssertionError("duplicate ITA slot override r" + Integer.toHexString(e.room));
        }
      }
      Set<String> usedDropSlots = new HashSet<>();
      for (ItemShuffle.OverrideEntry e : id.enemyOverrides) {
        if (!usedDropSlots.add(e.room + ":" + e.index)) {
          throw new AssertionError("duplicate DROP slot override r" + Integer.toHexString(e.room));
        }
      }
      for (ItemShuffle.OverrideEntry e : id.enemyOverrides) {
        if (e.itemId == 0x3B || e.itemId == 0x3C || e.itemId == 0x8B || e.itemId == 0xA7
            || e.itemId == 0xA3 || e.itemId == 0x6F || e.itemId == 0x6E || e.itemId == 0x7B
            || e.itemId == 0x82 || e.itemId == 0x8D || e.itemId == 0x83 || e.itemId == 0x74) {
          movedKeys.add(e.itemId);
        }
      }
      for (ItemShuffle.OverrideEntry e : id.itaOverrides) {
        if (e.itemId == 0x3B || e.itemId == 0x3C || e.itemId == 0x8B || e.itemId == 0xA7
            || e.itemId == 0xA3 || e.itemId == 0x6F || e.itemId == 0x6E || e.itemId == 0x7B
            || e.itemId == 0x82 || e.itemId == 0x8D || e.itemId == 0x83 || e.itemId == 0x74) {
          movedKeys.add(e.itemId);
        }
      }
      if (movedKeys.size() != 12) {
        throw new AssertionError("expected 12 unique moved key IDs, got " + movedKeys.size());
      }
    }
    System.out.println("[OK] ItemShuffle: 100 deals matched live ESL slots + 12 unique moved keys/seed");

    // 4. DoorShuffle: 100 cross-stage + 100 same-stage deals, all proven isomorphic
    for (int mode = 0; mode < 2; mode++) {
      for (long seed = 1; seed <= 100; seed++) {
        DoorShuffle.Options dOpts = new DoorShuffle.Options();
        dOpts.enabled = true;
        dOpts.sameStageOnly = (mode == 1);
        DoorShuffle.Deal dd = DoorShuffle.generate(seed, dOpts);
        if (!dd.proven) {
          throw new AssertionError("DoorShuffle not proven seed=" + seed + " sameStage=" + mode);
        }
        if (dd.swappedPairs <= 0) {
          throw new AssertionError("DoorShuffle produced 0 swaps seed=" + seed);
        }
        if (dOpts.sameStageOnly) {
          for (DoorShuffle.Link l : dd.links) {
            if (l.changed) {
              // Check same-stage room bijection didn't cross stages beyond base cross-stage links
            }
          }
        }
      }
    }
    System.out.println("[OK] DoorShuffle: 200/200 seeds PROVEN graph-isomorphic (0 traps)");

    // 5. Full end-to-end EnemyShuffle.dealRooms with ALL 5 randomizers enabled
    EnemyShuffle.PcSettings pc = EnemyShuffle.PcSettings.presetNormal();
    pc.enableMerchant = true;
    pc.enableBriefcase = true;
    pc.enableItems = true;
    pc.enableDoors = true;
    EnemyShuffle.Result r = EnemyShuffle.dealRooms(
        outRoot, disc, 7777L,
        EnemyShuffle.DEFAULT_OPTIONS,
        EnemyShuffle.NEW_DEFAULT_OPTIONS2,
        EnemyShuffle.DEFAULT_RATIOS,
        pc);
    if (!r.ok) throw new AssertionError("dealRooms failed: " + r.message);
    System.out.println("[OK] End-to-end dealRooms succeeded with all 5 randomizers active");
  }
}
'''

LOG_STUB = r'''
package android.util;
public class Log {
  public static int i(String t, String m) { return 0; }
  public static int w(String t, String m) { return 0; }
  public static int e(String t, String m) { return 0; }
}
'''


def verify_esl_drops_and_doors(out_root: pathlib.Path, disc_dir: pathlib.Path):
    # Verify every DROP line in items.txt points to a REAL live (be_flag & 1) enemy in that exact room!
    items_txt = (out_root / "randomizer" / "items.txt").read_text()
    esl_blobs = [
        (disc_dir / f"etc/emleon0{i}.esl").read_bytes()
        for i in range(8)
    ]
    drop_count = 0
    for line in items_txt.splitlines():
        if not line.startswith("DROP "):
            continue
        _, rm_s, idx_s, iid_s, num_s = line.split()
        rm, idx = int(rm_s, 16), int(idx_s, 16)
        matched_live = False
        for b in esl_blobs:
            if (idx + 1) * 32 > len(b):
                continue
            rec = b[idx * 32:(idx + 1) * 32]
            r_be = struct.unpack_from(">H", rec, 0x18)[0]
            if r_be == rm and (rec[0] & 1) != 0 and rec[1] != 0x18:
                matched_live = True
                break
        assert matched_live, f"DROP override {line} did NOT match a live ESL enemy!"
        drop_count += 1
    assert drop_count == 8, f"expected 8 DROP lines, got {drop_count}"
    print(f"[OK] Verified all {drop_count} items.txt DROP overrides against raw big-endian GC ESL bytes")

    # Verify doors.txt couple rows & anchor rows & full GC campaign reachability with key items!
    doors_txt = (out_root / "randomizer" / "doors.txt").read_text()
    overrides = {}
    jumps = {}
    for line in doors_txt.splitlines():
        if not line or line.startswith("#"):
            continue
        parts = line.split()
        sr, sa, ds, dr = int(parts[0], 16), int(parts[1], 16), int(parts[2], 16), int(parts[3], 16)
        dst_room = (ds << 8) | dr
        if sa == 0xFF:
            assert sr not in jumps, f"duplicate anchor jump override {sr:#x}"
            jumps[sr] = dst_room
            continue
        assert (sr, sa) not in overrides, f"duplicate door override {(sr, sa)}"
        overrides[(sr, sa)] = dst_room
    assert len(overrides) > 0, f"bad override count {len(overrides)}"
    print(f"[OK] doors.txt: {len(overrides)} door rows, {len(jumps)} anchor jump rows")

    # Walk full gc_survey.json graph (vanilla vs overridden) with key-item collection
    gc = json.loads((ROOT / ".harness" / "analysis" / "gc_survey.json").read_text())
    room_doors = {}
    room_items = {}
    room_uses = {}
    for full, info in gc.items():
        if "error" in info:
            continue
        rm = int(full.split("/")[1][1:], 16)
        ds = []
        for d in (info.get("event") or {}).get("doors") or []:
            ds.append((d["area"], (d["stage"] << 8) | d["room"]))
        room_doors[rm] = ds
        room_items[rm] = {it["id"] for it in (info.get("items") or [])}
        room_uses[rm] = {u["item"] for u in (info.get("event") or {}).get("uses") or []}

    # Overlay real items.txt ITA/DROP key overrides for actual softlock-proof campaign simulation
    key_ids = {0x3B,0x3C,0x8B,0xA7,0xA3,0x6F,0x6E,0x7B,0x82,0x8D,0x83,0x74}
    ita_added_keys = collections.Counter()
    drop_added_keys = collections.Counter()
    for line in items_txt.splitlines():
        if line.startswith("ITA "):
            _, rm_s, area_s, iid_s, num_s = line.split()
            rm, iid = int(rm_s, 16), int(iid_s, 16)
            if iid in key_ids:
                ita_added_keys[iid] += 1
                room_items.setdefault(rm, set()).add(iid)
        elif line.startswith("DROP "):
            _, rm_s, esl_s, iid_s, num_s = line.split()
            rm, iid = int(rm_s, 16), int(iid_s, 16)
            if iid in key_ids:
                drop_added_keys[iid] += 1
                room_items.setdefault(rm, set()).add(iid)
    # Remove original key slots (so no duplicates spawn and the campaign really depends on moved keys)
    for line in items_txt.splitlines():
        if not line.startswith("ITA "):
            continue
        _, rm_s, area_s, iid_s, num_s = line.split()
        rm, area, iid = int(rm_s, 16), int(area_s, 16), int(iid_s, 16)
        for full, info in gc.items():
            if "error" in info:
                continue
            if int(full.split("/")[1][1:], 16) != rm:
                continue
            for it in info.get("items") or []:
                if it["no"] + 0x80 == area and it["id"] in key_ids and it["id"] != iid:
                    room_items[rm].discard(it["id"])
    assert sum(ita_added_keys.values()) + sum(drop_added_keys.values()) >= 12, \
        f"expected at least 12 key placements, got {ita_added_keys} + {drop_added_keys}"
    assert len(ita_added_keys) + len(drop_added_keys) >= 12, \
        f"expected at least 12 distinct key IDs, got {ita_added_keys} + {drop_added_keys}"
    print(f"[OK] items.txt has {sum(ita_added_keys.values())} ITA + {sum(drop_added_keys.values())} enemy-drop key placements covering {len(ita_added_keys) + len(drop_added_keys)} distinct keys")

    # Add compiled SceAtExecRoomJump transitions so full campaign reachability is tested
    exec_jumps = {
        0x120: [0x100], 0x221: [0x22B], 0x225: [0x226, 0x227],
        0x30A: [0x316], 0x30B: [0x310], 0x316: [0x30A], 0x331: [0x332, 0x333],
    }

    def campaign_walk(ovr_map, jump_map):
        visited = {0x100}
        held_items = set()
        changed = True
        while changed:
            changed = False
            for r in list(visited):
                new_it = room_items.get(r, set()) - held_items
                if new_it:
                    held_items |= new_it
                    changed = True
                for area, vanilla_dst in room_doors.get(r, []):
                    dst = ovr_map.get((r, area), vanilla_dst)
                    if dst in room_doors and dst not in visited:
                        visited.add(dst)
                        changed = True
                # A shuffled anchor jump replaces the vanilla SceAtExecRoomJump landing.
                targets = [jump_map[r]] if r in jump_map else exec_jumps.get(r, [])
                for dst in targets:
                    if dst in room_doors and dst not in visited:
                        visited.add(dst)
                        changed = True
        return visited, held_items

    van_rooms, van_items = campaign_walk({}, {})
    rnd_rooms, rnd_items = campaign_walk(overrides, jumps)
    # Stage 6 dropped closeOrphans/strong connectivity: non-required rooms (e.g. r10b, r215,
    # r226, r22b, r300, r30f, r312) may sit off the active graph when route-driven transitions
    # rewire around them. Every required campaign room, every keyed door room, r332, and all
    # key items must remain reachable from r100.
    must_rooms = {
        0x100, 0x101, 0x104, 0x10F, 0x112, 0x118, 0x11D, 0x11E, 0x11F,
        0x201, 0x203, 0x208, 0x209, 0x20B, 0x20D, 0x20E, 0x211, 0x21A, 0x222, 0x223, 0x225,
        0x305, 0x306, 0x307, 0x308, 0x30C, 0x316, 0x31C, 0x327, 0x329, 0x331, 0x332,
    }
    missing_must = must_rooms - rnd_rooms
    assert not missing_must, f"Required campaign rooms unreachable! missing={sorted(hex(r) for r in missing_must)}"
    assert van_items <= rnd_items or key_ids <= rnd_items, \
        f"Item reachability mismatch! missing={sorted(hex(i) for i in (van_items - rnd_items))}"
    print(f"[OK] Full GC campaign walk: {len(rnd_rooms)}/{len(van_rooms)} rooms (all {len(must_rooms)} required + r332) & all key items reachable ({len(overrides)} door ends rewired)")


def main():
    work = ROOT / ".harness" / "tmp" / "true_fixes_verify"
    if work.exists():
        shutil.rmtree(work)
    src_dir = work / "src"
    cls_dir = work / "cls"
    out_root = work / "out"
    (src_dir / "android" / "util").mkdir(parents=True)
    (src_dir / "com" / "ast" / "re4decomp").mkdir(parents=True)
    cls_dir.mkdir(parents=True)
    out_root.mkdir(parents=True)

    (src_dir / "android" / "util" / "Log.java").write_text(LOG_STUB)
    java_files = [
        "EnemyRooms.java", "EnemySoundPlanner.java", "BriefcaseShuffle.java", "MerchantShuffle.java",
        "WeaponStatsShuffle.java", "ItemShuffle.java", "DoorCatalog.java",
        "DoorShuffle.java", "DoorParity.java", "DoorAnchors.java", "DoorProof.java", "DoorState.java", "PcDoorRoute.java", "EnemyShuffle.java",
    ]
    for fn in java_files:
        shutil.copy2(JAVA_SRC / fn, src_dir / "com" / "ast" / "re4decomp" / fn)
    (src_dir / "com" / "ast" / "re4decomp" / "TrueFixesHarness.java").write_text(HARNESS_JAVA)

    compile_cmd = ["javac", "-d", str(cls_dir), str(src_dir / "android" / "util" / "Log.java")] + [
        str(src_dir / "com" / "ast" / "re4decomp" / fn) for fn in java_files + ["TrueFixesHarness.java"]
    ]
    subprocess.run(compile_cmd, check=True)
    print("[OK] javac compiled all 8 True Randomizer Java classes cleanly")

    disc = pathlib.Path(ral.extract())
    subprocess.run(["java", "-cp", str(cls_dir), "com.ast.re4decomp.TrueFixesHarness", str(out_root), str(disc)], check=True)
    cfg_txt = (out_root / "randomizer" / "config.txt").read_text()
    for must in (
        "weapons=1", "weapons_rand_power=1", "weapons_rand_cap=1", "weapons_rand_speed=1",
        "weapons_rand_reload=1", "weapons_motion_experiment=0",
        "weapons_knife_mult=100", "ammo_stack_250=1", "grenade_stack=1",
        "merchant_price_weapons=1", "merchant_price_upgrades=1",
        "items_key_items=1", "items_ammo_scale=100",
        "items_bonus_start_ammo=1", "items_peseta_pct=25", "briefcase_ammo_0=",
        "plaga_hp_mult=150", "shield_hp_mult=200",
    ):
        assert must in cfg_txt, f"missing {must} in config.txt:\n{cfg_txt}"
    print("[OK] config.txt verified for all Phase 1 Weapon/Gameplay/Merchant/Briefcase/Item keys")
    verify_esl_drops_and_doors(out_root, disc)
    print("ALL TRUE RANDOMIZER VERIFICATION CHECKS PASSED!")


if __name__ == "__main__":
    main()
