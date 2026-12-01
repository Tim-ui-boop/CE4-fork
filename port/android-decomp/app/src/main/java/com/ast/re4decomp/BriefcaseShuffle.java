package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Starting Briefcase Loadout randomizer (True Randomizer Stage 2).
 *
 * <p>Generates a deterministic starting attache case size (0x7C..0x7F), starting pesetas,
 * primary + optional secondary firearm, matching ammo stacks, healing, and grenade. Every
 * generated loadout is 2D grid-packed against exact GameCube piece_info[] dimensions
 * (src/game/puzzle.cpp:34-94) so cItemMgr::PutInCase() can never overflow or crash.
 */
final class BriefcaseShuffle {
  static final class Options {
    boolean enabled = true;
    int caseMode = 0; // 0=Random (S/M/L/XL), 1=S, 2=M, 3=L, 4=XL
    boolean twoWeapons = true;
    int weaponChance = 3;           // PC startingWeaponsChanceTrackBar 0..5 (percent ramp)
    int ghRatio = 3;                // PC ghItemRatio 0..5 (0 = all healing, 5 = all grenades)
    boolean randomPesetas = true;
    boolean preventSameKind = true; // PC preventSameWeaponKindRollCheckBox
    boolean forceHandgun = false;   // PC forceHandgunCheckBox
    int kindMask = 0x3F;            // bits 0..5: Handgun, Shotgun, Rifle, TMP, Magnum, Mine
  }

  static final class WeaponSpec {
    final int id;
    final String name;
    final int w, h;
    final int ammoId;
    final int ammoCount;
    final int kind; // 0=Handgun, 1=Shotgun, 2=Rifle, 3=TMP, 4=Magnum, 5=Special
    WeaponSpec(int id, String name, int w, int h, int ammoId, int ammoCount, int kind) {
      this.id = id; this.name = name; this.w = w; this.h = h;
      this.ammoId = ammoId; this.ammoCount = ammoCount; this.kind = kind;
    }
  }

  static final class Entry {
    final int id;
    final int num;
    final String name;
    final int w, h;
    Entry(int id, int num, String name, int w, int h) {
      this.id = id; this.num = num; this.name = name; this.w = w; this.h = h;
    }
  }

  static final class Deal {
    int caseId = 0x7C;
    int weaponChancePct = 45;
    boolean secondGun;
    String fillName = "-";
    int peseta = 10000;
    int ammo0 = -1;
    int ammo1 = -1;
    final List<Entry> items = new ArrayList<>();
  }

  // Exact piece_info[] dimensions from src/game/puzzle.cpp:34-94.
  static final WeaponSpec[] WEAPONS = {
    new WeaponSpec(0x23, "Handgun",           3, 2, 0x04, 30, 0),
    new WeaponSpec(0x21, "Punisher",          3, 2, 0x04, 30, 0),
    new WeaponSpec(0x25, "Red9",              4, 2, 0x04, 30, 0),
    new WeaponSpec(0x27, "Blacktail",         3, 2, 0x04, 30, 0),
    new WeaponSpec(0x03, "Matilda",           3, 2, 0x04, 40, 0),
    new WeaponSpec(0x2C, "Shotgun",           8, 2, 0x18, 15, 1),
    new WeaponSpec(0x94, "Riot Gun",          8, 2, 0x18, 15, 1),
    new WeaponSpec(0x2D, "Striker",           5, 2, 0x18, 15, 1),
    new WeaponSpec(0x2E, "Rifle",             9, 1, 0x07, 10, 2),
    new WeaponSpec(0x2F, "Semi-Auto Rifle",   7, 2, 0x07, 10, 2),
    new WeaponSpec(0x30, "TMP",               3, 2, 0x20, 100, 3),
    new WeaponSpec(0x29, "Broken Butterfly",  4, 2, 0x00, 10, 4),
    new WeaponSpec(0x2A, "Killer7",           4, 2, 0x00, 10, 4),
    new WeaponSpec(0x36, "Mine Thrower",      5, 2, 0x46, 5, 5),
  };

  private static final int[][] CASE_DIMS = {
    {10, 6}, // 0x7C S
    {11, 7}, // 0x7D M
    {12, 8}, // 0x7E L
    {15, 8}, // 0x7F XL
  };

  private static final String[] CASE_NAMES = {"S (10x6)", "M (11x7)", "L (12x8)", "XL (15x8)"};

