package com.peachice.whitedragon;
import android.content.Context;
import android.widget.FrameLayout;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;

/** Only the menu has an opaque, natively rounded peer. Pet and speech stay layered. */
final class DesktopShell extends FrameLayout{
    private int inset;
    DesktopShell(Context c,int inset){super(c);setStableSurface(true);setInset(inset);}
    void setInset(int n){inset=n;setPadding(n,n,n,n);repaint();}
    @Override public Shape windowShape(int w,int h){
        int r=Math.round(inset*20f/18);
        return new RoundRectangle2D.Float(inset,inset,Math.max(1,w-2*inset),Math.max(1,h-2*inset),2*r,2*r);
    }
}
