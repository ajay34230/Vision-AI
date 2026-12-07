package dev.vision.mobile;
import java.util.*;
/** Tool calls written by models that do not follow the ACTION: line format (LFM2.5 pythonic calls, Qwen JSON calls). */
public class ToolCallsTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static String line(ProjectAgent.Action a){return a==null?"null":a.kind+"|"+a.arg;}
 public static void main(String[] a)throws Exception{
  // LFM2.5 chat_template.jinja: <|tool_call_start|>[name(arg='v')]<|tool_call_end|>, single or double quotes
  List<ToolCalls.Call> c=ToolCalls.parse("<|tool_call_start|>[read_file(path='app/Main.kt', start=1, end=80)]<|tool_call_end|>");
  ok(c.size()==1&&c.get(0).name.equals("read_file")&&c.get(0).args.get("path").equals("app/Main.kt")&&c.get(0).args.get("end").equals("80"),"LFM call with single quotes and numbers");
  ok(line(ProjectAgent.parse("<|tool_call_start|>[read_file(path='app/Main.kt', start=1, end=80)]<|tool_call_end|>")).equals("READ|app/Main.kt 1-80"),"agent maps it to READ with a range");
  ok(line(ProjectAgent.parse("[READ(file=\"Fleet.kt\")]")).equals("READ|Fleet.kt"),"bare bracket call seen on the phone ([READ(file=...)])");
  ok(line(ProjectAgent.parse("[READ(app/src/main/java/com/busfleet/Fleet.kt)]")).equals("READ|app/src/main/java/com/busfleet/Fleet.kt"),"positional bare path (LFM2.5-2.6B on the host)");
  ok(line(ProjectAgent.parse("[search('fun main')]")).equals("SEARCH|fun main")&&line(ProjectAgent.parse("[rename('a.kt', 'b.kt')]")).equals("RENAME|a.kt -> b.kt"),"positional quoted arguments");
  ok(line(ProjectAgent.parse("<think>look first</think>\n[list(path=\".\")]")).equals("LIST|."),"think block removed, LIST");
  ProjectAgent.Action w=ProjectAgent.parse("<|tool_call_start|>[write(path=\"a.py\", content=\"print('hi, there')\\nx = (1, 2)\")]<|tool_call_end|>");
  ok(w!=null&&w.kind.equals("WRITE")&&w.arg.equals("a.py")&&ProjectAgent.block(w.body).equals("print('hi, there')\nx = (1, 2)\n"),"WRITE content with commas, quotes, brackets and \\n escapes: "+(w==null?"":w.body));
  ok(line(ProjectAgent.parse("[insert(path='M.kt', line=12, content='val a = 1')]")).equals("INSERT|M.kt 12"),"INSERT after line");
  ok(line(ProjectAgent.parse("[replace_lines(file='M.kt', start=5, end=7, content='x')]")).equals("REPLACE|M.kt 5-7"),"REPLACE range");
  ok(line(ProjectAgent.parse("[rename(from='a.kt', to='b/a.kt')]")).equals("RENAME|a.kt -> b/a.kt"),"RENAME");
  ok(line(ProjectAgent.parse("[search(query='fun main')]")).equals("SEARCH|fun main"),"SEARCH");
  ok(line(ProjectAgent.parse("[done(summary='Added totalSeats() to Fleet.kt')]")).equals("DONE|Added totalSeats() to Fleet.kt"),"DONE summary keeps brackets inside quotes");
  // Qwen-style JSON
  ok(line(ProjectAgent.parse("<tool_call>\n{\"name\": \"read_file\", \"arguments\": {\"path\": \"src/a.js\"}}\n</tool_call>")).equals("READ|src/a.js"),"Qwen <tool_call> JSON");
  // the ACTION format still wins and plain prose is still no action
  ok(line(ProjectAgent.parse("ACTION: LIST app/src")).equals("LIST|app/src"),"ACTION lines unchanged");
  ok(ProjectAgent.parse("I will look at the files [maybe] later.")==null&&ToolCalls.parse("see [link](http://x)").isEmpty(),"prose and markdown links are not tool calls");
  ok(ProjectAgent.parse("[fly_to_moon(speed=3)]")==null,"unknown tool: no action (the agent re-asks with the format)");
  ok(ToolCalls.parse("[read_file(path='a.kt'), read_file(path='b.kt')]").size()==2,"several calls in one list are all parsed (first one is used)");
  ok(ToolCalls.parse("<|tool_call_start|>[read_file(path='a.kt'").isEmpty(),"cut-off call is rejected, not guessed");
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("ToolCallsTest passed");}
}
