"""Break down r100 villager ids in fixed seed 1: driven/kept vs dealt."""
import pathlib, re, sys
WS = pathlib.Path('.').resolve()
sys.path.insert(0, str(WS / '.harness/analysis'))
sys.dont_write_bytecode = True
import run_all_lists as h
java = (h.APP / 'EnemyRooms.java').read_text()
driven_block = re.search(r'static final int\[\]\[\] DRIVEN = \{(.*?)\n  \};', java, re.S).group(1)
driven = {}
for nums, room in re.findall(r'\{([^}]*)\}, // r([0-9a-f]{3})', driven_block):
    driven[int(room, 16)] = {int(x, 16) for x in re.findall(r'0x[0-9a-fA-F]+', nums)}
for seed in (1, 114808):
    for f in (WS / '.harness/regress3/fixed' / str(seed) / 'randomizer/enemies').rglob('*.esl'):
        body = f.read_bytes()
        rows = []
        for no in range(len(body)//32):
            at = no*32
            if body[at+1] == 0x12 and int.from_bytes(body[at+0x18:at+0x1A],'big') == 0x100:
                rows.append((no, 'driven' if no in driven.get(0x100,set()) else 'DEALT'))
        if rows:
            print('seed', seed, f.name, rows)
