package com.peachice.whitedragon;
/** Device-free replay of the actual host pulse -> episode -> rendered motion routes. */
final class GradedShakeTest {
 static final float X=360,Y=600;
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static float tick(DragonPhysics p,MotionPriority m,long now,int fps,float gx,float gy,boolean allow,boolean pause) {
    m.prepareFrame(now,p,allow);
    float strength=m.shakeStrength(now);
    p.step(1f/fps,X,Y,gx,gy,0,true,pause,strength);
    return strength;
 }
 static void replay(int fps,int seed){
    DragonPhysics p=new DragonPhysics(seed); MotionPriority m=new MotionPriority();p.start(160,Y);
    long t=1000;
    for(float intensity:new float[]{.31f,.58f,.95f}){
       m.reset();
       m.signal(t,intensity);float strength=tick(p,m,t,fps,0,9.8f,true,false);
       int expected=intensity<.48f?DragonPhysics.WOBBLE:intensity<.72f?DragonPhysics.STAGGER:DragonPhysics.ROLL;
       check(p.renderMotion(strength)==expected,"normal graded response "+fps+" "+intensity);
       check(!p.resting(),"single impulse must not restart episode");
       for(int k=1;k<=2*fps;k++)tick(p,m,t+k*1000L/fps,fps,0,9.8f,true,false);
       t+=3000;
    }
    p.rest(18);int attempts=p.attempts,limit=p.attemptLimit;float initialRest=p.restTime;
    check(p.dizzyTime==3.5f&&initialRest==9f,"short recovery timing");
    // Allow the newly dizzy pet to settle before new inputs.
    for(int k=0;k<fps/4;k++)tick(p,m,t+k*1000L/fps,fps,0,9.8f,true,false);
    t+=300;
    for(float intensity:new float[]{.31f,.58f}){
       m.signal(t,intensity);
       float strength=tick(p,m,t,fps,0,9.8f,true,false);
       check(p.state==DragonPhysics.DIZZY&&!p.recoveryRolling(),"mild shake cannot turn dizzy into ball");
       check(p.renderMotion(strength)==(intensity<.48f?DragonPhysics.WOBBLE:DragonPhysics.STAGGER),"dizzy mild visual");
       t+=700; m.reset();
    }
    // Repeated strong shaking stays in the same logical episode while
    // visually tumbling and moving along the current gravity tangent.
    float before=p.dizzyTime,oldX=p.x,prior=0;int rolls=0;
    for(int k=0;k<fps*2;k++){
       long now=t+k*1000L/fps;
       if(k%Math.max(1,fps/5)==0)m.signal(now,.92f);
       float strength=tick(p,m,now,fps,-3,9.3f,true,false);
       check(p.state==DragonPhysics.DIZZY&&p.attempts==attempts&&p.attemptLimit==limit,"same episode, no duplicate escape or penalty");
       check(p.renderMotion(strength)==DragonPhysics.ROLL&&p.recoveryRolling(),"strong shake during dizzy rolls");
       if(k>0)check(p.angle>=prior-.01f,"rolling stays continuous rather than cycling state");
       prior=p.angle;rolls++;
       check(p.x>=0&&p.x<=X&&p.y>=0&&p.y<=Y,"viewport bounds");
    }
    check(rolls==fps*2&&p.x>oldX&&p.dizzyTime==before,"moves while rolling; retains timer");
    t+=2000;
    // A shower of weak pulses cannot keep a strong roll alive indefinitely.
    for(int k=0;k<fps;k++){
       long now=t+k*1000L/fps;
       if(k%Math.max(1,fps/8)==0)m.signal(now,.31f);
       tick(p,m,now,fps,0,9.8f,true,false);
    }
    check(!p.recoveryRolling()&&p.state==DragonPhysics.DIZZY,"strong pulse expires under weak shake");
    t+=1000;m.reset();
    // Another independent burst can roll again; releasing it recovers naturally.
    m.signal(t,.99f);tick(p,m,t,fps,0,9.8f,true,false);
    check(p.recoveryRolling(),"second strong shake rolls again");
    t+=20;
    tick(p,m,t,fps,0,9.8f,false,true);
    check(!p.recoveryRolling()&&p.state==DragonPhysics.DIZZY,"touch/menu cancels rolling, not episode");
    float spent=0;
    while(p.state!=DragonPhysics.REST_APPROACH&&spent<DragonPhysics.DIZZY_MAX+3){
       tick(p,m,t,fps,0,9.8f,true,false);t+=1000L/fps;spent+=1f/fps;
    }
    check(p.state==DragonPhysics.REST_APPROACH&&spent<DragonPhysics.DIZZY_MAX+3,"automatic recovery after stopping");
    check(p.restTime<=15f,"shorter hidden cap");
    // Angry or temporarily overfed pets still obey gravity and shake; no
    // new dizziness episode or additional punishment may be generated.
    p.start(180,Y);p.sulkOnly(6);p.rollImmunity=0;m.reset();
    m.signal(t,.96f);float strength=tick(p,m,t,fps,0,9.8f,true,false);
    check(p.renderMotion(strength)==DragonPhysics.ROLL&&p.ignoring()&&p.sulkTime==6,"sulk may roll without becoming dizzy");
    m.reset();tick(p,m,t+100,fps,0,9.8f,true,false);
    check(p.ignoring()&&!p.recoveryRolling(),"sulk persists after shake");
    p.start(100,Y);p.state=DragonPhysics.REST;p.side=-1;p.restTime=3;
    m.signal(t+1000,1);tick(p,m,t+1000,fps,0,9.8f,false,false);
    check(p.state==DragonPhysics.REST&&!p.recoveryRolling(),"hidden pet does not magically reappear");
 }
 public static void main(String[] args){
    for(int fps:new int[]{24,30,45,60,90,120})for(int seed=0;seed<12;seed++)replay(fps,seed);
    MotionPriority m=new MotionPriority();m.signal(1000,.95f);m.signal(1300,.55f);m.signal(1600,.3f);
    check(m.shakeRoll(1750)==0&&m.shakeStrength(1750)>=.48f&&m.shakeStrength(1900)<.48f,"separate peak expiration");
    check(MotionPriority.level(.24f)==0&&MotionPriority.level(.25f)==1&&MotionPriority.level(.48f)==2&&MotionPriority.level(.72f)==3,"thresholds");
    System.out.println("GradedShakeTest PASS: 72 replays, 3 levels, repeated roll during dizziness, cooldown downgrade, manual protection, bounded recovery");
 }
}
