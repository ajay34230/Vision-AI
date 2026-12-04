package dev.vision.mobile;

import java.util.*;
import java.util.regex.*;

/**
 * A screen as UI Automator (or the accessibility service) sees it: the node tree with bounds and flags. Finds the
 * controls a tester can use, gives each screen a stable signature (structure, not text), and checks the layout for
 * overlapping controls, controls off screen, touch targets under 48dp and buttons without a label. Android-free.
 */
final class UiTree {
 static final class Node{
  String text="",resId="",cls="",pkg="",desc="",hint="";boolean clickable,longClickable,scrollable,checkable,checked,enabled=true,focusable,password,selected;int[] b={0,0,0,0};
  Node parent;final List<Node> children=new ArrayList<>();int depth;
  int w(){return Math.max(0,b[2]-b[0]);}int h(){return Math.max(0,b[3]-b[1]);}int cx(){return (b[0]+b[2])/2;}int cy(){return (b[1]+b[3])/2;}
  boolean editable(){return cls.endsWith("EditText")||cls.endsWith("AutoCompleteTextView")||cls.endsWith("TextInputEditText");}
  boolean actionable(){return enabled&&w()>0&&h()>0&&(clickable||checkable||editable()||scrollable);}
  /** What a person would call it: its text, description, a child's text, the hint, or its id. */
  String label(){if(!text.trim().isEmpty())return cut(text.trim());if(!desc.trim().isEmpty())return cut(desc.trim());for(Node c:children){String l=c.ownText();if(!l.isEmpty())return cut(l);}if(!hint.trim().isEmpty())return cut(hint.trim());if(!resId.isEmpty())return resId.substring(resId.indexOf('/')+1);return cls.substring(cls.lastIndexOf('.')+1);}
  private String ownText(){if(!text.trim().isEmpty())return text.trim();if(!desc.trim().isEmpty())return desc.trim();for(Node c:children){String l=c.ownText();if(!l.isEmpty())return l;}return "";}
  boolean hasLabel(){return !ownText().isEmpty()||!hint.trim().isEmpty();}
  String kind(){return editable()?"field":scrollable?"list":checkable?(cls.endsWith("Switch")||cls.endsWith("SwitchCompat")||cls.endsWith("SwitchMaterial")?"switch":"checkbox"):"button";}
  boolean contains(Node o){for(Node p=o.parent;p!=null;p=p.parent)if(p==this)return true;return false;}
  String where(){return "["+b[0]+","+b[1]+"]["+b[2]+","+b[3]+"]";}
  private static String cut(String s){s=s.replaceAll("\\s+"," ");return s.length()>60?s.substring(0,60)+"…":s;}
 }
 final Node root;final List<Node> all=new ArrayList<>();
 private UiTree(Node root){this.root=root;walk(root);}
 private void walk(Node n){all.add(n);for(Node c:n.children)walk(c);}

 private static final Pattern TAG=Pattern.compile("<(/?)(node|hierarchy)\\b([^>]*?)(/?)>",Pattern.DOTALL),ATTR=Pattern.compile("([a-zA-Z_-]+)=\"([^\"]*)\""),BOUNDS=Pattern.compile("\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]");
 /** Parses a UI Automator dump; null when the text is not one. */
 static UiTree parse(String xml){if(xml==null||!xml.contains("<hierarchy"))return null;Node root=new Node();root.cls="hierarchy";Deque<Node> stack=new ArrayDeque<>();stack.push(root);Matcher m=TAG.matcher(xml);boolean any=false;
  while(m.find()){if(!m.group(2).equals("node"))continue;if(m.group(1).equals("/")){if(stack.size()>1)stack.pop();continue;}Node n=new Node();Matcher a=ATTR.matcher(m.group(3));
   while(a.find()){String k=a.group(1),v=unescape(a.group(2));switch(k){case "text":n.text=v;break;case "resource-id":n.resId=v;break;case "class":n.cls=v;break;case "package":n.pkg=v;break;case "content-desc":n.desc=v;break;case "hint":n.hint=v;break;
     case "clickable":n.clickable=v.equals("true");break;case "long-clickable":n.longClickable=v.equals("true");break;case "scrollable":n.scrollable=v.equals("true");break;case "checkable":n.checkable=v.equals("true");break;case "checked":n.checked=v.equals("true");break;
     case "enabled":n.enabled=v.equals("true");break;case "focusable":n.focusable=v.equals("true");break;case "password":n.password=v.equals("true");break;case "selected":n.selected=v.equals("true");break;
     case "bounds":Matcher bm=BOUNDS.matcher(v);if(bm.matches())n.b=new int[]{Integer.parseInt(bm.group(1)),Integer.parseInt(bm.group(2)),Integer.parseInt(bm.group(3)),Integer.parseInt(bm.group(4))};break;default:}}
   Node p=stack.peek();n.parent=p==root?null:p;n.depth=stack.size()-1;p.children.add(n);any=true;if(m.group(4).isEmpty())stack.push(n);}
  if(!any)return null;UiTree t=new UiTree(root);t.all.remove(root);return t;}
 static UiTree of(Node root){UiTree t=new UiTree(root);return t;}
 private static String unescape(String s){return s.replace("&lt;","<").replace("&gt;",">").replace("&quot;","\"").replace("&apos;","'").replace("&#10;","\n").replace("&#13;","").replace("&amp;","&");}

