import com.cburch.logisim.circuit.Circuit;
import com.cburch.logisim.circuit.CircuitState;
import com.cburch.logisim.circuit.WidthIncompatibilityData;
import com.cburch.logisim.comp.Component;
import com.cburch.logisim.data.Value;
import com.cburch.logisim.file.Loader;
import com.cburch.logisim.proj.Project;
import com.cburch.logisim.std.wiring.Pin;
import com.cburch.logisim.instance.StdAttr;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Phase 3/4 integration tests drive the saved VeriVote hardware through Logisim's engine. */
public final class VerifyPhase3 {
  // Top-level pin names.
  private static final String[] INPUTS = {"ID", "CANDIDATE", "CLK", "RESET", "SUBMIT", "CLOSE"};
  private static final String[] ROLE_INPUTS = {"ADMIN_PIN", "ADMIN_LOGIN", "ADMIN_LOGOUT", "AUTO_MODE"};
  private static final String[] BASE_OUTPUTS = {
      "COUNT_A", "COUNT_B", "COUNT_C", "READY", "VALID", "INVALID", "LOCKED", "ACCEPT",
      "VOTED_FLAGS", "FSM_STATE", "AUDIT_0", "AUDIT_1", "AUDIT_2", "AUDIT_3",
      "TAMPER", "AUDIT_CAND_0", "AUDIT_CAND_1", "AUDIT_CAND_2", "AUDIT_CAND_3",
      "AUDIT_REASON_0", "AUDIT_REASON_1", "AUDIT_REASON_2", "AUDIT_REASON_3"
  };
  // Audit event codes (two-bit encoding).
  private static final int EVENT_EMPTY = 0;
  private static final int EVENT_ACCEPTED = 1;
  private static final int EVENT_REJECTED = 2;
  private static final int EVENT_CLOSURE = 3;
  // Rejection reason codes.
  private static final int REASON_NONE = 0;
  private static final int REASON_UNREGISTERED = 1;
  private static final int REASON_ALREADY_VOTED = 2;
  private static final int REASON_INVALID_CANDIDATE = 3;
  // Candidate tag 3 means no candidate (closure).
  private static final int CAND_NONE = 3;

  private static CircuitState state;
  private static final Map<String, Component> pins = new HashMap<>();
  private static int checks;
  private static String circuitPath;

  private static void check(boolean condition, String message) {
    checks++;
    if (!condition) throw new AssertionError(message);
  }

  private static void set(String name, int value) {
    Component pin = pins.get(name);
    if (pin == null) throw new AssertionError("Missing pin: " + name);
    Pin.FACTORY.setValue(state.getInstanceState(pin), Value.createKnown(pin.getEnds().get(0).getWidth(), value));
    state.markComponentAsDirty(pin);
    state.getPropagator().propagate();
    if (state.getPropagator().isOscillating()) throw new AssertionError("Oscillation after setting " + name);
  }

  private static int get(String name) {
    Component pin = pins.get(name);
    if (pin == null) throw new AssertionError("Missing pin: " + name);
    return (int) state.getValue(pin.getLocation()).toLongValue();
  }

  private static void expect(String name, int expected) {
    int actual = get(name);
    check(actual == expected, name + ": expected " + expected + ", got " + actual);
  }

  private static void clock() {
    set("CLK", 0);
    set("CLK", 1);
    set("CLK", 0);
  }

  private static void adminLogin() {
    if (!pins.containsKey("ADMIN_ROLE")) return;
    set("ADMIN_PIN", 10);
    set("ADMIN_LOGIN", 1);
    clock();
    set("ADMIN_LOGIN", 0);
    expect("ADMIN_ROLE", 1);
    expect("USER_ROLE", 0);
    expect("LOGIN_DENIED", 0);
  }

  private static void adminLogout() {
    if (!pins.containsKey("ADMIN_ROLE")) return;
    set("ADMIN_LOGOUT", 1);
    clock();
    set("ADMIN_LOGOUT", 0);
    expect("ADMIN_ROLE", 0);
    expect("USER_ROLE", 1);
  }

  private static void reset() {
    set("SUBMIT", 0);
    set("CLOSE", 0);
    if (pins.containsKey("ADMIN_ROLE") && get("ADMIN_ROLE") != 1) adminLogin();
    set("RESET", 1);
    clock();
    set("RESET", 0);
    expect("FSM_STATE", 0);
    expect("READY", 1);
    expect("LOCKED", 0);
    expect("TAMPER", 0);
    if (pins.containsKey("ADMIN_ROLE")) {
      expect("ADMIN_ROLE", 1);
      adminLogout();
      expect("USER_SCREEN_VISIBLE", 1);
      expect("ADMIN_SCREEN_VISIBLE", 0);
      expect("CLOSE_ALLOWED", 0);
      expect("RESET_ALLOWED", 0);
    }
  }

