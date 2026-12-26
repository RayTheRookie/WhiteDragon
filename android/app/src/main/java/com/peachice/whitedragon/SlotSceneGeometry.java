package com.peachice.whitedragon;

/** Pure slot stage geometry. Coordinates stay in the same logical space as hit testing,
 * so a measured or squeezed host cannot shift controls away from their artwork. */
final class SlotSceneGeometry {
    static final class Box {
        final float x,y,w,h;
        Box(float x,float y,float w,float h){this.x=x;this.y=y;this.w=w;this.h=h;}
        float right(){return x+w;} float bottom(){return y+h;}
        float cx(){return x+w/2;} float cy(){return y+h/2;}
    }
    final boolean wide;
    final float lw,lh,scale,ox,oy;
    final Box cabinet,dealer,fallbackDealer,balance,lever,leverHit,minus100,plus100,minus1000,plus1000;
    final float bubbleX,bubbleY,bubbleWidth;
    SlotSceneGeometry(int viewportWidth,int viewportHeight,boolean wide,float machineAspect) {
        this.wide=wide;lw=wide?900:360;lh=wide?600:625;
        scale=Math.max(.01f,Math.min(viewportWidth/lw,viewportHeight/lh));
        ox=(viewportWidth-scale*lw)/2;oy=(viewportHeight-scale*lh)/2;
        float aspect=machineAspect>0?machineAspect:.75f;
        float h=wide?400:360,w=h*aspect,max=wide?350:270;
        if(w>max){w=max;h=w/aspect;}
        float x=(lw-w)/2,y=(lh-h)/2;
        cabinet=new Box(x,y,w,h);
        // The dealer is drawn first, behind the centered cabinet; the top remains
        // well above its crest while her lower body and leaning arm may be occluded.
        dealer=wide?new Box(x-55,0,260,312):new Box(x-18,15,230,276);
        float fallbackH=wide?470:460;
        fallbackDealer=new Box(wide?x-225:x-60,y+h-fallbackH,fallbackH*.75f,fallbackH);
        float bw=wide?258:234;
        balance=new Box(lw/2-bw/2,y+h+9,bw,39);
        float ww=wide?55:42,hh=h*.33f,lx=x+w*.91f,ly=y+h*.37f;
        lever=new Box(lx,ly,ww,hh);leverHit=new Box(lx-9,ly-12,ww+18,hh+25);
        minus100=new Box(x+w*(.385f-.077f),y+h*(.706f-.041f),w*.154f,h*.082f);
        plus100=new Box(x+w*(.615f-.077f),y+h*(.706f-.041f),w*.154f,h*.082f);
        minus1000=new Box(x+w*.23f,y+h*.825f,w*.21f,h*.075f);
        plus1000=new Box(x+w*.56f,y+h*.825f,w*.21f,h*.075f);
        // Speech sits in the open area beyond the head, with the tail pointing back left.
        bubbleX=wide?x-80:282;bubbleY=wide?58:55;bubbleWidth=wide?155:140;
    }
}
