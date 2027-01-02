#!/usr/bin/env python3
"""Regenerate patch 0262 from the actual pre-0262 prepared source and the stock fix."""
import difflib
import os
import pathlib
import shutil
import subprocess

ROOT = pathlib.Path(".").resolve()
REPO = ROOT / "CE4-fork"
BASE = ROOT / ".harness/current-mode-audit-prepared/staging/src/game/merchant.cpp.orig"
WORK = pathlib.Path(os.environ["HARNESS_SCRATCH"]) / "merchant-patch-regenerate"
PATCH = REPO / "port/whole/patches/0285-true-merchant-randomizer.patch"

if not BASE.is_file():
    raise SystemExit(f"Missing verified pre-0262 source: {BASE}")
if WORK.exists():
    shutil.rmtree(WORK)
target = WORK / "src/game/merchant.cpp"
target.parent.mkdir(parents=True)
shutil.copy2(BASE, target)
original = subprocess.run(["git", "show", "HEAD:port/whole/patches/0285-true-merchant-randomizer.patch"],
                          cwd=REPO, check=True, capture_output=True, text=True).stdout
original_patch = WORK / "original.patch"
original_patch.write_text(original)
subprocess.run(["patch", "-s", "-p1", "-d", str(WORK), "-i", str(original_patch)], check=True)
final = target.read_text()

start = final.index('#include <stdio.h>')
end = final.index('static void stockDataAddOnce', start)
final = final[:start] + '#include <stdio.h>\n\n' + final[end:]
final = final.replace(
    'extern "C" int re4_randomizer_merchant_resale(int base_resale, int item_id, int base_purchase);\n',
    'extern "C" int re4_randomizer_merchant_resale(int base_resale, int item_id, int base_purchase);\n'
    'extern "C" int re4_randomizer_merchant_stock_map(int item_id);\n', 1)
final = final.replace('        merchantRemapStock();\n', '')
final = final.replace('    merchantRemapStock();\n', '')
assert 'merchantRemapStock' not in final
assert 'g_stock_mapped' not in final
assert 'merchant-stock.txt' not in final

# Map vanilla tables as they enter stock, but leave generated bonus items direct.
once_start = final.index('static void stockDataAddOnce')
map_helper = '''static u16 merchantReplacementId(u16 id)
{
    if (re4_randomizer_config_int("merchant", 0) == 0
        || re4_randomizer_config_int("merchant_replace_stock", 0) == 0) {
        return id;
    }
    int mapped = re4_randomizer_merchant_stock_map((int) id);
    return mapped > 0 && mapped <= 0x7FFF ? (u16) mapped : id;
}

'''
final = final[:once_start] + map_helper + final[once_start:]
level_start = final.index('static void levelDataAddQuiet')
mapped_once = '''static void stockDataAddOnceMapped(MERCHANT_DATA* d, StockEntry* tbl)
{
    StockEntry mapped[STOCK_MAX + 1];
    int n = 0;
    for (; tbl->id != 0xFFFF && n < STOCK_MAX; tbl++) {
        mapped[n] = *tbl;
        mapped[n].id = merchantReplacementId(mapped[n].id);
        n++;
    }
    mapped[n].id = 0xFFFF;
    mapped[n].num = 0;
    mapped[n].isNew = 0;
    mapped[n].pad_5[0] = mapped[n].pad_5[1] = mapped[n].pad_5[2] = 0;
    stockDataAddOnce(d, mapped);
}

'''
final = final[:level_start] + mapped_once + final[level_start:]
full_start = final.index('    if (fullShop != 0) {')
full_end = final.index('        return;', full_start)
full_block = final[full_start:full_end].replace('stockDataAddOnce(', 'stockDataAddOnceMapped(')
final = final[:full_start] + full_block + final[full_end:]

fn_start = final.index('void stockDataAdd(MERCHANT_DATA*')
fn_end = final.index('\n// Empties the tune', fn_start)
old_fn = final[fn_start:fn_end]
new_fn = old_fn.replace(
    '    for (; tbl->id != 0xFFFF; tbl++) {\n        int found;',
    '    // Map each vanilla table as it enters persistent stock. Saved shelves are never\n'
    '    // remapped, and later progression tables receive the same bijection as the first shop.\n'
    '    for (; tbl->id != 0xFFFF; tbl++) {\n'
    '        StockEntry incoming = *tbl;\n'
    '        incoming.id = merchantReplacementId(incoming.id);\n'
    '        int found;', 1)
new_fn = new_fn.replace('if (s->id == tbl->id)', 'if (s->id == incoming.id)')
new_fn = new_fn.replace('add_stock(s, tbl);', 'add_stock(s, &incoming);')
new_fn = new_fn.replace('s->id = tbl->id;', 's->id = incoming.id;')
assert new_fn != old_fn
assert 'add_stock(s, tbl)' not in new_fn
final = final[:fn_start] + new_fn + final[fn_end:]

header = '\n'.join(original.splitlines()[:6]) + '\n'
diff = ''.join(difflib.unified_diff(
    BASE.read_text().splitlines(True), final.splitlines(True),
    fromfile='a/src/game/merchant.cpp', tofile='b/src/game/merchant.cpp', n=3))
# Keep added blank lines empty rather than carrying the source's single-space blank lines.
diff = diff.replace('\n+ \n', '\n+\n')
# Empty context lines are valid unified-diff context too, and avoid nested-diff
# whitespace warnings when this .patch file itself is reviewed by git.
diff = diff.replace('\n \n', '\n\n')
PATCH.write_text(header + diff)
print(f"Regenerated {PATCH} from real prepared source ({len(diff.splitlines())} diff lines)")
