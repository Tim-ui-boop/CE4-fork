"""Test: the randomizer-active getter follows valid dealt enemy lists.

    python3 .harness/analysis/check_count_gate.py

RED until enemy_sidecar.cpp exports re4_randomizer_enemy_active().
"""
import os
import pathlib
import shutil
import subprocess
import sys

WS = pathlib.Path(".").resolve()
REPO = WS / "CE4-fork"
SCRATCH = WS / ".harness/scratch/countgate"
DATA = SCRATCH / "data"
sys.path.insert(0, str(REPO / "port/tools"))
import emlist_dump as em  # noqa: E402

MAIN = r"""
#include <stdio.h>
#include <string.h>
extern "C" const char* re4_data_dir(void);
extern "C" int re4_randomizer_enemy_active(void);
extern "C" int re4_enemy_sidecar_read(const char* name, void* dst, int length);
extern "C" void re4_log(const char* fmt, ...);
static char g_dir[1400];
const char* re4_data_dir(void) { return g_dir; }
void re4_log(const char* fmt, ...) { (void) fmt; }
int main(int argc, char** argv) {
    if (argc < 2) return 2;
    strncpy(g_dir, argv[1], sizeof(g_dir) - 1);
    unsigned char dst[0x2000];
    int served = re4_enemy_sidecar_read("etc/emleon01.esl", dst, 0x1FE0);
    printf("%d %d\n", served, re4_randomizer_enemy_active());
    return 0;
}
"""


def compile_test():
    SCRATCH.mkdir(parents=True, exist_ok=True)
    (SCRATCH / "main.cpp").write_text(MAIN)
    prefix = os.environ["PREFIX"]
    common = ["-w", "-I" + prefix + "/include", "-I" + prefix + "/include/aarch64-linux-android",
              "-I" + str(SCRATCH)]
    subprocess.run(["g++"] + common + ["-c", str(SCRATCH / "main.cpp"),
                                       "-o", str(SCRATCH / "main.o")], check=True)
    subprocess.run(["g++"] + common + ["-c",
                                       str(REPO / "port/whole/runtime/enemy_sidecar.cpp"),
                                       "-o", str(SCRATCH / "sidecar.o")], check=True)
    binary = SCRATCH / "gate"
    subprocess.run(["g++", "-L" + prefix + "/lib", str(SCRATCH / "main.o"),
                    str(SCRATCH / "sidecar.o"), "-o", str(binary)], check=True)
    binary.chmod(0o755)
    shell_binary = pathlib.Path(os.environ["HARNESS_SCRATCH"]) / "countgate"
    shutil.copyfile(binary, shell_binary)
    shell_binary.chmod(0o755)
    return shell_binary


def run(binary):
    p = subprocess.run([str(binary), str(DATA.relative_to(WS))], capture_output=True, text=True)
    return p.stdout.strip()


def main():
    try:
        binary = compile_test()
    except subprocess.CalledProcessError as exc:
        out = (exc.stderr or "") + (exc.stdout or "") + str(exc)
        if "re4_randomizer_enemy_active" in out or "undefined reference" in out:
            print("FAIL: re4_randomizer_enemy_active is not exported yet")
        else:
            print("FAIL: compile:", out[-1500:])
        return 1
    folder = DATA / "randomizer/enemies"
    if folder.exists():
        shutil.rmtree(folder)
    (folder / "etc").mkdir(parents=True)
    body = next(em.find_list(WS / "Resident Evil 4 (USA) (Disc 1)/Resident Evil 4 (USA) (Disc 1).iso",
                             "emleon01.esl"))[1]
    (folder / "etc/emleon01.esl").write_bytes(body)
    got = run(binary)
    if got != "0 0":
        print("FAIL: no marker should give '0 0', got", got)
        return 1
    (folder / "active").write_bytes(b"1")
    got = run(binary)
    if got != "1 1":
        print("FAIL: valid dealt list should give '1 1', got", got)
        return 1
    bad = bytearray(body)
    bad[1] = 0xFF  # an id recordsSane refuses
    (folder / "etc/emleon01.esl").write_bytes(bytes(bad))
    got = run(binary)
    if got != "0 0":
        print("FAIL: damaged list should give '0 0', got", got)
        return 1
    (folder / "etc/emleon01.esl").write_bytes(body)
    (folder / "active").unlink()
    got = run(binary)
    if got != "0 0":
        print("FAIL: removed marker should give '0 0', got", got)
        return 1
    print("count gate OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
