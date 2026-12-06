package dev.vision.mobile;
import java.io.*;import java.nio.*;import java.util.*;import java.util.regex.*;
/**
 * On-device speech generation: OuteTTS 0.3 (500M, text to audio codes) and WavTokenizer (codes to sound) on the same
 * llama.cpp engine as chat. Both are memory-mapped: the weights stay in storage and the system pages them in as needed
 * and drops them under memory pressure, and the two models are never resident together.
 */
final class AudioGen {
 private AudioGen(){}
 static final ModelCatalog.Entry TTS=new ModelCatalog.Entry("OuteTTS-0.3-500M-Speech-GGUF","outetts-0.3-500m-q4_k_m.gguf",
  "https://huggingface.co/OuteAI/OuteTTS-0.3-500M-GGUF",
  "https://huggingface.co/OuteAI/OuteTTS-0.3-500M-GGUF/resolve/ae0577d4386cfb6f442a610a1ec5f2a27d935fc4/OuteTTS-0.3-500M-Q4_K_M.gguf",
  403_406_592L,3*ModelCatalog.GIB,ModelCatalog.GIB,"b53906ffb95c7d7f14c658fd342e036c1f41bf3ff57eb79a9edb412d424d0129","CC-BY-SA-4.0","Q4_K_M");
 static final ModelCatalog.Entry VOCODER=new ModelCatalog.Entry("WavTokenizer-Large-75-Vocoder-GGUF","wavtokenizer-large-75-f16.gguf",
  "https://huggingface.co/ggml-org/WavTokenizer",
  "https://huggingface.co/ggml-org/WavTokenizer/resolve/0c97fdc098158ec9bf4e703cd5f81a5aa20520e6/WavTokenizer-Large-75-F16.gguf",
  130_186_688L,3*ModelCatalog.GIB,ModelCatalog.GIB,"2356baa8631cc2995ea3465196a017a2733600d849a91180c0f97fa7fb375bbe","MIT","F16");
 static List<ModelCatalog.Entry> entries(){return Arrays.asList(TTS,VOCODER);}
 static final int MAX_TEXT=2000,CHUNK=160,RATE=24000,TRIES=3;

 /** Readable reason the text cannot be spoken, or null. */
 static String validate(String text){if(text==null||text.trim().isEmpty())return "Type what should be spoken";if(text.length()>MAX_TEXT)return "Keep speech under "+MAX_TEXT+" characters";if(!text.matches("(?s).*[\\p{L}\\p{N}].*"))return "Nothing to say: use letters or numbers";return null;}
 /** Sentence-sized pieces (the model is reliable for about 20 seconds at a time). */
 static List<String> chunks(String text){List<String> out=new ArrayList<>();StringBuilder cur=new StringBuilder();
  for(String s:text.trim().split("(?<=[.!?;:])\\s+|\\n+")){s=s.trim();if(s.isEmpty())continue;
   while(s.length()>CHUNK){int cut=s.lastIndexOf(' ',CHUNK);if(cut<40)cut=CHUNK;flush(out,cur);out.add(s.substring(0,cut).trim());s=s.substring(cut).trim();}
   if(cur.length()+s.length()+1>CHUNK)flush(out,cur);if(cur.length()>0)cur.append(' ');cur.append(s);}
  flush(out,cur);return out;}
 private static void flush(List<String> out,StringBuilder cur){if(cur.length()>0){out.add(cur.toString());cur.setLength(0);}}
 /** Audio-code budget for a piece: about 75 codes a second, generous for slow speech. */
 static int maxCodes(String piece){int words=piece.trim().split("\\s+").length;return Math.min(4000,words*70+150);}
 /** Joins 16-bit mono WAVs with a short pause between them. */
 static void join(List<File> parts,File out,double pauseSeconds)throws IOException{ByteArrayOutputStream pcm=new ByteArrayOutputStream();byte[] gap=new byte[(int)(RATE*pauseSeconds)*2];
  for(int i=0;i<parts.size();i++){byte[] w=java.nio.file.Files.readAllBytes(parts.get(i).toPath());if(w.length<44)throw new IOException("Broken audio part");pcm.write(w,44,w.length-44);if(i+1<parts.size())pcm.write(gap);}
  writeWav(out,pcm.toByteArray());}
 static void writeWav(File out,byte[] pcm)throws IOException{ByteBuffer h=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);h.put("RIFF".getBytes("US-ASCII")).putInt(36+pcm.length).put("WAVE".getBytes("US-ASCII")).put("fmt ".getBytes("US-ASCII")).putInt(16).putShort((short)1).putShort((short)1).putInt(RATE).putInt(RATE*2).putShort((short)2).putShort((short)16).put("data".getBytes("US-ASCII")).putInt(pcm.length);
  try(OutputStream o=new FileOutputStream(out)){o.write(h.array());o.write(pcm);}}

 interface Progress{void step(String s);}
 /** Speaks the text into {@code out}, piece by piece; returns the seconds of audio. */
 static double speak(File modelDir,String text,File out,int threads,Progress p,java.util.function.BooleanSupplier stop)throws IOException{String bad=validate(text);if(bad!=null)throw new IOException(bad);
  File ttc=new File(modelDir,TTS.file),cts=new File(modelDir,VOCODER.file);if(!ttc.isFile()||!cts.isFile())throw new IOException("Download the speech model and vocoder first (Models › Audio)");
  List<String> pieces=chunks(text);List<File> parts=new ArrayList<>();double secs=0;File tmp=new File(out.getParentFile(),out.getName()+".parts");tmp.mkdirs();
  try{for(int i=0;i<pieces.size();i++){if(stop.getAsBoolean())throw new IOException("Stopped");p.step("🔊 Speaking part "+(i+1)+" of "+pieces.size());File f=new File(tmp,i+".wav");
    double[] r=null;for(int t=0;t<TRIES;t++){if(stop.getAsBoolean())throw new IOException("Stopped");/* the model sometimes stops before the last words: try again with another seed */
     double[] got=NativeTts.speak(ttc,cts,pieces.get(i),f,threads,maxCodes(pieces.get(i)),new Random().nextInt(1<<30));if(r==null||got[2]<r[2]){r=got;java.nio.file.Files.copy(f.toPath(),new File(tmp,i+".best").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
     if(System.getProperty("ttsdebug")!=null)p.step("  codes "+(int)got[0]+", "+got[1]+" s, unspoken "+(int)got[2]);if(got[2]==0)break;p.step("🔊 Part "+(i+1)+" stopped "+(int)got[2]+" word"+(got[2]==1?"":"s")+" early; trying again");}
    java.nio.file.Files.move(new File(tmp,i+".best").toPath(),f.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);secs+=r[1];parts.add(f);}
   if(parts.size()==1){if(!parts.get(0).renameTo(out))join(parts,out,0);}else join(parts,out,0.25);}
  finally{File[] l=tmp.listFiles();if(l!=null)for(File f:l)f.delete();tmp.delete();}
  return secs;}
}
