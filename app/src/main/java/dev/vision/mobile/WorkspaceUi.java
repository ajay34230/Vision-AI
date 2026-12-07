package dev.vision.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.UriPermission;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Projects › Workspace: choose what the agent works on (the open Vision project or a folder picked on the phone with
 * the system folder picker, e.g. Internal storage › BusFleet), browse and edit its files, import a ZIP, and run the
 * autonomous agent with Pause, Resume, Cancel and Undo. Folder access uses the Storage Access Framework only: Vision
 * sees nothing outside a folder the person picked, and the read/write grant is kept across restarts.
 */
final class WorkspaceUi {
 interface Host {
  Activity activity();int dp(float v);TextView label(String text,int size,String tag);Button action(String text,Runnable run,boolean primary);Button chip(String text,boolean on,Runnable run);void paint(View v);void status(String s);
  /** The open Vision project's id, name and folder. */
  String projectId();String projectName();File projectDir();
  /** The chat's configured model (honours Local only); throws with a readable reason if none is ready. */
  ProjectAgent.Model model(java.util.function.BooleanSupplier stop)throws Exception;
  /** True while the chat or another job uses the model. */
  boolean modelBusy();
  /** Creates and opens a new Vision project, then runs {@code after} (on the UI thread). */
  void newProject(String name,Runnable after);
  /** Files of the open Vision project changed outside the editor. */
  void projectChanged();
 }
 static final int OPEN_TREE=31,IMPORT_ZIP=32;
 private static final AtomicBoolean RUNNING=new AtomicBoolean();
 static boolean agentRunning(){return RUNNING.get();}

 private final Host h;private final Activity a;private final LinearLayout root;private Folders folders;
 private LinearLayout switcher,listBox;private TextView where,accessNote,agentState,agentLog;private EditText taskBox,searchBox;private Button startBtn,pauseBtn,cancelBtn,undoBtn;
 private String dir="";private ProjectAgent agent;private String agentKey="";private Thread worker;private boolean zipAsProject;

 WorkspaceUi(Host host,LinearLayout page){h=host;a=host.activity();root=page;try{folders=new Folders(new File(a.getFilesDir(),"workspaces"));}catch(IOException ex){folders=null;}build();}

 // ------------------------------------------------------------------ workspace selection
 /** The active workspace's files; an external folder whose grant was revoked falls back to the Vision project. */
 ProjectFiles files()throws IOException{Folders.Folder f=activeFolder();if(f==null)return new ProjectFiles.Local(h.projectDir(),h.projectName());
  Uri u=Uri.parse(f.uri);if(!granted(u))throw new IOException("Vision no longer has access to "+f.name+". Tap Add folder and choose it again.");return new SafFiles(a.getContentResolver(),u,f.name);}
 private Folders.Folder activeFolder(){return folders==null?null:folders.find(folders.active());}
 private String key(){Folders.Folder f=activeFolder();return f!=null?f.id:"vp-"+h.projectId();}
 private String title(){Folders.Folder f=activeFolder();return f!=null?f.name+" (phone folder)":h.projectName()+" (Vision project)";}
 private boolean granted(Uri u){for(UriPermission p:a.getContentResolver().getPersistedUriPermissions())if(p.getUri().equals(u)&&p.isReadPermission()&&p.isWritePermission())return true;return false;}

