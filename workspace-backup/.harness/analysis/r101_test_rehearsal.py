"""Offline rehearsal of the fixed r101 test deal, including the enemy sound-bank budget.

Mirrors EnemyShuffle.dealR101Test byte for byte against the retail emleon00.esl,
then checks the same invariants the Java verifier checks, plus the ARAM budget the
phone has to fit: enemy sound banks must stay below the music/stream area at 0x700000.
"""
import struct
import sys
from pathlib import Path

sys.path.insert(0, "CE4-fork/port/tools")
sys.path.insert(0, "CE4-fork/tools")
from original_import.gcm import Disc  # noqa: E402
import drs  # noqa: E402

ESL = ".harness/enemydeal/disc/files/etc/emleon00.esl"
ISO = Path("Resident Evil 4 (USA) (Disc 1)/Resident Evil 4 (USA) (Disc 1).iso")
FLAG_BOWGUN = 1 << 15
WEAPON_MASK = (1 << 28) | (1 << 17) | (1 << 27) | (1 << 29) | (1 << 30) | (1 << 31) | (1 << 11) | FLAG_BOWGUN

src = open(ESL, "rb").read()
out = bytearray(8192)
out[:len(src)] = src

def u8(b, at): return b[at]
def u16(b, at): return struct.unpack_from(">H", b, at)[0]
def u32(b, at): return struct.unpack_from(">I", b, at)[0]
def p8(b, at, v): b[at] = v
def p16(b, at, v): struct.pack_into(">H", b, at, v)
def p32(b, at, v): struct.pack_into(">I", b, at, v)

counts = dict(n=0, zealots=0, garradors=0, verdugos=0)
for no in range(256):
    at = no * 32
    if at + 32 > len(src):
        break
    if u16(out, at + 0x18) != 0x0101:
        continue
    ident = u8(out, at + 1)
    if ident not in (0x15, 0x26, 0x28):
        continue
    flag = u32(out, at + 4)
    n = counts["n"]
    if n in (11, 37):
        # both dormant rows, so the bell's initial Ganado count stays intact
        p8(out, at + 1, 0x2C); p8(out, at + 2, 0); counts["verdugos"] += 1
    elif n in (3, 12, 19, 27, 35, 43):
        p8(out, at + 1, 0x1B); p8(out, at + 2, 10); counts["garradors"] += 1
    else:
        p8(out, at + 1, 0x1B); p8(out, at + 2, 7 + (n & 1)); counts["zealots"] += 1
    p32(out, at + 4, flag & ~WEAPON_MASK)
    p16(out, at + 8, 1200)
    p8(out, at + 3, 0)  # em1b has no r101 event motions
    counts["n"] += 1

assert counts == dict(n=46, zealots=38, garradors=6, verdugos=2), counts

kinds = {0x15, 0x26}  # the room loads these two modules itself for its events
for no in range(256):
    at = no * 32
    if at + 32 > len(src):
        assert u8(out, at + 1) == 0
        continue
    if u16(out, at + 0x18) != 0x0101:
        assert src[at:at + 32] == out[at:at + 32], f"entry {no} outside r101 changed"
        continue
    for k in (0, 0x0B, 0x0A):
        assert src[at + k] == out[at + k], f"entry {no} protected byte {k}"
    assert u8(out, at + 3) == 0, f"entry {no} kept an r101-only set"
    assert u16(src, at + 0x18) == u16(out, at + 0x18), f"entry {no} room"
    assert u16(src, at + 0x1A) == u16(out, at + 0x1A), f"entry {no} guard"
    assert src[at + 0x0C:at + 0x18] == out[at + 0x0C:at + 0x18], f"entry {no} moved"
    ident = u8(out, at + 1)
    assert ident in (0, 0x1B, 0x2C, 0x15, 0x26), (no, ident)
    if ident:
        kinds.add(ident)
assert len(kinds) <= 4, kinds

# Sound banks, read from the real DRS part tables. The game starts enemy ARAM at 0x1F4100
# and the music/stream area is fixed at 0x700000 (src/game/snd.cpp).
disc = Disc(ISO)
banks = {}
for f in disc.files:
    p = f["path"].lower()
    if not (p.startswith("em/") and p.endswith(".drs")):
        continue
    mod = p[3:-4]
    if mod not in ("em15", "em26", "em1b", "em2c"):
        continue
    _, recs = drs.read_records(disc.read(f["offset"], 0x400))
    bank = [r[1] for r in recs if r[0] == 4]
    banks[mod] = bank[0] if bank else 0

assert set(banks) == {"em15", "em26", "em1b", "em2c"}, banks
total = sum(banks.values())
budget = 0x700000 - 0x1F4100
print("r101 test rehearsal OK")
print(f"  {counts['zealots']} zealots, {counts['garradors']} Garradors (0x1B type 10), "
      f"{counts['verdugos']} Verdugos (0x2C)")
print(f"  module kinds: {[hex(k) for k in sorted(kinds)]}")
print("  sound banks: " + ", ".join(f"{k}={v:#x}" for k, v in sorted(banks.items())))
print(f"  ARAM sound budget {total:#x} of {budget:#x}, headroom {budget - total:#x}")
assert total <= budget, f"sound banks exceed the music area by {total - budget:#x}"
