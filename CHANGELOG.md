# Changelog

## Phase 2 — 2026-12-16

- Added `voter_auth`, `vote_counter`, `control_fsm`, `display_driver`, `audit_log` and `main` circuits.
- Added a seven-state Moore FSM, registered-voter ROM, voted flags, three candidate counters, seven-segment displays and a four-entry event log.
- Added Phase 2 generation and integration verification scripts; the saved circuit passes 298 assertions in Logisim-evolution 3.7.2.
- Updated project documentation to describe both milestones. Manual GUI acceptance remains pending.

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
- Phase 1 engine verification passed; manual GUI acceptance remains pending.
