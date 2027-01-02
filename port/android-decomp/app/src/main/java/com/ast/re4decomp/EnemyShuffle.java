package com.ast.re4decomp;

import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Offline enemy randomizer for all story rooms.
 *
 * <p>The toggles define one pool: basic Ganado families, elites and bosses. Every ordinary record
 * in a dealt room is dealt from that pool using the seed and a per-enemy appearance ratio (1 in N).
 * The source-derived EnemyRooms table decides which rooms may change at all: untouched rooms and
 * rows the scripts drive by list number keep their exact disc bytes. The whole plan is built in
 * memory across all eight story enemy lists, so the launcher can preview it without writing
 * anything, and it is refused unless every protected byte and the four-module limit still hold.
 */
final class EnemyShuffle {
  private static final String TAG = "EnemyShuffle";
  private EnemyShuffle() {}

  private static final int ENTRY = 32, ENTRIES = 256;
  private static final int LIST_BYTES = ENTRIES * ENTRY;
  private static final int MIN_BYTES = 255 * ENTRY;

  private static final int BE_FLAG = 0x00, ID = 0x01, TYPE = 0x02, SET = 0x03, FLAG = 0x04,
      HP = 0x08, ROOM = 0x18;

  static final int VILLAGE = 1 << 22, CASTLE = 1 << 23, ISLAND = 1 << 24;
  static final int SAW = 1, GARRADOR = 1 << 1, JJ = 1 << 2, SUPER = 1 << 3, VARIETY = 1 << 4,
      HELMET = 1 << 5, SHIELD = 1 << 6, PLAGA = 1 << 7, DYNAMITE = 1 << 8, MIXED = 1 << 9,
      SAFE_CABIN = 1 << 10, REGEN = 1 << 11, IRON = 1 << 12, KRAUSER = 1 << 13,
      GIGANTE = 1 << 15, ARMADURA = 1 << 16, SHARED_SET = 1 << 17,
      RESET_SET = 1 << 18, BELLA = 1 << 19, VERDUGO = 1 << 21,
      ARMADURA_DARK = 1 << 25, KRAUSER_MUTANT = 1 << 26;

  /** The nine switches that are not pool members. */
  static final int[] MODIFIER_BITS = {VARIETY, HELMET, SHIELD, PLAGA, DYNAMITE, MIXED,
      SAFE_CABIN, SHARED_SET, RESET_SET};
  static final String[] MODIFIER_NAMES = {"variety", "helmets", "shields", "plagas",
      "dynamite", "mixed", "safe-cabin", "shared-set", "reset-set"};
  static final int DEFAULT_OPTIONS = VILLAGE | CASTLE | ISLAND | SAW | JJ | GARRADOR
      | REGEN | VARIETY | SAFE_CABIN | VERDUGO;
  /** Word 2: the 15 high-confidence family variants on; medium and experimental entries off. */
  static final int NEW_DEFAULT_OPTIONS2 = 0x1FFCF;

  private static final int FLAG_SAW = 1 << 28, FLAG_BOMB = 1 << 17,
      FLAG_PLAGA = 1 << 20, FLAG_HELMET = 1 << 9, FLAG_SHIELD = 1 << 31;
  private static final int WEAPON_MASK =
      FLAG_SAW | FLAG_BOMB | (1 << 27) | (1 << 29) | (1 << 30) | (1 << 31) | (1 << 11);

  private static final int A_ID = 1, A_TYPE = 2, A_FLAG = 4, A_HP = 8, A_SET = 16;

  private static final class Member {
    final String name;
    final int bit, hp, ratio;
    final int[] ids, types;
    final int flag;
    final boolean massive, basic;
    Member(String name, int bit, int[] ids, int[] types, int flag, int hp, int ratio,
        boolean massive, boolean basic) {
      this.name = name; this.bit = bit; this.ids = ids; this.types = types;
      this.flag = flag; this.hp = hp; this.ratio = ratio;
      this.massive = massive; this.basic = basic;
    }
    boolean counted() {
      for (int id : ids) if (id < 0x10 || id > 0x20) return false;
      return true;
    }
  }

  /** Three basic families, eight elites and five bosses. The first three are the fallback pool. */
  private static final Member[] POOL = {
    new Member("Village Ganado", VILLAGE, new int[] {0x12, 0x13},
        new int[] {0, 1, 3}, 0, 700, 2, false, true),
    new Member("Castle Zealot", CASTLE, new int[] {0x1B, 0x1C},
        new int[] {7, 8, 9}, 0, 1000, 2, false, true),
    new Member("Island Soldier", ISLAND, new int[] {0x1D},
        new int[] {14, 15, 16, 17, 18, 19, 20, 21}, 0, 1000, 2, false, true),
    new Member("Dr. Salvador", SAW, new int[] {0x12, 0x13, 0x15, 0x16, 0x17},
        new int[] {3, 4}, FLAG_SAW, 1200, 12, false, false),
    new Member("JJ", JJ, new int[] {0x1D}, new int[] {2}, 0, 1000, 2, false, false),
    new Member("Garrador", GARRADOR, new int[] {0x1B}, new int[] {10}, 0, 1200, 8, false, false),
    new Member("Bella Sisters", BELLA, new int[] {0x16}, new int[] {11, 12},
        FLAG_SAW, 1200, 12, false, false),
    new Member("Regenerator", REGEN, new int[] {0x36}, new int[] {0, 1},
        0, 1000, 8, false, false),
    new Member("Iron Maiden", IRON, new int[] {0x36}, new int[] {2, 3},
        0, 1000, 12, false, false),
    new Member("Armadura (white/grey)", ARMADURA, new int[] {0x3C}, new int[] {0, 1},
        0, 1000, 8, false, false),
    new Member("Krauser (human)", KRAUSER, new int[] {0x39}, new int[] {0, 1},
        0, 3000, 12, false, false),
    new Member("El Gigante", GIGANTE, new int[] {0x2B}, new int[] {0, 1, 2, 3},
        0, 4000, 12, true, false),
    new Member("Super Salvador", SUPER, new int[] {0x20}, new int[] {22},
        FLAG_SAW, 3000, 8, false, false),
    new Member("Verdugo", VERDUGO, new int[] {0x2C}, new int[] {0},
        0, 3000, 12, false, false),
    // New variants are appended so the ratio steppers keep their old positions.
    new Member("Armadura (black)", ARMADURA_DARK, new int[] {0x3C}, new int[] {2, 3},
        0, 1000, 8, false, false),
    new Member("Krauser (mutated)", KRAUSER_MUTANT, new int[] {0x39}, new int[] {2},
        0, 3000, 12, false, false),
    // Word 2, family looks and weapons. Ratio 0 means the player must raise the stepper.
    new Member("Sickle woman (hat)", 1 << 0, new int[] {0x16}, new int[] {11, 12},
        0, 1200, 8, false, false),
    new Member("Torch villager (hat)", 1 << 1, new int[] {0x12, 0x13}, new int[] {0, 1, 3},
        0, 1000, 8, false, false),
    new Member("Axe villager (hat)", 1 << 2, new int[] {0x12, 0x13}, new int[] {0, 1, 3, 4},
        0, 1000, 8, false, false),
    new Member("Hoe villager (hat)", 1 << 3, new int[] {0x10, 0x12}, new int[] {0, 1, 3, 4},
        0, 1000, 8, false, false),
    new Member("Bowgun villager (hat)", 1 << 4, new int[] {0x13, 0x17}, new int[] {0, 1, 3},
        0, 1000, 0, false, false),
    new Member("Knife villager (hat)", 1 << 5, new int[] {0x15, 0x16}, new int[] {3, 4, 11, 12},
        0, 1200, 0, false, false),
    new Member("Throwing scythe zealot (helmet)", 1 << 6, new int[] {0x1B, 0x1C},
        new int[] {7}, 0, 1200, 8, false, false),
    new Member("Rocket zealot (helmet)", 1 << 7, new int[] {0x1A}, new int[] {7, 8, 9},
        0, 1200, 8, false, false),
    new Member("Shield zealot (helmet)", 1 << 8, new int[] {0x1B, 0x1C},
        new int[] {7}, 0, 1000, 8, false, false),
    new Member("Torch zealot (helmet)", 1 << 9, new int[] {0x1B, 0x1C},
        new int[] {7}, 0, 1000, 8, false, false),
    new Member("Mace zealot (helmet)", 1 << 10, new int[] {0x1B, 0x1C},
        new int[] {7}, 0, 1000, 8, false, false),
    new Member("Bowgun zealot (helmet)", 1 << 11, new int[] {0x1A}, new int[] {7, 8, 9},
        0, 1000, 8, false, false),
    new Member("Stun-rod soldier (guard)", 1 << 12, new int[] {0x1D},
        new int[] {14, 15, 16, 17, 18, 19, 20, 21}, 0, 1000, 8, false, false),
    new Member("Hammer soldier (guard)", 1 << 13, new int[] {0x1D},
        new int[] {14, 15, 16, 17, 18, 19, 20, 21}, 0, 1000, 8, false, false),
    new Member("Axe soldier (guard)", 1 << 14, new int[] {0x1D},
        new int[] {14, 15, 16, 17, 18, 19, 20, 21}, 0, 1000, 8, false, false),
    new Member("Rocket soldier (guard)", 1 << 15, new int[] {0x1D},
        new int[] {14, 15, 16, 17, 18, 19, 20, 21}, 0, 1000, 8, false, false),
    new Member("Mace soldier (guard)", 1 << 16, new int[] {0x1D},
        new int[] {14, 15, 16, 17, 18, 19, 20, 21}, 0, 1000, 8, false, false),
    new Member("Tall gas-mask hammer (guard)", 1 << 17, new int[] {0x1E},
        new int[] {23, 25}, 0, 1000, 0, false, false),
    new Member("Tall End of Century hammer (guard)", 1 << 18, new int[] {0x1F},
        new int[] {24}, 0, 1000, 0, false, false),
    // Experimental, off by default, OPEN rooms only.
    new Member("Novistador (experimental)", 1 << 19, new int[] {0x2D}, new int[] {0, 2},
        0, 800, 0, false, false),
    new Member("Mendez boss (experimental)", 1 << 20, new int[] {0x35}, new int[] {0},
        0, 4000, 0, true, false),
    // Phase 2 PC enemy expansion (off by default, opt-in via Enemies Settings).
    new Member("Colmillos Dog", 1 << 21, new int[] {0x22}, new int[] {0, 1},
        0, 600, 0, false, false),
    new Member("Spider Plaga", 1 << 22, new int[] {0x25}, new int[] {0, 1},
        0, 500, 0, false, false),
    new Member("Saddler boss (experimental)", 1 << 23, new int[] {0x3F}, new int[] {0},
        0, 4000, 0, true, false),
  };

