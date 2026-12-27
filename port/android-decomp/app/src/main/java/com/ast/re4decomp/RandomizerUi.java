package com.ast.re4decomp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.Locale;
import java.util.Random;

/**
 * Clean, user-friendly True Randomizer Hub, dedicated per-randomizer Settings Pages,
 * and plain-language Guide Page.
 *
 * <p>Layout on the main launcher screen:
 *   1. Preset row: PC Default | PC Normal | PC Hard
 *   2. 6 per-randomizer Settings buttons (2-column grid with live ON/OFF badges)
 *   3. Guide button ("Guide: What Each Setting Does")
 *   4. Primary "Randomize Now" button
 *   5. Seed input + "Roll" button right below "Randomize Now"
 *   6. "Turn Off" button + live status line
 */
final class RandomizerUi {
  private RandomizerUi() {}

  private static final String[] INC_LABELS = {"Low", "Normal", "High"};
  private static final String[] AMMO_PRESET_NAMES = {"Low", "Normal", "High"};
  private static final int[] PESETA_MAX_STEPS = {500, 1000, 2500, 5000, 10000, 20000};

  private static int clamp(int v, int lo, int hi) {
    return v < lo ? lo : (v > hi ? hi : v);
  }

  private static int ammoPresetIndex(int[] caps) {
    int best = 1, bestDiff = Integer.MAX_VALUE;
    for (int p = 0; p < 3; p++) {
      int[] preset = ItemShuffle.ammoPreset(p);
      int diff = 0;
      for (int i = 0; i < preset.length; i++) {
        diff += Math.abs(preset[i] - (caps != null && i < caps.length ? caps[i] : preset[i]));
      }
      if (diff < bestDiff) { bestDiff = diff; best = p; }
    }
    return best;
  }
  /** PC startingWeaponsChanceTrackBar 0..5, shown as the chance of a second starter gun. */
  private static final int[] WEAPON_CHANCE_PCT = {0, 15, 30, 45, 60, 75};

  private static String ghLabel(int ratio) {
    String side = ratio <= 1 ? "Mostly Healing" : (ratio >= 4 ? "Mostly Grenades" : "Balanced");
    return "Spare Slot Fill: " + side + " (" + ratio + "/5 toward grenades)";
  }
  private static final int[] KNIFE_STEPS = {100, 150, 200, 300, 500};
  private static final String[] LEON_HP_LABELS = {
      "Leon HP: Vanilla", "Leon HP: Random", "Leon HP: Low (720)",
      "Leon HP: High (1800)", "Leon HP: Max (2400)"};
  private static final String[] ASHLEY_HP_LABELS = {
      "Ashley HP: Vanilla", "Ashley HP: Low (360)",
      "Ashley HP: High (900)", "Ashley HP: Max (1200)"};
  private static final String[] CASE_LABELS = {
      "Case: Random", "Case: S (10x6)", "Case: M (11x7)",
      "Case: L (12x8)", "Case: XL (15x8)"};
  private static final String[] HP_RANGE_LABELS = {
      "HP Range: Normal (70-135%)", "HP Range: Low (50-100%)", "HP Range: High (100-200%)"};
  private static final int[] PROG_STEPS = {0, 15, 25, 40, 50};
  private static final int[] PCT_STEPS = {0, 1, 3, 5, 7, 10, 12, 20, 35, 50};
  private static final int[] PESETA_STEPS = {15, 25, 45, 65};
  private static final int[] DROP_PCT_STEPS = {0, 35, 50, 65, 85, 100};
  private static final int[] AMMO_SCALE_STEPS = {65, 100, 150};
  private static final String[] AMMO_SCALE_NAMES = {"Low (65%)", "Normal (100%)", "High (150%)"};
  private static final int[] STOCK_COUNT_STEPS = {4, 8, 12};
  private static final int[][] PRICE_RANGES = {
      {55, 90},   // Low
      {60, 160},  // Normal
      {110, 220}, // High
      {55, 250},  // Chaotic
  };
  private static final String[] PRICE_RANGE_NAMES = {
      "Low (55-90%)", "Normal (60-160%)", "High (110-220%)", "Chaotic (55-250%)"};
  private static final String[] GUN_KIND_NAMES = {
      "Handguns", "Shotguns", "Rifles", "TMP", "Magnums", "Mine Thrower"};

  private static int dp(Activity act, int v) {
    return Math.round(v * act.getResources().getDisplayMetrics().density);
  }

  private static int priceRangeIndex(int lo, int hi) {
    for (int i = 0; i < PRICE_RANGES.length; i++) {
      if (PRICE_RANGES[i][0] == lo && PRICE_RANGES[i][1] == hi) return i;
    }
    return 1;
  }

  private static TextView sectionHeader(Activity act, String title) {
    TextView tv = new TextView(act);
    tv.setText(title);
    tv.setTextSize(14);
    tv.setTypeface(Typeface.DEFAULT_BOLD);
    tv.setPadding(0, dp(act, 10), 0, dp(act, 4));
    return tv;
  }

  private static TextView helperNote(Activity act, String text) {
    TextView tv = new TextView(act);
    tv.setText(text);
    tv.setTextSize(12);
    tv.setPadding(0, dp(act, 2), 0, dp(act, 6));
    return tv;
  }

  private static void showPage(Activity act, String title, LinearLayout content) {
    ScrollView sv = new ScrollView(act);
    int pad = dp(act, 14);
    content.setPadding(pad, dp(act, 8), pad, dp(act, 8));
    sv.addView(content);
    new AlertDialog.Builder(act)
        .setTitle(title)
        .setView(sv)
        .setPositiveButton("Done", null)
        .show();
  }

  /** One status switch per section, placed at the top of its own page. */
  private static boolean sectionEnabled(EnemyShuffle.PcSettings pc, int which) {
    switch (which) {
      case 0: return pc.enableMerchant;
      case 1: return pc.enableWeapons;
      case 2: return pc.enableBriefcase;
      case 3: return pc.enableItems;
      default: return pc.enableDoors;
    }
  }

  private static void setSectionEnabled(EnemyShuffle.PcSettings pc, int which, boolean on) {
    switch (which) {
      case 0: pc.enableMerchant = on; break;
      case 1: pc.enableWeapons = on; break;
      case 2: pc.enableBriefcase = on; break;
      case 3: pc.enableItems = on; break;
      default: pc.enableDoors = on; break;
    }
  }

  private static Button sectionToggle(Activity act, LinearLayout box, String name,
      EnemyShuffle.PcSettings pc, int which, Runnable savePc, Runnable syncHub) {
    Button button = new Button(act);
    button.setTypeface(Typeface.DEFAULT_BOLD);
    button.setTextSize(13);
    Runnable refresh = () -> button.setText(name + " Randomizer: "
        + (sectionEnabled(pc, which) ? "ON — tap to turn off" : "OFF — tap to turn on"));
    refresh.run();
    button.setOnClickListener(v -> {
      setSectionEnabled(pc, which, !sectionEnabled(pc, which));
      savePc.run();
      syncHub.run();
      refresh.run();
    });
    box.addView(button);
    return button;
  }

  /** Stable local fingerprint of every setting that affects a deal. */
  private static String settingsSignature(EnemyShuffle.PcSettings pc,
      int[] options, int[] options2, int[] ratios, String seed) {
    StringBuilder b = new StringBuilder();
    b.append("seed=").append(seed).append('|');
    b.append(options[0]).append(',').append(options2[0]).append(',');
    for (int ratio : ratios) b.append(ratio).append(',');
    b.append('|');
    try {
      appendSignature(b, pc.snapshot());
    } catch (IllegalAccessException ex) {
      return "unavailable:" + b.toString();
    }
    return b.toString();
  }

  private static void appendSignature(StringBuilder b, Object value) throws IllegalAccessException {
    if (value == null) {
      b.append("null;");
      return;
    }
    Class<?> type = value.getClass();
    if (type.isArray()) {
      int n = java.lang.reflect.Array.getLength(value);
      b.append('[');
      for (int i = 0; i < n; i++) appendSignature(b, java.lang.reflect.Array.get(value, i));
      b.append("];");
      return;
    }
    if (value instanceof Number || value instanceof Boolean || value instanceof String
        || value instanceof Character || type.isEnum()) {
      b.append(String.valueOf(value)).append(';');
      return;
    }
    if (!type.getName().startsWith("com.ast.re4decomp.")) {
      b.append(String.valueOf(value)).append(';');
      return;
    }
    java.lang.reflect.Field[] fields = type.getDeclaredFields();
    java.util.Arrays.sort(fields, (a, c) -> a.getName().compareTo(c.getName()));
    for (java.lang.reflect.Field field : fields) {
      if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
      field.setAccessible(true);
      b.append(field.getName()).append('=');
      appendSignature(b, field.get(value));
    }
  }

