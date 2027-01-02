"""Are the ITM models self-contained? Compare each blob's span with the offsets inside the model.

cModelData stores file offsets relative to the blob (calcModelAddr turns them into pointers: base + field).
If a model's field offset lies BEYOND its span, its data continues past the next blob's start - the model is
not self-contained, and copying just the span (or reordering it) puts its own data behind a foreign model.
"""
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

FIELDS = {"pHead": 0x00, "pClr": 0x0C, "pTex": 0x10, "pWeight": 0x14, "pParts": 0x1C,
          "shapeOfs": 0x2C, "vtxOrig": 0x30, "nrmOrig": 0x34}


def main():
    image, room = sys.argv[1], sys.argv[2]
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
        if tag != b"ITM":
            continue
        ends = [o for o in offsets if o > off]
        block_end = min(ends) if ends else len(out)
        ofs_id, ofs_bin, ofs_tpl = u32(out, off + 4), u32(out, off + 8), u32(out, off + 12)
        count = u32(out, off + ofs_id)
        ids = [u16(out, off + ofs_id + 4 + i * 8) for i in range(count)]
        bins = [off + ofs_bin + u32(out, off + ofs_bin + 4 + i * 4) for i in range(count)]
        tpls = [off + ofs_tpl + u32(out, off + ofs_tpl + 4 + i * 4) for i in range(count)]
        starts = sorted(bins + tpls)

        def end_of(at):
            for st in starts:
                if st > at:
                    return st
            return block_end

        print(f"{room}: {count} models, block {block_end - off} bytes")
        for i in range(count):
            for kind, at in (("bin", bins[i]), ("tpl", tpls[i])):
                span = end_of(at) - at
                if kind == "bin":
                    fields = {n: u32(out, at + f) for n, f in FIELDS.items()}
                    worst = max(fields.values())
                    beyond = worst - span
                    flag = "  DATA PAST THE SPAN" if beyond > 0 else ""
                    print(f"  0x{ids[i]:02x} {kind}: start {at - off:8d} span {span:8d} maxfield {worst:8d}"
                          f"{flag}")
                else:
                    print(f"  0x{ids[i]:02x} {kind}: start {at - off:8d} span {span:8d}")


if __name__ == "__main__":
    main()
