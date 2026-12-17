# Changelog

## Phase 4 / Phase 3 - 2026-12-17

- Added Phase 3 audit context: each four-stage audit record stores a 2-bit event code (`00` empty, `01` accepted, `10` rejected, `11` closure), a 2-bit candidate tag and a 2-bit rejection reason.
- Added rejection-reason encoding: `01` unregistered ID, `10` already voted, `11` invalid candidate.
- Exposed `REGISTERED` from `voter_auth` and raw `SUBMIT` into `control_fsm`.
- Added a `TAMPER` latch in `control_fsm` set by `SUBMIT` with `CLOSE`, `SUBMIT` while locked, or illegal FSM state 7; persistent `LOCKED` until administrative `RESET`.
- Added top-level outputs `TAMPER`, `AUDIT_CAND_0..3` and `AUDIT_REASON_0..3`, plus physical status and audit-event LED components in `main`.
- Added `BuildPhase3.java`, `generate-phase3.ps1`, `VerifyPhase3.java`, `verify-phase3.ps1`, and `verify-all.ps1`.
- Final circuit saved as `circuits/final/verivote.circ` (byte-identical to `circuits/phase3/verivote.circ`).
- Comprehensive Phase 3/4 verification covers all 16 IDs x 3 candidates, duplicate/unregistered/invalid-candidate rejections, audit shift ordering, TAMPER/persistent lock, closure from every reachable state, reset, repeated/held/simultaneous inputs, display digits, directly forced illegal FSM state 7, and standalone 8-bit counter wrap (2,580 assertions). Phase 2 regression suite also passes 354 assertions on the Phase 3 circuit.
- Added Phase 3 architecture, block diagrams, FSM, demo, limitations, verification evidence and viva documentation, and GUI screenshots.
- Updated `VerifyPhase2.java` to accept an optional circuit path so the Phase 2 regression suite can run against the Phase 3 circuit.

## Phase 2 - 2026-12-16

- Added `voter_auth`, `vote_counter`, `control_fsm`, `display_driver`, `audit_log` and `main` circuits.
- Added a seven-state Moore FSM, registered-voter ROM, voted flags, three candidate counters, seven-segment displays and a four-entry event log.
- Added Phase 2 generation and integration verification scripts; the saved circuit passes 354 assertions in Logisim-evolution 3.7.2.
- Updated project documentation to describe both milestones. Manual GUI acceptance remains pending.

## Repository publishing

- Published Phase 1 commits and the `phase1-engine-tested` tag to GitHub.
- Added `scripts/open.ps1` to launch the saved circuit using a supplied Logisim JAR path.
- Updated README links and launch instructions.

## Phase 1 - 2026-12-16

- Created the local repository, with no remote configured.
- Targeted installed Logisim-evolution 3.7.2 with owner approval.
- Added hardware voting circuit, per-ID voted flags, three eight-bit counters, input rejection, submit rearming, poll closure and reset.
- Added generation via native Logisim factories and automated tests of the saved circuit using the real propagation engine.
- Added reproducible PowerShell scripts and demonstration documentation.
- Phase 1 engine verification passed; manual GUI acceptance remains pending.

## Operator panel revision
- Moved final integration circuitry into terminal_core; main now groups voter controls, live totals, status LEDs, audit history and diagnostic signals.
- Added generate-final.ps1 and independent final-panel verification.
- All suites passed: 113 / 354 / 354 regression / 2555 Phase 3 / 2555 final assertions.


## Automatic/manual control and layout cleanup
- Added selectable oscillator/manual clock routing in panel_controls and a momentary CAST button.
- Kept manual submit override for stepping demonstrations; documented safe clock switching and 8 Hz ticks.
- Replaced overlapping panel labels with spaced captions, decimal totals and audit columns; moved service wiring below operator controls.
- Added automatic-clock/button regressions; final passes 2600 assertions.

