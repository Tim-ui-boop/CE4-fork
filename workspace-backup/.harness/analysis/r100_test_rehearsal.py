"""Offline rehearsal of the launcher's fixed r100 test deal. Read-only on the disc image.

Mirrors EnemyShuffle.dealR100Test byte for byte, then checks the same invariants
the Java verifier checks before it activates anything.
"""
import struct

ESL = ".harness/enemydeal/disc/files/etc/emleon00.esl"
src = open(ESL, "rb").read()
out = bytearray(8192)
out[:len(src)] = src

FLAG_BOWGUN = 1 << 15
FLAG_CLUB = 1 << 11
WEAPON_MASK = (1 << 28) | (1 << 17) | (1 << 27) | (1 << 29) | (1 << 30) | (1 << 31) | FLAG_CLUB
TEST_WEAPON_MASK = WEAPON_MASK | FLAG_BOWGUN

def u8(b, at): return b[at]
def u16(b, at): return struct.unpack_from(">H", b, at)[0]
def u32(b, at): return struct.unpack_from(">I", b, at)[0]
def p8(b, at, v): b[at] = v
def p16(b, at, v): struct.pack_into(">H", b, at, v)
def p32(b, at, v): struct.pack_into(">I", b, at, v)

counts = dict(villagers=0, archers=0, clubs=0, plain=0, jjs=0, regs=0, traps=0)
for no in range(256):
    at = no * 32
    if at + 32 > len(src):
        break
    if u16(out, at + 0x18) != 0x0100:
        continue
    ident, flag = u8(out, at + 1), u32(out, at + 4)
    if ident == 0x12:
        if counts["villagers"] % 3 == 0:
            weapon = FLAG_BOWGUN; counts["archers"] += 1
        elif counts["villagers"] % 3 == 1:
            weapon = FLAG_CLUB; counts["clubs"] += 1
        else:
            weapon = 0; counts["plain"] += 1
        p8(out, at + 1, 0x1D)
        p8(out, at + 2, 14 + counts["villagers"] % 8)
        p32(out, at + 4, (flag & ~TEST_WEAPON_MASK) | weapon)
        counts["villagers"] += 1
    elif ident == 0x23 and (u8(out, at) & 1):
        if counts["jjs"] + counts["regs"] < 2:
            p8(out, at + 1, 0x1D); p8(out, at + 2, 2); counts["jjs"] += 1
        else:
            p8(out, at + 1, 0x36); p8(out, at + 2, 0); counts["regs"] += 1
        p32(out, at + 4, flag & ~TEST_WEAPON_MASK)
        p16(out, at + 8, 1000)
    elif ident == 0x2A:
        p8(out, at + 1, 0x1D)
        p8(out, at + 2, 14 + counts["traps"] % 8)
        p32(out, at + 4, flag & ~TEST_WEAPON_MASK)
        counts["traps"] += 1

assert counts == dict(villagers=12, archers=4, clubs=4, plain=4, jjs=2, regs=3, traps=7), counts

kinds = {0x12}
for no in range(256):
    at = no * 32
    if at + 32 > len(src):
        assert u8(out, at + 1) == 0
        continue
    if u16(out, at + 0x18) != 0x0100:
        assert src[at:at + 32] == out[at:at + 32], f"entry {no} outside r100 changed"
        continue
    for k in (0, 3, 0x0B, 0x0A):
        assert src[at + k] == out[at + k], f"entry {no} protected byte {k}"
    assert u16(src, at + 0x18) == u16(out, at + 0x18), f"entry {no} room"
    assert u16(src, at + 0x1A) == u16(out, at + 0x1A), f"entry {no} guard"
    assert src[at + 0x0C:at + 0x18] == out[at + 0x0C:at + 0x18], f"entry {no} moved"
    if u8(src, at + 1) != 0x23:
        assert u16(src, at + 8) == u16(out, at + 8), f"entry {no} health"
    ident = u8(out, at + 1)
    assert ident in (0, 0x12, 0x1D, 0x36, 0x21), (no, ident)
    if ident:
        kinds.add(ident)

assert 0x2A not in kinds and len(kinds) <= 4, kinds
print("r100 test rehearsal OK")
print("  12 villagers -> 4 archers (bowgun), 4 club carriers, 4 plain island soldiers")
print("  5 crows -> 2 JJ (type 2), 3 regenerators; 7 traps -> island soldiers")
print(f"  module kinds in r100: {[hex(k) for k in sorted(kinds)]} (plus dog and hardcoded villager)")
