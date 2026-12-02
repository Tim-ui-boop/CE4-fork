package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** PC-style merchant category prices, stock replacement, and persistent per-shop additions. */
final class MerchantShuffle {
  static final class Options {
    boolean enabled = true;
    // Legacy percentage fields remain readable for older callers/configs.
    int priceMinPct = 60;
    int priceMaxPct = 160;
    int tuneMinPct = 60;
    int tuneMaxPct = 150;
    int weaponPriceMode = 1; // 0=1k..40k, 1=1k..75k, 2=1k..160k
    int casePriceMode = 1;   // 0=1k..40k, 1=1k..80k, 2=1k..160k
    int itemPriceMode = 1;   // 0=100..8k, 1=100..15k, 2=100..50k
    int upgradePriceMode = 0; // random 1k..20k / 5k..40k / 10k..80k / fixed 25k / fixed 50k
    int newStockChance = 3;  // index into NEW_STOCK_DENOMINATORS
    boolean earlyTune = true;
    boolean fullShop = false;
    boolean shuffleStock = true;
    boolean replaceStock = false;
    boolean priceWeapons = true;
    boolean priceCases = true;
    boolean priceItems = true;
    boolean priceUpgrades = true;
    int bonusStockCount = 8; // legacy early-stock option, no longer emitted by new deals
  }

  static final class StockItem {
    final int id;
    final int num;
    final String name;
    StockItem(int id, int num, String name) {
      this.id = id;
      this.num = num;
      this.name = name;
    }
  }

  static final class Deal {
    int priceMinPct, priceMaxPct, tuneMinPct, tuneMaxPct;
    int weaponPriceMode, casePriceMode, itemPriceMode, upgradePriceMode, newStockChance;
    boolean earlyTune, fullShop;
    boolean priceWeapons, priceCases, priceItems, priceUpgrades;
    final List<StockItem> extraStock = new ArrayList<>(); // legacy early-stock list
    final Map<Integer, Integer> stockMap = new LinkedHashMap<>();
    final Map<Integer, List<StockItem>> roomStock = new LinkedHashMap<>();
  }

  static final int[] NEW_STOCK_DENOMINATORS = {14, 10, 7, 5, 3, 2};
  static final String[] NEW_STOCK_LABELS = {
      "1/14 (7%)", "1/10 (10%)", "1/7 (14%)", "1/5 (20%)", "1/3 (33%)", "1/2 (50%)"
  };
  private static final int[] MERCHANT_ROOMS = {
      0x104, 0x105, 0x10D, 0x10F, 0x112, 0x10E, 0x200, 0x202, 0x204, 0x20B, 0x211,
      0x214, 0x229, 0x220, 0x225, 0x227, 0x22A, 0x301, 0x305, 0x30A, 0x31A, 0x30F,
      0x312, 0x315, 0x31D, 0x329, 0x331
  };

  private static final StockItem[] WEAPON_POOL = {
    new StockItem(0x21, 1, "Punisher"), new StockItem(0x25, 1, "Red9"),
    new StockItem(0x27, 1, "Blacktail"), new StockItem(0x03, 1, "Matilda"),
    new StockItem(0x2C, 1, "Shotgun"), new StockItem(0x94, 1, "Riot Gun"),
    new StockItem(0x2D, 1, "Striker"), new StockItem(0x2E, 1, "Rifle"),
    new StockItem(0x2F, 1, "Semi-Auto Rifle"), new StockItem(0x30, 1, "TMP"),
    new StockItem(0x29, 1, "Broken Butterfly"), new StockItem(0x2A, 1, "Killer7"),
    new StockItem(0x36, 1, "Mine Thrower"), new StockItem(0x35, 1, "Rocket Launcher"),
  };
  private static final StockItem[] CASE_POOL = {
    new StockItem(0x7D, 1, "Attache Case M"), new StockItem(0x7E, 1, "Attache Case L"),
    new StockItem(0x7F, 1, "Attache Case XL"),
  };
  private static final StockItem[] ARMOR_POOL = {
    new StockItem(0x37, 1, "Tactical Vest"),
  };
  private static final StockItem[] GEAR_POOL = {
    new StockItem(0x42, 1, "Red9 Stock"), new StockItem(0x43, 1, "TMP Stock"),
    new StockItem(0x44, 1, "Rifle Scope"), new StockItem(0x45, 1, "Semi-Auto Scope"),
    new StockItem(0xAA, 1, "Mine Thrower Scope"),
  };
  // 0xFE is the real vest item behind the stock sentinel; keep it only in the armor category.
  private static final int[] SUPPLY_POOL = {0x05, 0x06, 0x19, 0x01, 0x02, 0x0E};

