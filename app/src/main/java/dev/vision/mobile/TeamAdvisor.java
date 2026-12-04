package dev.vision.mobile;

import java.util.*;

/**
 * Helps choose a model for each team role. Two sources, both shown to the user with their reasons before anything changes:
 * (1) suggestions from the installed on-device models and the phone's memory (size is the only evidence: bigger models
 * usually code and review better but run slower); (2) results measured on this phone — for each role and model, how often
 * its work passed review and how long it took. Nothing here contacts a network or stores keys. Android-free.
 */
final class TeamAdvisor {
 /** Recommendations from results need at least this many measured runs for a model in a role. */
 static final int MIN_RUNS=3;
 static final class Candidate{final String id;final long bytes,minRam;Candidate(String id,long bytes,long minRam){this.id=id;this.bytes=bytes;this.minRam=minRam;}}
 static final class Suggestion{final ModelRouter.Role role;final ModelRouter.Route route;final String reason;Suggestion(ModelRouter.Role role,ModelRouter.Route route,String reason){this.role=role;this.route=route;this.reason=reason;}}

 /** Assigns installed on-device models to roles by size: the smallest that fits plans and designs, the largest fixes and reviews. Empty when none fits. */
 static List<Suggestion> suggest(List<Candidate> installed,long physicalRam){List<Candidate> fit=new ArrayList<>();for(Candidate c:installed)if(c!=null&&c.minRam<=physicalRam)fit.add(c);fit.sort(Comparator.comparingLong(c->c.bytes));List<Suggestion> out=new ArrayList<>();if(fit.isEmpty())return out;
  Candidate small=fit.get(0),large=fit.get(fit.size()-1),mid=fit.size()>=3?fit.get(fit.size()/2):large;
  if(fit.size()==1){for(ModelRouter.Role r:ModelRouter.Role.values())out.add(new Suggestion(r,local(small),"Only model that fits this phone; one model for every role also avoids reloading between steps"));return out;}
  out.add(new Suggestion(ModelRouter.Role.PLANNER,local(small),"Smallest model: plans are short, so speed matters more than skill"));
  out.add(new Suggestion(ModelRouter.Role.DESIGNER,local(small),"Smallest model: design notes are short text; same model as the planner, so no reload"));
  out.add(new Suggestion(ModelRouter.Role.CODER,local(mid),fit.size()>=3?"Middle-sized model: a balance of speed and code quality":"Larger model: code quality matters most"));
  out.add(new Suggestion(ModelRouter.Role.EXPERT,local(large),"Largest model that fits: hard problems and fixes after a failed review"));
  out.add(new Suggestion(ModelRouter.Role.REVIEWER,local(large),"Largest model that fits: a weak reviewer lets bugs pass"));
  return out;}
 private static ModelRouter.Route local(Candidate c){return new ModelRouter.Route(EmbeddedEngine.ENDPOINT,c.id);}

 /** Measured results for one model in one role. */
 static final class Tally{final ModelRouter.Role role;final ModelRouter.Route route;int runs,passes;long millis;Tally(ModelRouter.Role role,ModelRouter.Route route){this.role=role;this.route=route;}
  int percent(){return runs==0?0:Math.round(100f*passes/runs);}long averageMillis(){return runs==0?0:millis/runs;}}
 private final Map<String,Tally> tallies=new LinkedHashMap<>();
 private static String key(ModelRouter.Role role,ModelRouter.Route r){return role.name()+"\t"+r.serialize();}
 private Tally tally(ModelRouter.Role role,ModelRouter.Route r){return tallies.computeIfAbsent(key(role,r),k->new Tally(role,r));}

