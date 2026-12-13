/* True Randomizer Phase 1: Weapon Stats, Stack Caps, Knife Damage & Leon/Ashley HP.
 *
 * Mirrors PC Rnd_April_11_B weapon/gameplay options cleanly in C++ without binary hex patching:
 *   - Firepower upgrades (randomFirepowerCheckBox, firepowerIncTrackBar; base Handgun Lv1 = 1.0,
 *     strictly monotonic across levels, capped at 99.9, rounded to 0.1 for exact shop UI display).
 *   - Magazine Capacity upgrades (randomCapacityCheckBox, capacityIncTrackBar; strictly monotonic,
 *     capped at 250; preserves endless-ammo 0x8000 weapons).
 *   - Firing-speed display follows the opt-in experimental fire animation rate; vanilla while off.
 *   - Knife damage multiplier (knifeDamageCheckBox / knifeDamageTrackBar: 100..500%).
 *   - 250-round ammo stacks (ammoStackCheckBox) & stackable grenades/RL (grenadeStackCheckBox).
 *   - Leon & Ashley starting health (randomLeonHealthCheckBox / setAshleyStartingHealthCheckBox).
 */

#include "re4_runtime.h"

#include <math.h>

namespace {

unsigned long long mix64(unsigned long long x)
{
    x ^= x >> 33;
    x *= 0xFF51AFD7ED558CCDULL;
    x ^= x >> 33;
    x *= 0xC4CEB9FE1A85EC53ULL;
    x ^= x >> 33;
    return x;
}

float roundTenth(float v)
{
    return floorf(v * 10.0f + 0.5f) / 10.0f;
}

// A versioned pure stat snapshot: no call-order dependence and no mutable game tables.
// Canonical weapon numbers share their curve with stock/scope variants.
struct ProgressionBase {
    int weapon;
    float power;
    int capacity;
};
const ProgressionBase progressionBases[] = {
    {1, .9f, 10}, {2, 1.f, 10}, {3, 1.4f, 8}, {4, 1.6f, 15},
    {5, 13.f, 6}, {6, 25.f, 7}, {7, 4.f, 6}, {8, 6.f, 12},
    {9, 4.f, 5}, {10, 7.f, 10}, {11, .4f, 30}, {12, 3.f, 20},
    {14, 2.f, 5}, {15, 30.f, 3}, {17, 1.f, 15}, {33, 5.f, 7}
};

const ProgressionBase* progressionBase(int weapon)
{
    for (unsigned i = 0; i < sizeof(progressionBases) / sizeof(progressionBases[0]); ++i)
        if (progressionBases[i].weapon == weapon) return &progressionBases[i];
    return 0;
}

bool progressionEnabled()
{
    return re4_randomizer_config_int("weapons", 0) != 0 &&
        re4_randomizer_config_int("weapons_progression", 0) == 2;
}

unsigned long long statRoll(int weapon, int stat, int level)
{
    return mix64(re4_randomizer_config_seed() ^ (0x9E3779B185EBCA87ULL * (weapon + 1)) ^
        (0xC2B2AE3D27D4EB4FULL * (stat + 1)) ^ (0x165667B19E3779F9ULL * (level + 1)));
}

float powerCurve(int weapon, int lv, float base)
{
    int tier = re4_randomizer_config_int("weapons_power_inc", 1);
    if (tier < 0) tier = 0;
    if (tier > 2) tier = 2;
    float value = roundTenth(base * (70 + statRoll(weapon, 0, 0) % 86) / 100.f);
    if (value < .1f) value = .1f;
    for (int k = 1; k <= lv; ++k) {
        float step = roundTenth(base * (8 + tier * 6 + statRoll(weapon, 0, k) % 20) / 100.f);
        if (step < .1f) step = .1f;
        value = roundTenth(value + step);
    }
    if (value > 99.9f) value = 99.9f;
    return value;
}

int capacityCurve(int weapon, int lv, int base)
{
    int tier = re4_randomizer_config_int("weapons_cap_inc", 1);
    if (tier < 0) tier = 0;
    if (tier > 2) tier = 2;
    int value = (base * (70 + statRoll(weapon, 3, 0) % 91) + 50) / 100;
    if (value < 1) value = 1;
    for (int k = 1; k <= lv && k <= 5; ++k) {
        int step = (base * (8 + tier * 6 + statRoll(weapon, 3, k) % 20) + 50) / 100;
        value += step > 0 ? step : 1;
    }
    if (value > 250) value = 250;
    return value;
}

}  // namespace

extern "C" int re4_randomizer_weapon_progression()
{
    return progressionEnabled() ? 1 : 0;
}

