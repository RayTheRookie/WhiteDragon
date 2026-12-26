package com.peachice.whitedragon;

/** Motion arbitration, shake-vs-sleep, threshold jitter, and bounded corner contacts. */
final class MotionPriorityTest {
    static final float X=360,Y=600,DT=1f/60;
    static void ok(boolean b,String s){if(!b)throw new AssertionError(s);}
    static void run(DragonPhysics p,float secs,float gx,float gy,boolean tilt,float shake){
        for(int i=0;i<Math.ceil(secs/DT);i++)p.step(DT,X,Y,gx,gy,0,tilt,false,shake);
    }
    public static void main(String[] args){
        long t=1000000L;MotionPriority gate=new MotionPriority();
        ok(!gate.active(t,true,0,9.8f,180,Y,X,Y)&&gate.ambientAllowed(t),"stationary floor");
        ok(!gate.active(t,true,-7,7,X,Y,X,Y),"blocked corner static gravity");
        ok(gate.active(t,true,-3,9.3f,180,Y,X,Y)&&gate.shakeRoll(t)==0,"gentle tilt has no fake shake");
        ok(!gate.ambientAllowed(t+500),"continue motion cooldown");
        ok(gate.ambientAllowed(t+MotionPriority.AMBIENT_DELAY_MS),"ambient eventually unlocked");
        ok(MotionPriority.quiet(false,true,false,false,false,false),"sleep settles only when quiet");
        ok(!MotionPriority.quiet(true,true,false,false,false,false),"real motion overrides stationary sleep/activity");
        ok(MotionPriority.preempt(true,false,false,false),"external motion may cancel ambient");
        ok(!MotionPriority.preempt(true,true,false,false)&&!MotionPriority.preempt(true,false,true,false)&&!MotionPriority.preempt(true,false,false,true),"held/workshop/rest protected");
        ok(!MotionPriority.sleepVisual(DragonPhysics.RUN)&&!MotionPriority.sleepVisual(DragonPhysics.ROLL)&&!MotionPriority.sleepVisual(DragonPhysics.DIZZY),"no stale sleep or ZZZ on active motion");
        ok(!MotionPriority.routineVisual(DragonPhysics.ROLL,CareModel.READ,0)&&!MotionPriority.routineVisual(DragonPhysics.RUN,CareModel.READ,0)&&MotionPriority.routineVisual(DragonPhysics.RUN,CareModel.TRAIN,0),"visual priority preserves actual running exercise only");

        for(int seed=0;seed<24;seed++){
            DragonPhysics p=new DragonPhysics(seed);p.start(140,Y);MotionPriority m=new MotionPriority();
            boolean rolled=false,dizzy=false;long now=t;
            // Phone flat: only actual dynamic sensor pulses can create a roll.
            for(int frame=0;frame<600;frame++,now+=16){
                if(frame%9==0)m.signal(now,.8f);
                boolean external=m.active(now,true,0,0,p.x,p.y,X,Y);
                ok(external&&!m.ambientAllowed(now),"sustained shake preempts idle");
                p.step(DT,X,Y,0,0,2f,true,false,m.shakeRoll(now));
                rolled|=p.state==DragonPhysics.ROLL;
                if(p.state==DragonPhysics.DIZZY){dizzy=true;break;}
            }
            ok(rolled&&dizzy,"actual shake rolls and reaches dizziness, seed "+seed);
            ok(!m.ambientAllowed(now+1000),"no instant return to sleep");
            int attempts=p.attempts;float dizzyTime=p.dizzyTime;
            p.shake(.9f);ok(p.state==DragonPhysics.DIZZY&&p.attempts==attempts&&p.dizzyTime>=dizzyTime,"existing dizzy extension remains");
        }
        DragonPhysics staticPet=new DragonPhysics(1);staticPet.start(X,Y);
        run(staticPet,3,-9.8f,9.8f,true,0);ok(staticPet.state==DragonPhysics.IDLE&&staticPet.rollTurns==0,"static corner must never roll");
        DragonPhysics p=new DragonPhysics(5);p.start(100,Y);
        p.step(DT,10000,Y,-7.4f,0,0,true,false);
        ok(p.state==DragonPhysics.ROLL,"strong tilt starts roll");
        for(int i=0;i<30;i++){
            p.step(DT,10000,Y,i%2==0?-5.0f:-6.5f,0,0,true,false);
            ok(p.state==DragonPhysics.ROLL,"hysteresis around roll threshold");
        }

        DragonPhysics corner=new DragonPhysics(9);corner.start(0,Y);
        corner.step(DT,X,Y,0,9.8f,0,true,false);
        ok((corner.supportEdge&DragonPhysics.LEFT)!=0,"corner entry recorded");
        float previous=corner.edgeAnimTime;
        for(int i=0;i<80;i++){corner.x=i%2==0?.25f:1.20f;
            corner.step(DT,X,Y,0,9.8f,0,true,false);
            ok((corner.supportEdge&DragonPhysics.LEFT)!=0,"tiny contact jitter retained");
            ok(corner.edgeAnimTime<=previous+.0001f,"no restart of corner animation");
            previous=corner.edgeAnimTime;
        }
        gate.reset();int facing=0;
        for(int i=0;i<20;i++){facing=gate.facing(t+i*50L,facing,i%2==0?-7f:0f,i%2==0?3f:9f,true,DragonPhysics.RIGHT|DragonPhysics.BOTTOM);ok(facing==0,"brief corner orientation spikes don't snap");}
        facing=gate.facing(t+2000,0,-9,2,true,DragonPhysics.RIGHT|DragonPhysics.BOTTOM);
        ok(facing==0&&gate.facing(t+2200,facing,-9,2,true,DragonPhysics.RIGHT|DragonPhysics.BOTTOM)==-90,"sustained new wall orientation applies");

        DragonPhysics peek=new DragonPhysics(3);peek.start(80,Y);peek.hide(-1);
        run(peek,4,0,0,false,0);ok(peek.state==DragonPhysics.PEEK,"edge sleep anchor");
        peek.interruptAutoPeek(X,Y);ok(peek.state==DragonPhysics.PEEK_EXIT,"wake sleeping edge via normal exit");
        run(peek,5,0,0,true,.9f);ok(peek.state!=DragonPhysics.PEEK&&peek.state!=DragonPhysics.PEEK_EXIT,"return to physical motion");
        DragonPhysics drag=new DragonPhysics(4);drag.start(140,Y);drag.lift(140,200,X,Y);run(drag,1,7,4,true,1);ok(drag.state==DragonPhysics.LIFT&&drag.x==140&&drag.y==200,"shake doesn't override held drag");
        drag.release(X,Y,14);
        run(drag,1,0,7,true,1);ok(drag.state!=DragonPhysics.LIFT,"drag release falls before rolling");

        gate.reset();gate.signal(t,1);ok(gate.shakeRoll(t+500)>0&&gate.shakeRoll(t+800)==0,"finite sensor pulse");
        gate.reset();ok(!gate.active(t+50,false,9,9,50,50,X,Y)&&gate.shakeRoll(t+50)==0,"tilt toggle clears pulse");
        System.out.println("MotionPriorityTest PASS: sleep/activity preemption, real sensor pulse roll/dizzy, calm static and corner hysteresis, edge wake, drag, recovery cooldown, renderer priority, tilt reset; 24 seeded shake sequences.");
    }
}
