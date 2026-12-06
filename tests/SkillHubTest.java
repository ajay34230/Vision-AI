package dev.vision.mobile;
import java.io.IOException;import java.nio.charset.StandardCharsets;import java.util.*;
/** Owner request: chat creates GitHub repositories itself, and a skills add-on store with auto download from GitHub. */
public class SkillHubTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 public static void main(String[] a)throws Exception{
  String sha="0123456789abcdef0123456789abcdef01234567";Map<String,String> web=new HashMap<>();List<String> asked=new ArrayList<>();
  web.put("https://api.github.com/repos/acme/skills","{\"default_branch\":\"main\",\"license\":{\"spdx_id\":\"Apache-2.0\"}}");
  web.put("https://api.github.com/repos/acme/skills/branches/main","{\"commit\":{\"sha\":\""+sha+"\"}}");
  web.put("https://api.github.com/repos/acme/skills/git/trees/"+sha+"?recursive=1","{\"tree\":[{\"path\":\"skills/pdf/SKILL.md\",\"type\":\"blob\",\"size\":300},{\"path\":\"skills/pdf/scripts/run.py\",\"type\":\"blob\",\"size\":10},{\"path\":\"skills/frontend-design/SKILL.md\",\"type\":\"blob\",\"size\":200},{\"path\":\".github/x/SKILL.md\",\"type\":\"blob\",\"size\":10},{\"path\":\"skills/huge/SKILL.md\",\"type\":\"blob\",\"size\":9000000},{\"path\":\"README.md\",\"type\":\"blob\",\"size\":10}]}");
  web.put("https://raw.githubusercontent.com/acme/skills/"+sha+"/skills/pdf/SKILL.md","---\nname: pdf\ndescription: Read, merge, split and fill PDF forms. Use when the user works with PDF files.\nlicense: Proprietary\n---\n# PDF\nUse pypdf to merge files.\n");
  web.put("https://raw.githubusercontent.com/acme/skills/"+sha+"/skills/frontend-design/SKILL.md","---\nname: frontend-design\ndescription: >\n  Build distinctive web interfaces\n  with bold typography.\n---\nPick a clear aesthetic.\n");
  SkillHub.Http h=(url,max)->{asked.add(url);String v=web.get(url);if(v==null)throw new IOException("404 "+url);byte[] b=v.getBytes(StandardCharsets.UTF_8);if(b.length>max)throw new IOException("too large");return b;};
  List<SkillHub.Skill> cat=SkillHub.catalog(h,"https://github.com/acme/skills");
  ok(cat.size()==2&&cat.get(0).name.equals("pdf")&&cat.get(1).name.equals("frontend-design"),"SKILL.md folders become the catalog; scripts, hidden folders and oversized files are skipped");
  ok(cat.get(1).description.equals("Build distinctive web interfaces with bold typography."),"folded YAML descriptions are read");
  boolean pinned=true;for(String u:asked)if(u.contains("raw.githubusercontent.com")&&!u.contains("/"+sha+"/"))pinned=false;ok(pinned&&cat.get(0).commit.equals(sha)&&cat.get(0).rawUrl().contains(sha),"every file comes from one pinned commit");
  for(String u:asked)ok(u.startsWith("https://api.github.com/")||u.startsWith("https://raw.githubusercontent.com/"),"only GitHub hosts: "+u);
  ok(cat.get(0).license.equals("Apache-2.0")&&cat.get(0).key().equals("acme_skills_pdf"),"licence and a safe storage key");
  ok(SkillHub.match(cat,"merge these two PDF files into one",2).size()==1&&SkillHub.match(cat,"merge these two PDF files into one",2).get(0).name.equals("pdf"),"a PDF request picks the pdf skill");
  ok(SkillHub.match(cat,"design a landing page frontend for my bakery",2).get(0).name.equals("frontend-design"),"a frontend request picks the design skill");
  ok(SkillHub.match(cat,"what is the capital of France?",2).isEmpty()&&SkillHub.match(cat,"hello",2).isEmpty(),"ordinary chat downloads nothing");
  String text=SkillHub.text(cat.get(0),web.get("https://raw.githubusercontent.com/acme/skills/"+sha+"/skills/pdf/SKILL.md"));ok(text.startsWith("# pdf\n")&&text.contains("pypdf")&&!text.contains("license: Proprietary"),"installed text: title, description and instructions without front matter");
  List<SkillHub.Skill> back=SkillHub.fromJson(SkillHub.toJson(cat));ok(back.size()==2&&back.get(1).description.equals(cat.get(1).description)&&back.get(0).commit.equals(sha),"catalog saves and loads");
  try{SkillHub.repo("not a repo");ok(false,"bad repo refused");}catch(IOException e){ok(true,"bad repo refused");}
  ok(SkillHub.repo("anthropics/skills").equals("anthropics/skills")&&SkillHub.DEFAULT_SOURCES.contains("anthropics/skills"),"default source");
  try{SkillHub.HTTPS.get("https://evil.example.com/x",10);ok(false,"other hosts refused");}catch(IOException e){ok(e.getMessage().contains("Refused"),"other hosts refused");}

