package com.peachice.whitedragon;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

/** Edge continuation fills leftover viewport WITHOUT cropping artwork or interactive coordinates. */
final class SceneBleed {
    private static final java.util.WeakHashMap<Bitmap,Bitmap> ambient=new java.util.WeakHashMap<>();
    static void draw(Canvas c,Bitmap img,Paint p,int width,int height,float l,float t,float w,float h) {
        if(img==null)return;
        if(l<.5f&&t<.5f&&l+w>width-.5f&&t+h>height-.5f)return;
        // Downsample the source to a soft ambient wash. This avoids long, conspicuous
        // stripes when an unusually tall viewport still has room above/below the original art.
        Bitmap wash=ambient.get(img);
        if(wash==null){wash=Bitmap.createScaledBitmap(img,12,12,true);ambient.put(img,wash);}
        p.setColor(0xffffffff);p.setStyle(Paint.Style.FILL);p.setFilterBitmap(true);
        c.drawBitmap(wash,null,new RectF(0,0,width,height),p);
    }
}