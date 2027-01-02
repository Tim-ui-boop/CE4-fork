import struct, sys

f = open(sys.argv[1], "rb")
f.seek(0x424)
fst_off, fst_size = struct.unpack(">II", f.read(8))
print("fst", hex(fst_off), hex(fst_size))
f.seek(fst_off)
fst = f.read(fst_size)
count = struct.unpack(">I", fst[8:12])[0]
print("entries", count)
names = fst[count * 12:]
def name_at(off):
    end = names.find(b"\0", off)
    return names[off:end].decode("ascii", "replace")
for i in range(count):
    t = fst[i * 12]
    rec = fst[i * 12:(i + 1) * 12]
    noff = int.from_bytes(rec[1:4], "big")
    off, sz = struct.unpack(">II", rec[4:12])
    nm = name_at(noff)
    if "pl14" in nm.lower() or "pl00" in nm.lower() or nm.lower().startswith("pl"):
        print(i, "dir" if t else "file", nm, "off", hex(off), "size", sz, hex(sz))
