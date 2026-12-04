package dev.vision.mobile;

import java.util.*;

public class BuiltinSkillsTest {
 static int n=0;static void ok(boolean c,String m){if(!c)throw new AssertionError(m);n++;}
 static List<String> ids(ModelRouter.Role r,String task){List<String> out=new ArrayList<>();for(BuiltinSkills.Skill s:BuiltinSkills.pick(r,task,100_000))out.add(s.id);return out;}
 static boolean has(String task,String id){return ids(ModelRouter.Role.CODER,task).contains(id)||ids(ModelRouter.Role.PLANNER,task).contains(id);}
 public static void main(String[] a){
  ModelRouter.Role C=ModelRouter.Role.CODER;
  // library shape
  Set<String> seen=new HashSet<>();for(BuiltinSkills.Skill s:BuiltinSkills.ALL_SKILLS){ok(seen.add(s.id),"unique id "+s.id);ok(!s.roles.isEmpty()&&s.text.length()<400&&s.text.length()>60,"short, real text "+s.id);ok(BuiltinSkills.CATEGORIES.contains(s.category),"category "+s.id);
   for(String k:s.keywords)ok(k.equals(k.toLowerCase(Locale.ROOT))&&!k.isEmpty(),"lower-case keyword "+s.id+":"+k);}
  ok(BuiltinSkills.inCategory(BuiltinSkills.LANGUAGE).size()>=30,"languages: "+BuiltinSkills.inCategory(BuiltinSkills.LANGUAGE).size());
  ok(BuiltinSkills.inCategory(BuiltinSkills.LIFECYCLE).size()>=20,"lifecycle: "+BuiltinSkills.inCategory(BuiltinSkills.LIFECYCLE).size());
  ok(BuiltinSkills.ALL_SKILLS.size()==BuiltinSkills.inCategory(BuiltinSkills.CORE).size()+BuiltinSkills.inCategory(BuiltinSkills.LIFECYCLE).size()+BuiltinSkills.inCategory(BuiltinSkills.LANGUAGE).size(),"every skill in a category");
  for(ModelRouter.Role r:ModelRouter.Role.values())ok(!BuiltinSkills.pick(r,"x",100_000).isEmpty(),"each role has a default skill: "+r);
  // every language is reachable from a natural request
  String[][] langs={{"write a Java class","java"},{"Kotlin data class","kotlin"},{"a Node.js server","javascript"},{"React component","javascript"},{"TypeScript types for this","typescript"},{"fix main.ts","typescript"},
   {"parse a file in C","c"},{"Arduino sketch","c"},{"C++ vector code","cpp"},{"a C# console app","csharp"},{"ASP.NET controller","csharp"},{"Write a REST API in Go.","go"},{"golang worker","go"},{"fix main.rs","rust"},{"Rust CLI","rust"},
   {"SwiftUI view","swift"},{"Objective-C category","objc"},{"Flutter screen","dart"},{"Laravel route","php"},{"Rails model","ruby"},{"slow SQL query","sql"},{"bash backup script","shell"},{"deploy.sh fails","shell"},
   {"PowerShell cleanup","powershell"},{"Roblox Luau script","lua"},{"plot it in R with ggplot","r"},{"Julia simulation","julia"},{"Spark job in Scala","scala"},{"Haskell parser","haskell"},{"Phoenix LiveView in Elixir","elixir"},
   {"Perl log parser","perl"},{"MATLAB filter","matlab"},{"Zig allocator","zig"},{"x86 assembly routine","asm"},{"Solidity token","solidity"},{"Godot platformer game","gamedev"},{"train a PyTorch model","ml"},{"Python CLI","python"},{"Flask app","python"},
   {"Android activity","android"},{"landing page in HTML and CSS","web"}};
  for(String[] l:langs)ok(ids(C,l[0]).contains(l[1]),"'"+l[0]+"' -> "+l[1]+" got "+ids(C,l[0]));
  for(BuiltinSkills.Skill s:BuiltinSkills.inCategory(BuiltinSkills.LANGUAGE)){boolean covered=false;for(String[] l:langs)if(l[1].equals(s.id))covered=true;ok(covered,"language tested: "+s.id);}
  // lifecycle skills fire for the right requests
  String[][] life={{"build a complete app from scratch","full-stack"},{"roadmap for the MVP","milestones"},{"design the backend architecture","architecture"},{"database schema for orders","data-model"},{"REST endpoint for login","api-design"},
   {"retry on timeout","errors"},{"race condition in the worker thread","concurrency"},{"add logging","observability"},{"refactor this legacy class","refactoring"},{"write the README","docs"},{"git branch strategy","git"},
   {"GitHub Actions pipeline","ci-cd"},{"publish to the Play Store","release"},{"npm dependency update","dependencies"},{"translate the app to Hindi","i18n"},{"GDPR consent screen","privacy"},{"offline cache with sync","offline"},{"integrate into my existing codebase","codebase"}};
  for(String[] l:life)ok(has(l[0],l[1]),"'"+l[0]+"' -> "+l[1]);
  // no false positives from substrings or everyday words
  String[][] neg={{"I trust this result","rust"},{"write javascript for the page","java"},{"use async functions","offline"},{"a stable sort","data-model"},{"go back to the previous page","go"},{"let's go","go"},
   {"the clock and block widgets","concurrency"},{"interest rate calculator","api-design"},{"build a calculator app","ci-cd"},{"community opportunity page","gamedev"},{"full stack app","haskell"},{"python script to rename files","shell"},
   {"tree nodes in python","javascript"},{"memory allocation","privacy"},{"create a file","rust"},{"within code review","c"},{"C++ program","c"},{"C# program","c"},{"an expression parser","javascript"},{"meet at 5 pm","perl"}};
  for(String[] l:neg)ok(!ids(C,l[0]).contains(l[1])&&!ids(ModelRouter.Role.PLANNER,l[0]).contains(l[1]),"no false positive: '"+l[0]+"' -/-> "+l[1]+" got "+ids(C,l[0]));
  // normalisation
  ok(BuiltinSkills.normalise("Fix: main.RS, now!").equals(" fix main rs now "),"normalise "+BuiltinSkills.normalise("Fix: main.RS, now!"));
  ok(BuiltinSkills.normalise(null).equals("  ")&&BuiltinSkills.normalise("C++ & C#").equals(" c++ c# "),"normalise symbols");
  ok(BuiltinSkills.normalise("हिंदी ऐप").contains("हिंदी"),"non-latin text kept");
  // priority: the language skill survives a small on-device budget ahead of lifecycle and default skills
  List<BuiltinSkills.Skill> small=BuiltinSkills.pick(C,"REST API in Go with a postgres database, add logging and retries",500);
  ok(!small.isEmpty()&&small.get(0).id.equals("go"),"language first in small budget: "+small.get(0).id);
  int used=0;for(BuiltinSkills.Skill s:small)used+=s.title.length()+s.text.length()+4;ok(used<=500,"budget respected "+used);
  ok(BuiltinSkills.guidance(C,"Rust CLI",600).contains("Rust: Model errors with Result"),"guidance text");
  // existing behaviour kept
  List<String> ex=ids(ModelRouter.Role.EXPERT,"fix the crash in my android activity");ok(ex.get(0).equals("android")&&ex.contains("debugging")&&ex.contains("clean-code"),"android expert "+ex);
  System.out.println("BuiltinSkillsTest OK ("+n+" checks, "+BuiltinSkills.ALL_SKILLS.size()+" skills)");
 }
}
