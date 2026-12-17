# Circuit block diagrams

These diagrams show the module boundaries and signal flow of the final VeriVote circuit (`circuits/final/verivote.circ`, identical to Phase 3). Each block is a real Logisim subcircuit; `main` contains the top-level input conditioning, status/audit output wiring and LEDs.

## Top-level / `main` block diagram

```mermaid
flowchart LR
    subgraph IN[Input pins]
        ID[ID 4]
        CAND[CANDIDATE 2]
        CLK[CLK]
        RESET[RESET]
        SUBMIT[SUBMIT]
        CLOSE[CLOSE]
    end

    subgraph MAIN[main: request conditioning and routing]
        REQ[REQUEST = SUBMIT & ~HELD & READY & ~RESET]
        IDHOLD[ID_HOLD 4-bit]
        CANDHOLD[CANDIDATE_HOLD 2-bit]
        HELD[HELD register]
        LOCKPREV[LOCKED_PREV register]
        VOTEACCEPT[VOTE_ACCEPT = ACCEPT & ~CLOSE & ~RESET]
        EVGATES[Event/reason/candidate gates]
    end

    subgraph AUTH[voter_auth]
        ROM[16 x 1 registered ROM]
        FLAGS[16-bit voted flags]
        ELIG[ELIGIBLE = REGISTERED & ~VOTED]
    end

    subgraph FSM[control_fsm]
        STATE[3-bit Moore state register]
        NEXT[Next-state logic]
        TAMPER[TAMPER latch]
    end

    subgraph COUNT[vote_counter]
        CA[COUNT_A 8-bit]
        CB[COUNT_B 8-bit]
        CC[COUNT_C 8-bit]
    end

    subgraph AUDIT[audit_log]
        S0[Stage 0: event/candidate/reason 6-bit]
        S1[Stage 1]
        S2[Stage 2]
        S3[Stage 3]
    end

    subgraph DISP[Three display_driver instances]
        DA[Driver A + 7-seg]
        DB[Driver B + 7-seg]
        DC[Driver C + 7-seg]
    end

    subgraph OUT[Output pins and LEDs]
        STATUS[READY / VALID / INVALID / LOCKED / ACCEPT / TAMPER]
        COUNTS[COUNT_A / COUNT_B / COUNT_C]
        FLAGOUT[VOTED_FLAGS]
        FSMOUT[FSM_STATE]
        AUDOUT[AUDIT_0..3, AUDIT_CAND_0..3, AUDIT_REASON_0..3]
        LEDS[Status LEDs + 8 audit event-bit LEDs]
        SEGS[SEG_A/B/C_0..6]
    end

    ID --> IDHOLD --> AUTH
    CAND --> CANDHOLD --> COUNT
    CLK --> MAIN
    RESET --> MAIN
    SUBMIT --> REQ
    SUBMIT --> HELD --> REQ
    REQ --> IDHOLD
    REQ --> CANDHOLD
    REQ --> FSM
    AUTH -- ELIGIBLE --> FSM
    AUTH -- REGISTERED --> EVGATES
    FSM -- ACCEPT/READY/VALID/INVALID/LOCKED --> MAIN
    FSM -- ACCEPT --> VOTEACCEPT
    VOTEACCEPT --> AUTH
    VOTEACCEPT --> COUNT
    COUNT --> CA & CB & CC
    CANDHOLD --> COUNT
    COUNT -- low nibble --> DISP
    DISP --> SEGS
    VOTEACCEPT --> EVGATES
    FSM -- INVALID / LOCKED --> EVGATES
    EVGATES --> AUDIT
    LOCKPREV --> EVGATES
    AUDIT --> AUDOUT
    AUDIT -- event bits --> LEDS
    AUTH -- VOTED_FLAGS --> FLAGOUT
    FSM -- TAMPER --> TAMPER
    FSM -- STATE --> FSMOUT
    CA & CB & CC --> COUNTS
    FSM --> STATUS --> LEDS
```

Plain-text version for renderers without Mermaid:

```text
                    +-------------------------------------------------------------+
 ID[3:0] ---------> | ID_HOLD[3:0] --------------> voter_auth -----------------> | ELIGIBLE, REGISTERED
 CANDIDATE[1:0] --> | CANDIDATE_HOLD[1:0] --------> vote_counter ---------------> | COUNT_A/B/C[7:0]
 CLK ------------> |          ^   |                     ^                         |
 RESET ----------> |          |   +--> display_driver x3 --> 7-seg displays A/B/C  |
 SUBMIT ---------> |   request/event gates             ^                         |
 CLOSE ----------> |          |                        |                         |
                   |          v                        |                         |
                   |     control_fsm (Moore) --- VOTE_ACCEPT ---> voter_auth    |
                   |     + TAMPER latch                                           |
                   +-------------------------------------------------------------+
                              |                 |                  |
                              v                 v                  v
                     status LEDs/pins    audit_log stages    audit LEDs/pins
                                         AUDIT_0..3 + context
```

## `voter_auth`

