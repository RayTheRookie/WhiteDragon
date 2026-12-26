package com.peachice.whitedragon;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

/**
 * Chat-history-only extension of the original compact art.
 * A 640x256 image remains proportionally scaled at its original width ratio;
 * only the two-source-pixel decoration-free band between the caps expands.
 * Never use this for anchored desktop bubbles or scene panels.
 */
final class LongBubbleArt {
    static final int SOURCE_W=640,SOURCE_H=256,BAND=2;
    private LongBubbleArt(){}
    static int seam(int skin){
        switch(skin){case 1:return 190;case 3:return 60;case 4:return 160;case 5:return 195;default:return -1;}
    }
    static boolean stretches(int skin,float width,float height){
        return seam(skin)>=0&&width>0&&height>naturalHeight(width)+1;
    }
    static float naturalHeight(float width){return width*SOURCE_H/SOURCE_W;}
    static int height(int skin,int width,int measured,float insetY){
        int compact=(int)Math.ceil((measured+4)/(1-2*insetY));
        if(!stretches(skin,width,compact))return compact;
        return Math.max((int)Math.ceil(naturalHeight(width)),measured+2*padding(width,insetY));
    }
    static int padding(int width,float insetY){
        return (int)Math.ceil(naturalHeight(width)*insetY)+2;
    }
    static boolean draw(Canvas canvas,Bitmap bitmap,int skin,RectF bounds,Paint paint){
        float w=bounds.width(),h=bounds.height();
        if(!stretches(skin,w,h))return false;
        int y=seam(skin);
        float scale=w/SOURCE_W;
        float top=bounds.top+y*scale,bottom=bounds.bottom-(SOURCE_H-y-BAND)*scale;
        paint.setShader(null);paint.setAlpha(255);paint.setStyle(Paint.Style.FILL);paint.setFilterBitmap(true);
        canvas.drawBitmap(bitmap,new Rect(0,0,SOURCE_W,y),new RectF(bounds.left,bounds.top,bounds.right,top),paint);
        canvas.drawBitmap(bitmap,new Rect(0,y,SOURCE_W,y+BAND),new RectF(bounds.left,top,bounds.right,bottom),paint);
        canvas.drawBitmap(bitmap,new Rect(0,y+BAND,SOURCE_W,SOURCE_H),new RectF(bounds.left,bottom,bounds.right,bounds.bottom),paint);
        return true;
    }
}
