"""Extract the PC randomizer's embedded .NET string constants (read-only).

The exe is NativeAOT-compiled: its PE CLR header is empty and every method body
was compiled to x86-64 machine code, so the C# logic cannot be read back. But the
managed metadata IS still embedded, including the #US heap (all string literals)
and the #Strings heap (all type/method/field names).

This walks the metadata by hand (ECMA-335) and dumps:
  - every method name + its RVA (so we know what exists)
  - every user string literal, in heap order (literals of one table stay adjacent)

    python3 .harness/analysis/pc_strings.py            # summary
    python3 .harness/analysis/pc_strings.py 1756 1778  # a window of literals

Outputs .harness/analysis/pc_user_strings.json (offset, text) pairs.
"""
import json
import pathlib
import re
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from dotnet_meta import EXE, Meta, find_root  # noqa: E402

OUT = pathlib.Path(".harness/analysis/pc_user_strings.json")


def user_strings(m):
    d = m.d
    p, end = m.us_off, m.us_off + m.us_sz
    out = []
    while p < end:
        b0 = d[p]
        if b0 & 0x80 == 0:
            n, hdr = b0, 1
        elif b0 & 0xC0 == 0x80:
            n, hdr = ((b0 & 0x3F) << 8) | d[p + 1], 2
        else:
            n, hdr = ((b0 & 0x1F) << 24) | (d[p + 1] << 16) | (d[p + 2] << 8) | d[p + 3], 4
        if n == 0:
            p += hdr
            continue
        if p + hdr + n > end:
            break
        out.append((p - m.us_off, d[p + hdr:p + hdr + n - 1].decode("utf-16-le", errors="replace")))
        p += hdr + n
    return out


def main():
    data = EXE.read_bytes()
    root = find_root(data)
    if root is None:
        print("no managed metadata found")
        return
    m = Meta(data, root)
    us = user_strings(m)
    OUT.write_text(json.dumps(us, indent=0))
    print("metadata root: %#x" % root)
    print("methods: %d   user strings: %d" % (m.rows.get(6, 0), len(us)))
    print("wrote", OUT)
    if len(sys.argv) >= 3:
        a, b = int(sys.argv[1]), int(sys.argv[2])
        for i in range(a, min(b, len(us))):
            print("%5d %r" % (i, us[i][1]))
    else:
        print("\nenemy-related method names:")
        for row, name, rva, impl, flags in m.methods():
            if re.search(r"Enem|Ganado|Esl|Safe|Exclude", name):
                print("  %-46s rva %#x" % (name, rva))


if __name__ == "__main__":
    main()