 /**
  * Adds a finished team run. Coder and expert steps count as passed when the next review said PASS; planner and designer
  * count as passed when the whole task passed; the reviewer only gets runs and time (its own verdicts cannot grade it).
  */
 void record(ModelRouter.Result res){if(res==null)return;List<ModelRouter.Step> st=res.steps;
  for(int i=0;i<st.size();i++){ModelRouter.Step s=st.get(i);if(s.route==null||s.outcome.startsWith("failed")||s.outcome.equals("empty reply"))continue;Tally t=tally(s.role,s.route);
   if(s.role==ModelRouter.Role.CODER||s.role==ModelRouter.Role.EXPERT){String verdict=null;for(int j=i+1;j<st.size();j++)if(st.get(j).role==ModelRouter.Role.REVIEWER){verdict=st.get(j).outcome;break;}if(verdict==null)continue;t.runs++;if(verdict.equals("PASS"))t.passes++;}
   else{t.runs++;if(s.role!=ModelRouter.Role.REVIEWER&&res.passed)t.passes++;}
   t.millis+=s.millis;}
  while(tallies.size()>200)tallies.remove(tallies.keySet().iterator().next());}

 /** Best measured model for a role (highest pass rate, then fastest), or null when there is not enough evidence or the role is the reviewer. */
 Tally recommend(ModelRouter.Role role){if(role==ModelRouter.Role.REVIEWER)return null;Tally best=null;for(Tally t:tallies.values()){if(t.role!=role||t.runs<MIN_RUNS)continue;if(best==null||t.percent()>best.percent()||(t.percent()==best.percent()&&t.averageMillis()<best.averageMillis()))best=t;}return best;}
 List<Tally> results(ModelRouter.Role role){List<Tally> l=new ArrayList<>();for(Tally t:tallies.values())if(t.role==role)l.add(t);l.sort((a,b)->a.percent()!=b.percent()?b.percent()-a.percent():Long.compare(a.averageMillis(),b.averageMillis()));return l;}
 boolean isEmpty(){return tallies.isEmpty();}

 /** One line per tally, for the results screen. */
 static String describe(Tally t){String what=t.role==ModelRouter.Role.REVIEWER?t.runs+" review"+(t.runs==1?"":"s"):t.role==ModelRouter.Role.CODER||t.role==ModelRouter.Role.EXPERT?t.passes+" of "+t.runs+" passed review ("+t.percent()+"%)":t.passes+" of "+t.runs+" tasks passed ("+t.percent()+"%)";
  return shortName(t.route)+": "+what+String.format(Locale.ROOT," • average %.0f s",t.averageMillis()/1000.0)+(t.runs<MIN_RUNS&&t.role!=ModelRouter.Role.REVIEWER?" • needs "+(MIN_RUNS-t.runs)+" more run"+(MIN_RUNS-t.runs==1?"":"s")+" to recommend":"");}

 /** Display name without packaging suffixes, e.g. "on-device Qwen2.5-Coder-3B". */
 static String shortName(ModelRouter.Route r){return r.toString().replace("-Instruct-GGUF","").replace("-GGUF","");}
 String serialize(){StringBuilder b=new StringBuilder();for(Tally t:tallies.values())b.append(t.role.name()).append('\t').append(t.route.serialize()).append('\t').append(t.runs).append('\t').append(t.passes).append('\t').append(t.millis).append('\n');return b.toString();}
 static TeamAdvisor parse(String s){TeamAdvisor a=new TeamAdvisor();if(s==null)return a;for(String line:s.split("\n")){String[] p=line.split("\t");if(p.length!=6)continue;try{ModelRouter.Role role=ModelRouter.Role.valueOf(p[0]);ModelRouter.Route r=ModelRouter.Route.parse(p[1]+"\t"+p[2]);if(r==null)continue;int runs=Integer.parseInt(p[3]),passes=Integer.parseInt(p[4]);long ms=Long.parseLong(p[5]);if(runs<0||passes<0||passes>runs||ms<0)continue;Tally t=a.tally(role,r);t.runs=runs;t.passes=passes;t.millis=ms;}catch(RuntimeException ignored){}}return a;}
}
