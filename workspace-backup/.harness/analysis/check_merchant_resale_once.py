#!/usr/bin/env python3
"""RED/GREEN: buy and resale each consult the randomizer once."""
from pathlib import Path
import os
import subprocess

repo = Path('CE4-fork')
patch = (repo/'port/whole/patches/0285-true-merchant-randomizer.patch').read_text()
failed = False
for path in [p for p in (repo/'port/whole/patches').glob('*.patch')]:
    lines = path.read_text().splitlines()
    for i, line in enumerate(lines):
        if 'sellPrice' in line or ('resale' in line and line.startswith('+')):
            pass

# Verify the actual prepared consumer, not just text of an individual patch file.
src = Path(os.environ.get('RE4_AUDIT_TREE', '.harness/current-mode-audit-prepared4/tree')) / 'src/game/merchant.cpp'
if src.exists():
    text = src.read_text()
    start = text.find('int cMerchant::sellPrice')
    if start < 0:
        # The function may use an itemId argument or a lower-case name.
        start = text.find('sellPrice(')
    fragment = text[start:start+5000] if start >= 0 else ''
    expect = 'return re4_randomizer_merchant_resale((int) ((f32) price * rate), (int)id, price);'
    if expect not in fragment:
        print('[RED] Resale must apply the randomizer exactly once and return the matched value')
        failed = True
    else:
        print('[OK] Resale has one randomized purchase -> resale conversion')
    if 'finalPrice = re4_randomizer_merchant_scale(finalPrice, id, 1);' in fragment:
        print('[RED] Resale still receives a second randomization pass')
        failed = True
else:
    print('[RED] Actual prepared merchant source is unavailable')
    failed = True

# Native ratio contract: no second roll or category-band substitution after purchase.
scratch = Path(os.environ['HARNESS_SCRATCH'])/'resale_once'
scratch.mkdir(parents=True, exist_ok=True)
(scratch/'randomizer').mkdir(exist_ok=True)
driver = r'''
#include "re4_runtime.h"
#include <stdio.h>
#include <string.h>
static char d[512];
extern "C" const char* re4_data_dir(void) { return d; }
extern "C" void re4_log(const char*, ...) {}
extern "C" int re4_randomizer_merchant_resale(int,int,int);
static void cfg(const char *s) {
 char p[512]; snprintf(p,sizeof(p),"%s/randomizer/config.txt",d);
 FILE*f=fopen(p,"wb");fwrite(s,1,strlen(s),f);fclose(f);re4_randomizer_config_reload();
}
int main(int argc, char **argv) {
 (void)argc;snprintf(d,sizeof(d),"%s",argv[1]);
 cfg("seed=42\nmerchant=1\nmerchant_price_weapons=1\nmerchant_price_cases=1\nmerchant_price_items=1\nmerchant_weapon_price_mode=0\nmerchant_case_price_mode=0\nmerchant_item_price_mode=0\n");
 for(int id=0x21;id<=0x30;id++) {
  int purchase = re4_randomizer_merchant_scale(20000,id,1);
  int resale = re4_randomizer_merchant_resale(10000,id,20000);
  int expected = (10000*purchase/20000+50)/100*100;
  if(resale!=expected) { printf("seeded resale mismatch id=%x purchase=%d resale=%d expected=%d\n",id,purchase,resale,expected); return 1; }
 }
 return 0;
}
'''
(scratch/'driver.cpp').write_text(driver)
incs=[]
for sub in [('include','aarch64-linux-android'),('include',)]:
 p=Path(os.environ['PREFIX'],*sub)
 if p.exists():incs += ['-isystem',str(p)]
cmd=['clang++','-std=c++17','-Wall','-Wextra','-Werror']+incs+['-L',str(Path(os.environ['PREFIX'],'lib')),'-I',str(repo/'port/whole/runtime'),str(scratch/'driver.cpp'),str(repo/'port/whole/runtime/randomizer_config.cpp'),'-o',str(scratch/'native')]
subprocess.run(cmd,check=True)
result=subprocess.run([str(scratch/'native'),str(scratch)])
if result.returncode: failed=True
if failed: raise SystemExit(1)
print('ALL SINGLE-PASS RESALE CHECKS PASSED')
