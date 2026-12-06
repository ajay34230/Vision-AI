package dev.vision.mobile;
import java.io.*;import java.util.*;
/**
 * Host evidence for chat summaries: a fact from the first message (dog's name, city) is pushed out of a 4096-token
 * chat's history window by later long turns; the model is then asked about it with and without the summary.
 * Usage: HostSummaryTest <models-dir> <threads> <id> [id...]
 */
public class HostSummaryTest {
 public static void main(String[] a)throws Exception{
  File models=new File(a[0]);int threads=Integer.parseInt(a[1]);EmbeddedEngine e=new EmbeddedEngine(new NativeLlama());e.configure(4096,256,threads);
  List<PremiumCore.Turn> all=new ArrayList<>();all.add(new PremiumCore.Turn("Hi! My dog is called Biscuit and I live in Pune. I'm learning Kotlin.","Nice to meet you! Biscuit is a lovely name. Happy to help with Kotlin."));
  String[][] qa={{"Explain Kotlin data classes","A data class holds data. Kotlin generates equals(), hashCode(), toString() and copy() for you, so `data class User(val name: String, val age: Int)` is all you need. Use copy() to change one field while keeping the rest."},
   {"What are coroutines?","Coroutines let you write asynchronous code that reads like normal code. You start one with launch or async inside a scope, and suspend functions such as delay() pause without blocking the thread. On Android, viewModelScope cancels them when the screen goes away."},
   {"How do I use when expressions?","`when` replaces switch. It can match values, ranges (`in 1..10`), types (`is String`) and can return a value: `val label = when (score) { in 90..100 -> \"A\"; in 80..89 -> \"B\"; else -> \"C\" }`."},
   {"Explain null safety","Types are non-null by default. Add ? to allow null (String?). Use ?. for safe calls, ?: (Elvis) for a default, and avoid !! because it throws if the value is null. Smart casts remove the ? after a null check."},
   {"What is a sealed class?","A sealed class has a fixed set of subclasses known at compile time, for example a Result with Success and Error. A when over it needs no else branch, and the compiler warns you if you forget a case."},
   {"How do extension functions work?","You can add a function to an existing type without changing it: `fun String.shout() = uppercase() + \"!\"`. It is resolved statically, so it cannot override members, but it keeps helper code readable."},
   {"Explain lambdas in Kotlin","A lambda is a function value: `{ x: Int -> x * 2 }`. When it has one parameter you can use `it`. If a lambda is the last argument it goes outside the parentheses, as in `list.filter { it > 3 }`."},
   {"What are higher-order functions?","They take or return functions, like map, filter and fold. Mark small ones inline to avoid allocating a lambda object. They make collection code short: `orders.filter { it.paid }.sumOf { it.total }`."}};
  for(String[] x:qa)all.add(new PremiumCore.Turn(x[0],x[1]));all.add(new PremiumCore.Turn("Thanks, can you also explain interfaces?","An interface declares functions and properties a class promises to provide. Kotlin interfaces can also have default implementations, and a class can implement several of them."));
  int budget=EmbeddedEngine.historyChars(4096);int recent=0,used=0;for(int i=all.size()-1;i>=0;i--){PremiumCore.Turn t=all.get(i);int s=t.user.length()+t.reply.length()+40;if(s>budget-used)break;used+=s;recent++;}
  ChatSummary.Plan p=ChatSummary.plan(all,recent,false,24,Collections.emptySet());
  System.out.println("turns "+all.size()+", window "+p.history.size()+", to summarise "+p.due.size());
  String q="What is my dog's name, and which city do I live in?";
  for(int k=2;k<a.length;k++){String id=a[k];ModelCatalog.Entry m=ModelCatalog.find(id);File f=new File(models,m.file);if(!f.isFile())continue;e.load(id,f);
   String base=EmbeddedEngine.forChat(e.chat(id,ChatPrompt.messages(ChatPrompt.system(""),p.history,q),null));
   long t0=System.currentTimeMillis();String sum=ChatSummary.clean(EmbeddedEngine.forChat(e.chat(id,ChatPrompt.messages(ChatSummary.SYSTEM,Collections.emptyList(),ChatSummary.prompt("",p.due,budget)),null)));long ms=System.currentTimeMillis()-t0;
   ChatSummary mem=ChatSummary.EMPTY.plus(sum,p.due);String mode=System.getProperty("mode","system");String with;
   if(mode.equals("turn")){List<PremiumCore.Turn> h=new ArrayList<>();h.add(new PremiumCore.Turn("Notes from earlier in this chat (older messages are not shown):\n"+mem.render(),"Got it. I will use these notes from our conversation."));h.addAll(p.history);with=EmbeddedEngine.forChat(e.chat(id,ChatPrompt.messages(ChatPrompt.system(""),h,q),null));}
   else with=EmbeddedEngine.forChat(e.chat(id,ChatPrompt.messages(ChatSummary.system(ChatPrompt.system(""),mem.render()),p.history,q),null));
   boolean b=base.contains("Biscuit")&&base.contains("Pune"),w=with.contains("Biscuit")&&with.contains("Pune");
   System.out.printf(Locale.ROOT,"%s: without summary %s | with summary %s | summary %.1f s, %d chars%n  summary: %s%n  without: %s%n  with: %s%n",id,b?"remembers":"forgot",w?"remembers":"forgot",ms/1000.0,sum.length(),sum.replace('\n',' '),base.replace('\n',' ').substring(0,Math.min(160,base.length())),with.replace('\n',' ').substring(0,Math.min(160,with.length())));}
 }
}