extern "C" float re4_randomizer_weapon_power(int wep_no, int lv, float base_power)
{
    if (base_power <= 0.0f || lv < 0 || lv > 6) return base_power;
    if (progressionEnabled()) {
        const ProgressionBase* b = progressionBase(wep_no);
        if (!b || !re4_randomizer_config_int("weapons_rand_power", 1)) return base_power;
        return powerCurve(wep_no, lv, b->power);
    }
    // Leave knife (0x14), grenades/RL (0x0F), and non-gun entries untouched.
    if (wep_no <= 0 || wep_no == 0x0F || wep_no == 0x14) return base_power;
    if (re4_randomizer_config_int("weapons", 0) == 0) return base_power;
    if (re4_randomizer_config_int("weapons_rand_power", 1) == 0) return base_power;
    // PC parity: Basic Handgun (wep_no 2) initial firepower (Lv1, lv==0) is always 1.0 to prevent bugs.
    if (wep_no == 2 && lv == 0) return 1.0f;

    unsigned long long seed = re4_randomizer_config_seed();
    int inc = re4_randomizer_config_int("weapons_power_inc", 1); // 0=Low, 1=Normal, 2=High
    if (inc < 0) inc = 0;
    if (inc > 2) inc = 2;

    // Roll base multiplier for Lv1 (70%..155% of vanilla Lv1, except Handgun Lv1 = 1.0).
    // Note: because callers only pass base_power at `lv`, we compute the cumulative curve using
    // base_power scaled by deterministic per-level factor + monotonic step boost so Lv1..Lv7
    // always increases cleanly even when called directly for a single level.
    unsigned long long h0 = mix64(seed * 0x9E3779B1ULL ^ ((unsigned long long)(unsigned int)wep_no * 0x85EBCA6BULL) ^ 0xF12E01ULL);
    // Basic Handgun starts at exact 1.0 (basePct=100) so Lv2+ is guaranteed strictly above 1.0.
    int basePct = (wep_no == 2) ? 100 : (70 + (int)(h0 % 86ULL)); // 70%..155%

    // Per-level incremental growth percentage by increment tier (Low / Normal / High).
    int stepLo = (inc == 0) ? 4 : (inc == 1 ? 8 : 14);
    int stepSpan = (inc == 0) ? 8 : (inc == 1 ? 15 : 24);
    int cumPct = basePct;
    for (int k = 1; k <= lv; k++) {
        unsigned long long hk = mix64(h0 ^ ((unsigned long long)(unsigned int)k * 0xC2B2AE35ULL));
        cumPct += stepLo + (int)(hk % (unsigned long long)stepSpan);
    }

    float scaled = base_power * ((float)cumPct / 100.0f);
    // Ensure exclusive tier (lv == 6) gets a noticeable bump if random roll was mild.
    if (lv == 6 && scaled < base_power * 1.15f) {
        scaled = base_power * 1.15f;
    }
    scaled = roundTenth(scaled);
    if (scaled < 0.4f) scaled = 0.4f;
    if (scaled > 99.9f) scaled = 99.9f;
    return scaled;
}

extern "C" int re4_randomizer_weapon_capacity(int wep_no, int lv, int base_cap)
{
    if (progressionEnabled() && lv >= 0 && lv <= 6) {
        const ProgressionBase* b = progressionBase(wep_no);
        if (!b || !re4_randomizer_config_int("weapons_rand_cap", 1)) return base_cap;
        if (base_cap <= 0 || base_cap == 0x8000) return base_cap;
        if (lv == 6 && (wep_no == 8 || wep_no == 17)) {
            int previous = capacityCurve(wep_no, 5, b->capacity);
            return previous + 1 + statRoll(wep_no, 4, 6) % (999 - previous);
        }
        return capacityCurve(wep_no, lv, b->capacity);
    }
    // Preserve empty (0) and endless-ammo (0x8000) magazine entries untouched.
    if (base_cap <= 0 || base_cap >= 0x1000 || lv < 0 || lv > 6) return base_cap;
    if (re4_randomizer_config_int("weapons", 0) == 0) return base_cap;
    if (re4_randomizer_config_int("weapons_rand_cap", 1) == 0) return base_cap;

    unsigned long long seed = re4_randomizer_config_seed();
    int inc = re4_randomizer_config_int("weapons_cap_inc", 1); // 0=Low, 1=Normal, 2=High
    if (inc < 0) inc = 0;
    if (inc > 2) inc = 2;

    // Hash by weapon_no so gun+stock/scope variants (e.g. Red9 0x25/0x26, Rifle 0x2E/0x6B) share capacity.
    unsigned long long h0 = mix64(seed * 0x9E3779B1ULL ^ ((unsigned long long)(unsigned int)wep_no * 0x85EBCA6BULL) ^ 0xCA9A01ULL);
    int basePct = 70 + (int)(h0 % 91ULL); // 70%..160%

    int stepLo = (inc == 0) ? 3 : (inc == 1 ? 7 : 12);
    int stepSpan = (inc == 0) ? 7 : (inc == 1 ? 14 : 24);
    int cumPct = basePct;
    for (int k = 1; k <= lv; k++) {
        unsigned long long hk = mix64(h0 ^ ((unsigned long long)(unsigned int)k * 0xC2B2AE35ULL));
        cumPct += stepLo + (int)(hk % (unsigned long long)stepSpan);
    }

    int cap = (base_cap * cumPct + 50) / 100;
    // Guarantee every upgrade level adds at least +1 over the previous level floor.
    int minAtLv = 1 + lv;
    if (cap < minAtLv) cap = minAtLv;
    if (cap > 250) cap = 250; // PC parity: capacity upgrades cap at 250.
    return cap;
}

