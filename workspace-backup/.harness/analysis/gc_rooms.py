"""Read the real G4BE08 rooms out of the disc image: chunk tags, item records, door records.

Usage:
  python3 .harness/analysis/gc_rooms.py tags r100
  python3 .harness/analysis/gc_rooms.py items r100
  python3 .harness/analysis/gc_rooms.py doors r100
  python3 .harness/analysis/gc_rooms.py survey     (all rooms -> .harness/analysis/gc_survey.json)

Offsets are the decomp's: include/sce_at.h SCE_AT_UNIT (0x5C header, 0x9C records),
SCE_AT_DATA_DOOR (stage 0x6C, room 0x6D, key_id 0x6E, key_flg 0x6F, part 0x74),
SCE_AT_DATA_USE (use_id at 0x5E), and SceAtFileHead (magic, version, count at 6, records at 0x10).
"""
import json
import pathlib
import re
import struct
import sys

REPO = pathlib.Path("CE4-fork")
sys.path.insert(0, str(REPO / "tools/motion"))
sys.path.insert(0, str(REPO / "port/tools/original_import"))
import yz2  # noqa: E402
from gcm import Disc  # noqa: E402

TABLE_SIZE = 0x400
STRIDE = 0x9C
DISC = pathlib.Path("Resident Evil 4 (USA) (Disc 1)/Resident Evil 4 (USA) (Disc 1).iso")
DISC2 = pathlib.Path("Resident Evil 4 (USA) (Disc 2)/Resident Evil 4 (USA) (Disc 2).iso")

UNIT_ID = 0x35      # SCEAT_ID area type: 1 door, 3 item, 8 save, 16 ladder, 17 item use, ...
ITEM_ID = 0x78      # u16
ITEM_NUM = 0x7C     # u16
WAITING = 0x46      # 1 enemy list, 2 etc model
CTRL = 0x84         # bit4 = shoot-down
DOOR_STAGE = 0x6C
DOOR_ROOM = 0x6D
DOOR_KEY = 0x6E
DOOR_FLG = 0x6F
DOOR_PART = 0x74
USE_ID = 0x5E       # u16


def entries(body):
    count, a, b, c = struct.unpack(">4I", body[:16])
    if (a, b, c) != (0, 0, 0) or not 1 <= count <= 0x1000:
        raise ValueError("not a container body: %#x %#x %#x %#x" % (count, a, b, c))
    ofs = struct.unpack(">%dI" % count, body[16:16 + 4 * count])
    tags = [body[16 + 4 * count + 4 * i:16 + 4 * count + 4 * i + 4].decode("ascii", "replace").strip("\0")
            for i in range(count)]
    out = []
    for i in range(count):
        end = ofs[i + 1] if i + 1 < count else len(body)
        out.append((tags[i], body[ofs[i]:end]))
    return out


def room_body(disc, name):
    for f in disc.files:
        if f["path"].lower().endswith("/%s.das" % name.lower()):
            data = disc.read(f["offset"], f["size"])
            break
    else:
        raise ValueError("%s: no room file on this disc" % name)
    if not yz2.is_yz2(data, TABLE_SIZE):
        raise ValueError("%s: not a yz2 room" % name)
    body, packed, used = yz2.decode(data, TABLE_SIZE)
    return body


def chunk(body, tag):
    for name, data in entries(body):
        if name == tag:
            return data
    return None


def ita_records(blob):
    version = struct.unpack(">H", blob[4:6])[0]
    count = struct.unpack(">H", blob[6:8])[0]
    if version != 0x105:
        raise ValueError("ITA version %#x" % version)
    for i in range(count):
        at = 0x10 + i * STRIDE
        rec = blob[at:at + STRIDE]
        if len(rec) < STRIDE:
            break
        yield i, rec


def aev_records(blob):
    version = struct.unpack(">H", blob[4:6])[0]
    count = struct.unpack(">H", blob[6:8])[0]
    if version != 0x104:
        raise ValueError("AEV version %#x" % version)
    for i in range(count):
        at = 0x10 + i * STRIDE
        rec = blob[at:at + STRIDE]
        if len(rec) < STRIDE:
            break
        yield i, rec


