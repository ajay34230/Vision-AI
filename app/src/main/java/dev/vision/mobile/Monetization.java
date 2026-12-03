package dev.vision.mobile;

import java.util.regex.Pattern;

/** Pure policy and generated-app configuration. No ad network, tracking or payment calls. */
final class Monetization {
 static final String TEST_APP="ca-app-pub-3940256099942544~3347511713";
 static final String TEST_BANNER="ca-app-pub-3940256099942544/9214589741";
 static final long COOLDOWN_MS=120_000, DISPLAY_MS=60_000;
 static final int SESSION_LIMIT=3;
 static boolean eligible(String page,boolean optedIn,boolean localOnly,boolean busy,boolean foreground,boolean online){
  return "Home".equals(page)&&optedIn&&!localOnly&&!busy&&foreground&&online;
 }
 static final class Gate {
  private int requests; private long last=-1;
  boolean reserve(long now,boolean eligible){
   if(!eligible||now<0||requests>=SESSION_LIMIT||(last>=0&&(now<last||now-last<COOLDOWN_MS)))return false;
   last=now;requests++;return true;
  }
  int requests(){return requests;}
 }
 private static final Pattern APP=Pattern.compile("ca-app-pub-[0-9]{16}~[0-9]{10}"), UNIT=Pattern.compile("ca-app-pub-[0-9]{16}/[0-9]{10}");
 static String guide(boolean ads,String app,String unit,boolean authorized){
  if(!ads)return "# Advertisement-free export\nDo not add an advertising SDK, ad permissions or ad placements. No publisher IDs or revenue-sharing obligation.\nThis is a configuration guide, not a source modification.\n";
  if(!authorized)throw new IllegalArgumentException("Confirm publisher ownership or authorization first");
  if(app==null||unit==null||!APP.matcher(app).matches()||!UNIT.matcher(unit).matches())throw new IllegalArgumentException("Enter valid AdMob app and banner unit IDs");
  if(!app.substring(0,27).equals(unit.substring(0,27)))throw new IllegalArgumentException("IDs must use the same publisher");
  if(app.startsWith("ca-app-pub-3940256099942544")||unit.startsWith("ca-app-pub-3940256099942544"))throw new IllegalArgumentException("Enter your own production IDs, not Google demo IDs");
  return "# Optional user-owned monetization guide\nPublisher app ID: "+app+"\nPublisher banner unit ID: "+unit+"\n\nDevelopment only: use Google sample app ID "+TEST_APP+" and banner ID "+TEST_BANNER+". Never generate live ad traffic during development.\nBefore production: register and verify the app, configure UMP privacy messages and privacy options, review consent and Data safety disclosures, and obtain app readiness approval. Use real ads only after publisher approval.\nPlace ads visibly away from buttons, private chats and editors. No auto-clicks, hidden ads, forced impressions or rewards for clicks. Do not share prompts, source or secrets with the ad SDK.\nThe developer owns the account and receives its revenue directly. No Vision publisher ID or revenue-sharing code is injected.\nThis guide is not an SDK integration; review and implement it separately.\nhttps://developers.google.com/admob/android/quick-start\nhttps://developers.google.com/admob/android/privacy\n";
 }
}
