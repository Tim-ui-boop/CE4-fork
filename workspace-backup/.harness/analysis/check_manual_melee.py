#!/usr/bin/env python3
"""Behavioral regression for the atomic manual-melee request queue."""
import os
from pathlib import Path
import subprocess

ROOT = Path(".").resolve()
REPO = ROOT / "CE4-fork"
OUT = Path(os.environ["HARNESS_SCRATCH"]) / "manual-melee-native"
OUT.mkdir(parents=True, exist_ok=True)
DRIVER = r'''
#include "re4_runtime.h"
#include <stdio.h>
extern "C" int re4_melee_request(int kind);
extern "C" int re4_melee_take(void);
static int failures = 0;
static void check(bool good, const char* message) {
    if (!good) { fprintf(stderr, "[FAIL] %s\n", message); failures++; }
}
int main() {
    check(re4_melee_take() == 0, "request queue starts empty");
    check(re4_melee_request(0) == 0, "invalid kind 0 accepted");
    check(re4_melee_request(3) == 0, "invalid kind 3 accepted");
    check(re4_melee_take() == 0, "invalid request entered queue");
    check(re4_melee_request(1) == 3, "Strike did not return queued result");
    check(re4_melee_take() == 1, "Strike not consumed exactly once");
    check(re4_melee_take() == 0, "Strike repeated after consumption");
    check(re4_melee_request(2) == 3, "Grapple did not return queued result");
    check(re4_melee_take() == 2, "Grapple not consumed exactly once");
    check(re4_melee_take() == 0, "Grapple repeated after consumption");
    if (!failures) puts("[OK] Atomic melee request queue validates and consumes one tap once");
    return failures ? 1 : 0;
}
'''
(OUT / "driver.cpp").write_text(DRIVER)
exe = OUT / "request_test"
prefix = Path(os.environ.get("PREFIX", ""))
includes = []
for rel in [("include", "c++/v1"), ("include", "aarch64-linux-android"), ("include",)]:
    path = prefix.joinpath(*rel)
    if path.exists(): includes += ["-isystem", str(path)]
libs = ["-L", str(prefix / "lib")] if (prefix / "lib").exists() else []
subprocess.run(["clang++", "-std=c++17", "-Wall", "-Wextra", "-Werror"] + includes + libs + [
    "-I", str(REPO / "port/whole/runtime"),
    str(OUT / "driver.cpp"), str(REPO / "port/whole/runtime/manual_melee_request.cpp"),
    "-o", str(exe),
], check=True)
subprocess.run([str(exe)], check=True)
