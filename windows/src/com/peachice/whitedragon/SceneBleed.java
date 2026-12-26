package com.peachice.whitedragon;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

/** Edge continuation fills leftover viewport WITHOUT cropping artwork or interactive coordinates. */
final class SceneBleed {
    private static final java.util.WeakHashMap<Bitmap,Bitmap> ambient=new java.util.WeakHashMap<>();
    static int height(android.view.View scene,int width,float aspect,int maxHeight) {
        int natural=Math.max(1,Math.min(maxHeight,Math.round(width/aspect)));
        if(maxHeight!=Integer.MAX_VALUE||!(scene.getParent() instanceof android.widget.LinearLayout))return natural;
        android.widget.LinearLayout card=(android.widget.LinearLayout)scene.getParent();
        javax.swing.JViewport viewport=(javax.swing.JViewport)javax.swing.SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class,scene);
        if(viewport==null||viewport.getExtentSize().height<1)return natural;
        int extras=card.getPaddingTop()+card.getPaddingBottom();
        for(int i=0;i<card.getChildCount();i++){
            android.view.View v=card.getChildAt(i);
            if(v==scene||v.getVisibility()==android.view.View.GONE)continue;
            android.view.ViewGroup.LayoutParams lp=v.getLayoutParams();
            extras+=lp.height>=0?lp.height:v.measureFor(width).height;
            if(lp instanceof android.view.ViewGroup.MarginLayoutParams){
                android.view.ViewGroup.MarginLayoutParams m=(android.view.ViewGroup.MarginLayoutParams)lp;
                extras+=m.topMargin+m.bottomMargin;
            }
        }
        // Preserve a useful minimum size even in very short windows; scrolling then remains available.
        return Math.min(natural,Math.max(220,viewport.getExtentSize().height-extras));
    }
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