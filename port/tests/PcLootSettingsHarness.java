package com.ast.re4decomp;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Tests actual deal generation, immutable snapshots and saved PC loot configuration. */
public final class PcLootSettingsHarness {
  private static void check(boolean ok, String message) {
    if (!ok) throw new AssertionError(message);
  }

  public static void main(String[] args) throws Exception {
    ItemShuffle.Options opts = new ItemShuffle.Options();
    check(!opts.pcLoot, "new PC loot mode must default off");
    check(ItemShuffle.startingAmmoLabel(false, 3).contains("35%"),
        "legacy mode must describe its percentage");
    String pcLabel = ItemShuffle.startingAmmoLabel(true, 3);
    check(pcLabel.contains("3/5") && !pcLabel.contains("%"),
        "PC mode must describe weighting, not a misleading percentage");
    opts.pcLoot = true;
    opts.pcLootRatio = 12;
    opts.pcLootMoney = 1;
    opts.bonusStartAmmo = true;
    opts.bonusAmmoChance = 3;
    opts.randomizeKeyItems = false;
    opts.bonusEnemyWeapons = false;
    ItemShuffle.Deal deal = ItemShuffle.generate(42, opts);
    BriefcaseShuffle.Deal brief = new BriefcaseShuffle.Deal();
    brief.ammo0 = 0x00; // magnum: 3 ammo entries * 3 bonus rolls * 3 magnum multiplier
    brief.ammo1 = 0x04; // handgun: 1 ammo entry * 3 bonus rolls
    MerchantShuffle.Deal merchant = new MerchantShuffle.Deal();
    merchant.stockMap.put(0x21, 0x30); // a stocked TMP
    merchant.stockMap.put(0xFE, 0x37); // vest sentinel is not a Handcannon
    List<MerchantShuffle.StockItem> stock = new ArrayList<>();
    stock.add(new MerchantShuffle.StockItem(0x30, 1, "TMP")); // don't count twice
    stock.add(new MerchantShuffle.StockItem(0x36, 1, "Mine Thrower"));
    stock.add(new MerchantShuffle.StockItem(0x2C, 1, "Shotgun"));
    stock.add(new MerchantShuffle.StockItem(0x37, 1, "Tactical Vest"));
    merchant.roomStock.put(0x104, stock);
    ItemShuffle.configurePcLoot(deal, brief, merchant);
    check(deal.pcAmmoWeights[0] == 3, "starting handgun should add 3 entries");
    check(deal.pcAmmoWeights[1] == 2, "merchant shotgun should add 2 entries");
    check(deal.pcAmmoWeights[2] == 5, "duplicate merchant TMP should add 5 entries once");
    check(deal.pcAmmoWeights[5] == 4, "merchant Mine Thrower should add 4 entries");
    check(deal.pcAmmoWeights[4] == 27, "starting magnum should add 27 entries");
    check(deal.pcAmmoWeights[6] == 0 && deal.pcAmmoWeights[7] == 0,
        "merchant vest must not add special-weapon ammo");
    StringBuilder config = new StringBuilder();
    ItemShuffle.appendConfig(config, deal);
    String text = config.toString();
    check(text.contains("items_pc_loot=1\n"), "PC loot switch missing from configuration");
    check(text.contains("items_pc_ratio=12\n"), "PC loot ratio missing from configuration");
    check(text.contains("items_pc_ammo_0=27\n"), "magnum weight missing from configuration");
    check(text.contains("items_pc_ammo_32=5\n"), "merchant TMP weight missing from configuration");
    StringBuilder log = new StringBuilder();
    ItemShuffle.appendSeedLog(log, deal);
    check(log.toString().contains("PC Loot"), "PC loot mode missing from seed log");

    EnemyShuffle.PcSettings original = new EnemyShuffle.PcSettings();
    original.items.pcLoot = true;
    original.items.pcLootRatio = 12;
    original.items.pcLootMoney = 3;
    original.briefcase.eggSurprise = true;
    EnemyShuffle.PcSettings snapshot = original.snapshot();
    original.items.pcLoot = false;
    original.items.pcLootRatio = 0;
    original.briefcase.eggSurprise = false;
    check(snapshot.items.pcLoot && snapshot.items.pcLootRatio == 12 && snapshot.items.pcLootMoney == 3,
        "generation snapshot lost PC loot settings");
    check(snapshot.briefcase.eggSurprise, "generation snapshot lost Egg Surprise settings");

    opts.bonusStartAmmo = false;
    ItemShuffle.Deal withoutBonus = ItemShuffle.generate(42, opts);
    ItemShuffle.configurePcLoot(withoutBonus, brief, merchant);
    check(withoutBonus.pcAmmoWeights[0] == 0 && withoutBonus.pcAmmoWeights[4] == 0,
        "disabled starting bonus still contributes starting ammo");
    check(withoutBonus.pcAmmoWeights[1] == 2 && withoutBonus.pcAmmoWeights[2] == 5
        && withoutBonus.pcAmmoWeights[5] == 4,
        "merchant ammo must remain when starting bonus is disabled");

    opts.bonusStartAmmo = true;
    ItemShuffle.Deal vanillaBriefcase = ItemShuffle.generate(42, opts);
    ItemShuffle.configurePcLoot(vanillaBriefcase, null, null);
    check(vanillaBriefcase.pcAmmoWeights[0] == 3,
        "disabled randomized briefcase should use vanilla starting handgun");
    // Exercise the actual deal writer with busy settings: all keys must fit the
    // native reader's 256-entry and 16 KiB limits, and the same seed must repeat.
    File root = new File(args[0], "game");
    check(root.mkdirs(), "could not create test data root");
    Method writer = EnemyShuffle.class.getDeclaredMethod("writeConfigAndSeedLog", File.class,
        long.class, int.class, int.class, EnemyShuffle.PcSettings.class, String.class,
        DoorShuffle.Deal.class, ItemShuffle.Deal.class);
    writer.setAccessible(true);
    EnemyShuffle.PcSettings settings = new EnemyShuffle.PcSettings();
    settings.items.pcLoot = true;
    settings.items.randomizeKeyItems = false;
    settings.merchant.replaceStock = true;
    settings.merchant.newStockChance = 5;
    settings.eggSurprise = true;
    settings.enableDoors = true;
    settings.doors.minimumRooms = 12;
    settings.doors.straightPaths = 1;
    EnemyShuffle.PcSettings frozen = settings.snapshot();
    settings.doors.minimumRooms = 0;
    settings.doors.straightPaths = 0;
    check(frozen.doors.minimumRooms == 12 && frozen.doors.straightPaths == 1,
        "door route settings lost during snapshot");
    int largest = 0;
    for (long seed = 1; seed <= 80; seed++) {
      writer.invoke(null, root, seed, 0, 0, settings.snapshot(), "test",
          DoorShuffle.generate(seed, settings.doors), ItemShuffle.generate(seed, settings.items, root, DoorShuffle.generate(seed, settings.doors)));
      Path path = EnemyShuffle.configFile(root).toPath();
      byte[] bytes = Files.readAllBytes(path);
      String written = new String(bytes, StandardCharsets.UTF_8);
      int entries = 0;
      for (String line : written.split("\\n")) {
        if (!line.startsWith("#") && line.contains("=")) entries++;
      }
      largest = Math.max(largest, entries);
      check(entries <= 256 && bytes.length <= 16384, "generated config exceeds native reader capacity");
      check(written.contains("items_pc_loot=1\n") && written.contains("items_pc_ratio=6\n"),
          "actual deal omitted PC loot settings");
      if (seed == 1) {
        writer.invoke(null, root, seed, 0, 0, settings.snapshot(), "test",
          DoorShuffle.generate(seed, settings.doors), ItemShuffle.generate(seed, settings.items, root, DoorShuffle.generate(seed, settings.doors)));
        check(java.util.Arrays.equals(bytes, Files.readAllBytes(path)), "same deal changed its config");
      }
    }
    System.out.println("PC loot configuration, weighted ammo and snapshots passed; max keys=" + largest);
  }
}
