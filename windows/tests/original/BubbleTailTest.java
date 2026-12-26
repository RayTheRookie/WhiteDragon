package com.peachice.whitedragon;
import java.util.Random;
public final class BubbleTailTest{
    public static void main(String[] args){
        Random rand=new Random(24);
        for(int i=0;i<10000;i++){
            float hw=20+rand.nextFloat()*120,hh=16+rand.nextFloat()*60;
            double a=rand.nextDouble()*2*Math.PI;
            float ax=(float)Math.cos(a)*500,ay=(float)Math.sin(a)*500;
            BubbleTail g=BubbleTail.compute(-hw,-hh,hw,hh,ax,ay,10,6,i%2==0,i%3==0?5:i%3==1?21:-1);
            double err=Math.abs(g.tipX*ay-g.tipY*ax)/Math.hypot(ax,ay);
            if(err>.002 || g.tipX*ax+g.tipY*ay<=0 || Math.abs(g.tipX)>hw+10.001 || Math.abs(g.tipY)>hh+10.001)throw new AssertionError("Misaligned/clipped tip: "+i+" "+err);
            if(Math.hypot(g.x1-g.x2,g.y1-g.y2)<.1)throw new AssertionError("Degenerate base "+i);
        }
        // A 204dp rotation-safe window holding a 118x128dp sprite:
        // the old placement treated transparent padding as the visible head.
        PanelGeometry old=PanelGeometry.compute(0,0,400,800,170,596,204,204,140,68,5);
        PanelGeometry close=PanelGeometry.computeSpeech(0,0,400,800,272,711,140,68,27,0);
        if(close.y+close.h!=684||old.y+old.h!=591||close.y-old.y<90)
            throw new AssertionError("balloon still anchored to overlay rather than face");
        for(int facing=0;facing<4;facing++){
            PanelGeometry g=PanelGeometry.computeSpeech(0,0,500,500,250,250,140,68,25,facing);
            if(g.y+g.h!=225)throw new AssertionError("screen-up must win in every orientation: "+facing);
        }
        // Regression: user's right-edge peek while typing in ChatGPT.
        PanelGeometry rightPeek=PanelGeometry.computeSpeech(0,24,390,836,365,352,220,80,22,3);
        if(rightPeek.y+rightPeek.h!=330||rightPeek.x+rightPeek.w!=390)
            throw new AssertionError("right edge peek must display above head, not across composer");
        PanelGeometry leftPeek=PanelGeometry.computeSpeech(0,24,390,836,24,352,220,80,22,1);
        if(leftPeek.y+leftPeek.h!=330||leftPeek.x!=0)
            throw new AssertionError("left edge peek must display above head");
        PanelGeometry edge=PanelGeometry.computeSpeech(0,0,400,800,35,15,140,68,20,0);
        if(edge.x!=55)throw new AssertionError("head near top should place to its side");
        for(int i=0;i<10000;i++){
            int l=rand.nextInt(40),t=rand.nextInt(50),r=l+100+rand.nextInt(600),b=t+100+rand.nextInt(900);
            int hx=l+rand.nextInt(r-l),hy=t+rand.nextInt(b-t),pw=80+rand.nextInt(280),ph=55+rand.nextInt(180),gap=8+rand.nextInt(30);
            PanelGeometry g=PanelGeometry.computeSpeech(l,t,r,b,hx,hy,pw,ph,gap,rand.nextInt(4));
            if(g.x<l||g.y<t||g.x+g.w>r||g.y+g.h>b)throw new AssertionError("speech clipped");
            boolean canFit=hy-gap-g.h>=t||hx+gap+g.w<=r||hy+gap+g.h<=b||hx-gap-g.w>=l;
            boolean fits=hy-g.y-g.h==gap||g.x-hx==gap||g.y-hy==gap||hx-g.x-g.w==gap;
            if(canFit&&!fits)throw new AssertionError("missed feasible side");
            if(hy-gap-g.h>=t&&g.y+g.h!=hy-gap)
                throw new AssertionError("top available but balloon chose another side");
        }
        System.out.println("BubbleTail: 10,000 randomized tail directions and 10,000 top-first layouts and right/left peek regression passed");
    }
}
