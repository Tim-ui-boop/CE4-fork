package com.ast.re4decomp;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Item, Key-Item & Enemy-Drop Randomizer (True Randomizer Stage 3 + PC Key-Item Parity).
 *
 * <p>Coordinates with runtime/randomizer_items.cpp (patch 0286) via randomizer/config.txt
 * and randomizer/items.txt.
 *
 * <p>Key Item Randomization moves 12 verified progression key items across Village, Castle,
 * and Island into safe pre-gate pickups/crates (or verified live enemies when
 * enemiesDropKeyItems is ON), replacing each key's vanilla slot with a supply/treasure so
 * no duplicates spawn and every key is mathematically reachable before its ItemMgr.check() gate
 * (compatible with DoorShuffle because none of the 9 permuted DoorShuffle rooms are used as
 * cross-chapter key destinations).
 */
final class ItemShuffle {
  static final class Options {
    boolean enabled = true;
    boolean pcLoot = false;              // independent, opt-in PC-inspired world-loot rules
    int pcLootRatio = 6;                 // Build B item/peseta ticket slider
    int pcLootMoney = 1;                 // Build B money-amount slider
    boolean randomizeKeyItems = true;    // PC randomizeKeyItemsCheckBox
    boolean enemiesDropKeyItems = false; // PC enemiesDropKeyItemsCheckBox
    boolean enemyDrops = true;
    int enemyDropPct = 65;
    boolean replaceSnakes = true;
    boolean bonusEnemyWeapons = true;
    boolean bonusStartAmmo = true;       // PC bonusAmmoChanceCheckBox
    int bonusAmmoChance = 3;             // PC ammoBonusChanceTrackBar 0..5
    int yellowHerbPct = 0;               // PC yellowHerbAmountTrackBar, applied as frequency (0..15)
    int pesetaMax = 10000;               // PC pesetaAmountTrackBar, max pesetas per drop
    int[] ammoMax = defaultAmmoMax();    // PC per-ammo maxima, keyed by AMMO_IDS order
    int pesetaDropPct = 25;              // PC itemPesetaDropRatioTrackBar (15/25/45/65%)
    int ammoScalePct = 100;              // 65=Low, 100=Normal, 150=High
  }

  /** Ammo ids in the order the PC sliders list them, with the Default profile maxima. */
  static final int[] AMMO_IDS = {0x04, 0x18, 0x20, 0x07, 0x00, 0x46, 0x1A, 0x6A};
  static final String[] AMMO_NAMES = {
      "Handguns", "Shotguns", "TMP", "Rifles", "Magnums", "Mine Darts",
      "Chicago Typewriter", "Handcannon"};
  private static final int[] AMMO_DEFAULT = {40, 16, 100, 15, 15, 15, 80, 15};
  private static final int[] AMMO_LOW = {25, 10, 50, 10, 8, 8, 40, 8};
  private static final int[] AMMO_HIGH = {60, 25, 150, 25, 25, 25, 120, 25};

  static String startingAmmoLabel(boolean pcLoot, int chance) {
    int index = Math.max(0, Math.min(5, chance));
    if (pcLoot) return "Starting-Gun Ammo Weight: " + index + "/5";
    int[] percentages = {0, 15, 25, 35, 50, 65};
    return "Starting-Gun Ammo Chance: " + percentages[index] + "%";
  }

  static int[] defaultAmmoMax() {
    return AMMO_DEFAULT.clone();
  }

  static int[] ammoPreset(int which) {
    if (which == 0) return AMMO_LOW.clone();
    if (which == 2) return AMMO_HIGH.clone();
    return AMMO_DEFAULT.clone();
  }

  static final class OverrideEntry {
    final String kind; // "ITA" or "DROP"
    final int room;
    final int index;   // w->no (0x80+ita_no) for ITA, esl_no for DROP
    final int itemId;
    final int itemNum;
    final String label;
    OverrideEntry(String kind, int room, int index, int itemId, int itemNum, String label) {
      this.kind = kind; this.room = room; this.index = index;
      this.itemId = itemId; this.itemNum = itemNum; this.label = label;
    }
  }

