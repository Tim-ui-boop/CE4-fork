"""Minimal ECMA-335 metadata reader: enough to list methods and find their IL bodies.

The PC randomizer exe is NativeAOT-compiled (its PE CLR header is empty), but the
managed metadata is still embedded. This reads the #~ tables directly so we can
map method names -> RVA -> IL, without any Windows tool.
"""
import struct
import pathlib
import re
import sys

EXE = pathlib.Path("Rnd_April_11_B/RE4_PC_Randomizer/RE4RND_v2.exe")


class Meta:
    def __init__(self, data, root):
        self.d = data
        self.root = root
        vl = struct.unpack_from("<I", data, root + 12)[0]
        p = root + 16 + vl
        self.flags, ns = struct.unpack_from("<HH", data, p)
        p += 4
        self.streams = {}
        for _ in range(ns):
            so, sz = struct.unpack_from("<II", data, p)
            p += 8
            e = data.index(b"\0", p)
            name = data[p:e].decode()
            p = (e + 1 + 3) & ~3
            self.streams[name] = (root + so, sz)
        self.strings_off, self.strings_sz = self.streams["#Strings"]
        self.us_off, self.us_sz = self.streams["#US"]
        self.blob_off, self.blob_sz = self.streams["#Blob"]
        self._parse_tables()

    def s(self, idx):
        o = self.strings_off + idx
        e = self.d.index(b"\0", o)
        return self.d[o:e].decode(errors="replace")

    def us(self, idx):
        """User string at #US offset (compressed length, UTF-16, trailing byte)."""
        p = self.us_off + idx
        b0 = self.d[p]
        if b0 & 0x80 == 0:
            n = b0
            p += 1
        elif b0 & 0xC0 == 0x80:
            n = ((b0 & 0x3F) << 8) | self.d[p + 1]
            p += 2
        else:
            n = ((b0 & 0x1F) << 24) | (self.d[p + 1] << 16) | (self.d[p + 2] << 8) | self.d[p + 3]
            p += 4
        if n == 0:
            return ""
        return self.d[p:p + n - 1].decode("utf-16-le", errors="replace")

    def _parse_tables(self):
        t, tsz = self.streams["#~"]
        d = self.d
        reserved, major, minor, heapsizes, reserved2, valid, sorted_ = struct.unpack_from("<IBBBBQQ", d, t)
        p = t + 24
        self.str_big = bool(heapsizes & 1)
        self.guid_big = bool(heapsizes & 2)
        self.blob_big = bool(heapsizes & 4)
        rows = {}
        for i in range(64):
            if valid >> i & 1:
                rows[i] = struct.unpack_from("<I", d, p)[0]
                p += 4
        self.rows = rows
        self.table_start = p
        self.heapsizes = heapsizes

    def idx(self, big):
        return 4 if big else 2

    def table_offsets(self):
        """Compute the file offset and row size of every present table."""
        # row sizes per ECMA-335 II.22; coded index sizes depend on row counts
        d = self.d
        rows = self.rows
        S = self.idx(self.str_big)
        G = self.idx(self.guid_big)
        B = self.idx(self.blob_big)

        def simple(t):
            return 4 if rows.get(t, 0) >= 65536 else 2

        def coded(tags, bits):
            mx = max(rows.get(t, 0) for t in tags)
            return 4 if mx >= (1 << (16 - bits)) else 2

        TypeDefOrRef = coded([0x02, 0x01, 0x1B], 2)
        HasConstant = coded([0x04, 0x08, 0x17], 2)
        HasCustomAttribute = coded(list(range(0x00, 0x2C)), 5)
        CustomAttributeType = coded([0x06, 0x0A], 3)
        ResolutionScope = coded([0x00, 0x1A, 0x23, 0x01], 2)
        MemberRefParent = coded([0x02, 0x01, 0x1A, 0x06, 0x1B], 3)
        HasFieldMarshal = coded([0x04, 0x08], 1)
        HasDeclSecurity = coded([0x02, 0x06, 0x20], 2)
        MemberForwarded = coded([0x04, 0x06], 1)
        Implementation = coded([0x26, 0x23, 0x27], 2)
        HasSemantics = coded([0x14, 0x17], 1)
        MethodDefOrRef = coded([0x06, 0x0A], 1)
        TypeOrMethodDef = coded([0x02, 0x06], 1)

        sizes = {
            0x00: 2 + S + G * 3,
            0x01: ResolutionScope + S * 2,
            0x02: 4 + S * 2 + TypeDefOrRef + simple(0x04) + simple(0x06),
            0x04: 2 + S + B,
            0x06: 4 + 2 + 2 + simple(0x02) + S + B,
            0x08: 4 + simple(0x02),
            0x09: simple(0x02) + TypeDefOrRef,
            0x0A: MemberRefParent + S + B,
            0x0B: 2 + HasConstant + B,
            0x0C: HasCustomAttribute + CustomAttributeType + B,
            0x0D: HasFieldMarshal + B,
            0x0E: 2 + HasDeclSecurity + B,
            0x0F: 2 + simple(0x02),
            0x10: 4 + simple(0x02),
            0x11: 4,
            0x12: simple(0x02) + TypeDefOrRef,
            0x14: 2 + simple(0x06) + HasSemantics,
            0x15: simple(0x02) + MethodDefOrRef,
            0x16: 2 + simple(0x02) + TypeDefOrRef,
            0x17: 4 + S + B,
            0x18: 2 + simple(0x02),
            0x19: 4,
            0x1A: 4 + S + B,
            0x1B: B,
            0x1C: 2 + MemberForwarded + S + simple(0x1A),
            0x20: 4 + 2 + S + B,
            0x21: 2,
            0x22: 4 + simple(0x02),
            0x23: 4 + S + B,
            0x24: 4 + S,
            0x25: 4 + simple(0x02) + TypeDefOrRef,
            0x26: 4 + S + B,
            0x27: 4 + Implementation + S,
            0x28: 4 + simple(0x02) + TypeDefOrRef,
            0x29: simple(0x02) + simple(0x02),
            0x2A: 4 + 2 + HasSemantics + B,
            0x2B: 4 + TypeOrMethodDef + S,
            0x2C: 4 + 4 + CustomAttributeType + B,
        }
        off = self.table_start
        self.toff = {}
        self.tsize = {}
        for t in sorted(rows):
            self.toff[t] = off
            self.tsize[t] = sizes.get(t, 0)
            off += rows[t] * sizes.get(t, 0)
        return self.toff

    def methods(self):
        """Yield (row, name, rva, implflags, flags) for every MethodDef (0x06)."""
        self.table_offsets()
        t = 0x06
        if t not in self.rows:
            return
        base = self.toff[t]
        sz = self.tsize[t]
        S = self.idx(self.str_big)
        B = self.idx(self.blob_big)
        for i in range(self.rows[t]):
            o = base + i * sz
            rva, impl, flags = struct.unpack_from("<IHH", self.d, o)
            nameidx = struct.unpack_from("<I" if S == 4 else "<H", self.d, o + 8)[0]
            yield i + 1, self.s(nameidx), rva, impl, flags

    def typedefs(self):
        self.table_offsets()
        t = 0x02
        base, sz = self.toff[t], self.tsize[t]
        S = self.idx(self.str_big)
        TDR = 4 if max(self.rows.get(x, 0) for x in (0x02, 0x01, 0x1B)) >= (1 << 14) else 2
        sfield = 4 if self.rows.get(0x04, 0) >= 65536 else 2
        smethod = 4 if self.rows.get(0x06, 0) >= 65536 else 2
        out = []
        for i in range(self.rows[t]):
            o = base + i * sz
            flags = struct.unpack_from("<I", self.d, o)[0]
            ni = struct.unpack_from("<I" if S == 4 else "<H", self.d, o + 4)[0]
            ns = struct.unpack_from("<I" if S == 4 else "<H", self.d, o + 4 + S)[0]
            p = o + 4 + 2 * S + TDR
            fl = struct.unpack_from("<I" if sfield == 4 else "<H", self.d, p)[0]
            ml = struct.unpack_from("<I" if smethod == 4 else "<H", self.d, p + sfield)[0]
            out.append((i + 1, self.s(ns), self.s(ni), fl, ml))
        return out


