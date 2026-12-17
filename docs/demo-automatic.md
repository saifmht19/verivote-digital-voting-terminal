# Automatic and manual operation

Open circuits/final/verivote.circ and select main. The default mode is manual (0).

## Automatic mode
1. Keep Manual clock and Manual submit toggle at 0.
2. Set Mode to 1. In Simulate, enable simulation and ticks; choose 8 Hz tick frequency. With one high tick and one low tick this gives four complete clock cycles per second.
3. Set Administrative reset to 1 for half a second, then return it to 0. READY lights and totals clear.
4. Set ID 0000 and candidate 00. Press and hold CAST until READY goes off (about 0.25 seconds), then release. A very short click between clock edges can be missed.
5. Wait for READY to return (about 1.25 seconds for a valid request). Candidate A becomes 1; latest event/candidate/reason is 01/00/00.
6. Submit the same ID again: totals stay unchanged and latest event/reason is 10/10.
7. Submit ID 0001 for candidate 01: B becomes 1.
8. Set Close poll to 1 for half a second, then lower it. LOCKED stays on. Press CAST while locked: TAMPER lights, totals stay unchanged.
9. Reset clears totals, audit history, lock and tamper.

## Manual mode
Disable automatic ticks and ensure the automatic Clock component is low (poke it if necessary). Set Manual clock to 0, then Mode to 0. Change modes only while both clocks are low; switching clock sources while high can create a clock edge.
Use Manual submit toggle instead of holding CAST: raise it, pulse Manual clock 0 > 1 > 0 five times for a valid vote, then lower the toggle and pulse once to rearm. Rejected requests take three pulses.

Never leave Manual submit toggle high in automatic mode; it is a service override wired in parallel with CAST. The simulator may require ticks to be enabled again after reopening the project.
