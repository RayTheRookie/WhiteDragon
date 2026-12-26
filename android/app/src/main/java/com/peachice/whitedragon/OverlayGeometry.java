package com.peachice.whitedragon;
/** Android-independent geometry for compact pet, speech bubble and the on-demand menu. */
final class OverlayGeometry {
    final int x,y,w,h,petX,petY,petW,petH,panelX,panelY,panelW,panelH;
    OverlayGeometry(int x,int y,int w,int h,int petX,int petY,int petW,int petH,int panelX,int panelY,int panelW,int panelH){
        this.x=x;this.y=y;this.w=w;this.h=h;this.petX=petX;this.petY=petY;this.petW=petW;this.petH=petH;
        this.panelX=panelX;this.panelY=panelY;this.panelW=panelW;this.panelH=panelH;
    }
    static OverlayGeometry compute(int l,int t,int r,int b,int ax,int ay,int preferredW,int panelW,int panelH,int gap){
        int sw=Math.max(1,r-l),sh=Math.max(1,b-t);
        int bw=Math.min(Math.max(1,preferredW),sw),bh=Math.min(Math.max(1,bw*208/192),sh);
        ax=AnimationController.clamp(ax,l,l+sw-bw);ay=AnimationController.clamp(ay,t,t+sh-bh);
        boolean panel=panelW>0&&panelH>0&&sh>bh+gap;
        if(!panel){gap=0;panelW=0;panelH=0;}
        int ph=panel?Math.min(panelH,sh-bh-gap):0,pw=Math.min(panelW,sw);
        int w=Math.max(bw,pw),h=bh+gap+ph;
        boolean above=panel&&(ay-t>=ph+gap||ay+bh+gap+ph>t+sh);
        int x=AnimationController.clamp(ax+(bw-w)/2,l,l+sw-w),y=AnimationController.clamp(ay-(above?ph+gap:0),t,t+sh-h);
        int px=AnimationController.clamp(ax-x,0,w-bw),py=above?ph+gap:0;
        return new OverlayGeometry(x,y,w,h,px,py,bw,bh,(w-pw)/2,above?0:bh+gap,pw,ph);
    }
}
