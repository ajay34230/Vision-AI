package dev.vision.mobile;
import android.content.Context;import android.graphics.*;import android.text.*;import android.text.style.ForegroundColorSpan;import android.widget.EditText;import java.util.regex.*;
/** Lightweight editor; highlights are display-only and never change source text. */
final class CodeEditor extends EditText {
 private final Paint gutter=new Paint(Paint.ANTI_ALIAS_FLAG);private final Runnable colorize=()->highlight();private boolean dark=true;private int muted=0xffa7b6ca;private int field=0xff101827;
 private static final class TokenSpan extends ForegroundColorSpan {TokenSpan(int c){super(c);}}
 /** 09.07/09.08: undo/redo of real text changes and auto-indent after a typed newline. */
 EditHistory history=new EditHistory();
 /** 09.05: each tab keeps its own undo history. */
 void useHistory(EditHistory h){history=h==null?new EditHistory():h;}private boolean applying;private String removedText="";private int pendingIndent=-1;
 CodeEditor(Context c){super(c);addTextChangedListener(new TextWatcher(){
  public void beforeTextChanged(CharSequence s,int a,int b,int d){if(!applying)removedText=s.subSequence(a,a+b).toString();}
  public void onTextChanged(CharSequence s,int a,int b,int d){removeCallbacks(colorize);postDelayed(colorize,180);if(applying)return;String ins=s.subSequence(a,a+d).toString();history.record(a,removedText,ins,android.os.SystemClock.uptimeMillis());if(ins.equals("\n"))pendingIndent=a;}
  public void afterTextChanged(Editable e){if(pendingIndent<0)return;int at=pendingIndent;pendingIndent=-1;if(at>=e.length()||e.charAt(at)!='\n')return;String ind=EditHistory.indentAfter(e,at);if(!ind.isEmpty())e.insert(at+1,ind);}});}
 void resetHistory(){history.clear();}
 boolean undoEdit(){EditHistory.Edit x=history.undo();if(x==null)return false;return apply(x.start,x.start+x.inserted.length(),x.removed);}
 boolean redoEdit(){EditHistory.Edit x=history.redo();if(x==null)return false;return apply(x.start,x.start+x.removed.length(),x.inserted);}
 private boolean apply(int a,int b,String t){Editable e=getText();if(e==null||a<0||b>e.length()||a>b){history.clear();return false;}applying=true;try{e.replace(a,b,t);setSelection(Math.min(a+t.length(),e.length()));}finally{applying=false;}return true;}
 void palette(boolean dark,int muted){this.dark=dark;this.muted=muted;this.field=dark?0xff101827:0xfff7f9fc;highlight();invalidate();}
 private void highlight(){Editable e=getText();if(e==null)return;for(TokenSpan s:e.getSpans(0,e.length(),TokenSpan.class))e.removeSpan(s);if(e.length()>100000)return;int[] colors=dark?new int[]{0xffa0b1a5,0xffe9c48a,0xffc8a9ff,0xff87d9cb}:new int[]{0xff526957,0xff8a4811,0xff6840a0,0xff176b62};Matcher m=PremiumCore.TOKENS.matcher(e.toString());int count=0;while(m.find()&&count++<6000)e.setSpan(new TokenSpan(colors[PremiumCore.tokenType(m.group())]),m.start(),m.end(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
 @Override protected void onDraw(Canvas c){super.onDraw(c);Layout l=getLayout();if(l==null)return;gutter.setColor(field);c.drawRect(getScrollX()+2,getScrollY()+2,getScrollX()+getPaddingLeft()-2,getScrollY()+getHeight()-2,gutter);gutter.setColor(muted);gutter.setTextSize(getTextSize()*.78f);gutter.setTypeface(Typeface.MONOSPACE);gutter.setTextAlign(Paint.Align.RIGHT);int first=l.getLineForVertical(Math.max(0,getScrollY()-getTotalPaddingTop()));int last=l.getLineForVertical(getScrollY()+getHeight());for(int i=first;i<=last&&i<l.getLineCount();i++)c.drawText(Integer.toString(i+1),getScrollX()+getPaddingLeft()-8*getResources().getDisplayMetrics().density,getTotalPaddingTop()+l.getLineBaseline(i),gutter);}
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();post(colorize);}
 @Override protected void onDetachedFromWindow(){removeCallbacks(colorize);super.onDetachedFromWindow();}
}
