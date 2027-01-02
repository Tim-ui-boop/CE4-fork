"""Test explicit one-elite-module reservation for rooms with script Ganados."""
import pathlib, re, shutil, subprocess, sys
WS=pathlib.Path('.').resolve(); sys.path.insert(0,str(WS/'.harness/analysis'))
sys.dont_write_bytecode=True; import run_all_lists as h
OPTS=128564223; R=[8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]
WAVES=[0x22,0x23,0x24,0x28,0x29,0x2a,0x2b,0x2c,0x2e,0x2f,0x30,0x31,0x32,0x36,0x37,0x38,0x39,0x3a]
w=WS/'.harness/reserve2'; shutil.rmtree(w,ignore_errors=True)
(w/'stub/android/util').mkdir(parents=True)
(w/'stub/android/util/Log.java').write_text('package android.util;\npublic final class Log { public static int i(String t,String m){return 0;} public static int e(String t,String m){return 0;} public static int e(String t,String m,Throwable x){return 0;} public static int w(String t,String m){return 0;} public static int d(String t,String m){return 0;} }')
src=(h.APP/'EnemyShuffle.java').read_text()
needle='    int[] tally = new int[POOL.length];'
src=src.replace(needle,'    boolean eliteModuleUsed = false;\n    boolean hasScriptGanado = false;\n    for (int no = 0; no < ENTRIES; no++) {\n      if (EnemyRooms.spawn(room, no) && ganadoId(u8(out, no * ENTRY + ID))) hasScriptGanado = true;\n    }\n'+needle,1)
needle2='        if (hasScriptGanado && !kinds.contains(candidate) && kinds.size() >= 3) continue;\n' if 'hasScriptGanado && !kinds.contains' in src else '        if (!fits(kinds, candidate) || (heavyUsed && HEAVY_IDS.contains(candidate))) continue;\n'
if 'eliteModuleUsed' not in needle2:
    src=src.replace(needle2,'        if (hasScriptGanado && eliteModuleUsed && !kinds.contains(candidate)) continue;\n'+needle2,1)
needle3='      kinds.add(chosen);'
src=src.replace(needle3,'      if (!pick.basic && !kinds.contains(chosen)) eliteModuleUsed = true;\n'+needle3,1)
needle4='        for (int i = 0; i < POOL.length; i++) {\n          Member m = POOL[i];\n          if ((options & m.bit) == 0 || ratio[i] <= 0) continue;'
src=src.replace(needle4,'        for (int i = 0; i < POOL.length; i++) {\n          Member m = POOL[i];\n          if ((options & m.bit) == 0 || ratio[i] <= 0) continue;\n          if (hasScriptGanado && !m.basic && eliteModuleUsed && !kinds.contains(roomId[i])) continue;',1)
(w/'EnemyShuffle.java').write_text(src)
rooms=(h.APP/'EnemyRooms.java').read_text()
dm=re.search(r'(\{[^{}]*\}), // r101',rooms); old=dm.group(1)
new='{'+', '.join(x for x in re.findall(r'0x[0-9a-fA-F]+',old) if int(x,16) not in WAVES)+'}'
rooms=rooms.replace(old+', // r101',new+', // r101',1)
sp=re.search(r'  static final int\[\]\[\] SPAWN = \{(.*?)\n  \};',rooms,re.S).group(1)
rooms=rooms.replace(sp,sp.replace('{}, // r101','{%s}, // r101'%', '.join(hex(x) for x in WAVES),1),1)
(w/'EnemyRooms.java').write_text(rooms)
(w/'Runner.java').write_text('''package com.ast.re4decomp;
import java.io.File;
public final class Runner { public static void main(String[] a) throws Exception {
 int[] rr=new int[a.length-4]; for(int i=0;i<rr.length;i++) rr[i]=Integer.parseInt(a[i+4]);
 System.out.println("ok="+EnemyShuffle.dealRooms(new File(a[0]),new File(a[1]),Long.parseLong(a[2]),Integer.parseInt(a[3]),rr).ok); } }''')
c=w/'classes'; c.mkdir()
p=subprocess.run(['javac','-nowarn','-d',str(c),str(w/'EnemyShuffle.java'),str(w/'EnemyRooms.java'),str(w/'stub/android/util/Log.java'),str(w/'Runner.java')],capture_output=True,text=True)
if p.returncode: print('COMPILE',p.stderr[:1500]); sys.exit(1)
d=h.extract(); data=w/'data'; data.mkdir()
p=subprocess.run(['java','-cp',str(c),'com.ast.re4decomp.Runner',str(data),str(d),'1148088',str(OPTS)]+[str(x) for x in R],capture_output=True,text=True)
print(p.stdout.strip())
rep=(data/'randomizer/enemies/enemies.txt').read_text()
for l in rep.splitlines():
 if l.startswith(('r100 ','r101 ','r103 ','Kept')): print(l)
for room in (0x100,0x101,0x103):
 ids={}
 for f in (data/'randomizer/enemies').rglob('*.esl'):
  b=f.read_bytes()
  for no in range(len(b)//32):
   at=no*32
   if b[at+1] and int.from_bytes(b[at+0x18:at+0x1A],'big')==room: ids[b[at+1]]=ids.get(b[at+1],0)+1
 print(hex(room),{hex(k):v for k,v in sorted(ids.items())})
