"""Experiment: don't reserve vanilla ids for script-spawn rows that will be dealt."""
import pathlib, shutil, subprocess, sys
WS=pathlib.Path('.').resolve(); sys.path.insert(0,str(WS/'.harness/analysis'))
sys.dont_write_bytecode=True; import run_all_lists as h
OPTS=128564223; R=[8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]
for label, patch in (('current', False), ('no-spawn-reserve', True)):
    w=WS/'.harness/spawnexp'/label; shutil.rmtree(w,ignore_errors=True)
    (w/'stub/android/util').mkdir(parents=True)
    (w/'stub/android/util/Log.java').write_text('''package android.util;
public final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }''')
    src=(h.APP/'EnemyShuffle.java').read_text()
    if patch:
        old='''    for (int no = 0; no < ENTRIES; no++) {
      if (EnemyRooms.spawn(room, no) && u16(out, no * ENTRY + ROOM) == room) {
        int id = u8(out, no * ENTRY + ID);
        if (id != 0) kinds.add(id);  // a dormant row the script really spawns still needs a slot
      }
    }'''
        assert old in src
        src=src.replace(old,'    // script-spawn rows are dealt like any other: their NEW id is budgeted by fits()')
    (w/'EnemyShuffle.java').write_text(src); shutil.copy(h.APP/'EnemyRooms.java',w/'EnemyRooms.java')
    (w/'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 int[] rr=new int[a.length-4]; for(int i=0;i<rr.length;i++) rr[i]=Integer.parseInt(a[i+4]);
 System.out.println("ok="+EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),rr).ok); } }''')
    c=w/'classes'; c.mkdir()
    p=subprocess.run(['javac','-nowarn','-d',str(c),str(w/'EnemyShuffle.java'),str(w/'EnemyRooms.java'),str(w/'stub/android/util/Log.java'),str(w/'Runner.java')],capture_output=True,text=True)
    if p.returncode: print(label,'COMPILE FAIL',p.stderr[:800]); continue
    d=h.extract(); data=w/'data'; data.mkdir()
    p=subprocess.run(['java','-cp',str(c),'com.ast.re4decomp.Runner',str(data),str(d),'1148088',str(OPTS)]+[str(x) for x in R],capture_output=True,text=True)
    rep=(data/'randomizer/enemies/enemies.txt').read_text()
    print(label, [l for l in rep.splitlines() if l.startswith('r100 ') or l.startswith('Kept')][:3])
    b=(data/'randomizer/enemies/etc/emleon00.esl').read_bytes()
    ids={}
    for no in range(len(b)//32):
        at=no*32
        if b[at+1] and int.from_bytes(b[at+0x18:at+0x1A],'big')==0x100: ids[b[at+1]]=ids.get(b[at+1],0)+1
    print(' ', {hex(k):v for k,v in sorted(ids.items())})
