"""First-room pilot. From workspace root: python3 -B .harness/analysis/r100_pilot.py
No output files; use only retail positions and item IDs. Not a runtime test.
"""
import sys
from struct import unpack_from
import gc_rooms as g
sys.path.insert(0, str(g.REPO / 'port/tools'))
import emlist_dump as em

_, stock = next(em.find_list(g.DISC, 'emleon00.esl'))
rows = [e for e in em.entries(stock) if e['room'] == 0x100 and e['id']]
active = [e['index'] for e in rows if e['alive']]
assert active == [15, 16, 17, 32, 33] and all(e['id'] == 0x23 for e in rows if e['alive'])
# A visible entry-spawn change: exchange the perches of the two crows with fixed drops.
a,b = 0x10,0x20
pos = lambda slot: slice(slot*32+12, slot*32+18)
probe = bytearray(stock); probe[pos(a)],probe[pos(b)] = stock[pos(b)],stock[pos(a)]
changed = {i for i,(x,y) in enumerate(zip(stock,probe)) if x != y}
assert changed and all(i//32 in (a,b) and 12 <= i%32 < 18 for i in changed)
parsed = list(em.entries(probe)); original = list(em.entries(stock))
assert parsed[a]['pos'] == original[b]['pos'] and parsed[b]['pos'] == original[a]['pos']
print(f'Enemy: {len(rows)} r100 records, {len(active)} enabled crow slots. Swapped only perch coordinates for 10 and 20 (hex).')

disc=g.Disc(g.DISC); body=g.room_body(disc,'r100'); ita=g.chunk(body,'ITA'); trial=bytearray(ita)
held = {r[0x47]:i for i,r in g.ita_records(ita) if r[g.UNIT_ID]==3 and r[g.WAITING]==1}
def item(blob, slot): return unpack_from('>H',blob,16+held[slot]*g.STRIDE+g.ITEM_ID)[0]
assert set(held)=={a,b} and (item(ita,a),item(ita,b))==(0x57,1)
for slot,donor in [(a,b),(b,a)]:
 off=16+held[slot]*g.STRIDE+g.ITEM_ID;trial[off:off+2]=item(ita,donor).to_bytes(2,'big')
assert (item(trial,a),item(trial,b))==(1,0x57)
print('Items (separate trial): slot 10 drops grenade, 20 drops Spinel in decoded data; no owner or count fields edited.')
route=g.events_of_body(body)['doors']; assert len(route)==1 and (route[0]['stage'],route[0]['room'])==(1,1)
ret=[d for d in g.events_of_body(g.room_body(disc,'r101'))['doors'] if (d['stage'],d['room'])==(1,0)];assert len(ret)==1
print('Door control: r100 -> r101 -> r100, verified both retail records. No doors rewritten.')
