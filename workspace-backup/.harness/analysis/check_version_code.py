"""Test: CI builds use a versionCode above the installed randomizer line (6336).

    python3 .harness/analysis/check_version_code.py

RED while the workflow uses 4000 + commit count (6330-6333). GREEN when the base is high enough
that every new CI build installs as an upgrade over the currently installed app.
"""
import pathlib
import re
import sys

WF = pathlib.Path("CE4-fork/.github/workflows/android.yml")
body = WF.read_text()
problems = []
m = re.search(r"VERSION_CODE=\$\(\((\d+) \+ COUNT\)\)", body)
if not m:
    problems.append("workflow has no VERSION_CODE formula")
else:
    base = int(m.group(1))
    if base < 10000:
        problems.append("versionCode base %d is below the installed app's 6336" % base)
if "Signing key" not in body or "RE4_KEYSTORE_BASE64" not in body:
    problems.append("workflow does not use the permanent signing key")
if "-Pre4.versionCode=" not in body:
    problems.append("assemble step does not pass the versionCode")
for p in problems:
    print("FAIL:", p)
print("RESULT:", "CI versionCode is upgrade-safe" if not problems else "PROBLEMS FOUND")
sys.exit(0 if not problems else 1)
