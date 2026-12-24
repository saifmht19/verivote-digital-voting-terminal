# Verification evidence

Date: 2026-12-17. Engine runtime: Logisim-evolution 3.7.2 (`logisim-evolution-3.7.2-all.jar`) driven by OpenJDK 25.0.4 (JetBrains Runtime bundled with Android Studio) because no JDK was on PATH. Python is not required.

Every suite reloads the saved `.circ` deliverable from disk, checks that all subcircuits exist and have no bus-width incompatibilities, drives the real top-level `Pin` components, advances Logisim's propagation engine, checks for oscillation, and reads actual output values.

## Phase 3 / Phase 4

Command:

```powershell
./scripts/generate-phase3.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/verify-phase3.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
```

Result: **PASS: 2,580 Phase 3/4 assertions against reloaded Logisim-evolution 3.7.2 circuit.**

| Case | Result |
| --- | --- |
| Six modules present, no bus-width incompatibilities, no oscillation | Passed |
| Two-bit event encoding + candidate/rejection-reason context for accepted votes A/B/C | Passed |
| Rejection reasons: unregistered (`01`), already voted (`10`), invalid candidate (`11`) | Passed |
| Rejection priority and retained submitted candidate tags | Passed |
| Four-stage shift order and oldest-entry drop after overflow | Passed |
| Closure event recorded once (`11`, candidate `11`, reason `00`) | Passed |
| TAMPER latch: SUBMIT+CLOSE, submit while locked, directly forced illegal FSM encoding 7 | Passed |
| LOCKED persists after CLOSE/SUBMIT fall; cleared only by RESET | Passed |
| Reset clears FSM, counters, voted flags, TAMPER and all audit event/candidate/reason stages | Passed |
| All 16 IDs × 3 candidates (48 combinations) with flags, counters, audit fields and displays | Passed |
| Mixed-candidate votes for all 8 registered IDs; duplicate and unregistered replay sweeps | Passed |
| Candidate code `11` rejected for every registered voter without consuming eligibility | Passed |
| Closure from every reachable state 0–5, closure priority over submissions | Passed |
| Reset from every reachable state and from a tampered lock | Passed |
| Held SUBMIT, changed ID/candidate while busy, repeated clocks after completion | Passed |
| Simultaneous SUBMIT+CLOSE in VALID; no vote counted, TAMPER latches | Passed |
| Display digits 0, 1, 2, 3 and 8 checked against actual segment patterns | Passed |
| Maximum eight valid votes; ninth/duplicate/unregistered attempts rejected | Passed |
| Standalone `vote_counter` 8-bit boundary: 255→0 wrap, candidate selection, hold, reset | Passed |
| Manual phase-2 regression suite driven against Phase 3 circuit | Passed (354 assertions) |

Additional Phase 2 backward-compatibility run:

```powershell
& java '-Djava.util.prefs.PreferencesFactory=verivote.test.InMemoryPreferencesFactory' -cp "build;$jarPath" VerifyPhase2 circuits/phase3/verivote.circ
```

Result: **PASS: 354 Phase 2 assertions against reloaded Logisim-evolution 3.7.2 circuits.** This confirms the Phase 3 additions preserve the Phase 2 voting interface and behaviour.

## Phase 2

Command:

```powershell
./scripts/verify-phase2.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
```

Result: **PASS: 354 Phase 2 assertions against reloaded Logisim-evolution 3.7.2 circuits.** The Phase 2 saved circuit remains unchanged as the historical milestone; the same test also passes on `circuits/phase3/verivote.circ`.

| Case | Result |
| --- | --- |
| All six subcircuits present and width-compatible | Passed |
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

The test loads `circuits/phase1/verivote.circ` through Logisim's loader, drives real input pins, advances its propagation engine, and checks real output values. Unknown/error output values fail numeric comparisons. Oscillation and bus-width incompatibilities are also checked. This is circuit simulation evidence, not a reference-model-only result.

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

During verification, duplicate register/output labels caused Logisim to rename a pin on reload. Register labels now have an `R_` prefix; the saved circuit was regenerated and all checks rerun successfully.

## Manual / GUI evidence

See `screenshots/` for saved views of the working circuit and `docs/demo-phase3.md` for the manual poke-tool sequence. Automated engine verification and manual GUI observation are reported separately; no assertion in the counts above depends on a human clicking the GUI.

## Final panel and RBAC revision

The final circuit contains a separate `terminal_core`, `role_access`, `user_screen`, and `admin_screen`. The final-panel suite reloads `circuits/final/verivote.circ` and passes **2,611 assertions**. It covers user/admin mode switching, accepted and rejected admin PIN attempts, screen visibility, blocked user close/reset requests, permitted admin close/reset, normal vote/audit paths, and automatic/manual panel controls. The Phase 3 core retains its separate comprehensive **2,580-assertion** suite; the final role-gated circuit is not treated as byte-identical to the Phase 3 milestone.

| Final-panel case | Result |
| --- | --- |
| User role enables `user_screen`, hides `admin_screen`, and permits voting | Passed |
| Correct PIN `1010` activates admin role; logout returns to user role | Passed |
| Incorrect PIN leaves admin actions disabled and raises `LOGIN_DENIED` | Passed |
| `CLOSE` and `RESET` gates are inactive in user role and active in admin role | Passed |
| Admin close locks the poll; admin reset clears the lock | Passed |
| Final user vote, duplicate/unregistered/invalid-candidate and count/display paths | Passed |
| Automatic clock and held submit produce one vote; manual mode isolates the oscillator | Passed |


## Automatic panel controls

The final-panel tests step the real Clock component, set the Button instance's pressed/released state, verify manual isolation, one count for a held press, and a second accepted vote after release. This is engine verification, not a completed GUI click demonstration.