  static final class Deal {
    boolean pcLoot;
    int pcLootRatio;
    int pcLootMoney;
    final int[] pcAmmoWeights = new int[AMMO_IDS.length];
    boolean randomizeKeyItems;
    boolean enemiesDropKeyItems;
    boolean enemyDrops;
    int enemyDropPct;
    boolean replaceSnakes;
    boolean bonusStartAmmo;
    int bonusAmmoChance;
    int yellowHerbPct;
    int pesetaMax;
    int[] ammoMax;
    int pesetaDropPct;
    int ammoScalePct;
    final List<OverrideEntry> itaOverrides = new ArrayList<>();
    final List<OverrideEntry> enemyOverrides = new ArrayList<>();
    final List<String> keySpoiler = new ArrayList<>();
  }

  private static final class KeySpec {
    final int itemId;
    final String name;
    final int origRoom;
    final int origArea;       // w->no = 0x80 + ita_no
    final int[][] safeSpots;  // {room, area_no} all verified free/crate pre-gate slots
    final int[] enemyRooms;   // optional pre-gate rooms for enemy key drops
    KeySpec(int itemId, String name, int origRoom, int origArea, int[][] safeSpots, int[] enemyRooms) {
      this.itemId = itemId; this.name = name; this.origRoom = origRoom; this.origArea = origArea;
      this.safeSpots = safeSpots; this.enemyRooms = enemyRooms;
    }
  }

  // 12 verified GC progression key items with pre-gate safe slots (all cross-checked against
  // gc_survey.json, non-SceAtItemModelPtr, and disjoint from DoorShuffle's 9 permuted rooms).
  private static final KeySpec[] KEY_SPECS = {
    new KeySpec(0x3B, "Insignia Key", 0x105, 0x8E,
        new int[][] {{0x100, 0x8C}, {0x100, 0x8E}, {0x100, 0x8F}, {0x102, 0x80}, {0x102, 0x81}, {0x102, 0x83}, {0x105, 0x80}, {0x105, 0x82}, {0x106, 0x81}, {0x106, 0x82}},
        new int[] {0x101}),
    new KeySpec(0x3C, "Round Insignia", 0x10C, 0x80,
        new int[][] {{0x10C, 0x82}, {0x10C, 0x83}, {0x10C, 0x85}, {0x112, 0x81}, {0x112, 0x82}, {0x112, 0x83}},
        new int[] {}),
    new KeySpec(0x8B, "Old Key", 0x11E, 0x8F,
        new int[][] {{0x111, 0x80}, {0x111, 0x81}, {0x111, 0x82}, {0x113, 0x80}, {0x113, 0x83}, {0x11E, 0x80}, {0x11E, 0x81}, {0x11E, 0x83}},
        new int[] {0x111}),
    new KeySpec(0xA7, "Castle Gate Key", 0x203, 0x8A,
        new int[][] {{0x200, 0x80}, {0x200, 0x81}, {0x200, 0x83}, {0x202, 0x80}, {0x202, 0x81}, {0x202, 0x82}, {0x203, 0x82}, {0x203, 0x83}, {0x203, 0x84}},
        new int[] {}),
    new KeySpec(0xA3, "Gallery Key", 0x206, 0x82,
        new int[][] {{0x204, 0x81}, {0x204, 0x82}, {0x204, 0x83}, {0x205, 0x80}, {0x205, 0x81}, {0x205, 0x82}, {0x206, 0x80}, {0x206, 0x81}, {0x206, 0x83}},
        new int[] {}),
    new KeySpec(0x6F, "Lion Ornament", 0x212, 0x81,
        new int[][] {{0x210, 0x80}, {0x210, 0x81}, {0x210, 0x82}, {0x211, 0x80}, {0x211, 0x83}, {0x211, 0x84}, {0x212, 0x82}, {0x212, 0x83}, {0x216, 0x82}, {0x216, 0x83}},
        new int[] {}),
    new KeySpec(0x6E, "Goat Ornament", 0x216, 0x80,
        new int[][] {{0x210, 0x80}, {0x210, 0x81}, {0x210, 0x82}, {0x211, 0x80}, {0x211, 0x83}, {0x211, 0x84}, {0x212, 0x82}, {0x212, 0x83}, {0x216, 0x82}, {0x216, 0x83}},
        new int[] {}),
    new KeySpec(0x7B, "Queen's Grail", 0x21A, 0x80,
        new int[][] {{0x217, 0x80}, {0x217, 0x83}, {0x217, 0x84}, {0x218, 0x80}, {0x218, 0x81}, {0x218, 0x82}, {0x219, 0x80}, {0x219, 0x81}, {0x21A, 0x81}, {0x21A, 0x82}},
        new int[] {0x218}),
    new KeySpec(0x82, "Dynamite", 0x21B, 0x80,
        new int[][] {{0x21B, 0x81}, {0x21B, 0x82}, {0x21B, 0x85}, {0x21D, 0x81}, {0x21D, 0x82}, {0x21D, 0x83}, {0x220, 0x80}, {0x220, 0x81}, {0x224, 0x80}, {0x224, 0x81}},
        new int[] {}),
    new KeySpec(0x8D, "Key to the Mine", 0x223, 0x80,
        new int[][] {{0x220, 0x82}, {0x220, 0x83}, {0x223, 0x82}, {0x223, 0x83}, {0x223, 0x84}, {0x224, 0x82}, {0x224, 0x83}},
        new int[] {}),
    new KeySpec(0x83, "Freezer Card Key", 0x309, 0x80,
        new int[][] {{0x303, 0x80}, {0x303, 0x81}, {0x303, 0x82}, {0x304, 0x80}, {0x304, 0x82}, {0x304, 0x83}, {0x305, 0x80}, {0x305, 0x81}, {0x309, 0x81}, {0x309, 0x82}},
        new int[] {0x303}),
    new KeySpec(0x74, "Emergency Lock Card Key", 0x327, 0x8E,
        new int[][] {{0x326, 0x81}, {0x326, 0x82}, {0x326, 0x83}, {0x327, 0x80}, {0x327, 0x81}, {0x327, 0x82}, {0x329, 0x80}, {0x329, 0x81}, {0x330, 0x80}, {0x330, 0x81}},
        new int[] {}),
  };

