"""From workspace root: python3 .harness/analysis/build_b_reference.py
Read Build B only. Generate reference Markdown, not a copy of the game or executable.
"""
from pathlib import Path
import hashlib, struct, re, collections, sys
from dotnet_meta import EXE, Meta

D = EXE.read_bytes()
assert hashlib.sha256(D).hexdigest() == '87a938468ea701c0c4c30cbccc4f57c1429fdd01c40ff2c11204c08d2d4f64dc'
m = Meta(D, 0x98263c)
methods = list(m.methods()); types = m.typedefs()
base = EXE.parent
out = Path('CE4-fork/port/docs')
fields = {i+1:m.s(struct.unpack_from('<H',D,m.toff[4]+i*m.tsize[4]+2)[0]) for i in range(m.rows[4])}
members = {i+1:m.s(struct.unpack_from('<H',D,m.toff[10]+i*m.tsize[10]+2)[0]) for i in range(m.rows[10])}
names = {i:n for i,n,*_ in methods}
def decode(rva):
    pos = rva + 0x941200
    if D[pos]&3 == 2: n,head = D[pos]>>2,1
    else:
        assert D[pos]&3 == 3
        n,head = struct.unpack_from('<I',D,pos+4)[0],(D[pos+1]>>4)*4
    b=D[pos+head:pos+head+n]; i=0; result=[]; targets=[]
    while i<n:
        start=i; op=b[i];i+=1
        if op==0xfe:op=0xfe00+b[i];i+=1
        size=0
        if op in (0x21,0x23):size=8
        elif op==0x45:size=4*(1+int.from_bytes(b[i:i+4],'little'))
        elif op in (*range(0xe,0x14),0x1f,*range(0x2b,0x38),0xde,0xfe12,0xfe19):size=1
        elif op in range(0xfe09,0xfe0f):size=2
        elif op in (0x20,0x22,0x27,0x28,0x29,*range(0x38,0x45),*range(0x6f,0x76),0x79,*range(0x7b,0x82),0x8c,0x8d,0x8f,0xa3,0xa4,0xa5,0xc2,0xc6,0xd0,0xdd,0xfe06,0xfe07,0xfe15,0xfe16,0xfe1c):size=4
        raw=b[i:i+size];i+=size;assert len(raw)==size
        v=int.from_bytes(raw,'little');result.append((start,op,v))
        if op in (*range(0x2b,0x45),0xdd,0xde):targets.append(i+int.from_bytes(raw,'little',signed=True))
        if op==0x45:targets.extend(i+x[0] for x in struct.iter_unpack('<i',raw[4:]))
    assert i==n and set(targets)<=set(x[0] for x in result), (rva,set(targets)-set(x[0] for x in result))
    return result

bodies={row:decode(r) for row,name,r,_,_ in methods if r};print('Decoded',len(bodies),'method bodies;',sum(map(len,bodies.values())),'instructions')
if len(sys.argv)>1:
    for row in map(int,sys.argv[1:]):
        print(names[row]);
        for off,op,v in bodies[row]:
            k=v&0xffffff; note=''
            if op in range(0x7b,0x81):note=fields.get(k,'')
            elif op in (0x28,0x6f,0x73):note=({6:names,10:members}.get(v>>24,{})).get(k,'')
            elif op==0x72:note=m.us(k)
            print(f'{off:04x} {op:04x} {v:08x} {note}')
    sys.exit()
profiles=[dict(v.split('=',1) for v in (base/'Profiles/PC'/p).read_text().splitlines() if '=' in v) for p in ('Default','Normal','Hard')];assert all(q.keys()==profiles[0].keys() for q in profiles)
loc=(base/'Localization/en_US.txt').read_text();tips=dict(re.findall(r'^([\w]+)\.ToolTip\s*=\s*"(.*?)"\s*$',loc,re.M));refs=collections.defaultdict(lambda:collections.defaultdict(list));calls=collections.defaultdict(list)
for row,body in bodies.items():
    for off,op,v in body:
        if op in range(0x7b,0x81) and v>>24==4:refs[fields[v&0xffffff]][row].append(off)
        if op in (0x28,0x6f,0x73,0xfe06,0xfe07) and v>>24==6:calls[row].append((off,v&0xffffff))
lines=['# Build B: control-to-code atlas','','Verified against the fingerprint in the [port map](pc-build-b-port-map.md). Each heading is a serialized PC setting. Sites below are direct IL field accesses (reads, addresses **or writes**), not inferred behavior. Coordinates are MethodDef row and hexadecimal IL offset. Reflection, indirect references through aliases, generated helpers and calls through other methods need separate tracing. An empty match is not proof a setting is unused. UI descriptions are the shipped English tooltip, not code evidence. For compactness `.InitializeComponent` offsets are counted separately.','','Profiles below are Default / Normal / Hard, in that order.']
for k in profiles[0]:
    sites=refs[k];lines+=['',f'### `{k}`','', 'Saved: '+' / '.join('`'+q[k]+'`' for q in profiles)+'.'];
    if k in tips:lines+=['','PC tooltip: '+tips[k].replace('\\n',' ').strip()];
    lines+=['','Direct sites: '+('; '.join(f'`{row} {names[row]}` '+(', '.join(f'`{x:x}`' for x in offsets) if row!=470 else f'({len(offsets)} UI references)') for row,offsets in sites.items()) or 'no exact same-name field reference')+'.']
(out/'pc-build-b-control-sites.md').write_text('\n'.join(lines)+'\n')
lines=['# Build B: direct application call sites','','One entry per method body with an explicit call, construction or function pointer to another MethodDef in the embedded app. Format: caller row/name → hex IL offset: target row/name. Order is instruction layout, **not** an execution trace. Excludes framework calls, generic MethodSpec indirection, implicit dispatch and reflection. Repeated sites are intentional. See [control sites](pc-build-b-control-sites.md) for exact setting references.']
for row,edges in calls.items():lines+=['',f'### {row} `{names[row]}`','',', '.join(f'`{off:x}: {t} {names[t]}`' for off,t in edges)]
(out/'pc-build-b-call-sites.md').write_text('\n'.join(lines)+'\n');print('controls',len(profiles[0]),'with direct same-name sites',sum(bool(refs[k]) for k in profiles[0]),'direct app sites',sum(map(len,calls.values())))