def items_of(disc, name):
    return items_of_body(room_body(disc, name))


def items_of_body(body):
    blob = chunk(body, "ITA")
    if blob is None:
        return []
    out = []
    for i, rec in ita_records(blob):
        if rec[UNIT_ID] == 3:
            out.append({"no": rec[0x36], "id": struct.unpack(">H", rec[ITEM_ID:ITEM_ID + 2])[0],
                        "n": struct.unpack(">H", rec[ITEM_NUM:ITEM_NUM + 2])[0],
                        "held": rec[WAITING], "ctrl": rec[CTRL]})
    return out


def events_of(disc, name):
    return events_of_body(room_body(disc, name))


def events_of_body(body):
    blob = chunk(body, "AEV")
    if blob is None:
        return {"doors": [], "uses": [], "kinds": {}, "error": "no AEV chunk"}
    doors, uses, kinds = [], [], {}
    for i, rec in aev_records(blob):
        kind = rec[UNIT_ID]
        kinds[kind] = kinds.get(kind, 0) + 1
        if kind == 1:
            doors.append({"rec": i, "area": rec[0x36], "stage": rec[DOOR_STAGE], "room": rec[DOOR_ROOM],
                          "part": rec[DOOR_PART], "key_id": rec[DOOR_KEY], "key_flg": rec[DOOR_FLG],
                          "fade": rec[0x77]})
        elif kind == 17:
            uses.append({"rec": i, "area": rec[0x36], "item": struct.unpack(">H", rec[USE_ID:USE_ID + 2])[0]})
    return {"doors": doors, "uses": uses, "kinds": kinds}


def show_tags(name):
    disc = Disc(DISC)
    for tag, data in entries(room_body(disc, name)):
        print("%-4s %8d bytes" % (tag, len(data)))


def show_items(name):
    for it in items_of(Disc(DISC), name):
        print("  area %2d  item 0x%04x x%d  held=%d ctrl=0x%02x" %
              (it["no"], it["id"], it["n"], it["held"], it["ctrl"]))


def show_doors(name):
    ev = events_of(Disc(DISC), name)
    print("%s: kinds %s" % (name, ev["kinds"]))
    for d in ev["doors"]:
        print("  rec %2d area %2d DOOR -> r%d%02x part=%d key_id=%d key_flg=%d fade=%d" %
              (d["rec"], d["area"], d["stage"], d["room"], d["part"], d["key_id"], d["key_flg"], d["fade"]))
    for u in ev["uses"]:
        print("  rec %2d area %2d USE  needs item 0x%02x" % (u["rec"], u["area"], u["item"]))


def survey():
    out, rooms = {}, 0
    for path in (DISC, DISC2):
        if not path.exists():
            continue
        disc = Disc(path)
        for f in disc.files:
            m = re.search(r"(?:^|/)(st([1-4])/r[0-9a-f]{3})\.das$", f["path"].lower())
            if not m:
                continue
            name = m.group(1).lower()
            if name in out:
                continue
            room = name.split("/")[1]
            try:
                body = room_body(disc, room)
                items = items_of_body(body)
                event = events_of_body(body)
                del body
            except Exception as exc:  # noqa: BLE001
                out[name] = {"error": str(exc)}
                print("%s: %s" % (name, exc))
                continue
            out[name] = {"disc": int(m.group(2)), "items": items, "event": event}
            rooms += 1
            print("%s: %d items, %d doors, %d uses" % (name, len(items), len(event["doors"]), len(event["uses"])))
    pathlib.Path(".harness/analysis/gc_survey.json").write_text(json.dumps(out, indent=1, sort_keys=True))
    print("rooms read: %d" % rooms)


if __name__ == "__main__":
    what = sys.argv[1] if len(sys.argv) > 1 else "survey"
    arg = sys.argv[2] if len(sys.argv) > 2 else "r100"
    if what == "tags":
        show_tags(arg)
    elif what == "items":
        show_items(arg)
    elif what == "doors":
        show_doors(arg)
    else:
        survey()
