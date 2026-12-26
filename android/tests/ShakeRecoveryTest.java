package com.peachice.whitedragon;

/** Replay filtered sensor input with a synthetic monotonic clock. */
final class ShakeRecoveryTest {
    static final float X=360, Y=600;
    static int cases;
    static void check(boolean value,String why){if(!value)throw new AssertionError(why);}
    static void edge(int fps,int side,int mode){
        DragonPhysics p=new DragonPhysics(12);
        MotionPriority m=new MotionPriority();
        float dt=1f/fps;
        p.start(130,Y);
        p.hide(side);
        for(int i=0;i<4*fps;i++)p.step(dt,X,Y,0,9.8f,0,true,false,0);
        check(p.state==DragonPhysics.PEEK,"edge setup");
        m.signal(0,mode==1?.31f:.95f);
        m.wakeEdge(0,p,X,Y);
        check(p.state==DragonPhysics.PEEK_EXIT,"wake follows the edge exit");
        int rolls=0;boolean landed=false,rolling=false;
        for(int i=0;i<5*fps;i++){
            long now=i*1000L/fps;
            if(mode==2&&i==fps/4)m.reset();
            boolean held=mode==3&&i>=fps/2&&i<fps;
            if(mode==4&&i==fps/2)m.prepareFrame(3500,p,true);
            m.prepareFrame(now,p,!held);
            m.active(now,true,0,9.8f,p.x,p.y,X,Y);
            p.step(dt,X,Y,0,9.8f,0,true,held,m.shakeRoll(now));
            if(p.state==DragonPhysics.LAND)landed=true;
            if(p.state==DragonPhysics.ROLL){
                check(landed,"do not roll before touchdown");
                if(!rolling)rolls++;
            }
            rolling=p.state==DragonPhysics.ROLL;
            check(!p.resting(),"one tap cannot cause dizziness");
        }
        check(rolls==(mode==0?1:0),"wake "+fps+" side "+side+" mode "+mode+" rolls "+rolls);
        cases++;
    }
    static void corner(int fps,int x,int y,boolean recovering){
        DragonPhysics p=new DragonPhysics(12);
        MotionPriority m=new MotionPriority();
        p.start(x>0?X:0,Y);p.y=y>0?Y:0;
        p.guardPassiveRoll(recovering);
        float dt=1f/fps, gx=-x*6.8f,gy=y*7f,gyro=0,prevDelta=0;
        for(int i=0;i<fps*3;i++){
            p.step(dt,X,Y,gx,gy,0,true,false,0);
            check(p.state==DragonPhysics.IDLE,"passive corner");
        }
        int starts=0; boolean rolled=false;
        for(int i=0;i<fps*6;i++){
            long now=i*1000L/fps;
            gyro+=.25f*((now/250%2==0?3.5f:-3.5f)-gyro);
            m.signal(now,1);m.prepareFrame(now,p,true);
            float old=p.angle;
            p.step(dt,X,Y,gx,gy,gyro,true,false,m.shakeRoll(now));
            if(p.state==DragonPhysics.DIZZY)break;
            check(p.state==DragonPhysics.ROLL,"unexpected gap in rolling");
            if(!rolled)starts++;
            rolled=true;
            float delta=p.angle-old;
            check(delta*prevDelta>=0,"oscillating spin");
            prevDelta=delta;
        }
        check(starts==1&&p.state==DragonPhysics.DIZZY,"continuous shake reaches dizzy");
        cases++;
    }
    static void protection(int fps){
        float dt=1f/fps;
        DragonPhysics p=new DragonPhysics(10);p.start(90,Y);
        p.guardPassiveRoll(true);
        for(int i=0;i<fps/2;i++){
            p.step(dt,X,Y,-8,0,0,true,false,0);
            check(p.state!=DragonPhysics.ROLL,"passive slope suppressed");
        }
        check(p.x>90,"guard must not freeze gravity");
        p.step(dt,X,Y,-8,0,0,true,false,1);
        check(p.state==DragonPhysics.ROLL,"active shake overrides passive guard");
        p.start(90,Y);p.lift(100,250,X,Y);
        p.step(dt,X,Y,0,9.8f,0,true,false,1);
        check(p.state==DragonPhysics.LIFT,"held protection");
        p.release(X,Y,14);
        for(int i=0;i<fps;i++){
            p.step(dt,X,Y,0,9.8f,0,true,false,1);
            check(p.state!=DragonPhysics.ROLL,"release grace");
        }
        cases++;
    }
    public static void main(String[] args){
        for(int f:new int[]{24,30,45,60,90,120}){
            for(int x:new int[]{-1,1}){
                for(int mode=0;mode<5;mode++)edge(f,x,mode);
                for(int y:new int[]{-1,1}){
                    corner(f,x,y,false);corner(f,x,y,true);
                }
            }
            protection(f);
        }
        System.out.println("ShakeRecoveryTest PASS: "+cases+" cases; both edges, cancellations, 4 corners, recovery, drag, 24-120 Hz.");
    }
}
