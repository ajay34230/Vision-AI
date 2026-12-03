package dev.vision.mobile;

import java.io.IOException;
import java.util.*;

/**
 * 09.05: open-file tabs. Each tab keeps its text, last saved/opened text (baseline), undo history and cursor, so unsaved
 * work survives switching tabs. At most {@link #MAX} tabs; when full, the least recently used saved tab is closed,
 * and if every tab has unsaved changes opening another is refused. Android-free.
 */
final class EditorTabs {
 static final int MAX=8;
 static final class Tab {
  String path,text,baseline;EditHistory history=new EditHistory();int cursor;long used;
  Tab(String path,String text,String baseline){this.path=path;this.text=text;this.baseline=baseline;}
  boolean dirty(){return !Objects.equals(text,baseline);}
  String title(){return path.substring(path.lastIndexOf('/')+1)+(dirty()?" ●":"");}
 }
 private final List<Tab> tabs=new ArrayList<>();private String active="";private long clock;

 List<Tab> all(){return Collections.unmodifiableList(tabs);}
 String active(){return active;}
 Tab get(String path){for(Tab t:tabs)if(t.path.equals(path))return t;return null;}
 boolean anyDirty(){for(Tab t:tabs)if(t.dirty())return true;return false;}

 /** Returns the existing tab for {@code path}, or adds one (closing the least recently used saved tab when full). */
 Tab open(String path,String text)throws IOException{
  Tab t=get(path);if(t!=null){activate(path);return t;}
  if(tabs.size()>=MAX){Tab evict=null;for(Tab x:tabs)if(!x.dirty()&&!x.path.equals(active)&&(evict==null||x.used<evict.used))evict=x;
   if(evict==null)throw new IOException("All "+MAX+" tabs have unsaved changes. Save or close one first.");tabs.remove(evict);}
  t=new Tab(path,text,text);tabs.add(t);activate(path);return t;
 }
 void activate(String path){Tab t=get(path);if(t==null)return;active=path;t.used=++clock;}
 /** Closes a tab; returns the tab that should become active (neighbour), or null when none remain or it was inactive. */
 Tab close(String path){Tab t=get(path);if(t==null)return null;int i=tabs.indexOf(t);tabs.remove(i);if(!path.equals(active))return null;active="";if(tabs.isEmpty())return null;Tab next=tabs.get(Math.min(i,tabs.size()-1));activate(next.path);return next;}
 /** A file or folder moved: tabs below {@code from} follow it. */
 void moved(String from,String to){for(Tab t:tabs)if(t.path.equals(from)||t.path.startsWith(from+"/")){String n=to+t.path.substring(from.length());if(active.equals(t.path))active=n;t.path=n;}}
 /** A file or folder was deleted: its tabs stay open as unsaved buffers with no file behind them. Returns their paths. */
 List<String> deleted(String target){List<String> out=new ArrayList<>();for(Tab t:tabs)if(t.path.equals(target)||t.path.startsWith(target+"/")){t.baseline=null;out.add(t.path);}return out;}
 void clear(){tabs.clear();active="";}
}
