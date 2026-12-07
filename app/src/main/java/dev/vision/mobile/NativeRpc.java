package dev.vision.mobile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Cluster worker entry (Mode 4): serves ggml-rpc, protocol 7.0.0 (the llama.cpp b11157 engine, as in PrivateLM
 * 1.0.7-cluster). {@link #serve} blocks for the life of the process and cannot be stopped from inside, because the
 * engine has no stop call: it is called only from {@link ClusterWorkerService}, which runs in its own Android process
 * (":cluster") and stops the worker by ending that process. The RPC protocol has no authentication or encryption, so the
 * engine listens on loopback only and {@link RpcGate} is the only thing that listens on the network.
 */
final class NativeRpc {
 private NativeRpc(){}
 private static final boolean AVAILABLE;
 static{boolean ok;try{System.loadLibrary("vision_llama");ok=true;}catch(LinkageError e){ok=false;}AVAILABLE=ok;}
 static boolean available(){return AVAILABLE;}
 /** Blocks. {@code endpoint} is "127.0.0.1:port". */
 static void serve(String endpoint,int threads)throws IOException{if(!AVAILABLE)throw new IOException("Native engine not included in this build");if(!endpoint.startsWith("127.0.0.1:"))throw new IOException("The worker engine may only listen on loopback");nServe(endpoint.getBytes(StandardCharsets.UTF_8),threads);}
 /** Protocol of the compiled engine as major*10000+minor*100+patch (7.0.0 = 70000), or -1 when the engine is missing. */
 static int protocol(){return AVAILABLE?nProtocol():-1;}
 private static native void nServe(byte[] endpoint,int threads)throws IOException;
 private static native int nProtocol();
}
