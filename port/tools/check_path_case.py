#!/usr/bin/env python3
"""Fail when two tracked paths differ only in letter case.

Android shared storage (exFAT) and Windows checkouts fold case, so the tracked
paths `src/Tools/x.cpp` and `src/tools/x.cpp` resolve to ONE file there. The
checkout then silently keeps only one of the two, and whole_prepare.py stops
with "module plan and sources disagree".

Every repository path must therefore stay unique regardless of case. Run this
before pushing; the Android build runs it too.

Usage: python3 port/tools/check_path_case.py [--repo DIR]
"""

from __future__ import annotations

import argparse
import subprocess
import sys
from collections import defaultdict
from pathlib import Path


def tracked_paths(repo: Path) -> list[str]:
    result = subprocess.run(
        ["git", "-C", str(repo), "-c", "core.quotepath=false", "ls-files", "-z"],
        check=True,
        capture_output=True,
        text=True,
    )
    return [path for path in result.stdout.split("\0") if path]


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument(
        "--repo",
        type=Path,
        default=Path(__file__).resolve().parents[2],
        help="repository to check (default: the checkout holding this script)",
    )
    args = parser.parse_args()

    try:
        paths = tracked_paths(args.repo)
    except (OSError, subprocess.CalledProcessError) as error:
        print(f"check_path_case: cannot read the git index: {error}", file=sys.stderr)
        return 2

    # Files and every directory above them: two folders whose names differ only
    # in case merge into one directory even when their file names do not clash.
    entries: dict[str, None] = {}
    for path in paths:
        parts = path.split("/")
        for index in range(1, len(parts) + 1):
            entries["/".join(parts[:index])] = None

    groups: dict[str, list[str]] = defaultdict(list)
    for entry in entries:
        groups[entry.lower()].append(entry)

    clashes = sorted(sorted(group) for group in groups.values() if len(group) > 1)
    for clash in clashes:
        print("case clash: " + " <-> ".join(clash))
    if clashes:
        print(
            f"\n{len(clashes)} path(s) collide on a case-insensitive filesystem. "
            "Rename one side so every tracked path is unique regardless of case."
        )
        return 1

    print(f"check_path_case: {len(groups)} tracked paths, no case clashes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