  private static long mix(long x) {
    x ^= x >>> 33;
    x *= 0xFF51AFD7ED558CCDL;
    x ^= x >>> 33;
    x *= 0xC4CEB9FE1A85EC53L;
    x ^= x >>> 33;
    return x;
  }

  private static int roll(long seed, int room, int salt, int bound) {
    return (int) Math.floorMod(mix(seed * 0x9E3779B1L + room * 0x85EBCA6BL + salt * 0xC2B2AE35L), bound);
  }

  static Deal generate(long seed, Options o) {
    Deal d = new Deal();
    d.priceMinPct = o.priceMinPct; d.priceMaxPct = o.priceMaxPct;
    d.tuneMinPct = o.tuneMinPct; d.tuneMaxPct = o.tuneMaxPct;
    d.weaponPriceMode = o.weaponPriceMode; d.casePriceMode = o.casePriceMode;
    d.itemPriceMode = o.itemPriceMode; d.upgradePriceMode = o.upgradePriceMode;
    d.newStockChance = Math.max(0, Math.min(NEW_STOCK_DENOMINATORS.length - 1, o.newStockChance));
    d.earlyTune = o.earlyTune; d.fullShop = o.fullShop;
    d.priceWeapons = o.priceWeapons; d.priceCases = o.priceCases;
    d.priceItems = o.priceItems; d.priceUpgrades = o.priceUpgrades;
    if (o.replaceStock) {
      permuteCategory(seed, WEAPON_POOL, d.stockMap);
      permuteCategory(seed + 17L, GEAR_POOL, d.stockMap);
      permuteCategory(seed + 23L, CASE_POOL, d.stockMap);
      permuteCategory(seed + 29L, ARMOR_POOL, d.stockMap);
      // The shop sentinel is converted to the real vest item; the real item stays protected.
      d.stockMap.put(0xFE, 0x37);
      permuteCategory(seed + 31L, SUPPLY_POOL, d.stockMap);
    }

    Set<Integer> used = new LinkedHashSet<>();
    int denominator = NEW_STOCK_DENOMINATORS[d.newStockChance];
    for (int room : MERCHANT_ROOMS) {
      if (roll(seed, room, 710, denominator) != 0) continue;
      boolean weapon = roll(seed, room, 711, 2) == 0;
      StockItem[] pool;
      if (weapon) {
        pool = WEAPON_POOL;
      } else {
        pool = new StockItem[CASE_POOL.length + ARMOR_POOL.length];
        int at = 0;
        for (StockItem s : CASE_POOL) pool[at++] = s;
        for (StockItem s : ARMOR_POOL) pool[at++] = s;
      }
      StockItem pick = pickNew(seed, room, pool, used);
      if (pick == null) continue;
      used.add(pick.id);
      List<StockItem> one = new ArrayList<>();
      one.add(pick);
      d.roomStock.put(room, one);
    }
    return d;
  }

  private static StockItem pickNew(long seed, int room, StockItem[] pool, Set<Integer> used) {
    int start = roll(seed, room, 712, pool.length);
    for (int i = 0; i < pool.length; i++) {
      StockItem candidate = pool[(start + i) % pool.length];
      if (!used.contains(candidate.id)) return candidate;
    }
    return null;
  }

  private static void permuteCategory(long seed, StockItem[] pool, Map<Integer, Integer> out) {
    int[] ids = new int[pool.length];
    for (int i = 0; i < pool.length; i++) ids[i] = pool[i].id;
    permuteCategory(seed, ids, out);
  }

  private static void permuteCategory(long seed, int[] ids, Map<Integer, Integer> out) {
    int n = 0;
    for (int id : ids) if (!protectedReplacement(id)) n++;
    if (n <= 1) return;
    int[] order = new int[n];
    int at = 0;
    for (int id : ids) if (!protectedReplacement(id)) order[at++] = id;
    for (int i = n - 1; i > 0; i--) {
      int j = (int) Math.floorMod(mix(seed + i * 997L), i + 1);
      int t = order[i]; order[i] = order[j]; order[j] = t;
    }
    for (int i = 0; i < n; i++) out.put(order[i], order[(i + 1) % n]);
  }

