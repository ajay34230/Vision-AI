package dev.vision.mobile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Skill add-ons from public GitHub repositories laid out as skill folders (each with a SKILL.md whose front matter has a
 * name and description, as in the open Agent Skills format). The catalog is read at one commit, so every file of a
 * refresh comes from the same pinned revision. Skills are reference text for the model only: nothing in them is run,
 * scripts and other files are never downloaded, and each SKILL.md is size-limited. Android-free for JVM tests.
 */
final class SkillHub {
 private SkillHub(){}
 /** Suggested source; any public repository with SKILL.md folders can be added. Licences differ per repository and skill. */
 static final List<String> DEFAULT_SOURCES=List.of("anthropics/skills");
 static final int MAX_SKILLS=120,MAX_SKILL_BYTES=96*1024,MAX_TEXT=12000;
 static final long CATALOG_TTL=7L*24*3600*1000;

 /** One HTTPS GET, at most {@code max} bytes; implementations allow only api.github.com and raw.githubusercontent.com. */
 interface Http{byte[] get(String url,int max)throws IOException;}

 static final class Skill{final String repo,path,commit,name,description,license;
  Skill(String repo,String path,String commit,String name,String description,String license){this.repo=repo;this.path=path;this.commit=commit;this.name=name;this.description=description;this.license=license;}
  /** Storage key: repo and skill folder, safe as a file name. */
  String key(){return (repo+"/"+folder()).replaceAll("[^A-Za-z0-9._-]","_");}
  String folder(){int i=path.lastIndexOf('/');String d=i<0?"":path.substring(0,i);int j=d.lastIndexOf('/');return j<0?(d.isEmpty()?name:d):d.substring(j+1);}
  String rawUrl(){return "https://raw.githubusercontent.com/"+repo+"/"+commit+"/"+encPath(path);}
  String webUrl(){return "https://github.com/"+repo+"/tree/"+commit+"/"+encPath(path.contains("/")?path.substring(0,path.lastIndexOf('/')):"");}}

 /** "owner/name" from a repository address or slug. */
 static String repo(String value)throws IOException{String v=value==null?"":value.trim().replaceFirst("^https?://(www\\.)?github\\.com/","").replaceFirst("\\.git$","").replaceAll("/+$","");
  String[] p=v.split("/");if(p.length<2||!p[0].matches("[A-Za-z0-9-]{1,39}")||!p[1].matches("[A-Za-z0-9._-]{1,100}")||p[1].equals(".")||p[1].equals(".."))throw new IOException("Enter a GitHub repository as owner/name");return p[0]+"/"+p[1];}

 /** Paths of SKILL.md files in a git tree response (folders named .something are skipped). */
 static List<String> skillPaths(String treeJson)throws IOException{List<String> out=new ArrayList<>();for(Object o:Json.arr(Json.object(treeJson),"tree")){String path=Json.str(o,"path");if(!"blob".equals(Json.str(o,"type")))continue;
   if(!path.matches("(?i)(.*/)?skill\\.md")||path.matches("(^|.*/)\\..*")||!path.contains("/"))continue;if(Json.num(o,"size")>MAX_SKILL_BYTES)continue;out.add(path);if(out.size()>=MAX_SKILLS)break;}return out;}

 /** {name, description} from SKILL.md front matter ("---" block), falling back to the first heading and paragraph. */
 static String[] frontMatter(String md){String name="",desc="";String t=md==null?"":md.replace("\r","");
  if(t.startsWith("---\n")){int end=t.indexOf("\n---",4);if(end>0){String fm=t.substring(4,end);String key=null;StringBuilder val=null;
    for(String line:fm.split("\n")){java.util.regex.Matcher m=java.util.regex.Pattern.compile("^([A-Za-z_-]+):\\s*(.*)$").matcher(line);
     if(m.matches()){if(key!=null){if(key.equals("name"))name=unquote(val.toString());if(key.equals("description"))desc=unquote(val.toString());}key=m.group(1).toLowerCase(Locale.ROOT);val=new StringBuilder(m.group(2).replaceAll("^[>|]-?\\s*$",""));}
     else if(key!=null&&line.startsWith(" "))val.append(val.length()==0?"":" ").append(line.trim());}
    if(key!=null){if(key.equals("name"))name=unquote(val.toString());if(key.equals("description"))desc=unquote(val.toString());}}}
  if(name.isEmpty()){java.util.regex.Matcher h=java.util.regex.Pattern.compile("(?m)^#\\s+(.+)$").matcher(t);if(h.find())name=h.group(1).trim();}
  if(desc.isEmpty()){for(String para:body(t).split("\n\\s*\n")){String p=para.trim();if(!p.isEmpty()&&!p.startsWith("#")){desc=p.replaceAll("\\s+"," ");break;}}}
  if(name.length()>80)name=name.substring(0,80);if(desc.length()>400)desc=desc.substring(0,400);return new String[]{name,desc};}
 private static String unquote(String s){String v=s.trim();if(v.length()>1&&(v.startsWith("\"")&&v.endsWith("\"")||v.startsWith("'")&&v.endsWith("'")))v=v.substring(1,v.length()-1);return v.trim();}
 /** SKILL.md without its front matter. */
 static String body(String md){String t=md==null?"":md.replace("\r","");if(t.startsWith("---\n")){int end=t.indexOf("\n---",4);if(end>0){int nl=t.indexOf('\n',end+4);return nl<0?"":t.substring(nl+1);}}return t;}
 /** What the model gets from a skill: its title, description and instructions, capped; code blocks are kept as text. */
 static String text(Skill s,String md){String b=body(md).trim();if(b.length()>MAX_TEXT)b=b.substring(0,MAX_TEXT)+"\n… (skill continues; the rest was left out)";return "# "+s.name+"\n"+s.description+"\n\n"+b;}

