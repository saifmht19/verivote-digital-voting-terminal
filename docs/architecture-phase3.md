# Phase 3 architecture: audit context and tamper detection

Phase 3 extends the Phase 2 modular hardware without changing its core voting behaviour. The six subcircuits remain `voter_auth`, `vote_counter`, `control_fsm`, `display_driver`, `audit_log` and `main`. See [the circuit block diagrams](block-diagrams.md) for the top-level signal flow and module-level diagrams.

## Audit encoding

The audit subsystem keeps the brief's **two-bit event encoding** and adds two two-bit context fields so the complete event history is unambiguous:

| Field | Width | Encoding |
| --- | --- | --- |
| `EVENT` (`AUDIT_n`) | 2 bits | `00` empty/reset, `01` accepted vote, `10` rejected request, `11` poll closure |
| `CANDIDATE` (`AUDIT_CAND_n`) | 2 bits | `00` A, `01` B, `10` C, `11` invalid candidate / no candidate (closure) |
| `REASON` (`AUDIT_REASON_n`) | 2 bits | `00` none (accepted/closure), `01` unregistered ID, `10` already voted, `11` invalid candidate |

Each of the four shift-register stages stores a 6-bit record ordered as `{REASON[1:0], CANDIDATE[1:0], EVENT[1:0]}`. On a rising clock edge where `EVENT_ENABLE` is high, the record shifts one stage towards `AUDIT_0`; `AUDIT_0` is always the newest record. `EVENT_ENABLE` is asserted for one clock interval on:

- an accepted vote while the FSM is in `VOTE` (with `CLOSE` and `RESET` low),
- a rejected request while the FSM is in `INVALID`,
- the first clock interval after entering `LOCKED` (the closure event is recorded once).

Rejection reason priority follows the eligibility check: an unregistered ID is reported as `01`, otherwise an already-voted ID as `10`, otherwise a valid voter who supplied candidate code `11` as `11`. The submitted candidate code is retained for accepted and rejected requests; closure records candidate tag `11` and reason `00`.

This preserves compatibility with the Phase 2 `AUDIT_0..3` two-bit outputs while adding candidate-specific and invalid-ID detail through `AUDIT_CAND_0..3` and `AUDIT_REASON_0..3`.

## TAMPER and persistent lock

`voter_auth` now exposes the raw ROM output `REGISTERED` in addition to `ELIGIBLE` and `VOTED_FLAGS`. `control_fsm` receives the raw `SUBMIT` pin and adds a `TAMPER` register:

- `TAMPER_CLOSE = SUBMIT AND CLOSE`
- `TAMPER_LOCKED = SUBMIT AND S_6` (a submission attempt while already locked)
- `TAMPER_SET = TAMPER_CLOSE OR TAMPER_LOCKED OR S_7` (state 7 is the unused three-bit FSM encoding)
- `TAMPER_NEXT = TAMPER OR TAMPER_SET`

`TAMPER` latches high until administrative `RESET`. The next-state lock condition is `LOCKED_NEXT = CLOSE OR S_6 OR S_7 OR TAMPER`, so once tampering is detected the FSM remains in `LOCKED` and cannot accept votes or counter changes until `RESET`. A normal poll closure (`CLOSE=1`, `SUBMIT=0`) enters `LOCKED` without setting `TAMPER`; the closure event is still recorded once.

## Indicators

`main` keeps all top-level output pins and adds `TAMPER`, `AUDIT_CAND_0..3` and `AUDIT_REASON_0..3`. It also contains physical LED components in the `main` schematic for the five status flags (`READY_LED`, `VALID_LED`, `INVALID_LED`, `LOCKED_LED`, `TAMPER_LED`) and two LEDs per audit stage for the two event bits (`AUDIT_n_B0_LED`, `AUDIT_n_B1_LED`, where `B0` is the least-significant event bit). The seven-segment displays continue to show the low nibble of each counter.

## Timing

Request detection, sampling of `ID`/`CANDIDATE` into `ID_HOLD`/`CANDIDATE_HOLD`, the seven-state Moore FSM sequence, and reset behaviour are unchanged from Phase 2. A vote is still only counted when the FSM reaches `VOTE` with `CLOSE` and `RESET` low. Because `CLOSE` has priority over all normal state transitions, asserting `CLOSE` during an in-flight request before `VOTE` cancels that request without incrementing a counter; an attempt to force `SUBMIT` while `CLOSE` is high also latches `TAMPER`.

## Tamper-evidence scope

The audit log is a volatile four-entry shift register with visible LEDs. It provides a recent-event record during a live demonstration, but it does **not** independently guarantee protection against deliberate hardware tampering: someone with access to the circuit file or simulator can edit components, registers, ROM contents or the reset pin. TAMPER only detects the defined input-level anomalies above. See `docs/limitations.md`.

## Final operator panel
The final circuit uses main as an operator panel. terminal_core contains the request registers, wiring, display decoding, audit encoding and existing modules. All original named input and output pins remain available for engine verification. Earlier phase files remain unchanged.

## Role-based screen access

The final panel adds three circuits to the project tree:

- `role_access` compares a four-bit admin PIN against the demo key `1010`, registers ADMIN role on a clock edge, and clears it on logout. A rejected login raises `LOGIN_DENIED` and leaves ADMIN role inactive.
- `user_screen` asserts `USER_SCREEN_VISIBLE` and permits a vote request only when USER role is active.
- `admin_screen` asserts `ADMIN_SCREEN_VISIBLE` and permits CLOSE and RESET only when ADMIN role is active.

The final `main` circuit connects both screen gates to the terminal core. The role register defaults to USER after the admin logs out; login and logout each take one rising clock edge. A successful admin login disables vote submission. Logging out enables the voter screen again. `USER_SCREEN_VISIBLE` and `ADMIN_SCREEN_VISIBLE` feed visible indicators in `main` and top-level output pins used by the engine tests.

The project editor still shows every circuit in its tree. This is a Logisim hardware model of separate role-controlled screens and actions, rather than a GUI that conceals circuit pages from an editor. Manual steps are in [the RBAC walkthrough](demo-rbac.md).

