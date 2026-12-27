package com.ast.re4decomp;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
 * Door-enabled deals select the Insignia Key from the opening route. Other keys
 * retain reviewed candidate pools; room connectivity does not prove story progression.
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
    private static final int[] KEY_ITEMS = {0x3B,0x3C,0x8B,0xA7,0xA3,0x6F,0x6E,0x7B,0x82,0x8D,0x83,0x74};
    private static final int[] LINKED_ITEMS = {0xA4,0xA5,0x69,0x3A};
    final List<OverrideEntry> pairedRewards = new ArrayList<>();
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
  // gc_survey.json, non-SceAtItemModelPtr, for legacy deals).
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
        new int[][] {{0x204, 0x81}, {0x204, 0x82}, {0x204, 0x83}, {0x205, 0x80}, {0x205, 0x81}, {0x205, 0x82}, {0x206, 0x80}, {0x206, 0x81}, {0x206, 0x83}, {0x209, 0x83}, {0x209, 0x85}, {0x209, 0x86}, {0x209, 0x87}, {0x209, 0x8A}, {0x209, 0x8D}, {0x209, 0x96}},
        new int[] {}),
    new KeySpec(0x6F, "Queen's Grail", 0x212, 0x81,
        new int[][] {{0x210, 0x80}, {0x210, 0x81}, {0x210, 0x82}, {0x211, 0x80}, {0x211, 0x83}, {0x211, 0x84}, {0x212, 0x82}, {0x212, 0x83}, {0x216, 0x82}, {0x216, 0x83}},
        new int[] {}),
    new KeySpec(0x6E, "King's Grail", 0x216, 0x80,
        new int[][] {{0x210, 0x80}, {0x210, 0x81}, {0x210, 0x82}, {0x211, 0x80}, {0x211, 0x83}, {0x211, 0x84}, {0x212, 0x82}, {0x212, 0x83}, {0x216, 0x82}, {0x216, 0x83}},
        new int[] {}),
    new KeySpec(0x7B, "Key to the Mine", 0x21A, 0x80,
        new int[][] {{0x217, 0x80}, {0x217, 0x83}, {0x217, 0x84}, {0x218, 0x80}, {0x218, 0x81}, {0x218, 0x82}, {0x219, 0x80}, {0x219, 0x81}, {0x21A, 0x81}, {0x21A, 0x82}},
        new int[] {0x218}),
    new KeySpec(0x82, "Stone of Sacrifice", 0x21B, 0x80,
        new int[][] {{0x21B, 0x81}, {0x21B, 0x82}, {0x21B, 0x85}, {0x21D, 0x81}, {0x21D, 0x82}, {0x21D, 0x83}, {0x220, 0x80}, {0x220, 0x81}, {0x224, 0x80}, {0x224, 0x81}},
        new int[] {}),
    new KeySpec(0x8D, "Dynamite", 0x223, 0x80,
        new int[][] {{0x220, 0x82}, {0x220, 0x83}, {0x223, 0x82}, {0x223, 0x83}, {0x223, 0x84}, {0x224, 0x82}, {0x224, 0x83}},
        new int[] {}),
    new KeySpec(0x83, "Storage Room Card Key", 0x309, 0x80,
        new int[][] {{0x303, 0x80}, {0x303, 0x81}, {0x303, 0x82}, {0x304, 0x80}, {0x304, 0x82}, {0x304, 0x83}, {0x305, 0x80}, {0x305, 0x81}, {0x30C, 0x80}, {0x30C, 0x81}, {0x30C, 0x82}, {0x309, 0x81}, {0x309, 0x82}},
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

  // Rooms the post-key bonus enemy weapon/treasure pass draws from, in the original
  // scan order (CANDIDATE_ROOMS + the three route-approach rooms added below).
  private static final int[] BONUS_ROOMS = {
    0x101, 0x103, 0x107, 0x10A, 0x111, 0x207, 0x20F, 0x218, 0x303, 0x31D,
    0x11A, 0x305, 0x30B,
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

  private static void replaceOriginal(Deal d, KeySpec ks, int[] repl) {
    d.itaOverrides.add(new OverrideEntry("ITA", ks.origRoom, ks.origArea, repl[0], repl[1], "Replaced " + ks.name));
    // US campaign alternate enemy assignments only. Leave the Gallery display untouched.
    if (ks.itemId == 0xA3 || ks.itemId == 0x83) {
      int room = ks.itemId == 0xA3 ? 0x209 : 0x309;
      int area = ks.itemId == 0xA3 ? 0x8B : 0x83;
      d.itaOverrides.add(new OverrideEntry("ITA", room, area, repl[0], repl[1], "Alternate " + ks.name));
    }
  }

  private static boolean dropEligibleEnemy(int room, int no, int beFlag, int id, int type) {
    if ((beFlag & 1) == 0) return false;
    // An existing carried pickup takes priority over synthesized drops on death.
    if ((room == 0x101 && (no == 0x1C || no == 0x3C || (no >= 0x48 && no <= 0x4A)))
        || (room == 0x107 && (no == 0xE6 || no == 0xE9))
        || (room == 0x207 && no == 0xD3)
        || (room == 0x218 && (no == 0 || no == 1 || no == 2))) return false;
    if (EnemyRooms.keep(room, no) || EnemyRooms.driven(room, no)) return false;
    if (id == 0x18 || (type == 0x06 && (id == 0x13 || id == 0x14 || id == 0x1E))) return false;
    return (id >= 0x10 && id <= 0x17) || (id >= 0x1B && id <= 0x1F);
  }

  private static Map<Integer, List<Integer>> scanLiveByRoom(File discFiles) {
    Map<Integer, List<Integer>> byRoom = new LinkedHashMap<>();
    if (discFiles == null) return byRoom;
    for (int r : CANDIDATE_ROOMS) byRoom.put(r, new ArrayList<Integer>());
    // US r11a has no enemy-bound pickup. Scan live slots for the Church approach.
    byRoom.put(0x11A, new ArrayList<Integer>());
    // Disc 2: neither room has an ITA-bound enemy reward.
    byRoom.put(0x305, new ArrayList<Integer>());
    byRoom.put(0x30B, new ArrayList<Integer>());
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
        // Route key placement may use any allowed room, not only the bonus pass rooms.
        if (!dropEligibleEnemy(room, no, beFlag, id, type)) continue;
        List<Integer> list = byRoom.get(room);
        if (list == null) {
          list = new ArrayList<>();
          byRoom.put(room, list);
        }
        list.add(no);
      }
    }
    return byRoom;
  }

  // G4BE08 floor supplies only: no holder, no control flags, no treasures or files.
  private static int[] floorSupplies(int room) {
    switch (room) {
      case 0x103: return new int[] {0x81, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x99, 0x9A, 0x9B, 0x9C};
      case 0x107: return new int[] {0x8E, 0x8F, 0x90, 0x92, 0x94, 0x95, 0x96, 0x97, 0x98, 0x9A, 0x9B, 0x9C, 0x9E};
      case 0x10A: return new int[] {0x80, 0x81, 0x83, 0x84, 0x8C, 0x8D, 0x8E, 0x8F, 0x90, 0x91, 0x92};
      case 0x111: return new int[] {0x8B, 0x91, 0x92, 0x94, 0x95, 0x96, 0x97, 0x98};
      case 0x11A: return new int[] {0x86, 0x88, 0x89, 0x8A, 0x8B, 0x8C, 0x8D, 0x8E, 0x8F, 0x90, 0x91, 0x92};
      case 0x20F: return new int[] {0x83};
      case 0x30E: return new int[] {0x80, 0x81, 0x84, 0x85};
      case 0x325: return new int[] {0x81};
      case 0x213: return new int[] {0x83, 0x84, 0x90};
      case 0x301: return new int[] {0x81, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87, 0x89};
      case 0x218: return new int[] {0x80};
      case 0x109: return new int[] {0x82, 0x87, 0x88, 0x89, 0x8A, 0x8B, 0x8C, 0x8D, 0x8E, 0x8F, 0x90, 0x91};
      case 0x119: return new int[] {0x85, 0x86, 0x89, 0x8A, 0x8B, 0x8D, 0x8E, 0x8F, 0x91, 0x92, 0x93, 0x94, 0x97, 0x98, 0x9C};
      case 0x20C: return new int[] {0x80, 0x86, 0x87};
      case 0x31D: return new int[] {0x85, 0x86, 0x87, 0x89};
      case 0x11C: return new int[] {0x80, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x8C, 0x8D, 0x8F, 0x91, 0x92, 0x94};
      case 0x20A: return new int[] {0x8F, 0x90};
      case 0x30D: return new int[] {0x80, 0x81, 0x82, 0x84, 0x87};
      case 0x311: return new int[] {0x80, 0x82, 0x83};
      default: return new int[0];
    }
  }

  // Breakable containers (waiting_type 2, ctrl outside 0xD0) generated from the USA
  // disc survey by .harness/analysis/gen_crate_supplies.py. Room scripts that read
  // SceAtItemModelPtr directly are excluded, as in randomizer_items.cpp.
  private static int[] crateSupplies(int room) {
    switch (room) {
      case 0x100: return new int[] {0x8C, 0x8E, 0x93, 0x94, 0x95};
      case 0x102: return new int[] {0x84, 0x87};
      case 0x103: return new int[] {0x88, 0x89, 0x8C, 0x8F, 0x90, 0x91};
      case 0x105: return new int[] {0x97};
      case 0x106: return new int[] {0x89, 0x8E};
      case 0x107: return new int[] {0x85, 0x86, 0x88, 0x89, 0x8B, 0x8C, 0x8D};
      case 0x109: return new int[] {0x83, 0x84, 0x85};
      case 0x10a: return new int[] {0x8A};
      case 0x10b: return new int[] {0x85};
      case 0x10c: return new int[] {0x82, 0x88};
      case 0x10d: return new int[] {0x81, 0x83, 0x84, 0x86, 0x87, 0x88};
      case 0x10e: return new int[] {0x81, 0x82, 0x83};
      case 0x10f: return new int[] {0x8C};
      case 0x111: return new int[] {0x80, 0x82, 0x83, 0x85, 0x87, 0x88, 0x89, 0x8C, 0x8F};
      case 0x112: return new int[] {0x83, 0x84};
      case 0x113: return new int[] {0x84, 0x86, 0x87, 0x88, 0x8A, 0x8D};
      case 0x117: return new int[] {0x81, 0x83, 0x85, 0x87, 0x89};
      case 0x119: return new int[] {0x81, 0x82};
      case 0x11a: return new int[] {0x82, 0x84, 0x85};
      case 0x11b: return new int[] {0x82, 0x86, 0x87};
      case 0x11d: return new int[] {0x86, 0x8B, 0x8F, 0x91, 0x99};
      case 0x11e: return new int[] {0x8C};
      case 0x200: return new int[] {0x89};
      case 0x202: return new int[] {0x87};
      case 0x204: return new int[] {0x83};
      case 0x205: return new int[] {0x82, 0x84, 0x87};
      case 0x206: return new int[] {0x85, 0x87};
      case 0x208: return new int[] {0x82, 0x89, 0x8A};
      case 0x20a: return new int[] {0x82, 0x89, 0x8B};
      case 0x20c: return new int[] {0x81};
      case 0x20f: return new int[] {0x88};
      case 0x211: return new int[] {0x83};
      case 0x212: return new int[] {0x85};
      case 0x213: return new int[] {0x85};
      case 0x214: return new int[] {0x86};
      case 0x217: return new int[] {0x80, 0x83};
      case 0x218: return new int[] {0x83};
      case 0x21a: return new int[] {0x81, 0x8F, 0x90};
      case 0x21b: return new int[] {0x85};
      case 0x223: return new int[] {0x86};
      case 0x225: return new int[] {0x82, 0x86};
      case 0x226: return new int[] {0x80, 0x81, 0x84, 0x87};
      case 0x227: return new int[] {0x83, 0x8A};
      case 0x22a: return new int[] {0x82, 0x84, 0x86, 0x88};
      case 0x300: return new int[] {0x85};
      case 0x304: return new int[] {0x83};
      case 0x31d: return new int[] {0x8E};
      case 0x320: return new int[] {0x86, 0x90};
      case 0x327: return new int[] {0x81, 0x86, 0x8D};
      case 0x400: return new int[] {0x84, 0x86, 0x8A, 0x8C, 0x8D, 0x8F, 0x90, 0x91};
      case 0x402: return new int[] {0x84, 0x86, 0x87, 0x8F, 0x93, 0x97};
      case 0x403: return new int[] {0x86, 0x87, 0x89, 0x8A, 0x90, 0x94};
      case 0x404: return new int[] {0x83, 0x84, 0x85};
      default: return new int[0];
    }
  }

  /** True when the area is a dynamic breakable-container record (see crateSupplies). */
  static boolean isCrateSlot(int room, int area) {
    for (int v : crateSupplies(room)) if (v == area) return true;
    return false;
  }

  /** True when the area is a route key carrier in that room: a loose pickup, a breakable
   * container or a dynamic crate slot. */
  static boolean isKeySource(int room, int area) {
    if (isCrateSlot(room, area)) return true;
    for (int v : keyPickups(room)) if (v == area) return true;
    for (int v : keyContainers(room)) if (v == area) return true;
    return false;
  }

  // BEGIN KEY SOURCES (gen_key_sources.py)
  // Loose pickups (waiting_type 0) in a room: floor, script-triggered, shoot-down,
  // dropped. Generated from gc_survey.json by .harness/analysis/gen_key_sources.py;
  // reserved, script-referenced and progression records are excluded.
  static int[] keyPickups(int room) {
    switch (room) {
      case 0x100: return new int[] {0x80, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x8f, 0x90, 0x91, 0x97, 0x98};
      case 0x101: return new int[] {0x82, 0x87, 0x88, 0x89, 0x8a, 0x8c, 0x8e, 0x92, 0x93, 0x95, 0x96, 0x97, 0x9d, 0x9e, 0xa0, 0xa1, 0xa2, 0xa4, 0xa5, 0xa9, 0xaa, 0xac};
      case 0x102: return new int[] {0x83, 0x88, 0x89, 0x8a, 0x8b, 0x8c, 0x8d, 0x8e, 0x8f, 0x90, 0x91, 0x92, 0x93};
      case 0x103: return new int[] {0x80, 0x81, 0x83, 0x8a, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x99, 0x9a, 0x9b, 0x9c, 0x9d};
      case 0x104: return new int[] {0x80, 0x84, 0x86, 0x87, 0x88, 0x89, 0x8e, 0x95, 0x96, 0x98, 0x99, 0x9a, 0x9b};
      case 0x105: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x85, 0x86, 0x88, 0x8b, 0x8c, 0x8d, 0x92, 0x93, 0x94, 0x99, 0x9a};
      case 0x106: return new int[] {0x81, 0x85, 0x86, 0x87, 0x88, 0x8a, 0x8b, 0x90, 0x91, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x99};
      case 0x107: return new int[] {0x80, 0x8e, 0x8f, 0x90, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x9a, 0x9b, 0x9c, 0x9d, 0x9e};
      case 0x108: return new int[] {0x83, 0x84, 0x8d, 0x8e, 0x8f, 0x90, 0x91, 0x92, 0x93, 0x94, 0x95};
      case 0x109: return new int[] {0x80, 0x81, 0x82, 0x87, 0x88, 0x89, 0x8a, 0x8b, 0x8c, 0x8d, 0x8e, 0x8f, 0x90, 0x91, 0x92};
      case 0x10A: return new int[] {0x80, 0x81, 0x83, 0x84, 0x85, 0x8c, 0x8d, 0x8e, 0x8f, 0x90, 0x91, 0x92, 0x93};
      case 0x10B: return new int[] {0x80, 0x81, 0x87, 0x88, 0x8b, 0x8d, 0x8e, 0x8f, 0x90, 0x91, 0x92, 0x93, 0x94, 0x95};
      case 0x10C: return new int[] {0x84, 0x85, 0x86, 0x89, 0x8a, 0x8b, 0x8e, 0x8f, 0x90, 0x91, 0x92, 0x93, 0x94};
      case 0x10D: return new int[] {0x8b, 0x8c, 0x8d, 0x8e, 0x8f, 0x90, 0x91, 0x92, 0x93, 0x94, 0x95};
      case 0x10E: return new int[] {0x80, 0x85, 0x86, 0x87, 0x88, 0x89, 0x8a, 0x8b, 0x8c, 0x8d, 0x8e, 0x8f, 0x90};
      case 0x10F: return new int[] {0x87, 0x8a, 0x8b, 0x8d, 0x8e, 0x90, 0x92, 0x93, 0x95, 0x96, 0x98, 0x99, 0x9b, 0x9c};
      case 0x111: return new int[] {0x8b, 0x8e, 0x91, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x9a, 0x9b};
      case 0x112: return new int[] {0x86, 0x87, 0x88, 0x89, 0x8a, 0x8b, 0x8c, 0x8d, 0x8e, 0x8f, 0x91, 0x92};
      case 0x113: return new int[] {0x81, 0x82, 0x8b, 0x8e, 0x8f, 0x91, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x99, 0x9a, 0x9b, 0x9c, 0x9e};
      case 0x117: return new int[] {0x8c, 0x8e, 0x8f, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x99, 0x9a, 0x9b};
      case 0x118: return new int[] {0x82, 0x87, 0x88, 0x89, 0x8a, 0x92, 0x93, 0x94, 0x95, 0x96, 0x97, 0x98, 0x99, 0x9a};
      case 0x119: return new int[] {0x85, 0x86, 0x89, 0x8a, 0x8b, 0x8d, 0x8e, 0x8f, 0x91, 0x92, 0x93, 0x94, 0x95, 0x97, 0x98, 0x99, 0x9c, 0x9d};
      case 0x11A: return new int[] {0x86, 0x88, 0x89, 0x8a, 0x8b, 0x8c, 0x8d, 0x8e, 0x8f, 0x90, 0x91, 0x92, 0x93};
      case 0x11B: return new int[] {0x80, 0x84, 0x85, 0x88, 0x89, 0x8a, 0x8d, 0x8f, 0x90, 0x91, 0x92, 0x93, 0x94, 0x95};
      case 0x11C: return new int[] {0x80, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x8c, 0x8d, 0x8e, 0x8f, 0x91, 0x92, 0x93, 0x94};
      case 0x11D: return new int[] {0x89, 0x94, 0x95, 0x96, 0x97, 0x9b, 0x9c, 0x9d};
      case 0x11E: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x89, 0x8a, 0x8b, 0x8d, 0x91, 0x92, 0x93, 0x95, 0x98, 0x99, 0x9a, 0x9b, 0x9c, 0x9d, 0x9e};
      case 0x11F: return new int[] {0x81, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x89, 0x8b};
      case 0x200: return new int[] {0x80, 0x84, 0x8a, 0x8b};
      case 0x201: return new int[] {0x84, 0x87, 0x88, 0x8a, 0x8b, 0x8e, 0x8f, 0x90};
      case 0x202: return new int[] {0x81, 0x83, 0x84, 0x88};
      case 0x203: return new int[] {0x84, 0x86, 0x88};
      case 0x204: return new int[] {0x80, 0x81, 0x82, 0x87, 0x88, 0x89};
      case 0x205: return new int[] {0x85, 0x88, 0x89, 0x8a, 0x8b, 0x8c, 0x8d, 0x8e, 0x90, 0x91, 0x92, 0x93, 0x94, 0x95, 0x97};
      case 0x206: return new int[] {0x80, 0x83};
      case 0x207: return new int[] {0x83, 0x84, 0x86, 0x89};
      case 0x208: return new int[] {0x85, 0x86, 0x87};
      case 0x209: return new int[] {0x81, 0x83, 0x85, 0x86, 0x87, 0x8a, 0x8c, 0x8d, 0x91, 0x92, 0x93, 0x94, 0x96, 0x98};
      case 0x20A: return new int[] {0x80, 0x83, 0x84, 0x85, 0x88, 0x8a, 0x8d, 0x8f, 0x90, 0x91, 0x92, 0x93, 0x94};
      case 0x20B: return new int[] {0x82, 0x84, 0x86, 0x87, 0x88, 0x89, 0x8d, 0x90, 0x91, 0x93};
      case 0x20C: return new int[] {0x80, 0x85, 0x86, 0x87};
      case 0x20D: return new int[] {0x81, 0x84, 0x87, 0x88, 0x89, 0x8a, 0x8d};
      case 0x20E: return new int[] {0x81, 0x82, 0x83, 0x84, 0x86, 0x8a};
      case 0x20F: return new int[] {0x83, 0x89, 0x8a, 0x8c, 0x8e, 0x8f, 0x97};
      case 0x210: return new int[] {0x83};
      case 0x211: return new int[] {0x80, 0x84, 0x85, 0x86, 0x88, 0x89, 0x8a, 0x8b, 0x8d};
      case 0x212: return new int[] {0x80, 0x82, 0x83};
      case 0x213: return new int[] {0x81, 0x83, 0x84, 0x87, 0x88, 0x89, 0x8a, 0x8b, 0x8c, 0x8d, 0x8e, 0x90};
      case 0x214: return new int[] {0x83};
      case 0x216: return new int[] {0x82, 0x83, 0x84};
      case 0x217: return new int[] {0x85, 0x86, 0x87};
      case 0x218: return new int[] {0x80, 0x86, 0x87};
      case 0x21A: return new int[] {0x84, 0x85, 0x88, 0x89, 0x8a, 0x8b, 0x8c, 0x8d};
      case 0x21B: return new int[] {0x82, 0x83, 0x84, 0x89, 0x8a, 0x8b, 0x8c, 0x8d, 0x8e, 0x8f, 0x90, 0x91, 0x92, 0x93, 0x94};
      case 0x21D: return new int[] {0x81, 0x82, 0x83, 0x84, 0x85, 0x87, 0x88, 0x89, 0x8a, 0x95, 0x96, 0x97};
      case 0x220: return new int[] {0x82, 0x83, 0x86};
      case 0x221: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84};
      case 0x222: return new int[] {0x81, 0x82};
      case 0x223: return new int[] {0x82, 0x83, 0x84, 0x85, 0x87};
      case 0x224: return new int[] {0x80, 0x81, 0x83};
      case 0x225: return new int[] {0x80, 0x85, 0x8a, 0x8b, 0x8d};
      case 0x226: return new int[] {0x88, 0x89};
      case 0x227: return new int[] {0x80, 0x81, 0x82, 0x85, 0x86, 0x88, 0x89, 0x90};
      case 0x228: return new int[] {0x81, 0x86, 0x8a, 0x8c};
      case 0x229: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x85, 0x87, 0x88};
      case 0x22A: return new int[] {0x80, 0x83, 0x8a, 0x8b};
      case 0x22C: return new int[] {0x80, 0x81, 0x82, 0x83, 0x85};
      case 0x300: return new int[] {0x80, 0x82, 0x84, 0x87, 0x88};
      case 0x301: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x89};
      case 0x303: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84};
      case 0x304: return new int[] {0x81, 0x82, 0x84};
      case 0x305: return new int[] {0x80, 0x81, 0x83, 0x86};
      case 0x306: return new int[] {0x80, 0x83, 0x84, 0x89};
      case 0x307: return new int[] {0x81, 0x84, 0x86};
      case 0x308: return new int[] {0x81, 0x83, 0x84};
      case 0x309: return new int[] {0x81, 0x82, 0x84, 0x85, 0x86, 0x88, 0x89};
      case 0x30A: return new int[] {0x80, 0x81};
      case 0x30B: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87};
      case 0x30C: return new int[] {0x80, 0x81, 0x82};
      case 0x30D: return new int[] {0x80, 0x81, 0x82, 0x84, 0x87};
      case 0x30E: return new int[] {0x80, 0x81, 0x84, 0x85};
      case 0x30F: return new int[] {0x83, 0x85, 0x87, 0x89};
      case 0x310: return new int[] {0x80, 0x81, 0x84};
      case 0x311: return new int[] {0x80, 0x82, 0x83};
      case 0x312: return new int[] {0x82};
      case 0x315: return new int[] {0x80, 0x82, 0x83, 0x84, 0x85, 0x86};
      case 0x316: return new int[] {0x80, 0x81, 0x82, 0x84, 0x85, 0x86, 0x87, 0x88};
      case 0x317: return new int[] {0x80};
      case 0x318: return new int[] {0x80, 0x81};
      case 0x31A: return new int[] {0x80, 0x83, 0x84, 0x86};
      case 0x31B: return new int[] {0x80, 0x82, 0x83, 0x84, 0x85, 0x8a, 0x8b, 0x8c, 0x8d, 0x8e, 0x8f};
      case 0x31C: return new int[] {0x86, 0x88, 0x89, 0x8b, 0x8c, 0x8d, 0x8e, 0x8f, 0x90, 0x91, 0x92, 0x93, 0x95};
      case 0x31D: return new int[] {0x80, 0x85, 0x86, 0x87, 0x89, 0x8c, 0x8f};
      case 0x320: return new int[] {0x81, 0x83, 0x85, 0x87, 0x89, 0x8a, 0x8b, 0x8c, 0x95, 0x96, 0x97, 0x98, 0x99, 0x9a};
      case 0x321: return new int[] {0x84, 0x85};
      case 0x325: return new int[] {0x80, 0x81};
      case 0x326: return new int[] {0x81, 0x82, 0x83, 0x84, 0x87};
      case 0x327: return new int[] {0x80, 0x82, 0x83, 0x84, 0x87, 0x88, 0x89, 0x91};
      case 0x329: return new int[] {0x82, 0x83, 0x85, 0x86, 0x88};
      case 0x330: return new int[] {0x80, 0x81, 0x83};
      case 0x331: return new int[] {0x82};
      case 0x332: return new int[] {0x80, 0x81, 0x83, 0x84, 0x86};
      default: return new int[0];
    }
  }

  // Breakable containers (waiting_type 2) in a room, dynamic and fixed-item alike.
  // Same generator and exclusions as keyPickups.
  static int[] keyContainers(int room) {
    switch (room) {
      case 0x100: return new int[] {0x8c, 0x8d, 0x8e, 0x92, 0x93, 0x94, 0x95, 0x96};
      case 0x101: return new int[] {0x83, 0x84, 0x85, 0x86, 0x8b, 0x8d, 0x8f, 0x90, 0x91, 0x99, 0x9a, 0x9b, 0x9c};
      case 0x102: return new int[] {0x80, 0x81, 0x82, 0x84, 0x85, 0x86, 0x87};
      case 0x103: return new int[] {0x85, 0x86, 0x87, 0x88, 0x89, 0x8b, 0x8c, 0x8d, 0x8f, 0x90, 0x91};
      case 0x104: return new int[] {0x81, 0x82, 0x83, 0x85, 0x8a, 0x8b, 0x8c, 0x8d, 0x91, 0x92, 0x93};
      case 0x105: return new int[] {0x89, 0x8a, 0x90, 0x91, 0x97};
      case 0x106: return new int[] {0x82, 0x83, 0x89, 0x8c, 0x8d, 0x8e};
      case 0x107: return new int[] {0x83, 0x85, 0x86, 0x88, 0x89, 0x8a, 0x8b, 0x8c, 0x8d};
      case 0x108: return new int[] {0x80, 0x81, 0x86, 0x87, 0x88, 0x89, 0x8a};
      case 0x109: return new int[] {0x83, 0x84, 0x85};
      case 0x10A: return new int[] {0x86, 0x87, 0x88, 0x89, 0x8a, 0x8b};
      case 0x10B: return new int[] {0x83, 0x84, 0x85};
      case 0x10C: return new int[] {0x82, 0x83, 0x88, 0x8c};
      case 0x10D: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x89};
      case 0x10E: return new int[] {0x81, 0x82, 0x83, 0x84, 0x91};
      case 0x10F: return new int[] {0x85, 0x8c, 0x8f};
      case 0x111: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x89, 0x8a, 0x8c, 0x8f};
      case 0x112: return new int[] {0x81, 0x82, 0x83, 0x84, 0x94};
      case 0x113: return new int[] {0x80, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x89, 0x8a, 0x8c, 0x8d};
      case 0x117: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87, 0x88, 0x89, 0x8a, 0x8b, 0x90};
      case 0x118: return new int[] {0x83, 0x84, 0x85, 0x86, 0x8b, 0x8c};
      case 0x119: return new int[] {0x80, 0x81, 0x82};
      case 0x11A: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x85};
      case 0x11B: return new int[] {0x82, 0x86, 0x87, 0x8b};
      case 0x11D: return new int[] {0x82, 0x85, 0x86, 0x87, 0x88, 0x8a, 0x8b, 0x8c, 0x8d, 0x8e, 0x8f, 0x90, 0x91, 0x98, 0x99};
      case 0x11E: return new int[] {0x8c};
      case 0x11F: return new int[] {0x8a};
      case 0x200: return new int[] {0x81, 0x83, 0x85, 0x86, 0x87, 0x89, 0x8d};
      case 0x201: return new int[] {0x81, 0x82, 0x83, 0x85, 0x86, 0x8c};
      case 0x202: return new int[] {0x80, 0x82, 0x85, 0x86, 0x87, 0x89};
      case 0x203: return new int[] {0x82, 0x83};
      case 0x204: return new int[] {0x83, 0x84, 0x85, 0x8a};
      case 0x205: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x86, 0x87, 0x8f};
      case 0x206: return new int[] {0x81, 0x84, 0x85, 0x86, 0x87, 0x88};
      case 0x207: return new int[] {0x82, 0x85};
      case 0x208: return new int[] {0x80, 0x81, 0x82, 0x84, 0x88, 0x89, 0x8a, 0x8b, 0x8c, 0x8e};
      case 0x209: return new int[] {0x80, 0x84, 0x88, 0x89, 0x8e, 0x90, 0x95};
      case 0x20A: return new int[] {0x81, 0x82, 0x86, 0x87, 0x89, 0x8b, 0x8c, 0x8e};
      case 0x20B: return new int[] {0x83, 0x85, 0x8a, 0x8b, 0x8e, 0x8f};
      case 0x20C: return new int[] {0x81, 0x84};
      case 0x20F: return new int[] {0x81, 0x85, 0x87, 0x88};
      case 0x210: return new int[] {0x80, 0x81, 0x82};
      case 0x211: return new int[] {0x83};
      case 0x212: return new int[] {0x84, 0x85, 0x86, 0x87};
      case 0x213: return new int[] {0x80, 0x82, 0x85, 0x86, 0x8f};
      case 0x214: return new int[] {0x80, 0x81, 0x84, 0x86};
      case 0x217: return new int[] {0x80, 0x83, 0x84};
      case 0x218: return new int[] {0x81, 0x82, 0x83};
      case 0x219: return new int[] {0x80, 0x81, 0x82, 0x83};
      case 0x21A: return new int[] {0x81, 0x82, 0x83, 0x8e, 0x8f, 0x90, 0x92};
      case 0x21B: return new int[] {0x81, 0x85};
      case 0x220: return new int[] {0x80, 0x81, 0x84};
      case 0x223: return new int[] {0x86, 0x88, 0x8a};
      case 0x224: return new int[] {0x82, 0x84};
      case 0x225: return new int[] {0x81, 0x82, 0x83, 0x84, 0x86, 0x87, 0x88};
      case 0x226: return new int[] {0x80, 0x81, 0x82, 0x83, 0x84, 0x85, 0x86, 0x87};
      case 0x227: return new int[] {0x83, 0x84, 0x87, 0x8a, 0x8b, 0x8c, 0x8d};
      case 0x228: return new int[] {0x80, 0x82, 0x83, 0x84, 0x85, 0x87, 0x88, 0x89};
      case 0x22A: return new int[] {0x81, 0x82, 0x84, 0x85, 0x86, 0x88, 0x89};
      case 0x300: return new int[] {0x81, 0x85, 0x89};
      case 0x304: return new int[] {0x80, 0x83};
      case 0x306: return new int[] {0x82};
      case 0x309: return new int[] {0x87};
      case 0x30A: return new int[] {0x82, 0x89};
      case 0x30F: return new int[] {0x81, 0x8a, 0x8b, 0x8c};
      case 0x311: return new int[] {0x81};
      case 0x31C: return new int[] {0x84, 0x85, 0x94, 0x96};
      case 0x31D: return new int[] {0x81, 0x82, 0x83, 0x88, 0x8a, 0x8e};
      case 0x320: return new int[] {0x80, 0x82, 0x84, 0x86, 0x88, 0x8d, 0x90, 0x91, 0x93};
      case 0x321: return new int[] {0x82};
      case 0x327: return new int[] {0x81, 0x86, 0x8a, 0x8b, 0x8c, 0x8d, 0x8f, 0x90};
      case 0x329: return new int[] {0x80, 0x81};
      case 0x331: return new int[] {0x80, 0x81};
      default: return new int[0];
    }
  }
  // END KEY SOURCES

  /** Rooms a key may use on a doors-enabled deal: the route room rule (PC 269 use rooms
   * included) intersected with the key's accessible set, i.e. rooms reachable while the
   * key's gate or puzzle is still closed. */
  private static Set<Integer> allowedKeyRooms(DoorShuffle.Deal route, KeySpec ks,
      Set<Integer> accessible) {
    Set<Integer> allowed = new LinkedHashSet<>();
    switch (ks.itemId) {
      case 0x3B:
        // Keep the starting pickup and side trip, plus only the opening corridors on
        // the actual approach to the locked Village square.
        allowed.add(0x100);
        allowed.addAll(route.villagePath);
        for (int room : route.pathTo(0x101)) {
          if (route.mainCorridors.contains(room)) allowed.add(room);
        }
        break;
      case 0x3C: {
        // The merchant cave beyond the church is not a guaranteed pre-rescue pickup.
        List<Integer> church = route.pathTo(0x118);
        if (church.isEmpty()) throw new IllegalStateException("No route to the church");
        allowed.addAll(church);
        break;
      }
      case 0xA7: allowed.add(0x203); break; // PC 269 use room: the locked gate room.
      case 0x7B: allowed.add(0x21A); break; // PC 269 use room.
      case 0x8D: allowed.add(0x223); break; // Build B 269 Dynamite use room.
      case 0x82: {
        // Mine approach: r220 (chapter 4-1 arrival) to r225 through the mine.
        // Walk from r220 directly and ignore the shooting-range side door r22c.
        List<Integer> mine = route.pathFrom(0x220, 0x225, 0x22C);
        if (mine.isEmpty()) throw new IllegalStateException("Missing mine approach");
        allowed.addAll(mine);
        break;
      }
      case 0x74: {
        List<Integer> approach = route.pathTo(0x327);
        int start = approach.indexOf(0x326);
        if (start < 0) throw new IllegalStateException("Missing Emergency Lock approach");
        allowed.addAll(approach.subList(start + 1, approach.size()));
        break;
      }
      case 0xA3: allowed.add(0x209); break; // PC 269 use room: the Gallery (salon).
      case 0x83: allowed.add(0x30C); break; // PC 269 use room: the storage room.
      case 0x8B: allowed.add(0x11E); break; // PC 269 use room.
      case 0x6E: case 0x6F: {
        // Both grails share the approach and the same occupied pickup set.
        List<Integer> path = route.pathTo(0x211);
        int entry = path.indexOf(0x219);
        if (entry < 0) throw new IllegalStateException("Missing paired grail approach");
        allowed.addAll(path.subList(entry, path.size()));
        // The grail chambers earlier on the path keep their vetted safe slots.
        for (int[] sp : ks.safeSpots) if (path.contains(sp[0])) allowed.add(sp[0]);
        break;
      }
      default: break;
    }
    if (accessible != null) allowed.retainAll(accessible);
    return allowed;
  }

  // Both pieces must fit as one transaction. Only exchange the two real
  // rewards: the combined item is produced by the inventory, not a third drop.
  private static void placePair(Deal deal, DoorShuffle.Deal route, Set<String> occupied,
      long roll, int room, int firstSlot, int firstId, int secondId, String name) {
    if (route != null && !route.beforePuzzle(room).contains(room))
      throw new IllegalStateException("Missing approach to " + name);
    String a = room + ":" + firstSlot, b = room + ":" + (firstSlot + 1);
    if (occupied.contains(a) || occupied.contains(b))
      throw new IllegalStateException("Occupied pickup for " + name);
    occupied.add(a);
    occupied.add(b);
    boolean flip = (mix(roll) & 1L) != 0;
    for (int n = 0; n < 2; n++) {
      int id = ((n == 0) != flip) ? firstId : secondId;
      OverrideEntry reward = new OverrideEntry("ITA", room, firstSlot + n, id, 1,
          (id == firstId ? "Left " : "Right ") + name + " half");
      deal.itaOverrides.add(reward);
      deal.pairedRewards.add(reward);
    }
  }

  static int freePickupCount(int room) {
    return floorSupplies(room).length;
  }

  static Deal generate(long seed, Options opts) {
    return generate(seed, opts, null);
  }

  static Deal generate(long seed, Options opts, File discFiles) {
    return generate(seed, opts, discFiles, null);
  }

  static Deal generate(long seed, Options opts, File discFiles, DoorShuffle.Deal route) {
    if (route != null && !route.proven) throw new IllegalArgumentException("Invalid door route");
    Options o = opts != null ? opts : new Options();
    Deal d = new Deal();
    d.pcLoot = o.pcLoot;
    d.pcLootRatio = Math.max(0, Math.min(20, o.pcLootRatio));
    d.pcLootMoney = Math.max(0, Math.min(20, o.pcLootMoney));
    d.randomizeKeyItems = o.randomizeKeyItems || route != null;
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
    if (d.randomizeKeyItems) {
      for (int k = 0; k < KEY_SPECS.length; k++) {
        KeySpec ks = KEY_SPECS[k];
        String origKey = ks.origRoom + ":" + ks.origArea;
        usedIta.add(origKey);

        Set<Integer> accessible = null;
        if (route != null) {
          switch (ks.itemId) {
            case 0x3B: accessible = route.beforeGate(0x101, 25); break;
            case 0x3C: accessible = route.beforeGate(0x118, 4); break;
            case 0x8B:
              accessible = new HashSet<>(route.beforeGate(0x11E, 1));
              // Build B 269: the Old Key's use room overrides its general pool.
              accessible.retainAll(java.util.Collections.singleton(0x11E));
              break;
            case 0xA7: accessible = route.beforeGate(0x203, 1); break;
            case 0xA3: accessible = route.beforePuzzle(0x209); break;
            case 0x7B:
              accessible = route.beforePuzzle(0x21A);
              accessible = new HashSet<>(accessible);
              accessible.retainAll(route.pathTo(0x21A));
              break;
            case 0x82: accessible = route.beforePuzzle(0x225); break;
            case 0x8D: accessible = route.beforePuzzle(0x223); break;
            case 0x83:
              accessible = route.beforePuzzle(0x30C);
              accessible = new HashSet<>(accessible);
              accessible.retainAll(route.pathTo(0x30C));
              break;
            case 0x74: accessible = route.beforePuzzle(0x327); break;
            case 0x6E: case 0x6F: accessible = route.beforeGate(0x211, 0); break;
          }
        }
        // Doors-enabled deals use the whole allowed room set as enemy carriers too; a
        // doors-off deal keeps the original per-key carrier rooms.
        Set<Integer> allowed = route != null ? allowedKeyRooms(route, ks, accessible) : null;
        boolean placedOnEnemy = false;
        int[] gateCarriers = ks.enemyRooms;
        if (route != null && ks.itemId == 0x3C) gateCarriers = new int[]{0x101,0x103,0x107,0x10A,0x111,0x11A};
        if (route != null && ks.itemId == 0xA7) gateCarriers = new int[]{0x207,0x20F,0x218,0x103,0x107,0x10A};
        int[] enemyRooms = gateCarriers;
        if (route != null) {
          enemyRooms = new int[allowed.size()];
          int ni = 0;
          for (int room : allowed) enemyRooms[ni++] = room;
        }
        if (o.enemiesDropKeyItems && enemyRooms.length > 0
            && Math.floorMod(mix(seed * 0x9E3779B1L + (k + 700) * 0x85EBCA6BL), 3) == 0) {
          int start = Math.floorMod(mix(seed + k * 97L + 701), enemyRooms.length);
          for (int offset=0; offset<enemyRooms.length; offset++) {
            int erm = enemyRooms[(start + offset) % enemyRooms.length];
            if (accessible != null && !accessible.contains(erm)) continue;
            List<Integer> live = liveByRoom.get(erm);
            if (live == null) continue;
            List<Integer> cands = new ArrayList<>();
            for (int slot : live) {
              if (!usedDrop.contains(erm + ":" + slot)) cands.add(slot);
            }
            if (cands.isEmpty()) continue;
            int eslNo = cands.get((int) Math.floorMod(mix(seed * 0x9E3779B1L + (k + 750) * 0x85EBCA6BL), cands.size()));
            String dk = erm + ":" + eslNo;
            if (usedDrop.add(dk)) {
              int[] repl = KEY_REPLACEMENT_SUPPLIES[(int) Math.floorMod(mix(seed + k * 97L), KEY_REPLACEMENT_SUPPLIES.length)];
              replaceOriginal(d, ks, repl);
              d.enemyOverrides.add(new OverrideEntry("DROP", erm, eslNo, ks.itemId, 1, ks.name));
              d.keySpoiler.add(String.format(Locale.ROOT, "  - %s (0x%02X): moved from r%03x[0x%02x] -> r%03x enemy 0x%02x",
                  ks.name, ks.itemId, ks.origRoom, ks.origArea, erm, eslNo));
              placedOnEnemy = true;
              break;
            }
          }
        }
        if (placedOnEnemy) continue;

        List<int[]> avail = new ArrayList<>();
        if (route != null) {
          // Owner rule (2026-12-27): inside the per-key allowed rooms every obtainable item
          // source may carry the key — loose floor/script-triggered/shoot-down/dropped
          // pickups, breakable containers, the vetted safe spots and fixed special slots.
          // Enemy-held items join through the DROP path above when the option is on.
          Set<String> candidates = new HashSet<>(usedIta);
          for (int[] sp : ks.safeSpots) {
            if (ks.itemId == 0x8D && o.pcLoot && sp[0] != 0x220 && sp[0] != 0x223) continue;
            if (allowed.contains(sp[0]) && candidates.add(sp[0] + ":" + sp[1]))
              avail.add(new int[] {sp[0], sp[1]});
          }
          if (ks.itemId == 0x3C && allowed.contains(0x100) && candidates.add(0x100 + ":" + 0x81))
            avail.add(new int[] {0x100, 0x81});
          if ((ks.itemId == 0x6E || ks.itemId == 0x6F) && allowed.contains(0x219)
              && candidates.add(0x219 + ":" + 0x84))
            avail.add(new int[] {0x219, 0x84});
          for (int room : allowed) {
            for (int index : keyPickups(room)) {
              if (candidates.add(room + ":" + index)) avail.add(new int[] {room, index});
            }
            for (int index : keyContainers(room)) {
              if (candidates.add(room + ":" + index)) avail.add(new int[] {room, index});
            }
          }
          // Build B method 270 chooses a room before choosing a pickup.
          List<Integer> rooms = new ArrayList<>();
          for (int[] spot : avail) if (!rooms.contains(spot[0])) rooms.add(spot[0]);
          if (rooms.isEmpty()) throw new IllegalStateException("No pickup for " + ks.name);
          int target = rooms.get((int) Math.floorMod(mix(seed + 1301L * k), rooms.size()));
          avail.removeIf(spot -> spot[0] != target);
        } else {
          for (int[] sp : ks.safeSpots) {
            if (ks.itemId == 0x8D && o.pcLoot && sp[0] != 0x220 && sp[0] != 0x223) continue;
            if (!usedIta.contains(sp[0] + ":" + sp[1])) avail.add(sp);
          }
        }
        if (avail.isEmpty()) continue;
        int[] chosen = avail.get((int) Math.floorMod(mix(seed * 0x9E3779B1L + (k + 500) * 0x85EBCA6BL), avail.size()));
        usedIta.add(chosen[0] + ":" + chosen[1]);
        int[] repl = KEY_REPLACEMENT_SUPPLIES[(int) Math.floorMod(mix(seed + k * 97L), KEY_REPLACEMENT_SUPPLIES.length)];
        replaceOriginal(d, ks, repl);
        d.itaOverrides.add(new OverrideEntry("ITA", chosen[0], chosen[1], ks.itemId, 1, ks.name));
        d.keySpoiler.add(String.format(Locale.ROOT, "  - %s (0x%02X): moved from r%03x[0x%02x] -> r%03x[0x%02x]",
            ks.name, ks.itemId, ks.origRoom, ks.origArea, chosen[0], chosen[1]));
      }
    }

    if (d.randomizeKeyItems && (route != null || d.pcLoot)) {
      // Build B 260/269: both members share the use room. The Valley box
      // callbacks, hedge-maze ambush flag (0x81) and displays (0x97/0x8C)
      // belong to the locations, so don't move the events or change their flags.
      placePair(d, route, usedIta, seed ^ 0x104A4L, 0x104, 0x8F, 0xA4, 0xA5, "emblem");
      placePair(d, route, usedIta, seed ^ 0x20B69L, 0x20B, 0x80, 0x69, 0x3A, "moonstone");
      // Ashley needs the tablet before the sliding puzzle. Never select the crest display.
      // US r20d drawer event 0x15 moves the model by area, not item ID.
      // All three slots displace one Velvet Blue, restored at the original tablet.
      int[] tabletSlots = {0x80,0x82,0x8B};
      int tabletSlot = tabletSlots[Math.floorMod(mix(seed ^ 0x20D1DL),tabletSlots.length)];
      if (!usedIta.add(0x20D + ":" + tabletSlot) || !usedIta.add(0x20E + ":" + 0x89))
        throw new IllegalStateException("Occupied tablet pickup");
      d.itaOverrides.add(new OverrideEntry("ITA", 0x20D, tabletSlot, 0x1D, 1, "Ashley's Stone Tablet"));
      d.itaOverrides.add(new OverrideEntry("ITA", 0x20E, 0x89, 0x57, 1, "Velvet Blue"));
      d.pairedRewards.add(d.itaOverrides.get(d.itaOverrides.size()-2));
      // Keep both statue events in order. Only the inventory rewards trade places.
      boolean swapAshley = (mix(seed ^ 0x20E39L) & 1L) != 0;
      for (int slot : new int[]{0x80,0x85}) {
        if (!usedIta.add(0x20E + ":" + slot)) throw new IllegalStateException("Occupied statue reward");
        int rewardId = ((slot == 0x80) != swapAshley) ? 0x0F : 0x39;
        OverrideEntry statue = new OverrideEntry("ITA", 0x20E, slot, rewardId, 1,
            rewardId == 0x0F ? "Salazar Family Insignia" : "Serpent Ornament");
        d.itaOverrides.add(statue);
        d.pairedRewards.add(statue);
      }
      // The picture callback waits for area 0x80. Leave an inventory-independent
      // reward there when moving the key; never substitute case ammunition.
      // PC 269 use room: the Prison (dungeon) Key is placed at r201's picture slot.
      if (route != null && !route.beforePuzzle(0x201).contains(0x201))
        throw new IllegalStateException("Missing prison approach");
      int prisonRoom = 0x201, prisonSlot = 0x80;
      if (!usedIta.add(prisonRoom + ":" + prisonSlot)) throw new IllegalStateException("Occupied Prison Key slot");
      OverrideEntry prisonKey = new OverrideEntry("ITA", prisonRoom, prisonSlot, 0xC3, 1, "Prison Key");
      d.itaOverrides.add(prisonKey);
      d.pairedRewards.add(prisonKey);
      // r308 consumes the Freezer card and issues the Waste Disposal card itself.
      // Leave a collectible on the lab terminal so its pickup flag still starts the encounter.
      List<Integer> freezer = new ArrayList<>();
      freezer.add(0x80);
      Set<Integer> approach = route == null ? null : route.beforeGate(0x306, 4);
      if (approach != null && !approach.contains(0x307))
        throw new IllegalStateException("Missing lab approach");
      if (approach == null || approach.contains(0x305)) {
        for (int slot : new int[]{0x84, 0x85})
          if (!usedIta.contains(0x305 + ":" + slot)) freezer.add(slot);
      }
      int cardSlot = freezer.get(Math.floorMod(mix(seed ^ 0x30784L), freezer.size()));
      int cardRoom = cardSlot == 0x80 ? 0x307 : 0x305;
      if (!usedIta.add(0x307 + ":" + 0x80)) throw new IllegalStateException("Occupied terminal");
      if (cardRoom == 0x305) {
        usedIta.add(cardRoom + ":" + cardSlot);
        d.itaOverrides.add(new OverrideEntry("ITA", 0x307, 0x80, 0x56, 1, "Terminal Spinel"));
      }
      OverrideEntry card = new OverrideEntry("ITA", cardRoom, cardSlot, 0x84, 1, "Freezer Card Key");
      d.itaOverrides.add(card); d.pairedRewards.add(card);
      // The third crest is tied to Krauser's corpse and the timer event.
      boolean swapCrests = (mix(seed ^ 0x31C85L) & 1L) != 0;
      for (int n = 0; n < 2; n++) {
        int slot = 0x80 + n;
        if (!usedIta.add(0x31C + ":" + slot)) throw new IllegalStateException("Occupied crest pedestal");
        int crestId = ((n == 0) != swapCrests) ? 0x85 : 0x87;
        OverrideEntry crest = new OverrideEntry("ITA", 0x31C, slot, crestId, 1,
            crestId == 0x85 ? "Panther crest" : "Eagle crest");
        d.itaOverrides.add(crest);
        d.pairedRewards.add(crest);
      }
      // Keep both event-owned ITA records and their waiting numbers. Replace
      // only their reward, never the actor, event callback or location flag.
      for (int id : new int[]{0x8C, 0x3D}) {
        boolean camp = id == 0x8C;
        int source = camp ? 0x11D : 0x11F;
        int target = camp ? 0x11D : 0x10F;
        int[] slots = camp ? new int[]{0x89,0x94,0x95} : new int[]{0x81,0x84,0x89};
        if (route != null && !route.pathTo(source).contains(target))
          throw new IllegalStateException("Missing Village key approach");
        List<Integer> free = new ArrayList<>();
        for (int slot : slots) if (!usedIta.contains(target + ":" + slot)) free.add(slot);
        if (free.isEmpty() || !usedIta.add(source + ":" + 0x80))
          throw new IllegalStateException("Occupied Village event pickup");
        int slot = free.get(Math.floorMod(mix(seed ^ (id * 7919L)), free.size()));
        usedIta.add(target + ":" + slot);
        d.itaOverrides.add(new OverrideEntry("ITA", source, 0x80, 0x56, 1, "Village event Spinel"));
        OverrideEntry reward = new OverrideEntry("ITA", target, slot, id, 1, camp ? "Camp Key" : "False Eye");
        d.itaOverrides.add(reward);
        d.pairedRewards.add(reward);
      }
      // Leave Ashley's Serpent and the altar models alone.
      boolean swap = (mix(seed ^ 0x209222L) & 1L) != 0;
      for (int room : new int[]{0x209, 0x222}) {
        int slot = room == 0x209 ? 0x82 : 0x80;
        if (!usedIta.add(room + ":" + slot))
          throw new IllegalStateException("Occupied ornament chest");
        int id = ((room == 0x209) == swap) ? 0x1E : 0x1F;
        OverrideEntry reward = new OverrideEntry("ITA", room, slot, id, 1,
            id == 0x1E ? "Lion ornament" : "Goat ornament");
        d.itaOverrides.add(reward);
        d.pairedRewards.add(reward);
      }
    }
    if (route != null && d.randomizeKeyItems) {
      Map<Integer, Integer> locations = new LinkedHashMap<>();
      List<OverrideEntry> placements = new ArrayList<>(d.itaOverrides);
      placements.addAll(d.enemyOverrides);
      for (KeySpec key : KEY_SPECS) {
        for (OverrideEntry e : placements) {
          if (e.itemId == key.itemId && locations.put(e.itemId, e.room) != null)
            throw new IllegalStateException("Duplicate " + key.name);
        }
      }
      for (OverrideEntry piece : d.pairedRewards) {
        if (locations.put(piece.itemId, piece.room) != null)
          throw new IllegalStateException("Duplicate " + piece.label);
      }
      // Count the original corpse reward without emitting a second drop.
      if (locations.put(0x86, 0x31C) != null || !EnemyRooms.keep(0x31C, 0x13))
        throw new IllegalStateException("Serpent crest carrier not reserved");
      if (locations.size() != KEY_SPECS.length + 16 || !route.canCollect(locations))
        throw new IllegalStateException("A required key is blocked by another lock");
    }

    // 2. Bonus enemy weapon/treasure drops on verified live ESL slots.
    if (o.bonusEnemyWeapons && o.enemyDrops) {
      List<int[]> slots = new ArrayList<>();
      for (int room : BONUS_ROOMS) {
        if (room == 0x11A || room == 0x305 || room == 0x30B) continue; // Keys only.
        List<Integer> cands = liveByRoom.get(room);
        if (cands == null || cands.isEmpty()) continue;
        int which = (int) Math.floorMod(mix(seed * 0x9E3779B1L ^ (room * 0x85EBCA6BL)), cands.size());
        int eslNo = cands.get(which);
        if (usedDrop.contains(room + ":" + eslNo)) continue;
        slots.add(new int[] {room, eslNo});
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
    if (d.pcLoot && d.randomizeKeyItems && d.yellowHerbPct > 0) {
      // Build B 260: reserve a count after progression items, never an enemy drop.
      int[][] floor = {
        {0x100,0x82}, {0x103,0x94}, {0x105,0x80}, {0x107,0x92}, {0x109,0x82},
        {0x10A,0x84}, {0x11A,0x8A}, {0x200,0x8B}, {0x203,0x86}, {0x204,0x89},
        {0x205,0x8B}, {0x208,0x86}, {0x20C,0x87}, {0x210,0x83}, {0x211,0x84},
        {0x212,0x82}, {0x216,0x83}, {0x303,0x81}, {0x305,0x83}, {0x306,0x89},
        {0x309,0x82}, {0x30B,0x84}, {0x30E,0x81}, {0x325,0x81}, {0x327,0x82}
      };
      Map<Integer,List<Integer>> available = new LinkedHashMap<>();
      for (int[] spot : floor) {
        if (route != null && route.pathTo(spot[0]).isEmpty()) continue;
        List<Integer> slots = new ArrayList<>();
        for (int slot : floorSupplies(spot[0])) {
          if (!usedIta.contains(spot[0] + ":" + slot)) slots.add(slot);
        }
        if (!slots.contains(spot[1]) && !usedIta.contains(spot[0] + ":" + spot[1])) slots.add(spot[1]);
        if (!slots.isEmpty()) available.put(spot[0],slots);
      }
      // Build B 270 draws a room first, then a free pickup, without reusing slots.
      java.util.Random herbRoll = new java.util.Random(mix(seed ^ 0x59454C4CL));
      List<Integer> rooms = new ArrayList<>(available.keySet());
      for (int n = 0; n < d.yellowHerbPct && !rooms.isEmpty(); n++) {
        int roomIndex = herbRoll.nextInt(rooms.size());
        int room = rooms.get(roomIndex);
        List<Integer> slots = available.get(room);
        int[] spot = {room, slots.remove(herbRoll.nextInt(slots.size()))};
        if (slots.isEmpty()) rooms.remove(roomIndex);
        d.itaOverrides.add(new OverrideEntry("ITA", spot[0], spot[1], 0x1C, 1, "Yellow Herb"));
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
    // With ordinary rolls off, only progression assignments can produce DROP rows.
    c.append("items_enemy_keys=").append(!d.enemyDrops && d.randomizeKeyItems
        && !d.enemyOverrides.isEmpty() ? 1 : 0).append('\n');
    c.append("items_enemy_drops=").append(d.enemyDrops ? 1 : 0).append('\n');
    c.append("items_enemy_drop_pct=").append(d.enemyDropPct).append('\n');
    c.append("items_replace_snakes=").append(d.replaceSnakes ? 1 : 0).append('\n');
    c.append("items_bonus_start_ammo=").append(d.bonusStartAmmo ? 1 : 0).append('\n');
    c.append("items_peseta_pct=").append(d.pesetaDropPct).append('\n');
    c.append("items_ammo_scale=").append(d.ammoScalePct).append('\n');
    c.append("items_bonus_ammo_chance=").append(d.bonusAmmoChance).append('\n');
    c.append("items_yellow_herb=").append(d.pcLoot && d.randomizeKeyItems ? 0 : d.yellowHerbPct).append('\n');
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
        .append(" | Yellow Herb: ").append(d.yellowHerbPct).append(d.pcLoot && d.randomizeKeyItems ? " requested" : "%")
        .append(" | Bonus Ammo Chance: ").append(d.bonusAmmoChance).append("/5\n");
    for (OverrideEntry piece : d.pairedRewards) {
      sl.append(String.format(Locale.ROOT, "  - %s: r%03x[0x%02x]\n", piece.label, piece.room, piece.index));
    }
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
