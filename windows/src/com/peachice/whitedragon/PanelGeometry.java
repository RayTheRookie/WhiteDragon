package com.peachice.whitedragon;
final class PanelGeometry{
    final int x,y,w,h;
    PanelGeometry(int x,int y,int w,int h){this.x=x;this.y=y;this.w=w;this.h=h;}
    static PanelGeometry compute(int l,int t,int r,int b,int ax,int ay,int petW,int petH,int pw,int ph,int gap){
        pw=Math.min(Math.max(1,pw),Math.max(1,r-l));ph=Math.min(Math.max(1,ph),Math.max(1,b-t));
        int x=AnimationController.clamp(ax+(petW-pw)/2,l,r-pw);
        if(ay-ph-gap>=t)return new PanelGeometry(x,ay-ph-gap,pw,ph);
        if(ay+petH+gap+ph<=b)return new PanelGeometry(x,ay+petH+gap,pw,ph);
        int right=ax+petW+gap,left=ax-gap-pw;
        int y=AnimationController.clamp(ay+(petH-ph)/2,t,b-ph);
        if(right+pw<=r)return new PanelGeometry(right,y,pw,ph);
        if(left>=l)return new PanelGeometry(left,y,pw,ph);
        // If the screen is unusually small, a compact panel may overlap the pet,
        // but the pet's position and dimensions are never changed.
        int py=AnimationController.clamp(ay-ph-gap,t,b-ph);
        return new PanelGeometry(x,py,pw,ph);
    }
    /**
     * A speech balloon sits just outside the illustrated face, not outside
     * the rotation-safe (mostly transparent) overlay square. Directions are
     * top/right/bottom/left; always prefer screen-up, even when the
     * dragon is peeking from a side or standing on another edge.
     */
    static PanelGeometry computeSpeech(int l,int t,int r,int b,int hx,int hy,
            int pw,int ph,int faceClearance,int facing){
        pw=Math.min(Math.max(1,pw),Math.max(1,r-l));ph=Math.min(Math.max(1,ph),Math.max(1,b-t));
        hx=AnimationController.clamp(hx,l,r);hy=AnimationController.clamp(hy,t,b);
        int gap=Math.max(0,faceClearance);
        // First try above the face. Horizontal clamping lets a peeking dragon
        // use top-right/top-left space without covering the input line beside it.
        // Only a lack of vertical room permits a horizontal balloon.
        int side=facing==1?1:facing==3?3:(hx-l<r-hx?1:3);
        int[] directions={0,side,4-side,2};
        PanelGeometry best=null;int bestOverlap=Integer.MAX_VALUE;
        for(int direction:directions){
            int x=hx-pw/2,y=hy-ph/2;
            if(direction==0)y=hy-gap-ph;
            else if(direction==1)x=hx+gap;
            else if(direction==2)y=hy+gap;
            else x=hx-gap-pw;
            int cx=AnimationController.clamp(x,l,r-pw),cy=AnimationController.clamp(y,t,b-ph);
            // Orthogonal clamping is free: the balloon tail follows the head.
            int overlap=direction%2==0?Math.abs(y-cy):Math.abs(x-cx);
            PanelGeometry candidate=new PanelGeometry(cx,cy,pw,ph);
            if(overlap==0)return candidate;
            // If a tiny/split screen cannot fit any ideal direction,
            // choose the smallest headward intrusion rather than going offscreen.
            if(overlap<bestOverlap){bestOverlap=overlap;best=candidate;}
        }
        return best;
    }
}
