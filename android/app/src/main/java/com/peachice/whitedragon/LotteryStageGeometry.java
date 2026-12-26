package com.peachice.whitedragon;
/** One logical transform for all artwork and touch hit boxes. */
final class LotteryStageGeometry {
    static final class Box {
        final float x,y,w,h;
        Box(float x,float y,float w,float h){this.x=x;this.y=y;this.w=w;this.h=h;}
        float cx(){return x+w/2;}float cy(){return y+h/2;}float right(){return x+w;}float bottom(){return y+h;}
        boolean contains(float a,float b){return a>=x&&a<=right()&&b>=y&&b<=bottom();}
        Box child(float a,float b,float c,float d){return new Box(x+a*w,y+b*h,c*w,d*h);}
    }
    final boolean wide,scratch;final float lw,lh,scale,ox,oy;
    final Box clerk,clerkHit,machine,display,history,info,erase,clear,buy,wallet,receipt,ticket,foil;
    final Box[] numbers=new Box[16];
    LotteryStageGeometry(int w,int h,boolean wide,boolean scratch){
        this.wide=wide;this.scratch=scratch;lw=wide?900:360;lh=wide?(scratch?610:520):625;
        scale=Math.max(.01f,Math.min(w/lw,h/lh));ox=(w-lw*scale)/2;oy=(h-lh*scale)/2;
        info=new Box(lw-48,8,38,38);
        history=wide?new Box(14,6,130,130):new Box(7,5,110,110);
        clerk=scratch?(wide?new Box(167.5f,3,565,516.77f):new Box(-75,65,510,466.46f)):(wide?new Box(20,65,480,408.66f):new Box(5,66,350,297.98f));
        machine=wide?new Box(445,130,440,349.07f):new Box(14,345,332,263.39f);
        Box girl=clerk.child(.40f,.03f,.56f,.90f);clerkHit=scratch?new Box(0,0,0,0):(wide?new Box(girl.x,girl.y,Math.max(1,Math.min(girl.w,machine.x-girl.x)),girl.h):new Box(girl.x,girl.y,girl.w,Math.max(1,Math.min(girl.h,machine.y-girl.y))));
        display=machine.child(.15f,.29f,.70f,.23f);
        for(int i=0;i<16;i++)numbers[i]=machine.child(.08f+(i%8)*.107f,.585f+(i/8)*.121f,.101f,.108f);
        erase=machine.child(.07f,.882f,.22f,.09f);clear=machine.child(.31f,.882f,.22f,.09f);buy=scratch?(wide?new Box(327,520,246,53):new Box(70,520,220,50)):machine.child(.55f,.882f,.38f,.09f);
        wallet=scratch?(wide?new Box(326,575,248,28):new Box(62,575,236,32)):(wide?new Box(624,12,210,31):new Box(125,12,178,30));
        receipt=machine.child(.24f,.025f,.52f,.195f);
        ticket=scratch?clerk.child(.226f,.574f,.53f,.233f):new Box(0,0,0,0);
        foil=ticket.child(.035f,.04f,.93f,.92f);
    }
}
