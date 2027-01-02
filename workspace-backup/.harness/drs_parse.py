import struct, sys

f = open(sys.argv[1], "rb")
off = int(sys.argv[2], 0)
f.seek(off)
hdr = f.read(0x400)
for at in range(0x20, 0x400, 0x20):
    kind = struct.unpack(">I", hdr[at:at+4])[0]
    print(hex(at), hex(kind), "size", hex(struct.unpack(">I", hdr[at+4:at+8])[0]),
          "ofs", hex(struct.unpack(">I", hdr[at+0xC:at+0x10])[0]))
    if kind == 0xFFFFFFFF:
        break
