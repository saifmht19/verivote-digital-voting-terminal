import com.cburch.logisim.file.*;
import com.cburch.logisim.proj.*;
import com.cburch.logisim.circuit.*;
import com.cburch.logisim.comp.*;
import com.cburch.logisim.data.*;
import com.cburch.logisim.instance.*;
import com.cburch.logisim.std.wiring.Pin;
import java.io.*;
import java.util.*;

/** Reloads the deliverable and tests it with Logisim's real propagation engine. */
public class Verify {
  static CircuitState state;
  static Map<String,Component> pins=new HashMap<>();
  static int checks;
  static void set(String name,int value) {
    Component p=pins.get(name);
    Pin.FACTORY.setValue(state.getInstanceState(p),Value.createKnown(p.getEnds().get(0).getWidth(),value));
    state.markComponentAsDirty(p);state.getPropagator().propagate();
    if(state.getPropagator().isOscillating())throw new AssertionError("Oscillation");
  }
  static int get(String name) {return (int)state.getValue(pins.get(name).getLocation()).toLongValue();}
  static void expect(String name,int expected) {
    int actual=get(name);checks++;
    if(actual!=expected)throw new AssertionError(name+": expected "+expected+", actual "+actual);
  }
  static void clock(){set("CLK",0);set("CLK",1);set("CLK",0);}
  static void reset(){set("RESET",1);set("SUBMIT",0);set("CLOSE",0);clock();set("RESET",0);}
  static void vote(int id,int candidate){set("SUBMIT",0);clock();set("ID",id);set("CANDIDATE",candidate);set("SUBMIT",1);clock();}
  public static void main(String[] args) throws Exception {
    try {
      var file=new Loader(null).openLogisimFile(new File("circuits/phase1/verivote.circ"));
      var project=new Project(file);var circuit=file.getMainCircuit();state=project.getCircuitState(circuit);
      for(var c:circuit.getNonWires())if(c.getFactory() instanceof Pin)pins.put(c.getAttributeSet().getValue(StdAttr.LABEL),c);
      for(String input:new String[]{"CLK","RESET","SUBMIT","CLOSE","ID","CANDIDATE"})set(input,0);
      reset();expect("READY",1);expect("COUNT_A",0);expect("LOCKED",0);
      vote(0,0);expect("COUNT_A",1);expect("COUNT_B",0);expect("COUNT_C",0);expect("VALID",1);expect("VOTED_0",1);
      vote(0,1);expect("COUNT_A",1);expect("COUNT_B",0);expect("INVALID",1);
      vote(8,2);expect("COUNT_C",0);expect("INVALID",1);expect("VOTED_8",0);
      vote(1,1);vote(2,2);expect("COUNT_B",1);expect("COUNT_C",1);
      set("ID",3);clock();clock();expect("COUNT_C",1);expect("VOTED_3",0);
      vote(3,3);expect("INVALID",1);expect("VOTED_3",0);
      set("SUBMIT",0);clock();set("CANDIDATE",0);set("SUBMIT",1);set("CLOSE",1);clock();
      expect("LOCKED",1);expect("COUNT_A",1);set("CLOSE",0);vote(3,0);expect("COUNT_A",1);expect("READY",0);
      reset();for(String s:new String[]{"A","B","C"})expect("COUNT_"+s,0);
      for(int i=0;i<16;i++)expect("VOTED_"+i,0);
      expect("LOCKED",0);expect("VALID",0);expect("INVALID",0);
      int[] counts={0,0,0};
      for(int id=0;id<16;id++) {
        vote(id,id%3);if(id<8)counts[id%3]++;
        for(int j=0;j<3;j++)expect("COUNT_"+(char)('A'+j),counts[j]);
        expect("VOTED_"+id,id<8?1:0);
      }
      for(int id=0;id<16;id++)vote(id,(id+1)%3);
      for(int j=0;j<3;j++)expect("COUNT_"+(char)('A'+j),counts[j]);
      if(circuit.getWidthIncompatibilityData()!=null && !circuit.getWidthIncompatibilityData().isEmpty())throw new AssertionError("Bus width mismatch");
      System.out.println("PASS: "+checks+" assertions against reloaded circuit in Logisim-evolution 3.7.2.");
      System.exit(0);
    }catch(Throwable e){e.printStackTrace();System.exit(1);}
  }
}

