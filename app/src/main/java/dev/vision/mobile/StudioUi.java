package dev.vision.mobile;

import java.util.*;
import java.util.regex.*;

/** Platform-independent display helpers; never interprets model output as commands. */
final class StudioUi {
 static final int PAGE_SIZE=60;
 static final int RADIUS_SM=10,RADIUS_MD=14,RADIUS_LG=20,RADIUS_XL=24;
 static final int SPACE_XS=4,SPACE_SM=8,SPACE_MD=12,SPACE_LG=16,SPACE_XL=24;
 static final int ELEVATION_NONE=0,ELEVATION_LOW=2,ELEVATION_MED=6;
 /** Internal sections (each a page built once). */
 static final String[] PAGES={"Home","Agent","Images","Tools","Workspace","Files","Models","Providers","Cluster","Build","GitHub","Testing","Skills","Results","Activity","Settings"};
 /** 06.08: primary navigation, identical on phone and tablet. */
 static final String[] PRIMARY={"Chat","Projects","Models","Activity","Settings"};
 /** 06.10: the sections grouped under each destination, first is the default. */
 static String[] sections(String primary){switch(primary){case "Chat":return new String[]{"Agent","Images","Tools"};case "Projects":return new String[]{"Home","Workspace","Files","Build","GitHub","Testing","Results"};case "Models":return new String[]{"Models","Providers","Cluster"};case "Activity":return new String[]{"Activity"};default:return new String[]{"Settings","Skills"};}}
 static String primaryOf(String page){for(String p:PRIMARY)for(String s:sections(p))if(s.equals(page))return p;return "Chat";}
 static String sectionLabel(String page){switch(page){case "Models":return "Hub";case "Home":return "Start";case "Agent":return "Chat";case "Results":return "Output";case "Tools":return "Agent tools";case "Cluster":return "Device cluster";default:return page;}}
 static String glyph(String page){switch(page){case "Home":return "⌂";case "Tools":return "⚒";case "Images":return "◐";case "Agent":return "✦";case "Files":return "≡";case "Workspace":return "▦";case "Models":return "◇";case "Cluster":return "⧉";case "Build":return "▣";case "GitHub":return "↗";case "Testing":return "⚑";case "Skills":return "▤";case "Results":return "✓";case "Settings":return "⚙";case "Chat":return "✦";case "Projects":return "≡";case "Activity":return "◷";case "Providers":return "⇄";default:return "·";}}
 static String replyPreview(String text){if(text==null||text.isEmpty())return "No output yet. Send a task or run an agent action.";int limit=6000;if(text.length()<=limit)return text;if(Character.isHighSurrogate(text.charAt(limit-1)))limit--;return text.substring(0,limit)+"\n\n… Open full output in Results.";}
 static String providerLabel(boolean local,String endpoint,String model){String mode=local?"Local only":"Online provider";return endpoint.trim().isEmpty()||model.trim().isEmpty()?mode+" • not configured":mode+" • "+model.trim()+" (connection unverified)";}
 static String editorInfo(String text,boolean dirty){int lines=1;for(int i=0;i<text.length();i++)if(text.charAt(i)=='\n')lines++;return lines+(lines==1?" line":" lines")+"  ·  "+text.length()+" chars  ·  "+(dirty?"Unsaved changes":"No unsaved changes");}
 static final class Palette {
  final int bg,surface,surface2,field,ink,muted,accent,accentSoft,onAccent,border,accentText,heroStart,heroEnd,success,warning,danger,info,grad1,grad2,grad3,glow1,glow2;
  /** "Aurora": deep violet night (dark) or lavender day (light) with violet → pink → cyan gradients for actions, borders and headings. */
  Palette(boolean dark){
   bg=dark?0xff0a0714:0xfff7f4ff; surface=dark?0xff151027:0xffffffff;
   surface2=dark?0xff1e1738:0xfffbf9ff; field=dark?0xff100b20:0xfff4f0ff; ink=dark?0xfff5f3ff:0xff1b1036;
   muted=dark?0xffb6aed8:0xff5b5279; accent=dark?0xffa78bfa:0xff6d28d9;
   accentSoft=dark?0xff2a1f52:0xffede6ff; onAccent=dark?0xff160b33:0xffffffff; border=dark?0xff3b3066:0xffd9cff5;
   accentText=dark?0xff67e8f9:0xff6d28d9;heroStart=dark?0xff2a1860:0xffede6ff;heroEnd=dark?0xff3d0e3f:0xffffe6f2;
   success=dark?0xff6ee7b7:0xff047857; warning=dark?0xfffcd34d:0xffb45309; danger=dark?0xfffb7185:0xffbe123c; info=dark?0xff7dd3fc:0xff1d4ed8;
   grad1=0xff7c3aed; grad2=0xffdb2777; grad3=dark?0xff06b6d4:0xff0891b2;
   glow1=dark?0x557c3aed:0x33a78bfa; glow2=dark?0x40db2777:0x26f472b6;
  }
 }
 /** One readable line per transfer for the Activity screen. */
 static String transferLine(String kind,String file,String state,long done,long total,long updatedMs,String error){
  String what=kind.equals("MODEL_IMPORT")?"Import":kind.equals("MODEL_DOWNLOAD")?"Download":kind;
  String size=total>0?mb(done)+" / "+mb(total):done>0?mb(done):"";
  String when=updatedMs>0?new java.text.SimpleDateFormat("d MMM HH:mm",java.util.Locale.ROOT).format(new java.util.Date(updatedMs)):"";
  StringBuilder b=new StringBuilder(what).append(" • ").append(file).append(" • ").append(state.charAt(0)).append(state.substring(1).toLowerCase(java.util.Locale.ROOT));
  if(!size.isEmpty())b.append(" • ").append(size);if(!when.isEmpty())b.append(" • ").append(when);
  if(error!=null&&!error.isEmpty()&&(state.equals("FAILED")||state.equals("PAUSED")))b.append("\n  ").append(error);
  return b.toString();
 }
 private static String mb(long b){return b>=1_000_000_000?String.format(java.util.Locale.ROOT,"%.2f GB",b/1e9):String.format(java.util.Locale.ROOT,"%.1f MB",b/1e6);}
 static boolean wide(int widthDp){return widthDp>=720;}
 static List<String> filter(Collection<String> paths,String query){
  String needle=query==null?"":query.trim().toLowerCase(Locale.ROOT);
  List<String> result=new ArrayList<>(); for(String path:paths)if(path.toLowerCase(Locale.ROOT).contains(needle))result.add(path);
  Collections.sort(result);return result;
 }
 static List<String> page(List<String> matches,int offset){
  int start=Math.max(0,Math.min(offset,matches.size()));return new ArrayList<>(matches.subList(start,Math.min(start+PAGE_SIZE,matches.size())));
 }
 private static final Pattern FILE=Pattern.compile("^File (\\d{1,2}) / (\\d{1,2}): .+$");
 private static final Pattern DONE=Pattern.compile("^Batch completed: (\\d{1,2}) files\\. Not compiled or tested\\.$");
 static int[] progress(String message){
  Matcher m=FILE.matcher(message);if(m.matches()){int current=Integer.parseInt(m.group(1)),total=Integer.parseInt(m.group(2));if(current>=1&&current<=total&&total<=12)return new int[]{current-1,total};}
  m=DONE.matcher(message);if(m.matches()){int total=Integer.parseInt(m.group(1));if(total>=1&&total<=12)return new int[]{total,total};}
  return null;
 }
 static double luminance(int color){double r=channel((color>>16)&255),g=channel((color>>8)&255),b=channel(color&255);return .2126*r+.7152*g+.0722*b;}
 private static double channel(int value){double s=value/255.0;return s<=.04045?s/12.92:Math.pow((s+.055)/1.055,2.4);}
 static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
 /** 07.04/07.15: one honest line saying where the next chat message goes; uses the same route check as sending. */
 static String routeLine(String endpoint,String model,boolean localOnly,String loaded){
  String ep=endpoint==null?"":endpoint.trim(),m=model==null||model.trim().isEmpty()?"no model id":model.trim();
  if(ep.isEmpty())return "No model selected • choose one to chat";
  String blocked="";try{EmbeddedEngine.validateRoute(ep,localOnly);}catch(Exception ex){blocked=" • blocked: "+ex.getMessage();}
  if(EmbeddedEngine.ENDPOINT.equals(ep))return "On-device • "+m+(m.equals(loaded)?" • loaded":" • not loaded")+(localOnly?" • local-only":"")+blocked;
  String host;try{host=java.net.URI.create(ep).getHost();}catch(RuntimeException ex){host=null;}if(host==null)host=ep;
  boolean loop=host.equals("localhost")||host.equals("127.0.0.1")||host.equals("::1")||host.equals("[::1]");
  if(!loop&&LanProvider.allows(ep))return "Local network server • "+host+" • "+m+(localOnly?" • local-only":"")+blocked;
  return (loop?"Local server • ":"Online provider • ")+host+" • "+m+(localOnly?" • local-only":"")+blocked;
 }
 /**
  * 07.13: what to do next for a failed chat request. The original message is always kept after the advice so nothing
  * is hidden; unknown errors get no invented advice.
  */
 static String chatError(Throwable ex){
  String m=ex==null||ex.getMessage()==null?"":ex.getMessage();String low=m.toLowerCase(java.util.Locale.ROOT);String tip=null;
  if(ex instanceof java.net.UnknownHostException)tip="No internet connection or the provider address is wrong. Check the network or switch to an on-device model.";
  else if(ex instanceof java.net.SocketTimeoutException||low.contains("timed out"))tip="The model took too long to answer. Try a shorter message, or retry when the network is stable.";
  else if(ex instanceof java.net.ConnectException||low.contains("connection refused")||low.contains("failed to connect"))tip="Could not reach the server. If you use a local server, make sure it is running on this device.";
  else if(low.startsWith("load the selected local model first")||low.equals("model file missing"))tip="Open Models, choose the model and tap Load before chatting.";
  else if(low.startsWith("embedded model requires local-only"))tip="Turn on Local-only AI in Providers to use the on-device model.";
  else if(low.startsWith("online mode requires https")||low.startsWith("local mode requires http")||low.equals("invalid endpoint")||low.equals("model name required"))tip="The provider settings are incomplete or not allowed in this mode. Fix them in Providers.";
  else if(low.startsWith("provider returned http ")){String code=m.substring(23).trim();
   if(code.startsWith("401")||code.startsWith("403"))tip="The provider rejected the API key or does not allow this model. Check the key and model in Providers.";
   else if(code.startsWith("404"))tip="The provider does not know this endpoint or model id. Check both in Providers.";
   else if(code.startsWith("429"))tip="The provider is rate-limiting requests or your quota is used up. Wait and retry.";
   else if(code.startsWith("5"))tip="The provider had a server error. Retry later.";}
  else if(low.contains("does not support sse"))tip="Turn off Stream replies and send again.";
  else if(low.startsWith("local generation in progress"))tip="Another on-device generation is running. Stop it or wait.";
  else if(low.contains("too large"))tip="The reply was larger than Vision accepts. Ask for a shorter answer.";
  else if(low.contains("output limit"))tip="The reply hit the output limit. Raise it in Embedded inference settings or ask for less.";
  String base=m.isEmpty()?(ex==null?"Unknown error":ex.getClass().getSimpleName()):m;
  return tip==null?base:tip+" ("+base+")";
 }
 /** Second-level tabs are hidden for Chat: its pages are reached from the side drawer. */
 static boolean showsTabs(String primary){return sections(primary).length>1&&!"Chat".equals(primary);}
 /** Chat-list heading for a conversation updated at {@code time}, relative to {@code now} in {@code zone}. */
 static String dateGroup(long time,long now,java.util.TimeZone zone){
  java.util.Calendar c=java.util.Calendar.getInstance(zone,java.util.Locale.ROOT);c.setTimeInMillis(now);c.set(java.util.Calendar.HOUR_OF_DAY,0);c.set(java.util.Calendar.MINUTE,0);c.set(java.util.Calendar.SECOND,0);c.set(java.util.Calendar.MILLISECOND,0);
  long today=c.getTimeInMillis();if(time>=today)return "Today";c.add(java.util.Calendar.DAY_OF_MONTH,-1);if(time>=c.getTimeInMillis())return "Yesterday";
  c.setTimeInMillis(today);c.add(java.util.Calendar.DAY_OF_MONTH,-7);if(time>=c.getTimeInMillis())return "Previous 7 days";
  c.setTimeInMillis(today);c.add(java.util.Calendar.DAY_OF_MONTH,-30);if(time>=c.getTimeInMillis())return "Previous 30 days";
  java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("MMMM yyyy",java.util.Locale.ENGLISH);f.setTimeZone(zone);return f.format(new java.util.Date(time));
 }
 /** Chat replies that carry a generated picture start with this marker; only names Vision itself writes are accepted. */
 static final String IMAGE_MARK="[[image:";
 private static final java.util.regex.Pattern IMAGE_NAME=java.util.regex.Pattern.compile("(?:image|animation|video|refined)-[0-9]{8}-[0-9]{6}-[0-9]{1,19}\\.(?:png|gif)");
 static String imageReply(String file,String caption){if(file==null||!IMAGE_NAME.matcher(file).matches())throw new IllegalArgumentException("Not a Vision image file name");return IMAGE_MARK+file+"]]\n"+(caption==null?"":caption.trim());}
 /** The image file named by a reply's marker, or null when there is none or the name is not one Vision writes. */
 static String imageFile(String reply){if(reply==null||!reply.startsWith(IMAGE_MARK))return null;int end=reply.indexOf("]]");if(end<0)return null;String name=reply.substring(IMAGE_MARK.length(),end);return IMAGE_NAME.matcher(name).matches()?name:null;}
 /** The reply text without a valid image marker. */
 static String withoutImage(String reply){if(imageFile(reply)==null)return reply==null?"":reply;return reply.substring(reply.indexOf("]]")+2).trim();}
}
