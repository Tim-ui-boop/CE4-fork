"""List r20a rows in seed 42 with their active/dormant status for original vs fixed code."""
import pathlib, re, sys
WS = pathlib.Path('.').resolve()
sys.path.insert(0, str(WS / '.harness/analysis'))
sys.dont_write_bytecode = True
import run_all_lists as h
java = (h.APP / 'EnemyRooms.java').read_text()
spawn = set(int(x, 16) for x in re.findall(r'0x[0-9a-fA-F]+',
    re.search(r'static final int\[\]\[\] SPAWN = \{(.*?)\n  \};', java, re.S).group(1)))
for label in ('orig', 'fixed'):
    p = WS / '.harness/origcheck' / label / 'data/randomizer/enemies/etc/emleon03.esl'
    if not p.exists(): continue
    out = p.read_bytes()
    print('---', label, '---')
    for no in range(len(out)//32):
        at = no*32
        if int.from_bytes(out[at+0x18:at+0x1A],'big') != 0x20a or out[at+1] == 0: continue
        active = (out[at] & 1) != 0 or no in spawn
        if label == 'fixed' or out[at+1] in (0x13, 0x2d, 0x2b):
            print('row', no, 'id', hex(out[at+1]), 'active' if active else 'DORMANT',
                  'be', out[at], 'set', hex(out[at+3]))
