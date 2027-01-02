"""Replay the user's exact deal with current code and dump farm room ids."""
import pathlib, shutil, subprocess, sys
WS=pathlib.Path('.').resolve(); sys.path.insert(0,str(WS/'.harness/analysis'))
sys.dont_write_bytecode=True; import run_all_lists as h
OPTS=128564223; R=[8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]
w=WS/'.harness/replay-current'; shutil.rmtree(w,ignore_errors=True)
(w/'stub/android/util').mkdir(parents=True)
(w/'stub/android/util/Log.java').write_text('package android.util;\npublic final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }')
for f in ('EnemyShuffle.java','EnemyRooms.java'): shutil.copy(h.APP/f,w/f)
(w/'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 int[] rr=new int[a.length-4]; for(int i=0;i<rr.length;i++) rr[i]=Integer.parseInt(a[i+4]);
 System.out.println("ok="+EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),rr).ok); } }''')
c=w/'classes'; c.mkdir()
p=subprocess.run(['javac','-nowarn','-d',str(c),str(w/'EnemyShuffle.java'),str(w/'EnemyRooms.java'),str(w/'stub/android/util/Log.java'),str(w/'Runner.java')],capture_output=True,text=True)
if p.returncode: print('COMPILE FAIL',p.stderr[:1500]); sys.exit(1)
d=h.extract(); data=w/'data'; data.mkdir()
p=subprocess.run(['java','-cp',str(c),'com.ast.re4decomp.Runner',str(data),str(d),'1148088',str(OPTS)]+[str(x) for x in R],capture_output=True,text=True)
print(p.stdout.strip())
rep=(data/'randomizer/enemies/enemies.txt').read_text()
for l in rep.splitlines():
 if l.startswith(('r100 ','r101 ','r103 ','Kept')): print(l)
for room in (0x100,0x103,0x101):
 ids={}
 for f in (data/'randomizer/enemies').rglob('*.esl'):
  b=f.read_bytes()
  for no in range(len(b)//32):
   at=no*32
   if b[at+1] and int.from_bytes(b[at+0x18:at+0x1A],'big')==room: ids[b[at+1]]=ids.get(b[at+1],0)+1
 print(hex(room),{hex(k):v for k,v in sorted(ids.items())})
