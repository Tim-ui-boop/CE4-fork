#!/usr/bin/env python3
"""Assemble original shot/display hooks and verified motion hunks, without duplication."""
from pathlib import Path
import os
import re
import subprocess

root = Path(".").resolve()
repo = root / "CE4-fork"
base = subprocess.run([
    "git", "-C", str(repo), "show", "97c63931:port/whole/patches/0288-true-weapon-stats-and-gameplay.patch"
], check=True, capture_output=True, text=True).stdout
motion = (Path(os.environ["HARNESS_SCRATCH"]) / "motion-hunks.patch").read_text()
assert motion.startswith("--- a/") and motion.endswith("\n")

# The generated diffs include the baseline's original shot-frame hooks. Keep only
# the other baseline files (damage, inventory display, player starting HP).
# One complete generated block per motion source is the reliable composition rule.
motion_paths = set(re.findall(r"(?m)^--- a/(\S+)$", motion))
parts = re.split(r"(?m)(?=^--- a/)", base)
kept = [parts[0]]
for block in parts[1:]:
    path = block.splitlines()[0].removeprefix("--- a/")
    if path not in motion_paths:
        kept.append(block)
result = "".join(kept) + motion

# Validate unified-diff structure, including final hunk counts and no bare context
# separator before a new file. This catches the exact assembly error in the old handoff.
# GNU patch-added blank lines should be a bare '+', not '+ ' (diff --check).
result = re.sub(r"(?m)^\+[ \t]+$", "+", result)
lines = result.splitlines()
i = 0
seen = []
while i < len(lines):
    line = lines[i]
    if not line.startswith("--- a/"):
        i += 1
        continue
    path = line[6:]
    assert path not in seen, f"duplicate file header: {path}"
    seen.append(path)
    assert lines[i + 1].startswith("+++ b/"), path
    i += 2
    while i < len(lines) and not lines[i].startswith("--- a/"):
        assert lines[i].startswith("@@ -"), f"missing hunk: {path} at {i + 1}: {lines[i]}"
        match = re.match(r"@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@", lines[i])
        assert match, f"bad hunk: {path} at {i + 1}"
        old_count = int(match.group(2) or 1)
        new_count = int(match.group(3) and (match.group(4) or 1))
        i += 1
        old_seen = new_seen = 0
        while i < len(lines) and (old_seen < old_count or new_seen < new_count):
            prefix = lines[i][:1]
            assert prefix in (" ", "+", "-"), (path, i + 1, lines[i])
            if prefix in (" ", "-"):
                old_seen += 1
            if prefix in (" ", "+"):
                new_seen += 1
            i += 1
        assert (old_seen, new_seen) == (old_count, new_count), path

# The source files in this known baseline prepared tree must all have the baseline form.
prepared = Path(os.environ["HARNESS_SCRATCH"]) / "ce4prepare2/tree"
for path in seen:
    assert prepared.joinpath(path).is_file(), path
    original = prepared.joinpath(path).read_text()
    # The cached prepared tree predates this uncommitted motion implementation.
    assert "randomizerWeaponMotionFinished" not in original, path

out = repo / "port/whole/patches/0288-true-weapon-stats-and-gameplay.patch"
out.write_text(result)
print(f"Assembled {len(seen)} source files with complete, unique, counted hunks")
