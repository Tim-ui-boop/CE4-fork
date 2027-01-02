#!/usr/bin/env python3
"""Regression checks for complete presets, snapshots, and trustworthy generation UI."""
import pathlib
import subprocess
import sys

ROOT = pathlib.Path(".").resolve()
OUT = ROOT / ".harness/uijavac"
APP = ROOT / "CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp"

HARNESS = r'''
package com.ast.re4decomp;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public final class ReliabilityUiHarness {
  static int failures = 0;

  static void fail(String message) {
    System.out.println("[FAIL] " + message);
    failures++;
  }

  static void scramble(Object actual, Object expected, String path) throws Exception {
    for (Field f : actual.getClass().getDeclaredFields()) {
      if (Modifier.isStatic(f.getModifiers())) continue;
      f.setAccessible(true);
      Class<?> t = f.getType();
      String name = path + "." + f.getName();
      if (t == boolean.class) {
        f.setBoolean(actual, !f.getBoolean(expected));
      } else if (t == int.class) {
        f.setInt(actual, f.getInt(expected) + 17);
      } else if (t == long.class) {
        f.setLong(actual, f.getLong(expected) + 17L);
      } else if (t == String.class) {
        f.set(actual, "custom-" + name);
      } else if (t.isArray()) {
        Object a = f.get(actual);
        Object e = f.get(expected);
        for (int i = 0; i < Array.getLength(a); i++) {
          Array.setInt(a, i, Array.getInt(e, i) + 17);
        }
      } else if (t.getName().startsWith("com.ast.re4decomp.")) {
        scramble(f.get(actual), f.get(expected), name);
      }
    }
  }

  static void compare(Object expected, Object actual, String path) throws Exception {
    if (expected == null || actual == null) {
      if (expected != actual) fail(path + ": null mismatch");
      return;
    }
    Class<?> type = expected.getClass();
    if (type != actual.getClass()) {
      fail(path + ": class mismatch");
      return;
    }
    if (expected instanceof String || expected instanceof Number
        || expected instanceof Boolean || expected instanceof Character || type.isEnum()) {
      if (!expected.equals(actual)) fail(path + ": expected " + expected + ", got " + actual);
      return;
    }
    if (type.isArray()) {
      int n = Array.getLength(expected);
      if (n != Array.getLength(actual)) {
        fail(path + ": array length mismatch");
        return;
      }
      for (int i = 0; i < n; i++) {
        Object e = Array.get(expected, i);
        Object a = Array.get(actual, i);
        if (e == null ? a != null : !e.equals(a)) fail(path + "[" + i + "]: expected " + e + ", got " + a);
      }
      return;
    }
    for (Field f : type.getDeclaredFields()) {
      if (Modifier.isStatic(f.getModifiers())) continue;
      f.setAccessible(true);
      compare(f.get(expected), f.get(actual), path + "." + f.getName());
    }
  }

  public static void main(String[] args) throws Exception {
    EnemyShuffle.PcSettings expected = EnemyShuffle.PcSettings.presetHard();
    EnemyShuffle.PcSettings actual = EnemyShuffle.PcSettings.presetDefault();
    scramble(actual, expected, "pc");
    try {
      Method copy = EnemyShuffle.PcSettings.class.getDeclaredMethod("copyFrom", EnemyShuffle.PcSettings.class);
      copy.setAccessible(true);
      copy.invoke(actual, expected);
    } catch (NoSuchMethodException oldApi) {
      Method copy = RandomizerUi.class.getDeclaredMethod("copyPreset",
          EnemyShuffle.PcSettings.class, EnemyShuffle.PcSettings.class);
      copy.setAccessible(true);
      copy.invoke(null, actual, expected);
    }
    compare(expected, actual, "preset");

    Object snapshot = null;
    try {
      Method snap = EnemyShuffle.PcSettings.class.getDeclaredMethod("snapshot");
      snap.setAccessible(true);
      snapshot = snap.invoke(actual);
      compare(actual, snapshot, "snapshot");
    } catch (NoSuchMethodException missing) {
      fail("PcSettings.snapshot() is missing");
    }
    if (snapshot != null) {
      actual.preset = "mutated-after-snapshot";
      actual.merchant.priceMinPct += 1000;
      actual.items.ammoMax[0] += 1000;
      actual.briefcase.twoWeapons = !actual.briefcase.twoWeapons;
      compare(expected, snapshot, "independent-snapshot");
    }

    if (failures == 0) System.out.println("[OK] Complete preset copying and independent snapshots passed");
    if (failures != 0) System.exit(1);
  }
}
'''


def main():
    compile_ui = subprocess.run([sys.executable, ".harness/analysis/check_ui_java.py"])
    if compile_ui.returncode != 0:
        return compile_ui.returncode
    package = OUT / "com/ast/re4decomp"
    package.mkdir(parents=True, exist_ok=True)
    source = package / "ReliabilityUiHarness.java"
    source.write_text(HARNESS)
    classes = OUT / "classes"
    subprocess.run(["javac", "-nowarn", "-cp", str(classes), "-d", str(classes), str(source)], check=True)
    result = subprocess.run(["java", "-cp", str(classes), "com.ast.re4decomp.ReliabilityUiHarness"])
    failed = result.returncode != 0

    ui = (APP / "RandomizerUi.java").read_text()
    start = ui.find("randNowBtn.setOnClickListener")
    end = ui.find("private static void showSeedLog", start)
    generation = ui[start:end] if start >= 0 and end >= 0 else ""
    checks = {
        "generation re-entry guard": "generationRunning" in generation,
        "immutable settings snapshot": "pc.snapshot()" in generation and "dealSettings" in generation,
        "cloned enemy ratios": "ratios.clone()" in generation,
        "current result shown directly": "r.message" in generation,
        "no automatic stale Seed Log substitution": "seedLogFile" not in generation and "BufferedReader" not in generation,
        "separate Seed Log action": "View Seed Log" in ui and "showSeedLog" in ui,
        "Plaga host-HP label": "Plaga Host HP" in ui,
        "Shield host-HP label": "Shield Host HP" in ui,
    }
    for name, good in checks.items():
        if not good:
            print("[FAIL] " + name)
            failed = True
    if not failed:
        print("[OK] Generation UI and host-HP label checks passed")
        print("ALL RELIABILITY UI CHECKS PASSED")
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
