#!/usr/bin/env python3
"""Survey every room of both discs: the ITA item slots and the ITM item models.

Decodes each files/St*/rNNN.das with the repository's pure-Python Yz2 decoder and
records, per room, the item areas (id and count) and the item model pack (which
item ids it carries and how many bytes of bin/tpl each one is). The result feeds
the offline shuffle design: what a room can show, and what a merged model pack
would cost.

Usage: survey.py <out.json> <image ...>
"""
import json
import re
import sys
from pathlib import Path

from room_items import (ITA_RECORDS, ITEM_ID, ITEM_NUM, RECORD, archive_table,
                        dvd_mram, itm_pack, u16)

REPO = Path(__file__).resolve().parents[1] / "clones" / "CE4-fork"
sys.path.insert(0, str(REPO / "port" / "tools"))
sys.path.insert(0, str(REPO / "tools" / "motion"))
from original_import.gcm import Disc  # noqa: E402
import yz2  # noqa: E402

ROOM = re.compile(r"^st[1-4]/r[1-4][0-9a-f]{2}\.das$")


def room_of(path):
    return path.rsplit("/", 1)[-1].lower().endswith(".das")


def survey(image):
    disc = Disc(Path(image))
    rooms = []
    for entry in disc.files:
        low = entry["path"].lower()
        if not ROOM.match(low):
            continue
        data = disc.read(entry["offset"], entry["size"])
        base = 0
        section = dvd_mram(data)
        if section is not None:
            base = section[0]
        try:
            out, _packed, _coded = yz2.decode(data, base)
        except Exception as problem:  # noqa: BLE001
            rooms.append({"path": entry["path"], "error": str(problem)})
            continue
        num, offsets, tags = archive_table(out, len(out))
        room = {"path": entry["path"], "decoded": len(out), "subfiles": len(tags),
                "tags": [t.decode("ascii", "replace") for t in tags]}
        for tag, off in zip(tags, offsets):
            if tag == b"ITA":
                count = u16(out, off + 6)
                slots = [[u16(out, off + ITA_RECORDS + i * RECORD + ITEM_ID),
                          u16(out, off + ITA_RECORDS + i * RECORD + ITEM_NUM)] for i in range(count)]
                room["ita"] = {"offset": off, "version": u16(out, off + 4), "count": count, "slots": slots}
            if tag == b"ITM":
                entries = itm_pack(out, off, len(out))
                room["itm"] = {"offset": off, "models": [[i, b, t] for i, b, t in entries]}
        rooms.append(room)
        print(entry["path"], room.get("decoded"), "ita" in room, "itm" in room, flush=True)
    return rooms


def main():
    target = Path(sys.argv[1])
    rooms = []
    for image in sys.argv[2:]:
        rooms.extend(survey(image))
    target.write_text(json.dumps(rooms, indent=1))
    print(f"wrote {target} with {len(rooms)} rooms")


if __name__ == "__main__":
    main()
