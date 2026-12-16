# Phase 1 demonstration

Open the circuit in Logisim-evolution 3.7.2. Use the poke tool. Keep CLK at 0 while changing inputs. A pulse means click CLK to 1, then back to 0. Multi-bit pins display binary values.

1. Set SUBMIT=0 and CLOSE=0. Set RESET=1, pulse CLK, then set RESET=0. All counters and flags must be 0; READY=1 and LOCKED=0.
2. Set ID=0000 and CANDIDATE=00. Raise SUBMIT and pulse. COUNT_A becomes 00000001, VOTED_0=1 and VALID=1.
3. Lower SUBMIT and pulse to rearm. Raise it and pulse again with the same ID. COUNT_A stays 1; INVALID=1 and VALID=0.
4. Lower SUBMIT and pulse. Set ID=1000, raise SUBMIT and pulse. INVALID remains 1; no count changes.
5. Lower SUBMIT and pulse. Set ID=0001 and CANDIDATE=01, raise SUBMIT and pulse. COUNT_B becomes 1.
6. Repeat with ID=0010 and CANDIDATE=10. COUNT_C becomes 1.
7. Leave SUBMIT high, change ID to 0011 and pulse twice. No new vote occurs. Lower SUBMIT and pulse before making another request.
8. Set CLOSE=1 and pulse. LOCKED=1, READY=0. Return CLOSE to 0. A new submission must leave all counts unchanged.
9. Assert RESET again. All counts, voted flags and status registers clear, and the poll can reopen once RESET and CLOSE are 0.

Optional invalid selection: after reset, submit ID=0000 with CANDIDATE=11. INVALID becomes 1 and VOTED_0 stays 0, allowing a later valid selection.

These steps are the manual GUI acceptance checklist. The same behaviors have automated engine checks, but clicking through this GUI checklist has not been verified.
