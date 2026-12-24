# VeriVote

An academic digital voting terminal implemented as real Logisim hardware.

## Current milestone

Phase 4 completes **VeriVote** as a modular digital voting terminal. The final circuit is `circuits/final/verivote.circ` (an operator panel wrapping the Phase 3 logic in `terminal_core`). It implements a registered-voter ROM, voted-flag register, three independent 8-bit candidate counters, a seven-state Moore FSM, seven-segment displays, status LEDs, a four-stage audit log, a TAMPER latch and persistent lock until administrative reset. The final panel adds role-gated `user_screen` and `admin_screen` circuits: voters can submit only in USER role, while close and reset are enabled only in ADMIN role. The demo admin PIN is `1010` (binary, decimal 10).

The audit subsystem keeps the required **two-bit event encoding** (`00` empty, `01` accepted, `10` rejected, `11` poll closure) and adds two-bit candidate and rejection-reason context fields in each of the four shift-register stages. The complete terminal is verified using **Logisim-evolution 3.7.2's actual propagation engine** after reloading the saved files from disk: Phase 1 passes 113 assertions, Phase 2 passes 354 assertions, the Phase 3/4 core suite passes **2,580 assertions**, and the final panel suite passes **2,611 assertions**, including RBAC screen switching and permission checks. The Phase 2 regression suite also passes all 354 assertions against the Phase 3 circuit.

