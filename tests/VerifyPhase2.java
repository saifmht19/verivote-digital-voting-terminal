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

/** Integration tests drive the saved Phase 2 hardware through Logisim's engine. */
public final class VerifyPhase2 {
  private static CircuitState state;
  private static final Map<String, Component> pins = new HashMap<>();
  private static int checks;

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
    return (int) state.getValue(pins.get(name).getLocation()).toLongValue();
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

  private static void reset() {
    set("SUBMIT", 0);
    set("CLOSE", 0);
    set("RESET", 1);
    clock();
    set("RESET", 0);
    expect("FSM_STATE", 0);
    expect("READY", 1);
    expect("LOCKED", 0);
  }

  private static boolean submit(int id, int candidate) {
    set("SUBMIT", 0);
    clock(); // rearm the edge detector
    set("ID", id);
    set("CANDIDATE", candidate);
    set("SUBMIT", 1);
    clock();
    expect("FSM_STATE", 1); // IDLE -> CHECK, while the inputs are sampled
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

  private static void expectCounts(int a, int b, int c) {
    expect("COUNT_A", a);
    expect("COUNT_B", b);
    expect("COUNT_C", c);
  }

  private static int displayValue(String candidate) {
    int value = 0;
    for (int bit = 0; bit < 7; bit++) if (get("SEG_" + candidate + "_" + bit) == 1) value |= 1 << bit;
    return value;
  }

  public static void main(String[] args) {
    try {
      var file = new Loader(null).openLogisimFile(new File(args.length > 0 ? args[0] : "circuits/phase2/verivote.circ"));
      for (String module : new String[]{"main", "voter_auth", "vote_counter", "control_fsm", "display_driver", "audit_log"}) {
        Circuit c = file.getCircuit(module);
        check(c != null, "Missing module: " + module);
        if (c.getWidthIncompatibilityData() != null) {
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
      for (Component c : main.getNonWires()) {
        if (c.getFactory() instanceof Pin) pins.put(c.getAttributeSet().getValue(StdAttr.LABEL), c);
      }
      for (String name : new String[]{"ID", "CANDIDATE", "CLK", "RESET", "SUBMIT", "CLOSE",
          "COUNT_A", "COUNT_B", "COUNT_C", "READY", "VALID", "INVALID", "LOCKED", "ACCEPT", "VOTED_FLAGS",
          "FSM_STATE", "AUDIT_0", "AUDIT_1", "AUDIT_2", "AUDIT_3"})
        check(pins.containsKey(name), "Missing top-level interface pin: " + name);
      for (String candidate : new String[]{"A", "B", "C"}) for (int bit = 0; bit < 7; bit++)
        check(pins.containsKey("SEG_" + candidate + "_" + bit), "Missing seven-segment signal");

      for (String input : new String[]{"ID", "CANDIDATE", "CLK", "RESET", "SUBMIT", "CLOSE"}) set(input, 0);
      reset();
      expectCounts(0, 0, 0);
      expectDisplay("A", 63); // BCD zero = segments A-F on
      expectDisplay("B", 63);
      expectDisplay("C", 63);
      clock();
      expect("FSM_STATE", 0); // IDLE self-loop

      check(submit(0, 0), "Registered voter 0 should be accepted");
      expectCounts(1, 0, 0);
      expect("VOTED_FLAGS", 1);
      expect("AUDIT_0", 1); // accepted event = 01
      int oneDisplay = displayValue("A");
      check(oneDisplay == 6, "Display A does not show digit 1: " + oneDisplay);

      check(!submit(0, 1), "Duplicate voter must be rejected");
      expectCounts(1, 0, 0);
      expect("AUDIT_0", 2); // invalid event = 10
      expect("AUDIT_1", 1);

      check(!submit(8, 2), "Unregistered voter must be rejected");
      expectCounts(1, 0, 0);
      check(!submit(3, 3), "Candidate code 11 must be rejected");
      check((get("VOTED_FLAGS") & (1 << 3)) == 0, "Invalid candidate consumed voter 3");
      check(submit(3, 2), "Voter 3 should remain eligible after invalid candidate");
      expectCounts(1, 0, 1);
      check(displayValue("A") == oneDisplay, "Display for count 1 changed unexpectedly");

      // A held submit remains one request even if the operator changes ID.
      set("ID", 1);
      clock();
      clock();
      expectCounts(1, 0, 1);
      check(submit(1, 1), "A rearmed voter should be accepted");
      expectCounts(1, 1, 1);

      // Exercise every registered address, the 8-vote boundary, and the display path.
      reset();
      for (int id = 0; id < 8; id++) check(submit(id, 0), "Registered ID " + id + " should be accepted");
      expectCounts(8, 0, 0);
      expect("VOTED_FLAGS", 0xff);
      int eightDisplay = displayValue("A");
      check(eightDisplay == 127, "Display A does not show digit 8: " + eightDisplay);
      check(eightDisplay != oneDisplay, "Seven-segment digit did not change from 1 to 8");
      for (int id = 8; id < 16; id++) check(!submit(id, id % 3), "Unregistered ID " + id + " was accepted");
      expectCounts(8, 0, 0);

      // Repeating a request for any registered address leaves the totals unchanged.
      for (int id = 0; id < 8; id++) check(!submit(id, id % 3), "Duplicate ID " + id + " was accepted");
      expectCounts(8, 0, 0);

      set("CLOSE", 1);
      clock();
      expect("FSM_STATE", 6);
      expect("LOCKED", 1);
      set("CLOSE", 0);
      expect("READY", 0);
      clock();
      expect("AUDIT_0", 3); // closure event = 11, recorded once on lock entry
      expect("AUDIT_1", 2);
      set("ID", 2);
      set("CANDIDATE", 1);
      set("SUBMIT", 1);
      clock();
      expect("FSM_STATE", 6);
      expectCounts(8, 0, 0);
      reset();
      expectCounts(0, 0, 0);
      expect("VOTED_FLAGS", 0);
      expect("AUDIT_0", 0);
      expect("LOCKED", 0);
      for (int target = 0; target <= 5; target++) {
        reset(); set("ID", target == 5 ? 8 : 0); set("CANDIDATE", 0);
        if (target != 0) {
          set("SUBMIT", 1); clock();
          int steps = target == 5 ? 1 : target - 1;
          for (int step = 0; step < steps; step++) clock();
        }
        expect("FSM_STATE", target);
        int before = get("COUNT_A");
        set("SUBMIT", 1); set("CLOSE", 1); clock();
        expect("FSM_STATE", 6); expect("LOCKED", 1); expect("COUNT_A", before);
        set("CLOSE", 0); clock(); clock(); expect("FSM_STATE", 6);
      }
      reset(); set("ID", 0); set("CANDIDATE", 0); set("SUBMIT", 1); clock();
      set("SUBMIT", 0); clock(); expect("FSM_STATE", 2);
      set("ID", 8); set("CANDIDATE", 1); set("SUBMIT", 1); clock();
      clock(); clock(); expectCounts(1, 0, 0); expect("VOTED_FLAGS", 1);
      System.out.println("PASS: " + checks + " Phase 2 assertions against reloaded Logisim-evolution 3.7.2 circuits.");
      System.exit(0);
    } catch (Throwable e) {
      e.printStackTrace();
      System.exit(1);
    }
  }

  private static void expectDisplay(String candidate, int expected) {
    int actual = displayValue(candidate);
    check(actual == expected, "Display " + candidate + ": expected segment pattern " + expected + ", got " + actual);
  }
}