  // New GitHub repositories from chat
  ok(GithubSync.asksToCreateRepo("Create a GitHub repo called notes-app")&&GithubSync.asksToCreateRepo("make a new private repository for my bus project")&&GithubSync.asksToCreateRepo("new repo please"),"repo creation requests are recognised");
  ok(!GithubSync.asksToCreateRepo("how do I create a github repo?")&&!GithubSync.asksToCreateRepo("explain what a repository is")&&!GithubSync.asksToCreateRepo("create a python script"),"questions and other tasks are not");
  ok(GithubSync.repoNameHint("Create a GitHub repo called notes-app.").equals("notes-app")&&GithubSync.repoNameHint("create a repository named \"Bus Fleet\"").equals("Bus")&&GithubSync.repoNameHint("new repo").isEmpty(),"the name in the message fills the form");
  ok(GithubSync.asksPublic("create a public repo")&&!GithubSync.asksPublic("create a private repo")&&!GithubSync.asksPublic("create a repo"),"private unless public is asked");
  try{GithubSync.repoName("bad/name");ok(false,"invalid names refused");}catch(IOException e){ok(true,"invalid names refused");}
  ok(GithubSync.repoName(" my app ").equals("my-app"),"spaces become dashes");
  String[] seen=new String[2];GithubSync.Api api=(m,p,j)->{seen[0]=m+" "+p;seen[1]=j;return new GithubSync.Response(201,"{\"full_name\":\"me/notes-app\",\"html_url\":\"https://github.com/me/notes-app\",\"default_branch\":\"main\"}");};
  String[] r=new GithubSync(api).createRepo("notes-app","Notes",true,true);
  ok(seen[0].equals("POST /user/repos")&&seen[1].contains("\"private\":true")&&seen[1].contains("\"auto_init\":true")&&seen[1].contains("\"name\":\"notes-app\""),"creates through POST /user/repos with the chosen details");
  ok(r[0].equals("me/notes-app")&&r[1].equals("https://github.com/me/notes-app")&&r[2].equals("main"),"reports the new repository");
  GithubSync.Api dup=(m,p,j)->new GithubSync.Response(422,"{\"message\":\"Repository creation failed.\",\"errors\":[{\"message\":\"name already exists on this account\"}]}");
  try{new GithubSync(dup).createRepo("notes-app","",true,true);ok(false,"duplicate explained");}catch(IOException e){ok(e.getMessage().contains("already have a repository named notes-app"),"duplicate explained");}
  GithubSync.Api no=(m,p,j)->new GithubSync.Response(403,"{\"message\":\"Resource not accessible by personal access token\"}");
  try{new GithubSync(no).createRepo("x","",true,false);ok(false,"permission explained");}catch(IOException e){ok(e.getMessage().contains("Administration"),"permission explained");}
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("SkillHubTest passed");}
}