 /** Package in the foreground (the first node with one). */
 String foreground(){for(Node n:all)if(!n.pkg.isEmpty())return n.pkg;return "";}
 int[] screen(){int[] s={0,0,0,0};for(Node n:all){s[2]=Math.max(s[2],n.b[2]);s[3]=Math.max(s[3],n.b[3]);}return s;}
 /** Stable id of a screen: package and the structure of classes and ids, without texts or exact positions. */
 String signature(){StringBuilder b=new StringBuilder(foreground());for(Node n:all)b.append('|').append(n.depth).append(n.cls.substring(n.cls.lastIndexOf('.')+1)).append(n.resId.isEmpty()?"":"#"+n.resId);return Integer.toHexString(b.toString().hashCode())+"-"+all.size();}
 /** Controls worth testing, top to bottom: the clickable/checkable/editable/scrollable nodes that are on screen. */
 List<Node> actionable(){int[] s=screen();List<Node> out=new ArrayList<>();for(Node n:all){if(!n.actionable())continue;if(n.b[2]<=0||n.b[3]<=0||n.b[0]>=s[2]||n.b[1]>=s[3])continue;out.add(n);}
  out.sort(Comparator.<Node>comparingInt(n->n.b[1]).thenComparingInt(n->n.b[0]));return out;}
 /** A key for "this control on this screen", stable across dumps. */
 static String key(String screen,Node n){return screen+"/"+n.kind()+":"+(n.resId.isEmpty()?n.label():n.resId)+"@"+(n.cx()/40)+","+(n.cy()/40);}
 /** Text visible on the screen, for reports and the AI (bounded). */
 String text(int max){StringBuilder b=new StringBuilder();for(Node n:all){String t=!n.text.trim().isEmpty()?n.text.trim():n.desc.trim();if(t.isEmpty())continue;if(b.length()+t.length()+3>max)break;b.append(t.replaceAll("\\s+"," ")).append(" · ");}return b.length()>3?b.substring(0,b.length()-3):"";}

 static final class Finding{final String kind,title,detail;Finding(String k,String t,String d){kind=k;title=t;detail=d;}}
 /** Layout problems on this screen. {@code density} is the screen dpi (160 = 1 px per dp); 0 skips the size check. */
 List<Finding> inspect(int density){List<Finding> out=new ArrayList<>();int[] s=screen();List<Node> act=actionable();
  for(Node n:all){if(!n.actionable())continue;if(n.w()==0||n.h()==0)continue;if(n.b[0]<0||n.b[1]<0||n.b[2]>s[2]+1||n.b[3]>s[3]+1)if(!inScrollable(n))out.add(new Finding("layout","Control partly off screen: "+n.label(),"Bounds "+n.where()+" exceed the screen [0,0]["+s[2]+","+s[3]+"]"));}
  int minPx=density>0?48*density/160:0;
  for(Node n:act){if(n.scrollable||n.editable())continue;if(minPx>0&&(n.w()<minPx*3/4||n.h()<minPx*3/4))out.add(new Finding("accessibility","Small touch target: "+n.label(),n.w()+"×"+n.h()+" px at "+n.where()+"; recommended at least 48dp ("+minPx+" px)"));
   if(!n.hasLabel()&&(n.cls.endsWith("ImageButton")||n.cls.endsWith("ImageView")||n.cls.endsWith("FloatingActionButton")||n.children.isEmpty()))out.add(new Finding("accessibility","Button without a label",n.cls.substring(n.cls.lastIndexOf('.')+1)+(n.resId.isEmpty()?"":" "+n.resId)+" at "+n.where()+" has no text or content description; screen readers cannot announce it"));}
  List<Node> taps=new ArrayList<>();for(Node n:act)if(!n.scrollable&&(n.clickable||n.checkable))taps.add(n);
  for(int i=0;i<taps.size();i++)for(int j=i+1;j<taps.size();j++){Node a=taps.get(i),b=taps.get(j);if(a.contains(b)||b.contains(a))continue;long ov=overlap(a,b),small=Math.min((long)a.w()*a.h(),(long)b.w()*b.h());if(small>0&&ov*100/small>=30)out.add(new Finding("layout","Overlapping controls: "+a.label()+" and "+b.label(),a.where()+" and "+b.where()+" overlap by "+(ov*100/small)+"% of the smaller one; a tap may hit the wrong control"));}
  return out;}
 private boolean inScrollable(Node n){for(Node p=n.parent;p!=null;p=p.parent)if(p.scrollable)return true;return false;}
 private static long overlap(Node a,Node b){long w=Math.min(a.b[2],b.b[2])-Math.max(a.b[0],b.b[0]),h=Math.min(a.b[3],b.b[3])-Math.max(a.b[1],b.b[1]);return w>0&&h>0?w*h:0;}
}