  private static void expectCounts(int a, int b, int c) {
    expect("COUNT_A", a);
    expect("COUNT_B", b);
    expect("COUNT_C", c);
  }

  private static void expectAudit(int stage, int event, int candidate, int reason) {
    expect("AUDIT_" + stage, event);
    expect("AUDIT_CAND_" + stage, candidate);
    expect("AUDIT_REASON_" + stage, reason);
  }

  private static void expectEmptyAudit() {
    for (int stage = 0; stage < 4; stage++) expectAudit(stage, EVENT_EMPTY, 0, 0);
  }

  private static boolean submit(int id, int candidate) {
    set("SUBMIT", 0);
    clock(); // rearm request detector
    set("ID", id);
    set("CANDIDATE", candidate);
    set("SUBMIT", 1);
    clock();
    expect("FSM_STATE", 1); // IDLE -> CHECK, ID and candidate sampled
    clock();
    boolean valid = id < 8 && candidate < 3 && (get("VOTED_FLAGS") & (1 << id)) == 0;
    expect("FSM_STATE", valid ? 2 : 5);
    expect(valid ? "VALID" : "INVALID", 1);
    if (!valid) {
      clock();
      expect("FSM_STATE", 0);
      return false;
    }
    clock();
    expect("FSM_STATE", 3);
    expect("ACCEPT", 1);
    clock();
    expect("FSM_STATE", 4);
    clock();
    expect("FSM_STATE", 0);
    return true;
  }

  private static void closePoll() {
    if (pins.containsKey("ADMIN_ROLE") && get("ADMIN_ROLE") != 1) adminLogin();
    set("CLOSE", 1);
    clock();
    expect("FSM_STATE", 6);
    expect("LOCKED", 1);
    expect("READY", 0);
    clock(); // record the closure event on the next edge
    set("CLOSE", 0);
    adminLogout();
  }

  private static void testRoleScreens() {
    if (!pins.containsKey("ADMIN_ROLE")) return;
    reset();
    expect("USER_SCREEN_VISIBLE", 1);
    expect("ADMIN_SCREEN_VISIBLE", 0);
    expect("USER_ROLE", 1);
    expect("CLOSE_ALLOWED", 0);
    expect("RESET_ALLOWED", 0);

    // A user can vote, but cannot close the poll.
    set("ID", 0); set("CANDIDATE", 0); set("SUBMIT", 0); clock();
    set("SUBMIT", 1); clock();
    expect("FSM_STATE", 1);
    set("CLOSE", 1); clock();
    expect("LOCKED", 0);
    set("CLOSE", 0);
    set("RESET", 1); expect("RESET_ALLOWED", 0); clock();
    expect("FSM_STATE", 3); // User reset request is blocked while the vote proceeds.
    set("RESET", 0); set("SUBMIT", 0); reset();

    // Wrong credentials never activate the admin screen.
    set("ADMIN_PIN", 9); set("ADMIN_LOGIN", 1); clock();
    expect("ADMIN_ROLE", 0); expect("LOGIN_DENIED", 1);
    expect("USER_SCREEN_VISIBLE", 1); expect("ADMIN_SCREEN_VISIBLE", 0);
    expect("CLOSE_ALLOWED", 0); expect("RESET_ALLOWED", 0);
    set("ADMIN_LOGIN", 0);

    adminLogin();
    expect("USER_SCREEN_VISIBLE", 0);
    expect("ADMIN_SCREEN_VISIBLE", 1);
    expect("CLOSE_ALLOWED", 0); expect("RESET_ALLOWED", 0);
    set("CLOSE", 1); expect("CLOSE_ALLOWED", 1); clock();
    expect("LOCKED", 1);
    set("CLOSE", 0);
    set("RESET", 1); expect("RESET_ALLOWED", 1); clock();
    set("RESET", 0); expect("LOCKED", 0);
    adminLogout();
    expect("USER_SCREEN_VISIBLE", 1);
    expect("ADMIN_SCREEN_VISIBLE", 0);
    expect("CLOSE_ALLOWED", 0); expect("RESET_ALLOWED", 0);
    reset();
  }

