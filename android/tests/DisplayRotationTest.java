package com.peachice.whitedragon;
import java.util.Random;
public final class DisplayRotationTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void near(float a,float b,String message){check(Math.abs(a-b)<.01f,message+": "+a+" vs "+b);}
    static void step(DragonPhysics p,float mx,float my,TiltModel t,boolean enabled,int count){
        for(int n=0;n<count;n++)p.step(.016f,mx,my,t.gx,t.gy,0,enabled,false);
    }
    public static void main(String[] args){
        TiltModel t=new TiltModel();
        // A phone held normally in all four displayed orientations. Accelerometer /
        // gravity sensor points up; Android screen y points down.
        float[][] raw={{0,9.8f},{9.8f,0},{0,-9.8f},{-9.8f,0}};
        for(int r=0;r<4;r++){
            t.reset();t.gravity(raw[r][0],raw[r][1],r);
            near(t.gx,0,"vertical X in rotation "+r);near(t.gy,9.8f,"vertical Y in rotation "+r);
            DragonPhysics p=new DragonPhysics(42);p.start(20,20);p.lift(20,20,650,320);p.release(650,320,0);
            step(p,650,320,t,true,200);
            near(p.y,320,"downward landing in rotation "+r);near(p.x,20,"no lateral drift");
        }
        // Forced landscape while the phone is still physically upright (e.g.
        // fullscreen player even with auto-rotate disabled). Gravity goes to
        // a side of the displayed screen, not the hardcoded portrait bottom.
        for(int r:new int[]{1,3}){
            t.reset();t.gravity(0,9.8f,r);
            DragonPhysics p=new DragonPhysics(43);p.start(210,160);
            p.lift(210,160,650,320);p.release(650,320,0);
            step(p,650,320,t,true,200);
            near(p.x,r==1?650:0,"forced landscape lower side");near(p.y,160,"no vertical drift");
            check(EdgeOrientation.target(0,t.gx,t.gy,true)==(r==1?-90:90),"feet perpendicular to lower edge");
        }
        t.reset();t.gravity(2,7,0);t.setRotation(1);near(t.gx,-7,"rotate X immediately");near(t.gy,2,"rotate Y immediately");
        t.setRotation(3);near(t.gx,7,"reverse rotate X");near(t.gy,-2,"reverse rotate Y");
        t.setRotation(0);near(t.gx,2,"back to original X");near(t.gy,7,"back to original Y");
        DisplayGeometry portrait=DisplayGeometry.resolve(1080,2400,0,1080,2400,0,80,0,100,null,32);
        DisplayGeometry landscape=DisplayGeometry.resolve(2400,1080,1,1080,2400,0,80,0,100,portrait,32);
        check(landscape.safeWidth()==2220&&landscape.safeHeight()==1080,"stale portrait metrics cannot shrink landscape");
        DisplayGeometry tiny=DisplayGeometry.resolve(2400,1080,1,300,300,0,0,0,0,landscape,32);
        check(tiny.same(landscape),"local overlay metrics cannot shrink viewport");
        DisplayGeometry settled=DisplayGeometry.resolve(2400,1080,1,2400,1080,88,0,110,0,landscape,32);
        check(settled.safeWidth()==2202&&settled.safeHeight()==1080,"fresh side bars");
        DisplayGeometry back=DisplayGeometry.resolve(1080,2400,0,2400,1080,88,0,110,0,settled,32);
        check(back.safeWidth()==1080&&back.safeHeight()==2202,"reverse rotate with stale metrics");
        Random rng=new Random(938);
        for(int n=0;n<25000;n++){
            float ox=60+rng.nextInt(700),oy=60+rng.nextInt(700),nx=60+rng.nextInt(700),ny=60+rng.nextInt(700);
            DragonPhysics p=new DragonPhysics(n);
            p.start(ox*rng.nextFloat(),oy);p.y=oy*rng.nextFloat();
            float u=p.x/ox,v=p.y/oy;
            int delta=rng.nextInt(4);
            p.viewportChanged(ox,oy,nx,ny,delta);
            check(p.x>=0&&p.x<=nx&&p.y>=0&&p.y<=ny,"rebase outside viewport");
            near(p.x,DisplayGeometry.remapX(u,v,delta)*nx,"normalized X");
            near(p.y,DisplayGeometry.remapY(u,v,delta)*ny,"normalized Y");
            // Emulate a complete drag towards a previously unreachable half.
            p.lift(nx*.8f,ny*.2f,nx,ny);p.release(nx,ny,0);
            step(p,nx,ny,t,false,180);
            near(p.y,ny,"tilt off falls to new bottom");
            near(p.x,nx*.8f,"full new travel range");
        }
        DragonPhysics p=new DragonPhysics(19);p.start(140,680);p.lift(150,300,280,680);
        p.viewportChanged(280,680,680,280,1);
        check(p.state==DragonPhysics.FALL,"rotation cancels old drag");
        step(p,680,280,t,false,200);near(p.y,280,"cancelled drag falls");
        p.rest(15);float remain=p.dizzyTime;int attempts=p.attempts;
        p.viewportChanged(680,280,280,680,3);
        check(p.state==DragonPhysics.DIZZY&&p.dizzyTime==remain&&p.attempts==attempts,"rotation preserves dizzy timer and escape attempts");
        p.state=DragonPhysics.REST;p.side=1;p.restTime=15;p.viewportChanged(280,680,680,280,1);
        check(p.state==DragonPhysics.REST&&p.x==680&&p.restTime==15,"hidden episode remains anchored and timed");
        p.recall(680,280);step(p,680,280,t,false,280);
        check(!p.resting()&&p.y==280,"hidden recall after rotate");
        p.hide(-1);step(p,680,280,t,false,180);
        check(p.state==DragonPhysics.PEEK,"can peek after rotate");
        p.viewportChanged(680,280,280,680,3);near(p.x,0,"peek anchored left");
        p.tapPeek(280,680);p.tapPeek(280,680);step(p,280,680,t,false,220);
        check(!p.peekingTransition()&&p.state!=DragonPhysics.PEEK&&p.y==680,"peek recovers after rotate");
        System.out.println("PASS: 4 upright display rotations incl. both landscapes, instantaneous remap, stale/local metrics rejection, 25,000 resize+drag+tilt-off cycles, interrupted lift, hidden/dizzy/peek recovery.");
    }
}