  /** What the launcher draws: a checkbox and a 1-in-N stepper for each pool entry. */
  static final String[] POOL_NAMES = new String[POOL.length];
  static final int[] POOL_BITS = new int[POOL.length];
  static final int[] DEFAULT_RATIOS = new int[POOL.length];
  static final int[] RATIO_STEPS = {0, 2, 4, 8, 12, 20};
  static {
    for (int i = 0; i < POOL.length; i++) {
      POOL_NAMES[i] = POOL[i].name;
      POOL_BITS[i] = POOL[i].bit;
      DEFAULT_RATIOS[i] = POOL[i].ratio;
    }
  }

  /**
   * A forced weapon plus the head-armour bit for the appended family variants. Bit 9 is not a
   * weapon, so it composes with exactly one weapon bit. The last two entries have no forced flag.
   */
  private static final int FORCE_WEAPON_CLEAR =
      WEAPON_MASK | (1 << 14) | (1 << 15) | (1 << 26) | (1 << 13);
  private static final int[] FORCE_WEAPON = new int[POOL.length];
  static {
    int[] forced = {1 << 27, 1 << 11, 1 << 29, 1 << 31, 1 << 15, 1 << 14,
                    1 << 26, 1 << 30, 1 << 31, 1 << 11, 1 << 29, 1 << 15,
                    1 << 26, 1 << 11, 1 << 27, 1 << 30, 1 << 29, 1 << 11, 1 << 11};
    for (int i = 0; i < forced.length; i++) FORCE_WEAPON[16 + i] = forced[i] | FLAG_HELMET;
  }

  private static final Map<Integer, int[]> TYPES = new LinkedHashMap<>();
  static {
    for (Member m : POOL) for (int id : m.ids) {
      Set<Integer> all = new LinkedHashSet<>();
      int[] old = TYPES.get(id);
      if (old != null) for (int v : old) all.add(v);
      for (int v : m.types) all.add(v);
      int[] merged = new int[all.size()];
      int at = 0;
      for (int v : all) merged[at++] = v;
      TYPES.put(id, merged);
    }
    TYPES.put(0x21, new int[] {0, 1});
    TYPES.put(0x23, new int[] {0});
    TYPES.put(0x26, new int[] {0, 1});
    TYPES.put(0x28, new int[] {0, 1});
    TYPES.put(0x2A, new int[] {0, 2});
    TYPES.put(0x2B, new int[] {0, 1, 2, 3});
    TYPES.put(0x39, new int[] {0, 1, 2});
  }

  /** The eight story enemy lists, in the order stage.cpp asks for them. */
  /** Models whose joint counts exhaust a room's parts pool when several are loaded together. */
  private static final Set<Integer> HEAVY_IDS =
      new LinkedHashSet<>(Arrays.asList(0x2B, 0x36, 0x39, 0x3C, 0x35));
  // Patch 0282 doubles the parts pool while a dealt list is active, so two distinct heavy model
  // families may share a room. El Gigante stays capped separately by massiveUsed.
  private static final int MAX_HEAVY = 2;

  private static final String[] LISTS = {
      "etc/emleon00.esl", "etc/emleon01.esl", "etc/emleon02.esl", "etc/emleon03.esl",
      "etc/emleon04.esl", "etc/emleon05.esl", "etc/emleon06.esl", "etc/emleon07.esl"};

  static final class Result {
    boolean ok;
    String message = "";
  }

  private static final class ListPlan {
    String name;
    byte[] out;
    int[] allowed;
  }

  private static final class Plan {
    final List<ListPlan> lists = new ArrayList<>();
    final Set<String> silent = new LinkedHashSet<>();
    final StringBuilder detail = new StringBuilder();
    final Map<Integer, Map<Integer, Integer>> poolChoices = new LinkedHashMap<>();
    final StringBuilder soundPlanRows = new StringBuilder();
    EnemySoundPlanner soundPlanner;
    String soundPlan;
    String soundError;
    String report;
    String error;
  }

  private static int u8(byte[] b, int at) { return b[at] & 0xFF; }
  private static int u16(byte[] b, int at) { return (u8(b, at) << 8) | u8(b, at + 1); }
  private static int u32(byte[] b, int at) {
    return (u8(b, at) << 24) | (u8(b, at + 1) << 16) | (u8(b, at + 2) << 8) | u8(b, at + 3);
  }
  private static void putU8(byte[] b, int at, int v) { b[at] = (byte) v; }
  private static void putU16(byte[] b, int at, int v) {
    b[at] = (byte) (v >>> 8); b[at + 1] = (byte) v;
  }
  private static void putU32(byte[] b, int at, int v) {
    b[at] = (byte) (v >>> 24); b[at + 1] = (byte) (v >>> 16);
    b[at + 2] = (byte) (v >>> 8); b[at + 3] = (byte) v;
  }
  private static void allow(int[] allowed, int no, int bits) { allowed[no] |= bits; }

  private static long mix(long x) {
    x ^= x >>> 33; x *= 0xFF51AFD7ED558CCDL; x ^= x >>> 33;
    return x;
  }

  private static int hash(long seed, int room, int no, int salt) {
    return (int) Math.floorMod(mix(seed * 0x9E3779B1L + ((long) room << 40)
        + ((long) no << 18) + salt * 0x85EBCA6BL), (1L << 40));
  }

  private static String moduleName(int id) { return String.format(Locale.ROOT, "em%02x", id); }

  private static File outDir(File dataRoot) { return new File(dataRoot, "randomizer/enemies"); }
  private static File marker(File dataRoot) { return new File(outDir(dataRoot), "active"); }
  private static File logFile(File dataRoot) { return new File(outDir(dataRoot), "enemies.txt"); }
  private static File debugFile(File dataRoot) {
    return new File(outDir(dataRoot), "room-debug.txt");
  }
  static File configFile(File dataRoot) {
    return new File(new File(dataRoot, "randomizer"), "config.txt");
  }
  static File seedLogFile(File dataRoot) {
    return new File(new File(dataRoot, "randomizer"), "seedlog.txt");
  }
  /** Settings tinkering lives outside the enemies folder so "Turn off" does not erase the trace. */
  private static File settingsLog(File dataRoot) {
    return new File(new File(dataRoot, "randomizer"), "settings-debug.txt");
  }

  /**
   * PC-parity enemy settings adapted from Rnd_April_11_B Profiles/PC/{Default,Normal,Hard}.
   * Written to randomizer/config.txt so both the offline dealer and C++ engine hooks share them.
   */
  static final class PcSettings {
    String preset = "default";
    boolean randomHp = true;
    int hpRangeMode = 0; // 0=Normal (70..135%), 1=Low (50..100%), 2=High (100..200%)
    int progressiveHpPct = 25;
    boolean safeCabin = false;
    boolean safeBingo = true;
    boolean eggSurprise = false;
    boolean bouncyGrenades = false;
    int bouncyGrenadeFuseSeconds = 5;
    boolean enemySoundExperiment = false;
    int plagaPct = 5;
    int helmetPct = 1;
    int shieldPct = 7;
    int plagaHpMultPct = 150;  // PC plagaHealthTrackBox: 150% (1.5x) or 200% (2x)
    int shieldHpMultPct = 200; // PC shieldResTrackBar: 200% (2x) or 300% (3x)
    boolean enableMerchant = true;
    boolean enableBriefcase = true;
    boolean enableItems = true;
    boolean enableDoors = false;
    boolean enableWeapons = true;
    BriefcaseShuffle.Options briefcase = new BriefcaseShuffle.Options();
    MerchantShuffle.Options merchant = new MerchantShuffle.Options();
    ItemShuffle.Options items = new ItemShuffle.Options();
    DoorShuffle.Options doors = new DoorShuffle.Options();
    WeaponStatsShuffle.Options weapons = new WeaponStatsShuffle.Options();

