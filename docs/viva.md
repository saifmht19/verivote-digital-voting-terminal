# Viva preparation notes

These notes summarise the design decisions and evidence you should be ready to explain.

## Architecture questions

**What are the six subcircuits and their roles?**
`voter_auth` stores the 16×1 registration ROM and 16-bit voted-flag register, and computes `REGISTERED` and `ELIGIBLE`. `vote_counter` holds three independent 8-bit counters and selects one from the 2-bit candidate code. `control_fsm` is the seven-state registered Moore machine plus the TAMPER latch. `display_driver` is a BCD-to-seven-segment decoder fed by each counter's low nibble. `audit_log` is the four-stage event/context shift register. `main` samples inputs on a fresh request, routes signals between modules, and exposes pins, displays and indicator LEDs.

**Why seven states?**
IDLE (0), CHECK (1), VALID (2), VOTE (3), COUNT (4), INVALID (5) and LOCKED (6). A valid request takes one clock per state through CHECK→VALID→VOTE→COUNT→IDLE; a rejected request takes CHECK→INVALID→IDLE. State 7 is unused and treated as tampering.

**How is one-voter-one-vote enforced?**
The ROM marks IDs 0–7 as registered in the demonstration configuration. A 16-bit register stores one voted flag per ID. Eligibility is `REGISTERED AND NOT VOTED[ID]`; the flag is set only by `VOTE_ACCEPT` (from the VOTE state with CLOSE and RESET low). A duplicate or unregistered ID takes the INVALID branch and never sets a flag or increments a counter.

**Why can a held SUBMIT not create multiple votes?**
A register `HELD` remembers SUBMIT from the previous clock. `REQUEST = SUBMIT AND NOT HELD AND READY AND NOT RESET`, so a request only occurs on a fresh rising request level while IDLE and open. `SUBMIT` must go low for a clock edge to rearm. ID and candidate are captured into holding registers on that request edge, so changing inputs while busy does not redirect the in-flight vote.

**How does the display work and why only one digit?**
Each counter's low 4 bits go through a BCD-to-seven-segment decoder and a seven-segment display. With only eight eligible voters, a candidate's normal total is 0–8, so a single digit is enough. The 8-bit counter can wrap modulo 256 if exercised directly, but normal operation cannot reach 256 votes before reset.

## Audit and tamper questions

**Does the design keep the two-bit event encoding?**
Yes. `AUDIT_0..3` are two-bit event codes: `00` empty, `01` accepted, `10` rejected, `11` closure. Candidate-specific and invalid-reason detail is carried in parallel two-bit context fields (`AUDIT_CAND_n` and `AUDIT_REASON_n`) inside the same four-stage shift register. Each stage stores six bits `{reason, candidate, event}`. A single two-bit symbol alone cannot represent empty + three candidates + invalid reasons + closure, so the extra context fields resolve that ambiguity without breaking the two-bit event code requirement.

**When is each audit event recorded?**
An accepted vote is shifted on the edge that leaves VOTE for COUNT; a rejection is shifted on the edge that leaves INVALID for IDLE; closure is shifted once during the first LOCKED interval after entry. `EVENT_ENABLE` gates the shift register; newer events enter stage 0 and older events move towards stage 3, dropping off after four events.

**What triggers TAMPER, and why is LOCKED persistent?**
`TAMPER` latches when `SUBMIT` is asserted with `CLOSE`, when `SUBMIT` is asserted while already in LOCKED (state 6), or when the illegal state encoding 7 appears. A TAMPER register retains the flag; `LOCKED_NEXT` includes `TAMPER`, so the machine stays in LOCKED until administrative RESET. Normal closure without a submission attempt does not set TAMPER.

**What are the limitations of the audit subsystem?**
The audit log is a volatile shift register. It is a visible recent-event record, not cryptographic or persistent tamper-evidence. Someone with access to the simulator/file can edit state, ROM or components, and RESET itself is unauthenticated. Historical events older than four entries are lost. A determined hardware attacker is outside the model; the design only detects defined input anomalies.

**Why does a rejected request keep the submitted candidate tag?**
The candidate tag records what was presented. For an unregistered/duplicate rejection, `AUDIT_CAND_0` shows the submitted code (00/01/10/11) and `AUDIT_REASON_0` explains why it was rejected. Closure has no candidate, so tag `11` is used there (and is also what an invalid candidate submission carries when paired with reason `11`).

## Verification questions

**How were the circuits tested?**
The Java tests load the saved `.circ` files with the real Logisim-evolution 3.7.2 loader, drive the actual top-level `Pin` components, run Logisim's propagation engine, check oscillation and bus-width incompatibilities, and read actual output values. They do not use a Python model as a substitute for hardware simulation.

**What do the assertion counts mean?**
Phase 1 passes 113 assertions; Phase 2 passes 354; Phase 3/4 comprehensive verification passes 2,555 assertions, plus the Phase 2 regression suite passes 354 assertions against the Phase 3 circuit. Counts include every individual value check (counts, flags, states, display segments, audit event/candidate/reason fields, tamper/lock/reset checks).

**What is the difference between engine tests and GUI tests?**
Engine tests simulate the loaded circuit headlessly through Logisim's propagation engine. GUI screenshots and a manual checklist show the saved circuit opened in the graphical simulator; GUI interaction itself is recorded separately in `docs/testing.md` and should not be confused with automated assertions.

## Likely improvement questions

- Replace the volatile shift register with persistent/non-volatile storage or a hash chain for stronger tamper-evidence.
- Expand the registration ROM beyond 8/16 demonstration entries and add real voter authentication.
- Add input debouncing/metastability protection and a proper clock source.
- Use multi-digit display drivers if counters can exceed 9 outside the current registration limit.
- Authenticate the administrative RESET or restrict it physically.
