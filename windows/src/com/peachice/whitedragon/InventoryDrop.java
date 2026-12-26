package com.peachice.whitedragon;
final class InventoryDrop {
    static boolean accepts(boolean visible,boolean resting,float x,float y,int left,int top,int width,int height,int tolerance){
        if(!visible||resting||width<=1||height<=1||!Float.isFinite(x)||!Float.isFinite(y))return false;
        int pad=Math.max(0,tolerance);
        return x>=left-pad&&x<=left+width+pad&&y>=top-pad&&y<=top+height+pad;
    }
}
