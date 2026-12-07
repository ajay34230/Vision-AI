package dev.vision.mobile;

import java.util.*;

/**
 * Tool calls in the formats small models use when they ignore Vision's "ACTION:" lines.
 * <ul>
 * <li>LFM2 / LFM2.5 (LiquidAI chat_template.jinja): {@code <|tool_call_start|>[name(arg='v', n=3)]<|tool_call_end|>},
 * a Python-style list of calls with keyword arguments; the markers are optional (models also write the bare list).</li>
 * <li>Qwen / Hermes style: {@code <tool_call>{"name": …, "arguments": {…}}</tool_call>}.</li>
 * </ul>
 * Only literal values are accepted (quoted strings with escapes, numbers, true/false/None); nothing is evaluated.
 * A call that is cut off or malformed gives no result instead of a guess. Android-free for JVM tests.
 */
final class ToolCalls {
 private ToolCalls(){}
 static final class Call{final String name;final Map<String,String> args;Call(String n,Map<String,String> a){name=n;args=a;}
  String get(String... keys){for(String k:keys){String v=args.get(k);if(v!=null)return v;}return null;}
  /** The n-th positional argument, or null. */
  String pos(int n){return args.get("_"+n);}}

 static List<Call> parse(String text){
  List<Call> out=new ArrayList<>();if(text==null)return out;String t=text;
  int q=t.indexOf("<tool_call>");
  if(q>=0){int e=t.indexOf("</tool_call>",q);String json=(e<0?t.substring(q+11):t.substring(q+11,e)).trim();
   try{Map<String,Object> o=Json.object(json);Object nm=o.get("name");String name=nm instanceof String?(String)nm:"";Object argsObj=o.get("arguments");if(argsObj instanceof String)argsObj=Json.object((String)argsObj);
    Map<String,String> m=new LinkedHashMap<>();if(argsObj instanceof Map)for(Map.Entry<?,?> en:((Map<?,?>)argsObj).entrySet()){Object v=en.getValue();String sv=v instanceof Double&&((Double)v)==Math.rint((Double)v)?String.valueOf(((Double)v).longValue()):String.valueOf(v);m.put(String.valueOf(en.getKey()).toLowerCase(Locale.ROOT),sv);}
    if(name.matches("[A-Za-z_][A-Za-z0-9_]*"))out.add(new Call(name,m));}catch(Exception ignored){}
   return out;}
  int s=t.indexOf("<|tool_call_start|>");if(s>=0){t=t.substring(s+19);int e=t.indexOf("<|tool_call_end|>");if(e>=0)t=t.substring(0,e);}
  int open=t.indexOf('[');while(open>=0){List<Call> calls=new ArrayList<>();int end=list(t,open,calls);if(end>0&&!calls.isEmpty())return calls;open=t.indexOf('[',open+1);}
  return out;}

