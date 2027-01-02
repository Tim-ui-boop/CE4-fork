"""Offline check for the enemy sidecar's four-module guard.

Compiles port/whole/runtime/enemy_sidecar.cpp with stubs (the phone build uses the same source),
then checks that the real disc list and every generated deal pass, and that a synthetic list with
five active enemy kinds in r111 is refused.

    python3 .harness/analysis/check_module_guard.py
"""
import os
import pathlib
import shutil
import subprocess
import sys

WS = pathlib.Path(".").resolve()
REPO = WS / "CE4-fork"
SCRATCH = WS / ".harness/scratch/guardtest"
DATA = SCRATCH / "data"
sys.path.insert(0, str(REPO / "port/tools"))
import emlist_dump as em  # noqa: E402

DISC = WS / "Resident Evil 4 (USA) (Disc 1)/Resident Evil 4 (USA) (Disc 1).iso"
NAME = "etc/emleon01.esl"


def compile_test():
    prefix = os.environ["PREFIX"]
    common = ["-w", "-I" + prefix + "/include", "-I" + prefix + "/include/aarch64-linux-android",
              "-I" + str(SCRATCH)]
    subprocess.run(["gcc"] + common + ["-c", str(SCRATCH / "main.c"),
                                       "-o", str(SCRATCH / "main.o")], check=True)
    subprocess.run(["g++"] + common + ["-c",
                                       str(REPO / "port/whole/runtime/enemy_sidecar.cpp"),
                                       "-o", str(SCRATCH / "sidecar.o")], check=True)
    binary = SCRATCH / "guardtest"
    subprocess.run(["gcc", "-L" + prefix + "/lib", str(SCRATCH / "main.o"),
                    str(SCRATCH / "sidecar.o"), "-o", str(binary)], check=True)
    binary.chmod(0o755)
    # The workspace mount is noexec; run the same binary from the shell's exec-capable scratch.
    shell_binary = pathlib.Path(os.environ["HARNESS_SCRATCH"]) / "guardtest"
    shutil.copyfile(binary, shell_binary)
    shell_binary.chmod(0o755)
    return shell_binary


def served(body):
    folder = DATA / "randomizer/enemies"
    if folder.exists():
        shutil.rmtree(folder)
    (folder / "etc").mkdir(parents=True)
    (folder / NAME).write_bytes(body)
    (folder / "active").write_bytes(b"1")
    p = subprocess.run([str(BINARY), str(DATA.relative_to(WS))], capture_output=True, text=True)
    return p.stdout.strip() == "1"


BINARY = None


def main():
    global BINARY
    BINARY = compile_test()
    body = next(em.find_list(DISC, "emleon01.esl"))[1]
    ok = True
    if not served(body):
        print("FAIL: the real disc list was refused")
        ok = False
    bad = bytearray(body)
    for row, kind in ((160, 0x36), (161, 0x1B), (162, 0x16), (163, 0x12), (164, 0x2A)):
        bad[row * 32 + 1] = kind
    if served(bytes(bad)):
        print("FAIL: a list with five active kinds in r111 was served")
        ok = False
    deals = 0
    for d in sorted((WS / ".harness/alllists").glob("data-*")):
        f = d / "randomizer/enemies" / NAME
        if not f.exists():
            continue
        deals += 1
        if not served(f.read_bytes()):
            print("FAIL: dealt list was refused:", d.name)
            ok = False
    print("checked %d dealt lists, disc list, and synthetic five-kind list" % deals)
    print("RESULT:", "all checks pass" if ok else "FAILED")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