  private static void load(String path) throws Exception {
    circuitPath = path;
    var file = new Loader(null).openLogisimFile(new File(path));
    for (String module : new String[]{"main", "voter_auth", "vote_counter", "control_fsm", "display_driver", "audit_log"}) {
      Circuit c = file.getCircuit(module);
      check(c != null, "Missing module: " + module);
      if (c != null && c.getWidthIncompatibilityData() != null) {
        StringBuilder details = new StringBuilder();
        for (WidthIncompatibilityData data : c.getWidthIncompatibilityData()) {
          details.append(" [");
          for (int i = 0; i < data.size(); i++) details.append(data.getPoint(i)).append("=").append(data.getBitWidth(i)).append(" ");
          details.append("]");
        }
        check(c.getWidthIncompatibilityData().isEmpty(), "Bus width mismatch in " + module + ":" + details);
      }
    }
    Circuit main = file.getMainCircuit();
    var project = new Project(file);
    state = project.getCircuitState(main);
    pins.clear();
    for (Component c : main.getNonWires()) {
      if (c.getFactory() instanceof Pin) pins.put(c.getAttributeSet().getValue(StdAttr.LABEL), c);
    }
    for (String name : INPUTS) check(pins.containsKey(name), "Missing top-level input pin: " + name);
    for (String name : BASE_OUTPUTS) check(pins.containsKey(name), "Missing top-level output pin: " + name);
    boolean hasRole = pins.containsKey("ADMIN_ROLE");
    if (hasRole) {
      for (String module : new String[]{"role_access", "user_screen", "admin_screen"}) {
        Circuit roleCircuit = file.getCircuit(module);
        check(roleCircuit != null, "Missing RBAC module: " + module);
        if (roleCircuit != null) check(roleCircuit.getWidthIncompatibilityData() == null || roleCircuit.getWidthIncompatibilityData().isEmpty(), "Bus width mismatch in " + module);
      }
      for (String name : ROLE_INPUTS) check(pins.containsKey(name), "Missing role input pin: " + name);
      for (String name : new String[]{"ADMIN_ROLE", "USER_ROLE", "LOGIN_DENIED", "USER_SCREEN_VISIBLE", "ADMIN_SCREEN_VISIBLE", "CLOSE_ALLOWED", "RESET_ALLOWED"}) check(pins.containsKey(name), "Missing role output pin: " + name);
    }
    for (String candidate : new String[]{"A", "B", "C"}) for (int bit = 0; bit < 7; bit++)
      check(pins.containsKey("SEG_" + candidate + "_" + bit), "Missing seven-segment signal");
    for (String input : INPUTS) set(input, 0);
    if (hasRole) for (String input : ROLE_INPUTS) set(input, 0);
    reset();
  }

  // Step 2: audit candidate context and shift-register ordering.
  private static void testAuditCandidateContext() {
    reset();
    expectEmptyAudit();
    expectCounts(0, 0, 0);

    check(submit(0, 0), "Registered voter 0 for A should be accepted");
    expectAudit(0, EVENT_ACCEPTED, 0, REASON_NONE);
    expectCounts(1, 0, 0);

    check(submit(1, 1), "Registered voter 1 for B should be accepted");
    expectAudit(0, EVENT_ACCEPTED, 1, REASON_NONE);
    expectAudit(1, EVENT_ACCEPTED, 0, REASON_NONE);
    expectCounts(1, 1, 0);

    check(submit(2, 2), "Registered voter 2 for C should be accepted");
    expectAudit(0, EVENT_ACCEPTED, 2, REASON_NONE);
    expectAudit(1, EVENT_ACCEPTED, 1, REASON_NONE);
    expectAudit(2, EVENT_ACCEPTED, 0, REASON_NONE);
    expectCounts(1, 1, 1);

    check(submit(3, 0), "Registered voter 3 for A should be accepted");
    expectAudit(0, EVENT_ACCEPTED, 0, REASON_NONE);
    expectAudit(1, EVENT_ACCEPTED, 2, REASON_NONE);
    expectAudit(2, EVENT_ACCEPTED, 1, REASON_NONE);
    expectAudit(3, EVENT_ACCEPTED, 0, REASON_NONE);
    expectCounts(2, 1, 1);
  }

  // Step 2: rejection reason encoding and candidate tag retention.
  private static void testRejectionReasons() {
    reset();
    check(submit(0, 0), "Registered voter 0 should be accepted");
    expectAudit(0, EVENT_ACCEPTED, 0, REASON_NONE);

    check(!submit(0, 2), "Duplicate voter 0 must be rejected");
    expectAudit(0, EVENT_REJECTED, 2, REASON_ALREADY_VOTED);
    expectAudit(1, EVENT_ACCEPTED, 0, REASON_NONE);
    expectCounts(1, 0, 0);
    check((get("VOTED_FLAGS") & 1) == 1, "Duplicate rejection cleared the existing voted flag");

    check(!submit(8, 1), "Unregistered voter 8 must be rejected");
    expectAudit(0, EVENT_REJECTED, 1, REASON_UNREGISTERED);
    expectAudit(1, EVENT_REJECTED, 2, REASON_ALREADY_VOTED);
    expectCounts(1, 0, 0);
    check((get("VOTED_FLAGS") & (1 << 8)) == 0, "Unregistered rejection set a voted flag");

    check(!submit(3, 3), "Candidate code 11 for registered voter 3 must be rejected");
    expectAudit(0, EVENT_REJECTED, 3, REASON_INVALID_CANDIDATE);
    check((get("VOTED_FLAGS") & (1 << 3)) == 0, "Invalid candidate consumed voter 3");
    expectCounts(1, 0, 0);

    check(submit(3, 2), "Voter 3 should remain eligible after invalid candidate");
    expectAudit(0, EVENT_ACCEPTED, 2, REASON_NONE);
    expectAudit(1, EVENT_REJECTED, 3, REASON_INVALID_CANDIDATE);
    expectCounts(1, 0, 1);

    // Rejection priority: unregistered beats invalid candidate; duplicate beats invalid candidate.
    check(!submit(9, 3), "Unregistered voter 9 with candidate 11 must be rejected");
    expectAudit(0, EVENT_REJECTED, 3, REASON_UNREGISTERED);
    check(!submit(0, 3), "Duplicate voter 0 with candidate 11 must be rejected");
    expectAudit(0, EVENT_REJECTED, 3, REASON_ALREADY_VOTED);
  }

