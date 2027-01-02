#!/usr/bin/env python3
"""Local-only exact-Git preparation avoiding Android case-insensitive output merges.

Equivalent operations to whole_prepare.py; the originals are untouched. Git blob bytes
preserve src/Tools and src/tools in one staging directory. Staging itself is the compile
root; the tool's output sync is unnecessary on Android case-insensitive storage.
"""
from pathlib import Path
import importlib.util
import json
import os
import re
import shutil
import subprocess

repo = Path('CE4-fork').resolve()
out = Path('.harness/build-source-check').resolve()
stage = out / 'staging'
assert out.name == 'build-source-check' and out.parent == Path('.harness').resolve()
if stage.exists():
    shutil.rmtree(stage)
stage.mkdir(parents=True)
spec = importlib.util.spec_from_file_location('wp', repo/'port/tools/whole_prepare.py')
wp = importlib.util.module_from_spec(spec)
spec.loader.exec_module(wp)
paths = subprocess.check_output(['git','-C',str(repo),'ls-tree','-r','--name-only','HEAD','src','include'],text=True).splitlines()
for name in paths:
    data = subprocess.check_output(['git','-C',str(repo),'show','HEAD:'+name])
    path = stage/name
    path.parent.mkdir(parents=True,exist_ok=True)
    if path.suffix in wp.TEXT_SUFFIXES:
        path.write_text(wp.rewrite(data.decode('utf-8',errors='surrogateescape')),encoding='utf-8',errors='surrogateescape')
    else:
        path.write_bytes(data)
wp.exact_width_types(stage)
print('fixed',wp.fixed_form_structs(stage),flush=True)
wp.apply_patches(stage)
print('ALL PATCHES APPLIED TO FRESH EXACT GIT SOURCES',flush=True)
print('lp64',wp.lp64_sizes(stage),'byte',wp.apply_byte_views(stage),'casts',wp.apply_int_casts(stage),'arc',wp.arc_calls(stage),flush=True)
plan = wp.module_plan()
# Android aliases src/Tools and src/tools. Restore the distinct lowercase shared
# files from the last good baseline preparation (no new feature patch targets them).
# The uppercase-only files remain in place for overlays that include them.
all_units = set(plan['main'])|{s for m in plan['modules'].values() for s in m['sources']}
canonical = sorted(p for p in all_units if p.startswith('src/tools/'))
assert not any('src/tools/' in path.read_text() for path in wp.PATCHES.glob('026[2-5]*.patch'))
# Build these lowercase units from their exact Git blobs, applying only the
# official rewrites to those units. Do not use another prepared output tree.
for relative in canonical:
    original = repo/relative
    assert original.is_file(), relative
    target = stage/relative
    text = original.read_text(encoding='utf-8',errors='surrogateescape')
    target.write_text(wp.rewrite(text),encoding='utf-8',errors='surrogateescape')
# Only source units with original 32-bit long typedefs require this one-time pass.
for relative in wp.EXACT_WIDTH_FILES:
    if not relative.startswith('src/tools/'):
        continue
    target = stage/relative
    text = target.read_text()
    replaced = wp.TYPEDEF_LONG32.sub(
        lambda m: "#if __SIZEOF_LONG__ == 4\ntypedef %s long %s;\n#else\ntypedef __%sINT32_TYPE__ %s;\n#endif" % (
            m.group(1), m.group(2), "U" if m.group(1) == "unsigned" else "", m.group(2)), text)
    if replaced.count('__SIZEOF_LONG__') != 2:
        raise RuntimeError('expected original 32-bit typedefs: '+relative)
    target.write_text(replaced)
for patch in sorted(wp.PATCHES.glob('*.patch')):
    lines = patch.read_text().splitlines()
    sections = re.split(r'(?m)(?=^--- a/)', '\n'.join(lines))
    for section in sections:
        if section.startswith('--- a/src/tools/'):
            import tempfile
            with tempfile.NamedTemporaryFile('w',suffix='.patch',dir=os.environ['HARNESS_SCRATCH']) as tmp:
                tmp.write(section)
                tmp.flush()
                subprocess.run(['patch','-p1','--forward','--silent','-d',str(stage),'-i',tmp.name],check=True)
wp.apply_byte_views(stage)
wp.apply_int_casts(stage)
wp.arc_calls(stage)
found,problems = wp.whole_asm_check.check(stage,wp.whole_asm_check.plan_units(plan),wp.OVERLAY)
print('asm',wp.whole_asm_check.summary(found),'problems',problems,flush=True)
assert not problems, problems
listed = set(plan['main'])|{s for m in plan['modules'].values() for s in m['sources']}
disk = {p.relative_to(stage).as_posix() for p in (stage/'src').rglob('*.cpp') if p.relative_to(stage/'src').parts[0]!='lib'}
assert listed == disk, (listed-disk, disk-listed)
(out/'modules.json').write_text(json.dumps(plan,indent=1)+'\n')
wp.write_sdk_c_only(out)
print('FRESH EXACT-GIT PREPARED TREE COMPLETE; ALL MODULE PATHS PRESERVED')
