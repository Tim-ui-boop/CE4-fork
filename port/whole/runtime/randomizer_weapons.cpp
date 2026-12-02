/* True Randomizer Phase 1: Weapon Stats, Stack Caps, Knife Damage & Leon/Ashley HP.
 *
 * Mirrors PC Rnd_April_11_B weapon/gameplay options cleanly in C++ without binary hex patching:
 *   - Firepower upgrades (randomFirepowerCheckBox, firepowerIncTrackBar; base Handgun Lv1 = 1.0,
 *     strictly monotonic across levels, capped at 99.9, rounded to 0.1 for exact shop UI display).
 *   - Magazine Capacity upgrades (randomCapacityCheckBox, capacityIncTrackBar; strictly monotonic,
 *     capped at 250; preserves endless-ammo 0x8000 weapons).
 *   - Firing Speed randomization (safe frame clamp [max(4, base*0.60), base] so recoil animations
 *     never exceed their real clip length or freeze).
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

}  // namespace

extern "C" float re4_randomizer_weapon_power(int wep_no, int lv, float base_power)
{
    if (base_power <= 0.0f || lv < 0 || lv > 6) return base_power;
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

extern "C" float re4_randomizer_weapon_shot_frame(int wep_no, int lv, float base_frame)
{
    // Never exceed vanilla base_frame (protects MotionCheckCrossFrame from hanging animations).
    if (base_frame <= 4.0f || wep_no <= 0 || lv < 0 || lv > 4) return base_frame;
    if (re4_randomizer_config_int("weapons", 0) == 0) return base_frame;
    if (re4_randomizer_config_int("weapons_rand_speed", 1) == 0) return base_frame;

    unsigned long long seed = re4_randomizer_config_seed();
    unsigned long long h0 = mix64(seed * 0x9E3779B1ULL ^ ((unsigned long long)(unsigned int)wep_no * 0x85EBCA6BULL) ^ 0x59EE01ULL);
    // Roll a firing-speed multiplier in [62%..100%] of vanilla shot frames (faster fire rate, never slower than anim).
    int pct = 62 + (int)(h0 % 39ULL);
    // Each speed upgrade level shaves a tiny bit more if room remains above 4 frames.
    pct -= lv * 4;
    if (pct < 55) pct = 55;
    float out = floorf(base_frame * ((float)pct / 100.0f) + 0.5f);
    if (out < 4.0f) out = 4.0f;
    if (out > base_frame) out = base_frame;
    return out;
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