    /** Replace the complete PC settings set while leaving separate enemy-pool preferences alone. */
    void copyFrom(PcSettings s) {
      if (s == null || s == this) return;
      preset = s.preset;
      randomHp = s.randomHp;
      hpRangeMode = s.hpRangeMode;
      progressiveHpPct = s.progressiveHpPct;
      safeCabin = s.safeCabin;
      safeBingo = s.safeBingo;
      eggSurprise = s.eggSurprise;
      bouncyGrenades = s.bouncyGrenades;
      bouncyGrenadeFuseSeconds = s.bouncyGrenadeFuseSeconds;
      enemySoundExperiment = s.enemySoundExperiment;
      plagaPct = s.plagaPct;
      helmetPct = s.helmetPct;
      shieldPct = s.shieldPct;
      plagaHpMultPct = s.plagaHpMultPct;
      shieldHpMultPct = s.shieldHpMultPct;
      enableMerchant = s.enableMerchant;
      enableBriefcase = s.enableBriefcase;
      enableItems = s.enableItems;
      enableDoors = s.enableDoors;
      enableWeapons = s.enableWeapons;

      briefcase.enabled = s.briefcase.enabled;
      briefcase.caseMode = s.briefcase.caseMode;
      briefcase.twoWeapons = s.briefcase.twoWeapons;
      briefcase.weaponChance = s.briefcase.weaponChance;
      briefcase.ghRatio = s.briefcase.ghRatio;
      briefcase.randomPesetas = s.briefcase.randomPesetas;
      briefcase.preventSameKind = s.briefcase.preventSameKind;
      briefcase.forceHandgun = s.briefcase.forceHandgun;
      briefcase.kindMask = s.briefcase.kindMask;
      briefcase.weaponMask = s.briefcase.weaponMask;
      briefcase.eggSurprise = s.briefcase.eggSurprise;

      merchant.enabled = s.merchant.enabled;
      merchant.priceMinPct = s.merchant.priceMinPct;
      merchant.priceMaxPct = s.merchant.priceMaxPct;
      merchant.tuneMinPct = s.merchant.tuneMinPct;
      merchant.tuneMaxPct = s.merchant.tuneMaxPct;
      merchant.weaponPriceMode = s.merchant.weaponPriceMode;
      merchant.casePriceMode = s.merchant.casePriceMode;
      merchant.itemPriceMode = s.merchant.itemPriceMode;
      merchant.upgradePriceMode = s.merchant.upgradePriceMode;
      merchant.newStockChance = s.merchant.newStockChance;
      merchant.earlyTune = s.merchant.earlyTune;
      merchant.fullShop = s.merchant.fullShop;
      merchant.shuffleStock = s.merchant.shuffleStock;
      merchant.replaceStock = s.merchant.replaceStock;
      merchant.priceWeapons = s.merchant.priceWeapons;
      merchant.priceCases = s.merchant.priceCases;
      merchant.priceItems = s.merchant.priceItems;
      merchant.priceUpgrades = s.merchant.priceUpgrades;
      merchant.bonusStockCount = s.merchant.bonusStockCount;

      items.enabled = s.items.enabled;
      items.pcLoot = s.items.pcLoot;
      items.pcLootRatio = s.items.pcLootRatio;
      items.pcLootMoney = s.items.pcLootMoney;
      items.randomizeKeyItems = s.items.randomizeKeyItems;
      items.enemiesDropKeyItems = s.items.enemiesDropKeyItems;
      items.enemyDrops = s.items.enemyDrops;
      items.enemyDropPct = s.items.enemyDropPct;
      items.replaceSnakes = s.items.replaceSnakes;
      items.bonusEnemyWeapons = s.items.bonusEnemyWeapons;
      items.bonusStartAmmo = s.items.bonusStartAmmo;
      items.bonusAmmoChance = s.items.bonusAmmoChance;
      items.yellowHerbPct = s.items.yellowHerbPct;
      items.pesetaMax = s.items.pesetaMax;
      items.ammoMax = s.items.ammoMax.clone();
      items.pesetaDropPct = s.items.pesetaDropPct;
      items.ammoScalePct = s.items.ammoScalePct;

      doors.enabled = s.doors.enabled;
      doors.sameStageOnly = s.doors.sameStageOnly;
      doors.minimumRooms = s.doors.minimumRooms;
      doors.straightPaths = s.doors.straightPaths;

      weapons.enabled = s.weapons.enabled;
      weapons.randPower = s.weapons.randPower;
      weapons.powerInc = s.weapons.powerInc;
      weapons.randCap = s.weapons.randCap;
      weapons.capInc = s.weapons.capInc;
      weapons.randSpeed = s.weapons.randSpeed;
      weapons.randReload = s.weapons.randReload;
      weapons.motionExperiment = s.weapons.motionExperiment;
      weapons.knifeMultPct = s.weapons.knifeMultPct;
      weapons.ammoStack250 = s.weapons.ammoStack250;
      weapons.grenadeStack = s.weapons.grenadeStack;
      weapons.leonHpMode = s.weapons.leonHpMode;
      weapons.ashleyHpMode = s.weapons.ashleyHpMode;
    }

    /** A deep, immutable-by-convention snapshot for the background deal worker. */
    PcSettings snapshot() {
      PcSettings copy = new PcSettings();
      copy.copyFrom(this);
      return copy;
    }

    static PcSettings presetDefault() {
      return new PcSettings();
    }

    static PcSettings presetNormal() {
      PcSettings s = new PcSettings();
      s.preset = "normal";
      s.randomHp = true;
      s.progressiveHpPct = 25;
      s.safeCabin = false;
      s.safeBingo = true;
      s.plagaPct = 5;
      s.helmetPct = 1;
      s.shieldPct = 7;
      s.merchant.priceMinPct = 60;
      s.merchant.priceMaxPct = 160;
      s.merchant.tuneMinPct = 60;
      s.merchant.tuneMaxPct = 160;
      return s;
    }

    static PcSettings presetHard() {
      PcSettings s = new PcSettings();
      s.preset = "hard";
      s.randomHp = true;
      s.progressiveHpPct = 40;
      s.safeCabin = true;
      s.safeBingo = true;
      s.plagaPct = 10;
      s.helmetPct = 3;
      s.shieldPct = 12;
      s.plagaHpMultPct = 200;
      s.shieldHpMultPct = 300;
      s.briefcase.twoWeapons = false;
      s.merchant.priceMinPct = 110;
      s.merchant.priceMaxPct = 220;
      s.merchant.tuneMinPct = 110;
      s.merchant.tuneMaxPct = 220;
      s.items.enemyDropPct = 45;
      s.items.pesetaDropPct = 45;
      s.items.pcLootRatio = 12;
      s.weapons.powerInc = 0;
      s.weapons.capInc = 0;
      s.weapons.leonHpMode = 2; // Low 720
      return s;
    }
  }

  static void logSetting(File dataRoot, String what) {
    if (dataRoot == null) return;
    try {
      File f = settingsLog(dataRoot);
      f.getParentFile().mkdirs();
      try (RandomAccessFile r = new RandomAccessFile(f, "rw")) {
        r.seek(r.length());
        r.write((System.currentTimeMillis() + " " + what + "\n").getBytes(StandardCharsets.UTF_8));
      }
    } catch (IOException ex) {
      Log.w(TAG, "could not write settings-debug.txt: " + ex.getMessage());
    }
  }

  private static String hexList(int[] ids) {
    StringBuilder b = new StringBuilder("{");
    for (int i = 0; i < ids.length; i++) {
      if (i > 0) b.append(',');
      b.append("0x").append(Integer.toHexString(ids[i]));
    }
    return b.append('}').toString();
  }

  /** Members 0-15 live in the original options word; appended members use the second word. */
  private static int optionWord(int options, int options2, int i) {
    return i < 16 ? options : options2;
  }

  private static String roomRows(int room, boolean spawn) {
    StringBuilder b = new StringBuilder("{");
    boolean first = true;
    for (int no = 0; no < ENTRIES; no++) {
      boolean hit = spawn ? EnemyRooms.spawn(room, no) : EnemyRooms.keep(room, no);
      if (!hit) continue;
      if (!first) b.append(',');
      first = false;
      b.append("0x").append(Integer.toHexString(no));
    }
    return b.append('}').toString();
  }

  private static int[] reservedIds(int room) {
    Set<Integer> ids = new LinkedHashSet<>();
    for (int id : EnemyRooms.forced(room)) ids.add(id);
    if (room == 0x100) ids.add(0x12);                    // hand-made officer-killer
    if (room == 0x101) { ids.add(0x15); ids.add(0x26); } // event archives
    if (room == 0x103) ids.add(0x12);                    // corpse models
    int[] out = new int[ids.size()];
    int at = 0;
    for (int id : ids) out[at++] = id;
    return out;
  }

  /** Active modules using the same row-activity rule as the four-module verifier. */
  private static int[] activeIds(byte[] list, int room) {
    Set<Integer> ids = new LinkedHashSet<>();
    for (int id : reservedIds(room)) ids.add(id);
    for (int no = 0; no < ENTRIES; no++) {
      int at = no * ENTRY;
      if (at + ENTRY > list.length || u16(list, at + ROOM) != room || u8(list, at + ID) == 0) continue;
      if ((u8(list, at + BE_FLAG) & 1) != 0 || (u32(list, at + FLAG) & (1 << 17)) != 0
          || u8(list, at + SET) == 0x25 || EnemyRooms.driven(room, no) || EnemyRooms.spawn(room, no)) {
        ids.add(u8(list, at + ID));
      }
    }
    int[] out = new int[ids.size()];
    int at = 0;
    for (int id : ids) out[at++] = id;
    return out;
  }

  private static void appendSoundPlans(File discFiles, byte[] src, ListPlan lp, Set<Integer> rooms,
      Plan p) {
    if (p.soundPlanner == null || p.soundError != null) return;
    for (int room : rooms) {
      int[] vanilla = activeIds(src, room);
      int[] finalIds = activeIds(lp.out, room);
      int[] pool = new int[finalIds.length];
      Map<Integer, Integer> choices = p.poolChoices.get(room);
      for (int i = 0; i < pool.length; i++) {
        Integer choice = choices != null ? choices.get(finalIds[i]) : null;
        pool[i] = choice != null ? choice : -1;
      }
      try {
        EnemySoundPlanner.RoomPlan plan = p.soundPlanner.plan(
            room, vanilla, finalIds, reservedIds(room), pool);
        String listName = new File(lp.name).getName().replace(".esl", "");
        for (String row : plan.text().split("\\n")) {
          if (!row.isEmpty()) p.soundPlanRows.append(listName).append(' ').append(row).append('\n');
        }
        p.detail.append(plan.diagnostics());
      } catch (IOException ex) {
        p.soundError = "r" + Integer.toHexString(room) + ": " + ex.getMessage();
        p.detail.append("SOUND PLAN UNAVAILABLE ").append(p.soundError).append('\n');
        return;
      }
    }
  }

  static boolean active(File dataRoot) { return marker(dataRoot).isFile(); }

  static String clear(File dataRoot) {
    File dir = outDir(dataRoot);
    int n = deleteTree(dir);
    if (configFile(dataRoot).delete()) n++;
    if (seedLogFile(dataRoot).delete()) n++;
    if (ItemShuffle.itemsFile(dataRoot).delete()) n++;
    if (DoorShuffle.doorsFile(dataRoot).delete()) n++;
    Log.i(TAG, "cleared the dealt randomizer files (" + n + " files)");
    return "True Randomizer off. The game reads the disc again (" + n + " files removed).";
  }

  /** Room Capture (patch 0292): the journal switch, mirrored into config.txt so the native
   *  recorder sees it even on a vanilla (no-deal) run. Persists in its own tiny file so
   *  "Turn off" (which deletes config.txt) does not lose the choice. */
  private static File captureFile(File dataRoot) {
    return new File(new File(dataRoot, "randomizer"), "capture.txt");
  }