  private static final int[][] KEY_REPLACEMENT_SUPPLIES = {
    {0x5F, 1},   // Ruby
    {0x56, 1},   // Spinel
    {0x57, 1},   // Velvet Blue
    {0x05, 1},   // First Aid Spray
    {0x01, 1},   // Hand Grenade
    {0x79, 50},  // 5,000 Pesetas
    {0x04, 25},  // Handgun Ammo
    {0x18, 10},  // Shotgun Shells
  };

  private static final String[] ESL_NAMES = {
    "etc/emleon00.esl", "etc/emleon01.esl", "etc/emleon02.esl", "etc/emleon03.esl",
    "etc/emleon04.esl", "etc/emleon05.esl", "etc/emleon06.esl", "etc/emleon07.esl",
  };

  private static final int[] CANDIDATE_ROOMS = {
    0x101, 0x103, 0x107, 0x10A, 0x111, 0x207, 0x20F, 0x218, 0x303, 0x31D,
  };

  private static final int[][] FALLBACK_LIVE_SLOTS = {
    {0x101, 0x14}, {0x103, 0x5F}, {0x107, 0xE5}, {0x10A, 0xB1},
    {0x111, 0xA0}, {0x207, 0xD8}, {0x20F, 0xDC}, {0x303, 0x23},
  };

  private static final int[][] BONUS_REWARDS = {
    {0x25, 1}, {0x2C, 1}, {0x2E, 1}, {0x30, 1}, {0x29, 1},
    {0x94, 1}, {0x2D, 1}, {0x2F, 1}, {0x5F, 1}, {0x05, 1},
  };

  private static final String[] REWARD_NAMES = {
    "Red9", "Shotgun", "Rifle", "TMP", "Broken Butterfly",
    "Riot Gun", "Striker", "Semi-Auto Rifle", "Ruby", "First Aid Spray",
  };

  static File itemsFile(File dataRoot) {
    return new File(new File(dataRoot, "randomizer"), "items.txt");
  }

  private static long mix(long x) {
    x ^= x >>> 33;
    x *= 0xFF51AFD7ED558CCDL;
    x ^= x >>> 33;
    x *= 0xC4CEB9FE1A85EC53L;
    x ^= x >>> 33;
    return x;
  }

