"""Annotated IL trace for explicit MethodDef rows. Analysis helper only."""
from pathlib import Path
import hashlib, struct, sys
from dotnet_meta import EXE, Meta

D = EXE.read_bytes()
assert hashlib.sha256(D).hexdigest() == '87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc'
m = Meta(D, 0x98263c)
m.table_offsets()
methods = list(m.methods())
names = {i: n for i, n, *_ in methods}
fields = {i + 1: m.s(struct.unpack_from('<H', D, m.toff[4] + i * m.tsize[4] + 2)[0]) for i in range(m.rows[4])}
members = {i + 1: m.s(struct.unpack_from('<H', D, m.toff[10] + i * m.tsize[10] + 2)[0]) for i in range(m.rows[10])}

def coded(idx, tagbits, tables):
    tag = idx & ((1 << tagbits) - 1)
    row = idx >> tagbits
    t = tables[tag]
    return t, row

def resolve_memberref(i):
    # MemberRef row: Class coded, Name string
    off = m.toff[0x0a] + (i - 1) * m.tsize[0x0a]
    nameidx = struct.unpack_from('<H', D, off + 2)[0]
    name = m.s(nameidx)
    return name

def resolve_methodspec(i):
    # MethodSpec: Method coded (MethodDefOrRef)
    off = m.toff[0x2b] + (i - 1) * m.tsize[0x2b]
    mm = struct.unpack_from('<H', D, off)[0]
    tag = mm & 1
    row = mm >> 1
    if tag == 0:
        return names.get(row, f'MethodDef?{row}')
    return f'MemberRef:{resolve_memberref(row)}'

def tokname(v):
    t = v >> 24
    r = v & 0xffffff
    if t == 6:
        return f'M{r} {names.get(r, "?")}'
    if t == 10:
        return f'MR{r} {resolve_memberref(r)}'
    if t == 43:
        return f'MS{r} {resolve_methodspec(r)}'
    if t == 4:
        return f'F{r} {fields.get(r, "?")}'
    if t == 1:
        return f'TypeRef{r}'
    if t == 2:
        return f'TypeDef{r}'
    return f'tok{t:02x}:{r}'

def decode(rva):
    pos = rva + 0x941200
    if D[pos] & 3 == 2:
        n, head = D[pos] >> 2, 1
    else:
        n, head = struct.unpack_from('<I', D, pos + 4)[0], (D[pos + 1] >> 4) * 4
    b = D[pos + head:pos + head + n]
    i = 0
    result = []
    while i < n:
        start = i
        op = b[i]; i += 1
        if op == 0xfe:
            op = 0xfe00 + b[i]; i += 1
        size = 0
        if op in (0x21, 0x23): size = 8
        elif op == 0x45: size = 4 * (1 + int.from_bytes(b[i:i + 4], 'little'))
        elif op in (*range(0xe, 0x14), 0x1f, *range(0x2b, 0x38), 0xde, 0xfe12, 0xfe19): size = 1
        elif op in range(0xfe09, 0xfe0f): size = 2
        elif op in (0x20, 0x22, 0x27, 0x28, 0x29, *range(0x38, 0x45), *range(0x6f, 0x76), 0x79, *range(0x7b, 0x82), 0x8c, 0x8d, 0x8f, 0xa3, 0xa4, 0xa5, 0xc2, 0xc6, 0xd0, 0xdd, 0xfe06, 0xfe07, 0xfe15, 0xfe16, 0xfe1c): size = 4
        raw = b[i:i + size]; i += size
        v = int.from_bytes(raw, 'little')
        result.append((start, op, v))
    assert i == n
    return result

