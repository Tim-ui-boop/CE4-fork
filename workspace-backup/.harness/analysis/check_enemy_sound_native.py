#!/usr/bin/env python3
"""Native parser and allocation-budget checks for experimental enemy sounds."""
import os
import pathlib
import shutil
import subprocess

P = pathlib.Path
REPO = P("CE4-fork").resolve()
RT = REPO / "port/whole/runtime"
SCRATCH = P(os.environ["HARNESS_SCRATCH"]) / "enemy_sound_native_test"
if SCRATCH.exists():
    shutil.rmtree(SCRATCH)
(SCRATCH / "randomizer/enemies").mkdir(parents=True)

DRIVER = r'''
#include "re4_runtime.h"
#include <stdarg.h>
#include <stdio.h>
#include <string.h>

static char g_dir[512];
extern "C" const char* re4_data_dir(void) { return g_dir; }
static int enemyActive = 1;
extern "C" int re4_randomizer_enemy_active(void) { return enemyActive; }
extern "C" void re4_log(const char* fmt, ...) {
    va_list args;
    va_start(args, fmt);
    vfprintf(stderr, fmt, args);
    va_end(args);
    fputc('\n', stderr);
}
static int failures = 0;
static void check(int condition, const char* message) {
    if (!condition) { fprintf(stderr, "[FAIL] %s\n", message); failures++; }
}
static void write_file(const char* name, const char* text) {
    char path[512];
    snprintf(path, sizeof(path), "%s/randomizer/enemies/%s", g_dir, name);
    FILE* f = fopen(path, "wb");
    if (!f) { failures++; return; }
    fwrite(text, 1, strlen(text), f);
    fclose(f);
}
static void remove_file(const char* name) {
    char path[512];
    snprintf(path, sizeof(path), "%s/randomizer/enemies/%s", g_dir, name);
    remove(path);
}
static void plan(const char* seed, const char* rows) {
    char text[4096];
    snprintf(text, sizeof(text), "version 1\nseed %s\n%s", seed, rows);
    write_file("sound-plan.txt", text);
    write_file("active", seed);
}

int main(int argc, char** argv) {
    (void)argc;
    snprintf(g_dir, sizeof(g_dir), "%s", argv[1]);
    check(re4_randomizer_enemy_sound_decision("em1b", 0, 0x101, 1) == 1,
          "missing plan must preserve global mute");
    check(re4_randomizer_enemy_sound_decision("em1b", 0, 0x101, 0) == 0,
          "missing plan must preserve vanilla sound");
    check(re4_randomizer_enemy_sound_fits(0, 0x101, 0x2c, 0, 0, 0, 0, 100, 100) == 1,
          "missing plan must leave loader unmanaged");

    plan("42",
         "emleon00 r101 0x11 em1b mute\n"
         "emleon00 r101 0x2c em2c allow\n"
         "emleon01 r101 0x11 em1b allow\n"
         "emleon00 r20d 0x2b em2b allow\n"
         "emleon01 r20d 0x2c em2c allow\n"
         "emleon00 r100 0x1d em1d allow\n"
         "emleon00 r100 0x1d em1e allow\n");
    check(re4_randomizer_enemy_sound_decision("em1b", 0, 0x101, 1) == 1,
          "exact introduced mute row ignored");
    check(re4_randomizer_enemy_sound_decision("em1b", 1, 0x101, 1) == 0,
          "same room in another enemy list must not inherit mute");
    check(re4_randomizer_enemy_sound_decision("em2c", 0, 0x101, 1) == 0,
          "exact allowed bank did not enable sound");
    check(re4_randomizer_enemy_sound_decision("em12", 0, 0x101, 1) == 0,
          "unlisted vanilla module must not inherit global mute");
    check(re4_randomizer_enemy_sound_decision("em2c", 0, 0x102, 1) == 0,
          "allow must not leak into another room");
    check(re4_randomizer_enemy_sound_decision("em2c", 8, 0x101, 1) == 1,
          "extra-mode lists must preserve global mute instead of using the story plan");
    enemyActive = 0;
    check(re4_randomizer_enemy_sound_decision("em2c", 0, 0x101, 1) == 1,
          "invalid dealt enemy sidecars must disable the experimental plan");
    enemyActive = 1;

    int exactMram = re4_randomizer_enemy_sound_fits(0, 0x101, 0x2c, 0, 100, 0, 0, 96, 0);
    printf("exact MRAM result=%d\n", exactMram);
    check(exactMram == 1, "exact MRAM fit rejected");
    check(re4_randomizer_enemy_sound_fits(0, 0x101, 0x2c, 100, 100, 0, 0, 101, 0) == 0,
          "aligned MRAM overflow accepted");
    check(re4_randomizer_enemy_sound_fits(0, 0x101, 0x2c, 0, 1000,
          0x6fffc0, 0x700000, 0, 0x40) == 1, "exact ARAM fit rejected");
    check(re4_randomizer_enemy_sound_fits(0, 0x101, 0x2c, 0, 1000,
          0x6fffc0, 0x700000, 0, 0x41) == 0, "aligned ARAM overflow accepted");
    check(re4_randomizer_enemy_sound_fits(0, 0x101, 0x2c, 100, 100,
          0x6fffc0, 0x700000, 101, 0x41) == 0, "combined overflow accepted");
    check(re4_randomizer_enemy_sound_fits(0, 0x100, 0x1d, 0, 0x10000,
          0x1f4100, 0x700000, 0x20, 0x20) == 1, "shared allowed bank rejected");
    check(re4_randomizer_enemy_sound_fits(0, 0x101, 0x11, 0, 0, 0, 0, 100, 100) == 1,
          "muted bank must remain unmanaged because its outer bank is skipped");
    check(re4_randomizer_enemy_sound_fits(1, 0x20d, 0x2c, 100, 100, 0, 0, 101, 0) == 0,
          "same bank in another list must get its own budget decision");
    check(re4_randomizer_enemy_sound_fits(0, 0x20d, 0x2c, 0, 0, 0, 0, 100, 100) == 1,
          "unlisted room/bank must remain unmanaged");

    plan("43", "emleon00 r101 0x11 em1b allow\n");
    check(re4_randomizer_enemy_sound_decision("em1b", 0, 0x101, 1) == 0,
          "same-length seed/plan rewrite was not observed");
    plan("42", "emleon00 r101 0x11 em1b mute\n");
    write_file("active", "99");
    check(re4_randomizer_enemy_sound_decision("em1b", 0, 0x101, 1) == 1,
          "stale active seed must use global mute fallback");
    write_file("active", "not-a-seed");
    write_file("sound-plan.txt", "version 1\nseed not-a-seed\nemleon00 r101 0x11 em1b allow\n");
    check(re4_randomizer_enemy_sound_decision("em1b", 0, 0x101, 1) == 1,
          "nonnumeric seed markers must be rejected");
    plan("42", "emleon00 r101 0x11 em1b allow\nemleon00 r101 0x11 em1b mute\n");
    check(re4_randomizer_enemy_sound_decision("em1b", 0, 0x101, 0) == 0,
          "conflicting duplicate rows must invalidate plan and preserve vanilla global value");
    plan("42", "emleon00 r101 0x11 em1b allow\nemleon00 r101 0x11 em1b allow\n");
    check(re4_randomizer_enemy_sound_decision("em1b", 0, 0x101, 1) == 1,
          "duplicate rows must invalidate plan and restore global mute");
    plan("42", "emleon00 r101 0x11 em1b perhaps\n");
    check(re4_randomizer_enemy_sound_decision("em1b", 0, 0x101, 1) == 1,
          "unknown decision must invalidate plan");

    remove_file("sound-plan.txt");
    check(re4_randomizer_enemy_sound_decision("em1b", 0, 0x101, 1) == 1,
          "deleted plan must return to global mute");
    if (failures == 0) printf("[OK] Native enemy sound plan and budget checks passed\n");
    return failures == 0 ? 0 : 1;
}
'''

