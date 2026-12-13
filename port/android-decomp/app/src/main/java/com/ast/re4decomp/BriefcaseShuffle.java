package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.Set;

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
    int kindMask = 0x3F;            // legacy six-class preference, migrated to weaponMask
    int weaponMask = (1 << 15) - 1; // PC default: 17 choices, Rocket and Chicago excluded
    boolean eggSurprise = false;    // thrown white eggs hatch (patch 0291); deal always adds 10 white eggs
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
    String error;
    int directCount;
    int primaryId = 0x23;
    int peseta = 10000;
    int ammo0 = -1;
    int ammo1 = -1;
    int eggCount = 0;
    final List<Entry> items = new ArrayList<>();
  }

  // PC checkbox order; dimensions come from the GameCube piece_info table.
  static final WeaponSpec[] WEAPONS = {
    new WeaponSpec(0x23, "Handgun",           3, 2, 0x04, 30, 0),
    new WeaponSpec(0x03, "Matilda",           3, 2, 0x04, 40, 0), // handgun family
    new WeaponSpec(0x2C, "Shotgun",           8, 2, 0x18, 15, 1),
    new WeaponSpec(0x2D, "Striker",           5, 2, 0x18, 15, 1),
    new WeaponSpec(0x25, "Red9",              4, 2, 0x04, 30, 0),
    new WeaponSpec(0x2E, "Rifle",             9, 1, 0x07, 10, 2),
    new WeaponSpec(0x27, "Blacktail",         3, 2, 0x04, 30, 0),
    new WeaponSpec(0x21, "Punisher",          3, 2, 0x04, 30, 0),
    // Matilda is classified above as a handgun through its kind value.
    new WeaponSpec(0x94, "Riot Gun",          8, 2, 0x18, 15, 1),
    new WeaponSpec(0x2A, "Killer7",           4, 2, 0x00, 10, 4),
    new WeaponSpec(0x30, "TMP",               3, 2, 0x20, 100, 3),
    new WeaponSpec(0x29, "Broken Butterfly",  4, 2, 0x00, 10, 4),
    new WeaponSpec(0x36, "Mine Thrower",      5, 2, 0x46, 5, 5),
    new WeaponSpec(0x2F, "Semi-Auto Rifle",   7, 2, 0x07, 10, 2),
    new WeaponSpec(0x35, "Rocket Launcher",   8, 2, -1, 0, 6),
    new WeaponSpec(0x37, "Handcannon",        4, 2, 0x1A, 10, 4),
    new WeaponSpec(0x34, "Chicago Typewriter",7, 3, 0x6A, 100, 3),
  };

  static String validate(Options o) {
    if (o == null) return null;
    List<WeaponSpec> selected = selectedWeapons(o);
    if (selected.isEmpty()) return "Select at least one starting weapon.";
    if (o.forceHandgun) {
      boolean handgun = false;
      for (WeaponSpec w : selected) if (w.kind == 0) handgun = true;
      if (!handgun) return "Guarantee Handgun needs at least one selected handgun.";
    }
    if (o.caseMode >= 1 && o.caseMode <= 4 && selected.size() <= 2) {
      List<Entry> mandatory = new ArrayList<>();
      for (WeaponSpec w : selected) addWeapon(mandatory, w);
      if (!fitsInCase(0x7C + o.caseMode - 1, mandatory)) {
        return "The selected weapons and matching ammo do not fit this fixed case. Choose a larger or random case.";
      }
    }
    if (selected.size() > 2 && o.twoWeapons && o.preventSameKind) {
      Set<Integer> kinds = new LinkedHashSet<>();
      for (WeaponSpec w : selected) kinds.add(w.kind);
      if (kinds.size() < 2) return "Prevent Same Kind needs weapons from at least two kinds in the random pool.";
    }
    return null;
  }

  private static List<WeaponSpec> selectedWeapons(Options o) {
    List<WeaponSpec> selected = new ArrayList<>();
    for (int i = 0; i < WEAPONS.length; i++) {
      if ((o.weaponMask & (1 << i)) != 0) selected.add(WEAPONS[i]);
    }
    return selected;
  }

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
    d.error = validate(o);
    if (d.error != null) return d;
    List<WeaponSpec> allowed = selectedWeapons(o);
    d.directCount = Math.min(2, allowed.size());
    List<WeaponSpec> handguns = new ArrayList<>();
    for (WeaponSpec w : allowed) if (w.kind == 0) handguns.add(w);
    int chancePct = CHANCE_PCT[Math.max(0, Math.min(CHANCE_PCT.length - 1, o.weaponChance))];
    d.weaponChancePct = chancePct;

    List<WeaponSpec> fixed = null;
    if (o.caseMode >= 1 && o.caseMode <= 4) {
      d.caseId = 0x7C + o.caseMode - 1;
      fixed = chooseWeapons(seed, o, allowed, handguns, chancePct);
      d.secondGun = fixed.size() == 2;
      for (WeaponSpec w : fixed) addWeapon(d.items, w);
      if (!fitsInCase(d.caseId, d.items)) {
        d.error = "The selected weapons and matching ammo do not fit this case. Choose a larger or random case.";
        return d;
      }
    } else {
      for (int attempt = 0; attempt < 16 && fixed == null; attempt++) {
        d.caseId = 0x7C + pick(seed, 101 + attempt * 19, 4);
        List<WeaponSpec> chosen = chooseWeapons(seed + attempt * 997L, o, allowed, handguns, chancePct);
        List<Entry> mandatory = new ArrayList<>();
        for (WeaponSpec w : chosen) addWeapon(mandatory, w);
        if (fitsInCase(d.caseId, mandatory)) {
          fixed = chosen;
          d.items.addAll(mandatory);
        }
      }
      if (fixed == null) {
        d.error = "No valid random case could fit the selected weapon pool and matching ammo.";
        return d;
      }
      d.secondGun = fixed.size() == 2;
    }

    WeaponSpec w1 = fixed.get(0);
    d.primaryId = w1.id;
    d.ammo0 = w1.ammoId;
    d.ammo1 = d.secondGun ? fixed.get(1).ammoId : -1;
    d.peseta = o.randomPesetas ? (2 + pick(seed, 102, 19)) * 1000 : 10000;
    if (!d.secondGun) {
      boolean wantNade = pick(seed, 108, 100) < o.ghRatio * 20;
      Entry fill = wantNade ? new Entry(0x01, 1, "Hand Grenade", 1, 2)
                            : new Entry(0x06, 1, "Green Herb", 1, 2);
      d.fillName = fill.name;
      tryAdd(d, fill);
    }
    Entry heal = pick(seed, 105, 2) == 0 ? new Entry(0x05, 1, "First Aid Spray", 1, 2)
                                        : new Entry(0x06, 1, "Green Herb", 1, 2);
    tryAdd(d, heal);
    int gPick = pick(seed, 106, 3);
    Entry nade = gPick == 0 ? new Entry(0x01, 1, "Hand Grenade", 1, 2)
        : (gPick == 1 ? new Entry(0x02, 1, "Incendiary Grenade", 1, 2)
            : new Entry(0x0E, 1, "Flash Grenade", 1, 2));
    tryAdd(d, nade);
    if (w1.ammoId >= 0) tryAdd(d, new Entry(w1.ammoId, w1.ammoCount, w1.name + " ammo", 2, 1));
    if (o.eggSurprise) {
      int eggs = 0;
      // White eggs are 1x1 pieces (src/game/puzzle.cpp piece_info 0x08) and in the
      // original case each egg is its own slot, so ten eggs are ten 1x1 entries.
      // Each probe re-packs against the whole deal, so an egg that cannot fit
      // alongside the chosen weapons drops alone and the mandatory deal (weapons,
      // ammo, heal, grenade) is never disturbed. Egg entries use the wider
      // tryAddEgg cap: the game's slot array holds 0x180 slots (item.cpp:1274),
      // and patch 0284 reads up to 25 entries.
      for (int k = 0; k < 10; k++) {
        int before = d.items.size();
        tryAddEgg(d, new Entry(0x08, 1, "Brown Egg", 1, 1));
        if (d.items.size() > before) eggs++;
      }
      d.eggCount = eggs;
    }
    d.items.sort((a, b) -> Integer.compare(b.w * b.h, a.w * a.h));
    return d;
  }

  private static List<WeaponSpec> chooseWeapons(long seed, Options o, List<WeaponSpec> allowed,
      List<WeaponSpec> handguns, int chancePct) {
    List<WeaponSpec> chosen = new ArrayList<>();
    if (allowed.size() <= 2) {
      chosen.addAll(allowed);
      return chosen;
    }
    List<WeaponSpec> primary = o.forceHandgun ? handguns : allowed;
    WeaponSpec w1 = primary.get(pick(seed, 103, primary.size()));
    chosen.add(w1);
    boolean second = o.twoWeapons && chancePct > 0 && pick(seed, 107, 100) < chancePct;
    if (!second) return chosen;
    for (int attempt = 0; attempt < allowed.size() * 2; attempt++) {
      WeaponSpec w2 = allowed.get(pick(seed, 104 + attempt * 13, allowed.size()));
      if (w2.id == w1.id) continue;
      if (o.preventSameKind && w2.kind == w1.kind) continue;
      chosen.add(w2);
      break;
    }
    return chosen;
  }

  private static void addWeapon(List<Entry> items, WeaponSpec w) {
    items.add(new Entry(w.id, 1, w.name, w.w, w.h));
    if (w.ammoId >= 0) items.add(new Entry(w.ammoId, w.ammoCount, w.name + " ammo", 2, 1));
  }

  private static void tryAdd(Deal d, Entry e) {
    if (d.items.size() >= 16) return;
    List<Entry> trial = new ArrayList<>(d.items);
    trial.add(e);
    if (fitsInCase(d.caseId, trial)) {
      d.items.add(e);
    }
  }

  // Egg entries may exceed the 16-entry list cap: the game's slot array is 0x180
  // (src/game/item.cpp:1274), so egg pieces past the cap are safe on the native
  // side once the config cap is raised with them (patch 0284 reads up to 25).
  private static void tryAddEgg(Deal d, Entry e) {
    if (d.items.size() >= 25) return;
    List<Entry> trial = new ArrayList<>(d.items);
    trial.add(e);
    if (fitsInCase(d.caseId, trial)) {
      d.items.add(e);
    }
  }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("briefcase=1\n");
    c.append("egg_surprise=").append(d.eggCount > 0 ? 1 : 0).append('\n');
    c.append("briefcase_case=").append(d.caseId).append('\n');
    c.append("briefcase_primary=").append(d.primaryId).append('\n');
    c.append("briefcase_peseta=").append(d.peseta).append('\n');
    if (d.ammo0 >= 0) c.append("briefcase_ammo_0=").append(d.ammo0).append('\n');
    if (d.ammo1 >= 0) c.append("briefcase_ammo_1=").append(d.ammo1).append('\n');
    c.append("briefcase_item_count=").append(d.items.size()).append('\n');
    for (int i = 0; i < d.items.size() && i < 25; i++) {
      Entry e = d.items.get(i);
      c.append("briefcase_item_").append(i).append('=').append(e.id).append('\n');
      c.append("briefcase_num_").append(i).append('=').append(e.num).append('\n');
    }
  }

  static void appendSeedLog(StringBuilder sl, Deal d) {
    if (d.error != null) {
      sl.append("Briefcase refused: ").append(d.error).append("\n\n");
      return;
    }
    int ci = Math.max(0, Math.min(CASE_NAMES.length - 1, d.caseId - 0x7C));
    sl.append("=== Starting Briefcase Loadout ===\n");
    sl.append("Case: ").append(CASE_NAMES[ci]).append(" | Starting Pesetas: ").append(d.peseta).append('\n');
    if (d.directCount > 0) {
      sl.append("Direct weapon selection: ").append(d.directCount)
          .append(d.directCount == 1 ? " weapon\n" : " weapons\n");
    } else {
      sl.append("Second Gun Chance: ").append(d.weaponChancePct).append("% -> ")
          .append(d.secondGun ? "rolled" : "not rolled, spare slot: " + d.fillName).append('\n');
    }
    for (Entry e : d.items) {
      sl.append(String.format(Locale.ROOT, "  - %s (0x%02X) x%d\n", e.name, e.id, e.num));
    }
    if (d.eggCount > 0) {
      sl.append("Egg Surprise: ON - thrown white eggs roll 40% enemies / 40% loot / 20% lit dynamite (1-3 enemies,");
      sl.append(" loaded room enemies first; Krauser human/mutated and Verdugo included; throws play twice as fast)\n");
    }
    sl.append('\n');
  }
}
