"""Prove the new village-off regression fails on the original EnemyShuffle and passes on the fix."""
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
    work = WS / '.harness/regress' / label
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
 System.out.println("ok="+r.ok); } }''')
    cls = work / 'classes'; cls.mkdir()
    p = subprocess.run(['javac', '-nowarn', '-d', str(cls), str(work / 'EnemyShuffle.java'),
                        str(work / 'EnemyRooms.java'), str(work / 'stub/android/util/Log.java'),
                        str(work / 'Runner.java')], capture_output=True, text=True)
    if p.returncode:
        print(label, 'COMPILE FAIL', p.stderr[:800]); continue
    disc = h.extract()
    for seed in (1110, 114808):
        data = work / str(seed); data.mkdir()
        opts = 0x1FFFFFFF & ~(1 << 22)  # every pool member except villagers
        subprocess.run(['java', '-cp', str(cls), 'com.ast.re4decomp.Runner', str(data),
                        str(disc), str(seed), str(opts)],
                       capture_output=True, text=True)
        for room in (0x100, 0x103):
            ids = []
            for f in (data / 'randomizer/enemies').rglob('*.esl'):
                body = f.read_bytes()
                for no in range(len(body) // 32):
                    at = no * 32
                    if body[at + 1] and int.from_bytes(body[at + 0x18:at + 0x1A], 'big') == room:
                        ids.append(body[at + 1])
            ids = [x for x in ids if x != 0x21]
            dom = max(ids.count(x) for x in set(ids)) / max(1, len(ids))
            print(label, 'seed', seed, 'room', hex(room), 'rows', len(ids),
                  'dominant', hex(max(set(ids), key=ids.count)), '%.0f%%' % (dom * 100),
                  'PASS' if dom <= 0.8 else 'FAIL')
