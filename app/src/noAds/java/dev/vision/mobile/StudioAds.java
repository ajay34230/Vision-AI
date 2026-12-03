package dev.vision.mobile;
import android.app.Activity;
import android.widget.FrameLayout;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
/** Default build has no advertising SDK or ad requests. */
final class StudioAds {
 StudioAds(Activity a,FrameLayout slot,BooleanSupplier eligible,Consumer<String> message){}
 boolean available(){return false;}
 void request(){}
 void privacy(){}
 void hide(){}
 void close(){}
}
