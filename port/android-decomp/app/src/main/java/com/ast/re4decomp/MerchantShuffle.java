package com.ast.re4decomp;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Merchant Randomizer (True Randomizer Stage 2).
 *
 * <p>Deterministically generates shop price multipliers, tune-up price multipliers,
 * early tune-up unlock flags, and randomized bonus stock items (5 weapons + 3 gear/supplies)
 * written into randomizer/config.txt for patch 0262 (src/game/merchant.cpp).
 */
final class MerchantShuffle {
  static final class Options {
    boolean enabled = true;
    int priceMinPct = 60;
    int priceMaxPct = 160;
    int tuneMinPct = 60;
    int tuneMaxPct = 150;
    boolean earlyTune = true;
    boolean fullShop = false;
    boolean shuffleStock = true;
    boolean replaceStock = false; // PC randomizeMerchantStockCheckBox (opt-in, swaps whole stock)
    boolean priceWeapons = true;
    boolean priceCases = true;
    boolean priceItems = true;
    boolean priceUpgrades = true;
    int bonusStockCount = 8; // 4=Low, 8=Normal, 12=High (PC newWeaponChanceTrackBar)
  }

  static final class StockItem {
    final int id;
    final int num;
    final String name;
    StockItem(int id, int num, String name) {
      this.id = id; this.num = num; this.name = name;
    }
  }

  static final class Deal {
    int priceMinPct, priceMaxPct, tuneMinPct, tuneMaxPct;
    boolean earlyTune, fullShop;
    boolean priceWeapons, priceCases, priceItems, priceUpgrades;
    final List<StockItem> extraStock = new ArrayList<>();
    final java.util.Map<Integer, Integer> stockMap = new java.util.LinkedHashMap<>();
  }

  // Verified GameCube shoppable firearms (all present in g_item_price_tbl & level_price).
  private static final StockItem[] WEAPON_POOL = {
    new StockItem(0x21, 1, "Punisher"),
    new StockItem(0x25, 1, "Red9"),
    new StockItem(0x27, 1, "Blacktail"),
    new StockItem(0x03, 1, "Matilda"),
    new StockItem(0x2C, 1, "Shotgun"),
    new StockItem(0x94, 1, "Riot Gun"),
    new StockItem(0x2D, 1, "Striker"),
    new StockItem(0x2E, 1, "Rifle"),
    new StockItem(0x2F, 1, "Semi-Auto Rifle"),
    new StockItem(0x30, 1, "TMP"),
    new StockItem(0x29, 1, "Broken Butterfly"),
    new StockItem(0x2A, 1, "Killer7"),
    new StockItem(0x36, 1, "Mine Thrower"),
    new StockItem(0x35, 1, "Rocket Launcher"),
  };

  // Verified GameCube shoppable parts, cases, armor (0xFE = Tactical Vest), and supplies.
  private static final StockItem[] GEAR_POOL = {
    new StockItem(0x42, 1, "Red9 Stock"),
    new StockItem(0x43, 1, "TMP Stock"),
    new StockItem(0x44, 1, "Rifle Scope"),
    new StockItem(0x45, 1, "Semi-Auto Scope"),
    new StockItem(0xAA, 1, "Mine Thrower Scope"),
    new StockItem(0x7D, 1, "Attache Case M"),
    new StockItem(0x7E, 1, "Attache Case L"),
    new StockItem(0x7F, 1, "Attache Case XL"),
    new StockItem(0xFE, 1, "Tactical Vest"),
    new StockItem(0x05, 3, "First Aid Spray x3"),
  };

  // Verified healing/grenade consumables that may appear on a shop shelf.
  private static final int[] SUPPLY_POOL = {0x05, 0x06, 0x19, 0x01, 0x0E};

  private static long mix(long x) {
    x ^= x >>> 33;
    x *= 0xFF51AFD7ED558CCDL;
    x ^= x >>> 33;
    x *= 0xC4CEB9FE1A85EC53L;
    x ^= x >>> 33;
    return x;
  }