OPS = {0x28:'call',0x6f:'callvirt',0x73:'newobj',0x2a:'ret',0x2b:'br.s',0x38:'br',0x39:'brfalse',0x3a:'brtrue',
       0x3b:'beq',0x3c:'bge',0x3d:'bgt',0x3e:'ble',0x3f:'blt',0x40:'bne.un',0x2c:'brfalse.s',0x2d:'brtrue.s',
       0x2e:'beq.s',0x2f:'bge.s',0x30:'bgt.s',0x31:'ble.s',0x32:'blt.s',0x33:'bne.un.s',0x2b:'br.s',
       0x02:'ldarg.0',0x03:'ldarg.1',0x04:'ldarg.2',0x05:'ldarg.3',0x06:'ldloc.0',0x07:'ldloc.1',0x08:'ldloc.2',0x09:'ldloc.3',
       0x0a:'stloc.0',0x0b:'stloc.1',0x0c:'stloc.2',0x0d:'stloc.3',0x0e:'ldloc.0',0x0f:'ldloc.1',0x10:'ldloc.2',0x11:'ldloc.3',
       0x12:'ldloca.s',0x13:'stloc.s',0x14:'ldnull',0x15:'ldc.i4.m1',0x16:'ldc.i4.0',0x17:'ldc.i4.1',0x18:'ldc.i4.2',
       0x19:'ldc.i4.3',0x1a:'ldc.i4.4',0x1b:'ldc.i4.5',0x1c:'ldc.i4.6',0x1d:'ldc.i4.7',0x1e:'ldc.i4.8',0x1f:'ldc.i4.s',
       0x20:'ldc.i4',0x21:'ldc.i8',0x25:'dup',0x26:'pop',0x59:'sub',0x58:'add',0x5a:'mul',0x5b:'div',0x5d:'rem',
       0x72:'ldstr',0x74:'castclass',0x75:'isinst',0x79:'unbox',0x7b:'ldfld',0x7c:'ldflda',0x7d:'stfld',0x7e:'ldsfld',
       0x7f:'ldsflda',0x80:'stsfld',0x8c:'box',0x8d:'newarr',0x8e:'ldlen',0x8f:'ldelema',0x90:'ldelem.i1',0x91:'ldelem.u1',
       0x92:'ldelem.i2',0x93:'ldelem.u2',0x94:'ldelem.i4',0x95:'ldelem.u4',0x96:'ldelem.i8',0x97:'ldelem.i',0x98:'ldelem.r4',
       0x9a:'stelem.i4',0x9b:'stelem.i8',0x9c:'stelem.r4',0xa3:'ldelem',0xa4:'stelem',0xa5:'unbox.any',
       0xc2:'refanyval',0xc6:'mkrefany',0xd0:'ldtoken',0xdd:'leave',0xde:'leave.s',0xdf:'stind.i',0xe0:'conv.u',
       0x67:'conv.i',0x68:'conv.i4',0x69:'conv.i8',0x6a:'conv.r4',0x6b:'conv.r8',0x6c:'conv.u4',0x6d:'conv.u8',
       0xd1:'conv.u2',0xd2:'conv.u1',0xd3:'conv.i1',0xd4:'conv.i2',0xd5:'conv.r4.un',0xd6:'conv.r8.un',
       0xfe01:'ceq',0xfe02:'cgt',0xfe03:'cgt.un',0xfe04:'clt',0xfe05:'clt.un',0xfe06:'ldftn',0xfe07:'ldvirtftn',
       0xfe09:'ldarg',0xfe0a:'ldarga',0xfe0b:'starg',0xfe0c:'ldloc',0xfe0d:'ldloca',0xfe0e:'stloc',
       0xfe11:'endfinally',0xfe12:'leave',0xfe15:'initobj',0xfe16:'constrained.',0xfe19:'no.',0xfe1c:'sizeof'}

def fmt_operand(op, v):
    if op in (0x72,):
        return repr(m.us(v & 0xffffff))
    if op in (0x28,0x6f,0x73,0x7b,0x7c,0x7d,0x7e,0x7f,0x80,0x8d,0x74,0x75,0x79,0x8c,0xa5,0xd0,0xfe06,0xfe07,0xfe15,0xfe1c):
        return tokname(v)
    if op in (*range(0x2b,0x45),0xdd,0xde):
        return str(v)
    if op == 0x45:
        return str(v)
    return ''

rows = list(map(int, sys.argv[1:]))
for row in rows:
    name, rva, *_ = methods[row - 1]
    print(f'=== {row} {name} ===')
    body = decode(rva)
    starts = {o for o, _, _ in body}
    for off, op, v in body:
        s = OPS.get(op, f'op{op:02x}')
        extra = ''
        if op in (0x28,0x6f,0x73,0x7b,0x7c,0x7d,0x7e,0x7f,0x80,0x8d,0x74,0x75,0x79,0x8c,0xa5,0xd0,0xfe06,0xfe07,0xfe15,0xfe1c,0x72):
            extra = fmt_operand(op, v)
        elif op in range(0x2b,0x45):
            # branch targets are relative to next instruction; instruction sizes vary
            # recompute next offset
            nxt = body[body.index((off, op, v)) + 1][0] if body.index((off, op, v)) + 1 < len(body) else None
            # use stored encoded offset? we need size; easier: compute from next start
            tgt = None
            if nxt is not None:
                tgt = nxt + int.from_bytes(v.to_bytes(8,'little',signed=False)[:1],'little',signed=True) if op < 0x38 else None
            extra = f'v=0x{v:x}'
        elif op == 0xdd or op == 0xde:
            extra = f'v=0x{v:x}'
        elif op in (0x13,0x12,0x0e,0x0f,0x10,0x11,0x1f,0x20,0x21,0x22,0x23,0xa3,0xa4,0x8d):
            extra = str(v)
        print(f'{off:04x} {s:14s} {extra}')
