# Phase 2 architecture

Phase 2 expands the Phase 1 circuit into six Logisim subcircuits. `main` connects the modules and exposes the input, status, count, audit and display signals.

## Modules

- `voter_auth`: a 16-word, 1-bit ROM marks IDs 0–7 as registered. A 16-bit register records which IDs have voted. Eligibility requires a registered ID whose flag is clear; the flag is set only when a vote is accepted.
- `vote_counter`: three independent 8-bit counters increment from the accepted candidate code. Candidate codes 00, 01 and 10 select A, B and C; 11 selects no counter.
- `control_fsm`: a registered three-bit Moore machine with states IDLE (0), CHECK (1), VALID (2), VOTE (3), COUNT (4), INVALID (5) and LOCKED (6). A valid request advances through CHECK, VALID, VOTE and COUNT before returning to IDLE. A rejected request advances through INVALID and returns to IDLE. CLOSE moves the machine to LOCKED on a clock edge; reset returns it to IDLE.
- `display_driver`: a BCD-to-seven-segment decoder. `main` connects one instance to each counter's low nibble and also contains a seven-segment display for each candidate. With the configured eight eligible IDs, each candidate count remains within the single-digit display range.
- `audit_log`: four 2-bit registers form a newest-first event history. `AUDIT_0` is the most recent event. Codes are 00 = empty, 01 = accepted vote, 10 = rejected request and 11 = poll closure.
- `main`: samples ID and candidate on the request edge, drives the FSM and module inputs, and exposes `FSM_STATE`, the counters, voted flags, status, audit values and seven individual segment signals per candidate.

## Request and state timing

Raise SUBMIT while the machine is in IDLE. Requests while busy or reset are ignored. The request detector samples ID and candidate, then the FSM checks registration, the voted flag and the candidate code in CHECK. VALID and INVALID are Moore outputs, so they are high only in their corresponding state. ACCEPT is high in VOTE for one clock interval; that signal enables exactly one counter, sets the matching voted flag and records an accepted event. An invalid request records a rejection without consuming the voter's flag. Lower SUBMIT and clock once before the next request.

CLOSE suppresses READY and acceptance immediately. A clock edge while CLOSE is high enters LOCKED. LOCKED persists until reset. Reset clears the FSM, counters, voted flags and audit history.

## Scope

This is an educational Logisim model. The ROM contents and signal values are visible and editable; they do not provide identity authentication, tamper resistance or persistent storage. Input debouncing, physical electrical protections and multi-digit displays are outside this milestone.
