"""Instrument k.size()>4 in both r100 and r103 for the user's exact deal."""
import pathlib, shutil, subprocess, sys
WS = pathlib.Path('.').resolve()
sys.path.insert(0, str(WS / '.harness/analysis'))
sys.dont_write_bytecode = True
import run_all_lists as h
work=WS/'.harness/budget2'; shutil.rmtree(work,ignore_errors=True)
(work/'stub/android/util').mkdir(parents=True)
(work/'stub/android/util/Log.java').write_text('''package android.util;
public final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }''')
src=(h.APP/'EnemyShuffle.java').read_text()
needle='      if (k.size() > 4) {'
inject='''      if (k.size() > 4 && (room == 0x100 || room == 0x103)) {
        System.out.println("OVER room=" + Integer.toHexString(room) + " ids=" + k
          + " forced=" + EnemyRooms.forced(room));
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
    if line.startswith('OVER'): print(line)
