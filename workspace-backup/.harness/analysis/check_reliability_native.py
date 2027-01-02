#!/usr/bin/env python3
"""Regression tests for Weapons OFF and Tactical Vest merchant pricing."""
import os
import pathlib
import subprocess

P = pathlib.Path
REPO = P("CE4-fork").resolve()
RT = REPO / "port" / "whole" / "runtime"
SCRATCH = P(os.environ["HARNESS_SCRATCH"]) / "reliability_native_test"
SCRATCH.mkdir(parents=True, exist_ok=True)
(SCRATCH / "randomizer").mkdir(exist_ok=True)

DRIVER = r'''
#include "re4_runtime.h"
extern "C" float re4_randomizer_weapon_motion_rate(int wep_no, int lv, int is_reload);
#include <math.h>
#include <stdio.h>
#include <string.h>

static char g_dir[512];
extern "C" const char* re4_data_dir(void) { return g_dir; }
extern "C" void re4_log(const char*, ...) {}

static int failures = 0;
static void check(int condition, const char* message) {
    if (!condition) {
        fprintf(stderr, "[FAIL] %s\n", message);
        failures++;
    }
}
static void write_cfg(const char* text) {
    char path[512];
    snprintf(path, sizeof(path), "%s/randomizer/config.txt", g_dir);
    FILE* f = fopen(path, "wb");
    if (!f) { failures++; return; }
    fwrite(text, 1, strlen(text), f);
    fclose(f);
    re4_randomizer_config_reload();
}

int main(int argc, char** argv) {
    (void)argc;
    snprintf(g_dir, sizeof(g_dir), "%s", argv[1]);
    write_cfg(
        "seed=42\n"
        "weapons=0\n"
        "weapons_rand_power=1\nweapons_power_inc=2\n"
        "weapons_rand_cap=1\nweapons_cap_inc=2\nweapons_rand_speed=1\n"
        "weapons_knife_mult=500\nammo_stack_250=1\ngrenade_stack=1\n"
        "leon_hp_start=2400\nashley_hp_start=1200\n");
    check(fabsf(re4_randomizer_weapon_power(0x25, 3, 2.0f) - 2.0f) < 0.001f,
          "Weapons OFF changed firepower");
    check(re4_randomizer_weapon_capacity(0x25, 3, 10) == 10,
          "Weapons OFF changed capacity");
    check(fabsf(re4_randomizer_weapon_shot_frame(0x25, 2, 20.0f) - 20.0f) < 0.001f,
          "Weapons OFF changed firing speed");
    check(re4_randomizer_knife_damage(150) == 150,
          "Weapons OFF changed knife damage");
    check(re4_randomizer_stack_cap(0x04, 2, 50) == 50,
          "Weapons OFF changed ammunition stack cap");
    check(re4_randomizer_stack_cap(0x01, 0, 1) == 1,
          "Weapons OFF changed grenade stack cap");
    check(re4_randomizer_start_hp(0, 1200) == 1200,
          "Weapons OFF changed Leon starting HP");
    check(re4_randomizer_start_hp(1, 600) == 600,
          "Weapons OFF changed Ashley starting HP");

    write_cfg("seed=42\nweapons=1\nweapons_rand_speed=1\nweapons_motion_experiment=0\n");
    check(fabsf(re4_randomizer_weapon_shot_frame(0x25, 2, 20.0f) - 20.0f) < 0.001f,
          "Motion OFF changed the displayed firing speed");
    write_cfg("seed=42\nweapons=1\nweapons_rand_speed=1\nweapons_motion_experiment=1\n");
    float motion = re4_randomizer_weapon_motion_rate(0x25, 2, 0);
    float shown = re4_randomizer_weapon_shot_frame(0x25, 2, 20.0f);
    check(fabsf(motion - 1.0f) > 0.001f, "motion test seed did not roll a changed rate");
    check(fabsf(shown * motion - 20.0f) < 0.001f,
          "Displayed firing speed does not match the actual motion rate");

    write_cfg(
        "seed=42\nmerchant=1\n"
        "merchant_price_min=200\nmerchant_price_max=200\n"
        "merchant_price_cases=0\nmerchant_price_weapons=1\nmerchant_price_items=1\n");
    check(re4_randomizer_merchant_scale(10000, 0x7D, 1) == 10000,
          "Cases OFF did not preserve attaché case price");
    check(re4_randomizer_merchant_scale(10000, 0xFE, 1) == 10000,
          "Cases OFF did not preserve Tactical Vest stock price");
    check(re4_randomizer_merchant_scale(10000, 0x37, 1) == 10000,
          "Cases OFF did not preserve actual Tactical Vest purchase price");
    check(re4_randomizer_merchant_scale(10000, 0x23, 1) != 10000,
          "Weapon price control stopped scaling a normal weapon");

    if (failures == 0) printf("[OK] Weapons OFF and merchant category native checks passed\n");
    return failures == 0 ? 0 : 1;
}
'''

(SCRATCH / "driver.cpp").write_text(DRIVER)
exe = SCRATCH / "reliability_native"
prefix = os.environ.get("PREFIX", "")
sr = []
for sub in [("include", "aarch64-linux-android"), ("include",)]:
    p = P(prefix, *sub)
    if p.exists():
        sr += ["-isystem", str(p)]
if P(prefix, "lib").exists():
    sr += ["-L", str(P(prefix, "lib"))]

subprocess.run([
    "clang++", "-std=c++17", "-Wall", "-Wextra", "-Werror",
] + sr + [
    "-I", str(RT), str(SCRATCH / "driver.cpp"),
    str(RT / "randomizer_config.cpp"), str(RT / "randomizer_weapons.cpp"),
    "-lm", "-o", str(exe),
], check=True)
result = subprocess.run([str(exe), str(SCRATCH)])
patch = (REPO / "port/whole/patches/0285-true-merchant-randomizer.patch").read_text()
if "if (id != 0x40 && id != 0x37 && finalPrice > 0)" in patch:
    print("[FAIL] Merchant purchase hook still excludes actual Tactical Vest ID 0x37")
    raise SystemExit(1)
if "return re4_randomizer_merchant_resale((int) ((f32) price * rate), (int)id, price);" not in patch:
    print("[FAIL] Merchant purchase/resale hook must follow the seeded price exactly once")
    raise SystemExit(1)
raise SystemExit(result.returncode)
