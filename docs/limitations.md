# Known limitations

## Audit and tamper evidence

- The audit log is a volatile four-entry shift register. It provides a visible recent-event record, but does not independently guarantee protection against deliberate hardware tampering. Anyone with access to the circuit file or simulator can edit components, registers, ROM contents or the RESET pin.
- Only four events are retained; older events shift out. The two-bit event code is supplemented by two-bit candidate and rejection-reason fields in each stage.
- `TAMPER` detects only defined input-level anomalies: a `SUBMIT` assertion while `CLOSE` is high, a `SUBMIT` assertion while already locked, and the unused FSM encoding 7. Normal closure with `SUBMIT=0` locks the terminal without setting `TAMPER`. The latch clears only on the unauthenticated administrative `RESET`.
- This is an educational model, not a certified voting system. There is no encryption, authentication, physical tamper sensor, secure boot, or persistence across power loss.

## Inputs and timing

- An ID input is not identity authentication; any operator can enter any registered ID. IDs 0–7 are a demonstration registration set stored in the ROM; IDs 8–15 are unregistered.
- All state is volatile and resettable. RESET clears the FSM, counters, voted flags, TAMPER and all audit stages. RESET is not protected by a password or key switch.
- Inputs must settle before a rising clock edge. Physical switch debouncing, metastability protection and a real clock oscillator are not implemented; manual CLK pokes are assumed clean.
- `CLOSE` prevents acceptance immediately and forces LOCKED on the next clock edge with priority over normal transitions. If asserted during an in-flight request before the `VOTE` acceptance edge, the request is cancelled without incrementing a counter. An attempt to force `SUBMIT=1` while `CLOSE=1` also latches TAMPER.
- A normal closure event is recorded once during the first `LOCKED` interval; blocked submission attempts while locked do not add further audit entries.

## Counting and display

- Each candidate counter is 8 bits and wraps modulo 256. With only eight registered IDs, normal operation permits at most eight accepted votes per reset, so overflow is unreachable in the complete terminal; the standalone `vote_counter` subcircuit is tested for the 255→0 boundary.
- Displays decode only the low nibble of each counter (one digit). Counts above 9 would not show their full value, but normal totals are 0–8.
- `READY` is high only in `IDLE` with `CLOSE=0` and `RESET=0`. `VALID`, `INVALID`, `ACCEPT` and `LOCKED` are state-decoded Moore outputs for their corresponding states. `TAMPER` is a separate latch, not an FSM state bit.

## Verification scope

- Automated tests run the saved `.circ` files through Logisim-evolution 3.7.2's actual propagation engine after reloading from disk. They are circuit-simulation evidence, not a reference-model-only result.
- The project targets the 3.7.2 generator API; generated `.circ` files are also opened in the installed Logisim-evolution 5.0.0 GUI for visual demonstration. See `docs/testing.md` for what was verified automatically versus viewed manually.
- Layouts are intentionally spacious and require zooming/scrolling in the GUI; indicator LEDs are logical displays and not a physical hardware implementation.
