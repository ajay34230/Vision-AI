package dev.vision.mobile;
import java.io.IOException;import org.json.*;
public final class ModelClient {
 public static final EmbeddedEngine EMBEDDED=new EmbeddedEngine(new NativeLlama());
 public static String complete(String endpoint,String key,String model,String prompt,boolean localOnly)throws Exception{
  EmbeddedEngine.validateRoute(endpoint,localOnly);if(EmbeddedEngine.ENDPOINT.equals(endpoint))return CompletionGuard.answerOnly(EmbeddedEngine.requireFinished(EMBEDDED.complete(model,prompt,EmbeddedEngine.AGENT_OUTPUT)));if(model.trim().isEmpty())throw new IOException("Model name required");
  JSONObject body=new JSONObject().put("model",model).put("stream",false).put("messages",new JSONArray().put(new JSONObject().put("role","user").put("content",prompt)));
  String raw=ProviderTransport.post(endpoint,key,body.toString(),localOnly);
  JSONObject choice=new JSONObject(raw).getJSONArray("choices").getJSONObject(0);
  CompletionGuard.requireComplete(choice.optString("finish_reason", ""));
  String text=choice.getJSONObject("message").getString("content");if(text.trim().isEmpty())throw new IOException("Empty model response");return CompletionGuard.answerOnly(text);
 }
 
 /** @param stopped polled between streamed chunks (05.18); local generation is stopped with {@code EMBEDDED.cancel()}. */
 /** @param system instruction for the model ({@link ChatPrompt#system}); @param prompt the user's message as typed (plus web results when enabled). */
 public static String chat(String endpoint,String key,String model,String system,String prompt,boolean localOnly,java.util.List<PremiumCore.Turn> history,boolean streaming,java.util.function.Consumer<String> partial,java.util.function.BooleanSupplier stopped)throws Exception{
  EmbeddedEngine.validateRoute(endpoint,localOnly);if(EmbeddedEngine.ENDPOINT.equals(endpoint)){/* raw text, reasoning included: the chat shows reasoning as a "Thinking" step (ChatActivity) and the answer separately */java.util.function.Consumer<String> shown=!streaming||partial==null?null:partial;return EmbeddedEngine.forChat(EMBEDDED.chat(model,ChatPrompt.messages(system,history,prompt),shown));}
  if(model.trim().isEmpty())throw new IOException("Model name required");JSONArray messages=new JSONArray();if(system!=null&&!system.trim().isEmpty())messages.put(new JSONObject().put("role","system").put("content",system));for(PremiumCore.Turn t:history){messages.put(new JSONObject().put("role","user").put("content",t.user));messages.put(new JSONObject().put("role","assistant").put("content",ChatActivity.answer(t.reply)));}messages.put(new JSONObject().put("role","user").put("content",prompt));JSONObject body=new JSONObject().put("model",model).put("stream",streaming).put("messages",messages);
  if(!streaming){JSONObject choice=new JSONObject(ProviderTransport.post(endpoint,key,body.toString(),localOnly)).getJSONArray("choices").getJSONObject(0);CompletionGuard.requireComplete(choice.optString("finish_reason",""));return choice.getJSONObject("message").getString("content");}
  StringBuilder result=new StringBuilder();String[] finish={""};long[] last={0};boolean done=ProviderTransport.stream(endpoint,key,body.toString(),localOnly,data->{if(stopped.getAsBoolean())throw new java.io.InterruptedIOException("Stopped by you");try{JSONObject event=new JSONObject(data);if(event.has("error")){Object e=event.get("error");throw new IOException("Server stopped the answer: "+(e instanceof JSONObject?((JSONObject)e).optString("message","error"):String.valueOf(e)));}JSONArray choices=event.getJSONArray("choices");if(choices.length()==0)return;JSONObject choice=choices.getJSONObject(0),delta=choice.optJSONObject("delta");if(!choice.isNull("finish_reason"))finish[0]=choice.getString("finish_reason");if(delta!=null&&!delta.isNull("content")){result.append(delta.getString("content"));if(result.length()>PremiumCore.MAX_TEXT)throw new IOException("Chat response too large");long now=System.nanoTime();if(now-last[0]>100000000){last[0]=now;partial.accept(result.toString());}}}catch(JSONException e){throw new IOException("Invalid SSE response",e);}},stopped);/* PrivateLM 1.0.7 never sends finish_reason in a stream; a clean [DONE] (an interrupted answer sends an error event instead) means complete */if(finish[0].isEmpty()&&done&&result.length()>0)finish[0]="stop";CompletionGuard.requireComplete(finish[0]);return result.toString();
 }
}