  private static void openToolsPage(Activity act, ImportManager imports, SharedPreferences randPrefs) {
    LinearLayout box = new LinearLayout(act);
    box.setOrientation(LinearLayout.VERTICAL);

    box.addView(sectionHeader(act, "Playthrough Recording"));
    final CheckBox captureBox = new CheckBox(act);
    captureBox.setText("Room Capture (test): record this playthrough");
    captureBox.setChecked(randPrefs.getBoolean("capture", false));
    captureBox.setOnCheckedChangeListener((v, on) -> {
      randPrefs.edit().putBoolean("capture", on).apply();
      EnemyShuffle.setCapture(imports.root, on);
      EnemyShuffle.logSetting(imports.root, "CAPTURE " + (on ? "ON" : "OFF"));
    });
    box.addView(captureBox);
    box.addView(helperNote(act, "Records every room, enemy, item, door and merchant event while "
        + "you play. Send the error report afterwards. This does not change the game."));

    box.addView(sectionHeader(act, "Help & Logs"));
    Button guideBtn = new Button(act);
    guideBtn.setText("Guide — What Each Setting Does");
    guideBtn.setTextSize(12);
    guideBtn.setOnClickListener(v -> openGuidePage(act));
    box.addView(guideBtn, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    Button seedLogBtn = new Button(act);
    seedLogBtn.setText("View Seed Log");
    seedLogBtn.setTextSize(12);
    seedLogBtn.setOnClickListener(v -> showSeedLog(act, imports.root));
    box.addView(seedLogBtn, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    showPage(act, "Tools & Help", box);
  }

  private static void openExtraRulesPage(Activity act, ImportManager imports,
      EnemyShuffle.PcSettings pc, Runnable savePc, Runnable syncHub) {
    LinearLayout box = new LinearLayout(act);
    box.setOrientation(LinearLayout.VERTICAL);
    box.addView(helperNote(act, "Extra rules are optional. Bouncy Grenades applies immediately; "
        + "Egg Surprise needs Randomize Now."));

    final CheckBox bouncyBox = new CheckBox(act);
    bouncyBox.setText("Bouncy Grenades (ricochet + contact hits)");
    bouncyBox.setTextSize(13);
    bouncyBox.setChecked(pc.bouncyGrenades);
    final TextView bouncyFuseLabel = new TextView(act);
    bouncyFuseLabel.setTextSize(12);
    bouncyFuseLabel.setText("Flash/Incendiary fuse: " + pc.bouncyGrenadeFuseSeconds + " s");
    final Runnable saveBouncy = () -> {
      savePc.run();
      EnemyShuffle.setBouncyGrenades(imports.root, pc.bouncyGrenades, pc.bouncyGrenadeFuseSeconds);
    };
    bouncyBox.setOnCheckedChangeListener((v, on) -> {
      pc.bouncyGrenades = on;
      saveBouncy.run();
      EnemyShuffle.logSetting(imports.root, "BOUNCY_GRENADES " + (on ? "ON" : "OFF")
          + " fuse=" + pc.bouncyGrenadeFuseSeconds);
    });
    box.addView(bouncyBox);

    LinearLayout fuseRow = new LinearLayout(act);
    fuseRow.setOrientation(LinearLayout.HORIZONTAL);
    fuseRow.setGravity(Gravity.CENTER_VERTICAL);
    Button fuseDown = new Button(act);
    fuseDown.setText("-");
    fuseDown.setOnClickListener(v -> {
      if (pc.bouncyGrenadeFuseSeconds > 1) {
        pc.bouncyGrenadeFuseSeconds--;
        bouncyFuseLabel.setText("Flash/Incendiary fuse: " + pc.bouncyGrenadeFuseSeconds + " s");
        saveBouncy.run();
      }
    });
    fuseRow.addView(fuseDown, new LinearLayout.LayoutParams(dp(act, 56),
        ViewGroup.LayoutParams.WRAP_CONTENT));
    fuseRow.addView(bouncyFuseLabel, new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    Button fuseUp = new Button(act);
    fuseUp.setText("+");
    fuseUp.setOnClickListener(v -> {
      if (pc.bouncyGrenadeFuseSeconds < 10) {
        pc.bouncyGrenadeFuseSeconds++;
        bouncyFuseLabel.setText("Flash/Incendiary fuse: " + pc.bouncyGrenadeFuseSeconds + " s");
        saveBouncy.run();
      }
    });
    fuseRow.addView(fuseUp, new LinearLayout.LayoutParams(dp(act, 56),
        ViewGroup.LayoutParams.WRAP_CONTENT));
    box.addView(fuseRow);
    box.addView(helperNote(act, "Hand grenades ricochet and nick enemies while keeping their "
        + "normal fuse. Flash and incendiary effects trigger on every ricochet, then detonate "
        + "when this timer expires. Works without Randomize Now; switching it off keeps the timer."));
    EnemyShuffle.setBouncyGrenades(imports.root, pc.bouncyGrenades, pc.bouncyGrenadeFuseSeconds);

    box.addView(sectionHeader(act, "Egg Surprise"));
    CheckBox eggSurprise = new CheckBox(act);
    eggSurprise.setText("Egg Surprise (thrown white eggs: 40% enemies / 40% loot / 20% lit dynamite)");
    eggSurprise.setChecked(pc.eggSurprise);
    eggSurprise.setOnCheckedChangeListener((v, on) -> {
      pc.eggSurprise = on;
      pc.briefcase.eggSurprise = on;
      pc.preset = "custom";
      savePc.run();
      syncHub.run();
    });
    box.addView(eggSurprise);
    box.addView(helperNote(act, "White eggs only. Starts every new game with 10 white eggs. "
        + "Loaded room enemies hatch first (Krauser human/mutated and Verdugo included); any "
        + "hatch failure falls back to standard loot, never nothing. Throws also play twice as "
        + "fast while this is on. Randomize Now again after changing this."));
    showPage(act, "Extra Rules", box);
  }

  private static void appendOmitted(StringBuilder out, String name) {
    if (out.length() > 0) out.append(", ");
    out.append(name);
  }

  private static void sectionBreak(Activity act, LinearLayout body, String title) {
    body.addView(sectionHeader(act, title));
  }

  static void attach(Activity act, LinearLayout body, ImportManager imports,
      String randPrefsName, String ratioPrefsName, String seedKey,
      String optsKey, String opts2Key) {
    final SharedPreferences randPrefs = act.getSharedPreferences(randPrefsName, Activity.MODE_PRIVATE);
    final SharedPreferences ratioPrefs = act.getSharedPreferences(ratioPrefsName, Activity.MODE_PRIVATE);

    final EnemyShuffle.PcSettings pc = EnemyShuffle.PcSettings.presetDefault();
    pc.preset = randPrefs.getString("pcPreset", pc.preset);
    pc.randomHp = randPrefs.getBoolean("pcRandomHp", pc.randomHp);
    pc.hpRangeMode = randPrefs.getInt("pcHpRange", pc.hpRangeMode);
    pc.progressiveHpPct = randPrefs.getInt("pcProgHp", pc.progressiveHpPct);
    pc.safeCabin = randPrefs.getBoolean("pcSafeCabin", pc.safeCabin);
    pc.safeBingo = randPrefs.getBoolean("pcSafeBingo", pc.safeBingo);
    pc.eggSurprise = randPrefs.getBoolean("pcEggSurprise", false);
    pc.bouncyGrenades = randPrefs.getBoolean("pcBouncyGrenades", false);
    pc.bouncyGrenadeFuseSeconds = clamp(randPrefs.getInt("pcBouncyGrenadeFuseSeconds", 5), 1, 10);
    pc.enemySoundExperiment = randPrefs.getBoolean("pcEnemySoundExperiment", false);
    pc.plagaPct = randPrefs.getInt("pcPlagaPct", pc.plagaPct);
    pc.helmetPct = randPrefs.getInt("pcHelmetPct", pc.helmetPct);
    pc.shieldPct = randPrefs.getInt("pcShieldPct", pc.shieldPct);
    pc.plagaHpMultPct = randPrefs.getInt("pcPlagaHpMult", pc.plagaHpMultPct);
    pc.shieldHpMultPct = randPrefs.getInt("pcShieldHpMult", pc.shieldHpMultPct);
    pc.enableMerchant = randPrefs.getBoolean("pcEnMerchant", pc.enableMerchant);
    pc.enableBriefcase = randPrefs.getBoolean("pcEnBriefcase", pc.enableBriefcase);
    pc.enableItems = randPrefs.getBoolean("pcEnItems", pc.enableItems);
    pc.enableDoors = randPrefs.getBoolean("pcEnDoors", pc.enableDoors);
    pc.enableWeapons = randPrefs.getBoolean("pcEnWeapons", pc.enableWeapons);
    pc.doors.sameStageOnly = randPrefs.getBoolean("pcDoorsSameStage", pc.doors.sameStageOnly);
    pc.doors.minimumRooms = clamp(randPrefs.getInt("pcDoorsMinimumRooms", 0), 0, 25);
    pc.doors.straightPaths = clamp(randPrefs.getInt("pcDoorsStraightPaths", 0), 0, 10);
    pc.items.pcLoot = randPrefs.getBoolean("pcItemPcLoot", false);
    pc.items.pcLootRatio = clamp(randPrefs.getInt("pcItemPcLootRatio", pc.items.pcLootRatio), 0, 20);
    pc.items.pcLootMoney = clamp(randPrefs.getInt("pcItemPcLootMoney", pc.items.pcLootMoney), 0, 20);
    pc.items.randomizeKeyItems = randPrefs.getBoolean("pcItemKeys", pc.items.randomizeKeyItems);
    pc.items.enemiesDropKeyItems = randPrefs.getBoolean("pcItemEnemyKeys", pc.items.enemiesDropKeyItems);
    pc.items.enemyDrops = randPrefs.getBoolean("pcItemDrops", pc.items.enemyDrops);
    pc.items.enemyDropPct = randPrefs.getInt("pcItemDropPct", pc.items.enemyDropPct);
    pc.items.replaceSnakes = randPrefs.getBoolean("pcItemSnakes", pc.items.replaceSnakes);
    pc.items.bonusStartAmmo = randPrefs.getBoolean("pcItemBonusAmmo", pc.items.bonusStartAmmo);
    pc.items.pesetaDropPct = randPrefs.getInt("pcItemPesetaPct", pc.items.pesetaDropPct);
    pc.items.ammoScalePct = randPrefs.getInt("pcItemAmmoScale", pc.items.ammoScalePct);
    pc.items.bonusAmmoChance = randPrefs.getInt("pcItemAmmoChance", pc.items.bonusAmmoChance);
    pc.items.yellowHerbPct = randPrefs.getInt("pcItemYellow", pc.items.yellowHerbPct);
    pc.items.pesetaMax = randPrefs.getInt("pcItemPesetaMax", pc.items.pesetaMax);
    for (int i = 0; i < pc.items.ammoMax.length; i++) {
      pc.items.ammoMax[i] = randPrefs.getInt("pcItemAmmoMax" + i, pc.items.ammoMax[i]);
    }
    pc.merchant.earlyTune = randPrefs.getBoolean("pcEarlyTune", pc.merchant.earlyTune);
    pc.merchant.fullShop = randPrefs.getBoolean("pcFullShop", pc.merchant.fullShop);
    pc.merchant.newStockChance = randPrefs.getInt("pcStockCount", pc.merchant.newStockChance);
    pc.merchant.weaponPriceMode = randPrefs.getInt("pcWeaponPriceMode", pc.merchant.weaponPriceMode);
    pc.merchant.casePriceMode = randPrefs.getInt("pcCasePriceMode", pc.merchant.casePriceMode);
    pc.merchant.itemPriceMode = randPrefs.getInt("pcItemPriceMode", pc.merchant.itemPriceMode);
    pc.merchant.upgradePriceMode = randPrefs.getInt("pcUpgradePriceMode", pc.merchant.upgradePriceMode);
    pc.merchant.replaceStock = randPrefs.getBoolean("pcMerchantReplace", pc.merchant.replaceStock);
    pc.merchant.priceMinPct = randPrefs.getInt("pcPriceMin", pc.merchant.priceMinPct);
    pc.merchant.priceMaxPct = randPrefs.getInt("pcPriceMax", pc.merchant.priceMaxPct);
    pc.merchant.tuneMinPct = randPrefs.getInt("pcTuneMin", pc.merchant.tuneMinPct);
    pc.merchant.tuneMaxPct = randPrefs.getInt("pcTuneMax", pc.merchant.tuneMaxPct);
    pc.merchant.priceWeapons = randPrefs.getBoolean("pcPriceWep", pc.merchant.priceWeapons);
    pc.merchant.priceCases = randPrefs.getBoolean("pcPriceCase", pc.merchant.priceCases);
    pc.merchant.priceItems = randPrefs.getBoolean("pcPriceItem", pc.merchant.priceItems);
    pc.merchant.priceUpgrades = randPrefs.getBoolean("pcPriceUpg", pc.merchant.priceUpgrades);
    pc.briefcase.twoWeapons = randPrefs.getBoolean("pcTwoWep", pc.briefcase.twoWeapons);
    pc.briefcase.weaponChance = randPrefs.getInt("pcWepChance", pc.briefcase.weaponChance);
    pc.briefcase.ghRatio = randPrefs.getInt("pcGhRatio", pc.briefcase.ghRatio);
    pc.briefcase.caseMode = randPrefs.getInt("pcCaseMode", pc.briefcase.caseMode);
    pc.briefcase.preventSameKind = randPrefs.getBoolean("pcNoSameKind", pc.briefcase.preventSameKind);
    pc.briefcase.forceHandgun = randPrefs.getBoolean("pcForceHandgun", pc.briefcase.forceHandgun);
    pc.briefcase.randomPesetas = randPrefs.getBoolean("pcRandPesetas", pc.briefcase.randomPesetas);
    pc.briefcase.kindMask = randPrefs.getInt("pcGunKindMask", pc.briefcase.kindMask);
    if (randPrefs.contains("pcBriefWeaponMask")) {
      pc.briefcase.weaponMask = randPrefs.getInt("pcBriefWeaponMask", pc.briefcase.weaponMask);
    } else {
      // Migrate the old broad class pool once; new saves always use individual weapons.
      int mask = 0;
      for (int i = 0; i < BriefcaseShuffle.WEAPONS.length; i++) {
        if ((pc.briefcase.kindMask & (1 << BriefcaseShuffle.WEAPONS[i].kind)) != 0) mask |= 1 << i;
      }
      pc.briefcase.weaponMask = mask;
    }
    pc.weapons.randPower = randPrefs.getBoolean("pcWepPow", pc.weapons.randPower);
    pc.weapons.powerInc = randPrefs.getInt("pcWepPowInc", pc.weapons.powerInc);
    pc.weapons.randCap = randPrefs.getBoolean("pcWepCap", pc.weapons.randCap);
    pc.weapons.capInc = randPrefs.getInt("pcWepCapInc", pc.weapons.capInc);
    pc.weapons.randSpeed = randPrefs.getBoolean("pcWepSpd", pc.weapons.randSpeed);
    pc.weapons.randReload = randPrefs.getBoolean("pcWepReload", pc.weapons.randReload);
    pc.weapons.motionExperiment = randPrefs.getBoolean("pcWepMotionExperiment", false);
    pc.weapons.knifeMultPct = randPrefs.getInt("pcKnifeMult", pc.weapons.knifeMultPct);
    pc.weapons.ammoStack250 = randPrefs.getBoolean("pcAmmo250", pc.weapons.ammoStack250);
    pc.weapons.grenadeStack = randPrefs.getBoolean("pcNadeStack", pc.weapons.grenadeStack);
    pc.weapons.leonHpMode = randPrefs.getInt("pcLeonHp", pc.weapons.leonHpMode);
    pc.weapons.ashleyHpMode = randPrefs.getInt("pcAshleyHp", pc.weapons.ashleyHpMode);

    final int[] options = {randPrefs.getInt(optsKey, EnemyShuffle.DEFAULT_OPTIONS)};
    final int[] options2 = {randPrefs.getInt(opts2Key, EnemyShuffle.NEW_DEFAULT_OPTIONS2)};
    final int[] ratios = EnemyShuffle.DEFAULT_RATIOS.clone();
    for (int i = 0; i < ratios.length; i++) ratios[i] = ratioPrefs.getInt("r" + i, ratios[i]);

    final Runnable[] refreshUi = new Runnable[1];
    final Runnable savePc = () -> {
      randPrefs.edit()
        .putString("pcPreset", pc.preset)
        .putBoolean("pcRandomHp", pc.randomHp)
        .putInt("pcHpRange", pc.hpRangeMode)
        .putInt("pcProgHp", pc.progressiveHpPct)
        .putBoolean("pcSafeCabin", pc.safeCabin)
        .putBoolean("pcSafeBingo", pc.safeBingo)
        .putBoolean("pcEggSurprise", pc.eggSurprise)
        .putBoolean("pcBouncyGrenades", pc.bouncyGrenades)
        .putInt("pcBouncyGrenadeFuseSeconds", pc.bouncyGrenadeFuseSeconds)
        .putBoolean("pcEnemySoundExperiment", pc.enemySoundExperiment)
        .putInt("pcPlagaPct", pc.plagaPct)
        .putInt("pcHelmetPct", pc.helmetPct)
        .putInt("pcShieldPct", pc.shieldPct)
        .putInt("pcPlagaHpMult", pc.plagaHpMultPct)
        .putInt("pcShieldHpMult", pc.shieldHpMultPct)
        .putBoolean("pcEnMerchant", pc.enableMerchant)
        .putBoolean("pcEnBriefcase", pc.enableBriefcase)
        .putBoolean("pcEnItems", pc.enableItems)
        .putBoolean("pcEnDoors", pc.enableDoors)
        .putBoolean("pcEnWeapons", pc.enableWeapons)
        .putBoolean("pcDoorsSameStage", pc.doors.sameStageOnly)
        .putInt("pcDoorsMinimumRooms", pc.doors.minimumRooms)
        .putInt("pcDoorsStraightPaths", pc.doors.straightPaths)
        .putBoolean("pcItemPcLoot", pc.items.pcLoot)
        .putInt("pcItemPcLootRatio", pc.items.pcLootRatio)
        .putInt("pcItemPcLootMoney", pc.items.pcLootMoney)
        .putBoolean("pcItemKeys", pc.items.randomizeKeyItems)
        .putBoolean("pcItemEnemyKeys", pc.items.enemiesDropKeyItems)
        .putBoolean("pcItemDrops", pc.items.enemyDrops)
        .putInt("pcItemDropPct", pc.items.enemyDropPct)
        .putBoolean("pcItemSnakes", pc.items.replaceSnakes)
        .putBoolean("pcItemBonusAmmo", pc.items.bonusStartAmmo)
        .putInt("pcItemPesetaPct", pc.items.pesetaDropPct)
        .putInt("pcItemAmmoScale", pc.items.ammoScalePct)
        .putInt("pcItemAmmoChance", pc.items.bonusAmmoChance)
        .putInt("pcItemYellow", pc.items.yellowHerbPct)
        .putInt("pcItemPesetaMax", pc.items.pesetaMax)
        .putInt("pcItemAmmoMax0", pc.items.ammoMax[0])
        .putInt("pcItemAmmoMax1", pc.items.ammoMax[1])
        .putInt("pcItemAmmoMax2", pc.items.ammoMax[2])
        .putInt("pcItemAmmoMax3", pc.items.ammoMax[3])
        .putInt("pcItemAmmoMax4", pc.items.ammoMax[4])
        .putInt("pcItemAmmoMax5", pc.items.ammoMax[5])
        .putInt("pcItemAmmoMax6", pc.items.ammoMax[6])
        .putInt("pcItemAmmoMax7", pc.items.ammoMax[7])
        .putBoolean("pcEarlyTune", pc.merchant.earlyTune)
        .putBoolean("pcFullShop", pc.merchant.fullShop)
        .putInt("pcStockCount", pc.merchant.newStockChance)
        .putInt("pcWeaponPriceMode", pc.merchant.weaponPriceMode)
        .putInt("pcCasePriceMode", pc.merchant.casePriceMode)
        .putInt("pcItemPriceMode", pc.merchant.itemPriceMode)
        .putInt("pcUpgradePriceMode", pc.merchant.upgradePriceMode)
        .putBoolean("pcMerchantReplace", pc.merchant.replaceStock)
        .putInt("pcPriceMin", pc.merchant.priceMinPct)
        .putInt("pcPriceMax", pc.merchant.priceMaxPct)
        .putInt("pcTuneMin", pc.merchant.tuneMinPct)
        .putInt("pcTuneMax", pc.merchant.tuneMaxPct)
        .putBoolean("pcPriceWep", pc.merchant.priceWeapons)
        .putBoolean("pcPriceCase", pc.merchant.priceCases)
        .putBoolean("pcPriceItem", pc.merchant.priceItems)
        .putBoolean("pcPriceUpg", pc.merchant.priceUpgrades)
        .putBoolean("pcTwoWep", pc.briefcase.twoWeapons)
        .putInt("pcWepChance", pc.briefcase.weaponChance)
        .putInt("pcGhRatio", pc.briefcase.ghRatio)
        .putInt("pcCaseMode", pc.briefcase.caseMode)
        .putBoolean("pcNoSameKind", pc.briefcase.preventSameKind)
        .putBoolean("pcForceHandgun", pc.briefcase.forceHandgun)
        .putBoolean("pcRandPesetas", pc.briefcase.randomPesetas)
        .putInt("pcGunKindMask", pc.briefcase.kindMask)
        .putInt("pcBriefWeaponMask", pc.briefcase.weaponMask)
        .putBoolean("pcWepPow", pc.weapons.randPower)
        .putInt("pcWepPowInc", pc.weapons.powerInc)
        .putBoolean("pcWepCap", pc.weapons.randCap)
        .putInt("pcWepCapInc", pc.weapons.capInc)
        .putBoolean("pcWepSpd", pc.weapons.randSpeed)
        .putBoolean("pcWepReload", pc.weapons.randReload)
        .putBoolean("pcWepMotionExperiment", pc.weapons.motionExperiment)
        .putInt("pcKnifeMult", pc.weapons.knifeMultPct)
        .putBoolean("pcAmmo250", pc.weapons.ammoStack250)
        .putBoolean("pcNadeStack", pc.weapons.grenadeStack)
        .putInt("pcLeonHp", pc.weapons.leonHpMode)
        .putInt("pcAshleyHp", pc.weapons.ashleyHpMode)
        .apply();
      if (refreshUi[0] != null) refreshUi[0].run();
    };

    final TextView randStatus = new TextView(act);
    randStatus.setTextSize(12);
    randStatus.setPadding(0, dp(act, 4), 0, dp(act, 4));

    final TextView nextSummary = new TextView(act);
    nextSummary.setTextSize(12);
    nextSummary.setPadding(0, dp(act, 4), 0, dp(act, 2));

    final TextView changedNotice = new TextView(act);
    changedNotice.setTextSize(12);
    changedNotice.setPadding(0, 0, 0, dp(act, 4));

    final EditText seedField = new EditText(act);
    seedField.setInputType(InputType.TYPE_CLASS_NUMBER);
    seedField.setSingleLine(true);
    seedField.setText(String.valueOf(randPrefs.getLong(seedKey, 1L)));

    final Button btnEnemies = new Button(act);
    final Button btnMerchant = new Button(act);
    final Button btnWeapons = new Button(act);
    final Button btnBriefcase = new Button(act);
    final Button btnItems = new Button(act);
    final Button btnDoors = new Button(act);
    final Button btnExtra = new Button(act);
    final Button btnTools = new Button(act);
    for (Button b : new Button[]{btnEnemies, btnMerchant, btnWeapons, btnBriefcase,
        btnItems, btnDoors, btnExtra, btnTools}) b.setTextSize(12);
    btnEnemies.setText("Enemies");
    btnMerchant.setText("Merchant");
    btnWeapons.setText("Weapons");
    btnBriefcase.setText("Starting Case");
    btnItems.setText("Items & Keys");
    btnDoors.setText("Doors & Rooms");
    btnExtra.setText("Extra Rules");
    btnTools.setText("Tools & Help");

    final Runnable updateNextSummary = () -> {
      StringBuilder included = new StringBuilder("Enemies");
      StringBuilder omitted = new StringBuilder();
      if (pc.enableItems) included.append(", Items & Keys");
      else omitted.append("Items & Keys");
      if (pc.enableDoors) included.append(", Doors & Rooms");
      else appendOmitted(omitted, "Doors & Rooms");
      if (pc.enableMerchant) included.append(", Merchant");
      else appendOmitted(omitted, "Merchant");
      if (pc.enableWeapons) included.append(", Weapons");
      else appendOmitted(omitted, "Weapons");
      if (pc.enableBriefcase) included.append(", Starting Case");
      else appendOmitted(omitted, "Starting Case");
      if (pc.eggSurprise) included.append(", Egg Surprise");
      if (pc.bouncyGrenades) included.append(", Bouncy Grenades");
      String seed = seedField.getText() == null ? "" : seedField.getText().toString().trim();
      nextSummary.setText("Next New Game (seed " + (seed.isEmpty() ? "?" : seed) + "): "
          + included + "." + (omitted.length() == 0 ? "" : "\nNot included: " + omitted + "."));
      boolean active = imports.root != null && EnemyShuffle.active(imports.root);
      String applied = randPrefs.getString("pcAppliedSig", "");
      String current = settingsSignature(pc, options, options2, ratios, seed);
      if (active && !applied.isEmpty() && !applied.equals(current)) {
        changedNotice.setText("Settings changed. Tap Randomize Now to include them in the next New Game.");
      } else if (active) {
        changedNotice.setText("These settings match the active randomization.");
      } else if (applied.isEmpty()) {
        changedNotice.setText("Tap Randomize Now to deal the next New Game.");
      } else {
        changedNotice.setText("No active randomization. These settings are ready for Randomize Now.");
      }
    };

    final Runnable syncHubButtons = () -> {
      if (refreshUi[0] != null) refreshUi[0].run();
    };
    refreshUi[0] = () -> {
      updateNextSummary.run();
    };

    // Primary action and the complete picture of what the next New Game will contain.
    body.addView(sectionHeader(act, "Randomize Now"));
    body.addView(randStatus);
    body.addView(nextSummary);
    body.addView(changedNotice);

    LinearLayout seedRow = new LinearLayout(act);
    seedRow.setOrientation(LinearLayout.HORIZONTAL);
    seedRow.setGravity(Gravity.CENTER_VERTICAL);
    TextView seedLabel = new TextView(act);
    seedLabel.setText(R.string.launch_randomizer_seed);
    seedRow.addView(seedLabel, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    LinearLayout.LayoutParams fieldLp = new LinearLayout.LayoutParams(
        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    fieldLp.leftMargin = dp(act, 10);
    seedRow.addView(seedField, fieldLp);
    Button rollSeed = new Button(act);
    rollSeed.setText(R.string.launch_rand_random_seed);
    rollSeed.setTextSize(12);
    rollSeed.setOnClickListener(v -> {
      long rolled = 1L + (Math.abs(new Random().nextLong()) % 99999999L);
      seedField.setText(String.valueOf(rolled));
    });
    seedRow.addView(rollSeed, new LinearLayout.LayoutParams(dp(act, 72), ViewGroup.LayoutParams.WRAP_CONTENT));
    body.addView(seedRow);

    Button randNowBtn = new Button(act);
    randNowBtn.setText("Randomize Now");
    randNowBtn.setTypeface(Typeface.DEFAULT_BOLD);
    randNowBtn.setTextSize(15);
    LinearLayout.LayoutParams nowLp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    nowLp.topMargin = dp(act, 6);
    body.addView(randNowBtn, nowLp);

    Button turnOffBtn = new Button(act);
    turnOffBtn.setText(R.string.launch_rand_off);
    turnOffBtn.setTextSize(12);
    turnOffBtn.setOnClickListener(v -> {
      EnemyShuffle.logSetting(imports.root, "TURN_OFF");
      pc.bouncyGrenades = false;
      savePc.run();
      EnemyShuffle.setBouncyGrenades(imports.root, false, pc.bouncyGrenadeFuseSeconds);
      randPrefs.edit().putString("pcAppliedSig", "").apply();
      randStatus.setText(EnemyShuffle.clear(imports.root));
      updateNextSummary.run();
    });
    body.addView(turnOffBtn, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    sectionBreak(act, body, "Randomization Sections");
    LinearLayout rowA = new LinearLayout(act); rowA.setOrientation(LinearLayout.HORIZONTAL);
    rowA.addView(btnEnemies, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    rowA.addView(btnItems, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(rowA);
    LinearLayout rowB = new LinearLayout(act); rowB.setOrientation(LinearLayout.HORIZONTAL);
    rowB.addView(btnDoors, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    rowB.addView(btnBriefcase, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(rowB);
    LinearLayout rowC = new LinearLayout(act); rowC.setOrientation(LinearLayout.HORIZONTAL);
    rowC.addView(btnMerchant, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    rowC.addView(btnWeapons, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(rowC);
    LinearLayout rowD = new LinearLayout(act); rowD.setOrientation(LinearLayout.HORIZONTAL);
    rowD.addView(btnExtra, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    rowD.addView(btnTools, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(rowD);

    body.addView(helperNote(act,
        "Open a section to change its settings. Settings are saved as you change them, but the "
        + "game changes only after Randomize Now. Egg Surprise and Bouncy Grenades live in Extra "
        + "Rules; recording, the guide and logs live in Tools & Help."));

    sectionBreak(act, body, "PC Presets");
    LinearLayout presetRow = new LinearLayout(act);
    presetRow.setOrientation(LinearLayout.HORIZONTAL);
    Button pDef = new Button(act); pDef.setText("PC Default"); pDef.setTextSize(12);
    Button pNorm = new Button(act); pNorm.setText("PC Normal"); pNorm.setTextSize(12);
    Button pHard = new Button(act); pHard.setText("PC Hard"); pHard.setTextSize(12);
    presetRow.addView(pDef, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    presetRow.addView(pNorm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    presetRow.addView(pHard, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(presetRow);
    body.addView(helperNote(act,
        "PC presets replace the randomization options shown in the sections; tap Randomize Now "
        + "afterward. Your enemy pool choices, PC Loot, enemy sounds, Egg Surprise and Bouncy "
        + "Grenades stay as you set them."));

    Runnable applyDefault = () -> {
      EnemyShuffle.PcSettings s = EnemyShuffle.PcSettings.presetDefault();
      boolean keepSoundExperiment = pc.enemySoundExperiment;
      boolean keepPcLoot = pc.items.pcLoot;
      boolean keepBouncyGrenades = pc.bouncyGrenades;
      int keepBouncyFuseSeconds = pc.bouncyGrenadeFuseSeconds;
      pc.copyFrom(s);
      pc.items.pcLoot = keepPcLoot;
      pc.enemySoundExperiment = keepSoundExperiment;
      pc.bouncyGrenades = keepBouncyGrenades;
      pc.bouncyGrenadeFuseSeconds = keepBouncyFuseSeconds;
      savePc.run();
      EnemyShuffle.logSetting(imports.root, "PRESET default");
    };
    Runnable applyNormal = () -> {
      EnemyShuffle.PcSettings s = EnemyShuffle.PcSettings.presetNormal();
      boolean keepSoundExperiment = pc.enemySoundExperiment;
      boolean keepPcLoot = pc.items.pcLoot;
      boolean keepBouncyGrenades = pc.bouncyGrenades;
      int keepBouncyFuseSeconds = pc.bouncyGrenadeFuseSeconds;
      pc.copyFrom(s);
      pc.items.pcLoot = keepPcLoot;
      pc.enemySoundExperiment = keepSoundExperiment;
      pc.bouncyGrenades = keepBouncyGrenades;
      pc.bouncyGrenadeFuseSeconds = keepBouncyFuseSeconds;
      savePc.run();
      EnemyShuffle.logSetting(imports.root, "PRESET normal");
    };
    Runnable applyHard = () -> {
      EnemyShuffle.PcSettings s = EnemyShuffle.PcSettings.presetHard();
      boolean keepSoundExperiment = pc.enemySoundExperiment;
      boolean keepPcLoot = pc.items.pcLoot;
      boolean keepBouncyGrenades = pc.bouncyGrenades;
      int keepBouncyFuseSeconds = pc.bouncyGrenadeFuseSeconds;
      pc.copyFrom(s);
      pc.items.pcLoot = keepPcLoot;
      pc.enemySoundExperiment = keepSoundExperiment;
      pc.bouncyGrenades = keepBouncyGrenades;
      pc.bouncyGrenadeFuseSeconds = keepBouncyFuseSeconds;
      savePc.run();
      EnemyShuffle.logSetting(imports.root, "PRESET hard");
    };
    pDef.setOnClickListener(v -> applyDefault.run());
    pNorm.setOnClickListener(v -> applyNormal.run());
    pHard.setOnClickListener(v -> applyHard.run());

    btnEnemies.setOnClickListener(v -> openEnemiesPage(act, imports, randPrefs, ratioPrefs, optsKey, opts2Key, pc, options, options2, ratios, savePc));
    btnMerchant.setOnClickListener(v -> openMerchantPage(act, pc, savePc, syncHubButtons));
    btnWeapons.setOnClickListener(v -> openWeaponsPage(act, pc, savePc, syncHubButtons));
    btnBriefcase.setOnClickListener(v -> openBriefcasePage(act, pc, savePc, syncHubButtons));
    btnItems.setOnClickListener(v -> openItemsPage(act, pc, savePc, syncHubButtons));
    btnDoors.setOnClickListener(v -> openDoorsPage(act, pc, savePc, syncHubButtons));
    btnExtra.setOnClickListener(v -> openExtraRulesPage(act, imports, pc, savePc, syncHubButtons));
    btnTools.setOnClickListener(v -> openToolsPage(act, imports, randPrefs));

    randStatus.setText(imports.root != null && EnemyShuffle.active(imports.root)
        ? act.getString(R.string.launch_rand_active) : act.getString(R.string.launch_rand_inactive));
    seedField.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
      public void onTextChanged(CharSequence s, int a, int b, int c) {}
      public void afterTextChanged(Editable s) {
        EnemyShuffle.logSetting(imports.root, "SEED text=" + s);
        updateNextSummary.run();
      }
    });

    final boolean[] generationRunning = {false};
    final View[] generationControls = {
        pDef, pNorm, pHard, btnEnemies, btnMerchant, btnWeapons, btnBriefcase, btnItems, btnDoors,
        randNowBtn, seedField, rollSeed, turnOffBtn, btnExtra, btnTools
    };

    randNowBtn.setOnClickListener(v -> {
      if (generationRunning[0]) return;
      long seed;
      try {
        seed = Long.parseLong(seedField.getText().toString().trim());
      } catch (NumberFormatException ex) {
        randStatus.setText(R.string.launch_rand_bad_seed);
        return;
      }
      if (seed <= 0) {
        randStatus.setText(R.string.launch_rand_bad_seed);
        return;
      }
      randPrefs.edit().putLong(seedKey, seed).apply();
      final File data = imports.root;
      if (data == null) {
        randStatus.setText(R.string.launch_rand_no_disc);
        return;
      }
      final File disc = new File(data, "disc1/files");
      if (!disc.isDirectory()) {
        randStatus.setText(R.string.launch_rand_no_disc);
        return;
      }

      final long s = seed;
      final int opts = options[0];
      final int opts2 = options2[0];
      final int[] dealRatios = ratios.clone();
      final EnemyShuffle.PcSettings dealSettings = pc.snapshot();
      final String dealSignature = settingsSignature(pc, options, options2, ratios, String.valueOf(seed));
      generationRunning[0] = true;
      for (View control : generationControls) control.setEnabled(false);
      randStatus.setText(R.string.launch_rand_working);

      new Thread(() -> {
        EnemyShuffle.Result dealt;
        try {
          dealt = EnemyShuffle.dealRooms(data, disc, s, opts, opts2, dealRatios, dealSettings);
        } catch (RuntimeException ex) {
          dealt = new EnemyShuffle.Result();
          dealt.message = "Randomizer stopped unexpectedly: " + ex.getMessage();
          Log.e("EnemyShuffle", dealt.message, ex);
        }
        final EnemyShuffle.Result r = dealt;
        act.runOnUiThread(() -> {
          generationRunning[0] = false;
          for (View control : generationControls) control.setEnabled(true);
          if (r.ok) randPrefs.edit().putString("pcAppliedSig", dealSignature).apply();
          randStatus.setText(r.ok
              ? ("Randomized! Seed " + s + " ready — start a New Game.")
              : r.message);
          updateNextSummary.run();
          new AlertDialog.Builder(act)
              .setTitle(r.ok ? ("Seed " + s + " Ready") : "Randomizer Not Ready")
              .setMessage(r.message)
              .setPositiveButton(android.R.string.ok, null)
              .show();
        });
      }, "enemy-deal").start();
    });
  }

  private static void showSeedLog(Activity act, File dataRoot) {
    String text;
    if (dataRoot == null || !EnemyShuffle.seedLogFile(dataRoot).isFile()) {
      text = "No Seed Log is available yet. Run Randomize Now first.";
    } else {
      StringBuilder contents = new StringBuilder();
      try (BufferedReader br = new BufferedReader(new FileReader(EnemyShuffle.seedLogFile(dataRoot)))) {
        String line;
        while ((line = br.readLine()) != null) contents.append(line).append('\n');
        text = contents.length() > 0 ? contents.toString() : "The Seed Log is empty.";
      } catch (IOException ex) {
        text = "Could not read the Seed Log: " + ex.getMessage();
      }
    }
    LinearLayout box = new LinearLayout(act);
    TextView tv = new TextView(act);
    tv.setText(text);
    tv.setTextSize(12);
    box.addView(tv);
    showPage(act, "Seed Log", box);
  }

  private static void openEnemiesPage(Activity act, ImportManager imports,
      SharedPreferences randPrefs, SharedPreferences ratioPrefs,
      String optsKey, String opts2Key, EnemyShuffle.PcSettings pc,
      int[] options, int[] options2, int[] ratios, Runnable savePc) {
    LinearLayout box = new LinearLayout(act);
    box.setOrientation(LinearLayout.VERTICAL);

    box.addView(sectionHeader(act, "Health & Safety Rules"));
    CheckBox randHp = new CheckBox(act);
    randHp.setText("Randomize Enemy HP");
    randHp.setChecked(pc.randomHp);
    randHp.setOnCheckedChangeListener((v, on) -> { pc.randomHp = on; pc.preset = "custom"; savePc.run(); });
    box.addView(randHp);

    Button hpRangeBtn = new Button(act);
    hpRangeBtn.setTextSize(12);
    hpRangeBtn.setText(HP_RANGE_LABELS[Math.max(0, Math.min(2, pc.hpRangeMode))]);
    hpRangeBtn.setOnClickListener(v -> {
      pc.hpRangeMode = (pc.hpRangeMode + 1) % 3;
      hpRangeBtn.setText(HP_RANGE_LABELS[pc.hpRangeMode]);
      pc.preset = "custom"; savePc.run();
    });
    box.addView(hpRangeBtn);

    Button progBtn = new Button(act);
    progBtn.setTextSize(12);
    progBtn.setText(pc.progressiveHpPct == 0 ? "Stage HP Scaling: OFF" : "Stage HP Scaling: +" + pc.progressiveHpPct + "%/stage");
    progBtn.setOnClickListener(v -> {
      int at = 0;
      for (int k = 0; k < PROG_STEPS.length; k++) if (PROG_STEPS[k] == pc.progressiveHpPct) at = k;
      pc.progressiveHpPct = PROG_STEPS[(at + 1) % PROG_STEPS.length];
      progBtn.setText(pc.progressiveHpPct == 0 ? "Stage HP Scaling: OFF" : "Stage HP Scaling: +" + pc.progressiveHpPct + "%/stage");
      pc.preset = "custom"; savePc.run();
    });
    box.addView(progBtn);

    CheckBox safeBingo = new CheckBox(act);
    safeBingo.setText("Safe Village Square (no heavy bosses in r101)");
    safeBingo.setChecked(pc.safeBingo);
    safeBingo.setOnCheckedChangeListener((v, on) -> { pc.safeBingo = on; pc.preset = "custom"; savePc.run(); });
    box.addView(safeBingo);

    CheckBox safeCabin = new CheckBox(act);
    safeCabin.setText("Safe Luis Cabin (no giants/chainsaws in r11c)");
    safeCabin.setChecked(pc.safeCabin);
    safeCabin.setOnCheckedChangeListener((v, on) -> { pc.safeCabin = on; pc.preset = "custom"; savePc.run(); });
    box.addView(safeCabin);

    CheckBox soundExperiment = new CheckBox(act);
    soundExperiment.setText("Experimental: Priority Enemy Sounds");
    soundExperiment.setChecked(pc.enemySoundExperiment);
    soundExperiment.setOnCheckedChangeListener((v, on) -> {
      pc.enemySoundExperiment = on; pc.preset = "custom"; savePc.run();
    });
    box.addView(soundExperiment);
    box.addView(helperNote(act,
        "Bosses, then elites, then basic Ganados: enables up to two new unique sound banks per "
        + "room, fewer when memory is tight. Vanilla sounds and music stay. Randomize Now again "
        + "after changing this. OFF keeps all introduced enemies muted."));

    CheckBox eggSurprise = new CheckBox(act);
    eggSurprise.setText("Egg Surprise (thrown white eggs: 40% enemies / 40% loot / 20% lit dynamite)");
    eggSurprise.setChecked(pc.eggSurprise);
    eggSurprise.setOnCheckedChangeListener((v, on) -> {
      pc.eggSurprise = on; pc.briefcase.eggSurprise = on; pc.preset = "custom"; savePc.run();
    });
    box.addView(eggSurprise);
    box.addView(helperNote(act,
        "White eggs only. Starts every new game with 10 white eggs. Loaded room enemies "
        + "hatch first (Krauser human/mutated and Verdugo included); any hatch failure "
        + "falls back to standard loot, never nothing. Throws also play twice as fast "
        + "while this is on. Randomize Now again after changing this."));

    box.addView(sectionHeader(act, "Plaga, Helmet & Shield Ratios"));
    LinearLayout pctRow = new LinearLayout(act);
    pctRow.setOrientation(LinearLayout.HORIZONTAL);
    Button plagaBtn = new Button(act); plagaBtn.setTextSize(12); plagaBtn.setText("Plaga " + pc.plagaPct + "%");
    plagaBtn.setOnClickListener(v -> {
      int at = 0; for (int k = 0; k < PCT_STEPS.length; k++) if (PCT_STEPS[k] == pc.plagaPct) at = k;
      pc.plagaPct = PCT_STEPS[(at + 1) % PCT_STEPS.length];
      plagaBtn.setText("Plaga " + pc.plagaPct + "%"); savePc.run();
    });
    Button helmetBtn = new Button(act); helmetBtn.setTextSize(12); helmetBtn.setText("Helmet " + pc.helmetPct + "%");
    helmetBtn.setOnClickListener(v -> {
      int at = 0; for (int k = 0; k < PCT_STEPS.length; k++) if (PCT_STEPS[k] == pc.helmetPct) at = k;
      pc.helmetPct = PCT_STEPS[(at + 1) % PCT_STEPS.length];
      helmetBtn.setText("Helmet " + pc.helmetPct + "%"); savePc.run();
    });
    Button shieldBtn = new Button(act); shieldBtn.setTextSize(12); shieldBtn.setText("Shield " + pc.shieldPct + "%");
    shieldBtn.setOnClickListener(v -> {
      int at = 0; for (int k = 0; k < PCT_STEPS.length; k++) if (PCT_STEPS[k] == pc.shieldPct) at = k;
      pc.shieldPct = PCT_STEPS[(at + 1) % PCT_STEPS.length];
      shieldBtn.setText("Shield " + pc.shieldPct + "%"); savePc.run();
    });
    pctRow.addView(plagaBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    pctRow.addView(helmetBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    pctRow.addView(shieldBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    box.addView(pctRow);

    LinearLayout hpMultRow = new LinearLayout(act);
    hpMultRow.setOrientation(LinearLayout.HORIZONTAL);
    Button plagaHpBtn = new Button(act); plagaHpBtn.setTextSize(12);
    plagaHpBtn.setText(String.format(Locale.ROOT, "Plaga Host HP: %.1fx", pc.plagaHpMultPct / 100.0));
    plagaHpBtn.setOnClickListener(v -> {
      pc.plagaHpMultPct = pc.plagaHpMultPct == 150 ? 200 : 150;
      plagaHpBtn.setText(String.format(Locale.ROOT, "Plaga Host HP: %.1fx", pc.plagaHpMultPct / 100.0));
      savePc.run();
    });
    Button shieldHpBtn = new Button(act); shieldHpBtn.setTextSize(12);
    shieldHpBtn.setText(String.format(Locale.ROOT, "Shield Host HP: %.1fx", pc.shieldHpMultPct / 100.0));
    shieldHpBtn.setOnClickListener(v -> {
      pc.shieldHpMultPct = pc.shieldHpMultPct == 200 ? 300 : 200;
      shieldHpBtn.setText(String.format(Locale.ROOT, "Shield Host HP: %.1fx", pc.shieldHpMultPct / 100.0));
      savePc.run();
    });
    hpMultRow.addView(plagaHpBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    hpMultRow.addView(shieldHpBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    box.addView(hpMultRow);

    box.addView(sectionHeader(act, "Enemy Pool & Appearance Ratios"));
    for (int i = 0; i < EnemyShuffle.POOL_NAMES.length; i++) {
      if (i == 16) box.addView(sectionHeader(act, "Extra Variants & Phase 2 Creatures"));
      final int idx = i, flag = EnemyShuffle.POOL_BITS[i];
      final boolean secondWord = i >= 16;
      LinearLayout row = new LinearLayout(act);
      row.setOrientation(LinearLayout.HORIZONTAL);
      CheckBox cb = new CheckBox(act);
      cb.setText(EnemyShuffle.POOL_NAMES[i]);
      cb.setTextSize(12);
      cb.setChecked((((secondWord ? options2[0] : options[0])) & flag) != 0);
      cb.setOnCheckedChangeListener((v, on) -> {
        if (secondWord) {
          options2[0] = on ? (options2[0] | flag) : (options2[0] & ~flag);
          randPrefs.edit().putInt(opts2Key, options2[0]).apply();
        } else {
          options[0] = on ? (options[0] | flag) : (options[0] & ~flag);
          randPrefs.edit().putInt(optsKey, options[0]).apply();
        }
      });
      row.addView(cb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
      Button rBtn = new Button(act);
      rBtn.setTextSize(11);
      Runnable showR = () -> rBtn.setText(ratios[idx] == 0 ? "Off" : ("1-in-" + ratios[idx]));
      showR.run();
      rBtn.setOnClickListener(v -> {
        int at = 0;
        for (int k = 0; k < EnemyShuffle.RATIO_STEPS.length; k++) {
          if (EnemyShuffle.RATIO_STEPS[k] == ratios[idx]) at = k;
        }
        ratios[idx] = EnemyShuffle.RATIO_STEPS[(at + 1) % EnemyShuffle.RATIO_STEPS.length];
        showR.run();
        ratioPrefs.edit().putInt("r" + idx, ratios[idx]).apply();
      });
      row.addView(rBtn, new LinearLayout.LayoutParams(dp(act, 84), ViewGroup.LayoutParams.WRAP_CONTENT));
      box.addView(row);
    }
    showPage(act, "Enemies Settings", box);
  }

  private interface IntSetting {
    void set(int value);
  }

  private static void addMerchantModeButton(LinearLayout box, Activity act, String label,
      String[] values, int current, IntSetting setting) {
    Button button = new Button(act);
    button.setTextSize(12);
    final int[] selected = {clamp(current, 0, values.length - 1)};
    button.setText(label + values[selected[0]]);
    button.setOnClickListener(v -> {
      selected[0] = (selected[0] + 1) % values.length;
      setting.set(selected[0]);
      button.setText(label + values[selected[0]]);
    });
    box.addView(button);
  }

  private static void openMerchantPage(Activity act, EnemyShuffle.PcSettings pc,
      Runnable savePc, Runnable syncHub) {
    LinearLayout box = new LinearLayout(act);
    box.setOrientation(LinearLayout.VERTICAL);

    sectionToggle(act, box, "Merchant", pc, 0, savePc, syncHub);
    box.addView(helperNote(act, "This switch is the same one shown on the launcher. "
        + "Close this page and tap Randomize Now to deal the new Merchant settings."));

    box.addView(sectionHeader(act, "Category Price Ranges (PC Style)"));
    final String[] weaponPrices = {"1,000-40,000", "1,000-75,000", "1,000-160,000"};
    final String[] casePrices = {"1,000-40,000", "1,000-80,000", "1,000-160,000"};
    final String[] supplyPrices = {"100-8,000", "100-15,000", "100-50,000"};
    final String[] upgradePrices = {
        "Random 1,000-20,000", "Random 5,000-40,000", "Random 10,000-80,000",
        "Fixed 25,000", "Fixed 50,000"};
    addMerchantModeButton(box, act, "Weapon prices: ", weaponPrices,
        pc.merchant.weaponPriceMode, value -> { pc.merchant.weaponPriceMode = value; savePc.run(); });
    addMerchantModeButton(box, act, "Case / vest prices: ", casePrices,
        pc.merchant.casePriceMode, value -> { pc.merchant.casePriceMode = value; savePc.run(); });
    addMerchantModeButton(box, act, "Herbs / grenades / parts: ", supplyPrices,
        pc.merchant.itemPriceMode, value -> { pc.merchant.itemPriceMode = value; savePc.run(); });
    addMerchantModeButton(box, act, "Upgrade prices: ", upgradePrices,
        pc.merchant.upgradePriceMode, value -> { pc.merchant.upgradePriceMode = value; savePc.run(); });

    box.addView(sectionHeader(act, "Randomize Prices For:"));
    CheckBox pWep = new CheckBox(act); pWep.setText("Weapons & Parts"); pWep.setChecked(pc.merchant.priceWeapons);
    pWep.setOnCheckedChangeListener((v, on) -> { pc.merchant.priceWeapons = on; savePc.run(); });
    box.addView(pWep);
    CheckBox pUpg = new CheckBox(act); pUpg.setText("Weapon Tune-Up Upgrades"); pUpg.setChecked(pc.merchant.priceUpgrades);
    pUpg.setOnCheckedChangeListener((v, on) -> { pc.merchant.priceUpgrades = on; savePc.run(); });
    box.addView(pUpg);
    CheckBox pCase = new CheckBox(act); pCase.setText("Attache Cases & Tactical Vest"); pCase.setChecked(pc.merchant.priceCases);
    pCase.setOnCheckedChangeListener((v, on) -> { pc.merchant.priceCases = on; savePc.run(); });
    box.addView(pCase);
    CheckBox pItem = new CheckBox(act); pItem.setText("Healing, Grenades & Maps"); pItem.setChecked(pc.merchant.priceItems);
    pItem.setOnCheckedChangeListener((v, on) -> { pc.merchant.priceItems = on; savePc.run(); });
    box.addView(pItem);

    box.addView(sectionHeader(act, "Shop Stock & Tune-Up Unlocks"));
    Button stockBtn = new Button(act);
    stockBtn.setTextSize(12);
    stockBtn.setText("New weapon/case per new merchant: "
        + MerchantShuffle.NEW_STOCK_LABELS[clamp(pc.merchant.newStockChance, 0,
            MerchantShuffle.NEW_STOCK_LABELS.length - 1)]);
    stockBtn.setOnClickListener(v -> {
      pc.merchant.newStockChance = (clamp(pc.merchant.newStockChance, 0,
          MerchantShuffle.NEW_STOCK_LABELS.length - 1) + 1) % MerchantShuffle.NEW_STOCK_LABELS.length;
      stockBtn.setText("New weapon/case per new merchant: "
          + MerchantShuffle.NEW_STOCK_LABELS[pc.merchant.newStockChance]);
      savePc.run();
    });
    box.addView(stockBtn);

    CheckBox earlyTune = new CheckBox(act); earlyTune.setText("Unlock Early Tune-Ups"); earlyTune.setChecked(pc.merchant.earlyTune);
    earlyTune.setOnCheckedChangeListener((v, on) -> { pc.merchant.earlyTune = on; savePc.run(); });
    box.addView(earlyTune);

    CheckBox fullShop = new CheckBox(act); fullShop.setText("Full Shop (All guns & all upgrade tiers from r104)"); fullShop.setChecked(pc.merchant.fullShop);
    fullShop.setOnCheckedChangeListener((v, on) -> { pc.merchant.fullShop = on; savePc.run(); });
    box.addView(fullShop);

    CheckBox replace = new CheckBox(act);
    replace.setText("Replace Merchant Stock (PC style: every shelf item becomes a different item)");
    replace.setChecked(pc.merchant.replaceStock);
    replace.setOnCheckedChangeListener((v, on) -> { pc.merchant.replaceStock = on; savePc.run(); });
    box.addView(replace);

    showPage(act, "Merchant Settings", box);
  }

  private static void openWeaponsPage(Activity act, EnemyShuffle.PcSettings pc,
      Runnable savePc, Runnable syncHub) {
    LinearLayout box = new LinearLayout(act);
    box.setOrientation(LinearLayout.VERTICAL);

    sectionToggle(act, box, "Weapons", pc, 1, savePc, syncHub);
    box.addView(sectionHeader(act, "Weapon Upgrade Stats"));
    CheckBox powBox = new CheckBox(act); powBox.setText("Randomize Firepower (base + tune-ups, max 99.9)");
    powBox.setChecked(pc.weapons.randPower);
    powBox.setOnCheckedChangeListener((v, on) -> { pc.weapons.randPower = on; savePc.run(); });
    box.addView(powBox);
    Button powBtn = new Button(act); powBtn.setTextSize(12);
    powBtn.setText("Firepower Growth: " + INC_LABELS[Math.max(0, Math.min(2, pc.weapons.powerInc))]);
    powBtn.setOnClickListener(v -> {
      pc.weapons.powerInc = (pc.weapons.powerInc + 1) % 3;
      powBtn.setText("Firepower Growth: " + INC_LABELS[pc.weapons.powerInc]); savePc.run();
    });
    box.addView(powBtn);

    CheckBox capBox = new CheckBox(act); capBox.setText("Randomize Capacity (normal max 250, exclusives max 999)");
    capBox.setChecked(pc.weapons.randCap);
    capBox.setOnCheckedChangeListener((v, on) -> { pc.weapons.randCap = on; savePc.run(); });
    box.addView(capBox);
    Button capBtn = new Button(act); capBtn.setTextSize(12);
    capBtn.setText("Capacity Growth: " + INC_LABELS[Math.max(0, Math.min(2, pc.weapons.capInc))]);
    capBtn.setOnClickListener(v -> {
      pc.weapons.capInc = (pc.weapons.capInc + 1) % 3;
      capBtn.setText("Capacity Growth: " + INC_LABELS[pc.weapons.capInc]); savePc.run();
    });
    box.addView(capBtn);

    TextView experimentWarning = new TextView(act);
    experimentWarning.setText("New deals randomize base stats and tune-ups together. Fire/reload timing changes need phone testing. Numeric capacity exclusives can reach 999; special effects still require their final upgrade.");
    experimentWarning.setTextSize(12);
    box.addView(experimentWarning);

    CheckBox spdBox = new CheckBox(act); spdBox.setText("Randomize Fire Rate (base + tune-ups)");
    spdBox.setChecked(pc.weapons.randSpeed);
    spdBox.setOnCheckedChangeListener((v, on) -> { pc.weapons.randSpeed = on; savePc.run(); });
    box.addView(spdBox);

    CheckBox reloadBox = new CheckBox(act);
    reloadBox.setText("Randomize Reload Speed (base + tune-ups)");
    reloadBox.setChecked(pc.weapons.randReload);
    reloadBox.setOnCheckedChangeListener((v, on) -> { pc.weapons.randReload = on; savePc.run(); });
    box.addView(reloadBox);

    box.addView(sectionHeader(act, "Gameplay & Stack Rules"));
    Button knifeBtn = new Button(act); knifeBtn.setTextSize(12);
    knifeBtn.setText(String.format(Locale.ROOT, "Leon Knife Damage: %.1fx", pc.weapons.knifeMultPct / 100.0));
    knifeBtn.setOnClickListener(v -> {
      int at = 0; for (int k = 0; k < KNIFE_STEPS.length; k++) if (KNIFE_STEPS[k] == pc.weapons.knifeMultPct) at = k;
      pc.weapons.knifeMultPct = KNIFE_STEPS[(at + 1) % KNIFE_STEPS.length];
      knifeBtn.setText(String.format(Locale.ROOT, "Leon Knife Damage: %.1fx", pc.weapons.knifeMultPct / 100.0));
      savePc.run();
    });
    box.addView(knifeBtn);

    CheckBox ammo250 = new CheckBox(act); ammo250.setText("250-Round Ammo Stacks"); ammo250.setChecked(pc.weapons.ammoStack250);
    ammo250.setOnCheckedChangeListener((v, on) -> { pc.weapons.ammoStack250 = on; savePc.run(); });
    box.addView(ammo250);

    CheckBox nadeStack = new CheckBox(act); nadeStack.setText("Stackable Grenades (x10) & Rocket Launchers (x5)"); nadeStack.setChecked(pc.weapons.grenadeStack);
    nadeStack.setOnCheckedChangeListener((v, on) -> { pc.weapons.grenadeStack = on; savePc.run(); });
    box.addView(nadeStack);

    Button leonBtn = new Button(act); leonBtn.setTextSize(12);
    leonBtn.setText(LEON_HP_LABELS[Math.max(0, Math.min(LEON_HP_LABELS.length - 1, pc.weapons.leonHpMode))]);
    leonBtn.setOnClickListener(v -> {
      pc.weapons.leonHpMode = (pc.weapons.leonHpMode + 1) % LEON_HP_LABELS.length;
      leonBtn.setText(LEON_HP_LABELS[pc.weapons.leonHpMode]); savePc.run();
    });
    box.addView(leonBtn);

    Button ashleyBtn = new Button(act); ashleyBtn.setTextSize(12);
    ashleyBtn.setText(ASHLEY_HP_LABELS[Math.max(0, Math.min(ASHLEY_HP_LABELS.length - 1, pc.weapons.ashleyHpMode))]);
    ashleyBtn.setOnClickListener(v -> {
      pc.weapons.ashleyHpMode = (pc.weapons.ashleyHpMode + 1) % ASHLEY_HP_LABELS.length;
      ashleyBtn.setText(ASHLEY_HP_LABELS[pc.weapons.ashleyHpMode]); savePc.run();
    });
    box.addView(ashleyBtn);

    showPage(act, "Weapons & Gameplay Settings", box);
  }

  private static void openBriefcasePage(Activity act, EnemyShuffle.PcSettings pc,
      Runnable savePc, Runnable syncHub) {
    LinearLayout box = new LinearLayout(act);
    box.setOrientation(LinearLayout.VERTICAL);

    sectionToggle(act, box, "Starting Case", pc, 2, savePc, syncHub);

    Button caseBtn = new Button(act); caseBtn.setTextSize(12);
    caseBtn.setText(CASE_LABELS[Math.max(0, Math.min(4, pc.briefcase.caseMode))]);
    caseBtn.setOnClickListener(v -> {
      pc.briefcase.caseMode = (pc.briefcase.caseMode + 1) % CASE_LABELS.length;
      caseBtn.setText(CASE_LABELS[pc.briefcase.caseMode]); savePc.run();
    });
    box.addView(caseBtn);

    CheckBox twoWep = new CheckBox(act); twoWep.setText("Second Starter Gun Is Possible");
    twoWep.setChecked(pc.briefcase.twoWeapons);
    twoWep.setOnCheckedChangeListener((v, on) -> { pc.briefcase.twoWeapons = on; savePc.run(); });
    box.addView(twoWep);

    Button chanceBtn = new Button(act); chanceBtn.setTextSize(12);
    chanceBtn.setText("Second Gun Chance: " + WEAPON_CHANCE_PCT[Math.max(0,
        Math.min(WEAPON_CHANCE_PCT.length - 1, pc.briefcase.weaponChance))] + "%");
    chanceBtn.setOnClickListener(v -> {
      pc.briefcase.weaponChance = (pc.briefcase.weaponChance + 1) % WEAPON_CHANCE_PCT.length;
      chanceBtn.setText("Second Gun Chance: "
          + WEAPON_CHANCE_PCT[pc.briefcase.weaponChance] + "%");
      savePc.run();
    });
    box.addView(chanceBtn);

    Button ghBtn = new Button(act); ghBtn.setTextSize(12);
    ghBtn.setText(ghLabel(pc.briefcase.ghRatio));
    ghBtn.setOnClickListener(v -> {
      pc.briefcase.ghRatio = (pc.briefcase.ghRatio + 1) % 6;
      ghBtn.setText(ghLabel(pc.briefcase.ghRatio));
      savePc.run();
    });
    box.addView(ghBtn);

    CheckBox noDup = new CheckBox(act); noDup.setText("Prevent 2 Weapons of the Same Kind");
    noDup.setChecked(pc.briefcase.preventSameKind);
    noDup.setOnCheckedChangeListener((v, on) -> { pc.briefcase.preventSameKind = on; savePc.run(); });
    box.addView(noDup);

    CheckBox forceHg = new CheckBox(act); forceHg.setText("Guarantee a Handgun Starter");
    forceHg.setChecked(pc.briefcase.forceHandgun);
    forceHg.setOnCheckedChangeListener((v, on) -> { pc.briefcase.forceHandgun = on; savePc.run(); });
    box.addView(forceHg);

    CheckBox randGold = new CheckBox(act); randGold.setText("Randomize Starting Pesetas (2,000 - 20,000)");
    randGold.setChecked(pc.briefcase.randomPesetas);
    randGold.setOnCheckedChangeListener((v, on) -> { pc.briefcase.randomPesetas = on; savePc.run(); });
    box.addView(randGold);

    box.addView(sectionHeader(act, "Starting Weapon Pool (1 = exact weapon, 2 = exact pair, 3+ = random)"));
    for (int k = 0; k < BriefcaseShuffle.WEAPONS.length; k++) {
      final int bit = 1 << k;
      CheckBox cb = new CheckBox(act);
      cb.setText(BriefcaseShuffle.WEAPONS[k].name);
      cb.setChecked((pc.briefcase.weaponMask & bit) != 0);
      cb.setOnCheckedChangeListener((v, on) -> {
        pc.briefcase.weaponMask = on ? (pc.briefcase.weaponMask | bit) : (pc.briefcase.weaponMask & ~bit);
        savePc.run();
      });
      box.addView(cb);
    }
    box.addView(helperNote(act,
        "Choose one weapon to guarantee it, or two for that exact pair. Three or more uses the random second-weapon chance. Impossible fixed-case loadouts are refused before a deal is activated."));

    showPage(act, "Briefcase Settings", box);
  }

  private static void openItemsPage(Activity act, EnemyShuffle.PcSettings pc,
      Runnable savePc, Runnable syncHub) {
    LinearLayout box = new LinearLayout(act);
    box.setOrientation(LinearLayout.VERTICAL);

    sectionToggle(act, box, "Items & Keys", pc, 3, savePc, syncHub);

    Button startAmmo = new Button(act); startAmmo.setTextSize(12);
    Runnable updateStartAmmo = () -> startAmmo.setText(
        ItemShuffle.startingAmmoLabel(pc.items.pcLoot, pc.items.bonusAmmoChance));
    box.addView(sectionHeader(act, "PC-Inspired World Loot"));
    CheckBox pcLoot = new CheckBox(act);
    pcLoot.setText("PC Loot Rules (world supplies & eligible treasures)");
    pcLoot.setChecked(pc.items.pcLoot);
    pcLoot.setOnCheckedChangeListener((v, on) -> {
      pc.items.pcLoot = on; updateStartAmmo.run(); savePc.run();
    });
    box.addView(pcLoot);
    Button pcRatio = new Button(act); pcRatio.setTextSize(12);
    pcRatio.setText("PC Loot Peseta Ratio: " + pc.items.pcLootRatio + "/20");
    pcRatio.setOnClickListener(v -> {
      pc.items.pcLootRatio = (clamp(pc.items.pcLootRatio, 0, 20) + 1) % 21;
      pcRatio.setText("PC Loot Peseta Ratio: " + pc.items.pcLootRatio + "/20"); savePc.run();
    });
    box.addView(pcRatio);
    Button pcMoney = new Button(act); pcMoney.setTextSize(12);
    pcMoney.setText("PC Loot Money Amount: " + pc.items.pcLootMoney + "/20");
    pcMoney.setOnClickListener(v -> {
      pc.items.pcLootMoney = (clamp(pc.items.pcLootMoney, 0, 20) + 1) % 21;
      pcMoney.setText("PC Loot Money Amount: " + pc.items.pcLootMoney + "/20"); savePc.run();
    });
    box.addView(pcMoney);
    box.addView(helperNote(act,
        "PC-inspired weighted supplies, ammo, money and selected gems. Uses the starting guns "
        + "and generated merchant weapons; existing shop stock is not reconstructed. The treasure "
        + "pool is limited to Spinel, Velvet Blue, Emerald, Ruby and Catseyes; pocket watches, "
        + "masks and other PC treasures are not yet included. Three checked island Emerald pickups "
        + "may change; script-owned items stay protected. Enemy drops keep their separate rules. "
        + "Turn on, Randomize Now, and start a New Game. PC seeds will not match."));

    box.addView(sectionHeader(act, "Key Items (Softlock-Free Pre-Gate Pools)"));
    CheckBox keysBox = new CheckBox(act);
    keysBox.setText("Randomize Key Items (always on with Doors and Items together)");
    keysBox.setChecked(pc.items.randomizeKeyItems);
    keysBox.setOnCheckedChangeListener((v, on) -> { pc.items.randomizeKeyItems = on; savePc.run(); });
    box.addView(keysBox);

    CheckBox enemyKeys = new CheckBox(act);
    enemyKeys.setText("Enemies Can Drop Key Items");
    enemyKeys.setChecked(pc.items.enemiesDropKeyItems);
    enemyKeys.setOnCheckedChangeListener((v, on) -> { pc.items.enemiesDropKeyItems = on; savePc.run(); });
    box.addView(enemyKeys);

    box.addView(sectionHeader(act, "World Supplies, Crates & Enemy Drops"));
    CheckBox dropsBox = new CheckBox(act); dropsBox.setText("PC-Style Enemy Item Drops");
    dropsBox.setChecked(pc.items.enemyDrops);
    dropsBox.setOnCheckedChangeListener((v, on) -> { pc.items.enemyDrops = on; savePc.run(); });
    box.addView(dropsBox);

    Button dropPctBtn = new Button(act); dropPctBtn.setTextSize(12);
    dropPctBtn.setText("Enemy Drop Chance: " + pc.items.enemyDropPct + "%");
    dropPctBtn.setOnClickListener(v -> {
      int at = 3;
      for (int k = 0; k < DROP_PCT_STEPS.length; k++) if (DROP_PCT_STEPS[k] == pc.items.enemyDropPct) at = k;
      pc.items.enemyDropPct = DROP_PCT_STEPS[(at + 1) % DROP_PCT_STEPS.length];
      dropPctBtn.setText("Enemy Drop Chance: " + pc.items.enemyDropPct + "%"); savePc.run();
    });
    box.addView(dropPctBtn);
    box.addView(helperNote(act,
        "Applies to ordinary eligible enemy drops. Scripted key-item overrides are preserved; excluded enemies keep vanilla behavior."));

    CheckBox snakesBox = new CheckBox(act); snakesBox.setText("Replace Crate Snakes with Supplies");
    snakesBox.setChecked(pc.items.replaceSnakes);
    snakesBox.setOnCheckedChangeListener((v, on) -> { pc.items.replaceSnakes = on; savePc.run(); });
    box.addView(snakesBox);

    updateStartAmmo.run();
    startAmmo.setOnClickListener(v -> {
      pc.items.bonusAmmoChance = (clamp(pc.items.bonusAmmoChance, 0, 5) + 1) % 6;
      pc.items.bonusStartAmmo = pc.items.bonusAmmoChance > 0;
      updateStartAmmo.run();
      savePc.run();
    });
    box.addView(startAmmo);

    Button ammoBtn = new Button(act); ammoBtn.setTextSize(12);
    ammoBtn.setText("Max Ammo Per Drop: " + AMMO_PRESET_NAMES[ammoPresetIndex(pc.items.ammoMax)]);
    ammoBtn.setOnClickListener(v -> {
      int next = (ammoPresetIndex(pc.items.ammoMax) + 1) % AMMO_PRESET_NAMES.length;
      pc.items.ammoMax = ItemShuffle.ammoPreset(next);
      ammoBtn.setText("Max Ammo Per Drop: " + AMMO_PRESET_NAMES[next]);
      savePc.run();
    });
    box.addView(ammoBtn);

    Button pesetaMaxBtn = new Button(act); pesetaMaxBtn.setTextSize(12);
    pesetaMaxBtn.setText("Max Pesetas Per Drop: " + pc.items.pesetaMax);
    pesetaMaxBtn.setOnClickListener(v -> {
      int at = 0;
      for (int k = 0; k < PESETA_MAX_STEPS.length; k++) if (PESETA_MAX_STEPS[k] == pc.items.pesetaMax) at = k;
      pc.items.pesetaMax = PESETA_MAX_STEPS[(at + 1) % PESETA_MAX_STEPS.length];
      pesetaMaxBtn.setText("Max Pesetas Per Drop: " + pc.items.pesetaMax);
      savePc.run();
    });
    box.addView(pesetaMaxBtn);

    Button herbBtn = new Button(act); herbBtn.setTextSize(12);
    herbBtn.setText("Yellow Herbs: " + pc.items.yellowHerbPct + " (count with PC Loot + keys, % otherwise)");
    herbBtn.setOnClickListener(v -> {
      pc.items.yellowHerbPct = (pc.items.yellowHerbPct + 1) % 16;
      herbBtn.setText("Yellow Herbs: " + pc.items.yellowHerbPct + " (count with PC Loot + keys, % otherwise)");
      savePc.run();
    });
    box.addView(herbBtn);

    Button pesetaBtn = new Button(act); pesetaBtn.setTextSize(12);
    pesetaBtn.setText("Pesetas vs Supplies Ratio: " + pc.items.pesetaDropPct + "% Pesetas");
    pesetaBtn.setOnClickListener(v -> {
      int at = 1;
      for (int k = 0; k < PESETA_STEPS.length; k++) if (PESETA_STEPS[k] == pc.items.pesetaDropPct) at = k;
      pc.items.pesetaDropPct = PESETA_STEPS[(at + 1) % PESETA_STEPS.length];
      pesetaBtn.setText("Pesetas vs Supplies Ratio: " + pc.items.pesetaDropPct + "% Pesetas"); savePc.run();
    });
    box.addView(pesetaBtn);
    box.addView(helperNote(act,
        "In PC Loot mode, the PC ratio above controls world loot. This percentage still controls "
        + "the existing enemy-drop and legacy loot rolls."));

    Button ammoScaleBtn = new Button(act); ammoScaleBtn.setTextSize(12);
    int aIdx = pc.items.ammoScalePct <= 80 ? 0 : (pc.items.ammoScalePct >= 125 ? 2 : 1);
    ammoScaleBtn.setText("Ammo Drop Amount: " + AMMO_SCALE_NAMES[aIdx]);
    ammoScaleBtn.setOnClickListener(v -> {
      int cur = pc.items.ammoScalePct <= 80 ? 0 : (pc.items.ammoScalePct >= 125 ? 2 : 1);
      int next = (cur + 1) % 3;
      pc.items.ammoScalePct = AMMO_SCALE_STEPS[next];
      ammoScaleBtn.setText("Ammo Drop Amount: " + AMMO_SCALE_NAMES[next]); savePc.run();
    });
    box.addView(ammoScaleBtn);

    showPage(act, "Items & Key Items Settings", box);
  }

  private static void openDoorsPage(Activity act, EnemyShuffle.PcSettings pc,
      Runnable savePc, Runnable syncHub) {
    LinearLayout box = new LinearLayout(act);
    box.setOrientation(LinearLayout.VERTICAL);

    sectionToggle(act, box, "Doors & Rooms", pc, 4, savePc, syncHub);

    CheckBox sameSt = new CheckBox(act);
    sameSt.setText("Same-Stage Doors Only (keep Village/Castle/Island separate)");
    sameSt.setChecked(pc.doors.sameStageOnly);
    sameSt.setOnCheckedChangeListener((v, on) -> { pc.doors.sameStageOnly = on; savePc.run(); });
    box.addView(sameSt);

    Button rooms = new Button(act);
    Button paths = new Button(act);
    Runnable refreshRoutes = () -> {
      rooms.setText("Room target: " + (pc.doors.minimumRooms == 0 ? "Auto" : String.valueOf(pc.doors.minimumRooms)));
      paths.setText("Path limit: " + (pc.doors.straightPaths == 0 ? "Auto" : String.valueOf(pc.doors.straightPaths)));
    };
    rooms.setOnClickListener(v -> {
      // PC "Set minimum room amount" numeric range: 7-25, 0 = Auto.
      pc.doors.minimumRooms = pc.doors.minimumRooms == 0 ? 7 : (pc.doors.minimumRooms + 1) % 26;
      refreshRoutes.run();
      savePc.run();
    });
    paths.setOnClickListener(v -> {
      pc.doors.straightPaths = (pc.doors.straightPaths + 1) % 11;
      refreshRoutes.run();
      savePc.run();
    });
    refreshRoutes.run();
    box.addView(rooms);
    box.addView(paths);
    box.addView(helperNote(act, "Tap to cycle back to Auto. Room target follows the PC randomizer's minimum room "
        + "amount (7-25) and guides the main route length, not an exact count. Path limit is PC's branch cap and "
        + "includes the main path, so 1 skips optional extensions; Auto rolls PC's random length and one side path "
        + "per three main rooms."));

    box.addView(helperNote(act,
        "How the door graph is checked:\n"
        + "• Off Same-Stage, the PC Build B route generator builds one long main route, required-room links and "
        + "side branches from every door, then shuffles the 15 fixed one-way transitions (chapter exits and the "
        + "scripted jumps).\n"
        + "• The proof checks that doors pair both ways, every room stays reachable, the starting walk covers the "
        + "map and each key can be collected before its lock.\n"
        + "• Same-Stage Doors Only keeps the older segment planner inside the Village, Castle or Island.\n"
        + "• Disc 1 <-> Disc 2 switches silently in the background when crossing between Village/Castle and Island.\n"
        + "• You can walk through doors without Ashley waiting right beside you.\n"
        + "• Full-game phone testing is still needed for scripts, arrivals, and geometry."));

    showPage(act, "Doors & Rooms Settings", box);
  }

  private static void openGuidePage(Activity act) {
    LinearLayout box = new LinearLayout(act);
    box.setOrientation(LinearLayout.VERTICAL);
    TextView tv = new TextView(act);
    tv.setTextSize(13);
    tv.setText(
        "HOW TO USE THE RANDOMIZER\n"
        + "1. Choose a preset (PC Default / PC Normal / PC Hard), or open any of the 6 settings pages to customize your run.\n"
        + "2. Pick a Seed number (or tap Roll for a random seed).\n"
        + "3. Tap Randomize Now. The current result is shown directly; View Seed Log opens the saved summary and spoilers.\n"
        + "4. Launch the game and start a New Game! Tap Turn Off anytime to return to the vanilla disc.\n\n"
        + "1. ENEMIES SETTINGS\n"
        + "• Randomize Enemy HP & HP Range: Rolls each enemy's health randomly (Low 50-100%, Normal 70-135%, High 100-200%).\n"
        + "• Stage HP Scaling: Boosts enemy HP in Castle (+X%) and Island (+2X%) just like the PC randomizer.\n"
        + "• Safe Village Square / Safe Luis Cabin: Keeps giants and heavy bosses out of the opening siege (r101) and cabin fight (r11c).\n"
        + "• Experimental Priority Enemy Sounds: OFF by default. Enables bosses, then elites, then basic Ganados, up to two new unique sound banks per room; fewer when memory is tight. Shared banks count once. Vanilla sounds and music stay, and other introduced enemies remain muted. Randomize Now again after changing it.\n"
        + "• Plaga / Helmet / Shield %: Chance for Ganados to spawn with plagas, helmets, or shields (helmets take priority over plagas).\n"
        + "• Plaga Host HP / Shield Host HP: Multiplies the dealt host enemy's total HP when those flags are present. These are not separate Plaga-health or shield-resistance mechanics yet.\n"
        + "• Enemy Pool & 1-in-N Ratios: Choose which enemies can appear and how often (1-in-2 = common, 1-in-20 = rare). Includes Dogs, Novistadors, Spider Plagas, Mendez, and Saddler.\n\n"
        + "2. MERCHANT SETTINGS\n"
        + "• Buy & Upgrade Price Bands: Choose separate Low/Normal/High price bands for weapons, cases, supplies, and upgrades; fixed upgrade prices are also available.\n"
        + "• Per-Category Toggles: Choose separately whether Weapons/Parts, Upgrades, Cases/Vest, or Healing/Grenades/Maps get randomized prices.\n"
        + "• New Weapon/Case Chance: Rolls whether each newly reached merchant adds a weapon or case. Stock and prices do not reroll when you revisit or load a save.\n"
        + "• Unlock Early Tune-Ups / Full Shop: Lets you upgrade weapons earlier or unlocks every story weapon and upgrade tier right from r104.\n\n"
        + "3. WEAPONS & GAMEPLAY SETTINGS\n"
        + "• Weapon progression: Newly acquired guns start untuned. The seed rolls base firepower, magazine capacity, fire rate, reload speed, and the values at available tune-up levels.\n"
        + "• Exclusives still require the final purchase. Striker and Matilda can roll up to 999 rounds. Fire/reload timing still needs phone testing and can be switched off separately.\n"
        + "• Leon Knife Damage: Multiplies knife power from 1.0x up to 5.0x.\n"
        + "• 250-Round Ammo Stacks & Stackable Grenades/RL: Lets ammo stack to 250, grenades to 10, and Rocket Launchers to 5 per slot.\n"
        + "• Leon / Ashley Start HP: Start with Vanilla, Random, Low, High, or Max health.\n\n"
        + "4. BRIEFCASE SETTINGS\n"
        + "• Randomizes your starting case size (S/M/L/XL), 1 or 2 loaded guns + matching ammo, supplies that fit, and starting pesetas (2,000-20,000).\n"
        + "• Prevent Same Kind / Force Handgun / Starting Weapons: Avoid duplicate weapon kinds, guarantee a handgun, or choose from 17 individual weapons. Selecting one or two weapons gives exactly those choices.\n\n"
        + "5. ITEMS & KEY ITEMS SETTINGS\n"
        + "• Randomize Key Items: Moves 12 story keys (Insignia Key, Round Insignia, Old Key, Castle Gate Key, Gallery Key, Lion/Goat Ornaments, Queen's Grail, Dynamite, Mine Key, Freezer & Emergency Card Keys) into safe reachable pickups/crates before their gates. Exact locations are listed in seedlog.txt!\n"
        + "• Enemies Can Drop Key Items: Allows some keys to drop from live enemies instead of ground pickups.\n"
        + "• Enemy Drops / Drop Chance: Controls ordinary eligible enemy drops. A declined roll now drops nothing; scripted key-item overrides are preserved. Turning the randomizer off keeps vanilla drop behavior.\n"
        + "• Crate Snakes, Start-Gun Ammo Boost, Peseta Ratio & Ammo Amount: Additional loot controls adapted to this port, not a seed-for-seed PC implementation.\n\n"
        + "6. DOORS & ROOMS SETTINGS\n"
        + "• Room target follows the PC randomizer's minimum room amount (7-25) for the length of the main route; Auto rolls a random length like PC. Path limit is PC's branch cap including the main path, so choose 1 to skip optional extensions.\n"
        + "• Off Same-Stage, the PC Build B route generator rebuilds the whole door graph (main path, required rooms, side branches) and shuffles the 15 fixed one-way transitions. Same-Stage Doors Only uses the older segment planner and keeps shuffled connections within the Village, Castle or Island.\n"
        + "• The door-graph test checks two-way links and modelled key progression; it cannot prove every script, arrival, or geometry case. Full-game phone testing is still needed.");
    box.addView(tv);
    showPage(act, "True Randomizer Guide", box);
  }
}