The project targets the installed Logisim-evolution 3.7.2 generator API. Java 17+ and a JDK are required for generation and automated verification. Python is not required. The repository is hosted at [saifmht19/verivote-digital-voting-terminal](https://github.com/saifmht19/verivote-digital-voting-terminal).

## Open and demonstrate

Open `circuits/final/verivote.circ` in Logisim-evolution (5.0.0 or 3.7.2), select `main`, and use the poke tool. See [the Phase 3/final demonstration](docs/demo-phase3.md) for the input sequence, expected audit fields and TAMPER demonstration. Screenshots are in `screenshots/`. Earlier milestones remain available in `circuits/phase1/`, `circuits/phase2/` and their demonstration docs ([Phase 1](docs/demo.md), [Phase 2](docs/demo-phase2.md)).

The launcher defaults to the final circuit; use `-Phase 3`, `-Phase 2` or `-Phase 1` for an earlier milestone:

```powershell
./scripts/open.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
```

- `ID`: 4 bits. IDs 0–7 are registered; 8–15 are unregistered.
- `CANDIDATE`: 00 = A, 01 = B, 10 = C. 11 is rejected with reason 11.
- `CLK`: manually change 0 → 1 → 0 for one clock pulse.
- `SUBMIT`: raise before a clock pulse to request a vote. Lower it and pulse once before the next request.
- `CLOSE`: ADMIN only. Immediately blocks acceptance; one clock pulse enters LOCKED and the next records the closure event. Normal closure does not set TAMPER.
- `RESET`: active-high administrative reset. Works only while ADMIN role is active. Clears FSM, counters, voted flags, TAMPER and all audit stages.
- Outputs: three 8-bit counts, 16 voted flags, FSM_STATE, READY/VALID/INVALID/LOCKED/ACCEPT/TAMPER, four 2-bit audit event entries plus candidate and reason fields (`AUDIT_CAND_0..3`, `AUDIT_REASON_0..3`), and seven segment signals for each candidate. Physical LEDs in `main` mirror status and audit event bits.

The audit encoding is: event `00` empty, `01` accepted, `10` rejected, `11` closure; candidate `00` A, `01` B, `10` C, `11` invalid/none; reason `00` none, `01` unregistered, `10` already voted, `11` invalid candidate. TAMPER latches on `SUBMIT` with `CLOSE`, `SUBMIT` while locked, or illegal FSM state 7, and forces LOCKED until RESET.

## Role-based screens

In `main`, the USER and ADMIN screen indicators are driven by the role register. Enter PIN `1010`, pulse `ADMIN_LOGIN` once, then release it to switch into ADMIN; `ADMIN_LOGOUT` returns to USER. `USER_SCREEN_VISIBLE` and `ADMIN_SCREEN_VISIBLE` show the active page. In USER role, votes can be submitted and `CLOSE`/`RESET` are blocked. In ADMIN role, `CLOSE` and `RESET` are enabled and voting is blocked. For circuit details, open `user_screen`, `admin_screen`, and `role_access` in the project tree. Logisim's project editor lists all circuits; the role logic controls the simulated screen outputs and actions.

See [the RBAC test walkthrough](docs/demo-rbac.md) for exact poke-tool steps and expected indicators.

## Reproduce

From PowerShell with Java/Javac on PATH (or after adding a JDK to PATH):

```powershell
./scripts/verify.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/verify-phase2.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/generate-phase3.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/generate-final.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/verify-phase3.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/verify-all.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
```

`verify-phase3.ps1` covers all 16 IDs × 3 candidates, duplicates, unregistered IDs, invalid candidates, closure from every reachable state, reset, held/repeated/simultaneous inputs, display digits, audit shift-register ordering, TAMPER/persistent lock, and the standalone 8-bit counter 255→0 wrap boundary. `verify-all.ps1` runs Phase 1, Phase 2, Phase 2 regression on Phase 3, Phase 3/4, and the final panel engine suite. Verification tests the saved deliverables without regenerating them. Generation uses Logisim's own component factories and file serializer, avoiding invented component attributes or port positions. Build artifacts are ignored by Git. See [verification evidence](docs/testing.md), [Phase 3 architecture](docs/architecture-phase3.md), [circuit block diagrams](docs/block-diagrams.md), [FSM](docs/fsm.md), [limitations](docs/limitations.md) and [viva notes](docs/viva.md).

## Files

- `circuits/final/verivote.circ`: final deliverable circuit.
- `circuits/phase3/verivote.circ`: saved Phase 3 milestone circuit.
- `circuits/phase2/verivote.circ`, `circuits/phase1/verivote.circ`: earlier milestone circuits.
- `src/generator/Build.java`, `src/generator/BuildPhase2.java`, `src/generator/BuildPhase3.java`: reproducible hardware generators, including role screens in the final panel.
- `tests/Verify.java`, `tests/VerifyPhase2.java`, `tests/VerifyPhase3.java`: real circuit integration tests.
- `scripts/`: generation, verification, launcher and all-suite commands.
- `docs/`: architecture, block diagrams, FSM, demo, test evidence, limitations and viva notes.
- `screenshots/`: saved screenshots of the working final circuit.

## Original project prompt (verbatim)

The following is the full prompt supplied for the project. It is preserved as source material; the current implementation status is described above.

<details>
<summary>Expand the original prompt</summary>
# Project: VeriVote — AI-Assisted Digital Voting Terminal

You are the lead hardware-design engineer, digital logic engineer, Python developer and verification engineer responsible for developing this project.

## 1. Project objective

Build a complete, functional digital voting terminal called **VeriVote**.

The project is based on an academic report titled:

"VeriVote: A Tamper-Evident Digital Voting Terminal with Audit Logging and One-Voter-One-Vote Enforcement."

The primary implementation environment is Logisim-evolution 5.0.0.

This is an Applied Digital Logic Design and Computer Organization project. It must demonstrate actual digital logic concepts, not merely simulate voting through a Python or web application.

The final deliverable must include a working `.circ` file that opens and runs in Logisim-evolution.

## 2. Core specifications

Implement the following architecture:

### Voter authentication
- 4-bit voter identifier.
- 16 × 1 registered-voter ROM.
- 16-bit voted-flag register.
- Eligibility condition: ROM[ID] AND NOT VOTED[ID].
- Reject unregistered voters.
- Reject voters who have already voted.

### Vote counting
- Three independent 8-bit counters.
- Candidates A, B and C.
- Exactly one counter increments for every accepted vote.
- No counter changes for rejected votes.

### Control unit
Implement a Moore finite-state machine with these states:

- IDLE
- CHECK
- VALID
- VOTE
- COUNT
- INVALID
- LOCKED

Use a proper state register, next-state logic and Moore output logic.

### Audit subsystem
- Four-stage shift register.
- Two-bit event encoding.
- Record accepted votes and candidate selection.
- Record invalid attempts.
- Record poll closure.
- Expose the latest events through LEDs.

### Other components
- Seven-segment displays.
- READY, VALID, INVALID, LOCKED and TAMPER indicators.
- Clock input.
- CLOSE control.
- Administrative RESET control.

## 3. Development philosophy

I do NOT want the entire project implemented in one massive operation.

Develop the project in four substantial phases.

Every phase must produce a working, independently demonstrable result.

Do not divide the work into excessively small phases that produce no meaningful functionality.

Do not proceed to the next phase until the current phase is complete, tested, documented and committed.

## 4. Development phases

### PHASE 1 — Functional Voting Terminal

Build a complete minimum viable voting terminal.

Implement:
- Voter ID input.
- Registered-voter verification.
- One-voter-one-vote enforcement.
- Voted flags.
- Three candidate counters.
- Candidate selection.
- Duplicate-vote rejection.
- Invalid-ID rejection.
- Poll closure.
- Reset.
- Basic status indication.

Acceptance tests:
1. A registered voter can vote.
2. The correct candidate counter increments.
3. The same voter cannot vote twice.
4. An unregistered voter is rejected.
5. Different voters can vote independently.
6. Closing the poll prevents further votes.
7. Reset restores the initial state.

Deliver a functional Logisim circuit and a clear demonstration procedure.

### PHASE 2 — Complete Hardware Architecture

Refactor and extend the working circuit into the intended modular architecture.

Create these subcircuits:

- voter_auth
- vote_counter
- control_fsm
- display_driver
- audit_log
- main

Implement the proper Moore FSM, ROM, decoder, registers, three 8-bit counters and seven-segment displays.

All modules must be interconnected through clearly defined inputs and outputs.

Acceptance tests:
- All FSM transitions work.
- Only eligible voters reach the voting state.
- Only one counter increments per accepted vote.
- Displays match the actual counter values.
- LOCKED state cannot accept votes.
- RESET restores the initial state.

Deliver a complete, modular Logisim project.

### PHASE 3 — Audit Logging and Tamper Detection

Implement the complete audit subsystem.

Requirements:
- Two-bit event encoding.
- Four-stage shift register.
- Accepted-vote event recording.
- Candidate-specific event recording.
- Invalid-ID event recording.
- Poll-closure event recording.
- Status LEDs.
- TAMPER indicator.
- Persistent lock until administrative reset.

Make the audit information observable during a live demonstration.

Be technically precise: a volatile shift register provides a visible recent-event record, but does not independently guarantee protection against deliberate hardware tampering. Document this limitation.

Deliver a complete VeriVote terminal with all major features operational.

### PHASE 4 — Testing, Hardening and Final Delivery

Perform comprehensive verification.

Test:
- All 16 voter identifiers.
- All three candidates.
- Duplicate voting.
- Unregistered identifiers.
- Poll closure.
- Reset.
- Invalid state transitions.
- Counter boundaries.
- Simultaneous or repeated input conditions.
- Audit-register correctness.

Create automated test tooling where practical.

Validate the actual circuit in Logisim-evolution. Do not claim that the circuit passed GUI simulation simply because a Python model passed.

Prepare:
- README.md
- Architecture documentation.
- FSM state diagram.
- Circuit block diagrams.
- Test results.
- Demonstration instructions.
- Known limitations.
- Viva preparation notes.
- Screenshots of the working circuit.

Deliver a clean, reproducible repository.

## 5. Technical implementation strategy

You may use Python to generate Logisim `.circ` files programmatically.

You may create Python scripts for:
- Circuit generation.
- XML structure validation.
- Test-vector generation.
- Logical reference-model verification.
- Automated consistency checks.

However:

1. The actual hardware design must exist in Logisim-evolution.
2. Do not replace the circuit with a software-only voting application.
3. Verify the Logisim file format and component attributes against the installed version.
4. Do not invent unsupported Logisim components or XML attributes.
5. Keep the circuit readable and modular.
6. Prefer reliable, understandable designs over unnecessarily complicated implementations.

Use AI tools and automation wherever they improve development speed and reliability.

## 6. Repository structure

Maintain a clean structure similar to:

verivote-digital-voting-terminal/
│
├── README.md
├── docs/
│   ├── architecture.md
│   ├── fsm.md
│   ├── testing.md
│   └── limitations.md
│
├── circuits/
│   ├── phase1/
│   ├── phase2/
│   ├── phase3/
│   └── final/
│
├── src/
│   ├── generator/
│   ├── reference_model/
│   └── verification/
│
├── tests/
│
├── scripts/
│
├── screenshots/
│
└── CHANGELOG.md

Adjust this structure if a better engineering organization is justified.

Keep working milestone versions rather than overwriting the only working circuit.

## 7. GitHub workflow

Repository: saifmht19/verivote-digital-voting-terminal

Use Git properly.

- Commit after every completed phase.
- Use meaningful commit messages.
- Tag completed milestones.
- Keep the main branch stable.
- Never commit generated temporary files or unnecessary dependencies.
- Update README and CHANGELOG at every milestone.

## 8. Working with the student

I am a third-semester Computer Science student.

I want AI to perform most implementation and repetitive engineering work, but I also need to understand what is being built.

For each phase:

1. Explain the overall objective in simple language.
2. Implement the complete phase.
3. Run available tests.
4. Identify any tests that require manual Logisim verification.
5. Fix discovered problems.
6. Explain the major components and design decisions.
7. Provide a demonstration script.
8. Update documentation.
9. Commit the completed phase.
10. Summarize what was accomplished and what comes next.

Do not overwhelm me with lengthy explanations during implementation. Give me the important concepts and explain details when I ask.

Never claim that a feature works unless it has actually been verified.

## 9. Current task — START PHASE 1 ONLY

First inspect the repository and available development environment.

Determine:
- Whether Logisim-evolution 5.0.0 is installed.
- Whether Python is available.
- Whether the repository is empty.
- What tools are available for validating `.circ` files.

Then design and implement Phase 1.

Do not implement Phases 2, 3 or 4 yet.

Do not stop after writing an architecture document or a collection of placeholder files.

I expect a functional first milestone, not just a plan.

If an important technical issue blocks progress, explain it and propose a solution rather than silently making assumptions.

At the end, provide:
- Files created.
- Features implemented.
- Tests executed and their results.
- How to open and demonstrate the circuit.
- Known limitations.
- Git commit and milestone status.
- What Phase 2 will add.

**Wait for my explicit approval before starting Phase 2.**
</details>

Regenerate the final operator panel with scripts/generate-final.ps1 -LogisimJar <jar-path>. Open terminal_core in the circuit tree for internal circuitry. The original phase snapshots remain unchanged.



## Automatic clock and Submit button
The final panel includes AUTO_MODE (0 manual, 1 automatic), a real oscillator, CAST momentary button, and a manual submit toggle. Use 8 Hz simulator ticks for four complete clock cycles per second. Hold CAST until READY goes off, then release. Keep the manual submit toggle low in automatic mode. Follow [automatic/manual testing](docs/demo-automatic.md). Change clock mode only with both sources low. The final suite passes 2,611 assertions, including actual oscillator stepping, button press/release state tests, and RBAC screen permission checks.

