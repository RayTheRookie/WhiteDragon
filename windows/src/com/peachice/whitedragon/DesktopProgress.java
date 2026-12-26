package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import android.view.View;
final class DesktopProgress extends View{
 private final int value,hue;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 DesktopProgress(Context c,int value,int hue){super(c);this.value=CareModel.clamp(value);this.hue=hue;}
 @Override protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();p.setColor(0xffebe7f0);c.drawRoundRect(0,0,w,h,h/2,h/2,p);if(value>0){p.setColor(hue);c.drawRoundRect(0,0,w*value/100f,h,h/2,h/2,p);}}
}
