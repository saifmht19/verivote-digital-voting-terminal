# Phase 2 demonstration

Open `circuits/phase2/verivote.circ` in Logisim-evolution 3.7.2 and select `main`. Use the poke tool. Keep CLK low while changing inputs; each clock pulse is CLK 0 → 1 → 0. Start by asserting RESET, pulse CLK, then clear RESET.

## Accept a vote

1. Set ID to 0000 and CANDIDATE to 00 (A). Raise SUBMIT and pulse CLK.
2. Pulse CLK four more times to advance from CHECK through VALID, VOTE and COUNT back to IDLE. Observe `FSM_STATE` and the `VALID`/`ACCEPT` status outputs as they change.
3. After the machine returns to IDLE, COUNT_A is 1, bit 0 of VOTED_FLAGS is set, and the A display shows 1. The newest event `AUDIT_0` is 01.
4. Lower SUBMIT and pulse CLK once to rearm the request detector.

## Reject a duplicate and an unregistered ID

1. Submit ID 0000 again, with any valid candidate. Pulse once to enter CHECK and once more to enter INVALID. The counts and voted flags remain unchanged, and the next clock edge records 10 in `AUDIT_0`.
2. Lower SUBMIT and pulse to rearm and return to IDLE. Submit ID 1000 (decimal 8), pulsing once for CHECK and again for INVALID. It is unregistered and must also be rejected without changing any count or flag.

## Verify other counters, closure and reset

1. After each rejection, lower SUBMIT and pulse once to rearm and return to IDLE. Submit registered ID 0001 with candidate 01 (B). After it returns to IDLE, lower SUBMIT and pulse once to rearm, then submit ID 0010 with candidate 10 (C). For each valid request, pulse four times after CHECK to return from CHECK through VALID, VOTE and COUNT to IDLE. Each accepted vote increments only its selected counter; its display updates and the vote is added to the audit history.
2. Set CLOSE=1 and pulse CLK. LOCKED becomes 1 and READY becomes 0. Pulse CLK once more to record the closure event; `AUDIT_0` then becomes 11. Lower CLOSE; the machine remains locked and submissions do not change counts.
3. Assert RESET and pulse CLK. FSM_STATE, counters, voted flags and all four audit entries clear; after RESET is lowered, the poll is open again.

The saved circuit passes automated engine checks for all 16 IDs, duplicate rejection, invalid candidate rejection, counter selection, display digits 0, 1 and 8, audit ordering, closure and reset. Manual GUI acceptance remains pending.
