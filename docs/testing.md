# Verification evidence

Date: 2026-12-16. Runtime: OpenJDK 17.0.19; Logisim-evolution 3.7.2.

## Phase 2

Command:

```powershell
./scripts/verify-phase2.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
```

Result: **PASS: 354 Phase 2 assertions against reloaded Logisim-evolution 3.7.2 circuits.** The test loads the saved Phase 2 file, checks all six modules for bus-width incompatibilities, then drives the top-level pins through the Logisim propagation engine.

| Case | Result |
| --- | --- |
| All six subcircuits are present and width-compatible | Passed |
| Reset and IDLE self-loop | Passed |
| Registered voter accepted; matching flag and counter set | Passed |
| Duplicate and unregistered voters rejected | Passed |
| Invalid candidate rejected without consuming voter eligibility | Passed |
| Candidate A, B and C counters remain independent | Passed |
| Held SUBMIT cannot create another vote | Passed |
| Displays show 0, 1 and 8 correctly | Passed |
| All registered and unregistered IDs; duplicate sweep | Passed |
| Closure locks the terminal and records one event | Passed |
| Reset clears FSM, counters, flags and audit history | Passed |

Additional review on 2026-12-17 added regression coverage for closure from states 0–5, simultaneous CLOSE/SUBMIT, and a second submission during VALID. Closure previously produced state 7; it now enters LOCKED. Busy requests no longer overwrite sampled inputs.

## Phase 1

Command:

```powershell
./scripts/verify.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
```

Result: **PASS: 113 assertions against reloaded circuit in Logisim-evolution 3.7.2.**

The test loads `circuits/phase1/verivote.circ` through Logisim's loader, drives real input pins, advances its propagation engine, and checks real output values. Unknown/error output values fail numeric comparisons. Oscillation and bus-width incompatibilities are also checked. This is circuit simulation evidence, not a reference-model-only result and not a GUI test.

| Case | Result |
| --- | --- |
| Registered voter accepted, correct counter and flag set | Passed |
| Other counters unchanged | Passed |
| Duplicate voter rejected | Passed |
| Unregistered voter rejected | Passed |
| Independent voters and all candidates | Passed |
| Held submit with changed ID does not create extra vote | Passed |
| Candidate 11 rejected without consuming eligibility | Passed |
| CLOSE and SUBMIT together: closure wins | Passed |
| Closure persists after CLOSE returns low | Passed |
| Administrative reset clears counts, flags and status | Passed |
| All 16 IDs, followed by repeat submissions | Passed |
| Oscillation and incompatible bus widths | None detected |
| Manual GUI interaction and layout inspection | Pending |

During verification, duplicate register/output labels caused Logisim to rename a pin on reload. Register labels now have an `R_` prefix; the saved circuit was regenerated and all checks rerun successfully. The test harness also handles Logisim's null result for absence of width errors.

Phase 4's comprehensive hardening, fault injection and boundary testing are outside this milestone. See `demo.md` for the pending GUI checklist.
