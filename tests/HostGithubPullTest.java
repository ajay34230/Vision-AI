package dev.vision.mobile;

import java.io.File;
import java.nio.file.Files;

/** Live, read-only check against github.com: plans and applies a pull of a small public repository without a token. Usage: HostGithubPullTest owner/repo branch */
public class HostGithubPullTest {
 public static void main(String[] a)throws Exception{
  GithubSync sync=new GithubSync(new GithubSync.Https(""));File dir=Files.createTempDirectory("live").toFile();Workspace ws=new Workspace(dir);File state=new File(Files.createTempDirectory("st").toFile(),"github.json");
  GithubSync.State st=GithubSync.load(state);GithubSync.PullPlan p=sync.planPull(a[0],a[1],ws,st);System.out.println("Plan: "+p.describe()+"\nFiles: "+p.download+"\nSkipped: "+p.skipped);
  sync.applyPull(p,ws,st,state,null);GithubSync.State after=GithubSync.load(state);
  System.out.println("Pulled "+after.files.size()+" files at "+after.commit+"; status after pull clean="+GithubSync.status(ws,after).isEmpty());
  for(String f:ws.list())System.out.println("  "+f+" ("+new File(dir,f).length()+" bytes)");
 }
}
