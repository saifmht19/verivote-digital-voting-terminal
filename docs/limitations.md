# Phase 1 limitations

- Academic demonstration only. An ID input is not identity authentication; any operator can enter any registered ID.
- All state is volatile and resettable. There is no durable audit log, tamper detector or protection from circuit modification.
- Inputs must settle before a rising clock edge. Physical switch debounce and metastability protection are not implemented.
- IDs 0–7 are hardwired as registered. Phase 2 will replace this with the planned ROM.
- Eight-bit arithmetic wraps modulo 256, but normal operation permits only eight votes before reset, so overflow is unreachable with this registration set.
- CLOSE must be high through a clock edge to persist. While high, it blocks votes immediately.
- VALID/INVALID show the last processed request and may remain lit after closure. LOCKED takes precedence when interpreting the terminal state.
- No Moore FSM, seven-segment displays, audit events or TAMPER indicator yet. Those are later-phase work.
- The brief asks for more than four distinct audit meanings with two-bit codes. Before Phase 3, specify multi-event encoding or extra context; a single two-bit symbol cannot uniquely represent five meanings.
- The actual saved circuit was tested through the Logisim engine. GUI interaction and visual layout still need the manual demonstration check.