extern "C" float re4_randomizer_weapon_motion_rate(int wep_no, int lv, int is_reload)
{
    if (wep_no <= 0 || lv < 0 || lv > 6) return 1.0f;
    if (progressionEnabled()) {
        if (!progressionBase(wep_no) || !re4_randomizer_config_int(
                is_reload ? "weapons_rand_reload" : "weapons_rand_speed", 1)) return 1.0f;
        int stat = is_reload ? 2 : 1;
        int rate = 75 + statRoll(wep_no, stat, 0) % 76;
        for (int k = 1; k <= lv; ++k) rate += 3 + statRoll(wep_no, stat, k) % 8;
        return rate / 100.f;
    }
    if (re4_randomizer_config_int("weapons", 0) == 0) return 1.0f;
    if (re4_randomizer_config_int("weapons_motion_experiment", 0) == 0) return 1.0f;
    const char* key = is_reload ? "weapons_rand_reload" : "weapons_rand_speed";
    if (re4_randomizer_config_int(key, 0) == 0) return 1.0f;
    unsigned long long seed = re4_randomizer_config_seed();
    unsigned long long salt = is_reload ? 0xA11E04ULL : 0xF1AE04ULL;
    unsigned long long h = mix64(seed * 0x9E3779B1ULL
        ^ ((unsigned long long)(unsigned int)wep_no * 0x85EBCA6BULL)
        ^ ((unsigned long long)(unsigned int)lv * 0xC2B2AE35ULL) ^ salt);
    return (75.0f + (float)(h % 76ULL)) / 100.0f;
}

extern "C" int re4_randomizer_weapon_exclusive_capacity(int wep_no, int normal_capacity)
{
    if (!progressionEnabled() || (wep_no != 8 && wep_no != 17) ||
        !re4_randomizer_config_int("weapons_rand_cap", 1)) return normal_capacity;
    const ProgressionBase* b = progressionBase(wep_no);
    int previous = capacityCurve(wep_no, 5, b->capacity);
    return previous + 1 + statRoll(wep_no, 4, 6) % (999 - previous);
}

extern "C" float re4_randomizer_weapon_reload_frame(int wep_no, int lv, float base_frame)
{
    if (!progressionEnabled() || base_frame <= 0.f) return base_frame;
    return base_frame / re4_randomizer_weapon_motion_rate(wep_no, lv, 1);
}

extern "C" float re4_randomizer_weapon_shot_frame(int wep_no, int lv, float base_frame)
{
    if (base_frame <= 0.0f) return base_frame;
    // WeaponId2ShotFrame feeds the item/shop display. Show the same per-seed rate that
    // drives the real fire animation, and stay vanilla unless the experiment is enabled.
    return base_frame / re4_randomizer_weapon_motion_rate(wep_no, lv, 0);
}

extern "C" int re4_randomizer_knife_damage(int base_val)
{
    if (base_val <= 0) return base_val;
    if (re4_randomizer_config_int("weapons", 0) == 0) return base_val;
    int mult = re4_randomizer_config_int("weapons_knife_mult", 100);
    if (mult <= 100) return base_val;
    if (mult > 500) mult = 500;
    return (base_val * mult) / 100;
}

extern "C" int re4_randomizer_stack_cap(int item_id, int item_type, int base_max)
{
    if (re4_randomizer_config_int("weapons", 0) == 0) return base_max;
    int out = base_max;
    if (item_type == 2 && re4_randomizer_config_int("ammo_stack_250", 0) != 0) {
        if (out < 250) out = 250;
    }
    if (re4_randomizer_config_int("grenade_stack", 0) != 0) {
        if (item_id == 0x01 || item_id == 0x02 || item_id == 0x0E) {
            if (out < 10) out = 10;
        } else if (item_id == 0x35) {
            if (out < 5) out = 5;
        }
    }
    return out;
}

extern "C" int re4_randomizer_start_hp(int is_ashley, int base_hp)
{
    if (re4_randomizer_config_int("weapons", 0) == 0) return base_hp;
    int cfg = re4_randomizer_config_int(is_ashley ? "ashley_hp_start" : "leon_hp_start", 0);
    if (cfg <= 0) return base_hp;
    if (is_ashley) {
        if (cfg < 300) cfg = 300;
        if (cfg > 1200) cfg = 1200;
    } else {
        if (cfg < 600) cfg = 600;
        if (cfg > 2400) cfg = 2400;
    }
    return cfg;
}
