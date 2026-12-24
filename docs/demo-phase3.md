# Phase 3 demonstration (also the final demonstration)

Open `circuits/final/verivote.circ` (or `circuits/phase3/verivote.circ`) in Logisim-evolution and select the `main` circuit. Use the poke tool. Keep `CLK` at 0 while changing inputs; a clock pulse is `CLK 0 -> 1 -> 0`. Multi-bit pins show their binary values. For the final circuit, first follow the [RBAC walkthrough](demo-rbac.md) to log in as admin, reset the terminal, then log out to enable the voter screen. The Phase 3 circuit has no role gate and can be reset directly. Start the final core demonstration in USER role with `SUBMIT=0`, `CLOSE=0`, `RESET=0` (`FSM_STATE=000`, `READY=1`, `LOCKED=0`, `TAMPER=0`, all counters/flags/audit entries 0).

The LEDs in the `main` schematic mirror the status and audit event signals:

- `READY_LED`, `VALID_LED`, `INVALID_LED`, `LOCKED_LED`, `TAMPER_LED`
- `AUDIT_n_B0_LED` and `AUDIT_n_B1_LED` for stages `n=0..3` (bit 0 = LSB, bit 1 = MSB of the two-bit event code)

## 1. Accept a vote for candidate A

1. Set `ID=0000` and `CANDIDATE=00`. Raise `SUBMIT` and pulse `CLK` once: `FSM_STATE` becomes `001` (CHECK).
2. Pulse `CLK` four more times to pass through VALID, VOTE and COUNT back to IDLE.
3. Observe `COUNT_A=00000001`, `VOTED_FLAGS` bit 0 set, display A showing `1`, and `AUDIT_0=01`, `AUDIT_CAND_0=00`, `AUDIT_REASON_0=00`. Only `AUDIT_0_B0_LED` is lit for the newest event.
4. Lower `SUBMIT` and pulse `CLK` once to rearm the request detector.

## 2. Candidate-specific accepted events

1. Submit `ID=0001`, `CANDIDATE=01` (B) and complete the five-clock request. `AUDIT_0=01`, `AUDIT_CAND_0=01`, `AUDIT_REASON_0=00`; the previous A event moves to `AUDIT_1`.
2. Lower/rearm, then submit `ID=0010`, `CANDIDATE=10` (C). `AUDIT_0=01`, `AUDIT_CAND_0=10`, `AUDIT_REASON_0=00`; `COUNT_A=1`, `COUNT_B=1`, `COUNT_C=1`.

## 3. Rejected requests and reasons

1. Submit `ID=0000` again with candidate `10`: the terminal enters INVALID (state `101`), counts do not change, `VOTED_FLAGS` is unchanged, and after the next clock returns to IDLE. `AUDIT_0=10` (rejected), `AUDIT_CAND_0=10` (submitted candidate C), `AUDIT_REASON_0=10` (already voted).
2. Lower/rearm. Submit unregistered `ID=1000` (8) with candidate `01`: `AUDIT_0=10`, `AUDIT_CAND_0=01`, `AUDIT_REASON_0=01` (unregistered). No count or flag changes.
3. Lower/rearm. Submit registered `ID=0011` (3) with invalid candidate `11`: `AUDIT_0=10`, `AUDIT_CAND_0=11`, `AUDIT_REASON_0=11` (invalid candidate). Voter 3's flag remains clear; a later `CANDIDATE=00` vote for ID 3 is accepted.

## 4. Poll closure and TAMPER

1. With no submission active, set `CLOSE=1` and pulse `CLK`: `FSM_STATE=110`, `LOCKED=1`, `READY=0`, `TAMPER=0`. Pulse `CLK` once more: `AUDIT_0=11` (poll closure), `AUDIT_CAND_0=11` (none), `AUDIT_REASON_0=00`. The closure is recorded only once.
2. Lower `CLOSE`. The terminal stays locked.
3. Attempt to vote while locked: set `ID=0100`, `CANDIDATE=01`, raise `SUBMIT`, pulse `CLK`. The state remains `110`, counts do not change, and `TAMPER=1` (`TAMPER_LED` lights). Lower `SUBMIT` and pulse `CLK`; `TAMPER` stays latched and `LOCKED` stays high.
4. Assert `RESET=1` and pulse `CLK`, then lower `RESET`. The state, counters, voted flags and all four audit entries (event, candidate, reason) clear, `TAMPER=0`, `LOCKED=0`, and the poll is open again.

Optional tamper-priority check: from IDLE with `SUBMIT=1` and `CLOSE=1` together, pulse `CLK`. The terminal enters LOCKED, `TAMPER=1`, and no vote is counted.

## Expected quick reference

| Action | `AUDIT_0` | `AUDIT_CAND_0` | `AUDIT_REASON_0` | Other observation |
| --- | --- | --- | --- | --- |
| Vote ID 0 for A | `01` | `00` | `00` | `COUNT_A=1`, flag 0 set |
| Duplicate ID 0 (candidate C) | `10` | `10` | `10` | counts unchanged |
| Unregistered ID 8 (candidate B) | `10` | `01` | `01` | counts unchanged |
| Registered ID 3, candidate `11` | `10` | `11` | `11` | flag 3 clear |
| Normal closure | `11` | `11` | `00` | `LOCKED=1`, `TAMPER=0` |
| Submit attempt while locked | unchanged | unchanged | unchanged | `TAMPER=1`, locked stays high |
| Reset | `00` | `00` | `00` | all state/audit cleared |
