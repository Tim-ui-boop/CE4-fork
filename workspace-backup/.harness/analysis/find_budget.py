"""Find which module ids push r100/r103 over the 4-slot budget in the user's deal."""
import pathlib, re, shutil, subprocess, sys
WS = pathlib.Path('.').resolve()
sys.path.insert(0, str(WS / '.harness/analysis'))
sys.dont_write_bytecode = True
import run_all_lists as h
OPTS = 128564223
RATIOS = [8, 20, 4, 2, 12, 8, 12, 2, 2, 2, 8, 2, 8, 2, 2, 4]
work = WS / '.harness/fullbudget'; shutil.rmtree(work, ignore_errors=True)
(work/'stub/android/util').mkdir(parents=True)
(work/'stub/android/util/Log.java').write_text('''package android.util;
public final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }''')
for f in ('EnemyShuffle.java','EnemyRooms.java'): shutil.copy(h.APP/f, work/f)
(work/'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 int[] ratios=new int[a.length-4];
 for(int i=0;i<ratios.length;i++) ratios[i]=Integer.parseInt(a[i+4]);
 EnemyShuffle.Result r=EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),ratios);
 System.out.println("ok="+r.ok); } }''')
cls=work/'classes'; cls.mkdir()
p=subprocess.run(['javac','-nowarn','-d',str(cls),str(work/'EnemyShuffle.java'),str(work/'EnemyRooms.java'),str(work/'stub/android/util/Log.java'),str(work/'Runner.java')],capture_output=True,text=True)
if p.returncode: print(p.stderr[:1500]); sys.exit(1)
disc=h.extract(); data=work/'data'; data.mkdir()
args=['java','-cp',str(cls),'com.ast.re4decomp.Runner',str(data),str(disc),'1148088',str(OPTS)]+[str(x) for x in RATIOS]
r=subprocess.run(args,capture_output=True,text=True)
print('ok', 'ok=true' in r.stdout)
# The written list is restored; instead re-run the planner verbosely by injecting a print into kinds().
java_src=(work/'EnemyShuffle.java').read_text()
java_src=java_src.replace('if (k.size() > 4) {','if (k.size() > 4) { System.out.println("BUDGET room "+Integer.toHexString(room)+" ids "+k);')
(work/'EnemyShuffle.java').write_text(java_src)
cls2=work/'classes2'; cls2.mkdir()
p=subprocess.run(['javac','-nowarn','-d',str(cls2),str(work/'EnemyShuffle.java'),str(work/'EnemyRooms.java'),str(work/'stub/android/util/Log.java'),str(work/'Runner.java')],capture_output=True,text=True)
if p.returncode: print(p.stderr[:1500]); sys.exit(1)
data2=work/'data2'; data2.mkdir()
r2=subprocess.run(['java','-cp',str(cls2),'com.ast.re4decomp.Runner',str(data2),str(disc),'1148088',str(OPTS)]+[str(x) for x in RATIOS],capture_output=True,text=True)
for line in r2.stdout.splitlines():
    if 'BUDGET' in line:
        print(line)
