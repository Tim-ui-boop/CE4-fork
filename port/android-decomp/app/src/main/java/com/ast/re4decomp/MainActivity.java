package com.ast.re4decomp;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import com.ast.re4decomp.disc.DiscInstaller;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** One action prepares the verified room bundle and opens gameplay. */
public final class MainActivity extends Activity implements ImportManager.Listener {
  /** Opened from the game (LauncherRestartActivity: "Import other discs"): the launcher stays, the game does not
   *  start at once with the discs there; "Start game" starts it. */
  static final String SHOW_LAUNCHER = "showLauncher";
  /** Only LauncherRestartActivity's way back into the game (BACK_TO_GAME: the menu's renderer) starts the game by
   *  itself. Every other start shows the launcher and waits for "Start game" (project owner, 23.11.2026: with the
   *  discs imported the app went into the game at once, and the launcher could not be reached any more). */
  static final String AUTO_START = "autoStart";
  /** The offline enemy randomizer's own prefs: the last seed and the option bits. */
  private static final String RAND_PREFS = "enemyRandomizer", RAND_SEED = "seed",
      RAND_OPTIONS = "options", RAND_OPTIONS2 = "options2";
  private static final String RATIO_PREFS = "enemyRatios";
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());
  private volatile boolean destroyed;
  private boolean loading, startupShown, autoStart;
  /** The warning of an unofficial build while it shows (warnFirst). */
  private AlertDialog warning;
  /** Core flavor: the original game core runs the game (CoreActivity). */
  private boolean core;
  private ImportManager imports;
  private TextView status, discs, roomNote, disc1State, disc2State;
  private Button disc1, disc2, cancel, open, start;
  private LinearLayout importPanel, roomBrowser;
  private Spinner category, rooms, mode;
  private RoomCatalog catalog;
  private List<RoomCatalog.Entry> shown = Collections.emptyList();
  // the data folder of the player's choice (the flavour sideload, DataFolder): its line and buttons, the settings of
  // all files access opened (back in onResume), a move running
  private TextView folderPath;
  private Button folderChoose, folderReset;
  private boolean folderPermissionAsked, folderBusy;
  private static boolean folderNoted;  // the note of a folder that cannot be used: once a start
  private static final int REQUEST_TREE = 40, REQUEST_STORAGE = 41;
  @Override public void onCreate(Bundle state) {
    super.onCreate(state); startupShown=state!=null&&state.getBoolean("startupShown",false); autoStart=getIntent().getBooleanExtra(AUTO_START,false); imports = ((Re4Application)getApplication()).imports;
    if (getIntent().getBooleanExtra(SHOW_LAUNCHER, false)) startupShown = true;
    core = getResources().getBoolean(R.bool.core_mode);
    LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL);
    int p = dp(20); body.setPadding(p, core ? dp(12) : p, p, core ? dp(12) : p);
    if (core) {
      // the launcher of the core mode (project owner, 17.10.2026): title and author centred, a line,
      // Start game, then the disc import under a centred heading between lines (the controls left
      // the launcher, 27.10.2026; a swap of A/B and X/Y saved before stays in force)
      centered(body, getString(R.string.core_title), 28, true, 0);
      centered(body, getString(R.string.core_author), 15, false, dp(4));
      // under the name (CubeEvil4 since 18.10.2026): own discs needed, not the original's maker
      centered(body, getString(R.string.core_notice), 12, false, dp(2));
      line(body, dp(10));
      start = button(body, getString(R.string.core_start), this::startOriginalTitle);
      // the offline enemy randomizer: a seed dealt BEFORE play, beside the disc import
      randomizerSection(body);
      // the flavour sideload (1.0, DataFolder): where the data go, before the discs are imported
      if (DataFolder.enabled) dataFolderSection(body);
      heading(body, getString(R.string.core_import_heading));
    } else {
      // the variant "classic" (own game modules): its name and real version, so it is not taken for
      // CubeEvil4 (the title said 0.37.0 for every version until 19.10.2026)
      TextView title = new TextView(this); title.setText(getString(R.string.app_title) + " · " + versionName()); title.setTextSize(25); body.addView(title);
      TextView note = new TextView(this); note.setText(R.string.browser_notice);
      note.setPadding(0, dp(8), 0, dp(12)); body.addView(note);
      button(body,"Start game",this::startOriginalTitle);
    }
    // The room browser opens the app's own game modules; the core mode has none.
    Button browse = button(body, getString(R.string.launch_rooms), () -> {
      roomBrowser.setVisibility(roomBrowser.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
      if (roomBrowser.getVisibility() == View.VISIBLE) rooms.requestFocus();
    });
    if (core) browse.setVisibility(View.GONE);
    roomBrowser = new LinearLayout(this); roomBrowser.setOrientation(LinearLayout.VERTICAL); roomBrowser.setVisibility(View.GONE); body.addView(roomBrowser);
    category = spinner(roomBrowser, Arrays.asList(getString(R.string.category_campaign), getString(R.string.category_extras), getString(R.string.category_all)));
    rooms = spinner(roomBrowser, Collections.emptyList()); mode = spinner(roomBrowser, Collections.singletonList(getString(R.string.mode_explore)));
    roomNote = new TextView(this); roomNote.setPadding(0, dp(8), 0, dp(8)); roomBrowser.addView(roomNote);
    open = button(roomBrowser, getString(R.string.room_open_selected), this::openSelected);
    status = new TextView(this); status.setPadding(0, dp(8), 0, dp(8)); body.addView(status);
    // the menu's only entry in the core mode was the disc import, which its launcher shows anyway
    if (!core) button(body, getString(R.string.browser_menu), this::showMenu);
    importPanel = new LinearLayout(this); importPanel.setOrientation(LinearLayout.VERTICAL);
    importPanel.setVisibility(core ? View.VISIBLE : View.GONE); body.addView(importPanel);
    discs = new TextView(this); importPanel.addView(discs);
    if (core) {
      // the core launcher: each import button over the left half, its disc's state right of it
      discs.setVisibility(View.GONE); status.setGravity(Gravity.CENTER_HORIZONTAL);
      disc1State = new TextView(this); disc2State = new TextView(this);
      disc1 = halfButton(importPanel, getString(R.string.import_disc1), () -> choose(1), disc1State);
      disc2 = halfButton(importPanel, getString(R.string.import_disc2), () -> choose(2), disc2State);
      cancel = halfButton(importPanel, getString(R.string.cancel_import), imports::cancel, null);
    } else {
      disc1 = button(importPanel, getString(R.string.import_disc1), () -> choose(1));
      disc2 = button(importPanel, getString(R.string.import_disc2), () -> choose(2));
      cancel = button(importPanel, getString(R.string.cancel_import), imports::cancel);
    }
    try (Reader reader = new InputStreamReader(getAssets().open("rooms.tsv"), StandardCharsets.UTF_8)) { catalog = new RoomCatalog(reader); }
    catch (IOException e) { status.setText(e.getMessage()); }
    category.setOnItemSelectedListener(selected(this::fillRooms)); rooms.setOnItemSelectedListener(selected(this::roomChanged));
    mode.setOnItemSelectedListener(selected(this::updateOpenState)); fillRooms();
    ScrollView scroll = new ScrollView(this); scroll.addView(body); setContentView(scroll);
    findViewById(android.R.id.content).setOnApplyWindowInsetsListener((v, insets) -> {
      v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom()); return insets;
    });
  }
  private void startOriginalTitle(){if(warnFirst())return;if(!loading&&!imports.busy&&gameReady()){
      startupShown=true;Intent start=new Intent(this,core?CoreActivity.class:StartupActivity.class);if(core)start.putExtra("coreSettings",getIntent().getStringExtra("coreSettings"));startActivity(start);}else importPanel.setVisibility(View.VISIBLE);}
  @Override protected void onSaveInstanceState(Bundle state){state.putBoolean("startupShown",startupShown);super.onSaveInstanceState(state);}
  private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
  private String versionName() {
    try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
    catch (android.content.pm.PackageManager.NameNotFoundException e) { return "?"; }
  }
  /** A centred line of text (the core launcher). */
  private TextView centered(LinearLayout body, String text, int sp, boolean bold, int top) {
    TextView t = new TextView(this); t.setText(text); t.setTextSize(sp); t.setGravity(Gravity.CENTER_HORIZONTAL);
    if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    t.setPadding(0, top, 0, 0); body.addView(t); return t;
  }
  /** A release build signed with another key than the project owner's (OfficialBuild, 1.0.0): the red warning at
   *  each start of the app, before the game starts (also the game's own start once the discs are there); confirmed,
   *  the start screen goes on as it would have (changed(): the game starts by itself when its discs are ready).
   *  True while it is due. */
  private boolean warnFirst() {
    if (!OfficialBuild.mustWarn(this)) return false;
    if (warning == null || !warning.isShowing()) {
      warning = UnofficialWarning.show(this, () -> { warning = null; if (!destroyed) changed(); });
    }
    return true;
  }
  /** A thin line in the text colour (the core launcher's separators). */
  private View rule(int color) {
    View v = new View(this); v.setBackgroundColor((color & 0x00FFFFFF) | 0x60000000); return v;
  }
  private void line(LinearLayout body, int margin) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
    lp.topMargin = margin; lp.bottomMargin = margin; body.addView(rule(new TextView(this).getCurrentTextColor()), lp);
  }
  /** A centred heading with a line on its left and right. */
  /** The offline enemy randomizer (the project owner, 22.11.2026: "make it offline patching and
   *  through the launcher"). A seed is dealt BEFORE play into private copies of the enemy lists;
   *  the core serves those instead of the disc's (runtime/enemy_sidecar.cpp). The import and the
   *  saves are never written, and "Turn off" removes the copies so the disc is played as it is. */
  private void randomizerSection(LinearLayout body) {
    heading(body, getString(R.string.launch_randomizer));
    TextView note = new TextView(this);
    note.setText(R.string.launch_randomizer_note);
    note.setTextSize(12);
    note.setPadding(0, dp(4), 0, dp(6));
    body.addView(note);

    LinearLayout seedRow = new LinearLayout(this);
    seedRow.setOrientation(LinearLayout.HORIZONTAL);
    seedRow.setGravity(Gravity.CENTER_VERTICAL);
    TextView seedLabel = new TextView(this);
    seedLabel.setText(R.string.launch_randomizer_seed);
    seedRow.addView(seedLabel, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    EditText seedField = new EditText(this);
    seedField.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    seedField.setSingleLine(true);
    seedField.setText(String.valueOf(getSharedPreferences(RAND_PREFS, MODE_PRIVATE)
        .getLong(RAND_SEED, 1L)));
    seedField.addTextChangedListener(new android.text.TextWatcher() {
      public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
      public void onTextChanged(CharSequence s, int a, int b, int c) {}
      public void afterTextChanged(android.text.Editable s) {
        EnemyShuffle.logSetting(imports.root, "SEED text=" + s);
      }
    });
    LinearLayout.LayoutParams fieldLp = new LinearLayout.LayoutParams(
        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    fieldLp.leftMargin = dp(12);
    seedRow.addView(seedField, fieldLp);
    Button rollSeed = new Button(this);
    rollSeed.setText(R.string.launch_rand_random_seed);
    rollSeed.setTextSize(12);
    rollSeed.setOnClickListener(v -> {
      long rolled = 1L + (Math.abs(new java.util.Random().nextLong()) % 99999999L);
      seedField.setText(String.valueOf(rolled));
    });
    seedRow.addView(rollSeed, new LinearLayout.LayoutParams(dp(72), ViewGroup.LayoutParams.WRAP_CONTENT));
    body.addView(seedRow);

    // Unified True Randomizer subsystem toggles (Stages 1-2 live; Stages 3-4 staged).
    final android.content.SharedPreferences randPrefs = getSharedPreferences(RAND_PREFS, MODE_PRIVATE);
    final EnemyShuffle.PcSettings pc = EnemyShuffle.PcSettings.presetDefault();
    pc.preset = randPrefs.getString("pcPreset", pc.preset);
    pc.randomHp = randPrefs.getBoolean("pcRandomHp", pc.randomHp);
    pc.progressiveHpPct = randPrefs.getInt("pcProgHp", pc.progressiveHpPct);
    pc.safeCabin = randPrefs.getBoolean("pcSafeCabin", pc.safeCabin);
    pc.safeBingo = randPrefs.getBoolean("pcSafeBingo", pc.safeBingo);
    pc.plagaPct = randPrefs.getInt("pcPlagaPct", pc.plagaPct);
    pc.helmetPct = randPrefs.getInt("pcHelmetPct", pc.helmetPct);
    pc.shieldPct = randPrefs.getInt("pcShieldPct", pc.shieldPct);
    pc.enableMerchant = randPrefs.getBoolean("pcEnMerchant", pc.enableMerchant);
    pc.enableBriefcase = randPrefs.getBoolean("pcEnBriefcase", pc.enableBriefcase);
    pc.enableItems = randPrefs.getBoolean("pcEnItems", pc.enableItems);
    pc.enableDoors = randPrefs.getBoolean("pcEnDoors", pc.enableDoors);
    pc.enableWeapons = randPrefs.getBoolean("pcEnWeapons", pc.enableWeapons);
    pc.doors.sameStageOnly = randPrefs.getBoolean("pcDoorsSameStage", pc.doors.sameStageOnly);
    pc.items.enemyDrops = randPrefs.getBoolean("pcItemDrops", pc.items.enemyDrops);
    pc.items.enemyDropPct = randPrefs.getInt("pcItemDropPct", pc.items.enemyDropPct);
    pc.items.replaceSnakes = randPrefs.getBoolean("pcItemSnakes", pc.items.replaceSnakes);
    pc.items.bonusStartAmmo = randPrefs.getBoolean("pcItemBonusAmmo", pc.items.bonusStartAmmo);
    pc.items.pesetaDropPct = randPrefs.getInt("pcItemPesetaPct", pc.items.pesetaDropPct);
    pc.merchant.earlyTune = randPrefs.getBoolean("pcEarlyTune", pc.merchant.earlyTune);
    pc.merchant.fullShop = randPrefs.getBoolean("pcFullShop", pc.merchant.fullShop);
    pc.merchant.priceMinPct = randPrefs.getInt("pcPriceMin", pc.merchant.priceMinPct);
    pc.merchant.priceMaxPct = randPrefs.getInt("pcPriceMax", pc.merchant.priceMaxPct);
    pc.merchant.tuneMinPct = randPrefs.getInt("pcTuneMin", pc.merchant.tuneMinPct);
    pc.merchant.tuneMaxPct = randPrefs.getInt("pcTuneMax", pc.merchant.tuneMaxPct);
    pc.merchant.priceWeapons = randPrefs.getBoolean("pcPriceWep", pc.merchant.priceWeapons);
    pc.merchant.priceCases = randPrefs.getBoolean("pcPriceCase", pc.merchant.priceCases);
    pc.merchant.priceItems = randPrefs.getBoolean("pcPriceItem", pc.merchant.priceItems);
    pc.merchant.priceUpgrades = randPrefs.getBoolean("pcPriceUpg", pc.merchant.priceUpgrades);
    pc.briefcase.twoWeapons = randPrefs.getBoolean("pcTwoWep", pc.briefcase.twoWeapons);
    pc.briefcase.caseMode = randPrefs.getInt("pcCaseMode", pc.briefcase.caseMode);
    pc.briefcase.preventSameKind = randPrefs.getBoolean("pcNoSameKind", pc.briefcase.preventSameKind);
    pc.briefcase.forceHandgun = randPrefs.getBoolean("pcForceHandgun", pc.briefcase.forceHandgun);
    pc.weapons.randPower = randPrefs.getBoolean("pcWepPow", pc.weapons.randPower);
    pc.weapons.powerInc = randPrefs.getInt("pcWepPowInc", pc.weapons.powerInc);
    pc.weapons.randCap = randPrefs.getBoolean("pcWepCap", pc.weapons.randCap);
    pc.weapons.capInc = randPrefs.getInt("pcWepCapInc", pc.weapons.capInc);
    pc.weapons.randSpeed = randPrefs.getBoolean("pcWepSpd", pc.weapons.randSpeed);
    pc.weapons.knifeMultPct = randPrefs.getInt("pcKnifeMult", pc.weapons.knifeMultPct);
    pc.weapons.ammoStack250 = randPrefs.getBoolean("pcAmmo250", pc.weapons.ammoStack250);
    pc.weapons.grenadeStack = randPrefs.getBoolean("pcNadeStack", pc.weapons.grenadeStack);
    pc.weapons.leonHpMode = randPrefs.getInt("pcLeonHp", pc.weapons.leonHpMode);
    pc.weapons.ashleyHpMode = randPrefs.getInt("pcAshleyHp", pc.weapons.ashleyHpMode);
    final Runnable savePc = () -> randPrefs.edit()
        .putString("pcPreset", pc.preset)
        .putBoolean("pcRandomHp", pc.randomHp)
        .putInt("pcProgHp", pc.progressiveHpPct)
        .putBoolean("pcSafeCabin", pc.safeCabin)
        .putBoolean("pcSafeBingo", pc.safeBingo)
        .putInt("pcPlagaPct", pc.plagaPct)
        .putInt("pcHelmetPct", pc.helmetPct)
        .putInt("pcShieldPct", pc.shieldPct)
        .putBoolean("pcEnMerchant", pc.enableMerchant)
        .putBoolean("pcEnBriefcase", pc.enableBriefcase)
        .putBoolean("pcEnItems", pc.enableItems)
        .putBoolean("pcEnDoors", pc.enableDoors)
        .putBoolean("pcEnWeapons", pc.enableWeapons)
        .putBoolean("pcDoorsSameStage", pc.doors.sameStageOnly)
        .putBoolean("pcItemDrops", pc.items.enemyDrops)
        .putInt("pcItemDropPct", pc.items.enemyDropPct)
        .putBoolean("pcItemSnakes", pc.items.replaceSnakes)
        .putBoolean("pcItemBonusAmmo", pc.items.bonusStartAmmo)
        .putInt("pcItemPesetaPct", pc.items.pesetaDropPct)
        .putBoolean("pcEarlyTune", pc.merchant.earlyTune)
        .putBoolean("pcFullShop", pc.merchant.fullShop)
        .putInt("pcPriceMin", pc.merchant.priceMinPct)
        .putInt("pcPriceMax", pc.merchant.priceMaxPct)
        .putInt("pcTuneMin", pc.merchant.tuneMinPct)
        .putInt("pcTuneMax", pc.merchant.tuneMaxPct)
        .putBoolean("pcPriceWep", pc.merchant.priceWeapons)
        .putBoolean("pcPriceCase", pc.merchant.priceCases)
        .putBoolean("pcPriceItem", pc.merchant.priceItems)
        .putBoolean("pcPriceUpg", pc.merchant.priceUpgrades)
        .putBoolean("pcTwoWep", pc.briefcase.twoWeapons)
        .putInt("pcCaseMode", pc.briefcase.caseMode)
        .putBoolean("pcNoSameKind", pc.briefcase.preventSameKind)
        .putBoolean("pcForceHandgun", pc.briefcase.forceHandgun)
        .putBoolean("pcWepPow", pc.weapons.randPower)
        .putInt("pcWepPowInc", pc.weapons.powerInc)
        .putBoolean("pcWepCap", pc.weapons.randCap)
        .putInt("pcWepCapInc", pc.weapons.capInc)
        .putBoolean("pcWepSpd", pc.weapons.randSpeed)
        .putInt("pcKnifeMult", pc.weapons.knifeMultPct)
        .putBoolean("pcAmmo250", pc.weapons.ammoStack250)
        .putBoolean("pcNadeStack", pc.weapons.grenadeStack)
        .putInt("pcLeonHp", pc.weapons.leonHpMode)
        .putInt("pcAshleyHp", pc.weapons.ashleyHpMode)
        .apply();

    LinearLayout subRow1 = new LinearLayout(this);
    subRow1.setOrientation(LinearLayout.HORIZONTAL);
    CheckBox subEnemies = new CheckBox(this);
    subEnemies.setText("Enemies");
    subEnemies.setTextSize(13);
    subEnemies.setChecked(true);
    subEnemies.setEnabled(false);
    subRow1.addView(subEnemies, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    CheckBox subMerchant = new CheckBox(this);
    subMerchant.setText("Merchant");
    subMerchant.setTextSize(13);
    subMerchant.setChecked(pc.enableMerchant);
    subMerchant.setOnCheckedChangeListener((v, on) -> { pc.enableMerchant = on; savePc.run(); });
    subRow1.addView(subMerchant, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    CheckBox subWeapons = new CheckBox(this);
    subWeapons.setText("Weapons");
    subWeapons.setTextSize(13);
    subWeapons.setChecked(pc.enableWeapons);
    subWeapons.setOnCheckedChangeListener((v, on) -> { pc.enableWeapons = on; savePc.run(); });
    subRow1.addView(subWeapons, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(subRow1);

    LinearLayout subRow2 = new LinearLayout(this);
    subRow2.setOrientation(LinearLayout.HORIZONTAL);
    CheckBox subBriefcase = new CheckBox(this);
    subBriefcase.setText("Briefcase");
    subBriefcase.setTextSize(13);
    subBriefcase.setChecked(pc.enableBriefcase);
    subBriefcase.setOnCheckedChangeListener((v, on) -> { pc.enableBriefcase = on; savePc.run(); });
    subRow2.addView(subBriefcase, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    CheckBox subItems = new CheckBox(this);
    subItems.setText("Items");
    subItems.setTextSize(13);
    subItems.setChecked(pc.enableItems);
    subItems.setOnCheckedChangeListener((v, on) -> { pc.enableItems = on; savePc.run(); });
    subRow2.addView(subItems, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    CheckBox subDoors = new CheckBox(this);
    subDoors.setText("Doors");
    subDoors.setTextSize(13);
    subDoors.setChecked(pc.enableDoors);
    subDoors.setOnCheckedChangeListener((v, on) -> { pc.enableDoors = on; savePc.run(); });
    subRow2.addView(subDoors, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(subRow2);

    CheckBox pcEarlyTuneBox = new CheckBox(this);
    pcEarlyTuneBox.setText("Early tune-ups");
    pcEarlyTuneBox.setTextSize(12);
    pcEarlyTuneBox.setChecked(pc.merchant.earlyTune);
    pcEarlyTuneBox.setOnCheckedChangeListener((v, on) -> { pc.merchant.earlyTune = on; savePc.run(); });
    CheckBox pcFullShopBox = new CheckBox(this);
    pcFullShopBox.setText("Full shop");
    pcFullShopBox.setTextSize(12);
    pcFullShopBox.setChecked(pc.merchant.fullShop);
    pcFullShopBox.setOnCheckedChangeListener((v, on) -> { pc.merchant.fullShop = on; savePc.run(); });
    CheckBox pcTwoWepBox = new CheckBox(this);
    pcTwoWepBox.setText("2 start guns");
    pcTwoWepBox.setTextSize(12);
    pcTwoWepBox.setChecked(pc.briefcase.twoWeapons);
    pcTwoWepBox.setOnCheckedChangeListener((v, on) -> { pc.briefcase.twoWeapons = on; savePc.run(); });
    final String[] caseLabels = {"Case: Auto", "Case: S", "Case: M", "Case: L", "Case: XL"};
    Button caseBtn = new Button(this);
    caseBtn.setTextSize(12);
    caseBtn.setText(caseLabels[Math.max(0, Math.min(4, pc.briefcase.caseMode))]);
    caseBtn.setOnClickListener(v -> {
      pc.briefcase.caseMode = (pc.briefcase.caseMode + 1) % caseLabels.length;
      caseBtn.setText(caseLabels[pc.briefcase.caseMode]);
      savePc.run();
    });
    LinearLayout stage2Row1 = new LinearLayout(this);
    stage2Row1.setOrientation(LinearLayout.HORIZONTAL);
    stage2Row1.addView(pcEarlyTuneBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    stage2Row1.addView(pcFullShopBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(stage2Row1);
    LinearLayout stage2Row2 = new LinearLayout(this);
    stage2Row2.setOrientation(LinearLayout.HORIZONTAL);
    stage2Row2.addView(pcTwoWepBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    stage2Row2.addView(caseBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(stage2Row2);
    CheckBox pcDropsBox = new CheckBox(this);
    pcDropsBox.setText("Enemy item drops");
    pcDropsBox.setTextSize(12);
    pcDropsBox.setChecked(pc.items.enemyDrops);
    pcDropsBox.setOnCheckedChangeListener((v, on) -> { pc.items.enemyDrops = on; savePc.run(); });
    CheckBox pcSnakesBox = new CheckBox(this);
    pcSnakesBox.setText("Replace crate snakes");
    pcSnakesBox.setTextSize(12);
    pcSnakesBox.setChecked(pc.items.replaceSnakes);
    pcSnakesBox.setOnCheckedChangeListener((v, on) -> { pc.items.replaceSnakes = on; savePc.run(); });
    LinearLayout stage3Row = new LinearLayout(this);
    stage3Row.setOrientation(LinearLayout.HORIZONTAL);
    stage3Row.addView(pcDropsBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    stage3Row.addView(pcSnakesBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(stage3Row);
    CheckBox pcSameStageDoors = new CheckBox(this);
    pcSameStageDoors.setText("Same-stage doors only");
    pcSameStageDoors.setTextSize(12);
    pcSameStageDoors.setChecked(pc.doors.sameStageOnly);
    pcSameStageDoors.setOnCheckedChangeListener((v, on) -> { pc.doors.sameStageOnly = on; savePc.run(); });
    body.addView(pcSameStageDoors);

    // Phase 1 PC-parity Weapon Stats, Gameplay, Briefcase, Merchant & Item controls.
    final String[] incLabels = {"Low", "Normal", "High"};
    final int[] knifeSteps = {100, 150, 200, 300, 500};
    final String[] leonHpLabels = {"Leon HP: Vanilla", "Leon HP: Random", "Leon HP: Low", "Leon HP: High", "Leon HP: Max"};
    final String[] ashleyHpLabels = {"Ashley HP: Vanilla", "Ashley HP: Low", "Ashley HP: High", "Ashley HP: Max"};
    final int[] pesetaSteps = {15, 25, 45, 65};

    CheckBox pcWepPowBox = new CheckBox(this);
    pcWepPowBox.setText("Rand Firepower");
    pcWepPowBox.setTextSize(12);
    pcWepPowBox.setChecked(pc.weapons.randPower);
    pcWepPowBox.setOnCheckedChangeListener((v, on) -> { pc.weapons.randPower = on; savePc.run(); });
    Button powIncBtn = new Button(this);
    powIncBtn.setTextSize(12);
    powIncBtn.setOnClickListener(v -> {
      pc.weapons.powerInc = (pc.weapons.powerInc + 1) % 3;
      powIncBtn.setText("Power: " + incLabels[pc.weapons.powerInc]);
      savePc.run();
    });
    LinearLayout wepRow1 = new LinearLayout(this);
    wepRow1.setOrientation(LinearLayout.HORIZONTAL);
    wepRow1.addView(pcWepPowBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    wepRow1.addView(powIncBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(wepRow1);

    CheckBox pcWepCapBox = new CheckBox(this);
    pcWepCapBox.setText("Rand Capacity");
    pcWepCapBox.setTextSize(12);
    pcWepCapBox.setChecked(pc.weapons.randCap);
    pcWepCapBox.setOnCheckedChangeListener((v, on) -> { pc.weapons.randCap = on; savePc.run(); });
    Button capIncBtn = new Button(this);
    capIncBtn.setTextSize(12);
    capIncBtn.setOnClickListener(v -> {
      pc.weapons.capInc = (pc.weapons.capInc + 1) % 3;
      capIncBtn.setText("Cap: " + incLabels[pc.weapons.capInc]);
      savePc.run();
    });
    LinearLayout wepRow2 = new LinearLayout(this);
    wepRow2.setOrientation(LinearLayout.HORIZONTAL);
    wepRow2.addView(pcWepCapBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    wepRow2.addView(capIncBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(wepRow2);

    CheckBox pcWepSpdBox = new CheckBox(this);
    pcWepSpdBox.setText("Rand Fire Speed");
    pcWepSpdBox.setTextSize(12);
    pcWepSpdBox.setChecked(pc.weapons.randSpeed);
    pcWepSpdBox.setOnCheckedChangeListener((v, on) -> { pc.weapons.randSpeed = on; savePc.run(); });
    Button knifeBtn = new Button(this);
    knifeBtn.setTextSize(12);
    knifeBtn.setOnClickListener(v -> {
      int at = 0;
      for (int k = 0; k < knifeSteps.length; k++) if (knifeSteps[k] == pc.weapons.knifeMultPct) at = k;
      pc.weapons.knifeMultPct = knifeSteps[(at + 1) % knifeSteps.length];
      knifeBtn.setText(String.format(java.util.Locale.ROOT, "Knife: %.1fx", pc.weapons.knifeMultPct / 100.0));
      savePc.run();
    });
    LinearLayout wepRow3 = new LinearLayout(this);
    wepRow3.setOrientation(LinearLayout.HORIZONTAL);
    wepRow3.addView(pcWepSpdBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    wepRow3.addView(knifeBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(wepRow3);

    CheckBox pcAmmo250Box = new CheckBox(this);
    pcAmmo250Box.setText("250 Ammo Stacks");
    pcAmmo250Box.setTextSize(12);
    pcAmmo250Box.setChecked(pc.weapons.ammoStack250);
    pcAmmo250Box.setOnCheckedChangeListener((v, on) -> { pc.weapons.ammoStack250 = on; savePc.run(); });
    CheckBox pcNadeStackBox = new CheckBox(this);
    pcNadeStackBox.setText("Stack Grenades/RL");
    pcNadeStackBox.setTextSize(12);
    pcNadeStackBox.setChecked(pc.weapons.grenadeStack);
    pcNadeStackBox.setOnCheckedChangeListener((v, on) -> { pc.weapons.grenadeStack = on; savePc.run(); });
    LinearLayout wepRow4 = new LinearLayout(this);
    wepRow4.setOrientation(LinearLayout.HORIZONTAL);
    wepRow4.addView(pcAmmo250Box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    wepRow4.addView(pcNadeStackBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(wepRow4);

    Button leonHpBtn = new Button(this);
    leonHpBtn.setTextSize(12);
    leonHpBtn.setOnClickListener(v -> {
      pc.weapons.leonHpMode = (pc.weapons.leonHpMode + 1) % leonHpLabels.length;
      leonHpBtn.setText(leonHpLabels[pc.weapons.leonHpMode]);
      savePc.run();
    });
    Button ashleyHpBtn = new Button(this);
    ashleyHpBtn.setTextSize(12);
    ashleyHpBtn.setOnClickListener(v -> {
      pc.weapons.ashleyHpMode = (pc.weapons.ashleyHpMode + 1) % ashleyHpLabels.length;
      ashleyHpBtn.setText(ashleyHpLabels[pc.weapons.ashleyHpMode]);
      savePc.run();
    });
    LinearLayout wepRow5 = new LinearLayout(this);
    wepRow5.setOrientation(LinearLayout.HORIZONTAL);
    wepRow5.addView(leonHpBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    wepRow5.addView(ashleyHpBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(wepRow5);

    CheckBox pcNoSameKindBox = new CheckBox(this);
    pcNoSameKindBox.setText("No dup gun kind");
    pcNoSameKindBox.setTextSize(12);
    pcNoSameKindBox.setChecked(pc.briefcase.preventSameKind);
    pcNoSameKindBox.setOnCheckedChangeListener((v, on) -> { pc.briefcase.preventSameKind = on; savePc.run(); });
    CheckBox pcForceHgBox = new CheckBox(this);
    pcForceHgBox.setText("Force handgun");
    pcForceHgBox.setTextSize(12);
    pcForceHgBox.setChecked(pc.briefcase.forceHandgun);
    pcForceHgBox.setOnCheckedChangeListener((v, on) -> { pc.briefcase.forceHandgun = on; savePc.run(); });
    LinearLayout briefRow2 = new LinearLayout(this);
    briefRow2.setOrientation(LinearLayout.HORIZONTAL);
    briefRow2.addView(pcNoSameKindBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    briefRow2.addView(pcForceHgBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(briefRow2);

    CheckBox pcBonusAmmoBox = new CheckBox(this);
    pcBonusAmmoBox.setText("Start-gun ammo boost");
    pcBonusAmmoBox.setTextSize(12);
    pcBonusAmmoBox.setChecked(pc.items.bonusStartAmmo);
    pcBonusAmmoBox.setOnCheckedChangeListener((v, on) -> { pc.items.bonusStartAmmo = on; savePc.run(); });
    Button pesetaBtn = new Button(this);
    pesetaBtn.setTextSize(12);
    pesetaBtn.setOnClickListener(v -> {
      int at = 0;
      for (int k = 0; k < pesetaSteps.length; k++) if (pesetaSteps[k] == pc.items.pesetaDropPct) at = k;
      pc.items.pesetaDropPct = pesetaSteps[(at + 1) % pesetaSteps.length];
      pesetaBtn.setText("Pesetas: " + pc.items.pesetaDropPct + "%");
      savePc.run();
    });
    LinearLayout itemRow2 = new LinearLayout(this);
    itemRow2.setOrientation(LinearLayout.HORIZONTAL);
    itemRow2.addView(pcBonusAmmoBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    itemRow2.addView(pesetaBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(itemRow2);

    CheckBox pcPriceWepBox = new CheckBox(this);
    pcPriceWepBox.setText("Weapon prices");
    pcPriceWepBox.setTextSize(12);
    pcPriceWepBox.setChecked(pc.merchant.priceWeapons);
    pcPriceWepBox.setOnCheckedChangeListener((v, on) -> { pc.merchant.priceWeapons = on; savePc.run(); });
    CheckBox pcPriceUpgBox = new CheckBox(this);
    pcPriceUpgBox.setText("Upgrade prices");
    pcPriceUpgBox.setTextSize(12);
    pcPriceUpgBox.setChecked(pc.merchant.priceUpgrades);
    pcPriceUpgBox.setOnCheckedChangeListener((v, on) -> { pc.merchant.priceUpgrades = on; savePc.run(); });
    LinearLayout merchRow2 = new LinearLayout(this);
    merchRow2.setOrientation(LinearLayout.HORIZONTAL);
    merchRow2.addView(pcPriceWepBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    merchRow2.addView(pcPriceUpgBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(merchRow2);

    CheckBox pcPriceCaseBox = new CheckBox(this);
    pcPriceCaseBox.setText("Case/Vest prices");
    pcPriceCaseBox.setTextSize(12);
    pcPriceCaseBox.setChecked(pc.merchant.priceCases);
    pcPriceCaseBox.setOnCheckedChangeListener((v, on) -> { pc.merchant.priceCases = on; savePc.run(); });
    CheckBox pcPriceItemBox = new CheckBox(this);
    pcPriceItemBox.setText("Herb/Grenade prices");
    pcPriceItemBox.setTextSize(12);
    pcPriceItemBox.setChecked(pc.merchant.priceItems);
    pcPriceItemBox.setOnCheckedChangeListener((v, on) -> { pc.merchant.priceItems = on; savePc.run(); });
    LinearLayout merchRow3 = new LinearLayout(this);
    merchRow3.setOrientation(LinearLayout.HORIZONTAL);
    merchRow3.addView(pcPriceCaseBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    merchRow3.addView(pcPriceItemBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(merchRow3);

    CheckBox pcRandomHpBox = new CheckBox(this);
    pcRandomHpBox.setText(R.string.launch_rand_pc_random_hp);
    pcRandomHpBox.setTextSize(13);
    CheckBox pcSafeBingoBox = new CheckBox(this);
    pcSafeBingoBox.setText(R.string.launch_rand_pc_safe_bingo);
    pcSafeBingoBox.setTextSize(13);
    CheckBox pcSafeCabinBox = new CheckBox(this);
    pcSafeCabinBox.setText(R.string.launch_rand_pc_safe_cabin);
    pcSafeCabinBox.setTextSize(13);
    Button progHpBtn = new Button(this);
    progHpBtn.setTextSize(12);
    Button plagaBtn = new Button(this);
    plagaBtn.setTextSize(12);
    Button helmetBtn = new Button(this);
    helmetBtn.setTextSize(12);
    Button shieldBtn = new Button(this);
    shieldBtn.setTextSize(12);

    Runnable syncPcUi = () -> {
      pcRandomHpBox.setChecked(pc.randomHp);
      pcSafeBingoBox.setChecked(pc.safeBingo);
      pcSafeCabinBox.setChecked(pc.safeCabin);
      pcTwoWepBox.setChecked(pc.briefcase.twoWeapons);
      powIncBtn.setText("Power: " + incLabels[Math.max(0, Math.min(2, pc.weapons.powerInc))]);
      capIncBtn.setText("Cap: " + incLabels[Math.max(0, Math.min(2, pc.weapons.capInc))]);
      knifeBtn.setText(String.format(java.util.Locale.ROOT, "Knife: %.1fx", pc.weapons.knifeMultPct / 100.0));
      leonHpBtn.setText(leonHpLabels[Math.max(0, Math.min(leonHpLabels.length - 1, pc.weapons.leonHpMode))]);
      ashleyHpBtn.setText(ashleyHpLabels[Math.max(0, Math.min(ashleyHpLabels.length - 1, pc.weapons.ashleyHpMode))]);
      pesetaBtn.setText("Pesetas: " + pc.items.pesetaDropPct + "%");
      progHpBtn.setText(pc.progressiveHpPct == 0 ? "Stage HP: off"
          : "Stage HP: +" + pc.progressiveHpPct + "%");
      plagaBtn.setText("Plaga " + pc.plagaPct + "%");
      helmetBtn.setText("Helmet " + pc.helmetPct + "%");
      shieldBtn.setText("Shield " + pc.shieldPct + "%");
    };
    syncPcUi.run();

    pcRandomHpBox.setOnCheckedChangeListener((v, on) -> { pc.randomHp = on; pc.preset = "custom"; savePc.run(); });
    pcSafeBingoBox.setOnCheckedChangeListener((v, on) -> { pc.safeBingo = on; pc.preset = "custom"; savePc.run(); });
    pcSafeCabinBox.setOnCheckedChangeListener((v, on) -> { pc.safeCabin = on; pc.preset = "custom"; savePc.run(); });
    final int[] progSteps = {0, 15, 25, 40, 50};
    progHpBtn.setOnClickListener(v -> {
      int at = 0;
      for (int k = 0; k < progSteps.length; k++) if (progSteps[k] == pc.progressiveHpPct) at = k;
      pc.progressiveHpPct = progSteps[(at + 1) % progSteps.length];
      pc.preset = "custom";
      savePc.run();
      syncPcUi.run();
    });
    final int[] pctSteps = {0, 1, 3, 5, 7, 10, 12, 20, 35, 50};
    plagaBtn.setOnClickListener(v -> {
      int at = 0;
      for (int k = 0; k < pctSteps.length; k++) if (pctSteps[k] == pc.plagaPct) at = k;
      pc.plagaPct = pctSteps[(at + 1) % pctSteps.length];
      pc.preset = "custom";
      savePc.run();
      syncPcUi.run();
    });
    helmetBtn.setOnClickListener(v -> {
      int at = 0;
      for (int k = 0; k < pctSteps.length; k++) if (pctSteps[k] == pc.helmetPct) at = k;
      pc.helmetPct = pctSteps[(at + 1) % pctSteps.length];
      pc.preset = "custom";
      savePc.run();
      syncPcUi.run();
    });
    shieldBtn.setOnClickListener(v -> {
      int at = 0;
      for (int k = 0; k < pctSteps.length; k++) if (pctSteps[k] == pc.shieldPct) at = k;
      pc.shieldPct = pctSteps[(at + 1) % pctSteps.length];
      pc.preset = "custom";
      savePc.run();
      syncPcUi.run();
    });

    LinearLayout presetRow = new LinearLayout(this);
    presetRow.setOrientation(LinearLayout.HORIZONTAL);
    Button pDef = new Button(this); pDef.setText(R.string.launch_rand_preset_default); pDef.setTextSize(12);
    Button pNorm = new Button(this); pNorm.setText(R.string.launch_rand_preset_normal); pNorm.setTextSize(12);
    Button pHard = new Button(this); pHard.setText(R.string.launch_rand_preset_hard); pHard.setTextSize(12);
    pDef.setOnClickListener(v -> {
      EnemyShuffle.PcSettings s = EnemyShuffle.PcSettings.presetDefault();
      pc.preset = s.preset; pc.randomHp = s.randomHp; pc.progressiveHpPct = s.progressiveHpPct;
      pc.safeCabin = s.safeCabin; pc.safeBingo = s.safeBingo;
      pc.plagaPct = s.plagaPct; pc.helmetPct = s.helmetPct; pc.shieldPct = s.shieldPct;
      pc.merchant.priceMinPct = s.merchant.priceMinPct; pc.merchant.priceMaxPct = s.merchant.priceMaxPct;
      pc.merchant.tuneMinPct = s.merchant.tuneMinPct; pc.merchant.tuneMaxPct = s.merchant.tuneMaxPct;
      pc.briefcase.twoWeapons = s.briefcase.twoWeapons; pc.items.enemyDropPct = s.items.enemyDropPct;
      pc.items.pesetaDropPct = s.items.pesetaDropPct;
      pc.weapons.powerInc = s.weapons.powerInc; pc.weapons.capInc = s.weapons.capInc;
      pc.weapons.leonHpMode = s.weapons.leonHpMode;
      savePc.run(); syncPcUi.run();
      EnemyShuffle.logSetting(imports.root, "PRESET default");
    });
    pNorm.setOnClickListener(v -> {
      EnemyShuffle.PcSettings s = EnemyShuffle.PcSettings.presetNormal();
      pc.preset = s.preset; pc.randomHp = s.randomHp; pc.progressiveHpPct = s.progressiveHpPct;
      pc.safeCabin = s.safeCabin; pc.safeBingo = s.safeBingo;
      pc.plagaPct = s.plagaPct; pc.helmetPct = s.helmetPct; pc.shieldPct = s.shieldPct;
      pc.merchant.priceMinPct = s.merchant.priceMinPct; pc.merchant.priceMaxPct = s.merchant.priceMaxPct;
      pc.merchant.tuneMinPct = s.merchant.tuneMinPct; pc.merchant.tuneMaxPct = s.merchant.tuneMaxPct;
      pc.briefcase.twoWeapons = s.briefcase.twoWeapons; pc.items.enemyDropPct = s.items.enemyDropPct;
      pc.items.pesetaDropPct = s.items.pesetaDropPct;
      pc.weapons.powerInc = s.weapons.powerInc; pc.weapons.capInc = s.weapons.capInc;
      pc.weapons.leonHpMode = s.weapons.leonHpMode;
      savePc.run(); syncPcUi.run();
      EnemyShuffle.logSetting(imports.root, "PRESET normal");
    });
    pHard.setOnClickListener(v -> {
      EnemyShuffle.PcSettings s = EnemyShuffle.PcSettings.presetHard();
      pc.preset = s.preset; pc.randomHp = s.randomHp; pc.progressiveHpPct = s.progressiveHpPct;
      pc.safeCabin = s.safeCabin; pc.safeBingo = s.safeBingo;
      pc.plagaPct = s.plagaPct; pc.helmetPct = s.helmetPct; pc.shieldPct = s.shieldPct;
      pc.merchant.priceMinPct = s.merchant.priceMinPct; pc.merchant.priceMaxPct = s.merchant.priceMaxPct;
      pc.merchant.tuneMinPct = s.merchant.tuneMinPct; pc.merchant.tuneMaxPct = s.merchant.tuneMaxPct;
      pc.briefcase.twoWeapons = s.briefcase.twoWeapons; pc.items.enemyDropPct = s.items.enemyDropPct;
      pc.items.pesetaDropPct = s.items.pesetaDropPct;
      pc.weapons.powerInc = s.weapons.powerInc; pc.weapons.capInc = s.weapons.capInc;
      pc.weapons.leonHpMode = s.weapons.leonHpMode;
      savePc.run(); syncPcUi.run();
      EnemyShuffle.logSetting(imports.root, "PRESET hard");
    });
    presetRow.addView(pDef, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    presetRow.addView(pNorm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    presetRow.addView(pHard, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(presetRow);

    LinearLayout pcRuleRow1 = new LinearLayout(this);
    pcRuleRow1.setOrientation(LinearLayout.HORIZONTAL);
    pcRuleRow1.addView(pcRandomHpBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    pcRuleRow1.addView(progHpBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(pcRuleRow1);

    LinearLayout pcRuleRow2 = new LinearLayout(this);
    pcRuleRow2.setOrientation(LinearLayout.HORIZONTAL);
    pcRuleRow2.addView(pcSafeBingoBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    pcRuleRow2.addView(pcSafeCabinBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(pcRuleRow2);

    LinearLayout pcPctRow = new LinearLayout(this);
    pcPctRow.setOrientation(LinearLayout.HORIZONTAL);
    pcPctRow.addView(plagaBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    pcPctRow.addView(helmetBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    pcPctRow.addView(shieldBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(pcPctRow);

    // Every toggled enemy is a pool member. The button beside it is its 1-in-N appearance ratio.
    final int[] options = {getSharedPreferences(RAND_PREFS, MODE_PRIVATE)
        .getInt(RAND_OPTIONS, EnemyShuffle.DEFAULT_OPTIONS)};
    final int[] options2 = {getSharedPreferences(RAND_PREFS, MODE_PRIVATE)
        .getInt(RAND_OPTIONS2, EnemyShuffle.NEW_DEFAULT_OPTIONS2)};
    android.content.SharedPreferences ratioPrefs = getSharedPreferences(RATIO_PREFS, MODE_PRIVATE);
    final int[] ratios = EnemyShuffle.DEFAULT_RATIOS.clone();
    for (int i = 0; i < ratios.length; i++) ratios[i] = ratioPrefs.getInt("r" + i, ratios[i]);
    EnemyShuffle.logSetting(imports.root, "OPEN options=0x" + Integer.toHexString(options[0])
        + " options2=0x" + Integer.toHexString(options2[0])
        + " ratios=" + java.util.Arrays.toString(ratios));
    LinearLayout grid = new LinearLayout(this);
    grid.setOrientation(LinearLayout.VERTICAL);
    for (int i = 0; i < EnemyShuffle.POOL_NAMES.length; i++) {
      if (i == 16) {
        TextView heading = new TextView(this);
        heading.setText("More variants (the last two are experimental)");
        heading.setTextSize(13);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        grid.addView(heading);
      }
      final int idx = i, flag = EnemyShuffle.POOL_BITS[i];
      final boolean secondWord = i >= 16;
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      CheckBox box = new CheckBox(this);
      box.setText(EnemyShuffle.POOL_NAMES[i]);
      box.setTextSize(13);
      box.setChecked(((secondWord ? options2[0] : options[0]) & flag) != 0);
      box.setOnCheckedChangeListener((v, on) -> {
        if (secondWord) {
          options2[0] = on ? options2[0] | flag : options2[0] & ~flag;
          getSharedPreferences(RAND_PREFS, MODE_PRIVATE).edit()
              .putInt(RAND_OPTIONS2, options2[0]).apply();
        } else {
          options[0] = on ? options[0] | flag : options[0] & ~flag;
          getSharedPreferences(RAND_PREFS, MODE_PRIVATE).edit()
              .putInt(RAND_OPTIONS, options[0]).apply();
        }
        EnemyShuffle.logSetting(imports.root, "POOL " + EnemyShuffle.POOL_NAMES[idx] + " -> "
            + (on ? "on" : "off") + " options=0x"
            + Integer.toHexString(secondWord ? options2[0] : options[0]));
      });
      row.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
      Button ratioButton = new Button(this);
      ratioButton.setTextSize(12);
      Runnable showRatio = () -> ratioButton.setText(ratios[idx] == 0
          ? getString(R.string.launch_rand_ratio_off)
          : getString(R.string.launch_rand_ratio, ratios[idx]));
      showRatio.run();
      ratioButton.setOnClickListener(v -> {
        int at = 0;
        for (int k = 0; k < EnemyShuffle.RATIO_STEPS.length; k++) {
          if (EnemyShuffle.RATIO_STEPS[k] == ratios[idx]) at = k;
        }
        ratios[idx] = EnemyShuffle.RATIO_STEPS[(at + 1) % EnemyShuffle.RATIO_STEPS.length];
        showRatio.run();
        ratioPrefs.edit().putInt("r" + idx, ratios[idx]).apply();
        EnemyShuffle.logSetting(imports.root, "RATIO " + EnemyShuffle.POOL_NAMES[idx] + " -> "
            + (ratios[idx] == 0 ? "off" : "1-in-" + ratios[idx]));
      });
      row.addView(ratioButton, new LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT));
      grid.addView(row);
    }
    // The remaining switches are modifiers, not enemies.
    final int[] mods = EnemyShuffle.MODIFIER_BITS;
    final int[] modLabels = {R.string.launch_rand_variety, R.string.launch_rand_helmets,
        R.string.launch_rand_shields, R.string.launch_rand_plagas, R.string.launch_rand_dynamite,
        R.string.launch_rand_mixed, R.string.launch_rand_safe_cabin,
        R.string.launch_rand_shared_set, R.string.launch_rand_reset_set};
    for (int i = 0; i < mods.length; i += 2) {
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      for (int k = i; k < Math.min(i + 2, mods.length); k++) {
        final int label = k;
        final int flag = mods[k];
        CheckBox box = new CheckBox(this);
        box.setText(modLabels[k]);
        box.setTextSize(13);
        box.setChecked((options[0] & flag) != 0);
        box.setOnCheckedChangeListener((v, on) -> {
          options[0] = on ? options[0] | flag : options[0] & ~flag;
          getSharedPreferences(RAND_PREFS, MODE_PRIVATE).edit().putInt(RAND_OPTIONS, options[0]).apply();
          EnemyShuffle.logSetting(imports.root, "MOD " + getString(modLabels[label]) + " -> "
              + (on ? "on" : "off") + " options=0x" + Integer.toHexString(options[0]));
        });
        row.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
      }
      grid.addView(row);
    }
    body.addView(grid);

    final TextView randStatus = new TextView(this);
    randStatus.setTextSize(12);
    randStatus.setPadding(0, dp(6), 0, dp(6));
    body.addView(randStatus);
    // The dealt lists live beside the import (imports.root, = <data>/game), because that is the
    // folder the core is started with: CoreBridge.start(imports.root). AppStorage.base(this) is one
    // level above it, so a marker written there was never found and the deal looked inactive.
    Runnable refresh = () -> randStatus.setText(imports.root != null && EnemyShuffle.active(imports.root)
        ? getString(R.string.launch_rand_active) : getString(R.string.launch_rand_inactive));
    refresh.run();

    halfButton(body, getString(R.string.launch_rand_deal), () -> {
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
      getSharedPreferences(RAND_PREFS, MODE_PRIVATE).edit().putLong(RAND_SEED, seed).apply();
      File data = imports.root;
      if (data == null) {
        randStatus.setText(R.string.launch_rand_no_disc);
        return;
      }
      File disc = new File(data, "disc1/files");
      if (!disc.isDirectory()) {
        randStatus.setText(R.string.launch_rand_no_disc);
        return;
      }
      randStatus.setText(R.string.launch_rand_working);
      final long s = seed;
      final int opts = options[0];
      final int opts2 = options2[0];
      // off the UI thread: the four test rooms are dealt, written and re-read
      new Thread(() -> {
        EnemyShuffle.Result r = EnemyShuffle.dealRooms(data, disc, s, opts, opts2, ratios, pc);
        // Say what the pool actually is: a deal with most members off or at ratio Off looks like
        // "nothing randomized" in the game (report 20261127 -- only Dr. Salvador was enabled, and
        // its ids are villager models).
        StringBuilder pool = new StringBuilder();
        int enabled = 0;
        for (int i = 0; i < EnemyShuffle.POOL_NAMES.length; i++) {
          if (((i < 16 ? opts : opts2) & EnemyShuffle.POOL_BITS[i]) == 0 || ratios[i] <= 0) continue;
          enabled++;
          if (pool.length() > 0) pool.append(", ");
          pool.append(EnemyShuffle.POOL_NAMES[i]).append(" (1-in-").append(ratios[i]).append(')');
        }
        String poolNote = enabled == 0
            ? "The pool is EMPTY: every enemy toggle is off or its ratio is Off, so the game stays "
              + "as on the disc. Turn on the enemies you want, then deal again. "
            : "Pool (" + enabled + "): " + pool + ". ";
        android.util.Log.i("EnemyShuffle", "deal summary: options=" + opts
            + " options2=" + opts2 + " enabled=" + enabled
            + " ratios=" + java.util.Arrays.toString(ratios));
        // Show the result written by this deal, not a prediction made before it. enemies.txt is
        // written next to the sidecars by dealRooms() after the final budget checks.
        String details = r.message;
        if (r.ok) {
          File result = new File(data, "randomizer/enemies/enemies.txt");
          StringBuilder text = new StringBuilder();
          try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(result))) {
            String line;
            while ((line = br.readLine()) != null) text.append(line).append('\n');
          } catch (java.io.IOException ex) {
            text.setLength(0);
          }
          if (text.length() > 0) details = text.toString();
        }
        final String resultText = poolNote + details;
        runOnUiThread(() -> {
          randStatus.setText(r.ok ? getString(R.string.launch_rand_done, resultText) : resultText);
          if (r.ok) {
            android.widget.ScrollView sv = new android.widget.ScrollView(MainActivity.this);
            TextView tv = new TextView(MainActivity.this);
            tv.setText(resultText);
            tv.setTextSize(13);
            tv.setPadding(dp(12), dp(8), dp(12), dp(8));
            sv.addView(tv);
            new AlertDialog.Builder(MainActivity.this)
                .setTitle(R.string.launch_rand_deal_result)
                .setView(sv).setPositiveButton(android.R.string.ok, null).show();
          }
        });
      }, "enemy-deal").start();
    }, null);
    halfButton(body, getString(R.string.launch_rand_off), () -> {
      EnemyShuffle.logSetting(imports.root, "TURN_OFF");
      randStatus.setText(EnemyShuffle.clear(imports.root));
    }, null);
  }

  private void heading(LinearLayout body, String text) {
    LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
    TextView t = new TextView(this); t.setText(text); t.setTextSize(16); t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    t.setGravity(Gravity.CENTER); t.setPadding(dp(12), 0, dp(12), 0);
    LinearLayout.LayoutParams side = new LinearLayout.LayoutParams(0, Math.max(1, dp(1)), 1f);
    LinearLayout.LayoutParams mid = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    row.addView(rule(t.getCurrentTextColor()), side); row.addView(t, mid); row.addView(rule(t.getCurrentTextColor()), new LinearLayout.LayoutParams(side));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.topMargin = dp(14); lp.bottomMargin = dp(2); body.addView(row, lp);
  }
  /** A button over the left half of a row, `beside` (or nothing) in the right half. */
  private Button halfButton(LinearLayout body, String label, Runnable action, TextView beside) {
    LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
    Button b = new Button(this); b.setText(label); b.setOnClickListener(v -> action.run());
    row.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    View right = beside != null ? beside : new View(this);
    if (beside != null) beside.setPadding(dp(16), 0, 0, 0);
    row.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(row); return b;
  }
  private Button button(LinearLayout body, String label, Runnable action) {
    Button b = new Button(this); b.setText(label); b.setOnClickListener(v -> action.run()); body.addView(b); return b;
  }
  private Spinner spinner(LinearLayout body, List<String> labels) {
    Spinner s = new Spinner(this); body.addView(s); setChoices(s, labels); return s;
  }
  private void setChoices(Spinner spinner, List<String> labels) {
    ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); spinner.setAdapter(adapter);
  }
  private AdapterView.OnItemSelectedListener selected(Runnable action) {
    return new AdapterView.OnItemSelectedListener() {
      @Override public void onItemSelected(AdapterView<?> p, View v, int position, long id) { action.run(); }
      @Override public void onNothingSelected(AdapterView<?> p) { updateOpenState(); }
    };
  }
  private RoomCatalog.Entry selectedRoom() {
    int index = rooms.getSelectedItemPosition(); return index >= 0 && index < shown.size() ? shown.get(index) : null;
  }
  private void fillRooms() {
    if (catalog == null) { updateOpenState(); return; }
    String last = getPreferences(MODE_PRIVATE).getString("room", "r100");
    shown = catalog.filter(Math.max(0, category.getSelectedItemPosition())); List<String> labels = new ArrayList<>(); int selected = 0;
    for (int i = 0; i < shown.size(); ++i) { labels.add(shown.get(i).label()); if (shown.get(i).id.equals(last)) selected = i; }
    setChoices(rooms, labels); rooms.setSelection(selected); roomChanged();
  }
  private void roomChanged() {
    RoomCatalog.Entry entry = selectedRoom();
    setChoices(mode, entry != null && entry.combatTest() ? Arrays.asList(getString(R.string.mode_explore), getString(R.string.mode_combat_test))
        : Collections.singletonList(getString(entry != null && !entry.walkable() && entry.explorable() ? R.string.mode_scene_only : R.string.mode_explore)));
    updateOpenState();
  }
  /** The game may start: Disc 1, and in the core mode both discs (project owner, 17.10.2026). */
  private boolean gameReady() {
    // core mode: both discs of one release (port/docs/retail-eu-plan.md, retail-us-plan.md, retail-jp-plan.md:
    // debug build, European, US, Japanese or Korean discs)
    return discReady(1) && (!core || (discReady(2) && DiscInstaller.sameRelease(imports.root)));
  }
  /** "ready (European release)" ... in the core launcher, "missing" without the disc. */
  private String discState(int number) {
    if (!discReady(number)) return getString(R.string.missing);
    return getString(R.string.core_disc_ready, ImportManager.releaseName(DiscInstaller.release(new File(imports.root, "disc" + number))));
  }
  private boolean discReady(int number) {
    if (imports.root == null) return false;
    File disc = new File(imports.root, "disc" + number);
    // the core mounts the disc from sys/fst.bin: older imports must be repeated
    return core ? DiscInstaller.coreReady(disc, number) : DiscInstaller.ready(disc, number);
  }
  private void updateOpenState() {
    if (open == null) return;
    RoomCatalog.Entry entry = selectedRoom();
    boolean available = entry != null && entry.explorable() && discReady(1) && (discReady(entry.disc) ||
        (discReady(2) && new File(imports.root, "disc2/files/" + entry.path).isFile()));
    roomNote.setText(entry == null ? "" : !entry.explorable() ? getString(R.string.browser_room_unsupported)
        : !discReady(1) ? getString(R.string.browser_missing_disc, 1)
        : !available ? getString(R.string.browser_missing_disc, entry.disc)
        : !entry.walkable() ? getString(R.string.browser_room_dynamic_floor)
        : getString(R.string.browser_room_note, entry.area(), entry.id));
    open.setEnabled(available && !loading && !imports.busy); category.setEnabled(!loading && !imports.busy); rooms.setEnabled(!loading && !imports.busy);
    mode.setEnabled(!loading && !imports.busy && entry != null && entry.combatTest());
  }
  private void openSelected() {
    RoomCatalog.Entry entry = selectedRoom(); if (entry == null || !entry.explorable() || loading || imports.busy) return;
    openRoom(entry, mode.getSelectedItemPosition() != 1 || !entry.combatTest(), 0);
  }
  private void openTest(String id, boolean explore, int profile) {
    if (catalog == null || loading || imports.busy || !discReady(1)) return;
    for (RoomCatalog.Entry entry : catalog.filter(2)) if (id.equals(entry.id)) { openRoom(entry, explore, profile); return; }
    status.setText(getString(R.string.browser_load_error, "Test room is missing from the catalog"));
  }
  private void openRoom(RoomCatalog.Entry entry, final boolean explore, final int profile) {
    final File root = imports.root;
    loading = true; updateOpenState(); status.setText(getString(R.string.browser_loading, entry.id));
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); getPreferences(MODE_PRIVATE).edit().putString("room", entry.id).apply();
    worker.execute(() -> {
      File file = null; String error = null;
      try (Reader rows = new InputStreamReader(getAssets().open("rooms.tsv"), StandardCharsets.UTF_8);
           Reader blocks = new InputStreamReader(getAssets().open("blocks.tsv"), StandardCharsets.UTF_8)) {
        RoomRepository repository = new RoomRepository(root, getCacheDir(), rows, blocks,
            (source, output) -> NativeBridge.decodeRoom(source.getAbsolutePath(), output.getAbsolutePath()));
        file = repository.prepare(entry.id);
        if (Thread.currentThread().isInterrupted()) throw new IOException("Loading canceled");
        NativeBridge.inspectScene(file.getAbsolutePath());
      } catch (Exception e) { error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(); }
      final File prepared = file; final String failure = error;
      main.post(() -> {
        if (destroyed) return; loading = false; getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); changed();
        if (failure != null || prepared == null) { status.setText(getString(R.string.browser_load_error, failure)); return; }
        status.setText(""); startActivity(new Intent(this, ControllerActivity.class).putExtra("previewScene", prepared.getAbsolutePath())
            .putExtra("sceneRoom", entry.id).putExtra("exploreMode", explore).putExtra("testProfile", profile));
      });
    });
  }
  private void showMenu() {
    new AlertDialog.Builder(this).setTitle(R.string.browser_menu).setItems(new String[]{getString(R.string.browser_data), getString(R.string.browser_diagnostics)}, (dialog, which) -> {
      if (which == 0) { importPanel.setVisibility(importPanel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        if (importPanel.getVisibility() == View.VISIBLE) disc1.requestFocus(); }
      else new AlertDialog.Builder(this).setTitle(R.string.browser_diagnostics).setItems(new String[]{getString(R.string.open_test), getString(R.string.room_test)},
          (d, test) -> startActivity(new Intent(this, test == 0 ? ControllerActivity.class : RoomCheckActivity.class))).show();
    }).show();
  }
  private void choose(int disc) {
    if (loading) return; Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("*/*");
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); startActivityForResult(i, disc);
  }
  @Override protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if ((request == 1 || request == 2) && result == RESULT_OK && data != null && data.getData() != null) imports.start(data.getData(), request);
    if (request == REQUEST_TREE && result == RESULT_OK && data != null && data.getData() != null) folderChosen(data.getData());
  }
  @Override protected void onResume() {
    super.onResume(); imports.attach(this); warnFirst();
    // back from Android's settings of all files access (Android 11 and later): granted, the folder picker follows
    if (folderPermissionAsked) {
      folderPermissionAsked = false;
      if (DataFolder.hasPermission(this)) openTree(); else note(getString(R.string.data_folder_permission_denied));
    }
  }
  @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
    super.onRequestPermissionsResult(request, permissions, results);
    if (request != REQUEST_STORAGE) return;
    if (DataFolder.hasPermission(this)) openTree(); else note(getString(R.string.data_folder_permission_denied));
  }

  // ---- the data folder of the player's choice (the flavour sideload, 1.0; DataFolder) ----

  /** Its heading, the folder in use and the buttons "Choose folder" and "Restore default". */
  private void dataFolderSection(LinearLayout body) {
    heading(body, getString(R.string.data_folder_heading));
    folderPath = new TextView(this); folderPath.setGravity(Gravity.CENTER_HORIZONTAL); folderPath.setPadding(0, dp(2), 0, dp(2));
    body.addView(folderPath);
    LinearLayout row = new LinearLayout(this);
    folderChoose = new Button(this); folderChoose.setText(R.string.data_folder_choose); folderChoose.setOnClickListener(v -> chooseFolder());
    folderReset = new Button(this); folderReset.setText(R.string.data_folder_reset); folderReset.setOnClickListener(v -> change(null));
    row.addView(folderChoose, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    row.addView(folderReset, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    body.addView(row);
    showFolder();
    // the chosen folder cannot be used at this start (permission gone, SD card or USB drive missing): the app's own
    String why = AppStorage.fallback(this);
    if (why != null && !folderNoted) {
      folderNoted = true;
      note(getString(R.string.data_folder_unavailable, DataFolder.chosen(this), why));
    }
  }

  private void showFolder() {
    if (folderPath == null) return;
    String custom = DataFolder.chosen(this);
    File base = AppStorage.base(this);
    folderPath.setText(custom != null && base.getAbsolutePath().equals(custom) ? base.getAbsolutePath()
        : getString(R.string.data_folder_own, base.getAbsolutePath()));
    boolean idle = !imports.busy && !loading && !folderBusy;
    folderChoose.setEnabled(idle);
    folderReset.setEnabled(idle && custom != null);
  }

  /** "Choose folder": the storage permission first (explained), then the system's folder picker. */
  private void chooseFolder() {
    if (imports.busy || loading || folderBusy) return;
    if (DataFolder.hasPermission(this)) { openTree(); return; }
    new AlertDialog.Builder(this).setTitle(Build.VERSION.SDK_INT >= 30 ? R.string.data_folder_permission_title
            : R.string.data_folder_permission_title_storage)
        .setMessage(Build.VERSION.SDK_INT >= 30 ? R.string.data_folder_permission_all_files : R.string.data_folder_permission_storage)
        .setPositiveButton(android.R.string.ok, (d, w) -> askPermission())
        .setNegativeButton(android.R.string.cancel, null).show();
  }

  /** Android 11 and later: its settings of all files access for the app (else of all apps); Android 6 to 10: the
   *  storage permission. Checked again in onResume or onRequestPermissionsResult. */
  private void askPermission() {
    if (Build.VERSION.SDK_INT >= 30) {
      folderPermissionAsked = true;
      try {
        startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName())));
      } catch (ActivityNotFoundException e) {
        try {
          startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
        } catch (ActivityNotFoundException e2) {
          folderPermissionAsked = false;
          note(getString(R.string.data_folder_permission_denied));
        }
      }
    } else if (Build.VERSION.SDK_INT >= 23) {
      requestPermissions(new String[] {android.Manifest.permission.READ_EXTERNAL_STORAGE,
          android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQUEST_STORAGE);
    }
  }

  private void openTree() {
    try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQUEST_TREE); }
    catch (ActivityNotFoundException e) { note(getString(R.string.data_folder_no_picker)); }
  }

  /** The picker's folder as a real path, checked: the app's data go there (change), or a note why not. */
  private void folderChosen(Uri tree) {
    String primary = Environment.getExternalStorageDirectory().getAbsolutePath(), path;
    try { path = DataFolder.pathOfTree(tree.getAuthority(), DocumentsContract.getTreeDocumentId(tree), primary); }
    catch (IllegalArgumentException e) { path = null; }
    String[] checked = DataFolder.check(path, primary);
    if (checked[0] == null) {
      note(getString(DataFolder.ANDROID.equals(checked[1]) ? R.string.data_folder_android : R.string.data_folder_not_local));
      return;
    }
    File to = new File(checked[0]);
    String problem = DataFolder.prepare(to);
    if (problem != null) { note(getString(R.string.data_folder_not_usable, to.getAbsolutePath(), problem)); return; }
    change(to.getAbsolutePath());
  }

  /** The data folder becomes `path` (null: the app's own): its data moved along on request, then a new start. */
  private void change(String path) {
    if (imports.busy || loading || folderBusy) return;
    File from = AppStorage.base(this), to = path == null ? AppStorage.standard(this) : new File(path);
    if (from.getAbsolutePath().equals(to.getAbsolutePath())) {
      // (the chosen folder could not be used and the app's own is in use: only the choice goes)
      if (path == null && DataFolder.chosen(this) != null) commit(null);
      else note(getString(R.string.data_folder_same, to.getAbsolutePath()));
      return;
    }
    if (!DataFolder.present(to).isEmpty()) {
      new AlertDialog.Builder(this).setMessage(getString(R.string.data_folder_existing, to.getAbsolutePath()))
          .setPositiveButton(android.R.string.ok, (d, w) -> commit(path)).setNegativeButton(android.R.string.cancel, null).show();
      return;
    }
    if (DataFolder.present(from).isEmpty()) { commit(path); return; }
    new AlertDialog.Builder(this).setTitle(R.string.data_folder_move_title)
        .setMessage(getString(R.string.data_folder_move_text, from.getAbsolutePath(), to.getAbsolutePath()))
        // (Android's own "yes" and "no" read "OK" and "Cancel" on newer versions: the buttons say what they do)
        .setPositiveButton(R.string.data_folder_move_yes, (d, w) -> move(from, to, path))
        .setNegativeButton(R.string.data_folder_move_no, (d, w) -> commit(path))
        .setNeutralButton(android.R.string.cancel, null).show();
  }

  /** Moves the data (DataFolder.move) with its progress; done, the new folder is kept and the app starts again. */
  private void move(File from, File to, String path) {
    folderBusy = true; showFolder();
    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(20), dp(8), dp(20), 0);
    ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); bar.setMax(1000); box.addView(bar);
    TextView text = new TextView(this); box.addView(text);
    AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.data_folder_moving).setView(box).setCancelable(false).show();
    android.content.Context app = getApplicationContext();
    long[] shownAt = {0};
    worker.execute(() -> {
      String problem = DataFolder.move(from, to, (done, total) -> {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - shownAt[0] < 200 && done < total) return;
        shownAt[0] = now;
        main.post(() -> {
          bar.setProgress(total > 0 ? (int) (done * 1000 / total) : 1000);
          text.setText(getString(R.string.data_folder_moved_of, DataFolder.megabytes(done), DataFolder.megabytes(total)));
        });
      });
      // (kept here, so a new start takes the new folder even should this screen be gone)
      if (problem == null) DataFolder.choose(app, path);
      main.post(() -> {
        if (destroyed) return;
        dialog.dismiss();
        folderBusy = false;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (problem != null) { note(getString(R.string.data_folder_move_failed, problem, from.getAbsolutePath())); showFolder(); }
        else commit(path);
      });
    });
  }

  /** Keeps the choice and starts the app again (LauncherRestartActivity), so the imports, the core and the logs take
   *  the new folder from the start. */
  private void commit(String path) {
    DataFolder.choose(this, path);
    Toast.makeText(this, R.string.data_folder_restart, Toast.LENGTH_LONG).show();
    startActivity(new Intent(this, LauncherRestartActivity.class)
        .putExtra(LauncherRestartActivity.GAME_PID, android.os.Process.myPid()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  }

  private void note(String text) {
    if (destroyed) return;
    new AlertDialog.Builder(this).setMessage(text).setPositiveButton(android.R.string.ok, null).show();
  }
  @Override protected void onPause() { imports.detach(this); super.onPause(); }
  @Override public void changed() {
    // the core launcher shows the import prompt as its heading: the status line only for the rest
    if (!loading) status.setText(core && ImportManager.PROMPT.equals(imports.status) ? "" : imports.status);
    discs.setText(getString(R.string.disc_status, getString(discReady(1) ? R.string.ready : R.string.missing), getString(discReady(2) ? R.string.ready : R.string.missing)));
    disc1.setEnabled(imports.root != null && !imports.busy && !loading); disc2.setEnabled(imports.root != null && !imports.busy && !loading); cancel.setEnabled(imports.busy);
    if (core) {
      cancel.setVisibility(imports.busy ? View.VISIBLE : View.GONE);  // the launcher's two buttons, Cancel while importing
      disc1State.setText(getString(R.string.core_disc_state, 1, discState(1)));
      disc2State.setText(getString(R.string.core_disc_state, 2, discState(2)));
      // two discs of different releases: say so, whatever the last import said
      String mixed = imports.busy ? null : imports.mixedReleases();
      if (mixed != null && !loading) status.setText(mixed);
      // no empty line between the import heading and its buttons
      status.setVisibility(status.getText().length() == 0 ? View.GONE : View.VISIBLE);
    }
    if (!gameReady() || imports.busy) importPanel.setVisibility(View.VISIBLE);
    if (start != null) start.setEnabled(gameReady() && !imports.busy && !loading && !folderBusy);
    showFolder();
    if (imports.busy || loading) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    updateOpenState();
    // no self-start: the launcher stays after an import and at every cold start (AUTO_START only for the way back
    // into the game); the discs there no longer pull the app into the game
    if(autoStart&&!startupShown&&gameReady()&&!imports.busy&&!loading)startOriginalTitle();
  }
  @Override public boolean dispatchKeyEvent(KeyEvent e) {
    if ((e.getSource() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD &&
        (e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_A || e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_B))
      return super.dispatchKeyEvent(new KeyEvent(e.getDownTime(), e.getEventTime(), e.getAction(),
          e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_A ? KeyEvent.KEYCODE_DPAD_CENTER : KeyEvent.KEYCODE_BACK,
          e.getRepeatCount(), e.getMetaState(), e.getDeviceId(), e.getScanCode(), e.getFlags(), InputDevice.SOURCE_DPAD));
    return super.dispatchKeyEvent(e);
  }
  @Override protected void onDestroy() { destroyed = true; if (warning != null) warning.dismiss(); worker.shutdownNow(); main.removeCallbacksAndMessages(null); super.onDestroy(); }
}
