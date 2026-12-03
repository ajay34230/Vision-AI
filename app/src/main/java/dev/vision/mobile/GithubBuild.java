package dev.vision.mobile;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;

/** Read-only GitHub Actions integration. Never executes or uploads code. */
public final class GithubBuild {
 private GithubBuild(){}
 public static final int MAX_JSON=2_000_000, MAX_LOG=2_000_000;
 public static String repo(String value)throws IOException{
  if(value==null||!value.matches("[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})/[A-Za-z0-9_.-]{1,100}"))throw new IOException("Enter GitHub owner/repository");
  String name=value.substring(value.indexOf('/')+1);if(name.equals(".")||name.equals(".."))throw new IOException("Invalid repository");return value;
 }
 public static String id(String value)throws IOException{if(value==null||!value.matches("[1-9][0-9]{0,18}"))throw new IOException("Enter a positive numeric GitHub ID");try{Long.parseLong(value);}catch(NumberFormatException e){throw new IOException("ID too large");}return value;}
 public static String metadata(String r)throws IOException{return "/repos/"+repo(r);}
 public static String runs(String r)throws IOException{return metadata(r)+"/actions/runs?per_page=20";}
 public static String jobs(String r,String run)throws IOException{return metadata(r)+"/actions/runs/"+id(run)+"/jobs?per_page=30";}
 public static String artifacts(String r,String run)throws IOException{return metadata(r)+"/actions/runs/"+id(run)+"/artifacts?per_page=30";}
 public static String logs(String r,String job)throws IOException{return metadata(r)+"/actions/jobs/"+id(job)+"/logs";}
 public static String browserRepo(String r)throws IOException{return "https://github.com/"+repo(r);}
 public static String browserActions(String r)throws IOException{return browserRepo(r)+"/actions";}
 public static String browserRun(String r,String run)throws IOException{return browserActions(r)+"/runs/"+id(run);}
 public static String browserArtifact(String r,String run,String artifact)throws IOException{return browserRun(r,run)+"/artifacts/"+id(artifact);}
 static URL api(String path)throws IOException{if(path==null||!path.matches("/repos/[A-Za-z0-9-]+/[A-Za-z0-9_.-]+(?:/actions/(?:runs(?:\\?per_page=20|/[1-9][0-9]{0,18}/(?:jobs|artifacts)\\?per_page=30)|jobs/[1-9][0-9]{0,18}/logs))?"))throw new IOException("Unsupported GitHub API path");repo(path.split("/")[2]+"/"+path.split("/")[3]);return new URL("https://api.github.com"+path);}
 static URL downloadLocation(String value)throws IOException{try{URI u=new URI(value);String h=u.getHost();if(h==null||!"https".equals(u.getScheme())||u.getRawUserInfo()!=null||u.getPort()!=-1||u.getFragment()!=null)throw new IOException("Unsafe download redirect");h=h.toLowerCase(Locale.ROOT);if(!h.endsWith(".blob.core.windows.net")&&!h.endsWith(".githubusercontent.com"))throw new IOException("Unrecognized GitHub download host; use browser");return u.toURL();}catch(URISyntaxException|NullPointerException e){throw new IOException("Invalid download redirect");}}
 static String read(InputStream in,int max)throws IOException{try(InputStream source=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=source.read(b))!=-1){if(out.size()+n>max)throw new IOException("Response exceeds size limit; use GitHub browser");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}}
 static HttpsURLConnection connection(URL url,String token)throws IOException{
  HttpsURLConnection c=(HttpsURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setRequestMethod("GET");c.setUseCaches(false);
  if(token!=null){if(!token.isEmpty()&&!token.matches("[A-Za-z0-9_]{1,512}"))throw new IOException("Invalid GitHub token format");c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);}
  return c;
 }
 public static String get(String path,String token)throws IOException{URL url=api(path);if(path.endsWith("/logs"))throw new IOException("Use job log request");HttpsURLConnection c=connection(url,token==null?"":token);try{int code=c.getResponseCode();if(code!=200)throw new IOException("GitHub API HTTP "+code+"; check access, rate limit and repository");return read(c.getInputStream(),MAX_JSON);}finally{c.disconnect();}}
 public static String jobLog(String r,String job,String token)throws IOException{HttpsURLConnection c=connection(api(logs(r,job)),token==null?"":token);URL next;try{int code=c.getResponseCode();if(code==200)return read(c.getInputStream(),MAX_LOG);if(code!=302&&code!=303&&code!=307)throw new IOException("GitHub log HTTP "+code);next=downloadLocation(c.getHeaderField("Location"));}finally{c.disconnect();}HttpsURLConnection download=connection(next,null);try{if(download.getResponseCode()!=200)throw new IOException("Log download failed; use GitHub browser");return read(download.getInputStream(),MAX_LOG);}catch(IOException e){throw new IOException("Log download failed or exceeded size limit; use GitHub browser");}finally{download.disconnect();}}
}
