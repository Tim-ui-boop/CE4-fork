"""Test: reserve one module slot for script-Ganado rows, with r101 waves reclassified."""
import pathlib, re, shutil, subprocess, sys
WS=pathlib.Path('.').resolve(); sys.path.insert(0,str(WS/'.harness/analysis'))
sys.dont_write_bytecode=True; import run_all_lists as h
OPTS=128564223; R=[8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]
WAVES=[0x22,0x23,0x24,0x28,0x29,0x2a,0x2b,0x2c,0x2e,0x2f,0x30,0x31,0x32,0x36,0x37,0x38,0x39,0x3a]
w=WS/'.harness/reserve'; shutil.rmtree(w,ignore_errors=True)
(w/'stub/android/util').mkdir(parents=True)
(w/'stub/android/util/Log.java').write_text('package android.util;\npublic final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }')
# patch the dealer
src=(h.APP/'EnemyShuffle.java').read_text()
needle='    int[] tally = new int[POOL.length];'
inject='''    boolean hasScriptGanado = false;
    for (int no = 0; no < ENTRIES; no++) {
      if (EnemyRooms.spawn(room, no) && ganadoId(u8(out, no * ENTRY + ID))) hasScriptGanado = true;
    }
'''
src=src.replace(needle,inject+needle,1)
needle2='        if (!fits(kinds, candidate) || (heavyUsed && HEAVY_IDS.contains(candidate))) continue;'
src=src.replace(needle2,'        if (hasScriptGanado && !kinds.contains(candidate) && kinds.size() >= 3) continue;\n'+needle2,1)
(w/'EnemyShuffle.java').write_text(src)
# patch room tables in place: DRIVEN first (so the regex doesn't match the new SPAWN entry)
rooms=(h.APP/'EnemyRooms.java').read_text()
dm=re.search(r'(\{[^{}]*\}), // r101',rooms); old=dm.group(1)
new='{'+', '.join(x for x in re.findall(r'0x[0-9a-fA-F]+',old) if int(x,16) not in WAVES)+'}'
rooms=rooms.replace(old+', // r101',new+', // r101',1)
sp=re.search(r'  static final int\[\]\[\] SPAWN = \{(.*?)\n  \};',rooms,re.S).group(1)
rooms=rooms.replace(sp,sp.replace('{}, // r101','{%s}, // r101'%', '.join(hex(x) for x in WAVES),1),1)
(w/'EnemyRooms.java').write_text(rooms)
(w/'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 int[] rr=new int[a.length-4]; for(int i=0;i<rr.length;i++) rr[i]=Integer.parseInt(a[i+4]);
 System.out.println("ok="+EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),rr).ok); } }''')
c=w/'classes'; c.mkdir()
p=subprocess.run(['javac','-nowarn','-d',str(c),str(w/'EnemyShuffle.java'),str(w/'EnemyRooms.java'),str(w/'stub/android/util/Log.java'),str(w/'Runner.java')],capture_output=True,text=True)
if p.returncode: print('COMPILE',p.stderr[:1500]); sys.exit(1)
d=h.extract(); data=w/'data'; data.mkdir()
p=subprocess.run(['java','-cp',str(c),'com.ast.re4decomp.Runner',str(data),str(d),'1148088',str(OPTS)]+[str(x) for x in R],capture_output=True,text=True)
print(p.stdout.strip())
rep=(data/'randomizer/enemies/enemies.txt').read_text()
for l in rep.splitlines():
 if l.startswith(('r100 ','r101 ','r103 ','Kept')): print(l)
for room in (0x100,0x101,0x103):
 ids={}
 for f in (data/'randomizer/enemies').rglob('*.esl'):
  b=f.read_bytes()
  for no in range(len(b)//32):
   at=no*32
   if b[at+1] and int.from_bytes(b[at+0x18:at+0x1A],'big')==room: ids[b[at+1]]=ids.get(b[at+1],0)+1
 print(hex(room),{hex(k):v for k,v in sorted(ids.items())})
