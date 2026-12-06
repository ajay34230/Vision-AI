package dev.vision.mobile;
import java.io.*;
/** Host evidence for on-device speech: HostAudioTest <models-dir> <threads> <out.wav> <text> */
public class HostAudioTest {
 public static void main(String[] a)throws Exception{long t0=System.currentTimeMillis();double s=AudioGen.speak(new File(a[0]),a[3],new File(a[2]),Integer.parseInt(a[1]),m->System.out.println(m),()->false);
  System.out.printf(java.util.Locale.ROOT,"%.1f s of audio in %.1f s; %d bytes%n",s,(System.currentTimeMillis()-t0)/1000.0,new File(a[2]).length());}
}