 /** Reads the catalog of one repository at its default branch's current commit. */
 static List<Skill> catalog(Http h,String repoValue)throws IOException{String r=repo(repoValue);Map<String,Object> info=Json.object(utf8(h.get("https://api.github.com/repos/"+r,1<<20)));
  String branch=Json.str(info,"default_branch");if(branch.isEmpty())branch="main";String license="";try{license=Json.str(Json.obj(info,"license"),"spdx_id");}catch(IOException ignored){}
  Map<String,Object> br=Json.object(utf8(h.get("https://api.github.com/repos/"+r+"/branches/"+encPath(branch),1<<20)));String commit=Json.str(Json.obj(br,"commit"),"sha");if(!commit.matches("[0-9a-f]{40}"))throw new IOException("GitHub gave no commit for "+r);
  List<String> paths=skillPaths(utf8(h.get("https://api.github.com/repos/"+r+"/git/trees/"+commit+"?recursive=1",8<<20)));List<Skill> out=new ArrayList<>();
  for(String p:paths){String md;try{md=utf8(h.get("https://raw.githubusercontent.com/"+r+"/"+commit+"/"+encPath(p),MAX_SKILL_BYTES));}catch(IOException e){continue;}String[] fm=frontMatter(md);
   Skill s=new Skill(r,p,commit,fm[0].isEmpty()?folderOf(p):fm[0],fm[1],license);out.add(s);}
  if(out.isEmpty())throw new IOException("No SKILL.md folders found in "+r);return out;}
 private static String folderOf(String p){String d=p.contains("/")?p.substring(0,p.lastIndexOf('/')):p;return d.substring(d.lastIndexOf('/')+1);}

 /** Skills in the catalog that fit the message, best first: words of the message found in a skill's name and description. */
 static List<Skill> match(List<Skill> catalog,String message,int max){List<String> kw=WebResearch.keywords(message);if(kw.isEmpty())return Collections.emptyList();Map<Skill,Integer> score=new HashMap<>();
  for(Skill s:catalog){String name=(s.name+" "+s.folder()).toLowerCase(Locale.ROOT).replace('-',' ').replace('_',' '),desc=s.description.toLowerCase(Locale.ROOT);int sc=0;
   for(String k:kw){if(k.length()<3)continue;String stem=k.length()>4&&k.endsWith("s")?k.substring(0,k.length()-1):k;if(java.util.regex.Pattern.compile("\\b"+java.util.regex.Pattern.quote(stem)).matcher(name).find())sc+=3;else if(java.util.regex.Pattern.compile("\\b"+java.util.regex.Pattern.quote(stem)).matcher(desc).find())sc+=1;}
   if(sc>=3)score.put(s,sc);}
  List<Skill> out=new ArrayList<>(score.keySet());out.sort((a,b)->score.get(b)-score.get(a));return out.size()>max?out.subList(0,max):out;}

 static String toJson(List<Skill> list){List<Object> l=new ArrayList<>();for(Skill s:list)l.add(Json.map("repo",s.repo,"path",s.path,"commit",s.commit,"name",s.name,"description",s.description,"license",s.license));return Json.write(Json.map("skills",l));}
 static List<Skill> fromJson(String json)throws IOException{List<Skill> out=new ArrayList<>();for(Object o:Json.arr(Json.object(json),"skills")){String c=Json.str(o,"commit"),p=Json.str(o,"path");if(!c.matches("[0-9a-f]{40}")||p.contains(".."))continue;out.add(new Skill(repo(Json.str(o,"repo")),p,c,Json.str(o,"name"),Json.str(o,"description"),Json.str(o,"license")));}return out;}

 static String encPath(String p){StringBuilder b=new StringBuilder();for(byte x:p.getBytes(StandardCharsets.UTF_8)){int c=x&0xff;if(c>='a'&&c<='z'||c>='A'&&c<='Z'||c>='0'&&c<='9'||"-._~/".indexOf(c)>=0)b.append((char)c);else b.append('%').append(String.format(Locale.ROOT,"%02X",c));}return b.toString();}
 private static String utf8(byte[] b){return new String(b,StandardCharsets.UTF_8);}

 /** The real client: HTTPS GET to the two GitHub hosts only, no redirects, bounded, no token. */
 static final Http HTTPS=(url,max)->{java.net.URL u=new java.net.URL(url);String host=u.getHost();if(!"https".equals(u.getProtocol())||!(host.equals("api.github.com")||host.equals("raw.githubusercontent.com"))||u.getUserInfo()!=null)throw new IOException("Refused address");
  javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)u.openConnection();try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setRequestProperty("User-Agent","Vision-Android");if(host.equals("api.github.com"))c.setRequestProperty("Accept","application/vnd.github+json");
   int code=c.getResponseCode();if(code==403||code==429)throw new IOException("GitHub rate limit reached; try again in an hour");if(code!=200)throw new IOException("GitHub answered "+code+" for "+u.getPath());
   try(java.io.InputStream in=c.getInputStream()){java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();byte[] buf=new byte[16384];int n;while((n=in.read(buf))>0){if(o.size()+n>max)throw new IOException("Response too large: "+u.getPath());o.write(buf,0,n);}return o.toByteArray();}}
  finally{c.disconnect();}};
}