  /** PC startingWeaponsChanceTrackBar 0..5 as a percentage chance of a second starter gun. */
  private static final int[] CHANCE_PCT = {0, 15, 30, 45, 60, 75};

  private static long mix(long x) {
    x ^= x >>> 33;
    x *= 0xFF51AFD7ED558CCDL;
    x ^= x >>> 33;
    x *= 0xC4CEB9FE1A85EC53L;
    x ^= x >>> 33;
    return x;
  }

  private static int pick(long seed, int salt, int bound) {
    return (int) Math.floorMod(mix(seed * 0x9E3779B1L + salt * 0x85EBCA6BL), bound);
  }

  /** Verifies that all entries pack cleanly into the chosen attache case grid (both orientations). */
  static boolean fitsInCase(int caseId, List<Entry> entries) {
    int idx = caseId - 0x7C;
    if (idx < 0 || idx >= CASE_DIMS.length) return false;
    int cw = CASE_DIMS[idx][0], ch = CASE_DIMS[idx][1];
    boolean[][] grid = new boolean[ch][cw];
    // Pack largest area first for deterministic greedy fit.
    List<Entry> sorted = new ArrayList<>(entries);
    sorted.sort((a, b) -> Integer.compare(b.w * b.h, a.w * a.h));
    for (Entry e : sorted) {
      if (!placeOne(grid, cw, ch, e.w, e.h) && !placeOne(grid, cw, ch, e.h, e.w)) {
        return false;
      }
    }
    return true;
  }

  private static boolean placeOne(boolean[][] grid, int cw, int ch, int w, int h) {
    for (int y = 0; y <= ch - h; y++) {
      for (int x = 0; x <= cw - w; x++) {
        boolean free = true;
        for (int dy = 0; dy < h && free; dy++) {
          for (int dx = 0; dx < w; dx++) {
            if (grid[y + dy][x + dx]) { free = false; break; }
          }
        }
        if (free) {
          for (int dy = 0; dy < h; dy++) {
            for (int dx = 0; dx < w; dx++) grid[y + dy][x + dx] = true;
          }
          return true;
        }
      }
    }
    return false;
  }