  private static boolean protectedReplacement(int id) {
    return id == 0x7C || id == 0x7D || id == 0x7E || id == 0x7F
        || id == 0xA9 || id == 0xFE || id == 0x40 || id == 0x37;
  }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("merchant=1\n");
    c.append("merchant_price_min=").append(d.priceMinPct).append('\n');
    c.append("merchant_price_max=").append(d.priceMaxPct).append('\n');
    c.append("merchant_tune_min=").append(d.tuneMinPct).append('\n');
    c.append("merchant_tune_max=").append(d.tuneMaxPct).append('\n');
    c.append("merchant_weapon_price_mode=").append(d.weaponPriceMode).append('\n');
    c.append("merchant_case_price_mode=").append(d.casePriceMode).append('\n');
    c.append("merchant_item_price_mode=").append(d.itemPriceMode).append('\n');
    c.append("merchant_upgrade_price_mode=").append(d.upgradePriceMode).append('\n');
    c.append("merchant_new_stock_chance=").append(d.newStockChance).append('\n');
    c.append("merchant_early_tune=").append(d.earlyTune ? 1 : 0).append('\n');
    c.append("merchant_full_shop=").append(d.fullShop ? 1 : 0).append('\n');
    c.append("merchant_price_weapons=").append(d.priceWeapons ? 1 : 0).append('\n');
    c.append("merchant_price_cases=").append(d.priceCases ? 1 : 0).append('\n');
    c.append("merchant_price_items=").append(d.priceItems ? 1 : 0).append('\n');
    c.append("merchant_price_upgrades=").append(d.priceUpgrades ? 1 : 0).append('\n');
    if (!d.stockMap.isEmpty()) {
      c.append("merchant_replace_stock=1\n");
      for (Map.Entry<Integer, Integer> e : d.stockMap.entrySet()) {
        c.append("merchant_rep_").append(e.getKey()).append('=').append(e.getValue()).append('\n');
      }
    }
    for (Map.Entry<Integer, List<StockItem>> room : d.roomStock.entrySet()) {
      List<StockItem> items = room.getValue();
      c.append("merchant_room_stock_").append(room.getKey()).append("_count=").append(items.size()).append('\n');
      for (int i = 0; i < items.size(); i++) {
        c.append("merchant_room_stock_").append(room.getKey()).append('_').append(i)
            .append('=').append(items.get(i).id).append('\n');
      }
    }
    // Legacy early stock is emitted only when a caller explicitly populated it.
    for (int i = 0; i < d.extraStock.size() && i < 16; i++) {
      StockItem s = d.extraStock.get(i);
      c.append("merchant_stock_").append(i).append('=').append(s.id).append('\n');
      c.append("merchant_stock_num_").append(i).append('=').append(s.num).append('\n');
    }
  }

  static void appendSeedLog(StringBuilder sl, Deal d) {
    sl.append("=== Merchant Randomizer ===\n");
    sl.append(String.format(Locale.ROOT,
        "Price modes: Weapons %d | Cases %d | Supplies %d | Upgrades %d\n",
        d.weaponPriceMode, d.casePriceMode, d.itemPriceMode, d.upgradePriceMode));
    sl.append("New weapon/case chance per new merchant: ")
        .append(NEW_STOCK_LABELS[d.newStockChance]).append('\n');
    sl.append("Early Tune-Ups: ").append(d.earlyTune ? "ON" : "OFF")
        .append(" | Full Shop: ").append(d.fullShop ? "ON" : "OFF").append('\n');
    for (Map.Entry<Integer, List<StockItem>> room : d.roomStock.entrySet()) {
      for (StockItem s : room.getValue()) {
        sl.append(String.format(Locale.ROOT, "  - New merchant r%03X: %s (0x%02X)\n",
            room.getKey(), s.name, s.id));
      }
    }
    if (!d.stockMap.isEmpty()) {
      sl.append("Whole Stock Replacement (PC style): category bijection over ")
          .append(d.stockMap.size()).append(" known items\n");
      for (Map.Entry<Integer, Integer> e : d.stockMap.entrySet()) {
        sl.append(String.format(Locale.ROOT, "  - %s (0x%02X) -> %s (0x%02X)\n",
            stockName(e.getKey()), e.getKey(), stockName(e.getValue()), e.getValue()));
      }
    }
    sl.append('\n');
  }

  private static String stockName(int id) {
    for (StockItem s : WEAPON_POOL) if (s.id == id) return s.name;
    for (StockItem s : GEAR_POOL) if (s.id == id) return s.name;
    switch (id) {
      case 0x05: return "First Aid Spray";
      case 0x06: return "Green Herb";
      case 0x19: return "Red Herb";
      case 0x01: return "Hand Grenade";
      case 0x0E: return "Flash Grenade";
      default: return "Item";
    }
  }
}
