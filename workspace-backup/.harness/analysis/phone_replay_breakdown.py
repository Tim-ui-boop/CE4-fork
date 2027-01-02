"""Break down the phone-replay r100/r103 rows: which are 0x12 and why."""
import pathlib, re, sys
WS = pathlib.Path('.').resolve()
sys.path.insert(0, str(WS / '.harness/analysis'))
sys.dont_write_bytecode = True
import run_all_lists as h
java = (h.APP / 'EnemyRooms.java').read_text()
def block(name):
    return re.search(r'static final int\[\]\[\] '+name+r' = \{(.*?)\n  \};', java, re.S).group(1)
drv, sp, forced = {}, {}, {}
for nm, out in (('DRIVEN',drv),('SPAWN',sp),('FORCED',forced)):
    for nums, room in re.findall(r'\{([^}]*)\}, // r([0-9a-f]{3})', block(nm)):
        out[int(room,16)] = {int(x,16) for x in re.findall(r'0x[0-9a-fA-F]+', nums)}
for room in (0x100, 0x103):
    print('=== room', hex(room), '===')
    f = WS/'.harness/phone-replay/data/randomizer/enemies/etc/emleon00.esl'
    body = f.read_bytes(); src = (h.extract()/'etc/emleon00.esl').read_bytes()
    for no in range(len(body)//32):
        at = no*32
        if int.from_bytes(body[at+0x18:at+0x1A],'big') != room or body[at+1] == 0: continue
        new, old = body[at+1], src[at+1]
        tag = []
        if no in drv.get(room,set()): tag.append('driven')
        if no in sp.get(room,set()): tag.append('spawn')
        if new == 0x12: tag.append('VILLAGER')
        if new != old: tag.append('changed')
        print('row',no,'vanilla',hex(old),'dealt',hex(new),','.join(tag) or '-')
