package com.peachice.whitedragon;
/** Single-pointer icon interaction: a tap opens details; only an actual drag may use the item. */
final class InventoryGesture {
    static final int CANCEL=0,TAP=1,DROP=2;
    private int pointer=-1;
    private float x,y,slop;
    private boolean active,dragging;
    void begin(int pointer,float x,float y,float slop){
        this.pointer=pointer;this.x=x;this.y=y;this.slop=Math.max(1,slop);
        active=Float.isFinite(x)&&Float.isFinite(y);dragging=false;
    }
    boolean move(int p,float nx,float ny){
        if(!active||p!=pointer||!Float.isFinite(nx)||!Float.isFinite(ny))return false;
        if(!dragging&&Math.hypot(nx-x,ny-y)>slop){dragging=true;return true;}
        return false;
    }
    boolean dragging(){return active&&dragging;}
    void cancel(){active=false;dragging=false;pointer=-1;}
    int finish(int p,float nx,float ny){
        int result=CANCEL;
        if(active&&p==pointer&&Float.isFinite(nx)&&Float.isFinite(ny)){
            if(dragging)result=DROP;
            else if(Math.hypot(nx-x,ny-y)<=slop)result=TAP;
        }
        cancel();return result;
    }
}