  static boolean captureEnabled(File dataRoot) {
    if (dataRoot == null) return false;
    try {
      File f = captureFile(dataRoot);
      if (!f.isFile()) return false;
      byte[] b = read(f);
      return b != null && new String(b, StandardCharsets.UTF_8).trim().equals("1");
    } catch (Exception e) {
      return false;
    }
  }

  static void setCapture(File dataRoot, boolean on) {
    if (dataRoot == null) return;
    try {
      File f = captureFile(dataRoot);
      f.getParentFile().mkdirs();
      writeAll(f, (on ? "1\n" : "0\n").getBytes(StandardCharsets.UTF_8));
      // Mirror into config.txt immediately (append/replace one line) so a vanilla run
      // started right after flipping the switch already carries capture=1.
      File cf = configFile(dataRoot);
      String body = "";
      if (cf.isFile()) {
        byte[] old = read(cf);
        if (old != null) body = new String(old, StandardCharsets.UTF_8);
      }
      StringBuilder sb = new StringBuilder();
      boolean seen = false;
      for (String line : body.split("\n")) {
        if (line.startsWith("capture=")) {
          sb.append("capture=").append(on ? 1 : 0).append('\n');
          seen = true;
        } else if (!line.trim().isEmpty()) {
          sb.append(line).append('\n');
        }
      }
      if (!seen) sb.append("capture=").append(on ? 1 : 0).append('\n');
      cf.getParentFile().mkdirs();
      writeAll(cf, sb.toString().getBytes(StandardCharsets.UTF_8));
    } catch (IOException e) {
      Log.w(TAG, "could not write the capture switch: " + e.getMessage());
    }
  }

  /** Bouncy Grenades (patch 0293): an independent gameplay switch and its saved fuse.
   *  Mirror both into config.txt immediately so no new deal is required. Turn Off clears
   *  config.txt but deliberately leaves this small preference file intact. */
  private static File bouncyGrenadesFile(File dataRoot) {
    return new File(new File(dataRoot, "randomizer"), "bouncy_grenades.txt");
  }

  static void setBouncyGrenades(File dataRoot, boolean on, int seconds) {
    if (dataRoot == null) return;
    int fuse = Math.max(1, Math.min(10, seconds));
    try {
      File pref = bouncyGrenadesFile(dataRoot);
      pref.getParentFile().mkdirs();
      String saved = "enabled=" + (on ? 1 : 0) + "\nfuse_seconds=" + fuse + "\n";
      writeAll(pref, saved.getBytes(StandardCharsets.UTF_8));

      File cf = configFile(dataRoot);
      String body = "";
      if (cf.isFile()) {
        byte[] old = read(cf);
        if (old != null) body = new String(old, StandardCharsets.UTF_8);
      }
      StringBuilder sb = new StringBuilder();
      boolean seenEnabled = false;
      boolean seenFuse = false;
      for (String line : body.split("\n")) {
        if (line.startsWith("bouncy_grenades=")) {
          sb.append("bouncy_grenades=").append(on ? 1 : 0).append('\n');
          seenEnabled = true;
        } else if (line.startsWith("bouncy_grenade_fuse_seconds=")) {
          sb.append("bouncy_grenade_fuse_seconds=").append(fuse).append('\n');
          seenFuse = true;
        } else if (!line.trim().isEmpty()) {
          sb.append(line).append('\n');
        }
      }
      if (!seenEnabled) sb.append("bouncy_grenades=").append(on ? 1 : 0).append('\n');
      if (!seenFuse) sb.append("bouncy_grenade_fuse_seconds=").append(fuse).append('\n');
      cf.getParentFile().mkdirs();
      writeAll(cf, sb.toString().getBytes(StandardCharsets.UTF_8));
    } catch (IOException e) {
      Log.w(TAG, "could not write the bouncy-grenade settings: " + e.getMessage());
    }
  }

  private static int deleteTree(File f) {
    if (f == null || !f.exists()) return 0;
    int n = 0;
    File[] kids = f.listFiles();
    if (kids != null) for (File k : kids) n += deleteTree(k);
    return f.delete() ? n + 1 : n;
  }

  static String preview(File discFiles, long seed, int options, int[] ratios) {
    return preview(discFiles, seed, options, NEW_DEFAULT_OPTIONS2, ratios, PcSettings.presetDefault());
  }

  static String preview(File discFiles, long seed, int options, int options2, int[] ratios) {
    return preview(discFiles, seed, options, options2, ratios, PcSettings.presetDefault());
  }

  static String preview(File discFiles, long seed, int options, int options2, int[] ratios,
      PcSettings pc) {
    Plan p = makePlan(discFiles, seed, options, options2, ratios, pc);
    return p.error != null ? "Refused: " + p.error : p.report;
  }

  static Result dealRooms(File dataRoot, File discFiles, long seed, int options, int[] ratios) {
    return dealRooms(dataRoot, discFiles, seed, options, NEW_DEFAULT_OPTIONS2, ratios,
        PcSettings.presetDefault());
  }

  static Result dealRooms(File dataRoot, File discFiles, long seed, int options, int options2,
      int[] ratios) {
    return dealRooms(dataRoot, discFiles, seed, options, options2, ratios,
        PcSettings.presetDefault());
  }

  static Result dealRooms(File dataRoot, File discFiles, long seed, int options, int options2,
      int[] ratios, PcSettings pc) {
    PcSettings cfg = pc != null ? pc : PcSettings.presetDefault();
    Result r = new Result();
    Plan p = makePlan(discFiles, seed, options, options2, ratios, cfg);
    if (p.error != null) {
      r.message = p.error + " Nothing was written.";
      Log.i(TAG, r.message);
      return r;
    }
    File dir = outDir(dataRoot);
    File stage = new File(dir, "staging");
    deleteTree(stage);
    try {
      for (ListPlan lp : p.lists) {
        File staged = new File(stage, lp.name);
        staged.getParentFile().mkdirs();
        writeAll(staged, lp.out);
        byte[] back = read(staged);
        if (back == null || !Arrays.equals(back, lp.out)) {
          r.message = "The dealt list " + lp.name + " did not read back as written. Nothing was activated.";
          Log.i(TAG, r.message);
          deleteTree(stage);
          return r;
        }
      }
      File stagedSoundPlan = new File(stage, "sound-plan.txt");
      if (cfg.enemySoundExperiment && p.soundPlan != null) {
        writeAll(stagedSoundPlan, p.soundPlan.getBytes(StandardCharsets.UTF_8));
        byte[] back = read(stagedSoundPlan);
        if (back == null || !Arrays.equals(back, p.soundPlan.getBytes(StandardCharsets.UTF_8))) {
          r.message = "The enemy sound plan did not read back as written. Nothing was activated.";
          Log.i(TAG, r.message);
          deleteTree(stage);
          return r;
        }
      }
      // Inspect the actual staged enemies before replacing any active files.
      File itemSource = new File(stage, "etc/emleon00.esl").isFile() ? stage : discFiles;
      DoorShuffle.Deal dDeal = null;
      ItemShuffle.Deal iDeal = null;
      String routeFailure = null;
      // A PC-route door deal whose key placement cannot be proven (every salted key draw
      // puts a key behind another lock) or that strands the vanilla items when the item
      // randomizer is off is discarded: draw the next salted route, deterministically from
      // the user's seed, exactly like the door planner's own redraws.
      int routeAttempts = cfg.enableDoors ? 32 : 1;
      for (int attempt = 0; attempt < routeAttempts; attempt++) {
        long attemptSeed = seed + attempt * 0x9E3779B1L;
        DoorShuffle.Deal candidate = cfg.enableDoors
            ? DoorShuffle.generate(attemptSeed, cfg.doors) : null;
        if (candidate != null && !candidate.proven) {
          dDeal = candidate;
          break;
        }
        if (candidate != null && !cfg.enableItems && !ItemShuffle.vanillaSolvable(candidate)) {
          if (attempt == routeAttempts - 1) routeFailure = "the door route strands the vanilla key items";
          continue;
        }
        try {
          iDeal = cfg.enableItems
              ? ItemShuffle.generate(attemptSeed, cfg.items, itemSource, candidate) : null;
          dDeal = candidate;
          break;
        } catch (ItemShuffle.RouteDeadlock ex) {
          if (attempt == routeAttempts - 1) routeFailure = ex.getMessage();
        } catch (IllegalStateException ex) {
          if (candidate != null && candidate.pcRoute && attempt < routeAttempts - 1) {
            continue;
          }
          deleteTree(stage);
          r.message = "Key placement refused: " + ex.getMessage() + ". Previous seed unchanged.";
          return r;
        }
      }
      if (routeFailure != null) {
        deleteTree(stage);
        r.message = "Key placement refused: " + routeFailure + ". Previous seed unchanged.";
        return r;
      }
      if (dDeal != null && !dDeal.proven) {
        r.message = "Door route refused. Previous seed unchanged.";
        deleteTree(stage);
        return r;
      }
      marker(dataRoot).delete();
      File targetSoundPlan = new File(dir, "sound-plan.txt");
      if ((!cfg.enemySoundExperiment || p.soundPlan == null) && targetSoundPlan.exists()
          && !targetSoundPlan.delete()) {
        r.message = "Could not remove the previous enemy sound plan. Nothing was activated.";
        Log.i(TAG, r.message);
        return r;
      }
      for (ListPlan lp : p.lists) {
        File target = new File(dir, lp.name);
        target.getParentFile().mkdirs();
        if (target.exists() && !target.delete()) {
          r.message = "Could not replace the previous enemy list " + lp.name
              + ". Nothing was activated.";
          Log.i(TAG, r.message);
          return r;
        }
        if (!new File(stage, lp.name).renameTo(target)) {
          r.message = "Could not put the dealt list " + lp.name + " in place. Nothing was activated.";
          Log.i(TAG, r.message);
          return r;
        }
      }
      if (cfg.enemySoundExperiment && p.soundPlan != null) {
        if (targetSoundPlan.exists() && !targetSoundPlan.delete()) {
          r.message = "Could not replace the previous enemy sound plan. Nothing was activated.";
          Log.i(TAG, r.message);
          return r;
        }
        if (!stagedSoundPlan.renameTo(targetSoundPlan)) {
          r.message = "Could not put the enemy sound plan in place. Nothing was activated.";
          Log.i(TAG, r.message);
          return r;
        }
      }
      deleteTree(stage);
      writeAll(logFile(dataRoot), p.report.getBytes(StandardCharsets.UTF_8));
      writeAll(debugFile(dataRoot), p.detail.toString().getBytes(StandardCharsets.UTF_8));
      writeConfigAndSeedLog(dataRoot, seed, options, options2, ratios, cfg, p.report, dDeal, iDeal);
      logSetting(dataRoot, "DEAL seed=" + seed + " preset=" + cfg.preset
          + " options=0x" + Integer.toHexString(options)
          + " options2=0x" + Integer.toHexString(options2)
          + " ratios=" + Arrays.toString(ratios));
      writeAll(new File(dir, "no-sound.txt"), String.join("\n", p.silent)
          .getBytes(StandardCharsets.UTF_8));
      new File(dir, "r100-no-sound").delete();
      new File(dir, "r101-no-sound").delete();
      writeAll(marker(dataRoot), String.valueOf(seed).getBytes(StandardCharsets.UTF_8));
      r.ok = true;
      r.message = "Dealt all story rooms from the pool. Seed " + seed
          + ". See enemies.txt for the details.";
      Log.i(TAG, r.message);
    } catch (IOException ex) {
      r.message = "Could not write the dealt lists: " + ex.getMessage() + ". Nothing was activated.";
      Log.e(TAG, r.message);
      deleteTree(stage);
    }
    return r;
  }

