"""RETIRED — superseded by the all-room dealer checks.

This script called the removed EnemyShuffle.deal() API and asserted an old rule
that only id/type/flag may change. The current dealer also deals hp and set,
uses the generated EnemyRooms table, and protects story fields.

Use instead, from the workspace root:

    python3 .harness/analysis/run_all_lists.py
    python3 .harness/analysis/check_special_fields.py
    python3 .harness/analysis/stress_all_on.py
"""
import sys


def main():
    print(__doc__)
    return 0


if __name__ == "__main__":
    sys.exit(main())