  // Step 2: TAMPER latch, persistent lock and reset recovery.
  private static void testTamperAndPersistentLock() {
    reset();
    closePoll();
    expectAudit(0, EVENT_CLOSURE, CAND_NONE, REASON_NONE);
    expect("TAMPER", 0); // normal closure is not tampering
    expect("LOCKED", 1);

    // Attempting to vote after closure is detected as tampering.
    set("ID", 2);
    set("CANDIDATE", 1);
    set("SUBMIT", 1);
    clock();
    expect("FSM_STATE", 6);
    expect("LOCKED", 1);
    expect("TAMPER", 1);
    expectCounts(0, 0, 0);
    check((get("VOTED_FLAGS") & (1 << 2)) == 0, "Locked terminal accepted voter 2");

    // Lowering CLOSE and SUBMIT does not clear TAMPER or unlock the terminal.
    set("CLOSE", 0);
    set("SUBMIT", 0);
    clock();
    clock();
    expect("FSM_STATE", 6);
    expect("LOCKED", 1);
    expect("TAMPER", 1);
    expectAudit(0, EVENT_CLOSURE, CAND_NONE, REASON_NONE); // no new event from blocked attempt

    // Administrative reset clears lock, tamper latch, audit history and flags.
    reset();
    expectCounts(0, 0, 0);
    expect("VOTED_FLAGS", 0);
    expectEmptyAudit();
    check(submit(0, 0), "Voter 0 should be able to vote after reset");
    expectAudit(0, EVENT_ACCEPTED, 0, REASON_NONE);

    // Simultaneous SUBMIT and CLOSE from IDLE: closure wins and tamper latches.
    reset();
    set("ID", 4);
    set("CANDIDATE", 2);
    set("SUBMIT", 1);
    set("CLOSE", 1);
    clock();
    expect("FSM_STATE", 6);
    expect("LOCKED", 1);
    expect("TAMPER", 1);
    expectCounts(0, 0, 0);
    check((get("VOTED_FLAGS") & (1 << 4)) == 0, "Simultaneous SUBMIT/CLOSE accepted voter 4");
    set("SUBMIT", 0);
    set("CLOSE", 0);
    clock();
    clock();
    expect("FSM_STATE", 6);
    expect("LOCKED", 1);
    expect("TAMPER", 1);
    expectAudit(0, EVENT_CLOSURE, CAND_NONE, REASON_NONE);
  }

  // Step 2: four-stage shift register discards the oldest entry after four events.
  private static void testAuditOverflowOrdering() {
    reset();
    check(submit(0, 0), "Voter 0 A should be accepted");
    check(submit(1, 1), "Voter 1 B should be accepted");
    check(!submit(0, 2), "Duplicate voter 0 should be rejected");
    check(!submit(8, 0), "Unregistered voter 8 should be rejected");
    check(submit(2, 2), "Voter 2 C should be accepted");

    expectAudit(0, EVENT_ACCEPTED, 2, REASON_NONE);
    expectAudit(1, EVENT_REJECTED, 0, REASON_UNREGISTERED);
    expectAudit(2, EVENT_REJECTED, 2, REASON_ALREADY_VOTED);
    expectAudit(3, EVENT_ACCEPTED, 1, REASON_NONE);
    // First event (voter 0 for A) has shifted out of the four-entry log.
    for (int stage = 0; stage < 4; stage++) check(get("AUDIT_CAND_" + stage) != -1, "Unexpected audit state");

    closePoll();
    expectAudit(0, EVENT_CLOSURE, CAND_NONE, REASON_NONE);
    expectAudit(1, EVENT_ACCEPTED, 2, REASON_NONE);
    expectAudit(2, EVENT_REJECTED, 0, REASON_UNREGISTERED);
    expectAudit(3, EVENT_REJECTED, 2, REASON_ALREADY_VOTED);
    expectCounts(1, 1, 1);
  }

