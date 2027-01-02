"""Syntax/type check EnemyShuffle.java against a stub android.util.Log.

  python3 .harness/analysis/check_enemy_java.py
"""
import pathlib
import shutil
import subprocess
import sys

APP = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp")
STUB = pathlib.Path(".harness/javastub")
LOG = STUB / "android/util/Log.java"
LOG.parent.mkdir(parents=True, exist_ok=True)
LOG.write_text("""package android.util;
public final class Log {
  public static int i(String tag, String msg) { return 0; }
  public static int i(String tag, String msg, Throwable t) { return 0; }
  public static int e(String tag, String msg) { return 0; }
  public static int e(String tag, String msg, Throwable t) { return 0; }
  public static int w(String tag, String msg) { return 0; }
  public static int d(String tag, String msg) { return 0; }
}
""")

out = pathlib.Path(".harness/javaclasses")
if out.exists():
    shutil.rmtree(out)
out.mkdir(parents=True)

files = [APP / "EnemyShuffle.java", APP / "EnemyRooms.java", APP / "EnemySoundPlanner.java", APP / "BriefcaseShuffle.java", APP / "MerchantShuffle.java", APP / "ItemShuffle.java", APP / "DoorCatalog.java", APP / "DoorShuffle.java", APP / "DoorParity.java", APP / "DoorAnchors.java", APP / "DoorProof.java", APP / "DoorState.java", APP / "PcDoorRoute.java", APP / "WeaponStatsShuffle.java", LOG]
proc = subprocess.run(["javac", "-Xlint:all", "-d", str(out)] + [str(f) for f in files],
                      capture_output=True, text=True)
print(proc.stdout.strip() or "(no warnings)")
print(proc.stderr.strip() or "(no errors)")
print("exit", proc.returncode)
sys.exit(proc.returncode)
