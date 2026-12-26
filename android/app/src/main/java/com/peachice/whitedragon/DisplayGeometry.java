package com.peachice.whitedragon;

/** One logical display coordinate space for the overlay and its sensor samples.
 * Never derive world size from a foreground app or from the pet window itself. */
final class DisplayGeometry {
    final int width,height,rotation,left,top,right,bottom;
    DisplayGeometry(int w,int h,int rot,int l,int t,int r,int b){
        width=Math.max(1,w);height=Math.max(1,h);rotation=rot&3;
        left=Math.max(0,Math.min(l,width-1));top=Math.max(0,Math.min(t,height-1));
        right=Math.max(0,Math.min(r,width-left-1));bottom=Math.max(0,Math.min(b,height-top-1));
    }
    int safeWidth(){return width-left-right;}
    int safeHeight(){return height-top-bottom;}
    boolean same(DisplayGeometry other){
        return other!=null&&width==other.width&&height==other.height&&rotation==other.rotation
                &&left==other.left&&top==other.top&&right==other.right&&bottom==other.bottom;
    }
    static boolean matches(int w,int h,int mw,int mh){return w>0&&h>0&&Math.abs(w-mw)<=2&&Math.abs(h-mh)<=2;}
    /** Window metrics may arrive one callback behind the live display rotation. */
    static DisplayGeometry resolve(int w,int h,int rot,int mw,int mh,int l,int t,int r,int b,DisplayGeometry previous,int fallback){
        if(matches(w,h,mw,mh))return new DisplayGeometry(w,h,rot,l,t,r,b);
        if(previous!=null){
            int delta=(rot-previous.rotation+4)&3;
            int pl=previous.left,pt=previous.top,pr=previous.right,pb=previous.bottom;
            // Preserve conservative safe margins while insets catch up.
            switch(delta){
                case 1:return new DisplayGeometry(w,h,rot,pt,pr,pb,pl);
                case 2:return new DisplayGeometry(w,h,rot,pr,pb,pl,pt);
                case 3:return new DisplayGeometry(w,h,rot,pb,pl,pt,pr);
                default:return new DisplayGeometry(w,h,rot,pl,pt,pr,pb);
            }
        }
        return new DisplayGeometry(w,h,rot,0,fallback,0,fallback);
    }
    static float fraction(float pos,float limit){
        return limit>.001f&&Float.isFinite(pos)?Math.max(0,Math.min(1,pos/limit)):.5f;
    }
    /** Rotate a normalized center position into the newly drawn screen. */
    static float remapX(float u,float v,int delta){switch(delta&3){case 1:return v;case 2:return 1-u;case 3:return 1-v;default:return u;}}
    static float remapY(float u,float v,int delta){switch(delta&3){case 1:return 1-u;case 2:return 1-v;case 3:return u;default:return v;}}
}