(SCRATCH / "driver.cpp").write_text(DRIVER)
exe = SCRATCH / "enemy_sound_native"
prefix = os.environ.get("PREFIX", "")
sr = []
for sub in [("include", "c++/v1"), ("include", "aarch64-linux-android"), ("include",)]:
    p = P(prefix, *sub)
    if p.exists():
        sr += ["-isystem", str(p)]
if P(prefix, "lib").exists():
    sr += ["-L", str(P(prefix, "lib"))]
subprocess.run([
    "clang++", "-std=c++17", "-Wall", "-Wextra", "-Werror",
] + sr + [
    "-I", str(RT), str(SCRATCH / "driver.cpp"), str(RT / "enemy_sound.cpp"),
    "-o", str(exe),
], check=True)
result = subprocess.run([str(exe), str(SCRATCH)])
if result.returncode:
    raise SystemExit(result.returncode)

failures = 0
dvd = (RT / "dvd.cpp").read_text()
if '#include "global.h"' in dvd:
    print("[FAIL] platform runtime/dvd.cpp must not include game-only global.h")
    failures += 1
for needle in ["re4_randomizer_enemy_sound_decision_current"]:
    if needle not in dvd:
        print("[FAIL] runtime/dvd.cpp is missing", needle)
        failures += 1
cmake = (REPO / "port/whole/CMakeLists.txt").read_text()
if "runtime/enemy_sound.cpp" not in cmake:
    print("[FAIL] enemy_sound.cpp is not registered in the whole-port build")
    failures += 1
patch_path = REPO / "port/whole/patches/0289-experimental-enemy-sounds.patch"
if not patch_path.is_file():
    print("[FAIL] reviewed loader patch 0266 is missing")
    failures += 1
else:
    patch = patch_path.read_text()
    for needle in ["extern \"C\" int re4_randomizer_enemy_sound_fits",
                   "extern \"C\" void re4_randomizer_enemy_sound_context",
                   "src/game/stage.cpp", "(*ph)[1].size",
                   "Snd.mram_base_addr_bgm", "Snd.aram_base_addr_bgm", "*ph += 2"]:
        if needle not in patch:
            print("[FAIL] loader patch is missing", needle)
            failures += 1
if not failures:
    print("[OK] Native source and loader patch integration checks passed")
raise SystemExit(1 if failures else 0)
