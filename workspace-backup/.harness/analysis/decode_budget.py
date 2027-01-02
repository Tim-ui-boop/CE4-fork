"""Decode which r103 rows carry the six over-budget ids, and their vanilla ids."""
import pathlib, sys
WS = pathlib.Path('.').resolve()
sys.path.insert(0, str(WS / '.harness/analysis'))
sys.dont_write_bytecode = True
import run_all_lists as h
OVER = [0x43, 0x21, 0x38, 0x33, 0x40, 0x18]
# The restored list is vanilla; we need the PRE-restore plan. Re-run the injected build that
# prints the budget, but patch kinds() to DUMP each row before restoring.
work = WS / '.harness/fullbudget'
java_src = (h.APP / 'EnemyShuffle.java').read_text()
old = '      if (k.size() > 4) {'
new = ('      if (room == 0x103) System.out.println("ROW r103 no="+no+" id="+Integer.toHexString(id)'
       '+=" be="+Integer.toHexString(u8(out, at + BE_FLAG))+" set="+Integer.toHexString(u8(out, at + SET))'
       '+=" driven="+EnemyRooms.driven(room,no)+" spawn="+EnemyRooms.spawn(room,no));\n'
       '      if (k.size() > 4) {')
assert old in java_src
(work/'EnemyShuffle2.java').write_text(java_src.replace(old, new))
cls = work/'classes3'; cls.mkdir(exist_ok=True)
import subprocess, shutil
p=subprocess.run(['javac','-nowarn','-d',str(cls),str(work/'EnemyShuffle2.java'),str(work/'EnemyRooms.java'),str(work/'stub/android/util/Log.java'),str(work/'Runner.java')],capture_output=True,text=True)
if p.returncode: print(p.stderr[:1500]); sys.exit(1)
disc=h.extract(); data=work/'data3'; shutil.rmtree(data,ignore_errors=True); data.mkdir()
OPTS=128564223; R=[8,20,4,2,12,8,12,2,2,2,8,2,8,2,2,4]
args=['java','-cp',str(cls),'com.ast.re4decomp.Runner',str(data),str(disc),'1148088',str(OPTS)]+[str(x) for x in R]
p=subprocess.run(args,capture_output=True,text=True)
for line in p.stdout.splitlines():
    if line.startswith('ROW r103'):
        print(line)
