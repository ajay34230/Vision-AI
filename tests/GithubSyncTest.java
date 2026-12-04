package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** GitHub sync against an in-memory fake of the GitHub REST endpoints it uses: pull, status, push, conflicts, secrets, branches, PRs, Actions. */
public class GithubSyncTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static byte[] b(String s){return s.getBytes(StandardCharsets.UTF_8);}

 /** Minimal GitHub: blobs, trees (flat path→sha), commits, branch refs, pulls, workflows. Records every call. */
 static class FakeGithub implements GithubSync.Api{
  final Map<String,byte[]> blobs=new HashMap<>();final Map<String,Map<String,String>> trees=new HashMap<>();final Map<String,String[]> commits=new HashMap<>();final Map<String,String> refs=new HashMap<>();
  final List<String> calls=new ArrayList<>();final List<String> dispatched=new ArrayList<>();int seq;boolean truncated;String token="good";String sentToken="good";
  String tree(Map<String,String> files){String id="tree"+(++seq);trees.put(id,new TreeMap<>(files));return id;}
  String commit(String tree,String parent){String id=String.format(java.util.Locale.ROOT,"%040x",++seq);commits.put(id,new String[]{tree,parent});return id;}
  void put(String branch,Map<String,String> text){Map<String,String> files=new TreeMap<>();for(Map.Entry<String,String> e:text.entrySet()){byte[] d=b(e.getValue());String sha=GithubSync.blobSha(d);blobs.put(sha,d);files.put(e.getKey(),sha);}String parent=refs.get(branch);refs.put(branch,commit(tree(files),parent));}
  Map<String,String> files(String branch){return trees.get(commits.get(refs.get(branch))[0]);}
  String text(String branch,String path){String sha=files(branch).get(path);return sha==null?null:new String(blobs.get(sha),StandardCharsets.UTF_8);}
  static GithubSync.Response r(int code,Object body){return new GithubSync.Response(code,body==null?"":Json.write(body));}
  @SuppressWarnings("unchecked")
  public GithubSync.Response call(String method,String path,String json)throws IOException{calls.add(method+" "+path);if(!token.equals(sentToken))return r(401,Json.map("message","Bad credentials"));
   Map<String,Object> body=json==null?null:Json.object(json);String base="/repos/me/app";
   if(path.equals("/user"))return r(200,Json.map("login","me"));
   if(!path.startsWith(base))return r(404,Json.map("message","Not Found"));String p=path.substring(base.length());
   if(method.equals("GET")&&p.isEmpty())return r(200,Json.map("full_name","me/app","default_branch","main","private",true,"size",12L,"permissions",Json.map("admin",false,"push",true,"pull",true)));
   if(method.equals("GET")&&p.startsWith("/branches/")){String br=p.substring(10);String c=refs.get(br);if(c==null)return r(404,Json.map("message","Branch not found"));return r(200,Json.map("name",br,"commit",Json.map("sha",c,"commit",Json.map("tree",Json.map("sha",commits.get(c)[0])))));}
   if(method.equals("GET")&&p.startsWith("/git/trees/")){String id=p.substring(11,p.indexOf('?'));List<Object> l=new ArrayList<>();for(Map.Entry<String,String> e:trees.get(id).entrySet())l.add(Json.map("path",e.getKey(),"mode","100644","type","blob","sha",e.getValue(),"size",(long)blobs.get(e.getValue()).length));return r(200,Json.map("sha",id,"tree",l,"truncated",truncated));}
   if(method.equals("GET")&&p.startsWith("/git/blobs/")){byte[] d=blobs.get(p.substring(11));String enc=Base64.getMimeEncoder().encodeToString(d);return r(200,Json.map("sha",p.substring(11),"encoding","base64","content",enc+"\n"));}
   if(method.equals("POST")&&p.equals("/git/blobs")){byte[] d=Base64.getDecoder().decode(Json.str(body,"content"));String sha=GithubSync.blobSha(d);blobs.put(sha,d);return r(201,Json.map("sha",sha));}
   if(method.equals("POST")&&p.equals("/git/trees")){Map<String,String> files=new TreeMap<>(trees.get(Json.str(body,"base_tree")));for(Object o:Json.arr(body,"tree")){Map<String,Object> e=(Map<String,Object>)o;if(e.get("sha")==null)files.remove(Json.str(e,"path"));else files.put(Json.str(e,"path"),Json.str(e,"sha"));}return r(201,Json.map("sha",tree(files)));}
   if(method.equals("POST")&&p.equals("/git/commits")){List<Object> parents=Json.arr(body,"parents");return r(201,Json.map("sha",commit(Json.str(body,"tree"),(String)parents.get(0))));}
   if(method.equals("PATCH")&&p.startsWith("/git/refs/heads/")){String br=p.substring(16);String c=Json.str(body,"sha");if(!Objects.equals(commits.get(c)[1],refs.get(br)))return r(422,Json.map("message","Update is not a fast forward"));refs.put(br,c);return r(200,Json.map("ref","refs/heads/"+br));}
   if(method.equals("POST")&&p.equals("/git/refs")){String ref=Json.str(body,"ref");if(refs.containsKey(ref.substring(11)))return r(422,Json.map("message","Reference already exists"));refs.put(ref.substring(11),Json.str(body,"sha"));return r(201,Json.map("ref",ref));}
   if(method.equals("POST")&&p.equals("/pulls"))return r(201,Json.map("html_url","https://github.com/me/app/pull/1","number",1L));
   if(method.equals("GET")&&p.startsWith("/actions/workflows?"))return r(200,Json.map("total_count",1L,"workflows",List.of(Json.map("id",42L,"name","Android build (Vision)","path",GithubSync.ANDROID_WORKFLOW_PATH,"state","active"))));
   if(method.equals("POST")&&p.equals("/actions/workflows/42/dispatches")){dispatched.add(Json.str(body,"ref"));return r(204,null);}
   return r(404,Json.map("message","Not Found"));}
 }

 public static void main(String[] a)throws Exception{
  // Json
  Map<String,Object> j=Json.object("{\"a\":[1,2.5,true,null,\"x\\n\\u00e9\\\"\"],\"b\":{}}");ok(Json.arr(j,"a").size()==5&&"x\né\"".equals(Json.arr(j,"a").get(4))&&Json.arr(j,"a").get(0).equals(1L),"json parse");
  ok(Json.object(Json.write(j)).equals(j),"json round trip");boolean bad=false;try{Json.parse("{\"a\":1}x");}catch(IOException e){bad=true;}ok(bad,"trailing junk refused");
  StringBuilder deep=new StringBuilder();for(int i=0;i<100;i++)deep.append('[');bad=false;try{Json.parse(deep.toString());}catch(IOException e){bad=true;}ok(bad,"depth bounded");
  // Rules
  ok(GithubSync.blobSha(b("hello\n")).equals("ce013625030ba8dba906f756967f9e9ca394464a"),"git blob id matches git hash-object");
  for(String s:new String[]{"local.properties","app/release.jks",".env",".env.production","keys/id_rsa","app/google-services.json","config/api_secret.txt","signing.keystore"})ok(GithubSync.secretLike(s),"secret: "+s);
  ok(!GithubSync.secretLike("app/src/Main.kt")&&!GithubSync.secretLike("docs/secrets-guide.md"),"normal files allowed");
  List<String> gi=List.of("# comment","*.log","out/","/dist","secret-notes.txt");
  ok(GithubSync.ignored("build/app.apk",null)&&GithubSync.ignored("app/build/x.class",null)&&GithubSync.ignored(".gradle/caches/a",null)&&GithubSync.ignored("x/node_modules/y.js",null),"build folders");
  ok(GithubSync.ignored("logs/a.log",gi)&&GithubSync.ignored("out/a.txt",gi)&&GithubSync.ignored("dist/a.js",gi)&&!GithubSync.ignored("src/out.kt",gi)&&!GithubSync.ignored("src/a.kt",gi),"gitignore rules");
  ok(GithubSync.branch("feature/login-2").equals("feature/login-2"),"branch ok");for(String bad2:new String[]{"","a..b","/x","x/","x.lock","a b","x;rm"}){bad=false;try{GithubSync.branch(bad2);}catch(IOException e){bad=true;}ok(bad,"bad branch "+bad2);}

  // Pull into an empty project
  FakeGithub gh=new FakeGithub();gh.put("main",new LinkedHashMap<>(Map.of("README.md","# App\n","app/src/Main.kt","fun main() {}\n","local.properties","sdk.dir=/secret\n","build/out.txt","x")));
  File projDir=Files.createTempDirectory("ghproj").toFile();Workspace ws=new Workspace(projDir);File state=new File(Files.createTempDirectory("ghstate").toFile(),"github.json");
  GithubSync sync=new GithubSync(gh);ok(sync.user().equals("me"),"token check");
  GithubSync.State st=GithubSync.load(state);ok(!st.linked(),"not linked");
  GithubSync.PullPlan plan=sync.planPull("me/app","main",ws,st);
  ok(plan.download.equals(List.of("README.md","app/src/Main.kt"))&&plan.skipped.size()==2&&plan.conflicts.isEmpty(),"plan: "+plan.describe()+" "+plan.download+" "+plan.skipped);
  ok(projDir.list().length==0,"planning changes nothing");
  sync.applyPull(plan,ws,st,state,null);
  ok(ws.read("app/src/Main.kt").equals("fun main() {}\n")&&!ws.exists("local.properties")&&!new File(projDir,"build").exists(),"pulled files, secrets and build output not written");
  st=GithubSync.load(state);ok(st.linked()&&st.repo.equals("me/app")&&st.files.size()==2&&st.commit.equals(gh.refs.get("main")),"state saved");
  ok(GithubSync.status(ws,st).isEmpty(),"clean after pull");

  // Local edits → status → push
  ws.write("app/src/Main.kt","fun main() { println(\"hi\") }\n");ws.write("app/src/Util.kt","fun util() = 1\n");ws.write("local.properties","sdk.dir=/mine\n");ws.write(".env","TOKEN=abc\n");ws.delete("README.md");
  GithubSync.Changes c=GithubSync.status(ws,st);
  ok(c.added.equals(List.of("app/src/Util.kt"))&&c.modified.equals(List.of("app/src/Main.kt"))&&c.deleted.equals(List.of("README.md")),"status "+c.describe(10));
  ok(c.kept.contains("local.properties")&&c.kept.contains(".env"),"secrets kept on phone "+c.kept);
  gh.calls.clear();String commit=sync.push(ws,st,state,"Say hi",null);
  ok(gh.refs.get("main").equals(commit)&&gh.text("main","app/src/Main.kt").contains("hi")&&gh.text("main","app/src/Util.kt")!=null&&gh.text("main","README.md")==null,"pushed to GitHub");
  ok(gh.files("main").get("local.properties").equals(GithubSync.blobSha(b("sdk.dir=/secret\n")))&&!gh.files("main").containsKey(".env"),"secrets never uploaded");
  ok(gh.calls.stream().noneMatch(x->x.contains("local.properties")||x.contains(".env")),"no secret file in any call");
  st=GithubSync.load(state);ok(GithubSync.status(ws,st).isEmpty(),"clean after push");
  bad=false;try{sync.push(ws,st,state,"again",null);}catch(IOException e){bad=e.getMessage().contains("Nothing to push");}ok(bad,"nothing to push");
  bad=false;try{ws.write("x.txt","1");sync.push(ws,st,state," ",null);}catch(IOException e){bad=e.getMessage().contains("commit message");}ok(bad,"message required");ws.delete("x.txt");

  // Someone else changes GitHub: different file → push still works (no overwrite); same file → refused
  Map<String,String> remoteNow=new TreeMap<>();for(Map.Entry<String,String> e:gh.files("main").entrySet())remoteNow.put(e.getKey(),new String(gh.blobs.get(e.getValue()),StandardCharsets.UTF_8));
  remoteNow.put("docs/notes.md","from the web\n");gh.put("main",remoteNow);
  ws.write("app/src/Util.kt","fun util() = 2\n");String c2=sync.push(ws,GithubSync.load(state),state,"Util 2",null);
  ok(gh.text("main","docs/notes.md").equals("from the web\n")&&gh.text("main","app/src/Util.kt").contains("2"),"other people's changes kept");
  st=GithubSync.load(state);GithubSync.PullPlan p2=sync.planPull("me/app","main",ws,st);ok(p2.download.equals(List.of("docs/notes.md"))&&p2.conflicts.isEmpty(),"next pull fetches their file "+p2.download+p2.conflicts);
  sync.applyPull(p2,ws,st,state,null);ok(ws.read("docs/notes.md").equals("from the web\n"),"pulled their file");
  remoteNow=new TreeMap<>();for(Map.Entry<String,String> e:gh.files("main").entrySet())remoteNow.put(e.getKey(),new String(gh.blobs.get(e.getValue()),StandardCharsets.UTF_8));remoteNow.put("app/src/Main.kt","fun main() { web() }\n");gh.put("main",remoteNow);
  ws.write("app/src/Main.kt","fun main() { phone() }\n");String before=gh.refs.get("main");
  bad=false;try{sync.push(ws,GithubSync.load(state),state,"clash",null);}catch(IOException e){bad=e.getMessage().contains("also changed on GitHub")&&e.getMessage().contains("app/src/Main.kt");}ok(bad&&gh.refs.get("main").equals(before),"conflicting push refused, GitHub unchanged");
  GithubSync.PullPlan p3=sync.planPull("me/app","main",ws,GithubSync.load(state));ok(p3.conflicts.equals(List.of("app/src/Main.kt"))&&!p3.download.contains("app/src/Main.kt"),"pull reports the conflict and keeps the phone's copy");
  sync.applyPull(p3,ws,GithubSync.load(state),state,null);ok(ws.read("app/src/Main.kt").contains("phone()"),"phone copy untouched");

  // Deleted on GitHub and unchanged here → deleted on pull
  remoteNow.remove("docs/notes.md");remoteNow.put("app/src/Main.kt","fun main() { phone() }\n");gh.put("main",remoteNow);
  GithubSync.PullPlan p4=sync.planPull("me/app","main",ws,GithubSync.load(state));ok(p4.delete.equals(List.of("docs/notes.md"))&&p4.conflicts.isEmpty()&&p4.same.contains("app/src/Main.kt"),"delete plan "+p4.delete+" conflicts "+p4.conflicts);
  sync.applyPull(p4,ws,GithubSync.load(state),state,null);ok(!ws.exists("docs/notes.md")&&GithubSync.status(ws,GithubSync.load(state)).isEmpty(),"deleted and clean");

  // Unsafe paths and large repos
  gh.put("evil",Map.of("../outside.txt","x","ok.txt","y"));GithubSync.PullPlan pe=sync.planPull("me/app","evil",new Workspace(Files.createTempDirectory("e").toFile()),new GithubSync.State());ok(pe.download.equals(List.of("ok.txt"))&&pe.skipped.stream().anyMatch(s->s.contains("unsafe")),"path traversal skipped "+pe.skipped);
  gh.truncated=true;bad=false;try{sync.planPull("me/app","main",ws,GithubSync.load(state));}catch(IOException e){bad=e.getMessage().contains("too large");}ok(bad,"truncated tree refused");gh.truncated=false;

  // Branch, PR, Actions, errors
  sync.createBranch("me/app","main","feature/x");ok(gh.refs.get("feature/x").equals(gh.refs.get("main")),"branch created");
  ok(sync.pullRequest("me/app","feature/x","main","Add x","body").equals("https://github.com/me/app/pull/1"),"PR url");
  List<GithubSync.Workflow> wf=sync.workflows("me/app");ok(wf.size()==1&&wf.get(0).id==42,"workflows");sync.runWorkflow("me/app",42,"feature/x");ok(gh.dispatched.equals(List.of("feature/x")),"workflow dispatched");
  bad=false;try{sync.planPull("me/app","nope",ws,GithubSync.load(state));}catch(IOException e){bad=e.getMessage().startsWith("Not found on GitHub");}ok(bad,"404 explained");
  gh.sentToken="bad";bad=false;try{sync.user();}catch(IOException e){bad=e.getMessage().contains("rejected the token");}ok(bad,"401 explained");
  ok(GithubSync.ANDROID_WORKFLOW.contains("workflow_dispatch")&&GithubSync.ANDROID_WORKFLOW.contains("permissions:\n  contents: read")&&GithubSync.ANDROID_WORKFLOW.contains("assembleDebug"),"workflow template");
  System.out.println("GithubSyncTest passed "+checks);
 }
}
