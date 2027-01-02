"""Compare the original (HEAD) EnemyShuffle against the patched one on seed 42 r20a."""
import pathlib, shutil, subprocess, sys
WS = pathlib.Path('.').resolve()
sys.path.insert(0, str(WS / '.harness/analysis'))
sys.dont_write_bytecode = True
import run_all_lists as h

REPO = WS / 'CE4-fork'
orig = subprocess.run(['git', '-C', str(REPO), 'show',
                       'HEAD:port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyShuffle.java'],
                      capture_output=True, text=True, check=True).stdout
for label, src in (('orig', orig), ('fixed', (h.APP / 'EnemyShuffle.java').read_text())):
    work = WS / '.harness/origcheck' / label
    shutil.rmtree(work, ignore_errors=True)
    (work / 'stub/android/util').mkdir(parents=True)
    (work / 'stub/android/util/Log.java').write_text('''package android.util;
public final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }''')
    (work / 'EnemyShuffle.java').write_text(src)
    shutil.copy(h.APP / 'EnemyRooms.java', work / 'EnemyRooms.java')
    (work / 'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 EnemyShuffle.Result r=EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),EnemyShuffle.DEFAULT_RATIOS);
 System.out.println("ok="+r.ok+" msg="+r.message); } }''')
    cls = work / 'classes'; cls.mkdir()
    p = subprocess.run(['javac', '-nowarn', '-d', str(cls), str(work / 'EnemyShuffle.java'),
                        str(work / 'EnemyRooms.java'), str(work / 'stub/android/util/Log.java'),
                        str(work / 'Runner.java')], capture_output=True, text=True)
    if p.returncode:
        print(label, 'COMPILE FAIL', p.stderr[:1000]); continue
    disc = h.extract(); data = work / 'data'; data.mkdir()
    r = subprocess.run(['java', '-cp', str(cls), 'com.ast.re4decomp.Runner', str(data),
                        str(disc), '42', str(h.OPTIONS)], capture_output=True, text=True)
    print(label, r.stdout.strip()[:200])
    out = (data / 'randomizer/enemies/etc/emleon03.esl').read_bytes()
    per = {}
    for no in range(len(out) // 32):
        at = no * 32
        if out[at + 1]:
            room = int.from_bytes(out[at + 0x18:at + 0x1A], 'big')
            per.setdefault(room, set()).add(out[at + 1])
    print(label, 'seed42 emleon03 r20a:', sorted(hex(x) for x in per.get(0x20a, [])))
