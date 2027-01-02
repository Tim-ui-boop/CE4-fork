"""Show the Java deal report lines for r20a and the actual active module set."""
import pathlib, subprocess, sys, re
WS=pathlib.Path('.').resolve()
sys.path.insert(0,str(WS/'.harness/analysis'))
sys.dont_write_bytecode=True
import run_all_lists as h
java=(h.APP/'EnemyRooms.java').read_text()
forced_block=re.search(r'static final int\[\]\[\] FORCED = \{(.*?)\n  \};',java,re.S).group(1)
forced={}
for line in forced_block.splitlines():
    m=re.search(r'\{(.*?)\}',line)
    if m:
        vals=[int(x,16) for x in re.findall(r'0x[0-9a-fA-F]+',m.group(1))]
        if len(vals)>1: forced[vals[0]]=set(vals[1:])
print('forced r20a:',forced.get(0x20a))
for label in ('orig','fixed'):
    p=WS/'.harness/origcheck'/label/'data/randomizer/enemies/etc/emleon03.esl'
    out=p.read_bytes()
    active=set()
    for no in range(len(out)//32):
        at=no*32
        if int.from_bytes(out[at+0x18:at+0x1A],'big')!=0x20a or out[at+1]==0: continue
        if (out[at]&1) or (out[at+4]>>17)&1 or out[at+3]==0x25: active.add(out[at+1])
    active|=forced.get(0x20a,set())
    print(label,'r20a active modules:',sorted(hex(x) for x in active),len(active))
