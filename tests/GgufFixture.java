package dev.vision.mobile;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;

/** Builds minimal but well-formed GGUF v3 headers for tests. */
final class GgufFixture {
 static byte[] header(String arch,int extraKv){
  try{ByteArrayOutputStream o=new ByteArrayOutputStream();
   o.write(new byte[]{'G','G','U','F'});o.write(le(4,3));o.write(le(8,0));o.write(le(8,1+extraKv));
   for(int i=0;i<extraKv;i++){str(o,"test.array"+i);o.write(le(4,9));o.write(le(4,4));o.write(le(8,3));o.write(le(4,1));o.write(le(4,2));o.write(le(4,3));} // u32 array
   if(arch!=null){str(o,"general.architecture");o.write(le(4,8));str(o,arch);}else{str(o,"general.name");o.write(le(4,8));str(o,"x");}
   return o.toByteArray();}catch(IOException e){throw new UncheckedIOException(e);}
 }
 static void str(OutputStream o,String s)throws IOException{byte[] b=s.getBytes(StandardCharsets.UTF_8);o.write(le(8,b.length));o.write(b);}
 static byte[] le(int n,long v){ByteBuffer b=ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN);if(n==4)b.putInt((int)v);else b.putLong(v);return b.array();}
}
