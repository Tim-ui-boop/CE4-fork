#!/usr/bin/env python3
"""Merchant save/revisit coverage now lives in the behavioral mode-audit harness.

The old test asserted the removed seed-marker/static-latch implementation. Run the real
stock ingestion, saved-array, revisit, Full Shop and OFF checks instead of checking names.
"""
import os
from pathlib import Path
import subprocess
import sys

env = os.environ.copy()
prepared = Path(".harness/current-mode-audit-prepared4/tree")
if prepared.is_dir() and "RE4_AUDIT_TREE" not in env:
    env["RE4_AUDIT_TREE"] = str(prepared.resolve())
result = subprocess.run([sys.executable, ".harness/analysis/check_current_mode_audit.py"], env=env)
raise SystemExit(result.returncode)
