import com.cburch.logisim.circuit.*;
import com.cburch.logisim.comp.*;
import com.cburch.logisim.data.*;
import com.cburch.logisim.file.*;
import com.cburch.logisim.instance.*;
import com.cburch.logisim.std.memory.MemContents;
import com.cburch.logisim.std.memory.Rom;
import com.cburch.logisim.tools.*;
import java.io.File;
import java.io.IOException;
import java.util.*;

/** Builds Phase 3 as a real, hierarchical Logisim project. */
public final class BuildPhase3 {
  private static final Loader LOADER = new Loader(null);
  private static final LogisimFile FILE = LogisimFile.createNew(LOADER, null);
  private static final Map<String, ComponentFactory> FACTORIES = new HashMap<>();

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static void set(AttributeSet set, String name, String value) {
    for (Attribute a : set.getAttributes()) {
      if (a.getName().equals(name)) {
        set.setValue(a, a.parse(value));
        return;
      }
    }
    throw new IllegalArgumentException("Unsupported attribute: " + name);
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static void setObject(AttributeSet set, String name, Object value) {
    for (Attribute a : set.getAttributes()) {
      if (a.getName().equals(name)) {
        set.setValue(a, value);
        return;
      }
    }
    throw new IllegalArgumentException("Unsupported attribute: " + name);
  }

  private static Circuit addCircuit(String name) {
    Circuit circuit = new Circuit(name, FILE, null);
    FILE.addCircuit(circuit);
    return circuit;
  }

  private static void autoWidth(Circuit circuit) {
    circuit.getStaticAttributes().setValue(CircuitAttributes.NAMED_CIRCUIT_BOX_FIXED_SIZE, Boolean.FALSE);
  }

  private static final class Builder {
    final Circuit circuit;
    final List<Component> parts = new ArrayList<>();
    int slot;
    final int gridX;
    final int gridY;
    final int columns;
    final int stepX;
    final int stepY;

    Builder(Circuit circuit) {
      this.circuit = circuit;
      switch (circuit.getName()) {
        case "main" -> { gridX = 500; gridY = 4200; columns = 4; stepX = 600; stepY = 400; }
        case "voter_auth" -> { gridX = 1800; gridY = 1200; columns = 4; stepX = 500; stepY = 350; }
        case "vote_counter" -> { gridX = 1800; gridY = 1000; columns = 4; stepX = 500; stepY = 350; }
        case "control_fsm" -> { gridX = 1800; gridY = 2200; columns = 4; stepX = 500; stepY = 350; }
        case "audit_log" -> { gridX = 1800; gridY = 800; columns = 4; stepX = 500; stepY = 350; }
        case "role_access" -> { gridX = 700; gridY = 700; columns = 3; stepX = 600; stepY = 450; }
        case "user_screen", "admin_screen" -> { gridX = 700; gridY = 650; columns = 2; stepX = 700; stepY = 350; }
        case "panel_controls" -> { gridX = 700; gridY = 650; columns = 2; stepX = 700; stepY = 350; }
        default -> { gridX = 500; gridY = 300; columns = 4; stepX = 500; stepY = 350; }
      }
    }

    Component at(String type, int x, int y, String... attributes) {
      ComponentFactory factory = FACTORIES.get(type);
      if (factory == null) throw new IllegalArgumentException("Unknown Logisim component: " + type);
      AttributeSet set = factory.createAttributeSet();
      if(factory == com.cburch.logisim.std.base.Text.FACTORY) set(set, com.cburch.logisim.std.base.Text.ATTR_HALIGN.getName(), "left");
      for (int i = 0; i < attributes.length; i += 2) set(set, attributes[i], attributes[i + 1]);
      Component part = factory.createComponent(Location.create(x, y), set);
      parts.add(part);
      return part;
    }

    Component place(String type, String... attributes) {
      int n = slot++;
      return at(type, gridX + (n % columns) * stepX, gridY + (n / columns) * stepY, attributes);
    }

    void net(Component part, int port, String name) {
      if (name == null) return;
      EndData end = part.getEnds().get(port);
      Location p = end.getLocation();
      int dx = end.isOutput() ? 80 : -80;
      Location q = Location.create(p.getX() + dx, p.getY());
      parts.add(Wire.create(p, q));
      at("Tunnel", q.getX(), q.getY(), "label", name,
          "width", Integer.toString(end.getWidth().getWidth()),
          "facing", dx > 0 ? "west" : "east");
    }

    void directTunnel(Component part, int port, String name) {
      EndData end = part.getEnds().get(port);
      Location p = end.getLocation();
      at("Tunnel", p.getX(), p.getY(), "label", name,
          "width", Integer.toString(end.getWidth().getWidth()),
          "facing", end.isOutput() ? "west" : "east");
    }

    Component pin(String name, int width, boolean output, int x, int y) {
      Component part = at("Pin", x, y, "label", name, "width", Integer.toString(width),
          "output", Boolean.toString(output), "facing", output ? "west" : "east");
      net(part, 0, name);
      return part;
    }

    void input(String name, int width, int row) { pin(name, width, false, 200, 120 + row * 80); }
    void output(String name, int width, int row) { pin(name, width, true, 1200, 120 + row * 80); }

    Component constant(String name, int width, long value, int x, int y) {
      Component part = at("Constant", x, y, "width", Integer.toString(width),
          "value", "0x" + Long.toHexString(value));
      net(part, 0, name);
      return part;
    }

    Component gate(String type, String output, int width, String... inputs) {
      String[] attrs = inputs.length > 1
          ? new String[]{"width", Integer.toString(width), "inputs", Integer.toString(inputs.length)}
          : new String[]{"width", Integer.toString(width)};
      Component part = place(type, attrs);
      net(part, 0, output);
      for (int i = 0; i < inputs.length; i++) net(part, i + 1, inputs[i]);
      return part;
    }

    Component equal(String output, String input, String constant, int width) {
      Component part = place("Comparator", "width", Integer.toString(width));
      net(part, 0, input);
      net(part, 1, constant);
      net(part, 3, output);
      return part;
    }

    Component register(String output, String input, String enable, int width) {
      return register(output, input, enable, width, "CLK", "RESET");
    }

    Component register(String output, String input, String enable, int width, String clock, String reset) {
      Component part = place("Register", "width", Integer.toString(width), "label", "R_" + output,
          "appearance", "logisim_evolution");
      net(part, 0, output);
      net(part, 1, input);
      net(part, 2, clock);
      net(part, 3, reset);
      net(part, 4, enable);
      return part;
    }

    void netForSignal(String output, String input) {
      Component buffer = place("Buffer", "width", "1");
      net(buffer, 0, output);
      net(buffer, 1, input);
    }

    Component led(String label, String signal, int x, int y) {
      Component part = at("LED", x, y, "label", label, "facing", "west");
      net(part, 0, signal);
      return part;
    }

    Component splitter(int x, int y, int incoming, int fanout, int... widths) {
      if (fanout != widths.length) throw new IllegalArgumentException("Splitter branch count mismatch");
      ComponentFactory factory = FACTORIES.get("Splitter");
      AttributeSet set = factory.createAttributeSet();
      if(factory == com.cburch.logisim.std.base.Text.FACTORY) set(set, com.cburch.logisim.std.base.Text.ATTR_HALIGN.getName(), "left");
      set(set, "incoming", Integer.toString(incoming));
      set(set, "fanout", Integer.toString(fanout));
      Component part = factory.createComponent(Location.create(x, y), set);
      parts.add(part);
      return part;
    }

    void save() {
      CircuitMutation mutation = new CircuitMutation(circuit);
      mutation.addAll(parts);
      mutation.execute();
      circuit.recalcDefaultShape();
    }

    void addSubcircuit(Circuit module, int x, int y, Map<String, String> signalByPort) {
      SubcircuitFactory factory = module.getSubcircuitFactory();
      Component instance = factory.createComponent(Location.create(x, y), factory.createAttributeSet());
      parts.add(instance);
      SortedMap<Location, Instance> ports = module.getAppearance().getPortOffsets(Direction.EAST);
      int index = 0;
      for (Instance pin : ports.values()) {
        String pinName = pin.getAttributeValue(StdAttr.LABEL);
        String signal = signalByPort.get(pinName);
        if (signal == null) throw new IllegalArgumentException(module.getName() + " port not mapped: " + pinName);
        net(instance, index++, signal);
      }
      if (index != instance.getEnds().size()) throw new IllegalStateException("Port order mismatch for " + module.getName());
    }
  }

  private static void loadFactories() {
    for (Library lib : LOADER.getBuiltin().getLibraries()) {
      for (Tool tool : lib.getTools()) if (tool instanceof AddTool add) FACTORIES.put(add.getName(), add.getFactory());
      if (FILE.getLibrary(lib.getName()) == null) FILE.addLibrary(lib);
    }
    FILE.getOptions().getToolbarData().addTool(LOADER.getBuiltin().getLibrary("Base").getTool("Poke Tool"));
  }

  private static Circuit buildVoterAuth() {
    Circuit c = addCircuit("voter_auth");
    Builder b = new Builder(c);
    b.input("ID", 4, 0);
    b.input("VOTE_ACCEPT", 1, 1);
    b.input("CLK", 1, 2);
    b.input("RESET", 1, 3);
    b.output("ELIGIBLE", 1, 0);
    b.output("VOTED_FLAGS", 16, 1);
    b.output("REGISTERED", 1, 2);

    ComponentFactory romFactory = FACTORIES.get("ROM");
    AttributeSet romAttrs = romFactory.createAttributeSet();
    set(romAttrs, "addrWidth", "4");
    set(romAttrs, "dataWidth", "1");
    set(romAttrs, "appearance", "logisim_evolution");
    MemContents contents = MemContents.create(4, 1);
    for (int id = 0; id < 8; id++) contents.set(id, 1);
    setObject(romAttrs, "contents", contents);
    Component rom = romFactory.createComponent(Location.create(650, 360), romAttrs);
    b.parts.add(rom);
    b.net(rom, 0, "ID");
    b.net(rom, 1, "REGISTERED");

    Component selector = b.at("BitSelector", 1000, 500, "width", "16", "group", "1");
    b.net(selector, 0, "ALREADY_VOTED");
    b.net(selector, 1, "VOTED_FLAGS");
    b.net(selector, 2, "ID");
    b.gate("NOT Gate", "NOT_VOTED", 1, "ALREADY_VOTED");
    b.gate("AND Gate", "ELIGIBLE", 1, "REGISTERED", "NOT_VOTED");

    b.constant("MASK_ONE", 16, 1, 500, 900);
    Component shifter = b.at("Shifter", 760, 900, "width", "16", "shift", "ll");
    b.net(shifter, 0, "MASK_ONE");
    b.net(shifter, 1, "ID");
    b.net(shifter, 2, "WRITE_MASK");
    b.gate("OR Gate", "VOTED_NEXT", 16, "VOTED_FLAGS", "WRITE_MASK");
    b.register("VOTED_FLAGS", "VOTED_NEXT", "VOTE_ACCEPT", 16);
    b.save();
    return c;
  }

  private static Circuit buildVoteCounter() {
    Circuit c = addCircuit("vote_counter");
    Builder b = new Builder(c);
    b.input("CANDIDATE", 2, 0);
    b.input("VOTE_ACCEPT", 1, 1);
    b.input("CLK", 1, 2);
    b.input("RESET", 1, 3);
    b.output("COUNT_A", 8, 0);
    b.output("COUNT_B", 8, 1);
    b.output("COUNT_C", 8, 2);
    b.constant("CAND_A", 2, 0, 460, 800);
    b.constant("CAND_B", 2, 1, 460, 920);
    b.constant("CAND_C", 2, 2, 460, 1040);
    b.constant("ONE8", 8, 1, 460, 1160);
    b.constant("ZERO", 1, 0, 460, 1280);
    b.equal("SELECT_A", "CANDIDATE", "CAND_A", 2);
    b.equal("SELECT_B", "CANDIDATE", "CAND_B", 2);
    b.equal("SELECT_C", "CANDIDATE", "CAND_C", 2);
    for (String candidate : new String[]{"A", "B", "C"}) {
      b.gate("AND Gate", "INC_" + candidate, 1, "VOTE_ACCEPT", "SELECT_" + candidate);
      Component adder = b.place("Adder", "width", "8");
      b.net(adder, 0, "COUNT_" + candidate);
      b.net(adder, 1, "ONE8");
      b.net(adder, 2, "NEXT_" + candidate);
      b.net(adder, 3, "ZERO");
      b.register("COUNT_" + candidate, "NEXT_" + candidate, "INC_" + candidate, 8);
    }
    b.save();
    return c;
  }

  private static Circuit buildControlFsm() {
    Circuit c = addCircuit("control_fsm");
    Builder b = new Builder(c);
    b.input("REQUEST", 1, 0);
    b.input("ELIGIBLE", 1, 1);
    b.input("CANDIDATE_VALID", 1, 2);
    b.input("CLOSE", 1, 3);
    b.input("CLK", 1, 4);
    b.input("RESET", 1, 5);
    b.input("SUBMIT", 1, 6);
    b.output("ACCEPT", 1, 0);
    b.output("READY", 1, 1);
    b.output("VALID", 1, 2);
    b.output("INVALID", 1, 3);
    b.output("LOCKED", 1, 4);
    b.output("STATE", 3, 5);
    b.output("TAMPER", 1, 6);
    b.constant("ONE", 1, 1, 440, 900);
    for (int state = 0; state <= 7; state++) b.constant("STATE_CONST_" + state, 3, state, 440, 1080 + state * 100);
    Component pack = b.splitter(1080, 1580, 3, 3, 1, 1, 1);
    b.net(pack, 0, "STATE_NEXT");
    b.net(pack, 1, "NEXT_BIT0");
    b.net(pack, 2, "NEXT_BIT1");
    b.net(pack, 3, "NEXT_BIT2");
    b.register("STATE", "STATE_NEXT", "ONE", 3);
    for (int state = 0; state <= 7; state++) b.equal("S_" + state, "STATE", "STATE_CONST_" + state, 3);
    b.gate("AND Gate", "CHECK_GO", 1, "ELIGIBLE", "CANDIDATE_VALID");
    b.gate("NOT Gate", "CHECK_FAIL", 1, "CHECK_GO");
    b.gate("AND Gate", "IDLE_REQUEST", 1, "S_0", "REQUEST");
    b.gate("AND Gate", "CHECK_REJECT", 1, "S_1", "CHECK_FAIL");
    b.gate("AND Gate", "CHECK_ACCEPT", 1, "S_1", "CHECK_GO");
    // Tamper events: submit while CLOSE is asserted, submit while LOCKED,
    // or an illegal FSM encoding (state 7). TAMPER latches until RESET.
    b.gate("AND Gate", "TAMPER_CLOSE", 1, "SUBMIT", "CLOSE");
    b.gate("AND Gate", "TAMPER_LOCKED", 1, "SUBMIT", "S_6");
    b.gate("OR Gate", "TAMPER_SET", 1, "TAMPER_CLOSE", "TAMPER_LOCKED", "S_7");
    b.gate("OR Gate", "TAMPER_NEXT", 1, "TAMPER", "TAMPER_SET");
    b.register("TAMPER", "TAMPER_NEXT", "ONE", 1);
    b.gate("OR Gate", "LOCKED_NEXT", 1, "CLOSE", "S_6", "S_7", "TAMPER");
    b.gate("OR Gate", "NORMAL_BIT0", 1, "IDLE_REQUEST", "CHECK_REJECT", "S_2");
    b.gate("NOT Gate", "NOT_LOCKING", 1, "LOCKED_NEXT");
    b.gate("AND Gate", "NEXT_BIT0", 1, "NORMAL_BIT0", "NOT_LOCKING");
    b.gate("OR Gate", "NEXT_BIT1", 1, "CHECK_ACCEPT", "S_2", "LOCKED_NEXT");
    b.gate("OR Gate", "NEXT_BIT2", 1, "CHECK_REJECT", "S_3", "LOCKED_NEXT");
    b.gate("AND Gate", "READY", 1, "S_0", "NOT_CLOSE");
    b.gate("NOT Gate", "NOT_CLOSE", 1, "CLOSE");
    // Moore outputs decode only the registered state.
    b.netForSignal("ACCEPT", "S_3");
    b.netForSignal("VALID", "S_2");
    b.netForSignal("INVALID", "S_5");
    b.netForSignal("LOCKED", "S_6");
    b.save();
    return c;
  }

  private static Circuit buildDisplayDriver() {
    Circuit c = addCircuit("display_driver");
    Builder b = new Builder(c);
    b.input("VALUE", 4, 0);
    for (int i = 0; i < 7; i++) b.output("SEG_" + i, 1, i);
    Component decoder = FACTORIES.get("BCD_to_7_Segment_decoder").createComponent(Location.create(650, 400),
        FACTORIES.get("BCD_to_7_Segment_decoder").createAttributeSet());
    b.parts.add(decoder);
    b.net(decoder, 7, "VALUE");
    for (int i = 0; i < 7; i++) {
      String name = "SEG_" + i;
      b.directTunnel(decoder, i, name);
    }
    b.save();
    return c;
  }

  private static Circuit buildAuditLog() {
    Circuit c = addCircuit("audit_log");
    Builder b = new Builder(c);
    b.input("EVENT", 2, 0);
    b.input("CANDIDATE_CODE", 2, 1);
    b.input("INVALID_REASON", 2, 2);
    b.input("EVENT_ENABLE", 1, 3);
    b.input("CLK", 1, 4);
    b.input("RESET", 1, 5);
    for (int stage = 0; stage < 4; stage++) {
      b.output("AUDIT_" + stage, 2, stage * 3);
      b.output("AUDIT_CAND_" + stage, 2, stage * 3 + 1);
      b.output("AUDIT_REASON_" + stage, 2, stage * 3 + 2);
    }
    // Each 6-bit record is {INVALID_REASON[1:0], CANDIDATE_CODE[1:0], EVENT[1:0]}.
    Component pack = b.splitter(1080, 1100, 6, 3, 2, 2, 2);
    b.net(pack, 0, "RECORD_IN");
    b.net(pack, 1, "EVENT");
    b.net(pack, 2, "CANDIDATE_CODE");
    b.net(pack, 3, "INVALID_REASON");
    b.register("RECORD_0", "RECORD_IN", "EVENT_ENABLE", 6);
    b.register("RECORD_1", "RECORD_0", "EVENT_ENABLE", 6);
    b.register("RECORD_2", "RECORD_1", "EVENT_ENABLE", 6);
    b.register("RECORD_3", "RECORD_2", "EVENT_ENABLE", 6);
    for (int stage = 0; stage < 4; stage++) {
      Component unpack = b.splitter(1800 + stage * 500, 1400, 6, 3, 2, 2, 2);
      b.net(unpack, 0, "RECORD_" + stage);
      b.net(unpack, 1, "AUDIT_" + stage);
      b.net(unpack, 2, "AUDIT_CAND_" + stage);
      b.net(unpack, 3, "AUDIT_REASON_" + stage);
    }
    b.save();
    return c;
  }

  private static Circuit buildMain(Circuit voterAuth, Circuit counter, Circuit fsm, Circuit display, Circuit audit) {
    Circuit c = FILE.getMainCircuit();
    Builder b = new Builder(c);
    c.setName("main");
    b.input("ID", 4, 0);
    b.input("CANDIDATE", 2, 1);
    b.input("CLK", 1, 2);
    b.input("RESET", 1, 3);
    b.input("SUBMIT", 1, 4);
    b.input("CLOSE", 1, 5);
    b.output("COUNT_A", 8, 0);
    b.output("COUNT_B", 8, 1);
    b.output("COUNT_C", 8, 2);
    b.output("READY", 1, 3);
    b.output("VALID", 1, 4);
    b.output("INVALID", 1, 5);
    b.output("LOCKED", 1, 6);
    b.output("ACCEPT", 1, 7);
    b.output("VOTED_FLAGS", 16, 8);
    b.output("FSM_STATE", 3, 9);
    for (int i = 0; i < 4; i++) b.output("AUDIT_" + i, 2, 10 + i);
    int segmentRow = 14;
    for (String candidate : new String[]{"A", "B", "C"})
      for (int bit = 0; bit < 7; bit++) b.output("SEG_" + candidate + "_" + bit, 1, segmentRow++);
    b.output("TAMPER", 1, segmentRow++);
    for (int i = 0; i < 4; i++) b.output("AUDIT_CAND_" + i, 2, segmentRow++);
    for (int i = 0; i < 4; i++) b.output("AUDIT_REASON_" + i, 2, segmentRow++);

    b.constant("ONE", 1, 1, 460, 1800);
    b.constant("ZERO", 1, 0, 460, 1880);
    b.register("HELD", "SUBMIT", "ONE", 1);
    b.gate("NOT Gate", "NOT_HELD", 1, "HELD");
    b.gate("AND Gate", "REQUEST", 1, "SUBMIT", "NOT_HELD", "READY", "NOT_RESET");
    b.register("ID_HOLD", "ID", "REQUEST", 4);
    b.register("CANDIDATE_HOLD", "CANDIDATE", "REQUEST", 2);
    b.constant("CHOICE_A", 2, 0, 460, 2120);
    b.constant("CHOICE_B", 2, 1, 460, 2200);
    b.constant("CHOICE_C", 2, 2, 460, 2280);
    b.equal("IS_A", "CANDIDATE_HOLD", "CHOICE_A", 2);
    b.equal("IS_B", "CANDIDATE_HOLD", "CHOICE_B", 2);
    b.equal("IS_C", "CANDIDATE_HOLD", "CHOICE_C", 2);
    b.gate("OR Gate", "CANDIDATE_VALID", 1, "IS_A", "IS_B", "IS_C");
    b.gate("NOT Gate", "NOT_CLOSE", 1, "CLOSE");
    b.gate("NOT Gate", "NOT_RESET", 1, "RESET");
    b.gate("AND Gate", "VOTE_ACCEPT", 1, "ACCEPT", "NOT_CLOSE", "NOT_RESET");
    b.register("LOCKED_PREV", "LOCKED", "ONE", 1);
    b.gate("NOT Gate", "NOT_LOCKED_PREV", 1, "LOCKED_PREV");
    b.gate("AND Gate", "LOCK_EVENT", 1, "LOCKED", "NOT_LOCKED_PREV");

    // Rejection context: 01 = unregistered ID, 10 = already voted, 11 = invalid candidate.
    // Registered+eligible with a failing check means the candidate code itself is invalid.
    b.gate("NOT Gate", "NOT_REGISTERED", 1, "REGISTERED");
    b.gate("OR Gate", "REASON_BIT0_RAW", 1, "NOT_REGISTERED", "ELIGIBLE");
    b.gate("AND Gate", "REASON_BIT0", 1, "INVALID", "REASON_BIT0_RAW");
    b.gate("AND Gate", "REASON_BIT1", 1, "INVALID", "REGISTERED");
    Component reasonJoiner = b.splitter(6000, 2080, 2, 2, 1, 1);
    b.net(reasonJoiner, 0, "INVALID_REASON_CODE");
    b.net(reasonJoiner, 1, "REASON_BIT0");
    b.net(reasonJoiner, 2, "REASON_BIT1");

    // Candidate-specific audit context. Closure events use 11 = no candidate.
    Component candidateUnpack = b.splitter(6000, 2160, 2, 2, 1, 1);
    b.net(candidateUnpack, 0, "CANDIDATE_HOLD");
    b.net(candidateUnpack, 1, "CAND_HOLD_BIT0");
    b.net(candidateUnpack, 2, "CAND_HOLD_BIT1");
    b.gate("OR Gate", "CAND_AUDIT_BIT0", 1, "CAND_HOLD_BIT0", "LOCK_EVENT");
    b.gate("OR Gate", "CAND_AUDIT_BIT1", 1, "CAND_HOLD_BIT1", "LOCK_EVENT");
    Component candAuditJoiner = b.splitter(6000, 2240, 2, 2, 1, 1);
    b.net(candAuditJoiner, 0, "CAND_AUDIT_CODE");
    b.net(candAuditJoiner, 1, "CAND_AUDIT_BIT0");
    b.net(candAuditJoiner, 2, "CAND_AUDIT_BIT1");

    Map<String, String> auth = Map.of(
        "ID", "ID_HOLD", "VOTE_ACCEPT", "VOTE_ACCEPT", "CLK", "CLK", "RESET", "RESET",
        "ELIGIBLE", "ELIGIBLE", "VOTED_FLAGS", "VOTED_FLAGS", "REGISTERED", "REGISTERED");
    b.addSubcircuit(voterAuth, 2500, 340, auth);
    Map<String, String> control = Map.ofEntries(
        Map.entry("REQUEST", "REQUEST"), Map.entry("ELIGIBLE", "ELIGIBLE"),
        Map.entry("CANDIDATE_VALID", "CANDIDATE_VALID"), Map.entry("CLOSE", "CLOSE"),
        Map.entry("CLK", "CLK"), Map.entry("RESET", "RESET"), Map.entry("SUBMIT", "SUBMIT"),
        Map.entry("ACCEPT", "ACCEPT"),
        Map.entry("READY", "READY"), Map.entry("VALID", "VALID"),
        Map.entry("INVALID", "INVALID"), Map.entry("LOCKED", "LOCKED"),
        Map.entry("STATE", "FSM_STATE"), Map.entry("TAMPER", "TAMPER"));
    b.addSubcircuit(fsm, 3600, 640, control);
    Map<String, String> counterPorts = Map.of(
        "CANDIDATE", "CANDIDATE_HOLD", "VOTE_ACCEPT", "VOTE_ACCEPT", "CLK", "CLK", "RESET", "RESET",
        "COUNT_A", "COUNT_A", "COUNT_B", "COUNT_B", "COUNT_C", "COUNT_C");
    b.addSubcircuit(counter, 4800, 420, counterPorts);

    String[] candidates = {"A", "B", "C"};
    for (int i = 0; i < 3; i++) {
      String name = candidates[i];
      Component lowNibble = b.at("BitSelector", 6000, 320 + i * 420, "width", "8", "group", "4");
      b.net(lowNibble, 0, "COUNT_" + name + "_NIBBLE");
      b.net(lowNibble, 1, "COUNT_" + name);
      b.net(lowNibble, 2, "ZERO");
      Map<String, String> displayPorts = new HashMap<>();
      displayPorts.put("VALUE", "COUNT_" + name + "_NIBBLE");
      for (int bit = 0; bit < 7; bit++) displayPorts.put("SEG_" + bit, "SEG_" + name + "_" + bit);
      b.addSubcircuit(display, 6800, 320 + i * 420, displayPorts);
      Component sevenSeg = b.at("7-Segment Display", 8200, 340 + i * 420);
      for (int bit = 0; bit < 7; bit++) b.directTunnel(sevenSeg, bit, "SEG_" + name + "_" + bit);
      b.directTunnel(sevenSeg, 7, "ZERO");
    }

    Component eventJoiner = b.splitter(6000, 1840, 2, 2, 1, 1);
    b.net(eventJoiner, 0, "EVENT_CODE");
    b.net(eventJoiner, 1, "EVENT_BIT0");
    b.net(eventJoiner, 2, "EVENT_BIT1");
    b.gate("OR Gate", "EVENT_ENABLE", 1, "VOTE_ACCEPT", "INVALID", "LOCK_EVENT");
    b.gate("OR Gate", "EVENT_BIT0", 1, "VOTE_ACCEPT", "LOCK_EVENT");
    b.gate("OR Gate", "EVENT_BIT1", 1, "INVALID", "LOCK_EVENT");
    Map<String, String> auditPorts = new HashMap<>();
    auditPorts.put("EVENT", "EVENT_CODE");
    auditPorts.put("CANDIDATE_CODE", "CAND_AUDIT_CODE");
    auditPorts.put("INVALID_REASON", "INVALID_REASON_CODE");
    auditPorts.put("EVENT_ENABLE", "EVENT_ENABLE");
    auditPorts.put("CLK", "CLK");
    auditPorts.put("RESET", "RESET");
    for (int i = 0; i < 4; i++) {
      auditPorts.put("AUDIT_" + i, "AUDIT_" + i);
      auditPorts.put("AUDIT_CAND_" + i, "AUDIT_CAND_" + i);
      auditPorts.put("AUDIT_REASON_" + i, "AUDIT_REASON_" + i);
    }
    b.addSubcircuit(audit, 6800, 1840, auditPorts);

    // Physical status and event LEDs wired through the same named signals as the output pins.
    String[] status = {"READY", "VALID", "INVALID", "LOCKED", "TAMPER"};
    for (int i = 0; i < status.length; i++) b.led(status[i] + "_LED", status[i], 1700, 340 + i * 120);
    for (int stage = 0; stage < 4; stage++) {
      Component unpack = b.splitter(6000, 2600 + stage * 160, 2, 2, 1, 1);
      b.net(unpack, 0, "AUDIT_" + stage);
      b.net(unpack, 1, "AUDIT_EVENT_" + stage + "_B0");
      b.net(unpack, 2, "AUDIT_EVENT_" + stage + "_B1");
      b.led("AUDIT_" + stage + "_B0_LED", "AUDIT_EVENT_" + stage + "_B0", 1700, 1020 + (stage * 2) * 120);
      b.led("AUDIT_" + stage + "_B1_LED", "AUDIT_EVENT_" + stage + "_B1", 1700, 1020 + (stage * 2 + 1) * 120);
    }
    b.save();
    return c;
  }

  private static Circuit buildPanelControls() {
    Circuit c=addCircuit("panel_controls"); Builder b=new Builder(c);
    b.at("Text",60,40,"text","CLOCK AND SUBMIT SELECTOR","font","SansSerif bold 24");
    b.at("Text",60,85,"text","Choose one clock source; either submit input activates CAST.","font","SansSerif plain 14");
    String[] names={"AUTO_MODE","AUTO_CLOCK","MANUAL_CLOCK","SUBMIT_TEST","SUBMIT_BUTTON"};
    for(int i=0;i<names.length;i++) b.input(names[i],1,i);
    b.output("CLOCK_OUT",1,0); b.output("SUBMIT_OUT",1,1);
    b.gate("NOT Gate","MANUAL_MODE",1,"AUTO_MODE");
    b.gate("AND Gate","AUTO_SELECTED",1,"AUTO_MODE","AUTO_CLOCK");
    b.gate("AND Gate","MANUAL_SELECTED",1,"MANUAL_MODE","MANUAL_CLOCK");
    b.gate("OR Gate","CLOCK_OUT",1,"AUTO_SELECTED","MANUAL_SELECTED");
    b.gate("OR Gate","SUBMIT_OUT",1,"SUBMIT_TEST","SUBMIT_BUTTON");
    autoWidth(c); b.save(); return c;
  }

  private static Circuit buildRoleAccess() {
    Circuit c=addCircuit("role_access"); Builder b=new Builder(c);
    b.at("Text",60,40,"text","ADMIN ROLE ACCESS","font","SansSerif bold 24");
    b.at("Text",60,85,"text","PIN match, one-edge login, and logout","font","SansSerif plain 14");
    b.input("ADMIN_PIN",4,0); b.input("LOGIN",1,1); b.input("LOGOUT",1,2); b.input("CLK",1,3);
    b.output("ADMIN_ROLE",1,0); b.output("USER_ROLE",1,1); b.output("LOGIN_DENIED",1,2);
    b.at("Text",60,430,"text","ROLE LOGIC","font","SansSerif bold 14");
    b.constant("ADMIN_KEY",4,10,400,500);
    b.constant("RESET",1,0,400,1050);
    b.equal("PIN_VALID","ADMIN_PIN","ADMIN_KEY",4);
    b.gate("NOT Gate","PIN_INVALID",1,"PIN_VALID");
    b.gate("AND Gate","LOGIN_DENIED",1,"LOGIN","PIN_INVALID");
    b.gate("OR Gate","ROLE_ENABLE",1,"LOGIN","LOGOUT");
    b.gate("AND Gate","ROLE_DATA",1,"LOGIN","PIN_VALID");
    b.register("ADMIN_ROLE","ROLE_DATA","ROLE_ENABLE",1);
    b.gate("NOT Gate","USER_ROLE",1,"ADMIN_ROLE");
    autoWidth(c); b.save(); return c;
  }

  private static Circuit buildUserScreen() {
    Circuit c=addCircuit("user_screen");Builder b=new Builder(c);
    b.at("Text",60,40,"text","VERIVOTE | VOTER SCREEN","font","SansSerif bold 24");
    b.at("Text",60,100,"text","Enter your voter ID and choose one candidate.","font","SansSerif plain 16");
    b.at("Text",60,540,"text","USER ROLE GATE","font","SansSerif bold 14");
    b.input("ID",4,0);b.input("CANDIDATE",2,1);b.input("CAST",1,2);b.input("USER_ROLE",1,3);
    b.output("USER_SCREEN_VISIBLE",1,0);b.output("VOTE_ALLOWED",1,1);
    b.gate("Buffer","USER_SCREEN_VISIBLE",1,"USER_ROLE");
    b.gate("AND Gate","VOTE_ALLOWED",1,"USER_ROLE","CAST");
    autoWidth(c); b.save(); return c;
  }

  private static Circuit buildAdminScreen() {
    Circuit c=addCircuit("admin_screen");Builder b=new Builder(c);
    b.at("Text",60,40,"text","VERIVOTE | ADMIN CONSOLE","font","SansSerif bold 24");
    b.at("Text",60,100,"text","Only available while the admin role is active.","font","SansSerif plain 16");
    b.at("Text",60,540,"text","ADMIN ACTION GATES","font","SansSerif bold 14");
    b.input("ADMIN_ROLE",1,0);b.input("CLOSE_REQUEST",1,1);b.input("RESET_REQUEST",1,2);
    b.output("ADMIN_SCREEN_VISIBLE",1,0);b.output("CLOSE_ALLOWED",1,1);b.output("RESET_ALLOWED",1,2);
    b.gate("Buffer","ADMIN_SCREEN_VISIBLE",1,"ADMIN_ROLE");
    b.gate("AND Gate","CLOSE_ALLOWED",1,"ADMIN_ROLE","CLOSE_REQUEST");
    b.gate("AND Gate","RESET_ALLOWED",1,"ADMIN_ROLE","RESET_REQUEST");
    autoWidth(c); b.save();return c;
  }
  private static void text(Builder b, int x, int y, String value, int size, boolean bold) {
    b.at("Text", x, y, "text", value, "font", "SansSerif " + (bold ? "bold " : "plain ") + size);
  }

  private static void buildPanel(Circuit core) {
    core.setName("terminal_core");
    autoWidth(core);
    Circuit panel = addCircuit("main");
    FILE.setMainCircuit(panel);
    Circuit access = buildRoleAccess();
    buildUserScreen();
    buildAdminScreen();
    Builder b = new Builder(panel);

    // ---------- Header ----------
    text(b, 60, 40, "VERIVOTE", 28, true);
    text(b, 60, 80, "DIGITAL VOTING TERMINAL / OPERATOR PANEL", 14, false);
    text(b, 60, 118, "AUTO: enable ticks at 8 Hz, select voter, hold Submit until READY goes off, then release.", 14, false);

    // ---------- Role access strip ----------
    text(b, 60, 165, "ROLE ACCESS  |  demo admin PIN 1010", 14, true);
    text(b, 60, 221, "Admin PIN", 12, false);
    b.pin("ADMIN_PIN", 4, false, 230, 215);
    text(b, 390, 221, "Login request", 12, false);
    b.pin("ADMIN_LOGIN", 1, false, 560, 215);
    text(b, 720, 221, "Logout request", 12, false);
    b.pin("ADMIN_LOGOUT", 1, false, 890, 215);

    String[] roleLabels = {"ADMIN ROLE", "VOTER ROLE", "BAD PIN", "USER SCREEN", "ADMIN SCREEN"};
    String[] roleSignals = {"ADMIN_ROLE", "USER_ROLE", "LOGIN_DENIED", "USER_SCREEN_VISIBLE", "ADMIN_SCREEN_VISIBLE"};
    for (int i = 0; i < roleLabels.length; i++) {
      int x = 60 + i * 270;
      text(b, x, 292, roleLabels[i], 14, false);
      b.led("", roleSignals[i], x + 230, 285);
    }

    // ---------- Three-column dashboard ----------
    text(b, 60, 355, "VOTER CONTROLS", 16, true);
    text(b, 470, 355, "CANDIDATE TOTALS", 16, true);
    text(b, 920, 355, "SYSTEM STATUS", 16, true);

    String[] inputLabels = {
        "Voter ID (0-7)", "Candidate (A=00 B=01 C=10)", "Manual clock (0 > 1 > 0)",
        "Submit (hold CAST)", "Close poll (ADMIN only)", "Administrative reset"};
    String[] inputNames = {"ID", "CANDIDATE", "CLK", "SUBMIT_BUTTON", "CLOSE", "RESET"};
    int[] inputWidths = {4, 2, 1, 1, 1, 1};
    for (int i = 0; i < 6; i++) {
      int y = 410 + i * 55;
      text(b, 60, y + 7, inputLabels[i], 14, false);
      if (i == 3) {
        Component button = b.at("Button", 330, y, "label", "CAST");
        b.net(button, 0, "SUBMIT_BUTTON");
      } else {
        b.pin(inputNames[i], inputWidths[i], false, 330, y);
      }
    }

    for (int i = 0; i < 3; i++) {
      int y = 410 + i * 55;
      text(b, 470, y + 8, "Candidate " + (char) ('A' + i), 16, true);
      Component pin = b.pin("COUNT_" + (char) ('A' + i), 8, true, 760, y);
      set(pin.getAttributeSet(), "radix", "10unsigned");
    }
    text(b, 470, 575, "CLOCK & MODE", 14, true);
    text(b, 470, 617, "Mode (0=manual, 1=auto)", 14, false);
    b.pin("AUTO_MODE", 1, false, 760, 610);
    text(b, 470, 657, "Automatic clock", 14, false);
    Component oscillator = b.at("Clock", 760, 650, "highDuration", "1", "lowDuration", "1");
    b.net(oscillator, 0, "AUTO_CLOCK");
    text(b, 470, 697, "Submit override (0 in AUTO)", 14, false);
    b.pin("SUBMIT", 1, false, 760, 690);

    String[] status = {"READY", "VALID", "INVALID", "ACCEPT", "LOCKED", "TAMPER"};
    for (int i = 0; i < status.length; i++) {
      int y = 410 + i * 55;
      text(b, 920, y + 7, status[i], 14, false);
      b.led("", status[i], 1370, y);
    }

    // ---------- Recent activity table ----------
    text(b, 60, 760, "RECENT ACTIVITY", 18, true);
    text(b, 60, 794, "Newest first. Event: 01 accepted / 10 rejected / 11 closed", 14, false);
    text(b, 60, 818, "Rejected reasons: 01 unregistered / 10 already voted / 11 invalid candidate", 14, false);

    text(b, 60, 866, "ENTRY", 14, true);
    text(b, 340, 866, "EVENT", 14, true);
    text(b, 640, 866, "CANDIDATE", 14, true);
    text(b, 940, 866, "REASON", 14, true);
    for (int i = 0; i < 4; i++) {
      int y = 910 + i * 50;
      text(b, 60, y + 7, i == 0 ? "Latest" : "Previous " + i, 14, false);
      b.pin("AUDIT_" + i, 2, true, 420, y);
      b.pin("AUDIT_CAND_" + i, 2, true, 720, y);
      b.pin("AUDIT_REASON_" + i, 2, true, 1020, y);
    }
    text(b, 60, 1118, "Release Submit and wait for READY before the next voter. Change mode only with both clocks LOW.", 14, false);

    // ---------- Service area: internal modules ----------
    text(b, 60, 1200, "SERVICE AREA - verification test points and internal modules", 16, true);
    text(b, 60, 1228, "Internal modules are wired by named tunnels. Test pins below mirror the operator-panel signals.", 12, false);

    Circuit users = FILE.getCircuit("user_screen");
    Circuit admins = FILE.getCircuit("admin_screen");
    Circuit controls = buildPanelControls();
    text(b, 160, 1270, "panel_controls - clock selector", 12, true);
    text(b, 610, 1270, "user_screen - voter interface", 12, true);
    text(b, 160, 1460, "admin_screen - admin actions", 12, true);
    text(b, 680, 1460, "role_access - admin login", 12, true);
    b.addSubcircuit(controls, 390, 1290, Map.of(
        "AUTO_MODE", "AUTO_MODE", "AUTO_CLOCK", "AUTO_CLOCK", "MANUAL_CLOCK", "CLK",
        "SUBMIT_TEST", "SUBMIT", "SUBMIT_BUTTON", "SUBMIT_BUTTON",
        "CLOCK_OUT", "CLOCK_OUT", "SUBMIT_OUT", "SUBMIT_OUT"));
    b.addSubcircuit(users, 880, 1290, Map.of(
        "ID", "ID", "CANDIDATE", "CANDIDATE", "CAST", "SUBMIT_OUT", "USER_ROLE", "USER_ROLE",
        "USER_SCREEN_VISIBLE", "USER_SCREEN_VISIBLE", "VOTE_ALLOWED", "VOTE_ALLOWED"));
    b.addSubcircuit(admins, 470, 1480, Map.of(
        "ADMIN_ROLE", "ADMIN_ROLE", "CLOSE_REQUEST", "CLOSE", "RESET_REQUEST", "RESET",
        "ADMIN_SCREEN_VISIBLE", "ADMIN_SCREEN_VISIBLE", "CLOSE_ALLOWED", "CLOSE_ALLOWED",
        "RESET_ALLOWED", "RESET_ALLOWED"));
    b.addSubcircuit(access, 900, 1480, Map.of(
        "ADMIN_PIN", "ADMIN_PIN", "LOGIN", "ADMIN_LOGIN", "LOGOUT", "ADMIN_LOGOUT", "CLK", "CLOCK_OUT",
        "ADMIN_ROLE", "ADMIN_ROLE", "USER_ROLE", "USER_ROLE", "LOGIN_DENIED", "LOGIN_DENIED"));

    text(b, 1190, 1270, "terminal_core - voting logic", 12, true);
    Map<String, String> ports = new HashMap<>();
    for (Component p : core.getNonWires()) {
      if (p.getFactory().getName().equals("Pin")) {
        String n = p.getAttributeSet().getValue(StdAttr.LABEL);
        ports.put(n, n);
      }
    }
    ports.put("CLK", "CLOCK_OUT");
    ports.put("SUBMIT", "VOTE_ALLOWED");
    ports.put("CLOSE", "CLOSE_ALLOWED");
    ports.put("RESET", "RESET_ALLOWED");
    b.addSubcircuit(core, 1420, 1290, ports);

    // ---------- Service area: test points ----------
    text(b, 60, 1645, "STATUS OUTPUTS", 14, true);
    String[] statusOut = {"READY", "VALID", "INVALID", "ACCEPT", "LOCKED", "TAMPER"};
    for (int i = 0; i < statusOut.length; i++) {
      int px = 160 + i * 170;
      text(b, px - 80, 1698, statusOut[i], 12, false);
      b.pin(statusOut[i], 1, true, px, 1720);
    }

    text(b, 60, 1785, "REGISTER OUTPUTS", 14, true);
    text(b, 80, 1838, "FSM_STATE (3-bit state)", 12, false);
    b.pin("FSM_STATE", 3, true, 160, 1860);
    text(b, 480, 1838, "VOTED_FLAGS (one bit per voter)", 12, false);
    b.pin("VOTED_FLAGS", 16, true, 560, 1860);

    text(b, 60, 1935, "SEVEN-SEGMENT SIGNALS (display driver outputs)", 14, true);
    for (int c = 0; c < 3; c++) {
      char candidate = (char) ('A' + c);
      int x0 = 80 + c * 300;
      text(b, x0, 1972, "CANDIDATE " + candidate + "  (SEG_" + candidate + "_0..6)", 12, true);
      for (int bit = 0; bit < 7; bit++) {
        int y = 2010 + bit * 38;
        text(b, x0, y + 6, "SEG_" + candidate + "_" + bit, 12, false);
        b.pin("SEG_" + candidate + "_" + bit, 1, true, x0 + 160, y);
      }
    }

    text(b, 60, 2305, "ROLE & PERMISSION OUTPUTS", 14, true);
    String[] roleOutLeft = {"USER_SCREEN_VISIBLE", "ADMIN_SCREEN_VISIBLE", "ADMIN_ROLE", "USER_ROLE"};
    String[] roleOutRight = {"LOGIN_DENIED", "CLOSE_ALLOWED", "RESET_ALLOWED"};
    for (int i = 0; i < roleOutLeft.length; i++) {
      int y = 2345 + i * 40;
      text(b, 80, y + 6, roleOutLeft[i], 12, false);
      b.pin(roleOutLeft[i], 1, true, 350, y);
      if (i < roleOutRight.length) {
        text(b, 480, y + 6, roleOutRight[i], 12, false);
        b.pin(roleOutRight[i], 1, true, 730, y);
      }
    }

    // Keep machine-readable pin names while avoiding duplicate visual labels.
    for (Component p : b.parts) {
      String type = p.getFactory().getName();
      if (type.equals("Pin") || type.equals("Tunnel")) set(p.getAttributeSet(), "labelfont", "SansSerif plain 1");
    }
    b.save();
  }
  public static void main(String[] args) throws IOException {
    loadFactories();
    FACTORIES.put("Text", com.cburch.logisim.std.base.Text.FACTORY);
    Circuit voterAuth = buildVoterAuth();
    Circuit voteCounter = buildVoteCounter();
    Circuit controlFsm = buildControlFsm();
    Circuit displayDriver = buildDisplayDriver();
    Circuit auditLog = buildAuditLog();
    Circuit core = buildMain(voterAuth, voteCounter, controlFsm, displayDriver, auditLog);
    if(args.length > 1 && args[1].equals("--panel")) buildPanel(core);
    File destination = new File(args.length == 0 ? "circuits/phase3/verivote.circ" : args[0]);
    destination.getParentFile().mkdirs();
    if (!LOADER.save(FILE, destination)) throw new IOException("Could not save " + destination);
    System.out.println("Generated " + destination + " with modules: voter_auth, vote_counter, control_fsm, display_driver, audit_log, role_access, user_screen, admin_screen, main.");
    System.exit(0);
  }
}
