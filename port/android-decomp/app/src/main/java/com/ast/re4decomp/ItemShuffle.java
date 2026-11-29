package com.ast.re4decomp;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Item & Enemy-Drop Randomizer (True Randomizer Stage 3).
 *
 * <p>Coordinates with runtime/randomizer_items.cpp (patch 0263) via randomizer/config.txt
 * and randomizer/items.txt. Randomizes world supplies, dynamic container drops (0x1001..0x1005),
 * crate snakes (0x1000), and PC-style enemy-held drops (Exclusions.txt rules) while protecting
 * Ashley's m_char==1 segment, SceAtItemModelPtr rooms, and all key/script items.
 *
 * <p>Bonus enemy weapon/treasure drops are assigned to verified live (be_flag & 1), non-merchant,
 * non-scripted ESL records read directly from the player's GameCube emleon00..07.esl files.
 */
final class ItemShuffle {
  static final class Options {
    boolean enabled = true;
    boolean enemyDrops = true;
    int enemyDropPct = 65;
    boolean replaceSnakes = true;
    boolean bonusEnemyWeapons = true;
    boolean bonusStartAmmo = true; // PC bonusAmmoChanceCheckBox
    int pesetaDropPct = 25;        // PC itemPesetaDropRatioTrackBar (15/25/45/65%)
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
    boolean bonusStartAmmo;
    int pesetaDropPct;
    final List<DropEntry> enemyOverrides = new ArrayList<>();
  }

  private static final String[] ESL_NAMES = {
    "etc/emleon00.esl", "etc/emleon01.esl", "etc/emleon02.esl", "etc/emleon03.esl",
    "etc/emleon04.esl", "etc/emleon05.esl", "etc/emleon06.esl", "etc/emleon07.esl",
  };

  // Candidate progression rooms across Village, Castle, and Island for bonus enemy drops.
  private static final int[] CANDIDATE_ROOMS = {
    0x101, 0x103, 0x107, 0x10A, 0x111, 0x207, 0x20F, 0x218, 0x303, 0x31D,
  };

  // Fallback verified live GameCube ESL slots (cross-checked against emleon00..07.esl) when discFiles == null.
  private static final int[][] FALLBACK_LIVE_SLOTS = {
    {0x101, 0x14},
    {0x103, 0x5F},
    {0x107, 0xE5},
    {0x10A, 0xB1},
    {0x111, 0xA0},
    {0x207, 0xD8},
    {0x20F, 0xDC},
    {0x303, 0x23},
  };

  private static final int[][] BONUS_REWARDS = {
    {0x25, 1}, // Red9
    {0x2C, 1}, // Shotgun
    {0x2E, 1}, // Rifle
    {0x30, 1}, // TMP
    {0x29, 1}, // Broken Butterfly
    {0x94, 1}, // Riot Gun
    {0x2D, 1}, // Striker
    {0x2F, 1}, // Semi-Auto Rifle
    {0x5F, 1}, // Ruby
    {0x05, 1}, // First Aid Spray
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

  private static List<int[]> scanLiveSlots(File discFiles, long seed) {
    if (discFiles == null) return null;
    Map<Integer, List<Integer>> byRoom = new LinkedHashMap<>();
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
    List<int[]> picked = new ArrayList<>();
    for (Map.Entry<Integer, List<Integer>> e : byRoom.entrySet()) {
      List<Integer> cands = e.getValue();
      if (cands.isEmpty()) continue;
      int which = (int) Math.floorMod(mix(seed * 0x9E3779B1L ^ (e.getKey() * 0x85EBCA6BL)), cands.size());
      picked.add(new int[] {e.getKey(), cands.get(which)});
      if (picked.size() >= 8) break;
    }
    return picked.isEmpty() ? null : picked;
  }

  static Deal generate(long seed, Options opts) {
    return generate(seed, opts, null);
  }

  static Deal generate(long seed, Options opts, File discFiles) {
    Options o = opts != null ? opts : new Options();
    Deal d = new Deal();
    d.enemyDrops = o.enemyDrops;
    d.enemyDropPct = Math.max(0, Math.min(100, o.enemyDropPct));
    d.replaceSnakes = o.replaceSnakes;
    d.bonusStartAmmo = o.bonusStartAmmo;
    d.pesetaDropPct = Math.max(0, Math.min(90, o.pesetaDropPct));
    if (o.bonusEnemyWeapons && o.enemyDrops) {
      List<int[]> slots = scanLiveSlots(discFiles, seed);
      if (slots == null) {
        slots = new ArrayList<>();
        for (int[] s : FALLBACK_LIVE_SLOTS) slots.add(s);
      }
      List<Integer> bag = new ArrayList<>();
      for (int i = 0; i < BONUS_REWARDS.length; i++) bag.add(i);
      for (int s = 0; s < slots.size() && !bag.isEmpty(); s++) {
        int pick = (int) Math.floorMod(mix(seed * 0x9E3779B1L + (s + 310) * 0x85EBCA6BL), bag.size());
        int ri = bag.remove(pick);
        int[] slot = slots.get(s);
        d.enemyOverrides.add(new DropEntry(
            slot[0], slot[1], BONUS_REWARDS[ri][0], BONUS_REWARDS[ri][1], REWARD_NAMES[ri]));
      }
    }
    return d;
  }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("items=1\n");
    c.append("items_enemy_drops=").append(d.enemyDrops ? 1 : 0).append('\n');
    c.append("items_enemy_drop_pct=").append(d.enemyDropPct).append('\n');
    c.append("items_replace_snakes=").append(d.replaceSnakes ? 1 : 0).append('\n');
    c.append("items_bonus_start_ammo=").append(d.bonusStartAmmo ? 1 : 0).append('\n');
    c.append("items_peseta_pct=").append(d.pesetaDropPct).append('\n');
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
    sl.append("World & Crate Supplies: Randomized | Replace Crate Snakes: ")
        .append(d.replaceSnakes ? "ON" : "OFF").append('\n');
    sl.append("PC Enemy Drops: ").append(d.enemyDrops ? ("ON (" + d.enemyDropPct + "%)") : "OFF")
        .append(" | Start-Weapon Ammo Boost: ").append(d.bonusStartAmmo ? "ON" : "OFF")
        .append(" | Peseta Ratio: ").append(d.pesetaDropPct).append("%\n");
    if (!d.enemyOverrides.isEmpty()) {
      sl.append("Bonus Enemy Weapon/Treasure Drops (verified live ESL slots):\n");
      for (DropEntry e : d.enemyOverrides) {
        sl.append(String.format(Locale.ROOT, "  - r%03x enemy 0x%02x -> %s (0x%02X)\n",
            e.room, e.index, e.label, e.itemId));
      }
    }
    sl.append('\n');
  }
}
