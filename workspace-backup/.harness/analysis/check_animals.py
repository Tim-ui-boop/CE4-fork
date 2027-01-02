"""Check animals/traps across rooms: are their ids now changed from vanilla?"""
import pathlib, sys
WS=pathlib.Path('.').resolve(); sys.path.insert(0,str(WS/'.harness/analysis'))
sys.dont_write_bytecode=True; import run_all_lists as h
data=WS/'.harness/phone-replay/data/randomizer/enemies'
disc=h.extract()
ANIMALS={0x21:'dog',0x23:'crow',0x26:'cow',0x28:'chicken',0x2a:'trap'}
for f in sorted((data).rglob('*.esl')):
    name=f.name
    src=(disc/('etc/'+name)).read_bytes(); out=f.read_bytes()
    changed=0; total=0
    for no in range(min(len(src),len(out))//32):
        at=no*32
        if src[at+1] in ANIMALS and src[at+1]!=0:
            total+=1
            if out[at+1]!=src[at+1]: changed+=1
    if total: print(name,'animals/traps changed',changed,'of',total)
