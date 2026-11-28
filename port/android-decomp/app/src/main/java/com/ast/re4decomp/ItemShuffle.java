package com.ast.re4decomp;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Item & Enemy-Drop Randomizer (True Randomizer Stage 3).
 *
 * <p>Coordinates with runtime/randomizer_items.cpp (patch 0263) via randomizer/config.txt
 * and randomizer/items.txt. Randomizes world supplies, crate snakes (0x1000), and PC-style
 * enemy-held drops (Exclusions.txt rules), while protecting Ashley's m_char==1 segment
 * (r20e Stone Tablet 0x1D), script-granted key items (0x85, 0x88), and all 21
 * SceAtItemFlgCk(0x80+idx) event gates.
 */
final class ItemShuffle {
  static final class Options {
    boolean enabled = true;
    boolean enemyDrops = true;
    int enemyDropPct = 65;
    boolean replaceSnakes = true;
    boolean bonusEnemyWeapons = true;
  }

  static final class DropEntry {
    final int room;
    final int index;
    final int itemId;
    final int itemNum;
    final String label;
    DropEntry(int room, int index, int itemId, int itemNum, String label) {
      this.room = room; this.index = index;
      this.itemId = itemId; this.itemNum = itemNum; this.label = label;
    }
  }

  static final class Deal {
    boolean enemyDrops;
    int enemyDropPct;
    boolean replaceSnakes;
    final List<DropEntry> enemyOverrides = new ArrayList<>();
  }

  // Verified safe non-scripted early/mid/late room enemy slots for bonus weapon/treasure drops.
  private static final int[][] BONUS_ENEMY_SLOTS = {
    {0x100, 0x04}, // Forest villager
    {0x101, 0x05}, // Village square villager
    {0x102, 0x03}, // Farm villager
    {0x107, 0x04}, // Canyon villager
    {0x201, 0x06}, // Castle entrance zealot
    {0x207, 0x05}, // Water hall zealot
    {0x301, 0x04}, // Island entrance soldier
    {0x303, 0x05}, // Island comms soldier
  };

  private static final int[][] BONUS_REWARDS = {
    {0x25, 1},  // Red9
    {0x2C, 1},  // Shotgun
    {0x2E, 1},  // Rifle
    {0x30, 1},  // TMP
    {0x29, 1},  // Broken Butterfly
    {0x27, 1},  // Blacktail
    {0x94, 1},  // Riot Gun
    {0x2D, 1},  // Striker
    {0x2F, 1},  // Semi-Auto Rifle
    {0x2A, 1},  // Killer7
    {0x36, 1},  // Mine Thrower
    {0x35, 1},  // Rocket Launcher
  };

  private static final String[] REWARD_NAMES = {
    "Red9", "Shotgun", "Rifle", "TMP", "Broken Butterfly", "Blacktail",
    "Riot Gun", "Striker", "Semi-Auto Rifle", "Killer7", "Mine Thrower", "Rocket Launcher"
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

  static Deal generate(long seed, Options opts) {
    Options o = opts != null ? opts : new Options();
    Deal d = new Deal();
    d.enemyDrops = o.enemyDrops;
    d.enemyDropPct = o.enemyDropPct;
    d.replaceSnakes = o.replaceSnakes;
    if (o.enemyDrops && o.bonusEnemyWeapons) {
      List<Integer> bag = new ArrayList<>();
      for (int i = 0; i < BONUS_REWARDS.length; i++) bag.add(i);
      for (int s = 0; s < BONUS_ENEMY_SLOTS.length && !bag.isEmpty(); s++) {
        int pick = Math.floorMod(mix(seed * 0x9E3779B1L + (s + 300) * 0x85EBCA6BL), bag.size());
        int ri = bag.remove(pick);
        d.enemyOverrides.add(new DropEntry(
            BONUS_ENEMY_SLOTS[s][0], BONUS_ENEMY_SLOTS[s][1],
            BONUS_REWARDS[ri][0], BONUS_REWARDS[ri][1], REWARD_NAMES[ri]));
      }
    }
    return d;
  }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("items=1\n");
    c.append("items_enemy_drops=").append(d.enemyDrops ? 1 : 0).append('\n');
    c.append("items_enemy_drop_pct=").append(d.enemyDropPct).append('\n');
    c.append("items_replace_snakes=").append(d.replaceSnakes ? 1 : 0).append('\n');
  }

  static byte[] formatItemsFile(Deal d) {
    StringBuilder b = new StringBuilder();
    b.append("# True Randomizer Stage 3 item & enemy-drop overrides\n");
    b.append("# Format: DROP <room_hex> <esl_no_hex> <item_id_hex> <num>\n");
    for (DropEntry e : d.enemyOverrides) {
      b.append(String.format(Locale.ROOT, "DROP %03x %02x %02x %d\n",
          e.room, e.index, e.itemId, e.itemNum));
    }
    return b.toString().getBytes(StandardCharsets.UTF_8);
  }

  static void appendSeedLog(StringBuilder sl, Deal d) {
    sl.append("=== Item & Enemy-Drop Randomizer ===\n");
    sl.append("World Supplies: Randomized | Replace Crate Snakes: ")
        .append(d.replaceSnakes ? "ON" : "OFF").append('\n');
    sl.append("PC Enemy Drops: ").append(d.enemyDrops ? ("ON (" + d.enemyDropPct + "%)") : "OFF")
        .append('\n');
    if (!d.enemyOverrides.isEmpty()) {
      sl.append("Bonus Enemy Weapon Drops:\n");
      for (DropEntry e : d.enemyOverrides) {
        sl.append(String.format(Locale.ROOT, "  - r%03x enemy 0x%02x -> %s (0x%02X)\n",
            e.room, e.index, e.label, e.itemId));
      }
    }
    sl.append('\n');
  }
}
