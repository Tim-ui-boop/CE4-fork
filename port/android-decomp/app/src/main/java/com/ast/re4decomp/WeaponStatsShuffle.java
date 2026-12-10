package com.ast.re4decomp;

import java.util.Locale;

/**
 * Weapon Stats & Gameplay Rules Randomizer (True Randomizer Phase 1).
 *
 * <p>Mirrors PC Rnd_April_11_B weapon/gameplay options and writes them into
 * randomizer/config.txt for runtime/randomizer_weapons.cpp (patch 0288):
 * <ul>
 *   <li>Firepower upgrades (Low / Normal / High increment; Handgun Lv1 always 1.0, max 99.9)</li>
 *   <li>Magazine capacity upgrades (Low / Normal / High increment; max 250)</li>
 *   <li>Optional experimental fire/reload animation timing (75-150%, default off)</li>
 *   <li>Knife damage multiplier (1x .. 5x)</li>
 *   <li>250-round ammo stacks & stackable grenades/RL</li>
 *   <li>Leon & Ashley starting health</li>
 * </ul>
 */
final class WeaponStatsShuffle {
  static final class Options {
    boolean enabled = true;
    boolean randPower = true;
    int powerInc = 1;       // 0=Low, 1=Normal, 2=High
    boolean randCap = true;
    int capInc = 1;         // 0=Low, 1=Normal, 2=High
    boolean randSpeed = true;
    boolean randReload = true;
    boolean motionExperiment = false;
    int knifeMultPct = 100; // 100..500 (1x..5x)
    boolean ammoStack250 = true;
    boolean grenadeStack = true;
    int leonHpMode = 0;     // 0=Vanilla(1200), 1=Random(600..2400), 2=Low(720), 3=High(1800), 4=Max(2400)
    int ashleyHpMode = 0;   // 0=Vanilla(600), 1=Low(360), 2=High(900), 3=Max(1200)
  }

  static final class Deal {
    boolean enabled;
    boolean randPower;
    int powerInc;
    boolean randCap;
    int capInc;
    boolean randSpeed;
    boolean randReload;
    boolean motionExperiment;
    int knifeMultPct;
    boolean ammoStack250;
    boolean grenadeStack;
    int leonStartHp;   // 0 = vanilla
    int ashleyStartHp; // 0 = vanilla
  }

  private static final String[] INC_NAMES = {"Low", "Normal", "High"};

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
    d.enabled = o.enabled;
    d.randPower = o.randPower;
    d.powerInc = Math.max(0, Math.min(2, o.powerInc));
    d.randCap = o.randCap;
    d.capInc = Math.max(0, Math.min(2, o.capInc));
    d.motionExperiment = o.motionExperiment;
    d.randSpeed = o.randSpeed && o.motionExperiment;
    d.randReload = o.randReload && o.motionExperiment;
    d.knifeMultPct = Math.max(100, Math.min(500, o.knifeMultPct));
    d.ammoStack250 = o.ammoStack250;
    d.grenadeStack = o.grenadeStack;

    switch (o.leonHpMode) {
      case 1: {
        // Random Leon start HP in steps of 120 from 600 (half bar) to 2400 (full bar).
        int step = (int) Math.floorMod(mix(seed * 0x9E3779B1L ^ 0x4E0111L), 16);
        d.leonStartHp = 600 + step * 120;
        break;
      }
      case 2: d.leonStartHp = 720; break;
      case 3: d.leonStartHp = 1800; break;
      case 4: d.leonStartHp = 2400; break;
      default: d.leonStartHp = 0; break;
    }
    switch (o.ashleyHpMode) {
      case 1: d.ashleyStartHp = 360; break;
      case 2: d.ashleyStartHp = 900; break;
      case 3: d.ashleyStartHp = 1200; break;
      default: d.ashleyStartHp = 0; break;
    }
    return d;
  }

  static void appendConfig(StringBuilder c, Deal d) {
    c.append("weapons=").append(d.enabled ? 1 : 0).append('\n');
    c.append("weapons_rand_power=").append(d.randPower ? 1 : 0).append('\n');
    c.append("weapons_power_inc=").append(d.powerInc).append('\n');
    c.append("weapons_rand_cap=").append(d.randCap ? 1 : 0).append('\n');
    c.append("weapons_cap_inc=").append(d.capInc).append('\n');
    c.append("weapons_rand_speed=").append(d.randSpeed ? 1 : 0).append('\n');
    c.append("weapons_rand_reload=").append(d.randReload ? 1 : 0).append('\n');
    c.append("weapons_motion_experiment=").append(d.motionExperiment ? 1 : 0).append('\n');
    c.append("weapons_knife_mult=").append(d.knifeMultPct).append('\n');
    c.append("ammo_stack_250=").append(d.ammoStack250 ? 1 : 0).append('\n');
    c.append("grenade_stack=").append(d.grenadeStack ? 1 : 0).append('\n');
    c.append("leon_hp_start=").append(d.leonStartHp).append('\n');
    c.append("ashley_hp_start=").append(d.ashleyStartHp).append('\n');
  }

  static void appendSeedLog(StringBuilder sl, Deal d) {
    sl.append("=== Weapon Stats & Gameplay Rules ===\n");
    sl.append("Weapon Stats: ").append(d.enabled ? "ON" : "OFF")
        .append(" | Experimental Motion: ").append(d.motionExperiment ? "ON - phone testing needed" : "OFF (vanilla animations)")
        .append(" | Firepower: ").append(d.enabled && d.randPower ? INC_NAMES[d.powerInc] : "Vanilla")
        .append(" | Capacity: ").append(d.enabled && d.randCap ? INC_NAMES[d.capInc] : "Vanilla")
        .append(" | Fire Speed: ").append(d.enabled && d.motionExperiment && d.randSpeed ? "75-150% animation/timing" : "Vanilla")
        .append(" | Reload Speed: ").append(d.enabled && d.motionExperiment && d.randReload ? "75-150% animation/timing" : "Vanilla").append('\n');
    sl.append(String.format(Locale.ROOT, "Knife Damage: %.1fx | 250 Ammo Stacks: %s | Stackable Grenades/RL: %s\n",
        d.knifeMultPct / 100.0, d.ammoStack250 ? "ON" : "OFF", d.grenadeStack ? "ON" : "OFF"));
    sl.append("Leon Start HP: ").append(d.leonStartHp > 0 ? String.valueOf(d.leonStartHp) : "Vanilla (1200)")
        .append(" | Ashley Start HP: ").append(d.ashleyStartHp > 0 ? String.valueOf(d.ashleyStartHp) : "Vanilla (600)")
        .append("\n\n");
  }
}
