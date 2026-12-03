package dev.vision.mobile;

import android.app.*;
import android.graphics.Bitmap;
import android.net.http.SslError;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Restricted local preview. Not a general-purpose browser or a hardened OS sandbox. */
final class WebPreview {
 private final WebView view; private final AlertDialog dialog; private final StringBuilder logs=new StringBuilder();
 private boolean closed;
 WebPreview(Activity activity,ProjectTools.Snapshot snapshot,String entry,boolean javascript,java.util.function.Consumer<String> finished)throws IOException{
  if(!ProjectTools.html(entry)||!snapshot.has(entry))throw new IOException("Choose an HTML entry included in scope");
  String host=UUID.randomUUID()+".preview.invalid";
  String start=ProjectTools.url(host,entry);
  view=new WebView(activity);WebSettings settings=view.getSettings();
  settings.setJavaScriptEnabled(javascript);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setAllowFileAccessFromFileURLs(false);settings.setAllowUniversalAccessFromFileURLs(false);settings.setBlockNetworkLoads(true);settings.setDomStorageEnabled(false);settings.setDatabaseEnabled(false);settings.setGeolocationEnabled(false);settings.setJavaScriptCanOpenWindowsAutomatically(false);settings.setSupportMultipleWindows(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
  CookieManager.getInstance().setAcceptThirdPartyCookies(view,false);
  String csp="default-src 'none'; script-src "+(javascript?"'self' 'unsafe-inline'":"'none'")+"; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'none'; media-src 'none'; frame-src 'none'; worker-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";
  Map<String,String> headers=new HashMap<>();headers.put("Content-Security-Policy",csp);headers.put("X-Content-Type-Options","nosniff");headers.put("Cache-Control","no-store");headers.put("Referrer-Policy","no-referrer");headers.put("Permissions-Policy","camera=(), microphone=(), geolocation=()");
  view.setWebViewClient(new WebViewClient(){
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){String p=ProjectTools.route(r.getUrl().toString(),host);InputStream data=p==null||!"GET".equals(r.getMethod())?null:snapshot.open(p);if(data==null){log("Blocked or missing resource: "+r.getUrl());return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",headers,new ByteArrayInputStream(new byte[0]));}String mime=ProjectTools.mime(p);return new WebResourceResponse(mime,mime.startsWith("text/")||mime.equals("application/json")?"UTF-8":null,200,"OK",headers,data);}
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){String p=ProjectTools.route(r.getUrl().toString(),host);boolean block=!r.isForMainFrame()||!"GET".equals(r.getMethod())||p==null||!ProjectTools.html(p)||!snapshot.has(p);if(block)log("Navigation blocked: "+r.getUrl());return block;}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();log("SSL request blocked");}
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){log("WebView error: "+e.getDescription());}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){log("Preview renderer exited");activity.runOnUiThread(()->close());return true;}
  });
  view.setWebChromeClient(new WebChromeClient(){@Override public boolean onConsoleMessage(ConsoleMessage m){log(m.messageLevel()+" line "+m.lineNumber()+": "+m.message());return true;}@Override public void onPermissionRequest(PermissionRequest r){r.deny();}@Override public void onGeolocationPermissionsShowPrompt(String origin,GeolocationPermissions.Callback callback){callback.invoke(origin,false,false);}@Override public boolean onShowFileChooser(WebView v,android.webkit.ValueCallback<android.net.Uri[]> cb,FileChooserParams p){cb.onReceiveValue(null);return true;}});
  view.setDownloadListener((url,ua,disposition,mime,size)->log("Download blocked"));
  LinearLayout layout=new LinearLayout(activity);layout.setOrientation(1);TextView banner=new TextView(activity);banner.setText("Local snapshot • JavaScript "+(javascript?"enabled":"disabled")+" • external resources blocked by preview policy");layout.addView(banner);layout.addView(view,new LinearLayout.LayoutParams(-1,Math.max(300,activity.getResources().getDisplayMetrics().heightPixels*2/3)));
  dialog=new AlertDialog.Builder(activity).setTitle("Website preview").setView(layout).setPositiveButton("Close",null).create();dialog.setOnDismissListener(d->{dispose();finished.accept(report());});dialog.show();view.loadUrl(start);
 }
 private synchronized void log(String s){if(logs.length()>=12000)return;String line=s.replace('\r',' ').replace('\n',' ');logs.append(line,0,Math.min(line.length(),Math.min(500,12000-logs.length()))).append('\n');}
 private synchronized String report(){return "Preview diagnostics (not a complete test)\n"+(logs.length()==0?"No console or resource errors captured.":logs.toString());}
 void close(){if(dialog.isShowing())dialog.dismiss();else dispose();}
 private void dispose(){if(closed)return;closed=true;view.stopLoading();android.view.ViewParent p=view.getParent();if(p instanceof android.view.ViewGroup)((android.view.ViewGroup)p).removeView(view);view.destroy();}
}