  private static boolean basicId(int id) {
    return id == 0x12 || id == 0x13 || id == 0x1B || id == 0x1C || id == 0x1D;
  }

  /** Ids the room script casts to cEmGanado and drives through Ganado virtuals. */
  private static boolean ganadoId(int id) {
    return id == 0x12 || id == 0x13 || id == 0x15 || id == 0x16 || id == 0x17
        || id == 0x1B || id == 0x1C || id == 0x1D;
  }

  /** Which basic family an id belongs to, or -1 for an elite/boss. */
  private static int basicFamily(int id) {
    if (id == 0x12 || id == 0x13 || id == 0x17) return 0;
    if (id == 0x1B || id == 0x1C) return 1;
    if (id == 0x1D) return 2;
    return -1;
  }

  /** True when the pool can actually write this id; other ids can only be kept or reused. */
  private static boolean poolId(int id) {
    for (Member m : POOL) for (int x : m.ids) if (x == id) return true;
    return false;
  }

  /** Model variants the pool can show for an id, with no id change. */
  private static int[] variantTypes(int id) {
    Set<Integer> all = new LinkedHashSet<>();
    for (Member m : POOL) for (int x : m.ids) if (x == id) {
      for (int t : m.types) all.add(t);
    }
    int[] result = new int[all.size()];
    int at = 0;
    for (int t : all) result[at++] = t;
    return result;
  }

  /**
   * Merchants are either the em18 Trader id or a villager wearing the trader's clothes:
   * id 0x13/0x14/0x1E with TYPE 0x06. The merchant outside the Mendez boss room (r10f rows
   * 0x3D/0x49) is one of the latter, so an id-only check misses it.
   */
  private static boolean merchant(int id, int type) {
    return id == 0x18 || (type == 0x06 && (id == 0x13 || id == 0x14 || id == 0x1E));
  }

  /**
   * A row the script owns keeps its id, hp, set, position and room. Only the look and non-weapon
   * extras may change. A TYPE outside the pool's variants is story-specific and is kept too.
   */
  private static void writeConfigAndSeedLog(File dataRoot, long seed, int options,
      int options2, int[] ratios, PcSettings cfg, String report, DoorShuffle.Deal dDeal, ItemShuffle.Deal iDeal) throws IOException {
    StringBuilder c = new StringBuilder();
    c.append("# True Randomizer shared config (Stages 1-4)\n");
    c.append("seed=").append(seed).append('\n');
    c.append("preset=").append(cfg.preset).append('\n');
    c.append("enemies=1\n");
    c.append("capture=").append(EnemyShuffle.captureEnabled(dataRoot) ? 1 : 0).append('\n');
    c.append("enemy_sound_experiment=").append(cfg.enemySoundExperiment ? 1 : 0).append('\n');
    c.append("bouncy_grenades=").append(cfg.bouncyGrenades ? 1 : 0).append('\n');
    c.append("bouncy_grenade_fuse_seconds=")
        .append(Math.max(1, Math.min(10, cfg.bouncyGrenadeFuseSeconds))).append('\n');
    // Snapshot the egg-surprise switch into the briefcase deal before generating, so the
    // written config, the starting eggs and the native hatch hook can never disagree.
    cfg.briefcase.eggSurprise = cfg.eggSurprise;
    MerchantShuffle.Deal mDeal = cfg.enableMerchant ? MerchantShuffle.generate(seed, cfg.merchant) : null;
    BriefcaseShuffle.Deal bDeal = cfg.enableBriefcase ? BriefcaseShuffle.generate(seed, cfg.briefcase) : null;
    if (mDeal != null) {
      MerchantShuffle.appendConfig(c, mDeal);
    } else {
      c.append("merchant=0\n");
    }
    if (bDeal != null) {
      BriefcaseShuffle.appendConfig(c, bDeal);
    } else {
      c.append("briefcase=0\n");
      c.append("egg_surprise=0\n");
    }
    if (iDeal != null) {
      ItemShuffle.configurePcLoot(iDeal, bDeal, mDeal);
      ItemShuffle.appendConfig(c, iDeal);
      File itf = ItemShuffle.itemsFile(dataRoot);
      itf.getParentFile().mkdirs();
      writeAll(itf, ItemShuffle.formatItemsFile(iDeal));
    } else {
      c.append("items=0\n");
      ItemShuffle.itemsFile(dataRoot).delete();
    }
    if (dDeal != null && dDeal.proven) {
      DoorShuffle.appendConfig(c, dDeal);
      File df = DoorShuffle.doorsFile(dataRoot);
      df.getParentFile().mkdirs();
      writeAll(df, DoorShuffle.formatDoorsFile(dDeal));
    } else {
      c.append("doors=0\n");
      DoorShuffle.doorsFile(dataRoot).delete();
    }
    cfg.weapons.enabled = cfg.enableWeapons;
    WeaponStatsShuffle.Deal wDeal = WeaponStatsShuffle.generate(seed, cfg.weapons);
    WeaponStatsShuffle.appendConfig(c, wDeal);
    c.append("random_hp=").append(cfg.randomHp ? 1 : 0).append('\n');
    c.append("progressive_hp_pct=").append(cfg.progressiveHpPct).append('\n');
    c.append("safe_cabin=").append(cfg.safeCabin ? 1 : 0).append('\n');
    c.append("safe_bingo=").append(cfg.safeBingo ? 1 : 0).append('\n');
    c.append("plaga_pct=").append(cfg.plagaPct).append('\n');
    c.append("plaga_hp_mult=").append(cfg.plagaHpMultPct).append('\n');
    c.append("shield_hp_mult=").append(cfg.shieldHpMultPct).append('\n');
    c.append("helmet_pct=").append(cfg.helmetPct).append('\n');
    c.append("shield_pct=").append(cfg.shieldPct).append('\n');
    c.append("options=0x").append(Integer.toHexString(options)).append('\n');
    c.append("options2=0x").append(Integer.toHexString(options2)).append('\n');
    File cf = configFile(dataRoot);
    cf.getParentFile().mkdirs();
    writeAll(cf, c.toString().getBytes(StandardCharsets.UTF_8));

    StringBuilder sl = new StringBuilder();
    sl.append("=== True Randomizer Seed Log ===\n");
    sl.append("Seed: ").append(seed).append(" | Preset: ").append(cfg.preset).append('\n');
    sl.append("Random HP: ").append(cfg.randomHp ? "ON" : "OFF")
        .append(" | Progressive HP: +").append(cfg.progressiveHpPct).append("%/stage\n");
    sl.append("HP Range: ").append(hpRangeLabel(cfg.hpRangeMode)).append('\n');
    sl.append("Safe Cabin (r11c): ").append(cfg.safeCabin ? "ON" : "OFF")
        .append(" | Safe Bingo (r101): ").append(cfg.safeBingo ? "ON" : "OFF").append('\n');
    sl.append("Experimental Priority Enemy Sounds: ")
        .append(cfg.enemySoundExperiment ? "ON (per-room plan below)" : "OFF").append('\n');
    sl.append("Egg Surprise: ").append(cfg.eggSurprise ? "ON" : "OFF").append('\n');
    sl.append("Bouncy Grenades: ").append(cfg.bouncyGrenades
        ? "ON (fuse " + cfg.bouncyGrenadeFuseSeconds + "s)" : "OFF").append('\n');
    sl.append("Ratios: Plaga ").append(cfg.plagaPct).append("% | Helmet ")
        .append(cfg.helmetPct).append("% | Shield ").append(cfg.shieldPct).append("%\n");
    sl.append("HP Multipliers: Plaga ").append(cfg.plagaHpMultPct).append("% | Shield ")
        .append(cfg.shieldHpMultPct).append("%\n");
    sl.append("Experimental Motion: ").append(cfg.weapons.motionExperiment ? "ON" : "OFF")
        .append(" | Knife ").append(cfg.weapons.knifeMultPct).append("%\n");
    sl.append("Weapon deal: ").append(cfg.enableWeapons ? "ON" : "OFF")
        .append(" | Firepower ").append(cfg.weapons.randPower ? cfg.weapons.powerInc : "fixed")
        .append(" | Capacity ").append(cfg.weapons.randCap ? cfg.weapons.capInc : "fixed")
        .append(" | Fire rate ").append(cfg.weapons.randSpeed ? "random" : "fixed")
        .append(" | Reload ").append(cfg.weapons.randReload ? "random" : "fixed").append('\n');
    sl.append("Enemies drop key items: ").append(cfg.items.enemiesDropKeyItems ? "ON" : "OFF")
        .append('\n');
    sl.append("Doors: ").append(cfg.enableDoors ? "ON" : "OFF")
        .append(" | Same-stage only: ").append(cfg.doors.sameStageOnly ? "ON" : "OFF")
        .append(" | Room target: ").append(cfg.doors.minimumRooms == 0 ? "Auto"
            : String.valueOf(cfg.doors.minimumRooms))
        .append(" | Path limit: ").append(cfg.doors.straightPaths == 0 ? "Auto"
            : String.valueOf(cfg.doors.straightPaths)).append('\n');
    sl.append(enemyPoolLine(options, options2, ratios)).append('\n');
    if (bDeal != null) BriefcaseShuffle.appendSeedLog(sl, bDeal);
    if (mDeal != null) MerchantShuffle.appendSeedLog(sl, mDeal);
    WeaponStatsShuffle.appendSeedLog(sl, wDeal);
    if (iDeal != null) ItemShuffle.appendSeedLog(sl, iDeal);
    if (dDeal != null) DoorShuffle.appendSeedLog(sl, dDeal);
    sl.append(report);
    writeAll(seedLogFile(dataRoot), sl.toString().getBytes(StandardCharsets.UTF_8));
  }

