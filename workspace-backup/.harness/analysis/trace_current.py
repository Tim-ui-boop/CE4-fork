"""Clean trace on CURRENT code: which rooms are over budget, and why animals keep vanilla ids."""
import pathlib, shutil, subprocess, sys
WS=pathlib.Path('.').resolve(); sys.path.insert(0,str(WS/'.harness/analysis'))
sys.dont_write_bytecode=True; import run_all_lists as h
w=WS/'.harness/tracecurrent'; shutil.rmtree(w,ignore_errors=True); (w/'stub/android/util').mkdir(parents=True)
(w/'stub/android/util/Log.java').write_text('package android.util;\npublic final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }')
src=(h.APP/'EnemyShuffle.java').read_text()
# Log every over-budget room
needle='      if (k.size() > 4) bad.add(room);'
src=src.replace(needle,'      if (k.size() > 4) { System.out.println("OVER room=" + Integer.toHexString(room) + " ids=" + k); bad.add(room); }')
# Log final kinds at end of each dealRoom for farm rooms
needle2='    report.append(String.format(Locale.ROOT, "r%03x dealt %d enemies: ", room, n));'
inject2='''    if (room == 0x100 || room == 0x103) System.out.println("FINAL room=" + Integer.toHexString(room) + " kinds=" + kinds);
'''
src=src.replace(needle2,inject2+needle2)
(w/'EnemyShuffle.java').write_text(src); shutil.copy(h.APP/'EnemyRooms.java',w/'EnemyRooms.java')
(w/'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 int[] rr=new int[a.length-4]; for(int i=0;i<rr.length;i++) rr[i]=Integer.parseInt(a[i+4]);
 System.out.println("ok="+EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),rr).ok); } }''')
c=w/'classes'; c.mkdir()
p=subprocess.run(['javac','-nowarn','-d',str(c),str(w/'EnemyShuffle.java'),str(w/'EnemyRooms.java'),str(w/'stub/android/util/Log.java'),str(w/'Runner.java')],capture_output=True,text=True)
if p.returncode: print(p.stderr[:1200]); sys.exit(1)
d=h.extract(); data=w/'data'; data.mkdir()
R=[8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]
p=subprocess.run(['java','-cp',str(c),'com.ast.re4decomp.Runner',str(data),str(d),'1148088','128564223']+[str(x) for x in R],capture_output=True,text=True)
for l in p.stdout.splitlines():
 if l.startswith(('OVER','FINAL')): print(l)
