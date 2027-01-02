#!/usr/bin/env python3
"""Render build_b_reference.py output with branch targets resolved.
Usage: ilview.py <method-number> [start-offset] [end-offset]
Reads from $HARNESS_SCRATCH or runs build_b_reference.py.
"""
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / ".harness/analysis"))


def build_specs():
    from methodspec import SPECS as MSPECS
    return {"spec:" + v: v for v in MSPECS.values()}


SPECS = build_specs()

BRANCH = {
    0x2b: "br.s", 0x2c: "brfalse.s", 0x2d: "brtrue.s", 0x2e: "beq.s", 0x2f: "bge.s",
    0x30: "bgt.s", 0x31: "ble.s", 0x32: "blt.s", 0x33: "bne.un.s", 0x34: "bge.un.s",
    0x35: "bgt.un.s", 0x36: "ble.un.s", 0x37: "blt.un.s",
    0x38: "br", 0x39: "brfalse", 0x3a: "brtrue", 0x3b: "beq", 0x3c: "bge", 0x3d: "bgt",
    0x3e: "ble", 0x3f: "blt", 0x40: "bne.un", 0x41: "bge.un", 0x42: "bgt.un",
    0x43: "ble.un", 0x44: "blt.un",
}
OPS = {
    0x00: "nop", 0x50: "ldind.ref", 0x51: "stind.ref", 0x52: "ldind.i", 0x4a: "ldind.i4", 0x4b: "ldind.u1", 0x4c: "ldind.i2", 0x4d: "ldind.u2", 0x53: "stind.i", 0x54: "stind.i4", 0x55: "stind.i2", 0x56: "stind.i1", 0x57: "stind.i8", 0x47: "ldind.u1", 0x02: "ldarg.0", 0x03: "ldarg.1", 0x04: "ldarg.2", 0x05: "ldarg.3",
    0x06: "ldloc.0", 0x07: "ldloc.1", 0x08: "ldloc.2", 0x09: "ldloc.3",
    0x0a: "stloc.0", 0x0b: "stloc.1", 0x0c: "stloc.2", 0x0d: "stloc.3",
    0x0e: "ldarg.s", 0x10: "starg.s", 0x11: "ldloc.s", 0x12: "ldloca.s", 0x13: "stloc.s",
    0x14: "ldnull", 0x15: "ldc.i4.m1", 0x16: "ldc.i4.0", 0x17: "ldc.i4.1",
    0x18: "ldc.i4.2", 0x19: "ldc.i4.3", 0x1a: "ldc.i4.4", 0x1b: "ldc.i4.5",
    0x1c: "ldc.i4.6", 0x1d: "ldc.i4.7", 0x1e: "ldc.i4.8", 0x1f: "ldc.i4.s",
    0x20: "ldc.i4", 0x25: "dup", 0x26: "pop", 0x28: "call", 0x2a: "ret",
    0x45: "switch", 0x58: "add", 0x59: "sub", 0x5a: "mul", 0x5b: "div", 0x5c: "div.un",
    0x5d: "rem", 0x5e: "rem.un", 0x6f: "callvirt", 0x73: "newobj", 0x74: "castclass",
    0x75: "isinst", 0x79: "unbox", 0x7b: "ldfld", 0x7c: "ldflda", 0x7d: "stfld",
    0x7e: "ldsfld", 0x7f: "ldsflda", 0x80: "stsfld", 0x8c: "box", 0x8d: "newarr",
    0x8f: "ldlen", 0x91: "ldelem.i1", 0x92: "ldelem.u1", 0x94: "ldelem.i4",
    0x9a: "ldelem.ref", 0xa2: "stelem.ref", 0xa3: "ldelem", 0xa4: "stelem",
    0xc2: "refanyval", 0xc6: "mkrefany", 0xd0: "ldtoken", 0xdd: "leave",
    0xde: "leave.s", 0xfe01: "ceq", 0xfe02: "cgt", 0xfe04: "clt", 0xfe06: "ldftn",
    0xfe15: "initobj", 0xfe16: "constrained", 0xfe1c: "sizeof",
}
LINE = re.compile(r"^([0-9a-f]{4}) ([0-9a-f]{4}) ([0-9a-f]{8}) (.*)$")


def main():
    row = sys.argv[1]
    start = int(sys.argv[2], 16) if len(sys.argv) > 2 else 0
    end = int(sys.argv[3], 16) if len(sys.argv) > 3 else 0x100000
    out = subprocess.run(
        ["python3", str(ROOT / ".harness/analysis/build_b_reference.py"), row],
        cwd=ROOT, capture_output=True, text=True, check=True).stdout
    lines = out.splitlines()
    parsed = []
    for line in lines:
        m = LINE.match(line)
        if m:
            op = int(m.group(2), 16)
            v = int(m.group(3), 16)
            text = m.group(4)
            if op in (0x28, 0x6f, 0x73) and v >> 24 == 0x2b:
                from methodspec import SPECS as _MS
                text = _MS.get(v & 0xffffff, "spec?%d" % (v & 0xffffff))
                text = "spec:" + text
            parsed.append((int(m.group(1), 16), op, v, text))
        else:
            parsed.append((None, None, None, line))
    # method boundaries: lines that are not instructions (name headers)
    for i, (off, op, v, text) in enumerate(parsed):
        if off is None:
            print(text)
            continue
        if off < start or off > end:
            continue
        name = OPS.get(op, "%04x" % op)
        note = ""
        if op in BRANCH or op in (0xdd, 0xde):
            nxt = parsed[i + 1][0] if i + 1 < len(parsed) and parsed[i + 1][0] else off + 2
            if op in list(range(0x2b, 0x38)) or op == 0xde:
                delta = v - 256 if v >= 128 else v
            else:
                delta = v if v < 0x80000000 else v - 0x100000000
            note = " -> %04x" % (nxt + delta)
        elif op == 0x45:
            note = " (switch %d)" % v
        if text:
            print("%04x %-10s %-10s %s%s" % (off, name, ("0x%x" % v) if op != 0x28 and op != 0x6f and op != 0x73 and op != 0x7b and op != 0x7d and op != 0x7e and op != 0x80 and op != 0xfe06 else "", text, note))
        else:
            print("%04x %-10s %-10s%s" % (off, name, ("0x%x" % v) if v not in (0,) and name not in ("ldc.i4.0",) and op not in (0x28, 0x6f, 0x73, 0x7b, 0x7d, 0x7e, 0x80, 0xfe06) else "", note))


if __name__ == "__main__":
    main()
