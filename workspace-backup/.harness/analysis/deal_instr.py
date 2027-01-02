"""Instrument dealRoom for r100 row 3: log kinds, counted, hits, fallback base and pick."""
import pathlib, shutil, subprocess, sys
WS=pathlib.Path('.').resolve(); sys.path.insert(0,str(WS/'.harness/analysis'))
sys.dont_write_bytecode=True; import run_all_lists as h
work=WS/'.harness/dealinstr'; shutil.rmtree(work,ignore_errors=True)
(work/'stub/android/util').mkdir(parents=True)
(work/'stub/android/util/Log.java').write_text('''package android.util;
public final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }''')
src=(h.APP/'EnemyShuffle.java').read_text()
needle='      Member pick = null;'
inject='''      if (room == 0x100 && (no == 3 || no == 0 || no == 32)) {
        System.out.println("DEAL room=100 row=" + no + " vanilla=" + Integer.toHexString(id)
          + " kinds=" + kinds + " counted=" + counted + " n=" + n + " hits=" + hits.size());
      }
'''
assert needle in src
src=src.replace(needle, inject+needle)
(work/'EnemyShuffle.java').write_text(src); shutil.copy(h.APP/'EnemyRooms.java',work/'EnemyRooms.java')
(work/'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 int[] rr=new int[a.length-4]; for(int i=0;i<rr.length;i++) rr[i]=Integer.parseInt(a[i+4]);
 System.out.println("ok="+EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),rr).ok); } }''')
cls=work/'classes'; cls.mkdir()
p=subprocess.run(['javac','-nowarn','-d',str(cls),str(work/'EnemyShuffle.java'),str(work/'EnemyRooms.java'),str(work/'stub/android/util/Log.java'),str(work/'Runner.java')],capture_output=True,text=True)
if p.returncode: print('COMPILE',p.stderr[:1500]); sys.exit(1)
disc=h.extract(); data=work/'data'; data.mkdir()
R=[8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]
p=subprocess.run(['java','-cp',str(cls),'com.ast.re4decomp.Runner',str(data),str(disc),'1148088','128564223']+[str(x) for x in R],capture_output=True,text=True)
for line in p.stdout.splitlines():
    if line.startswith('DEAL'): print(line)
