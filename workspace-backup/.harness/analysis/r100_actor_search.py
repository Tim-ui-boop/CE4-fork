"""Offline donor search for a visibly different r100 actor. Read-only."""
import sys
sys.path.insert(0, '.harness/analysis')
import gc_rooms as g
sys.path.insert(0, str(g.REPO / 'port/tools'))
import emlist_dump as em

_, stock = next(em.find_list(g.DISC, 'emleon00.esl'))
rows = list(em.entries(stock))
target = 0x27
assert rows[target]['id'] == 0x12 and rows[target]['room'] == 0x100 and rows[target]['alive'] == 0
assert len({i for i, e in enumerate(rows) if e['room'] == 0x100}) == 25
_, other = next(em.find_list(g.DISC, 'emleon02.esl'))
src = 0x56
assert other[src * 32 + 1] == 0x1B and other[src * 32 + 2] == 10 and other[src * 32 + 3] == 53   # csaw, variant "EM1B Evil C"
drow = other[src * 32:src * 32 + 32]
enc = bytearray(stock)
enc[target * 32:target * 32 + 32] = drow[:12] + stock[target * 32 + 12:target * 32 + 18] + drow[18:24] + stock[target * 32 + 24:target * 32 + 32]
enc[target * 32 + 12:target * 32 + 18] = drow[12:18]   # the model must appear where the ambush expects it
enc[target * 32] = 1   # enabled wherever a slot is created, like the csaw's own r201 entry
assert int.from_bytes(enc[target * 32 + 0x18:target * 32 + 0x1A], 'big') == 0x100   # keep r100 ownership
changed = [i % 32 for i in range(target * 32, target * 32 + 32) if enc[i] != stock[i]]
print('changed offsets in row 0x27:', [hex(i) for i in changed])
e = list(em.entries(enc))[target]
print('candidate: id 0x%02x type %d set %d alive %d; own r100 position kept' % (e['id'], e['type'], e['set'], e['alive']))
rows2 = list(em.entries(enc))
print('csaw entries after the change:', [(hex(i), hex(x['room'])) for i, x in enumerate(rows2) if x['id'] == 0x1B])