  private static boolean dropEligibleEnemy(int room, int no, int beFlag, int id, int type) {
    if ((beFlag & 1) == 0) return false;
    if (EnemyRooms.keep(room, no) || EnemyRooms.driven(room, no)) return false;
    if (id == 0x18 || (type == 0x06 && (id == 0x13 || id == 0x14 || id == 0x1E))) return false;
    return (id >= 0x10 && id <= 0x17) || (id >= 0x1B && id <= 0x1F);
  }

  private static Map<Integer, List<Integer>> scanLiveByRoom(File discFiles) {
    Map<Integer, List<Integer>> byRoom = new LinkedHashMap<>();
    if (discFiles == null) return byRoom;
    for (int r : CANDIDATE_ROOMS) byRoom.put(r, new ArrayList<Integer>());
    for (String rel : ESL_NAMES) {
      File f = new File(discFiles, rel);
      if (!f.isFile()) continue;
      byte[] b = new byte[(int) f.length()];
      try (FileInputStream in = new FileInputStream(f)) {
        int off = 0;
        while (off < b.length) {
          int n = in.read(b, off, b.length - off);
          if (n <= 0) break;
          off += n;
        }
      } catch (IOException ex) {
        continue;
      }
      int entries = b.length / 32;
      for (int no = 0; no < entries; no++) {
        int at = no * 32;
        int beFlag = b[at] & 0xFF;
        int id = b[at + 1] & 0xFF;
        int type = b[at + 2] & 0xFF;
        int room = ((b[at + 0x18] & 0xFF) << 8) | (b[at + 0x19] & 0xFF);
        List<Integer> list = byRoom.get(room);
        if (list != null && dropEligibleEnemy(room, no, beFlag, id, type)) {
          list.add(no);
        }
      }
    }
    return byRoom;
  }

  static Deal generate(long seed, Options opts) {
    return generate(seed, opts, null);
  }

