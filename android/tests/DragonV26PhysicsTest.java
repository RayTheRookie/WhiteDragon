package com.peachice.whitedragon;

import java.util.Random;

/** V2.6 regression: emotion/activities cannot stay floating after a drag or tilt change. */
public final class DragonV26PhysicsTest {
    static final float MX=360,MY=600,DT=1f/60;
    static void require(boolean b,String name){if(!b)throw new AssertionError(name);}
    static void tick(DragonPhysics p,float seconds,float gx,float gy,boolean tilt){
        for(int i=0;i<Math.ceil(seconds/DT);i++)p.step(DT,MX,MY,gx,gy,0,tilt,false);
    }
    static void waitFor(DragonPhysics p,int state,float limit,float gx,float gy,boolean tilt,String name){
        for(int i=0;i<Math.ceil(limit/DT)&&p.state!=state;i++)p.step(DT,MX,MY,gx,gy,0,tilt,false);
        require(p.state==state,name+" state="+p.state);
    }
    static void stable(DragonPhysics p,float gx,float gy,boolean tilt,String name){
        require(p.stableForGravity(MX,MY,gx,gy,tilt)&&p.settled&&!p.settling,name);
    }
    static boolean angleNear(float a,float b){float d=(a-b)%360;if(d>180)d-=360;if(d<-180)d+=360;return Math.abs(d)<1;}
    public static void main(String[] args){
        dizzyDrop();dizzyWallChange();sulkDrag();fleeGravityChange();hiddenFlip();manualPeek();stationaryRoutine();ordinaryPhysics();fuzz();
        System.out.println("PASS V2.6: DIZZY/SULK drops settle first and defer timers; special drag while ignoring does not add attempts/reset cooldown; quiet gravity flips re-settle flee; hidden anchor & reemergence toward new gravity, manual peek/drop, settleOnly preserves routine, 4 support directions/deadzone, ordinary rolling/walking, 150k randomized updates");
    }
    static void dizzyDrop(){
        DragonPhysics p=new DragonPhysics(2);p.start(160,MY);p.rest(18);
        int attempts=p.attempts;
        require(p.canDragSpecial()&&p.interruptEscape(180,100,MX,MY),"dizzy can drag");
        float before=p.dizzyTime;
        tick(p,.15f,0,0,false);
        require(p.state==DragonPhysics.DIZZY&&p.y>100&&p.y<MY,"dizzy physically falling, still dizzy");
        require(p.dizzyTime==before&&!p.settled&&p.settling,"dizzy timer paused while unsupported");
        tick(p,1.8f,0,0,false);
        require(p.state==DragonPhysics.DIZZY&&p.y==MY&&p.attempts==attempts&&p.dizzyTime<before,"settles floor first; dizzy timer resumes");
        stable(p,0,0,false,"floor stable");
    }
    static void dizzyWallChange(){
        DragonPhysics p=new DragonPhysics(3);p.start(170,MY);p.rest(18);
        p.interruptEscape(200,270,MX,MY);float before=p.dizzyTime;
        tick(p,.2f,3,0,true);
        require(p.x<200&&p.x>0&&p.y==270&&p.dizzyTime==before,"moderate side gravity fall");
        tick(p,1.2f,3,0,true);require(p.x==0&&p.y==270,"left edge stays actual height");stable(p,3,0,true,"left stable");
        before=p.dizzyTime;
        tick(p,.25f,-3,-3,true);
        require(p.x>0&&p.y<270&&p.dizzyTime==before,"changed projected gravity pauses timer again");
        tick(p,1.5f,-3,-3,true);
        require(p.x==MX&&p.y==0&&p.state==DragonPhysics.DIZZY&&p.dizzyTime<before,"diagonal settles top-right then resumes");
        stable(p,-3,-3,true,"top-right corner stable");
    }
    static void sulkDrag(){
        DragonPhysics p=new DragonPhysics(4);p.start(100,MY);p.rest(18);p.attemptLimit=1;
        waitFor(p,DragonPhysics.REST_APPROACH,12,0,0,false,"escape begins after stable dizzy");
        p.interruptEscape(170,180,MX,MY);
        require(p.ignoring()&&p.canDragSpecial()&&!p.canInterruptEscape()&&p.attempts==1,"failed run enters ignoring, drag allowed");
        float cooldown=p.sulkTime;
        tick(p,.2f,0,0,false);
        require(p.y>180&&p.y<MY&&p.sulkTime==cooldown,"sulk physically falls, timer paused");
        tick(p,1.6f,0,0,false);stable(p,0,0,false,"sulk on floor");
        cooldown=p.sulkTime;
        p.moveDuringEscape(250,420,MX,MY);p.interruptEscape(250,420,MX,MY);
        require(p.attempts==1&&p.sulkTime==cooldown&&p.state==DragonPhysics.SULK,"sulk drag no new failure/reward/reset");
        for(int i=0;i<30;i++)p.step(DT,MX,MY,0,-4,0,true,true);
        require(p.y==420&&p.sulkTime==cooldown,"held sulk freezes physical state");
        tick(p,.3f,0,-4,true);
        require(p.y<420&&p.sulkTime==cooldown,"release ignoring falls upward under gravity");
        tick(p,1.8f,0,-4,true);
        require(p.y==0&&p.sulkTime<cooldown,"settled ceiling cooldown resumes");
        stable(p,0,-4,true,"sulk ceiling stable");
        tick(p,25,0,-4,true);
        require(!p.ignoring()&&!p.resting()&&p.y==0,"sulk cooldown ends while at actual support");
    }
    static void fleeGravityChange(){
        DragonPhysics p=new DragonPhysics(5);p.start(180,MY);p.rest(12);
        waitFor(p,DragonPhysics.REST_APPROACH,12,0,0,false,"normal flee");
        int n=p.attempts;tick(p,.18f,0,-3,true);
        require(p.state==DragonPhysics.REST_APPROACH&&p.y<MY,"quiet gravity reorientation makes fleeing settle before running");
        waitFor(p,DragonPhysics.REST,6,0,-3,true,"settled ceiling then flee/hide");
        require(p.y==0&&p.reveal==0&&p.attempts==n,"hide at actual support height, not counted as shake");
    }
    static void hiddenFlip(){
        DragonPhysics p=new DragonPhysics(6);p.start(120,MY);p.rest(12);p.interruptEscape(110,240,MX,MY);
        waitFor(p,DragonPhysics.REST,14,3,0,true,"left wall concealment");
        float anchor=p.y;require(anchor==240&&p.x==0,"actual anchor height retained");
        tick(p,1,0,-3,true);require(p.state==DragonPhysics.REST&&p.y==anchor,"deliberate hidden anchor ignores orientation");
        p.recall(MX,MY);require(p.state==DragonPhysics.REST_EXIT&&p.y==anchor,"watchdog keeps anchor height");
        waitFor(p,DragonPhysics.REST_HOP,3,0,-3,true,"reveal at same anchor then hop");
        require(p.y==anchor,"emerges at old edge not teleported");
        waitFor(p,DragonPhysics.LAND,4,0,-3,true,"return settles new gravity");
        require(p.y==0,"hop falls to ceiling");stable(p,0,-3,true,"return support");
    }
    static void manualPeek(){
        DragonPhysics p=new DragonPhysics(7);p.start(100,MY);p.lift(0,240,MX,MY);p.release(MX,MY,10);
        waitFor(p,DragonPhysics.PEEK,3,3,0,true,"manual peek anchored y");
        require(p.y==240&&!p.tapPeek(MX,MY)&&p.tapPeek(MX,MY),"two taps still required");
        waitFor(p,DragonPhysics.LAND,4,3,0,true,"manual peek exit falls toward actual left gravity");
        require(p.x==0&&Math.abs(p.y-240)<1,"manual return not forced down");
    }
    static void stationaryRoutine(){
        DragonPhysics p=new DragonPhysics(8);p.start(170,MY);p.x=170;p.y=180;p.state=DragonPhysics.IDLE;
        for(int i=0;i<180;i++)p.settleOnly(DT,MX,MY,-3,0,true);
        require(p.state==DragonPhysics.IDLE&&p.x==MX&&p.y==180&&p.rollTurns==0&&angleNear(p.supportAngle,-90),"settleOnly preserves routine at right support");
        stable(p,-3,0,true,"routine stable right");
        for(int i=0;i<240;i++)p.settleOnly(DT,MX,MY,0,-3,true);
        require(p.state==DragonPhysics.IDLE&&p.y==0&&angleNear(p.supportAngle,180),"routine ceiling");
        for(int i=0;i<180;i++)p.settleOnly(DT,MX,MY,3,0,true);
        require(p.x==0&&p.y==0&&angleNear(p.supportAngle,90),"routine left support");
        for(int i=0;i<240;i++)p.settleOnly(DT,MX,MY,0,0,false);
        require(p.y==MY&&angleNear(p.supportAngle,0),"routine tilt disabled falls to floor");
        stable(p,0,0,false,"routine stable bottom");
        // Noise near vertical cannot make a supposedly stable floor drift to a corner.
        p.start(180,MY);for(int i=0;i<180;i++)p.settleOnly(DT,MX,MY,.35f,9.4f,true);
        require(Math.abs(p.x-180)<.1f&&p.y==MY&&p.stableForGravity(MX,MY,.35f,9.4f,true),"sensible deadzone");
    }
    static void ordinaryPhysics(){
        DragonPhysics p=new DragonPhysics(9);p.start(180,MY);boolean rolled=false;
        for(int i=0;i<95;i++){p.step(DT,MX,MY,0,-9.8f,0,true,false);rolled|=p.state==DragonPhysics.ROLL;}
        require(rolled&&p.y<MY-250,"tilted normal pet still rolls");
        p.start(180,MY);p.lift(200,200,MX,MY);p.release(MX,MY,10);
        waitFor(p,DragonPhysics.LAND,3,0,-3,true,"ordinary drop reaches ceiling");
        require(p.y==0&&p.rollTurns==0,"drop settles before roll");
    }
    static void fuzz(){
        Random r=new Random(24);DragonPhysics p=new DragonPhysics(111);p.start(160,MY);
        for(int i=0;i<150000;i++){
            float mx=80+r.nextFloat()*700,my=80+r.nextFloat()*1000;
            if(i%163==0){
                float xx=r.nextFloat()*mx,yy=r.nextFloat()*my;
                if(p.canDragSpecial()){p.moveDuringEscape(xx,yy,mx,my);p.interruptEscape(xx,yy,mx,my);}
                else if(!p.resting()){p.lift(xx,yy,mx,my);p.release(mx,my,4);}
            }
            if(i%331==0&&p.state==DragonPhysics.PEEK){p.tapPeek(mx,my);p.tapPeek(mx,my);}
            if(i%29==0)p.shake(r.nextFloat());
            float dt=.001f+r.nextFloat()*.049f,gx=r.nextFloat()*20-10,gy=r.nextFloat()*20-10;
            if(i%13==0&&!p.resting()&&!p.peekingTransition()&&p.state!=DragonPhysics.PEEK&&p.state!=DragonPhysics.LIFT)p.settleOnly(dt,mx,my,gx,gy,true);
            else p.step(dt,mx,my,gx,gy,r.nextFloat()*8-4,true,false);
            require(Float.isFinite(p.x)&&Float.isFinite(p.y)&&p.x>=0&&p.x<=mx&&p.y>=0&&p.y<=my,"bounded position");
            require(Float.isFinite(p.supportAngle)&&Float.isFinite(p.angle)&&p.reveal>=0&&p.reveal<=1,"finite state");
            require(p.attempts<=p.attemptLimit,"attempts bounded");
        }
    }
}
