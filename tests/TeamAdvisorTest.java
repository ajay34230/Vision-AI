package dev.vision.mobile;

import java.util.*;

/** Team model suggestions (size + RAM) and results measured from finished team runs. */
public class TeamAdvisorTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static final long G=1L<<30;
 public static void main(String[] a)throws Exception{
  ok(TeamAdvisor.suggest(List.of(),8*G).isEmpty(),"nothing installed");
  ok(TeamAdvisor.suggest(List.of(new TeamAdvisor.Candidate("big",4_000_000_000L,12*G)),8*G).isEmpty(),"too big for RAM");
  List<TeamAdvisor.Suggestion> one=TeamAdvisor.suggest(List.of(new TeamAdvisor.Candidate("only",500_000_000L,2*G)),8*G);
  ok(one.size()==5&&one.stream().allMatch(s->s.route.model.equals("only")&&s.route.embedded()),"one model for all roles");
  List<TeamAdvisor.Candidate> three=List.of(new TeamAdvisor.Candidate("c7b",4_700_000_000L,8*G),new TeamAdvisor.Candidate("c05",490_000_000L,2*G),new TeamAdvisor.Candidate("c3b",1_900_000_000L,4*G),new TeamAdvisor.Candidate("c15",990_000_000L,3*G));
  Map<ModelRouter.Role,String> m=new EnumMap<>(ModelRouter.Role.class);for(TeamAdvisor.Suggestion s:TeamAdvisor.suggest(three,6*G))m.put(s.role,s.route.model);
  ok(m.get(ModelRouter.Role.PLANNER).equals("c05")&&m.get(ModelRouter.Role.DESIGNER).equals("c05"),"smallest plans and designs "+m);
  ok(m.get(ModelRouter.Role.EXPERT).equals("c3b")&&m.get(ModelRouter.Role.REVIEWER).equals("c3b"),"largest that fits (7B excluded at 6 GiB) fixes and reviews "+m);
  ok(m.get(ModelRouter.Role.CODER).equals("c15"),"middle codes "+m);
  Map<ModelRouter.Role,String> two=new EnumMap<>(ModelRouter.Role.class);for(TeamAdvisor.Suggestion s:TeamAdvisor.suggest(List.of(three.get(1),three.get(2)),6*G))two.put(s.role,s.route.model);
  ok(two.get(ModelRouter.Role.CODER).equals("c3b")&&two.get(ModelRouter.Role.PLANNER).equals("c05"),"two models: larger codes");
  for(TeamAdvisor.Suggestion s:TeamAdvisor.suggest(three,6*G))ok(!s.reason.isEmpty(),"every suggestion has a reason");

  // Results from real runs through ModelRouter (scripted models).
  ModelRouter.Route small=new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"small"),big=new ModelRouter.Route(EmbeddedEngine.ENDPOINT,"big"),rev=new ModelRouter.Route("https://api.example.com/v1/chat/completions","rev");
  TeamAdvisor adv=new TeamAdvisor();
  for(int run=0;run<4;run++){ModelRouter r=new ModelRouter(small);r.assign(ModelRouter.Role.EXPERT,big);r.assign(ModelRouter.Role.REVIEWER,rev);int[] n={0};
   ModelRouter.Result res=r.run("add a toggle to settings",null,ModelRouter.Role.CODER,3,(role,route,p)->role==ModelRouter.Role.REVIEWER?(++n[0]==1?"VERDICT: FIX\n1. x":"VERDICT: PASS"):"out",null,()->false);adv.record(res);}
  TeamAdvisor.Tally coder=adv.results(ModelRouter.Role.CODER).get(0),expert=adv.results(ModelRouter.Role.EXPERT).get(0);
  ok(coder.runs==4&&coder.passes==0&&expert.runs==4&&expert.passes==4,"coder judged by its own review, expert by the review after its fix");
  ok(adv.results(ModelRouter.Role.PLANNER).get(0).passes==4,"planner credited when the task passed");
  ok(adv.recommend(ModelRouter.Role.EXPERT).route.model.equals("big")&&adv.recommend(ModelRouter.Role.REVIEWER)==null,"recommendation; never for reviewer");
  ok(TeamAdvisor.describe(coder).contains("0 of 4 passed review (0%)"),"describe "+TeamAdvisor.describe(coder));
  // Not enough evidence → no recommendation; better pass rate wins.
  TeamAdvisor few=new TeamAdvisor();ModelRouter r2=new ModelRouter(big);ModelRouter.Result once=r2.run("add a toggle",null,ModelRouter.Role.CODER,1,(role,route,p)->role==ModelRouter.Role.REVIEWER?"VERDICT: PASS":"out",null,()->false);few.record(once);few.record(once);
  ok(few.recommend(ModelRouter.Role.CODER)==null&&TeamAdvisor.describe(few.results(ModelRouter.Role.CODER).get(0)).contains("needs 1 more run"),"needs "+TeamAdvisor.MIN_RUNS+" runs");
  few.record(once);ok(few.recommend(ModelRouter.Role.CODER).route.model.equals("big"),"recommended after enough runs");
  for(int i=0;i<3;i++)adv.record(once);ok(adv.recommend(ModelRouter.Role.CODER).route.model.equals("big"),"100% beats 0%");
  // Persistence round trip, no secrets, junk ignored.
  String ser=adv.serialize();TeamAdvisor back=TeamAdvisor.parse(ser+"junk\nPLANNER\tx\ty\t-1\t0\t0\nNOPE\ta\tb\t1\t1\t1\n");
  ok(back.serialize().equals(ser),"round trip");ok(!ser.contains("key")&&!ser.contains("toggle"),"no keys or task text stored");
  ok(TeamAdvisor.parse(null).isEmpty()&&TeamAdvisor.parse("").isEmpty(),"empty");
  System.out.println("TeamAdvisorTest passed "+checks);
 }
}
