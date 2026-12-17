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
