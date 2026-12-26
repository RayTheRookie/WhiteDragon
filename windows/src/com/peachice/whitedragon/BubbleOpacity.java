package com.peachice.whitedragon;
import android.graphics.Bitmap;
import java.awt.image.BufferedImage;
/** Interpolate/extrapolate only the authored interior alpha delta. RGB/edge pixels stay original. */
final class BubbleOpacity {
    static Bitmap adjusted(Bitmap original,Bitmap at84,int percent){
        if(percent>=100)return original;if(percent==84)return at84;
        int w=original.getWidth(),h=original.getHeight();int[] base=original.image.getRGB(0,0,w,h,null,0,w),sample=at84.image.getRGB(0,0,w,h,null,0,w);
        for(int i=0;i<base.length;i++){int a=base[i]>>>24,d=Math.max(0,a-(sample[i]>>>24));int next=Math.max(0,Math.min(255,a-Math.round(d*(100-percent)/16f)));base[i]=(base[i]&0x00ffffff)|(next<<24);}
        BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);out.setRGB(0,0,w,h,base,0,w);return new Bitmap(out);
    }
}
