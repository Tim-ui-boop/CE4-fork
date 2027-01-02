"""Offline check of the r100 'skip sound banks' patch against the retail DRS files.

The launcher writes <data>/randomizer/enemies/r100-no-sound. The core then edits the
0x400 part table of em1d.drs / em36.drs on read: the DRS record of type 4 (the appended
sound bank) becomes the disc tools' empty-sound marker 0xFFFFFFFE, size 0, offset=file size.
Nothing here writes to the disc image; the table is copied in memory.
"""
import struct
import sys
from pathlib import Path

TOOLS = Path("CE4-fork/port/tools")
ROOT_TOOLS = Path("CE4-fork/tools")
sys.path.insert(0, str(TOOLS))
sys.path.insert(0, str(ROOT_TOOLS))
from original_import.gcm import Disc  # noqa: E402
import drs  # noqa: E402

ISO = Path("Resident Evil 4 (USA) (Disc 1)/Resident Evil 4 (USA) (Disc 1).iso")
disc = Disc(ISO)
patched_ok = 0

for name in ("em/em1d.drs", "em/em36.drs"):
    f = next(x for x in disc.files if x["path"].lower() == name)
    table = bytearray(disc.read(f["offset"], 0x400))
    sig, records = drs.read_records(bytes(table))
    kinds = [r[0] for r in records]
    assert 4 in kinds, f"{name}: no sound-bank record (found {[hex(k) for k in kinds]})"

    size = f["size"]
    for at in range(0x20, 0x400 - 32 + 1, 32):
        typ = struct.unpack_from(">I", table, at)[0]
        if typ == 0xFFFFFFFF:
            break
        if typ != 4:
            continue
        struct.pack_into(">I", table, at, 0xFFFFFFFE)
        struct.pack_into(">I", table, at + 4, 0)
        struct.pack_into(">I", table, at + 0x0C, size)
        patched_ok += 1
        break

    sig2, records2 = drs.read_records(bytes(table))
    assert sig2 == sig
    assert 4 not in [r[0] for r in records2], f"{name}: sound bank still present"
    empty = [r for r in records2 if r[0] == 0xFFFFFFFE]
    assert len(empty) == 1, f"{name}: expected one empty-sound marker"
    assert empty[0][1] == 0 and empty[0][3] == size, f"{name}: wrong empty marker fields"
    print(f"{name}: sound bank ({hex(next(r[1] for r in records if r[0] == 4))} bytes) -> empty slot")

assert patched_ok == 2
print("r100 sound-skip rehearsal OK: both DRS tables remain valid and carry no sound bank")
