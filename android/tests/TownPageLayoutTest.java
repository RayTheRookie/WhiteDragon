package com.peachice.whitedragon;
final class TownPageLayoutTest {
    public static void main(String[] args){
        int[][] artwork={{960,320},{640,192}};
        int n=0;
        for(int[] a:artwork)for(int w=160;w<=1600;w++){
            int h=TownPageLayout.bannerHeight(w,a[0],a[1]);
            double ideal=(double)w*a[1]/a[0];
            if(Math.abs(h-ideal)>.5)throw new AssertionError("banner distortion "+w+" x "+h);
            n++;
        }
        if(TownPageLayout.bannerHeight(0,960,320)!=0||TownPageLayout.bannerHeight(300,0,0)!=100)throw new AssertionError("fallback");
        for(int w=240;w<=1200;w+=20)for(int h=240;h<=1200;h+=20){
            int d=TownPageLayout.hudDetailDp(w,h);
            if(d<86||d>144||d+44>=h)throw new AssertionError("HUD strip crowds scene: "+w+"x"+h);
        }
        System.out.println("TownPageLayoutTest OK: "+n+" widths, actual 3:1 and 10:3 artwork ratios, <=0.5px rounding only");
    }
}
