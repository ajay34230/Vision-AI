package dev.vision.mobile;
import java.io.IOException;
/** Fail closed for incomplete, filtered or unsupported provider responses. */
public final class CompletionGuard {
 private CompletionGuard(){}
 public static void requireComplete(String reason)throws IOException{
  if(!"stop".equals(reason))throw new IOException("Provider response is incomplete or unsupported (expected finish_reason=stop)");
 }
 /**
  * Agents and code edits need the answer, not the model's reasoning. Reasoning models (Qwen3.5, DeepSeek-R1) start
  * with "&lt;think&gt;…&lt;/think&gt;"; that leading block is removed. A reply that is only an unterminated reasoning
  * block has no answer and is refused rather than applied.
  */
 public static String answerOnly(String text)throws IOException{
  if(text==null)throw new IOException("Empty model response");
  String t=text.trim();
  if(t.startsWith("<think>")){
   int end=t.indexOf("</think>");
   if(end<0)throw new IOException("Model returned only reasoning and no answer; nothing was applied");
   t=t.substring(end+"</think>".length()).trim();
  }
  if(t.isEmpty())throw new IOException("Model returned reasoning but an empty answer; nothing was applied");
  return t;
 }
}
