# VeriVote

An academic digital voting terminal implemented as real Logisim hardware.

## Current milestone

Phase 1 implements voting, duplicate rejection, poll closure, reset and basic status outputs. The saved circuit is tested using **Logisim-evolution 3.7.2's actual propagation engine**, after reloading it from disk. GUI demonstration remains a manual check; no GUI simulation pass is claimed.

The project targets **3.7.2**, approved by the owner in place of the brief's 5.0.0 requirement. Java 17 and a JDK are used for generation and automated verification. Python is not required. The repository is hosted at [saifmht19/verivote-digital-voting-terminal](https://github.com/saifmht19/verivote-digital-voting-terminal).

## Open and demonstrate

Open `circuits/phase1/verivote.circ` in Logisim-evolution 3.7.2 and select `main`. Use the poke tool on the input pins near the top. See [the demonstration](docs/demo.md) for the exact sequence.

Alternatively, launch it from PowerShell:

```powershell
./scripts/open.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
```

- `ID`: 4 bits. IDs 0–7 are registered; 8–15 are unregistered.
- `CANDIDATE`: 00 = A, 01 = B, 10 = C. 11 is rejected.
- `CLK`: manually change 0 → 1 → 0 for one clock pulse.
- `SUBMIT`: raise before a clock pulse to request a vote. Lower it and pulse once before the next request.
- `CLOSE`: immediately blocks acceptance; one clock pulse latches closure until reset.
- `RESET`: active-high administrative reset. Clear it before voting.
- Outputs: three 8-bit counts, 16 voted flags, READY, VALID, INVALID and LOCKED.

VALID and INVALID retain the result of the last processed request. READY means the poll is open, not that the selected voter is eligible. Reset before the first demonstration.

## Reproduce

From PowerShell with Java/Javac on PATH:

```powershell
./scripts/verify.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/generate.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
./scripts/verify.ps1 -LogisimJar 'C:\path\to\logisim-evolution-3.7.2-all.jar'
```

Verification tests the saved deliverable without regenerating it. Generation uses Logisim's own component factories and file serializer, avoiding invented component attributes or port positions. Build artifacts are ignored by Git.

## Files

- `circuits/phase1/verivote.circ`: working hardware circuit.
- `src/generator/Build.java`: reproducible hardware generator.
- `tests/Verify.java`: real circuit integration tests.
- `scripts/`: generation and test commands.
- `docs/`: architecture, demo, test evidence and limitations.

Phase 2 is not started. It will introduce the requested modular subcircuits, a seven-state Moore FSM, registered-voter ROM, consolidated voted-flag register and seven-segment displays. It requires explicit approval.