  private static String hpRangeLabel(int mode) {
    if (mode == 1) return "Low (50-100%)";
    if (mode == 2) return "High (100-200%)";
    return "Normal (70-135%)";
  }

  /** Enemy pool switches and 1-in-N ratios, so a seed can be reproduced from the log alone. */
  private static String enemyPoolLine(int options, int options2, int[] ratios) {
    StringBuilder on = new StringBuilder();
    int off = 0;
    for (int i = 0; i < POOL.length; i++) {
      int ratio = ratios != null && i < ratios.length ? ratios[i] : POOL[i].ratio;
      boolean enabled = (optionWord(options, options2, i) & POOL[i].bit) != 0;
      if (!enabled || ratio <= 0) {
        off++;
        continue;
      }
      if (on.length() > 0) on.append(", ");
      on.append(POOL_NAMES[i]).append(" 1-in-").append(ratio);
    }
    return "Enemy pool (" + on + "; " + off + " off)";
  }

  private static int rollExtras(long seed, int room, int no, int options, PcSettings pc) {
    int extra = 0;
    if ((options & HELMET) != 0 && pc.helmetPct > 0
        && Math.floorMod(hash(seed, room, no, 904), 100) < pc.helmetPct) {
      extra |= FLAG_HELMET;
    }
    if ((options & SHIELD) != 0 && pc.shieldPct > 0
        && Math.floorMod(hash(seed, room, no, 905), 100) < pc.shieldPct) {
      extra |= FLAG_SHIELD;
    }
    // PC parity: helmet has priority over plaga.
    if ((extra & FLAG_HELMET) == 0 && (options & PLAGA) != 0 && pc.plagaPct > 0
        && Math.floorMod(hash(seed, room, no, 906), 100) < pc.plagaPct) {
      extra |= FLAG_PLAGA;
    }
    return extra;
  }

  private static int computeHp(long seed, int room, int no, int vanillaHp, Member pick,
      PcSettings pc) {
    int base;
    if (!pc.randomHp) {
      base = vanillaHp > 0 ? vanillaHp : pick.hp;
    } else {
      int minPct = pc.hpRangeMode == 1 ? 50 : (pc.hpRangeMode == 2 ? 100 : 70);
      int maxPct = pc.hpRangeMode == 1 ? 100 : (pc.hpRangeMode == 2 ? 200 : 135);
      int lo = Math.max(100, (pick.hp * minPct) / 100);
      int hi = Math.max(lo, (pick.hp * maxPct) / 100);
      int rolled = lo + Math.floorMod(hash(seed, room, no, 908), hi - lo + 1);
      base = ((rolled + 5) / 10) * 10;
    }
    int stage = (room >> 8) & 0xFF;
    if (pc.progressiveHpPct > 0) {
      if (stage == 2) {
        base = (base * (100 + pc.progressiveHpPct)) / 100;
      } else if (stage >= 3) {
        base = (base * (100 + 2 * pc.progressiveHpPct)) / 100;
      }
    }
    return Math.max(100, Math.min(60000, base));
  }

  /** PC-style Plaga/Shield HP tuning: applied to rows actually dealt those extras. */
  private static int extraHpScale(long seed, int room, int no, int base, int rowFlag, PcSettings pc) {
    int scaled = base;
    if ((rowFlag & FLAG_SHIELD) != 0 && pc.shieldHpMultPct > 100) {
      scaled = (scaled * pc.shieldHpMultPct) / 100;
    }
    if ((rowFlag & FLAG_PLAGA) != 0 && pc.plagaHpMultPct > 100) {
      scaled = (scaled * pc.plagaHpMultPct) / 100;
    }
    return Math.max(100, Math.min(60000, scaled));
  }

  private static boolean blockedBySafeRoom(int room, int candidateId, Member pick, PcSettings pc) {
    if (pc.safeCabin && room == 0x11C) {
      if (candidateId == 0x2B || candidateId == 0x36 || candidateId == 0x15
          || candidateId == 0x16 || (pick.flag & FLAG_SAW) != 0 || pick.massive) {
        return true;
      }
    }
    if (pc.safeBingo && room == 0x101) {
      if (HEAVY_IDS.contains(candidateId) || (pick.flag & FLAG_SAW) != 0 || pick.massive) {
        return true;
      }
    }
    return false;
  }

  private static String appearanceOnly(byte[] out, int[] allowed, long seed, int options,
      int room, int no, PcSettings pc) {
    int at = no * ENTRY;
    int id = u8(out, at + ID);
    int discType = u8(out, at + TYPE);
    int[] types = variantTypes(id);
    // A type outside the pool's variants is a story-specific model (Luis's cabin actor is id
    // 0x13 type 0x06). Room scripts rely on those fields, so never rewrite that TYPE.
    boolean special = true;
    for (int t : types) if (t == discType) { special = false; break; }
    if (!special && (options & VARIETY) != 0 && TYPES.containsKey(id)) {
      putU8(out, at + TYPE, types[Math.floorMod(hash(seed, room, no, 903), types.length)]);
      allow(allowed, no, A_TYPE);
    }
    int flag = u32(out, at + FLAG);
    int extra = rollExtras(seed, room, no, options, pc);
    if (extra != 0) {
      putU32(out, at + FLAG, flag | extra);  // every vanilla weapon bit stays exactly as it was
      allow(allowed, no, A_FLAG);
    }
    return special ? "SPECIAL_TYPE_KEPT" : "DRIVEN_APPEARANCE_ONLY";
  }

  /**
   * Ordinary Ganados keep the weapon the disc gave them (sickle, stun rod, torch...). A special
   * enemy brings its own flag instead. The Dynamite switch adds a bomb to a seeded sixth of the
   * ordinary records; the disc's own dynamite rows are script rows and are never rewritten.
   */
  private static int keptWeapons(int srcId, int srcFlag, boolean basicPick, long seed,
      int room, int no, int options) {
    int keep = basicPick && basicId(srcId) && (srcFlag & FLAG_SAW) == 0
        ? srcFlag & WEAPON_MASK : 0;
    if ((options & DYNAMITE) != 0 && basicPick && (keep & FLAG_BOMB) == 0
        && hash(seed, room, no, 907) % 6 == 0) keep |= FLAG_BOMB;
    return keep;
  }

  private static Plan makePlan(File discFiles, long seed, int options, int options2, int[] ratios,
      PcSettings pc) {
    PcSettings cfg = pc != null ? pc : PcSettings.presetDefault();
    Plan p = new Plan();
    if (cfg.enemySoundExperiment) p.soundPlanner = new EnemySoundPlanner(discFiles);
    if (cfg.enableBriefcase) {
      String invalid = BriefcaseShuffle.validate(cfg.briefcase);
      if (invalid != null) {
        p.error = "Briefcase: " + invalid;
        return p;
      }
    }
    int[] ratio = new int[POOL.length];
    for (int i = 0; i < POOL.length; i++) {
      ratio[i] = ratios != null && i < ratios.length ? ratios[i] : POOL[i].ratio;
    }
    StringBuilder report = new StringBuilder();
    report.append("Enemy pool, seed ").append(seed).append(", options ").append(options)
        .append(", options2 ").append(options2).append('\n');
    p.detail.append("=== RANDOMIZER SETTINGS ===\n")
        .append("seed=").append(seed)
        .append(" options=0x").append(Integer.toHexString(options))
        .append(" options2=0x").append(Integer.toHexString(options2))
        .append(" ratioSteps=").append(Arrays.toString(RATIO_STEPS)).append('\n');
    for (int i = 0; i < POOL.length; i++) {
      p.detail.append("POOL ").append(i).append(' ').append(POOL_NAMES[i])
          .append(" enabled=").append((optionWord(options, options2, i) & POOL[i].bit) != 0)
          .append(" ratio=").append(ratio[i])
          .append(" ids=").append(Arrays.toString(POOL[i].ids))
          .append(" types=").append(Arrays.toString(POOL[i].types)).append('\n');
    }
    for (int i = 0; i < MODIFIER_BITS.length; i++) {
      p.detail.append("MOD ").append(MODIFIER_NAMES[i])
          .append(" bit=0x").append(Integer.toHexString(MODIFIER_BITS[i]))
          .append(" enabled=").append((options & MODIFIER_BITS[i]) != 0).append('\n');
    }
    p.detail.append("=== PER-ROOM DETAIL ===\n");

    for (String name : LISTS) {
      byte[] src = read(new File(discFiles, name));
      if (src == null || src.length < MIN_BYTES || src.length > LIST_BYTES || src.length % ENTRY != 0) {
        p.error = "The imported disc has no usable " + name + ". Import both discs again, then try.";
        return p;
      }
      byte[] out = new byte[LIST_BYTES];
      System.arraycopy(src, 0, out, 0, src.length);
      int[] allowed = new int[ENTRIES];
      Set<Integer> rooms = new LinkedHashSet<>();
      for (int no = 0; no < ENTRIES; no++) {
        int at = no * ENTRY;
        if (u8(out, at + ID) != 0) rooms.add(u16(out, at + ROOM));
      }
      ListPlan lp = new ListPlan();
      lp.name = name; lp.out = out; lp.allowed = allowed;
      report.append("List ").append(name).append('\n');
      p.detail.append("LIST ").append(name).append('\n');
      Set<Integer> dealt = new LinkedHashSet<>();
      for (int room : rooms) {
        int kind = EnemyRooms.kind(room);
        if (kind == EnemyRooms.UNTOUCHED || kind < 0) continue;
        p.detail.append("ROOM r").append(Integer.toHexString(room))
            .append(" kind=").append(kind == EnemyRooms.OPEN ? "OPEN"
                : kind == EnemyRooms.PLACES_ONLY ? "PLACES_ONLY" : "UNTOUCHED")
            .append(" alias=").append(EnemyRooms.alias(room))
            .append(" forced=").append(hexList(EnemyRooms.forced(room)))
            .append(" spawnRows=").append(roomRows(room, true))
            .append(" keepRows=").append(roomRows(room, false)).append('\n');
        Map<Integer, Integer> choices = p.poolChoices.get(room);
        if (choices == null) {
          choices = new LinkedHashMap<>();
          p.poolChoices.put(room, choices);
        }
        dealRoom(out, src, allowed, seed, options, options2, ratio, cfg, room, p.silent, p.detail,
            report, kind == EnemyRooms.PLACES_ONLY, choices);
        dealt.add(room);
      }
      Set<Integer> over = overBudgetRooms(out, dealt);
      if (!over.isEmpty()) {
        // A room can already be at its four-module limit because of script-owned rows. Restore
        // ONLY those rooms; restoring every room in the list made a single over-budget room wipe
        // the farm (and every other good room) back to vanilla.
        for (int room : over) {
          restoreRoom(out, src, room);
          p.poolChoices.remove(room);
          p.detail.append("RESTORE r").append(Integer.toHexString(room))
              .append(" over four module kinds: every row back to disc\n");
        }
        dealt.removeAll(over);
        report.append("Kept rooms with a full module budget: ").append(over.size()).append('\n');
      }
      String why = verify(src, out, allowed);
      if (why != null) {
        p.error = why + " in " + name + "\nPlan: " + report.toString().replace('\n', '|');
        return p;
      }
      p.lists.add(lp);
      appendSoundPlans(discFiles, src, lp, dealt, p);
    }
    if (cfg.enemySoundExperiment && p.soundError == null) {
      p.soundPlan = "version 1\nseed " + seed + "\n" + p.soundPlanRows;
    }
    if (cfg.enemySoundExperiment) {
      report.append("Experimental priority enemy sounds:\n");
      if (p.soundPlan != null) {
        report.append(p.soundPlanRows);
      } else {
        report.append("Unavailable: ").append(p.soundError).append(". All introduced banks muted.\n");
      }
    } else {
      for (String s : p.silent) report.append("Silent module: ").append(s).append('\n');
    }
    p.report = report.toString();
    return p;
  }

