"""Read-only r100 seed rehearsal. Compares retail records, not an Android playtest."""
import sys, random, json
import gc_rooms as g
sys.path.insert(0, str(g.REPO/'port/tools'))
import emlist_dump as em
seed=int(sys.argv[1]) if len(sys.argv)>1 else 100
_,stock=next(em.find_list(g.DISC,'emleon00.esl'))
_,donor=next(em.find_list(g.DISC,'emleon02.esl'))
rows=list(em.entries(stock));drow=donor[0x56*32:0x56*32+32]
assert drow[1]==0x1B and drow[2]==10 and drow[3]==53
data=bytearray(stock); crow=0x11
pos=stock[crow*32+12:crow*32+18];room=stock[crow*32+0x18:crow*32+0x1a]
data[crow*32:crow*32+32]=drow;data[crow*32+12:crow*32+18]=pos;data[crow*32+0x18:crow*32+0x1a]=room;data[crow*32]=1
amb=0x27;data[amb*32+1]=0x10;data[amb*32+7]=(data[amb*32+7]|8)&0xFF
print('enemy: crow 0x11 becomes chainsaw actor 0x1B/10/53; ambush 0x27 stays Ganado 0x10 with Weapon ChainSaw')
room=g.room_body(g.Disc(g.DISC),'r100'); ita=g.chunk(room,'ITA'); hits=[(i,r) for i,r in g.ita_records(ita) if r[g.UNIT_ID]==3 and r[g.WAITING]==1]; assert len(hits)==2
new=bytearray(ita); h=[16+i*g.STRIDE+g.ITEM_ID for i,r in hits]; a,b=h; assert {int.from_bytes(ita[o:o+2],'big') for o in h}=={0x57,1};new[a:a+2],new[b:b+2]=ita[b:b+2],ita[a:a+2]; assert new!=ita
print('item: exchanged Spinel and Hand Grenade; crow owners, positions and counts unchanged')
survey=json.load(open('.harness/analysis/gc_survey.json')); graph={name[4:]:[f"r{d['stage']}{d['room']:02x}" for d in row['event']['doors']] for name,row in survey.items()}
def reach(graph):
 seen={'r100'}; q=['r100'];
 while q:
  for n in graph.get(q.pop(),[]):
   if n not in seen:seen.add(n);q.append(n)
 return seen
# Swap r100-r101 and r102-r108. The alternative orientation must retain vanilla forward reach.
for c,d in [('r102','r108'),('r108','r102')]:
 alt={k:v[:] for k,v in graph.items()}; a,b='r100','r101'
 for k,old,new in [(a,b,c),(c,d,a),(b,a,d),(d,c,b)]:alt[k][alt[k].index(old)]=new
 if reach(alt)==reach(graph):break
else:raise AssertionError('no forward-preserving pairing')
print(f'room: proposed {a} <-> {c}, {b} <-> {d}; exact vanilla forward set retained (doors only). No arrival or gameplay verdict.')
