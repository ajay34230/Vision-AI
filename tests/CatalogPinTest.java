package dev.vision.mobile;

import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * 03.04 / 05.01–05.03: every built-in model must match the independently fetched upstream record
 * (docs/engineering/MODEL_UPSTREAM_AUDIT.json, produced by scripts/audit-catalog.py from the Hugging Face API):
 * download pinned to the audited commit, exact byte size, LFS SHA-256 and file name.
 */
public class CatalogPinTest {
 public static void main(String[] args)throws Exception{
  String json=new String(Files.readAllBytes(Paths.get("docs/engineering/MODEL_UPSTREAM_AUDIT.json")));
  Matcher m=Pattern.compile("\\{[^{}]*\\}").matcher(json);
  Map<String,Map<String,String>> rows=new HashMap<>();
  while(m.find()){Map<String,String> row=new HashMap<>();Matcher f=Pattern.compile("\"(\\w+)\":\\s*(\"[^\"]*\"|[^,\\n}]+)").matcher(m.group());while(f.find())row.put(f.group(1),f.group(2).replace("\"","").trim());rows.put(row.get("id"),row);}
  int checks=0;
  ModelCatalog.clearCustomEntries();
  for(ModelCatalog.Entry e:ModelCatalog.entries()){
   Map<String,String> a=rows.get(e.id);
   if(a==null)throw new AssertionError("no upstream audit record for "+e.id);
   String rev=a.get("revision");
   if(!rev.matches("[0-9a-f]{40}"))throw new AssertionError("audited revision is not a commit: "+rev);
   String expected="https://huggingface.co/"+a.get("repo")+"/resolve/"+rev+"/"+a.get("file");
   if(!e.download.equals(expected))throw new AssertionError(e.id+": download not pinned to audited revision\n "+e.download+"\n "+expected);checks++;
   if(e.bytes!=Long.parseLong(a.get("upstream_size")))throw new AssertionError(e.id+": size "+e.bytes+" != upstream "+a.get("upstream_size"));checks++;
   if(!e.sha256.equals(a.get("upstream_sha256")))throw new AssertionError(e.id+": SHA-256 differs from upstream");checks++;
   if(!e.page.equals("https://huggingface.co/"+a.get("repo")))throw new AssertionError(e.id+": page/repo mismatch");checks++;
   if(!ModelDownloads.trusted(new java.net.URL(e.download)))throw new AssertionError(e.id+": untrusted host");checks++;
   if(!a.get("architecture").equals(ModelCompat.catalogArchitecture(e)))throw new AssertionError(e.id+": ModelCompat architecture "+ModelCompat.catalogArchitecture(e)+" != upstream "+a.get("architecture"));checks++;
  }
  if(rows.size()!=ModelCatalog.entries().size())throw new AssertionError("audit rows "+rows.size()+" != catalogue "+ModelCatalog.entries().size());checks++;
  System.out.println("CatalogPinTest passed "+checks+" checks ("+rows.size()+" upstream-audited models)");
 }
}
