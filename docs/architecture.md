# Phase 1 architecture

The design follows the supplied project brief, with the owner's approved change to Logisim-evolution 3.7.2. Registration defaults to IDs 0–7 as a demonstration configuration; this is an implementation choice, not an extracted voter list.

## Data path

Sixteen 4-bit comparators decode ID. Each ID owns a one-bit register that records whether it has voted. The first eight decoded signals are ANDed with the corresponding inverted flag and ORed together to compute eligibility. The remaining IDs cannot become eligible.

Three two-bit comparators decode candidate A, B or C. Candidate 11 is invalid. Acceptance requires a fresh submit request, an open poll, an eligible voter and a valid candidate.

Each candidate has an independent eight-bit register with an adder feeding its next value. Only the selected counter's enable becomes high on acceptance. On that same rising edge, the selected voter's flag is set. All other counts and flags hold their state.

## Control

A one-bit register remembers SUBMIT at the previous clock edge. A request requires SUBMIT=1 and remembered SUBMIT=0. This prevents a held submit from creating another vote, even if the voter ID changes. SUBMIT must be low at a clock edge to rearm.

LOCKED stores `LOCKED OR CLOSE`. CLOSE also gates acceptance directly, giving closure priority over a simultaneous submission. RESET clears every register asynchronously and gates acceptance while asserted. CLOSE must remain high through a rising edge to latch permanently.

VALID and INVALID are registers enabled by a request. They retain the result of the last processed request. Attempts while closed are ignored and do not replace that result.

## Engineering choices

Phase 1 uses discrete registers and combinational logic in one main circuit. The formal Moore FSM, ROM and named architectural subcircuits belong to Phase 2. Named tunnels connect signals; components are arranged in a grid to avoid long crossing wires. The circuit is large and requires scrolling. The generator discovers actual pin locations and parses attributes using the installed Logisim library.

Java replaces the optional Python tooling because the installed Python command is an unusable Windows alias. Verification drives the generated circuit itself, rather than treating a reference model as hardware evidence.
