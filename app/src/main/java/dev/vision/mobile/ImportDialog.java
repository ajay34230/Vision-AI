package dev.vision.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 04.01–04.04: dedicated import screen. Renders a {@link ModelImport.Session}: real copy progress, measured speed,
 * verification phase, expected/verified identity, and Cancel / Retry / Close. It holds no import logic itself.
 */
final class ImportDialog {
 private final AlertDialog dialog;
 private final TextView headline,detail;
 private final ProgressBar bar;
 private final Button cancel,retry,close;

 ImportDialog(Activity activity,java.util.function.Consumer<View> paint,Runnable onCancel,Runnable onRetry){this(activity,"Import model",paint,onCancel,onRetry);}
 ImportDialog(Activity activity,String title,java.util.function.Consumer<View> paint,Runnable onCancel,Runnable onRetry){
  float density=activity.getResources().getDisplayMetrics().density;
  int pad=Math.round(20*density),gap=Math.round(12*density),touch=Math.round(48*density);
  LinearLayout panel=new LinearLayout(activity);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(pad,gap,pad,gap);
  headline=new TextView(activity);headline.setTextSize(18);headline.setTag("heading");panel.addView(headline);
  bar=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);
  LinearLayout.LayoutParams barLp=new LinearLayout.LayoutParams(-1,-2);barLp.topMargin=gap;barLp.bottomMargin=gap;panel.addView(bar,barLp);
  detail=new TextView(activity);detail.setTextSize(13);detail.setTag("muted");detail.setTextIsSelectable(true);detail.setLineSpacing(2*density,1f);panel.addView(detail);
  LinearLayout actions=new LinearLayout(activity);actions.setOrientation(LinearLayout.HORIZONTAL);actions.setPadding(0,gap,0,0);
  cancel=button(activity,"Cancel",touch,false);retry=button(activity,"Retry",touch,true);close=button(activity,"Close",touch,false);
  for(Button b:new Button[]{cancel,retry,close}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMarginEnd(gap/2);actions.addView(b,lp);}
  panel.addView(actions);
  ScrollView scroll=new ScrollView(activity);scroll.addView(panel);
  dialog=new AlertDialog.Builder(activity).setTitle(title).setView(scroll).setCancelable(false).create();
  cancel.setOnClickListener(v->{cancel.setEnabled(false);cancel.setText("Cancelling…");onCancel.run();});
  retry.setOnClickListener(v->{dialog.dismiss();onRetry.run();});
  close.setOnClickListener(v->dialog.dismiss());
  paint.accept(scroll);
 }

 private static Button button(Activity a,String text,int minHeight,boolean primary){
  Button b=new Button(a);b.setText(text);b.setAllCaps(false);b.setMinHeight(minHeight);b.setMinimumHeight(minHeight);b.setTag(primary?"primary":"button");return b;
 }

 void show(ModelImport.Session session){dialog.show();render(session);}
 boolean showing(){return dialog.isShowing();}

 void render(ModelImport.Session s){
  headline.setText(s.headline());
  detail.setText(s.detail());
  int pct=s.percent();
  bar.setIndeterminate(pct<0&&s.canCancel());
  if(pct>=0)bar.setProgress(pct);
  boolean active=s.canCancel();
  cancel.setVisibility(active?View.VISIBLE:View.GONE);
  retry.setVisibility(s.canRetry()?View.VISIBLE:View.GONE);
  close.setVisibility(active?View.GONE:View.VISIBLE);
 }
}
