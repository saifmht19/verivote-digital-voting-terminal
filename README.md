# VeriVote

An academic digital voting terminal implemented as real Logisim hardware.

## Current milestone

Phase 2 implements a modular voting terminal with a registered-voter ROM, voted-flag register, three candidate counters, a seven-state Moore FSM, seven-segment displays and a four-entry event log. Both saved milestones are tested using **Logisim-evolution 3.7.2's actual propagation engine**, after reloading them from disk. Phase 2 passes 354 assertions; Phase 1 passes 113. Manual GUI demonstration remains pending; no GUI simulation pass is claimed.

The project targets **3.7.2**, approved by the owner in place of the brief's 5.0.0 requirement. Java 17 and a JDK are used for generation and automated verification. Python is not required. The repository is hosted at [saifmht19/verivote-digital-voting-terminal](https://github.com/saifmht19/verivote-digital-voting-terminal).

## Open and demonstrate

Open `circuits/phase2/verivote.circ` in Logisim-evolution 3.7.2 and select `main`. See [the Phase 2 demonstration](docs/demo-phase2.md) for the input sequence and expected outputs. The Phase 1 circuit and sequence remain available in `circuits/phase1/` and [docs/demo.md](docs/demo.md).

The launcher defaults to Phase 2; add `-Phase 1` to open the earlier milestone. Launch it from PowerShell:

```powershell
./scripts/open.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
```

- `ID`: 4 bits. IDs 0–7 are registered; 8–15 are unregistered.
- `CANDIDATE`: 00 = A, 01 = B, 10 = C. 11 is rejected.
- `CLK`: manually change 0 → 1 → 0 for one clock pulse.
- `SUBMIT`: raise before a clock pulse to request a vote. Lower it and pulse once before the next request.
- `CLOSE`: immediately blocks acceptance; one clock pulse latches closure until reset.
- `RESET`: active-high administrative reset. Clear it before voting.
- Outputs: three 8-bit counts, 16 voted flags, FSM_STATE, READY/VALID/INVALID/LOCKED, four 2-bit audit entries and seven segment signals for each candidate.

In Phase 2, VALID, INVALID and ACCEPT are one-state Moore outputs. READY is high only while the FSM is idle and CLOSE is low. Reset before the first demonstration.

## Reproduce

From PowerShell with Java/Javac on PATH:

```powershell
./scripts/verify.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/verify-phase2.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/generate-phase2.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/verify-phase2.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/generate.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/verify.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
```

Verification tests the saved deliverable without regenerating it. Generation uses Logisim's own component factories and file serializer, avoiding invented component attributes or port positions. Build artifacts are ignored by Git. See [verification evidence](docs/testing.md) and [Phase 2 architecture](docs/architecture-phase2.md).

## Files

- `circuits/phase2/verivote.circ`: current modular hardware circuit.
- `circuits/phase1/verivote.circ`: Phase 1 circuit.
- `src/generator/Build.java`, `src/generator/BuildPhase2.java`: reproducible hardware generators.
- `tests/Verify.java`, `tests/VerifyPhase2.java`: real circuit integration tests.
- `scripts/`: generation and test commands.
- `docs/`: architecture, demo, test evidence and limitations.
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