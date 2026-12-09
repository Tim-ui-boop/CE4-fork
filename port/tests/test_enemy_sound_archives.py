#!/usr/bin/env python3
"""Exercise the actual DVD sound-header filter with stand-in enemy archives.

Run on a host with clang++ and an executable temporary directory. The engine's
DVD reader and sound-plan parser are real; only the game data directory and
active-enemy flag are supplied by this test.
"""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
RUNTIME = ROOT / "port/whole/runtime"

PREFIX = r'''
#include "re4_runtime.h"
#include <cstdio>
#include <cstring>
#include <string>

using u32 = unsigned int;
static char gDataDir[1024];
static int active = 1;
extern "C" const char* re4_data_dir(void) { return gDataDir; }
extern "C" int re4_randomizer_enemy_active(void) { return active; }
extern "C" void re4_log(const char*, ...) {}
struct FileInfo { u32 length; };

static bool headerIsMuted(const char* module) {
    std::string path = std::string("/files/em/") + module + ".drs";
    const char* files = path.c_str();
    const int offset = 0;
    const int length = 0x400;
    const size_t got = 0x400;
    const long fileSize = 0x12340;
    FileInfo info{0x12340};
    FileInfo* fi = &info;
    unsigned char header[0x400] = {};
    header[0x23] = 4;  // first outer record: appended sound bank
    std::memset(header + 0x40, 0xff, 4);  // next record: EOF
    void* dst = header;
'''

SUFFIX = r'''
    return header[0x20] == 0xff && header[0x21] == 0xff
        && header[0x22] == 0xff && header[0x23] == 0xfe;
}

static int failures = 0;
static void check(bool ok, const char* name, const char* detail) {
    if (!ok) {
        std::fprintf(stderr, "FAIL %s: %s\n", name, detail);
        failures++;
    }
}
static void writeFile(const char* name, const char* text) {
    std::string path = std::string(gDataDir) + "/randomizer/enemies/" + name;
    FILE* f = std::fopen(path.c_str(), "wb");
    if (!f) { std::perror(path.c_str()); failures++; return; }
    std::fwrite(text, 1, std::strlen(text), f);
    std::fclose(f);
}
static void removeFile(const char* name) {
    std::string path = std::string(gDataDir) + "/randomizer/enemies/" + name;
    std::remove(path.c_str());
}
int main(int argc, char** argv) {
    if (argc != 2) return 2;
    std::snprintf(gDataDir, sizeof(gDataDir), "%s", argv[1]);
    re4_randomizer_enemy_sound_context(0, 0x11c);

    const char* aliases[][4] = {
        {"em16", "em46", "em56", "em66"},
        {"em1c", "em4c", "em5c", "em6c"},
        {"em1d", "em4d", "em5d", "em6d"},
        {"em1f", "em4f", "em5f", "em6f"},
        {"em20", "em50", "em60", "em70"},
    };
    removeFile("sound-plan.txt");
    for (const auto& family : aliases) {
        writeFile("no-sound.txt", family[0]);
        for (const char* module : family)
            check(headerIsMuted(module), module, "global mute did not cover archive");
    }
    writeFile("no-sound.txt", "em/em1d\r\n");
    check(headerIsMuted("em5d"), "em5d", "prefixed CRLF mute entry was ignored");
    check(!headerIsMuted("em5c"), "em5c", "unlisted family was muted");
    check(!headerIsMuted("em60"), "em60", "distinct module sharing bank was muted");
    check(!headerIsMuted("em36"), "em36", "unrelated enemy was muted");
    check(!headerIsMuted("em5dx"), "em5dx", "unknown archive was treated as an alias");

    writeFile("active", "42");
    writeFile("sound-plan.txt", "version 1\nseed 42\nemleon00 r11c 0x1d em1d mute\n");
    check(headerIsMuted("em1d") && headerIsMuted("em5d"), "plan mute",
          "Wesker archive did not follow the logical module's mute row");
    writeFile("sound-plan.txt", "version 1\nseed 42\nemleon00 r11c 0x1d em1d allow\n");
    check(!headerIsMuted("em1d") && !headerIsMuted("em5d"), "plan allow",
          "Wesker archive did not follow the logical module's allow row");
    check(!re4_randomizer_enemy_sound_fits(0, 0x11c, 0x1d, 100, 100, 0, 0, 1, 0),
          "live guard", "allowed bank did not get the allocation guard");
    writeFile("active", "43");
    check(headerIsMuted("em5d"), "stale plan", "did not fall back to global mute");
    active = 0;
    check(headerIsMuted("em5d"), "inactive plan", "did not fall back to global mute");
    removeFile("no-sound.txt");
    check(!headerIsMuted("em5d"), "no mute list", "changed the vanilla archive");

    if (failures == 0) std::puts("OK: alternate archives follow global and per-room sound decisions");
    return failures != 0;
}
'''


class EnemySoundArchives(unittest.TestCase):
    def test_real_dvd_filter_applies_logical_module_decisions(self):
        dvd = (RUNTIME / "dvd.cpp").read_text()
        start = dvd.index("    if (files != 0 && offset == 0 && length == 0x400 && got == 0x400) {")
        end = dvd.index("    if (got < (size_t) length) {", start)
        actual_filter = dvd[start:end]
        scratch = os.environ.get("HARNESS_SCRATCH")
        with tempfile.TemporaryDirectory(prefix="ce4-sound-alias-", dir=scratch) as temporary:
            work = Path(temporary)
            (work / "randomizer/enemies").mkdir(parents=True)
            source = work / "test.cpp"
            source.write_text(PREFIX + actual_filter + SUFFIX)
            exe = work / "sound-alias-test"
            compiler_paths = []
            prefix = os.environ.get("PREFIX")
            if prefix:
                for sub in ("include/c++/v1", "include/aarch64-linux-android", "include"):
                    include = Path(prefix) / sub
                    if include.is_dir():
                        compiler_paths.extend(("-isystem", str(include)))
                lib = Path(prefix) / "lib"
                if lib.is_dir():
                    compiler_paths.extend(("-L", str(lib)))
            subprocess.run([
                "clang++", "-std=c++17", "-Wall", "-Wextra", "-Werror",
                *compiler_paths, "-I", str(RUNTIME), str(source),
                str(RUNTIME / "enemy_sound.cpp"), "-o", str(exe),
            ], check=True)
            result = subprocess.run([str(exe), str(work)], text=True, capture_output=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)


if __name__ == "__main__":
    unittest.main()
