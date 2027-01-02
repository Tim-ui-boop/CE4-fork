"""Trace scriptGanado guard for r101 wave rows in the reclassified experiment."""
import pathlib, shutil, subprocess, sys
WS=pathlib.Path('.').resolve(); sys.path.insert(0,str(WS/'.harness/analysis'))
sys.dont_write_bytecode=True; import run_all_lists as h
w=WS/'.harness/r101trace'; shutil.rmtree(w,ignore_errors=True)
(w/'src').mkdir(parents=True)
src=(h.APP/'EnemyShuffle.java').read_text()
needle='      for (int i = 0; i < POOL.length && !scriptGanado; i++) {'
inject='''      if (room == 0x101 && (no == 0x22 || no == 0x28 || no == 0x36)) {
        System.out.println("T101 no=" + Integer.toHexString(no) + " vanilla=" + Integer.toHexString(id)
          + " spawn=" + EnemyRooms.spawn(room, no) + " ganado=" + ganadoId(id)
          + " scriptGanado=" + scriptGanado + " kinds=" + kinds);
      }
'''
src=src.replace(needle,inject+needle)
(w/'src'/'EnemyShuffle.java').write_text(src)
shutil.copy(h.APP/'EnemyRooms.java',w/'src'/'EnemyRooms.java')
# reuse the reclassified EnemyRooms from the previous experiment
prev=WS/'.harness/r101wave/EnemyRooms.java'
if prev.exists(): shutil.copy(prev,w/'src'/'EnemyRooms.java')
(w/'src'/'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 int[] rr=new int[a.length-4]; for(int i=0;i<rr.length;i++) rr[i]=Integer.parseInt(a[i+4]);
 System.out.println("ok="+EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),rr).ok); } }''')
(w/'stub/android/util').mkdir(parents=True)
(w/'stub/android/util/Log.java').write_text('package android.util;\npublic final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }')
c=w/'classes'; c.mkdir()
p=subprocess.run(['javac','-nowarn','-d',str(c),str(w/'src'/'EnemyShuffle.java'),str(w/'src'/'EnemyRooms.java'),str(w/'stub/android/util/Log.java'),str(w/'src'/'Runner.java')],capture_output=True,text=True)
if p.returncode: print('COMPILE',p.stderr[:1200]); sys.exit(1)
d=h.extract(); data=w/'data'; data.mkdir()
R=[8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]
p=subprocess.run(['java','-cp',str(c),'com.ast.re4decomp.Runner',str(data),str(d),'1148088','128564223']+[str(x) for x in R],capture_output=True,text=True)
for l in p.stdout.splitlines():
 if l.startswith('T101'): print(l)