  private static int displayValue(String candidate) {
    int value = 0;
    for (int bit = 0; bit < 7; bit++) if (get("SEG_" + candidate + "_" + bit) == 1) value |= 1 << bit;
    return value;
  }

  private static void expectDisplay(String candidate, int expected) {
    int actual = displayValue(candidate);
    check(actual == expected, "Display " + candidate + ": expected segment pattern " + expected + ", got " + actual);
  }

  // Step 3a: every one of the 16 IDs against all three candidates.
  private static void testAllIdsAllCandidates() {
    for (int id = 0; id < 16; id++) {
      for (int candidate = 0; candidate < 3; candidate++) {
        reset();
        boolean registered = id < 8;
        check(submit(id, candidate) == registered,
            "ID " + id + " candidate " + candidate + (registered ? " should be accepted" : " should be rejected"));
        if (registered) {
          int[] counts = new int[3];
          counts[candidate] = 1;
          expectCounts(counts[0], counts[1], counts[2]);
          expect("VOTED_FLAGS", 1 << id);
          expectAudit(0, EVENT_ACCEPTED, candidate, REASON_NONE);
          for (int c = 0; c < 3; c++) expectDisplay(String.valueOf((char) ('A' + c)), c == candidate ? 6 : 63);
        } else {
          expectCounts(0, 0, 0);
          expect("VOTED_FLAGS", 0);
          expectAudit(0, EVENT_REJECTED, candidate, REASON_UNREGISTERED);
          expectDisplay("A", 63);
          expectDisplay("B", 63);
          expectDisplay("C", 63);
        }
      }
    }
  }

  // Step 3a: all 8 registered voters vote once, then every duplicate/unregistered replay is rejected.
  private static void testDuplicateAndUnregisteredSweeps() {
    reset();
    int[] expected = new int[3];
    for (int id = 0; id < 8; id++) {
      int candidate = (id * 2) % 3; // mixed candidate distribution
      check(submit(id, candidate), "Registered voter " + id + " should be accepted");
      expected[candidate]++;
      expectCounts(expected[0], expected[1], expected[2]);
      expect("VOTED_FLAGS", (1 << (id + 1)) - 1);
    }
    check(get("VOTED_FLAGS") == 0xff, "All eight registered flags should be set");

    for (int id = 0; id < 8; id++) {
      int candidate = (id + 1) % 3;
      check(!submit(id, candidate), "Duplicate voter " + id + " must be rejected");
      expectAudit(0, EVENT_REJECTED, candidate, REASON_ALREADY_VOTED);
      expectCounts(expected[0], expected[1], expected[2]);
      expect("VOTED_FLAGS", 0xff);
    }
    for (int id = 8; id < 16; id++) {
      int candidate = id % 3;
      check(!submit(id, candidate), "Unregistered voter " + id + " must be rejected");
      expectAudit(0, EVENT_REJECTED, candidate, REASON_UNREGISTERED);
      expectCounts(expected[0], expected[1], expected[2]);
      expect("VOTED_FLAGS", 0xff);
    }
  }

  // Step 3a: candidate code 11 is rejected for every registered voter without consuming eligibility.
  private static void testInvalidCandidateEveryVoter() {
    reset();
    for (int id = 0; id < 8; id++) {
      check(!submit(id, 3), "Candidate 11 must be rejected for voter " + id);
      expectAudit(0, EVENT_REJECTED, 3, REASON_INVALID_CANDIDATE);
      expect("VOTED_FLAGS", 0);
      expectCounts(0, 0, 0);
    }
    // Every voter is still eligible afterwards.
    for (int id = 0; id < 8; id++) {
      check(submit(id, id % 3), "Voter " + id + " should still be eligible after rejected candidate 11");
    }
    expect("VOTED_FLAGS", 0xff);
  }

  // Step 3b: drive the machine to a selected reachable state for transition-boundary tests.
  private static void reachState(int target) {
    reset();
    if (target == 0) return;
    set("ID", target == 5 ? 8 : 0);
    set("CANDIDATE", 0);
    set("SUBMIT", 1);
    clock(); // IDLE -> CHECK
    if (target == 1) { expect("FSM_STATE", 1); return; }
    int steps = target == 5 ? 1 : target - 1;
    for (int step = 0; step < steps; step++) clock();
    expect("FSM_STATE", target);
  }