 /** Parses "[f(a=1), g(b='x')]" starting at {@code i}; returns the index after "]" or -1. */
 private static int list(String t,int i,List<Call> calls){i=ws(t,i+1);
  while(i<t.length()){int n=i;while(n<t.length()&&(Character.isLetterOrDigit(t.charAt(n))||t.charAt(n)=='_'||t.charAt(n)=='.'))n++;
   if(n==i||!Character.isLetter(t.charAt(i))&&t.charAt(i)!='_')return -1;String name=t.substring(i,n);i=ws(t,n);if(i>=t.length()||t.charAt(i)!='(')return -1;i=ws(t,i+1);
   Map<String,String> args=new LinkedHashMap<>();
   int pos=0;
   while(i<t.length()&&t.charAt(i)!=')'){
    /* positional argument: a quoted string, a number, or a bare path such as app/src/Main.kt */
    if(!isKeyword(t,i)){String[] v=new String[1];int j=value(t,i,v);if(j<0)j=bare(t,i,v);if(j<0)return -1;args.put("_"+pos++,v[0]);i=ws(t,j);if(i<t.length()&&t.charAt(i)==',')i=ws(t,i+1);continue;}
    int k=i;while(k<t.length()&&(Character.isLetterOrDigit(t.charAt(k))||t.charAt(k)=='_'))k++;if(k==i)return -1;String key=t.substring(i,k).toLowerCase(Locale.ROOT);i=ws(t,k);
    if(i>=t.length()||t.charAt(i)!='=')return -1;i=ws(t,i+1);if(i>=t.length())return -1;String[] v=new String[1];i=value(t,i,v);if(i<0)return -1;args.put(key,v[0]);i=ws(t,i);
    if(i<t.length()&&t.charAt(i)==','){i=ws(t,i+1);}}
   if(i>=t.length())return -1;i=ws(t,i+1);calls.add(new Call(name.contains(".")?name.substring(name.lastIndexOf('.')+1):name,args));
   if(i<t.length()&&t.charAt(i)==','){i=ws(t,i+1);continue;}if(i<t.length()&&t.charAt(i)==']')return i+1;return -1;}
  return -1;}
 private static int value(String t,int i,String[] out){char c=t.charAt(i);
  if(c=='"'||c=='\''){boolean triple=t.startsWith(String.valueOf(c)+c+c,i);String close=triple?String.valueOf(c)+c+c:String.valueOf(c);int j=i+close.length();StringBuilder b=new StringBuilder();
   while(j<t.length()){if(t.startsWith(close,j)){out[0]=b.toString();return j+close.length();}char d=t.charAt(j);
    if(d=='\\'&&j+1<t.length()){char e=t.charAt(j+1);switch(e){case 'n':b.append('\n');break;case 't':b.append('\t');break;case 'r':break;case '\\':b.append('\\');break;case '\'':b.append('\'');break;case '"':b.append('"');break;default:b.append('\\').append(e);}j+=2;continue;}
    b.append(d);j++;}
   return -1;}
  int j=i;while(j<t.length()&&",)] \t\n".indexOf(t.charAt(j))<0)j++;String lit=t.substring(i,j);
  if(lit.matches("-?\\d+(\\.\\d+)?")||lit.equals("True")||lit.equals("False")||lit.equals("None")||lit.equals("true")||lit.equals("false")||lit.equals("null")){out[0]=lit;return j;}
  return -1;}
 /** True when an identifier followed by "=" starts at i (a keyword argument). */
 private static boolean isKeyword(String t,int i){int k=i;while(k<t.length()&&(Character.isLetterOrDigit(t.charAt(k))||t.charAt(k)=='_'))k++;if(k==i)return false;k=ws(t,k);return k<t.length()&&t.charAt(k)=='='&&!(k+1<t.length()&&t.charAt(k+1)=='=');}
 /** An unquoted path-like value (letters, digits, / . _ - ~): small models write [READ(app/Main.kt)]. */
 private static int bare(String t,int i,String[] out){int j=i;while(j<t.length()&&(Character.isLetterOrDigit(t.charAt(j))||"/._-~".indexOf(t.charAt(j))>=0))j++;if(j==i)return -1;out[0]=t.substring(i,j);return j;}
 private static int ws(String t,int i){while(i<t.length()&&Character.isWhitespace(t.charAt(i)))i++;return i;}

 /** Tool names models invent for each agent action. */
 static String kind(String name){String n=name.toLowerCase(Locale.ROOT).replace("-","_");
  switch(n){
   case "read":case "read_file":case "open":case "open_file":case "view":case "view_file":case "cat":return "READ";
   case "list":case "ls":case "list_files":case "list_dir":case "list_directory":case "list_folder":return "LIST";
   case "search":case "grep":case "find":case "search_files":case "search_text":return "SEARCH";
   case "write":case "write_file":case "create":case "create_file":case "save_file":return "WRITE";
   case "edit":case "edit_file":return "EDIT";
   case "insert":case "insert_lines":case "insert_after":return "INSERT";
   case "replace":case "replace_lines":return "REPLACE";
   case "rename":case "move":case "move_file":case "rename_file":return "RENAME";
   case "delete":case "delete_file":case "remove":case "rm":return "DELETE";
   case "mkdir":case "make_dir":case "create_folder":case "create_dir":return "MKDIR";
   case "note":case "save_note":return "NOTE";
   case "done":case "finish_task":case "complete":return "DONE";
   case "finish":return "FINISH";
   default:return null;}}
}
