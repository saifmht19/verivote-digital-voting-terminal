import com.cburch.logisim.file.*;
import com.cburch.logisim.tools.*;
import com.cburch.logisim.comp.*;
import com.cburch.logisim.data.*;
import com.cburch.logisim.circuit.*;
import java.util.*;
import java.io.*;

/** Generate using the installed simulator's factories and serializer, not guessed XML. */
public class Build {
  static Loader loader = new Loader(null);
  static LogisimFile file = LogisimFile.createNew(loader, null);
  static Circuit circuit = file.getMainCircuit();
  static Map<String,ComponentFactory> factories = new HashMap<>();
  static List<Component> parts = new ArrayList<>();
  static int slot;
  @SuppressWarnings({"unchecked", "rawtypes"})
  static void attr(AttributeSet set, String key, String value) {
    for (Attribute a : set.getAttributes()) if(a.getName().equals(key)) {
      set.setValue(a, a.parse(value)); return;
    }
    throw new IllegalArgumentException("Unsupported attribute: " + key);
  }
  static Component makeAt(String type, int x, int y, String... attributes) {
    var factory = factories.get(type);
    if(factory == null) throw new IllegalArgumentException(type);
    var set = factory.createAttributeSet();
    for(int i=0;i<attributes.length;i+=2) attr(set,attributes[i],attributes[i+1]);
    var part = factory.createComponent(Location.create(x,y),set);
    parts.add(part); return part;
  }
  static Component make(String type,String... attributes) {
    int n=slot++; return makeAt(type,300+(n%5)*420,160+(n/5)*200,attributes);
  }
  static void net(Component part,int port,String name) {
    if(name == null) return;
    var end=part.getEnds().get(port); var p=end.getLocation();
    // Short stubs keep tunnel labels outside the component body.
    int dx=end.isOutput() ? 80 : -80;
    var q=Location.create(p.getX()+dx,p.getY());
    parts.add(Wire.create(p,q));
    makeAt("Tunnel",q.getX(),q.getY(),"label",name,"width",""+end.getWidth().getWidth(),"facing",dx>0?"west":"east");
  }
  static void pin(String name,int width,boolean output) {
    var p=make("Pin","label",name,"width",""+width,"output",""+output,"facing",output?"west":"east"); net(p,0,name);
  }
  static void constant(String name,int width,int value) {
    var p=make("Constant","width",""+width,"value","0x"+Integer.toHexString(value));net(p,0,name);
  }
  static void gate(String type,String output,String... inputs) {
    var p=inputs.length==1?make(type):make(type,"inputs",""+inputs.length);
    net(p,0,output); for(int i=0;i<inputs.length;i++)net(p,i+1,inputs[i]);
  }
  static void register(String output,String input,String enable,int width) {
    var p=make("Register","width",""+width,"label","R_"+output);
    net(p,0,output);net(p,1,input);net(p,2,"CLK");net(p,3,"RESET");net(p,4,enable);
  }
  static void equal(String output,String input,String constant,int width) {
    var p=make("Comparator","width",""+width);net(p,0,input);net(p,1,constant);net(p,3,output);
  }
  public static void main(String[] args) throws Exception {
    for(var lib:loader.getBuiltin().getLibraries()) {
      for(var tool:lib.getTools()) if(tool instanceof AddTool a) factories.put(a.getName(),a.getFactory());
      if(file.getLibrary(lib.getName())==null)file.addLibrary(lib);
    }
    // Logisim's new-file template is intentionally bare; include the poke tool
    // so input pins can be exercised immediately after opening the circuit.
    file.getOptions().getToolbarData().addTool(loader.getBuiltin().getLibrary("Base").getTool("Poke Tool"));
    pin("ID",4,false);pin("CANDIDATE",2,false);
    for(String s:new String[]{"CLK","RESET","SUBMIT","CLOSE"})pin(s,1,false);
    for(String s:new String[]{"READY","VALID","INVALID","LOCKED"})pin(s,1,true);
    for(String s:new String[]{"A","B","C"})pin("COUNT_"+s,8,true);
    constant("ONE",1,1);constant("ZERO",1,0);constant("ONE8",8,1);
    register("HELD","SUBMIT","ONE",1);
    gate("NOT Gate","NOT_HELD","HELD");gate("NOT Gate","NOT_CLOSE","CLOSE");
    gate("NOT Gate","NOT_LOCKED","LOCKED");gate("NOT Gate","NOT_RESET","RESET");
    gate("OR Gate","CLOSED_NEXT","CLOSE","LOCKED");register("LOCKED","CLOSED_NEXT","ONE",1);
    gate("AND Gate","READY","NOT_LOCKED","NOT_CLOSE","NOT_RESET");
    gate("AND Gate","REQUEST","SUBMIT","NOT_HELD","READY");
    var eligible=new ArrayList<String>();
    for(int i=0;i<16;i++) {
      constant("ID_CONST_"+i,4,i);equal("ID_IS_"+i,"ID","ID_CONST_"+i,4);
      gate("AND Gate","SET_"+i,"ACCEPT","ID_IS_"+i);
      register("VOTED_"+i,"ONE","SET_"+i,1); pin("VOTED_"+i,1,true);
      if(i<8) {
        gate("NOT Gate","UNUSED_"+i,"VOTED_"+i);
        gate("AND Gate","ELIGIBLE_"+i,"ID_IS_"+i,"UNUSED_"+i);
        eligible.add("ELIGIBLE_"+i);
      }
    }
    gate("OR Gate","ELIGIBLE",eligible.toArray(String[]::new));
    for(int i=0;i<3;i++) {
      String s=""+(char)('A'+i);
      constant("CHOICE_"+s,2,i);equal("SELECT_"+s,"CANDIDATE","CHOICE_"+s,2);
      gate("AND Gate","INC_"+s,"ACCEPT","SELECT_"+s);
      var adder=make("Adder","width","8");net(adder,0,"COUNT_"+s);net(adder,1,"ONE8");net(adder,2,"NEXT_"+s);net(adder,3,"ZERO");
      register("COUNT_"+s,"NEXT_"+s,"INC_"+s,8);
    }
    gate("OR Gate","CHOICE_VALID","SELECT_A","SELECT_B","SELECT_C");
    gate("AND Gate","ELIGIBLE_CHOICE","ELIGIBLE","CHOICE_VALID");
    gate("AND Gate","ACCEPT","REQUEST","ELIGIBLE_CHOICE");
    gate("NOT Gate","REJECT_REASON","ELIGIBLE_CHOICE");
    register("VALID","ELIGIBLE_CHOICE","REQUEST",1);
    register("INVALID","REJECT_REASON","REQUEST",1);
    var mutation=new CircuitMutation(circuit);mutation.addAll(parts);mutation.execute();
    File destination=new File(args.length>0?args[0]:"circuits/phase1/verivote.circ");
    destination.getParentFile().mkdirs();
    if(!loader.save(file,destination))throw new IOException("Save failed");
    System.out.println("Generated "+destination+" ("+parts.size()+" components and wires)");System.exit(0);
  }
}
