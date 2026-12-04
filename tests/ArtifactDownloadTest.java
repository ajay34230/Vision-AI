package dev.vision.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Host tests for downloading the APK a GitHub Actions build produced: artifact list, storage host check, zip extraction. */
public final class ArtifactDownloadTest {
 static int checks;
 static void ok(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
 static byte[] zip(String... nameThenContent)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(b)){for(int i=0;i<nameThenContent.length;i+=2){z.putNextEntry(new ZipEntry(nameThenContent[i]));z.write(nameThenContent[i+1].getBytes());z.closeEntry();}}return b.toByteArray();}
 public static void main(String[] a)throws Exception{
  String[] location={"https://pipelinesghubeus2.actions.githubusercontent.com/abc/artifact.zip?sig=1"};List<String> paths=new ArrayList<>();
  GithubSync.Api api=new GithubSync.Api(){public GithubSync.Response call(String m,String p,String j){paths.add(p);return new GithubSync.Response(200,"{\"total_count\":2,\"artifacts\":[{\"id\":11,\"name\":\"debug-apk\",\"size_in_bytes\":5000,\"expired\":false},{\"id\":12,\"name\":\"old\",\"size_in_bytes\":10,\"expired\":true}]}");}
   public String redirect(String p){paths.add("REDIRECT "+p);return location[0];}};
  GithubSync s=new GithubSync(api);List<GithubSync.Artifact> l=s.artifacts("me/app",77);
  ok(l.size()==2&&l.get(0).id==11&&l.get(0).name.equals("debug-apk")&&l.get(0).size==5000&&!l.get(0).expired&&l.get(1).expired,"artifact list");ok(paths.get(0).equals("/repos/me/app/actions/runs/77/artifacts?per_page=30"),"artifact path "+paths.get(0));
  ok(GithubSync.storageHost("https://pipelinesghubeus2.actions.githubusercontent.com/x")&&GithubSync.storageHost("https://productionresultssa1.blob.core.windows.net/a")&&GithubSync.storageHost("https://objects.githubusercontent.com/x"),"GitHub storage hosts allowed");
  ok(!GithubSync.storageHost("http://x.blob.core.windows.net/a")&&!GithubSync.storageHost("https://evil.com/x.blob.core.windows.net")&&!GithubSync.storageHost("https://blob.core.windows.net.evil.com/a")&&!GithubSync.storageHost("https://u:p@x.blob.core.windows.net/a")&&!GithubSync.storageHost("https://x.blob.core.windows.net:8443/a")&&!GithubSync.storageHost("not a url"),"other hosts refused");
  File d=Files.createTempDirectory("artifact").toFile();String[] opened={null};
  File apk=s.downloadApk("me/app",11,d,url->{opened[0]=url;return new ByteArrayInputStream(zip("app-debug-androidTest.apk","test","sub/app-debug.apk","REAL"));});
  ok(paths.contains("REDIRECT /repos/me/app/actions/artifacts/11/zip"),"redirect path");ok(opened[0].equals(location[0]),"storage opened at the redirect");
  ok(apk.getName().equals("ci-app-debug.apk")&&new String(Files.readAllBytes(apk.toPath())).equals("REAL")&&apk.getParentFile().equals(d),"APK extracted, test APK skipped");
  location[0]="https://attacker.example/x.zip";try{s.downloadApk("me/app",11,d,url->{throw new AssertionError("must not open");});ok(false,"bad host must fail");}catch(IOException e){ok(e.getMessage().contains("Refused"),"bad redirect refused");}
  try{GithubSync.apkFromZip(new ByteArrayInputStream(zip("readme.txt","x","../evil.apk/","")),d);ok(false,"no apk must fail");}catch(IOException e){ok(e.getMessage().contains("no APK"),"no APK message");}
  File traversal=GithubSync.apkFromZip(new ByteArrayInputStream(zip("../../evil.apk","X")),d);ok(traversal.getParentFile().equals(d)&&traversal.getName().equals("ci-evil.apk"),"zip path traversal flattened");
  try{new GithubSync(new GithubSync.Api(){public GithubSync.Response call(String m,String p,String j){return null;}}).downloadApk("me/app",1,d,url->null);ok(false,"default api has no downloads");}catch(IOException e){ok(e.getMessage().contains("not available"),"default redirect unsupported");}
  System.out.println("ArtifactDownloadTest passed ("+checks+" checks)");}
}
