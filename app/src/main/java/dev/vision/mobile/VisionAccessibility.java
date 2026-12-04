package dev.vision.mobile;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.*;

/**
 * Accessibility driver for the testing engine when Shizuku is not available: reads the window the user sees (as a UI
 * Automator-style XML), taps and swipes with gestures, types into the focused field, presses Back/Home and takes
 * screenshots (Android 11+). It acts only when the Testing page calls it during a run; it never reads other screens on its
 * own and keeps nothing. The user turns it on in Android's Accessibility settings.
 */
public class VisionAccessibility extends AccessibilityService {
 private static volatile VisionAccessibility instance;
 static VisionAccessibility get(){return instance;}
 static boolean on(){return instance!=null;}
 volatile String lastWindowPackage="";
 @Override protected void onServiceConnected(){instance=this;}
 @Override public boolean onUnbind(android.content.Intent i){instance=null;return super.onUnbind(i);}
 @Override public void onDestroy(){instance=null;super.onDestroy();}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){if(e!=null&&e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED&&e.getPackageName()!=null)lastWindowPackage=e.getPackageName().toString();}
 @Override public void onInterrupt(){}

 /** The active window as UI Automator XML (same format the shell path produces), or null. */
 String dumpXml(){AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null)return null;StringBuilder b=new StringBuilder("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?><hierarchy rotation=\"0\">");node(b,root,0,0);return b.append("</hierarchy>").toString();}
 private void node(StringBuilder b,AccessibilityNodeInfo n,int index,int depth){if(n==null||depth>60)return;Rect r=new Rect();n.getBoundsInScreen(r);
  b.append("<node index=\"").append(index).append("\" text=\"").append(x(n.getText())).append("\" resource-id=\"").append(x(n.getViewIdResourceName())).append("\" class=\"").append(x(n.getClassName())).append("\" package=\"").append(x(n.getPackageName()))
   .append("\" content-desc=\"").append(x(n.getContentDescription())).append("\" hint=\"").append(Build.VERSION.SDK_INT>=26?x(n.getHintText()):"").append("\" checkable=\"").append(n.isCheckable()).append("\" checked=\"").append(n.isChecked()).append("\" clickable=\"").append(n.isClickable())
   .append("\" enabled=\"").append(n.isEnabled()).append("\" focusable=\"").append(n.isFocusable()).append("\" focused=\"").append(n.isFocused()).append("\" scrollable=\"").append(n.isScrollable()).append("\" long-clickable=\"").append(n.isLongClickable())
   .append("\" password=\"").append(n.isPassword()).append("\" selected=\"").append(n.isSelected()).append("\" bounds=\"[").append(r.left).append(',').append(r.top).append("][").append(r.right).append(',').append(r.bottom).append("]\">");
  for(int i=0;i<n.getChildCount();i++)node(b,n.getChild(i),i,depth+1);b.append("</node>");}
 private static String x(CharSequence s){if(s==null)return "";return s.toString().replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("\n","&#10;");}

 boolean tap(int x,int y)throws InterruptedException{Path p=new Path();p.moveTo(x,y);return gesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,60)).build());}
 boolean swipe(int x1,int y1,int x2,int y2,int ms)throws InterruptedException{Path p=new Path();p.moveTo(x1,y1);p.lineTo(x2,y2);return gesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,Math.max(50,ms))).build());}
 private boolean gesture(GestureDescription g)throws InterruptedException{CountDownLatch l=new CountDownLatch(1);boolean[] ok={false};
  boolean sent=dispatchGesture(g,new GestureResultCallback(){public void onCompleted(GestureDescription d){ok[0]=true;l.countDown();}public void onCancelled(GestureDescription d){l.countDown();}},null);if(!sent)return false;l.await(5,TimeUnit.SECONDS);return ok[0];}
 /** Types into the focused input field. */
 boolean type(String text){AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null)return false;AccessibilityNodeInfo f=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);if(f==null)return false;Bundle a=new Bundle();a.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text);return f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,a);}
 boolean global(int action){return performGlobalAction(action);}
 /** PNG screenshot (Android 11+), or null. */
 byte[] screenshot()throws InterruptedException{if(Build.VERSION.SDK_INT<30)return null;CountDownLatch l=new CountDownLatch(1);byte[][] out={null};
  takeScreenshot(Display.DEFAULT_DISPLAY,Executors.newSingleThreadExecutor(),new TakeScreenshotCallback(){public void onSuccess(ScreenshotResult s){try{Bitmap hw=Bitmap.wrapHardwareBuffer(s.getHardwareBuffer(),s.getColorSpace());if(hw!=null){Bitmap c=hw.copy(Bitmap.Config.ARGB_8888,false);ByteArrayOutputStream o=new ByteArrayOutputStream();c.compress(Bitmap.CompressFormat.PNG,90,o);out[0]=o.toByteArray();c.recycle();hw.recycle();}s.getHardwareBuffer().close();}finally{l.countDown();}}public void onFailure(int code){l.countDown();}});
  l.await(10,TimeUnit.SECONDS);return out[0];}
}
