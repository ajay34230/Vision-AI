package dev.vision.mobile;
import java.util.*;
/** External applications, not interchangeable LLM weights. No silent installs. */
final class AgentDirectory {
 static final class Entry {
  final String name,platform,link,description,requirements;
  Entry(String n,String p,String l,String d,String r){name=n;platform=p;link=l;description=d;requirements=r;}
 }
 static final List<Entry> ALL=Collections.unmodifiableList(Arrays.asList(
  new Entry("PolyDev","Android","https://play.google.com/store/apps/details?id=com.xapi.polydev","Mobile IDE, AI agent, Linux terminal; model provider or local server.","Android device compatible with Google Play; local runtime/storage vary; no published fixed RAM minimum verified."),
  new Entry("AndCode","Android","https://f-droid.org/en/packages/com.yugahashimoto.andcode/","Native GUI for coding agents; local or remote runtime.","Compatible Android device; provider/account as required; local runtime requires extra RAM/storage; minimum unverified."),
  new Entry("PocketCode","Android","https://github.com/M1ssbe4r/PocketCode","Development-stage local coding/build workspace; source repository, not guaranteed APK.","Android device; local toolchain storage; model provider; fixed device minimum unverified."),
  new Entry("OpenCode for Android","Android","https://tixyq.github.io/opencode-android/","Unofficial Android port; external APK and terminal runtime.","Compatible Android device; terminal runtime storage and supported model provider; fixed minimum unverified."),
  new Entry("AndroPI","Android","https://github.com/imtaqin/andropi","Mobile coding agent and development environment.","Compatible Android device; provider and local runtime storage; fixed minimum unverified."),
  new Entry("CodeAssist","Android","https://github.com/tyron12233/CodeAssist","Android IDE and build tool; external project.","Compatible Android device; JDK/SDK and Gradle storage; fixed device minimum unverified."),
  new Entry("Replit Agent","Android / iPad","https://replit.com/mobile","Cloud development environment; provider handles compute.","Compatible Android/iPadOS app or browser, internet and account; plan/credits may apply; no local model RAM requirement."),
  new Entry("Kestrel","iOS (iPad support unverified)","https://kestrel.bot/","Mobile web development IDE with AI and remote builds.","Compatible iOS device, internet and account as needed; confirm iPad compatibility in store; minimum unverified."),
  new Entry("NimoteCode","Android / iOS (check iPad listing)","https://github.com/mobiledevloperlab/NimoteCode","Mobile IDE, SSH and local/remote coding agents; store links on project page.","Compatible device; SSH host for remote tools; local tools need extra storage; fixed minimum unverified.")
 ));
}
