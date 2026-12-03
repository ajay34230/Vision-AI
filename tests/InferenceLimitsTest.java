package dev.vision.mobile;

import java.nio.file.*;
import java.util.regex.*;

/** 05.16: Java and native code must enforce identical inference limits. */
public class InferenceLimitsTest {
 public static void main(String[] args)throws Exception{
  String cpp=new String(Files.readAllBytes(Paths.get("app/src/main/cpp/vision_llama.cpp")));
  Matcher m=Pattern.compile("if\\(context<(\\d+)\\|\\|context>(\\d+)\\|\\|limit<(\\d+)\\|\\|limit>(\\d+)\\|\\|limit>=context\\|\\|threads<(\\d+)\\|\\|threads>(\\d+)\\)").matcher(cpp);
  if(!m.find())throw new AssertionError("native limit check not found in vision_llama.cpp");
  int[] nat=new int[6];for(int i=0;i<6;i++)nat[i]=Integer.parseInt(m.group(i+1));
  int[] java={EmbeddedEngine.MIN_CONTEXT,EmbeddedEngine.MAX_CONTEXT,EmbeddedEngine.MIN_OUTPUT,EmbeddedEngine.MAX_OUTPUT,EmbeddedEngine.MIN_THREADS,EmbeddedEngine.MAX_THREADS};
  for(int i=0;i<6;i++)if(nat[i]!=java[i])throw new AssertionError("limit "+i+": native "+nat[i]+" != Java "+java[i]);
  int checks=6;
  if(EmbeddedEngine.invalidLimits(EmbeddedEngine.DEFAULT_CONTEXT,EmbeddedEngine.DEFAULT_OUTPUT,EmbeddedEngine.DEFAULT_THREADS)!=null)throw new AssertionError("defaults invalid");checks++;
  if(EmbeddedEngine.invalidLimits(512,512,1)==null)throw new AssertionError("output must be < context");checks++;
  if(EmbeddedEngine.invalidLimits(8193,32,1)==null||EmbeddedEngine.invalidLimits(8192,32,9)==null||EmbeddedEngine.invalidLimits(8192,31,1)==null)throw new AssertionError("bounds");checks++;
  if(EmbeddedEngine.invalidLimits(8192,2048,8)!=null||EmbeddedEngine.invalidLimits(512,32,1)!=null)throw new AssertionError("edges valid");checks++;
  System.out.println("InferenceLimitsTest passed "+checks+" checks");
 }
}
