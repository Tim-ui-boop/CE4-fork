"""Replay the user's exact phone deal: seed 1148088, options 128564223, their ratios."""
import pathlib, shutil, subprocess, sys
WS = pathlib.Path('.').resolve()
sys.path.insert(0, str(WS / '.harness/analysis'))
sys.dont_write_bytecode = True
import run_all_lists as h
OPTS = 128564223
RATIOS = [8, 20, 4, 2, 12, 8, 12, 2, 2, 2, 8, 2, 8, 2, 2, 4]
SEED = 1148088
work = WS / '.harness/phone-replay'
shutil.rmtree(work, ignore_errors=True)
(work / 'stub/android/util').mkdir(parents=True)
(work / 'stub/android/util/Log.java').write_text('''package android.util;
public final class Log { public static int i(String t,String m){System.out.println("I/"+t+": "+m);return 0;} public static int e(String t,String m){System.out.println("E/"+t+": "+m);return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }''')
for f in ('EnemyShuffle.java', 'EnemyRooms.java'):
    shutil.copy(h.APP / f, work / f)
(work / 'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 int[] ratios=new int[a.length-4];
 for(int i=0;i<ratios.length;i++) ratios[i]=Integer.parseInt(a[i+4]);
 EnemyShuffle.Result r=EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),ratios);
 System.out.println("ok="+r.ok+" msg="+r.message); } }''')
cls = work / 'classes'; cls.mkdir()
p = subprocess.run(['javac', '-nowarn', '-d', str(cls), str(work/'EnemyShuffle.java'),
                    str(work/'EnemyRooms.java'), str(work/'stub/android/util/Log.java'),
                    str(work/'Runner.java')], capture_output=True, text=True)
if p.returncode:
    print(p.stderr[:2000]); sys.exit(1)
disc = h.extract(); data = work / 'data'; data.mkdir()
args = ['java', '-cp', str(cls), 'com.ast.re4decomp.Runner', str(data), str(disc),
        str(SEED), str(OPTS)] + [str(x) for x in RATIOS]
p = subprocess.run(args, capture_output=True, text=True)
print(p.stdout[-1500:])
for room in (0x100, 0x103):
    ids = {}
    for f in (data / 'randomizer/enemies').rglob('*.esl'):
        body = f.read_bytes()
        for no in range(len(body)//32):
            at = no*32
            if body[at+1] and int.from_bytes(body[at+0x18:at+0x1A],'big') == room:
                ids[body[at+1]] = ids.get(body[at+1],0)+1
    print('room', hex(room), 'dealt id counts:',
          {hex(k): v for k, v in sorted(ids.items())})
