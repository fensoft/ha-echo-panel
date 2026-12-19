package com.fensoft.echopanel;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.Gravity;
import android.widget.*;

/** Labeled toolbar actions with local line icons and native touch feedback. */
final class ToolbarStyle {
 static final int APPS=0,VOICE=1,HOME=2,SETTINGS=3,BACK=4,SAVE=5;
 static final int BACKGROUND=Color.rgb(20,35,44),TEXT=Color.rgb(234,244,246),ACCENT=Color.rgb(133,222,215);
 private static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
 static Button add(LinearLayout parent,String text,int icon,Runnable action){
  Context c=parent.getContext();Button button=new Button(c);button.setText(text);button.setAllCaps(false);
  int color=icon==SAVE?ACCENT:TEXT;button.setTextColor(color);button.setTextSize(15);
  button.setGravity(Gravity.CENTER);button.setSingleLine(true);button.setMinWidth(0);button.setMinimumWidth(0);
  button.setMinHeight(dp(c,48));button.setPadding(dp(c,12),0,dp(c,12),0);
  GradientDrawable base=new GradientDrawable();base.setColor(Color.TRANSPARENT);base.setCornerRadius(dp(c,6));
  GradientDrawable mask=new GradientDrawable();mask.setColor(Color.WHITE);mask.setCornerRadius(dp(c,6));
  button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3385ded7),base,mask));
  Drawable graphic=new Icon(icon,color);graphic.setBounds(0,0,dp(c,22),dp(c,22));
  button.setCompoundDrawablesRelative(graphic,null,null,null);button.setCompoundDrawablePadding(dp(c,8));
  if(icon==SAVE)button.setTypeface(null,Typeface.BOLD);
  parent.addView(button,new LinearLayout.LayoutParams(-2,dp(c,48)));button.setOnClickListener(v->action.run());return button;
 }
 private static final class Icon extends Drawable {
  private final int kind;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  Icon(int kind,int color){this.kind=kind;paint.setColor(color);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.8f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);}
  private void line(Canvas c,float...xy){Path p=new Path();p.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);c.drawPath(p,paint);}
  @Override public void draw(Canvas c){
   c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/24f,getBounds().height()/24f);
   switch(kind){
    case APPS:for(int x:new int[]{3,15})for(int y:new int[]{3,15})c.drawRoundRect(x,y,x+6,y+6,1,1,paint);break;
    case VOICE:c.drawRoundRect(9,2,15,15,3,3,paint);c.drawArc(5,5,19,19,0,180,false,paint);line(c,12,19,12,22);line(c,8,22,16,22);break;
    case HOME:line(c,3,11,12,3,21,11);line(c,5,10,5,21,19,21,19,10);line(c,9,21,9,14,15,14,15,21);break;
    case SETTINGS:line(c,3,6,6,6);line(c,12,6,21,6);c.drawCircle(9,6,3,paint);line(c,3,18,12,18);line(c,18,18,21,18);c.drawCircle(15,18,3,paint);break;
    case BACK:line(c,13,5,6,12,13,19);line(c,6,12,21,12);break;
    case SAVE:line(c,4,12,9,17,20,6);break;
   }
   c.restore();
  }
  @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
  @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
  @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
}