 void addFolder(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
  try{a.startActivityForResult(i,OPEN_TREE);}catch(Exception ex){h.status("This phone has no folder picker");}}
 /** Result of the folder picker: keep the grant across restarts, remember the folder and switch to it. */
 boolean onResult(int req,int code,Intent data){
  if(req==OPEN_TREE){if(code!=Activity.RESULT_OK||data==null||data.getData()==null){h.status("No folder chosen");return true;}Uri u=data.getData();
   try{a.getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(SecurityException ex){h.status("Android did not give lasting access to that folder: "+ex.getMessage());return true;}
   try{if(folders==null)throw new IOException("Workspace list unavailable");Folders.Folder f=folders.add(Folders.nameFrom(u.toString()),u.toString());switchTo(f.id);h.status("Added "+f.name+": Vision can read and write only inside this folder");Runnable after=afterFolderAdded;afterFolderAdded=null;if(after!=null)after.run();}catch(IOException ex){h.status(ex.getMessage());}return true;}
  if(req==IMPORT_ZIP){if(code!=Activity.RESULT_OK||data==null||data.getData()==null){h.status("No ZIP chosen");return true;}previewZip(data.getData());return true;}
  return false;}
 private void switchTo(String id){if(RUNNING.get()){h.status("Pause the agent before switching workspace");return;}try{folders.activate(id);}catch(IOException ex){h.status(ex.getMessage());return;}dir="";agent=null;agentKey="";refresh();}
 private void removeFolder(Folders.Folder f){new AlertDialog.Builder(a).setTitle("Remove "+f.name+"?").setMessage("Vision forgets this folder and gives back its access. Nothing in the folder is deleted.")
  .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{if(RUNNING.get()&&key().equals(f.id)){h.status("Pause the agent first");return;}
   try{a.getContentResolver().releasePersistableUriPermission(Uri.parse(f.uri),Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(SecurityException ignored){}
   try{folders.remove(f.id);h.status("Removed "+f.name);}catch(IOException ex){h.status(ex.getMessage());}dir="";agent=null;refresh();}).show();}

 // ------------------------------------------------------------------ page
 private void build(){
  TextView title=h.label("Workspace",30,"heading");root.addView(title);TextView sub=h.label("Pick the folder the agent works in: this Vision project or a folder on your phone (for example BusFleet). Vision can only see inside the folder you pick.",14,"muted");sub.setPadding(0,h.dp(6),0,h.dp(12));root.addView(sub);
  HorizontalScrollView hs=new HorizontalScrollView(a);hs.setHorizontalScrollBarEnabled(false);switcher=new LinearLayout(a);hs.addView(switcher);root.addView(hs);
  accessNote=h.label("",13,"muted");root.addView(accessNote);
  LinearLayout top=row();top.addView(h.action("Add folder…",this::addFolder,true),weight());top.addView(h.action("Import ZIP…",this::chooseZip,false),weight());hostBtn=h.action(host!=null?"Stop site":"Host site",this::toggleHost,false);top.addView(hostBtn,weight());root.addView(top);
  // explorer
  TextView fh=h.label("Files",20,"heading");fh.setPadding(0,h.dp(16),0,h.dp(4));root.addView(fh);
  where=h.label("",13,"muted");root.addView(where);
  LinearLayout nav=row();nav.addView(h.action("Up",()->{if(!dir.isEmpty()){dir=ProjectFiles.parent(dir);renderList();}},false),weight());nav.addView(h.action("New file",()->askName("New file","",n->createFile(n)),false),weight());nav.addView(h.action("New folder",()->askName("New folder","",this::createFolder),false),weight());root.addView(nav);
  LinearLayout sr=row();searchBox=new EditText(a);searchBox.setHint("Search text in files");searchBox.setSingleLine(true);searchBox.setTag("field");sr.addView(searchBox,weight());sr.addView(h.action("Search",this::search,false));root.addView(sr);
  listBox=new LinearLayout(a);listBox.setOrientation(LinearLayout.VERTICAL);root.addView(listBox);
  // agent
  TextView ah=h.label("Agent",20,"heading");ah.setPadding(0,h.dp(18),0,h.dp(4));root.addView(ah);
  root.addView(h.label("It works step by step (list, read, search, edit, create, rename; deletes ask you first), keeps progress notes, and can be paused, resumed after a restart, cancelled or undone. Changed files are backed up inside Vision.",13,"muted"));
  taskBox=new EditText(a);taskBox.setHint("Task, e.g. Add a totalSeats() function to Fleet.kt");taskBox.setMinLines(2);taskBox.setTag("field");root.addView(taskBox);
  LinearLayout c1=row();startBtn=h.action("Start",this::startOrResume,true);pauseBtn=h.action("Pause",()->{if(agent!=null)agent.pause();h.status("Pausing after the current step…");},false);cancelBtn=h.action("Cancel",this::cancel,false);
  c1.addView(startBtn,weight());c1.addView(pauseBtn,weight());c1.addView(cancelBtn,weight());root.addView(c1);
  LinearLayout c2=row();undoBtn=h.action("Undo changes",this::undo,false);c2.addView(undoBtn,weight());c2.addView(h.action("New task",this::discard,false),weight());root.addView(c2);
  agentState=h.label("",14,"body");agentState.setTextIsSelectable(true);agentState.setPadding(0,h.dp(8),0,h.dp(4));root.addView(agentState);
  agentLog=h.label("",12,"output");agentLog.setTextIsSelectable(true);agentLog.setTypeface(android.graphics.Typeface.MONOSPACE);root.addView(agentLog);
  refresh();}
 private LinearLayout row(){LinearLayout r=new LinearLayout(a);r.setOrientation(LinearLayout.HORIZONTAL);return r;}
 private LinearLayout.LayoutParams weight(){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(h.dp(2),h.dp(4),h.dp(2),h.dp(2));return lp;}

 /** Rebuilds the switcher, the listing and the agent panel (also when the page is shown again). */
 void refresh(){if(switcher==null)return;switcher.removeAllViews();String act=folders==null?"":folders.active();
  addChip("◆ "+h.projectName(),act.isEmpty(),()->switchTo(""),null);
  if(folders!=null)for(Folders.Folder f:folders.all())addChip("▣ "+f.name,f.id.equals(act),()->switchTo(f.id),()->removeFolder(f));
  Folders.Folder f=activeFolder();accessNote.setText(f==null?"Working in the open Vision project. Long-press a folder chip to remove it.":granted(Uri.parse(f.uri))?"Phone folder: read and write access is kept after restarts. Long-press its chip to remove it.":"⚠ Access to "+f.name+" was lost. Tap Add folder and choose it again.");
  renderList();loadAgent();renderAgent();}
 private void addChip(String text,boolean on,Runnable tap,Runnable longPress){Button c=h.chip(text,on,tap);if(longPress!=null)c.setOnLongClickListener(v->{longPress.run();return true;});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMargins(0,0,h.dp(6),0);switcher.addView(c,lp);}

 // ------------------------------------------------------------------ explorer
 private void renderList(){listBox.removeAllViews();where.setText(title()+" › "+(dir.isEmpty()?"top folder":dir));
  background(()->{ProjectFiles fs=files();return fs.list(dir);},es->{listBox.removeAllViews();if(es.isEmpty())listBox.addView(h.label("Empty folder",13,"muted"));int n=0;
   for(ProjectFiles.Entry e:es){if(++n>300){listBox.addView(h.label("… "+(es.size()-300)+" more; use Search",13,"muted"));break;}Button b=h.action((e.folder?"▸ ":"  ")+e.name+(e.folder?"/":"   "+size(e.size)),()->{if(e.folder){dir=e.path;renderList();}else openFile(e);},false);
    b.setTag("row");b.setGravity(android.view.Gravity.START|android.view.Gravity.CENTER_VERTICAL);b.setOnLongClickListener(v->{entryMenu(e);return true;});h.paint(b);listBox.addView(b);}},err->{listBox.removeAllViews();listBox.addView(h.label(err,13,"muted"));});}
 private static String size(long b){return b<1024?b+" B":b<1048576?(b/1024)+" KB":(b/1048576)+" MB";}
 private void entryMenu(ProjectFiles.Entry e){String[] items={"Rename or move","Delete"};new AlertDialog.Builder(a).setTitle(e.path).setItems(items,(d,w)->{if(w==0)askName("Rename "+e.name,e.path,to->op(fs->fs.rename(e.path,to),"Renamed to "+to));else confirmDelete(e);}).show();}
 private void confirmDelete(ProjectFiles.Entry e){if(blocked(e.path))return;new AlertDialog.Builder(a).setTitle("Delete "+e.name+"?").setMessage((e.folder?"The folder and everything in it":"This file")+" will be deleted from "+title()+". This cannot be undone here.")
  .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->op(fs->fs.delete(e.path),"Deleted "+e.path)).show();}
 private boolean blocked(String path){if(RUNNING.get()){h.status("Pause the agent before changing files");return true;}return false;}
 private void createFile(String name){String p=ProjectFiles.child(dir,name);op(fs->{if(fs.exists(p))throw new IOException("Already exists: "+p);fs.write(p,"");},"Created "+p);}
 private void createFolder(String name){String p=ProjectFiles.child(dir,name);op(fs->{if(fs.exists(p))throw new IOException("Already exists: "+p);fs.mkdirs(p);},"Created folder "+p);}
 interface FsOp{void run(ProjectFiles fs)throws IOException;}
 private void op(FsOp o,String done){if(RUNNING.get()){h.status("Pause the agent before changing files");return;}background(()->{ProjectFiles fs=files();o.run(fs);return done;},s->{h.status(s);if(activeFolder()==null)h.projectChanged();renderList();},h::status);}
 /** Opens a text file to read or edit; big or binary files are refused with a reason. */
 private void openFile(ProjectFiles.Entry e){if(e.size>ProjectFiles.MAX_TEXT){h.status(e.name+" is too large to open here ("+size(e.size)+")");return;}if(!ProjectFiles.textName(e.name)){h.status(e.name+" is not a text file");return;}
  background(()->files().read(e.path),text->{EditText ed=new EditText(a);ed.setText(text);ed.setTypeface(android.graphics.Typeface.MONOSPACE);ed.setTextSize(13);ed.setHorizontallyScrolling(true);ed.setGravity(android.view.Gravity.TOP);ed.setMinLines(12);ed.setTag("field");
   ScrollView sv=new ScrollView(a);sv.addView(ed);new AlertDialog.Builder(a).setTitle(e.path).setView(sv).setNegativeButton("Close",null).setPositiveButton("Save",(d,w)->{String now=ed.getText().toString();if(now.equals(text)){h.status("No changes");return;}op(fs->fs.write(e.path,now),"Saved "+e.path);}).setNeutralButton("Delete",(d,w)->confirmDelete(e)).show();},h::status);}
 private void search(){String q=searchBox.getText().toString().trim();if(q.isEmpty()){h.status("Type text to search for");return;}listBox.removeAllViews();listBox.addView(h.label("Searching…",13,"muted"));
  background(()->files().search(q,100),hits->{listBox.removeAllViews();listBox.addView(h.label(hits.isEmpty()?"No matches for \""+q+"\"":hits.size()+(hits.size()>=100?"+":"")+" matches for \""+q+"\" (tap to open)",13,"muted"));
   for(String hit:hits){String path=hit.substring(0,hit.indexOf(':'));Button b=h.action(hit,()->background(()->files().stat(path),e->{if(e!=null)openFile(e);},h::status),false);b.setTag("row");b.setAllCaps(false);b.setGravity(android.view.Gravity.START);h.paint(b);listBox.addView(b);}},h::status);}

 // ------------------------------------------------------------------ ZIP import
 private void chooseZip(){new AlertDialog.Builder(a).setTitle("Import a project ZIP").setItems(new String[]{"Into "+title(),"As a new Vision project"},(d,w)->{zipAsProject=w==1;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/zip","application/x-zip-compressed","application/octet-stream"});
  try{a.startActivityForResult(i,IMPORT_ZIP);}catch(Exception ex){h.status("No file picker available");}}).show();}
 /** Checks the archive first (no traversal, hidden or secret paths, size limits, archive bombs), then asks before writing. */
 private void previewZip(Uri uri){if(RUNNING.get()){h.status("Pause the agent first");return;}h.status("Checking archive…");
  background(()->{try(InputStream in=a.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot open the ZIP");return ProjectTools.readArchive(in);}},p->{
   if(zipAsProject){askName("Name the new project",p.strippedRoot.isEmpty()?"Imported project":p.strippedRoot,n->h.newProject(n,()->{try{folders.activate("");}catch(IOException ignored){}dir="";writeZip(p);}));return;}
   background(()->{ProjectFiles fs=files();int over=0;for(String f:p.files.keySet())if(fs.exists(f))over++;return over;},over->new AlertDialog.Builder(a).setTitle("Import into "+title()+"?")
    .setMessage(p.files.size()+" text files ("+(p.bytes+999)/1000+" KB)"+(over>0?"; "+over+" existing files will be replaced":"; no existing files are replaced")+(p.strippedRoot.isEmpty()?"":"; top folder \""+p.strippedRoot+"\" removed")+(p.skipped.isEmpty()?"":"\nSkipped "+p.skipped.size()+" (binary, hidden or unsafe)")+".\nNothing is executed.")
    .setNegativeButton("Cancel",(d,w)->h.status("Import cancelled; nothing written")).setPositiveButton("Import",(d,w)->writeZip(p)).show(),h::status);},h::status);}
 private void writeZip(ProjectTools.ArchivePreview p){h.status("Importing "+p.files.size()+" files…");background(()->{ProjectFiles fs=files();int n=0;for(Map.Entry<String,String> e:p.files.entrySet()){fs.write(e.getKey(),e.getValue());n++;}return n;},n->{h.status("Imported "+n+" files into "+title());if(activeFolder()==null)h.projectChanged();refresh();},h::status);}

 // ------------------------------------------------------------------ agent
 private File agentDir(){return new File(a.getFilesDir(),"workspaces/agent/"+key());}
 private void loadAgent(){String k=key();if(agent!=null&&k.equals(agentKey))return;try{agent=new ProjectAgent(files(),agentDir(),this::callModel,this::approve,this::onStep,40,30,6);agentKey=k;}catch(IOException ex){agent=null;agentKey="";agentState.setText(ex.getMessage());}}
 private volatile boolean stopModel;private ProjectAgent.Model model;
 private String callModel(String system,String prompt)throws Exception{if(model==null)throw new IOException("No model");return model.reply(system,prompt);}
 /** The loaded on-device model decides the tool-call style the agent teaches (LFM models write bracket calls). */
 private void styleFor(ProjectAgent ag){ag.callStyle(ProjectAgent.wantsCallStyle(ModelClient.EMBEDDED.loaded()));}
 private void onStep(String line){if(RUNNING.get())WorkStatus.step(line);ChatRun cb=chatRun;if(cb!=null)a.runOnUiThread(()->cb.line(line));a.runOnUiThread(()->{if(a.isFinishing())return;h.status(line);renderAgent();});}

 // ------------------------------------------------------------------ chat: a folder attached to a conversation
 /** Runs once after the next folder is added with the picker (the chat attaches it). */
 Runnable afterFolderAdded;
 // ------------------------------------------------------------------ local website hosting
 private static LocalHost host;private Button hostBtn;
 /** Serves the open workspace as a website at 127.0.0.1 on this phone and opens it in the browser; tap again to stop. */
 void toggleHost(){if(host!=null){host.close();host=null;if(hostBtn!=null)hostBtn.setText("Host site");h.status("Stopped the local site");return;}
  background(()->{LocalHost lh=null;IOException last=null;for(int port=8080;port<8090&&lh==null;port++){try{lh=new LocalHost(files(),port);}catch(IOException e){last=e;}}if(lh==null)throw last;return lh;},lh->{host=lh;if(hostBtn!=null)hostBtn.setText("Stop site");
   h.status("Serving "+title()+" at "+lh.url()+" (this phone only; index.html is the home page)");try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(lh.url())));}catch(RuntimeException e){h.status("Serving at "+lh.url()+" • open it in a browser");}},h::status);}
 static String hostedUrl(){return host==null?null:host.url();}
 interface ChatRun{void line(String s);void end(String report,boolean finished);/** Nothing was started. */void refused(String why);}
 private volatile ChatRun chatRun;
 /** {key, label}: "" = the open Vision project, otherwise a folder id. */
 List<String[]> choices(){List<String[]> out=new ArrayList<>();out.add(new String[]{"","Vision project: "+h.projectName()});if(folders!=null)for(Folders.Folder f:folders.all())out.add(new String[]{f.id,f.name+(granted(Uri.parse(f.uri))?"":" (access lost)")});return out;}
 /** Makes {@code key} the active workspace; false (with a status message) when it cannot be used now. */
 boolean select(String key){if(RUNNING.get()){h.status("The agent is working; stop it first");return false;}if(!key.isEmpty()&&(folders==null||folders.find(key)==null)){h.status("That folder was removed");return false;}String before=folders==null?"":folders.active();if(!before.equals(key))switchTo(key);return true;}
 String activeKey(){return folders==null?"":folders.active();}
 String activeName(){Folders.Folder f=activeFolder();return f!=null?f.name:h.projectName();}
 static boolean isContinue(String text){return text.trim().toLowerCase(Locale.ROOT).matches("(?:please\\s+)?(?:continue|resume|go on|carry on|next|keep going|proceed)[.! ]*");}
 /** True when the attached workspace has a task waiting for "continue". */
 boolean resumable(){loadAgent();return agent!=null&&agent.unfinished();}
 void stopChatRun(){ProjectAgent ag=agent;if(ag!=null&&RUNNING.get()){ag.pause();stopModel=true;ModelClient.EMBEDDED.cancel();}}
 /**
  * A chat message for the attached folder: "continue" resumes the saved task; anything else starts a new task (long,
  * checkpointed) with the message as its instructions. Progress lines and the final report go back to the chat.
  */
 void runFromChat(String text,boolean auto,ChatRun cb){if(RUNNING.get()){cb.refused("The agent is already working.");return;}loadAgent();if(agent==null){cb.refused("This folder cannot be used: "+agentState.getText());return;}
  try{model=h.model(()->stopModel);}catch(Exception ex){cb.refused(ex.getMessage()==null?ex.toString():ex.getMessage());return;}
  boolean cont=isContinue(text);
  if(cont&&!agent.unfinished()){cb.refused(agent.task.isEmpty()?"There is no saved task in "+activeName()+" yet. Tell me what to do in it.":"The last task in "+activeName()+" is "+agent.status.name().toLowerCase(Locale.ROOT)+". Tell me what to do next.");return;}
  try{if(!cont){String carry="";if(!agent.task.isEmpty()&&!agent.completed.isEmpty())carry="\n\n(Earlier work in this folder: "+PhasedTeam.cut(String.join("; ",agent.completed.subList(Math.max(0,agent.completed.size()-6),agent.completed.size())),600)+")";
    styleFor(agent);agent.discard();agent.continuous=true;agent.start(PhasedTeam.cut(text.trim()+carry,4000));}
   agent.autoContinue=auto;agent.save();}catch(IOException ex){cb.refused(ex.getMessage());return;}
  final ProjectAgent ag=agent;final boolean project=activeFolder()==null;stopModel=false;chatRun=cb;RUNNING.set(true);a.runOnUiThread(this::renderAgent);WorkStatus.start("Agent in "+activeName(),0,()->{ag.pause();stopModel=true;ModelClient.EMBEDDED.cancel();});WorkService.show(a);
  new Thread(()->{String report;boolean fin=false;try{ProjectAgent.Status st=ag.run(null);fin=st==ProjectAgent.Status.DONE;report=chatReport(ag,st);}catch(Throwable t){report="The agent stopped: "+t.getMessage();}
   RUNNING.set(false);WorkStatus.finish();chatRun=null;final String r=report;final boolean f=fin;a.runOnUiThread(()->{if(project)h.projectChanged();renderAgent();renderList();cb.end(r,f);});},"chat-agent").start();}
 /** A job that talks to the model directly, file by file (the app builder); it gets the active workspace and the chat's model. */
 interface Direct{String run(ProjectFiles fs,ProjectAgent.Model model,java.util.function.Consumer<String> log,java.util.function.BooleanSupplier stop)throws Exception;}
 /** Runs {@code job} like a chat folder run: progress lines and the report go to {@code cb}; {@code finished} is true when the job returned normally. */
 void runDirect(String title,Direct job,ChatRun cb){if(RUNNING.get()){cb.refused("The agent is already working.");return;}
  final ProjectAgent.Model m;final ProjectFiles fs;try{m=h.model(()->stopModel);fs=files();}catch(Exception ex){cb.refused(ex.getMessage()==null?ex.toString():ex.getMessage());return;}
  final boolean project=activeFolder()==null;stopModel=false;chatRun=cb;RUNNING.set(true);a.runOnUiThread(this::renderAgent);WorkStatus.start(title,0,()->{stopModel=true;ModelClient.EMBEDDED.cancel();});WorkService.show(a);
  new Thread(()->{String report;boolean fin=false;try{report=job.run(fs,m,this::onStep,()->stopModel);fin=true;}catch(Throwable t){report="⏸ **Paused.** "+(t.getMessage()==null?t.toString():t.getMessage())+" Say **continue** to try this step again.";}
   RUNNING.set(false);WorkStatus.finish();chatRun=null;final String r=report;final boolean f=fin;a.runOnUiThread(()->{if(project)h.projectChanged();renderAgent();renderList();cb.end(r,f);});},"chat-direct").start();}
 /** What the chat shows when a run ends. */
 static String chatReport(ProjectAgent ag,ProjectAgent.Status st){StringBuilder b=new StringBuilder();
  switch(st){case DONE:b.append("✔ **Finished.** ").append(ag.summary);break;case CANCELLED:b.append("■ **Cancelled.**");break;case FAILED:b.append("✕ **Stopped:** ").append(ag.lastError).append(" Say **continue** to try again.");break;default:b.append("⏸ **Paused.** ").append(ag.lastError.isEmpty()?"":ag.lastError+".").append(" Say **continue** to go on.");}
  if(!ag.completed.isEmpty()){b.append("\n\n**Completed (").append(ag.completed.size()).append("):**");for(String c:ag.completed.subList(Math.max(0,ag.completed.size()-12),ag.completed.size()))b.append("\n- ").append(c);}
  if(!ag.changed.isEmpty()){b.append("\n\n**Files changed:** ");List<String> c=new ArrayList<>(ag.changed);b.append(String.join(", ",c.subList(Math.max(0,c.size()-15),c.size())));if(c.size()>15)b.append(" (and ").append(c.size()-15).append(" more)");}
  if(st!=ProjectAgent.Status.DONE&&!ag.notes.isEmpty()){String n=ag.notes;int i=n.lastIndexOf("- Next:");if(i>=0)b.append("\n\n**Next:** ").append(n.substring(i+7).trim());}
  b.append("\n\n").append(ag.step).append(" steps so far. Undo, files and the full log: Projects › Workspace.");return b.toString();}
 /** Asks on the UI thread while the agent thread waits; no answer within 10 minutes counts as No. */
 private boolean approve(String question){CountDownLatch done=new CountDownLatch(1);boolean[] yes={false};a.runOnUiThread(()->{if(a.isFinishing()){done.countDown();return;}
  new AlertDialog.Builder(a).setTitle("Agent asks").setMessage(question).setCancelable(false).setNegativeButton("Don't allow",(d,w)->done.countDown()).setPositiveButton("Allow",(d,w)->{yes[0]=true;done.countDown();}).show();});
  try{done.await(10,java.util.concurrent.TimeUnit.MINUTES);}catch(InterruptedException ex){Thread.currentThread().interrupt();}return yes[0];}
 private void startOrResume(){if(RUNNING.get())return;if(h.modelBusy()){h.status("Wait for the chat or the running job to finish first");return;}loadAgent();if(agent==null)return;styleFor(agent);
  try{model=h.model(()->stopModel);}catch(Exception ex){h.status(ex.getMessage()==null?ex.toString():ex.getMessage());return;}
  if(!agent.unfinished()){String t=taskBox.getText().toString().trim();if(t.isEmpty()){h.status("Describe the task first");return;}try{if(agent.status==ProjectAgent.Status.DONE||agent.status==ProjectAgent.Status.CANCELLED)agent.discard();agent.start(t);}catch(IOException ex){h.status(ex.getMessage());return;}}
  final ProjectAgent ag=agent;final boolean project=activeFolder()==null;stopModel=false;RUNNING.set(true);renderAgent();WorkStatus.start("Workspace agent",ag.maxSteps,()->{ag.pause();stopModel=true;});WorkService.show(a);
  worker=new Thread(()->{String end;try{ProjectAgent.Status s=ag.run(null);end=s==ProjectAgent.Status.DONE?"Agent finished: "+ag.summary:"Agent "+s.name().toLowerCase(Locale.ROOT)+(ag.lastError.isEmpty()?"":": "+ag.lastError);}catch(Throwable t){end="Agent stopped: "+t.getMessage();}
   RUNNING.set(false);WorkStatus.finish();final String msg=end;a.runOnUiThread(()->{h.status(msg);if(project)h.projectChanged();renderAgent();renderList();});},"workspace-agent");worker.start();}
 private void cancel(){if(agent==null)return;if(RUNNING.get()){agent.cancel();stopModel=true;ModelClient.EMBEDDED.cancel();h.status("Cancelling…");return;}if(agent.unfinished()){try{agent.status=ProjectAgent.Status.CANCELLED;agent.save();}catch(IOException ex){h.status(ex.getMessage());}renderAgent();h.status("Task cancelled. Undo can restore the files it changed.");}}
 private void undo(){if(agent==null||!agent.canUndo()){h.status("Nothing to undo");return;}if(RUNNING.get()){h.status("Pause the agent first");return;}
  new AlertDialog.Builder(a).setTitle("Undo the agent's changes?").setMessage("Files it changed are restored from Vision's backup, files it created are removed and renames are reversed:\n"+String.join("\n",agent.changed)).setNegativeButton("Cancel",null)
   .setPositiveButton("Undo",(d,w)->{final ProjectAgent ag=agent;final boolean project=activeFolder()==null;background(ag::undoAll,done->{h.status(done.isEmpty()?"Nothing to undo":"Undone: "+String.join(", ",done));if(project)h.projectChanged();renderAgent();renderList();},h::status);}).show();}
 private void discard(){if(RUNNING.get()){h.status("Pause or cancel the agent first");return;}if(agent==null)return;Runnable go=()->{try{agent.discard();taskBox.setText("");renderAgent();h.status("Ready for a new task");}catch(IOException ex){h.status(ex.getMessage());}};
  if(agent.unfinished())new AlertDialog.Builder(a).setTitle("Drop the unfinished task?").setMessage("Its progress notes are cleared. Files already changed stay changed (use Undo first to restore them).").setNegativeButton("Keep",null).setPositiveButton("Drop",(d,w)->go.run()).show();else go.run();}
 private void renderAgent(){if(agentState==null)return;boolean run=RUNNING.get();if(agent==null){startBtn.setEnabled(false);return;}
  boolean resumable=!run&&agent.unfinished();startBtn.setText(resumable?"Resume":"Start");startBtn.setEnabled(!run);pauseBtn.setEnabled(run);cancelBtn.setEnabled(run||agent.unfinished());undoBtn.setEnabled(!run&&agent.canUndo());taskBox.setEnabled(!run&&!agent.unfinished());
  if(!agent.task.isEmpty()&&taskBox.length()==0)taskBox.setText(agent.task);agentState.setText(agent.task.isEmpty()?"No task yet.":(run?"Running… ":"")+agent.progress());agentLog.setText(agent.logText(4000));}

 // ------------------------------------------------------------------ helpers
 interface Job<T>{T run()throws Exception;}interface Done<T>{void ok(T value);}
 private <T> void background(Job<T> job,Done<T> ok,Done<String> fail){new Thread(()->{try{T v=job.run();a.runOnUiThread(()->{if(!a.isFinishing())ok.ok(v);});}catch(Exception ex){String m=ex.getMessage()==null?ex.toString():ex.getMessage();a.runOnUiThread(()->{if(!a.isFinishing())fail.ok(m);});}},"workspace-io").start();}
 private void askName(String title,String initial,Done<String> then){EditText in=new EditText(a);in.setSingleLine(true);in.setText(initial);in.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
  new AlertDialog.Builder(a).setTitle(title).setView(in).setNegativeButton("Cancel",null).setPositiveButton("OK",(d,w)->{String n=in.getText().toString().trim();if(n.isEmpty())h.status("A name is required");else then.ok(n);}).show();}
}
