"""One room's ITA records: id, count, waiting_type, ctrl_flag, eff_type. Shows what a crate holds."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from room_items import archive_table, dvd_mram, u16

REPO = Path(__file__).resolve().parents[1] / "clones" / "CE4-fork"
sys.path.insert(0, str(REPO / "port" / "tools"))
sys.path.insert(0, str(REPO / "tools" / "motion"))
from original_import.gcm import Disc  # noqa: E402
import yz2  # noqa: E402


def report(image, room):
    disc = Disc(Path(image))
    entry = next(e for e in disc.files if e["path"].lower() == room.lower())
    data = disc.read(entry["offset"], entry["size"])
    base = 0
    section = dvd_mram(data)
    if section is not None:
        base = section[0]
    out, _p, _c = yz2.decode(data, base)
    _num, offsets, tags = archive_table(out, len(out))
    for tag, off in zip(tags, offsets):
        if tag != b"ITA":
            continue
        count = u16(out, off + 6)
        print(f"{room}: {count} item areas")
        for i in range(count):
            at = off + 0x10 + i * 0x9C
            print(f"  {i:2d} id 0x{u16(out, at + 0x78):02x} num {u16(out, at + 0x7C):3d} "
                  f"waiting {out[at + 0x46]:2d} ctrl 0x{out[at + 0x84]:02x} eff {out[at + 0x80]:2d}")


if __name__ == "__main__":
    report(sys.argv[1], sys.argv[2])
