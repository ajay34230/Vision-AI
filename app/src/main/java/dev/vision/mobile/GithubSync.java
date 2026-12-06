package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/**
 * Two-way GitHub sync for a project folder through the REST API (Git Data API), so work can live on GitHub and builds can
 * run on GitHub Actions instead of the phone. No git binary. Every network call goes through {@link Api}; the app asks the
 * user before each call that sends anything and shows the exact files. Secret-like and build files are never uploaded or
 * overwritten. A push refuses to overwrite files that also changed on GitHub since the last pull. Android-free.
 *
 * Sync state (repo, branch, base commit and the blob id of every synced file) lives in a JSON file outside the project.
 */
final class GithubSync {
 /** One HTTPS call to api.github.com: method, path (starting with /), JSON body or null. */
 interface Api{Response call(String method,String path,String json)throws IOException;
  /** GET that GitHub answers with a redirect (artifact downloads); returns the Location. The token goes only to api.github.com. */
  default String redirect(String path)throws IOException{throw new IOException("Downloads are not available");}}
 /** Opens a file on GitHub's artifact storage, without the token. */
 interface Storage{InputStream open(String url)throws IOException;}
 static final class Response{final int code;final String body;Response(int code,String body){this.code=code;this.body=body==null?"":body;}}
 /** The real API: HTTPS to api.github.com only, no redirects, bounded responses; the token is sent only there. */
 static final class Https implements Api{private final String token;Https(String token)throws IOException{String t=token==null?"":token.trim();if(!t.isEmpty()&&!t.matches("[A-Za-z0-9_]{1,512}"))throw new IOException("Invalid GitHub token format");this.token=t;}
  public String redirect(String path)throws IOException{if(path==null||!path.matches("/repos/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/actions/artifacts/\\d+/zip"))throw new IOException("Unsupported download");
   javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)new java.net.URL("https://api.github.com"+path).openConnection();try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(60000);c.setUseCaches(false);
    c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");c.setRequestProperty("User-Agent","Vision-Android");if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
    int code=c.getResponseCode();if(code==302||code==301||code==307){String l=c.getHeaderField("Location");if(l==null)throw new IOException("GitHub gave no download address");return l;}if(code==410)throw new IOException("This build's files have expired on GitHub");throw new IOException("GitHub download failed (HTTP "+code+")");}finally{c.disconnect();}}
  public Response call(String method,String path,String json)throws IOException{if(path==null||!path.startsWith("/")||path.contains("..")||path.contains("//")||path.contains("@"))throw new IOException("Unsupported GitHub path");
   if(!method.equals("GET")&&!method.equals("POST")&&!method.equals("PATCH"))throw new IOException("Unsupported method");java.net.URL url=new java.net.URL("https://api.github.com"+path);if(!"api.github.com".equals(url.getHost()))throw new IOException("Unsupported host");
   javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)url.openConnection();try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(60000);c.setUseCaches(false);c.setRequestMethod(method);
    c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");c.setRequestProperty("User-Agent","Vision-Android");if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
    if(json!=null){byte[] body=json.getBytes(StandardCharsets.UTF_8);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setFixedLengthStreamingMode(body.length);try(OutputStream o=c.getOutputStream()){o.write(body);}}
    int code=c.getResponseCode();InputStream in=code>=400?c.getErrorStream():c.getInputStream();String text=in==null?"":GithubBuild.read(in,MAX_RESPONSE);return new Response(code,text);}finally{c.disconnect();}}}
 static final int MAX_RESPONSE=16_000_000;
 static final int MAX_FILES=800;static final long MAX_FILE=5_000_000L,MAX_TOTAL=40_000_000L;

 // ---------- what is never synced ----------
 private static final String[] SECRET_NAMES={"local.properties","google-services.json","GoogleService-Info.plist","credentials.json","secrets.properties","keystore.properties"};
 private static final String[] SECRET_EXT={".jks",".keystore",".p12",".pfx",".pem",".key",".gpg"};
 private static final String[] SKIP_DIRS={".git/",".gradle/","build/",".idea/","node_modules/",".cxx/",".externalNativeBuild/","__pycache__/",".venv/"};
 /** Files that may hold credentials: never uploaded, never overwritten from GitHub. */
 static boolean secretLike(String path){String n=path.substring(path.lastIndexOf('/')+1),l=n.toLowerCase(Locale.ROOT);for(String s:SECRET_NAMES)if(n.equals(s))return true;for(String e:SECRET_EXT)if(l.endsWith(e))return true;return l.equals(".env")||l.startsWith(".env.")||l.startsWith("id_rsa")||l.startsWith("id_ed25519")||l.contains("secret")&&!l.endsWith(".md");}
 /** Build output, tool folders and simple .gitignore rules (names, folder/ and *.ext). */
 static boolean ignored(String path,List<String> gitignore){String p="/"+path;for(String d:SKIP_DIRS)if(p.contains("/"+d))return true;
  if(gitignore!=null)for(String raw:gitignore){String g=raw.trim();if(g.isEmpty()||g.startsWith("#")||g.startsWith("!"))continue;boolean dir=g.endsWith("/");String core=g.replaceAll("^/+","").replaceAll("/+$","");if(core.isEmpty())continue;
   if(core.startsWith("*.")&&!core.contains("/")){if(path.endsWith(core.substring(1)))return true;continue;}if(core.contains("*"))continue;
   if(dir?p.contains("/"+core+"/"):(p.endsWith("/"+core)||p.contains("/"+core+"/")))return true;}
  return false;}
 static boolean syncable(String path,List<String> gitignore){return !secretLike(path)&&!ignored(path,gitignore);}

 /** Git's object id for file content ("blob <size>\0" + bytes, SHA-1), so local changes are found without the network. */
 static String blobSha(byte[] data){try{MessageDigest md=MessageDigest.getInstance("SHA-1");md.update(("blob "+data.length+"\0").getBytes(StandardCharsets.US_ASCII));md.update(data);StringBuilder b=new StringBuilder();for(byte x:md.digest())b.append(String.format(Locale.ROOT,"%02x",x));return b.toString();}catch(Exception e){throw new IllegalStateException(e);}}
 static String branch(String b)throws IOException{if(b==null||!b.matches("[A-Za-z0-9._/-]{1,100}")||b.contains("..")||b.startsWith("/")||b.endsWith("/")||b.endsWith(".lock"))throw new IOException("Enter a valid branch name");return b;}

 // ---------- state ----------
 static final class State{String repo="",branch="",commit="",home="";final Map<String,String> files=new TreeMap<>();
  boolean linked(){return !repo.isEmpty()&&!branch.isEmpty();}}
 static State load(File f){State s=new State();if(f==null||!f.isFile())return s;try{Map<String,Object> m=Json.object(new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8));s.repo=Json.str(m,"repo");s.branch=Json.str(m,"branch");s.commit=Json.str(m,"commit");s.home=Json.str(m,"home");Object fs=m.get("files");if(fs instanceof Map)for(Map.Entry<?,?> e:((Map<?,?>)fs).entrySet())if(e.getValue() instanceof String)s.files.put(String.valueOf(e.getKey()),(String)e.getValue());}catch(IOException ignored){}return s;}
 static void save(File f,State s)throws IOException{File tmp=new File(f.getPath()+".tmp");Files.createDirectories(f.getParentFile().toPath());Files.write(tmp.toPath(),Json.write(Json.map("repo",s.repo,"branch",s.branch,"commit",s.commit,"home",s.home,"files",s.files)).getBytes(StandardCharsets.UTF_8));Files.move(tmp.toPath(),f.toPath(),StandardCopyOption.REPLACE_EXISTING);}

 // ---------- local status ----------
 static final class Changes{final List<String> added=new ArrayList<>(),modified=new ArrayList<>(),deleted=new ArrayList<>(),kept=new ArrayList<>(),tooBig=new ArrayList<>();final Map<String,String> sha=new HashMap<>();
  boolean isEmpty(){return added.isEmpty()&&modified.isEmpty()&&deleted.isEmpty();}int count(){return added.size()+modified.size()+deleted.size();}
  String describe(int max){StringBuilder b=new StringBuilder();int n=0;for(String p:added)if(n++<max)b.append("+ ").append(p).append('\n');for(String p:modified)if(n++<max)b.append("~ ").append(p).append('\n');for(String p:deleted)if(n++<max)b.append("− ").append(p).append('\n');if(n>max)b.append("… and ").append(n-max).append(" more\n");return b.toString().trim();}}
 private static List<String> gitignore(Path root){try{Path g=root.resolve(".gitignore");return Files.isRegularFile(g)?Files.readAllLines(g,StandardCharsets.UTF_8):Collections.emptyList();}catch(IOException e){return Collections.emptyList();}}
 /** Local files compared with the last synced state (added, modified, deleted); secret-like files are listed as kept on the phone. */
 static Changes status(Workspace ws,State st)throws IOException{Path root=ws.resolve(".placeholder").getParent();List<String> gi=gitignore(root);Changes c=new Changes();Set<String> seen=new HashSet<>();
  for(String p:ws.list()){p=p.replace('\\','/');if(ignored(p,gi))continue;if(secretLike(p)){c.kept.add(p);continue;}Path f=ws.resolve(p);if(Files.size(f)>MAX_FILE){c.tooBig.add(p);if(st.files.containsKey(p))seen.add(p);continue;}seen.add(p);String sha=blobSha(Files.readAllBytes(f));c.sha.put(p,sha);String base=st.files.get(p);if(base==null)c.added.add(p);else if(!base.equals(sha))c.modified.add(p);}
  for(String p:st.files.keySet())if(!seen.contains(p)&&syncable(p,gi))c.deleted.add(p);Collections.sort(c.added);Collections.sort(c.modified);Collections.sort(c.deleted);return c;}

 // ---------- API helpers ----------
 private final Api api;GithubSync(Api api){this.api=api;}
 /** Links a project to a repository just created with a README (waits briefly: GitHub may not show its branch at once). */
 State linkNew(String repo,String branch,File stateFile)throws IOException{String[] h=null;IOException last=null;for(int i=0;i<6&&h==null;i++){try{h=head(repo,branch);}catch(IOException e){last=e;try{Thread.sleep(1500);}catch(InterruptedException x){Thread.currentThread().interrupt();throw new IOException("Stopped");}}}
  if(h==null)throw last;State st=new State();st.repo=repo;st.branch=branch;st.commit=h[0];Map<String,String> sha=new HashMap<>();remoteTree(repo,h[1],sha);st.files.putAll(sha);save(stateFile,st);return st;}
 /* ---- New repositories from chat ---- */
 private static final java.util.regex.Pattern NEW_REPO=java.util.regex.Pattern.compile("(?i)\\b(create|make|start|set up|setup|open|init(ialise|ialize)?|new)\\b.{0,40}\\b(github|git hub)?\\s*(repo|repository)\\b|\\bnew\\s+(github\\s+)?(repo|repository)\\b"),
  REPO_NAMED=java.util.regex.Pattern.compile("(?i)\\b(?:repo|repository)\\b[^\\n]{0,20}?\\b(?:called|named|name(?:d)?\\s*(?:is|:|=)?)\\s*[\"'“`]?([A-Za-z0-9._-]{1,100})");
 /** "create a GitHub repo called notes-app", "make a new private repository": the app creates it through the GitHub API. */
 static boolean asksToCreateRepo(String text){if(text==null)return false;String t=text.trim();if(t.isEmpty()||t.length()>400)return false;String first=t.split("\n")[0];
  if(!NEW_REPO.matcher(first).find())return false;return first.toLowerCase(Locale.ROOT).matches("(?s).*\\b(github|git hub|repo|repository)\\b.*")&&!first.matches("(?i).*\\b(how (do|to|can)|what is|explain|why)\\b.*");}
 /** The repository name the message gives ("called notes-app"), cleaned, or "". */
 static String repoNameHint(String text){if(text==null)return "";java.util.regex.Matcher m=REPO_NAMED.matcher(text);if(!m.find())return "";String n=m.group(1).replaceAll("[.]+$","");try{return repoName(n);}catch(IOException e){return "";}}
 /** True when the message asks for a public repository; private is the default. */
 static boolean asksPublic(String text){return text!=null&&text.matches("(?is).*\\bpublic\\b.*")&&!text.matches("(?is).*\\b(not public|private)\\b.*");}
 /** A name GitHub accepts: letters, digits, '.', '-', '_', at most 100, not "." or "..". */
 static String repoName(String name)throws IOException{String n=name==null?"":name.trim().replaceAll("\\s+","-");if(!n.matches("[A-Za-z0-9._-]{1,100}")||n.equals(".")||n.equals("..")||n.toLowerCase(Locale.ROOT).endsWith(".git"))throw new IOException("Repository names use letters, digits, '.', '-' or '_' (at most 100), for example notes-app");return n;}
 /** Creates a repository for the token's account (POST /user/repos); returns {full name, web address, default branch}. */
 String[] createRepo(String name,String description,boolean isPrivate,boolean readme)throws IOException{String n=repoName(name);String d=description==null?"":description.trim();if(d.length()>350)d=d.substring(0,350);
  Response r=api.call("POST","/user/repos",Json.write(Json.map("name",n,"description",d,"private",isPrivate,"auto_init",readme)));
  if(r.code==422){String msg="";try{msg=r.body.contains("name already exists")?"you already have a repository named "+n:Json.str(Json.object(r.body),"message");}catch(IOException ignored){}throw new IOException("GitHub could not create it: "+(msg.isEmpty()?"invalid details":msg)+".");}
  if(r.code==403||r.code==404)throw new IOException("GitHub refused ("+r.code+"). The token needs permission to create repositories: a classic token with the repo scope, or a fine-grained token with Administration: read and write for all repositories.");
  Map<String,Object> m=Json.object(ok(r,"/user/repos"));return new String[]{Json.str(m,"full_name"),Json.str(m,"html_url"),Json.str(m,"default_branch")};}
 private Map<String,Object> get(String path)throws IOException{return Json.object(ok(api.call("GET",path,null),path));}
 private Map<String,Object> send(String method,String path,Object body)throws IOException{Response r=api.call(method,path,Json.write(body));return Json.object(ok(r,path));}
 static String ok(Response r,String what)throws IOException{if(r.code>=200&&r.code<300)return r.body;String msg="";try{msg=Json.str(Json.object(r.body),"message");}catch(IOException ignored){}
  switch(r.code){case 401:throw new IOException("GitHub rejected the token (401). Create a new token and enter it again.");case 403:throw new IOException("GitHub refused this ("+(msg.isEmpty()?"403":msg)+"). The token may lack Contents, Pull requests or Actions access, or the rate limit was reached.");
   case 404:throw new IOException("Not found on GitHub: "+what+". Check the repository and branch, and that the token can see this repository.");case 409:throw new IOException("GitHub reports a conflict"+(msg.isEmpty()?"":": "+msg)+".");case 422:throw new IOException("GitHub could not apply this"+(msg.isEmpty()?"":": "+msg)+".");
   default:throw new IOException("GitHub error "+r.code+(msg.isEmpty()?"":": "+msg));}}
 private static String repoPath(String repo)throws IOException{return "/repos/"+GithubBuild.repo(repo);}
 private static String enc(String s){StringBuilder b=new StringBuilder();for(byte x:s.getBytes(StandardCharsets.UTF_8)){int c=x&0xff;if((c>='a'&&c<='z')||(c>='A'&&c<='Z')||(c>='0'&&c<='9')||"-._~/".indexOf(c)>=0)b.append((char)c);else b.append(String.format(Locale.ROOT,"%%%02X",c));}return b.toString();}

 /** Reads a repository address as people paste it: owner/repo, github.com/owner/repo, https://github.com/owner/repo(.git),
  * …/tree/branch, or git@github.com:owner/repo.git. Returns {owner/repo, branch or ""}. Only github.com is accepted. */
 static String[] address(String value)throws IOException{if(value==null)throw new IOException("Enter a GitHub address");String t=value.trim().replaceAll("[?#].*$","");
  t=t.replaceFirst("^git@github\\.com:","").replaceFirst("^(?i)(?:https?://)?(?:www\\.)?github\\.com/","");if(t.contains("://")||t.contains("@")||t.contains(":"))throw new IOException("Only github.com repositories are supported");
  String[] p=t.replaceAll("/+$","").split("/");if(p.length<2)throw new IOException("Enter a GitHub address like https://github.com/owner/repo");String repo=GithubBuild.repo(p[0]+"/"+p[1].replaceFirst("(?i)\\.git$",""));
  String br="";if(p.length>=4&&p[2].equals("tree"))br=branch(String.join("/",Arrays.copyOfRange(p,3,p.length)));else if(p.length>2&&!(p.length==3&&p[2].isEmpty()))throw new IOException("Paste the repository address (github.com/owner/repo), not a file or page inside it");
  return new String[]{repo,br};}
 static final class RepoInfo{String repo="",defaultBranch="",description="";boolean isPrivate,canPush,archived;long sizeKb;}
 /** Name, default branch and what the token may do there. */
 @SuppressWarnings("unchecked") RepoInfo info(String repo)throws IOException{Map<String,Object> m=get(repoPath(repo));RepoInfo i=new RepoInfo();i.repo=Json.str(m,"full_name");if(i.repo.isEmpty())i.repo=repo;i.defaultBranch=Json.str(m,"default_branch");i.description=Json.str(m,"description");i.isPrivate=Json.bool(m,"private");i.archived=Json.bool(m,"archived");i.sizeKb=Json.num(m,"size");
  Object perm=m.get("permissions");i.canPush=perm instanceof Map&&Json.bool(perm,"push");if(i.defaultBranch.isEmpty())throw new IOException("This repository is empty; add a first commit on GitHub, then connect it");return i;}
 /** Moves this project to another branch (or updates it) of the same repository: files that still match the last sync are replaced, of the same repository: files that still match the last sync are replaced,
  * files changed on this phone since then are kept (listed as conflicts when the branch also changed them). */
 PullPlan switchTo(String branch,Workspace ws,File stateFile,java.util.function.IntConsumer progress)throws IOException{State st=load(stateFile);if(!st.linked())throw new IOException("Not linked to a repository");State as=new State();as.repo=st.repo;as.branch=branch(branch);as.commit=st.commit;as.home=st.home;as.files.putAll(st.files);
  PullPlan p=planPull(st.repo,branch,ws,as);applyPull(p,ws,as,stateFile,progress);return p;}
 /** Account name for the token (checks it works). */
 String user()throws IOException{return Json.str(get("/user"),"login");}
 /** Head commit and its tree for a branch. */
 String[] head(String repo,String branch)throws IOException{Map<String,Object> b=get(repoPath(repo)+"/branches/"+enc(branch(branch)));Map<String,Object> c=Json.obj(b,"commit");return new String[]{Json.str(c,"sha"),Json.str(Json.obj(Json.obj(c,"commit"),"tree"),"sha")};}
 /** Remote files (path → blob id, path → size) of a tree. */
 Map<String,long[]> remoteTree(String repo,String treeSha,Map<String,String> shaOut)throws IOException{Map<String,Object> t=get(repoPath(repo)+"/git/trees/"+enc(treeSha)+"?recursive=1");if(Json.bool(t,"truncated"))throw new IOException("This repository is too large to sync on a phone (GitHub returned a partial file list).");
  Map<String,long[]> out=new TreeMap<>();for(Object o:Json.arr(t,"tree")){if(!"blob".equals(Json.str(o,"type")))continue;String p=Json.str(o,"path"),mode=Json.str(o,"mode");if(mode.equals("120000"))continue;out.put(p,new long[]{Json.num(o,"size")});shaOut.put(p,Json.str(o,"sha"));}return out;}

 // ---------- pull ----------
 static final class PullPlan{String repo,branch,commit;final List<String> download=new ArrayList<>(),delete=new ArrayList<>(),conflicts=new ArrayList<>(),skipped=new ArrayList<>(),same=new ArrayList<>();final Map<String,String> remote=new TreeMap<>();
  String describe(){return download.size()+" to download, "+delete.size()+" to delete, "+same.size()+" already the same"+(conflicts.isEmpty()?"":", "+conflicts.size()+" changed on both sides")+(skipped.isEmpty()?"":", "+skipped.size()+" skipped");}}
 /** Works out what a pull would change, without changing anything. Files changed both here and on GitHub are conflicts. */
 PullPlan planPull(String repo,String branch,Workspace ws,State st)throws IOException{PullPlan p=new PullPlan();p.repo=GithubBuild.repo(repo);p.branch=branch(branch);String[] h=head(repo,branch);p.commit=h[0];Map<String,long[]> sizes=remoteTree(repo,h[1],p.remote);
  boolean sameLink=repo.equals(st.repo)&&branch.equals(st.branch);State base=sameLink?st:new State();Changes local=status(ws,base);Set<String> localChanged=new HashSet<>();localChanged.addAll(local.added);localChanged.addAll(local.modified);localChanged.addAll(local.deleted);
  long total=0;Path root=ws.resolve(".placeholder").getParent();
  for(Map.Entry<String,long[]> e:sizes.entrySet()){String path=e.getKey(),sha=p.remote.get(path);if(secretLike(path)||ignored(path,null)){p.skipped.add(path+" (kept private or build output)");continue;}if(e.getValue()[0]>MAX_FILE){p.skipped.add(path+" (over 5 MB)");continue;}
   Path f;try{f=ws.resolve(path);}catch(IOException ex){p.skipped.add(path+" (unsafe path)");continue;}
   String mine=Files.isRegularFile(f,LinkOption.NOFOLLOW_LINKS)?blobSha(Files.readAllBytes(f)):null;if(sha.equals(mine)){p.same.add(path);continue;}
   boolean remoteChanged=!sha.equals(base.files.get(path));if(!remoteChanged&&mine!=null)continue;
   if(mine!=null&&localChanged.contains(path)){p.conflicts.add(path);continue;}
   if(p.download.size()>=MAX_FILES)throw new IOException("More than "+MAX_FILES+" files to download; too large for a phone project.");total+=e.getValue()[0];if(total>MAX_TOTAL)throw new IOException("More than 40 MB to download; too large for a phone project.");p.download.add(path);}
  if(sameLink)for(String path:st.files.keySet())if(!p.remote.containsKey(path)&&syncable(path,null)){Path f=ws.resolve(path);if(Files.isRegularFile(f)&&st.files.get(path).equals(blobSha(Files.readAllBytes(f))))p.delete.add(path);}
  return p;}
 /** Downloads and writes the planned files (temp file then rename), deletes files removed on GitHub, and records the new base. Conflicts are left untouched. */
 void applyPull(PullPlan p,Workspace ws,State st,File stateFile,java.util.function.IntConsumer progress)throws IOException{boolean sameLink=p.repo.equals(st.repo)&&p.branch.equals(st.branch);if(!sameLink){st.files.clear();}
  int n=0;for(String path:p.download){Map<String,Object> b=get(repoPath(p.repo)+"/git/blobs/"+enc(p.remote.get(path)));if(!"base64".equals(Json.str(b,"encoding")))throw new IOException("Unexpected encoding for "+path);byte[] data=Base64.getMimeDecoder().decode(Json.str(b,"content"));if(!blobSha(data).equals(p.remote.get(path)))throw new IOException("Download check failed for "+path);
   Path f=ws.resolve(path);Files.createDirectories(f.getParent());Path tmp=Files.createTempFile(f.getParent(),"gh-",".tmp");try{Files.write(tmp,data);Files.move(tmp,f,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}st.files.put(path,p.remote.get(path));if(progress!=null)progress.accept(++n);}
  for(String path:p.same)st.files.put(path,p.remote.get(path));
  for(String path:p.delete){Files.deleteIfExists(ws.resolve(path));st.files.remove(path);}
  for(String path:new ArrayList<>(st.files.keySet()))if(!p.remote.containsKey(path)&&!p.conflicts.contains(path))st.files.remove(path);
  st.repo=p.repo;st.branch=p.branch;st.commit=p.commit;if(st.home.isEmpty())st.home=p.branch;save(stateFile,st);}

 // ---------- push ----------
 /** Commits local changes to the branch on GitHub. Refuses when GitHub has newer changes to the same files (pull first). Returns the new commit id. */
 String push(Workspace ws,State st,File stateFile,String message,java.util.function.IntConsumer progress)throws IOException{if(!st.linked())throw new IOException("Link this project to a GitHub repository first (Pull)");if(message==null||message.trim().isEmpty())throw new IOException("Write a short commit message");
  Changes c=status(ws,st);if(c.isEmpty())throw new IOException("Nothing to push: no changes since the last sync");String[] h=head(st.repo,st.branch);
  if(!h[0].equals(st.commit)){Map<String,String> remote=new HashMap<>();remoteTree(st.repo,h[1],remote);List<String> clash=new ArrayList<>();List<String> mine=new ArrayList<>(c.added);mine.addAll(c.modified);mine.addAll(c.deleted);
   for(String p:mine){String r=remote.get(p),b=st.files.get(p);if(!Objects.equals(r,b)&&!Objects.equals(r,c.sha.get(p)))clash.add(p);}if(!clash.isEmpty())throw new IOException("These files also changed on GitHub since your last pull: "+String.join(", ",clash.subList(0,Math.min(5,clash.size())))+(clash.size()>5?" …":"")+". Pull first, then push.");}
  List<Object> tree=new ArrayList<>();int n=0;List<String> up=new ArrayList<>(c.added);up.addAll(c.modified);
  for(String p:up){byte[] data=Files.readAllBytes(ws.resolve(p));Map<String,Object> b=send("POST",repoPath(st.repo)+"/git/blobs",Json.map("content",Base64.getEncoder().encodeToString(data),"encoding","base64"));String sha=Json.str(b,"sha");if(!sha.equals(c.sha.get(p)))throw new IOException("GitHub stored "+p+" differently; nothing was committed");tree.add(Json.map("path",p,"mode",Files.isExecutable(ws.resolve(p))&&p.endsWith(".sh")?"100755":"100644","type","blob","sha",sha));if(progress!=null)progress.accept(++n);}
  for(String p:c.deleted)tree.add(Json.map("path",p,"mode","100644","type","blob","sha",null));
  String newTree=Json.str(send("POST",repoPath(st.repo)+"/git/trees",Json.map("base_tree",h[1],"tree",tree)),"sha");
  String commit=Json.str(send("POST",repoPath(st.repo)+"/git/commits",Json.map("message",message.trim(),"tree",newTree,"parents",Collections.singletonList(h[0]))),"sha");
  send("PATCH",repoPath(st.repo)+"/git/refs/heads/"+enc(st.branch),Json.map("sha",commit,"force",false));
  for(String p:up)st.files.put(p,c.sha.get(p));for(String p:c.deleted)st.files.remove(p);st.commit=commit;/* files changed only on GitHub keep their old base id, so the next pull fetches them */
  save(stateFile,st);return commit;}

 // ---------- branches, pull requests, Actions ----------
 void createBranch(String repo,String from,String name)throws IOException{String sha=head(repo,from)[0];send("POST",repoPath(repo)+"/git/refs",Json.map("ref","refs/heads/"+branch(name),"sha",sha));}
 /** Opens a pull request and returns its web address. */
 String pullRequest(String repo,String head,String base,String title,String body)throws IOException{if(title==null||title.trim().isEmpty())throw new IOException("Write a title");return Json.str(send("POST",repoPath(repo)+"/pulls",Json.map("title",title.trim(),"head",branch(head),"base",branch(base),"body",body==null?"":body)),"html_url");}
 static final class Workflow{final long id;final String name,path,state;Workflow(long id,String name,String path,String state){this.id=id;this.name=name;this.path=path;this.state=state;}}
 List<Workflow> workflows(String repo)throws IOException{List<Workflow> l=new ArrayList<>();for(Object o:Json.arr(get(repoPath(repo)+"/actions/workflows?per_page=50"),"workflows"))l.add(new Workflow(Json.num(o,"id"),Json.str(o,"name"),Json.str(o,"path"),Json.str(o,"state")));return l;}
 /** Starts a workflow that has a workflow_dispatch trigger on the given branch (GitHub answers 204 with no body). */
 void runWorkflow(String repo,long id,String ref)throws IOException{Response r=api.call("POST",repoPath(repo)+"/actions/workflows/"+id+"/dispatches",Json.write(Json.map("ref",branch(ref))));ok(r,"workflow "+id);}

 /** One Actions run for a commit. status: queued, in_progress, completed; conclusion: success, failure, cancelled… */
 static final class CiRun{final long id;final String name,status,conclusion,url;CiRun(long id,String name,String status,String conclusion,String url){this.id=id;this.name=name;this.status=status;this.conclusion=conclusion;this.url=url;}
  boolean done(){return "completed".equals(status);}boolean passed(){return "success".equals(conclusion)||"skipped".equals(conclusion)||"neutral".equals(conclusion);}}
 /** Actions runs started for a commit (newest first); empty when none has started yet. */
 List<CiRun> ciRuns(String repo,String sha)throws IOException{if(sha==null||!sha.matches("[0-9a-f]{7,64}"))throw new IOException("Invalid commit id");List<CiRun> l=new ArrayList<>();for(Object o:Json.arr(get(repoPath(repo)+"/actions/runs?head_sha="+sha+"&per_page=10"),"workflow_runs"))l.add(new CiRun(Json.num(o,"id"),Json.str(o,"name"),Json.str(o,"status"),Json.str(o,"conclusion"),Json.str(o,"html_url")));return l;}
 /** Failed jobs of a run: {job id, job name, failed step names}. */
 List<String[]> failedJobs(String repo,long run)throws IOException{List<String[]> l=new ArrayList<>();for(Object o:Json.arr(get(repoPath(repo)+"/actions/runs/"+run+"/jobs?per_page=30"),"jobs")){if(!"failure".equals(Json.str(o,"conclusion")))continue;List<String> steps=new ArrayList<>();Object st=o instanceof Map?((Map<?,?>)o).get("steps"):null;if(st instanceof List)for(Object x:(List<?>)st)if("failure".equals(Json.str(x,"conclusion")))steps.add(Json.str(x,"name"));l.add(new String[]{String.valueOf(Json.num(o,"id")),Json.str(o,"name"),String.join(", ",steps)});}return l;}
 /** True when the branch exists on GitHub. */
 boolean branchExists(String repo,String branch)throws IOException{Response r=api.call("GET",repoPath(repo)+"/branches/"+enc(branch(branch)),null);if(r.code==404)return false;ok(r,"branch "+branch);return true;}

 /** A GitHub Actions workflow that builds an Android Gradle project and keeps the debug APK as a downloadable artifact. */
 static final String ANDROID_WORKFLOW_PATH=".github/workflows/vision-android-build.yml";
 static final String ANDROID_WORKFLOW="name: Android build (Vision)\n\non:\n  workflow_dispatch:\n  push:\n    branches: [ main, master ]\n  pull_request:\n\npermissions:\n  contents: read\n\njobs:\n  build:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: actions/checkout@v4\n      - uses: actions/setup-java@v4\n        with:\n          distribution: temurin\n          java-version: '17'\n      - uses: gradle/actions/setup-gradle@v4\n      - name: Build debug APK\n        run: |\n          if [ -f ./gradlew ]; then chmod +x ./gradlew && ./gradlew assembleDebug; else gradle assembleDebug; fi\n      - uses: actions/upload-artifact@v4\n        with:\n          name: debug-apk\n          path: '**/build/outputs/apk/debug/*.apk'\n          if-no-files-found: warn\n";

 // ---------- build artifacts (the APK GitHub Actions built) ----------
 static final class Artifact{final long id,size;final String name;final boolean expired;Artifact(long id,String name,long size,boolean expired){this.id=id;this.name=name;this.size=size;this.expired=expired;}}
 List<Artifact> artifacts(String repo,long run)throws IOException{List<Artifact> l=new ArrayList<>();for(Object o:Json.arr(get(repoPath(repo)+"/actions/runs/"+run+"/artifacts?per_page=30"),"artifacts"))l.add(new Artifact(Json.num(o,"id"),Json.str(o,"name"),Json.num(o,"size_in_bytes"),Json.bool(o,"expired")));return l;}
 /** Only GitHub's own artifact storage may serve a download (https, no address literals, no credentials in the URL). */
 static boolean storageHost(String url){try{java.net.URI u=new java.net.URI(url);String h=u.getHost();if(!"https".equals(u.getScheme())||h==null||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))return false;h=h.toLowerCase(Locale.ROOT);
  return h.endsWith(".actions.githubusercontent.com")||h.endsWith(".blob.core.windows.net")||h.equals("objects.githubusercontent.com");}catch(Exception e){return false;}}
 static final long MAX_APK=500_000_000L;
 /** Downloads an artifact and saves the APK inside it to {@code dir}; returns the APK file. */
 File downloadApk(String repo,long artifact,File dir,Storage storage)throws IOException{String loc=api.redirect(repoPath(repo)+"/actions/artifacts/"+artifact+"/zip");if(!storageHost(loc))throw new IOException("Refused download address (not GitHub storage)");try(InputStream in=storage.open(loc)){return apkFromZip(in,dir);}}
 /** The first APK in an artifact zip (test APKs skipped), size-limited, saved under a safe name. */
 static File apkFromZip(InputStream zip,File dir)throws IOException{dir.mkdirs();try(java.util.zip.ZipInputStream z=new java.util.zip.ZipInputStream(zip)){java.util.zip.ZipEntry e;while((e=z.getNextEntry())!=null){String n=e.getName();if(e.isDirectory()||!n.toLowerCase(Locale.ROOT).endsWith(".apk")||n.contains("androidTest"))continue;
   String safe="ci-"+n.substring(n.lastIndexOf('/')+1).replaceAll("[^A-Za-z0-9._-]","_");File out=new File(dir,safe),tmp=new File(dir,safe+".part");long total=0;
   try(OutputStream o=new FileOutputStream(tmp)){byte[] b=new byte[65536];int k;while((k=z.read(b))>0){total+=k;if(total>MAX_APK)throw new IOException("The APK is too large");o.write(b,0,k);}}catch(IOException x){tmp.delete();throw x;}
   if(out.exists())out.delete();if(!tmp.renameTo(out))throw new IOException("Could not save the APK");return out;}}
  throw new IOException("The build has no APK file");}
 /** Plain https download from GitHub storage: no token, redirects not followed, re-checked host. */
 static final Storage HTTPS_STORAGE=url->{if(!storageHost(url))throw new IOException("Refused download address");javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)new java.net.URL(url).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(120000);c.setRequestProperty("User-Agent","Vision-Android");
  int code=c.getResponseCode();if(code!=200){c.disconnect();throw new IOException("Download failed (HTTP "+code+")");}return c.getInputStream();};
}