  static Deal generate(long seed, Options opts) {
    Options o = opts != null ? opts : new Options();
    Deal d = new Deal();
    d.priceMinPct = o.priceMinPct;
    d.priceMaxPct = o.priceMaxPct;
    d.tuneMinPct = o.tuneMinPct;
    d.tuneMaxPct = o.tuneMaxPct;
    d.earlyTune = o.earlyTune;
    d.fullShop = o.fullShop;
    d.priceWeapons = o.priceWeapons;
    d.priceCases = o.priceCases;
    d.priceItems = o.priceItems;
    d.priceUpgrades = o.priceUpgrades;
    if (o.shuffleStock && !o.fullShop) {
      int total = Math.max(2, Math.min(14, o.bonusStockCount));
      int nWeps = Math.max(1, (total * 5) / 8);
      int nGear = Math.max(1, total - nWeps);
      List<StockItem> wBag = new ArrayList<>();
      for (StockItem s : WEAPON_POOL) wBag.add(s);
      for (int i = 0; i < nWeps && !wBag.isEmpty(); i++) {
        int idx = (int) Math.floorMod(mix(seed * 0x9E3779B1L + (i + 200) * 0x85EBCA6BL), wBag.size());
        d.extraStock.add(wBag.remove(idx));
      }
      List<StockItem> gBag = new ArrayList<>();
      for (StockItem s : GEAR_POOL) gBag.add(s);
      for (int i = 0; i < nGear && !gBag.isEmpty(); i++) {
        int idx = (int) Math.floorMod(mix(seed * 0x9E3779B1L + (i + 240) * 0x85EBCA6BL), gBag.size());
        d.extraStock.add(gBag.remove(idx));
      }
    }
    if (o.replaceStock) {
      int[] weapons = new int[WEAPON_POOL.length];
      for (int i = 0; i < WEAPON_POOL.length; i++) weapons[i] = WEAPON_POOL[i].id;
      permuteInto(d, seed, weapons);
      permuteInto(d, seed, SUPPLY_POOL);
    }
    return d;
  }

  /**
   * PC randomizeMerchantStockCheckBox: build a bijection inside one item category so every
   * shelf slot keeps its position and count while its identity changes. A bijection is what
   * guarantees two slots can never become the same item.
   */
  private static void permuteInto(Deal d, long seed, int[] pool) {
    int n = pool.length;
    int[] order = new int[n];
    for (int i = 0; i < n; i++) order[i] = pool[i];
    for (int i = n - 1; i > 0; i--) {
      int j = (int) Math.floorMod(mix(seed * 0x9E3779B1L + (i + 900) * 0x85EBCA6BL), i + 1);
      int t = order[i]; order[i] = order[j]; order[j] = t;
    }
    for (int i = 0; i < n; i++) d.stockMap.put(order[i], order[(i + 1) % n]);
  }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("merchant=1\n");
    c.append("merchant_price_min=").append(d.priceMinPct).append('\n');
    c.append("merchant_price_max=").append(d.priceMaxPct).append('\n');
    c.append("merchant_tune_min=").append(d.tuneMinPct).append('\n');
    c.append("merchant_tune_max=").append(d.tuneMaxPct).append('\n');
    c.append("merchant_early_tune=").append(d.earlyTune ? 1 : 0).append('\n');
    c.append("merchant_full_shop=").append(d.fullShop ? 1 : 0).append('\n');
    c.append("merchant_price_weapons=").append(d.priceWeapons ? 1 : 0).append('\n');
    c.append("merchant_price_cases=").append(d.priceCases ? 1 : 0).append('\n');
    c.append("merchant_price_items=").append(d.priceItems ? 1 : 0).append('\n');
    c.append("merchant_price_upgrades=").append(d.priceUpgrades ? 1 : 0).append('\n');
    if (!d.stockMap.isEmpty()) {
      c.append("merchant_replace_stock=1\n");
      for (java.util.Map.Entry<Integer, Integer> e : d.stockMap.entrySet()) {
        c.append("merchant_rep_").append(e.getKey()).append('=').append(e.getValue()).append('\n');
      }
    }
    for (int i = 0; i < d.extraStock.size() && i < 16; i++) {
      StockItem s = d.extraStock.get(i);
      c.append("merchant_stock_").append(i).append('=').append(s.id).append('\n');
      c.append("merchant_stock_num_").append(i).append('=').append(s.num).append('\n');
    }
  }

  static void appendSeedLog(StringBuilder sl, Deal d) {
    sl.append("=== Merchant Randomizer ===\n");
    sl.append(String.format(Locale.ROOT, "Buy Prices: %d%%..%d%% | Tune Prices: %d%%..%d%%\n",
        d.priceMinPct, d.priceMaxPct, d.tuneMinPct, d.tuneMaxPct));
    sl.append("Early Tune-Ups: ").append(d.earlyTune ? "ON" : "OFF")
        .append(" | Full Shop: ").append(d.fullShop ? "ON" : "OFF").append('\n');
    if (!d.extraStock.isEmpty()) {
      sl.append("Bonus Early Stock:\n");
      for (StockItem s : d.extraStock) {
        Integer mapped = d.stockMap.get(s.id);
        if (mapped != null && mapped != s.id) {
          sl.append(String.format(Locale.ROOT, "  - %s (0x%02X) -> %s (0x%02X)\n",
              s.name, s.id, stockName(mapped), mapped));
        } else {
          sl.append(String.format(Locale.ROOT, "  - %s (0x%02X)\n", s.name, s.id));
        }
      }
    }
    if (!d.stockMap.isEmpty()) {
      sl.append("Whole Stock Replacement (PC style): category bijection over ")
          .append(d.stockMap.size()).append(" known items\n");
      for (java.util.Map.Entry<Integer, Integer> e : d.stockMap.entrySet()) {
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
