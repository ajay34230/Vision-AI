package dev.vision.mobile;

import java.io.IOException;
import java.util.*;

/**
 * Minimal JSON for the GitHub sync (Android-free so it runs in JVM tests): objects become LinkedHashMap, arrays ArrayList,
 * numbers Long or Double, plus String, Boolean and null. Depth and size are bounded; input is never executed.
 */
final class Json {
 private Json(){}
 static final int MAX_DEPTH=64;
 static Object parse(String s)throws IOException{if(s==null)throw new IOException("Empty JSON");Json.Reader r=new Json.Reader(s);r.ws();Object v=r.value(0);r.ws();if(r.i!=s.length())throw new IOException("Trailing data in JSON");return v;}
 @SuppressWarnings("unchecked") static Map<String,Object> object(String s)throws IOException{Object v=parse(s);if(!(v instanceof Map))throw new IOException("Expected a JSON object");return (Map<String,Object>)v;}
 @SuppressWarnings("unchecked") static Map<String,Object> obj(Object v,String key)throws IOException{Object x=v instanceof Map?((Map<String,Object>)v).get(key):null;if(!(x instanceof Map))throw new IOException("Missing object: "+key);return (Map<String,Object>)x;}
 @SuppressWarnings("unchecked") static List<Object> arr(Object v,String key)throws IOException{Object x=v instanceof Map?((Map<String,Object>)v).get(key):null;if(!(x instanceof List))throw new IOException("Missing list: "+key);return (List<Object>)x;}
 @SuppressWarnings("unchecked") static String str(Object v,String key){Object x=v instanceof Map?((Map<String,Object>)v).get(key):null;return x instanceof String?(String)x:"";}
 @SuppressWarnings("unchecked") static long num(Object v,String key){Object x=v instanceof Map?((Map<String,Object>)v).get(key):null;return x instanceof Number?((Number)x).longValue():0;}
 @SuppressWarnings("unchecked") static boolean bool(Object v,String key){Object x=v instanceof Map?((Map<String,Object>)v).get(key):null;return Boolean.TRUE.equals(x);}

 /** Writes maps, lists, strings, numbers, booleans and null. */
 static String write(Object v){StringBuilder b=new StringBuilder();write(b,v);return b.toString();}
 private static void write(StringBuilder b,Object v){
  if(v==null)b.append("null");else if(v instanceof String)quote(b,(String)v);else if(v instanceof Number||v instanceof Boolean)b.append(v);
  else if(v instanceof Map){b.append('{');boolean first=true;for(Map.Entry<?,?> e:((Map<?,?>)v).entrySet()){if(!first)b.append(',');first=false;quote(b,String.valueOf(e.getKey()));b.append(':');write(b,e.getValue());}b.append('}');}
  else if(v instanceof Collection){b.append('[');boolean first=true;for(Object x:(Collection<?>)v){if(!first)b.append(',');first=false;write(b,x);}b.append(']');}
  else quote(b,String.valueOf(v));}
 private static void quote(StringBuilder b,String s){b.append('"');for(int i=0;i<s.length();i++){char c=s.charAt(i);switch(c){case '"':b.append("\\\"");break;case '\\':b.append("\\\\");break;case '\n':b.append("\\n");break;case '\r':b.append("\\r");break;case '\t':b.append("\\t");break;default:if(c<0x20)b.append(String.format(Locale.ROOT,"\\u%04x",(int)c));else b.append(c);}}b.append('"');}
 /** Builds a map from key, value pairs (insertion order kept). */
 static Map<String,Object> map(Object... kv){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i+1<kv.length;i+=2)m.put(String.valueOf(kv[i]),kv[i+1]);return m;}

 private static final class Reader{
  final String s;int i;Reader(String s){this.s=s;}
  void ws(){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;}
  IOException err(String m){return new IOException("Invalid JSON ("+m+" at "+i+")");}
  Object value(int depth)throws IOException{if(depth>MAX_DEPTH)throw err("too deep");ws();if(i>=s.length())throw err("end");char c=s.charAt(i);
   if(c=='{'){i++;Map<String,Object> m=new LinkedHashMap<>();ws();if(peek('}')){i++;return m;}while(true){ws();if(!peek('"'))throw err("key");String k=string();ws();expect(':');m.put(k,value(depth+1));ws();if(peek(',')){i++;continue;}expect('}');return m;}}
   if(c=='['){i++;List<Object> l=new ArrayList<>();ws();if(peek(']')){i++;return l;}while(true){l.add(value(depth+1));ws();if(peek(',')){i++;continue;}expect(']');return l;}}
   if(c=='"')return string();
   if(s.startsWith("true",i)){i+=4;return Boolean.TRUE;}if(s.startsWith("false",i)){i+=5;return Boolean.FALSE;}if(s.startsWith("null",i)){i+=4;return null;}
   int st=i;while(i<s.length()&&"+-0123456789.eE".indexOf(s.charAt(i))>=0)i++;if(st==i)throw err("value");String n=s.substring(st,i);
   try{if(n.contains(".")||n.contains("e")||n.contains("E"))return Double.parseDouble(n);return Long.parseLong(n);}catch(NumberFormatException e){throw err("number");}}
  boolean peek(char c){return i<s.length()&&s.charAt(i)==c;}
  void expect(char c)throws IOException{if(!peek(c))throw err("expected "+c);i++;}
  String string()throws IOException{expect('"');StringBuilder b=new StringBuilder();while(true){if(i>=s.length())throw err("unterminated string");char c=s.charAt(i++);if(c=='"')return b.toString();if(c!='\\'){b.append(c);continue;}if(i>=s.length())throw err("escape");char e=s.charAt(i++);
   switch(e){case '"':b.append('"');break;case '\\':b.append('\\');break;case '/':b.append('/');break;case 'b':b.append('\b');break;case 'f':b.append('\f');break;case 'n':b.append('\n');break;case 'r':b.append('\r');break;case 't':b.append('\t');break;
    case 'u':if(i+4>s.length())throw err("unicode");try{b.append((char)Integer.parseInt(s.substring(i,i+4),16));}catch(NumberFormatException x){throw err("unicode");}i+=4;break;default:throw err("escape");}}}
 }
}
