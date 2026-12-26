package com.peachice.whitedragon;

/** Geometry independent of Android, shared by the overlay and its tests. */
final class BubbleTail {
    final float x1,y1,x2,y2,tipX,tipY;
    private BubbleTail(float x1,float y1,float x2,float y2,float tipX,float tipY){
        this.x1=x1;this.y1=y1;this.x2=x2;this.y2=y2;this.tipX=tipX;this.tipY=tipY;
    }
    static BubbleTail compute(float left,float top,float right,float bottom,
            float anchorX,float anchorY,float maxLength,float halfBase,boolean oval){
        return compute(left,top,right,bottom,anchorX,anchorY,maxLength,halfBase,oval,-1);
    }
    static BubbleTail compute(float left,float top,float right,float bottom,
            float anchorX,float anchorY,float maxLength,float halfBase,boolean oval,float cornerRadius){
        float hw=Math.max(1,(right-left)*.5f), hh=Math.max(1,(bottom-top)*.5f);
        float cx=(left+right)*.5f,cy=(top+bottom)*.5f;
        float dx=anchorX-cx,dy=anchorY-cy;
        double d=Math.hypot(dx,dy);
        if(d<.001 || !Double.isFinite(d)){dx=0;dy=1;d=1;}
        float ux=(float)(dx/d),uy=(float)(dy/d);
        float radius;
        if(oval){radius=(float)(1/Math.sqrt(ux*ux/(hw*hw)+uy*uy/(hh*hh)));}
        else{
            // Exact intersection of a centre ray with a rounded rectangle.
            float corner=cornerRadius<0?Math.min(hw,hh)*.94f:Math.max(.1f,Math.min(Math.min(hw,hh),cornerRadius));
            float lo=0,hi=(float)Math.hypot(hw,hh);
            for(int j=0;j<20;j++){
                float m=(lo+hi)*.5f;
                float x=Math.max(0,Math.abs(m*ux)-(hw-corner));
                float y=Math.max(0,Math.abs(m*uy)-(hh-corner));
                if(x*x+y*y<=corner*corner)lo=m;else hi=m;
            }
            radius=lo;
        }
        // Sink the roots into the body for a clean union, even at corners.
        float half=Math.min(halfBase,Math.min(hw,hh)*.48f);
        float inset=Math.min(Math.min(hw,hh)*.35f,Math.max(2,half*.65f));
        float bx=cx+ux*(radius-inset),by=cy+uy*(radius-inset);
        float extension=Math.max(0,Math.min(maxLength,(float)d-radius));
        // If the target lies outside the balloon, the apex remains on the
        // exact ray to it, never overshooting it.
        float apex=radius+extension;
        return new BubbleTail(bx-uy*half,by+ux*half,bx+uy*half,by-ux*half,
                cx+ux*apex,cy+uy*apex);
    }
}