def find_root(data, needle=b"ShouldExcludeEnemy"):
    for m in re.finditer(b"BSJB", data):
        off = m.start()
        if off + 20 > len(data):
            continue
        vl = struct.unpack_from("<I", data, off + 12)[0]
        if not (0 < vl < 64) or off + 16 + vl + 4 > len(data):
            continue
        if not re.match(rb"^v[0-9]", data[off + 16:off + 16 + vl]):
            continue
        p = off + 16 + vl
        flags, ns = struct.unpack_from("<HH", data, p)
        p += 4
        streams = {}
        ok = True
        for _ in range(ns):
            if p + 8 > len(data):
                ok = False
                break
            so, sz = struct.unpack_from("<II", data, p)
            p += 8
            e = data.find(b"\0", p)
            if e < 0 or e - p > 32:
                ok = False
                break
            streams[data[p:e].decode(errors="replace")] = (off + so, sz)
            p = (e + 1 + 3) & ~3
        if ok and "#Strings" in streams:
            so, sz = streams["#Strings"]
            if needle in data[so:so + sz]:
                return off
    return None


if __name__ == "__main__":
    data = EXE.read_bytes()
    root = find_root(data)
    m = Meta(data, root)
    print("metadata root", hex(root), "tables:", {hex(k): v for k, v in sorted(m.rows.items())})
    ms = list(m.methods())
    print("methods:", len(ms))
    for row, name, rva, impl, flags in ms:
        if re.search(r"Enem|Ganado|Esl|Spawn|Safe|Exclude|Pool", name):
            print("  row %5d rva %8x %s" % (row, rva, name))
