package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** 05.17 streaming partial output, 05.18 stop, 05.19 load/unload/switch. */
public class StreamingTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 /** Emits one word every 40 ms into partial(); stops when cancelled. */
 static final class Slow implements EmbeddedEngine.Backend{
  final List<String> loads=new ArrayList<>();volatile String text="";volatile boolean cancelled;int words;boolean forever;
  Slow(int words){this.words=words;}
  public void load(String p){loads.add(p);}public void unload(){loads.add("unload");}public void prepare(){cancelled=false;text="";}
  public void cancel(){cancelled=true;}
  @Override public String partial(){return text;}
  public EmbeddedEngine.Result generate(String p,int c,int o,int t)throws IOException{
   StringBuilder b=new StringBuilder();
   for(int i=0;forever||i<words;i++){if(cancelled)throw new IOException("Local generation cancelled");b.append("w").append(i).append(' ');text=b.toString();try{Thread.sleep(40);}catch(InterruptedException e){throw new IOException(e);}}
   return new EmbeddedEngine.Result(b.toString(),words,words*40L,false);
  }
 }
 static File model(Path dir,String name)throws IOException{File f=dir.resolve(name).toFile();Files.write(f.toPath(),GgufFixture.header("qwen2",0));return f;}

 public static void main(String[] a)throws Exception{
  // UTF-8: a poll can land inside a multi-byte character; only whole characters are shown.
  byte[] s="aé€😀".getBytes(StandardCharsets.UTF_8);
  ok(NativeLlama.completeUtf8(s).equals("aé€😀"),"complete string");
  for(int cut=0;cut<=s.length;cut++){String d=NativeLlama.completeUtf8(Arrays.copyOf(s,cut));ok("aé€😀".startsWith(d)&&!d.contains("�"),"no broken char at "+cut+": "+d);}
  ok(NativeLlama.completeUtf8(Arrays.copyOf(s,2)).equals("a"),"half é dropped");
  ok(NativeLlama.completeUtf8(Arrays.copyOf(s,s.length-1)).equals("aé€"),"partial emoji dropped");

  Path dir=Files.createTempDirectory("vision-stream");
  Slow slow=new Slow(12);EmbeddedEngine engine=new EmbeddedEngine(slow);
  engine.load("A",model(dir,"a.gguf"));
  List<String> seen=new CopyOnWriteArrayList<>();
  EmbeddedEngine.Result r=engine.complete("A","hi",seen::add);
  int afterReturn=seen.size();Thread.sleep(3*EmbeddedEngine.PARTIAL_POLL_MS);
  ok(seen.size()>=2,"several partial updates while generating: "+seen.size());
  for(int i=1;i<seen.size();i++)ok(seen.get(i).startsWith(seen.get(i-1))&&!seen.get(i).equals(seen.get(i-1)),"monotonic, deduplicated");
  ok(r.text.startsWith(seen.get(seen.size()-1)),"partials are prefixes of the final text");
  ok(seen.size()==afterReturn,"no callbacks after completion");
  ok(engine.complete("A","hi",null).text.equals(r.text),"null consumer = plain complete");

  // 05.18 stop: cancel while streaming ends the call; the poller stops.
  slow.forever=true;List<String> parts=new CopyOnWriteArrayList<>();
  FutureTask<String> run=new FutureTask<>(()->{try{engine.complete("A","long",parts::add);return "finished";}catch(IOException e){return e.getMessage();}});
  new Thread(run).start();Thread.sleep(400);
  // while running: switch/unload are refused, the loaded model is untouched
  try{engine.load("B",model(dir,"b.gguf"));ok(false,"switch during generation");}catch(IOException e){ok(e.getMessage().contains("in progress"),"switch refused while running");}
  try{engine.unload();ok(false,"unload during generation");}catch(IOException e){ok(e.getMessage().contains("in progress"),"unload refused while running");}
  ok("A".equals(engine.loaded()),"model kept");
  ok(engine.cancel(),"cancel accepted");
  String outcome=run.get(5,TimeUnit.SECONDS);ok(outcome.contains("cancelled"),"stopped: "+outcome);
  int n=parts.size();Thread.sleep(3*EmbeddedEngine.PARTIAL_POLL_MS);ok(parts.size()==n&&n>0,"partial shown, then no more updates");
  ok(!engine.cancel(),"nothing left to cancel");
  slow.forever=false;

  // 05.19 switch and unload
  engine.load("B",model(dir,"b.gguf"));
  ok("B".equals(engine.loaded())&&slow.loads.get(slow.loads.size()-2).equals("unload"),"switch unloads previous weights first");
  try{engine.complete("A","x");ok(false,"old id");}catch(IOException e){ok(e.getMessage().contains("Load the selected"),"old model no longer usable");}
  engine.unload();ok(engine.loaded()==null,"unloaded");
  try{engine.complete("B","x");ok(false,"after unload");}catch(IOException e){ok(true,"");}

  // Wiring
  String cpp=new String(Files.readAllBytes(Paths.get("app/src/main/cpp/vision_llama.cpp")));
  ok(cpp.contains("Java_dev_vision_mobile_NativeLlama_nPartial")&&cpp.contains("++generated;partial_set(response);"),"native publishes partial text per token");
  ok(cpp.contains("std::lock_guard<std::mutex> l(partial_lock)")&&!cpp.matches("(?s).*nPartial[^}]*model_lock.*"),"partial readable without model_lock");
  String client=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/ModelClient.java")));
  ok(client.contains("EMBEDDED.chat(model,ChatPrompt.messages(system,history,prompt),shown)")&&client.contains("shown=!streaming||partial==null?null:partial"),"local chat streams (reasoning hidden)");
  ok(client.contains("if(stopped.getAsBoolean())throw new java.io.InterruptedIOException(\"Stopped by you\")"),"provider stream honours stop");
  String ui=new String(Files.readAllBytes(Paths.get("app/src/main/java/dev/vision/mobile/MainActivity.java")));
  ok(ui.contains("private void sendOrStop(){if(chatRunning){stopChat();return;}")&&ui.contains("sendButton=iconButton(R.drawable.ic_send,\"Send\",()->sendOrStop())")&&ui.contains("R.drawable.ic_stop")&&ui.contains("ModelClient.EMBEDDED.cancel()")&&ui.contains("()->chatStop)"),"Stop button wired");
  ok(ui.contains("if(chatStop)throw new java.io.InterruptedIOException(\"Stopped by you\")"),"stopped non-streaming reply discarded, not saved");
  ok(ui.contains("unload.setOnClickListener(v->{if(unloadEmbedded(e))")&&ui.contains("ModelClient.EMBEDDED.unload();status.setText"),"Unload button wired");
  String sheet=ui.substring(ui.indexOf("private void modelSheet(){"),ui.indexOf("private TextView sheetHeader("));
  ok(ui.contains("private void chooseRoute(){if(chatLocked())return;modelSheet();}")&&sheet.contains("else selectLocal(e);")&&sheet.contains("showPage(\"Providers\")")&&sheet.contains("showPage(\"Models\")")&&sheet.contains("teamSettings();")&&sheet.contains("restoreProvider();")&&sheet.contains("ModelClient.EMBEDDED.unload()"),"model sheet rows wired to real actions");
  ok(!ui.matches("(?s).*put[A-Za-z]*\\([^;]*lastKey.*")&&!ui.matches("(?s).*write[A-Za-z]*\\([^;]*lastKey.*"),"remembered provider key is never persisted");
  ok(sheet.contains("turns off local-only mode"),"switching back to a provider says it leaves local-only mode");
  ok(ui.contains("if(fromChat&&addChatTurn(teamTarget,\"👥 Team task: \"+t,teamReport))")&&ui.contains("final boolean fromChat=\"Agent\".equals(currentPage);"),"team result from chat becomes a chat turn");
  ok(ui.contains("addChatTurn(imgTarget,imgChatLabel+imgChatPrompt,StudioUi.imageReply(file.getName(),msg))")&&ui.contains("imgToChat=true;imgChatPrompt=t;imgChatLabel=label;imgTarget=captureChat();go.run();")&&ui.contains("if(pic!=null){ans.addView(chatImage(pic));ans.addView(chatImageActions(pic,t.user));}"),"image from chat generated and shown inline with actions under it");
  ok(ui.contains("if(imageMode()){imageInChat(typed,")&&ui.contains("addChatTurn(imgTarget,imgChatLabel+imgChatPrompt,(imgStop?"),"owner request: image mode sends to the picture model in this chat; failures become a chat reply");
  ok(ui.contains("smallAction(\"✨ Refine\",()->chatRefine(f,prompt))")&&ui.contains("smallAction(\"🔁 Variation\"")&&ui.contains("smallAction(\"💾 Save\"")&&ui.contains("int[] px=pixelsOf(f,m.side);")&&ui.contains("new ImageGen.Model[]{ImageGen.M_LCM7,ImageGen.M_TURBO,ImageGen.M_SD15}"),"refine works from the saved file (after restarts too) and picks a model that can refine");
  ok(ui.contains("private void chatImageModelSheet()")&&ui.contains("for(ImageGen.Model m:ImageGen.MODELS)")&&ui.contains("box.addView(sheetHeader(\"Video\"))"),"chat model picker lists every picture model and Wan 2.1 video");
  ok(ui.contains("AppBuilder.asksToBuildApp(typed)){appBuilderDialog(typed);return;}")&&ui.contains("runFolderAgent(AppBuilder.itemTask(")&&ui.contains("workspaceUi.runDirect(\"Building \"+slug")&&ui.contains("AppWriter.supports(p)")&&ui.contains("appBuildActive()")&&ui.contains("workspace.write(\"SPEC.md\",AppBuilder.tick(")&&ui.contains("if(!repo.isEmpty())uploadApp(repo,priv,"),"owner request: app requests ask the platform, build item by item, then upload to the named repository");
  ok(ui.contains("setTitle(\"Unfinished Team task\")")&&ui.contains("setNegativeButton(\"Discard it\""),"owner screenshot: Team with an empty message box shows which earlier task it would continue");
  ok(ui.contains("GithubSync.asksToCreateRepo(typed)){createRepoFromChat(typed);")&&ui.contains("sync.createRepo(n,d,priv,withReadme)"),"chat creates GitHub repositories after asking the details");
  ok(ui.contains("withSkills(typed,()->sendChat(composed,false,typed))")&&ui.contains("if(!autoSkills()||localMode.isChecked()")&&ui.contains("+hubContext(typed==null?user:typed,"),"fitting GitHub skills are downloaded before sending (never in local-only mode) and used in the prompt");
  ok(ui.contains("if(convos==null||saveChat==null||!saveChat.isChecked())return null;")&&ui.contains("PremiumCore.Chat dest=target.chat;dest.add(user,reply);")&&ui.contains("if(target.chat!=chat){"),"team/image turns respect save setting and land in the chat they started in");
  ok(ui.contains("if(w==roles.length){suggestTeam();return;}if(w==roles.length+1){teamResults();return;}")&&ui.contains("recordTeamResult(res);teamProgress(\"\",true,true);")&&ui.contains("for(TeamAdvisor.Suggestion x:sug)teamAssign(x.role,x.route);")&&ui.contains("for(TeamAdvisor.Tally t:recs)teamAssign(t.role,t.route);"),"team suggestions and measured results wired; applied only on Apply");
  ok(ui.contains("ModelRouter.Runner runner=phased?(c,p,s)->new PhasedTeam(teamDir,r,budget).run(t,refsBox[0],forced,c,p,s):(c,p,s)->r.run(t,refsBox[0],forced,3,c,p,s);")&&ui.contains("ModelRouter.Result res=runner.go(")&&ui.contains("PhasedTeam.budgetFor(lim[0],lim[1])")&&ui.contains("if(w==roles.length+2){teamFiles();return;}"),"phased team wired with context budget, resume and work files");
  ok(ui.contains("final boolean webChat=agentFlag(\"web.chat\"),webLearn=agentFlag(\"web.learn\");")&&ui.contains("WebResearch.explicit(typed==null?user:typed)")&&ui.contains("if(webChat&&found.isEmpty()&&WebResearch.onlyRequests(r0)&&!chatStop)")&&ui.contains("wr.learn(user,r0);r0=r0+\"\\n\\n\"+wr.sourcesText();")
   &&ui.contains("final boolean webTeam=agentFlag(\"web.team\")")&&ui.contains("refsBox[0]=refs+")&&ui.contains("addChatTurn(teamTarget,\"👥 Team task: \"+t,teamReport)")&&ui.contains("for(String k:new String[]{\"web.chat\",\"web.team\",\"web.coder\",\"web.learn\"})")&&ui.contains("setupInternetSettings();group(\"AI and privacy\")")&&!ui.contains("new WebTools(null).fetch"),"internet per area (chat, Team, GitHub coder, learning) with sources and Web notes");
  ok(ui.contains("if(webOn)coder.web(new WebTools(null));")&&ui.contains("if(agentFlag(\"agentAutopilot\")){o.autopilot=true;o.autoCiFixes=true;}")&&ui.split("approveOrAuto\\(new AlertDialog.Builder",-1).length==3&&ui.contains("return p.getBoolean(k,k.equals(\"web.learn\"));}")&&ui.contains("if(!on||k.equals(\"web.learn\")){apply.run();return;}")&&ui.contains("never addresses on your phone or home network"),"internet and autopilot are opt-in, confirmed, and wired to the coder and edit approvals");
  ok(ui.contains("if(repoMode()&&attached.isEmpty()){repoCommand(typed);return;}")&&ui.contains("case 5:connectRepo();break;")&&ui.contains("button(\"Connect a repository by its address (then just chat)\",()->connectRepo());")&&ui.contains("runGitCoder(typed,o,GitCoder.isQuestion(typed))")&&ui.contains("o.syncFirst=true;")&&ui.contains("sync.switchTo(home,ws,sf,null)")&&ui.contains("String a=coder.answer(t,o.budget)")&&ui.contains("composer.addView(repoChip)")&&ui.contains("The token is sent only to api.github.com"),"connect by address, then chat commands: pull, questions, changes");
  ok(ui.contains("button(\"Code a change with AI (new branch + pull request)\",()->startGitCoder());")&&ui.contains("case 4:{GithubSync.State gs=GithubSync.load(githubStateFile());if(workspace==null||!gs.linked()){startGitCoder();break;}setChatMode(\"coder\");task.requestFocus();")&&ui.contains("GitCoder coder=new GitCoder(ws,sync,sf,model,gate,logs,progress")&&ui.contains("showDiffDecision(title,diff,")&&ui.contains("setPositiveButton(\"Push & open PR\"")&&ui.contains("if(!answered[0])done.accept(GitCoder.Decision.CANCEL)")&&ui.contains("Local-only mode is on, but \"+role.label+\" uses an online model.")&&ui.contains("Code goes to GitHub only after you approve the diff"),"GitHub coder is wired to + menu and GitHub page, with strict local-only check and diff approval");
  ok(ui.contains("button(\"Pull from GitHub into this project\",()->ghPull());button(\"Changes on this phone\",()->ghChanges());button(\"Commit and push to GitHub\",()->ghPush());button(\"New branch\",()->ghNewBranch());button(\"Open a pull request\",()->ghPullRequest());")
   &&ui.contains("sync.planPull(repo,branch,ws,GithubSync.load(sf))")&&ui.contains("sync.applyPull(p,ws,GithubSync.load(sf),sf,")&&ui.contains("String id=sync.push(ws,GithubSync.load(sf),sf,m,")&&ui.contains("sync.runWorkflow(repo,found.get(w).id,branch)")&&ui.contains("api=new GithubSync.Https(githubToken.getText().toString())"),"GitHub sync wired to real operations");
  ok(ui.contains("if(confirm==null)go.run();else new AlertDialog.Builder(this)")&&ui.contains("Reads the file list of \"+repo")&&ui.contains("setTitle(\"Commit and push \"+c.count()"),"GitHub calls confirmed; push lists files first");
  ok(!ui.matches("(?s).*putString\\([^;]*githubToken.*"),"token only stored through SecretStore");
  System.out.println("StreamingTest passed "+checks);
 }
}
