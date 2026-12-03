package dev.vision.mobile;
import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;
import com.google.android.gms.ads.*;
import com.google.android.ump.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Debug-only demo banner. All public calls and view state are on the UI thread. */
final class StudioAds {
 private final Activity activity; private final FrameLayout slot; private final BooleanSupplier eligible; private final Consumer<String> message;
 private final Handler handler=new Handler(Looper.getMainLooper()); private final Monetization.Gate gate=new Monetization.Gate();
 private final ConsentInformation consent; private AdView banner; private int epoch; private boolean pending,closed,initialized,initializing; private long deadline;
 StudioAds(Activity a,FrameLayout slot,BooleanSupplier eligible,Consumer<String> message){this.activity=a;this.slot=slot;this.eligible=eligible;this.message=message;consent=UserMessagingPlatform.getConsentInformation(a);}
 boolean available(){return true;}
 private boolean valid(int id){return !closed&&id==epoch&&!activity.isFinishing()&&!activity.isDestroyed()&&eligible.getAsBoolean();}
 void request(){
  if(closed||pending||banner!=null||initializing)return;
  if(!gate.reserve(SystemClock.elapsedRealtime(),eligible.getAsBoolean())){message.accept("Demo unavailable: check online mode or wait two minutes (maximum three requests per screen session).");return;}
  pending=true;int id=++epoch;message.accept("Checking ad privacy settings…");
  ConsentRequestParameters params=new ConsentRequestParameters.Builder().build();
  consent.requestConsentInfoUpdate(activity,params,()->{
   if(!valid(id)){if(id==epoch)hide();return;}
   UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity,error->{
    if(!valid(id)){if(id==epoch)hide();return;}
    if(error!=null||!consent.canRequestAds()){fail(id,"Consent not available; no demo ad requested.");return;}
    startSdk(id);
   });
  },error->fail(id,"Privacy check failed; no demo ad requested."));
 }
 private void startSdk(int id){
  if(initialized){load(id);return;}
  initializing=true;
  new Thread(()->{try{MobileAds.initialize(activity.getApplicationContext(),status->handler.post(()->{initializing=false;initialized=true;if(valid(id))load(id);else if(id==epoch)hide();}));}catch(RuntimeException ex){handler.post(()->{initializing=false;fail(id,"Ad SDK initialization failed.");});}},"vision-demo-ads").start();
 }
 private void load(int id){
  if(!valid(id)||!consent.canRequestAds()){if(id==epoch)hide();return;}
  float density=activity.getResources().getDisplayMetrics().density;
  int width=(int)(slot.getWidth()/density);if(width<320){fail(id,"Demo slot requires at least 320 dp of space.");return;}
  banner=new AdView(activity);banner.setAdUnitId(Monetization.TEST_BANNER);banner.setAdSize(AdSize.BANNER);
  banner.setAdListener(new AdListener(){@Override public void onAdLoaded(){if(!valid(id)){if(id==epoch)hide();return;}pending=false;message.accept("Google demo advertisement. No revenue is earned.");} @Override public void onAdFailedToLoad(LoadAdError error){fail(id,"Demo advertisement unavailable.");}});
  slot.removeAllViews();slot.addView(banner,new FrameLayout.LayoutParams(-2,-2,android.view.Gravity.CENTER));
  deadline=SystemClock.elapsedRealtime()+Monetization.DISPLAY_MS;handler.postDelayed(guard,500);banner.loadAd(new AdRequest.Builder().build());
 }
 private final Runnable guard=new Runnable(){public void run(){if(banner==null)return;if(!eligible.getAsBoolean()||SystemClock.elapsedRealtime()>=deadline){hide();return;}handler.postDelayed(this,500);}};
 private void fail(int id,String text){if(id!=epoch||closed)return;hide();message.accept(text);}
 void privacy(){if(closed||!eligible.getAsBoolean())return;hide();if(consent.getPrivacyOptionsRequirementStatus()==ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED){UserMessagingPlatform.showPrivacyOptionsForm(activity,error->{if(error!=null&&!closed)message.accept("Privacy options unavailable.");});}else message.accept("Privacy options are not currently required/available; request a demo to check consent.");}
 void hide(){epoch++;pending=false;handler.removeCallbacks(guard);if(banner!=null){slot.removeView(banner);banner.destroy();banner=null;}}
 void close(){closed=true;hide();handler.removeCallbacksAndMessages(null);}
}
