"""Stress: all pool toggles on (including village), many seeds; verify Java deals succeed."""
import pathlib, shutil, subprocess, sys
WS = pathlib.Path('.').resolve()
sys.path.insert(0, str(WS / '.harness/analysis'))
sys.dont_write_bytecode = True
import run_all_lists as h
work = WS / '.harness/stress'
shutil.rmtree(work, ignore_errors=True)
(work / 'stub/android/util').mkdir(parents=True)
(work / 'stub/android/util/Log.java').write_text('''package android.util;
public final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }''')
for f in ('EnemyShuffle.java', 'EnemyRooms.java'):
    shutil.copy(h.APP / f, work / f)
(work / 'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 EnemyShuffle.Result r=EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),Integer.parseInt(a[4]),EnemyShuffle.DEFAULT_RATIOS);
 System.out.println("ok="+r.ok+" msg="+r.message); } }''')
cls = work / 'classes'; cls.mkdir()
p = subprocess.run(['javac', '-nowarn', '-d', str(cls), str(work/'EnemyShuffle.java'),
                    str(work/'EnemyRooms.java'), str(work/'stub/android/util/Log.java'),
                    str(work/'Runner.java')], capture_output=True, text=True)
if p.returncode:
    print(p.stderr[:2000]); sys.exit(1)
disc = h.extract()
bad = 0
for seed in list(range(1, 41)) + [1110, 114808, 31337]:
    data = work / str(seed); data.mkdir()
    # options2 word: the 15 high-confidence family variants
    p = subprocess.run(['java', '-cp', str(cls), 'com.ast.re4decomp.Runner', str(data),
                        str(disc), str(seed), str(0x1FFFFFFF), str(0x1FFCF)],
                       capture_output=True, text=True)
    out = p.stdout.strip()
    if 'ok=true' not in out:
        print('REFUSED', seed, out[:200]); bad += 1
print('all-on stress:', 43 - bad, 'of 43 seeds dealt OK')
sys.exit(1 if bad else 0)
