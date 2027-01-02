#!/usr/bin/env python3
"""Measure a room's item areas and item models straight from a GameCube image.

Uses the repository's own bounded disc reader (port/tools/original_import/gcm.py)
and its pure-Python Yz2 decoder (tools/motion/yz2.py), so no build and no app are
needed. Prints the archive table, the ITA item slots and the ITM model pack.

Usage: room_items.py <image.iso> <path on disc, e.g. St1/r120.das>
"""
import struct
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[1] / "clones" / "CE4-fork"
sys.path.insert(0, str(REPO / "port" / "tools"))
sys.path.insert(0, str(REPO / "tools" / "motion"))
from original_import.gcm import Disc  # noqa: E402
import yz2  # noqa: E402

ITA_RECORDS = 0x10
RECORD = 0x9C
ITEM_ID = 0x78
ITEM_NUM = 0x7C


def u32(b, at):
    return struct.unpack_from(">I", b, at)[0]


def u16(b, at):
    return struct.unpack_from(">H", b, at)[0]


def dvd_mram(data):
    """(offset, size) of the DVD header's MRAM section (type 0), or None.

    A US/EU disc keeps a room .das inside Capcom's DVD container: 32 x 0xcab6be20,
    then a table of 32-byte parts (type, size, ..., offset). The port's own reader
    (app/src/main/cpp/ports/yz2.cpp) walks it the same way; the debug build's files
    have no header and start with the Yz2 text header.
    """
    if data[:4] != bytes.fromhex("cab6be20"):
        return None
    for p in range(32, min(len(data), 1024), 32):
        kind = u32(data, p)
        if kind == 0xFFFFFFFF:
            return None
        if kind == 0:
            return u32(data, p + 12), u32(data, p + 4)
    return None


def archive_table(b, size):
    num = u32(b, 0)
    if not 1 <= num <= 0x1000:
        raise SystemExit(f"not an archive: count {num}")
    offsets = [u32(b, 0x10 + i * 4) for i in range(num)]
    tags = [bytes(b[0x10 + num * 4 + i * 4:0x10 + num * 4 + i * 4 + 3]) for i in range(num)]
    return num, offsets, tags


def itm_pack(b, base, size):
    ofs_id, ofs_bin, ofs_tpl = u32(b, base + 4), u32(b, base + 8), u32(b, base + 12)
    ids = []
    for i in range(u32(b, base + ofs_id)):
        at = base + ofs_id + 4 + i * 8
        ids.append(u16(b, at))
    bins = [u32(b, base + ofs_bin + 4 + i * 4) for i in range(u32(b, base + ofs_bin))]
    tpls = [u32(b, base + ofs_tpl + 4 + i * 4) for i in range(u32(b, base + ofs_tpl))]
    entries = []
    for i, item_id in enumerate(ids):
        bin_start = base + bins[i]
        bin_end = base + (bins[i + 1] if i + 1 < len(bins) else size)
        tpl_start = base + tpls[i]
        tpl_end = base + (tpls[i + 1] if i + 1 < len(tpls) else size)
        entries.append((item_id, max(0, bin_end - bin_start), max(0, tpl_end - tpl_start)))
    return entries


def main():
    image, rel = sys.argv[1], sys.argv[2]
    disc = Disc(Path(image))
    want = rel.lower()
    entry = next((e for e in disc.files if e["path"].lower().endswith(want)), None)
    if entry is None:
        raise SystemExit(f"{rel} is not on this disc")
    data = disc.read(entry["offset"], entry["size"])
    base = 0
    section = dvd_mram(data)
    if section is not None:
        base, declared = section
        print(f"  DVD header: MRAM section at {base}, {declared} bytes")
    try:
        out, packed, coded = yz2.decode(data, base)
    except Exception as problem:  # noqa: BLE001
        print(f"decode failed: {problem}")
        print("  first 64 bytes: " + data[:64].hex())
        for b2 in range(0, min(len(data), 0x400), 0x20):
            if yz2.is_yz2(data, b2):
                print(f"  a yz2 stream starts at {b2}")
                out, packed, coded = yz2.decode(data, b2)
                break
        else:
            raise SystemExit("no yz2 stream in this file")
    print(f"{entry['path']}: {entry['size']} packed -> {len(out)} bytes "
          f"({packed} declared, {coded} coded bytes read)")
    num, offsets, tags = archive_table(out, len(out))
    print(f"  {num} sub-files, rel word {u32(out, 4)}, first entry at {offsets[0] if offsets else 0}, "
          f"pads {u32(out, 8)}/{u32(out, 12)}")
    for tag, off in zip(tags, offsets):
        if tag == b"ITA":
            version, count = u16(out, off + 4), u16(out, off + 6)
            slots = [off + ITA_RECORDS + i * RECORD for i in range(count)]
            ids = [(u16(out, at + ITEM_ID), u16(out, at + ITEM_NUM)) for at in slots]
            used = [(i, n) for (i, n) in ids if i not in (0, 0xFFFF)]
            print(f"  ITA at {off} version 0x{version:04x}: {count} areas, {len(used)} with an item")
            print("    ids: " + ", ".join(f"0x{i:02x}x{n}" for i, n in used))
        if tag == b"ITM":
            ends = [o for o in offsets if o > off]
            block_end = min(ends) if ends else len(out)
            entries = itm_pack(out, off, block_end - off)
            total = sum(b + t for _, b, t in entries)
            print(f"  ITM at {off}..{block_end} ({block_end - off} bytes): {len(entries)} models, {total} bytes of model data")
            print("    " + ", ".join(f"0x{i:02x}:{b}+{t}" for i, b, t in entries))
            for tag2, off2 in zip(tags, offsets):
                if off2 > off and tag2 != b"ITM":
                    print(f"    ITM block ends before {tag2.decode('ascii', 'replace')} at {off2}")


if __name__ == "__main__":
    main()