```mermaid
flowchart LR
    ID[ID_HOLD 4] --> ROM[16 x 1 ROM]
    ROM -- REGISTERED --> ELIGIBILITY[AND with NOT VOTED]
    VOTED[16-bit voted-flag register] -- VOTED_FLAGS --> ELIGIBILITY
    ELIGIBILITY --> ELIG[ELIGIBLE]
    ELIGIBILITY --> MUX[Select voted bit]
    MUX --> ALREADY[ALREADY_VOTED]
    VOTE_ACCEPT[VOTE_ACCEPT] --> DEC[4-to-16 decoder]
    DEC --> MASK[WRITE_MASK 16-bit]
    MASK --> VOTED
    CLK[CLK] --> VOTED
    RESET[RESET] --> VOTED
    ID --> MUX
```

- The ROM is a 16-word, 1-bit lookup table (default demonstration contents mark IDs 0–7 as registered).
- `VOTED_FLAGS` is a 16-bit register; `VOTE_ACCEPT` sets the selected voter's bit through the decoder/write-mask path.
- `ELIGIBLE = REGISTERED AND NOT VOTED[ID]`; `REGISTERED` is also exported to `main` for audit rejection reasons.

## `vote_counter`

```mermaid
flowchart LR
    CAND[CANDIDATE_HOLD 2] --> DEC[Three 2-bit candidate comparators]
    DEC --> SEL_A[SELECT_A] --> EN_A[AND with VOTE_ACCEPT] --> INC_A[+1] --> CA[COUNT_A 8-bit]
    DEC --> SEL_B[SELECT_B] --> EN_B[AND with VOTE_ACCEPT] --> INC_B[+1] --> CB[COUNT_B 8-bit]
    DEC --> SEL_C[SELECT_C] --> EN_C[AND with VOTE_ACCEPT] --> INC_C[+1] --> CC[COUNT_C 8-bit]
    CLK[CLK] --> CA & CB & CC
    RESET[RESET] --> CA & CB & CC
```

Only the selected counter's enable is high when `VOTE_ACCEPT` is asserted; candidate code `11` selects no counter.

## `control_fsm`

```mermaid
flowchart LR
    REQ[REQUEST] --> NEXT
    ELIG[ELIGIBLE] --> NEXT
    CV[CANDIDATE_VALID] --> NEXT
    CLOSE[CLOSE] --> NEXT
    SUBMIT[SUBMIT] --> TAMPER_LOGIC
    STATE[3-bit STATE register] --> NEXT
    STATE --> S7[S_7 illegal-state detect] --> TAMPER_LOGIC
    STATE --> S6[S_6 locked detect] --> TAMPER_LOGIC
    TAMPER_LOGIC[TAMPER_CLOSE / TAMPER_LOCKED / S_7] --> TAMPER[TAMPER register]
    TAMPER --> NEXT
    NEXT --> STATE
    STATE --> MOORE[Moore output decode]
    MOORE --> OUTS[READY, VALID, INVALID, LOCKED, ACCEPT]
    CLK[CLK] --> STATE & TAMPER
    RESET[RESET] --> STATE & TAMPER
```

`STATE` is the registered 3-bit Moore state. `TAMPER` is a separate registered latch; `LOCKED_NEXT` includes `CLOSE`, `S_6`, `S_7` and `TAMPER`, so a tampered machine remains locked until `RESET`.

## `audit_log`

```mermaid
flowchart LR
    E[EVENT 2] --> PACK[6-bit record: reason | candidate | event]
    C[CANDIDATE_CODE 2] --> PACK
    R[INVALID_REASON 2] --> PACK
    PACK --> S0[Stage 0]
    S0 --> S1[Stage 1] --> S2[Stage 2] --> S3[Stage 3]
    EN[EVENT_ENABLE] --> S0 & S1 & S2 & S3
    CLK[CLK] --> S0 & S1 & S2 & S3
    RESET[RESET] --> S0 & S1 & S2 & S3
    S0 --> O0[AUDIT_0 / AUDIT_CAND_0 / AUDIT_REASON_0]
    S1 --> O1[AUDIT_1 / AUDIT_CAND_1 / AUDIT_REASON_1]
    S2 --> O2[AUDIT_2 / AUDIT_CAND_2 / AUDIT_REASON_2]
    S3 --> O3[AUDIT_3 / AUDIT_CAND_3 / AUDIT_REASON_3]
```

Each stage stores `{reason[1:0], candidate[1:0], event[1:0]}`. New events enter stage 0 when `EVENT_ENABLE` is high; older events shift toward stage 3 and drop out after four events.

## `display_driver`

```mermaid
flowchart LR
    VALUE[VALUE 4-bit nibble] --> DEC[BCD-to-seven-segment logic/ROM]
    DEC --> SEG[SEG_0..SEG_6]
```

`main` extracts the low nibble of each 8-bit counter with a bit selector and feeds one `display_driver` and one seven-segment display per candidate. With eight registered voters, normal counts are 0–8 and fit one digit.
