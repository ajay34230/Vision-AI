package dev.vision.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Runs one validated command on the device with shell (ADB) privileges, as an argument list — never through a shell, so
 * no pipes, redirections or substitutions exist. Implemented over Shizuku on the phone; host tests use a fake device.
 */
interface DeviceShell {
 final class Result{
  final int code;final byte[] out;final String err;final boolean timedOut;final long millis;
  Result(int code,byte[] out,String err,boolean timedOut,long millis){this.code=code;this.out=out==null?new byte[0]:out;this.err=err==null?"":err;this.timedOut=timedOut;this.millis=millis;}
  String text(){return new String(out,StandardCharsets.UTF_8);}
  boolean ok(){return code==0&&!timedOut;}
  String brief(){String t=(text()+(err.isEmpty()?"":"\n"+err)).trim();return t.length()>400?t.substring(0,400)+"…":t;}
 }
 /** Runs {@code argv} (already validated by {@link ShellPolicy}); {@code stdin} may be null. Throws only when the shell itself is unavailable. */
 Result run(List<String> argv,InputStream stdin,long timeoutMs)throws IOException;
 /** False when logs, installs, process and performance data are unavailable (accessibility-only mode). */
 default boolean fullAccess(){return true;}
 /** Short description for the dashboard, e.g. "Shizuku (shell, uid 2000)". */
 String name();
}
