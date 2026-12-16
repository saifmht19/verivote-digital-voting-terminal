# Changelog

## Repository publishing

- Published Phase 1 commits and the `phase1-engine-tested` tag to GitHub.
- Added `scripts/open.ps1` to launch the saved circuit using a supplied Logisim JAR path.
- Updated README links and launch instructions.

## Phase 1 — 2026-12-16

- Created the local repository, with no remote configured.
- Targeted installed Logisim-evolution 3.7.2 with owner approval.
- Added hardware voting circuit, per-ID voted flags, three eight-bit counters, input rejection, submit rearming, poll closure and reset.
- Added generation via native Logisim factories and automated tests of the saved circuit using the real propagation engine.
- Added reproducible PowerShell scripts and demonstration documentation.
- Manual GUI acceptance remains pending; Phase 2 has not started.
