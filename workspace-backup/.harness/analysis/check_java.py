"""Syntax/type check the new Java class against a stub android.util.Log.

  python3 .harness/analysis/check_java.py
"""
import pathlib
import shutil
import subprocess

APP = pathlib.Path("CE4-fork/port/android-decomp/app/src/main/java/com/ast/re4decomp")
STUB = pathlib.Path(".harness/javastub")
LOG = STUB / "android/util/Log.java"
LOG.parent.mkdir(parents=True, exist_ok=True)
LOG.write_text("""package android.util;
public final class Log {
  public static int i(String tag, String msg) { return 0; }
  public static int i(String tag, String msg, Throwable t) { return 0; }
  public static int e(String tag, String msg) { return 0; }
}
""")

out = pathlib.Path(".harness/javaclasses")
if out.exists():
    shutil.rmtree(out)
out.mkdir(parents=True)

files = [APP / "DoorShuffle.java", APP / "DoorParity.java", APP / "ItemShuffle.java", APP / "RoomPins.java", LOG]
proc = subprocess.run(["javac", "-Xlint:all", "-d", str(out)] + [str(f) for f in files],
                      capture_output=True, text=True)
print(proc.stdout.strip() or "(no warnings)")
print(proc.stderr.strip() or "(no errors)")
print("exit", proc.returncode)