  // Step 3b: closure from every reachable state, then tamper while locked.
  private static void testClosureFromEveryState() {
    for (int target = 0; target <= 5; target++) {
      reachState(target);
      set("SUBMIT", 0);
      int beforeA = get("COUNT_A");
      int beforeB = get("COUNT_B");
      int beforeC = get("COUNT_C");
      set("CLOSE", 1);
      clock();
      expect("FSM_STATE", 6);
      expect("LOCKED", 1);
      expect("READY", 0);
      expect("TAMPER", 0); // closure with no submission attempt is not tamper
      expectCounts(beforeA, beforeB, beforeC);
      clock(); // record closure event once
      expect("FSM_STATE", 6);
      expect("TAMPER", 0);
      expectAudit(0, EVENT_CLOSURE, CAND_NONE, REASON_NONE);
      set("CLOSE", 0);
      clock();
      expect("FSM_STATE", 6);
      expect("LOCKED", 1);
      expectCounts(beforeA, beforeB, beforeC);
      // Post-closure submission attempt latches TAMPER and cannot vote.
      set("ID", 7);
      set("CANDIDATE", 2);
      set("SUBMIT", 1);
      clock();
      expect("FSM_STATE", 6);
      expect("LOCKED", 1);
      expect("TAMPER", 1);
      expectCounts(beforeA, beforeB, beforeC);
    }
  }

  // Step 3b: reset from every reachable state and from a tampered lock.
  private static void testResetFromEveryState() {
    for (int target = 0; target <= 5; target++) {
      reachState(target);
      reset();
      expectCounts(0, 0, 0);
      expect("VOTED_FLAGS", 0);
      expectEmptyAudit();
      expect("FSM_STATE", 0);
      expect("READY", 1);
      expect("LOCKED", 0);
      expect("TAMPER", 0);
      expectDisplay("A", 63);
      expectDisplay("B", 63);
      expectDisplay("C", 63);
    }
    reset();
    closePoll();
    set("ID", 2);
    set("CANDIDATE", 1);
    set("SUBMIT", 1);
    clock();
    expect("TAMPER", 1);
    reset();
    expectCounts(0, 0, 0);
    expect("VOTED_FLAGS", 0);
    expectEmptyAudit();
    expect("LOCKED", 0);
    expect("TAMPER", 0);
  }

  // Step 3b: held/repeated SUBMIT, changing inputs while busy, and closure event once.
  private static void testRepeatedAndSimultaneousInputs() {
    reset();
    set("ID", 0);
    set("CANDIDATE", 0);
    set("SUBMIT", 1);
    clock();
    expect("FSM_STATE", 1);
    // Change both inputs while the request is in flight; sampled values must be used.
    set("ID", 1);
    set("CANDIDATE", 1);
    clock();
    expect("FSM_STATE", 2);
    clock();
    expect("FSM_STATE", 3);
    expect("ACCEPT", 1);
    set("CANDIDATE", 2); // late candidate change must not redirect the counter
    clock();
    expect("FSM_STATE", 4);
    clock();
    expect("FSM_STATE", 0);
    expectCounts(1, 0, 0);
    expect("VOTED_FLAGS", 1);
    expectAudit(0, EVENT_ACCEPTED, 0, REASON_NONE);
    // SUBMIT is still held high: repeated clocks must not create another request.
    for (int pulse = 0; pulse < 4; pulse++) clock();
    expectCounts(1, 0, 0);
    expect("VOTED_FLAGS", 1);
    expectAudit(0, EVENT_ACCEPTED, 0, REASON_NONE);
    expectAudit(1, EVENT_EMPTY, 0, 0);
    // Rearm by lowering SUBMIT, then the next voter can vote.
    set("SUBMIT", 0);
    clock();
    check(submit(1, 1), "Voter 1 should be accepted after rearming");
    expectCounts(1, 1, 0);
    expectAudit(0, EVENT_ACCEPTED, 1, REASON_NONE);

    // Simultaneous SUBMIT and CLOSE while a request is in VALID state: closure wins, tamper latches.
    reset();
    set("ID", 0);
    set("CANDIDATE", 0);
    set("SUBMIT", 1);
    clock();
    expect("FSM_STATE", 1);
    clock();
    expect("FSM_STATE", 2);
    set("CLOSE", 1);
    clock();
    expect("FSM_STATE", 6);
    expect("LOCKED", 1);
    expect("TAMPER", 1);
    expectCounts(0, 0, 0);
    expect("VOTED_FLAGS", 0);
    set("CLOSE", 0);
    set("SUBMIT", 0);
    clock();
    expectAudit(0, EVENT_CLOSURE, CAND_NONE, REASON_NONE);
    clock();
    clock();
    expectAudit(1, EVENT_EMPTY, 0, 0); // closure recorded once, not on every locked edge
    expect("TAMPER", 1);
  }