  static Deal generate(long seed, Options opts, File discFiles) {
    Options o = opts != null ? opts : new Options();
    Deal d = new Deal();
    d.pcLoot = o.pcLoot;
    d.pcLootRatio = Math.max(0, Math.min(20, o.pcLootRatio));
    d.pcLootMoney = Math.max(0, Math.min(20, o.pcLootMoney));
    d.randomizeKeyItems = o.randomizeKeyItems;
    d.enemiesDropKeyItems = o.enemiesDropKeyItems;
    d.enemyDrops = o.enemyDrops;
    d.enemyDropPct = Math.max(0, Math.min(100, o.enemyDropPct));
    d.replaceSnakes = o.replaceSnakes;
    d.bonusStartAmmo = o.bonusStartAmmo;
    d.bonusAmmoChance = Math.max(0, Math.min(5, o.bonusAmmoChance));
    d.yellowHerbPct = Math.max(0, Math.min(15, o.yellowHerbPct));
    d.pesetaMax = Math.max(100, Math.min(200000, o.pesetaMax));
    d.ammoMax = o.ammoMax != null && o.ammoMax.length == AMMO_IDS.length
        ? o.ammoMax.clone() : defaultAmmoMax();
    for (int i = 0; i < d.ammoMax.length; i++) {
      d.ammoMax[i] = Math.max(1, Math.min(999, d.ammoMax[i]));
    }
    d.pesetaDropPct = Math.max(0, Math.min(90, o.pesetaDropPct));
    d.ammoScalePct = Math.max(25, Math.min(250, o.ammoScalePct));

    Map<Integer, List<Integer>> liveByRoom = scanLiveByRoom(discFiles);
    Set<String> usedIta = new HashSet<>();
    Set<String> usedDrop = new HashSet<>();

    // 1. Key Item Randomization: relocate each of the 12 progression keys within its pre-gate pool.
    if (o.randomizeKeyItems) {
      for (int k = 0; k < KEY_SPECS.length; k++) {
        KeySpec ks = KEY_SPECS[k];
        String origKey = ks.origRoom + ":" + ks.origArea;
        usedIta.add(origKey);

        boolean placedOnEnemy = false;
        if (o.enemiesDropKeyItems && o.enemyDrops && ks.enemyRooms.length > 0
            && Math.floorMod(mix(seed * 0x9E3779B1L + (k + 700) * 0x85EBCA6BL), 3) == 0) {
          int erm = ks.enemyRooms[0];
          List<Integer> cands = liveByRoom.get(erm);
          if (cands != null && !cands.isEmpty()) {
            int eslNo = cands.get((int) Math.floorMod(mix(seed * 0x9E3779B1L + (k + 750) * 0x85EBCA6BL), cands.size()));
            String dk = erm + ":" + eslNo;
            if (usedDrop.add(dk)) {
              int[] repl = KEY_REPLACEMENT_SUPPLIES[(int) Math.floorMod(mix(seed + k * 97L), KEY_REPLACEMENT_SUPPLIES.length)];
              d.itaOverrides.add(new OverrideEntry("ITA", ks.origRoom, ks.origArea, repl[0], repl[1], "Replaced " + ks.name));
              d.enemyOverrides.add(new OverrideEntry("DROP", erm, eslNo, ks.itemId, 1, ks.name));
              d.keySpoiler.add(String.format(Locale.ROOT, "  - %s (0x%02X): moved from r%03x[0x%02x] -> r%03x enemy 0x%02x",
                  ks.name, ks.itemId, ks.origRoom, ks.origArea, erm, eslNo));
              placedOnEnemy = true;
            }
          }
        }
        if (placedOnEnemy) continue;

        List<int[]> avail = new ArrayList<>();
        for (int[] sp : ks.safeSpots) {
          if (!usedIta.contains(sp[0] + ":" + sp[1])) avail.add(sp);
        }
        if (avail.isEmpty()) continue;
        int[] chosen = avail.get((int) Math.floorMod(mix(seed * 0x9E3779B1L + (k + 500) * 0x85EBCA6BL), avail.size()));
        usedIta.add(chosen[0] + ":" + chosen[1]);
        int[] repl = KEY_REPLACEMENT_SUPPLIES[(int) Math.floorMod(mix(seed + k * 97L), KEY_REPLACEMENT_SUPPLIES.length)];
        d.itaOverrides.add(new OverrideEntry("ITA", ks.origRoom, ks.origArea, repl[0], repl[1], "Replaced " + ks.name));
        d.itaOverrides.add(new OverrideEntry("ITA", chosen[0], chosen[1], ks.itemId, 1, ks.name));
        d.keySpoiler.add(String.format(Locale.ROOT, "  - %s (0x%02X): moved from r%03x[0x%02x] -> r%03x[0x%02x]",
            ks.name, ks.itemId, ks.origRoom, ks.origArea, chosen[0], chosen[1]));
      }
    }

    // 2. Bonus enemy weapon/treasure drops on verified live ESL slots.
    if (o.bonusEnemyWeapons && o.enemyDrops) {
      List<int[]> slots = new ArrayList<>();
      for (Map.Entry<Integer, List<Integer>> e : liveByRoom.entrySet()) {
        List<Integer> cands = e.getValue();
        if (cands.isEmpty()) continue;
        int which = (int) Math.floorMod(mix(seed * 0x9E3779B1L ^ (e.getKey() * 0x85EBCA6BL)), cands.size());
        int eslNo = cands.get(which);
        if (usedDrop.contains(e.getKey() + ":" + eslNo)) continue;
        slots.add(new int[] {e.getKey(), eslNo});
        if (slots.size() >= 8) break;
      }
      if (slots.isEmpty()) {
        for (int[] s : FALLBACK_LIVE_SLOTS) {
          if (!usedDrop.contains(s[0] + ":" + s[1])) slots.add(s);
        }
      }
      List<Integer> bag = new ArrayList<>();
      for (int i = 0; i < BONUS_REWARDS.length; i++) bag.add(i);
      for (int s = 0; s < slots.size() && !bag.isEmpty(); s++) {
        int pick = (int) Math.floorMod(mix(seed * 0x9E3779B1L + (s + 310) * 0x85EBCA6BL), bag.size());
        int ri = bag.remove(pick);
        int[] slot = slots.get(s);
        d.enemyOverrides.add(new OverrideEntry(
            "DROP", slot[0], slot[1], BONUS_REWARDS[ri][0], BONUS_REWARDS[ri][1], REWARD_NAMES[ri]));
      }
    }
    return d;
  }