  private static void logRow(StringBuilder detail, byte[] src, byte[] out, int at, int room,
      int no, String reason) {
    String vanilla = "-";
    if (at + ENTRY <= src.length) {
      vanilla = String.format(Locale.ROOT, "id=0x%02x type=0x%02x set=0x%02x hp=%d",
          u8(src, at + ID), u8(src, at + TYPE), u8(src, at + SET), u16(src, at + HP));
    }
    String dealt = String.format(Locale.ROOT, "id=0x%02x type=0x%02x set=0x%02x hp=%d",
        u8(out, at + ID), u8(out, at + TYPE), u8(out, at + SET), u16(out, at + HP));
    detail.append("  row 0x").append(Integer.toHexString(no))
        .append(" vanilla[").append(vanilla).append("] dealt[").append(dealt).append(']')
        .append(" use=").append(EnemyRooms.use(room, no))
        .append(" reason=").append(reason).append('\n');
  }

  /** Deals every ordinary record in one room; script rows and the hand-made officer are skipped. */
  private static void dealRoom(byte[] out, byte[] src, int[] allowed, long seed, int options,
      int options2, int[] ratio, PcSettings pc, int room, Set<String> silent, StringBuilder detail,
      StringBuilder report, boolean placesOnly, Map<Integer, Integer> poolChoices) {
    Set<Integer> kinds = new LinkedHashSet<>();
    for (int id : EnemyRooms.forced(room)) kinds.add(id);  // modules the room preloads itself
    // Script-spawn rows no longer reserve their vanilla id here. Doing so filled all four module
    // slots before any pick (r100 kept 12 villagers and its crows/traps/cows kept their ids), so
    // animals and script rows were never randomized. Their NEW id is budgeted by fits() below.
    // Rows that genuinely keep their id are still reserved in the loop below.
    if (room == 0x100) kinds.add(0x12);                    // the officer-killer is built by r100.cpp
    if (room == 0x101) { kinds.add(0x15); kinds.add(0x26); } // r101 preloads these for events
    if (room == 0x103) kinds.add(0x12);                    // r103's corpse models
    // One family and one id per member for the whole room. Picking a different id for every row
    // spent several of the four module slots on the same enemy type (a room could end up with
    // zealots AND soldiers, or five different Dr Salvador ids). Converging on one id per member
    // and one basic family leaves a slot free for an elite or boss.
    List<Integer> basicIdx = new ArrayList<>();
    for (int i = 0; i < 3; i++) {
      if ((optionWord(options, options2, i) & POOL[i].bit) != 0 && ratio[i] > 0) basicIdx.add(i);
    }
    int roomBasic = basicIdx.isEmpty() ? -1
        : basicIdx.get(Math.floorMod(hash(seed, room, 0, 990), basicIdx.size()));
    int[] roomId = new int[POOL.length];
    for (int i = 0; i < POOL.length; i++) {
      int[] ids = POOL[i].ids;
      roomId[i] = ids[Math.floorMod(hash(seed, room, i, 991), ids.length)];
    }
    // A room with script-driven Ganados needs one free slot for their basic family. Let elites
    // claim at most one NEW module there; otherwise two elites fill both free slots and every
    // late script spawn has to stay vanilla (r101's bell waves).
    boolean hasScriptGanado = false;
    for (int no = 0; no < ENTRIES; no++) {
      if (EnemyRooms.spawn(room, no) && ganadoId(u8(out, no * ENTRY + ID))) hasScriptGanado = true;
    }
    boolean eliteModuleUsed = false;
    int[] tally = new int[POOL.length];
    boolean massiveUsed = false;
    int heavyKinds = 0;
    for (int id : kinds) if (HEAVY_IDS.contains(id)) heavyKinds++;
    // Only modules that survive the deal (hand-made actors and script rows) occupy a slot up front.
    for (int no = 0; no < ENTRIES; no++) {
      int at = no * ENTRY;
      if (u16(out, at + ROOM) != room) continue;
      int id = u8(out, at + ID);
      // Reserve a slot only for rows that keep their id: script rows, dynamite, event motions,
      // the trader and the story rows. A row whose vanilla id is merely not in the pool (cows,
      // birds, dogs, crows) is swapped like any other, and its NEW id is budgeted by fits().
      if (id != 0 && ((u32(out, at + FLAG) & FLAG_BOMB) != 0 || u8(out, at + SET) == 0x25
          || EnemyRooms.driven(room, no) || EnemyRooms.keep(room, no)
          || merchant(id, u8(out, at + TYPE)))) {
        kinds.add(id);
      }
    }
    int n = 0;
    detail.append("  moduleKindsBefore=").append(kinds)
        .append(" basicFamily=").append(roomBasic < 0 ? "none" : POOL_NAMES[roomBasic])
        .append(" counted=").append(placesOnly).append('\n');
    for (int no = 0; no < ENTRIES; no++) {
      int at = no * ENTRY;
      if (u16(out, at + ROOM) != room) continue;
      int id = u8(out, at + ID);
      if (id == 0) { logRow(detail, src, out, at, room, no, "EMPTY"); continue; }
      if (merchant(id, u8(out, at + TYPE))) {  // trader and trader-clothed merchants: never touched
        logRow(detail, src, out, at, room, no, "TRADER"); continue;
      }
      if (EnemyRooms.keep(room, no)) {  // story rows: exact disc bytes
        logRow(detail, src, out, at, room, no, "KEEP_STORY"); continue;
      }
      if (EnemyRooms.driven(room, no)) {
        String reason = appearanceOnly(out, allowed, seed, options, room, no, pc);
        logRow(detail, src, out, at, room, no, reason); continue;
      }
      int flag = u32(out, at + FLAG), set = u8(out, at + SET);
      if ((flag & FLAG_BOMB) != 0 || set == 0x25) {  // dynamite and named event motions
        logRow(detail, src, out, at, room, no, "BOMB_OR_NAMED_MOTION"); continue;
      }
      boolean counted;
      if (room == 0x101) counted = n != 11 && n != 37;   // two dormant rows: bell count unchanged
      else if (room == 0x104) counted = n != 0;          // one boss row for the waves
      else counted = placesOnly;                        // open rooms have no counting script
      n++;

      List<Member> hits = new ArrayList<>();
      // A row the room script spawns and casts to cEmGanado must stay a Ganado family: the script
      // calls ckFindPL/setNoSuspend/setEvtMotion on it. Skip the elite/boss roll for those rows;
      // the fallback below keeps them within a basic family. Animals and traps can be any id.
      boolean scriptGanado = EnemyRooms.spawn(room, no) && ganadoId(id);
      for (int i = 0; i < POOL.length && !scriptGanado; i++) {
        Member m = POOL[i];
        if (m.basic || (optionWord(options, options2, i) & m.bit) == 0 || ratio[i] <= 0) continue;
        if (i >= 35 && placesOnly) continue;  // experimental ids only in OPEN rooms
        if (m.massive && massiveUsed) continue;
        // Rooms whose scripts only use SceCountEmAlive/DestroyEm(0x10,0x20) can take boss ids:
        // the gated engine alias makes those counts see them. Other counted rooms stay restricted.
        if (counted && !m.counted() && !EnemyRooms.alias(room)) continue;
        if (hash(seed, room, no, i) % ratio[i] != 0) continue;
        int candidate = roomId[i];
        if (blockedBySafeRoom(room, candidate, m, pc)) continue;
        if (hasScriptGanado && eliteModuleUsed && !kinds.contains(candidate)) continue;
        if (!fits(kinds, candidate) || !heavyFits(kinds, heavyKinds, candidate)) continue;
        hits.add(m);
      }
      Member pick = null;
      if (!hits.isEmpty()) {
        pick = hits.get(Math.floorMod(hash(seed, room, no, 900), hits.size()));
      } else {
        List<Member> bases = new ArrayList<>();
        // Any enabled member can supply the base family, not just the three basic families: with
        // the village toggle off a farm row hit only elites/bosses and the old loop left no base,
        // so every row collapsed to the first reserved module (a vanilla villager). A dormant row
        // that the game never spawns may only reuse a module already loaded in the room.
        boolean active = placesOnly || (u8(out, at + BE_FLAG) & 1) != 0
            || EnemyRooms.spawn(room, no);
        for (int i = 0; i < POOL.length; i++) {
          Member m = POOL[i];
          if ((optionWord(options, options2, i) & m.bit) == 0 || ratio[i] <= 0) continue;
          if (i >= 35 && placesOnly) continue;  // experimental ids only in OPEN rooms
          if (hasScriptGanado && !m.basic && eliteModuleUsed && !kinds.contains(roomId[i])) continue;
          if (scriptGanado && !m.basic) continue;  // keep script-driven Ganados in a Ganado family
          if (m.basic && roomBasic >= 0 && i != roomBasic) continue;  // one basic family per room
          if (m.massive && massiveUsed) continue;
          if (counted && !m.counted() && !EnemyRooms.alias(room)) continue;
          if (m.basic && i == basicFamily(id)) continue;  // basic row must change family
          int candidate = roomId[i];
          if (blockedBySafeRoom(room, candidate, m, pc)) continue;
          if (!fits(kinds, candidate) || (!active && !kinds.contains(candidate))
              || !heavyFits(kinds, heavyKinds, candidate)) continue;
          bases.add(m);
        }
        if (!bases.isEmpty()) {
          pick = bases.get(Math.floorMod(hash(seed, room, no, 901), bases.size()));
        }
      }
      if (pick == null) {
        // No member fits the four slots: keep this row exactly as on the disc. Repointing it to a
        // reserved module made a whole room show one enemy kind (often the vanilla villager) and
        // is what made the farm look untouched. The row's own module occupies a slot so a later
        // pick cannot overrun the four the hardware supports.
        if (kinds.isEmpty()) {
          kinds.add(id);
          logRow(detail, src, out, at, room, no, "NO_FIT_EMPTY_KINDS");
          continue;
        }
        kinds.add(id);
        logRow(detail, src, out, at, room, no, "NO_FIT_KEPT_VANILLA");
        continue;
      }

      int pickAt = 0;
      for (int i = 0; i < POOL.length; i++) if (POOL[i] == pick) { pickAt = i; break; }
      int chosen = roomId[pickAt];
      poolChoices.put(chosen, pickAt);
      int type = pick.types[Math.floorMod(hash(seed, room, no, 903), pick.types.length)];
      int extra = rollExtras(seed, room, no, options, pc);
      if ((options & VARIETY) == 0) type = pick.types[0];
      putU8(out, at + ID, chosen);
      putU8(out, at + TYPE, type);
      int forced = FORCE_WEAPON[pickAt];
      // Bit 31 is a shield on castle/island units but a second weapon bit on forced rows.
      int rowExtra = forced != 0 ? extra & ~FLAG_SHIELD : extra;
      int finalFlag = forced != 0
          ? (flag & ~FORCE_WEAPON_CLEAR) | forced | rowExtra
          : (flag & ~WEAPON_MASK)
              | keptWeapons(id, flag, pick.basic, seed, room, no, options) | pick.flag | extra;
      putU32(out, at + FLAG, finalFlag);
      int vanillaHp = at + ENTRY <= src.length ? u16(src, at + HP) : pick.hp;
      int dealtHp = computeHp(seed, room, no, vanillaHp, pick, pc);
      putU16(out, at + HP, extraHpScale(seed, room, no, dealtHp, finalFlag, pc));
      // r11c's nine attackers use set 0x1D/0x21 to route into the cabin. Zeroing it froze the
      // siege; keep the disc value for those rows and do not claim the SET byte as writable.
      boolean cabinAttacker = room == 0x11C && no >= 0xC9 && no <= 0xD1;
      if (!cabinAttacker) putU8(out, at + SET, 0);
      allow(allowed, no, cabinAttacker
          ? A_ID | A_TYPE | A_FLAG | A_HP
          : A_ID | A_TYPE | A_FLAG | A_HP | A_SET);
      logRow(detail, src, out, at, room, no, "DEALT_" + pick.name
          + (scriptGanado ? "_SCRIPT_GANADO" : "") + (counted ? "_COUNTED" : ""));
      boolean newKind = !kinds.contains(chosen);
      if (!pick.basic && newKind) eliteModuleUsed = true;
      if (newKind && HEAVY_IDS.contains(chosen)) heavyKinds++;
      kinds.add(chosen);
      // Every dealt enemy keeps silent: its DRS sound-bank record is rewritten to the empty slot
      // on read (runtime/dvd.cpp), because dealt banks fault in the synth when their voices play
      // (r111, build 6320: crash in iss_new_voice_work right after the dealt kinds spawned —
      // em36's bank is the r101-era known faulter). Muting was suspected in the r118 crash of
      // builds 6315-6318 and removed; that suspicion proved wrong (the real bugs were the module
      // list walk and the companion slot across doors), so the proven r100/r101 behaviour is back.
      silent.add(moduleName(chosen));
      if (pick.massive) massiveUsed = true;
      for (int i = 0; i < POOL.length; i++) if (POOL[i] == pick) tally[i]++;
    }
    report.append(String.format(Locale.ROOT, "r%03x dealt %d enemies: ", room, n));
    for (int i = 0; i < POOL.length; i++) {
      if (tally[i] == 0) continue;
      report.append(POOL[i].name).append(' ').append(tally[i]).append(", ");
    }
    report.append('\n');
    detail.append("  SUMMARY r").append(Integer.toHexString(room))
        .append(" rows=").append(n)
        .append(" moduleKindsAfter=").append(kinds)
        .append(" heavyKinds=").append(heavyKinds)
        .append(" massiveUsed=").append(massiveUsed).append('\n');
  }

