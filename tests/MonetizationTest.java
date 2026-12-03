package dev.vision.mobile;
final class MonetizationTest {
 static int count;
 static void ok(boolean condition,String why){if(!condition)throw new AssertionError(why);count++;}
 static void reject(Runnable f){try{f.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException expected){count++;}}
 public static void main(String[] args){
  ok(Monetization.eligible("Home",true,false,false,true,true),"valid placement");
  for(String page:StudioUi.PAGES)if(!page.equals("Home"))ok(!Monetization.eligible(page,true,false,false,true,true),"exclude "+page);
  ok(!Monetization.eligible("Home",false,false,false,true,true),"opt out");ok(!Monetization.eligible("Home",true,true,false,true,true),"offline mode");ok(!Monetization.eligible("Home",true,false,true,true,true),"busy");ok(!Monetization.eligible("Home",true,false,false,false,true),"background");ok(!Monetization.eligible("Home",true,false,false,true,false),"no connection");
  Monetization.Gate gate=new Monetization.Gate();ok(!gate.reserve(0,false),"ineligible");ok(!gate.reserve(-1,true),"negative time");ok(gate.requests()==0,"no consumed request");ok(gate.reserve(0,true),"first");ok(!gate.reserve(119999,true),"cooldown");ok(gate.reserve(120000,true),"second");ok(!gate.reserve(100,true),"backwards");ok(gate.reserve(240000,true),"third");ok(!gate.reserve(360000,true),"limit");ok(gate.requests()==3,"count");
  String app="ca-app-pub-1234567890123456~1234567890",unit="ca-app-pub-1234567890123456/0123456789";
  ok(Monetization.guide(false,null,null,false).contains("Advertisement-free"),"no ads default");String guide=Monetization.guide(true,app,unit,true);ok(guide.contains(app)&&guide.contains(unit),"own IDs");ok(guide.contains(Monetization.TEST_BANNER),"test ID");ok(guide.contains("No Vision publisher ID"),"no hidden revenue sharing");
  reject(()->Monetization.guide(true,app,unit,false));reject(()->Monetization.guide(true,null,unit,true));reject(()->Monetization.guide(true,app,unit+"\n<xml>",true));reject(()->Monetization.guide(true,app,unit.replace("1234567890123456","1234567890123457"),true));reject(()->Monetization.guide(true,Monetization.TEST_APP,Monetization.TEST_BANNER,true));reject(()->Monetization.guide(true,unit,app,true));
  System.out.println("MonetizationTest: "+count+" checks passed (no SDK or live ads)");
 }
}
