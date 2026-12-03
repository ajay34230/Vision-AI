package dev.vision.mobile;
import java.io.IOException;
/** Fail closed for incomplete, filtered or unsupported provider responses. */
public final class CompletionGuard {
 private CompletionGuard(){}
 public static void requireComplete(String reason)throws IOException{
  if(!"stop".equals(reason))throw new IOException("Provider response is incomplete or unsupported (expected finish_reason=stop)");
 }
}