  /** One El Gigante UNIT per room (it is physically huge); other heavy families may join it. */
  private static boolean heavyFits(Set<Integer> kinds, int heavyKinds, int candidate) {
    if (!HEAVY_IDS.contains(candidate)) return true;
    if (candidate == 0x2B) return !kinds.contains(0x2B) && heavyKinds < MAX_HEAVY;
    if (kinds.contains(candidate)) return true;  // reusing the same id spends no new kind
    return heavyKinds < MAX_HEAVY;
  }

  private static boolean fits(Set<Integer> kinds, int id) {
    return kinds.contains(id) || kinds.size() < 4;
  }

  private static void restoreRoom(byte[] out, byte[] src, int room) {
    for (int no = 0; no < ENTRIES; no++) {
      int at = no * ENTRY;
      if (at + ENTRY > src.length || u16(out, at + ROOM) != room) continue;
      System.arraycopy(src, at, out, at, ENTRY);
    }
  }

  /** Rooms whose dealt plan would need more than the game's four enemy modules. */
  private static Set<Integer> overBudgetRooms(byte[] out, Set<Integer> rooms) {
    Set<Integer> bad = new LinkedHashSet<>();
    for (int room : rooms) {
      Set<Integer> k = new LinkedHashSet<>();
      for (int no = 0; no < ENTRIES; no++) {
        int at = no * ENTRY;
        if (u16(out, at + ROOM) != room) continue;
        int id = u8(out, at + ID);
        if (id == 0) continue;
        // Only rows the room actually spawns occupy a module: active rows, script-driven rows,
        // script-spawn rows, dynamite rows and named-motion rows. Dormant decorative records do not.
        if ((u8(out, at + BE_FLAG) & 1) == 0 && (u32(out, at + FLAG) & FLAG_BOMB) == 0
            && u8(out, at + SET) != 0x25 && !EnemyRooms.driven(room, no)
            && !EnemyRooms.spawn(room, no)) continue;
        k.add(id);
      }
      for (int id : EnemyRooms.forced(room)) k.add(id);
      if (room == 0x100) k.add(0x12);
      if (room == 0x101) { k.add(0x15); k.add(0x26); }
      if (room == 0x103) k.add(0x12);
      if (k.size() > 4) bad.add(room);
    }
    return bad;
  }

  private static String verify(byte[] src, byte[] out, int[] allowed) {
    for (int no = 0; no < ENTRIES; no++) {
      int at = no * ENTRY;
      if (at + ENTRY > src.length) {
        if (u8(out, at + ID) != 0) return "entry " + no + " was invented past the disc's end";
        continue;
      }
      boolean changed = false;
      for (int b = 0; b < ENTRY; b++) {
        if (src[at + b] == out[at + b]) continue;
        changed = true;
        int bit = b == ID ? A_ID : b == TYPE ? A_TYPE
            : (b == FLAG || b == FLAG + 1 || b == FLAG + 2 || b == FLAG + 3) ? A_FLAG
            : (b == HP || b == HP + 1) ? A_HP : b == SET ? A_SET : 0;
        if (bit == 0 || (allowed[no] & bit) == 0) return "entry " + no + " changed protected byte " + b;
      }
      if (!changed) continue;  // an untouched record needs no model-table check, even when restored
      if ((allowed[no] & A_TYPE) != 0) {
        int id = u8(out, at + ID), ty = u8(out, at + TYPE);
        int[] ts = TYPES.get(id);
        if (ts == null) return "entry " + no + " has an unsupported kind " + id;
        boolean ok = false;
        for (int v : ts) if (v == ty) { ok = true; break; }
        if (!ok) return "entry " + no + " has model " + ty + " its module cannot show";
      }
    }
    return null;
  }

  private static byte[] read(File f) {
    if (f == null || !f.isFile()) return null;
    try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
      long n = r.length();
      if (n <= 0 || n > LIST_BYTES) return null;
      byte[] b = new byte[(int) n];
      r.readFully(b);
      return b;
    } catch (IOException ex) {
      Log.e(TAG, "cannot read " + f + ": " + ex.getMessage());
      return null;
    }
  }

  private static void writeAll(File f, byte[] b) throws IOException {
    f.getParentFile().mkdirs();
    try (RandomAccessFile r = new RandomAccessFile(f, "rw")) {
      r.setLength(0);
      r.write(b);
    }
  }
}
