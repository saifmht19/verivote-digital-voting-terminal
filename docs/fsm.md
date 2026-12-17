# Control FSM

The control unit is a three-bit registered Moore machine. States 0–6 are used; state 7 is an illegal encoding that is treated as tampering.

## State diagram

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> CHECK: REQUEST (fresh submit, READY, not RESET)
    IDLE --> LOCKED: CLOSE or TAMPER
    CHECK --> VALID: ELIGIBLE and CANDIDATE_VALID
    CHECK --> INVALID: not (ELIGIBLE and CANDIDATE_VALID)
    CHECK --> LOCKED: CLOSE or TAMPER
    VALID --> VOTE: normal advance
    VALID --> LOCKED: CLOSE or TAMPER
    VOTE --> COUNT: normal advance
    VOTE --> LOCKED: CLOSE or TAMPER
    COUNT --> IDLE: normal completion
    COUNT --> LOCKED: CLOSE or TAMPER
    INVALID --> IDLE: normal completion
    INVALID --> LOCKED: CLOSE or TAMPER
    LOCKED --> LOCKED: hold until RESET
    IDLE --> IDLE: no request
    RESET: asynchronous/synchronous clear to IDLE
```

Text form for plain Markdown renderers:

```text
                 REQUEST                    eligible & valid candidate
   +--------+  ----------->  +-------+  --------------------------->  +-------+
   | IDLE 0 |                |CHECK 1|                                |VALID 2|
   +--------+  <-----------+ +-------+  <--- reject (invalid state)   +-------+
       |        COUNT/INVALID |   |                                       |
       | CLOSE/TAMPER         |   | CLOSE/TAMPER                          | advance
       v                      v   v                                       v
   +--------+             +--------+  normal completion             +--------+
   |LOCKED 6| <-----------+VOTE 3  | -----------------------------> |COUNT 4 |
   +--------+  CLOSE/TAMPER+--------+                              +--------+
       ^                        | INVALID reject (5) returns to IDLE
       +------------------------+ (all states are forced to LOCKED by CLOSE or TAMPER)
```

## State table

| Encoding | State | Moore/status outputs active in state |
| --- | --- | --- |
| `000` (0) | `IDLE` | `READY = NOT CLOSE`; requests accepted only when `SUBMIT` is fresh and `RESET=0` |
| `001` (1) | `CHECK` | none |
| `010` (2) | `VALID` | `VALID = 1` |
| `011` (3) | `VOTE` | `ACCEPT = 1`; enables counter, voted flag, and accepted audit record when `CLOSE=0` and `RESET=0` |
| `100` (4) | `COUNT` | none |
| `101` (5) | `INVALID` | `INVALID = 1`; enables rejected audit record on the next clock edge |
| `110` (6) | `LOCKED` | `LOCKED = 1`; blocks requests and remains locked until `RESET` |
| `111` (7) | illegal | `S_7` sets tamper and forces the next state to `LOCKED` |

`TAMPER` is a separate latch output, not a state bit. It is set by `SUBMIT AND CLOSE`, by `SUBMIT` while in state 6, or by state 7, and it clears only on `RESET`.

## Transition rules

- **IDLE → CHECK**: fresh request (`REQUEST = SUBMIT AND NOT HELD AND READY AND NOT RESET`). `ID` and `CANDIDATE` are sampled into holding registers on this edge.
- **CHECK → VALID / INVALID**: checks `ELIGIBLE = REGISTERED AND NOT ALREADY_VOTED` and `CANDIDATE_VALID = candidate code in {00, 01, 10}`. Failure enters `INVALID`; the voter flag is not set.
- **VALID → VOTE → COUNT → IDLE**: a valid request advances one state per clock edge. `ACCEPT` is high for the `VOTE` interval; the following edge increments exactly the selected counter, sets the voted flag, and shifts the accepted audit record.
- **IDLE → LOCKED (closure/tamper)**: `CLOSE` asserted during any state takes priority and forces `LOCKED` on the next edge. Once `TAMPER` is latched, `LOCKED_NEXT` remains true until `RESET`.
- **RESET**: clears the state register, counters, voted flags, `TAMPER`, and all audit stages. The poll reopens after `RESET` and `CLOSE` are both low.

## Audit event timing summary

| Event | Recorded on the edge that... | Event code | Candidate tag | Reason code |
| --- | --- | --- | --- | --- |
| Accepted vote | leaves `VOTE` for `COUNT` (with `CLOSE=0`) | `01` | sampled candidate A/B/C | `00` |
| Unregistered ID | leaves `INVALID` for `IDLE` | `10` | submitted code | `01` |
| Already voted | leaves `INVALID` for `IDLE` | `10` | submitted code | `10` |
| Invalid candidate | leaves `INVALID` for `IDLE` | `10` | `11` | `11` |
| Poll closure | first `LOCKED` clock interval after entry | `11` | `11` (none) | `00` |
