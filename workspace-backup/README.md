# Workspace Backup (Outside CE4-fork)

Snapshot of local AndroidHarness workspace files that lived outside the `CE4-fork` git tree when taking a break from RE4 work:

- `AGENTS.md` — project agent guide
- `.harness/memory.md` and `.harness/memory/` — long-term handoff notes
- `.harness/analysis/` — regression checks and research scripts (without `__pycache__` or compiled `javaclasses`)
- `.harness/*.py`, `.harness/*.md`, `.harness/*.txt` — loose helper scripts and ledgers
- `.harness/backups/`, `.harness/cleanup-backup/`, `.harness/screenshots/`, `.harness/attachments/` — saved patches, screenshots, and logs

Game ISOs (`Resident Evil 4 (USA) (Disc 1/2)`) and `Rnd_April_11_B/` were excluded.

## Restore

Copy the contents of `workspace-backup/` back into your workspace root next to a fresh clone of `CE4-fork` (`true-randomizer` branch).