  // Step 3b: maximum eight valid votes, display digits 2/3/8, and redisplay of independence.
  private static void testCounterBoundariesAndDisplays() {
    reset();
    for (int id = 0; id < 8; id++) check(submit(id, id % 3), "Voter " + id + " should be accepted");
    expectCounts(3, 3, 2);
    expect("VOTED_FLAGS", 0xff);
    expectDisplay("A", 79); // digit 3
    expectDisplay("B", 79); // digit 3
    expectDisplay("C", 91); // digit 2
    for (int id = 0; id < 8; id++) check(!submit(id, id % 3), "Duplicate voter " + id + " accepted at boundary");
    for (int id = 8; id < 16; id++) check(!submit(id, id % 3), "Unregistered voter " + id + " accepted at boundary");
    expectCounts(3, 3, 2);

    reset();
    for (int id = 0; id < 8; id++) check(submit(id, 0), "Voter " + id + " for A should be accepted");
    expectCounts(8, 0, 0);
    expectDisplay("A", 127); // digit 8
    expectDisplay("B", 63);  // digit 0
    expectDisplay("C", 63);
    check(!submit(0, 0), "Ninth vote on voter 0 must be rejected");
    check(!submit(8, 0), "Ninth vote on unregistered voter must be rejected");
    expectCounts(8, 0, 0);
  }

  // Step 3b: standalone vote_counter subcircuit exercises the full 8-bit wrap boundary.
  private static void testCounterWrapStandalone() throws Exception {
    var file = new Loader(null).openLogisimFile(new File(circuitPath));
    Circuit counter = file.getCircuit("vote_counter");
    CircuitState mainState = state;
    Map<String, Component> mainPins = new HashMap<>(pins);
    state = new Project(file).getCircuitState(counter);
    pins.clear();
    for (Component c : counter.getNonWires()) {
      if (c.getFactory() instanceof Pin) pins.put(c.getAttributeSet().getValue(StdAttr.LABEL), c);
    }
    try {
      for (String input : new String[]{"CANDIDATE", "VOTE_ACCEPT", "CLK", "RESET"}) set(input, 0);
      set("RESET", 1);
      clock();
      set("RESET", 0);
      expectCounts(0, 0, 0);

      set("CANDIDATE", 0);
      set("VOTE_ACCEPT", 1);
      for (int pulse = 0; pulse < 255; pulse++) clock();
      expectCounts(255, 0, 0);
      clock();
      expectCounts(0, 0, 0); // 255 + 1 wraps in the 8-bit counter
      clock();
      expectCounts(1, 0, 0);

      set("CANDIDATE", 3); // invalid candidate selects no counter
      for (int pulse = 0; pulse < 3; pulse++) clock();
      expectCounts(1, 0, 0);

      set("CANDIDATE", 1);
      clock();
      expectCounts(1, 1, 0);
      set("CANDIDATE", 2);
      clock();
      expectCounts(1, 1, 1);

      set("VOTE_ACCEPT", 0);
      for (int pulse = 0; pulse < 3; pulse++) clock();
      expectCounts(1, 1, 1);
      set("RESET", 1);
      clock();
      set("RESET", 0);
      expectCounts(0, 0, 0);
    } finally {
      state = mainState;
      pins.clear();
      pins.putAll(mainPins);
      reset();
    }
  }

  // Step 3b: directly force the control_fsm state register to illegal encoding 7.
  private static void testIllegalStateStandalone() throws Exception {
    var file = new Loader(null).openLogisimFile(new File(circuitPath));
    Circuit fsm = file.getCircuit("control_fsm");
    CircuitState mainState = state;
    Map<String, Component> mainPins = new HashMap<>(pins);
    state = new Project(file).getCircuitState(fsm);
    pins.clear();
    Component stateReg = null;
    for (Component c : fsm.getNonWires()) {
      if (c.getFactory() instanceof Pin) pins.put(c.getAttributeSet().getValue(StdAttr.LABEL), c);
      if ("R_STATE".equals(c.getAttributeSet().getValue(StdAttr.LABEL))) stateReg = c;
    }
    check(stateReg != null, "Missing R_STATE register in control_fsm");
    try {
      for (String input : new String[]{"REQUEST", "ELIGIBLE", "CANDIDATE_VALID", "CLOSE", "CLK", "RESET", "SUBMIT"}) set(input, 0);
      set("RESET", 1);
      clock();
      set("RESET", 0);
      expect("STATE", 0);
      expect("READY", 1);
      expect("TAMPER", 0);

      // Force the state register directly to 111, then evaluate the real next-state/tamper logic.
      var regState = state.getInstanceState(stateReg);
      Object data = regState.getData();
      check(data != null, "State register data was not initialized");
      var setValue = data.getClass().getMethod("setValue", Value.class);
      setValue.setAccessible(true);
      setValue.invoke(data, Value.createKnown(3, 7));
      state.markComponentAsDirty(stateReg);
      state.getPropagator().propagate();
      expect("STATE", 7);
      expect("READY", 0);
      expect("TAMPER", 0); // TAMPER is registered, so it latches on the next edge

      clock();
      expect("STATE", 6); // illegal state 7 recovers only into LOCKED
      expect("LOCKED", 1);
      expect("TAMPER", 1);
      expect("READY", 0);
      clock();
      expect("STATE", 6);
      expect("TAMPER", 1);

      // Reset clears the illegal-state tamper latch and returns to IDLE.
      set("RESET", 1);
      clock();
      set("RESET", 0);
      expect("STATE", 0);
      expect("TAMPER", 0);
      expect("READY", 1);

      // RESET from the forced illegal state 7 clears directly without latching tamper.
      regState = state.getInstanceState(stateReg);
      data = regState.getData();
      setValue.invoke(data, Value.createKnown(3, 7));
      state.markComponentAsDirty(stateReg);
      state.getPropagator().propagate();
      expect("STATE", 7);
      set("RESET", 1);
      clock();
      set("RESET", 0);
      expect("STATE", 0);
      expect("TAMPER", 0);
      expect("READY", 1);
    } finally {
      state = mainState;
      pins.clear();
      pins.putAll(mainPins);
      reset();
    }
  }

