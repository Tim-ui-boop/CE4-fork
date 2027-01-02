"""Check the exact blob spans on a real room: the whole ITM block vs the sum of all models."""
import struct
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from room_items import archive_table, dvd_mram, u16, u32

REPO = Path(__file__).resolve().parents[1] / "clones" / "CE4-fork"
sys.path.insert(0, str(REPO / "port" / "tools"))
sys.path.insert(0, str(REPO / "tools" / "motion"))
from original_import.gcm import Disc  # noqa: E402
import yz2  # noqa: E402


def spans(b, base, block_end):
    ofs_id, ofs_bin, ofs_tpl = u32(b, base + 4), u32(b, base + 8), u32(b, base + 12)
    count = u32(b, base + ofs_id)
    bins = [base + ofs_bin + u32(b, base + ofs_bin + 4 + i * 4) for i in range(count)]
    tpls = [base + ofs_tpl + u32(b, base + ofs_tpl + 4 + i * 4) for i in range(count)]
    starts = sorted(bins + tpls)

    def end_of(at):
        for st in starts:
            if st > at:
                return st
        return block_end

    total = 0
    for at in bins + tpls:
        total += end_of(at) - at
    return count, total, block_end - base


def main():
    image = sys.argv[1]
    room = sys.argv[2]
    disc = Disc(Path(image))
    entry = next(e for e in disc.files if e["path"].lower() == room.lower())
    data = disc.read(entry["offset"], entry["size"])
    base = 0
    section = dvd_mram(data)
    if section is not None:
        base = section[0]
    out, _p, _c = yz2.decode(data, base)
    num, offsets, tags = archive_table(out, len(out))
    for tag, off in zip(tags, offsets):
        if tag == b"ITM":
            ends = [o for o in offsets if o > off]
            block_end = min(ends) if ends else len(out)
            count, total, block = spans(out, off, block_end)
            print(f"{room}: {count} models, sum of exact spans {total} bytes, ITM block {block} bytes")


if __name__ == "__main__":
    main()
