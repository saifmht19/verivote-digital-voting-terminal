# RBAC screen walkthrough

This walkthrough uses `circuits/final/verivote.circ` in Logisim-evolution 3.7.2. Open the project, select `main`, choose the Poke tool, and keep `AUTO_MODE=0` for the manual clock examples. A clock pulse is `CLK: 0 -> 1 -> 0`.

The project tree contains `user_screen`, `admin_screen`, and `role_access`. The active screen indicators and permission gates are wired into `main`; the screen circuits show the corresponding interface and access logic.

## Start in voter mode

1. Set `ID=0000`, `CANDIDATE=00`, `CLK=0`, `SUBMIT=0`, `CLOSE=0`, and `RESET=0`.
2. Enter `ADMIN_PIN=1010` (binary, decimal 10), set `ADMIN_LOGIN=1`, pulse `CLK`, then set `ADMIN_LOGIN=0`.
3. Set `RESET=1`, pulse `CLK`, then set `RESET=0` to initialize the terminal.
4. Set `ADMIN_LOGOUT=1`, pulse `CLK`, then set `ADMIN_LOGOUT=0`.
5. Check the status LEDs: **VOTER ROLE** and **USER SCREEN** are on; **ADMIN ROLE** and **ADMIN SCREEN** are off.

## Vote as a user

1. Set `ID=0000` and `CANDIDATE=00` (candidate A).
2. Raise `SUBMIT` and pulse `CLK` once. `FSM_STATE` becomes `001` (CHECK).
3. Keep `SUBMIT=1` and pulse `CLK` four more times to complete the vote.
4. Check that `COUNT_A` increments, `AUDIT_0=01`, and the READY status returns.
5. Lower `SUBMIT`, pulse `CLK` once to rearm, and change the voter ID before the next vote.

With USER role active, `CLOSE` and `RESET` requests are blocked by the admin screen gate.

## Switch to admin mode

1. Enter `ADMIN_PIN=1010`, set `ADMIN_LOGIN=1`, pulse `CLK`, then release `ADMIN_LOGIN`.
2. Check that **ADMIN ROLE** and **ADMIN SCREEN** turn on while **VOTER ROLE** and **USER SCREEN** turn off.
3. Raise `CLOSE` and pulse `CLK` to lock the poll. Pulse `CLK` once more to record the closure in the audit log. Lower `CLOSE`.
4. To return to voter mode, set `ADMIN_LOGOUT=1`, pulse `CLK`, then release it. A voter submission while locked sets TAMPER and does not increment a count.
5. Log in again with PIN `1010`, raise `RESET`, pulse `CLK`, then lower `RESET` to clear the lock and audit log.

## Check a rejected login

Set `ADMIN_PIN=1001` (decimal 9), raise `ADMIN_LOGIN`, and pulse `CLK`. The **BAD PIN** indicator turns on, ADMIN role stays off, and USER screen remains active. Release `ADMIN_LOGIN` after the pulse.

The PIN is a demonstration constant in the circuit, not secure credential storage. Logisim's editor still lists all circuits in its project tree; the role logic gates simulated screen visibility and actions.
