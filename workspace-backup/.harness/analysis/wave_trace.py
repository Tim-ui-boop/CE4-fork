"""Trace a wave row under the reserve experiment setup."""
import pathlib, subprocess, sys
WS=pathlib.Path('.').resolve(); sys.path.insert(0,str(WS/'.harness/analysis'))
sys.dont_write_bytecode=True; import run_all_lists as h
w=WS/'.harness/reserve'
src=(w/'EnemyShuffle.java').read_text()
needle='      Member pick = null;'
inject='''      if (room == 0x101 && (no == 0x22 || no == 0x28)) {
        System.out.println("W no=" + Integer.toHexString(no) + " kinds=" + kinds
          + " hasScriptGanado=" + hasScriptGanado + " scriptGanado=" + scriptGanado
          + " hits=" + hits.size() + " n=" + n);
      }
'''
src=src.replace(needle,inject+needle,1)
out=WS/'.harness/reserve-trace'; import shutil
shutil.rmtree(out,ignore_errors=True); out.mkdir()
(out/'EnemyShuffle.java').write_text(src); shutil.copy(w/'EnemyRooms.java',out/'EnemyRooms.java')
(out/'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 int[] rr=new int[a.length-4]; for(int i=0;i<rr.length;i++) rr[i]=Integer.parseInt(a[i+4]);
 System.out.println("ok="+EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),rr).ok); } }''')
(w/'stub/android/util').mkdir(parents=True,exist_ok=True)
if not (w/'stub/android/util/Log.java').exists():
 (w/'stub/android/util/Log.java').write_text('package android.util;\npublic final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }')
c=out/'classes'; c.mkdir()
p=subprocess.run(['javac','-nowarn','-d',str(c),str(out/'EnemyShuffle.java'),str(out/'EnemyRooms.java'),str(w/'stub/android/util/Log.java'),str(out/'Runner.java')],capture_output=True,text=True)
if p.returncode: print('COMPILE',p.stderr[:1200]); sys.exit(1)
d=h.extract(); data=out/'data'; data.mkdir()
R=[8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]
p=subprocess.run(['java','-cp',str(c),'com.ast.re4decomp.Runner',str(data),str(d),'1148088','128564223']+[str(x) for x in R],capture_output=True,text=True)
for l in p.stdout.splitlines():
 if l.startswith('W '): print(l)
