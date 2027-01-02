#!/usr/bin/env python3
"""Native C++ runtime test for randomizer_config + randomizer_weapons + randomizer_items."""
import os
import pathlib
import subprocess

P = pathlib.Path
REPO = P(".harness", "clones", "CE4-fork").resolve()
rt = P(REPO, "port", "whole", "runtime")
scratch = P(os.environ["HARNESS_SCRATCH"]) / "p1_cpp_test"
scratch.mkdir(parents=True, exist_ok=True)
(scratch / "randomizer").mkdir(exist_ok=True)

driver = r'''
#include "re4_runtime.h"
#include <assert.h>
#include <math.h>
#include <stdio.h>
#include <string.h>

static char g_dir[512];
extern "C" const char* re4_data_dir(void) { return g_dir; }
extern "C" void re4_log(const char*, ...) {}

static void write_cfg(const char* text) {
    char path[512];
    snprintf(path, sizeof(path), "%s/randomizer/config.txt", g_dir);
    FILE* f = fopen(path, "wb");
    assert(f != 0);
    fwrite(text, 1, strlen(text), f);
    fclose(f);
    re4_randomizer_config_reload();
}

int main(int argc, char** argv) {
    (void)argc;
    snprintf(g_dir, sizeof(g_dir), "%s", argv[1]);

    const float hg_base[7] = {1.0f, 1.2f, 1.4f, 1.6f, 1.8f, 2.0f, 2.0f};
    const float red9_base[7] = {1.4f, 1.7f, 2.0f, 2.4f, 2.8f, 3.5f, 5.0f};
    const int hg_cap[6] = {10, 13, 16, 19, 22, 25};

    int saw_diff_power = 0, saw_diff_cap = 0, saw_diff_spd = 0;
    int start_ammo_hits = 0, total_ammo_hits = 0;
    for (int seed = 1; seed <= 100; seed++) {
        char buf[1024];
        snprintf(buf, sizeof(buf),
            "seed=%d\nweapons=1\nweapons_rand_power=1\nweapons_power_inc=%d\n"
            "weapons_rand_cap=1\nweapons_cap_inc=%d\nweapons_rand_speed=1\n"
            "weapons_knife_mult=250\nammo_stack_250=1\ngrenade_stack=1\n"
            "leon_hp_start=1800\nashley_hp_start=900\n"
            "merchant=1\nmerchant_price_min=60\nmerchant_price_max=160\n"
            "merchant_price_weapons=1\nmerchant_price_cases=0\n"
            "items=1\nitems_bonus_start_ammo=1\nitems_peseta_pct=20\nbriefcase_ammo_0=24\n",
            seed, seed % 3, (seed + 1) % 3);
        write_cfg(buf);

        float prev = 0.0f;
        for (int lv = 0; lv < 7; lv++) {
            float p = re4_randomizer_weapon_power(2, lv, hg_base[lv]);
            if (lv == 0) assert(fabsf(p - 1.0f) < 0.001f);
            assert(p >= prev - 0.001f && p <= 99.9f);
            prev = p;
        }
        prev = 0.0f;
        for (int lv = 0; lv < 7; lv++) {
            float p = re4_randomizer_weapon_power(3, lv, red9_base[lv]);
            assert(p >= 0.4f && p >= prev - 0.001f && p <= 99.9f);
            if (fabsf(p - red9_base[lv]) > 0.05f) saw_diff_power++;
            prev = p;
        }
        int prevc = 0;
        for (int lv = 0; lv < 6; lv++) {
            int c = re4_randomizer_weapon_capacity(2, lv, hg_cap[lv]);
            assert(c >= prevc && c >= 1 && c <= 250);
            if (c != hg_cap[lv]) saw_diff_cap++;
            prevc = c;
        }
        assert(re4_randomizer_weapon_capacity(2, 6, 0) == 0);
        assert(re4_randomizer_weapon_capacity(0x11, 6, 0x8000) == 0x8000);

        float sf = re4_randomizer_weapon_shot_frame(2, 0, 14.0f);
        assert(sf >= 4.0f && sf <= 14.0f);
        if (sf < 14.0f) saw_diff_spd++;

        assert(re4_randomizer_knife_damage(200) == 500);
        assert(re4_randomizer_stack_cap(0x04, 2, 50) == 250);
        assert(re4_randomizer_stack_cap(0x01, 3, 1) == 10);
        assert(re4_randomizer_stack_cap(0x35, 3, 1) == 5);
        assert(re4_randomizer_start_hp(0, 1200) == 1800);
        assert(re4_randomizer_start_hp(1, 600) == 900);
        assert(re4_randomizer_merchant_scale(40000, 0x7E, 1) == 40000);

        // Verify bonus start-weapon ammo (0x18 = 24 Shotgun Shells) appears at elevated rate in drops
        unsigned short did = 0, dnum = 0;
        if (re4_randomizer_enemy_drop(0x100, 0x12, 0, seed, &did, &dnum)) {
            if (did == 0x04 || did == 0x18 || did == 0x07 || did == 0x20 || did == 0x00 || did == 0x46) {
                total_ammo_hits++;
                if (did == 0x18) start_ammo_hits++;
            }
        }
    }
    // --- PC item-drop settings: caps only lower, yellow herbs can be disabled -------------
    write_cfg("seed=99\nitems=1\nitems_enemy_drops=1\nitems_enemy_drop_pct=100\n"
              "items_max_ammo_4=3\nitems_max_ammo_32=7\nitems_peseta_max=1000\n"
              "items_yellow_herb=0\nitems_bonus_ammo_chance=0\nitems_peseta_pct=40\n");
    int capped = 0, pesetaCapped = 0, yellowSeen = 0;
    for (int no = 0; no < 400; no++) {
        unsigned short did = 0, dnum = 0;
        if (!re4_randomizer_enemy_drop(0x100, 0x12, 0, no, &did, &dnum)) continue;
        if (did == 0x04) { assert(dnum <= 3); capped++; }
        if (did == 0x20) { assert(dnum <= 7); capped++; }
        if (did == 0x78) { assert(dnum <= 100); pesetaCapped++; }
        if (did == 0x79) { assert(dnum <= 10); pesetaCapped++; }
        if (did == 0x1C) yellowSeen++;
        assert(dnum >= 1);
    }
    assert(capped > 0);
    assert(yellowSeen == 0);
    printf("[OK] Item caps honored (ammo=%d peseta=%d, yellow herbs disabled)\n", capped, pesetaCapped);

    assert(saw_diff_power > 100 && saw_diff_cap > 100 && saw_diff_spd > 50);
    assert(total_ammo_hits > 10 && start_ammo_hits > 3);
    printf("[OK] Native C++ 100-seed test PASSED (diffPower=%d diffCap=%d diffSpd=%d startAmmo=%d/%d)\n",
           saw_diff_power, saw_diff_cap, saw_diff_spd, start_ammo_hits, total_ammo_hits);
    return 0;
}
'''

(scratch / "driver.cpp").write_text(driver)
exe = scratch / "p1_test"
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
    "-I", str(rt),
    str(scratch / "driver.cpp"),
    str(rt / "randomizer_config.cpp"),
    str(rt / "randomizer_weapons.cpp"),
    str(rt / "randomizer_items.cpp"),
    "-lm", "-o", str(exe),
], check=True)
subprocess.run([str(exe), str(scratch)], check=True)