  /** Build a snapshot of known generated merchant stock and starting-gun ammo. */
  static void configurePcLoot(Deal d, BriefcaseShuffle.Deal brief, MerchantShuffle.Deal merchant) {
    for (int i = 0; i < d.pcAmmoWeights.length; i++) d.pcAmmoWeights[i] = 0;
    if (!d.pcLoot) return;
    if (d.bonusStartAmmo) {
      int first = brief == null ? 0x04 : brief.ammo0; // vanilla Leon starts with a handgun
      int second = brief == null ? -1 : brief.ammo1;
      addPcAmmo(d, first, d.bonusAmmoChance * (first == 0x00 ? 3 : 1));
      addPcAmmo(d, second, d.bonusAmmoChance * (second == 0x00 ? 3 : 1));
    }
    if (merchant == null) return;
    Set<Integer> weapons = new HashSet<>();
    for (Map.Entry<Integer, Integer> entry : merchant.stockMap.entrySet()) {
      if (merchantAmmo(entry.getKey()) >= 0 && merchantAmmo(entry.getValue()) >= 0) {
        weapons.add(entry.getValue());
      }
    }
    for (List<MerchantShuffle.StockItem> stock : merchant.roomStock.values()) {
      for (MerchantShuffle.StockItem item : stock) {
        if (merchantAmmo(item.id) >= 0) weapons.add(item.id);
      }
    }
    for (MerchantShuffle.StockItem item : merchant.extraStock) {
      if (merchantAmmo(item.id) >= 0) weapons.add(item.id);
    }
    for (int weapon : weapons) addPcAmmo(d, merchantAmmo(weapon), 1);
  }

  private static int merchantAmmo(int weapon) {
    switch (weapon) {
      case 0x03: case 0x21: case 0x23: case 0x25: case 0x27: return 0x04;
      case 0x2C: case 0x2D: case 0x94: return 0x18;
      case 0x30: return 0x20;
      case 0x2E: case 0x2F: return 0x07;
      case 0x29: case 0x2A: return 0x00;
      case 0x36: return 0x46;
      // Merchant stock 0x37 is a Tactical Vest, not a Handcannon.
      default: return -1;
    }
  }