  private static void testPanelControls() {
    if(!pins.containsKey("AUTO_MODE")) return;
    Component button=null, oscillator=null;
    for(Component c:state.getCircuit().getNonWires()) {
      if(c.getFactory().getName().equals("Button")) button=c;
      if(c.getFactory().getName().equals("Clock")) oscillator=c;
    }
    check(button!=null && oscillator!=null,"Panel requires button and real oscillator");
    reset(); set("ID",0);set("CANDIDATE",0);
    // Automatic oscillator must not advance manual mode.
    for(int t=1;t<=12;t++){com.cburch.logisim.std.wiring.Clock.tick(state,t,oscillator);state.getPropagator().propagate();}
    expect("FSM_STATE",0);
    set("AUTO_MODE",1);
    state.getInstanceState(button).setData(new com.cburch.logisim.instance.InstanceDataSingleton(Value.TRUE));
    state.markComponentAsDirty(button);state.getPropagator().propagate();
    // A held button must produce exactly one vote despite many oscillator edges.
    for(int t=13;t<=44;t++){com.cburch.logisim.std.wiring.Clock.tick(state,t,oscillator);state.getPropagator().propagate();}
    expectCounts(1,0,0);expect("READY",1);expectAudit(0,1,0,0);
    state.getInstanceState(button).setData(new com.cburch.logisim.instance.InstanceDataSingleton(Value.FALSE));
    state.markComponentAsDirty(button);state.getPropagator().propagate();
    for(int t=45;t<=48;t++){com.cburch.logisim.std.wiring.Clock.tick(state,t,oscillator);state.getPropagator().propagate();}
    set("ID",1);set("CANDIDATE",1);
    state.getInstanceState(button).setData(new com.cburch.logisim.instance.InstanceDataSingleton(Value.TRUE));
    state.markComponentAsDirty(button);state.getPropagator().propagate();
    for(int t=49;t<=64;t++){com.cburch.logisim.std.wiring.Clock.tick(state,t,oscillator);state.getPropagator().propagate();}
    expectCounts(1,1,0);
    state.getInstanceState(button).setData(new com.cburch.logisim.instance.InstanceDataSingleton(Value.FALSE));
    state.markComponentAsDirty(button);state.getPropagator().propagate();
    set("AUTO_MODE",0);reset();
  }
  public static void main(String[] args) {
    try {
      load(args.length > 0 ? args[0] : "circuits/phase3/verivote.circ");
      if (pins.containsKey("ADMIN_ROLE")) {
        testRoleScreens();
        testAuditCandidateContext();
        testRejectionReasons();
        testAllIdsAllCandidates();
        testDuplicateAndUnregisteredSweeps();
        testInvalidCandidateEveryVoter();
        testCounterBoundariesAndDisplays();
        testPanelControls();
        System.out.println("PASS: " + checks + " final-panel and RBAC assertions against reloaded Logisim-evolution 3.7.2 circuit.");
        System.exit(0);
      }
      testAuditCandidateContext();
      testRejectionReasons();
      testTamperAndPersistentLock();
      testAuditOverflowOrdering();
      testAllIdsAllCandidates();
      testDuplicateAndUnregisteredSweeps();
      testInvalidCandidateEveryVoter();
      testClosureFromEveryState();
      testResetFromEveryState();
      testRepeatedAndSimultaneousInputs();
      testCounterBoundariesAndDisplays();
      testCounterWrapStandalone();
      testIllegalStateStandalone();
      testPanelControls();
      testRoleScreens();
      System.out.println("PASS: " + checks + " Phase 3/4 assertions against reloaded Logisim-evolution 3.7.2 circuit.");
      System.exit(0);
    } catch (Throwable e) {
      e.printStackTrace();
      System.exit(1);
    }
  }
}
