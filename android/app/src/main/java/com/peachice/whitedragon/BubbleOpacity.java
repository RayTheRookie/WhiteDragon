package com.peachice.whitedragon;
import android.graphics.Bitmap;
/** Interpolate/extrapolate only the authored interior alpha delta. RGB/edge pixels stay original. */
final class BubbleOpacity {
    static Bitmap adjusted(Bitmap original,Bitmap at84,int percent){
        if(percent>=100)return original;if(percent==84)return at84;
        int w=original.getWidth(),h=original.getHeight();int[] base=new int[w*h],sample=new int[w*h];
        original.getPixels(base,0,w,0,0,w,h);at84.getPixels(sample,0,w,0,0,w,h);
        for(int i=0;i<base.length;i++){int a=base[i]>>>24,d=Math.max(0,a-(sample[i]>>>24));int next=Math.max(0,Math.min(255,a-Math.round(d*(100-percent)/16f)));base[i]=(base[i]&0x00ffffff)|(next<<24);}
        return Bitmap.createBitmap(base,w,h,Bitmap.Config.ARGB_8888);
    }
}