  private static void addPcAmmo(Deal d, int ammo, int copies) {
    int perWeapon;
    switch (ammo) {
      case 0x04: perWeapon = 1; break;
      case 0x18: case 0x07: perWeapon = 2; break;
      case 0x20: perWeapon = 5; break;
      case 0x00: case 0x1A: perWeapon = 3; break;
      case 0x46: case 0x6A: perWeapon = 4; break;
      default: return;
    }
    for (int i = 0; i < AMMO_IDS.length; i++) {
      if (AMMO_IDS[i] == ammo) {
        d.pcAmmoWeights[i] = Math.min(256, d.pcAmmoWeights[i] + perWeapon * copies);
        return;
      }
    }
  }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("items=1\n");
    c.append("items_pc_loot=").append(d.pcLoot ? 1 : 0).append('\n');
    if (d.pcLoot) {
      c.append("items_pc_ratio=").append(d.pcLootRatio).append('\n');
      c.append("items_pc_money=").append(d.pcLootMoney).append('\n');
      for (int i = 0; i < AMMO_IDS.length; i++) {
        if (d.pcAmmoWeights[i] > 0) {
          c.append("items_pc_ammo_").append(AMMO_IDS[i]).append('=').append(d.pcAmmoWeights[i]).append('\n');
        }
      }
    }
    c.append("items_key_items=").append(d.randomizeKeyItems ? 1 : 0).append('\n');
    c.append("items_enemy_drops=").append(d.enemyDrops ? 1 : 0).append('\n');
    c.append("items_enemy_drop_pct=").append(d.enemyDropPct).append('\n');
    c.append("items_replace_snakes=").append(d.replaceSnakes ? 1 : 0).append('\n');
    c.append("items_bonus_start_ammo=").append(d.bonusStartAmmo ? 1 : 0).append('\n');
    c.append("items_peseta_pct=").append(d.pesetaDropPct).append('\n');
    c.append("items_ammo_scale=").append(d.ammoScalePct).append('\n');
    c.append("items_bonus_ammo_chance=").append(d.bonusAmmoChance).append('\n');
    c.append("items_yellow_herb=").append(d.yellowHerbPct).append('\n');
    c.append("items_peseta_max=").append(d.pesetaMax).append('\n');
    for (int i = 0; i < AMMO_IDS.length; i++) {
      c.append("items_max_ammo_").append(AMMO_IDS[i]).append('=').append(d.ammoMax[i]).append('\n');
    }
  }

  static byte[] formatItemsFile(Deal d) {
    StringBuilder b = new StringBuilder();
    b.append("# True Randomizer Stage 3 item, key-item & enemy-drop overrides\n");
    b.append("# Format: ITA <room_hex> <area_no_hex> <item_id_hex> <num>\n");
    b.append("#         DROP <room_hex> <esl_no_hex> <item_id_hex> <num>\n");
    for (OverrideEntry e : d.itaOverrides) {
      b.append(String.format(Locale.ROOT, "ITA %03x %02x %02x %d\n",
          e.room, e.index, e.itemId, e.itemNum));
    }
    for (OverrideEntry e : d.enemyOverrides) {
      b.append(String.format(Locale.ROOT, "DROP %03x %02x %02x %d\n",
          e.room, e.index, e.itemId, e.itemNum));
    }
    return b.toString().getBytes(StandardCharsets.UTF_8);
  }

  static void appendSeedLog(StringBuilder sl, Deal d) {
    sl.append("=== Item, Key-Item & Enemy-Drop Randomizer ===\n");
    sl.append("PC Loot Rules: ").append(d.pcLoot ? "ON" : "OFF");
    if (d.pcLoot) {
      int total = 0;
      for (int weight : d.pcAmmoWeights) total += weight;
      sl.append(" | Ticket ratio: ").append(d.pcLootRatio)
          .append(" | Money slider: ").append(d.pcLootMoney)
          .append(" | Starting/generated-shop ammo entries: ").append(total);
    }
    sl.append('\n');
    sl.append("World & Crate Supplies: Randomized | Key Items: ")
        .append(d.randomizeKeyItems ? ("Randomized (" + d.keySpoiler.size() + " keys)") : "Vanilla")
        .append(" | Replace Snakes: ").append(d.replaceSnakes ? "ON" : "OFF").append('\n');
    sl.append("PC Enemy Drops: ").append(d.enemyDrops ? ("ON (" + d.enemyDropPct + "%)") : "OFF")
        .append(" | Start-Weapon Ammo Boost: ").append(d.bonusStartAmmo ? "ON" : "OFF")
        .append(" | Legacy/Enemy Peseta Ratio: ").append(d.pesetaDropPct).append("% | Ammo Scale: ")
        .append(d.ammoScalePct).append("%\n");
    sl.append("Ammo Max Per Drop: ");
    for (int i = 0; i < AMMO_IDS.length; i++) {
      sl.append(AMMO_NAMES[i]).append(' ').append(d.ammoMax[i]).append(i + 1 == AMMO_IDS.length ? "" : ", ");
    }
    sl.append(" | Max Pesetas: ").append(d.pesetaMax)
        .append(" | Yellow Herb: ").append(d.yellowHerbPct).append("%")
        .append(" | Bonus Ammo Chance: ").append(d.bonusAmmoChance).append("/5\n");
    if (!d.keySpoiler.isEmpty()) {
      sl.append("Key Item Locations (Spoiler):\n");
      for (String k : d.keySpoiler) sl.append(k).append('\n');
    }
    if (!d.enemyOverrides.isEmpty()) {
      sl.append("Enemy Drop Overrides (verified live ESL slots):\n");
      for (OverrideEntry e : d.enemyOverrides) {
        sl.append(String.format(Locale.ROOT, "  - r%03x enemy 0x%02x -> %s (0x%02X)\n",
            e.room, e.index, e.label, e.itemId));
      }
    }
    sl.append('\n');
  }
}
