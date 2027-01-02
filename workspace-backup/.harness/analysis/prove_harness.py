"""Run the real run_all_lists.py regression against both original and fixed EnemyShuffle."""
import pathlib, subprocess, sys
WS = pathlib.Path('.').resolve()
REPO = WS / 'CE4-fork'
APP = REPO / 'port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyShuffle.java'
fixed = APP.read_text()
orig = subprocess.run(['git', '-C', str(REPO), 'show',
                       'HEAD:port/android-decomp/app/src/main/java/com/ast/re4decomp/EnemyShuffle.java'],
                      capture_output=True, text=True, check=True).stdout
try:
    APP.write_text(orig)
    p = subprocess.run([sys.executable, str(WS/'.harness/analysis/run_all_lists.py'), '1', '42'],
                       capture_output=True, text=True, cwd=str(WS))
    print('ORIGINAL:', 'PASS' if 'RESULT: all checks pass' in p.stdout else 'FAIL')
    for line in p.stdout.splitlines():
        if 'village-off' in line or line.startswith(('RESULT', 'seed ', '42 ', '1 ')):
            print(' ', line)
finally:
    APP.write_text(fixed)
p = subprocess.run([sys.executable, str(WS/'.harness/analysis/run_all_lists.py'), '1', '42'],
                   capture_output=True, text=True, cwd=str(WS))
print('FIXED:', 'PASS' if 'RESULT: all checks pass' in p.stdout else 'FAIL')
for line in p.stdout.splitlines():
    if 'village-off' in line or line.startswith(('RESULT', 'seed ', '42 ', '1 ')):
        print(' ', line)
