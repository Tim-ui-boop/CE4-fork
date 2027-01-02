#!/usr/bin/env python3
"""Resolve Build B MethodSpec tokens (0x2b0000NN) using corrected ECMA-335 row sizes."""
import sys, struct
sys.path.insert(0, str(__import__('pathlib').Path(__file__).resolve().parent))
from dotnet_meta import EXE, Meta

data = EXE.read_bytes()
m = Meta(data, 0x98263c)
S = m.idx(m.str_big); G = m.idx(m.guid_big); B = m.idx(m.blob_big)
rows = m.rows

def simple(t):
    return 4 if rows.get(t, 0) >= 65536 else 2

def coded(tags, bits):
    mx = max(rows.get(t, 0) for t in tags)
    return 4 if mx >= (1 << (16 - bits)) else 2

TypeDefOrRef = coded([0x02, 0x01, 0x1B], 2)
HasConstant = coded([0x04, 0x08, 0x17], 2)
HasCustomAttribute = coded(list(range(0x00, 0x2C)), 5)
CustomAttributeType = coded([0x06, 0x0A], 3)
ResolutionScope = coded([0x00, 0x1A, 0x23, 0x01], 2)
MemberRefParent = coded([0x02, 0x01, 0x1A, 0x06, 0x1B], 3)
HasFieldMarshal = coded([0x04, 0x08], 1)
HasDeclSecurity = coded([0x02, 0x06, 0x20], 2)
MemberForwarded = coded([0x04, 0x06], 1)
Implementation = coded([0x26, 0x23, 0x27], 2)
HasSemantics = coded([0x14, 0x17], 1)
MethodDefOrRef = coded([0x06, 0x0A], 1)
TypeOrMethodDef = coded([0x02, 0x06], 1)
HasCustomDebugInformation = coded(list(range(0x06, 0x2B)), 5)

SIZES = {
    0x00: 2 + S + G * 3,
    0x01: ResolutionScope + S * 2,
    0x02: 4 + S * 2 + TypeDefOrRef + simple(0x04) + simple(0x06),
    0x03: simple(0x04),
    0x04: 2 + S + B,
    0x05: simple(0x06),
    0x06: 4 + 2 + 2 + S + B + simple(0x08),
    0x07: simple(0x08),
    0x08: 2 + 2 + S,
    0x09: simple(0x02) + TypeDefOrRef,
    0x0A: MemberRefParent + S + B,
    0x0B: 2 + HasConstant + B,
    0x0C: HasCustomAttribute + CustomAttributeType + B,
    0x0D: HasFieldMarshal + B,
    0x0E: 2 + HasDeclSecurity + B,
    0x0F: 2 + 4 + simple(0x02),
    0x10: 4 + simple(0x04),
    0x11: B,
    0x12: simple(0x02) + simple(0x14),
    0x13: simple(0x14),
    0x14: 2 + S + TypeDefOrRef,
    0x15: simple(0x02) + simple(0x17),
    0x16: simple(0x17),
    0x17: 2 + S + B,
    0x18: 2 + simple(0x06) + HasSemantics,
    0x19: simple(0x02) + MethodDefOrRef * 2,
    0x1A: S,
    0x1B: B,
    0x1C: 2 + MemberForwarded + S + simple(0x1A),
    0x1D: 4 + simple(0x04),
    0x1E: 4 + 4,
    0x1F: 4,
    0x20: 4 + 2 + 2 + 2 + 2 + 4 + B + S + S,
    0x21: 4,
    0x22: 4 + 4,
    0x23: 2 + 2 + 2 + 2 + 4 + B + S + S + B,
    0x24: 4 + 4,
    0x25: 4 + 4 + 4,
    0x26: 4 + S + B,
    0x27: 4 + Implementation + S,
    0x28: 4 + 4 + S + Implementation,
    0x29: simple(0x02) + simple(0x02),
    0x2A: 2 + 2 + TypeOrMethodDef + S,
    0x2B: MethodDefOrRef + B,
    0x2C: simple(0x2A) + TypeDefOrRef,
    0x2D: 4 + 4 + HasCustomDebugInformation + B,
}
toff = {}
off = m.table_start
for t in sorted(rows):
    toff[t] = off
    off += rows[t] * SIZES.get(t, 0)

method_names = {i: n for i, n, *_ in m.methods()}
b10 = toff[0x0A]; s10 = SIZES[0x0A]

def mref_name(i):
    if not (1 <= i <= rows[0x0A]): return None
    o = b10 + (i - 1) * s10 + MemberRefParent
    return m.s(int.from_bytes(data[o:o + S], 'little'))

def spec_name(row):
    o = toff[0x2B] + (row - 1) * SIZES[0x2B]
    raw = int.from_bytes(data[o:o + MethodDefOrRef], 'little')
    tag = raw & 1; index = raw >> 1
    if tag == 0:
        return method_names.get(index, 'methoddef?%d' % index)
    nm = mref_name(index)
    return nm if nm else 'memberref?%d' % index

SPECS = {r: spec_name(r) for r in range(1, rows[0x2B] + 1)}

if __name__ == '__main__':
    for a in sys.argv[1:]:
        print(a, SPECS.get(int(a, 16)))