  static Deal generate(long seed, Options opts) {
    Options o = opts != null ? opts : new Options();
    Deal d = new Deal();
    if (o.caseMode >= 1 && o.caseMode <= 4) {
      d.caseId = 0x7C + (o.caseMode - 1);
    } else {
      d.caseId = 0x7C + pick(seed, 101, 4);
    }
    d.peseta = o.randomPesetas ? (2 + pick(seed, 102, 19)) * 1000 : 10000;

    // Filter weapons by user's selected weapon-kind pool (falls back to all if mask is 0).
    List<WeaponSpec> allowed = new ArrayList<>();
    for (WeaponSpec w : WEAPONS) {
      if ((o.kindMask & (1 << w.kind)) != 0) allowed.add(w);
    }
    if (allowed.isEmpty()) {
      for (WeaponSpec w : WEAPONS) allowed.add(w);
    }

    // Primary weapon + matching ammo (guaranteed fit). Optional PC forceHandgunCheckBox.
    WeaponSpec w1;
    if (o.forceHandgun) {
      List<WeaponSpec> hgs = new ArrayList<>();
      for (WeaponSpec w : allowed) if (w.kind == 0) hgs.add(w);
      if (hgs.isEmpty()) for (int i = 0; i < 5; i++) hgs.add(WEAPONS[i]);
      w1 = hgs.get(pick(seed, 103, hgs.size()));
    } else {
      w1 = allowed.get(pick(seed, 103, allowed.size()));
    }
    d.ammo0 = w1.ammoId;
    d.ammo1 = -1;
    d.items.add(new Entry(w1.id, 1, w1.name, w1.w, w1.h));
    d.items.add(new Entry(w1.ammoId, w1.ammoCount, w1.name + " ammo", 2, 1));

    // Optional secondary weapon. PC startingWeaponsChanceTrackBar is a chance, not a plain
    // toggle, so the second slot rolls against a 0/15/30/45/60/75% ramp (index 0..5).
    int chancePct = CHANCE_PCT[Math.max(0, Math.min(CHANCE_PCT.length - 1, o.weaponChance))];
    d.weaponChancePct = chancePct;
    boolean rollSecond = o.twoWeapons && chancePct > 0
        && pick(seed, 107, 100) < chancePct;
    if (rollSecond) {
      List<WeaponSpec> pool2 = new ArrayList<>();
      for (WeaponSpec w : allowed) {
        if (w.id == w1.id) continue;
        if (o.preventSameKind && w.kind == w1.kind) continue;
        pool2.add(w);
      }
      if (!pool2.isEmpty()) {
        WeaponSpec w2 = pool2.get(pick(seed, 104, pool2.size()));
        List<Entry> trial = new ArrayList<>(d.items);
        trial.add(new Entry(w2.id, 1, w2.name, w2.w, w2.h));
        trial.add(new Entry(w2.ammoId, w2.ammoCount, w2.name + " ammo", 2, 1));
        if (fitsInCase(d.caseId, trial)) {
          d.items.clear();
          d.items.addAll(trial);
          d.ammo1 = w2.ammoId;
          d.secondGun = true;
        }
      }
    }

    // PC ghItemRatio: when no second weapon rolled, the spare slot is filled from a
    // grenade-vs-healing ramp instead of always giving both.
    if (!d.secondGun) {
      boolean wantNade = pick(seed, 108, 100) < o.ghRatio * 20;
      Entry fill = wantNade
          ? new Entry(0x01, 1, "Hand Grenade", 1, 2)
          : new Entry(0x06, 1, "Green Herb", 1, 2);
      d.fillName = fill.name;
      tryAdd(d, fill);
    }

    // Healing item (First Aid Spray 0x05 or Green Herb 0x06, both 1x2).
    Entry heal = pick(seed, 105, 2) == 0
        ? new Entry(0x05, 1, "First Aid Spray", 1, 2)
        : new Entry(0x06, 1, "Green Herb", 1, 2);
    tryAdd(d, heal);

    // One grenade (Frag 0x01, Incendiary 0x02, or Flash 0x0E — all 1x2).
    int gPick = pick(seed, 106, 3);
    Entry nade = gPick == 0 ? new Entry(0x01, 1, "Hand Grenade", 1, 2)
        : (gPick == 1 ? new Entry(0x02, 1, "Incendiary Grenade", 1, 2)
            : new Entry(0x0E, 1, "Flash Grenade", 1, 2));
    tryAdd(d, nade);

    // Bonus ammo stack for primary if room remains.
    tryAdd(d, new Entry(w1.ammoId, w1.ammoCount, w1.name + " ammo", 2, 1));
    // Emit largest items first so C++ PutInCase(..., caseSize) packs in the exact order fitsInCase verified.
    d.items.sort((a, b) -> Integer.compare(b.w * b.h, a.w * a.h));
    return d;
  }

  private static void tryAdd(Deal d, Entry e) {
    if (d.items.size() >= 16) return;
    List<Entry> trial = new ArrayList<>(d.items);
    trial.add(e);
    if (fitsInCase(d.caseId, trial)) {
      d.items.add(e);
    }
  }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("briefcase=1\n");
    c.append("briefcase_case=").append(d.caseId).append('\n');
    c.append("briefcase_peseta=").append(d.peseta).append('\n');
    if (d.ammo0 >= 0) c.append("briefcase_ammo_0=").append(d.ammo0).append('\n');
    if (d.ammo1 >= 0) c.append("briefcase_ammo_1=").append(d.ammo1).append('\n');
    c.append("briefcase_item_count=").append(d.items.size()).append('\n');
    for (int i = 0; i < d.items.size() && i < 16; i++) {
      Entry e = d.items.get(i);
      c.append("briefcase_item_").append(i).append('=').append(e.id).append('\n');
      c.append("briefcase_num_").append(i).append('=').append(e.num).append('\n');
    }
  }

  static void appendSeedLog(StringBuilder sl, Deal d) {
    int ci = Math.max(0, Math.min(CASE_NAMES.length - 1, d.caseId - 0x7C));
    sl.append("=== Starting Briefcase Loadout ===\n");
    sl.append("Case: ").append(CASE_NAMES[ci]).append(" | Starting Pesetas: ").append(d.peseta).append('\n');
    sl.append("Second Gun Chance: ").append(d.weaponChancePct).append("% -> ")
        .append(d.secondGun ? "rolled" : "not rolled, spare slot: " + d.fillName).append('\n');
    for (Entry e : d.items) {
      sl.append(String.format(Locale.ROOT, "  - %s (0x%02X) x%d\n", e.name, e.id, e.num));
    }
    sl.append('\n');
  }
}
