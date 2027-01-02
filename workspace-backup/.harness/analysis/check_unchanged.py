"""Count r100 rows unchanged from vanilla (original vs fixed), full-minus-village options."""
import pathlib, shutil, subprocess, sys
WS = pathlib.Path('.').resolve()
sys.path.insert(0, str(WS / '.harness/analysis'))
sys.dont_write_bytecode = True
import run_all_lists as h
for label in ('orig', 'fixed'):
    work = WS / '.harness/regress3' / label
    if not work.exists():
        print(label, 'missing'); continue
    for seed in (1, 114808):
        data = work / str(seed)
        f = data / 'randomizer/enemies/etc/emleon00.esl'
        if not f.exists():
            print(label, seed, 'missing'); continue
        out = f.read_bytes()
        src = (h.extract() / 'etc/emleon00.esl').read_bytes()
        same = diff = 0
        for no in range(min(len(src), len(out)) // 32):
            at = no*32
            if int.from_bytes(out[at+0x18:at+0x1A],'big') != 0x100 or out[at+1] == 0:
                continue
            if out[at+1] == src[at+1]:
                same += 1
            else:
                diff += 1
        print(label, 'seed', seed, 'r100 rows unchanged id:', same, 'changed:', diff)
