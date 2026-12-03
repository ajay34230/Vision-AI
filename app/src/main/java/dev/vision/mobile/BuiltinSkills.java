package dev.vision.mobile;

import java.util.*;

/**
 * Built-in skill packs: short, original guidelines attached to team steps by role and task keywords. Kept brief so
 * small on-device models (4k context) still have room for the task; the budget decides how many fit. Android-free.
 */
final class BuiltinSkills {
 static final class Skill {
  final String id,title,text;final EnumSet<ModelRouter.Role> roles;final String[] keywords;
  Skill(String id,String title,EnumSet<ModelRouter.Role> roles,String[] keywords,String text){this.id=id;this.title=title;this.roles=roles;this.keywords=keywords;this.text=text;}
 }
 private static final EnumSet<ModelRouter.Role> CODE=EnumSet.of(ModelRouter.Role.CODER,ModelRouter.Role.EXPERT),
  CODE_REVIEW=EnumSet.of(ModelRouter.Role.CODER,ModelRouter.Role.EXPERT,ModelRouter.Role.REVIEWER),ALL=EnumSet.allOf(ModelRouter.Role.class);
 static final List<Skill> ALL_SKILLS=List.of(
  new Skill("planning","Planning",EnumSet.of(ModelRouter.Role.PLANNER),new String[]{},
   "Restate the goal in one line. List assumptions. Split work into small ordered steps, each with a check that proves it works. Name files and data that change. Call out risks and what is out of scope."),
  new Skill("requirements","Requirements check",EnumSet.of(ModelRouter.Role.PLANNER,ModelRouter.Role.REVIEWER),new String[]{},
   "Turn the request into a checklist of concrete requirements (inputs, outputs, errors, limits). Every item must be satisfied or explicitly reported as not done."),
  new Skill("ui-design","UI design",EnumSet.of(ModelRouter.Role.DESIGNER),new String[]{"ui","screen","layout","design","page","app"},
   "Use one clear primary action per screen, a consistent spacing scale (4/8/12/16/24), readable type sizes (body 14-16sp), and touch targets of at least 48dp. Define empty, loading, error and success states. Keep colours few and accessible (contrast 4.5:1)."),
  new Skill("motion","Motion and animation",EnumSet.of(ModelRouter.Role.DESIGNER,ModelRouter.Role.CODER),new String[]{"animation","animate","transition","motion","progress"},
   "Animate to explain change, not to decorate: 150-300 ms, ease-out for entering, ease-in for leaving. Show real progress (determinate when size is known). Respect reduced-motion settings."),
  new Skill("accessibility","Accessibility",EnumSet.of(ModelRouter.Role.DESIGNER,ModelRouter.Role.REVIEWER),new String[]{"ui","screen","button","form","accessib"},
   "Every control has a label for screen readers, focus order follows reading order, text scales without clipping, and information is never shown by colour alone."),
  new Skill("android","Android",CODE_REVIEW,new String[]{"android","kotlin","activity","fragment","compose","apk","gradle"},
   "Never block the main thread with I/O or network. Survive rotation and process death (save state). Request runtime permissions only when needed and handle denial. Use lifecycle-aware cancellation for background work."),
  new Skill("web","Web",CODE_REVIEW,new String[]{"html","css","javascript","website","web","react","page"},
   "Use semantic HTML, responsive layout (flex/grid, mobile first), no inline secrets, escape user content before inserting it into the page, and keep scripts free of global leaks."),
  new Skill("python","Python",CODE_REVIEW,new String[]{"python","django","flask","pandas","script"},
   "Use type hints and clear names, validate inputs, raise specific exceptions, avoid mutable default arguments, close files with 'with', and include small runnable examples or tests."),
  new Skill("clean-code","Clean code",CODE,new String[]{},
   "Return complete code, not fragments or TODOs. Keep functions small with one job. Handle errors where they can be acted on. Prefer the simplest correct solution and keep existing behaviour unless asked to change it."),
  new Skill("debugging","Debugging",EnumSet.of(ModelRouter.Role.EXPERT,ModelRouter.Role.REVIEWER),new String[]{"bug","error","fix","crash","exception","fail","broken","debug"},
   "Reproduce the problem from the symptoms, find the root cause (not just the symptom), fix it at the source, and state how to verify the fix. Check nearby code for the same mistake."),
  new Skill("security","Security",CODE_REVIEW,new String[]{"login","password","auth","token","key","upload","sql","input","network","api","file"},
   "Never hard-code secrets. Validate and bound all input, use parameterised queries, check paths stay inside allowed folders, use HTTPS, and do not log sensitive data."),
  new Skill("performance","Performance",EnumSet.of(ModelRouter.Role.EXPERT,ModelRouter.Role.REVIEWER),new String[]{"slow","performance","optimi","fast","memory","large","speed"},
   "Measure before optimising. Avoid repeated work in loops, load large data lazily or in pages, release resources, and keep memory bounded."),
  new Skill("testing","Testing",CODE_REVIEW,new String[]{"test","verify","assert","check"},
   "Cover the normal case, boundaries (empty, one, many, maximum) and failure paths. Tests must fail when the code is wrong and must not depend on order or timing."),
  new Skill("review","Code review",EnumSet.of(ModelRouter.Role.REVIEWER),new String[]{},
   "Check each requirement is met, then correctness, crashes, edge cases, security and readability. Report only real problems with the exact fix. If everything is correct, say PASS — do not invent issues.")
 );

 /** Skills for one step: role defaults (no keywords) plus keyword matches, most specific first, within {@code budget} chars. */
 static List<Skill> pick(ModelRouter.Role role,String task,int budget){
  String t=" "+(task==null?"":task.toLowerCase(Locale.ROOT))+" ";List<Skill> matched=new ArrayList<>(),defaults=new ArrayList<>();
  for(Skill s:ALL_SKILLS){if(!s.roles.contains(role))continue;if(s.keywords.length==0){defaults.add(s);continue;}for(String k:s.keywords){String p=k.length()<=3?" "+k+" ":k;if(t.contains(p)){matched.add(s);break;}}}
  List<Skill> out=new ArrayList<>();int used=0;for(List<Skill> group:List.of(matched,defaults))for(Skill s:group){int size=s.title.length()+s.text.length()+4;if(used+size>budget)continue;out.add(s);used+=size;}
  return out;
 }
 static String guidance(ModelRouter.Role role,String task,int budget){List<Skill> skills=pick(role,task,budget);if(skills.isEmpty())return "";StringBuilder b=new StringBuilder("Guidelines:");for(Skill s:skills)b.append("\n- ").append(s.title).append(": ").append(s.text);return b.toString();}
}
