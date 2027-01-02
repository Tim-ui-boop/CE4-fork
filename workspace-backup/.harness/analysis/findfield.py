#!/usr/bin/env python3
"""Find IL references to a field token (e.g. 0x0400005c) across all Build B methods."""
import struct
import sys

sys.path.insert(0, str(__import__('pathlib').Path(__file__).resolve().parent))
from dotnet_meta import EXE, Meta

data = EXE.read_bytes()
m = Meta(data, 0x98263c)
rows = m.rows
token_bytes = int(sys.argv[1], 16).to_bytes(4, 'little')
scan = int(sys.argv[2], 16) if len(sys.argv) > 2 else None


def decode(rva):
    pos = rva + 0x941200
    if data[pos] & 3 == 2:
        n, head = data[pos] >> 2, 1
    else:
        n, head = struct.unpack_from('<I', data, pos + 4)[0], (data[pos + 1] >> 4) * 4
    b = data[pos + head:pos + head + n]
    i = 0
    out = []
    while i < n:
        start = i
        op = b[i]; i += 1
        if op == 0xfe:
            op = 0xfe00 + b[i]; i += 1
        size = 0
        if op in (0x21, 0x23):
            size = 8
        elif op == 0x45:
            size = 4 * (1 + int.from_bytes(b[i:i + 4], 'little'))
        elif op in (*range(0xe, 0x14), 0x1f, *range(0x2b, 0x38), 0xde, 0xfe12, 0xfe19):
            size = 1
        elif op in range(0xfe09, 0xfe0f):
            size = 2
        elif op in (0x20, 0x22, 0x27, 0x28, 0x29, *range(0x38, 0x45), *range(0x6f, 0x76),
                    0x79, *range(0x7b, 0x82), 0x8c, 0x8d, 0x8f, 0xa3, 0xa4, 0xa5, 0xc2,
                    0xc6, 0xd0, 0xdd, 0xfe06, 0xfe07, 0xfe15, 0xfe16, 0xfe1c):
            size = 4
        raw = b[i:i + size]
        i += size
        out.append((start, op, raw))
    return out


for row, name, rva, *_ in m.methods():
    if not rva:
        continue
    try:
        ins = decode(rva)
    except Exception:
        continue
    for off, op, raw in ins:
        if len(raw) == 4 and raw == token_bytes and op in (0x7b, 0x7d, 0x7e, 0x80, 0x7f, 0x7c):
            context = ''
            if scan is not None and op == 0x7e:
                pass
            print('%d %s @%04x op=%02x' % (row, name, off, op))
